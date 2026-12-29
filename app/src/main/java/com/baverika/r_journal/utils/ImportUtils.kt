// app/src/main/java/com/baverika/r_journal/utils/ImportUtils.kt

package com.baverika.r_journal.utils

import android.content.Context
import android.net.Uri
import android.os.Environment
import com.baverika.r_journal.data.local.entity.ChatMessage
import com.baverika.r_journal.data.local.entity.JournalEntry
import com.baverika.r_journal.data.local.entity.QuickNote
import com.baverika.r_journal.repository.JournalRepository
import com.baverika.r_journal.repository.QuickNoteRepository
import com.baverika.r_journal.repository.PasswordRepository
import com.baverika.r_journal.data.local.entity.Password
import com.baverika.r_journal.utils.SecurityUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.zip.ZipInputStream

object ImportUtils {

    fun containsEncryptedPasswords(context: Context, uri: Uri): Boolean {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ZipInputStream(stream).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory && entry.name.endsWith("passwords.enc.json")) {
                            return true
                        }
                        entry = zis.nextEntry
                    }
                    false
                }
            } ?: false
        } catch (_: Exception) {
            false
        }
    }

    fun importFromUri(
        context: Context,
        uri: Uri,
        journalRepo: JournalRepository,
        quickNoteRepo: QuickNoteRepository,
        taskRepo: com.baverika.r_journal.repository.TaskRepository,
        quoteRepo: com.baverika.r_journal.quotes.data.QuoteRepository,
        lifeTrackerRepo: com.baverika.r_journal.repository.LifeTrackerRepository,
        eventRepo: com.baverika.r_journal.repository.EventRepository,
        passwordRepo: PasswordRepository,
        trackerRepo: com.baverika.r_journal.repository.TrackerRepository,
        challengeRepo: com.baverika.r_journal.repository.ChallengeRepository,
        stopwatchRepo: com.baverika.r_journal.repository.StopwatchRepository? = null,
        readingRepo: com.baverika.r_journal.repository.ReadingRepository? = null,
        coroutineScope: CoroutineScope,
        vaultPassphrase: String? = null,
        onResult: (Boolean, String) -> Unit
    ) {
        coroutineScope.launch(Dispatchers.IO) {
            try {
                context.contentResolver.openInputStream(uri)?.use { inputStream ->
                    importFromInputStream(
                        context, 
                        inputStream, 
                        uri, 
                        journalRepo, 
                        quickNoteRepo, 
                        taskRepo, 
                        quoteRepo, 
                        lifeTrackerRepo, 
                        eventRepo,
                        passwordRepo,
                        trackerRepo,
                        challengeRepo,
                        stopwatchRepo,
                        readingRepo,
                        vaultPassphrase,
                        onResult
                    )
                } ?: throw Exception("Could not open input stream for URI: $uri")
            } catch (e: Exception) {
                e.printStackTrace()
                onResult(false, "Failed to open file: ${e.message}")
            }
        }
    }

    private suspend fun importFromInputStream(
        context: Context,
        inputStream: InputStream,
        uri: Uri,
        journalRepo: JournalRepository,
        quickNoteRepo: QuickNoteRepository,
        taskRepo: com.baverika.r_journal.repository.TaskRepository,
        quoteRepo: com.baverika.r_journal.quotes.data.QuoteRepository,
        lifeTrackerRepo: com.baverika.r_journal.repository.LifeTrackerRepository,
        eventRepo: com.baverika.r_journal.repository.EventRepository,
        passwordRepo: PasswordRepository,
        trackerRepo: com.baverika.r_journal.repository.TrackerRepository,
        challengeRepo: com.baverika.r_journal.repository.ChallengeRepository,
        stopwatchRepo: com.baverika.r_journal.repository.StopwatchRepository? = null,
        readingRepo: com.baverika.r_journal.repository.ReadingRepository? = null,
        vaultPassphrase: String?,
        onResult: (Boolean, String) -> Unit
    ) {
        try {
            var journalCount = 0
            var quickNoteCount = 0
            var imageCount = 0
            var taskCount = 0
            var habitCount = 0
            var quoteCount = 0
            var trackerCount = 0
            var eventCount = 0
            var passwordCount = 0
            var countersCount = 0
            var challengeCount = 0
            var stopwatchCount = 0
            var bookCount = 0
            var readingAttemptCount = 0

            // Temporary storage for image files
            val tempImagesDir = File(context.cacheDir, "import_temp_images").apply { mkdirs() }
            val imageMap = mutableMapOf<String, File>() // Map of ZIP path to temp file
            val gson = com.google.gson.GsonBuilder()
                .registerTypeAdapter(LocalDate::class.java, com.google.gson.JsonSerializer<LocalDate> { src, _, _ ->
                    com.google.gson.JsonPrimitive(src.toString())
                })
                .registerTypeAdapter(LocalDate::class.java, com.google.gson.JsonDeserializer<LocalDate> { json, _, _ ->
                    LocalDate.parse(json.asString)
                })
                .registerTypeAdapter(LocalDateTime::class.java, com.google.gson.JsonSerializer<LocalDateTime> { src, _, _ ->
                    com.google.gson.JsonPrimitive(src.toString())
                })
                .registerTypeAdapter(LocalDateTime::class.java, com.google.gson.JsonDeserializer<LocalDateTime> { json, _, _ ->
                    LocalDateTime.parse(json.asString)
                })
                .registerTypeAdapter(LocalTime::class.java, com.google.gson.JsonSerializer<LocalTime> { src, _, _ ->
                    com.google.gson.JsonPrimitive(src.toString())
                })
                .registerTypeAdapter(LocalTime::class.java, com.google.gson.JsonDeserializer<LocalTime> { json, _, _ ->
                    LocalTime.parse(json.asString)
                })
                .create()

            val tempCanonicalRoot = tempImagesDir.canonicalPath + File.separator
            ZipInputStream(inputStream).use { zis ->
                var zipEntry = zis.nextEntry

                // First pass: Extract all images and voice notes to temp storage safely (preserve relative paths)
                while (zipEntry != null) {
                    if (!zipEntry.isDirectory && (zipEntry.name.startsWith("images/") || zipEntry.name.startsWith("voice_notes/"))) {
                        try {
                            val tempFile = File(tempImagesDir, zipEntry.name)
                            if (tempFile.canonicalPath.startsWith(tempCanonicalRoot)) {
                                tempFile.parentFile?.mkdirs()
                                FileOutputStream(tempFile).use { fos ->
                                    zis.copyTo(fos)
                                }
                                imageMap[zipEntry.name] = tempFile
                                imageCount++
                            }
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                    zipEntry = zis.nextEntry
                }
            }

            // Second pass: Process markdown and JSON files
            // We MUST collect all JSON blobs first before inserting,
            // because ZipInputStream is forward-only and FK order matters.
            val jsonPayloads = mutableMapOf<String, String>()

            context.contentResolver.openInputStream(uri)?.use { secondStream ->
                ZipInputStream(secondStream).use { zis ->
                    var zipEntry = zis.nextEntry
                    while (zipEntry != null) {
                        if (!zipEntry.isDirectory) {
                            when {
                                zipEntry.name.endsWith(".md") -> {
                                    val content = zis.bufferedReader().readText()
                                    when {
                                        zipEntry.name.contains("journals/") -> {
                                            val entry = parseJournalEntryMarkdown(context, content, imageMap)
                                            entry?.let {
                                                journalRepo.upsertEntry(it)
                                                journalCount++
                                            }
                                        }
                                        zipEntry.name.contains("quick_notes/") -> {
                                            val note = parseQuickNoteMarkdown(content)
                                            note?.let {
                                                quickNoteRepo.upsertNote(it)
                                                quickNoteCount++
                                            }
                                        }
                                    }
                                }
                                zipEntry.name.endsWith(".json") -> {
                                    // Collect all JSON payloads — insert AFTER the loop in FK-safe order
                                    jsonPayloads[zipEntry.name] = zis.bufferedReader().readText()
                                }
                            }
                        }
                        zipEntry = zis.nextEntry
                    }
                }
            }

            // ── Insert JSON data in FK-safe order ──────────────────────────────────
            // 1. Task categories (parent of tasks)
            jsonPayloads.entries.firstOrNull { it.key.endsWith("task_categories.json") }?.let { (_, content) ->
                try {
                    val categories = gson.fromJson(content, Array<com.baverika.r_journal.data.local.entity.TaskCategory>::class.java)
                    categories.forEach { taskRepo.insertCategory(it) }
                } catch (e: Exception) { e.printStackTrace() }
            }

            // 2. Tasks (depends on task_categories)
            jsonPayloads.entries.firstOrNull { it.key.endsWith("tasks.json") }?.let { (_, content) ->
                try {
                    val tasks = gson.fromJson(content, Array<com.baverika.r_journal.data.local.entity.Task>::class.java)
                    tasks.forEach { taskRepo.insertTask(it) }
                    taskCount = tasks.size
                } catch (e: Exception) { e.printStackTrace() }
            }

            // 3. Habits (parent of habit_logs)
            jsonPayloads.entries.firstOrNull { it.key.endsWith("habits.json") }?.let { (_, content) ->
                try {
                    val habits = gson.fromJson(content, Array<com.baverika.r_journal.data.local.entity.Habit>::class.java)
                    habits.forEach { journalRepo.addHabit(it) }
                    habitCount = habits.size
                } catch (e: Exception) { e.printStackTrace() }
            }

            // 4. Habit logs (depends on habits — must come AFTER habits are inserted)
            jsonPayloads.entries.firstOrNull { it.key.endsWith("habit_logs.json") }?.let { (_, content) ->
                try {
                    val logs = gson.fromJson(content, Array<com.baverika.r_journal.data.local.entity.HabitLog>::class.java)
                    logs.forEach { log ->
                        journalRepo.toggleHabitCompletion(log.habitId, log.dateMillis, true)
                    }
                } catch (e: Exception) { e.printStackTrace() }
            }

            // 5. Life trackers (parent of life_tracker_entries)
            jsonPayloads.entries.firstOrNull { it.key.endsWith("life_trackers.json") }?.let { (_, content) ->
                try {
                    val trackers = gson.fromJson(content, Array<com.baverika.r_journal.data.local.entity.LifeTracker>::class.java)
                    trackers.forEach { lifeTrackerRepo.insertTracker(it) }
                    trackerCount = trackers.size
                } catch (e: Exception) { e.printStackTrace() }
            }

            // 6. Life tracker entries (depends on life_trackers — must come AFTER trackers are inserted)
            jsonPayloads.entries.firstOrNull { it.key.endsWith("life_tracker_entries.json") }?.let { (_, content) ->
                try {
                    val entries = gson.fromJson(content, Array<com.baverika.r_journal.data.local.entity.LifeTrackerEntry>::class.java)
                    entries.forEach { lifeTrackerRepo.insertEntry(it) }
                } catch (e: Exception) { e.printStackTrace() }
            }

            // 7. Events (no FK dependencies)
            jsonPayloads.entries.firstOrNull { it.key.endsWith("events.json") }?.let { (_, content) ->
                try {
                    val events = gson.fromJson(content, Array<com.baverika.r_journal.data.local.entity.Event>::class.java)
                    events.forEach { eventRepo.insertEvent(it) }
                    eventCount = events.size
                } catch (e: Exception) { e.printStackTrace() }
            }

            // 8. Quotes (no FK dependencies)
            jsonPayloads.entries.firstOrNull { it.key.endsWith("quotes.json") }?.let { (_, content) ->
                try {
                    val quotes = gson.fromJson(content, Array<com.baverika.r_journal.quotes.data.QuoteEntity>::class.java)
                    quotes.forEach { quoteRepo.insertQuote(it) }
                    quoteCount = quotes.size
                } catch (e: Exception) { e.printStackTrace() }
            }

            // 9. Passwords (supports passphrase-encrypted passwords.enc.json and legacy passwords.json)
            var vaultImportError: String? = null
            val encryptedPasswordsBlob = jsonPayloads.entries.firstOrNull { it.key.endsWith("passwords.enc.json") }?.value
            val legacyPasswordsJson = jsonPayloads.entries.firstOrNull { it.key.endsWith("passwords.json") }?.value

            val resolvedPasswordsJson: String? = when {
                encryptedPasswordsBlob != null -> {
                    if (vaultPassphrase.isNullOrBlank()) {
                        vaultImportError = "Vault passwords skipped (no backup passphrase entered)."
                        null
                    } else {
                        try {
                            SecurityUtils.decryptWithPassphrase(encryptedPasswordsBlob, vaultPassphrase)
                        } catch (e: Exception) {
                            vaultImportError = "Vault passwords could not be decrypted (incorrect passphrase)."
                            null
                        }
                    }
                }
                legacyPasswordsJson != null -> legacyPasswordsJson
                else -> null
            }

            resolvedPasswordsJson?.let { content ->
                try {
                    val passwords = gson.fromJson(content, Array<Password>::class.java)
                    passwords.forEach { pw ->
                        val encryptedHistory = pw.history.map { hItem ->
                            hItem.copy(passwordValue = SecurityUtils.encrypt(hItem.passwordValue))
                        }
                        val encryptedPassword = pw.copy(
                            passwordValue = SecurityUtils.encrypt(pw.passwordValue),
                            history = encryptedHistory
                        )
                        passwordRepo.insertPassword(encryptedPassword)
                    }
                    passwordCount = passwords.size
                } catch (e: Exception) {
                    e.printStackTrace()
                    vaultImportError = "Failed to import vault passwords: ${e.message}"
                }
            }

            // 10. Trackers (parent of tracker_history)
            jsonPayloads.entries.firstOrNull { it.key.endsWith("trackers.json") }?.let { (_, content) ->
                try {
                    val trackers = gson.fromJson(content, Array<com.baverika.r_journal.data.local.entity.Tracker>::class.java)
                    trackers.forEach { trackerRepo.insertTracker(it) }
                    countersCount = trackers.size
                } catch (e: Exception) { e.printStackTrace() }
            }

            // 11. Tracker History (depends on trackers — must come AFTER trackers are inserted)
            jsonPayloads.entries.firstOrNull { it.key.endsWith("tracker_history.json") }?.let { (_, content) ->
                try {
                    val history = gson.fromJson(content, Array<com.baverika.r_journal.data.local.entity.TrackerHistory>::class.java)
                    history.forEach { trackerRepo.insertHistory(it) }
                } catch (e: Exception) { e.printStackTrace() }
            }

            // 12. Challenges (no FK dependencies)
            jsonPayloads.entries.firstOrNull { it.key.endsWith("challenges.json") }?.let { (_, content) ->
                try {
                    val challenges = gson.fromJson(content, Array<com.baverika.r_journal.data.ChallengeEntity>::class.java)
                    challenges.forEach { challengeRepo.insertChallengeEntity(it) }
                    challengeCount = challenges.size
                } catch (e: Exception) { e.printStackTrace() }
            }

            // 13. Mine Journal
            var mineCount = 0
            jsonPayloads.entries.firstOrNull { it.key.endsWith("mine_journal.json") }?.let { (_, content) ->
                try {
                    val mineEntry = gson.fromJson(content, JournalEntry::class.java)
                    val imageStorageDir = File(context.filesDir, "Pictures").apply { mkdirs() }
                    val voiceStorageDir = File(context.filesDir, "VoiceNotes").apply { mkdirs() }

                    val restoredMessages = mineEntry.messages.map { msg ->
                        var newImageUri = msg.imageUri
                        var newVoiceUri = msg.voiceNoteUri

                        msg.imageUri?.let { imagePath ->
                            val imageName = File(imagePath).name
                            val zipImagePath = "images/mine/$imageName"
                            imageMap[zipImagePath]?.let { tempImageFile ->
                                val permanentFile = File(imageStorageDir, imageName)
                                tempImageFile.copyTo(permanentFile, overwrite = true)
                                newImageUri = permanentFile.absolutePath
                            }
                        }

                        msg.voiceNoteUri?.let { voicePath ->
                            val voiceName = File(voicePath).name
                            val zipVoicePath = "voice_notes/mine/$voiceName"
                            imageMap[zipVoicePath]?.let { tempVoiceFile ->
                                val permanentFile = File(voiceStorageDir, voiceName)
                                tempVoiceFile.copyTo(permanentFile, overwrite = true)
                                newVoiceUri = permanentFile.absolutePath
                            }
                        }

                        msg.copy(imageUri = newImageUri, voiceNoteUri = newVoiceUri)
                    }

                    journalRepo.upsertEntry(mineEntry.copy(messages = restoredMessages))
                    mineCount = restoredMessages.size
                } catch (e: Exception) { e.printStackTrace() }
            }

            // 14. Stopwatch Sessions & Laps (FK-safe transactional import)
            if (stopwatchRepo != null) {
                val sessionsJson = jsonPayloads.entries.firstOrNull { it.key.endsWith("stopwatch_sessions.json") }?.value
                val lapsJson = jsonPayloads.entries.firstOrNull { it.key.endsWith("stopwatch_laps.json") }?.value
                if (sessionsJson != null) {
                    try {
                        val sessions = gson.fromJson(
                            sessionsJson,
                            Array<com.baverika.r_journal.data.local.entity.StopwatchSession>::class.java
                        ).toList()
                        val laps = if (lapsJson != null) {
                            gson.fromJson(
                                lapsJson,
                                Array<com.baverika.r_journal.data.local.entity.StopwatchLap>::class.java
                            ).toList()
                        } else {
                            emptyList()
                        }
                        stopwatchRepo.importCompletedSessions(sessions, laps)
                        stopwatchCount = sessions.count { it.durationMillis > 0L }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }

            // 15. Reading Tracker Books & Attempts (FK-safe transactional import)
            if (readingRepo != null) {
                val booksJson = jsonPayloads.entries.firstOrNull { it.key.endsWith("books.json") }?.value
                val attemptsJson = jsonPayloads.entries.firstOrNull { it.key.endsWith("reading_attempts.json") }?.value
                if (booksJson != null) {
                    try {
                        val books = gson.fromJson(
                            booksJson,
                            Array<com.baverika.r_journal.data.local.entity.BookEntity>::class.java
                        ).toList()
                        val attempts = if (attemptsJson != null) {
                            gson.fromJson(
                                attemptsJson,
                                Array<com.baverika.r_journal.data.local.entity.ReadingAttemptEntity>::class.java
                            ).toList()
                        } else {
                            emptyList()
                        }
                        readingRepo.importBooksAndAttempts(books, attempts)
                        bookCount = books.size
                        readingAttemptCount = attempts.size
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }

            // Clean up temp files
            tempImagesDir.deleteRecursively()

            val mineMsg = if (mineCount > 0) ", $mineCount mine messages" else ""
            val stopwatchMsg = if (stopwatchCount > 0) ", $stopwatchCount stopwatch sessions" else ""
            val readingMsg = if (bookCount > 0) ", $bookCount books ($readingAttemptCount attempts)" else ""
            val vaultNote = if (vaultImportError != null) "\n\nNote: $vaultImportError" else ""
            onResult(
                true,
                "Imported: $journalCount journals$mineMsg, $quickNoteCount notes, $taskCount tasks, $habitCount habits, $quoteCount quotes, $trackerCount life trackers, $countersCount trackers, $challengeCount challenges$stopwatchMsg$readingMsg, $eventCount events, $passwordCount passwords$vaultNote"
            )
        } catch (e: Exception) {
            e.printStackTrace()
            onResult(false, "Import failed: ${e.message}")
        }
    }

    private fun parseJournalEntryMarkdown(
        context: Context,
        content: String,
        imageMap: Map<String, File>
    ): JournalEntry? {
        return try {
            val lines = content.lines()
            var inFrontMatter = false
            val frontMatterLines = mutableListOf<String>()
            val contentLines = mutableListOf<String>()

            for (line in lines) {
                if (line.trim() == "---") {
                    inFrontMatter = !inFrontMatter
                    continue
                }
                if (inFrontMatter) {
                    frontMatterLines.add(line)
                } else {
                    contentLines.add(line)
                }
            }

            // Parse front matter
            val metaData = mutableMapOf<String, String?>()
            for (fmLine in frontMatterLines) {
                val parts = fmLine.split(":", limit = 2)
                if (parts.size == 2) {
                    metaData[parts[0].trim()] = parts[1].trim()
                }
            }

            val id = metaData["id"] ?: return null
            val dateString = metaData["date"] ?: return null
            val localDate = LocalDate.parse(dateString, DateTimeFormatter.ISO_LOCAL_DATE)
            val startOfDayMillis = localDate.atStartOfDay(ZoneId.systemDefault()).toEpochSecond() * 1000

            val mood = metaData["mood"]
            val tagsString = metaData["tags"]
            val tags = if (tagsString != null) {
                tagsString.removePrefix("[").removeSuffix("]")
                    .split(",").map { it.trim().removeSurrounding("\"") }.filter { it.isNotBlank() }
            } else {
                emptyList()
            }

            // Parse messages with image restoration
            val messages = mutableListOf<ChatMessage>()
            val imageStorageDir = File(context.filesDir, "Pictures").apply { mkdirs() }
            val voiceStorageDir = File(context.filesDir, "VoiceNotes").apply { mkdirs() }

            for (line in contentLines) {
                if (line.isBlank()) continue

                // Parse message line (supports image-only headers with empty content)
                val messageRegex = Regex("""\*\*\[([^\]]+)\] \((\d{2}:\d{2}:\d{2})\):\*\*(?: (.*))?""")
                val matchResult = messageRegex.find(line)

                if (matchResult != null) {
                    val role = matchResult.groupValues[1]
                    val timeString = matchResult.groupValues[2]
                    val content = matchResult.groupValues[3]
                    val time = LocalTime.parse(timeString, DateTimeFormatter.ofPattern("HH:mm:ss"))
                    val timestamp = localDate.atTime(time)
                        .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

                    messages.add(
                        ChatMessage(
                            role = role,
                            content = content,
                            timestamp = timestamp,
                            imageUri = null // Will be set in next step if exists
                        )
                    )
                }

                // Check for image reference
                val imageRegex = Regex("""!\[Image\]\(\.\.\/\.\.\/images\/${localDate}\/(.+)\)""")
                val imageMatch = imageRegex.find(line)

                if (imageMatch != null && messages.isNotEmpty()) {
                    val imageName = File(imageMatch.groupValues[1]).name
                    val zipImagePath = "images/${localDate}/$imageName"

                    // Find the temp image file and copy it to permanent storage
                    imageMap[zipImagePath]?.let { tempImageFile ->
                        try {
                            val permanentFile = File(imageStorageDir, imageName)
                            tempImageFile.copyTo(permanentFile, overwrite = true)

                            // Update the last message with the restored image path
                            val lastMessage = messages.last()
                            messages[messages.lastIndex] = lastMessage.copy(
                                imageUri = permanentFile.absolutePath
                            )
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                }

                // Check for voice note reference
                val voiceRegex = Regex("""🎤 \[Voice Note - (\d+)s\]\(\.\.\/\.\.\/voice_notes\/${localDate}\/(.+)\)""")
                val voiceMatch = voiceRegex.find(line)

                if (voiceMatch != null && messages.isNotEmpty()) {
                    val durationSec = voiceMatch.groupValues[1].toLongOrNull() ?: 0L
                    val voiceName = File(voiceMatch.groupValues[2]).name
                    val zipVoicePath = "voice_notes/${localDate}/$voiceName"

                    imageMap[zipVoicePath]?.let { tempVoiceFile ->
                        try {
                            val permanentFile = File(voiceStorageDir, voiceName)
                            tempVoiceFile.copyTo(permanentFile, overwrite = true)

                            val lastMessage = messages.last()
                            messages[messages.lastIndex] = lastMessage.copy(
                                content = if (lastMessage.content == "🎤 Voice Note") "" else lastMessage.content,
                                voiceNoteUri = permanentFile.absolutePath,
                                voiceNoteDuration = durationSec * 1000
                            )
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                }
            }

            JournalEntry(
                id = id,
                dateMillis = startOfDayMillis,
                messages = messages,
                tags = tags,
                mood = mood
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun parseQuickNoteMarkdown(content: String): QuickNote? {
        return try {
            val lines = content.lines()
            var inFrontMatter = false
            val frontMatterLines = mutableListOf<String>()
            val contentLines = mutableListOf<String>()

            for (line in lines) {
                if (line.trim() == "---") {
                    inFrontMatter = !inFrontMatter
                    continue
                }
                if (inFrontMatter) {
                    frontMatterLines.add(line)
                } else {
                    contentLines.add(line)
                }
            }

            // Parse front matter
            val metaData = mutableMapOf<String, String?>()
            for (fmLine in frontMatterLines) {
                val parts = fmLine.split(":", limit = 2)
                if (parts.size == 2) {
                    metaData[parts[0].trim()] = parts[1].trim()
                }
            }

            val id = metaData["id"] ?: return null
            val title = metaData["title"] ?: "Untitled"
            val createdAtString = metaData["created_at"]
            val timestamp = if (createdAtString != null) {
                LocalDateTime.parse(createdAtString, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
                    .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            } else {
                System.currentTimeMillis()
            }

            // Skip the markdown title line if present
            val noteContent = contentLines
                .dropWhile { it.startsWith("#") || it.isBlank() }
                .joinToString("\n")

            QuickNote(
                id = id,
                title = title,
                content = noteContent,
                timestamp = timestamp
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}