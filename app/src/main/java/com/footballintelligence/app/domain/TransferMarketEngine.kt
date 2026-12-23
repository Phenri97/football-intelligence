package com.footballintelligence.app.domain

import kotlin.random.Random

object TransferMarketEngine {
    private val bidders = listOf("Atlético do Vale", "União Serrana", "Ferroviário Central", "Real do Norte", "Portuários FC")
    fun generateBids(state: AlphaGameState): AlphaGameState {
        if (state.activeMatch != null) return state
        if (state.incomingBids.isNotEmpty() || state.players.isEmpty()) return state
        if (Random.nextDouble() > 0.22) return state
        val loanedNames = state.loanedPlayers.map { it.player.name }.toSet()
        val candidates = state.players.filter { it.name !in loanedNames && it.rating >= 60 && it.age <= 30 }
        if (candidates.isEmpty()) return state
        val count = Random.nextInt(1, minOf(3, candidates.size) + 1)
        val bids = candidates.shuffled().take(count).map { player ->
            val base = player.marketValue.coerceAtLeast(150_000)
            TransferBid(player.name, bidders.random(), (base * Random.nextDouble(0.82, 1.28)).toLong())
        }
        return state.copy(
            incomingBids = bids,
            managerInbox = (listOf("Chegaram ${bids.size} proposta(s) de transferência. Avalie valores e impacto esportivo.") + state.managerInbox).take(30)
        )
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
