package com.pebbly.app

import com.pebbly.app.core.database.RecurrenceType
import com.pebbly.app.core.database.RoutineTemplateEntity
import com.pebbly.app.domain.scoring.RoutineMaterializer
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class RoutineMaterializerTest {

    private val materializer = RoutineMaterializer()

    @Test
    fun alternateAndSecondFourthSaturdaysOfMonthMatchCorrectWeeks() {
        val workingSat = RoutineTemplateEntity(
            id = 1,
            title = "Saturday School",
            daysOfWeekCsv = "6",
            recurrenceType = RecurrenceType.WEEKLY,
            weekOfMonthCsv = "1,3,5"
        )
        val offSat = RoutineTemplateEntity(
            id = 2,
            title = "Saturday Recharge",
            daysOfWeekCsv = "6",
            recurrenceType = RecurrenceType.WEEKLY,
            weekOfMonthCsv = "2,4"
        )

        // Nov 2026 Saturdays: Nov 7 (1st), Nov 14 (2nd), Nov 21 (3rd), Nov 28 (4th)
        assertEquals(listOf(1L), materializer.materializeForDate(listOf(workingSat, offSat), emptyList(), LocalDate.of(2026, 11, 7)).map { it.routineTemplateId })
        assertEquals(listOf(2L), materializer.materializeForDate(listOf(workingSat, offSat), emptyList(), LocalDate.of(2026, 11, 14)).map { it.routineTemplateId })
        assertEquals(listOf(1L), materializer.materializeForDate(listOf(workingSat, offSat), emptyList(), LocalDate.of(2026, 11, 21)).map { it.routineTemplateId })
        assertEquals(listOf(2L), materializer.materializeForDate(listOf(workingSat, offSat), emptyList(), LocalDate.of(2026, 11, 28)).map { it.routineTemplateId })
    }

    @Test
    fun fortnightlyAndMonthlyRecurrencesMatchExactCadence() {
        val anchor = LocalDate.of(2026, 11, 1)
        val fortnightly = RoutineTemplateEntity(
            id = 10,
            title = "Biweekly sync",
            daysOfWeekCsv = "7", // Sunday
            recurrenceType = RecurrenceType.FORTNIGHTLY,
            anchorEpochDay = anchor.toEpochDay()
        )
        val monthly = RoutineTemplateEntity(
            id = 11,
            title = "Monthly bills",
            daysOfWeekCsv = "1,2,3,4,5,6,7",
            recurrenceType = RecurrenceType.MONTHLY,
            anchorEpochDay = LocalDate.of(2026, 1, 31).toEpochDay()
        )

        assertEquals(1, materializer.materializeForDate(listOf(fortnightly), emptyList(), LocalDate.of(2026, 11, 1)).size)
        assertEquals(0, materializer.materializeForDate(listOf(fortnightly), emptyList(), LocalDate.of(2026, 11, 8)).size)
        assertEquals(1, materializer.materializeForDate(listOf(fortnightly), emptyList(), LocalDate.of(2026, 11, 15)).size)

        // 31st of Jan clamps cleanly to Feb 28 in non-leap year 2026
        assertEquals(1, materializer.materializeForDate(listOf(monthly), emptyList(), LocalDate.of(2026, 2, 28)).size)
        assertEquals(0, materializer.materializeForDate(listOf(monthly), emptyList(), LocalDate.of(2026, 2, 27)).size)
    }
}
