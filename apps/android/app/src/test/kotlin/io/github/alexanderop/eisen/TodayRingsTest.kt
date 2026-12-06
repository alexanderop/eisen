package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.Env
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.todayRings
import io.github.alexanderop.eisen.app.elm.trainingDays
import io.github.alexanderop.eisen.app.elm.update
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.core.WeightUnit
import org.junit.Assert.assertEquals
import org.junit.Test

/** The week strip and the calorie ring of Today: the week's workouts and today's calories, left, over or only eaten. */
class TodayRingsTest {
    private fun Step.food(msg: Msg) = update(msg, model, Env(LATER) { "q" }).let { (next, cmds) -> Step(next, cmds) }
    private val fresh = Step(Model(freshState(WeightUnit.KG).copy(foodGoal = io.github.alexanderop.eisen.feature.food.FoodGoal()), now = LATER))

    @Test fun `without a goal the calorie ring tells what was eaten and stays empty`() {
        val rings = todayRings(fresh.food(Msg.Food.Open).food(Msg.Food.OpenQuick).food(Msg.Food.SaveQuick(850, 0, "")).model)
        assertEquals("0 / 3", rings.week.value)
        assertEquals(0f, rings.week.fraction)
        assertEquals(listOf("850", "kcal eaten"), listOf(rings.kcal.value, rings.kcal.label))
        assertEquals(0f, rings.kcal.fraction)
    }

    @Test fun `with a goal it counts down what is left, and over it how far over`() {
        val goal = fresh.food(Msg.Food.Open).food(Msg.Food.OpenGoal).food(Msg.Food.SaveGoal(2400, 160, 289, 67))
        val under = todayRings(goal.food(Msg.Food.OpenQuick).food(Msg.Food.SaveQuick(1240, 0, "")).model).kcal
        assertEquals(listOf("1,160", "kcal left"), listOf(under.value, under.label))
        assertEquals(1240 / 2400f, under.fraction)
        assertEquals(false, under.over)
        val over = todayRings(goal.food(Msg.Food.OpenQuick).food(Msg.Food.SaveQuick(2520, 0, "")).model).kcal
        assertEquals(listOf("120", "kcal over"), listOf(over.value, over.label))
        assertEquals(true, over.over)
    }

    private val berlin = java.time.ZoneId.of("Europe/Berlin")
    /** Wednesday, 25 November 2026, 10:00 in Berlin. */
    private val wednesday = java.time.ZonedDateTime.of(2026, 11, 25, 10, 0, 0, 0, berlin).toInstant().toEpochMilli()
    private fun at(day: Int, hour: Int) = java.time.ZonedDateTime.of(2026, 11, day, hour, 0, 0, 0, berlin).toInstant().toEpochMilli()
    private fun trained(vararg starts: Long): Model {
        val workout = io.github.alexanderop.eisen.feature.workout.Workout(id = "w", routineId = "A", name = "Workout A", unit = WeightUnit.KG, startedAt = 0, finishedAt = 1, exercises = emptyList())
        val history = starts.mapIndexed { index, start -> workout.copy(id = "w$index", startedAt = start, finishedAt = start + 1) }
        return Model(freshState(WeightUnit.KG).copy(history = history), now = wednesday, zone = berlin)
    }

    @Test fun `the strip shows the seven days up to today and fills the ones trained on`() {
        val days = trainingDays(trained(at(23, 18), at(20, 7), at(20, 19)))
        assertEquals("TFSSMTW", days.joinToString("") { it.letter })
        assertEquals(listOf(false, true, false, false, true, false, false), days.map { it.trained })
        assertEquals(listOf(false, false, false, false, false, false, true), days.map { it.today })
    }

    @Test fun `before the first workout no day is filled`() {
        assertEquals(0, trainingDays(trained()).count { it.trained })
    }

    @Test fun `a workout the count still counts fills a day, one it no longer counts does not`() {
        // The Wednesday before, a day the strip no longer shows, but less than 7 × 24 hours ago: counted, so the oldest day is filled.
        val counted = trained(at(18, 23))
        assertEquals("1 / 3", todayRings(counted).week.value)
        assertEquals(listOf(true, false, false, false, false, false, false), trainingDays(counted).map { it.trained })
        val past = trained(at(18, 9))
        assertEquals("0 / 3", todayRings(past).week.value)
        assertEquals(0, trainingDays(past).count { it.trained })
    }
}
