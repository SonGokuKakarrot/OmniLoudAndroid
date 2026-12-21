package com.omni.loud.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.omni.loud.MonitorMode
import com.omni.loud.MonitorSnapshot
import com.omni.loud.OmniPreset
import com.omni.loud.OmniState
import com.omni.loud.R
import com.omni.loud.ui.components.FrequencyResponseCard
import com.omni.loud.ui.components.PresetPillRow
import com.omni.loud.ui.components.StudioMeterBar
import com.omni.loud.ui.components.WaveformScope
import com.omni.loud.ui.theme.OmniColors

@Composable
fun ConsoleScreen(
    state: OmniState,
    monitor: MonitorSnapshot,
    overlayRunning: Boolean,
    hasOverlayPermission: Boolean,
    hasMicPermission: Boolean,
    hasNotificationPermission: Boolean,
    onToggleMaster: (Boolean) -> Unit,
    onSelectPreset: (OmniPreset) -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onStartOverlay: () -> Unit,
    onStopOverlay: () -> Unit,
    onStartSyntheticTest: () -> Unit,
    onStartMicTest: () -> Unit,
    onStopMonitor: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Header Card
        item {
            HeroConsoleCard(
                state = state,
                overlayRunning = overlayRunning,
                onToggleMaster = onToggleMaster
            )
        }

        // Honest Android Sandbox Notice Banner
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = OmniColors.AmberDim.copy(alpha = 0.65f),
                border = androidx.compose.foundation.BorderStroke(1.dp, OmniColors.Amber.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = OmniColors.Amber,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Messenger mic stream not hooked",
                            style = MaterialTheme.typography.titleSmall,
                            color = OmniColors.Amber
                        )
                        Text(
                            text = "Android sandboxing prevents an overlay from modifying another app's microphone. Controls sync live to the DSP bench & floating panel; Messenger requires a native RTC integration build (see Messenger tab).",
                            style = MaterialTheme.typography.bodySmall,
                            color = OmniColors.TextPrimary.copy(alpha = 0.88f)
                        )
                    }
                }
            }
        }

        // Floating Overlay Launch Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(OmniColors.RackSurface)
                    .border(1.dp, OmniColors.Hairline, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "FLOATING OVERLAY PANEL",
                            style = MaterialTheme.typography.labelSmall,
                            color = OmniColors.TextSecondary
                        )
                        Text(
                            text = if (overlayRunning) "Active over other apps" else "Ready to launch over Messenger",
                            style = MaterialTheme.typography.titleMedium,
                            color = OmniColors.TextPrimary
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (overlayRunning) OmniColors.EmeraldDim else OmniColors.ConsoleBay
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (overlayRunning) OmniColors.Emerald else OmniColors.TextMuted)
                            )
                            Text(
                                text = if (overlayRunning) "LIVE" else "OFF",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (overlayRunning) OmniColors.Emerald else OmniColors.TextMuted
                            )
                        }
                    }
                }

                // Permission Chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PermissionBadge(
                        icon = Icons.Rounded.Layers,
                        label = "Overlay",
                        granted = hasOverlayPermission,
                        onClick = onRequestOverlayPermission,
                        modifier = Modifier.weight(1f)
                    )
                    PermissionBadge(
                        icon = Icons.Rounded.NotificationsActive,
                        label = "Alerts",
                        granted = hasNotificationPermission,
                        onClick = onRequestNotificationPermission,
                        modifier = Modifier.weight(1f)
                    )
                    PermissionBadge(
                        icon = Icons.Rounded.Mic,
                        label = "Mic Test",
                        granted = hasMicPermission,
                        onClick = onStartMicTest,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (!overlayRunning) {
                    Button(
                        onClick = {
                            if (hasOverlayPermission) onStartOverlay() else onRequestOverlayPermission()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("launch_overlay_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = OmniColors.Cyan,
                            contentColor = OmniColors.Obsidian
                        )
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (hasOverlayPermission) "Launch Floating Panel" else "Grant Overlay Permission",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                } else {
                    OutlinedButton(
                        onClick = onStopOverlay,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("stop_overlay_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = androidx.compose.foundation.BorderStroke(1.2.dp, OmniColors.Rose),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = OmniColors.Rose)
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Stop Floating Panel", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Quick Presets
        item {
            PresetPillRow(
                activePreset = state.activePreset,
                onSelectPreset = onSelectPreset
            )
        }

        // Live Frequency Response Graph
        item {
            FrequencyResponseCard(state = state, heightDp = 148)
        }

        // Real-Time Local DSP Test Bench
        item {
            LocalDspBenchCard(
                monitor = monitor,
                onStartSynthetic = onStartSyntheticTest,
                onStartMic = onStartMicTest,
                onStop = onStopMonitor
            )
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun HeroConsoleCard(
    state: OmniState,
    overlayRunning: Boolean,
    onToggleMaster: (Boolean) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        if (state.masterEnabled) OmniColors.Cyan.copy(alpha = 0.22f) else OmniColors.Violet.copy(alpha = 0.12f),
                        OmniColors.RackSurface
                    ),
                    radius = 650f
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        if (state.masterEnabled) OmniColors.Cyan.copy(alpha = 0.5f) else OmniColors.Hairline,
                        OmniColors.Violet.copy(alpha = 0.35f)
                    )
                ),
                shape = RoundedCornerShape(22.dp)
            )
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.omni_loud_icon_1797833374059),
                contentDescription = stringResource(R.string.cd_app_icon),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, OmniColors.Cyan.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "OMNI LOUD",
                    style = MaterialTheme.typography.headlineSmall,
                    color = OmniColors.TextPrimary
                )
                Text(
                    text = when {
                        !state.masterEnabled -> "DSP bypassed · Zero-click dry pass"
                        overlayRunning -> "Overlay active · ${state.activePreset.label} profile"
                        else -> "Pro Voice DSP · ${state.activePreset.label} ready"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.masterEnabled) OmniColors.Cyan else OmniColors.TextSecondary
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Switch(
                    checked = state.masterEnabled,
                    onCheckedChange = onToggleMaster,
                    modifier = Modifier.testTag("console_master_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = OmniColors.Obsidian,
                        checkedTrackColor = OmniColors.Cyan,
                        uncheckedThumbColor = OmniColors.TextSecondary,
                        uncheckedTrackColor = OmniColors.ConsoleBay
                    )
                )
                Text(
                    text = if (state.masterEnabled) "ON" else "OFF",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.masterEnabled) OmniColors.Cyan else OmniColors.TextMuted
                )
            }
        }
    }
}

@Composable
private fun PermissionBadge(
    icon: ImageVector,
    label: String,
    granted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(enabled = !granted, onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (granted) OmniColors.EmeraldDim.copy(alpha = 0.65f) else OmniColors.ConsoleBay,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (granted) OmniColors.Emerald.copy(alpha = 0.5f) else OmniColors.HairlineStrong
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else icon,
                contentDescription = null,
                tint = if (granted) OmniColors.Emerald else OmniColors.TextSecondary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (granted) OmniColors.Emerald else OmniColors.TextSecondary
            )
        }
    }
}

@Composable
private fun LocalDspBenchCard(
    monitor: MonitorSnapshot,
    onStartSynthetic: () -> Unit,
    onStartMic: () -> Unit,
    onStop: () -> Unit
) {
    val active = monitor.mode != MonitorMode.OFF
    val t = monitor.telemetry

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(OmniColors.RackSurface)
            .border(1.dp, OmniColors.Hairline, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "LOCAL DSP TEST BENCH",
                    style = MaterialTheme.typography.labelSmall,
                    color = OmniColors.TextSecondary
                )
                Text(
                    text = monitor.statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (active) OmniColors.Cyan else OmniColors.TextMuted
                )
            }
            if (active) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (t.gateOpen) OmniColors.EmeraldDim else OmniColors.AmberDim
                ) {
                    Text(
                        text = if (t.gateOpen) "GATE OPEN" else "GATED",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (t.gateOpen) OmniColors.Emerald else OmniColors.Amber,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = if (monitor.mode == MonitorMode.SYNTHETIC) onStop else onStartSynthetic,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("test_synthetic_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (monitor.mode == MonitorMode.SYNTHETIC) OmniColors.Violet else OmniColors.ConsoleBay,
                    contentColor = OmniColors.TextPrimary
                )
            ) {
                Icon(
                    if (monitor.mode == MonitorMode.SYNTHETIC) Icons.Rounded.Stop else Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (monitor.mode == MonitorMode.SYNTHETIC) "Stop Signal" else "Voice Test",
                    style = MaterialTheme.typography.labelLarge
                )
            }
            Button(
                onClick = if (monitor.mode == MonitorMode.LIVE_MIC) onStop else onStartMic,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("test_mic_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (monitor.mode == MonitorMode.LIVE_MIC) OmniColors.Rose else OmniColors.ConsoleBay,
                    contentColor = OmniColors.TextPrimary
                )
            ) {
                Icon(
                    if (monitor.mode == MonitorMode.LIVE_MIC) Icons.Rounded.Stop else Icons.Rounded.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (monitor.mode == MonitorMode.LIVE_MIC) "Stop Mic" else "Live Mic",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        WaveformScope(
            inputWave = monitor.inputWave,
            outputWave = monitor.outputWave,
            active = active
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StudioMeterBar(
                label = "INPUT (DRY)",
                valueDb = if (active) t.inputRmsDb else -96f,
                peakMarkerDb = if (active) t.inputPeakDb else null,
                accent = OmniColors.TextSecondary,
                modifier = Modifier.weight(1f)
            )
            StudioMeterBar(
                label = "OUTPUT (WET)",
                valueDb = if (active) t.outputRmsDb else -96f,
                peakMarkerDb = if (active) t.outputPeakDb else null,
                accent = if (t.wasClipped) OmniColors.Amber else OmniColors.Cyan,
                modifier = Modifier.weight(1f)
            )
        }

        // Compact Telemetry Readout Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TelemetryChip("LIMITER GR", if (active) "-${"%.1f".format(t.gainReductionDb)} dB" else "0.0 dB", OmniColors.Amber, Modifier.weight(1f))
            TelemetryChip("AGC GAIN", if (active) "${"%+.1f".format(t.agcGainDb)} dB" else "0.0 dB", OmniColors.Cyan, Modifier.weight(1f))
            TelemetryChip("DE-ESSER", if (active) "-${"%.1f".format(t.deEssReductionDb)} dB" else "0.0 dB", OmniColors.Violet, Modifier.weight(1f))
        }
    }
}

@Composable
private fun TelemetryChip(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(OmniColors.ConsoleBay)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = OmniColors.TextMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = accent,
            fontWeight = FontWeight.Bold
        )
    }
}
