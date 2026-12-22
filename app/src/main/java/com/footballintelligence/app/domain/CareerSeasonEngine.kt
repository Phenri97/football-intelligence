package com.footballintelligence.app.domain

import kotlin.random.Random

object CareerSeasonEngine {
    val clubs = listOf(
        ClubOption("Sport Club do Recife", 72, 12_500_000L, 26_418),
        ClubOption("Náutico", 66, 7_500_000L, 19_800),
        ClubOption("Santa Cruz", 64, 5_800_000L, 60_044),
        ClubOption("Fortaleza EC", 76, 18_000_000L, 63_903),
        ClubOption("Ceará SC", 73, 15_000_000L, 63_903),
        ClubOption("Bahia", 78, 22_000_000L, 48_902),
        ClubOption("Vitória", 70, 10_000_000L, 30_793),
        ClubOption("ABC FC", 61, 4_500_000L, 18_000)
    )
    val rules = mapOf(
        "league" to CompetitionRules("Liga Nacional", "Pontos corridos • turno e returno", promotionPlaces = 0, relegationPlaces = 0,
            rulesSummary = "Cada clube enfrenta todos os outros em casa e fora. Vitória vale 3 pontos, empate 1 e derrota 0. Desempates: pontos, vitórias, saldo de gols e gols pró. Esta edição demonstrativa tem divisão única, sem acesso ou rebaixamento."),
        "cup" to CompetitionRules("Copa Nacional", "Eliminatória • jogo único", promotionPlaces = 0, relegationPlaces = 0,
            rulesSummary = "Quartas de final, semifinal e final em jogo único. Empate no tempo normal leva à disputa de pênaltis. Chaveamento demonstrativo offline.")
    )
    fun createLeague(userClub: String): List<CareerFixture> {
        val teams = (listOf(userClub) + clubs.map { it.name }.filterNot { it == userClub }).distinct().take(8).toMutableList()
        if (teams.size % 2 != 0) teams.add("BYE")
        val n = teams.size
        val fixtures = mutableListOf<CareerFixture>()
        var round = 1
        var rotation = teams.toList()
        repeat(n - 1) {
            for (i in 0 until n / 2) {
                val a = rotation[i]; val b = rotation[n - 1 - i]
                if (a != "BYE" && b != "BYE") {
                    fixtures += CareerFixture("league", round, round, if (round % 2 == 0) b else a, if (round % 2 == 0) a else b)
                    fixtures += CareerFixture("league", round + n - 1, round + n - 1, if (round % 2 == 0) a else b, if (round % 2 == 0) b else a)
                }
            }
            rotation = listOf(rotation.first()) + listOf(rotation.last()) + rotation.subList(1, n - 1)
            round++
        }
        return fixtures.sortedBy { it.matchDay }
    }
    fun createCup(userClub: String): List<CareerFixture> {
        val teams = (listOf(userClub) + clubs.map { it.name }.filterNot { it == userClub }).distinct().take(8)
        return teams.chunked(2).mapIndexed { index, pair ->
            CareerFixture("cup", 1, 2, pair[0], pair[1])
        }
    }
    fun nextFixture(state: AlphaGameState): CareerFixture? = state.careerFixtures
        .filter { it.competitionId == state.activeCompetitionId && !it.played && (it.home == state.clubName || it.away == state.clubName) }
        .minWithOrNull(compareBy<CareerFixture> { it.matchDay }.thenBy { it.round })
    fun opponentStrength(name: String): Double = clubs.firstOrNull { it.name == name }?.strength?.toDouble() ?: 65.0
    private fun poisson(lambda: Double): Int {
        val limit = kotlin.math.exp(-lambda)
        var product = 1.0
        var count = 0
        do {
            count++
            product *= Random.nextDouble()
        } while (product > limit && count < 10)
        return (count - 1).coerceIn(0, 6)
    }
    fun recordResult(state: AlphaGameState, fixture: CareerFixture, homeGoals: Int, awayGoals: Int): AlphaGameState {
        val penaltyWinner = if (fixture.competitionId == "cup" && homeGoals == awayGoals) listOf(fixture.home, fixture.away).random() else null
        val revised = state.careerFixtures.map {
            if (it == fixture) it.copy(homeGoals = homeGoals, awayGoals = awayGoals, winnerOnPenalties = penaltyWinner) else it
        }
        var progressed = revised.toMutableList()
        if (fixture.competitionId == "league") {
            // Resolve the remaining matches of this league matchday so the table
            // reflects a complete round rather than only the user's fixture.
            progressed = progressed.map { match ->
                if (match.competitionId == "league" && match.matchDay == fixture.matchDay && !match.played) {
                    val homeStrength = opponentStrength(match.home)
                    val awayStrength = opponentStrength(match.away)
                    val homeLambda = (1.25 * kotlin.math.exp((homeStrength + 3.0 - awayStrength) / 24.0)).coerceIn(0.25, 3.0)
                    val awayLambda = (1.05 * kotlin.math.exp((awayStrength - homeStrength) / 25.0)).coerceIn(0.20, 2.8)
                    match.copy(homeGoals = poisson(homeLambda), awayGoals = poisson(awayLambda))
                } else match
            }.toMutableList()
        }
        if (fixture.competitionId == "cup") {
            progressed = progressed.map { tie ->
                if (tie.competitionId == "cup" && tie.round == fixture.round && !tie.played) {
                    val h = Random.nextInt(0, 4)
                    val a = Random.nextInt(0, 4)
                    val draw = h == a
                    tie.copy(homeGoals = h, awayGoals = a, winnerOnPenalties = if (draw) listOf(tie.home, tie.away).random() else null)
                } else tie
            }.toMutableList()
            val sameRound = progressed.filter { it.competitionId == "cup" && it.round == fixture.round }
            if (sameRound.all { it.played }) {
                val winners = sameRound.map { tie ->
                    tie.winnerOnPenalties ?: if ((tie.homeGoals ?: 0) > (tie.awayGoals ?: 0)) tie.home else tie.away
                }
                if (winners.size > 1) {
                    val nextRound = fixture.round + 1
                    if (progressed.none { it.competitionId == "cup" && it.round == nextRound }) {
                        winners.chunked(2).filter { it.size == 2 }.forEach { pair ->
                            progressed += CareerFixture("cup", nextRound, fixture.matchDay + 2, pair[0], pair[1])
                        }
                    }
                }
            }
        }
        return state.copy(careerFixtures = progressed, seasonWeek = maxOf(state.seasonWeek, fixture.matchDay + 1))
    }
    fun table(state: AlphaGameState, competitionId: String): List<LeagueStanding> {
        val rows = state.careerFixtures.filter { it.competitionId == competitionId && it.played }
        val imported = rows.map { ImportedFixture(competitionId, it.round.toString(), it.matchDay.toString(), it.home, it.away, it.homeGoals, it.awayGoals) }
        val calculated = StandingsCalculator.calculate(imported, competitionId)
        val teams = state.careerFixtures.filter { it.competitionId == competitionId }.flatMap { listOf(it.home, it.away) }.distinct()
        return teams.map { team -> calculated.firstOrNull { it.team == team } ?: LeagueStanding(team, 0, 0, 0, 0, 0, 0, 0) }
            .sortedWith(compareByDescending<LeagueStanding> { it.points }.thenByDescending { it.wins }.thenByDescending { it.goalDifference }.thenByDescending { it.goalsFor }.thenBy { it.team })
    }
}
