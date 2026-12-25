package io.github.alexanderop.eisen.screens

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w400dp-h860dp-xhdpi")
class TrainingHubScreenTest {
    @get:Rule val app = EisenApp("lifter")

    @Test fun destinationsIgnoreLastTimerPage() = with(app.screen) {
        tab("Train")
        has("Strength training", "WODs", "Timer", "Boxing", "Cardio", "Combine", "Recently trained")
        tap("Timer")
        has("Tabata", "EMOM")
        back()
        tap("WODs")
        has("Search WODs", "New WOD")
        back()
        tap("Boxing")
        has("Start")
        back()
        has("Combine")
        tap("Workout A")
        has("Hack Squat", "Start empty workout")
        back()
        assertNull(persistedState().active)
    }

    @Test fun recentTimerShowsItsOwnConfigurationAndDoesNotStartOnPreview() = with(app.screen) {
        tab("Train")
        tap("AMRAP")
        has("Start", "Total 10:00")
        back()
        has("Recently trained")
        tap("Start AMRAP")
        later(11)
        has("Pause")
    }

    @Test fun recentWodOffersPreviewAndDirectStart() = with(app.screen) {
        tab("Train")
        tap("Cindy")
        has("Start", "Cindy")
        back()
        back()
        tap("Start Cindy")
        later(11)
        has("Pause")
    }

    @Test @Config(qualifiers = "de-w360dp-h800dp-xhdpi")
    fun germanCardioSearchAndPlanUseTheSameName() = with(app.screen) {
        tab("Training")
        tap("Cardio")
        has("Laufen", "Rudern", "Schwimmen")
        back()
        tap("Kombinieren")
        has("Laufen", "Radfahren", "Boxen")
        tap("Schritt hinzufügen")
        type("Lauf")
        tap("Laufen")
        tap("1 Schritt hinzufügen")
        has("Laufen", "Sitzung starten")
        assertNull(persistedState().liveTraining)
    }

    @Test fun cardioIsAPlanUntilStarted() = with(app.screen) {
        tab("Train")
        tap("Cardio")
        tap("Running")
        has("Start session")
        assertNull(persistedState().liveTraining)
        tap("Start session")
        later(5)
        tap("Pause")
        tap("Return to Today")
        tab("Train")
        tap("Open paused session")
        has("Resume")
        assertNotNull(persistedState().liveTraining?.pausedAt)
    }
}
