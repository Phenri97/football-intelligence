package com.footballintelligence.app.domain

data class LeagueStanding(
    val team: String,
    val played: Int,
    val wins: Int,
    val draws: Int,
    val losses: Int,
    val goalsFor: Int,
    val goalsAgainst: Int,
    val points: Int
) {
    val goalDifference: Int get() = goalsFor - goalsAgainst
}

object StandingsCalculator {
    fun calculate(fixtures: List<ImportedFixture>, competition: String): List<LeagueStanding> {
        data class MutableRow(var played: Int = 0, var wins: Int = 0, var draws: Int = 0, var losses: Int = 0, var gf: Int = 0, var ga: Int = 0, var points: Int = 0)
        val rows = linkedMapOf<String, MutableRow>()
        fixtures.filter { it.competition == competition && it.isPlayed }.forEach { match ->
            val homeGoals = match.homeGoals ?: return@forEach
            val awayGoals = match.awayGoals ?: return@forEach
            val home = rows.getOrPut(match.home) { MutableRow() }
            val away = rows.getOrPut(match.away) { MutableRow() }
            home.played++; away.played++
            home.gf += homeGoals; home.ga += awayGoals
            away.gf += awayGoals; away.ga += homeGoals
            when {
                homeGoals > awayGoals -> { home.wins++; home.points += 3; away.losses++ }
                homeGoals < awayGoals -> { away.wins++; away.points += 3; home.losses++ }
                else -> { home.draws++; away.draws++; home.points++; away.points++ }
            }
        }
        return rows.map { (team, row) -> LeagueStanding(team, row.played, row.wins, row.draws, row.losses, row.gf, row.ga, row.points) }
            .sortedWith(compareByDescending<LeagueStanding> { it.points }.thenByDescending { it.wins }.thenByDescending { it.goalDifference }.thenByDescending { it.goalsFor }.thenBy { it.team })
    }
}
