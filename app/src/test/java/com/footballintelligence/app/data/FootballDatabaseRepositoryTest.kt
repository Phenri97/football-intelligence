package com.footballintelligence.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FootballDatabaseRepositoryTest {
    @Test
    fun parsesPrimaryAndSecondaryClubColorsFromPackToml() {
        val colors = FootballDatabaseRepository.parseClubColors("""["#3300ff", "#ffffff"]""")

        assertEquals("#3300FF", colors.first)
        assertEquals("#FFFFFF", colors.second)
    }

    @Test
    fun importedPlayerPreservesStarterStarAndWorldClassFlags() {
        val player = FootballDatabaseRepository.parseDatabasePlayerRow(
            listOf("Player Name", "FW", "L", "24", "BRA", "9", "true", "true", "true", "pace", "finishing")
        )!!

        assertEquals("Player Name", player.name)
        assertEquals("FW", player.position)
        assertEquals("L", player.side)
        assertTrue(player.starter)
        assertTrue(player.star)
        assertTrue(player.worldClass)
        assertEquals(9, player.potential)
    }

    @Test
    fun importedClubIsLinkedToItsCountryAndConfiguredDivision() {
        val team = DatabaseTeam(
            id = "arsenal", name = "Arsenal", country = "ENG", state = "",
            level = 2, reputation = 5, stadium = "Emirates", capacity = 60000,
            coach = "Coach", crestPath = "", kitPath = "", kit2Path = "", players = emptyList()
        )
        val league = DatabaseLeague(
            code = "eng", name = "Campeonato Inglês",
            divisions = listOf(
                DatabaseDivision(1, "1ª Divisão", 20, true, 3),
                DatabaseDivision(2, "2ª Divisão", 24, true, 3, promoted = 2)
            )
        )

        val enriched = FootballDatabaseRepository.attachLeagueMetadata(team, listOf(league))

        assertEquals(2, enriched.divisionNumber)
        assertEquals("2ª Divisão", enriched.divisionName)
        assertEquals("Campeonato Inglês", enriched.leagueName)
        assertEquals(24, enriched.competitionTeamCount)
        assertTrue(enriched.competitionTwoRounds)
        assertEquals(2, enriched.promotionPlaces)
        assertTrue(enriched.competitionConfigured)
    }

    @Test
    fun groupedAndPlayoffDivisionsAreFlaggedForExplicitSimplifiedSimulation() {
        val team = DatabaseTeam(
            id = "club", name = "Club", country = "ESP", state = "",
            level = 3, reputation = 3, stadium = "", capacity = 0,
            coach = "", crestPath = "", kitPath = "", kit2Path = "", players = emptyList()
        )
        val league = DatabaseLeague(
            code = "esp", name = "Espanhol",
            divisions = listOf(DatabaseDivision(
                number = 3, name = "3ª Divisão", teams = 40, twoRounds = true,
                relegated = 0, promoted = 1, groups = 2, knockoutTeams = 4
            ))
        )

        val enriched = FootballDatabaseRepository.attachLeagueMetadata(team, listOf(league))

        assertEquals("3ª Divisão", enriched.divisionName)
        assertEquals(40, enriched.competitionTeamCount)
        assertTrue(enriched.advancedCompetitionFormat)
    }

    @Test
    fun clubWithoutConfiguredNationalDivisionIsNotAssignedAnInventedCompetition() {
        val team = DatabaseTeam(
            id = "club", name = "Unlisted FC", country = "XYZ", state = "",
            level = 7, reputation = 1, stadium = "", capacity = 0,
            coach = "", crestPath = "", kitPath = "", kit2Path = "", players = emptyList()
        )

        val enriched = FootballDatabaseRepository.attachLeagueMetadata(team, emptyList())

        assertFalse(enriched.competitionConfigured)
        assertEquals("", enriched.divisionName)
        assertEquals(0, enriched.competitionTeamCount)
    }

    @Test
    fun missingClubColorsUseStableFallbackPalette() {
        val colors = FootballDatabaseRepository.parseClubColors("")

        assertEquals("#55D98A", colors.first)
        assertEquals("#FFFFFF", colors.second)
    }
}
