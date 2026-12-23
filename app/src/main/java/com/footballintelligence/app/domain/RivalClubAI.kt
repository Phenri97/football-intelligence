package com.footballintelligence.app.domain

import kotlin.random.Random

data class RivalClub(
    val name: String,
    val strength: Int,
    val cash: Long,
    val monthlyWages: Long,
    val ambition: Int,
    val morale: Int,
    val style: String,
    val lastDecision: String = "Aguardando próxima rodada"
)

data class RivalRoundResult(val clubs: List<RivalClub>, val news: List<String>)

object RivalClubAI {
    private val clubNames = listOf("Fortaleza EC", "Ceará SC", "Bahia", "Vitória", "CRB", "Náutico", "Criciúma", "Goiás")
    fun initialClubs(): List<RivalClub> = clubNames.mapIndexed { index, name ->
        val strength = 62 + (index * 3 % 17)
        RivalClub(name, strength, 4_000_000L + index * 1_850_000L, 1_100_000L + index * 125_000L,
            48 + index * 5, 62 + index % 4 * 5,
            listOf("Desenvolvimento", "Equilibrado", "Investidor", "Defensivo")[index % 4])
    }

    /** Advances rival club decisions for one career week. Deterministic inputs, bounded random variance. */
    fun advanceWeek(clubs: List<RivalClub>, userCash: Long): RivalRoundResult {
        val news = mutableListOf<String>()
        val updated = clubs.map { club ->
            // A club's own financial/competitive profile drives a repeatable decision.
            // The seed changes when its state changes, but identical saves resolve identically.
            val decisionSeed = club.name.hashCode().toLong() * 31L + club.cash / 1_000L +
                club.strength * 97L + club.morale * 13L + userCash / 10_000L
            val decisionRandom = Random(decisionSeed.toInt())
            val wagePressure = club.monthlyWages * 3 > club.cash
            val invest = !wagePressure && club.ambition >= 72 && club.cash > 8_000_000L
            val develop = !wagePressure && club.style == "Desenvolvimento" &&
                club.ambition >= 55 && club.cash > 2_000_000L && decisionRandom.nextDouble() < 0.58
            val sell = wagePressure || (club.cash < 2_000_000L && club.ambition < 60)
            when {
                sell -> {
                    val fee = (club.strength * 85_000L).coerceAtLeast(500_000L)
                    val next = club.copy(strength = (club.strength - 1).coerceAtLeast(45),
                        cash = club.cash + fee, morale = (club.morale - 2).coerceIn(20, 95),
                        lastDecision = "Negociou um titular para aliviar o caixa")
                    news += "${club.name}: vendeu um jogador para equilibrar as finanças."
                    next
                }
                invest -> {
                    val fee = (club.strength * 95_000L).coerceAtMost(club.cash / 3)
                    val next = club.copy(strength = (club.strength + 1).coerceAtMost(92),
                        cash = club.cash - fee, morale = (club.morale + 2).coerceIn(20, 95),
                        lastDecision = "Investiu em reforço para disputar títulos")
                    news += "${club.name}: investiu em reforço para fortalecer o elenco."
                    next
                }
                develop -> {
                    val developmentCost = 180_000L
                    val next = club.copy(strength = (club.strength + 1).coerceAtMost(88),
                        cash = (club.cash - developmentCost).coerceAtLeast(0),
                        morale = (club.morale + 2).coerceIn(20, 95),
                        lastDecision = "Promoveu uma promessa da base ao elenco principal")
                    news += "${club.name}: integrou um jovem da base e ganhou profundidade no elenco."
                    next
                }
                else -> {
                    val resultMood = decisionRandom.nextInt(-2, 3)
                    club.copy(cash = (club.cash - club.monthlyWages / 4 + 250_000L).coerceAtLeast(0),
                        morale = (club.morale + resultMood).coerceIn(20, 95),
                        lastDecision = if (wagePressure) "Revisando folha salarial" else "Manteve o planejamento")
                }
            }
        }
        return RivalRoundResult(updated, news.ifEmpty { listOf("Mercado sem grandes movimentações nesta rodada.") })
    }

    fun strategicSummary(club: RivalClub): String = when {
        club.cash < club.monthlyWages * 2 -> "Pressão financeira: deve priorizar vendas e redução de custos."
        club.ambition >= 75 && club.strength >= 76 -> "Candidato forte: tende a investir para disputar títulos."
        club.style == "Desenvolvimento" -> "Perfil formador: prioriza jovens e valorização de ativos."
        club.style == "Defensivo" -> "Perfil conservador: protege caixa e evita riscos elevados."
        else -> "Gestão equilibrada: contrata conforme necessidade e capacidade financeira."
    }
}
