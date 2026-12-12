package io.github.alexanderop.eisen.feature.workout.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.ActivityChoices
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.activityChoices
import io.github.alexanderop.eisen.core.ui.ConfirmButton
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.IntStepper
import io.github.alexanderop.eisen.core.ui.rememberFullSheetState
import io.github.alexanderop.eisen.feature.workout.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivitySheet(model: Model, dispatch: (Msg) -> Unit) {
    val draft = model.activityDraft ?: return
    val blocks = draft.blocks
    val total = blocks.sumOf { it.minutes }
    var choosing by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
    var naming by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    val picking = choosing || blocks.isEmpty()
    fun back() {
        when {
            editing != null -> editing = null
            choosing -> choosing = false
            else -> dispatch(Msg.Activities.Close)
        }
    }

    ModalBottomSheet(onDismissRequest = { dispatch(Msg.Activities.Close) }, sheetState = rememberFullSheetState(), containerColor = EisenColors.Card) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val index = editing
            val block = index?.let { blocks.getOrNull(it) }
            if (index != null && block != null) {
                Text(block.sport, style = MaterialTheme.typography.headlineSmall)
                DurationPicker(block.minutes, MAX_ACTIVITY_MINUTES - total + block.minutes) {
                    dispatch(Msg.Activities.Put(index, block.copy(minutes = it)))
                    editing = null
                }
                TextButton(onClick = {
                    dispatch(Msg.Activities.Remove(index))
                    editing = null
                }) { Text("Remove activity", color = EisenColors.Destructive) }
            } else if (picking) {
                Text(if (blocks.isEmpty()) "Log activity" else "Add activity", style = MaterialTheme.typography.headlineSmall)
                if (blocks.isEmpty() && model.state.activityRoutines.isNotEmpty()) {
                    Text("Saved routines", color = EisenColors.MutedForeground)
                    model.state.activityRoutines.forEach { routine ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FilledTonalButton(onClick = { dispatch(Msg.Activities.Use(routine.name)) }, modifier = Modifier.weight(1f)) {
                                Text("${routine.name} · ${routine.minutes} min")
                            }
                            ConfirmButton("Forget", "Confirm", { dispatch(Msg.Activities.Forget(routine.name)) }, ghost = true)
                        }
                    }
                }
                val choices = remember(model.state.activitySessions) { activityChoices(model.state) }
                ActivityPicker(choices, MAX_ACTIVITY_MINUTES - total) {
                    dispatch(Msg.Activities.Put(blocks.size, it))
                    choosing = false
                }
            } else {
                Text(draft.title ?: "Log training", style = MaterialTheme.typography.headlineSmall)
                Text("$total min", style = MaterialTheme.typography.displaySmall)
                Text("Today · Counts as one workout", color = EisenColors.MutedForeground)
                val colors = listOf(EisenColors.Primary, EisenColors.Rest, EisenColors.Warn)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    blocks.forEachIndexed { i, part ->
                        Box(Modifier.weight(part.minutes.toFloat()).height(10.dp).background(colors[i % colors.size], CircleShape))
                    }
                }
                blocks.forEachIndexed { i, part ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(10.dp).background(colors[i % colors.size], CircleShape))
                        Text(part.sport, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        FilledTonalButton(onClick = { editing = i }) { Text("${part.minutes} min") }
                    }
                }
                if (total < MAX_ACTIVITY_MINUTES) {
                    OutlinedButton(onClick = { choosing = true }, modifier = Modifier.fillMaxWidth()) { Text("Add activity") }
                }
                TextButton(onClick = { naming = !naming }) {
                    Text(if (naming) "Cancel routine" else "Save as routine")
                }
                val duplicate = model.state.activityRoutines.any { it.name.equals(name.trim(), ignoreCase = true) }
                if (naming) {
                    OutlinedTextField(
                        name, { name = it.take(MAX_ACTIVITY_NAME) }, label = { Text("Routine name") },
                        singleLine = true, isError = duplicate, modifier = Modifier.fillMaxWidth(),
                    )
                    if (duplicate) Text("This name is taken. Choose a new name.", color = EisenColors.Warn)
                }
                Button(
                    onClick = { dispatch(Msg.Activities.Save(if (naming) name else null)) },
                    enabled = !naming || (validActivityName(name.trim()) && !duplicate),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) { Text(if (naming) "Save session and routine" else "Save session") }
            }
            TextButton(onClick = ::back) { Text(if (editing != null || choosing) "Back" else "Cancel") }
        }
    }
}

@Composable
private fun ActivityPicker(choices: ActivityChoices, remaining: Int, add: (ActivityBlock) -> Unit) {
    var custom by rememberSaveable { mutableStateOf("") }
    Text("Choose a sport, then tap its minutes to adjust.", color = EisenColors.MutedForeground)
    if (choices.recent.isNotEmpty()) {
        Text("Recent", style = MaterialTheme.typography.titleMedium)
        SportChips(choices.recent, remaining, add)
        Text("More sports", style = MaterialTheme.typography.titleMedium)
    }
    SportChips(choices.other, remaining, add)
    OutlinedTextField(
        custom, { custom = it.take(MAX_ACTIVITY_NAME) }, label = { Text("Custom sport") },
        singleLine = true, modifier = Modifier.fillMaxWidth(),
    )
    if (custom.isNotBlank()) {
        Button(
            onClick = { add(ActivityBlock(custom.trim(), minOf(30, remaining))) },
            enabled = validActivityName(custom.trim()),
        ) { Text("Add sport") }
    }
}

@Composable
private fun SportChips(choices: List<ActivityBlock>, remaining: Int, add: (ActivityBlock) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        choices.forEach { choice ->
            FilledTonalButton(onClick = { add(choice.copy(minutes = choice.minutes.coerceAtMost(remaining))) }) {
                Text(choice.sport)
            }
        }
    }
}

@Composable
private fun DurationPicker(initial: Int, limit: Int, done: (Int) -> Unit) {
    var minutes by rememberSaveable { mutableIntStateOf(initial) }
    IntStepper(minutes, { minutes = it }, "Minutes", min = 1, max = limit, format = { "$it min" })
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(10, 15, 20, 30, 45, 60).filter { it <= limit }.forEach { value ->
            FilledTonalButton(onClick = { done(value) }) { Text("$value min") }
        }
    }
    Button(onClick = { done(minutes) }, modifier = Modifier.fillMaxWidth()) { Text("Done") }
}
