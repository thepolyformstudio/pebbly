package com.pebbly.app.feature.alerts

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.pebbly.app.core.database.TaskEntity
import com.pebbly.app.domain.habit.AdventureManager
import com.pebbly.app.workers.AdventureReturnWorker
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

data class AlertTrigger(
    val requestCode: Int,
    val action: String,
    val triggerAtMillis: Long,
    val leadMinutes: Int
)

object AlertTimeCalculator {
    fun requestCodeForPreDue(taskId: Long): Int = (taskId * 10 + 1).toInt()
    fun requestCodeForBubble(taskId: Long): Int = (taskId * 10 + 2).toInt()
    fun requestCodeForDueNow(taskId: Long): Int = (taskId * 10 + 3).toInt()

    fun computeTriggers(
        task: TaskEntity,
        preDueEnabled: Boolean,
        leadMinutes: Int,
        bubbleEnabled: Boolean,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<AlertTrigger> {
        val dueMinute = task.dueMinuteOfDay ?: return emptyList()
        if (!task.alertsEnabled || task.isCompleted) return emptyList()

        val dueDateTime = LocalDate.ofEpochDay(task.scheduledDateEpochDay)
            .atTime(LocalTime.of((dueMinute / 60).coerceIn(0, 23), (dueMinute % 60).coerceIn(0, 59)))
        val dueMillis = dueDateTime.atZone(zoneId).toInstant().toEpochMilli()

        val triggers = mutableListOf<AlertTrigger>()
        if (preDueEnabled && leadMinutes > 0) {
            val preTrigger = dueMillis - leadMinutes * 60_000L
            if (preTrigger > nowMillis) {
                triggers += AlertTrigger(
                    requestCode = requestCodeForPreDue(task.id),
                    action = AlertReceiver.ACTION_PRE_DUE_ALERT,
                    triggerAtMillis = preTrigger,
                    leadMinutes = leadMinutes
                )
            }
        }
        if (bubbleEnabled) {
            val bubbleTrigger = dueMillis - 60_000L
            if (bubbleTrigger > nowMillis) {
                triggers += AlertTrigger(
                    requestCode = requestCodeForBubble(task.id),
                    action = AlertReceiver.ACTION_START_BUBBLE,
                    triggerAtMillis = bubbleTrigger,
                    leadMinutes = 1
                )
            }
        }
        // Always schedule exact start-time alert whenever either pre-due alerts or bubble is enabled
        if ((preDueEnabled || bubbleEnabled) && dueMillis > nowMillis) {
            triggers += AlertTrigger(
                requestCode = requestCodeForDueNow(task.id),
                action = AlertReceiver.ACTION_DUE_NOW_ALERT,
                triggerAtMillis = dueMillis,
                leadMinutes = 0
            )
        }
        return triggers
    }
}

object AlertPermissionHelper {
    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val am = context.getSystemService(AlarmManager::class.java) ?: return false
        return am.canScheduleExactAlarms()
    }

    fun openAppNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openExactAlarmSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(
                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }
}

class AlarmScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    fun scheduleTaskAlerts(
        task: TaskEntity,
        preDueEnabled: Boolean,
        leadMinutes: Int,
        bubbleEnabled: Boolean
    ) {
        cancelTaskAlerts(task.id)
        if (task.id <= 0L) return

        val triggers = AlertTimeCalculator.computeTriggers(
            task = task,
            preDueEnabled = preDueEnabled,
            leadMinutes = leadMinutes,
            bubbleEnabled = bubbleEnabled,
            nowMillis = System.currentTimeMillis()
        )
        triggers.forEach { trig ->
            val intent = Intent(context, AlertReceiver::class.java).apply {
                action = trig.action
                putExtra(AlertReceiver.EXTRA_TASK_ID, task.id)
                putExtra(AlertReceiver.EXTRA_TASK_TITLE, task.title)
                putExtra(AlertReceiver.EXTRA_LEAD_MIN, trig.leadMinutes)
            }
            scheduleExactOrFallback(trig.requestCode, trig.triggerAtMillis, intent)
        }
    }

    fun scheduleUpcomingTasks(
        tasks: List<TaskEntity>,
        preDueEnabled: Boolean,
        leadMinutes: Int,
        bubbleEnabled: Boolean
    ) {
        tasks.forEach { task ->
            scheduleTaskAlerts(task, preDueEnabled, leadMinutes, bubbleEnabled)
        }
    }

    fun cancelTaskAlerts(taskId: Long) {
        if (taskId <= 0L) return
        val targets = listOf(
            AlertTimeCalculator.requestCodeForPreDue(taskId) to AlertReceiver.ACTION_PRE_DUE_ALERT,
            AlertTimeCalculator.requestCodeForBubble(taskId) to AlertReceiver.ACTION_START_BUBBLE,
            AlertTimeCalculator.requestCodeForDueNow(taskId) to AlertReceiver.ACTION_DUE_NOW_ALERT
        )
        targets.forEach { (code, act) ->
            val pending = PendingIntent.getBroadcast(
                context,
                code,
                Intent(context, AlertReceiver::class.java).apply { action = act },
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pending != null) {
                alarmManager?.cancel(pending)
                pending.cancel()
            }
        }
    }

    fun scheduleAdventureReturn() {
        val work = OneTimeWorkRequestBuilder<AdventureReturnWorker>()
            .setInitialDelay(AdventureManager.ADVENTURE_DURATION_MILLIS, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "pebbly_adventure_return",
            ExistingWorkPolicy.REPLACE,
            work
        )
    }

    private fun scheduleExactOrFallback(
        requestCode: Int,
        triggerAtMillis: Long,
        intent: Intent
    ) {
        val pending = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val canExact = AlertPermissionHelper.canScheduleExactAlarms(context)
        if (canExact) {
            alarmManager?.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
        } else {
            alarmManager?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
        }
    }
}
