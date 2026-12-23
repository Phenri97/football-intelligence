package com.footballintelligence.app.domain

data class BrazilCupLegResult(
    val home: String,
    val away: String,
    val homeGoals: Int,
    val awayGoals: Int
)

/** Official 2027 Copa do Brasil phase structure and tie-resolution rules from the CBF REC. */
object BrazilCup2027Engine {
    const val source = "CBF REC Copa do Brasil 2027, dated 2026-12-10"

    val entrantsByPhase = linkedMapOf(1 to 40, 2 to 60, 3 to 8, 5 to 20)
    val tiesByPhase = linkedMapOf(
        1 to 20, 2 to 40, 3 to 24, 4 to 12, 5 to 16,
        6 to 8, 7 to 4, 8 to 2, 9 to 1
    )

    fun legsPerTie(phase: Int): Int {
        require(phase in 1..9) { "Unknown Copa do Brasil phase: ${phase}" }
        return if (phase in 5..8) 2 else 1
    }

    fun scheduledMatchCount(phase: Int): Int =
        tiesByPhase.getValue(phase) * legsPerTie(phase)

    fun totalScheduledMatchCount(): Int =
        tiesByPhase.keys.sumOf(::scheduledMatchCount)

    /**
     * Returns the qualified club. For two-legged phases, points across both legs
     * decide first, aggregate goal difference second, and penalties third.
     */
    fun resolveTie(
        phase: Int,
        legs: List<BrazilCupLegResult>,
        penaltyWinner: String? = null
    ): String {
        require(phase in 1..9) { "Unknown Copa do Brasil phase: ${phase}" }
        require(legs.size == legsPerTie(phase)) {
            "Phase ${phase} requires ${legsPerTie(phase)} match(es) per tie."
        }
        val clubs = legs.flatMap { listOf(it.home, it.away) }.distinct()
        require(clubs.size == 2) { "A tie must contain exactly two distinct clubs." }

        if (legs.size == 1) {
            val leg = legs.single()
            return when {
                leg.homeGoals > leg.awayGoals -> leg.home
                leg.awayGoals > leg.homeGoals -> leg.away
                else -> requirePenaltyWinner(penaltyWinner, clubs)
            }
        }

        require(legs[0].home == legs[1].away && legs[0].away == legs[1].home) {
            "The second leg must reverse the first-leg home and away clubs."
        }
        val points = clubs.associateWith { 0 }.toMutableMap()
        val goalDifference = clubs.associateWith { 0 }.toMutableMap()
        legs.forEach { leg ->
            when {
                leg.homeGoals > leg.awayGoals -> points[leg.home] = points.getValue(leg.home) + 3
                leg.homeGoals < leg.awayGoals -> points[leg.away] = points.getValue(leg.away) + 3
                else -> {
                    points[leg.home] = points.getValue(leg.home) + 1
                    points[leg.away] = points.getValue(leg.away) + 1
                }
            }
            goalDifference[leg.home] = goalDifference.getValue(leg.home) + leg.homeGoals - leg.awayGoals
            goalDifference[leg.away] = goalDifference.getValue(leg.away) + leg.awayGoals - leg.homeGoals
        }
        val orderedPoints = points.entries.sortedByDescending { it.value }
        if (orderedPoints[0].value != orderedPoints[1].value) return orderedPoints[0].key
        val orderedGoalDifference = goalDifference.entries.sortedByDescending { it.value }
        if (orderedGoalDifference[0].value != orderedGoalDifference[1].value) return orderedGoalDifference[0].key
        return requirePenaltyWinner(penaltyWinner, clubs)
    }

    private fun requirePenaltyWinner(winner: String?, clubs: List<String>): String {
        require(winner != null && winner in clubs) {
            "A valid penalty winner is required when the tie remains level."
        }
        return winner
    }
}
