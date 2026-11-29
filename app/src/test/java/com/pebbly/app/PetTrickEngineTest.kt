package com.pebbly.app

import com.pebbly.app.core.database.PetSpecies
import com.pebbly.app.core.database.PetStateEntity
import com.pebbly.app.domain.habit.PetTrickEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PetTrickEngineTest {

    private val engine = PetTrickEngine()

    @Test
    fun `every species has distinct unique tricks`() {
        val allTrickIds = mutableSetOf<String>()
        for (species in PetSpecies.entries) {
            val tricks = engine.tricksFor(species)
            assertTrue("Expected at least 2 tricks for $species", tricks.size >= 2)
            assertTrue(allTrickIds.addAll(tricks.map { it.id }))
        }
        assertEquals(14, allTrickIds.size)
    }

    @Test
    fun `tricks drain energy fast and ask user to complete tasks when depleted`() {
        val pet = PetStateEntity(species = PetSpecies.PUPPY, name = "Barnaby", adventureEnergy = 30)
        val first = engine.performTrick(pet, 0)
        assertTrue(first.performed)
        assertEquals(10, first.updatedPet.adventureEnergy)
        assertTrue(first.needsTasksToEnergize)
        assertTrue(first.message.contains("complete your tasks to energise me", ignoreCase = true))

        val second = engine.performTrick(first.updatedPet, 1)
        assertFalse(second.performed)
        assertTrue(second.needsTasksToEnergize)
        assertTrue(second.message.contains("complete your tasks to energise me", ignoreCase = true))
    }

    @Test
    fun `feeding berry snack spends pebbles and boosts energy`() {
        val pet = PetStateEntity(species = PetSpecies.DRAGON, name = "Ignis", pebbles = 6, adventureEnergy = 15)
        val res = engine.feedBerrySnack(pet)
        assertTrue(res.fed)
        assertEquals(3, res.updatedPet.pebbles)
        assertEquals(40, res.updatedPet.adventureEnergy)

        val broke = res.updatedPet.copy(pebbles = 1)
        val failRes = engine.feedBerrySnack(broke)
        assertFalse(failRes.fed)
        assertTrue(failRes.message.contains("complete a task", ignoreCase = true))
    }
}
