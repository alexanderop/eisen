package io.github.alexanderop.eisen.screens

import android.app.Activity
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.feature.food.platform.BarcodeScanner
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.annotation.GraphicsMode

/** The add screen: the search with Scan and Label under it, and a food from the list onto the plate and into the day. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AddFoodScreenTest {
    @get:Rule val app = EisenApp("food")
    private val screen get() = app.screen

    @Test fun `Scan and Label sit under the search, Dish only on a phone with Gemini Nano`() {
        screen.tap("+ Add food")
        screen.has("Add food", "Search foods", "Scan barcode", "Nutrition label", "COMMON FOODS")
        // Robolectric has no AICore: the model is missing, as on a phone without it.
        screen.gone("Dish photo")
        screen.tap("Nutrition label")
        screen.has("Take a photo", "Choose a photo")
        screen.tap("Close")
        screen.has("Search foods", "Scan barcode", "Nutrition label")
        assertEquals(json("[]"), saved("foodLog"))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w320dp-h740dp-xhdpi", fontScale = 2f)
    fun captureChoicesRemainReachableWithLargeText() = with(screen) {
        tap("+ Add food")
        inView("Search foods", "Nutrition label", "Scan barcode")
        tap("Nutrition label")
        tap("Close")
        tap("Put Banana on the plate")
        inView("Log 1 food · 105 kcal")
    }

    /** Only the external camera is simulated. Each launch returns the same product. */
    @Implements(BarcodeScanner::class, isInAndroidSdk = false)
    class SkyrScanner {
        @Implementation
        fun scan(activity: Activity, dispatch: (Msg) -> Unit) {
            dispatch(Msg.Food.Scanned("4056489000006"))
        }
    }

    @Config(shadows = [SkyrScanner::class])
    @Test fun `a scan waits for a portion and a repeat can be dismissed without adding twice`() = with(screen) {
        tap("+ Add food")
        tap("Scan barcode")
        has("Skyr Natur", "Milbona", "60 kcal · 11 g protein", "Add 270 kcal to the plate")
        gone("Log 1 food · 270 kcal", "Already on your plate. Add another portion?")
        tap("½ = 225 g")
        tap("Add 135 kcal to the plate")
        has("Search foods", "Scan barcode", "Plate, 1 food · 135 kcal")
        tap("Scan barcode")
        has("Already on your plate. Add another portion?", "Add 270 kcal to the plate")
        tap("Close")
        has("Plate, 1 food · 135 kcal")
        assertEquals(json("[]"), saved("foodLog"))
        tap("Log 1 food · 135 kcal")
        assertEquals(json("""[["Skyr Natur", 225, 135]]"""), savedRows("foodLog", "name", "amount", "kcal"))
    }

    @Config(shadows = [SkyrScanner::class])
    @Test fun `reviewing a scan and requesting a check leaves the portion and diary intact`() = with(screen) {
        tap("+ Add food")
        tap("Scan barcode")
        has("Protein 49.5 g · 71.2%", "Carbs 18 g · 25.9%", "Fat 0.9 g · 2.9%")
        tap("½ = 225 g")
        has("Protein 24.8 g · 71.2%", "Carbs 9 g · 25.9%", "Fat 0.5 g · 2.9%")
        tap("Why no grade?")
        tap("Request a score review")
        has(Regex(".*4056489000006.*", RegexOption.DOT_MATCHES_ALL))
        tap("Include product barcodes")
        tap("Copy request")
        val copied = org.robolectric.RuntimeEnvironment.getApplication()
            .getSystemService(android.content.ClipboardManager::class.java).primaryClip?.getItemAt(0)?.text.toString()
        org.junit.Assert.assertTrue(copied.contains("Skyr Natur") && !copied.contains("4056489000006"))
        tap("Done")
        back()
        has("Add 135 kcal to the plate")
        tap("Close")
        assertEquals(json("[]"), saved("foodLog"))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w320dp-h740dp-xhdpi", fontScale = 2f)
    fun gradeAndReviewAreReachableWithLargeText() = with(screen) {
        tap("+ Add food")
        tap("Banana")
        has("Sugars, saturated fat & salt · B")
        tap("How we got this grade")
        has("Eisen grade B · Points: 1")
        tap("Request a score review")
        tap("Cancel")
        back()
        has("Add 105 kcal to the plate")
        tap("Close")
        assertEquals(json("[]"), saved("foodLog"))
    }

    @Test fun `German picture search narrows the grid and applies a manual choice`() = with(screen) {
        tap("+ Add food")
        tap("New food")
        tap("Name")
        type("Haferflocken extra zart")
        tap("Picture: Rolled oats")
        tap("Find a picture")
        type("Haehnchenbrust")
        has("Chicken breast")
        gone("Rolled oats")
        tap("Chicken breast")
        has("Picture: Chicken breast")
    }

    @Test fun `the Schoko cup follows a new food into the diary and can be picked again`() {
        val name = "Dr. Oetker High Protein Pudding Schoko"
        screen.tap("+ Add food")
        screen.tap("New food")
        screen.tap("Name")
        screen.type(name)
        screen.has("Picture: Protein pudding")
        screen.tap("calories per 100 g 0 kcal")
        screen.type("80")
        screen.tap("Save food")
        screen.tap("Add 80 kcal to the plate")
        screen.tap("Log 1 food · 80 kcal")
        screen.tap("$name, 100 g, 80 kcal")
        screen.tap("Picture: Protein pudding")
        screen.tap("Yogurt")
        screen.tap("Picture: Yogurt")
        screen.tap("Protein pudding")
        screen.has("Picture: Protein pudding")
        screen.tap("Close")
        app.restart()
        screen.tab("Food")
        screen.tap("$name, 100 g, 80 kcal")
        screen.has("Picture: Protein pudding")
    }

    @Test fun `Milchreis Zimt has a separate picture from the Schoko cup`() = with(screen) {
        tap("+ Add food")
        tap("New food")
        tap("Name")
        type("Dr. Oetker High Protein Milchreis Zimt")
        tap("Picture: Cinnamon rice pudding")
        has("Cinnamon rice pudding", "Protein pudding")
        tap("Protein pudding")
        tap("Picture: Protein pudding")
        tap("Cinnamon rice pudding")
        has("Picture: Cinnamon rice pudding")
    }

    @Test fun `Ehrmann pudding has its own flavour pictures in the picker and diary`() {
        val name = "Ehrmann High Protein Pudding Schoko"
        screen.tap("+ Add food")
        screen.tap("New food")
        screen.tap("Name")
        screen.type(name)
        screen.tap("Picture: Chocolate protein pudding")
        screen.has("Chocolate protein pudding", "Vanilla protein pudding", "Caramel protein pudding",
            "Hazelnut protein pudding", "Pistachio protein pudding", "White chocolate pudding")
        screen.back()
        screen.tap("calories per 100 g 0 kcal")
        screen.type("76")
        screen.tap("Save food")
        screen.tap("Add 76 kcal to the plate")
        screen.tap("Log 1 food · 76 kcal")
        screen.tap("$name, 100 g, 76 kcal")
        screen.tap("Picture: Chocolate protein pudding")
        screen.tap("White chocolate pudding")
        screen.tap("Close")
        app.restart()
        screen.tab("Food")
        screen.tap("$name, 100 g, 76 kcal")
        screen.has("Picture: White chocolate pudding")
    }

    @Test fun `Andechs Skyr and Pizza Tonno keep their pictures in a shared meal`() = with(screen) {
        fun add(name: String, picture: String, kcal: Int) {
            tap("New food")
            tap("Name")
            type(name)
            has("Picture: $picture")
            tap("calories per 100 g 0 kcal")
            type(kcal.toString())
            tap("Save food")
            tap("Add $kcal kcal to the plate")
        }
        tap("+ Add food")
        add("Andechs Skyr", "Skyr tub", 60)
        add("Pizza mit Thunfisch", "Pizza Tonno", 250)
        tap("Log 2 foods · 310 kcal")
        tap("10:00, 2 foods, 310 kcal")
        tap("Andechs Skyr, 100 g, 60 kcal")
        has("Picture: Skyr tub")
        tap("Close")
        tap("10:00, 2 foods, 310 kcal")
        tap("Pizza mit Thunfisch, 100 g, 250 kcal")
        tap("Picture: Pizza Tonno")
        has("Skyr in a jar", "Vanilla skyr", "Pizza Veggie")
        tap("Pizza Diavola")
        has("Picture: Pizza Diavola")
    }

    @Test fun `a food goes onto the plate and is logged in two taps`() {
        screen.tap("+ Add food")
        screen.tap("Put Banana on the plate")
        screen.has("Take Banana off the plate", "Log 1 food · 105 kcal")
        screen.tap("Log 1 food · 105 kcal")
        screen.has("2,295 kcal left", "Banana, 118 g, 105 kcal")
    }
}
