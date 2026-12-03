package com.pebbly.app.feature.alerts

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.pebbly.app.MainActivity
import com.pebbly.app.PebblyApplication
import com.pebbly.app.R
import com.pebbly.app.core.database.AppExperienceMode
import com.pebbly.app.core.database.PebbleLedgerEntity
import com.pebbly.app.feature.widget.PebblyGlanceWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

class AlertReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                handleIntent(context, intent)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun handleIntent(context: Context, intent: Intent) {
        val app = context.applicationContext as PebblyApplication
        val container = app.container
        val prefs = container.preferences.preferences.first()
        val isProMode = prefs.experienceMode == AppExperienceMode.PROFESSIONAL
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
        val taskTitle = intent.getStringExtra(EXTRA_TASK_TITLE) ?: "Scheduled task"

        when (intent.action) {
            ACTION_PRE_DUE_ALERT -> {
                if (prefs.respectDnd && isDndActive(context)) return
                val lead = intent.getIntExtra(EXTRA_LEAD_MIN, prefs.preDueLeadMinutes)
                postTaskAlertNotification(
                    context = context,
                    taskId = taskId,
                    title = taskTitle,
                    leadMinutes = lead,
                    deliveryMode = prefs.deliveryMode,
                    isDueNow = false,
                    isProMode = isProMode
                )
            }
            ACTION_DUE_NOW_ALERT -> {
                if (prefs.respectDnd && isDndActive(context)) return
                postTaskAlertNotification(
                    context = context,
                    taskId = taskId,
                    title = taskTitle,
                    leadMinutes = 0,
                    deliveryMode = prefs.deliveryMode,
                    isDueNow = true,
                    isProMode = isProMode
                )
            }
            ACTION_START_BUBBLE -> {
                if (prefs.respectDnd && isDndActive(context)) return
                if (prefs.floatingBubbleEnabled && Settings.canDrawOverlays(context)) {
                    val serviceIntent = Intent(context, CountdownOverlayService::class.java).apply {
                        putExtra(EXTRA_TASK_ID, taskId)
                        putExtra(EXTRA_TASK_TITLE, taskTitle)
                        putExtra(CountdownOverlayService.EXTRA_IS_PRO, isProMode)
                    }
                    try {
                        ContextCompat.startForegroundService(context, serviceIntent)
                    } catch (_: Throwable) {
                        // Android 14+ may block background FGS without exact-alarm exemption: fall back cleanly to notification.
                        postTaskAlertNotification(
                            context = context,
                            taskId = taskId,
                            title = taskTitle,
                            leadMinutes = 1,
                            deliveryMode = prefs.deliveryMode,
                            isDueNow = false,
                            isProMode = isProMode
                        )
                    }
                } else {
                    postTaskAlertNotification(
                        context = context,
                        taskId = taskId,
                        title = taskTitle,
                        leadMinutes = 1,
                        deliveryMode = prefs.deliveryMode,
                        isDueNow = false,
                        isProMode = isProMode
                    )
                }
            }
            ACTION_COMPLETE_TASK -> {
                val task = container.database.taskDao().getById(taskId) ?: return
                if (!task.isCompleted) {
                    val pet = container.database.petStateDao().getPetStateOnce() ?: return
                    val transition = container.rewardCalculator.toggleTaskCompletion(
                        task = task,
                        petState = pet,
                        nowEpochMillis = System.currentTimeMillis(),
                        todayEpochDay = LocalDate.now().toEpochDay()
                    )
                    val updatedPet = if (transition.triggeredAdventure) {
                        container.alarmScheduler.scheduleAdventureReturn()
                        container.adventureManager.startAdventure(transition.updatedPetState, System.currentTimeMillis())
                    } else {
                        transition.updatedPetState
                    }
                    container.database.taskDao().update(transition.updatedTask)
                    container.database.petStateDao().upsert(container.evolutionEngine.syncUnlockedTraitsCsv(updatedPet))
                    if (transition.reward.pebbleDelta > 0) {
                        container.database.pebbleLedgerDao().insert(
                            PebbleLedgerEntity(
                                deltaPebbles = transition.reward.pebbleDelta,
                                deltaSparks = transition.reward.sparkDelta,
                                reason = "Completed via alert: ${task.title}"
                            )
                        )
                    }
                    container.alarmScheduler.cancelTaskAlerts(task.id)
                    PebblyGlanceWidget.refreshAll(context)
                }
                context.getSystemService(NotificationManager::class.java)?.cancel(taskId.toInt())
            }
            ACTION_SNOOZE_TASK -> {
                val task = container.database.taskDao().getById(taskId)
                if (task != null) {
                    val shifted = ((task.dueMinuteOfDay ?: 0) + 10).coerceAtMost(23 * 60 + 59)
                    val updated = task.copy(dueMinuteOfDay = shifted)
                    container.database.taskDao().update(updated)
                    container.alarmScheduler.scheduleTaskAlerts(
                        updated,
                        prefs.preDueAlertEnabled,
                        prefs.preDueLeadMinutes,
                        prefs.floatingBubbleEnabled
                    )
                }
                context.getSystemService(NotificationManager::class.java)?.cancel(taskId.toInt())
            }
            Intent.ACTION_BOOT_COMPLETED -> {
                val today = LocalDate.now()
                val routines = container.database.routineDao().getActiveRoutinesOnce()
                val existingToday = container.database.taskDao().getTasksForDayOnce(today.toEpochDay())
                val materialized = container.routineMaterializer.materializeForDate(routines, existingToday, today)
                if (materialized.isNotEmpty()) {
                    container.database.taskDao().insertAll(materialized)
                }
                val upcoming = container.database.taskDao().getUpcomingAlertableTasksOnce(today.toEpochDay())
                container.alarmScheduler.scheduleUpcomingTasks(
                    upcoming,
                    prefs.preDueAlertEnabled,
                    prefs.preDueLeadMinutes,
                    prefs.floatingBubbleEnabled
                )
            }
        }
    }

    private fun isDndActive(context: Context): Boolean {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return false
        return nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
    }

    companion object {
        const val ACTION_PRE_DUE_ALERT = "com.pebbly.app.ACTION_PRE_DUE_ALERT"
        const val ACTION_DUE_NOW_ALERT = "com.pebbly.app.ACTION_DUE_NOW_ALERT"
        const val ACTION_START_BUBBLE = "com.pebbly.app.ACTION_START_BUBBLE"
        const val ACTION_COMPLETE_TASK = "com.pebbly.app.ACTION_COMPLETE_TASK"
        const val ACTION_SNOOZE_TASK = "com.pebbly.app.ACTION_SNOOZE_TASK"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_TASK_TITLE = "extra_task_title"
        const val EXTRA_LEAD_MIN = "extra_lead_min"

        fun postPreDueNotification(context: Context, taskId: Long, title: String, leadMinutes: Int) {
            postTaskAlertNotification(context, taskId, title, leadMinutes, "SOUND_VIBRATE", isDueNow = false)
        }

        fun postTaskAlertNotification(
            context: Context,
            taskId: Long,
            title: String,
            leadMinutes: Int,
            deliveryMode: String = "SOUND_VIBRATE",
            isDueNow: Boolean = false,
            isProMode: Boolean = false
        ) {
            if (!AlertPermissionHelper.hasNotificationPermission(context)) return

            val openAppIntent = PendingIntent.getActivity(
                context,
                taskId.toInt(),
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val completeIntent = PendingIntent.getBroadcast(
                context,
                (taskId * 100 + 1).toInt(),
                Intent(context, AlertReceiver::class.java).apply {
                    action = ACTION_COMPLETE_TASK
                    putExtra(EXTRA_TASK_ID, taskId)
                    putExtra(EXTRA_TASK_TITLE, title)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val snoozeIntent = PendingIntent.getBroadcast(
                context,
                (taskId * 100 + 2).toInt(),
                Intent(context, AlertReceiver::class.java).apply {
                    action = ACTION_SNOOZE_TASK
                    putExtra(EXTRA_TASK_ID, taskId)
                    putExtra(EXTRA_TASK_TITLE, title)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val contentTitle = if (isDueNow) "⏰ $title" else "$title starts in $leadMinutes min"
            val contentText = when {
                isProMode && isDueNow -> "Scheduled block is starting now."
                isProMode -> "Upcoming task reminder."
                isDueNow -> "Tap Complete to energise your companion!"
                else -> "Your companion is cheering you on gently."
            }
            val completeLabel = if (isProMode) "Mark Done" else "Complete (Feed Pet)"

            val builder = NotificationCompat.Builder(context, PebblyApplication.CHANNEL_ALERTS)
                .setSmallIcon(R.drawable.ic_pebbly_paw)
                .setContentTitle(contentTitle)
                .setContentText(contentText)
                .setContentIntent(openAppIntent)
                .setAutoCancel(true)
                .setCategory(if (isDueNow) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .addAction(0, completeLabel, completeIntent)
                .addAction(0, "Snooze 10m", snoozeIntent)

            when (deliveryMode) {
                "SILENT" -> builder.setSilent(true)
                "VIBRATE_ONLY" -> builder.setDefaults(NotificationCompat.DEFAULT_VIBRATE)
                else -> builder.setDefaults(NotificationCompat.DEFAULT_ALL)
            }

            context.getSystemService(NotificationManager::class.java)?.notify(taskId.toInt(), builder.build())
        }

        fun postAdventureReturnNotification(context: Context, petName: String, postcardTitle: String) {
            if (!AlertPermissionHelper.hasNotificationPermission(context)) return
            val openAppIntent = PendingIntent.getActivity(
                context,
                9910,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = NotificationCompat.Builder(context, PebblyApplication.CHANNEL_ADVENTURE)
                .setSmallIcon(R.drawable.ic_pebbly_paw)
                .setContentTitle("$petName returned from adventure!")
                .setContentText("New postcard unlocked: $postcardTitle (+5 Pebbles)")
                .setContentIntent(openAppIntent)
                .setAutoCancel(true)
                .build()
            context.getSystemService(NotificationManager::class.java)?.notify(9910, notification)
        }
    }
}
