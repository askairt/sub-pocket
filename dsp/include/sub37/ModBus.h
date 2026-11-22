#pragma once

#include "FastMath.h"
#include <cstdint>

namespace sub37 {

// Sub 37 Modulation Bus (LFO + Filter Env source -> Pitch / Filter / Wave).
class ModBus {
public:
    enum class Source : int {
        Triangle = 0,
        Square = 1,
        Saw = 2,
        Ramp = 3,
        SampleAndHold = 4,
        FilterEnv = 5
    };

    struct ModOutputs {
        float pitchSemitones = 0.0f;
        float filterOctaves = 0.0f;
        float waveOffset = 0.0f;
    };

    void prepare(float controlRateHz) noexcept {
        controlRate_ = std::max(controlRateHz, 100.0f);
        invControlRate_ = 1.0f / controlRate_;
        phase_ = 0.0f;
        shValue_ = 0.0f;
    }

    void resetPhase() noexcept {
        phase_ = 0.0f;
    }

    ModOutputs process(float rateNorm, int sourceIdx, float pitchAmt, float filterAmt,
                       float waveAmt, float busAmount, float modWheel, float filterEnvValue) noexcept {
        const float rateHz = normToLfoHz(rateNorm);
        phase_ += rateHz * invControlRate_;
        if (phase_ >= 1.0f) {
            phase_ -= 1.0f;
            // Update Sample & Hold on cycle wrap
            rng_ ^= rng_ << 13;
            rng_ ^= rng_ >> 17;
            rng_ ^= rng_ << 5;
            shValue_ = static_cast<float>(static_cast<int32_t>(rng_)) * 4.656612875e-10f;
        }

        float src = 0.0f;
        switch (static_cast<Source>(sourceIdx)) {
            case Source::Triangle:
                src = 1.0f - 4.0f * std::fabs(phase_ - 0.5f);
                break;
            case Source::Square:
                src = (phase_ < 0.5f) ? 1.0f : -1.0f;
                break;
            case Source::Saw:
                src = 1.0f - 2.0f * phase_;
                break;
            case Source::Ramp:
                src = 2.0f * phase_ - 1.0f;
                break;
            case Source::SampleAndHold:
                src = shValue_;
                break;
            case Source::FilterEnv:
                src = filterEnvValue;
                break;
        }

        // Sub 37 Mod Wheel scales/adds to bus amount
        const float depth = clampf(busAmount + modWheel, 0.0f, 1.0f);
        const float modSignal = src * depth;

        ModOutputs out;
        out.pitchSemitones = modSignal * clampf(pitchAmt, 0.0f, 1.0f) * 12.0f;
        out.filterOctaves  = modSignal * clampf(filterAmt, 0.0f, 1.0f) * 4.0f;
        out.waveOffset     = modSignal * clampf(waveAmt, 0.0f, 1.0f) * 0.5f;
        return out;
    }

private:
    float controlRate_ = 1500.0f;
    float invControlRate_ = 1.0f / 1500.0f;
    float phase_ = 0.0f;
    float shValue_ = 0.0f;
    uint32_t rng_ = 0x12345678u;
};

} // namespace sub37
