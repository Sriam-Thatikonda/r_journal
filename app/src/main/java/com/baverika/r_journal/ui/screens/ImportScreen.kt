package com.baverika.r_journal.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.baverika.r_journal.repository.JournalRepository
import com.baverika.r_journal.repository.PasswordRepository
import com.baverika.r_journal.repository.QuickNoteRepository
import com.baverika.r_journal.ui.theme.LocalDesignTokens
import com.baverika.r_journal.utils.DbRestoreUtils
import com.baverika.r_journal.utils.ExternalLauncherGuard
import com.baverika.r_journal.utils.ImportUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ImportScreen(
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
    readingRepo: com.baverika.r_journal.repository.ReadingRepository
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val tokens = LocalDesignTokens.current
    val scope = rememberCoroutineScope()

    var isImporting by remember { mutableStateOf(false) }
    var importSuccess by remember { mutableStateOf<Boolean?>(null) }
    var importMessage by remember { mutableStateOf<String?>(null) }

    // Auto-backups
    var backups by remember { mutableStateOf<List<File>>(emptyList()) }
    var showRestoreDialog by remember { mutableStateOf<File?>(null) }

    var pendingEncryptedZipUri by remember { mutableStateOf<Uri?>(null) }
    var importPassphrase by remember { mutableStateOf("") }
    var importPassphraseVisible by remember { mutableStateOf(false) }

    val startZipImport: (Uri, String?) -> Unit = { targetUri, vaultPassphrase ->
        isImporting = true
        ImportUtils.importFromUri(
            context = context,
            uri = targetUri,
            journalRepo = journalRepo,
            quickNoteRepo = quickNoteRepo,
            taskRepo = taskRepo,
            quoteRepo = quoteRepo,
            lifeTrackerRepo = lifeTrackerRepo,
            eventRepo = eventRepo,
            passwordRepo = passwordRepo,
            trackerRepo = trackerRepo,
            challengeRepo = challengeRepo,
            stopwatchRepo = stopwatchRepo,
            readingRepo = readingRepo,
            coroutineScope = scope,
            vaultPassphrase = vaultPassphrase
        ) { success, message ->
            isImporting = false
            importSuccess = success
            importMessage = message
        }
    }

    LaunchedEffect(Unit) {
        backups = withContext(Dispatchers.IO) {
            DbRestoreUtils.getBackups(context)
        }
    }

    // Launcher for picking a ZIP file
    val pickZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { pickedUri ->
            scope.launch {
                val hasEncryptedVault = withContext(Dispatchers.IO) {
                    ImportUtils.containsEncryptedPasswords(context, pickedUri)
                }
                if (hasEncryptedVault) {
                    importPassphrase = ""
                    importPassphraseVisible = false
                    pendingEncryptedZipUri = pickedUri
                } else {
                    startZipImport(pickedUri, null)
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            isImporting -> {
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
                        text = "Restoring Data...",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Importing your backup locally. No internet is used.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            importSuccess != null -> {
                val isSuccess = importSuccess == true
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
                                text = if (isSuccess) "Import Complete" else "Import Failed",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = importMessage ?: "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Button(
                                onClick = { importSuccess = null },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (isSuccess) "Done" else "Try Again")
                            }
                        }
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Import ZIP Hero Card
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(tokens.cardRadius),
                            colors = CardDefaults.cardColors(containerColor = tokens.cardContainer),
                            border = tokens.strokeSubtle
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                                            .border(
                                                1.dp,
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                                CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.UploadFile,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Import from ZIP Backup",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "Merges journals, notes, tasks, habits, reading tracker & more",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Button(
                                    onClick = {
                                        ExternalLauncherGuard.markLaunched()
                                        pickZipLauncher.launch(
                                            arrayOf(
                                                "application/zip",
                                                "application/x-zip-compressed",
                                                "application/octet-stream"
                                            )
                                        )
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Select ZIP File", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    // Auto-Backups Section
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Automatic Backups",
                                style = MaterialTheme.typography.labelMedium,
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
                                if (backups.isEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(18.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.History,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "No automatic backups found yet.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        backups.forEachIndexed { index, file ->
                                            BackupItem(file = file, onClick = { showRestoreDialog = file })
                                            if (index < backups.lastIndex) {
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
                    }
                }
            }
        }

        // Passphrase prompt for encrypted Vault exports
        pendingEncryptedZipUri?.let { encryptedZipUri ->
            AlertDialog(
                onDismissRequest = {
                    importPassphrase = ""
                    pendingEncryptedZipUri = null
                },
                title = { Text("Encrypted Vault Detected") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "This backup contains passphrase-protected Vault passwords. Enter the backup passphrase to import them, or skip Vault passwords.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedTextField(
                            value = importPassphrase,
                            onValueChange = { importPassphrase = it },
                            label = { Text("Backup Passphrase") },
                            singleLine = true,
                            visualTransformation = if (importPassphraseVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { importPassphraseVisible = !importPassphraseVisible }) {
                                    Icon(
                                        imageVector = if (importPassphraseVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = if (importPassphraseVisible) "Hide passphrase" else "Show passphrase"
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
                            val pass = importPassphrase
                            importPassphrase = ""
                            pendingEncryptedZipUri = null
                            startZipImport(encryptedZipUri, pass)
                        },
                        enabled = importPassphrase.isNotBlank()
                    ) {
                        Text("Decrypt & Import")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            importPassphrase = ""
                            pendingEncryptedZipUri = null
                            startZipImport(encryptedZipUri, null)
                        }
                    ) {
                        Text("Skip Vault")
                    }
                }
            )
        }

        // Restore Confirmation Dialog
        if (showRestoreDialog != null) {
            AlertDialog(
                onDismissRequest = { showRestoreDialog = null },
                title = { Text("Restore Backup?") },
                text = {
                    Text("This will overwrite your current data with the backup from:\n\n${formatDate(showRestoreDialog!!.lastModified())}\n\nThe app will restart immediately after restoration.")
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val fileToRestore = showRestoreDialog!!
                            showRestoreDialog = null
                            isImporting = true

                            scope.launch {
                                val success = withContext(Dispatchers.IO) {
                                    DbRestoreUtils.restoreBackup(context, fileToRestore)
                                }

                                if (success) {
                                    val packageManager = context.packageManager
                                    val intent = packageManager.getLaunchIntentForPackage(context.packageName)
                                    val componentName = intent?.component
                                    val mainIntent = android.content.Intent.makeRestartActivityTask(componentName)
                                    context.startActivity(mainIntent)
                                    Runtime.getRuntime().exit(0)
                                } else {
                                    isImporting = false
                                    importSuccess = false
                                    importMessage = "Failed to restore database file."
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Restore & Restart")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showRestoreDialog = null }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}

@Composable
fun BackupItem(file: File, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Restore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = formatDate(file.lastModified()),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "Tap to restore & restart",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        ) {
            Text(
                text = "${file.length() / 1024} KB",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}

private fun formatDate(timestamp: Long): String {
    return SimpleDateFormat("MMM d, yyyy  h:mm a", Locale.getDefault()).format(Date(timestamp))
}
