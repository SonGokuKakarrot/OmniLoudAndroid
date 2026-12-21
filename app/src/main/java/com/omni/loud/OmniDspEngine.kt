package com.omni.loud

import kotlin.math.*

/**
 * Standalone mono/stereo float-PCM processor. Call process() from the RTC audio
 * callback after copying microphone samples into a FloatArray. This class does
 * not capture the microphone or hook Messenger by itself.
 */
class OmniDspEngine(sampleRate: Int = 48000) {
    data class Controls(
        var gain: Float = 1.7f,
        var eqDb: FloatArray = floatArrayOf(2f, 1f, 2f, 3f, 2f, 1f),
        var noiseGate: Float = 12f,       // 0..100
        var deEsser: Float = 20f,         // 0..100
        var bassBoost: Float = 10f,       // 0..100
        var limiterCeiling: Float = 0.92f // always bounded below full scale
    )
    val controls = Controls()
    private val frequencies = floatArrayOf(100f, 250f, 1000f, 3000f, 6000f, 12000f)
    private val filters = Array(6) { Biquad() }
    private val deEss = Biquad()
    private var envelope = 0f
    private var gateGain = 1f
    private var autoGain = 1f
    private val sr = sampleRate.coerceAtLeast(8000).toFloat()

    init { updateFilters() }

    /** Copies persisted overlay values into this engine before starting an RTC processing session. */
    fun loadSettings(context: android.content.Context) {
        controls.gain = OmniSettings.get(context, "gain", 1.7f).coerceIn(0.5f, 3f)
        for (i in 0 until 6) controls.eqDb[i] = OmniSettings.get(context, "eq$i", floatArrayOf(2f,1f,2f,3f,2f,1f)[i]).coerceIn(-6f, 6f)
        controls.bassBoost = OmniSettings.get(context, "bass", 10f).coerceIn(0f, 100f)
        controls.noiseGate = OmniSettings.get(context, "gate", 12f).coerceIn(0f, 100f)
        controls.deEsser = OmniSettings.get(context, "deess", 20f).coerceIn(0f, 100f)
        updateFilters()
    }

    /** Recomputes EQ coefficients after changing controls.eqDb or bassBoost. */
    fun updateFilters() {
        for (i in filters.indices) filters[i].peaking(sr, frequencies[i], 0.9f, controls.eqDb.getOrElse(i) { 0f })
        deEss.highPass(sr, 5200f, 0.707f)
    }

    /** In-place processing. Input/output samples must be normalized float PCM. */
    fun process(samples: FloatArray): FloatArray {
        if (samples.isEmpty()) return samples
        val gate = (controls.noiseGate.coerceIn(0f, 100f) / 100f)
        val de = controls.deEsser.coerceIn(0f, 100f) / 100f
        val targetGain = controls.gain.coerceIn(0.5f, 3f)
        val bass = controls.bassBoost.coerceIn(0f, 100f) / 100f
        val ceiling = controls.limiterCeiling.coerceIn(0.5f, 0.98f)
        val attack = 1f - exp(-1f / (0.008f * sr))
        val release = 1f - exp(-1f / (0.120f * sr))
        for (i in samples.indices) {
            var x = samples[i].coerceIn(-1.5f, 1.5f)
            // Broadband envelope used for a gentle gate and slow level rider.
            val absX = abs(x)
            envelope += (if (absX > envelope) attack else release) * (absX - envelope)
            val gateThreshold = 0.0008f + gate * 0.000055f
            val desiredGate = if (gate <= 0f || envelope >= gateThreshold) 1f else 0.12f
            gateGain += (if (desiredGate < gateGain) 0.015f else 0.0015f) * (desiredGate - gateGain)
            x *= gateGain

            // Six parametric bands. Low band receives a small additional bass shelf-like lift.
            for (f in filters) x = f.process(x)
            x *= 1f + 0.22f * bass

            // De-esser: attenuate only the detected high-frequency component when it is strong.
            val high = deEss.process(x)
            val highLevel = abs(high)
            val reduction = if (de > 0f && highLevel > 0.025f) min(0.65f, de * (highLevel - 0.025f) * 5f) else 0f
            x -= high * reduction

            // Slow automatic level rider, limited to +3 dB, then user gain.
            val desiredAuto = if (envelope > 0.0005f) (0.035f / envelope).coerceIn(1f, 1.4125f) else 1f
            autoGain += (if (desiredAuto < autoGain) 0.002f else 0.00025f) * (desiredAuto - autoGain)
            x *= autoGain * targetGain

            // Soft-knee saturator + hard safety ceiling; protects peaks from clipping.
            val driven = x / (1f + abs(x) * 0.35f)
            samples[i] = (driven / max(1f, abs(driven) / ceiling)).coerceIn(-ceiling, ceiling)
        }
        return samples
    }

    private class Biquad {
        private var b0=1f; private var b1=0f; private var b2=0f; private var a1=0f; private var a2=0f
        private var x1=0f; private var x2=0f; private var y1=0f; private var y2=0f
        fun peaking(sr: Float, freq: Float, q: Float, db: Float) {
            val a = 10.0.pow((db.coerceIn(-6f, 6f) / 40f).toDouble()).toFloat()
            val w = (2.0 * Math.PI * freq.coerceAtMost(sr * 0.45f) / sr).toFloat()
            val alpha = sin(w) / (2f*q); val c=cos(w)
            val aa=1f+alpha/a
            b0=(1f+alpha*a)/aa; b1=(-2f*c)/aa; b2=(1f-alpha*a)/aa
            a1=(-2f*c)/aa; a2=(1f-alpha/a)/aa
        }
        fun highPass(sr: Float, freq: Float, q: Float) {
            val w=(2.0*Math.PI*freq.coerceAtMost(sr*0.45f)/sr).toFloat(); val c=cos(w); val alpha=sin(w)/(2f*q); val a0=1f+alpha
            b0=((1f+c)/2f)/a0; b1=(-(1f+c))/a0; b2=((1f+c)/2f)/a0; a1=(-2f*c)/a0; a2=(1f-alpha)/a0
        }
        fun process(x: Float): Float { val y=b0*x+b1*x1+b2*x2-a1*y1-a2*y2; x2=x1; x1=x; y2=y1; y1=y; return y }
    }
}
