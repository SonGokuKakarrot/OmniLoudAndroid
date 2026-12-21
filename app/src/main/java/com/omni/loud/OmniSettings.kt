package com.omni.loud

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class OmniPreset(val label: String) {
    CALM("CALM"),
    LOUD("LOUD"),
    MAX("MAX"),
    CUSTOM("CUSTOM")
}

data class OmniState(
    val masterEnabled: Boolean = true,
    val activePreset: OmniPreset = OmniPreset.LOUD,
    val gain: Float = 1.65f,
    val eqDb: List<Float> = listOf(1.5f, 1.0f, 2.0f, 3.0f, 2.0f, 1.0f),
    val voiceEnhance: Float = 50f,
    val bassBoost: Float = 20f,
    val noiseGate: Float = 25f,
    val deEsser: Float = 30f,
    val agcEnabled: Boolean = true,
    val clippingProtection: Boolean = true,
    val limiterCeiling: Float = OmniDspEngine.DEFAULT_CEILING,
    val overlayExpanded: Boolean = true,
    val overlayX: Int = 24,
    val overlayY: Int = 220
)

/**
 * Shared persistent settings store backed by SharedPreferences and a live [StateFlow].
 * Both [MainActivity] and [OmniOverlayService] observe [state] so slider, preset,
 * power, and position updates stay synchronized in real time and survive restarts.
 */
object OmniSettings {
    private const val PREF_NAME = "omni_loud_settings_v2"

    private const val KEY_MASTER = "master_enabled"
    private const val KEY_PRESET = "active_preset"
    private const val KEY_GAIN = "gain"
    private const val KEY_VOICE = "voice_enhance"
    private const val KEY_BASS = "bass_boost"
    private const val KEY_GATE = "noise_gate"
    private const val KEY_DEESS = "de_esser"
    private const val KEY_AGC = "agc_enabled"
    private const val KEY_CLIP_GUARD = "clip_guard"
    private const val KEY_CEILING = "limiter_ceiling"
    private const val KEY_OVERLAY_EXPANDED = "overlay_expanded"
    private const val KEY_OVERLAY_X = "overlay_x"
    private const val KEY_OVERLAY_Y = "overlay_y"

    @Volatile
    private var initialized = false

    private val _state = MutableStateFlow(OmniState())
    val state: StateFlow<OmniState> = _state.asStateFlow()

    /** Safe, speech-calibrated presets (no extreme/damaging browser gain values). */
    fun presetState(preset: OmniPreset, current: OmniState = _state.value): OmniState = when (preset) {
        OmniPreset.CALM -> current.copy(
            activePreset = OmniPreset.CALM,
            gain = 1.15f,
            eqDb = listOf(0.0f, 0.5f, 1.5f, 2.0f, 1.0f, 0.0f),
            voiceEnhance = 25f,
            bassBoost = 5f,
            noiseGate = 15f,
            deEsser = 25f,
            agcEnabled = true,
            clippingProtection = true,
            limiterCeiling = 0.90f
        )
        OmniPreset.LOUD -> current.copy(
            activePreset = OmniPreset.LOUD,
            gain = 1.65f,
            eqDb = listOf(1.5f, 1.0f, 2.0f, 3.0f, 2.0f, 1.0f),
            voiceEnhance = 50f,
            bassBoost = 20f,
            noiseGate = 25f,
            deEsser = 30f,
            agcEnabled = true,
            clippingProtection = true,
            limiterCeiling = 0.92f
        )
        OmniPreset.MAX -> current.copy(
            activePreset = OmniPreset.MAX,
            gain = 2.35f,
            eqDb = listOf(2.5f, 1.5f, 2.5f, 4.0f, 2.5f, 1.5f),
            voiceEnhance = 75f,
            bassBoost = 35f,
            noiseGate = 35f,
            deEsser = 40f,
            agcEnabled = true,
            clippingProtection = true,
            limiterCeiling = 0.94f
        )
        OmniPreset.CUSTOM -> current.copy(activePreset = OmniPreset.CUSTOM)
    }

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun ensureLoaded(context: Context): OmniState {
        if (!initialized) {
            synchronized(this) {
                if (!initialized) {
                    _state.value = readFromPrefs(prefs(context))
                    initialized = true
                }
            }
        }
        return _state.value
    }

    fun loadSnapshot(context: Context): OmniState = ensureLoaded(context)

    fun update(context: Context, transform: (OmniState) -> OmniState) {
        val current = ensureLoaded(context)
        val raw = transform(current)
        val sanitized = raw.copy(
            gain = raw.gain.coerceIn(OmniDspEngine.MIN_GAIN, OmniDspEngine.MAX_GAIN),
            eqDb = List(OmniDspEngine.BAND_COUNT) { i ->
                raw.eqDb.getOrElse(i) { 0f }.coerceIn(OmniDspEngine.MIN_EQ_DB, OmniDspEngine.MAX_EQ_DB)
            },
            voiceEnhance = raw.voiceEnhance.coerceIn(0f, 100f),
            bassBoost = raw.bassBoost.coerceIn(0f, 100f),
            noiseGate = raw.noiseGate.coerceIn(0f, 100f),
            deEsser = raw.deEsser.coerceIn(0f, 100f),
            limiterCeiling = raw.limiterCeiling.coerceIn(OmniDspEngine.MIN_CEILING, OmniDspEngine.MAX_CEILING)
        )
        _state.value = sanitized
        writeToPrefs(prefs(context), sanitized)
    }

    fun applyPreset(context: Context, preset: OmniPreset) {
        update(context) { presetState(preset, it) }
    }

    fun setMasterEnabled(context: Context, enabled: Boolean) {
        update(context) { it.copy(masterEnabled = enabled) }
    }

    fun setGain(context: Context, gain: Float) {
        update(context) { it.copy(gain = gain, activePreset = OmniPreset.CUSTOM) }
    }

    fun setEqBand(context: Context, index: Int, db: Float) {
        if (index !in 0 until OmniDspEngine.BAND_COUNT) return
        update(context) { state ->
            val updated = state.eqDb.toMutableList()
            updated[index] = db
            state.copy(eqDb = updated, activePreset = OmniPreset.CUSTOM)
        }
    }

    fun setVoiceEnhance(context: Context, value: Float) {
        update(context) { it.copy(voiceEnhance = value, activePreset = OmniPreset.CUSTOM) }
    }

    fun setBassBoost(context: Context, value: Float) {
        update(context) { it.copy(bassBoost = value, activePreset = OmniPreset.CUSTOM) }
    }

    fun setNoiseGate(context: Context, value: Float) {
        update(context) { it.copy(noiseGate = value, activePreset = OmniPreset.CUSTOM) }
    }

    fun setDeEsser(context: Context, value: Float) {
        update(context) { it.copy(deEsser = value, activePreset = OmniPreset.CUSTOM) }
    }

    fun setAgcEnabled(context: Context, enabled: Boolean) {
        update(context) { it.copy(agcEnabled = enabled, activePreset = OmniPreset.CUSTOM) }
    }

    fun setClippingProtection(context: Context, enabled: Boolean) {
        update(context) { it.copy(clippingProtection = enabled) }
    }

    fun setLimiterCeiling(context: Context, ceiling: Float) {
        update(context) { it.copy(limiterCeiling = ceiling) }
    }

    fun setOverlayExpanded(context: Context, expanded: Boolean) {
        update(context) { it.copy(overlayExpanded = expanded) }
    }

    fun setOverlayPosition(context: Context, x: Int, y: Int) {
        update(context) { it.copy(overlayX = x, overlayY = y) }
    }

    fun resetDefaults(context: Context) {
        update(context) {
            presetState(OmniPreset.LOUD, OmniState()).copy(
                overlayExpanded = it.overlayExpanded,
                overlayX = it.overlayX,
                overlayY = it.overlayY
            )
        }
    }

    private fun readFromPrefs(p: SharedPreferences): OmniState {
        val presetName = p.getString(KEY_PRESET, OmniPreset.LOUD.name) ?: OmniPreset.LOUD.name
        val preset = OmniPreset.entries.firstOrNull { it.name == presetName } ?: OmniPreset.LOUD
        val eqDefaults = listOf(1.5f, 1.0f, 2.0f, 3.0f, 2.0f, 1.0f)
        val eq = List(OmniDspEngine.BAND_COUNT) { i ->
            p.getFloat("eq$i", eqDefaults[i]).coerceIn(OmniDspEngine.MIN_EQ_DB, OmniDspEngine.MAX_EQ_DB)
        }
        return OmniState(
            masterEnabled = p.getBoolean(KEY_MASTER, true),
            activePreset = preset,
            gain = p.getFloat(KEY_GAIN, 1.65f).coerceIn(OmniDspEngine.MIN_GAIN, OmniDspEngine.MAX_GAIN),
            eqDb = eq,
            voiceEnhance = p.getFloat(KEY_VOICE, 50f).coerceIn(0f, 100f),
            bassBoost = p.getFloat(KEY_BASS, 20f).coerceIn(0f, 100f),
            noiseGate = p.getFloat(KEY_GATE, 25f).coerceIn(0f, 100f),
            deEsser = p.getFloat(KEY_DEESS, 30f).coerceIn(0f, 100f),
            agcEnabled = p.getBoolean(KEY_AGC, true),
            clippingProtection = p.getBoolean(KEY_CLIP_GUARD, true),
            limiterCeiling = p.getFloat(KEY_CEILING, OmniDspEngine.DEFAULT_CEILING)
                .coerceIn(OmniDspEngine.MIN_CEILING, OmniDspEngine.MAX_CEILING),
            overlayExpanded = p.getBoolean(KEY_OVERLAY_EXPANDED, true),
            overlayX = p.getInt(KEY_OVERLAY_X, 24),
            overlayY = p.getInt(KEY_OVERLAY_Y, 220)
        )
    }

    private fun writeToPrefs(p: SharedPreferences, s: OmniState) {
        p.edit().apply {
            putBoolean(KEY_MASTER, s.masterEnabled)
            putString(KEY_PRESET, s.activePreset.name)
            putFloat(KEY_GAIN, s.gain)
            for (i in 0 until OmniDspEngine.BAND_COUNT) {
                putFloat("eq$i", s.eqDb.getOrElse(i) { 0f })
            }
            putFloat(KEY_VOICE, s.voiceEnhance)
            putFloat(KEY_BASS, s.bassBoost)
            putFloat(KEY_GATE, s.noiseGate)
            putFloat(KEY_DEESS, s.deEsser)
            putBoolean(KEY_AGC, s.agcEnabled)
            putBoolean(KEY_CLIP_GUARD, s.clippingProtection)
            putFloat(KEY_CEILING, s.limiterCeiling)
            putBoolean(KEY_OVERLAY_EXPANDED, s.overlayExpanded)
            putInt(KEY_OVERLAY_X, s.overlayX)
            putInt(KEY_OVERLAY_Y, s.overlayY)
        }.apply()
    }
}
