package com.baverika.r_journal.data.model

import java.time.LocalDate

data class MoodSlice(
    val moodId: String,
    val label: String,
    val count: Int,
    val percent: Int
)

data class MilestoneStats(
    val year: Int = LocalDate.now().year,
    val totalWordsWritten: Int = 0,
    val mostActiveDay: String = "No entries yet",
    val totalTasksCompleted: Int = 0,
    val topMood: String = "None yet",
    val totalDaysJournaled: Int = 0,
    val totalDaysInPeriod: Int = 365,
    val totalImagesAttached: Int = 0,
    val totalAudioNotesRecorded: Int = 0,
    val longestStreakDays: Int = 0,
    val monthlyWordCounts: List<Int> = List(12) { 0 },
    val moodBreakdown: List<MoodSlice> = emptyList()
)
