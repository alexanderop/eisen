package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.*
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.workout.*
import org.junit.Assert.*
import org.junit.Test

class LiftAdjustmentTest {
    private val initial = freshState()
    private val a: Routine = initial.routines.first()
    private val moveFirst: LiftEdit = LiftEdit("bench", Adjustment.FIRST, a.withoutLoads().slots)
    private val swap = moveFirst.copy(kind = Adjustment.REPLACE, replacement = "dumbbellBench", weight = 17.5, unit = WeightUnit.KG)
    private val range = moveFirst.copy(kind = Adjustment.RANGE)
    private fun apply(edit: LiftEdit, once: Boolean = true) = stepOf(initial).send(Msg.Routines.Adjust(a, edit, once))

    @Test fun oneStartSurvivesRestartAndLeavesTheOriginalSlotAndOtherRoutineAlone() {
        for (edit in listOf(moveFirst, swap, range)) {
            val queued = apply(edit)
            val state = requireNotNull(decodeState(StateJson.encodeToString(AppState.serializer(), queued.state)))
            assertEquals(initial.routines, state.routines)
            assertEquals(initial, queued.send(Msg.Routines.UndoAdjustment("A", edit)).state)
            val other = started(state.copy(nextRoutineId = "B"))
            assertEquals(edit, other.state.nextEdits["A"])
            val run = started(state)
            val logs = run.workout.exercises
            assertEquals(widgetContent(state).rows.first().name, logs.first().name)
            when (edit.kind) {
                Adjustment.FIRST -> assertEquals("bench", logs.first().id)
                Adjustment.RANGE -> assertEquals(4, logs[1].repFloor)
                Adjustment.REPLACE -> {
                    assertEquals("dumbbellBench", logs[1].id)
                    assertEquals(17.5, logs[1].weight, 0.0)
                    assertEquals(5, logs[1].sets.size)
                }
            }
            assertTrue(run.state.nextEdits.isEmpty())
            val next = run.send(WorkoutEvent.LogReps(1, 0, 5)).send(WorkoutEvent.FinishReviewed)
            val restored = started(next.state.copy(nextRoutineId = "A"))
            assertEquals("bench", restored.workout.exercises[1].id)
            assertNull(restored.workout.exercises[1].repFloor)
        }
    }

    @Test fun lastingEditsReachFutureWorkoutsAndUndoDoesNotClobberManualChanges() {
        for (edit in listOf(moveFirst, swap, range)) {
            val changed = apply(edit, false)
            assertEquals(initial, changed.send(Msg.Routines.UndoAdjustment("A", edit)).state)
            assertEquals(initial.history, changed.state.history)
            assertEquals(initial.routines.last(), changed.state.routines.last())
            val saved = requireNotNull(decodeState(StateJson.encodeToString(AppState.serializer(), changed.state)))
            val run = started(saved)
            assertEquals(changed.state.routines.first().slots.map { it.exerciseId }, run.workout.exercises.map { it.id })
            if (edit == range) assertEquals(4, run.workout.exercises[1].repFloor)
            val manual = changed.send(Msg.Routines.MoveSlot("A", 0, 2))
            assertIgnored(manual, Msg.Routines.UndoAdjustment("A", edit))
            assertIgnored(manual, Msg.Routines.Adjust(a, edit, true))
        }
        assertIgnored(started(), Msg.Routines.Adjust(a, moveFirst, false))
        assertIgnored(stepOf(), Msg.Routines.Adjust(a, swap.copy(replacement = "row"), false))
        assertIgnored(stepOf(), Msg.Routines.Adjust(a, swap.copy(weight = -1.0), true))
        assertTrue(apply(moveFirst).send(Msg.Routines.MoveSlot("A", 0, 2)).state.nextEdits.isEmpty())
    }

    @Test fun tryingAnotherExerciseDoesNotMoveItsSharedWorkingWeight() {
        val shared = ExerciseProgress(28.0, 1, 2.0)
        val state = initial.copy(progress = initial.progress + ("dumbbellBench" to shared))
        val queued = stepOf(state).send(Msg.Routines.Adjust(a, swap, true))
        val run = started(queued.state).send(WorkoutEvent.SetWeight(1, 20.0))
        val done = (0..4).fold(run) { step, index -> step.send(WorkoutEvent.LogReps(1, index, 5)) }
            .send(WorkoutEvent.FinishReviewed)
        assertEquals(shared, done.state.progress["dumbbellBench"])
        assertEquals(20.0, done.state.history.first().exercises[1].weight, 0.0)
        assertEquals(state.routines, done.state.routines)
    }

    @Test fun compareOnlyCurrentLiftsAndRankUnbrokenRunsByRelativeGain() {
        val history = (0..3).map { day ->
            val w = started().workout
            w.copy(startedAt = day.toLong(), exercises = w.exercises.take(3).mapIndexed { i, log ->
                log.copy(weight = listOf(100.0, 80.0, 50.0)[i] + 2.5 * day, sets = List(5) { 5 })
            })
        }
        val routine = a.copy(slots = a.slots.drop(1))
        val ranked = liftReviews(listOf(routine), history, WeightUnit.KG, 4, 4)
        assertEquals(listOf("row", "bench"), ranked.map { it.id })
        assertEquals("15", ranked.first().percent)
        assertTrue(liftReviews(listOf(routine), history, WeightUnit.KG, 29L * 86_400_000, 8).isEmpty())
    }

    private fun review(vararg logs: ExerciseLog): LiftReview {
        val history = logs.mapIndexed { i, log -> started().workout.copy(startedAt = i.toLong(), exercises = listOf(log)) }
        return liftReviews(initial.routines, history, WeightUnit.KG, 100, 4).single()
    }

    @Test fun missingRatingsAndLightDaysAreNotFailuresAndABreakthroughClearsThePrompt() {
        val success = started().workout.exercises[1].copy(sets = List(5) { 5 })
        val missed = success.copy(sets = listOf(5, 5, 5, 5, 4))
        val light = missed.copy(light = true, weight = 70.0)
        val open = missed.copy(sets = listOf(5, 5, 5, 4, null))
        assertEquals(Trend.EARLY, review(missed, light, missed, open).trend)
        val stalled = review(success, missed.copy(resetAccepted = true), light, missed, missed)
        assertEquals(Trend.REVIEW, stalled.trend)
        assertEquals(1, stalled.resets)
        assertEquals(3, stalled.misses)
        assertEquals(Trend.REPS, review(missed, missed, missed, success).trend)
        assertEquals(Trend.UP, review(success, success.copy(weight = 82.5), success.copy(weight = 85.0), success.copy(weight = 87.5)).trend)
        assertEquals(Trend.OTHER, review(success, light, success.copy(weight = 82.5), success.copy(weight = 85.0), success.copy(weight = 87.5)).trend)
    }
}
