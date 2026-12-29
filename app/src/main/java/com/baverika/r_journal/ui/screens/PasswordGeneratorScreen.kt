package com.baverika.r_journal.ui.screens

import android.widget.Toast
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.baverika.r_journal.data.local.entity.PasswordType
import com.baverika.r_journal.ui.theme.JetBrainsMonoFamily
import com.baverika.r_journal.ui.viewmodel.PasswordViewModel
import com.baverika.r_journal.utils.ClipboardUtils
import com.baverika.r_journal.utils.PassphraseGenerator
import com.baverika.r_journal.utils.SecurityUtils

private enum class GeneratorMode(val label: String) {
    PASSPHRASE("Passphrase"),
    PIN("PIN"),
    CUSTOM("Custom")
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PasswordGeneratorScreen(
    viewModel: PasswordViewModel,
    onSavedToVault: () -> Unit = {}
) {
    var siteName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var mode by remember { mutableStateOf(GeneratorMode.PASSPHRASE) }
    var numberLength by remember { mutableIntStateOf(4) }
    var generatedPassword by remember { mutableStateOf("") }
    var isPasswordVisible by remember { mutableStateOf(true) }

    var customPassword by remember { mutableStateOf("") }
    var customType by remember { mutableStateOf(PasswordType.PASSWORD) }
    var isCustomVisible by remember { mutableStateOf(true) }

    LaunchedEffect(numberLength, mode) {
        when (mode) {
            GeneratorMode.PASSPHRASE -> generatedPassword = PassphraseGenerator.generate(numberLength)
            GeneratorMode.PIN -> generatedPassword = PassphraseGenerator.generatePin(numberLength)
            GeneratorMode.CUSTOM -> Unit
        }
    }

    val effectivePassword = if (mode == GeneratorMode.CUSTOM) customPassword else generatedPassword
    val effectiveType = when (mode) {
        GeneratorMode.PASSPHRASE -> PasswordType.PASSWORD
        GeneratorMode.PIN -> PasswordType.PIN
        GeneratorMode.CUSTOM -> customType
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SegmentedControl(
            options = GeneratorMode.entries.map { it.label },
            selectedIndex = mode.ordinal,
            onOptionSelected = { index ->
                val newMode = GeneratorMode.entries[index]
                if (mode != newMode) {
                    mode = newMode
                    if (newMode == GeneratorMode.PIN) {
                        numberLength = 6
                    } else if (newMode == GeneratorMode.PASSPHRASE) {
                        numberLength = 4
                    }
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            }
        )

        if (mode == GeneratorMode.CUSTOM) {
            val tokens = com.baverika.r_journal.ui.theme.LocalDesignTokens.current
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(tokens.cardRadius),
                colors = CardDefaults.cardColors(containerColor = tokens.cardContainer),
                border = tokens.strokeSubtle
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = customPassword,
                        onValueChange = { customPassword = it },
                        label = { Text("Password or PIN") },
                        placeholder = { Text("Enter or paste credential") },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            Row {
                                IconButton(onClick = { isCustomVisible = !isCustomVisible }) {
                                    Icon(
                                        imageVector = if (isCustomVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "Toggle visibility",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                if (customPassword.isNotBlank()) {
                                    IconButton(onClick = {
                                        ClipboardUtils.copySensitiveText(context, "Password", customPassword)
                                        Toast.makeText(context, "Copied to clipboard! (Auto-clears in 30s)", Toast.LENGTH_SHORT).show()
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }) {
                                        Icon(
                                            imageVector = Icons.Default.ContentCopy,
                                            contentDescription = "Copy",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        },
                        visualTransformation = if (isCustomVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMonoFamily)
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Type",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FilterChip(
                            selected = customType == PasswordType.PASSWORD,
                            onClick = { customType = PasswordType.PASSWORD },
                            label = { Text("Password") },
                            shape = CircleShape
                        )
                        FilterChip(
                            selected = customType == PasswordType.PIN,
                            onClick = { customType = PasswordType.PIN },
                            label = { Text("PIN") },
                            shape = CircleShape
                        )
                    }
                }
            }
        } else {
            val isPinMode = mode == GeneratorMode.PIN
            UnifiedGeneratorCard(
                password = generatedPassword,
                isVisible = isPasswordVisible,
                onToggleVisibility = { isPasswordVisible = !isPasswordVisible },
                onCopy = {
                    ClipboardUtils.copySensitiveText(context, "Generated Password", generatedPassword)
                    Toast.makeText(context, "Copied to clipboard! (Auto-clears in 30s)", Toast.LENGTH_SHORT).show()
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                },
                onRegenerate = {
                    generatedPassword = if (isPinMode) {
                        PassphraseGenerator.generatePin(numberLength)
                    } else {
                        PassphraseGenerator.generate(numberLength)
                    }
                },
                isPinMode = isPinMode,
                currentLength = numberLength,
                onLengthChange = {
                    if (numberLength != it) {
                        numberLength = it
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
            )
        }

        // Quick Save Section Card
        val quickSaveTokens = com.baverika.r_journal.ui.theme.LocalDesignTokens.current
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(quickSaveTokens.cardRadius),
            colors = CardDefaults.cardColors(containerColor = quickSaveTokens.cardContainer),
            border = quickSaveTokens.strokeSubtle
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SaveAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "SAVE TO VAULT",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ModernInput(
                        value = siteName,
                        onValueChange = { siteName = it },
                        placeholder = "Site / App",
                        icon = Icons.Default.Public,
                        modifier = Modifier.weight(1f)
                    )
                    ModernInput(
                        value = username,
                        onValueChange = { username = it },
                        placeholder = "Username / Email",
                        icon = Icons.Default.Person,
                        modifier = Modifier.weight(1f)
                    )
                }

                val canSave = siteName.isNotBlank() && username.isNotBlank() && effectivePassword.isNotBlank()
                Button(
                    onClick = {
                        if (canSave) {
                            try {
                                val securePassword = SecurityUtils.encrypt(effectivePassword)
                                viewModel.addPassword(siteName.trim(), username.trim(), securePassword, effectiveType)
                                Toast.makeText(context, "Saved to Vault", Toast.LENGTH_SHORT).show()
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onSavedToVault()
                            } catch (e: SecurityException) {
                                Toast.makeText(context, "Encryption failed. Could not save password safely.", Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    enabled = canSave,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            effectivePassword.isBlank() -> "Enter Password to Save"
                            siteName.isBlank() || username.isBlank() -> "Enter Site & Username to Save"
                            else -> "Save to Vault"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

@Composable
fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onOptionSelected: (Int) -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(4.dp)
    ) {
        val itemWidth = maxWidth / options.size
        val offset by animateDpAsState(
            targetValue = itemWidth * selectedIndex,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "segmentOffset"
        )

        Box(
            modifier = Modifier
                .width(itemWidth)
                .fillMaxHeight()
                .offset(x = offset)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .shadow(elevation = 1.dp, shape = CircleShape)
        )

        Row(modifier = Modifier.fillMaxSize()) {
            options.forEachIndexed { index, title ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onOptionSelected(index) }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selectedIndex == index) FontWeight.Bold else FontWeight.Medium,
                        color = if (selectedIndex == index) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun ModernInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = {
            Text(
                placeholder,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
            )
        },
        modifier = modifier,
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        )
    )
}

@Composable
private fun PasswordStrengthBar(
    isPinMode: Boolean,
    currentLength: Int
) {
    val (score, label, color) = remember(isPinMode, currentLength) {
        if (isPinMode) {
            when {
                currentLength < 6 -> Triple(1, "Weak", Color(0xFFE53935))
                currentLength < 8 -> Triple(2, "Fair", Color(0xFFFB8C00))
                currentLength < 12 -> Triple(3, "Strong", Color(0xFF43A047))
                else -> Triple(4, "Very Strong", Color(0xFF1E88E5))
            }
        } else {
            when {
                currentLength <= 2 -> Triple(1, "Weak", Color(0xFFE53935))
                currentLength == 3 -> Triple(2, "Fair", Color(0xFFFB8C00))
                currentLength == 4 -> Triple(3, "Strong", Color(0xFF43A047))
                else -> Triple(4, "Very Strong", Color(0xFF1E88E5))
            }
        }
    }

    val animatedColor by animateColorAsState(
        targetValue = color,
        animationSpec = tween(350),
        label = "strengthColor"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            for (i in 1..4) {
                val filled = i <= score
                val fillFraction by animateFloatAsState(
                    targetValue = if (filled) 1f else 0f,
                    animationSpec = tween(durationMillis = 300),
                    label = "bar_$i"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(fillFraction)
                            .clip(CircleShape)
                            .background(animatedColor)
                    )
                }
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = animatedColor
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun UnifiedGeneratorCard(
    password: String,
    isVisible: Boolean,
    onToggleVisibility: () -> Unit,
    onCopy: () -> Unit,
    onRegenerate: () -> Unit,
    isPinMode: Boolean,
    currentLength: Int,
    onLengthChange: (Int) -> Unit
) {
    val haptic = LocalHapticFeedback.current

    var spinTrigger by remember { mutableIntStateOf(0) }
    val spinRotation by animateFloatAsState(
        targetValue = spinTrigger * 360f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "spinRotation"
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .combinedClickable(
                    onClick = onCopy,
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleVisibility()
                    }
                ),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val dynamicFontSize = when {
                        !isVisible -> 22.sp
                        password.length > 28 -> 16.sp
                        password.length > 20 -> 19.sp
                        else -> 23.sp
                    }

                    Crossfade(
                        targetState = if (isVisible) password else "••••••••••••",
                        animationSpec = tween(220),
                        label = "pwCrossfade"
                    ) { displayText ->
                        Text(
                            text = displayText,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontSize = dynamicFontSize,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = if (isVisible) 0.5.sp else 4.sp,
                                lineHeight = (dynamicFontSize.value + 6).sp
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                PasswordStrengthBar(isPinMode = isPinMode, currentLength = currentLength)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tap to copy • Hold to mask",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.55f)
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalIconButton(
                            onClick = onToggleVisibility,
                            modifier = Modifier.size(36.dp),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                            )
                        ) {
                            Icon(
                                if (isVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Toggle Visibility",
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        FilledTonalIconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                spinTrigger++
                                onRegenerate()
                            },
                            modifier = Modifier.size(36.dp),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                            )
                        ) {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = "Regenerate",
                                modifier = Modifier
                                    .size(18.dp)
                                    .graphicsLayer { rotationZ = spinRotation }
                            )
                        }

                        Button(
                            onClick = onCopy,
                            shape = CircleShape,
                            modifier = Modifier.height(36.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        val lengthOptions = if (isPinMode) listOf(4, 6, 8, 10, 12, 16) else listOf(2, 3, 4, 5, 6)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (isPinMode) "PIN Digits" else "Suffix Digits",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                lengthOptions.forEach { length ->
                    val selected = length == currentLength
                    FilterChip(
                        selected = selected,
                        onClick = { onLengthChange(length) },
                        label = {
                            Text(
                                text = "$length",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        )
                    )
                }
            }
        }
    }
}
