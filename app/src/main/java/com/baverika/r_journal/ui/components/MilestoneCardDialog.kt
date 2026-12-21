package com.baverika.r_journal.ui.components

import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.baverika.r_journal.data.model.MilestoneStats
import com.baverika.r_journal.data.model.MoodCatalog
import com.baverika.r_journal.data.model.MoodDefinition
import com.baverika.r_journal.data.model.MoodSlice
import com.baverika.r_journal.stopwatch.StopwatchEngine
import com.baverika.r_journal.ui.theme.InstrumentSerifFamily
import com.baverika.r_journal.ui.theme.JetBrainsMonoFamily
import com.baverika.r_journal.ui.theme.LocalAppTheme
import com.baverika.r_journal.ui.theme.LocalDesignTokens
import com.baverika.r_journal.ui.theme.MotionSpec
import com.baverika.r_journal.ui.theme.PlusJakartaSansFamily
import com.baverika.r_journal.ui.theme.pressScale
import com.baverika.r_journal.utils.CardShareUtils
import kotlinx.coroutines.delay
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

private val MONTH_INITIALS = listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")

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
    val appTheme = LocalAppTheme.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val graphicsLayer = rememberGraphicsLayer()

    var selectedSkin by remember {
        mutableStateOf(MilestoneCardSkin.defaultForAppTheme(appTheme))
    }
    val palette = remember(selectedSkin) { paletteForSkin(selectedSkin) }

    var isSharing by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    // One-shot entrance animation for ring sweep, count-up, and chart rise.
    val revealAnim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        revealAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 820, easing = MotionSpec.EmphasizedDecelerate)
        )
    }

    // Interactive 3D tilt state (dialog preview only — excluded from exported PNG).
    var targetTiltX by remember { mutableFloatStateOf(0f) }
    var targetTiltY by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }

    val tiltX by animateFloatAsState(
        targetValue = targetTiltX,
        animationSpec = MotionSpec.tactileSpring(),
        label = "milestoneTiltX"
    )
    val tiltY by animateFloatAsState(
        targetValue = targetTiltY,
        animationSpec = MotionSpec.tactileSpring(),
        label = "milestoneTiltY"
    )
    val foilAlpha by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = tween(220),
        label = "milestoneFoilAlpha"
    )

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
                .padding(horizontal = 14.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Dialog Chrome: Skin Switcher Strip (Excluded from exported PNG)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MilestoneCardSkin.entries.forEach { skin ->
                            SkinChip(
                                skin = skin,
                                selected = skin == selectedSkin,
                                onClick = {
                                    if (skin != selectedSkin) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        selectedSkin = skin
                                    }
                                }
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close milestone card",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Scrollable preview with interactive 3D tilt wrapper OUTSIDE the recorded GraphicsLayer.
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = { isDragging = true },
                                    onDragEnd = {
                                        isDragging = false
                                        targetTiltX = 0f
                                        targetTiltY = 0f
                                    },
                                    onDragCancel = {
                                        isDragging = false
                                        targetTiltX = 0f
                                        targetTiltY = 0f
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        targetTiltY = (targetTiltY + dragAmount.x * 0.045f).coerceIn(-8f, 8f)
                                        targetTiltX = (targetTiltX - dragAmount.y * 0.045f).coerceIn(-8f, 8f)
                                    }
                                )
                            }
                            .graphicsLayer {
                                rotationX = tiltX
                                rotationY = tiltY
                                cameraDistance = 12f * density.density
                            }
                    ) {
                        // Recorded layer is always flat, opaque, and un-tilted for crisp PNG export.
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
                            MilestonePosterContent(
                                stats = stats,
                                palette = palette,
                                revealProgress = revealAnim.value,
                                plankDurationMillis = plankDurationMillis,
                                meditationDurationMillis = meditationDurationMillis
                            )
                        }

                        // Holographic foil sheen overlay (interactive preview only, excluded from PNG)
                        if (foilAlpha > 0.01f) {
                            val cardShape = RoundedCornerShape(24.dp)
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clip(cardShape)
                                    .drawWithContent {
                                        val normX = (tiltY / 8f).coerceIn(-1f, 1f)
                                        val normY = (-tiltX / 8f).coerceIn(-1f, 1f)
                                        val center = Offset(
                                            x = size.width * (0.5f + normX * 0.35f),
                                            y = size.height * (0.5f + normY * 0.35f)
                                        )
                                        drawRect(
                                            brush = Brush.radialGradient(
                                                colors = listOf(
                                                    palette.foilHighlight.copy(alpha = 0.28f * foilAlpha),
                                                    Color.Transparent
                                                ),
                                                center = center,
                                                radius = size.maxDimension * 0.65f
                                            )
                                        )
                                    }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Action Row (Excluded from exported image)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            if (isSaving || isSharing) return@OutlinedButton
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            isSaving = true
                            scope.launch {
                                try {
                                    if (revealAnim.value < 1f) {
                                        revealAnim.snapTo(1f)
                                        delay(32)
                                    }
                                    val bitmap = graphicsLayer.toImageBitmap().asAndroidBitmap()
                                    val saved = CardShareUtils.saveBitmapToGallery(
                                        context = context,
                                        bitmap = bitmap,
                                        fileNamePrefix = "r_journal_${stats.year}_${selectedSkin.name.lowercase()}"
                                    )
                                    Toast.makeText(
                                        context,
                                        if (saved) "Saved to Pictures/R-Journal" else "Couldn't save image",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } finally {
                                    isSaving = false
                                }
                            }
                        },
                        enabled = !isSaving && !isSharing,
                        shape = CircleShape,
                        border = tokens.strokeDefault,
                        contentPadding = PaddingValues(vertical = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .pressScale()
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Saving...",
                                style = MaterialTheme.typography.labelLarge
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Save",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (isSharing || isSaving) return@Button
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            isSharing = true
                            scope.launch {
                                try {
                                    if (revealAnim.value < 1f) {
                                        revealAnim.snapTo(1f)
                                        delay(32)
                                    }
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
                        enabled = !isSharing && !isSaving,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        contentPadding = PaddingValues(vertical = 12.dp),
                        modifier = Modifier
                            .weight(1.4f)
                            .pressScale()
                    ) {
                        if (isSharing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(17.dp),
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
                                modifier = Modifier.size(17.dp)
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
private fun SkinChip(
    skin: MilestoneCardSkin,
    selected: Boolean,
    onClick: () -> Unit
) {
    val tokens = LocalDesignTokens.current
    val bgColor by animateColorAsState(
        targetValue = if (selected) tokens.highlightFill else Color.Transparent,
        animationSpec = tween(180),
        label = "skinChipBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f) else tokens.borderSubtle,
        animationSpec = tween(180),
        label = "skinChipBorder"
    )

    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(bgColor)
            .border(1.dp, borderColor, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(listOf(skin.swatchPrimary, skin.swatchSecondary))
                )
        )
        Text(
            text = skin.displayName,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun MilestonePosterContent(
    stats: MilestoneStats,
    palette: MilestoneSkinPalette,
    revealProgress: Float,
    plankDurationMillis: Long? = null,
    meditationDurationMillis: Long? = null
) {
    val numberFormat = remember { NumberFormat.getNumberInstance(Locale.getDefault()) }

    val animatedWords = (stats.totalWordsWritten * revealProgress).roundToInt()
    val formattedWords = numberFormat.format(animatedWords)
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
    val persona = remember(stats) {
        resolveMilestonePersona(stats)
    }

    val avgWordsSubtitle = remember(stats.totalWordsWritten, stats.totalDaysJournaled) {
        if (stats.totalDaysJournaled > 0 && stats.totalWordsWritten > 0) {
            val avg = (stats.totalWordsWritten.toFloat() / stats.totalDaysJournaled).roundToInt()
            "~${numberFormat.format(avg)} words / active day"
        } else {
            "Start writing to build your story"
        }
    }

    val cardShape = RoundedCornerShape(24.dp)
    val displayFont = if (palette.useEditorialSerif) InstrumentSerifFamily else PlusJakartaSansFamily
    val displayStyle = if (palette.useEditorialSerif) FontStyle.Italic else FontStyle.Normal

    // Opaque layered poster canvas guarantees crisp PNG exports on any viewer background.
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.canvasBaseTop, palette.canvasBaseBottom)
                )
            )
            .border(
                width = 1.25.dp,
                brush = Brush.linearGradient(
                    colors = listOf(palette.borderGradientStart, palette.borderSubtle, palette.borderGradientEnd)
                ),
                shape = cardShape
            )
    ) {
        // Mesh / Aurora Gradient Orbs + Subtle Dot Grid Texture
        Canvas(modifier = Modifier.matchParentSize()) {
            // Primary luminous orb (top-right)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.meshOrbPrimary, Color.Transparent),
                    center = Offset(size.width * 0.90f, size.height * 0.08f),
                    radius = size.width * 0.85f
                ),
                center = Offset(size.width * 0.90f, size.height * 0.08f),
                radius = size.width * 0.85f
            )
            // Secondary orb (mid-left)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.meshOrbSecondary, Color.Transparent),
                    center = Offset(size.width * 0.08f, size.height * 0.56f),
                    radius = size.width * 0.72f
                ),
                center = Offset(size.width * 0.08f, size.height * 0.56f),
                radius = size.width * 0.72f
            )
            // Tertiary orb (bottom-right)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.meshOrbTertiary, Color.Transparent),
                    center = Offset(size.width * 0.82f, size.height * 0.92f),
                    radius = size.width * 0.65f
                ),
                center = Offset(size.width * 0.82f, size.height * 0.92f),
                radius = size.width * 0.65f
            )
            // Subtle architectural dot grid
            val step = 18.dp.toPx()
            val dotRadius = 0.85.dp.toPx()
            var x = step * 0.6f
            while (x < size.width) {
                var y = step * 0.6f
                while (y < size.height) {
                    drawCircle(
                        color = palette.dotGridColor,
                        radius = dotRadius,
                        center = Offset(x, y)
                    )
                    y += step
                }
                x += step
            }
        }

        // Faint oversized watermark year behind header
        Text(
            text = stats.year.toString(),
            fontFamily = displayFont,
            fontStyle = displayStyle,
            fontWeight = FontWeight.Bold,
            fontSize = 112.sp,
            letterSpacing = (-3).sp,
            color = palette.watermarkColor,
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 12.dp, y = (-12).dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Editorial Poster Header + Persona Badge
            PosterHeader(
                year = stats.year,
                persona = persona,
                palette = palette
            )

            // Hero Bento Module: Words Written + Glowing Days Journaled Ring
            PosterTile(elevated = true, palette = palette, modifier = Modifier.fillMaxWidth()) {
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
                            letterSpacing = 1.sp,
                            color = palette.onSurfaceMuted
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = formattedWords,
                            fontFamily = displayFont,
                            fontWeight = if (palette.useEditorialSerif) FontWeight.Normal else FontWeight.Bold,
                            fontSize = if (palette.useEditorialSerif) 40.sp else 34.sp,
                            lineHeight = if (palette.useEditorialSerif) 42.sp else 38.sp,
                            letterSpacing = (-0.8).sp,
                            color = palette.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = avgWordsSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.onSurfaceMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (stats.longestStreakDays >= 2) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(palette.accentSecondary.copy(alpha = 0.16f))
                                    .border(0.75.dp, palette.accentSecondary.copy(alpha = 0.45f), CircleShape)
                                    .padding(horizontal = 9.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = palette.accentSecondary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "${stats.longestStreakDays}d best streak",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.onSurface
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    GlowingProgressRing(
                        progress = journalProgress,
                        revealProgress = revealProgress,
                        daysJournaled = stats.totalDaysJournaled,
                        daysInPeriod = stats.totalDaysInPeriod,
                        palette = palette
                    )
                }
            }

            // 12-Month Writing Rhythm Spark Chart
            MonthlyRhythmTile(
                monthlyWordCounts = stats.monthlyWordCounts,
                revealProgress = revealProgress,
                palette = palette
            )

            // Mood Spectrum Strip (falls back gracefully to Top Mood if breakdown is empty)
            MoodSpectrumTile(
                topMood = topMood,
                breakdown = stats.moodBreakdown,
                palette = palette
            )

            // Highlight Strip: Peak Writing Day
            PosterTile(elevated = true, palette = palette, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PosterIconBadge(
                        accent = palette.accentTertiary,
                        icon = Icons.Rounded.CalendarToday
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "PEAK WRITING DAY",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFamily,
                            letterSpacing = 0.85.sp,
                            color = palette.onSurfaceMuted
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = peakDay.headline,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (peakDay.wordBadge != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = palette.pillFill,
                            border = BorderStroke(0.75.dp, palette.borderSubtle)
                        ) {
                            Text(
                                text = peakDay.wordBadge,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.onSurface,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Compact 3-Column Metrics Strip: Tasks, Photos, Voice Notes
            PosterRow {
                CompactStatTile(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    eyebrow = "TASKS",
                    value = formattedTasks,
                    accent = palette.accentSecondary,
                    icon = Icons.Rounded.CheckCircle,
                    palette = palette
                )
                CompactStatTile(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    eyebrow = "PHOTOS",
                    value = formattedImages,
                    accent = palette.accentPrimary,
                    icon = Icons.Rounded.Image,
                    palette = palette
                )
                CompactStatTile(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    eyebrow = "VOICE",
                    value = formattedAudio,
                    accent = palette.accentTertiary,
                    icon = Icons.Rounded.Mic,
                    palette = palette
                )
            }

            // Conditional Stopwatch Row (Plank & Meditation)
            if (plankDurationMillis != null && meditationDurationMillis != null) {
                PosterRow {
                    PosterStatTile(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        eyebrow = "PLANK TIME",
                        value = StopwatchEngine.formatDurationHuman(plankDurationMillis),
                        sublabel = "all-time logged",
                        accent = palette.accentPrimary,
                        icon = Icons.Rounded.FitnessCenter,
                        palette = palette
                    )
                    PosterStatTile(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        eyebrow = "MEDITATION",
                        value = StopwatchEngine.formatDurationHuman(meditationDurationMillis),
                        sublabel = "mindful minutes",
                        accent = palette.accentSecondary,
                        icon = Icons.Rounded.SelfImprovement,
                        palette = palette
                    )
                }
            } else if (plankDurationMillis != null) {
                PosterStatTile(
                    modifier = Modifier.fillMaxWidth(),
                    eyebrow = "PLANK TIME",
                    value = StopwatchEngine.formatDurationHuman(plankDurationMillis),
                    sublabel = "all-time logged",
                    accent = palette.accentPrimary,
                    icon = Icons.Rounded.FitnessCenter,
                    palette = palette
                )
            } else if (meditationDurationMillis != null) {
                PosterStatTile(
                    modifier = Modifier.fillMaxWidth(),
                    eyebrow = "MEDITATION",
                    value = StopwatchEngine.formatDurationHuman(meditationDurationMillis),
                    sublabel = "mindful minutes",
                    accent = palette.accentSecondary,
                    icon = Icons.Rounded.SelfImprovement,
                    palette = palette
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Editorial Poster Footer Seal
            HorizontalDivider(
                thickness = 0.75.dp,
                color = palette.dividerColor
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
                    color = palette.pillFill,
                    border = BorderStroke(0.75.dp, palette.borderSubtle)
                ) {
                    Text(
                        text = "R-JOURNAL",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp,
                        color = palette.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Text(
                    text = "JAN 1 – DEC 31, ${stats.year}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                    letterSpacing = 0.7.sp,
                    color = palette.onSurfaceMuted
                )
            }
        }
    }
}

@Composable
private fun PosterHeader(
    year: Int,
    persona: MilestonePersona,
    palette: MilestoneSkinPalette
) {
    val displayFont = if (palette.useEditorialSerif) InstrumentSerifFamily else PlusJakartaSansFamily
    val displayStyle = if (palette.useEditorialSerif) FontStyle.Italic else FontStyle.Normal

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = palette.pillFill,
                border = BorderStroke(0.75.dp, palette.borderSubtle)
            ) {
                Text(
                    text = "YEAR IN REVIEW",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.1.sp,
                    color = palette.onSurface,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(palette.accentPrimary.copy(alpha = 0.16f))
                    .border(0.75.dp, palette.accentPrimary.copy(alpha = 0.45f), CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = palette.accentPrimary,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = persona.title.uppercase(Locale.getDefault()),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp,
                    color = palette.onSurface
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = year.toString(),
                fontFamily = displayFont,
                fontStyle = displayStyle,
                fontWeight = if (palette.useEditorialSerif) FontWeight.Normal else FontWeight.Bold,
                fontSize = if (palette.useEditorialSerif) 52.sp else 44.sp,
                lineHeight = if (palette.useEditorialSerif) 52.sp else 46.sp,
                letterSpacing = (-1.2).sp,
                color = palette.onSurface
            )

            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp, bottom = 5.dp)
            ) {
                Text(
                    text = "Milestone Poster",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.onSurface
                )
                Text(
                    text = persona.tagline,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.onSurfaceMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun GlowingProgressRing(
    progress: JournalProgressDisplay,
    revealProgress: Float,
    daysJournaled: Int,
    daysInPeriod: Int,
    palette: MilestoneSkinPalette
) {
    val animatedFraction = (progress.fraction * revealProgress).coerceIn(0f, 1f)
    val animatedPercent = (progress.percent * revealProgress).roundToInt().coerceIn(0, 100)

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier.size(78.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(78.dp)) {
                val strokeWidth = 7.dp.toPx()
                val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)

                // Soft outer ambient halo
                if (animatedFraction > 0f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                palette.accentPrimary.copy(alpha = 0.28f),
                                Color.Transparent
                            ),
                            center = center,
                            radius = size.minDimension * 0.56f
                        ),
                        radius = size.minDimension * 0.56f
                    )
                }

                // Track arc
                drawArc(
                    color = palette.ringTrack,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = stroke
                )

                // Gradient progress arc
                if (animatedFraction > 0f) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                palette.accentPrimary,
                                palette.accentSecondary,
                                palette.accentTertiary,
                                palette.accentPrimary
                            )
                        ),
                        startAngle = -90f,
                        sweepAngle = 360f * animatedFraction,
                        useCenter = false,
                        style = stroke
                    )
                }
            }
            Text(
                text = "$animatedPercent%",
                style = MaterialTheme.typography.titleSmall,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                color = palette.onSurface
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "$daysJournaled/$daysInPeriod d",
            style = MaterialTheme.typography.labelSmall,
            fontFamily = JetBrainsMonoFamily,
            color = palette.onSurfaceMuted
        )
    }
}

@Composable
private fun MonthlyRhythmTile(
    monthlyWordCounts: List<Int>,
    revealProgress: Float,
    palette: MilestoneSkinPalette
) {
    val buckets = remember(monthlyWordCounts) {
        if (monthlyWordCounts.size == 12) monthlyWordCounts else List(12) { idx ->
            monthlyWordCounts.getOrElse(idx) { 0 }
        }
    }
    val maxWords = remember(buckets) { buckets.maxOrNull() ?: 0 }
    val peakMonthIdx = remember(buckets, maxWords) {
        if (maxWords > 0) buckets.indexOfFirst { it == maxWords } else -1
    }

    PosterTile(palette = palette, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MONTHLY RHYTHM",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                    letterSpacing = 0.85.sp,
                    color = palette.onSurfaceMuted
                )
                Text(
                    text = if (peakMonthIdx >= 0) {
                        "Peak: ${MONTH_FULL_SHORT.getOrElse(peakMonthIdx) { "" }}"
                    } else {
                        "Jan – Dec"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                    color = if (peakMonthIdx >= 0) palette.accentSecondary else palette.onSurfaceMuted
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                val barCount = 12
                val slotWidth = size.width / barCount
                val barWidth = (slotWidth * 0.56f).coerceAtMost(14.dp.toPx())
                val corner = CornerRadius(barWidth / 2f, barWidth / 2f)
                val minBarHeight = 5.dp.toPx()

                for (i in 0 until barCount) {
                    val value = buckets[i]
                    val normalized = if (maxWords > 0) {
                        (value.toFloat() / maxWords.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    val targetHeight = if (value > 0) {
                        (minBarHeight + (size.height - minBarHeight) * normalized) * revealProgress
                    } else {
                        minBarHeight
                    }
                    val clampedHeight = targetHeight.coerceAtLeast(minBarHeight)
                    val left = i * slotWidth + (slotWidth - barWidth) / 2f
                    val top = size.height - clampedHeight

                    if (i == peakMonthIdx && value > 0) {
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(palette.accentSecondary, palette.accentPrimary)
                            ),
                            topLeft = Offset(left, top),
                            size = Size(barWidth, clampedHeight),
                            cornerRadius = corner
                        )
                    } else if (value > 0) {
                        drawRoundRect(
                            color = palette.accentPrimary.copy(alpha = 0.55f + 0.35f * normalized),
                            topLeft = Offset(left, top),
                            size = Size(barWidth, clampedHeight),
                            cornerRadius = corner
                        )
                    } else {
                        drawRoundRect(
                            color = palette.barInactive,
                            topLeft = Offset(left, top),
                            size = Size(barWidth, clampedHeight),
                            cornerRadius = corner
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(5.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                MONTH_INITIALS.forEachIndexed { idx, label ->
                    val isPeak = idx == peakMonthIdx
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 9.5.sp,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = if (isPeak) FontWeight.Bold else FontWeight.Normal,
                            color = if (isPeak) palette.accentSecondary else palette.onSurfaceMuted
                        )
                    }
                }
            }
        }
    }
}

private val MONTH_FULL_SHORT = listOf(
    "Jan", "Feb", "Mar", "Apr", "May", "Jun",
    "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
)

@Composable
private fun MoodSpectrumTile(
    topMood: TopMoodDisplay,
    breakdown: List<MoodSlice>,
    palette: MilestoneSkinPalette
) {
    val sliceColors = listOf(
        palette.accentPrimary,
        palette.accentSecondary,
        palette.accentTertiary,
        palette.onSurfaceMuted.copy(alpha = 0.65f)
    )

    PosterTile(palette = palette, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (topMood.mood != null) {
                        Text(text = topMood.mood.emoji, fontSize = 18.sp)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Mood,
                            contentDescription = null,
                            tint = palette.accentPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "MOOD SPECTRUM",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFamily,
                            letterSpacing = 0.85.sp,
                            color = palette.onSurfaceMuted
                        )
                        Text(
                            text = topMood.label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.onSurface
                        )
                    }
                }

                if (topMood.detail != null) {
                    Surface(
                        shape = CircleShape,
                        color = palette.pillFill,
                        border = BorderStroke(0.75.dp, palette.borderSubtle)
                    ) {
                        Text(
                            text = topMood.detail,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFamily,
                            color = palette.onSurface,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (breakdown.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))

                // Proportional stacked capsule bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(palette.ringTrack),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    breakdown.forEachIndexed { idx, slice ->
                        val weight = slice.count.coerceAtLeast(1).toFloat()
                        Box(
                            modifier = Modifier
                                .weight(weight)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(sliceColors.getOrElse(idx) { palette.accentPrimary })
                        )
                    }
                }

                Spacer(modifier = Modifier.height(7.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    breakdown.take(3).forEachIndexed { idx, slice ->
                        val moodEmoji = remember(slice.moodId) {
                            MoodCatalog.findById(slice.moodId)?.emoji
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(sliceColors.getOrElse(idx) { palette.accentPrimary })
                            )
                            Text(
                                text = buildString {
                                    if (moodEmoji != null) append("$moodEmoji ")
                                    append("${slice.percent}%")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFamily,
                                color = palette.onSurfaceMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PosterRow(
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content
    )
}

@Composable
private fun PosterTile(
    palette: MilestoneSkinPalette,
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    val fill = if (elevated) palette.tileElevatedFill else palette.tileFill

    Box(
        modifier = modifier
            .clip(shape)
            .background(fill)
            .border(0.85.dp, palette.borderSubtle, shape)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            content = content
        )
    }
}

@Composable
private fun CompactStatTile(
    eyebrow: String,
    value: String,
    accent: Color,
    icon: ImageVector,
    palette: MilestoneSkinPalette,
    modifier: Modifier = Modifier
) {
    PosterTile(palette = palette, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PosterIconBadge(
                accent = accent,
                icon = icon,
                sizeDp = 28
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                color = palette.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = eyebrow,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFamily,
                letterSpacing = 0.7.sp,
                color = palette.onSurfaceMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PosterStatTile(
    eyebrow: String,
    value: String,
    sublabel: String,
    accent: Color,
    icon: ImageVector,
    palette: MilestoneSkinPalette,
    modifier: Modifier = Modifier
) {
    PosterTile(palette = palette, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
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
                    color = palette.onSurfaceMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                PosterIconBadge(accent = accent, icon = icon, sizeDp = 28)
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = sublabel,
                style = MaterialTheme.typography.bodySmall,
                color = palette.onSurfaceMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PosterIconBadge(
    accent: Color,
    icon: ImageVector,
    sizeDp: Int = 32
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(accent.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size((sizeDp * 0.56f).dp)
        )
    }
}
