package com.sub37.synth.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.sub37.synth.ui.theme.Sub37Colors

// Recessed CRT Amber-Phosphor Oscilloscope with graticule grid, glass sheen, and triple-layer bloom.
@Composable
fun MiniOscilloscope(
    samples: FloatArray,
    version: Int,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF16130B), Color(0xFF07080B))
                )
            )
            .border(1.2.dp, Sub37Colors.ModuleHighlight.copy(alpha = 0.7f), RoundedCornerShape(5.dp))
    ) {
        @Suppress("UNUSED_EXPRESSION")
        version

        val w = size.width
        val h = size.height
        val midY = h * 0.5f

        // Oscilloscope graticule grid
        val gridCol = Color(0xFF2A2418)
        for (i in 1..7) {
            val gx = w * (i / 8f)
            drawLine(gridCol, Offset(gx, 0f), Offset(gx, h), strokeWidth = 0.8f)
        }
        drawLine(Color(0xFF3A301C), Offset(0f, midY), Offset(w, midY), strokeWidth = 1f)

        if (samples.isNotEmpty()) {
            val path = Path()
            val n = samples.size
            val stepX = w / (n - 1).coerceAtLeast(1)
            val scaleY = h * 0.42f

            for (i in 0 until n) {
                val x = i * stepX
                val y = (midY - samples[i].coerceIn(-1f, 1f) * scaleY).coerceIn(2f, h - 2f)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }

            // Triple-layer CRT phosphor bloom
            drawPath(
                path = path,
                color = Sub37Colors.AmberLed.copy(alpha = 0.22f),
                style = Stroke(width = 7.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = path,
                color = Sub37Colors.AmberLed.copy(alpha = 0.65f),
                style = Stroke(width = 3.0f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = path,
                color = Color(0xFFFFF3C4),
                style = Stroke(width = 1.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        // Subtle curved CRT glass reflection sheen across top third
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.White.copy(alpha = 0.09f), Color.Transparent),
                startY = 0f,
                endY = h * 0.42f
            )
        )
    }
}

// Live Moog Ladder Filter Frequency Response Curve (6 / 12 / 18 / 24 dB/oct + Cutoff + Resonance peak)
@Composable
fun FilterCurveDisplay(
    cutoff: Float,
    resonance: Float,
    slopeMode: Int,
    multidrive: Float,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF15120C), Color(0xFF07080B))
                )
            )
            .border(1.2.dp, Sub37Colors.ModuleHighlight.copy(alpha = 0.7f), RoundedCornerShape(5.dp))
    ) {
        val w = size.width
        val h = size.height
        val baseY = h * 0.72f
        val topY = h * 0.14f
        val cutX = (0.08f + cutoff.coerceIn(0f, 1f) * 0.84f) * w

        // Graticule
        val gridCol = Color(0xFF262219)
        for (i in 1..7) {
            val gx = w * (i / 8f)
            drawLine(gridCol, Offset(gx, 0f), Offset(gx, h), strokeWidth = 0.8f)
        }
        drawLine(Color(0xFF383020), Offset(0f, baseY), Offset(w, baseY), strokeWidth = 0.8f)

        // Cutoff vertical guide
        drawLine(
            color = Sub37Colors.AmberLed.copy(alpha = 0.35f),
            start = Offset(cutX, 0f),
            end = Offset(cutX, h),
            strokeWidth = 1f
        )

        val slopeSteepness = when (slopeMode) {
            0 -> 4.5f   // 6 dB
            1 -> 9.0f   // 12 dB
            2 -> 15.0f  // 18 dB
            else -> 22.0f // 24 dB
        }

        val path = Path()
        val steps = 48
        for (i in 0..steps) {
            val nx = i.toFloat() / steps
            val x = nx * w
            val rel = nx - (0.08f + cutoff.coerceIn(0f, 1f) * 0.84f)

            // Passband + rolloff
            var mag = if (rel <= 0f) {
                0.55f
            } else {
                0.55f / (1f + rel * rel * slopeSteepness * 14f)
            }
            // Resonance peak right around cutoff
            val dist = rel * 14f
            val peak = resonance.coerceIn(0f, 1f) * 0.62f / (1f + dist * dist * 2.2f)
            mag = (mag + peak).coerceIn(0.02f, 1.05f)

            val y = (h - 3f) - mag * (h - topY - 4f)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }

        val traceColor = if (multidrive > 0.55f) Sub37Colors.RedLed else Sub37Colors.AmberLed
        drawPath(
            path = path,
            color = traceColor.copy(alpha = 0.25f),
            style = Stroke(width = 6.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = path,
            color = traceColor,
            style = Stroke(width = 2.0f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // CRT top reflection
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.White.copy(alpha = 0.08f), Color.Transparent),
                startY = 0f,
                endY = h * 0.4f
            )
        )
    }
}
