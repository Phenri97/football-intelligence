package com.footballintelligence.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OpponentCoachAITest {
    private val team = AlphaGameState.initial()

    @Test
    fun opponentChasesTheGameWhenBehindLate() {
        val match = LiveMatchState("Rival", 70.0, true, minute = 72, homeGoals = 1, awayGoals = 0)
        val plan = OpponentCoachAI.decide(match, team, 65.0)
        assertEquals("Ofensiva", plan.approach)
        assertTrue(plan.pressing >= 70)
    }

    @Test
    fun opponentProtectsLeadLate() {
        val match = LiveMatchState("Rival", 70.0, true, minute = 78, homeGoals = 0, awayGoals = 1)
        val plan = OpponentCoachAI.decide(match, team, 65.0)
        assertEquals("Defensiva", plan.approach)
        assertTrue(plan.pressing <= 40)
    }

    @Test
    fun opponentAdaptsToDismissal() {
        val match = LiveMatchState("Rival", 70.0, true, minute = 40, awayRedCards = 1)
        assertEquals("Defensiva", OpponentCoachAI.decide(match, team, 65.0).approach)
    }

    @Test
    fun strongerOpponentTakesInitiativeAndWeakerOpponentUsesTransitions() {
        val stronger = LiveMatchState("Rival", 78.0, true, minute = 12)
        val weaker = LiveMatchState("Rival", 55.0, true, minute = 12)
        assertEquals("Ofensiva", OpponentCoachAI.decide(stronger, team, 65.0).approach)
        assertEquals("Contra-ataque", OpponentCoachAI.decide(weaker, team, 65.0).approach)
    }

    @Test
    fun liveMatchEnginePersistsOpponentTacticalChangesAndCreatesTimelineEvent() {
        val match = LiveMatchState("Rival", 45.0, true, minute = 64, periodMinute = 19, phase = "SECOND_HALF")
        val advanced = ReactiveMatchEngine.advance(match, team)
        assertEquals("Contra-ataque", advanced.opponentApproach)
        assertTrue(advanced.events.any { it.kind == "TACTICAL_SHIFT_AWAY" })
        assertTrue(advanced.opponentCoachNote.isNotBlank())
    }
}
