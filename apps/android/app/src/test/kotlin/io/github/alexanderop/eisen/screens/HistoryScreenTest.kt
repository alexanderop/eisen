package io.github.alexanderop.eisen.screens

import android.content.Intent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.robolectric.Shadows.shadowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * `features/history-and-data.md` on the `lifter` fixture: the log, Progress and the backup's entry points in Settings.
 * The file pickers of a backup and an update over old data stay with the journey.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HistoryScreenTest {
    @get:Rule val app = EisenApp("lifter")
    private val screen get() = app.screen

    @Test fun menuSwipeAndTimerRecoverOriginalOrder() = with(screen) {
        tab("Progress")
        tap("History")
        val before = persistedState()
        tap("Workout B")
        tap("More options for Workout B")
        tap("Delete")
        has("Workout deleted")
        gone("More options for Workout B")
        tap("Undo")
        assertEquals(before.history, persistedState().history)
        fun swipeCard(name: String) {
            find(name)
            onAllNodes(SemanticsMatcher("Delete $name") { node ->
                node.config.getOrNull(SemanticsActions.CustomActions)?.any { it.label == "Delete $name" } == true
            }).onFirst().performTouchInput { swipeLeft() }
            waitForIdle()
        }
        swipeCard("Workout B")
        tap("Undo")
        assertEquals(before.history, persistedState().history)
        tap("Cindy")
        tap("Delete Cindy")
        gone("Done")
        tap("Undo")
        assertEquals(before.timerSessions, persistedState().timerSessions)
        swipeCard("Cindy")
        later(9)
        gone("Undo")
        app.restart()
        assertEquals(before.timerSessions.drop(1), persistedState().timerSessions)
    }

    @Test fun `Overview opens the same week across sports and lets me inspect a day`() = with(screen) {
        tab("Progress")
        has("Overview", "Activities", "WEEKLY GOAL", "No sessions yet")
        tap("Previous week")
        has("WEEK IN REVIEW", "Highlights", "Hack Squat", "Cindy")
        tap("Hack Squat")
        has("Recent results", "140 kg")
        tap("Close")
        tap("Activities")
        has("Time by sport", "Sessions")
        tap("History")
        tap("Strength", 1)
        gone("Cindy")
        tap("All")
        has("Cindy")
        tap("Overview")
        tap("Plan and attendance")
        has("Each workout, timer or activity counts once, even with multiple sports.")
        tap("Sun, Nov 22")
        tap("Cindy", 1)
        has("All sessions that day")
        tap("Close")
        tap("Choose week")
        tap("This week")
        has("WEEKLY GOAL", "No sessions yet")
    }

    @Test fun `the log lists the sessions and workouts, newest first`() {
        screen.tab("Progress")
        screen.tap("History")
        screen.has("History", "Last week", "Sun, Nov 22", "Cindy", "14 rounds · 20:00", "AMRAP", "Stopped early", "Workout B", "4 lifts · 47 min", "4 records", "Nov 9 – 15")
        // The sets wait behind a tap, so the log stays a list of sessions.
        screen.gone("Sets: 5, 5, 5, 5, 5")
        assertEquals(json("""["Cindy", 14, 1200]"""), json(listOf("name", "rounds", "seconds").map { saved("timerSessions.0.$it") }.toString()))
        assertEquals(json("""["AMRAP", false]"""), json(listOf("name", "completed").map { saved("timerSessions.1.$it") }.toString()))
        assertEquals(12, saved("history").let { it as kotlinx.serialization.json.JsonArray }.size)
        assertEquals(json("\"Workout B\""), saved("history.0.name"))
    }

    @Test fun `a row opens the whole session, and a correction returns to it`() = with(screen) {
        tab("Progress")
        tap("History")
        tap("Workout B")
        has("Fri, Nov 20 · 47 min", "Hack Squat", "140kg", "Sets: 5, 5, 5, 5, 5", "Log calories burned", "Share Workout B")
        tap("Edit Workout B")
        tap("Hack Squat set 1: 5 reps")
        tap("Cancel")
        gone("Save changes", "Sets: 4, 5, 5, 5, 5")
        tap("Edit Workout B")
        tap("Hack Squat set 1: 5 reps")
        tap("Save changes")
        has("Sets: 4, 5, 5, 5, 5")
        assertEquals(json("4"), saved("history.0.exercises.0.sets.0"))
        tap("Close")
        gone("Sets: 4, 5, 5, 5, 5")
        // A WOD is what it was: its sheet does not ask.
        tap("Cindy")
        has("Sun, Nov 22 · 14 rounds · 20:00", "Delete Cindy", "Done")
        gone("What was it?")
        tap("Done")
        gone("Delete Cindy")
        has("Workout B")
    }

    @Test fun `Progress shows the training calendar and the charts`() {
        screen.tab("Progress")
        screen.tap("Summary")
        screen.gone("Last 7 days", "Last 12 weeks", "Training time", "Consistency")
        screen.tap("Month")
        screen.has("Consistency", "November 2026", "Training log", "Training time", "Active weeks")
        screen.has(Regex(".*: Fran, 7:42"), Regex(".*: Boxing, 23:00"), Regex(".*: Workout A, 47 min"))
    }

    @Test fun `Strength shows the bench press change and opens its set history`() = with(screen) {
        tab("Progress")
        has("History", "Strength", "Body", "Medals")
        tap("Strength")
        has("Bench Press", "80 kg → 90 kg", "+10 kg", "All lifts")
        tap("Bench Press")
        has("Bench Press over time", "Best ever", "5 5 5 5 5", "Workouts", "6", "Working weight")
        tap("Close")
        tap("12 months")
        has("80 kg → 90 kg")
        tap("History")
        has("Training log", "Summary", "Cindy")
    }

    @Test fun `a weight to lift by a day in an exercise, its progress, across a restart, and removed`() = with(screen) {
        tab("Progress")
        tap("Strength")
        tap("Bench Press")
        has("Goal", "Pick a weight and a day to lift it by, and follow how far you are.")
        tap("Set a goal")
        // The sheet starts at the working weight, twelve weeks out. The best completed bench press is 90 kg.
        has("Bench Press goal", "Weight to lift", "goal weight 92.5 kg", "Lift it by", "Wed, Feb 17, 2027", "Save goal")
        has("Your best with every rep done is 90 kg. That takes +0.2 kg a week.")
        gone("Remove goal")
        tap("goal weight 92.5 kg")
        type("100")
        done()
        tap("Wed, Feb 17, 2027")
        has("Select date")
        tap("Change to next month")
        tap("Tuesday, March 16, 2027")
        tap("OK")
        has("goal weight 100 kg", "Tue, Mar 16, 2027", "Your best with every rep done is 90 kg. That takes +0.6 kg a week.")
        tap("Save goal")
        gone("Weight to lift")
        has("Goal: Bench Press 100 kg by Mar 16, 2027", "Change goal")
        has("Goal Bench Press 100 kg by Mar 16, 2027, 0% of the way, From 90 kg, best 90 kg, 10 kg to go, 111 days left, Takes +0.6 kg a week, On pace")
        assertEquals(json("""{"kg": 100, "day": "2027-03-16", "since": "2026-11-25", "from": 90}"""), saved("liftGoals.bench"))

        app.restart()
        tab("Progress")
        tap("Strength")
        has("Goal 100 kg by Mar 16, 2027 · 0%")
        tap("Bench Press")
        tap("Change goal")
        has("goal weight 100 kg", "Tue, Mar 16, 2027", "Remove goal")
        tap("Remove goal")
        tap("Cancel")
        has("Remove goal")
        tap("Remove goal")
        tap("Save removal")
        gone("Weight to lift")
        has("Set a goal")
        assertEquals(kotlinx.serialization.json.JsonNull, saved("liftGoals"))
    }

    @Test fun `Settings lists saving, sending and restoring a backup`() {
        screen.tap("Settings")
        screen.has("Weights", "Your data")
        screen.tap("Backups and reset")
        screen.has("Save backup", "Send backup", "Restore backup")
    }

    @Test @Fixture("food-weight") fun `scale readings are distinct from trend and dates reopen the right entry`() = with(screen) {
        tab("Progress")
        has("History", "Strength", "Body", "Medals", "Share recap")
        tap("Previous week")
        tap("Weight trend")
        has("Recent results", "View body weight and goal")
        tap("Close")
        tap("Next week")
        tap("Body")
        has("Latest · Nov 22", "82.4 kg", "Trend", "83.3 kg", "Nov 23 – Nov 25, 2026")
        tap("Previous week")
        has("Nov 16 – Nov 22, 2026", "−0.8 kg", "−0.4 kg", "+0.1 kg")
        tap("Tue, Nov 17")
        has("Logged 82.8 kg on this day. Save replaces it.")
        tap("Close")
        tap("Share recap")
        has("Share Markdown", "0 sessions · 0s · Weight change −0.8 kg")
        await(Regex("Nov 16 – Nov 22, 2026, .*kcal.*Tue, Nov 17 82.8 kg −0.4 kg.*"))
        tap("✓ Weight")
        gone("0 sessions · 0s · Weight change −0.8 kg")
        tap("✓ Nutrition")
        has("Choose what to include in your recap.")
        gone("Share image", "Share Markdown")
        tap("Include weight")
        await(Regex("Nov 16 – Nov 22, 2026, (?!.*kcal).*Tue, Nov 17 82.8 kg −0.4 kg.*"))
        tap("Share Markdown")
        val redacted = sharedFile("text/markdown", "eisen-week-2026-11-16.md")
        val file = readFile(redacted).decodeToString()
        assertTrue("kcal" !in file && "Protein" !in file)
        assertTrue(file.contains("| 2026-11-17 (Tue) | 82.8 kg | −0.4 kg |"))
        assertTrue(file.contains("| 2026-11-21 (Sat) | — | — |"))

        tap("Include nutrition")
        tap("Share Markdown")
        val full = sharedFile("text/markdown", "eisen-week-2026-11-16.md")
        assertTrue("kcal" in readFile(full).decodeToString())
        assertTrue("A new share needs a new grant", full != redacted)
        assertEquals(file, readFile(redacted).decodeToString())

        // Both attachments use the same provider and cache directory, as on a phone.
        tap("Year")
        await(Regex("2026, 0 workouts, .*"))
        tap("Share image")
        val bytes = readFile(sharedFile("image/png", "eisen-year-2026-01-01.png"))
        assertTrue(bytes.take(8).toByteArray().contentEquals(byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10)))
    }

    @Test fun `empty weeks can switch to a populated month or year`() = with(screen) {
        tab("Progress")
        tap("Share recap")
        has("Nothing logged in this period. Try an earlier date or a longer range.")
        tap("Month")
        await(Regex("November 2026, 9 workouts, .*"))
        tap("Year")
        await(Regex("2026, 12 workouts, .*"))
    }

    @Test fun `Summary compares the selected period and shares it with Body weight and the export`() = with(screen) {
        tab("Progress")
        tap("Summary")
        has("Nov 23 – Nov 25, 2026", "Weekly goals", "0 / 3")
        tap("Previous week")
        has("Nov 16 – Nov 22, 2026", "Time trained", "New records")
        gone("Weekly goals")
        tap("Show breakdown")
        has("Training mix", "Personal bests", "By day")
        tap(Regex("Show all [0-9]+ records"))
        tap("Show fewer records")
        tap("Month")
        has("November 2026", "Show breakdown")
        tap("Body")
        has("November 2026")
        tap("Share recap")
        has("Share Markdown", "Share image")
        has(Regex("15 sessions · .*"))
        await(Regex("November 2026, 9 workouts, .*"))
    }

    @Test @Fixture("food-history") fun `food alone can be reviewed by month`() = with(screen) {
        tab("Progress")
        tap("Summary")
        tap("Month")
        has("November 2026", "Avg kcal", "1,366", "123 g", "0 of 25", "Weekly averages per logged day")
        gone("Last 7 days")
        tap("Previous month")
        has("October 2026", "No entries in this period.")
        gone("Avg kcal")
        tap("Next month")
        has(Regex(".* kcal · .* protein / logged day .*"))
        tap("Year")
        has("Monthly averages per logged day", "0 of 329", "1,366")
        tap("Nov, 1,366 kcal, 123 g protein")
        has("Goal 2,400 kcal", "05, 1,366 kcal, 123 g protein")
        tap("Nov, 1,366 kcal, 123 g protein")
        gone("05, 1,366 kcal, 123 g protein")
        tap("Week")
        gone("Avg kcal", "Monthly averages per logged day")
    }

    private fun sharedFile(mime: String, name: String): Uri {
        val activity = screen.activity
        val shadow = shadowOf(activity)
        screen.waitUntil(5_000) {
            check("Couldn’t share this file. Try again." !in screen.texts()) { "Sharing $name failed" }
            shadow.peekNextStartedActivity()?.action == Intent.ACTION_CHOOSER
        }
        val send = requireNotNull(shadow.nextStartedActivity.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java))
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals(mime, send.type)
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        val uri = requireNotNull(send.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java))
        assertEquals(name, uri.lastPathSegment)
        return uri
    }

    private fun readFile(uri: Uri): ByteArray =
        requireNotNull(screen.activity.contentResolver.openInputStream(uri)).use { it.readBytes() }
}
