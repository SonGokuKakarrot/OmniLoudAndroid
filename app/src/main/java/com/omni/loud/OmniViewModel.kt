package com.omni.loud

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Shared ViewModel bridging persistent [OmniSettings], [OmniOverlayService] status,
 * and the local [OmniAudioMonitor] DSP test bench.
 */
class OmniViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val dspEngine = OmniDspEngine(OmniDspEngine.DEFAULT_SAMPLE_RATE)
    private val monitor = OmniAudioMonitor(dspEngine)

    val settingsState: StateFlow<OmniState> = OmniSettings.state
    val overlayRunning: StateFlow<Boolean> = OmniOverlayService.isRunning
    val monitorSnapshot: StateFlow<MonitorSnapshot> = monitor.snapshot

    init {
        val loaded = OmniSettings.ensureLoaded(appContext)
        dspEngine.applyState(loaded)
        viewModelScope.launch {
            OmniSettings.state.collect { state ->
                monitor.updateSettings(state)
            }
        }
    }

    fun setMasterEnabled(enabled: Boolean) = OmniSettings.setMasterEnabled(appContext, enabled)
    fun applyPreset(preset: OmniPreset) = OmniSettings.applyPreset(appContext, preset)
    fun setGain(gain: Float) = OmniSettings.setGain(appContext, gain)
    fun setEqBand(index: Int, db: Float) = OmniSettings.setEqBand(appContext, index, db)
    fun setVoiceEnhance(value: Float) = OmniSettings.setVoiceEnhance(appContext, value)
    fun setBassBoost(value: Float) = OmniSettings.setBassBoost(appContext, value)
    fun setNoiseGate(value: Float) = OmniSettings.setNoiseGate(appContext, value)
    fun setDeEsser(value: Float) = OmniSettings.setDeEsser(appContext, value)
    fun setAgcEnabled(enabled: Boolean) = OmniSettings.setAgcEnabled(appContext, enabled)
    fun setClippingProtection(enabled: Boolean) = OmniSettings.setClippingProtection(appContext, enabled)
    fun setLimiterCeiling(ceiling: Float) = OmniSettings.setLimiterCeiling(appContext, ceiling)
    fun resetDefaults() = OmniSettings.resetDefaults(appContext)

    fun startOverlay() = OmniOverlayService.start(appContext)
    fun stopOverlay() = OmniOverlayService.stop(appContext)

    fun startSyntheticTest() = monitor.startSynthetic()
    fun startLiveMicTest() = monitor.startLiveMic()
    fun stopMonitor() = monitor.stop()

    override fun onCleared() {
        monitor.release()
        super.onCleared()
    }
}
