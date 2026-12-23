package com.footballintelligence.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class TransferMarketEngineTest {
    private fun career() = AlphaGameState.initial().startNewCareer(CareerSeasonEngine.clubs.first(), "Treinador Teste")

    @Test
    fun acceptedTransferRemovesListingAndUpdatesCashExpensesAndPayroll() {
        val state = career()
        val listing = state.availableListings().first()
        val result = state.makeOffer(listing.id, listing.askingPrice)
        val updated = result.first

        assertTrue(result.second.contains("contratado"))
        assertEquals(state.cash - listing.askingPrice, updated.cash)
        assertEquals(state.totalExpenses + listing.askingPrice, updated.totalExpenses)
        assertEquals(state.monthlyWageBill + listing.player.monthlyWage, updated.monthlyWageBill)
        assertFalse(updated.availableListings().any { it.id == listing.id })
    }

    @Test
    fun emptyTransferMarketDoesNotRespawnDemoListings() {
        val initial = career()
        val listing = initial.availableListings().first { it.askingPrice <= initial.cash }
        var state = initial.copy(transferListings = listOf(listing), transferMarketInitialized = true)
        state = state.makeOffer(listing.id, listing.askingPrice).first
        assertTrue(state.transferMarketInitialized)
        assertTrue(state.availableListings().isEmpty())
    }

    @Test
    fun freeAgentsDoNotRespawnAfterAllAreSigned() {
        var state = career()
        val agents = state.availableFreeAgents()
        agents.forEach { agent ->
            state = state.signFreeAgent(agent.name).first
        }
        assertTrue(state.freeAgentsInitialized)
        assertTrue(state.availableFreeAgents().isEmpty())
    }

    @Test
    fun sellingPlayerRemovesWageAndLineupReference() {
        val state = career()
        val player = state.players.first()
        val prepared = state.copy(startingLineup = listOf(player.name, state.players[1].name))
        val updated = prepared.sellPlayer(player.name, 500_000L).first

        assertFalse(updated.players.any { it.name == player.name })
        assertFalse(updated.startingLineup.contains(player.name))
        assertEquals((prepared.monthlyWageBill - player.monthlyWage).coerceAtLeast(0), updated.monthlyWageBill)
    }

    @Test
    fun careerAdministrationIsBlockedWhileMatchIsActive() {
        val base = career()
        val player = base.players.first()
        val live = base.copy(activeMatch = LiveMatchState("Rival", 60.0, true))

        assertSame(live, live.retirePlayer(player.name).first)
        assertSame(live, live.sellPlayer(player.name, player.marketValue).first)
        assertSame(live, live.renewPlayerContract(player.name, player.monthlyWage, 24).first)
        val listing = live.availableListings().first()
        assertSame(live, live.makeOffer(listing.id, listing.askingPrice).first)
        assertSame(live, live.signFreeAgent(live.availableFreeAgents().first().name).first)
        assertSame(live, live.takePlayerOnLoan(listing.player.name).first)
    }

    @Test
    fun incomingBidCannotBeGeneratedOrResolvedDuringLiveMatch() {
        val base = career()
        val player = base.players.first()
        val bid = TransferBid(player.name, "Clube interessado", 900_000L)
        val live = base.copy(activeMatch = LiveMatchState("Rival", 60.0, true), incomingBids = listOf(bid))

        assertSame(live, TransferMarketEngine.generateBids(live))
        assertSame(live, TransferMarketEngine.resolveBid(live, 0, true).first)
        assertSame(live, TransferMarketEngine.resolveBid(live, 0, false).first)
        assertSame(live, live.setStartingLineup(live.players.take(11).map { it.name }).first)
        assertSame(live, live.upgradeFacility("training").first)
        assertSame(live, live.createYouth().first)
        assertSame(live, live.advanceCalendarWeeks(1))
        assertSame(live, TrainingEngine.applyWeekly(live))
        assertSame(live, CareerSeasonEngine.finishSeason(live).first)
    }

    @Test
    fun retiringPlayerLeavesSquadAndPayrollButPreservesCareerRecord() {
        val state = career()
        val player = state.players.first()
        val prepared = state.copy(startingLineup = listOf(player.name, state.players[1].name))
        val result = prepared.retirePlayer(player.name)
        val updated = result.first

        assertTrue(result.second.contains("Aposentadoria"))
        assertFalse(updated.players.any { it.name == player.name })
        assertFalse(updated.startingLineup.contains(player.name))
        assertEquals((prepared.monthlyWageBill - player.monthlyWage).coerceAtLeast(0L), updated.monthlyWageBill)
        assertTrue(updated.transferHistory.any { it.playerName == player.name && it.status == "APOSENTADO" })
        assertTrue(updated.managerInbox.any { it.contains(player.name) && it.contains("Histórico preservado") })
    }

    @Test
    fun acceptedIncomingBidRemovesPlayerAndPayrollCommitment() {
        val state = career()
        val player = state.players.first()
        val bid = TransferBid(player.name, "Clube interessado", 900_000L)
        val prepared = state.copy(incomingBids = listOf(bid), startingLineup = listOf(player.name))
        val updated = TransferMarketEngine.resolveBid(prepared, 0, true).first

        assertFalse(updated.players.any { it.name == player.name })
        assertFalse(updated.startingLineup.contains(player.name))
        assertEquals((prepared.monthlyWageBill - player.monthlyWage).coerceAtLeast(0), updated.monthlyWageBill)
        assertEquals(prepared.cash + bid.fee, updated.cash)
    }

    @Test
    fun outgoingLoanRemovesPlayerAndReturnsHimWithSettledFees() {
        val state = career()
        val player = state.players.first().copy(contractMonths = 24)
        val prepared = state.copy(players = listOf(player) + state.players.drop(1), startingLineup = listOf(player.name))
        val fee = 80_000L
        val result = prepared.loanPlayerOut(player.name, "Clube Destino", 6, fee)
        val loaned = result.first

        assertTrue(result.second.contains("emprestado"))
        assertFalse(loaned.players.any { it.name == player.name })
        assertFalse(loaned.startingLineup.contains(player.name))
        assertEquals((prepared.monthlyWageBill - player.monthlyWage).coerceAtLeast(0L), loaned.monthlyWageBill)
        assertTrue(loaned.loanedPlayers.single().isOutgoing)
        assertEquals(prepared.cash, loaned.cash)

        val returned = loaned.advanceCalendarWeeks(26)
        assertTrue(returned.players.any { it.name == player.name })
        assertTrue(returned.loanedPlayers.isEmpty())
        assertEquals(loaned.cash + fee * 6L, returned.cash)
        assertEquals(loaned.monthlyWageBill + player.monthlyWage, returned.monthlyWageBill)
        assertTrue(returned.managerInbox.any { it.contains(player.name) && it.contains("retornaram") })
    }

    @Test
    fun loanedPlayerCannotBeSoldOrReceiveIncomingBid() {
        val state = career()
        val player = state.players.first().copy(rating = 75, age = 24)
        val loan = PlayerLoan(player, "Clube de origem", 20_000L, 8, 1_000_000L)
        val prepared = state.copy(
            players = listOf(player) + state.players.drop(1),
            loanedPlayers = listOf(loan)
        )

        val directSale = prepared.sellPlayer(player.name, 1_000_000L)
        assertTrue(directSale.second.contains("emprestado"))
        val withBid = prepared.copy(incomingBids = listOf(TransferBid(player.name, "Interessado", 1_000_000L)))
        val bidSale = TransferMarketEngine.resolveBid(withBid, 0, true)
        assertTrue(bidSale.second.contains("emprestado"))
        assertTrue(TransferMarketEngine.generateBids(prepared).incomingBids.none { it.playerName == player.name })
    }

    @Test
    fun unansweredTransferBidsExpireWhenCareerWeekAdvances() {
        val state = career()
        val player = state.players.first()
        val bid = TransferBid(player.name, "Test Buyer", 1_000_000L)
        val prepared = state.copy(incomingBids = listOf(bid))
        val updated = CareerWeekEngine.advance(prepared, 1)

        assertTrue(updated.incomingBids.none { it.buyingClub == "Test Buyer" })
        assertTrue(updated.managerInbox.any { it.contains("expiraram") })
    }

    @Test
    fun rejectingOneBidKeepsOtherPlayerOffers() {
        val state = career()
        val first = state.players[0]
        val second = state.players[1]
        val prepared = state.copy(incomingBids = listOf(
            TransferBid(first.name, "Buyer One", 300_000L),
            TransferBid(second.name, "Buyer Two", 400_000L)
        ))
        val updated = TransferMarketEngine.resolveBid(prepared, 0, false).first
        assertEquals(1, updated.incomingBids.size)
        assertEquals(second.name, updated.incomingBids.single().playerName)
    }

    @Test
    fun acceptingOneBidClearsAllOffersForTheSoldPlayer() {
        val state = career()
        val player = state.players.first()
        val prepared = state.copy(incomingBids = listOf(
            TransferBid(player.name, "Buyer One", 300_000L),
            TransferBid(player.name, "Buyer Two", 400_000L)
        ))
        val updated = TransferMarketEngine.resolveBid(prepared, 0, true).first
        assertTrue(updated.incomingBids.none { it.playerName == player.name })
    }

    @Test
    fun demoMarketsNeverOfferPlayersAlreadyInTheSquad() {
        val state = career()
        val listingPlayer = state.availableListings().first().player
        val freeAgent = state.availableFreeAgents().first()
        val expanded = state.copy(players = state.players + listingPlayer + freeAgent)

        assertTrue(expanded.availableListings().none { it.player.name == listingPlayer.name })
        assertTrue(expanded.availableFreeAgents().none { it.name == freeAgent.name })
    }

    @Test
    fun lineupAutomaticallyRefillsAfterPlayerSale() {
        val state = career()
        val sold = state.players.first()
        val prepared = state.copy(startingLineup = state.players.take(11).map { it.name })
        val updated = prepared.sellPlayer(sold.name, 500_000L).first

        assertEquals(11, updated.startingLineup.size)
        assertFalse(updated.startingLineup.contains(sold.name))
        assertTrue(updated.startingLineup.all { name -> updated.players.any { it.name == name && it.injuryDays <= 0 && it.suspensionMatches <= 0 && it.fitness >= 25 } })
    }
    @Test
    fun marketIsGeneratedFromRivalClubsAndChangesWithCareerWeek() {
        val state = career()
        val first = TransferMarketEngine.marketListings(state)
        val nextWeek = TransferMarketEngine.marketListings(state.copy(seasonWeek = state.seasonWeek + 1))
        assertTrue(first.size >= state.rivalClubs.size)
        assertTrue(first.all { listing -> state.rivalClubs.any { it.name == listing.sellingClub } })
        assertTrue(first.map { it.id }.toSet() != nextWeek.map { it.id }.toSet())
        assertTrue(first.none { listing -> state.players.any { it.name == listing.player.name } })
    }

    @Test
    fun scoutingExposesRealRivalClubSquadAndAllowsDirectOffer() {
        val state = career()
        val rival = state.rivalClubs.first()
        val roster = RivalClubAI.roster(rival)
        assertTrue(roster.size >= 16)
        assertTrue(roster.all { it.name.isNotBlank() && it.rating in 40..91 })
        val player = roster.first()
        val affordableState = state.copy(cash = maxOf(state.cash, player.marketValue * 3))
        val result = TransferMarketEngine.makeScoutingOffer(affordableState, rival.name, player, player.marketValue * 2)
        assertTrue(result.second.contains("contratado"))
        assertTrue(result.first.players.any { it.name == player.name })
    }


    @Test
    fun importedRivalRosterIsUsedInsteadOfProceduralDemoPlayers() {
        val base = career()
        val actualSquad = listOf(
            Player("Atleta Real da Base", "ATA", 78, 24),
            Player("Outro Atleta Real", "VOL", 72, 26)
        )
        val rival = RivalClub("Clube Global", 74, 8_000_000L, 1_000_000L, 70, 65,
            "Equilibrado", roster = actualSquad)
        assertSame(actualSquad, RivalClubAI.roster(rival))
        val withImportedRival = base.copy(rivalClubs = listOf(rival))
        val listings = TransferMarketEngine.marketListings(withImportedRival)
        assertTrue(listings.all { listing -> actualSquad.any { it.name == listing.player.name } })
    }

    @Test
    fun weeklyMarketRefreshReplacesExpiredOpportunities() {
        val state = career()
        val first = TransferMarketEngine.refreshMarket(state)
        val next = TransferMarketEngine.refreshMarket(first.copy(seasonWeek = first.seasonWeek + 1))
        assertTrue(first.transferMarketInitialized)
        assertTrue(next.transferListings.all { listing -> next.rivalClubs.any { it.name == listing.sellingClub } })
        assertTrue(first.transferListings.map { it.id }.toSet() != next.transferListings.map { it.id }.toSet())
    }

}
