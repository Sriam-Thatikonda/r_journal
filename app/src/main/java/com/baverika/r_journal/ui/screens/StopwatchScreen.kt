package com.baverika.r_journal.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baverika.r_journal.data.local.entity.StopwatchActivityType
import com.baverika.r_journal.data.local.entity.StopwatchLap
import com.baverika.r_journal.stopwatch.StopwatchEngine
import com.baverika.r_journal.ui.components.AmbientBackdrop
import com.baverika.r_journal.ui.theme.JetBrainsMonoFamily
import com.baverika.r_journal.ui.theme.LocalDesignTokens
import com.baverika.r_journal.ui.theme.pressScale
import com.baverika.r_journal.ui.viewmodel.StopwatchUiStatus
import com.baverika.r_journal.ui.viewmodel.StopwatchViewModel
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StopwatchScreen(
    viewModel: StopwatchViewModel,
    onBack: () -> Unit,
    onOpenHistory: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val tokens = LocalDesignTokens.current
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showRunningResetDialog by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { message ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Short
            )
        }
    }

    // Keep screen awake only when toggle is on AND stopwatch is actively running
    DisposableEffect(view, uiState.keepScreenOn, uiState.status) {
        val window = view.context.findActivity()?.window
        val shouldKeepAwake = uiState.keepScreenOn && uiState.status == StopwatchUiStatus.RUNNING
        if (window != null && shouldKeepAwake) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val hasLaps = uiState.laps.isNotEmpty()
    val dialSize by animateDpAsState(
        targetValue = if (hasLaps) 182.dp else 264.dp,
        animationSpec = spring(
            dampingRatio = 0.82f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "chronometerDialSize"
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = tokens.barGlass
                    ),
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    },
                    title = {
                        Text(
                            text = "Stopwatch",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    actions = {
                        Surface(
                            shape = CircleShape,
                            color = if (uiState.keepScreenOn) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            } else {
                                tokens.cardContainer
                            },
                            border = if (uiState.keepScreenOn) {
                                BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                            } else {
                                tokens.strokeSubtle
                            },
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .clip(CircleShape)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.toggleKeepScreenOn()
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = if (uiState.keepScreenOn) {
                                        Icons.Default.Visibility
                                    } else {
                                        Icons.Default.VisibilityOff
                                    },
                                    contentDescription = if (uiState.keepScreenOn) {
                                        "Keep screen awake while running: On"
                                    } else {
                                        "Keep screen awake while running: Off"
                                    },
                                    tint = if (uiState.keepScreenOn) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                    },
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Awake",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (uiState.keepScreenOn) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (uiState.keepScreenOn) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                    }
                                )
                            }
                        }
                        IconButton(onClick = onOpenHistory) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = "Stopwatch History",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )
                HorizontalDivider(thickness = 0.6.dp, color = tokens.borderSubtle)
            }
        }
    ) { padding ->
        AmbientBackdrop(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 1-Tap Animated Activity Segmented Pill
                ActivitySegmentedToggle(
                    selectedActivity = uiState.selectedActivity,
                    isLocked = uiState.isActivityLocked,
                    onSelectActivity = { activity ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.selectActivity(activity)
                    }
                )

                AnimatedVisibility(visible = uiState.rebootRecoveredNotice) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = tokens.cardElevated,
                        border = tokens.strokeSubtle,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Session paused safely after device restart.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { viewModel.dismissRebootNotice() },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Dismiss",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                if (!hasLaps) {
                    // Centered hero dial when no laps exist
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            StopwatchChronometerDial(
                                dialSize = dialSize,
                                isCompact = false,
                                status = uiState.status,
                                elapsedMillis = uiState.elapsedMillis,
                                lapCount = 0,
                                currentLapElapsedMillis = 0L,
                                onDialTap = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.onDialTap()
                                }
                            )

                            Text(
                                text = when (uiState.status) {
                                    StopwatchUiStatus.IDLE -> "Tap dial or Start to begin ${uiState.selectedActivity.displayName.lowercase()}."
                                    StopwatchUiStatus.RUNNING -> "Tap dial to stop • Lap to split • Reset asks to save/discard."
                                    StopwatchUiStatus.PAUSED -> "Tap Resume to continue, or Save & Reset to finish."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.height(10.dp))

                    StopwatchChronometerDial(
                        dialSize = dialSize,
                        isCompact = true,
                        status = uiState.status,
                        elapsedMillis = uiState.elapsedMillis,
                        lapCount = uiState.laps.size,
                        currentLapElapsedMillis = uiState.currentLapElapsedMillis,
                        onDialTap = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.onDialTap()
                        }
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Reverse-Chronological Lap List
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "LAP",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(0.7f)
                            )
                            Text(
                                text = "SPLIT",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1.2f)
                            )
                            Text(
                                text = "TOTAL",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1.2f)
                            )
                        }

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(uiState.laps, key = { it.id }) { lap ->
                                LapRowCard(
                                    lap = lap,
                                    modifier = Modifier.animateItem()
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Google Clock-inspired Full-Width Stacked Controls
                StopwatchMorphingControls(
                    status = uiState.status,
                    onStart = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.onStartClick()
                    },
                    onStop = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.onPauseClick()
                    },
                    onResume = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.onResumeClick()
                    },
                    onLap = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.onLapClick()
                    },
                    onReset = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (uiState.status == StopwatchUiStatus.RUNNING) {
                            showRunningResetDialog = true
                        } else {
                            viewModel.onResetClick()
                        }
                    }
                )
            }
        }
    }

    if (showRunningResetDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showRunningResetDialog = false },
            title = { Text("End Active Session?") },
            text = {
                Text(
                    "Save this ${uiState.selectedActivity.displayName.lowercase()} session (${StopwatchEngine.formatStopwatchTime(uiState.elapsedMillis)}) to history, or discard it?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRunningResetDialog = false
                        viewModel.onResetClick()
                    }
                ) {
                    Text("Save & Reset")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.TextButton(
                        onClick = { showRunningResetDialog = false }
                    ) {
                        Text("Keep Going")
                    }
                    androidx.compose.material3.TextButton(
                        onClick = {
                            showRunningResetDialog = false
                            viewModel.onDiscardClick()
                        },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text("Discard")
                    }
                }
            }
        )
    }
}

@Composable
private fun ActivitySegmentedToggle(
    selectedActivity: StopwatchActivityType,
    isLocked: Boolean,
    onSelectActivity: (StopwatchActivityType) -> Unit
) {
    val tokens = LocalDesignTokens.current
    val activities = StopwatchActivityType.entries
    val selectedIndex = activities.indexOf(selectedActivity).coerceAtLeast(0)

    Surface(
        shape = CircleShape,
        color = tokens.cardContainer,
        border = if (isLocked) tokens.strokeSubtle else tokens.strokeDefault,
        modifier = Modifier
            .widthIn(max = 310.dp)
            .fillMaxWidth()
            .height(46.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
        ) {
            val segmentWidth = maxWidth / activities.size
            val indicatorOffset by animateDpAsState(
                targetValue = segmentWidth * selectedIndex,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
                label = "activitySegmentSlide"
            )
            val indicatorColor by animateColorAsState(
                targetValue = if (isLocked) tokens.cardElevated else MaterialTheme.colorScheme.primary,
                animationSpec = tween(220),
                label = "activityIndicatorColor"
            )

            // Sliding active pill
            Surface(
                shape = CircleShape,
                color = indicatorColor,
                border = if (isLocked) tokens.strokeSubtle else null,
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(segmentWidth)
                    .fillMaxHeight()
            ) {}

            Row(modifier = Modifier.fillMaxSize()) {
                activities.forEach { activity ->
                    val isSelected = activity == selectedActivity
                    val contentColor by animateColorAsState(
                        targetValue = when {
                            isSelected && isLocked -> MaterialTheme.colorScheme.onSurface
                            isSelected -> MaterialTheme.colorScheme.onPrimary
                            isLocked -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(200),
                        label = "segmentContent_${activity.name}"
                    )

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onSelectActivity(activity) }
                            ),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = activityIcon(activity),
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = activity.displayName,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = contentColor,
                            maxLines = 1
                        )
                        if (isSelected && isLocked) {
                            Spacer(modifier = Modifier.width(5.dp))
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Locked while session is active",
                                tint = contentColor.copy(alpha = 0.75f),
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StopwatchChronometerDial(
    dialSize: Dp,
    isCompact: Boolean,
    status: StopwatchUiStatus,
    elapsedMillis: Long,
    lapCount: Int,
    currentLapElapsedMillis: Long,
    onDialTap: () -> Unit
) {
    val tokens = LocalDesignTokens.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val surfaceColor = tokens.cardContainer
    val tickInactiveColor = tokens.borderDefault
    val ringTrackColor = tokens.borderSubtle
    val interactionSource = remember { MutableInteractionSource() }

    val infiniteTransition = rememberInfiniteTransition(label = "chronometerPulse")
    val pulseFactor by infiniteTransition.animateFloat(
        initialValue = 0.10f,
        targetValue = 0.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowPulse"
    )
    val runningGlowAlpha by animateFloatAsState(
        targetValue = if (status == StopwatchUiStatus.RUNNING) pulseFactor else 0f,
        animationSpec = tween(350),
        label = "runningGlowAlpha"
    )
    val dotAlpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "statusDotAlpha"
    )

    val arcColor by animateColorAsState(
        targetValue = when (status) {
            StopwatchUiStatus.RUNNING -> primaryColor
            StopwatchUiStatus.PAUSED -> secondaryColor.copy(alpha = 0.78f)
            StopwatchUiStatus.IDLE -> tokens.borderDefault
        },
        animationSpec = tween(250),
        label = "dialArcColor"
    )

    val sweepProgress = ((elapsedMillis % 60_000L).toFloat() / 60_000f).coerceIn(0f, 1f)
    val sweepAngle = sweepProgress * 360f

    Box(
        modifier = Modifier
            .size(dialSize)
            .pressScale(interactionSource = interactionSource, pressedScale = 0.97f)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClickLabel = when (status) {
                    StopwatchUiStatus.IDLE -> "Start stopwatch"
                    StopwatchUiStatus.RUNNING -> "Stop stopwatch"
                    StopwatchUiStatus.PAUSED -> "Resume stopwatch"
                },
                onClick = onDialTap
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerRadius = (size.minDimension / 2f) - 4.dp.toPx()

            // Breathing ambient glow while running
            if (runningGlowAlpha > 0.005f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = runningGlowAlpha),
                            primaryColor.copy(alpha = runningGlowAlpha * 0.3f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = size.minDimension / 2f
                    ),
                    radius = size.minDimension / 2f,
                    center = center
                )
            }

            // Inner dial plate
            val plateRadius = outerRadius - 8.dp.toPx()
            drawCircle(
                color = surfaceColor,
                radius = plateRadius,
                center = center
            )

            // 60 precision tick marks around the perimeter
            val tickOuter = plateRadius - 6.dp.toPx()
            for (i in 0 until 60) {
                val isMajor = i % 5 == 0
                val tickLength = if (isMajor) 8.5.dp.toPx() else 4.dp.toPx()
                val tickInner = tickOuter - tickLength
                val angleRad = Math.toRadians((i * 6.0) - 90.0)
                val cosA = cos(angleRad).toFloat()
                val sinA = sin(angleRad).toFloat()

                val tickFraction = i / 60f
                val isLit = elapsedMillis > 0L && tickFraction <= sweepProgress
                val tickColor = when {
                    isLit && status == StopwatchUiStatus.RUNNING -> primaryColor.copy(alpha = if (isMajor) 0.9f else 0.55f)
                    isLit && status == StopwatchUiStatus.PAUSED -> secondaryColor.copy(alpha = if (isMajor) 0.7f else 0.4f)
                    isMajor -> tickInactiveColor.copy(alpha = 0.8f)
                    else -> tickInactiveColor.copy(alpha = 0.4f)
                }

                drawLine(
                    color = tickColor,
                    start = Offset(center.x + tickInner * cosA, center.y + tickInner * sinA),
                    end = Offset(center.x + tickOuter * cosA, center.y + tickOuter * sinA),
                    strokeWidth = if (isMajor) 1.8.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Outer track ring
            val arcInset = center.x - plateRadius
            val arcDiameter = plateRadius * 2f
            drawArc(
                color = ringTrackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(arcInset, arcInset),
                size = Size(arcDiameter, arcDiameter),
                style = Stroke(width = 3.5.dp.toPx())
            )

            // Smooth 60-second sweep arc + tip indicator dot
            if (elapsedMillis > 0L) {
                val effectiveSweep = if (sweepAngle < 1f) 1f else sweepAngle
                drawArc(
                    color = arcColor,
                    startAngle = -90f,
                    sweepAngle = effectiveSweep,
                    useCenter = false,
                    topLeft = Offset(arcInset, arcInset),
                    size = Size(arcDiameter, arcDiameter),
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )

                val tipAngleRad = Math.toRadians(sweepAngle.toDouble() - 90.0)
                val tipX = center.x + plateRadius * cos(tipAngleRad).toFloat()
                val tipY = center.y + plateRadius * sin(tipAngleRad).toFloat()

                drawCircle(
                    color = arcColor.copy(alpha = 0.35f),
                    radius = 7.dp.toPx(),
                    center = Offset(tipX, tipY)
                )
                drawCircle(
                    color = arcColor,
                    radius = 4.dp.toPx(),
                    center = Offset(tipX, tipY)
                )
            }
        }

        // Centered Dial Content
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (status == StopwatchUiStatus.RUNNING) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(primaryColor.copy(alpha = dotAlpha))
                    )
                }
                Text(
                    text = when (status) {
                        StopwatchUiStatus.IDLE -> "READY"
                        StopwatchUiStatus.RUNNING -> "RUNNING"
                        StopwatchUiStatus.PAUSED -> "PAUSED"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                    letterSpacing = 1.6.sp,
                    color = when (status) {
                        StopwatchUiStatus.RUNNING -> primaryColor
                        StopwatchUiStatus.PAUSED -> secondaryColor
                        StopwatchUiStatus.IDLE -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            Spacer(modifier = Modifier.height(if (isCompact) 4.dp else 10.dp))

            val formatted = StopwatchEngine.formatStopwatchTime(elapsedMillis)
            val mainFontSize = if (isCompact) 21.sp else 30.sp
            val hundredthsFontSize = if (isCompact) 15.sp else 21.sp
            val splitParts = formatted.split(".")
            val hms = splitParts.getOrElse(0) { "00:00:00" }
            val hundredths = splitParts.getOrElse(1) { "00" }
            val showDimmedZeroHours = hms.startsWith("00:")

            Text(
                text = buildAnnotatedString {
                    if (showDimmedZeroHours) {
                        withStyle(
                            SpanStyle(
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                fontSize = mainFontSize
                            )
                        ) {
                            append("00:")
                        }
                        withStyle(
                            SpanStyle(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = mainFontSize
                            )
                        ) {
                            append(hms.removePrefix("00:"))
                        }
                    } else {
                        withStyle(
                            SpanStyle(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = mainFontSize
                            )
                        ) {
                            append(hms)
                        }
                    }
                    withStyle(
                        SpanStyle(
                            color = if (status == StopwatchUiStatus.RUNNING) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = hundredthsFontSize,
                            fontWeight = FontWeight.Medium
                        )
                    ) {
                        append(".$hundredths")
                    }
                },
                style = TextStyle(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                    letterSpacing = (-0.4).sp
                ),
                maxLines = 1,
                textAlign = TextAlign.Center
            )

            AnimatedVisibility(visible = lapCount > 0) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        shape = CircleShape,
                        color = tokens.highlightFill,
                        border = tokens.strokeSubtle
                    ) {
                        Text(
                            text = String.format(
                                java.util.Locale.getDefault(),
                                "Lap #%02d +%s",
                                lapCount + 1,
                                StopwatchEngine.formatStopwatchTime(currentLapElapsedMillis)
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StopwatchMorphingControls(
    status: StopwatchUiStatus,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onResume: () -> Unit,
    onLap: () -> Unit,
    onReset: () -> Unit
) {
    val tokens = LocalDesignTokens.current
    val primaryCorner by animateDpAsState(
        targetValue = if (status == StopwatchUiStatus.RUNNING) 24.dp else 52.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "primaryButtonMorph"
    )
    val primaryShape = RoundedCornerShape(primaryCorner)
    val secondaryShape = CircleShape

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        when (status) {
            StopwatchUiStatus.IDLE -> {
                Button(
                    onClick = onStart,
                    shape = primaryShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                        .pressScale()
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Start",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            StopwatchUiStatus.RUNNING -> {
                Button(
                    onClick = onStop,
                    shape = primaryShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(84.dp)
                        .pressScale()
                ) {
                    Icon(
                        imageVector = Icons.Default.Pause,
                        contentDescription = null,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Stop",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = onLap,
                        shape = secondaryShape,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = tokens.cardElevated,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        border = tokens.strokeSubtle,
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        modifier = Modifier
                            .weight(1.25f)
                            .height(58.dp)
                            .pressScale()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Flag,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Lap",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    FilledTonalButton(
                        onClick = onReset,
                        shape = secondaryShape,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = tokens.cardContainer,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        border = tokens.strokeSubtle,
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .pressScale()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Reset",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            StopwatchUiStatus.PAUSED -> {
                Button(
                    onClick = onResume,
                    shape = primaryShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(84.dp)
                        .pressScale()
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Resume",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                FilledTonalButton(
                    onClick = onReset,
                    shape = secondaryShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = tokens.cardElevated,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    border = tokens.strokeSubtle,
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .pressScale()
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Save & Reset",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun LapRowCard(
    lap: StopwatchLap,
    modifier: Modifier = Modifier
) {
    val tokens = LocalDesignTokens.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = tokens.cardContainer,
        border = tokens.strokeSubtle,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = String.format(java.util.Locale.getDefault(), "#%02d", lap.lapNumber),
                style = MaterialTheme.typography.labelLarge,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(0.7f)
            )
            Text(
                text = "+${StopwatchEngine.formatStopwatchTime(lap.splitMillis)}",
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = JetBrainsMonoFamily,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1.2f)
            )
            Text(
                text = StopwatchEngine.formatStopwatchTime(lap.totalElapsedMillis),
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1.2f)
            )
        }
    }
}

private fun activityIcon(activityType: StopwatchActivityType) = when (activityType) {
    StopwatchActivityType.PLANK -> Icons.Default.FitnessCenter
    StopwatchActivityType.MEDITATION -> Icons.Default.SelfImprovement
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
