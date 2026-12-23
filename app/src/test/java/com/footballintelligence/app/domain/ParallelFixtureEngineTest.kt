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
