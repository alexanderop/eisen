package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.freshState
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
