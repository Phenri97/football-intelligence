package com.footballintelligence.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AcademyEngineTest {
    private fun career() = AlphaGameState.initial().startNewCareer(CareerSeasonEngine.clubs.first(), "Treinador")

    @Test
    fun scoutingChargesTheClubAndCapsAcademyAtEightProspects() {
        var state = career().copy(cash = 1_000_000L)
        repeat(7) {
            val result = state.createYouth()
            state = result.first
            assertTrue(result.second.contains("Novo jovem"))
        }
        assertEquals(8, state.youth.size)
        assertEquals(475_000L, state.cash)
        val ninth = state.createYouth()
        assertEquals(8, ninth.first.youth.size)
        assertTrue(ninth.second.contains("cheias"))
    }

    @Test
    fun promotionMovesYouthIntoSeniorSquadWithContractAndWage() {
        val state = career().copy(cash = 1_000_000L)
        val prospect = Player("Promessa Teste", "ATA", 50, 17, 82, marketValue = 400_000L,
            generated = true, monthlyWage = 0L, contractMonths = 0, sourceLabel = "BASE DO CLUBE")
        val prepared = state.copy(youth = listOf(prospect))
        val result = prepared.promoteYouth(prospect.name)
        val updated = result.first

        assertTrue(updated.players.any { it.name == prospect.name })
        assertTrue(updated.youth.isEmpty())
        assertEquals(36, updated.players.first { it.name == prospect.name }.contractMonths)
        assertEquals(45_000L, updated.monthlyWageBill - prepared.monthlyWageBill)
        assertEquals(950_000L, updated.cash)
        assertTrue(result.second.contains("Promoção concluída"))
    }

    @Test
    fun underageProspectCannotBePromoted() {
        val state = career()
        val prospect = Player("Muito Jovem", "MEI", 45, 15, 80, generated = true, monthlyWage = 0L, contractMonths = 0)
        val prepared = state.copy(youth = listOf(prospect))
        val result = prepared.promoteYouth(prospect.name)

        assertEquals(prepared, result.first)
        assertTrue(result.second.contains("16 anos"))
    }

    @Test
    fun youthProspectsCannotBeGeneratedWithoutScoutingBudget() {
        val state = career().copy(cash = 50_000L)
        val result = state.createYouth()
        assertEquals(state, result.first)
        assertTrue(result.second.contains("Saldo insuficiente"))
    }

    @Test
    fun releasingYouthFreesAcademyCapacityWithoutChangingSeniorPayroll() {
        val state = career().copy(cash = 900_000L)
        val prospect = state.youth.first()
        val result = state.releaseYouth(prospect.name)
        val updated = result.first

        assertTrue(updated.youth.none { it.name == prospect.name })
        assertEquals(state.players, updated.players)
        assertEquals(state.cash, updated.cash)
        assertEquals(state.monthlyWageBill, updated.monthlyWageBill)
        assertTrue(result.second.contains("vaga foi liberada"))
    }

    @Test
    fun releasingUnknownYouthDoesNotChangeCareerState() {
        val state = career()
        val result = state.releaseYouth("Atleta inexistente")
        assertEquals(state, result.first)
        assertTrue(result.second.contains("não encontrado"))
    }

    @Test
    fun scoutingAgainAfterReleasingAProspectProducesANewCandidate() {
        val state = career().copy(cash = 1_000_000L)
        val firstResult = state.createYouth()
        val firstProspect = firstResult.first.youth.last()
        val released = firstResult.first.releaseYouth(firstProspect.name).first
        val secondResult = released.createYouth()
        val secondProspect = secondResult.first.youth.last()

        assertEquals(2, secondResult.first.academyScoutingSequence)
        assertTrue(firstProspect.name != secondProspect.name ||
            firstProspect.rating != secondProspect.rating ||
            firstProspect.age != secondProspect.age ||
            firstProspect.potential != secondProspect.potential)
    }
}
