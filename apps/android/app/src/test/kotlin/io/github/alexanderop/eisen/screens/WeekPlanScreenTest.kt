package io.github.alexanderop.eisen.screens

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WeekPlanScreenTest {
    @get:Rule val app = EisenApp("food")

    @Test fun eightWeeksOfOneRoutineWithAWednesdaySwap() = with(app.screen) {
        tab("Train")
        tap("Plan")
        tap("New plan")
        tap("Strength")
        tap("Fixed length")
        tap("Choose strength workouts")
        tap("Choose Workout A")
        tap("Change Wed, Dec 2")
        tap("Choose Workout B")
        tap("Save my plan")
        has("Workout A · Weekly", "Workout B · Weekly")
        assertEquals(json("\"A\""), saved("plan.0.target.key"))
        assertEquals(json("\"B\""), saved("plan.1.target.key"))
        assertEquals(json("\"A\""), saved("plan.2.target.key"))
        app.restart()
        tap("Week planner")
        tap("Next week")
        tap("Workout B · Weekly")
        has("Through Wed, Jan 20", "Adjust this session")
    }

    @Test fun rotateInSelectionOrderAndPreserveUnrelatedDates() = with(app.screen) {
        tap("Week planner")
        tap("New plan")
        tap("Strength")
        tap("Choose strength workouts")
        tap("Rotate")
        tap("Choose Workout B")
        tap("Choose Workout A")
        tap("Save my plan")
        has("Workout A · Weekly", "Workout B · Weekly")
        assertEquals(json("\"B\""), saved("plan.0.target.key"))
        assertEquals(json("\"A\""), saved("plan.1.target.key"))
        assertEquals(json("\"B\""), saved("plan.2.target.key"))
        tap("Next week")
        has("Workout A · Weekly", "Workout B · Weekly")
    }

    @Test fun movingAndShorteningAMixedActivityKeepsTheOriginalRoutine() = with(app.screen) {
        tap("Quick actions")
        tap("Log activity")
        tap("Running")
        tap("Add activity")
        tap("Cross trainer")
        tap("Save as routine")
        type("Run mix")
        tap("Save routine only")
        tap("Week planner")
        tap("Add", 0)
        tap("Run mix · 60 min")
        tap("Add to plan")
        tap("Wed, Nov 25, Open")
        tap("Move here & adjust")
        tap("20 min")
        tap("Move to Wed, Nov 25")
        tap("Close planner")
        app.restart()
        has("Run mix", "20 min", "Open planned session")
        tap("Open planned session")
        has("Running", "Cross trainer")
        assertEquals(json("30"), saved("activityRoutines.0.blocks.0.minutes"))
    }

    @Test fun buildAOneOffWithoutCreatingARoutine() = with(app.screen) {
        val routines = saved("routines")
        tap("Week planner")
        tap("Build activity session")
        tap("+ Boxing")
        tap("+ Jump rope")
        tap("20 min")
        tap("Add to plan")
        tap("Close planner")
        app.restart()
        has("Mixed session", "20 min", "Open planned session")
        assertEquals(routines, saved("routines"))
    }
}
