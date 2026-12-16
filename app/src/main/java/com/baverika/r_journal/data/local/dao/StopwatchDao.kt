package com.baverika.r_journal.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.baverika.r_journal.data.local.entity.StopwatchActiveState
import com.baverika.r_journal.data.local.entity.StopwatchLap
import com.baverika.r_journal.data.local.entity.StopwatchSession
import com.baverika.r_journal.data.local.entity.StopwatchSessionStatus
import com.baverika.r_journal.data.local.entity.StopwatchSessionWithLaps
import kotlinx.coroutines.flow.Flow

@Dao
interface StopwatchDao {

    @Query("SELECT * FROM stopwatch_active_state WHERE id = 1 LIMIT 1")
    suspend fun getActiveState(): StopwatchActiveState?

    @Query("SELECT * FROM stopwatch_active_state WHERE id = 1 LIMIT 1")
    fun observeActiveState(): Flow<StopwatchActiveState?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertActiveState(state: StopwatchActiveState)

    @Query("DELETE FROM stopwatch_active_state")
    suspend fun clearActiveState()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: StopwatchSession)

    @Update
    suspend fun updateSession(session: StopwatchSession)

    @Query("SELECT * FROM stopwatch_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getSessionById(sessionId: String): StopwatchSession?

    @Query("UPDATE stopwatch_sessions SET status = :status, durationMillis = :durationMillis, endedAt = :endedAt WHERE id = :sessionId")
    suspend fun updateSessionProgress(
        sessionId: String,
        status: StopwatchSessionStatus,
        durationMillis: Long,
        endedAt: Long = 0L
    )

    @Query("DELETE FROM stopwatch_sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLap(lap: StopwatchLap)

    @Query("SELECT * FROM stopwatch_laps WHERE sessionId = :sessionId ORDER BY lapNumber DESC")
    fun observeLapsForSession(sessionId: String): Flow<List<StopwatchLap>>

    @Query("SELECT * FROM stopwatch_laps WHERE sessionId = :sessionId ORDER BY lapNumber DESC")
    suspend fun getLapsForSessionSync(sessionId: String): List<StopwatchLap>

    @Query("SELECT * FROM stopwatch_sessions WHERE status = 'COMPLETED' ORDER BY startedAt DESC")
    fun observeCompletedSessions(): Flow<List<StopwatchSession>>

    @Query("SELECT * FROM stopwatch_sessions WHERE status = 'COMPLETED' ORDER BY startedAt DESC")
    suspend fun getCompletedSessionsSync(): List<StopwatchSession>

    @Query(
        """
        SELECT l.* FROM stopwatch_laps l
        INNER JOIN stopwatch_sessions s ON l.sessionId = s.id
        WHERE s.status = 'COMPLETED'
        ORDER BY l.recordedAt ASC, l.lapNumber ASC
        """
    )
    fun observeCompletedSessionLaps(): Flow<List<StopwatchLap>>

    @Query(
        """
        SELECT l.* FROM stopwatch_laps l
        INNER JOIN stopwatch_sessions s ON l.sessionId = s.id
        WHERE s.status = 'COMPLETED'
        ORDER BY l.recordedAt ASC, l.lapNumber ASC
        """
    )
    suspend fun getCompletedSessionLapsSync(): List<StopwatchLap>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessions(sessions: List<StopwatchSession>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLaps(laps: List<StopwatchLap>)

    @Transaction
    suspend fun importCompletedSessionsWithLaps(
        sessions: List<StopwatchSession>,
        laps: List<StopwatchLap>
    ) {
        if (sessions.isEmpty()) return
        insertSessions(sessions)
        if (laps.isNotEmpty()) {
            insertLaps(laps)
        }
    }

    @Query("SELECT * FROM stopwatch_sessions WHERE status != 'COMPLETED' ORDER BY startedAt DESC LIMIT 1")
    suspend fun getLatestUnfinishedSession(): StopwatchSession?

    @Transaction
    @Query("SELECT * FROM stopwatch_sessions WHERE id = :sessionId LIMIT 1")
    fun observeSessionWithLaps(sessionId: String): Flow<StopwatchSessionWithLaps?>

    @Transaction
    @Query("SELECT * FROM stopwatch_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getSessionWithLapsSync(sessionId: String): StopwatchSessionWithLaps?

    @Transaction
    suspend fun startSessionTransaction(
        session: StopwatchSession,
        activeState: StopwatchActiveState
    ) {
        insertSession(session)
        upsertActiveState(activeState)
    }

    @Transaction
    suspend fun pauseOrResumeTransaction(
        sessionId: String,
        status: StopwatchSessionStatus,
        accumulatedMillis: Long,
        activeState: StopwatchActiveState
    ) {
        updateSessionProgress(
            sessionId = sessionId,
            status = status,
            durationMillis = accumulatedMillis,
            endedAt = 0L
        )
        upsertActiveState(activeState)
    }

    @Transaction
    suspend fun archiveSessionTransaction(
        sessionId: String,
        endedAt: Long,
        totalDurationMillis: Long
    ) {
        if (totalDurationMillis > 0L) {
            updateSessionProgress(
                sessionId = sessionId,
                status = StopwatchSessionStatus.COMPLETED,
                durationMillis = totalDurationMillis,
                endedAt = endedAt
            )
        } else {
            deleteSessionById(sessionId)
        }
        clearActiveState()
    }

    @Transaction
    suspend fun discardSessionTransaction(sessionId: String) {
        deleteSessionById(sessionId)
        clearActiveState()
    }
}
