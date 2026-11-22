#pragma once

#include "sub37/FastMath.h"
#include "sub37/LockFreeQueue.h"

#include <atomic>
#include <chrono>
#include <cstdint>
#include <cstdio>
#include <string>
#include <thread>

namespace sub37 {

// Real-time safe stereo 16-bit PCM WAV recorder.
// Audio thread pushes float32 stereo pairs into a lock-free SPSC ring buffer (zero syscalls/locks).
// Background writer thread drains to disk and patches the WAV header on stop().
class WavRecorder {
public:
    struct StereoFrame {
        float l = 0.0f;
        float r = 0.0f;
    };

    WavRecorder() noexcept = default;
    ~WavRecorder() noexcept { stop(); }

    bool start(const std::string& filePath, int32_t sampleRate) noexcept {
        stop();
        file_ = std::fopen(filePath.c_str(), "wb");
        if (!file_) return false;

        sampleRate_ = (sampleRate > 0) ? sampleRate : 48000;
        framesWritten_.store(0, std::memory_order_relaxed);
        ring_.clear();

        // Write 44-byte placeholder WAV header
        uint8_t header[44]{};
        std::fwrite(header, 1, 44, file_);

        running_.store(true, std::memory_order_release);
        writerThread_ = std::thread([this]() { writerLoop(); });
        return true;
    }

    // Called from RT audio thread: lock-free, wait-free, zero allocations.
    inline void pushInterleaved(const float* stereoInterleaved, int32_t numFrames) noexcept {
        if (!running_.load(std::memory_order_acquire)) return;
        for (int32_t i = 0; i < numFrames; ++i) {
            ring_.push(StereoFrame{stereoInterleaved[i * 2], stereoInterleaved[i * 2 + 1]});
        }
    }

    void stop() noexcept {
        if (!running_.exchange(false, std::memory_order_acq_rel)) {
            return;
        }
        if (writerThread_.joinable()) {
            writerThread_.join();
        }
        if (file_) {
            const uint32_t dataBytes = static_cast<uint32_t>(framesWritten_.load(std::memory_order_relaxed) * 4u);
            writeWavHeader(file_, sampleRate_, dataBytes);
            std::fclose(file_);
            file_ = nullptr;
        }
    }

    bool isRecording() const noexcept {
        return running_.load(std::memory_order_acquire);
    }

    float recordedSeconds() const noexcept {
        const uint64_t f = framesWritten_.load(std::memory_order_relaxed);
        return static_cast<float>(f) / static_cast<float>(std::max(sampleRate_, 8000));
    }

private:
    void writerLoop() noexcept {
        constexpr int kBatch = 512;
        int16_t pcm[kBatch * 2];

        while (running_.load(std::memory_order_acquire) || !ring_.empty()) {
            int count = 0;
            StereoFrame fr;
            while (count < kBatch && ring_.pop(fr)) {
                pcm[count * 2] = static_cast<int16_t>(clampf(fr.l, -1.0f, 1.0f) * 32767.0f);
                pcm[count * 2 + 1] = static_cast<int16_t>(clampf(fr.r, -1.0f, 1.0f) * 32767.0f);
                ++count;
            }
            if (count > 0 && file_) {
                std::fwrite(pcm, sizeof(int16_t) * 2, static_cast<size_t>(count), file_);
                framesWritten_.fetch_add(static_cast<uint64_t>(count), std::memory_order_relaxed);
            } else {
                std::this_thread::sleep_for(std::chrono::milliseconds(5));
            }
        }
    }

    static void writeU32(uint8_t* p, uint32_t v) noexcept {
        p[0] = static_cast<uint8_t>(v & 0xFFu);
        p[1] = static_cast<uint8_t>((v >> 8) & 0xFFu);
        p[2] = static_cast<uint8_t>((v >> 16) & 0xFFu);
        p[3] = static_cast<uint8_t>((v >> 24) & 0xFFu);
    }

    static void writeU16(uint8_t* p, uint16_t v) noexcept {
        p[0] = static_cast<uint8_t>(v & 0xFFu);
        p[1] = static_cast<uint8_t>((v >> 8) & 0xFFu);
    }

    static void writeWavHeader(FILE* f, int32_t sampleRate, uint32_t dataBytes) noexcept {
        uint8_t h[44]{};
        h[0] = 'R'; h[1] = 'I'; h[2] = 'F'; h[3] = 'F';
        writeU32(h + 4, 36u + dataBytes);
        h[8] = 'W'; h[9] = 'A'; h[10] = 'V'; h[11] = 'E';
        h[12] = 'f'; h[13] = 'm'; h[14] = 't'; h[15] = ' ';
        writeU32(h + 16, 16u);                          // PCM chunk size
        writeU16(h + 20, 1u);                           // PCM format
        writeU16(h + 22, 2u);                           // Stereo
        writeU32(h + 24, static_cast<uint32_t>(sampleRate));
        writeU32(h + 28, static_cast<uint32_t>(sampleRate) * 4u); // Byte rate
        writeU16(h + 32, 4u);                           // Block align
        writeU16(h + 34, 16u);                          // Bits per sample
        h[36] = 'd'; h[37] = 'a'; h[38] = 't'; h[39] = 'a';
        writeU32(h + 40, dataBytes);

        std::fseek(f, 0, SEEK_SET);
        std::fwrite(h, 1, 44, f);
    }

    LockFreeSpscQueue<StereoFrame, 32768> ring_;
    std::atomic<bool> running_{false};
    std::atomic<uint64_t> framesWritten_{0};
    int32_t sampleRate_ = 48000;
    FILE* file_ = nullptr;
    std::thread writerThread_;
};

} // namespace sub37
