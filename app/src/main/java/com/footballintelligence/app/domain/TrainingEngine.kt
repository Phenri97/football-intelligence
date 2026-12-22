package com.footballintelligence.app.domain

import kotlin.random.Random

/** Applies the selected weekly training plan after calendar recovery. */
object TrainingEngine {
    fun applyWeekly(state: AlphaGameState): AlphaGameState {
        val facilityMultiplier = 1.0 + state.trainingCenterLevel.coerceIn(0, 10) * 0.06
        val intensityMultiplier = when (state.trainingIntensity) {
            "Leve" -> 0.70
            "Intenso" -> 1.25
            else -> 1.0
        }
        val intensityFitness = when (state.trainingIntensity) {
            "Leve" -> 2
            "Intenso" -> -5
            else -> 0
        }
        val focusFitness = when (state.trainingFocus) {
            "Físico" -> 2
            "Recuperação" -> 4
            else -> 0
        }
        val improvedPlayers = mutableListOf<String>()
        val revised = state.players.map { player ->
            if (player.injuryDays > 0) {
                player
            } else {
                val ageMultiplier = when {
                    player.age <= 21 -> 1.20
                    player.age <= 25 -> 1.0
                    player.age <= 29 -> 0.60
                    else -> 0.20
                }
                val focusMultiplier = when (state.trainingFocus) {
                    "Técnico" -> 1.60
                    "Juventude" -> if (player.age <= 23) 2.0 else 0.25
                    "Físico" -> 0.60
                    "Recuperação" -> 0.0
                    else -> 1.0
                }
                val developmentChance = (0.025 * facilityMultiplier * intensityMultiplier *
                    ageMultiplier * focusMultiplier).coerceIn(0.0, 0.12)
                val random = Random(state.careerDay * 31 + player.name.hashCode() + state.trainingFocus.hashCode())
                val improves = player.rating < player.potential && random.nextDouble() < developmentChance
                if (improves) improvedPlayers += player.name
                player.copy(
                    rating = if (improves) (player.rating + 1).coerceAtMost(player.potential) else player.rating,
                    fitness = (player.fitness + intensityFitness + focusFitness).coerceIn(25, 100)
                )
            }
        }
        val report = improvedPlayers.take(3).joinToString(", ").takeIf { improvedPlayers.isNotEmpty() }
            ?.let { "Treino semanal: evolução de ${improvedPlayers.size} atleta(s) — $it." }
        return state.copy(
            players = revised,
            managerInbox = if (report != null) (listOf(report) + state.managerInbox).take(30) else state.managerInbox
        )
    }
}
