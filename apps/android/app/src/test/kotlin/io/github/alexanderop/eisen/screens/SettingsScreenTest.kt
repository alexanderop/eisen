package io.github.alexanderop.eisen.screens

import io.github.alexanderop.eisen.app.runtime.Eisen
import io.github.alexanderop.eisen.core.Accent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The settings list: the accent colour, picked from its sheet. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SettingsScreenTest {
    @get:Rule val app = EisenApp()
    private val screen get() = app.screen

    @Test fun `the accent is lime until the lifter picks another, and the pick stays after a restart`() {
        screen.tap("Settings")
        screen.find("Accent colour")
        screen.has("Lime")

        screen.tap("Accent colour")
        screen.has("Lime", "Mint", "Violet", "Pink", "Chalk", "Buttons, rings and highlights. The timers keep their amber and blue.")
        screen.tap("Violet")
        // The sheet stays open: the app behind it is the preview.
        screen.has("Mint", "Done")
        assertEquals(Accent.VIOLET, Eisen.model.state.settings.accent)
        assertEquals(json("\"violet\""), saved("settings.accent"))

        screen.tap("Done")
        screen.gone("Mint")
        screen.has("Violet")

        app.restart()
        assertEquals(Accent.VIOLET, Eisen.model.state.settings.accent)
    }
}
