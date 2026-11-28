package com.pebbly.app.domain.habit

import com.pebbly.app.core.database.EffortTier
import com.pebbly.app.core.database.EnergyLevel
import com.pebbly.app.core.database.TaskEntity

class SnoozeCheckInDetector {

    fun findFirstHeavyTask(tasks: List<TaskEntity>): TaskEntity? {
        return tasks.firstOrNull { task ->
            !task.isCompleted &&
                !task.snoozePromptDismissed &&
                !task.isRoutineAnchor &&
                task.deferredDaysCount >= 3
        }
    }

    fun splitIntoTwoQuickWins(
        original: TaskEntity,
        firstTitle: String = "${original.title} — Part 1 (First step)",
        secondTitle: String = "${original.title} — Part 2 (Finish up)"
    ): List<TaskEntity> {
        return listOf(
            original.copy(
                id = 0,
                title = firstTitle.trim(),
                effortTier = EffortTier.QUICK_WIN,
                requiredEnergy = EnergyLevel.LOW,
                deferredDaysCount = 0,
                snoozePromptDismissed = false,
                grantedEnergy = 0,
                grantedPebbles = 0,
                grantedSparks = 0
            ),
            original.copy(
                id = 0,
                title = secondTitle.trim(),
                effortTier = EffortTier.QUICK_WIN,
                requiredEnergy = EnergyLevel.LOW,
                deferredDaysCount = 0,
                snoozePromptDismissed = false,
                grantedEnergy = 0,
                grantedPebbles = 0,
                grantedSparks = 0
            )
        )
    }
}
