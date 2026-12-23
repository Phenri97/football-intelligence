package com.footballintelligence.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrainingEngineTest {
    private fun state() = AlphaGameState.initial().startNewCareer(CareerSeasonEngine.clubs.first(), "Treinador")

    @Test
    fun recoveryPlanImprovesFitnessMoreThanIntensivePlan() {
        val base = state().copy(trainingFocus = "Recuperação")
        val player = base.players.first().copy(fitness = 80, injuryDays = 0, rating = 60, potential = 60)
        val prepared = base.copy(players = listOf(player) + base.players.drop(1))
        val light = TrainingEngine.applyWeekly(prepared.copy(trainingIntensity = "Leve")).players.first()
        val intense = TrainingEngine.applyWeekly(prepared.copy(trainingIntensity = "Intenso")).players.first()

        assertEquals(86, light.fitness)
        assertEquals(79, intense.fitness)
    }

    @Test
    fun injuredPlayersDoNotReceiveTrainingFatigueOrDevelopment() {
        val base = state().copy(trainingFocus = "Técnico", trainingIntensity = "Intenso")
        val player = base.players.first().copy(fitness = 80, injuryDays = 7, rating = 60, potential = 80)
        val updated = TrainingEngine.applyWeekly(base.copy(players = listOf(player) + base.players.drop(1)))
        val revised = updated.players.first()

        assertEquals(80, revised.fitness)
        assertEquals(60, revised.rating)
    }

    @Test
    fun weeklyDevelopmentNeverExceedsPlayerPotential() {
        var current = state().copy(trainingFocus = "Juventude", trainingIntensity = "Intenso", trainingCenterLevel = 5)
        val player = current.players.first().copy(age = 19, rating = 74, potential = 75, contractMonths = 120)
        current = current.copy(players = listOf(player) + current.players.drop(1))
        repeat(100) { week ->
            current = TrainingEngine.applyWeekly(current.copy(careerDay = (week + 1) * 7))
        }
        val revised = current.players.first()
        assertTrue(revised.rating >= 74)
        assertTrue(revised.rating <= 75)
        assertTrue(current.managerInbox.any { it.contains("Treino semanal") })
    }

    @Test
    fun weeklyTrainingIsDeterministicForTheSameCareerDay() {
        val base = state().copy(trainingFocus = "Técnico", trainingIntensity = "Normal", careerDay = 42)
        assertEquals(TrainingEngine.applyWeekly(base), TrainingEngine.applyWeekly(base))
    }

    @Test
    fun careerWeekAdvancementAppliesTheSelectedTrainingPlan() {
        val base = state().copy(trainingFocus = "Recuperação", trainingIntensity = "Leve")
        val player = base.players.first().copy(fitness = 70, injuryDays = 0, rating = 60, potential = 60)
        val prepared = base.copy(players = listOf(player) + base.players.drop(1))
        val updated = CareerWeekEngine.advance(prepared, 1)
        assertEquals(84, updated.players.first().fitness)
        assertEquals(8, updated.careerDay)
    }

    @Test
    fun academyLevelAndYouthFocusDevelopProspectsWithoutExceedingPotential() {
        var current = state().copy(
            academyLevel = 10, trainingCenterLevel = 10,
            trainingFocus = "Juventude", trainingIntensity = "Intenso"
        )
        val prospect = Player("Prospecto Treino", "ATA", 70, 17, 71, generated = true, monthlyWage = 0L, contractMonths = 0)
        current = current.copy(youth = listOf(prospect))
        repeat(100) { week ->
            current = TrainingEngine.applyWeekly(current.copy(careerDay = (week + 1) * 7))
        }
        val revised = current.youth.single()
        assertTrue(revised.rating >= 70)
        assertTrue(revised.rating <= 71)
        assertTrue(current.managerInbox.any { it.contains("Treino semanal") })
    }
}
