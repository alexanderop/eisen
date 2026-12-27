package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.feature.food.Food
import io.github.alexanderop.eisen.feature.food.FoodLabel
import io.github.alexanderop.eisen.feature.food.FoodSource
import io.github.alexanderop.eisen.feature.food.FoodUnit
import io.github.alexanderop.eisen.feature.food.LabelSource
import io.github.alexanderop.eisen.feature.food.labelFor
import io.github.alexanderop.eisen.feature.food.macroShares
import io.github.alexanderop.eisen.feature.food.parseLabels
import io.github.alexanderop.eisen.feature.food.proteinReported
import io.github.alexanderop.eisen.feature.food.scoreRequest
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class FoodLabelTest {
    private val labels = parseLabels(File("src/main/assets/foods/labels.tsv").readText())
    private val pudding = Food("off:4002971243901", "Caramel", barcode = "4002971243901", kcal = 76.0, source = FoodSource.SCANNED)

    @Test fun catalogue() {
        assertEquals(351, labels.size)
        assertEquals(317, labels.values.count { it.grade != null })
        assertEquals(4, labels.values.count { it.source == LabelSource.REVIEWED })
        assertEquals("B", labels["4104420230866"]?.grade)
        assertEquals("E", labels["4014400400007"]?.grade)
        assertEquals("C", labels["4066447893229"]?.grade)
        assertEquals(53.0, labels["4066447893229"]?.polyols)
        val label = labelFor(pudding, labels, null)
        assertEquals("A", label?.grade)
        assertEquals(13, label?.ingredients)
        assertEquals(7, label?.additives)
        assertNull(labelFor(pudding.copy(source = FoodSource.OWN), labels, null))
        assertNull(labelFor(pudding.copy(barcode = "4056489000006"), labels, null))
    }

    @Test fun boundaries() {
        val low = FoodLabel(FoodUnit.G, 5.0, 1.5, 0.3, LabelSource.OFF)
        assertEquals("A", low.grade)
        assertEquals("B", low.copy(sugars = 22.5).grade)
        assertEquals("C", low.copy(sugars = 22.5, salt = 1.5, saturates = 5.0).grade)
        assertEquals("D", low.copy(salt = 1.501).grade)
        assertEquals("E", low.copy(sugars = 22.51, saturates = 5.1).grade)
        assertEquals("C", low.copy(unit = FoodUnit.ML).grade)
        assertNull(low.copy(salt = null).grade)
        assertNull(low.copy(source = LabelSource.EXCLUDED).grade)
        for (unit in FoodUnit.entries) for (band in low.copy(unit = unit).bands) {
            assertEquals(0, band.points(band.low))
            assertEquals(1, band.points(band.low + 0.001))
            assertEquals(1, band.points(band.high))
            assertEquals(4, band.points(band.high + 0.001))
        }
    }

    @Test fun incompleteAndStaleResults() {
        val raw = """{"code":"4002971243901","nutriments":{"sugars_100g":34,"salt_100g":-1},"ingredients_text":"Milk","nova_group":4}"""
        val partial = labelFor(pudding, labels, raw)
        assertNull(partial?.grade)
        assertEquals("Milk", partial?.ingredientText)
        assertEquals(4, partial?.processing)
        assertEquals("A", labelFor(pudding, labels, raw.replace("4002971243901", "4056489000006"))?.grade)
        val privateText = scoreRequest(pudding.copy(name = "Caramel 4002971243901"), partial, false, "Check 4002971243901")
        assertFalse(privateText.contains("4002971243901"))
    }

    @Test fun polyolRichFoodCannotReceiveTheBestGrade() {
        val raw = """{"code":"4066447893229","nutriments":{"sugars_100g":0.5,"saturated-fat_100g":0.1,"salt_100g":0.24,"polyols_100g":53},"ingredients_text":"Maltitsirup, Kollagenhydrolysat, Gelatine, Sucralose","additives_tags":["en:e965","en:e955"]}"""
        val food = pudding.copy(id = "off:4066447893229", barcode = "4066447893229", name = "Protein Fruit Gums", kcal = 252.0, protein = 31.0)
        assertEquals("C", labelFor(food, emptyMap(), raw)?.grade)
        // The rule is based on the label, not a particular product or its name.
        val other = food.copy(id = "off:12345678", barcode = "12345678", name = "Other snack")
        assertEquals("C", labelFor(other, emptyMap(), raw.replace("4066447893229", "12345678"))?.grade)
    }

    @Test fun sweetenedAndHighlyProcessedLowNutrientLabelsAreNotUnqualifiedA() {
        val base = """{"code":"4002971243901","nutriments":{"sugars_100g":4,"saturated-fat_100g":1,"salt_100g":0.2}"""
        assertEquals("B", labelFor(pudding, emptyMap(), base + ""","additives_tags":["en:e955"]}""")?.grade)
        assertEquals("B", labelFor(pudding, emptyMap(), base + ""","nova_group":4}""")?.grade)
        assertEquals("B", labelFor(pudding, emptyMap(), base + ""","ingredients_text":"Milch, Sucralose"}""")?.grade)
        assertEquals("A", labelFor(pudding, emptyMap(), base + ""","ingredients_n":13,"additives_n":7}""")?.grade)
    }

    @Test fun contextualFloorsAreMonotoneAndDoNotCountTheSameIssueTwice() {
        val plain = FoodLabel(FoodUnit.G, 4.0, 0.1, 0.2, LabelSource.OFF)
        assertEquals("A", plain.copy(processing = 1).grade)
        assertEquals("A", plain.copy(polyols = 10.0).grade)
        assertEquals("C", plain.copy(polyols = 10.001, sweeteners = true, processing = 4).grade)
        assertEquals("D", plain.copy(sugars = 23.0, polyols = 53.0, sweeteners = true).grade)
        assertEquals("E", plain.copy(sugars = 23.0, salt = 2.0, polyols = 53.0).grade)
        assertNull(plain.copy(salt = null, polyols = 53.0).grade)
        assertNull(plain.copy(source = LabelSource.EXCLUDED, polyols = 53.0).grade)
        assertEquals("A", plain.copy(collagenOrGelatin = true).grade)
    }

    @Test fun reviewedLabelDoesNotBorrowOtherFormulationsContext() {
        val raw = """{"code":"4066447893229","nutriments":{"sugars_100g":0,"saturated-fat_100g":0,"salt_100g":0,"polyols_100g":0},"nova_group":1}"""
        val food = pudding.copy(id = "off:4066447893229", barcode = "4066447893229")
        val label = labelFor(food, labels, raw)
        assertEquals(LabelSource.REVIEWED, label?.source)
        assertEquals("C", label?.grade)
        assertEquals(53.0, label?.polyols)
        assertNull(label?.processing)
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
