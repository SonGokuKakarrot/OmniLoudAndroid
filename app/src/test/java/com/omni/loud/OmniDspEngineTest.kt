package com.omni.loud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

class OmniDspEngineTest {

    private fun sineWave(freqHz: Double, amplitude: Double, samples: Int, sampleRate: Int = 48000): FloatArray =
        FloatArray(samples) { i ->
            (amplitude * sin(2.0 * PI * freqHz * i / sampleRate)).toFloat()
        }

    private fun rms(buffer: FloatArray, start: Int = buffer.size / 4): Double {
        var sum = 0.0
        val count = (buffer.size - start).coerceAtLeast(1)
        for (i in start until buffer.size) {
            sum += buffer[i].toDouble() * buffer[i].toDouble()
        }
        return sqrt(sum / count)
    }

    private fun peak(buffer: FloatArray): Float {
        var p = 0f
        for (s in buffer) {
            val a = abs(s)
            if (a > p) p = a
        }
        return p
    }

    private fun flatEngine(gain: Float = 1f, master: Boolean = true): OmniDspEngine =
        OmniDspEngine(48000).apply {
            applyState(
                OmniState(
                    masterEnabled = master,
                    gain = gain,
                    eqDb = List(OmniDspEngine.BAND_COUNT) { 0f },
                    voiceEnhance = 0f,
                    bassBoost = 0f,
                    noiseGate = 0f,
                    deEsser = 0f,
                    agcEnabled = false,
                    clippingProtection = true,
                    limiterCeiling = 0.92f
                )
            )
            resetState()
        }

    @Test
    fun masterBypass_returnsDrySignalUnchanged() {
        val engine = flatEngine(gain = 3.0f, master = false)
        val input = sineWave(1000.0, 0.25, 4800)
        val expected = input.copyOf()

        engine.process(input)

        for (i in expected.indices) {
            assertEquals(expected[i], input[i], 1e-4f)
        }
        assertEquals(0f, engine.telemetry.gainReductionDb, 1e-4f)
    }

    @Test
    fun gainStaging_scalesSignalAndClampsUnsafeGain() {
        val engine = flatEngine(gain = 2.0f)
        val input = sineWave(1000.0, 0.1, 4800)
        val dryRms = rms(input)

        engine.process(input)
        val wetRms = rms(input)
        assertEquals(2.0, wetRms / dryRms, 0.08)

        // Attempt unsafe gain > MAX_GAIN
        engine.applyState(OmniState(gain = 99f, eqDb = List(6) { 0f }))
        assertEquals(OmniDspEngine.MAX_GAIN, engine.controls.gain, 1e-5f)

        // Attempt negative/zero gain < MIN_GAIN
        engine.applyState(OmniState(gain = -5f, eqDb = List(6) { 0f }))
        assertEquals(OmniDspEngine.MIN_GAIN, engine.controls.gain, 1e-5f)
    }

    @Test
    fun sixBandEq_boostsAndCutsTargetBandsAccurately() {
        val bands = OmniDspEngine.EQ_FREQUENCIES
        val boostEngine = OmniDspEngine(48000).apply {
            applyState(
                OmniState(
                    gain = 1f,
                    eqDb = listOf(6f, 0f, -6f, 0f, 6f, 0f),
                    voiceEnhance = 0f,
                    bassBoost = 0f,
                    noiseGate = 0f,
                    deEsser = 0f,
                    agcEnabled = false,
                    clippingProtection = false
                )
            )
        }

        // Exact mathematical frequency response check
        assertTrue("100 Hz should be boosted ~+6 dB", boostEngine.magnitudeResponseDb(bands[0]) > 5.0f)
        assertTrue("1 kHz should be cut ~-6 dB", boostEngine.magnitudeResponseDb(bands[2]) < -5.0f)
        assertTrue("6 kHz should be boosted ~+6 dB", boostEngine.magnitudeResponseDb(bands[4]) > 5.0f)

        // Time-domain sine-wave RMS verification
        val low = sineWave(100.0, 0.1, 12000)
        val lowDry = rms(low)
        boostEngine.resetState()
        boostEngine.process(low)
        val lowWet = rms(low)
        assertTrue("100 Hz sine RMS should increase significantly", lowWet > lowDry * 1.7)

        val mid = sineWave(1000.0, 0.2, 12000)
        val midDry = rms(mid)
        boostEngine.resetState()
        boostEngine.process(mid)
        val midWet = rms(mid)
        assertTrue("1 kHz sine RMS should decrease significantly", midWet < midDry * 0.6)
    }

    @Test
    fun bassEnhancement_usesLowShelfNotBroadbandGain() {
        val engine = OmniDspEngine(48000).apply {
            applyState(
                OmniState(
                    gain = 1f,
                    eqDb = List(6) { 0f },
                    voiceEnhance = 0f,
                    bassBoost = 100f,
                    noiseGate = 0f,
                    deEsser = 0f,
                    agcEnabled = false,
                    clippingProtection = false
                )
            )
        }

        val lowDb = engine.magnitudeResponseDb(80f)
        val highDb = engine.magnitudeResponseDb(3000f)
        assertTrue("Low shelf at 80 Hz should boost > +3 dB (was $lowDb)", lowDb > 3.0f)
        assertTrue("Low shelf should leave 3 kHz near 0 dB (was $highDb)", abs(highDb) < 0.5f)
    }

    @Test
    fun voiceEnhancement_cutsSubBassRumbleAndLiftsSpeechPresence() {
        val engine = OmniDspEngine(48000).apply {
            applyState(
                OmniState(
                    gain = 1f,
                    eqDb = List(6) { 0f },
                    voiceEnhance = 100f,
                    bassBoost = 0f,
                    noiseGate = 0f,
                    deEsser = 0f,
                    agcEnabled = false,
                    clippingProtection = false
                )
            )
        }

        val subDb = engine.magnitudeResponseDb(30f)
        val presenceDb = engine.magnitudeResponseDb(2400f)
        assertTrue("30 Hz rumble should be attenuated (was $subDb)", subDb < -6.0f)
        assertTrue("2.4 kHz presence should be boosted (was $presenceDb)", presenceDb > 2.5f)
    }

    @Test
    fun noiseGate_attenuatesQuietNoiseAndPassesSpeech() {
        val engine = flatEngine(gain = 1f).apply {
            applyState(
                OmniState(
                    gain = 1f,
                    eqDb = List(6) { 0f },
                    voiceEnhance = 0f,
                    bassBoost = 0f,
                    noiseGate = 85f,
                    deEsser = 0f,
                    agcEnabled = false,
                    clippingProtection = true
                )
            )
            resetState()
        }

        // Feed low-level hiss long enough for hold & release
        val noise = sineWave(500.0, 0.004, 24000)
        val noiseDry = rms(noise, start = 18000)
        engine.process(noise)
        val noiseWet = rms(noise, start = 18000)
        assertTrue("Noise gate should close on low hiss", noiseWet < noiseDry * 0.25)
        assertFalse("Gate telemetry should report closed", engine.telemetry.gateOpen)

        // Feed normal speech amplitude
        val speech = sineWave(440.0, 0.25, 12000)
        val speechDry = rms(speech, start = 6000)
        engine.process(speech)
        val speechWet = rms(speech, start = 6000)
        assertTrue("Noise gate should open for speech", speechWet > speechDry * 0.85)
        assertTrue("Gate telemetry should report open", engine.telemetry.gateOpen)
    }

    @Test
    fun deEsser_reducesLoudHighFrequencySibilanceMoreThanMidBand() {
        val engine = flatEngine(gain = 1f).apply {
            applyState(
                OmniState(
                    gain = 1f,
                    eqDb = List(6) { 0f },
                    voiceEnhance = 0f,
                    bassBoost = 0f,
                    noiseGate = 0f,
                    deEsser = 100f,
                    agcEnabled = false,
                    clippingProtection = false
                )
            )
        }

        val sib = sineWave(6800.0, 0.35, 12000)
        val sibDry = rms(sib)
        engine.resetState()
        engine.process(sib)
        val sibRatio = rms(sib) / sibDry
        assertTrue("De-esser should report reduction on sibilance", engine.telemetry.deEssReductionDb > 1.5f)

        val mid = sineWave(900.0, 0.35, 12000)
        val midDry = rms(mid)
        engine.resetState()
        engine.process(mid)
        val midRatio = rms(mid) / midDry

        assertTrue("De-esser should attenuate 6.8 kHz ($sibRatio) more than 900 Hz ($midRatio)", sibRatio < midRatio * 0.78)
    }

    @Test
    fun agc_boostsQuietSpeechSmoothlyWithinSafeCap() {
        val engine = flatEngine(gain = 1f).apply {
            applyState(
                OmniState(
                    gain = 1f,
                    eqDb = List(6) { 0f },
                    voiceEnhance = 0f,
                    bassBoost = 0f,
                    noiseGate = 0f,
                    deEsser = 0f,
                    agcEnabled = true,
                    clippingProtection = true
                )
            )
            resetState()
        }

        val quiet = sineWave(1000.0, 0.04, 48000) // 1 second quiet tone
        val dryRms = rms(quiet, start = 36000)
        engine.process(quiet)
        val wetRms = rms(quiet, start = 36000)

        assertTrue("AGC should lift quiet speech (dry=$dryRms, wet=$wetRms)", wetRms > dryRms * 1.4)
        assertTrue("AGC gain must stay <= +6.1 dB", engine.telemetry.agcGainDb <= 6.1f)
    }

    @Test
    fun clippingProtection_enforcesCeilingAndBlocksNaN() {
        val ceiling = 0.88f
        val engine = OmniDspEngine(48000).apply {
            applyState(
                OmniState(
                    gain = OmniDspEngine.MAX_GAIN,
                    eqDb = List(6) { OmniDspEngine.MAX_EQ_DB },
                    voiceEnhance = 100f,
                    bassBoost = 100f,
                    noiseGate = 0f,
                    deEsser = 0f,
                    agcEnabled = true,
                    clippingProtection = true,
                    limiterCeiling = ceiling
                )
            )
            resetState()
        }

        val extreme = sineWave(1000.0, 1.5, 9600)
        extreme[100] = Float.NaN
        extreme[200] = Float.POSITIVE_INFINITY
        extreme[300] = Float.NEGATIVE_INFINITY

        engine.process(extreme)

        assertTrue("Output peak must never exceed ceiling ($ceiling)", peak(extreme) <= ceiling + 1e-5f)
        assertTrue("Limiter must report clipping/limiting activity", engine.telemetry.wasClipped)
        assertTrue("Limiter must report positive gain reduction", engine.telemetry.gainReductionDb > 0f)
        for (sample in extreme) {
            assertTrue("All output samples must be finite", sample.isFinite())
        }
    }

    @Test
    fun presets_stayWithinSafeBounds() {
        listOf(OmniPreset.CALM, OmniPreset.LOUD, OmniPreset.MAX).forEach { preset ->
            val s = OmniSettings.presetState(preset)
            assertTrue("${preset.label} gain safe", s.gain in OmniDspEngine.MIN_GAIN..OmniDspEngine.MAX_GAIN)
            assertTrue("${preset.label} clip guard enabled", s.clippingProtection)
            assertTrue("${preset.label} ceiling safe", s.limiterCeiling in OmniDspEngine.MIN_CEILING..OmniDspEngine.MAX_CEILING)
            s.eqDb.forEach { db ->
                assertTrue("${preset.label} EQ band safe ($db)", db in OmniDspEngine.MIN_EQ_DB..OmniDspEngine.MAX_EQ_DB)
            }
        }
    }
}
