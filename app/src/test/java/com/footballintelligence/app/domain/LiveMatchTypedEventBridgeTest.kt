package com.footballintelligence.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveMatchTypedEventBridgeTest {
    private fun team(): AlphaGameState {
        val base = AlphaGameState.initial().startNewCareer(
            CareerSeasonEngine.clubs.first(), "Treinador"
        )
        return base.copy(startingLineup = base.players.take(11).map { it.name })
    }

    private fun live(team: AlphaGameState): LiveMatchState =
        ReactiveMatchEngine.start(
            opponent = "Rival FC",
            opponentStrength = 62.0,
            home = true,
            seed = 991,
            startingLineup = team.startingLineup,
            opponentLineup = (1..11).map { "Rival $it" }
        )

    @Test
    fun liveGoalIsTranslatedAndReducedExactlyOnce() {
        val team = team()
        val before = live(team)
        val scorer = team.startingLineup.first()
        val candidate = before.copy(
            minute = 12,
            homeGoals = 1,
            events = before.events + LiveMatchEvent(12, "GOAL_HOME", "Gol!", scorer)
        )

        val bridged = LiveMatchTypedEventBridge.apply(before, candidate, team)
        val repeated = LiveMatchTypedEventBridge.apply(bridged, bridged.copy(minute = 13), team)

        assertEquals(1, bridged.typedLedgerState?.homeGoals)
        assertEquals(1, bridged.typedEvents.size)
        assertEquals(1, repeated.typedLedgerState?.homeGoals)
        assertEquals(1, repeated.typedEvents.size)
        assertEquals(1, repeated.typedEventCursor)
    }

    @Test
    fun managedClubGoalUsesAwayVenueSideWhenPlayingAway() {
        val team = team()
        val before = live(team).copy(home = false)
        val scorer = team.startingLineup.first()
        val candidate = before.copy(
            minute = 18,
            homeGoals = 1,
            events = before.events + LiveMatchEvent(18, "GOAL_HOME", "Gol do clube", scorer)
        )

        val bridged = LiveMatchTypedEventBridge.apply(before, candidate, team)

        assertEquals(0, bridged.typedLedgerState?.homeGoals)
        assertEquals(1, bridged.typedLedgerState?.awayGoals)
        assertEquals(MatchSide.AWAY, bridged.typedEvents.single().side)
    }

    @Test
    fun liveSubstitutionUpdatesTheTypedActiveLineup() {
        val team = team()
        val outgoing = team.startingLineup.first()
        val incoming = team.players.first { it.name !in team.startingLineup }
        val before = live(team).copy(phase = "SECOND_HALF", minute = 59)
        val candidate = before.copy(
            minute = 60,
            activeLineup = before.activeLineup.map { if (it == outgoing) incoming.name else it },
            substitutedOutNames = listOf(outgoing),
            substitutionsUsed = 1,
            substitutionWindowsUsed = 1,
            lastSubstitutionWindowMinute = 60,
            events = before.events + LiveMatchEvent(
                60, "SUBSTITUTION", "Substituição: $outgoing saiu; ${incoming.name} entrou.",
                incoming.name, outgoing
            )
        )

        val bridged = LiveMatchTypedEventBridge.apply(before, candidate, team)
        val ledger = bridged.typedLedgerState!!

        assertEquals(MatchEventType.SUBSTITUTION, bridged.typedEvents.single().type)
        assertTrue("managed:${incoming.name}" in ledger.activeParticipantIds)
        assertTrue("managed:$outgoing" !in ledger.activeParticipantIds)
        assertEquals(1, ledger.substitutionsUsed)
    }

    @Test
    fun halftimeSubstitutionKeepsItsIntervalPeriodAfterSecondHalfStarts() {
        val team = team()
        val outgoing = team.startingLineup.first()
        val incoming = team.players.first { it.name !in team.startingLineup }
        val kickoff = live(team).copy(phase = "HALF_TIME", minute = 47)
        val initialized = LiveMatchTypedEventBridge.apply(kickoff, kickoff, team)
        val request = ReactiveMatchEngine.requestSubstitution(initialized, team, outgoing, incoming.name)
        val advanced = ReactiveMatchEngine.advance(request.first, team)
        val ledger = advanced.typedLedgerState!!

        assertEquals("SECOND_HALF", advanced.phase)
        assertEquals(MatchPeriod.HALF_TIME, advanced.typedEvents.first().period)
        assertEquals(1, ledger.substitutionsUsed)
        assertTrue(ledger.substitutionWindowMinutes.isEmpty())
    }

    @Test
    fun secondYellowFromLiveCommentaryDismissesThePlayerInTypedLedger() {
        val team = team()
        val booked = team.startingLineup.first()
        val before = live(team).copy(
            phase = "SECOND_HALF",
            minute = 59,
            events = listOf(LiveMatchEvent(20, "YELLOW_HOME", "Amarelo", booked))
        )
        val candidate = before.copy(
            minute = 60,
            activeLineup = before.activeLineup.filterNot { it == booked },
            homeRedCards = 1,
            events = before.events + LiveMatchEvent(
                60, "RED_HOME", "Segundo amarelo e expulsão para $booked.", booked
            )
        )

        val bridged = LiveMatchTypedEventBridge.apply(before, candidate, team)
        val ledger = bridged.typedLedgerState!!

        assertEquals(2, ledger.yellowCards["managed:$booked"])
        assertTrue("managed:$booked" in ledger.dismissedParticipantIds)
        assertTrue("managed:$booked" !in ledger.activeParticipantIds)
    }
}
