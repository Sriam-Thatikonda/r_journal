package com.baverika.r_journal.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.baverika.r_journal.data.local.entity.BookEntity
import com.baverika.r_journal.data.local.entity.BookWithAttempts
import com.baverika.r_journal.data.local.entity.CompletedAttemptWithBook
import com.baverika.r_journal.data.local.entity.ReadingAttemptEntity
import com.baverika.r_journal.data.local.entity.ReadingStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface ReadingDao {

    @Transaction
    @Query("SELECT * FROM books ORDER BY createdAt DESC, id DESC")
    fun getAllBooksWithAttempts(): Flow<List<BookWithAttempts>>

    @Transaction
    @Query("SELECT * FROM books WHERE id = :bookId")
    fun getBookWithAttempts(bookId: Long): Flow<BookWithAttempts?>

    @Query("SELECT * FROM books WHERE id = :bookId")
    suspend fun getBookById(bookId: Long): BookEntity?

    @Transaction
    @Query("SELECT * FROM reading_attempts WHERE status = 'COMPLETED' ORDER BY completionDate DESC, id DESC")
    fun getCompletedAttemptsWithBook(): Flow<List<CompletedAttemptWithBook>>

    @Query("SELECT * FROM reading_attempts WHERE id = :attemptId")
    suspend fun getAttemptById(attemptId: Long): ReadingAttemptEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBook(book: BookEntity): Long

    @Update
    suspend fun updateBook(book: BookEntity)

    @Delete
    suspend fun deleteBook(book: BookEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttempt(attempt: ReadingAttemptEntity): Long

    @Update
    suspend fun updateAttempt(attempt: ReadingAttemptEntity)

    @Query("SELECT * FROM books ORDER BY createdAt DESC, id DESC")
    suspend fun getAllBooksSync(): List<BookEntity>

    @Query("SELECT * FROM reading_attempts ORDER BY id ASC")
    suspend fun getAllAttemptsSync(): List<ReadingAttemptEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBooks(books: List<BookEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttempts(attempts: List<ReadingAttemptEntity>)

    @Transaction
    suspend fun importBooksAndAttempts(
        books: List<BookEntity>,
        attempts: List<ReadingAttemptEntity>
    ) {
        if (books.isNotEmpty()) {
            insertBooks(books)
        }
        if (attempts.isNotEmpty()) {
            val validBookIds = books.map { it.id }.toSet()
            val safeAttempts = attempts.filter { it.bookId in validBookIds }
            if (safeAttempts.isNotEmpty()) {
                insertAttempts(safeAttempts)
            }
        }
    }

    @Transaction
    suspend fun insertBookWithInitialAttempt(book: BookEntity, startDate: Long): Long {
        val bookId = insertBook(book)
        insertAttempt(
            ReadingAttemptEntity(
                bookId = bookId,
                startDate = startDate,
                completionDate = null,
                status = ReadingStatus.READING
            )
        )
        return bookId
    }
}
