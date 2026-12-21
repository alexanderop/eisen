package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.food.*
import io.github.alexanderop.eisen.feature.workout.ActivityBlock
import io.github.alexanderop.eisen.feature.workout.ActivityRoutine
import io.github.alexanderop.eisen.feature.workout.ActivitySession
import io.github.alexanderop.eisen.feature.workout.WorkoutCalories
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class NutritionWeightCardsTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val today = LocalDate.of(2026, 11, 25)
    private val now = today.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
    private var ids = 0

    private fun food(daysAgo: Long, name: String, kcal: Int, protein: Double = 0.0, carbs: Double? = null, fat: Double? = null) =
        FoodEntry("${ids++}", name = name, kcal = kcal, protein = protein, carbs = carbs, fat = fat, at = now, day = today.minusDays(daysAgo).toString())

    private fun cards(change: (AppState) -> AppState) = progressCards(Model(change(freshState()), now = now, zone = zone)).byKey
    private fun ProgressCard.ago(days: Int) = points[points.lastIndex - days]

    @Test fun everyNutrientNamesTheFoodsOfItsDay() {
        val log = listOf(food(1, "Rice", 300, 5.0, 60.0, 1.0), food(1, "Eggs", 200, 18.0, 0.0, 15.0), food(0, "Skyr", 90, 15.0, 6.0, 0.2))
        val cards = cards { it.copy(foodLog = log) }
        fun foods(key: String, ago: Int) = cards.getValue(key).ago(ago).sources.map { it.label to it.value }
        assertEquals(listOf("Rice" to 300.0, "Eggs" to 200.0), foods("energy", 1))
        assertEquals(listOf("Rice" to 60.0, "Eggs" to 0.0), foods("carbs", 1))
        assertEquals(listOf("Rice" to 1.0, "Eggs" to 15.0), foods("fat", 1))
        assertEquals(listOf("Skyr" to 15.0), foods("protein", 0))
        assertTrue(foods("energy", 2).isEmpty())
    }

    @Test fun anUnknownAmountIsAMinimumAndNeverAZero() {
        val log = listOf(food(1, "Rice", 300, carbs = 60.0), food(1, "Takeaway", 900), food(2, "Takeaway", 900), food(3, "Eggs", 200, carbs = 0.0))
        val card = cards { it.copy(foodLog = log, foodGoal = FoodGoal(carbs = 200)) }.getValue("carbs")
        assertEquals("At least 60 g", card.amountOn(card.ago(1)))
        assertEquals("Partial data · 1 entry without carbs", card.partialNote(card.ago(1)))
        assertNull(card.goalGap(card.ago(1)))
        assertEquals("Not recorded", card.amountOn(card.ago(2)))
        assertEquals("0 g", card.amountOn(card.ago(3)))
        assertNull(card.partialNote(card.ago(3)))
        assertEquals("No entry", card.amountOn(card.ago(4)))
        assertEquals("No entry today", card.summary)
        // Two partial days cannot be judged. The recorded zero can.
        assertEquals(GoalRecord(0, 1, 2), goalRecord(card.points))
        assertEquals("On goal 0 of 1 complete day", card.historyNote(card.points))
    }

    @Test fun aPartialDayOverItsGoalIsStillOver() {
        val log = listOf(food(1, "Rice", 900, carbs = 250.0), food(1, "Takeaway", 900))
        val card = cards { it.copy(foodLog = log, foodGoal = FoodGoal(carbs = 200)) }.getValue("carbs")
        assertEquals("50 g over goal", card.goalGap(card.ago(1)))
    }

    @Test fun caloriesUseTheGoalAndBonusOfTheirOwnDay() {
        val marks = listOf(GoalMark(FIRST_GOAL_DAY, 2_000, GoalDirection.LOSE), GoalMark(today.minusDays(1).toString(), 2_600, GoalDirection.GAIN))
        val ride = ActivitySession("ride", now, ActivityRoutine("Ride", listOf(ActivityBlock("Cycling", 60))),
            calories = WorkoutCalories(today.minusDays(2).toString(), 300, true))
        val log = listOf(food(3, "Day", 1_950), food(2, "Day", 2_300), food(1, "Day", 1_950), food(0, "Day", 500))
        val card = cards {
            it.copy(foodLog = log, foodGoal = FoodGoal(kcal = 2_600), goalMarks = marks,
                weightGoal = it.weightGoal.copy(direction = GoalDirection.GAIN), activitySessions = listOf(ride))
        }.getValue("energy")
        assertEquals(listOf(2_000, 2_300, 2_600, 2_600), card.points.takeLast(4).map { it.food?.goal })
        assertEquals(listOf(true, true, false), card.points.takeLast(4).dropLast(1).map { it.food?.onGoal })
        assertEquals("On goal · 50 kcal under", card.goalGap(card.ago(3)))
        assertEquals("Right on goal", card.goalGap(card.ago(2)))
        assertEquals("650 kcal under goal", card.goalGap(card.ago(1)))
        assertEquals("2,100 kcal under goal so far", card.goalGap(card.ago(0)))
        assertEquals("Goal · 2,000 kcal", card.goalLabel(card.ago(3)))
        assertEquals(2_600, card.goal)
        assertEquals("On goal 2 of 3 logged days", card.historyNote(card.points))
    }

    @Test fun todayAndEmptyDaysStayOutOfTheRecord() {
        val log = listOf(food(4, "Day", 100, 160.0), food(1, "Day", 100, 80.0), food(0, "Day", 100, 170.0))
        val card = cards { it.copy(foodLog = log, foodGoal = FoodGoal(protein = 160)) }.getValue("protein")
        assertEquals(GoalRecord(1, 2, 0), goalRecord(card.points.takeLast(8)))
        assertEquals("Goal reached 1 of 2 logged days", card.historyNote(card.points.takeLast(8)))
        assertTrue("5 days without entries left out." in card.goalRule(card.points.takeLast(8)))
        assertEquals("Goal reached", card.goalGap(card.ago(0)))
        assertEquals("80 g under goal", card.goalGap(card.ago(1)))
        // Macro goals keep no history, so the label does not claim it was the goal of that day.
        assertEquals("Goal · 160 g", card.goalLabel(card.ago(0)))
        assertEquals("Current goal · 160 g", card.goalLabel(card.ago(1)))
    }

    @Test fun carbsAndFatCountWithinTenPercentOfTheGoal() {
        val log = listOf(180.0, 220.0, 179.0, 221.0).mapIndexed { i, carbs -> food(i + 1L, "Day", 100, carbs = carbs) }
        val card = cards { it.copy(foodLog = log, foodGoal = FoodGoal(carbs = 200)) }.getValue("carbs")
        assertEquals(listOf(true, true, false, false), (1..4).map { card.ago(it).food?.onGoal })
    }

    @Test fun withoutAGoalTheAverageLeavesOutTodayAndSaysWhatUnlocksIt() {
        fun note(vararg log: FoodEntry) = cards { it.copy(foodLog = log.toList()) }.getValue("energy").let { it.historyNote(it.points) }
        assertEquals("Log food in your diary to see daily totals.", note())
        assertEquals("Averages start after a full day with complete data.", note(food(0, "Snack", 100)))
        assertEquals("2,000 kcal average · 2 full days logged", note(food(0, "Snack", 100), food(1, "Day", 1_900), food(3, "Day", 2_100)))
    }

    @Test fun eachWeighInKeepsScaleAverageAndTrendApart() {
        val weights = listOf(WeightEntry("2026-11-10", 84.0, now), WeightEntry("2026-11-20", 80.0, now), WeightEntry("2026-11-24", 82.0, now), WeightEntry("2026-11-26", 60.0, now))
        val cards = cards { it.copy(weights = weights) }
        val body = cards.getValue("weight")
        val trend = cards.getValue("weight-trend")
        assertEquals(listOf(WeightReading(84.0, 84.0, 84.0), WeightReading(80.0, 80.0, 83.6), WeightReading(82.0, 81.0, 83.4)), body.points.map { it.weight })
        assertEquals(listOf(84.0, 80.0, 82.0), body.points.map { it.value })
        assertEquals(listOf(84.0, 83.6, 83.4), trend.points.map { it.value })
        assertEquals("Scale 82 kg · Nov 24", body.summary)
        assertEquals("Trend 83.4 kg · Nov 24", trend.summary)
        assertEquals("Scale · −2 kg since Nov 10", body.weightChange(body.points.first(), body.points.last()))
        assertEquals("Trend · −0.6 kg since Nov 10", trend.weightChange(trend.points.first(), trend.points.last()))
        assertNull(body.weightChange(body.points.last(), body.points.last()))
    }

    @Test fun weightsFollowTheUnitOfTheSettings() {
        val card = cards { it.copy(weights = listOf(WeightEntry("2026-11-24", 80.0, now)), settings = it.settings.copy(unit = WeightUnit.LB)) }.getValue("weight-trend")
        assertEquals("Trend 176.4 lb · Nov 24", card.summary)
    }
}
