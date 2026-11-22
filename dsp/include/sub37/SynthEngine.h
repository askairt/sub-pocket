#pragma once

#include "Arpeggiator.h"
#include "DahdsrEnvelope.h"
#include "FastMath.h"
#include "LockFreeQueue.h"
#include "ModBus.h"
#include "NoteStack.h"
#include "ParamIds.h"
#include "PolyBlepOsc.h"
#include "StepSequencer.h"
#include "StereoFx.h"
#include "ZdfLadderFilter.h"

#include <atomic>
#include <cstdint>

namespace sub37 {

enum class EventType : uint8_t {
    NoteOn = 0,
    NoteOff = 1,
    PitchBend = 2,
    ModWheel = 3,
    AllNotesOff = 4
};

struct SynthEvent {
    EventType type = EventType::NoteOn;
    uint8_t note = 60;
    float value = 0.0f; // Velocity [0..1], PitchBend [-1..1], ModWheel [0..1]
};

struct Telemetry {
    float peakLevel = 0.0f;
    float cpuLoadPercent = 0.0f;
    int32_t xrunCount = 0;
    int32_t activeNotes = 0;
    bool clipped = false;
    int32_t seqStep = 0;
};

// Top-level Sub 37 DSP engine.
// Real-time safe: zero allocations, zero locks, zero syscalls in renderBlock().
class SynthEngine {
public:
    static constexpr int32_t kControlBlockSize = 32;

    SynthEngine() noexcept;

    void prepare(float sampleRate) noexcept;
    void reset() noexcept;

    // Thread-safe parameter write from UI/MIDI threads.
    void setParam(ParamId id, float value) noexcept;
    float getParam(ParamId id) const noexcept;
    void resetDefaultParams() noexcept;

    // Thread-safe event enqueue (UI touch keyboard or MIDI thread -> Audio thread).
    bool postNoteOn(uint8_t midiNote, float velocity) noexcept;
    bool postNoteOff(uint8_t midiNote) noexcept;
    bool postPitchBend(float normalizedMinusOneToOne) noexcept;
    bool postModWheel(float normalizedZeroToOne) noexcept;
    bool postAllNotesOff() noexcept;

    // Thread-safe 64-step sequencer access
    StepSequencer& sequencer() noexcept { return sequencer_; }
    const StepSequencer& sequencer() const noexcept { return sequencer_; }

    // Lock-free external audio input (Oboe Input Stream -> Moog Ladder Filter).
    void pushExtAudio(const float* monoSamples, int32_t numFrames) noexcept;
    void clearExtAudio() noexcept;

    // Real-time audio callback render entry point (interleaved stereo float32).
    void renderBlock(float* outStereoInterleaved, int32_t numFrames) noexcept;

    // Telemetry updated by audio engine / read by UI.
    void setPerfStats(float cpuLoadPercent, int32_t xrunCount) noexcept;
    Telemetry readAndClearTelemetry() noexcept;

    // Lock-free 128-sample zero-crossing oscilloscope snapshot for UI.
    static constexpr int32_t kScopeSize = 128;
    void readScope(float* out128Samples) const noexcept;

private:
    void drainEvents() noexcept;
    static float octaveIndexToSemitones(float idx) noexcept;

    float sampleRate_ = 48000.0f;
    float invSampleRate_ = 1.0f / 48000.0f;

    alignas(64) std::atomic<float> params_[kParamCount]{};
    LockFreeSpscQueue<SynthEvent, 256> eventQueue_;
    LockFreeSpscQueue<float, 4096> extInQueue_;

    // DSP modules
    NoteStack noteStack_;
    StepSequencer sequencer_;
    Arpeggiator arpeggiator_;
    PolyBlepOsc osc1_;
    PolyBlepOsc osc2_;
    FastNoise noise_;
    ZdfLadderFilter filter_;
    DahdsrEnvelope filterEnv_;
    DahdsrEnvelope ampEnv_;
    ModBus modBus1_;
    ModBus modBus2_;
    DcBlocker dcBlocker_;
    StereoFx stereoFx_;

    // Double-buffered lock-free oscilloscope capture
    float scopeBuffers_[2][kScopeSize]{};
    std::atomic<int> scopeFrontIdx_{0};
    int scopeWritePos_ = 0;
    bool scopeCapturing_ = false;
    float scopePrevSample_ = 0.0f;
    int scopeHoldoff_ = 0;

    // Smoothers for zipper-free real-time knob tweaks
    OnePoleSmoother cutoffSmoother_;
    OnePoleSmoother resSmoother_;
    OnePoleSmoother driveSmoother_;
    OnePoleSmoother masterSmoother_;

    float pitchBend_ = 0.0f; // [-1, 1]
    float modWheel_ = 0.0f;  // [0, 1]
    float prevAmpGain_ = 0.0f;

    // Atomic telemetry
    std::atomic<float> peakAtomic_{0.0f};
    std::atomic<float> cpuAtomic_{0.0f};
    std::atomic<int32_t> xrunAtomic_{0};
    std::atomic<int32_t> activeNotesAtomic_{0};
    std::atomic<bool> clipAtomic_{false};
};

} // namespace sub37
