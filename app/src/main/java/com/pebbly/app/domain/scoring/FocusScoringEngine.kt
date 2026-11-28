package com.pebbly.app.domain.scoring

import com.pebbly.app.core.database.EnergyLevel
import com.pebbly.app.core.database.TaskEntity
import com.pebbly.app.core.database.TimeSlot

enum class TaskFilterMode(val label: String) {
    DAY("Day"),
    LOW("Low"),
    MEDIUM("Medium"),
    DEEP("Deep");

    fun toEnergyLevel(): EnergyLevel? = when (this) {
        DAY -> null
        LOW -> EnergyLevel.LOW
        MEDIUM -> EnergyLevel.MEDIUM
        DEEP -> EnergyLevel.DEEP_FOCUS
    }
}

data class ScoredTask(
    val task: TaskEntity,
    val score: Int,
    val weatherTuckedAside: Boolean
)

class FocusScoringEngine {

    fun scoreTask(
        task: TaskEntity,
        selectedEnergy: EnergyLevel,
        currentHourOfDay: Int,
        currentMinuteOfDay: Int,
        isWeatherRainy: Boolean
    ): ScoredTask {
        var score = 0

        // 1. Energy Match (+40)
        if (task.requiredEnergy == selectedEnergy) {
            score += 40
        }

        // 2. Deadline Urgency (+40 to +60)
        task.dueMinuteOfDay?.let { dueMin ->
            val minutesUntilDue = dueMin - currentMinuteOfDay
            score += when {
                minutesUntilDue in -60..90 -> 60
                minutesUntilDue > 90 -> 40
                else -> 45
            }
        }

        // 3. Time-of-Day / Routine Slot (+20 to +30)
        val activeSlot = currentSlotForHour(currentHourOfDay)
        score += if (task.timeSlot == activeSlot) 30 else 10

        // 4. Weather Fit (+25 clear / -50 rainy for Outdoor tasks)
        val weatherTucked = task.isOutdoor && isWeatherRainy
        if (task.isOutdoor) {
            score += if (isWeatherRainy) -50 else 25
        }

        return ScoredTask(task = task, score = score, weatherTuckedAside = weatherTucked)
    }

    fun rankChronologically(
        tasks: List<TaskEntity>,
        isWeatherRainy: Boolean
    ): List<ScoredTask> {
        return tasks.map { task ->
            ScoredTask(
                task = task,
                score = 0,
                weatherTuckedAside = task.isOutdoor && isWeatherRainy
            )
        }.sortedWith(
            compareBy<ScoredTask> { it.task.isCompleted }
                .thenBy { it.task.dueMinuteOfDay ?: Int.MAX_VALUE }
                .thenBy { it.task.id }
        )
    }

    fun rankTasks(
        tasks: List<TaskEntity>,
        selectedEnergy: EnergyLevel,
        currentHourOfDay: Int,
        currentMinuteOfDay: Int,
        isWeatherRainy: Boolean
    ): List<ScoredTask> {
        return tasks.map { task ->
            scoreTask(task, selectedEnergy, currentHourOfDay, currentMinuteOfDay, isWeatherRainy)
        }.sortedWith(
            compareBy<ScoredTask> { it.task.isCompleted }
                .thenByDescending { it.score }
                .thenBy { it.task.dueMinuteOfDay ?: Int.MAX_VALUE }
                .thenBy { it.task.id }
        )
    }

    private fun currentSlotForHour(hour: Int): TimeSlot = when (hour) {
        in 5..11 -> TimeSlot.MORNING
        in 12..17 -> TimeSlot.AFTERNOON
        else -> TimeSlot.EVENING
    }
}
