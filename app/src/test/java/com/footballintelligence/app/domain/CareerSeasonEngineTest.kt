package com.footballintelligence.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CareerSeasonEngineTest {
    private fun newCareer(): AlphaGameState =
        AlphaGameState.initial().startNewCareer(CareerSeasonEngine.clubs.first(), "Treinador Teste")

    @Test
    fun leagueHasDoubleRoundRobinSchedule() {
        val fixtures = CareerSeasonEngine.createLeague(CareerSeasonEngine.clubs.first().name)
        assertEquals(56, fixtures.size)
        assertEquals(14, fixtures.map { it.matchDay }.distinct().size)
        assertEquals(14, fixtures.count { it.home == CareerSeasonEngine.clubs.first().name || it.away == CareerSeasonEngine.clubs.first().name })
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
        assertEquals(4, round.size)
        assertTrue(round.all { it.played })
        assertEquals(8, CareerSeasonEngine.table(updated, "league").size)
        assertEquals(3, CareerSeasonEngine.table(updated, "league").first { it.team == state.clubName }.points)
    }

    @Test
    fun cupProgressesFromQuarterfinalsToFinal() {
        var state = newCareer().copy(activeCompetitionId = "cup")
        val quarter = CareerSeasonEngine.nextFixture(state)!!
        state = CareerSeasonEngine.recordResult(state, quarter, 1, 0)
        assertEquals(2, state.careerFixtures.count { it.competitionId == "cup" && it.round == 2 })

        val semifinal = CareerSeasonEngine.nextFixture(state)!!
        state = CareerSeasonEngine.recordResult(state, semifinal, 2, 0)
        assertEquals(1, state.careerFixtures.count { it.competitionId == "cup" && it.round == 3 })
        assertNotNull(CareerSeasonEngine.nextFixture(state))
    }
}
