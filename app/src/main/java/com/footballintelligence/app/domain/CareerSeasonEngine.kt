package com.footballintelligence.app.domain

import kotlin.random.Random

object CareerSeasonEngine {
    // Club identities come from the 2027 catalog. Strength and budget are explicitly
    // gameplay estimates, not official ratings or financial statements.
    val clubs: List<ClubOption> = Brazil2027Data.clubs.map { record ->
        val base = when (record.division) { "A" -> 76; "B" -> 66; "C" -> 58; else -> 50 }
        val variation = (record.name.hashCode().toLong().and(0x7fffffffL) % 9L).toInt() - 4
        val budget = when (record.division) { "A" -> 18_000_000L; "B" -> 8_000_000L; "C" -> 3_500_000L; else -> 1_200_000L }
        // Stadium capacities are gameplay estimates until a verified capacity dataset is integrated.
        val stadium = when (record.division) { "A" -> 32_000; "B" -> 20_000; "C" -> 12_000; else -> 8_000 }
        ClubOption(record.name, (base + variation).coerceIn(40, 88), budget, stadium)
    }

    val rules = mapOf(
        "league" to CompetitionRules("Campeonato Brasileiro • Modo carreira", "Formato conforme divisão selecionada", promotionPlaces = 0, relegationPlaces = 4,
            rulesSummary = "Modo carreira: Série A e B em turno e returno; Série C em turno único; Série D em grupo regional simulado de seis clubes. Ao fim da temporada: A rebaixa quatro; B promove quatro e rebaixa quatro; C promove quatro e rebaixa quatro; D promove quatro. Formatos simplificados de carreira, não substituem os regulamentos oficiais. O catálogo de clubes parte da base 2027 e as temporadas seguintes são simulações. Ratings e orçamento são estimativas do motor."),
        "cup" to CompetitionRules("Copa da Divisão (simulada)", "Eliminatória • jogo único", promotionPlaces = 0, relegationPlaces = 0,
            rulesSummary = "Copa paralela simulada com clubes da mesma divisão. Não representa a Copa do Brasil oficial, que possui 128 classificados e fases de entrada distintas."),
        BrazilCupCareerEngine.competitionId to CompetitionRules("Copa do Brasil 2027", "128 clubes • nove fases • jogos únicos e ida/volta", promotionPlaces = 0, relegationPlaces = 0,
            rulesSummary = "Estrutura e fases de entrada baseadas no REC da CBF 2027. Sorteios e resultados são simulados pelo jogo; a participação dos clubes está sujeita à confirmação.")
    )

    private fun divisionOf(clubName: String): String = Brazil2027Data.club(clubName)?.division ?: "D"
    private fun regionOf(state: String): String = when (state) {
        "AC", "AP", "AM", "PA", "RO", "RR", "TO" -> "NORTE"
        "AL", "BA", "CE", "MA", "PB", "PE", "PI", "RN", "SE" -> "NORDESTE"
        "DF", "GO", "MS", "MT" -> "CENTRO-OESTE"
        "ES", "MG", "RJ", "SP" -> "SUDESTE"
        "PR", "RS", "SC" -> "SUL"
        else -> "INDEFINIDA"
    }

    fun createLeague(userClub: String, divisionOverride: String? = null): List<CareerFixture> {
        val division = divisionOverride ?: divisionOf(userClub)
        val selected = if (division == "D") {
            // REC 2027 da Série D ainda não publicado: grupo regional é explicitamente simulado.
            val state = Brazil2027Data.club(userClub)?.state.orEmpty()
            val region = regionOf(state)
            val allD = Brazil2027Data.divisionClubs("D")
            val sameRegion = allD.filter { regionOf(it.state) == region }
            val candidates = (sameRegion + allD.filter { regionOf(it.state) != region })
                .distinctBy { it.name }
            if (userClub in candidates.map { it.name }) candidates.map { it.name }.take(6)
            else (listOf(userClub) + candidates.map { it.name }.filterNot { it == userClub }).take(6)
        } else {
            val pool = Brazil2027Data.divisionClubs(division).map { it.name }
            if (userClub in pool) pool else (listOf(userClub) + pool.filterNot { it == userClub }).take(if (division == "C") 24 else 20)
        }
        val teams = selected.distinct().toMutableList()
        if (teams.size % 2 != 0) teams.add("BYE")
        val n = teams.size
        val fixtures = mutableListOf<CareerFixture>()
        var rotation = teams.toList()
        val doubleRound = division == "A" || division == "B" || division == "D"
        repeat(n - 1) { index ->
            val round = index + 1
            for (i in 0 until n / 2) {
                val first = rotation[i]
                val second = rotation[n - 1 - i]
                if (first != "BYE" && second != "BYE") {
                    val home = if (round % 2 == 0) second else first
                    val away = if (round % 2 == 0) first else second
                    fixtures += CareerFixture("league", round, round, home, away)
                    if (doubleRound) fixtures += CareerFixture("league", round + n - 1, round + n - 1, away, home)
                }
            }
            rotation = listOf(rotation.first()) + listOf(rotation.last()) + rotation.subList(1, n - 1)
        }
        return fixtures.sortedBy { it.matchDay }
    }

    /** Builds a deterministic local league from one imported country/division cohort. */
    fun createImportedLeague(
        userClub: String,
        importedClubNames: List<String>,
        twoRounds: Boolean = true
    ): List<CareerFixture> {
        val teams = (listOf(userClub) + importedClubNames.filter { it.isNotBlank() && it != userClub })
            .distinct().take(32).toMutableList()
        if (teams.size < 2) return emptyList()
        if (teams.size % 2 != 0) teams.add("BYE")
        val count = teams.size
        val fixtures = mutableListOf<CareerFixture>()
        var rotation = teams.toList()
        repeat(count - 1) { index ->
            val round = index + 1
            for (slot in 0 until count / 2) {
                val first = rotation[slot]
                val second = rotation[count - 1 - slot]
                if (first != "BYE" && second != "BYE") {
                    val home = if (round % 2 == 0) second else first
                    val away = if (round % 2 == 0) first else second
                    fixtures += CareerFixture("league", round, round, home, away)
                    if (twoRounds) fixtures += CareerFixture("league", round + count - 1, round + count - 1, away, home)
                }
            }
            rotation = listOf(rotation.first()) + listOf(rotation.last()) + rotation.subList(1, count - 1)
        }
        return fixtures.sortedBy { it.matchDay }
    }

    fun createCup(userClub: String, divisionOverride: String? = null): List<CareerFixture> {
        val division = divisionOverride ?: divisionOf(userClub)
        val pool = Brazil2027Data.divisionClubs(division).map { it.name }.filterNot { it == userClub }
        val teams = (listOf(userClub) + pool).distinct().take(8)
        return teams.chunked(2).map { pair ->
            CareerFixture("cup", 1, 2, pair[0], pair[1])
        }
    }

    /** Earliest unplayed fixture; the selected competition breaks ties on the same matchday. */
    fun nextClubFixture(state: AlphaGameState): CareerFixture? =
        state.careerFixtures.filter {
            !it.played && (it.home == state.clubName || it.away == state.clubName)
        }.minWithOrNull(
            compareBy<CareerFixture> { it.matchDay }
                .thenBy { if (it.competitionId == state.activeCompetitionId) 0 else 1 }
                .thenBy { it.round }
        )

    /** Respects the selected competition, but never looks past an earlier matchday in another competition. */
    fun nextFixture(state: AlphaGameState): CareerFixture? {
        val nextMatchDay = nextClubFixture(state)?.matchDay ?: return null
        return state.careerFixtures.filter {
            !it.played && (it.home == state.clubName || it.away == state.clubName) &&
                it.competitionId == state.activeCompetitionId && it.matchDay == nextMatchDay
        }.minWithOrNull(compareBy<CareerFixture> { it.round }.thenBy { it.competitionId })
    }

    fun opponentStrength(name: String): Double = clubs.firstOrNull { it.name == name }?.strength?.toDouble() ?: 50.0
    fun opponentStrength(state: AlphaGameState, name: String): Double =
        state.rivalClubs.firstOrNull { it.name == name }?.strength?.toDouble() ?: opponentStrength(name)

    private fun poisson(lambda: Double): Int {
        val limit = kotlin.math.exp(-lambda)
        var product = 1.0
        var count = 0
        do { count++; product *= Random.nextDouble() } while (product > limit && count < 10)
        return (count - 1).coerceIn(0, 6)
    }

    /** Converts the live engine's club-relative score into the fixture's home/away orientation. */
    fun recordRivalFixtureResult(state: AlphaGameState, live: ParallelFixtureState): AlphaGameState {
        val fixture = state.careerFixtures.firstOrNull {
            it.competitionId == live.competitionId && it.round == live.round &&
                it.matchDay == live.matchDay && it.home == live.home && it.away == live.away
        } ?: return state
        if (fixture.played || !live.finished) return state
        val revised = state.careerFixtures.map {
            if (it == fixture) it.copy(
                homeGoals = live.homeGoals,
                awayGoals = live.awayGoals,
                winnerOnPenalties = live.winnerOnPenalties
            ) else it
        }.toMutableList()
        if (fixture.competitionId == "cup") {
            val sameRound = revised.filter { it.competitionId == "cup" && it.round == fixture.round }
            if (sameRound.isNotEmpty() && sameRound.all { it.played }) {
                val winners = sameRound.map { tie ->
                    tie.winnerOnPenalties ?: if ((tie.homeGoals ?: 0) > (tie.awayGoals ?: 0)) tie.home else tie.away
                }
                if (winners.size > 1) {
                    val nextRound = fixture.round + 1
                    if (revised.none { it.competitionId == "cup" && it.round == nextRound }) {
                        winners.chunked(2).filter { it.size == 2 }.forEach { pair ->
                            revised += CareerFixture("cup", nextRound, fixture.matchDay + 2, pair[0], pair[1])
                        }
                    }
                }
            }
        }
        return state.copy(careerFixtures = revised)
    }

    fun recordClubResult(state: AlphaGameState, fixture: CareerFixture, clubName: String, clubGoals: Int, opponentGoals: Int, penaltyWinner: String? = null): AlphaGameState {
        require(fixture.home == clubName || fixture.away == clubName) {
            "The fixture does not belong to the managed club."
        }
        return if (fixture.home == clubName) recordResult(state, fixture, clubGoals, opponentGoals, penaltyWinner)
        else recordResult(state, fixture, opponentGoals, clubGoals, penaltyWinner)
    }

    fun recordResult(state: AlphaGameState, fixture: CareerFixture, homeGoals: Int, awayGoals: Int, penaltyWinner: String? = null): AlphaGameState {
        if (fixture.played || state.careerFixtures.none { it == fixture && !it.played }) return state
        val requiresSingleMatchPenalties = fixture.competitionId == "cup" ||
            (fixture.competitionId == BrazilCupCareerEngine.competitionId &&
                BrazilCup2027Engine.legsPerTie(fixture.round) == 1)
        val resolvedPenaltyWinner = penaltyWinner ?: if (requiresSingleMatchPenalties && homeGoals == awayGoals)
            listOf(fixture.home, fixture.away).random() else null
        val revised = state.careerFixtures.map {
            if (it == fixture) it.copy(homeGoals = homeGoals, awayGoals = awayGoals, winnerOnPenalties = resolvedPenaltyWinner) else it
        }
        var progressed = revised.toMutableList()
        if (fixture.competitionId == "league") {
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
                    val h = Random.nextInt(0, 4); val a = Random.nextInt(0, 4); val draw = h == a
                    tie.copy(homeGoals = h, awayGoals = a, winnerOnPenalties = if (draw) listOf(tie.home, tie.away).random() else null)
                } else tie
            }.toMutableList()
            val sameRound = progressed.filter { it.competitionId == "cup" && it.round == fixture.round }
            if (sameRound.all { it.played }) {
                val winners = sameRound.map { tie -> tie.winnerOnPenalties ?: if ((tie.homeGoals ?: 0) > (tie.awayGoals ?: 0)) tie.home else tie.away }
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
        val nextWeek = maxOf(state.seasonWeek, fixture.matchDay + 1)
        val weeksElapsed = nextWeek - state.seasonWeek
        val clubGoals = if (fixture.home == state.clubName) homeGoals else awayGoals
        val opponentGoals = if (fixture.home == state.clubName) awayGoals else homeGoals
        val pointsEarned = if (fixture.competitionId == "league") {
            when {
                clubGoals > opponentGoals -> 3
                clubGoals == opponentGoals -> 1
                else -> 0
            }
        } else 0
        val matchUpdated = if (fixture.competitionId == "league") state.copy(
            points = state.points + pointsEarned,
            played = state.played + 1,
            wins = state.wins + if (pointsEarned == 3) 1 else 0,
            draws = state.draws + if (pointsEarned == 1) 1 else 0,
            losses = state.losses + if (pointsEarned == 0) 1 else 0,
            goalsFor = state.goalsFor + clubGoals,
            goalsAgainst = state.goalsAgainst + opponentGoals,
            morale = (state.morale + if (pointsEarned == 3) 3 else if (pointsEarned == 1) 1 else -3).coerceIn(20, 99)
        ) else state
        val settled = MatchdayFinanceEngine.settle(
            matchUpdated,
            isHome = fixture.home == state.clubName && !fixture.neutralVenue,
            opponentStrength = opponentStrength(if (fixture.home == state.clubName) fixture.away else fixture.home),
            weeksElapsed = weeksElapsed,
            competitionId = fixture.competitionId,
            phase = fixture.round,
            opponentName = if (fixture.home == state.clubName) fixture.away else fixture.home,
            neutralVenue = fixture.neutralVenue
        )
        val advancedCalendar = CareerWeekEngine.advance(settled.first, weeksElapsed)
        val recordedUserFixture = progressed.firstOrNull {
            it.competitionId == fixture.competitionId && it.round == fixture.round &&
                it.home == fixture.home && it.away == fixture.away
        }
        val penaltyReport = recordedUserFixture?.winnerOnPenalties?.let { winner ->
            "\\nPÊNALTIS: $winner venceu a disputa e avançou."
        }.orEmpty()
        val updatedState = advancedCalendar.copy(
            careerFixtures = progressed,
            seasonWeek = nextWeek,
            lastMatchReport = advancedCalendar.lastMatchReport + "\\n" + settled.second + penaltyReport
        )
        return if (fixture.competitionId == BrazilCupCareerEngine.competitionId) {
            BrazilCupCareerEngine.afterResult(updatedState, fixture.round)
        } else updatedState
    }

    fun isSeasonComplete(state: AlphaGameState): Boolean {
        val league = state.careerFixtures.filter { it.competitionId == "league" }
        val clubLeagueFixtures = league.filter { it.home == state.clubName || it.away == state.clubName }
        val cup = state.careerFixtures.filter { it.competitionId == "cup" }
        val clubCupFixtures = cup.filter { it.home == state.clubName || it.away == state.clubName }
        val simulatedCupComplete = cup.isEmpty() || (clubCupFixtures.isNotEmpty() && clubCupFixtures.all { it.played })
        val brazilCup = state.careerFixtures.filter { it.competitionId == BrazilCupCareerEngine.competitionId }
        val brazilCupComplete = brazilCup.isEmpty() || brazilCup.all { it.played }
        val cupComplete = simulatedCupComplete && brazilCupComplete
        // A corrupted or incomplete save must not finish a season based only on other clubs' results.
        return league.isNotEmpty() && clubLeagueFixtures.isNotEmpty() &&
            league.all { it.played } && cupComplete && state.activeMatch == null
    }

    fun finishSeason(state: AlphaGameState): Pair<AlphaGameState, String> {
        if (state.activeMatch != null) return state to "Encerre a partida atual antes de finalizar a temporada."
        if (!isSeasonComplete(state)) return state to "Temporada ainda não concluída. Finalize todas as partidas da liga e da copa."
        val standings = table(state, "league")
        val position = standings.indexOfFirst { it.team == state.clubName } + 1
        val currentDivision = state.careerDivision.ifBlank { divisionOf(state.clubName) }
        val globalCareer = currentDivision.startsWith("GLOBAL-")
        val nextDivision = if (globalCareer) currentDivision else when (currentDivision) {
            "A" -> if (position >= 17) "B" else "A"
            "B" -> when { position in 1..4 -> "A"; position >= 17 -> "C"; else -> "B" }
            "C" -> when { position in 1..4 -> "B"; position >= 21 -> "D"; else -> "C" }
            else -> if (position in 1..4) "C" else "D"
        }
        val movement = if (globalCareer) "permaneceu na liga nacional simulada" else when {
            nextDivision == currentDivision -> "permaneceu na Série $currentDivision"
            nextDivision < currentDivision -> "conquistou o acesso à Série $nextDivision"
            else -> "foi rebaixado para a Série $nextDivision"
        }
        val clubStanding = standings.firstOrNull { it.team == state.clubName }
        val brazilCupFixtures = state.careerFixtures.filter { it.competitionId == BrazilCupCareerEngine.competitionId }
        val outcomeCompetitionId = if (brazilCupFixtures.isNotEmpty()) BrazilCupCareerEngine.competitionId else "cup"
        val userCupFixtures = state.careerFixtures.filter {
            it.competitionId == outcomeCompetitionId && (it.home == state.clubName || it.away == state.clubName)
        }
        val cupFinalRound = state.careerFixtures.filter { it.competitionId == outcomeCompetitionId }.maxOfOrNull { it.round } ?: 0
        val userLastCup = userCupFixtures.maxByOrNull { it.round }
        val userWonCupFinal = userLastCup != null && userLastCup.round == cupFinalRound && (
            userLastCup.winnerOnPenalties == state.clubName ||
                (userLastCup.winnerOnPenalties == null && (
                    if (userLastCup.home == state.clubName) (userLastCup.homeGoals ?: 0) > (userLastCup.awayGoals ?: 0)
                    else (userLastCup.awayGoals ?: 0) > (userLastCup.homeGoals ?: 0)
                ))
            )
        val cupOutcome = when {
            userLastCup == null -> "Sem participação"
            userWonCupFinal -> "Campeão"
            userLastCup.round == cupFinalRound -> "Vice-campeão"
            outcomeCompetitionId == BrazilCupCareerEngine.competitionId ->
                "Eliminado na fase ${userLastCup.round}"
            userLastCup.round == 1 -> "Eliminado nas quartas"
            userLastCup.round == 2 -> "Eliminado na semifinal"
            else -> "Eliminado"
        }
        val seasonRecord = SeasonRecord(
            state.seasonYear, state.clubName, currentDivision, position,
            clubStanding?.points ?: state.points, clubStanding?.wins ?: state.wins,
            clubStanding?.draws ?: state.draws, clubStanding?.losses ?: state.losses,
            clubStanding?.goalsFor ?: state.goalsFor, clubStanding?.goalsAgainst ?: state.goalsAgainst,
            cupOutcome, movement
        )
        val newFixtures = if (globalCareer) {
            val leagueTeams = state.careerLeagueTeams.ifEmpty {
                state.careerFixtures.filter { it.competitionId == "league" }
                    .flatMap { listOf(it.home, it.away) }.distinct()
            }
            createImportedLeague(state.clubName, leagueTeams, state.careerLeagueTwoRounds)
        } else {
            createLeague(state.clubName, nextDivision) + createCup(state.clubName, nextDivision)
        }
        val revisedPlayers = state.players.map { player ->
            player.copy(appearances = 0, goals = 0, assists = 0, averageMatchRating = 6.5,
                minutesPlayedSeason = 0, yellowCardsSeason = 0, redCardsSeason = 0, suspensionMatches = 0,
                brazilCupYellowCards = 0, brazilCupSuspensionMatches = 0)
        }
        val reputationChange = when {
            nextDivision != currentDivision && nextDivision < currentDivision -> 6
            nextDivision != currentDivision -> -7
            position <= 4 -> 4
            position >= standings.size - 3 -> -3
            else -> 1
        }
        val updated = state.copy(
            points = 0, played = 0, wins = 0, draws = 0, losses = 0, goalsFor = 0, goalsAgainst = 0,
            morale = (state.morale + if (reputationChange > 0) 3 else -3).coerceIn(20, 99),
            players = revisedPlayers, seasonYear = state.seasonYear + 1, careerFixtures = newFixtures,
            careerDivision = nextDivision, activeCompetitionId = "league", seasonWeek = 1,
            seasonHistory = (state.seasonHistory + seasonRecord).takeLast(30),
            managerReputation = (state.managerReputation + reputationChange).coerceIn(0, 100),
            boardConfidence = (state.boardConfidence + reputationChange * 2).coerceIn(0, 100),
            incomingBids = emptyList(), activeMatch = null,
            transferListings = emptyList(), transferMarketInitialized = false, freeAgentsInitialized = false,
            lastMatchReport = "TEMPORADA ${state.seasonYear} ENCERRADA\\nPosição: ${position}º lugar\\nO clube $movement.\\nA temporada ${state.seasonYear + 1} está pronta.",
            managerInbox = (listOf("Temporada ${state.seasonYear} encerrada: ${position}º lugar; o clube $movement.") + state.managerInbox).take(30)
        )
        return updated to "Temporada encerrada: ${position}º lugar. O clube $movement. Nova temporada ${updated.seasonYear} iniciada."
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
