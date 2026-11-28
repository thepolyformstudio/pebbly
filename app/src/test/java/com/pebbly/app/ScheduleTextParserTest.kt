package com.pebbly.app

import com.pebbly.app.core.database.EffortTier
import com.pebbly.app.core.database.TaskCategory
import com.pebbly.app.core.database.TimeSlot
import com.pebbly.app.domain.scheduleparser.OcrTextElement
import com.pebbly.app.domain.scheduleparser.ScheduleTextParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleTextParserTest {

    private val parser = ScheduleTextParser()

    @Test
    fun parsesTimeEffortCategoryAndOutdoorFlags() {
        val sample = """
            Monday
            08:30 AM - Morning walk in park
            02:00 PM - CS 301 Project Presentation
            09:15 PM - Herbal tea & read
        """.trimIndent()

        val items = parser.parse(sample)
        assertEquals(3, items.size)

        val first = items[0]
        assertEquals(8 * 60 + 30, first.dueMinuteOfDay)
        assertEquals(TaskCategory.HEALTH, first.category)
        assertEquals(TimeSlot.MORNING, first.timeSlot)
        assertTrue(first.isOutdoor)

        val second = items[1]
        assertEquals(14 * 60, second.dueMinuteOfDay)
        assertEquals(EffortTier.BOSS, second.effortTier)
        assertEquals(TaskCategory.WORK_STUDY, second.category)

        val third = items[2]
        assertEquals(21 * 60 + 15, third.dueMinuteOfDay)
        assertEquals(EffortTier.QUICK_WIN, third.effortTier)
        assertEquals(TaskCategory.REST, third.category)
    }

    @Test
    fun propagatesPmAcrossTimeRangesAndParsesWeeklyTable() {
        assertEquals(14 * 60 + 30, parser.extractStartMinute("2:30 – 3:30 PM"))
        assertEquals(12 * 60, parser.extractStartMinute("12:00 – 1:00 PM"))
        assertEquals(6 * 60 + 30, parser.extractStartMinute("6:30 – 7:00 AM"))
        assertEquals(22 * 60 + 30, parser.extractStartMinute("10:30 / 10:45 PM"))

        val pageElements = listOf(
            OcrTextElement("Monday", 200, 20, 300, 45),
            OcrTextElement("Tuesday", 350, 20, 450, 45),
            OcrTextElement("6:30 –", 20, 55, 80, 75),
            OcrTextElement("7:00 AM", 85, 55, 145, 75),
            OcrTextElement("Wake up & breakfast", 190, 55, 320, 75),
            OcrTextElement("Wake up & breakfast", 340, 55, 470, 75),
            OcrTextElement("2:30 – 3:30 PM", 20, 95, 140, 120),
            OcrTextElement("Lunch & Power Rest", 190, 95, 320, 120),
            OcrTextElement("Lunch & Power Rest", 340, 95, 470, 120),
            OcrTextElement("3:30 – 5:30 PM", 20, 140, 140, 165),
            OcrTextElement("Tuition: English & Maths", 190, 140, 320, 165),
            OcrTextElement("Tuition: SST & Science", 340, 140, 470, 165)
        )

        val parsed = parser.parsePages(listOf(pageElements))
        assertEquals(4, parsed.size)
        assertEquals(6 * 60 + 30, parsed[0].dueMinuteOfDay)
        assertEquals(14 * 60 + 30, parsed[1].dueMinuteOfDay)
        assertEquals("Mon, Tue", parsed[1].dayLabel)
        assertEquals(setOf(1, 2), parsed[1].daysOfWeek)
        assertEquals(15 * 60 + 30, parsed[2].dueMinuteOfDay)
        assertEquals(EffortTier.BOSS, parsed[2].effortTier)
    }

    @Test
    fun capturesWideSaturdayColumnWithoutCuttingLeftAlignedCells() {
        val weekendPage = listOf(
            OcrTextElement("Time Slot", 50, 20, 140, 45),
            OcrTextElement("Saturday", 360, 20, 460, 45),
            OcrTextElement("Sunday", 760, 20, 840, 45),
            OcrTextElement("7:00 – 8:30 AM", 30, 80, 165, 105),
            OcrTextElement("School (7:00 – 11:30 AM)", 180, 80, 355, 105),
            OcrTextElement("7:30 AM: Wake up & breakfast", 610, 80, 880, 105)
        )

        val parsed = parser.parsePages(listOf(weekendPage))
        assertEquals(2, parsed.size)
        assertEquals(setOf(6), parsed[0].daysOfWeek)
        assertEquals(420, parsed[0].dueMinuteOfDay)
        assertEquals(setOf(7), parsed[1].daysOfWeek)
        assertEquals(450, parsed[1].dueMinuteOfDay)
    }
}
