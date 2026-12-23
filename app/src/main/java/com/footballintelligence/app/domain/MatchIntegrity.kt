package com.footballintelligence.app.domain

/**
 * Authoritative building blocks for match integrity.
 *
 * This model is intentionally additive: existing persisted string phases remain readable while
 * live-match state is migrated incrementally. UI code must consume these decisions, not reimplement
 * player-count or discipline rules.
 */
enum class MatchPhase {
    SCHEDULED,
    TEAM_SELECTION,
    PRE_MATCH,
    FIRST_HALF,
    HALF_TIME,
    SECOND_HALF,
    EXTRA_TIME_BREAK,
    EXTRA_TIME_FIRST_HALF,
    EXTRA_TIME_HALF_TIME,
    EXTRA_TIME_SECOND_HALF,
    PENALTY_SHOOTOUT_SETUP,
    PENALTY_SHOOTOUT,
    FULL_TIME,
    ABANDONED,
    AWAITING_COMPETITION_DECISION,
    FORFEITED,
    POST_MATCH,
    COMMITTED
}

enum class MatchTeamSide { MANAGED, OPPONENT }

enum class MatchParticipation {
    ON_FIELD,
    TEMPORARILY_OFF_FIELD,
    NOT_ENTERED,
    SUBSTITUTED,
    DISMISSED,
    INJURED_UNABLE_TO_CONTINUE
}

data class CompetitionMatchRules(
    val regulationSubstitutions: Int = 5,
    val regulationSubstitutionWindows: Int = 3,
    val extraTimeAdditionalSubstitutions: Int = 1,
    val extraTimeAdditionalWindows: Int = 1,
    val minimumPlayers: Int = 7,
    val concussionSubstitutionsEnabled: Boolean = false,
    val returnSubstitutionsEnabled: Boolean = false
) {
    init {
        require(regulationSubstitutions >= 0)
        require(regulationSubstitutionWindows >= 0)
        require(extraTimeAdditionalSubstitutions >= 0)
        require(extraTimeAdditionalWindows >= 0)
        require(minimumPlayers in 1..11)
    }
}

data class MatchParticipantState(
    val playerId: String,
    val team: MatchTeamSide,
    val participation: MatchParticipation,
    val yellowCards: Int = 0,
    val straightRed: Boolean = false,
    val isGoalkeeper: Boolean = false
) {
    init {
        require(playerId.isNotBlank())
        require(yellowCards >= 0)
    }

    val isOnField: Boolean get() = participation == MatchParticipation.ON_FIELD
    val isDismissed: Boolean get() = participation == MatchParticipation.DISMISSED || straightRed
}

data class MatchTeamCount(
    val team: MatchTeamSide,
    val onField: Int,
    val temporarilyOffField: Int,
    val dismissed: Int,
    val injuredUnableToContinue: Int,
    val substituted: Int
)

data class MatchIntegritySnapshot(
    val teams: Map<MatchTeamSide, MatchTeamCount>,
    val minimumPlayers: Int
) {
    val teamsBelowMinimum: Set<MatchTeamSide>
        get() = teams.filterValues { it.onField < minimumPlayers }.keys

    val canContinue: Boolean get() = teamsBelowMinimum.isEmpty()
    val requiresAbandonment: Boolean get() = !canContinue
}

object MatchIntegrityEvaluator {
    fun evaluate(
        participants: List<MatchParticipantState>,
        rules: CompetitionMatchRules
    ): MatchIntegritySnapshot {
        require(participants.map { it.playerId }.distinct().size == participants.size) {
            "A player cannot be registered for both teams or appear more than once in a match."
        }
        val counts = MatchTeamSide.entries.associateWith { side ->
            val squad = participants.filter { it.team == side }
            MatchTeamCount(
                team = side,
                onField = squad.count { it.participation == MatchParticipation.ON_FIELD },
                temporarilyOffField = squad.count { it.participation == MatchParticipation.TEMPORARILY_OFF_FIELD },
                dismissed = squad.count { it.isDismissed },
                injuredUnableToContinue = squad.count {
                    it.participation == MatchParticipation.INJURED_UNABLE_TO_CONTINUE
                },
                substituted = squad.count { it.participation == MatchParticipation.SUBSTITUTED }
            )
        }
        return MatchIntegritySnapshot(counts, rules.minimumPlayers)
    }
}

data class MatchDisciplineResult(
    val participant: MatchParticipantState,
    val event: MatchDisciplineEvent
)

enum class MatchDisciplineEvent { YELLOW_CARD, SECOND_YELLOW_AND_RED, STRAIGHT_RED, NO_CHANGE }

object MatchDisciplineEngine {
    fun caution(participant: MatchParticipantState): MatchDisciplineResult {
        if (!participant.isOnField || participant.isDismissed) {
            return MatchDisciplineResult(participant, MatchDisciplineEvent.NO_CHANGE)
        }
        val nextYellowCount = participant.yellowCards + 1
        val dismissed = nextYellowCount >= 2
        return MatchDisciplineResult(
            participant.copy(
                yellowCards = nextYellowCount,
                participation = if (dismissed) MatchParticipation.DISMISSED else participant.participation
            ),
            if (dismissed) MatchDisciplineEvent.SECOND_YELLOW_AND_RED else MatchDisciplineEvent.YELLOW_CARD
        )
    }

    fun sendOff(participant: MatchParticipantState): MatchDisciplineResult {
        if (!participant.isOnField || participant.isDismissed) {
            return MatchDisciplineResult(participant, MatchDisciplineEvent.NO_CHANGE)
        }
        return MatchDisciplineResult(
            participant.copy(participation = MatchParticipation.DISMISSED, straightRed = true),
            MatchDisciplineEvent.STRAIGHT_RED
        )
    }

    fun markUnableToContinue(participant: MatchParticipantState): MatchParticipantState {
        if (!participant.isOnField) return participant
        return participant.copy(participation = MatchParticipation.INJURED_UNABLE_TO_CONTINUE)
    }
}


/** Adapter that evaluates the real live-match state without changing legacy save identity. */
object LiveMatchIntegrityAdapter {
    fun evaluate(
        match: LiveMatchState,
        team: AlphaGameState,
        rules: CompetitionMatchRules = CompetitionMatchRules()
    ): MatchIntegritySnapshot {
        val managedLineup = match.activeLineup.ifEmpty {
            team.startingLineup.ifEmpty {
                team.players.filter {
                    it.injuryDays <= 0 && it.suspensionMatches <= 0 && it.fitness >= 40
                }.take(11).map { it.name }
            }
        }.toSet()
        val managedDismissed = match.events.filter { it.kind == "RED_HOME" }.mapNotNull { it.playerName }.toSet()
        val managedInjured = match.events.filter { it.kind == "INJURY" }.mapNotNull { it.playerName }.toSet()
        val managedYellow = match.events.filter { it.kind == "YELLOW_HOME" }.mapNotNull { it.playerName }
            .groupingBy { it }.eachCount()
        val managed = team.players.map { player ->
            val status = when {
                player.name in managedDismissed -> MatchParticipation.DISMISSED
                player.name in managedInjured -> MatchParticipation.INJURED_UNABLE_TO_CONTINUE
                player.name in match.substitutedOutNames -> MatchParticipation.SUBSTITUTED
                player.name in managedLineup && player.injuryDays <= 0 &&
                    player.suspensionMatches <= 0 && player.fitness >= 40 -> MatchParticipation.ON_FIELD
                else -> MatchParticipation.NOT_ENTERED
            }
            MatchParticipantState("managed:${player.name}", MatchTeamSide.MANAGED, status,
                yellowCards = managedYellow[player.name] ?: 0,
                straightRed = match.events.any { it.kind == "RED_HOME" && it.playerName == player.name &&
                    !it.description.contains("Segundo amarelo", true) })
        }
        val opponentInjured = match.events.filter { it.kind == "INJURY_AWAY" }.mapNotNull { it.playerName }.toSet()
        val opponent = match.opponentLineup.distinct().map { name ->
            val status = when {
                name in match.opponentDismissedNames -> MatchParticipation.DISMISSED
                name in opponentInjured -> MatchParticipation.INJURED_UNABLE_TO_CONTINUE
                else -> MatchParticipation.ON_FIELD
            }
            MatchParticipantState("opponent:$name", MatchTeamSide.OPPONENT, status,
                yellowCards = match.opponentYellowCards[name] ?: 0)
        }
        return MatchIntegrityEvaluator.evaluate(managed + opponent, rules)
    }
}

/**
 * Shoot-out order: all currently eligible players must take one kick before any player repeats.
 * Equalising the two teams' eligible numbers is a separate pre-shootout operation governed by Law 10.
 */
object PenaltyShootoutOrder {
    fun nextKicker(eligiblePlayerIds: List<String>, previousKickers: List<String>): String? {
        val eligible = eligiblePlayerIds.distinct()
        if (eligible.isEmpty()) return null
        val nextUnused = eligible.firstOrNull { it !in previousKickers }
        if (nextUnused != null) return nextUnused
        return eligible[previousKickers.size % eligible.size]
    }

    fun equalisedEligiblePlayers(
        managedEligible: List<String>,
        opponentEligible: List<String>
    ): Pair<List<String>, List<String>> {
        val managed = managedEligible.distinct()
        val opponent = opponentEligible.distinct()
        val target = minOf(managed.size, opponent.size)
        return managed.take(target) to opponent.take(target)
    }
}


/** Legal lifecycle transitions. A replay is a new fixture; it must not rewind this match. */
object MatchPhaseTransitions {
    private val transitions: Map<MatchPhase, Set<MatchPhase>> = mapOf(
        MatchPhase.SCHEDULED to setOf(MatchPhase.TEAM_SELECTION, MatchPhase.ABANDONED),
        MatchPhase.TEAM_SELECTION to setOf(MatchPhase.PRE_MATCH, MatchPhase.ABANDONED),
        MatchPhase.PRE_MATCH to setOf(MatchPhase.FIRST_HALF, MatchPhase.ABANDONED),
        MatchPhase.FIRST_HALF to setOf(MatchPhase.HALF_TIME, MatchPhase.ABANDONED),
        MatchPhase.HALF_TIME to setOf(MatchPhase.SECOND_HALF, MatchPhase.ABANDONED),
        MatchPhase.SECOND_HALF to setOf(
            MatchPhase.FULL_TIME, MatchPhase.EXTRA_TIME_BREAK,
            MatchPhase.PENALTY_SHOOTOUT_SETUP, MatchPhase.ABANDONED
        ),
        MatchPhase.EXTRA_TIME_BREAK to setOf(MatchPhase.EXTRA_TIME_FIRST_HALF, MatchPhase.ABANDONED),
        MatchPhase.EXTRA_TIME_FIRST_HALF to setOf(MatchPhase.EXTRA_TIME_HALF_TIME, MatchPhase.ABANDONED),
        MatchPhase.EXTRA_TIME_HALF_TIME to setOf(MatchPhase.EXTRA_TIME_SECOND_HALF, MatchPhase.ABANDONED),
        MatchPhase.EXTRA_TIME_SECOND_HALF to setOf(
            MatchPhase.POST_MATCH, MatchPhase.PENALTY_SHOOTOUT_SETUP, MatchPhase.ABANDONED
        ),
        MatchPhase.FULL_TIME to setOf(
            MatchPhase.POST_MATCH, MatchPhase.EXTRA_TIME_BREAK,
            MatchPhase.PENALTY_SHOOTOUT_SETUP
        ),
        MatchPhase.PENALTY_SHOOTOUT_SETUP to setOf(MatchPhase.PENALTY_SHOOTOUT, MatchPhase.ABANDONED),
        MatchPhase.PENALTY_SHOOTOUT to setOf(MatchPhase.POST_MATCH, MatchPhase.ABANDONED),
        MatchPhase.ABANDONED to setOf(MatchPhase.AWAITING_COMPETITION_DECISION),
        MatchPhase.AWAITING_COMPETITION_DECISION to setOf(MatchPhase.FORFEITED, MatchPhase.POST_MATCH),
        MatchPhase.FORFEITED to setOf(MatchPhase.COMMITTED),
        MatchPhase.POST_MATCH to setOf(MatchPhase.COMMITTED)
    )

    fun canTransition(from: MatchPhase, to: MatchPhase): Boolean =
        to in transitions[from].orEmpty()

    fun isTerminal(phase: MatchPhase): Boolean =
        phase == MatchPhase.COMMITTED
}
