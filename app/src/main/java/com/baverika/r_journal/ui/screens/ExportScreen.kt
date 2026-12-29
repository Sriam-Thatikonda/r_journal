package com.baverika.r_journal.ui.screens

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.baverika.r_journal.repository.JournalRepository
import com.baverika.r_journal.repository.PasswordRepository
import com.baverika.r_journal.repository.QuickNoteRepository
import com.baverika.r_journal.repository.SettingsRepository
import com.baverika.r_journal.ui.theme.LocalDesignTokens
import com.baverika.r_journal.utils.ExportUtils
import com.baverika.r_journal.utils.PdfExportUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

private enum class ExportFormat {
    ZIP,
    PDF
}

private data class ExportModuleItem(
    val icon: ImageVector,
    val title: String,
    val count: Int,
    val isSelected: Boolean,
    val subtitle: String? = null,
    val onToggle: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportScreen(
    journalRepo: JournalRepository,
    quickNoteRepo: QuickNoteRepository,
    taskRepo: com.baverika.r_journal.repository.TaskRepository,
    quoteRepo: com.baverika.r_journal.quotes.data.QuoteRepository,
    lifeTrackerRepo: com.baverika.r_journal.repository.LifeTrackerRepository,
    eventRepo: com.baverika.r_journal.repository.EventRepository,
    passwordRepo: PasswordRepository,
    trackerRepo: com.baverika.r_journal.repository.TrackerRepository,
    challengeRepo: com.baverika.r_journal.repository.ChallengeRepository,
    stopwatchRepo: com.baverika.r_journal.repository.StopwatchRepository,
    readingRepo: com.baverika.r_journal.repository.ReadingRepository,
    context: Context
) {
    val tokens = LocalDesignTokens.current
    val settingsRepo = remember(context) { SettingsRepository(context) }

    val journals by journalRepo.allEntries.collectAsState(initial = emptyList())
    val notes by quickNoteRepo.allNotes.collectAsState(initial = emptyList())
    val taskCategories by taskRepo.allCategories.collectAsState(initial = emptyList())
    val tasks by taskRepo.allTasks.collectAsState(initial = emptyList())
    val habits by journalRepo.allHabits.collectAsState(initial = emptyList())
    val habitLogs by journalRepo.allHabitLogs.collectAsState(initial = emptyList())
    val quotes by quoteRepo.getAllQuotes().collectAsState(initial = emptyList())
    val lifeTrackers by lifeTrackerRepo.allTrackers.collectAsState(initial = emptyList())
    val lifeTrackerEntries by lifeTrackerRepo.allEntries.collectAsState(initial = emptyList())
    val events by eventRepo.allEvents.collectAsState(initial = emptyList())
    val passwords by passwordRepo.allPasswords.collectAsState(initial = emptyList())
    val trackers by trackerRepo.allTrackersFlow.collectAsState(initial = emptyList())
    val challenges by challengeRepo.getAllChallengesFlow().collectAsState(initial = emptyList())
    val stopwatchSessions by stopwatchRepo.completedSessions.collectAsState(initial = emptyList())
    val booksWithAttempts by readingRepo.allBooksWithAttempts.collectAsState(initial = emptyList())
    val mineEntryState by produceState<com.baverika.r_journal.data.local.entity.JournalEntry?>(initialValue = null) {
        value = journalRepo.getEntryById("mine")
    }
    val mineMessageCount = mineEntryState?.messages?.size ?: 0

    var selectedFormat by remember { mutableStateOf(ExportFormat.ZIP) }
    var lastBackupTimestamp by remember { mutableLongStateOf(settingsRepo.lastBackupTimestamp) }

    // ZIP selective export checkboxes
    var exportJournals by remember { mutableStateOf(true) }
    var exportMine by remember { mutableStateOf(true) }
    var exportNotes by remember { mutableStateOf(true) }
    var exportTasks by remember { mutableStateOf(true) }
    var exportHabits by remember { mutableStateOf(true) }
    var exportQuotes by remember { mutableStateOf(true) }
    var exportLifeTrackers by remember { mutableStateOf(true) }
    var exportTrackers by remember { mutableStateOf(true) }
    var exportChallenges by remember { mutableStateOf(true) }
    var exportStopwatch by remember { mutableStateOf(true) }
    var exportReading by remember { mutableStateOf(true) }
    var exportEvents by remember { mutableStateOf(true) }
    var exportPasswords by remember { mutableStateOf(true) }

    // PDF selective export checkboxes (Journals and/or Mine only)
    var pdfExportJournals by remember { mutableStateOf(true) }
    var pdfExportMine by remember { mutableStateOf(true) }

    val writingItems = listOf(
        ExportModuleItem(Icons.AutoMirrored.Filled.MenuBook, "Journals", journals.size, exportJournals) { exportJournals = !exportJournals },
        ExportModuleItem(Icons.Default.Psychology, "Mine", mineMessageCount, exportMine) { exportMine = !exportMine },
        ExportModuleItem(Icons.Default.Description, "Notes", notes.size, exportNotes) { exportNotes = !exportNotes },
        ExportModuleItem(Icons.Default.FormatQuote, "Quotes", quotes.size, exportQuotes) { exportQuotes = !exportQuotes }
    )

    val trackingItems = listOf(
        ExportModuleItem(Icons.Default.CheckBox, "Tasks", tasks.size, exportTasks) { exportTasks = !exportTasks },
        ExportModuleItem(Icons.Default.LocalFireDepartment, "Habits", habits.size, exportHabits) { exportHabits = !exportHabits },
        ExportModuleItem(Icons.Default.AutoStories, "Reading", booksWithAttempts.size, exportReading) { exportReading = !exportReading },
        ExportModuleItem(Icons.Default.HourglassBottom, "Milestones", lifeTrackers.size, exportLifeTrackers) { exportLifeTrackers = !exportLifeTrackers },
        ExportModuleItem(Icons.Default.BarChart, "Trackers", trackers.size, exportTrackers) { exportTrackers = !exportTrackers },
        ExportModuleItem(Icons.Default.EmojiEvents, "Challenges", challenges.size, exportChallenges) { exportChallenges = !exportChallenges },
        ExportModuleItem(Icons.Default.Timer, "Stopwatch", stopwatchSessions.size, exportStopwatch) { exportStopwatch = !exportStopwatch },
        ExportModuleItem(Icons.Default.Event, "Events", events.size, exportEvents) { exportEvents = !exportEvents }
    )

    val sensitiveItems = listOf(
        ExportModuleItem(
            icon = Icons.Default.Lock,
            title = "Password Vault",
            count = passwords.size,
            isSelected = exportPasswords,
            subtitle = "Passphrase prompt on export",
            onToggle = { exportPasswords = !exportPasswords }
        )
    )

    val allZipItems = writingItems + trackingItems + sensitiveItems

    val pdfItems = listOf(
        ExportModuleItem(Icons.AutoMirrored.Filled.MenuBook, "Journals", journals.size, pdfExportJournals) { pdfExportJournals = !pdfExportJournals },
        ExportModuleItem(Icons.Default.Psychology, "Mine", mineMessageCount, pdfExportMine) { pdfExportMine = !pdfExportMine }
    )

    val activeItems = if (selectedFormat == ExportFormat.ZIP) allZipItems else pdfItems
    val selectedItems = activeItems.filter { it.isSelected }
    val selectedModuleCount = selectedItems.size
    val totalSelectedRecords = selectedItems.sumOf { it.count }
    val allActiveSelected = activeItems.all { it.isSelected }
    val hasAnySelected = selectedItems.isNotEmpty()

    val toggleAllActive: () -> Unit = {
        val next = !allActiveSelected
        if (selectedFormat == ExportFormat.ZIP) {
            exportJournals = next
            exportMine = next
            exportNotes = next
            exportTasks = next
            exportHabits = next
            exportQuotes = next
            exportLifeTrackers = next
            exportTrackers = next
            exportChallenges = next
            exportStopwatch = next
            exportReading = next
            exportEvents = next
            exportPasswords = next
        } else {
            pdfExportJournals = next
            pdfExportMine = next
        }
    }

    val scope = rememberCoroutineScope()
    var isExporting by remember { mutableStateOf(false) }
    var exportSuccess by remember { mutableStateOf<Boolean?>(null) }
    var exportMessage by remember { mutableStateOf<String?>(null) }
    var lastExportSummary by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    var showVaultPassphraseDialog by remember { mutableStateOf(false) }
    var vaultPassphrase by remember { mutableStateOf("") }
    var passphraseVisible by remember { mutableStateOf(false) }

    val startZipExport: (String?) -> Unit = { passphrase ->
        val moduleSummary = "$selectedModuleCount modules · $totalSelectedRecords records"
        isExporting = true
        scope.launch {
            val (success, message) = withContext(Dispatchers.IO) {
                val trackerHistory = if (exportTrackers) trackerRepo.getAllHistorySync() else emptyList()
                val challengeEntities = if (exportChallenges) challengeRepo.getAllChallengesSync() else emptyList()
                val stopwatchExportSessions = if (exportStopwatch) stopwatchRepo.getCompletedSessionsSync() else emptyList()
                val stopwatchExportLaps = if (exportStopwatch) stopwatchRepo.getCompletedSessionLapsSync() else emptyList()
                val readingExportBooks = if (exportReading) readingRepo.getAllBooksSync() else emptyList()
                val readingExportAttempts = if (exportReading) readingRepo.getAllAttemptsSync() else emptyList()
                val mineEntry = if (exportMine) journalRepo.getEntryById("mine") else null
                ExportUtils.exportAll(
                    context,
                    if (exportJournals) journals else emptyList(),
                    if (exportNotes) notes else emptyList(),
                    if (exportTasks) taskCategories else emptyList(),
                    if (exportTasks) tasks else emptyList(),
                    if (exportHabits) habits else emptyList(),
                    if (exportHabits) habitLogs else emptyList(),
                    if (exportQuotes) quotes else emptyList(),
                    if (exportLifeTrackers) lifeTrackers else emptyList(),
                    if (exportLifeTrackers) lifeTrackerEntries else emptyList(),
                    if (exportEvents) events else emptyList(),
                    if (exportPasswords) passwords else emptyList(),
                    if (exportTrackers) trackers else emptyList(),
                    trackerHistory,
                    challengeEntities,
                    mineEntry,
                    passphrase,
                    stopwatchExportSessions,
                    stopwatchExportLaps,
                    readingExportBooks,
                    readingExportAttempts
                )
            }
            isExporting = false
            exportSuccess = success
            exportMessage = message
            lastExportSummary = if (success) "ZIP Backup · $moduleSummary" else null
            if (success) {
                val now = System.currentTimeMillis()
                settingsRepo.lastBackupTimestamp = now
                lastBackupTimestamp = now
            }
        }
    }

    val startPdfExport: () -> Unit = {
        val moduleSummary = "$selectedModuleCount ${if (selectedModuleCount == 1) "module" else "modules"} · $totalSelectedRecords records"
        isExporting = true
        scope.launch {
            val (success, message) = withContext(Dispatchers.IO) {
                val mineEntry = if (pdfExportMine) journalRepo.getEntryById("mine") else null
                PdfExportUtils.exportToPdf(
                    context,
                    if (pdfExportJournals) journals else emptyList(),
                    emptyList(),
                    mineEntry
                )
            }
            isExporting = false
            exportSuccess = success
            exportMessage = message
            lastExportSummary = if (success) "PDF Book · $moduleSummary" else null
            if (success) {
                val now = System.currentTimeMillis()
                settingsRepo.lastBackupTimestamp = now
                lastBackupTimestamp = now
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            isExporting -> {
                ExportingState(
                    formatLabel = if (selectedFormat == ExportFormat.ZIP) "ZIP Backup" else "PDF Book"
                )
            }

            exportSuccess == true -> {
                ExportResultState(
                    isSuccess = true,
                    title = "Export Complete",
                    subtitle = lastExportSummary,
                    message = exportMessage ?: "Your data has been exported successfully.",
                    primaryLabel = "Done",
                    secondaryLabel = "Export Again",
                    onPrimary = { exportSuccess = null },
                    onSecondary = { exportSuccess = null }
                )
            }

            exportSuccess == false -> {
                ExportResultState(
                    isSuccess = false,
                    title = "Export Failed",
                    subtitle = null,
                    message = exportMessage ?: "An error occurred during export.",
                    primaryLabel = "Try Again",
                    secondaryLabel = null,
                    onPrimary = { exportSuccess = null },
                    onSecondary = null
                )
            }

            else -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        val contentMinHeight = maxHeight
                        val useScroll = maxHeight < 520.dp

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (useScroll) {
                                        Modifier.verticalScroll(rememberScrollState())
                                    } else {
                                        Modifier.height(contentMinHeight)
                                    }
                                )
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            BackupStatusCard(
                                lastBackupTimestamp = lastBackupTimestamp,
                                selectedModuleCount = selectedModuleCount,
                                totalSelectedRecords = totalSelectedRecords
                            )

                            ExportFormatSelector(
                                selectedFormat = selectedFormat,
                                onSelectFormat = { selectedFormat = it }
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (selectedFormat == ExportFormat.ZIP) "MODULES TO BACK UP" else "PDF BOOK CONTENT",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(
                                    onClick = toggleAllActive,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Text(
                                        text = if (allActiveSelected) "Deselect All" else "Select All",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            if (selectedFormat == ExportFormat.ZIP) {
                                // Distribute remaining vertical space proportionally across the 3 groups
                                // (2 rows for Writing, 4 rows for Tracking & Reading, 1 row for Sensitive)
                                AdaptiveExportGroupGrid(
                                    title = "Writing",
                                    items = writingItems,
                                    modifier = if (useScroll) Modifier else Modifier.weight(2f)
                                )
                                AdaptiveExportGroupGrid(
                                    title = "Tracking & Reading",
                                    items = trackingItems,
                                    modifier = if (useScroll) Modifier else Modifier.weight(4f)
                                )
                                AdaptiveSensitiveGroupCard(
                                    title = "Sensitive",
                                    item = sensitiveItems.first(),
                                    modifier = if (useScroll) Modifier else Modifier.weight(1.15f)
                                )
                            } else {
                                ExportGroupCard(title = "Include in PDF", items = pdfItems)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Bookmark,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "PDF Book exports only Journals and/or Mine. Use ZIP Backup for notes, tasks, reading tracker, and all other modules.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Sticky bottom export bar
                    Surface(
                        color = tokens.cardContainer,
                        border = BorderStroke(1.dp, tokens.borderSubtle),
                        shadowElevation = 6.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (hasAnySelected) {
                                        "$selectedModuleCount of ${activeItems.size} selected"
                                    } else {
                                        "No modules selected"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "$totalSelectedRecords ${if (totalSelectedRecords == 1) "item" else "items"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (hasAnySelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Button(
                                onClick = {
                                    if (selectedFormat == ExportFormat.ZIP) {
                                        if (exportPasswords && passwords.isNotEmpty()) {
                                            vaultPassphrase = ""
                                            passphraseVisible = false
                                            showVaultPassphraseDialog = true
                                        } else {
                                            startZipExport(null)
                                        }
                                    } else {
                                        startPdfExport()
                                    }
                                },
                                enabled = hasAnySelected,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                            ) {
                                Icon(
                                    imageVector = if (selectedFormat == ExportFormat.ZIP) Icons.Default.Upload else Icons.Default.PictureAsPdf,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = when {
                                        !hasAnySelected -> "Select at least 1 module"
                                        selectedFormat == ExportFormat.ZIP -> "Export Backup (ZIP)"
                                        else -> "Export PDF Book"
                                    },
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showVaultPassphraseDialog) {
            AlertDialog(
                onDismissRequest = { showVaultPassphraseDialog = false },
                title = { Text("Protect Vault Export?") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Optional: enter a passphrase to encrypt your exported Vault passwords. Leaving it blank writes passwords unencrypted inside the ZIP.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedTextField(
                            value = vaultPassphrase,
                            onValueChange = { vaultPassphrase = it },
                            label = { Text("Backup Passphrase (Optional)") },
                            singleLine = true,
                            visualTransformation = if (passphraseVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { passphraseVisible = !passphraseVisible }) {
                                    Icon(
                                        imageVector = if (passphraseVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = if (passphraseVisible) "Hide passphrase" else "Show passphrase"
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val chosenPassphrase = vaultPassphrase
                            vaultPassphrase = ""
                            showVaultPassphraseDialog = false
                            startZipExport(chosenPassphrase)
                        },
                        enabled = vaultPassphrase.isNotBlank()
                    ) {
                        Text("Encrypt & Export")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            vaultPassphrase = ""
                            showVaultPassphraseDialog = false
                            startZipExport(null)
                        }
                    ) {
                        Text("Export Without Passphrase")
                    }
                }
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .padding(16.dp)
                .align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun BackupStatusCard(
    lastBackupTimestamp: Long,
    selectedModuleCount: Int,
    totalSelectedRecords: Int
) {
    val tokens = LocalDesignTokens.current
    val hasBackedUp = lastBackupTimestamp > 0L
    val statusText = remember(lastBackupTimestamp) {
        formatLastBackup(lastBackupTimestamp)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(tokens.cardRadius),
        colors = CardDefaults.cardColors(containerColor = tokens.cardContainer),
        border = tokens.strokeSubtle
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(
                        if (hasBackedUp) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        } else {
                            MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
                        }
                    )
                    .border(
                        1.dp,
                        if (hasBackedUp) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        } else {
                            MaterialTheme.colorScheme.error.copy(alpha = 0.3f)
                        },
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (hasBackedUp) Icons.Default.Shield else Icons.Default.Flag,
                    contentDescription = null,
                    tint = if (hasBackedUp) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = if (hasBackedUp) "Last backup: $statusText" else "No backups yet",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$selectedModuleCount modules ready · $totalSelectedRecords records",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExportFormatSelector(
    selectedFormat: ExportFormat,
    onSelectFormat: (ExportFormat) -> Unit
) {
    val options = listOf(
        Triple(ExportFormat.ZIP, "ZIP Backup", Icons.Default.Archive),
        Triple(ExportFormat.PDF, "PDF Book", Icons.Default.PictureAsPdf)
    )
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (format, label, icon) ->
            val selected = selectedFormat == format
            SegmentedButton(
                selected = selected,
                onClick = { onSelectFormat(format) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                icon = {
                    SegmentedButtonDefaults.Icon(active = selected) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(SegmentedButtonDefaults.IconSize)
                        )
                    }
                }
            ) {
                Text(label, maxLines = 1)
            }
        }
    }
}

@Composable
private fun AdaptiveExportGroupGrid(
    title: String,
    items: List<ExportModuleItem>,
    modifier: Modifier = Modifier
) {
    val rows = items.chunked(2)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp)
        )
        Column(
            modifier = Modifier.weight(1f, fill = true),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = true),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowItems.forEach { item ->
                        M3ExportFilterChip(
                            item = item,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                    if (rowItems.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun M3ExportFilterChip(
    item: ExportModuleItem,
    modifier: Modifier = Modifier
) {
    val tokens = LocalDesignTokens.current
    FilterChip(
        selected = item.isSelected,
        onClick = item.onToggle,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(14.dp),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = tokens.cardContainer,
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedLabelColor = MaterialTheme.colorScheme.onSurface,
            iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedLeadingIconColor = MaterialTheme.colorScheme.primary
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = item.isSelected,
            borderColor = tokens.borderSubtle,
            selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
            borderWidth = 1.dp,
            selectedBorderWidth = 1.dp
        ),
        leadingIcon = {
            Icon(
                imageVector = if (item.isSelected) Icons.Default.Check else item.icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        },
        label = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (item.isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = item.count.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (item.isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
}

@Composable
private fun AdaptiveSensitiveGroupCard(
    title: String,
    item: ExportModuleItem,
    modifier: Modifier = Modifier
) {
    val tokens = LocalDesignTokens.current
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp)
        )
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = true),
            shape = RoundedCornerShape(tokens.cardRadius),
            colors = CardDefaults.cardColors(containerColor = tokens.cardContainer),
            border = if (item.isSelected) {
                BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
            } else {
                tokens.strokeSubtle
            }
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                ExportModuleRow(item = item)
            }
        }
    }
}

@Composable
private fun ExportGroupCard(
    title: String,
    items: List<ExportModuleItem>
) {
    val tokens = LocalDesignTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp)
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(tokens.cardRadius),
            colors = CardDefaults.cardColors(containerColor = tokens.cardContainer),
            border = tokens.strokeSubtle
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                items.forEachIndexed { index, item ->
                    ExportModuleRow(item = item)
                    if (index < items.lastIndex) {
                        HorizontalDivider(
                            color = tokens.borderSubtle,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExportModuleRow(item: ExportModuleItem) {
    val iconTint = if (item.isSelected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(
                value = item.isSelected,
                role = Role.Checkbox,
                onValueChange = { item.onToggle() }
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (item.isSelected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (item.isSelected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (item.isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (item.subtitle != null) {
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (item.isSelected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            }
        ) {
            Text(
                text = item.count.toString(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (item.isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }

        Checkbox(
            checked = item.isSelected,
            onCheckedChange = null
        )
    }
}

@Composable
private fun ExportingState(formatLabel: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator(modifier = Modifier.size(56.dp))
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = "Creating $formatLabel...",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Packaging your selected data locally. No internet is used.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ExportResultState(
    isSuccess: Boolean,
    title: String,
    subtitle: String?,
    message: String,
    primaryLabel: String,
    secondaryLabel: String?,
    onPrimary: () -> Unit,
    onSecondary: (() -> Unit)?
) {
    val tokens = LocalDesignTokens.current
    val accentColor = if (isSuccess) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(tokens.cardRadius),
            colors = CardDefaults.cardColors(containerColor = tokens.cardContainer),
            border = tokens.strokeSubtle
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isSuccess) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                if (!subtitle.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accentColor.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = onPrimary,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(primaryLabel)
                }

                if (secondaryLabel != null && onSecondary != null) {
                    OutlinedButton(
                        onClick = onSecondary,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(secondaryLabel)
                    }
                }
            }
        }
    }
}

private fun formatLastBackup(timestamp: Long): String {
    if (timestamp <= 0L) return "Never"
    val now = System.currentTimeMillis()
    val diff = (now - timestamp).coerceAtLeast(0L)
    val minutes = TimeUnit.MILLISECONDS.toMinutes(diff)
    val hours = TimeUnit.MILLISECONDS.toHours(diff)
    val days = TimeUnit.MILLISECONDS.toDays(diff)
    return when {
        minutes < 1 -> "Just now"
        minutes < 60 -> "$minutes min ago"
        hours < 24 -> "Today, " + SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(timestamp))
        days == 1L -> "Yesterday"
        days < 7 -> "$days days ago"
        else -> SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(timestamp))
    }
}
