package io.github.alexanderop.eisen.screens

import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A row of chips that scrolls sideways shows its lit chip: nobody has to scroll to see what is chosen. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ChipRowScreenTest {
    @get:Rule val app = EisenApp("routines")

    @Test fun `the routine that is next is in view on Today, though five chips stand before it`() = with(app.screen) {
        inView("NEXT UP", "Workout C", "Add exercises to this routine in Train.")
    }

    @Test fun `choosing a routine at the other end of the row brings its chip into view, also after a restart`() = with(app.screen) {
        tap("Workout A")
        inView("Workout A")
        tap("Workout C")
        inView("Workout C")
        app.restart()
        inView("Workout C")
    }

    @Test fun `the muscle group chosen in the exercise picker stays in view when the picker opens again`() = with(app.screen) {
        tab("Train")
        tap("Strength training")
        tap("Workout C")
        tap("Edit routine")
        tap("Add exercise")
        tap("Core")
        inView("Core")
    }
}
