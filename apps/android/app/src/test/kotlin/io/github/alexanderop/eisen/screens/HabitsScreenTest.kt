package io.github.alexanderop.eisen.screens

import androidx.compose.ui.test.performTextReplacement
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.runtime.Eisen
import io.github.alexanderop.eisen.app.state.TodayLayout
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HabitsScreenTest {
    @get:Rule val app = EisenApp("food", touch = true)

    @Test fun createCompleteCorrectAndReopenFromToday() = with(app.screen) {
        runOnUiThread { Eisen.dispatch(Msg.Home.SetLayout(TodayLayout(listOf(listOf("@habits"))))) }
        tap("Habits")
        tap("Add habit")
        find("Name").performTextReplacement("Morning walk")
        tap("Save habit")
        has("Morning walk")
        tap("Back")
        tap("Complete Morning walk today")
        assertEquals(1.0, persistedState().habits.single().entries.values.single(), 0.0)
        app.restart()
        has("Morning walk")
        tap("Clear Morning walk today")
        assertTrue(persistedState().habits.single().entries.isEmpty())
        tap("Habits")
        tap("Edit Morning walk")
        val before = persistedState().habits
        tap("Save habit")
        assertEquals(before, persistedState().habits)
    }
}
