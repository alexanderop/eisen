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
    val least = remember(model.state, model.now) { leastTrained(model) }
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
                IdeaOptions(ideas.filters, least) { send(IdeaAction.Change(it)) }
            }
        } else {
            key(current.id) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    IdeaPreview(model, ideas.history.last(), send) { saving = true }
                }
            }
        }
        if (ideas.noMatch) Text(stringResource(if (ideas.filters.standing) R.string.idea_empty_floor else R.string.idea_empty),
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

/** The headline: what is special about this one. */
@Composable
private fun ideaTitle(idea: Idea): String = when (idea.shape) {
    IdeaShape.COUNTDOWN -> idea.workout.scheme.joinToString("-")
    IdeaShape.ROUNDS -> stringResource(R.string.idea_round_count, idea.workout.rounds)
    IdeaShape.STATIONS -> stringResource(R.string.idea_station_count, idea.workout.items.size)
    IdeaShape.CHIPPER, IdeaShape.AMRAP, IdeaShape.TABATA -> stringResource(R.string.idea_exercises, idea.workout.items.size)
}

private fun ideaWhy(idea: Idea): Int = when (idea.shape) {
    IdeaShape.COUNTDOWN -> if (idea.workout.scheme.first() > idea.workout.scheme.last()) R.string.idea_countdown_down else R.string.idea_countdown_up
    IdeaShape.CHIPPER -> R.string.idea_chipper_why
    IdeaShape.ROUNDS -> R.string.idea_rounds_why
    IdeaShape.AMRAP -> R.string.idea_amrap_why
    IdeaShape.STATIONS -> R.string.idea_stations_why
    IdeaShape.TABATA -> R.string.idea_tabata_why
}

@Composable
private fun IdeaPreview(model: Model, shownIdea: WorkoutIdea, send: (IdeaAction) -> Unit, save: () -> Unit) {
    val (filters, idea) = shownIdea
    val workout = idea.workout
    val find = wodFind(model)
    val rows = wodRows(workout, find, model.state.settings.unit)
    val saved = model.state.wods.firstOrNull { it.id == workout.id }
    var shown by rememberSaveable { mutableStateOf<Int?>(null) }
    val estimate = idea.estimate
    val time = if (estimate == null) stringResource(R.string.idea_minutes, filters.minutes)
        else stringResource(R.string.idea_estimate, estimate, filters.minutes)
    Column(Modifier.fillMaxWidth().clip(CardShape).background(EisenColors.Card).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(shapeLabel(idea.shape)) + " · " + time, color = EisenColors.MutedForeground, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Text(ideaTitle(idea), Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = EisenColors.Primary, fontWeight = FontWeight.ExtraBold, fontSize = 27.sp, lineHeight = 30.sp)
        Text(stringResource(ideaWhy(idea)), fontSize = 16.sp)
        // The figures of a long list are in its rows already, and the banner would leave some out.
        if (workout.items.size <= MAX_BANNER_FIGURES) WodBanner(workout, 104.dp, find, Modifier.clip(CardShape), playing = true, fillSlots = true)
        Text(trains(workout).map { stringResource(it?.let(::targetLabel) ?: R.string.idea_cardio) }.joinToString(" · "),
            fontSize = 14.sp, color = EisenColors.MutedForeground)
    }
    if ((directMoves(filters) ?: FEW_DIRECT) < FEW_DIRECT) Text(stringResource(R.string.idea_few), color = EisenColors.Warn, fontSize = 14.sp)
    Column(Modifier.fillMaxWidth().clip(CardShape).background(EisenColors.Card)) {
        rows.forEachIndexed { index, (exercise, line) ->
            if (index > 0) HorizontalDivider(color = EisenColors.Border)
            Row(Modifier.padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).clickable(role = Role.Button) { shown = index }.heightIn(min = 64.dp).padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ExerciseMotion(exercise, 48.dp, playing = false)
                    Column {
                        if (idea.shape == IdeaShape.STATIONS)
                            Text(stringResource(R.string.idea_minute, index + 1), fontSize = 13.sp, color = EisenColors.MutedForeground)
                        Text(line, fontWeight = FontWeight.SemiBold)
                        if (unilateral(exercise.id)) Text(stringResource(R.string.idea_sides), fontSize = 13.sp, color = EisenColors.MutedForeground)
                    }
                }
                val choices = remember(idea, index) { swapChoices(filters, idea, index) }
                ActionIcon(WorkoutIcons.Swap, stringResource(R.string.idea_swap, exercise.name),
                    onClick = { send(IdeaAction.Swap(index)) }, enabled = choices.isNotEmpty())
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
