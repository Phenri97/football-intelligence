package com.footballintelligence.app.domain

import kotlin.random.Random

/** Persisted state for a rival fixture that advances in lockstep with the managed club's match. */
data class ParallelFixtureState(
    val competitionId: String,
    val round: Int,
    val matchDay: Int,
    val home: String,
    val away: String,
    val homeStrength: Double,
    val awayStrength: Double,
    val minute: Int,
    val periodMinute: Int = 0,
    val phase: String = "FIRST_HALF",
    val homeGoals: Int = 0,
    val awayGoals: Int = 0,
    val seed: Int,
    val knockout: Boolean = false,
    val penaltyHomeScore: Int = 0,
    val penaltyAwayScore: Int = 0,
    val penaltyRoundsTaken: Int = 0,
    val winnerOnPenalties: String? = null,
    val finished: Boolean = false,
    val typedEvents: List<MatchEvent> = emptyList(),
    val ledgerState: MatchLedgerState? = null
)

object ParallelFixtureEngine {
    private fun simulationInput(match: ParallelFixtureState): MatchSimulationInput {
        val participants = buildList {
            repeat(11) { index ->
                add(MatchParticipant("home:${index + 1}", MatchSide.HOME,
                    "${match.home} • Atleta ${index + 1}", starter = true))
                add(MatchParticipant("away:${index + 1}", MatchSide.AWAY,
                    "${match.away} • Atleta ${index + 1}", starter = true))
            }
        }
        return MatchSimulationInput(
            fixtureId = "${match.competitionId}:${match.round}:${match.matchDay}:${match.home}:${match.away}",
            seed = match.seed.toLong(),
            homeClubId = match.home,
            awayClubId = match.away,
            participants = participants,
            rules = CompetitionMatchRules()
        )
    }

    private fun period(phase: String): MatchPeriod = when (phase) {
        "HALF_TIME" -> MatchPeriod.HALF_TIME
        "SECOND_HALF" -> MatchPeriod.SECOND_HALF
        "EXTRA_TIME_FIRST_HALF" -> MatchPeriod.EXTRA_TIME_FIRST_HALF
        "EXTRA_TIME_HALF_TIME" -> MatchPeriod.EXTRA_TIME_HALF_TIME
        "EXTRA_TIME_SECOND_HALF" -> MatchPeriod.EXTRA_TIME_SECOND_HALF
        "FINISHED" -> MatchPeriod.FINISHED
        else -> MatchPeriod.FIRST_HALF
    }

    fun displayTime(match: ParallelFixtureState): String = when (match.phase) {
        "HALF_TIME" -> if (match.periodMinute > 45) "45+" + (match.periodMinute - 45) + "'" else "INTERVALO"
        "EXTRA_TIME_BREAK" -> if (match.periodMinute > 45) "90+" + (match.periodMinute - 45) + "'" else "90'"
        "EXTRA_TIME_HALF_TIME" -> if (match.periodMinute > 15) "105+" + (match.periodMinute - 15) + "'" else "105'"
        "FINISHED" -> "FIM"
        "FIRST_HALF" -> if (match.periodMinute <= 45) match.periodMinute.toString() + "'" else "45+" + (match.periodMinute - 45) + "'"
        "SECOND_HALF" -> if (match.periodMinute <= 45) (45 + match.periodMinute).toString() + "'" else "90+" + (match.periodMinute - 45) + "'"
        "EXTRA_TIME_FIRST_HALF" -> if (match.periodMinute <= 15) (90 + match.periodMinute).toString() + "'" else "105+" + (match.periodMinute - 15) + "'"
        "EXTRA_TIME_SECOND_HALF" -> if (match.periodMinute <= 15) (105 + match.periodMinute).toString() + "'" else "120+" + (match.periodMinute - 15) + "'"
        else -> match.minute.toString() + "'"
    }

    fun start(fixture: CareerFixture, state: AlphaGameState): ParallelFixtureState =
        ParallelFixtureState(
            competitionId = fixture.competitionId,
            round = fixture.round,
            matchDay = fixture.matchDay,
            home = fixture.home,
            away = fixture.away,
            homeStrength = CareerSeasonEngine.opponentStrength(state, fixture.home),
            awayStrength = CareerSeasonEngine.opponentStrength(state, fixture.away),
            minute = 0,
            seed = (fixture.home.hashCode() * 31 + fixture.away.hashCode() * 17 + fixture.matchDay * 101 + fixture.round * 13).absoluteValueCompat(),
            knockout = fixture.competitionId == "cup"
        )

    fun advance(match: ParallelFixtureState): ParallelFixtureState {
        if (match.finished) return match
        if (match.phase == "PENALTIES") return resolveShootout(match)
        val active = when (match.phase) {
            "HALF_TIME" -> match.copy(phase = "SECOND_HALF", periodMinute = 0)
            "EXTRA_TIME_BREAK" -> match.copy(phase = "EXTRA_TIME_FIRST_HALF", periodMinute = 0)
            "EXTRA_TIME_HALF_TIME" -> match.copy(phase = "EXTRA_TIME_SECOND_HALF", periodMinute = 0)
            else -> match
        }
        val minute = active.minute + 1
        val periodMinute = active.periodMinute + 1
        val input = simulationInput(active)
        val ledger = active.ledgerState ?: MatchLedgerState.initial(input).copy(
            homeGoals = active.homeGoals,
            awayGoals = active.awayGoals,
            appliedEventIds = active.typedEvents.map { it.eventId }.toSet(),
            lastSequence = active.typedEvents.maxOfOrNull { it.sequence } ?: 0L,
            lastMinute = active.minute
        )
        val homeChance = (0.022 + (active.homeStrength - active.awayStrength) / 1900.0).coerceIn(0.006, 0.075)
        val awayChance = (0.020 + (active.awayStrength - active.homeStrength) / 1900.0).coerceIn(0.006, 0.075)
        val generated = SeededMatchEventGenerator.generate(
            input, ledger, minute, period(active.phase),
            MatchEventGenerationProfile(
                homeGoalProbability = homeChance,
                awayGoalProbability = awayChance,
                homeYellowProbability = 0.018,
                awayYellowProbability = 0.018,
                homeRedProbability = 0.001,
                awayRedProbability = 0.001,
                homeInjuryProbability = 0.002,
                awayInjuryProbability = 0.002,
                homePenaltyProbability = 0.001,
                awayPenaltyProbability = 0.001,
                homeCornerProbability = 0.035,
                awayCornerProbability = 0.035,
                homeFoulProbability = 0.10,
                awayFoulProbability = 0.10,
                homeShotProbability = 0.08,
                awayShotProbability = 0.08,
                homeShotOnTargetProbability = 0.42,
                awayShotOnTargetProbability = 0.40
            )
        )
        val reduction = generated?.let { MatchEventReducer.reduce(ledger, it, input) }
        val nextLedger = when (reduction) {
            is MatchEventReduction.Applied -> reduction.state
            else -> ledger.copy(lastMinute = minute)
        }
        val typedEvents = if (reduction is MatchEventReduction.Applied && generated != null) {
            active.typedEvents + generated
        } else active.typedEvents
        val homeGoals = nextLedger.homeGoals
        val awayGoals = nextLedger.awayGoals
        val limit = when (active.phase) {
            "FIRST_HALF" -> 47
            "SECOND_HALF" -> 49
            "EXTRA_TIME_FIRST_HALF", "EXTRA_TIME_SECOND_HALF" -> 16
            else -> 45
        }
        val nextPhase = when {
            periodMinute < limit -> active.phase
            active.phase == "FIRST_HALF" -> "HALF_TIME"
            active.phase == "SECOND_HALF" && active.knockout && homeGoals == awayGoals -> "EXTRA_TIME_BREAK"
            active.phase == "EXTRA_TIME_FIRST_HALF" -> "EXTRA_TIME_HALF_TIME"
            active.phase == "EXTRA_TIME_SECOND_HALF" && homeGoals == awayGoals -> "PENALTIES"
            else -> "FINISHED"
        }
        val next = active.copy(
            minute = minute,
            periodMinute = periodMinute,
            phase = nextPhase,
            homeGoals = homeGoals,
            awayGoals = awayGoals,
            seed = active.seed,
            finished = nextPhase == "FINISHED",
            typedEvents = typedEvents,
            ledgerState = nextLedger
        )
        return if (next.phase == "PENALTIES") resolveShootout(next) else next
    }

    private fun resolveShootout(match: ParallelFixtureState): ParallelFixtureState {
        var homeScore = 0
        var awayScore = 0
        var round = 0
        var winner: String? = null
        while (round < 30 && winner == null) {
            round++
            val random = Random(match.seed + round * 104729)
            val homeScored = random.nextDouble() < (0.72 + (match.homeStrength - 60.0) / 300.0).coerceIn(0.55, 0.90)
            val awayScored = random.nextDouble() < (0.72 + (match.awayStrength - 60.0) / 300.0).coerceIn(0.55, 0.90)
            if (homeScored) homeScore++
            if (awayScored) awayScore++
            val remaining = (5 - round).coerceAtLeast(0)
            val decided = if (round < 5) {
                homeScore > awayScore + remaining || awayScore > homeScore + remaining
            } else round >= 5 && homeScore != awayScore
            if (decided) winner = if (homeScore > awayScore) match.home else match.away
        }
        if (winner == null) winner = if (Random(match.seed + 999_983).nextBoolean()) match.home else match.away
        return match.copy(
            phase = "FINISHED",
            finished = true,
            penaltyHomeScore = homeScore,
            penaltyAwayScore = awayScore,
            penaltyRoundsTaken = round,
            winnerOnPenalties = winner
        )
    }

    private fun Int.absoluteValueCompat(): Int = if (this == Int.MIN_VALUE) Int.MAX_VALUE else kotlin.math.abs(this)
}
