package com.baverika.r_journal

import com.baverika.r_journal.utils.AppLockPolicy
import com.baverika.r_journal.utils.AppLockTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockPolicyTest {

    @Test
    fun appLockTimeout_fromPersistedNameFallsBackToOneMinute() {
        assertEquals(AppLockTimeout.IMMEDIATE, AppLockTimeout.fromPersistedName("IMMEDIATE"))
        assertEquals(AppLockTimeout.THIRTY_SECONDS, AppLockTimeout.fromPersistedName("THIRTY_SECONDS"))
        assertEquals(AppLockTimeout.ONE_MINUTE, AppLockTimeout.fromPersistedName("ONE_MINUTE"))
        assertEquals(AppLockTimeout.FIVE_MINUTES, AppLockTimeout.fromPersistedName("FIVE_MINUTES"))
        assertEquals(AppLockTimeout.ON_APP_RESTART, AppLockTimeout.fromPersistedName("ON_APP_RESTART"))
        assertEquals(AppLockTimeout.ONE_MINUTE, AppLockTimeout.fromPersistedName("UNKNOWN"))
        assertEquals(AppLockTimeout.ONE_MINUTE, AppLockTimeout.fromPersistedName(null))
    }

    @Test
    fun shouldLockOnStop_onlyLocksImmediatelyWhenBiometricEnabledAndNotExternalOrConfigChange() {
        assertTrue(
            AppLockPolicy.shouldLockOnStop(
                isBiometricEnabled = true,
                isChangingConfigurations = false,
                awaitingExternalLauncher = false,
                timeout = AppLockTimeout.IMMEDIATE
            )
        )
        assertFalse(
            AppLockPolicy.shouldLockOnStop(
                isBiometricEnabled = true,
                isChangingConfigurations = true,
                awaitingExternalLauncher = false,
                timeout = AppLockTimeout.IMMEDIATE
            )
        )
        assertFalse(
            AppLockPolicy.shouldLockOnStop(
                isBiometricEnabled = true,
                isChangingConfigurations = false,
                awaitingExternalLauncher = true,
                timeout = AppLockTimeout.IMMEDIATE
            )
        )
        assertFalse(
            AppLockPolicy.shouldLockOnStop(
                isBiometricEnabled = false,
                isChangingConfigurations = false,
                awaitingExternalLauncher = false,
                timeout = AppLockTimeout.IMMEDIATE
            )
        )
        assertFalse(
            AppLockPolicy.shouldLockOnStop(
                isBiometricEnabled = true,
                isChangingConfigurations = false,
                awaitingExternalLauncher = false,
                timeout = AppLockTimeout.ONE_MINUTE
            )
        )
        assertFalse(
            AppLockPolicy.shouldLockOnStop(
                isBiometricEnabled = true,
                isChangingConfigurations = false,
                awaitingExternalLauncher = false,
                timeout = AppLockTimeout.ON_APP_RESTART
            )
        )
    }

    @Test
    fun shouldRecordBackgroundTime_onlyForPositiveTimedTimeoutsWhenUnlocked() {
        assertTrue(
            AppLockPolicy.shouldRecordBackgroundTime(
                isBiometricEnabled = true,
                isChangingConfigurations = false,
                awaitingExternalLauncher = false,
                isAlreadyLocked = false,
                timeout = AppLockTimeout.ONE_MINUTE
            )
        )
        assertFalse(
            AppLockPolicy.shouldRecordBackgroundTime(
                isBiometricEnabled = true,
                isChangingConfigurations = false,
                awaitingExternalLauncher = false,
                isAlreadyLocked = true,
                timeout = AppLockTimeout.ONE_MINUTE
            )
        )
        assertFalse(
            AppLockPolicy.shouldRecordBackgroundTime(
                isBiometricEnabled = true,
                isChangingConfigurations = false,
                awaitingExternalLauncher = false,
                isAlreadyLocked = false,
                timeout = AppLockTimeout.IMMEDIATE
            )
        )
        assertFalse(
            AppLockPolicy.shouldRecordBackgroundTime(
                isBiometricEnabled = true,
                isChangingConfigurations = false,
                awaitingExternalLauncher = false,
                isAlreadyLocked = false,
                timeout = AppLockTimeout.ON_APP_RESTART
            )
        )
    }

    @Test
    fun shouldLockOnResume_respectsElapsedThresholdAndDisableStates() {
        val backgroundedAt = 10_000L

        assertFalse(
            AppLockPolicy.shouldLockOnResume(
                isBiometricEnabled = true,
                timeout = AppLockTimeout.THIRTY_SECONDS,
                backgroundedAtElapsedMs = backgroundedAt,
                nowElapsedMs = 39_999L
            )
        )
        assertTrue(
            AppLockPolicy.shouldLockOnResume(
                isBiometricEnabled = true,
                timeout = AppLockTimeout.THIRTY_SECONDS,
                backgroundedAtElapsedMs = backgroundedAt,
                nowElapsedMs = 40_000L
            )
        )
        assertFalse(
            AppLockPolicy.shouldLockOnResume(
                isBiometricEnabled = true,
                timeout = AppLockTimeout.ON_APP_RESTART,
                backgroundedAtElapsedMs = backgroundedAt,
                nowElapsedMs = 1_000_000L
            )
        )
        assertFalse(
            AppLockPolicy.shouldLockOnResume(
                isBiometricEnabled = false,
                timeout = AppLockTimeout.ONE_MINUTE,
                backgroundedAtElapsedMs = backgroundedAt,
                nowElapsedMs = 1_000_000L
            )
        )
        assertFalse(
            AppLockPolicy.shouldLockOnResume(
                isBiometricEnabled = true,
                timeout = AppLockTimeout.ONE_MINUTE,
                backgroundedAtElapsedMs = null,
                nowElapsedMs = 1_000_000L
            )
        )
    }
}
