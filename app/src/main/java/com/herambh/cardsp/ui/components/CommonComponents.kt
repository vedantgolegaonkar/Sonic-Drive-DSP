package com.herambh.cardsp.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.herambh.cardsp.dsp.DspSpec
import com.herambh.cardsp.ui.theme.AutomotiveColors
import kotlin.math.roundToInt

@Composable
fun AutomotiveCard(
    title: String? = null,
    modifier: Modifier = Modifier,
    borderColor: Color = AutomotiveColors.BorderSubtle,
    headerTrailing: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = AutomotiveColors.Surface),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (title != null || headerTrailing != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (title != null) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = AutomotiveColors.PrimaryCyan
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    if (headerTrailing != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            content = headerTrailing
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            content()
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = color
        )
    }
}

@Composable
fun DiagnosticStageRow(
    label: String,
    value: String,
    valueColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = AutomotiveColors.TextSecondary,
            modifier = Modifier.weight(0.42f)
        )
        Text(
            text = value,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = valueColor,
            modifier = Modifier.weight(0.58f)
        )
    }
}

@Composable
fun ParameterSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueFormatted: String,
    subtitle: String? = null,
    trailingActionLabel: String? = null,
    onTrailingAction: (() -> Unit)? = null,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = label, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = AutomotiveColors.TextPrimary)
                if (subtitle != null) {
                    Text(text = subtitle, fontSize = 11.sp, color = AutomotiveColors.TextSecondary)
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (trailingActionLabel != null && onTrailingAction != null) {
                    Text(
                        text = trailingActionLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = AutomotiveColors.TextSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onTrailingAction)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = valueFormatted,
                    fontSize = 13.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    color = AutomotiveColors.PrimaryCyan
                )
            }
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = AutomotiveColors.PrimaryCyan,
                activeTrackColor = AutomotiveColors.PrimaryCyan,
                inactiveTrackColor = AutomotiveColors.SurfaceVariant
            )
        )
    }
}

@Composable
fun VerticalEqBandFaders(
    bandsDb: List<Float>,
    onBandChange: (Int, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeBand by remember { mutableIntStateOf(-1) }
    val compactLabels = remember {
        listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 0 until DspSpec.NUM_EQ_BANDS) {
            val gainDb = bandsDb.getOrElse(i) { 0f }.coerceIn(-12f, 12f)
            val isFocused = activeBand == i
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (gainDb == 0f) "0" else "${"%+.0f".format(gainDb)}",
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = if (isFocused || gainDb != 0f) FontWeight.Bold else FontWeight.Normal,
                    color = when {
                        isFocused -> AutomotiveColors.PrimaryCyan
                        gainDb > 0.2f -> AutomotiveColors.PrimaryCyan
                        gainDb < -0.2f -> AutomotiveColors.WarningAmber
                        else -> AutomotiveColors.TextSecondary
                    },
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .pointerInput(i) {
                            detectTapGestures(
                                onDoubleTap = {
                                    activeBand = i
                                    onBandChange(i, 0f)
                                },
                                onTap = { offset ->
                                    activeBand = i
                                    val pad = 12f
                                    val usable = (size.height - pad * 2).coerceAtLeast(1f)
                                    val norm = 1f - ((offset.y - pad) / usable).coerceIn(0f, 1f)
                                    val db = ((norm * 24f - 12f) * 2f).roundToInt() / 2f
                                    onBandChange(i, db.coerceIn(-12f, 12f))
                                }
                            )
                        }
                        .pointerInput(i) {
                            detectVerticalDragGestures(
                                onDragStart = { activeBand = i },
                                onDragEnd = { activeBand = -1 },
                                onDragCancel = { activeBand = -1 },
                                onVerticalDrag = { change, _ ->
                                    change.consume()
                                    val pad = 12f
                                    val usable = (size.height - pad * 2).coerceAtLeast(1f)
                                    val norm = 1f - ((change.position.y - pad) / usable).coerceIn(0f, 1f)
                                    val db = ((norm * 24f - 12f) * 2f).roundToInt() / 2f
                                    onBandChange(i, db.coerceIn(-12f, 12f))
                                }
                            )
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                        val w = size.width
                        val h = size.height
                        val pad = 12f
                        val usable = (h - pad * 2).coerceAtLeast(1f)
                        val cx = w / 2f
                        val midY = pad + usable * 0.5f
                        val trackWidth = 6.dp.toPx()

                        // Background track
                        drawRoundRect(
                            color = AutomotiveColors.SurfaceVariant,
                            topLeft = Offset(cx - trackWidth / 2f, pad),
                            size = Size(trackWidth, usable),
                            cornerRadius = CornerRadius(trackWidth / 2f, trackWidth / 2f)
                        )

                        // 0 dB center tick
                        drawLine(
                            color = AutomotiveColors.BorderSubtle,
                            start = Offset(cx - trackWidth * 1.4f, midY),
                            end = Offset(cx + trackWidth * 1.4f, midY),
                            strokeWidth = 1.5f
                        )

                        val norm = (gainDb + 12f) / 24f
                        val thumbY = pad + (1f - norm) * usable

                        // Neon cyan active fill from bottom (echoing app logo faders)
                        val fillTop = thumbY
                        val fillHeight = (pad + usable - fillTop).coerceAtLeast(0f)
                        if (fillHeight > 0f) {
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        AutomotiveColors.PrimaryCyan,
                                        AutomotiveColors.PrimaryCyan.copy(alpha = 0.35f)
                                    ),
                                    startY = fillTop,
                                    endY = pad + usable
                                ),
                                topLeft = Offset(cx - trackWidth / 2f, fillTop),
                                size = Size(trackWidth, fillHeight),
                                cornerRadius = CornerRadius(trackWidth / 2f, trackWidth / 2f)
                            )
                        }

                        // Metallic fader cap
                        val capW = 18.dp.toPx().coerceAtMost(w * 0.85f)
                        val capH = 10.dp.toPx()
                        drawRoundRect(
                            color = if (isFocused) AutomotiveColors.PrimaryCyan else AutomotiveColors.TextPrimary,
                            topLeft = Offset(cx - capW / 2f, thumbY - capH / 2f),
                            size = Size(capW, capH),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = compactLabels[i],
                    fontSize = 10.sp,
                    color = if (isFocused) AutomotiveColors.PrimaryCyan else AutomotiveColors.TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun EqCurveCanvas(
    bandsDb: List<Float>,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(92.dp)
    ) {
        val w = size.width
        val h = size.height
        val midY = h * 0.5f

        // Grid lines: +12, 0, -12 dB
        drawLine(
            color = AutomotiveColors.BorderSubtle,
            start = Offset(0f, midY),
            end = Offset(w, midY),
            strokeWidth = 2f
        )
        drawLine(
            color = AutomotiveColors.BorderSubtle.copy(alpha = 0.45f),
            start = Offset(0f, h * 0.15f),
            end = Offset(w, h * 0.15f),
            strokeWidth = 1f
        )
        drawLine(
            color = AutomotiveColors.BorderSubtle.copy(alpha = 0.45f),
            start = Offset(0f, h * 0.85f),
            end = Offset(w, h * 0.85f),
            strokeWidth = 1f
        )

        if (bandsDb.isEmpty()) return@Canvas

        val points = bandsDb.mapIndexed { idx, db ->
            val x = if (bandsDb.size == 1) w / 2f else (idx.toFloat() / (bandsDb.size - 1)) * w
            val norm = (-db.coerceIn(-12f, 12f)) / 12f
            val y = midY + norm * (h * 0.40f)
            Offset(x, y)
        }

        val strokePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 0 until points.lastIndex) {
                val p0 = points[i]
                val p1 = points[i + 1]
                val cx = (p0.x + p1.x) * 0.5f
                cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
            }
        }

        val fillPath = Path().apply {
            addPath(strokePath)
            lineTo(points.last().x, h)
            lineTo(points.first().x, h)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    AutomotiveColors.PrimaryCyan.copy(alpha = 0.22f),
                    Color.Transparent
                ),
                startY = 0f,
                endY = h
            )
        )

        drawPath(
            path = strokePath,
            color = AutomotiveColors.PrimaryCyan,
            style = Stroke(width = 4.5f, cap = StrokeCap.Round)
        )

        points.forEach { pt ->
            drawCircle(
                color = AutomotiveColors.PrimaryCyan,
                radius = 5.5f,
                center = pt
            )
        }
    }
}
