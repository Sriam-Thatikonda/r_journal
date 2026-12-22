package com.baverika.r_journal

import com.baverika.r_journal.assistant.AssistantIntent
import com.baverika.r_journal.assistant.RuleBasedAssistantParser
import com.baverika.r_journal.assistant.SpeechAvailability
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AssistantParserTest {

    private val parser = RuleBasedAssistantParser()
    private val today = LocalDate.of(2026, 12, 22)

    @Test
    fun `english create task command`() {
        val intent = parser.parse("Create task buy groceries tomorrow", today)
        assertTrue(intent is AssistantIntent.CreateTask)
        val task = intent as AssistantIntent.CreateTask
        assertEquals("Buy groceries", task.title)
        assertEquals(today.plusDays(1), task.dueDate)
    }

    @Test
    fun `english complete habit command`() {
        val intent = parser.parse("Mark morning run as completed", today)
        assertTrue(intent is AssistantIntent.CompleteHabit)
        val habit = intent as AssistantIntent.CompleteHabit
        assertEquals("morning run", habit.habitQuery)
        assertEquals(today, habit.date)
    }

    @Test
    fun `telugu unicode complete habit command`() {
        val intent = parser.parse("ఈరోజు వాకింగ్ చేశాను", today)
        assertTrue(intent is AssistantIntent.CompleteHabit)
        val habit = intent as AssistantIntent.CompleteHabit
        assertEquals("వాకింగ్", habit.habitQuery)
        assertEquals(today, habit.date)
    }

    @Test
    fun `telugu transliteration complete habit command`() {
        val intent = parser.parse("Ivala reading chesanu", today)
        assertTrue(intent is AssistantIntent.CompleteHabit)
        val habit = intent as AssistantIntent.CompleteHabit
        assertEquals("reading", habit.habitQuery)
        assertEquals(today, habit.date)
    }

    @Test
    fun `telugu transliteration create task command`() {
        val intent = parser.parse("Repu gym ki vellali", today)
        assertTrue(intent is AssistantIntent.CreateTask)
        val task = intent as AssistantIntent.CreateTask
        assertTrue(task.title.contains("gym", ignoreCase = true))
        assertEquals(today.plusDays(1), task.dueDate)
    }

    @Test
    fun `mixed language complete habit command`() {
        val intent = parser.parse("Meditation complete chesa", today)
        assertTrue(intent is AssistantIntent.CompleteHabit)
        val habit = intent as AssistantIntent.CompleteHabit
        assertEquals("Meditation", habit.habitQuery)
        assertEquals(today, habit.date)
    }

    @Test
    fun `date extraction for yesterday in english and telugu`() {
        val en = parser.parse("Mark yoga completed yesterday", today) as AssistantIntent.CompleteHabit
        assertEquals(today.minusDays(1), en.date)

        val te = parser.parse("Ninna yoga chesanu", today) as AssistantIntent.CompleteHabit
        assertEquals(today.minusDays(1), te.date)
    }

    @Test
    fun `unknown command returns Unknown with clear reason`() {
        val intent = parser.parse("hello how are you", today)
        assertTrue(intent is AssistantIntent.Unknown)
        assertTrue((intent as AssistantIntent.Unknown).reason.isNotBlank())
    }

    @Test
    fun `offline speech unavailable state carries clear explanation`() {
        val unavailable = SpeechAvailability.Unavailable(
            "On-device offline speech recognition is not available on this device. Text input is always available."
        )
        assertTrue(unavailable.reason.contains("Text input is always available"))
    }
}
