package com.baverika.r_journal

import com.baverika.r_journal.data.model.MilestoneStats
import com.baverika.r_journal.ui.components.calculateJournalProgress
import com.baverika.r_journal.ui.components.parsePeakWritingDay
import com.baverika.r_journal.ui.components.parseTopMood
import com.baverika.r_journal.ui.components.resolveMilestonePersona
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class MilestoneCardFormattingTest {

    @Test
    fun parsePeakWritingDay_splitsDateAndWordCountBadge() {
        val result = parsePeakWritingDay("Jun 15, 2026 (420 words)")

        assertEquals("Jun 15, 2026", result.headline)
        assertEquals("420 words", result.wordBadge)
    }

    @Test
    fun parsePeakWritingDay_handlesEmptyAndFallbackStrings() {
        assertEquals("No entries yet", parsePeakWritingDay("No entries yet").headline)
        assertNull(parsePeakWritingDay("No entries yet").wordBadge)

        assertEquals("No active writing day", parsePeakWritingDay("No active writing day").headline)
        assertNull(parsePeakWritingDay("No active writing day").wordBadge)

        assertEquals("No entries yet", parsePeakWritingDay("   ").headline)
        assertNull(parsePeakWritingDay("   ").wordBadge)
    }

    @Test
    fun parseTopMood_resolvesMoodDefinitionAndPercentage() {
        val result = parseTopMood("Happy (66% of logs)")

        assertEquals("Happy", result.label)
        assertEquals("66% of logs", result.detail)
        assertNotNull(result.mood)
        assertEquals("happy", result.mood?.id)
        assertEquals("😊", result.mood?.emoji)
    }

    @Test
    fun parseTopMood_handlesUnloggedMoodGracefully() {
        val result = parseTopMood("No mood logged")

        assertEquals("No mood logged", result.label)
        assertNull(result.detail)
        assertNull(result.mood)
    }

    @Test
    fun calculateJournalProgress_clampsAndHandlesEdgeCases() {
        val mid = calculateJournalProgress(daysJournaled = 183, daysInPeriod = 365)
        assertEquals(183f / 365f, mid.fraction, 0.0001f)
        assertEquals(50, mid.percent)

        val leapFull = calculateJournalProgress(daysJournaled = 366, daysInPeriod = 366)
        assertEquals(1f, leapFull.fraction, 0.0001f)
        assertEquals(100, leapFull.percent)

        val overMax = calculateJournalProgress(daysJournaled = 400, daysInPeriod = 365)
        assertEquals(1f, overMax.fraction, 0.0001f)
        assertEquals(100, overMax.percent)

        val zeroDays = calculateJournalProgress(daysJournaled = 0, daysInPeriod = 0)
        assertEquals(0f, zeroDays.fraction, 0.0001f)
        assertEquals(0, zeroDays.percent)
    }

    @Test
    fun resolveMilestonePersona_classifiesProfilesAccurately() {
        val empty = resolveMilestonePersona(MilestoneStats(totalWordsWritten = 0, totalDaysJournaled = 0))
        assertEquals("Fresh Chapter", empty.title)

        val storyteller = resolveMilestonePersona(MilestoneStats(totalWordsWritten = 30_000, totalDaysJournaled = 60))
        assertEquals("Storyteller", storyteller.title)

        val anchor = resolveMilestonePersona(
            MilestoneStats(totalWordsWritten = 5_000, totalDaysJournaled = 180, totalDaysInPeriod = 365, longestStreakDays = 25)
        )
        assertEquals("Daily Anchor", anchor.title)

        val keeper = resolveMilestonePersona(
            MilestoneStats(totalWordsWritten = 1_200, totalDaysJournaled = 10, totalImagesAttached = 15, totalAudioNotesRecorded = 8)
        )
        assertEquals("Memory Keeper", keeper.title)
    }
}
