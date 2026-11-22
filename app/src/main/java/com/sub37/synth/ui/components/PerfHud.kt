package com.sub37.synth.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sub37.synth.audio.SynthTelemetry
import com.sub37.synth.ui.theme.Sub37Colors
import java.util.Locale

@Composable
fun PerfHud(
    telemetry: SynthTelemetry,
    modifier: Modifier = Modifier
) {
    val cpuColor = when {
        telemetry.cpuLoadPercent > 65f -> Sub37Colors.RedLed
        telemetry.cpuLoadPercent > 35f -> Sub37Colors.AmberLed
        else -> Sub37Colors.GreenLed
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Sub37Colors.ModuleBg)
            .border(1.dp, Sub37Colors.ModuleBorder, RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        // Peak Meter Bar
        Canvas(
            modifier = Modifier
                .width(42.dp)
                .height(8.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color(0xFF0E1014))
        ) {
            val fill = telemetry.peakLevel.coerceIn(0f, 1f)
            val barColor = when {
                telemetry.clipped || fill > 0.92f -> Sub37Colors.RedLed
                fill > 0.72f -> Sub37Colors.AmberLed
                else -> Sub37Colors.GreenLed
            }
            drawRoundRect(
                color = barColor,
                size = Size(size.width * fill, size.height),
                cornerRadius = CornerRadius(2f, 2f)
            )
        }

        // Clip LED
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (telemetry.clipped) Sub37Colors.RedLed else Color(0xFF2B2E35))
        )

        // CPU%
        Text(
            text = String.format(Locale.US, "%4.1f%%", telemetry.cpuLoadPercent),
            color = cpuColor,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )

        // XRuns
        Text(
            text = "X:${telemetry.xrunCount}",
            color = if (telemetry.xrunCount > 0) Sub37Colors.RedLed else Sub37Colors.TextDim,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            softWrap = false
        )
    }
}
