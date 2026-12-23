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
