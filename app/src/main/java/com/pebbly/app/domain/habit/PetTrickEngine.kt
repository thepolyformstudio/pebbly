package com.pebbly.app.domain.habit

import com.pebbly.app.core.database.PetSpecies
import com.pebbly.app.core.database.PetStateEntity

enum class TrickMotionType {
    SPIN_FLIP,
    HIGH_LEAP,
    ROLL_OVER,
    WING_FLARE,
    SLIDE_GLIDE,
    ROAR_STOMP,
    TRUNK_SPRAY
}

data class PetTrick(
    val id: String,
    val title: String,
    val emoji: String,
    val energyCost: Int,
    val motionType: TrickMotionType,
    val reactionText: String
)

data class TrickAttemptResult(
    val performed: Boolean,
    val trick: PetTrick,
    val updatedPet: PetStateEntity,
    val message: String,
    val needsTasksToEnergize: Boolean
)

data class FeedSnackResult(
    val fed: Boolean,
    val updatedPet: PetStateEntity,
    val message: String
)

class PetTrickEngine {

    companion object {
        const val SNACK_PEBBLE_COST = 3
        const val SNACK_ENERGY_GAIN = 25
    }

    fun tricksFor(species: PetSpecies): List<PetTrick> = when (species) {
        PetSpecies.PUPPY -> listOf(
            PetTrick("pup_flip", "Fetch Flip", "🦴", 20, TrickMotionType.SPIN_FLIP, "did a mid-air flip for a golden treat!"),
            PetTrick("pup_spin", "Zoomie Spin", "🌀", 25, TrickMotionType.ROLL_OVER, "whirled in three happy tail-chasing loops!")
        )
        PetSpecies.CAT -> listOf(
            PetTrick("cat_pounce", "Acrobat Pounce", "✨", 20, TrickMotionType.SPIN_FLIP, "landed a graceful mid-air pounce!"),
            PetTrick("cat_roll", "Ribbon Roll", "🧶", 25, TrickMotionType.ROLL_OVER, "rolled upside down swatting cosmic ribbons!")
        )
        PetSpecies.DRAGON -> listOf(
            PetTrick("drg_loop", "Starlight Loop", "🔥", 25, TrickMotionType.WING_FLARE, "soared up puffing tiny golden fireflies!"),
            PetTrick("drg_dive", "Ember Twist", "💫", 20, TrickMotionType.SPIN_FLIP, "twisted in a sparkly corkscrew loop!")
        )
        PetSpecies.PENGUIN -> listOf(
            PetTrick("png_slide", "Torpedo Slide", "🧊", 20, TrickMotionType.SLIDE_GLIDE, "zoomed into an icy belly slide!"),
            PetTrick("png_twirl", "Tuxedo Twirl", "❄️", 25, TrickMotionType.SPIN_FLIP, "spun like a figure skater and clapped flippers!")
        )
        PetSpecies.LION -> listOf(
            PetTrick("lion_leap", "Sunbeam Leap", "☀️", 25, TrickMotionType.HIGH_LEAP, "leapt high with a brave little squeak-roar!"),
            PetTrick("lion_stomp", "Royal Mane Shake", "👑", 20, TrickMotionType.ROAR_STOMP, "shook a gleaming golden mane!")
        )
        PetSpecies.WOLF -> listOf(
            PetTrick("wolf_howl", "Moonlight Howl", "🌙", 20, TrickMotionType.HIGH_LEAP, "perked both ears for a proud silver awooo!"),
            PetTrick("wolf_dash", "Shadow Dash", "⚡", 25, TrickMotionType.SLIDE_GLIDE, "darted edge-to-edge in a swift wolf sprint!")
        )
        PetSpecies.ELEPHANT -> listOf(
            PetTrick("ele_spray", "Confetti Spray", "🌸", 25, TrickMotionType.TRUNK_SPRAY, "curled trunk high and showered flower confetti!"),
            PetTrick("ele_stomp", "Thunder Hop", "🥁", 20, TrickMotionType.ROAR_STOMP, "did a joyful four-foot stomp and trumpeted!")
        )
    }

    fun performTrick(pet: PetStateEntity, trickIndex: Int): TrickAttemptResult {
        val list = tricksFor(pet.species)
        val trick = list[Math.floorMod(trickIndex, list.size)]

        if (pet.adventureEndsAtEpochMillis != null) {
            return TrickAttemptResult(
                performed = false,
                trick = trick,
                updatedPet = pet,
                message = "${pet.name} is out on an adventure right now and will be back soon!",
                needsTasksToEnergize = false
            )
        }

        if (pet.adventureEnergy < trick.energyCost) {
            return TrickAttemptResult(
                performed = false,
                trick = trick,
                updatedPet = pet,
                message = "My energy is too low (${pet.adventureEnergy}%)! Please complete your tasks to energise me!",
                needsTasksToEnergize = true
            )
        }

        val remaining = (pet.adventureEnergy - trick.energyCost).coerceAtLeast(0)
        val updated = pet.copy(adventureEnergy = remaining)
        val lowNote = if (remaining < 20) {
            " Getting sleepy now—please complete your tasks to energise me!"
        } else {
            ""
        }
        return TrickAttemptResult(
            performed = true,
            trick = trick,
            updatedPet = updated,
            message = "${trick.emoji} ${pet.name} ${trick.reactionText}$lowNote",
            needsTasksToEnergize = remaining < 20
        )
    }

    fun feedBerrySnack(pet: PetStateEntity): FeedSnackResult {
        if (pet.adventureEndsAtEpochMillis != null) {
            return FeedSnackResult(
                fed = false,
                updatedPet = pet,
                message = "${pet.name} is still out exploring—save this treat for their return!"
            )
        }
        if (pet.adventureEnergy >= 100) {
            return FeedSnackResult(
                fed = false,
                updatedPet = pet,
                message = "${pet.name} is already at 100% energy!"
            )
        }
        if (pet.pebbles < SNACK_PEBBLE_COST) {
            return FeedSnackResult(
                fed = false,
                updatedPet = pet,
                message = "Need $SNACK_PEBBLE_COST Pebbles for a berry treat—complete a task on Home to earn Pebbles & Energy!"
            )
        }
        val nextEnergy = (pet.adventureEnergy + SNACK_ENERGY_GAIN).coerceAtMost(100)
        val updated = pet.copy(
            pebbles = pet.pebbles - SNACK_PEBBLE_COST,
            adventureEnergy = nextEnergy
        )
        return FeedSnackResult(
            fed = true,
            updatedPet = updated,
            message = "🍓 Yummy! ${pet.name} munched a berry treat (+$SNACK_ENERGY_GAIN% Energy -> $nextEnergy%)."
        )
    }
}
