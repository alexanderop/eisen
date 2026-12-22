package io.github.alexanderop.eisen.screens

import android.os.SystemClock
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UsualMealsScreenTest {
    @get:Rule val app = EisenApp("food-routine")

    @Test fun diaryKeepsShortcutsAndShowsTheImpactOfTheWholePlate() = with(app.screen) {
        tab("Food")
        has("Log again", "160 g protein left")
        tap("+ Add food")
        tap("Put Skyr Natur on the plate")
        tap("Add Banana")
        has("2,025 kcal left · 109 g protein left")
        tap("Log 2 foods · 375 kcal")
        has("Skyr bowl", "10:00 · 51 g protein", "109 g protein left")
        tap("Skyr bowl")
        has("Skyr Natur, 450 g, 270 kcal", "Banana, 118 g, 105 kcal")
    }

    @Test fun oneTapLogsTheWholeMealAndUndoRestoresTheOffer() = with(app.screen) {
        tab("Food")
        has("USUALLY AROUND NOW", "Skyr bowl", "450 g Skyr Natur · 118 g Banana", "375 kcal · 51 g protein")
        tap("Log meal")
        has("10:00, 2 foods, 375 kcal", "2,025 kcal left")
        gone("USUALLY AROUND NOW")
        tap("Undo")
        has("USUALLY AROUND NOW", "2,400 kcal left")
        tap("Show week")
        tap(Regex("Tue 24, .*"))
        has("Yesterday")
        gone("USUALLY AROUND NOW")
    }

    @Test fun adjustPreviewsOnlyTodayAndNeverChangesHistory() = with(app.screen) {
        tab("Food")
        tap("Adjust")
        has("Adjust meal", "AFTER THIS MEAL", "Log 375 kcal")
        tap("Remove Banana")
        has("2,130 kcal left · 110 g protein left")
        tap("Log 270 kcal")
        has("Skyr Natur, 450 g, 270 kcal", "2,130 kcal left")
        assertEquals(json("450"), saved("foodLog.0.amount"))
        gone("USUALLY AROUND NOW")
    }

    @Test fun preferencesSurviveRestartAndCanBeReversed() = with(app.screen) {
        tab("Food")
        tap("Options for Skyr bowl")
        tap("Why this meal?")
        has(Regex("You logged this or a similar meal.*"))
        tap("Got it")
        tap("Options for Skyr bowl")
        tap("Don't suggest again")
        gone("USUALLY AROUND NOW")
        app.restart()
        tab("Food")
        gone("USUALLY AROUND NOW")
        tap("Manage")
        tap("Restore hidden suggestions")
        has("USUALLY AROUND NOW")
    }

    @Test fun addCompletesAnExistingPlateWithoutDoublingTheFirstFood() = with(app.screen) {
        tab("Food")
        tap("+ Add food")
        tap("Put Skyr Natur on the plate")
        has("USUALLY TOGETHER")
        tap("Add Banana")
        has("Plate, 2 foods · 375 kcal")
        gone("USUALLY TOGETHER")
    }

    @Test fun changedUsualAmountSurvivesRestartWithoutLoggingIt() = with(app.screen) {
        tab("Food")
        tap("Adjust")
        tap("amount of Skyr Natur 450 g")
        type("200")
        done()
        tap("Use these portions next time")
        has("200 g Skyr Natur · 118 g Banana", "2,400 kcal left")
        app.restart()
        tab("Food")
        has("200 g Skyr Natur · 118 g Banana")
        tap("Log meal")
        has("10:00, 2 foods, 225 kcal")
        assertEquals(json("200"), saved("foodLog.10.amount"))
    }

    @Test fun saveTheSuggestionWithoutLoggingAnything() = with(app.screen) {
        tab("Food")
        tap("Adjust")
        tap("Save as meal")
        tap("Save meal")
        has("2,400 kcal left")
        tap("Manage")
        has("Saved meals", "1 saved")
        assertEquals(json("\"Skyr bowl\""), saved("meals.0.name"))
    }

    @Test fun eatingSomethingElseIsNoticedAndExplained() = with(app.screen) {
        tab("Food")
        has("USUALLY AROUND NOW")
        find("Log meal")
        waitUntil(5_000) { persistedState().mealOffers.size == 1 }
        tap("+ Add food")
        tap("Quick kcal")
        type("800")
        done()
        tap(Regex("Add.*800.*|Put on the plate|Add to plate"))
        tap(Regex("Log 1 food.*"))
        SystemClock.setCurrentTimeMillis(NOW + 86_400_000L)
        app.restart()
        tab("Food")
        tap("Options for Skyr bowl")
        tap("Why this meal?")
        has(Regex(".*It moved down because you ate something else the last time it was offered.*"))
    }

    @Test fun theSamePortionTwiceCanBecomeTheUsualOne() = with(app.screen) {
        for (day in 0..1) {
            tab("Food")
            gone("Use 200 g Skyr Natur next time")
            tap("Adjust")
            tap("amount of Skyr Natur 450 g")
            type("200")
            done()
            tap("Log 225 kcal")
            SystemClock.setCurrentTimeMillis(NOW + (day + 1) * 86_400_000L)
            app.restart()
        }
        tab("Food")
        has("450 g Skyr Natur · 118 g Banana")
        tap("Use 200 g Skyr Natur next time")
        has("200 g Skyr Natur · 118 g Banana", "2,400 kcal left")
        gone("Use 200 g Skyr Natur next time")
    }
}
