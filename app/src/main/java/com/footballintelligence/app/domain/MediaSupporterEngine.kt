package com.footballintelligence.app.domain

import kotlin.random.Random

/** Offline narrative model for press, supporters and board confidence. */
object MediaSupporterEngine {
    private val headlines = listOf(
        "A imprensa questiona o planejamento esportivo e pede explicações sobre os resultados.",
        "Torcedores organizam uma cobrança pública por mais competitividade da equipe.",
        "A diretoria avalia o desempenho recente e espera uma resposta esportiva.",
        "Uma entrevista do treinador gera debate entre comentaristas e torcedores.",
        "A relação entre elenco e torcida recebe atenção após a última rodada."
    )

    fun generate(state: AlphaGameState): AlphaGameState {
        if (state.pendingMediaEvent.isNotBlank()) return state
        val poorRun = state.played >= 3 && state.points.toDouble() / state.played < 1.0
        val probability = (0.25 + state.pressAttention / 250.0 + if (poorRun) 0.22 else 0.0).coerceIn(0.25, 0.82)
        val nextAttention = (state.pressAttention + Random.nextInt(-8, 10) + if (poorRun) 6 else 0).coerceIn(0, 100)
        if (Random.nextDouble() > probability) {
            return state.copy(pressAttention = nextAttention,
                mediaLog = (listOf("Semana sem crise pública relevante.") + state.mediaLog).take(12))
        }
        return state.copy(pendingMediaEvent = headlines.random(), pressAttention = nextAttention)
    }

    fun respond(state: AlphaGameState, response: String): Pair<AlphaGameState, String> {
        if (state.pendingMediaEvent.isBlank()) return state to "Não há pauta pendente."
        val goodForm = state.played > 0 && state.points.toDouble() / state.played >= 1.6
        val updated = when (response) {
            "TRANSPARÊNCIA" -> state.copy(
                mediaReputation = (state.mediaReputation + 7).coerceAtMost(100),
                supporterMood = (state.supporterMood + if (goodForm) 3 else 1).coerceAtMost(100),
                boardConfidence = (state.boardConfidence + 2).coerceAtMost(100),
                pressAttention = (state.pressAttention - 5).coerceAtLeast(0),
                pendingMediaEvent = "",
                mediaLog = (listOf("O clube respondeu com transparência e reconheceu os pontos a melhorar.") + state.mediaLog).take(12))
            "COBRAR ELENCO" -> state.copy(
                mediaReputation = (state.mediaReputation - 2).coerceAtLeast(0),
                supporterMood = (state.supporterMood + if (goodForm) 1 else -3).coerceIn(0, 100),
                boardConfidence = (state.boardConfidence + if (goodForm) 2 else -4).coerceIn(0, 100),
                pressAttention = (state.pressAttention + 7).coerceAtMost(100),
                pendingMediaEvent = "",
                mediaLog = (listOf("A comissão técnica cobrou publicamente o elenco; a reação foi dividida.") + state.mediaLog).take(12))
            else -> state.copy(
                mediaReputation = (state.mediaReputation - 4).coerceAtLeast(0),
                supporterMood = (state.supporterMood - 2).coerceAtLeast(0),
                boardConfidence = (state.boardConfidence - 1).coerceAtLeast(0),
                pressAttention = (state.pressAttention + 10).coerceAtMost(100),
                pendingMediaEvent = "",
                mediaLog = (listOf("A resposta evasiva aumentou as especulações e a atenção da imprensa.") + state.mediaLog).take(12))
        }
        return updated to (updated.mediaLog.firstOrNull() ?: "Resposta registrada.")
    }
}
