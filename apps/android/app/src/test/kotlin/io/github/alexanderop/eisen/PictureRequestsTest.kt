package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.state.Loaded
import io.github.alexanderop.eisen.app.state.encodeState
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.app.state.loadState
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.food.Food
import io.github.alexanderop.eisen.feature.food.FoodEntry
import io.github.alexanderop.eisen.feature.food.FoodIcon
import io.github.alexanderop.eisen.feature.food.FoodSource
import io.github.alexanderop.eisen.feature.food.PictureOrigin
import io.github.alexanderop.eisen.feature.food.ProductAnswer
import io.github.alexanderop.eisen.feature.food.describePicture
import io.github.alexanderop.eisen.feature.food.loggedPictures
import io.github.alexanderop.eisen.feature.food.pictureRequests
import io.github.alexanderop.eisen.feature.food.productAnswer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PictureRequestsTest {
    private val scanned = Food("off:00123456", "Käseknacker", "Markthof", "00123456", 321.0,
        source = FoodSource.SCANNED, icon = FoodIcon.SAUSAGE, pictureOrigin = PictureOrigin.CATEGORY)

    private fun entry(id: String?, name: String, time: Long) =
        FoodEntry("private-$time", id, name, kcal = 918, at = time, day = "2026-12-01")

    @Test fun `old automatic pictures use current matches after restart but a manual choice stays`() {
        val pizza = scanned.copy(name = "Pizza Tonno", barcode = "4260414150487", icon = FoodIcon.PIZZA)
        val foods = listOf(
            pizza,
            pizza.copy(id = "legacy", pictureOrigin = null),
            pizza.copy(id = "label", icon = FoodIcon.PIZZA_TONNO, pictureOrigin = PictureOrigin.LABEL),
            pizza.copy(id = "manual", pictureOrigin = PictureOrigin.CHOSEN),
            pizza.copy(id = "unknown", barcode = null),
            scanned.copy(id = "cup", name = "High Protein Pudding Vanilla", brand = "Ehrmann", icon = FoodIcon.YOGURT),
        )
        val restored = (loadState(encodeState(freshState(WeightUnit.KG).copy(foods = foods))) as Loaded.Ok).state
        val rows = restored.foods.map { describePicture(it.id, it.name, it) }
        assertEquals(listOf(FoodIcon.GUSTAVO_CIPOLLA, FoodIcon.GUSTAVO_CIPOLLA, FoodIcon.GUSTAVO_CIPOLLA,
            FoodIcon.PIZZA, FoodIcon.PIZZA_TONNO, FoodIcon.EHRMANN_VANILLA), rows.map { it.icon })
        assertEquals("Product match", rows.first().reason)
        assertEquals("Your choice", rows[3].reason)
        assertEquals(listOf("manual"), rows.filter { it.general }.map { it.key })
    }

    @Test fun `copy includes each unmatched food once without disclosing diary details`() {
        val log = listOf(
            entry(scanned.id, scanned.name, 1), entry(scanned.id, scanned.name, 3),
            entry(null, "Quick kcal", 4), entry(null, "Omas Pfanne", 5), entry(null, "omas pfanne", 2),
            entry("own:gone", "Mohnschnecke", 6), entry(null, "Banana", 7),
        )
        val list = loggedPictures(log, listOf(scanned)).filter { it.general }
        assertEquals(listOf("Mohnschnecke", "Omas Pfanne", "Käseknacker"), list.map { it.name })
        assertFalse(list.first().editable)
        val text = pictureRequests(list, true, "not for bulk", "test").single()
        assertTrue(text.contains("Barcode: 00123456"))
        assertTrue(text.contains("Markthof"))
        assertFalse(pictureRequests(list, false, "", "test").single().contains("00123456"))
        for (private in listOf("private-", "own:", "off:", "918", "321", "2026-", "not for bulk")) assertFalse(text.contains(private))
    }

    @Test fun `a manual plate survives restart while a legacy scan gets the current label match`() {
        val category = (productAnswer("00123456", 200,
            """{"product":{"product_name":"Käseknacker","categories_tags":["en:sausages"],"nutriments":{"energy-kcal_100g":321}}}""") as ProductAnswer.Found).food
        assertEquals(PictureOrigin.CATEGORY, category.pictureOrigin)
        val foods = listOf(category, scanned.copy(id = "b", pictureOrigin = null, name = "Skyr Natur"),
            scanned.copy(id = "c", icon = FoodIcon.PLATE, pictureOrigin = PictureOrigin.CHOSEN))
        val state = freshState(WeightUnit.KG).copy(foods = foods)
        val restored = (loadState(encodeState(state)) as Loaded.Ok).state.foods
        val rows = restored.map { describePicture(it.id, it.name, it) }
        assertEquals(listOf("General picture", "Specific match", "Your choice"), rows.map { it.reason })
        assertEquals(FoodIcon.SKYR, rows[1].icon)
        assertTrue(pictureRequests(listOf(rows.first()), true, "Cheese sausage", "test").single().contains("Requested: Cheese sausage"))
    }

    @Test fun `large requests are split between products without dropping any`() {
        val image = describePicture(scanned.id, scanned.name, scanned)
        val pages = pictureRequests(List(2000) { image.copy(name = "Food #$it") }, false, "", "test")
        assertTrue(pages.size > 1)
        assertEquals((0 until 2000).map { "Food #$it" }, pages.flatMap { it.lines() }.filter { it.startsWith("Food #") })
    }
}
