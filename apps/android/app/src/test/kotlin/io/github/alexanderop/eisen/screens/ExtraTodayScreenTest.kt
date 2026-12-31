package io.github.alexanderop.eisen.screens

import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.runtime.Eisen
import io.github.alexanderop.eisen.app.state.TodayLayout
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExtraTodayScreenTest {
    @get:Rule val app = EisenApp("food")

    private fun layout(vararg row: String) = with(app.screen) {
        runOnUiThread { Eisen.dispatch(Msg.Home.SetLayout(TodayLayout(listOf(row.toList())))) }
        waitForIdle()
    }

    @Test fun oneTapGivesTodayMoreAndNormalTakesItBack() = with(app.screen) {
        tab("Food")
        tap("+500")
        has("2,900 kcal left", "The next 5 days each get 100 kcal less.")
        app.restart()
        tab("Food")
        has("2,900 kcal left")
        tap("Normal")
        has("2,400 kcal left")
        gone("The next 5 days each get 100 kcal less.")
        // The lit chip goes back to the usual day too.
        tap("−300")
        has("2,100 kcal left", "The next 5 days each get 60 kcal more.")
        tap("−300")
        has("2,400 kcal left")
        assertEquals(emptyMap<String, Int>(), persistedState().goalExtras)
    }

    @Test fun anOwnAmountChangesNothingUntilSaved() = with(app.screen) {
        tab("Food")
        tap("Other")
        tap("Increase calories for today")
        has("+50 kcal", "Goal today · 2,450 kcal")
        tap("Close")
        has("2,400 kcal left")
        tap("Other")
        tap("Increase calories for today")
        tap("Increase calories for today")
        tap("Save for today")
        has("2,500 kcal left", "+100")
        val saved = persistedState()
        // Opened again and saved untouched, it changes nothing.
        tap("+100")
        tap("Save for today")
        assertEquals(saved, persistedState())
    }

    @Test fun theTodayCardGivesMoreInPlaceAndTheSmallOnesSaySo() = with(app.screen) {
        layout("@food")
        tap("+500")
        has("2,900 kcal left")
        layout("@food", "steps")
        has(Regex(".*\\+500 today.*"))
        layout("@food", "steps", "@weigh")
        has("2,900")
    }

    @Test fun aWorkoutOnADayWithMoreToEatOnlyLogsItsCalories() = with(app.screen) {
        tab("Food")
        tap("+500")
        tap("Quick actions")
        tap("Log activity")
        tap("Cross trainer")
        tap("Save session")
        tab("Progress")
        tap("History")
        tap("Cross trainer")
        tap("Log calories burned")
        type("600")
        has("You gave this day 500 kcal more to eat. That covers the workout, so this only logs the calories.")
        gone("Add to today’s goal")
        tap("Save calories")
        has("600 active kcal · Log only")
        tab("Food")
        has("2,900 kcal left")
        gone("+600 kcal workout bonus")
        tap("Normal")
        has("3,000 kcal left", "+600 kcal workout bonus")
    }
}
