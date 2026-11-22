#pragma once

#include "FastMath.h"
#include <algorithm>
#include <cmath>
#include <cstdint>

namespace sub37 {

// Low-CPU Analog Stereo FX Strip:
// 1. Dual-tap Quadrature BBD Stereo Chorus (warm 1-pole BBD tone filter)
// 2. Ping-Pong Tape Delay (BPM-syncable, soft tape saturation + low-pass damping in feedback)
// Zero heap allocations; all delay buffers are fixed power-of-2 arrays.
class StereoFx {
public:
    static constexpr uint32_t kChorusBufSize = 2048;  // ~42ms @ 48kHz
    static constexpr uint32_t kChorusMask = kChorusBufSize - 1;

    static constexpr uint32_t kDelayBufSize = 65536;  // ~1.36s @ 48kHz
    static constexpr uint32_t kDelayMask = kDelayBufSize - 1;

    // Lightweight Stereo Plate Reverb (4 parallel damped combs + 2 series allpasses per channel)
    static constexpr int kCombLenL[4] = {1116, 1188, 1277, 1356};
    static constexpr int kCombLenR[4] = {1139, 1211, 1300, 1379};
    static constexpr int kApLenL[2]   = {556, 441};
    static constexpr int kApLenR[2]   = {579, 464};
    static constexpr int kMaxComb     = 1408;
    static constexpr int kMaxAp       = 608;

    void prepare(float sampleRate) noexcept {
        sampleRate_ = std::max(sampleRate, 8000.0f);
        invSampleRate_ = 1.0f / sampleRate_;
        // Warm BBD/Tape low-pass filter coeff (~4.2 kHz)
        tapeLpCoeff_ = clampf(1.0f - std::expf(-kTwoPi * 4200.0f * invSampleRate_), 0.05f, 0.95f);
        reset();
    }

    void reset() noexcept {
        for (float& s : chorusBuf_) s = 0.0f;
        for (float& s : delayBufL_) s = 0.0f;
        for (float& s : delayBufR_) s = 0.0f;
        chorusWrite_ = 0;
        delayWrite_ = 0;
        lfoPhase_ = 0.0f;
        tapeLpL_ = 0.0f;
        tapeLpR_ = 0.0f;
        smoothedDelaySamples_ = sampleRate_ * 0.375f;

        for (int c = 0; c < 4; ++c) {
            for (int i = 0; i < kMaxComb; ++i) {
                combL_[c][i] = 0.0f;
                combR_[c][i] = 0.0f;
            }
            combIdxL_[c] = 0;
            combIdxR_[c] = 0;
            combLpL_[c] = 0.0f;
            combLpR_[c] = 0.0f;
        }
        for (int a = 0; a < 2; ++a) {
            for (int i = 0; i < kMaxAp; ++i) {
                apL_[a][i] = 0.0f;
                apR_[a][i] = 0.0f;
            }
            apIdxL_[a] = 0;
            apIdxR_[a] = 0;
        }
        reverbEnergy_ = 0.0f;
    }

    void process(float monoIn,
                 float chorusMix, float chorusRateNorm, float chorusDepthNorm,
                 float delayMix, float delayTimeNorm, float delayFeedback,
                 bool delaySync, float bpm,
                 float reverbMix, float reverbDecay, float reverbDamp,
                 float& outL, float& outR) noexcept {
        float dryL = monoIn;
        float dryR = monoIn;

        // --- 1. BBD Stereo Chorus ---
        const float cMix = clampf(chorusMix, 0.0f, 1.0f);
        if (cMix > 0.002f) {
            chorusBuf_[chorusWrite_] = monoIn;

            // LFO rate: 0.15 Hz .. 3.8 Hz
            const float rateHz = 0.15f + clampf(chorusRateNorm, 0.0f, 1.0f) * 3.65f;
            lfoPhase_ += rateHz * invSampleRate_;
            if (lfoPhase_ >= 1.0f) lfoPhase_ -= 1.0f;

            // Cheap triangle quadrature LFO (90 deg phase offset for wide L/R stereo image)
            const float triL = 1.0f - 4.0f * std::fabs(lfoPhase_ - 0.5f);
            float pR = lfoPhase_ + 0.25f;
            if (pR >= 1.0f) pR -= 1.0f;
            const float triR = 1.0f - 4.0f * std::fabs(pR - 0.5f);

            const float baseMs = 11.0f;
            const float depthMs = 0.5f + clampf(chorusDepthNorm, 0.0f, 1.0f) * 6.5f;
            const float dSamplesL = (baseMs + triL * depthMs) * (sampleRate_ * 0.001f);
            const float dSamplesR = (baseMs + triR * depthMs) * (sampleRate_ * 0.001f);

            const float wetL = readLinear(chorusBuf_, kChorusMask, chorusWrite_, dSamplesL);
            const float wetR = readLinear(chorusBuf_, kChorusMask, chorusWrite_, dSamplesR);

            chorusWrite_ = (chorusWrite_ + 1u) & kChorusMask;

            dryL = monoIn * (1.0f - 0.35f * cMix) + wetL * (0.65f * cMix);
            dryR = monoIn * (1.0f - 0.35f * cMix) + wetR * (0.65f * cMix);
        }

        // --- 2. Ping-Pong Tape Delay ---
        const float dMix = clampf(delayMix, 0.0f, 1.0f);
        const float fb = clampf(delayFeedback, 0.0f, 0.86f);
        if (dMix > 0.002f || std::fabs(tapeLpL_) > 1e-5f || std::fabs(tapeLpR_) > 1e-5f) {
            float targetSec = 0.35f;
            if (delaySync) {
                // Sync to BPM: 0..1 selects 1/16, 1/8, dotted 1/8, 1/4, dotted 1/4
                static constexpr float kBeatMult[5] = {0.25f, 0.5f, 0.75f, 1.0f, 1.5f};
                const int idx = std::min(4, static_cast<int>(clampf(delayTimeNorm, 0.0f, 0.999f) * 5.0f));
                targetSec = (60.0f / clampf(bpm, 40.0f, 240.0f)) * kBeatMult[idx];
            } else {
                targetSec = 0.05f + clampf(delayTimeNorm, 0.0f, 1.0f) * 0.85f;
            }

            const float targetSamples = clampf(targetSec * sampleRate_, 64.0f, static_cast<float>(kDelayBufSize - 8));
            // Smooth delay time changes for classic analog tape pitch slew
            smoothedDelaySamples_ += 0.0015f * (targetSamples - smoothedDelaySamples_);

            const float tapL = readLinear(delayBufL_, kDelayMask, delayWrite_, smoothedDelaySamples_);
            // Slightly offset right tap (or ping-pong) for lush stereo spread
            const float tapR = readLinear(delayBufR_, kDelayMask, delayWrite_, smoothedDelaySamples_);

            // Tape damping (low-pass + gentle saturation in feedback path)
            tapeLpL_ += tapeLpCoeff_ * (tapL - tapeLpL_);
            tapeLpR_ += tapeLpCoeff_ * (tapR - tapeLpR_);

            // Ping-Pong cross-feedback: L feeds R, R feeds L
            delayBufL_[delayWrite_] = fastTanh(dryL * 0.75f + tapeLpR_ * fb);
            delayBufR_[delayWrite_] = fastTanh(dryR * 0.35f + tapeLpL_ * fb);
            delayWrite_ = (delayWrite_ + 1u) & kDelayMask;

            outL = dryL + tapL * dMix;
            outR = dryR + tapR * dMix;
        } else {
            outL = dryL;
            outR = dryR;
        }

        // --- 3. Lush Stereo Plate Reverb ---
        const float rMix = clampf(reverbMix, 0.0f, 1.0f);
        if (rMix > 0.002f || reverbEnergy_ > 1e-5f) {
            const float fbRev = 0.62f + clampf(reverbDecay, 0.0f, 1.0f) * 0.31f; // 0.62..0.93
            const float damp = 0.12f + clampf(reverbDamp, 0.0f, 1.0f) * 0.62f;
            const float dampInv = 1.0f - damp;
            const float revIn = (outL + outR) * 0.18f;

            float sumL = 0.0f;
            float sumR = 0.0f;
            for (int c = 0; c < 4; ++c) {
                int iL = combIdxL_[c];
                float yL = combL_[c][iL];
                combLpL_[c] = yL * dampInv + combLpL_[c] * damp;
                combL_[c][iL] = revIn + combLpL_[c] * fbRev;
                if (++iL >= kCombLenL[c]) iL = 0;
                combIdxL_[c] = iL;
                sumL += yL;

                int iR = combIdxR_[c];
                float yR = combR_[c][iR];
                combLpR_[c] = yR * dampInv + combLpR_[c] * damp;
                combR_[c][iR] = revIn + combLpR_[c] * fbRev;
                if (++iR >= kCombLenR[c]) iR = 0;
                combIdxR_[c] = iR;
                sumR += yR;
            }

            // 2 series allpass diffusers per channel
            for (int a = 0; a < 2; ++a) {
                int iL = apIdxL_[a];
                float bL = apL_[a][iL];
                float outApL = -sumL + bL;
                apL_[a][iL] = sumL + bL * 0.5f;
                if (++iL >= kApLenL[a]) iL = 0;
                apIdxL_[a] = iL;
                sumL = outApL;

                int iR = apIdxR_[a];
                float bR = apR_[a][iR];
                float outApR = -sumR + bR;
                apR_[a][iR] = sumR + bR * 0.5f;
                if (++iR >= kApLenR[a]) iR = 0;
                apIdxR_[a] = iR;
                sumR = outApR;
            }

            reverbEnergy_ = reverbEnergy_ * 0.999f + (std::fabs(sumL) + std::fabs(sumR)) * 0.001f;
            outL = outL * (1.0f - 0.35f * rMix) + sumL * (0.75f * rMix);
            outR = outR * (1.0f - 0.35f * rMix) + sumR * (0.75f * rMix);
        }
    }

private:
    static inline float readLinear(const float* buf, uint32_t mask, uint32_t writeIdx, float delaySamples) noexcept {
        const float readPos = static_cast<float>(writeIdx) - delaySamples;
        const int32_t i0 = static_cast<int32_t>(std::floor(readPos));
        const float frac = readPos - static_cast<float>(i0);
        const uint32_t idx0 = static_cast<uint32_t>(i0) & mask;
        const uint32_t idx1 = (idx0 + 1u) & mask;
        return buf[idx0] + frac * (buf[idx1] - buf[idx0]);
    }

    float sampleRate_ = 48000.0f;
    float invSampleRate_ = 1.0f / 48000.0f;
    float tapeLpCoeff_ = 0.4f;

    float chorusBuf_[kChorusBufSize]{};
    uint32_t chorusWrite_ = 0;
    float lfoPhase_ = 0.0f;

    float delayBufL_[kDelayBufSize]{};
    float delayBufR_[kDelayBufSize]{};
    uint32_t delayWrite_ = 0;
    float tapeLpL_ = 0.0f;
    float tapeLpR_ = 0.0f;
    float smoothedDelaySamples_ = 18000.0f;

    float combL_[4][kMaxComb]{};
    float combR_[4][kMaxComb]{};
    int combIdxL_[4]{};
    int combIdxR_[4]{};
    float combLpL_[4]{};
    float combLpR_[4]{};

    float apL_[2][kMaxAp]{};
    float apR_[2][kMaxAp]{};
    int apIdxL_[2]{};
    int apIdxR_[2]{};
    float reverbEnergy_ = 0.0f;
};

} // namespace sub37
