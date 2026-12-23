package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.*
import io.github.alexanderop.eisen.core.*
import io.github.alexanderop.eisen.feature.workout.*
import org.junit.Assert.*
import org.junit.Test

class LiftPlanningTest {
    private val kg = WeightUnit.KG
    private val bench = ExerciseProgress(80.0, 0, 2.5)
    private fun configured(plan: ExerciseProgress) = stepOf().send(Msg.Settings.LiftPlan("A", "bench", plan))
    private fun Step.finishBench(vararg reps: Int): Step {
        val logged = reps.foldIndexed(this) { index, step, count -> step.send(WorkoutEvent.LogReps(1, index, count)) }
        return logged.send(WorkoutEvent.FinishReviewed)
    }

    @Test fun anInterruptionPreservesTheCountAndARealMissOffersAReversibleReset() {
        val initial = freshState(kg)
        val state = initial.copy(progress = initial.progress + ("bench" to bench.copy(fails = 2)))
        val partial = started(state).finishBench(5, 5)
        assertEquals(2, partial.state.progress.getValue("bench").fails)
        val finished = started(state).finishBench(5, 5, 5, 5, 4)
        val change = finished.model.lastChanges.orEmpty().single()
        assertEquals(72.5, change.offer)
        assertEquals(80.0, change.to, 0.0)
        val taken = finished.send(Msg.Settings.NextLoad("w1", "bench", change.offer))
        assertEquals(bench.copy(weight = 72.5), taken.state.progress["bench"])
        assertTrue(taken.state.history.first().exercises[1].resetAccepted)
        val undone = taken.send(Msg.Settings.NextLoad("w1", "bench", null))
        assertEquals(finished.state, undone.state)
    }

    @Test fun aRangeSurvivesSavingAndUsesBothBounds() {
        val state = configured(bench.copy(rules = LiftRules(mode = LiftMode.RANGE))).state
        val restored = requireNotNull(decodeState(StateJson.encodeToString(AppState.serializer(), state)))
        fun result(last: Int) = started(restored).finishBench(12, 12, 12, 12, last).state.planFor("A", "bench")
        assertEquals(1, result(7).fails)
        assertEquals(0, result(8).fails)
        assertEquals(80.0, result(11).weight, 0.0)
        assertEquals(82.5, result(12).weight, 0.0)
    }

    @Test fun lighterSessionReducesSetsOnceAndLeavesTheNormalPlanAlone() {
        val state = configured(bench.copy(lightNext = true)).state
        val running = started(state)
        assertEquals(3, running.workout.exercises[1].sets.size)
        assertEquals(72.5, running.workout.exercises[1].weight, 0.0)
        assertEquals(bench, running.finishBench(5, 5, 5).state.planFor("A", "bench"))
    }

    @Test fun manualAndApprovalAndDelayedIncreasesAreSeparate() {
        fun done(rules: LiftRules) = started(configured(bench.copy(rules = rules)).state).finishBench(5, 5, 5, 5, 5)
        assertEquals(80.0, done(LiftRules(mode = LiftMode.MANUAL)).state.planFor("A", "bench").weight, 0.0)
        assertEquals(82.5, done(LiftRules(confirm = true)).model.lastChanges.orEmpty().single().offer)
        val first = done(LiftRules(successes = 2))
        val next = started(first.state.copy(nextRoutineId = "A")).finishBench(5, 5, 5, 5, 5)
        assertEquals(82.5, next.state.planFor("A", "bench").weight, 0.0)
    }

    @Test fun highRatingsAreNeverCopiedIntoTheDecisiveSet() {
        val step = started().send(WorkoutEvent.LogReps(1, 3, 5)).send(WorkoutEvent.RateSet(1, 3, 4))
        val last = step.send(WorkoutEvent.LogReps(1, 4, 5))
        assertNull(rirOf(last.workout.exercises[1], 4))
    }

    @Test fun aLighterRoutineIsShownInTheWidgetAndConsumedOnlyOnce() {
        val planned = stepOf().send(Msg.Settings.LightRoutine("A", true))
        val preview = widgetContent(planned.state).rows[1]
        assertEquals(3, preview.sets)
        assertEquals("72.5kg", preview.load)
        val done = started(planned.state).finishBench(5, 5, 5)
        assertFalse(done.state.routines.first().lightNext)
        assertEquals(bench, done.state.progress["bench"])
    }

    @Test fun twoRepSchemesDoNotMoveEachOthersWorkingWeight() {
        val fresh = freshState(kg)
        val other = Routine("other", "Hypertrophy", listOf(Slot("bench", 3, 10)))
        val finished = started(fresh.copy(routines = fresh.routines + other)).finishBench(5, 5, 5, 5, 5)
        assertEquals(82.5, finished.state.planFor("A", "bench").weight, 0.0)
        assertEquals(80.0, finished.state.planFor("other", "bench").weight, 0.0)
    }
}
