package io.github.alexanderop.eisen.feature.timer.wod.ui

import androidx.activity.compose.BackHandler
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.timer.TimerMode
import io.github.alexanderop.eisen.feature.timer.ui.CardShape
import io.github.alexanderop.eisen.feature.timer.wod.*

@Composable
internal fun IdeaEntry(resume: Boolean, dispatch: (Msg) -> Unit) {
    Button(onClick = { dispatch(Msg.Wods.Ideas(IdeaAction.Open)) },
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shapes = pressShapes(16.dp)) {
        Icon(shuffle, null)
        Spacer(Modifier.width(10.dp))
        Text(stringResource(R.string.idea_find), fontWeight = FontWeight.Bold, fontSize = 17.sp)
        if (resume) {
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.idea_resume), fontSize = 13.sp)
        }
    }
}

@Composable
internal fun WorkoutIdeas(model: Model, dispatch: (Msg) -> Unit) {
    val ideas = model.wods.ideas
    val current = ideas.current
    val filtering = ideas.page == IdeaPage.FILTERS || current == null
    var saving by rememberSaveable(current?.id) { mutableStateOf(false) }
    val send: (IdeaAction) -> Unit = { dispatch(Msg.Wods.Ideas(it)) }
    if (saving && current != null && !filtering) {
        NameIdea(current, close = { saving = false }) { send(IdeaAction.Save(current.id, it)) }
        return
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ActionIcon(Icons.Back, stringResource(R.string.shared_back), onClick = { send(IdeaAction.Back) })
            Text(if (filtering) stringResource(R.string.idea_find) else stringResource(R.string.idea_preview, ideas.history.size),
                Modifier.weight(1f).semantics { heading() }, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            if (!filtering) TextButton(onClick = { send(IdeaAction.Filters) }) { Text(stringResource(R.string.idea_filters)) }
        }
        if (current == null || filtering) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                IdeaOptions(ideas.filters) { send(IdeaAction.Change(it)) }
            }
        } else {
            key(current.id) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    IdeaPreview(model, current, send) { saving = true }
                }
            }
        }
        if (ideas.noMatch) Text(stringResource(R.string.idea_empty),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = EisenColors.Warn)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            // Two words do not fit side by side in large text, so the way back becomes its icon.
            if (!filtering && largeText()) ActionIcon(Icons.Undo, stringResource(R.string.idea_previous),
                onClick = { send(IdeaAction.Previous) }, enabled = ideas.history.size > 1)
            else if (!filtering) FilledTonalButton(onClick = { send(IdeaAction.Previous) }, enabled = ideas.history.size > 1,
                modifier = Modifier.weight(1f).heightIn(min = 56.dp), shapes = pressShapes(16.dp)) {
                Text(stringResource(R.string.idea_previous))
            }
            Button(onClick = { send(IdeaAction.Generate) }, modifier = Modifier.weight(1.25f).heightIn(min = 56.dp), shapes = pressShapes(16.dp)) {
                if (!filtering) {
                    Icon(shuffle, null, Modifier.size(19.dp))
                    Spacer(Modifier.width(6.dp))
                }
                Text(stringResource(if (filtering) R.string.idea_generate else R.string.idea_new), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun Option(label: String, on: Boolean, subject: String? = null, change: () -> Unit) {
    val haptics = rememberHaptics()
    FilterChip(on, { haptics.toggle(!on); change() }, label = {
        Text(label, Modifier.semantics { if (subject != null) contentDescription = "$label · $subject" }, fontWeight = FontWeight.SemiBold)
    },
        shape = CircleShape, colors = chipColors(), border = null, modifier = Modifier.heightIn(min = 48.dp))
}

@Composable
private fun IdeaPreview(model: Model, workout: Wod, send: (IdeaAction) -> Unit, save: () -> Unit) {
    val filters = model.wods.ideas.filters
    val find = wodFind(model)
    val rows = wodRows(workout, find, model.state.settings.unit)
    val saved = model.state.wods.firstOrNull { it.id == workout.id }
    var shown by rememberSaveable { mutableStateOf<Int?>(null) }
    val minutes = filters.minutes
    val explanation = when (workout.timer.mode) {
        TimerMode.AMRAP -> stringResource(R.string.idea_amrap, minutes)
        TimerMode.FOR_TIME -> stringResource(R.string.idea_fortime, workout.rounds, minutes)
        TimerMode.EMOM -> stringResource(R.string.idea_emom)
        TimerMode.TABATA -> stringResource(R.string.idea_tabata, workout.timer.rounds)
        TimerMode.BOXING -> return
    }
    Column(Modifier.fillMaxWidth().clip(CardShape).background(EisenColors.Card).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(workout.timer.mode.title + " · " + stringResource(R.string.idea_minutes, minutes),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = EisenColors.Primary, fontWeight = FontWeight.ExtraBold, fontSize = 23.sp)
        WodBanner(workout, 126.dp, find, Modifier.clip(CardShape), playing = true, fillSlots = true)
        Text(explanation, fontSize = 16.sp)
    }
    Column(Modifier.fillMaxWidth().clip(CardShape).background(EisenColors.Card)) {
        rows.forEachIndexed { index, (exercise, line) ->
            if (index > 0) HorizontalDivider(color = EisenColors.Border)
            val kept = model.wods.ideas.kept == exercise.id
            val keep = @Composable {
                Option(stringResource(if (kept) R.string.idea_locked else R.string.idea_keep), kept, exercise.name) { send(IdeaAction.Keep(exercise.id)) }
            }
            val movement = @Composable { modifier: Modifier ->
                Row(modifier.clickable(role = Role.Button) { shown = index }.heightIn(min = 72.dp).padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExerciseMotion(exercise, 44.dp, playing = false)
                    Column {
                        Text(line, fontWeight = FontWeight.SemiBold)
                        if (unilateral(exercise.id)) Text(stringResource(R.string.idea_sides), fontSize = 13.sp, color = EisenColors.MutedForeground)
                    }
                }
            }
            if (largeText()) Column(Modifier.padding(bottom = 8.dp)) {
                movement(Modifier.fillMaxWidth())
                Box(Modifier.padding(start = 8.dp)) { keep() }
            } else Row(Modifier.padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                movement(Modifier.weight(1f))
                keep()
            }
        }
    }
    FilledTonalButton(onClick = { if (saved == null) save() else send(IdeaAction.Save(saved.id, saved.name.ifBlank { workout.name })) },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shapes = pressShapes(16.dp)) {
        Text(stringResource(if (saved == null) R.string.idea_save else R.string.idea_saved))
    }
    OutlinedButton(onClick = { send(IdeaAction.Start) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Icon(Icons.Play, null, Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.shared_start))
    }
    shown?.let { rows.getOrNull(it) }?.let { (exercise, line) -> MotionSheet(exercise, line) { shown = null } }
}

@Composable
private fun NameIdea(workout: Wod, close: () -> Unit, save: (String) -> Unit) {
    val focus = remember { FocusRequester() }
    var name by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(workout.name, TextRange(0, workout.name.length)))
    }
    BackHandler(onBack = close)
    LaunchedEffect(Unit) { focus.requestFocus() }
    Column(Modifier.fillMaxSize().keyboardPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(stringResource(R.string.idea_save), fontSize = 23.sp, fontWeight = FontWeight.Bold)
        OutlinedTextField(name, { if (it.text.length <= MAX_WOD_NAME) name = it }, singleLine = true,
            modifier = Modifier.fillMaxWidth().focusRequester(focus), label = { Text(stringResource(R.string.shared_name)) })
        Button(onClick = { save(name.text) }, enabled = name.text.isNotBlank(),
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shapes = pressShapes(16.dp)) {
            Text(stringResource(R.string.idea_confirm))
        }
        TextButton(onClick = close, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.shared_cancel)) }
    }
}
