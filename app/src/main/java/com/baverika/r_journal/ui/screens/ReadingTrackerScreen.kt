package com.baverika.r_journal.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.baverika.r_journal.data.local.entity.BookWithAttempts
import com.baverika.r_journal.data.local.entity.CompletedAttemptWithBook
import com.baverika.r_journal.data.local.entity.ReadingStatus
import com.baverika.r_journal.ui.components.EmptyState
import com.baverika.r_journal.ui.theme.LocalDesignTokens
import com.baverika.r_journal.ui.viewmodel.LibraryFilter
import com.baverika.r_journal.ui.viewmodel.ReadingViewModel
import com.baverika.r_journal.utils.ReadingStatistics
import com.baverika.r_journal.utils.ReadingStatisticsCalculator
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class ReadingTab(val label: String) {
    LIBRARY("Library"),
    STATISTICS("Statistics"),
    HISTORY("History")
}

private val readingDateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())

internal fun formatEpochDay(epochDay: Long): String =
    LocalDate.ofEpochDay(epochDay).format(readingDateFormatter)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReadingTrackerScreen(
    viewModel: ReadingViewModel,
    onBack: () -> Unit,
    onBookClick: (Long) -> Unit
) {
    var selectedTab by remember { mutableStateOf(ReadingTab.LIBRARY) }
    var showAddBookDialog by remember { mutableStateOf(false) }

    val filteredBooks by viewModel.filteredBooks.collectAsState()
    val selectedFilter by viewModel.selectedFilter.collectAsState()
    val statistics by viewModel.statistics.collectAsState()
    val history by viewModel.readingHistory.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(errorMessage) {
        errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Reading Tracker",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            if (selectedTab == ReadingTab.LIBRARY) {
                FloatingActionButton(
                    onClick = { showAddBookDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Book")
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TabRow(
                selectedTabIndex = selectedTab.ordinal,
                containerColor = MaterialTheme.colorScheme.background
            ) {
                ReadingTab.entries.forEach { tab ->
                    Tab(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        text = {
                            Text(
                                text = tab.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }

            when (selectedTab) {
                ReadingTab.LIBRARY -> LibraryTabContent(
                    books = filteredBooks,
                    selectedFilter = selectedFilter,
                    onFilterSelected = viewModel::setFilter,
                    onBookClick = onBookClick,
                    onAddBookClick = { showAddBookDialog = true }
                )

                ReadingTab.STATISTICS -> StatisticsTabContent(
                    statistics = statistics,
                    onYearSelected = viewModel::setSelectedYear
                )

                ReadingTab.HISTORY -> HistoryTabContent(
                    history = history,
                    onBookClick = onBookClick
                )
            }
        }
    }

    if (showAddBookDialog) {
        AddBookDialog(
            onDismiss = { showAddBookDialog = false },
            onSave = { title, author, startDate ->
                viewModel.addBook(title, author, startDate) {
                    showAddBookDialog = false
                }
            }
        )
    }
}

@Composable
private fun LibraryTabContent(
    books: List<BookWithAttempts>,
    selectedFilter: LibraryFilter,
    onFilterSelected: (LibraryFilter) -> Unit,
    onBookClick: (Long) -> Unit,
    onAddBookClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(LibraryFilter.entries) { filter ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { onFilterSelected(filter) },
                    label = { Text(filter.label) }
                )
            }
        }

        if (books.isEmpty()) {
            val emptyMessage = when (selectedFilter) {
                LibraryFilter.CURRENTLY_READING -> "No books currently being read. Tap + to start one."
                LibraryFilter.COMPLETED -> "No completed books yet. Keep reading!"
                LibraryFilter.ALL -> "Your library is empty. Add your first book to begin tracking."
            }
            EmptyState(
                icon = Icons.AutoMirrored.Filled.MenuBook,
                title = "No Books Found",
                message = emptyMessage,
                actionLabel = "Add Book",
                onActionClick = onAddBookClick
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(books, key = { it.book.id }) { item ->
                    BookListCard(
                        item = item,
                        onClick = { onBookClick(item.book.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun BookListCard(
    item: BookWithAttempts,
    onClick: () -> Unit
) {
    val tokens = LocalDesignTokens.current
    val latest = item.latestAttempt
    val isReading = item.currentStatus == ReadingStatus.READING

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(tokens.cardRadius),
        colors = CardDefaults.cardColors(containerColor = tokens.cardContainer),
        border = tokens.strokeSubtle
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = item.book.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.book.author,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                StatusBadge(status = item.currentStatus)
            }

            if (latest != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Started: ${formatEpochDay(latest.startDate)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!isReading && latest.completionDate != null) {
                        Text(
                            text = "Finished: ${formatEpochDay(latest.completionDate)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun StatusBadge(status: ReadingStatus) {
    val isReading = status == ReadingStatus.READING
    val bgColor = if (isReading) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
    } else {
        Color(0xFF2E7D32).copy(alpha = 0.18f)
    }
    val textColor = if (isReading) {
        MaterialTheme.colorScheme.primary
    } else {
        Color(0xFF66BB6A)
    }
    val label = if (isReading) "Reading" else "Completed"

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .border(1.dp, textColor.copy(alpha = 0.35f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = textColor
        )
    }
}

@Composable
private fun StatisticsTabContent(
    statistics: ReadingStatistics,
    onYearSelected: (Int) -> Unit
) {
    val tokens = LocalDesignTokens.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(statistics.availableYears) { year ->
                FilterChip(
                    selected = year == statistics.selectedYear,
                    onClick = { onYearSelected(year) },
                    label = { Text(year.toString()) }
                )
            }
        }

        if (statistics.totalCompletedReads == 0 && statistics.currentlyReadingCount == 0) {
            EmptyState(
                icon = Icons.Default.BarChart,
                title = "No Reading Activity",
                message = "No completed reads or active books recorded for ${statistics.selectedYear}."
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatCard(
                            title = "Unique Books",
                            value = statistics.uniqueBooksCompleted.toString(),
                            subtitle = "Completed in ${statistics.selectedYear}",
                            modifier = Modifier.weight(1f),
                            containerColor = tokens.cardContainer,
                            border = tokens.strokeSubtle,
                            radius = tokens.cardRadius
                        )
                        StatCard(
                            title = "Total Reads",
                            value = statistics.totalCompletedReads.toString(),
                            subtitle = "Includes rereads",
                            modifier = Modifier.weight(1f),
                            containerColor = tokens.cardContainer,
                            border = tokens.strokeSubtle,
                            radius = tokens.cardRadius
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatCard(
                            title = "Average Days",
                            value = statistics.averageDaysToComplete?.let {
                                String.format(Locale.getDefault(), "%.1f", it)
                            } ?: "—",
                            subtitle = "Per completed read",
                            modifier = Modifier.weight(1f),
                            containerColor = tokens.cardContainer,
                            border = tokens.strokeSubtle,
                            radius = tokens.cardRadius
                        )
                        StatCard(
                            title = "Currently Reading",
                            value = statistics.currentlyReadingCount.toString(),
                            subtitle = "Active books now",
                            modifier = Modifier.weight(1f),
                            containerColor = tokens.cardContainer,
                            border = tokens.strokeSubtle,
                            radius = tokens.cardRadius
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatCard(
                            title = "Shortest Read",
                            value = statistics.shortestDurationDays?.let { "$it days" } ?: "—",
                            subtitle = "Fastest in ${statistics.selectedYear}",
                            modifier = Modifier.weight(1f),
                            containerColor = tokens.cardContainer,
                            border = tokens.strokeSubtle,
                            radius = tokens.cardRadius
                        )
                        StatCard(
                            title = "Longest Read",
                            value = statistics.longestDurationDays?.let { "$it days" } ?: "—",
                            subtitle = "Slowest in ${statistics.selectedYear}",
                            modifier = Modifier.weight(1f),
                            containerColor = tokens.cardContainer,
                            border = tokens.strokeSubtle,
                            radius = tokens.cardRadius
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    containerColor: Color,
    border: androidx.compose.foundation.BorderStroke,
    radius: androidx.compose.ui.unit.Dp
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(radius),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = border
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun HistoryTabContent(
    history: List<CompletedAttemptWithBook>,
    onBookClick: (Long) -> Unit
) {
    val tokens = LocalDesignTokens.current

    if (history.isEmpty()) {
        EmptyState(
            icon = Icons.Default.History,
            title = "No Reading History",
            message = "Completed reading attempts will appear here in reverse chronological order."
        )
    } else {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(history, key = { it.attempt.id }) { item ->
                val completionDate = item.attempt.completionDate ?: item.attempt.startDate
                val daysTaken = ReadingStatisticsCalculator.calculateDurationDays(
                    item.attempt.startDate,
                    completionDate
                )

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onBookClick(item.book.id) },
                    shape = RoundedCornerShape(tokens.cardRadius),
                    colors = CardDefaults.cardColors(containerColor = tokens.cardContainer),
                    border = tokens.strokeSubtle
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = item.book.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.book.author,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = Color(0xFF66BB6A),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "$daysTaken ${if (daysTaken == 1L) "day" else "days"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Text(
                            text = "${formatEpochDay(item.attempt.startDate)} → ${formatEpochDay(completionDate)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddBookDialog(
    onDismiss: () -> Unit,
    onSave: (title: String, author: String, startDate: LocalDate) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var author by remember { mutableStateOf("") }
    var startDate by remember { mutableStateOf(LocalDate.now()) }
    var showDatePicker by remember { mutableStateOf(false) }

    val isValid = title.trim().isNotEmpty() && author.trim().isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Book") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Book Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = author,
                    onValueChange = { author = it },
                    label = { Text("Author Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarToday,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Start Date: ${startDate.format(readingDateFormatter)}")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, author, startDate) },
                enabled = isValid
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )

    if (showDatePicker) {
        ReadingDatePickerDialog(
            initialDate = startDate,
            onDismiss = { showDatePicker = false },
            onDateSelected = {
                startDate = it
                showDatePicker = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReadingDatePickerDialog(
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onDateSelected: (LocalDate) -> Unit
) {
    val initialMillis = initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = datePickerState.selectedDateMillis
                    if (millis != null) {
                        val selected = Instant.ofEpochMilli(millis)
                            .atZone(ZoneOffset.UTC)
                            .toLocalDate()
                        onDateSelected(selected)
                    } else {
                        onDismiss()
                    }
                }
            ) {
                Text("OK")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    ) {
        DatePicker(state = datePickerState)
    }
}
