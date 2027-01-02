package io.github.alexanderop.eisen.feature.progress.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.core.formatNumber
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.food.bodyIn
import io.github.alexanderop.eisen.feature.food.bodyText
import io.github.alexanderop.eisen.feature.food.changeText
import io.github.alexanderop.eisen.feature.food.kcalText
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs

private fun dateLabel(day: Long): String = LocalDate.ofEpochDay(day).format(DateTimeFormatter.ofPattern("MMM d"))

private fun points(days: List<InsightDay>, value: (InsightDay) -> Double?): List<ChartPoint> =
    days.mapNotNull { day -> value(day)?.let { ChartPoint(day.date.toEpochDay(), it) } }

/** Break reference lines at missing estimates/targets instead of quietly interpolating them. */
private fun references(days: List<InsightDay>, id: String, name: String, color: Color, style: LineStyle,
    value: (InsightDay) -> Int?): List<ChartSeries> {
    val result = mutableListOf<ChartSeries>()
    var run = mutableListOf<ChartPoint>()
    fun finish() {
        if (run.isNotEmpty()) result.add(ChartSeries("$id-${result.size}", name, color, run, dots = run.size == 1, style = style))
        run = mutableListOf()
    }
    for (day in days) {
        val n = value(day)
        if (n == null) finish() else run.add(ChartPoint(day.date.toEpochDay(), n.toDouble()))
    }
    finish()
    return result
}

@Composable
internal fun WeightInsightsCharts(model: Model, first: LocalDate, summary: String) {
    val now = LocalDate.parse(today(model))
    val days = remember(model.state, now, first) { weightInsightDays(model, first, now) }
    val times = remember(days) { days.map { it.date.toEpochDay() } }
    var selected by rememberSaveable(first.toEpochDay(), now.toEpochDay()) { mutableStateOf(now.toEpochDay()) }
    val active = days.firstOrNull { it.date.toEpochDay() == selected } ?: days.lastOrNull() ?: return
    val unit = model.settings.unit
    val weekStart = active.date.minusDays(active.date.dayOfWeek.value - 1L)
    val week = remember(model.state, model.health, now, weekStart, model.zone) { weightWeekInsight(model, active.date) }
    val grey = EisenColors.MutedForeground
    val primary = EisenColors.Primary
    val foreground = EisenColors.Foreground
    val warn = EisenColors.Warn
    val scaleName = stringResource(R.string.insights_scale)
    val trendName = stringResource(R.string.insights_trend)
    val intakeName = stringResource(R.string.insights_intake)
    val goalName = stringResource(R.string.insights_goal)
    val burnName = stringResource(R.string.insights_burn)
    val noEntry = stringResource(R.string.insights_not_logged)
    val noEstimate = stringResource(R.string.insights_not_enough_data)
    fun w(kg: Double?) = kg?.let { bodyText(it, unit) } ?: noEntry
    fun k(kcal: Int?) = kcal?.let { "${kcalText(it)} kcal" } ?: noEntry
    val weightLines = remember(days, unit, grey, primary, scaleName, trendName) {
        listOf(ChartSeries("scale", scaleName, grey, points(days) { it.scale?.let { kg -> bodyIn(kg, unit) } }, dots = true),
            ChartSeries("trend", trendName, primary, points(days) { it.trend?.let { kg -> bodyIn(kg, unit) } }))
    }
    val calorieLines = remember(days, primary, foreground, warn, intakeName, goalName, burnName) {
        listOf(ChartSeries("intake", intakeName, primary, points(days) { it.kcal?.toDouble() }, bars = true)) +
            references(days, "goal", goalName, foreground, LineStyle.DASHED) { it.goal } +
            references(days, "burn", burnName, warn, LineStyle.DOTTED) { it.burn }
    }
    val detail = stringResource(R.string.insights_selected_summary, dateLabel(selected), w(active.scale), k(active.kcal))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PeriodNavigation("day", dateLabel(selected), selected < times.last(), { shift ->
            selected = (selected + shift).coerceIn(times.first(), times.last())
        }, previousEnabled = selected > times.first(),
            previousLabel = stringResource(R.string.insights_previous_day), nextLabel = stringResource(R.string.insights_next_day))
        Text(stringResource(R.string.insights_weight_heading, unit.label), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.insights_weight_legend), color = grey, style = MaterialTheme.typography.bodySmall)
        if (weightLines.any { it.points.isNotEmpty() }) TimeChart(weightLines, selected, { it?.let { day -> selected = day } },
            ::formatNumber, ::dateLabel, summary, axisTimes = times, activeDescription = detail)
        else Text(stringResource(R.string.insights_empty_weights), color = grey)
        Text("$scaleName: ${w(active.scale)} · $trendName: ${w(active.trend)}",
            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        HorizontalDivider(color = EisenColors.Border)
        Text(stringResource(R.string.insights_calorie_heading), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.insights_calorie_legend), color = grey, style = MaterialTheme.typography.bodySmall)
        if (calorieLines.any { it.points.isNotEmpty() }) TimeChart(calorieLines, selected, { it?.let { day -> selected = day } },
            { formatNumber(it) }, ::dateLabel, stringResource(R.string.insights_calorie_chart), axisTimes = times,
            zeroBased = true, activeDescription = detail)
        else Text(stringResource(R.string.insights_empty_food), color = grey)
        InsightValue(intakeName, k(active.kcal))
        InsightValue(goalName, k(active.goal))
        InsightValue(burnName, active.burn?.let(::k) ?: noEstimate)
        if (active.date == now) Text(stringResource(R.string.insights_today_partial), color = grey, style = MaterialTheme.typography.bodySmall)
        Text(stringResource(R.string.insights_prior_estimate), color = grey, style = MaterialTheme.typography.bodySmall)
        HorizontalDivider(color = EisenColors.Border)
        WeekInsight(week, unit)
    }
}

@Composable
private fun InsightValue(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, Modifier.weight(1f), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
        Text(value, Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.End, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun WeekInsight(week: WeightWeekInsight, unit: WeightUnit) {
    val unknown = stringResource(R.string.insights_not_enough_data)
    fun change(value: Double?) = value?.let { changeText(it, unit) } ?: unknown
    fun kcal(value: Int?) = value?.let { "${kcalText(it)} kcal" } ?: unknown
    val dates = "${dateLabel(week.start.toEpochDay())} – ${dateLabel(week.end.toEpochDay())}"
    Text(stringResource(R.string.insights_week_heading), style = MaterialTheme.typography.titleLarge)
    Text(dates, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
    InsightValue(stringResource(R.string.insights_scale_change), change(week.scaleChange))
    if (week.firstWeight != null && week.lastWeight != null) {
        Text(stringResource(R.string.insights_weigh_in_span, dateLabel(week.firstWeight.toEpochDay()), dateLabel(week.lastWeight.toEpochDay())),
            color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
    }
    InsightValue(stringResource(R.string.insights_trend_change), change(week.trendChange))
    Text(stringResource(R.string.insights_trend_span), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
    InsightValue(stringResource(R.string.insights_avg_intake), kcal(week.intake))
    InsightValue(stringResource(R.string.insights_avg_goal), kcal(week.goal))
    InsightValue(stringResource(R.string.insights_burn), kcal(week.burn))
    InsightValue(stringResource(R.string.insights_food_coverage), stringResource(R.string.insights_coverage, week.foodDays, week.completed))
    InsightValue(stringResource(R.string.insights_weigh_ins), week.weighIns.toString())
    week.goalGap?.let { gap ->
        Text(stringResource(if (gap > 0) R.string.insights_above_goal else if (gap < 0) R.string.insights_below_goal else R.string.insights_on_goal,
            kcalText(abs(gap))), style = MaterialTheme.typography.bodyMedium)
    }
    fun signed(change: Int) = if (change > 0) "+${kcalText(change)}" else if (change < 0) "−${kcalText(-change)}" else "0"
    week.intakeChange?.let { InsightValue(stringResource(R.string.insights_intake_change), "${signed(it)} kcal") }
    val change = if (week.burn != null && week.earlierBurn != null) week.burn - week.earlierBurn else null
    change?.let { InsightValue(stringResource(R.string.insights_burn_change), "${signed(it)} kcal") }
    week.estimatedGap?.let { InsightValue(stringResource(R.string.insights_estimated_gap), "≈ ${signed(it)} kcal") }
    Text(stringResource(when (week.balance) {
        InsightBalance.DEFICIT -> R.string.insights_deficit
        InsightBalance.SURPLUS -> R.string.insights_surplus
        InsightBalance.NEAR_BALANCE -> R.string.insights_near_balance
        InsightBalance.UNKNOWN -> R.string.insights_unknown_balance
    }), style = MaterialTheme.typography.titleSmall)
    if (week.balanceTrendDiffer) Text(stringResource(R.string.insights_balance_conflict), style = MaterialTheme.typography.bodyMedium)
    if (week.scaleTrendDiffer) Text(stringResource(R.string.insights_fluctuation), style = MaterialTheme.typography.bodyMedium)
    Text(stringResource(R.string.insights_limits), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
    InsightValue(stringResource(R.string.insights_active_days), week.activeDays.toString())
    InsightValue(stringResource(R.string.insights_average_steps), week.steps?.let { stringResource(R.string.insights_steps_coverage, kcalText(it), week.stepDays, week.completed) } ?: stringResource(R.string.insights_not_logged))
}
