package com.footballintelligence.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class RivalClubAITest {
    @Test
    fun sameCareerStateProducesSameRivalDecisions() {
        val rivals = RivalClubAI.initialClubs()
        val first = RivalClubAI.advanceWeek(rivals, 9_000_000L)
        val second = RivalClubAI.advanceWeek(rivals, 9_000_000L)
        assertEquals(first, second)
    }

    @Test
    fun rivalDecisionsRemainWithinFinancialAndStrengthBounds() {
        val result = RivalClubAI.advanceWeek(RivalClubAI.initialClubs(), 12_000_000L)
        assertEquals(RivalClubAI.initialClubs().size, result.clubs.size)
        assertEquals(result.clubs.size, result.clubs.map { it.name }.distinct().size)
        result.clubs.forEach { club ->
            assert(club.cash >= 0L)
            assert(club.strength in 45..92)
            assert(club.morale in 20..95)
        }
    }
}
