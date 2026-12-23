package com.footballintelligence.app.domain

/**
 * Additive bridge from legacy live commentary to the typed match ledger.
 *
 * The legacy match state remains readable during migration. New live events are translated once,
 * reduced through the shared domain core, and retained with a cursor so restored matches do not
 * apply the same commentary twice.
 */
object LiveMatchTypedEventBridge {
    fun generationContext(
        match: LiveMatchState,
        team: AlphaGameState
    ): Pair<MatchSimulationInput, MatchLedgerState> {
        val synchronized = if (match.typedLedgerState != null &&
            match.typedEventCursor.coerceAtLeast(0) < match.events.size) {
            apply(match, match, team)
        } else match
        val fixtureId = synchronized.typedFixtureId.ifBlank {
            "live:${team.clubName}:${synchronized.opponent}:${synchronized.typedSeed}"
        }
        val input = createInput(synchronized, synchronized, team, fixtureId)
        val ledger = synchronized.typedLedgerState ?: legacySnapshot(synchronized, input, team)
        return input to ledger
    }

    fun apply(
        before: LiveMatchState,
        candidate: LiveMatchState,
        team: AlphaGameState
    ): LiveMatchState {
        val fixtureId = candidate.typedFixtureId.ifBlank {
            "live:${team.clubName}:${candidate.opponent}:${candidate.typedSeed}"
        }
        val input = createInput(before, candidate, team, fixtureId)
        var ledger = candidate.typedLedgerState ?: legacySnapshot(before, input, team)
        val cursor = if (candidate.typedLedgerState == null) {
            before.events.size
        } else {
            candidate.typedEventCursor.coerceAtLeast(0)
        }.coerceAtMost(candidate.events.size)

        val newlyTyped = mutableListOf<MatchEvent>()
        candidate.events.drop(cursor).forEach { legacyEvent ->
            val typed = toTypedEvent(legacyEvent, before, input, ledger) ?: return@forEach
            when (val reduction = MatchEventReducer.reduce(ledger, typed, input)) {
                is MatchEventReduction.Applied -> {
                    ledger = reduction.state
                    newlyTyped += typed
                }
                is MatchEventReduction.Duplicate -> ledger = reduction.state
                is MatchEventReduction.Rejected -> Unit
            }
        }

        return candidate.copy(
            typedFixtureId = fixtureId,
            typedSeed = candidate.typedSeed,
            typedEventCursor = candidate.events.size,
            typedEvents = candidate.typedEvents + newlyTyped,
            typedLedgerState = ledger
        )
    }

    private fun createInput(
        before: LiveMatchState,
        current: LiveMatchState,
        team: AlphaGameState,
        fixtureId: String
    ): MatchSimulationInput {
        val managedSide = if (current.home) MatchSide.HOME else MatchSide.AWAY
        val opponentSide = if (current.home) MatchSide.AWAY else MatchSide.HOME
        val managedNames = (team.players.map { it.name } + before.activeLineup +
            before.participants + before.substitutedOutNames).filter { it.isNotBlank() }.distinct()
        val opponentNames = (before.opponentLineup + current.opponentLineup)
            .filter { it.isNotBlank() }.distinct()
        val activeManagedNames = before.activeLineup.ifEmpty {
            team.startingLineup.ifEmpty {
                team.players.filter {
                    it.injuryDays <= 0 && it.suspensionMatches <= 0 && it.fitness >= 40
                }.take(11).map { it.name }
            }
        }
        val dismissedManaged = before.events.filter { it.kind == "RED_HOME" }.mapNotNull { it.playerName }.toSet()
        val injuredManaged = before.events.filter { it.kind == "INJURY" }.mapNotNull { it.playerName }.toSet()
        val dismissedOpponent = before.opponentDismissedNames.toSet()
        val injuredOpponent = before.events.filter { it.kind == "INJURY_AWAY" }.mapNotNull { it.playerName }.toSet()
        val participants = buildList {
            managedNames.forEach { name ->
                add(MatchParticipant(
                    id = managedId(name),
                    side = managedSide,
                    displayName = name,
                    starter = name in activeManagedNames && name !in dismissedManaged && name !in injuredManaged &&
                        (team.players.firstOrNull { it.name == name }?.let {
                            it.injuryDays <= 0 && it.suspensionMatches <= 0 && it.fitness >= 40
                        } ?: true)
                ))
            }
            opponentNames.forEach { name ->
                add(MatchParticipant(
                    id = opponentId(name),
                    side = opponentSide,
                    displayName = name,
                    starter = name !in dismissedOpponent && name !in injuredOpponent
                ))
            }
        }
        val managedClub = team.clubName.ifBlank { "MANAGED" }
        val opponentClub = current.opponent.ifBlank { "OPPONENT" }
        val homeClubId = if (current.home) managedClub else opponentClub
        val proposedAwayClubId = if (current.home) opponentClub else managedClub
        val awayClubId = if (proposedAwayClubId == homeClubId) "$proposedAwayClubId:opponent" else proposedAwayClubId
        return MatchSimulationInput(
            fixtureId = fixtureId,
            seed = current.typedSeed,
            homeClubId = homeClubId,
            awayClubId = awayClubId,
            participants = participants,
            rules = current.matchRules
        )
    }

    private fun legacySnapshot(
        before: LiveMatchState,
        input: MatchSimulationInput,
        team: AlphaGameState
    ): MatchLedgerState {
        val activeManagedNames = before.activeLineup.ifEmpty {
            team.startingLineup.ifEmpty {
                team.players.filter {
                    it.injuryDays <= 0 && it.suspensionMatches <= 0 && it.fitness >= 40
                }.take(11).map { it.name }
            }
        }
        val managedSide = if (before.home) MatchSide.HOME else MatchSide.AWAY
        val opponentSide = if (before.home) MatchSide.AWAY else MatchSide.HOME
        val dismissedManaged = before.events.filter { it.kind == "RED_HOME" }.mapNotNull { it.playerName }.toSet()
        val injuredManaged = before.events.filter { it.kind == "INJURY" }.mapNotNull { it.playerName }.toSet()
        val dismissedOpponent = before.opponentDismissedNames.toSet()
        val injuredOpponent = before.events.filter { it.kind == "INJURY_AWAY" }.mapNotNull { it.playerName }.toSet()
        val managedYellow = before.events.filter { it.kind == "YELLOW_HOME" }.mapNotNull { it.playerName }
            .groupingBy { managedId(it) }.eachCount().toMutableMap()
        before.events.filter { it.kind == "RED_HOME" && it.description.contains("Segundo amarelo", true) }
            .mapNotNull { it.playerName }.forEach { name -> managedYellow[managedId(name)] = 2 }
        val opponentYellow = before.opponentYellowCards.mapKeys { opponentId(it.key) }
        val dismissed = (dismissedManaged.map(::managedId) + dismissedOpponent.map(::opponentId)).toSet()
        val injured = (injuredManaged.map(::managedId) + injuredOpponent.map(::opponentId)).toSet()
        val substituted = before.substitutedOutNames.map(::managedId).toSet()
        val active = input.participants.filter { participant ->
            when {
                participant.side == managedSide -> participant.starter &&
                    participant.displayName in activeManagedNames &&
                    participant.id !in dismissed && participant.id !in injured
                participant.side == opponentSide -> participant.starter &&
                    participant.displayName in before.opponentLineup &&
                    participant.id !in dismissed && participant.id !in injured
                else -> false
            }
        }.map { it.id }.toSet()
        val fallbackWindows = (0 until (before.substitutionWindowsUsed - if (before.lastSubstitutionWindowMinute >= 0) 1 else 0).coerceAtLeast(0))
            .map { Int.MIN_VALUE + it }.toSet()
        val eventWindows = if (before.lastSubstitutionWindowMinute >= 0)
            setOf(before.lastSubstitutionWindowMinute) else emptySet()
        return MatchLedgerState(
            homeGoals = if (before.home) before.homeGoals else before.awayGoals,
            awayGoals = if (before.home) before.awayGoals else before.homeGoals,
            yellowCards = managedYellow + opponentYellow,
            dismissedParticipantIds = dismissed,
            injuredParticipantIds = injured,
            substitutedOutParticipantIds = substituted,
            activeParticipantIds = active,
            substitutionsUsed = before.substitutionsUsed,
            substitutionWindowMinutes = eventWindows + fallbackWindows,
            lastMinute = before.minute,
            abandoned = before.abandonmentPending
        )
    }

    private fun toTypedEvent(
        legacy: LiveMatchEvent,
        before: LiveMatchState,
        input: MatchSimulationInput,
        ledger: MatchLedgerState
    ): MatchEvent? {
        val managedSide = if (before.home) MatchSide.HOME else MatchSide.AWAY
        val opponentSide = if (before.home) MatchSide.AWAY else MatchSide.HOME
        val type = when (legacy.kind) {
            "GOAL_HOME", "GOAL_AWAY" -> MatchEventType.GOAL
            "YELLOW_HOME", "YELLOW_AWAY" -> MatchEventType.YELLOW_CARD
            "RED_HOME", "RED_AWAY" -> if (legacy.description.contains("Segundo amarelo", true))
                MatchEventType.SECOND_YELLOW else MatchEventType.RED_CARD
            "INJURY", "INJURY_AWAY" -> MatchEventType.INJURY
            "CORNER_HOME", "CORNER_AWAY" -> MatchEventType.CORNER
            "FOUL_HOME", "FOUL_AWAY" -> MatchEventType.FOUL
            "SHOT_HOME", "SHOT_AWAY" -> MatchEventType.SHOT
            "SHOT_ON_TARGET_HOME", "SHOT_ON_TARGET_AWAY" -> MatchEventType.SHOT_ON_TARGET
            "PENALTY_HOME", "PENALTY_AWAY" -> if (legacy.description.contains("convertido", true))
                MatchEventType.PENALTY_SCORED else MatchEventType.PENALTY_MISSED
            "SUBSTITUTION" -> MatchEventType.SUBSTITUTION
            "MATCH_ABANDONED" -> MatchEventType.ABANDONED
            else -> return null
        }
        val side = when (legacy.kind) {
            "GOAL_HOME", "YELLOW_HOME", "RED_HOME", "INJURY", "CORNER_HOME", "FOUL_HOME", "SHOT_HOME", "SHOT_ON_TARGET_HOME", "PENALTY_HOME", "SUBSTITUTION" -> managedSide
            "GOAL_AWAY", "YELLOW_AWAY", "RED_AWAY", "INJURY_AWAY", "CORNER_AWAY", "FOUL_AWAY", "SHOT_AWAY", "SHOT_ON_TARGET_AWAY", "PENALTY_AWAY" -> opponentSide
            else -> null
        }
        val participantId = when (type) {
            MatchEventType.ABANDONED, MatchEventType.CORNER, MatchEventType.FOUL -> null
            MatchEventType.SUBSTITUTION -> legacy.playerName?.let { name ->
                input.participants.firstOrNull { it.displayName == name && it.side == side }?.id
            }
            else -> side?.let { eventSide ->
                legacy.playerName?.let { name ->
                    input.participants.firstOrNull { it.displayName == name && it.side == eventSide }?.id
                } ?: ledger.activeParticipantIds.firstOrNull { id ->
                    input.participants.any { it.id == id && it.side == eventSide }
                }
            }
        }
        if (type == MatchEventType.SECOND_YELLOW && participantId != null &&
            (ledger.yellowCards[participantId] ?: 0) >= 2) return null
        if (type !in setOf(MatchEventType.ABANDONED, MatchEventType.CORNER, MatchEventType.FOUL) && participantId == null) return null
        val relatedId = if (type == MatchEventType.SUBSTITUTION) {
            legacy.assistName?.let { name ->
                input.participants.firstOrNull { it.displayName == name && it.side == side }?.id
            } ?: return null
        } else null
        val sequence = ledger.lastSequence + 1L
        return MatchEvent(
            eventId = "${input.fixtureId}:$sequence",
            sequence = sequence,
            minute = legacy.minute,
            period = legacy.period ?: period(before.phase),
            type = type,
            side = side,
            participantId = participantId,
            relatedParticipantId = relatedId,
            detail = legacy.description
        )
    }

    private fun period(phase: String): MatchPeriod = when (phase) {
        "HALF_TIME" -> MatchPeriod.HALF_TIME
        "SECOND_HALF" -> MatchPeriod.SECOND_HALF
        "EXTRA_TIME_BREAK" -> MatchPeriod.EXTRA_TIME_BREAK
        "EXTRA_TIME_FIRST_HALF" -> MatchPeriod.EXTRA_TIME_FIRST_HALF
        "EXTRA_TIME_HALF_TIME" -> MatchPeriod.EXTRA_TIME_HALF_TIME
        "EXTRA_TIME_SECOND_HALF" -> MatchPeriod.EXTRA_TIME_SECOND_HALF
        "PENALTIES" -> MatchPeriod.PENALTIES
        "FINISHED", "ABANDONED" -> MatchPeriod.FINISHED
        else -> MatchPeriod.FIRST_HALF
    }

    private fun managedId(name: String) = "managed:$name"
    private fun opponentId(name: String) = "opponent:$name"
}
