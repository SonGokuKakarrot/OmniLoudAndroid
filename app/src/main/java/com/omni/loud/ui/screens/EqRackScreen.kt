package com.omni.loud.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.omni.loud.OmniDspEngine
import com.omni.loud.OmniPreset
import com.omni.loud.OmniState
import com.omni.loud.ui.components.FrequencyResponseCard
import com.omni.loud.ui.components.PresetPillRow
import com.omni.loud.ui.components.RackSliderRow
import com.omni.loud.ui.components.VerticalEqFader
import com.omni.loud.ui.theme.OmniColors

@Composable
fun EqRackScreen(
    state: OmniState,
    onSelectPreset: (OmniPreset) -> Unit,
    onGainChange: (Float) -> Unit,
    onEqBandChange: (Int, Float) -> Unit,
    onVoiceChange: (Float) -> Unit,
    onBassChange: (Float) -> Unit,
    onGateChange: (Float) -> Unit,
    onDeEssChange: (Float) -> Unit,
    onToggleAgc: (Boolean) -> Unit,
    onToggleClipGuard: (Boolean) -> Unit,
    onCeilingChange: (Float) -> Unit,
    onResetDefaults: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "EQ & Voice DSP Rack",
                        style = MaterialTheme.typography.headlineMedium,
                        color = OmniColors.TextPrimary
                    )
                    Text(
                        text = "Live-synced with floating overlay · Persisted locally",
                        style = MaterialTheme.typography.bodySmall,
                        color = OmniColors.TextSecondary
                    )
                }
                IconButton(
                    onClick = onResetDefaults,
                    modifier = Modifier.testTag("reset_defaults_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Reset DSP defaults",
                        tint = OmniColors.Cyan
                    )
                }
            }
        }

        item {
            PresetPillRow(
                activePreset = state.activePreset,
                onSelectPreset = onSelectPreset
            )
        }

        item {
            FrequencyResponseCard(state = state, heightDp = 160)
        }

        // 6-Band Vertical Parametric EQ Rack
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(OmniColors.RackSurface)
                    .border(1.dp, OmniColors.Hairline, RoundedCornerShape(18.dp))
                    .padding(horizontal = 10.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "6-BAND PEAKING EQUALIZER",
                        style = MaterialTheme.typography.labelSmall,
                        color = OmniColors.TextSecondary
                    )
                    Text(
                        text = "Q 1.0 · -6 to +6 dB",
                        style = MaterialTheme.typography.labelSmall,
                        color = OmniColors.TextMuted
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    OmniDspEngine.EQ_SHORT_LABELS.forEachIndexed { index, shortLabel ->
                        VerticalEqFader(
                            label = shortLabel,
                            db = state.eqDb.getOrElse(index) { 0f },
                            accent = if (index < 2) OmniColors.Violet else OmniColors.Cyan,
                            enabled = state.masterEnabled,
                            onDbChange = { onEqBandChange(index, it) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Controlled Gain & Voice Processing Rack
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(OmniColors.RackSurface)
                    .border(1.dp, OmniColors.Hairline, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "GAIN STAGING & VOICE SCULPTING",
                    style = MaterialTheme.typography.labelSmall,
                    color = OmniColors.TextSecondary
                )
                RackSliderRow(
                    title = "Microphone Gain",
                    subtitle = "Safely bounded (-6.0 to +9.5 dB)",
                    valueText = "${"%.2f".format(state.gain)}× (${"%+.1f".format(OmniDspEngine.linearToDb(state.gain))} dB)",
                    value = state.gain,
                    range = OmniDspEngine.MIN_GAIN..OmniDspEngine.MAX_GAIN,
                    accent = OmniColors.Cyan,
                    enabled = state.masterEnabled,
                    onValueChange = onGainChange
                )
                RackSliderRow(
                    title = "Voice Enhancement",
                    subtitle = "70 Hz rumble HPF + 2.4 kHz speech presence",
                    valueText = "${state.voiceEnhance.toInt()}%",
                    value = state.voiceEnhance,
                    range = 0f..100f,
                    accent = OmniColors.Cyan,
                    enabled = state.masterEnabled,
                    onValueChange = onVoiceChange
                )
                RackSliderRow(
                    title = "Bass Enhancement",
                    subtitle = "True 110 Hz RBJ low-shelf (up to +4.5 dB)",
                    valueText = "${state.bassBoost.toInt()}%",
                    value = state.bassBoost,
                    range = 0f..100f,
                    accent = OmniColors.Violet,
                    enabled = state.masterEnabled,
                    onValueChange = onBassChange
                )
                RackSliderRow(
                    title = "Noise Gate",
                    subtitle = "Hysteresis threshold + 45 ms hold timer",
                    valueText = "${state.noiseGate.toInt()}%",
                    value = state.noiseGate,
                    range = 0f..100f,
                    accent = OmniColors.Amber,
                    enabled = state.masterEnabled,
                    onValueChange = onGateChange
                )
                RackSliderRow(
                    title = "De-Esser",
                    subtitle = "Dynamic 5.4 kHz split-band sibilance cut",
                    valueText = "${state.deEsser.toInt()}%",
                    value = state.deEsser,
                    range = 0f..100f,
                    accent = OmniColors.Amber,
                    enabled = state.masterEnabled,
                    onValueChange = onDeEssChange
                )
            }
        }

        // Dynamics Protection Switches
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(OmniColors.RackSurface)
                    .border(1.dp, OmniColors.Hairline, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "AUTOMATIC LEVELING & PROTECTION",
                    style = MaterialTheme.typography.labelSmall,
                    color = OmniColors.TextSecondary
                )

                // AGC Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(OmniColors.ConsoleBay)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.AutoGraph,
                        contentDescription = null,
                        tint = OmniColors.Cyan,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Automatic Level (AGC)",
                            style = MaterialTheme.typography.titleSmall,
                            color = OmniColors.TextPrimary
                        )
                        Text(
                            text = "Targets -18 dBFS speech · Clamped ±6 dB · Freezes on silence",
                            style = MaterialTheme.typography.bodySmall,
                            color = OmniColors.TextMuted
                        )
                    }
                    Switch(
                        checked = state.agcEnabled,
                        onCheckedChange = onToggleAgc,
                        modifier = Modifier.testTag("agc_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = OmniColors.Obsidian,
                            checkedTrackColor = OmniColors.Cyan
                        )
                    )
                }

                // Clip Guard Toggle + Ceiling
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(OmniColors.ConsoleBay)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = OmniColors.Emerald,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Clipping Protection & Limiter",
                                style = MaterialTheme.typography.titleSmall,
                                color = OmniColors.TextPrimary
                            )
                            Text(
                                text = "Soft-knee tanh saturation + safety peak ceiling",
                                style = MaterialTheme.typography.bodySmall,
                                color = OmniColors.TextMuted
                            )
                        }
                        Switch(
                            checked = state.clippingProtection,
                            onCheckedChange = onToggleClipGuard,
                            modifier = Modifier.testTag("clip_guard_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = OmniColors.Obsidian,
                                checkedTrackColor = OmniColors.Emerald
                            )
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "LIMITER CEILING",
                            style = MaterialTheme.typography.labelSmall,
                            color = OmniColors.TextSecondary
                        )
                        Text(
                            text = "${"%.2f".format(state.limiterCeiling)} (${"%.1f".format(OmniDspEngine.linearToDb(state.limiterCeiling))} dBFS)",
                            style = MaterialTheme.typography.labelSmall,
                            color = OmniColors.Emerald
                        )
                    }
                    Slider(
                        value = state.limiterCeiling,
                        onValueChange = onCeilingChange,
                        valueRange = OmniDspEngine.MIN_CEILING..OmniDspEngine.MAX_CEILING,
                        enabled = state.clippingProtection,
                        colors = SliderDefaults.colors(
                            thumbColor = OmniColors.Emerald,
                            activeTrackColor = OmniColors.Emerald,
                            inactiveTrackColor = OmniColors.ElevatedBay
                        )
                    )
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}
