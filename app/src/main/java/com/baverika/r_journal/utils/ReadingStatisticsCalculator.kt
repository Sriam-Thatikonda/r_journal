package com.baverika.r_journal.utils

import com.baverika.r_journal.data.local.entity.BookWithAttempts
import com.baverika.r_journal.data.local.entity.ReadingAttemptEntity
import com.baverika.r_journal.data.local.entity.ReadingStatus
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class ReadingStatistics(
    val selectedYear: Int,
    val availableYears: List<Int>,
    val uniqueBooksCompleted: Int,
    val totalCompletedReads: Int,
    val averageDaysToComplete: Double?,
    val longestDurationDays: Long?,
    val shortestDurationDays: Long?,
    val currentlyReadingCount: Int
)

object ReadingStatisticsCalculator {

    fun calculateDurationDays(startEpochDay: Long, completionEpochDay: Long): Long {
        val start = LocalDate.ofEpochDay(startEpochDay)
        val end = LocalDate.ofEpochDay(completionEpochDay)
        return ChronoUnit.DAYS.between(start, end).coerceAtLeast(0L)
    }

    fun calculate(
        booksWithAttempts: List<BookWithAttempts>,
        selectedYear: Int,
        currentYear: Int = LocalDate.now().year
    ): ReadingStatistics {
        val allAttempts = booksWithAttempts.flatMap { it.attempts }

        val currentlyReadingCount = allAttempts.count { it.status == ReadingStatus.READING }

        val completedAttempts = allAttempts.filter {
            it.status == ReadingStatus.COMPLETED && it.completionDate != null
        }

        val yearsFromData = completedAttempts.mapNotNull { attempt ->
            attempt.completionDate?.let { LocalDate.ofEpochDay(it).year }
        }
        val availableYears = (yearsFromData + currentYear + selectedYear)
            .distinct()
            .sortedDescending()

        val completedInYear = completedAttempts.filter { attempt ->
            val completionEpochDay = attempt.completionDate ?: return@filter false
            LocalDate.ofEpochDay(completionEpochDay).year == selectedYear
        }

        val uniqueBooksCompleted = completedInYear.map { it.bookId }.distinct().size
        val totalCompletedReads = completedInYear.size

        val durations = completedInYear.mapNotNull { attempt: ReadingAttemptEntity ->
            attempt.completionDate?.let { completionEpochDay ->
                calculateDurationDays(attempt.startDate, completionEpochDay)
            }
        }

        val averageDays = if (durations.isNotEmpty()) durations.average() else null
        val longestDays = durations.maxOrNull()
        val shortestDays = durations.minOrNull()

        return ReadingStatistics(
            selectedYear = selectedYear,
            availableYears = availableYears,
            uniqueBooksCompleted = uniqueBooksCompleted,
            totalCompletedReads = totalCompletedReads,
            averageDaysToComplete = averageDays,
            longestDurationDays = longestDays,
            shortestDurationDays = shortestDays,
            currentlyReadingCount = currentlyReadingCount
        )
    }
}
