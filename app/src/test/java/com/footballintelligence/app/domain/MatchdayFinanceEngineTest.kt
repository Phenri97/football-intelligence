package com.footballintelligence.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchdayFinanceEngineTest {
    private fun career() = AlphaGameState.initial().startNewCareer(CareerSeasonEngine.clubs.first(), "Treinador")

    @Test
    fun homeMatchAddsGateRevenueAndDeductsOperatingCostsAndPayroll() {
        val state = career()
        val (updated, report) = MatchdayFinanceEngine.settle(state, isHome = true, opponentStrength = 72.0)
        val grossGate = updated.totalRevenue - state.totalRevenue
        val costs = updated.totalExpenses - state.totalExpenses

        assertTrue(grossGate > 0)
        assertTrue(costs > 0)
        assertEquals(state.cash + grossGate - costs, updated.cash)
        assertTrue(report.contains("Público"))
        assertTrue(report.contains("Folha semanal"))
    }

    @Test
    fun awayMatchDoesNotCreateHomeGateRevenueAndStillChargesPayrollAndTravel() {
        val state = career()
        val (updated, report) = MatchdayFinanceEngine.settle(state, isHome = false, opponentStrength = 72.0)
        val costs = updated.totalExpenses - state.totalExpenses
        val expectedCosts = 65_000L + (state.monthlyWageBill + state.managerSalary) / 4

        assertEquals(0L, updated.totalRevenue - state.totalRevenue)
        assertEquals(expectedCosts, costs)
        assertEquals(state.cash - expectedCosts, updated.cash)
        assertTrue(report.contains("Saldo do dia"))
    }

    @Test
    fun copaDoBrasilGateShareFollowsEachPhase() {
        val id = BrazilCupCareerEngine.competitionId
        assertEquals(60, MatchdayFinanceEngine.gateSharePercent(id, 1, true))
        assertEquals(40, MatchdayFinanceEngine.gateSharePercent(id, 1, false))
        assertEquals(60, MatchdayFinanceEngine.gateSharePercent(id, 4, true))
        assertEquals(40, MatchdayFinanceEngine.gateSharePercent(id, 4, false))
        assertEquals(100, MatchdayFinanceEngine.gateSharePercent(id, 5, true))
        assertEquals(0, MatchdayFinanceEngine.gateSharePercent(id, 5, false))
        assertEquals(100, MatchdayFinanceEngine.gateSharePercent(id, 8, true))
        assertEquals(0, MatchdayFinanceEngine.gateSharePercent(id, 8, false))
        assertEquals(0, MatchdayFinanceEngine.gateSharePercent(id, 9, true))
        assertEquals(0, MatchdayFinanceEngine.gateSharePercent(id, 9, false))
    }

    @Test
    fun awayClubReceivesFortyPercentOfNetGateInEarlyBrazilCupPhases() {
        val state = career()
        val (updated, report) = MatchdayFinanceEngine.settle(
            state, isHome = false, opponentStrength = 72.0, weeksElapsed = 0,
            competitionId = BrazilCupCareerEngine.competitionId, phase = 2,
            opponentName = "Flamengo"
        )

        assertTrue(updated.totalRevenue > state.totalRevenue)
        assertEquals(0L, updated.totalExpenses - state.totalExpenses)
        assertTrue(report.contains("40% da renda líquida"))
        assertEquals(state.cash + (updated.totalRevenue - state.totalRevenue), updated.cash)
    }

    @Test
    fun brazilCupFinalDoesNotPayGateRevenueToEitherClub() {
        val state = career()
        val (updated, report) = MatchdayFinanceEngine.settle(
            state, isHome = false, opponentStrength = 72.0, weeksElapsed = 0,
            competitionId = BrazilCupCareerEngine.competitionId, phase = 9,
            opponentName = "Flamengo", neutralVenue = true
        )

        assertEquals(state.totalRevenue, updated.totalRevenue)
        assertEquals(state.cash, updated.cash)
        assertTrue(report.contains("0% da renda líquida"))
    }

    @Test
    fun financeReportUsesRealLineBreaksInsteadOfLiteralEscapes() {
        val state = career()
        val (_, report) = MatchdayFinanceEngine.settle(state, isHome = true, opponentStrength = 60.0)

        assertTrue(report.lines().size >= 6)
        assertFalse(report.contains("\\n"))
        assertTrue(report.startsWith("FINANÇAS DA PARTIDA\nPúblico estimado:"))
    }

    @Test
    fun zeroTicketPriceDoesNotCrashOrCreateRevenue() {
        val state = career().copy(averageTicketPrice = 0)
        val (updated, _) = MatchdayFinanceEngine.settle(state, isHome = true, opponentStrength = 55.0)
        assertEquals(0L, updated.totalRevenue - state.totalRevenue)
    }

    @Test
    fun secondFixtureInSameCalendarWeekDoesNotChargePayrollTwice() {
        val state = career()
        val (updated, _) = MatchdayFinanceEngine.settle(state, isHome = false, opponentStrength = 60.0, weeksElapsed = 0)
        assertEquals(65_000L, updated.totalExpenses - state.totalExpenses)
    }
}
