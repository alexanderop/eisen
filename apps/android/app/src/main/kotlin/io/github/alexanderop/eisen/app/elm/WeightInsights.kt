package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.food.Estimate
import io.github.alexanderop.eisen.feature.food.bodyIn
import io.github.alexanderop.eisen.feature.food.bodyText
import io.github.alexanderop.eisen.feature.food.changeText
import io.github.alexanderop.eisen.feature.food.kcalText
import io.github.alexanderop.eisen.feature.food.estimate
import io.github.alexanderop.eisen.feature.food.roundKcal
import io.github.alexanderop.eisen.feature.food.roundToStep
import io.github.alexanderop.eisen.feature.food.weeklyChanges
import java.time.LocalDate
import kotlin.math.abs

/** Calendar days, including days with no log. All weights are kg until presented in the settings unit. */
data class InsightDay(
    val date: LocalDate, val scale: Double?, val trend: Double?, val kcal: Int?, val goal: Int?, val burn: Int?,
)

private fun monday(date: LocalDate) = date.minusDays(date.dayOfWeek.value - 1L)

/**
 * Freeze the energy estimate at the start of each week. A week's own weight change must not be used
 * to explain that very change. Require a full 21-day window, food on at least 18 days and the existing
 * estimator's weigh-in quality check. This is a conservative display gate, not a validated accuracy bound.
 */
private fun priorBurn(model: Model, first: LocalDate): Int? =
    (estimate(model.state.foodLog, model.state.weights, first.minusDays(1).toString()) as? Estimate.Ready)
        ?.takeIf { it.note == null && it.span == 21 && it.days >= 18 }?.kcal

fun weightInsightDays(model: Model, first: LocalDate, last: LocalDate): List<InsightDay> {
    val end = minOf(last, LocalDate.parse(today(model)))
    val trend = trendToday(model).associateBy { it.day }
    val food = model.state.foodLog.groupBy { it.day }.mapValues { (_, entries) -> entries.sumOf { it.kcal } }
    val burns = mutableMapOf<LocalDate, Int?>()
    return generateSequence(first) { it.plusDays(1) }.takeWhile { it <= end }.map { date ->
        val day = date.toString()
        val reading = trend[day]
        val week = monday(date)
        if (!burns.containsKey(week)) burns[week] = priorBurn(model, week)
        // No fabricated scale readings or trend samples on unweighed days.
        InsightDay(date, reading?.weight, reading?.trend?.takeIf { reading.weight != null }, food[day],
            goalOfDay(model.state, day).first, burns[week])
    }.toList()
}

enum class InsightBalance { UNKNOWN, DEFICIT, SURPLUS, NEAR_BALANCE }

data class WeightWeekInsight(
    val start: LocalDate, val end: LocalDate, val elapsedDays: Int, val foodDays: Int, val weighIns: Int,
    val scaleChange: Double?, val trendChange: Double?, val firstWeight: LocalDate?, val lastWeight: LocalDate?,
    val intake: Int?, val goal: Int?, val earlierIntake: Int?, val burn: Int?, val earlierBurn: Int?, val balance: InsightBalance,
    val steps: Int?, val stepDays: Int, val activeDays: Int,
) {
    val goalGap get() = if (goal != null && intake != null) intake - goal else null
    val intakeChange get() = if (earlierIntake != null && intake != null) intake - earlierIntake else null
    val estimatedGap get() = if (balance != InsightBalance.UNKNOWN && intake != null && burn != null)
        roundToStep((intake - burn).toDouble(), 50) else null
    val balanceTrendDiffer get() = trendChange != null && (
        (balance == InsightBalance.DEFICIT && trendChange > 0.05) ||
            (balance == InsightBalance.SURPLUS && trendChange < -0.05))
    val scaleTrendDiffer get() = scaleChange != null && trendChange != null &&
        (abs(scaleChange - trendChange) >= 0.3 || (abs(scaleChange) >= 0.1 && scaleChange * trendChange < 0))
}

/** Use the selected calendar week, not the selected chart's arbitrary rolling window. Today's food
 * is still being logged; do not turn it into a completed day or a deficit. */
fun weightWeekInsight(model: Model, selected: LocalDate): WeightWeekInsight {
    val now = LocalDate.parse(today(model))
    val first = monday(minOf(selected, now))
    val end = minOf(first.plusDays(6), now)
    val days = weightInsightDays(model, first, end)
    val finished = days.filter { it.date < now }
    val logged = finished.filter { it.kcal != null }
    val weights = days.filter { it.scale != null }
    val a = weights.firstOrNull()
    val b = weights.lastOrNull()?.takeIf { it.date != a?.date }
    // Same calendar baseline as WeekByWeek. The raw scale comparison still uses two actual readings.
    // With fewer than two in-week readings, do not draw a conclusion from a carried trend.
    val weeklyTrend = if (b == null) null else weeklyChanges(model.state.weights, end.toString())
        .firstOrNull { it.week == first.toString() }?.kg
    val intake = logged.takeIf { it.isNotEmpty() }?.let { roundKcal(it.mapNotNull(InsightDay::kcal).average()) }
    val goals = logged.mapNotNull { it.goal }
    val goal = goals.takeIf { logged.isNotEmpty() && it.size == logged.size }?.let { roundKcal(it.average()) }
    val burn = days.firstOrNull()?.burn
    val prior = priorBurn(model, first.minusWeeks(1))
    // Compare the same completed weekdays, not a partial current week with seven prior days.
    val previousFood = if (finished.isNotEmpty() && logged.size == finished.size)
        weightInsightDays(model, first.minusWeeks(1), finished.last().date.minusWeeks(1)).mapNotNull { it.kcal } else emptyList()
    val previousIntake = previousFood.takeIf { it.isNotEmpty() && it.size == finished.size }?.let { roundKcal(it.average()) }
    val balance = if (intake == null || burn == null || finished.size < 3 || logged.size != finished.size) InsightBalance.UNKNOWN
    else when {
        intake < burn - 100 -> InsightBalance.DEFICIT
        intake > burn + 100 -> InsightBalance.SURPLUS
        else -> InsightBalance.NEAR_BALANCE
    }
    val steps = finished.mapNotNull { model.stepTotal(it.date.toString()) }
    val report = recap(model, RecapRange(RecapPeriod.WEEK, first, end))
    return WeightWeekInsight(first, end, finished.size, logged.size, weights.size,
        if (a?.scale != null && b?.scale != null) b.scale - a.scale else null,
        weeklyTrend,
        a?.date, b?.date, intake, goal, previousIntake, burn, prior, balance,
        steps.takeIf { it.isNotEmpty() }?.let { roundKcal(it.average()) }, steps.size, report.activeDays)
}


// Use the food feature's established unit and number formatting through the app layer.
// Progress UI does not depend on the food domain directly.
fun insightWeightIn(kg: Double, unit: WeightUnit): Double = bodyIn(kg, unit)
fun insightWeightText(kg: Double, unit: WeightUnit): String = bodyText(kg, unit)
fun insightWeightChangeText(kg: Double, unit: WeightUnit): String = changeText(kg, unit)
fun insightKcalText(kcal: Int): String = kcalText(kcal)
