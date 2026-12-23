package com.footballintelligence.app.domain

import kotlin.random.Random

object TransferMarketEngine {
    /** Generates a fresh, deterministic market from the actual rival-club world state. */
    fun marketListings(state: AlphaGameState): List<TransferListing> {
        val clubs = state.rivalClubs.filter { it.name != state.clubName }
        if (clubs.isEmpty()) return emptyList()
        val seed = state.clubName.hashCode() * 31 + state.seasonYear * 17 + state.seasonWeek * 101 + state.careerDay
        val random = Random(seed)
        return clubs.flatMapIndexed { clubIndex, club ->
            val roster = RivalClubAI.roster(club)
            val candidates = roster.filter { player ->
                val positionNeed = state.players.count { it.position == player.position } <= 1
                val ageFactor = player.age >= 30 || player.contractMonths <= 12
                val budgetPressure = club.cash < club.monthlyWages * 3
                positionNeed || ageFactor || budgetPressure || player.rating < club.strength - 5
            }.ifEmpty { roster }
            val count = (1 + random.nextInt(0, 3)).coerceAtMost(candidates.size)
            candidates.shuffled(random).take(count).mapIndexed { index, player ->
                val urgency = when {
                    club.cash < club.monthlyWages * 2 -> 0.78
                    player.contractMonths <= 8 -> 0.82
                    player.age >= 31 -> 0.88
                    else -> 1.0
                }
                val asking = (player.marketValue * urgency * random.nextDouble(1.02, 1.30)).toLong().coerceAtLeast(100_000L)
                TransferListing("MKT-${state.seasonYear}-${state.seasonWeek}-$clubIndex-$index-${player.name.hashCode()}",
                    player, asking, club.name, (player.contractMonths / 12).coerceAtLeast(1))
            }
        }.distinctBy { it.player.name }.filterNot { listing -> state.players.any { it.name == listing.player.name } }
    }

    /** Refresh once per career week; old listings expire and the market reflects changed club needs. */
    fun refreshMarket(state: AlphaGameState): AlphaGameState {
        if (state.activeMatch != null) return state
        val fresh = marketListings(state)
        val oldNames = state.transferListings.map { it.player.name }.toSet()
        val newNames = fresh.map { it.player.name }.toSet()
        val news = if (fresh.isEmpty()) "Mercado atualizado: nenhuma oportunidade compatível nesta rodada."
            else "Mercado atualizado: ${fresh.size} atletas disponíveis; ${(newNames - oldNames).size} novas oportunidades."
        return state.copy(
            transferListings = fresh,
            transferMarketInitialized = true,
            managerInbox = (listOf(news) + state.managerInbox).take(30)
        )
    }

    /** Other clubs scout and bid according to squad value, budget, ambition and player form. */
    fun generateBids(state: AlphaGameState): AlphaGameState {
        if (state.activeMatch != null || state.players.isEmpty()) return state
        if (state.incomingBids.isNotEmpty()) return state
        val seed = state.clubName.hashCode() * 37 + state.careerDay * 13 + state.seasonWeek * 97
        val random = Random(seed)
        val candidates = state.players.filter { player ->
            state.loanedPlayers.none { it.player.name == player.name } &&
                player.rating >= 58 && player.contractMonths > 0
        }
        if (candidates.isEmpty()) return state
        val interested = state.rivalClubs.filter { club ->
            club.cash > club.monthlyWages && club.strength + 8 >= (candidates.minOfOrNull { it.rating } ?: 100)
        }
        if (interested.isEmpty() || random.nextDouble() > 0.38) return state
        val player = candidates.filter { it.age <= 31 || it.contractMonths <= 12 }
            .ifEmpty { candidates }.random(random)
        val buyer = interested.filter { it.cash >= player.marketValue * 0.55 }
            .ifEmpty { interested }.random(random)
        val multiplier = when {
            player.rating >= buyer.strength + 7 -> random.nextDouble(1.08, 1.42)
            player.contractMonths <= 8 -> random.nextDouble(0.72, 0.96)
            else -> random.nextDouble(0.88, 1.18)
        }
        val bid = TransferBid(player.name, buyer.name, (player.marketValue * multiplier).toLong().coerceAtLeast(100_000L))
        return state.copy(
            incomingBids = listOf(bid),
            managerInbox = (listOf("${buyer.name} apresentou uma proposta por ${player.name}.") + state.managerInbox).take(30)
        )
    }

    fun makeScoutingOffer(state: AlphaGameState, clubName: String, player: Player, offer: Long): Pair<AlphaGameState, String> {
        if (state.activeMatch != null) return state to "Finalize a partida antes de negociar contratações."
        val club = state.rivalClubs.firstOrNull { it.name == clubName } ?: return state to "Clube não encontrado."
        if (state.players.any { it.name == player.name }) return state to "Este atleta já pertence ao seu elenco."
        val listing = TransferListing(
            "SCOUT-${club.name.hashCode()}-${player.name.hashCode()}",
            player, (player.marketValue * if (player.contractMonths <= 8) 0.88 else 1.18).toLong().coerceAtLeast(100_000L),
            club.name, (player.contractMonths / 12).coerceAtLeast(1)
        )
        val prepared = state.copy(
            transferListings = (state.availableListings() + listing).distinctBy { it.id },
            transferMarketInitialized = true
        )
        return prepared.makeOffer(listing.id, offer)
    }

    fun resolveBid(state: AlphaGameState, index: Int, accept: Boolean): Pair<AlphaGameState, String> {
        if (state.activeMatch != null) return state to "Propostas de transferência ficam disponíveis após a partida."
        val bid = state.incomingBids.getOrNull(index) ?: return state to "Proposta não encontrada."
        if (!accept) return state.copy(incomingBids = state.incomingBids.filterIndexed { i, _ -> i != index },
            transferHistory = state.transferHistory + TransferOffer("BID-$index", bid.playerName, bid.buyingClub, bid.fee, "RECUSADA")) to "Você recusou a proposta por ${bid.playerName}."
        val player = state.players.firstOrNull { it.name == bid.playerName }
            ?: return state.copy(incomingBids = state.incomingBids.filterIndexed { i, _ -> i != index }) to "Proposta expirada: o jogador não está mais no elenco."
        if (state.loanedPlayers.any { it.player.name == player.name }) {
            val revised = state.copy(incomingBids = state.incomingBids.filterIndexed { i, _ -> i != index })
            return revised to "Proposta removida: atleta emprestado não pode ser negociado pelo clube atual."
        }
        if (state.players.size <= 1) return state to "O elenco precisa manter pelo menos um jogador."
        val updated = state.copy(
            players = state.players - player,
            startingLineup = state.startingLineup - player.name,
            monthlyWageBill = (state.monthlyWageBill - player.monthlyWage).coerceAtLeast(0),
            cash = state.cash + bid.fee,
            totalRevenue = state.totalRevenue + bid.fee,
            incomingBids = state.incomingBids.filterNot { it.playerName == player.name },
            transferHistory = state.transferHistory + TransferOffer("BID-$index", player.name, bid.buyingClub, bid.fee, "VENDIDO")
        ).normalizeLineup()
        return updated to "${player.name} vendido ao ${bid.buyingClub} por R$ ${bid.fee}."
    }
}
