package com.footballintelligence.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SeasonLifecycleTest {
    private fun completedLeague(club: String, division: String, winForClub: Boolean): List<CareerFixture> =
        CareerSeasonEngine.createLeague(club, division).map { fixture ->
            when {
                fixture.home == club && winForClub -> fixture.copy(homeGoals = 2, awayGoals = 0)
                fixture.away == club && winForClub -> fixture.copy(homeGoals = 0, awayGoals = 2)
                fixture.home == club -> fixture.copy(homeGoals = 0, awayGoals = 2)
                fixture.away == club -> fixture.copy(homeGoals = 2, awayGoals = 0)
                else -> fixture.copy(homeGoals = 0, awayGoals = 0)
            }
        }

    private fun completedUserCup(club: String, division: String): List<CareerFixture> =
        CareerSeasonEngine.createCup(club, division).map { fixture ->
            if (fixture.home == club) fixture.copy(homeGoals = 2, awayGoals = 0)
            else if (fixture.away == club) fixture.copy(homeGoals = 0, awayGoals = 2)
            else fixture
        }

    @Test
    fun fullCareerSeasonCanBePlayedThroughLeagueAndCupBeforeTransition() {
        val club = CareerSeasonEngine.clubs.first()
        var state = AlphaGameState.initial()
            .startNewCareer(club, "Treinador de Temporada")
            .copy(activeCompetitionId = "cup")
        val expectedLeagueFixtures = state.careerFixtures.count {
            it.competitionId == "league" && (it.home == state.clubName || it.away == state.clubName)
        }
        var completedUserFixtures = 0

        while (!CareerSeasonEngine.isSeasonComplete(state) && completedUserFixtures < 60) {
            val fixture = CareerSeasonEngine.nextClubFixture(state) ?: break
            state = state.copy(activeCompetitionId = fixture.competitionId)
            state = CareerSeasonEngine.recordClubResult(
                state, fixture, state.clubName, clubGoals = 2, opponentGoals = 0
            )
            completedUserFixtures++
        }

        assertTrue("The managed club should complete its full season", CareerSeasonEngine.isSeasonComplete(state))
        assertEquals(expectedLeagueFixtures, state.played)
        assertTrue(state.careerFixtures.filter {
            it.competitionId == "league" && (it.home == state.clubName || it.away == state.clubName)
        }.all { it.played })
        assertTrue(state.careerFixtures.filter {
            it.competitionId == "cup" && (it.home == state.clubName || it.away == state.clubName)
        }.all { it.played })

        val nextSeason = CareerSeasonEngine.finishSeason(state).first
        assertEquals(state.seasonYear + 1, nextSeason.seasonYear)
        assertEquals(state.seasonYear, nextSeason.seasonHistory.last().seasonYear)
        assertEquals(1, nextSeason.seasonWeek)
        assertTrue(nextSeason.careerFixtures.any { it.competitionId == "league" && !it.played })
    }

    @Test
    fun incompleteSeasonCannotBeClosed() {
        val state = AlphaGameState.initial().copy(
            clubName = "Promoted FC",
            careerStarted = true,
            careerDivision = "B",
            careerFixtures = CareerSeasonEngine.createLeague("Promoted FC", "B") +
                CareerSeasonEngine.createCup("Promoted FC", "B")
        )
        assertFalse(CareerSeasonEngine.isSeasonComplete(state))
        assertEquals(state, CareerSeasonEngine.finishSeason(state).first)
    }

    @Test
    fun topFourInSerieBPromotesAndStartsNewSeason() {
        val club = "Promoted FC"
        val player = Player("Jogador Histórico", "ATA", 70, 25, appearances = 10, goals = 4,
            careerAppearances = 40, careerGoals = 20, brazilCupYellowCards = 2, brazilCupSuspensionMatches = 1)
        val state = AlphaGameState.initial().copy(
            clubName = club, careerStarted = true, careerDivision = "B", seasonYear = 2027,
            players = listOf(player),
            transferListings = emptyList(),
            transferMarketInitialized = true,
            careerFixtures = completedLeague(club, "B", true) + completedUserCup(club, "B")
        )

        assertTrue(CareerSeasonEngine.isSeasonComplete(state))
        val updated = CareerSeasonEngine.finishSeason(state).first

        assertEquals("A", updated.careerDivision)
        assertEquals(2028, updated.seasonYear)
        assertEquals(0, updated.played)
        assertEquals(0, updated.points)
        assertEquals(380, updated.careerFixtures.count { it.competitionId == "league" })
        assertEquals(4, updated.careerFixtures.count { it.competitionId == "cup" })
        assertEquals(0, updated.players.first().appearances)
        assertEquals(0, updated.players.first().goals)
        assertEquals(0, updated.players.first().brazilCupYellowCards)
        assertEquals(0, updated.players.first().brazilCupSuspensionMatches)
        assertEquals(40, updated.players.first().careerAppearances)
        assertEquals(20, updated.players.first().careerGoals)
        assertFalse(updated.transferMarketInitialized)
        assertTrue(updated.availableListings().isNotEmpty())
        assertEquals(1, updated.seasonHistory.size)
        assertEquals("Promoted FC", updated.seasonHistory.single().clubName)
        assertEquals("B", updated.seasonHistory.single().division)
        assertEquals(1, updated.seasonHistory.single().position)
    }

    @Test
    fun bottomFourInSerieAAreRelegatedToSerieB() {
        val club = "Relegated FC"
        val state = AlphaGameState.initial().copy(
            clubName = club, careerStarted = true, careerDivision = "A",
            careerFixtures = completedLeague(club, "A", false) + completedUserCup(club, "A")
        )
        val updated = CareerSeasonEngine.finishSeason(state).first
        assertEquals("B", updated.careerDivision)
        assertEquals(380, updated.careerFixtures.count { it.competitionId == "league" })
    }

    @Test
    fun serieARelegationBoundaryStartsAtSeventeenthPlace() {
        val teams = (1..16).map { "A%02d".format(it) } + listOf("T17", "Z18", "Z19", "Z20")
        val fixtures = buildList {
            for (homeIndex in teams.indices) {
                for (awayIndex in homeIndex + 1 until teams.size) {
                    add(CareerFixture(
                        "league", 1, 1, teams[homeIndex], teams[awayIndex], 0, 0
                    ))
                }
            }
        }
        fun completedCareer(club: String) = AlphaGameState.initial().copy(
            clubName = club,
            careerStarted = true,
            careerDivision = "A",
            careerFixtures = fixtures
        )

        val sixteenth = CareerSeasonEngine.finishSeason(completedCareer("A16")).first
        val seventeenth = CareerSeasonEngine.finishSeason(completedCareer("T17")).first

        assertEquals("A", sixteenth.careerDivision)
        assertEquals(16, sixteenth.seasonHistory.single().position)
        assertEquals("B", seventeenth.careerDivision)
        assertEquals(17, seventeenth.seasonHistory.single().position)
    }

    @Test
    fun cupIsCompleteForCareerWhenManagedClubIsEliminated() {
        val club = "Eliminated FC"
        val league = completedLeague(club, "D", true)
        val cup = CareerSeasonEngine.createCup(club, "D").map { fixture ->
            if (fixture.home == club) fixture.copy(homeGoals = 0, awayGoals = 1)
            else if (fixture.away == club) fixture.copy(homeGoals = 1, awayGoals = 0)
            else fixture
        }
        val state = AlphaGameState.initial().copy(
            clubName = club, careerStarted = true, careerDivision = "D",
            careerFixtures = league + cup
        )
        assertTrue(CareerSeasonEngine.isSeasonComplete(state))
    }


    @Test
    fun seasonCannotFinishWhenManagedClubHasNoLeagueFixtures() {
        val state = AlphaGameState.initial().copy(
            clubName = "Missing Club",
            careerStarted = true,
            careerDivision = "B",
            careerFixtures = listOf(
                CareerFixture("league", 1, 1, "Club A", "Club B", 1, 0),
                CareerFixture("league", 1, 1, "Club C", "Club D", 0, 0)
            )
        )

        assertFalse(CareerSeasonEngine.isSeasonComplete(state))
        assertEquals(state, CareerSeasonEngine.finishSeason(state).first)
    }

    @Test
    fun seasonCannotFinishWhileManagedClubStillHasAnUnplayedLeagueFixture() {
        val club = "Incomplete FC"
        val fixtures = completedLeague(club, "B", true).toMutableList()
        val userFixtureIndex = fixtures.indexOfFirst { it.home == club || it.away == club }
        fixtures[userFixtureIndex] = fixtures[userFixtureIndex].copy(homeGoals = null, awayGoals = null)
        val state = AlphaGameState.initial().copy(
            clubName = club,
            careerStarted = true,
            careerDivision = "B",
            careerFixtures = fixtures
        )

        assertFalse(CareerSeasonEngine.isSeasonComplete(state))
    }

    @Test
    fun legacyCareerWithoutCupCanStillFinishLeagueSeason() {
        val club = "Legacy FC"
        val state = AlphaGameState.initial().copy(
            clubName = club,
            careerStarted = true,
            careerDivision = "B",
            careerFixtures = completedLeague(club, "B", true)
        )
        assertTrue(CareerSeasonEngine.isSeasonComplete(state))
    }

    @Test
    fun matchPlayerStatisticsAreIdempotentForTheSameFixtureKey() {
        val state = AlphaGameState.initial().startNewCareer(CareerSeasonEngine.clubs.first(), "Treinador")
        val player = state.players.first()
        val participants = listOf(player.name)
        val event = LiveMatchEvent(12, "GOAL_HOME", "12' GOL!", player.name)
        val first = state.recordMatchPlayerStats(participants, listOf(event), "2027:league:1:1:home:away")
        val repeated = first.recordMatchPlayerStats(participants, listOf(event), "2027:league:1:1:home:away")

        assertEquals(first.players, repeated.players)
        assertEquals(first.lastFinalizedMatchId, repeated.lastFinalizedMatchId)
        assertEquals(1, first.players.first { it.name == player.name }.careerAppearances)
        assertEquals(1, first.players.first { it.name == player.name }.careerGoals)
    }
}
