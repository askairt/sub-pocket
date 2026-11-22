package com.sub37.synth.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sub37.synth.ui.theme.Sub37Colors

private val SCALES: List<Pair<String, IntArray>> = listOf(
    "MIN" to intArrayOf(0, 2, 3, 5, 7, 8, 10),
    "PENTA" to intArrayOf(0, 3, 5, 7, 10),
    "MAJ" to intArrayOf(0, 2, 4, 5, 7, 9, 11),
    "DOR" to intArrayOf(0, 2, 3, 5, 7, 9, 10),
    "PHRYG" to intArrayOf(0, 1, 3, 5, 7, 8, 10)
)

@Composable
fun XyExpressivePad(
    baseOctave: Int,
    cutoffValue: Float,
    resValue: Float,
    onCutoffChange: (Float) -> Unit,
    onResChange: (Float) -> Unit,
    onDriveChange: (Float) -> Unit,
    onNoteOn: (Int, Float) -> Unit,
    onNoteOff: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var playMode by remember { mutableStateOf(false) } // false = FILTER XY, true = PLAY XY
    var scaleIdx by remember { mutableIntStateOf(0) }
    var activeX by remember { mutableFloatStateOf(cutoffValue) }
    var activeY by remember { mutableFloatStateOf(resValue) }
    var isTouching by remember { mutableStateOf(false) }
    var currentNote by remember { mutableIntStateOf(-1) }

    val curPlayMode by rememberUpdatedState(playMode)
    val curScaleIdx by rememberUpdatedState(scaleIdx)
    val curBaseOct by rememberUpdatedState(baseOctave)
    val curOnCutoff by rememberUpdatedState(onCutoffChange)
    val curOnRes by rememberUpdatedState(onResChange)
    val curOnDrive by rememberUpdatedState(onDriveChange)
    val curOnNoteOn by rememberUpdatedState(onNoteOn)
    val curOnNoteOff by rememberUpdatedState(onNoteOff)

    fun xToScaleNote(x: Float): Int {
        val intervals = SCALES[curScaleIdx].second
        val totalDegrees = intervals.size * 2 + 1
        val deg = (x * totalDegrees).toInt().coerceIn(0, totalDegrees - 1)
        val oct = deg / intervals.size
        val semi = intervals[deg % intervals.size]
        return (48 + curBaseOct * 12 + oct * 12 + semi).coerceIn(24, 108)
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .background(Sub37Colors.HeaderBg)
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        // Sleek left mode & scale column (gives max horizontal room to the XY pad)
        Column(
            verticalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier
                .width(84.dp)
                .fillMaxHeight()
        ) {
            LedToggleButton(
                label = if (playMode) "PLAY XY" else "FILT XY",
                active = true,
                onToggle = {
                    if (currentNote >= 0) {
                        curOnNoteOff(currentNote)
                        currentNote = -1
                    }
                    playMode = !playMode
                },
                ledColor = if (playMode) Sub37Colors.GreenLed else Sub37Colors.AmberLed,
                modifier = Modifier.fillMaxWidth()
            )

            if (playMode) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(Sub37Colors.ModuleBg)
                        .border(1.dp, Sub37Colors.ModuleBorder, RoundedCornerShape(4.dp))
                        .clickable { scaleIdx = (scaleIdx + 1) % SCALES.size }
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = SCALES[scaleIdx].first,
                            color = Sub37Colors.AmberLed,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(
                            text = if (currentNote >= 0) midiNoteName(currentNote) else "SCALE",
                            color = Sub37Colors.TextMuted,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1
                        )
                    }
                }
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(Sub37Colors.ModuleBg)
                        .border(1.dp, Sub37Colors.ModuleBorder, RoundedCornerShape(4.dp))
                ) {
                    Text(
                        text = "X: CUT\nY: RES\n+ DRIVE",
                        color = Sub37Colors.TextMuted,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 12.sp
                    )
                }
            }
        }

        // Large, low-overhead Expressive XY Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxSize()
                .clip(RoundedCornerShape(5.dp))
                .background(Color(0xFF0C0E12))
                .border(
                    width = if (isTouching) 1.5.dp else 1.dp,
                    color = if (isTouching) (if (playMode) Sub37Colors.GreenLed else Sub37Colors.AmberLed) else Sub37Colors.ModuleBorder,
                    shape = RoundedCornerShape(5.dp)
                )
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val ev = awaitPointerEvent()
                                val first = ev.changes.firstOrNull() ?: continue
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)

                                if (first.pressed) {
                                    val nx = (first.position.x / w).coerceIn(0f, 1f)
                                    val ny = (1f - first.position.y / h).coerceIn(0f, 1f)
                                    activeX = nx
                                    activeY = ny
                                    isTouching = true

                                    if (curPlayMode) {
                                        val note = xToScaleNote(nx)
                                        if (note != currentNote) {
                                            if (currentNote >= 0) curOnNoteOff(currentNote)
                                            currentNote = note
                                            curOnNoteOn(note, 0.85f)
                                        }
                                        curOnCutoff(0.18f + ny * 0.78f)
                                    } else {
                                        curOnCutoff(nx)
                                        curOnRes(ny * 0.92f)
                                        curOnDrive((ny * 0.75f).coerceIn(0f, 1f))
                                    }
                                } else {
                                    isTouching = false
                                    if (currentNote >= 0) {
                                        curOnNoteOff(currentNote)
                                        currentNote = -1
                                    }
                                }
                                ev.changes.forEach { it.consume() }
                            }
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val gridColor = Color(0xFF1A1E27)

                val cols = if (playMode) SCALES[scaleIdx].second.size * 2 else 8
                for (i in 1 until cols) {
                    val x = w * (i.toFloat() / cols)
                    drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                }
                for (j in 1..3) {
                    val y = h * (j * 0.25f)
                    drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                }

                val cx = (if (isTouching) activeX else cutoffValue).coerceIn(0f, 1f) * w
                val cy = (1f - (if (isTouching) activeY else resValue).coerceIn(0f, 1f)) * h
                val accent = if (playMode) Sub37Colors.GreenLed else Sub37Colors.AmberLed

                // Ambient radial plasma spotlight following finger
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = if (isTouching) 0.42f else 0.22f), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = if (isTouching) 115f else 68f
                    ),
                    radius = if (isTouching) 115f else 68f,
                    center = Offset(cx, cy)
                )

                drawLine(accent.copy(alpha = 0.45f), Offset(cx, 0f), Offset(cx, h), strokeWidth = 1.4f)
                drawLine(accent.copy(alpha = 0.45f), Offset(0f, cy), Offset(w, cy), strokeWidth = 1.4f)
                drawCircle(accent, radius = 7.5f, center = Offset(cx, cy))
                drawCircle(Color.White, radius = 13f, center = Offset(cx, cy), style = Stroke(width = 1.6f))
            }

            // Subtle corner axis hint
            Text(
                text = if (playMode) "↑ CUTOFF   |   PITCH (${SCALES[scaleIdx].first}) →" else "↑ RES / DRIVE   |   CUTOFF →",
                color = Sub37Colors.TextDim.copy(alpha = 0.65f),
                fontSize = 8.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            )
        }
    }
}
