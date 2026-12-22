package com.baverika.r_journal.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.baverika.r_journal.assistant.SpeechEngine
import com.baverika.r_journal.repository.JournalRepository
import com.baverika.r_journal.repository.TaskRepository

class AssistantViewModelFactory(
    private val taskRepository: TaskRepository,
    private val journalRepository: JournalRepository,
    private val speechEngine: SpeechEngine
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AssistantViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return AssistantViewModel(taskRepository, journalRepository, speechEngine) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
