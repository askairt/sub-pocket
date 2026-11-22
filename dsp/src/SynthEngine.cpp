#include "sub37/SynthEngine.h"

#include <algorithm>
#include <cmath>

namespace sub37 {

SynthEngine::SynthEngine() noexcept {
    resetDefaultParams();
    prepare(48000.0f);
}

void SynthEngine::resetDefaultParams() noexcept {
    for (uint32_t i = 0; i < kParamCount; ++i) {
        const auto id = static_cast<ParamId>(i);
        params_[i].store(defaultParamValue(id), std::memory_order_relaxed);
    }
}

void SynthEngine::prepare(float sampleRate) noexcept {
    sampleRate_ = std::max(sampleRate, 8000.0f);
    invSampleRate_ = 1.0f / sampleRate_;
    const float controlRate = sampleRate_ / static_cast<float>(kControlBlockSize);

    noteStack_.prepare(controlRate);
    sequencer_.prepare(controlRate);
    arpeggiator_.prepare(controlRate);
    filter_.prepare(sampleRate_);
    filterEnv_.prepare(controlRate);
    ampEnv_.prepare(controlRate);
    modBus1_.prepare(controlRate);
    modBus2_.prepare(controlRate);
    dcBlocker_.prepare(sampleRate_);
    stereoFx_.prepare(sampleRate_);

    cutoffSmoother_.prepare(controlRate, 12.0f);
    resSmoother_.prepare(controlRate, 12.0f);
    driveSmoother_.prepare(controlRate, 12.0f);
    masterSmoother_.prepare(controlRate, 10.0f);

    cutoffSmoother_.reset(getParam(ParamId::FilterCutoff));
    resSmoother_.reset(getParam(ParamId::FilterResonance));
    driveSmoother_.reset(getParam(ParamId::FilterMultidrive));
    masterSmoother_.reset(getParam(ParamId::MasterVolume));

    reset();
}

void SynthEngine::reset() noexcept {
    eventQueue_.clear();
    extInQueue_.clear();
    noteStack_.clear();
    sequencer_.reset();
    arpeggiator_.reset();
    osc1_.reset(0.0f);
    osc2_.reset(0.17f);
    filter_.reset();
    filterEnv_.reset();
    ampEnv_.reset();
    dcBlocker_.reset();
    stereoFx_.reset();
    pitchBend_ = 0.0f;
    modWheel_ = 0.0f;
    prevAmpGain_ = 0.0f;
}

void SynthEngine::setParam(ParamId id, float value) noexcept {
    const auto idx = static_cast<uint32_t>(id);
    if (idx < kParamCount) {
        params_[idx].store(value, std::memory_order_relaxed);
    }
}

float SynthEngine::getParam(ParamId id) const noexcept {
    const auto idx = static_cast<uint32_t>(id);
    if (idx < kParamCount) {
        return params_[idx].load(std::memory_order_relaxed);
    }
    return 0.0f;
}

bool SynthEngine::postNoteOn(uint8_t midiNote, float velocity) noexcept {
    return eventQueue_.push(SynthEvent{EventType::NoteOn, midiNote, clampf(velocity, 0.01f, 1.0f)});
}

bool SynthEngine::postNoteOff(uint8_t midiNote) noexcept {
    return eventQueue_.push(SynthEvent{EventType::NoteOff, midiNote, 0.0f});
}

bool SynthEngine::postPitchBend(float normalizedMinusOneToOne) noexcept {
    return eventQueue_.push(SynthEvent{EventType::PitchBend, 0, clampf(normalizedMinusOneToOne, -1.0f, 1.0f)});
}

bool SynthEngine::postModWheel(float normalizedZeroToOne) noexcept {
    return eventQueue_.push(SynthEvent{EventType::ModWheel, 0, clampf(normalizedZeroToOne, 0.0f, 1.0f)});
}

bool SynthEngine::postAllNotesOff() noexcept {
    return eventQueue_.push(SynthEvent{EventType::AllNotesOff, 0, 0.0f});
}

void SynthEngine::pushExtAudio(const float* monoSamples, int32_t numFrames) noexcept {
    if (!monoSamples || numFrames <= 0) return;
    for (int32_t i = 0; i < numFrames; ++i) {
        extInQueue_.push(monoSamples[i]);
    }
}

void SynthEngine::clearExtAudio() noexcept {
    extInQueue_.clear();
}

float SynthEngine::octaveIndexToSemitones(float idx) noexcept {
    const int i = static_cast<int>(std::lround(clampf(idx, 0.0f, 3.0f)));
    // 0=16' (-12st), 1=8' (0st), 2=4' (+12st), 3=2' (+24st)
    return static_cast<float>((i - 1) * 12);
}

void SynthEngine::drainEvents() noexcept {
    const bool duoMode = getParam(ParamId::DuoMode) >= 0.5f;
    const auto prio = static_cast<NoteStack::Priority>(
        static_cast<int>(std::lround(clampf(getParam(ParamId::NotePriority), 0.0f, 2.0f))));
    const bool fMulti = getParam(ParamId::FEnvMultiTrig) >= 0.5f;
    const bool aMulti = getParam(ParamId::AEnvMultiTrig) >= 0.5f;
    const bool kbReset = getParam(ParamId::KbReset) >= 0.5f;
    const bool seqRunning = getParam(ParamId::SeqRun) >= 0.5f;
    const bool arpRunning = !seqRunning && (getParam(ParamId::ArpRun) >= 0.5f);
    const bool arpLatch = getParam(ParamId::ArpLatch) >= 0.5f;

    SynthEvent ev;
    while (eventQueue_.pop(ev)) {
        switch (ev.type) {
            case EventType::NoteOn: {
                if (seqRunning) {
                    // Sub 37 signature behavior: live keys transpose the running sequence relative to C3 (48)
                    sequencer_.setTranspose(static_cast<int>(ev.note) - 48);
                    break;
                }
                if (arpRunning) {
                    arpeggiator_.noteOn(ev.note, ev.value, arpLatch);
                    break;
                }
                const bool wasEmpty = (noteStack_.activeCount() == 0);
                noteStack_.noteOn(ev.note, ev.value, duoMode, prio, true);
                filterEnv_.noteOn(ev.value, wasEmpty || fMulti);
                ampEnv_.noteOn(ev.value, wasEmpty || aMulti);
                if (kbReset && (wasEmpty || aMulti)) {
                    osc1_.reset(0.0f);
                    osc2_.reset(0.0f);
                }
                break;
            }
            case EventType::NoteOff: {
                if (seqRunning) break;
                if (arpRunning) {
                    arpeggiator_.noteOff(ev.note, arpLatch);
                    break;
                }
                const bool allReleased = noteStack_.noteOff(ev.note, duoMode, prio);
                if (allReleased) {
                    filterEnv_.noteOff();
                    ampEnv_.noteOff();
                }
                break;
            }
            case EventType::PitchBend:
                pitchBend_ = ev.value;
                break;
            case EventType::ModWheel:
                modWheel_ = ev.value;
                break;
            case EventType::AllNotesOff:
                noteStack_.clear();
                arpeggiator_.reset();
                filterEnv_.noteOff();
                ampEnv_.noteOff();
                break;
        }
    }
}

void SynthEngine::renderBlock(float* outStereoInterleaved, int32_t numFrames) noexcept {
    if (!outStereoInterleaved || numFrames <= 0) return;

    drainEvents();

    // Snapshot parameters once per audio callback
    const float glideTime = getParam(ParamId::GlideTime);
    const auto glideType = static_cast<NoteStack::GlideType>(
        static_cast<int>(std::lround(clampf(getParam(ParamId::GlideType), 0.0f, 2.0f))));
    const bool glideLegato = getParam(ParamId::GlideLegato) >= 0.5f;
    const float pitchBendRange = clampf(getParam(ParamId::PitchBendRange), 0.0f, 24.0f);

    const float osc1OctSt = octaveIndexToSemitones(getParam(ParamId::Osc1Octave));
    const float osc1WaveBase = getParam(ParamId::Osc1Wave);
    const float osc1Level = getParam(ParamId::Osc1Level);

    const float osc2OctSt = octaveIndexToSemitones(getParam(ParamId::Osc2Octave));
    const float osc2WaveBase = getParam(ParamId::Osc2Wave);
    const float osc2FreqSt = (getParam(ParamId::Osc2Freq) - 0.5f) * 14.0f; // -7..+7 st
    const float osc2BeatHz = (getParam(ParamId::Osc2Beat) - 0.5f) * 10.0f; // -5..+5 Hz
    const bool osc2HardSync = getParam(ParamId::Osc2HardSync) >= 0.5f;
    const float osc2Level = getParam(ParamId::Osc2Level);

    const float subLevel = getParam(ParamId::SubLevel);
    const float noiseLevel = getParam(ParamId::NoiseLevel);
    const float feedbackLevel = getParam(ParamId::FeedbackLevel);

    const int filterSlope = static_cast<int>(std::lround(clampf(getParam(ParamId::FilterSlope), 0.0f, 3.0f)));
    const float filterKbTrack = getParam(ParamId::FilterKbTrack) * 2.0f; // 0..200%
    const float filterEgAmt = (getParam(ParamId::FilterEgAmount) - 0.5f) * 2.0f; // -1..+1

    cutoffSmoother_.setTarget(getParam(ParamId::FilterCutoff));
    resSmoother_.setTarget(getParam(ParamId::FilterResonance));
    driveSmoother_.setTarget(getParam(ParamId::FilterMultidrive));
    masterSmoother_.setTarget(getParam(ParamId::MasterVolume));

    // Update envelope settings
    filterEnv_.setParams(
        getParam(ParamId::FEnvDelay), getParam(ParamId::FEnvAttack), getParam(ParamId::FEnvHold),
        getParam(ParamId::FEnvDecay), getParam(ParamId::FEnvSustain), getParam(ParamId::FEnvRelease),
        getParam(ParamId::FEnvVelAmt), getParam(ParamId::FEnvLoop) >= 0.5f);

    ampEnv_.setParams(
        getParam(ParamId::AEnvDelay), getParam(ParamId::AEnvAttack), getParam(ParamId::AEnvHold),
        getParam(ParamId::AEnvDecay), getParam(ParamId::AEnvSustain), getParam(ParamId::AEnvRelease),
        getParam(ParamId::AEnvVelAmt), getParam(ParamId::AEnvLoop) >= 0.5f);

    const float mod1Rate = getParam(ParamId::Mod1Rate);
    const int mod1Src = static_cast<int>(std::lround(clampf(getParam(ParamId::Mod1Source), 0.0f, 5.0f)));
    const float mod1Pitch = getParam(ParamId::Mod1PitchAmt);
    const float mod1Filter = getParam(ParamId::Mod1FilterAmt);
    const float mod1Wave = getParam(ParamId::Mod1WaveAmt);
    const float mod1Amt = getParam(ParamId::Mod1Amount);

    const float mod2Rate = getParam(ParamId::Mod2Rate);
    const int mod2Src = static_cast<int>(std::lround(clampf(getParam(ParamId::Mod2Source), 0.0f, 5.0f)));
    const float mod2Pitch = getParam(ParamId::Mod2PitchAmt);
    const float mod2Filter = getParam(ParamId::Mod2FilterAmt);
    const float mod2Wave = getParam(ParamId::Mod2WaveAmt);
    const float mod2Amt = getParam(ParamId::Mod2Amount);

    const bool duoMode = getParam(ParamId::DuoMode) >= 0.5f;
    const auto notePrio = static_cast<NoteStack::Priority>(
        static_cast<int>(std::lround(clampf(getParam(ParamId::NotePriority), 0.0f, 2.0f))));
    const bool kbReset = getParam(ParamId::KbReset) >= 0.5f;

    const bool seqRun = getParam(ParamId::SeqRun) >= 0.5f;
    const float seqBpm = getParam(ParamId::SeqBpm);
    const int seqDiv = static_cast<int>(std::lround(clampf(getParam(ParamId::SeqClockDiv), 0.0f, 3.0f)));
    const int seqLen = static_cast<int>(std::lround(clampf(getParam(ParamId::SeqLength), 1.0f, 64.0f)));
    const float seqGate = getParam(ParamId::SeqGateLength);
    const float seqSwing = getParam(ParamId::SeqSwing);
    const auto seqDir = static_cast<StepSequencer::Direction>(
        static_cast<int>(std::lround(clampf(getParam(ParamId::SeqDirection), 0.0f, 3.0f))));

    const bool arpRun = !seqRun && (getParam(ParamId::ArpRun) >= 0.5f);
    const bool arpLatch = getParam(ParamId::ArpLatch) >= 0.5f;
    const auto arpMode = static_cast<Arpeggiator::Mode>(
        static_cast<int>(std::lround(clampf(getParam(ParamId::ArpMode), 0.0f, 4.0f))));
    const int arpOcts = static_cast<int>(std::lround(clampf(getParam(ParamId::ArpOctaves), 1.0f, 4.0f)));

    const float chorusMix = getParam(ParamId::ChorusMix);
    const float chorusRate = getParam(ParamId::ChorusRate);
    const float chorusDepth = getParam(ParamId::ChorusDepth);
    const float delayMix = getParam(ParamId::DelayMix);
    const float delayTime = getParam(ParamId::DelayTime);
    const float delayFb = getParam(ParamId::DelayFeedback);
    const bool delaySync = getParam(ParamId::DelaySync) >= 0.5f;
    const float reverbMix = getParam(ParamId::ReverbMix);
    const float reverbDecay = getParam(ParamId::ReverbDecay);
    const float reverbDamp = getParam(ParamId::ReverbDamp);
    const float extInLevel = getParam(ParamId::ExtInLevel);
    const bool extInActive = extInLevel > 0.002f;
    const bool fxTailActive = (chorusMix > 0.002f) || (delayMix > 0.002f) || (reverbMix > 0.002f);

    float blockPeak = 0.0f;
    bool blockClipped = false;

    int32_t frame = 0;
    while (frame < numFrames) {
        const int32_t subFrames = std::min(kControlBlockSize, numFrames - frame);

        // --- Control-rate updates (1x per 32 samples) ---
        const auto seqTick = sequencer_.process(seqRun, seqBpm, seqDiv, seqLen, seqGate, seqSwing, seqDir);
        if (seqTick.noteOff) {
            const bool allOff = noteStack_.noteOff(seqTick.prevNote, duoMode, notePrio);
            if (allOff) {
                filterEnv_.noteOff();
                ampEnv_.noteOff();
            }
        }
        if (seqTick.noteOn) {
            const bool retrigger = !seqTick.isTied;
            noteStack_.noteOn(seqTick.note, seqTick.velocity, duoMode, notePrio, retrigger);
            // Release previous tied note AFTER pushing new note so legato glides cleanly with zero NoteStack leak!
            if (seqTick.isTied && seqTick.prevNote != seqTick.note) {
                noteStack_.noteOff(seqTick.prevNote, duoMode, notePrio);
            }
            filterEnv_.noteOn(seqTick.velocity, retrigger);
            ampEnv_.noteOn(seqTick.velocity, retrigger);
            if (kbReset && retrigger) {
                osc1_.reset(0.0f);
                osc2_.reset(0.0f);
            }
        }

        const auto arpTick = arpeggiator_.process(arpRun, arpLatch, arpMode, arpOcts, seqBpm, seqDiv, seqGate, seqSwing);
        if (arpTick.noteOff) {
            const bool allOff = noteStack_.noteOff(arpTick.prevNote, duoMode, notePrio);
            if (allOff) {
                filterEnv_.noteOff();
                ampEnv_.noteOff();
            }
        }
        if (arpTick.noteOn) {
            noteStack_.noteOn(arpTick.note, arpTick.velocity, duoMode, notePrio, true);
            filterEnv_.noteOn(arpTick.velocity, true);
            ampEnv_.noteOn(arpTick.velocity, true);
            if (kbReset) {
                osc1_.reset(0.0f);
                osc2_.reset(0.0f);
            }
        }

        const auto voice = noteStack_.process(glideTime, glideType, glideLegato);
        const float fEnvVal = filterEnv_.process();
        const float aEnvVal = ampEnv_.process();

        const auto m1 = modBus1_.process(mod1Rate, mod1Src, mod1Pitch, mod1Filter, mod1Wave, mod1Amt, modWheel_, fEnvVal);
        const auto m2 = modBus2_.process(mod2Rate, mod2Src, mod2Pitch, mod2Filter, mod2Wave, mod2Amt, 0.0f, fEnvVal);

        const float pitchModSt = pitchBend_ * pitchBendRange + m1.pitchSemitones + m2.pitchSemitones;
        const float waveMod = m1.waveOffset + m2.waveOffset;

        const float osc1FreqHz = midiToFreq(voice.osc1Note + osc1OctSt + pitchModSt);
        const float osc2FreqHz = std::max(8.0f, midiToFreq(voice.osc2Note + osc2OctSt + osc2FreqSt + pitchModSt) + osc2BeatHz);

        const float osc1Inc = osc1FreqHz * invSampleRate_;
        const float osc2Inc = osc2FreqHz * invSampleRate_;
        const float osc1Wave = clampf(osc1WaveBase + waveMod, 0.0f, 1.0f);
        const float osc2Wave = clampf(osc2WaveBase + waveMod, 0.0f, 1.0f);

        const float baseCutoffHz = normToCutoffHz(cutoffSmoother_.process());
        const float kbOctaves = ((voice.osc1Note - 60.0f) / 12.0f) * filterKbTrack;
        const float egOctaves = fEnvVal * filterEgAmt * 6.5f;
        const float modOctaves = m1.filterOctaves + m2.filterOctaves + seqTick.cutoffModOctaves;
        const float modulatedCutoffHz = baseCutoffHz * std::exp2f(clampf(kbOctaves + egOctaves + modOctaves, -8.0f, 8.0f));

        filter_.setParams(modulatedCutoffHz, resSmoother_.process(), filterSlope, driveSmoother_.process(), subFrames);

        const float effectiveAmpEnv = extInActive ? std::max(aEnvVal, 0.85f) : aEnvVal;
        const float targetAmpGain = effectiveAmpEnv * masterSmoother_.process();
        const float ampStep = (targetAmpGain - prevAmpGain_) / static_cast<float>(subFrames);
        float ampGain = prevAmpGain_;

        // --- Audio-rate inner loop ---
        const bool audioActive = ampEnv_.isActive() || (prevAmpGain_ > 1e-5f) || (resSmoother_.current() > 0.85f) || fxTailActive || extInActive;

        if (!audioActive) {
            for (int32_t i = 0; i < subFrames; ++i) {
                const int32_t idx = (frame + i) * 2;
                outStereoInterleaved[idx] = 0.0f;
                outStereoInterleaved[idx + 1] = 0.0f;
            }
            prevAmpGain_ = 0.0f;
        } else {
            const int backIdx = 1 - scopeFrontIdx_.load(std::memory_order_relaxed);
            float* scopeDst = scopeBuffers_[backIdx];

            for (int32_t i = 0; i < subFrames; ++i) {
                bool osc1Wrapped = false;
                bool osc2Wrapped = false;

                const float s1 = osc1_.process(osc1Inc, osc1Wave, osc1Wrapped);
                if (osc2HardSync && osc1Wrapped) {
                    osc2_.hardSync(osc1_.phase(), osc1Inc, osc2Inc);
                }
                const float s2 = osc2_.process(osc2Inc, osc2Wave, osc2Wrapped);
                const float sub = osc1_.subSquare();
                const float n = noise_.process();
                const float fb = filter_.lastFilterOutput();

                float extSample = 0.0f;
                if (extInActive) {
                    extInQueue_.pop(extSample);
                }

                // Moog Sub 37 saturating pre-filter mixer (+ External Audio In)
                const float mixRaw = s1 * osc1Level + s2 * osc2Level + sub * subLevel + n * noiseLevel
                                   + fb * (feedbackLevel * 1.35f) + extSample * (extInLevel * 1.6f);
                const float mixSat = fastTanh(mixRaw * 0.55f);

                const float filtered = filter_.process(mixSat);

                ampGain += ampStep;
                const float monoDry = dcBlocker_.process(filtered * ampGain);

                float fxL = monoDry;
                float fxR = monoDry;
                stereoFx_.process(monoDry, chorusMix, chorusRate, chorusDepth,
                                  delayMix, delayTime, delayFb, delaySync, seqBpm,
                                  reverbMix, reverbDecay, reverbDamp,
                                  fxL, fxR);

                const float outL = fastTanh(fxL * 1.12f);
                const float outR = fastTanh(fxR * 1.12f);

                // Rising zero-crossing trigger for rock-steady mini oscilloscope
                if (!scopeCapturing_) {
                    if (scopeHoldoff_ > 0) {
                        --scopeHoldoff_;
                    } else if ((scopePrevSample_ <= 0.0f && outL > 0.0f) || scopeHoldoff_ <= -512) {
                        scopeCapturing_ = true;
                        scopeWritePos_ = 0;
                    } else {
                        --scopeHoldoff_;
                    }
                }
                scopePrevSample_ = outL;

                if (scopeCapturing_) {
                    scopeDst[scopeWritePos_++] = outL;
                    if (scopeWritePos_ >= kScopeSize) {
                        scopeFrontIdx_.store(backIdx, std::memory_order_release);
                        scopeCapturing_ = false;
                        scopeWritePos_ = 0;
                        scopeHoldoff_ = 256;
                    }
                }

                const float absOut = std::max(std::fabs(outL), std::fabs(outR));
                if (absOut > blockPeak) blockPeak = absOut;
                if (absOut > 0.985f) blockClipped = true;

                const int32_t idx = (frame + i) * 2;
                outStereoInterleaved[idx] = outL;
                outStereoInterleaved[idx + 1] = outR;
            }
            prevAmpGain_ = targetAmpGain;
        }

        frame += subFrames;
    }

    // Update atomic telemetry
    float prevPeak = peakAtomic_.load(std::memory_order_relaxed);
    if (blockPeak > prevPeak) {
        peakAtomic_.store(blockPeak, std::memory_order_relaxed);
    }
    if (blockClipped) {
        clipAtomic_.store(true, std::memory_order_relaxed);
    }
    activeNotesAtomic_.store(noteStack_.activeCount(), std::memory_order_relaxed);
}

void SynthEngine::setPerfStats(float cpuLoadPercent, int32_t xrunCount) noexcept {
    cpuAtomic_.store(cpuLoadPercent, std::memory_order_relaxed);
    xrunAtomic_.store(xrunCount, std::memory_order_relaxed);
}

Telemetry SynthEngine::readAndClearTelemetry() noexcept {
    Telemetry t;
    t.peakLevel = peakAtomic_.exchange(0.0f, std::memory_order_relaxed);
    t.clipped = clipAtomic_.exchange(false, std::memory_order_relaxed);
    t.cpuLoadPercent = cpuAtomic_.load(std::memory_order_relaxed);
    t.xrunCount = xrunAtomic_.load(std::memory_order_relaxed);
    t.activeNotes = activeNotesAtomic_.load(std::memory_order_relaxed);
    t.seqStep = sequencer_.currentPlayhead();
    return t;
}

void SynthEngine::readScope(float* out128Samples) const noexcept {
    if (!out128Samples) return;
    const int front = scopeFrontIdx_.load(std::memory_order_acquire);
    const float* src = scopeBuffers_[front];
    for (int i = 0; i < kScopeSize; ++i) {
        out128Samples[i] = src[i];
    }
}

} // namespace sub37
