package com.baverika.r_journal.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.South
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baverika.r_journal.data.local.entity.LifeTracker
import com.baverika.r_journal.data.local.entity.LifeTrackerEntry
import com.baverika.r_journal.ui.components.EmptyState
import com.baverika.r_journal.ui.theme.JetBrainsMonoFamily
import com.baverika.r_journal.ui.theme.LocalDesignTokens
import com.baverika.r_journal.ui.theme.pressScale
import com.baverika.r_journal.ui.viewmodel.TrackerDetailViewModel
import com.baverika.r_journal.utils.LifeTrackerIntervalUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackerDetailScreen(
    viewModel: TrackerDetailViewModel,
    onBack: () -> Unit
) {
    val tracker by viewModel.tracker.collectAsState()
    val rawEntries by viewModel.entries.collectAsState()
    val entries = remember(rawEntries) {
        LifeTrackerIntervalUtils.sortChronologically(rawEntries)
    }
    val summary = remember(entries) {
        LifeTrackerIntervalUtils.computeSummary(entries)
    }

    val tokens = LocalDesignTokens.current
    val haptic = LocalHapticFeedback.current

    // Dialog States
    var showEntryDialog by remember { mutableStateOf(false) }
    var entryToEdit by remember { mutableStateOf<LifeTrackerEntry?>(null) }

    var showEditTrackerDialog by remember { mutableStateOf(false) }
    var showDeleteTrackerDialog by remember { mutableStateOf(false) }

    // Compare 2 Entries Mode States
    var isCompareMode by remember { mutableStateOf(false) }
    var selectedCompareIds by remember { mutableStateOf<List<String>>(emptyList()) }

    val comparisonResult = remember(entries, selectedCompareIds) {
        if (selectedCompareIds.size == 2) {
            LifeTrackerIntervalUtils.compareEntries(entries, selectedCompareIds[0], selectedCompareIds[1])
        } else {
            null
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = tracker?.name ?: "Tracker Details",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        if (entries.size >= 2) {
                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    isCompareMode = !isCompareMode
                                    if (!isCompareMode) {
                                        selectedCompareIds = emptyList()
                                    }
                                },
                                shape = CircleShape,
                                color = if (isCompareMode) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    tokens.highlightFill
                                },
                                border = tokens.strokeSubtle,
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .pressScale(pressedScale = 0.94f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CompareArrows,
                                        contentDescription = "Compare two entries",
                                        tint = if (isCompareMode) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (isCompareMode) "Done" else "Compare",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isCompareMode) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                        }
                        IconButton(onClick = { showEditTrackerDialog = true }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit Tracker")
                        }
                        IconButton(onClick = { showDeleteTrackerDialog = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Tracker")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = tokens.barGlass)
                )
                HorizontalDivider(thickness = 0.6.dp, color = tokens.borderSubtle)
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    entryToEdit = null
                    showEntryDialog = true
                },
                shape = RoundedCornerShape(22.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.pressScale()
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Entry", modifier = Modifier.size(26.dp))
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(14.dp))

            // Header Info + Interval Summary
            tracker?.let { t ->
                Surface(
                    shape = RoundedCornerShape(tokens.cardRadius),
                    color = tokens.cardContainer,
                    border = tokens.strokeSubtle,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(Color(t.color).copy(alpha = 0.18f))
                                    .border(1.dp, Color(t.color).copy(alpha = 0.4f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(t.icon, style = MaterialTheme.typography.headlineSmall)
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${entries.size} ${if (entries.size == 1) "Entry" else "Entries"}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val sinceLastText = summary.daysSinceLast?.let { days ->
                                    if (days == 0L) "Last entry logged today" else "${days}d since last entry"
                                } ?: "Tap + to log your first milestone"
                                Text(
                                    text = sinceLastText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (entries.size >= 2) {
                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = tokens.borderSubtle)
                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                IntervalStatColumn(
                                    label = "Avg Gap",
                                    value = summary.averageDays?.let { "${it}d" } ?: "–"
                                )
                                IntervalStatColumn(
                                    label = "Shortest",
                                    value = summary.minDays?.let { if (it == 0L) "Same day" else "${it}d" } ?: "–"
                                )
                                IntervalStatColumn(
                                    label = "Longest",
                                    value = summary.maxDays?.let { if (it == 0L) "Same day" else "${it}d" } ?: "–"
                                )
                            }
                        }
                    }
                }
            }

            // Interactive Compare 2 Entries Banner
            AnimatedVisibility(
                visible = isCompareMode,
                enter = fadeIn(tween(200)) + expandVertically(),
                exit = fadeOut(tween(150)) + shrinkVertically()
            ) {
                CompareEntriesBanner(
                    selectedCount = selectedCompareIds.size,
                    firstEntry = selectedCompareIds.getOrNull(0)?.let { id -> entries.find { it.id == id } },
                    comparison = comparisonResult,
                    onReset = { selectedCompareIds = emptyList() },
                    onExit = {
                        isCompareMode = false
                        selectedCompareIds = emptyList()
                    },
                    modifier = Modifier.padding(top = 12.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Timeline
            if (entries.isEmpty()) {
                EmptyState(
                    icon = Icons.Rounded.Timeline,
                    title = "No History Yet",
                    message = "Log moments to track time gaps between occurrences.",
                    actionLabel = "Add First Entry",
                    onActionClick = {
                        entryToEdit = null
                        showEntryDialog = true
                    }
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp)
                ) {
                    itemsIndexed(entries, key = { _, it -> it.id }) { index, entry ->
                        val nextEntry = entries.getOrNull(index + 1)
                        val compareOrderIndex = selectedCompareIds.indexOf(entry.id)
                        val endpointBadge = when {
                            comparisonResult != null && comparisonResult.earlierEntry.id == entry.id -> "A"
                            comparisonResult != null && comparisonResult.laterEntry.id == entry.id -> "B"
                            comparisonResult == null && compareOrderIndex == 0 -> "A"
                            else -> null
                        }
                        val isInBetween = comparisonResult?.inBetweenIds?.contains(entry.id) == true
                        val isRangeRailHighlighted = comparisonResult != null && (
                            comparisonResult.earlierEntry.id == entry.id ||
                                comparisonResult.inBetweenIds.contains(entry.id)
                            )

                        EntryCard(
                            entry = entry,
                            isCompareMode = isCompareMode,
                            endpointBadge = endpointBadge,
                            isInBetween = isInBetween,
                            hasNext = nextEntry != null,
                            highlightConnector = isRangeRailHighlighted,
                            onClick = {
                                if (isCompareMode) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedCompareIds = when {
                                        entry.id in selectedCompareIds -> selectedCompareIds - entry.id
                                        selectedCompareIds.size < 2 -> selectedCompareIds + entry.id
                                        else -> listOf(selectedCompareIds.last(), entry.id)
                                    }
                                } else {
                                    entryToEdit = entry
                                    showEntryDialog = true
                                }
                            },
                            onLongClick = {
                                if (entries.size >= 2) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    isCompareMode = true
                                    selectedCompareIds = listOf(entry.id)
                                }
                            }
                        )

                        if (nextEntry != null) {
                            val interval = remember(entry.dateMillis, nextEntry.dateMillis) {
                                LifeTrackerIntervalUtils.betweenMillis(entry.dateMillis, nextEntry.dateMillis)
                            }
                            TimelineIntervalConnector(
                                intervalText = interval.formatDaysFirst(),
                                isHighlighted = isRangeRailHighlighted
                            )
                        } else {
                            val daysSinceLast = summary.daysSinceLast ?: 0L
                            TimelineSinceLastFooter(daysSinceLast = daysSinceLast)
                        }
                    }
                }
            }
        }
    }

    // Entry Dialog (Add/Edit)
    if (showEntryDialog) {
        EntryDialog(
            entry = entryToEdit,
            onDismiss = { showEntryDialog = false },
            onSave = { date, note ->
                if (entryToEdit == null) {
                    viewModel.addEntry(date, note)
                } else {
                    viewModel.updateEntry(entryToEdit!!.copy(dateMillis = date, note = note))
                }
                showEntryDialog = false
            },
            onDelete = if (entryToEdit != null) {
                {
                    viewModel.deleteEntry(entryToEdit!!)
                    showEntryDialog = false
                }
            } else null
        )
    }

    // Edit Tracker Dialog
    if (showEditTrackerDialog && tracker != null) {
        TrackerEditDialog(
            tracker = tracker!!,
            onDismiss = { showEditTrackerDialog = false },
            onSave = { name, icon, color ->
                viewModel.updateTracker(tracker!!.copy(name = name, icon = icon, color = color))
                showEditTrackerDialog = false
            }
        )
    }

    // Delete Tracker Confirmation
    if (showDeleteTrackerDialog && tracker != null) {
        AlertDialog(
            onDismissRequest = { showDeleteTrackerDialog = false },
            containerColor = tokens.sheetContainer,
            shape = RoundedCornerShape(tokens.sheetRadius),
            title = { Text("Delete Tracker") },
            text = { Text("Are you sure you want to delete this tracker? All entries will be lost.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteTracker(tracker!!)
                        showDeleteTrackerDialog = false
                        onBack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteTrackerDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun IntervalStatColumn(
    label: String,
    value: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CompareEntriesBanner(
    selectedCount: Int,
    firstEntry: LifeTrackerEntry?,
    comparison: com.baverika.r_journal.utils.EntryComparisonResult?,
    onReset: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalDesignTokens.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(tokens.cardRadius),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CompareArrows,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (comparison != null) "Comparison Result" else "Compare Two Entries",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (selectedCount > 0) {
                        TextButton(
                            onClick = onReset,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Reset", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    IconButton(
                        onClick = onExit,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Exit compare mode",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (comparison != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = tokens.cardContainer,
                        border = tokens.strokeSubtle,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(
                                text = "TIME BETWEEN",
                                style = MaterialTheme.typography.labelSmall,
                                letterSpacing = 0.8.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = comparison.interval.formatDaysFirst(),
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = tokens.cardContainer,
                        border = tokens.strokeSubtle,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(
                                text = "IN BETWEEN",
                                style = MaterialTheme.typography.labelSmall,
                                letterSpacing = 0.8.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val count = comparison.entriesBetweenCount
                            Text(
                                text = "$count ${if (count == 1) "entry" else "entries"}",
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Text(
                    text = "${formatDate(comparison.earlierEntry.dateMillis)}  →  ${formatDate(comparison.laterEntry.dateMillis)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val prompt = when (selectedCount) {
                    0 -> "Tap any two entries below to measure the gap and entries between them."
                    else -> "Selected A (${firstEntry?.let { formatDate(it.dateMillis) } ?: ""}) — tap a second entry."
                }
                Text(
                    text = prompt,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EntryCard(
    entry: LifeTrackerEntry,
    isCompareMode: Boolean = false,
    endpointBadge: String? = null,
    isInBetween: Boolean = false,
    hasNext: Boolean = true,
    highlightConnector: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {}
) {
    val tokens = LocalDesignTokens.current
    val isEndpoint = endpointBadge != null

    val borderColor by animateColorAsState(
        targetValue = when {
            isEndpoint -> MaterialTheme.colorScheme.primary
            isInBetween -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else -> tokens.borderSubtle
        },
        animationSpec = tween(200),
        label = "entryBorder_${entry.id}"
    )
    val containerColor by animateColorAsState(
        targetValue = when {
            isEndpoint -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
            isInBetween -> tokens.cardElevated
            else -> tokens.cardContainer
        },
        animationSpec = tween(200),
        label = "entryBg_${entry.id}"
    )

    val railColor = if (highlightConnector) {
        MaterialTheme.colorScheme.primary
    } else {
        tokens.borderDefault
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
    ) {
        // Timeline rail + dot/badge
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(38.dp)
        ) {
            if (endpointBadge != null) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = endpointBadge,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .size(if (isInBetween) 11.dp else 10.dp)
                        .clip(CircleShape)
                        .background(
                            if (isInBetween) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                        )
                )
            }
            if (hasNext) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(railColor)
                )
            }
        }

        // Card Content
        Card(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 2.dp)
                .pressScale()
                .clip(RoundedCornerShape(tokens.cardRadius))
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                ),
            shape = RoundedCornerShape(tokens.cardRadius),
            colors = CardDefaults.cardColors(containerColor = containerColor),
            border = BorderStroke(if (isEndpoint) 1.6.dp else 1.dp, borderColor),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatDate(entry.dateMillis),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (isCompareMode && endpointBadge == null) {
                        Text(
                            text = if (isInBetween) "In range" else "Tap to pick",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isInBetween) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            }
                        )
                    }
                }
                if (entry.note.isNotBlank()) {
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = entry.note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun TimelineIntervalConnector(
    intervalText: String,
    isHighlighted: Boolean
) {
    val tokens = LocalDesignTokens.current
    val railColor = if (isHighlighted) MaterialTheme.colorScheme.primary else tokens.borderDefault

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(38.dp)
                .fillMaxHeight(),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(railColor)
            )
        }

        Surface(
            shape = CircleShape,
            color = if (isHighlighted) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
            } else {
                tokens.cardElevated
            },
            border = BorderStroke(
                width = 0.9.dp,
                color = if (isHighlighted) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                } else {
                    tokens.borderSubtle
                }
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.South,
                    contentDescription = null,
                    tint = if (isHighlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = intervalText,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isHighlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TimelineSinceLastFooter(daysSinceLast: Long) {
    val tokens = LocalDesignTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.width(38.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(15.dp)
            )
        }

        Surface(
            shape = CircleShape,
            color = tokens.highlightFill,
            border = tokens.strokeSubtle
        ) {
            Text(
                text = if (daysSinceLast == 0L) {
                    "Last entry was today"
                } else {
                    "${daysSinceLast}d since last entry"
                },
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFamily,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryDialog(
    entry: LifeTrackerEntry?,
    onDismiss: () -> Unit,
    onSave: (Long, String) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val tokens = LocalDesignTokens.current
    var note by remember { mutableStateOf(entry?.note ?: "") }

    val calendar = Calendar.getInstance()
    if (entry != null) calendar.timeInMillis = entry.dateMillis

    var selectedDate by remember { mutableStateOf(calendar.timeInMillis) }
    var showDatePickerDialog by remember { mutableStateOf(false) }

    if (showDatePickerDialog) {
        val utcTz = TimeZone.getTimeZone("UTC")
        val selectedLocalCal = Calendar.getInstance().apply { timeInMillis = selectedDate }
        val initialUtcCal = Calendar.getInstance(utcTz).apply {
            clear()
            set(
                selectedLocalCal.get(Calendar.YEAR),
                selectedLocalCal.get(Calendar.MONTH),
                selectedLocalCal.get(Calendar.DAY_OF_MONTH)
            )
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialUtcCal.timeInMillis
        )
        DatePickerDialog(
            onDismissRequest = { showDatePickerDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val utcCal = Calendar.getInstance(utcTz).apply { timeInMillis = millis }
                            val localCal = Calendar.getInstance().apply {
                                timeInMillis = selectedDate
                                set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
                                set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
                                set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
                            }
                            selectedDate = localCal.timeInMillis
                        }
                        showDatePickerDialog = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePickerDialog = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.sheetContainer,
        shape = RoundedCornerShape(tokens.sheetRadius),
        title = { Text(if (entry == null) "Add Entry" else "Edit Entry") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedButton(
                    onClick = { showDatePickerDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(formatDate(selectedDate))
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note") },
                    minLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onDelete != null) {
                    TextButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Delete")
                    }
                }
                Button(onClick = { onSave(selectedDate, note) }) {
                    Text("Save")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TrackerEditDialog(
    tracker: LifeTracker,
    onDismiss: () -> Unit,
    onSave: (String, String, Long) -> Unit
) {
    val tokens = LocalDesignTokens.current
    var name by remember { mutableStateOf(tracker.name) }
    var selectedIcon by remember { mutableStateOf(tracker.icon) }
    var selectedColor by remember { mutableStateOf(tracker.color) }

    val icons = listOf("⚽", "🚗", "💻", "💪", "🩺", "📚", "🎨", "🎸", "✂️", "🛫", "🍱", "🍺", "🧩")
    val colors = listOf(0xFFF44336, 0xFFE91E63, 0xFF9C27B0, 0xFF673AB7, 0xFF3F51B5, 0xFF2196F3, 0xFF009688, 0xFF4CAF50, 0xFFFFC107, 0xFFFF5722)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.sheetContainer,
        shape = RoundedCornerShape(tokens.sheetRadius),
        title = { Text("Edit Tracker") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )

                Text("Icon", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    icons.forEach { icon ->
                        SelectionChip1(selected = selectedIcon == icon, onClick = { selectedIcon = icon }, label = icon)
                    }
                }

                Text("Color", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    colors.take(5).forEach { colorHex ->
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(colorHex))
                                .clickable { selectedColor = colorHex }
                                .then(if (selectedColor == colorHex) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onSave(name, selectedIcon, selectedColor) },
                enabled = name.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectionChip1(selected: Boolean, onClick: () -> Unit, label: String) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = null
    )
}

private fun formatDate(millis: Long): String {
    val formatter = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
    return formatter.format(Date(millis))
}
