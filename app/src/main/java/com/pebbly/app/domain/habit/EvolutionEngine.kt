package com.pebbly.app.domain.habit

import com.pebbly.app.core.database.PetStateEntity

data class EvolutionMilestone(
    val id: String,
    val title: String,
    val categoryLabel: String,
    val description: String,
    val unlocked: Boolean
)

class EvolutionEngine {

    fun evaluateMilestones(petState: PetStateEntity): List<EvolutionMilestone> {
        return listOf(
            EvolutionMilestone(
                id = "trail_walker",
                title = "Outdoorsy Explorer",
                categoryLabel = "Health & Movement",
                description = "Unlocked after completing 3 Health & Movement tasks.",
                unlocked = petState.healthCompletedCount >= 3
            ),
            EvolutionMilestone(
                id = "scholar_owl",
                title = "Focused Scholar",
                categoryLabel = "Work & Study",
                description = "Unlocked after completing 3 Work & Study tasks.",
                unlocked = petState.workCompletedCount >= 3
            ),
            EvolutionMilestone(
                id = "cozy_artist",
                title = "Gentle Creative",
                categoryLabel = "Rest & Personal",
                description = "Unlocked after completing 3 Rest & Personal tasks.",
                unlocked = petState.restCompletedCount >= 3
            ),
            EvolutionMilestone(
                id = "balanced_spirit",
                title = "Balanced Companion",
                categoryLabel = "All Categories",
                description = "Unlocked after completing 3+ tasks in every category.",
                unlocked = petState.healthCompletedCount >= 3 &&
                    petState.workCompletedCount >= 3 &&
                    petState.restCompletedCount >= 3
            )
        )
    }

    fun syncUnlockedTraitsCsv(petState: PetStateEntity): PetStateEntity {
        val unlockedIds = evaluateMilestones(petState)
            .filter { it.unlocked }
            .joinToString(",") { it.id }
        return petState.copy(unlockedTraitsCsv = unlockedIds)
    }
}
