package io.github.alexanderop.eisen.screens

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LiftAdjustmentScreenTest {
    @get:Rule val app = EisenApp("lifter")

    @Test @Fixture("plateau")
    fun reviewEveryStalledLiftAndStartTheAdjustedWorkout() = with(app.screen) {
        tab("Progress")
        tap("Strength")
        has("Worth a look", "5 misses at 80kg · 2 resets", "5 misses at 60kg")
        tap("Bench Press · 5 sessions")
        has("Adjust Workout A", "RIR 2 2 1 1 0 · reps in reserve")
        tap("Last RIR")
        tap("Previous session")
        has(Regex(".*Reset accepted.*"))
        tap("Replace")
        tap("Use Dumbbell Bench Press once")
        has("Dumbbell Bench Press replaces Bench Press.")
        tap("Close")
        tab("Train")
        tap("Strength training")
        has("Dumbbell Bench Press")
        tap("Start workout")
        has("All exercises")
        assertEquals("dumbbellBench", persistedState().active?.exercises?.get(1)?.id)
        assertTrue(persistedState().nextEdits.isEmpty())
    }

    @Test fun adjustBenchFromProgressAndVerifyTheFollowingWorkout() = with(app.screen) {
        tab("Progress")
        tap("Strength")
        has("Active lifts")
        tap("8 weeks")
        tap("Bench Press · 6 sessions")
        tap("Previous session")
        tap("Next session")
        tap("Adjust workout")
        tap("Replace")
        tap("eGym Chest Press")
        tap("Use eGym Chest Press once")
        has("Workout A updated · Next workout only")
        tap("Following workout")
        has("Bench Press")
        tap("Undo adjustment")
        assertTrue(persistedState().nextEdits.isEmpty())
        tap("Adjust workout")
        tap("Rep range")
        tap("Every time")
        tap("Set Bench Press to 5 × 4–5 in Workout A")
        has("Workout A updated · Every time")
        tap("Undo adjustment")
        tap("Adjust workout")
        tap("Move Bench Press to first once")
        has("Workout A updated · Next workout only")
        tap("Close")
        app.restart()
        tab("Train")
        tap("Strength training")
        has("Bench Press")
        assertEquals("bench", persistedState().nextEdits.getValue("A").source)
    }
}
