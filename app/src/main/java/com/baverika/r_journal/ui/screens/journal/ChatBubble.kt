package com.baverika.r_journal.ui.screens.journal

import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.baverika.r_journal.R
import com.baverika.r_journal.data.local.entity.ChatMessage
import com.baverika.r_journal.ui.components.VoiceNotePlayer
import com.baverika.r_journal.ui.theme.JetBrainsMonoFamily
import com.baverika.r_journal.ui.theme.LocalDesignTokens
import com.baverika.r_journal.ui.theme.MotionSpec
import java.io.File
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatBubble(
    message: ChatMessage,
    isCurrentEntryToday: Boolean = true,
    isAddedLater: Boolean = false,
    navController: NavController,
    onLongClick: (() -> Unit)? = null,
    onLongClickWithCoordinates: ((LayoutCoordinates?) -> Unit)? = null,
    repliedMessage: ChatMessage? = null,
    onQuoteClick: (() -> Unit)? = null,
    isHighlighted: Boolean = false,
    isMenuFocused: Boolean = false
) {
    val isUser = message.role == "user"
    val tokens = LocalDesignTokens.current
    var bubbleCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val focusScale by animateFloatAsState(
        targetValue = if (isMenuFocused) 1.02f else 1f,
        animationSpec = MotionSpec.tactileSpring(),
        label = "bubbleMenuScale"
    )
    val effectiveLongClick: (() -> Unit)? = when {
        onLongClickWithCoordinates != null -> { { onLongClickWithCoordinates(bubbleCoordinates) } }
        onLongClick != null -> onLongClick
        else -> null
    }

    val timestamp = remember(message.timestamp) {
        LocalDateTime
            .ofInstant(Instant.ofEpochMilli(message.timestamp), ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("h:mm a"))
    }

    val highlightColor by animateColorAsState(
        targetValue = if (isHighlighted) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(durationMillis = 350),
        label = "quoteHighlight"
    )

    val bubbleContainerColor = when {
        isUser -> MaterialTheme.colorScheme.primaryContainer
        else -> tokens.cardElevated
    }

    val textColor = when {
        isUser -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }

    val timeColor = when {
        isUser -> MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.65f)
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
    }

    val bubbleBorder = BorderStroke(
        width = if (isMenuFocused) 1.4.dp else 0.85.dp,
        color = when {
            isMenuFocused -> MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
            isUser -> MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
            else -> tokens.borderSubtle
        }
    )

    val bubbleShape = RoundedCornerShape(
        topStart = 20.dp,
        topEnd = 20.dp,
        bottomStart = if (isUser) 20.dp else 4.dp,
        bottomEnd = if (isUser) 4.dp else 20.dp
    )

    Row(
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(highlightColor)
            .padding(vertical = 4.dp, horizontal = 4.dp)
    ) {
        Column(
            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
        ) {
            if (isAddedLater) {
                val addedDate = remember(message.timestamp) {
                    LocalDateTime
                        .ofInstant(Instant.ofEpochMilli(message.timestamp), ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofPattern("MMM d, yyyy"))
                }
                Text(
                    text = "Added $addedDate",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }

            // Unified Message Bubble Container
            Surface(
                shape = bubbleShape,
                color = bubbleContainerColor,
                border = bubbleBorder,
                tonalElevation = if (isUser) 1.dp else 0.dp,
                shadowElevation = if (isMenuFocused) 10.dp else 0.dp,
                modifier = Modifier
                    .widthIn(min = 84.dp, max = 300.dp)
                    .graphicsLayer {
                        scaleX = focusScale
                        scaleY = focusScale
                    }
                    .onGloballyPositioned { bubbleCoordinates = it }
                    .clip(bubbleShape)
                    .then(
                        if (effectiveLongClick != null) {
                            Modifier.combinedClickable(
                                onClick = {},
                                onLongClick = effectiveLongClick
                            )
                        } else {
                            Modifier
                        }
                    )
            ) {
                Column(modifier = Modifier.padding(4.dp)) {
                    // 1. Embedded Quoted Reply Block
                    repliedMessage?.let { original ->
                        val previewLabel = when {
                            original.content.isNotBlank() -> original.content
                            original.voiceNoteUri != null -> "🎤 Voice Note"
                            original.imageUri != null -> "📷 Photo"
                            else -> "Attachment"
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = if (tokens.isGlassTheme) 0.35f else 0.55f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 4.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onQuoteClick?.invoke() }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .fillMaxHeight()
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                                Column(
                                    modifier = Modifier
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                        .weight(1f)
                                ) {
                                    Text(
                                        text = if (original.role == "user") "You" else original.role.replaceFirstChar { it.uppercaseChar() },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = previewLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = textColor.copy(alpha = 0.85f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // 2. Attached Image
                    message.imageUri?.let { imagePath ->
                        val hasCaption = message.content.isNotBlank()
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 160.dp, max = 260.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .combinedClickable(
                                    onClick = {
                                        val encodedPath = Uri.encode(imagePath)
                                        navController.navigate("image_viewer/$encodedPath")
                                    },
                                    onLongClick = effectiveLongClick
                                )
                        ) {
                            AsyncImage(
                                model = Uri.fromFile(File(imagePath)),
                                contentDescription = "Attached Image",
                                modifier = Modifier.fillMaxWidth(),
                                contentScale = ContentScale.Crop,
                                placeholder = painterResource(R.drawable.ic_launcher_foreground),
                                error = painterResource(R.drawable.ic_launcher_foreground)
                            )

                            // Only show floating timestamp pill on image if there is no text caption below it
                            if (!hasCaption) {
                                Surface(
                                    color = Color.Black.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(8.dp)
                                ) {
                                    Text(
                                        text = timestamp,
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.sp,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    // 3. Voice Note Attachment
                    message.voiceNoteUri?.let { voicePath ->
                        Box(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            VoiceNotePlayer(
                                filePath = voicePath,
                                durationMs = message.voiceNoteDuration,
                                modifier = Modifier,
                                isUserMessage = isUser
                            )
                            if (message.content.isBlank()) {
                                Text(
                                    text = timestamp,
                                    color = timeColor,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(end = 8.dp, bottom = 2.dp)
                                )
                            }
                        }
                    }

                    // 4. Text Content + Bottom-End Timestamp
                    if (message.content.isNotBlank()) {
                        Column(
                            modifier = Modifier
                                .padding(
                                    start = 10.dp,
                                    end = 10.dp,
                                    top = if (message.imageUri != null || repliedMessage != null) 6.dp else 4.dp,
                                    bottom = 4.dp
                                )
                        ) {
                            Text(
                                text = message.content,
                                color = textColor,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    lineHeight = 20.sp
                                )
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = timestamp,
                                color = timeColor,
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                modifier = Modifier.align(Alignment.End)
                            )
                        }
                    }
                }
            }
        }
    }
}