package com.footballintelligence.app.data

import com.footballintelligence.app.domain.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameStateStoreTest {
    private fun career() = AlphaGameState.initial()
        .startNewCareer(CareerSeasonEngine.clubs.first(), "Treinador de Teste")

    @Test
    fun activeMatchAndCareerStateSurviveJsonRoundTrip() {
        val base = career()
        val liveMatch = ReactiveMatchEngine.start("Rival FC", 64.0, home = false, seed = 9876).copy(
            minute = 116,
            homeGoals = 2,
            awayGoals = 1,
            homeRedCards = 1,
            phase = "EXTRA_TIME_SECOND_HALF",
            periodMinute = 16,
            knockout = true,
            extraTimeAdditionalSubstitution = false,
            activeLineup = base.players.take(11).map { it.name },
            substitutedOutNames = listOf(base.players.last().name),
            isStoppage = true,
            pendingSubstitutions = listOf(MatchSubstitutionRequest(base.players[0].name, base.players[11].name)),
            substitutionWindowsUsed = 2,
            lastSubstitutionWindowMinute = 105,
            penaltyClubScore = 4,
            penaltyOpponentScore = 3,
            penaltyRoundsTaken = 5,
            penaltyHistory = listOf("Clube converteu", "Rival perdeu"),
            substitutionsUsed = 2,
            participants = base.players.take(12).map { it.name },
            opponentLineup = (1..11).map { "Rival $it" },
            matchRules = CompetitionMatchRules(
                regulationSubstitutions = 5, regulationSubstitutionWindows = 3,
                extraTimeAdditionalSubstitutions = 1, extraTimeAdditionalWindows = 1,
                minimumPlayers = 7, concussionSubstitutionsEnabled = true
            ),
            opponentDismissedNames = listOf("Rival 1"),
            opponentYellowCards = mapOf("Rival 2" to 1, "Rival 3" to 2),
            abandonmentPending = true,
            abandonedTeam = base.clubName,
            clubShots = 8,
            opponentShots = 6,
            clubShotsOnTarget = 4,
            opponentShotsOnTarget = 3,
            clubPossessionMinutes = 25,
            opponentPossessionMinutes = 22,
            clubCorners = 4,
            opponentCorners = 2,
            clubFouls = 7,
            opponentFouls = 9,
            playerMinutes = mapOf(base.players.first().name to 47, base.players.last().name to 15),
            aggregateClubGoals = 2,
            aggregateOpponentGoals = 1,
            opponentApproach = "Defensiva", opponentPressing = 38,
            opponentCoachNote = "Protegendo a vantagem.",
            events = listOf(
                LiveMatchEvent(12, "GOAL_HOME", "Gol do clube", base.players.first().name),
                LiveMatchEvent(35, "RED_HOME", "Expulsão", base.players[1].name),
                LiveMatchEvent(47, "SUBSTITUTION", "Substituição no intervalo", base.players[11].name, base.players.last().name, MatchPeriod.HALF_TIME)
            ),
            typedFixtureId = "live:${base.clubName}:Rival FC:9876",
            typedSeed = 9876L,
            typedEventCursor = 3,
            typedEvents = listOf(MatchEvent(
                "live:${base.clubName}:Rival FC:9876:1", 1, 12, MatchPeriod.FIRST_HALF,
                MatchEventType.GOAL, MatchSide.AWAY, "managed:${base.players.first().name}"
            )),
            typedLedgerState = MatchLedgerState(
                lastSequence = 1,
                appliedEventIds = setOf("live:${base.clubName}:Rival FC:9876:1"),
                awayGoals = 1,
                activeParticipantIds = setOf("managed:${base.players.first().name}"),
                lastMinute = 12
            )
        )
        val state = base.copy(
            players = base.players.mapIndexed { index, player ->
                if (index == 0) player.copy(brazilCupYellowCards = 2, brazilCupSuspensionMatches = 1) else player
            },
            cash = 8_765_432L,
            activeMatch = liveMatch,
            activeCompetitionId = "cup",
            careerDivision = "GLOBAL-ENG-SIMULATED",
            careerLeagueTeams = listOf("Club A", "Club B", "Club C"),
            careerLeagueTwoRounds = false,
            careerCompetitionName = "Campeonato Inglês • 2ª Divisão",
            careerCompetitionConfigured = true,
            careerPromotionPlaces = 2,
            careerRelegationPlaces = 3,
            lastFinalizedMatchId = "2027:league:1:1:home:away",
            seasonHistory = listOf(SeasonRecord(2026, base.clubName, "B", 3, 61, 18, 7, 13, 54, 39, "Semifinal", "promovido")),
            incomingBids = listOf(TransferBid(base.players[2].name, "Rival FC", 1_250_000L)),
            loanedPlayers = listOf(PlayerLoan(base.players[3], "Clube Destino", 95_000L, 5, null, isOutgoing = true)),
            careerFixtures = base.careerFixtures + listOf(
                CareerFixture(BrazilCupCareerEngine.competitionId, 5, 12, "Club A", "Club B", tieId = "2027-p5-001", leg = 1),
                CareerFixture(BrazilCupCareerEngine.competitionId, 5, 13, "Club B", "Club A", 1, 1,
                    tieId = "2027-p5-001", leg = 2, tieWinner = "Club A"),
                CareerFixture(BrazilCupCareerEngine.competitionId, 9, 21, "Club A", "Club B", 1, 0,
                    tieId = "2027-p9-final", leg = 1, tieWinner = "Club A", neutralVenue = true)
            )
        )

        val restored = GameStateStore.decode(GameStateStore.encode(state))

        assertEquals(state, restored)
    }

    @Test
    fun parallelFixturesAndTypedLedgersSurviveJsonRoundTrip() {
        val input = MatchSimulationInput(
            fixtureId = "league:3:8:Home FC:Away FC",
            seed = 773L,
            homeClubId = "Home FC",
            awayClubId = "Away FC",
            participants = listOf(
                MatchParticipant("home:9", MatchSide.HOME, "Atacante", starter = true),
                MatchParticipant("away:4", MatchSide.AWAY, "Defensor", starter = true)
            ),
            rules = CompetitionMatchRules()
        )
        val event = MatchEvent(
            "league:3:8:Home FC:Away FC:1", 1, 22, MatchPeriod.FIRST_HALF,
            MatchEventType.GOAL, MatchSide.HOME, "home:9"
        )
        val ledger = MatchEventReducer.reduce(MatchLedgerState.initial(input), event, input)
            as MatchEventReduction.Applied
        val parallel = ParallelFixtureState(
            competitionId = "league",
            round = 3,
            matchDay = 8,
            home = "Home FC",
            away = "Away FC",
            homeStrength = 67.0,
            awayStrength = 62.0,
            minute = 22,
            periodMinute = 22,
            homeGoals = 1,
            awayGoals = 0,
            seed = 773,
            typedEvents = listOf(event),
            ledgerState = ledger.state
        )
        val state = career().copy(parallelMatches = listOf(parallel))

        val restored = GameStateStore.decode(GameStateStore.encode(state))

        assertEquals(state, restored)
    }

    @Test
    fun validPrimarySaveTakesPrecedenceOverOlderBackup() {
        val result = SaveRecovery.recover("primary", "backup") { raw ->
            if (raw == "primary" || raw == "backup") raw else null
        }

        assertEquals("primary", result.value)
        assertFalse(result.restoreBackup)
    }

    @Test
    fun corruptPrimaryFallsBackToBackupAndRequestsRestoration() {
        val result = SaveRecovery.recover("corrupt", "valid-backup") { raw ->
            if (raw == "valid-backup") "recovered career" else null
        }

        assertEquals("recovered career", result.value)
        assertTrue(result.restoreBackup)
    }

    @Test
    fun legacySaveWithoutNewFieldsUsesSafeDefaults() {
        val restored = GameStateStore.decode(
            """{"clubName":"Legacy FC","cash":12345,"players":[],"youth":[]}"""
        )

        assertEquals("Legacy FC", restored.clubName)
        assertEquals(12_345L, restored.cash)
        assertEquals("4-3-3", restored.formation)
        assertEquals(1, restored.seasonWeek)
        assertTrue(restored.careerLeagueTwoRounds)
        assertNull(restored.activeMatch)
        assertEquals(0, restored.academyScoutingSequence)
    }

    @Test
    fun legacyActiveMatchReceivesSafeOpponentLineupAndDefaultRules() {
        val restored = GameStateStore.decode(
            """{"clubName":"Legacy FC","cash":12345,"players":[],"youth":[],"activeMatch":{"opponent":"Old Rival","minute":20,"home":true}}"""
        )
        val match = restored.activeMatch!!
        assertEquals(11, match.opponentLineup.size)
        assertEquals(5, match.matchRules.regulationSubstitutions)
        assertEquals(3, match.matchRules.regulationSubstitutionWindows)
        assertEquals(7, match.matchRules.minimumPlayers)
        assertFalse(match.abandonmentPending)
    }

    @Test
    fun missingPrimarySaveCanRecoverFromBackup() {
        val result = SaveRecovery.recover(null, "valid-backup") { raw ->
            if (raw == "valid-backup") "recovered career" else null
        }

        assertEquals("recovered career", result.value)
        assertTrue(result.restoreBackup)
    }

    @Test
    fun noUsableSaveReturnsNullWithoutPretendingRecoverySucceeded() {
        val result = SaveRecovery.recover("corrupt", "also-corrupt") { null }

        assertNull(result.value)
        assertFalse(result.restoreBackup)
    }
}
