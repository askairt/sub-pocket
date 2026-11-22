#pragma once

#include "FastMath.h"
#include <cstdint>

namespace sub37 {

// 8-note priority stack implementing Sub 37 Mono & 2-note Paraphonic (Duo-Mode) note splitting
// plus Glide (LCR / LCT / EXP).
class NoteStack {
public:
    static constexpr int kMaxNotes = 8;

    enum class Priority : int { Low = 0, High = 1, Last = 2 };
    enum class GlideType : int { LCR = 0, LCT = 1, EXP = 2 };

    struct VoiceState {
        float osc1Note = 60.0f;
        float osc2Note = 60.0f;
        bool gate = false;
        bool trigger = false;
        float velocity = 0.8f;
        int activeCount = 0;
    };

    void prepare(float controlRateHz) noexcept {
        controlRate_ = std::max(controlRateHz, 100.0f);
        invControlRate_ = 1.0f / controlRate_;
        clear();
    }

    void clear() noexcept {
        count_ = 0;
        gate_ = false;
        osc1Current_ = 60.0f;
        osc2Current_ = 60.0f;
        osc1Target_ = 60.0f;
        osc2Target_ = 60.0f;
    }

    // Returns true if envelopes should trigger (respects multiTrig).
    bool noteOn(int midiNote, float velocity, bool duoMode, Priority prio, bool multiTrig) noexcept {
        const bool wasEmpty = (count_ == 0);
        // Remove existing entry if re-pressed
        removeNote(midiNote);
        if (count_ < kMaxNotes) {
            notes_[count_] = midiNote;
            vels_[count_] = clampf(velocity, 0.01f, 1.0f);
            ++count_;
        } else {
            // Shift left, push newest at end
            for (int i = 0; i < kMaxNotes - 1; ++i) {
                notes_[i] = notes_[i + 1];
                vels_[i] = vels_[i + 1];
            }
            notes_[kMaxNotes - 1] = midiNote;
            vels_[kMaxNotes - 1] = clampf(velocity, 0.01f, 1.0f);
        }

        lastVelocity_ = clampf(velocity, 0.01f, 1.0f);
        gate_ = true;
        updateTargets(duoMode, prio, wasEmpty);
        return wasEmpty || multiTrig;
    }

    // Returns true if gate turned off (all notes released).
    bool noteOff(int midiNote, bool duoMode, Priority prio) noexcept {
        removeNote(midiNote);
        if (count_ == 0) {
            gate_ = false;
            return true;
        }
        updateTargets(duoMode, prio, false);
        return false;
    }

    // Advance glide by 1 control-rate tick.
    VoiceState process(float glideTimeNorm, GlideType glideType, bool legatoOnly) noexcept {
        const float timeSec = (glideTimeNorm <= 0.002f) ? 0.0f : (glideTimeNorm * glideTimeNorm * 2.0f);
        const bool shouldGlide = (timeSec > 0.0f) && (!legatoOnly || count_ > 1);

        if (!shouldGlide) {
            osc1Current_ = osc1Target_;
            osc2Current_ = osc2Target_;
        } else {
            stepGlide(osc1Current_, osc1Target_, timeSec, glideType);
            stepGlide(osc2Current_, osc2Target_, timeSec, glideType);
        }

        VoiceState st;
        st.osc1Note = osc1Current_;
        st.osc2Note = osc2Current_;
        st.gate = gate_;
        st.velocity = lastVelocity_;
        st.activeCount = count_;
        return st;
    }

    int activeCount() const noexcept { return count_; }
    bool gate() const noexcept { return gate_; }

private:
    void removeNote(int midiNote) noexcept {
        for (int i = 0; i < count_; ++i) {
            if (notes_[i] == midiNote) {
                for (int j = i; j < count_ - 1; ++j) {
                    notes_[j] = notes_[j + 1];
                    vels_[j] = vels_[j + 1];
                }
                --count_;
                return;
            }
        }
    }

    void updateTargets(bool duoMode, Priority prio, bool snapIfFirst) noexcept {
        if (count_ <= 0) return;

        int low = notes_[0];
        int high = notes_[0];
        for (int i = 1; i < count_; ++i) {
            if (notes_[i] < low) low = notes_[i];
            if (notes_[i] > high) high = notes_[i];
        }
        const int last = notes_[count_ - 1];

        if (duoMode && count_ >= 2) {
            // Sub 37 Duo-Mode: Osc 1 plays lowest held note, Osc 2 plays highest held note
            osc1Target_ = static_cast<float>(low);
            osc2Target_ = static_cast<float>(high);
        } else {
            int chosen = last;
            if (prio == Priority::Low) chosen = low;
            else if (prio == Priority::High) chosen = high;
            osc1Target_ = static_cast<float>(chosen);
            osc2Target_ = static_cast<float>(chosen);
        }

        if (snapIfFirst) {
            // If first note from silence and glide isn't forced, keep smooth or snap
            if (osc1Current_ == 60.0f && count_ == 1) {
                osc1Current_ = osc1Target_;
                osc2Current_ = osc2Target_;
            }
        }
    }

    void stepGlide(float& current, float target, float timeSec, GlideType type) noexcept {
        const float diff = target - current;
        if (std::fabs(diff) < 1e-4f) {
            current = target;
            return;
        }
        switch (type) {
            case GlideType::LCR: {
                // Linear Constant Rate: semitones per second (12 st / timeSec)
                const float maxStep = (12.0f / std::max(timeSec, 0.001f)) * invControlRate_;
                if (std::fabs(diff) <= maxStep) current = target;
                else current += (diff > 0.0f ? maxStep : -maxStep);
                break;
            }
            case GlideType::LCT: {
                // Linear Constant Time
                const float step = (std::fabs(diff) / std::max(timeSec, 0.001f)) * invControlRate_ * 4.0f;
                if (std::fabs(diff) <= step) current = target;
                else current += (diff > 0.0f ? step : -step);
                break;
            }
            case GlideType::EXP: {
                const float coeff = 1.0f - std::expf(-invControlRate_ / std::max(timeSec * 0.25f, 0.001f));
                current += coeff * diff;
                break;
            }
        }
    }

    float controlRate_ = 1500.0f;
    float invControlRate_ = 1.0f / 1500.0f;
    int notes_[kMaxNotes]{};
    float vels_[kMaxNotes]{};
    int count_ = 0;
    bool gate_ = false;
    float lastVelocity_ = 0.8f;

    float osc1Current_ = 60.0f;
    float osc2Current_ = 60.0f;
    float osc1Target_ = 60.0f;
    float osc2Target_ = 60.0f;
};

} // namespace sub37
