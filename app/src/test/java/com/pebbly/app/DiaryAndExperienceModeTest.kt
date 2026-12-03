package com.pebbly.app

import com.pebbly.app.core.database.AppExperienceMode
import com.pebbly.app.core.database.DiaryEntryEntity
import com.pebbly.app.core.designsystem.ProDarkColors
import com.pebbly.app.core.designsystem.ProLightColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DiaryAndExperienceModeTest {

    @Test
    fun `pro dark and light themes preserve distinct Concept G palettes`() {
        assertTrue(ProDarkColors.isTwilight)
        assertFalse(ProLightColors.isTwilight)
        assertTrue(ProDarkColors.canvas != ProLightColors.canvas)
        assertEquals(2, AppExperienceMode.entries.size)
    }

    @Test
    fun `diary entries retain date tag and text content`() {
        val today = LocalDate.of(2026, 12, 3).toEpochDay()
        val entry = DiaryEntryEntity(
            id = 5L,
            entryDateEpochDay = today,
            tag = "Win",
            content = "Shipped Dual UI + Diary tab"
        )
        assertEquals(today, entry.entryDateEpochDay)
        assertEquals("Win", entry.tag)
        assertTrue(entry.content.contains("Diary"))
    }
}
