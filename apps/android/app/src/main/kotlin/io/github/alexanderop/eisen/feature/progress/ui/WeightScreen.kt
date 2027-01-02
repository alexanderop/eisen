package io.github.alexanderop.eisen.feature.progress.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import io.github.alexanderop.eisen.core.ui.ProgressTrack
import androidx.compose.ui.draw.clip
import io.github.alexanderop.eisen.app.elm.Choice
import io.github.alexanderop.eisen.app.elm.GoalReport
import io.github.alexanderop.eisen.app.elm.Reason
import io.github.alexanderop.eisen.app.elm.Tone
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.LOGGED_DAY_NOTE
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.HistoryRange
import io.github.alexanderop.eisen.app.elm.CardGroup
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.Recap
import io.github.alexanderop.eisen.app.elm.RecapPeriod
import io.github.alexanderop.eisen.app.elm.WeekRow
import io.github.alexanderop.eisen.app.elm.burnSpanText
import io.github.alexanderop.eisen.feature.food.ui.BurnPanel
import io.github.alexanderop.eisen.app.elm.latestReading
import io.github.alexanderop.eisen.app.elm.goalReport
import io.github.alexanderop.eisen.app.elm.today
import io.github.alexanderop.eisen.app.elm.weightChart
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.formatNumber
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.ChoiceGroup
import io.github.alexanderop.eisen.core.ui.largeText
import io.github.alexanderop.eisen.core.ui.ScreenBottom
import io.github.alexanderop.eisen.core.ui.ScreenInset
import io.github.alexanderop.eisen.core.ui.formatDate
import io.github.alexanderop.eisen.core.ui.formatShortDate
import java.util.Locale
import java.time.LocalDate

@Composable
fun WeightScreen(model: Model, dispatch: (Msg) -> Unit, report: Recap, picker: @Composable () -> Unit) {
    var range by rememberSaveable { mutableStateOf(HistoryRange.THREE_MONTHS) }
    var week by rememberSaveable { mutableStateOf(false) }
    var numbers by rememberSaveable { mutableStateOf(false) }
    val localToday = LocalDate.parse(today(model))
    val shortRange = week || range == HistoryRange.MONTH || range == HistoryRange.THREE_MONTHS
    val chart = remember(model.state.weights, model.state.foodLog, model.state.weightGoal, model.state.foodGoal, model.state.settings.unit, range, week, today(model), model.zone) {
        weightChart(model, if (week) 6 else range.days(localToday))
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = ScreenInset).padding(bottom = ScreenBottom),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Section {
            val latest = latestReading(model)
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column {
                    Text(latest?.second ?: "Latest reading", color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
                    Text(latest?.first ?: "No weights yet", style = MaterialTheme.typography.headlineLarge)
                }
                Button(onClick = { dispatch(Msg.Weight.Open()) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.shared_log_weight))
                }
            }
        }
        WeightWhySection(model, dispatch)
        Section {
            val labels = mapOf(
                0 to stringResource(R.string.insights_seven_days),
                1 to HistoryRange.MONTH.label(), 2 to HistoryRange.THREE_MONTHS.label(),
                3 to HistoryRange.YEAR.label(), 4 to HistoryRange.ALL.label(),
            )
            val compact = largeText()
            val choices = listOf(0, 1, 2, 3, 4)
            ChoiceGroup(choices, if (week) 0 else range.ordinal + 1,
                { if (compact) listOf("7d", "1m", "3m", "12m", labels.getValue(4))[it] else labels.getValue(it) },
                { index -> week = index == 0; if (index != 0) range = HistoryRange.entries[index - 1] },
                description = { labels.getValue(it) })
            if (shortRange) TextButton(onClick = { numbers = !numbers }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(if (numbers) R.string.why_hide_numbers else R.string.why_show_numbers))
            }
            val insights = shortRange && numbers
            if (insights) {
                val first = if (week) localToday.minusDays(6) else range.start(localToday) ?: localToday
                WeightInsightsCharts(model, first, chart?.summary?.substringBefore(", dashed:") ?: stringResource(R.string.insights_empty_weights))
            }
            if (chart == null) {
                Text(stringResource(R.string.shared_log_your_weight_on_a_few_mornings_to_see_your_trend), Modifier.padding(top = 12.dp), color = EisenColors.MutedForeground)
                return@Section
            }
            // The future target chart remains available without extending the calorie history into future days.
            // Keep the plan visible when a goal is set, as before. The lifter may hide it for a
            // more compact weight-and-calorie view; a changed goal reveals its new line.
            var projection by rememberSaveable(range, week, chart.plan.lastOrNull()) { mutableStateOf(true) }
            val hasProjection = chart.plan.isNotEmpty() || chart.forecast.isNotEmpty()
            if (insights && hasProjection) {
                TextButton(onClick = { projection = !projection }) {
                    Text(stringResource(if (projection) R.string.insights_hide_projection else R.string.insights_show_projection))
                }
            }
            if (!insights || (hasProjection && projection)) {
                var at by rememberSaveable(range) { mutableStateOf<Long?>(null) }
                val primary = EisenColors.Primary
                val series = remember(chart, primary) {
                    listOf(
                        ChartSeries("weights", "Weights", EisenColors.MutedForeground, chart.weights.map { ChartPoint(it.first, it.second) }, dots = true),
                        ChartSeries("trend", "Trend", primary, chart.trend.map { ChartPoint(it.first, it.second) }),
                        ChartSeries("plan", "Plan", EisenColors.MutedForeground, chart.plan.map { ChartPoint(it.first, it.second) }, style = LineStyle.DASHED),
                        ChartSeries("forecast", "Forecast", EisenColors.Warn, chart.forecast.map { ChartPoint(it.first, it.second) }, style = LineStyle.DOTTED),
                    ).filter { it.points.isNotEmpty() }
                }
                val unit = model.state.settings.unit
                // The day under the crosshair: its weight (if one was logged) and its trend.
                val active = at
                val readout = if (active == null) null else listOfNotNull(
                    formatDate(active),
                    chart.weights.firstOrNull { it.first == active }?.let { "weight ${formatNumber(it.second)} ${unit.label}" },
                    chart.trend.firstOrNull { it.first == active }?.let { "trend ${String.format(Locale.ROOT, "%.1f", it.second)} ${unit.label}" },
                ).joinToString(" · ")
                val chartCaption = if (chart.weights.isEmpty()) stringResource(R.string.shared_history_no_entries) else "Dots: your weights. Line: the trend."
                Text(readout ?: chartCaption, Modifier.padding(top = 12.dp, bottom = 4.dp).semantics { liveRegion = LiveRegionMode.Polite }, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
                TimeChart(
                    series = series,
                    active = at,
                    onActiveChange = { at = it },
                    format = { formatNumber(it) },
                    formatTime = ::formatShortDate,
                    label = chart.summary,
                )
                if (chart.plan.isNotEmpty()) Legend(primary, forecast = chart.forecast.isNotEmpty())
            }
            Stats(
                listOf(
                    Stat("Trend", chart.trendText ?: "–"),
                    Stat("Change", chart.changeText ?: "–", if (chart.changeText == null) "needs a week" else "a week"),
                    Stat("Total", chart.totalText ?: "–", chart.totalSince ?: "needs two weights"),
                ),
            )
        }
        StatList(model, rememberProgressCards(model), dispatch, listOf(CardGroup.WEIGHT, CardGroup.FOOD))
        GoalSection(goalReport(model), dispatch)
        Section {
            SectionHead("Weigh-ins", counted(report.measured.size, "reading"))
            picker()
            val year = report.range.period == RecapPeriod.YEAR
            if (report.measured.isNotEmpty()) {
                Stats(listOf(Stat("Average", report.average ?: "—"), Stat("First to last", report.change ?: "—")))
            }
            Text(
                if (year) "Last weight and first-to-last change each month." else "Change from the day before. Tap a date to log or edit.",
                Modifier.padding(vertical = 12.dp), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium,
            )
            if (year) {
                report.rows.forEach { Reading(it.label, it.weight, it.change, null) }
            } else {
                report.days.forEach { day ->
                    Reading(day.label, day.weight, day.change) { dispatch(Msg.Weight.Open(day.date.toString())) }
                }
            }
        }
        Section {
            SectionHead("Nutrition", report.range.period.label)
            Text(report.food ?: "No food logged for this period.")
            if (report.range.period == RecapPeriod.WEEK) {
                var expanded by rememberSaveable(report.range) { mutableStateOf(false) }
                TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) stringResource(R.string.ui_hide_food_log) else stringResource(R.string.ui_view_food_log)) }
                if (expanded) FoodDays(report, dispatch)
            }
        }
        if (chart != null) Section {
            Text(stringResource(R.string.ui_smoothed_trend), style = MaterialTheme.typography.titleLarge)
            WeekByWeek(chart.weeks, chart.averageText)
        }
        if (chart != null) Section {
            SectionHead("You burn", burnSpanText(chart.burn))
            BurnPanel(model, chart.burn, chart.burnNote)
            Text(LOGGED_DAY_NOTE, Modifier.padding(top = 12.dp), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun Reading(label: String, weight: String?, change: String?, onClick: (() -> Unit)?) {
    HorizontalDivider(color = EisenColors.Border)
    val action = if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)
    Row(
        Modifier.fillMaxWidth().then(action).heightIn(min = 48.dp).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
        Text(label, Modifier.weight(1.3f), style = style)
        Text(weight ?: if (onClick != null) stringResource(R.string.shared_add) else "—", Modifier.weight(1f), fontWeight = FontWeight.Bold,
            style = style, textAlign = TextAlign.End,
            color = if (weight == null && onClick != null) EisenColors.Primary else EisenColors.Foreground)
        Text(change ?: "—", Modifier.weight(1f), style = style, textAlign = TextAlign.End, color = EisenColors.MutedForeground)
    }
}

/** The trend's change in each of the last weeks, newest first, and its average a week since the first weight. */
@Composable
private fun WeekByWeek(weeks: List<WeekRow>, average: String?) {
    if (weeks.isEmpty()) return
    Column(Modifier.padding(top = 16.dp)) {
        HorizontalDivider(color = EisenColors.Border)
        Text(stringResource(R.string.ui_week_by_week), Modifier.padding(top = 12.dp).semantics { heading() }, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        average?.let { Text("On average $it since your first weight.", Modifier.padding(top = 2.dp), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium) }
        for (week in weeks) {
            Row(
                Modifier.fillMaxWidth().padding(top = 10.dp).clearAndSetSemantics { contentDescription = week.label },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(week.title, fontWeight = FontWeight.SemiBold)
                    Text(week.note, color = EisenColors.MutedForeground, fontSize = 12.sp)
                }
                Text(week.change, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/** The legend under the weight chart while a goal draws its plan: trend, plan, forecast, weights. */
@Composable
private fun Legend(trend: androidx.compose.ui.graphics.Color, forecast: Boolean) {
    FlowRow(Modifier.fillMaxWidth().padding(top = 8.dp).clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LegendItem("Trend", trend, LineStyle.SOLID)
        LegendItem("Plan", EisenColors.MutedForeground, LineStyle.DASHED)
        if (forecast) LegendItem("Forecast", EisenColors.Warn, LineStyle.DOTTED)
        LegendItem("Weights", EisenColors.MutedForeground, null)
    }
}

@Composable
private fun LegendItem(name: String, color: androidx.compose.ui.graphics.Color, style: LineStyle?) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        androidx.compose.foundation.Canvas(Modifier.size(width = 16.dp, height = 8.dp)) {
            val y = size.height / 2
            when (style) {
                null -> drawCircle(color, 3.dp.toPx(), androidx.compose.ui.geometry.Offset(size.width / 2, y))
                else -> drawLine(
                    color, androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(size.width, y),
                    strokeWidth = (if (style == LineStyle.DOTTED) 3 else 2).dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    pathEffect = when (style) {
                        LineStyle.SOLID -> null
                        LineStyle.DASHED -> androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
                        LineStyle.DOTTED -> androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(0.1f, 5.dp.toPx()))
                    },
                )
            }
        }
        Text(name, color = EisenColors.MutedForeground, fontSize = 12.sp)
    }
}

@Composable
private fun toneColor(tone: Tone): androidx.compose.ui.graphics.Color = when (tone) {
    Tone.GOOD -> EisenColors.Foreground
    Tone.WARN -> EisenColors.Warn
    Tone.UNSURE -> EisenColors.MutedForeground
}

/**
 * The goal on Progress › Body: without one, what it is for and "Set a weight goal". With one, the goal card (its
 * status, the way done and the forecast), the card that says why it is ahead or behind, and when it is late the two
 * ways back. "Change weight goal" under all of it.
 */
@Composable
private fun GoalSection(report: GoalReport?, dispatch: (Msg) -> Unit) {
    Section {
        Text(stringResource(R.string.shared_goal), Modifier.semantics { heading() }, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
        if (report == null) {
            Text(stringResource(R.string.ui_pick_a_weight_and_a_day_to_reach_it_by_and_follow_how_far_you_are), Modifier.padding(top = 4.dp, bottom = 12.dp), color = EisenColors.MutedForeground)
        } else {
            Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp).clearAndSetSemantics { contentDescription = report.label }, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.Bottom) {
                    Text(report.title, style = MaterialTheme.typography.headlineSmall)
                    Text(report.status, color = toneColor(report.tone), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
                val fraction = report.fraction
                if (fraction != null) {
                    ProgressTrack(fraction, height = 8.dp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(report.way.orEmpty(), Modifier.weight(1f), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
                        Text(report.percent.orEmpty(), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
                    }
                } else {
                    Text(stringResource(R.string.ui_log_a_weight_to_see_your_progress), color = EisenColors.MutedForeground)
                }
                if (report.forecast != null) {
                    HorizontalDivider(color = EisenColors.Border)
                    Text(report.forecastHead.orEmpty(), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
                    Text(report.forecast, style = MaterialTheme.typography.headlineSmall)
                    report.forecastNote?.let { Text(it, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium) }
                }
            }
            if (report.reasons.isNotEmpty()) {
                HorizontalDivider(color = EisenColors.Border)
                Text(report.whyHead.orEmpty(), Modifier.padding(top = 12.dp, bottom = 4.dp).semantics { heading() }, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                for (reason in report.reasons) ReasonRow(reason)
            }
            if (report.keep != null || report.move != null) {
                Text(stringResource(R.string.ui_pick_one), Modifier.padding(top = 12.dp, bottom = 8.dp).semantics { heading() }, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                report.keep?.let { ChoiceButton(it, primary = true) { dispatch(Msg.Weight.CatchUp) } }
                report.move?.let { ChoiceButton(it, primary = report.keep == null) { dispatch(Msg.Weight.MoveDay) } }
            }
            if (report.logToday) {
                Button(onClick = { dispatch(Msg.Weight.Open()) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 52.dp)) {
                    Text(stringResource(R.string.ui_log_today_s_weight), fontWeight = FontWeight.Bold)
                }
            }
        }
        OutlinedButton(onClick = { dispatch(Msg.Weight.OpenTarget) }, modifier = Modifier.padding(top = 12.dp).heightIn(min = 48.dp)) {
            Text(if (report == null) stringResource(R.string.ui_set_a_weight_goal) else stringResource(R.string.ui_change_weight_goal))
        }
    }
}

@Composable
private fun ReasonRow(reason: Reason) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Text(
            reason.tag,
            Modifier.widthIn(min = 64.dp).clip(RoundedCornerShape(8.dp)).background(EisenColors.Muted).padding(horizontal = 8.dp, vertical = 5.dp),
            color = if (reason.good) EisenColors.Primary else EisenColors.Warn,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(reason.title, fontWeight = FontWeight.Medium, fontSize = 15.sp)
            Text(reason.detail, color = EisenColors.MutedForeground, fontSize = 13.sp)
        }
    }
}

@Composable
private fun ChoiceButton(choice: Choice, primary: Boolean, onClick: () -> Unit) {
    val colors = if (primary) ButtonDefaults.buttonColors() else ButtonDefaults.outlinedButtonColors(contentColor = EisenColors.Foreground)
    val content: @Composable RowScope.() -> Unit = {
        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(choice.title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(choice.detail, fontSize = 13.sp)
        }
    }
    val modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).heightIn(min = 56.dp)
    val shape = RoundedCornerShape(18.dp)
    if (primary) Button(onClick = onClick, modifier = modifier, shape = shape, colors = colors, content = content)
    else OutlinedButton(onClick = onClick, modifier = modifier, shape = shape, colors = colors, border = androidx.compose.foundation.BorderStroke(1.dp, EisenColors.Border), content = content)
}
