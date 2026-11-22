#pragma once

#include "sub37/SynthEngine.h"

#include <amidi/AMidi.h>
#include <atomic>
#include <jni.h>
#include <thread>

namespace sub37 {

// Zero-JNI NDK AMidi receiver (API 29+).
// Polls an opened AMidiOutputPort on a dedicated background thread and posts
// events directly into SynthEngine's lock-free SPSC queue.
class MidiReceiver {
public:
    explicit MidiReceiver(SynthEngine& engine) noexcept;
    ~MidiReceiver() noexcept;

    bool startReading(JNIEnv* env, jobject midiDeviceObj, int32_t portNumber) noexcept;
    void stopReading() noexcept;
    bool isConnected() const noexcept { return running_.load(std::memory_order_acquire); }

    // Lock-free MIDI CC Learn
    void armMidiLearn(int32_t paramId) noexcept;
    void bindCcToParam(int32_t cc, int32_t paramId) noexcept;
    void clearMidiLearnMappings() noexcept;
    int32_t consumeLastLearnedCc() noexcept;

private:
    void readLoop() noexcept;
    void parseMidiMessage(const uint8_t* data, size_t numBytes) noexcept;

    SynthEngine& engine_;
    AMidiDevice* device_ = nullptr;
    AMidiOutputPort* outputPort_ = nullptr;
    std::atomic<bool> running_{false};
    std::thread readerThread_;

    std::atomic<int32_t> learnTargetParam_{-1};
    std::atomic<int32_t> lastLearnedCc_{-1};
    std::atomic<int32_t> ccToParam_[128]{};
};

} // namespace sub37
