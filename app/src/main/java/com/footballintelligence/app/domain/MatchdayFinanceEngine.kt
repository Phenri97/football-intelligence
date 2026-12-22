package com.footballintelligence.app.domain

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.sqrt

/** Financial consequences for one completed fixture in the managed club's career. */
object MatchdayFinanceEngine {
    fun settle(state: AlphaGameState, isHome: Boolean, opponentStrength: Double, weeksElapsed: Int = 1): Pair<AlphaGameState, String> {
        val demand = (
            0.62 +
                (state.morale - 60) / 180.0 +
                (state.supporterMood - 60) / 220.0 +
                (state.mediaReputation - 50) / 500.0 +
                (opponentStrength - 60) / 240.0
            ).coerceIn(0.25, 0.98)
        val priceSensitivity = sqrt(55.0 / state.averageTicketPrice.coerceAtLeast(1)).coerceIn(0.82, 1.16)
        val attendanceRate = (demand * priceSensitivity).coerceIn(0.20, 0.98)
        val attendance = if (isHome) (state.stadiumCapacity.coerceAtLeast(1) * attendanceRate).toInt() else 0
        val grossGate = attendance.toLong() * state.averageTicketPrice.coerceAtLeast(0)
        val matchdayOperatingCosts = if (isHome) (grossGate * 0.18).toLong() + 85_000L else 65_000L
        val weeklyPayroll = ((state.monthlyWageBill + state.managerSalary).coerceAtLeast(0) / 4) * weeksElapsed.coerceAtLeast(0)
        val totalMatchdayCosts = matchdayOperatingCosts + weeklyPayroll
        val net = grossGate - totalMatchdayCosts
        val updated = state.copy(
            cash = state.cash + net,
            totalRevenue = state.totalRevenue + grossGate,
            totalExpenses = state.totalExpenses + totalMatchdayCosts
        )
        val nf = NumberFormat.getIntegerInstance(Locale.forLanguageTag("pt-BR"))
        val report = buildString {
            append("FINANÇAS DA PARTIDA\\n")
            append("Público: ${nf.format(attendance)} • Bilheteria: R$ ${nf.format(grossGate)}\\n")
            append("Operação: R$ ${nf.format(matchdayOperatingCosts)} • Folha semanal: R$ ${nf.format(weeklyPayroll)}\\n")
            append("Saldo do dia: ${if (net >= 0) "+" else "-"}R$ ${nf.format(kotlin.math.abs(net))}")
        }
        return updated to report
    }
}
