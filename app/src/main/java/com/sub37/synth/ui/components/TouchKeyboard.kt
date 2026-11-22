package com.sub37.synth.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sub37.synth.ui.theme.Sub37Colors

// Optimized 12-white-key (C..G, 20 chromatic keys) multi-touch keyboard + Octave + Pitch/Mod wheels.
// Bigger key targets (+25% wider), taller strip, zero per-frame allocations during touch/glissando.
@Composable
fun TouchKeyboardStrip(
    baseOctave: Int,
    onOctaveDelta: (Int) -> Unit,
    onNoteOn: (Int, Float) -> Unit,
    onNoteOff: (Int) -> Unit,
    onPitchBend: (Float) -> Unit,
    onModWheel: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = modifier
            .background(Sub37Colors.HeaderBg)
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        // Octave shift column
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .width(34.dp)
                .fillMaxHeight()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp))
                    .background(Sub37Colors.KnobCap)
                    .border(1.dp, Sub37Colors.ModuleBorder, RoundedCornerShape(4.dp))
                    .clickable { onOctaveDelta(1) }
            ) {
                Text("+", color = Sub37Colors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            Text(
                text = "C${3 + baseOctave}",
                color = Sub37Colors.AmberLed,
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp))
                    .background(Sub37Colors.KnobCap)
                    .border(1.dp, Sub37Colors.ModuleBorder, RoundedCornerShape(4.dp))
                    .clickable { onOctaveDelta(-1) }
            ) {
                Text("-", color = Sub37Colors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }

        PitchModWheels(
            onPitchBend = onPitchBend,
            onModWheel = onModWheel,
            modifier = Modifier
                .width(58.dp)
                .fillMaxHeight()
        )
        MultiTouchPiano(
            baseMidiNote = 48 + baseOctave * 12,
            onNoteOn = onNoteOn,
            onNoteOff = onNoteOff,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )
    }
}

@Composable
private fun PitchModWheels(
    onPitchBend: (Float) -> Unit,
    onModWheel: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var pitch by remember { mutableFloatStateOf(0f) } // -1..1
    var mod by remember { mutableFloatStateOf(0f) }   // 0..1

    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = modifier
    ) {
        WheelControl(
            label = "PB",
            normalizedPos = (pitch + 1f) * 0.5f,
            springCenter = true,
            onChange = { pos ->
                pitch = (pos * 2f - 1f).coerceIn(-1f, 1f)
                onPitchBend(pitch)
            },
            onRelease = {
                pitch = 0f
                onPitchBend(0f)
            },
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )
        WheelControl(
            label = "MW",
            normalizedPos = mod,
            springCenter = false,
            onChange = { pos ->
                mod = pos.coerceIn(0f, 1f)
                onModWheel(mod)
            },
            onRelease = {},
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )
    }
}

@Composable
private fun WheelControl(
    label: String,
    normalizedPos: Float,
    springCenter: Boolean,
    onChange: (Float) -> Unit,
    onRelease: () -> Unit,
    modifier: Modifier = Modifier
) {
    val curPos by rememberUpdatedState(normalizedPos)
    val curOnChange by rememberUpdatedState(onChange)
    val curOnRelease by rememberUpdatedState(onRelease)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxSize()
                .clip(RoundedCornerShape(4.dp))
                .background(Sub37Colors.ModuleBg)
                .border(1.dp, Sub37Colors.ModuleBorder, RoundedCornerShape(4.dp))
                .pointerInput(springCenter) {
                    detectVerticalDragGestures(
                        onDragEnd = { if (springCenter) curOnRelease() },
                        onDragCancel = { if (springCenter) curOnRelease() }
                    ) { change, dragAmount ->
                        change.consume()
                        val h = size.height.coerceAtLeast(1).toFloat()
                        val next = (curPos - dragAmount / h).coerceIn(0f, 1f)
                        curOnChange(next)
                    }
                }
        ) {
            if (springCenter) {
                drawLine(
                    color = Sub37Colors.ModuleBorder,
                    start = Offset(2f, size.height * 0.5f),
                    end = Offset(size.width - 2f, size.height * 0.5f),
                    strokeWidth = 2f
                )
            }
            val y = size.height * (1f - normalizedPos)
            val thumbH = 16f
            drawRoundRect(
                color = Sub37Colors.AmberLed,
                topLeft = Offset(3f, (y - thumbH * 0.5f).coerceIn(2f, size.height - thumbH - 2f)),
                size = Size(size.width - 6f, thumbH),
                cornerRadius = CornerRadius(3f, 3f)
            )
        }
        Text(
            text = label,
            color = Sub37Colors.TextMuted,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun MultiTouchPiano(
    baseMidiNote: Int,
    onNoteOn: (Int, Float) -> Unit,
    onNoteOff: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    // 12 wide white keys (C..G, 20 chromatic notes) for comfortable mobile playing
    val whiteOffsets = remember { intArrayOf(0, 2, 4, 5, 7, 9, 11, 12, 14, 16, 17, 19) }
    val blackAfterWhite = remember {
        arrayOf(
            intArrayOf(0, 1), intArrayOf(1, 3), intArrayOf(3, 6), intArrayOf(4, 8), intArrayOf(5, 10),
            intArrayOf(7, 13), intArrayOf(8, 15), intArrayOf(10, 18)
        )
    }

    // Zero-allocation pressed-note tracker
    val pointerNotes = remember { HashMap<PointerId, Int>(8) }
    val noteRefCount = remember { IntArray(128) }
    var drawTick by remember { mutableIntStateOf(0) }

    val curBase by rememberUpdatedState(baseMidiNote)
    val curOnNoteOn by rememberUpdatedState(onNoteOn)
    val curOnNoteOff by rememberUpdatedState(onNoteOff)

    fun hitTestNote(x: Float, y: Float, w: Float, h: Float): Int {
        val whiteW = w / whiteOffsets.size
        val blackH = h * 0.58f
        val blackW = whiteW * 0.66f

        if (y <= blackH) {
            for (pair in blackAfterWhite) {
                val cx = (pair[0] + 1) * whiteW
                if (x >= cx - blackW * 0.5f && x <= cx + blackW * 0.5f) {
                    return (curBase + pair[1]).coerceIn(12, 115)
                }
            }
        }
        val idx = (x / whiteW).toInt().coerceIn(0, whiteOffsets.lastIndex)
        return (curBase + whiteOffsets[idx]).coerceIn(12, 115)
    }

    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        var dirty = false

                        for (change in event.changes) {
                            val id = change.id
                            if (change.pressed) {
                                val note = hitTestNote(change.position.x, change.position.y, w, h)
                                val vel = (0.35f + 0.65f * (change.position.y / h)).coerceIn(0.25f, 1f)
                                val prev = pointerNotes[id]
                                if (prev == null) {
                                    pointerNotes[id] = note
                                    noteRefCount[note]++
                                    curOnNoteOn(note, vel)
                                    dirty = true
                                } else if (prev != note) {
                                    pointerNotes[id] = note
                                    noteRefCount[prev] = (noteRefCount[prev] - 1).coerceAtLeast(0)
                                    if (noteRefCount[prev] == 0) curOnNoteOff(prev)
                                    noteRefCount[note]++
                                    curOnNoteOn(note, vel)
                                    dirty = true
                                }
                            } else {
                                val prev = pointerNotes.remove(id)
                                if (prev != null) {
                                    noteRefCount[prev] = (noteRefCount[prev] - 1).coerceAtLeast(0)
                                    if (noteRefCount[prev] == 0) curOnNoteOff(prev)
                                    dirty = true
                                }
                            }
                            change.consume()
                        }
                        if (dirty) drawTick++
                    }
                }
            }
    ) {
        @Suppress("UNUSED_EXPRESSION")
        drawTick

        val whiteW = size.width / whiteOffsets.size
        val blackH = size.height * 0.58f
        val blackW = whiteW * 0.66f
        val corner = CornerRadius(5f, 5f)
        val whiteBrush = Brush.verticalGradient(
            listOf(Sub37Colors.WhiteKeyTop, Sub37Colors.WhiteKey, Sub37Colors.WhiteKeyBottom)
        )
        val whitePressedBrush = Brush.verticalGradient(
            listOf(Color(0xFFFFF3C4), Sub37Colors.WhiteKeyPressed, Sub37Colors.AmberDeep)
        )
        val blackBrush = Brush.verticalGradient(
            listOf(Sub37Colors.BlackKeyTop, Sub37Colors.BlackKey, Color(0xFF0A0B0F))
        )
        val blackPressedBrush = Brush.verticalGradient(
            listOf(Color(0xFFFFC145), Sub37Colors.BlackKeyPressed, Color(0xFFB45309))
        )

        // Draw 3D sculpted white keys
        for (i in whiteOffsets.indices) {
            val midi = (baseMidiNote + whiteOffsets[i]).coerceIn(0, 127)
            val pressed = noteRefCount[midi] > 0
            val left = i * whiteW + 1.2f
            val keyW = whiteW - 2.4f
            drawRoundRect(
                brush = if (pressed) whitePressedBrush else whiteBrush,
                topLeft = Offset(left, 0f),
                size = Size(keyW, size.height - 2f),
                cornerRadius = corner
            )
            // 3D front lip bevel
            drawRect(
                color = Color.Black.copy(alpha = if (pressed) 0.12f else 0.24f),
                topLeft = Offset(left, size.height - 7f),
                size = Size(keyW, 5f)
            )
            // Top keybed shadow
            drawRect(
                color = Color.Black.copy(alpha = 0.20f),
                topLeft = Offset(left, 0f),
                size = Size(keyW, 4f)
            )
            // Amber LED dot on C keys
            if (whiteOffsets[i] % 12 == 0) {
                drawCircle(
                    color = Sub37Colors.AmberLed.copy(alpha = 0.9f),
                    radius = 3.5f,
                    center = Offset(left + keyW * 0.5f, size.height - 15f)
                )
            }
        }

        // Draw 3D sculpted black keys
        for (pair in blackAfterWhite) {
            val midi = (baseMidiNote + pair[1]).coerceIn(0, 127)
            val pressed = noteRefCount[midi] > 0
            val left = (pair[0] + 1) * whiteW - blackW * 0.5f
            // Cast shadow onto adjacent white keys
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.45f),
                topLeft = Offset(left + 2.5f, 2f),
                size = Size(blackW, blackH + 2f),
                cornerRadius = corner
            )
            drawRoundRect(
                brush = if (pressed) blackPressedBrush else blackBrush,
                topLeft = Offset(left, 0f),
                size = Size(blackW, blackH),
                cornerRadius = corner
            )
            // Top beveled ebony face sheen
            drawRoundRect(
                color = Color.White.copy(alpha = if (pressed) 0.22f else 0.12f),
                topLeft = Offset(left + 3.5f, 3f),
                size = Size(blackW - 7f, blackH - 13f),
                cornerRadius = CornerRadius(2.5f, 2.5f)
            )
        }
    }
}
