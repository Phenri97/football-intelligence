package com.footballintelligence.app.domain

/**
 * Stable domain vocabulary shared by live, fast-forward and parallel match execution.
 * Venue side is deliberately independent from whether the participant is the managed club.
 */
enum class MatchSide { HOME, AWAY }

enum class MatchPeriod {
    FIRST_HALF, HALF_TIME, SECOND_HALF, EXTRA_TIME_BREAK, EXTRA_TIME_FIRST_HALF,
    EXTRA_TIME_HALF_TIME, EXTRA_TIME_SECOND_HALF, PENALTIES, FINISHED
}

enum class MatchEventType {
    GOAL, YELLOW_CARD, SECOND_YELLOW, RED_CARD, INJURY,
    SUBSTITUTION, PENALTY_AWARDED, PENALTY_SCORED, PENALTY_MISSED,
    CORNER, SHOT, SHOT_ON_TARGET, FOUL, PERIOD_STARTED, PERIOD_ENDED, ABANDONED
}

/** Match-scoped identity; names are display data and must never be used as identity. */
data class MatchParticipant(
    val id: String,
    val side: MatchSide,
    val displayName: String,
    val starter: Boolean = false
)

data class MatchSimulationInput(
    val fixtureId: String,
    val seed: Long,
    val homeClubId: String,
    val awayClubId: String,
    val participants: List<MatchParticipant>,
    val rules: CompetitionMatchRules
) {
    init {
        require(fixtureId.isNotBlank()) { "fixtureId must not be blank" }
        require(homeClubId.isNotBlank() && awayClubId.isNotBlank()) { "Both club IDs are required" }
        require(homeClubId != awayClubId) { "A club cannot play against itself" }
        require(participants.map { it.id }.distinct().size == participants.size) {
            "Participant IDs must be unique within a fixture"
        }
        require(participants.all { it.id.isNotBlank() && it.displayName.isNotBlank() }) {
            "Participant identity and display name are required"
        }
    }
}

/** Immutable, replayable event. eventId is fixture-scoped and sequence is strictly increasing. */
data class MatchEvent(
    val eventId: String,
    val sequence: Long,
    val minute: Int,
    val period: MatchPeriod,
    val type: MatchEventType,
    val side: MatchSide? = null,
    val participantId: String? = null,
    val relatedParticipantId: String? = null,
    val detail: String = ""
) {
    init {
        require(eventId.isNotBlank()) { "eventId must not be blank" }
        require(sequence > 0) { "sequence must be positive" }
        require(minute >= 0) { "minute cannot be negative" }
    }
}

data class MatchLedgerState(
    val lastSequence: Long = 0,
    val appliedEventIds: Set<String> = emptySet(),
    val homeGoals: Int = 0,
    val awayGoals: Int = 0,
    val yellowCards: Map<String, Int> = emptyMap(),
    val dismissedParticipantIds: Set<String> = emptySet(),
    val injuredParticipantIds: Set<String> = emptySet(),
    val substitutedOutParticipantIds: Set<String> = emptySet(),
    val activeParticipantIds: Set<String> = emptySet(),
    val substitutionsUsed: Int = 0,
    val substitutionWindowMinutes: Set<Int> = emptySet(),
    val lastMinute: Int = 0,
    val abandoned: Boolean = false
) {
    companion object {
        fun initial(input: MatchSimulationInput) = MatchLedgerState(
            activeParticipantIds = input.participants.filter { it.starter }.map { it.id }.toSet()
        )
    }
}

sealed class MatchEventReduction {
    data class Applied(val state: MatchLedgerState) : MatchEventReduction()
    data class Duplicate(val state: MatchLedgerState) : MatchEventReduction()
    data class Rejected(val state: MatchLedgerState, val reason: String) : MatchEventReduction()
}

/**
 * Pure event reducer. It is intentionally independent of Android/UI and can be replayed
 * identically by live and fast-forward adapters. Unknown participant IDs are rejected.
 */
object MatchEventReducer {
    fun reduce(
        state: MatchLedgerState,
        event: MatchEvent,
        input: MatchSimulationInput
    ): MatchEventReduction {
        if (event.eventId in state.appliedEventIds) return MatchEventReduction.Duplicate(state)
        if (state.abandoned) return MatchEventReduction.Rejected(state, "Fixture already abandoned")
        if (event.sequence != state.lastSequence + 1) {
            return MatchEventReduction.Rejected(state, "Expected sequence ${state.lastSequence + 1}")
        }
        if (event.minute < state.lastMinute) {
            return MatchEventReduction.Rejected(state, "Event minute cannot move backwards")
        }
        val participant = event.participantId?.let { id -> input.participants.firstOrNull { it.id == id } }
        if (event.participantId != null && participant == null) {
            return MatchEventReduction.Rejected(state, "Unknown participant: ${event.participantId}")
        }
        val related = event.relatedParticipantId?.let { id -> input.participants.firstOrNull { it.id == id } }
        if (event.relatedParticipantId != null && related == null) {
            return MatchEventReduction.Rejected(state, "Unknown related participant: ${event.relatedParticipantId}")
        }
        if (participant != null && event.side == null) {
            return MatchEventReduction.Rejected(state, "Participant event requires an explicit side")
        }
        if (participant != null && participant.side != event.side) {
            return MatchEventReduction.Rejected(state, "Event side does not match participant side")
        }
        if (event.type in setOf(MatchEventType.PENALTY_SCORED, MatchEventType.PENALTY_MISSED) &&
            participant == null) {
            return MatchEventReduction.Rejected(state, "Penalty outcome requires a kicker")
        }
        if (participant != null && participant.id in state.dismissedParticipantIds &&
            event.type !in setOf(MatchEventType.PERIOD_ENDED, MatchEventType.ABANDONED)) {
            return MatchEventReduction.Rejected(state, "Dismissed participant cannot act")
        }
        val requiresActiveParticipant = event.type in setOf(
            MatchEventType.GOAL, MatchEventType.YELLOW_CARD, MatchEventType.SECOND_YELLOW,
            MatchEventType.RED_CARD, MatchEventType.INJURY, MatchEventType.SHOT, MatchEventType.SHOT_ON_TARGET,
            MatchEventType.PENALTY_SCORED, MatchEventType.PENALTY_MISSED
        )
        if (requiresActiveParticipant && participant != null && participant.id !in state.activeParticipantIds) {
            return MatchEventReduction.Rejected(state, "Participant is not active on the pitch")
        }
        if (participant != null && participant.id in state.injuredParticipantIds && requiresActiveParticipant) {
            return MatchEventReduction.Rejected(state, "Injured participant cannot act")
        }

        var next = state.copy(
            lastSequence = event.sequence,
            appliedEventIds = state.appliedEventIds + event.eventId,
            lastMinute = event.minute
        )
        when (event.type) {
            MatchEventType.GOAL, MatchEventType.PENALTY_SCORED -> {
                next = when (event.side) {
                    MatchSide.HOME -> next.copy(homeGoals = next.homeGoals + 1)
                    MatchSide.AWAY -> next.copy(awayGoals = next.awayGoals + 1)
                    null -> return MatchEventReduction.Rejected(state, "Goal requires a side")
                }
            }
            MatchEventType.YELLOW_CARD, MatchEventType.SECOND_YELLOW -> {
                val id = event.participantId
                    ?: return MatchEventReduction.Rejected(state, "Card requires a participant")
                val previousCount = next.yellowCards[id] ?: 0
                if (event.type == MatchEventType.SECOND_YELLOW && previousCount != 1) {
                    return MatchEventReduction.Rejected(state, "Second yellow requires exactly one previous yellow")
                }
                val count = if (event.type == MatchEventType.SECOND_YELLOW) 2 else previousCount + 1
                next = next.copy(
                    yellowCards = next.yellowCards + (id to count),
                    dismissedParticipantIds = if (event.type == MatchEventType.SECOND_YELLOW || count >= 2)
                        next.dismissedParticipantIds + id else next.dismissedParticipantIds,
                    activeParticipantIds = if (event.type == MatchEventType.SECOND_YELLOW || count >= 2)
                        next.activeParticipantIds - id else next.activeParticipantIds
                )
            }
            MatchEventType.RED_CARD -> {
                val id = event.participantId
                    ?: return MatchEventReduction.Rejected(state, "Red card requires a participant")
                next = next.copy(
                    dismissedParticipantIds = next.dismissedParticipantIds + id,
                    activeParticipantIds = next.activeParticipantIds - id
                )
            }
            MatchEventType.INJURY -> {
                val id = event.participantId
                    ?: return MatchEventReduction.Rejected(state, "Injury requires a participant")
                next = next.copy(
                    injuredParticipantIds = next.injuredParticipantIds + id,
                    activeParticipantIds = next.activeParticipantIds - id
                )
            }
            MatchEventType.SUBSTITUTION -> {
                val isExtraTime = event.period in setOf(
                    MatchPeriod.EXTRA_TIME_BREAK,
                    MatchPeriod.EXTRA_TIME_FIRST_HALF,
                    MatchPeriod.EXTRA_TIME_HALF_TIME,
                    MatchPeriod.EXTRA_TIME_SECOND_HALF
                )
                val isInterval = event.period in setOf(
                    MatchPeriod.HALF_TIME, MatchPeriod.EXTRA_TIME_BREAK, MatchPeriod.EXTRA_TIME_HALF_TIME
                )
                val maxSubstitutions = input.rules.regulationSubstitutions +
                    if (isExtraTime) input.rules.extraTimeAdditionalSubstitutions else 0
                if (next.substitutionsUsed >= maxSubstitutions) {
                    return MatchEventReduction.Rejected(state, "Substitution limit reached")
                }
                val maxWindows = input.rules.regulationSubstitutionWindows +
                    if (isExtraTime) input.rules.extraTimeAdditionalWindows else 0
                val opensNewWindow = !isInterval && event.minute !in next.substitutionWindowMinutes
                if (opensNewWindow && next.substitutionWindowMinutes.size >= maxWindows) {
                    return MatchEventReduction.Rejected(state, "Substitution window limit reached")
                }
                val outgoing = event.relatedParticipantId
                    ?: return MatchEventReduction.Rejected(state, "Substitution requires outgoing participant")
                if (participant == null) return MatchEventReduction.Rejected(state, "Substitution requires incoming participant")
                if (participant.side != related?.side) {
                    return MatchEventReduction.Rejected(state, "Substitution sides must match")
                }
                if (outgoing !in next.activeParticipantIds && outgoing !in next.injuredParticipantIds) {
                    return MatchEventReduction.Rejected(state, "Outgoing participant is not on the pitch")
                }
                if (participant.id in next.activeParticipantIds || participant.id in next.dismissedParticipantIds ||
                    participant.id in next.injuredParticipantIds) {
                    return MatchEventReduction.Rejected(state, "Incoming participant is not eligible")
                }
                if (participant.id in next.substitutedOutParticipantIds && !input.rules.returnSubstitutionsEnabled) {
                    return MatchEventReduction.Rejected(state, "Return substitutions are disabled")
                }
                next = next.copy(
                    activeParticipantIds = next.activeParticipantIds - outgoing + participant.id,
                    substitutedOutParticipantIds = if (input.rules.returnSubstitutionsEnabled)
                        next.substitutedOutParticipantIds - participant.id + outgoing
                    else next.substitutedOutParticipantIds + outgoing,
                    substitutionsUsed = next.substitutionsUsed + 1,
                    substitutionWindowMinutes = if (isInterval) next.substitutionWindowMinutes
                        else next.substitutionWindowMinutes + event.minute
                )
            }
            MatchEventType.ABANDONED -> next = next.copy(abandoned = true)
            else -> Unit
        }
        return MatchEventReduction.Applied(next)
    }

    fun replay(input: MatchSimulationInput, events: List<MatchEvent>): MatchEventReduction {
        var state = MatchLedgerState.initial(input)
        events.forEach { event ->
            when (val result = reduce(state, event, input)) {
                is MatchEventReduction.Applied -> state = result.state
                is MatchEventReduction.Duplicate -> state = result.state
                is MatchEventReduction.Rejected -> return result
            }
        }
        return MatchEventReduction.Applied(state)
    }
}
