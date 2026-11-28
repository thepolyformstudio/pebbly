package com.pebbly.app

import com.pebbly.app.core.database.EffortTier
import com.pebbly.app.core.database.TimeSlot
import com.pebbly.app.domain.routine.CustomRoutineGenerator
import com.pebbly.app.domain.routine.FocusPillar
import com.pebbly.app.domain.routine.NoRoutineWindow
import com.pebbly.app.domain.routine.RoutinePacing
import com.pebbly.app.domain.routine.UserRole
import com.pebbly.app.domain.routine.UserRoutineProfile
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomRoutineGeneratorTest {

    private val generator = CustomRoutineGenerator()

    @Test
    fun respectsNoRoutineWindowsAndRewardCaps() {
        val profile = UserRoutineProfile(
            role = UserRole.STUDENT,
            wakeMinute = 6 * 60 + 30,
            bedMinute = 22 * 60 + 30,
            hasCoreCommitment = true,
            coreLabel = "School",
            coreStartMinute = 8 * 60,
            coreEndMinute = 14 * 60 + 30,
            coreDays = setOf(1, 2, 3, 4, 5),
            peakFocusWindow = TimeSlot.EVENING,
            noRoutineWindows = listOf(
                NoRoutineWindow(
                    id = "off",
                    label = "Evening Off",
                    startMinute = 17 * 60 + 30, // 5:30 PM
                    endMinute = 20 * 60, // 8:00 PM
                    daysOfWeek = setOf(1, 2, 3, 4, 5, 6, 7)
                )
            ),
            focusPillars = setOf(FocusPillar.STUDY_EXAMS, FocusPillar.HEALTH_MOVEMENT, FocusPillar.SLEEP_WIND_DOWN),
            pacing = RoutinePacing.STRUCTURED
        )

        val pack = generator.generate(profile)
        assertTrue(pack.blocks.isNotEmpty())

        // No generated block may start inside 5:30 PM - 8:00 PM (1050 until 1200)
        assertFalse(pack.blocks.any { it.dueMinuteOfDay in 1050 until 1200 })

        // Verify per-day reward caps (<= 4 Quick Wins and <= 2 Boss tasks) on both 1st and 2nd weeks of month
        for (week in 1..2) {
            for (day in 1..7) {
                val dayBlocks = pack.blocks.filter {
                    day in it.daysOfWeek && (it.weekOfMonthFilter.isEmpty() || week in it.weekOfMonthFilter)
                }
                assertTrue(dayBlocks.count { it.effortTier == EffortTier.QUICK_WIN } <= 4)
                assertTrue(dayBlocks.count { it.effortTier == EffortTier.BOSS } <= 2)
            }
        }
    }

    @Test
    fun handlesPostMidnightBedtimeAndOverConstrainedWarning() {
        val nightOwlProfile = UserRoutineProfile(
            role = UserRole.CREATIVE,
            wakeMinute = 11 * 60, // 11:00 AM
            bedMinute = 2 * 60, // 2:00 AM next morning
            hasCoreCommitment = true,
            coreLabel = "Client Hours",
            coreStartMinute = 12 * 60,
            coreEndMinute = 20 * 60,
            noRoutineWindows = listOf(
                NoRoutineWindow(
                    id = "rest",
                    label = "Night Off",
                    startMinute = 20 * 60,
                    endMinute = 1 * 60 + 30
                )
            ),
            focusPillars = setOf(FocusPillar.CREATIVE_PROJECTS),
            pacing = RoutinePacing.BALANCED
        )

        val pack = generator.generate(nightOwlProfile)
        assertTrue(pack.blocks.isNotEmpty())
        assertTrue(pack.capacityNotes.isNotEmpty())
        // Ensure nothing fell inside 8:00 PM - 1:30 AM (1200..1440 or 0..90)
        assertFalse(pack.blocks.any { it.dueMinuteOfDay >= 1200 || it.dueMinuteOfDay < 90 })
    }
}
