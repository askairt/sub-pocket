#include "AdpfHelper.h"

#include <dlfcn.h>

namespace sub37 {

AdpfHelper::AdpfHelper() noexcept {
    libHandle_ = dlopen("libandroid.so", RTLD_NOW);
    if (!libHandle_) return;

    getInstanceFn_ = reinterpret_cast<ManagerGetInstanceFn>(
        dlsym(libHandle_, "APerformanceHint_getManager"));
    createSessionFn_ = reinterpret_cast<ManagerCreateSessionFn>(
        dlsym(libHandle_, "APerformanceHint_createSession"));
    reportDurationFn_ = reinterpret_cast<SessionReportDurationFn>(
        dlsym(libHandle_, "APerformanceHint_reportActualWorkDuration"));
    closeSessionFn_ = reinterpret_cast<SessionCloseFn>(
        dlsym(libHandle_, "APerformanceHint_closeSession"));

    if (getInstanceFn_ && createSessionFn_ && reportDurationFn_ && closeSessionFn_) {
        manager_ = getInstanceFn_();
    }
}

AdpfHelper::~AdpfHelper() noexcept {
    stopSession();
    if (libHandle_) {
        dlclose(libHandle_);
        libHandle_ = nullptr;
    }
}

void AdpfHelper::startSession(pid_t audioThreadTid, int64_t targetDurationNanos) noexcept {
    stopSession();
    if (!manager_ || !createSessionFn_ || targetDurationNanos <= 0) return;
    int32_t tids[1] = {static_cast<int32_t>(audioThreadTid)};
    session_ = createSessionFn_(manager_, tids, 1, targetDurationNanos);
}

void AdpfHelper::reportActualWorkDuration(int64_t actualDurationNanos) noexcept {
    if (session_ && reportDurationFn_ && actualDurationNanos > 0) {
        reportDurationFn_(session_, actualDurationNanos);
    }
}

void AdpfHelper::stopSession() noexcept {
    if (session_ && closeSessionFn_) {
        closeSessionFn_(session_);
        session_ = nullptr;
    }
}

} // namespace sub37
