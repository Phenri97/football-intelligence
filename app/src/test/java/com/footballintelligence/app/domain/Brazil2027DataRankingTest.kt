package com.footballintelligence.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class Brazil2027DataRankingTest {
    @Test
    fun officialRnc2027RankingIsAvailableForBrazilianCareerClubs() {
        val flamengo = Brazil2027Data.ranking("Flamengo")
        val sport = Brazil2027Data.ranking("Sport")
        val vasco = Brazil2027Data.ranking("Vasco")

        assertNotNull(flamengo)
        assertEquals(1, flamengo!!.position)
        assertEquals(15_832, flamengo.points)
        assertNotNull(sport)
        assertEquals(27, sport!!.position)
        assertNotNull(vasco)
        assertEquals(5, vasco!!.position)
    }

    @Test
    fun rncRankingDoesNotInventPositionForUnlistedClub() {
        assertEquals(null, Brazil2027Data.ranking("Clube sem ranking"))
    }
}
