package com.baverika.r_journal.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.baverika.r_journal.data.local.entity.BookEntity
import com.baverika.r_journal.data.local.entity.BookWithAttempts
import com.baverika.r_journal.data.local.entity.CompletedAttemptWithBook
import com.baverika.r_journal.data.local.entity.ReadingStatus
import com.baverika.r_journal.repository.ReadingRepository
import com.baverika.r_journal.utils.ReadingStatistics
import com.baverika.r_journal.utils.ReadingStatisticsCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class LibraryFilter(val label: String) {
    CURRENTLY_READING("Currently Reading"),
    COMPLETED("Completed"),
    ALL("All Books")
}

class ReadingViewModel(
    private val repository: ReadingRepository
) : ViewModel() {

    private val _selectedFilter = MutableStateFlow(LibraryFilter.CURRENTLY_READING)
    val selectedFilter: StateFlow<LibraryFilter> = _selectedFilter.asStateFlow()

    private val _selectedYear = MutableStateFlow(LocalDate.now().year)
    val selectedYear: StateFlow<Int> = _selectedYear.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    val allBooks: StateFlow<List<BookWithAttempts>> = repository.allBooksWithAttempts
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val filteredBooks: StateFlow<List<BookWithAttempts>> = combine(
        allBooks,
        _selectedFilter
    ) { books, filter ->
        when (filter) {
            LibraryFilter.CURRENTLY_READING -> books.filter { it.currentStatus == ReadingStatus.READING }
            LibraryFilter.COMPLETED -> books.filter { it.currentStatus == ReadingStatus.COMPLETED }
            LibraryFilter.ALL -> books
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val readingHistory: StateFlow<List<CompletedAttemptWithBook>> =
        repository.completedAttemptsWithBook
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )

    val statistics: StateFlow<ReadingStatistics> = combine(
        allBooks,
        _selectedYear
    ) { books, year ->
        ReadingStatisticsCalculator.calculate(books, year)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ReadingStatisticsCalculator.calculate(emptyList(), LocalDate.now().year)
    )

    fun getBookWithAttempts(bookId: Long): Flow<BookWithAttempts?> =
        repository.getBookWithAttempts(bookId)

    fun setFilter(filter: LibraryFilter) {
        _selectedFilter.value = filter
    }

    fun setSelectedYear(year: Int) {
        _selectedYear.value = year
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun addBook(title: String, author: String, startDate: LocalDate, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            try {
                repository.addBook(title, author, startDate)
                onSuccess()
            } catch (e: Exception) {
                _errorMessage.value = e.message ?: "Failed to add book"
            }
        }
    }

    fun updateBookDetails(bookId: Long, title: String, author: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            try {
                repository.updateBookDetails(bookId, title, author)
                onSuccess()
            } catch (e: Exception) {
                _errorMessage.value = e.message ?: "Failed to update book"
            }
        }
    }

    fun markAsCompleted(attemptId: Long, completionDate: LocalDate, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            try {
                repository.markAsCompleted(attemptId, completionDate)
                onSuccess()
            } catch (e: Exception) {
                _errorMessage.value = e.message ?: "Failed to mark book as completed"
            }
        }
    }

    fun undoCompletion(attemptId: Long) {
        viewModelScope.launch {
            try {
                repository.undoCompletion(attemptId)
            } catch (e: Exception) {
                _errorMessage.value = e.message ?: "Failed to undo completion"
            }
        }
    }

    fun startRereading(bookId: Long, startDate: LocalDate = LocalDate.now()) {
        viewModelScope.launch {
            try {
                repository.startRereading(bookId, startDate)
            } catch (e: Exception) {
                _errorMessage.value = e.message ?: "Failed to start rereading"
            }
        }
    }

    fun updateAttemptDates(
        attemptId: Long,
        startDate: LocalDate,
        completionDate: LocalDate?,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            try {
                repository.updateAttemptDates(attemptId, startDate, completionDate)
                onSuccess()
            } catch (e: Exception) {
                _errorMessage.value = e.message ?: "Failed to update dates"
            }
        }
    }

    fun deleteBook(book: BookEntity, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            try {
                repository.deleteBook(book)
                onSuccess()
            } catch (e: Exception) {
                _errorMessage.value = e.message ?: "Failed to delete book"
            }
        }
    }
}
