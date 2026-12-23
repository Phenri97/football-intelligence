package com.footballintelligence.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarLifecycleTest {
    private fun career() = AlphaGameState.initial().startNewCareer(CareerSeasonEngine.clubs.first(), "Treinador")

    @Test
    fun contractsAndLoansAdvanceOnlyWhenAFullMonthBoundaryIsCrossed() {
        val state = career()
        val player = state.players.first().copy(contractMonths = 1)
        val loanPlayer = state.players[1].copy(contractMonths = 12)
        val fee = 25_000L
        val prepared = state.copy(
            players = listOf(player, loanPlayer) + state.players.drop(2),
            startingLineup = listOf(player.name, loanPlayer.name),
            loanedPlayers = listOf(PlayerLoan(loanPlayer, "Clube de origem", fee, 1)),
            monthlyWageBill = state.monthlyWageBill
        )

        val updated = prepared.advanceCalendarWeeks(5)

        assertFalse(updated.players.any { it.name == player.name })
        assertFalse(updated.players.any { it.name == loanPlayer.name })
        assertTrue(updated.availableFreeAgents().any { it.name == player.name })
        assertTrue(updated.loanedPlayers.isEmpty())
        assertFalse(updated.startingLineup.contains(player.name))
        assertFalse(updated.startingLineup.contains(loanPlayer.name))
        assertEquals((prepared.monthlyWageBill - player.monthlyWage - fee).coerceAtLeast(0), updated.monthlyWageBill)
        assertEquals(prepared.careerDay + 35, updated.careerDay)
    }

    @Test
    fun fourWeeksDoNotPrematurelyExpireMonthlyContracts() {
        val state = career()
        val player = state.players.first().copy(contractMonths = 1)
        val prepared = state.copy(players = listOf(player) + state.players.drop(1))
        val updated = prepared.advanceCalendarWeeks(4)

        assertEquals(1, updated.players.first { it.name == player.name }.contractMonths)
        assertEquals(29, updated.careerDay)
    }

    @Test
    fun noCalendarProgressDoesNotChangeContractsOrLoans() {
        val state = career()
        val player = state.players.first().copy(contractMonths = 1)
        val prepared = state.copy(players = listOf(player) + state.players.drop(1))
        assertEquals(prepared, prepared.advanceCalendarWeeks(0))
    }

    @Test
    fun seniorAndYouthPlayersAgeOncePerCareerYear() {
        val state = career()
        val senior = state.players.first().copy(age = 20)
        val prospect = Player("Jovem Teste", "MEI", 48, 17, 78, generated = true, monthlyWage = 0L, contractMonths = 0)
        val prepared = state.copy(
            careerDay = 1,
            players = listOf(senior) + state.players.drop(1),
            youth = listOf(prospect)
        )
        val updated = prepared.advanceCalendarWeeks(52)

        assertEquals(21, updated.players.first { it.name == senior.name }.age)
        assertEquals(18, updated.youth.single().age)
    }
}
