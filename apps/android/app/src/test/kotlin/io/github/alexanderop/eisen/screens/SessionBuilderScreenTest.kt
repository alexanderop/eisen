package io.github.alexanderop.eisen.screens

import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SessionBuilderScreenTest {
    @get:Rule val app = EisenApp("food")

    @Test fun buildAndRepeatWithoutCopyingTheScore() = with(app.screen) {
        tab("Train")
        tap("Combine")
        tap("Add step")
        type("Venu")
        tap("Venus")
        tap("Add 1 step")
        tap("Add step")
        tap("Create workout")
        tap("3 rounds of 10 push-ups, 15 squats")
        tap("Generate draft")
        has("10 push-ups", "15 squats")
        tap("Cancel")
        tap("Cancel")
        has("Venus")
        tap("Start session")
        has("50 × Push-ups", "Next · 20 × Sit-ups")
        later(4)
        tap("Push-ups done →")
        app.restart()
        has("20 × Sit-ups", "Next · 50 × Air Squat")
        tap("Undo")
        repeat(4) { round ->
            later(3)
            tap("Push-ups done →")
            later(2)
            tap("Sit-ups done →")
            later(2)
            tap(if (round == 3) "Finish Venus" else "Air Squat done →")
        }
        has("Exercise times by round")
        tap("Not finished? Undo")
        has("Final exercise")
        later(1)
        tap("Finish Venus")
        tap("Save session")
        tap("Done")
        val session = persistedState().activitySessions.first()
        val block = session.routine.blocks.single()
        assertEquals(4, block.metrics.rounds)
        assertEquals(12, block.exerciseSplits.size)
        assertEquals(((requireNotNull(session.finishedAt) - requireNotNull(session.startedAt)) / 1000).toInt(), block.seconds)
        assertEquals(json("[]"), saved("timerSessions"))
        tab("Train")
        tap("Combine")
        tap("Repeat · Venus")
        tap("Start session")
        has("Round 1 of 4", "Last finish")
        later(2)
        tap("Push-ups done →")
        // The previous run included the restart, so Compose's frame clock can move the saved split
        // across a second boundary. Compare the actual persisted times, not an assumed wall time.
        val currentSplit = requireNotNull(persistedState().liveTraining).exerciseSplits.single()
        val fasterBy = -(currentSplit - block.exerciseSplits.first()).roundToInt()
        assertTrue("The repeated first exercise should be faster", fasterBy > 0)
        val cue = "Push-ups · −${fasterBy}s"
        val announcement = "Push-ups, ${fasterBy}s faster"
        has("20 × Sit-ups", cue, announcement)
        later(3)
        gone(cue, announcement)
        tap("Undo")
        has("50 × Push-ups")
    }

    @Test fun queueNewCircuitDuringTraining() = with(app.screen) {
        tab("Train")
        tap("Combine")
        tap("Cross trainer")
        tap("Start session")
        later(5)
        tap("Add activity")
        tap("Add step")
        tap("Create workout")
        tap("Like Venus, 3 rounds, replace sit-ups with lunges")
        tap("Generate draft")
        has("20 lunges")
        tap("Add to session")
        tap("Next activity")
        has("Round 1 of 3", "20 lunges", "My circuit")
    }

    @Test fun anHourOfCardioAdvancesWithoutTapping() = with(app.screen) {
        tab("Train")
        tap("Combine")
        tap("Warm-up + intervals + cooldown")
        has("Intervals · 25 min", "Cooldown · 20 min")
        tap("Add intervals")
        tap("Start session")
        has("Warm-up")
        later(900)
        has("Work · Round 1 of 4")
        later(240)
        has("Rest · Round 1 of 4")
        tap("Pause")
        later(30)
        app.restart()
        tap("Resume")
        later(1260)
        has("Cooldown")
        later(1200)
        tap("Review session")
        tap("Save session")
        val block = persistedState().activitySessions.first().routine.blocks.single()
        assertEquals(3600, block.seconds)
        assertEquals(4, block.metrics.intervals)
        assertEquals(json("[]"), saved("timerSessions"))
    }

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h740dp-xhdpi")
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun chooseSeveralStepsAndRecoverARemovalOnANarrowScreen() = with(app.screen) {
        tab("Train")
        tap("Combine")
        tap("Add step")
        type("Venu")
        tap("Venus")
        tap("Venus")
        tap("Undo last selection")
        tap("Venus")
        tap("Add 2 steps")
        tap("Venus")
        tap("Remove activity")
        has("Venus removed")
        tap("Undo")
        tap("Start session")
        inView("Round 1 of 4", "Push-ups done →")
        tap("Session options")
        tap("Session plan")
        has("Current", "Add activity")
    }
}
