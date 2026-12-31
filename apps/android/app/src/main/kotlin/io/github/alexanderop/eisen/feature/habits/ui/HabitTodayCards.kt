package io.github.alexanderop.eisen.feature.habits.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.habits.HabitColor
import io.github.alexanderop.eisen.feature.habits.HabitIcon

@Composable
private fun rememberToday(model: Model): List<HabitView> = remember(model.state, model.health.steps, planningToday(model), model.zone) {
    val logs = HabitLogs(model)
    val today = todayDate(model)
    habitsToday(model).mapNotNull { habitView(model, it, today, logs) }
}

@Composable
private fun doneLabel(views: List<HabitView>): String {
    val done = views.count { it.done }
    return if (done == views.size) stringResource(R.string.habit_all_done) else stringResource(R.string.habit_progress, done, views.size)
}

/** One card a row: the day's habits as pictures, each one a tap from being logged. */
@Composable
internal fun HabitTodayCard(model: Model, dispatch: (Msg) -> Unit) {
    val views = rememberToday(model)
    val open = { dispatch(Msg.Habits.Open) }
    if (views.isEmpty()) {
        EisenCard(Modifier.fillMaxWidth(), onClick = open) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HabitMark(HabitIcon.CHECK, HabitColor.BLUE)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(if (model.state.habits.isEmpty()) R.string.habit_add else R.string.habit_title), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(if (model.state.habits.isEmpty()) R.string.habit_empty_today else R.string.habit_nothing_planned),
                        color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
                }
                Icon(Icons.ChevronRight, null, tint = EisenColors.MutedForeground)
            }
        }
        return
    }
    val haptics = rememberHaptics()
    val columns = if (largeText()) 3 else 5
    val shown = views.take(if (largeText()) 6 else 5)
    EisenCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 6.dp)) {
            Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = open).heightIn(min = 48.dp).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.habit_title), style = MaterialTheme.typography.titleMedium)
                    Text(doneLabel(views), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
                }
                Icon(Icons.ChevronRight, null, tint = EisenColors.MutedForeground)
            }
            for (row in shown.chunked(columns)) Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
                for (view in row) HabitDisc(view, Modifier.weight(1f)) { view.act(view.day, haptics, dispatch, open) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
            if (views.size > shown.size) TextButton(onClick = open, modifier = Modifier.padding(horizontal = 2.dp)) {
                Text(stringResource(R.string.habit_more, views.size - shown.size), color = EisenColors.MutedForeground)
            }
        }
    }
}

@Composable
private fun HabitDisc(view: HabitView, modifier: Modifier, onClick: () -> Unit) {
    val label = view.actionLabel()
    val status = view.status()
    Column(modifier.clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = onClick)
        .semantics { contentDescription = label; stateDescription = status }.padding(horizontal = 2.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(54.dp).ticked(view.done), contentAlignment = Alignment.Center) {
            if (!view.done) ProgressRing(view.fraction, view.habit.color.tint, 54.dp, 3.dp)
            HabitMark(view.habit.icon, view.habit.color, size = if (view.done) 54.dp else 43.dp, done = view.done, shape = CircleShape)
        }
        Text(view.habit.name, style = MaterialTheme.typography.labelSmall, color = EisenColors.MutedForeground, textAlign = TextAlign.Center,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Two or three cards a row. The whole card opens Habits. */
@Composable
internal fun HabitCompactCard(model: Model, third: Boolean, open: () -> Unit) {
    val views = rememberToday(model)
    val title = stringResource(R.string.habit_title)
    EisenCard(Modifier.fillMaxSize(), onClick = open) {
        if (views.isEmpty()) CompactTile(title, third, EisenColors.Foreground) {
            HabitMark(HabitIcon.CHECK, HabitColor.BLUE, size = 32.dp)
            TileNote(stringResource(if (model.state.habits.isEmpty()) R.string.habit_add else R.string.habit_nothing_planned))
        } else if (third) CompactTile(title, true, EisenColors.Foreground) {
            val done = views.count { it.done }
            val size = if (largeText()) 72.dp else 56.dp
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                ProgressRing(done.toFloat() / views.size, EisenColors.Foreground, size, 5.dp) {
                    Text("$done/${views.size}", style = MaterialTheme.typography.labelLarge.merge(TabularNumbers), fontWeight = FontWeight.Bold)
                }
            }
        } else CompactTile(title, false, EisenColors.Foreground) {
            val waiting = views.sortedBy { it.done }
            TileValue(doneLabel(views), false)
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                for (view in waiting.take(4)) HabitMark(view.habit.icon, view.habit.color, size = 28.dp, done = view.done)
            }
            waiting.firstOrNull { !it.done }?.let { TileNote(stringResource(R.string.habit_next_up, it.habit.name)) }
        }
    }
}
