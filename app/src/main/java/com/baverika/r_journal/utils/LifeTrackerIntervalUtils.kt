package com.baverika.r_journal.utils

import com.baverika.r_journal.data.local.entity.LifeTrackerEntry
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class EntryInterval(
    val totalDays: Long,
    val years: Int,
    val months: Int,
    val days: Int
) {
    fun formatDaysFirst(): String {
        if (totalDays == 0L) return "Same day"
        val parts = buildList {
            if (years > 0) add("${years}y")
            if (months > 0) add("${months}m")
            if (days > 0) add("${days}d")
        }
        return if (years == 0 && months == 0) {
            "${totalDays}d"
        } else {
            "${totalDays}d (${parts.joinToString(" ")})"
        }
    }
}

data class EntryComparisonResult(
    val earlierEntry: LifeTrackerEntry,
    val laterEntry: LifeTrackerEntry,
    val interval: EntryInterval,
    val entriesBetweenCount: Int,
    val inBetweenIds: Set<String>
)

data class TrackerIntervalSummary(
    val averageDays: Long?,
    val minDays: Long?,
    val maxDays: Long?,
    val daysSinceLast: Long?
)

object LifeTrackerIntervalUtils {

    fun betweenMillis(
        startMillis: Long,
        endMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): EntryInterval {
        val d1 = Instant.ofEpochMilli(startMillis).atZone(zoneId).toLocalDate()
        val d2 = Instant.ofEpochMilli(endMillis).atZone(zoneId).toLocalDate()
        return betweenDates(d1, d2)
    }

    fun betweenDates(d1: LocalDate, d2: LocalDate): EntryInterval {
        val (start, end) = if (d1.isAfter(d2)) d2 to d1 else d1 to d2
        val totalDays = ChronoUnit.DAYS.between(start, end)
        val period = Period.between(start, end)
        return EntryInterval(
            totalDays = totalDays,
            years = period.years,
            months = period.months,
            days = period.days
        )
    }

    fun sortChronologically(entries: List<LifeTrackerEntry>): List<LifeTrackerEntry> {
        return entries.sortedWith(compareBy<LifeTrackerEntry> { it.dateMillis }.thenBy { it.createdAt })
    }

    fun compareEntries(
        entries: List<LifeTrackerEntry>,
        firstId: String,
        secondId: String,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): EntryComparisonResult? {
        if (firstId == secondId) return null
        val ordered = sortChronologically(entries)
        val idx1 = ordered.indexOfFirst { it.id == firstId }
        val idx2 = ordered.indexOfFirst { it.id == secondId }
        if (idx1 < 0 || idx2 < 0) return null

        val earlierIdx = minOf(idx1, idx2)
        val laterIdx = maxOf(idx1, idx2)
        val earlier = ordered[earlierIdx]
        val later = ordered[laterIdx]

        val betweenList = if (laterIdx - earlierIdx > 1) {
            ordered.subList(earlierIdx + 1, laterIdx)
        } else {
            emptyList()
        }

        return EntryComparisonResult(
            earlierEntry = earlier,
            laterEntry = later,
            interval = betweenMillis(earlier.dateMillis, later.dateMillis, zoneId),
            entriesBetweenCount = betweenList.size,
            inBetweenIds = betweenList.map { it.id }.toSet()
        )
    }

    fun computeSummary(
        entries: List<LifeTrackerEntry>,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): TrackerIntervalSummary {
        if (entries.isEmpty()) {
            return TrackerIntervalSummary(null, null, null, null)
        }

        val ordered = sortChronologically(entries)
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val lastDate = Instant.ofEpochMilli(ordered.last().dateMillis).atZone(zoneId).toLocalDate()
        val daysSinceLast = ChronoUnit.DAYS.between(lastDate, today).coerceAtLeast(0L)

        if (ordered.size < 2) {
            return TrackerIntervalSummary(
                averageDays = null,
                minDays = null,
                maxDays = null,
                daysSinceLast = daysSinceLast
            )
        }

        val gaps = ordered.zipWithNext { a, b ->
            betweenMillis(a.dateMillis, b.dateMillis, zoneId).totalDays
        }

        return TrackerIntervalSummary(
            averageDays = Math.round(gaps.average()),
            minDays = gaps.minOrNull(),
            maxDays = gaps.maxOrNull(),
            daysSinceLast = daysSinceLast
        )
    }
}
