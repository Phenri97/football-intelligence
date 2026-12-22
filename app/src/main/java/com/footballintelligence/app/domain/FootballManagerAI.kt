package com.footballintelligence.app.domain

/** Lightweight deterministic decision engine. Fully offline; no API, key or model download. */
data class ManagerAdvice(val formation: String, val approach: String, val pressing: Int, val headline: String, val reasons: List<String>)

object FootballManagerAI {
    fun recommend(state: AlphaGameState, opponentStrength: Double = 70.0): ManagerAdvice {
        val squad = state.players
        val averageRating = squad.map { it.rating }.average().takeIf { it.isFinite() } ?: 55.0
        val averageFitness = squad.map { it.fitness }.average().takeIf { it.isFinite() } ?: 75.0
        val attackers = squad.filter { it.position in listOf("ATA", "PE", "PD") }
        val defenders = squad.filter { it.position in listOf("ZAG", "LE", "LD", "GOL") }
        val attackQuality = attackers.map { it.rating }.average().takeIf { it.isFinite() } ?: averageRating
        val defenseQuality = defenders.map { it.rating }.average().takeIf { it.isFinite() } ?: averageRating
        val gap = averageRating - opponentStrength
        val reasons = mutableListOf<String>()
        val approach: String
        val formation: String
        val pressing: Int
        when {
            averageFitness < 62.0 -> {
                approach = "Defensiva"; formation = "4-2-3-1"; pressing = 32
                reasons += "Condição média baixa (${averageFitness.toInt()}%): reduzir pressão para preservar o elenco."
            }
            gap >= 5.0 && attackQuality >= defenseQuality -> {
                approach = "Ofensiva"; formation = "4-3-3"; pressing = 68
                reasons += "Vantagem técnica estimada e força ofensiva para assumir iniciativa."
            }
            gap <= -5.0 -> {
                approach = "Contra-ataque"; formation = "4-2-3-1"; pressing = 48
                reasons += "Adversário superior no papel: proteger o meio e explorar transições."
            }
            defenseQuality < attackQuality - 7.0 -> {
                approach = "Defensiva"; formation = "5-3-2"; pressing = 42
                reasons += "Retaguarda é o setor mais frágil; reforçar a proteção central."
            }
            else -> {
                approach = "Equilibrada"; formation = "4-4-2"; pressing = 54
                reasons += "Forças relativamente equilibradas: manter linhas compactas e flexibilidade."
            }
        }
        if (state.morale < 45) reasons += "Moral baixa (${state.morale}%): evitar abordagem excessivamente agressiva."
        if (averageFitness >= 82.0 && approach != "Defensiva") reasons += "Boa condição física permite sustentar intensidade moderada/alta."
        if (attackQuality < 55.0) reasons += "Prioridade de mercado: atacante com finalização e movimentação."
        if (defenseQuality < 55.0) reasons += "Prioridade de mercado: zagueiro ou goleiro para elevar a segurança defensiva."
        return ManagerAdvice(formation, approach, pressing, "Plano recomendado: $formation • $approach", reasons.distinct())
    }

    /** Scores a target by squad need, age curve, potential and affordability. */
    fun evaluateTransfer(state: AlphaGameState, target: Player, askingPrice: Long): Int {
        val samePosition = state.players.filter { it.position == target.position }
        val weakest = samePosition.minOfOrNull { it.rating } ?: 48
        val need = (target.rating - weakest + 12).coerceIn(0, 25)
        val development = ((target.potential - target.rating) / 2).coerceIn(0, 15) + if (target.age <= 23) 5 else 0
        val affordability = when {
            askingPrice <= state.cash / 12 -> 25
            askingPrice <= state.cash / 6 -> 18
            askingPrice <= state.cash / 3 -> 8
            else -> 0
        }
        return (need + development + affordability).coerceIn(0, 70)
    }
}
