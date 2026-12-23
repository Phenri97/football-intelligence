package com.footballintelligence.app.domain

import java.text.Normalizer
import java.util.Locale
import kotlin.random.Random

data class BrazilCupEntrant(val club: String, val state: String, val entryPhase: Int = 0)
data class BrazilCupPairing(val home: String, val away: String)

data class BrazilCupLegResult(
    val home: String,
    val away: String,
    val homeGoals: Int,
    val awayGoals: Int
)

/** Official 2027 Copa do Brasil phase structure and tie-resolution rules from the CBF REC. */
object BrazilCup2027Engine {
    const val source = "CBF REC Copa do Brasil 2027, dated 2026-12-10"
    const val rankingSource = "CBF RNC 2027 Masculino, published 2026-12-07"
    const val yellowCardsForSuspension = 3

    // RNC ranks 1–33 are enough to identify the top 16 seeds among the 32 phase-5 entrants.
    private val rncRankByClub = mapOf(
        "flamengo" to 1, "palmeiras" to 2, "corinthians" to 3, "atleticomg" to 4,
        "vascodagama" to 5, "fluminense" to 6, "cruzeiro" to 7, "bahia" to 8,
        "athleticopr" to 9, "saopaulo" to 10, "botafogo" to 11, "gremio" to 12,
        "internacional" to 13, "santos" to 14, "redbullbragantino" to 15, "fortaleza" to 16,
        "vitoria" to 17, "juventude" to 18, "mirassol" to 19, "coritiba" to 20,
        "atleticogo" to 21, "ceara" to 22, "goias" to 23, "crb" to 24,
        "chapecoense" to 25, "remo" to 26, "sport" to 27, "americamg" to 28,
        "cuiaba" to 29, "novorizontino" to 30, "criciuma" to 31, "operariopr" to 32,
        "vilanova" to 33
    )

    fun rncRank(club: String): Int? = rncRankByClub[normalizeClub(club)]

    fun phase5SeededClubs(entrants: List<BrazilCupEntrant>): List<String> {
        require(entrants.size == 32) { "Phase 5 requires 32 entrants." }
        return entrants.sortedWith(
            compareBy<BrazilCupEntrant> { rncRank(it.club) ?: Int.MAX_VALUE }
                .thenBy { normalizeClub(it.club) }
        ).take(16).map { it.club }
    }

    /** Pair top-16 RNC seeds against the other 16; the actual draw pairing remains simulated. */
    fun drawPhaseFive(entrants: List<BrazilCupEntrant>, seed: Int): List<BrazilCupPairing> {
        require(entrants.size == 32) { "Phase 5 requires 32 entrants." }
        val seededNames = phase5SeededClubs(entrants).toSet()
        val seeded = entrants.filter { it.club in seededNames }
            .sortedWith(compareBy<BrazilCupEntrant> { rncRank(it.club) ?: Int.MAX_VALUE }.thenBy { it.club })
        val unseeded = entrants.filterNot { it.club in seededNames }.shuffled(Random(seed))
        return seeded.zip(unseeded).map { (home, away) -> BrazilCupPairing(home.club, away.club) }
    }

    /** Phase 3: each of the eight direct entrants faces a phase-2 winner, never another direct entrant. */
    fun drawPhaseThree(
        directEntrants: List<BrazilCupEntrant>,
        phaseTwoWinners: List<BrazilCupEntrant>,
        seed: Int
    ): List<BrazilCupPairing> {
        require(directEntrants.size == 8 && phaseTwoWinners.size == 40) {
            "Phase 3 requires eight direct entrants and forty phase-2 winners."
        }
        val shuffledDirect = directEntrants.shuffled(Random(seed))
        val shuffledWinners = phaseTwoWinners.shuffled(Random(seed + 1))
        val protectedPairs = shuffledDirect.zip(shuffledWinners.take(8))
            .map { (direct, winner) -> BrazilCupPairing(direct.club, winner.club) }
        return protectedPairs + drawOpen(shuffledWinners.drop(8), seed + 2)
    }

    /** Phase 1 and 2 avoid same-state pairings whenever another-state opponent is available. */
    fun drawAvoidingSameState(entrants: List<BrazilCupEntrant>, seed: Int): List<BrazilCupPairing> {
        require(entrants.size % 2 == 0) { "An even number of entrants is required." }
        val remaining = entrants.shuffled(Random(seed)).toMutableList()
        val pairings = mutableListOf<BrazilCupPairing>()
        while (remaining.isNotEmpty()) {
            val first = remaining.removeAt(0)
            val differentState = remaining.indexOfFirst { it.state != first.state }
            val second = remaining.removeAt(if (differentState >= 0) differentState else 0)
            pairings += BrazilCupPairing(first.club, second.club)
        }
        return pairings
    }

    fun drawOpen(entrants: List<BrazilCupEntrant>, seed: Int): List<BrazilCupPairing> {
        require(entrants.size % 2 == 0) { "An even number of entrants is required." }
        return entrants.shuffled(Random(seed)).chunked(2).map { pair ->
            BrazilCupPairing(pair[0].club, pair[1].club)
        }
    }

    private fun normalizeClub(name: String): String =
        Normalizer.normalize(name.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace(Regex("[^a-z0-9]"), "")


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
