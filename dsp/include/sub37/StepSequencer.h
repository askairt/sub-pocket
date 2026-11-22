#pragma once

#include "FastMath.h"
#include <atomic>
#include <cstdint>

namespace sub37 {

// Real-time 64-Step Sequencer modeled after the Moog Sub 37 step sequencer.
// Zero allocations, lock-free atomic step packing so UI can edit any step while running.
// Bit layout of packed uint32_t step:
//   bits  0..6  : midiNote (0..127)
//   bit   7     : active (1 = note, 0 = rest)
//   bit   8     : tie/slide (1 = legato tie into next step)
//   bit   9     : accent (1 = accented velocity + extra filter punch)
//   bits 10..17 : modValue (0..255 -> mapped to -1..+1 filter cutoff mod, 128 = 0)
class StepSequencer {
public:
    static constexpr int kMaxSteps = 64;

    enum class Direction : int {
        Forward = 0,
        Backward = 1,
        PingPong = 2,
        Random = 3
    };

    struct TickResult {
        bool noteOn = false;
        bool noteOff = false;
        bool isTied = false;
        uint8_t note = 60;
        uint8_t prevNote = 60;
        float velocity = 0.8f;
        float cutoffModOctaves = 0.0f;
        int currentStep = 0;
    };

    static inline uint32_t packStep(uint8_t note, bool active, bool tie, bool accent, uint8_t modVal = 128) noexcept {
        return (static_cast<uint32_t>(note & 0x7Fu))
             | (active ? (1u << 7) : 0u)
             | (tie ? (1u << 8) : 0u)
             | (accent ? (1u << 9) : 0u)
             | (static_cast<uint32_t>(modVal) << 10);
    }

    static inline uint8_t unpackNote(uint32_t p) noexcept { return static_cast<uint8_t>(p & 0x7Fu); }
    static inline bool unpackActive(uint32_t p) noexcept { return (p & (1u << 7)) != 0u; }
    static inline bool unpackTie(uint32_t p) noexcept { return (p & (1u << 8)) != 0u; }
    static inline bool unpackAccent(uint32_t p) noexcept { return (p & (1u << 9)) != 0u; }
    static inline uint8_t unpackMod(uint32_t p) noexcept { return static_cast<uint8_t>((p >> 10) & 0xFFu); }

    StepSequencer() noexcept {
        loadFactoryPattern(0);
    }

    void prepare(float controlRateHz) noexcept {
        controlRate_ = std::max(controlRateHz, 100.0f);
        invControlRate_ = 1.0f / controlRate_;
        reset();
    }

    void reset() noexcept {
        stepPhase_ = 0.0f;
        currentStep_ = 0;
        pingPongDir_ = 1;
        stepActiveGate_ = false;
        activeMidiNote_ = -1;
        started_ = false;
        currentCutoffMod_ = 0.0f;
        playheadAtomic_.store(0, std::memory_order_relaxed);
    }

    void setStep(int index, uint8_t note, bool active, bool tie, bool accent, uint8_t modVal) noexcept {
        if (index >= 0 && index < kMaxSteps) {
            steps_[index].store(packStep(note, active, tie, accent, modVal), std::memory_order_relaxed);
        }
    }

    uint32_t getStepPacked(int index) const noexcept {
        if (index >= 0 && index < kMaxSteps) {
            return steps_[index].load(std::memory_order_relaxed);
        }
        return 0u;
    }

    void setTranspose(int semitones) noexcept {
        transpose_.store(semitones, std::memory_order_relaxed);
    }

    int currentPlayhead() const noexcept {
        return playheadAtomic_.load(std::memory_order_relaxed);
    }

    // Load 4 musical Sub Pocket starter patterns (0=Stranger Things Cmaj7 Arp, 1=Acid Bass, 2=Berlin School, 3=Techno Pulse)
    void loadFactoryPattern(int patternIndex) noexcept {
        // Clear all 64 steps first
        for (int i = 0; i < kMaxSteps; ++i) {
            steps_[i].store(packStep(48, false, false, false, 128), std::memory_order_relaxed);
        }

        if (patternIndex == 0) {
            // Iconic "Stranger Things" intro arpeggio: Cmaj7 up-down 16th-note loop at 84 BPM
            // C3(48) -> E3(52) -> G3(55) -> B3(59) -> C4(60) -> B3(59) -> G3(55) -> E3(52)
            const int notes[8] = {48, 52, 55, 59, 60, 59, 55, 52};
            const uint8_t m[8] = {138, 126, 130, 134, 144, 132, 128, 124};
            for (int i = 0; i < 64; ++i) {
                int k = i % 8;
                bool acc = (k == 0 || k == 4);
                setStep(i, static_cast<uint8_t>(notes[k]), true, false, acc, m[k]);
            }
        } else if (patternIndex == 1) {
            // Classic 16-step Moog Acid Bassline (C3 base)
            const int notes[16] = {48, 48, 60, 48, 51, 48, 55, 58, 48, 48, 60, 55, 53, 51, 48, 46};
            const bool act[16]  = {1,  0,  1,  1,  1,  0,  1,  1,  1,  0,  1,  1,  1,  1,  1,  1};
            const bool tie[16]  = {0,  0,  0,  0,  1,  0,  0,  1,  0,  0,  0,  1,  0,  0,  0,  0};
            const bool acc[16]  = {1,  0,  1,  0,  0,  0,  1,  0,  1,  0,  1,  0,  1,  0,  0,  0};
            const uint8_t m[16] = {150,128,170,122,138,128,162,144,152,128,176,136,158,128,118,142};
            for (int i = 0; i < 64; ++i) {
                int k = i % 16;
                setStep(i, static_cast<uint8_t>(notes[k]), act[k], tie[k], acc[k], m[k]);
            }
        } else if (patternIndex == 2) {
            // 32-step Berlin School rolling bass
            const int notes[8] = {48, 60, 55, 60, 53, 60, 51, 55};
            for (int i = 0; i < 64; ++i) {
                int k = i % 8;
                int shift = (i >= 16 && i < 32) ? 5 : ((i >= 48) ? -2 : 0);
                setStep(i, static_cast<uint8_t>(notes[k] + shift), true, (i % 8 == 7), (i % 4 == 0), 128);
            }
        } else {
            // Dark Techno 16th-note octave pulse
            for (int i = 0; i < 64; ++i) {
                bool oct = (i % 4 == 2);
                bool acc = (i % 4 == 0) || (i % 16 == 14);
                bool rest = (i % 8 == 3);
                setStep(i, static_cast<uint8_t>(oct ? 60 : 48), !rest, false, acc, acc ? 165 : 122);
            }
        }
    }

    // Advance by 1 control-rate tick.
    TickResult process(bool run, float bpm, int clockDivIdx, int length,
                       float gateLenNorm, float swingNorm, Direction dir) noexcept {
        TickResult res;
        res.cutoffModOctaves = currentCutoffMod_;
        res.currentStep = currentStep_;

        const int safeLen = (length < 1) ? 1 : ((length > kMaxSteps) ? kMaxSteps : length);

        if (!run) {
            if (activeMidiNote_ >= 0) {
                res.noteOff = true;
                res.prevNote = static_cast<uint8_t>(activeMidiNote_);
                activeMidiNote_ = -1;
            }
            started_ = false;
            stepPhase_ = 0.0f;
            stepActiveGate_ = false;
            currentCutoffMod_ = 0.0f;
            res.cutoffModOctaves = 0.0f;
            return res;
        }

        // Steps per quarter note: 0=1/4 (1), 1=1/8 (2), 2=1/16 (4), 3=1/32 (8)
        static constexpr float kDivMult[4] = {1.0f, 2.0f, 4.0f, 8.0f};
        const int dIdx = (clockDivIdx < 0) ? 0 : ((clockDivIdx > 3) ? 3 : clockDivIdx);
        const float stepsPerSec = (clampf(bpm, 40.0f, 240.0f) / 60.0f) * kDivMult[dIdx];

        // Swing stretches even steps and shortens odd steps (swingNorm 0..1 -> 50%..72%)
        const float swingAmt = clampf(swingNorm, 0.0f, 1.0f) * 0.22f;
        const bool isOddStep = (currentStep_ & 1) != 0;
        const float stepLenFactor = isOddStep ? (1.0f - swingAmt) : (1.0f + swingAmt);
        const float phaseInc = (stepsPerSec * invControlRate_) / std::max(stepLenFactor, 0.25f);

        bool triggerStepNow = false;
        if (!started_) {
            started_ = true;
            currentStep_ = (dir == Direction::Backward) ? (safeLen - 1) : 0;
            stepPhase_ = 0.0f;
            triggerStepNow = true;
        } else {
            stepPhase_ += phaseInc;
            if (stepPhase_ >= 1.0f) {
                stepPhase_ -= 1.0f;
                advanceStep(safeLen, dir);
                triggerStepNow = true;
            }
        }

        const float gateFrac = clampf(0.10f + gateLenNorm * 0.85f, 0.10f, 0.96f);

        if (triggerStepNow) {
            playheadAtomic_.store(currentStep_, std::memory_order_relaxed);
            res.currentStep = currentStep_;

            const uint32_t packed = steps_[currentStep_].load(std::memory_order_relaxed);
            const bool active = unpackActive(packed);
            const bool tie = unpackTie(packed);
            const bool accent = unpackAccent(packed);
            const int rawNote = static_cast<int>(unpackNote(packed)) + transpose_.load(std::memory_order_relaxed);
            const uint8_t finalNote = static_cast<uint8_t>((rawNote < 12) ? 12 : ((rawNote > 115) ? 115 : rawNote));
            const float modNorm = (static_cast<float>(unpackMod(packed)) - 128.0f) / 128.0f; // -1..+1
            currentCutoffMod_ = modNorm * 2.5f + (accent ? 0.65f : 0.0f);
            res.cutoffModOctaves = currentCutoffMod_;

            if (active) {
                if (activeMidiNote_ >= 0) {
                    res.prevNote = static_cast<uint8_t>(activeMidiNote_);
                    if (!prevStepTied_) {
                        res.noteOff = true;
                    }
                }
                res.noteOn = true;
                res.isTied = prevStepTied_ && (activeMidiNote_ >= 0);
                res.note = finalNote;
                res.velocity = accent ? 1.0f : 0.72f;
                activeMidiNote_ = finalNote;
                stepActiveGate_ = true;
                currentStepTied_ = tie;
                prevStepTied_ = tie;
            } else {
                // Rest step
                if (activeMidiNote_ >= 0) {
                    res.noteOff = true;
                    res.prevNote = static_cast<uint8_t>(activeMidiNote_);
                    activeMidiNote_ = -1;
                }
                stepActiveGate_ = false;
                currentStepTied_ = false;
                prevStepTied_ = false;
            }
        } else if (stepActiveGate_ && !currentStepTied_ && stepPhase_ >= gateFrac) {
            // Gate length expired for non-tied step
            if (activeMidiNote_ >= 0) {
                res.noteOff = true;
                res.prevNote = static_cast<uint8_t>(activeMidiNote_);
                activeMidiNote_ = -1;
            }
            stepActiveGate_ = false;
        }

        return res;
    }

private:
    void advanceStep(int len, Direction dir) noexcept {
        if (len <= 1) {
            currentStep_ = 0;
            return;
        }
        switch (dir) {
            case Direction::Forward:
                currentStep_ = (currentStep_ + 1) % len;
                break;
            case Direction::Backward:
                currentStep_ = (currentStep_ - 1 + len) % len;
                break;
            case Direction::PingPong:
                currentStep_ += pingPongDir_;
                if (currentStep_ >= len - 1) {
                    currentStep_ = len - 1;
                    pingPongDir_ = -1;
                } else if (currentStep_ <= 0) {
                    currentStep_ = 0;
                    pingPongDir_ = 1;
                }
                break;
            case Direction::Random:
                rng_ ^= rng_ << 13;
                rng_ ^= rng_ >> 17;
                rng_ ^= rng_ << 5;
                currentStep_ = static_cast<int>(rng_ % static_cast<uint32_t>(len));
                break;
        }
    }

    float controlRate_ = 1500.0f;
    float invControlRate_ = 1.0f / 1500.0f;

    std::atomic<uint32_t> steps_[kMaxSteps]{};
    std::atomic<int> transpose_{0};
    std::atomic<int> playheadAtomic_{0};

    float stepPhase_ = 0.0f;
    int currentStep_ = 0;
    int pingPongDir_ = 1;
    bool started_ = false;
    bool stepActiveGate_ = false;
    bool currentStepTied_ = false;
    bool prevStepTied_ = false;
    int activeMidiNote_ = -1;
    float currentCutoffMod_ = 0.0f;
    uint32_t rng_ = 0xCAFEBABEu;
};

} // namespace sub37
