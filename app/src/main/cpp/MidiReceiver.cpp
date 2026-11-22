#include "MidiReceiver.h"

#include <chrono>
#include <cstdint>

namespace sub37 {

MidiReceiver::MidiReceiver(SynthEngine& engine) noexcept : engine_(engine) {
    clearMidiLearnMappings();
}

void MidiReceiver::armMidiLearn(int32_t paramId) noexcept {
    learnTargetParam_.store(paramId, std::memory_order_release);
}

void MidiReceiver::bindCcToParam(int32_t cc, int32_t paramId) noexcept {
    if (cc >= 0 && cc < 128) {
        ccToParam_[cc].store(paramId, std::memory_order_relaxed);
    }
}

void MidiReceiver::clearMidiLearnMappings() noexcept {
    learnTargetParam_.store(-1, std::memory_order_release);
    lastLearnedCc_.store(-1, std::memory_order_relaxed);
    for (int i = 0; i < 128; ++i) {
        ccToParam_[i].store(-1, std::memory_order_relaxed);
    }
}

int32_t MidiReceiver::consumeLastLearnedCc() noexcept {
    return lastLearnedCc_.exchange(-1, std::memory_order_acq_rel);
}

MidiReceiver::~MidiReceiver() noexcept {
    stopReading();
}

bool MidiReceiver::startReading(JNIEnv* env, jobject midiDeviceObj, int32_t portNumber) noexcept {
    stopReading();
    if (!env || !midiDeviceObj) return false;

    media_status_t status = AMidiDevice_fromJava(env, midiDeviceObj, &device_);
    if (status != AMEDIA_OK || !device_) {
        device_ = nullptr;
        return false;
    }

    status = AMidiOutputPort_open(device_, portNumber, &outputPort_);
    if (status != AMEDIA_OK || !outputPort_) {
        AMidiDevice_release(device_);
        device_ = nullptr;
        outputPort_ = nullptr;
        return false;
    }

    running_.store(true, std::memory_order_release);
    readerThread_ = std::thread([this]() { readLoop(); });
    return true;
}

void MidiReceiver::stopReading() noexcept {
    running_.store(false, std::memory_order_release);
    if (readerThread_.joinable()) {
        readerThread_.join();
    }
    if (outputPort_) {
        AMidiOutputPort_close(outputPort_);
        outputPort_ = nullptr;
    }
    if (device_) {
        AMidiDevice_release(device_);
        device_ = nullptr;
    }
}

void MidiReceiver::readLoop() noexcept {
    constexpr size_t kMaxBuf = 128;
    uint8_t buf[kMaxBuf];
    int32_t opcode = 0;
    size_t bytesReceived = 0;
    int64_t timestamp = 0;

    while (running_.load(std::memory_order_acquire)) {
        const ssize_t numMessages = AMidiOutputPort_receive(
            outputPort_, &opcode, buf, kMaxBuf, &bytesReceived, &timestamp);

        if (numMessages > 0) {
            if (opcode == AMIDI_OPCODE_DATA && bytesReceived > 0) {
                parseMidiMessage(buf, bytesReceived);
            }
        } else {
            // Low-power 1ms sleep when idle so MIDI thread uses ~0% CPU
            std::this_thread::sleep_for(std::chrono::milliseconds(1));
        }
    }
}

void MidiReceiver::parseMidiMessage(const uint8_t* data, size_t numBytes) noexcept {
    if (numBytes < 2) return;
    const uint8_t status = data[0] & 0xF0u;
    const uint8_t d1 = data[1] & 0x7Fu;
    const uint8_t d2 = (numBytes >= 3) ? (data[2] & 0x7Fu) : 0;

    switch (status) {
        case 0x90u: // Note On (vel 0 = Note Off)
            if (d2 > 0) {
                engine_.postNoteOn(d1, static_cast<float>(d2) / 127.0f);
            } else {
                engine_.postNoteOff(d1);
            }
            break;

        case 0x80u: // Note Off
            engine_.postNoteOff(d1);
            break;

        case 0xE0u: { // Pitch Bend (14-bit)
            const int bend14 = (static_cast<int>(d2) << 7) | static_cast<int>(d1);
            const float norm = (static_cast<float>(bend14) - 8192.0f) / 8192.0f;
            engine_.postPitchBend(norm);
            break;
        }

        case 0xB0u: { // Control Change (MIDI Learn + Sub 37 standard CCs)
            const float norm = static_cast<float>(d2) / 127.0f;
            if (d1 == 120 || d1 == 123) {
                engine_.postAllNotesOff();
                break;
            }
            const int32_t pendingLearn = learnTargetParam_.exchange(-1, std::memory_order_acq_rel);
            if (pendingLearn >= 0 && static_cast<uint32_t>(pendingLearn) < kParamCount) {
                ccToParam_[d1].store(pendingLearn, std::memory_order_relaxed);
                lastLearnedCc_.store(static_cast<int32_t>(d1), std::memory_order_release);
            }
            const int32_t mappedParam = ccToParam_[d1].load(std::memory_order_relaxed);
            if (mappedParam >= 0 && static_cast<uint32_t>(mappedParam) < kParamCount) {
                engine_.setParam(static_cast<ParamId>(mappedParam), norm);
                break;
            }
            switch (d1) {
                case 1:   engine_.postModWheel(norm); break;                        // Mod Wheel
                case 5:   engine_.setParam(ParamId::GlideTime, norm); break;        // Glide
                case 7:   engine_.setParam(ParamId::MasterVolume, norm); break;     // Volume
                case 19:
                case 74:  engine_.setParam(ParamId::FilterCutoff, norm); break;     // Cutoff
                case 21:
                case 71:  engine_.setParam(ParamId::FilterResonance, norm); break;  // Resonance
                case 18:  engine_.setParam(ParamId::FilterMultidrive, norm); break; // Multidrive
                default:  break;
            }
            break;
        }

        default:
            break;
    }
}

} // namespace sub37
