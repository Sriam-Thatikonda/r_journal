package com.baverika.r_journal.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.baverika.r_journal.MainActivity
import com.baverika.r_journal.R
import com.baverika.r_journal.receiver.NotificationActionReceiver

object AppNotificationManager {

    const val CHANNEL_TASKS = "task_reminders"
    const val CHANNEL_HABITS = "habit_reminders"
    const val CHANNEL_BACKUP = "backup_reminders"
    const val CHANNEL_JOURNAL = "journal_reminders"
    const val CHANNEL_EVENTS = "event_reminders"

    const val GROUP_TASKS = "group_task_reminders"

    const val NOTIF_ID_TASK_GROUP_SUMMARY = 1000
    const val NOTIF_ID_DAILY_TASK_SUMMARY = 1001
    const val NOTIF_ID_OVERDUE_TASKS = 1002
    const val NOTIF_ID_HABIT_REVIEW = 2001
    const val NOTIF_ID_BACKUP_REMINDER = 3001
    const val NOTIF_ID_JOURNAL_PROMPT = 4001
    const val NOTIF_ID_EVENT_PREFIX = 5000

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val tasksChannel = NotificationChannel(
                CHANNEL_TASKS,
                "Tasks & Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Task due dates, alarms, and daily task briefings"
                enableVibration(true)
            }

            val habitsChannel = NotificationChannel(
                CHANNEL_HABITS,
                "Habits & Streaks",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Evening habit check-ins and streak preservation alerts"
            }

            val backupChannel = NotificationChannel(
                CHANNEL_BACKUP,
                "Backup & Data Safety",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Periodic reminders to back up and protect your data"
            }

            val journalChannel = NotificationChannel(
                CHANNEL_JOURNAL,
                "Daily Journal & Reflection",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Evening reflection prompts and journaling reminders"
            }

            val eventsChannel = NotificationChannel(
                CHANNEL_EVENTS,
                "Events & Celebrations",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Birthday, anniversary, and special event alerts"
                enableVibration(true)
            }

            notificationManager.createNotificationChannels(
                listOf(tasksChannel, habitsChannel, backupChannel, journalChannel, eventsChannel)
            )
        }
    }

    private fun createNavPendingIntent(context: Context, route: String, reqCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("navigate_to", route)
        }
        return PendingIntent.getActivity(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createPublicVersion(
        context: Context,
        channelId: String,
        title: String,
        subText: String = "Notification content hidden"
    ): android.app.Notification {
        return NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_task_notification)
            .setContentTitle(title)
            .setContentText(subText)
            .build()
    }

    // --- 1. TASKS ---

    fun showTaskReminder(
        context: Context,
        taskId: String,
        taskTitle: String,
        priorityLabel: String? = null,
        subtitle: String? = null
    ) {
        createChannels(context)
        val notifId = taskId.hashCode()
        val safeReqBase = (notifId and 0x1FFFFFFF) * 4
        val contentIntent = createNavPendingIntent(context, "edit_task/$taskId", notifId)

        // Mark Done Action
        val doneIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_TASK_MARK_DONE
            putExtra(NotificationActionReceiver.EXTRA_TASK_ID, taskId)
            putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notifId)
        }
        val donePendingIntent = PendingIntent.getBroadcast(
            context,
            safeReqBase + 1,
            doneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Snooze 1h Action
        val snoozeIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_TASK_SNOOZE
            putExtra(NotificationActionReceiver.EXTRA_TASK_ID, taskId)
            putExtra(NotificationActionReceiver.EXTRA_TASK_TITLE, taskTitle)
            putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notifId)
        }
        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            safeReqBase + 2,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Snooze Tomorrow 9 AM Action
        val tomorrowIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_TASK_SNOOZE_TOMORROW
            putExtra(NotificationActionReceiver.EXTRA_TASK_ID, taskId)
            putExtra(NotificationActionReceiver.EXTRA_TASK_TITLE, taskTitle)
            putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notifId)
        }
        val tomorrowPendingIntent = PendingIntent.getBroadcast(
            context,
            safeReqBase + 3,
            tomorrowIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val displayTitle = if (!priorityLabel.isNullOrBlank()) "$priorityLabel · $taskTitle" else taskTitle
        val displayBody = subtitle?.takeIf { it.isNotBlank() } ?: "Task reminder"

        val notification = NotificationCompat.Builder(context, CHANNEL_TASKS)
            .setSmallIcon(R.drawable.ic_task_notification)
            .setContentTitle(displayTitle)
            .setContentText(displayBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(displayBody))
            .setGroup(GROUP_TASKS)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(createPublicVersion(context, CHANNEL_TASKS, "Task Reminder"))
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .addAction(0, "Mark Done", donePendingIntent)
            .addAction(0, "Snooze 1h", snoozePendingIntent)
            .addAction(0, "Tomorrow", tomorrowPendingIntent)
            .build()

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(notifId, notification)

        // Group summary so multiple active task reminders stack cleanly
        val summary = NotificationCompat.Builder(context, CHANNEL_TASKS)
            .setSmallIcon(R.drawable.ic_task_notification)
            .setContentTitle("Task Reminders")
            .setContentText("Tap to view your tasks")
            .setGroup(GROUP_TASKS)
            .setGroupSummary(true)
            .setContentIntent(createNavPendingIntent(context, "tasks", NOTIF_ID_TASK_GROUP_SUMMARY))
            .setAutoCancel(true)
            .build()
        notificationManager.notify(NOTIF_ID_TASK_GROUP_SUMMARY, summary)
    }

    fun showDailyTaskSummary(context: Context, count: Int, sampleTitles: List<String>) {
        createChannels(context)
        val contentIntent = createNavPendingIntent(context, "tasks", NOTIF_ID_DAILY_TASK_SUMMARY)
        val title = "Today · $count task${if (count > 1) "s" else ""}"

        val inboxStyle = NotificationCompat.InboxStyle().setBigContentTitle(title)
        sampleTitles.take(5).forEach { inboxStyle.addLine("• $it") }
        if (count > 5) {
            inboxStyle.setSummaryText("+${count - 5} more due today")
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_TASKS)
            .setSmallIcon(R.drawable.ic_task_notification)
            .setContentTitle(title)
            .setContentText(sampleTitles.firstOrNull() ?: "$count task${if (count > 1) "s" else ""} scheduled for today")
            .setStyle(inboxStyle)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(createPublicVersion(context, CHANNEL_TASKS, "Today's Tasks"))
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .build()

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIF_ID_DAILY_TASK_SUMMARY, notification)
    }

    fun showOverdueTasks(context: Context, count: Int, sampleTitles: List<String> = emptyList()) {
        createChannels(context)
        val contentIntent = createNavPendingIntent(context, "tasks", NOTIF_ID_OVERDUE_TASKS)
        val title = "Overdue · $count task${if (count > 1) "s" else ""}"

        val inboxStyle = NotificationCompat.InboxStyle().setBigContentTitle(title)
        sampleTitles.take(3).forEach { inboxStyle.addLine("• $it") }
        if (count > 3) {
            inboxStyle.setSummaryText("+${count - 3} more overdue")
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_TASKS)
            .setSmallIcon(R.drawable.ic_task_notification)
            .setContentTitle(title)
            .setContentText(sampleTitles.firstOrNull() ?: "You have $count overdue task${if (count > 1) "s" else ""}")
            .setStyle(if (sampleTitles.isNotEmpty()) inboxStyle else null)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(createPublicVersion(context, CHANNEL_TASKS, "Overdue Tasks"))
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .addAction(0, "View Tasks", contentIntent)
            .build()

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIF_ID_OVERDUE_TASKS, notification)
    }

    // --- 2. HABITS ---

    fun showHabitReview(context: Context, pendingCount: Int, pendingHabitNames: String) {
        val names = pendingHabitNames.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        showHabitReview(context, pendingCount, names, singleHabitId = null, singleHabitDateMillis = 0L)
    }

    fun showHabitReview(
        context: Context,
        pendingCount: Int,
        pendingHabitNames: List<String>,
        singleHabitId: String? = null,
        singleHabitDateMillis: Long = 0L
    ) {
        createChannels(context)
        val contentIntent = createNavPendingIntent(context, "habits", NOTIF_ID_HABIT_REVIEW)

        val title = if (pendingCount == 1 && pendingHabitNames.isNotEmpty()) {
            "Habit check-in · ${pendingHabitNames.first()}"
        } else {
            "Evening Check-in · $pendingCount habits left"
        }

        val summaryLine = if (pendingCount == 1) {
            "Not checked off yet today"
        } else {
            pendingHabitNames.take(2).joinToString(", ")
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_HABITS)
            .setSmallIcon(R.drawable.ic_task_notification)
            .setContentTitle(title)
            .setContentText(summaryLine)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(createPublicVersion(context, CHANNEL_HABITS, "Habit Check-in"))
            .setContentIntent(contentIntent)
            .setAutoCancel(true)

        if (pendingCount > 1 && pendingHabitNames.isNotEmpty()) {
            val inboxStyle = NotificationCompat.InboxStyle().setBigContentTitle(title)
            pendingHabitNames.take(5).forEach { inboxStyle.addLine("• $it") }
            if (pendingCount > 5) {
                inboxStyle.setSummaryText("+${pendingCount - 5} more left today")
            }
            builder.setStyle(inboxStyle)
        }

        if (pendingCount == 1 && singleHabitId != null) {
            val doneIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_HABIT_MARK_DONE
                putExtra(NotificationActionReceiver.EXTRA_HABIT_ID, singleHabitId)
                putExtra(NotificationActionReceiver.EXTRA_DATE_MILLIS, singleHabitDateMillis)
                putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, NOTIF_ID_HABIT_REVIEW)
            }
            val donePi = PendingIntent.getBroadcast(
                context,
                NOTIF_ID_HABIT_REVIEW * 10 + 1,
                doneIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Done", donePi)
        }

        val snoozeIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_HABIT_SNOOZE
            putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, NOTIF_ID_HABIT_REVIEW)
        }
        val snoozePi = PendingIntent.getBroadcast(
            context,
            NOTIF_ID_HABIT_REVIEW * 10 + 2,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        builder.addAction(0, "Remind in 1h", snoozePi)

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIF_ID_HABIT_REVIEW, builder.build())
    }

    // --- 3. BACKUP ---

    fun showBackupReminder(context: Context, daysSince: Int) {
        createChannels(context)
        val contentIntent = createNavPendingIntent(context, "export", NOTIF_ID_BACKUP_REMINDER)

        val title = "🛡️ Backup & Protect Your Journal"
        val message = "It has been $daysSince days since your last backup. Tap to export your backup ZIP and safeguard your memories."

        val exportActionIntent = createNavPendingIntent(context, "export", NOTIF_ID_BACKUP_REMINDER + 1)

        val notification = NotificationCompat.Builder(context, CHANNEL_BACKUP)
            .setSmallIcon(R.drawable.ic_task_notification)
            .setContentTitle(title)
            .setContentText("Last backup was $daysSince days ago")
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(createPublicVersion(context, CHANNEL_BACKUP, "Backup Reminder"))
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .addAction(R.drawable.ic_task_notification, "Back Up Now", exportActionIntent)
            .build()

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIF_ID_BACKUP_REMINDER, notification)
    }

    // --- 4. DAILY JOURNAL REFLECTION ---

    fun showJournalPrompt(context: Context) {
        createChannels(context)
        val contentIntent = createNavPendingIntent(context, "chat_input", NOTIF_ID_JOURNAL_PROMPT)

        val title = "✍️ Daily Reflection"
        val message = "How was your day? Take 2 minutes to record your thoughts, feelings, or highlights."

        val notification = NotificationCompat.Builder(context, CHANNEL_JOURNAL)
            .setSmallIcon(R.drawable.ic_task_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(createPublicVersion(context, CHANNEL_JOURNAL, "Daily Reflection"))
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .build()

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIF_ID_JOURNAL_PROMPT, notification)
    }

    // --- 5. EVENTS & BIRTHDAYS ---

    fun showEventAlert(context: Context, eventTitle: String, description: String, eventId: String) {
        createChannels(context)
        val notifId = NOTIF_ID_EVENT_PREFIX + ((eventId.hashCode() and 0x7FFFFFFF) % 1000)
        val contentIntent = createNavPendingIntent(context, "events", notifId)

        val notification = NotificationCompat.Builder(context, CHANNEL_EVENTS)
            .setSmallIcon(R.drawable.ic_task_notification)
            .setContentTitle(eventTitle)
            .setContentText(description)
            .setStyle(NotificationCompat.BigTextStyle().bigText(description))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(createPublicVersion(context, CHANNEL_EVENTS, "Event Reminder"))
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .build()

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(notifId, notification)
    }
}
