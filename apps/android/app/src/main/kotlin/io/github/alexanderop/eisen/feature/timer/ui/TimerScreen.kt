package io.github.alexanderop.eisen.feature.timer.ui

import io.github.alexanderop.eisen.feature.workout.ui.outlineHeart
import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import io.github.alexanderop.eisen.core.ui.ActionIcon
import io.github.alexanderop.eisen.core.ui.largeText
import androidx.compose.material3.MaterialTheme
import io.github.alexanderop.eisen.core.ui.ScreenInset
import io.github.alexanderop.eisen.core.ui.DetailHeader
import io.github.alexanderop.eisen.core.ui.ScreenBottom
import io.github.alexanderop.eisen.core.counted
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.feature.timer.MAX_TIMER_ROUNDS
import io.github.alexanderop.eisen.feature.timer.TIMER_MODES
import io.github.alexanderop.eisen.feature.timer.TimerConfig
import io.github.alexanderop.eisen.feature.timer.TimerMode
import io.github.alexanderop.eisen.feature.timer.TimerPreset
import io.github.alexanderop.eisen.core.holdText
import io.github.alexanderop.eisen.feature.timer.timerSeconds
import io.github.alexanderop.eisen.feature.timer.timerSummary
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.TimerPage
import io.github.alexanderop.eisen.app.elm.openWod
import io.github.alexanderop.eisen.app.elm.draft
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.PRESET_NAME_LENGTH
import io.github.alexanderop.eisen.app.elm.TimerSetup
import io.github.alexanderop.eisen.app.elm.callsSummary
import io.github.alexanderop.eisen.app.elm.defaultPresetName
import io.github.alexanderop.eisen.app.elm.presetOf
import io.github.alexanderop.eisen.app.elm.setupChanged
import io.github.alexanderop.eisen.app.elm.setupSaved
import io.github.alexanderop.eisen.app.elm.lastTimerConfig
import io.github.alexanderop.eisen.app.elm.timerCapSeconds
import io.github.alexanderop.eisen.app.elm.timerWheelSeconds
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.pressShapes
import io.github.alexanderop.eisen.core.ui.SwipeHaptics
import io.github.alexanderop.eisen.core.ui.Haptic
import io.github.alexanderop.eisen.core.ui.Icons
import io.github.alexanderop.eisen.core.ui.Wheel
import io.github.alexanderop.eisen.core.ui.WheelBox
import io.github.alexanderop.eisen.core.ui.SecondsWheel
import io.github.alexanderop.eisen.core.ui.DurationRow
import io.github.alexanderop.eisen.core.ui.pathIcon
import io.github.alexanderop.eisen.core.ui.rememberHaptics
import io.github.alexanderop.eisen.feature.timer.boxing.ui.BoxingModeCard
import io.github.alexanderop.eisen.feature.timer.boxing.ui.BoxingSetupScreen
import io.github.alexanderop.eisen.feature.timer.boxing.ui.tint
import io.github.alexanderop.eisen.feature.timer.wod.ui.WodBuilder
import io.github.alexanderop.eisen.feature.timer.wod.ui.WodDetail
import io.github.alexanderop.eisen.feature.timer.wod.ui.WodsPage
import io.github.alexanderop.eisen.feature.timer.wod.ui.WorkoutIdeas
import io.github.alexanderop.eisen.app.elm.IdeaPage

/** What each mode is, in one line on its card. */
@Composable
fun modeLine(mode: TimerMode): String = when (mode) {
    TimerMode.TABATA -> stringResource(R.string.ui_work_and_rest_in_rounds)
    TimerMode.EMOM -> stringResource(R.string.ui_every_minute_on_the_minute)
    TimerMode.AMRAP -> stringResource(R.string.ui_as_many_rounds_as_possible)
    TimerMode.FOR_TIME -> stringResource(R.string.ui_as_fast_as_you_can)
    TimerMode.BOXING -> stringResource(R.string.ui_rounds_with_a_coach_calling_combinations)
    TimerMode.NORWEGIAN -> stringResource(R.string.four_line)
}


internal val VoiceIcon = pathIcon(
    "Voice",
    "M11 4.702a.705.705 0 0 0-1.203-.498L6.413 7.587A1.4 1.4 0 0 1 5.416 8H3a1 1 0 0 0-1 1v6a1 1 0 0 0 1 1h2.416a1.4 1.4 0 0 1 .997.413l3.383 3.384A.705.705 0 0 0 11 19.298z",
    "M16 9a5 5 0 0 1 0 6",
    "M19.364 18.364a9 9 0 0 0 0-12.728",
)
internal val SaveIcon = pathIcon("Save", "m19 21-7-4-7 4V5a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2v16z")

internal val CardShape = RoundedCornerShape(18.dp)

/**
 * The Timer tab: the WODs and the timers on two pages, a WOD's detail, the builder, or the setup of a
 * timer. Which sheet or dialog is open stays here; the rest is in the model ([Model.timerSetup],
 * [Model.wods], [io.github.alexanderop.eisen.app.elm.Navigation.timerPage]).
 */
@Composable
fun TimerScreen(model: Model, dispatch: (Msg) -> Unit) {
    val setup = model.timerSetup
    val draft = model.wods.draft
    val detail = openWod(model)
    val wods = model.nav.timerPage == TimerPage.WODS
    // Out here, so the list is where it was when the lifter comes back from a WOD's detail.
    val wodsList = androidx.compose.foundation.lazy.rememberLazyListState()
    var confirming by rememberSaveable(setup?.presetId) { mutableStateOf(false) }
    val changed = setup != null && setupChanged(model, setup)
    val send: (Msg) -> Unit = { msg ->
        if (changed && msg == Msg.Timer.CloseSetup) confirming = true else dispatch(msg)
    }
    androidx.activity.compose.BackHandler(enabled = changed && setup?.sheet == null && setup?.combo == null) {
        confirming = true
    }
    if (confirming && changed) AlertDialog(
        onDismissRequest = { confirming = false },
        title = { Text(stringResource(R.string.ui_discard_preset_changes)) },
        text = { Text(stringResource(R.string.ui_your_saved_timer_will_stay_as_it_was)) },
        confirmButton = { TextButton(onClick = {
            confirming = false
            dispatch(Msg.Timer.CloseSetup)
        }) { Text(stringResource(R.string.shared_discard_changes)) } },
        dismissButton = { TextButton(onClick = { confirming = false }) { Text(stringResource(R.string.shared_keep_editing)) } },
    )
    when {
        setup != null && setup.config.mode == TimerMode.BOXING -> BoxingSetupScreen(model, setup, send)
        setup != null && setup.config.mode == TimerMode.NORWEGIAN -> FourByFourSetup(model, setup, send)
        setup != null -> TimerSetupScreen(model, setup, send)
        wods && draft != null -> WodBuilder(model, draft, dispatch)
        wods && detail != null -> WodDetail(model, detail, dispatch)
        wods && model.wods.ideas.page != IdeaPage.CLOSED -> WorkoutIdeas(model, dispatch)
        // The WODs page scrolls its heading away, so a short screen has room for its cards under the search.
        wods -> WodsPage(model, wodsList, dispatch) { TimerHeading(model, dispatch) }
        else -> Column(Modifier.fillMaxSize()) {
            TimerHeading(model, dispatch)
            TimerHome(model, dispatch)
        }
    }
}

@Composable
private fun TimerHeading(model: Model, dispatch: (Msg) -> Unit) {
    val title = if (model.nav.timerPage == TimerPage.WODS) R.string.shared_hub_wods else R.string.shared_timer
    Box(Modifier.padding(horizontal = ScreenInset)) {
        DetailHeader(stringResource(title)) { dispatch(Msg.Nav.Back) }
    }
}

@Composable
private fun TimerHome(model: Model, dispatch: (Msg) -> Unit) {
    val columns = if (largeText()) 1 else 2
    val presets = model.state.timerPresets
    val haptics = rememberHaptics()
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    // A tap on the Timer tab while it shows goes back to the top, once per tap.
    var top by rememberSaveable { androidx.compose.runtime.mutableIntStateOf(model.nav.timerTop) }
    LaunchedEffect(model.nav.timerTop) {
        if (model.nav.timerTop != top) {
            top = model.nav.timerTop
            list.animateScrollToItem(0)
        }
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        state = list,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = ScreenBottom, top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "modes") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                for (row in TIMER_MODES.filter { it != TimerMode.BOXING && it != TimerMode.NORWEGIAN }.chunked(columns)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        for (mode in row) {
                            ModeCard(mode, timerSummary(lastTimerConfig(model, mode)), Modifier.weight(1f)) { dispatch(Msg.Timer.Open(mode)) }
                        }
                    }
                }
                FourByFourCard(lastTimerConfig(model, TimerMode.NORWEGIAN)) { dispatch(Msg.Timer.Open(TimerMode.NORWEGIAN)) }
                // The showpiece gets the whole row, with its plan in colour.
                BoxingModeCard(lastTimerConfig(model, TimerMode.BOXING), model.state.knownCombos) { dispatch(Msg.Timer.Open(TimerMode.BOXING)) }
            }
        }
        item(key = "saved") {
            Text(
                stringResource(R.string.ui_saved_timers),
                Modifier.padding(top = 12.dp).semantics { heading() },
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
        if (presets.isEmpty()) {
            item(key = "empty") {
                Text(stringResource(R.string.ui_save_a_timer_to_start_it_again_in_one_tap), color = EisenColors.MutedForeground, fontSize = 15.sp)
            }
        }
        items(presets, key = { it.id }) { preset ->
            val delete: () -> Unit = {
                dispatch(Msg.Timer.DeletePreset(preset.id))
                haptics.perform(Haptic.TAP)
            }
            SwipeToDelete(preset.name, onDelete = delete, modifier = Modifier.animateItem()) {
                PresetRow(preset, onDelete = delete, onOpen = { dispatch(Msg.Timer.OpenPreset(preset.id)) }, onStart = { dispatch(Msg.Timer.StartPreset(preset.id)) })
            }
        }
    }
}

@Composable
private fun ModeCard(mode: TimerMode, summary: String, modifier: Modifier, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = modifier.heightIn(min = 148.dp),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = EisenColors.Card, contentColor = EisenColors.Foreground),
        border = BorderStroke(1.dp, EisenColors.Border),
    ) {
        Column(Modifier.fillMaxWidth().heightIn(min = 148.dp).padding(16.dp)) {
            Box(Modifier.size(width = 28.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(EisenColors.Primary))
            Spacer(Modifier.height(12.dp))
            Text(mode.title, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text(modeLine(mode), style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground, minLines = 2)
            Spacer(Modifier.height(14.dp))
            Text(summary, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = EisenColors.Primary)
        }
    }
}

@Composable
private fun PresetRow(preset: TimerPreset, onDelete: () -> Unit, onOpen: () -> Unit, onStart: () -> Unit) {
    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = EisenColors.Card, contentColor = EisenColors.Foreground),
        border = BorderStroke(1.dp, EisenColors.Border),
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 16.dp, end = 10.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(width = 4.dp, height = 32.dp).clip(RoundedCornerShape(2.dp)).background(EisenColors.Primary))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(preset.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${preset.config.mode.title} · ${timerSummary(preset.config)}",
                    fontSize = 14.sp,
                    color = EisenColors.MutedForeground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            ActionIcon(Icons.Trash, "Delete ${preset.name}", onClick = onDelete, tint = EisenColors.Destructive)
            // Straight into the lead-in; the rest of the row opens the setup.
            ActionIcon(
                Icons.Play,
                "Start ${preset.name}",
                onClick = onStart,
                button = Modifier.size(48.dp),
                glyph = Modifier.size(20.dp),
                tint = EisenColors.OnPrimary,
                container = EisenColors.Primary,
            )
        }
    }
}


private val OnDestructive = Color(0xFF2B0A0A)

/** Swiping a row to the left deletes it, like a workout in the history. TalkBack gets the same as an action. */
@Composable
internal fun SwipeToDelete(name: String, onDelete: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    // Not saved: a row brought back by Undo must come back as a row, not as a swiped-away one.
    val state = remember { SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, positionalThreshold = { it * 0.4f }) }
    SwipeHaptics(state)
    SwipeToDismissBox(
        state = state,
        backgroundContent = {
            if (state.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                Row(
                    Modifier.fillMaxSize().clip(CardShape).background(EisenColors.Destructive).padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Trash, contentDescription = null, tint = OnDestructive)
                    Text(stringResource(R.string.shared_delete), color = OnDestructive, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        },
        modifier = modifier.semantics { customActions = listOf(CustomAccessibilityAction("Delete $name") { onDelete(); true }) },
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        onDismiss = { onDelete() },
    ) {
        content()
    }
}

// The setup

/** "Total 15s", "Total 3:50", or "No limit" for a For Time without a cap. */
private fun totalText(config: TimerConfig): String = timerSeconds(config)?.let { "Total ${holdText(it)}" } ?: "No limit"

@Composable
private fun TimerSetupScreen(model: Model, setup: TimerSetup, dispatch: (Msg) -> Unit) {
    val config = setup.config
    val mode = config.mode
    val calls = model.state.settings.timerCalls
    var voiceOpen by rememberSaveable { mutableStateOf(false) }
    var heartOpen by rememberSaveable { mutableStateOf(false) }
    val preset = presetOf(model, setup)
    fun edit(change: (TimerConfig) -> TimerConfig) = dispatch(Msg.Timer.Edit(change(config)))

    Column(Modifier.fillMaxSize()) {
        SetupHeader(mode, dispatch, setup.fromTrain)
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            // A 360×640 phone gets smaller wheel rows, so Start never leaves the screen.
            val row = if (maxHeight < 420.dp) 44.dp else 52.dp
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (preset != null) {
                    // The saved timer's name, renamed by stringResource(R.string.ui_update_preset) together with the numbers.
                    OutlinedTextField(
                        value = setup.name,
                        onValueChange = { dispatch(Msg.Timer.EditName(it)) },
                        label = { Text(stringResource(R.string.shared_name)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                // One wheel alone stays wheel-sized in the middle instead of stretching across the screen.
                val single = mode == TimerMode.AMRAP || mode == TimerMode.FOR_TIME
                DurationRow(Modifier.fillMaxWidth(if (single) 0.6f else 1f).align(Alignment.CenterHorizontally)) { editing ->
                    when (mode) {
                        TimerMode.TABATA -> {
                            SecondsWheel(stringResource(R.string.ui_work), config.work, timerWheelSeconds(5, 600, config.work), row, Modifier.weight(1f), editing) { v -> edit { it.copy(work = v) } }
                            SecondsWheel(stringResource(R.string.shared_rest), config.rest, timerWheelSeconds(5, 300, config.rest), row, Modifier.weight(1f), editing) { v -> edit { it.copy(rest = v) } }
                            if (editing.value == null) RoundsWheel(config.rounds, row, Modifier.weight(1f)) { v -> edit { it.copy(rounds = v) } }
                        }
                        TimerMode.EMOM -> {
                            SecondsWheel(stringResource(R.string.ui_every), config.work, timerWheelSeconds(10, 600, config.work), row, Modifier.weight(1f), editing) { v -> edit { it.copy(work = v) } }
                            if (editing.value == null) RoundsWheel(config.rounds, row, Modifier.weight(1f)) { v -> edit { it.copy(rounds = v) } }
                        }
                        TimerMode.AMRAP ->
                            SecondsWheel(stringResource(R.string.shared_time), config.work, timerWheelSeconds(30, 3600, config.work), row, Modifier.weight(1f), editing) { v -> edit { it.copy(work = v) } }
                        TimerMode.FOR_TIME ->
                            SecondsWheel(stringResource(R.string.shared_time_cap), config.work, timerCapSeconds(config.work), row, Modifier.weight(1f), editing, off = stringResource(R.string.shared_off)) { v -> edit { it.copy(work = v) } }
                        // These have a setup of their own, see BoxingSetup.kt and FourByFour.kt.
                        TimerMode.BOXING, TimerMode.NORWEGIAN -> Unit
                    }
                }
                Text(
                    totalText(config),
                    Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = EisenColors.Foreground,
                )
                SetupRow(outlineHeart, stringResource(R.string.strength_heart_title), heartGoalSummary(model.heart, config)) { heartOpen = true }
                SetupRow(VoiceIcon, stringResource(R.string.shared_voice), callsSummary(calls)) { voiceOpen = true }
                PresetRows(model, setup, dispatch)
            }
        }
        Button(
            onClick = { dispatch(Msg.Timer.Start) },
            modifier = Modifier.fillMaxWidth().padding(16.dp).height(64.dp),
            shapes = pressShapes(16.dp),
        ) {
            Text(stringResource(R.string.shared_start), fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        }
    }

    if (voiceOpen) VoiceSheet(calls, dispatch, onClose = { voiceOpen = false })
    if (heartOpen) HeartGoalSheet(model.heart, config, dispatch, onSet = { goal -> edit { it.copy(heart = goal) } }) { heartOpen = false }

}

/** Back, the mode's name and what it is. */
@Composable
internal fun SetupHeader(mode: TimerMode, dispatch: (Msg) -> Unit, fromTrain: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        ActionIcon(Icons.Back, stringResource(if (fromTrain) R.string.shared_back else R.string.ui_back_to_the_timers), onClick = { dispatch(Msg.Timer.CloseSetup) })
        Column(Modifier.weight(1f)) {
            Text(if (mode == TimerMode.BOXING) stringResource(R.string.shared_hub_boxing) else mode.title, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp, modifier = Modifier.semantics { heading() })
            Text(modeLine(mode), fontSize = 14.sp, color = EisenColors.MutedForeground, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** stringResource(R.string.ui_update_preset) when the setup differs from its saved timer, and stringResource(R.string.ui_save_as_preset) or, saved as it is, stringResource(R.string.shared_saved). */
@Composable
internal fun PresetRows(model: Model, setup: TimerSetup, dispatch: (Msg) -> Unit) {
    var naming by rememberSaveable { mutableStateOf(false) }
    if (naming) {
        PresetName(defaultPresetName(setup.config.mode, model.state.timerPresets),
            onSave = {
                dispatch(Msg.Timer.SavePreset(it))
                naming = false
            },
            onClose = { naming = false },
        )
        return
    }
    val preset = presetOf(model, setup)
    if (setupChanged(model, setup)) {
        SetupRow(SaveIcon, stringResource(R.string.ui_update_preset), "Save the name and these numbers to ${preset?.name}") { dispatch(Msg.Timer.UpdatePreset) }
    }
    // Confirmed in place: no snackbar over the Start button.
    if (setupSaved(model, setup) && !setupChanged(model, setup)) {
        SetupRow(SaveIcon, stringResource(R.string.shared_saved), stringResource(R.string.ui_in_your_saved_timers), enabled = false) {}
    } else {
        SetupRow(SaveIcon, stringResource(R.string.ui_save_as_preset), stringResource(R.string.ui_start_it_again_in_one_tap), onClick = { naming = true })
    }
}

@Composable
internal fun SetupRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(EisenColors.Card)
            .border(1.dp, EisenColors.Border, RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 60.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val tone = if (enabled) EisenColors.Foreground else EisenColors.MutedForeground
        Icon(icon, contentDescription = null, tint = tone, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = tone)
            Text(value, fontSize = 13.sp, color = EisenColors.MutedForeground, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (enabled) Icon(Icons.ChevronRight, contentDescription = null, tint = EisenColors.MutedForeground, modifier = Modifier.size(18.dp))
    }
}

@Composable
internal fun RoundsWheel(value: Int, row: Dp, modifier: Modifier, max: Int = MAX_TIMER_ROUNDS, onChange: (Int) -> Unit) {
    val choices = remember(max) { (1..max.coerceAtMost(MAX_TIMER_ROUNDS)).toList() }
    WheelBox("Rounds", modifier) {
        Wheel(
            labels = remember { choices.map { it.toString() } },
            selected = (value - 1).coerceIn(0, choices.lastIndex),
            onSettle = { onChange(choices[it]) },
            label = "Rounds",
            spoken = { if (it == 0) "1 round" else "${it + 1} rounds" },
            rowHeight = row,
        )
    }
}

@Composable
private fun PresetName(initial: String, onSave: (String) -> Unit, onClose: () -> Unit) {
    var text by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length)))
    }
    val focus = remember { FocusRequester() }
    androidx.activity.compose.BackHandler(onBack = onClose)
    LaunchedEffect(Unit) { focus.requestFocus() }
    OutlinedTextField(
        value = text,
        onValueChange = { if (it.text.length <= PRESET_NAME_LENGTH) text = it },
        label = { Text(stringResource(R.string.ui_preset_name)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { if (text.text.isNotBlank()) onSave(text.text) }),
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        TextButton(onClick = onClose) { Text(stringResource(R.string.shared_cancel)) }
        TextButton(enabled = text.text.isNotBlank(), onClick = { onSave(text.text) }) { Text(stringResource(R.string.shared_save)) }
    }
}
