package com.baverika.r_journal.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import com.baverika.r_journal.MainActivity
import com.baverika.r_journal.R
import com.baverika.r_journal.data.local.entity.StopwatchActivityType
import com.baverika.r_journal.receiver.WidgetActionReceiver
import com.baverika.r_journal.repository.SettingsRepository
import com.baverika.r_journal.repository.StopwatchRepository
import com.baverika.r_journal.stopwatch.StopwatchEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class StopwatchWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        const val ACTION_SELECT_PLANK = "com.baverika.r_journal.ACTION_STOPWATCH_SELECT_PLANK"
        const val ACTION_SELECT_MEDITATION = "com.baverika.r_journal.ACTION_STOPWATCH_SELECT_MEDITATION"
        const val ACTION_START_OR_RESUME = "com.baverika.r_journal.ACTION_STOPWATCH_START_OR_RESUME"
        const val ACTION_STOP = "com.baverika.r_journal.ACTION_STOPWATCH_STOP"
        const val ACTION_LAP = "com.baverika.r_journal.ACTION_STOPWATCH_LAP"
        const val ACTION_RESET = "com.baverika.r_journal.ACTION_STOPWATCH_RESET"

        fun requestUpdate(context: Context) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val appWidgetIds = appWidgetManager.getAppWidgetIds(
                ComponentName(context, StopwatchWidgetProvider::class.java)
            )
            for (id in appWidgetIds) {
                updateAppWidget(context, appWidgetManager, id)
            }
        }

        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val appContext = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                val repo = StopwatchRepository.getInstance(appContext)
                val snapshot = repo.ensureRestored()
                val activeState = snapshot.activeState
                val laps = if (activeState != null) {
                    repo.getLapsForSessionSync(activeState.sessionId)
                } else {
                    emptyList()
                }
                val settingsRepo = SettingsRepository(appContext)
                val selectedActivity = activeState?.activityType ?: settingsRepo.stopwatchWidgetActivity

                withContext(Dispatchers.Main) {
                    val views = RemoteViews(appContext.packageName, R.layout.widget_stopwatch)
                    WidgetUpdateUtils.applyWidgetBackground(appContext, views, R.id.widget_root)

                    val isSessionActive = activeState != null
                    val isRunning = activeState?.isRunning == true

                    // Top Activity Segmented Toggle
                    bindActivityTab(
                        views = views,
                        viewId = R.id.widget_tab_plank,
                        label = StopwatchActivityType.PLANK.displayName,
                        isSelected = selectedActivity == StopwatchActivityType.PLANK,
                        isSessionActive = isSessionActive
                    )
                    bindActivityTab(
                        views = views,
                        viewId = R.id.widget_tab_meditation,
                        label = StopwatchActivityType.MEDITATION.displayName,
                        isSelected = selectedActivity == StopwatchActivityType.MEDITATION,
                        isSessionActive = isSessionActive
                    )

                    // Native Chronometer synchronized with StopwatchEngine elapsedRealtime math
                    views.setChronometerCountDown(R.id.widget_chronometer, false)
                    val chronometerBase = when {
                        activeState == null -> SystemClock.elapsedRealtime()
                        isRunning -> activeState.lastStartElapsedRealtimeMillis - activeState.accumulatedMillis
                        else -> SystemClock.elapsedRealtime() - activeState.accumulatedMillis
                    }
                    views.setChronometer(R.id.widget_chronometer, chronometerBase, null, isRunning)

                    // Status & Latest Lap Line
                    val statusText = when {
                        activeState == null -> "READY • ${selectedActivity.displayName.uppercase(Locale.US)}"
                        isRunning && laps.isEmpty() -> "RUNNING • Tap Lap to split"
                        isRunning -> {
                            val latestLap = laps.first()
                            "RUNNING • #${latestLap.lapNumber} +${StopwatchEngine.formatStopwatchTime(latestLap.splitMillis)}"
                        }
                        laps.isEmpty() -> "PAUSED • ${selectedActivity.displayName.uppercase(Locale.US)}"
                        else -> "PAUSED • ${laps.size} lap${if (laps.size == 1) "" else "s"}"
                    }
                    views.setTextViewText(R.id.widget_status_line, statusText)

                    // State-Adaptive Controls
                    views.setViewVisibility(
                        R.id.widget_controls_idle,
                        if (activeState == null) View.VISIBLE else View.GONE
                    )
                    views.setViewVisibility(
                        R.id.widget_controls_running,
                        if (isRunning) View.VISIBLE else View.GONE
                    )
                    views.setViewVisibility(
                        R.id.widget_controls_paused,
                        if (activeState != null && !isRunning) View.VISIBLE else View.GONE
                    )

                    // Open Stopwatch screen inside the app
                    val openAppIntent = Intent(appContext, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        putExtra("navigate_to", "stopwatch")
                    }
                    val openAppPendingIntent = PendingIntent.getActivity(
                        appContext,
                        1001,
                        openAppIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.widget_open_app, openAppPendingIntent)
                    views.setOnClickPendingIntent(R.id.widget_timer_area, openAppPendingIntent)

                    // Action Broadcasts via non-exported WidgetActionReceiver
                    views.setOnClickPendingIntent(
                        R.id.widget_tab_plank,
                        actionPendingIntent(appContext, ACTION_SELECT_PLANK, 2001)
                    )
                    views.setOnClickPendingIntent(
                        R.id.widget_tab_meditation,
                        actionPendingIntent(appContext, ACTION_SELECT_MEDITATION, 2002)
                    )
                    val startPendingIntent = actionPendingIntent(appContext, ACTION_START_OR_RESUME, 2003)
                    views.setOnClickPendingIntent(R.id.widget_btn_start, startPendingIntent)
                    views.setOnClickPendingIntent(R.id.widget_btn_resume, startPendingIntent)
                    views.setOnClickPendingIntent(
                        R.id.widget_btn_stop,
                        actionPendingIntent(appContext, ACTION_STOP, 2004)
                    )
                    views.setOnClickPendingIntent(
                        R.id.widget_btn_lap,
                        actionPendingIntent(appContext, ACTION_LAP, 2005)
                    )
                    val resetPendingIntent = actionPendingIntent(appContext, ACTION_RESET, 2006)
                    views.setOnClickPendingIntent(R.id.widget_btn_reset_running, resetPendingIntent)
                    views.setOnClickPendingIntent(R.id.widget_btn_reset_paused, resetPendingIntent)

                    appWidgetManager.updateAppWidget(appWidgetId, views)
                }
            }
        }

        private fun bindActivityTab(
            views: RemoteViews,
            viewId: Int,
            label: String,
            isSelected: Boolean,
            isSessionActive: Boolean
        ) {
            val displayText = if (isSelected && isSessionActive) "🔒 $label" else label
            views.setTextViewText(viewId, displayText)
            if (isSelected) {
                views.setInt(viewId, "setBackgroundResource", R.drawable.widget_stopwatch_pill_active)
                views.setTextColor(viewId, Color.parseColor("#0A0B0E"))
            } else {
                views.setInt(viewId, "setBackgroundResource", 0)
                views.setTextColor(
                    viewId,
                    Color.parseColor(if (isSessionActive) "#66B0BEC5" else "#B0BEC5")
                )
            }
        }

        private fun actionPendingIntent(
            context: Context,
            actionName: String,
            requestCode: Int
        ): PendingIntent {
            val intent = Intent(context, WidgetActionReceiver::class.java).apply {
                action = actionName
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
