package com.sub37.synth.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Environment
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sub37.synth.audio.AudioStreamInfo
import com.sub37.synth.audio.NativeSynth
import com.sub37.synth.audio.ParamId
import com.sub37.synth.audio.SeqStepData
import com.sub37.synth.audio.SynthTelemetry
import com.sub37.synth.preset.PresetRepository
import com.sub37.synth.preset.SeqPreset
import com.sub37.synth.preset.SeqPresetRepository
import com.sub37.synth.preset.SynthPreset
import com.sub37.synth.ui.components.FilterCurveDisplay
import com.sub37.synth.ui.components.LedToggleButton
import com.sub37.synth.ui.components.MiniOscilloscope
import com.sub37.synth.ui.components.OscWavePreview
import com.sub37.synth.ui.components.PatchBrowserDialog
import com.sub37.synth.ui.components.PerfHud
import com.sub37.synth.ui.components.RotaryKnob
import com.sub37.synth.ui.components.SegmentedSelector
import com.sub37.synth.ui.components.SequencerRack
import com.sub37.synth.ui.components.TouchKeyboardStrip
import com.sub37.synth.ui.components.XyExpressivePad
import com.sub37.synth.ui.manual.SynthManualDialog
import com.sub37.synth.ui.theme.Sub37Colors
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SynthScreen(
    midiStatus: String,
    splashActive: Boolean = false
) {
    val context = LocalContext.current
    val repo = remember { PresetRepository(context) }
    val seqRepo = remember { SeqPresetRepository(context) }
    var presets by remember { mutableStateOf(repo.loadAllPresets()) }
    var seqPresets by remember { mutableStateOf(seqRepo.loadAll()) }
    var presetIdx by remember { mutableIntStateOf(0) }

    val params = remember {
        mutableStateListOf<Float>().apply {
            val init = presets.firstOrNull()?.params ?: PresetRepository.defaultParams()
            for (v in init) add(v)
        }
    }

    var activeTab by remember { mutableIntStateOf(0) } // 0 = SYNTH, 1 = SEQ 64, 2 = FX/MOD
    var bottomMode by remember { mutableIntStateOf(1) } // 0 = HIDDEN, 1 = KEYS, 2 = XY PAD
    var kbOctave by remember { mutableIntStateOf(0) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showSaveSeqDialog by remember { mutableStateOf(false) }
    var showLoadSeqDialog by remember { mutableStateOf(false) }
    var showManualDialog by remember { mutableStateOf(false) }
    var showPatchBrowser by remember { mutableStateOf(false) }
    var showFilterCurve by remember { mutableStateOf(false) }
    var extInRunning by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }
    var saveSeqName by remember { mutableStateOf("") }

    var seqSteps by remember { mutableStateOf(NativeSynth.readAllSeqSteps()) }
    var selectedSeqStep by remember { mutableIntStateOf(0) }
    var stepRecordMode by remember { mutableStateOf(false) }

    var midiLearnArmed by remember { mutableStateOf(false) }
    var midiLearnTargetParam by remember { mutableIntStateOf(-1) }
    val midiPrefs = remember { context.getSharedPreferences("sub37_midi_cc", android.content.Context.MODE_PRIVATE) }

    var telemetry by remember { mutableStateOf(SynthTelemetry()) }
    var audioInfo by remember { mutableStateOf(AudioStreamInfo()) }
    val scopeSamples = remember { FloatArray(128) }
    var scopeVersion by remember { mutableIntStateOf(0) }
    var isRecording by remember { mutableStateOf(false) }
    var recSeconds by remember { mutableFloatStateOf(0f) }
    var lastRecFile by remember { mutableStateOf("") }

    fun setParam(id: Int, value: Float) {
        if (id in 0 until params.size) {
            if (midiLearnArmed) {
                midiLearnTargetParam = id
                NativeSynth.nativeArmMidiLearn(id)
            }
            params[id] = value
            NativeSynth.nativeSetParam(id, value)
        }
    }

    fun toggleRecording() {
        if (isRecording) {
            NativeSynth.nativeStopRecording()
            isRecording = false
            recSeconds = 0f
            Toast.makeText(context, "Saved: $lastRecFile", Toast.LENGTH_LONG).show()
        } else {
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: context.filesDir
            dir.mkdirs()
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val outFile = File(dir, "SubPocket_$stamp.wav")
            if (NativeSynth.nativeStartRecording(outFile.absolutePath)) {
                lastRecFile = outFile.name
                isRecording = true
                recSeconds = 0f
            } else {
                Toast.makeText(context, "Failed to start WAV recording", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun updateSeqStep(index: Int, data: SeqStepData) {
        NativeSynth.nativeSetSeqStep(index, data.note, data.active, data.tie, data.accent, data.modVal)
        seqSteps = seqSteps.toMutableList().also { if (index in it.indices) it[index] = data }
    }

    fun applyPreset(index: Int) {
        if (presets.isEmpty()) return
        val safeIdx = ((index % presets.size) + presets.size) % presets.size
        presetIdx = safeIdx
        val preset = presets[safeIdx]
        val p = preset.params
        for (i in 0 until minOf(p.size, params.size)) {
            params[i] = p[i]
            NativeSynth.nativeSetParam(i, p[i])
        }
        // Restore saved 64-step sequence if attached to this preset
        if (preset.seqSteps != null && preset.seqSteps.size == 64) {
            preset.seqSteps.forEachIndexed { stepIdx, s ->
                NativeSynth.nativeSetSeqStep(stepIdx, s.note, s.active, s.tie, s.accent, s.modVal)
            }
            seqSteps = preset.seqSteps
        }
    }

    val recordPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val ok = NativeSynth.nativeStartExtInput()
            extInRunning = ok
            if (ok && params[ParamId.EXT_IN_LEVEL] < 0.1f) setParam(ParamId.EXT_IN_LEVEL, 0.7f)
            Toast.makeText(context, if (ok) "EXT IN active (→ Moog Ladder)" else "EXT IN failed to open", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Mic permission required for EXT IN", Toast.LENGTH_SHORT).show()
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (text != null) {
                    val (updated, imported) = repo.importPresetJson(text)
                    presets = updated
                    if (imported != null) {
                        applyPreset(presets.lastIndex)
                        Toast.makeText(context, "Imported: ${imported.name}", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Invalid .sub37.json file", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (_: Throwable) {
                Toast.makeText(context, "Failed to read patch file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun toggleExtInput() {
        if (extInRunning) {
            NativeSynth.nativeStopExtInput()
            extInRunning = false
            setParam(ParamId.EXT_IN_LEVEL, 0f)
        } else {
            val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            if (hasPerm) {
                val ok = NativeSynth.nativeStartExtInput()
                extInRunning = ok
                if (ok && params[ParamId.EXT_IN_LEVEL] < 0.1f) setParam(ParamId.EXT_IN_LEVEL, 0.7f)
            } else {
                recordPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    // Apply initial preset once splash finishes (so the live analog boot sound isn't overwritten)
    LaunchedEffect(splashActive) {
        if (!splashActive) {
            applyPreset(0)
        }
    }

    // Restore persisted MIDI CC Learn bindings once
    LaunchedEffect(Unit) {
        for ((key, value) in midiPrefs.all) {
            val cc = key.removePrefix("cc_").toIntOrNull()
            val pId = value as? Int
            if (cc != null && pId != null) {
                NativeSynth.nativeBindMidiCc(cc, pId)
            }
        }
    }

    // Poll telemetry + oscilloscope + MIDI Learn completion at ~20Hz
    LaunchedEffect(Unit) {
        var tick = 0
        while (true) {
            telemetry = NativeSynth.readTelemetry()
            NativeSynth.nativeReadScope(scopeSamples)
            scopeVersion++
            if (isRecording) {
                recSeconds = NativeSynth.nativeGetRecordingSeconds()
            }
            if (midiLearnArmed) {
                val learnedCc = NativeSynth.nativeConsumeLearnedCc()
                if (learnedCc >= 0 && midiLearnTargetParam >= 0) {
                    midiPrefs.edit().putInt("cc_$learnedCc", midiLearnTargetParam).apply()
                    midiLearnArmed = false
                    Toast.makeText(context, "MIDI Learn: CC #$learnedCc mapped!", Toast.LENGTH_SHORT).show()
                }
            }
            if (tick % 20 == 0) {
                audioInfo = NativeSynth.readAudioInfo()
            }
            tick++
            delay(50)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(Sub37Colors.ChassisBrush)
            .displayCutoutPadding()
    ) {
        // Left Moog Walnut Wood Side Cheek
        WoodSideCheek()

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {
        // --- TOP BAR ---
        TopHeaderBar(
            currentPreset = presets.getOrNull(presetIdx),
            onPrevPreset = { applyPreset(presetIdx - 1) },
            onNextPreset = { applyPreset(presetIdx + 1) },
            onOpenPatchBrowser = { showPatchBrowser = true },
            onSaveClick = {
                saveName = "User ${presets.count { !it.isFactory } + 1}"
                showSaveDialog = true
            },
            onMutateClick = {
                val mutated = PresetRepository.mutateParams(params.toFloatArray())
                for (i in 0 until minOf(mutated.size, params.size)) {
                    params[i] = mutated[i]
                    NativeSynth.nativeSetParam(i, mutated[i])
                }
            },
            onManualClick = { showManualDialog = true },
            activeTab = activeTab,
            onTabSelect = { activeTab = it },
            seqRunning = params[ParamId.SEQ_RUN] >= 0.5f,
            onToggleSeq = {
                val next = if (params[ParamId.SEQ_RUN] >= 0.5f) 0f else 1f
                if (next >= 0.5f) setParam(ParamId.ARP_RUN, 0f)
                setParam(ParamId.SEQ_RUN, next)
            },
            arpRunning = params[ParamId.ARP_RUN] >= 0.5f,
            onToggleArp = {
                val next = if (params[ParamId.ARP_RUN] >= 0.5f) 0f else 1f
                if (next >= 0.5f) setParam(ParamId.SEQ_RUN, 0f)
                setParam(ParamId.ARP_RUN, next)
            },
            duoMode = params[ParamId.DUO_MODE] >= 0.5f,
            onToggleDuo = { setParam(ParamId.DUO_MODE, if (params[ParamId.DUO_MODE] >= 0.5f) 0f else 1f) },
            isRecording = isRecording,
            recSeconds = recSeconds,
            onToggleRec = ::toggleRecording,
            bottomMode = bottomMode,
            onCycleBottomMode = { bottomMode = (bottomMode + 1) % 3 },
            telemetry = telemetry
        )

        // --- MAIN RACK AREA ---
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp)
        ) {
            when (activeTab) {
                0 -> SynthMainRack(
                    params = params,
                    scopeSamples = scopeSamples,
                    scopeVersion = scopeVersion,
                    showFilterCurve = showFilterCurve,
                    onToggleDisplay = { showFilterCurve = !showFilterCurve },
                    onParamChange = ::setParam
                )
                1 -> SequencerRack(
                    params = params,
                    steps = seqSteps,
                    playhead = telemetry.seqStep,
                    selectedStep = selectedSeqStep,
                    stepRecordMode = stepRecordMode,
                    onSelectStep = { selectedSeqStep = it },
                    onToggleStepRecord = { stepRecordMode = !stepRecordMode },
                    onUpdateStep = ::updateSeqStep,
                    onLoadPattern = { pat ->
                        NativeSynth.nativeLoadSeqPattern(pat)
                        seqSteps = NativeSynth.readAllSeqSteps()
                    },
                    onSaveSeqClick = {
                        saveSeqName = "Seq ${seqPresets.size + 1}"
                        showSaveSeqDialog = true
                    },
                    onLoadSeqClick = { showLoadSeqDialog = true },
                    onResetSeq = { NativeSynth.nativeResetSeq() },
                    onParamChange = ::setParam
                )
                else -> ModAndGlobalRack(
                    params = params,
                    onParamChange = ::setParam,
                    audioInfo = audioInfo,
                    midiStatus = midiStatus,
                    midiLearnArmed = midiLearnArmed,
                    extInRunning = extInRunning,
                    onToggleExtIn = ::toggleExtInput,
                    onToggleMidiLearn = {
                        midiLearnArmed = !midiLearnArmed
                        if (!midiLearnArmed) NativeSynth.nativeArmMidiLearn(-1)
                        else Toast.makeText(context, "MIDI Learn ON: touch any knob, then twist MIDI CC", Toast.LENGTH_SHORT).show()
                    },
                    onExportPatch = {
                        val name = presets.getOrNull(presetIdx)?.name ?: "Sub37_Patch"
                        val file = repo.exportPresetJson(name, params.toFloatArray(), seqSteps)
                        Toast.makeText(context, "Exported: ${file.name}", Toast.LENGTH_LONG).show()
                    },
                    onPanic = { NativeSynth.nativeAllNotesOff() }
                )
            }
        }

        // --- COLLAPSIBLE BOTTOM STRIP (KEYS / XY PAD / HIDDEN) ---
        if (bottomMode == 1) {
            TouchKeyboardStrip(
                baseOctave = kbOctave,
                onOctaveDelta = { kbOctave = (kbOctave + it).coerceIn(-2, 2) },
                onNoteOn = { note, vel ->
                    if (stepRecordMode && activeTab == 1) {
                        val cur = seqSteps.getOrNull(selectedSeqStep) ?: SeqStepData()
                        updateSeqStep(selectedSeqStep, cur.copy(note = note, active = true))
                        val len = params[ParamId.SEQ_LENGTH].roundToInt().coerceIn(1, 64)
                        selectedSeqStep = (selectedSeqStep + 1) % len
                    }
                    NativeSynth.nativeNoteOn(note, vel)
                },
                onNoteOff = { note -> NativeSynth.nativeNoteOff(note) },
                onPitchBend = { NativeSynth.nativePitchBend(it) },
                onModWheel = { NativeSynth.nativeModWheel(it) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(118.dp)
            )
        } else if (bottomMode == 2) {
            XyExpressivePad(
                baseOctave = kbOctave,
                cutoffValue = params[ParamId.FILTER_CUTOFF],
                resValue = params[ParamId.FILTER_RESONANCE],
                onCutoffChange = { setParam(ParamId.FILTER_CUTOFF, it) },
                onResChange = { setParam(ParamId.FILTER_RESONANCE, it) },
                onDriveChange = { setParam(ParamId.FILTER_MULTIDRIVE, it) },
                onNoteOn = { note, vel -> NativeSynth.nativeNoteOn(note, vel) },
                onNoteOff = { note -> NativeSynth.nativeNoteOff(note) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(122.dp)
            )
        }
        } // end center chassis Column

        // Right Moog Walnut Wood Side Cheek
        WoodSideCheek()
    }

    if (showPatchBrowser) {
        PatchBrowserDialog(
            presets = presets,
            currentIndex = presetIdx,
            onSelectPreset = ::applyPreset,
            onDeleteUserPreset = { name ->
                presets = repo.deleteUserPreset(name)
                if (presetIdx >= presets.size) presetIdx = 0
            },
            onImportJsonClick = {
                importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
            onDismiss = { showPatchBrowser = false }
        )
    }

    if (showManualDialog) {
        SynthManualDialog(onDismiss = { showManualDialog = false })
    }

    if (showSaveSeqDialog) {
        AlertDialog(
            onDismissRequest = { showSaveSeqDialog = false },
            title = { Text("Save 64-Step Sequence", color = Sub37Colors.TextPrimary) },
            text = {
                OutlinedTextField(
                    value = saveSeqName,
                    onValueChange = { saveSeqName = it },
                    singleLine = true,
                    label = { Text("Sequence Name") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val seqPreset = SeqPreset(
                        name = saveSeqName,
                        bpm = params[ParamId.SEQ_BPM],
                        clockDiv = params[ParamId.SEQ_CLOCK_DIV].roundToInt(),
                        length = params[ParamId.SEQ_LENGTH].roundToInt(),
                        gateLength = params[ParamId.SEQ_GATE_LENGTH],
                        swing = params[ParamId.SEQ_SWING],
                        direction = params[ParamId.SEQ_DIRECTION].roundToInt(),
                        steps = seqSteps
                    )
                    seqPresets = seqRepo.save(seqPreset)
                    showSaveSeqDialog = false
                    Toast.makeText(context, "Saved Seq: ${seqPreset.name}", Toast.LENGTH_SHORT).show()
                }) {
                    Text("SAVE", color = Sub37Colors.AmberLed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveSeqDialog = false }) {
                    Text("CANCEL", color = Sub37Colors.TextMuted)
                }
            },
            containerColor = Sub37Colors.ModuleBg
        )
    }

    if (showLoadSeqDialog) {
        AlertDialog(
            onDismissRequest = { showLoadSeqDialog = false },
            title = { Text("Saved Sequences (${seqPresets.size})", color = Sub37Colors.AmberLed) },
            text = {
                if (seqPresets.isEmpty()) {
                    Text("No saved sequences yet. Tap SAV SEQ to save your current 64-step pattern.", color = Sub37Colors.TextMuted, fontSize = 11.sp)
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.verticalScroll(rememberScrollState())
                    ) {
                        seqPresets.forEach { sp ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(Sub37Colors.ChassisMid)
                                    .border(1.dp, Sub37Colors.ModuleBorder, RoundedCornerShape(5.dp))
                                    .clickable {
                                        setParam(ParamId.SEQ_BPM, sp.bpm)
                                        setParam(ParamId.SEQ_CLOCK_DIV, sp.clockDiv.toFloat())
                                        setParam(ParamId.SEQ_LENGTH, sp.length.toFloat())
                                        setParam(ParamId.SEQ_GATE_LENGTH, sp.gateLength)
                                        setParam(ParamId.SEQ_SWING, sp.swing)
                                        setParam(ParamId.SEQ_DIRECTION, sp.direction.toFloat())
                                        sp.steps.forEachIndexed { idx, s ->
                                            NativeSynth.nativeSetSeqStep(idx, s.note, s.active, s.tie, s.accent, s.modVal)
                                        }
                                        seqSteps = sp.steps
                                        showLoadSeqDialog = false
                                        Toast.makeText(context, "Loaded Seq: ${sp.name}", Toast.LENGTH_SHORT).show()
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Column {
                                    Text(sp.name, color = Sub37Colors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Text("${sp.bpm.roundToInt()} BPM • ${sp.length} steps", color = Sub37Colors.TextDim, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                                }
                                Text(
                                    text = "🗑",
                                    fontSize = 12.sp,
                                    modifier = Modifier
                                        .clickable { seqPresets = seqRepo.delete(sp.name) }
                                        .padding(4.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLoadSeqDialog = false }) {
                    Text("CLOSE", color = Sub37Colors.TextMuted)
                }
            },
            containerColor = Sub37Colors.ModuleBg
        )
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save User Patch", color = Sub37Colors.TextPrimary) },
            text = {
                OutlinedTextField(
                    value = saveName,
                    onValueChange = { saveName = it },
                    singleLine = true,
                    label = { Text("Patch Name") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    presets = repo.saveUserPreset(saveName, params.toFloatArray(), seqSteps)
                    presetIdx = presets.lastIndex
                    showSaveDialog = false
                }) {
                    Text("SAVE", color = Sub37Colors.AmberLed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text("CANCEL", color = Sub37Colors.TextMuted)
                }
            },
            containerColor = Sub37Colors.ModuleBg
        )
    }
}

@Composable
private fun TopHeaderBar(
    currentPreset: SynthPreset?,
    onPrevPreset: () -> Unit,
    onNextPreset: () -> Unit,
    onOpenPatchBrowser: () -> Unit,
    onSaveClick: () -> Unit,
    onMutateClick: () -> Unit,
    onManualClick: () -> Unit,
    activeTab: Int,
    onTabSelect: (Int) -> Unit,
    seqRunning: Boolean,
    onToggleSeq: () -> Unit,
    arpRunning: Boolean,
    onToggleArp: () -> Unit,
    duoMode: Boolean,
    onToggleDuo: () -> Unit,
    isRecording: Boolean,
    recSeconds: Float,
    onToggleRec: () -> Unit,
    bottomMode: Int,
    onCycleBottomMode: () -> Unit,
    telemetry: SynthTelemetry
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(Sub37Colors.HeaderBrush)
            .border(width = 1.dp, color = Sub37Colors.ModuleHighlight.copy(alpha = 0.5f))
            .padding(horizontal = 5.dp, vertical = 3.dp)
    ) {
        // Left compact controls (fits cleanly on 1 screen without swiping!)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState())
        ) {
            Text(
                text = "SUB·PKT",
                color = Sub37Colors.AmberLed,
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.8.sp,
                maxLines = 1,
                softWrap = false
            )

            // Compact Preset switcher
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(Sub37Colors.ModuleBg)
                    .border(1.dp, Sub37Colors.ModuleBorder, RoundedCornerShape(4.dp))
                    .padding(horizontal = 2.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "◀",
                    color = Sub37Colors.TextPrimary,
                    fontSize = 9.sp,
                    modifier = Modifier
                        .clickable(onClick = onPrevPreset)
                        .padding(horizontal = 3.dp, vertical = 2.dp)
                )
                Text(
                    text = (currentPreset?.name ?: "Init").take(13),
                    color = Sub37Colors.TextPrimary,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .clickable(onClick = onOpenPatchBrowser)
                        .padding(horizontal = 3.dp, vertical = 2.dp)
                )
                Text(
                    text = "▶",
                    color = Sub37Colors.TextPrimary,
                    fontSize = 9.sp,
                    modifier = Modifier
                        .clickable(onClick = onNextPreset)
                        .padding(horizontal = 3.dp, vertical = 2.dp)
                )
            }

            SmallActionChip("SAV", onSaveClick)
            SmallActionChip("⚡", onMutateClick)
            SmallActionChip("?", onManualClick)

            // Compact Tabs
            LedToggleButton("SYN", active = activeTab == 0, onToggle = { onTabSelect(0) })
            LedToggleButton("SEQ", active = activeTab == 1, onToggle = { onTabSelect(1) })
            LedToggleButton("FX", active = activeTab == 2, onToggle = { onTabSelect(2) })

            // Quick Transport & Voice
            LedToggleButton(
                label = if (seqRunning) "■" else "▶",
                active = seqRunning,
                onToggle = onToggleSeq,
                ledColor = Sub37Colors.GreenLed
            )
            LedToggleButton("ARP", active = arpRunning, onToggle = onToggleArp, ledColor = Sub37Colors.GreenLed)
            LedToggleButton("DUO", active = duoMode, onToggle = onToggleDuo, ledColor = Sub37Colors.RedLed)

            // WAV Recorder
            val recSecInt = recSeconds.toInt()
            val recLabel = if (isRecording) {
                String.format(Locale.US, "■%d:%02d", recSecInt / 60, recSecInt % 60)
            } else {
                "●REC"
            }
            LedToggleButton(
                label = recLabel,
                active = isRecording,
                onToggle = onToggleRec,
                ledColor = Sub37Colors.RedLed
            )
        }

        // ALWAYS-VISIBLE pinned right controls: KEYS/XY toggle + compact Perf HUD
        val bottomLabel = when (bottomMode) {
            1 -> "KEYS"
            2 -> "XY"
            else -> "HIDE"
        }
        LedToggleButton(
            label = bottomLabel,
            active = bottomMode != 0,
            onToggle = onCycleBottomMode,
            ledColor = if (bottomMode == 2) Sub37Colors.GreenLed else Sub37Colors.AmberLed
        )
        PerfHud(telemetry = telemetry)
    }
}

@Composable
private fun SmallActionChip(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Sub37Colors.KnobCap)
            .border(1.dp, Sub37Colors.ModuleBorder, RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Text(text = text, color = Sub37Colors.TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun SynthMainRack(
    params: List<Float>,
    scopeSamples: FloatArray,
    scopeVersion: Int,
    showFilterCurve: Boolean,
    onToggleDisplay: () -> Unit,
    onParamChange: (Int, Float) -> Unit
) {
    // Perfectly matched 2x2 hardware plate grid:
    // Top Row: OSCILLATORS == MOOG LADDER FILTER (exact equal height)
    // Bottom Row: MIXER & FEEDBACK == FILTER ENV + AMP ENV (exact equal height)
    Column(
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // --- TOP PLATE ROW (matched equal heights) ---
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier
                .weight(1.22f)
                .fillMaxWidth()
        ) {
            ModulePanel(
                title = "OSCILLATORS",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                Column(
                    verticalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SegmentedSelector(
                            label = "OSC 1",
                            options = listOf("16'", "8'", "4'", "2'"),
                            selectedIndex = params[ParamId.OSC1_OCTAVE].roundToInt().coerceIn(0, 3),
                            onSelect = { onParamChange(ParamId.OSC1_OCTAVE, it.toFloat()) }
                        )
                        OscWavePreview(
                            wave = params[ParamId.OSC1_WAVE],
                            accentColor = Sub37Colors.AmberLed,
                            modifier = Modifier
                                .width(44.dp)
                                .height(26.dp)
                        )
                        RotaryKnob("WAVE 1", params[ParamId.OSC1_WAVE], { onParamChange(ParamId.OSC1_WAVE, it) }, defaultValue = 0.34f, size = 36.dp)
                        LedToggleButton(
                            label = "SYNC",
                            active = params[ParamId.OSC2_HARD_SYNC] >= 0.5f,
                            onToggle = { onParamChange(ParamId.OSC2_HARD_SYNC, if (params[ParamId.OSC2_HARD_SYNC] >= 0.5f) 0f else 1f) },
                            ledColor = Sub37Colors.RedLed
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SegmentedSelector(
                            label = "OSC 2",
                            options = listOf("16'", "8'", "4'", "2'"),
                            selectedIndex = params[ParamId.OSC2_OCTAVE].roundToInt().coerceIn(0, 3),
                            onSelect = { onParamChange(ParamId.OSC2_OCTAVE, it.toFloat()) }
                        )
                        OscWavePreview(
                            wave = params[ParamId.OSC2_WAVE],
                            accentColor = if (params[ParamId.OSC2_HARD_SYNC] >= 0.5f) Sub37Colors.RedLed else Sub37Colors.CyanLed,
                            modifier = Modifier
                                .width(38.dp)
                                .height(24.dp)
                        )
                        RotaryKnob("WAVE 2", params[ParamId.OSC2_WAVE], { onParamChange(ParamId.OSC2_WAVE, it) }, defaultValue = 0.34f, size = 36.dp, accentColor = Sub37Colors.CyanLed)
                        RotaryKnob("FREQ", params[ParamId.OSC2_FREQ], { onParamChange(ParamId.OSC2_FREQ, it) }, defaultValue = 0.5f, bipolar = true, size = 36.dp)
                        RotaryKnob("BEAT", params[ParamId.OSC2_BEAT], { onParamChange(ParamId.OSC2_BEAT, it) }, defaultValue = 0.5f, bipolar = true, size = 36.dp)
                    }
                }
            }

            ModulePanel(
                title = "MOOG LADDER FILTER",
                modifier = Modifier
                    .weight(1.06f)
                    .fillMaxHeight()
            ) {
                Column(
                    verticalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        RotaryKnob(
                            label = "CUTOFF",
                            value = params[ParamId.FILTER_CUTOFF],
                            onValueChange = { onParamChange(ParamId.FILTER_CUTOFF, it) },
                            defaultValue = 0.62f,
                            size = 44.dp
                        )
                        RotaryKnob("RES", params[ParamId.FILTER_RESONANCE], { onParamChange(ParamId.FILTER_RESONANCE, it) }, defaultValue = 0.22f, size = 36.dp)
                        RotaryKnob("DRIVE", params[ParamId.FILTER_MULTIDRIVE], { onParamChange(ParamId.FILTER_MULTIDRIVE, it) }, defaultValue = 0.25f, accentColor = Sub37Colors.RedLed, size = 36.dp)
                        RotaryKnob("EG AMT", params[ParamId.FILTER_EG_AMOUNT], { onParamChange(ParamId.FILTER_EG_AMOUNT, it) }, defaultValue = 0.5f, bipolar = true, size = 36.dp)
                        RotaryKnob("KB TRK", params[ParamId.FILTER_KB_TRACK], { onParamChange(ParamId.FILTER_KB_TRACK, it) }, defaultValue = 0.35f, size = 36.dp)
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SegmentedSelector(
                            label = "SLOPE",
                            options = listOf("6", "12", "18", "24"),
                            selectedIndex = params[ParamId.FILTER_SLOPE].roundToInt().coerceIn(0, 3),
                            onSelect = { onParamChange(ParamId.FILTER_SLOPE, it.toFloat()) }
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .clickable(onClick = onToggleDisplay)
                        ) {
                            if (showFilterCurve) {
                                FilterCurveDisplay(
                                    cutoff = params[ParamId.FILTER_CUTOFF],
                                    resonance = params[ParamId.FILTER_RESONANCE],
                                    slopeMode = params[ParamId.FILTER_SLOPE].roundToInt().coerceIn(0, 3),
                                    multidrive = params[ParamId.FILTER_MULTIDRIVE],
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                MiniOscilloscope(
                                    samples = scopeSamples,
                                    version = scopeVersion,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        RotaryKnob("VOL", params[ParamId.MASTER_VOLUME], { onParamChange(ParamId.MASTER_VOLUME, it) }, defaultValue = 0.78f, size = 34.dp)
                    }
                }
            }
        }

        // --- BOTTOM PLATE ROW (matched equal heights) ---
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier
                .weight(0.78f)
                .fillMaxWidth()
        ) {
            ModulePanel(
                title = "MIXER & FEEDBACK",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        RotaryKnob("OSC 1", params[ParamId.OSC1_LEVEL], { onParamChange(ParamId.OSC1_LEVEL, it) }, defaultValue = 0.85f, size = 36.dp)
                        RotaryKnob("SUB", params[ParamId.SUB_LEVEL], { onParamChange(ParamId.SUB_LEVEL, it) }, defaultValue = 0.45f, size = 36.dp)
                        RotaryKnob("OSC 2", params[ParamId.OSC2_LEVEL], { onParamChange(ParamId.OSC2_LEVEL, it) }, defaultValue = 0.65f, size = 36.dp)
                        RotaryKnob("NOISE", params[ParamId.NOISE_LEVEL], { onParamChange(ParamId.NOISE_LEVEL, it) }, defaultValue = 0f, size = 36.dp)
                        RotaryKnob("FEEDBK", params[ParamId.FEEDBACK_LEVEL], { onParamChange(ParamId.FEEDBACK_LEVEL, it) }, defaultValue = 0.15f, accentColor = Sub37Colors.RedLed, size = 36.dp)
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .weight(1.06f)
                    .fillMaxHeight()
            ) {
                ModulePanel(
                    title = "FILTER ENV",
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                            RotaryKnob("ATK", params[ParamId.FENV_ATTACK], { onParamChange(ParamId.FENV_ATTACK, it) }, size = 34.dp, defaultValue = 0.02f)
                            RotaryKnob("DEC", params[ParamId.FENV_DECAY], { onParamChange(ParamId.FENV_DECAY, it) }, size = 34.dp, defaultValue = 0.38f)
                            RotaryKnob("SUS", params[ParamId.FENV_SUSTAIN], { onParamChange(ParamId.FENV_SUSTAIN, it) }, size = 34.dp, defaultValue = 0.25f)
                            RotaryKnob("REL", params[ParamId.FENV_RELEASE], { onParamChange(ParamId.FENV_RELEASE, it) }, size = 34.dp, defaultValue = 0.28f)
                        }
                    }
                }
                ModulePanel(
                    title = "AMP ENV",
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                            RotaryKnob("ATK", params[ParamId.AENV_ATTACK], { onParamChange(ParamId.AENV_ATTACK, it) }, size = 34.dp, defaultValue = 0.01f)
                            RotaryKnob("DEC", params[ParamId.AENV_DECAY], { onParamChange(ParamId.AENV_DECAY, it) }, size = 34.dp, defaultValue = 0.30f)
                            RotaryKnob("SUS", params[ParamId.AENV_SUSTAIN], { onParamChange(ParamId.AENV_SUSTAIN, it) }, size = 34.dp, defaultValue = 0.85f)
                            RotaryKnob("REL", params[ParamId.AENV_RELEASE], { onParamChange(ParamId.AENV_RELEASE, it) }, size = 34.dp, defaultValue = 0.22f)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModAndGlobalRack(
    params: List<Float>,
    onParamChange: (Int, Float) -> Unit,
    audioInfo: AudioStreamInfo,
    midiStatus: String,
    midiLearnArmed: Boolean,
    extInRunning: Boolean,
    onToggleExtIn: () -> Unit,
    onToggleMidiLearn: () -> Unit,
    onExportPatch: () -> Unit,
    onPanic: () -> Unit
) {
    val lfoSources = listOf("TRI", "SQ", "SAW", "RMP", "S&H", "F.EG")

    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // MOD BUS 1 & 2
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .weight(1.2f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
        ) {
            ModulePanel(title = "MOD BUS 1 (MOD WHEEL)") {
                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    RotaryKnob("RATE", params[ParamId.MOD1_RATE], { onParamChange(ParamId.MOD1_RATE, it) })
                    RotaryKnob("PITCH", params[ParamId.MOD1_PITCH_AMT], { onParamChange(ParamId.MOD1_PITCH_AMT, it) })
                    RotaryKnob("FILTER", params[ParamId.MOD1_FILTER_AMT], { onParamChange(ParamId.MOD1_FILTER_AMT, it) })
                    RotaryKnob("WAVE", params[ParamId.MOD1_WAVE_AMT], { onParamChange(ParamId.MOD1_WAVE_AMT, it) })
                    RotaryKnob("DEPTH", params[ParamId.MOD1_AMOUNT], { onParamChange(ParamId.MOD1_AMOUNT, it) })
                }
                Spacer(Modifier.height(4.dp))
                SegmentedSelector(
                    label = "SOURCE",
                    options = lfoSources,
                    selectedIndex = params[ParamId.MOD1_SOURCE].roundToInt().coerceIn(0, 5),
                    onSelect = { onParamChange(ParamId.MOD1_SOURCE, it.toFloat()) }
                )
            }

            ModulePanel(title = "MOD BUS 2") {
                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    RotaryKnob("RATE", params[ParamId.MOD2_RATE], { onParamChange(ParamId.MOD2_RATE, it) })
                    RotaryKnob("PITCH", params[ParamId.MOD2_PITCH_AMT], { onParamChange(ParamId.MOD2_PITCH_AMT, it) })
                    RotaryKnob("FILTER", params[ParamId.MOD2_FILTER_AMT], { onParamChange(ParamId.MOD2_FILTER_AMT, it) })
                    RotaryKnob("WAVE", params[ParamId.MOD2_WAVE_AMT], { onParamChange(ParamId.MOD2_WAVE_AMT, it) })
                    RotaryKnob("DEPTH", params[ParamId.MOD2_AMOUNT], { onParamChange(ParamId.MOD2_AMOUNT, it) })
                }
                Spacer(Modifier.height(4.dp))
                SegmentedSelector(
                    label = "SOURCE",
                    options = lfoSources,
                    selectedIndex = params[ParamId.MOD2_SOURCE].roundToInt().coerceIn(0, 5),
                    onSelect = { onParamChange(ParamId.MOD2_SOURCE, it.toFloat()) }
                )
            }
        }

        // GLIDE / ARP / STEREO FX / DIAGNOSTICS
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .weight(1.1f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
        ) {
            ModulePanel(title = "ARPEGGIATOR + LATCH (SHARED CLOCK)") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LedToggleButton(
                        label = "ARP ON",
                        active = params[ParamId.ARP_RUN] >= 0.5f,
                        onToggle = {
                            val next = if (params[ParamId.ARP_RUN] >= 0.5f) 0f else 1f
                            if (next >= 0.5f) onParamChange(ParamId.SEQ_RUN, 0f)
                            onParamChange(ParamId.ARP_RUN, next)
                        },
                        ledColor = Sub37Colors.GreenLed
                    )
                    LedToggleButton(
                        label = "LATCH",
                        active = params[ParamId.ARP_LATCH] >= 0.5f,
                        onToggle = { onParamChange(ParamId.ARP_LATCH, if (params[ParamId.ARP_LATCH] >= 0.5f) 0f else 1f) },
                        ledColor = Sub37Colors.AmberLed
                    )
                    SegmentedSelector(
                        label = "OCT",
                        options = listOf("1", "2", "3", "4"),
                        selectedIndex = (params[ParamId.ARP_OCTAVES].roundToInt() - 1).coerceIn(0, 3),
                        onSelect = { onParamChange(ParamId.ARP_OCTAVES, (it + 1).toFloat()) }
                    )
                }
                Spacer(Modifier.height(4.dp))
                SegmentedSelector(
                    label = "PATTERN",
                    options = listOf("UP", "DOWN", "U/D", "ORDER", "RAND"),
                    selectedIndex = params[ParamId.ARP_MODE].roundToInt().coerceIn(0, 4),
                    onSelect = { onParamChange(ParamId.ARP_MODE, it.toFloat()) }
                )
            }

            ModulePanel(title = "ANALOG STEREO FX") {
                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    RotaryKnob("CHR MIX", params[ParamId.CHORUS_MIX], { onParamChange(ParamId.CHORUS_MIX, it) }, defaultValue = 0f, size = 38.dp)
                    RotaryKnob("CHR RATE", params[ParamId.CHORUS_RATE], { onParamChange(ParamId.CHORUS_RATE, it) }, defaultValue = 0.25f, size = 38.dp)
                    RotaryKnob("CHR DPTH", params[ParamId.CHORUS_DEPTH], { onParamChange(ParamId.CHORUS_DEPTH, it) }, defaultValue = 0.45f, size = 38.dp)
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    RotaryKnob("DLY MIX", params[ParamId.DELAY_MIX], { onParamChange(ParamId.DELAY_MIX, it) }, defaultValue = 0f, size = 36.dp, accentColor = Sub37Colors.CyanLed)
                    RotaryKnob("DLY TIME", params[ParamId.DELAY_TIME], { onParamChange(ParamId.DELAY_TIME, it) }, defaultValue = 0.45f, size = 36.dp, accentColor = Sub37Colors.CyanLed)
                    RotaryKnob("DLY FB", params[ParamId.DELAY_FEEDBACK], { onParamChange(ParamId.DELAY_FEEDBACK, it) }, defaultValue = 0.38f, size = 36.dp, accentColor = Sub37Colors.CyanLed)
                    LedToggleButton(
                        label = "SYNC",
                        active = params[ParamId.DELAY_SYNC] >= 0.5f,
                        onToggle = { onParamChange(ParamId.DELAY_SYNC, if (params[ParamId.DELAY_SYNC] >= 0.5f) 0f else 1f) },
                        ledColor = Sub37Colors.CyanLed
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    RotaryKnob("REV MIX", params[ParamId.REVERB_MIX], { onParamChange(ParamId.REVERB_MIX, it) }, defaultValue = 0f, size = 36.dp, accentColor = Sub37Colors.GreenLed)
                    RotaryKnob("REV DEC", params[ParamId.REVERB_DECAY], { onParamChange(ParamId.REVERB_DECAY, it) }, defaultValue = 0.55f, size = 36.dp, accentColor = Sub37Colors.GreenLed)
                    RotaryKnob("REV DMP", params[ParamId.REVERB_DAMP], { onParamChange(ParamId.REVERB_DAMP, it) }, defaultValue = 0.45f, size = 36.dp, accentColor = Sub37Colors.GreenLed)
                }
            }

            ModulePanel(title = "GLIDE & VOICE") {
                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    RotaryKnob("GLIDE", params[ParamId.GLIDE_TIME], { onParamChange(ParamId.GLIDE_TIME, it) }, defaultValue = 0f)
                    SegmentedSelector(
                        label = "TYPE",
                        options = listOf("LCR", "LCT", "EXP"),
                        selectedIndex = params[ParamId.GLIDE_TYPE].roundToInt().coerceIn(0, 2),
                        onSelect = { onParamChange(ParamId.GLIDE_TYPE, it.toFloat()) }
                    )
                    SegmentedSelector(
                        label = "PRIORITY",
                        options = listOf("LOW", "HIGH", "LAST"),
                        selectedIndex = params[ParamId.NOTE_PRIORITY].roundToInt().coerceIn(0, 2),
                        onSelect = { onParamChange(ParamId.NOTE_PRIORITY, it.toFloat()) }
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LedToggleButton(
                        label = "LEGATO",
                        active = params[ParamId.GLIDE_LEGATO] >= 0.5f,
                        onToggle = { onParamChange(ParamId.GLIDE_LEGATO, if (params[ParamId.GLIDE_LEGATO] >= 0.5f) 0f else 1f) }
                    )
                    LedToggleButton(
                        label = "KB RESET",
                        active = params[ParamId.KB_RESET] >= 0.5f,
                        onToggle = { onParamChange(ParamId.KB_RESET, if (params[ParamId.KB_RESET] >= 0.5f) 0f else 1f) }
                    )
                    LedToggleButton(
                        label = "F.ENV LOOP",
                        active = params[ParamId.FENV_LOOP] >= 0.5f,
                        onToggle = { onParamChange(ParamId.FENV_LOOP, if (params[ParamId.FENV_LOOP] >= 0.5f) 0f else 1f) }
                    )
                }
            }

            ModulePanel(title = "AUDIO & MIDI ENGINE") {
                val apiLabel = if (audioInfo.isAAudio) "AAudio" else "OpenSL ES"
                val shareLabel = if (audioInfo.isExclusive) "Exclusive" else "Shared"
                Text(
                    text = String.format(
                        Locale.US,
                        "API: %s (%s) | %d Hz\nBurst: %d fr | Buf: %d fr (%.1f ms)\n%s",
                        apiLabel, shareLabel, audioInfo.sampleRate,
                        audioInfo.framesPerBurst, audioInfo.bufferSizeFrames,
                        audioInfo.estimatedLatencyMs, midiStatus
                    ),
                    color = Sub37Colors.TextMuted,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 14.sp
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    LedToggleButton(
                        label = "EXT IN",
                        active = extInRunning,
                        onToggle = onToggleExtIn,
                        ledColor = Sub37Colors.RedLed
                    )
                    RotaryKnob("EXT LVL", params[ParamId.EXT_IN_LEVEL], { onParamChange(ParamId.EXT_IN_LEVEL, it) }, defaultValue = 0f, size = 32.dp, accentColor = Sub37Colors.RedLed)
                    LedToggleButton(
                        label = "MIDI LRN",
                        active = midiLearnArmed,
                        onToggle = onToggleMidiLearn,
                        ledColor = Sub37Colors.CyanLed
                    )
                    SmallActionChip("EXPORT", onExportPatch)
                    SmallActionChip("PANIC", onPanic)
                }
            }
        }
    }
}

@Composable
private fun WoodSideCheek() {
    Canvas(
        modifier = Modifier
            .width(12.dp)
            .fillMaxHeight()
            .background(Sub37Colors.WoodBrush)
    ) {
        // Subtle vertical walnut grain striations + beveled metal inner trim
        for (i in 1..4) {
            val x = size.width * (i * 0.2f)
            drawLine(
                color = Sub37Colors.WoodGrain.copy(alpha = 0.35f),
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = 1f
            )
        }
        drawLine(
            color = Color.White.copy(alpha = 0.14f),
            start = Offset(1f, 0f),
            end = Offset(1f, size.height),
            strokeWidth = 1f
        )
        drawLine(
            color = Color.Black.copy(alpha = 0.65f),
            start = Offset(size.width - 1f, 0f),
            end = Offset(size.width - 1f, size.height),
            strokeWidth = 1.5f
        )
    }
}

@Composable
private fun RackScrew() {
    Canvas(modifier = Modifier.size(6.dp)) {
        val c = Offset(size.width * 0.5f, size.height * 0.5f)
        drawCircle(color = Color.Black.copy(alpha = 0.7f), radius = 3.2f, center = Offset(c.x + 0.5f, c.y + 0.8f))
        drawCircle(color = Sub37Colors.ScrewMetal, radius = 2.8f, center = c)
        drawLine(
            color = Color(0xFF1A1D24),
            start = Offset(c.x - 1.6f, c.y - 1.6f),
            end = Offset(c.x + 1.6f, c.y + 1.6f),
            strokeWidth = 1.0f
        )
    }
}

@Composable
private fun ModulePanel(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .background(Sub37Colors.ModuleBrush)
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(listOf(Sub37Colors.ModuleHighlight, Sub37Colors.ModuleBorder, Sub37Colors.ModuleShadow)),
                shape = RoundedCornerShape(7.dp)
            )
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                RackScrew()
                Text(
                    text = title,
                    color = Sub37Colors.AmberLed,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.3.sp,
                    maxLines = 1,
                    softWrap = false
                )
            }
            RackScrew()
        }
        Spacer(Modifier.height(4.dp))
        content()
    }
}
