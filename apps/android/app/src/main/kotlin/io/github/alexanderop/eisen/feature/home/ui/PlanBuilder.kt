package io.github.alexanderop.eisen.feature.home.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.workout.*

private enum class Focus(val label: String) { MIX("Mixed"), LIFT("Strength"), SPORT("Activities") }
private enum class Repeat(val label: String) { ONCE("One week"), FIXED("Fixed length"), ALWAYS("Ongoing") }

@Composable
internal fun PlanBuilder(model: Model, first: Long, back: () -> Unit, save: (Msg.Planning.Build, Long) -> Unit) {
    var start by rememberSaveable { mutableLongStateOf(first) }
    val days = remember(model.state, start, model.zone) { plannedWeek(model, start) }
    var selected by remember(days) { mutableStateOf(suggestedDays(model, days)) }
    var focus by rememberSaveable { mutableStateOf(Focus.MIX) }
    var repeat by rememberSaveable { mutableStateOf(Repeat.ALWAYS) }
    var length by rememberSaveable { mutableIntStateOf(8) }
    var minutes by rememberSaveable { mutableStateOf<Int?>(null) }
    var preview by remember { mutableStateOf(false) }
    var swapping by remember { mutableStateOf<Long?>(null) }
    androidx.activity.compose.BackHandler(enabled = preview) {
        if (swapping != null) swapping = null else preview = false
    }
    var rotate by remember(focus) { mutableStateOf(false) }
    var picked by remember(focus, rotate) { mutableStateOf(emptyList<PlanTarget>()) }
    var swaps by remember(focus, rotate, picked, days) { mutableStateOf(emptyMap<Long, PlanTarget>()) }
    val weeks = when (repeat) { Repeat.ONCE -> 1; Repeat.FIXED -> length; Repeat.ALWAYS -> null }
    val today = planningToday(model)
    val options = remember(model.state) { planOptions(model).map { it.target } + sportOptions(model) }
    val span = when (weeks) {
        null -> "Repeat weekly until stopped"
        1 -> "This week only"
        else -> "$weeks weeks · ends ${planDayLabel(start + 7L * weeks - 1)}"
    }
    if (!preview) {
        DetailHeader("New plan", back)
        Eyebrow("1 of 2 · Choose your days")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { start -= 7 }, enabled = start > firstOfWeek(model)) { Text("Earlier week") }
            TextButton(onClick = { start += 7 }) { Text("Later week") }
        }
        Text("${days.first().label} – ${days.last().label}", style = MaterialTheme.typography.titleLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            days.forEach { day ->
                val available = day.day >= today && !day.rest && day.visits.isEmpty()
                val chosen = day.day in selected
                FilterChip(selected = chosen, enabled = available, onClick = {
                    selected = if (chosen) selected - day.day else (selected + day.day).sorted()
                }, label = { Text(day.label.substringBefore(',')) },
                    modifier = Modifier.heightIn(min = 48.dp))
            }
        }
        Text("Suggested from your training days and weekly goal of ${model.state.weeklyGoals.workouts}. Existing bookings stay in place.",
            color = EisenColors.MutedForeground)
        Eyebrow("Training")
        ChoiceGroup(Focus.entries, focus, { it.label }, { focus = it })
        Eyebrow("Time per session")
        ChoiceGroup(listOf(null, 20, 30, 45), minutes, { it?.let { m -> "$m min" } ?: "As saved" }, { minutes = it })
        Eyebrow("Repeat")
        ChoiceGroup(Repeat.entries, repeat, { it.label }, { repeat = it })
        if (repeat == Repeat.FIXED) IntStepper(length, { length = it }, "weeks", min = 2, max = MAX_PLAN_WEEKS,
            format = { "$it weeks" })
        Text(span, color = EisenColors.MutedForeground)
        val conflict = selected.firstOrNull { repeatingConflict(model, it, weeks) }
        if (conflict != null) Text("Another recurring workout uses ${planDayLabel(conflict).substringBefore(',')} during this plan. Choose another day or a shorter plan.", color = EisenColors.Warn)
        Button(onClick = { preview = true }, enabled = selected.isNotEmpty() && conflict == null, modifier = Modifier.fillMaxWidth()) {
            Text(if (focus == Focus.LIFT) "Choose strength workouts" else "Preview my week")
        }
        return
    }

    val date = swapping
    if (date != null) {
        DetailHeader("Change ${planDayLabel(date)}", { swapping = null })
        Text("Choose a different workout for this weekday.", color = EisenColors.MutedForeground)
        options.forEach { target ->
            TargetChoice(model, target, false, null) { swaps = swaps + (date to target); swapping = null }
        }
        return
    }

    DetailHeader(when (focus) {
        Focus.LIFT -> "Strength workouts"
        Focus.SPORT -> "Activities"
        Focus.MIX -> "Suggested week"
    }) { preview = false }
    Eyebrow("2 of 2 · $span")
    val suggestions = remember(model.state, selected) { suggestedTargets(model, selected.size) }
    if (focus != Focus.MIX) {
        ChoiceGroup(listOf(false, true), rotate, { if (it) "Rotate" else "Same workout" }, { rotate = it })
        Text(if (rotate) "Select routines in order. The sequence repeats across your selected days."
            else "Choose once for all selected days.", color = EisenColors.MutedForeground)
        val matching = options.filter { it.strength == (focus == Focus.LIFT) }
        if (matching.isEmpty()) Text("Create a routine with exercises in Train → Routines first.")
        var expanded by remember { mutableStateOf(false) }
        val visible = if (expanded || matching.size <= 6) matching else (matching.take(5) + picked).distinct()
        visible.forEach { target ->
            val index = picked.indexOf(target)
            TargetChoice(model, target, index >= 0, if (rotate && index >= 0) index + 1 else null) {
                picked = when {
                    !rotate -> listOf(target)
                    index >= 0 -> picked - target
                    picked.size < selected.size -> picked + target
                    else -> picked
                }
            }
        }
        if (matching.size > 6) TextButton(onClick = { expanded = !expanded }) {
            Text(if (expanded) "Show fewer" else "Show all options")
        }
    } else Text("Based on your goals, routines and recent sessions. Tap a day to swap it.", color = EisenColors.MutedForeground)
    val order = if (focus == Focus.MIX) suggestions else picked
    if (order.isEmpty()) return
    if (rotate && order.size > selected.size) {
        Text("Choose at most one routine per selected day.", color = EisenColors.Warn)
        return
    }
    val entries = selected.mapIndexed { index, day ->
        val target = swaps[day] ?: order[index % order.size]
        PlanChange(day, target.fitMinutes(model, minutes))
    }
    Eyebrow("Your week · ${counted(entries.size, "workout")}")
    entries.forEach { entry ->
        val option = entry.target.option(model)
        val sets = entry.target.lift?.slots?.sumOf { it.sets }
        val detail = sets?.let { counted(it, "set") } ?: option?.detail.orEmpty()
        FilledTonalButton(onClick = { swapping = entry.day }, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text(planDayLabel(entry.day))
                Text("${option?.title ?: "Unavailable"} · $detail")
            }
            Icon(Icons.ChevronRight, "Change ${planDayLabel(entry.day)}")
        }
    }
    if (minutes != null) Text("Time is an estimate. Strength uses about three minutes per set. Timed intervals stay intact.",
        color = EisenColors.MutedForeground)
    Text("Only the plan changes. Your saved routines stay the same.", color = EisenColors.MutedForeground)
    Button(onClick = { save(Msg.Planning.Build(entries, weeks), start) },
        enabled = entries.isNotEmpty() && entries.all { it.target.option(model) != null }, modifier = Modifier.fillMaxWidth()) {
        Text("Save my plan")
    }
}

@Composable
private fun TargetChoice(model: Model, target: PlanTarget, checked: Boolean, rank: Int?, click: () -> Unit) {
    val option = target.option(model) ?: return
    val slots = target.lifting(model)?.slots
    EisenCard(Modifier.fillMaxWidth().semantics {
        contentDescription = "Choose ${option.title}"
        selected = checked
    }, onClick = click) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PlanTile(model, target)
            Column(Modifier.weight(1f)) {
                Text(option.title, fontWeight = FontWeight.Bold, color = if (checked) EisenColors.Primary else EisenColors.Foreground)
                Text(slots?.let { counted(it.size, "exercise") } ?: option.detail, color = EisenColors.MutedForeground)
            }
            if (rank != null) Text("#$rank", color = EisenColors.Primary, fontWeight = FontWeight.Bold)
            else if (checked) Icon(Icons.Check, "Selected", tint = EisenColors.Primary)
            else Icon(Icons.Plus, null)
        }
    }
}
