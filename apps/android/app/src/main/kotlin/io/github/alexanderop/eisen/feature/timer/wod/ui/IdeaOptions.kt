package io.github.alexanderop.eisen.feature.timer.wod.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.core.motionOf
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.timer.ui.CallSwitch
import io.github.alexanderop.eisen.feature.timer.ui.CardShape
import io.github.alexanderop.eisen.feature.timer.ui.ClockIcon
import io.github.alexanderop.eisen.feature.timer.ui.RepeatIcon
import io.github.alexanderop.eisen.feature.timer.wod.*
import kotlinx.coroutines.launch

internal val shuffle = pathIcon("Shuffle", "M3 5h2c5 0 8 14 13 14h3m-3-3 3 3-3 3", "M3 19h2c2 0 3-1 5-4m4-6c2-3 3-4 5-4h2m-3-3 3 3-3 3")

private class GearChoice(val gear: Gear, val label: Int, val icon: ImageVector)

private val gearChoices = listOf(
    GearChoice(Gear.NONE, R.string.idea_none, WorkoutIcons.Body),
    GearChoice(Gear.KB, R.string.idea_kb, WorkoutIcons.Kettlebell),
    GearChoice(Gear.DB, R.string.idea_db, WorkoutIcons.Dumbbell),
    GearChoice(Gear.DB2, R.string.idea_db2, WorkoutIcons.Dumbbells),
    GearChoice(Gear.BAR, R.string.idea_bar, WorkoutIcons.PullUpBar),
    GearChoice(Gear.BARBELL, R.string.idea_barbell, SportIcons.Strength),
    GearChoice(Gear.RACK, R.string.idea_rack, WorkoutIcons.Rack),
    GearChoice(Gear.BENCH, R.string.idea_bench, WorkoutIcons.Bench),
    GearChoice(Gear.BOX, R.string.idea_box, WorkoutIcons.Box),
    GearChoice(Gear.ROPE, R.string.idea_rope, SportIcons.JumpRope),
    GearChoice(Gear.WALL, R.string.idea_wall, WorkoutIcons.Wall),
    GearChoice(Gear.BALL, R.string.idea_ball, WorkoutIcons.Ball),
    GearChoice(Gear.TARGET, R.string.idea_target, WorkoutIcons.WallBall),
    GearChoice(Gear.ROWER, R.string.idea_rower, SportIcons.Rowing),
    GearChoice(Gear.OUTDOORS, R.string.idea_outdoors, SportIcons.Running),
)

/** The equipment shown before "More equipment", besides what is already chosen. */
private const val COMMON_GEAR = 6

/** The whole body first, then the muscles. */
private val targetChoices: List<BodyPart?> = listOf(null) + BodyPart.entries

internal fun targetLabel(target: BodyPart): Int = when (target) {
    BodyPart.ABS -> R.string.idea_abs
    BodyPart.CHEST -> R.string.idea_chest
    BodyPart.BACK -> R.string.idea_back
    BodyPart.SHOULDERS -> R.string.idea_shoulders
    BodyPart.ARMS -> R.string.idea_arms
    BodyPart.LEGS -> R.string.idea_legs
    BodyPart.GLUTES -> R.string.idea_glutes
}

internal fun shapeLabel(shape: IdeaShape?): Int = when (shape) {
    IdeaShape.COUNTDOWN -> R.string.idea_countdown
    IdeaShape.CHIPPER -> R.string.idea_chipper
    IdeaShape.ROUNDS -> R.string.idea_rounds
    IdeaShape.AMRAP -> R.string.idea_amrap
    IdeaShape.STATIONS -> R.string.idea_stations
    IdeaShape.TABATA -> R.string.idea_tabata
    null -> R.string.idea_random
}

private fun shapeIcon(shape: IdeaShape?): ImageVector = when (shape) {
    IdeaShape.COUNTDOWN -> WorkoutIcons.Countdown
    IdeaShape.CHIPPER -> WorkoutIcons.Checklist
    IdeaShape.ROUNDS -> Icons.Finish
    IdeaShape.AMRAP -> RepeatIcon
    IdeaShape.STATIONS -> ClockIcon
    IdeaShape.TABATA -> WorkoutIcons.Intervals
    null -> shuffle
}

private fun shapeHint(shape: IdeaShape?): Int = when (shape) {
    IdeaShape.COUNTDOWN -> R.string.idea_countdown_hint
    IdeaShape.CHIPPER -> R.string.idea_chipper_hint
    IdeaShape.ROUNDS -> R.string.idea_rounds_hint
    IdeaShape.AMRAP -> R.string.idea_amrap_hint
    IdeaShape.STATIONS -> R.string.idea_stations_hint
    IdeaShape.TABATA -> R.string.idea_tabata_hint
    null -> R.string.idea_random_hint
}

private class Limit(val label: Int, val icon: ImageVector, val on: (IdeaFilters) -> Boolean, val set: (IdeaFilters, Boolean) -> IdeaFilters)

private val limits = listOf(
    Limit(R.string.idea_nojump, WorkoutIcons.NoJump, { it.noJump }) { f, on -> f.copy(noJump = on) },
    Limit(R.string.idea_standing, WorkoutIcons.NoFloor, { it.standing }) { f, on -> f.copy(standing = on) },
    Limit(R.string.idea_compact, WorkoutIcons.SmallSpace, { it.compact }) { f, on -> f.copy(compact = on) },
    Limit(R.string.idea_quiet, WorkoutIcons.Quiet, { it.quiet }) { f, on -> f.copy(quiet = on) },
    Limit(R.string.idea_advanced, WorkoutIcons.Advanced, { it.advanced }) { f, on -> f.copy(advanced = on) },
)

private enum class FilterSheet { FORMAT, LIMITS }

/**
 * What to draw ideas from. What changes from day to day is on the page: the equipment, the muscles, the minutes and the effort.
 * The rest is a row that says what is chosen and opens its choices in a sheet. The accent stays on Show ideas.
 */
@Composable
internal fun IdeaOptions(f: IdeaFilters, least: Set<BodyPart>?, change: (IdeaFilters) -> Unit) {
    var sheet by rememberSaveable { mutableStateOf<FilterSheet?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Equipment(f, change)
        Muscles(f, least, change)
        Labelled(R.string.idea_time) {
            ChoiceGroup(ideaMinutes, f.minutes, { "$it" }, { change(f.copy(minutes = it)) },
                description = { "$it min" }, neutral = true)
        }
        if (f.shape != IdeaShape.TABATA) Labelled(R.string.idea_effort) {
            val efforts = listOf(R.string.idea_easy, R.string.idea_normal, R.string.idea_hard).map { stringResource(it) }
            ChoiceGroup(Effort.entries, f.effort, { efforts[it.ordinal] }, { change(f.copy(effort = it)) }, neutral = true,
                icon = { WorkoutIcons.Effort[when (it) { Effort.EASY -> 3; Effort.NORMAL -> 2; Effort.HARD -> 0 }] })
        }
        Column(Modifier.fillMaxWidth().clip(CardShape).background(EisenColors.Card)) {
            FilterRow(shapeIcon(f.shape), stringResource(R.string.idea_format), stringResource(shapeLabel(f.shape))) { sheet = FilterSheet.FORMAT }
            HorizontalDivider(color = EisenColors.Border)
            val on = limits.filter { it.on(f) }
            FilterRow(Icons.Settings, stringResource(R.string.idea_options), when (on.size) {
                0 -> stringResource(R.string.idea_options_none)
                1 -> stringResource(on.single().label)
                else -> stringResource(R.string.idea_options_on, on.size)
            }) { sheet = FilterSheet.LIMITS }
        }
    }
    when (sheet) {
        FilterSheet.FORMAT -> ChoiceSheet(R.string.idea_format, { sheet = null }) { close ->
            for (shape in listOf<IdeaShape?>(null) + IdeaShape.entries) {
                ChoiceRow(shapeIcon(shape), stringResource(shapeLabel(shape)), stringResource(shapeHint(shape)), shape == f.shape) {
                    change(f.copy(shape = shape))
                    close()
                }
            }
        }
        FilterSheet.LIMITS -> ChoiceSheet(R.string.idea_options, { sheet = null }, group = false) {
            val haptics = rememberHaptics()
            for (limit in limits) CallSwitch(limit.icon, stringResource(limit.label), limit.on(f), neutral = true) {
                haptics.toggle(it)
                change(limit.set(f, it))
            }
        }
        null -> Unit
    }
}

@Composable
private fun Labelled(title: Int, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(title), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        content()
    }
}

private fun IdeaFilters.toggle(tapped: Gear): IdeaFilters {
    return copy(gear = when (tapped) {
        Gear.NONE -> emptySet()
        in gear -> gear - tapped
        Gear.DB -> gear - Gear.DB2 + tapped
        Gear.DB2 -> gear - Gear.DB + tapped
        else -> gear + tapped
    })
}

private val TileLabel = TextStyle(fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold)
private val TileGap = 8.dp
private val TilePadding = 6.dp

@Composable
private fun Equipment(f: IdeaFilters, change: (IdeaFilters) -> Unit) {
    var more by rememberSaveable { mutableStateOf(false) }
    val haptics = rememberHaptics()
    Column {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.idea_equipment), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = { more = !more }, contentPadding = PaddingValues(start = 8.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = EisenColors.MutedForeground)) {
                Text(stringResource(if (more) R.string.idea_less else R.string.idea_more))
                Icon(if (more) Icons.ChevronUp else Icons.ChevronDown, null, Modifier.padding(start = 4.dp).size(18.dp))
            }
        }
        val shown = gearChoices.filterIndexed { index, choice -> more || index < COMMON_GEAR || choice.gear in f.gear }
        // Measured over all of them, so More does not change the width of the tiles.
        TileGrid(shown.map { it.gear }, gearChoices.map { stringResource(it.label) }, most = 3) { gear, wide, modifier ->
            val choice = gearChoices.first { it.gear == gear }
            val on = if (gear == Gear.NONE) f.gear.isEmpty() else gear in f.gear
            Tile(stringResource(choice.label), on, wide, modifier, { Icon(choice.icon, null, Modifier.size(28.dp)) }) {
                haptics.toggle(!on)
                change(f.toggle(gear))
            }
        }
    }
}

/** What to train. Several at once, and the whole body when none is chosen. */
@Composable
private fun Muscles(f: IdeaFilters, least: Set<BodyPart>?, change: (IdeaFilters) -> Unit) {
    val haptics = rememberHaptics()
    fun choose(targets: Set<BodyPart>) = change(f.copy(targets = targets, cardio = f.cardio && targets.isNotEmpty()))
    Labelled(R.string.idea_focus) {
        TileGrid(targetChoices, targetChoices.map { stringResource(it?.let(::targetLabel) ?: R.string.idea_full) }, most = 4) { target, wide, modifier ->
            val on = if (target == null) f.targets.isEmpty() else target in f.targets
            Tile(stringResource(target?.let(::targetLabel) ?: R.string.idea_full), on, wide, modifier, {
                motionOf(target?.figure ?: "jumpingJack")?.let { ExerciseFigure(it, playing = false, Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))) }
            }) {
                haptics.toggle(!on)
                choose(when (target) {
                    null -> emptySet()
                    in f.targets -> f.targets - target
                    else -> f.targets + target
                })
            }
        }
        if (least != null && least != f.targets) {
            val names = least.map { stringResource(targetLabel(it)) }.joinToString(", ")
            TextButton(onClick = { choose(least) }, contentPadding = PaddingValues(horizontal = 4.dp), shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = EisenColors.MutedForeground)) {
                LeadingIcon(WorkoutIcons.Least)
                Text(stringResource(R.string.idea_least, names))
            }
        }
        if (f.targets.isNotEmpty()) Column(Modifier.clip(CardShape).background(EisenColors.Card)) {
            CallSwitch(SportIcons.JumpRope, stringResource(R.string.idea_cardio_between), f.cardio, neutral = true) {
                haptics.toggle(it)
                change(f.copy(cardio = it))
            }
        }
    }
}

/** At most [most] tiles in a row, and only as many as keep the longest word of every one of [labels] whole, in any language and text size. */
@Composable
private fun <T> TileGrid(items: List<T>, labels: List<String>, most: Int, tile: @Composable (item: T, wide: Boolean, modifier: Modifier) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val word = remember(labels, density) {
            with(density) { labels.flatMap { it.split(' ') }.maxOf { measurer.measure(it, TileLabel).size.width }.toDp() }
        }
        val columns = ((maxWidth + TileGap) / (word + TilePadding * 2 + TileGap)).toInt().coerceIn(1, most)
        Column(verticalArrangement = Arrangement.spacedBy(TileGap)) {
            for (row in items.chunked(columns)) {
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(TileGap)) {
                    for (item in row) tile(item, columns == 1, Modifier.weight(1f).fillMaxHeight())
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** A picture over its name. Chosen it has an outline and a check, so it does not rest on colour. [wide] puts them side by side. */
@Composable
private fun Tile(label: String, on: Boolean, wide: Boolean, modifier: Modifier, picture: @Composable () -> Unit, toggle: () -> Unit) {
    Surface(
        modifier.clip(CardShape).toggleable(on, role = Role.Checkbox) { toggle() },
        shape = CardShape,
        color = if (on) EisenColors.Muted else EisenColors.Card,
        contentColor = if (on) EisenColors.Foreground else EisenColors.MutedForeground,
        border = BorderStroke(2.dp, if (on) EisenColors.Foreground else Color.Transparent),
    ) {
        Box {
            if (wide) Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 14.dp, end = 36.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                picture()
                Text(label, style = TileLabel)
            } else Column(Modifier.fillMaxWidth().align(Alignment.Center).heightIn(min = 76.dp).padding(horizontal = TilePadding, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)) {
                picture()
                Text(label, style = TileLabel, textAlign = TextAlign.Center)
            }
            if (on) Icon(Icons.Check, null, Modifier.align(Alignment.TopEnd).padding(7.dp).size(16.dp)
                .background(EisenColors.Foreground, CircleShape).padding(3.dp), tint = EisenColors.Background)
        }
    }
}

/** A filter that is set elsewhere: its name, what is chosen now and the way there. */
@Composable
private fun FilterRow(icon: ImageVector, title: String, value: String, open: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = open).heightIn(min = 52.dp).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, null, Modifier.size(24.dp), tint = EisenColors.MutedForeground)
        if (largeText()) Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(value, color = EisenColors.MutedForeground)
        } else {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(value, Modifier.weight(1f), color = EisenColors.MutedForeground, textAlign = TextAlign.End)
        }
        Icon(Icons.ChevronRight, null, Modifier.size(18.dp), tint = EisenColors.MutedForeground)
    }
}

@Composable
private fun ChoiceRow(icon: ImageVector, label: String, hint: String?, chosen: Boolean, choose: () -> Unit) {
    Row(Modifier.fillMaxWidth().selectable(chosen, role = Role.RadioButton, onClick = choose).heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Icon(icon, null, Modifier.size(24.dp), tint = if (chosen) EisenColors.Foreground else EisenColors.MutedForeground)
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 16.sp, fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal)
            if (hint != null) Text(hint, fontSize = 13.sp, color = EisenColors.MutedForeground)
        }
        if (chosen) Icon(Icons.Check, null, Modifier.size(20.dp))
    }
}

/** The choices behind a [FilterRow]. `close` slides the sheet away before [onClose] runs. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChoiceSheet(title: Int, onClose: () -> Unit, group: Boolean = true, content: @Composable ColumnScope.(close: () -> Unit) -> Unit) {
    val state = rememberFullSheetState()
    val scope = rememberCoroutineScope()
    val close: () -> Unit = { scope.launch { state.hide() }.invokeOnCompletion { onClose() } }
    ModalBottomSheet(onDismissRequest = onClose, sheetState = state, containerColor = EisenColors.Card) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(title), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            ActionIcon(Icons.Close, stringResource(R.string.shared_close), onClick = close)
        }
        Column(Modifier.verticalScroll(rememberScrollState()).then(if (group) Modifier.selectableGroup() else Modifier).padding(bottom = 20.dp)) {
            content(close)
        }
    }
}
