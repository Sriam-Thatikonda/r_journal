package com.baverika.r_journal.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.baverika.r_journal.data.local.entity.ReadingAttemptEntity
import com.baverika.r_journal.data.local.entity.ReadingStatus
import com.baverika.r_journal.ui.theme.LocalDesignTokens
import com.baverika.r_journal.ui.viewmodel.ReadingViewModel
import com.baverika.r_journal.utils.ReadingStatisticsCalculator
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookDetailsScreen(
    bookId: Long,
    viewModel: ReadingViewModel,
    onBack: () -> Unit
) {
    val bookWithAttempts by viewModel.getBookWithAttempts(bookId).collectAsState(initial = null)
    val errorMessage by viewModel.errorMessage.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var showCompleteDialog by remember { mutableStateOf(false) }
    var showEditBookDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var attemptToEdit by remember { mutableStateOf<ReadingAttemptEntity?>(null) }

    LaunchedEffect(errorMessage) {
        errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        val data = bookWithAttempts
        if (data == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        val tokens = LocalDesignTokens.current
        val latestAttempt = data.latestAttempt
        val isReading = data.currentStatus == ReadingStatus.READING
        val sortedAttempts = remember(data.attempts) {
            data.attempts.sortedWith(
                compareByDescending<ReadingAttemptEntity> { it.startDate }.thenByDescending { it.id }
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(tokens.cardRadius),
                    colors = CardDefaults.cardColors(containerColor = tokens.cardContainer),
                    border = tokens.strokeSubtle
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = data.book.title,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = data.book.author,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                StatusBadge(status = data.currentStatus)
                                Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                                    IconButton(
                                        onClick = { showEditBookDialog = true },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Edit Book",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { showDeleteConfirmDialog = true },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Delete Book",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = tokens.borderSubtle)

                        if (isReading && latestAttempt != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { showCompleteDialog = true },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Mark Completed")
                                }
                                OutlinedButton(
                                    onClick = { attemptToEdit = latestAttempt },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Default.CalendarToday,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Edit Start Date")
                                }
                            }
                        } else {
                            Button(
                                onClick = { viewModel.startRereading(data.book.id) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    Icons.Default.Replay,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Start Rereading")
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Reading Attempt History (${sortedAttempts.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            itemsIndexed(sortedAttempts, key = { _, a -> a.id }) { index, attempt ->
                val attemptNumber = sortedAttempts.size - index
                AttemptHistoryCard(
                    attemptNumber = attemptNumber,
                    attempt = attempt,
                    onEditDates = { attemptToEdit = attempt },
                    onUndoCompletion = { viewModel.undoCompletion(attempt.id) }
                )
            }
        }

        if (showCompleteDialog && latestAttempt != null) {
            CompleteBookDialog(
                startDate = LocalDate.ofEpochDay(latestAttempt.startDate),
                onDismiss = { showCompleteDialog = false },
                onConfirm = { completionDate ->
                    viewModel.markAsCompleted(latestAttempt.id, completionDate) {
                        showCompleteDialog = false
                    }
                }
            )
        }

        if (showEditBookDialog) {
            EditBookDetailsDialog(
                initialTitle = data.book.title,
                initialAuthor = data.book.author,
                onDismiss = { showEditBookDialog = false },
                onSave = { title, author ->
                    viewModel.updateBookDetails(data.book.id, title, author) {
                        showEditBookDialog = false
                    }
                }
            )
        }

        attemptToEdit?.let { attempt ->
            EditAttemptDatesDialog(
                attempt = attempt,
                onDismiss = { attemptToEdit = null },
                onSave = { newStart, newCompletion ->
                    viewModel.updateAttemptDates(attempt.id, newStart, newCompletion) {
                        attemptToEdit = null
                    }
                }
            )
        }

        if (showDeleteConfirmDialog) {
            AlertDialog(
                onDismissRequest = { showDeleteConfirmDialog = false },
                title = { Text("Delete Book") },
                text = {
                    Text("Are you sure you want to delete \"${data.book.title}\" and all its reading attempts?")
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.deleteBook(data.book) {
                                showDeleteConfirmDialog = false
                                onBack()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text("Delete")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteConfirmDialog = false }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}

@Composable
private fun AttemptHistoryCard(
    attemptNumber: Int,
    attempt: ReadingAttemptEntity,
    onEditDates: () -> Unit,
    onUndoCompletion: () -> Unit
) {
    val tokens = LocalDesignTokens.current
    val isCompleted = attempt.status == ReadingStatus.COMPLETED && attempt.completionDate != null

    Card(
        modifier = Modifier.fillMaxWidth(),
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
                Text(
                    text = "Attempt #$attemptNumber",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                StatusBadge(status = attempt.status)
            }

            Text(
                text = "Started: ${formatEpochDay(attempt.startDate)}",
                style = MaterialTheme.typography.bodyMedium
            )

            if (isCompleted && attempt.completionDate != null) {
                val days = ReadingStatisticsCalculator.calculateDurationDays(
                    attempt.startDate,
                    attempt.completionDate
                )
                Text(
                    text = "Completed: ${formatEpochDay(attempt.completionDate)} ($days ${if (days == 1L) "day" else "days"})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                if (isCompleted) {
                    TextButton(onClick = onUndoCompletion) {
                        Icon(
                            Icons.AutoMirrored.Filled.Undo,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Undo Completion")
                    }
                }
                TextButton(onClick = onEditDates) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit Dates")
                }
            }
        }
    }
}

@Composable
private fun CompleteBookDialog(
    startDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit
) {
    var completionDate by remember { mutableStateOf(LocalDate.now()) }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Mark as Completed") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Confirm completion date (started ${formatEpochDay(startDate.toEpochDay())}).",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        Icons.Default.CalendarToday,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Completion: ${formatEpochDay(completionDate.toEpochDay())}")
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(completionDate) }) {
                Text("Complete")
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
            initialDate = completionDate,
            onDismiss = { showDatePicker = false },
            onDateSelected = {
                completionDate = it
                showDatePicker = false
            }
        )
    }
}

@Composable
private fun EditBookDetailsDialog(
    initialTitle: String,
    initialAuthor: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var title by remember { mutableStateOf(initialTitle) }
    var author by remember { mutableStateOf(initialAuthor) }
    val isValid = title.trim().isNotEmpty() && author.trim().isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Book") },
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
            }
        },
        confirmButton = {
            Button(onClick = { onSave(title, author) }, enabled = isValid) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun EditAttemptDatesDialog(
    attempt: ReadingAttemptEntity,
    onDismiss: () -> Unit,
    onSave: (LocalDate, LocalDate?) -> Unit
) {
    var startDate by remember { mutableStateOf(LocalDate.ofEpochDay(attempt.startDate)) }
    var completionDate by remember {
        mutableStateOf(attempt.completionDate?.let { LocalDate.ofEpochDay(it) })
    }
    var pickingStart by remember { mutableStateOf(false) }
    var pickingCompletion by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Reading Dates") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = { pickingStart = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Start Date: ${formatEpochDay(startDate.toEpochDay())}")
                }
                if (attempt.status == ReadingStatus.COMPLETED && completionDate != null) {
                    OutlinedButton(
                        onClick = { pickingCompletion = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Completion: ${formatEpochDay(completionDate!!.toEpochDay())}")
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(startDate, completionDate) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )

    if (pickingStart) {
        ReadingDatePickerDialog(
            initialDate = startDate,
            onDismiss = { pickingStart = false },
            onDateSelected = {
                startDate = it
                pickingStart = false
            }
        )
    }

    if (pickingCompletion && completionDate != null) {
        ReadingDatePickerDialog(
            initialDate = completionDate!!,
            onDismiss = { pickingCompletion = false },
            onDateSelected = {
                completionDate = it
                pickingCompletion = false
            }
        )
    }
}
