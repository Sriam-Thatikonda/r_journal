package com.baverika.r_journal.ui.screens.journal

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Camera
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.baverika.r_journal.data.local.entity.ChatMessage
import com.baverika.r_journal.ui.theme.JetBrainsMonoFamily
import com.baverika.r_journal.ui.theme.LocalDesignTokens
import com.baverika.r_journal.ui.theme.MotionSpec
import com.baverika.r_journal.ui.theme.pressScale
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/**
 * Anchored floating glass popover context menu for journal chat messages.
 */
@Composable
fun FloatingMessageContextMenu(
    visible: Boolean,
    message: ChatMessage?,
    anchorRect: Rect?,
    containerSize: IntSize,
    isCurrentEntryToday: Boolean,
    onDismiss: () -> Unit,
    onReply: () -> Unit,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val tokens = LocalDesignTokens.current
    val density = LocalDensity.current
    var menuSize by remember { mutableStateOf(IntSize.Zero) }

    BackHandler(enabled = visible) {
        onDismiss()
    }

    AnimatedVisibility(
        visible = visible && message != null,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(140))
    ) {
        val currentMsg = message ?: return@AnimatedVisibility
        val isUser = currentMsg.role == "user"
        val hasCopyableText = currentMsg.content.isNotBlank()
        val timeLabel = remember(currentMsg.id, currentMsg.timestamp) {
            LocalDateTime
                .ofInstant(Instant.ofEpochMilli(currentMsg.timestamp), ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("h:mm a"))
        }

        val marginPx = with(density) { 16.dp.roundToPx() }
        val gapPx = with(density) { 8.dp.roundToPx() }
        val fallbackWidthPx = with(density) { 228.dp.roundToPx() }
        val effectiveWidth = if (menuSize.width > 0) menuSize.width else fallbackWidthPx
        val effectiveHeight = if (menuSize.height > 0) menuSize.height else with(density) { 200.dp.roundToPx() }

        val maxX = (containerSize.width - effectiveWidth - marginPx).coerceAtLeast(marginPx)
        val maxY = (containerSize.height - effectiveHeight - marginPx).coerceAtLeast(marginPx)

        val rawX = if (anchorRect != null) {
            if (isUser) anchorRect.right.roundToInt() - effectiveWidth else anchorRect.left.roundToInt()
        } else {
            (containerSize.width - effectiveWidth) / 2
        }
        val offsetX = rawX.coerceIn(marginPx, maxX)

        val placeBelow = if (anchorRect != null) {
            anchorRect.bottom + gapPx + effectiveHeight <= containerSize.height - marginPx
        } else {
            true
        }
        val placeAbove = if (anchorRect != null) {
            anchorRect.top - gapPx - effectiveHeight >= marginPx
        } else {
            false
        }
        val rawY = when {
            anchorRect == null -> (containerSize.height - effectiveHeight) / 2
            placeBelow -> anchorRect.bottom.roundToInt() + gapPx
            placeAbove -> anchorRect.top.roundToInt() - gapPx - effectiveHeight
            else -> (containerSize.height - effectiveHeight) / 2
        }
        val offsetY = rawY.coerceIn(marginPx, maxY)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.54f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = scaleIn(
                    initialScale = 0.88f,
                    transformOrigin = TransformOrigin(
                        pivotFractionX = if (isUser) 0.9f else 0.1f,
                        pivotFractionY = if (placeBelow) 0f else 1f
                    ),
                    animationSpec = MotionSpec.tactileSpring()
                ) + fadeIn(tween(160)),
                exit = scaleOut(
                    targetScale = 0.9f,
                    animationSpec = tween(120)
                ) + fadeOut(tween(120)),
                modifier = Modifier.offset { IntOffset(offsetX, offsetY) }
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = tokens.sheetContainer,
                    border = tokens.strokeDefault,
                    shadowElevation = 16.dp,
                    modifier = Modifier
                        .width(228.dp)
                        .onSizeChanged { menuSize = it }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 6.dp)
                    ) {
                        // Compact header preview
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = currentMsg.content.takeIf { it.isNotBlank() }
                                    ?: if (currentMsg.voiceNoteUri != null) "Voice Note"
                                    else if (currentMsg.imageUri != null) "Photo"
                                    else "Entry",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = timeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFamily,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        HorizontalDivider(color = tokens.borderSubtle)

                        PopoverMenuActionItem(
                            icon = Icons.AutoMirrored.Filled.Reply,
                            label = "Reply",
                            onClick = onReply
                        )

                        if (hasCopyableText) {
                            PopoverMenuActionItem(
                                icon = Icons.Default.ContentCopy,
                                label = "Copy",
                                onClick = onCopy
                            )
                        }

                        if (isCurrentEntryToday) {
                            PopoverMenuActionItem(
                                icon = Icons.Default.Edit,
                                label = "Edit",
                                onClick = onEdit
                            )

                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                                color = tokens.borderSubtle
                            )

                            PopoverMenuActionItem(
                                icon = Icons.Default.Delete,
                                label = "Delete",
                                tint = MaterialTheme.colorScheme.error,
                                onClick = onDelete
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PopoverMenuActionItem(
    icon: ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (tint == MaterialTheme.colorScheme.error) tint else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(19.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = tint
        )
    }
}

/**
 * Redesigned glassmorphic Edit message dialog.
 */
@Composable
fun EditMessageDialog(
    editTextValue: TextFieldValue,
    onTextChange: (TextFieldValue) -> Unit,
    focusRequester: FocusRequester,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(100)
        focusRequester.requestFocus()
    }

    val tokens = LocalDesignTokens.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.sheetContainer,
        shape = RoundedCornerShape(tokens.sheetRadius),
        modifier = Modifier.border(1.dp, tokens.borderDefault, RoundedCornerShape(tokens.sheetRadius)),
        icon = {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        },
        title = {
            Text(
                text = "Edit Entry",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            OutlinedTextField(
                value = editTextValue,
                onValueChange = onTextChange,
                placeholder = { Text("Update your reflection...") },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                minLines = 2,
                maxLines = 6
            )
        },
        confirmButton = {
            Button(
                onClick = onSave,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                modifier = Modifier.pressScale()
            ) {
                Text("Save", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shape = CircleShape,
                border = tokens.strokeSubtle,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

/**
 * Redesigned glassmorphic Delete message confirmation dialog.
 */
@Composable
fun DeleteMessageDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalDesignTokens.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.sheetContainer,
        shape = RoundedCornerShape(tokens.sheetRadius),
        modifier = Modifier.border(1.dp, tokens.borderDefault, RoundedCornerShape(tokens.sheetRadius)),
        icon = {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
            }
        },
        title = {
            Text(
                text = "Delete Message?",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = "This message will be permanently removed from this journal entry.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                modifier = Modifier.pressScale()
            ) {
                Text("Delete", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shape = CircleShape,
                border = tokens.strokeSubtle,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

/**
 * ModalBottomSheet for media selection (Camera / Gallery).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaPickerSheet(
    onDismiss: () -> Unit,
    onTakePhoto: () -> Unit,
    onChooseFromGallery: () -> Unit
) {
    val tokens = LocalDesignTokens.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = tokens.sheetContainer,
        shape = RoundedCornerShape(topStart = tokens.sheetRadius, topEnd = tokens.sheetRadius)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Add Media",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
            )

            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

            NavigationDrawerItem(
                icon = { Icon(Icons.Default.Camera, contentDescription = null) },
                label = { Text("Take Photo") },
                selected = false,
                onClick = onTakePhoto,
                modifier = Modifier.padding(horizontal = 12.dp)
            )

            NavigationDrawerItem(
                icon = { Icon(Icons.Default.Image, contentDescription = null) },
                label = { Text("Choose from Gallery") },
                selected = false,
                onClick = onChooseFromGallery,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }
    }
}

/**
 * Exit confirmation dialog for unsaved changes.
 */
@Composable
fun ExitConfirmationDialog(
    onDiscard: () -> Unit,
    onKeepWriting: () -> Unit
) {
    val tokens = LocalDesignTokens.current

    AlertDialog(
        onDismissRequest = onKeepWriting,
        containerColor = tokens.sheetContainer,
        shape = RoundedCornerShape(tokens.sheetRadius),
        modifier = Modifier.border(1.dp, tokens.borderDefault, RoundedCornerShape(tokens.sheetRadius)),
        title = { Text("Discard Unsaved Changes?") },
        text = { Text("You have unsaved text. Are you sure you want to leave?") },
        confirmButton = {
            TextButton(onClick = onDiscard) {
                Text("Discard", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onKeepWriting) {
                Text("Keep Writing")
            }
        }
    )
}
