package io.github.alexanderop.eisen.screens

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.exportJson
import io.github.alexanderop.eisen.app.elm.planningToday
import io.github.alexanderop.eisen.app.runtime.Eisen
import io.github.alexanderop.eisen.app.state.TodayLayout
import io.github.alexanderop.eisen.feature.workout.ActivityBlock
import io.github.alexanderop.eisen.feature.workout.ActivityRoutine
import io.github.alexanderop.eisen.feature.workout.ActivitySession
import io.github.alexanderop.eisen.feature.workout.PlanTarget
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w390dp-h900dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TrainingInsightsScreenTest {
    @get:Rule val app = EisenApp("lifter")

    private fun Screen.send(vararg messages: Msg) {
        runOnUiThread { for (message in messages) Eisen.dispatch(message) }
        waitForIdle()
    }

    /** A selectable option in the sheet. The card behind it can carry the same words. */
    private fun Screen.choose(period: String) {
        onNode(hasContentDescription(period) and isSelectable()).performScrollTo().performClick()
        waitForIdle()
    }

    private fun Screen.row(vararg keys: String) = send(Msg.Home.SetLayout(TodayLayout(listOf(keys.toList()))))

    /** Workout A every Wednesday from November 4, done twice of the three times it was due, and once on October 26. */
    private fun Screen.plan() {
        val today = planningToday(Eisen.model)
        val target = PlanTarget("A", strength = true)
        send(Msg.Planning.Schedule(today - 21, target, 1), Msg.Planning.Schedule(today - 30, target, 0))
    }

    @Test fun planFollowThroughNamesEachVisitAndOpensThePeriodBefore() = with(app.screen) {
        plan()
        row("plan-follow")
        has("2 of 3 completed", "−33 points vs the previous 28 days · 1 of 1", "Last missed · Workout A · Wed, Nov 11")
        tap("Plan follow-through")
        has("67% followed", "Completed · 2", "Missed · 1", "Not due yet · 1", "Visits")
        has("Wed, Nov 11", "Wed, Nov 18")
        choose("Previous 28 days")
        has("100% followed", "Missed · 0", "Mon, Oct 26")
        gone("Wed, Nov 11")
        choose("Last 28 days")
        has("67% followed")
        tap("Close")
        row("plan-follow", "steps")
        has("2 / 3", "Previous 28 days · 1 / 1")
        row("plan-follow", "steps", "sessions")
        has("2 / 3")
        gone("Previous 28 days · 1 / 1")
    }

    @Test fun anUnplannedMonthStillListsWhatWasTrained() = with(app.screen) {
        row("plan-follow")
        tap("Plan follow-through")
        has("No visits due", "Completed · 0", "Extra", "Fri, Nov 20")
    }

    @Test @Config(qualifiers = "w320dp-h710dp-xhdpi", fontScale = 2f)
    fun visitsStayReadableAtLargeText() = with(app.screen) {
        plan()
        row("plan-follow")
        tap("Plan follow-through")
        has("67% followed", "Wed, Nov 11", "Missed")
        choose("Previous 28 days")
        has("Mon, Oct 26", "Completed")
    }

    @Test fun strengthProfileRanksChangesAtEverySize() = with(app.screen) {
        row("strength-profile")
        has(Regex("\\d of \\d lifts up"))
        has("Best estimated max · Last 28 days vs the previous 28", "Bench Press")
        has(Regex(".+ kg → .+ kg"))
        row("strength-profile", "steps")
        has("Est. max vs previous 28 days")
        val pictures = SemanticsMatcher("exercise picture") {
            it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("exercise-picture:") == true
        }
        onAllNodes(pictures, useUnmergedTree = true).assertCountEquals(3)
        row("strength-profile", "steps", "sessions")
        has("Est. max vs previous 28 days")
        onAllNodes(pictures, useUnmergedTree = true).assertCountEquals(1)
        tap("Strength profile")
        has("Strength by movement")
        onAllNodesWithTag("exercise-picture:Bench Press", useUnmergedTree = true).onFirst().assertExists()
        has(Regex("Previous · .+"))
    }

    @Test fun durationShowsWhatIsTypicalAndComparesRoutines() = with(app.screen) {
        row("duration")
        has("Median · Typically 47 min · 8 workouts", "Typically 47 min · 6 workouts", "Your routines have the same median")
        row("duration", "steps")
        has("Median · Typically 47 min · 8 workouts")
        row("duration", "steps", "sessions")
        has("Median · 8 workouts")
        tap("Workout duration")
        has("Typical range", "47 min · 8 workouts", "Compare routines", "Recent results")
    }

    @Test fun lastTrainedPairsTheMapWithDatesAndNamesWhatWasNeverTrained() = with(app.screen) {
        row("last-trained")
        has("30+ days ago", "5 days ago · Fri, Nov 20")
        has(Regex("Never trained · .+"))
        tap("Last trained")
        has("By group", "5 days ago · Fri, Nov 20")
    }

    private fun Screen.mixedDay() {
        val model = Eisen.model
        val workout = model.state.history.maxBy { it.startedAt }
        val cardio = ActivitySession("cardio", workout.startedAt,
            ActivityRoutine("Cardio", listOf(ActivityBlock("Cross trainer", 20))))
        val state = model.state.copy(history = listOf(workout), activitySessions = listOf(cardio), timerSessions = emptyList())
        send(Msg.Data.Import(exportJson(model.copy(state = state))))
        row("active-days")
        has("1 active day", "Strength", "Cross trainer")
    }

    @Test @Config(qualifiers = "w320dp-h710dp-xhdpi", fontScale = 2f)
    fun mixedTrainingCountsOnceAndEachDateRevealsItsSports() = with(app.screen) {
        mixedDay()
        tap("Active days")
        tap("Wed, Nov 25, No sessions")
        has("No sessions logged")
        choose("Fri, Nov 20, Strength, Cross trainer")
        has("47m", "20m", "1h 7m total", "2 sessions")
        gone("No sessions logged")
    }

    @Test fun activeDayOpensExactSessionAndReturnsToTheSelectedDay() = with(app.screen) {
        mixedDay()
        val workout = Eisen.model.state.history.single()
        val source = Eisen.model.state.activitySessions.single()
        val second = source.copy(id = "cardio-second", loggedAt = source.loggedAt + 60_000L,
            routine = ActivityRoutine("Second cardio", listOf(ActivityBlock("Cross trainer", 12))))
        val timer = io.github.alexanderop.eisen.feature.timer.TimerSession(
            "jump", "Rope timer", io.github.alexanderop.eisen.feature.timer.DEFAULT_TIMERS.getValue(
                io.github.alexanderop.eisen.feature.timer.TimerMode.TABATA),
            source.loggedAt, source.loggedAt + 240_000L, 240, 8, true,
            activity = io.github.alexanderop.eisen.feature.timer.Activity.JUMP_ROPE)
        val state = Eisen.model.state.copy(activitySessions = listOf(source, second), timerSessions = listOf(timer))
        send(Msg.Data.Import(exportJson(Eisen.model.copy(state = state))))
        val imported = Eisen.model.state
        row("active-days")
        tap("Active days")
        fun openSession(key: String) {
            onNodeWithTag("calendar-session:$key").performScrollTo().performClick()
            waitForIdle()
        }
        openSession("w:" + workout.id)
        has("Edit " + workout.name, workout.exercises.first().name)
        onNodeWithTag("session-sheet-close").performClick()
        waitForIdle()
        has("Fri, Nov 20", "47m", "20m", "12m", "4m")
        openSession("a:cardio")
        has("Delete Cardio", "Cross trainer · 20 min", "Repeat")
        onNodeWithTag("session-sheet-close").performClick()
        waitForIdle()
        openSession("a:cardio-second")
        has("Delete Second cardio", "Cross trainer · 12 min", "Repeat")
        onNodeWithTag("session-sheet-close").performClick()
        waitForIdle()
        openSession("t:jump")
        has("Delete Rope timer", "What was it?", "Done")
        onNodeWithTag("session-sheet-close").performClick()
        waitForIdle()
        has("Fri, Nov 20", "4 sessions")
        choose("Wed, Nov 25, No sessions")
        has("No sessions logged")
        onAllNodesWithTag("calendar-session:a:cardio").assertCountEquals(0)
        org.junit.Assert.assertEquals(imported.history, Eisen.model.state.history)
        org.junit.Assert.assertEquals(imported.activitySessions, Eisen.model.state.activitySessions)
        org.junit.Assert.assertEquals(imported.timerSessions, Eisen.model.state.timerSessions)
    }

    @Test fun activeDaysKeepTheCountAtBothCompactSizes() = with(app.screen) {
        mixedDay()
        row("active-days", "steps")
        has("1 day")
        row("active-days", "steps", "sessions")
        has("1 day", "Active · 4 weeks")
    }

    @Test fun activeDaysExplainAMissingComparisonAndThenOpenTheEarlierWeeks() = with(app.screen) {
        row("active-days")
        has("Comparison starts Mon, Dec 14")
        tap("Active days")
        has("Your log has to cover both periods first.")
        gone("Previous 4 weeks")
        tap("Close")
        // The same log with two sessions from late September and early October.
        val model = Eisen.model
        val last = model.state.history.maxBy { it.startedAt }
        fun earlier(id: String, days: Long) = last.copy(id = id, startedAt = last.startedAt - days * 86_400_000L,
            finishedAt = last.finishedAt?.minus(days * 86_400_000L))
        val history = (model.state.history + earlier("october", 44) + earlier("september", 51)).sortedByDescending { it.startedAt }
        send(Msg.Data.Import(exportJson(model.copy(state = model.state.copy(history = history)))))
        row("active-days")
        has(Regex("\\+\\d+ days vs the 4 weeks before"))
        tap("Active days")
        choose("Previous 4 weeks")
        has("Mon, Oct 5 – Wed, Oct 28", "Wed, Oct 7")
        choose("Last 4 weeks")
        has("Mon, Nov 2 – Wed, Nov 25", "This week")
    }
}
