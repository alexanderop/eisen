package io.github.alexanderop.eisen.screens

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SportMetricsScreenTest {
    @get:Rule val app = EisenApp("food")

    @Test fun `enter running results then repeat without copying an old effort or distance`() = with(app.screen) {
        tap("Quick actions")
        tap("Log activity")
        tap("Running")
        tap("Details · Stopwatch")
        tap("Distance (m)")
        type("5000")
        has("6:00 / km")
        tap("Effort (1–10)")
        type("7")
        tap("Notes")
        type("Along the river")
        tap("Apply details")
        tap("Save session")
        app.restart()
        tab("Progress")
        has("Highlights", "5 km Running")
        tap("Activities")
        has("Time by sport", "Results")
        tap("5 km Running")
        has("Recent results", "Log another result to see a trend.")
        tap("Close")
        tap("History")
        has("5 km · 6:00 / km · Effort 7/10", "Along the river")
        tap("Repeat")
        has("Start training", "Details · Stopwatch")
        // The previous entry is still visible behind the sheet. Inspect the newly saved visit.
        tap("Save session")
        assertEquals(json("null"), saved("activitySessions.0.routine.blocks.0.metrics"))
        assertEquals(json("5000"), saved("activitySessions.1.routine.blocks.0.metrics.distanceMeters"))
    }

    @Test fun `strength inside a mixed visit keeps its sets without changing the lifting program`() = with(app.screen) {
        val original = saved("progress")
        tap("Quick actions")
        tap("Log activity")
        tap("Strength")
        tap("Start training")
        tap("Exercise")
        type("Squat")
        tap("Reps")
        type("8")
        tap("Load (kg)")
        type("82.5")
        tap("Log set")
        has("Squat · 8 × 82.5kg")
        later(3)
        tap("Review session")
        tap("Save session")
        app.restart()
        tab("Progress")
        tap("Strength")
        has("Squat", "82.5 kg")
        tap("Squat")
        has("Recent results")
        tap("Close")
        tap("History")
        has("Squat · 8 × 82.5kg")
        assertEquals(original, saved("progress"))
    }

    @Test fun `custom tracking fields survive saving a routine without counting a visit`() = with(app.screen) {
        tap("Quick actions")
        tap("Log activity")
        type("Skating")
        tap("Add sport")
        tap("Details · Countdown")
        tap("Choose fields")
        tap("Laps")
        tap("Close fields")
        tap("Apply details")
        tap("Save as routine")
        type("Skate")
        tap("Save routine only")
        app.restart()
        has("0 of 3 workouts this week. Opens Progress.")
        tap("Quick actions")
        tap("Log activity")
        tap("Skate · 30 min")
        tap("Details · Countdown")
        has("Laps")
    }
}
