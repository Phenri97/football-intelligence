package com.footballintelligence.app.domain

import kotlin.random.Random

/** Applies the selected weekly training plan after calendar recovery. */
object TrainingEngine {
    fun applyWeekly(state: AlphaGameState): AlphaGameState {
        if (state.activeMatch != null) return state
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
        val improvedYouth = mutableListOf<String>()
        val revisedYouth = state.youth.map { prospect ->
            val ageMultiplier = when {
                prospect.age <= 17 -> 1.25
                prospect.age <= 19 -> 1.0
                else -> 0.50
            }
            val focusMultiplier = when (state.trainingFocus) {
                "Juventude" -> 2.20
                "Técnico" -> 1.30
                "Físico" -> 0.70
                "Recuperação" -> 0.40
                else -> 1.0
            }
            val academyMultiplier = 1.0 + state.academyLevel.coerceIn(0, 10) * 0.08 +
                state.trainingCenterLevel.coerceIn(0, 10) * 0.02
            val chance = (0.02 * academyMultiplier * intensityMultiplier * ageMultiplier * focusMultiplier).coerceIn(0.0, 0.15)
            val random = Random(state.careerDay * 37 + prospect.name.hashCode() + state.academyLevel * 101)
            val improves = prospect.rating < prospect.potential && random.nextDouble() < chance
            if (improves) improvedYouth += prospect.name
            if (improves) {
                val nextRating = (prospect.rating + 1).coerceAtMost(prospect.potential)
                prospect.copy(rating = nextRating, morale = (prospect.morale + 1).coerceAtMost(100),
                    marketValue = (nextRating * nextRating * 900L).coerceAtLeast(75_000L))
            } else prospect
        }
        val allImprovements = improvedPlayers + improvedYouth
        val report = allImprovements.take(3).joinToString(", ").takeIf { allImprovements.isNotEmpty() }
            ?.let { "Treino semanal: evolução de ${allImprovements.size} atleta(s) — $it." }
        return state.copy(
            players = revised,
            youth = revisedYouth,
            managerInbox = if (report != null) (listOf(report) + state.managerInbox).take(30) else state.managerInbox
        )
    }
}
