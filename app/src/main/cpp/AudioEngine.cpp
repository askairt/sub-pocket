#include "AudioEngine.h"
#include "sub37/FastMath.h"

#include <android/log.h>
#include <chrono>
#include <unistd.h>

#define LOG_TAG "Sub37Audio"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace sub37 {

AudioEngine::AudioEngine() noexcept : midi_(synth_) {}

AudioEngine::~AudioEngine() noexcept {
    stop();
}

bool AudioEngine::start() noexcept {
    stop();

    oboe::AudioStreamBuilder builder;
    builder.setDirection(oboe::Direction::Output)
        ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
        ->setSharingMode(oboe::SharingMode::Exclusive)
        ->setFormat(oboe::AudioFormat::Float)
        ->setChannelCount(oboe::ChannelCount::Stereo)
        ->setUsage(oboe::Usage::Media)
        ->setContentType(oboe::ContentType::Music)
        ->setDataCallback(this)
        ->setErrorCallback(this);

    oboe::Result result = builder.openStream(stream_);
    if (result != oboe::Result::OK || !stream_) {
        LOGE("Failed to open Oboe stream: %s", oboe::convertToText(result));
        return false;
    }

    const int32_t sr = stream_->getSampleRate();
    const int32_t burst = stream_->getFramesPerBurst();
    // Set buffer size to 2 bursts for optimal low-latency / glitch-free balance
    stream_->setBufferSizeInFrames(burst * 2);

    sampleRate_.store(sr, std::memory_order_relaxed);
    framesPerBurst_.store(burst, std::memory_order_relaxed);
    bufferSizeFrames_.store(stream_->getBufferSizeInFrames(), std::memory_order_relaxed);
    isAAudio_.store(stream_->getAudioApi() == oboe::AudioApi::AAudio, std::memory_order_relaxed);
    isExclusive_.store(stream_->getSharingMode() == oboe::SharingMode::Exclusive, std::memory_order_relaxed);

    synth_.prepare(static_cast<float>(sr));
    threadInitDone_.store(false, std::memory_order_release);
    smoothedCpuPercent_ = 0.0f;

    result = stream_->requestStart();
    if (result != oboe::Result::OK) {
        LOGE("Failed to start Oboe stream: %s", oboe::convertToText(result));
        stream_->close();
        stream_.reset();
        return false;
    }

    isRunning_.store(true, std::memory_order_release);
    LOGI("Oboe started: %d Hz, burst=%d, buf=%d, api=%s, mode=%s",
         sr, burst, stream_->getBufferSizeInFrames(),
         stream_->getAudioApi() == oboe::AudioApi::AAudio ? "AAudio" : "OpenSLES",
         stream_->getSharingMode() == oboe::SharingMode::Exclusive ? "Exclusive" : "Shared");
    return true;
}

void AudioEngine::stop() noexcept {
    stopExtInput();
    isRunning_.store(false, std::memory_order_release);
    if (stream_) {
        stream_->stop();
        stream_->close();
        stream_.reset();
    }
    adpf_.stopSession();
    threadInitDone_.store(false, std::memory_order_release);
}

bool AudioEngine::startExtInput() noexcept {
    stopExtInput();
    const int32_t sr = sampleRate_.load(std::memory_order_relaxed);
    oboe::AudioStreamBuilder builder;
    builder.setDirection(oboe::Direction::Input)
        ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
        ->setSharingMode(oboe::SharingMode::Exclusive)
        ->setFormat(oboe::AudioFormat::Float)
        ->setChannelCount(oboe::ChannelCount::Mono)
        ->setSampleRate(sr)
        ->setInputPreset(oboe::InputPreset::Unprocessed)
        ->setDataCallback(&extInCallback_);

    oboe::Result result = builder.openStream(inputStream_);
    if (result != oboe::Result::OK || !inputStream_) {
        LOGE("Failed to open Oboe EXT IN stream: %s", oboe::convertToText(result));
        inputStream_.reset();
        return false;
    }

    synth_.clearExtAudio();
    result = inputStream_->requestStart();
    if (result != oboe::Result::OK) {
        LOGE("Failed to start Oboe EXT IN stream: %s", oboe::convertToText(result));
        inputStream_->close();
        inputStream_.reset();
        return false;
    }

    extInRunning_.store(true, std::memory_order_release);
    LOGI("Oboe EXT IN started at %d Hz", inputStream_->getSampleRate());
    return true;
}

void AudioEngine::stopExtInput() noexcept {
    extInRunning_.store(false, std::memory_order_release);
    if (inputStream_) {
        inputStream_->stop();
        inputStream_->close();
        inputStream_.reset();
    }
    synth_.clearExtAudio();
}

AudioInfo AudioEngine::getAudioInfo() const noexcept {
    AudioInfo info;
    info.sampleRate = sampleRate_.load(std::memory_order_relaxed);
    info.framesPerBurst = framesPerBurst_.load(std::memory_order_relaxed);
    info.bufferSizeFrames = bufferSizeFrames_.load(std::memory_order_relaxed);
    info.isAAudio = isAAudio_.load(std::memory_order_relaxed);
    info.isExclusive = isExclusive_.load(std::memory_order_relaxed);
    info.isRunning = isRunning_.load(std::memory_order_acquire);
    return info;
}

oboe::DataCallbackResult AudioEngine::onAudioReady(
    oboe::AudioStream* audioStream,
    void* audioData,
    int32_t numFrames) {
    const auto t0 = std::chrono::steady_clock::now();

    if (!threadInitDone_.load(std::memory_order_acquire)) {
        enableFlushToZero();
        const int32_t sr = audioStream->getSampleRate();
        const int64_t targetNs = (static_cast<int64_t>(numFrames) * 1'000'000'000LL) / std::max(sr, 8000);
        adpf_.startSession(gettid(), targetNs);
        threadInitDone_.store(true, std::memory_order_release);
    }

    auto* out = static_cast<float*>(audioData);
    synth_.renderBlock(out, numFrames);
    recorder_.pushInterleaved(out, numFrames);

    const auto t1 = std::chrono::steady_clock::now();
    const int64_t workNs = std::chrono::duration_cast<std::chrono::nanoseconds>(t1 - t0).count();
    adpf_.reportActualWorkDuration(workNs);

    const int32_t sr = sampleRate_.load(std::memory_order_relaxed);
    const float budgetNs = (static_cast<float>(numFrames) * 1.0e9f) / static_cast<float>(std::max(sr, 8000));
    const float instCpu = (budgetNs > 1.0f) ? (static_cast<float>(workNs) / budgetNs) * 100.0f : 0.0f;
    smoothedCpuPercent_ += 0.08f * (instCpu - smoothedCpuPercent_);

    const auto xruns = audioStream->getXRunCount();
    const int32_t xrunCount = xruns ? xruns.value() : 0;
    synth_.setPerfStats(smoothedCpuPercent_, xrunCount);

    return oboe::DataCallbackResult::Continue;
}

void AudioEngine::onErrorAfterClose(oboe::AudioStream* /*audioStream*/, oboe::Result error) {
    LOGE("Oboe stream error after close: %s. Attempting restart...", oboe::convertToText(error));
    if (error == oboe::Result::ErrorDisconnected) {
        start();
    }
}

} // namespace sub37
