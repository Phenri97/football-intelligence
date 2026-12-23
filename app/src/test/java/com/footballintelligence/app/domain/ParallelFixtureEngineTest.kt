package com.footballintelligence.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ParallelFixtureEngineTest {
    private val fixture = CareerFixture(
        competitionId = "league",
        round = 1,
        matchDay = 1,
        home = "Home FC",
        away = "Away FC"
    )

    @Test
    fun parallelFixtureUsesTheSharedTypedEventLedger() {
        val started = ParallelFixtureEngine.start(fixture, AlphaGameState.initial())
        val advanced = ParallelFixtureEngine.advance(started)

        assertNotNull(advanced.ledgerState)
        assertEquals(advanced.homeGoals, advanced.ledgerState?.homeGoals)
        assertEquals(advanced.awayGoals, advanced.ledgerState?.awayGoals)
        assertEquals(1, advanced.ledgerState?.lastMinute)
        assertEquals(started.seed, advanced.seed)
        assertTrue(advanced.typedEvents.all { it.eventId.startsWith("league:1:1:Home FC:Away FC:") })
    }

    @Test
    fun parallelFixturesGenerateTypedCardsDismissalsAndInjuries() {
        val base = AlphaGameState.initial()
        val outcomes = (1..40).map { seed ->
            var match = ParallelFixtureEngine.start(fixture, base).copy(seed = seed)
            repeat(100) {
                if (!match.finished) match = ParallelFixtureEngine.advance(match)
            }
            match
        }
        val events = outcomes.flatMap { it.typedEvents }

        assertTrue(events.any { it.type == MatchEventType.YELLOW_CARD })
        assertTrue(events.any { it.type == MatchEventType.RED_CARD })
        assertTrue(events.any { it.type == MatchEventType.INJURY })
        assertTrue(events.any { it.type == MatchEventType.PENALTY_SCORED || it.type == MatchEventType.PENALTY_MISSED })
        assertTrue(events.any { it.type == MatchEventType.CORNER })
        assertTrue(events.any { it.type == MatchEventType.FOUL })
        assertTrue(events.any { it.type == MatchEventType.SHOT })
        assertTrue(events.any { it.type == MatchEventType.SHOT_ON_TARGET })
        outcomes.forEach { match ->
            val ledger = match.ledgerState!!
            assertEquals(match.homeGoals, ledger.homeGoals)
            assertEquals(match.awayGoals, ledger.awayGoals)
            assertEquals(match.typedEvents.size.toLong(), ledger.lastSequence)
        }
    }

    @Test
    fun sameParallelFixtureSeedReplaysIdentically() {
        val started = ParallelFixtureEngine.start(fixture, AlphaGameState.initial())
        var first = started
        var second = started

        repeat(100) {
            if (!first.finished) first = ParallelFixtureEngine.advance(first)
            if (!second.finished) second = ParallelFixtureEngine.advance(second)
        }

        assertEquals(first, second)
        assertTrue(first.finished)
    }
}
