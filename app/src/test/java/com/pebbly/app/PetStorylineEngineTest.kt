package com.pebbly.app

import com.pebbly.app.core.database.EffortTier
import com.pebbly.app.core.database.PetSpecies
import com.pebbly.app.core.database.TaskCategory
import com.pebbly.app.core.database.TaskEntity
import com.pebbly.app.domain.habit.CompanionActivityState
import com.pebbly.app.domain.habit.PetStorylineEngine
import com.pebbly.app.domain.routine.UserRole
import com.pebbly.app.domain.routine.UserRoutineProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class PetStorylineEngineTest {

    private val engine = PetStorylineEngine()

    @Test
    fun `all 7 species generate complete 7-day Monday to Sunday storylines`() {
        assertEquals(7, PetSpecies.entries.size)
        for (species in PetSpecies.entries) {
            val week = engine.getFullWeekStoryline(species, species.defaultName)
            assertEquals("Expected 7 daily chapters for $species", 7, week.size)
            assertEquals(DayOfWeek.entries.toSet(), week.map { it.dayOfWeek }.toSet())
            assertEquals(7, week.map { it.chapterTitle }.toSet().size)
            assertTrue(week.all { it.narrative.contains(species.defaultName) })
        }
    }

    @Test
    fun `energy tiers map to distinct animated companion states`() {
        val monday = LocalDate.of(2026, 11, 23)
        val drowsy = engine.buildTodayChapter(
            species = PetSpecies.PUPPY,
            petName = "Barnaby",
            energyPercent = 15,
            isTwilight = false,
            isOnAdventure = false,
            isDeepFocusActive = false,
            activeFocusTitle = null,
            date = monday,
            dayTasks = emptyList(),
            userProfile = null
        )
        val patrolling = engine.buildTodayChapter(
            species = PetSpecies.CAT,
            petName = "Miso",
            energyPercent = 45,
            isTwilight = false,
            isOnAdventure = false,
            isDeepFocusActive = false,
            activeFocusTitle = null,
            date = monday,
            dayTasks = emptyList(),
            userProfile = null
        )
        val playful = engine.buildTodayChapter(
            species = PetSpecies.DRAGON,
            petName = "Ember",
            energyPercent = 85,
            isTwilight = false,
            isOnAdventure = false,
            isDeepFocusActive = false,
            activeFocusTitle = null,
            date = monday,
            dayTasks = emptyList(),
            userProfile = null
        )

        assertEquals(CompanionActivityState.DROWSY_STROLL, drowsy.activityState)
        assertEquals(CompanionActivityState.PATROLLING, patrolling.activityState)
        assertEquals(CompanionActivityState.PLAYFUL_BOUNCE, playful.activityState)
    }

    @Test
    fun `deep focus, twilight, and routine context personalize narrative`() {
        val monday = LocalDate.of(2026, 11, 23)
        val studyTask = TaskEntity(
            id = 1L,
            title = "Organic Chemistry Review",
            effortTier = EffortTier.BOSS,
            category = TaskCategory.WORK_STUDY,
            scheduledDateEpochDay = monday.toEpochDay()
        )
        val studentProfile = UserRoutineProfile(
            profileName = "College",
            role = UserRole.STUDENT
        )

        val routineSynced = engine.buildTodayChapter(
            species = PetSpecies.LION,
            petName = "Leo",
            energyPercent = 70,
            isTwilight = false,
            isOnAdventure = false,
            isDeepFocusActive = false,
            activeFocusTitle = null,
            date = monday,
            dayTasks = listOf(studyTask),
            userProfile = studentProfile
        )
        val focusBuddy = engine.buildTodayChapter(
            species = PetSpecies.WOLF,
            petName = "Lupa",
            energyPercent = 70,
            isTwilight = false,
            isOnAdventure = false,
            isDeepFocusActive = true,
            activeFocusTitle = "Organic Chemistry Review",
            date = monday,
            dayTasks = listOf(studyTask),
            userProfile = studentProfile
        )
        val twilightSleep = engine.buildTodayChapter(
            species = PetSpecies.ELEPHANT,
            petName = "Clover",
            energyPercent = 90,
            isTwilight = true,
            isOnAdventure = false,
            isDeepFocusActive = false,
            activeFocusTitle = null,
            date = monday,
            dayTasks = emptyList(),
            userProfile = studentProfile
        )

        assertTrue(routineSynced.narrative.contains("Organic Chemistry Review"))
        assertEquals(CompanionActivityState.DEEP_FOCUS_BUDDY, focusBuddy.activityState)
        assertTrue(focusBuddy.narrative.contains("Organic Chemistry Review"))
        assertEquals(CompanionActivityState.SLEEPING, twilightSleep.activityState)
    }
}
