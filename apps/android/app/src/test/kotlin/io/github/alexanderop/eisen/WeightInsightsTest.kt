package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.feature.food.*
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class WeightInsightsTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val now = LocalDate.of(2027, 1, 2)
    private val monday = LocalDate.of(2026, 12, 28)
    private val time = now.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
    private fun food(day: LocalDate, kcal: Int) = FoodEntry(day.toString(), name = "Logged food", kcal = kcal, at = time, day = day.toString())
    private fun weight(day: LocalDate, kg: Double) = WeightEntry(day.toString(), kg, time)
    private val baseline = (1L..29L).map { monday.minusDays(it) }
    private fun model(kcal: Int = 2500, omit: LocalDate? = null, weightCount: Int = 29): Model {
        val pastFood = baseline.map { food(it, 3000) }
        val pastWeights = baseline.take(weightCount).map { weight(it, 100.0) }
        val week = (0L..5L).map { monday.plusDays(it) }
        return Model(freshState().copy(
            foodLog = pastFood + week.filter { it != omit }.map { food(it, if (it == now) 200 else kcal) } + food(now.plusDays(1), 9000),
            weights = pastWeights + listOf(weight(monday, 100.0), weight(now, 101.0), weight(now.plusDays(1), 150.0)),
            foodGoal = FoodGoal(kcal = 2400),
            goalMarks = listOf(GoalMark(FIRST_GOAL_DAY, 2400, GoalDirection.LOSE),
                GoalMark(monday.plusDays(2).toString(), 2600, GoalDirection.LOSE)),
            dailySteps = mapOf(monday.toString() to 0, monday.plusDays(1).toString() to 8000, now.toString() to 9999),
        ), now = time, zone = zone)
    }

    @Test fun daysAreCalendarAlignedAndDoNotInventReadings() {
        val days = weightInsightDays(model(omit = monday.plusDays(1)), monday, now.plusDays(1))
        assertEquals(6, days.size)
        assertEquals(monday, days.first().date)
        assertEquals(now, days.last().date)
        assertNull(days[1].scale)
        assertNull(days[1].trend)
        assertNull(days[1].kcal)
        assertEquals(listOf(2400, 2400, 2600, 2600, 2600, 2600), days.map { it.goal })
        assertTrue(days.all { it.burn == 3000 })
    }

    @Test fun weeklyEstimateUsesOnlyTheEarlierWeeksAndTodayIsNotFinished() {
        val report = weightWeekInsight(model(), now)
        assertEquals(monday, report.start)
        assertEquals(now, report.end)
        assertEquals(5, report.elapsedDays)
        assertEquals(5, report.foodDays)
        assertEquals(2500, report.intake)
        assertEquals(2520, report.goal)
        assertEquals(-20, report.goalGap)
        assertEquals(-500, report.intakeChange)
        assertEquals(-500, report.estimatedGap)
        assertEquals(3000, report.burn)
        assertEquals(InsightBalance.DEFICIT, report.balance)
        assertEquals(1.0, report.scaleChange ?: 0.0, 1e-8)
        assertEquals(0.1, report.trendChange ?: 0.0, 1e-8)
        assertTrue(report.scaleTrendDiffer)
        assertTrue(report.balanceTrendDiffer)
        assertFalse(weightWeekInsight(model(kcal = 4000), now).balanceTrendDiffer)
        assertEquals(4000, report.steps)
        assertEquals(2, report.stepDays)
        // The current week's outcome does not move the previous-window estimate.
        assertEquals(report.burn, weightWeekInsight(model(kcal = 4000), now).burn)
        assertEquals(InsightBalance.SURPLUS, weightWeekInsight(model(kcal = 4000), now).balance)
    }

    @Test fun missingFoodAndThinHistoryDoNotProduceAnEnergyVerdict() {
        val sparse = weightWeekInsight(model(omit = monday.plusDays(2)), now)
        assertEquals(4, sparse.foodDays)
        assertEquals(2500, sparse.intake)
        assertEquals(InsightBalance.UNKNOWN, sparse.balance)
        assertNull(sparse.intakeChange)
        assertNull(sparse.estimatedGap)
        val learning = weightWeekInsight(model(weightCount = 3), now)
        assertNull(learning.burn)
        assertEquals(InsightBalance.UNKNOWN, learning.balance)
        val empty = weightWeekInsight(Model(freshState(), now = time, zone = zone), now)
        assertNull(empty.scaleChange)
        assertNull(empty.trendChange)
        assertNull(empty.intake)
        assertNull(empty.steps)
    }

    @Test fun historicalWeekDoesNotUseLaterEntriesAndSpansYearBoundary() {
        val old = weightWeekInsight(model(), monday.minusDays(1))
        assertEquals(monday.minusWeeks(1), old.start)
        assertEquals(monday.minusDays(1), old.end)
        assertEquals(7, old.elapsedDays)
        assertEquals(3000, old.intake)
        assertEquals(old.intake, weightWeekInsight(model(kcal = 4000), monday.minusDays(1)).intake)
    }

    @Test fun weeklyTrendUsesTheSameCalendarBaselineAsWeeklyHistory() {
        val seeded = model()
        val state = seeded.state.copy(weights = listOf(
            weight(monday.minusDays(1), 100.0), weight(monday, 103.0), weight(now, 98.3),
        ))
        val report = weightWeekInsight(seeded.copy(state = state), now)
        val history = weeklyChanges(state.weights, now.toString()).first { it.week == monday.toString() }
        assertEquals(-4.7, report.scaleChange ?: 0.0, 1e-8)
        assertEquals(0.1, history.kg, 1e-8)
        assertEquals(history.kg, report.trendChange ?: 0.0, 1e-8)
    }

    @Test fun aRecordedZeroIsNotAMissingDay() {
        val days = weightInsightDays(model(kcal = 0), monday, now)
        assertEquals(0, days.first().kcal)
        assertEquals(5, weightWeekInsight(model(kcal = 0), now).foodDays)
    }
}
