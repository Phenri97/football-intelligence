package com.footballintelligence.app.domain

import kotlin.random.Random

data class LiveMatchEvent(val minute: Int, val kind: String, val description: String, val playerName: String? = null, val assistName: String? = null)
data class LiveMatchState(
    val opponent: String, val opponentStrength: Double, val home: Boolean,
    val minute: Int = 0, val homeGoals: Int = 0, val awayGoals: Int = 0,
    val homeRedCards: Int = 0, val awayRedCards: Int = 0,
    val events: List<LiveMatchEvent> = emptyList(), val seed: Int = 73421,
    val finished: Boolean = false,
    val substitutionsUsed: Int = 0,
    val participants: List<String> = emptyList()
)

/** Incremental offline simulation: kickoff starts at 0-0; each advance resolves one minute. */
object ReactiveMatchEngine {
    fun start(opponent: String, opponentStrength: Double, home: Boolean, seed: Int = 73421) =
        LiveMatchState(opponent, opponentStrength, home, seed = seed)

    fun advance(match: LiveMatchState, team: AlphaGameState): LiveMatchState {
        if (match.finished || match.minute >= 90) return match.copy(finished = true)
        val minute = match.minute + 1
        val random = Random(match.seed + minute * 7919)
        val available = team.players.filter { it.injuryDays <= 0 && it.suspensionMatches <= 0 && it.fitness >= 25 }
        val starters = available.filter { it.name in team.startingLineup }.ifEmpty { available.take(11) }
        val attackPool = starters.filter { it.position in listOf("PE", "PD", "ATA", "MEI") }.ifEmpty { starters }
        val averageRating = starters.map { it.rating * (0.7 + it.fitness / 330.0) }.average().takeIf { it.isFinite() } ?: 55.0
        val homeAdvantage = if (match.home) 2.8 else 0.0
        val tacticalAttack = when (team.tacticalApproach) {
            "Ofensiva" -> 5.0
            "Defensiva" -> -4.0
            "Contra-ataque" -> 1.5
            else -> 0.0
        }
        val pressingRisk = (team.pressingIntensity - 50) / 100.0
        val attackEdge = averageRating + homeAdvantage + tacticalAttack - match.opponentStrength - match.homeRedCards * 9.0
        val goalChance = (0.018 + attackEdge / 1800.0 + pressingRisk * 0.012).coerceIn(0.006, 0.075)
        val opponentChance = (0.021 - attackEdge / 2200.0 + pressingRisk * 0.009 +
            match.awayRedCards * 0.012).coerceIn(0.006, 0.075)
        val events = match.events.toMutableList()
        var homeGoals = match.homeGoals
        var awayGoals = match.awayGoals
        var homeReds = match.homeRedCards
        var awayReds = match.awayRedCards
        val roll = random.nextDouble()
        when {
            roll < goalChance -> {
                if (attackPool.isNotEmpty()) {
                    homeGoals++
                    val scorer = attackPool[random.nextInt(attackPool.size)]
                    val assistPool = starters.filter { it.name != scorer.name && it.position in listOf("MC", "MEI", "VOL", "PE", "PD") }
                    val assist = if (assistPool.isNotEmpty() && random.nextDouble() < 0.72) assistPool[random.nextInt(assistPool.size)] else null
                    val detail = if (assist == null) "$minute' GOL! ${scorer.name}, ${team.clubName}."
                        else "$minute' GOL! ${scorer.name}, ${team.clubName}. Assistência: ${assist.name}."
                    events += LiveMatchEvent(minute, "GOAL_HOME", detail, scorer.name, assist?.name)
                } else {
                    events += LiveMatchEvent(minute, "CHANCE_HOME", "$minute' Chance criada, mas sem atleta elegível para finalizar.")
                }
            }
            roll < goalChance + opponentChance -> {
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
            random.nextDouble() < ((0.004 + team.pressingIntensity / 10000.0) / (1.0 + team.medicalCenterLevel * 0.18)) -> {
                val injured = starters.randomOrNull(random)
                events += LiveMatchEvent(minute, "INJURY", "$minute' Atendimento médico para ${injured?.name ?: team.clubName}.", injured?.name)
            }
        }
        return match.copy(minute = minute, homeGoals = homeGoals, awayGoals = awayGoals,
            homeRedCards = homeReds, awayRedCards = awayReds, events = events,
            seed = match.seed + 1, finished = minute >= 90)
    }

    /** homeGoals/awayGoals are always the managed club and its opponent, regardless of venue. */
    fun scoreLabel(match: LiveMatchState, clubName: String): String =
        "$clubName ${match.homeGoals} x ${match.awayGoals} ${match.opponent}"
}
