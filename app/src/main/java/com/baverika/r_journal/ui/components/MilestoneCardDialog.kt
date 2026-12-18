package com.baverika.r_journal.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.baverika.r_journal.data.model.MilestoneStats
import com.baverika.r_journal.data.model.MoodCatalog
import com.baverika.r_journal.data.model.MoodDefinition
import com.baverika.r_journal.stopwatch.StopwatchEngine
import com.baverika.r_journal.ui.theme.JetBrainsMonoFamily
import com.baverika.r_journal.ui.theme.LocalAppTheme
import com.baverika.r_journal.ui.theme.LocalDesignTokens
import com.baverika.r_journal.ui.theme.getEffectiveColor
import com.baverika.r_journal.ui.theme.pressScale
import com.baverika.r_journal.utils.CardShareUtils
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

internal data class PeakDayDisplay(
    val headline: String,
    val wordBadge: String?
)

internal data class TopMoodDisplay(
    val label: String,
    val detail: String?,
    val mood: MoodDefinition?
)

internal data class JournalProgressDisplay(
    val fraction: Float,
    val percent: Int
)

/**
 * Splits a formatted peak day string such as `"Jun 15, 2026 (420 words)"` into
 * a date headline and an optional trailing word-count badge.
 */
internal fun parsePeakWritingDay(raw: String): PeakDayDisplay {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return PeakDayDisplay("No entries yet", null)
    val openIdx = trimmed.lastIndexOf(" (")
    if (openIdx > 0 && trimmed.endsWith(")")) {
        val headline = trimmed.substring(0, openIdx).trim()
        val badge = trimmed.substring(openIdx + 2, trimmed.length - 1).trim()
        return PeakDayDisplay(
            headline = headline.ifEmpty { trimmed },
            wordBadge = badge.takeIf { it.isNotEmpty() }
        )
    }
    return PeakDayDisplay(headline = trimmed, wordBadge = null)
}

/**
 * Extracts mood label, percentage detail, and matching [MoodDefinition] from
 * a formatted string such as `"Happy (66% of logs)"`.
 */
internal fun parseTopMood(raw: String): TopMoodDisplay {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return TopMoodDisplay("No mood logged", null, null)
    val openIdx = trimmed.lastIndexOf(" (")
    if (openIdx > 0 && trimmed.endsWith(")")) {
        val label = trimmed.substring(0, openIdx).trim().ifEmpty { trimmed }
        val detail = trimmed.substring(openIdx + 2, trimmed.length - 1).trim().takeIf { it.isNotEmpty() }
        return TopMoodDisplay(
            label = label,
            detail = detail,
            mood = MoodCatalog.findById(label)
        )
    }
    return TopMoodDisplay(
        label = trimmed,
        detail = null,
        mood = MoodCatalog.findById(trimmed)
    )
}

/**
 * Computes clamped journal consistency progress (`0f..1f` and `0..100` percent).
 */
internal fun calculateJournalProgress(daysJournaled: Int, daysInPeriod: Int): JournalProgressDisplay {
    if (daysInPeriod <= 0) return JournalProgressDisplay(0f, 0)
    val fraction = (daysJournaled.toFloat() / daysInPeriod.toFloat()).coerceIn(0f, 1f)
    val percent = (fraction * 100f).roundToInt().coerceIn(0, 100)
    return JournalProgressDisplay(fraction = fraction, percent = percent)
}

@Composable
fun MilestoneCardDialog(
    stats: MilestoneStats,
    plankDurationMillis: Long? = null,
    meditationDurationMillis: Long? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val tokens = LocalDesignTokens.current
    val scope = rememberCoroutineScope()
    val graphicsLayer = rememberGraphicsLayer()
    var isSharing by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(tokens.sheetRadius),
            color = tokens.sheetContainer,
            border = tokens.strokeDefault,
            tonalElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Scrollable preview wraps the recorded GraphicsLayer so the full card
                // captures unclipped even on compact screens.
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .drawWithContent {
                                graphicsLayer.record {
                                    this@drawWithContent.drawContent()
                                }
                                drawLayer(graphicsLayer)
                            }
                    ) {
                        MilestoneShareableCardContent(
                            stats = stats,
                            plankDurationMillis = plankDurationMillis,
                            meditationDurationMillis = meditationDurationMillis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Action Row (Excluded from exported image)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = CircleShape,
                        border = tokens.strokeDefault,
                        contentPadding = PaddingValues(vertical = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .pressScale()
                    ) {
                        Text(
                            text = "Close",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    Button(
                        onClick = {
                            if (isSharing) return@Button
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            isSharing = true
                            scope.launch {
                                try {
                                    val imageBitmap = graphicsLayer.toImageBitmap()
                                    CardShareUtils.shareBitmapAsPng(
                                        context = context,
                                        bitmap = imageBitmap.asAndroidBitmap(),
                                        fileNamePrefix = "r_journal_${stats.year}_milestone",
                                        shareTitle = "Share ${stats.year} Milestone Card",
                                        shareText = "My ${stats.year} R-Journal Milestone"
                                    )
                                } finally {
                                    isSharing = false
                                }
                            }
                        },
                        enabled = !isSharing,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        contentPadding = PaddingValues(vertical = 12.dp),
                        modifier = Modifier
                            .weight(1.35f)
                            .pressScale()
                    ) {
                        if (isSharing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Preparing...",
                                style = MaterialTheme.typography.labelLarge
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Share Card",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MilestoneShareableCardContent(
    stats: MilestoneStats,
    plankDurationMillis: Long? = null,
    meditationDurationMillis: Long? = null
) {
    val tokens = LocalDesignTokens.current
    val appTheme = LocalAppTheme.current
    val numberFormat = remember { NumberFormat.getNumberInstance(Locale.getDefault()) }

    val formattedWords = numberFormat.format(stats.totalWordsWritten)
    val formattedImages = numberFormat.format(stats.totalImagesAttached)
    val formattedAudio = numberFormat.format(stats.totalAudioNotesRecorded)
    val formattedTasks = numberFormat.format(stats.totalTasksCompleted)

    val journalProgress = remember(stats.totalDaysJournaled, stats.totalDaysInPeriod) {
        calculateJournalProgress(stats.totalDaysJournaled, stats.totalDaysInPeriod)
    }
    val peakDay = remember(stats.mostActiveDay) {
        parsePeakWritingDay(stats.mostActiveDay)
    }
    val topMood = remember(stats.topMood) {
        parseTopMood(stats.topMood)
    }

    val cardShape = RoundedCornerShape(tokens.cardRadius)
    val primaryAccent = MaterialTheme.colorScheme.primary
    val secondaryAccent = MaterialTheme.colorScheme.secondary
    val tertiaryAccent = MaterialTheme.colorScheme.tertiary
    val moodAccent = topMood.mood?.let { mood ->
        getEffectiveColor(mood.accentColor(appTheme.isDark), appTheme)
    } ?: tertiaryAccent

    val avgWordsSubtitle = remember(stats.totalWordsWritten, stats.totalDaysJournaled) {
        if (stats.totalDaysJournaled > 0 && stats.totalWordsWritten > 0) {
            val avg = (stats.totalWordsWritten.toFloat() / stats.totalDaysJournaled).roundToInt()
            "~${numberFormat.format(avg)} words / active day"
        } else {
            "Start writing to build your story"
        }
    }

    // Opaque theme surface ensures exported PNGs render cleanly on any external chat or image viewer background.
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(MaterialTheme.colorScheme.surface)
            .then(
                if (tokens.ambientGlowTop != Color.Transparent) {
                    Modifier.background(
                        Brush.verticalGradient(
                            colors = listOf(
                                tokens.ambientGlowTop,
                                Color.Transparent,
                                tokens.ambientGlowBottom
                            )
                        )
                    )
                } else {
                    Modifier
                }
            )
            .border(1.dp, tokens.borderDefault, cardShape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Editorial Poster Header
        MilestonePosterHeader(year = stats.year)

        // Hero Bento Module: Words Written + Days Journaled Progress Ring
        BentoTileSurface(elevated = true, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "WORDS WRITTEN",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily,
                        letterSpacing = 0.9.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = formattedWords,
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = avgWordsSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                DaysJournaledRing(
                    progress = journalProgress,
                    daysJournaled = stats.totalDaysJournaled,
                    daysInPeriod = stats.totalDaysInPeriod
                )
            }
        }

        // Row 1: Top Mood & Tasks Completed
        BentoGridRow {
            BentoStatTile(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                eyebrow = "TOP MOOD",
                value = topMood.label,
                sublabel = topMood.detail ?: "Log moods to see trends",
                accent = moodAccent,
                badgeContent = {
                    if (topMood.mood != null) {
                        Text(
                            text = topMood.mood.emoji,
                            fontSize = 17.sp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Mood,
                            contentDescription = null,
                            tint = moodAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            )

            BentoStatTile(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                eyebrow = "TASKS DONE",
                value = formattedTasks,
                sublabel = if (stats.totalTasksCompleted == 1) "task completed" else "tasks completed",
                accent = secondaryAccent,
                icon = Icons.Rounded.CheckCircle
            )
        }

        // Highlight Strip: Peak Writing Day
        BentoTileSurface(elevated = true, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BentoIconBadge(
                    accent = tertiaryAccent,
                    icon = Icons.Rounded.CalendarToday
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "PEAK WRITING DAY",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily,
                        letterSpacing = 0.8.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = peakDay.headline,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (peakDay.wordBadge != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = CircleShape,
                        color = tokens.highlightFill,
                        border = tokens.strokeSubtle
                    ) {
                        Text(
                            text = peakDay.wordBadge,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Row 2: Media Captured (Photos & Voice Notes)
        BentoGridRow {
            BentoStatTile(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                eyebrow = "PHOTOS",
                value = formattedImages,
                sublabel = if (stats.totalImagesAttached == 1) "photo saved" else "photos saved",
                accent = primaryAccent,
                icon = Icons.Rounded.Image
            )

            BentoStatTile(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                eyebrow = "VOICE NOTES",
                value = formattedAudio,
                sublabel = if (stats.totalAudioNotesRecorded == 1) "note recorded" else "notes recorded",
                accent = tertiaryAccent,
                icon = Icons.Rounded.Mic
            )
        }

        // Conditional Stopwatch Row (Plank & Meditation)
        if (plankDurationMillis != null && meditationDurationMillis != null) {
            BentoGridRow {
                BentoStatTile(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    eyebrow = "PLANK TIME",
                    value = StopwatchEngine.formatDurationHuman(plankDurationMillis),
                    sublabel = "all-time logged",
                    accent = primaryAccent,
                    icon = Icons.Rounded.FitnessCenter
                )
                BentoStatTile(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    eyebrow = "MEDITATION",
                    value = StopwatchEngine.formatDurationHuman(meditationDurationMillis),
                    sublabel = "mindful minutes",
                    accent = secondaryAccent,
                    icon = Icons.Rounded.SelfImprovement
                )
            }
        } else if (plankDurationMillis != null) {
            BentoStatTile(
                modifier = Modifier.fillMaxWidth(),
                eyebrow = "PLANK TIME",
                value = StopwatchEngine.formatDurationHuman(plankDurationMillis),
                sublabel = "all-time logged",
                accent = primaryAccent,
                icon = Icons.Rounded.FitnessCenter
            )
        } else if (meditationDurationMillis != null) {
            BentoStatTile(
                modifier = Modifier.fillMaxWidth(),
                eyebrow = "MEDITATION",
                value = StopwatchEngine.formatDurationHuman(meditationDurationMillis),
                sublabel = "mindful minutes",
                accent = secondaryAccent,
                icon = Icons.Rounded.SelfImprovement
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        // Editorial Poster Footer
        HorizontalDivider(
            thickness = 0.75.dp,
            color = tokens.borderSubtle
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = tokens.highlightFill,
                border = tokens.strokeSubtle
            ) {
                Text(
                    text = "R-JOURNAL",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.9.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            Text(
                text = "JAN 1 – DEC 31, ${stats.year}",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFamily,
                letterSpacing = 0.6.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MilestonePosterHeader(year: Int) {
    val tokens = LocalDesignTokens.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = tokens.highlightFill,
                border = tokens.strokeSubtle
            ) {
                Text(
                    text = "YEAR IN REVIEW",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                    .border(0.75.dp, tokens.borderSubtle, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(17.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = year.toString(),
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier.padding(bottom = 6.dp)
            ) {
                Text(
                    text = "Milestone Card",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Your reflection story",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DaysJournaledRing(
    progress: JournalProgressDisplay,
    daysJournaled: Int,
    daysInPeriod: Int
) {
    val ringColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier.size(72.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(72.dp)) {
                val strokeWidth = 6.5.dp.toPx()
                val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                drawArc(
                    color = trackColor,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = stroke
                )
                if (progress.fraction > 0f) {
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = 360f * progress.fraction,
                        useCenter = false,
                        style = stroke
                    )
                }
            }
            Text(
                text = "${progress.percent}%",
                style = MaterialTheme.typography.labelLarge,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = "$daysJournaled/$daysInPeriod days",
            style = MaterialTheme.typography.labelSmall,
            fontFamily = JetBrainsMonoFamily,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Row using [IntrinsicSize.Max] so paired 2-column bento tiles stay equal height.
 */
@Composable
private fun BentoGridRow(
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        content = content
    )
}

@Composable
private fun BentoTileSurface(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = LocalDesignTokens.current
    val shape = RoundedCornerShape(16.dp)
    val fill = if (elevated) tokens.cardElevated else tokens.cardContainer
    val border = if (elevated) tokens.strokeDefault else tokens.strokeSubtle

    Surface(
        modifier = modifier,
        shape = shape,
        color = fill,
        border = border,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (tokens.isGlassTheme) {
                        Modifier.background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.05f),
                                    Color.Transparent
                                )
                            )
                        )
                    } else {
                        Modifier
                    }
                ),
            content = content
        )
    }
}

@Composable
private fun BentoStatTile(
    eyebrow: String,
    value: String,
    sublabel: String,
    accent: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    badgeContent: (@Composable () -> Unit)? = null
) {
    BentoTileSurface(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(13.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = eyebrow,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                    letterSpacing = 0.7.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                BentoIconBadge(
                    accent = accent,
                    icon = icon,
                    badgeContent = badgeContent
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = sublabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BentoIconBadge(
    accent: Color,
    icon: ImageVector? = null,
    badgeContent: (@Composable () -> Unit)? = null
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(accent.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        if (badgeContent != null) {
            badgeContent()
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
