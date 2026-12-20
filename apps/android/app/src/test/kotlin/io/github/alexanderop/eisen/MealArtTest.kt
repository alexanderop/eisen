package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.*
import io.github.alexanderop.eisen.feature.food.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class MealArtTest {
    private val model = Model(freshState())
    @Test fun oatsKeepTheirBaseWithExtraIngredients() {
        val bowl = items("Haferflocken glutenfrei", "Beeren-Mischung", "Laktosefreie H-Milch", "Ahornsirup")
        assertEquals("Oats with Milk", mealLook(model, bowl).title)
        assertEquals("Berries & Maple Syrup", mealLook(model, bowl.reversed()).extras)
        assertEquals(MealArt.OATS, recognizeMeal(items("Milk", "Oats", "Whey")))
        assertEquals(MealArt.OATS, recognizeMeal(bowl.reversed() + items("Mystery topping")))
    }
    private fun items(vararg names: String) = names.map { MealItem(it, it, 100.0, kcal = 100) }

    @Test fun shakeFlavoursAndMixersWorkInEitherOrder() {
        val cases = mapOf(
            MealArt.PROTEIN_SHAKE to listOf("Milk", "Protein powder"),
            MealArt.VANILLA_SHAKE to listOf("Vollmilch", "Vanille Proteinpulver"),
            MealArt.CHOCOLATE_SHAKE to listOf("Water", "Chocolate whey"),
            MealArt.BERRY_SHAKE to listOf("Milk", "Whey isolate", "Strawberries"),
            MealArt.PEANUT_SHAKE to listOf("Milk", "Whey", "Peanut butter"),
            MealArt.PROTEIN_COFFEE to listOf("Milk", "Whey", "Coffee"),
            MealArt.OAT_SHAKE to listOf("Water", "Whey", "Banana", "Oats"),
            MealArt.BANANA_SHAKE to listOf("Milch", "Eiweißpulver", "Banane"),
        )
        for ((art, names) in cases) {
            val foods = items(*names.toTypedArray())
            assertEquals(names.toString(), art, recognizeMeal(foods))
            assertEquals(art, recognizeMeal(foods.reversed()))
        }
    }

    @Test fun oneDishWithOptionalSidesButNoRecipeInventedForUnrelatedFoods() {
        val chicken = items("Chicken breast", "Rice", "Broccoli", "Olive oil", "Garlic", "Soy sauce")
        for (size in 2..chicken.size) assertEquals(MealArt.CHICKEN_RICE, recognizeMeal(chicken.take(size)))
        assertEquals(MealArt.OATS, recognizeMeal(items("Oats", "Milk")))
        assertEquals(MealArt.SKYR, recognizeMeal(items("Skyr", "Banana", "Blueberries", "Oats")))
        assertEquals(MealArt.SKYR, recognizeMeal(items("Andechs Skyr", "Beeren", "Haferflocken")))
        assertEquals(MealArt.BANANA_YOGURT, recognizeMeal(items("Andechser Skyr Vanille", "Banane")))
        assertNull(recognizeMeal(items("Pizza Spinaci e Ricotta", "Andechser Skyr im Glas")))
        assertNull(recognizeMeal(items("Turkey", "Rice")))
        assertNull(recognizeMeal(items("Chicken", "Quinoa")))
        assertEquals(MealArt.BAR_MILK, recognizeMeal(items("Milk", "Protein bar")))
        assertNull(recognizeMeal(items("Milk", "Whey", "Pizza")))
        assertNull(recognizeMeal(items("Egg", "Tortilla")))
        val mixed = items("Coffee", "Apple", "Almonds") + MealItem("bar", "Protein bar", kcal = 200)
        assertEquals("Protein bar + 3 more", mealLook(model, mixed).title)
    }

    @Test fun quickMealsUseTheWholeCombinationInEitherOrder() {
        val cases = listOf(
            "Protein shake" to listOf("Whey", "Laktosefreie Milch 1,5 %"),
            "Protein shake" to listOf("Mandelmilch", "Eiweißpulver"),
            "Crispies & milk" to listOf("Rühl’s Protein Crispies", "Milch 1,5 %"),
            "Peanut butter oats" to listOf("Haferporridge", "Erdnussmus", "Beeren", "Milch"),
            "Chocolate porridge" to listOf("Schokoporridge", "Peanut butter", "Heidelbeeren", "Milch"),
            "Oats with Milk" to listOf("Oats", "Cocoa", "Milk", "Peanut butter"),
            "Skyr with fruit" to listOf("Skyr Pfirsich-Maracuja", "Mandarinen", "Mandelmus"),
            "Skyr bowl" to listOf("Skyr Himbeer-Cranberry", "Beeren", "Erdnussbutter"),
            "Milchreis & pudding" to listOf("Ehrmann High Protein Pudding", "Zimt Milchreis", "Beeren", "Honig"),
            "Pudding & berries" to listOf("High Protein Pudding", "Blueberries", "Honey"),
            "Pudding & berries" to listOf("Dr. Oetker High Protein Pudding Schoko", "Beeren"),
            "Pudding & berries" to listOf("Ehrmann High Protein Pudding Pistazie", "Himbeeren"),
            "Milchreis & pudding" to listOf("Dr. Oetker High Protein Milchreis Zimt", "Ehrmann High Protein Vanilla Pudding"),
            "Milchreis & pudding" to listOf("Ehrmann High Protein White Choc Style Pudding", "Milchreis"),
            "Bread & cheese" to listOf("Alnatura Eiweißbrot", "Protein Käse"),
            "Bean & feta salad" to listOf("Kidneybohnen", "Tomaten gewürfelt", "Feta Light", "Eier", "Oliven", "Thunfisch"),
            "Salmon & cottage cheese" to listOf("Räucherlachs", "Körniger Frischkäse"),
            "Salmon & cottage cheese" to listOf("Smoked salmon", "Cottage cheese"),
            "Chicken & pumpkin" to listOf("Hähnchenbrust", "Kürbis"),
            "Bar & milk" to listOf("Barebells Protein Bar", "Milk"),
            "Bar & peanut cups" to listOf("ESN Designer Bar", "Peanut Butter Cups"),
        )
        for ((title, names) in cases) {
            val parts = items(*names.toTypedArray())
            assertEquals(names.toString(), title, mealLook(model, parts).title)
            assertEquals(names.toString(), title, mealLook(model, parts.reversed()).title)
        }
    }

    @Test fun snacksAndDessertsDoNotBecomeShakesOrSavoryRice() {
        assertNull(recognizeMeal(items("Chicken", "Milchreis")))
        assertNull(recognizeMeal(items("Milk", "High Protein Pudding")))
        assertNull(recognizeMeal(items("Peanut butter cups", "Milk", "Whey")))
        assertNull(recognizeMeal(items("Kidney beans", "Feta", "Tomatoes", "Lebkuchen")))
        assertNull(recognizeMeal(items("Shake mit Milch", "Whey")))
    }

    @Test fun explicitChoiceSurvivesRestoreWithoutAlteringTheIngredients() {
        val parts = items("Milk", "Whey")
        val saved = Meal("m", "After lifting", parts, "vanilla_shake")
        val state = model.state.copy(meals = listOf(saved))
        val restored = model.copy(state = (loadState(encodeState(state, pretty = true)) as Loaded.Ok).state)
        val look = mealLook(restored, parts.reversed().map { it.copy(amount = 50.0) })
        assertEquals("After lifting", look.title)
        assertEquals(MealArt.VANILLA_SHAKE, look.art)
        assertEquals(parts, restored.state.meals.single().items)
        assertNull(mealWithin(saved.copy(picture = "unknown"))?.picture)
        assertNull(matchingMeal(parts + parts.first(), listOf(saved)))
        assertNull(matchingMeal(parts.map { it.copy(foodId = null) }, listOf(saved)))
    }

    @Test fun allPicturesHaveStableUniqueKeysAndPackagedAssets() {
        val keys = MealArt.entries.map { it.key }
        assertEquals(keys.size, keys.distinct().size)
        val files = File("src/main/res/drawable-nodpi").listFiles().orEmpty().filter { it.name.startsWith("meal_") }
        assertEquals(keys.map { "meal_$it.webp" }.toSet(), files.map { it.name }.toSet())
    }
}
