package com.baverika.r_journal

import com.baverika.r_journal.data.local.dao.StopwatchDao
import com.baverika.r_journal.data.local.entity.StopwatchActiveState
import com.baverika.r_journal.data.local.entity.StopwatchActivityType
import com.baverika.r_journal.data.local.entity.StopwatchLap
import com.baverika.r_journal.data.local.entity.StopwatchSession
import com.baverika.r_journal.data.local.entity.StopwatchSessionStatus
import com.baverika.r_journal.data.local.entity.StopwatchSessionWithLaps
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

        override suspend fun getCompletedSessionsSync(): List<StopwatchSession> =
            sessionsFlow.value.values
                .filter { it.status == StopwatchSessionStatus.COMPLETED }
                .sortedByDescending { it.startedAt }

        override suspend fun getCompletedSessionLapsSync(): List<StopwatchLap> {
            val completedIds = sessionsFlow.value.values
                .filter { it.status == StopwatchSessionStatus.COMPLETED }
                .map { it.id }
                .toSet()
            return lapsFlow.value
                .filter { it.sessionId in completedIds }
                .sortedWith(compareBy<StopwatchLap> { it.recordedAt }.thenBy { it.lapNumber })
        }

        override fun observeCompletedSessionLaps(): Flow<List<StopwatchLap>> =
            sessionsFlow.map { map ->
                val completedIds = map.values
                    .filter { it.status == StopwatchSessionStatus.COMPLETED }
                    .map { it.id }
                    .toSet()
                lapsFlow.value
                    .filter { it.sessionId in completedIds }
                    .sortedWith(compareBy<StopwatchLap> { it.recordedAt }.thenBy { it.lapNumber })
            }

        override suspend fun insertSessions(sessions: List<StopwatchSession>) {
            val map = sessionsFlow.value.toMutableMap()
            sessions.forEach { map[it.id] = it }
            sessionsFlow.value = map
        }

        override suspend fun insertLaps(laps: List<StopwatchLap>) {
            val byId = lapsFlow.value.associateBy { it.id }.toMutableMap()
            laps.forEach { byId[it.id] = it }
            lapsFlow.value = byId.values.toList()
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
        val repo = StopwatchRepository(dao, engine)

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
        val repo = StopwatchRepository(dao, engine)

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
        val repo1 = StopwatchRepository(dao, engine)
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
        val repo2 = StopwatchRepository(dao, engine)
        val noRebootSnapshot = repo2.ensureRestored()
        assertFalse(noRebootSnapshot.recoveredFromReboot)
        assertTrue(noRebootSnapshot.activeState!!.isRunning)
        assertEquals(30_000L, repo2.calculateCurrentElapsed(noRebootSnapshot.activeState))

        // Case 2: Device reboots! elapsedRealtime resets to 1_200L and bootCount becomes 11
        elapsed = 1_200L
        bootCount = 11
        wall += 3_600_000L // 1 hour offline
        val repo3 = StopwatchRepository(dao, engine)
        val rebootSnapshot = repo3.ensureRestored()
        assertTrue(rebootSnapshot.recoveredFromReboot)
        assertNotNull(rebootSnapshot.activeState)
        assertFalse(rebootSnapshot.activeState!!.isRunning)
        // Recovered safely at last background checkpoint (20_000L), never negative or 1h inflated
        assertEquals(20_000L, rebootSnapshot.activeState!!.accumulatedMillis)
        assertEquals(1, dao.getLapsForSessionSync(rebootSnapshot.activeState!!.sessionId).size)
    }

    @Test
    fun stopwatchViewModel_preventsActivitySwitch_autoSavesOnReset_andSupportsDialTap() = runTest {
        var elapsed = 1_000L
        var wall = 1_765_000_000_000L
        val dao = FakeStopwatchDao()
        val engine = StopwatchEngine({ elapsed }, { wall }, { 1 })
        val repo = StopwatchRepository(dao, engine)
        val vm = StopwatchViewModel(repo)
        val emittedEvents = mutableListOf<String>()
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect {}
        }
        val eventsJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.events.collect { emittedEvents.add(it) }
        }
        runCurrent()

        // Switch allowed when IDLE
        vm.selectActivity(StopwatchActivityType.MEDITATION)
        runCurrent()
        assertEquals(StopwatchActivityType.MEDITATION, vm.uiState.value.selectedActivity)

        // Dial tap starts timing
        vm.onDialTap()
        runCurrent()
        assertEquals(StopwatchUiStatus.RUNNING, vm.uiState.value.status)

        // Switch blocked while RUNNING + emits feedback hint
        vm.selectActivity(StopwatchActivityType.PLANK)
        runCurrent()
        assertEquals(StopwatchActivityType.MEDITATION, vm.uiState.value.selectedActivity)
        assertTrue(emittedEvents.contains("Reset stopwatch to switch activity"))

        // Dial tap pauses while RUNNING
        elapsed += 4_000L
        vm.onDialTap()
        runCurrent()
        assertEquals(StopwatchUiStatus.PAUSED, vm.uiState.value.status)
        assertEquals(4_000L, vm.uiState.value.elapsedMillis)

        // Switch still blocked while PAUSED
        vm.selectActivity(StopwatchActivityType.PLANK)
        runCurrent()
        assertEquals(StopwatchActivityType.MEDITATION, vm.uiState.value.selectedActivity)

        // Dial tap resumes while PAUSED
        vm.onDialTap()
        runCurrent()
        assertEquals(StopwatchUiStatus.RUNNING, vm.uiState.value.status)

        // Reset while RUNNING immediately saves live elapsed duration and resets to IDLE (no dialog)
        elapsed += 2_500L
        vm.onResetClick()
        runCurrent()
        assertEquals(StopwatchUiStatus.IDLE, vm.uiState.value.status)
        assertTrue(emittedEvents.contains("Session saved to history"))

        val completed = repo.completedSessions.first()
        assertEquals(1, completed.size)
        assertEquals(StopwatchActivityType.MEDITATION, completed.first().activityType)
        assertEquals(6_500L, completed.first().durationMillis)
        eventsJob.cancel()
        collectJob.cancel()
    }

    @Test
    fun istFormatting_historyFilters_andDashboardSummaries() = runTest {
        val ist = ZoneId.of("Asia/Kolkata")
        // Reference "now": 11 Dec 2026 22:22 IST (Friday)
        val nowIst = ZonedDateTime.of(2026, 12, 11, 22, 22, 0, 0, ist)
        val nowUtc = nowIst.toInstant().toEpochMilli()

        assertEquals("11 Dec 2026", StopwatchEngine.formatIstDate(nowUtc))
        assertEquals("22:22 IST", StopwatchEngine.formatIstTime(nowUtc))
        assertEquals("01:02:03.04", StopwatchEngine.formatStopwatchTime(3_723_045L))

        val dao = FakeStopwatchDao()
        val engine = StopwatchEngine({ 0L }, { nowUtc }, { 1 })
        val repo = StopwatchRepository(dao, engine)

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
        assertEquals(90_000L, allState.plankStats.highestLapMillis)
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

    @Test
    fun stopwatchViewModel_tracksCurrentLapAndKeepScreenOnPreference() = runTest {
        var elapsed = 5_000L
        var wall = 1_765_000_000_000L
        var persistedKeepScreenOn = true
        val dao = FakeStopwatchDao()
        val engine = StopwatchEngine({ elapsed }, { wall }, { 1 })
        val repo = StopwatchRepository(dao, engine)
        val vm = StopwatchViewModel(
            repository = repo,
            initialKeepScreenOn = persistedKeepScreenOn,
            onKeepScreenOnChanged = { persistedKeepScreenOn = it }
        )
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect {}
        }
        runCurrent()

        assertTrue(vm.uiState.value.keepScreenOn)
        vm.toggleKeepScreenOn()
        runCurrent()
        assertFalse(vm.uiState.value.keepScreenOn)
        assertFalse(persistedKeepScreenOn)

        // With 0 laps, currentLapElapsedMillis is 0
        vm.onStartClick()
        runCurrent()
        elapsed += 10_000L
        runCurrent()
        assertEquals(0L, vm.uiState.value.currentLapElapsedMillis)

        // Record lap 1 at 10s, advance +4.5s, pause -> current lap must be 4.5s
        vm.onLapClick()
        runCurrent()
        elapsed += 4_500L
        vm.onPauseClick()
        runCurrent()
        assertEquals(14_500L, vm.uiState.value.elapsedMillis)
        assertEquals(4_500L, vm.uiState.value.currentLapElapsedMillis)
        collectJob.cancel()
    }

    @Test
    fun exportAndImportHelpers_preserveCompletedSessionsAndLapsSafely() = runTest {
        val dao = FakeStopwatchDao()
        val engine = StopwatchEngine({ 0L }, { 1_765_000_000_000L }, { 1 })
        val repo = StopwatchRepository(dao, engine)

        val validSession = StopwatchSession(
            id = "exp-1",
            activityType = StopwatchActivityType.PLANK,
            startedAt = 1_765_000_000_000L,
            endedAt = 1_765_000_045_000L,
            durationMillis = 45_000L,
            status = StopwatchSessionStatus.COMPLETED
        )
        val zeroDurationSession = StopwatchSession(
            id = "exp-empty",
            activityType = StopwatchActivityType.MEDITATION,
            startedAt = 1_765_000_000_000L,
            endedAt = 1_765_000_000_000L,
            durationMillis = 0L,
            status = StopwatchSessionStatus.COMPLETED
        )
        val validLap = StopwatchLap(
            id = "lap-exp-1",
            sessionId = "exp-1",
            lapNumber = 1,
            splitMillis = 20_000L,
            totalElapsedMillis = 20_000L,
            recordedAt = 1_765_000_020_000L
        )
        val orphanLap = StopwatchLap(
            id = "lap-orphan",
            sessionId = "exp-empty",
            lapNumber = 1,
            splitMillis = 5_000L,
            totalElapsedMillis = 5_000L,
            recordedAt = 1_765_000_005_000L
        )

        repo.importCompletedSessions(
            sessions = listOf(validSession, zeroDurationSession),
            laps = listOf(validLap, orphanLap)
        )

        val exportedSessions = repo.getCompletedSessionsSync()
        val exportedLaps = repo.getCompletedSessionLapsSync()

        assertEquals(1, exportedSessions.size)
        assertEquals("exp-1", exportedSessions.first().id)
        assertEquals(1, exportedLaps.size)
        assertEquals("lap-exp-1", exportedLaps.first().id)
    }

    @Test
    fun computeHistoryStats_tracksHighestLapWithZeroLapSessionFallback() = runTest {
        val ist = ZoneId.of("Asia/Kolkata")
        val baseUtc = ZonedDateTime.of(2026, 12, 12, 9, 0, 0, 0, ist).toInstant().toEpochMilli()
        val dao = FakeStopwatchDao()
        val engine = StopwatchEngine({ 0L }, { baseUtc }, { 1 })
        val repo = StopwatchRepository(dao, engine)

        // Plank session 1: 120s total, with two laps (40s and 75s) -> max lap = 75s
        dao.insertSession(
            StopwatchSession(
                id = "p-lapped",
                activityType = StopwatchActivityType.PLANK,
                startedAt = baseUtc,
                endedAt = baseUtc + 120_000L,
                durationMillis = 120_000L,
                status = StopwatchSessionStatus.COMPLETED
            )
        )
        dao.insertLaps(
            listOf(
                StopwatchLap(
                    id = "l1",
                    sessionId = "p-lapped",
                    lapNumber = 1,
                    splitMillis = 40_000L,
                    totalElapsedMillis = 40_000L,
                    recordedAt = baseUtc + 40_000L
                ),
                StopwatchLap(
                    id = "l2",
                    sessionId = "p-lapped",
                    lapNumber = 2,
                    splitMillis = 75_000L,
                    totalElapsedMillis = 115_000L,
                    recordedAt = baseUtc + 115_000L
                )
            )
        )

        // Plank session 2: 95s total, 0 recorded laps -> treated as single 95s lap -> beats 75s
        dao.insertSession(
            StopwatchSession(
                id = "p-unlapped",
                activityType = StopwatchActivityType.PLANK,
                startedAt = baseUtc + 200_000L,
                endedAt = baseUtc + 295_000L,
                durationMillis = 95_000L,
                status = StopwatchSessionStatus.COMPLETED
            )
        )

        // Meditation session: 600s total, laps (250s and 350s) -> max lap = 350s (not 600s)
        dao.insertSession(
            StopwatchSession(
                id = "m-lapped",
                activityType = StopwatchActivityType.MEDITATION,
                startedAt = baseUtc + 400_000L,
                endedAt = baseUtc + 1_000_000L,
                durationMillis = 600_000L,
                status = StopwatchSessionStatus.COMPLETED
            )
        )
        dao.insertLaps(
            listOf(
                StopwatchLap(
                    id = "ml1",
                    sessionId = "m-lapped",
                    lapNumber = 1,
                    splitMillis = 250_000L,
                    totalElapsedMillis = 250_000L,
                    recordedAt = baseUtc + 650_000L
                ),
                StopwatchLap(
                    id = "ml2",
                    sessionId = "m-lapped",
                    lapNumber = 2,
                    splitMillis = 350_000L,
                    totalElapsedMillis = 600_000L,
                    recordedAt = baseUtc + 1_000_000L
                )
            )
        )

        val historyVm = StopwatchHistoryViewModel(repo) { baseUtc + 1_100_000L }
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            historyVm.uiState.collect {}
        }
        advanceUntilIdle()

        val state = historyVm.uiState.value
        assertEquals(215_000L, state.plankStats.totalDurationMillis)
        assertEquals(95_000L, state.plankStats.highestLapMillis)
        assertEquals(600_000L, state.meditationStats.totalDurationMillis)
        assertEquals(350_000L, state.meditationStats.highestLapMillis)

        collectJob.cancel()
    }
}
