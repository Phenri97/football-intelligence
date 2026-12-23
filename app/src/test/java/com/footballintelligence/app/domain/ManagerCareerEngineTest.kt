package com.footballintelligence.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ManagerCareerEngineTest {
    @Test
    fun managerCareerAndWeeklySystemsDoNotAdvanceDuringLiveMatch() {
        val base = AlphaGameState.initial().startNewCareer(CareerSeasonEngine.clubs.first(), "Treinador")
        val live = base.copy(
            activeMatch = LiveMatchState("Rival", 60.0, true),
            managerOffers = listOf(ManagerJobOffer("Outro Clube", 100_000L, 60, 12, "Objetivo"))
        )
        assertSame(live, CareerWeekEngine.advance(live, 1))
        assertSame(live, ManagerCareerEngine.generateOffers(live))
        assertSame(live, ManagerCareerEngine.rejectOffer(live, 0).first)
        assertSame(live, ManagerCareerEngine.renewContract(live).first)
        assertSame(live, ManagerCareerEngine.boardReview(live).first)
        assertSame(live, ManagerCareerEngine.approachJobMarket(live))
    }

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
        assertTrue(updated.careerFixtures.filter {
            it.competitionId != BrazilCupCareerEngine.competitionId
        }.none { it.home == oldClub.name || it.away == oldClub.name })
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

    @Test
    fun managerCanRenewWhenContractIsNearExpiryAndBoardConfidenceIsHealthy() {
        val state = AlphaGameState.initial().copy(
            managerSalary = 200_000L,
            managerContractMonths = 2,
            managerReputation = 82,
            boardConfidence = 70
        )
        val updated = ManagerCareerEngine.renewContract(state).first

        assertEquals(24, updated.managerContractMonths)
        assertEquals(230_000L, updated.managerSalary)
        assertTrue(updated.managerInbox.first().contains("renovado"))
    }

    @Test
    fun managerCannotRenewTooEarlyOrWithLowBoardConfidence() {
        val tooEarly = AlphaGameState.initial().copy(managerContractMonths = 8)
        assertEquals(tooEarly, ManagerCareerEngine.renewContract(tooEarly).first)

        val lowConfidence = AlphaGameState.initial().copy(managerContractMonths = 2, boardConfidence = 20)
        assertEquals(lowConfidence, ManagerCareerEngine.renewContract(lowConfidence).first)
    }

    @Test
    fun managerCannotChangeClubDuringAnActiveMatch() {
        val base = AlphaGameState.initial().startNewCareer(CareerSeasonEngine.clubs.first(), "Treinador")
        val offer = ManagerJobOffer("Novo Clube FC", 220_000, 68, 18, "Disputar acesso")
        val match = ReactiveMatchEngine.start("Rival FC", 60.0, true)
        val state = base.copy(managerOffers = listOf(offer), activeMatch = match)

        val result = ManagerCareerEngine.acceptOffer(state, 0)
        assertEquals(state, result.first)
        assertTrue(result.second.contains("Finalize a partida"))
    }
}
