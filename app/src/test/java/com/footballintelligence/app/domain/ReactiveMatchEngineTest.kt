package com.footballintelligence.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ReactiveMatchEngineTest {
    private fun team() = AlphaGameState.initial().startNewCareer(CareerSeasonEngine.clubs.first(), "Teste")

    @Test
    fun exhaustedSubstitutionWindowsRejectNewStoppageButAllowSameWindowBatch() {
        val state = team()
        val players = state.players
        val lineup = players.take(11).map { it.name }
        val bench = players.drop(11).take(3)
        val atLimit = LiveMatchState(
            opponent = "Rival",
            opponentStrength = 60.0,
            home = true,
            minute = 70,
            phase = "SECOND_HALF",
            activeLineup = lineup,
            substitutionWindowsUsed = 3,
            lastSubstitutionWindowMinute = 65
        )
        val exhaustedWindow = atLimit.copy(isStoppage = true)
        val rejected = ReactiveMatchEngine.requestSubstitution(exhaustedWindow, state, lineup[0], bench[0].name)
        assertSame(exhaustedWindow, rejected.first)
        assertTrue(rejected.second.contains("janelas"))

        val sameWindow = atLimit.copy(isStoppage = true, lastSubstitutionWindowMinute = 70)
        val accepted = ReactiveMatchEngine.requestSubstitution(sameWindow, state, lineup[0], bench[0].name)
        assertEquals(3, accepted.first.substitutionWindowsUsed)
        assertTrue(accepted.second.contains("Substituição realizada"))
    }

    @Test
    fun liveScoreAndTypedLedgerRemainConsistentAtFullTime() {
        val squad = team()
        val initial = ReactiveMatchEngine.start(
            "Rival FC", 61.0, home = true, seed = 2468,
            startingLineup = squad.startingLineup,
            opponentLineup = (1..11).map { "Rival $it" }
        )
        val finished = (1..110).fold(initial) { match, _ ->
            if (match.finished) match else ReactiveMatchEngine.advance(match, squad)
        }
        val ledger = finished.typedLedgerState!!

        assertEquals(finished.homeGoals, ledger.homeGoals)
        assertEquals(finished.awayGoals, ledger.awayGoals)
        assertEquals(finished.events.size, finished.typedEventCursor)
        assertEquals(finished.typedEvents.size.toLong(), ledger.lastSequence)
    }

    @Test
    fun liveCardsDismissalsAndInjuriesUseTheSharedSeededEventStream() {
        val squad = team()
        fun simulate(seed: Int): LiveMatchState {
            var match = ReactiveMatchEngine.start(
                "Rival FC", 61.0, home = true, seed = seed,
                startingLineup = squad.startingLineup,
                opponentLineup = (1..11).map { "Rival $it" }
            )
            repeat(100) {
                if (!match.finished) match = ReactiveMatchEngine.advance(match, squad)
            }
            return match
        }

        val matches = (1..24).map(::simulate)
        val events = matches.flatMap { it.typedEvents }

        assertTrue("The shared stream should produce cautions", events.any { it.type == MatchEventType.YELLOW_CARD })
        assertTrue("The shared stream should produce direct dismissals", events.any { it.type == MatchEventType.RED_CARD })
        assertTrue("The shared stream should produce injuries", events.any { it.type == MatchEventType.INJURY })
        assertTrue(events.any { it.type == MatchEventType.PENALTY_SCORED || it.type == MatchEventType.PENALTY_MISSED })
        assertTrue(events.any { it.type == MatchEventType.CORNER })
        assertTrue(events.any { it.type == MatchEventType.FOUL })
        assertTrue(events.any { it.type == MatchEventType.SHOT })
        assertTrue(events.any { it.type == MatchEventType.SHOT_ON_TARGET })
        matches.forEach { match ->
            val ledger = match.typedLedgerState!!
            assertEquals(match.events.size, match.typedEventCursor)
            assertEquals(match.typedEvents.size.toLong(), ledger.lastSequence)
            assertEquals(match.homeGoals, ledger.homeGoals)
            assertEquals(match.awayGoals, ledger.awayGoals)
        }
        assertEquals(matches[10].typedEvents, simulate(11).typedEvents)
    }

    @Test
    fun liveAwayFixtureProjectsVenueSidesWithoutSwappingManagedScore() {
        val squad = team()
        val initial = ReactiveMatchEngine.start(
            "Rival FC", 61.0, home = false, seed = 1357,
            startingLineup = squad.startingLineup,
            opponentLineup = (1..11).map { "Rival $it" }
        )
        val advanced = (1..45).fold(initial) { match, _ -> ReactiveMatchEngine.advance(match, squad) }
        val ledger = advanced.typedLedgerState!!

        assertEquals(advanced.awayGoals, ledger.homeGoals)
        assertEquals(advanced.homeGoals, ledger.awayGoals)
    }

    @Test
    fun matchEventAlertHeadlinesAreClubRelativeRegardlessOfVenue() {
        assertEquals("GOL DO SEU TIME", LiveMatchEvent(12, "GOAL_HOME", "Gol").notificationHeadline())
        assertEquals("GOL DO ADVERSÁRIO", LiveMatchEvent(12, "GOAL_AWAY", "Gol").notificationHeadline())
        assertEquals("EXPULSÃO NO SEU TIME", LiveMatchEvent(30, "RED_HOME", "Vermelho").notificationHeadline())
        assertEquals("EXPULSÃO DO ADVERSÁRIO", LiveMatchEvent(30, "RED_AWAY", "Vermelho").notificationHeadline())
        assertEquals("ATENDIMENTO MÉDICO", LiveMatchEvent(44, "INJURY", "Lesão").notificationHeadline())
        assertEquals("SUBSTITUIÇÃO REALIZADA", LiveMatchEvent(60, "SUBSTITUTION", "Substituição").notificationHeadline())
        assertEquals("AMARELO PARA SEU TIME", LiveMatchEvent(70, "YELLOW_HOME", "Amarelo").notificationHeadline())
        assertEquals("AMARELO PARA O ADVERSÁRIO", LiveMatchEvent(70, "YELLOW_AWAY", "Amarelo").notificationHeadline())
        assertEquals("ATENDIMENTO MÉDICO DO ADVERSÁRIO", LiveMatchEvent(70, "INJURY_AWAY", "Atendimento").notificationHeadline())
        assertEquals("PARTIDA ABANDONADA", LiveMatchEvent(70, "MATCH_ABANDONED", "Abandono").notificationHeadline())
        assertEquals("DECISÃO POR PÊNALTIS", LiveMatchEvent(90, "PENALTY_SHOOTOUT", "Cobrança").notificationHeadline())
                assertEquals("PÊNALTI PARA SEU TIME", LiveMatchEvent(62, "PENALTY_HOME", "Pênalti").notificationHeadline())
                assertEquals("PÊNALTI PARA O ADVERSÁRIO", LiveMatchEvent(75, "PENALTY_AWAY", "Pênalti").notificationHeadline())
        assertEquals("CHANCE DE GOL DO SEU TIME", LiveMatchEvent(22, "CHANCE_HOME", "Chance").notificationHeadline())
        assertEquals("", LiveMatchEvent(5, "FOUL_AWAY", "Falta").notificationHeadline())
    }

    @Test
    fun matchAlertBatchKeepsEveryImportantEventInOrder() {
        val events = listOf(
            LiveMatchEvent(20, "SUBSTITUTION", "Saiu A; entrou B.", "B"),
            LiveMatchEvent(20, "GOAL_HOME", "Gol de C.", "C"),
            LiveMatchEvent(20, "FOUL_AWAY", "Falta do rival.")
        )
        assertEquals(
            listOf("SUBSTITUIÇÃO REALIZADA • Saiu A; entrou B.", "GOL DO SEU TIME • Gol de C."),
            matchEventAlertMessages(events, 0)
        )
        assertEquals(listOf("GOL DO SEU TIME • Gol de C."), matchEventAlertMessages(events, 1))
        assertTrue(matchEventAlertMessages(events, events.size).isEmpty())
    }

    @Test
    fun liveIntegrityAdapterCountsDismissalsAndInjuriesForBothTeams() {
        val squad = team().normalizeLineup()
        val managedLineup = squad.startingLineup
        val opponentLineup = (1..11).map { "Rival $it" }
        val match = ReactiveMatchEngine.start(
            "Rival", 60.0, true,
            startingLineup = managedLineup,
            opponentLineup = opponentLineup
        ).copy(
            activeLineup = managedLineup,
            events = listOf(
                LiveMatchEvent(10, "RED_HOME", "Expulsão", managedLineup[0]),
                LiveMatchEvent(20, "RED_HOME", "Expulsão", managedLineup[1]),
                LiveMatchEvent(30, "RED_HOME", "Expulsão", managedLineup[2]),
                LiveMatchEvent(40, "RED_HOME", "Expulsão", managedLineup[3]),
                LiveMatchEvent(50, "RED_HOME", "Expulsão", managedLineup[4]),
                LiveMatchEvent(60, "RED_AWAY", "Expulsão", opponentLineup[0]),
                LiveMatchEvent(61, "INJURY_AWAY", "Atendimento", opponentLineup[1])
            ),
            opponentDismissedNames = listOf(opponentLineup[0])
        )
        val integrity = LiveMatchIntegrityAdapter.evaluate(match, squad)
        assertEquals(6, integrity.teams.getValue(MatchTeamSide.MANAGED).onField)
        assertEquals(9, integrity.teams.getValue(MatchTeamSide.OPPONENT).onField)
        assertEquals(setOf(MatchTeamSide.MANAGED), integrity.teamsBelowMinimum)
        assertTrue(integrity.requiresAbandonment)
    }

    @Test
    fun substitutionLimitsComeFromTheKickoffCompetitionRulesSnapshot() {
        val squad = team().normalizeLineup()
        val lineup = squad.startingLineup
        val bench = squad.players.first { it.name !in lineup }
        val rules = CompetitionMatchRules(
            regulationSubstitutions = 2,
            regulationSubstitutionWindows = 1,
            extraTimeAdditionalSubstitutions = 0,
            extraTimeAdditionalWindows = 0
        )
        val atLimit = LiveMatchState(
            opponent = "Rival", opponentStrength = 60.0, home = true,
            activeLineup = lineup, substitutionsUsed = 2, isStoppage = true,
            matchRules = rules
        )
        val rejected = ReactiveMatchEngine.requestSubstitution(atLimit, squad, lineup.first(), bench.name)
        assertTrue(rejected.second.contains("Limite de substituições"))
    }

    @Test
    fun injuredPlayerLeavesActivePlayButCanBeReplacedAtTheNextStoppage() {
        val squad = team().normalizeLineup()
        val lineup = squad.startingLineup
        val injured = lineup.first()
        val substitute = squad.players.first { it.name !in lineup && it.injuryDays == 0 }
        val match = ReactiveMatchEngine.start("Rival", 60.0, true, startingLineup = lineup).copy(
            activeLineup = lineup,
            events = listOf(LiveMatchEvent(25, "INJURY", "Atendimento", injured))
        )
        assertTrue(ReactiveMatchEngine.substitutionEligibleStarters(match, squad).none { it.name == injured })
        val request = ReactiveMatchEngine.requestSubstitution(match, squad, injured, substitute.name)
        assertTrue(request.second.contains("solicitada") || request.second.contains("Substituição realizada"))
        assertTrue(request.first.pendingSubstitutions.any { it.outgoing == injured && it.incoming == substitute.name })
    }

    @Test
    fun matchIsAbandonedWhenManagedTeamFallsBelowSevenPlayers() {
        val squad = team().normalizeLineup()
        val six = squad.startingLineup.take(6)
        val match = ReactiveMatchEngine.start(
            "Rival", 60.0, true, seed = 81, startingLineup = six
        )
        val result = ReactiveMatchEngine.advance(match, squad.copy(startingLineup = six))
        assertEquals("ABANDONED", result.phase)
        assertTrue(result.finished)
        assertTrue(result.abandonmentPending)
        assertEquals(squad.clubName, result.abandonedTeam)
    }

    @Test
    fun matchIsAbandonedWhenOpponentFallsBelowSevenPlayers() {
        val squad = team().normalizeLineup()
        val opponentSix = (1..6).map { "Rival $it" }
        val match = ReactiveMatchEngine.start(
            "Rival", 60.0, true, seed = 82,
            startingLineup = squad.startingLineup,
            opponentLineup = opponentSix
        )
        val result = ReactiveMatchEngine.advance(match, squad)
        assertEquals("ABANDONED", result.phase)
        assertTrue(result.abandonmentPending)
        assertEquals("Rival", result.abandonedTeam)
    }

    @Test
    fun kickoffCreatesAnElevenPlayerOpponentWhenNoImportedSquadExists() {
        val match = ReactiveMatchEngine.start("Rival", 60.0, true)
        assertEquals(11, match.opponentLineup.size)
        assertTrue(match.opponentLineup.distinct().size == 11)
    }

    @Test fun kickoffDoesNotPrecalculateScore() {
        val match = ReactiveMatchEngine.start("Rival", 65.0, true)
        assertEquals(0, match.minute)
        assertEquals(0, match.homeGoals)
        assertEquals(0, match.awayGoals)
        assertTrue(match.events.isEmpty())
    }

    @Test fun eachAdvanceResolvesExactlyOneMinute() {
        var match = ReactiveMatchEngine.start("Rival", 65.0, true)
        val team = team()
        repeat(17) { match = ReactiveMatchEngine.advance(match, team) }
        assertEquals(17, match.minute)
        assertTrue(match.events.all { it.minute in 1..17 })
    }

    @Test fun matchStopsAtNinetyMinutes() {
        var match = ReactiveMatchEngine.start("Rival", 65.0, true)
        repeat(110) { if (!match.finished) match = ReactiveMatchEngine.advance(match, team()) }
        assertTrue(match.finished)
        assertEquals("FINISHED", match.phase)
    }

    @Test fun goalsIncludeScorerAndOptionalAssist() {
        var match = ReactiveMatchEngine.start("Rival", 10.0, true, seed = 99)
        val team = team()
        repeat(110) { if (!match.finished && match.phase != "PENALTIES") match = ReactiveMatchEngine.advance(match, team) }
        val goals = match.events.filter { it.kind == "GOAL_HOME" }
        assertTrue("Expected at least one home goal for this deterministic test seed", goals.isNotEmpty())
        assertTrue(goals.all { !it.playerName.isNullOrBlank() })
        assertTrue(goals.all { it.description.contains(it.playerName.orEmpty()) })
    }

    @Test fun emptyEligibleSquadDoesNotCrashOnHomeChance() {
        val exhausted = team().copy(players = emptyList(), startingLineup = emptyList())
        var match = ReactiveMatchEngine.start("Rival", 10.0, true, seed = 99)
        repeat(110) { if (!match.finished) match = ReactiveMatchEngine.advance(match, exhausted) }
        assertTrue(match.finished || match.phase == "PENALTIES")
        assertFalse(match.events.any { it.kind == "GOAL_HOME" })
    }

    @Test fun completedMatchUpdatesPlayerCareerStatistics() {
        val team = team()
        val lineup = team.players.take(11).map { it.name }
        val scorer = lineup.first()
        val assist = lineup[1]
        val updated = team.recordMatchPlayerStats(lineup, listOf(
            LiveMatchEvent(12, "GOAL_HOME", "Gol", scorer, assist)
        ))
        val scorerStats = updated.players.first { it.name == scorer }
        val assistStats = updated.players.first { it.name == assist }
        assertEquals(1, scorerStats.appearances)
        assertEquals(1, scorerStats.goals)
        assertEquals(1, scorerStats.careerGoals)
        assertEquals(1, assistStats.assists)
        assertEquals(1, assistStats.careerAppearances)
    }

    @Test fun tacticalStateIsReadDuringEveryMinute() {
        var match = ReactiveMatchEngine.start("Rival", 65.0, true)
        val defensive = team().copy(tacticalApproach = "Defensiva")
        val offensive = defensive.copy(tacticalApproach = "Ofensiva")
        repeat(20) { match = ReactiveMatchEngine.advance(match, defensive) }
        val before = match.minute
        match = ReactiveMatchEngine.advance(match, offensive)
        assertEquals(before + 1, match.minute)
    }

    @Test fun awayMatchScoreLabelKeepsManagedClubOnTheLeft() {
        val match = ReactiveMatchEngine.start("Rival", 65.0, home = false)
            .copy(homeGoals = 2, awayGoals = 1)
        assertEquals("Meu Clube 2 x 1 Rival", ReactiveMatchEngine.scoreLabel(match, "Meu Clube"))
    }

    @Test fun homeMatchScoreLabelShowsManagedClubFirst() {
        val match = ReactiveMatchEngine.start("Rival", 65.0, home = true)
            .copy(homeGoals = 1, awayGoals = 3)
        assertEquals("Meu Clube 1 x 3 Rival", ReactiveMatchEngine.scoreLabel(match, "Meu Clube"))
    }

    @Test fun completedMatchPersistsFitnessInjuryAndDisciplineEffects() {
        val original = team()
        val starter = original.players.first()
        val lineup = original.players.take(11).map { it.name }
        val events = listOf(
            LiveMatchEvent(12, "YELLOW_HOME", "Amarelo", starter.name),
            LiveMatchEvent(34, "INJURY", "Atendimento", starter.name),
            LiveMatchEvent(71, "RED_HOME", "Expulsão", starter.name)
        )
        val updated = original.recordMatchPlayerStats(lineup, events)
        val revised = updated.players.first { it.name == starter.name }
        assertEquals(starter.fitness - 8, revised.fitness)
        assertEquals(7, revised.injuryDays)
        assertEquals(1, revised.yellowCardsSeason)
        assertEquals(1, revised.redCardsSeason)
        assertEquals(1, revised.suspensionMatches)
        assertEquals(1, revised.appearances)
    }

    @Test fun recoveryAdvancesWithCalendarNotWithEachFixture() {
        val original = team()
        val unavailable = original.players.first().copy(injuryDays = 7, suspensionMatches = 1)
        val prepared = original.copy(players = listOf(unavailable) + original.players.drop(1))
        assertEquals(7, prepared.players.first { it.name == unavailable.name }.injuryDays)
        val sameWeek = prepared.advanceCalendarWeeks(0)
        assertEquals(7, sameWeek.players.first { it.name == unavailable.name }.injuryDays)
        val nextWeek = sameWeek.advanceCalendarWeeks(1)
        val recovered = nextWeek.players.first { it.name == unavailable.name }
        assertEquals(0, recovered.injuryDays)
        assertEquals(1, recovered.suspensionMatches)
        assertEquals((unavailable.fitness + 8).coerceAtMost(100), recovered.fitness)
        val afterFixture = nextWeek.recordMatchPlayerStats(emptyList(), emptyList())
        assertEquals(0, afterFixture.players.first { it.name == unavailable.name }.suspensionMatches)
    }

    @Test
    fun everyAdditionalFiveYellowCardsTriggerAnotherSuspension() {
        val original = team()
        val player = original.players.first().copy(yellowCardsSeason = 9)
        val prepared = original.copy(players = listOf(player) + original.players.drop(1))
        val updated = prepared.recordMatchPlayerStats(
            listOf(player.name),
            listOf(LiveMatchEvent(34, "YELLOW_HOME", "Amarelo", player.name)),
            "yellow-threshold-10"
        )
        val revised = updated.players.first { it.name == player.name }

        assertEquals(10, revised.yellowCardsSeason)
        assertEquals(1, revised.suspensionMatches)
    }

    @Test
    fun yellowCardsBelowNextFiveCardThresholdDoNotTriggerSuspension() {
        val original = team()
        val player = original.players.first().copy(yellowCardsSeason = 8)
        val prepared = original.copy(players = listOf(player) + original.players.drop(1))
        val updated = prepared.recordMatchPlayerStats(
            listOf(player.name),
            listOf(LiveMatchEvent(34, "YELLOW_HOME", "Amarelo", player.name)),
            "yellow-below-threshold"
        )

        assertEquals(9, updated.players.first { it.name == player.name }.yellowCardsSeason)
        assertEquals(0, updated.players.first { it.name == player.name }.suspensionMatches)
    }

    @Test
    fun dismissedStartingElevenIsNotAutomaticallyReplacedByTheBench() {
        val squad = team().normalizeLineup()
        val dismissals = squad.startingLineup.mapIndexed { index, name ->
            LiveMatchEvent(index, "RED_HOME", "Expulsão", name)
        }
        val match = ReactiveMatchEngine.start("Rival", 60.0, true).copy(events = dismissals)

        val advanced = ReactiveMatchEngine.advance(match, squad)

        assertTrue(advanced.playerMinutes.isEmpty())
        assertFalse(advanced.events.any { it.kind == "GOAL_HOME" })
    }

    @Test
    fun redCardsImproveTheOpponentsEdgeAndHurtTheDismissedSide() {
        val base = ReactiveMatchEngine.start("Rival", 60.0, true)
        val managedClubDismissal = base.copy(homeRedCards = 1)
        val opponentDismissal = base.copy(awayRedCards = 1)

        assertEquals(-9.0, ReactiveMatchEngine.redCardAttackEdge(managedClubDismissal), 0.0)
        assertEquals(9.0, ReactiveMatchEngine.redCardAttackEdge(opponentDismissal), 0.0)
        assertEquals(0.0, ReactiveMatchEngine.redCardAttackEdge(base), 0.0)
    }

    @Test
    fun dismissedPlayerCannotBeSelectedAsSubstitutionOutgoing() {
        val squad = team().normalizeLineup()
        val dismissed = squad.startingLineup.first()
        val match = ReactiveMatchEngine.start("Rival", 60.0, true).copy(
            events = listOf(LiveMatchEvent(35, "RED_HOME", "Expulsão", dismissed))
        )

        val eligible = ReactiveMatchEngine.substitutionEligibleStarters(match, squad)

        assertFalse(eligible.any { it.name == dismissed })
        assertEquals(10, eligible.size)
    }

    @Test
    fun brazilCupSuspendedPlayerCannotEnterAsSubstitute() {
        val base = team().copy(activeCompetitionId = BrazilCupCareerEngine.competitionId).normalizeLineup()
        val outgoing = base.startingLineup.first()
        val suspended = base.players.first { it.name !in base.startingLineup }
            .copy(brazilCupSuspensionMatches = 1)
        val squad = base.copy(players = base.players.map { if (it.name == suspended.name) suspended else it })
        val match = ReactiveMatchEngine.start("Rival", 60.0, true, startingLineup = base.startingLineup)
        val rejected = ReactiveMatchEngine.requestSubstitution(match, squad, outgoing, suspended.name)

        assertTrue(rejected.second.contains("não está apto"))
        assertFalse(suspended.name in rejected.first.activeLineup)
    }

    @Test
    fun brazilCupSuspendedPlayerDoesNotAccumulateLiveMatchMinutes() {
        val base = team().copy(activeCompetitionId = BrazilCupCareerEngine.competitionId).normalizeLineup()
        val suspendedName = base.startingLineup.first()
        val squad = base.copy(players = base.players.map {
            if (it.name == suspendedName) it.copy(brazilCupSuspensionMatches = 1) else it
        })
        val match = ReactiveMatchEngine.start("Rival", 60.0, true, startingLineup = base.startingLineup)
        val advanced = ReactiveMatchEngine.advance(match, squad)

        assertFalse(suspendedName in advanced.playerMinutes)
    }

    @Test
    fun brazilCupSuspendedPlayerIsExcludedFromFormationFit() {
        val base = team().copy(activeCompetitionId = BrazilCupCareerEngine.competitionId).normalizeLineup()
        val suspendedName = base.startingLineup.first()
        val squad = base.copy(players = base.players.map {
            if (it.name == suspendedName) it.copy(brazilCupSuspensionMatches = 1) else it
        })

        assertTrue(ReactiveMatchEngine.formationFitScore(squad) < ReactiveMatchEngine.formationFitScore(base))
    }

    @Test fun substituteAlsoReceivesAppearanceAndGoalCredit() {
        val original = team()
        val outgoing = original.players.first()
        val substitute = original.players.last()
        val participants = original.players.take(11).map { it.name } + substitute.name
        val events = listOf(LiveMatchEvent(78, "GOAL_HOME", "Gol do substituto", substitute.name))
        val updated = original.recordMatchPlayerStats(participants, events)
        assertEquals(1, updated.players.first { it.name == outgoing.name }.appearances)
        assertEquals(1, updated.players.first { it.name == substitute.name }.appearances)
        assertEquals(1, updated.players.first { it.name == substitute.name }.goals)
    }

    @Test fun matchAdvancementPreservesSubstitutionAndParticipantHistory() {
        val participantNames = team().players.take(12).map { it.name }
        val match = ReactiveMatchEngine.start("Rival FC", 55.0, true)
            .copy(substitutionsUsed = 3, participants = participantNames)
        val advanced = ReactiveMatchEngine.advance(match, team())
        assertEquals(3, advanced.substitutionsUsed)
        assertEquals(participantNames, advanced.participants)
    }

    @Test fun fullMatchProducesConsistentShotAndPossessionStatistics() {
        val squad = team()
        val initial = ReactiveMatchEngine.start("Rival FC", 58.0, true, seed = 1234)
        val result = (1..90).fold(initial) { match, _ -> ReactiveMatchEngine.advance(match, squad) }
        assertEquals(90, result.clubPossessionMinutes + result.opponentPossessionMinutes)
        assertTrue(result.clubShots >= result.homeGoals)
        assertTrue(result.opponentShots >= result.awayGoals)
        assertTrue(result.clubShotsOnTarget >= result.homeGoals)
        assertTrue(result.opponentShotsOnTarget >= result.awayGoals)
        assertTrue(result.clubShotsOnTarget <= result.clubShots)
        assertTrue(result.opponentShotsOnTarget <= result.opponentShots)
        assertTrue(result.clubCorners >= 0 && result.opponentCorners >= 0)
        assertTrue(result.clubFouls >= 0 && result.opponentFouls >= 0)
    }

    @Test fun matchStatisticsAreDeterministicForTheSameSeedAndInputs() {
        val squad = team()
        fun simulate(): LiveMatchState {
            var match = ReactiveMatchEngine.start("Rival FC", 58.0, true, seed = 4321)
            repeat(110) { if (!match.finished && match.phase != "PENALTIES") match = ReactiveMatchEngine.advance(match, squad) }
            return match
        }
        val first = simulate()
        val second = simulate()
        assertEquals(first.clubShots, second.clubShots)
        assertEquals(first.opponentShots, second.opponentShots)
        assertEquals(first.clubPossessionMinutes, second.clubPossessionMinutes)
        assertEquals(first.events, second.events)
    }

    @Test
    fun tacticalApproachesTradeAttackForDefensiveRisk() {
        val balancedAttack = ReactiveMatchEngine.tacticalAttackModifier("Equilibrada")
        val balancedRisk = ReactiveMatchEngine.tacticalRiskModifier("Equilibrada")

        assertTrue(ReactiveMatchEngine.tacticalAttackModifier("Ofensiva") > balancedAttack)
        assertTrue(ReactiveMatchEngine.tacticalRiskModifier("Ofensiva") > balancedRisk)
        assertTrue(ReactiveMatchEngine.tacticalAttackModifier("Defensiva") < balancedAttack)
        assertTrue(ReactiveMatchEngine.tacticalRiskModifier("Defensiva") < balancedRisk)
        assertTrue(ReactiveMatchEngine.tacticalRiskModifier("Contra-ataque") < balancedRisk)
    }

    @Test
    fun formationFitRecognizesCommonEnglishPositionAliases() {
        val base = team()
        val positions = listOf("GK", "CB", "CB", "LWB", "RWB", "CDM", "CM", "CAM", "LW", "RW", "CF")
        val eleven = base.players.take(11).mapIndexed { index, player ->
            player.copy(position = positions[index])
        }
        val aligned = base.copy(
            players = eleven + base.players.drop(11),
            startingLineup = eleven.map { it.name },
            formation = "4-3-3"
        )

        assertEquals(100, ReactiveMatchEngine.formationFitScore(aligned))
    }

    @Test
    fun formationFitRewardsAStartingElevenThatMatchesTheSelectedShape() {
        val base = team()
        val positions = listOf("GOL", "ZAG", "ZAG", "LE", "LD", "VOL", "MC", "MEI", "PE", "PD", "ATA")
        val eleven = base.players.take(11).mapIndexed { index, player -> player.copy(position = positions[index]) }
        val aligned = base.copy(
            players = eleven + base.players.drop(11),
            startingLineup = eleven.map { it.name },
            formation = "4-3-3"
        )
        val mismatched = aligned.copy(formation = "5-4-1")

        assertEquals(100, ReactiveMatchEngine.formationFitScore(aligned))
        assertTrue(ReactiveMatchEngine.formationFitScore(mismatched) < 100)
    }

    @Test
    fun formationFitPenalizesMissingGoalkeeperAndIncompleteLineup() {
        val base = team()
        val eleven = base.players.take(11).mapIndexed { index, player ->
            player.copy(position = if (index == 0) "ATA" else "ZAG")
        }
        val malformed = base.copy(players = eleven, startingLineup = eleven.take(10).map { it.name })
        assertTrue(ReactiveMatchEngine.formationFitScore(malformed) < 70)
    }

    @Test
    fun medicalAndPitchFacilitiesReduceInjuryRisk() {
        val base = team()
        val basic = base.copy(medicalCenterLevel = 1, pitchQualityLevel = 1)
        val improvedMedical = basic.copy(medicalCenterLevel = 5)
        val improvedPitch = basic.copy(pitchQualityLevel = 5)

        assertTrue(ReactiveMatchEngine.injuryRisk(improvedMedical) < ReactiveMatchEngine.injuryRisk(basic))
        assertTrue(ReactiveMatchEngine.injuryRisk(improvedPitch) < ReactiveMatchEngine.injuryRisk(basic))
    }

    @Test
    fun pitchQualityBenefitsTheClubOnlyWhenPlayingAtHome() {
        val basic = team().copy(pitchQualityLevel = 1)
        val improved = basic.copy(pitchQualityLevel = 5)

        assertTrue(ReactiveMatchEngine.homePitchBonus(improved, true) > ReactiveMatchEngine.homePitchBonus(basic, true))
        assertEquals(0.0, ReactiveMatchEngine.homePitchBonus(improved, false), 0.0)
    }

    @Test
    fun eachAdvanceTracksMinutesForTheActiveStartingEleven() {
        val squad = team().normalizeLineup()
        val initial = ReactiveMatchEngine.start("Rival", 60.0, true, seed = 1234)
            .copy(participants = squad.startingLineup)
        val result = (1..10).fold(initial) { match, _ -> ReactiveMatchEngine.advance(match, squad) }

        assertEquals(11, result.playerMinutes.size)
        val interruptedPlayers = result.events
            .filter { it.kind == "INJURY" || it.kind == "RED_HOME" }
            .mapNotNull { it.playerName }
            .toSet()
        val uninterruptedPlayers = squad.startingLineup - interruptedPlayers
        assertTrue(uninterruptedPlayers.all { result.playerMinutes[it] == 10 })
        assertTrue(interruptedPlayers.all { (result.playerMinutes[it] ?: 0) in 1..10 })
    }

    @Test
    fun substitutionChangesWhichPlayersAccumulateMinutes() {
        val squad = team().normalizeLineup()
        val initialLineup = squad.startingLineup
        val outgoing = initialLineup.first()
        val incoming = squad.players.first { it.name !in initialLineup && it.fitness >= 40 }
        var match = ReactiveMatchEngine.start("Rival", 60.0, true, seed = 9876, startingLineup = initialLineup)
            .copy(participants = initialLineup)
        repeat(10) { match = ReactiveMatchEngine.advance(match, squad) }
        match = match.copy(isStoppage = false)
        val request = ReactiveMatchEngine.requestSubstitution(match, squad, outgoing, incoming.name)
        match = request.first.copy(isStoppage = true)
        repeat(5) { match = ReactiveMatchEngine.advance(match, squad) }

        assertEquals(10, match.playerMinutes[outgoing])
        assertEquals(5, match.playerMinutes[incoming.name])
        assertEquals(15, match.playerMinutes[initialLineup[1]])
    }

    @Test
    fun matchFitnessLossIsProportionalToMinutesPlayed() {
        val squad = team()
        val lineup = squad.players.take(11).map { it.name }
        val fullMatchPlayer = lineup.first()
        val substitute = squad.players.last().name
        val minutes = lineup.associateWith { 90 } + (substitute to 15)
        val updated = squad.recordMatchPlayerStats(
            lineup + substitute, emptyList(), "minutes-fixture", minutes
        )

        assertEquals(squad.players.first { it.name == fullMatchPlayer }.fitness - 8,
            updated.players.first { it.name == fullMatchPlayer }.fitness)
        assertEquals(squad.players.first { it.name == substitute }.fitness - 2,
            updated.players.first { it.name == substitute }.fitness)
        assertEquals(1, updated.players.first { it.name == substitute }.appearances)
        assertEquals(90, updated.players.first { it.name == fullMatchPlayer }.minutesPlayedSeason)
        assertEquals(90, updated.players.first { it.name == fullMatchPlayer }.careerMinutesPlayed)
        assertEquals(15, updated.players.first { it.name == substitute }.minutesPlayedSeason)
        assertEquals(15, updated.players.first { it.name == substitute }.careerMinutesPlayed)
    }

    @Test
    fun dismissedPlayerStopsAccumulatingMinutesAfterTheSendingOff() {
        val squad = team().normalizeLineup()
        val dismissed = squad.startingLineup.first()
        val initial = ReactiveMatchEngine.start("Rival", 60.0, true, seed = 4567).copy(
            minute = 1,
            homeRedCards = 1,
            participants = squad.startingLineup,
            events = listOf(LiveMatchEvent(1, "RED_HOME", "Expulsão", dismissed)),
            playerMinutes = mapOf(dismissed to 1)
        )
        val advanced = ReactiveMatchEngine.advance(initial, squad)

        assertEquals(1, advanced.playerMinutes[dismissed])
        assertTrue(advanced.playerMinutes.filterKeys { it != dismissed }.values.all { it == 1 })
        assertTrue(dismissed !in advanced.activeLineup)
    }

    @Test
    fun regularMatchHasHalfTimeAndAddedTime() {
        val squad = team()
        var match = ReactiveMatchEngine.start("Rival", 60.0, true)
        repeat(47) { match = ReactiveMatchEngine.advance(match, squad) }
        assertEquals("HALF_TIME", match.phase)
        assertEquals("45+2'", ReactiveMatchEngine.displayTime(match))
        repeat(49) { match = ReactiveMatchEngine.advance(match, squad) }
        assertTrue(match.finished)
        assertEquals("FINISHED", match.phase)
    }

    @Test
    fun twoLeggedSecondLegChecksAggregateScoreBeforeExtraTime() {
        val secondLeg = ReactiveMatchEngine.start(
            "Rival", 60.0, true, knockout = true,
            aggregateClubGoals = 1, aggregateOpponentGoals = 0
        )

        assertFalse(ReactiveMatchEngine.isAggregateLevel(secondLeg, 0, 0))
        assertTrue(ReactiveMatchEngine.isAggregateLevel(secondLeg, 0, 1))
    }

    @Test
    fun knockoutMatchCanReachExtraTimeAndPenaltyShootout() {
        val squad = team().normalizeLineup()
        var match = ReactiveMatchEngine.start("Rival", 60.0, true, knockout = true, startingLineup = squad.startingLineup)
        repeat(47) { match = ReactiveMatchEngine.advance(match, squad) }
        repeat(49) { match = ReactiveMatchEngine.advance(match, squad) }
        if (match.phase == "EXTRA_TIME_BREAK") {
            repeat(16) { match = ReactiveMatchEngine.advance(match, squad) }
            assertEquals("EXTRA_TIME_HALF_TIME", match.phase)
            repeat(16) { match = ReactiveMatchEngine.advance(match, squad) }
            if (match.phase == "PENALTIES") {
                repeat(12) { if (!match.finished) match = ReactiveMatchEngine.takePenaltyRound(match, squad) }
                assertTrue(match.finished)
            } else assertTrue(match.finished)
        } else assertTrue(match.finished)
    }

    @Test
    fun penaltyShootoutExcludesInjuredDismissedAndSubstitutedPlayers() {
        val squad = team().normalizeLineup()
        val excluded = squad.startingLineup.take(3)
        val match = ReactiveMatchEngine.start(
            "Rival", 60.0, true, knockout = true, startingLineup = squad.startingLineup
        ).copy(
            phase = "PENALTIES",
            activeLineup = squad.startingLineup,
            substitutedOutNames = listOf(excluded[0]),
            events = listOf(
                LiveMatchEvent(120, "RED_HOME", "Expulso", excluded[1]),
                LiveMatchEvent(120, "INJURY", "Lesionado", excluded[2])
            )
        )

        val afterKick = ReactiveMatchEngine.takePenaltyRound(match, squad)
        val kicker = afterKick.events.last { it.kind == "PENALTY_SHOOTOUT" }.playerName
            ?: throw AssertionError("A penalty shooter should be selected from the eligible lineup.")

        assertTrue(kicker !in excluded)
        assertTrue(kicker in squad.startingLineup)
    }

    @Test
    fun openPlaySubstitutionIsQueuedUntilStoppage() {
        val squad = team().normalizeLineup()
        val outgoing = squad.startingLineup.first()
        val incoming = squad.players.first { it.name !in squad.startingLineup && it.injuryDays == 0 && it.suspensionMatches == 0 && it.fitness >= 40 }
        val match = ReactiveMatchEngine.start("Rival", 60.0, true, startingLineup = squad.startingLineup)
        val requested = ReactiveMatchEngine.requestSubstitution(match, squad, outgoing, incoming.name)
        assertEquals(1, requested.first.pendingSubstitutions.size)
        val atStoppage = requested.first.copy(isStoppage = true)
        val advanced = ReactiveMatchEngine.advance(atStoppage, squad)
        assertTrue(incoming.name in advanced.activeLineup)
        assertFalse(outgoing in advanced.activeLineup)
        assertEquals(1, advanced.substitutionsUsed)
    }

    @Test
    fun halfTimeSubstitutionIsImmediateAndDoesNotConsumeWindow() {
        val squad = team().normalizeLineup()
        val outgoing = squad.startingLineup.first()
        val incoming = squad.players.first { it.name !in squad.startingLineup && it.fitness >= 40 }
        val match = ReactiveMatchEngine.start("Rival", 60.0, true, startingLineup = squad.startingLineup)
            .copy(phase = "HALF_TIME", isStoppage = true)
        val result = ReactiveMatchEngine.requestSubstitution(match, squad, outgoing, incoming.name)
        assertEquals(1, result.first.substitutionsUsed)
        assertEquals(0, result.first.substitutionWindowsUsed)
        assertTrue(incoming.name in result.first.activeLineup)
    }


    @Test
    fun multipleSubstitutionsAtOneStoppageUseOnlyOneWindow() {
        val squad = team().normalizeLineup()
        val lineup = squad.startingLineup
        val bench = squad.players.filter { it.name !in lineup }.take(2)
        val match = ReactiveMatchEngine.start("Rival", 60.0, true, startingLineup = lineup)
            .copy(isStoppage = true)
        val first = ReactiveMatchEngine.requestSubstitution(match, squad, lineup[0], bench[0].name).first
        val second = ReactiveMatchEngine.requestSubstitution(first, squad, lineup[1], bench[1].name).first
        assertEquals(2, second.substitutionsUsed)
        assertEquals(1, second.substitutionWindowsUsed)
    }


    @Test
    fun substitutedPlayerCannotReturnToThePitch() {
        val squad = team().normalizeLineup()
        val lineup = squad.startingLineup
        val bench = squad.players.first { it.name !in lineup && it.fitness >= 40 }
        val match = ReactiveMatchEngine.start("Rival", 60.0, true, startingLineup = lineup)
            .copy(isStoppage = true)
        val first = ReactiveMatchEngine.requestSubstitution(match, squad, lineup.first(), bench.name).first
        val rejected = ReactiveMatchEngine.requestSubstitution(first, squad, bench.name, lineup.first())
        assertTrue(rejected.second.contains("não pode retornar"))
        assertEquals(1, rejected.first.substitutionsUsed)
    }


    @Test
    fun careerCupStoresTheActualPenaltyShootoutWinner() {
        val state = team()
        val fixture = state.careerFixtures.first { it.competitionId == "cup" && !it.played }
        val winner = fixture.home
        val updated = CareerSeasonEngine.recordClubResult(
            state, fixture, state.clubName, 1, 1, winner
        )
        val recorded = updated.careerFixtures.first {
            it.competitionId == fixture.competitionId && it.round == fixture.round &&
                it.home == fixture.home && it.away == fixture.away
        }
        assertEquals(winner, recorded.winnerOnPenalties)
    }


    @Test
    fun parallelLeagueFixtureAdvancesAndPersistsItsFinalScore() {
        val state = team()
        val fixture = state.careerFixtures.first {
            it.competitionId == "league" && it.home != state.clubName && it.away != state.clubName
        }
        var live = ParallelFixtureEngine.start(fixture, state)
        repeat(110) { if (!live.finished) live = ParallelFixtureEngine.advance(live) }
        assertTrue(live.finished)
        val updated = CareerSeasonEngine.recordRivalFixtureResult(state, live)
        val recorded = updated.careerFixtures.first {
            it.competitionId == fixture.competitionId && it.round == fixture.round &&
                it.matchDay == fixture.matchDay && it.home == fixture.home && it.away == fixture.away
        }
        assertTrue(recorded.played)
        assertEquals(live.homeGoals, recorded.homeGoals)
        assertEquals(live.awayGoals, recorded.awayGoals)
    }

    @Test
    fun parallelFixtureSimulationIsDeterministic() {
        val state = team()
        val fixture = state.careerFixtures.first {
            it.competitionId == "league" && it.home != state.clubName && it.away != state.clubName
        }
        var first = ParallelFixtureEngine.start(fixture, state)
        var second = ParallelFixtureEngine.start(fixture, state)
        repeat(30) {
            first = ParallelFixtureEngine.advance(first)
            second = ParallelFixtureEngine.advance(second)
        }
        assertEquals(first.homeGoals, second.homeGoals)
        assertEquals(first.awayGoals, second.awayGoals)
        assertEquals(first.phase, second.phase)
    }

}
