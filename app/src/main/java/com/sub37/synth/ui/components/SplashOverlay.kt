package com.sub37.synth.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sub37.synth.audio.NativeSynth
import com.sub37.synth.audio.ParamId
import com.sub37.synth.ui.theme.Sub37Colors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SubPocketSplashOverlay(
    onFinished: () -> Unit
) {
    val knobSweep = remember { Animatable(0f) }
    val wavePhase = remember { Animatable(0f) }
    val logoAlpha = remember { Animatable(0f) }
    val subAlpha = remember { Animatable(0f) }
    val overlayAlpha = remember { Animatable(1f) }

    fun finishCleanly() {
        NativeSynth.nativeNoteOff(48)
        NativeSynth.nativeNoteOff(55)
        onFinished()
    }

    LaunchedEffect(Unit) {
        // Configure lush Duo-Mode analog warm-up timbre on our own Sub Pocket DSP engine
        NativeSynth.nativeSetParam(ParamId.SEQ_RUN, 0f)
        NativeSynth.nativeSetParam(ParamId.ARP_RUN, 0f)
        NativeSynth.nativeSetParam(ParamId.DUO_MODE, 1f)
        NativeSynth.nativeSetParam(ParamId.OSC1_OCTAVE, 1f)
        NativeSynth.nativeSetParam(ParamId.OSC2_OCTAVE, 1f)
        NativeSynth.nativeSetParam(ParamId.OSC1_WAVE, 0.36f)
        NativeSynth.nativeSetParam(ParamId.OSC2_WAVE, 0.52f)
        NativeSynth.nativeSetParam(ParamId.OSC2_BEAT, 0.55f)
        NativeSynth.nativeSetParam(ParamId.OSC1_LEVEL, 0.80f)
        NativeSynth.nativeSetParam(ParamId.OSC2_LEVEL, 0.78f)
        NativeSynth.nativeSetParam(ParamId.SUB_LEVEL, 0.45f)
        NativeSynth.nativeSetParam(ParamId.FEEDBACK_LEVEL, 0.22f)
        NativeSynth.nativeSetParam(ParamId.FILTER_SLOPE, 3f) // 24dB Moog Ladder
        NativeSynth.nativeSetParam(ParamId.FILTER_CUTOFF, 0.16f)
        NativeSynth.nativeSetParam(ParamId.FILTER_RESONANCE, 0.46f)
        NativeSynth.nativeSetParam(ParamId.FILTER_MULTIDRIVE, 0.30f)
        NativeSynth.nativeSetParam(ParamId.FILTER_EG_AMOUNT, 0.56f)
        NativeSynth.nativeSetParam(ParamId.AENV_ATTACK, 0.18f)
        NativeSynth.nativeSetParam(ParamId.AENV_SUSTAIN, 0.85f)
        NativeSynth.nativeSetParam(ParamId.AENV_RELEASE, 0.48f)
        NativeSynth.nativeSetParam(ParamId.CHORUS_MIX, 0.55f)
        NativeSynth.nativeSetParam(ParamId.DELAY_MIX, 0.32f)
        NativeSynth.nativeSetParam(ParamId.DELAY_FEEDBACK, 0.42f)
        NativeSynth.nativeSetParam(ParamId.REVERB_MIX, 0.52f)
        NativeSynth.nativeSetParam(ParamId.REVERB_DECAY, 0.68f)
        NativeSynth.nativeSetParam(ParamId.MASTER_VOLUME, 0.72f)

        // Small settle delay so Oboe stream is guaranteed started
        delay(80)
        // Trigger warm paraphonic fifth (C3 + G3)
        NativeSynth.nativeNoteOn(48, 0.85f)
        NativeSynth.nativeNoteOn(55, 0.82f)

        // 1. Analog knob sweep + real-time Moog Ladder Filter cutoff sweep synced to animation!
        launch {
            knobSweep.animateTo(0.74f, animationSpec = tween(durationMillis = 980, easing = FastOutSlowInEasing)) {
                val cutoff = 0.16f + (value / 0.74f) * 0.60f
                NativeSynth.nativeSetParam(ParamId.FILTER_CUTOFF, cutoff)
            }
        }
        launch {
            wavePhase.animateTo(4f * PI.toFloat(), animationSpec = tween(durationMillis = 1900, easing = LinearEasing))
        }
        // 2. Wordmark fade-in
        launch {
            delay(260)
            logoAlpha.animateTo(1f, animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing))
        }
        // 3. Subtitle reference credit fade-in + release chord into lush reverb/delay tail
        launch {
            delay(620)
            subAlpha.animateTo(1f, animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing))
        }
        launch {
            delay(1120)
            NativeSynth.nativeNoteOff(48)
            NativeSynth.nativeNoteOff(55)
        }
        // 4. Hold briefly while reverb blooms, then smooth crossfade into the live synth
        delay(1900)
        overlayAlpha.animateTo(0f, animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing))
        finishCleanly()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(overlayAlpha.value)
            .background(Sub37Colors.ChassisBrush)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { finishCleanly() }
            )
    ) {
        // Left & Right Walnut Wood Cheeks
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .width(16.dp)
                    .fillMaxHeight()
                    .background(Sub37Colors.WoodBrush)
            )
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .width(16.dp)
                    .fillMaxHeight()
                    .background(Sub37Colors.WoodBrush)
            )
        }

        // Background ambient amber radial warmth + pulsing CRT phosphor waveform
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.45f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Sub37Colors.AmberLed.copy(alpha = 0.14f * knobSweep.value), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = h * 0.85f
                ),
                radius = h * 0.85f,
                center = Offset(cx, cy)
            )

            // Pulsing CRT phosphor analog waveform spanning the chassis
            val path = Path()
            val steps = 96
            val amp = h * 0.085f * knobSweep.value
            val phase = wavePhase.value
            for (i in 0..steps) {
                val nx = i.toFloat() / steps
                val x = nx * w
                // Edge taper window
                val env = sin(nx * PI).toFloat()
                val raw = sin(nx * 6f * PI + phase).toFloat() + 0.35f * sin(nx * 12f * PI + phase * 1.5f).toFloat()
                val y = cy + raw * amp * env
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = Sub37Colors.AmberLed.copy(alpha = 0.16f),
                style = Stroke(width = 8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = path,
                color = Sub37Colors.AmberLed.copy(alpha = 0.42f),
                style = Stroke(width = 2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        // Centerpiece: Animated 3D Moog Emblem Knob + SUB POCKET Wordmark + Sub 37 Reference Subtitle
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 32.dp)
        ) {
            // Animated 3D Rotary Knob Emblem
            Canvas(modifier = Modifier.size(76.dp)) {
                val dim = size.minDimension
                val center = Offset(size.width * 0.5f, size.height * 0.5f)
                val arcR = dim * 0.43f
                val strokeW = dim * 0.075f
                val arcTopLeft = Offset(center.x - arcR, center.y - arcR)
                val arcSize = Size(arcR * 2f, arcR * 2f)

                drawArc(
                    color = Sub37Colors.KnobTrack,
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )

                val sweep = knobSweep.value * 270f
                drawArc(
                    color = Sub37Colors.AmberLed.copy(alpha = 0.38f),
                    startAngle = 135f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW * 2.2f, cap = StrokeCap.Round)
                )
                drawArc(
                    color = Sub37Colors.AmberLed,
                    startAngle = 135f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )

                val skirtR = arcR * 0.78f
                drawCircle(Color.Black.copy(alpha = 0.7f), radius = skirtR * 1.05f, center = Offset(center.x + 2f, center.y + 3.5f))
                drawCircle(
                    brush = Brush.linearGradient(listOf(Sub37Colors.KnobRing, Sub37Colors.KnobSkirt)),
                    radius = skirtR,
                    center = center
                )
                val capR = skirtR * 0.76f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Sub37Colors.KnobCapLight, Sub37Colors.KnobCap, Sub37Colors.KnobCapDark),
                        center = Offset(center.x - capR * 0.25f, center.y - capR * 0.25f),
                        radius = capR * 1.4f
                    ),
                    radius = capR,
                    center = center
                )

                val angRad = Math.toRadians((135f + sweep).toDouble())
                val pc = cos(angRad).toFloat()
                val ps = sin(angRad).toFloat()
                drawLine(
                    color = Color.White,
                    start = Offset(center.x + capR * 0.22f * pc, center.y + capR * 0.22f * ps),
                    end = Offset(center.x + skirtR * 0.90f * pc, center.y + skirtR * 0.90f * ps),
                    strokeWidth = 3.2f,
                    cap = StrokeCap.Round
                )
            }

            Spacer(Modifier.height(10.dp))

            // Brand Wordmark
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.alpha(logoAlpha.value)
            ) {
                Text(
                    text = "SUB POCKET",
                    color = Sub37Colors.TextPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 5.sp
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(Sub37Colors.AmberLed)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "ANALOG",
                        color = Color.Black,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.2.sp
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Reference Credit Subtitle
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .alpha(subAlpha.value)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(0xAA0C0E13))
                    .border(1.dp, Sub37Colors.ModuleBorder, RoundedCornerShape(5.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "PARAPHONIC LADDER SYNTHESIZER • NATIVE C++20 DSP",
                    color = Sub37Colors.AmberLed,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Based on the architecture & sound reference of the Moog Sub 37  •  v1.1.1",
                    color = Sub37Colors.TextMuted,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}
