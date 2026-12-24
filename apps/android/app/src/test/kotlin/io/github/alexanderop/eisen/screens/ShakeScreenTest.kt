package io.github.alexanderop.eisen.screens

import android.os.SystemClock
import kotlinx.serialization.json.jsonArray
import org.junit.Assert.assertEquals
import androidx.compose.ui.test.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ShakeScreenTest {
    @get:Rule val app = EisenApp("food")

    @Test fun milkAndWheyStayEditableAndBecomeAOneTapShakeAfterTraining() = with(app.screen) {
        tab("Food")
        tap("Add food")
        tap("Search foods")
        type("milk")
        tap("Put Milk, whole on the plate")
        tap("Clear search")
        type("whey")
        tap("Put Whey protein powder on the plate")
        has("Edit portions", "Plate, 2 foods · 259 kcal", "2,141 kcal left · 129 g protein left")
        tap("Log 2 foods · 259 kcal")
        has("Protein shake", "10:00 · 31 g protein")
        tap("Protein shake")
        has("Milk, whole, 250 ml, 153 kcal", "Whey protein powder, 30 g, 106 kcal")
        tap("Save as meal")
        has("Protein shake", "Automatic")
        tap("Change meal picture")
        tap("Vanilla protein shake")
        tap("Save meal")
        has("Add meal Protein shake, 259 kcal")
        val original = savedRows("foodLog", "foodId", "amount")
        assertEquals(json("""[["fdc:171265",250],["fdc:173180",30]]"""), original)

        for (day in 1..3) {
            SystemClock.setCurrentTimeMillis(NOW + day * 86_400_000L)
            app.restart()
            if (day == 3) break
            tab("Food")
            tap("Add meal Protein shake, 259 kcal")
            has("Protein shake", "2,141 kcal left")
        }
        assertEquals(json("\"vanilla_shake\""), saved("meals.0.picture"))
        val before = saved("foodLog")
        tap("Start workout")
        tap("Log 80kg × 5 reps")
        tap("Finish")
        has("Finish workout", "Keep training")
        tap("Finish workout")
        tap("Log shake")
        has("Logged · Protein shake")
        onNodeWithTag("meal-picture:vanilla_shake", useUnmergedTree = true).assertExists()
        val logged = savedRows("foodLog", "foodId", "amount").jsonArray
        assertEquals(before.jsonArray.size + 2, logged.size)
        assertEquals(original.jsonArray.toList(), logged.takeLast(2))
        tap("Undo")
        has("Log shake")
        assertEquals(before, saved("foodLog"))
    }
}
