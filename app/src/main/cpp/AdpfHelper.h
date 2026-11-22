#pragma once

#include <cstdint>
#include <sys/types.h>

namespace sub37 {

// Dynamic wrapper for Android ADPF (APerformanceHintManager, API 31+).
// Safely no-ops on API 29-30 without requiring compile-time API 31 linkage.
class AdpfHelper {
public:
    AdpfHelper() noexcept;
    ~AdpfHelper() noexcept;

    void startSession(pid_t audioThreadTid, int64_t targetDurationNanos) noexcept;
    void reportActualWorkDuration(int64_t actualDurationNanos) noexcept;
    void stopSession() noexcept;

    bool isActive() const noexcept { return session_ != nullptr; }

private:
    using ManagerGetInstanceFn = void* (*)();
    using ManagerCreateSessionFn = void* (*)(void*, const int32_t*, size_t, int64_t);
    using SessionReportDurationFn = int (*)(void*, int64_t);
    using SessionCloseFn = void (*)(void*);

    void* libHandle_ = nullptr;
    void* manager_ = nullptr;
    void* session_ = nullptr;

    ManagerGetInstanceFn getInstanceFn_ = nullptr;
    ManagerCreateSessionFn createSessionFn_ = nullptr;
    SessionReportDurationFn reportDurationFn_ = nullptr;
    SessionCloseFn closeSessionFn_ = nullptr;
};

} // namespace sub37
