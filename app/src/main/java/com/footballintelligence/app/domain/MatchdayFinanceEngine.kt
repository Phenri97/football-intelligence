package com.footballintelligence.app.domain

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.sqrt

/** Financial consequences for one completed fixture in the managed club's career. */
object MatchdayFinanceEngine {
    fun gateSharePercent(competitionId: String, phase: Int, isHome: Boolean): Int {
        if (competitionId != BrazilCupCareerEngine.competitionId) return if (isHome) 100 else 0
        return when (phase) {
            in 1..4 -> if (isHome) 60 else 40
            in 5..8 -> if (isHome) 100 else 0
            9 -> 0 // The final gate belongs to the CBF.
            else -> 0
        }
    }

    fun settle(
        state: AlphaGameState,
        isHome: Boolean,
        opponentStrength: Double,
        weeksElapsed: Int = 1,
        competitionId: String = "league",
        phase: Int = 0,
        opponentName: String = "",
        neutralVenue: Boolean = false
    ): Pair<AlphaGameState, String> {
        val demand = (
            0.62 +
                (state.morale - 60) / 180.0 +
                (state.supporterMood - 60) / 220.0 +
                (state.mediaReputation - 50) / 500.0 +
                (opponentStrength - 60) / 240.0
            ).coerceIn(0.25, 0.98)
        val priceSensitivity = sqrt(55.0 / state.averageTicketPrice.coerceAtLeast(1)).coerceIn(0.82, 1.16)
        val attendanceRate = (demand * priceSensitivity).coerceIn(0.20, 0.98)
        val homeCapacity = if (isHome) state.stadiumCapacity.coerceAtLeast(1) else
            CareerSeasonEngine.clubs.firstOrNull { it.name == opponentName }?.stadium ?: 8_000
        val ticketPrice = if (isHome) state.averageTicketPrice.coerceAtLeast(0) else 45L
        val attendance = (homeCapacity * attendanceRate).toInt()
        val grossGate = attendance.toLong() * ticketPrice
        val homeOperatingCosts = if (neutralVenue) 0L else (grossGate * 0.18).toLong() + 85_000L
        val netGate = (grossGate - homeOperatingCosts).coerceAtLeast(0L)
        val homeGateDeficit = if (isHome && !neutralVenue) (homeOperatingCosts - grossGate).coerceAtLeast(0L) else 0L
        val sharePercent = if (neutralVenue && competitionId == BrazilCupCareerEngine.competitionId && phase == 9)
            0 else gateSharePercent(competitionId, phase, isHome)
        val gateIncome = netGate * sharePercent / 100
        val travelCosts = if (!isHome && !neutralVenue && competitionId != BrazilCupCareerEngine.competitionId)
            65_000L else 0L
        // Home operating costs are deducted before the CBF's net-gate split.
        val weeklyPayroll = ((state.monthlyWageBill + state.managerSalary).coerceAtLeast(0) / 4) * weeksElapsed.coerceAtLeast(0)
        val totalMatchdayCosts = travelCosts + weeklyPayroll + homeGateDeficit
        val net = gateIncome - totalMatchdayCosts
        val updated = state.copy(
            cash = state.cash + net,
            totalRevenue = state.totalRevenue + gateIncome,
            totalExpenses = state.totalExpenses + totalMatchdayCosts
        )
        val nf = NumberFormat.getIntegerInstance(Locale.forLanguageTag("pt-BR"))
        val report = buildString {
            append("FINANÇAS DA PARTIDA\\n")
            append("Público estimado: ${nf.format(attendance)} • Bilheteria bruta: R$ ${nf.format(grossGate)}\\n")
            append("Receita do clube: R$ ${nf.format(gateIncome)} (${sharePercent}% da renda líquida)\\n")
            append("Custos do estádio (antes da divisão): R$ ${nf.format(homeOperatingCosts)}\\n")
            append("Viagem: R$ ${nf.format(travelCosts)} • Folha semanal: R$ ${nf.format(weeklyPayroll)}\\n")
            append("Saldo do dia: ${if (net >= 0) "+" else "-"}R$ ${nf.format(kotlin.math.abs(net))}")
        }
        return updated to report
    }
}
