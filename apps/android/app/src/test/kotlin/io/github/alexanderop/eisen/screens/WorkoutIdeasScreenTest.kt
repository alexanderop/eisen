package io.github.alexanderop.eisen.screens

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextReplacement
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WorkoutIdeasScreenTest {
    @get:Rule val app = EisenApp("lifter")

    @Test fun fromEquipmentToSavedWorkoutAndBack() = with(app.screen) {
        tab("Train")
        tap("WODs")
        tap("Find a workout")
        tap("Kettlebell")
        tap("Kettlebell + bodyweight")
        tap("AMRAP")
        tap("Show ideas")
        has("Idea 1", "AMRAP · 12 min")
        tap("Keep", 0)
        tap("New idea")
        has("Idea 2", "Kept")
        tap("Previous")
        tap("Filters")
        tap("No equipment")
        back()
        has("Idea 1")
        tap("Save as my WOD")
        tap("Cancel")
        tap("Save as my WOD")
        onNode(hasSetTextAction()).performTextReplacement("Thursday mix")
        tap("Save to My WODs")
        has("Thursday mix", "Start")
        val saved = persistedState().wods.single { it.name == "Thursday mix" }
        app.restart()
        tab("Train")
        tap("WODs")
        tap("Thursday mix")
        assertEquals(saved, persistedState().wods.single { it.name == "Thursday mix" })
        tap("Back to the WODs")
        tap("Find a workout")
        has("Kettlebell + bodyweight")
    }

    @Test fun changeImpossibleFiltersThenStartWithoutSaving() = with(app.screen) {
        tab("Train")
        tap("WODs")
        tap("Find a workout")
        tap("Upper body")
        tap("No floor exercises")
        tap("Show ideas")
        has("No matching combination. Adjust your filters or release a kept exercise.")
        tap("Anything")
        tap("EMOM")
        tap("Show ideas")
        has("EMOM · 12 min")
        val before = persistedState().wods
        tap("Start")
        later(10)
        has("Pause")
        assertEquals(before, persistedState().wods)
    }
}
