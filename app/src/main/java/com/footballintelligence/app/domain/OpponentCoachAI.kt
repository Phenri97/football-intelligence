package com.footballintelligence.app.domain

/**
 * Deterministic opponent manager. Re-evaluates the match context every minute:
 * score, clock, relative squad quality, knockout pressure and dismissals.
 * No network, model download, API key or device-specific inference runtime.
 */
data class OpponentTacticalPlan(
    val approach: String,
    val pressing: Int,
    val attackModifier: Double,
    val defensiveModifier: Double,
    val reason: String
)

object OpponentCoachAI {
    fun decide(
        match: LiveMatchState,
        team: AlphaGameState,
        managedTeamRating: Double = team.players.map { it.rating.toDouble() }.average().takeIf { it.isFinite() } ?: 55.0
    ): OpponentTacticalPlan {
        val opponentGoalDifference = match.awayGoals - match.homeGoals
        val lateGame = match.minute >= 70 || match.phase.startsWith("EXTRA_TIME")
        val opponentDismissed = match.awayRedCards > 0
        val managedDismissed = match.homeRedCards > 0
        val qualityGap = match.opponentStrength - managedTeamRating
        val approach: String
        val pressing: Int
        val reason: String
        when {
            opponentDismissed -> {
                approach = "Defensiva"; pressing = 34
                reason = "Com um jogador a menos, fecha espaços e protege a área."
            }
            opponentGoalDifference <= -2 && match.minute >= 35 -> {
                approach = "Ofensiva"; pressing = 84
                reason = "Está dois gols atrás e aumenta o risco para buscar reação."
            }
            opponentGoalDifference < 0 && match.minute >= 55 -> {
                approach = "Ofensiva"; pressing = if (lateGame) 78 else 69
                reason = "Está em desvantagem e adianta as linhas para pressionar."
            }
            opponentGoalDifference > 0 && lateGame -> {
                approach = "Defensiva"; pressing = 36
                reason = "Está à frente no placar e protege a vantagem."
            }
            opponentGoalDifference > 0 && match.minute >= 55 -> {
                approach = "Equilibrada"; pressing = 46
                reason = "Administra a vantagem sem abandonar as transições."
            }
            managedDismissed -> {
                approach = "Ofensiva"; pressing = 72
                reason = "Aproveita a superioridade numérica para pressionar."
            }
            qualityGap >= 6.0 -> {
                approach = "Ofensiva"; pressing = 66
                reason = "A superioridade técnica incentiva o controle territorial."
            }
            qualityGap <= -6.0 -> {
                approach = "Contra-ataque"; pressing = 50
                reason = "A diferença técnica recomenda linhas compactas e transições."
            }
            else -> {
                approach = "Equilibrada"; pressing = 54
                reason = "Mantém equilíbrio e observa os espaços antes de assumir riscos."
            }
        }
        val attackModifier = when (approach) {
            "Ofensiva" -> 4.5
            "Contra-ataque" -> 2.2
            "Defensiva" -> -2.4
            else -> 0.0
        }
        val defensiveModifier = when (approach) {
            "Defensiva" -> 3.8
            "Contra-ataque" -> 1.0
            "Ofensiva" -> -1.8
            else -> 0.0
        }
        return OpponentTacticalPlan(approach, pressing, attackModifier, defensiveModifier, reason)
    }
}
