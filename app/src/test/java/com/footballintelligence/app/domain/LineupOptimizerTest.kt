package com.footballintelligence.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LineupOptimizerTest {
    private fun career() = AlphaGameState.initial().startNewCareer(CareerSeasonEngine.clubs.first(), "Treinador")

    @Test
    fun formationShapeAggregatesSplitMidfieldInFourTwoThreeOne() {
        val shape = LineupOptimizer.shapeFor("4-2-3-1")
        assertEquals(1, shape?.goalkeepers)
        assertEquals(4, shape?.defenders)
        assertEquals(5, shape?.midfielders)
        assertEquals(1, shape?.forwards)
    }

    @Test
    fun manualLineupIsOrderedByNaturalPositionBeforeTacticalSlotEditing() {
        val state = career()
        val chosen = state.players.filter { it.position in listOf("ATA", "ZAG", "GOL", "MEI") }.take(4).map { it.name }
        val updated = state.setStartingLineup(chosen).first
        val groups = updated.startingLineup.map { name ->
            PlayerPositionClassifier.group(updated.players.first { it.name == name }.position)
        }
        val order = groups.map {
            when (it) {
                PlayerPositionClassifier.GOALKEEPER -> 0
                PlayerPositionClassifier.DEFENDER -> 1
                PlayerPositionClassifier.MIDFIELDER -> 2
                else -> 3
            }
        }
        assertEquals(order.sorted(), order)
    }

    @Test
    fun supportedFormationsAlwaysAccountForElevenSlots() {
        listOf("4-3-3", "4-4-2", "4-2-3-1", "3-5-2", "5-3-2").forEach { formation ->
            val shape = LineupOptimizer.shapeFor(formation)
            assertEquals(11, shape!!.goalkeepers + shape.defenders + shape.midfielders + shape.forwards)
        }
    }

    @Test
    fun fourThreeThreeAutoLineupRespectsGoalkeeperAndThreeLines() {
        val state = career()
        val lineup = LineupOptimizer.bestStartingEleven(state)
        val selected = state.players.filter { it.name in lineup }

        assertEquals(11, lineup.size)
        assertEquals(1, selected.count { it.position == "GOL" })
        assertEquals(4, selected.count { it.position in listOf("ZAG", "LE", "LD") })
        assertEquals(3, selected.count { it.position in listOf("VOL", "MC", "MEI") })
        assertEquals(3, selected.count { it.position in listOf("PE", "PD", "ATA") })
        assertEquals(100, ReactiveMatchEngine.formationFitScore(state.copy(startingLineup = lineup)))
    }

    @Test
    fun fourTwoThreeOneUsesFiveMidfieldersAndOneForward() {
        val state = career().copy(formation = "4-2-3-1")
        val lineup = LineupOptimizer.bestStartingEleven(state)
        val selected = state.players.filter { it.name in lineup }

        assertEquals(4, selected.count { it.position in listOf("ZAG", "LE", "LD") })
        assertEquals(5, selected.count { it.position in listOf("VOL", "MC", "MEI") })
        assertEquals(1, selected.count { it.position in listOf("PE", "PD", "ATA") })
    }

    @Test
    fun optimizerUsesSharedPositionClassifierForEnglishSquadData() {
        val base = career()
        val positions = listOf("GK", "CB", "CB", "LWB", "RWB", "CDM", "CM", "CAM", "LW", "RW", "CF")
        val players = base.players.take(11).mapIndexed { index, player ->
            player.copy(position = positions[index])
        }
        val prepared = base.copy(players = players, startingLineup = emptyList(), formation = "4-3-3")

        val lineup = LineupOptimizer.bestStartingEleven(prepared)
        val selected = players.filter { it.name in lineup }

        assertEquals(11, lineup.size)
        assertEquals(1, selected.count { PlayerPositionClassifier.group(it.position) == PlayerPositionClassifier.GOALKEEPER })
        assertEquals(4, selected.count { PlayerPositionClassifier.group(it.position) == PlayerPositionClassifier.DEFENDER })
        assertEquals(3, selected.count { PlayerPositionClassifier.group(it.position) == PlayerPositionClassifier.MIDFIELDER })
        assertEquals(3, selected.count { PlayerPositionClassifier.group(it.position) == PlayerPositionClassifier.ATTACKER })
    }

    @Test
    fun optimizerNeverSelectsInjuredSuspendedOrUnfitPlayers() {
        val state = career()
        val blocked = state.players.take(3).mapIndexed { index, player ->
            when (index) {
                0 -> player.copy(injuryDays = 5)
                1 -> player.copy(suspensionMatches = 1)
                else -> player.copy(fitness = 39)
            }
        }
        val prepared = state.copy(players = blocked + state.players.drop(3))
        val lineup = LineupOptimizer.bestStartingEleven(prepared)

        assertEquals(11, lineup.size)
        assertFalse(lineup.any { name -> blocked.any { it.name == name } })
        assertTrue(lineup.distinct().size == lineup.size)
    }

    @Test
    fun optimizerFallsBackToQualityForUnknownFormation() {
        val state = career().copy(formation = "unknown")
        val lineup = LineupOptimizer.bestStartingEleven(state)
        val expected = state.players.filter { it.fitness >= 40 && it.injuryDays <= 0 && it.suspensionMatches <= 0 }
            .sortedByDescending { it.rating * (0.72 + it.fitness / 360.0) * (0.92 + it.morale / 800.0) }
            .take(11).map { it.name }
        assertEquals(expected, lineup)
    }

    @Test
    fun emptyLineupNormalizationUsesTheFormationAwareOptimizer() {
        val state = career().copy(startingLineup = emptyList())
        val normalized = state.normalizeLineup()
        assertEquals(11, normalized.startingLineup.size)
        assertEquals(100, ReactiveMatchEngine.formationFitScore(normalized))
    }

    @Test
    fun lineupNormalizationRemovesPlayersBelowFortyFitnessAndRefillsTheShape() {
        val state = career()
        val tired = state.players.first().copy(fitness = 39)
        val prepared = state.copy(
            players = listOf(tired) + state.players.drop(1),
            startingLineup = state.players.take(11).map { it.name }
        )
        val normalized = prepared.normalizeLineup()
        assertFalse(normalized.startingLineup.contains(tired.name))
        assertEquals(11, normalized.startingLineup.size)
        assertTrue(normalized.startingLineup.all { name ->
            normalized.players.any { it.name == name && it.fitness >= 40 && it.injuryDays <= 0 && it.suspensionMatches <= 0 }
        })
    }

    @Test
    fun manualLineupCannotSelectAnInjuredSuspendedOrUnfitPlayer() {
        val state = career()
        val blocked = state.players.take(3).mapIndexed { index, player ->
            when (index) {
                0 -> player.copy(fitness = 39)
                1 -> player.copy(injuryDays = 5)
                else -> player.copy(suspensionMatches = 1)
            }
        }
        val prepared = state.copy(players = blocked + state.players.drop(3))
        val result = prepared.setStartingLineup(blocked.map { it.name } + prepared.players.drop(3).take(8).map { it.name })
        assertFalse(result.first.startingLineup.any { name -> blocked.any { it.name == name } })
    }

    @Test
    fun normalizingPartialManualLineupPreservesChoicesAndFillsTheChosenFormation() {
        val state = career()
        val preferred = listOf(
            state.players.first { it.position == "GOL" },
            state.players.filter { it.position in listOf("ZAG", "LE", "LD") }.take(2).first(),
            state.players.filter { it.position in listOf("ZAG", "LE", "LD") }.take(2).last(),
            state.players.first { it.position in listOf("VOL", "MC", "MEI") },
            state.players.first { it.position in listOf("PE", "PD", "ATA") }
        )
        val prepared = state.copy(startingLineup = preferred.map { it.name })
        val normalized = prepared.normalizeLineup()
        val selected = normalized.players.filter { it.name in normalized.startingLineup }

        assertTrue(preferred.all { it.name in normalized.startingLineup })
        assertEquals(11, normalized.startingLineup.size)
        assertEquals(1, selected.count { it.position == "GOL" })
        assertEquals(4, selected.count { it.position in listOf("ZAG", "LE", "LD") })
        assertEquals(3, selected.count { it.position in listOf("VOL", "MC", "MEI") })
        assertEquals(3, selected.count { it.position in listOf("PE", "PD", "ATA") })
    }
}
