package io.github.alexanderop.eisen.screens

import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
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
        tap("Abs")
        tap("Cardio in between")
        tap("Format")
        has("Another exercise every minute")
        tap("EMOM stations")
        has("EMOM stations")
        tap("Show ideas")
        has("Idea 1", "EMOM stations · 12 min", "Min 1", "Min 3")
        onAllNodes(hasContentDescription("Swap", substring = true))[0].performClick()
        has("Idea 2")
        tap("Previous")
        has("Idea 1")
        tap("New idea")
        has("Idea 2")
        tap("Previous")
        tap("Filters")
        // Without a muscle there is nothing to put cardio between.
        tap("Full body")
        gone("Cardio in between")
        // Back drops the changed filters.
        back()
        has("Idea 1")
        tap("Filters")
        has("Cardio in between")
        back()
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
        // The equipment is remembered, the muscles are chosen anew.
        onNode(hasText("Kettlebell")).assertIsOn()
        onNode(hasText("Full body")).assertIsOn()
        has("Show ideas")
    }

    @Test fun changeImpossibleFiltersThenStartWithoutSaving() = with(app.screen) {
        tab("Train")
        tap("WODs")
        tap("Find a workout")
        tap("Chest")
        tap("Preferences")
        tap("No jumping")
        tap("No floor exercises")
        tap("Close")
        has("2 on")
        tap("Show ideas")
        has("Nothing fits without floor exercises. Allow them in Preferences or pick another muscle.")
        tap("Full body")
        tap("Format")
        tap("EMOM stations")
        tap("Show ideas")
        has("EMOM stations · 12 min")
        val before = persistedState().wods
        tap("Start")
        later(10)
        has("Pause")
        assertEquals(before, persistedState().wods)
    }
}
