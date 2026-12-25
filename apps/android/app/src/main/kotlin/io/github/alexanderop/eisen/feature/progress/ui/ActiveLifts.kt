package io.github.alexanderop.eisen.feature.progress.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.*
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.workout.*

private fun LiftReview.summary(unit: WeightUnit): String {
    val result = when (trend) {
        Trend.UP -> "+$percent% · ${fmt(values.first(), unit)} → ${fmt(values.last(), unit)}"
        Trend.REVIEW -> "${counted(misses, "miss", "misses")} at ${fmt(reviewLoad, unit)}"
        Trend.REPS -> "+${counted(repGain, "rep")} across all sets"
        Trend.OTHER -> "${fmt(values.first(), unit)} → ${fmt(values.last(), unit)}"
        Trend.EARLY -> "${counted(attempts, "comparable session")} of 4"
    }
    return if (resets == 0) result else "$result · ${counted(resets, "reset")}"
}

@Composable
internal fun ActiveLifts(model: Model, reviews: List<LiftReview>, weeks: Int, change: (Int) -> Unit, pick: (String) -> Unit) {
    if (reviews.isEmpty()) return
    Column(Gutter, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        var visible by rememberSaveable { mutableStateOf(true) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.ui_active_lifts), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = { visible = !visible }) {
                Text(if (visible) stringResource(R.string.ui_hide_lifts) else "Show lifts (${reviews.size})")
            }
        }
        if (!visible) return@Column
        ChoiceGroup(listOf(4, 8), weeks, { "$it weeks" }, change)
        for ((trend, group) in reviews.groupBy { it.trend }) {
            Text(trend.title, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
            for (review in group) {
                val exercise = findExercise(model, review.id) ?: continue
                EisenCard(Modifier.fillMaxWidth(), onClick = { pick(review.id) }) {
                    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        ExerciseTile(exercise.image, exercise.name)
                        Column(Modifier.weight(1f)) {
                            Text("${exercise.name} · ${counted(review.values.size, "session")}", style = MaterialTheme.typography.titleMedium)
                            Text(review.summary(model.settings.unit), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (!largeText()) Spark(review)
                    }
                }
            }
        }
        var explain by rememberSaveable { mutableStateOf(false) }
        TextButton(onClick = { explain = !explain }) { Text(if (explain) stringResource(R.string.ui_hide_explanation) else stringResource(R.string.ui_how_are_lifts_ranked)) }
        if (explain) Text(stringResource(R.string.ui_weighted_lifts_in_your_routines_logged_in_the_last_four_weeks_com) +
            "Uninterrupted increases rank by percentage gained. Three repeated misses at the same weight without a rep gain prompt a review. " +
            "Only accepted resets count. A lighter day alone isn’t a reset.", style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Spark(review: LiftReview) {
    val values = review.values
    val color = when (review.trend) {
        Trend.REVIEW -> EisenColors.Warn
        Trend.REPS, Trend.UP -> EisenColors.Rest
        else -> EisenColors.MutedForeground
    }
    Canvas(Modifier.size(64.dp, 32.dp)) {
        val low = values.min()
        val spread = values.max() - low
        fun point(i: Int) = Offset(size.width * i / values.lastIndex.coerceAtLeast(1),
            if (spread == 0.0) size.height / 2 else size.height * (1 - (values[i] - low) / spread).toFloat())
        for (i in 1..values.lastIndex) drawLine(color, point(i - 1), point(i), 2.dp.toPx(), StrokeCap.Round)
        drawCircle(color, 3.dp.toPx(), point(values.lastIndex))
    }
}

@Composable
internal fun LiftCoach(model: Model, id: String, review: LiftReview?, dispatch: (Msg) -> Unit) {
    val state = model.state
    val routines = state.routines.filter { row -> row.slots.any { it.exerciseId == id } || model.undo.liftEdits[row.id]?.edit?.source == id }
    val exercise = findExercise(model, id) ?: return
    if (exercise.equipment == Equipment.BODYWEIGHT || exercise.timed || routines.isEmpty()) return
    var chosen by rememberSaveable(id) { mutableStateOf<String?>(null) }
    val routine = routines.find { it.id == chosen }
        ?: routines.find { state.nextEdits[it.id]?.source == id || model.undo.liftEdits[it.id]?.edit?.source == id }
        ?: routines.first()
    val pending = state.nextEdits[routine.id]?.takeIf { state.upcoming(routine) != routine }
    val applied = model.undo.liftEdits[routine.id]
    val changed = pending ?: applied?.edit?.takeIf { it.source == id }
    var expanded by rememberSaveable(id) { mutableStateOf(review?.trend == Trend.REVIEW) }
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (review?.trend == Trend.REVIEW) {
            Text(stringResource(R.string.ui_worth_a_look), style = MaterialTheme.typography.titleMedium, color = EisenColors.Warn)
            Text(review.summary(model.settings.unit))
            Text(stringResource(R.string.ui_compare_the_same_target_across_sessions_a_planned_light_day_doesn),
                color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
        }
        if (!expanded && changed == null) {
            OutlinedButton(onClick = { expanded = true }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.ui_adjust_workout)) }
            return@Column
        }
        if (routines.size > 1) {
            Text(stringResource(R.string.ui_choose_a_routine))
            FlowRow {
                for (row in routines) TextButton(onClick = { chosen = row.id }) {
                    Text(if (row.id == routine.id) "✓ ${row.name}" else row.name)
                }
            }
        }
        if (state.active != null || model.nav.draftRoutine != null) {
            Text(stringResource(R.string.ui_finish_your_workout_or_routine_edit_before_adjusting_this_plan))
            return@Column
        }
        if (pending != null && pending.source != id) {
            val name = findExercise(model, pending.source)?.name ?: pending.source
            Text("${routine.name} already has a one-time change for $name.")
            OutlinedButton(onClick = { dispatch(Msg.Routines.UndoAdjustment(routine.id, pending)) }) { Text("Undo change for $name") }
            return@Column
        }
        if (changed != null) {
            val actual = state.upcoming(routine)
            var following by rememberSaveable(changed.source, routine.id) { mutableStateOf(false) }
            Text("${routine.name} updated · " + if (pending != null) "Next workout only" else "Every time",
                Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.titleMedium)
            val sourceName = findExercise(model, changed.source)?.name.orEmpty()
            Text(when (changed.kind) {
                Adjustment.FIRST -> "$sourceName is now first."
                Adjustment.RANGE -> "New rep range for $sourceName · ${actual.slots.first { it.exerciseId == changed.source }.goalText(false)}"
                Adjustment.REPLACE -> "${changed.replacement?.let { findExercise(model, it) }?.name} replaces $sourceName."
            })
            ChoiceGroup(listOf(false, true), following, { if (it) "Following workout" else "Next workout" }, { following = it })
            PlanRows(model, if (following) routine else actual, changed.replacement ?: changed.source)
            if (changed.kind == Adjustment.REPLACE) Text(stringResource(R.string.ui_each_exercise_keeps_its_own_history_check_your_starting_weight_du))
            OutlinedButton(onClick = { dispatch(Msg.Routines.UndoAdjustment(routine.id, changed)); expanded = false },
                Modifier.fillMaxWidth()) { Text(stringResource(R.string.ui_undo_adjustment)) }
            return@Column
        }
        key(routine.id, id) { AdjustmentPicker(model, routine, exercise, dispatch) { expanded = false } }
    }
}

@Composable
private fun AdjustmentPicker(model: Model, routine: Routine, exercise: Exercise, dispatch: (Msg) -> Unit, cancel: () -> Unit) {
    val id = exercise.id
    val slot = routine.slots.firstOrNull { it.exerciseId == id } ?: return
    val choices = alternatives(routine, id)
    val index = routine.slots.indexOf(slot)
    val modes = buildList {
        if (index > 0) add(Adjustment.FIRST)
        if ((slot.reps ?: 0) >= 2 && slot.plan?.rules?.mode != LiftMode.RANGE) add(Adjustment.RANGE)
        if (choices.isNotEmpty()) add(Adjustment.REPLACE)
    }
    if (modes.isEmpty()) {
        Text(stringResource(R.string.ui_no_automatic_adjustment_available_for_this_lift))
        TextButton(onClick = cancel) { Text(stringResource(R.string.ui_keep_current_plan)) }
        return
    }
    var selected by rememberSaveable { mutableStateOf(modes.first()) }
    val mode = selected.takeIf { it in modes } ?: modes.first()
    var once by rememberSaveable { mutableStateOf(true) }
    var pick by rememberSaveable { mutableStateOf<String?>(null) }
    val alt = choices.find { it.id == pick } ?: choices.firstOrNull()
    val unit = model.settings.unit
    var load by rememberSaveable(alt?.id, unit) { mutableDoubleStateOf(alt?.let { progressOf(model, it.id).weight } ?: 0.0) }
    val replace = mode == Adjustment.REPLACE
    val edit = LiftEdit(id, mode, routine.withoutLoads().slots, alt?.id.takeIf { replace }, load.takeIf { replace }, unit.takeIf { replace })
    val preview = model.state.adjusted(routine, edit) ?: return
    Text("Adjust ${routine.name}", style = MaterialTheme.typography.titleLarge)
    if (modes.size > 1) ChoiceGroup(modes, mode, { when (it) {
        Adjustment.FIRST -> "Move first"
        Adjustment.RANGE -> "Rep range"
        Adjustment.REPLACE -> "Replace"
    } }, { selected = it })
    val name = exercise.name
    val action = when (mode) {
        Adjustment.FIRST -> {
            Text("Move $name from position ${index + 1} to first. Try it after warm-up with the same weight and reps.")
            "Move $name to first"
        }
        Adjustment.RANGE -> {
            val target = preview.slots[index].goalText(false)
            Text(stringResource(R.string.ui_keep_the_weight_and_build_to_the_top_of_the_range_on_all_sets_com))
            "Set $name to ${slot.sets} × $target"
        }
        Adjustment.REPLACE -> {
            Text(stringResource(R.string.ui_choose_a_variation_each_exercise_keeps_its_own_history))
            for (option in choices) {
                EisenCard(Modifier.fillMaxWidth(), onClick = { pick = option.id }) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ExerciseTile(option.image, option.name)
                        Column(Modifier.weight(1f)) {
                            Text(if (alt == option) "✓ ${option.name}" else option.name, style = MaterialTheme.typography.titleMedium)
                            Text(when {
                                option.id.startsWith("egym") -> "Guided movement on an eGym machine"
                                option.name.contains("Dumbbell") -> "Move each arm independently"
                                else -> "${option.group} · ${option.equipment.label}"
                            }, style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground)
                        }
                    }
                }
            }
            if (alt == null) return
            Text(stringResource(R.string.ui_starting_weight_check_during_warm_up))
            if (once) Text(stringResource(R.string.ui_this_trial_won_t_change_the_working_weight_in_other_routines), style = MaterialTheme.typography.bodyMedium)
            Stepper(load, { load = it }, stepFor(alt.equipment, unit), "Starting weight", max = MAX_WEIGHT, format = { fmt(it, unit) })
            "Use ${alt.name}"
        }
    }
    Text("Preview · ${routine.name}", style = MaterialTheme.typography.titleMedium)
    PlanRows(model, preview, edit.replacement ?: id)
    ChoiceGroup(listOf(true, false), once, { if (it) "Next workout" else "Every time" }, { once = it })
    Text(if (once) "Only the next matching start of ${routine.name}. Your saved routine stays the same."
        else "Changes ${routine.name} from now on. Separate scheduled copies keep their own exercises.",
        style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground)
    Button(onClick = { dispatch(Msg.Routines.Adjust(routine, edit, once)) }, Modifier.fillMaxWidth()) {
        Text(action + if (once) " once" else " in ${routine.name}")
    }
    OutlinedButton(onClick = cancel, Modifier.fillMaxWidth()) { Text(stringResource(R.string.ui_keep_current_plan)) }
}

@Composable
private fun PlanRows(model: Model, routine: Routine, highlight: String) {
    routine.slots.forEachIndexed { index, slot ->
        val exercise = findExercise(model, slot.exerciseId) ?: return@forEachIndexed
        val log = model.state.previewLift(routine, slot, exercise)
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("${index + 1}")
            ExerciseTile(exercise.image, exercise.name, size = 40.dp)
            Column(Modifier.weight(1f)) {
                Text(exercise.name, color = if (exercise.id == highlight) EisenColors.Rest else EisenColors.Foreground)
                Text("${log.sets.size} × ${log.goalText()} · ${fmtLoad(log.equipment, log.weight, model.settings.unit)}",
                    style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground)
            }
        }
    }
}
