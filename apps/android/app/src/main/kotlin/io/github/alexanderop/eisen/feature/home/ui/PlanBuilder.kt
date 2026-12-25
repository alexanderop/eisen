package io.github.alexanderop.eisen.feature.home.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.Saver
import io.github.alexanderop.eisen.app.state.StateJson
import kotlinx.serialization.builtins.ListSerializer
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

private val PicksSaver = Saver<List<PlanTarget>, String>(
    save = { StateJson.encodeToString(ListSerializer(PlanTarget.serializer()), it) },
    restore = { StateJson.decodeFromString(ListSerializer(PlanTarget.serializer()), it) },
)
internal val SwapsSaver = Saver<Map<Long, PlanTarget>, String>(
    save = { swaps -> StateJson.encodeToString(ListSerializer(PlanChange.serializer()), swaps.map { PlanChange(it.key, it.value) }) },
    restore = { StateJson.decodeFromString(ListSerializer(PlanChange.serializer()), it).associate { change -> change.day to change.target } },
)

private enum class Focus(val label: String) { MIX("Mixed"), LIFT("Strength"), SPORT("Activities") }
private enum class Repeat(val label: String) { ONCE("One week"), FIXED("Fixed length"), ALWAYS("Ongoing") }

@Composable
internal fun PlanBuilder(model: Model, first: Long, initial: Map<Long, PlanTarget>, back: () -> Unit, save: (Msg.Planning.Build, Long) -> Unit) {
    var start by rememberSaveable { mutableLongStateOf(first) }
    val days = remember(model.state, start, model.zone) { plannedWeek(model, start) }
    val initialDays = initial.takeIf { first == start }.orEmpty()
    var selected by rememberSaveable(start) {
        mutableStateOf(initialDays.keys.sorted().ifEmpty { suggestedDays(model, days) })
    }
    var focus by rememberSaveable { mutableStateOf(Focus.MIX) }
    var repeat by rememberSaveable { mutableStateOf(Repeat.ONCE) }
    var length by rememberSaveable { mutableIntStateOf(8) }
    var minutes by rememberSaveable { mutableStateOf<Int?>(null) }
    var preview by rememberSaveable { mutableStateOf(false) }
    var swapping by rememberSaveable { mutableStateOf<Long?>(null) }
    androidx.activity.compose.BackHandler(enabled = preview) {
        if (swapping != null) swapping = null else preview = false
    }
    var rotate by rememberSaveable(focus) { mutableStateOf(false) }
    var picked by rememberSaveable(focus, rotate, stateSaver = PicksSaver) { mutableStateOf(emptyList<PlanTarget>()) }
    var swaps by rememberSaveable(focus, rotate, picked, start, stateSaver = SwapsSaver) { mutableStateOf(if (focus == Focus.MIX) initialDays else emptyMap()) }
    val weeks = when (repeat) { Repeat.ONCE -> 1; Repeat.FIXED -> length; Repeat.ALWAYS -> null }
    val today = planningToday(model)
    val options = remember(model.state) { planOptions(model).map { it.target } +
        PlanTarget(DRAFT_KEY, false, cardio = CardioPlan()) + sportOptions(model) }
    val span = when (weeks) {
        null -> "Repeat weekly until stopped"
        1 -> "This week only"
        else -> "$weeks weeks · ends ${planDayLabel(start + 7L * weeks - 1)}"
    }
    val blocked = selected.firstOrNull { date ->
        date < today || days.none { it.day == date && !it.rest && it.visits.isEmpty() } || repeatingConflict(model, date, weeks)
    }
    if (blocked != null) Text("${planDayLabel(blocked)} is no longer available. Change your days or repeat length.",
        color = EisenColors.Warn)
    if (!preview) {
        DetailHeader(stringResource(R.string.shared_new_plan), back)
        Eyebrow("1 of 2 · Choose your days")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { start -= 7 }, enabled = start > firstOfWeek(model)) { Text(stringResource(R.string.shared_earlier_week)) }
            TextButton(onClick = { start += 7 }) { Text(stringResource(R.string.shared_later_week)) }
        }
        Text("${days.first().label} – ${days.last().label}", style = MaterialTheme.typography.titleLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            days.forEach { day ->
                val available = day.day in selected || (day.day >= today && !day.rest && day.visits.isEmpty())
                val chosen = day.day in selected
                FilterChip(selected = chosen, enabled = available, onClick = {
                    selected = if (chosen) selected - day.day else (selected + day.day).sorted()
                }, label = { Text(day.label.substringBefore(',')) },
                    modifier = Modifier.heightIn(min = 48.dp))
            }
        }
        Text("Suggested from your training days and weekly goal of ${model.state.weeklyGoals.workouts}. Existing bookings stay in place.",
            color = EisenColors.MutedForeground)
        Eyebrow(stringResource(R.string.shared_training))
        ChoiceGroup(Focus.entries, focus, { it.label }, { focus = it })
        Eyebrow(stringResource(R.string.ui_time_per_session))
        ChoiceGroup(listOf(null, 20, 30, 45), minutes, { it?.let { m -> "$m min" } ?: "As saved" }, { minutes = it })
        Eyebrow(stringResource(R.string.shared_repeat))
        ChoiceGroup(Repeat.entries, repeat, { it.label }, { repeat = it })
        if (repeat == Repeat.FIXED) IntStepper(length, { length = it }, "weeks", min = 2, max = MAX_PLAN_WEEKS,
            format = { "$it weeks" })
        Text(span, color = EisenColors.MutedForeground)
        if (selected.isEmpty()) Text(stringResource(R.string.ui_choose_an_open_day_or_try_a_later_week), color = EisenColors.MutedForeground)
        Button(onClick = { preview = true }, enabled = selected.isNotEmpty() && blocked == null, modifier = Modifier.fillMaxWidth()) {
            Text(if (focus == Focus.LIFT) stringResource(R.string.ui_choose_strength_workouts) else stringResource(R.string.ui_preview_my_week))
        }
        return
    }

    val date = swapping
    if (date != null) {
        DetailHeader("Change ${planDayLabel(date)}", { swapping = null })
        Text(stringResource(R.string.ui_choose_a_different_workout_for_this_weekday), color = EisenColors.MutedForeground)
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
        Text(if (rotate) stringResource(R.string.ui_select_routines_in_order_the_sequence_repeats_across_your_selecte)
            else "Choose once for all selected days.", color = EisenColors.MutedForeground)
        val matching = options.filter { it.strength == (focus == Focus.LIFT) }
        if (matching.isEmpty()) Text(stringResource(R.string.ui_create_a_routine_with_exercises_in_train_routines_first))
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
            Text(if (expanded) stringResource(R.string.ui_show_fewer) else stringResource(R.string.ui_show_all_options))
        }
    } else Text(stringResource(R.string.ui_based_on_your_goals_routines_and_recent_sessions_tap_a_day_to_swa), color = EisenColors.MutedForeground)
    val order = if (focus == Focus.MIX) suggestions else picked
    if (order.isEmpty()) return
    if (rotate && order.size > selected.size) {
        Text(stringResource(R.string.ui_choose_at_most_one_routine_per_selected_day), color = EisenColors.Warn)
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
    if (minutes != null) Text(stringResource(R.string.ui_time_is_an_estimate_strength_uses_about_three_minutes_per_set_tim),
        color = EisenColors.MutedForeground)
    Text(stringResource(R.string.ui_only_the_plan_changes_your_saved_routines_stay_the_same), color = EisenColors.MutedForeground)
    Button(onClick = { save(Msg.Planning.Build(entries, weeks), start) },
        enabled = blocked == null && entries.isNotEmpty() && entries.all { it.target.option(model) != null }, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.ui_save_my_plan))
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
            else if (checked) Icon(Icons.Check, stringResource(R.string.ui_selected), tint = EisenColors.Primary)
            else Icon(Icons.Plus, null)
        }
    }
}
