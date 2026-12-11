package com.baverika.r_journal

import com.baverika.r_journal.data.local.dao.StopwatchDao
import com.baverika.r_journal.data.local.entity.StopwatchActiveState
import com.baverika.r_journal.data.local.entity.StopwatchActivityType
import com.baverika.r_journal.data.local.entity.StopwatchLap
import com.baverika.r_journal.data.local.entity.StopwatchSession
import com.baverika.r_journal.data.local.entity.StopwatchSessionStatus
import com.baverika.r_journal.data.local.entity.StopwatchSessionWithLaps
import com.baverika.r_journal.repository.MilestoneTargetStore
import com.baverika.r_journal.repository.StopwatchRepository
import com.baverika.r_journal.stopwatch.StopwatchEngine
import com.baverika.r_journal.ui.viewmodel.StopwatchActivityFilter
import com.baverika.r_journal.ui.viewmodel.StopwatchHistoryViewModel
import com.baverika.r_journal.ui.viewmodel.StopwatchTimeFilter
import com.baverika.r_journal.ui.viewmodel.StopwatchUiStatus
import com.baverika.r_journal.ui.viewmodel.StopwatchViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class StopwatchTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setupMainDispatcher() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDownMainDispatcher() {
        Dispatchers.resetMain()
    }

    private class FakeStopwatchDao : StopwatchDao {
        private val activeStateFlow = MutableStateFlow<StopwatchActiveState?>(null)
        private val sessionsFlow = MutableStateFlow<Map<String, StopwatchSession>>(emptyMap())
        private val lapsFlow = MutableStateFlow<List<StopwatchLap>>(emptyList())

        override suspend fun getActiveState(): StopwatchActiveState? = activeStateFlow.value
        override fun observeActiveState(): Flow<StopwatchActiveState?> = activeStateFlow
        override suspend fun upsertActiveState(state: StopwatchActiveState) {
            activeStateFlow.value = state
        }
        override suspend fun clearActiveState() {
            activeStateFlow.value = null
        }

        override suspend fun insertSession(session: StopwatchSession) {
            sessionsFlow.value = sessionsFlow.value + (session.id to session)
        }
        override suspend fun updateSession(session: StopwatchSession) {
            sessionsFlow.value = sessionsFlow.value + (session.id to session)
        }
        override suspend fun getSessionById(sessionId: String): StopwatchSession? =
            sessionsFlow.value[sessionId]

        override suspend fun updateSessionProgress(
            sessionId: String,
            status: StopwatchSessionStatus,
            durationMillis: Long,
            endedAt: Long
        ) {
            val existing = sessionsFlow.value[sessionId] ?: return
            sessionsFlow.value = sessionsFlow.value + (
                sessionId to existing.copy(
                    status = status,
                    durationMillis = durationMillis,
                    endedAt = endedAt
                )
            )
        }

        override suspend fun deleteSessionById(sessionId: String) {
            sessionsFlow.value = sessionsFlow.value - sessionId
            lapsFlow.value = lapsFlow.value.filterNot { it.sessionId == sessionId }
        }

        override suspend fun insertLap(lap: StopwatchLap) {
            lapsFlow.value = lapsFlow.value + lap
        }

        override fun observeLapsForSession(sessionId: String): Flow<List<StopwatchLap>> =
            lapsFlow.map { list ->
                list.filter { it.sessionId == sessionId }.sortedByDescending { it.lapNumber }
            }

        override suspend fun getLapsForSessionSync(sessionId: String): List<StopwatchLap> =
            lapsFlow.value.filter { it.sessionId == sessionId }.sortedByDescending { it.lapNumber }

        override fun observeCompletedSessions(): Flow<List<StopwatchSession>> =
            sessionsFlow.map { map ->
                map.values
                    .filter { it.status == StopwatchSessionStatus.COMPLETED }
                    .sortedByDescending { it.startedAt }
            }

        override suspend fun getLatestUnfinishedSession(): StopwatchSession? =
            sessionsFlow.value.values
                .filter { it.status != StopwatchSessionStatus.COMPLETED }
                .maxByOrNull { it.startedAt }

        override fun observeSessionWithLaps(sessionId: String): Flow<StopwatchSessionWithLaps?> =
            sessionsFlow.map { map ->
                val session = map[sessionId] ?: return@map null
                val laps = lapsFlow.value.filter { it.sessionId == sessionId }.sortedByDescending { it.lapNumber }
                StopwatchSessionWithLaps(session, laps)
            }

        override suspend fun getSessionWithLapsSync(sessionId: String): StopwatchSessionWithLaps? {
            val session = sessionsFlow.value[sessionId] ?: return null
            val laps = lapsFlow.value.filter { it.sessionId == sessionId }.sortedByDescending { it.lapNumber }
            return StopwatchSessionWithLaps(session, laps)
        }

        fun allSessions(): List<StopwatchSession> = sessionsFlow.value.values.toList()
        fun allLaps(): List<StopwatchLap> = lapsFlow.value.toList()
    }

    private class InMemoryTargetStore : MilestoneTargetStore {
        private val targets = mutableMapOf<StopwatchActivityType, Long>()
        override fun getTargetMillis(activityType: StopwatchActivityType): Long =
            targets[activityType] ?: 0L

        override fun setTargetMillis(activityType: StopwatchActivityType, targetMillis: Long) {
            targets[activityType] = targetMillis.coerceAtLeast(0L)
        }
    }

    @Test
    fun startPauseResumeAndMultipleLaps_calculateAccurateDurationsAndSplits() = runTest {
        var elapsed = 10_000L
        var wall = 1_765_000_000_000L
        val dao = FakeStopwatchDao()
        val engine = StopwatchEngine(
            elapsedRealtimeProvider = { elapsed },
            wallClockProvider = { wall },
            bootCountProvider = { 5 }
        )
        val repo = StopwatchRepository(dao, engine, InMemoryTargetStore())

        // Start Plank
        repo.start(StopwatchActivityType.PLANK)
        elapsed += 12_340L
        wall += 12_340L

        // Lap 1 at 12.34s
        val lap1 = repo.recordLap()!!
        assertEquals(1, lap1.lapNumber)
        assertEquals(12_340L, lap1.splitMillis)
        assertEquals(12_340L, lap1.totalElapsedMillis)

        // Advance +8.16s (total 20.50s) -> Lap 2
        elapsed += 8_160L
        wall += 8_160L
        val lap2 = repo.recordLap()!!
        assertEquals(2, lap2.lapNumber)
        assertEquals(8_160L, lap2.splitMillis)
        assertEquals(20_500L, lap2.totalElapsedMillis)

        // Advance +4.50s (total 25.00s) and Pause
        elapsed += 4_500L
        wall += 4_500L
        val paused = repo.pause()!!
        assertFalse(paused.isRunning)
        assertEquals(25_000L, paused.accumulatedMillis)

        // Time passes while paused (e.g. background / screen lock for 60s) -> elapsed must stay frozen at 25.00s
        elapsed += 60_000L
        wall += 60_000L
        assertEquals(25_000L, repo.calculateCurrentElapsed(dao.getActiveState()))

        // Resume and run +5.25s -> total 30.25s
        repo.resume()
        elapsed += 5_250L
        wall += 5_250L
        repo.pause()

        // Archive on Reset
        val saved = repo.archiveAndReset()
        assertTrue(saved)
        assertNull(dao.getActiveState())

        val completed = repo.completedSessions.first()
        assertEquals(1, completed.size)
        assertEquals(StopwatchActivityType.PLANK, completed.first().activityType)
        assertEquals(30_250L, completed.first().durationMillis)

        val detail = dao.getSessionWithLapsSync(completed.first().id)!!
        assertEquals(2, detail.laps.size)
        assertEquals(2, detail.laps.first().lapNumber) // reverse chronological
    }

    @Test
    fun resetZeroDuration_doesNotCreateEmptySession_andDiscardRemovesSession() = runTest {
        var elapsed = 1_000L
        var wall = 1_765_000_000_000L
        val dao = FakeStopwatchDao()
        val engine = StopwatchEngine({ elapsed }, { wall }, { 1 })
        val repo = StopwatchRepository(dao, engine, InMemoryTargetStore())

        // Start and immediately pause with 0ms -> archiveAndReset rejects empty session
        repo.start(StopwatchActivityType.MEDITATION)
        repo.pause()
        val archived = repo.archiveAndReset()
        assertFalse(archived)
        assertTrue(dao.allSessions().isEmpty())
        assertNull(dao.getActiveState())

        // Start, record time & lap, then discard
        repo.start(StopwatchActivityType.MEDITATION)
        elapsed += 5_000L
        repo.recordLap()
        repo.pause()
        repo.discardAndReset()

        assertTrue(dao.allSessions().isEmpty())
        assertTrue(dao.allLaps().isEmpty())
        assertNull(dao.getActiveState())
    }

    @Test
    fun processTerminationAndRebootRecovery_preserveAccurateTimeWithoutCorruption() = runTest {
        var elapsed = 50_000L
        var wall = 1_765_000_000_000L
        var bootCount = 10
        val dao = FakeStopwatchDao()
        val engine = StopwatchEngine({ elapsed }, { wall }, { bootCount })

        // Session running in process 1
        val repo1 = StopwatchRepository(dao, engine, InMemoryTargetStore())
        repo1.start(StopwatchActivityType.PLANK)
        elapsed += 15_000L
        wall += 15_000L
        repo1.recordLap()
        // App backgrounds and saves checkpoint at +20s total
        elapsed += 5_000L
        wall += 5_000L
        repo1.checkpointIfRunning()

        // Case 1: App killed by OS without reboot; 10s later user reopens app (elapsed=80_000)
        elapsed += 10_000L
        wall += 10_000L
        val repo2 = StopwatchRepository(dao, engine, InMemoryTargetStore())
        val noRebootSnapshot = repo2.ensureRestored()
        assertFalse(noRebootSnapshot.recoveredFromReboot)
        assertTrue(noRebootSnapshot.activeState!!.isRunning)
        assertEquals(30_000L, repo2.calculateCurrentElapsed(noRebootSnapshot.activeState))

        // Case 2: Device reboots! elapsedRealtime resets to 1_200L and bootCount becomes 11
        elapsed = 1_200L
        bootCount = 11
        wall += 3_600_000L // 1 hour offline
        val repo3 = StopwatchRepository(dao, engine, InMemoryTargetStore())
        val rebootSnapshot = repo3.ensureRestored()
        assertTrue(rebootSnapshot.recoveredFromReboot)
        assertNotNull(rebootSnapshot.activeState)
        assertFalse(rebootSnapshot.activeState!!.isRunning)
        // Recovered safely at last background checkpoint (20_000L), never negative or 1h inflated
        assertEquals(20_000L, rebootSnapshot.activeState!!.accumulatedMillis)
        assertEquals(1, dao.getLapsForSessionSync(rebootSnapshot.activeState!!.sessionId).size)
    }

    @Test
    fun stopwatchViewModel_preventsActivitySwitchAndRunningReset() = runTest {
        var elapsed = 1_000L
        var wall = 1_765_000_000_000L
        val dao = FakeStopwatchDao()
        val engine = StopwatchEngine({ elapsed }, { wall }, { 1 })
        val repo = StopwatchRepository(dao, engine, InMemoryTargetStore())
        val vm = StopwatchViewModel(repo)
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect {}
        }
        runCurrent()

        // Switch allowed when IDLE
        vm.selectActivity(StopwatchActivityType.MEDITATION)
        runCurrent()
        assertEquals(StopwatchActivityType.MEDITATION, vm.uiState.value.selectedActivity)

        // Start running
        vm.onStartClick()
        runCurrent()
        assertEquals(StopwatchUiStatus.RUNNING, vm.uiState.value.status)

        // Switch blocked while RUNNING
        vm.selectActivity(StopwatchActivityType.PLANK)
        runCurrent()
        assertEquals(StopwatchActivityType.MEDITATION, vm.uiState.value.selectedActivity)

        // Reset blocked while RUNNING
        elapsed += 4_000L
        vm.onResetClick()
        runCurrent()
        assertFalse(vm.uiState.value.showResetConfirmDialog)
        assertEquals(StopwatchUiStatus.RUNNING, vm.uiState.value.status)

        // Pause -> Switch still blocked while PAUSED, Reset shows confirmation dialog
        vm.onPauseClick()
        runCurrent()
        assertEquals(StopwatchUiStatus.PAUSED, vm.uiState.value.status)
        vm.selectActivity(StopwatchActivityType.PLANK)
        runCurrent()
        assertEquals(StopwatchActivityType.MEDITATION, vm.uiState.value.selectedActivity)

        vm.onResetClick()
        runCurrent()
        assertTrue(vm.uiState.value.showResetConfirmDialog)
        collectJob.cancel()
    }

    @Test
    fun istFormatting_historyFilters_dashboardSummaries_andMilestones() = runTest {
        val ist = ZoneId.of("Asia/Kolkata")
        // Reference "now": 11 Dec 2026 22:22 IST (Friday)
        val nowIst = ZonedDateTime.of(2026, 12, 11, 22, 22, 0, 0, ist)
        val nowUtc = nowIst.toInstant().toEpochMilli()

        assertEquals("11 Dec 2026", StopwatchEngine.formatIstDate(nowUtc))
        assertEquals("22:22 IST", StopwatchEngine.formatIstTime(nowUtc))
        assertEquals("01:02:03.04", StopwatchEngine.formatStopwatchTime(3_723_045L))

        val dao = FakeStopwatchDao()
        val engine = StopwatchEngine({ 0L }, { nowUtc }, { 1 })
        val targetStore = InMemoryTargetStore()
        val repo = StopwatchRepository(dao, engine, targetStore)

        // Previous month session (Nov 2026) - Plank 60s
        val novUtc = ZonedDateTime.of(2026, 11, 20, 8, 0, 0, 0, ist).toInstant().toEpochMilli()
        dao.insertSession(
            StopwatchSession(
                id = "s1",
                activityType = StopwatchActivityType.PLANK,
                startedAt = novUtc,
                endedAt = novUtc + 60_000L,
                durationMillis = 60_000L,
                status = StopwatchSessionStatus.COMPLETED
            )
        )
        // Current month but previous week (Dec 2 2026) - Plank 90s
        val decEarlyUtc = ZonedDateTime.of(2026, 12, 2, 7, 30, 0, 0, ist).toInstant().toEpochMilli()
        dao.insertSession(
            StopwatchSession(
                id = "s2",
                activityType = StopwatchActivityType.PLANK,
                startedAt = decEarlyUtc,
                endedAt = decEarlyUtc + 90_000L,
                durationMillis = 90_000L,
                status = StopwatchSessionStatus.COMPLETED
            )
        )
        // Current week (Dec 10 2026) - Meditation 300s
        val decWeekUtc = ZonedDateTime.of(2026, 12, 10, 19, 15, 0, 0, ist).toInstant().toEpochMilli()
        dao.insertSession(
            StopwatchSession(
                id = "s3",
                activityType = StopwatchActivityType.MEDITATION,
                startedAt = decWeekUtc,
                endedAt = decWeekUtc + 300_000L,
                durationMillis = 300_000L,
                status = StopwatchSessionStatus.COMPLETED
            )
        )

        // Dashboard totals (All-time & Current Month)
        val plankSummary = repo.plankDashboardSummary.first()
        assertEquals(150_000L, plankSummary.allTimeMillis)
        assertEquals(90_000L, plankSummary.currentMonthMillis)

        val medSummary = repo.meditationDashboardSummary.first()
        assertEquals(300_000L, medSummary.allTimeMillis)
        assertEquals(300_000L, medSummary.currentMonthMillis)

        // Milestones: initially unset (no arbitrary goal)
        val initialPlankMilestone = repo.plankMilestoneProgress.first()
        assertFalse(initialPlankMilestone.hasTarget)
        assertFalse(initialPlankMilestone.isCompleted)
        assertEquals(0f, initialPlankMilestone.progressFraction, 0.0001f)

        // Configure independent targets
        repo.setMilestoneTarget(StopwatchActivityType.PLANK, 300_000L) // 150s / 300s = 0.5
        repo.setMilestoneTarget(StopwatchActivityType.MEDITATION, 240_000L) // 300s / 240s -> completed!

        val updatedPlank = repo.plankMilestoneProgress.first()
        assertTrue(updatedPlank.hasTarget)
        assertFalse(updatedPlank.isCompleted)
        assertEquals(0.5f, updatedPlank.progressFraction, 0.0001f)

        val updatedMeditation = repo.meditationMilestoneProgress.first()
        assertTrue(updatedMeditation.hasTarget)
        assertTrue(updatedMeditation.isCompleted)
        assertEquals(1.0f, updatedMeditation.progressFraction, 0.0001f)

        // History ViewModel filtering & stats
        val historyVm = StopwatchHistoryViewModel(repo) { nowUtc }
        val historyCollectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            historyVm.uiState.collect {}
        }
        advanceUntilIdle()
        assertFalse(historyVm.uiState.value.isLoading)
        val allState = historyVm.uiState.value
        assertEquals(3, allState.sessions.size)
        assertEquals(150_000L, allState.plankStats.totalDurationMillis)
        assertEquals(90_000L, allState.plankStats.highestSessionMillis)
        assertEquals(300_000L, allState.meditationStats.totalDurationMillis)

        historyVm.setTimeFilter(StopwatchTimeFilter.CURRENT_MONTH)
        advanceUntilIdle()
        assertEquals(2, historyVm.uiState.value.sessions.size)
        assertEquals(90_000L, historyVm.uiState.value.plankStats.totalDurationMillis)

        historyVm.setTimeFilter(StopwatchTimeFilter.CURRENT_WEEK)
        advanceUntilIdle()
        assertEquals(1, historyVm.uiState.value.sessions.size)
        assertEquals("s3", historyVm.uiState.value.sessions.first().id)

        historyVm.setTimeFilter(StopwatchTimeFilter.ALL_TIME)
        historyVm.setActivityFilter(StopwatchActivityFilter.PLANK)
        advanceUntilIdle()
        assertEquals(2, historyVm.uiState.value.sessions.size)
        historyCollectJob.cancel()
    }
}
