package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.app.state.encodeState
import io.github.alexanderop.eisen.app.state.decodeState
import java.io.File
import io.github.alexanderop.eisen.feature.food.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class FoodGradesTest {
    private val end = LocalDate.parse("2024-03-01")
    private val plain = Food("a", "Granola", kcal = 400.0, source = FoodSource.PLAIN)
    private val label = FoodLabel(FoodUnit.G, 26.0, 2.0, .2, LabelSource.USDA, scoreInputs = ScoreInputs(ScoreCategory.FOOD, 2020.0, 10.0, 0.0, 0.0, 0.0))
    private val model = Model(freshState(), now = 0L,
        plainFoods = listOf(plain, plain.copy(id = "b", name = "Pizza")),
        foodLabels = mapOf("a" to label, "b" to label.copy(sugars = 2.0, saturates = 6.0)))

    private fun entry(id: String, food: String?, kcal: Int, date: String = end.toString()) =
        FoodEntry(id, food, if (food == "b") "Pizza" else "Granola", kcal = kcal, at = 0, day = date)

    @Test fun oldRawPotatoReferenceGetsGradeWithoutRewritingLoggedNutrition() {
        val old = "fdc:170032"
        val corrected = "fdc:170026"
        val logged = FoodEntry("potato", old, "Potatoes, raw", amount = 500.0, kcal = 290,
            protein = 13.0, carbs = 62.0, fat = .5, at = 0, day = end.toString())
        val mealItem = MealItem(foodId = old, name = "Potatoes, raw", amount = 500.0, kcal = 290, protein = 13.0, carbs = 62.0, fat = .5)
        val state = freshState().copy(foodLog = listOf(logged), dismissedFoodPatterns = setOf(old),
            plainIcons = mapOf(old to "raw_potatoes"),
            meals = listOf(Meal("m", "Potatoes", listOf(mealItem))),
            dailies = listOf(Daily("d", "Potatoes", listOf(mealItem))),
            mealPreferences = listOf(MealPreference(listOf(old), hidden = true, amounts = mapOf(old to 500.0))),
            mealOffers = listOf(MealOffer(end.toString(), listOf(old), 0, 0)))
        val restored = requireNotNull(decodeState(encodeState(state)))
        assertEquals(logged.copy(foodId = corrected), restored.foodLog.single())
        assertEquals(setOf(corrected), restored.dismissedFoodPatterns)
        assertEquals(mapOf(corrected to "raw_potatoes"), restored.plainIcons)
        assertEquals(mealItem.copy(foodId = corrected), restored.meals.single().items.single())
        assertEquals(mealItem.copy(foodId = corrected), restored.dailies.single().items.single())
        assertEquals(listOf(corrected), restored.mealPreferences.single().ids)
        assertEquals(mapOf(corrected to 500.0), restored.mealPreferences.single().amounts)
        assertTrue(restored.mealPreferences.single().hidden)
        assertEquals(listOf(corrected), restored.mealOffers.single().ids)
        assertEquals(restored, decodeState(encodeState(restored)))
        val catalogue = parsePlainFoods(File("src/main/assets/foods/plain.json").readText())
        val labels = parseLabels(File("src/main/assets/foods/labels.tsv").readText())
        val report = gradeReport(model.copy(state = restored, plainFoods = catalogue, foodLabels = labels), end, GradePeriod.WEEK)
        assertEquals(290L, report.energy.getValue("A"))
        assertTrue(report.missingGrades.isEmpty())
        assertEquals(385, entryOf(catalogue.single { it.id == corrected }, 500.0, "new", 0, end.toString()).kcal)
    }

    @Test fun rollingYearCountsPortionsOnceForDaysAndEveryTimeForEnergy() {
        val log = listOf(entry("1", "a", 30), entry("2", "a", 20), entry("3", "a", 50, "2023-03-02"),
            entry("4", "b", 200), entry("5", null, 100), entry("6", "a", 800, "2023-03-01"),
            entry("7", "a", 900, "2024-03-02"))
        val data = model.copy(state = model.state.copy(foodLog = log))
        val year = gradeReport(data, end, GradePeriod.YEAR)
        assertEquals(2, year.days)
        assertEquals(400L, year.total)
        assertEquals("75%", year.share(year.energy.getValue("D")))
        assertEquals(listOf(2, 1), year.ranked("D", false).map { it.days })
        assertEquals("Pizza", year.ranked("D", true).first().name)
        assertEquals(100L, year.ungraded)
        assertEquals(350L, gradeReport(data, end, GradePeriod.MONTH).total)
        val changed = gradeReport(data.copy(foodLabels = mapOf("a" to label.copy(sugars = null))), end, GradePeriod.YEAR)
        assertEquals(400L, changed.ungraded)
        assertEquals(log, data.state.foodLog)
    }

    @Test fun requestsIncludeEachEligibleFoodOnceWithinThePeriod() {
        val log = listOf(entry("1", "a", 0), entry("2", "a", 30), entry("3", "b", 50),
            entry("4", null, 60), entry("5", "deleted", 70), entry("6", "c", 80, "2024-02-01"))
        val data = model.copy(state = model.state.copy(foodLog = log),
            plainFoods = model.plainFoods + plain.copy(id = "c"),
            foodLabels = mapOf("a" to label.copy(salt = null), "b" to label.copy(source = LabelSource.EXCLUDED)))
        assertEquals(listOf("a"), gradeReport(data, end, GradePeriod.WEEK).missingGrades.map { it.id })
        assertEquals(setOf("a", "c"), gradeReport(data, end, GradePeriod.MONTH).missingGrades.map { it.id }.toSet())
    }

    @Test fun missingIdsNeverBorrowAnotherFoodsLabelAndZeroEnergyStillCounts() {
        val log = listOf(entry("1", "a", 0), entry("2", "deleted", 0), entry("3", null, 0), entry("4", null, 0))
        val report = gradeReport(model.copy(state = model.state.copy(foodLog = log)), end, GradePeriod.WEEK)
        assertEquals("—", report.share(0))
        assertEquals(3, report.ranked(UNGRADED, false).size)
        assertEquals(1, report.ranked("D", false).single().days)
    }
}
