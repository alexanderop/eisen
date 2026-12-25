package io.github.alexanderop.eisen.feature.home.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.workout.*

@Composable
internal fun PlanTile(model: Model, target: PlanTarget) {
    val first = target.lifting(model)?.slots?.firstOrNull()?.let { findExercise(model, it.exerciseId) }
    val sports = target.activities(model)?.blocks.orEmpty().map { it.sport }
    when {
        first != null -> ExerciseTile(first.image, first.name)
        sports.any { sessionPicture(it) != null } -> SessionArt(sports, Modifier.size(48.dp))
        else -> Icon(sportIcon(sports.firstOrNull().orEmpty()), null, Modifier.size(40.dp), tint = EisenColors.Primary)
    }
}

@Composable
internal fun RecoveryCard(model: Model, dispatch: (Msg) -> Unit) {
    val suggestion = remember(model.state, planningToday(model), model.zone) { recoverySuggestion(model) } ?: return
    val visit = suggestion.missed
    val original = visit.occurrence
    val destination = suggestion.destination
    val label = if (destination == planningToday(model)) "today" else planDayLabel(destination)
    EisenCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Eyebrow("Missed · ${planDayLabel(original.entry.day)}")
            Text(visit.option?.title.orEmpty(), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.ui_there_s_still_room_this_week_keep_the_rest_of_your_plan_unchanged), color = EisenColors.MutedForeground)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    dispatch(Msg.Planning.Change(original, original.entry.copy(day = destination, minute = null)))
                }) { Text("Move to $label") }
                TextButton(onClick = { dispatch(Msg.Planning.Change(original, original.entry.copy(skipped = true))) }) {
                    Text(stringResource(R.string.shared_skip_this_visit))
                }
            }
        }
    }
}

@Composable
internal fun OpenDayFocus(model: Model, next: PlannedVisit?, dispatch: (Msg) -> Unit, showPlan: () -> Unit) {
    RecoveryCard(model, dispatch)
    if (next != null) {
        Text(stringResource(R.string.ui_today_is_open), style = MaterialTheme.typography.titleLarge)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PlanTile(model, next.occurrence.entry.target)
            Column(Modifier.weight(1f)) {
                Text(next.option?.title.orEmpty(), fontWeight = FontWeight.Bold)
                Text("${planDayLabel(next.occurrence.entry.day)} · ${next.option?.detail.orEmpty()}", color = EisenColors.MutedForeground)
            }
        }
    }
    FilledTonalButton(onClick = showPlan, modifier = Modifier.fillMaxWidth()) {
        Text(if (next == null) stringResource(R.string.ui_plan_a_workout) else stringResource(R.string.ui_plan_or_move_a_workout))
    }
}

@Composable
internal fun DayActions(model: Model, date: PlanDay, days: List<PlanDay>, dispatch: (Msg) -> Unit,
                        adjust: (PlannedVisit) -> Unit, create: (Boolean) -> Unit, repeat: (PlanTarget) -> Unit) {
    if (date.rest) {
        TextButton(onClick = { dispatch(Msg.Planning.Rest(date.day, false)) }) { Text(stringResource(R.string.ui_clear_rest_day)) }
        return
    }
    if (date.visits.none { it.pending() || it.done }) {
        val near = days.filter { it.day > date.day }.flatMap { it.visits }.firstOrNull { it.pending() }
            ?: upcoming(model, date.day)
        if (near != null && near.occurrence.entry.target.cardio == null) {
            EisenCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Eyebrow("Planned for ${planDayLabel(near.occurrence.entry.day)}")
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PlanTile(model, near.occurrence.entry.target)
                        Text(near.option?.title.orEmpty(), style = MaterialTheme.typography.titleLarge)
                    }
                    Button(onClick = { adjust(near) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.ui_move_here_adjust)) }
                }
            }
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(onClick = { create(true) }) { Text(stringResource(R.string.ui_build_strength_workout)) }
        FilledTonalButton(onClick = { create(false) }) { Text(stringResource(R.string.ui_build_activity_session)) }
        if (date.visits.none { !it.occurrence.entry.skipped }) {
            TextButton(onClick = { dispatch(Msg.Planning.Rest(date.day, true)) }) { Text(stringResource(R.string.ui_make_it_a_rest_day)) }
        }
    }
    val recent = remember(model.state) { recentPlans(model) }
    if (recent.isNotEmpty()) {
        Eyebrow(stringResource(R.string.ui_repeat_a_recent_session))
        recent.forEach { target ->
            TextButton(onClick = { repeat(target) }) { Text("Repeat ${target.option(model)?.title.orEmpty()}") }
        }
    }
}

@Composable
internal fun SuggestedWeek(model: Model, days: List<PlanDay>, customize: (List<PlanChange>) -> Unit, dispatch: (Msg) -> Unit) {
    val dates = remember(model.state, days, planningToday(model)) { suggestedDays(model, days) }
    if (dates.isEmpty()) return
    var blank by rememberSaveable(days.first().day) { mutableStateOf(false) }
    if (blank) {
        TextButton(onClick = { blank = false }) { Text(stringResource(R.string.ui_show_suggested_week)) }
        return
    }
    val targets = remember(model.state, dates) { suggestedTargets(model, dates.size) }
    var schedule by rememberSaveable(dates) { mutableStateOf(dates) }
    var moving by rememberSaveable(schedule) { mutableStateOf<Int?>(null) }
    val entries = schedule.zip(targets) { day, target -> PlanChange(day, target) }.sortedBy { it.day }
    if (entries.isEmpty()) return
    EisenCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.ui_suggested_week), style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = { blank = true }) { Text(stringResource(R.string.ui_start_blank)) }
            }
            entries.forEach { entry ->
                val index = schedule.indexOf(entry.day)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PlanTile(model, entry.target)
                    Column(Modifier.weight(1f)) {
                        Text(planDayLabel(entry.day), color = EisenColors.MutedForeground)
                        Text(entry.target.option(model)?.title.orEmpty(), style = MaterialTheme.typography.titleMedium)
                    }
                    TextButton(onClick = { moving = if (moving == index) null else index }) {
                        Text(if (moving == index) stringResource(R.string.shared_cancel) else stringResource(R.string.ui_move))
                    }
                }
                if (moving == index) {
                    val open = days.filter { it.day >= planningToday(model) && it.day !in schedule && !it.rest }
                    if (open.isEmpty()) Text(stringResource(R.string.ui_no_open_days_this_week))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        open.forEach { day ->
                            FilledTonalButton(onClick = {
                                schedule = schedule.toMutableList().apply { set(index, day.day) }
                                moving = null
                            }) { Text("Move to ${day.label}") }
                        }
                    }
                }
            }
            Button(onClick = { dispatch(Msg.Planning.Build(entries, 1)) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.ui_save_this_week))
            }
            TextButton(onClick = { customize(entries) }) { Text(stringResource(R.string.ui_customize_days_and_repeat)) }
        }
    }
}
