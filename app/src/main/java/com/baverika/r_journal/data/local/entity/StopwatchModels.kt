package com.baverika.r_journal.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import java.util.UUID

enum class StopwatchActivityType(val displayName: String) {
    PLANK("Plank"),
    MEDITATION("Meditation");

    companion object {
        fun fromString(value: String?): StopwatchActivityType {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: PLANK
        }
    }
}

enum class StopwatchSessionStatus {
    ACTIVE,
    PAUSED,
    COMPLETED;

    companion object {
        fun fromString(value: String?): StopwatchSessionStatus {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: COMPLETED
        }
    }
}

@Entity(
    tableName = "stopwatch_sessions",
    indices = [
        Index(value = ["status"]),
        Index(value = ["activityType", "startedAt"])
    ]
)
data class StopwatchSession(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val activityType: StopwatchActivityType,
    val startedAt: Long,
    val endedAt: Long = 0L,
    val durationMillis: Long = 0L,
    val status: StopwatchSessionStatus = StopwatchSessionStatus.ACTIVE
)

@Entity(
    tableName = "stopwatch_laps",
    foreignKeys = [
        ForeignKey(
            entity = StopwatchSession::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["sessionId"])
    ]
)
data class StopwatchLap(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val sessionId: String,
    val lapNumber: Int,
    val splitMillis: Long,
    val totalElapsedMillis: Long,
    val recordedAt: Long
)

@Entity(tableName = "stopwatch_active_state")
data class StopwatchActiveState(
    @PrimaryKey
    val id: Int = SINGLETON_ID,
    val sessionId: String,
    val activityType: StopwatchActivityType,
    val isRunning: Boolean,
    val accumulatedMillis: Long,
    val lastStartElapsedRealtimeMillis: Long,
    val lastStartWallClockMillis: Long,
    val lastCheckpointWallClockMillis: Long,
    val bootCount: Int,
    val startedAtWallClockMillis: Long
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}

data class StopwatchSessionWithLaps(
    @Embedded val session: StopwatchSession,
    @Relation(
        parentColumn = "id",
        entityColumn = "sessionId"
    )
    val laps: List<StopwatchLap>
)
