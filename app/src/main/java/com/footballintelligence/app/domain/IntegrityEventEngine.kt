package com.footballintelligence.app.domain

import kotlin.random.Random

/** Fictional, abstract integrity events. No real-world bribery methods or instructions. */
object IntegrityEventEngine {
    private val incidents = listOf(
        "Um intermediário procurou um dirigente com uma proposta suspeita para influenciar decisões de bastidores.",
        "A imprensa recebeu documentos sobre possível conflito de interesses envolvendo um agente e um dirigente.",
        "Um árbitro relatou pressão externa antes de uma partida decisiva; ainda não há prova de irregularidade.",
        "Um funcionário recebeu uma abordagem indevida para compartilhar informação interna do clube.",
        "Uma denúncia anônima sugere tentativa de interferência na escala de arbitragem."
    )

    fun generate(state: AlphaGameState): AlphaGameState {
        if (state.pendingIntegrityEvent.isNotBlank()) return state
        val chance = (0.18 + state.externalPressure / 250.0).coerceIn(0.18, 0.62)
        if (Random.nextDouble() > chance) {
            return state.copy(externalPressure = (state.externalPressure + Random.nextInt(-4, 7)).coerceIn(0, 100),
                integrityLog = (listOf("Semana sem ocorrência confirmada nos bastidores.") + state.integrityLog).take(12))
        }
        val incident = incidents.random()
        return state.copy(pendingIntegrityEvent = incident,
            externalPressure = (state.externalPressure + Random.nextInt(3, 12)).coerceIn(0, 100))
    }

    fun resolve(state: AlphaGameState, action: String): Pair<AlphaGameState, String> {
        val event = state.pendingIntegrityEvent
        if (event.isBlank()) return state to "Não há ocorrência pendente."
        val evidence = Random.nextInt(25, 96)
        val result = when (action) {
            "INVESTIGAR" -> {
                if (evidence >= 55) {
                    state.copy(integrityScore = (state.integrityScore + 3).coerceAtMost(100),
                        externalPressure = (state.externalPressure - 12).coerceAtLeast(0),
                        pendingIntegrityEvent = "", integrityLog = (listOf("Investigação interna encontrou elementos consistentes; caso encaminhado à instância competente.") + state.integrityLog).take(12))
                } else {
                    state.copy(externalPressure = (state.externalPressure + 5).coerceAtMost(100),
                        pendingIntegrityEvent = "", integrityLog = (listOf("Investigação inconclusiva: evidências insuficientes para confirmar a denúncia.") + state.integrityLog).take(12))
                }
            }
            "DENUNCIAR" -> {
                if (evidence >= 68) state.copy(integrityScore = (state.integrityScore + 5).coerceAtMost(100),
                    externalPressure = (state.externalPressure - 16).coerceAtLeast(0), pendingIntegrityEvent = "",
                    integrityLog = (listOf("Denúncia formal aceita para apuração; medidas preventivas adotadas.") + state.integrityLog).take(12))
                else state.copy(integrityScore = (state.integrityScore - 4).coerceAtLeast(0),
                    externalPressure = (state.externalPressure + 8).coerceAtMost(100), pendingIntegrityEvent = "",
                    integrityLog = (listOf("Denúncia sem sustentação suficiente gerou desgaste institucional.") + state.integrityLog).take(12))
            }
            else -> state.copy(integrityScore = (state.integrityScore - 3).coerceAtLeast(0),
                externalPressure = (state.externalPressure + 10).coerceAtMost(100), pendingIntegrityEvent = "",
                integrityLog = (listOf("O clube recusou a abordagem, mas não formalizou a ocorrência; a pressão externa aumentou.") + state.integrityLog).take(12))
        }
        return result to (result.integrityLog.firstOrNull() ?: "Ocorrência processada.")
    }
}
