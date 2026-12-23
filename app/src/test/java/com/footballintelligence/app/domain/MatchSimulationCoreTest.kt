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
    fun seededGeneratorProducesTheSameEventForTheSameFixtureTick() {
        val profile = MatchEventGenerationProfile(homeGoalProbability = 1.0)

        val first = SeededMatchEventGenerator.generate(
            input, MatchLedgerState.initial(input), 12, MatchPeriod.FIRST_HALF, profile
        )
        val replay = SeededMatchEventGenerator.generate(
            input, MatchLedgerState.initial(input), 12, MatchPeriod.FIRST_HALF, profile
        )

        assertEquals(first, replay)
        assertEquals("fixture-1:1", first?.eventId)
        assertEquals(MatchEventType.GOAL, first?.type)
        assertEquals(MatchSide.HOME, first?.side)
        assertEquals("home-9", first?.participantId)
    }

    @Test
    fun generatedTypedEventCanBeAppliedByTheSharedReducer() {
        val profile = MatchEventGenerationProfile(awayGoalProbability = 1.0)
        val event = SeededMatchEventGenerator.generate(
            input, MatchLedgerState.initial(input), 29, MatchPeriod.FIRST_HALF, profile
        ) ?: error("A probability of one must produce an event")

        val result = MatchEventReducer.reduce(MatchLedgerState.initial(input), event, input)

        assertTrue(result is MatchEventReduction.Applied)
        assertEquals(1, (result as MatchEventReduction.Applied).state.awayGoals)
    }

    @Test
    fun generatorDoesNotEmitPlayerEventsWithoutAnEligibleActor() {
        val noActiveHome = MatchLedgerState.initial(input).copy(
            activeParticipantIds = setOf("away-4")
        )
        val event = SeededMatchEventGenerator.generate(
            input, noActiveHome, 12, MatchPeriod.FIRST_HALF,
            MatchEventGenerationProfile(homeGoalProbability = 1.0)
        )

        assertEquals(null, event)
    }

    @Test
    fun generatorRejectsImpossibleProbabilityProfiles() {
        val invalid = runCatching {
            MatchEventGenerationProfile(homeGoalProbability = 0.8, awayGoalProbability = 0.4)
        }

        assertTrue(invalid.isFailure)
    }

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
    fun participantEventWithoutSideIsRejected() {
        val event = MatchEvent(
            "yellow-without-side", 1, 35, MatchPeriod.FIRST_HALF,
            MatchEventType.YELLOW_CARD, participantId = "away-4"
        )
        val result = MatchEventReducer.reduce(MatchLedgerState.initial(input), event, input)

        assertTrue(result is MatchEventReduction.Rejected)
        assertEquals(0L, (result as MatchEventReduction.Rejected).state.lastSequence)
    }

    @Test
    fun missedPenaltyWithoutKickerIsRejected() {
        val event = MatchEvent(
            "missed-penalty-without-kicker", 1, 54, MatchPeriod.SECOND_HALF,
            MatchEventType.PENALTY_MISSED, MatchSide.AWAY
        )
        val result = MatchEventReducer.reduce(MatchLedgerState.initial(input), event, input)

        assertTrue(result is MatchEventReduction.Rejected)
        assertEquals(0L, (result as MatchEventReduction.Rejected).state.lastSequence)
    }

    @Test
    fun secondYellowWithoutFirstCautionIsRejected() {
        val event = MatchEvent(
            "second-yellow", 1, 35, MatchPeriod.FIRST_HALF,
            MatchEventType.SECOND_YELLOW, MatchSide.AWAY, "away-4"
        )
        val result = MatchEventReducer.reduce(MatchLedgerState.initial(input), event, input)

        assertTrue(result is MatchEventReduction.Rejected)
        assertEquals(0L, (result as MatchEventReduction.Rejected).state.lastSequence)
        assertTrue("away-4" !in result.state.dismissedParticipantIds)
    }

    @Test
    fun twoOrdinaryYellowEventsDismissTheParticipant() {
        val first = MatchEvent(
            "yellow-1", 1, 20, MatchPeriod.FIRST_HALF,
            MatchEventType.YELLOW_CARD, MatchSide.AWAY, "away-4"
        )
        val second = MatchEvent(
            "yellow-2", 2, 68, MatchPeriod.SECOND_HALF,
            MatchEventType.YELLOW_CARD, MatchSide.AWAY, "away-4"
        )
        val afterFirst = MatchEventReducer.reduce(MatchLedgerState.initial(input), first, input)
            as MatchEventReduction.Applied
        val afterSecond = MatchEventReducer.reduce(afterFirst.state, second, input)
            as MatchEventReduction.Applied

        assertEquals(2, afterSecond.state.yellowCards["away-4"])
        assertTrue("away-4" in afterSecond.state.dismissedParticipantIds)
        assertTrue("away-4" !in afterSecond.state.activeParticipantIds)
    }

    @Test
    fun convertedPenaltyUpdatesTheCorrectScore() {
        val event = MatchEvent(
            "penalty-goal", 1, 54, MatchPeriod.SECOND_HALF,
            MatchEventType.PENALTY_SCORED, MatchSide.AWAY, "away-4"
        )
        val result = MatchEventReducer.reduce(MatchLedgerState.initial(input), event, input)
            as MatchEventReduction.Applied

        assertEquals(1, result.state.awayGoals)
        assertEquals(0, result.state.homeGoals)
    }

    @Test
    fun convertedPenaltyWithoutKickerIsRejected() {
        val event = MatchEvent(
            "penalty-without-kicker", 1, 54, MatchPeriod.SECOND_HALF,
            MatchEventType.PENALTY_SCORED, MatchSide.AWAY
        )
        val result = MatchEventReducer.reduce(MatchLedgerState.initial(input), event, input)

        assertTrue(result is MatchEventReduction.Rejected)
        assertEquals(0, (result as MatchEventReduction.Rejected).state.awayGoals)
    }

    @Test
    fun injuredParticipantCanBeReplacedButCannotActAgain() {
        val injury = MatchEvent(
            "injury", 1, 40, MatchPeriod.FIRST_HALF,
            MatchEventType.INJURY, MatchSide.HOME, "home-9"
        )
        val injured = MatchEventReducer.reduce(MatchLedgerState.initial(input), injury, input)
            as MatchEventReduction.Applied
        val substitution = MatchEvent(
            "sub", 2, 41, MatchPeriod.FIRST_HALF, MatchEventType.SUBSTITUTION,
            MatchSide.HOME, participantId = "home-18", relatedParticipantId = "home-9"
        )
        val replaced = MatchEventReducer.reduce(injured.state, substitution, input)
            as MatchEventReduction.Applied
        val laterAction = MatchEvent(
            "late-shot", 3, 45, MatchPeriod.FIRST_HALF, MatchEventType.SHOT,
            MatchSide.HOME, "home-9"
        )

        assertTrue("home-18" in replaced.state.activeParticipantIds)
        assertTrue(MatchEventReducer.reduce(replaced.state, laterAction, input) is MatchEventReduction.Rejected)
    }

    @Test
    fun reducerEnforcesSubstitutionCountAndWindowLimits() {
        val extendedInput = input.copy(
            participants = input.participants + MatchParticipant("home-19", MatchSide.HOME, "Reserva 2"),
            rules = CompetitionMatchRules(regulationSubstitutions = 1, regulationSubstitutionWindows = 3)
        )
        val first = MatchEvent(
            "sub-1", 1, 60, MatchPeriod.SECOND_HALF, MatchEventType.SUBSTITUTION,
            MatchSide.HOME, participantId = "home-18", relatedParticipantId = "home-9"
        )
        val second = MatchEvent(
            "sub-2", 2, 70, MatchPeriod.SECOND_HALF, MatchEventType.SUBSTITUTION,
            MatchSide.HOME, participantId = "home-19", relatedParticipantId = "home-18"
        )
        val afterFirst = MatchEventReducer.reduce(MatchLedgerState.initial(extendedInput), first, extendedInput)
            as MatchEventReduction.Applied
        val rejected = MatchEventReducer.reduce(afterFirst.state, second, extendedInput)

        assertTrue(rejected is MatchEventReduction.Rejected)
        assertEquals(1, (rejected as MatchEventReduction.Rejected).state.substitutionsUsed)
        assertEquals(setOf(60), rejected.state.substitutionWindowMinutes)
    }

    @Test
    fun reducerCountsMultipleSubstitutionsInSameMinuteAsOneWindow() {
        val extendedInput = input.copy(
            participants = input.participants + MatchParticipant("home-19", MatchSide.HOME, "Reserva 2"),
            rules = CompetitionMatchRules(regulationSubstitutions = 2, regulationSubstitutionWindows = 1)
        )
        val first = MatchEvent(
            "sub-1", 1, 60, MatchPeriod.SECOND_HALF, MatchEventType.SUBSTITUTION,
            MatchSide.HOME, participantId = "home-18", relatedParticipantId = "home-9"
        )
        val second = MatchEvent(
            "sub-2", 2, 60, MatchPeriod.SECOND_HALF, MatchEventType.SUBSTITUTION,
            MatchSide.HOME, participantId = "home-19", relatedParticipantId = "home-18"
        )
        val afterFirst = MatchEventReducer.reduce(MatchLedgerState.initial(extendedInput), first, extendedInput)
            as MatchEventReduction.Applied
        val afterSecond = MatchEventReducer.reduce(afterFirst.state, second, extendedInput)

        assertTrue(afterSecond is MatchEventReduction.Applied)
        assertEquals(2, (afterSecond as MatchEventReduction.Applied).state.substitutionsUsed)
        assertEquals(setOf(60), afterSecond.state.substitutionWindowMinutes)
    }

    @Test
    fun extraTimeAddsOnlyTheConfiguredSubstitutionAndWindowAllowance() {
        val extendedInput = input.copy(
            participants = input.participants + MatchParticipant("home-19", MatchSide.HOME, "Reserva 2"),
            rules = CompetitionMatchRules(
                regulationSubstitutions = 1,
                regulationSubstitutionWindows = 1,
                extraTimeAdditionalSubstitutions = 1,
                extraTimeAdditionalWindows = 1
            )
        )
        val regulation = MatchEvent(
            "reg-sub", 1, 60, MatchPeriod.SECOND_HALF, MatchEventType.SUBSTITUTION,
            MatchSide.HOME, participantId = "home-18", relatedParticipantId = "home-9"
        )
        val extraTime = MatchEvent(
            "et-sub", 2, 100, MatchPeriod.EXTRA_TIME_FIRST_HALF, MatchEventType.SUBSTITUTION,
            MatchSide.HOME, participantId = "home-19", relatedParticipantId = "home-18"
        )
        val afterRegulation = MatchEventReducer.reduce(
            MatchLedgerState.initial(extendedInput), regulation, extendedInput
        ) as MatchEventReduction.Applied
        val afterExtraTime = MatchEventReducer.reduce(afterRegulation.state, extraTime, extendedInput)

        assertTrue(afterExtraTime is MatchEventReduction.Applied)
        assertEquals(2, (afterExtraTime as MatchEventReduction.Applied).state.substitutionsUsed)
        assertEquals(setOf(60, 100), afterExtraTime.state.substitutionWindowMinutes)
    }

    @Test
    fun extraTimeBreakAllowsAdditionalChangeWithoutConsumingAWindow() {
        val extendedInput = input.copy(
            participants = input.participants + MatchParticipant("home-19", MatchSide.HOME, "Reserva 2"),
            rules = CompetitionMatchRules(
                regulationSubstitutions = 1,
                regulationSubstitutionWindows = 1,
                extraTimeAdditionalSubstitutions = 1,
                extraTimeAdditionalWindows = 1
            )
        )
        val regulation = MatchEvent(
            "reg-sub", 1, 60, MatchPeriod.SECOND_HALF, MatchEventType.SUBSTITUTION,
            MatchSide.HOME, participantId = "home-18", relatedParticipantId = "home-9"
        )
        val extraTimeBreak = MatchEvent(
            "et-break-sub", 2, 90, MatchPeriod.EXTRA_TIME_BREAK, MatchEventType.SUBSTITUTION,
            MatchSide.HOME, participantId = "home-19", relatedParticipantId = "home-18"
        )
        val afterRegulation = MatchEventReducer.reduce(
            MatchLedgerState.initial(extendedInput), regulation, extendedInput
        ) as MatchEventReduction.Applied
        val afterBreak = MatchEventReducer.reduce(afterRegulation.state, extraTimeBreak, extendedInput)

        assertTrue(afterBreak is MatchEventReduction.Applied)
        assertEquals(2, (afterBreak as MatchEventReduction.Applied).state.substitutionsUsed)
        assertEquals(setOf(60), afterBreak.state.substitutionWindowMinutes)
    }

    @Test
    fun returnSubstitutionsFollowCompetitionRule() {
        val returnInput = input.copy(
            rules = CompetitionMatchRules(regulationSubstitutions = 3, returnSubstitutionsEnabled = true)
        )
        val out = MatchEvent(
            "sub-out", 1, 60, MatchPeriod.SECOND_HALF, MatchEventType.SUBSTITUTION,
            MatchSide.HOME, participantId = "home-18", relatedParticipantId = "home-9"
        )
        val back = MatchEvent(
            "sub-back", 2, 70, MatchPeriod.SECOND_HALF, MatchEventType.SUBSTITUTION,
            MatchSide.HOME, participantId = "home-9", relatedParticipantId = "home-18"
        )
        val afterOut = MatchEventReducer.reduce(MatchLedgerState.initial(returnInput), out, returnInput)
            as MatchEventReduction.Applied
        val afterBack = MatchEventReducer.reduce(afterOut.state, back, returnInput)

        assertTrue(afterBack is MatchEventReduction.Applied)
        assertTrue("home-9" in (afterBack as MatchEventReduction.Applied).state.activeParticipantIds)
        assertTrue("home-18" in afterBack.state.substitutedOutParticipantIds)
    }

    @Test
    fun substitutionsAtHalfTimeDoNotConsumeAWindow() {
        val extendedInput = input.copy(
            rules = CompetitionMatchRules(regulationSubstitutions = 1, regulationSubstitutionWindows = 0)
        )
        val event = MatchEvent(
            "half-time-sub", 1, 45, MatchPeriod.HALF_TIME, MatchEventType.SUBSTITUTION,
            MatchSide.HOME, participantId = "home-18", relatedParticipantId = "home-9"
        )
        val result = MatchEventReducer.reduce(MatchLedgerState.initial(extendedInput), event, extendedInput)

        assertTrue(result is MatchEventReduction.Applied)
        assertTrue((result as MatchEventReduction.Applied).state.substitutionWindowMinutes.isEmpty())
    }

    @Test
    fun eventMinuteCannotMoveBackwards() {
        val first = MatchEvent(
            "later", 1, 50, MatchPeriod.SECOND_HALF, MatchEventType.GOAL, MatchSide.HOME, "home-9"
        )
        val earlier = MatchEvent(
            "earlier", 2, 49, MatchPeriod.SECOND_HALF, MatchEventType.SHOT, MatchSide.HOME, "home-9"
        )
        val state = MatchEventReducer.reduce(MatchLedgerState.initial(input), first, input)
            as MatchEventReduction.Applied
        val rejected = MatchEventReducer.reduce(state.state, earlier, input)

        assertTrue(rejected is MatchEventReduction.Rejected)
        assertEquals(50, (rejected as MatchEventReduction.Rejected).state.lastMinute)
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
