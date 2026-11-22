#pragma once

#include "FastMath.h"
#include <algorithm>
#include <cstdint>

namespace sub37 {

// Real-time Classic Sub 37 Arpeggiator + Latch.
// Shares BPM / ClockDiv / Gate / Swing with the 64-step sequencer.
// Zero allocations, fixed 16-note chord pool.
class Arpeggiator {
public:
    static constexpr int kMaxHeld = 16;

    enum class Mode : int {
        Up = 0,
        Down = 1,
        UpDown = 2,
        Order = 3,
        Random = 4
    };

    struct TickResult {
        bool noteOn = false;
        bool noteOff = false;
        uint8_t note = 60;
        uint8_t prevNote = 60;
        float velocity = 0.8f;
    };

    void prepare(float controlRateHz) noexcept {
        controlRate_ = std::max(controlRateHz, 100.0f);
        invControlRate_ = 1.0f / controlRate_;
        reset();
    }

    void reset() noexcept {
        heldCount_ = 0;
        latchCount_ = 0;
        stepPhase_ = 0.0f;
        stepIndex_ = 0;
        upDownDir_ = 1;
        started_ = false;
        gateActive_ = false;
        activeMidiNote_ = -1;
    }

    void noteOn(uint8_t note, float velocity, bool latch) noexcept {
        // If latching and no keys are currently physically held, start a fresh latched chord
        if (latch && heldCount_ == 0) {
            latchCount_ = 0;
        }
        addUnique(heldNotes_, heldCount_, note);
        addUnique(latchNotes_, latchCount_, note);
        lastVelocity_ = clampf(velocity, 0.1f, 1.0f);
    }

    void noteOff(uint8_t note, bool latch) noexcept {
        removeNote(heldNotes_, heldCount_, note);
        if (!latch) {
            removeNote(latchNotes_, latchCount_, note);
        }
    }

    void clearLatchIfNoHeld() noexcept {
        if (heldCount_ == 0) {
            latchCount_ = 0;
        }
    }

    TickResult process(bool run, bool latch, Mode mode, int octaves,
                       float bpm, int clockDivIdx, float gateLenNorm, float swingNorm) noexcept {
        TickResult res;
        if (!latch && heldCount_ == 0) {
            latchCount_ = 0;
        }

        const int poolCount = latch ? latchCount_ : heldCount_;
        const uint8_t* pool = latch ? latchNotes_ : heldNotes_;

        if (!run || poolCount <= 0) {
            if (activeMidiNote_ >= 0) {
                res.noteOff = true;
                res.prevNote = static_cast<uint8_t>(activeMidiNote_);
                activeMidiNote_ = -1;
            }
            started_ = false;
            stepPhase_ = 0.0f;
            stepIndex_ = 0;
            upDownDir_ = 1;
            gateActive_ = false;
            return res;
        }

        // Build expanded note list across 1..4 octaves on the stack (max 64 notes)
        const int safeOcts = (octaves < 1) ? 1 : ((octaves > 4) ? 4 : octaves);
        uint8_t baseNotes[kMaxHeld];
        for (int i = 0; i < poolCount; ++i) baseNotes[i] = pool[i];
        if (mode != Mode::Order) {
            // Sort ascending for Up / Down / UpDown / Random
            for (int i = 1; i < poolCount; ++i) {
                uint8_t key = baseNotes[i];
                int j = i - 1;
                while (j >= 0 && baseNotes[j] > key) {
                    baseNotes[j + 1] = baseNotes[j];
                    --j;
                }
                baseNotes[j + 1] = key;
            }
        }

        uint8_t expanded[kMaxHeld * 4];
        int totalNotes = 0;
        for (int oct = 0; oct < safeOcts; ++oct) {
            for (int i = 0; i < poolCount; ++i) {
                int n = static_cast<int>(baseNotes[i]) + oct * 12;
                if (n <= 120 && totalNotes < kMaxHeld * 4) {
                    expanded[totalNotes++] = static_cast<uint8_t>(n);
                }
            }
        }
        if (totalNotes == 0) return res;

        static constexpr float kDivMult[4] = {1.0f, 2.0f, 4.0f, 8.0f};
        const int dIdx = (clockDivIdx < 0) ? 0 : ((clockDivIdx > 3) ? 3 : clockDivIdx);
        const float stepsPerSec = (clampf(bpm, 40.0f, 240.0f) / 60.0f) * kDivMult[dIdx];
        const float swingAmt = clampf(swingNorm, 0.0f, 1.0f) * 0.22f;
        const bool isOdd = (stepIndex_ & 1) != 0;
        const float stepLenFactor = isOdd ? (1.0f - swingAmt) : (1.0f + swingAmt);
        const float phaseInc = (stepsPerSec * invControlRate_) / std::max(stepLenFactor, 0.25f);

        bool triggerNow = false;
        if (!started_) {
            started_ = true;
            stepIndex_ = (mode == Mode::Down) ? (totalNotes - 1) : 0;
            upDownDir_ = 1;
            stepPhase_ = 0.0f;
            triggerNow = true;
        } else {
            stepPhase_ += phaseInc;
            if (stepPhase_ >= 1.0f) {
                stepPhase_ -= 1.0f;
                advanceIndex(totalNotes, mode);
                triggerNow = true;
            }
        }

        const float gateFrac = clampf(0.10f + gateLenNorm * 0.85f, 0.10f, 0.94f);

        if (triggerNow) {
            if (stepIndex_ >= totalNotes) stepIndex_ = totalNotes - 1;
            if (stepIndex_ < 0) stepIndex_ = 0;

            if (activeMidiNote_ >= 0) {
                res.noteOff = true;
                res.prevNote = static_cast<uint8_t>(activeMidiNote_);
            }
            const uint8_t nextNote = expanded[stepIndex_];
            res.noteOn = true;
            res.note = nextNote;
            res.velocity = lastVelocity_;
            activeMidiNote_ = nextNote;
            gateActive_ = true;
        } else if (gateActive_ && stepPhase_ >= gateFrac) {
            if (activeMidiNote_ >= 0) {
                res.noteOff = true;
                res.prevNote = static_cast<uint8_t>(activeMidiNote_);
                activeMidiNote_ = -1;
            }
            gateActive_ = false;
        }

        return res;
    }

private:
    static void addUnique(uint8_t* arr, int& count, uint8_t note) noexcept {
        for (int i = 0; i < count; ++i) {
            if (arr[i] == note) return;
        }
        if (count < kMaxHeld) {
            arr[count++] = note;
        }
    }

    static void removeNote(uint8_t* arr, int& count, uint8_t note) noexcept {
        for (int i = 0; i < count; ++i) {
            if (arr[i] == note) {
                for (int j = i; j < count - 1; ++j) arr[j] = arr[j + 1];
                --count;
                return;
            }
        }
    }

    void advanceIndex(int total, Mode mode) noexcept {
        if (total <= 1) {
            stepIndex_ = 0;
            return;
        }
        switch (mode) {
            case Mode::Up:
            case Mode::Order:
                stepIndex_ = (stepIndex_ + 1) % total;
                break;
            case Mode::Down:
                stepIndex_ = (stepIndex_ - 1 + total) % total;
                break;
            case Mode::UpDown:
                stepIndex_ += upDownDir_;
                if (stepIndex_ >= total - 1) {
                    stepIndex_ = total - 1;
                    upDownDir_ = -1;
                } else if (stepIndex_ <= 0) {
                    stepIndex_ = 0;
                    upDownDir_ = 1;
                }
                break;
            case Mode::Random:
                rng_ ^= rng_ << 13;
                rng_ ^= rng_ >> 17;
                rng_ ^= rng_ << 5;
                stepIndex_ = static_cast<int>(rng_ % static_cast<uint32_t>(total));
                break;
        }
    }

    float controlRate_ = 1500.0f;
    float invControlRate_ = 1.0f / 1500.0f;

    uint8_t heldNotes_[kMaxHeld]{};
    int heldCount_ = 0;
    uint8_t latchNotes_[kMaxHeld]{};
    int latchCount_ = 0;

    float lastVelocity_ = 0.8f;
    float stepPhase_ = 0.0f;
    int stepIndex_ = 0;
    int upDownDir_ = 1;
    bool started_ = false;
    bool gateActive_ = false;
    int activeMidiNote_ = -1;
    uint32_t rng_ = 0x5A17D00Du;
};

} // namespace sub37
