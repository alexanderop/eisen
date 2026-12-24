package io.github.alexanderop.eisen.screens

import androidx.compose.ui.test.onNodeWithTag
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
        tap("Plan week")
        tap("New plan")
        tap("Later week")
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
        has("Nov 30 – Dec 6, 2026")
        tap("Workout B · Weekly")
        has("Through Wed, Jan 20", "Adjust this session")
    }

    @Test fun rotateInSelectionOrderAndPreserveUnrelatedDates() = with(app.screen) {
        tap("Week planner")
        tap("New plan")
        tap("Later week")
        tap("Strength")
        tap("Ongoing")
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
        tap("Plan today")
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

    @Test fun exerciseSearchKeepsThePictureWhenAddedAndBackDiscardsTheDraft() = with(app.screen) {
        val before = persistedState().plan
        tap("Week planner")
        tap("Plan today")
        tap("Build strength workout")
        tap("Find an exercise")
        type("Bench")
        onNodeWithTag("exercise-picture:Bench Press", useUnmergedTree = true).assertExists()
        tap("Bench Press")
        has("Sets")
        onNodeWithTag("exercise-picture:Bench Press", useUnmergedTree = true).assertExists()
        back()
        assertEquals(before, persistedState().plan)
    }

    @Test fun buildAOneOffWithoutCreatingARoutine() = with(app.screen) {
        val routines = saved("routines")
        tap("Week planner")
        tap("Plan today")
        tap("Build activity session")
        tap("+ Boxing")
        tap("+ Jump rope")
        tap("Remove Boxing")
        has("Boxing removed")
        tap("Undo")
        tap("Reorder activities")
        tap("Move down", 0)
        tap("Done reordering")
        tap("20 min")
        tap("Add to plan")
        tap("Close planner")
        app.restart()
        has("Mixed session", "20 min", "Open planned session")
        assertEquals(routines, saved("routines"))
        assertEquals(json("\"Jump rope\""), saved("plan.0.target.activity.blocks.0.sport"))
    }

    @Test fun saveTheSuggestedWeekWithoutCommittingToNextWeek() = with(app.screen) {
        tap("Week planner")
        has("Suggested week")
        tap("Save this week")
        has("Plan saved")
        check(persistedState().plan.size == 3)
        check(persistedState().plan.all { it.everyWeeks == 0 })
        tap("Undo")
        check(persistedState().plan.isEmpty())
        has("Suggested week")
    }

    @Config(fontScale = 1.3f, qualifiers = "w360dp-h800dp-xhdpi")
    @Test fun cardioAlongsideLegsCanWaitUntilWednesday() = with(app.screen) {
        tap("Week planner")
        tap("Plan today")
        tap("Workout B · Strength")
        tap("Add to plan")
        tap("Plan today")
        tap("Cardio · Choose on the day")
        tap("Cross trainer")
        tap("Boxing")
        tap("30 min")
        tap("Weekly")
        tap("Add to plan")
        tap("Close planner")
        app.restart()
        has("Start planned workout", "Choose activity")
        tap("Choose activity")
        tap("Cancel")
        check(persistedState().plan.last().changes.isEmpty())
        tap("Choose activity")
        tap("Boxing")
        has("Open planned session", "Start planned workout")
        app.restart()
        tap("Week planner")
        has("Boxing · Weekly", "Workout B · Once")
        tap("Next week")
        tap("Cardio · Weekly")
        tap("Choose activity")
        tap("Cross trainer")
        has("Cross trainer · Weekly")
        tap("Undo")
        has("Cardio · Weekly")
        tap("This week")
        has("Boxing · Weekly")
    }

    @Test fun anOpenCardioDraftCanBecomeASpecificSession() = with(app.screen) {
        tap("Week planner")
        tap("Start blank")
        tap("Plan today")
        tap("Cardio · Choose on the day")
        tap("Running")
        tap("20 min")
        tap("Increase cardio minutes")
        activityRule.scenario.recreate()
        has("Running scheduled", "21 min")
        tap("Add to plan")
        tap("Close planner")
        tap("Open planned session")
        has("Running", "21 min")
    }

    @Test fun moveASuggestionBeforeMakingItWeekly() = with(app.screen) {
        tap("Week planner")
        tap("Move", 0)
        tap("Move to Thu, Nov 26")
        tap("Customize days and repeat")
        tap("Ongoing")
        tap("Preview my week")
        tap("Save my plan")
        val plan = persistedState().plan
        check(plan.size == 3 && plan.all { it.everyWeeks == 1 })
        check(java.time.LocalDate.ofEpochDay(plan.first().firstDay).dayOfWeek == java.time.DayOfWeek.THURSDAY)
    }
}
