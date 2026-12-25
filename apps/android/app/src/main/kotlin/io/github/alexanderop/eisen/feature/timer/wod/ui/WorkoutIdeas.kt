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
import io.github.alexanderop.eisen.feature.timer.WOD_MODES
import io.github.alexanderop.eisen.feature.timer.ui.CardShape
import io.github.alexanderop.eisen.feature.timer.wod.*

private val shuffle = pathIcon("Shuffle", "M3 5h2c5 0 8 14 13 14h3m-3-3 3 3-3 3", "M3 19h2c2 0 3-1 5-4m4-6c2-3 3-4 5-4h2m-3-3 3 3-3 3")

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
            Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = EisenColors.Primary)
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

private val gearLabels = mapOf(
    Gear.NONE to R.string.idea_none, Gear.KB to R.string.idea_kb, Gear.DB to R.string.idea_db,
    Gear.DB2 to R.string.idea_db2, Gear.BAR to R.string.idea_bar, Gear.BARBELL to R.string.idea_barbell,
    Gear.BOX to R.string.idea_box, Gear.ROPE to R.string.idea_rope, Gear.WALL to R.string.idea_wall,
    Gear.BALL to R.string.idea_ball, Gear.RACK to R.string.idea_rack, Gear.BENCH to R.string.idea_bench,
    Gear.TARGET to R.string.idea_target, Gear.ROWER to R.string.idea_rower, Gear.OUTDOORS to R.string.idea_outdoors,
)

@Composable
private fun Option(label: String, on: Boolean, subject: String? = null, change: () -> Unit) {
    val haptics = rememberHaptics()
    FilterChip(on, { haptics.toggle(!on); change() }, label = {
        Text(label, Modifier.semantics { if (subject != null) contentDescription = "$label · $subject" }, fontWeight = FontWeight.SemiBold)
    },
        shape = CircleShape, colors = chipColors(), border = null, modifier = Modifier.heightIn(min = 48.dp))
}

@Composable
private fun Choices(title: Int, content: @Composable FlowRowScope.() -> Unit) {
    Text(stringResource(title), Modifier.padding(top = 6.dp).semantics { heading() }, fontWeight = FontWeight.Bold, fontSize = 18.sp)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), content = content)
}

@Composable
private fun IdeaOptions(f: IdeaFilters, change: (IdeaFilters) -> Unit) {
    var more by rememberSaveable { mutableStateOf(false) }
    Choices(R.string.idea_equipment) {
        for ((gear, label) in gearLabels) {
            if (!more && gear !in f.gear && gear !in listOf(Gear.NONE, Gear.KB, Gear.DB, Gear.DB2, Gear.BAR, Gear.BARBELL)) continue
            Option(stringResource(label), if (gear == Gear.NONE) f.gear.isEmpty() else gear in f.gear) {
                val next = when {
                    gear == Gear.NONE -> emptySet()
                    gear in f.gear -> f.gear - gear
                    gear == Gear.DB -> f.gear - Gear.DB2 + gear
                    gear == Gear.DB2 -> f.gear - Gear.DB + gear
                    else -> f.gear + gear
                }
                change(f.copy(gear = next, focus = if (f.focus == Focus.MIX && Gear.KB !in next) Focus.ANY else f.focus))
            }
        }
        TextButton(onClick = { more = !more }) { Text(stringResource(if (more) R.string.idea_less else R.string.idea_more)) }
    }
    Text(stringResource(R.string.idea_remember), color = EisenColors.MutedForeground, fontSize = 14.sp)
    Choices(R.string.idea_focus) {
        Option(stringResource(R.string.idea_any), f.focus == Focus.ANY) { change(f.copy(focus = Focus.ANY)) }
        if (Gear.KB in f.gear) Option(stringResource(R.string.idea_mix), f.focus == Focus.MIX) { change(f.copy(focus = Focus.MIX)) }
        if (f.gear.isNotEmpty()) Option(stringResource(R.string.idea_body), f.focus == Focus.BODY) { change(f.copy(focus = Focus.BODY)) }
        Option(stringResource(R.string.idea_upper), f.focus == Focus.UPPER) { change(f.copy(focus = Focus.UPPER)) }
    }
    Text(stringResource(R.string.idea_time), fontWeight = FontWeight.Bold, fontSize = 18.sp)
    ChoiceGroup(ideaMinutes, f.minutes, { "$it min" }, { change(f.copy(minutes = it)) })
    Choices(R.string.idea_format) {
        Option(stringResource(R.string.idea_random), f.mode == null) { change(f.copy(mode = null)) }
        for (mode in WOD_MODES) Option(mode.title, f.mode == mode) { change(f.copy(mode = mode)) }
    }
    if (f.mode != TimerMode.TABATA) {
        val efforts = listOf(R.string.idea_easy, R.string.idea_normal, R.string.idea_hard).map { stringResource(it) }
        Text(stringResource(R.string.idea_effort), fontWeight = FontWeight.Bold, fontSize = 18.sp)
        ChoiceGroup(Effort.entries, f.effort, { efforts[it.ordinal] }, { change(f.copy(effort = it)) })
    }
    Choices(R.string.idea_options) {
        Option(stringResource(R.string.idea_nojump), f.noJump) { change(f.copy(noJump = !f.noJump)) }
        Option(stringResource(R.string.idea_standing), f.standing) { change(f.copy(standing = !f.standing)) }
        Option(stringResource(R.string.idea_compact), f.compact) { change(f.copy(compact = !f.compact)) }
        Option(stringResource(R.string.idea_quiet), f.quiet) { change(f.copy(quiet = !f.quiet)) }
        Option(stringResource(R.string.idea_advanced), f.advanced) { change(f.copy(advanced = !f.advanced)) }
    }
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
