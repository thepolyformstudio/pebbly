package com.pebbly.app.domain.habit

import com.pebbly.app.core.database.EffortTier
import com.pebbly.app.core.database.PetStateEntity
import com.pebbly.app.core.database.TaskCategory
import com.pebbly.app.core.database.TaskEntity

data class RewardGrant(
    val energyDelta: Int,
    val pebbleDelta: Int,
    val sparkDelta: Int,
    val cappedByDailyLimit: Boolean
)

data class CompletionTransition(
    val updatedTask: TaskEntity,
    val updatedPetState: PetStateEntity,
    val reward: RewardGrant,
    val triggeredAdventure: Boolean
)

class EnergyRewardCalculator {

    companion object {
        const val QUICK_WIN_DAILY_CAP = 4
        const val BOSS_DAILY_CAP = 2
    }

    fun calculateGrant(tier: EffortTier, petState: PetStateEntity): RewardGrant {
        return when (tier) {
            EffortTier.QUICK_WIN -> {
                if (petState.quickWinsClaimedToday >= QUICK_WIN_DAILY_CAP) {
                    RewardGrant(0, 0, 0, cappedByDailyLimit = true)
                } else {
                    RewardGrant(energyDelta = 15, pebbleDelta = 2, sparkDelta = 0, cappedByDailyLimit = false)
                }
            }
            EffortTier.STANDARD -> RewardGrant(
                energyDelta = 35,
                pebbleDelta = 5,
                sparkDelta = 0,
                cappedByDailyLimit = false
            )
            EffortTier.BOSS -> {
                if (petState.bossTasksClaimedToday >= BOSS_DAILY_CAP) {
                    RewardGrant(0, 0, 0, cappedByDailyLimit = true)
                } else {
                    RewardGrant(energyDelta = 60, pebbleDelta = 10, sparkDelta = 1, cappedByDailyLimit = false)
                }
            }
        }
    }

    fun rolloverNewDay(petState: PetStateEntity, todayEpochDay: Long): PetStateEntity {
        if (petState.lastActiveEpochDay >= todayEpochDay) return petState
        // Zero-punishment guarantee: missed days never deduct Pebbles, Sparks, or reduce energy below 0.
        // Daily energy resets cleanly to 0 for the morning wake-up loop (unless currently on an active adventure).
        val preservedEnergy = if (petState.adventureEndsAtEpochMillis != null) petState.adventureEnergy else 0
        return petState.copy(
            adventureEnergy = preservedEnergy.coerceIn(0, 100),
            quickWinsClaimedToday = 0,
            bossTasksClaimedToday = 0,
            lastActiveEpochDay = todayEpochDay
        )
    }

    fun toggleTaskCompletion(
        task: TaskEntity,
        petState: PetStateEntity,
        nowEpochMillis: Long,
        todayEpochDay: Long
    ): CompletionTransition {
        val currentPet = rolloverNewDay(petState, todayEpochDay)
        return if (!task.isCompleted) {
            completeTask(task, currentPet, nowEpochMillis)
        } else {
            uncheckTask(task, currentPet)
        }
    }

    private fun completeTask(
        task: TaskEntity,
        petState: PetStateEntity,
        nowEpochMillis: Long
    ): CompletionTransition {
        val grant = calculateGrant(task.effortTier, petState)
        val newEnergy = (petState.adventureEnergy + grant.energyDelta).coerceIn(0, 100)
        val newQuickCount = if (task.effortTier == EffortTier.QUICK_WIN && !grant.cappedByDailyLimit) {
            petState.quickWinsClaimedToday + 1
        } else {
            petState.quickWinsClaimedToday
        }
        val newBossCount = if (task.effortTier == EffortTier.BOSS && !grant.cappedByDailyLimit) {
            petState.bossTasksClaimedToday + 1
        } else {
            petState.bossTasksClaimedToday
        }

        val triggeredAdventure = newEnergy >= 100 && petState.adventureEndsAtEpochMillis == null
        val updatedPet = petState.copy(
            adventureEnergy = newEnergy,
            pebbles = petState.pebbles + grant.pebbleDelta,
            evolutionSparks = petState.evolutionSparks + grant.sparkDelta,
            quickWinsClaimedToday = newQuickCount,
            bossTasksClaimedToday = newBossCount,
            healthCompletedCount = petState.healthCompletedCount + if (task.category == TaskCategory.HEALTH) 1 else 0,
            workCompletedCount = petState.workCompletedCount + if (task.category == TaskCategory.WORK_STUDY) 1 else 0,
            restCompletedCount = petState.restCompletedCount + if (task.category == TaskCategory.REST) 1 else 0
        )

        val updatedTask = task.copy(
            isCompleted = true,
            completedAtEpochMillis = nowEpochMillis,
            grantedEnergy = grant.energyDelta,
            grantedPebbles = grant.pebbleDelta,
            grantedSparks = grant.sparkDelta
        )

        return CompletionTransition(
            updatedTask = updatedTask,
            updatedPetState = updatedPet,
            reward = grant,
            triggeredAdventure = triggeredAdventure
        )
    }

    private fun uncheckTask(task: TaskEntity, petState: PetStateEntity): CompletionTransition {
        val reversedQuick = if (task.effortTier == EffortTier.QUICK_WIN && task.grantedPebbles > 0) {
            (petState.quickWinsClaimedToday - 1).coerceAtLeast(0)
        } else {
            petState.quickWinsClaimedToday
        }
        val reversedBoss = if (task.effortTier == EffortTier.BOSS && task.grantedPebbles > 0) {
            (petState.bossTasksClaimedToday - 1).coerceAtLeast(0)
        } else {
            petState.bossTasksClaimedToday
        }

        val updatedPet = petState.copy(
            adventureEnergy = (petState.adventureEnergy - task.grantedEnergy).coerceAtLeast(0),
            pebbles = (petState.pebbles - task.grantedPebbles).coerceAtLeast(0),
            evolutionSparks = (petState.evolutionSparks - task.grantedSparks).coerceAtLeast(0),
            quickWinsClaimedToday = reversedQuick,
            bossTasksClaimedToday = reversedBoss,
            healthCompletedCount = (petState.healthCompletedCount - if (task.category == TaskCategory.HEALTH) 1 else 0).coerceAtLeast(0),
            workCompletedCount = (petState.workCompletedCount - if (task.category == TaskCategory.WORK_STUDY) 1 else 0).coerceAtLeast(0),
            restCompletedCount = (petState.restCompletedCount - if (task.category == TaskCategory.REST) 1 else 0).coerceAtLeast(0)
        )

        val updatedTask = task.copy(
            isCompleted = false,
            completedAtEpochMillis = null,
            grantedEnergy = 0,
            grantedPebbles = 0,
            grantedSparks = 0
        )

        return CompletionTransition(
            updatedTask = updatedTask,
            updatedPetState = updatedPet,
            reward = RewardGrant(-task.grantedEnergy, -task.grantedPebbles, -task.grantedSparks, false),
            triggeredAdventure = false
        )
    }
}
