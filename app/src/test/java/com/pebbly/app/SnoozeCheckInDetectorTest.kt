package com.pebbly.app

import com.pebbly.app.core.database.EffortTier
import com.pebbly.app.core.database.EnergyLevel
import com.pebbly.app.core.database.TaskEntity
import com.pebbly.app.domain.habit.SnoozeCheckInDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SnoozeCheckInDetectorTest {

    private val detector = SnoozeCheckInDetector()

    @Test
    fun detectsThreeDayDeferredTaskAndSplitsIntoTwoQuickWins() {
        val recent = TaskEntity(id = 1, title = "Water plants", scheduledDateEpochDay = 100, deferredDaysCount = 1)
        val heavy = TaskEntity(
            id = 2,
            title = "Clean apartment",
            effortTier = EffortTier.BOSS,
            requiredEnergy = EnergyLevel.DEEP_FOCUS,
            scheduledDateEpochDay = 100,
            deferredDaysCount = 3
        )

        val found = detector.findFirstHeavyTask(listOf(recent, heavy))
        assertNotNull(found)
        assertEquals(2L, found?.id)

        val nibbles = detector.splitIntoTwoQuickWins(heavy)
        assertEquals(2, nibbles.size)
        assertTrueAllQuickWins(nibbles)

        val noneFound = detector.findFirstHeavyTask(listOf(recent))
        assertNull(noneFound)

        val routineAnchor = TaskEntity(
            id = 3,
            title = "Wake up, hydrate",
            scheduledDateEpochDay = 100,
            deferredDaysCount = 5,
            isRoutineAnchor = true
        )
        assertNull(detector.findFirstHeavyTask(listOf(routineAnchor)))
    }

    private fun assertTrueAllQuickWins(tasks: List<TaskEntity>) {
        tasks.forEach {
            assertEquals(EffortTier.QUICK_WIN, it.effortTier)
            assertEquals(EnergyLevel.LOW, it.requiredEnergy)
            assertEquals(0, it.deferredDaysCount)
        }
    }
}
