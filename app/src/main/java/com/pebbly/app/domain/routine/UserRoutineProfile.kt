package com.pebbly.app.domain.routine

import com.pebbly.app.core.database.EffortTier
import com.pebbly.app.core.database.EnergyLevel
import com.pebbly.app.core.database.TaskCategory
import com.pebbly.app.core.database.TimeSlot
import kotlinx.serialization.Serializable

@Serializable
enum class UserRole(val label: String, val subtitle: String) {
    STUDENT("Student", "School, college, tuition & exams"),
    PROFESSIONAL("Professional", "9–5, hybrid or remote work"),
    CREATIVE("Creative / Maker", "Freelance, design, writing & sprints"),
    RESET_MODE("Gentle Reset", "Low-energy anchors & burnout recovery")
}

@Serializable
enum class FocusPillar(val label: String) {
    STUDY_EXAMS("Study & Exams"),
    DEEP_WORK("Deep Work & Career"),
    HEALTH_MOVEMENT("Health & Movement"),
    CREATIVE_PROJECTS("Creative Projects"),
    HOME_ADMIN("Home & Life Admin"),
    SLEEP_WIND_DOWN("Sleep & Wind-Down")
}

@Serializable
enum class RoutinePacing(val label: String, val maxBlocksPerDay: Int) {
    GENTLE("Gentle (3–4/day)", 4),
    BALANCED("Balanced (5–6/day)", 6),
    STRUCTURED("Structured (7/day)", 7)
}

@Serializable
enum class SaturdayRule(
    val label: String,
    val workingWeeksOfMonth: Set<Int>,
    val offWeeksOfMonth: Set<Int>
) {
    ALL_WORKING("All Saturdays Working", setOf(1, 2, 3, 4, 5), emptySet()),
    ALL_OFF("All Saturdays Off", emptySet(), setOf(1, 2, 3, 4, 5)),
    ALTERNATE_1_3_OFF("Alternate Saturdays Off (1st & 3rd Off)", setOf(2, 4, 5), setOf(1, 3)),
    SECOND_FOURTH_OFF("2nd & 4th Saturdays Off", setOf(1, 3, 5), setOf(2, 4))
}

@Serializable
data class NoRoutineWindow(
    val id: String,
    val label: String,
    val startMinute: Int,
    val endMinute: Int,
    val daysOfWeek: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7)
)

@Serializable
data class UserRoutineProfile(
    val id: String = "profile_default",
    val profileName: String = "My Routine",
    val role: UserRole = UserRole.STUDENT,
    val wakeMinute: Int = 7 * 60,
    val bedMinute: Int = 22 * 60 + 30,
    val hasCoreCommitment: Boolean = true,
    val coreLabel: String = "School / Classes",
    val coreStartMinute: Int = 8 * 60,
    val coreEndMinute: Int = 14 * 60 + 30,
    val coreDays: Set<Int> = setOf(1, 2, 3, 4, 5),
    val saturdayRule: SaturdayRule = SaturdayRule.SECOND_FOURTH_OFF,
    val peakFocusWindow: TimeSlot = TimeSlot.EVENING,
    val noRoutineWindows: List<NoRoutineWindow> = emptyList(),
    val focusPillars: Set<FocusPillar> = setOf(
        FocusPillar.STUDY_EXAMS,
        FocusPillar.HEALTH_MOVEMENT,
        FocusPillar.SLEEP_WIND_DOWN
    ),
    val pacing: RoutinePacing = RoutinePacing.BALANCED
)

data class GeneratedRoutineBlock(
    val id: String = "",
    val title: String,
    val notes: String = "",
    val effortTier: EffortTier,
    val category: TaskCategory,
    val requiredEnergy: EnergyLevel,
    val timeSlot: TimeSlot,
    val dueMinuteOfDay: Int,
    val durationMinutes: Int,
    val isOutdoor: Boolean,
    val alertsEnabled: Boolean,
    val daysOfWeek: Set<Int>,
    val weekOfMonthFilter: Set<Int> = emptySet(),
    val isLifestyleAnchor: Boolean
)

data class GeneratedRoutinePack(
    val blocks: List<GeneratedRoutineBlock>,
    val capacityNotes: List<String>
)
