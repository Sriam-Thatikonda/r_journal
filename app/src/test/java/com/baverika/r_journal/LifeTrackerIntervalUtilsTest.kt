package com.baverika.r_journal

import com.baverika.r_journal.data.local.entity.LifeTrackerEntry
import com.baverika.r_journal.utils.LifeTrackerIntervalUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class LifeTrackerIntervalUtilsTest {

    private val zone = ZoneId.of("UTC")

    private fun millisOn(year: Int, month: Int, day: Int): Long {
        return LocalDate.of(year, month, day).atStartOfDay(zone).toInstant().toEpochMilli()
    }

    @Test
    fun formatDaysFirst_formatsSameDayDaysMonthsAndYearsAccurately() {
        val sameDay = LifeTrackerIntervalUtils.betweenDates(
            LocalDate.of(2026, 3, 1),
            LocalDate.of(2026, 3, 1)
        )
        assertEquals(0L, sameDay.totalDays)
        assertEquals("Same day", sameDay.formatDaysFirst())

        val tenDays = LifeTrackerIntervalUtils.betweenDates(
            LocalDate.of(2026, 3, 1),
            LocalDate.of(2026, 3, 11)
        )
        assertEquals(10L, tenDays.totalDays)
        assertEquals("10d", tenDays.formatDaysFirst())

        val fortySixDays = LifeTrackerIntervalUtils.betweenDates(
            LocalDate.of(2026, 3, 1),
            LocalDate.of(2026, 4, 16)
        )
        assertEquals(46L, fortySixDays.totalDays)
        assertEquals("46d (1m 15d)", fortySixDays.formatDaysFirst())

        val overYear = LifeTrackerIntervalUtils.betweenDates(
            LocalDate.of(2025, 1, 1),
            LocalDate.of(2026, 2, 6)
        )
        assertEquals(401L, overYear.totalDays)
        assertEquals("401d (1y 1m 5d)", overYear.formatDaysFirst())
    }

    @Test
    fun compareEntries_ordersEndpointsAndCountsEntriesInBetweenRegardlessOfPickOrder() {
        val e1 = LifeTrackerEntry(id = "e1", trackerId = "t1", dateMillis = millisOn(2026, 1, 1), note = "One")
        val e2 = LifeTrackerEntry(id = "e2", trackerId = "t1", dateMillis = millisOn(2026, 1, 15), note = "Two")
        val e3 = LifeTrackerEntry(id = "e3", trackerId = "t1", dateMillis = millisOn(2026, 2, 1), note = "Three")
        val e4 = LifeTrackerEntry(id = "e4", trackerId = "t1", dateMillis = millisOn(2026, 3, 1), note = "Four")

        // Pick later entry first, earlier entry second
        val comparison = LifeTrackerIntervalUtils.compareEntries(
            entries = listOf(e4, e2, e1, e3),
            firstId = "e4",
            secondId = "e1",
            zoneId = zone
        )

        assertNotNull(comparison)
        comparison!!
        assertEquals("e1", comparison.earlierEntry.id)
        assertEquals("e4", comparison.laterEntry.id)
        assertEquals(59L, comparison.interval.totalDays)
        assertEquals("59d (2m)", comparison.interval.formatDaysFirst())
        assertEquals(2, comparison.entriesBetweenCount)
        assertEquals(setOf("e2", "e3"), comparison.inBetweenIds)

        // Adjacent entries should have 0 entries in between
        val adjacent = LifeTrackerIntervalUtils.compareEntries(
            entries = listOf(e1, e2, e3, e4),
            firstId = "e1",
            secondId = "e2",
            zoneId = zone
        )
        assertNotNull(adjacent)
        assertEquals(0, adjacent!!.entriesBetweenCount)
        assertEquals(14L, adjacent.interval.totalDays)

        // Same ID returns null
        assertNull(LifeTrackerIntervalUtils.compareEntries(listOf(e1, e2), "e1", "e1", zone))
    }

    @Test
    fun computeSummary_calculatesAverageMinMaxAndDaysSinceLast() {
        val e1 = LifeTrackerEntry(id = "e1", trackerId = "t1", dateMillis = millisOn(2026, 1, 1), note = "")
        val e2 = LifeTrackerEntry(id = "e2", trackerId = "t1", dateMillis = millisOn(2026, 1, 11), note = "") // +10d
        val e3 = LifeTrackerEntry(id = "e3", trackerId = "t1", dateMillis = millisOn(2026, 1, 31), note = "") // +20d

        val now = millisOn(2026, 2, 5) // +5d since e3
        val summary = LifeTrackerIntervalUtils.computeSummary(listOf(e1, e2, e3), nowMillis = now, zoneId = zone)

        assertEquals(15L, summary.averageDays)
        assertEquals(10L, summary.minDays)
        assertEquals(20L, summary.maxDays)
        assertEquals(5L, summary.daysSinceLast)
    }
}
