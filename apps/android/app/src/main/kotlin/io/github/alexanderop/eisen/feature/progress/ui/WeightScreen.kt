package io.github.alexanderop.eisen.feature.progress.ui

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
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
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.Recap
import io.github.alexanderop.eisen.app.elm.RecapPeriod
import io.github.alexanderop.eisen.app.elm.WeekRow
import io.github.alexanderop.eisen.app.elm.latestReading
import io.github.alexanderop.eisen.app.elm.targetCard
import io.github.alexanderop.eisen.app.elm.today
import io.github.alexanderop.eisen.app.elm.weightChart
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.formatNumber
import io.github.alexanderop.eisen.core.ui.ChoiceGroup
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.ScreenBottom
import io.github.alexanderop.eisen.core.ui.ScreenInset
import io.github.alexanderop.eisen.core.ui.formatDate
import io.github.alexanderop.eisen.core.ui.formatShortDate
import java.util.Locale

@Composable
fun WeightScreen(model: Model, dispatch: (Msg) -> Unit, report: Recap, picker: @Composable () -> Unit) {
    var range by rememberSaveable { mutableStateOf(Range.THREE_MONTHS) }
    val chart = remember(model.state.weights, model.state.foodLog, model.state.settings.unit, range, today(model), model.zone) {
        weightChart(model, range.days)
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
                    Text("Log weight")
                }
            }
            if (chart == null) {
                Text("Log your weight on a few mornings to see your trend.", Modifier.padding(top = 12.dp), color = EisenColors.MutedForeground)
                return@Section
            }
            HorizontalDivider(Modifier.padding(vertical = 14.dp), color = EisenColors.Border)
            ChoiceGroup(Range.entries, range, { it.label }, { range = it }, fontSize = 14.sp)
            var at by rememberSaveable(range) { mutableStateOf<Long?>(null) }
            val primary = EisenColors.Primary
            val series = remember(chart, primary) {
                listOf(
                    ChartSeries("weights", "Weights", EisenColors.MutedForeground, chart.weights.map { ChartPoint(it.first, it.second) }, dots = true),
                    ChartSeries("trend", "Trend", primary, chart.trend.map { ChartPoint(it.first, it.second) }),
                )
            }
            val unit = model.state.settings.unit
            // The day under the crosshair: its weight (if one was logged) and its trend.
            val active = at
            val readout = if (active == null) null else listOfNotNull(
                formatDate(active),
                chart.weights.firstOrNull { it.first == active }?.let { "weight ${formatNumber(it.second)} ${unit.label}" },
                chart.trend.firstOrNull { it.first == active }?.let { "trend ${String.format(Locale.ROOT, "%.1f", it.second)} ${unit.label}" },
            ).joinToString(" · ")
            Text(readout ?: "Dots: your weights. Line: the trend.", Modifier.padding(top = 12.dp, bottom = 4.dp).semantics { liveRegion = LiveRegionMode.Polite }, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
            TimeChart(
                series = series,
                active = at,
                onActiveChange = { at = it },
                format = { formatNumber(it) },
                formatTime = ::formatShortDate,
                label = chart.summary,
            )
            Stats(
                listOf(
                    Stat("Trend", chart.trendText ?: "–"),
                    Stat("Change", chart.changeText ?: "–", if (chart.changeText == null) "needs a week" else "a week"),
                    Stat("Total", chart.totalText ?: "–", chart.totalSince ?: "needs two weights"),
                ),
            )
        }
        Section {
            val goal = targetCard(model)
            Text("Goal", Modifier.semantics { heading() }, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
            if (goal == null) {
                Text("Pick a weight and a day to reach it by, and follow how far you are.", Modifier.padding(top = 4.dp, bottom = 12.dp), color = EisenColors.MutedForeground)
            } else {
                Column(Modifier.fillMaxWidth().padding(bottom = 12.dp).clearAndSetSemantics { contentDescription = goal.label }) {
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.Bottom) {
                        Text(goal.title, style = MaterialTheme.typography.headlineSmall)
                        goal.percent?.let { Text(it, style = MaterialTheme.typography.titleLarge, color = EisenColors.Primary) }
                    }
                    val fraction = goal.fraction
                    if (fraction == null) {
                        Text("Log a weight to see your progress.", Modifier.padding(top = 4.dp), color = EisenColors.MutedForeground)
                    } else {
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp).height(10.dp),
                            color = EisenColors.Primary,
                            trackColor = EisenColors.Border,
                            drawStopIndicator = {},
                        )
                        for (line in listOfNotNull(goal.way, goal.left, listOfNotNull(goal.pace, goal.line).joinToString(" · ").ifEmpty { null })) {
                            Text(line, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            OutlinedButton(onClick = { dispatch(Msg.Weight.OpenTarget) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (goal == null) "Set a weight goal" else "Change weight goal")
            }
        }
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
        if (chart != null) Section {
            Text("Smoothed trend", style = MaterialTheme.typography.titleLarge)
            WeekByWeek(chart.weeks, chart.averageText)
            Stats(listOf(Stat("You burn", chart.burnValue, chart.burnUnit)))
            chart.burnNote?.let { Text(it, Modifier.padding(top = 8.dp), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium) }
            Text(LOGGED_DAY_NOTE, Modifier.padding(top = 8.dp), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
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
        Text(weight ?: if (onClick != null) "Add" else "—", Modifier.weight(1f), fontWeight = FontWeight.Bold,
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
        Text("Week by week", Modifier.padding(top = 12.dp).semantics { heading() }, fontWeight = FontWeight.Bold, fontSize = 15.sp)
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
