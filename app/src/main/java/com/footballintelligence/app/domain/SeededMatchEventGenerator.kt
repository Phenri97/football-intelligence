package com.footballintelligence.app.domain

import kotlin.random.Random

/**
 * Mode-independent seeded source of typed match events.
 *
 * Probability profiles are derived by each simulation adapter from the same football inputs;
 * this class owns deterministic event selection, participant selection and event identity.
 */
data class MatchEventGenerationProfile(
    val homeGoalProbability: Double = 0.0,
    val awayGoalProbability: Double = 0.0,
    val homeYellowProbability: Double = 0.0,
    val awayYellowProbability: Double = 0.0,
    val homeRedProbability: Double = 0.0,
    val awayRedProbability: Double = 0.0,
    val homeInjuryProbability: Double = 0.0,
    val awayInjuryProbability: Double = 0.0,
    val homePenaltyProbability: Double = 0.0,
    val awayPenaltyProbability: Double = 0.0,
    val penaltyConversionProbability: Double = 0.76,
    val homeCornerProbability: Double = 0.0,
    val awayCornerProbability: Double = 0.0,
    val homeShotProbability: Double = 0.0,
    val awayShotProbability: Double = 0.0,
    val homeShotOnTargetProbability: Double = 0.42,
    val awayShotOnTargetProbability: Double = 0.40,
    val homeFoulProbability: Double = 0.0,
    val awayFoulProbability: Double = 0.0
) {
    init {
        val probabilities = listOf(
            homeGoalProbability, awayGoalProbability,
            homeYellowProbability, awayYellowProbability,
            homeRedProbability, awayRedProbability,
            homeInjuryProbability, awayInjuryProbability,
            homePenaltyProbability, awayPenaltyProbability,
            homeCornerProbability, awayCornerProbability,
            homeShotProbability, awayShotProbability,
            homeFoulProbability, awayFoulProbability
        )
        require(probabilities.all { it.isFinite() && it in 0.0..1.0 }) {
            "Event probabilities must be finite values between zero and one"
        }
        require(homeShotOnTargetProbability.isFinite() && homeShotOnTargetProbability in 0.0..1.0 &&
            awayShotOnTargetProbability.isFinite() && awayShotOnTargetProbability in 0.0..1.0) {
            "Shot on-target probabilities must be between zero and one"
        }
        require(penaltyConversionProbability.isFinite() && penaltyConversionProbability in 0.0..1.0) {
            "Penalty conversion probability must be between zero and one"
        }
        require(probabilities.sum() <= 1.0) {
            "The combined event probability for one tick cannot exceed one"
        }
    }
}

object SeededMatchEventGenerator {
    private data class Candidate(
        val type: MatchEventType,
        val side: MatchSide,
        val probability: Double,
        val requiresParticipant: Boolean
    )

    /**
     * Returns at most one event for a simulation tick. Empty ticks do not advance the event
     * sequence; the minute is included in the random stream so restore/replay remains stable.
     */
    fun generate(
        input: MatchSimulationInput,
        ledger: MatchLedgerState,
        minute: Int,
        period: MatchPeriod,
        profile: MatchEventGenerationProfile
    ): MatchEvent? {
        require(minute >= ledger.lastMinute) { "Generation minute cannot move backwards" }
        val candidates = listOf(
            Candidate(MatchEventType.GOAL, MatchSide.HOME, profile.homeGoalProbability, true),
            Candidate(MatchEventType.GOAL, MatchSide.AWAY, profile.awayGoalProbability, true),
            Candidate(MatchEventType.YELLOW_CARD, MatchSide.HOME, profile.homeYellowProbability, true),
            Candidate(MatchEventType.YELLOW_CARD, MatchSide.AWAY, profile.awayYellowProbability, true),
            Candidate(MatchEventType.RED_CARD, MatchSide.HOME, profile.homeRedProbability, true),
            Candidate(MatchEventType.RED_CARD, MatchSide.AWAY, profile.awayRedProbability, true),
            Candidate(MatchEventType.INJURY, MatchSide.HOME, profile.homeInjuryProbability, true),
            Candidate(MatchEventType.INJURY, MatchSide.AWAY, profile.awayInjuryProbability, true),
            Candidate(MatchEventType.PENALTY_SCORED, MatchSide.HOME,
                profile.homePenaltyProbability * profile.penaltyConversionProbability, true),
            Candidate(MatchEventType.PENALTY_MISSED, MatchSide.HOME,
                profile.homePenaltyProbability * (1.0 - profile.penaltyConversionProbability), true),
            Candidate(MatchEventType.PENALTY_SCORED, MatchSide.AWAY,
                profile.awayPenaltyProbability * profile.penaltyConversionProbability, true),
            Candidate(MatchEventType.PENALTY_MISSED, MatchSide.AWAY,
                profile.awayPenaltyProbability * (1.0 - profile.penaltyConversionProbability), true),
            Candidate(MatchEventType.CORNER, MatchSide.HOME, profile.homeCornerProbability, false),
            Candidate(MatchEventType.CORNER, MatchSide.AWAY, profile.awayCornerProbability, false),
            Candidate(MatchEventType.SHOT, MatchSide.HOME,
                profile.homeShotProbability * (1.0 - profile.homeShotOnTargetProbability), true),
            Candidate(MatchEventType.SHOT_ON_TARGET, MatchSide.HOME,
                profile.homeShotProbability * profile.homeShotOnTargetProbability, true),
            Candidate(MatchEventType.SHOT, MatchSide.AWAY,
                profile.awayShotProbability * (1.0 - profile.awayShotOnTargetProbability), true),
            Candidate(MatchEventType.SHOT_ON_TARGET, MatchSide.AWAY,
                profile.awayShotProbability * profile.awayShotOnTargetProbability, true),
            Candidate(MatchEventType.FOUL, MatchSide.HOME, profile.homeFoulProbability, false),
            Candidate(MatchEventType.FOUL, MatchSide.AWAY, profile.awayFoulProbability, false)
        ).filter { it.probability > 0.0 }

        if (candidates.isEmpty()) return null
        val randomSeed = input.seed xor (minute.toLong() shl 32) xor (ledger.lastSequence + 1L)
        val random = Random(randomSeed)
        val roll = random.nextDouble()
        var cumulative = 0.0
        val selected = candidates.firstOrNull { candidate ->
            cumulative += candidate.probability
            roll < cumulative
        } ?: return null

        val eligible = input.participants.asSequence()
            .filter { it.side == selected.side && it.id in ledger.activeParticipantIds }
            .sortedBy { it.id }
            .toList()
        val actor = if (selected.requiresParticipant) {
            if (eligible.isEmpty()) return null
            eligible[random.nextInt(eligible.size)]
        } else null

        val sequence = ledger.lastSequence + 1L
        return MatchEvent(
            eventId = "${input.fixtureId}:$sequence",
            sequence = sequence,
            minute = minute,
            period = period,
            type = selected.type,
            side = selected.side,
            participantId = actor?.id
        )
    }
}
