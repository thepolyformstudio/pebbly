package com.pebbly.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.pebbly.app.core.database.JsonBackupManager
import com.pebbly.app.core.database.PebblyDatabase
import com.pebbly.app.core.database.PreferencesRepository
import com.pebbly.app.core.network.DailyPromptClient
import com.pebbly.app.core.network.WeatherClient
import com.pebbly.app.domain.habit.AdventureManager
import com.pebbly.app.domain.habit.EnergyRewardCalculator
import com.pebbly.app.domain.habit.EvolutionEngine
import com.pebbly.app.domain.habit.PetStorylineEngine
import com.pebbly.app.domain.habit.PetTrickEngine
import com.pebbly.app.domain.habit.SnoozeCheckInDetector
import com.pebbly.app.domain.routine.CustomRoutineGenerator
import com.pebbly.app.domain.scheduleparser.ScheduleTextParser
import com.pebbly.app.domain.scoring.FocusScoringEngine
import com.pebbly.app.domain.scoring.RoutineMaterializer
import com.pebbly.app.feature.alerts.AlarmScheduler
import com.pebbly.app.feature.pro.BillingManager
import com.pebbly.app.workers.DailyPromptWorker
import com.pebbly.app.workers.RoutineMaterializeWorker
import com.pebbly.app.workers.WeatherSyncWorker
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
    val database: PebblyDatabase = PebblyDatabase.getInstance(context)
    val preferences: PreferencesRepository = PreferencesRepository(context)
    val backupManager: JsonBackupManager = JsonBackupManager(database, preferences)

    val weatherClient: WeatherClient = WeatherClient()
    val dailyPromptClient: DailyPromptClient = DailyPromptClient()

    val rewardCalculator: EnergyRewardCalculator = EnergyRewardCalculator()
    val adventureManager: AdventureManager = AdventureManager()
    val evolutionEngine: EvolutionEngine = EvolutionEngine()
    val snoozeDetector: SnoozeCheckInDetector = SnoozeCheckInDetector()
    val petStorylineEngine: PetStorylineEngine = PetStorylineEngine()
    val petTrickEngine: PetTrickEngine = PetTrickEngine()
    val scoringEngine: FocusScoringEngine = FocusScoringEngine()
    val routineMaterializer: RoutineMaterializer = RoutineMaterializer()
    val customRoutineGenerator: CustomRoutineGenerator = CustomRoutineGenerator()
    val scheduleTextParser: ScheduleTextParser = ScheduleTextParser()

    val alarmScheduler: AlarmScheduler = AlarmScheduler(context)
    val billingManager: BillingManager = BillingManager(context, preferences)
}

class PebblyApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        createNotificationChannels()
        scheduleBackgroundWorkers()
    }

    private fun createNotificationChannels() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channels = listOf(
            NotificationChannel(
                CHANNEL_ALERTS,
                "Gentle Task Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Pre-due task nudges and 1-minute countdown fallback"
            },
            NotificationChannel(
                CHANNEL_ADVENTURE,
                "Companion Adventures",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifies when your pet returns from a 2-hour adventure"
            },
            NotificationChannel(
                CHANNEL_OVERLAY,
                "Floating Countdown Bubble",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Foreground service for the 60-second pre-task countdown pill"
            },
            NotificationChannel(
                CHANNEL_FOCUS,
                "Deep Focus App Shield",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Active Deep Focus timer & gentle distraction shield"
            }
        )
        channels.forEach { manager.createNotificationChannel(it) }
    }

    private fun scheduleBackgroundWorkers() {
        val workManager = WorkManager.getInstance(this)
        workManager.enqueueUniquePeriodicWork(
            "pebbly_weather_sync",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<WeatherSyncWorker>(3, TimeUnit.HOURS).build()
        )
        workManager.enqueueUniquePeriodicWork(
            "pebbly_daily_prompt",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<DailyPromptWorker>(12, TimeUnit.HOURS).build()
        )
        workManager.enqueueUniquePeriodicWork(
            "pebbly_routine_materialize",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<RoutineMaterializeWorker>(6, TimeUnit.HOURS).build()
        )
    }

    companion object {
        const val CHANNEL_ALERTS = "pebbly_alerts"
        const val CHANNEL_ADVENTURE = "pebbly_adventure"
        const val CHANNEL_OVERLAY = "pebbly_overlay"
        const val CHANNEL_FOCUS = "pebbly_focus"
    }
}
