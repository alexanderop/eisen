package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.*
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.food.*
import io.github.alexanderop.eisen.feature.workout.*
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class WorkoutBonusTest {
    private val now = Instant.parse("2026-11-25T18:00:00Z").toEpochMilli()
    private val day = "2026-11-25"
    private val tomorrow = "2026-11-26"
    private val base = FoodGoal(2300, 160, 240, 70)
    private val session = ActivitySession("id", now, ActivityRoutine("Cross trainer", listOf(ActivityBlock("Cross trainer", 60))))
    private val state = freshState(WeightUnit.KG).copy(
        foodGoal = base, weightGoal = WeightGoal(GoalDirection.LOSE, 0.5),
        activitySessions = listOf(session),
        history = listOf(started().workout.copy(id = "id", startedAt = now - 60_000, finishedAt = now)),
        foodLog = listOf(FoodEntry("meal", name = "Meal", kcal = 1800, day = day, at = now)),
    )
    private val cardio = CalorieSession.Activity("id")
    private val lift = CalorieSession.Lift("id")
    private fun step(state: AppState = this.state) = Step(Model(state, now = now, zone = ZoneOffset.UTC))
    private fun Step.log(ref: CalorieSession, kcal: Int?, add: Boolean = true) =
        send(Msg.Activities.SetCalories(ref, kcal, add), now)

    @Test fun bonusesStackAndEditsReplaceOnlyTheirOwnContribution() {
        val first = step().log(cardio, 900)
        assertEquals("1,400 kcal left", kcalHeadline(foodToday(first.model)))
        assertEquals(base.copy(kcal = 3200), foodToday(first.model).goal)
        assertEquals(3200, progressCards(first.model).byKey["energy"]?.goal)
        assertEquals(base, first.state.foodGoal)
        assertEquals(state.foodLog, first.state.foodLog)
        assertEquals(state.goalMarks, first.state.goalMarks)
        val both = first.log(lift, 300)
        assertEquals(3500, goalOfDay(both.state, day).first)
        assertEquals(2300, goalOfDay(both.state, tomorrow).first)
        assertEquals(3100, calorieLog(both.model, cardio)?.preview(500, true))
        assertEquals(2600, calorieLog(both.model, cardio)?.preview(900, false))
        val edited = both.log(cardio, 500)
        assertEquals(3100, foodToday(edited.model).goal.kcal)
        val only = edited.log(cardio, 500, false)
        assertEquals(500, only.state.activitySessions.single().calories?.kcal)
        assertEquals(listOf(lift), bonusLogs(only.model, day).map { it.session })
        val deleted = only.send(Msg.History.Delete("id", offerUndo = true), now)
        assertEquals(base, foodToday(deleted.model).goal)
        assertEquals(2600, foodToday(deleted.send(Msg.History.UndoDelete, now).model).goal.kcal)
        assertEquals(2800, foodToday(edited.log(lift, null).model).goal.kcal)
        assertEquals(2600, foodToday(edited.send(Msg.Activities.Delete("id"), now).model).goal.kcal)
    }

    @Test fun previousDayCountsForTheWeekAndStreakAndSurvivesBackup() {
        val eaten = state.copy(foodLog = listOf(state.foodLog.single().copy(kcal = 3200)))
        val next = Model(eaten, now = now + 86_400_000, zone = ZoneOffset.UTC)
        assertEquals(1, weekPlan(next)?.offDays)
        val saved = Step(next).send(Msg.Activities.SetCalories(cardio, 900, true), next.now)
        val json = backupJson(saved.state)
        assertFalse(json.contains("workoutBonuses"))
        val restored = next.copy(state = (loadState(json) as Loaded.Ok).state)
        assertEquals(3200, foodDay(restored, day).goal.kcal)
        assertEquals(base, foodToday(restored).goal)
        assertEquals(Streak(1, false, 1), foodStreak(restored))
        assertEquals(0, weekPlan(restored)?.offDays)
        assertEquals(3200, foodWeek(restored)?.days?.first { it.day == day }?.goal)
        assertTrue(onPlan(restored.state, day, 3200))
        assertEquals(2300, weekPlan(restored)?.goal)
    }

    @Test fun absentGoalsStaleTapsAndInvalidCaloriesCannotCreateABonus() {
        val none = step(state.copy(foodGoal = FoodGoal())).log(lift, 300)
        assertNull(foodToday(none.model).goal.kcal)
        assertEquals(WorkoutCalories(day, 300, false), none.state.history.single().calories)
        for (invalid in listOf(0, -1, MAX_ACTIVE_KCAL + 1, Int.MAX_VALUE)) {
            assertSame(state, step().log(cardio, invalid).state)
        }
        assertSame(state, step().log(CalorieSession.Lift("missing"), 500).state)
        val bad = state.copy(activitySessions = listOf(session.copy(calories = WorkoutCalories(day, Int.MAX_VALUE, true))))
        assertNull(decodeState(encodeState(bad))?.activitySessions?.single()?.calories)
        assertEquals(MAX_ACTIVE_KCAL, foodToday(step().log(cardio, MAX_ACTIVE_KCAL).model).bonus)
    }
}
