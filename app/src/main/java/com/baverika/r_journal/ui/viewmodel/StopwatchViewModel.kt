package com.baverika.r_journal.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.baverika.r_journal.data.local.entity.StopwatchActiveState
import com.baverika.r_journal.data.local.entity.StopwatchActivityType
import com.baverika.r_journal.data.local.entity.StopwatchLap
import com.baverika.r_journal.repository.SettingsRepository
import com.baverika.r_journal.repository.StopwatchRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class StopwatchUiStatus {
    IDLE,
    RUNNING,
    PAUSED
}

data class StopwatchUiState(
    val selectedActivity: StopwatchActivityType = StopwatchActivityType.PLANK,
    val status: StopwatchUiStatus = StopwatchUiStatus.IDLE,
    val elapsedMillis: Long = 0L,
    val laps: List<StopwatchLap> = emptyList(),
    val showResetConfirmDialog: Boolean = false,
    val rebootRecoveredNotice: Boolean = false,
    val keepScreenOn: Boolean = true
) {
    val isActivityLocked: Boolean get() = status != StopwatchUiStatus.IDLE

    val currentLapElapsedMillis: Long
        get() = if (laps.isEmpty()) 0L
        else (elapsedMillis - laps.first().totalElapsedMillis).coerceAtLeast(0L)
}

class StopwatchViewModel(
    private val repository: StopwatchRepository,
    initialKeepScreenOn: Boolean = true,
    private val onKeepScreenOnChanged: (Boolean) -> Unit = {}
) : ViewModel() {

    private val _idleActivity = MutableStateFlow(StopwatchActivityType.PLANK)
    private val _displayElapsedMillis = MutableStateFlow(0L)
    private val _showResetConfirmDialog = MutableStateFlow(false)
    private val _keepScreenOn = MutableStateFlow(initialKeepScreenOn)

    private var tickerJob: Job? = null

    val uiState: StateFlow<StopwatchUiState> = combine(
        repository.activeState,
        repository.activeLaps,
        _idleActivity,
        _displayElapsedMillis,
        _showResetConfirmDialog,
        repository.rebootRecoveredNotice,
        _keepScreenOn
    ) { values ->
        val activeState = values[0] as StopwatchActiveState?
        @Suppress("UNCHECKED_CAST")
        val laps = values[1] as List<StopwatchLap>
        val idleActivity = values[2] as StopwatchActivityType
        val displayElapsed = values[3] as Long
        val showResetDialog = values[4] as Boolean
        val rebootNotice = values[5] as Boolean
        val keepScreenOn = values[6] as Boolean

        val status = when {
            activeState == null -> StopwatchUiStatus.IDLE
            activeState.isRunning -> StopwatchUiStatus.RUNNING
            else -> StopwatchUiStatus.PAUSED
        }

        val resolvedElapsed = when {
            activeState == null -> 0L
            activeState.isRunning -> maxOf(displayElapsed, activeState.accumulatedMillis)
            else -> activeState.accumulatedMillis
        }

        StopwatchUiState(
            selectedActivity = activeState?.activityType ?: idleActivity,
            status = status,
            elapsedMillis = resolvedElapsed,
            laps = laps,
            showResetConfirmDialog = showResetDialog,
            rebootRecoveredNotice = rebootNotice,
            keepScreenOn = keepScreenOn
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StopwatchUiState(keepScreenOn = initialKeepScreenOn)
    )

    init {
        viewModelScope.launch {
            repository.ensureRestored()
        }
        viewModelScope.launch {
            repository.activeState.collect { activeState ->
                tickerJob?.cancel()
                if (activeState == null) {
                    _displayElapsedMillis.value = 0L
                } else if (activeState.isRunning) {
                    _idleActivity.value = activeState.activityType
                    _displayElapsedMillis.value = repository.calculateCurrentElapsed(activeState)
                    tickerJob = viewModelScope.launch {
                        while (isActive) {
                            _displayElapsedMillis.value = repository.calculateCurrentElapsed(activeState)
                            delay(16L)
                        }
                    }
                } else {
                    _idleActivity.value = activeState.activityType
                    _displayElapsedMillis.value = activeState.accumulatedMillis
                }
            }
        }
    }

    fun selectActivity(activityType: StopwatchActivityType) {
        if (repository.activeState.value != null) return
        _idleActivity.value = activityType
    }

    fun onStartClick() {
        if (repository.activeState.value != null) return
        viewModelScope.launch {
            repository.start(_idleActivity.value)
        }
    }

    fun onPauseClick() {
        viewModelScope.launch {
            repository.pause()
        }
    }

    fun onResumeClick() {
        viewModelScope.launch {
            repository.resume()
        }
    }

    fun onLapClick() {
        viewModelScope.launch {
            repository.recordLap()
        }
    }

    fun onResetClick() {
        val current = repository.activeState.value ?: return
        if (current.isRunning) return
        if (current.accumulatedMillis > 0L) {
            _showResetConfirmDialog.value = true
        } else {
            viewModelScope.launch {
                repository.discardAndReset()
            }
        }
    }

    fun onConfirmSaveAndReset() {
        _showResetConfirmDialog.value = false
        viewModelScope.launch {
            repository.archiveAndReset()
        }
    }

    fun onConfirmDiscard() {
        _showResetConfirmDialog.value = false
        viewModelScope.launch {
            repository.discardAndReset()
        }
    }

    fun onDismissResetDialog() {
        _showResetConfirmDialog.value = false
    }

    fun dismissRebootNotice() {
        repository.dismissRebootRecoveredNotice()
    }

    fun toggleKeepScreenOn() {
        val next = !_keepScreenOn.value
        _keepScreenOn.value = next
        onKeepScreenOnChanged(next)
    }

    override fun onCleared() {
        tickerJob?.cancel()
        super.onCleared()
    }
}

class StopwatchViewModelFactory(
    private val repository: StopwatchRepository,
    private val settingsRepository: SettingsRepository? = null
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(StopwatchViewModel::class.java)) {
            return StopwatchViewModel(
                repository = repository,
                initialKeepScreenOn = settingsRepository?.stopwatchKeepScreenOn ?: true,
                onKeepScreenOnChanged = { enabled -> settingsRepository?.stopwatchKeepScreenOn = enabled }
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
