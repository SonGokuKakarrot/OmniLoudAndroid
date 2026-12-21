package com.omni.loud

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

enum class MonitorMode {
    OFF,
    SYNTHETIC,
    LIVE_MIC
}

data class MonitorSnapshot(
    val mode: MonitorMode = MonitorMode.OFF,
    val sampleRate: Int = OmniDspEngine.DEFAULT_SAMPLE_RATE,
    val telemetry: OmniDspEngine.Telemetry = OmniDspEngine.Telemetry(),
    val inputWave: List<Float> = emptyList(),
    val outputWave: List<Float> = emptyList(),
    val statusMessage: String = "Monitor stopped"
)

/**
 * Local real-time audio test bench that feeds either a realistic synthetic voice signal
 * or the device's own AudioRecord microphone stream directly into [OmniDspEngine.process].
 *
 * Clearly isolated from Messenger — this only verifies and visualizes the Omni DSP engine locally.
 */
class OmniAudioMonitor(private val engine: OmniDspEngine) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null

    private val _snapshot = MutableStateFlow(MonitorSnapshot())
    val snapshot: StateFlow<MonitorSnapshot> = _snapshot.asStateFlow()

    fun updateSettings(state: OmniState) {
        engine.applyState(state)
    }

    fun startSynthetic() {
        stop()
        engine.resetState()
        job = scope.launch {
            val sr = engine.sampleRateHz
            val frameSize = sr / 50 // 20 ms low-latency frame
            val buffer = FloatArray(frameSize)
            val inputCopy = FloatArray(frameSize)
            var sampleIndex = 0L
            val rng = Random(42)
            _snapshot.value = MonitorSnapshot(
                mode = MonitorMode.SYNTHETIC,
                sampleRate = sr,
                statusMessage = "Running synthetic speech through OmniDspEngine @ ${sr / 1000} kHz"
            )
            while (isActive) {
                val frameStartMs = System.nanoTime() / 1_000_000L
                for (i in 0 until frameSize) {
                    val t = (sampleIndex + i).toDouble() / sr
                    // 4-second cycle: soft speech -> loud peak -> pause (gate) -> sibilant 'S' -> normal
                    val cycle = t % 4.0
                    val sample = when {
                        cycle < 1.1 -> {
                            // Voiced speech formants (160 Hz + harmonics + 2.2 kHz formant)
                            val mod = 0.55 + 0.45 * sin(2.0 * PI * 3.8 * t)
                            (0.24 * sin(2.0 * PI * 165.0 * t) +
                                0.14 * sin(2.0 * PI * 330.0 * t) +
                                0.08 * sin(2.0 * PI * 980.0 * t) +
                                0.06 * sin(2.0 * PI * 2400.0 * t)) * mod
                        }
                        cycle < 1.7 -> {
                            // Quiet pause with subtle room hiss to demonstrate Noise Gate
                            (rng.nextDouble() - 0.5) * 0.012
                        }
                        cycle < 2.3 -> {
                            // Sibilant 'S' burst (~6.5 kHz) to demonstrate De-Esser
                            0.18 * sin(2.0 * PI * 6500.0 * t) +
                                0.08 * (rng.nextDouble() - 0.5) +
                                0.10 * sin(2.0 * PI * 220.0 * t)
                        }
                        cycle < 3.1 -> {
                            // Loud vocal transient to demonstrate AGC & Limiter Clipping Guard
                            val burst = 0.8 + 0.25 * sin(2.0 * PI * 4.5 * t)
                            (0.45 * sin(2.0 * PI * 190.0 * t) +
                                0.28 * sin(2.0 * PI * 1100.0 * t) +
                                0.18 * sin(2.0 * PI * 3100.0 * t)) * burst
                        }
                        else -> {
                            // Quiet talker to demonstrate AGC lift
                            0.055 * sin(2.0 * PI * 180.0 * t) +
                                0.032 * sin(2.0 * PI * 1250.0 * t) +
                                0.02 * sin(2.0 * PI * 2700.0 * t)
                        }
                    }
                    buffer[i] = sample.toFloat()
                    inputCopy[i] = buffer[i]
                }
                sampleIndex += frameSize
                engine.process(buffer)

                _snapshot.value = MonitorSnapshot(
                    mode = MonitorMode.SYNTHETIC,
                    sampleRate = sr,
                    telemetry = engine.telemetry,
                    inputWave = downsample(inputCopy, WAVE_POINTS),
                    outputWave = downsample(buffer, WAVE_POINTS),
                    statusMessage = "Synthetic speech live · Local DSP bench only"
                )
                val elapsed = (System.nanoTime() / 1_000_000L) - frameStartMs
                val waitMs = (36L - elapsed).coerceAtLeast(8L)
                delay(waitMs)
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun startLiveMic() {
        stop()
        engine.resetState()
        job = scope.launch(Dispatchers.IO) {
            val preferredRates = intArrayOf(48000, 44100, 16000)
            var chosenRate = 16000
            var minBuf = 0
            for (rate in preferredRates) {
                val b = AudioRecord.getMinBufferSize(
                    rate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                if (b > 0) {
                    chosenRate = rate
                    minBuf = b
                    break
                }
            }
            if (minBuf <= 0) {
                _snapshot.value = MonitorSnapshot(
                    mode = MonitorMode.OFF,
                    statusMessage = "AudioRecord unavailable on this device"
                )
                return@launch
            }

            val recorder = try {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    chosenRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf.coerceAtLeast(chosenRate / 10)
                )
            } catch (e: SecurityException) {
                _snapshot.value = MonitorSnapshot(
                    mode = MonitorMode.OFF,
                    statusMessage = "Microphone permission denied"
                )
                return@launch
            } catch (e: Exception) {
                _snapshot.value = MonitorSnapshot(
                    mode = MonitorMode.OFF,
                    statusMessage = "Failed to open microphone: ${e.message ?: "error"}"
                )
                return@launch
            }

            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder.release()
                _snapshot.value = MonitorSnapshot(
                    mode = MonitorMode.OFF,
                    statusMessage = "Microphone could not initialize"
                )
                return@launch
            }

            val frameSize = (chosenRate / 50).coerceAtLeast(256)
            val pcm = ShortArray(frameSize)
            val dry = FloatArray(frameSize)
            val wet = FloatArray(frameSize)
            var lastEmit = 0L

            try {
                recorder.startRecording()
                _snapshot.value = MonitorSnapshot(
                    mode = MonitorMode.LIVE_MIC,
                    sampleRate = chosenRate,
                    statusMessage = "Live mic metering @ ${chosenRate / 1000} kHz · Local test only"
                )
                while (isActive) {
                    val read = recorder.read(pcm, 0, frameSize)
                    if (read > 0) {
                        for (i in 0 until read) {
                            val norm = pcm[i] / 32768f
                            dry[i] = norm
                            wet[i] = norm
                        }
                        val slice = if (read == frameSize) wet else wet.copyOf(read)
                        engine.process(slice)
                        val now = System.nanoTime() / 1_000_000L
                        if (now - lastEmit >= 33L) {
                            lastEmit = now
                            _snapshot.value = MonitorSnapshot(
                                mode = MonitorMode.LIVE_MIC,
                                sampleRate = chosenRate,
                                telemetry = engine.telemetry,
                                inputWave = downsample(dry, WAVE_POINTS, read),
                                outputWave = downsample(slice, WAVE_POINTS, slice.size),
                                statusMessage = "Live mic metering @ ${chosenRate / 1000} kHz · Local test only"
                            )
                        }
                    } else if (read < 0) {
                        break
                    }
                }
            } catch (e: Exception) {
                _snapshot.value = MonitorSnapshot(
                    mode = MonitorMode.OFF,
                    statusMessage = "Mic stopped: ${e.message ?: "error"}"
                )
            } finally {
                try {
                    if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                        recorder.stop()
                    }
                } catch (_: Exception) {
                }
                recorder.release()
                if (_snapshot.value.mode == MonitorMode.LIVE_MIC) {
                    _snapshot.value = MonitorSnapshot(
                        mode = MonitorMode.OFF,
                        statusMessage = "Monitor stopped"
                    )
                }
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        if (_snapshot.value.mode != MonitorMode.OFF) {
            _snapshot.value = MonitorSnapshot(
                mode = MonitorMode.OFF,
                statusMessage = "Monitor stopped"
            )
        }
    }

    fun release() {
        stop()
        scope.cancel()
    }

    private fun downsample(src: FloatArray, count: Int, length: Int = src.size): List<Float> {
        if (length <= 0 || count <= 0) return emptyList()
        val out = ArrayList<Float>(count)
        val step = length.toFloat() / count
        for (i in 0 until count) {
            val idx = (i * step).toInt().coerceIn(0, length - 1)
            out.add(src[idx])
        }
        return out
    }

    companion object {
        private const val WAVE_POINTS = 56
    }
}
