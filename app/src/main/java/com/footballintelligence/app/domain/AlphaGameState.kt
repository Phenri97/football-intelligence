package com.footballintelligence.app.domain

import kotlin.random.Random

data class SeasonRecord(
    val seasonYear: Int,
    val clubName: String,
    val division: String,
    val position: Int,
    val points: Int,
    val wins: Int,
    val draws: Int,
    val losses: Int,
    val goalsFor: Int,
    val goalsAgainst: Int,
    val cupOutcome: String,
    val movement: String
)

data class Player(
    val name: String, val position: String, val rating: Int, val age: Int,
    val potential: Int = (rating + 8).coerceAtMost(90), val fitness: Int = 95,
    val morale: Int = 70, val marketValue: Long = (rating * rating * 1_500L).coerceAtLeast(100_000L),
    val generated: Boolean = false, val injuryDays: Int = 0, val yellowCardsSeason: Int = 0, val redCardsSeason: Int = 0, val suspensionMatches: Int = 0,
    val monthlyWage: Long = (rating * 1_250L).coerceAtLeast(8_000L), val contractMonths: Int = 24,
    val appearances: Int = 0, val goals: Int = 0, val assists: Int = 0,
    val averageMatchRating: Double = 6.5, val careerAppearances: Int = 0,
    val careerGoals: Int = 0, val careerAssists: Int = 0,
    val sourceLabel: String = if (generated) "SIMULADO • MOTOR" else "BASE COMUNITÁRIA",
    val minutesPlayedSeason: Int = 0,
    val careerMinutesPlayed: Int = 0,
    val brazilCupYellowCards: Int = 0,
    val brazilCupSuspensionMatches: Int = 0
)
data class CareerFixture(
    val competitionId: String, val round: Int, val matchDay: Int, val home: String, val away: String,
    val homeGoals: Int? = null, val awayGoals: Int? = null, val winnerOnPenalties: String? = null,
    val tieId: String = "", val leg: Int = 1, val tieWinner: String? = null,
    val neutralVenue: Boolean = false
) { val played: Boolean get() = homeGoals != null && awayGoals != null }
data class CompetitionRules(
    val name: String, val format: String, val pointsWin: Int = 3, val pointsDraw: Int = 1,
    val pointsLoss: Int = 0, val tieBreakers: List<String> = listOf("Pontos", "Vitórias", "Saldo de gols", "Gols pró"),
    val promotionPlaces: Int = 0, val relegationPlaces: Int = 2, val awayGoalsRule: Boolean = false,
    val rulesSummary: String
)
data class ClubOption(val name: String, val strength: Int, val budget: Long, val stadium: Int)
data class TransferListing(val id: String, val player: Player, val askingPrice: Long, val sellingClub: String, val contractYears: Int = 2)
data class TransferOffer(val listingId: String, val playerName: String, val buyingClub: String, val offeredFee: Long, val status: String)
data class TransferBid(val playerName: String, val buyingClub: String, val fee: Long)
data class PlayerLoan(val player: Player, val parentClub: String, val monthlyLoanFee: Long, val monthsRemaining: Int, val purchaseOption: Long? = null, val isOutgoing: Boolean = false)
data class ManagerJobOffer(val club: String, val monthlySalary: Long, val clubStrength: Int, val contractMonths: Int, val objective: String)
data class ImportedFixture(val competition: String, val round: String, val date: String, val home: String, val away: String, val homeGoals: Int? = null, val awayGoals: Int? = null) {
    val isPlayed: Boolean get() = homeGoals != null && awayGoals != null
}
data class AlphaGameState(
    val clubName: String, val cash: Long, val points: Int, val played: Int, val wins: Int, val draws: Int, val losses: Int,
    val goalsFor: Int, val goalsAgainst: Int, val morale: Int, val players: List<Player>, val youth: List<Player>,
    val importedFixtures: List<ImportedFixture> = emptyList(), val importedCompetitions: List<String> = emptyList(),
    val dataUpdatedAt: String = "", val totalRevenue: Long = 0L, val totalExpenses: Long = 0L,
    val stadiumCapacity: Int = 26_418, val averageTicketPrice: Long = 45L, val monthlyWageBill: Long = 3_200_000L,
    val lastMatchReport: String = "Ainda não houve partidas.", val careerDay: Int = 1,
    val transferListings: List<TransferListing> = emptyList(), val transferHistory: List<TransferOffer> = emptyList(),
    val formation: String = "4-3-3", val tacticalApproach: String = "Equilibrada", val pressingIntensity: Int = 55,
    val rivalClubs: List<RivalClub> = RivalClubAI.initialClubs(), val rivalNews: List<String> = listOf("A diretoria rival iniciou o planejamento da temporada."),
    val integrityScore: Int = 82, val externalPressure: Int = 20, val pendingIntegrityEvent: String = "", val integrityLog: List<String> = emptyList(),
    val mediaReputation: Int = 55, val supporterMood: Int = 65, val boardConfidence: Int = 70,
    val pressAttention: Int = 35, val pendingMediaEvent: String = "", val mediaLog: List<String> = emptyList(),
    val managerName: String = "Treinador da casa", val managerReputation: Int = 50,
    val managerSalary: Long = 180_000L, val managerContractMonths: Int = 12,
    val managerOffers: List<ManagerJobOffer> = emptyList(), val managerInbox: List<String> = emptyList(),
    val managerDismissed: Boolean = false, val soundEnabled: Boolean = true, val incomingBids: List<TransferBid> = emptyList(),
    val startingLineup: List<String> = emptyList(),
    val careerStarted: Boolean = true, val seasonYear: Int = 2027,
    val careerFixtures: List<CareerFixture> = emptyList(), val activeCompetitionId: String = "league",
    val seasonWeek: Int = 1,
    val freeAgents: List<Player> = emptyList(), val loanedPlayers: List<PlayerLoan> = emptyList(),
    val trainingCenterLevel: Int = 1, val academyLevel: Int = 1,
    val medicalCenterLevel: Int = 1, val pitchQualityLevel: Int = 1,
    val activeMatch: LiveMatchState? = null,
    val parallelMatches: List<ParallelFixtureState> = emptyList(),
    val transferMarketInitialized: Boolean = false,
    val freeAgentsInitialized: Boolean = false,
    val careerDivision: String = "D",
    val careerLeagueTeams: List<String> = emptyList(),
    val careerLeagueTwoRounds: Boolean = true,
    val careerCompetitionName: String = "",
    val careerCompetitionConfigured: Boolean = false,
    val careerPromotionPlaces: Int = 0,
    val careerRelegationPlaces: Int = 0,
    val seasonHistory: List<SeasonRecord> = emptyList(),
    val trainingFocus: String = "Equilibrado",
    val trainingIntensity: String = "Normal",
    val lastFinalizedMatchId: String = "",
    val academyScoutingSequence: Int = 0
) {
    /** Advances contract and loan clocks only when the career calendar advances. */
    fun advanceCalendarWeeks(weeks: Int): AlphaGameState {
        if (activeMatch != null) return this
        if (weeks <= 0) return this
        val nextCareerDay = careerDay + weeks * 7
        val monthsElapsed = (nextCareerDay / 30) - (careerDay / 30)
        val yearsElapsed = (nextCareerDay / 360) - (careerDay / 360)
        val recoveredPlayers = players.map { player ->
            player.copy(age = player.age + yearsElapsed, injuryDays = (player.injuryDays - weeks * 7).coerceAtLeast(0),
                fitness = (player.fitness + weeks * 8).coerceAtMost(100))
        }
        val agedYouth = youth.map { player -> player.copy(age = player.age + yearsElapsed, fitness = (player.fitness + weeks * 8).coerceAtMost(100)) }
        val revisedLoans = loanedPlayers.map { loan ->
            val revisedPlayer = loan.player.copy(age = loan.player.age + yearsElapsed,
                injuryDays = (loan.player.injuryDays - weeks * 7).coerceAtLeast(0),
                fitness = (loan.player.fitness + weeks * 8).coerceAtMost(100),
                contractMonths = if (loan.isOutgoing && monthsElapsed > 0) (loan.player.contractMonths - monthsElapsed).coerceAtLeast(0) else loan.player.contractMonths)
            loan.copy(player = revisedPlayer, monthsRemaining = loan.monthsRemaining - monthsElapsed)
        }
        if (monthsElapsed <= 0) return copy(careerDay = nextCareerDay, players = recoveredPlayers, youth = agedYouth, loanedPlayers = revisedLoans)

        val loanNames = loanedPlayers.map { it.player.name }.toSet()
        val contractedPlayers = recoveredPlayers.filterNot { it.name in loanNames }
            .map { it.copy(contractMonths = (it.contractMonths - monthsElapsed).coerceAtLeast(0)) }
        val expiredContracts = contractedPlayers.filter { it.contractMonths == 0 }
        val retainedPlayers = contractedPlayers.filter { it.contractMonths > 0 }
        val expiredLoans = revisedLoans.filter { it.monthsRemaining <= 0 }
        val activeLoans = revisedLoans.filter { it.monthsRemaining > 0 }
        val expiredIncoming = expiredLoans.filterNot { it.isOutgoing }
        val expiredOutgoing = expiredLoans.filter { it.isOutgoing }
        val returnedPlayers = expiredOutgoing.map { it.player }.filter { it.contractMonths > 0 }
        val returnedFreeAgents = expiredOutgoing.map { it.player }.filter { it.contractMonths <= 0 }
        val newFreeAgents = if (expiredContracts.isNotEmpty() || returnedFreeAgents.isNotEmpty())
            (availableFreeAgents() + expiredContracts + returnedFreeAgents).distinctBy { it.name } else freeAgents
        val expiredWages = expiredContracts.sumOf { it.monthlyWage }
        val expiredLoanFees = expiredIncoming.sumOf { it.monthlyLoanFee }
        val outgoingLoanRevenue = loanedPlayers.filter { it.isOutgoing }.sumOf { it.monthlyLoanFee * minOf(monthsElapsed, it.monthsRemaining.coerceAtLeast(0)) }
        val incomingMessages = buildList {
            if (expiredContracts.isNotEmpty()) add("Contratos encerrados: ${expiredContracts.joinToString { it.name }}.")
            if (expiredIncoming.isNotEmpty()) add("Empréstimos encerrados: ${expiredIncoming.joinToString { it.player.name }} retornaram aos clubes de origem.")
            if (returnedPlayers.isNotEmpty()) add("Atletas retornaram de empréstimo: ${returnedPlayers.joinToString { it.name }}.")
            if (returnedFreeAgents.isNotEmpty()) add("Contrato encerrado durante empréstimo: ${returnedFreeAgents.joinToString { it.name }} ficaram livres no mercado.")
        }
        return copy(
            careerDay = nextCareerDay,
            players = retainedPlayers + returnedPlayers,
            youth = agedYouth,
            startingLineup = startingLineup.filterNot { it in expiredContracts.map(Player::name) },
            freeAgents = newFreeAgents,
            freeAgentsInitialized = freeAgentsInitialized || expiredContracts.isNotEmpty() || returnedFreeAgents.isNotEmpty(),
            loanedPlayers = activeLoans,
            cash = cash + outgoingLoanRevenue,
            totalRevenue = totalRevenue + outgoingLoanRevenue,
            monthlyWageBill = (monthlyWageBill - expiredWages - expiredLoanFees + returnedPlayers.sumOf { it.monthlyWage }).coerceAtLeast(0),
            managerContractMonths = (managerContractMonths - monthsElapsed).coerceAtLeast(0),
            managerInbox = (incomingMessages + managerInbox).take(30)
        ).normalizeLineup()
    }
    fun normalizeLineup(): AlphaGameState {
        val eligible = players.filter {
            it.injuryDays <= 0 && it.suspensionMatches <= 0 &&
                (activeCompetitionId != BrazilCupCareerEngine.competitionId || it.brazilCupSuspensionMatches <= 0) &&
                it.fitness >= 40
        }
        val eligibleNames = eligible.map { it.name }.toSet()
        val retained = startingLineup.filter { it in eligibleNames }.distinct().take(11)
        val optimized = LineupOptimizer.bestStartingEleven(this, retained)
        val replacements = optimized.filterNot { it in retained }
        return copy(startingLineup = (retained + replacements).take(11))
    }

    fun recordMatchPlayerStats(
        participants: List<String>,
        events: List<LiveMatchEvent>,
        matchId: String = "",
        playerMinutes: Map<String, Int> = emptyMap(),
        competitionId: String = "league"
    ): AlphaGameState {
        if (matchId.isNotBlank() && matchId == lastFinalizedMatchId) return this
        val isBrazilCup = competitionId == BrazilCupCareerEngine.competitionId
        val available = players.filter {
            it.injuryDays <= 0 && it.suspensionMatches <= 0 &&
                (!isBrazilCup || it.brazilCupSuspensionMatches <= 0) && it.fitness >= 40
        }
        val minutesPlayed = when {
            playerMinutes.isNotEmpty() -> playerMinutes.filterValues { it > 0 }
            participants.isNotEmpty() -> participants.distinct().associateWith { 90 }
            else -> available.take(11).associate { it.name to 90 }
        }
        val starters = available.filter { it.name in minutesPlayed.keys }.map { it.name }.toSet()
        val revised = players.map { player ->
            // The player was unavailable during this fixture; one completed match serves the suspension.
            val recoveredSuspensions = (player.suspensionMatches - 1).coerceAtLeast(0)
            val recoveredBrazilCupSuspensions = if (isBrazilCup)
                (player.brazilCupSuspensionMatches - 1).coerceAtLeast(0)
            else player.brazilCupSuspensionMatches
            if (player.name !in starters) {
                player.copy(
                    suspensionMatches = recoveredSuspensions,
                    brazilCupSuspensionMatches = recoveredBrazilCupSuspensions
                )
            } else {
                val scored = events.count { it.kind == "GOAL_HOME" && it.playerName == player.name }
                val assisted = events.count { it.kind == "GOAL_HOME" && it.assistName == player.name }
                val yellows = events.count { it.kind == "YELLOW_HOME" && it.playerName == player.name }
                val reds = events.count { it.kind == "RED_HOME" && it.playerName == player.name }
                val injuries = events.count { it.kind == "INJURY" && it.playerName == player.name }
                val playedMinutes = (minutesPlayed[player.name] ?: 0).coerceIn(1, 120)
                val fitnessLoss = ((playedMinutes * 8 + 89) / 90).coerceIn(1, 11)
                val nextAppearances = player.appearances + 1
                val nextYellowCards = if (isBrazilCup) player.yellowCardsSeason else player.yellowCardsSeason + yellows
                val yellowSuspension = if (!isBrazilCup && nextYellowCards / 5 > player.yellowCardsSeason / 5) 1 else 0
                val nextBrazilCupYellowCards = if (isBrazilCup) player.brazilCupYellowCards + yellows else player.brazilCupYellowCards
                val brazilCupYellowSuspension = if (isBrazilCup &&
                    nextBrazilCupYellowCards / BrazilCup2027Engine.yellowCardsForSuspension >
                    player.brazilCupYellowCards / BrazilCup2027Engine.yellowCardsForSuspension) 1 else 0
                val brazilCupMatchSuspension = if (isBrazilCup)
                    maxOf(reds, brazilCupYellowSuspension) else 0
                val matchRating = (6.2 + scored * 1.25 + assisted * 0.75 - yellows * 0.15 - reds * 1.0 +
                    (player.rating - 60) / 100.0).coerceIn(4.0, 10.0)
                player.copy(
                    fitness = (player.fitness - fitnessLoss).coerceAtLeast(0),
                    injuryDays = if (injuries > 0) maxOf(player.injuryDays, 7) else player.injuryDays,
                    yellowCardsSeason = nextYellowCards,
                    redCardsSeason = player.redCardsSeason + reds,
                    suspensionMatches = if (isBrazilCup) recoveredSuspensions else recoveredSuspensions + reds + yellowSuspension,
                    brazilCupYellowCards = nextBrazilCupYellowCards,
                    brazilCupSuspensionMatches = if (isBrazilCup)
                        player.brazilCupSuspensionMatches + brazilCupMatchSuspension
                    else recoveredBrazilCupSuspensions,
                    appearances = nextAppearances,
                    goals = player.goals + scored,
                    assists = player.assists + assisted,
                    averageMatchRating = ((player.averageMatchRating * player.appearances) + matchRating) / nextAppearances,
                    careerAppearances = player.careerAppearances + 1,
                    careerGoals = player.careerGoals + scored,
                    careerAssists = player.careerAssists + assisted,
                    minutesPlayedSeason = player.minutesPlayedSeason + playedMinutes,
                    careerMinutesPlayed = player.careerMinutesPlayed + playedMinutes
                )
            }
        }
        return copy(players = revised, lastFinalizedMatchId = matchId.ifBlank { lastFinalizedMatchId })
    }
    val goalDifference get() = goalsFor - goalsAgainst
    fun upgradeFacility(facility: String): Pair<AlphaGameState, String> {
        if (activeMatch != null) return this to "Melhorias estruturais ficam disponíveis após a partida."
        val current = when (facility) {
            "training" -> trainingCenterLevel
            "academy" -> academyLevel
            "medical" -> medicalCenterLevel
            "pitch" -> pitchQualityLevel
            else -> return this to "Melhoria não encontrada."
        }
        if (current >= 5) return this to "Esta estrutura já está no nível máximo."
        val cost = when (facility) {
            "training" -> 1_200_000L * current
            "academy" -> 950_000L * current
            "medical" -> 850_000L * current
            else -> 1_000_000L * current
        }
        if (cash < cost) return this to "Caixa insuficiente. São necessários R$ ${cost}."
        val revised = when (facility) {
            "training" -> copy(trainingCenterLevel = current + 1)
            "academy" -> copy(academyLevel = current + 1)
            "medical" -> copy(medicalCenterLevel = current + 1)
            else -> copy(pitchQualityLevel = current + 1)
        }
        return revised.copy(cash = cash - cost, totalExpenses = totalExpenses + cost) to
            "Melhoria concluída. Estrutura evoluiu para o nível ${current + 1}."
    }
    val position get() = (20 - points / 3).coerceIn(1, 20)
    fun cashLabel() = "R$ " + java.text.NumberFormat.getIntegerInstance(java.util.Locale.forLanguageTag("pt-BR")).format(cash)
    fun withImportedData(fixtures: List<ImportedFixture>, competitions: List<String>, updatedAt: String) = copy(importedFixtures = fixtures, importedCompetitions = competitions, dataUpdatedAt = updatedAt)
    fun createYouth(): Pair<AlphaGameState, String> {
        if (activeMatch != null) return this to "A gestão da base fica disponível após a partida."
        if (youth.size >= 8) return this to "Categorias de base cheias. Promova ou dispense um atleta antes de buscar outro."
        val scoutingFee = 75_000L
        if (cash < scoutingFee) return this to "Saldo insuficiente para observar um novo jovem. Custo: R$ ${scoutingFee / 1000} mil."
        val firstNames = listOf("Caio", "Davi", "Miguel", "João", "Arthur", "Ryan", "Enzo", "Breno", "Samuel", "Luan", "Vitor", "Heitor", "Pedro", "Gabriel", "Matheus")
        val surnames = listOf("Oliveira", "Santos", "Costa", "Lima", "Carvalho", "Almeida", "Ferreira", "Barbosa", "Nascimento", "Mendes", "Ribeiro", "Gomes")
        val positions = listOf("GOL", "ZAG", "LE", "LD", "VOL", "MC", "MEI", "PE", "PD", "ATA")
        val nextScoutingSequence = academyScoutingSequence + 1
        val random = Random(careerDay * 31 + nextScoutingSequence * 997 + academyLevel * 101)
        val occupied = (players + youth).map { it.name }.toSet()
        val name = firstNames.flatMap { first -> surnames.map { surname -> "$first $surname" } }
            .shuffled(random).firstOrNull { it !in occupied } ?: listOf("João Pedro", "Lucas Martins", "Gabriel Souza", "Matheus Lima")[youth.size % 4]
        val age = random.nextInt(15, 20)
        val rating = (40 + academyLevel * 2 + random.nextInt(0, 9)).coerceAtMost(65)
        val potential = (rating + random.nextInt(10, 27) + academyLevel).coerceAtMost(90)
        val newPlayer = Player(
            name, positions.random(random), rating, age, potential,
            random.nextInt(82, 96), random.nextInt(58, 78),
            (rating * rating * 900L).coerceAtLeast(75_000L),
            generated = true, monthlyWage = 0L, contractMonths = 0, sourceLabel = "BASE DO CLUBE"
        )
        val message = "Novo jovem observado: ${newPlayer.name}, ${newPlayer.age} anos, potencial ${newPlayer.potential}."
        return copy(
            cash = cash - scoutingFee,
            totalExpenses = totalExpenses + scoutingFee,
            youth = youth + newPlayer,
            academyScoutingSequence = nextScoutingSequence,
            managerInbox = (listOf(message) + managerInbox).take(30)
        ) to "Novo jovem integrado à base por R$ ${scoutingFee / 1000} mil."
    }

    fun releaseYouth(playerName: String): Pair<AlphaGameState, String> {
        if (activeMatch != null) return this to "A gestão da base fica disponível após a partida."
        val prospect = youth.firstOrNull { it.name == playerName }
            ?: return this to "Jovem não encontrado na base."
        val message = "${prospect.name} deixou as categorias de base."
        return copy(
            youth = youth.filterNot { it.name == playerName },
            managerInbox = (listOf(message) + managerInbox).take(30)
        ) to "${prospect.name} dispensado da base. Uma vaga foi liberada."
    }

    fun promoteYouth(playerName: String): Pair<AlphaGameState, String> {
        if (activeMatch != null) return this to "A gestão da base fica disponível após a partida."
        val prospect = youth.firstOrNull { it.name == playerName } ?: return this to "Jovem não encontrado na base."
        if (prospect.age < 16) return this to "O atleta ainda não tem idade para assinar contrato profissional. A promoção é permitida a partir dos 16 anos."
        if (players.size >= 30) return this to "Elenco principal cheio. Libere uma vaga antes da promoção."
        val signingFee = (prospect.marketValue * 6L / 100L).coerceIn(50_000L, 250_000L)
        if (cash < signingFee) return this to "Saldo insuficiente para formalizar o primeiro contrato."
        val wage = (prospect.rating * 900L).coerceAtLeast(3_500L)
        val promoted = prospect.copy(
            monthlyWage = wage, contractMonths = 36, morale = 80,
            sourceLabel = "BASE DO CLUBE"
        )
        val message = "${prospect.name} foi promovido da base ao elenco principal."
        val updated = copy(
            cash = cash - signingFee,
            totalExpenses = totalExpenses + signingFee,
            monthlyWageBill = monthlyWageBill + wage,
            players = players + promoted,
            youth = youth.filterNot { it.name == playerName },
            transferHistory = transferHistory + TransferOffer("ACADEMY-$careerDay", prospect.name, clubName, signingFee, "PROMOVIDO DA BASE"),
            managerInbox = (listOf(message) + managerInbox).take(30)
        ).normalizeLineup()
        return updated to "Promoção concluída: ${prospect.name} assinou por 36 meses."
    }

    fun availableListings(): List<TransferListing> = if (transferMarketInitialized) transferListings else TransferMarketEngine.marketListings(this)
    fun makeOffer(listingId: String, offer: Long): Pair<AlphaGameState, String> {
        if (activeMatch != null) return this to "Finalize a partida antes de negociar contratações."
        val listing = availableListings().firstOrNull { it.id == listingId } ?: return this to "Jogador não encontrado no mercado."
        if (offer <= 0L) return this to "Informe uma proposta válida."
        if (offer > cash) return this to "Saldo insuficiente para essa proposta."
        if (players.size >= 30) return this to "Elenco cheio. Libere uma vaga antes de contratar."
        val accepted = offer >= (listing.askingPrice * 0.92).toLong()
        val history = transferHistory + TransferOffer(listing.id, listing.player.name, clubName, offer, if (accepted) "ACEITA" else "RECUSADA")
        return if (accepted) copy(
            cash = cash - offer,
            totalExpenses = totalExpenses + offer,
            monthlyWageBill = monthlyWageBill + listing.player.monthlyWage,
            players = players + listing.player.copy(morale = 75, contractMonths = (listing.contractYears * 12).coerceIn(1, 60)),
            transferListings = availableListings().filterNot { it.id == listingId },
            transferMarketInitialized = true,
            transferHistory = history
        ) to "Proposta aceita: ${listing.player.name} contratado por ${money(offer)}."
        else copy(transferHistory = history) to "Proposta recusada pelo ${listing.sellingClub}. Tente novamente com valor maior."
    }
    fun availableFreeAgents(): List<Player> = if (freeAgentsInitialized) freeAgents else (demoFreeAgents() + freeAgents).distinctBy { it.name }.filterNot { candidate -> players.any { it.name == candidate.name } }
    private fun demoFreeAgents() = listOf(
        Player("Rafael Nogueira", "ATA", 62, 26, 65, marketValue = 1_100_000, monthlyWage = 58_000),
        Player("Caio Mendonça", "VOL", 59, 24, 68, marketValue = 850_000, monthlyWage = 42_000),
        Player("Bruno Tavares", "GOL", 64, 29, 65, marketValue = 900_000, monthlyWage = 49_000)
    )
    fun signFreeAgent(playerName: String): Pair<AlphaGameState, String> {
        if (activeMatch != null) return this to "Finalize a partida antes de contratar um agente livre."
        val player = availableFreeAgents().firstOrNull { it.name == playerName } ?: return this to "Agente livre não encontrado."
        if (cash < player.monthlyWage * 2L) return this to "Caixa insuficiente para luvas e custos iniciais."
        if (players.size >= 30) return this to "Elenco cheio. Libere uma vaga antes de contratar."
        return copy(players = players + player.copy(morale = 72, contractMonths = 24), freeAgents = availableFreeAgents().filterNot { it.name == playerName },
            freeAgentsInitialized = true,
            cash = cash - player.monthlyWage * 2L, totalExpenses = totalExpenses + player.monthlyWage * 2L,
            monthlyWageBill = monthlyWageBill + player.monthlyWage,
            managerInbox = (managerInbox + "Agente livre contratado: $playerName.").takeLast(30)) to "$playerName assinou sem taxa de transferência."
    }
    fun takePlayerOnLoan(playerName: String): Pair<AlphaGameState, String> {
        if (activeMatch != null) return this to "Finalize a partida antes de contratar por empréstimo."
        val player = availableListings().firstOrNull { it.player.name == playerName }?.player ?: return this to "Jogador indisponível para empréstimo."
        if (players.size >= 30) return this to "Elenco cheio. Libere uma vaga antes de contratar."
        val monthlyFee = (player.monthlyWage * 0.35).toLong().coerceAtLeast(5_000L)
        if (cash < monthlyFee * 2L) return this to "Caixa insuficiente para os custos iniciais do empréstimo."
        val loan = PlayerLoan(player, availableListings().first { it.player.name == playerName }.sellingClub, monthlyFee, 12, (player.marketValue * 1.2).toLong())
        return copy(players = players + player.copy(morale = 70), loanedPlayers = loanedPlayers + loan,
            cash = cash - monthlyFee * 2L, totalExpenses = totalExpenses + monthlyFee * 2L,
            monthlyWageBill = monthlyWageBill + monthlyFee,
            transferListings = availableListings().filterNot { it.player.name == playerName },
            incomingBids = incomingBids.filterNot { it.playerName == playerName },
            transferMarketInitialized = true) to "Empréstimo de $playerName concluído por 12 meses, com opção de compra."
    }
    fun setStartingLineup(names: List<String>): Pair<AlphaGameState, String> {
        if (activeMatch != null) return this to "Ajustes de escalação durante a partida devem ser feitos no comando tático."
        val validNames = players.filter {
            it.fitness >= 40 && it.injuryDays <= 0 && it.suspensionMatches <= 0 &&
                (activeCompetitionId != BrazilCupCareerEngine.competitionId || it.brazilCupSuspensionMatches <= 0)
        }.map { it.name }.toSet()
        val chosen = names.distinct().filter { it in validNames }.take(11)
        val ordered = chosen.sortedBy { name ->
            val player = players.firstOrNull { it.name == name }
            when (PlayerPositionClassifier.group(player?.position.orEmpty())) {
                PlayerPositionClassifier.GOALKEEPER -> 0
                PlayerPositionClassifier.DEFENDER -> 1
                PlayerPositionClassifier.MIDFIELDER -> 2
                else -> 3
            }
        }
        return copy(startingLineup = ordered) to "Escalação salva: ${ordered.size}/11 titulares selecionados."
    }
    fun renewPlayerContract(playerName: String, offeredMonthlyWage: Long, months: Int = 24): Pair<AlphaGameState, String> {
        if (activeMatch != null) return this to "Renovações contratuais ficam disponíveis após a partida."
        val player = players.firstOrNull { it.name == playerName } ?: return this to "Jogador não encontrado."
        if (offeredMonthlyWage <= 0L || months !in 6..60) return this to "Condições de renovação inválidas."
        if (offeredMonthlyWage < (player.monthlyWage * 0.90).toLong()) return this to "O jogador recusou: salário abaixo da expectativa."
        val signingBonus = offeredMonthlyWage * 2L
        if (cash < signingBonus) return this to "Caixa insuficiente para pagar as luvas."
        val revised = player.copy(monthlyWage = offeredMonthlyWage, contractMonths = months, morale = (player.morale + 5).coerceAtMost(99))
        val revisedBill = (monthlyWageBill + offeredMonthlyWage - player.monthlyWage).coerceAtLeast(0L)
        return copy(players = players.map { if (it.name == playerName) revised else it }, monthlyWageBill = revisedBill,
            cash = cash - signingBonus, totalExpenses = totalExpenses + signingBonus,
            managerInbox = (managerInbox + "Contrato renovado: $playerName por $months meses.").takeLast(30)) to
            "Renovação concluída: $playerName recebe ${money(offeredMonthlyWage)}/mês por $months meses."
    }
    fun loanPlayerOut(playerName: String, destinationClub: String, months: Int, monthlyFee: Long): Pair<AlphaGameState, String> {
        val player = players.firstOrNull { it.name == playerName } ?: return this to "Jogador não encontrado no elenco."
        if (destinationClub.isBlank() || destinationClub == clubName) return this to "Escolha um clube de destino válido."
        if (months !in 1..24 || monthlyFee <= 0L) return this to "Prazo ou compensação mensal inválidos."
        if (activeMatch != null) return this to "Finalize a partida antes de concluir um empréstimo."
        if (players.size <= 11) return this to "O elenco precisa manter pelo menos 11 jogadores."
        if (loanedPlayers.any { it.player.name == playerName }) return this to "Este atleta já possui um vínculo de empréstimo."
        val loan = PlayerLoan(player, destinationClub, monthlyFee, months, null, isOutgoing = true)
        val updated = copy(players = players.filterNot { it.name == playerName },
            startingLineup = startingLineup - playerName, loanedPlayers = loanedPlayers + loan,
            monthlyWageBill = (monthlyWageBill - player.monthlyWage).coerceAtLeast(0L),
            incomingBids = incomingBids.filterNot { it.playerName == playerName },
            transferHistory = transferHistory + TransferOffer("LOAN-${transferHistory.size + 1}", playerName, destinationClub, monthlyFee * months, "EMPRESTADO"),
            managerInbox = (listOf("Empréstimo de ${player.name} para $destinationClub por $months meses. Compensação: ${money(monthlyFee)}/mês.") + managerInbox).take(30)
        ).normalizeLineup()
        return updated to "${player.name} emprestado ao $destinationClub por $months meses."
    }

    fun retirePlayer(playerName: String): Pair<AlphaGameState, String> {
        if (activeMatch != null) return this to "A aposentadoria é uma decisão de carreira e só pode ser registrada após o encerramento da partida."
        val player = players.firstOrNull { it.name == playerName }
            ?: return this to "Jogador não encontrado no elenco."
        if (loanedPlayers.any { it.player.name == playerName })
            return this to "Atleta emprestado deve retornar ao clube de origem antes de encerrar a carreira."
        if (players.size <= 1) return this to "O clube precisa manter ao menos um jogador no elenco."
        val record = TransferOffer("RETIRE-$careerDay-${player.name.hashCode()}", player.name, clubName, 0L, "APOSENTADO")
        val message = "${player.name} anunciou sua aposentadoria aos ${player.age} anos. Histórico preservado: ${player.careerAppearances} jogos, ${player.careerGoals} gols e ${player.careerAssists} assistências."
        val updated = copy(
            players = players.filterNot { it.name == playerName },
            startingLineup = startingLineup - playerName,
            monthlyWageBill = (monthlyWageBill - player.monthlyWage).coerceAtLeast(0L),
            incomingBids = incomingBids.filterNot { it.playerName == playerName },
            transferHistory = transferHistory + record,
            managerInbox = (listOf(message) + managerInbox).take(30)
        ).normalizeLineup()
        return updated to "Aposentadoria registrada para ${player.name}. O histórico de carreira foi preservado."
    }
    fun sellPlayer(playerName: String, price: Long): Pair<AlphaGameState, String> {
        if (activeMatch != null) return this to "Finalize a partida antes de negociar a venda de atletas."
        val player = players.firstOrNull { it.name == playerName } ?: return this to "Jogador não encontrado no elenco."
        if (price <= 0L) return this to "Informe um valor de venda válido."
        if (loanedPlayers.any { it.player.name == playerName }) return this to "Atleta emprestado não pode ser vendido pelo clube atual."
        if (players.size <= 1) return this to "O clube precisa manter pelo menos um jogador no elenco."
        return copy(players = players - player, startingLineup = startingLineup - player.name,
            monthlyWageBill = (monthlyWageBill - player.monthlyWage).coerceAtLeast(0),
            cash = cash + price, totalRevenue = totalRevenue + price,
            incomingBids = incomingBids.filterNot { it.playerName == player.name },
            transferHistory = transferHistory + TransferOffer("SALE-${transferHistory.size + 1}", player.name, "Outro clube", price, "VENDIDO")).normalizeLineup() to
            "${player.name} vendido por ${money(price)}."
    }
    private fun money(value: Long) = "R$ " + java.text.NumberFormat.getIntegerInstance(java.util.Locale.forLanguageTag("pt-BR")).format(value)
    fun startNewCareer(
        club: ClubOption,
        manager: String,
        importedPlayers: List<Player> = emptyList(),
        importedRivals: List<RivalClub> = emptyList(),
        importedLeagueTeams: List<String> = emptyList(),
        careerDivisionOverride: String? = null,
        importedLeagueTwoRounds: Boolean = true,
        careerCompetitionNameOverride: String? = null,
        careerCompetitionConfiguredOverride: Boolean = false,
        careerPromotionPlacesOverride: Int = 0,
        careerRelegationPlacesOverride: Int = 0
    ): AlphaGameState {
        val positions = listOf("GOL","GOL","LD","LD","ZAG","ZAG","ZAG","ZAG","LE","LE","VOL","VOL","MC","MC","MC","MEI","MEI","PE","PE","PD","ATA","ATA")
        val firstNames = listOf("Adriano","Alan","André","Arthur","Bruno","Caio","Carlos","Daniel","Davi","Diego","Eduardo","Felipe","Gabriel","Gustavo","Henrique","Igor","João","Lucas","Marcos","Matheus","Murilo","Rafael","Renan","Thiago","Vinícius","Wesley")
        val surnames = listOf("Almeida","Andrade","Barbosa","Barros","Carvalho","Costa","Dias","Fernandes","Ferreira","Gomes","Lima","Lopes","Melo","Mendes","Monteiro","Moreira","Nascimento","Oliveira","Pereira","Ramos","Ribeiro","Rocha","Santos","Silva","Souza","Teixeira")
        val random = Random(club.name.hashCode())
        val names = (firstNames.flatMap { first -> surnames.map { last -> "$first $last" } }).shuffled(random).iterator()
        val generatedRoster = positions.mapIndexed { index, position ->
            val rating = (club.strength + random.nextInt(-5, 6)).coerceIn(42, 86)
            val age = when (index % 6) { 0 -> random.nextInt(27, 35); 1 -> random.nextInt(24, 32); 2 -> random.nextInt(20, 29); else -> random.nextInt(18, 31) }
            Player(names.next(), position, rating, age,
                potential = (rating + random.nextInt(4, 19)).coerceAtMost(90),
                fitness = random.nextInt(82, 97), morale = random.nextInt(58, 81),
                marketValue = (rating * rating * 1_500L).coerceAtLeast(90_000L),
                generated = true, sourceLabel = "SIMULADO • MOTOR")
        }
        val imported = importedPlayers.filter { it.name.isNotBlank() }.distinctBy { it.name }.take(30)
            .map { it.copy(sourceLabel = "BASE COMUNITÁRIA • v26 • OVR ESTIMADO", generated = false) }
        val roster = if (imported.size >= 18) imported else imported + generatedRoster
            .filterNot { candidate -> imported.any { it.position == candidate.position && it.name == candidate.name } }
            .take((22 - imported.size).coerceAtLeast(0))
        val youthName = names.next()
        val youthPlayer = Player(youthName, "MEI", 48 + random.nextInt(0, 9), 17,
            potential = 76 + random.nextInt(0, 13), generated = true)
        val fixtures = if (importedLeagueTeams.size >= 2) {
            CareerSeasonEngine.createImportedLeague(club.name, importedLeagueTeams, importedLeagueTwoRounds)
        } else {
            CareerSeasonEngine.createLeague(club.name) + CareerSeasonEngine.createCup(club.name) +
                BrazilCupCareerEngine.create(club.name, seed = club.name.hashCode())
        }
        return AlphaGameState(club.name, club.budget, 0, 0, 0, 0, 0, 0, 0, 72, roster,
            listOf(youthPlayer), stadiumCapacity = club.stadium, monthlyWageBill = roster.sumOf { it.monthlyWage },
            managerName = manager.ifBlank { "Treinador da casa" }, careerStarted = true,
            careerFixtures = fixtures, activeCompetitionId = "league",
            careerDivision = careerDivisionOverride ?: (Brazil2027Data.club(club.name)?.division ?: "D"),
            careerLeagueTeams = importedLeagueTeams.distinct(),
            careerLeagueTwoRounds = importedLeagueTwoRounds,
            careerCompetitionName = careerCompetitionNameOverride.orEmpty(),
            careerCompetitionConfigured = careerCompetitionConfiguredOverride,
            careerPromotionPlaces = careerPromotionPlacesOverride.coerceAtLeast(0),
            careerRelegationPlaces = careerRelegationPlacesOverride.coerceAtLeast(0),
            rivalClubs = importedRivals.filterNot { it.name == club.name }.ifEmpty {
                RivalClubAI.initialClubs().filterNot { it.name == club.name }
            })
    }
    companion object {
        fun initial() = AlphaGameState("Sport Club do Recife", 12_500_000, 0, 0, 0, 0, 0, 0, 0, 72,
            listOf(Player("Marcelo Farias", "GOL", 72, 27), Player("Rafael Barros", "ZAG", 70, 25),
                Player("Lucas Ferreira", "LE", 68, 23), Player("Gustavo Mendes", "MEI", 73, 24), Player("Bruno Oliveira", "ATA", 71, 22)),
            listOf(Player("João Pedro Lima", "MEI", 52, 17, 75, generated = true), Player("Matheus Costa", "ATA", 49, 16, 79, generated = true)), careerStarted = false)
    }
}
