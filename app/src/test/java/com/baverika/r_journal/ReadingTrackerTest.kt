package com.baverika.r_journal

import com.baverika.r_journal.data.local.dao.ReadingDao
import com.baverika.r_journal.data.local.entity.BookEntity
import com.baverika.r_journal.data.local.entity.BookWithAttempts
import com.baverika.r_journal.data.local.entity.CompletedAttemptWithBook
import com.baverika.r_journal.data.local.entity.ReadingAttemptEntity
import com.baverika.r_journal.data.local.entity.ReadingStatus
import com.baverika.r_journal.repository.ReadingRepository
import com.baverika.r_journal.utils.ReadingStatisticsCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

class ReadingTrackerTest {

    private lateinit var fakeDao: FakeReadingDao
    private lateinit var repository: ReadingRepository

    @Before
    fun setup() {
        fakeDao = FakeReadingDao()
        repository = ReadingRepository(fakeDao)
    }

    @Test
    fun `add a new book creates BookEntity and initial READING attempt`() = runBlocking {
        val startDate = LocalDate.of(2026, 12, 1)
        val bookId = repository.addBook("Dune", "Frank Herbert", startDate)

        val books = repository.allBooksWithAttempts.first()
        assertEquals(1, books.size)
        assertEquals("Dune", books[0].book.title)
        assertEquals("Frank Herbert", books[0].book.author)
        assertEquals(1, books[0].attempts.size)
        assertEquals(ReadingStatus.READING, books[0].currentStatus)
        assertEquals(startDate.toEpochDay(), books[0].attempts[0].startDate)
        assertNull(books[0].attempts[0].completionDate)
        assertEquals(bookId, books[0].book.id)
    }

    @Test
    fun `multiple books can remain in READING state simultaneously`() = runBlocking {
        repository.addBook("Book One", "Author A", LocalDate.of(2026, 12, 1))
        repository.addBook("Book Two", "Author B", LocalDate.of(2026, 12, 5))

        val books = repository.allBooksWithAttempts.first()
        assertEquals(2, books.size)
        assertTrue(books.all { it.currentStatus == ReadingStatus.READING })

        val stats = ReadingStatisticsCalculator.calculate(books, 2026, 2026)
        assertEquals(2, stats.currentlyReadingCount)
    }

    @Test
    fun `complete a book and calculate reading duration correctly`() = runBlocking {
        val start = LocalDate.of(2026, 12, 1)
        val end = LocalDate.of(2026, 12, 11)
        repository.addBook("1984", "George Orwell", start)

        val attemptId = repository.allBooksWithAttempts.first()[0].attempts[0].id
        repository.markAsCompleted(attemptId, end, today = LocalDate.of(2026, 12, 21))

        val book = repository.allBooksWithAttempts.first()[0]
        assertEquals(ReadingStatus.COMPLETED, book.currentStatus)
        assertEquals(end.toEpochDay(), book.latestAttempt?.completionDate)

        val duration = ReadingStatisticsCalculator.calculateDurationDays(start.toEpochDay(), end.toEpochDay())
        assertEquals(10L, duration)
    }

    @Test
    fun `book completed in Jan 2027 after starting in Dec 2026 belongs to 2027 stats`() = runBlocking {
        repository.addBook("Project Hail Mary", "Andy Weir", LocalDate.of(2026, 12, 20))
        val attemptId = repository.allBooksWithAttempts.first()[0].attempts[0].id
        repository.markAsCompleted(
            attemptId,
            LocalDate.of(2027, 1, 5),
            today = LocalDate.of(2027, 1, 10)
        )

        val books = repository.allBooksWithAttempts.first()
        val stats2026 = ReadingStatisticsCalculator.calculate(books, 2026, 2027)
        val stats2027 = ReadingStatisticsCalculator.calculate(books, 2027, 2027)

        assertEquals(0, stats2026.uniqueBooksCompleted)
        assertEquals(0, stats2026.totalCompletedReads)
        assertEquals(1, stats2027.uniqueBooksCompleted)
        assertEquals(1, stats2027.totalCompletedReads)
        assertEquals(16L, stats2027.longestDurationDays)
    }

    @Test
    fun `start rereading preserves previous attempts and does not duplicate BookEntity`() = runBlocking {
        val bookId = repository.addBook("The Hobbit", "J.R.R. Tolkien", LocalDate.of(2026, 1, 1))
        val firstAttemptId = repository.allBooksWithAttempts.first()[0].attempts[0].id
        repository.markAsCompleted(firstAttemptId, LocalDate.of(2026, 1, 10), LocalDate.of(2026, 12, 21))

        repository.startRereading(bookId, LocalDate.of(2026, 12, 1))

        val books = repository.allBooksWithAttempts.first()
        assertEquals(1, books.size)
        assertEquals(2, books[0].attempts.size)
        assertEquals(ReadingStatus.READING, books[0].currentStatus)
        assertEquals(ReadingStatus.COMPLETED, books[0].attempts[0].status)
    }

    @Test
    fun `unique completed books vs total completed reads and average duration`() = runBlocking {
        val book1 = repository.addBook("Book A", "Author A", LocalDate.of(2026, 1, 1))
        val attempt1 = repository.allBooksWithAttempts.first().first { it.book.id == book1 }.attempts[0].id
        repository.markAsCompleted(attempt1, LocalDate.of(2026, 1, 11), LocalDate.of(2026, 12, 21)) // 10 days

        // Reread Book A in same year
        val attempt2 = repository.startRereading(book1, LocalDate.of(2026, 2, 1))
        repository.markAsCompleted(attempt2, LocalDate.of(2026, 2, 21), LocalDate.of(2026, 12, 21)) // 20 days

        // Book B
        val book2 = repository.addBook("Book B", "Author B", LocalDate.of(2026, 3, 1))
        val attempt3 = repository.allBooksWithAttempts.first().first { it.book.id == book2 }.attempts[0].id
        repository.markAsCompleted(attempt3, LocalDate.of(2026, 3, 31), LocalDate.of(2026, 12, 21)) // 30 days

        val stats = ReadingStatisticsCalculator.calculate(repository.allBooksWithAttempts.first(), 2026, 2026)
        assertEquals(2, stats.uniqueBooksCompleted)
        assertEquals(3, stats.totalCompletedReads)
        assertEquals(20.0, stats.averageDaysToComplete!!, 0.01)
        assertEquals(10L, stats.shortestDurationDays)
        assertEquals(30L, stats.longestDurationDays)
    }

    @Test
    fun `edit reading dates and validate completion before start or in future`() = runBlocking {
        repository.addBook("Clean Code", "Robert Martin", LocalDate.of(2026, 5, 10))
        val attemptId = repository.allBooksWithAttempts.first()[0].attempts[0].id

        // Completion before start should fail
        var failedBeforeStart = false
        try {
            repository.markAsCompleted(attemptId, LocalDate.of(2026, 5, 5), LocalDate.of(2026, 12, 21))
        } catch (_: IllegalArgumentException) {
            failedBeforeStart = true
        }
        assertTrue(failedBeforeStart)

        // Future completion should fail
        var failedFuture = false
        try {
            repository.markAsCompleted(attemptId, LocalDate.of(2026, 12, 25), LocalDate.of(2026, 12, 21))
        } catch (_: IllegalArgumentException) {
            failedFuture = true
        }
        assertTrue(failedFuture)

        // Valid edit
        repository.updateAttemptDates(attemptId, LocalDate.of(2026, 5, 1), null, LocalDate.of(2026, 12, 21))
        val updated = repository.allBooksWithAttempts.first()[0].attempts[0]
        assertEquals(LocalDate.of(2026, 5, 1).toEpochDay(), updated.startDate)
    }

    @Test
    fun `undo completion returns attempt to READING`() = runBlocking {
        repository.addBook("Sapiens", "Yuval Noah Harari", LocalDate.of(2026, 6, 1))
        val attemptId = repository.allBooksWithAttempts.first()[0].attempts[0].id
        repository.markAsCompleted(attemptId, LocalDate.of(2026, 6, 15), LocalDate.of(2026, 12, 21))

        repository.undoCompletion(attemptId)

        val book = repository.allBooksWithAttempts.first()[0]
        assertEquals(ReadingStatus.READING, book.currentStatus)
        assertNull(book.latestAttempt?.completionDate)
    }

    @Test
    fun `delete book removes book and its associated attempts`() = runBlocking {
        repository.addBook("Temp Book", "Temp Author", LocalDate.of(2026, 7, 1))
        val book = repository.allBooksWithAttempts.first()[0].book

        repository.deleteBook(book)

        assertTrue(repository.allBooksWithAttempts.first().isEmpty())
        assertTrue(fakeDao.attempts.isEmpty())
    }

    @Test
    fun `empty library and statistics return zero counts and null durations`() {
        val stats = ReadingStatisticsCalculator.calculate(emptyList(), 2026, 2026)
        assertEquals(0, stats.uniqueBooksCompleted)
        assertEquals(0, stats.totalCompletedReads)
        assertEquals(0, stats.currentlyReadingCount)
        assertNull(stats.averageDaysToComplete)
        assertNull(stats.shortestDurationDays)
        assertNull(stats.longestDurationDays)
    }

    @Test
    fun `importBooksAndAttempts imports valid records and skips orphaned attempts`() = runBlocking {
        val booksToImport = listOf(
            BookEntity(id = 10L, title = "Dune", author = "Frank Herbert", createdAt = 1000L),
            BookEntity(id = 20L, title = "1984", author = "George Orwell", createdAt = 2000L)
        )
        val attemptsToImport = listOf(
            ReadingAttemptEntity(
                id = 100L,
                bookId = 10L,
                startDate = LocalDate.of(2026, 1, 1).toEpochDay(),
                completionDate = LocalDate.of(2026, 1, 15).toEpochDay(),
                status = ReadingStatus.COMPLETED
            ),
            ReadingAttemptEntity(
                id = 101L,
                bookId = 999L, // Orphaned attempt referencing missing book
                startDate = LocalDate.of(2026, 2, 1).toEpochDay(),
                completionDate = null,
                status = ReadingStatus.READING
            )
        )

        repository.importBooksAndAttempts(booksToImport, attemptsToImport)

        val importedBooks = repository.getAllBooksSync()
        val importedAttempts = repository.getAllAttemptsSync()
        assertEquals(2, importedBooks.size)
        assertEquals(1, importedAttempts.size)
        assertEquals(10L, importedAttempts[0].bookId)
    }

    private class FakeReadingDao : ReadingDao {
        private var nextBookId = 1L
        private var nextAttemptId = 1L
        val books = mutableListOf<BookEntity>()
        val attempts = mutableListOf<ReadingAttemptEntity>()
        private val state = MutableStateFlow<List<BookWithAttempts>>(emptyList())

        private fun emit() {
            state.value = books.map { book ->
                BookWithAttempts(
                    book = book,
                    attempts = attempts.filter { it.bookId == book.id }
                )
            }
        }

        override fun getAllBooksWithAttempts(): Flow<List<BookWithAttempts>> = state

        override fun getBookWithAttempts(bookId: Long): Flow<BookWithAttempts?> =
            state.map { list -> list.firstOrNull { it.book.id == bookId } }

        override suspend fun getBookById(bookId: Long): BookEntity? =
            books.firstOrNull { it.id == bookId }

        override fun getCompletedAttemptsWithBook(): Flow<List<CompletedAttemptWithBook>> =
            state.map { list ->
                list.flatMap { bwa ->
                    bwa.attempts
                        .filter { it.status == ReadingStatus.COMPLETED }
                        .map { CompletedAttemptWithBook(it, bwa.book) }
                }.sortedByDescending { it.attempt.completionDate ?: 0L }
            }

        override suspend fun getAttemptById(attemptId: Long): ReadingAttemptEntity? =
            attempts.firstOrNull { it.id == attemptId }

        override suspend fun getAllBooksSync(): List<BookEntity> = books.toList()

        override suspend fun getAllAttemptsSync(): List<ReadingAttemptEntity> = attempts.toList()

        override suspend fun insertBooks(books: List<BookEntity>) {
            books.forEach { incoming ->
                val idx = this.books.indexOfFirst { it.id == incoming.id }
                if (idx >= 0) this.books[idx] = incoming else this.books.add(incoming)
            }
            emit()
        }

        override suspend fun insertAttempts(attempts: List<ReadingAttemptEntity>) {
            attempts.forEach { incoming ->
                val idx = this.attempts.indexOfFirst { it.id == incoming.id }
                if (idx >= 0) this.attempts[idx] = incoming else this.attempts.add(incoming)
            }
            emit()
        }

        override suspend fun insertBook(book: BookEntity): Long {
            val id = nextBookId++
            books.add(book.copy(id = id))
            emit()
            return id
        }

        override suspend fun updateBook(book: BookEntity) {
            val idx = books.indexOfFirst { it.id == book.id }
            if (idx >= 0) books[idx] = book
            emit()
        }

        override suspend fun deleteBook(book: BookEntity) {
            books.removeAll { it.id == book.id }
            attempts.removeAll { it.bookId == book.id }
            emit()
        }

        override suspend fun insertAttempt(attempt: ReadingAttemptEntity): Long {
            val id = nextAttemptId++
            attempts.add(attempt.copy(id = id))
            emit()
            return id
        }

        override suspend fun updateAttempt(attempt: ReadingAttemptEntity) {
            val idx = attempts.indexOfFirst { it.id == attempt.id }
            if (idx >= 0) attempts[idx] = attempt
            emit()
        }
    }
}
