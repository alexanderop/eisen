package io.github.alexanderop.eisen.feature.habits.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.habits.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle

private enum class HabitPage { LIST, DETAIL, IDEAS, EDITOR }

private val RowsIcon = pathIcon("Rows", "M4 6h16M4 12h16M4 18h16")
private val TilesIcon = pathIcon("Tiles", "M4 4h6.5v6.5H4zM13.5 4H20v6.5h-6.5zM4 13.5h6.5V20H4zM13.5 13.5H20V20h-6.5z")
private val HistoryIcon = pathIcon("Months", "M4 4h3v3H4zM10.5 4h3v3h-3zM17 4h3v3h-3zM4 10.5h3v3H4zM10.5 10.5h3v3h-3zM17 10.5h3v3h-3zM4 17h3v3H4zM10.5 17h3v3h-3zM17 17h3v3h-3z")

private val HabitLayout.icon: ImageVector get() = when (this) {
    HabitLayout.ROWS -> RowsIcon
    HabitLayout.TILES -> TilesIcon
    HabitLayout.HISTORY -> HistoryIcon
}

/** [form] hears when the habit form takes the screen, so the bar can make way for it. */
@Composable
internal fun HabitsScreen(model: Model, dispatch: (Msg) -> Unit, form: (Boolean) -> Unit) {
    var page by rememberSaveable { mutableStateOf(HabitPage.LIST) }
    var habitId by rememberSaveable { mutableStateOf<String?>(null) }
    var idea by rememberSaveable { mutableStateOf<HabitIdea?>(null) }
    var typed by rememberSaveable { mutableStateOf("") }
    // Null follows the clock, so the list moves on to the new day by itself.
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val today = todayDate(model)
    val day = picked?.let(::habitDate)?.takeIf { it < today } ?: today
    val habit = model.state.habits.firstOrNull { it.id == habitId }
    val start = { from: HabitIdea?, name: String -> habitId = null; idea = from; typed = name; page = HabitPage.EDITOR }
    when {
        page == HabitPage.IDEAS -> HabitIdeas(model, back = { page = HabitPage.LIST }, start = start)
        page == HabitPage.EDITOR && (habit != null || habitId == null) -> key(habitId, idea, typed) {
            DisposableEffect(Unit) { form(true); onDispose { form(false) } }
            HabitEditor(model, habit, idea, typed, dispatch,
                back = { page = if (habit == null) HabitPage.IDEAS else HabitPage.DETAIL },
                saved = { page = if (habit == null) HabitPage.LIST else HabitPage.DETAIL; if (habit == null) picked = null },
                gone = { page = HabitPage.LIST })
        }
        page == HabitPage.DETAIL && habit != null -> key(habit.id) {
            HabitDetail(model, habit, day, dispatch, back = { page = HabitPage.LIST }) { page = HabitPage.EDITOR }
        }
        else -> HabitList(model, day, dispatch, pick = { picked = it.toString().takeIf { _ -> it < today } },
            view = { habitId = it; page = HabitPage.DETAIL }, ideas = { page = HabitPage.IDEAS }, start = start)
    }
}

@Composable
private fun HabitList(
    model: Model, day: LocalDate, dispatch: (Msg) -> Unit, pick: (LocalDate) -> Unit, view: (String) -> Unit,
    ideas: () -> Unit, start: (HabitIdea?, String) -> Unit,
) {
    val today = todayDate(model)
    val habits = model.state.habits
    val layout = model.state.settings.habitLayout
    var choosing by rememberSaveable { mutableStateOf(false) }
    val logs = remember(model.state, model.health.steps, model.zone) { HabitLogs(model) }
    val views = remember(logs, day, today) { habitsOn(model, day).mapNotNull { habitView(model, it, day, logs) } }
    val shown = views.map { it.habit.id }.toSet()
    val (paused, off) = habits.filter { it.id !in shown }.partition { it.ruleOn(today.toString())?.paused == true }
    val haptics = rememberHaptics()
    val act = { item: HabitView -> item.act(today, haptics, dispatch) { view(item.habit.id) } }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            ActionIcon(Icons.Back, stringResource(R.string.shared_back), onClick = { dispatch(Msg.Habits.Close) })
            // The title is one long word in German. Large text gives it a line of its own below.
            if (largeText()) Spacer(Modifier.weight(1f)) else ScreenTitle(stringResource(R.string.habit_title), Modifier.weight(1f))
            if (habits.isNotEmpty()) {
                ActionIcon(layout.icon, stringResource(R.string.habit_layout), onClick = { choosing = true })
                ActionIcon(Icons.Plus, stringResource(R.string.habit_new), onClick = ideas,
                    enabled = habits.size < MAX_HABITS, tint = EisenColors.Primary)
            }
        }
        if (largeText()) Text(stringResource(R.string.habit_title), Modifier.padding(horizontal = ScreenInset).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        if (habits.isEmpty()) {
            FirstHabit(model, ideas, start)
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = ScreenInset, end = ScreenInset, bottom = ScreenBottom),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "period") { WeekNavigation(model, day, today, pick) }
            item(key = "week") { WeekCard(model, day, today, logs, pick) }
            when (layout) {
                HabitLayout.ROWS -> if (views.isNotEmpty()) item(key = "rows") {
                    EisenCard(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        views.forEachIndexed { index, item ->
                            if (index > 0) HorizontalDivider(color = EisenColors.Border)
                            key(item.habit.id) { HabitRowContent(item, view, act) }
                        }
                    }
                }
                HabitLayout.TILES -> tiles(views, view, act)
                HabitLayout.HISTORY -> items(views, key = { it.habit.id }) { HabitHistory(model, it, today, logs, view, act) }
            }
            quiet(off, R.string.habit_not_planned_day, view)
            quiet(paused, R.string.habit_paused, view)
        }
    }
    if (choosing) LayoutSheet(layout, { choosing = false }) { dispatch(Msg.Habits.SetLayout(it)); choosing = false }
}

/** The same switcher as Progress and the planner, in the phone's language. */
@Composable
private fun WeekNavigation(model: Model, day: LocalDate, today: LocalDate, pick: (LocalDate) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val pattern = stringResource(R.string.shared_mmm_d)
    val short = remember(locale, pattern) { DateTimeFormatter.ofPattern(pattern, locale) }
    val first = remember(model.state.habits) { model.state.habits.mapNotNull { it.rules.firstOrNull()?.from?.let(::habitDate) }.minOrNull() } ?: today
    val monday = day.minusDays(day.dayOfWeek.value - 1L)
    val current = today.minusDays(today.dayOfWeek.value - 1L)
    val dates = "${monday.format(short)} – ${monday.plusDays(6).format(short)}"
    val label = when (monday) {
        current -> "${stringResource(R.string.shared_this_week)} · $dates"
        current.minusWeeks(1) -> "${stringResource(R.string.habit_last_week)} · $dates"
        else -> dates
    }
    PeriodNavigation("week", label, monday < current, { pick(day.plusDays(7L * it).coerceAtMost(today)) }, previousEnabled = monday > first,
        previousLabel = stringResource(R.string.habit_previous_week), nextLabel = stringResource(R.string.habit_next_week))
}

/** The chosen day's result over its week, as the weekly goal on Progress. */
@Composable
private fun WeekCard(model: Model, day: LocalDate, today: LocalDate, logs: HabitLogs, pick: (LocalDate) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val named = remember(locale) { DateTimeFormatter.ofPattern("EEEE, d MMM", locale) }
    val progress = remember(logs, day, today) { habitProgress(model, day, logs) }
    EisenCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Eyebrow(when (day) {
                    today -> stringResource(R.string.shared_today)
                    today.minusDays(1) -> stringResource(R.string.habit_yesterday)
                    else -> day.format(named)
                }, Modifier.semantics { heading() })
                Text(when {
                    progress.due == 0 -> stringResource(R.string.habit_nothing_planned)
                    progress.done == progress.due -> stringResource(R.string.habit_all_done)
                    else -> stringResource(R.string.habit_progress, progress.done, progress.due)
                }, style = MaterialTheme.typography.titleLarge.merge(TabularNumbers), fontWeight = FontWeight.ExtraBold)
            }
            if (day < today) ActionIcon(Icons.Calendar, stringResource(R.string.habit_back_today), onClick = { pick(today) })
        }
        WeekDays(model, day, today, logs, pick)
    }
}

@Composable
private fun WeekDays(model: Model, day: LocalDate, today: LocalDate, logs: HabitLogs, pick: (LocalDate) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val full = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale) }
    val monday = day.minusDays(day.dayOfWeek.value - 1L)
    // The days measure up to the card's edges, so each keeps a finger's width on a small phone.
    Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 6.dp)) {
        for (offset in 0L..6L) {
            val date = monday.plusDays(offset)
            val progress = remember(logs, date, today) { habitProgress(model, date, logs) }
            val label = stringResource(R.string.habit_day_progress, date.format(full), progress.done, progress.due)
            val chosen = date == day
            Column(Modifier.weight(1f).clip(MaterialTheme.shapes.medium).background(if (chosen) EisenColors.Muted else Color.Transparent)
                .selectable(chosen, enabled = date <= today, role = Role.RadioButton) { pick(date) }
                .alpha(if (date > today) .4f else 1f)
                .padding(vertical = 8.dp).semantics { contentDescription = label },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(date.dayOfWeek.getDisplayName(if (largeText()) TextStyle.NARROW else TextStyle.SHORT, locale), Modifier.clearAndSetSemantics {}, maxLines = 1,
                    style = MaterialTheme.typography.labelSmall, color = if (date == today) EisenColors.Primary else EisenColors.MutedForeground)
                val number = @Composable {
                    Text(date.dayOfMonth.toString(), Modifier.clearAndSetSemantics {}, maxLines = 1,
                        style = MaterialTheme.typography.labelMedium.merge(TabularNumbers), fontWeight = FontWeight.Bold)
                }
                when {
                    date > today -> Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) { number() }
                    progress.due > 0 && progress.done == progress.due -> Box(Modifier.size(34.dp).clip(CircleShape).background(EisenColors.Primary), contentAlignment = Alignment.Center) {
                        Icon(Icons.Check, null, Modifier.size(18.dp), tint = EisenColors.OnPrimary)
                    }
                    else -> ProgressRing(progress.fraction, EisenColors.Foreground, 34.dp, 3.dp, Modifier.then(if (chosen) Modifier.background(EisenColors.Card, CircleShape) else Modifier)) { number() }
                }
            }
        }
    }
}

@Composable
private fun HabitRowContent(item: HabitView, view: (String) -> Unit, act: (HabitView) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).clickable(role = Role.Button) { view(item.habit.id) }
            .heightIn(min = 72.dp).padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HabitMark(item.habit.icon, item.habit.color)
            Column(Modifier.weight(1f)) {
                Text(item.habit.name, style = MaterialTheme.typography.titleMedium)
                HabitStatusLine(item, EisenColors.MutedForeground)
            }
        }
        HabitTick(item) { act(item) }
    }
}

@Composable
private fun HabitStatusLine(item: HabitView, color: Color) {
    val status = item.status()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (item.streak > 1 && item.reading.status != HabitStatus.MISSED) Icon(habitPicture(HabitIcon.FIRE), null, Modifier.size(15.dp), tint = color)
        Text(status, color = color, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun LazyListScope.tiles(views: List<HabitView>, view: (String) -> Unit, act: (HabitView) -> Unit) {
    items(views.chunked(2), key = { row -> row.joinToString { it.habit.id } }) { row ->
        // Names need the whole width at large text sizes.
        if (largeText()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { for (item in row) HabitTile(item, Modifier.fillMaxWidth(), view, act) }
        else Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (item in row) HabitTile(item, Modifier.weight(1f).fillMaxHeight(), view, act)
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

/** The habit's colour rises with the day's progress. The accent's tick says it is done, as in a row. */
@Composable
private fun HabitTile(item: HabitView, modifier: Modifier, view: (String) -> Unit, act: (HabitView) -> Unit) {
    val tint = item.habit.color.tint
    val label = item.actionLabel()
    val status = item.status()
    val shape = MaterialTheme.shapes.large
    Box(modifier.ticked(item.done).clip(shape).background(item.habit.color.ground).border(1.dp, EisenColors.Border, shape)) {
        val filled = grownFraction(item.fraction)
        Box(Modifier.matchParentSize(), contentAlignment = Alignment.BottomCenter) {
            if (filled > 0f) Box(Modifier.fillMaxWidth().fillMaxHeight(filled).background(tint.copy(alpha = .22f)))
        }
        Column(Modifier.fillMaxSize().clickable(role = Role.Button) { act(item) }
            .semantics { contentDescription = label; stateDescription = status }
            .heightIn(min = 148.dp).padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
            HabitMark(item.habit.icon, item.habit.color, done = item.done)
            Column(Modifier.padding(top = 20.dp)) {
                Text(item.habit.name, style = MaterialTheme.typography.titleMedium)
                HabitStatusLine(item, EisenColors.Foreground.copy(alpha = .8f))
            }
        }
        ActionIcon(Icons.ChevronRight, stringResource(R.string.habit_view_named, item.habit.name),
            onClick = { view(item.habit.id) }, modifier = Modifier.align(Alignment.TopEnd))
    }
}

private const val HISTORY_WEEKS = 18

@Composable
private fun HabitHistory(model: Model, item: HabitView, today: LocalDate, logs: HabitLogs, view: (String) -> Unit, act: (HabitView) -> Unit) {
    val monday = today.minusDays(today.dayOfWeek.value - 1L)
    val days = remember(logs, item.habit, today) {
        val start = monday.minusWeeks(HISTORY_WEEKS - 1L)
        (0 until HISTORY_WEEKS * 7).map { habitReading(model, item.habit, start.plusDays(it.toLong()), logs).status }
    }
    val label = stringResource(R.string.habit_history_done, days.count { it == HabitStatus.COMPLETE })
    EisenCard(Modifier.fillMaxWidth()) {
        Column {
            HabitRowContent(item, view, act)
            val tint = EisenColors.Primary
            val part = EisenColors.Foreground.copy(alpha = .25f).compositeOver(EisenColors.Muted)
            Canvas(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp).aspectRatio(HISTORY_WEEKS / 7f)
                .semantics { contentDescription = label }) {
                val cell = size.width / HISTORY_WEEKS
                val gap = cell * .18f
                val future = today.toEpochDay() - monday.toEpochDay() + (HISTORY_WEEKS - 1) * 7
                days.forEachIndexed { index, status ->
                    if (index > future) return@forEachIndexed
                    drawRoundRect(when (status) {
                        HabitStatus.COMPLETE -> tint
                        HabitStatus.IN_PROGRESS -> part
                        else -> EisenColors.Muted
                    }, Offset(index / 7 * cell + gap / 2, index % 7 * cell + gap / 2), Size(cell - gap, cell - gap), CornerRadius(cell * .22f))
                }
            }
        }
    }
}

/** What asks for nothing on this day stays within reach, below and without a button. */
private fun LazyListScope.quiet(habits: List<Habit>, title: Int, view: (String) -> Unit) {
    if (habits.isEmpty()) return
    item(key = "quiet:$title") {
        Text(stringResource(title), Modifier.padding(top = 12.dp).semantics { heading() }, color = EisenColors.MutedForeground, style = MaterialTheme.typography.labelLarge)
    }
    items(habits, key = { it.id }) { habit ->
        EisenCard(Modifier.fillMaxWidth().alpha(.7f), onClick = { view(habit.id) }) {
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HabitMark(habit.icon, habit.color, size = 40.dp)
                Text(habit.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LayoutSheet(selected: HabitLayout, close: () -> Unit, choose: (HabitLayout) -> Unit) {
    ModalBottomSheet(onDismissRequest = close, sheetState = rememberFullSheetState(), containerColor = EisenColors.Card) {
        Column(Modifier.fillMaxWidth().padding(horizontal = ScreenInset).padding(bottom = ScreenBottom), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.habit_layout), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            for (layout in HabitLayout.entries) {
                val (name, hint) = when (layout) {
                    HabitLayout.ROWS -> R.string.habit_layout_rows to R.string.habit_layout_rows_hint
                    HabitLayout.TILES -> R.string.habit_layout_tiles to R.string.habit_layout_tiles_hint
                    HabitLayout.HISTORY -> R.string.habit_layout_history to R.string.habit_layout_history_hint
                }
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(EisenColors.Muted)
                    .selectable(layout == selected, role = Role.RadioButton) { choose(layout) }.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Icon(layout.icon, null)
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(name), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(hint), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (layout == selected) Icon(Icons.Check, null)
                }
            }
        }
    }
}
