package com.footballintelligence.app.domain

import kotlin.math.exp
import kotlin.random.Random
import java.text.NumberFormat
import java.util.Locale

/** Offline match model: tactical choices influence simulated chances, risk and fatigue. */
object MatchEngine {
    data class MatchContext(val opponent: String = "Fortaleza EC", val opponentStrength: Double = 69.0, val home: Boolean = true, val refereeStrictness: Double = 0.50, val pitchQuality: Double = 0.85, val weatherPenalty: Double = 0.0, val attendanceFactor: Double = -1.0)
    fun play(state: AlphaGameState, context: MatchContext = MatchContext()): Pair<AlphaGameState, String> {
        val available = state.players.filter { it.fitness >= 45 }
        val squadRating = (available.ifEmpty { state.players }).map { it.rating * (0.78 + it.fitness / 450.0) }.average()
        val homeAdvantage = if (context.home) 3.2 else 0.0
        val moraleFactor = (state.morale - 65) / 100.0
        val pitchFactor = (context.pitchQuality - 0.75) * 2.0
        val fatigueFactor = ((available.map { it.fitness }.average() - 80) / 45.0).coerceIn(-1.0, 0.35)
        val tacticalAttack = when (state.tacticalApproach) {
            "Ofensiva" -> 2.8
            "Defensiva" -> -1.8
            "Contra-ataque" -> if (context.home) 0.8 else 2.1
            else -> 0.0
        }
        val tacticalProtection = when (state.tacticalApproach) {
            "Ofensiva" -> -2.3
            "Defensiva" -> 2.8
            "Contra-ataque" -> 1.4
            else -> 0.0
        }
        val pressing = ((state.pressingIntensity - 50) / 25.0).coerceIn(-1.5, 2.0)
        val attack = squadRating + homeAdvantage + moraleFactor * 3 + pitchFactor + fatigueFactor * 2.0 +
            tacticalAttack + pressing * 1.2 - context.weatherPenalty
        val opponent = context.opponentStrength
        val homeLambda = (1.28 * exp((attack - opponent) / 23.0)).coerceIn(0.25, 3.2)
        val awayLambda = (1.05 * exp((opponent - (squadRating + moraleFactor * 2 + tacticalProtection + pressing * 0.35)) / 26.0)).coerceIn(0.20, 2.8)
        val homeGoals = poisson(homeLambda); val awayGoals = poisson(awayLambda)
        val pointsEarned = when { homeGoals > awayGoals -> 3; homeGoals == awayGoals -> 1; else -> 0 }
        val capacity = state.stadiumCapacity.coerceAtLeast(1)
        val priceSensitivity = kotlin.math.sqrt(55.0 / state.averageTicketPrice.coerceAtLeast(1)).coerceIn(0.82, 1.16)
        val formDemand = (0.62 + (state.morale - 60) / 180.0 + (opponent - 60) / 240.0).coerceIn(0.32, 0.96)
        val attendanceRate = if (context.attendanceFactor > 0.0) context.attendanceFactor.coerceIn(0.20, 1.0) else (formDemand * priceSensitivity).coerceIn(0.25, 0.98)
        val attendance = (capacity * attendanceRate).toInt()
        val fouls = (18 + context.refereeStrictness * 12 + (state.pressingIntensity - 50) * 0.06 + Random.nextInt(-4, 5)).toInt().coerceIn(8, 38)
        val yellowCards = (1 + context.refereeStrictness * 4 + (if (state.pressingIntensity > 75) 1 else 0) + Random.nextInt(0, 3)).toInt().coerceIn(0, 8)
        val redCards = if (context.refereeStrictness > 0.72 && Random.nextDouble() < 0.12) 1 else 0
        val grossGate = attendance.toLong() * state.averageTicketPrice.coerceAtLeast(0)
        val matchdayCosts = (grossGate * 0.18).toLong() + 85_000L
        val weeklyPayroll = state.monthlyWageBill / 4
        val netMatchday = grossGate - matchdayCosts - weeklyPayroll
        val pressingFatigue = if (state.pressingIntensity >= 75) 4 else if (state.pressingIntensity <= 30) 1 else 0
        val updatedPlayers = state.players.map { p ->
            val minutesLoad = (if (p.fitness > 50) Random.nextInt(4, 12) else Random.nextInt(1, 5)) + pressingFatigue
            p.copy(fitness = (p.fitness - minutesLoad).coerceAtLeast(35), morale = (p.morale + if (pointsEarned == 3) 2 else if (pointsEarned == 0) -2 else 0).coerceIn(20, 99))
        }
        val nf = NumberFormat.getIntegerInstance(Locale.forLanguageTag("pt-BR"))
        val report = "${if (pointsEarned == 3) "Vitória" else if (pointsEarned == 1) "Empate" else "Derrota"}: ${state.clubName} $homeGoals x $awayGoals ${context.opponent}. Sistema: ${state.formation} • ${state.tacticalApproach}. Público: ${nf.format(attendance)}. Bilheteria bruta: R$ ${nf.format(grossGate)}. Faltas: $fouls • amarelos: $yellowCards • vermelhos: $redCards."
        val updated = state.copy(cash = state.cash + netMatchday, points = state.points + pointsEarned, played = state.played + 1, wins = state.wins + if (pointsEarned == 3) 1 else 0, draws = state.draws + if (pointsEarned == 1) 1 else 0, losses = state.losses + if (pointsEarned == 0) 1 else 0, goalsFor = state.goalsFor + homeGoals, goalsAgainst = state.goalsAgainst + awayGoals, morale = (state.morale + if (pointsEarned == 3) 3 else if (pointsEarned == 1) 1 else -3).coerceIn(20, 99), players = updatedPlayers, totalRevenue = state.totalRevenue + grossGate, totalExpenses = state.totalExpenses + matchdayCosts + weeklyPayroll, lastMatchReport = report, careerDay = state.careerDay + 7)
        return updated to report
    }
    private fun poisson(lambda: Double): Int {
        val limit = exp(-lambda); var product = 1.0; var count = 0
        do { count++; product *= Random.nextDouble() } while (product > limit && count < 12)
        return (count - 1).coerceAtMost(7)
    }
}
