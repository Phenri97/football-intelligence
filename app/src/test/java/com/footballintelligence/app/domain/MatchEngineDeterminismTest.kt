package com.footballintelligence.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class MatchEngineDeterminismTest {
    @Test
    fun batchSimulationIsReproducibleForTheSameSeedAndInputs() {
        val initial = AlphaGameState.initial().startNewCareer(CareerSeasonEngine.clubs.first(), "Teste")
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
    fun batchSimulationUsesDeterministicFallbackSeedWhenNoSeedIsProvided() {
        val initial = AlphaGameState.initial().startNewCareer(CareerSeasonEngine.clubs.first(), "Teste")
        val context = MatchEngine.MatchContext(opponent = "Rival Teste", opponentStrength = 64.0)

        val first = MatchEngine.play(initial, context)
        val second = MatchEngine.play(initial, context)

        assertEquals(first.first, second.first)
        assertEquals(first.second, second.second)
    }
}
