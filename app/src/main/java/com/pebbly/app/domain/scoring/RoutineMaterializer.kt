package com.pebbly.app.domain.scoring

import com.pebbly.app.core.database.RecurrenceType
import com.pebbly.app.core.database.RoutineTemplateEntity
import com.pebbly.app.core.database.TaskEntity
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.floor

class RoutineMaterializer {

    fun materializeForDate(
        routines: List<RoutineTemplateEntity>,
        existingTasksForDay: List<TaskEntity>,
        targetDate: LocalDate
    ): List<TaskEntity> {
        val epochDay = targetDate.toEpochDay()
        val existingTemplateIds = existingTasksForDay.mapNotNull { it.routineTemplateId }.toSet()

        return routines
            .filter { it.active }
            .filter { routine -> matchesDate(routine, targetDate) }
            .filter { it.id !in existingTemplateIds }
            .map { template ->
                TaskEntity(
                    title = template.title,
                    notes = template.notes,
                    effortTier = template.effortTier,
                    category = template.category,
                    requiredEnergy = template.requiredEnergy,
                    timeSlot = template.timeSlot,
                    scheduledDateEpochDay = epochDay,
                    dueMinuteOfDay = template.dueMinuteOfDay,
                    alertsEnabled = template.alertsEnabled,
                    isOutdoor = template.isOutdoor,
                    routineTemplateId = template.id,
                    isRoutineAnchor = template.source == "PROFILE" && !template.alertsEnabled
                )
            }
    }

    internal fun matchesDate(routine: RoutineTemplateEntity, targetDate: LocalDate): Boolean {
        val targetEpoch = targetDate.toEpochDay()
        val dayNumber = targetDate.dayOfWeek.value // 1=Mon..7=Sun
        val isWeekend = targetDate.dayOfWeek == DayOfWeek.SATURDAY || targetDate.dayOfWeek == DayOfWeek.SUNDAY
        val allowedDays = routine.daysOfWeekCsv
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .toSet()

        // Optional nth-week-of-month constraint (e.g., 1st/3rd or 2nd/4th Saturday)
        val allowedWeeksOfMonth = routine.weekOfMonthCsv
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .toSet()
        if (allowedWeeksOfMonth.isNotEmpty()) {
            val weekOfMonth = ((targetDate.dayOfMonth - 1) / 7) + 1
            if (weekOfMonth !in allowedWeeksOfMonth) return false
        }

        return when (routine.recurrenceType) {
            RecurrenceType.DAILY -> true
            RecurrenceType.WEEKLY -> {
                if (allowedDays.isNotEmpty()) dayNumber in allowedDays
                else !routine.weekdaysOnly || !isWeekend
            }
            RecurrenceType.FORTNIGHTLY -> {
                val dayMatches = if (allowedDays.isNotEmpty()) dayNumber in allowedDays else true
                if (!dayMatches) return false
                val anchor = if (routine.anchorEpochDay > 0L) routine.anchorEpochDay else targetEpoch
                val diffDays = targetEpoch - anchor
                if (diffDays < 0L) return false
                val weeksApart = floor(diffDays / 7.0).toLong()
                weeksApart % 2L == 0L
            }
            RecurrenceType.MONTHLY -> {
                val anchorDate = if (routine.anchorEpochDay > 0L) {
                    LocalDate.ofEpochDay(routine.anchorEpochDay)
                } else {
                    targetDate
                }
                if (targetEpoch < anchorDate.toEpochDay()) return false
                val expectedDom = anchorDate.dayOfMonth.coerceAtMost(targetDate.lengthOfMonth())
                targetDate.dayOfMonth == expectedDom
            }
        }
    }
}
