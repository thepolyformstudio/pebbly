package com.pebbly.app.feature.widget

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.pebbly.app.MainActivity
import com.pebbly.app.PebblyApplication
import com.pebbly.app.core.database.AppExperienceMode
import com.pebbly.app.core.database.PebbleLedgerEntity
import com.pebbly.app.core.database.PetSpecies
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalTime

class PebblyGlanceWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as PebblyApplication
        val container = app.container
        val db = container.database

        val pet = db.petStateDao().getPetStateOnce()
        val prefs = container.preferences.preferences.first()
        val today = LocalDate.now().toEpochDay()
        val tasks = db.taskDao().getTasksForDayOnce(today)
        val nowTime = LocalTime.now()
        val topTwo = container.scoringEngine.rankTasks(
            tasks = tasks.filter { !it.isCompleted },
            selectedEnergy = com.pebbly.app.core.database.EnergyLevel.MEDIUM,
            currentHourOfDay = nowTime.hour,
            currentMinuteOfDay = nowTime.hour * 60 + nowTime.minute,
            isWeatherRainy = prefs.cachedWeatherIsRainy
        ).take(2).map { it.task }

        val isPro = prefs.experienceMode == AppExperienceMode.PROFESSIONAL
        val pendingCount = tasks.count { !it.isCompleted }
        val speciesEmoji = (pet?.species ?: PetSpecies.PUPPY).emoji
        val petMood = when {
            isPro -> "Agenda • $pendingCount pending"
            pet?.adventureEndsAtEpochMillis != null -> "$speciesEmoji ${pet.name} • On Adventure!"
            else -> "$speciesEmoji ${pet?.name ?: "Barnaby"} • ${pet?.adventureEnergy ?: 0}% Energy"
        }
        val widgetBg = when {
            isPro && prefs.proDarkTheme -> Color(0xFF12141A)
            isPro -> Color(0xFFF5F6F8)
            else -> Color(0xFFFAF6F0)
        }
        val primaryText = if (isPro && prefs.proDarkTheme) Color(0xFFECEFF4) else Color(0xFF111827)
        val mutedText = if (isPro && prefs.proDarkTheme) Color(0xFF9CA3AF) else Color(0xFF6B7280)
        val cardBg = if (isPro && prefs.proDarkTheme) Color(0xFF1A1D25) else Color(0xFFFFFFFF)
        val actionColor = if (isPro) Color(0xFF3B82F6) else Color(0xFF6BBF8E)

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ColorProvider(widgetBg))
                    .padding(12.dp)
                    .clickable(actionStartActivity<MainActivity>())
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = petMood,
                        style = TextStyle(
                            color = ColorProvider(primaryText),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        ),
                        modifier = GlanceModifier.defaultWeight()
                    )
                    if (!isPro) {
                        Text(
                            text = "🪨 ${pet?.pebbles ?: 0}",
                            style = TextStyle(
                                color = ColorProvider(mutedText),
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.sp
                            )
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.height(8.dp))

                if (topTwo.isEmpty()) {
                    Text(
                        text = if (isPro) "No pending tasks today." else "All clear today — tap to add a gentle task",
                        style = TextStyle(
                            color = ColorProvider(mutedText),
                            fontSize = 12.sp
                        )
                    )
                } else {
                    topTwo.forEach { task ->
                        Row(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .background(ColorProvider(cardBg))
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .clickable(
                                    actionRunCallback<CompleteWidgetTaskAction>(
                                        actionParametersOf(TASK_ID_KEY to task.id)
                                    )
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "○ ${task.title}",
                                style = TextStyle(
                                    color = ColorProvider(primaryText),
                                    fontSize = 12.sp
                                ),
                                maxLines = 1,
                                modifier = GlanceModifier.defaultWeight()
                            )
                            Text(
                                text = if (isPro) "Done ✓" else "Feed ✓",
                                style = TextStyle(
                                    color = ColorProvider(actionColor),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    companion object {
        val TASK_ID_KEY = ActionParameters.Key<Long>("widget_task_id")

        suspend fun refreshAll(context: Context) {
            runCatching {
                val manager = GlanceAppWidgetManager(context)
                if (manager.getGlanceIds(PebblyGlanceWidget::class.java).isNotEmpty()) {
                    PebblyGlanceWidget().updateAll(context)
                }
            }
        }
    }
}

class CompleteWidgetTaskAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val taskId = parameters[PebblyGlanceWidget.TASK_ID_KEY] ?: return
        val app = context.applicationContext as PebblyApplication
        val container = app.container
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
                        reason = "Widget tap: ${task.title}"
                    )
                )
            }
            container.alarmScheduler.cancelTaskAlerts(task.id)
        }
        PebblyGlanceWidget.refreshAll(context)
    }
}

class PebblyGlanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PebblyGlanceWidget()
}
