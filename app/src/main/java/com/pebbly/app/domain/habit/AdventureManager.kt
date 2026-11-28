package com.pebbly.app.domain.habit

import com.pebbly.app.core.database.PetStateEntity
import com.pebbly.app.core.database.PostcardEntity

class AdventureManager {

    companion object {
        const val ADVENTURE_DURATION_MILLIS = 2 * 60 * 60 * 1000L
    }

    private val adventureSeeds = listOf(
        Triple("Mossy Brook", "Found a smooth river pebble and listened to cedar leaves.", "🏞️"),
        Triple("Sunlit Glade", "Shared wild berries with a passing robin and sketched clouds.", "🍂"),
        Triple("Whispering Pines", "Discovered a tiny lantern hollow tucked inside an old oak.", "🌲"),
        Triple("Clover Meadow", "Collected pressed wildflowers for your cozy habitat.", "🌼"),
        Triple("Starlight Ridge", "Watched fireflies drift above the quiet valley.", "✨")
    )

    fun startAdventure(petState: PetStateEntity, nowEpochMillis: Long): PetStateEntity {
        if (petState.adventureEndsAtEpochMillis != null) return petState
        return petState.copy(
            adventureEnergy = 100,
            adventureEndsAtEpochMillis = nowEpochMillis + ADVENTURE_DURATION_MILLIS
        )
    }

    fun isAdventureComplete(petState: PetStateEntity, nowEpochMillis: Long): Boolean {
        val endsAt = petState.adventureEndsAtEpochMillis ?: return false
        return nowEpochMillis >= endsAt
    }

    fun completeAdventure(
        petState: PetStateEntity,
        existingPostcardsCount: Int,
        nowEpochMillis: Long
    ): Pair<PetStateEntity, PostcardEntity> {
        val seed = adventureSeeds[existingPostcardsCount % adventureSeeds.size]
        val postcard = PostcardEntity(
            title = seed.first,
            loreEntry = "${petState.name} explored ${seed.first}: ${seed.second}",
            locationEmoji = seed.third,
            discoveredAtEpochMillis = nowEpochMillis
        )
        val updatedPet = petState.copy(
            adventureEndsAtEpochMillis = null,
            pebbles = petState.pebbles + 5
        )
        return updatedPet to postcard
    }
}
