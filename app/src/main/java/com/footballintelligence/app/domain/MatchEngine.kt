package com.footballintelligence.app.domain

import kotlin.math.exp
import kotlin.random.Random
import java.text.NumberFormat
import java.util.Locale

/** Offline match model: tactical choices influence simulated chances, risk and fatigue. */
object MatchEngine {
    data class MatchContext(val opponent: String = "Fortaleza EC", val opponentStrength: Double = 69.0, val home: Boolean = true, val refereeStrictness: Double = 0.50, val pitchQuality: Double = 0.85, val weatherPenalty: Double = 0.0, val attendanceFactor: Double = -1.0, val seed: Int? = null)
    fun play(state: AlphaGameState, context: MatchContext = MatchContext()): Pair<AlphaGameState, String> {
        // Batch matches now use a reproducible stream. The fallback seed is derived from
        // stable fixture context so identical inputs do not silently produce new outcomes.
        val seed = context.seed ?: listOf(
            state.clubName, context.opponent, state.careerDay.toString(),
            context.opponentStrength.toString(), context.home.toString()
        ).joinToString("|").hashCode()
        val random = Random(seed)
        val available = state.players.filter { it.fitness >= 40 && it.injuryDays <= 0 && it.suspensionMatches <= 0 }
        val qualityOrder = available.sortedByDescending { it.rating * (0.72 + it.fitness / 360.0) * (0.92 + it.morale / 800.0) }
        val requested = state.startingLineup.mapNotNull { name -> available.firstOrNull { it.name == name } }.distinct().take(11)
        val lineup = (requested + qualityOrder.filterNot { it in requested }).take(11)
        val bench = available.filterNot { it in lineup }.sortedByDescending { it.rating }.take(9)
        val selected = lineup.ifEmpty { state.players.filter { it.injuryDays <= 0 }.take(11) }
        val squadRating = (selected.ifEmpty { state.players }).map { it.rating * (0.72 + it.fitness / 360.0) * (0.92 + it.morale / 800.0) }.average()
        val homeAdvantage = if (context.home) 3.2 else 0.0
        val moraleFactor = (state.morale - 65) / 100.0 +
            (state.supporterMood - 60) / 300.0 + (state.boardConfidence - 60) / 500.0 -
            (state.externalPressure / 100.0) * 0.12
        val pitchFactor = (context.pitchQuality - 0.75) * 2.0
        val fatigueFactor = ((selected.map { it.fitness }.average() - 80) / 45.0).coerceIn(-1.0, 0.35)
        val tacticalAttack = when (state.tacticalApproach) {
            "Ofensiva" -> 2.8
            "Defensiva" -> -1.8
            "Contra-ataque" -> if (context.home) 0.8 else 2.1
            else -> 0.0
        }
        val tacticalProtection = when (state.tacticalApproach) {
            "Ofensiva" -> -2.3
            "Defensiva" -> 2.8
            "Contra-ataque" -> 1.4
            else -> 0.0
        }
        val pressing = ((state.pressingIntensity - 50) / 25.0).coerceIn(-1.5, 2.0)
        val attack = squadRating + homeAdvantage + moraleFactor * 3 + pitchFactor + fatigueFactor * 2.0 +
            tacticalAttack + pressing * 1.2 - context.weatherPenalty
        val opponent = context.opponentStrength
        val homeLambda = (1.28 * exp((attack - opponent) / 23.0)).coerceIn(0.25, 3.2)
        val awayLambda = (1.05 * exp((opponent - (squadRating + moraleFactor * 2 + tacticalProtection + pressing * 0.35)) / 26.0)).coerceIn(0.20, 2.8)
        val managedSide = if (context.home) MatchSide.HOME else MatchSide.AWAY
        val opponentSide = if (context.home) MatchSide.AWAY else MatchSide.HOME
        val managedClubId = state.clubName.ifBlank { "MANAGED" }
        val opponentClubId = context.opponent.ifBlank { "OPPONENT" }
        val homeClubId = if (context.home) managedClubId else opponentClubId
        val proposedAwayClubId = if (context.home) opponentClubId else managedClubId
        val awayClubId = if (proposedAwayClubId == homeClubId) "$proposedAwayClubId:opponent" else proposedAwayClubId
        val eventParticipants = buildList {
            selected.distinctBy { it.name }.forEach { player ->
                add(MatchParticipant("managed:${player.name}", managedSide, player.name, starter = true))
            }
            repeat(11) { index ->
                add(MatchParticipant("opponent:${index + 1}", opponentSide,
                    "${context.opponent} • Atleta ${index + 1}", starter = true))
            }
        }
        val eventInput = MatchSimulationInput(
            fixtureId = "batch:${state.clubName}:${context.opponent}:${state.careerDay}",
            seed = seed.toLong(),
            homeClubId = homeClubId,
            awayClubId = awayClubId,
            participants = eventParticipants,
            rules = CompetitionMatchRules()
        )
        val managedGoalProbability = (1.0 - exp(-homeLambda / 90.0)).coerceIn(0.0, 1.0)
        val opponentGoalProbability = (1.0 - exp(-awayLambda / 90.0)).coerceIn(0.0, 1.0)
        val yellowProbability = (0.012 + context.refereeStrictness.coerceIn(0.0, 1.0) * 0.012).coerceIn(0.008, 0.03)
        val redProbability = if (context.refereeStrictness > 0.72) 0.0018 else 0.0008
        val injuryProbability = (0.002 + state.pressingIntensity / 100_000.0).coerceIn(0.001, 0.004)
        val eventProfile = if (context.home) {
            MatchEventGenerationProfile(
                homeGoalProbability = managedGoalProbability,
                awayGoalProbability = opponentGoalProbability,
                homeYellowProbability = yellowProbability,
                awayYellowProbability = yellowProbability,
                homeRedProbability = redProbability,
                awayRedProbability = redProbability,
                homeInjuryProbability = injuryProbability,
                awayInjuryProbability = injuryProbability,
                homePenaltyProbability = 0.0015,
                awayPenaltyProbability = 0.0015,
                homeCornerProbability = 0.035,
                awayCornerProbability = 0.035,
                homeFoulProbability = (0.08 + context.refereeStrictness.coerceIn(0.0, 1.0) * 0.04),
                awayFoulProbability = (0.08 + context.refereeStrictness.coerceIn(0.0, 1.0) * 0.04),
                homeShotProbability = 0.085,
                awayShotProbability = 0.085,
                homeShotOnTargetProbability = 0.42,
                awayShotOnTargetProbability = 0.40
            )
        } else {
            MatchEventGenerationProfile(
                homeGoalProbability = opponentGoalProbability,
                awayGoalProbability = managedGoalProbability,
                homeYellowProbability = yellowProbability,
                awayYellowProbability = yellowProbability,
                homeRedProbability = redProbability,
                awayRedProbability = redProbability,
                homeInjuryProbability = injuryProbability,
                awayInjuryProbability = injuryProbability,
                homePenaltyProbability = 0.0015,
                awayPenaltyProbability = 0.0015,
                homeCornerProbability = 0.035,
                awayCornerProbability = 0.035,
                homeFoulProbability = (0.08 + context.refereeStrictness.coerceIn(0.0, 1.0) * 0.04),
                awayFoulProbability = (0.08 + context.refereeStrictness.coerceIn(0.0, 1.0) * 0.04),
                homeShotProbability = 0.085,
                awayShotProbability = 0.085,
                homeShotOnTargetProbability = 0.42,
                awayShotOnTargetProbability = 0.40
            )
        }
        var eventLedger = MatchLedgerState.initial(eventInput)
        val typedMatchEvents = mutableListOf<MatchEvent>()
        for (minute in 1..90) {
            val period = if (minute <= 45) MatchPeriod.FIRST_HALF else MatchPeriod.SECOND_HALF
            val generated = SeededMatchEventGenerator.generate(
                eventInput, eventLedger, minute, period, eventProfile
            ) ?: continue
            when (val reduction = MatchEventReducer.reduce(eventLedger, generated, eventInput)) {
                is MatchEventReduction.Applied -> {
                    eventLedger = reduction.state
                    typedMatchEvents += generated
                }
                else -> Unit
            }
        }
        val homeGoals = if (context.home) eventLedger.homeGoals else eventLedger.awayGoals
        val awayGoals = if (context.home) eventLedger.awayGoals else eventLedger.homeGoals
        // Match presentation metrics are generated from the same match context as the score.
        val homePossession = (50 + (attack - opponent) * 0.65 + random.nextInt(-7, 8)).toInt().coerceIn(32, 68)
        val awayPossession = 100 - homePossession
        val managedShots = typedMatchEvents.count {
            it.side == managedSide && it.type in setOf(MatchEventType.SHOT, MatchEventType.SHOT_ON_TARGET)
        } + typedMatchEvents.count {
            it.side == managedSide && it.type in setOf(
                MatchEventType.GOAL, MatchEventType.PENALTY_SCORED, MatchEventType.PENALTY_MISSED
            )
        }
        val opponentShotsCount = typedMatchEvents.count {
            it.side == opponentSide && it.type in setOf(MatchEventType.SHOT, MatchEventType.SHOT_ON_TARGET)
        } + typedMatchEvents.count {
            it.side == opponentSide && it.type in setOf(
                MatchEventType.GOAL, MatchEventType.PENALTY_SCORED, MatchEventType.PENALTY_MISSED
            )
        }
        val managedShotsOnTarget = typedMatchEvents.count {
            it.side == managedSide && it.type in setOf(
                MatchEventType.SHOT_ON_TARGET, MatchEventType.GOAL, MatchEventType.PENALTY_SCORED
            )
        }
        val opponentShotsOnTargetCount = typedMatchEvents.count {
            it.side == opponentSide && it.type in setOf(
                MatchEventType.SHOT_ON_TARGET, MatchEventType.GOAL, MatchEventType.PENALTY_SCORED
            )
        }
        val homeShots = managedShots.coerceAtLeast(homeGoals)
        val awayShots = opponentShotsCount.coerceAtLeast(awayGoals)
        val homeShotsOnTarget = managedShotsOnTarget.coerceAtLeast(homeGoals).coerceAtMost(homeShots)
        val awayShotsOnTarget = opponentShotsOnTargetCount.coerceAtLeast(awayGoals).coerceAtMost(awayShots)
        val homeXg = (homeLambda * (0.72 + random.nextDouble() * 0.35)).coerceIn(0.1, 4.0)
        val awayXg = (awayLambda * (0.72 + random.nextDouble() * 0.35)).coerceIn(0.1, 4.0)
        val standout = selected.maxByOrNull { it.rating * 0.65 + it.morale * 0.15 + it.fitness * 0.20 }
        val tacticalInsight = when (state.tacticalApproach) {
            "Ofensiva" -> "A postura ofensiva elevou a produção de ataque, mas deixou mais espaço para transições."
            "Defensiva" -> "A postura defensiva protegeu mais a área, com menor presença ofensiva."
            "Contra-ataque" -> "A equipe priorizou transições rápidas e aproveitamento dos espaços."
            else -> "A abordagem equilibrada distribuiu o risco entre construção e proteção."
        }
        val pointsEarned = when { homeGoals > awayGoals -> 3; homeGoals == awayGoals -> 1; else -> 0 }
        val capacity = state.stadiumCapacity.coerceAtLeast(1)
        val priceSensitivity = kotlin.math.sqrt(55.0 / state.averageTicketPrice.coerceAtLeast(1)).coerceIn(0.82, 1.16)
        val formDemand = (0.62 + (state.morale - 60) / 180.0 +
            (state.supporterMood - 60) / 220.0 + (state.mediaReputation - 50) / 500.0 +
            (opponent - 60) / 240.0).coerceIn(0.25, 0.98)
        val attendanceRate = if (context.attendanceFactor > 0.0) context.attendanceFactor.coerceIn(0.20, 1.0) else (formDemand * priceSensitivity).coerceIn(0.25, 0.98)
        val attendance = (capacity * attendanceRate).toInt()
        val fouls = typedMatchEvents.count { it.type == MatchEventType.FOUL }
        val managedCorners = typedMatchEvents.count { it.type == MatchEventType.CORNER && it.side == managedSide }
        val opponentCorners = typedMatchEvents.count { it.type == MatchEventType.CORNER && it.side == opponentSide }
        val yellowCards = typedMatchEvents.count { it.type == MatchEventType.YELLOW_CARD }
        val redCards = eventLedger.dismissedParticipantIds.size
        val grossGate = attendance.toLong() * state.averageTicketPrice.coerceAtLeast(0)
        val matchdayCosts = (grossGate * 0.18).toLong() + 85_000L
        val weeklyPayroll = (state.monthlyWageBill + state.managerSalary) / 4
        val netMatchday = grossGate - matchdayCosts - weeklyPayroll
        val pressingFatigue = if (state.pressingIntensity >= 75) 4 else if (state.pressingIntensity <= 30) 1 else 0
        val eventNotes = mutableListOf<String>()
        val updatedPlayers = state.players.map { p ->
            if (p.injuryDays > 0 || p.suspensionMatches > 0) {
                p.copy(injuryDays = (p.injuryDays - 7).coerceAtLeast(0),
                    suspensionMatches = (p.suspensionMatches - 1).coerceAtLeast(0))
            } else {
                val played = p in selected
                val minutesLoad = if (played) (if (p.fitness > 50) random.nextInt(7, 15) else random.nextInt(2, 6)) + pressingFatigue else 0
                val participantId = "managed:${p.name}"
                val yellowCount = if (played) typedMatchEvents.count {
                    it.type == MatchEventType.YELLOW_CARD && it.participantId == participantId
                } else 0
                val red = played && participantId in eventLedger.dismissedParticipantIds
                val injured = played && participantId in eventLedger.injuredParticipantIds
                val days = if (injured) random.nextInt(3, 22) else 0
                if (injured) eventNotes += "${p.name}: lesão estimada de $days dias."
                if (red) eventNotes += "${p.name}: expulso e suspenso."
                p.copy(
                    fitness = (p.fitness - minutesLoad).coerceAtLeast(25),
                    morale = (p.morale + if (pointsEarned == 3) 2 else if (pointsEarned == 0) -2 else 0).coerceIn(20, 99),
                    injuryDays = days,
                    yellowCardsSeason = p.yellowCardsSeason + yellowCount,
                    redCardsSeason = p.redCardsSeason + if (red) 1 else 0,
                    suspensionMatches = p.suspensionMatches + if (
                        red || (yellowCount > 0 && p.yellowCardsSeason + yellowCount >= 5)
                    ) 1 else 0
                )
            }
        }
        val substitutionNotes = bench.take(minOf(5, bench.size)).mapIndexed { index, incoming ->
            val outgoing = selected.sortedBy { it.fitness }.getOrNull(index)
            if (outgoing != null) "${60 + index * 4}' Substituição: ${outgoing.name} sai, ${incoming.name} entra." else ""
        }.filter { it.isNotBlank() }
        eventNotes += substitutionNotes
        val keyEvents = buildList {
            val bookings = mutableMapOf<String, Int>()
            typedMatchEvents.forEach { event ->
                val playerName = event.participantId?.let { id ->
                    eventInput.participants.firstOrNull { it.id == id }?.displayName
                }
                when (event.type) {
                    MatchEventType.GOAL -> {
                        val managedScored = event.side == managedSide
                        add("${event.minute}' GOL ${if (managedScored) state.clubName else context.opponent}")
                    }
                    MatchEventType.PENALTY_SCORED -> add("${event.minute}' Pênalti convertido • $playerName")
                    MatchEventType.PENALTY_MISSED -> add("${event.minute}' Pênalti perdido • $playerName")
                    MatchEventType.YELLOW_CARD -> if (playerName != null) {
                        val count = (bookings[playerName] ?: 0) + 1
                        bookings[playerName] = count
                        add("${event.minute}' ${if (count >= 2) "Segundo amarelo e expulsão" else "Cartão amarelo"} • $playerName")
                    }
                    MatchEventType.RED_CARD -> add("${event.minute}' Cartão vermelho${playerName?.let { " • $it" }.orEmpty()}")
                    MatchEventType.INJURY -> add("${event.minute}' Atendimento médico${playerName?.let { " • $it" }.orEmpty()}")
                    else -> Unit
                }
            }
        }.sortedBy { it.substringBefore("'").toIntOrNull() ?: 0 }
        val nf = NumberFormat.getIntegerInstance(Locale.forLanguageTag("pt-BR"))
        val eventText = if (keyEvents.isEmpty()) "Partida sem ocorrências disciplinares ou gols." else keyEvents.joinToString("\\n")
        val report = """${if (pointsEarned == 3) "VITÓRIA" else if (pointsEarned == 1) "EMPATE" else "DERROTA"} • ${state.clubName} $homeGoals x $awayGoals ${context.opponent}
FORMAÇÃO ${state.formation} | ${state.tacticalApproach} | Pressão ${state.pressingIntensity}/100
MOMENTOS-CHAVE
$eventText
ESTATÍSTICAS
Posse: $homePossession% x $awayPossession% | Finalizações: $homeShots x $awayShots
No alvo: $homeShotsOnTarget x $awayShotsOnTarget | xG: ${"%.2f".format(Locale.US, homeXg)} x ${"%.2f".format(Locale.US, awayXg)}
Faltas: $fouls | Escanteios: $managedCorners x $opponentCorners | Amarelos: $yellowCards | Vermelhos: $redCards | Público: ${nf.format(attendance)}
Destaque: ${standout?.name ?: "Sem destaque"} (OVR ${standout?.rating ?: 0})
LEITURA TÁTICA
$tacticalInsight
Bilheteria bruta: R$ ${nf.format(grossGate)} | Despesas do dia: R$ ${nf.format(matchdayCosts + weeklyPayroll)}
OUTROS EVENTOS
${(eventNotes + substitutionNotes).joinToString("\\n").ifBlank { "Sem ocorrências adicionais." }}""".trimIndent()
        val updated = state.copy(cash = state.cash + netMatchday, points = state.points + pointsEarned, played = state.played + 1, wins = state.wins + if (pointsEarned == 3) 1 else 0, draws = state.draws + if (pointsEarned == 1) 1 else 0, losses = state.losses + if (pointsEarned == 0) 1 else 0, goalsFor = state.goalsFor + homeGoals, goalsAgainst = state.goalsAgainst + awayGoals, morale = (state.morale + if (pointsEarned == 3) 3 else if (pointsEarned == 1) 1 else -3).coerceIn(20, 99), players = updatedPlayers, totalRevenue = state.totalRevenue + grossGate, totalExpenses = state.totalExpenses + matchdayCosts + weeklyPayroll, lastMatchReport = report, careerDay = state.careerDay + 7,
            supporterMood = (state.supporterMood + if (pointsEarned == 3) 4 else if (pointsEarned == 1) 1 else -5).coerceIn(0,100),
            boardConfidence = (state.boardConfidence + if (pointsEarned == 3) 3 else if (pointsEarned == 1) 0 else -4).coerceIn(0,100),
            managerReputation = (state.managerReputation + if (pointsEarned == 3) 2 else if (pointsEarned == 1) 0 else -2).coerceIn(0,100),
            pressAttention = (state.pressAttention + if (pointsEarned == 3) 2 else if (pointsEarned == 0) 7 else 4).coerceIn(0,100))
        return updated to report
    }
    private fun poisson(lambda: Double, random: Random): Int {
        val limit = exp(-lambda); var product = 1.0; var count = 0
        do { count++; product *= random.nextDouble() } while (product > limit && count < 12)
        return (count - 1).coerceAtMost(7)
    }
}
