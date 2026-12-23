package com.footballintelligence.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchIntegrityTest {
    private val rules = CompetitionMatchRules()

    private fun players(side: MatchTeamSide, count: Int) =
        (1..count).map { MatchParticipantState("${side.name}-$it", side, MatchParticipation.ON_FIELD) }

    @Test
    fun sevenPlayersCanContinueButSixCannot() {
        val seven = players(MatchTeamSide.MANAGED, 7) + players(MatchTeamSide.OPPONENT, 11)
        val six = players(MatchTeamSide.MANAGED, 6) + players(MatchTeamSide.OPPONENT, 11)

        assertTrue(MatchIntegrityEvaluator.evaluate(seven, rules).canContinue)
        val result = MatchIntegrityEvaluator.evaluate(six, rules)
        assertFalse(result.canContinue)
        assertEquals(setOf(MatchTeamSide.MANAGED), result.teamsBelowMinimum)
    }

    @Test
    fun temporaryOffFieldPlayerDoesNotCountAsOnField() {
        val squad = players(MatchTeamSide.MANAGED, 7).toMutableList()
        squad[0] = squad[0].copy(participation = MatchParticipation.TEMPORARILY_OFF_FIELD)
        squad += players(MatchTeamSide.OPPONENT, 11)

        val result = MatchIntegrityEvaluator.evaluate(squad, rules)
        assertEquals(6, result.teams.getValue(MatchTeamSide.MANAGED).onField)
        assertTrue(result.requiresAbandonment)
    }

    @Test
    fun secondYellowDismissesPlayerForEitherTeam() {
        MatchTeamSide.entries.forEach { side ->
            val booked = MatchParticipantState("player-${side.name}", side, MatchParticipation.ON_FIELD)
            val first = MatchDisciplineEngine.caution(booked)
            assertEquals(MatchDisciplineEvent.YELLOW_CARD, first.event)
            assertEquals(1, first.participant.yellowCards)

            val second = MatchDisciplineEngine.caution(first.participant)
            assertEquals(MatchDisciplineEvent.SECOND_YELLOW_AND_RED, second.event)
            assertEquals(MatchParticipation.DISMISSED, second.participant.participation)
        }
    }

    @Test
    fun dismissedPlayerCannotReceiveFurtherCardsOrBeSentOffTwice() {
        val player = MatchParticipantState("p1", MatchTeamSide.MANAGED, MatchParticipation.DISMISSED)
        assertEquals(MatchDisciplineEvent.NO_CHANGE, MatchDisciplineEngine.caution(player).event)
        assertEquals(MatchDisciplineEvent.NO_CHANGE, MatchDisciplineEngine.sendOff(player).event)
    }

    @Test
    fun shootoutUsesEveryEligiblePlayerBeforeRepeating() {
        val eligible = listOf("A", "B", "C")
        assertEquals("A", PenaltyShootoutOrder.nextKicker(eligible, emptyList()))
        assertEquals("B", PenaltyShootoutOrder.nextKicker(eligible, listOf("A")))
        assertEquals("C", PenaltyShootoutOrder.nextKicker(eligible, listOf("A", "B")))
        assertEquals("A", PenaltyShootoutOrder.nextKicker(eligible, listOf("A", "B", "C")))
        assertNull(PenaltyShootoutOrder.nextKicker(emptyList(), emptyList()))
    }

    @Test
    fun shootoutEligibleCountsAreEqualisedBeforeKicks() {
        val (managed, opponent) = PenaltyShootoutOrder.equalisedEligiblePlayers(
            listOf("A", "B", "C", "D"), listOf("X", "Y", "Z")
        )
        assertEquals(3, managed.size)
        assertEquals(3, opponent.size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun duplicatePlayerOnSameTeamIsRejected() {
        MatchIntegrityEvaluator.evaluate(
            listOf(
                MatchParticipantState("same", MatchTeamSide.MANAGED, MatchParticipation.ON_FIELD),
                MatchParticipantState("same", MatchTeamSide.MANAGED, MatchParticipation.SUBSTITUTED)
            ),
            rules
        )
    }
}


    @Test(expected = IllegalArgumentException::class)
    fun playerCannotBeRegisteredForBothTeams() {
        MatchIntegrityEvaluator.evaluate(
            listOf(
                MatchParticipantState("same", MatchTeamSide.MANAGED, MatchParticipation.ON_FIELD),
                MatchParticipantState("same", MatchTeamSide.OPPONENT, MatchParticipation.ON_FIELD)
            ),
            rules
        )
    }


    @Test
    fun matchPhaseTransitionsRejectImpossibleLifecycleJumps() {
        assertTrue(MatchPhaseTransitions.canTransition(MatchPhase.PRE_MATCH, MatchPhase.FIRST_HALF))
        assertTrue(MatchPhaseTransitions.canTransition(MatchPhase.SECOND_HALF, MatchPhase.EXTRA_TIME_BREAK))
        assertTrue(MatchPhaseTransitions.canTransition(MatchPhase.ABANDONED, MatchPhase.AWAITING_COMPETITION_DECISION))
        assertFalse(MatchPhaseTransitions.canTransition(MatchPhase.FIRST_HALF, MatchPhase.POST_MATCH))
        assertFalse(MatchPhaseTransitions.canTransition(MatchPhase.COMMITTED, MatchPhase.FIRST_HALF))
        assertTrue(MatchPhaseTransitions.isTerminal(MatchPhase.COMMITTED))
    }
