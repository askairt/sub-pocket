#pragma once

#include "FastMath.h"

namespace sub37 {

// Sub 37 style DAHDSR Envelope: Delay, Attack, Hold, Decay, Sustain, Release
// Supports velocity scaling, looping, and multi-trigger.
class DahdsrEnvelope {
public:
    enum class Stage { Idle, Delay, Attack, Hold, Decay, Sustain, Release };

    void prepare(float controlRateHz) noexcept {
        controlRate_ = std::max(controlRateHz, 100.0f);
        invControlRate_ = 1.0f / controlRate_;
        reset();
    }

    void reset() noexcept {
        stage_ = Stage::Idle;
        value_ = 0.0f;
        stageTimer_ = 0.0f;
        velocityScale_ = 1.0f;
    }

    void setParams(float delayNorm, float attackNorm, float holdNorm,
                   float decayNorm, float sustainNorm, float releaseNorm,
                   float velAmt, bool loop) noexcept {
        delaySec_ = (delayNorm <= 0.002f) ? 0.0f : normToEnvTimeSec(delayNorm) * 0.5f;
        attackSec_ = normToEnvTimeSec(attackNorm);
        holdSec_ = (holdNorm <= 0.002f) ? 0.0f : normToEnvTimeSec(holdNorm) * 0.5f;
        decaySec_ = normToEnvTimeSec(decayNorm);
        sustain_ = clampf(sustainNorm, 0.0f, 1.0f);
        releaseSec_ = normToEnvTimeSec(releaseNorm);
        velAmt_ = clampf(velAmt, 0.0f, 1.0f);
        loop_ = loop;
    }

    void noteOn(float velocity, bool retrigger) noexcept {
        velocityScale_ = (1.0f - velAmt_) + velAmt_ * clampf(velocity, 0.05f, 1.0f);
        if (!retrigger && stage_ != Stage::Idle && stage_ != Stage::Release) {
            return;
        }
        stageTimer_ = 0.0f;
        if (delaySec_ > 0.0f) {
            stage_ = Stage::Delay;
        } else {
            stage_ = Stage::Attack;
        }
    }

    void noteOff() noexcept {
        if (stage_ != Stage::Idle) {
            stage_ = Stage::Release;
        }
    }

    // Advance by 1 control-rate tick. Returns envelope output in [0, 1].
    float process() noexcept {
        switch (stage_) {
            case Stage::Idle:
                value_ = 0.0f;
                break;

            case Stage::Delay:
                stageTimer_ += invControlRate_;
                if (stageTimer_ >= delaySec_) {
                    stageTimer_ = 0.0f;
                    stage_ = Stage::Attack;
                }
                break;

            case Stage::Attack: {
                // Exponential-ish snappy analog attack curve (targets 1.08 then clamps at 1.0)
                const float coeff = 1.0f - std::expf(-invControlRate_ / std::max(attackSec_ * 0.35f, 0.0005f));
                value_ += coeff * (1.08f - value_);
                if (value_ >= 1.0f) {
                    value_ = 1.0f;
                    stageTimer_ = 0.0f;
                    stage_ = (holdSec_ > 0.0f) ? Stage::Hold : Stage::Decay;
                }
                break;
            }

            case Stage::Hold:
                value_ = 1.0f;
                stageTimer_ += invControlRate_;
                if (stageTimer_ >= holdSec_) {
                    stageTimer_ = 0.0f;
                    stage_ = Stage::Decay;
                }
                break;

            case Stage::Decay: {
                const float coeff = 1.0f - std::expf(-invControlRate_ / std::max(decaySec_ * 0.35f, 0.0008f));
                value_ += coeff * (sustain_ - value_);
                if (std::fabs(value_ - sustain_) < 0.0015f) {
                    value_ = sustain_;
                    if (loop_) {
                        stageTimer_ = 0.0f;
                        stage_ = (delaySec_ > 0.0f) ? Stage::Delay : Stage::Attack;
                    } else {
                        stage_ = Stage::Sustain;
                    }
                }
                break;
            }

            case Stage::Sustain:
                value_ = sustain_;
                if (loop_) {
                    stageTimer_ = 0.0f;
                    stage_ = (delaySec_ > 0.0f) ? Stage::Delay : Stage::Attack;
                }
                break;

            case Stage::Release: {
                const float coeff = 1.0f - std::expf(-invControlRate_ / std::max(releaseSec_ * 0.35f, 0.0008f));
                value_ += coeff * (0.0f - value_);
                if (value_ < 0.0004f) {
                    value_ = 0.0f;
                    stage_ = Stage::Idle;
                }
                break;
            }
        }
        return value_ * velocityScale_;
    }

    bool isActive() const noexcept { return stage_ != Stage::Idle; }
    float current() const noexcept { return value_ * velocityScale_; }

private:
    float controlRate_ = 1500.0f;
    float invControlRate_ = 1.0f / 1500.0f;

    Stage stage_ = Stage::Idle;
    float value_ = 0.0f;
    float stageTimer_ = 0.0f;
    float velocityScale_ = 1.0f;

    float delaySec_ = 0.0f;
    float attackSec_ = 0.01f;
    float holdSec_ = 0.0f;
    float decaySec_ = 0.3f;
    float sustain_ = 0.8f;
    float releaseSec_ = 0.25f;
    float velAmt_ = 0.3f;
    bool loop_ = false;
};

} // namespace sub37
