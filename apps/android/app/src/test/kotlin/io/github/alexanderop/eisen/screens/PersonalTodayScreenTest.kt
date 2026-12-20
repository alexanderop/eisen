package io.github.alexanderop.eisen.screens

import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PersonalTodayScreenTest {
    @get:Rule val app = EisenApp("food")

    @Test fun timedPlanAndWeighInSurviveRestart() = with(app.screen) {
        tap("Weigh in")
        tap("Save 80 kg")
        has("Weighed in today")
        tap("Quick actions")
        tap("Plan a session")
        tap("Cardio + boxing · 60 min")
        tap("Save as routine")
        type("Evening cardio")
        tap("Save routine only")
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
        tap("08:00")
        tap("Save time")
        has("Ready to train?", "Start session")
        tap("Start session")
        has("Cross trainer", "Activity 1 of 2")
    }

    @Test fun pausedBoxingCanAddRopeFromTodayWithoutLosingASecond() = with(app.screen) {
        tap("Quick actions")
        tap("Plan a session")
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
        tap("Back")
        tap("Resume workout")
        has("Bench Press", "SET 1 OF 5")
    }

    @Test fun personalPreferencesAreOptionalAndPersisted() = with(app.screen) {
        tap("Settings")
        tap("Personalise Today")
        tap("First name (optional)")
        type("Alex")
        tap("Morning weigh-in")
        tap("Save preferences")
        app.restart()
        has("Morning, Alex.", "Start workout")
        gone("Weigh in")
    }
}
