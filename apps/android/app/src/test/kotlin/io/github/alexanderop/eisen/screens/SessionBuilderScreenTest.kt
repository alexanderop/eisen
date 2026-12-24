package io.github.alexanderop.eisen.screens

import org.junit.Assert.assertEquals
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
        tap("Training session")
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
        later(2)
        tap("Round done")
        has("Round 2 of 4")
        app.restart()
        has("Round 2 of 4")
        tap("Undo round")
        repeat(3) { tap("Round done") }
        later(10)
        tap("Finish workout")
        tap("Save session")
        tap("Done")
        val session = persistedState().activitySessions.first()
        val block = session.routine.blocks.single()
        assertEquals(4, block.metrics.rounds)
        assertEquals(((requireNotNull(session.finishedAt) - requireNotNull(session.startedAt)) / 1000).toInt(), block.seconds)
        assertEquals(json("[]"), saved("timerSessions"))
        tap("Quick actions")
        tap("Plan a session")
        tap("Repeat · Venus")
        tap("Start session")
        has("Round 1 of 4")
    }

    @Test fun queueNewCircuitDuringTraining() = with(app.screen) {
        tap("Quick actions")
        tap("Plan a session")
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
        tap("Quick actions")
        tap("Plan a session")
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
        tap("Quick actions")
        tap("Plan a session")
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
        has("Activity 1 of 2", "Up next · Venus · 40 min cap")
    }
}
