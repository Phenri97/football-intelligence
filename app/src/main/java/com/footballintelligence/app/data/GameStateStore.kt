package com.footballintelligence.app.data

import android.content.Context
import com.footballintelligence.app.domain.*
import org.json.JSONArray
import org.json.JSONObject

object GameStateStore {
    private const val PREFS = "football_intelligence_alpha"
    private const val KEY = "career_state"
    private const val BACKUP_KEY = "career_state_backup"

    fun load(context: Context): AlphaGameState {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val primary = prefs.getString(KEY, null)
        val backup = prefs.getString(BACKUP_KEY, null)
        if (primary == null && backup == null) return AlphaGameState.initial()
        val recovery = SaveRecovery.recover(primary, backup) { decode(it) }
        val recovered = recovery.value ?: return AlphaGameState.initial()
        if (recovery.restoreBackup && backup != null) prefs.edit().putString(KEY, backup).apply()
        return recovered
    }

    internal fun decode(raw: String): AlphaGameState {
        val j = JSONObject(raw)
        return AlphaGameState(
                        clubName=j.optString("clubName","Sport Club do Recife"), cash=j.optLong("cash",12_500_000),
                points=j.optInt("points"), played=j.optInt("played"), wins=j.optInt("wins"), draws=j.optInt("draws"),
                losses=j.optInt("losses"), goalsFor=j.optInt("goalsFor"), goalsAgainst=j.optInt("goalsAgainst"),
                morale=j.optInt("morale",72), players=readPlayers(j.optJSONArray("players")), youth=readPlayers(j.optJSONArray("youth")),
                importedFixtures=readFixtures(j.optJSONArray("fixtures")), importedCompetitions=readStrings(j.optJSONArray("competitions")),
                dataUpdatedAt=j.optString("updatedAt",""), totalRevenue=j.optLong("revenue"), totalExpenses=j.optLong("expenses"),
                stadiumCapacity=j.optInt("capacity",26418).let { if (it > 0) it else 8_000 }, averageTicketPrice=j.optLong("ticket",45),
                monthlyWageBill=j.optLong("wages",3200000), lastMatchReport=j.optString("report","Ainda não houve partidas."),
                careerDay=j.optInt("day",1), transferHistory=readOffers(j.optJSONArray("offers")), formation=j.optString("formation","4-3-3"), tacticalApproach=j.optString("tactics","Equilibrada"), pressingIntensity=j.optInt("pressing",55), rivalClubs=readRivals(j.optJSONArray("rivals")), rivalNews=readStrings(j.optJSONArray("rivalNews")), integrityScore=j.optInt("integrityScore",82), externalPressure=j.optInt("externalPressure",20), pendingIntegrityEvent=j.optString("pendingIntegrityEvent",""), integrityLog=readStrings(j.optJSONArray("integrityLog")), mediaReputation=j.optInt("mediaReputation",55), supporterMood=j.optInt("supporterMood",65), boardConfidence=j.optInt("boardConfidence",70), pressAttention=j.optInt("pressAttention",35), pendingMediaEvent=j.optString("pendingMediaEvent",""), mediaLog=readStrings(j.optJSONArray("mediaLog")), managerName=j.optString("managerName","Treinador da casa"), managerReputation=j.optInt("managerReputation",50), managerSalary=j.optLong("managerSalary",180000), managerContractMonths=j.optInt("managerContractMonths",12), managerOffers=readManagerOffers(j.optJSONArray("managerOffers")), managerInbox=readStrings(j.optJSONArray("managerInbox")), managerDismissed=j.optBoolean("managerDismissed",false), soundEnabled=j.optBoolean("soundEnabled",true), incomingBids=readBids(j.optJSONArray("incomingBids")), startingLineup=readStrings(j.optJSONArray("startingLineup")), careerStarted=j.optBoolean("careerStarted",true), seasonYear=j.optInt("seasonYear",2027), careerFixtures=readCareerFixtures(j.optJSONArray("careerFixtures")), activeCompetitionId=j.optString("activeCompetitionId","league"), seasonWeek=j.optInt("seasonWeek",1), freeAgents=readPlayers(j.optJSONArray("freeAgents")), loanedPlayers=readLoans(j.optJSONArray("loanedPlayers")), trainingCenterLevel=j.optInt("trainingCenterLevel",1), academyLevel=j.optInt("academyLevel",1), medicalCenterLevel=j.optInt("medicalCenterLevel",1), pitchQualityLevel=j.optInt("pitchQualityLevel",1), activeMatch=readLiveMatch(j.optJSONObject("activeMatch")), parallelMatches=readParallelMatches(j.optJSONArray("parallelMatches")), transferMarketInitialized=j.optBoolean("transferMarketInitialized",false), freeAgentsInitialized=j.optBoolean("freeAgentsInitialized", (j.optJSONArray("freeAgents")?.length() ?: 0) > 0), transferListings=readTransferListings(j.optJSONArray("transferListings")), careerDivision=j.optString("careerDivision", Brazil2027Data.club(j.optString("clubName"))?.division ?: "D"), careerLeagueTeams=readStrings(j.optJSONArray("careerLeagueTeams")), careerLeagueTwoRounds=j.optBoolean("careerLeagueTwoRounds",true), careerCompetitionName=j.optString("careerCompetitionName",""), careerCompetitionConfigured=j.optBoolean("careerCompetitionConfigured",false), careerPromotionPlaces=j.optInt("careerPromotionPlaces",0), careerRelegationPlaces=j.optInt("careerRelegationPlaces",0), seasonHistory=readSeasonHistory(j.optJSONArray("seasonHistory")), trainingFocus=j.optString("trainingFocus", "Equilibrado"), trainingIntensity=j.optString("trainingIntensity", "Normal"), lastFinalizedMatchId=j.optString("lastFinalizedMatchId", ""), academyScoutingSequence=j.optInt("academyScoutingSequence", 0).coerceAtLeast(0)
            )
    }

    internal fun encode(s: AlphaGameState): String {
        val j=JSONObject().apply {
            put("clubName",s.clubName); put("cash",s.cash); put("points",s.points); put("played",s.played)
            put("wins",s.wins); put("draws",s.draws); put("losses",s.losses); put("goalsFor",s.goalsFor)
            put("goalsAgainst",s.goalsAgainst); put("morale",s.morale); put("players",writePlayers(s.players)); put("youth",writePlayers(s.youth))
            put("fixtures",writeFixtures(s.importedFixtures)); put("competitions",JSONArray(s.importedCompetitions)); put("updatedAt",s.dataUpdatedAt)
            put("revenue",s.totalRevenue); put("expenses",s.totalExpenses); put("capacity",s.stadiumCapacity); put("ticket",s.averageTicketPrice)
            put("wages",s.monthlyWageBill); put("report",s.lastMatchReport); put("day",s.careerDay); put("offers",writeOffers(s.transferHistory)); put("formation",s.formation); put("tactics",s.tacticalApproach); put("pressing",s.pressingIntensity); put("rivals",writeRivals(s.rivalClubs)); put("rivalNews",JSONArray(s.rivalNews)); put("integrityScore",s.integrityScore); put("externalPressure",s.externalPressure); put("pendingIntegrityEvent",s.pendingIntegrityEvent); put("integrityLog",JSONArray(s.integrityLog)); put("mediaReputation",s.mediaReputation); put("supporterMood",s.supporterMood); put("boardConfidence",s.boardConfidence); put("pressAttention",s.pressAttention); put("pendingMediaEvent",s.pendingMediaEvent); put("mediaLog",JSONArray(s.mediaLog)); put("managerName",s.managerName); put("managerReputation",s.managerReputation); put("managerSalary",s.managerSalary); put("managerContractMonths",s.managerContractMonths); put("managerOffers",writeManagerOffers(s.managerOffers)); put("managerInbox",JSONArray(s.managerInbox)); put("managerDismissed",s.managerDismissed); put("soundEnabled",s.soundEnabled); put("incomingBids",writeBids(s.incomingBids)); put("startingLineup",JSONArray(s.startingLineup)); put("careerStarted",s.careerStarted); put("seasonYear",s.seasonYear); put("careerFixtures",writeCareerFixtures(s.careerFixtures)); put("activeCompetitionId",s.activeCompetitionId); put("seasonWeek",s.seasonWeek); put("freeAgents",writePlayers(s.freeAgents)); put("loanedPlayers",writeLoans(s.loanedPlayers)); put("trainingCenterLevel",s.trainingCenterLevel); put("academyLevel",s.academyLevel); put("medicalCenterLevel",s.medicalCenterLevel); put("pitchQualityLevel",s.pitchQualityLevel); put("activeMatch",writeLiveMatch(s.activeMatch)); put("parallelMatches",writeParallelMatches(s.parallelMatches)); put("transferMarketInitialized",s.transferMarketInitialized); put("freeAgentsInitialized",s.freeAgentsInitialized); put("transferListings",writeTransferListings(s.transferListings)); put("careerDivision",s.careerDivision); put("careerLeagueTeams",JSONArray(s.careerLeagueTeams)); put("careerLeagueTwoRounds",s.careerLeagueTwoRounds); put("careerCompetitionName",s.careerCompetitionName); put("careerCompetitionConfigured",s.careerCompetitionConfigured); put("careerPromotionPlaces",s.careerPromotionPlaces); put("careerRelegationPlaces",s.careerRelegationPlaces); put("seasonHistory",writeSeasonHistory(s.seasonHistory)); put("trainingFocus",s.trainingFocus); put("trainingIntensity",s.trainingIntensity); put("lastFinalizedMatchId",s.lastFinalizedMatchId); put("academyScoutingSequence",s.academyScoutingSequence)
        }
        return j.toString()
    }

    fun save(context: Context, s: AlphaGameState) {
        val serialized = encode(s)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val previous = prefs.getString(KEY, null)
        val editor = prefs.edit()
        if (previous != null) editor.putString(BACKUP_KEY, previous)
        editor.putString(KEY, serialized).apply()
    }

    private fun writeSeasonHistory(list: List<SeasonRecord>) = JSONArray().apply {
        list.forEach { record ->
            put(JSONObject().apply {
                put("year", record.seasonYear); put("club", record.clubName); put("division", record.division)
                put("position", record.position); put("points", record.points); put("wins", record.wins)
                put("draws", record.draws); put("losses", record.losses); put("goalsFor", record.goalsFor)
                put("goalsAgainst", record.goalsAgainst); put("cupOutcome", record.cupOutcome); put("movement", record.movement)
            })
        }
    }

    private fun readSeasonHistory(array: JSONArray?): List<SeasonRecord> = buildList {
        if (array != null) for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            add(SeasonRecord(
                item.optInt("year"), item.optString("club"), item.optString("division"),
                item.optInt("position"), item.optInt("points"), item.optInt("wins"),
                item.optInt("draws"), item.optInt("losses"), item.optInt("goalsFor"),
                item.optInt("goalsAgainst"), item.optString("cupOutcome"), item.optString("movement")
            ))
        }
    }

    private fun writeTransferListings(list: List<TransferListing>) = JSONArray().apply {
        list.forEach { listing ->
            put(JSONObject().apply {
                put("id", listing.id)
                put("player", writePlayers(listOf(listing.player)).optJSONObject(0))
                put("askingPrice", listing.askingPrice)
                put("sellingClub", listing.sellingClub)
                put("contractYears", listing.contractYears)
            })
        }
    }

    private fun readTransferListings(array: JSONArray?): List<TransferListing> = buildList {
        if (array != null) for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val playerObject = item.optJSONObject("player") ?: continue
            val player = readPlayers(JSONArray().put(playerObject)).firstOrNull() ?: continue
            add(TransferListing(item.optString("id"), player, item.optLong("askingPrice"),
                item.optString("sellingClub"), item.optInt("contractYears", 2)))
        }
    }

    private fun writeLiveMatch(match: LiveMatchState?): JSONObject? = match?.let { current ->
        JSONObject().apply {
            put("opponent", current.opponent); put("opponentStrength", current.opponentStrength); put("home", current.home)
            put("minute", current.minute); put("homeGoals", current.homeGoals); put("awayGoals", current.awayGoals)
            put("homeRedCards", current.homeRedCards); put("awayRedCards", current.awayRedCards)
            put("seed", current.seed); put("finished", current.finished); put("phase", current.phase)
            put("periodMinute", current.periodMinute); put("knockout", current.knockout)
            put("extraTimeAdditionalSubstitution", current.extraTimeAdditionalSubstitution)
            put("activeLineup", JSONArray(current.activeLineup)); put("substitutedOutNames", JSONArray(current.substitutedOutNames))
            put("isStoppage", current.isStoppage); put("substitutionWindowsUsed", current.substitutionWindowsUsed)
            put("lastSubstitutionWindowMinute", current.lastSubstitutionWindowMinute)
            put("penaltyClubScore", current.penaltyClubScore); put("penaltyOpponentScore", current.penaltyOpponentScore)
            put("penaltyRoundsTaken", current.penaltyRoundsTaken); put("penaltyHistory", JSONArray(current.penaltyHistory))
            put("pendingSubstitutions", JSONArray().apply { current.pendingSubstitutions.forEach { request ->
                put(JSONObject().apply { put("outgoing", request.outgoing); put("incoming", request.incoming) })
            } })
            put("substitutionsUsed", current.substitutionsUsed); put("participants", JSONArray().apply { current.participants.forEach { put(it) } })
            put("opponentLineup", JSONArray(current.opponentLineup))
            put("matchRules", JSONObject().apply {
                put("regulationSubstitutions", current.matchRules.regulationSubstitutions)
                put("regulationSubstitutionWindows", current.matchRules.regulationSubstitutionWindows)
                put("extraTimeAdditionalSubstitutions", current.matchRules.extraTimeAdditionalSubstitutions)
                put("extraTimeAdditionalWindows", current.matchRules.extraTimeAdditionalWindows)
                put("minimumPlayers", current.matchRules.minimumPlayers)
                put("concussionSubstitutionsEnabled", current.matchRules.concussionSubstitutionsEnabled)
                put("returnSubstitutionsEnabled", current.matchRules.returnSubstitutionsEnabled)
            })
            put("opponentDismissedNames", JSONArray(current.opponentDismissedNames))
            put("opponentYellowCards", JSONObject().apply { current.opponentYellowCards.forEach { (name, count) -> put(name, count) } })
            put("abandonmentPending", current.abandonmentPending); put("abandonedTeam", current.abandonedTeam)
            put("clubShots", current.clubShots); put("opponentShots", current.opponentShots)
            put("clubShotsOnTarget", current.clubShotsOnTarget); put("opponentShotsOnTarget", current.opponentShotsOnTarget)
            put("clubPossessionMinutes", current.clubPossessionMinutes); put("opponentPossessionMinutes", current.opponentPossessionMinutes)
            put("clubCorners", current.clubCorners); put("opponentCorners", current.opponentCorners)
            put("clubFouls", current.clubFouls); put("opponentFouls", current.opponentFouls)
            put("playerMinutes", JSONObject().apply { current.playerMinutes.forEach { (name, minutes) -> put(name, minutes) } })
            put("aggregateClubGoals", current.aggregateClubGoals); put("aggregateOpponentGoals", current.aggregateOpponentGoals)
            put("opponentApproach", current.opponentApproach); put("opponentPressing", current.opponentPressing)
            put("opponentCoachNote", current.opponentCoachNote)
            put("typedFixtureId", current.typedFixtureId)
            put("typedSeed", current.typedSeed)
            put("typedEventCursor", current.typedEventCursor)
            put("typedEvents", writeTypedEvents(current.typedEvents))
            current.typedLedgerState?.let { put("typedLedgerState", writeTypedLedger(it)) }
            put("events", JSONArray().apply { current.events.forEach { event ->
                put(JSONObject().apply {
                    put("minute", event.minute); put("kind", event.kind); put("description", event.description)
                    if (event.playerName != null) put("playerName", event.playerName)
                    if (event.assistName != null) put("assistName", event.assistName)
                    if (event.period != null) put("period", event.period.name)
                })
            } })
        }
    }

    private fun readPlayerMinutes(value: JSONObject?): Map<String, Int> = buildMap {
        if (value != null) {
            val keys = value.keys()
            while (keys.hasNext()) {
                val name = keys.next()
                val minutes = value.optInt(name, 0).coerceIn(0, 120)
                if (minutes > 0) put(name, minutes)
            }
        }
    }

    private fun readLiveMatch(value: JSONObject?): LiveMatchState? = value?.let { saved ->
        val eventsJson = saved.optJSONArray("events")
        val events = buildList {
            if (eventsJson != null) for (index in 0 until eventsJson.length()) {
                val event = eventsJson.optJSONObject(index) ?: continue
                add(LiveMatchEvent(
                    event.optInt("minute"), event.optString("kind"), event.optString("description"),
                    event.optString("playerName").takeIf { event.has("playerName") },
                    event.optString("assistName").takeIf { event.has("assistName") },
                    event.optString("period").takeIf { event.has("period") }
                        ?.let { runCatching { MatchPeriod.valueOf(it) }.getOrNull() }
                ))
            }
        }
        val pendingSubstitutions = buildList {
            val requests = saved.optJSONArray("pendingSubstitutions")
            if (requests != null) for (index in 0 until requests.length()) {
                val request = requests.optJSONObject(index) ?: continue
                val outgoing = request.optString("outgoing")
                val incoming = request.optString("incoming")
                if (outgoing.isNotBlank() && incoming.isNotBlank()) add(MatchSubstitutionRequest(outgoing, incoming))
            }
        }
        LiveMatchState(
            opponent = saved.optString("opponent"),
            opponentStrength = saved.optDouble("opponentStrength", 50.0),
            home = saved.optBoolean("home"),
            minute = saved.optInt("minute").coerceIn(0, 120),
            homeGoals = saved.optInt("homeGoals").coerceAtLeast(0),
            awayGoals = saved.optInt("awayGoals").coerceAtLeast(0),
            homeRedCards = saved.optInt("homeRedCards").coerceAtLeast(0),
            awayRedCards = saved.optInt("awayRedCards").coerceAtLeast(0),
            events = events,
            seed = saved.optInt("seed", 73421),
            finished = saved.optBoolean("finished"),
            phase = saved.optString("phase", "FIRST_HALF"),
            periodMinute = saved.optInt("periodMinute", 0).coerceAtLeast(0),
            knockout = saved.optBoolean("knockout", false),
            extraTimeAdditionalSubstitution = saved.optBoolean("extraTimeAdditionalSubstitution", true),
            activeLineup = readParallelStrings(saved.optJSONArray("activeLineup")),
            substitutedOutNames = readParallelStrings(saved.optJSONArray("substitutedOutNames")),
            isStoppage = saved.optBoolean("isStoppage", false),
            pendingSubstitutions = pendingSubstitutions,
            substitutionWindowsUsed = saved.optInt("substitutionWindowsUsed", 0).coerceAtLeast(0),
            lastSubstitutionWindowMinute = saved.optInt("lastSubstitutionWindowMinute", -1),
            penaltyClubScore = saved.optInt("penaltyClubScore", 0).coerceAtLeast(0),
            penaltyOpponentScore = saved.optInt("penaltyOpponentScore", 0).coerceAtLeast(0),
            penaltyRoundsTaken = saved.optInt("penaltyRoundsTaken", 0).coerceAtLeast(0),
            penaltyHistory = readParallelStrings(saved.optJSONArray("penaltyHistory")),
            substitutionsUsed = saved.optInt("substitutionsUsed", 0).coerceIn(0, 11),
            participants = readParallelStrings(saved.optJSONArray("participants")),
            opponentLineup = readParallelStrings(saved.optJSONArray("opponentLineup")).ifEmpty {
                (1..11).map { "${saved.optString("opponent")} • Atleta $it" }
            },
            matchRules = saved.optJSONObject("matchRules")?.let { rules ->
                CompetitionMatchRules(
                    regulationSubstitutions = rules.optInt("regulationSubstitutions", 5).coerceAtLeast(0),
                    regulationSubstitutionWindows = rules.optInt("regulationSubstitutionWindows", 3).coerceAtLeast(0),
                    extraTimeAdditionalSubstitutions = rules.optInt("extraTimeAdditionalSubstitutions", 1).coerceAtLeast(0),
                    extraTimeAdditionalWindows = rules.optInt("extraTimeAdditionalWindows", 1).coerceAtLeast(0),
                    minimumPlayers = rules.optInt("minimumPlayers", 7).coerceIn(1, 11),
                    concussionSubstitutionsEnabled = rules.optBoolean("concussionSubstitutionsEnabled", false),
                    returnSubstitutionsEnabled = rules.optBoolean("returnSubstitutionsEnabled", false)
                )
            } ?: CompetitionMatchRules(),
            opponentDismissedNames = readParallelStrings(saved.optJSONArray("opponentDismissedNames")),
            opponentYellowCards = buildMap {
                val cards = saved.optJSONObject("opponentYellowCards")
                if (cards != null) {
                    val keys = cards.keys()
                    while (keys.hasNext()) {
                        val name = keys.next()
                        val count = cards.optInt(name, 0).coerceAtLeast(0)
                        if (count > 0) put(name, count)
                    }
                }
            },
            abandonmentPending = saved.optBoolean("abandonmentPending", false),
            abandonedTeam = saved.optString("abandonedTeam", ""),
            clubShots = saved.optInt("clubShots", 0), opponentShots = saved.optInt("opponentShots", 0),
            clubShotsOnTarget = saved.optInt("clubShotsOnTarget", 0), opponentShotsOnTarget = saved.optInt("opponentShotsOnTarget", 0),
            clubPossessionMinutes = saved.optInt("clubPossessionMinutes", 0), opponentPossessionMinutes = saved.optInt("opponentPossessionMinutes", 0),
            clubCorners = saved.optInt("clubCorners", 0), opponentCorners = saved.optInt("opponentCorners", 0),
            clubFouls = saved.optInt("clubFouls", 0), opponentFouls = saved.optInt("opponentFouls", 0),
            playerMinutes = readPlayerMinutes(saved.optJSONObject("playerMinutes")),
            aggregateClubGoals = saved.optInt("aggregateClubGoals", 0).coerceAtLeast(0),
            aggregateOpponentGoals = saved.optInt("aggregateOpponentGoals", 0).coerceAtLeast(0),
            opponentApproach = saved.optString("opponentApproach", "Equilibrada"),
            opponentPressing = saved.optInt("opponentPressing", 50).coerceIn(0, 100),
            opponentCoachNote = saved.optString("opponentCoachNote", ""),
            typedFixtureId = saved.optString("typedFixtureId", ""),
            typedSeed = saved.optLong("typedSeed", saved.optInt("seed", 73421).toLong()),
            typedEventCursor = saved.optInt("typedEventCursor", -1),
            typedEvents = readTypedEvents(saved.optJSONArray("typedEvents")),
            typedLedgerState = readTypedLedger(saved.optJSONObject("typedLedgerState"))
        )
    }

    private fun writeCareerFixtures(list: List<CareerFixture>) = JSONArray().apply { list.forEach { f -> put(JSONObject().apply {
        put("competitionId",f.competitionId); put("round",f.round); put("matchDay",f.matchDay); put("home",f.home); put("away",f.away)
        if (f.homeGoals != null) put("homeGoals",f.homeGoals); if (f.awayGoals != null) put("awayGoals",f.awayGoals); if (f.winnerOnPenalties != null) put("winnerOnPenalties",f.winnerOnPenalties)
        put("tieId",f.tieId); put("leg",f.leg); if (f.tieWinner != null) put("tieWinner",f.tieWinner)
        put("neutralVenue",f.neutralVenue)
    }) } }
    private fun readCareerFixtures(a: JSONArray?): List<CareerFixture> = buildList { if (a != null) for (i in 0 until a.length()) {
        val f = a.optJSONObject(i) ?: continue
        add(CareerFixture(
            f.optString("competitionId"), f.optInt("round"), f.optInt("matchDay"), f.optString("home"), f.optString("away"),
            if (f.has("homeGoals")) f.optInt("homeGoals") else null,
            if (f.has("awayGoals")) f.optInt("awayGoals") else null,
            if (f.has("winnerOnPenalties")) f.optString("winnerOnPenalties") else null,
            tieId = f.optString("tieId", ""),
            leg = f.optInt("leg", 1).coerceIn(1, 2),
            tieWinner = if (f.has("tieWinner")) f.optString("tieWinner") else null,
            neutralVenue = f.optBoolean("neutralVenue", false)
        ))
    } }

    private fun writeLoans(list: List<PlayerLoan>) = JSONArray().apply { list.forEach { loan -> put(JSONObject().apply {
        put("player", writePlayers(listOf(loan.player)).optJSONObject(0))
        put("parentClub", loan.parentClub); put("monthlyFee", loan.monthlyLoanFee); put("months", loan.monthsRemaining); put("outgoing", loan.isOutgoing)
        if (loan.purchaseOption != null) put("purchaseOption", loan.purchaseOption)
    }) } }
    private fun readLoans(a: JSONArray?): List<PlayerLoan> = buildList { if (a != null) for (i in 0 until a.length()) {
        val item = a.optJSONObject(i) ?: continue
        val playerArray = JSONArray().put(item.optJSONObject("player") ?: continue)
        val player = readPlayers(playerArray).firstOrNull() ?: continue
        add(PlayerLoan(player, item.optString("parentClub"), item.optLong("monthlyFee"), item.optInt("months", 12),
            if (item.has("purchaseOption")) item.optLong("purchaseOption") else null, item.optBoolean("outgoing", false)))
    } }
    private fun writePlayers(list: List<Player>)=JSONArray().apply { list.forEach { p -> put(JSONObject().apply {
        put("name",p.name); put("position",p.position); put("rating",p.rating); put("age",p.age); put("potential",p.potential)
        put("fitness",p.fitness); put("morale",p.morale); put("marketValue",p.marketValue); put("generated",p.generated); put("injuryDays",p.injuryDays); put("yellowCardsSeason",p.yellowCardsSeason); put("redCardsSeason",p.redCardsSeason); put("suspensionMatches",p.suspensionMatches); put("monthlyWage",p.monthlyWage); put("contractMonths",p.contractMonths); put("appearances",p.appearances); put("goals",p.goals); put("assists",p.assists); put("averageMatchRating",p.averageMatchRating); put("careerAppearances",p.careerAppearances); put("careerGoals",p.careerGoals); put("careerAssists",p.careerAssists); put("sourceLabel",p.sourceLabel); put("minutesPlayedSeason",p.minutesPlayedSeason); put("careerMinutesPlayed",p.careerMinutesPlayed); put("brazilCupYellowCards",p.brazilCupYellowCards); put("brazilCupSuspensionMatches",p.brazilCupSuspensionMatches)
    }) } }
    private fun readPlayers(a: JSONArray?): List<Player> = buildList { if(a!=null) for(i in 0 until a.length()) {
        val p=a.optJSONObject(i)?:continue
        add(Player(p.optString("name"),p.optString("position"),p.optInt("rating"),p.optInt("age"),p.optInt("potential",p.optInt("rating")+8),
            p.optInt("fitness",95),p.optInt("morale",70),p.optLong("marketValue",100000),p.optBoolean("generated",false),p.optInt("injuryDays",0),p.optInt("yellowCardsSeason",0),p.optInt("redCardsSeason",0),p.optInt("suspensionMatches",0),p.optLong("monthlyWage",(p.optInt("rating")*1_250L).coerceAtLeast(8_000L)),p.optInt("contractMonths",24),p.optInt("appearances",0),p.optInt("goals",0),p.optInt("assists",0),p.optDouble("averageMatchRating",6.5),p.optInt("careerAppearances",0),p.optInt("careerGoals",0),p.optInt("careerAssists",0),p.optString("sourceLabel",if (p.optBoolean("generated",false)) "SIMULADO • MOTOR" else "BASE COMUNITÁRIA"),p.optInt("minutesPlayedSeason",0),p.optInt("careerMinutesPlayed",0),p.optInt("brazilCupYellowCards",0),p.optInt("brazilCupSuspensionMatches",0)))
    } }
    private fun writeFixtures(list: List<ImportedFixture>)=JSONArray().apply { list.forEach { f -> put(JSONObject().apply {
        put("competition",f.competition); put("round",f.round); put("date",f.date); put("home",f.home); put("away",f.away)
        if(f.homeGoals!=null) put("homeGoals",f.homeGoals); if(f.awayGoals!=null) put("awayGoals",f.awayGoals)
    }) } }
    private fun readFixtures(a: JSONArray?): List<ImportedFixture> = buildList { if(a!=null) for(i in 0 until a.length()) {
        val f=a.optJSONObject(i)?:continue
        add(ImportedFixture(f.optString("competition"),f.optString("round"),f.optString("date"),f.optString("home"),f.optString("away"),
            if(f.has("homeGoals")) f.optInt("homeGoals") else null, if(f.has("awayGoals")) f.optInt("awayGoals") else null))
    } }
    private fun readStrings(a:JSONArray?):List<String> = buildList { if(a!=null) for(i in 0 until a.length()) add(a.optString(i)) }
    private fun writeOffers(list:List<TransferOffer>)=JSONArray().apply { list.forEach { o -> put(JSONObject().apply {
        put("id",o.listingId); put("player",o.playerName); put("club",o.buyingClub); put("fee",o.offeredFee); put("status",o.status)
    }) } }
    private fun readOffers(a:JSONArray?):List<TransferOffer> = buildList { if(a!=null) for(i in 0 until a.length()) {
        val o=a.optJSONObject(i)?:continue
        add(TransferOffer(o.optString("id"),o.optString("player"),o.optString("club"),o.optLong("fee"),o.optString("status")))
    } }
}
    private fun writeRivals(list:List<RivalClub>)=JSONArray().apply { list.forEach { r -> put(JSONObject().apply {
        put("name",r.name); put("strength",r.strength); put("cash",r.cash); put("wages",r.monthlyWages)
        put("ambition",r.ambition); put("morale",r.morale); put("style",r.style); put("decision",r.lastDecision)
    }) } }
    private fun readRivals(a:JSONArray?):List<RivalClub> = if(a==null) RivalClubAI.initialClubs() else buildList {
        for(i in 0 until a.length()) { val r=a.optJSONObject(i)?:continue
            add(RivalClub(r.optString("name"),r.optInt("strength",60),r.optLong("cash"),r.optLong("wages"),
                r.optInt("ambition",50),r.optInt("morale",60),r.optString("style","Equilibrado"),
                r.optString("decision","Aguardando próxima rodada")))
        }
    }

    private fun writeManagerOffers(list: List<ManagerJobOffer>) = JSONArray().apply { list.forEach { o -> put(JSONObject().apply {
        put("club",o.club); put("salary",o.monthlySalary); put("strength",o.clubStrength); put("months",o.contractMonths); put("objective",o.objective)
    }) } }
    private fun readManagerOffers(a: JSONArray?): List<ManagerJobOffer> = buildList { if(a!=null) for(i in 0 until a.length()) {
        val o=a.optJSONObject(i) ?: continue
        add(ManagerJobOffer(o.optString("club"),o.optLong("salary"),o.optInt("strength"),o.optInt("months"),o.optString("objective")))
    } }
private fun writeBids(list: List<TransferBid>) = JSONArray().apply { list.forEach { b -> put(JSONObject().apply {
    put("player",b.playerName); put("club",b.buyingClub); put("fee",b.fee)
}) } }
private fun readBids(a: JSONArray?): List<TransferBid> = buildList { if(a!=null) for(i in 0 until a.length()) {
    val b=a.optJSONObject(i) ?: continue
    add(TransferBid(b.optString("player"),b.optString("club"),b.optLong("fee")))
} }


private fun writeParallelMatches(matches: List<ParallelFixtureState>) = JSONArray().apply {
    matches.forEach { match ->
        put(JSONObject().apply {
            put("competitionId", match.competitionId)
            put("round", match.round)
            put("matchDay", match.matchDay)
            put("home", match.home)
            put("away", match.away)
            put("homeStrength", match.homeStrength)
            put("awayStrength", match.awayStrength)
            put("minute", match.minute)
            put("periodMinute", match.periodMinute)
            put("phase", match.phase)
            put("homeGoals", match.homeGoals)
            put("awayGoals", match.awayGoals)
            put("seed", match.seed)
            put("knockout", match.knockout)
            put("penaltyHomeScore", match.penaltyHomeScore)
            put("penaltyAwayScore", match.penaltyAwayScore)
            put("penaltyRoundsTaken", match.penaltyRoundsTaken)
            if (match.winnerOnPenalties != null) put("winnerOnPenalties", match.winnerOnPenalties)
            put("finished", match.finished)
            put("typedEvents", JSONArray().apply {
                match.typedEvents.forEach { event ->
                    put(JSONObject().apply {
                        put("eventId", event.eventId)
                        put("sequence", event.sequence)
                        put("minute", event.minute)
                        put("period", event.period.name)
                        put("type", event.type.name)
                        if (event.side != null) put("side", event.side.name)
                        if (event.participantId != null) put("participantId", event.participantId)
                        if (event.relatedParticipantId != null) put("relatedParticipantId", event.relatedParticipantId)
                        put("detail", event.detail)
                    })
                }
            })
            match.ledgerState?.let { ledger ->
                put("ledgerState", JSONObject().apply {
                    put("lastSequence", ledger.lastSequence)
                    put("appliedEventIds", JSONArray(ledger.appliedEventIds.toList()))
                    put("homeGoals", ledger.homeGoals)
                    put("awayGoals", ledger.awayGoals)
                    put("yellowCards", JSONObject().apply { ledger.yellowCards.forEach { (id, count) -> put(id, count) } })
                    put("dismissedParticipantIds", JSONArray(ledger.dismissedParticipantIds.toList()))
                    put("injuredParticipantIds", JSONArray(ledger.injuredParticipantIds.toList()))
                    put("substitutedOutParticipantIds", JSONArray(ledger.substitutedOutParticipantIds.toList()))
                    put("activeParticipantIds", JSONArray(ledger.activeParticipantIds.toList()))
                    put("substitutionsUsed", ledger.substitutionsUsed)
                    put("substitutionWindowMinutes", JSONArray(ledger.substitutionWindowMinutes.toList()))
                    put("lastMinute", ledger.lastMinute)
                    put("abandoned", ledger.abandoned)
                })
            }
        })
    }
}

private fun readParallelStrings(array: JSONArray?): List<String> = buildList {
    if (array != null) for (index in 0 until array.length()) add(array.optString(index))
}

private fun readParallelMatches(array: JSONArray?): List<ParallelFixtureState> = buildList {
    if (array == null) return@buildList
    for (index in 0 until array.length()) {
        val item = array.optJSONObject(index) ?: continue
        val typedEvents = buildList {
            val events = item.optJSONArray("typedEvents") ?: JSONArray()
            for (eventIndex in 0 until events.length()) {
                val event = events.optJSONObject(eventIndex) ?: continue
                val period = runCatching { MatchPeriod.valueOf(event.optString("period")) }.getOrNull() ?: continue
                val type = runCatching { MatchEventType.valueOf(event.optString("type")) }.getOrNull() ?: continue
                val side = if (event.has("side")) runCatching { MatchSide.valueOf(event.optString("side")) }.getOrNull() else null
                val sequence = event.optLong("sequence", 0L)
                if (sequence <= 0L || event.optString("eventId").isBlank()) continue
                add(MatchEvent(
                    event.optString("eventId"), sequence, event.optInt("minute"), period, type, side,
                    event.optString("participantId").takeIf { event.has("participantId") },
                    event.optString("relatedParticipantId").takeIf { event.has("relatedParticipantId") },
                    event.optString("detail", "")
                ))
            }
        }
        val ledger = item.optJSONObject("ledgerState")?.let { saved ->
            val yellowCards = buildMap {
                val cards = saved.optJSONObject("yellowCards")
                if (cards != null) {
                    val keys = cards.keys()
                    while (keys.hasNext()) {
                        val id = keys.next()
                        put(id, cards.optInt(id, 0).coerceAtLeast(0))
                    }
                }
            }
            MatchLedgerState(
                lastSequence = saved.optLong("lastSequence", 0L).coerceAtLeast(0L),
                appliedEventIds = readParallelStrings(saved.optJSONArray("appliedEventIds")).toSet(),
                homeGoals = saved.optInt("homeGoals", 0).coerceAtLeast(0),
                awayGoals = saved.optInt("awayGoals", 0).coerceAtLeast(0),
                yellowCards = yellowCards,
                dismissedParticipantIds = readParallelStrings(saved.optJSONArray("dismissedParticipantIds")).toSet(),
                injuredParticipantIds = readParallelStrings(saved.optJSONArray("injuredParticipantIds")).toSet(),
                substitutedOutParticipantIds = readParallelStrings(saved.optJSONArray("substitutedOutParticipantIds")).toSet(),
                activeParticipantIds = readParallelStrings(saved.optJSONArray("activeParticipantIds")).toSet(),
                substitutionsUsed = saved.optInt("substitutionsUsed", 0).coerceAtLeast(0),
                substitutionWindowMinutes = (0 until (saved.optJSONArray("substitutionWindowMinutes")?.length() ?: 0))
                    .map { saved.optJSONArray("substitutionWindowMinutes")!!.optInt(it) }.toSet(),
                lastMinute = saved.optInt("lastMinute", 0).coerceAtLeast(0),
                abandoned = saved.optBoolean("abandoned", false)
            )
        }
        add(ParallelFixtureState(
            competitionId = item.optString("competitionId"),
            round = item.optInt("round"),
            matchDay = item.optInt("matchDay"),
            home = item.optString("home"),
            away = item.optString("away"),
            homeStrength = item.optDouble("homeStrength", 50.0),
            awayStrength = item.optDouble("awayStrength", 50.0),
            minute = item.optInt("minute", 0).coerceIn(0, 120),
            periodMinute = item.optInt("periodMinute", 0).coerceAtLeast(0),
            phase = item.optString("phase", "FIRST_HALF"),
            homeGoals = item.optInt("homeGoals", 0).coerceAtLeast(0),
            awayGoals = item.optInt("awayGoals", 0).coerceAtLeast(0),
            seed = item.optInt("seed", 0),
            knockout = item.optBoolean("knockout", false),
            penaltyHomeScore = item.optInt("penaltyHomeScore", 0).coerceAtLeast(0),
            penaltyAwayScore = item.optInt("penaltyAwayScore", 0).coerceAtLeast(0),
            penaltyRoundsTaken = item.optInt("penaltyRoundsTaken", 0).coerceAtLeast(0),
            winnerOnPenalties = item.optString("winnerOnPenalties").takeIf { item.has("winnerOnPenalties") },
            finished = item.optBoolean("finished", false),
            typedEvents = typedEvents,
            ledgerState = ledger
        ))
    }
}


private fun writeTypedEvents(events: List<MatchEvent>) = JSONArray().apply {
    events.forEach { event ->
        put(JSONObject().apply {
            put("eventId", event.eventId)
            put("sequence", event.sequence)
            put("minute", event.minute)
            put("period", event.period.name)
            put("type", event.type.name)
            if (event.side != null) put("side", event.side.name)
            if (event.participantId != null) put("participantId", event.participantId)
            if (event.relatedParticipantId != null) put("relatedParticipantId", event.relatedParticipantId)
            put("detail", event.detail)
        })
    }
}

private fun readTypedEvents(array: JSONArray?): List<MatchEvent> = buildList {
    if (array == null) return@buildList
    for (index in 0 until array.length()) {
        val event = array.optJSONObject(index) ?: continue
        val eventId = event.optString("eventId")
        val sequence = event.optLong("sequence", 0L)
        val period = runCatching { MatchPeriod.valueOf(event.optString("period")) }.getOrNull() ?: continue
        val type = runCatching { MatchEventType.valueOf(event.optString("type")) }.getOrNull() ?: continue
        val side = if (event.has("side")) runCatching { MatchSide.valueOf(event.optString("side")) }.getOrNull() else null
        if (eventId.isBlank() || sequence <= 0L) continue
        add(MatchEvent(
            eventId, sequence, event.optInt("minute"), period, type, side,
            event.optString("participantId").takeIf { event.has("participantId") },
            event.optString("relatedParticipantId").takeIf { event.has("relatedParticipantId") },
            event.optString("detail", "")
        ))
    }
}

private fun writeTypedLedger(ledger: MatchLedgerState) = JSONObject().apply {
    put("lastSequence", ledger.lastSequence)
    put("appliedEventIds", JSONArray(ledger.appliedEventIds.toList()))
    put("homeGoals", ledger.homeGoals)
    put("awayGoals", ledger.awayGoals)
    put("yellowCards", JSONObject().apply { ledger.yellowCards.forEach { (id, count) -> put(id, count) } })
    put("dismissedParticipantIds", JSONArray(ledger.dismissedParticipantIds.toList()))
    put("injuredParticipantIds", JSONArray(ledger.injuredParticipantIds.toList()))
    put("substitutedOutParticipantIds", JSONArray(ledger.substitutedOutParticipantIds.toList()))
    put("activeParticipantIds", JSONArray(ledger.activeParticipantIds.toList()))
    put("substitutionsUsed", ledger.substitutionsUsed)
    put("substitutionWindowMinutes", JSONArray(ledger.substitutionWindowMinutes.toList()))
    put("lastMinute", ledger.lastMinute)
    put("abandoned", ledger.abandoned)
}

private fun readTypedLedger(saved: JSONObject?): MatchLedgerState? = saved?.let { item ->
    val yellowCards = buildMap {
        val cards = item.optJSONObject("yellowCards")
        if (cards != null) {
            val keys = cards.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                put(id, cards.optInt(id, 0).coerceAtLeast(0))
            }
        }
    }
    val windows = item.optJSONArray("substitutionWindowMinutes")
    MatchLedgerState(
        lastSequence = item.optLong("lastSequence", 0L).coerceAtLeast(0L),
        appliedEventIds = readParallelStrings(item.optJSONArray("appliedEventIds")).toSet(),
        homeGoals = item.optInt("homeGoals", 0).coerceAtLeast(0),
        awayGoals = item.optInt("awayGoals", 0).coerceAtLeast(0),
        yellowCards = yellowCards,
        dismissedParticipantIds = readParallelStrings(item.optJSONArray("dismissedParticipantIds")).toSet(),
        injuredParticipantIds = readParallelStrings(item.optJSONArray("injuredParticipantIds")).toSet(),
        substitutedOutParticipantIds = readParallelStrings(item.optJSONArray("substitutedOutParticipantIds")).toSet(),
        activeParticipantIds = readParallelStrings(item.optJSONArray("activeParticipantIds")).toSet(),
        substitutionsUsed = item.optInt("substitutionsUsed", 0).coerceAtLeast(0),
        substitutionWindowMinutes = (0 until (windows?.length() ?: 0)).map { windows!!.optInt(it) }.toSet(),
        lastMinute = item.optInt("lastMinute", 0).coerceAtLeast(0),
        abandoned = item.optBoolean("abandoned", false)
    )
}
