package com.omni.loud.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omni.loud.OmniDspEngine
import com.omni.loud.OmniPreset
import com.omni.loud.OmniState
import com.omni.loud.ui.theme.OmniColors
import kotlin.math.ln
import kotlin.math.pow

@Composable
fun PresetPillRow(
    activePreset: OmniPreset,
    onSelectPreset: (OmniPreset) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf(OmniPreset.CALM, OmniPreset.LOUD, OmniPreset.MAX).forEach { preset ->
            val selected = activePreset == preset
            val bg by animateColorAsState(
                targetValue = if (selected) OmniColors.CyanDim else OmniColors.ConsoleBay,
                label = "presetBg"
            )
            val borderColor by animateColorAsState(
                targetValue = if (selected) OmniColors.Cyan else OmniColors.Hairline,
                label = "presetBorder"
            )
            val subtitle = when (preset) {
                OmniPreset.CALM -> "+1.2 dB"
                OmniPreset.LOUD -> "+4.4 dB"
                OmniPreset.MAX -> "+7.4 dB"
                OmniPreset.CUSTOM -> ""
            }
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp)
                    .testTag("preset_${preset.name.lowercase()}_button")
                    .clickable { onSelectPreset(preset) },
                shape = RoundedCornerShape(14.dp),
                color = bg,
                border = androidx.compose.foundation.BorderStroke(1.2.dp, borderColor)
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = preset.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) OmniColors.Cyan else OmniColors.TextPrimary
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) OmniColors.TextPrimary else OmniColors.TextMuted
                    )
                }
            }
        }
    }
}

@Composable
fun FrequencyResponseCard(
    state: OmniState,
    modifier: Modifier = Modifier,
    heightDp: Int = 152
) {
    val curveEngine = remember { OmniDspEngine() }
    curveEngine.applyState(state)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(OmniColors.RackSurface)
            .border(1.dp, OmniColors.Hairline, RoundedCornerShape(18.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "DSP FREQUENCY RESPONSE",
                style = MaterialTheme.typography.labelSmall,
                color = OmniColors.TextSecondary
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (state.masterEnabled) OmniColors.Cyan else OmniColors.TextMuted)
                )
                Text(
                    text = if (state.masterEnabled) "${state.activePreset.label} · ±12 dB" else "BYPASSED",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.masterEnabled) OmniColors.Cyan else OmniColors.TextMuted
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(heightDp.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF080B12))
                .border(1.dp, OmniColors.Hairline.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
        ) {
            val w = size.width
            val h = size.height
            val padV = 12f
            val usableH = h - padV * 2f
            val midY = h / 2f
            val minF = 30.0
            val maxF = 18000.0
            val logSpan = ln(maxF / minF)

            // Horizontal dB grid lines (-6, 0, +6 dB)
            listOf(-6f, 0f, 6f).forEach { db ->
                val y = midY - (db / 12f) * (usableH / 2f)
                drawLine(
                    color = if (db == 0f) OmniColors.HairlineStrong else OmniColors.Hairline.copy(alpha = 0.45f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = if (db == 0f) 1.5f else 1f
                )
            }

            // Vertical frequency guide lines
            OmniDspEngine.EQ_FREQUENCIES.forEach { freq ->
                val frac = (ln(freq / minF) / logSpan).toFloat().coerceIn(0f, 1f)
                val x = frac * w
                drawLine(
                    color = OmniColors.Hairline.copy(alpha = 0.35f),
                    start = Offset(x, 0f),
                    end = Offset(x, h),
                    strokeWidth = 1f
                )
            }

            val samples = 72
            val linePath = Path()
            val fillPath = Path()
            for (i in 0..samples) {
                val frac = i.toFloat() / samples
                val freq = (minF * (maxF / minF).pow(frac.toDouble())).toFloat()
                val db = if (state.masterEnabled) curveEngine.magnitudeResponseDb(freq) else 0f
                val x = frac * w
                val y = (midY - (db / 12f) * (usableH / 2f)).coerceIn(4f, h - 4f)
                if (i == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, midY)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(w, midY)
            fillPath.close()

            val strokeColor = if (state.masterEnabled) OmniColors.Cyan else OmniColors.TextMuted
            if (state.masterEnabled) {
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        listOf(
                            OmniColors.Cyan.copy(alpha = 0.32f),
                            OmniColors.Violet.copy(alpha = 0.08f),
                            Color.Transparent
                        )
                    )
                )
            }
            drawPath(
                path = linePath,
                color = strokeColor,
                style = Stroke(width = 3f, cap = StrokeCap.Round)
            )

            // Active EQ band node dots
            OmniDspEngine.EQ_FREQUENCIES.forEachIndexed { idx, freq ->
                val frac = (ln(freq / minF) / logSpan).toFloat().coerceIn(0f, 1f)
                val db = if (state.masterEnabled) curveEngine.magnitudeResponseDb(freq) else 0f
                val x = frac * w
                val y = (midY - (db / 12f) * (usableH / 2f)).coerceIn(6f, h - 6f)
                val nodeColor = if (!state.masterEnabled) {
                    OmniColors.TextMuted
                } else if (idx < 2) {
                    OmniColors.Violet
                } else {
                    OmniColors.Cyan
                }
                drawCircle(color = OmniColors.Obsidian, radius = 7f, center = Offset(x, y))
                drawCircle(color = nodeColor, radius = 4.5f, center = Offset(x, y))
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            OmniDspEngine.EQ_SHORT_LABELS.forEach { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = OmniColors.TextMuted
                )
            }
        }
    }
}

@Composable
fun WaveformScope(
    inputWave: List<Float>,
    outputWave: List<Float>,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(78.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF080B12))
            .border(1.dp, OmniColors.Hairline.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
    ) {
        val w = size.width
        val h = size.height
        val midY = h / 2f

        // Center zero line
        drawLine(
            color = OmniColors.Hairline.copy(alpha = 0.6f),
            start = Offset(0f, midY),
            end = Offset(w, midY),
            strokeWidth = 1f
        )

        if (!active || outputWave.isEmpty()) {
            return@Canvas
        }

        fun drawTrace(points: List<Float>, color: Color, strokeWidth: Float) {
            if (points.size < 2) return
            val path = Path()
            val stepX = w / (points.size - 1).coerceAtLeast(1)
            points.forEachIndexed { idx, sample ->
                val x = idx * stepX
                val y = (midY - sample.coerceIn(-1f, 1f) * (h * 0.44f))
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }

        drawTrace(inputWave, OmniColors.TextMuted.copy(alpha = 0.55f), 1.8f)
        drawTrace(outputWave, OmniColors.Cyan, 2.5f)
    }
}

@Composable
fun StudioMeterBar(
    label: String,
    valueDb: Float,
    minDb: Float = -60f,
    maxDb: Float = 0f,
    accent: Color = OmniColors.Cyan,
    peakMarkerDb: Float? = null,
    modifier: Modifier = Modifier
) {
    val norm = ((valueDb - minDb) / (maxDb - minDb)).coerceIn(0f, 1f)
    val peakNorm = peakMarkerDb?.let { ((it - minDb) / (maxDb - minDb)).coerceIn(0f, 1f) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = OmniColors.TextSecondary
            )
            Text(
                text = if (valueDb <= -90f) "-∞ dB" else "${"%+.1f".format(valueDb)} dB",
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(4.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(OmniColors.ConsoleBay)
        ) {
            val fillW = size.width * norm
            if (fillW > 0f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(accent.copy(alpha = 0.7f), accent)
                    ),
                    size = Size(fillW, size.height),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
            }
            if (peakNorm != null && peakNorm > 0.01f) {
                val px = (size.width * peakNorm).coerceIn(2f, size.width - 2f)
                drawLine(
                    color = if (peakMarkerDb > -1.0f) OmniColors.Amber else OmniColors.TextPrimary,
                    start = Offset(px, 0f),
                    end = Offset(px, size.height),
                    strokeWidth = 3f
                )
            }
        }
    }
}

@Composable
fun VerticalEqFader(
    label: String,
    db: Float,
    accent: Color,
    enabled: Boolean,
    onDbChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "${"%+.1f".format(db)}",
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) accent else OmniColors.TextMuted,
            fontSize = 10.sp
        )
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .height(142.dp)
                .width(44.dp),
            contentAlignment = Alignment.Center
        ) {
            Slider(
                value = db.coerceIn(OmniDspEngine.MIN_EQ_DB, OmniDspEngine.MAX_EQ_DB),
                onValueChange = onDbChange,
                valueRange = OmniDspEngine.MIN_EQ_DB..OmniDspEngine.MAX_EQ_DB,
                enabled = enabled,
                modifier = Modifier
                    .width(136.dp)
                    .height(44.dp)
                    .graphicsLayer {
                        rotationZ = -90f
                    },
                colors = SliderDefaults.colors(
                    thumbColor = accent,
                    activeTrackColor = accent,
                    inactiveTrackColor = OmniColors.ElevatedBay
                )
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = OmniColors.TextSecondary,
            fontSize = 10.sp
        )
    }
}

@Composable
fun RackSliderRow(
    title: String,
    subtitle: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    enabled: Boolean,
    onValueChange: (Float) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(OmniColors.ConsoleBay)
            .border(1.dp, OmniColors.Hairline, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (enabled) OmniColors.TextPrimary else OmniColors.TextMuted
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = OmniColors.TextMuted
                )
            }
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (enabled) accent.copy(alpha = 0.14f) else OmniColors.RackSurface
            ) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (enabled) accent else OmniColors.TextMuted,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = OmniColors.ElevatedBay
            )
        )
    }
}
