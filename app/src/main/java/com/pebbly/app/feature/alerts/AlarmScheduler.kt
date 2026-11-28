package com.pebbly.app.feature.alerts

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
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

class AlarmScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    fun scheduleTaskAlerts(
        task: TaskEntity,
        preDueEnabled: Boolean,
        leadMinutes: Int,
        bubbleEnabled: Boolean
    ) {
        cancelTaskAlerts(task.id)
        val dueMinute = task.dueMinuteOfDay ?: return
        if (!task.alertsEnabled || task.isCompleted) return

        val dueDateTime = LocalDate.ofEpochDay(task.scheduledDateEpochDay)
            .atTime(LocalTime.of(dueMinute / 60, dueMinute % 60))
        val dueMillis = dueDateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val now = System.currentTimeMillis()

        if (preDueEnabled) {
            val triggerAt = dueMillis - leadMinutes * 60_000L
            if (triggerAt > now) {
                scheduleExactOrFallback(
                    requestCode = (task.id * 10 + 1).toInt(),
                    triggerAtMillis = triggerAt,
                    intent = Intent(context, AlertReceiver::class.java).apply {
                        action = AlertReceiver.ACTION_PRE_DUE_ALERT
                        putExtra(AlertReceiver.EXTRA_TASK_ID, task.id)
                        putExtra(AlertReceiver.EXTRA_TASK_TITLE, task.title)
                        putExtra(AlertReceiver.EXTRA_LEAD_MIN, leadMinutes)
                    }
                )
            }
        }

        if (bubbleEnabled) {
            val bubbleTrigger = dueMillis - 60_000L
            if (bubbleTrigger > now) {
                scheduleExactOrFallback(
                    requestCode = (task.id * 10 + 2).toInt(),
                    triggerAtMillis = bubbleTrigger,
                    intent = Intent(context, AlertReceiver::class.java).apply {
                        action = AlertReceiver.ACTION_START_BUBBLE
                        putExtra(AlertReceiver.EXTRA_TASK_ID, task.id)
                        putExtra(AlertReceiver.EXTRA_TASK_TITLE, task.title)
                    }
                )
            }
        }
    }

    fun cancelTaskAlerts(taskId: Long) {
        val codes = listOf((taskId * 10 + 1).toInt(), (taskId * 10 + 2).toInt())
        codes.forEach { code ->
            val pending = PendingIntent.getBroadcast(
                context,
                code,
                Intent(context, AlertReceiver::class.java),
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
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager?.canScheduleExactAlarms() == true
        } else {
            true
        }
        if (canExact) {
            alarmManager?.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
        } else {
            alarmManager?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
        }
    }
}
