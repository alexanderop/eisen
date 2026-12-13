package io.github.alexanderop.eisen.feature.timer.boxing.ui

import io.github.alexanderop.eisen.core.ui.scrollFade
import io.github.alexanderop.eisen.core.counted
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.feature.timer.boxing.BOXING_BURNOUTS
import io.github.alexanderop.eisen.feature.timer.boxing.BOXING_COMBOS
import io.github.alexanderop.eisen.feature.timer.boxing.BOXING_CUE_LEVELS
import io.github.alexanderop.eisen.feature.timer.boxing.BOXING_ROOMS
import io.github.alexanderop.eisen.feature.timer.boxing.BoxingCues
import io.github.alexanderop.eisen.feature.timer.boxing.BoxingRoom
import io.github.alexanderop.eisen.feature.timer.boxing.BoxingStance
import io.github.alexanderop.eisen.feature.timer.boxing.KnownCombos
import io.github.alexanderop.eisen.feature.timer.boxing.MAX_OWN_COMBOS
import io.github.alexanderop.eisen.feature.timer.boxing.OwnCombo
import io.github.alexanderop.eisen.feature.timer.boxing.burnoutOf
import io.github.alexanderop.eisen.feature.timer.boxing.cueLevel
import io.github.alexanderop.eisen.feature.timer.boxing.burnoutText
import io.github.alexanderop.eisen.feature.timer.boxing.remindersText
import io.github.alexanderop.eisen.feature.timer.boxing.stanceKey
import io.github.alexanderop.eisen.feature.timer.boxing.BOXING_PACES
import io.github.alexanderop.eisen.feature.timer.boxing.BOXING_SPLITS
import io.github.alexanderop.eisen.feature.timer.boxing.BOXING_TEMPLATES
import io.github.alexanderop.eisen.feature.timer.boxing.BOXING_THEMES
import io.github.alexanderop.eisen.feature.timer.boxing.BoxingCombo
import io.github.alexanderop.eisen.feature.timer.boxing.BoxingPlan
import io.github.alexanderop.eisen.feature.timer.boxing.BoxingRound
import io.github.alexanderop.eisen.feature.timer.boxing.BoxingStyle
import io.github.alexanderop.eisen.feature.timer.boxing.BoxingTheme
import io.github.alexanderop.eisen.feature.timer.boxing.MAX_BOXING_REST_SECONDS
import io.github.alexanderop.eisen.feature.timer.boxing.MAX_BOXING_ROUNDS
import io.github.alexanderop.eisen.feature.timer.boxing.MAX_BOXING_ROUND_SECONDS
import io.github.alexanderop.eisen.feature.timer.boxing.MIN_BOXING_REST_SECONDS
import io.github.alexanderop.eisen.feature.timer.boxing.MIN_BOXING_ROUND_SECONDS
import io.github.alexanderop.eisen.feature.timer.TimerCalls
import io.github.alexanderop.eisen.feature.timer.TimerConfig
import io.github.alexanderop.eisen.feature.timer.TimerMode
import io.github.alexanderop.eisen.feature.timer.boxing.boxingPlan
import io.github.alexanderop.eisen.core.holdText
import io.github.alexanderop.eisen.feature.timer.boxing.paceOf
import io.github.alexanderop.eisen.feature.timer.boxing.roundCombos
import io.github.alexanderop.eisen.feature.timer.boxing.roundSummary
import io.github.alexanderop.eisen.feature.timer.boxing.templatePlan
import io.github.alexanderop.eisen.feature.timer.boxing.themeCombos
import io.github.alexanderop.eisen.feature.timer.timerSummary
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.feature.timer.boxing.NUMBERS_KEY
import io.github.alexanderop.eisen.app.elm.TimerSetup
import io.github.alexanderop.eisen.app.elm.ComboBuild
import io.github.alexanderop.eisen.app.elm.PickChoice
import io.github.alexanderop.eisen.app.elm.pickChoice
import io.github.alexanderop.eisen.app.elm.boxingCallsSummary
import io.github.alexanderop.eisen.feature.timer.boxing.callsText
import io.github.alexanderop.eisen.feature.timer.boxing.comboGroups
import io.github.alexanderop.eisen.feature.timer.boxing.comboTotal
import io.github.alexanderop.eisen.feature.timer.boxing.drillOf
import io.github.alexanderop.eisen.app.elm.defaultPresetName
import io.github.alexanderop.eisen.feature.timer.boxing.pickText
import io.github.alexanderop.eisen.feature.timer.boxing.planTotal
import io.github.alexanderop.eisen.app.elm.presetOf
import io.github.alexanderop.eisen.app.elm.roundCalls
import io.github.alexanderop.eisen.feature.timer.boxing.roundDetail
import io.github.alexanderop.eisen.feature.timer.boxing.themeExample
import io.github.alexanderop.eisen.app.elm.timerWheelSeconds
import io.github.alexanderop.eisen.core.ui.ChoiceGroup
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.pressShapes
import io.github.alexanderop.eisen.core.ui.Haptic
import io.github.alexanderop.eisen.core.ui.Icons
import io.github.alexanderop.eisen.core.ui.ReorderableColumnItem
import io.github.alexanderop.eisen.core.ui.pathIcon
import io.github.alexanderop.eisen.core.ui.rememberColumnReorderState
import io.github.alexanderop.eisen.core.ui.rememberFullSheetState
import io.github.alexanderop.eisen.core.ui.rememberHaptics
import io.github.alexanderop.eisen.core.ui.Haptics
import io.github.alexanderop.eisen.core.ui.reorderContainer
import io.github.alexanderop.eisen.core.ui.reorderHandle
import kotlin.math.ceil
import io.github.alexanderop.eisen.feature.timer.ui.CardShape
import io.github.alexanderop.eisen.feature.timer.ui.NameDialog
import io.github.alexanderop.eisen.feature.timer.ui.PresetRows
import io.github.alexanderop.eisen.feature.timer.ui.RoundsWheel
import io.github.alexanderop.eisen.feature.timer.ui.SecondsWheel
import io.github.alexanderop.eisen.feature.timer.ui.SetupHeader
import io.github.alexanderop.eisen.feature.timer.ui.SetupRow
import io.github.alexanderop.eisen.feature.timer.ui.VoiceIcon
import io.github.alexanderop.eisen.feature.timer.ui.VoiceSheet
import io.github.alexanderop.eisen.feature.timer.ui.modeLine

/*
 * The boxing timer's card on the Timers page and its setup: the fight card of rounds, the templates,
 * the calls, and the round sheet with the combinations to pick. Every edit is a Msg; the open round
 * sheet is `TimerSetup.sheet`.
 */

/** A theme's colour, the same as in the PWA. */
internal val BoxingTheme.tint: Color get() = Color(color)

/** The darker half of a theme's colour: the power stretches of a split round. */
internal val BoxingTheme.shade: Color get() = lerp(tint, Color.Black, 0.42f)

private val ChevronLeft = pathIcon("ChevronLeft", "m15 18-6-6 6-6")
private val PlayIcon = pathIcon("Play", "M7 4.5v15l12-7.5z", filled = true)
private val CopyIcon = pathIcon("Copy", "M8 8h12v12H8z", "M4 16V4h12")
private val UndoIcon = pathIcon("Undo", "M9 14 4 9l5-5", "M4 9h10.5a5.5 5.5 0 0 1 0 11H11")

// Lucide's grip-vertical, as in the routine editor and the WOD builder.
private val Grip = pathIcon(
    "GripVertical",
    "M7 5a2 2 0 1 0 4 0a2 2 0 1 0-4 0zM13 5a2 2 0 1 0 4 0a2 2 0 1 0-4 0z" +
        "M7 12a2 2 0 1 0 4 0a2 2 0 1 0-4 0zM13 12a2 2 0 1 0 4 0a2 2 0 1 0-4 0z" +
        "M7 19a2 2 0 1 0 4 0a2 2 0 1 0-4 0zM13 19a2 2 0 1 0 4 0a2 2 0 1 0-4 0z",
    filled = true,
)

private val RowShape = RoundedCornerShape(14.dp)
private val TileShape = RoundedCornerShape(16.dp)

/** What the setup shows as an example of the calls: a real combination. */
private val EXAMPLE: BoxingCombo = BOXING_COMBOS.first { it.id == "jab-cross-hook" }

internal fun shown(combo: BoxingCombo, style: BoxingStyle): String = if (style == BoxingStyle.NUMBERS) combo.numbers else combo.names

/** A label over a part of the setup. */
@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text.uppercase(),
            Modifier.weight(1f).semantics { heading() },
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.1.em,
            color = EisenColors.MutedForeground,
        )
        trailing()
    }
}

/** One dot per round in its theme's colour: the plan at a glance on the mode card. */
@Composable
private fun PlanDots(plan: BoxingPlan, size: Dp = 12.dp) {
    Row(horizontalArrangement = Arrangement.spacedBy(size / 2), verticalAlignment = Alignment.CenterVertically) {
        for (round in plan.rounds) Box(Modifier.size(size).clip(CircleShape).background(round.theme.tint))
    }
}

// The Timers page

/** The boxing card over the whole width of the Timers page, with the plan as dots. */
@Composable
internal fun BoxingModeCard(config: TimerConfig, known: KnownCombos, onClick: () -> Unit) {
    val plan = boxingPlan(known.forSession(config).boxing, config.rounds)
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = EisenColors.Card, contentColor = EisenColors.Foreground),
        border = BorderStroke(1.dp, EisenColors.Border),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Box(Modifier.size(width = 28.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(EisenColors.Primary))
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(TimerMode.BOXING.title, Modifier.weight(1f), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                Text(timerSummary(config), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = EisenColors.Primary, maxLines = 1)
            }
            Spacer(Modifier.height(4.dp))
            Text(if (known.enabled) knownSummary(known) else modeLine(TimerMode.BOXING), fontSize = 14.sp, lineHeight = 18.sp, color = EisenColors.MutedForeground)
            Spacer(Modifier.height(14.dp))
            Box(Modifier.clearAndSetSemantics { contentDescription = plan.rounds.joinToString(", ") { it.theme.title } }) { PlanDots(plan) }
        }
    }
}

// The timeline, on the result screen

/**
 * The whole workout to scale: a segment per round in its theme's colour, the rests as thin dark gaps
 * between them. A round split into speed and power shows its stretches as lighter and darker stripes.
 */
@Composable
internal fun BoxingTimeline(config: TimerConfig, modifier: Modifier = Modifier, height: Dp = 22.dp) {
    val plan = boxingPlan(config.boxing, config.rounds)
    Row(modifier.fillMaxWidth().height(height), verticalAlignment = Alignment.CenterVertically) {
        plan.rounds.forEachIndexed { index, round ->
            Box(
                Modifier
                    .weight(config.work.toFloat())
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(6.dp))
                    .semantics { contentDescription = "Round ${index + 1}: ${roundSummary(round)}" },
            ) { Stripes(round, config.work, vertical = true) }
            if (index < plan.rounds.lastIndex) {
                Box(Modifier.weight(config.rest.toFloat()).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    Box(Modifier.fillMaxWidth().padding(horizontal = 2.dp).height(2.dp).clip(RoundedCornerShape(1.dp)).background(EisenColors.Border))
                }
            }
        }
    }
}

/**
 * A round's colour, with its speed and power stretches as lighter and darker stripes: across the
 * time of a round on the timeline ([vertical] cuts), in bands on a round's tile.
 */
@Composable
private fun Stripes(round: BoxingRound, work: Int, vertical: Boolean, modifier: Modifier = Modifier) {
    val tint = round.theme.tint
    val shade = round.theme.shade
    Canvas(modifier.fillMaxSize()) {
        drawRect(tint)
        // A non-stop finish: the end of the round hatched, across the time on the timeline, at the bottom of a tile.
        val burn = burnoutOf(round, work)
        if (burn > 0) {
            val length = if (vertical) size.width else size.height
            val cap = if (vertical) length * burn / work else maxOf(length * 0.28f, 14.dp.toPx())
            val from = length - cap
            val step = 7.dp.toPx()
            clipRect(left = if (vertical) from else 0f, top = if (vertical) 0f else from) {
                drawRect(Color.White.copy(alpha = 0.28f))
                var x = -size.height
                while (x < size.width + size.height) {
                    drawLine(shade, Offset(x, size.height), Offset(x + size.height, 0f), strokeWidth = 2.5.dp.toPx())
                    x += step
                }
            }
        }
        if (round.split <= 0) return@Canvas
        val stretches = if (vertical) ceil(work / round.split.toDouble()).toInt() else 4
        val length = if (vertical) size.width else size.height
        for (stretch in 1 until stretches step 2) {
            val from = if (vertical) length * stretch * round.split / work else length * stretch / stretches
            val to = if (vertical) minOf(length, length * (stretch + 1) * round.split / work) else length * (stretch + 1) / stretches
            if (vertical) drawRect(shade, topLeft = Offset(from, 0f), size = Size(to - from, size.height))
            else drawRect(shade, topLeft = Offset(0f, from), size = Size(size.width, to - from))
        }
    }
}

// The setup

@Composable
internal fun BoxingSetupScreen(model: Model, setup: TimerSetup, dispatch: (Msg) -> Unit) {
    val config = setup.config
    val plan = boxingPlan(config.boxing, config.rounds)
    val calls = model.state.settings.timerCalls
    val known = model.state.knownCombos
    val session = known.forSession(config)
    val sessionRounds = session.boxing?.rounds ?: plan.rounds
    var choosingKnown by rememberSaveable { mutableStateOf(false) }
    var voiceOpen by rememberSaveable { mutableStateOf(false) }
    var naming by rememberSaveable { mutableStateOf(false) }
    val preset = presetOf(model, setup)
    val haptics = rememberHaptics()
    fun edit(change: (TimerConfig) -> TimerConfig) = dispatch(Msg.Timer.Edit(change(config)))
    val scroll = rememberScrollState()
    // A round is known by its place: the plan can hold the same round twice.
    val reorder = rememberColumnReorderState(
        keys = plan.rounds.indices.toList(),
        onMove = { from, to -> dispatch(Msg.Timer.MoveRound(from, to)) },
        scrollState = scroll,
    )

    Column(Modifier.fillMaxSize()) {
        SetupHeader(TimerMode.BOXING, dispatch)
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val row = if (maxHeight < 420.dp) 44.dp else 52.dp
            Column(
                Modifier.fillMaxSize().reorderContainer(reorder).verticalScroll(scroll).padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (preset != null) {
                    OutlinedTextField(
                        value = setup.name,
                        onValueChange = { dispatch(Msg.Timer.EditName(it)) },
                        label = { Text("Name") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    RoundsWheel(config.rounds, row, Modifier.weight(1f), max = MAX_BOXING_ROUNDS) { v -> edit { it.copy(rounds = v) } }
                    SecondsWheel("Round", config.work, timerWheelSeconds(MIN_BOXING_ROUND_SECONDS, MAX_BOXING_ROUND_SECONDS, config.work), row, Modifier.weight(1f)) { v -> edit { it.copy(work = v) } }
                    SecondsWheel("Rest", config.rest, timerWheelSeconds(MIN_BOXING_REST_SECONDS, MAX_BOXING_REST_SECONDS, config.rest), row, Modifier.weight(1f)) { v -> edit { it.copy(rest = v) } }
                }

                SetupRow(Icons.Check, "Combinations I know", knownSummary(known)) { choosingKnown = true }

                SectionLabel("Templates")
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    val templates = rememberScrollState()
                    Row(
                        Modifier.weight(1f).scrollFade(templates).horizontalScroll(templates),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BOXING_TEMPLATES.forEachIndexed { index, template ->
                            val applied = templatePlan(template.rounds, config.rounds, plan) == plan
                            TemplateChip(template.name, template.hint, applied) {
                                dispatch(Msg.Timer.ApplyTemplate(index))
                                haptics.perform(Haptic.TAP)
                            }
                        }
                    }
                    // The Undo of a template stands beside the chips, not in a snackbar over Start.
                    if (setup.template != null) {
                        Spacer(Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = { dispatch(Msg.Timer.UndoTemplate) },
                            modifier = Modifier.heightIn(min = 48.dp).semantics { liveRegion = LiveRegionMode.Polite },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(containerColor = EisenColors.Primary, contentColor = EisenColors.OnPrimary),
                        ) {
                            Icon(UndoIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Undo", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                        }
                    }
                }

                // The fight card: the plan drawn once, as its rounds.
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(planTotal(config), Modifier.weight(1f).semantics { heading() }, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    if (config.rounds > 1) {
                        Box(Modifier.size(width = 18.dp, height = 2.dp).background(EisenColors.MutedForeground))
                        Spacer(Modifier.width(6.dp))
                        Text("rest ${holdText(config.rest)}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = EisenColors.MutedForeground)
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    sessionRounds.forEachIndexed { index, round ->
                        key(index) {
                            ReorderableColumnItem(reorder, key = index, shape = TileShape) {
                                RoundTile(
                                    index = index,
                                    round = round,
                                    work = config.work,
                                    handle = Modifier.reorderHandle(reorder, index, enabled = plan.rounds.size > 1),
                                    canMove = plan.rounds.size > 1,
                                    moves = buildList {
                                        if (index > 0) add(CustomAccessibilityAction("Move earlier") { dispatch(Msg.Timer.MoveRound(index, index - 1)); true })
                                        if (index < plan.rounds.lastIndex) add(CustomAccessibilityAction("Move later") { dispatch(Msg.Timer.MoveRound(index, index + 1)); true })
                                    },
                                ) { dispatch(Msg.Timer.OpenRound(index)) }
                            }
                        }
                    }
                }

                SectionLabel("My combos")
                OwnCombos(plan, onPlay = { dispatch(Msg.Timer.PlayCombo(it)) }, onEdit = { id -> dispatch(if (id.isEmpty()) Msg.Timer.NewCombo(null) else Msg.Timer.EditOwn(id)) })

                SectionLabel("Calls")
                CallsChoice(plan.style) { dispatch(Msg.Timer.SetStyle(it)) }
                RoomChoice(plan.room) { dispatch(Msg.Timer.SetRoom(it)) }
                StanceChoice(plan.stance) { dispatch(Msg.Timer.SetStance(it)) }

                SetupRow(VoiceIcon, "Voice", boxingCallsSummary(calls)) { voiceOpen = true }
                PresetRows(model, setup, dispatch) { naming = true }
            }
        }
        Button(
            onClick = { dispatch(Msg.Timer.Start) },
            modifier = Modifier.fillMaxWidth().padding(16.dp).height(64.dp),
            shapes = pressShapes(16.dp),
        ) {
            Text("Start", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        }
    }

    if (choosingKnown) KnownSheet(plan, known, dispatch) { choosingKnown = false }
    if (setup.sheet != null) RoundSheet(setup, known, calls, dispatch) { round -> dispatch(Msg.Timer.NewCombo(round)) }
    setup.combo?.let { combo ->
        // Which builder is open decides what Save does: see `ComboBuild`.
        val editing = (combo as? ComboBuild.Edit)?.let { edit -> plan.own.firstOrNull { it.id == edit.id } }
        if (combo is ComboBuild.Edit && editing == null) return@let
        ComboBuilder(
            editing = editing,
            style = plan.style,
            onListen = { dispatch(Msg.Timer.ListenMoves(it)) },
            onSave = { moves ->
                dispatch(Msg.Timer.SaveOwn(editing?.id, moves, (combo as? ComboBuild.New)?.round))
                haptics.perform(Haptic.TAP)
            },
            onDelete = editing?.let { { dispatch(Msg.Timer.DeleteOwn(it.id)) } },
            onClose = { dispatch(Msg.Timer.CloseCombo) },
        )
    }
    if (voiceOpen) VoiceSheet(calls, dispatch, onClose = { voiceOpen = false }, boxing = true)
    if (naming) {
        NameDialog(
            initial = defaultPresetName(TimerMode.BOXING, model.state.timerPresets),
            onSave = {
                dispatch(Msg.Timer.SavePreset(it))
                naming = false
            },
            onClose = { naming = false },
        )
    }
}

/** A template by its name. TalkBack hears its hint too. */
@Composable
private fun TemplateChip(name: String, hint: String, applied: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier
            .clip(shape)
            .background(if (applied) EisenColors.Primary.copy(alpha = 0.12f) else EisenColors.Card)
            .border(if (applied) 2.dp else 1.dp, if (applied) EisenColors.Primary else EisenColors.Border, shape)
            .clickable(role = Role.Button, onClickLabel = "Apply") { onClick() }
            .clearAndSetSemantics { contentDescription = "$name template. $hint" }
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(name, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = EisenColors.Foreground, maxLines = 1)
    }
}

/**
 * One round of the fight card: a wide block in its theme's colour with its number (in stripes when it
 * is split into speed and power), its theme large and what it does, and the handle to drag it.
 */
@Composable
private fun RoundTile(
    index: Int,
    round: BoxingRound,
    work: Int,
    handle: Modifier,
    canMove: Boolean,
    moves: List<CustomAccessibilityAction>,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(TileShape)
            .background(EisenColors.Card)
            .border(1.dp, EisenColors.Border, TileShape)
            .clickable(role = Role.Button, onClickLabel = "Edit round ${index + 1}", onClick = onClick)
            .semantics(mergeDescendants = true) { customActions = moves }
            .heightIn(min = 76.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(56.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
            Stripes(round, work, vertical = false)
            Text("${index + 1}", color = EisenColors.OnPrimary, fontSize = 24.sp, fontWeight = FontWeight.Black)
        }
        Column(Modifier.weight(1f).padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp)) {
            Text(round.theme.title, fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.ExtraBold, color = EisenColors.Foreground, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(roundDetail(round), fontSize = 14.sp, color = EisenColors.MutedForeground, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (canMove) {
            Box(handle.size(48.dp), contentAlignment = Alignment.Center) {
                Icon(Grip, contentDescription = null, tint = EisenColors.MutedForeground, modifier = Modifier.size(20.dp))
            }
        } else {
            Spacer(Modifier.width(12.dp))
        }
    }
}

/** "Names" or "Numbers", with a real combination as it would be shown, and the key of the numbers. */
@Composable
private fun CallsChoice(style: BoxingStyle, onChange: (BoxingStyle) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ChoiceGroup(listOf(BoxingStyle.NAMES, BoxingStyle.NUMBERS), style, { if (it == BoxingStyle.NUMBERS) "Numbers" else "Names" }, onChange)
        Column(
            Modifier.fillMaxWidth().clip(RowShape).background(EisenColors.Card).border(1.dp, EisenColors.Border, RowShape).padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(shown(EXAMPLE, style), fontSize = 26.sp, fontWeight = FontWeight.Black, color = EisenColors.Foreground, textAlign = TextAlign.Center, maxLines = 1)
            Text(
                if (style == BoxingStyle.NUMBERS) "the coach says “One, two, three”" else "the coach says “Jab, cross, hook”",
                fontSize = 13.sp,
                color = EisenColors.MutedForeground,
            )
        }
        // "B to the body" stays on one line.
        Text(NUMBERS_KEY.replace("B to the body", "B\u00A0to\u00A0the\u00A0body"), Modifier.fillMaxWidth(), fontSize = 13.sp, color = EisenColors.MutedForeground, textAlign = TextAlign.Center)
    }
}

/** "Time to throw": how long the coach waits for a combination, with the hint of the chosen one. */
@Composable
private fun RoomChoice(room: BoxingRoom, onChange: (BoxingRoom) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Time to throw", fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
        ChoiceGroup(BOXING_ROOMS, room, { it.title }, onChange, description = { "${it.title}. ${it.hint}" })
        Text(room.hint, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, fontSize = 13.sp, color = EisenColors.MutedForeground)
    }
}

/** "Orthodox" or "Southpaw". It only changes the key of which hand throws what. */
@Composable
private fun StanceChoice(stance: BoxingStance, onChange: (BoxingStance) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Stance", fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
        ChoiceGroup(BoxingStance.entries, stance, { it.title }, onChange)
        Text(stanceKey(stance), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, fontSize = 13.sp, color = EisenColors.MutedForeground)
    }
}

// The round sheet

/**
 * One round: its theme, which of its combinations, the pace, speed and power, and what can be done
 * with the round. It keeps its height whatever the theme, so nothing jumps under the thumb; "Done"
 * stays at its bottom.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoundSheet(setup: TimerSetup, known: KnownCombos, calls: TimerCalls, dispatch: (Msg) -> Unit, onBuild: (Int) -> Unit) {
    val sheet = setup.sheet ?: return
    val index = sheet.index
    val config = setup.config
    val plan = boxingPlan(config.boxing, config.rounds)
    val round = plan.rounds.getOrNull(index) ?: return
    val session = known.forSession(config)
    val coached = session.boxing?.rounds?.getOrNull(index) ?: round
    val sessionOwn = session.boxing?.own.orEmpty()
    val haptics = rememberHaptics()
    val sheetState = rememberFullSheetState()
    fun change(next: BoxingRound) {
        dispatch(Msg.Timer.EditRound(index, next))
        haptics.perform(Haptic.STEP)
    }
    val free = round.theme == BoxingTheme.FREESTYLE
    val build = round.theme == BoxingTheme.BUILD
    val own = plan.own
    ModalBottomSheet(onDismissRequest = { dispatch(Msg.Timer.CloseRound) }, sheetState = sheetState, containerColor = EisenColors.Card) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.94f)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { dispatch(Msg.Timer.OpenRound(index - 1)) }, enabled = index > 0) {
                    Icon(ChevronLeft, contentDescription = "Previous round")
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Round ${index + 1}", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.semantics { heading() })
                    Text("of ${config.rounds}", fontSize = 13.sp, color = EisenColors.MutedForeground)
                }
                IconButton(onClick = { dispatch(Msg.Timer.OpenRound(index + 1)) }, enabled = index < config.rounds - 1) {
                    Icon(Icons.ChevronRight, contentDescription = "Next round")
                }
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ThemeGrid(round.theme, plan.style, own) { theme ->
                    // "My combos" without any opens the builder: the new combination makes this round one.
                    if (theme == BoxingTheme.OWN && own.isEmpty()) onBuild(index) else change(round.copy(theme = theme))
                }
                if (known.enabled && !free) {
                    val note = if (coached.theme != round.theme) "Using your known mix for this round" else "Known combinations only"
                    val pool = roundCombos(coached, sessionOwn)
                    Text("$note · ${counted(pool.size, "combination")}", color = EisenColors.Primary, fontWeight = FontWeight.Bold)
                    Text(pool.joinToString("  /  ", limit = 4) { shown(it, plan.style) }, fontSize = 14.sp, color = EisenColors.MutedForeground)
                } else {
                    Text(
                        if (free) round.theme.hint else "${round.theme.hint} · ${comboTotal(round.theme, own)}",
                        fontSize = 14.sp,
                        color = EisenColors.MutedForeground,
                    )
                }

                if (free) {
                    // In place of the coach's settings, one calm block of about their height.
                    CalmBlock("No combinations in a freestyle round. You box, the clock runs.", 196.dp)
                    CuesRow(round) { change(round.copy(cues = it)) }
                } else {
                    if (!build && !known.enabled) SheetRow(pickText(round, own), "Choose the combinations of this round") { dispatch(Msg.Timer.OpenPicks) }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Pace", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        val pace = paceOf(round.every)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (option in BOXING_PACES) {
                                Chip(
                                    option.name,
                                    selected = option.name == pace,
                                    tint = round.theme.tint,
                                    modifier = Modifier.weight(1f),
                                    description = "${option.name}: a call every ${counted(option.every, "second")}",
                                ) { change(round.copy(every = option.every)) }
                            }
                        }
                        Text(
                            callsText(roundCalls(session, calls, index), config.work, drillOf(coached, sessionOwn)),
                            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            fontSize = 14.sp,
                            color = EisenColors.MutedForeground,
                        )
                    }

                    if (build) CalmBlock(
                        if (coached.theme == BoxingTheme.BUILD) "The coach starts with one punch and adds one at a time. Each step is thrown twice."
                        else "Build-up is paused so the coach only calls combinations you know.",
                        126.dp,
                    )
                    else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Speed and power", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (split in BOXING_SPLITS) {
                                Chip(if (split == 0) "Off" else "${split}s", round.split == split, round.theme.tint, Modifier.weight(1f)) { change(round.copy(split = split)) }
                            }
                        }
                        Text(
                            if (round.split > 0) "Speed and power take turns. The coach calls faster in speed and leaves room in power."
                            else "One pace all round.",
                            fontSize = 14.sp,
                            color = EisenColors.MutedForeground,
                            minLines = 2,
                        )
                    }

                    CuesRow(round) { change(round.copy(cues = it)) }
                    BurnoutRow(round, config.work) { change(round.copy(burnout = it)) }

                    ListenButton(sheet.heard?.let { id -> themeCombos(BoxingTheme.MIX, sessionOwn).firstOrNull { it.id == id } }?.let { shown(it, plan.style) }, round.theme.tint) {
                        dispatch(Msg.Timer.Listen(index))
                    }
                }

                Text("This round", fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionButton("Move earlier", enabled = index > 0, Modifier.weight(1f)) { dispatch(Msg.Timer.MoveRound(index, index - 1)) }
                    ActionButton("Move later", enabled = index < config.rounds - 1, Modifier.weight(1f)) { dispatch(Msg.Timer.MoveRound(index, index + 1)) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionButton("Duplicate", enabled = config.rounds < MAX_BOXING_ROUNDS, Modifier.weight(1f)) { dispatch(Msg.Timer.DuplicateRound(index)) }
                    ActionButton("Remove", enabled = config.rounds > 1, Modifier.weight(1f), destructive = true) { dispatch(Msg.Timer.RemoveRound(index)) }
                }
                OutlinedButton(
                    onClick = { dispatch(Msg.Timer.CopyToAll(index)) },
                    enabled = !sheet.copied && config.rounds > 1,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, EisenColors.Border),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = EisenColors.Foreground, disabledContentColor = if (sheet.copied) EisenColors.Primary else EisenColors.MutedForeground),
                ) {
                    Icon(if (sheet.copied) Icons.Check else CopyIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (sheet.copied) "Copied to all ${counted(config.rounds, "round")}" else "Copy to all rounds",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
            Button(
                onClick = { dispatch(Msg.Timer.CloseRound) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 4.dp, bottom = 12.dp).height(56.dp),
                shapes = pressShapes(16.dp),
            ) { Text("Done", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp) }
        }
    }
    if (sheet.picks != null && !free && !build) PickSheet(round, pickChoice(round, sheet.picks), plan.style, own, haptics, dispatch)
}

/** In place of settings a round does not have: one calm line in a block of their height. */
@Composable
private fun CalmBlock(text: String, height: Dp) {
    Box(
        Modifier.fillMaxWidth().heightIn(min = height).clip(RowShape).background(EisenColors.Muted).padding(horizontal = 24.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, color = EisenColors.MutedForeground, textAlign = TextAlign.Center)
    }
}

/** A row of chips with a title over it and a line under it, like speed and power. */
@Composable
private fun ChipChoice(title: String, line: String, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), content = content)
        Text(line, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, fontSize = 14.sp, color = EisenColors.MutedForeground)
    }
}

/** "Reminders": off, some or many. A warm-up always has many: the chips show it and cannot change it. */
@Composable
private fun CuesRow(round: BoxingRound, onChange: (BoxingCues) -> Unit) {
    val warmup = round.theme == BoxingTheme.WARMUP
    val level = cueLevel(round)
    ChipChoice("Reminders", remindersText(round.theme)) {
        for (option in BOXING_CUE_LEVELS) {
            Chip(option.title, level == option, round.theme.tint, Modifier.weight(1f), enabled = !warmup) { onChange(option) }
        }
    }
}

/** "Non-stop finish": off, 15 or 30 seconds. In a round too short for it the line says so. */
@Composable
private fun BurnoutRow(round: BoxingRound, work: Int, onChange: (Int) -> Unit) {
    ChipChoice("Non-stop finish", burnoutText(round, work)) {
        for (seconds in BOXING_BURNOUTS) {
            Chip(if (seconds == 0) "Off" else "${seconds}s", round.burnout == seconds, round.theme.tint, Modifier.weight(1f)) { onChange(seconds) }
        }
    }
}

/** A row that opens something: "Combinations: all 7". */
@Composable
private fun SheetRow(label: String, hint: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RowShape)
            .background(EisenColors.Muted)
            .clickable(role = Role.Button, onClickLabel = hint, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Icon(Icons.ChevronRight, contentDescription = null, tint = EisenColors.MutedForeground, modifier = Modifier.size(18.dp))
    }
}

/** "Listen", with the combination that played last under it. */
@Composable
private fun ListenButton(heard: String?, tint: Color, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RowShape)
            .background(EisenColors.Muted)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(tint), contentAlignment = Alignment.Center) {
            Icon(PlayIcon, contentDescription = null, tint = EisenColors.OnPrimary, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text("Listen", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(
                heard ?: "Hear a call of this round",
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                fontSize = 14.sp,
                color = if (heard != null) EisenColors.Foreground else EisenColors.MutedForeground,
                fontWeight = if (heard != null) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ActionButton(label: String, enabled: Boolean, modifier: Modifier, destructive: Boolean = false, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 8.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = EisenColors.Muted,
            contentColor = if (destructive) EisenColors.Destructive else EisenColors.Foreground,
        ),
    ) { Text(label, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1) }
}

/**
 * The twelve themes, three by four: the colour down the left edge, the name and an example. "My
 * combos" looks switched off while there is none; a tap on it opens the builder.
 */
@Composable
private fun ThemeGrid(chosen: BoxingTheme, style: BoxingStyle, own: List<OwnCombo>, onChoose: (BoxingTheme) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (row in BOXING_THEMES.chunked(3)) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (theme in row) {
                    val selected = theme == chosen
                    val shape = RoundedCornerShape(12.dp)
                    val off = theme == BoxingTheme.OWN && own.isEmpty()
                    Row(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .heightIn(min = 80.dp)
                            .alpha(if (off) 0.55f else 1f)
                            .clip(shape)
                            .background(if (selected) theme.tint.copy(alpha = 0.16f) else EisenColors.Muted)
                            .border(if (selected) 2.dp else 1.dp, if (selected) theme.tint else EisenColors.Border, shape)
                            .selectable(selected = selected, role = Role.RadioButton) { onChoose(theme) }
                            .semantics(mergeDescendants = true) { contentDescription = if (off) "${theme.title}. Make one first" else "${theme.title}. ${theme.hint}" },
                    ) {
                        Box(Modifier.width(8.dp).fillMaxHeight().background(theme.tint))
                        Column(Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                            Text(theme.title, fontSize = 14.sp, lineHeight = 17.sp, fontWeight = FontWeight.ExtraBold, color = if (selected) theme.tint else EisenColors.Foreground, maxLines = 2)
                            Spacer(Modifier.height(3.dp))
                            Text(themeExample(theme, style, own), fontSize = 12.sp, lineHeight = 15.sp, color = EisenColors.MutedForeground, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun Chip(label: String, selected: Boolean, tint: Color, modifier: Modifier, description: String? = null, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier
            .heightIn(min = 48.dp)
            .alpha(if (enabled || selected) 1f else 0.5f)
            .clip(shape)
            .background(if (selected) tint else EisenColors.Muted)
            .border(1.dp, if (selected) tint else EisenColors.Border, shape)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = if (selected) EisenColors.OnPrimary else EisenColors.Foreground, maxLines = 1)
    }
}

// The combinations of a round

/**
 * The combinations of the round's theme, each with a check mark, in both styles, and a play button.
 * [choice] says what is checked (see `Picks`): none picked means all. "None" unchecks every box to check
 * a few; the round calls all of them until one is checked.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickSheet(round: BoxingRound, choice: PickChoice, style: BoxingStyle, own: List<OwnCombo>, haptics: Haptics, dispatch: (Msg) -> Unit) {
    val sheetState = rememberFullSheetState()
    val all = themeCombos(round.theme, own).size
    fun checked(id: String) = when (choice) {
        PickChoice.All -> true
        PickChoice.NoneYet -> false
        is PickChoice.Some -> id in choice.ids
    }
    fun pick(msg: Msg) {
        dispatch(msg)
        haptics.perform(Haptic.STEP)
    }
    ModalBottomSheet(onDismissRequest = { dispatch(Msg.Timer.ClosePicks) }, sheetState = sheetState, containerColor = EisenColors.Card) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.94f)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(round.theme.title, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = round.theme.tint, modifier = Modifier.semantics { heading() })
                    Text(
                        when (choice) {
                            PickChoice.All -> "All $all are called"
                            PickChoice.NoneYet -> "None checked yet: all $all are called"
                            is PickChoice.Some -> "${choice.ids.size} of $all are called"
                        },
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        fontSize = 14.sp,
                        color = EisenColors.MutedForeground,
                    )
                }
                TextButton(onClick = { pick(Msg.Timer.PickAll) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("All", fontWeight = FontWeight.Bold) }
                TextButton(onClick = { pick(Msg.Timer.PickNone) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("None", fontWeight = FontWeight.Bold) }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 8.dp)) {
                ComboRows(round.theme, own, style, ::checked, { pick(Msg.Timer.TogglePick(it)) }, { dispatch(Msg.Timer.PlayCombo(it.id)) })
            }
            Button(
                onClick = { dispatch(Msg.Timer.ClosePicks) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 4.dp, bottom = 12.dp).height(56.dp),
                shapes = pressShapes(16.dp),
            ) { Text("Done", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp) }
        }
    }
}

private fun knownSummary(known: KnownCombos): String = when {
    known.enabled -> "Only ${counted(known.size, "selected combination")} · All sessions"
    known.size > 0 -> "Round settings · ${known.size} saved"
    else -> "Choose what the coach can call in every session"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KnownSheet(plan: BoxingPlan, known: KnownCombos, dispatch: (Msg) -> Unit, close: () -> Unit) {
    val own = known.choices(plan.own)
    var selected by rememberSaveable {
        mutableStateOf<List<String>>(known.ids + own.filter { it.moves in known.custom }.map { it.id })
    }
    val custom = own.filter { it.id in selected }.map { it.moves }
    val haptics = rememberHaptics()
    fun save(enabled: Boolean) {
        val ids = BOXING_COMBOS.map { it.id }.filter { it in selected }
        dispatch(Msg.Timer.SetKnownCombos(KnownCombos(ids, custom, enabled)))
        close()
    }
    ModalBottomSheet(onDismissRequest = close, sheetState = rememberFullSheetState(), containerColor = EisenColors.Card) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.94f).padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Combinations I know", Modifier.weight(1f).semantics { heading() }, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                TextButton(onClick = { selected = emptyList() }, enabled = selected.isNotEmpty()) { Text("Clear") }
            }
            Text("Applies to all boxing sessions, including saved timers. Build-up and rounds with no matches use your whole selection.",
                fontSize = 14.sp, color = EisenColors.MutedForeground)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 8.dp)) {
                ComboRows(BoxingTheme.MIX, own, plan.style, { it in selected }, { id ->
                    selected = if (id in selected) selected - id else selected + id
                    haptics.perform(Haptic.STEP)
                }, { combo ->
                    dispatch(combo.moves?.let { Msg.Timer.ListenMoves(it) } ?: Msg.Timer.PlayCombo(combo.id))
                })
            }
            val tooMany = custom.size > MAX_OWN_COMBOS
            if (tooMany) Text("Select up to $MAX_OWN_COMBOS custom combinations.", color = EisenColors.Foreground)
            Button(
                onClick = { save(true) },
                enabled = selected.isNotEmpty() && !tooMany,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                shapes = pressShapes(16.dp),
            ) { Text("Use selected (${selected.size})", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp) }
            TextButton(onClick = { save(false) }, enabled = !tooMany, modifier = Modifier.fillMaxWidth()) { Text("Use round settings") }
        }
    }
}

@Composable
private fun ComboRows(
    group: BoxingTheme,
    own: List<OwnCombo>,
    style: BoxingStyle,
    checked: (String) -> Boolean,
    toggle: (String) -> Unit,
    play: (BoxingCombo) -> Unit,
) {
    for ((theme, combos) in comboGroups(group, own)) {
        if (group == BoxingTheme.MIX) {
            Row(Modifier.padding(top = 14.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(theme.tint))
                Spacer(Modifier.width(8.dp))
                Text(theme.title, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = EisenColors.MutedForeground, modifier = Modifier.semantics { heading() })
            }
        }
        for (combo in combos) {
            val on = checked(combo.id)
            Row(
                Modifier
                    .fillMaxWidth()
                    .toggleable(value = on, role = Role.Checkbox) { toggle(combo.id) }
                    .heightIn(min = 60.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (on) group.tint else Color.Transparent)
                        .border(2.dp, if (on) group.tint else EisenColors.MutedForeground, RoundedCornerShape(7.dp)),
                    contentAlignment = Alignment.Center,
                ) { if (on) Icon(Icons.Check, contentDescription = null, tint = EisenColors.OnPrimary, modifier = Modifier.size(18.dp)) }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(shown(combo, style), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(shown(combo, if (style == BoxingStyle.NUMBERS) BoxingStyle.NAMES else BoxingStyle.NUMBERS), fontSize = 13.sp, color = EisenColors.MutedForeground)
                }
                IconButton(onClick = { play(combo) }) {
                    Icon(PlayIcon, contentDescription = "Hear ${combo.names}", tint = EisenColors.Foreground, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
