package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.core.*
import io.github.alexanderop.eisen.feature.workout.*
import org.junit.Assert.*
import org.junit.Test

class FinishTest {
    private val model = Model(freshState())

    @Test fun savingCoversAnOpenDiaryUntilTheLifterChoosesWhereToGo() {
        val diary = stepOf().send(Msg.Food.OpenAdd)
        val saved = diary.send(WorkoutEvent.Start).send(WorkoutEvent.TapSet(0, 0))
            .send(WorkoutEvent.RequestFinish).send(WorkoutEvent.Confirm)
        assertNotNull(saved.model.finish)
        assertNotNull(saved.model.food.add)
        val back = saved.send(Msg.Nav.Back)
        assertNull(back.model.finish)
        assertEquals(diary.model.food, back.model.food)
        val done = saved.send(Msg.Nav.SelectTab(Tab.HOME))
        assertNull(done.model.finish)
        assertEquals(Tab.HOME, done.model.nav.tab)
        assertEquals(saved.state.history, done.state.history)
    }

    @Test fun tabataCountsOnlyFinishedWorkAndComparesEquivalentRounds() {
        val plan = ActivityBlock("Boxing", 30).withTabata(boxingTabata)
        val two = plan.copy(minutes = 20, seconds = 1200, metrics = SportMetrics(rounds = 2, intervals = 40))
        val full = plan.copy(metrics = SportMetrics(rounds = 3, intervals = 60))
        fun result(block: ActivityBlock, previous: ActivityBlock = two) = finishHighlight(model,
            VisitRecap("Boxing", block.durationSeconds, blocks = listOf(block), previousBlocks = listOf(previous)))
        assertEquals("3", result(full).value)
        assertEquals("60 intervals · 1 more round than last time", result(full).detail)
        assertEquals("2", result(two).value)
        assertEquals("60 intervals · 30 min", result(full, two.copy(tabata = boxingTabata.copy(work = 15))).detail)
        val partial = plan.copy(minutes = 1, seconds = 42, metrics = SportMetrics(intervals = 1))
        assertEquals("interval", result(partial).unit)
        assertEquals("1", result(partial).value)
        assertEquals(FinishStyle.STANDARD, result(plan).style)
    }

    @Test fun aMissedSetOrAFirstLogIsNotARecordAndMixedUnitsUseThePreviousBest() {
        val lift = ExerciseLog("bench", "Bench", Equipment.BARBELL, 100.0, 5, listOf(5, 5))
        val workout = Workout("new", "A", "Upper", WeightUnit.KG, 1, 2000, listOf(lift))
        val old = workout.copy(id = "prior", unit = WeightUnit.LB, exercises = listOf(lift.copy(weight = 198.4158)))
        fun result(current: Workout, vararg prior: Workout) = finishHighlight(
            model.copy(state = model.state.copy(history = listOf(current) + prior)), strengthRecap(current))
        assertEquals(FinishStyle.STANDARD, result(workout).style)
        assertEquals("Bench × 5 · +10kg vs previous best", result(workout, old).detail)
        assertEquals(FinishStyle.QUIET, result(workout.copy(exercises = listOf(lift.copy(sets = listOf(5, null)))), old).style)
        assertEquals(FinishStyle.STANDARD, result(workout.copy(exercises = listOf(lift.copy(setWeights = listOf(85.0)))), old).style)
    }
}
