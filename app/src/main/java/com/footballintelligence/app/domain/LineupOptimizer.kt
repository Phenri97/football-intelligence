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

    fun bestStartingEleven(state: AlphaGameState, preferredNames: List<String> = emptyList()): List<String> {
        val eligible = state.players.filter {
            it.fitness >= 40 && it.injuryDays <= 0 && it.suspensionMatches <= 0 &&
                (state.activeCompetitionId != BrazilCupCareerEngine.competitionId || it.brazilCupSuspensionMatches <= 0)
        }
        val quality = compareByDescending<Player> {
            it.rating * (0.72 + it.fitness / 360.0) * (0.92 + it.morale / 800.0)
        }
        val selected = preferredNames.distinct().mapNotNull { name ->
            eligible.firstOrNull { it.name == name }
        }.take(11).toMutableList()
        val shape = shapeFor(state.formation)
        if (shape == null) {
            eligible.asSequence().filterNot { it in selected }.sortedWith(quality)
                .take((11 - selected.size).coerceAtLeast(0)).forEach { selected += it }
            return selected.take(11).map { it.name }
        }
        fun select(targetCount: Int, predicate: (Player) -> Boolean) {
            val alreadySelected = selected.count(predicate)
            val missing = (targetCount - alreadySelected).coerceAtLeast(0)
            eligible.asSequence().filter(predicate).filterNot { it in selected }
                .sortedWith(quality).take(missing).forEach { selected += it }
        }
        select(shape.goalkeepers) { PlayerPositionClassifier.group(it.position) == PlayerPositionClassifier.GOALKEEPER }
        select(shape.defenders) { PlayerPositionClassifier.group(it.position) == PlayerPositionClassifier.DEFENDER }
        select(shape.midfielders) { PlayerPositionClassifier.group(it.position) == PlayerPositionClassifier.MIDFIELDER }
        select(shape.forwards) { PlayerPositionClassifier.group(it.position) == PlayerPositionClassifier.ATTACKER }
        eligible.asSequence().filterNot { it in selected }.sortedWith(quality)
            .take((11 - selected.size).coerceAtLeast(0)).forEach { selected += it }
        return selected.take(11).map { it.name }
    }
}
