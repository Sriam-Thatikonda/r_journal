package com.baverika.r_journal.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.baverika.r_journal.data.local.entity.StopwatchActivityType
import com.baverika.r_journal.data.local.entity.StopwatchSession
import com.baverika.r_journal.data.local.entity.StopwatchSessionWithLaps
import com.baverika.r_journal.repository.StopwatchRepository
import com.baverika.r_journal.stopwatch.HistoryActivityStats
import com.baverika.r_journal.stopwatch.StopwatchEngine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class StopwatchActivityFilter(val label: String) {
    ALL("All"),
    PLANK("Plank"),
    MEDITATION("Meditation")
}

enum class StopwatchTimeFilter(val label: String) {
    ALL_TIME("All-time"),
    CURRENT_MONTH("This month"),
    CURRENT_WEEK("This week")
}

data class StopwatchHistoryUiState(
    val isLoading: Boolean = true,
    val activityFilter: StopwatchActivityFilter = StopwatchActivityFilter.ALL,
    val timeFilter: StopwatchTimeFilter = StopwatchTimeFilter.ALL_TIME,
    val plankStats: HistoryActivityStats = HistoryActivityStats(StopwatchActivityType.PLANK, 0L, 0L, 0),
    val meditationStats: HistoryActivityStats = HistoryActivityStats(StopwatchActivityType.MEDITATION, 0L, 0L, 0),
    val sessions: List<StopwatchSession> = emptyList(),
    val selectedSessionDetail: StopwatchSessionWithLaps? = null,
    val sessionPendingDelete: StopwatchSession? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class StopwatchHistoryViewModel(
    private val repository: StopwatchRepository,
    private val nowWallClockProvider: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    private val _activityFilter = MutableStateFlow(StopwatchActivityFilter.ALL)
    private val _timeFilter = MutableStateFlow(StopwatchTimeFilter.ALL_TIME)
    private val _selectedSessionId = MutableStateFlow<String?>(null)
    private val _sessionPendingDelete = MutableStateFlow<StopwatchSession?>(null)

    private val selectedDetailFlow = _selectedSessionId.flatMapLatest { sessionId ->
        if (sessionId == null) flowOf(null) else repository.observeSessionWithLaps(sessionId)
    }

    private val completedSessionsWithLaps = combine(
        repository.completedSessions
            .map<List<StopwatchSession>, List<StopwatchSession>?> { it }
            .onStart { emit(null) },
        repository.completedSessionLaps
            .onStart { emit(emptyList()) }
    ) { sessions, laps ->
        sessions to laps
    }

    val uiState: StateFlow<StopwatchHistoryUiState> = combine(
        completedSessionsWithLaps,
        _activityFilter,
        _timeFilter,
        selectedDetailFlow,
        _sessionPendingDelete
    ) { sessionsAndLaps, activityFilter, timeFilter, selectedDetail, pendingDelete ->
        val maybeSessions = sessionsAndLaps.first
        val allCompletedLaps = sessionsAndLaps.second
        if (maybeSessions == null) {
            return@combine StopwatchHistoryUiState(
                isLoading = true,
                activityFilter = activityFilter,
                timeFilter = timeFilter
            )
        }

        val nowUtc = nowWallClockProvider()
        val timeFiltered = when (timeFilter) {
            StopwatchTimeFilter.ALL_TIME -> maybeSessions
            StopwatchTimeFilter.CURRENT_MONTH -> {
                val monthStart = StopwatchEngine.currentMonthStartUtcMillis(nowUtc)
                maybeSessions.filter { it.startedAt >= monthStart }
            }
            StopwatchTimeFilter.CURRENT_WEEK -> {
                val weekStart = StopwatchEngine.currentWeekStartUtcMillis(nowUtc)
                maybeSessions.filter { it.startedAt >= weekStart }
            }
        }
        val filteredSessionIds = timeFiltered.map { it.id }.toSet()
        val filteredLaps = allCompletedLaps.filter { it.sessionId in filteredSessionIds }

        val plankStats = StopwatchEngine.computeHistoryStats(timeFiltered, filteredLaps, StopwatchActivityType.PLANK)
        val meditationStats = StopwatchEngine.computeHistoryStats(timeFiltered, filteredLaps, StopwatchActivityType.MEDITATION)

        val fullyFiltered = when (activityFilter) {
            StopwatchActivityFilter.ALL -> timeFiltered
            StopwatchActivityFilter.PLANK -> timeFiltered.filter { it.activityType == StopwatchActivityType.PLANK }
            StopwatchActivityFilter.MEDITATION -> timeFiltered.filter { it.activityType == StopwatchActivityType.MEDITATION }
        }

        StopwatchHistoryUiState(
            isLoading = false,
            activityFilter = activityFilter,
            timeFilter = timeFilter,
            plankStats = plankStats,
            meditationStats = meditationStats,
            sessions = fullyFiltered,
            selectedSessionDetail = selectedDetail?.let { detail ->
                detail.copy(laps = detail.laps.sortedByDescending { it.lapNumber })
            },
            sessionPendingDelete = pendingDelete
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StopwatchHistoryUiState(isLoading = true)
    )

    fun setActivityFilter(filter: StopwatchActivityFilter) {
        _activityFilter.value = filter
    }

    fun setTimeFilter(filter: StopwatchTimeFilter) {
        _timeFilter.value = filter
    }

    fun openSessionDetail(sessionId: String) {
        _selectedSessionId.value = sessionId
    }

    fun closeSessionDetail() {
        _selectedSessionId.value = null
    }

    fun requestDeleteSession(session: StopwatchSession) {
        _sessionPendingDelete.value = session
    }

    fun cancelDeleteSession() {
        _sessionPendingDelete.value = null
    }

    fun confirmDeleteSession() {
        val target = _sessionPendingDelete.value ?: return
        _sessionPendingDelete.value = null
        if (_selectedSessionId.value == target.id) {
            _selectedSessionId.value = null
        }
        viewModelScope.launch {
            repository.deleteCompletedSession(target.id)
        }
    }
}

class StopwatchHistoryViewModelFactory(
    private val repository: StopwatchRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(StopwatchHistoryViewModel::class.java)) {
            return StopwatchHistoryViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
