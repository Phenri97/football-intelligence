package com.footballintelligence.app.domain

import kotlin.random.Random

object ManagerCareerEngine {
    private val clubs = listOf("Atlético do Vale", "União Serrana", "Ferroviário Central", "Real do Norte", "Portuários FC", "Aurora Esporte")
    fun generateOffers(state: AlphaGameState): AlphaGameState {
        if (state.activeMatch != null) return state
        if (state.managerDismissed || state.managerOffers.isNotEmpty()) return state
        val chance = (0.12 + state.managerReputation / 250.0 + state.boardConfidence / 500.0).coerceIn(0.12, 0.55)
        if (Random.nextDouble() > chance) return state
        val count = if (state.managerReputation > 70) 2 else 1
        val offers = clubs.shuffled().take(count).map { club ->
            val strength = Random.nextInt(48, 79)
            ManagerJobOffer(club, Random.nextLong(65_000, 260_000), strength, Random.nextInt(6, 25),
                if (strength > 66) "Classificar para competição continental" else "Terminar na primeira metade da tabela")
        }
        return state.copy(managerOffers = offers, managerInbox = (listOf("Seu trabalho chamou a atenção de outros clubes. Você recebeu proposta(s) de trabalho.") + state.managerInbox).take(12))
    }
    fun acceptOffer(state: AlphaGameState, index: Int): Pair<AlphaGameState, String> {
        val offer = state.managerOffers.getOrNull(index) ?: return state to "Proposta não encontrada."
        if (state.activeMatch != null) return state to "Finalize a partida atual antes de assumir outro clube."
        // A new job means a new club context: never carry the previous club's squad,
        // fixtures, transfer negotiations or club finances into the new save state.
        val newClub = ClubOption(offer.club, offer.clubStrength, (offer.clubStrength * 180_000L).coerceAtLeast(4_000_000L), 12_000)
        val freshClubState = AlphaGameState.initial().startNewCareer(newClub, state.managerName)
        val updated = freshClubState.copy(
            managerSalary = offer.monthlySalary,
            managerContractMonths = offer.contractMonths,
            managerReputation = state.managerReputation,
            managerOffers = emptyList(),
            managerDismissed = false,
            seasonHistory = state.seasonHistory,
            managerInbox = (listOf("Você assumiu o comando do ${offer.club}. Objetivo: ${offer.objective}.") + state.managerInbox).take(12),
            soundEnabled = state.soundEnabled,
            seasonYear = state.seasonYear,
            careerDay = state.careerDay
        )
        return updated to "Você aceitou o desafio no ${offer.club}. Novo elenco e calendário preparados."
    }
    fun rejectOffer(state: AlphaGameState, index: Int): Pair<AlphaGameState, String> {
        if (state.activeMatch != null) return state to "Propostas de trabalho ficam disponíveis após a partida."
        val offer = state.managerOffers.getOrNull(index) ?: return state to "Proposta não encontrada."
        return state.copy(managerOffers = state.managerOffers.filterIndexed { i, _ -> i != index },
            managerInbox = (listOf("Você recusou a proposta do ${offer.club}.") + state.managerInbox).take(12)) to "Proposta recusada."
    }
    fun renewContract(state: AlphaGameState): Pair<AlphaGameState, String> {
        if (state.activeMatch != null) return state to "A renovação do treinador será tratada após a partida."
        if (state.managerDismissed) return state to "Você precisa assumir um clube antes de renovar."
        if (state.managerContractMonths > 3) return state to "A renovação será negociada nos últimos três meses do contrato."
        if (state.boardConfidence < 35) return state to "A diretoria não autorizou a renovação devido à baixa confiança."
        val raise = when {
            state.managerReputation >= 80 -> 1.15
            state.managerReputation >= 60 -> 1.10
            else -> 1.05
        }
        val revisedSalary = Math.round(state.managerSalary * raise)
        val updated = state.copy(
            managerSalary = revisedSalary,
            managerContractMonths = 24,
            managerInbox = (listOf("Contrato renovado por 24 meses. Novo salário: R$ $revisedSalary/mês.") + state.managerInbox).take(30)
        )
        return updated to "Contrato renovado por 24 meses."
    }

    fun boardReview(state: AlphaGameState): Pair<AlphaGameState, String> {
        if (state.activeMatch != null) return state to "A avaliação da diretoria será retomada após a partida."
        val poorRun = state.played >= 5 && state.points.toDouble() / state.played < 0.75
        val dismissed = poorRun && state.boardConfidence < 25
        return if (dismissed) state.copy(managerDismissed = true, managerOffers = emptyList(),
            managerInbox = (listOf("A diretoria encerrou seu contrato após a sequência de resultados e a queda de confiança.") + state.managerInbox).take(12),
            cash = state.cash - state.managerSalary * 2) to "Você foi demitido. A diretoria pagou a indenização contratual."
        else state to "A diretoria manteve o treinador, mas seguirá avaliando os resultados."
    }
    fun approachJobMarket(state: AlphaGameState): AlphaGameState {
        if (state.activeMatch != null) return state
        if (!state.managerDismissed) return state
        val generated = generateOffers(state.copy(managerDismissed = false, managerOffers = emptyList()))
        return generated.copy(managerDismissed = true)
    }
}
