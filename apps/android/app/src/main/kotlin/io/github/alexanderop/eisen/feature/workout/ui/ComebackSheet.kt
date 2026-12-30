package io.github.alexanderop.eisen.feature.workout.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.app.elm.ComebackOffer
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.workout.*

/** One decision before any set is logged. Back has the same effect as keeping the usual plan. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ComebackSheet(workout: Workout, offer: ComebackOffer, bar: Double, decide: (Int?, Boolean) -> Unit) {
    var percent by rememberSaveable(workout.id) { mutableIntStateOf(offer.percent) }
    var fewer by rememberSaveable(workout.id) { mutableStateOf(offer.fewerSets) }
    val preview = workout.exercises.map { it.forComeback(percent, fewer, workout.unit, bar) }
    ModalBottomSheet(onDismissRequest = { decide(null, false) }, sheetState = rememberFullSheetState(), containerColor = EisenColors.Card) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.comeback_title), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.comeback_gap, offer.days.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()), color = EisenColors.MutedForeground)
            Text(stringResource(R.string.comeback_explanation))
            ChipChoice(stringResource(R.string.comeback_reduce), comebackPercentages, percent,
                label = { "−$it%" }, onSelect = { it?.let { value -> percent = value } })
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value = fewer, role = Role.Switch, onValueChange = { fewer = it }),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.comeback_fewer_sets), Modifier.weight(1f))
                Switch(checked = fewer, onCheckedChange = null)
            }
            EisenCard(Modifier.fillMaxWidth()) {
                workout.exercises.zip(preview).forEachIndexed { index, (old, next) ->
                    if (index > 0) HorizontalDivider(color = EisenColors.Border)
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(old.name, style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.comeback_load_preview,
                            fmtLoad(old.equipment, old.weight, workout.unit), fmtLoad(next.equipment, next.weight, workout.unit),
                            old.sets.size, next.sets.size), color = EisenColors.MutedForeground)
                    }
                }
            }
            Text(stringResource(R.string.comeback_rir_hint), color = EisenColors.Primary)
            Text(stringResource(R.string.comeback_adjustment_note), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
            Button(onClick = { decide(percent, fewer) }, modifier = Modifier.fillMaxWidth().heightIn(min = ButtonHeight)) {
                Text(stringResource(R.string.comeback_apply))
            }
            SecondaryButton(stringResource(R.string.comeback_skip)) { decide(null, false) }
        }
    }
}
