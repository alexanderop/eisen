package io.github.alexanderop.eisen.screens

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.formatClock
import io.github.alexanderop.eisen.app.elm.restSecondsLeft
import io.github.alexanderop.eisen.app.runtime.Eisen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * `features/workout.md` on the JVM: start, log a set, the rest counting down, rate it, finish early; pick the reps by
 * holding a set, a double tap, the rest bar. The notification, the vibration and the rest that ends in a killed process
 * stay with the journey.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WorkoutScreenTest {
    @get:Rule val app = EisenApp()
    private val screen get() = app.screen

    /** The countdown of the rest screen, `1:27`. */
    private fun restLeft(): String = screen.texts().first { Regex("[0-9]:[0-9]{2}").matches(it) }

    private fun assertRestColor(expected: Color) {
        val layouts = mutableListOf<TextLayoutResult>()
        val countdown = screen.runOnIdle { formatClock(restSecondsLeft(requireNotNull(Eisen.model.rest), Eisen.model.now)) }
        screen.find(countdown).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals(expected, layouts.single().layoutInput.style.color)
    }

    @Test fun `the next set and the first set of the next exercise come with the reps in reserve of the set before`() {
        screen.tap("Start workout")
        screen.tap("All exercises")
        screen.tap("Workout overview")
        screen.tap("5", 0)
        screen.has("Set 1 of 5 done", "How many more could you have done?")
        screen.tap("2 reps in reserve")
        screen.tap("Minimise rest timer")

        screen.tap("5", 1)
        // The chip of the set before is chosen already, and the line says how to say otherwise.
        screen.has("Set 2 of 5 done", "Same as marked? Tap another number to change it.")
        screen.gone("How many more could you have done?")
        assertEquals(json("[2, 2]"), saved("active.exercises.0.rir"))
        screen.find("2 reps in reserve").assertIsSelected()
        screen.tap("1 rep in reserve")
        assertEquals(json("[2, 1]"), saved("active.exercises.0.rir"))
        screen.tap("Minimise rest timer")

        // The next exercise: its first set takes what was said last.
        screen.tap("5", 5)
        screen.has("Set 1 of 5 done")
        assertEquals(json("[1]"), saved("active.exercises.1.rir"))
        screen.find("1 rep in reserve").assertIsSelected()
    }

    @Test fun `dismissing the rest bar keeps the set and allows logging the next one`() {
        screen.tap("Start workout")
        screen.tap("All exercises")
        screen.tap("Workout overview")
        screen.tap("5", 0)
        screen.tap("Minimise rest timer")
        screen.tap("Dismiss timer")
        screen.gone("Dismiss timer")
        screen.tap("5", 1)
        screen.has("Set 2 of 5 done")
        assertEquals(json("[5, 5, null, null, null]"), saved("active.exercises.0.sets"))
    }

    @Test fun `start, log a set, rest, rate it and finish early`() {
        screen.tap("Start workout")
        screen.tap("All exercises")
        screen.tap("Workout overview")
        screen.has("Finish", "Workout A", "Warmup", "Hack Squat", "5×5 80kg")

        screen.tap("5", 0)
        screen.has("Set 1 of 5 done", "Rest", "of 1:30", "All reps done.", "How many more could you have done?", "Up next: set 2 of 5")
        assertEquals("1:30", restLeft())
        assertRestColor(EisenColors.Rest)
        screen.later(3)
        assertEquals("1:27", restLeft())
        assertRestColor(EisenColors.Rest)

        screen.tap("2 reps in reserve")
        assertEquals(json("\"hackSquat\""), saved("active.exercises.0.id"))
        assertEquals(json("[5, null, null, null, null]"), saved("active.exercises.0.sets"))
        assertEquals(json("[2]"), saved("active.exercises.0.rir"))

        screen.tap("Minimise rest timer")
        assertRestColor(EisenColors.Rest)
        screen.tap("Finish")
        screen.has("Finish early?", "Keep going")
        screen.tap("Finish workout")
        screen.has("Workout saved", "1 of 18 sets")
        assertEquals(json("null"), saved("active"))
        assertEquals(json("\"Workout A\""), saved("history.0.name"))
        assertEquals(json("[5, null, null, null, null]"), saved("history.0.exercises.0.sets"))
        assertEquals(json("[2]"), saved("history.0.exercises.0.rir"))
    }

    @Test fun `a held set picks its reps, the rest screen corrects them, and the hint goes for good`() {
        screen.tap("Start workout")
        screen.tap("All exercises")
        screen.tap("Workout overview")
        screen.has("Tap: all reps. Hold: pick the reps.")
        screen.hold("5")
        screen.has("5 reps", "4 reps", "3 reps", "2 reps", "1 rep", "0 reps")
        screen.back()
        screen.gone("4 reps")
        assertEquals(json("[null, null, null, null, null]"), saved("active.exercises.0.sets"))

        screen.hold("5")
        screen.tap("3 reps")
        screen.has("Set 1 of 5 done", "Missed reps. Rest longer.", "of 5:00")
        assertEquals(json("true"), saved("pickedReps"))
        assertEquals(json("[3, null, null, null, null]"), saved("active.exercises.0.sets"))

        screen.tap("4 reps")
        screen.has("80kg × 4", "Missed reps. Rest longer.")
        assertEquals(json("[4, null, null, null, null]"), saved("active.exercises.0.sets"))

        app.restart()
        screen.has("Finish")
        screen.gone("Tap: all reps. Hold: pick the reps.")

        // A slide from set 2 to `4 reps` and letting go logs 4 in one step. After the restart the rest is a bar; set 1 reads 4, set 2 is the first 5.
        screen.slide("5", 0, "4 reps")
        screen.has("Set 2 of 5 done", "Missed reps. Rest longer.")
        assertEquals(json("[4, 4, null, null, null]"), saved("active.exercises.0.sets"))
    }

    @Test fun `the rest screen takes a typed weight`() {
        screen.tap("Start workout")
        screen.tap("All exercises")
        screen.tap("Workout overview")
        screen.tap("5", 0)
        screen.has("80kg × 5")

        // The pencil beside the unit: far from 80 on the wheel, typed in one go.
        screen.tap("Type weight")
        screen.type("120")
        screen.done()
        screen.has("120kg × 5", "Rest")
        screen.gone("Done")
        assertEquals(json("120"), saved("active.exercises.0.weight"))
        assertEquals(json("[5, null, null, null, null]"), saved("active.exercises.0.sets"))

        // The sheet's own button closes it as well. (The wheel's rows have no semantics to tap here: a tap on
        // its middle value opens the same sheet.)
        screen.tap("Type weight")
        screen.type("95")
        screen.tap("Done")
        screen.has("95kg × 5")
        assertEquals(json("95"), saved("active.exercises.0.weight"))
    }

    @Test fun `a double tap logs the set once, and the rest bar opens its screen after Do later and a restart`() {
        screen.tap("Start workout")
        screen.tap("All exercises")
        screen.tap("Workout overview")
        // Two taps 150 ms apart, a bouncing thumb: the second is inside the tap guard and counts nothing.
        screen.doubleTap("5", 0, gap = 0.15)
        screen.has("Set 1 of 5 done", "All reps done.", "Rest", "of 1:30")
        assertEquals(json("[5, null, null, null, null]"), saved("active.exercises.0.sets"))

        screen.tap("Minimise rest timer")
        // Set 1 reads its 5 reps too: the second 5 is set 2.
        screen.hold("5", 1)
        screen.tap("3 reps")
        screen.has("Set 2 of 5 done", "Missed reps. Rest longer.")
        screen.tap("4 reps")
        screen.has("80kg × 4")
        assertEquals(json("[5, 4, null, null, null]"), saved("active.exercises.0.sets"))

        screen.tap("Minimise rest timer")
        screen.tap("Missed reps. Rest longer.")
        screen.has("Set 2 of 5 done")
        screen.tap("Minimise rest timer")
        screen.tap("5×5 80kg")
        screen.tap("Do later")
        screen.tap("Missed reps. Rest longer.")
        screen.has("Set 2 of 5 done", "Hack Squat")

        screen.tap("Minimise rest timer")
        app.restart()
        screen.tap("Missed reps. Rest longer.")
        screen.has("Set 2 of 5 done")
        assertTrue(saved("active") != json("null"))
    }
}
