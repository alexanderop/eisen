package io.github.alexanderop.eisen.feature.progress.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.*
import io.github.alexanderop.eisen.core.ui.*
import kotlin.math.roundToInt

@Composable
internal fun MuscleDetail(groups: List<MuscleWork>, report: MuscleReport, lastTrained: Boolean, dispatch: (Msg) -> Unit) {
    val period = report.period
    var chosenMode by rememberSaveable { mutableStateOf<MapMode?>(null) }
    val mode = chosenMode ?: if (lastTrained) MapMode.RECENT else report.defaultMode
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var broad by rememberSaveable { mutableStateOf(false) }
    var fromList by rememberSaveable { mutableStateOf(false) }
    val pick = rememberToggle(selected) { selected = it }
    val heat = report.heat(mode)
    val sum = groups.sumOf { it.sets }
    val total = groups.count { it.sets > 0 }
    val selectedGroup = groups.find { it.name == selected }
    val muscle = report.rows.find { !broad && it.muscle.label == selected }
    val changePeriod = { option: MusclePeriod -> dispatch(Msg.Home.SelectMusclePeriod(option)) }
    if (largeText()) FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (option in MusclePeriod.entries) FilterChip(period == option, { changePeriod(option) }, { Text(option.label) })
    } else ChoiceGroup(MusclePeriod.entries, period, { it.label }, changePeriod)
    when {
        muscle != null -> Headline(muscle.muscle.label, muscle.amount, null, muscle.effort + " · " + muscle.recency)
        selectedGroup != null -> Headline(selectedGroup.name, counted(selectedGroup.sets, "set"), null,
            "${percentOf(selectedGroup.sets, sum)}% of all sets · ${selectedGroup.recency}")
        mode == MapMode.RECENT -> Headline("Trained in the ${period.title.lowercase()}", "$total of ${groups.size}", "groups")
        else -> Headline(period.title, counted(sum, "set"), null, "$total of ${groups.size} groups trained")
    }
    if (largeText()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (option in MapMode.entries) FilterChip(mode == option, { chosenMode = option }, { Text(option.label) })
    } else ChoiceGroup(MapMode.entries, mode, { if (it == MapMode.RECENT) "Recency" else it.label }, { chosenMode = it })
    val description = report.rows.joinToString { "${it.muscle.label} ${it.reading(mode)}" }
    MuscleMap(heat, selected, { broad = false; fromList = false; pick(it) }, "${period.title} · ${mode.label} · $description")
    when (mode) {
        MapMode.USUAL -> {
            HeatLegend("No sets", "Usual or target")
            Caption("Average sets per week against your weekly target or the four weeks before this period. Stripes mean no baseline.")
        }
        MapMode.EFFORT -> {
            HeatLegend("0 hard sets", "${report.hardScale} hard sets")
            Caption("Direct sets with 0–2 reps in reserve (RIR). Stripes mean no ratings.")
        }
        MapMode.RECENT -> {
            HeatLegend("${period.days}+ days ago", stringResource(R.string.shared_today))
            Caption("Includes assisting sets. Stripes mean never logged.")
        }
        MapMode.SETS -> {
            HeatLegend("No sets", "Most sets")
            Caption("Each direct set counts once. Major assisting muscles get half a set. These are estimates.")
        }
    }
    if (muscle != null && !fromList) MuscleStory(muscle, dispatch)
    if (selected == null) {
        if (sum == 0) EmptyPanel("No sets in the ${period.title.lowercase()}", "Log a working set in a workout and its muscle group lights up here.")
        else if (mode == MapMode.USUAL) report.note?.let { Badge(it, EisenColors.Primary) }
        if (mode == MapMode.USUAL && report.defaultMode == MapMode.SETS)
            Caption("Comparisons need four weeks of earlier history or a weekly target.")
        if (mode == MapMode.EFFORT && report.rows.none { it.rated > 0 }) Caption("Rate your sets during rest to see effort here.")
    }
    InsightSection("By muscle")
    Caption("Tap a muscle for exercises, progress and weekly targets.")
    Column(Modifier.selectableGroup()) {
        for (row in report.rows) {
            val name = row.muscle.label
            val fraction = heat[name]
            PickRow(!broad && selected == name, { broad = false; fromList = true; pick(name) },
                fraction?.let { heatColor(it) } ?: EisenColors.MutedForeground, name,
                row.reading(mode), when (mode) {
                    MapMode.USUAL -> row.baseline
                    MapMode.SETS -> row.recency
                    MapMode.RECENT -> report.date(row.ago)
                    MapMode.EFFORT -> null
                },
                fraction, hollow = fraction == null)
            if (fromList && selected == name) MuscleStory(row, dispatch)
        }
    }
    InsightSection("By group")
    Caption("Original exercise groups · Each working set counts once")
    Column(Modifier.selectableGroup()) {
        for (group in groups) {
            val mapped = group.name in MAPPED_GROUPS
            val name = if (group.name == "Chest" || group.name == "Core") "${group.name} total" else group.name
            PickRow(broad && selected == group.name, { broad = true; fromList = false; pick(group.name) }, EisenColors.Primary, name,
                counted(group.sets, "set"), listOfNotNull(if (mapped) null else "Not on the map", group.recency, report.date(group.daysAgo)).joinToString(" · "), hollow = !mapped)
        }
    }
}

private fun MuscleTraining.reading(mode: MapMode) = when (mode) {
    MapMode.RECENT -> recency
    MapMode.EFFORT -> if (rated == 0) "No ratings" else "$hard / $rated hard"
    else -> amount
}

@Composable
private fun MuscleStory(row: MuscleTraining, dispatch: (Msg) -> Unit) = key(row.muscle) {
    var edit by rememberSaveable { mutableStateOf(false) }
    var value by rememberSaveable(row.target, row.weeklySets, edit) {
        mutableIntStateOf(row.target ?: (row.usual ?: row.weeklySets).roundToInt().coerceIn(1, MAX_MUSCLE_TARGET))
    }
    EisenCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("${row.muscle.label} · ${row.amount}", style = MaterialTheme.typography.titleMedium)
            Text("${row.direct} direct + ${row.assisting} assisting × ½")
            Caption("${row.effort} · Last trained · ${row.recency}")
            row.sources.forEach { Caption(it) }
            row.observation?.let { Badge(it, EisenColors.Primary) }
            if (row.lifts.isNotEmpty()) {
                InsightSection("Estimated max · 28 days")
                row.lifts.forEach { lift ->
                    Text("${lift.exercise.name} · ${lift.estimate}")
                    Caption("${lift.delta} · ${lift.context}")
                    lift.effortNote?.let { Caption(it) }
                }
            }
            Caption(row.next?.let { "Next planned · $it" } ?: "No lifting session planned for this muscle in the next 28 days.")
            HorizontalDivider(color = EisenColors.Border)
            Text(row.baseline, style = MaterialTheme.typography.titleMedium)
            Caption("Average · ${row.weeklyAmount}")
            if (edit) {
                IntStepper(value, { value = it }, "weekly sets", min = 1, max = MAX_MUSCLE_TARGET)
                Button(onClick = { dispatch(Msg.Home.MuscleTarget(row.muscle, value)); edit = false }) { Text(stringResource(R.string.ui_save_target)) }
                TextButton(onClick = { edit = false }) { Text(stringResource(R.string.shared_cancel)) }
            } else {
                OutlinedButton(onClick = { edit = true }) {
                    Text(if (row.target == null) stringResource(R.string.ui_set_weekly_target) else stringResource(R.string.ui_edit_weekly_target))
                }
                if (row.target != null) TextButton(onClick = { dispatch(Msg.Home.MuscleTarget(row.muscle, null)) }) {
                    Text(stringResource(R.string.ui_remove_target))
                }
            }
        }
    }
}
