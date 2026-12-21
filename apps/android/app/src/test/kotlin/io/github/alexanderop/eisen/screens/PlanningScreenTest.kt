package io.github.alexanderop.eisen.screens

import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlanningScreenTest {
    @get:Rule val app = EisenApp("food")

    @Test fun `move a weekly slot, replace this occurrence, skip and restore without changing the series`() = with(app.screen) {
        tap("Week planner")
        tap("Plan today")
        tap("Workout B · Strength")
        tap("Weekly")
        tap("Add to plan")
        tap("Workout B · Weekly")
        tap("Move workout")
        tap("Move to Thu, Nov 26")
        tap("Workout B · Weekly")
        tap("Change workout")
        tap("Use Workout A · Strength")
        tap("Workout A · Weekly")
        tap("Skip this visit")
        tap("Workout A · Skipped")
        tap("Restore visit")
        tap("Workout A · Weekly")
        tap("Move workout")
        tap("Move to Wed, Nov 25")
        tap("Next week")
        has("Workout B · Weekly")
        tap("Close planner")
        app.restart()
        tap("Start planned workout")
        has("Workout A", "Finish")
    }

    @Test fun `save a routine without logging and complete it with a short live session from the planner`() = with(app.screen) {
        tap("Quick actions")
        tap("Log activity")
        tap("Running")
        tap("Add activity")
        tap("Cross trainer")
        tap("Save as routine")
        type("Run mix")
        tap("Save routine only")
        has("0 of 3 workouts this week. Opens Progress.")
        tap("Week planner")
        tap("Plan today")
        tap("Run mix · 60 min")
        tap("Every 2 weeks")
        tap("Add to plan")
        tap("Close planner")
        tap("Open planned session")
        tap("Start training")
        has("Activity 1 of 2")
        tap("Skip activity")
        later(10)
        tap("Review session")
        tap("Save session")
        app.restart()
        has("1 of 3 workouts this week. Opens Progress.")
        gone("Open planned session")
        tap("Week planner")
        has("Run mix · Done")
        tap("Next week")
        absentFromList("Run mix · Every 2 weeks")
        tap("Next week")
        has("Run mix · Every 2 weeks")
    }

    @Test fun `set workout, activity, sport and nutrition goals on Today and keep them across restart`() = with(app.screen) {
        tap("Weekly goals")
        tap("Increase Workouts")
        tap("Increase Active days")
        tap("Increase Protein days")
        tap("Increase Cardio minutes")
        tap("Add sport goal")
        tap("Boxing")
        tap("Increase Sessions per week")
        tap("Save weekly goals")
        app.restart()
        has("0 of 4 workouts this week. Opens Progress.", "Active days", "Protein goal met", "Boxing", "0 / 2 sessions", "0 / 5 min")
    }
}
