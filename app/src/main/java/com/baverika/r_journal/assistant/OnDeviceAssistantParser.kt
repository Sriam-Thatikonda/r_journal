package com.baverika.r_journal.assistant

import java.time.LocalDate
import java.util.Locale

sealed class AssistantIntent {
    data class CreateTask(
        val title: String,
        val dueDate: LocalDate?,
        val confidence: Float
    ) : AssistantIntent()

    data class CompleteHabit(
        val habitQuery: String,
        val date: LocalDate,
        val confidence: Float
    ) : AssistantIntent()

    data class Unknown(
        val rawText: String,
        val reason: String
    ) : AssistantIntent()
}

interface OnDeviceAssistantParser {
    fun parse(input: String, today: LocalDate = LocalDate.now()): AssistantIntent
}

/**
 * Pure-Kotlin bilingual NLU parser supporting:
 * - English
 * - Telugu Unicode script
 * - Telugu transliteration (Tenglish)
 * - Mixed Telugu-English sentences
 */
class RuleBasedAssistantParser : OnDeviceAssistantParser {

    private val todayKeywords = setOf(
        "today", "ivala", "ivaala", "eroju", "eeroju", "ఈరోజు", "ఇవాళ", "నేడు"
    )
    private val tomorrowKeywords = setOf(
        "tomorrow", "tmrw", "repu", "రేపు"
    )
    private val yesterdayKeywords = setOf(
        "yesterday", "ninna", "నిన్న"
    )

    private val completeKeywords = listOf(
        "mark", "complete", "completed", "done", "finished", "finish", "checked",
        "chesanu", "chesa", "chesanu.", "ayindi", "ayyindi", "complete chesa", "complete chesanu",
        "పూర్తయింది", "పూర్తి", "చేశాను", "చేసాను", "ముగించాను"
    )

    private val taskKeywords = listOf(
        "create task", "add task", "new task", "remind me to", "remind me", "todo", "to-do", "task",
        "vellali", "cheyali", "rayali", "konali", "chadavali",
        "టాస్క్", "చేయాలి", "వెళ్ళాలి", "కొనాలి", "చదవాలి", "గుర్తుచేయి"
    )

    private val fillerWords = setOf(
        "a", "an", "the", "to", "for", "my", "as", "is", "ki", "ni", "lo", "ku",
        "create", "add", "new", "task", "remind", "me", "todo", "to-do",
        "mark", "complete", "completed", "done", "finished", "finish", "habit",
        "chesanu", "chesa", "ayindi", "ayyindi", "cheyali",
        "టాస్క్", "పూర్తయింది", "పూర్తి", "చేశాను", "చేసాను", "అలవాటు"
    )

    override fun parse(input: String, today: LocalDate): AssistantIntent {
        val raw = input.trim()
        if (raw.isEmpty()) {
            return AssistantIntent.Unknown(raw, "Command is empty.")
        }

        val normalized = raw.lowercase(Locale.getDefault())
        val extractedDate = extractDate(normalized, today)

        val hasCompleteSignal = completeKeywords.any { containsKeyword(normalized, it) }
        val hasTaskSignal = taskKeywords.any { containsKeyword(normalized, it) }

        return when {
            hasCompleteSignal && !hasTaskSignal -> {
                val query = extractSubject(raw, extractedDate.matchedTokens)
                if (query.isBlank()) {
                    AssistantIntent.Unknown(raw, "Could not identify which habit to mark as completed.")
                } else {
                    AssistantIntent.CompleteHabit(
                        habitQuery = query,
                        date = extractedDate.date ?: today,
                        confidence = 0.85f
                    )
                }
            }

            hasTaskSignal -> {
                val title = extractSubject(raw, extractedDate.matchedTokens)
                if (title.isBlank()) {
                    AssistantIntent.Unknown(raw, "Could not extract a task title.")
                } else {
                    AssistantIntent.CreateTask(
                        title = title.replaceFirstChar { it.uppercase() },
                        dueDate = extractedDate.date,
                        confidence = 0.85f
                    )
                }
            }

            else -> {
                AssistantIntent.Unknown(
                    rawText = raw,
                    reason = "Command not understood. Try 'Create task ...' or 'Mark <habit> completed'."
                )
            }
        }
    }

    private data class DateExtraction(
        val date: LocalDate?,
        val matchedTokens: Set<String>
    )

    private fun extractDate(normalized: String, today: LocalDate): DateExtraction {
        val tokens = normalized.split(Regex("\\s+"))
        val matched = mutableSetOf<String>()
        var date: LocalDate? = null

        for (token in tokens) {
            val clean = token.trim(',', '.', '!', '?')
            when {
                clean in todayKeywords -> {
                    date = today
                    matched.add(clean)
                }
                clean in tomorrowKeywords -> {
                    date = today.plusDays(1)
                    matched.add(clean)
                }
                clean in yesterdayKeywords -> {
                    date = today.minusDays(1)
                    matched.add(clean)
                }
            }
        }
        return DateExtraction(date, matched)
    }

    private fun extractSubject(raw: String, dateTokens: Set<String>): String {
        val words = raw.trim().split(Regex("\\s+"))
        val kept = words.filter { word ->
            val clean = word.lowercase(Locale.getDefault()).trim(',', '.', '!', '?')
            clean.isNotEmpty() && clean !in fillerWords && clean !in dateTokens
        }
        return kept.joinToString(" ").trim()
    }

    private fun containsKeyword(text: String, keyword: String): Boolean {
        return text.contains(keyword)
    }
}
