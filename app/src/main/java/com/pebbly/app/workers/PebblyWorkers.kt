package com.pebbly.app.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.pebbly.app.PebblyApplication
import com.pebbly.app.core.database.PebbleLedgerEntity
import com.pebbly.app.feature.alerts.AlertReceiver
import com.pebbly.app.feature.widget.PebblyGlanceWidget
import kotlinx.coroutines.flow.first
import java.time.LocalDate

class WeatherSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as PebblyApplication).container
        val prefs = container.preferences.preferences.first()
        val snapshot = container.weatherClient
            .fetchCurrentWeather(prefs.weatherLat, prefs.weatherLon)
            .getOrNull() ?: return Result.retry()

        container.preferences.updateCachedWeather(
            code = snapshot.weatherCode,
            tempCelsius = snapshot.temperatureCelsius,
            isRainy = snapshot.isRainy,
            syncedAtMillis = System.currentTimeMillis()
        )
        return Result.success()
    }
}

class DailyPromptWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as PebblyApplication).container
        val today = LocalDate.now().toEpochDay()
        val prefs = container.preferences.preferences.first()
        if (prefs.lastPromptEpochDay == today) return Result.success()

        val prompt = container.dailyPromptClient.fetchDailyPrompt()
        container.preferences.updateDailyPrompt(prompt, today)
        return Result.success()
    }
}

class RoutineMaterializeWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as PebblyApplication).container
        val today = LocalDate.now()
        val epochDay = today.toEpochDay()
        val routines = container.database.routineDao().getActiveRoutinesOnce()
        val existing = container.database.taskDao().getTasksForDayOnce(epochDay)
        val generated = container.routineMaterializer.materializeForDate(routines, existing, today)
        if (generated.isNotEmpty()) {
            container.database.taskDao().insertAll(generated)
            PebblyGlanceWidget.refreshAll(applicationContext)
        }
        val prefs = container.preferences.preferences.first()
        val upcoming = container.database.taskDao().getUpcomingAlertableTasksOnce(epochDay)
        container.alarmScheduler.scheduleUpcomingTasks(
            upcoming,
            prefs.preDueAlertEnabled,
            prefs.preDueLeadMinutes,
            prefs.floatingBubbleEnabled
        )
        return Result.success()
    }
}

class AdventureReturnWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as PebblyApplication).container
        val pet = container.database.petStateDao().getPetStateOnce() ?: return Result.success()
        val now = System.currentTimeMillis()
        if (!container.adventureManager.isAdventureComplete(pet, now)) return Result.success()

        val existingCount = container.database.postcardDao().getAllOnce().size
        val (updatedPet, postcard) = container.adventureManager.completeAdventure(pet, existingCount, now)
        container.database.petStateDao().upsert(updatedPet)
        container.database.postcardDao().insert(postcard)
        container.database.pebbleLedgerDao().insert(
            PebbleLedgerEntity(deltaPebbles = 5, reason = "Adventure return: ${postcard.title}")
        )

        val prefs = container.preferences.preferences.first()
        if (prefs.adventureAlertEnabled) {
            AlertReceiver.postAdventureReturnNotification(applicationContext, updatedPet.name, postcard.title)
        }
        PebblyGlanceWidget.refreshAll(applicationContext)
        return Result.success()
    }
}
