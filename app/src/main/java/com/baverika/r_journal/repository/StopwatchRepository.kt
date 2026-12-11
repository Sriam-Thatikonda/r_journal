package com.baverika.r_journal.repository

import com.baverika.r_journal.data.local.dao.StopwatchDao
import com.baverika.r_journal.data.local.entity.StopwatchActiveState
import com.baverika.r_journal.data.local.entity.StopwatchActivityType
import com.baverika.r_journal.data.local.entity.StopwatchLap
import com.baverika.r_journal.data.local.entity.StopwatchSession
import com.baverika.r_journal.data.local.entity.StopwatchSessionStatus
import com.baverika.r_journal.data.local.entity.StopwatchSessionWithLaps
import com.baverika.r_journal.stopwatch.ActivityDashboardSummary
import com.baverika.r_journal.stopwatch.ActivityMilestoneProgress
import com.baverika.r_journal.stopwatch.StopwatchEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

interface MilestoneTargetStore {
    fun getTargetMillis(activityType: StopwatchActivityType): Long
    fun setTargetMillis(activityType: StopwatchActivityType, targetMillis: Long)
}

class SettingsMilestoneTargetStore(
    private val settingsRepo: SettingsRepository
) : MilestoneTargetStore {
    override fun getTargetMillis(activityType: StopwatchActivityType): Long {
        return when (activityType) {
            StopwatchActivityType.PLANK -> settingsRepo.plankMilestoneTargetMillis
            StopwatchActivityType.MEDITATION -> settingsRepo.meditationMilestoneTargetMillis
        }
    }

    override fun setTargetMillis(activityType: StopwatchActivityType, targetMillis: Long) {
        when (activityType) {
            StopwatchActivityType.PLANK -> settingsRepo.plankMilestoneTargetMillis = targetMillis
            StopwatchActivityType.MEDITATION -> settingsRepo.meditationMilestoneTargetMillis = targetMillis
        }
    }
}

data class RestoredStopwatchSnapshot(
    val activeState: StopwatchActiveState?,
    val recoveredFromReboot: Boolean = false
)

class StopwatchRepository(
    private val dao: StopwatchDao,
    private val engine: StopwatchEngine,
    private val targetStore: MilestoneTargetStore
) {
    private val stateMutex = Mutex()

    private val _activeState = MutableStateFlow<StopwatchActiveState?>(null)
    val activeState: StateFlow<StopwatchActiveState?> = _activeState.asStateFlow()

    private val _rebootRecoveredNotice = MutableStateFlow(false)
    val rebootRecoveredNotice: StateFlow<Boolean> = _rebootRecoveredNotice.asStateFlow()

    private val _plankTargetMillis = MutableStateFlow(targetStore.getTargetMillis(StopwatchActivityType.PLANK))
    val plankTargetMillis: StateFlow<Long> = _plankTargetMillis.asStateFlow()

    private val _meditationTargetMillis = MutableStateFlow(targetStore.getTargetMillis(StopwatchActivityType.MEDITATION))
    val meditationTargetMillis: StateFlow<Long> = _meditationTargetMillis.asStateFlow()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val activeLaps: Flow<List<StopwatchLap>> = _activeState.flatMapLatest { state ->
        if (state == null) flowOf(emptyList()) else dao.observeLapsForSession(state.sessionId)
    }

    val completedSessions: Flow<List<StopwatchSession>> = dao.observeCompletedSessions()

    val plankDashboardSummary: Flow<ActivityDashboardSummary> = completedSessions.map { sessions ->
        StopwatchEngine.computeDashboardSummary(sessions, StopwatchActivityType.PLANK, engine.nowWallClock())
    }

    val meditationDashboardSummary: Flow<ActivityDashboardSummary> = completedSessions.map { sessions ->
        StopwatchEngine.computeDashboardSummary(sessions, StopwatchActivityType.MEDITATION, engine.nowWallClock())
    }

    val plankMilestoneProgress: Flow<ActivityMilestoneProgress> = combine(
        completedSessions,
        _plankTargetMillis
    ) { sessions, target ->
        StopwatchEngine.computeMilestoneProgress(sessions, StopwatchActivityType.PLANK, target)
    }

    val meditationMilestoneProgress: Flow<ActivityMilestoneProgress> = combine(
        completedSessions,
        _meditationTargetMillis
    ) { sessions, target ->
        StopwatchEngine.computeMilestoneProgress(sessions, StopwatchActivityType.MEDITATION, target)
    }

    fun observeSessionWithLaps(sessionId: String): Flow<StopwatchSessionWithLaps?> =
        dao.observeSessionWithLaps(sessionId)

    suspend fun ensureRestored(): RestoredStopwatchSnapshot = stateMutex.withLock {
        val current = dao.getActiveState()
        if (current != null) {
            val nowElapsed = engine.nowElapsedRealtime()
            val bootCount = engine.currentBootCount()
            if (engine.hasDeviceRebooted(current, bootCount, nowElapsed)) {
                val recovered = engine.recoverStateAfterReboot(current, bootCount)
                dao.pauseOrResumeTransaction(
                    sessionId = recovered.sessionId,
                    status = StopwatchSessionStatus.PAUSED,
                    accumulatedMillis = recovered.accumulatedMillis,
                    activeState = recovered
                )
                _activeState.value = recovered
                if (current.isRunning) {
                    _rebootRecoveredNotice.value = true
                }
                return@withLock RestoredStopwatchSnapshot(recovered, recoveredFromReboot = current.isRunning)
            }
            _activeState.value = current
            return@withLock RestoredStopwatchSnapshot(current, recoveredFromReboot = false)
        }

        // Defensive recovery: if an unfinished session exists without an active state row, recover it paused.
        val orphanSession = dao.getLatestUnfinishedSession()
        if (orphanSession != null) {
            val laps = dao.getLapsForSessionSync(orphanSession.id)
            val maxLapTotal = laps.maxOfOrNull { it.totalElapsedMillis } ?: 0L
            val recoveredMillis = maxOf(orphanSession.durationMillis, maxLapTotal)
            val recoveredState = StopwatchActiveState(
                sessionId = orphanSession.id,
                activityType = orphanSession.activityType,
                isRunning = false,
                accumulatedMillis = recoveredMillis,
                lastStartElapsedRealtimeMillis = 0L,
                lastStartWallClockMillis = 0L,
                lastCheckpointWallClockMillis = engine.nowWallClock(),
                bootCount = engine.currentBootCount(),
                startedAtWallClockMillis = orphanSession.startedAt
            )
            dao.pauseOrResumeTransaction(
                sessionId = orphanSession.id,
                status = StopwatchSessionStatus.PAUSED,
                accumulatedMillis = recoveredMillis,
                activeState = recoveredState
            )
            _activeState.value = recoveredState
            return@withLock RestoredStopwatchSnapshot(recoveredState, recoveredFromReboot = false)
        }

        _activeState.value = null
        RestoredStopwatchSnapshot(null, recoveredFromReboot = false)
    }

    suspend fun start(activityType: StopwatchActivityType): StopwatchActiveState = stateMutex.withLock {
        val existing = dao.getActiveState()
        if (existing != null) {
            _activeState.value = existing
            return@withLock existing
        }

        val nowElapsed = engine.nowElapsedRealtime()
        val nowWall = engine.nowWallClock()
        val bootCount = engine.currentBootCount()
        val sessionId = UUID.randomUUID().toString()

        val session = StopwatchSession(
            id = sessionId,
            activityType = activityType,
            startedAt = nowWall,
            endedAt = 0L,
            durationMillis = 0L,
            status = StopwatchSessionStatus.ACTIVE
        )
        val activeState = StopwatchActiveState(
            sessionId = sessionId,
            activityType = activityType,
            isRunning = true,
            accumulatedMillis = 0L,
            lastStartElapsedRealtimeMillis = nowElapsed,
            lastStartWallClockMillis = nowWall,
            lastCheckpointWallClockMillis = nowWall,
            bootCount = bootCount,
            startedAtWallClockMillis = nowWall
        )
        dao.startSessionTransaction(session, activeState)
        _rebootRecoveredNotice.value = false
        _activeState.value = activeState
        activeState
    }

    suspend fun pause(): StopwatchActiveState? = stateMutex.withLock {
        val current = _activeState.value ?: dao.getActiveState() ?: return@withLock null
        if (!current.isRunning) return@withLock current

        val nowElapsed = engine.nowElapsedRealtime()
        val nowWall = engine.nowWallClock()
        val totalElapsed = engine.calculateElapsedMillis(current, nowElapsed)

        val updated = current.copy(
            isRunning = false,
            accumulatedMillis = totalElapsed,
            lastStartElapsedRealtimeMillis = 0L,
            lastStartWallClockMillis = 0L,
            lastCheckpointWallClockMillis = nowWall,
            bootCount = engine.currentBootCount()
        )
        dao.pauseOrResumeTransaction(
            sessionId = updated.sessionId,
            status = StopwatchSessionStatus.PAUSED,
            accumulatedMillis = totalElapsed,
            activeState = updated
        )
        _activeState.value = updated
        updated
    }

    suspend fun resume(): StopwatchActiveState? = stateMutex.withLock {
        val current = _activeState.value ?: dao.getActiveState() ?: return@withLock null
        if (current.isRunning) return@withLock current

        val nowElapsed = engine.nowElapsedRealtime()
        val nowWall = engine.nowWallClock()
        val updated = current.copy(
            isRunning = true,
            lastStartElapsedRealtimeMillis = nowElapsed,
            lastStartWallClockMillis = nowWall,
            lastCheckpointWallClockMillis = nowWall,
            bootCount = engine.currentBootCount()
        )
        dao.pauseOrResumeTransaction(
            sessionId = updated.sessionId,
            status = StopwatchSessionStatus.ACTIVE,
            accumulatedMillis = updated.accumulatedMillis,
            activeState = updated
        )
        _rebootRecoveredNotice.value = false
        _activeState.value = updated
        updated
    }

    suspend fun recordLap(): StopwatchLap? = stateMutex.withLock {
        val current = _activeState.value ?: dao.getActiveState() ?: return@withLock null
        if (!current.isRunning) return@withLock null

        val nowElapsed = engine.nowElapsedRealtime()
        val nowWall = engine.nowWallClock()
        val totalElapsed = engine.calculateElapsedMillis(current, nowElapsed)
        val existingLaps = dao.getLapsForSessionSync(current.sessionId)
        val previousTotal = existingLaps.firstOrNull()?.totalElapsedMillis ?: 0L
        val lapNumber = (existingLaps.firstOrNull()?.lapNumber ?: 0) + 1
        val split = engine.calculateLapSplit(totalElapsed, previousTotal)

        val lap = StopwatchLap(
            sessionId = current.sessionId,
            lapNumber = lapNumber,
            splitMillis = split,
            totalElapsedMillis = totalElapsed,
            recordedAt = nowWall
        )
        dao.insertLap(lap)
        lap
    }

    suspend fun archiveAndReset(): Boolean = stateMutex.withLock {
        val current = _activeState.value ?: dao.getActiveState() ?: return@withLock false
        if (current.isRunning) return@withLock false

        val totalDuration = current.accumulatedMillis.coerceAtLeast(0L)
        val endedAt = engine.nowWallClock()
        dao.archiveSessionTransaction(
            sessionId = current.sessionId,
            endedAt = endedAt,
            totalDurationMillis = totalDuration
        )
        _rebootRecoveredNotice.value = false
        _activeState.value = null
        totalDuration > 0L
    }

    suspend fun discardAndReset() = stateMutex.withLock {
        val current = _activeState.value ?: dao.getActiveState() ?: return@withLock
        if (current.isRunning) return@withLock
        dao.discardSessionTransaction(current.sessionId)
        _rebootRecoveredNotice.value = false
        _activeState.value = null
    }

    /**
     * Persists a lightweight wall-clock checkpoint when the app enters background
     * so reboot recovery preserves progress without periodic Room writes while ticking.
     */
    suspend fun checkpointIfRunning() = stateMutex.withLock {
        val current = _activeState.value ?: dao.getActiveState() ?: return@withLock
        if (!current.isRunning) return@withLock
        val nowWall = engine.nowWallClock()
        val updated = current.copy(lastCheckpointWallClockMillis = nowWall)
        dao.upsertActiveState(updated)
        _activeState.value = updated
    }

    suspend fun recoverAfterRebootIfNeeded() {
        ensureRestored()
    }

    suspend fun deleteCompletedSession(sessionId: String) {
        dao.deleteSessionById(sessionId)
    }

    fun setMilestoneTarget(activityType: StopwatchActivityType, targetMillis: Long) {
        val sanitized = targetMillis.coerceAtLeast(0L)
        targetStore.setTargetMillis(activityType, sanitized)
        when (activityType) {
            StopwatchActivityType.PLANK -> _plankTargetMillis.value = sanitized
            StopwatchActivityType.MEDITATION -> _meditationTargetMillis.value = sanitized
        }
    }

    fun dismissRebootRecoveredNotice() {
        _rebootRecoveredNotice.value = false
    }

    fun calculateCurrentElapsed(state: StopwatchActiveState?): Long {
        return engine.calculateElapsedMillis(state)
    }
}
