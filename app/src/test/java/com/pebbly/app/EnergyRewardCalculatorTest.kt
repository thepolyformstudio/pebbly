package com.pebbly.app

import com.pebbly.app.core.database.EffortTier
import com.pebbly.app.core.database.PetStateEntity
import com.pebbly.app.core.database.TaskCategory
import com.pebbly.app.core.database.TaskEntity
import com.pebbly.app.domain.habit.EnergyRewardCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EnergyRewardCalculatorTest {

    private val calculator = EnergyRewardCalculator()

    @Test
    fun quickWinRespectsDailyCapOfFour() {
        var pet = PetStateEntity(adventureEnergy = 0, pebbles = 0, lastActiveEpochDay = 100)
        repeat(4) { idx ->
            val task = TaskEntity(
                id = idx.toLong() + 1,
                title = "Quick $idx",
                effortTier = EffortTier.QUICK_WIN,
                category = TaskCategory.HEALTH,
                scheduledDateEpochDay = 100
            )
            val transition = calculator.toggleTaskCompletion(task, pet, 1000L, 100)
            pet = transition.updatedPetState
            assertFalse(transition.reward.cappedByDailyLimit)
        }
        assertEquals(60, pet.adventureEnergy)
        assertEquals(8, pet.pebbles)

        val fifthTask = TaskEntity(
            id = 5,
            title = "Fifth quick",
            effortTier = EffortTier.QUICK_WIN,
            scheduledDateEpochDay = 100
        )
        val fifthTransition = calculator.toggleTaskCompletion(fifthTask, pet, 2000L, 100)
        assertTrue(fifthTransition.reward.cappedByDailyLimit)
        assertEquals(60, fifthTransition.updatedPetState.adventureEnergy)
        assertEquals(8, fifthTransition.updatedPetState.pebbles)
    }

    @Test
    fun uncheckingTaskReversesGrantedEnergyAndPebblesCleanly() {
        val initialPet = PetStateEntity(adventureEnergy = 20, pebbles = 10, lastActiveEpochDay = 100)
        val bossTask = TaskEntity(
            id = 1,
            title = "Finish presentation",
            effortTier = EffortTier.BOSS,
            category = TaskCategory.WORK_STUDY,
            scheduledDateEpochDay = 100
        )
        val completed = calculator.toggleTaskCompletion(bossTask, initialPet, 1000L, 100)
        assertEquals(80, completed.updatedPetState.adventureEnergy)
        assertEquals(20, completed.updatedPetState.pebbles)
        assertEquals(1, completed.updatedPetState.evolutionSparks)

        val unchecked = calculator.toggleTaskCompletion(completed.updatedTask, completed.updatedPetState, 2000L, 100)
        assertEquals(20, unchecked.updatedPetState.adventureEnergy)
        assertEquals(10, unchecked.updatedPetState.pebbles)
        assertEquals(0, unchecked.updatedPetState.evolutionSparks)
        assertFalse(unchecked.updatedTask.isCompleted)
    }

    @Test
    fun missedDaysNeverDeductPebblesOrSparks() {
        val pet = PetStateEntity(
            adventureEnergy = 55,
            pebbles = 42,
            evolutionSparks = 3,
            quickWinsClaimedToday = 4,
            bossTasksClaimedToday = 2,
            lastActiveEpochDay = 100
        )
        val afterFiveMissedDays = calculator.rolloverNewDay(pet, todayEpochDay = 105)
        assertEquals(42, afterFiveMissedDays.pebbles)
        assertEquals(3, afterFiveMissedDays.evolutionSparks)
        assertEquals(0, afterFiveMissedDays.adventureEnergy)
        assertEquals(0, afterFiveMissedDays.quickWinsClaimedToday)
        assertEquals(0, afterFiveMissedDays.bossTasksClaimedToday)
    }
}
