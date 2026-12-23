package com.footballintelligence.app.domain

import kotlin.random.Random

/**
 * Career adapter for the 2027 CBF cup. The official entry phases and tie rules are
 * supplied by BrazilCup2027Engine; pairings and match scores remain game simulations.
 */
object BrazilCupCareerEngine {
    const val competitionId = "brazil_cup_2027"

    fun create(userClub: String, seed: Int = 2027): List<CareerFixture> {
        val fixtures = mutableListOf<CareerFixture>()
        val firstPhase = createPhase(1, phaseOnePairings(seed), seed)
        fixtures += firstPhase
        simulateRivals(fixtures, userClub, seed)
        return advanceUntilUserCanPlay(fixtures, userClub, seed)
    }

    /** Call after a managed-club fixture is recorded. It resolves ties and unlocks the next phase. */
    fun afterResult(state: AlphaGameState, phase: Int, seed: Int = 2027): AlphaGameState {
        val fixtures = state.careerFixtures.toMutableList()
        resolveCompletedTies(fixtures, phase)
        var currentPhase = phase
        while (currentPhase < 9 && phaseComplete(fixtures, currentPhase)) {
            currentPhase += 1
            fixtures += createNextPhase(fixtures, currentPhase, seed)
            simulateRivals(fixtures, state.clubName, seed + currentPhase * 97)
            if (!fixtures.any { it.competitionId == competitionId && it.round == currentPhase &&
                    (it.home == state.clubName || it.away == state.clubName) && !it.played }) {
                // The club was eliminated earlier or enters in a later phase; finish unrelated ties automatically.
                while (currentPhase < 9 && phaseComplete(fixtures, currentPhase)) {
                    currentPhase += 1
                    fixtures += createNextPhase(fixtures, currentPhase, seed)
                    simulateRivals(fixtures, state.clubName, seed + currentPhase * 97)
                }
            } else break
        }
        val resetYellowCards = phase in setOf(4, 7) && phaseComplete(fixtures, phase)
        val updatedPlayers = if (resetYellowCards) state.players.map { player ->
            player.copy(brazilCupYellowCards = 0)
        } else state.players
        return state.copy(careerFixtures = fixtures, players = updatedPlayers)
    }

    private fun advanceUntilUserCanPlay(
        fixtures: MutableList<CareerFixture>,
        userClub: String,
        seed: Int
    ): List<CareerFixture> {
        var phase = 1
        while (phase < 9 && phaseComplete(fixtures, phase)) {
            phase += 1
            fixtures += createNextPhase(fixtures, phase, seed)
            simulateRivals(fixtures, userClub, seed + phase * 97)
            if (fixtures.any { it.competitionId == competitionId && it.round == phase &&
                    (it.home == userClub || it.away == userClub) && !it.played }) break
        }
        return fixtures
    }

    private fun phaseOnePairings(seed: Int): List<BrazilCupPairing> {
        val entrants = CopaDoBrasil2027.entries.filter { it.entryPhase == 1 }
            .map { BrazilCupEntrant(it.club, it.state, it.entryPhase) }
        return BrazilCup2027Engine.drawAvoidingSameState(entrants, seed)
    }

    private fun createNextPhase(fixtures: List<CareerFixture>, phase: Int, seed: Int): List<CareerFixture> {
        val previousWinners = winners(fixtures, phase - 1)
            .map { club -> CopaDoBrasil2027.entries.firstOrNull { it.club == club }
                ?.let { BrazilCupEntrant(it.club, it.state, it.entryPhase) }
                ?: BrazilCupEntrant(club, "XX") }
        val direct = CopaDoBrasil2027.entries.filter { it.entryPhase == phase }
            .map { BrazilCupEntrant(it.club, it.state, it.entryPhase) }
        val pairings = when (phase) {
            2 -> BrazilCup2027Engine.drawAvoidingSameState(previousWinners + direct, seed + phase)
            3 -> BrazilCup2027Engine.drawPhaseThree(direct, previousWinners, seed + phase)
            4 -> BrazilCup2027Engine.drawOpen(previousWinners, seed + phase)
            5 -> BrazilCup2027Engine.drawPhaseFive(previousWinners + direct, seed + phase)
            in 6..9 -> BrazilCup2027Engine.drawOpen(previousWinners, seed + phase)
            else -> emptyList()
        }
        return createPhase(phase, pairings, seed)
    }

    private fun createPhase(phase: Int, pairings: List<BrazilCupPairing>, seed: Int): List<CareerFixture> {
        val legs = BrazilCup2027Engine.legsPerTie(phase)
        return buildList {
            pairings.forEachIndexed { index, pairing ->
                val tieId = "CBR27-P$phase-T$index"
                add(CareerFixture(competitionId, phase, phase * 3, pairing.home, pairing.away,
                    tieId = tieId, leg = 1, neutralVenue = phase == 9))
                if (legs == 2) add(CareerFixture(competitionId, phase, phase * 3 + 1,
                    pairing.away, pairing.home, tieId = tieId, leg = 2, neutralVenue = phase == 9))
            }
        }
    }

    private fun simulateRivals(fixtures: MutableList<CareerFixture>, userClub: String, seed: Int) {
        val phase = fixtures.filter { it.competitionId == competitionId }.maxOfOrNull { it.round } ?: return
        val phaseFixtures = fixtures.filter { it.competitionId == competitionId && it.round == phase }
        phaseFixtures.groupBy { it.tieId }.forEach { (tieId, tieFixtures) ->
            if (tieFixtures.any { it.home == userClub || it.away == userClub }) return@forEach
            if (tieFixtures.all { it.played }) return@forEach
            val random = Random(seed + tieId.hashCode())
            val results = tieFixtures.map { fixture ->
                val homeStrength = CareerSeasonEngine.opponentStrength(fixture.home)
                val awayStrength = CareerSeasonEngine.opponentStrength(fixture.away)
                val homeGoals = random.nextInt(0, 4) + if (homeStrength > awayStrength + 8) 1 else 0
                val awayGoals = random.nextInt(0, 4) + if (awayStrength > homeStrength + 8) 1 else 0
                BrazilCupLegResult(fixture.home, fixture.away, homeGoals.coerceAtMost(5), awayGoals.coerceAtMost(5))
            }
            val penaltyWinner = tieFixtures.firstOrNull()?.let { listOf(it.home, it.away).shuffled(random).first() }
            val winner = BrazilCup2027Engine.resolveTie(phase, results, penaltyWinner)
            tieFixtures.forEach { fixture ->
                val index = fixtures.indexOfFirst { it.tieId == fixture.tieId && it.leg == fixture.leg }
                if (index >= 0) fixtures[index] = fixture.copy(
                    played = true,
                    homeGoals = results[fixture.leg - 1].homeGoals,
                    awayGoals = results[fixture.leg - 1].awayGoals,
                    winnerOnPenalties = if (results[fixture.leg - 1].homeGoals == results[fixture.leg - 1].awayGoals &&
                        BrazilCup2027Engine.legsPerTie(phase) == 1) winner else null,
                    tieWinner = winner
                )
            }
        }
    }

    private fun resolveCompletedTies(fixtures: MutableList<CareerFixture>, phase: Int) {
        fixtures.filter { it.competitionId == competitionId && it.round == phase }
            .groupBy { it.tieId }.forEach { (tieId, tieFixtures) ->
                if (tieFixtures.any { !it.played } || tieFixtures.any { it.tieWinner != null }) return@forEach
                val results = tieFixtures.sortedBy { it.leg }.map {
                    BrazilCupLegResult(it.home, it.away, it.homeGoals ?: 0, it.awayGoals ?: 0)
                }
                val penaltyWinner = tieFixtures.firstNotNullOfOrNull { it.winnerOnPenalties }
                val winner = BrazilCup2027Engine.resolveTie(phase, results, penaltyWinner)
                fixtures.indices.filter { fixtures[it].tieId == tieId }.forEach { index ->
                    fixtures[index] = fixtures[index].copy(tieWinner = winner)
                }
            }
    }

    private fun phaseComplete(fixtures: List<CareerFixture>, phase: Int): Boolean {
        val ties = fixtures.filter { it.competitionId == competitionId && it.round == phase }
        return ties.isNotEmpty() && ties.groupBy { it.tieId }.values.all { tie ->
            tie.all { it.played } && tie.any { it.tieWinner != null }
        }
    }

    private fun winners(fixtures: List<CareerFixture>, phase: Int): List<String> =
        fixtures.filter { it.competitionId == competitionId && it.round == phase }
            .groupBy { it.tieId }.values.mapNotNull { tie -> tie.firstNotNullOfOrNull { it.tieWinner } }
}
