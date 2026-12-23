package com.footballintelligence.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchSimulationCoreTest {
    private val input = MatchSimulationInput(
        fixtureId = "fixture-1",
        seed = 1234L,
        homeClubId = "club-home",
        awayClubId = "club-away",
        participants = listOf(
            MatchParticipant("home-9", MatchSide.HOME, "Atacante", starter = true),
            MatchParticipant("away-4", MatchSide.AWAY, "Defensor", starter = true),
            MatchParticipant("home-18", MatchSide.HOME, "Reserva")
        ),
        rules = CompetitionMatchRules()
    )

    @Test
    fun reducerReplaysScoreAndDisciplineFromTypedLedger() {
        val events = listOf(
            MatchEvent("e1", 1, 12, MatchPeriod.FIRST_HALF, MatchEventType.GOAL, MatchSide.HOME, "home-9"),
            MatchEvent("e2", 2, 30, MatchPeriod.FIRST_HALF, MatchEventType.YELLOW_CARD, MatchSide.AWAY, "away-4"),
            MatchEvent("e3", 3, 71, MatchPeriod.SECOND_HALF, MatchEventType.SECOND_YELLOW, MatchSide.AWAY, "away-4")
        )

        val result = MatchEventReducer.replay(input, events)

        assertTrue(result is MatchEventReduction.Applied)
        val state = (result as MatchEventReduction.Applied).state
        assertEquals(1, state.homeGoals)
        assertEquals(0, state.awayGoals)
        assertEquals(2, state.yellowCards["away-4"])
        assertTrue("away-4" in state.dismissedParticipantIds)
        assertEquals(3L, state.lastSequence)
    }

    @Test
    fun duplicateEventIsIdempotent() {
        val event = MatchEvent("same-event", 1, 8, MatchPeriod.FIRST_HALF, MatchEventType.GOAL, MatchSide.HOME, "home-9")
        val first = MatchEventReducer.reduce(MatchLedgerState.initial(input), event, input) as MatchEventReduction.Applied
        val duplicate = MatchEventReducer.reduce(first.state, event, input)

        assertTrue(duplicate is MatchEventReduction.Duplicate)
        assertEquals(1, (duplicate as MatchEventReduction.Duplicate).state.homeGoals)
    }

    @Test
    fun outOfOrderSequenceIsRejectedWithoutChangingState() {
        val event = MatchEvent("e2", 2, 8, MatchPeriod.FIRST_HALF, MatchEventType.GOAL, MatchSide.HOME, "home-9")
        val result = MatchEventReducer.reduce(MatchLedgerState.initial(input), event, input)

        assertTrue(result is MatchEventReduction.Rejected)
        assertEquals(MatchLedgerState.initial(input), (result as MatchEventReduction.Rejected).state)
    }

    @Test
    fun participantCannotProduceEventForOppositeSide() {
        val event = MatchEvent("e1", 1, 8, MatchPeriod.FIRST_HALF, MatchEventType.YELLOW_CARD, MatchSide.HOME, "away-4")
        val result = MatchEventReducer.reduce(MatchLedgerState(), event, input)

        assertTrue(result is MatchEventReduction.Rejected)
        assertEquals(0L, (result as MatchEventReduction.Rejected).state.lastSequence)
    }

    @Test
    fun substitutionRemovesOutgoingParticipantFromFutureActions() {
        val substitution = MatchEvent(
            "e1", 1, 60, MatchPeriod.SECOND_HALF, MatchEventType.SUBSTITUTION,
            MatchSide.HOME, participantId = "home-18", relatedParticipantId = "home-9"
        )
        val applied = MatchEventReducer.reduce(MatchLedgerState.initial(input), substitution, input) as MatchEventReduction.Applied
        val laterGoal = MatchEvent(
            "e2", 2, 65, MatchPeriod.SECOND_HALF, MatchEventType.GOAL,
            MatchSide.HOME, participantId = "home-9"
        )
        val rejected = MatchEventReducer.reduce(applied.state, laterGoal, input)

        assertTrue(rejected is MatchEventReduction.Rejected)
        assertTrue("home-9" in applied.state.substitutedOutParticipantIds)
        assertTrue("home-18" in applied.state.activeParticipantIds)
    }
}
