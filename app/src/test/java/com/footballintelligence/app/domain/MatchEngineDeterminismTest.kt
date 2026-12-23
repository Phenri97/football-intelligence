package com.footballintelligence.app.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class MatchEngineDeterminismTest {
    private fun state(): AlphaGameState {
        val positions = listOf("GOL", "ZAG", "ZAG", "LE", "LD", "VOL", "MC", "MEI", "PE", "PD", "ATA")
        val players = positions.mapIndexed { index, position ->
            Player(
                name = "Atleta ${index + 1}",
                position = position,
                rating = 60 + index,
                age = 22 + index % 8
            )
        }
        return AlphaGameState(
            clubName = "Clube Teste",
            cash = 5_000_000L,
            points = 0,
            played = 0,
            wins = 0,
            draws = 0,
            losses = 0,
            goalsFor = 0,
            goalsAgainst = 0,
            morale = 65,
            players = players,
            youth = emptyList(),
            startingLineup = players.map { it.name }
        )
    }

    @Test
    fun batchSimulationIsReproducibleForTheSameSeedAndInputs() {
        val initial = state()
        val context = MatchEngine.MatchContext(
            opponent = "Rival Teste",
            opponentStrength = 64.0,
            home = true,
            seed = 918273
        )

        val first = MatchEngine.play(initial, context)
        val second = MatchEngine.play(initial, context)

        assertEquals(first.first, second.first)
        assertEquals(first.second, second.second)
    }

    @Test
    fun differentExplicitSeedsCanProduceDifferentMatchOutputs() {
        val initial = state()
        val first = MatchEngine.play(initial, MatchEngine.MatchContext(seed = 101))
        val second = MatchEngine.play(initial, MatchEngine.MatchContext(seed = 202))

        // The complete result includes randomized match events and player condition changes.
        // If the particular score is equal, the report/state still provides the comparison.
        assertEquals(false, first.first == second.first && first.second == second.second)
    }
}
