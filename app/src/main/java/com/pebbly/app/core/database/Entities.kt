package com.pebbly.app.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

enum class EffortTier {
    QUICK_WIN,
    STANDARD,
    BOSS
}

enum class TaskCategory {
    HEALTH,
    WORK_STUDY,
    REST
}

enum class EnergyLevel {
    LOW,
    MEDIUM,
    DEEP_FOCUS
}

enum class TimeSlot {
    MORNING,
    AFTERNOON,
    EVENING
}

enum class PetSpecies(val displayName: String, val defaultName: String, val emoji: String) {
    PUPPY("Playful Puppy", "Barnaby", "🐶"),
    CAT("Cozy Cat", "Whiskers", "🐱"),
    DRAGON("Ember Dragon", "Ignis", "🐉"),
    PENGUIN("Waddle Penguin", "Pippin", "🐧"),
    LION("Sunny Lion", "Leo", "🦁"),
    WOLF("Timber Wolf", "Lupo", "🐺"),
    ELEPHANT("Gentle Elephant", "Bramble", "🐘")
}

enum class RecurrenceType {
    DAILY,
    WEEKLY,
    FORTNIGHTLY,
    MONTHLY
}

@Serializable
@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val notes: String = "",
    val effortTier: EffortTier = EffortTier.QUICK_WIN,
    val category: TaskCategory = TaskCategory.WORK_STUDY,
    val requiredEnergy: EnergyLevel = EnergyLevel.MEDIUM,
    val timeSlot: TimeSlot = TimeSlot.MORNING,
    val scheduledDateEpochDay: Long,
    val dueMinuteOfDay: Int? = null,
    val alertsEnabled: Boolean = true,
    val isOutdoor: Boolean = false,
    val isCompleted: Boolean = false,
    val completedAtEpochMillis: Long? = null,
    val deferredDaysCount: Int = 0,
    val snoozePromptDismissed: Boolean = false,
    val routineTemplateId: Long? = null,
    val isRoutineAnchor: Boolean = false,
    val grantedEnergy: Int = 0,
    val grantedPebbles: Int = 0,
    val grantedSparks: Int = 0,
    val createdAtEpochMillis: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "routine_templates")
data class RoutineTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val notes: String = "",
    val effortTier: EffortTier = EffortTier.STANDARD,
    val category: TaskCategory = TaskCategory.WORK_STUDY,
    val requiredEnergy: EnergyLevel = EnergyLevel.MEDIUM,
    val timeSlot: TimeSlot = TimeSlot.MORNING,
    val dueMinuteOfDay: Int? = null,
    val isOutdoor: Boolean = false,
    val weekdaysOnly: Boolean = true,
    val daysOfWeekCsv: String = "1,2,3,4,5,6,7",
    val recurrenceType: RecurrenceType = RecurrenceType.WEEKLY,
    val anchorEpochDay: Long = 0,
    val weekOfMonthCsv: String = "",
    val source: String = "MANUAL", // "PROFILE" or "MANUAL"
    val alertsEnabled: Boolean = false,
    val active: Boolean = true
)

@Serializable
@Entity(tableName = "pet_state")
data class PetStateEntity(
    @PrimaryKey val id: Int = 1,
    val species: PetSpecies = PetSpecies.PUPPY,
    val name: String = "Barnaby",
    val adventureEnergy: Int = 0,
    val pebbles: Int = 10,
    val evolutionSparks: Int = 0,
    val adventureEndsAtEpochMillis: Long? = null,
    val quickWinsClaimedToday: Int = 0,
    val bossTasksClaimedToday: Int = 0,
    val lastActiveEpochDay: Long = 0,
    val healthCompletedCount: Int = 0,
    val workCompletedCount: Int = 0,
    val restCompletedCount: Int = 0,
    val unlockedTraitsCsv: String = ""
)

@Serializable
@Entity(tableName = "habitat_items")
data class HabitatItemEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val slot: String, // "DECOR" or "GEAR"
    val pebbleCost: Int,
    val sparkCost: Int = 0,
    val iconGlyph: String,
    val unlocked: Boolean = false,
    val equipped: Boolean = false
)

@Serializable
@Entity(tableName = "postcards")
data class PostcardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val loreEntry: String,
    val locationEmoji: String,
    val discoveredAtEpochMillis: Long = System.currentTimeMillis()
)

enum class AppExperienceMode {
    COMPANION,
    PROFESSIONAL
}

@Serializable
@Entity(tableName = "pebble_ledger")
data class PebbleLedgerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val deltaPebbles: Int,
    val deltaSparks: Int = 0,
    val reason: String,
    val createdAtEpochMillis: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "diary_entries")
data class DiaryEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entryDateEpochDay: Long,
    val tag: String = "Deep Work",
    val content: String,
    val updatedAtEpochMillis: Long = System.currentTimeMillis()
)
