package io.github.alexanderop.eisen.screens

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextReplacement
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PersonalTodayScreenTest {
    @get:Rule val app = EisenApp("food")

    @Test fun oneWeeklySummaryKeepsPlanningAndHistoryReachable() = with(app.screen) {
        has("3 workouts left this week", "Weekly goals")
        gone("THIS WEEK · MON–SUN", "Plan a workout")
        tap("Week planner")
        has("Plan today")
        tap("Close planner")
        tap("0 of 3 workouts this week. Opens Progress.")
        has("Training log")
    }

    @Config(fontScale = 1.3f, qualifiers = "w360dp-h800dp-xhdpi")
    @Test fun twelveHourShortcutsKeepThePeriodAndThePlanIsStillADraft() = with(app.screen) {
        android.provider.Settings.System.putString(activity.contentResolver, android.provider.Settings.System.TIME_12_24, "12")
        tap("Week planner")
        tap("Plan today")
        tap("Workout B · Strength")
        tap("Set a time")
        tap(Regex("7:00.*PM"))
        check(persistedState().plan.isEmpty())
        tap("Add to plan")
        tap("Close planner")
        app.restart()
        check(persistedState().plan.single().minute == 19 * 60)
    }

    @Test fun timedPlanAndWeighInSurviveRestart() = with(app.screen) {
        tap("Weigh in")
        tap("Save 80 kg")
        has("Weighed in today")
        tab("Train")
        tap("Combine")
        tap("Cardio + boxing · 60 min")
        tap("Save as routine")
        type("Evening cardio")
        tap("Save routine only")
        tab("Today")
        tap("Week planner")
        tap("Plan today")
        tap("Evening cardio · 60 min")
        tap("Set a time")
        tap("Cancel")
        has("Set a time")
        tap("Set a time")
        tap("Set time")
        tap("Add to plan")
        tap("Close planner")
        app.restart()
        has("Good morning.", "Your session is at 18:00.", "Weighed in today", "View plan")
        tap("Change time")
        if ("Keyboard" in texts()) tap("Keyboard")
        onAllNodes(hasSetTextAction())[1].performTextReplacement("17")
        tap("Set time")
        app.restart()
        has("Your session is at 18:17.")
        tap("Change time")
        tap("Cancel")
        has("Your session is at 18:17.")
        tap("Change time")
        tap("Any time")
        app.restart()
        tap("Set a time")
        tap("08:00")
        gone("Save time", "Set time")
        has("Ready to train?", "Start session")
        tap("Start session")
        has("Cross trainer", "Activity 1 of 2")
    }

    @Test fun pausedBoxingCanAddRopeFromTodayWithoutLosingASecond() = with(app.screen) {
        tab("Train")
        tap("Combine")
        tap("Cardio + boxing · 60 min")
        tap("Start session")
        later(2)
        tap("Next activity")
        later(13)
        tap("Pause")
        tap("Return to Today")
        has("Paused", "Boxing", "Round 1 of 3 · Interval 1 of 20", "Resume session")
        tap("Add activity")
        tap("Queue next")
        later(35)
        has("Up next · Jump rope · 4 min", "Paused")
        tap("Resume session")
        has("Work", "Activity 2 of 3")
        later(19)
        has("Rest")
        tap("Return to Today")
        has("Return to session", "Rest")
        tap("Return to session")
        tap("Next activity")
        later(6)
        tap("Review session")
        tap("Save session")
        has("Workout saved", "Done")
        tap("Done")
        has("Nice work.", "View session recap")
        tap("View session recap")
        tap("Details")
        has("Cross trainer", "Boxing", "Jump rope")
    }

    @Test fun aRestDayShowsFoodAndTheNextVisit() = with(app.screen) {
        tap("Week planner")
        tap("Add", 0)
        tap("Workout B · Strength")
        tap("Add to plan")
        tap("Close planner")
        has("Today is open", "Plan or move a workout", "Start workout")
        tap("Plan or move a workout")
        tap("Plan today")
        tap("Make it a rest day")
        tap("Close planner")
        has("Rest day.", "Protein today", "Workout B", "Tomorrow · Strength")
        tap("Log food")
        has("Search foods")
    }

    @Test fun resumeKeepsTheExerciseChosenBeforeLoggingASet() = with(app.screen) {
        tap("Start workout")
        tap("All exercises")
        tap("Bench Press")
        tap("Hide workout")
        tap("Resume workout")
        has("Bench Press", "SET 1 OF 5")
    }

    @Test fun personalPreferencesAreOptionalAndPersisted() = with(app.screen) {
        tap("Settings")
        tap("Today")
        tap("First name (optional)")
        type("Alex")
        tap("Morning weigh-in")
        // No save button: leaving the page is enough, and the row leads to the same card editor as the pencil.
        has("Today layout")
        back()
        has("Search settings")
        app.restart()
        has("Morning, Alex.", "Start workout")
        gone("Weigh in")
        tap("Settings")
        tap("Today")
        has("Alex")
    }
}
