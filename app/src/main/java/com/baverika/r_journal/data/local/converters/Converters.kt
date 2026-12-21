package com.baverika.r_journal.data.local.converters

import android.net.Uri
import androidx.room.TypeConverter
import com.baverika.r_journal.data.local.entity.ChatMessage
import org.json.JSONArray
import org.json.JSONObject

class Converters {

    // -------------------------------
    // ChatMessage converters
    // -------------------------------
    @TypeConverter
    fun fromMessages(messages: List<ChatMessage>?): String {
        if (messages.isNullOrEmpty()) return "[]"
        val array = JSONArray()
        for (msg in messages) {
            val obj = JSONObject()
            obj.put("id", msg.id)
            obj.put("role", msg.role)
            obj.put("content", msg.content)
            obj.put("timestamp", msg.timestamp)
            obj.put("imageUri", msg.imageUri) // nullable

            // Voice note fields
            obj.put("voiceNoteUri", msg.voiceNoteUri)
            obj.put("voiceNoteDuration", msg.voiceNoteDuration)

            // Reply fields (may be null)
            obj.put("replyToMessageId", msg.replyToMessageId)
            obj.put("replyPreview", msg.replyPreview)

            array.put(obj)
        }
        return array.toString()
    }

    @TypeConverter
    fun toMessages(json: String?): List<ChatMessage> {
        if (json.isNullOrEmpty() || json == "[]") return emptyList()
        val array = JSONArray(json)
        val messages = mutableListOf<ChatMessage>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)

            // backwards-compatible reads:
            val id = obj.optString("id", java.util.UUID.randomUUID().toString())
            val role = obj.optString("role", "user")
            val content = obj.optString("content", "")
            val timestamp = if (obj.has("timestamp")) obj.getLong("timestamp") else System.currentTimeMillis()
            val imageUri = obj.optString("imageUri").takeIf { it.isNotBlank() }

            // Voice note fields (backwards compatible - defaults to null/0)
            val voiceNoteUri = obj.optString("voiceNoteUri").takeIf { it.isNotBlank() }
            val voiceNoteDuration = obj.optLong("voiceNoteDuration", 0L)

            // Reply fields using optString so missing keys result in null
            val replyToMessageId = obj.optString("replyToMessageId").takeIf { it.isNotBlank() }
            val replyPreview = obj.optString("replyPreview").takeIf { it.isNotBlank() }

            messages.add(
                ChatMessage(
                    id = id,
                    role = role,
                    content = content,
                    timestamp = timestamp,
                    imageUri = imageUri,
                    voiceNoteUri = voiceNoteUri,
                    voiceNoteDuration = voiceNoteDuration,
                    replyToMessageId = replyToMessageId,
                    replyPreview = replyPreview
                )
            )
        }
        return messages
    }

    // -------------------------------
    // Tags converters (List<String>)
    // -------------------------------
    @TypeConverter
    fun fromTags(tags: List<String>?): String {
        if (tags.isNullOrEmpty()) return "[]"
        val array = JSONArray()
        tags.forEach { array.put(it) }
        return array.toString()
    }

    @TypeConverter
    fun toTags(json: String?): List<String> {
        if (json.isNullOrEmpty() || json == "[]") return emptyList()
        val array = JSONArray(json)
        return List(array.length()) { i -> array.getString(i) }
    }

    // -------------------------------
    // ImageUris converters (List<Uri>)
    // -------------------------------
    @TypeConverter
    fun fromImageUris(uris: List<Uri>?): String {
        if (uris.isNullOrEmpty()) return "[]"
        val array = JSONArray()
        uris.forEach { array.put(it.toString()) }
        return array.toString()
    }

    @TypeConverter
    fun toImageUris(json: String?): List<Uri> {
        if (json.isNullOrEmpty() || json == "[]") return emptyList()
        val array = JSONArray(json)
        return List(array.length()) { i -> Uri.parse(array.getString(i)) }
    }

    // -------------------------------
    // Int List converters (List<Int>)
    // -------------------------------
    @TypeConverter
    fun fromIntList(list: List<Int>?): String {
        if (list.isNullOrEmpty()) return "[]"
        val array = JSONArray()
        list.forEach { array.put(it) }
        return array.toString()
    }

    @TypeConverter
    fun toIntList(json: String?): List<Int> {
        if (json.isNullOrEmpty() || json == "[]") return emptyList()
        val array = JSONArray(json)
        return List(array.length()) { i -> array.getInt(i) }
    }

    // -------------------------------
    // TaskPriority converters
    // -------------------------------
    @TypeConverter
    fun fromTaskPriority(priority: com.baverika.r_journal.data.local.entity.TaskPriority): String {
        return priority.name
    }

    @TypeConverter
    fun toTaskPriority(value: String): com.baverika.r_journal.data.local.entity.TaskPriority {
        return com.baverika.r_journal.data.local.entity.TaskPriority.fromString(value)
    }

    // -------------------------------
    // PasswordType converters
    // -------------------------------
    @TypeConverter
    fun fromPasswordType(type: com.baverika.r_journal.data.local.entity.PasswordType): String {
        return type.name
    }

    @TypeConverter
    fun toPasswordType(value: String): com.baverika.r_journal.data.local.entity.PasswordType {
        return com.baverika.r_journal.data.local.entity.PasswordType.fromString(value)
    }

    // -------------------------------
    // PasswordHistory converters
    // -------------------------------
    @TypeConverter
    fun fromPasswordHistory(history: List<com.baverika.r_journal.data.local.entity.PasswordHistoryItem>?): String {
        if (history.isNullOrEmpty()) return "[]"
        val array = JSONArray()
        for (item in history) {
            val obj = JSONObject()
            obj.put("passwordValue", item.passwordValue)
            obj.put("changedAt", item.changedAt)
            array.put(obj)
        }
        return array.toString()
    }

    @TypeConverter
    fun toPasswordHistory(json: String?): List<com.baverika.r_journal.data.local.entity.PasswordHistoryItem> {
        if (json.isNullOrEmpty() || json == "[]") return emptyList()
        return try {
            val array = JSONArray(json)
            val list = mutableListOf<com.baverika.r_journal.data.local.entity.PasswordHistoryItem>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val passwordValue = obj.optString("passwordValue", "")
                val changedAt = obj.optLong("changedAt", System.currentTimeMillis())
                if (passwordValue.isNotEmpty()) {
                    list.add(com.baverika.r_journal.data.local.entity.PasswordHistoryItem(passwordValue, changedAt))
                }
            }
            list
        } catch (e: Exception) {
            emptyList()
        }
    }

    // -------------------------------
    // Stopwatch converters
    // -------------------------------
    @TypeConverter
    fun fromStopwatchActivityType(type: com.baverika.r_journal.data.local.entity.StopwatchActivityType): String {
        return type.name
    }

    @TypeConverter
    fun toStopwatchActivityType(value: String): com.baverika.r_journal.data.local.entity.StopwatchActivityType {
        return com.baverika.r_journal.data.local.entity.StopwatchActivityType.fromString(value)
    }

    @TypeConverter
    fun fromStopwatchSessionStatus(status: com.baverika.r_journal.data.local.entity.StopwatchSessionStatus): String {
        return status.name
    }

    @TypeConverter
    fun toStopwatchSessionStatus(value: String): com.baverika.r_journal.data.local.entity.StopwatchSessionStatus {
        return com.baverika.r_journal.data.local.entity.StopwatchSessionStatus.fromString(value)
    }

    @TypeConverter
    fun fromReadingStatus(status: com.baverika.r_journal.data.local.entity.ReadingStatus): String {
        return status.name
    }

    @TypeConverter
    fun toReadingStatus(value: String): com.baverika.r_journal.data.local.entity.ReadingStatus {
        return try {
            com.baverika.r_journal.data.local.entity.ReadingStatus.valueOf(value)
        } catch (_: Exception) {
            com.baverika.r_journal.data.local.entity.ReadingStatus.READING
        }
    }
}

