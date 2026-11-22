package com.sub37.synth.audio

import android.content.Context
import android.media.midi.MidiDevice
import android.media.midi.MidiDeviceInfo
import android.media.midi.MidiManager
import android.os.Handler
import android.os.Looper

object ParamId {
    const val MASTER_VOLUME = 0
    const val DUO_MODE = 1
    const val NOTE_PRIORITY = 2
    const val GLIDE_TIME = 3
    const val GLIDE_TYPE = 4
    const val GLIDE_LEGATO = 5
    const val KB_OCTAVE = 6
    const val PITCH_BEND_RANGE = 7

    const val OSC1_OCTAVE = 8
    const val OSC1_WAVE = 9
    const val OSC1_LEVEL = 10

    const val OSC2_OCTAVE = 11
    const val OSC2_WAVE = 12
    const val OSC2_FREQ = 13
    const val OSC2_BEAT = 14
    const val OSC2_HARD_SYNC = 15
    const val OSC2_LEVEL = 16

    const val SUB_LEVEL = 17
    const val NOISE_LEVEL = 18
    const val FEEDBACK_LEVEL = 19
    const val KB_RESET = 20

    const val FILTER_CUTOFF = 21
    const val FILTER_RESONANCE = 22
    const val FILTER_SLOPE = 23
    const val FILTER_MULTIDRIVE = 24
    const val FILTER_KB_TRACK = 25
    const val FILTER_EG_AMOUNT = 26

    const val FENV_DELAY = 27
    const val FENV_ATTACK = 28
    const val FENV_HOLD = 29
    const val FENV_DECAY = 30
    const val FENV_SUSTAIN = 31
    const val FENV_RELEASE = 32
    const val FENV_VEL_AMT = 33
    const val FENV_LOOP = 34
    const val FENV_MULTI_TRIG = 35

    const val AENV_DELAY = 36
    const val AENV_ATTACK = 37
    const val AENV_HOLD = 38
    const val AENV_DECAY = 39
    const val AENV_SUSTAIN = 40
    const val AENV_RELEASE = 41
    const val AENV_VEL_AMT = 42
    const val AENV_LOOP = 43
    const val AENV_MULTI_TRIG = 44

    const val MOD1_RATE = 45
    const val MOD1_SOURCE = 46
    const val MOD1_PITCH_AMT = 47
    const val MOD1_FILTER_AMT = 48
    const val MOD1_WAVE_AMT = 49
    const val MOD1_AMOUNT = 50

    const val MOD2_RATE = 51
    const val MOD2_SOURCE = 52
    const val MOD2_PITCH_AMT = 53
    const val MOD2_FILTER_AMT = 54
    const val MOD2_WAVE_AMT = 55
    const val MOD2_AMOUNT = 56

    const val SEQ_RUN = 57
    const val SEQ_BPM = 58
    const val SEQ_CLOCK_DIV = 59
    const val SEQ_LENGTH = 60
    const val SEQ_GATE_LENGTH = 61
    const val SEQ_SWING = 62
    const val SEQ_DIRECTION = 63

    const val ARP_RUN = 64
    const val ARP_LATCH = 65
    const val ARP_MODE = 66
    const val ARP_OCTAVES = 67

    const val CHORUS_MIX = 68
    const val CHORUS_RATE = 69
    const val CHORUS_DEPTH = 70
    const val DELAY_MIX = 71
    const val DELAY_TIME = 72
    const val DELAY_FEEDBACK = 73
    const val DELAY_SYNC = 74
    const val REVERB_MIX = 75
    const val REVERB_DECAY = 76
    const val REVERB_DAMP = 77
    const val EXT_IN_LEVEL = 78

    const val COUNT = 79
}

data class SeqStepData(
    val note: Int = 48,
    val active: Boolean = true,
    val tie: Boolean = false,
    val accent: Boolean = false,
    val modVal: Int = 128
) {
    companion object {
        fun fromPacked(packed: Int): SeqStepData = SeqStepData(
            note = packed and 0x7F,
            active = (packed and (1 shl 7)) != 0,
            tie = (packed and (1 shl 8)) != 0,
            accent = (packed and (1 shl 9)) != 0,
            modVal = (packed ushr 10) and 0xFF
        )
    }
}

data class SynthTelemetry(
    val peakLevel: Float = 0f,
    val cpuLoadPercent: Float = 0f,
    val xrunCount: Int = 0,
    val activeNotes: Int = 0,
    val clipped: Boolean = false,
    val seqStep: Int = 0
)

data class AudioStreamInfo(
    val sampleRate: Int = 48000,
    val framesPerBurst: Int = 128,
    val bufferSizeFrames: Int = 256,
    val isAAudio: Boolean = true,
    val isExclusive: Boolean = true,
    val isRunning: Boolean = false
) {
    val estimatedLatencyMs: Float
        get() = if (sampleRate > 0) (bufferSizeFrames * 1000f) / sampleRate else 0f
}

object NativeSynth {
    init {
        System.loadLibrary("sub37_native")
    }

    private val telemetryScratch = FloatArray(6)
    private val audioInfoScratch = IntArray(6)

    external fun nativeStart(): Boolean
    external fun nativeStop()
    external fun nativeSetParam(paramId: Int, value: Float)
    external fun nativeGetParam(paramId: Int): Float
    external fun nativeNoteOn(note: Int, velocity: Float)
    external fun nativeNoteOff(note: Int)
    external fun nativePitchBend(value: Float)
    external fun nativeModWheel(value: Float)
    external fun nativeAllNotesOff()
    external fun nativeStartMidi(midiDevice: MidiDevice, portNumber: Int): Boolean
    external fun nativeStopMidi()
    external fun nativeReadTelemetry(out6Floats: FloatArray)
    external fun nativeReadAudioInfo(out6Ints: IntArray)
    external fun nativeSetSeqStep(index: Int, note: Int, active: Boolean, tie: Boolean, accent: Boolean, modVal: Int)
    external fun nativeGetSeqStepPacked(index: Int): Int
    external fun nativeLoadSeqPattern(patternIdx: Int)
    external fun nativeResetSeq()
    external fun nativeReadScope(out128Floats: FloatArray)
    external fun nativeStartRecording(filePath: String): Boolean
    external fun nativeStopRecording()
    external fun nativeGetRecordingSeconds(): Float
    external fun nativeArmMidiLearn(paramId: Int)
    external fun nativeBindMidiCc(cc: Int, paramId: Int)
    external fun nativeConsumeLearnedCc(): Int
    external fun nativeStartExtInput(): Boolean
    external fun nativeStopExtInput()

    fun readTelemetry(): SynthTelemetry {
        nativeReadTelemetry(telemetryScratch)
        return SynthTelemetry(
            peakLevel = telemetryScratch[0],
            cpuLoadPercent = telemetryScratch[1],
            xrunCount = telemetryScratch[2].toInt(),
            activeNotes = telemetryScratch[3].toInt(),
            clipped = telemetryScratch[4] >= 0.5f,
            seqStep = telemetryScratch[5].toInt()
        )
    }

    fun readAllSeqSteps(): List<SeqStepData> = List(64) { i ->
        SeqStepData.fromPacked(nativeGetSeqStepPacked(i))
    }

    fun readAudioInfo(): AudioStreamInfo {
        nativeReadAudioInfo(audioInfoScratch)
        return AudioStreamInfo(
            sampleRate = audioInfoScratch[0],
            framesPerBurst = audioInfoScratch[1],
            bufferSizeFrames = audioInfoScratch[2],
            isAAudio = audioInfoScratch[3] != 0,
            isExclusive = audioInfoScratch[4] != 0,
            isRunning = audioInfoScratch[5] != 0
        )
    }
}

class AndroidMidiController(
    context: Context,
    private val onStatusChanged: (String) -> Unit
) {
    private val midiManager = context.getSystemService(Context.MIDI_SERVICE) as? MidiManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private var openDevice: MidiDevice? = null

    private val deviceCallback = object : MidiManager.DeviceCallback() {
        override fun onDeviceAdded(device: MidiDeviceInfo) {
            tryConnect(device)
        }

        override fun onDeviceRemoved(device: MidiDeviceInfo) {
            if (openDevice?.info?.id == device.id) {
                disconnect()
            }
        }
    }

    fun start() {
        val mgr = midiManager ?: run {
            onStatusChanged("MIDI unavailable")
            return
        }
        mgr.registerDeviceCallback(deviceCallback, mainHandler)
        @Suppress("DEPRECATION")
        val existing = mgr.devices
        val firstOutput = existing.firstOrNull { it.outputPortCount > 0 }
        if (firstOutput != null) {
            tryConnect(firstOutput)
        } else {
            onStatusChanged("No MIDI device")
        }
    }

    fun stop() {
        midiManager?.unregisterDeviceCallback(deviceCallback)
        disconnect()
    }

    private fun tryConnect(info: MidiDeviceInfo) {
        if (info.outputPortCount <= 0) return
        val name = info.properties.getString(MidiDeviceInfo.PROPERTY_NAME) ?: "MIDI Controller"
        midiManager?.openDevice(info, { device ->
            if (device != null) {
                disconnect()
                openDevice = device
                val ok = NativeSynth.nativeStartMidi(device, 0)
                onStatusChanged(if (ok) "MIDI: $name" else "MIDI open failed")
            }
        }, mainHandler)
    }

    private fun disconnect() {
        NativeSynth.nativeStopMidi()
        try {
            openDevice?.close()
        } catch (_: Throwable) {
        }
        openDevice = null
        onStatusChanged("No MIDI device")
    }
}
