package com.baverika.r_journal.utils

/**
 * Configurable delay before biometric app lock engages after leaving the foreground.
 */
enum class AppLockTimeout(val durationMs: Long, val label: String) {
    IMMEDIATE(0L, "Immediate"),
    THIRTY_SECONDS(30_000L, "30 seconds"),
    ONE_MINUTE(60_000L, "1 minute"),
    FIVE_MINUTES(300_000L, "5 minutes"),
    ON_APP_RESTART(-1L, "Only on app restart");

    companion object {
        fun fromPersistedName(name: String?): AppLockTimeout =
            entries.firstOrNull { it.name == name } ?: ONE_MINUTE
    }
}

/**
 * Pure policy helpers governing when R-Journal locks across lifecycle transitions.
 */
object AppLockPolicy {

    fun shouldLockOnStop(
        isBiometricEnabled: Boolean,
        isChangingConfigurations: Boolean,
        awaitingExternalLauncher: Boolean,
        timeout: AppLockTimeout
    ): Boolean {
        return !isChangingConfigurations &&
            isBiometricEnabled &&
            !awaitingExternalLauncher &&
            timeout == AppLockTimeout.IMMEDIATE
    }

    fun shouldRecordBackgroundTime(
        isBiometricEnabled: Boolean,
        isChangingConfigurations: Boolean,
        awaitingExternalLauncher: Boolean,
        isAlreadyLocked: Boolean,
        timeout: AppLockTimeout
    ): Boolean {
        return !isChangingConfigurations &&
            isBiometricEnabled &&
            !awaitingExternalLauncher &&
            !isAlreadyLocked &&
            timeout.durationMs > 0L
    }

    fun shouldLockOnResume(
        isBiometricEnabled: Boolean,
        timeout: AppLockTimeout,
        backgroundedAtElapsedMs: Long?,
        nowElapsedMs: Long
    ): Boolean {
        if (!isBiometricEnabled || timeout.durationMs <= 0L || backgroundedAtElapsedMs == null) {
            return false
        }
        return (nowElapsedMs - backgroundedAtElapsedMs) >= timeout.durationMs
    }
}
