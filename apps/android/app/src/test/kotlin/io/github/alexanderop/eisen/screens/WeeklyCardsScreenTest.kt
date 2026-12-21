package io.github.alexanderop.eisen.screens

import androidx.compose.ui.test.*
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.runtime.Eisen
import io.github.alexanderop.eisen.app.state.TodayLayout
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Wednesday morning. The lifter trained on Monday, Wednesday and Friday last week and not yet this week. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w390dp-h900dp-xhdpi")
class WeeklyCardsScreenTest {
    @get:Rule val app = EisenApp("lifter")

    private val change = "−15,063 kg vs Mon–Wed last week"

    private fun Screen.row(vararg keys: String) {
        runOnUiThread { Eisen.dispatch(Msg.Home.SetLayout(TodayLayout(listOf(keys.toList())))) }
        waitForIdle()
    }

    private fun Screen.pickWeek(day: String) {
        onNode(hasText(day) and isSelectable()).performScrollTo().performClick()
        waitForIdle()
    }

    private fun Screen.toggle(label: String) {
        onNode(hasText(label) and hasClickAction() and hasStateDescription("Collapsed")).performScrollTo().performClick()
        waitForIdle()
    }

    private fun Screen.split(label: String) {
        onNode(hasText(label) and isSelectable()).performScrollTo().performClick()
        waitForIdle()
    }

    @Test fun everySizeKeepsTheResultAndItsPeriod() = with(app.screen) {
        row("volume")
        has("0", "−15,063 kg", "This week vs Mon–Wed last week")
        row("volume", "time")
        has("0 kg", change, "This week")
        row("volume", "time", "sessions")
        has("0 kg", "This week")
        gone(change)
        tap("Volume lifted")
        has("This week so far", change, "15,063 kg then · The same weekdays are compared.")
        tap(Regex("Show all [0-9]+ changes"))
        has("Show fewer changes")
        tap("Show fewer changes")
        gone("Show fewer changes")
    }

    @Test fun aWeekOpensItsLiftsSetsAndSessionsAndReturnsToTheCard() = with(app.screen) {
        row("volume")
        tap("Volume lifted")
        pickWeek("Nov 16")
        has("Week of Nov 16", "23,375", "+2,437 kg vs the week of Nov 9", "What changed", "+3,625 kg")
        toggle("Hack Squat")
        has("Mon, Nov 16 · Workout B", "130 kg × 5, 5, 5, 5, 5")
        split("Sessions")
        onAllNodes(hasText("Workout A") and hasStateDescription("Collapsed")).onFirst().performScrollTo().performClick()
        waitForIdle()
        has("Bench Press", "90 kg × 5, 5, 5, 5, 5", "Lift records")
        tap("Close")
        tap("Volume lifted")
        has("This week so far")
    }

    @Test fun setsBreakDownByMuscleThenExercise() = with(app.screen) {
        row("weekly-sets")
        tap("Weekly sets")
        pickWeek("Nov 16")
        toggle("Legs")
        has("Hack Squat")
        split("Exercises")
        toggle("Bench Press")
        has("Wed, Nov 18 · Workout A")
    }

    @Test fun pastStreaksShowTheBestOne() = with(app.screen) {
        row("streak")
        tap("Week streak")
        has("Your streaks", "Oct 26 – now", "Current · Best")
    }

    @Test fun theWeeklyGoalCountsDoneAndRemainingSessions() = with(app.screen) {
        row("sessions")
        has("0 of 3 sessions done", "3 sessions to go · This week")
        tap("Weekly goal")
        pickWeek("Nov 9")
        has(Regex("Goal reached.*"))
        has("What counted")
    }

    @Test @Fixture("food") fun firstUseSaysWhatUnlocksTheCard() = with(app.screen) {
        val prompt = "Log a set in a workout to see the weight you lift each week."
        row("volume")
        has(prompt)
        tap("Volume lifted")
        has("Nothing logged yet", prompt)
        tap("Close")
        row("volume", "running", "sessions")
        has("Log a set", "Log a run", "0 / 3")
    }

    @Config(fontScale = 2f, qualifiers = "w320dp-h740dp-xhdpi")
    @Test fun largestTextStillReachesTheContributors() = with(app.screen) {
        row("volume")
        has("−15,063 kg", "This week vs Mon–Wed last week")
        tap("Volume lifted")
        pickWeek("Nov 16")
        toggle("Hack Squat")
        has("130 kg × 5, 5, 5, 5, 5")
    }
}
