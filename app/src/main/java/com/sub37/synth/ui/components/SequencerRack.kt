package com.sub37.synth.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sub37.synth.audio.ParamId
import com.sub37.synth.audio.SeqStepData
import com.sub37.synth.ui.theme.Sub37Colors
import kotlin.math.roundToInt

private val NOTE_NAMES = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

fun midiNoteName(midi: Int): String {
    val safe = midi.coerceIn(0, 127)
    val oct = (safe / 12) - 1
    return "${NOTE_NAMES[safe % 12]}$oct"
}

@Composable
fun SequencerRack(
    params: List<Float>,
    steps: List<SeqStepData>,
    playhead: Int,
    selectedStep: Int,
    stepRecordMode: Boolean,
    onSelectStep: (Int) -> Unit,
    onToggleStepRecord: () -> Unit,
    onUpdateStep: (Int, SeqStepData) -> Unit,
    onLoadPattern: (Int) -> Unit,
    onSaveSeqClick: () -> Unit,
    onLoadSeqClick: () -> Unit,
    onResetSeq: () -> Unit,
    onParamChange: (Int, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var page by remember { mutableIntStateOf(0) }
    val haptic = LocalHapticFeedback.current
    val tapTimes = remember { mutableStateListOf<Long>() }
    var lastTapMs by remember { mutableLongStateOf(0L) }

    fun onTapTempo() {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val now = System.currentTimeMillis()
        if (now - lastTapMs > 2000L) {
            tapTimes.clear()
        }
        lastTapMs = now
        tapTimes.add(now)
        if (tapTimes.size > 5) tapTimes.removeAt(0)
        if (tapTimes.size >= 2) {
            var sum = 0L
            for (i in 1 until tapTimes.size) sum += (tapTimes[i] - tapTimes[i - 1])
            val avgMs = sum.toFloat() / (tapTimes.size - 1)
            if (avgMs > 200f) {
                val newBpm = (60000f / avgMs).coerceIn(40f, 240f)
                onParamChange(ParamId.SEQ_BPM, newBpm)
            }
        }
    }

    val seqRun = params[ParamId.SEQ_RUN] >= 0.5f
    val seqLen = params[ParamId.SEQ_LENGTH].roundToInt().coerceIn(1, 64)
    val bpm = params[ParamId.SEQ_BPM].roundToInt().coerceIn(40, 240)
    val bpmNorm = ((bpm - 40f) / 200f).coerceIn(0f, 1f)

    val lenOptions = listOf(8, 16, 32, 64)
    val lenIdx = lenOptions.indexOf(seqLen).let { if (it >= 0) it else 1 }

    Column(
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        // --- ROW 1: TRANSPORT & CLOCK (horizontally scrollable so nothing ever clips) ---
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(Sub37Colors.ModuleBg)
                .border(1.dp, Sub37Colors.ModuleBorder, RoundedCornerShape(6.dp))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 5.dp)
        ) {
            LedToggleButton(
                label = if (seqRun) "STOP" else "PLAY",
                active = seqRun,
                onToggle = { onParamChange(ParamId.SEQ_RUN, if (seqRun) 0f else 1f) },
                ledColor = Sub37Colors.GreenLed
            )
            LedToggleButton(
                label = "STEP REC",
                active = stepRecordMode,
                onToggle = onToggleStepRecord,
                ledColor = Sub37Colors.RedLed
            )

            RotaryKnob(
                label = "BPM",
                value = bpmNorm,
                onValueChange = { onParamChange(ParamId.SEQ_BPM, 40f + it * 200f) },
                defaultValue = 0.4f,
                size = 34.dp,
                valueText = "$bpm"
            )
            SeqMiniButton("TAP", ::onTapTempo)
            RotaryKnob(
                label = "GATE",
                value = params[ParamId.SEQ_GATE_LENGTH],
                onValueChange = { onParamChange(ParamId.SEQ_GATE_LENGTH, it) },
                defaultValue = 0.55f,
                size = 34.dp
            )
            RotaryKnob(
                label = "SWING",
                value = params[ParamId.SEQ_SWING],
                onValueChange = { onParamChange(ParamId.SEQ_SWING, it) },
                defaultValue = 0f,
                size = 34.dp
            )

            SegmentedSelector(
                label = "DIV",
                options = listOf("1/4", "1/8", "1/16", "1/32"),
                selectedIndex = params[ParamId.SEQ_CLOCK_DIV].roundToInt().coerceIn(0, 3),
                onSelect = { onParamChange(ParamId.SEQ_CLOCK_DIV, it.toFloat()) }
            )
            SegmentedSelector(
                label = "LEN",
                options = listOf("8", "16", "32", "64"),
                selectedIndex = lenIdx,
                onSelect = { onParamChange(ParamId.SEQ_LENGTH, lenOptions[it].toFloat()) }
            )
            SegmentedSelector(
                label = "DIR",
                options = listOf("FWD", "REV", "P-P", "RND"),
                selectedIndex = params[ParamId.SEQ_DIRECTION].roundToInt().coerceIn(0, 3),
                onSelect = { onParamChange(ParamId.SEQ_DIRECTION, it.toFloat()) }
            )
        }

        // --- ROW 2: 64-STEP MATRIX (PAGE TABS + PATTERNS + 2x8 STEP PADS) ---
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(Sub37Colors.ModuleBg)
                .border(1.dp, Sub37Colors.ModuleBorder, RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 5.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                Text(
                    text = "64-STEP",
                    color = Sub37Colors.AmberLed,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    softWrap = false
                )
                listOf("1-16", "17-32", "33-48", "49-64").forEachIndexed { idx, label ->
                    val hasPlayhead = seqRun && (playhead / 16 == idx)
                    LedToggleButton(
                        label = label,
                        active = page == idx,
                        onToggle = { page = idx },
                        ledColor = if (hasPlayhead) Sub37Colors.GreenLed else Sub37Colors.AmberLed
                    )
                }
                Spacer(Modifier.size(8.dp))
                SeqMiniButton("STRNGR") {
                    onParamChange(ParamId.SEQ_BPM, 84f)
                    onParamChange(ParamId.SEQ_CLOCK_DIV, 2f)
                    onLoadPattern(0)
                }
                SeqMiniButton("ACID") { onLoadPattern(1) }
                SeqMiniButton("BERLIN") { onLoadPattern(2) }
                SeqMiniButton("TECH") { onLoadPattern(3) }
                SeqMiniButton("SAV SEQ", onSaveSeqClick)
                SeqMiniButton("LOAD SEQ", onLoadSeqClick)
                SeqMiniButton("RST", onResetSeq)
            }

            Spacer(Modifier.height(5.dp))

            val baseIdx = page * 16
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (row in 0..1) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        for (col in 0..7) {
                            val stepIdx = baseIdx + row * 8 + col
                            val step = steps.getOrNull(stepIdx) ?: SeqStepData()
                            val inRange = stepIdx < seqLen
                            val isPlaying = seqRun && playhead == stepIdx
                            val isSelected = selectedStep == stepIdx

                            val bg = when {
                                isPlaying -> Color(0xFF3A2D12)
                                isSelected -> Color(0xFF282D38)
                                !inRange -> Color(0xFF121418)
                                step.active -> Color(0xFF1F232B)
                                else -> Color(0xFF15171C)
                            }
                            val borderColor = when {
                                isPlaying -> Sub37Colors.GreenLed
                                isSelected -> Sub37Colors.AmberLed
                                else -> Sub37Colors.ModuleBorder
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(bg)
                                    .border(if (isSelected || isPlaying) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(4.dp))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        if (isSelected) {
                                            onUpdateStep(stepIdx, step.copy(active = !step.active))
                                        } else {
                                            onSelectStep(stepIdx)
                                        }
                                    }
                                    .padding(vertical = 3.dp, horizontal = 3.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "${stepIdx + 1}",
                                        color = if (inRange) Sub37Colors.TextDim else Color(0xFF3A3F4B),
                                        fontSize = 8.sp,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 1
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        if (step.accent && step.active) {
                                            Box(Modifier.size(5.dp).clip(CircleShape).background(Sub37Colors.RedLed))
                                        }
                                        if (step.tie && step.active) {
                                            Box(Modifier.size(5.dp).clip(CircleShape).background(Color(0xFF38BDF8)))
                                        }
                                        Box(
                                            Modifier
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    when {
                                                        isPlaying -> Sub37Colors.GreenLed
                                                        step.active && inRange -> Sub37Colors.AmberLed
                                                        else -> Color(0xFF2D3139)
                                                    }
                                                )
                                        )
                                    }
                                }
                                Text(
                                    text = if (step.active) midiNoteName(step.note) else "---",
                                    color = if (step.active && inRange) Sub37Colors.TextPrimary else Sub37Colors.TextDim,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }

        // --- ROW 3: SELECTED STEP INSPECTOR (horizontally scrollable) ---
        val cur = steps.getOrNull(selectedStep) ?: SeqStepData()
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(Sub37Colors.ModuleBg)
                .border(1.dp, Sub37Colors.ModuleBorder, RoundedCornerShape(6.dp))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(
                text = "#${selectedStep + 1} ${midiNoteName(cur.note)}",
                color = Sub37Colors.AmberLed,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )

            SeqMiniButton("OCT-") { onUpdateStep(selectedStep, cur.copy(note = (cur.note - 12).coerceIn(12, 108))) }
            SeqMiniButton("-1") { onUpdateStep(selectedStep, cur.copy(note = (cur.note - 1).coerceIn(12, 108))) }
            SeqMiniButton("+1") { onUpdateStep(selectedStep, cur.copy(note = (cur.note + 1).coerceIn(12, 108))) }
            SeqMiniButton("OCT+") { onUpdateStep(selectedStep, cur.copy(note = (cur.note + 12).coerceIn(12, 108))) }

            LedToggleButton(
                label = if (cur.active) "NOTE" else "REST",
                active = cur.active,
                onToggle = { onUpdateStep(selectedStep, cur.copy(active = !cur.active)) }
            )
            LedToggleButton(
                label = "TIE",
                active = cur.tie,
                onToggle = { onUpdateStep(selectedStep, cur.copy(tie = !cur.tie)) },
                ledColor = Color(0xFF38BDF8)
            )
            LedToggleButton(
                label = "ACC",
                active = cur.accent,
                onToggle = { onUpdateStep(selectedStep, cur.copy(accent = !cur.accent)) },
                ledColor = Sub37Colors.RedLed
            )

            RotaryKnob(
                label = "CUTOFF",
                value = (cur.modVal / 255f).coerceIn(0f, 1f),
                onValueChange = { v -> onUpdateStep(selectedStep, cur.copy(modVal = (v * 255f).roundToInt().coerceIn(0, 255))) },
                defaultValue = 0.5f,
                bipolar = true,
                size = 32.dp
            )
        }
    }
}

@Composable
private fun SeqMiniButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Sub37Colors.KnobCap)
            .border(1.dp, Sub37Colors.ModuleBorder, RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            color = Sub37Colors.TextPrimary,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}
