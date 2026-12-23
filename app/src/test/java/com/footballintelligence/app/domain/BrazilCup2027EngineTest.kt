package com.footballintelligence.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class BrazilCup2027EngineTest {
    @Test
    fun officialEntryAndTieCountsMatchTheCbfFormat() {
        assertEquals(mapOf(1 to 40, 2 to 60, 3 to 8, 5 to 20), BrazilCup2027Engine.entrantsByPhase)
        assertEquals(128, BrazilCup2027Engine.entrantsByPhase.values.sum())
        assertEquals(127, BrazilCup2027Engine.tiesByPhase.values.sum())
        assertEquals(157, BrazilCup2027Engine.totalScheduledMatchCount())
    }


    @Test
    fun phaseOneAndTwoDrawsAvoidSameStateWhenPossible() {
        val entrants = listOf(
            BrazilCupEntrant("A", "SP"), BrazilCupEntrant("B", "SP"),
            BrazilCupEntrant("C", "RJ"), BrazilCupEntrant("D", "RJ")
        )
        val pairings = BrazilCup2027Engine.drawAvoidingSameState(entrants, seed = 44)

        assertEquals(2, pairings.size)
        assertTrue(pairings.all { first ->
            val firstState = entrants.first { it.club == first.home }.state
            val secondState = entrants.first { it.club == first.away }.state
            firstState != secondState
        })
    }

    @Test
    fun phaseThreeDirectEntrantsNeverMeetEachOther() {
        val direct = (1..8).map { BrazilCupEntrant("Direct $it", "SP", 3) }
        val winners = (1..40).map { BrazilCupEntrant("Winner $it", "RJ") }
        val pairings = BrazilCup2027Engine.drawPhaseThree(direct, winners, seed = 12)

        assertEquals(24, pairings.size)
        assertTrue(pairings.take(8).all { it.home.startsWith("Direct ") })
        assertTrue(pairings.all { it.home != it.away })
    }

    @Test
    fun phaseFiveUsesTopSixteenRncClubsAsSeeds() {
        val direct = CopaDoBrasil2027.entries.filter { it.entryPhase == 5 }
            .map { BrazilCupEntrant(it.club, it.state, it.entryPhase) }
        val winners = listOf(
            "Botafogo", "Internacional", "Atlético-GO", "Ceará", "Goiás", "CRB",
            "Chapecoense", "Remo", "Sport", "América-MG", "Cuiabá", "Operário-PR"
        ).map { BrazilCupEntrant(it, "XX") }
        val entrants = direct + winners
        val seeded = BrazilCup2027Engine.phase5SeededClubs(entrants).toSet()
        val pairings = BrazilCup2027Engine.drawPhaseFive(entrants, seed = 2027)

        assertEquals(16, seeded.size)
        assertEquals(16, pairings.size)
        assertTrue(pairings.all { it.home in seeded && it.away !in seeded })
        assertTrue(seeded.contains("Botafogo"))
        assertTrue(seeded.contains("Internacional"))
    }

    @Test
    fun firstFourPhasesAndFinalAreSingleMatchTies() {
        listOf(1, 2, 3, 4, 9).forEach {
            assertEquals(1, BrazilCup2027Engine.legsPerTie(it))
        }
    }

    @Test
    fun phasesFiveThroughEightAreTwoLegTies() {
        listOf(5, 6, 7, 8).forEach {
            assertEquals(2, BrazilCup2027Engine.legsPerTie(it))
        }
    }

    @Test
    fun singleMatchDrawRequiresPenaltyWinner() {
        val legs = listOf(BrazilCupLegResult("Home FC", "Away FC", 1, 1))
        assertThrows(IllegalArgumentException::class.java) {
            BrazilCup2027Engine.resolveTie(1, legs)
        }
        assertEquals("Away FC", BrazilCup2027Engine.resolveTie(1, legs, "Away FC"))
    }

    @Test
    fun twoLegTieUsesPointsBeforeAggregateGoalDifference() {
        val legs = listOf(
            BrazilCupLegResult("Home FC", "Away FC", 1, 0),
            BrazilCupLegResult("Away FC", "Home FC", 0, 0)
        )
        assertEquals("Home FC", BrazilCup2027Engine.resolveTie(5, legs))
    }

    @Test
    fun twoLegTieUsesAggregateGoalDifferenceWhenPointsAreEqual() {
        val legs = listOf(
            BrazilCupLegResult("Home FC", "Away FC", 2, 0),
            BrazilCupLegResult("Away FC", "Home FC", 1, 0)
        )
        assertEquals("Home FC", BrazilCup2027Engine.resolveTie(6, legs))
    }

    @Test
    fun twoLegTieUsesPenaltiesWhenPointsAndAggregateAreEqual() {
        val legs = listOf(
            BrazilCupLegResult("Home FC", "Away FC", 1, 0),
            BrazilCupLegResult("Away FC", "Home FC", 1, 0)
        )
        assertEquals("Away FC", BrazilCup2027Engine.resolveTie(7, legs, "Away FC"))
    }

    @Test
    fun twoLegTieRejectsNonReversedSecondLeg() {
        val legs = listOf(
            BrazilCupLegResult("Home FC", "Away FC", 1, 0),
            BrazilCupLegResult("Home FC", "Away FC", 0, 1)
        )
        assertThrows(IllegalArgumentException::class.java) {
            BrazilCup2027Engine.resolveTie(8, legs, "Home FC")
        }
    }
}
