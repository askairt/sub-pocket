#include "sub37/SynthEngine.h"

#include <chrono>
#include <cmath>
#include <cstdio>
#include <vector>

using namespace sub37;

static int fail(const char* msg) {
    std::fprintf(stderr, "FAIL: %s\n", msg);
    return 1;
}

int main() {
    enableFlushToZero();

    // 1. Stability & Zero-NaN test across full parameter sweeps
    {
        SynthEngine synth;
        synth.prepare(48000.0f);
        synth.setParam(ParamId::FilterResonance, 0.96f);
        synth.setParam(ParamId::FilterMultidrive, 0.9f);
        synth.setParam(ParamId::FeedbackLevel, 0.85f);
        synth.setParam(ParamId::Osc2HardSync, 1.0f);
        synth.postNoteOn(48, 0.95f);

        std::vector<float> buf(128 * 2, 0.0f);
        float maxAbs = 0.0f;
        for (int b = 0; b < 400; ++b) {
            synth.setParam(ParamId::FilterCutoff, static_cast<float>(b % 100) / 100.0f);
            synth.renderBlock(buf.data(), 128);
            for (float s : buf) {
                if (!std::isfinite(s)) return fail("Non-finite sample detected during sweep!");
                float a = std::fabs(s);
                if (a > maxAbs) maxAbs = a;
            }
        }
        if (maxAbs < 0.1f) return fail("Synth produced near-silence on active note!");
        if (maxAbs > 1.05f) return fail("Synth output exceeded soft-limiter ceiling!");
        std::printf("[PASS] Stability & Sweep Test (peak=%.3f)\n", maxAbs);
    }

    // 2. Duo-Mode Paraphonic note splitting test
    {
        NoteStack stack;
        stack.prepare(1500.0f);
        stack.noteOn(48, 0.8f, true, NoteStack::Priority::Last, true);
        stack.noteOn(60, 0.8f, true, NoteStack::Priority::Last, true);
        auto st = stack.process(0.0f, NoteStack::GlideType::LCR, false);
        if (std::fabs(st.osc1Note - 48.0f) > 0.01f || std::fabs(st.osc2Note - 60.0f) > 0.01f) {
            return fail("Duo-Mode failed to split low/high notes across Osc 1 & Osc 2!");
        }
        std::printf("[PASS] Duo-Mode Paraphonic Split (Osc1=%.0f, Osc2=%.0f)\n", st.osc1Note, st.osc2Note);
    }

    // 3. 64-Step Sequencer progression & live audio test
    {
        SynthEngine synth;
        synth.prepare(48000.0f);
        synth.setParam(ParamId::SeqRun, 1.0f);
        synth.setParam(ParamId::SeqBpm, 140.0f);
        synth.setParam(ParamId::SeqClockDiv, 2.0f); // 1/16
        synth.setParam(ParamId::SeqLength, 64.0f);

        std::vector<float> buf(128 * 2, 0.0f);
        int maxStepSeen = 0;
        int maxActiveNotes = 0;
        float seqPeak = 0.0f;
        for (int b = 0; b < 600; ++b) {
            synth.renderBlock(buf.data(), 128);
            auto t = synth.readAndClearTelemetry();
            if (t.seqStep > maxStepSeen) maxStepSeen = t.seqStep;
            if (t.activeNotes > maxActiveNotes) maxActiveNotes = t.activeNotes;
            if (t.peakLevel > seqPeak) seqPeak = t.peakLevel;
        }
        if (maxStepSeen < 10) return fail("64-step sequencer did not advance steps!");
        if (maxActiveNotes > 1) return fail("NoteStack leaked notes during tied sequencer steps!");
        if (seqPeak < 0.1f) return fail("64-step sequencer produced silence!");
        std::printf("[PASS] 64-Step Sequencer Test (step=%d, maxActive=%d, peak=%.3f)\n",
                    maxStepSeen, maxActiveNotes, seqPeak);
    }

    // 4. Arpeggiator + Stereo FX (BBD Chorus & Tape Delay) + Scope test
    {
        SynthEngine synth;
        synth.prepare(48000.0f);
        synth.setParam(ParamId::ArpRun, 1.0f);
        synth.setParam(ParamId::ArpLatch, 1.0f);
        synth.setParam(ParamId::ArpMode, 2.0f); // Up/Down
        synth.setParam(ParamId::ArpOctaves, 2.0f);
        synth.setParam(ParamId::ChorusMix, 0.5f);
        synth.setParam(ParamId::DelayMix, 0.45f);
        synth.setParam(ParamId::DelayFeedback, 0.5f);
        synth.setParam(ParamId::ReverbMix, 0.45f);
        synth.setParam(ParamId::ReverbDecay, 0.65f);
        synth.postNoteOn(48, 0.9f);
        synth.postNoteOn(52, 0.9f);
        synth.postNoteOn(55, 0.9f);
        synth.postNoteOff(48);
        synth.postNoteOff(52);
        synth.postNoteOff(55);

        std::vector<float> buf(128 * 2, 0.0f);
        float maxDiffLR = 0.0f;
        for (int b = 0; b < 400; ++b) {
            synth.renderBlock(buf.data(), 128);
            for (int i = 0; i < 128; ++i) {
                float d = std::fabs(buf[i * 2] - buf[i * 2 + 1]);
                if (d > maxDiffLR) maxDiffLR = d;
            }
        }
        float scope[SynthEngine::kScopeSize]{};
        synth.readScope(scope);
        float scopePeak = 0.0f;
        for (float s : scope) scopePeak = std::max(scopePeak, std::fabs(s));
        if (maxDiffLR < 0.01f) return fail("Stereo FX produced mono output!");
        if (scopePeak < 0.05f) return fail("Oscilloscope buffer stayed flat!");
        std::printf("[PASS] Arp+Latch + Stereo FX + Scope Test (stereoDiff=%.3f, scopePeak=%.3f)\n",
                    maxDiffLR, scopePeak);
    }

    // 5. Real-time CPU Benchmark (10 seconds of 48kHz stereo in 128-frame bursts with FX enabled)
    {
        SynthEngine synth;
        synth.prepare(48000.0f);
        synth.setParam(ParamId::DuoMode, 1.0f);
        synth.setParam(ParamId::FilterResonance, 0.65f);
        synth.setParam(ParamId::FilterMultidrive, 0.55f);
        synth.setParam(ParamId::FeedbackLevel, 0.45f);
        synth.setParam(ParamId::Mod1Amount, 0.4f);
        synth.setParam(ParamId::Mod2Amount, 0.3f);
        synth.postNoteOn(45, 0.9f);
        synth.postNoteOn(57, 0.85f);

        constexpr int kFrames = 128;
        constexpr int kBlocks = (48000 * 10) / kFrames; // 10 seconds of audio
        std::vector<float> buf(kFrames * 2, 0.0f);

        const auto t0 = std::chrono::steady_clock::now();
        for (int i = 0; i < kBlocks; ++i) {
            synth.renderBlock(buf.data(), kFrames);
        }
        const auto t1 = std::chrono::steady_clock::now();
        const double elapsedMs = std::chrono::duration<double, std::milli>(t1 - t0).count();
        const double cpuPercent = (elapsedMs / 10000.0) * 100.0;
        std::printf("[BENCH] 10s of 48kHz stereo rendered in %.2f ms (%.2f%% single-core CPU)\n",
                    elapsedMs, cpuPercent);
        if (cpuPercent > 15.0) return fail("CPU load exceeded 15% safety threshold!");
    }

    std::printf("ALL DSP TESTS PASSED.\n");
    return 0;
}
