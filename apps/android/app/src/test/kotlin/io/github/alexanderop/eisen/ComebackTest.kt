package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.*
import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.workout.*
import org.junit.Assert.*
import org.junit.Test

class ComebackTest {
    private val day = 86_400_000L
    private val old = started().workout.copy(id = "previous", finishedAt = 60_000L,
        exercises = started().workout.exercises.map { it.copy(sets = it.sets.map { 5 }) })
    private val state = freshState().copy(history = listOf(old))
    private val now = old.finishedAt!! + 14 * day
    private fun begin() = stepOf(state).send(Msg.Workout(WorkoutEvent.Start), now = now, id = "return")

    @Test fun thresholdsAndRecentTraining() {
        assertEquals(listOf(null, 5, 5, 10, 10, 15, 15, 25), listOf(6L, 7L, 13L, 14L, 27L, 28L, 55L, 56L).map(::comebackReduction))
        val workout = begin().workout
        assertNull(comebackOffer(freshState(), workout))
        assertEquals(ComebackOffer(14, 10, true), comebackOffer(state, workout))
        val bike = ActivitySession("bike", now - day, ActivityRoutine("Bike", listOf(ActivityBlock("Bike", 20))))
        assertEquals(10, comebackOffer(state.copy(activitySessions = listOf(bike)), workout)?.percent)
        val strength = bike.copy(id = "strength", routine = ActivityRoutine("Strength", listOf(ActivityBlock("Strength", 20))))
        assertNull(comebackOffer(state.copy(activitySessions = listOf(strength)), workout))
    }

    @Test fun thePreviewNeverChangesHistoryOrWorkingWeightsAndIsOnlyAppliedOnce() {
        val fresh = begin()
        val accept = Msg.WorkoutScreen.Comeback("return", 10, true)
        val changed = fresh.send(accept, now = now)
        assertEquals(fresh.state.history, changed.state.history)
        assertEquals(fresh.state.progress, changed.state.progress)
        assertEquals(fresh.state.routines, changed.state.routines)
        assertEquals(10, changed.workout.comebackPercent)
        assertEquals(72.5, changed.workout.exercises.first().weight, 0.0)
        assertEquals(3, changed.workout.exercises.first().sets.size)
        assertEquals(0.0, changed.workout.exercises.last().weight, 0.0)
        assertNull(comebackOffer(changed.state, changed.workout))
        assertEquals(changed.state, changed.send(accept, now = now).state)
        assertEquals(changed.state, decodeState(encodeState(changed.state)))
        val declined = fresh.send(Msg.WorkoutScreen.Comeback("return", null, false), now = now)
        assertEquals(0, declined.workout.comebackPercent)
        assertEquals(fresh.workout.exercises, declined.workout.exercises)
        assertNull(comebackOffer(declined.state, declined.workout))
        assertEquals(fresh.state, fresh.send(accept.copy(workoutId = "old"), now = now).state)
        assertEquals(fresh.state, fresh.send(accept.copy(percent = 99), now = now).state)
    }

    @Test fun roundingCannotIncreaseWeightAndExistingLightPlansRemainIntact() {
        val before = begin().workout.exercises.first()
        val light = before.copy(light = true)
        assertEquals(light, light.forComeback(25, true, WeightUnit.KG, 20.0))
        val timed = before.copy(timed = true)
        assertEquals(timed, timed.forComeback(25, true, WeightUnit.KG, 20.0))
        val small = before.copy(equipment = Equipment.BARBELL, weight = 20.0)
        assertEquals(20.0, small.forComeback(25, true, WeightUnit.KG, 20.0).weight, 0.0)
        val bodyweight = before.copy(equipment = Equipment.BODYWEIGHT, weight = 0.0)
        assertEquals(0.0, bodyweight.forComeback(30, true, WeightUnit.LB, 45.0).weight, 0.0)
        assertEquals(5, before.forComeback(10, false, WeightUnit.KG, 20.0).sets.size)
    }

    @Test fun finishedReturnUsesTheActualPerformanceWithoutAFalseFailureOrAutomaticJump() {
        val log = begin().workout.exercises.first().forComeback(10, true, WeightUnit.KG, 20.0)
        val entry = state.progress.getValue(log.id).copy(fails = 2)
        val workout = begin().workout.copy(exercises = listOf(log.copy(sets = listOf(5, 5, 5), rir = listOf(3, 3, 3))))
        val result = applyProgression(mapOf(log.id to entry), workout, 20.0)
        assertEquals(PlanReason.COMEBACK, result.changes.single().reason)
        assertTrue(result.progress.getValue(log.id).weight in log.weight..entry.weight)
        assertEquals(0, result.progress.getValue(log.id).fails)
        val missed = workout.copy(exercises = listOf(workout.exercises.first().copy(sets = listOf(5, 2, null))))
        val repeat = applyProgression(mapOf(log.id to entry), missed, 20.0)
        assertEquals(log.weight, repeat.progress.getValue(log.id).weight, 0.0)
        assertEquals(0, repeat.progress.getValue(log.id).fails)
    }
}
