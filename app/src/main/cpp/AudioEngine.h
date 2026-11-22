#pragma once

#include "AdpfHelper.h"
#include "MidiReceiver.h"
#include "WavRecorder.h"
#include "sub37/SynthEngine.h"

#include <atomic>
#include <cstdint>
#include <memory>
#include <oboe/Oboe.h>

namespace sub37 {

struct AudioInfo {
    int32_t sampleRate = 48000;
    int32_t framesPerBurst = 128;
    int32_t bufferSizeFrames = 256;
    bool isAAudio = true;
    bool isExclusive = true;
    bool isRunning = false;
};

class AudioEngine : public oboe::AudioStreamDataCallback,
                    public oboe::AudioStreamErrorCallback {
public:
    AudioEngine() noexcept;
    ~AudioEngine() noexcept override;

    bool start() noexcept;
    void stop() noexcept;

    bool startExtInput() noexcept;
    void stopExtInput() noexcept;
    bool isExtInputRunning() const noexcept { return extInRunning_.load(std::memory_order_acquire); }

    SynthEngine& synth() noexcept { return synth_; }
    MidiReceiver& midi() noexcept { return midi_; }
    WavRecorder& recorder() noexcept { return recorder_; }
    AudioInfo getAudioInfo() const noexcept;

    oboe::DataCallbackResult onAudioReady(
        oboe::AudioStream* audioStream,
        void* audioData,
        int32_t numFrames) override;

    void onErrorAfterClose(oboe::AudioStream* audioStream, oboe::Result error) override;

private:
    class ExtInputCallback : public oboe::AudioStreamDataCallback {
    public:
        explicit ExtInputCallback(SynthEngine& s) noexcept : synth_(s) {}
        oboe::DataCallbackResult onAudioReady(
            oboe::AudioStream*, void* audioData, int32_t numFrames) override {
            synth_.pushExtAudio(static_cast<const float*>(audioData), numFrames);
            return oboe::DataCallbackResult::Continue;
        }
    private:
        SynthEngine& synth_;
    };

    SynthEngine synth_;
    MidiReceiver midi_;
    WavRecorder recorder_;
    AdpfHelper adpf_;
    ExtInputCallback extInCallback_{synth_};
    std::shared_ptr<oboe::AudioStream> stream_;
    std::shared_ptr<oboe::AudioStream> inputStream_;

    std::atomic<bool> isRunning_{false};
    std::atomic<bool> extInRunning_{false};
    std::atomic<bool> threadInitDone_{false};
    std::atomic<int32_t> sampleRate_{48000};
    std::atomic<int32_t> framesPerBurst_{128};
    std::atomic<int32_t> bufferSizeFrames_{256};
    std::atomic<bool> isAAudio_{false};
    std::atomic<bool> isExclusive_{false};

    float smoothedCpuPercent_ = 0.0f;
};

} // namespace sub37
