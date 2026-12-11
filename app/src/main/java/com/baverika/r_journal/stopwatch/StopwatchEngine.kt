package com.baverika.r_journal.stopwatch

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import com.baverika.r_journal.data.local.entity.StopwatchActiveState
import com.baverika.r_journal.data.local.entity.StopwatchActivityType
import com.baverika.r_journal.data.local.entity.StopwatchSession
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

data class ActivityDashboardSummary(
    val activityType: StopwatchActivityType,
    val allTimeMillis: Long,
    val currentMonthMillis: Long
)

data class HistoryActivityStats(
    val activityType: StopwatchActivityType,
    val totalDurationMillis: Long,
    val highestSessionMillis: Long,
    val sessionCount: Int
)

data class ActivityMilestoneProgress(
    val activityType: StopwatchActivityType,
    val accumulatedMillis: Long,
    val targetMillis: Long
) {
    val hasTarget: Boolean get() = targetMillis > 0L
    val isCompleted: Boolean get() = hasTarget && accumulatedMillis >= targetMillis
    val progressFraction: Float
        get() = if (!hasTarget) 0f else (accumulatedMillis.toDouble() / targetMillis.toDouble()).toFloat().coerceIn(0f, 1f)
}

class StopwatchEngine(
    private val elapsedRealtimeProvider: () -> Long = { SystemClock.elapsedRealtime() },
    private val wallClockProvider: () -> Long = { System.currentTimeMillis() },
    private val bootCountProvider: () -> Int = { -1 }
) {
    fun nowElapsedRealtime(): Long = elapsedRealtimeProvider()
    fun nowWallClock(): Long = wallClockProvider()
    fun currentBootCount(): Int = bootCountProvider()

    fun calculateElapsedMillis(
        state: StopwatchActiveState?,
        nowElapsed: Long = elapsedRealtimeProvider()
    ): Long {
        if (state == null) return 0L
        return if (state.isRunning) {
            val delta = (nowElapsed - state.lastStartElapsedRealtimeMillis).coerceAtLeast(0L)
            (state.accumulatedMillis + delta).coerceAtLeast(0L)
        } else {
            state.accumulatedMillis.coerceAtLeast(0L)
        }
    }

    fun calculateLapSplit(
        totalElapsedMillis: Long,
        previousTotalElapsedMillis: Long
    ): Long {
        return (totalElapsedMillis - previousTotalElapsedMillis).coerceAtLeast(0L)
    }

    fun hasDeviceRebooted(
        state: StopwatchActiveState,
        currentBootCount: Int = bootCountProvider(),
        currentElapsedRealtime: Long = elapsedRealtimeProvider()
    ): Boolean {
        if (state.bootCount >= 0 && currentBootCount >= 0 && currentBootCount != state.bootCount) {
            return true
        }
        if (state.isRunning && currentElapsedRealtime < state.lastStartElapsedRealtimeMillis) {
            return true
        }
        return false
    }

    /**
     * Safely pauses a session after a device reboot using the last persisted checkpoint
     * rather than an invalidated monotonic timestamp.
     */
    fun recoverStateAfterReboot(
        state: StopwatchActiveState,
        currentBootCount: Int = bootCountProvider()
    ): StopwatchActiveState {
        val checkpointDelta = if (state.isRunning && state.lastStartWallClockMillis > 0L) {
            (state.lastCheckpointWallClockMillis - state.lastStartWallClockMillis).coerceAtLeast(0L)
        } else {
            0L
        }
        val recoveredAccumulated = (state.accumulatedMillis + checkpointDelta).coerceAtLeast(0L)
        return state.copy(
            isRunning = false,
            accumulatedMillis = recoveredAccumulated,
            lastStartElapsedRealtimeMillis = 0L,
            lastStartWallClockMillis = 0L,
            bootCount = currentBootCount
        )
    }

    companion object {
        val IST_ZONE: ZoneId = ZoneId.of("Asia/Kolkata")
        private val IST_DATE_FORMATTER: DateTimeFormatter =
            DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH).withZone(IST_ZONE)
        private val IST_TIME_FORMATTER: DateTimeFormatter =
            DateTimeFormatter.ofPattern("HH:mm 'IST'", Locale.ENGLISH).withZone(IST_ZONE)

        fun readBootCount(context: Context): Int {
            return try {
                Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
            } catch (_: Exception) {
                -1
            }
        }

        /**
         * Formats elapsed duration as HH:MM:SS.hh (with hundredths of a second).
         */
        fun formatStopwatchTime(millis: Long): String {
            val safe = millis.coerceAtLeast(0L)
            val totalSeconds = safe / 1000L
            val hundredths = (safe % 1000L) / 10L
            val seconds = totalSeconds % 60L
            val minutes = (totalSeconds / 60L) % 60L
            val hours = totalSeconds / 3600L
            return String.format(Locale.US, "%02d:%02d:%02d.%02d", hours, minutes, seconds, hundredths)
        }

        /**
         * Formats accumulated durations cleanly for summaries and milestones.
         */
        fun formatDurationHuman(millis: Long): String {
            val safe = millis.coerceAtLeast(0L)
            if (safe == 0L) return "0s"
            val totalSeconds = safe / 1000L
            val hours = totalSeconds / 3600L
            val minutes = (totalSeconds % 3600L) / 60L
            val seconds = totalSeconds % 60L
            return buildString {
                if (hours > 0L) append("${hours}h ")
                if (minutes > 0L || hours > 0L) append("${minutes}m ")
                append("${seconds}s")
            }.trim()
        }

        fun formatIstDate(utcMillis: Long): String {
            return IST_DATE_FORMATTER.format(Instant.ofEpochMilli(utcMillis))
        }

        fun formatIstTime(utcMillis: Long): String {
            return IST_TIME_FORMATTER.format(Instant.ofEpochMilli(utcMillis))
        }

        fun currentMonthStartUtcMillis(nowUtcMillis: Long = System.currentTimeMillis()): Long {
            val nowIst = Instant.ofEpochMilli(nowUtcMillis).atZone(IST_ZONE)
            return ZonedDateTime.of(
                nowIst.year,
                nowIst.monthValue,
                1,
                0,
                0,
                0,
                0,
                IST_ZONE
            ).toInstant().toEpochMilli()
        }

        fun currentWeekStartUtcMillis(nowUtcMillis: Long = System.currentTimeMillis()): Long {
            val nowIst = Instant.ofEpochMilli(nowUtcMillis).atZone(IST_ZONE)
            return nowIst
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                .toLocalDate()
                .atStartOfDay(IST_ZONE)
                .toInstant()
                .toEpochMilli()
        }

        fun computeDashboardSummary(
            completedSessions: List<StopwatchSession>,
            activityType: StopwatchActivityType,
            nowUtcMillis: Long = System.currentTimeMillis()
        ): ActivityDashboardSummary {
            val monthStart = currentMonthStartUtcMillis(nowUtcMillis)
            val matching = completedSessions.filter { it.activityType == activityType }
            val allTime = matching.sumOf { it.durationMillis.coerceAtLeast(0L) }
            val monthTotal = matching
                .filter { it.startedAt >= monthStart }
                .sumOf { it.durationMillis.coerceAtLeast(0L) }
            return ActivityDashboardSummary(
                activityType = activityType,
                allTimeMillis = allTime,
                currentMonthMillis = monthTotal
            )
        }

        fun computeHistoryStats(
            completedSessions: List<StopwatchSession>,
            activityType: StopwatchActivityType
        ): HistoryActivityStats {
            val matching = completedSessions.filter { it.activityType == activityType }
            val total = matching.sumOf { it.durationMillis.coerceAtLeast(0L) }
            val highest = matching.maxOfOrNull { it.durationMillis.coerceAtLeast(0L) } ?: 0L
            return HistoryActivityStats(
                activityType = activityType,
                totalDurationMillis = total,
                highestSessionMillis = highest,
                sessionCount = matching.size
            )
        }

        fun computeMilestoneProgress(
            completedSessions: List<StopwatchSession>,
            activityType: StopwatchActivityType,
            targetMillis: Long
        ): ActivityMilestoneProgress {
            val accumulated = completedSessions
                .filter { it.activityType == activityType }
                .sumOf { it.durationMillis.coerceAtLeast(0L) }
            return ActivityMilestoneProgress(
                activityType = activityType,
                accumulatedMillis = accumulated,
                targetMillis = targetMillis.coerceAtLeast(0L)
            )
        }
    }
}
