package io.github.alexanderop.eisen.screens

import io.github.alexanderop.eisen.app.elm.HealthAvailability
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.runtime.Eisen
import io.github.alexanderop.eisen.app.state.encodeState
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.feature.workout.ActivityBlock
import io.github.alexanderop.eisen.feature.workout.ActivityRoutine
import io.github.alexanderop.eisen.feature.workout.ActivitySession
import io.github.alexanderop.eisen.feature.workout.SportMetrics
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HealthActivitiesScreenTest {
    @get:Rule val app = EisenApp()

    @Test fun `import is offered independently of write sync and restored workouts show their source`() = with(app.screen) {
        tap("Settings")
        tap("Health Connect")
        // Robolectric has no Health Connect provider. Supply the adapter's availability answer.
        runOnUiThread { Eisen.dispatch(Msg.Health.Availability(HealthAvailability.AVAILABLE)) }
        has("Import workouts", "Sync workouts to Health Connect")
        back()
        tap("Backups and reset")
        val run = ActivityBlock("Running", 25, metrics = SportMetrics(heartRate = 143))
        val workout = ActivitySession("hc:watch:run", NOW - 1_500_000, ActivityRoutine("Park run", listOf(run)), origin = "watch", startedAt = NOW - 1_500_000, finishedAt = NOW)
        val backup = encodeState(freshState().copy(activitySessions = listOf(workout)))
        val file = app.files.resolve("workouts.json").apply { writeText(backup) }
        runOnUiThread { Eisen.dispatch(Msg.Data.Restore(file.toURI().toString())) }
        await("Replace data on this device?")
        tap("Cancel")
        check(Eisen.model.state.activitySessions.isEmpty())
        runOnUiThread { Eisen.dispatch(Msg.Data.Restore(file.toURI().toString())) }
        await("Replace data on this device?")
        tap("Replace local data")
        await("Backup restored.")
        back()
        tap("Weights")
        gone("Backup restored.")
        app.restart()
        tab("Progress")
        tap("History")
        tap("Park run")
        has("Health Connect · watch", "Running · 25 min", "143 bpm")
        tap("Delete Park run")
        tap("Undo")
        check(persistedState().activitySessions.size == 1)
        tap("Park run")
        tap("Delete Park run")
        has("Nothing logged yet")
        absentFromList("Park run")
        check(persistedState().activitySessions.isEmpty())
    }
}
