package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.Cmd
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.wellnessWidgetContent
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.food.FoodGoal
import io.github.alexanderop.eisen.feature.food.GoalDirection
import io.github.alexanderop.eisen.feature.food.WeightEntry
import io.github.alexanderop.eisen.feature.food.WeightGoal
import io.github.alexanderop.eisen.feature.food.WeightTarget
import io.github.alexanderop.eisen.feature.food.quickEntry
import io.github.alexanderop.eisen.feature.workout.WorkoutCalories
import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class WellnessWidgetsTest {
    private val now = Instant.parse("2026-12-25T10:00:00Z").toEpochMilli()
    private val fresh = freshState(WeightUnit.KG)
    private fun entry(day: String, kcal: Int, protein: Int = 0) = quickEntry(kcal, protein, "Meal", day, now, day)
    private fun snapshot(model: Model) = wellnessWidgetContent(model)

    @Test fun noMeasuredWeightOrConfiguredNutritionGoalsAreNotZeroGoals() {
        val widget = snapshot(Model(fresh, now = now))
        assertEquals(0, widget.nutrition.kcal)
        assertNull(widget.nutrition.kcalGoal)
        assertNull(widget.nutrition.proteinGoal)
        assertNull(widget.body.trendKg)
        assertNull(widget.body.weekChangeKg)
        assertNull(widget.body.goalKg)
        assertNull(widget.week.calorieDays)
        assertTrue(widget.body.line.isEmpty())
        assertEquals(listOf(4), widget.week.days.indices.filter { widget.week.days[it].today })
    }

    @Test fun dailyTotalsIncludeTheWorkoutBonusAndOnlyTodaysLog() {
        val state = fresh.copy(
            foodGoal = FoodGoal(kcal = 2000, protein = 170),
            foodLog = listOf(entry("2026-12-24", 1900, 170), entry("2026-12-25", 650, 50)),
            history = listOf(started().workout.copy(startedAt = now - 60_000, finishedAt = now, calories = WorkoutCalories("2026-12-25", 250, true))),
        )
        val widget = snapshot(Model(state, now = now))
        assertEquals(650, widget.nutrition.kcal)
        assertEquals(2250, widget.nutrition.kcalGoal)
        assertEquals(50, widget.nutrition.protein)
        assertEquals(170, widget.nutrition.proteinGoal)
    }

    @Test fun weeklyCalorieDaysCountLoggedDaysOnPlanNeverEmptyOrFutureDays() {
        val state = fresh.copy(foodGoal = FoodGoal(kcal = 2000), weightGoal = WeightGoal(direction = GoalDirection.LOSE),
            foodLog = listOf(entry("2026-12-20", 2000), entry("2026-12-21", 1900), entry("2026-12-22", 2200),
                entry("2026-12-23", 100), entry("2026-12-25", 1950), entry("2026-12-26", 2000)))
        val widget = snapshot(Model(state, now = now))
        assertEquals(2, widget.week.calorieDays)
        val newWeek = Model(state, now = Instant.parse("2026-12-28T10:00:00Z").toEpochMilli())
        assertEquals(0, snapshot(newWeek).week.calorieDays)
    }

    @Test fun weightWidgetUsesTheSavedTargetAndTheMeasuredTrend() {
        val state = fresh.copy(
            weights = listOf(WeightEntry("2026-12-17", 114.0, now - 8 * 86400000L), WeightEntry("2026-12-25", 113.0, now)),
            weightGoal = WeightGoal(target = WeightTarget(100.0, "2027-01-25", "2026-12-17", from = 114.0)),
        )
        val body = snapshot(Model(state, now = now)).body
        assertTrue((body.trendKg ?: 0.0) in 113.0..<114.0)
        assertTrue((body.weekChangeKg ?: 0.0) < 0)
        assertEquals(100.0, body.goalKg)
        assertEquals(31L, body.goalDays)
        assertNotNull(body.percent)
        val later = snapshot(Model(state, now = now + 8 * 86400000L)).body
        assertNull(later.weekChangeKg)
        // The line starts at the first weigh-in and stops at the last one instead of running on flat.
        assertEquals(9, body.line.size)
        assertEquals(body.trendKg, body.line.last())
        assertEquals(17, later.line.size)
        assertEquals(List(8) { null }, later.line.takeLast(8))
    }

    @Test fun foregroundAfterMidnightRefreshesEvenWithoutEditingTheLog() {
        val state = fresh.copy(foodGoal = FoodGoal(kcal = 2000), foodLog = listOf(entry("2026-12-25", 1800)))
        val step = Step(Model(state, now = now))
        val next = step.send(Msg.App.Foreground(false), now = now + 86400000L)
        val redraw = next.cmds.filterIsInstance<Cmd.RefreshHomeSurfaces>().single()
        assertEquals(0, redraw.wellness.nutrition.kcal)
        assertEquals(state.foodLog, next.state.foodLog)
    }
}
