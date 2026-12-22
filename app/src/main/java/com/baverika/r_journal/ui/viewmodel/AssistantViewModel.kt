package com.baverika.r_journal.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.baverika.r_journal.assistant.AssistantIntent
import com.baverika.r_journal.assistant.OnDeviceAssistantParser
import com.baverika.r_journal.assistant.RuleBasedAssistantParser
import com.baverika.r_journal.assistant.SpeechAvailability
import com.baverika.r_journal.assistant.SpeechEngine
import com.baverika.r_journal.data.local.entity.Habit
import com.baverika.r_journal.data.local.entity.Task
import com.baverika.r_journal.repository.JournalRepository
import com.baverika.r_journal.repository.TaskRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

sealed class AssistantUiState {
    data object Idle : AssistantUiState()
    data class Success(val message: String, val canUndo: Boolean = true) : AssistantUiState()
    data class Error(val message: String) : AssistantUiState()
    data class DisambiguateHabit(
        val query: String,
        val date: LocalDate,
        val candidates: List<Habit>
    ) : AssistantUiState()
    data class ConfirmUncertain(
        val prompt: String,
        val intent: AssistantIntent
    ) : AssistantUiState()
}

sealed class UndoableAssistantAction {
    data class CreatedTask(val taskId: String, val title: String) : UndoableAssistantAction()
    data class CompletedHabit(val habitId: String, val dateMillis: Long, val title: String) : UndoableAssistantAction()
}

class AssistantViewModel(
    private val taskRepository: TaskRepository,
    private val journalRepository: JournalRepository,
    private val speechEngine: SpeechEngine,
    private val parser: OnDeviceAssistantParser = RuleBasedAssistantParser()
) : ViewModel() {

    private val _uiState = MutableStateFlow<AssistantUiState>(AssistantUiState.Idle)
    val uiState: StateFlow<AssistantUiState> = _uiState.asStateFlow()

    val speechAvailability: SpeechAvailability = speechEngine.availability
    val isListening: StateFlow<Boolean> = speechEngine.isListening
    val partialText: StateFlow<String> = speechEngine.partialText
    val speechError: StateFlow<String?> = speechEngine.error

    private var lastAction: UndoableAssistantAction? = null

    fun startVoiceInput(languageTag: String = "en-IN") {
        speechEngine.startListening(languageTag) { recognizedText ->
            processCommand(recognizedText)
        }
    }

    fun stopVoiceInput() {
        speechEngine.stopListening()
    }

    fun processCommand(input: String, today: LocalDate = LocalDate.now()) {
        val intent = parser.parse(input, today)
        when (intent) {
            is AssistantIntent.Unknown -> {
                _uiState.value = AssistantUiState.Error(intent.reason)
            }
            is AssistantIntent.CreateTask -> {
                if (intent.confidence < 0.7f) {
                    _uiState.value = AssistantUiState.ConfirmUncertain(
                        prompt = "Create task \"${intent.title}\"?",
                        intent = intent
                    )
                } else {
                    executeCreateTask(intent)
                }
            }
            is AssistantIntent.CompleteHabit -> {
                resolveAndCompleteHabit(intent.habitQuery, intent.date)
            }
        }
    }

    fun confirmAction(intent: AssistantIntent) {
        when (intent) {
            is AssistantIntent.CreateTask -> executeCreateTask(intent)
            is AssistantIntent.CompleteHabit -> resolveAndCompleteHabit(intent.habitQuery, intent.date)
            is AssistantIntent.Unknown -> _uiState.value = AssistantUiState.Error(intent.reason)
        }
    }

    fun selectHabitCandidate(habit: Habit, date: LocalDate) {
        viewModelScope.launch {
            completeHabitInternal(habit, date)
        }
    }

    fun undoLastAction() {
        val action = lastAction ?: return
        viewModelScope.launch {
            when (action) {
                is UndoableAssistantAction.CreatedTask -> {
                    taskRepository.deleteTaskById(action.taskId)
                    lastAction = null
                    _uiState.value = AssistantUiState.Success(
                        message = "Undid task: \"${action.title}\"",
                        canUndo = false
                    )
                }
                is UndoableAssistantAction.CompletedHabit -> {
                    journalRepository.toggleHabitCompletion(action.habitId, action.dateMillis, false)
                    lastAction = null
                    _uiState.value = AssistantUiState.Success(
                        message = "Undid completion for \"${action.title}\"",
                        canUndo = false
                    )
                }
            }
        }
    }

    fun resetState() {
        _uiState.value = AssistantUiState.Idle
    }

    private fun executeCreateTask(intent: AssistantIntent.CreateTask) {
        viewModelScope.launch {
            val dueMillis = intent.dueDate?.atStartOfDay(ZoneId.systemDefault())?.toInstant()?.toEpochMilli()
            val task = Task(
                title = intent.title,
                dueDate = dueMillis
            )
            taskRepository.insertTask(task)
            lastAction = UndoableAssistantAction.CreatedTask(task.id, task.title)
            val dateNote = intent.dueDate?.let { " (due $it)" } ?: ""
            _uiState.value = AssistantUiState.Success("Created task: \"${task.title}\"$dateNote")
        }
    }

    private fun resolveAndCompleteHabit(query: String, date: LocalDate) {
        viewModelScope.launch {
            val activeHabits = journalRepository.allActiveHabits.first()
            if (activeHabits.isEmpty()) {
                _uiState.value = AssistantUiState.Error("No active habits found.")
                return@launch
            }

            val q = query.lowercase(Locale.getDefault()).trim()
            val exact = activeHabits.filter { it.title.lowercase(Locale.getDefault()) == q }
            val matches = if (exact.isNotEmpty()) {
                exact
            } else {
                activeHabits.filter {
                    val title = it.title.lowercase(Locale.getDefault())
                    title.contains(q) || q.contains(title)
                }
            }

            when {
                matches.isEmpty() -> {
                    _uiState.value = AssistantUiState.Error("No habit matching \"$query\" found.")
                }
                matches.size > 1 -> {
                    _uiState.value = AssistantUiState.DisambiguateHabit(
                        query = query,
                        date = date,
                        candidates = matches
                    )
                }
                else -> {
                    completeHabitInternal(matches.first(), date)
                }
            }
        }
    }

    private suspend fun completeHabitInternal(habit: Habit, date: LocalDate) {
        val dateMillis = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val existingLogs = journalRepository.getHabitLogsForDate(dateMillis).first()
        val alreadyCompleted = existingLogs.any { it.habitId == habit.id && it.isCompleted }

        if (alreadyCompleted) {
            _uiState.value = AssistantUiState.Error("\"${habit.title}\" is already completed for $date.")
            return
        }

        journalRepository.toggleHabitCompletion(habit.id, dateMillis, true)
        lastAction = UndoableAssistantAction.CompletedHabit(habit.id, dateMillis, habit.title)
        _uiState.value = AssistantUiState.Success("Marked \"${habit.title}\" as completed for $date.")
    }

    override fun onCleared() {
        super.onCleared()
        speechEngine.destroy()
    }
}
