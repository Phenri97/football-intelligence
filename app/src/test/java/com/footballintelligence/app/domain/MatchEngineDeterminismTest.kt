package com.footballintelligence.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
    fun batchDisciplineAndInjuriesAreProjectedFromSharedTypedEvents() {
        val initial = AlphaGameState.initial().startNewCareer(CareerSeasonEngine.clubs.first(), "Teste")
        val outcomes = (1..24).map { seed ->
            MatchEngine.play(
                initial,
                MatchEngine.MatchContext(
                    opponent = "Rival Teste",
                    opponentStrength = 64.0,
                    refereeStrictness = 0.8,
                    seed = seed
                )
            )
        }
        val updatedStates = outcomes.map { it.first }

        assertTrue(updatedStates.any { state ->
            state.players.any { it.yellowCardsSeason > 0 }
        })
        assertTrue(updatedStates.any { state ->
            state.players.any { it.redCardsSeason > 0 }
        })
        assertTrue(updatedStates.any { state ->
            state.players.any { it.injuryDays > 0 }
        })
        outcomes.forEach { (_, report) ->
            assertTrue(report.contains("Amarelos:"))
            assertTrue(report.contains("Vermelhos:"))
            assertTrue(report.contains("Escanteios:"))
            assertTrue(report.contains("Finalizações:"))
            assertTrue(report.contains("No alvo:"))
            assertTrue(report.contains("Finalizações:"))
            assertTrue(report.contains("No alvo:"))
        }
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
