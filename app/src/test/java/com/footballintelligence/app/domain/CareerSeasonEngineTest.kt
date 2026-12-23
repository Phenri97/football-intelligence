package com.footballintelligence.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CareerSeasonEngineTest {
    private fun newCareer(): AlphaGameState =
        AlphaGameState.initial().startNewCareer(CareerSeasonEngine.clubs.first(), "Treinador Teste")

    @Test
    fun duplicatePlayerStatsFinalizationDoesNotApplyTheMatchTwice() {
        val state = newCareer()
        val scorer = state.players.first {
            it.injuryDays <= 0 && it.suspensionMatches <= 0 && it.fitness >= 40
        }.name
        val participants = listOf(scorer)
        val minutes = mapOf(scorer to 90)
        val events = listOf(LiveMatchEvent(12, "GOAL_HOME", "GOL", scorer))

        val first = state.recordMatchPlayerStats(participants, events, "fixture-stable-id", minutes)
        val duplicate = first.recordMatchPlayerStats(
            participants, events + events, "fixture-stable-id", minutes
        )

        assertEquals(1, first.players.first { it.name == scorer }.goals)
        assertEquals(first, duplicate)
        assertEquals("fixture-stable-id", duplicate.lastFinalizedMatchId)
    }

    @Test
    fun duplicateFixtureResultDoesNotChangeStandingsTwice() {
        val state = newCareer()
        val fixture = state.careerFixtures.first()
        val first = CareerSeasonEngine.recordResult(state, fixture, 2, 0)
        val duplicate = CareerSeasonEngine.recordResult(first, fixture, 0, 4)

        assertEquals(first, duplicate)
    }

    @Test
    fun catalogContainsReal2027BrazilianDivisions() {
        assertEquals(20, Brazil2027Data.divisionClubs("A").size)
        assertEquals(20, Brazil2027Data.divisionClubs("B").size)
        assertEquals(24, Brazil2027Data.divisionClubs("C").size)
        assertEquals(96, Brazil2027Data.divisionClubs("D").size)
        assertEquals(160, Brazil2027Data.clubs.map { it.name }.distinct().size)
        assertTrue(CareerSeasonEngine.clubs.all { it.stadium > 0 })
        assertEquals(128, CopaDoBrasil2027.entries.size)
        assertEquals(40, CopaDoBrasil2027.entries.count { it.entryPhase == 1 })
        assertEquals(60, CopaDoBrasil2027.entries.count { it.entryPhase == 2 })
        assertEquals(8, CopaDoBrasil2027.entries.count { it.entryPhase == 3 })
        assertEquals(20, CopaDoBrasil2027.entries.count { it.entryPhase == 5 })
        assertTrue(CopaDoBrasil2027.entries.all { it.entryPhase in 1..5 })
    }

    @Test
    fun serieAHasDoubleRoundRobinSchedule() {
        val club = Brazil2027Data.divisionClubs("A").first().name
        val fixtures = CareerSeasonEngine.createLeague(club)
        assertEquals(380, fixtures.size)
        assertEquals(38, fixtures.map { it.matchDay }.distinct().size)
        assertEquals(38, fixtures.count { it.home == club || it.away == club })
    }

    @Test
    fun serieBHasTwentyClubsAndThirtyEightRounds() {
        val club = Brazil2027Data.divisionClubs("B").first().name
        val fixtures = CareerSeasonEngine.createLeague(club)
        assertEquals(380, fixtures.size)
        assertEquals(38, fixtures.map { it.matchDay }.distinct().size)
    }

    @Test
    fun serieCHasTwentyFourClubsAndSingleRoundFirstPhase() {
        val club = Brazil2027Data.divisionClubs("C").first().name
        val fixtures = CareerSeasonEngine.createLeague(club)
        assertEquals(276, fixtures.size)
        assertEquals(23, fixtures.map { it.matchDay }.distinct().size)
    }

    @Test
    fun serieDUsesExplicitlyProvisionalSixClubRegionalGroup() {
        val club = Brazil2027Data.divisionClubs("D").first().name
        val fixtures = CareerSeasonEngine.createLeague(club)
        assertEquals(30, fixtures.size)
        assertEquals(10, fixtures.map { it.matchDay }.distinct().size)
        assertEquals(10, fixtures.count { it.home == club || it.away == club })
    }

    @Test
    fun importedGlobalLeagueCreatesDoubleRoundRobinWithoutBrazilOnlyCups() {
        val clubs = listOf("Club A", "Club B", "Club C", "Club D")
        val fixtures = CareerSeasonEngine.createImportedLeague("Club A", clubs)
        assertEquals(12, fixtures.size)
        assertEquals(6, fixtures.map { it.matchDay }.distinct().size)
        assertEquals(6, fixtures.count { it.home == "Club A" || it.away == "Club A" })
        assertTrue(fixtures.all { it.competitionId == "league" })
    }

    @Test
    fun largeImportedDivisionSupportsFortyClubCompetitionPools() {
        val clubs = (1..40).map { "League Club $it" }
        val fixtures = CareerSeasonEngine.createImportedLeague(clubs.first(), clubs)

        assertEquals(1_560, fixtures.size)
        assertEquals(78, fixtures.map { it.matchDay }.distinct().size)
        assertEquals(78, fixtures.count { it.home == clubs.first() || it.away == clubs.first() })
    }

    @Test
    fun importedLeagueHonorsSingleRoundFormatAndActualClubCount() {
        val clubs = (1..6).map { "Country Club $it" }
        val fixtures = CareerSeasonEngine.createImportedLeague("Country Club 1", clubs, twoRounds = false)

        assertEquals(15, fixtures.size)
        assertEquals(5, fixtures.map { it.matchDay }.distinct().size)
        assertEquals(5, fixtures.count { it.home == "Country Club 1" || it.away == "Country Club 1" })
        assertTrue(fixtures.all { it.competitionId == "league" })
    }

    @Test
    fun globalCareerUsesImportedLeagueFixturesAndDoesNotInjectBrazilCup() {
        val names = listOf("Club A", "Club B", "Club C", "Club D")
        val club = ClubOption("Club A", 64, 2_000_000L, 18_000)
        val state = AlphaGameState.initial().startNewCareer(
            club, "Treinador", importedLeagueTeams = names, careerDivisionOverride = "GLOBAL-ENG-2"
        )
        assertEquals("GLOBAL-ENG-2", state.careerDivision)
        assertEquals(12, state.careerFixtures.size)
        assertTrue(state.careerFixtures.all { it.competitionId == "league" })
        assertTrue(state.careerFixtures.any { it.home == "Club A" || it.away == "Club A" })
        assertTrue(state.careerFixtures.none { it.competitionId == BrazilCupCareerEngine.competitionId })
    }

    @Test
    fun globalCareerSeasonRolloverKeepsTheSameDomesticLeagueAndDoesNotDropIntoBrazilianDivisionD() {
        val names = listOf("Club A", "Club B", "Club C", "Club D")
        val state = AlphaGameState.initial().startNewCareer(
            ClubOption("Club A", 64, 2_000_000L, 18_000),
            "Treinador",
            importedLeagueTeams = names,
            careerDivisionOverride = "GLOBAL-ENG-SIMULATED"
        )
        var completed = state
        state.careerFixtures.filter { it.competitionId == "league" }.forEach { fixture ->
            completed = CareerSeasonEngine.recordResult(completed, fixture, 1, 0)
        }
        assertTrue(CareerSeasonEngine.isSeasonComplete(completed))
        val next = CareerSeasonEngine.finishSeason(completed).first
        assertEquals("GLOBAL-ENG-SIMULATED", next.careerDivision)
        assertEquals(names, next.careerLeagueTeams)
        assertEquals(12, next.careerFixtures.size)
        assertTrue(next.careerFixtures.all { it.competitionId == "league" })
        assertTrue(next.careerFixtures.all { it.home in names && it.away in names })
    }

    @Test
    fun singleRoundImportedCompetitionFormatSurvivesSeasonRollover() {
        val names = listOf("Country A", "Country B", "Country C", "Country D")
        var state = AlphaGameState.initial().startNewCareer(
            ClubOption("Country A", 64, 2_000_000L, 18_000),
            "Manager",
            importedLeagueTeams = names,
            careerDivisionOverride = "GLOBAL-ENG-2",
            importedLeagueTwoRounds = false,
            careerCompetitionNameOverride = "English Championship • 2nd Division",
            careerCompetitionConfiguredOverride = true
        )
        state.careerFixtures.filter { it.competitionId == "league" }.forEach { fixture ->
            state = CareerSeasonEngine.recordResult(state, fixture, 1, 0)
        }

        val next = CareerSeasonEngine.finishSeason(state).first

        assertFalse(next.careerLeagueTwoRounds)
        assertEquals("English Championship • 2nd Division", next.careerCompetitionName)
        assertTrue(next.careerCompetitionConfigured)
        assertEquals(6, next.careerFixtures.count { it.competitionId == "league" })
    }

    @Test
    fun nextFixtureAlwaysBelongsToTheManagedClub() {
        val state = newCareer()
        val fixture = CareerSeasonEngine.nextFixture(state)
        assertNotNull(fixture)
        assertTrue(fixture!!.home == state.clubName || fixture.away == state.clubName)
    }

    @Test
    fun recordingLeagueMatchCompletesTheRoundAndUpdatesAllTeams() {
        val state = newCareer()
        val fixture = CareerSeasonEngine.nextFixture(state)!!
        val updated = CareerSeasonEngine.recordResult(state, fixture, 2, 1)
        val round = updated.careerFixtures.filter { it.competitionId == "league" && it.matchDay == fixture.matchDay }
        assertEquals(10, round.size)
        assertTrue(round.all { it.played })
        assertEquals(20, CareerSeasonEngine.table(updated, "league").size)
        assertEquals(3, CareerSeasonEngine.table(updated, "league").first { it.team == state.clubName }.points)
    }

    @Test
    fun cupProgressesFromQuarterfinalsToFinal() {
        var state = newCareer().copy(activeCompetitionId = "cup")
        val quarter = state.careerFixtures.first { it.competitionId == "cup" && it.round == 1 && (it.home == state.clubName || it.away == state.clubName) }
        state = CareerSeasonEngine.recordResult(state, quarter, 1, 0)
        assertEquals(2, state.careerFixtures.count { it.competitionId == "cup" && it.round == 2 })
        val semifinal = state.careerFixtures.first { it.competitionId == "cup" && it.round == 2 && !it.played && (it.home == state.clubName || it.away == state.clubName) }
        state = CareerSeasonEngine.recordResult(state, semifinal, 2, 0)
        assertEquals(1, state.careerFixtures.count { it.competitionId == "cup" && it.round == 3 })
        assertTrue(state.careerFixtures.any { it.competitionId == "cup" && it.round == 3 && (it.home == state.clubName || it.away == state.clubName) })
    }

    @Test
    fun newCareerEntersTheOfficialBrazilCupAtTheClubSpecificPhase() {
        val flamengo = CareerSeasonEngine.clubs.first { it.name == "Flamengo" }
        val state = AlphaGameState.initial().startNewCareer(flamengo, "Treinador")
        val brazilCup = state.careerFixtures.filter {
            it.competitionId == BrazilCupCareerEngine.competitionId
        }

        assertEquals(1, brazilCup.minOf { it.round })
        assertEquals(5, brazilCup.maxOf { it.round })
        assertEquals(32, brazilCup.count { it.round == 5 }) // 16 ties, two legs each in the managed club's entry phase.
        assertTrue(brazilCup.any { it.home == state.clubName || it.away == state.clubName })
        assertEquals(2, brazilCup.count { !it.played })
        assertTrue(brazilCup.filter { it.home != state.clubName && it.away != state.clubName }.all { it.played })
    }

    @Test
    fun nonQualifiedClubReceivesACompletedSimulatedCupInsteadOfInventedEntry() {
        val nonEntrant = CareerSeasonEngine.clubs.first {
            it.name !in CopaDoBrasil2027.entries.map { entry -> entry.club }
        }
        val state = AlphaGameState.initial().startNewCareer(nonEntrant, "Treinador")
        val brazilCup = state.careerFixtures.filter {
            it.competitionId == BrazilCupCareerEngine.competitionId
        }

        assertEquals(157, brazilCup.size)
        assertTrue(brazilCup.all { it.played })
        assertTrue(brazilCup.none { it.home == state.clubName || it.away == state.clubName })
        assertTrue(brazilCup.single { it.round == 9 }.neutralVenue)
    }

    @Test
    fun twoLegBrazilCupTieAdvancesOnlyAfterBothLegsAndResolvesOnPenalties() {
        val flamengo = CareerSeasonEngine.clubs.first { it.name == "Flamengo" }
        var state = AlphaGameState.initial().startNewCareer(flamengo, "Treinador")
        val userTie = state.careerFixtures.filter {
            it.competitionId == BrazilCupCareerEngine.competitionId &&
                it.round == 5 && (it.home == state.clubName || it.away == state.clubName)
        }.sortedBy { it.leg }
        assertEquals(2, userTie.size)

        state = CareerSeasonEngine.recordResult(state, userTie[0], 1, 0)
        assertTrue(state.careerFixtures.none {
            it.competitionId == BrazilCupCareerEngine.competitionId && it.round == 6
        })

        val secondLeg = userTie[1]
        state = CareerSeasonEngine.recordResult(state, secondLeg, 1, 0, penaltyWinner = state.clubName)
        val resolvedTie = state.careerFixtures.filter { it.tieId == userTie[0].tieId }
        assertTrue(resolvedTie.all { it.tieWinner == state.clubName })
        assertEquals(16, state.careerFixtures.count {
            it.competitionId == BrazilCupCareerEngine.competitionId && it.round == 6
        })
    }

    @Test
    fun singleMatchBrazilCupTieUsesPenaltiesAndCreatesTheNextPhase() {
        val sport = CareerSeasonEngine.clubs.first { it.name == "Sport" }
        var state = AlphaGameState.initial().startNewCareer(sport, "Treinador")
        val fixture = state.careerFixtures.first {
            it.competitionId == BrazilCupCareerEngine.competitionId && it.round == 3 &&
                (it.home == state.clubName || it.away == state.clubName)
        }

        state = CareerSeasonEngine.recordResult(state, fixture, 1, 1, penaltyWinner = state.clubName)
        assertEquals(state.clubName, state.careerFixtures.first {
            it.competitionId == BrazilCupCareerEngine.competitionId &&
                it.round == 3 && it.tieId == fixture.tieId
        }.tieWinner)
        assertEquals(12, state.careerFixtures.count {
            it.competitionId == BrazilCupCareerEngine.competitionId && it.round == 4
        })
    }

    @Test
    fun thirdCopaDoBrasilYellowCreatesCompetitionSpecificSuspension() {
        val base = newCareer()
        val player = base.players.first().copy(brazilCupYellowCards = 2)
        val state = base.copy(
            activeCompetitionId = BrazilCupCareerEngine.competitionId,
            players = listOf(player) + base.players.drop(1)
        )
        val updated = state.recordMatchPlayerStats(
            participants = listOf(player.name),
            events = listOf(LiveMatchEvent(31, "YELLOW_HOME", "Cartão amarelo", player.name)),
            matchId = "cup-yellow-test",
            playerMinutes = mapOf(player.name to 90),
            competitionId = BrazilCupCareerEngine.competitionId
        )
        val disciplined = updated.players.first { it.name == player.name }

        assertEquals(3, disciplined.brazilCupYellowCards)
        assertEquals(1, disciplined.brazilCupSuspensionMatches)
        assertEquals(0, disciplined.suspensionMatches)
        assertEquals(0, disciplined.yellowCardsSeason)
    }

    @Test
    fun brazilCupPhaseFourResetsYellowCardsButPreservesTriggeredSuspension() {
        val sport = CareerSeasonEngine.clubs.first { it.name == "Sport" }
        var state = AlphaGameState.initial().startNewCareer(sport, "Treinador")
        val phaseThreeFixture = state.careerFixtures.first {
            it.competitionId == BrazilCupCareerEngine.competitionId && it.round == 3 &&
                (it.home == state.clubName || it.away == state.clubName)
        }
        state = CareerSeasonEngine.recordResult(state, phaseThreeFixture, 1, 0)
        state = state.copy(players = state.players.map {
            it.copy(brazilCupYellowCards = 3, brazilCupSuspensionMatches = 1)
        })
        val fixture = state.careerFixtures.first {
            it.competitionId == BrazilCupCareerEngine.competitionId && it.round == 4 &&
                (it.home == state.clubName || it.away == state.clubName)
        }

        state = CareerSeasonEngine.recordResult(state, fixture, 1, 0)
        assertTrue(state.players.all { it.brazilCupYellowCards == 0 })
        assertTrue(state.players.all { it.brazilCupSuspensionMatches == 1 })
    }

    @Test
    fun brazilCupSuspendedPlayerIsExcludedFromTheStartingLineup() {
        val base = newCareer()
        val suspended = base.players.first().copy(brazilCupSuspensionMatches = 1)
        val state = base.copy(
            activeCompetitionId = BrazilCupCareerEngine.competitionId,
            players = listOf(suspended) + base.players.drop(1),
            startingLineup = base.players.take(11).map { it.name }
        ).normalizeLineup()

        assertTrue(suspended.name !in state.startingLineup)
    }

    @Test
    fun manualStartingLineupCannotIncludeBrazilCupSuspendedPlayer() {
        val base = newCareer().copy(activeCompetitionId = BrazilCupCareerEngine.competitionId)
        val suspended = base.players.first().copy(brazilCupSuspensionMatches = 1)
        val state = base.copy(players = listOf(suspended) + base.players.drop(1))
        val (updated, _) = state.setStartingLineup(listOf(suspended.name) + state.players.drop(1).take(10).map { it.name })

        assertTrue(suspended.name !in updated.startingLineup)
    }

    @Test
    fun missingSquadIsGeneratedWithPlausibleNamesAndExplicitProvenance() {
        val club = CareerSeasonEngine.clubs.first()
        val state = AlphaGameState.initial().startNewCareer(club, "Treinador")
        assertEquals(22, state.players.size)
        assertTrue(state.players.all { it.generated })
        assertTrue(state.players.all { it.sourceLabel.contains("SIMULADO") })
        assertTrue(state.players.none { it.name.startsWith("Atleta ") })
        assertEquals(state.players.size, state.players.map { it.name }.distinct().size)
    }

    @Test
    fun importedCommunitySquadKeepsNamesAndIsNotMarkedAsOfficial() {
        val club = CareerSeasonEngine.clubs.first()
        val imported = (1..20).map { index ->
            Player("Jogador Base $index", "MC", 60, 24, generated = false,
                sourceLabel = "BASE COMUNITÁRIA • v26 • OVR ESTIMADO")
        }
        val state = AlphaGameState.initial().startNewCareer(club, "Treinador", imported)
        assertEquals(20, state.players.size)
        assertTrue(state.players.all { !it.generated })
        assertTrue(state.players.all { it.sourceLabel.contains("BASE COMUNITÁRIA") })
        assertEquals("Jogador Base 1", state.players.first().name)
    }


    @Test
    fun recordingAwayClubResultMapsClubGoalsToAwaySide() {
        val base = newCareer()
        val fixture = CareerFixture("league", 1, 1, "Rival FC", base.clubName)
        val state = base.copy(careerFixtures = listOf(fixture))
        val updated = CareerSeasonEngine.recordClubResult(state, fixture, state.clubName, 3, 1)
        val recorded = updated.careerFixtures.single()
        assertEquals(1, recorded.homeGoals)
        assertEquals(3, recorded.awayGoals)
        val standing = CareerSeasonEngine.table(updated, "league").first { it.team == state.clubName }
        assertEquals(3, standing.points)
        assertEquals(2, standing.goalDifference)
    }

    @Test
    fun recordingHomeClubResultKeepsClubGoalsOnHomeSide() {
        val state = newCareer()
        val fixture = CareerSeasonEngine.nextFixture(state)!!
        val homeFixture = fixture.copy(home = state.clubName, away = fixture.away)
        val updated = CareerSeasonEngine.recordClubResult(state, homeFixture, state.clubName, 2, 0)
        val recorded = updated.careerFixtures.first { it.home == state.clubName && it.away == homeFixture.away }
        assertEquals(2, recorded.homeGoals)
        assertEquals(0, recorded.awayGoals)
    }

    @Test
    fun leagueResultUpdatesCareerRecordAndGoalsExactlyOnce() {
        val state = newCareer()
        val fixture = CareerSeasonEngine.nextFixture(state)!!
        val updated = CareerSeasonEngine.recordResult(state, fixture, 2, 1)
        val clubGoals = if (fixture.home == state.clubName) 2 else 1
        val opponentGoals = if (fixture.home == state.clubName) 1 else 2

        assertEquals(1, updated.played)
        assertEquals(3, updated.points)
        assertEquals(1, updated.wins)
        assertEquals(0, updated.draws)
        assertEquals(0, updated.losses)
        assertEquals(clubGoals, updated.goalsFor)
        assertEquals(opponentGoals, updated.goalsAgainst)
    }

    @Test
    fun alreadyPlayedFixtureCannotBeRecordedTwice() {
        val state = newCareer()
        val fixture = CareerSeasonEngine.nextFixture(state)!!
        val updated = CareerSeasonEngine.recordResult(state, fixture, 1, 0)
        val duplicate = CareerSeasonEngine.recordResult(updated, fixture, 1, 0)

        assertEquals(updated.played, duplicate.played)
        assertEquals(updated.points, duplicate.points)
        assertEquals(updated.goalsFor, duplicate.goalsFor)
        assertEquals(updated.goalsAgainst, duplicate.goalsAgainst)
    }

    @Test
    fun cupDrawShowsThePenaltyWinnerInThePostMatchReport() {
        val state = newCareer().copy(activeCompetitionId = "cup")
        val fixture = state.careerFixtures.first {
            it.competitionId == "cup" && it.round == 1 &&
                (it.home == state.clubName || it.away == state.clubName)
        }

        val updated = CareerSeasonEngine.recordResult(state, fixture, 1, 1)
        val recorded = updated.careerFixtures.first {
            it.competitionId == "cup" && it.round == fixture.round &&
                it.home == fixture.home && it.away == fixture.away
        }

        assertNotNull(recorded.winnerOnPenalties)
        assertTrue(updated.lastMatchReport.contains("PÊNALTIS"))
        assertTrue(updated.lastMatchReport.contains(recorded.winnerOnPenalties!!))
    }

    @Test
    fun cupResultDoesNotChangeLeagueCareerRecord() {
        val state = newCareer().copy(activeCompetitionId = "cup")
        val fixture = state.careerFixtures.first { it.competitionId == "cup" && it.round == 1 && (it.home == state.clubName || it.away == state.clubName) }
        val updated = CareerSeasonEngine.recordResult(state, fixture, 2, 0)

        assertEquals(0, updated.played)
        assertEquals(0, updated.points)
        assertEquals(0, updated.wins)
        assertEquals(0, updated.goalsFor)
        assertEquals(0, updated.goalsAgainst)
    }

    @Test
    fun competitionSelectionCannotSkipAnEarlierFixtureAndCanResumeSameMatchday() {
        val state = newCareer().copy(activeCompetitionId = "cup")
        val chronologicalNext = CareerSeasonEngine.nextClubFixture(state)
        assertNotNull(chronologicalNext)
        assertEquals("league", chronologicalNext!!.competitionId)
        assertEquals(1, chronologicalNext.matchDay)
        assertEquals(null, CareerSeasonEngine.nextFixture(state))

        val leagueState = state.copy(activeCompetitionId = "league")
        val firstLeague = CareerSeasonEngine.nextFixture(leagueState)!!
        val afterLeague = CareerSeasonEngine.recordResult(leagueState, firstLeague, 1, 0)
            .copy(activeCompetitionId = "cup")
        val cupFixture = CareerSeasonEngine.nextFixture(afterLeague)
        val dashboardFixture = CareerSeasonEngine.nextClubFixture(afterLeague)

        assertTrue(cupFixture != null)
        assertEquals(2, cupFixture!!.matchDay)
        assertTrue(dashboardFixture != null)
        assertEquals("cup", dashboardFixture!!.competitionId)
        assertEquals(2, dashboardFixture.matchDay)
    }

    @Test
    fun liveMatchUsesUpdatedRivalStrengthWhenAvailable() {
        val state = newCareer()
        val rival = state.rivalClubs.first().copy(strength = 91)
        val updated = state.copy(rivalClubs = listOf(rival) + state.rivalClubs.drop(1))
        assertEquals(91.0, CareerSeasonEngine.opponentStrength(updated, rival.name), 0.0)
    }

    @Test
    fun managedClubIsNotListedAsItsOwnRival() {
        val clubName = RivalClubAI.initialClubs().first().name
        val state = AlphaGameState.initial().startNewCareer(
            ClubOption(clubName, 70, 5_000_000L, 12_000), "Treinador"
        )
        assertTrue(state.rivalClubs.none { it.name == clubName })
    }
}
