package com.footballintelligence.app.domain

import kotlin.random.Random

object ManagerCareerEngine {
    private val clubs = listOf("Atlético do Vale", "União Serrana", "Ferroviário Central", "Real do Norte", "Portuários FC", "Aurora Esporte")

    fun generateOffers(state: AlphaGameState): AlphaGameState {
        if (state.managerDismissed || state.managerOffers.isNotEmpty()) return state
        val chance = (0.12 + state.managerReputation / 250.0 + state.boardConfidence / 500.0).coerceIn(0.12, 0.55)
        if (Random.nextDouble() > chance) return state
        val count = if (state.managerReputation > 70) 2 else 1
        val offers = clubs.shuffled().take(count).map { club ->
            val strength = Random.nextInt(48, 79)
            ManagerJobOffer(club, Random.nextLong(65_000, 260_000), strength, Random.nextInt(6, 25),
                if (strength > 66) "Classificar para competição continental" else "Terminar na primeira metade da tabela")
        }
        return state.copy(managerOffers = offers,
            managerInbox = (listOf("Seu trabalho chamou a atenção de outros clubes. Você recebeu proposta(s) de trabalho.") + state.managerInbox).take(12))
    }

    fun acceptOffer(state: AlphaGameState, index: Int): Pair<AlphaGameState, String> {
        val offer = state.managerOffers.getOrNull(index) ?: return state to "Proposta não encontrada."
        val updated = state.copy(clubName = offer.club, managerSalary = offer.monthlySalary,
            managerContractMonths = offer.contractMonths, managerOffers = emptyList(),
            managerDismissed = false, points = 0, played = 0, wins = 0, draws = 0, losses = 0,
            goalsFor = 0, goalsAgainst = 0, morale = 65, boardConfidence = 72,
            managerInbox = (listOf("Você assumiu o comando do ${offer.club}. Objetivo: ${offer.objective}.") + state.managerInbox).take(12))
        return updated to "Você aceitou o desafio no ${offer.club}."
    }

    fun rejectOffer(state: AlphaGameState, index: Int): Pair<AlphaGameState, String> {
        val offer = state.managerOffers.getOrNull(index) ?: return state to "Proposta não encontrada."
        return state.copy(managerOffers = state.managerOffers.filterIndexed { i, _ -> i != index },
            managerInbox = (listOf("Você recusou a proposta do ${offer.club}.") + state.managerInbox).take(12)) to "Proposta recusada."
    }

    fun boardReview(state: AlphaGameState): Pair<AlphaGameState, String> {
        val poorRun = state.played >= 5 && state.points.toDouble() / state.played < 0.75
        val dismissed = poorRun && state.boardConfidence < 25
        return if (dismissed) state.copy(managerDismissed = true, managerOffers = emptyList(),
            managerInbox = (listOf("A diretoria encerrou seu contrato após a sequência de resultados e a queda de confiança.") + state.managerInbox).take(12),
            cash = state.cash - state.managerSalary * 2) to "Você foi demitido. A diretoria pagou a indenização contratual."
        else state to "A diretoria manteve o treinador, mas seguirá avaliando os resultados."
    }

    fun approachJobMarket(state: AlphaGameState): AlphaGameState {
        if (!state.managerDismissed) return state
        val generated = generateOffers(state.copy(managerDismissed = false, managerOffers = emptyList()))
        return generated.copy(managerDismissed = true)
    }
}
