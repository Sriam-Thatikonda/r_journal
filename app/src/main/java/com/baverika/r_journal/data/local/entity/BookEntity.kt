package com.baverika.r_journal.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

enum class ReadingStatus {
    READING,
    COMPLETED
}

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val author: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "reading_attempts",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["bookId"]),
        Index(value = ["status", "completionDate"])
    ]
)
data class ReadingAttemptEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val bookId: Long,
    val startDate: Long,
    val completionDate: Long? = null,
    val status: ReadingStatus = ReadingStatus.READING
)

data class BookWithAttempts(
    @Embedded val book: BookEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "bookId"
    )
    val attempts: List<ReadingAttemptEntity>
) {
    val latestAttempt: ReadingAttemptEntity?
        get() = attempts.maxWithOrNull(
            compareBy<ReadingAttemptEntity> { it.startDate }.thenBy { it.id }
        )

    val currentStatus: ReadingStatus
        get() = latestAttempt?.status ?: ReadingStatus.READING
}

data class CompletedAttemptWithBook(
    @Embedded val attempt: ReadingAttemptEntity,
    @Relation(
        parentColumn = "bookId",
        entityColumn = "id"
    )
    val book: BookEntity
)
