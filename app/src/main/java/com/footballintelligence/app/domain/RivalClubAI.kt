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
    val lastDecision: String = "Aguardando próxima rodada",
    /** Real imported v26 squad when available; empty keeps the procedural offline fallback. */
    val roster: List<Player> = emptyList()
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
    /** A compact, stable scouting report for every rival club. */
    fun roster(club: RivalClub): List<Player> {
        if (club.roster.isNotEmpty()) return club.roster
        val positions = listOf("GOL","LD","ZAG","ZAG","LE","VOL","VOL","MC","MC","MEI","PE","PD","ATA","ATA","ZAG","MC","ATA","GOL")
        val firstNames = listOf("Arthur","Bernardo","Caio","Daniel","Eduardo","Felipe","Gabriel","Heitor","Igor","João","Lucas","Mateus","Nicolas","Rafael","Samuel","Thiago","Vitor","Yuri")
        val surnames = listOf("Almeida","Barbosa","Cardoso","Costa","Dias","Fernandes","Gomes","Lima","Mendes","Nascimento","Oliveira","Pereira","Ramos","Rocha","Santos","Silva","Souza","Teixeira")
        val random = Random(club.name.hashCode() * 31 + club.strength * 17)
        return positions.mapIndexed { index, position ->
            val rating = (club.strength + random.nextInt(-9, 10) + if (index < 11) 2 else -2).coerceIn(40, 91)
            val age = random.nextInt(18, 35)
            val first = firstNames[(index + club.name.length + random.nextInt(firstNames.size)) % firstNames.size]
            val last = surnames[(index * 3 + club.name.hashCode().and(0x7fffffff) % surnames.size) % surnames.size]
            Player("$first $last", position, rating, age,
                potential = (rating + random.nextInt(2, 16)).coerceAtMost(93),
                marketValue = (rating.toLong() * rating * 2_100L).coerceAtLeast(150_000L),
                monthlyWage = (rating * 1_550L).coerceAtLeast(10_000L),
                contractMonths = random.nextInt(4, 49), morale = club.morale)
        }.distinctBy { it.name }
    }

}
