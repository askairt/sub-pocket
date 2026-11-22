#pragma once

#include "FastMath.h"
#include <cstdint>

namespace sub37 {

// PolyBLEP anti-aliased oscillator with Sub 37 continuous waveshape morphing:
// wave = 0.00 .. 0.33 : Triangle -> Sawtooth
// wave = 0.33 .. 0.66 : Sawtooth -> Square (50% PW)
// wave = 0.66 .. 1.00 : Square (50%) -> Narrow Pulse (10% PW)
class PolyBlepOsc {
public:
    void reset(float initialPhase = 0.0f) noexcept {
        phase_ = initialPhase;
        subFlip_ = 1.0f;
        triInt_ = 0.0f;
    }

    // Returns sample in [-1, 1]. Sets wrapped = true when phase wraps (for Hard Sync / Sub).
    float process(float phaseInc, float wave, bool& wrapped) noexcept {
        const float dt = clampf(phaseInc, 1e-6f, 0.45f);
        phase_ += dt;
        wrapped = false;
        if (phase_ >= 1.0f) {
            phase_ -= 1.0f;
            wrapped = true;
            subFlip_ = -subFlip_;
        }

        const float w = clampf(wave, 0.0f, 1.0f);

        // Bandlimited Saw: 2*phase - 1 - polyBlep(phase, dt)
        const float saw = (2.0f * phase_ - 1.0f) - polyBlep(phase_, dt);

        if (w < 0.333333f) {
            // Morph Triangle -> Sawtooth
            // Bandlimited triangle via leaky integration of bandlimited square or direct folded wave
            // For crisp Sub 37 triangle with minimal aliasing:
            const float tri = 4.0f * std::fabs(phase_ - 0.5f) - 1.0f;
            const float blend = w * 3.0f;
            return tri + blend * (saw - tri);
        }

        if (w < 0.666667f) {
            // Morph Sawtooth -> Square (50% PW)
            const float sq = generatePulse(phase_, dt, 0.5f);
            const float blend = (w - 0.333333f) * 3.0f;
            return saw + blend * (sq - saw);
        }

        // Morph Square (50% PW) -> Narrow Pulse (10% PW)
        const float t = (w - 0.666667f) * 3.0f;
        const float pw = 0.5f - t * 0.40f; // 0.50 -> 0.10
        return generatePulse(phase_, dt, pw);
    }

    // Hard sync reset (called on Osc 2 when Osc 1 wraps).
    void hardSync(float masterPhase, float masterInc, float slaveInc) noexcept {
        // Sub-sample accurate phase reset
        const float frac = (masterInc > 1e-7f) ? (masterPhase / masterInc) : 0.0f;
        phase_ = clampf(frac * slaveInc, 0.0f, 0.9999f);
    }

    float subSquare() const noexcept { return subFlip_; }
    float phase() const noexcept { return phase_; }

private:
    static inline float polyBlep(float t, float dt) noexcept {
        if (t < dt) {
            const float x = t / dt;
            return x + x - x * x - 1.0f;
        }
        if (t > 1.0f - dt) {
            const float x = (t - 1.0f) / dt;
            return x * x + x + x + 1.0f;
        }
        return 0.0f;
    }

    static inline float generatePulse(float p, float dt, float pw) noexcept {
        float val = (p < pw) ? 1.0f : -1.0f;
        val += polyBlep(p, dt);
        float p2 = p - pw;
        if (p2 < 0.0f) p2 += 1.0f;
        val -= polyBlep(p2, dt);
        // DC offset compensation for asymmetric pulse widths
        return val - (2.0f * pw - 1.0f);
    }

    float phase_ = 0.0f;
    float subFlip_ = 1.0f;
    float triInt_ = 0.0f;
};

// Fast xorshift32 white noise generator (zero branches, ~2 cycles).
class FastNoise {
public:
    float process() noexcept {
        uint32_t x = state_;
        x ^= x << 13;
        x ^= x >> 17;
        x ^= x << 5;
        state_ = x;
        // Map uint32 -> [-1, 1]
        return static_cast<float>(static_cast<int32_t>(x)) * 4.656612875e-10f;
    }

private:
    uint32_t state_ = 0x9E3779B9u;
};

} // namespace sub37
