package com.footballintelligence.app.domain

data class FormationShape(
    val goalkeepers: Int,
    val defenders: Int,
    val midfielders: Int,
    val forwards: Int
)

object LineupOptimizer {
    fun shapeFor(formation: String): FormationShape? {
        val lines = formation.split("-").mapNotNull { it.toIntOrNull() }
        if (lines.size < 3 || lines.any { it <= 0 }) return null
        return FormationShape(
            goalkeepers = 1,
            defenders = lines.first(),
            midfielders = lines.drop(1).dropLast(1).sum(),
            forwards = lines.last()
        )
    }

    fun bestStartingEleven(state: AlphaGameState): List<String> {
        val eligible = state.players.filter {
            it.fitness >= 40 && it.injuryDays <= 0 && it.suspensionMatches <= 0
        }
        val quality = compareByDescending<Player> {
            it.rating * (0.72 + it.fitness / 360.0) * (0.92 + it.morale / 800.0)
        }
        val shape = shapeFor(state.formation) ?: return eligible.sortedWith(quality).take(11).map { it.name }
        val selected = mutableListOf<Player>()
        fun select(count: Int, predicate: (Player) -> Boolean) {
            eligible.asSequence().filter(predicate).filterNot { it in selected }
                .sortedWith(quality).take(count).forEach { selected += it }
        }
        select(shape.goalkeepers) { it.position == "GOL" }
        select(shape.defenders) { it.position in listOf("ZAG", "LE", "LD") }
        select(shape.midfielders) { it.position in listOf("VOL", "MC", "MEI") }
        select(shape.forwards) { it.position in listOf("PE", "PD", "ATA") }
        eligible.asSequence().filterNot { it in selected }.sortedWith(quality)
            .take((11 - selected.size).coerceAtLeast(0)).forEach { selected += it }
        return selected.take(11).map { it.name }
    }
}
