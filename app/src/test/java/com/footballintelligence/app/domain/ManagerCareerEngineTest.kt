package com.footballintelligence.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ManagerCareerEngineTest {
    @Test
    fun acceptingNewJobCreatesNewClubSquadAndFixtures() {
        val oldClub = CareerSeasonEngine.clubs.first()
        val original = AlphaGameState.initial().startNewCareer(oldClub, "Treinador Teste")
            .copy(managerReputation = 81, managerSalary = 150_000)
        val offer = ManagerJobOffer("Novo Clube FC", 220_000, 68, 18, "Disputar acesso")
        val withOffer = original.copy(managerOffers = listOf(offer))

        val updated = ManagerCareerEngine.acceptOffer(withOffer, 0).first

        assertEquals("Novo Clube FC", updated.clubName)
        assertEquals(220_000L, updated.managerSalary)
        assertEquals(81, updated.managerReputation)
        assertEquals(0, updated.played)
        assertEquals(0, updated.points)
        assertTrue(updated.players.size >= 18)
        assertTrue(updated.careerFixtures.isNotEmpty())
        assertTrue(updated.careerFixtures.any { it.home == updated.clubName || it.away == updated.clubName })
        assertTrue(updated.careerFixtures.none { it.home == oldClub.name || it.away == oldClub.name })
        assertTrue(updated.managerInbox.first().contains("Novo Clube FC"))
        assertFalse(updated.managerDismissed)
    }

    @Test
    fun invalidJobOfferDoesNotChangeCareer() {
        val original = AlphaGameState.initial().startNewCareer(CareerSeasonEngine.clubs.first(), "Treinador")
        val result = ManagerCareerEngine.acceptOffer(original, 0)
        assertEquals(original, result.first)
        assertTrue(result.second.contains("não encontrada"))
    }
}
