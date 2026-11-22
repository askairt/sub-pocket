#include "AudioEngine.h"

#include <jni.h>
#include <memory>

namespace {
std::unique_ptr<sub37::AudioEngine> gEngine;

sub37::AudioEngine& ensureEngine() noexcept {
    if (!gEngine) {
        gEngine = std::make_unique<sub37::AudioEngine>();
    }
    return *gEngine;
}
} // namespace

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_sub37_synth_audio_NativeSynth_nativeStart(JNIEnv*, jobject) {
    return ensureEngine().start() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_sub37_synth_audio_NativeSynth_nativeStop(JNIEnv*, jobject) {
    if (gEngine) {
        gEngine->stop();
    }
}

JNIEXPORT void JNICALL
Java_com_sub37_synth_audio_NativeSynth_nativeSetParam(JNIEnv*, jobject, jint paramId, jfloat value) {
    if (gEngine && paramId >= 0 && static_cast<uint32_t>(paramId) < sub37::kParamCount) {
        gEngine->synth().setParam(static_cast<sub37::ParamId>(paramId), value);
    }
}

JNIEXPORT jfloat JNICALL
Java_com_sub37_synth_audio_NativeSynth_nativeGetParam(JNIEnv*, jobject, jint paramId) {
    if (gEngine && paramId >= 0 && static_cast<uint32_t>(paramId) < sub37::kParamCount) {
        return gEngine->synth().getParam(static_cast<sub37::ParamId>(paramId));
    }
    return 0.0f;
}

JNIEXPORT void JNICALL
Java_com_sub37_synth_audio_NativeSynth_nativeNoteOn(JNIEnv*, jobject, jint note, jfloat velocity) {
    if (gEngine && note >= 0 && note <= 127) {
        gEngine->synth().postNoteOn(static_cast<uint8_t>(note), velocity);
    }
}

JNIEXPORT void JNICALL
Java_com_sub37_synth_audio_NativeSynth_nativeNoteOff(JNIEnv*, jobject, jint note) {
    if (gEngine && note >= 0 && note <= 127) {
        gEngine->synth().postNoteOff(static_cast<uint8_t>(note));
    }
}

JNIEXPORT void JNICALL
Java_com_sub37_synth_audio_NativeSynth_nativePitchBend(JNIEnv*, jobject, jfloat value) {
    if (gEngine) {
        gEngine->synth().postPitchBend(value);
    }
}

JNIEXPORT void JNICALL
Java_com_sub37_synth_audio_NativeSynth_nativeModWheel(JNIEnv*, jobject, jfloat value) {
    if (gEngine) {
        gEngine->synth().postModWheel(value);
    }
}

JNIEXPORT void JNICALL
Java_com_sub37_synth_audio_NativeSynth_nativeAllNotesOff(JNIEnv*, jobject) {
    if (gEngine) {
        gEngine->synth().postAllNotesOff();
    }
}

JNIEXPORT jboolean JNICALL
Java_com_sub37_synth_audio_NativeSynth_nativeStartMidi(JNIEnv* env, jobject, jobject midiDeviceObj, jint portNumber) {
    return ensureEngine().midi().startReading(env, midiDeviceObj, portNumber) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_sub37_synth_audio_NativeSynth_nativeStopMidi(JNIEnv*, jobject) {
    if (gEngine) {
        gEngine->midi().stopReading();
    }
}

// Writes [peak, cpuPercent, xruns, activeNotes, clipped(0/1), seqStep] into out6Floats
JNIEXPORT void JNICALL
Java_com_sub37_synth_audio_NativeSynth_nativeReadTelemetry(JNIEnv* env, jobject, jfloatArray out6Floats) {
    if (!gEngine || !out6Floats) return;
    const auto t = gEngine->synth().readAndClearTelemetry();
    jfloat buf[6] = {
        t.peakLevel,
        t.cpuLoadPercent,
        static_cast<jfloat>(t.xrunCount),
        static_cast<jfloat>(t.activeNotes),
        t.clipped ? 1.0f : 0.0f,
        static_cast<jfloat>(t.seqStep)
    };
    env->SetFloatArrayRegion(out6Floats, 0, 6, buf);
}

JNIEXPORT void JNICALL
Java_com_sub37_synth_audio_NativeSynth_nativeSetSeqStep(
    JNIEnv*, jobject, jint index, jint note, jboolean active, jboolean tie, jboolean accent, jint modVal) {
    if (gEngine) {
        gEngine->synth().sequencer().setStep(
            index,
            static_cast<uint8_t>(note & 0x7F),
            active == JNI_TRUE,
            tie == JNI_TRUE,
            accent == JNI_TRUE,
            static_cast<uint8_t>(modVal & 0xFF));
    }
}

JNIEXPORT jint JNICALL
Java_com_sub37_synth_audio_NativeSynth_nativeGetSeqStepPacked(JNIEnv*, jobject, jint index) {
    if (gEngine) {
        return static_cast<jint>(gEngine->synth().sequencer().getStepPacked(index));
    }
    return 0;
}

JNIEXPORT void JNICALL
Java_com_sub37_synth_audio_NativeSynth_nativeLoadSeqPattern(JNIEnv*, jobject, jint patternIdx) {
    if (gEngine) {
        gEngine->synth().sequencer().loadFactoryPattern(patternIdx);
    }
}

JNIEXPORT void JNICALL
Java_com_sub37_synth_audio_NativeSynth_nativeResetSeq(JNIEnv*, jobject) {
    if (gEngine) {
        gEngine->synth().sequencer().reset();
        gEngine->synth().sequencer().setTranspose(0);
    }
}

JNIEXPORT void JNICALL
Java_com_sub37_synth_audio_NativeSynth_nativeReadScope(JNIEnv* env, jobject, jfloatArray out128Floats) {
    if (!gEngine || !out128Floats) return;
    jfloat buf[sub37::SynthEngine::kScopeSize];
    gEngine->synth().readScope(buf);
    env->SetFloatArrayRegion(out128Floats, 0, sub37::SynthEngine::kScopeSize, buf);
}

JNIEXPORT jboolean JNICALL
Java_com_sub37_synth_audio_NativeSynth_nativeStartRecording(JNIEnv* env, jobject, jstring pathStr) {
    if (!gEngine || !pathStr) return JNI_FALSE;
    const char* raw = env->GetStringUTFChars(pathStr, nullptr);
    if (!raw) return JNI_FALSE;
    const std::string path(raw);
    env->ReleaseStringUTFChars(pathStr, raw);
    const int32_t sr = gEngine->getAudioInfo().sampleRate;
    return gEngine->recorder().start(path, sr) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_sub37_synth_audio_NativeSynth_nativeStopRecording(JNIEnv*, jobject) {
    if (gEngine) {
        gEngine->recorder().stop();
    }
}

JNIEXPORT jfloat JNICALL
Java_com_sub37_synth_audio_NativeSynth_nativeGetRecordingSeconds(JNIEnv*, jobject) {
    if (gEngine && gEngine->recorder().isRecording()) {
        return gEngine->recorder().recordedSeconds();
    }
    return 0.0f;
}

JNIEXPORT void JNICALL
Java_com_sub37_synth_audio_NativeSynth_nativeArmMidiLearn(JNIEnv*, jobject, jint paramId) {
    if (gEngine) gEngine->midi().armMidiLearn(paramId);
}

JNIEXPORT void JNICALL
Java_com_sub37_synth_audio_NativeSynth_nativeBindMidiCc(JNIEnv*, jobject, jint cc, jint paramId) {
    if (gEngine) gEngine->midi().bindCcToParam(cc, paramId);
}

JNIEXPORT jint JNICALL
Java_com_sub37_synth_audio_NativeSynth_nativeConsumeLearnedCc(JNIEnv*, jobject) {
    if (gEngine) return gEngine->midi().consumeLastLearnedCc();
    return -1;
}

JNIEXPORT jboolean JNICALL
Java_com_sub37_synth_audio_NativeSynth_nativeStartExtInput(JNIEnv*, jobject) {
    return ensureEngine().startExtInput() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_sub37_synth_audio_NativeSynth_nativeStopExtInput(JNIEnv*, jobject) {
    if (gEngine) gEngine->stopExtInput();
}

// Writes [sampleRate, framesPerBurst, bufferSize, isAAudio, isExclusive, isRunning]
JNIEXPORT void JNICALL
Java_com_sub37_synth_audio_NativeSynth_nativeReadAudioInfo(JNIEnv* env, jobject, jintArray out6Ints) {
    if (!gEngine || !out6Ints) return;
    const auto info = gEngine->getAudioInfo();
    jint buf[6] = {
        info.sampleRate,
        info.framesPerBurst,
        info.bufferSizeFrames,
        info.isAAudio ? 1 : 0,
        info.isExclusive ? 1 : 0,
        info.isRunning ? 1 : 0
    };
    env->SetIntArrayRegion(out6Ints, 0, 6, buf);
}

} // extern "C"
