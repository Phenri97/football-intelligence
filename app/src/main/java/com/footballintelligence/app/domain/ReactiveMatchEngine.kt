package com.footballintelligence.app.domain

import kotlin.random.Random
import kotlin.math.abs

data class LiveMatchEvent(
    val minute: Int,
    val kind: String,
    val description: String,
    val playerName: String? = null,
    val assistName: String? = null,
    val period: MatchPeriod? = null
)

/** Returns a club-relative headline; HOME event kinds always refer to the managed club, not the stadium venue. */
fun LiveMatchEvent.notificationHeadline(): String = when (kind) {
    "GOAL_HOME" -> "GOL DO SEU TIME"
    "GOAL_AWAY" -> "GOL DO ADVERSÁRIO"
    "RED_HOME" -> "EXPULSÃO NO SEU TIME"
    "RED_AWAY" -> "EXPULSÃO DO ADVERSÁRIO"
    "INJURY" -> "ATENDIMENTO MÉDICO"
    "SUBSTITUTION" -> "SUBSTITUIÇÃO REALIZADA"
    "YELLOW_HOME" -> "AMARELO PARA SEU TIME"
    "YELLOW_AWAY" -> "AMARELO PARA O ADVERSÁRIO"
    "INJURY_AWAY" -> "ATENDIMENTO MÉDICO DO ADVERSÁRIO"
    "MATCH_ABANDONED" -> "PARTIDA ABANDONADA"
    "PENALTY_SHOOTOUT" -> "DECISÃO POR PÊNALTIS"
    "PENALTY_HOME" -> "PÊNALTI PARA SEU TIME"
    "PENALTY_AWAY" -> "PÊNALTI PARA O ADVERSÁRIO"
    "CHANCE_HOME" -> "CHANCE DE GOL DO SEU TIME"
    "TACTICAL_SHIFT_AWAY" -> "AJUSTE TÁTICO DO ADVERSÁRIO"
    else -> ""
}
/** Formats all unseen high-priority events in order, including multiple events added in one simulation tick. */
fun matchEventAlertMessages(events: List<LiveMatchEvent>, fromIndex: Int): List<String> =
    events.drop(fromIndex.coerceIn(0, events.size)).mapNotNull { event ->
        event.notificationHeadline().takeIf { it.isNotBlank() }?.let { "$it • ${event.description}" }
    }
data class MatchSubstitutionRequest(val outgoing: String, val incoming: String)
data class LiveMatchState(
    val opponent: String, val opponentStrength: Double, val home: Boolean,
    val minute: Int = 0, val homeGoals: Int = 0, val awayGoals: Int = 0,
    val homeRedCards: Int = 0, val awayRedCards: Int = 0,
    val events: List<LiveMatchEvent> = emptyList(), val seed: Int = 73421,
    val finished: Boolean = false,
    val phase: String = "FIRST_HALF", val periodMinute: Int = 0, val knockout: Boolean = false,
    val extraTimeAdditionalSubstitution: Boolean = true, val activeLineup: List<String> = emptyList(), val substitutedOutNames: List<String> = emptyList(),
    val isStoppage: Boolean = false, val pendingSubstitutions: List<MatchSubstitutionRequest> = emptyList(),
    val substitutionWindowsUsed: Int = 0, val lastSubstitutionWindowMinute: Int = -1, val penaltyClubScore: Int = 0, val penaltyOpponentScore: Int = 0,
    val penaltyRoundsTaken: Int = 0, val penaltyHistory: List<String> = emptyList(),
    val substitutionsUsed: Int = 0,
    val participants: List<String> = emptyList(),
    val opponentLineup: List<String> = emptyList(),
    val matchRules: CompetitionMatchRules = CompetitionMatchRules(),
    val opponentDismissedNames: List<String> = emptyList(),
    val opponentYellowCards: Map<String, Int> = emptyMap(),
    val abandonmentPending: Boolean = false,
    val abandonedTeam: String = "",
    val clubShots: Int = 0,
    val opponentShots: Int = 0,
    val clubShotsOnTarget: Int = 0,
    val opponentShotsOnTarget: Int = 0,
    val clubPossessionMinutes: Int = 0,
    val opponentPossessionMinutes: Int = 0,
    val clubCorners: Int = 0,
    val opponentCorners: Int = 0,
    val clubFouls: Int = 0,
    val opponentFouls: Int = 0,
    val playerMinutes: Map<String, Int> = emptyMap(),
    val aggregateClubGoals: Int = 0,
    val aggregateOpponentGoals: Int = 0,
    val opponentApproach: String = "Equilibrada",
    val opponentPressing: Int = 50,
    val opponentCoachNote: String = "",
    val typedFixtureId: String = "",
    val typedSeed: Long = seed.toLong(),
    val typedEventCursor: Int = -1,
    val typedEvents: List<MatchEvent> = emptyList(),
    val typedLedgerState: MatchLedgerState? = null
)

/** Incremental offline simulation: kickoff starts at 0-0; each advance resolves one minute. */
object ReactiveMatchEngine {
    private fun Player.isEligibleFor(team: AlphaGameState): Boolean =
        injuryDays <= 0 && suspensionMatches <= 0 &&
            (team.activeCompetitionId != BrazilCupCareerEngine.competitionId || brazilCupSuspensionMatches <= 0) &&
            fitness >= 40

    /** Positive values represent an advantage for the managed club; negative values represent a disadvantage. */
    fun redCardAttackEdge(match: LiveMatchState): Double =
        match.awayRedCards * 9.0 - match.homeRedCards * 9.0

    /** Players dismissed during the live match cannot be replaced as if they were still on the pitch. */
    fun substitutionEligibleStarters(match: LiveMatchState, team: AlphaGameState): List<Player> {
        val dismissedNames = match.events.asSequence()
            .filter { it.kind == "RED_HOME" }
            .mapNotNull { it.playerName }
            .toSet()
        val injuredNames = match.events.asSequence()
            .filter { it.kind == "INJURY" }
            .mapNotNull { it.playerName }
            .toSet()
        val activeLineup = match.activeLineup.ifEmpty { team.startingLineup }
        return team.players.filter { player ->
            player.name in activeLineup &&
                player.name !in dismissedNames &&
                player.name !in injuredNames &&
                player.isEligibleFor(team)
        }
    }

    fun tacticalAttackModifier(approach: String): Double = when (approach) {
        "Ofensiva" -> 5.0
        "Defensiva" -> -4.0
        "Contra-ataque" -> 1.5
        else -> 0.0
    }

    /** Risk transferred to the opponent's chances by the managed club's tactical posture. */
    fun tacticalRiskModifier(approach: String): Double = when (approach) {
        "Ofensiva" -> 0.006
        "Defensiva" -> -0.006
        "Contra-ataque" -> -0.002
        else -> 0.0
    }

    fun injuryRisk(team: AlphaGameState): Double =
        ((0.004 + team.pressingIntensity / 10_000.0) /
            (1.0 + team.medicalCenterLevel * 0.18) /
            (1.0 + team.pitchQualityLevel * 0.12)).coerceAtLeast(0.001)

    fun homePitchBonus(team: AlphaGameState, isHome: Boolean): Double =
        if (isHome) team.pitchQualityLevel.coerceIn(0, 5) * 0.002 else 0.0

    /** Measures whether the selected eleven actually fit the chosen formation. */
    fun formationFitScore(team: AlphaGameState): Int {
        val lines = team.formation.split("-").mapNotNull { it.toIntOrNull() }
        if (lines.size < 3 || lines.any { it <= 0 }) return 100
        val available = team.players.filter { it.isEligibleFor(team) }
        val starters = available.filter { it.name in team.startingLineup }.ifEmpty { available.take(11) }.take(11)
        val goalkeepers = starters.count { PlayerPositionClassifier.group(it.position) == "GOL" }
        val defenders = starters.count { PlayerPositionClassifier.group(it.position) == "DEF" }
        val midfielders = starters.count { PlayerPositionClassifier.group(it.position) == "MID" }
        val forwards = starters.count { PlayerPositionClassifier.group(it.position) == "ATT" }
        val expectedDefenders = lines.first()
        val expectedForwards = lines.last()
        val expectedMidfielders = lines.drop(1).dropLast(1).sum()
        val deviation = abs(goalkeepers - 1) * 2 + abs(defenders - expectedDefenders) +
            abs(midfielders - expectedMidfielders) + abs(forwards - expectedForwards) +
            abs(starters.size - 11)
        return (100 - deviation * 8).coerceIn(35, 100)
    }

    fun start(
        opponent: String, opponentStrength: Double, home: Boolean, seed: Int = 73421,
        knockout: Boolean = false, startingLineup: List<String> = emptyList(),
        aggregateClubGoals: Int = 0, aggregateOpponentGoals: Int = 0,
        opponentLineup: List<String> = emptyList(),
        matchRules: CompetitionMatchRules = CompetitionMatchRules()
    ) = LiveMatchState(opponent, opponentStrength, home, seed = seed, knockout = knockout,
        activeLineup = startingLineup,
        opponentLineup = opponentLineup.distinct().take(11).ifEmpty {
            (1..11).map { "$opponent • Atleta $it" }
        },
        matchRules = matchRules,
        aggregateClubGoals = aggregateClubGoals.coerceAtLeast(0),
        aggregateOpponentGoals = aggregateOpponentGoals.coerceAtLeast(0))

    fun isAggregateLevel(match: LiveMatchState, clubGoals: Int, opponentGoals: Int): Boolean =
        clubGoals + match.aggregateClubGoals == opponentGoals + match.aggregateOpponentGoals

    fun displayTime(match: LiveMatchState): String = when (match.phase) {
        "HALF_TIME" -> if (match.periodMinute > 45) "45+" + (match.periodMinute - 45) + "'" else "INTERVALO"
        "EXTRA_TIME_BREAK" -> if (match.periodMinute > 45) "90+" + (match.periodMinute - 45) + "'" else "90'"
        "EXTRA_TIME_HALF_TIME" -> if (match.periodMinute > 15) "105+" + (match.periodMinute - 15) + "'" else "105'"
        "PENALTIES" -> "PÊNALTIS"
        "FINISHED" -> "FIM"
        "FIRST_HALF" -> if (match.periodMinute <= 45) match.periodMinute.toString() + "'" else "45+" + (match.periodMinute - 45) + "'"
        "SECOND_HALF" -> if (match.periodMinute <= 45) (45 + match.periodMinute).toString() + "'" else "90+" + (match.periodMinute - 45) + "'"
        "EXTRA_TIME_FIRST_HALF" -> if (match.periodMinute <= 15) (90 + match.periodMinute).toString() + "'" else "105+" + (match.periodMinute - 15) + "'"
        "EXTRA_TIME_SECOND_HALF" -> if (match.periodMinute <= 15) (105 + match.periodMinute).toString() + "'" else "120+" + (match.periodMinute - 15) + "'"
        else -> match.minute.toString() + "'"
    }

    private fun isInterval(phase: String) = phase in setOf("HALF_TIME", "EXTRA_TIME_BREAK", "EXTRA_TIME_HALF_TIME")

    private fun applySubstitution(match: LiveMatchState, outgoing: String, incoming: String, countWindow: Boolean): LiveMatchState {
        val lineup = match.activeLineup.toMutableList()
        val index = lineup.indexOf(outgoing)
        if (index < 0 || incoming in lineup) return match
        lineup[index] = incoming
        return match.copy(
            activeLineup = lineup, substitutedOutNames = (match.substitutedOutNames + outgoing).distinct(), substitutionsUsed = match.substitutionsUsed + 1,
            substitutionWindowsUsed = match.substitutionWindowsUsed + (if (countWindow && match.lastSubstitutionWindowMinute != match.minute) 1 else 0),
            lastSubstitutionWindowMinute = if (countWindow) match.minute else match.lastSubstitutionWindowMinute,
            participants = (match.participants + incoming).distinct(),
            events = match.events + LiveMatchEvent(
                match.minute, "SUBSTITUTION",
                "Substituição: " + outgoing + " saiu; " + incoming + " entrou.",
                incoming, outgoing,
                when (match.phase) {
                    "HALF_TIME" -> MatchPeriod.HALF_TIME
                    "EXTRA_TIME_BREAK" -> MatchPeriod.EXTRA_TIME_BREAK
                    "EXTRA_TIME_HALF_TIME" -> MatchPeriod.EXTRA_TIME_HALF_TIME
                    "EXTRA_TIME_FIRST_HALF" -> MatchPeriod.EXTRA_TIME_FIRST_HALF
                    "EXTRA_TIME_SECOND_HALF" -> MatchPeriod.EXTRA_TIME_SECOND_HALF
                    "SECOND_HALF" -> MatchPeriod.SECOND_HALF
                    else -> MatchPeriod.FIRST_HALF
                }
            ),
            pendingSubstitutions = match.pendingSubstitutions.filterNot { it.outgoing == outgoing && it.incoming == incoming }
        )
    }

    /** Open-play requests are queued and completed at the next stoppage; interval changes are immediate. */
    fun requestSubstitution(match: LiveMatchState, team: AlphaGameState, outgoing: String, incoming: String): Pair<LiveMatchState, String> {
        if (match.finished || match.phase in setOf("PENALTIES", "FINISHED")) return match to "A partida não aceita mais substituições."
        val lineup = match.activeLineup.ifEmpty { team.startingLineup }
        val sentOff = match.events.filter { it.kind == "RED_HOME" }.mapNotNull { it.playerName }.toSet()
        val injured = match.events.filter { it.kind == "INJURY" }.mapNotNull { it.playerName }.toSet()
        if (outgoing !in lineup || outgoing in sentOff) return match to "O atleta que sairá não está elegível em campo."
        if (incoming in lineup) return match to "O atleta escolhido já está em campo."
        if (incoming in match.substitutedOutNames) return match to "Um atleta já substituído não pode retornar à partida."
        val player = team.players.firstOrNull { it.name == incoming } ?: return match to "Atleta não encontrado."
        if (!player.isEligibleFor(team) || incoming in injured) return match to "O atleta escolhido não está apto."
        val extraTimePhase = match.phase in setOf("EXTRA_TIME_BREAK", "EXTRA_TIME_FIRST_HALF", "EXTRA_TIME_HALF_TIME", "EXTRA_TIME_SECOND_HALF")
        val extra = if (match.knockout && match.extraTimeAdditionalSubstitution && extraTimePhase)
            match.matchRules.extraTimeAdditionalSubstitutions else 0
        val maxSubs = match.matchRules.regulationSubstitutions + extra
        if (match.substitutionsUsed + match.pendingSubstitutions.size >= maxSubs) return match to "Limite de substituições atingido."
        if (match.pendingSubstitutions.any { it.outgoing == outgoing || it.incoming == incoming }) return match to "Já existe uma solicitação conflitante pendente."
        val interval = isInterval(match.phase)
        val maxWindows = match.matchRules.regulationSubstitutionWindows +
            if (extra > 0) match.matchRules.extraTimeAdditionalWindows else 0
        if (!interval && match.substitutionWindowsUsed >= maxWindows &&
            (!match.isStoppage || match.lastSubstitutionWindowMinute != match.minute)) {
            return match to "Todas as janelas de substituição permitidas já foram utilizadas."
        }
        val normalized = if (match.activeLineup.isEmpty()) match.copy(activeLineup = lineup) else match
        return if (interval || normalized.isStoppage) {
            applySubstitution(normalized, outgoing, incoming, !interval) to "Substituição realizada: " + outgoing + " saiu; " + incoming + " entrou."
        } else {
            normalized.copy(pendingSubstitutions = normalized.pendingSubstitutions + MatchSubstitutionRequest(outgoing, incoming)) to
                "Substituição solicitada. Será realizada na próxima paralisação."
        }
    }

    fun takePenaltyRound(match: LiveMatchState, team: AlphaGameState): LiveMatchState {
        if (match.phase != "PENALTIES" || match.finished) return match
        val round = match.penaltyRoundsTaken + 1
        val active = match.activeLineup.ifEmpty { team.startingLineup }
        val sentOff = match.events.filter { it.kind == "RED_HOME" }.mapNotNull { it.playerName }.toSet()
        val injured = match.events.filter { it.kind == "INJURY" }.mapNotNull { it.playerName }.toSet()
        val unavailable = sentOff + injured + match.substitutedOutNames
        val shooters = team.players.filter {
            it.name in active && it.name !in unavailable && it.isEligibleFor(team)
        }.sortedByDescending { it.rating }
        val shooter = shooters.getOrNull((round - 1) % shooters.size.coerceAtLeast(1))
        val random = Random(match.seed + round * 104729)
        val clubScored = random.nextDouble() < (0.72 + ((shooter?.rating ?: 60) - 60) / 300.0).coerceIn(0.55, 0.9)
        val opponentScored = random.nextDouble() < (0.72 + (match.opponentStrength - 60.0) / 300.0).coerceIn(0.55, 0.9)
        val clubScore = match.penaltyClubScore + (if (clubScored) 1 else 0)
        val opponentScore = match.penaltyOpponentScore + (if (opponentScored) 1 else 0)
        val remaining = (5 - round).coerceAtLeast(0)
        val decided = if (round < 5) clubScore > opponentScore + remaining || opponentScore > clubScore + remaining
            else round >= 5 && clubScore != opponentScore
        val line = "Cobrança " + round + ": " + (if (clubScored) "GOL" else "PERDEU") + " • adversário: " + (if (opponentScored) "GOL" else "PERDEU")
        return match.copy(
            penaltyClubScore = clubScore, penaltyOpponentScore = opponentScore, penaltyRoundsTaken = round,
            penaltyHistory = match.penaltyHistory + line,
            events = match.events + LiveMatchEvent(match.minute, "PENALTY_SHOOTOUT", line, shooter?.name),
            seed = match.seed + 1, finished = decided, phase = if (decided) "FINISHED" else "PENALTIES"
        )
    }

    fun advance(match: LiveMatchState, team: AlphaGameState): LiveMatchState {
        if (match.finished || match.phase in setOf("PENALTIES", "FINISHED")) return match
        var activeMatch = when (match.phase) {
            "HALF_TIME" -> match.copy(phase = "SECOND_HALF", periodMinute = 0, isStoppage = true)
            "EXTRA_TIME_BREAK" -> match.copy(phase = "EXTRA_TIME_FIRST_HALF", periodMinute = 0, isStoppage = true)
            "EXTRA_TIME_HALF_TIME" -> match.copy(phase = "EXTRA_TIME_SECOND_HALF", periodMinute = 0, isStoppage = true)
            else -> match
        }
        if (activeMatch.isStoppage && activeMatch.pendingSubstitutions.isNotEmpty()) {
            activeMatch.pendingSubstitutions.toList().forEach { request ->
                activeMatch = applySubstitution(activeMatch, request.outgoing, request.incoming, true)
            }
            activeMatch = activeMatch.copy(isStoppage = false)
        }
        val minute = activeMatch.minute + 1
        val periodMinute = activeMatch.periodMinute + 1
        val random = Random(activeMatch.seed + minute * 7919)
        val clockMinute = when (activeMatch.phase) {
            "FIRST_HALF" -> if (periodMinute <= 45) periodMinute.toString() else "45+" + (periodMinute - 45)
            "SECOND_HALF" -> if (periodMinute <= 45) (45 + periodMinute).toString() else "90+" + (periodMinute - 45)
            "EXTRA_TIME_FIRST_HALF" -> if (periodMinute <= 15) (90 + periodMinute).toString() else "105+" + (periodMinute - 15)
            "EXTRA_TIME_SECOND_HALF" -> if (periodMinute <= 15) (105 + periodMinute).toString() else "120+" + (periodMinute - 15)
            else -> minute.toString()
        }
        val available = team.players.filter { it.isEligibleFor(team) }
        val sentOffNames = activeMatch.events.filter { it.kind == "RED_HOME" }.mapNotNull { it.playerName }.toSet()
        val injuredNames = activeMatch.events.filter { it.kind == "INJURY" }.mapNotNull { it.playerName }.toSet()
        // Only use the bench as a fallback when no lineup was configured before kickoff.
        // If every starter is dismissed, do not silently field substitutes without a change.
        val effectiveLineup = activeMatch.activeLineup.ifEmpty { team.startingLineup }
        val starters = if (effectiveLineup.isNotEmpty()) {
            available.filter { it.name in effectiveLineup && it.name !in sentOffNames && it.name !in injuredNames }
        } else {
            available.filterNot { it.name in sentOffNames || it.name in injuredNames }.take(11)
        }
        val attackPool = starters.filter { PlayerPositionClassifier.group(it.position) in listOf("ATT", "MID") }.ifEmpty { starters }
        val averageRating = starters.map { it.rating * (0.7 + it.fitness / 330.0) }.average().takeIf { it.isFinite() } ?: 55.0
        val homeAdvantage = if (activeMatch.home) 2.8 else 0.0
        val tacticalAttack = tacticalAttackModifier(team.tacticalApproach)
        val tacticalRisk = tacticalRiskModifier(team.tacticalApproach)
        val pressingRisk = (team.pressingIntensity - 50) / 100.0
        val tacticalTeam = team.copy(startingLineup = effectiveLineup)
        val formationPenalty = (100 - formationFitScore(tacticalTeam)) / 10.0
        // The opponent coach reassesses score, time, relative strength and dismissals every minute.
        val opponentPlan = OpponentCoachAI.decide(activeMatch, team, averageRating)
        val attackEdge = averageRating + homeAdvantage + tacticalAttack - formationPenalty -
            activeMatch.opponentStrength + redCardAttackEdge(activeMatch)
        val goalChance = (0.018 + attackEdge / 1800.0 + pressingRisk * 0.012 -
            opponentPlan.defensiveModifier / 1600.0).coerceIn(0.006, 0.075)
        val opponentChance = (0.021 - attackEdge / 2200.0 + pressingRisk * 0.009 +
            formationPenalty / 700.0 + tacticalRisk + opponentPlan.attackModifier / 1900.0 +
            (opponentPlan.pressing - 50) / 8_000.0).coerceIn(0.006, 0.075)
        val events = activeMatch.events.toMutableList()
        if (opponentPlan.approach != activeMatch.opponentApproach ||
            kotlin.math.abs(opponentPlan.pressing - activeMatch.opponentPressing) >= 14) {
            events += LiveMatchEvent(minute, "TACTICAL_SHIFT_AWAY",
                "$clockMinute' ${activeMatch.opponent} ajusta para ${opponentPlan.approach.lowercase()} e pressão ${opponentPlan.pressing}/100. ${opponentPlan.reason}")
        }
        var homeGoals = activeMatch.homeGoals
        var awayGoals = activeMatch.awayGoals
        var homeReds = activeMatch.homeRedCards
        var awayReds = activeMatch.awayRedCards
        val opponentDismissed = activeMatch.opponentDismissedNames.toMutableSet()
        val opponentYellow = activeMatch.opponentYellowCards.toMutableMap()
        var clubShots = activeMatch.clubShots
        var opponentShots = activeMatch.opponentShots
        var clubShotsOnTarget = activeMatch.clubShotsOnTarget
        var opponentShotsOnTarget = activeMatch.opponentShotsOnTarget
        var clubPossessionMinutes = activeMatch.clubPossessionMinutes
        var opponentPossessionMinutes = activeMatch.opponentPossessionMinutes
        var clubCorners = activeMatch.clubCorners
        var opponentCorners = activeMatch.opponentCorners
        var clubFouls = activeMatch.clubFouls
        var opponentFouls = activeMatch.opponentFouls
        val pitchBonus = homePitchBonus(team, activeMatch.home)
        val possessionBias = ((averageRating - activeMatch.opponentStrength) / 250.0 +
            tacticalAttack / 200.0 + (team.pressingIntensity - 50) / 600.0 -
            (opponentPlan.pressing - 50) / 900.0 +
            pitchBonus + if (activeMatch.home) 0.025 else -0.025).coerceIn(-0.12, 0.12)
        if (random.nextDouble() < 0.5 + possessionBias) clubPossessionMinutes++ else opponentPossessionMinutes++
        val clubShotChance = (0.08 + attackEdge / 1800.0 + pitchBonus * 0.35 - opponentPlan.defensiveModifier / 900.0).coerceIn(0.04, 0.15)
        val opponentShotChance = (0.08 - attackEdge / 2200.0 + tacticalRisk + opponentPlan.attackModifier / 1100.0 +
            (opponentPlan.pressing - 50) / 5_000.0).coerceIn(0.04, 0.15)
        val (eventInput, eventLedger) = LiveMatchTypedEventBridge.generationContext(activeMatch, team)
        val managedSide = if (activeMatch.home) MatchSide.HOME else MatchSide.AWAY
        val opponentSide = if (activeMatch.home) MatchSide.AWAY else MatchSide.HOME
        val managedYellowProbability = 0.018
        val opponentYellowProbability = 0.018
        val managedRedProbability = 0.0018
        val opponentRedProbability = 0.0018
        val injuryProbability = injuryRisk(team).coerceIn(0.0, 0.04)
        val eventProfile = if (activeMatch.home) {
            MatchEventGenerationProfile(
                homeGoalProbability = goalChance,
                awayGoalProbability = opponentChance,
                homeYellowProbability = managedYellowProbability,
                awayYellowProbability = opponentYellowProbability,
                homeRedProbability = managedRedProbability,
                awayRedProbability = opponentRedProbability,
                homeInjuryProbability = injuryProbability,
                awayInjuryProbability = injuryProbability,
                homePenaltyProbability = 0.0015,
                awayPenaltyProbability = 0.0015,
                homeCornerProbability = 0.035,
                awayCornerProbability = 0.035,
                homeFoulProbability = 0.105,
                awayFoulProbability = 0.11,
                homeShotProbability = clubShotChance,
                awayShotProbability = opponentShotChance,
                homeShotOnTargetProbability = 0.42,
                awayShotOnTargetProbability = 0.40
            )
        } else {
            MatchEventGenerationProfile(
                homeGoalProbability = opponentChance,
                awayGoalProbability = goalChance,
                homeYellowProbability = opponentYellowProbability,
                awayYellowProbability = managedYellowProbability,
                homeRedProbability = opponentRedProbability,
                awayRedProbability = managedRedProbability,
                homeInjuryProbability = injuryProbability,
                awayInjuryProbability = injuryProbability,
                homePenaltyProbability = 0.0015,
                awayPenaltyProbability = 0.0015,
                homeCornerProbability = 0.035,
                awayCornerProbability = 0.035,
                homeFoulProbability = 0.11,
                awayFoulProbability = 0.105,
                homeShotProbability = opponentShotChance,
                awayShotProbability = clubShotChance,
                homeShotOnTargetProbability = 0.40,
                awayShotOnTargetProbability = 0.42
            )
        }
        val eventPeriod = when (activeMatch.phase) {
            "HALF_TIME" -> MatchPeriod.HALF_TIME
            "SECOND_HALF" -> MatchPeriod.SECOND_HALF
            "EXTRA_TIME_BREAK" -> MatchPeriod.EXTRA_TIME_BREAK
            "EXTRA_TIME_FIRST_HALF" -> MatchPeriod.EXTRA_TIME_FIRST_HALF
            "EXTRA_TIME_HALF_TIME" -> MatchPeriod.EXTRA_TIME_HALF_TIME
            "EXTRA_TIME_SECOND_HALF" -> MatchPeriod.EXTRA_TIME_SECOND_HALF
            else -> MatchPeriod.FIRST_HALF
        }
        val typedEvent = SeededMatchEventGenerator.generate(
            eventInput, eventLedger, minute, eventPeriod, eventProfile
        )
        val generatedPlayer = typedEvent?.participantId?.let { id ->
            eventInput.participants.firstOrNull { it.id == id }?.displayName
        }
        val generatedIsManaged = typedEvent?.side == managedSide
        when {
            typedEvent?.type == MatchEventType.GOAL && generatedIsManaged -> {
                clubShots++
                clubShotsOnTarget++
                homeGoals++
                val scorer = generatedPlayer ?: attackPool.randomOrNull(random)?.name ?: team.clubName
                val assistPool = starters.filter {
                    it.name != scorer && PlayerPositionClassifier.group(it.position) in listOf("MID", "ATT")
                }
                val assist = if (assistPool.isNotEmpty() && random.nextDouble() < 0.72) assistPool[random.nextInt(assistPool.size)] else null
                val detail = if (assist == null) "$clockMinute' GOL! $scorer, ${team.clubName}."
                    else "$clockMinute' GOL! $scorer, ${team.clubName}. Assistência: ${assist.name}."
                events += LiveMatchEvent(minute, "GOAL_HOME", detail, scorer, assist?.name)
            }
            typedEvent?.type == MatchEventType.GOAL && !generatedIsManaged -> {
                opponentShots++
                opponentShotsOnTarget++
                awayGoals++
                val scorer = generatedPlayer ?: activeMatch.opponent
                events += LiveMatchEvent(minute, "GOAL_AWAY", "$clockMinute' GOL! ${activeMatch.opponent}.", scorer)
            }
            typedEvent?.type == MatchEventType.YELLOW_CARD && generatedPlayer != null -> {
                val id = typedEvent.participantId!!
                val previousBookings = eventLedger.yellowCards[id] ?: 0
                val sideKind = if (generatedIsManaged) "HOME" else "AWAY"
                events += LiveMatchEvent(minute, "YELLOW_$sideKind",
                    "$clockMinute' Cartão amarelo para $generatedPlayer${if (generatedIsManaged) "" else ", ${activeMatch.opponent}"}.",
                    generatedPlayer)
                if (!generatedIsManaged) opponentYellow[generatedPlayer] = previousBookings + 1
                if (previousBookings >= 1) {
                    if (generatedIsManaged) homeReds++ else {
                        awayReds++
                        opponentDismissed += generatedPlayer
                    }
                    events += LiveMatchEvent(minute, "RED_$sideKind",
                        "$clockMinute' Segundo amarelo e expulsão para $generatedPlayer.", generatedPlayer)
                }
            }
            typedEvent?.type == MatchEventType.RED_CARD && generatedPlayer != null -> {
                val sideKind = if (generatedIsManaged) "HOME" else "AWAY"
                if (generatedIsManaged) homeReds++ else {
                    awayReds++
                    opponentDismissed += generatedPlayer
                }
                events += LiveMatchEvent(minute, "RED_$sideKind",
                    "$clockMinute' Expulsão direta para $generatedPlayer${if (generatedIsManaged) "" else ", ${activeMatch.opponent}"}.",
                    generatedPlayer)
            }
            typedEvent?.type in setOf(MatchEventType.SHOT, MatchEventType.SHOT_ON_TARGET) && generatedPlayer != null -> {
                val onTarget = typedEvent?.type == MatchEventType.SHOT_ON_TARGET
                val kind = when {
                    generatedIsManaged && onTarget -> "SHOT_ON_TARGET_HOME"
                    generatedIsManaged -> "SHOT_HOME"
                    onTarget -> "SHOT_ON_TARGET_AWAY"
                    else -> "SHOT_AWAY"
                }
                if (generatedIsManaged) {
                    clubShots++
                    if (onTarget) clubShotsOnTarget++
                } else {
                    opponentShots++
                    if (onTarget) opponentShotsOnTarget++
                }
                events += LiveMatchEvent(minute, kind,
                    "$clockMinute' ${if (onTarget) "Finalização no alvo" else "Finalização para fora"} de $generatedPlayer.",
                    generatedPlayer)
            }
            typedEvent?.type == MatchEventType.INJURY && generatedPlayer != null -> {
                events += LiveMatchEvent(minute, if (generatedIsManaged) "INJURY" else "INJURY_AWAY",
                    "$clockMinute' Atendimento médico para $generatedPlayer${if (generatedIsManaged) "" else ", ${activeMatch.opponent}"}.",
                    generatedPlayer)
            }
            typedEvent?.type in setOf(MatchEventType.PENALTY_SCORED, MatchEventType.PENALTY_MISSED) && generatedPlayer != null -> {
                val scored = typedEvent.type == MatchEventType.PENALTY_SCORED
                if (generatedIsManaged) {
                    clubShots++
                    if (scored) { clubShotsOnTarget++; homeGoals++ }
                } else {
                    opponentShots++
                    if (scored) { opponentShotsOnTarget++; awayGoals++ }
                }
                val kind = if (generatedIsManaged) "PENALTY_HOME" else "PENALTY_AWAY"
                val club = if (generatedIsManaged) team.clubName else activeMatch.opponent
                events += LiveMatchEvent(minute, kind,
                    "$clockMinute' PÊNALTI para $club: ${if (scored) "convertido" else "defendido/perdido"}.",
                    generatedPlayer)
            }
            typedEvent?.type == MatchEventType.CORNER -> {
                if (generatedIsManaged) clubCorners++ else opponentCorners++
                events += LiveMatchEvent(minute,
                    if (generatedIsManaged) "CORNER_HOME" else "CORNER_AWAY",
                    "$clockMinute' Escanteio para ${if (generatedIsManaged) team.clubName else activeMatch.opponent}.")
            }
            typedEvent?.type == MatchEventType.FOUL -> {
                if (generatedIsManaged) clubFouls++ else opponentFouls++
                events += LiveMatchEvent(minute,
                    if (generatedIsManaged) "FOUL_HOME" else "FOUL_AWAY",
                    if (generatedIsManaged) "$clockMinute' Falta cometida pelo seu time." else "$clockMinute' Falta cometida por ${activeMatch.opponent}.")
            }
        }
        val activeNames = starters.map { it.name }
        val updatedMinutes = activeMatch.playerMinutes.toMutableMap()
        activeNames.forEach { name -> updatedMinutes[name] = ((updatedMinutes[name] ?: 0) + 1).coerceAtMost(120) }
        val participants = (activeMatch.participants + activeNames).distinct()
        val finalSentOffNames = events.filter { it.kind == "RED_HOME" }.mapNotNull { it.playerName }.toSet()
        val finalLineup = activeMatch.activeLineup.ifEmpty { team.startingLineup }
            .filterNot { it in finalSentOffNames }
        val stoppage = random.nextDouble() < 0.12 || events.any {
            it.minute == minute && it.kind in setOf("INJURY", "INJURY_AWAY", "RED_HOME", "RED_AWAY", "YELLOW_HOME", "YELLOW_AWAY", "FOUL_HOME", "FOUL_AWAY", "CORNER_HOME", "CORNER_AWAY", "PENALTY_HOME", "PENALTY_AWAY")
        }
        val periodLimit = when (activeMatch.phase) {
            "FIRST_HALF" -> 47
            "SECOND_HALF" -> 49
            "EXTRA_TIME_FIRST_HALF", "EXTRA_TIME_SECOND_HALF" -> 16
            else -> 45
        }
        val nextPhase = when {
            periodMinute < periodLimit -> activeMatch.phase
            activeMatch.phase == "FIRST_HALF" -> "HALF_TIME"
            activeMatch.phase == "SECOND_HALF" && activeMatch.knockout &&
                isAggregateLevel(activeMatch, homeGoals, awayGoals) -> "EXTRA_TIME_BREAK"
            activeMatch.phase == "EXTRA_TIME_FIRST_HALF" -> "EXTRA_TIME_HALF_TIME"
            activeMatch.phase == "EXTRA_TIME_SECOND_HALF" &&
                isAggregateLevel(activeMatch, homeGoals, awayGoals) -> "PENALTIES"
            else -> "FINISHED"
        }
        val candidate = activeMatch.copy(
            minute = minute, periodMinute = periodMinute, phase = nextPhase, activeLineup = finalLineup,
            isStoppage = stoppage || nextPhase in setOf("HALF_TIME", "EXTRA_TIME_BREAK", "EXTRA_TIME_HALF_TIME", "PENALTIES", "FINISHED"),
            homeGoals = homeGoals, awayGoals = awayGoals,
            homeRedCards = homeReds, awayRedCards = awayReds, events = events,
            participants = participants, opponentDismissedNames = opponentDismissed.toList(),
            opponentYellowCards = opponentYellow, playerMinutes = updatedMinutes,
            clubShots = clubShots, opponentShots = opponentShots,
            clubShotsOnTarget = clubShotsOnTarget, opponentShotsOnTarget = opponentShotsOnTarget,
            clubPossessionMinutes = clubPossessionMinutes, opponentPossessionMinutes = opponentPossessionMinutes,
            clubCorners = clubCorners, opponentCorners = opponentCorners,
            clubFouls = clubFouls, opponentFouls = opponentFouls,
            seed = activeMatch.seed + 1, finished = nextPhase == "FINISHED",
            opponentApproach = opponentPlan.approach, opponentPressing = opponentPlan.pressing,
            opponentCoachNote = opponentPlan.reason)
        val typedCandidate = LiveMatchTypedEventBridge.apply(activeMatch, candidate, team)
        val integrity = LiveMatchIntegrityAdapter.evaluate(typedCandidate, team, typedCandidate.matchRules)
        return if (integrity.requiresAbandonment) {
            val side = integrity.teamsBelowMinimum.first()
            val abandoned = typedCandidate.copy(
                phase = "ABANDONED",
                finished = true,
                isStoppage = true,
                abandonmentPending = true,
                abandonedTeam = if (side == MatchTeamSide.MANAGED) team.clubName else match.opponent,
                events = typedCandidate.events + LiveMatchEvent(minute, "MATCH_ABANDONED",
                    "PARTIDA ABANDONADA: ${if (side == MatchTeamSide.MANAGED) team.clubName else match.opponent} ficou com menos de ${integrity.minimumPlayers} jogadores.")
            )
            LiveMatchTypedEventBridge.apply(typedCandidate, abandoned, team)
        } else typedCandidate
    }

    /** homeGoals/awayGoals are always the managed club and its opponent, regardless of venue. */
    fun scoreLabel(match: LiveMatchState, clubName: String): String =
        "$clubName ${match.homeGoals} x ${match.awayGoals} ${match.opponent}"
}
