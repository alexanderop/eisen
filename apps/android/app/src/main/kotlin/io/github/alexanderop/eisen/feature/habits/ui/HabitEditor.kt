package io.github.alexanderop.eisen.feature.habits.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.habits.*
import java.time.DayOfWeek
import java.time.format.TextStyle

private enum class Rhythm(val label: Int) { DAILY(R.string.habit_every_day), DAYS(R.string.habit_some_days), WEEKLY(R.string.habit_per_week) }

private val HabitUnit.label: Int get() = when (this) {
    HabitUnit.TIMES -> R.string.habit_unit_times
    HabitUnit.MINUTES -> R.string.habit_unit_minutes
    HabitUnit.GLASSES -> R.string.habit_unit_glasses
    HabitUnit.PAGES -> R.string.habit_unit_pages
    HabitUnit.CUPS -> R.string.habit_unit_cups
    HabitUnit.KILOMETRES -> R.string.habit_unit_kilometres
}

private val HabitIconGroup.label: Int get() = when (this) {
    HabitIconGroup.TRAINING -> R.string.habit_icons_training
    HabitIconGroup.FOOD -> R.string.habit_icons_food
    HabitIconGroup.HEALTH -> R.string.habit_icons_health
    HabitIconGroup.MIND -> R.string.habit_icons_mind
    HabitIconGroup.WORK -> R.string.habit_icons_work
    HabitIconGroup.HOME -> R.string.habit_icons_home
    HabitIconGroup.PEOPLE -> R.string.habit_icons_people
    HabitIconGroup.GOALS -> R.string.habit_icons_goals
}

/** What the form starts from: the saved habit, an idea, or only a name. */
@Composable
private fun firstDraft(model: Model, habit: Habit?, idea: HabitIdea?, typed: String): Habit {
    val today = todayDate(model).toString()
    if (habit != null) return habit
    if (idea == null) {
        val words = rememberIconWords()
        return Habit("", typed, listOf(HabitRule(today)), color = freeColor(model), icon = words.guess(typed))
    }
    val automatic = idea.source != HabitSource.MANUAL
    val target = (if (automatic) habitDefaultTarget(model, idea.source) else idea.target ?: 1).toDouble()
    val unit = when (idea.source) {
        HabitSource.PROTEIN -> "g"
        HabitSource.CALORIES -> "kcal"
        else -> idea.unit?.let { stringResource(it.label) }.orEmpty()
    }
    return Habit("", stringResource(idea.label), listOf(HabitRule(today, idea.source,
        if (automatic) HabitKind.MEASURE else if (idea.target != null) HabitKind.COUNT else HabitKind.CHECK,
        if (idea.avoid) HabitDirection.AVOID else HabitDirection.BUILD, target, unit, weeklyDays = idea.weeklyDays)), color = idea.color, icon = idea.icon)
}

@Composable
internal fun HabitEditor(
    model: Model, habit: Habit?, idea: HabitIdea?, typed: String, dispatch: (Msg) -> Unit,
    back: () -> Unit, saved: () -> Unit, gone: () -> Unit,
) {
    val today = todayDate(model).toString()
    val first = firstDraft(model, habit, idea, typed)
    val initial = first.ruleOn(today) ?: first.rules.last()
    val automatic = initial.source != HabitSource.MANUAL
    var name by rememberSaveable { mutableStateOf(first.name) }
    var note by rememberSaveable { mutableStateOf(first.description) }
    var noting by rememberSaveable { mutableStateOf(first.description.isNotEmpty()) }
    var kind by rememberSaveable { mutableStateOf(initial.kind) }
    var direction by rememberSaveable { mutableStateOf(initial.direction) }
    var target by rememberSaveable { mutableDoubleStateOf(initial.target) }
    var unit by rememberSaveable { mutableStateOf(initial.unit) }
    var color by rememberSaveable { mutableStateOf(first.color) }
    var icon by rememberSaveable { mutableStateOf(first.icon) }
    var rhythm by rememberSaveable { mutableStateOf(if (initial.weeklyDays != null) Rhythm.WEEKLY else if (initial.weekdays.size == 7) Rhythm.DAILY else Rhythm.DAYS) }
    var weekMask by rememberSaveable { mutableIntStateOf(initial.weekdays.fold(0) { bits, day -> bits or (1 shl (day - 1)) }) }
    var weeklyDays by rememberSaveable { mutableIntStateOf(initial.weeklyDays ?: 3) }
    var reminder by rememberSaveable { mutableStateOf(first.reminderMinute) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var askDiscard by rememberSaveable { mutableStateOf(false) }

    val weekdays = if (rhythm == Rhythm.DAYS) (1..7).filter { weekMask and (1 shl (it - 1)) != 0 }.toSet()
        else if (rhythm == Rhythm.WEEKLY) initial.weekdays else (1..7).toSet()
    val rule = HabitRule(today, initial.source, kind, direction, if (kind == HabitKind.CHECK) 1.0 else target,
        if (kind == HabitKind.CHECK) "" else unit, weekdays, weeklyDays.takeIf { rhythm == Rhythm.WEEKLY }, initial.paused)
    val dirty = name != first.name || note != first.description || rule.copy(from = initial.from) != initial ||
        color != first.color || icon != first.icon || reminder != first.reminderMinute
    val leave = { if (dirty) askDiscard = true else back() }
    BackHandler(onBack = leave)

    Column(Modifier.fillMaxSize().imePadding()) {
        DetailHeader(stringResource(if (habit == null) R.string.habit_new else R.string.habit_edit), leave)
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = ScreenInset).padding(bottom = ScreenBottom),
            verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Look(name, { name = it.take(80) }, icon, color, { color = it }) { picking = true }
            if (automatic) initial.source.explained?.let {
                Text(stringResource(it), Modifier.fillMaxWidth(), color = EisenColors.MutedForeground, textAlign = TextAlign.Center)
            } else {
                val directions = HabitDirection.entries.associateWith { stringResource(if (it == HabitDirection.BUILD) R.string.habit_do else R.string.habit_avoid) }
                ChoiceGroup(HabitDirection.entries, direction, { directions.getValue(it) }, { direction = it }, neutral = true)
            }
            if (initial.source != HabitSource.STRENGTH && initial.source != HabitSource.WORKOUT) Goal(rule, choose = habit == null && !automatic,
                counts = { counted -> kind = if (counted) HabitKind.COUNT else HabitKind.CHECK; if (counted && target <= 1.0) target = if (direction == HabitDirection.AVOID) 1.0 else 10.0 },
                target = { target = it }, unit = { value, decimal -> unit = value; if (habit == null) kind = if (decimal) HabitKind.MEASURE else HabitKind.COUNT; if (kind == HabitKind.COUNT) target = kotlin.math.ceil(target) })
            Part(R.string.habit_when) {
                val rhythms = Rhythm.entries.associateWith { stringResource(it.label) }
                ChoiceGroup(Rhythm.entries, rhythm, { rhythms.getValue(it) }, { rhythm = it }, neutral = true)
                val locale = LocalConfiguration.current.locales[0]
                if (rhythm == Rhythm.DAYS) EvenTargets(7) { index, modifier ->
                    val day = DayOfWeek.of(index + 1)
                    val bit = 1 shl index
                    Toggle(day.getDisplayName(TextStyle.SHORT, locale), day.getDisplayName(TextStyle.FULL, locale), weekMask and bit != 0, modifier) { weekMask = weekMask xor bit }
                }
                if (rhythm == Rhythm.WEEKLY) {
                    EvenTargets(7) { index, modifier -> Toggle("${index + 1}", stringResource(R.string.habit_weekly_days, index + 1), weeklyDays == index + 1, modifier, single = true) { weeklyDays = index + 1 } }
                }
            }
            Column {
                LabeledControl(stringResource(R.string.habit_reminder), color = EisenColors.Foreground) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TimeButton(reminder, suggestion = 20 * 60) { reminder = it }
                        if (reminder != null) ActionIcon(Icons.Close, stringResource(R.string.habit_remove_reminder), onClick = { reminder = null })
                    }
                }
                if (reminder != null && !model.notifications.granted) Text(stringResource(R.string.habit_permission_hint), color = EisenColors.MutedForeground)
            }
            if (noting) OutlinedTextField(note, { note = it.take(240) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.habit_note)) }, maxLines = 3)
            else TextButton(onClick = { noting = true }) { LeadingIcon(Icons.Plus); Text(stringResource(R.string.habit_add_note)) }
            if (habit != null) {
                Text(stringResource(R.string.habit_edits_today), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { dispatch(Msg.Habits.Pause(habit.id, !initial.paused)); gone() }, enabled = !dirty) {
                        Text(stringResource(if (initial.paused) R.string.habit_resume else R.string.habit_pause))
                    }
                    TextButton(onClick = { dispatch(Msg.Habits.Delete(habit.id)); gone() }, colors = ButtonDefaults.textButtonColors(contentColor = EisenColors.Destructive)) {
                        LeadingIcon(Icons.Trash)
                        Text(stringResource(R.string.habit_delete))
                    }
                }
            }
        }
        HorizontalDivider(color = EisenColors.Border)
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = ScreenInset, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (rule.validated() != null) Text(ruleLabel(rule), color = EisenColors.MutedForeground, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
            Button(onClick = { dispatch(Msg.Habits.Save(habit?.id, name, note, rule, color, icon, reminder)); saved() },
                enabled = name.isNotBlank() && rule.validated() != null, modifier = Modifier.fillMaxWidth().heightIn(min = ButtonHeight)) {
                Text(stringResource(if (habit == null) R.string.habit_add else R.string.habit_save), fontWeight = FontWeight.Bold)
            }
        }
    }
    if (picking) IconSheet(icon, color, { picking = false }) { icon = it; picking = false }
    if (askDiscard) AlertDialog(onDismissRequest = { askDiscard = false }, title = { Text(stringResource(R.string.habit_discard_question)) },
        confirmButton = { TextButton(onClick = back) { Text(stringResource(R.string.habit_discard)) } },
        dismissButton = { TextButton(onClick = { askDiscard = false }) { Text(stringResource(R.string.habit_keep_editing)) } })
}

@Composable
private fun Part(title: Int, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(title), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        content()
    }
}

/** The habit as it will look: tap the picture to change it, then its name and its colour. */
@Composable
private fun Look(name: String, onName: (String) -> Unit, icon: HabitIcon, color: HabitColor, onColor: (HabitColor) -> Unit, pick: () -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val change = stringResource(R.string.habit_change_icon)
        Box(Modifier.clip(RoundedCornerShape(30.dp)).clickable(role = Role.Button, onClick = pick).semantics { contentDescription = change }.padding(6.dp)) {
            HabitMark(icon, color, size = 92.dp)
            Box(Modifier.align(Alignment.BottomEnd).size(30.dp).clip(CircleShape).background(EisenColors.Foreground), contentAlignment = Alignment.Center) {
                Icon(Icons.Pencil, null, Modifier.size(16.dp), tint = EisenColors.Background)
            }
        }
        OutlinedTextField(name, onName, Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(R.string.habit_name)) },
            textStyle = MaterialTheme.typography.titleLarge, shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
        EvenTargets(HabitColor.entries.size) { index, modifier ->
            val choice = HabitColor.entries[index]
            val label = stringResource(choice.label)
            Box(modifier.height(48.dp).clip(RoundedCornerShape(14.dp)).selectable(choice == color, role = Role.RadioButton) { onColor(choice) }
                .semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
                Box(Modifier.size(38.dp).then(if (choice == color) Modifier.border(2.dp, EisenColors.Foreground, CircleShape) else Modifier).padding(5.dp)
                    .clip(CircleShape).background(choice.tint))
            }
        }
    }
}

@Composable
private fun Toggle(text: String, label: String, on: Boolean, modifier: Modifier, single: Boolean = false, toggle: () -> Unit) {
    val haptics = rememberHaptics()
    val tap = { haptics.toggle(!on || single); toggle() }
    Box(modifier.padding(horizontal = 2.dp).heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp)).background(if (on) EisenColors.Foreground else EisenColors.Muted)
        .then(if (single) Modifier.selectable(on, role = Role.RadioButton, onClick = tap) else Modifier.toggleable(on, role = Role.Checkbox) { tap() })
        .semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        Text(text, color = if (on) EisenColors.Background else EisenColors.MutedForeground, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@Composable
private fun Goal(rule: HabitRule, choose: Boolean, counts: (Boolean) -> Unit, target: (Double) -> Unit, unit: (String, Boolean) -> Unit) {
    val avoid = rule.direction == HabitDirection.AVOID
    val counted = rule.kind != HabitKind.CHECK
    if (!choose && !counted) return
    Part(if (avoid) R.string.habit_limit else R.string.habit_goal) {
        if (choose) {
            val no = stringResource(if (avoid) R.string.habit_none_at_all else R.string.habit_just_do)
            val yes = stringResource(if (avoid) R.string.habit_maximum else R.string.habit_amount)
            ChoiceGroup(listOf(false, true), counted, { if (it) yes else no }, counts, neutral = true)
        }
        if (!counted) return@Part
        val title = stringResource(if (avoid) R.string.habit_limit else R.string.habit_goal)
        val step = if (rule.kind == HabitKind.MEASURE && rule.source == HabitSource.MANUAL) .5 else rule.step()
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            Stepper(rule.target, target, step = step, label = title, min = if (avoid) 0.0 else if (rule.kind == HabitKind.COUNT) 1.0 else .5, max = MAX_HABIT_VALUE,
                snap = if (rule.kind == HabitKind.COUNT || rule.source != HabitSource.MANUAL) 1.0 else .1, large = true)
        }
        if (rule.source != HabitSource.MANUAL) {
            if (rule.unit.isNotEmpty()) Text(rule.unit, Modifier.fillMaxWidth(), color = EisenColors.MutedForeground, textAlign = TextAlign.Center)
            return@Part
        }
        val units = HabitUnit.entries.map { it to stringResource(it.label) }
        var own by rememberSaveable { mutableStateOf(rule.unit.isNotEmpty() && units.none { it.second == rule.unit }) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((kind, label) in units) UnitChip(label, !own && rule.unit == label) { own = false; unit(label, kind == HabitUnit.KILOMETRES) }
            UnitChip(stringResource(R.string.habit_unit_other), own) { own = true; unit("", false) }
        }
        if (own) OutlinedTextField(rule.unit, { unit(it.take(24), rule.kind == HabitKind.MEASURE) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(R.string.habit_unit)) })
    }
}

@Composable
private fun UnitChip(label: String, selected: Boolean, onClick: () -> Unit) = FilterChip(selected, onClick, { Text(label, fontWeight = FontWeight.SemiBold) },
    Modifier.heightIn(min = 40.dp), shape = CircleShape, border = null, colors = neutralChips())

@Composable
private fun neutralChips() = FilterChipDefaults.filterChipColors(containerColor = EisenColors.Muted, labelColor = EisenColors.Foreground,
    selectedContainerColor = EisenColors.Foreground, selectedLabelColor = EisenColors.Background)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IconSheet(selected: HabitIcon, color: HabitColor, close: () -> Unit, choose: (HabitIcon) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf<HabitIconGroup?>(null) }
    val words = rememberIconWords()
    val shown = remember(query, group, words) {
        HabitIcon.entries.filter { if (query.isBlank()) group == null || it.group == group else words.matches(it, query) }.groupBy { it.group }
    }
    ModalBottomSheet(onDismissRequest = close, sheetState = rememberFullSheetState(), containerColor = EisenColors.Card) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.9f)) {
            Row(Modifier.fillMaxWidth().padding(end = ScreenInset), verticalAlignment = Alignment.CenterVertically) {
                ActionIcon(Icons.Close, stringResource(R.string.shared_close), onClick = close)
                Text(stringResource(R.string.habit_icon), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            }
            Box(Modifier.padding(horizontal = ScreenInset)) { SearchField(query, { query = it }, stringResource(R.string.habit_icon_search)) }
            if (query.isBlank()) ChipRow(Modifier.fillMaxWidth().padding(top = 8.dp), selected = group?.let { it.ordinal + 1 } ?: 0) {
                items(listOf<HabitIconGroup?>(null) + HabitIconGroup.entries, key = { it?.name ?: "all" }) { choice ->
                    UnitChip(stringResource(choice?.label ?: R.string.habit_icons_all), group == choice) { group = choice }
                }
            }
            if (shown.isEmpty()) Text(stringResource(R.string.habit_icon_none), Modifier.padding(ScreenInset), color = EisenColors.MutedForeground)
            LazyVerticalGrid(GridCells.Adaptive(56.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(ScreenInset),
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for ((part, icons) in shown) {
                    item(key = part, span = { GridItemSpan(maxLineSpan) }) {
                        Text(stringResource(part.label), Modifier.padding(top = 6.dp).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                    }
                    items(icons, key = { it }) { icon ->
                        val label = words.label(icon)
                        val on = icon == selected
                        Box(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(16.dp)).background(if (on) color.tint else EisenColors.Muted)
                            .selectable(on, role = Role.RadioButton) { choose(icon) }.semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
                            Icon(habitPicture(icon), null, Modifier.size(30.dp), tint = if (on) HabitInk else EisenColors.Foreground)
                        }
                    }
                }
            }
        }
    }
}
