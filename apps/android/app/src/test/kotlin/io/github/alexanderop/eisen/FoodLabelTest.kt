package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.feature.food.*
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class FoodLabelTest {
    private val labels = parseLabels(File("src/main/assets/foods/labels.tsv").readText())
    private val pudding = Food("off:4002971243901", "Caramel", barcode = "4002971243901", kcal = 76.0, source = FoodSource.SCANNED)
    private val base = FoodLabel(FoodUnit.G, 0.0, 0.0, 0.0, LabelSource.USDA,
        scoreInputs = ScoreInputs(ScoreCategory.FOOD, 335.0, 1.0, 0.0, 0.0, 0.0))

    @Test fun catalogue() {
        assertEquals(351, labels.size)
        assertTrue(labels.values.count { it.grade != null } > 250)
        assertEquals(5, labels.values.count { it.source == LabelSource.REVIEWED })
        assertEquals("A", labels["4104420230866"]?.grade)
        assertEquals("E", labels["4014400400007"]?.grade)
        assertEquals("A", labels["4066447893229"]?.grade)
        assertEquals(53.0, labels["4066447893229"]?.polyols)
        assertTrue(labels["4066447893229"]?.context?.contains(LabelContext.HIGH_POLYOLS) == true)
        assertTrue(labels["4066447893229"]?.context?.contains(LabelContext.COLLAGEN_OR_GELATIN) == true)
        assertEquals("A", labelFor(pudding, labels, null)?.grade)
        assertNull(labelFor(pudding.copy(source = FoodSource.OWN), labels, null))
        assertNull(labelFor(pudding.copy(barcode = "4056489000006"), labels, null))
    }

    @Test fun rawPotatoCatalogueUsesWholePotatoAndCompleteScore() {
        val foods = parsePlainFoods(File("src/main/assets/foods/plain.json").readText())
        val potato = foods.single { it.name == "Potatoes, raw" }
        assertEquals("fdc:170026", potato.id)
        assertEquals(77.0, potato.kcal, 0.0)
        assertEquals(17.5, potato.carbs ?: 0.0, 0.0)
        val label = labelFor(potato, labels, null)
        assertEquals(0.82, label?.sugars ?: -1.0, 0.0)
        assertEquals("A", label?.grade)
        assertEquals(0, label?.points)
        assertNull(labels["fdc:170032"])
    }

    @Test fun officialFatCategoryMakesOliveAndCanolaBButNotCoconutOil() {
        val olive = labels.getValue("fdc:171413")
        assertEquals(13.808, olive.saturates ?: 0.0, 0.0)
        assertEquals("B", olive.grade)
        assertEquals(0, olive.points)
        assertEquals("B", labels.getValue("fdc:172336").grade)
        assertEquals("E", labels.getValue("fdc:171412").grade)
        assertEquals("A", labels.getValue("fdc:173944").grade)
        assertNull(olive.copy(scoreInputs = olive.scoreInputs?.copy(fat = null)).grade)
        assertNull(olive.copy(scoreInputs = olive.scoreInputs?.copy(fat = 1.0)).grade)
    }

    @Test fun officialThresholdsAndCategories() {
        assertEquals(0, base.points)
        assertEquals("A", base.grade)
        assertEquals(1, base.copy(sugars = 3.4001).points)
        assertEquals(0, base.copy(sugars = 3.4).points)
        assertEquals(1, base.copy(salt = .2001).points)
        assertEquals(0, base.copy(salt = .2).points)
        assertEquals(1, base.copy(scoreInputs = base.scoreInputs?.copy(energyKj = 335.01)).points)
        for ((points, grade) in listOf(0 to "A", 1 to "B", 2 to "B", 3 to "C", 10 to "C", 11 to "D", 18 to "D", 19 to "E")) {
            assertEquals(grade, nutritionGrade(ScoreCategory.FOOD, points))
        }
        assertEquals("B", nutritionGrade(ScoreCategory.BEVERAGE, -10))
        assertEquals("D", nutritionGrade(ScoreCategory.BEVERAGE, 7))
        assertEquals("A", nutritionGrade(ScoreCategory.FAT_NUT_SEED, -6))
        assertEquals("B", nutritionGrade(ScoreCategory.FAT_NUT_SEED, -5))
        assertEquals("A", nutritionGrade(ScoreCategory.WATER, 0))
        val drink = base.copy(unit = FoodUnit.ML, scoreInputs = ScoreInputs(ScoreCategory.BEVERAGE, 30.0, 0.0, 0.0, 0.0, 0.0, false))
        assertEquals("B", drink.grade)
        assertEquals("C", drink.copy(scoreInputs = drink.scoreInputs?.copy(nonNutritiveSweetener = true)).grade)
        assertNull(drink.copy(scoreInputs = drink.scoreInputs?.copy(nonNutritiveSweetener = null)).grade)
        val red = base.copy(scoreInputs = base.scoreInputs?.copy(category = ScoreCategory.RED_MEAT, protein = 20.0))
        assertEquals(-2, red.points)
        assertEquals(-7, red.copy(scoreInputs = red.scoreInputs?.copy(category = ScoreCategory.FOOD)).points)
        val salty = red.copy(salt = 3.0)
        assertEquals(14, salty.points)
        assertEquals(7, salty.copy(scoreInputs = salty.scoreInputs?.copy(category = ScoreCategory.CHEESE)).points)
    }

    @Test fun independentContextAndUnknownData() {
        val gums = labels.getValue("4066447893229")
        assertEquals(gums.grade, gums.copy(polyols = null, sweeteners = null, collagenOrGelatin = null, processing = 4).grade)
        assertTrue(gums.context.contains(LabelContext.HIGH_POLYOLS))
        assertFalse(gums.copy(polyols = 10.0).context.contains(LabelContext.HIGH_POLYOLS))
        assertNull(base.copy(salt = null).grade)
        assertNull(base.copy(scoreInputs = null).grade)
        assertNull(base.copy(source = LabelSource.EXCLUDED).grade)
        val robust = base.copy(scoreInputs = base.scoreInputs?.copy(protein = 20.0, fibre = null, fruitVegLegumes = null))
        assertEquals("A", robust.grade)
        assertNull(robust.points)
        assertNull(base.copy(sugars = 17.0, scoreInputs = base.scoreInputs?.copy(protein = null)).grade)
    }

    @Test fun versionedOffScoresOnlyAndSeparateContext() {
        val raw = """{"code":"4002971243901","nutriments":{"sugars_100g":4,"saturated-fat_100g":1,"salt_100g":0.2,"proteins_100g":10,"energy-kj_100g":319,"fiber_100g":0},"ingredients_text":"Milch, Sucralose","nova_group":4,"nutriscore":{"2023":{"nutriscore_computed":1,"nutriscore_applicable":1,"category_available":1,"preparation":"as_sold","estimated":0,"grade":"a","score":-3,"data":{"is_beverage":0,"is_fat_oil_nuts_seeds":0}}}}"""
        val label = labelFor(pudding, emptyMap(), raw)
        assertEquals("A", label?.grade)
        assertEquals(-3, label?.points)
        assertTrue(label?.context?.contains(LabelContext.ULTRA_PROCESSED) == true)
        assertTrue(label?.context?.contains(LabelContext.SWEETENERS) == true)
        assertNull(labelFor(pudding, emptyMap(), raw.replace("2023", "2021"))?.grade)
        assertNull(labelFor(pudding, emptyMap(), raw.replace("as_sold", "prepared"))?.grade)
        assertNull(labelFor(pudding, emptyMap(), raw.replace("\"grade\":\"a\"", "\"grade\":\"e\""))?.grade)
        assertNull(labelFor(pudding, emptyMap(), raw.replace("4002971243901", "4056489000006")))
        val partial = labelFor(pudding, labels, """{"code":"4002971243901","nutriments":{"sugars_100g":34,"salt_100g":-1},"ingredients_text":"Milk"}""")
        assertNull(partial?.grade)
        val text = scoreRequest(pudding.copy(name = "Caramel 4002971243901"), partial, false, "Check 4002971243901")
        assertFalse(text.contains("4002971243901"))
    }

    @Test fun reviewedLabelDoesNotBorrowOtherFormulationsContext() {
        val raw = """{"code":"4066447893229","nutriments":{"sugars_100g":0,"saturated-fat_100g":0,"salt_100g":0,"polyols_100g":0},"nova_group":1}"""
        val food = pudding.copy(id = "off:4066447893229", barcode = "4066447893229")
        val label = labelFor(food, labels, raw)
        assertEquals(LabelSource.REVIEWED, label?.source)
        assertEquals("A", label?.grade)
        assertEquals(53.0, label?.polyols)
        assertNull(label?.processing)
    }

    @Test fun alcoholFreeBeerIsGradedWithoutAcceptingAlcoholicBeer() {
        val beer = Food("off:4105250029002", "Augustiner Alkoholfrei Hell", barcode = "4105250029002", kcal = 23.0, unit = FoodUnit.ML, source = FoodSource.SCANNED)
        val raw = """{"code":"4105250029002","categories_tags":["en:beverages","en:alcoholic-beverages","en:beers","en:non-alcoholic-beers"],"nutriments":{"alcohol_100g":0.4,"sugars_100g":1.7,"saturated-fat_100g":0.09,"salt_100g":0.009},"nutriscore":{"2023":{"nutriscore_applicable":0,"nutriscore_computed":0,"data":{"is_beverage":1}}}}"""
        assertEquals(LabelSource.OFF, productLabel(beer, raw, FoodUnit.ML)?.source)
        assertEquals(LabelSource.EXCLUDED, productLabel(beer, raw.replace("0.4", "5.2"), FoodUnit.ML)?.source)
        assertEquals(LabelSource.EXCLUDED, productLabel(beer, """{"categories_tags":["en:beers"]}""", FoodUnit.ML)?.source)
        assertEquals("C", labelFor(beer, labels, raw)?.grade)
        assertEquals("C", labelFor(beer, labels, null)?.grade)
        val reviewed = labels.getValue(beer.barcode!!)
        assertEquals(ScoreCategory.BEVERAGE, reviewed.scoreCategory)
        assertEquals(3, reviewed.points)
        assertNull(reviewed.scoreInputs?.fibre)
        assertEquals(3.0, reviewed.scoreInputs?.fibreUpperBound)
        assertNull(reviewed.copy(scoreInputs = reviewed.scoreInputs?.copy(fibreUpperBound = null)).grade)
        assertTrue(scoreRequest(beer, reviewed, true, "").contains("reviewed upper bound"))
        assertEquals(LabelSource.OFF, productLabel(beer, """{"categories_tags":["en:beers","en:non-alcoholic-beers"]}""", FoodUnit.ML)?.source)
        assertEquals(LabelSource.OFF, productLabel(beer, raw.replace("0.4", "1.2"), FoodUnit.ML)?.source)
        assertEquals(LabelSource.EXCLUDED, productLabel(beer, raw.replace("0.4", "1.21"), FoodUnit.ML)?.source)
    }

    @Test fun splitUsesEnergyAndRequiresKnownValues() {
        val food = pudding.copy(protein = 9.0, carbs = 6.75, fat = 3.0)
        assertEquals(listOf(0.4, 0.3, 0.3), macroShares(food, true))
        assertNull(macroShares(food.copy(fat = null), true))
        assertNull(macroShares(food.copy(protein = 0.0, carbs = 0.0, fat = 0.0), true))
        assertFalse(proteinReported(pudding, null))
        assertTrue(proteinReported(pudding, """{"nutriments":{"proteins_100g":0}}"""))
        assertNull(macroShares(food, false))
    }
}
