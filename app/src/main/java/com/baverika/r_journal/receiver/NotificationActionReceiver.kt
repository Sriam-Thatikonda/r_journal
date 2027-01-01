package com.baverika.r_journal.receiver

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.baverika.r_journal.data.local.database.JournalDatabase
import com.baverika.r_journal.data.local.entity.HabitLog
import com.baverika.r_journal.tasks.widget.TaskWidgetProvider
import com.baverika.r_journal.widget.WidgetUpdateUtils
import com.baverika.r_journal.worker.DailyNudgeWorker
import com.baverika.r_journal.worker.TaskReminderWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * Handles interactive action clicks from Task & Habit notifications.
 */
class NotificationActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_TASK_MARK_DONE = "com.baverika.r_journal.ACTION_TASK_MARK_DONE"
        const val ACTION_TASK_SNOOZE = "com.baverika.r_journal.ACTION_TASK_SNOOZE"
        const val ACTION_TASK_SNOOZE_TOMORROW = "com.baverika.r_journal.ACTION_TASK_SNOOZE_TOMORROW"

        const val ACTION_HABIT_MARK_DONE = "com.baverika.r_journal.ACTION_HABIT_MARK_DONE"
        const val ACTION_HABIT_SNOOZE = "com.baverika.r_journal.ACTION_HABIT_SNOOZE"

        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_TASK_TITLE = "extra_task_title"
        const val EXTRA_HABIT_ID = "extra_habit_id"
        const val EXTRA_DATE_MILLIS = "extra_date_millis"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notifId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, 0)

        when (intent.action) {
            ACTION_TASK_MARK_DONE -> {
                val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return
                notificationManager.cancel(notifId)
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val db = JournalDatabase.getDatabase(context)
                        db.taskDao().updateTaskCompletionSync(taskId, true)
                        TaskWidgetProvider.requestUpdate(context)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ACTION_TASK_SNOOZE -> {
                val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return
                notificationManager.cancel(notifId)
                val taskTitle = intent.getStringExtra(EXTRA_TASK_TITLE) ?: "Task Reminder"
                val snoozeTime = System.currentTimeMillis() + 60 * 60 * 1000L
                TaskReminderWorker.scheduleReminder(
                    context = context,
                    taskId = taskId,
                    taskTitle = taskTitle,
                    reminderTimeMillis = snoozeTime
                )
            }

            ACTION_TASK_SNOOZE_TOMORROW -> {
                val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return
                notificationManager.cancel(notifId)
                val taskTitle = intent.getStringExtra(EXTRA_TASK_TITLE) ?: "Task Reminder"
                val tomorrow9am = LocalDate.now()
                    .plusDays(1)
                    .atTime(LocalTime.of(9, 0))
                    .atZone(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
                TaskReminderWorker.scheduleReminder(
                    context = context,
                    taskId = taskId,
                    taskTitle = taskTitle,
                    reminderTimeMillis = tomorrow9am
                )
            }

            ACTION_HABIT_MARK_DONE -> {
                val habitId = intent.getStringExtra(EXTRA_HABIT_ID) ?: return
                val dateMillis = intent.getLongExtra(EXTRA_DATE_MILLIS, 0L)
                if (dateMillis <= 0L) return
                notificationManager.cancel(notifId)
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val db = JournalDatabase.getDatabase(context)
                        db.habitDao().insertHabitLog(
                            HabitLog(
                                habitId = habitId,
                                dateMillis = dateMillis,
                                isCompleted = true
                            )
                        )
                        WidgetUpdateUtils.updateAllWidgets(context)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ACTION_HABIT_SNOOZE -> {
                notificationManager.cancel(notifId)
                val settingsRepo = com.baverika.r_journal.repository.SettingsRepository(context)
                settingsRepo.lastHabitNotifiedDate = ""
                val snoozeWork = OneTimeWorkRequestBuilder<DailyNudgeWorker>()
                    .setInitialDelay(1, TimeUnit.HOURS)
                    .build()
                WorkManager.getInstance(context).enqueueUniqueWork(
                    "habit_snooze_1h",
                    ExistingWorkPolicy.REPLACE,
                    snoozeWork
                )
            }
        }
    }
}
