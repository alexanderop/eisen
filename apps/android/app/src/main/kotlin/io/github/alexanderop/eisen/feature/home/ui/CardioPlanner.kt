package io.github.alexanderop.eisen.feature.home.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.workout.*

@Composable
internal fun CardioSettings(plan: CardioPlan, update: (CardioPlan) -> Unit) {
    Text(stringResource(R.string.ui_one_cardio_session), style = MaterialTheme.typography.titleMedium)
    Text(stringResource(R.string.ui_pick_one_activity_to_schedule_it_or_several_to_decide_on_the_day), color = EisenColors.MutedForeground)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(plan.choices.isEmpty(), { update(plan.copy(choices = emptyList())) }, label = { Text(stringResource(R.string.shared_any_cardio)) })
        cardioActivities.forEach { sport ->
            val selected = sport in plan.choices
            FilterChip(selected, {
                update(plan.copy(choices = if (selected) plan.choices - sport else plan.choices + sport))
            }, label = { Text(sport) })
        }
    }
    Eyebrow(stringResource(R.string.ui_duration))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(null, 20, 30, 45, 60).forEach { minutes ->
            FilterChip(plan.minutes == minutes, { update(plan.copy(minutes = minutes)) },
                label = { Text(minutes?.let { "$it min" } ?: "Decide later") })
        }
    }
    plan.minutes?.let { minutes ->
        IntStepper(minutes, { update(plan.copy(minutes = it)) }, "cardio minutes",
            min = 1, max = MAX_ACTIVITY_MINUTES, format = { "$it min" })
    }
    Text(plan.choices.singleOrNull()?.let { "$it scheduled" } ?: "Choose on the day",
        color = EisenColors.Primary)
}

@Composable
internal fun CardioChoice(occurrence: Occurrence, dispatch: (Msg) -> Unit, close: () -> Unit = {}) {
    val entry = occurrence.entry
    val plan = entry.target.cardio ?: return
    var choosing by rememberSaveable(occurrence.planId, occurrence.originalDay) { mutableStateOf(false) }
    fun choose(sport: String?) {
        choosing = false
        dispatch(Msg.Planning.Change(occurrence, entry.copy(target = entry.target.copy(cardio = plan.copy(chosen = sport)))))
        close()
    }
    if (!choosing) {
        if (plan.chosen == null) Text(plan.choices.ifEmpty { listOf(stringResource(R.string.shared_any_cardio)) }.joinToString(" or "),
            color = EisenColors.MutedForeground)
        FilledTonalButton(onClick = { choosing = true }, modifier = Modifier.fillMaxWidth()) {
            Text(if (plan.chosen == null) stringResource(R.string.ui_choose_activity) else stringResource(R.string.ui_change_activity))
        }
        return
    }
    Text("Only ${planDayLabel(entry.day)}", style = MaterialTheme.typography.titleMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        plan.options.forEach { sport ->
            FilledTonalButton(onClick = { choose(sport) }) { Text(sport) }
        }
        if (plan.chosen != null) TextButton(onClick = { choose(null) }) { Text(stringResource(R.string.ui_decide_later)) }
        TextButton(onClick = { choosing = false }) { Text(stringResource(R.string.shared_cancel)) }
    }
}
