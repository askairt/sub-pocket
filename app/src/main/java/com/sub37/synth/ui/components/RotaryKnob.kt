package com.sub37.synth.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sub37.synth.ui.theme.Sub37Colors
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

// 3D Tactile Moog-Style Knurled Rotary Knob with radial silkscreen ticks, drop shadow,
// metallic bevel cap, and glowing LED halo arc.
@Composable
fun RotaryKnob(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    defaultValue: Float = 0.5f,
    size: Dp = 44.dp,
    accentColor: Color = Sub37Colors.AmberLed,
    bipolar: Boolean = false,
    valueText: String? = null
) {
    val currentVal by rememberUpdatedState(value)
    val currentOnChange by rememberUpdatedState(onValueChange)
    val haptic = LocalHapticFeedback.current

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Canvas(
            modifier = Modifier
                .size(size)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            currentOnChange(defaultValue)
                        }
                    )
                }
                .pointerInput(Unit) {
                    detectVerticalDragGestures { change, dragAmount ->
                        change.consume()
                        val delta = -dragAmount / 170f
                        val next = (currentVal + delta).coerceIn(0f, 1f)
                        currentOnChange(next)
                    }
                }
        ) {
            val dim = this.size.minDimension
            val center = Offset(this.size.width * 0.5f, this.size.height * 0.5f)
            val arcR = dim * 0.43f
            val strokeW = dim * 0.075f
            val arcTopLeft = Offset(center.x - arcR, center.y - arcR)
            val arcSize = Size(arcR * 2f, arcR * 2f)

            // 11 silkscreen faceplate calibration ticks around 270 deg
            val tickInner = dim * 0.455f
            val tickOuter = dim * 0.50f
            for (t in 0..10) {
                val deg = 135.0 + t * 27.0
                val rad = Math.toRadians(deg)
                val c = cos(rad).toFloat()
                val s = sin(rad).toFloat()
                drawLine(
                    color = if (t == 0 || t == 5 || t == 10) Sub37Colors.TextMuted.copy(alpha = 0.7f) else Sub37Colors.TextDim.copy(alpha = 0.45f),
                    start = Offset(center.x + tickInner * c, center.y + tickInner * s),
                    end = Offset(center.x + tickOuter * c, center.y + tickOuter * s),
                    strokeWidth = if (t == 5) 1.5f else 1.0f
                )
            }

            // Recessed track arc
            drawArc(
                color = Sub37Colors.KnobTrack,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )

            // Active LED value arc (soft outer bloom + crisp bright core)
            val startAng = if (bipolar) 270f else 135f
            val sweepAng = if (bipolar) (value - 0.5f) * 270f else value.coerceIn(0f, 1f) * 270f
            drawArc(
                color = accentColor.copy(alpha = 0.32f),
                startAngle = startAng,
                sweepAngle = sweepAng,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = strokeW * 2.1f, cap = StrokeCap.Round)
            )
            drawArc(
                color = accentColor,
                startAngle = startAng,
                sweepAngle = sweepAng,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )

            // Cast drop shadow under 3D knob skirt
            val skirtR = arcR * 0.80f
            drawCircle(
                color = Color.Black.copy(alpha = 0.65f),
                radius = skirtR * 1.04f,
                center = Offset(center.x + 1.5f, center.y + 2.8f)
            )

            // Outer knurled Moog skirt
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(Sub37Colors.KnobRing, Sub37Colors.KnobSkirt),
                    start = Offset(center.x - skirtR, center.y - skirtR),
                    end = Offset(center.x + skirtR, center.y + skirtR)
                ),
                radius = skirtR,
                center = center
            )

            // 12 fluted grip ribs around the knob perimeter
            val angleDeg = 135f + value.coerceIn(0f, 1f) * 270f
            for (k in 0 until 12) {
                val ribRad = Math.toRadians((angleDeg + k * 30.0))
                val rc = cos(ribRad).toFloat()
                val rs = sin(ribRad).toFloat()
                drawLine(
                    color = Color.Black.copy(alpha = 0.45f),
                    start = Offset(center.x + skirtR * 0.78f * rc, center.y + skirtR * 0.78f * rs),
                    end = Offset(center.x + skirtR * 0.99f * rc, center.y + skirtR * 0.99f * rs),
                    strokeWidth = 1.6f
                )
            }

            // Brushed aluminum top cap with 3D specular sheen
            val capR = skirtR * 0.76f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Sub37Colors.KnobCapLight, Sub37Colors.KnobCap, Sub37Colors.KnobCapDark),
                    center = Offset(center.x - capR * 0.28f, center.y - capR * 0.28f),
                    radius = capR * 1.45f
                ),
                radius = capR,
                center = center
            )
            // Crisp metallic rim highlight
            drawCircle(
                color = Color.White.copy(alpha = 0.14f),
                radius = capR,
                center = center,
                style = Stroke(width = 1.0f)
            )

            // Glowing high-contrast pointer bar
            val angleRad = Math.toRadians(angleDeg.toDouble())
            val pc = cos(angleRad).toFloat()
            val ps = sin(angleRad).toFloat()
            val pStart = Offset(center.x + capR * 0.22f * pc, center.y + capR * 0.22f * ps)
            val pEnd = Offset(center.x + skirtR * 0.92f * pc, center.y + skirtR * 0.92f * ps)
            drawLine(
                color = accentColor.copy(alpha = 0.55f),
                start = pStart,
                end = pEnd,
                strokeWidth = 4.2f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White,
                start = pStart,
                end = pEnd,
                strokeWidth = 2.0f,
                cap = StrokeCap.Round
            )
        }

        Text(
            text = label,
            color = Sub37Colors.TextMuted,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip
        )
        if (valueText != null) {
            Text(
                text = valueText,
                color = Sub37Colors.AmberLed,
                fontSize = 8.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

// Live Oscillator Waveshape Morph Preview (Tri -> Saw -> Square -> Narrow Pulse)
@Composable
fun OscWavePreview(
    wave: Float,
    accentColor: Color = Sub37Colors.AmberLed,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFF090B0F))
            .border(1.dp, Sub37Colors.ModuleBorder, RoundedCornerShape(4.dp))
    ) {
        val w = size.width
        val h = size.height
        val midY = h * 0.5f
        val amp = h * 0.36f
        val wm = wave.coerceIn(0f, 1f)

        // Subtle center baseline
        drawLine(Color(0xFF1D222C), Offset(0f, midY), Offset(w, midY), strokeWidth = 1f)

        val path = Path()
        val steps = 40
        for (i in 0..steps) {
            val p = i.toFloat() / steps
            val saw = 2f * p - 1f
            val sample = when {
                wm < 0.3333f -> {
                    val tri = 4f * abs(p - 0.5f) - 1f
                    val b = wm * 3f
                    tri + b * (saw - tri)
                }
                wm < 0.6667f -> {
                    val sq = if (p < 0.5f) 1f else -1f
                    val b = (wm - 0.3333f) * 3f
                    saw + b * (sq - saw)
                }
                else -> {
                    val pw = 0.5f - (wm - 0.6667f) * 3f * 0.40f
                    if (p < pw) 1f else -1f
                }
            }
            val x = 3f + p * (w - 6f)
            val y = midY - sample * amp
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }

        drawPath(
            path = path,
            color = accentColor.copy(alpha = 0.35f),
            style = Stroke(width = 3.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = path,
            color = accentColor,
            style = Stroke(width = 1.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

// 3D Beveled Hardware Pushbutton with glowing internal LED lens
@Composable
fun LedToggleButton(
    label: String,
    active: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    ledColor: Color = Sub37Colors.AmberLed
) {
    val bgBrush = if (active) {
        Brush.verticalGradient(listOf(Color(0xFF332B1E), Color(0xFF1D1912)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFF2B303B), Color(0xFF181B22)))
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bgBrush)
            .border(
                width = 1.dp,
                color = if (active) ledColor.copy(alpha = 0.8f) else Sub37Colors.ModuleHighlight.copy(alpha = 0.6f),
                shape = RoundedCornerShape(4.dp)
            )
            .clickable(onClick = onToggle)
            .padding(horizontal = 7.dp, vertical = 4.dp)
    ) {
        // Glowing physical LED lens
        Canvas(modifier = Modifier.size(8.dp)) {
            val c = Offset(size.width * 0.5f, size.height * 0.5f)
            if (active) {
                drawCircle(color = ledColor.copy(alpha = 0.38f), radius = size.minDimension * 0.62f, center = c)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White, ledColor, ledColor.copy(alpha = 0.8f)),
                        center = Offset(c.x - 1f, c.y - 1f),
                        radius = size.minDimension * 0.45f
                    ),
                    radius = size.minDimension * 0.38f,
                    center = c
                )
            } else {
                drawCircle(color = Color(0xFF2D333F), radius = size.minDimension * 0.36f, center = c)
                drawCircle(color = Color.White.copy(alpha = 0.12f), radius = size.minDimension * 0.16f, center = Offset(c.x - 1f, c.y - 1f))
            }
        }
        Text(
            text = label,
            color = if (active) Color.White else Sub37Colors.TextMuted,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun SegmentedSelector(
    label: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFF0E1015))
                .border(1.dp, Sub37Colors.ModuleHighlight.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
        ) {
            options.forEachIndexed { idx, opt ->
                val selected = idx == selectedIndex
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .background(
                            if (selected) Brush.verticalGradient(listOf(Sub37Colors.AmberLed, Sub37Colors.AmberDeep))
                            else Brush.verticalGradient(listOf(Color(0xFF1F232B), Color(0xFF14171D)))
                        )
                        .clickable { onSelect(idx) }
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = opt,
                        color = if (selected) Color.Black else Sub37Colors.TextMuted,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            color = Sub37Colors.TextMuted,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}
