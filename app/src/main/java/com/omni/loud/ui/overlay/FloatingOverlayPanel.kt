package com.omni.loud.ui.overlay

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omni.loud.OmniDspEngine
import com.omni.loud.OmniPreset
import com.omni.loud.OmniState
import com.omni.loud.R
import com.omni.loud.ui.theme.OmniColors
import kotlin.math.ln
import kotlin.math.pow

@Composable
fun FloatingOverlayPanel(
    state: OmniState,
    onDrag: (dx: Float, dy: Float) -> Unit,
    onDragEnd: () -> Unit,
    onToggleMaster: (Boolean) -> Unit,
    onSelectPreset: (OmniPreset) -> Unit,
    onGainChange: (Float) -> Unit,
    onEqBandChange: (Int, Float) -> Unit,
    onVoiceChange: (Float) -> Unit,
    onBassChange: (Float) -> Unit,
    onGateChange: (Float) -> Unit,
    onDeEssChange: (Float) -> Unit,
    onToggleAgc: (Boolean) -> Unit,
    onToggleClipGuard: (Boolean) -> Unit,
    onSetExpanded: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    if (!state.overlayExpanded) {
        CollapsedOverlayPill(
            masterEnabled = state.masterEnabled,
            activePreset = state.activePreset,
            onDrag = onDrag,
            onDragEnd = onDragEnd,
            onExpand = { onSetExpanded(true) }
        )
    } else {
        ExpandedOverlayCard(
            state = state,
            onDrag = onDrag,
            onDragEnd = onDragEnd,
            onToggleMaster = onToggleMaster,
            onSelectPreset = onSelectPreset,
            onGainChange = onGainChange,
            onEqBandChange = onEqBandChange,
            onVoiceChange = onVoiceChange,
            onBassChange = onBassChange,
            onGateChange = onGateChange,
            onDeEssChange = onDeEssChange,
            onToggleAgc = onToggleAgc,
            onToggleClipGuard = onToggleClipGuard,
            onCollapse = { onSetExpanded(false) },
            onClose = onClose
        )
    }
}

@Composable
private fun CollapsedOverlayPill(
    masterEnabled: Boolean,
    activePreset: OmniPreset,
    onDrag: (Float, Float) -> Unit,
    onDragEnd: () -> Unit,
    onExpand: () -> Unit
) {
    val accent by animateColorAsState(
        targetValue = if (masterEnabled) OmniColors.Cyan else OmniColors.TextMuted,
        animationSpec = spring(),
        label = "pillAccent"
    )
    Surface(
        modifier = Modifier
            .testTag("overlay_collapsed_pill")
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = onDragEnd,
                    onDragCancel = onDragEnd
                ) { change, dragAmount ->
                    change.consume()
                    onDrag(dragAmount.x, dragAmount.y)
                }
            }
            .clickable(onClick = onExpand),
        shape = RoundedCornerShape(28.dp),
        color = Color(0xEC0D121D),
        shadowElevation = 14.dp,
        border = androidx.compose.foundation.BorderStroke(
            width = 1.2.dp,
            brush = Brush.linearGradient(
                listOf(accent.copy(alpha = 0.85f), OmniColors.Violet.copy(alpha = 0.65f))
            )
        )
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(if (masterEnabled) OmniColors.Emerald else OmniColors.TextMuted)
            )
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = stringResource(R.string.cd_expand_panel),
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = if (masterEnabled) "OMNI · ${activePreset.label}" else "OMNI OFF",
                style = MaterialTheme.typography.labelMedium,
                color = OmniColors.TextPrimary,
                fontWeight = FontWeight.Bold
            )
            Icon(
                imageVector = Icons.Rounded.OpenInFull,
                contentDescription = stringResource(R.string.cd_expand_panel),
                tint = OmniColors.TextSecondary,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun ExpandedOverlayCard(
    state: OmniState,
    onDrag: (Float, Float) -> Unit,
    onDragEnd: () -> Unit,
    onToggleMaster: (Boolean) -> Unit,
    onSelectPreset: (OmniPreset) -> Unit,
    onGainChange: (Float) -> Unit,
    onEqBandChange: (Int, Float) -> Unit,
    onVoiceChange: (Float) -> Unit,
    onBassChange: (Float) -> Unit,
    onGateChange: (Float) -> Unit,
    onDeEssChange: (Float) -> Unit,
    onToggleAgc: (Boolean) -> Unit,
    onToggleClipGuard: (Boolean) -> Unit,
    onCollapse: () -> Unit,
    onClose: () -> Unit
) {
    val curveEngine = remember { OmniDspEngine() }
    val statusColor by animateColorAsState(
        targetValue = if (state.masterEnabled) OmniColors.Cyan else OmniColors.TextMuted,
        label = "headerStatusColor"
    )
    curveEngine.applyState(state)

    Box(
        modifier = Modifier
            .width(316.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xF5121826), Color(0xF50B0F18))
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(statusColor.copy(alpha = 0.55f), OmniColors.Hairline)
                ),
                shape = RoundedCornerShape(22.dp)
            )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Draggable Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xCC161E2E))
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragEnd = onDragEnd,
                            onDragCancel = onDragEnd
                        ) { change, dragAmount ->
                            change.consume()
                            onDrag(dragAmount.x, dragAmount.y)
                        }
                    }
                    .padding(start = 6.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.DragIndicator,
                    contentDescription = stringResource(R.string.cd_drag_handle),
                    tint = OmniColors.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (state.masterEnabled) OmniColors.Emerald else OmniColors.Rose)
                )
                Spacer(Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (state.masterEnabled) "OMNI ACTIVE" else "OMNI STANDBY",
                        style = MaterialTheme.typography.labelLarge,
                        color = OmniColors.TextPrimary,
                        fontSize = 12.sp
                    )
                    Text(
                        text = "Overlay only · No mic hook",
                        style = MaterialTheme.typography.labelSmall,
                        color = OmniColors.Amber,
                        fontSize = 9.sp
                    )
                }
                IconButton(
                    onClick = { onToggleMaster(!state.masterEnabled) },
                    modifier = Modifier.testTag("overlay_master_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PowerSettingsNew,
                        contentDescription = stringResource(R.string.cd_master_switch),
                        tint = if (state.masterEnabled) OmniColors.Cyan else OmniColors.TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onCollapse,
                    modifier = Modifier.testTag("overlay_collapse_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ExpandLess,
                        contentDescription = stringResource(R.string.cd_collapse_panel),
                        tint = OmniColors.TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("overlay_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close_panel),
                        tint = OmniColors.Rose,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            // Scrollable DSP Controls Body
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Presets
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(OmniPreset.CALM, OmniPreset.LOUD, OmniPreset.MAX).forEach { preset ->
                        val selected = state.activePreset == preset
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("overlay_preset_${preset.name.lowercase()}")
                                .clickable { onSelectPreset(preset) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) OmniColors.CyanDim else OmniColors.ConsoleBay,
                            border = androidx.compose.foundation.BorderStroke(
                                width = 1.dp,
                                color = if (selected) OmniColors.Cyan else OmniColors.Hairline
                            )
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontSize = 11.5.sp,
                                    color = if (selected) OmniColors.Cyan else OmniColors.TextSecondary
                                )
                            }
                        }
                    }
                }

                // Mini Live EQ Response Curve
                MiniCurvePreview(engine = curveEngine, enabled = state.masterEnabled)

                // Gain Slider
                CompactSlider(
                    title = "MIC GAIN",
                    valueText = "${"%.2f".format(state.gain)}×  (${"%+.1f".format(OmniDspEngine.linearToDb(state.gain))} dB)",
                    value = state.gain,
                    range = OmniDspEngine.MIN_GAIN..OmniDspEngine.MAX_GAIN,
                    accent = OmniColors.Cyan,
                    enabled = state.masterEnabled,
                    onValueChange = onGainChange
                )

                // 6-Band EQ Section
                Text(
                    text = "6-BAND EQUALIZER",
                    style = MaterialTheme.typography.labelSmall,
                    color = OmniColors.TextMuted,
                    modifier = Modifier.padding(top = 2.dp)
                )
                OmniDspEngine.EQ_LABELS.forEachIndexed { index, label ->
                    val db = state.eqDb.getOrElse(index) { 0f }
                    CompactSlider(
                        title = label,
                        valueText = "${"%+.1f".format(db)} dB",
                        value = db,
                        range = OmniDspEngine.MIN_EQ_DB..OmniDspEngine.MAX_EQ_DB,
                        accent = if (index < 2) OmniColors.Violet else OmniColors.Cyan,
                        enabled = state.masterEnabled,
                        onValueChange = { onEqBandChange(index, it) }
                    )
                }

                // Voice Processing
                Text(
                    text = "VOICE & DYNAMICS",
                    style = MaterialTheme.typography.labelSmall,
                    color = OmniColors.TextMuted,
                    modifier = Modifier.padding(top = 2.dp)
                )
                CompactSlider(
                    title = "VOICE ENHANCE",
                    valueText = "${state.voiceEnhance.toInt()}%",
                    value = state.voiceEnhance,
                    range = 0f..100f,
                    accent = OmniColors.Cyan,
                    enabled = state.masterEnabled,
                    onValueChange = onVoiceChange
                )
                CompactSlider(
                    title = "BASS SHELF",
                    valueText = "${state.bassBoost.toInt()}%",
                    value = state.bassBoost,
                    range = 0f..100f,
                    accent = OmniColors.Violet,
                    enabled = state.masterEnabled,
                    onValueChange = onBassChange
                )
                CompactSlider(
                    title = "NOISE GATE",
                    valueText = "${state.noiseGate.toInt()}%",
                    value = state.noiseGate,
                    range = 0f..100f,
                    accent = OmniColors.Amber,
                    enabled = state.masterEnabled,
                    onValueChange = onGateChange
                )
                CompactSlider(
                    title = "DE-ESSER",
                    valueText = "${state.deEsser.toInt()}%",
                    value = state.deEsser,
                    range = 0f..100f,
                    accent = OmniColors.Amber,
                    enabled = state.masterEnabled,
                    onValueChange = onDeEssChange
                )

                // AGC & Clip Guard Toggles
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(OmniColors.ConsoleBay)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.AutoGraph,
                            contentDescription = null,
                            tint = OmniColors.Cyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Auto Level (AGC)",
                            style = MaterialTheme.typography.bodySmall,
                            color = OmniColors.TextPrimary
                        )
                    }
                    Switch(
                        checked = state.agcEnabled,
                        onCheckedChange = onToggleAgc,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = OmniColors.Obsidian,
                            checkedTrackColor = OmniColors.Cyan
                        )
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(OmniColors.ConsoleBay)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = OmniColors.Emerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Clip Guard (${"%.1f".format(OmniDspEngine.linearToDb(state.limiterCeiling))} dBFS)",
                            style = MaterialTheme.typography.bodySmall,
                            color = OmniColors.TextPrimary
                        )
                    }
                    Switch(
                        checked = state.clippingProtection,
                        onCheckedChange = onToggleClipGuard,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = OmniColors.Obsidian,
                            checkedTrackColor = OmniColors.Emerald
                        )
                    )
                }

                Text(
                    text = "Settings saved locally. Messenger call audio requires native RTC integration.",
                    style = MaterialTheme.typography.labelSmall,
                    color = OmniColors.TextMuted,
                    modifier = Modifier.padding(top = 2.dp, bottom = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun CompactSlider(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    enabled: Boolean,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = if (enabled) OmniColors.TextSecondary else OmniColors.TextMuted
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall,
                color = if (enabled) accent else OmniColors.TextMuted
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            enabled = enabled,
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp),
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = OmniColors.ElevatedBay
            )
        )
    }
}

@Composable
private fun MiniCurvePreview(engine: OmniDspEngine, enabled: Boolean) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF0A0F18))
            .border(1.dp, OmniColors.Hairline, RoundedCornerShape(10.dp))
    ) {
        val w = size.width
        val h = size.height
        val midY = h / 2f
        val minF = 30.0
        val maxF = 18000.0
        val logSpan = ln(maxF / minF)

        drawLine(
            color = OmniColors.Hairline,
            start = Offset(0f, midY),
            end = Offset(w, midY),
            strokeWidth = 1f
        )

        val steps = 48
        val path = Path()
        for (i in 0..steps) {
            val frac = i.toFloat() / steps
            val freq = (minF * (maxF / minF).pow(frac.toDouble())).toFloat()
            val db = if (enabled) engine.magnitudeResponseDb(freq) else 0f
            val y = (midY - (db / 12f) * (h * 0.42f)).coerceIn(4f, h - 4f)
            val x = frac * w
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = if (enabled) OmniColors.Cyan else OmniColors.TextMuted,
            style = Stroke(width = 2.5f, cap = StrokeCap.Round)
        )
        // Frequency ticks
        OmniDspEngine.EQ_FREQUENCIES.forEach { freq ->
            val frac = (ln(freq / minF) / logSpan).toFloat().coerceIn(0f, 1f)
            val x = frac * w
            drawLine(
                color = OmniColors.Hairline.copy(alpha = 0.5f),
                start = Offset(x, 0f),
                end = Offset(x, h),
                strokeWidth = 1f
            )
        }
    }
}
