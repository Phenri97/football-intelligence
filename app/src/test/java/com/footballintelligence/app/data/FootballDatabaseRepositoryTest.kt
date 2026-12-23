package com.footballintelligence.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class FootballDatabaseRepositoryTest {
    @Test
    fun parsesPrimaryAndSecondaryClubColorsFromPackToml() {
        val colors = FootballDatabaseRepository.parseClubColors("""["#3300ff", "#ffffff"]""")

        assertEquals("#3300FF", colors.first)
        assertEquals("#FFFFFF", colors.second)
    }

    @Test
    fun missingClubColorsUseStableFallbackPalette() {
        val colors = FootballDatabaseRepository.parseClubColors("")

        assertEquals("#55D98A", colors.first)
        assertEquals("#FFFFFF", colors.second)
    }
}
