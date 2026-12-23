package com.footballintelligence.app.domain

import kotlin.random.Random
import kotlin.math.abs

data class LiveMatchEvent(val minute: Int, val kind: String, val description: String, val playerName: String? = null, val assistName: String? = null)
data class LiveMatchState(
    val opponent: String, val opponentStrength: Double, val home: Boolean,
    val minute: Int = 0, val homeGoals: Int = 0, val awayGoals: Int = 0,
    val homeRedCards: Int = 0, val awayRedCards: Int = 0,
    val events: List<LiveMatchEvent> = emptyList(), val seed: Int = 73421,
    val finished: Boolean = false,
    val substitutionsUsed: Int = 0,
    val participants: List<String> = emptyList(),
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
    val playerMinutes: Map<String, Int> = emptyMap()
)

/** Incremental offline simulation: kickoff starts at 0-0; each advance resolves one minute. */
object ReactiveMatchEngine {
    /** Positive values represent an advantage for the managed club; negative values represent a disadvantage. */
    fun redCardAttackEdge(match: LiveMatchState): Double =
        match.awayRedCards * 9.0 - match.homeRedCards * 9.0

    /** Players dismissed during the live match cannot be replaced as if they were still on the pitch. */
    fun substitutionEligibleStarters(match: LiveMatchState, team: AlphaGameState): List<Player> {
        val dismissedNames = match.events.asSequence()
            .filter { it.kind == "RED_HOME" }
            .mapNotNull { it.playerName }
            .toSet()
        return team.players.filter { player ->
            player.name in team.startingLineup &&
                player.name !in dismissedNames &&
                player.injuryDays <= 0 && player.suspensionMatches <= 0 && player.fitness >= 40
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

    private fun normalizedPositionGroup(position: String): String = when (position.uppercase()) {
        "GOL", "GK", "GOALKEEPER" -> "GOL"
        "ZAG", "LE", "LD", "LAT", "DEF", "ZAGUEIRO", "CB", "LB", "RB", "LWB", "RWB", "DEFENDER" -> "DEF"
        "VOL", "MC", "MEI", "MID", "DM", "CDM", "CM", "AM", "CAM", "LM", "RM", "MF", "MIDFIELDER" -> "MID"
        "PE", "PD", "ATA", "ATT", "ST", "CF", "FW", "LW", "RW", "FORWARD", "WINGER" -> "ATT"
        else -> "ATT"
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
        val available = team.players.filter { it.injuryDays <= 0 && it.suspensionMatches <= 0 && it.fitness >= 40 }
        val starters = available.filter { it.name in team.startingLineup }.ifEmpty { available.take(11) }.take(11)
        val goalkeepers = starters.count { normalizedPositionGroup(it.position) == "GOL" }
        val defenders = starters.count { normalizedPositionGroup(it.position) == "DEF" }
        val midfielders = starters.count { normalizedPositionGroup(it.position) == "MID" }
        val forwards = starters.count { normalizedPositionGroup(it.position) == "ATT" }
        val expectedDefenders = lines.first()
        val expectedForwards = lines.last()
        val expectedMidfielders = lines.drop(1).dropLast(1).sum()
        val deviation = abs(goalkeepers - 1) * 2 + abs(defenders - expectedDefenders) +
            abs(midfielders - expectedMidfielders) + abs(forwards - expectedForwards) +
            abs(starters.size - 11)
        return (100 - deviation * 8).coerceIn(35, 100)
    }

    fun start(opponent: String, opponentStrength: Double, home: Boolean, seed: Int = 73421) =
        LiveMatchState(opponent, opponentStrength, home, seed = seed)

    fun advance(match: LiveMatchState, team: AlphaGameState): LiveMatchState {
        if (match.finished || match.minute >= 90) return match.copy(finished = true)
        val minute = match.minute + 1
        val random = Random(match.seed + minute * 7919)
        val available = team.players.filter { it.injuryDays <= 0 && it.suspensionMatches <= 0 && it.fitness >= 40 }
        val sentOffNames = match.events.filter { it.kind == "RED_HOME" }.mapNotNull { it.playerName }.toSet()
        // Only use the bench as a fallback when no lineup was configured before kickoff.
        // If every starter is dismissed, do not silently field substitutes without a change.
        val starters = if (team.startingLineup.isNotEmpty()) {
            available.filter { it.name in team.startingLineup && it.name !in sentOffNames }
        } else {
            available.filterNot { it.name in sentOffNames }.take(11)
        }
        val attackPool = starters.filter { normalizedPositionGroup(it.position) in listOf("ATT", "MID") }.ifEmpty { starters }
        val averageRating = starters.map { it.rating * (0.7 + it.fitness / 330.0) }.average().takeIf { it.isFinite() } ?: 55.0
        val homeAdvantage = if (match.home) 2.8 else 0.0
        val tacticalAttack = tacticalAttackModifier(team.tacticalApproach)
        val tacticalRisk = tacticalRiskModifier(team.tacticalApproach)
        val pressingRisk = (team.pressingIntensity - 50) / 100.0
        val formationPenalty = (100 - formationFitScore(team)) / 10.0
        val attackEdge = averageRating + homeAdvantage + tacticalAttack - formationPenalty -
            match.opponentStrength + redCardAttackEdge(match)
        val goalChance = (0.018 + attackEdge / 1800.0 + pressingRisk * 0.012).coerceIn(0.006, 0.075)
        val opponentChance = (0.021 - attackEdge / 2200.0 + pressingRisk * 0.009 +
            formationPenalty / 700.0 + tacticalRisk).coerceIn(0.006, 0.075)
        val events = match.events.toMutableList()
        var homeGoals = match.homeGoals
        var awayGoals = match.awayGoals
        var homeReds = match.homeRedCards
        var awayReds = match.awayRedCards
        var clubShots = match.clubShots
        var opponentShots = match.opponentShots
        var clubShotsOnTarget = match.clubShotsOnTarget
        var opponentShotsOnTarget = match.opponentShotsOnTarget
        var clubPossessionMinutes = match.clubPossessionMinutes
        var opponentPossessionMinutes = match.opponentPossessionMinutes
        var clubCorners = match.clubCorners
        var opponentCorners = match.opponentCorners
        var clubFouls = match.clubFouls
        var opponentFouls = match.opponentFouls
        val pitchBonus = homePitchBonus(team, match.home)
        val possessionBias = ((averageRating - match.opponentStrength) / 250.0 +
            tacticalAttack / 200.0 + (team.pressingIntensity - 50) / 600.0 +
            pitchBonus + if (match.home) 0.025 else -0.025).coerceIn(-0.12, 0.12)
        if (random.nextDouble() < 0.5 + possessionBias) clubPossessionMinutes++ else opponentPossessionMinutes++
        val clubShotChance = (0.08 + attackEdge / 1800.0 + pitchBonus * 0.35).coerceIn(0.04, 0.15)
        val opponentShotChance = (0.08 - attackEdge / 2200.0 + tacticalRisk).coerceIn(0.04, 0.15)
        val roll = random.nextDouble()
        when {
            roll < goalChance -> {
                clubShots++
                clubShotsOnTarget++
                if (attackPool.isNotEmpty()) {
                    homeGoals++
                    val scorer = attackPool[random.nextInt(attackPool.size)]
                    val assistPool = starters.filter {
                        it.name != scorer.name && normalizedPositionGroup(it.position) in listOf("MID", "ATT")
                    }
                    val assist = if (assistPool.isNotEmpty() && random.nextDouble() < 0.72) assistPool[random.nextInt(assistPool.size)] else null
                    val detail = if (assist == null) "$minute' GOL! ${scorer.name}, ${team.clubName}."
                        else "$minute' GOL! ${scorer.name}, ${team.clubName}. Assistência: ${assist.name}."
                    events += LiveMatchEvent(minute, "GOAL_HOME", detail, scorer.name, assist?.name)
                } else {
                    events += LiveMatchEvent(minute, "CHANCE_HOME", "$minute' Chance criada, mas sem atleta elegível para finalizar.")
                }
            }
            roll < goalChance + opponentChance -> {
                opponentShots++
                opponentShotsOnTarget++
                awayGoals++
                events += LiveMatchEvent(minute, "GOAL_AWAY", "$minute' GOL! ${match.opponent}.")
            }
            random.nextDouble() < 0.0018 -> {
                homeReds++
                val offender = starters.randomOrNull(random)
                events += LiveMatchEvent(minute, "RED_HOME", "$minute' Expulsão para ${offender?.name ?: team.clubName}.", offender?.name)
            }
            random.nextDouble() < 0.0018 -> {
                awayReds++
                events += LiveMatchEvent(minute, "RED_AWAY", "$minute' Expulsão para ${match.opponent}.")
            }
            random.nextDouble() < 0.018 -> {
                val booked = starters.randomOrNull(random)
                events += LiveMatchEvent(minute, "YELLOW_HOME", "$minute' Cartão amarelo para ${booked?.name ?: team.clubName}.", booked?.name)
            }
            random.nextDouble() < injuryRisk(team) -> {
                val injured = starters.randomOrNull(random)
                events += LiveMatchEvent(minute, "INJURY", "$minute' Atendimento médico para ${injured?.name ?: team.clubName}.", injured?.name)
            }
        }
        if (roll >= goalChance + opponentChance) {
            if (random.nextDouble() < clubShotChance) {
                clubShots++
                if (random.nextDouble() < 0.42) clubShotsOnTarget++
            }
            if (random.nextDouble() < opponentShotChance) {
                opponentShots++
                if (random.nextDouble() < 0.40) opponentShotsOnTarget++
            }
        }
        if (random.nextDouble() < 0.035) clubCorners++
        if (random.nextDouble() < 0.035) opponentCorners++
        if (random.nextDouble() < 0.105) clubFouls++
        if (random.nextDouble() < 0.11) opponentFouls++
        val activeNames = starters.map { it.name }
        val updatedMinutes = match.playerMinutes.toMutableMap()
        activeNames.forEach { name -> updatedMinutes[name] = ((updatedMinutes[name] ?: 0) + 1).coerceAtMost(90) }
        val participants = (match.participants + activeNames).distinct()
        return match.copy(
            minute = minute, homeGoals = homeGoals, awayGoals = awayGoals,
            homeRedCards = homeReds, awayRedCards = awayReds, events = events,
            participants = participants, playerMinutes = updatedMinutes,
            clubShots = clubShots, opponentShots = opponentShots,
            clubShotsOnTarget = clubShotsOnTarget, opponentShotsOnTarget = opponentShotsOnTarget,
            clubPossessionMinutes = clubPossessionMinutes, opponentPossessionMinutes = opponentPossessionMinutes,
            clubCorners = clubCorners, opponentCorners = opponentCorners,
            clubFouls = clubFouls, opponentFouls = opponentFouls,
            seed = match.seed + 1, finished = minute >= 90)
    }

    /** homeGoals/awayGoals are always the managed club and its opponent, regardless of venue. */
    fun scoreLabel(match: LiveMatchState, clubName: String): String =
        "$clubName ${match.homeGoals} x ${match.awayGoals} ${match.opponent}"
}
