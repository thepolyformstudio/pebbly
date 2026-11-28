package com.pebbly.app.domain.habit

import com.pebbly.app.core.database.PetSpecies
import com.pebbly.app.core.database.TaskCategory
import com.pebbly.app.core.database.TaskEntity
import com.pebbly.app.domain.routine.UserRole
import com.pebbly.app.domain.routine.UserRoutineProfile
import java.time.DayOfWeek
import java.time.LocalDate

enum class CompanionActivityState(val badgeLabel: String) {
    SLEEPING("Napping peacefully"),
    DROWSY_STROLL("Slow stretch"),
    PATROLLING("Exploring nest"),
    PLAYFUL_BOUNCE("Zoomies & play"),
    DEEP_FOCUS_BUDDY("Focusing beside you"),
    ON_ADVENTURE("Out exploring")
}

data class DailyStoryChapter(
    val dayOfWeek: DayOfWeek,
    val chapterTitle: String,
    val narrative: String,
    val activityBadge: String,
    val activityState: CompanionActivityState
)

class PetStorylineEngine {

    fun buildTodayChapter(
        species: PetSpecies,
        petName: String,
        energyPercent: Int,
        isTwilight: Boolean,
        isOnAdventure: Boolean,
        isDeepFocusActive: Boolean,
        activeFocusTitle: String?,
        date: LocalDate,
        dayTasks: List<TaskEntity>,
        userProfile: UserRoutineProfile?
    ): DailyStoryChapter {
        val day = date.dayOfWeek
        val baseArc = weeklyArcForSpecies(species, petName, day)
        val routineContext = inferRoutineContext(day, dayTasks, userProfile)

        val state = when {
            isTwilight -> CompanionActivityState.SLEEPING
            isOnAdventure -> CompanionActivityState.ON_ADVENTURE
            isDeepFocusActive -> CompanionActivityState.DEEP_FOCUS_BUDDY
            energyPercent >= 60 -> CompanionActivityState.PLAYFUL_BOUNCE
            energyPercent >= 25 -> CompanionActivityState.PATROLLING
            else -> CompanionActivityState.DROWSY_STROLL
        }

        val dynamicNarrative = when (state) {
            CompanionActivityState.SLEEPING ->
                "$petName curls up after ${baseArc.chapterTitle.lowercase()}—saving energy for tomorrow."
            CompanionActivityState.ON_ADVENTURE ->
                "$petName followed today's trail (${baseArc.chapterTitle}) and will return in ~2h with a postcard!"
            CompanionActivityState.DEEP_FOCUS_BUDDY ->
                "$petName sits quietly beside you during \"${activeFocusTitle ?: "Deep Focus"}\"."
            else -> "${baseArc.storyLine} $routineContext"
        }

        val activityBadge = when (state) {
            CompanionActivityState.DEEP_FOCUS_BUDDY -> "🎯 Focusing together"
            CompanionActivityState.ON_ADVENTURE -> "🎒 Out exploring"
            CompanionActivityState.SLEEPING -> "🌙 Cozy sleep"
            CompanionActivityState.PLAYFUL_BOUNCE -> "⚡ ${baseArc.highEnergyAction}"
            CompanionActivityState.PATROLLING -> "🐾 ${baseArc.midEnergyAction}"
            CompanionActivityState.DROWSY_STROLL -> "☕ ${baseArc.lowEnergyAction}"
        }

        return DailyStoryChapter(
            dayOfWeek = day,
            chapterTitle = baseArc.chapterTitle,
            narrative = dynamicNarrative.trim(),
            activityBadge = activityBadge,
            activityState = state
        )
    }

    fun getFullWeekStoryline(species: PetSpecies, petName: String): List<DailyStoryChapter> {
        return DayOfWeek.entries.map { day ->
            val arc = weeklyArcForSpecies(species, petName, day)
            DailyStoryChapter(
                dayOfWeek = day,
                chapterTitle = arc.chapterTitle,
                narrative = arc.storyLine,
                activityBadge = arc.midEnergyAction,
                activityState = CompanionActivityState.PATROLLING
            )
        }
    }

    private fun inferRoutineContext(
        day: DayOfWeek,
        dayTasks: List<TaskEntity>,
        profile: UserRoutineProfile?
    ): String {
        val nextPending = dayTasks.firstOrNull { !it.isCompleted }
        if (nextPending != null) {
            return when {
                nextPending.category == TaskCategory.HEALTH ->
                    "Cheering you on for \"${nextPending.title}\"!"
                nextPending.category == TaskCategory.REST ->
                    "Saving a soft cushion for \"${nextPending.title}\"."
                else ->
                    "Ready beside you for \"${nextPending.title}\"."
            }
        }
        val dayNum = day.value
        val isWeekend = dayNum == 6 || dayNum == 7
        return when {
            isWeekend -> "Enjoying a lighter weekend pace together."
            profile?.role == UserRole.STUDENT -> "Keeping your study desk tidy today."
            profile?.role == UserRole.PROFESSIONAL -> "Guarding your work blocks calmly."
            profile?.role == UserRole.CREATIVE -> "Gathering sparks for your creative flow."
            else -> "Waiting gently for your next small win."
        }
    }

    private fun weeklyArcForSpecies(species: PetSpecies, name: String, day: DayOfWeek): SpeciesDayArc {
        return when (species) {
            PetSpecies.PUPPY -> when (day) {
                DayOfWeek.MONDAY -> SpeciesDayArc("Mon: Trailhead Sniff", "$name packs a squeaky acorn to kick off the week.", "Stretching paws", "Trotting the path", "Fetching golden sticks")
                DayOfWeek.TUESDAY -> SpeciesDayArc("Tue: Meadow Fetch", "$name found a sunny patch near the porch.", "Tail wags", "Sniffing clovers", "Zooming loops")
                DayOfWeek.WEDNESDAY -> SpeciesDayArc("Wed: Midweek Creek", "$name splashes playfully in shallow pebbles.", "Ear flop", "Digging sand", "Happy leaps")
                DayOfWeek.THURSDAY -> SpeciesDayArc("Thu: Oak Tree Nap", "$name guards your focus spot like a loyal pup.", "Slow yawn", "Patrolling rug", "Bouncy spins")
                DayOfWeek.FRIDAY -> SpeciesDayArc("Fri: Sunset Dash", "$name senses the weekend breeze coming!", "Nose boop", "Wagging briskly", "Victory zoomies")
                DayOfWeek.SATURDAY -> SpeciesDayArc("Sat: Park Picnic", "$name brought a woven basket for Saturday rest.", "Cozy curl", "Chasing butterflies", "Play bows")
                DayOfWeek.SUNDAY -> SpeciesDayArc("Sun: Porch Reset", "$name counts shiny pebbles and preps Monday's leash.", "Dreaming softly", "Tidying toys", "Tail thumps")
            }
            PetSpecies.CAT -> when (day) {
                DayOfWeek.MONDAY -> SpeciesDayArc("Mon: Sunbeam Sill", "$name claims the warmest sunbeam near your notes.", "Slow blink", "Inspecting shelves", "Pouncing dust motes")
                DayOfWeek.TUESDAY -> SpeciesDayArc("Tue: Yarn & Tea", "$name bats a lavender yarn ball across the rug.", "Loafing quietly", "Stalking yarn", "Acrobatic hops")
                DayOfWeek.WEDNESDAY -> SpeciesDayArc("Wed: Bookcase Perch", "$name supervises your midweek tasks from up high.", "Purring low", "Pacing ledge", "Playful darts")
                DayOfWeek.THURSDAY -> SpeciesDayArc("Thu: Rainy Window", "$name watches clouds drift past the glass.", "Whisker twitch", "Window patrol", "Zooming hallway")
                DayOfWeek.FRIDAY -> SpeciesDayArc("Fri: Cozy Box Fort", "$name turns an empty box into a weekend castle.", "Chin rest", "Peek-a-boo", "High leaps")
                DayOfWeek.SATURDAY -> SpeciesDayArc("Sat: Lazy Stretch", "$name declares today an official slow-stretch day.", "Deep curl", "Sunbath roll", "Feather chase")
                DayOfWeek.SUNDAY -> SpeciesDayArc("Sun: Moonlit Groom", "$name neatly folds a blanket for the week ahead.", "Soft purr", "Kneading rug", "Starlight hops")
            }
            PetSpecies.DRAGON -> when (day) {
                DayOfWeek.MONDAY -> SpeciesDayArc("Mon: Warm Hearth", "$name puffs a tiny golden spark to light your morning.", "Smoke puff", "Flapping wings", "Soaring loops")
                DayOfWeek.TUESDAY -> SpeciesDayArc("Tue: Crystal Hoard", "$name polishes every Pebble you earn into a gem.", "Wing tuck", "Sorting gems", "Firecracker hops")
                DayOfWeek.WEDNESDAY -> SpeciesDayArc("Wed: Cloud Glide", "$name practices tiny figure-eights above the nest.", "Warm snooze", "Gliding low", "Sky dashes")
                DayOfWeek.THURSDAY -> SpeciesDayArc("Thu: Lantern Forge", "$name keeps a gentle amber lantern glowing for study.", "Tail curl", "Hovering steady", "Spark bursts")
                DayOfWeek.FRIDAY -> SpeciesDayArc("Fri: Ember Dance", "$name celebrates Friday with harmless starlight sparks!", "Cozy yawn", "Wing stretch", "Air flips")
                DayOfWeek.SATURDAY -> SpeciesDayArc("Sat: Valley Roost", "$name naps atop a mossy boulder in the sun.", "Soft rumble", "Cliff hop", "Cloud dives")
                DayOfWeek.SUNDAY -> SpeciesDayArc("Sun: Scroll Keeper", "$name tucks all your weekly wins into its treasure scroll.", "Calm breath", "Guarding nest", "Flame twirls")
            }
            PetSpecies.PENGUIN -> when (day) {
                DayOfWeek.MONDAY -> SpeciesDayArc("Mon: Iceberg Waddle", "$name slides in on shiny pebbles to start Monday fresh.", "Flipper tuck", "Brisk waddle", "Belly slides")
                DayOfWeek.TUESDAY -> SpeciesDayArc("Tue: Cocoa Mug", "$name balances a warm mug while cheering you on.", "Cozy huddle", "Pebble hop", "Flipper dance")
                DayOfWeek.WEDNESDAY -> SpeciesDayArc("Wed: Snowdrift Scout", "$name builds a neat row of smooth snowballs.", "Shiver stretch", "Waddling laps", "Happy slides")
                DayOfWeek.THURSDAY -> SpeciesDayArc("Thu: Pebble Gift", "$name picks out the roundest pebble just for you.", "Gentle nod", "Searching nest", "Joyful flaps")
                DayOfWeek.FRIDAY -> SpeciesDayArc("Fri: Aurora Cheer", "$name waves both flippers under pastel twilight.", "Snug lean", "Tip-toe march", "Ice spins")
                DayOfWeek.SATURDAY -> SpeciesDayArc("Sat: Blanket Slide", "$name turns the cozy rug into a sledding hill!", "Lazy float", "Snow angels", "Belly zoomies")
                DayOfWeek.SUNDAY -> SpeciesDayArc("Sun: Quiet Cove", "$name lines up seashells and pebbles for a calm week.", "Slow blink", "Neat waddle", "Flipper claps")
            }
            PetSpecies.LION -> when (day) {
                DayOfWeek.MONDAY -> SpeciesDayArc("Mon: Sunrise Roar", "$name gives a tiny, encouraging morning squeak-roar.", "Mane fluff", "Steady stride", "Sunny bounds")
                DayOfWeek.TUESDAY -> SpeciesDayArc("Tue: Savanna Watch", "$name keeps distractions away from your desk.", "Golden nap", "Pacing rug", "Playful pounce")
                DayOfWeek.WEDNESDAY -> SpeciesDayArc("Wed: Bold Stride", "$name marches across the habitat with proud posture.", "Ear flick", "Brave patrol", "Mighty hops")
                DayOfWeek.THURSDAY -> SpeciesDayArc("Thu: Shade Tree", "$name shares cool shade during afternoon focus.", "Calm rest", "Tail swish", "Golden sprints")
                DayOfWeek.FRIDAY -> SpeciesDayArc("Fri: Crown Polish", "$name shakes its fluffy mane for Friday momentum.", "Soft stretch", "Lively walk", "Victory leaps")
                DayOfWeek.SATURDAY -> SpeciesDayArc("Sat: Meadow Lounge", "$name stretches out like royalty on a warm blanket.", "Sun nap", "Strolling slow", "Cub tumbles")
                DayOfWeek.SUNDAY -> SpeciesDayArc("Sun: Starlight Pride", "$name reflects on your week's wins under the stars.", "Peaceful purr", "Evening watch", "Proud prance")
            }
            PetSpecies.WOLF -> when (day) {
                DayOfWeek.MONDAY -> SpeciesDayArc("Mon: Dawn Pack", "$name trots out at sunrise to scout the week's path.", "Ear perk", "Steady lope", "Swift dashes")
                DayOfWeek.TUESDAY -> SpeciesDayArc("Tue: Pine Trail", "$name weaves quietly between potted ferns.", "Calm sit", "Trail patrol", "Agile leaps")
                DayOfWeek.WEDNESDAY -> SpeciesDayArc("Wed: Ridge Lookout", "$name stays alert beside your midweek goals.", "Tail tuck", "Checking perimeter", "Energetic runs")
                DayOfWeek.THURSDAY -> SpeciesDayArc("Thu: River Crossing", "$name hops lightly from stone to stone.", "Slow breath", "Pacing smooth", "Playful bounds")
                DayOfWeek.FRIDAY -> SpeciesDayArc("Fri: Twilight Howl", "$name lets out a tiny, celebratory *awoo*!", "Soft stretch", "Brisk trot", "Moonlight zooms")
                DayOfWeek.SATURDAY -> SpeciesDayArc("Sat: Moss Den", "$name curls near the window listening to wind.", "Den nap", "Foraging berries", "Snow hops")
                DayOfWeek.SUNDAY -> SpeciesDayArc("Sun: Pack Reset", "$name gathers energy quietly beside you for Monday.", "Warm rest", "Gentle pacing", "Happy tail wag")
            }
            PetSpecies.ELEPHANT -> when (day) {
                DayOfWeek.MONDAY -> SpeciesDayArc("Mon: Morning Mist", "$name sprays a tiny confetti mist from its trunk!", "Trunk curl", "Gentle stomp", "Happy trumpet")
                DayOfWeek.TUESDAY -> SpeciesDayArc("Tue: Memory Keep", "$name remembers every small win you've earned.", "Ear fan", "Slow march", "Bouncy stomp")
                DayOfWeek.WEDNESDAY -> SpeciesDayArc("Wed: River Splash", "$name cools off midweek with cheerful splashes.", "Calm sway", "Exploring nest", "Playful sprays")
                DayOfWeek.THURSDAY -> SpeciesDayArc("Thu: Steady Steps", "$name reminds you: unhurried steps still arrive.", "Trunk rest", "Steady stroll", "Cheerful hops")
                DayOfWeek.FRIDAY -> SpeciesDayArc("Fri: Lotus Parade", "$name carries a tiny flower to celebrate Friday!", "Ear wiggle", "Parade walk", "Trunk twirls")
                DayOfWeek.SATURDAY -> SpeciesDayArc("Sat: Mud & Sun", "$name relaxes with zero hurry on Saturday.", "Sleepy sway", "Leaf snacking", "Joyful stomps")
                DayOfWeek.SUNDAY -> SpeciesDayArc("Sun: Lantern Herd", "$name lights a cozy lantern for the week ahead.", "Peaceful rest", "Gentle patrol", "Trumpet cheer")
            }
        }
    }

    private data class SpeciesDayArc(
        val chapterTitle: String,
        val storyLine: String,
        val lowEnergyAction: String,
        val midEnergyAction: String,
        val highEnergyAction: String
    )
}
