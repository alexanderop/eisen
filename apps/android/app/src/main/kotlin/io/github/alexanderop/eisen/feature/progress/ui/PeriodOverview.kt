package io.github.alexanderop.eisen.feature.progress.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import io.github.alexanderop.eisen.core.ui.LeadingIcon
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.ProgressOverview
import io.github.alexanderop.eisen.app.elm.Recap
import io.github.alexanderop.eisen.app.elm.RecapPeriod
import io.github.alexanderop.eisen.app.elm.progressOverview
import io.github.alexanderop.eisen.app.elm.recapTime
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.Icons
import io.github.alexanderop.eisen.core.ui.ScreenInset
import io.github.alexanderop.eisen.core.ui.largeText
import kotlin.math.abs

@Composable
internal fun PeriodOverview(model: Model, report: Recap, picker: @Composable () -> Unit) {
    val overview = remember(model.state, model.zone, report) { progressOverview(model, report.range) }
    val before = overview.previous
    var expanded by rememberSaveable(report.range.fileStem) { mutableStateOf(false) }
    Section(Modifier.padding(horizontal = ScreenInset)) {
        picker()
        if (report.empty) {
            Text(stringResource(R.string.ui_no_entries_in_this_period), style = MaterialTheme.typography.titleMedium)
            if (before.sessions > 0) Text("Previous ${report.range.period.label.lowercase()} · ${counted(before.sessions, "session")} · ${recapTime(before.seconds)}",
                color = EisenColors.MutedForeground)
        } else {
            if (report.sessions > 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LeadingIcon(Icons.Timer, EisenColors.MutedForeground)
                    Text(stringResource(R.string.ui_time_trained), style = MaterialTheme.typography.labelLarge, color = EisenColors.MutedForeground)
                }
                Text(recapTime(report.seconds), style = MaterialTheme.typography.headlineLarge, color = EisenColors.Primary)
                if (before.sessions > 0) {
                    val difference = report.seconds - before.seconds
                    val comparison = when {
                        difference > 0 -> "${recapTime(difference)} more than"
                        difference < 0 -> "${recapTime(abs(difference))} less than"
                        else -> "Same time as"
                    }
                    Text("$comparison ${before.range.dates}",
                        style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground)
                }
                TrainingBars(report)
                FlowRow(
                    Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    maxItemsInEachRow = if (largeText()) 2 else 3,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for ((name, value) in listOf("Sessions" to report.sessions, "Active days" to report.activeDays, "New records" to overview.records.size)) {
                        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                            Text(name, style = MaterialTheme.typography.bodySmall, color = EisenColors.MutedForeground)
                            Text(value.toString(), style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
            }
            report.lifting?.let { Detail(it) }
            report.distance?.let { Detail("$it logged") }
            report.average?.let { Detail(listOfNotNull("Average $it", report.change?.let { change -> "$change first to last" }).joinToString(" · ")) }
            report.food?.let { Detail(it) }
        }
        if (overview.goals.isNotEmpty()) {
            Heading(stringResource(R.string.shared_weekly_goals))
            for (goal in overview.goals) {
                val name = if (goal.label == "Workouts" && goal.unit.isEmpty()) "Sessions" else goal.label
                Meter(name, "${goal.done} / ${goal.target}${goal.unit}", goal.done.toFloat() / goal.target)
            }
        }
        if (report.sessions > 0) {
            TextButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(if (expanded) stringResource(R.string.ui_hide_breakdown) else stringResource(R.string.ui_show_breakdown))
                Icon(if (expanded) Icons.ChevronUp else Icons.ChevronDown, null)
            }
            if (expanded) Breakdown(report, overview)
        }
    }
}

@Composable
private fun TrainingBars(report: Recap) {
    val peak = report.rows.maxOf { it.seconds }
    if (peak == 0L) return
    val summary = report.rows.joinToString(", ") { "${it.label} ${recapTime(it.seconds)}" }
    Column(Modifier.padding(top = 12.dp).clearAndSetSemantics { contentDescription = summary }) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (row in report.rows) {
                Box(Modifier.weight(1f).height(72.dp).clip(RoundedCornerShape(8.dp)).background(EisenColors.Muted),
                    contentAlignment = Alignment.BottomCenter) {
                    if (row.seconds > 0) {
                        Box(Modifier.fillMaxWidth().fillMaxHeight((row.seconds.toFloat() / peak).coerceAtLeast(0.06f))
                            .background(EisenColors.Primary, RoundedCornerShape(8.dp)))
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(report.rows.first().label, style = MaterialTheme.typography.bodySmall, color = EisenColors.MutedForeground)
            if (report.rows.size > 1) Text(report.rows.last().label, style = MaterialTheme.typography.bodySmall, color = EisenColors.MutedForeground)
        }
    }
}

@Composable
private fun Breakdown(report: Recap, overview: ProgressOverview) {
    val before = overview.previous
    Heading("Training mix")
    Detail(report.summary.take(3).joinToString(" · "))
    if (report.reps > 0) Detail(if (report.reps == 1L) "1 rep" else "${report.reps} reps")
    report.sports.forEach { (name, time) ->
        Meter(name, recapTime(time), time.toFloat() / report.seconds.coerceAtLeast(1L))
    }
    if (before.sessions > 0) {
        Heading("Previous ${report.range.period.label.lowercase()}")
        Detail(before.range.dates)
        Detail("${counted(before.sessions, "session")} · ${counted(before.activeDays, "active day")} · ${recapTime(before.seconds)}")
        before.lifting?.let { Detail(it) }
        before.distance?.let { Detail(it) }
    }
    if (overview.records.isNotEmpty()) {
        Heading("Personal bests")
        var showAll by rememberSaveable(report.range.fileStem) { mutableStateOf(false) }
        val records = if (showAll) overview.records else overview.records.take(3)
        records.forEach { Detail("${it.date} · ${it.name} · ${it.result}") }
        if (overview.records.size > 3) {
            TextButton(onClick = { showAll = !showAll }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (showAll) stringResource(R.string.ui_show_fewer_records) else "Show all ${overview.records.size} records")
            }
        }
    }
    Heading(when (report.range.period) {
        RecapPeriod.WEEK -> "By day"
        RecapPeriod.MONTH -> "By week"
        RecapPeriod.YEAR -> "By month"
    })
    for (row in report.rows) {
        Detail("${row.label} · ${counted(row.sessions, "session")} · ${recapTime(row.seconds)}")
    }
}

@Composable
private fun Heading(label: String) {
    HorizontalDivider(Modifier.padding(vertical = 12.dp), color = EisenColors.Border)
    Text(label, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun Detail(text: String) {
    Text(text, Modifier.padding(vertical = 3.dp), style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun Meter(label: String, value: String, fraction: Float) {
    Column(Modifier.fillMaxWidth().padding(top = 10.dp).semantics(mergeDescendants = true) {}) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
        }
        Box(Modifier.fillMaxWidth().padding(top = 5.dp).height(7.dp).background(EisenColors.Muted, RoundedCornerShape(4.dp))) {
            Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().background(EisenColors.Primary, RoundedCornerShape(4.dp)))
        }
    }
}
