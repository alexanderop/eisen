package io.github.alexanderop.eisen.screens

import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onAllNodesWithTag
import android.content.ClipboardManager
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextReplacement
import android.content.Intent
import io.github.alexanderop.eisen.app.runtime.Eisen
import io.github.alexanderop.eisen.app.state.encodeState
import io.github.alexanderop.eisen.feature.food.FoodIcon
import io.github.alexanderop.eisen.feature.food.PictureOrigin
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog
import java.io.File

/**
 * `features/food.md` on the `food` fixture, on the JVM: the card on Today, the add screen and its plate, a run of typed
 * barcodes, the goal and its fill, the week strip and yesterday, quick kcal, search, Again, change and delete with Undo,
 * the plate across a restart, meals, copy yesterday, the week in Progress, the weight log, the pictures, the label's way
 * in and the day as Markdown. It is always Wednesday the 25th, 10:00 ([NOW]): yesterday is "Tue 24" in the same week.
 * The photo of a label read by ML Kit and the photo of a dish need the photo picker and stay with the journey.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FoodScreenTest {
    @get:Rule val app = EisenApp("food")
    private val screen get() = app.screen

    /** The lines the app logged as `EisenFood` (the requests to Open Food Facts, the dish model). */
    private fun foodLog(): List<String> = ShadowLog.getLogsForTag("EisenFood").map { it.msg }

    private fun barcode(code: String) {
        screen.type(code)
        screen.tap("Look up")
    }

    @Test fun separateLogsAtTheSameInstantCanBeCombinedAndUndone() = with(screen) {
        tab("Food")
        tap("Add food")
        tap("Put Banana on the plate")
        tap("Put Oats, rolled on the plate")
        tap("Log 2 foods · 408 kcal")
        tap("Add food")
        tap("Put Banana on the plate")
        tap("Log 1 food · 105 kcal")
        val meal = "10:00, 2 foods, 408 kcal"
        val banana = "Banana, 118 g, 105 kcal"
        has(meal, banana)
        val before = persistedState().foodLog
        fun combine() {
            tap("Combine")
            tap(meal)
            tap(banana)
            tap("Combine into one meal")
            has("10:00, 3 foods, 513 kcal")
        }
        tap("Combine")
        tap(meal)
        back()
        has("Add food", meal, banana)
        combine()
        tap("Undo")
        has(meal, banana)
        assertEquals(before, persistedState().foodLog)
        combine()
        app.restart()
        tab("Food")
        has("10:00, 3 foods, 513 kcal")
        assertEquals(before, persistedState().foodLog.map { it.copy(diary = null) })
        tap("10:00, 3 foods, 513 kcal")
        tap("Manage meal")
        tap("Ungroup all")
        tap("Combine")
        tap(banana, 0)
        tap("Oats, rolled, 80 g, 303 kcal")
        tap("Combine into one meal")
        has(meal, banana)
    }

    @Test fun `a four ingredient porridge stays one row until opened`() = with(screen) {
        tab("Food")
        tap("Add food")
        tap("Search foods")
        type("oats")
        tap("Put Oats, rolled on the plate")
        for (food in listOf("Milk, whole", "Peanut butter", "Blueberries")) {
            tap("Clear search")
            type(food.substringBefore(','))
            tap("Put $food on the plate")
        }
        has("Edit portions", "Plate, 4 foods · 731 kcal")
        tap("Log 4 foods · 731 kcal")
        has("Oats with Milk", "10:00, 4 foods, 731 kcal")
        tap("Oats with Milk")
        has("Oats, rolled, 80 g, 303 kcal", "Milk, whole, 250 ml, 153 kcal",
            "Peanut butter, 32 g, 189 kcal", "Blueberries, 150 g, 86 kcal")
        has("Berries & Peanut Butter")
        val before = persistedState().foodLog
        tap("Manage meal")
        tap("Separate ingredients")
        tap("Blueberries, 150 g, 86 kcal")
        tap("Separate 1 ingredient")
        has("10:00, 3 foods, 645 kcal", "Blueberries, 150 g, 86 kcal")
        tap("Undo")
        tap("10:00, 4 foods, 731 kcal")
        swipeAway("Blueberries, 150 g, 86 kcal")
        has("10:00, 3 foods, 645 kcal")
        app.restart()
        tab("Food")
        has("Oats with Milk", "10:00, 3 foods, 645 kcal", "Blueberries, 150 g, 86 kcal")
        assertEquals(before, persistedState().foodLog.map { it.copy(diary = null) })
        tap("Oats with Milk")
        tap("Manage meal")
        tap("Ungroup all")
        has("Milk, whole, 250 ml, 153 kcal", "Oats, rolled, 80 g, 303 kcal")
        gone("10:00, 3 foods, 645 kcal")
    }

    @Test fun diaryChoicesSurviveRestartWithoutChangingSavedMeals() = with(screen) {
        tab("Food")
        tap("Add food")
        tap("Put Banana on the plate")
        tap("Put Oats, rolled on the plate")
        tap("Log 2 foods · 408 kcal")
        tap("10:00, 2 foods, 408 kcal")
        tap("Manage meal")
        tap("Rename meal")
        onNode(hasSetTextAction()).performTextReplacement("Breakfast")
        tap("Save changes")
        tap("Breakfast")
        tap("Manage meal")
        tap("Change picture")
        tap("Change meal picture")
        tap("Oats with Milk")
        tap("Save changes")
        tap("Manage")
        tap("Recognize meal names")
        tap("Automatically group foods")
        tap("Close")
        app.restart()
        tab("Food")
        has("Banana, 118 g, 105 kcal", "Oats, rolled, 80 g, 303 kcal")
        gone("Breakfast")
        tap("Manage")
        tap("Automatically group foods")
        tap("Close")
        has("Breakfast")
        val state = persistedState()
        assertTrue(state.foodLog.all { it.diary?.picture == "oats" })
        assertFalse(state.settings.recognizeMeals)
        assertTrue(state.meals.isEmpty())
    }

    @Test fun discoverySharesUndoAndOnlyAppearsForNewFoods() = with(screen) {
        tab("Food")
        tap("Add food")
        tap("Put Banana on the plate")
        tap("Put Oats, rolled on the plate")
        gone("2 new foods")
        tap("Log 2 foods · 408 kcal")
        has("2 new foods", "2 different foods so far", "Logged 2 foods")
        tap("Undo")
        assertTrue(persistedState().foodLog.isEmpty())
        tap("Add food")
        tap("Put Banana on the plate")
        tap("Log 1 food · 105 kcal")
        has("First time · Food #1", "Undo")
        app.restart()
        tab("Food")
        tap("Add food")
        tap("Put Banana on the plate")
        tap("Log 1 food · 105 kcal")
        has("Logged 1 food", "Undo")
        gone("First time · Food #1", "First time · Food #2")
    }

    @Test fun `one food in two taps, and a typed barcode the phone knows onto the plate`() {
        screen.has("Settings")
        screen.has("FOOD TODAY", "2,400 kcal left", "0 / 2,400 kcal", "Protein 0 / 160 g, carbs 0 g, fat 0 g", "Scan", "Add food")
        screen.tap("Add food")
        screen.has("COMMON FOODS", "Add food", "Search foods", "Scan barcode", "Banana")
        screen.tap("Put Banana on the plate")
        screen.has("Log 1 food · 105 kcal", "Take Banana off the plate")
        screen.tap("Log 1 food · 105 kcal")
        screen.has("Logged 1 food", "2,295 kcal left", "Banana, 118 g, 105 kcal")

        screen.tap("Add food")
        screen.tap("Type a barcode")
        barcode("4056489000006")
        screen.has("Skyr Natur is on the plate, 1 food now. Type the next barcode, or close this.")
        // The plate is usable even when the background request cannot find product details.
        screen.waitUntil(5000) { foodLog().any { it.startsWith("answered product 4056489000006") } }
        screen.tap("Close")
        screen.has("Plate, 1 food · 270 kcal", "Edit portions", "Log 1 food · 270 kcal")
        screen.tap("Log 1 food · 270 kcal")
        screen.has("2,025 kcal left", "Banana, 118 g, 105 kcal", "Skyr Natur, 450 g, 270 kcal")
        assertEquals(json("""[["Banana", 118, 105], ["Skyr Natur", 450, 270]]"""), savedRows("foodLog", "name", "amount", "kcal"))
        assertEquals(json("\"off:4056489000006\""), saved("foodLog.1.foodId"))
        assertEquals(json("49.5"), saved("foodLog.1.protein"))

        screen.tab("Today")
        screen.has("Settings", "2,025 kcal left", "375 / 2,400 kcal")
        screen.has(Regex("Protein 51 / 160 g, carbs [0-9]+ g, fat [0-9]+ g"))
    }

    @Test fun `a run of typed barcodes - known, found, not found and no network - onto the plate`() {
        app.answers("product/4260999999990", "product/3017620422003")
        screen.tab("Food")
        screen.has("2,400 kcal left")
        screen.tap("Add food")
        screen.tap("Type a barcode")
        barcode("4056489000006")
        screen.has(Regex("Skyr Natur is on the plate, 1 food now.*"))
        barcode("3017620422003")
        screen.await(Regex("Nutella is on the plate, 2 foods now.*"))
        barcode("4260999999990")
        screen.await("Open Food Facts does not know this barcode. Add it as your own food.")
        screen.has("Barcode 4260999999990", "Read from a photo")
        screen.tap("Name")
        screen.type("Tante Emma Quark")
        screen.tap("calories per 100 g 0 kcal")
        screen.type("70")
        screen.tap("Save food")
        screen.has(Regex("Tante Emma Quark is on the plate, 3 foods now.*"))
        barcode("5449000000996")
        screen.await("No network. Check the connection and try again.")
        screen.has("Try again")
        app.answers("product/5449000000996")
        screen.tap("Try again")
        screen.await(Regex("Coca-Cola Original is on the plate, 4 foods now.*"))
        screen.tap("Close")
        screen.tap("Plate, 4 foods · 2,641 kcal")
        screen.tap("Nutella, 400 g, 2,156 kcal")
        screen.has("Update selection", "Remove from selection", "½ = 200 g")
        screen.tap("½ = 200 g")
        screen.tap("Update selection")
        screen.has("Edit portions", "Nutella, 200 g, 1,078 kcal")
        screen.tap("Take Coca-Cola Original off the plate")
        screen.tap("Done")
        screen.tap("Log 3 foods · 1,418 kcal")
        screen.has("Logged 3 foods", "982 kcal left")
        val own = saved("foods").let { it as kotlinx.serialization.json.JsonArray }.filter { saved -> saved.toString().let { "\"source\":\"own\"" in it && "\"barcode\":\"4260999999990\"" in it } }
        assertEquals(1, own.size)
        assertEquals(json("70"), json(own.single().let { (it as kotlinx.serialization.json.JsonObject)["kcal"].toString() }))
        assertTrue(saved("foods").toString().contains("\"id\":\"off:3017620422003\""))
        assertEquals(json("[[270], [1078], [70]]"), savedRows("foodLog", "kcal"))
        assertEquals(1, savedRows("foodLog", "at").toString().let { json(it) as kotlinx.serialization.json.JsonArray }.toSet().size)
    }

    @Test fun `the plate is kept when the add screen is left, and across a restart`() {
        screen.tab("Food")
        screen.tap("Add food")
        screen.tap("Put Banana on the plate")
        screen.has("Log 1 food · 105 kcal")
        screen.tap("Back")
        screen.has("On the plate: 1 food · 105 kcal")
        screen.tab("Today")
        screen.has("Settings")
        val plate = File(app.files, "plate.json")
        screen.waitUntil(5_000) { plate.isFile && "\"name\":\"Banana\"" in plate.readText() }

        app.restart()
        screen.has("Start workout")
        screen.tab("Food")
        screen.tap("On the plate: 1 food · 105 kcal")
        screen.has("Log 1 food · 105 kcal", "Take Banana off the plate")
        screen.tap("Edit portions")
        screen.tap("Clear selection")
        screen.has("COMMON FOODS")
        screen.gone("Log 1 food · 105 kcal")
        screen.waitUntil(5_000) { !plate.exists() }
        assertEquals(json("[]"), saved("foodLog"))
    }

    @Test fun `macros, the goal and its fill, quick kcal past the goal, yesterday on the strip, the credit`() {
        screen.tab("Food")
        screen.gone("Previous week", "Carbs 0 g", "Fat 0 g")
        screen.tap("Show week")
        screen.tap("Macros")
        screen.has("2,400 kcal left", "Today", "Previous week", "Manage", "Calories 0 / 2,400 kcal", "Protein 0 / 160 g", "Carbs 0 g", "Fat 0 g", "Edit targets")
        screen.tap("Edit targets")
        screen.has("Goal per day")
        screen.tap("Fill carbs and fat from the rest")
        screen.has("carbs goal 289 g", "fat goal 67 g")
        screen.tap("Save goal")
        screen.has("Carbs 0 / 289 g", "Fat 0 / 67 g")
        screen.tap("Quick kcal")
        screen.has("Add 0 kcal")
        screen.type("2520")
        screen.tap("Add 2,520 kcal")
        screen.has("120 kcal over", "Calories 2,520 / 2,400 kcal · 120 over")

        screen.tap("Tue 24")
        screen.has("Yesterday", "Nothing logged on this day yet.", "2,400 kcal left")
        screen.tap("Quick kcal")
        screen.type("500")
        screen.tap("Add 500 kcal")
        screen.has("1,900 kcal left", "Tue 24, 500 kcal")
        screen.tab("Food")
        screen.has("Today", "120 kcal over", "Wed 25, 2,520 kcal, today")
        screen.tap("Next week")
        screen.has("Today")
        assertEquals(json("""{"kcal": 2400, "protein": 160, "carbs": 289, "fat": 67}"""), saved("foodGoal"))
        assertEquals(json("[[2520, \"2026-11-25\"], [500, \"2026-11-24\"]]"), savedRows("foodLog", "kcal", "day"))

        screen.tap("Manage")
        screen.tap("Food data")
        screen.has("Food data: Open Food Facts (ODbL) and USDA FoodData Central")
        screen.tap("Close")
    }

    @Test fun `the calorie streak counts the days in a row on goal, today only once it lands`() {
        screen.gone("Land on your goal today to start a streak")
        screen.tab("Food")
        screen.gone("Land on your goal today to start a streak")
        screen.tap("Show week")
        screen.tap("Tue 24")
        screen.tap("Quick kcal")
        screen.type("2300")
        screen.tap("Add 2,300 kcal")
        // Yesterday is not the day of the streak line: only today shows it.
        screen.gone("1 day on goal · today keeps it going")
        screen.tab("Food")
        screen.has("1 day on goal · today keeps it going")
        screen.tap("Quick kcal")
        screen.type("2450")
        screen.tap("Add 2,450 kcal")
        screen.has("2 days in a row on goal")
        // The entry of today reads "Quick kcal" as well: the button is the second.
        screen.tap("Quick kcal", 1)
        screen.type("500")
        screen.tap("Add 500 kcal")
        // Past the goal by more than a tenth: today is off it, yesterday's run still stands.
        screen.has("550 kcal over", "1 day on goal · today keeps it going")
        screen.tab("Today")
        screen.has("1 day on goal · today keeps it going")
    }

    private fun openSkyrFromSearch() {
        app.answers("search/skyr", "product/4337185761638")
        screen.tab("Food")
        screen.tap("Add food")
        screen.tap("Search foods")
        screen.type("skyr")
        screen.has("Skyr Natur")
        screen.tap("Search Open Food Facts")
        screen.await("Skyr Vanille")
        screen.has("Skyr Natur", "OPEN FOOD FACTS", "K Classic · tap to look up its calories")
        assertTrue(foodLog().toString(), "answered search skyr from files/off (found)" in foodLog())
        screen.tap("K Classic · tap to look up its calories")
        screen.await("Add 64 kcal to the plate")
    }

    @Test fun `label review shows ingredients independently of the nutrient grade and does not log a scan`() {
        File(app.files, "off/product/4056489000006.json").writeText("""
            {"product":{"code":"4056489000006","ingredients_text":"Milk, cultures","ingredients_n":2,
            "additives_n":0,"nova_group":1,"nutriments":{"sugars_100g":4,"saturated-fat_100g":0.2,"salt_100g":0.1},"nutriscore":{"2023":{"nutriscore_computed":1,"nutriscore_applicable":1,"category_available":1,"preparation":"as_sold","estimated":0,"grade":"a","score":0,"data":{"is_beverage":0,"is_fat_oil_nuts_seeds":0}}}}}
        """.trimIndent())
        screen.tab("Food")
        screen.tap("Add food")
        screen.tap("Search foods")
        screen.type("skyr")
        screen.tap("Skyr Natur")
        screen.await("Eisen grade · A")
        screen.has("Ingredients: 2 · Additives: 0 · NOVA 1")
        screen.tap("How we got this grade")
        screen.has("Eisen grade A · Points: 0", "Milk, cultures")
        screen.back()
        screen.has("Add 270 kcal to the plate")
        screen.tap("Close")
        assertEquals(json("[]"), saved("foodLog"))
    }

    @Test fun `label context remains separate from the grade without changing food or logging it`() {
        File(app.files, "off/product/4066447893229.json").writeText("""
            {"status":1,"product":{"code":"4066447893229","product_name":"Protein Fruit Gums",
            "brands":"Sportness","quantity":"90 g","product_quantity":90,"product_quantity_unit":"g",
            "nutriments":{"energy-kcal_100g":252,"proteins_100g":31,"carbohydrates_100g":53,"fat_100g":0.5,
            "sugars_100g":0.5,"saturated-fat_100g":0.1,"salt_100g":0.24,"polyols_100g":53},
            "ingredients_text":"Maltitsirup, Kollagenhydrolysat, Gelatine, Sucralose",
            "additives_tags":["en:e965","en:e955"]}}
        """.trimIndent())
        screen.tab("Food")
        screen.tap("Add food")
        screen.tap("Type a barcode")
        barcode("4066447893229")
        screen.await(Regex("Protein Fruit Gums is on the plate, 1 food now.*"))
        screen.tap("Close")
        screen.tap("Plate, 1 food · 227 kcal")
        screen.tap("Protein Fruit Gums, 90 g, 227 kcal")
        screen.has("Eisen grade · A", "High sugar alcohol content", "Contains collagen or gelatin")
        screen.tap("How we got this grade")
        screen.has("Sugar alcohols (polyols) · 53 g", "Eisen grade A · Points: unknown")
        screen.back()
        screen.has("Update selection")
        screen.tap("Close")
        assertEquals(json("[]"), saved("foodLog"))
    }

    @Test fun `alcohol-free beer shows reviewed grade C even when OFF marks it not applicable`() {
        File(app.files, "off/product/4105250029002.json").writeText("""
            {"status":1,"product":{"code":"4105250029002","product_name":"Augustiner Alkoholfrei Hell",
            "brands":"Augustiner-Bräu","quantity":"500 ml","product_quantity":500,"product_quantity_unit":"ml",
            "nutrition_data_per":"100ml","categories_tags":["en:beverages","en:alcoholic-beverages","en:beers","en:non-alcoholic-beers"],
            "nutriments":{"energy-kcal_100g":23,"energy-kj_100g":96,"proteins_100g":0.5,"carbohydrates_100g":4.5,"fat_100g":0.4,
            "sugars_100g":1.7,"saturated-fat_100g":0.09,"salt_100g":0.009,"alcohol_100g":0.4},
            "ingredients_text":"Wasser, Gerstenmalz, Hopfen.",
            "nutriscore":{"2023":{"nutriscore_computed":0,"nutriscore_applicable":0,"data":{"is_beverage":1}}}}}
        """.trimIndent())
        screen.tab("Food")
        screen.tap("Add food")
        screen.tap("Type a barcode")
        barcode("4105250029002")
        screen.await(Regex("Augustiner Alkoholfrei Hell is on the plate, 1 food now.*"))
        screen.tap("Close")
        screen.tap("Plate, 1 food · 115 kcal")
        screen.tap("Augustiner Alkoholfrei Hell, 500 ml, 115 kcal")
        screen.has("Eisen grade · C")
        screen.tap("How we got this grade")
        screen.has("Eisen grade C · Points: 3", "Fibre · ≤3 g (reviewed upper bound)")
        screen.back()
        screen.tap("Close")
        assertEquals(json("[]"), saved("foodLog"))
    }

    @Test fun `older products identify the saved values as Eisen data`() {
        openSavedSkyr()
        screen.has("Barcode 4056489000006", "The original response wasn’t saved. This JSON shows only the values stored by Eisen.")
    }

    @Test fun `opening an older scan fills in details once and preserves the diary across restart`() {
        val before = persistedState()
        val response = File(app.files, "off/product/4056489000006.json")
        response.writeText("""{"product":{"code":"4056489000006","ingredients_text":"Milk","nutriments":{"energy-kcal_100g":999}}}""")
        openSavedSkyr()
        screen.await("Full product data from Open Food Facts.")
        assertTrue(response.delete())
        app.restart()
        openSavedSkyr()
        screen.await("Full product data from Open Food Facts.")
        assertEquals(before.foodLog, persistedState().foodLog)
        assertEquals(before.foods, persistedState().foods)
        assertEquals(1, foodLog().count { it.startsWith("answered product 4056489000006") })
    }

    private fun openSavedSkyr() {
        screen.tab("Food")
        screen.tap("Add food")
        screen.tap("Search foods")
        screen.type("skyr")
        screen.tap("Skyr Natur")
        screen.tap("Open Food Facts data")
    }

    @Test fun `copy the product that supplied the calories without the search results`() {
        openSkyrFromSearch()
        screen.tap("Open Food Facts data")
        screen.await("Full product data from Open Food Facts.")
        screen.has("Barcode 4337185761638")
        screen.tap("Copy JSON")
        val clipboard = RuntimeEnvironment.getApplication().getSystemService(ClipboardManager::class.java)
        val copied = clipboard.primaryClip?.getItemAt(0)?.text.toString()
        val response = File(app.files, "off/product/4337185761638.json").readText()
        assertEquals(json(response).jsonObject["product"], json(copied))
    }

    @Test fun `search, a hit looked up by its barcode, Again with Undo, an entry changed and deleted with Undo`() {
        openSkyrFromSearch()
        screen.has("Skyr natur", "K-Classic", "64 kcal · 11 g protein", "1 serving 100 g", "1 pack 500 g")
        screen.tap("Close")

        screen.tap("Put Skyr Natur on the plate")
        screen.tap("Log 1 food · 270 kcal")
        screen.has("2,130 kcal left")
        // The snackbar of the log sits over the chips at the end of the list until it times out.
        screen.later(10)
        screen.tap("Add Skyr Natur 450 g again")
        screen.has("Added Skyr Natur, 450 g", "Combine", "1,860 kcal left")
        screen.tap("Undo")
        screen.has("Skyr Natur, 450 g, 270 kcal")

        screen.tap("Skyr Natur, 450 g, 270 kcal")
        screen.has("Save changes")
        screen.tap("½ = 225 g")
        screen.tap("Save changes")
        screen.swipeAway("Skyr Natur, 225 g, 135 kcal")
        screen.has("Deleted Skyr Natur", "Your first meal")
        screen.tap("Undo")
        screen.has("Skyr Natur, 225 g, 135 kcal")
        assertEquals(json("[[225, 135]]"), savedRows("foodLog", "amount", "kcal"))
    }

    @Test fun `meals, copy yesterday and the week in Progress`() {
        screen.tab("Food")
        screen.tap("Show week")
        screen.tap("Tue 24")
        screen.has("Yesterday")
        screen.tap("Add food")
        screen.tap("Type a barcode")
        barcode("4056489000006")
        screen.has(Regex("Skyr Natur is on the plate.*"))
        screen.tap("Close")
        screen.tap("Search foods")
        screen.type("oats")
        screen.tap("Put Oats, rolled on the plate")
        screen.tap("Log 2 foods · 573 kcal")
        screen.has("1,827 kcal left")
        // The snackbar of the log sits over the end of the list until it times out.
        screen.later(10)
        screen.tap("Manage")
        screen.tap("Save as meal")
        screen.has("New meal", "Name of the meal", "Breakfast", "Save meal")
        screen.has(Regex("2 foods · 573 kcal · 60 g protein, .* carbs, .* fat"))
        screen.tap("Save meal")
        screen.has("Log again", "Add meal Breakfast, 573 kcal")

        screen.tab("Food")
        screen.has("Today", "Nothing logged on this day yet.", "Copy yesterday", "2 foods · 573 kcal")
        screen.tap("Copy yesterday")
        screen.has("Copied 2 foods", "1,827 kcal left")
        screen.tap("Undo")
        screen.has("2,400 kcal left")
        screen.tap("Add meal Breakfast, 573 kcal")
        screen.has(Regex("Added Breakfast, 2 foods.*"))
        screen.has("1,827 kcal left")
        assertEquals(json("""[["Skyr Natur", 450, 270], ["Oats, rolled", 80, 303]]"""), savedRows("meals.0.items", "name", "amount", "kcal"))
        assertEquals(json("""[["Skyr Natur", 450, 270], ["Oats, rolled", 80, 303], ["Skyr Natur", 450, 270], ["Oats, rolled", 80, 303]]"""), savedRows("foodLog", "name", "amount", "kcal"))

        screen.later(10)
        screen.tap("Manage")
        screen.tap("Saved meals")
        screen.has("Saved meals")
        screen.tap("Breakfast")
        screen.has("Log 573 kcal", "Schedule meal…", "Remove saved meal")
        screen.tap("Edit meal")
        screen.has("Change meal")
        screen.onAllNodesWithTag("food-picture:OATS", useUnmergedTree = true).onFirst().assertExists()
        screen.tap("amount of Oats, rolled 80 g")
        screen.type("40")
        screen.has("152 kcal · 5 g protein")
        screen.tap("Remove Skyr Natur")
        screen.has("1 food · 152 kcal · 5 g protein")
        screen.tap("Save meal")
        screen.has("1 food · 152 kcal")
        assertEquals(json("""[["Oats, rolled", 40, 152]]"""), savedRows("meals.0.items", "name", "amount", "kcal"))
        assertEquals(json("[[270], [303], [270], [303]]"), savedRows("foodLog", "kcal"))
        screen.tap("Breakfast")
        screen.tap("Remove saved meal")
        screen.tap("Tap again to delete")
        screen.has("Saved meals")
        assertEquals(json("[]"), saved("meals"))
        assertEquals(json("[[270], [303], [270], [303]]"), savedRows("foodLog", "kcal"))

        screen.tap("Close")
        screen.has("1,827 kcal left")
        screen.tab("Progress")
        screen.tap("Summary")
        screen.has("Nov 23 – Nov 25, 2026", "Food", "Goal 2,400 kcal", "Tue, 573 kcal, 60 g protein", "Avg kcal", "573", "60 g", "0 of 3")
        screen.tap("Tue, 573 kcal, 60 g protein")
        screen.has("Yesterday", "1,827 kcal left")
    }

    @Test fun `the diary and the picker respect the phone clock and keep PM when saved`() = with(screen) {
        android.provider.Settings.System.putString(activity.contentResolver, android.provider.Settings.System.TIME_12_24, "12")
        tab("Food")
        tap("Add food")
        tap("Put Banana on the plate")
        tap("Log 1 food · 105 kcal")
        tap(Regex("Change time for Banana, 10:00.*AM"))
        tap("PM")
        tap("Set time")
        has(Regex("Change time for Banana, 10:00.*PM"))
        assertEquals(json("[[${NOW + 12 * 3_600_000L}]]"), savedRows("foodLog", "at"))
    }

    @Test fun `choose when a new meal was eaten before logging and cancel without changing the draft`() = with(screen) {
        tab("Food")
        tap("Add food")
        tap("Put Banana on the plate")
        tap("Time 10:00")
        gone("Search foods")
        enterTime("8", "15")
        tap("Cancel")
        has("Time 10:00")
        assertEquals(json("[]"), saved("foodLog"))
        pickTime("10:00", "8", "15")
        has("Time 08:15", "Search foods")
        assertEquals(json("[]"), saved("foodLog"))
        tap("Log 1 food · 105 kcal")
        has("Change time for Banana, 08:15")
        assertEquals(json("[[${NOW - 105 * 60_000L}]]"), savedRows("foodLog", "at"))
        tap("Add food")
        tap("Put Banana on the plate")
        has("Time 10:00")
    }

    @Test fun `diary clock changes only the time and can move a whole group`() = with(screen) {
        tab("Food")
        tap("Add food")
        tap("Put Banana on the plate")
        tap("Log 1 food · 105 kcal")
        val before = saved("foodLog")
        tap("Change time for Banana, 10:00")
        enterTime("7", "00")
        tap("Cancel")
        assertEquals(before, saved("foodLog"))
        tap("Change time for Banana, 10:00")
        enterTime("7", "00")
        tap("Set time")
        has("Change time for Banana, 07:00")
        tap("Add food")
        tap("Put Banana on the plate")
        tap("Log 1 food · 105 kcal")
        tap("Change time for Banana, 10:00")
        enterTime("7", "00")
        tap("Set time")
        gone("Change time for 2 foods, 07:00")
        tap("Combine")
        tap("Banana, 118 g, 105 kcal", 0)
        tap("Banana, 118 g, 105 kcal", 1)
        tap("Combine into one meal")
        tap("Change time for 2 foods, 07:00")
        enterTime("07", "23")
        tap("Set time")
        has("07:23, 2 foods, 210 kcal")
        val at = NOW - (3 * 60 - 23) * 60_000L
        assertEquals(
            json("""[["Banana", 118, 105, $at], ["Banana", 118, 105, $at]]"""),
            savedRows("foodLog", "name", "amount", "kcal", "at"),
        )
    }

    @Test fun `two foods eaten apart become a meal - a long press, a tap, Save as meal`() {
        screen.tab("Food")
        screen.tap("Add food")
        screen.tap("Put Banana on the plate")
        screen.tap("Log 1 food · 105 kcal")
        // The banana was eaten at 7, on its own: a group of the timeline of one.
        screen.tap("Banana, 118 g, 105 kcal")
        screen.pickTime("10:00", "7", "00")
        screen.tap("Save changes")
        screen.tap("Add food")
        screen.tap("Type a barcode")
        barcode("4056489000006")
        screen.tap("Close")
        screen.tap("Search foods")
        screen.type("oats")
        screen.tap("Put Oats, rolled on the plate")
        screen.tap("Log 2 foods · 573 kcal")
        screen.has("118 g", "07:00 · 1 g protein", "10:00, 2 foods, 573 kcal", "10:00 · 60 g protein")
        screen.later(10)

        // A long press starts picking: the bar at the bottom takes the place of Scan and Add.
        screen.hold("Banana, 118 g, 105 kcal")
        screen.has("1 picked", "Save as meal", "Stop picking")
        screen.gone("Scan", "Schedule meal…")
        // Back ends picking, and stays on the day.
        screen.back()
        screen.has("Scan", "Add food")
        screen.gone("1 picked")

        // A tap picks across the groups of the timeline: the banana of 7 and the skyr of 10.
        screen.hold("Banana, 118 g, 105 kcal")
        screen.tap("10:00, 2 foods, 573 kcal")
        screen.tap("Skyr Natur, 450 g, 270 kcal")
        screen.has("2 picked")
        screen.has(Regex("375 kcal · .* protein"))
        screen.tap("Save as meal")
        screen.has("New meal", "Breakfast", "IN THIS MEAL", "Take Banana out", "Take Skyr Natur out", "More from this day")
        screen.tap("More from this day")
        screen.has("Add Oats, rolled")
        screen.has(Regex("2 foods · 375 kcal · 51 g protein, 45 g carbs, 1 g fat"))
        // The other food of the day goes in with one tap, and out again.
        screen.tap("Add Oats, rolled")
        screen.has(Regex("3 foods · 678 kcal · .* protein, .* carbs, .* fat"))
        screen.has("Take Oats, rolled out")
        screen.tap("Take Oats, rolled out")
        screen.has(Regex("2 foods · 375 kcal · 51 g protein, 45 g carbs, 1 g fat"))
        screen.tap("Save meal")
        screen.has("Saved Breakfast. One tap under Log again adds it.", "Add meal Breakfast, 375 kcal", "Scan")
        screen.gone("2 picked")
        assertEquals(json("""[["Banana", 118, 105], ["Skyr Natur", 450, 270]]"""), savedRows("meals.0.items", "name", "amount", "kcal"))
        // Nothing of the log changed.
        assertEquals(json("""[["Banana", 105], ["Skyr Natur", 270], ["Oats, rolled", 303]]"""), savedRows("foodLog", "name", "kcal"))
    }

    @Test fun `a weight logged, corrected, an earlier day, deleted with Undo, and what the lifter burns still learning`() {
        screen.tab("Food")
        screen.tap("Manage")
        screen.has("Weight", "Record a weigh-in")
        screen.tap("Weight")
        screen.has("Save 80 kg", "Weight", "Pick date", "Today", "weight 80 kg")
        screen.tap("weight 80 kg")
        screen.type("82.4")
        screen.tap("Save 82.4 kg")
        screen.tap("Manage")
        screen.has("Weight trend 82.4 kg")

        screen.tap("Weight")
        screen.has("Logged 82.4 kg on this day. Save replaces it.")
        screen.tap("weight 82.4 kg")
        screen.type("82.1")
        screen.tap("Save 82.1 kg")
        screen.tap("Manage")
        screen.has("Weight trend 82.1 kg")

        // Two decimals, typed with a decimal comma, are saved as typed.
        screen.tap("Weight")
        screen.tap("weight 82.1 kg")
        screen.type("82,15")
        screen.has("Save 82.15 kg")
        screen.tap("Save 82.15 kg")
        screen.tap("Manage")
        screen.tap("Weight")
        screen.has("Logged 82.15 kg on this day. Save replaces it.")
        screen.tap("weight 82.15 kg")
        screen.type("82.1")
        screen.tap("Save 82.1 kg")
        screen.tap("Manage")
        screen.has("Weight trend 82.1 kg")

        screen.tap("Weight")
        screen.tap("Yesterday")
        screen.has("Yesterday")
        screen.tap("weight 82.1 kg")
        screen.type("82.8")
        screen.tap("Save 82.8 kg")
        screen.tap("Manage")
        // A second weight: the card adds how far the trend moved since the first.
        screen.has("Weight trend 82.7 kg, −0.1 kg since Nov 24")
        assertEquals(json("""[[82.8, "2026-11-24"], [82.1, "2026-11-25"]]"""), savedRows("weights", "kg", "day"))

        screen.tap("Weight")
        screen.tap("Delete")
        screen.has("Deleted the weight of today")
        screen.tap("Manage")
        screen.has("Weight trend 82.8 kg")
        screen.tap("Close")
        screen.tap("Undo")
        screen.tap("Manage")
        screen.has("Weight trend 82.7 kg, −0.1 kg since Nov 24")
        assertEquals(json("[[82.8], [82.1]]"), savedRows("weights", "kg"))

        screen.tap("Close")
        screen.tab("Progress")
        screen.tap("Body")
        screen.has("Body", "Trend", "82.7 kg", "You burn", "Learning", "0 of 14 days", "Log weight")
        // While it learns, it says what is missing: the logged days and the weigh-ins of the last three weeks.
        screen.has("14 more days with food logged and you'll see your burn.", "Log food on 14 days", "0 done. Whole days only.")
        screen.has("Weigh in 6+ times", "1 so far. Fewer works, but the number is shakier.", "Why does it need 2 weeks?")
        screen.has("Weight over time, 2 weights, trend 82.7 kg, from 82.8 kg yesterday")
        screen.has("Total", "−0.1 kg", "since Nov 24", "Week by week", "This week: down 0.1 kg, so far, 2 weights")
    }

    @Test @Fixture("food-history") fun `settings copies all general pictures once even when showing all foods`() = with(screen) {
        tap("Settings")
        tap("Food pictures")
        tap("Missing pictures")
        has("General or missing pictures · 2")
        tap("Show all logged foods")
        has("Banana")
        tap("Copy all requests (2)")
        tap("Copy 2 requests")
        has("Done")
        val clipboard = RuntimeEnvironment.getApplication().getSystemService(ClipboardManager::class.java)
        val copied = clipboard.primaryClip?.getItemAt(0)?.text.toString()
        assertEquals(1, copied.lines().count { it == "Rice, white, cooked" })
        assertEquals(1, copied.lines().count { it == "Milk, 2% fat" })
        assertFalse(copied.contains("Banana"))
        assertFalse(copied.contains("kcal"))
    }

    @Test fun `an older yogurt match upgrades to Skyr and undo restores the current match`() = with(screen) {
        val state = persistedState()
        val skyr = state.foods.single().copy(icon = FoodIcon.YOGURT, pictureOrigin = PictureOrigin.CATEGORY)
        app.files.resolve("eisen.json").writeText(encodeState(state.copy(foods = listOf(skyr))))
        runOnUiThread { Eisen.restart(activity) }
        activityRule.scenario.recreate()

        tab("Food")
        tap("Add food")
        tap("Search foods")
        type("skyr")
        tap("Put Skyr Natur on the plate")
        tap("Log 1 food · 270 kcal")
        tap("Skyr Natur, 450 g, 270 kcal")
        tap("Why this picture?")
        has("Skyr · Specific match")
        tap("Choose a picture")
        tap("Ice cream")
        has("Ice cream · Your choice")
        tap("Undo picture change")
        has("Skyr · Specific match")
        tap("Preview picture request")
        has("Include product barcodes")
        tap("Include product barcodes")
        tap("Copy request")
        has("Done")
        val copied = RuntimeEnvironment.getApplication().getSystemService(ClipboardManager::class.java)
            .primaryClip?.getItemAt(0)?.text.toString()
        assertTrue(copied.contains("Skyr Natur"))
        assertFalse(copied.contains("4056489000006"))
        assertFalse(copied.contains("270 kcal"))
    }

    @Test fun `a handwritten cheese and the two Bergader packs have different pictures`() = with(screen) {
        tab("Food")
        tap("Add food")
        tap("New food")
        tap("Name")
        type("Skyr käse")
        tap("Picture: Skyr cheese")
        tap("Find a picture")
        type("Bergader")
        has("Soft protein cheese", "Mild protein cheese")
        tap("Mild protein cheese")
        has("Picture: Mild protein cheese")
    }

    @Test fun `pictures - a category's, a name's, and one chosen that stays after a restart`() {
        app.answers("product/4311501065525")
        screen.tab("Food")
        screen.tap("Add food")
        screen.tap("Type a barcode")
        barcode("4311501065525")
        screen.await(Regex("Milch is on the plate, 1 food now.*"))
        barcode("4056489000006")
        screen.has(Regex("Skyr Natur is on the plate, 2 foods now.*"))
        screen.tap("Close")
        screen.tap("Plate, 2 foods · 910 kcal")
        screen.tap("Milch, 1000 ml, 640 kcal")
        screen.has("Update selection", "Picture: Milk")
        screen.tap("Close")
        screen.tap("Skyr Natur, 450 g, 270 kcal")
        screen.has("Update selection", "Picture: Skyr")
        screen.tap("Picture: Skyr")
        screen.has("Picture", "Close", "Ice cream", "Milk", "Yogurt", "Cookie")
        // Back puts the grid away without a choice; the sheet stays.
        screen.back()
        screen.has("Update selection", "Picture: Skyr")
        screen.tap("Picture: Skyr")
        screen.tap("Ice cream")
        screen.has("Picture: Ice cream", "Update selection")
        screen.tap("Close")
        assertTrue(saved("foods").toString(), Regex("\"id\":\"off:4311501065525\"[^}]*\"icon\":\"milk\"").containsMatchIn(saved("foods").toString()))
        assertTrue(saved("foods").toString(), Regex("\"id\":\"off:4056489000006\"[^}]*\"icon\":\"ice_cream\"").containsMatchIn(saved("foods").toString()))

        screen.tap("Done")
        screen.has("Log 2 foods · 910 kcal")
        screen.tap("New food")
        screen.has("Save food", "Picture: Plate")
        screen.tap("Name")
        screen.type("Hafermilch")
        screen.has("Picture: Milk")
        screen.tap("Picture: Milk")
        screen.tap("Oats and muesli")
        screen.has("Picture: Oats and muesli")
        screen.tap("calories per 100 g 0 kcal")
        screen.type("45")
        screen.tap("Save food")
        screen.has("Add 45 kcal to the plate", "Picture: Oats and muesli")
        screen.tap("Close")
        screen.tap("Log 2 foods · 910 kcal")
        screen.has("Logged 2 foods")
        assertTrue(saved("foods").toString(), Regex("\"name\":\"Hafermilch\"[^}]*\"icon\":\"cereal\"|\"icon\":\"cereal\"[^}]*\"name\":\"Hafermilch\"").containsMatchIn(saved("foods").toString()))

        app.restart()
        screen.tab("Food")
        screen.has("1,490 kcal left")
        screen.tap("10:00, 2 foods, 910 kcal")
        screen.tap("Skyr Natur, 450 g, 270 kcal")
        screen.has("Save changes", "Picture: Ice cream")
        screen.tap("Close")
    }

    @Test fun `the photo of a label - its way in from the add screen and a new food, and the credit`() {
        // The photo itself (the picker, ML Kit reading it) is the journey's: Robolectric has neither.
        screen.tab("Food")
        screen.tap("Add food")
        screen.has("Type a barcode", "Nutrition label", "New food")
        screen.tap("Nutrition label")
        screen.has("Photo of the label", "Take a photo", "Choose a photo", "Close")
        screen.tap("Close")
        screen.tap("New food")
        screen.has("Read from a photo")
        screen.tap("Read from a photo")
        screen.has("Choose a photo")
        screen.tap("Close")
        screen.has("Save food")
        screen.tap("Close")
        screen.has("Search foods")
        screen.tap("Back")
        screen.tap("Manage")
        screen.tap("Food data")
        screen.has("A photo of a label is read on this phone and then thrown away: it is not kept, and not sent anywhere.")
        screen.has(Regex("A photo of a dish is shown to Gemini Nano.*"))
        screen.tap("Close")
        assertEquals(json("1"), json(saved("foods").let { (it as kotlinx.serialization.json.JsonArray).size.toString() }))
    }

    @Test fun `the day copied as Markdown, and shared`() {
        screen.tab("Food")
        screen.tap("Manage")
        screen.tap("Copy day as Markdown")
        screen.has("Nothing is logged on this day.")
        screen.tap("Add food")
        screen.tap("Put Oats, rolled on the plate")
        screen.tap("Put Banana on the plate")
        screen.tap("Log 2 foods · 408 kcal")
        screen.has("1,992 kcal left")
        screen.tap("Manage")
        screen.tap("Copy day as Markdown")
        screen.has("Copied as Markdown", "Share")
        val clipboard = RuntimeEnvironment.getApplication().getSystemService(ClipboardManager::class.java)
        val copied = clipboard.primaryClip?.getItemAt(0)?.text.toString()
        val day = Regex(
            "## Food · Wed, Nov 25, 2026\n\n\\*\\*408 kcal\\*\\* of 2,400 · Protein 12\\.1 of 160 g · Carbs 81\\.9 g · Fat 5\\.1 g\n.*" +
                "\\| Oats, rolled \\| 80 g \\| 303 \\| 10\\.8 g \\| 55 g \\| 4\\.7 g \\|\n.*" +
                "\\| \\*\\*Total\\*\\* \\|  \\| \\*\\*408\\*\\* \\| \\*\\*12\\.1 g\\*\\* \\| \\*\\*81\\.9 g\\*\\* \\| \\*\\*5\\.1 g\\*\\* \\|\n.*",
            RegexOption.DOT_MATCHES_ALL,
        )
        assertTrue(copied, day.matches(copied))
        screen.tap("Share")
        val chooser = shadowOf(RuntimeEnvironment.getApplication()).nextStartedActivity
        val shared = chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)?.getStringExtra(Intent.EXTRA_TEXT)
        assertEquals(copied, shared)
        assertFalse(copied.isBlank())
    }

    @Test @Fixture("food-history") fun `usual at this time, a breakfast of usual foods in five taps, the timeline and an entry's time`() {
        screen.tab("Food")
        screen.has("2,400 kcal left")
        screen.tap("Add food")
        screen.has("USUAL AT THIS TIME", "RECENT")
        // At 10:00 the food nearest the time of day is the Skyr of 10:30.
        val shown = screen.texts()
        val usual = shown.subList(shown.indexOf("USUAL AT THIS TIME"), shown.indexOf("RECENT"))
        assertTrue(usual.toString(), "Skyr Natur" in usual)
        val put = Regex("Put .* on the plate")
        screen.tap(put)
        screen.has(Regex("Plate, 1 food · .*"))
        screen.tap(put)
        screen.has(Regex("Plate, 2 foods · .*"))
        screen.tap(put)
        screen.has(Regex("Plate, 3 foods · .*"))
        screen.tap(Regex("Log .* kcal"))
        screen.has("Logged 3 foods")
        screen.tap(Regex("10:00, 3 foods, .* kcal"))
        val skyr = Regex("Skyr Natur, [0-9.]+ (g|ml), [0-9,]+ kcal")
        screen.has(skyr)
        screen.has("Save as meal")
        assertEquals(115, (saved("foodLog") as kotlinx.serialization.json.JsonArray).size)
        val logged = (savedRows("foodLog", "name", "at") as kotlinx.serialization.json.JsonArray).takeLast(3)
        assertTrue(logged.toString(), logged.any { "Skyr Natur" in it.toString() })
        assertEquals(1, logged.map { (it as kotlinx.serialization.json.JsonArray)[1] }.toSet().size)

        screen.tap(skyr)
        screen.has(Regex("Save changes"), Regex("Time 10:00"))
        screen.pickTime("10:00", "20", "00")
        screen.has("Time 20:00")
        screen.tap(Regex("Save changes"))
        screen.has(Regex("[0-9]{2}:[0-9]{2}, 3 foods, .* kcal"))
        val after = (savedRows("foodLog", "at") as kotlinx.serialization.json.JsonArray).takeLast(3)
        assertEquals(2, after.toSet().size)
    }

    @Test @Fixture("food-weight") fun `the weekly check-in taken, gone after a restart, and the weights in Progress`() {
        screen.tab("Food")
        screen.tap("Weekly check-in available")
        screen.has(
            "WEEKLY CHECK-IN", "Your burn went up 90 kcal", "Last week", "2,650", "Now", "2,740",
            "Why it changed", "What you ate", "2,451 → 2,441 a day", "−10", "Your weight", "trend −0.2 kg → −0.3 kg a week", "+100",
            "To lose 0.5 kg a week", "2,200", "2,740 burn − 550 for your pace, to the nearest 50.", "Take 2,200 kcal", "Keep 2,400 kcal",
        )
        // The explainer opens under the card and closes again.
        screen.tap("How your burn is worked out")
        screen.has("TRY IT", "Eaten a day", "Weight trend over 3 weeks", "Turn kilos into calories")
        screen.tap("How your burn is worked out")
        screen.gone("Turn kilos into calories")
        screen.tap("Take 2,200 kcal")
        screen.has("Target this week: 2,200 kcal", "2,200 kcal left")
        screen.gone("Weekly check-in available")
        assertEquals(json("2200"), saved("foodGoal.kcal"))
        assertEquals(json("[true, 2200, 2400]"), json(listOf("took", "target", "was").map { saved("weightGoal.checkIn.$it") }.toString()))

        app.restart()
        screen.has("Start workout")
        screen.tab("Food")
        screen.has("2,200 kcal left")
        screen.gone("Weekly check-in available")
        screen.tap("Manage")
        screen.has(Regex("Weight trend 83.3 kg, ((down|up) 0\\.[0-9] kg a week|steady), [−+]?[0-9.]+ kg since .*"))
        screen.has("Weight")
        screen.tap("Close")

        screen.tab("Progress")
        screen.tap("Body")
        screen.has("Body", "1 month", "3 months", "12 months", "All", "Trend", "83.3 kg", "Change", "You burn", "kcal a day", "Log weight")
        screen.has(Regex("Weight over time, 22 weights, trend 83.3 kg, .*"), Regex("[0-9],[0-9]{3}"))
        screen.tap("All")
        screen.has(Regex("Weight over time, 22 weights, trend 83.3 kg, .*, from 84.2 kg on .*"))
        screen.has("Total", "Week by week")
        screen.has(Regex("On average [−+]?[0-9.]+ kg a week since your first weight\\."))
        screen.has(Regex("This week: so far, no weights"), Regex("Last week: .*, [0-9] weights?"))
    }

    @Test @Fixture("food-weight") fun `a goal that does not fit the weight goal is caught, fixed for XP, and the week held against the plan`() {
        screen.tab("Food")
        screen.gone("Your plan doesn't add up")
        screen.tap("Manage")
        screen.tap("Weekly check-in")
        screen.has("THIS WEEK")
        screen.tap("Review targets")
        screen.tap("calorie goal 2,400 kcal")
        screen.type("3000")
        screen.done()
        // The sheet says so before it is saved, and offers the plan's goal with the XP it brings once.
        screen.has(Regex("3,000 kcal doesn't fit this goal: you burn about [0-9],[0-9]{3}\\."), Regex("Use [0-9],[0-9]{3} kcal · \\+50 XP"))
        screen.has(Regex("Losing 1 kg takes about 7,700 kcal\\. 0\\.5 kg a week is 550 kcal a day less than you burn \\([0-9],[0-9]{3}\\)\\."))
        screen.tap("Save goal")
        screen.has("Your plan doesn't add up", "Keep 3,000 and change my goal to Gain")
        screen.has(Regex("You want to lose 0\\.5 kg a week, but your goal is 3,000 kcal\\. You burn about [0-9],[0-9]{3}\\. Eating 3,000 every day adds about 0\\.[0-9] kg a week\\."))
        screen.tap(Regex("Switch to [0-9],[0-9]{3} kcal · \\+50 XP"))
        screen.has(Regex("Plan: [0-9],[0-9]{3} kcal a day · \\+50 XP"))
        screen.gone("Your plan doesn't add up")
        screen.tap("Manage")
        screen.tap("Weekly check-in")
        screen.has("THIS WEEK", "Planned this week", "−0.5 kg", "On course for")
        // The goal of the days before is kept: 2,400 from before marks were kept, 3,000 and the fix from today.
        assertEquals(json("""["0001-01-01", "2026-11-25"]"""), json((savedRows("goalMarks", "day") as kotlinx.serialization.json.JsonArray).map { (it as kotlinx.serialization.json.JsonArray)[0] }.toString()))
        app.restart()
        screen.tab("Food")
        screen.gone("Your plan doesn't add up")
    }

    @Test @Fixture("food-weight") fun `what the lifter burns, shown as the sum it is, with an explainer to play with`() {
        screen.tab("Progress")
        screen.tap("Body")
        screen.has("You burn", "last 21 days", "kcal a day", "Solid estimate")
        screen.has(Regex("You burn [0-9],[0-9]{3} kcal a day: you ate [0-9],[0-9]{3}, from your body \\+[0-9]+\\."))
        screen.has(Regex("Your trend dropped [0-9.]+ kg in 3 weeks\\. That's about [0-9]+ kcal a day your body covered on top of what you ate\\."))
        screen.has(Regex("[0-9]+ of 21 days logged"), Regex("[0-9]+ weigh-ins"))
        screen.tap("How is this worked out?")
        screen.has("TRY IT", "Eaten a day", "THREE STEPS", "Average what you ate", "Make it more accurate")
        screen.tap("How is this worked out?")
        screen.gone("Average what you ate")
    }

    @Test @Fixture("food-weight") fun `a weight to reach by a day, its progress after a weight, across a restart, and removed`() {
        screen.tab("Progress")
        screen.tap("Body")
        screen.has("Goal", "Pick a weight and a day to reach it by, and follow how far you are.")
        screen.tap("Set a weight goal")
        // The sheet starts at the trend, twelve weeks out.
        screen.has("Weight goal", "Weight to reach", "goal weight 83.3 kg", "Reach it by", "Wed, Feb 17, 2027", "Save goal", "3 months", "6 months", "12 months")
        screen.has(Regex("Your trend is 83\\.3 kg: you are there\\. Your pace becomes Maintain at about [0-9,]+ kcal a day\\."))
        screen.gone("Remove weight goal")
        // Six weeks to 80 kg is too fast: the sheet offers the first day that is not, in place of Save.
        screen.tap("goal weight 83.3 kg")
        screen.type("78")
        screen.done()
        screen.tap("Two weeks earlier")
        screen.tap("Two weeks earlier")
        screen.tap("Two weeks earlier")
        screen.tap("Two weeks earlier")
        screen.has(Regex(".*Too fast\\. Over 1% of your weight a week costs muscle\\. Pick a later day\\..*"))
        screen.gone("Save goal")
        screen.tap(Regex("Move the day to .*"))
        screen.has(Regex(".*Ambitious\\. Doable, but hunger and lifts will tell.*"))
        screen.has(Regex("Save goal · eat [0-9,]+ kcal"))
        screen.tap("goal weight 78 kg")
        screen.type("80")
        screen.done()
        screen.tap(Regex("[A-Z][a-z]{2}, Jan [0-9]+, 2027"))
        screen.has("Select date", "January 2027")
        screen.tap("Change to next month")
        screen.tap("Change to next month")
        screen.tap("Tuesday, March 16, 2027")
        screen.tap("OK")
        screen.has("goal weight 80 kg", "Tue, Mar 16, 2027")
        screen.has(Regex("−0\\.21 kg a week\\. 0\\.25% of your weight\\. Comfortable\\. Easy to hold for months, and it keeps your strength\\. You burn about [0-9,]+ kcal a day\\. Eat about [0-9,]+ kcal a day\\. [0-9,]+ kcal under what you burn\\."))
        val kcal = screen.texts().firstNotNullOf { Regex("Save goal · eat ([0-9,]+) kcal").find(it)?.groupValues?.get(1) }
        screen.tap("Save goal · eat $kcal kcal")
        screen.gone("Weight to reach")
        screen.has("Goal: 80 kg by Mar 16, 2027 · $kcal kcal a day", "Change weight goal")
        // The chart draws the plan at once.
        screen.has(Regex("Weight over time, .*, dashed: the plan to 80 kg by Mar 16, 2027"))
        screen.tap("Show all numbers")
        // From below, so the button does not stop under the tab bar.
        screen.find("Change weight goal")
        screen.tap("Hide goal chart")
        screen.has("View goal chart", "Energy (kcal)")
        screen.tap("View goal chart")
        screen.has(Regex("Weight over time, .*, dashed: the plan to 80 kg by Mar 16, 2027"))
        screen.has(Regex("Goal 80 kg by Mar 16, 2027, .+, 0% of the way, 83\\.3 kg → 83\\.3 kg, 3\\.3 kg to go, .*"))
        assertEquals(json("""[80, "2027-03-16", "2026-11-25"]"""), json(listOf("kg", "day", "since").map { saved("weightGoal.target.$it") }.toString()))
        assertEquals(json("""["lose", 0.21]"""), json(listOf("direction", "pace").map { saved("weightGoal.$it") }.toString()))
        // The calories the sheet showed are the calorie goal now.
        assertEquals(json(kcal.replace(",", "")), saved("foodGoal.kcal"))

        // A lighter morning moves the trend a tenth of the way to it, and the goal with it.
        screen.tap("Log weight")
        screen.tap("weight 82.4 kg")
        screen.type("80")
        screen.tap("Save 80 kg")
        screen.has(Regex("Goal 80 kg by Mar 16, 2027, .+, (9|10)% of the way, 83\\.3 kg → 82\\.9 kg, 2\\.9 kg to go, .*"))

        app.restart()
        screen.tab("Food")
        screen.tap("Manage")
        screen.has(Regex("Weight trend 82\\.9 kg, .*, Goal 80 kg by Mar 16, 2027, (9|10)%"))
        screen.tap("Close")
        screen.tab("Progress")
        screen.tap("Body")
        screen.tap("Change weight goal")
        screen.has("goal weight 80 kg", "Tue, Mar 16, 2027", "Remove weight goal")
        screen.tap("Remove weight goal")
        screen.tap("Cancel")
        screen.has("Remove weight goal")
        screen.tap("Remove weight goal")
        screen.tap("Save removal")
        screen.gone("Weight to reach")
        screen.has("Set a weight goal", "Pick a weight and a day to reach it by, and follow how far you are.")
        assertEquals(kotlinx.serialization.json.JsonNull, saved("weightGoal.target"))
    }

    @Test @Fixture("food-weight") fun `the check-in after a restart, the goal's pace, its switch off and on, and the check-in kept`() {
        screen.tab("Food")
        screen.has("Weekly check-in available")
        app.restart()
        screen.tab("Food")
        screen.tap("Weekly check-in available")
        screen.has("WEEKLY CHECK-IN", "To lose 0.5 kg a week", "Take 2,200 kcal")
        screen.tap("Review targets")
        screen.has("Goal per day", "Protein from your weight: 167 g")
        screen.has("WEIGHT GOAL", "Lose", "Maintain", "Gain", "pace 0.5 kg a week", "Adjust my target each week", "Save goal", "At most 1% of your weight a week: 0.8 kg.")
        screen.has(Regex("You burn about [0-9],[0-9]{3} kcal. For this goal: [0-9],[0-9]{3} kcal a day."))
        screen.tap("Increase pace")
        screen.has("pace 0.6 kg a week")
        screen.tap("Adjust my target each week")
        screen.tap("Save goal")
        screen.has("Manage", "2,400 kcal left")
        screen.gone("Weekly check-in available")
        assertEquals(json("""{"direction": "lose", "pace": 0.6, "adjust": false, "checkIn": null}"""), saved("weightGoal"))
        assertEquals(json("""{"kcal": 2400, "protein": 160, "carbs": null, "fat": null}"""), saved("foodGoal"))

        screen.tap("Manage")
        screen.tap("Daily targets")
        screen.has("Goal per day")
        screen.tap("Adjust my target each week")
        screen.tap("Save goal")
        screen.tap("Weekly check-in available")
        screen.has("WEEKLY CHECK-IN", "To lose 0.6 kg a week", "Take 2,100 kcal", "Keep 2,400 kcal")
        screen.tap("Keep 2,400 kcal")
        screen.has("2,400 kcal left")
        screen.gone("Weekly check-in available")
        assertEquals(json("2400"), saved("foodGoal.kcal"))
        assertEquals(json("true"), saved("weightGoal.adjust"))
        assertEquals(json("[false, 2100, 2400]"), json(listOf("took", "target", "was").map { saved("weightGoal.checkIn.$it") }.toString()))
    }
}

private fun Screen.pickTime(current: String, hour: String, minute: String) {
    tap("Time $current")
    enterTime(hour, minute)
    tap("Set time")
}

private fun Screen.enterTime(hour: String, minute: String) {
    if ("Keyboard" in texts()) tap("Keyboard")
    has("Clock")
    val fields = onAllNodes(hasSetTextAction())
    fields[0].performTextReplacement(hour)
    fields[1].performTextReplacement(minute)
}
