package com.omni.loud

import android.content.Context
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Low-latency mono float-PCM voice DSP engine designed for real-time speech processing.
 *
 * Signal chain:
 *   1. NaN/Inf sanitization & input metering
 *   2. Optional sub-bass rumble HPF (70 Hz) driven by voiceEnhance
 *   3. Smooth hysteresis noise gate with hold timer
 *   4. Six-band peaking EQ (100 Hz, 250 Hz, 1 kHz, 3 kHz, 6 kHz, 12 kHz)
 *   5. True low-shelf bass enhancement (110 Hz, up to +4.5 dB)
 *   6. Voice presence peaking boost (2.4 kHz, up to +3.5 dB)
 *   7. Dynamic split-band high-frequency de-esser (5.4 kHz HPF detector)
 *   8. Slow noise-floor-aware Automatic Gain Control (AGC, -6 dB to +6 dB)
 *   9. Safe controlled user input gain (0.5x to 3.0x, i.e., -6 dB to +9.5 dB)
 *  10. Soft-knee tanh saturation + instantaneous peak limiter ceiling (0.92 default)
 *  11. Click-free Master ON/OFF crossfade bypass
 *
 * NOTE: This class processes PCM buffers provided to [process]. It cannot by itself
 * intercept or replace another Android app's (e.g., Facebook Messenger's) microphone stream.
 */
class OmniDspEngine(sampleRate: Int = DEFAULT_SAMPLE_RATE) {

    data class Controls(
        var masterEnabled: Boolean = true,
        var gain: Float = 1.65f,
        var eqDb: FloatArray = floatArrayOf(1.5f, 1.0f, 2.0f, 3.0f, 2.0f, 1.0f),
        var voiceEnhance: Float = 50f,     // 0..100%
        var bassBoost: Float = 20f,        // 0..100%
        var noiseGate: Float = 25f,        // 0..100%
        var deEsser: Float = 30f,          // 0..100%
        var agcEnabled: Boolean = true,
        var clippingProtection: Boolean = true,
        var limiterCeiling: Float = DEFAULT_CEILING
    ) {
        fun copyControls(): Controls = copy(eqDb = eqDb.copyOf())
    }

    data class Telemetry(
        val inputPeak: Float = 0f,
        val outputPeak: Float = 0f,
        val inputRms: Float = 0f,
        val outputRms: Float = 0f,
        val gainReductionDb: Float = 0f,
        val agcGainDb: Float = 0f,
        val deEssReductionDb: Float = 0f,
        val gateOpen: Boolean = true,
        val wasClipped: Boolean = false
    ) {
        val inputPeakDb: Float get() = linearToDb(inputPeak)
        val outputPeakDb: Float get() = linearToDb(outputPeak)
        val inputRmsDb: Float get() = linearToDb(inputRms)
        val outputRmsDb: Float get() = linearToDb(outputRms)
    }

    val controls = Controls()

    @Volatile
    var telemetry: Telemetry = Telemetry()
        private set

    val sampleRateHz: Int = sampleRate.coerceAtLeast(8000)
    private val sr = sampleRateHz.toFloat()
    private val lock = Any()

    private val eqFilters = Array(BAND_COUNT) { Biquad() }
    private val rumbleFilter = Biquad()
    private val bassShelf = Biquad()
    private val voicePresence = Biquad()
    private val deEssDetector = Biquad()

    // Coefficient snapshots used by UI thread for exact curve plotting without touching audio state
    private var curveEq = Array(BAND_COUNT) { Biquad() }
    private var curveRumble = Biquad()
    private var curveBass = Biquad()
    private var curveVoice = Biquad()

    // Envelope & dynamics state
    private var env = 0f
    private var highEnv = 0f
    private var deEssLow = 0f
    private var rmsEnv = 0f
    private var gateGain = 1f
    private var gateOpenState = true
    private var gateHoldSamples = 0
    private var agcGain = 1f
    private var bypassMix = 1f // 1f = processed (wet), 0f = bypassed (dry)
    private var limiterGain = 1f

    // Cached parameters (guarded by lock on update)
    private var activeMaster = true
    private var activeGain = 1.65f
    private var activeVoice = 0.5f
    private var activeBass = 0.2f
    private var activeGate = 0.25f
    private var activeDeEss = 0.3f
    private var activeAgc = true
    private var activeClipGuard = true
    private var activeCeiling = DEFAULT_CEILING

    init {
        updateFilters()
    }

    /** Loads persisted values from [OmniSettings] into this engine instance. */
    fun loadSettings(context: Context) {
        applyState(OmniSettings.loadSnapshot(context))
    }

    /** Applies an immutable [OmniState] snapshot safely from any thread. */
    fun applyState(state: OmniState) {
        synchronized(lock) {
            controls.masterEnabled = state.masterEnabled
            controls.gain = state.gain.coerceIn(MIN_GAIN, MAX_GAIN)
            for (i in 0 until BAND_COUNT) {
                controls.eqDb[i] = state.eqDb.getOrElse(i) { 0f }.coerceIn(MIN_EQ_DB, MAX_EQ_DB)
            }
            controls.voiceEnhance = state.voiceEnhance.coerceIn(0f, 100f)
            controls.bassBoost = state.bassBoost.coerceIn(0f, 100f)
            controls.noiseGate = state.noiseGate.coerceIn(0f, 100f)
            controls.deEsser = state.deEsser.coerceIn(0f, 100f)
            controls.agcEnabled = state.agcEnabled
            controls.clippingProtection = state.clippingProtection
            controls.limiterCeiling = state.limiterCeiling.coerceIn(MIN_CEILING, MAX_CEILING)
            recomputeLocked()
        }
    }

    /** Recomputes all biquad filter coefficients after mutating [controls]. */
    fun updateFilters() {
        synchronized(lock) {
            recomputeLocked()
        }
    }

    /** Resets envelope followers and biquad delay lines cleanly (e.g., on stream restart). */
    fun resetState() {
        synchronized(lock) {
            eqFilters.forEach { it.reset() }
            rumbleFilter.reset()
            bassShelf.reset()
            voicePresence.reset()
            deEssDetector.reset()
            env = 0f
            highEnv = 0f
            deEssLow = 0f
            rmsEnv = 0f
            gateGain = 1f
            gateOpenState = true
            gateHoldSamples = 0
            agcGain = 1f
            limiterGain = 1f
            bypassMix = if (activeMaster) 1f else 0f
            telemetry = Telemetry()
        }
    }

    private fun recomputeLocked() {
        activeMaster = controls.masterEnabled
        activeGain = controls.gain.coerceIn(MIN_GAIN, MAX_GAIN)
        activeVoice = (controls.voiceEnhance.coerceIn(0f, 100f) / 100f)
        activeBass = (controls.bassBoost.coerceIn(0f, 100f) / 100f)
        activeGate = (controls.noiseGate.coerceIn(0f, 100f) / 100f)
        activeDeEss = (controls.deEsser.coerceIn(0f, 100f) / 100f)
        activeAgc = controls.agcEnabled
        activeClipGuard = controls.clippingProtection
        activeCeiling = controls.limiterCeiling.coerceIn(MIN_CEILING, MAX_CEILING)

        for (i in eqFilters.indices) {
            val db = controls.eqDb.getOrElse(i) { 0f }.coerceIn(MIN_EQ_DB, MAX_EQ_DB)
            eqFilters[i].peaking(sr, EQ_FREQUENCIES[i], EQ_Q, db)
            curveEq[i].peaking(sr, EQ_FREQUENCIES[i], EQ_Q, db)
        }

        // Sub-bass rumble cut (scales from gentle 45 Hz up to 85 Hz as voice enhancement increases)
        val rumbleFreq = 45f + activeVoice * 40f
        rumbleFilter.highPass(sr, rumbleFreq, 0.707f)
        curveRumble.highPass(sr, rumbleFreq, 0.707f)

        // True low-shelf bass boost at 110 Hz (0 to +4.5 dB)
        val bassDb = activeBass * MAX_BASS_DB
        bassShelf.lowShelf(sr, 110f, 0.707f, bassDb)
        curveBass.lowShelf(sr, 110f, 0.707f, bassDb)

        // Dedicated vocal clarity presence peak at 2.4 kHz (0 to +3.5 dB)
        val voiceDb = activeVoice * MAX_VOICE_DB
        voicePresence.peaking(sr, 2400f, 1.05f, voiceDb)
        curveVoice.peaking(sr, 2400f, 1.05f, voiceDb)

        // High-pass detector for sibilance de-essing
        deEssDetector.highPass(sr, 5400f, 0.707f)
    }

    /**
     * Exact combined magnitude response in dB at [freqHz] for the active EQ, bass shelf,
     * rumble HPF, and voice presence filters (optionally including user gain).
     */
    fun magnitudeResponseDb(freqHz: Float, includeGain: Boolean = false): Float {
        synchronized(lock) {
            val f = freqHz.coerceIn(20f, sr * 0.48f)
            var magSq = 1.0
            if (activeVoice > 0.01f) {
                magSq *= curveRumble.magnitudeSq(sr, f)
                magSq *= curveVoice.magnitudeSq(sr, f)
            }
            if (activeBass > 0.01f) {
                magSq *= curveBass.magnitudeSq(sr, f)
            }
            for (filter in curveEq) {
                magSq *= filter.magnitudeSq(sr, f)
            }
            var db = (10.0 * log10(magSq.coerceAtLeast(1e-12))).toFloat()
            if (includeGain) {
                db += linearToDb(activeGain)
            }
            return db.coerceIn(-18f, 18f)
        }
    }

    /**
     * Processes a mono normalized float-PCM buffer in place (nominally [-1.0, 1.0]).
     * Updates [telemetry] with measured RMS/peak/limiter/AGC/de-esser metrics.
     */
    fun process(samples: FloatArray): FloatArray {
        if (samples.isEmpty()) return samples

        val isMaster: Boolean
        val targetGain: Float
        val voiceAmt: Float
        val bassAmt: Float
        val gateAmt: Float
        val deEssAmt: Float
        val agcOn: Boolean
        val clipGuardOn: Boolean
        val ceiling: Float

        synchronized(lock) {
            isMaster = activeMaster
            targetGain = activeGain
            voiceAmt = activeVoice
            bassAmt = activeBass
            gateAmt = activeGate
            deEssAmt = activeDeEss
            agcOn = activeAgc
            clipGuardOn = activeClipGuard
            ceiling = activeCeiling

            val envAttack = onePoleCoeff(0.005f)
            val envRelease = onePoleCoeff(0.095f)
            val rmsCoeff = onePoleCoeff(0.080f)
            val highAttack = onePoleCoeff(0.002f)
            val highRelease = onePoleCoeff(0.040f)
            val gateAttack = onePoleCoeff(0.004f)
            val gateRelease = onePoleCoeff(0.090f)
            val agcAttack = onePoleCoeff(0.030f)
            val agcRelease = onePoleCoeff(0.320f)
            val limAttack = onePoleCoeff(0.0008f)
            val limRelease = onePoleCoeff(0.075f)
            val mixStep = onePoleCoeff(0.003f)
            val xoverCoeff = (1.0 - exp(-2.0 * PI * 3800.0 / sr)).toFloat()
            val holdDuration = (0.045f * sr).toInt()

            // Exponential gate threshold mapping (-60 dBFS at 0% up to -26 dBFS at 100%)
            val gateOpenThresh = if (gateAmt > 0f) {
                (0.001f * 50.0.pow(gateAmt.toDouble())).toFloat()
            } else {
                0f
            }
            val gateCloseThresh = gateOpenThresh * 0.65f
            val targetRms = 0.126f // -18 dBFS speech target
            val targetMix = if (isMaster) 1f else 0f

            var inPeak = 0f
            var outPeak = 0f
            var inSumSq = 0.0
            var outSumSq = 0.0
            var maxGrDb = 0f
            var maxDeEssDb = 0f
            var clipped = false

            for (i in samples.indices) {
                val raw = samples[i]
                val dry = if (raw.isFinite()) raw.coerceIn(-4f, 4f) else 0f
                val absDry = abs(dry)
                if (absDry > inPeak) inPeak = absDry
                inSumSq += (dry * dry).toDouble()

                // Track envelope for noise gate & AGC
                env += (if (absDry > env) envAttack else envRelease) * (absDry - env)
                rmsEnv += rmsCoeff * ((dry * dry) - rmsEnv)
                val rmsLevel = sqrt(rmsEnv.coerceAtLeast(0f))

                var x = dry

                // 1. Sub-bass rumble cut (part of Voice Enhancement)
                if (voiceAmt > 0.01f) {
                    x = rumbleFilter.process(x)
                }

                // 2. Hysteresis Noise Gate with Hold
                if (gateAmt > 0f) {
                    if (env >= gateOpenThresh) {
                        gateOpenState = true
                        gateHoldSamples = holdDuration
                    } else if (gateOpenState) {
                        if (gateHoldSamples > 0) {
                            gateHoldSamples--
                        } else if (env < gateCloseThresh) {
                            gateOpenState = false
                        }
                    }
                    val targetGate = if (gateOpenState) 1f else 0.08f
                    gateGain += (if (targetGate > gateGain) gateAttack else gateRelease) * (targetGate - gateGain)
                    x *= gateGain
                } else {
                    gateOpenState = true
                    gateGain += gateAttack * (1f - gateGain)
                }

                // 3. Six-band peaking EQ
                for (f in eqFilters) {
                    x = f.process(x)
                }

                // 4. True low-shelf bass boost
                if (bassAmt > 0.01f) {
                    x = bassShelf.process(x)
                }

                // 5. Speech presence boost (2.4 kHz)
                if (voiceAmt > 0.01f) {
                    x = voicePresence.process(x)
                }

                // 6. Phase-safe split-band high-frequency De-Esser
                //    RBJ 5.4 kHz HPF detects sibilance energy; complementary 3.8 kHz crossover attenuates cleanly.
                val sibilantDetect = deEssDetector.process(x)
                val absHigh = abs(sibilantDetect)
                highEnv += (if (absHigh > highEnv) highAttack else highRelease) * (absHigh - highEnv)
                deEssLow += xoverCoeff * (x - deEssLow)
                val highBand = x - deEssLow
                if (deEssAmt > 0f && highEnv > 0.035f) {
                    val excess = ((highEnv - 0.035f) / highEnv).coerceIn(0f, 1f)
                    val reduction = (deEssAmt * excess * 0.90f).coerceIn(0f, 0.78f)
                    x = deEssLow + highBand * (1f - reduction)
                    val dbCut = -linearToDb((1f - reduction).coerceAtLeast(0.1f))
                    if (dbCut > maxDeEssDb) maxDeEssDb = dbCut
                }

                // 7. Noise-floor-aware Automatic Gain Control (clamped -6 dB .. +6 dB)
                val desiredAgc = if (agcOn && gateOpenState && rmsLevel > 0.008f) {
                    (targetRms / rmsLevel).coerceIn(0.5f, 2.0f)
                } else {
                    1f
                }
                agcGain += (if (desiredAgc < agcGain) agcAttack else agcRelease) * (desiredAgc - agcGain)
                x *= agcGain

                // 8. Controlled user gain
                x *= targetGain

                // 9. Soft-knee saturation + safety peak limiter / clipping guard
                val wet = if (clipGuardOn) {
                    val preAbs = abs(x)
                    // Smooth soft-knee saturation only above 60% of ceiling
                    val knee = ceiling * 0.6f
                    val shaped = if (preAbs > knee) {
                        val sign = if (x >= 0f) 1f else -1f
                        val excess = (preAbs - knee) / (1f + (preAbs - knee) * 0.25f)
                        sign * (knee + (ceiling - knee) * tanh(excess / (ceiling - knee).coerceAtLeast(0.05f)))
                    } else {
                        x
                    }
                    val absShaped = abs(shaped)
                    val neededLim = if (absShaped > ceiling) ceiling / absShaped else 1f
                    limiterGain += (if (neededLim < limiterGain) limAttack else limRelease) * (neededLim - limiterGain)
                    val limited = shaped * limiterGain
                    val grDb = -linearToDb(limiterGain.coerceAtLeast(0.05f))
                    if (preAbs > ceiling) {
                        clipped = true
                        val instantGr = -linearToDb((ceiling / preAbs).coerceAtLeast(0.05f))
                        if (instantGr > maxGrDb) maxGrDb = instantGr
                    }
                    if (grDb > maxGrDb) maxGrDb = grDb
                    limited.coerceIn(-ceiling, ceiling)
                } else {
                    limiterGain = 1f
                    if (abs(x) > 1f) clipped = true
                    x.coerceIn(-1f, 1f)
                }

                // 10. Click-free wet/dry master bypass crossfade
                bypassMix += mixStep * (targetMix - bypassMix)
                val out = if (bypassMix >= 0.999f) {
                    wet
                } else if (bypassMix <= 0.001f) {
                    dry.coerceIn(-1f, 1f)
                } else {
                    dry * (1f - bypassMix) + wet * bypassMix
                }

                val safeOut = if (out.isFinite()) out else 0f
                samples[i] = safeOut

                val absOut = abs(safeOut)
                if (absOut > outPeak) outPeak = absOut
                outSumSq += (safeOut * safeOut).toDouble()
            }

            val invN = 1.0 / samples.size.toDouble()
            telemetry = Telemetry(
                inputPeak = inPeak,
                outputPeak = outPeak,
                inputRms = sqrt(inSumSq * invN).toFloat(),
                outputRms = sqrt(outSumSq * invN).toFloat(),
                gainReductionDb = if (isMaster) maxGrDb else 0f,
                agcGainDb = if (isMaster) linearToDb(agcGain) else 0f,
                deEssReductionDb = if (isMaster) maxDeEssDb else 0f,
                gateOpen = if (isMaster) gateOpenState else true,
                wasClipped = if (isMaster) clipped else false
            )
        }
        return samples
    }

    private fun onePoleCoeff(timeConstantSec: Float): Float =
        (1.0 - exp(-1.0 / (timeConstantSec * sr).coerceAtLeast(1f).toDouble())).toFloat()

    /** Direct Form I Biquad filter with exact RBJ Audio EQ Cookbook coefficients & frequency response. */
    private class Biquad {
        private var b0 = 1.0
        private var b1 = 0.0
        private var b2 = 0.0
        private var a1 = 0.0
        private var a2 = 0.0
        private var x1 = 0.0
        private var x2 = 0.0
        private var y1 = 0.0
        private var y2 = 0.0

        fun reset() {
            x1 = 0.0; x2 = 0.0; y1 = 0.0; y2 = 0.0
        }

        fun peaking(sr: Float, freq: Float, q: Float, db: Float) {
            val clampedDb = db.coerceIn(MIN_EQ_DB, MAX_EQ_DB)
            if (abs(clampedDb) < 0.01f) {
                b0 = 1.0; b1 = 0.0; b2 = 0.0; a1 = 0.0; a2 = 0.0
                return
            }
            val a = 10.0.pow(clampedDb / 40.0)
            val w = 2.0 * PI * freq.coerceIn(20f, sr * 0.45f) / sr
            val alpha = sin(w) / (2.0 * q)
            val c = cos(w)
            val a0 = 1.0 + alpha / a
            b0 = (1.0 + alpha * a) / a0
            b1 = (-2.0 * c) / a0
            b2 = (1.0 - alpha * a) / a0
            a1 = (-2.0 * c) / a0
            a2 = (1.0 - alpha / a) / a0
        }

        fun lowShelf(sr: Float, freq: Float, q: Float, db: Float) {
            val clampedDb = db.coerceIn(-6f, 6f)
            if (abs(clampedDb) < 0.01f) {
                b0 = 1.0; b1 = 0.0; b2 = 0.0; a1 = 0.0; a2 = 0.0
                return
            }
            val a = 10.0.pow(clampedDb / 40.0)
            val w = 2.0 * PI * freq.coerceIn(20f, sr * 0.45f) / sr
            val c = cos(w)
            val alpha = sin(w) / (2.0 * q)
            val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
            val a0 = (a + 1.0) + (a - 1.0) * c + twoSqrtAAlpha
            b0 = (a * ((a + 1.0) - (a - 1.0) * c + twoSqrtAAlpha)) / a0
            b1 = (2.0 * a * ((a - 1.0) - (a + 1.0) * c)) / a0
            b2 = (a * ((a + 1.0) - (a - 1.0) * c - twoSqrtAAlpha)) / a0
            a1 = (-2.0 * ((a - 1.0) + (a + 1.0) * c)) / a0
            a2 = ((a + 1.0) + (a - 1.0) * c - twoSqrtAAlpha) / a0
        }

        fun highPass(sr: Float, freq: Float, q: Float) {
            val w = 2.0 * PI * freq.coerceIn(20f, sr * 0.45f) / sr
            val c = cos(w)
            val alpha = sin(w) / (2.0 * q)
            val a0 = 1.0 + alpha
            b0 = ((1.0 + c) / 2.0) / a0
            b1 = (-(1.0 + c)) / a0
            b2 = ((1.0 + c) / 2.0) / a0
            a1 = (-2.0 * c) / a0
            a2 = (1.0 - alpha) / a0
        }

        fun process(x: Float): Float {
            val xd = x.toDouble()
            val y = b0 * xd + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1; x1 = xd; y2 = y1; y1 = y
            return y.toFloat()
        }

        fun magnitudeSq(sr: Float, freqHz: Float): Double {
            val w = 2.0 * PI * freqHz / sr
            val cw = cos(w)
            val sw = sin(w)
            val c2w = cos(2.0 * w)
            val s2w = sin(2.0 * w)
            val numRe = b0 + b1 * cw + b2 * c2w
            val numIm = -(b1 * sw + b2 * s2w)
            val denRe = 1.0 + a1 * cw + a2 * c2w
            val denIm = -(a1 * sw + a2 * s2w)
            val numSq = numRe * numRe + numIm * numIm
            val denSq = (denRe * denRe + denIm * denIm).coerceAtLeast(1e-18)
            return numSq / denSq
        }
    }

    companion object {
        const val DEFAULT_SAMPLE_RATE = 48000
        const val BAND_COUNT = 6
        const val MIN_GAIN = 0.5f
        const val MAX_GAIN = 3.0f
        const val MIN_EQ_DB = -6.0f
        const val MAX_EQ_DB = 6.0f
        const val MAX_BASS_DB = 4.5f
        const val MAX_VOICE_DB = 3.5f
        const val MIN_CEILING = 0.50f
        const val MAX_CEILING = 0.96f
        const val DEFAULT_CEILING = 0.92f
        const val EQ_Q = 1.0f

        val EQ_FREQUENCIES = floatArrayOf(100f, 250f, 1000f, 3000f, 6000f, 12000f)
        val EQ_LABELS = listOf("100 Hz", "250 Hz", "1 kHz", "3 kHz", "6 kHz", "12 kHz")
        val EQ_SHORT_LABELS = listOf("100", "250", "1k", "3k", "6k", "12k")

        fun linearToDb(linear: Float): Float =
            if (linear <= 1e-5f) -96f else (20.0 * log10(linear.toDouble())).toFloat().coerceIn(-96f, 24f)
    }
}
