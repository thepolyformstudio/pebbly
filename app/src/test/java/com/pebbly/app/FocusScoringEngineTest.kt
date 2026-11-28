package com.pebbly.app

import com.pebbly.app.core.database.EnergyLevel
import com.pebbly.app.core.database.TaskEntity
import com.pebbly.app.core.database.TimeSlot
import com.pebbly.app.domain.scoring.FocusScoringEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusScoringEngineTest {

    private val engine = FocusScoringEngine()

    @Test
    fun outdoorTaskIsDemotedWhenWeatherIsRainy() {
        val outdoorTask = TaskEntity(
            id = 1,
            title = "Park walk",
            requiredEnergy = EnergyLevel.LOW,
            timeSlot = TimeSlot.MORNING,
            scheduledDateEpochDay = 100,
            isOutdoor = true
        )
        val indoorTask = TaskEntity(
            id = 2,
            title = "Organize notes",
            requiredEnergy = EnergyLevel.LOW,
            timeSlot = TimeSlot.MORNING,
            scheduledDateEpochDay = 100,
            isOutdoor = false
        )

        val clearRanked = engine.rankTasks(
            tasks = listOf(indoorTask, outdoorTask),
            selectedEnergy = EnergyLevel.LOW,
            currentHourOfDay = 9,
            currentMinuteOfDay = 540,
            isWeatherRainy = false
        )
        assertEquals(1L, clearRanked.first().task.id)

        val rainyRanked = engine.rankTasks(
            tasks = listOf(indoorTask, outdoorTask),
            selectedEnergy = EnergyLevel.LOW,
            currentHourOfDay = 9,
            currentMinuteOfDay = 540,
            isWeatherRainy = true
        )
        assertEquals(2L, rainyRanked.first().task.id)
        assertTrue(rainyRanked.last().weatherTuckedAside)
    }

    @Test
    fun energyMatchAndDeadlineRiseToTop() {
        val deepWorkDueSoon = TaskEntity(
            id = 10,
            title = "Pitch deck",
            requiredEnergy = EnergyLevel.DEEP_FOCUS,
            timeSlot = TimeSlot.AFTERNOON,
            scheduledDateEpochDay = 100,
            dueMinuteOfDay = 900
        )
        val lowEnergyNoDue = TaskEntity(
            id = 11,
            title = "Clean desk",
            requiredEnergy = EnergyLevel.LOW,
            timeSlot = TimeSlot.AFTERNOON,
            scheduledDateEpochDay = 100
        )

        val ranked = engine.rankTasks(
            tasks = listOf(lowEnergyNoDue, deepWorkDueSoon),
            selectedEnergy = EnergyLevel.DEEP_FOCUS,
            currentHourOfDay = 14,
            currentMinuteOfDay = 840,
            isWeatherRainy = false
        )
        assertEquals(10L, ranked.first().task.id)
    }

    @Test
    fun dayModeRanksTasksStrictlyChronologically() {
        val lateTask = TaskEntity(
            id = 20,
            title = "Sleep",
            requiredEnergy = EnergyLevel.LOW,
            scheduledDateEpochDay = 100,
            dueMinuteOfDay = 22 * 60 + 30
        )
        val morningTask = TaskEntity(
            id = 21,
            title = "Wake up",
            requiredEnergy = EnergyLevel.LOW,
            scheduledDateEpochDay = 100,
            dueMinuteOfDay = 6 * 60 + 30
        )
        val afternoonTask = TaskEntity(
            id = 22,
            title = "Tuition",
            requiredEnergy = EnergyLevel.DEEP_FOCUS,
            scheduledDateEpochDay = 100,
            dueMinuteOfDay = 15 * 60 + 30
        )
        val untimedTask = TaskEntity(
            id = 23,
            title = "Drink water",
            requiredEnergy = EnergyLevel.LOW,
            scheduledDateEpochDay = 100,
            dueMinuteOfDay = null
        )

        val dayRanked = engine.rankChronologically(
            tasks = listOf(lateTask, untimedTask, afternoonTask, morningTask),
            isWeatherRainy = false
        )
        assertEquals(listOf(21L, 22L, 20L, 23L), dayRanked.map { it.task.id })
    }
}
