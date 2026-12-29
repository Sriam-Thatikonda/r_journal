package com.baverika.r_journal.repository

import com.baverika.r_journal.data.local.dao.ReadingDao
import com.baverika.r_journal.data.local.entity.BookEntity
import com.baverika.r_journal.data.local.entity.BookWithAttempts
import com.baverika.r_journal.data.local.entity.CompletedAttemptWithBook
import com.baverika.r_journal.data.local.entity.ReadingAttemptEntity
import com.baverika.r_journal.data.local.entity.ReadingStatus
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

class ReadingRepository(private val readingDao: ReadingDao) {

    val allBooksWithAttempts: Flow<List<BookWithAttempts>> =
        readingDao.getAllBooksWithAttempts()

    val completedAttemptsWithBook: Flow<List<CompletedAttemptWithBook>> =
        readingDao.getCompletedAttemptsWithBook()

    fun getBookWithAttempts(bookId: Long): Flow<BookWithAttempts?> =
        readingDao.getBookWithAttempts(bookId)

    suspend fun addBook(
        title: String,
        author: String,
        startDate: LocalDate = LocalDate.now()
    ): Long {
        val trimmedTitle = title.trim()
        val trimmedAuthor = author.trim()
        require(trimmedTitle.isNotEmpty()) { "Book title cannot be empty" }
        require(trimmedAuthor.isNotEmpty()) { "Author name cannot be empty" }

        val book = BookEntity(
            title = trimmedTitle,
            author = trimmedAuthor
        )
        return readingDao.insertBookWithInitialAttempt(book, startDate.toEpochDay())
    }

    suspend fun updateBookDetails(bookId: Long, title: String, author: String) {
        val trimmedTitle = title.trim()
        val trimmedAuthor = author.trim()
        require(trimmedTitle.isNotEmpty()) { "Book title cannot be empty" }
        require(trimmedAuthor.isNotEmpty()) { "Author name cannot be empty" }

        val existing = readingDao.getBookById(bookId)
            ?: throw IllegalArgumentException("Book not found")
        readingDao.updateBook(
            existing.copy(
                title = trimmedTitle,
                author = trimmedAuthor
            )
        )
    }

    suspend fun markAsCompleted(
        attemptId: Long,
        completionDate: LocalDate = LocalDate.now(),
        today: LocalDate = LocalDate.now()
    ) {
        val attempt = readingDao.getAttemptById(attemptId)
            ?: throw IllegalArgumentException("Reading attempt not found")
        val startLocalDate = LocalDate.ofEpochDay(attempt.startDate)
        validateCompletionDate(startLocalDate, completionDate, today)

        readingDao.updateAttempt(
            attempt.copy(
                completionDate = completionDate.toEpochDay(),
                status = ReadingStatus.COMPLETED
            )
        )
    }

    suspend fun undoCompletion(attemptId: Long) {
        val attempt = readingDao.getAttemptById(attemptId)
            ?: throw IllegalArgumentException("Reading attempt not found")
        readingDao.updateAttempt(
            attempt.copy(
                completionDate = null,
                status = ReadingStatus.READING
            )
        )
    }

    suspend fun startRereading(
        bookId: Long,
        startDate: LocalDate = LocalDate.now()
    ): Long {
        readingDao.getBookById(bookId)
            ?: throw IllegalArgumentException("Book not found")
        return readingDao.insertAttempt(
            ReadingAttemptEntity(
                bookId = bookId,
                startDate = startDate.toEpochDay(),
                completionDate = null,
                status = ReadingStatus.READING
            )
        )
    }

    suspend fun updateAttemptDates(
        attemptId: Long,
        startDate: LocalDate,
        completionDate: LocalDate?,
        today: LocalDate = LocalDate.now()
    ) {
        val attempt = readingDao.getAttemptById(attemptId)
            ?: throw IllegalArgumentException("Reading attempt not found")

        if (attempt.status == ReadingStatus.COMPLETED) {
            val nonNullCompletion = completionDate
                ?: throw IllegalArgumentException("Completion date is required for completed attempts")
            validateCompletionDate(startDate, nonNullCompletion, today)
            readingDao.updateAttempt(
                attempt.copy(
                    startDate = startDate.toEpochDay(),
                    completionDate = nonNullCompletion.toEpochDay()
                )
            )
        } else {
            readingDao.updateAttempt(
                attempt.copy(
                    startDate = startDate.toEpochDay(),
                    completionDate = null
                )
            )
        }
    }

    suspend fun deleteBook(book: BookEntity) {
        readingDao.deleteBook(book)
    }

    suspend fun getAllBooksSync(): List<BookEntity> = readingDao.getAllBooksSync()

    suspend fun getAllAttemptsSync(): List<ReadingAttemptEntity> = readingDao.getAllAttemptsSync()

    suspend fun importBooksAndAttempts(
        books: List<BookEntity>,
        attempts: List<ReadingAttemptEntity>
    ) {
        readingDao.importBooksAndAttempts(books, attempts)
    }

    companion object {
        fun validateCompletionDate(
            startDate: LocalDate,
            completionDate: LocalDate,
            today: LocalDate = LocalDate.now()
        ) {
            require(!completionDate.isBefore(startDate)) {
                "Completion date cannot be before start date"
            }
            require(!completionDate.isAfter(today)) {
                "Completion date cannot be in the future"
            }
        }
    }
}
