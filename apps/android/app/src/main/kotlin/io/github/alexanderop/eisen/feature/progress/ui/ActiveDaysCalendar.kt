package io.github.alexanderop.eisen.feature.progress.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.ActiveDays
import io.github.alexanderop.eisen.app.elm.RecapDay
import io.github.alexanderop.eisen.app.elm.recapTime
import io.github.alexanderop.eisen.core.Accent
import io.github.alexanderop.eisen.core.ui.*

private fun sportTint(name: String) = when (sportIcon(name)) {
    SportIcons.Strength -> Color(Accent.LIME.color)
    SportIcons.CrossTrainer -> Sky
    else -> Mint
}

private fun RecapDay.description() = "$label, " + sports.keys.joinToString().ifEmpty { "No sessions" }

@Composable
private fun SportStrip(day: RecapDay, compact: Boolean) {
    // Keep the same pair in the same order even when the longer activity changes.
    val sports = day.sports.entries.sortedByDescending { it.value }.take(2)
        .sortedBy { if (sportIcon(it.key) == SportIcons.Strength) "" else it.key.lowercase() }
    Row(Modifier.fillMaxSize().background(EisenColors.Muted), horizontalArrangement = Arrangement.spacedBy(1.dp)) {
        for ((name, _) in sports) {
            val tint = sportTint(name)
            Box(Modifier.weight(1f).fillMaxHeight().background(if (compact) tint else tint.copy(alpha = .16f)),
                contentAlignment = Alignment.Center) {
                if (!compact) Icon(sportIcon(name), null, Modifier.size(21.dp), tint = tint)
            }
        }
    }
}

@Composable
private fun Weekdays() {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        for (label in "MTWTFSS") Text(label.toString(), Modifier.weight(1f), textAlign = TextAlign.Center,
            color = EisenColors.MutedForeground, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun Legend(days: List<RecapDay>) {
    val names = days.flatMap { it.sports.keys }.groupBy { it.lowercase() }.values.sortedByDescending { it.size }
    if (names.isEmpty()) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        for (group in names.take(3)) {
            val name = group.first()
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(sportIcon(name), null, Modifier.size(18.dp), tint = sportTint(name))
                Caption(name)
            }
        }
    }
}

@Composable
internal fun CalendarGrid(data: ActiveDays, modifier: Modifier, compact: Boolean = true) {
    val dates = data.days.filter { it.sessions > 0 }.joinToString { it.description() }
    val shape = RoundedCornerShape(if (compact) 2.dp else 7.dp)
    if (!compact) Weekdays()
    Column(modifier.clearAndSetSemantics { contentDescription = dates.ifEmpty { "No active days" } },
        verticalArrangement = Arrangement.spacedBy(3.dp)) {
        for (week in data.days.chunked(7)) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                for (slot in 0..6) {
                    val day = week.getOrNull(slot)
                    val today = day?.date == data.days.last().date
                    Box(Modifier.weight(1f).clip(shape)
                        .then(if (today) Modifier.border(1.dp, EisenColors.Foreground, shape) else Modifier)) {
                        if (day != null) SportStrip(day, compact)
                    }
                }
            }
        }
    }
    if (!compact) Legend(data.days)
}

@Composable
internal fun MonthGrid(days: List<RecapDay>, outlineLast: Boolean) {
    var selected by rememberSaveable(days.first().date) {
        mutableStateOf(days.indexOfLast { it.sessions > 0 })
    }
    val shape = RoundedCornerShape(9.dp)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Weekdays()
        for ((w, week) in days.chunked(7).withIndex()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                for (slot in 0..6) {
                    val day = week.getOrNull(slot)
                    if (day == null) {
                        Spacer(Modifier.weight(1f))
                        continue
                    }
                    val index = w * 7 + slot
                    val today = outlineLast && index == days.lastIndex
                    val picked = index == selected
                    val border = when {
                        picked -> Modifier.border(2.dp, EisenColors.Primary, shape)
                        today -> Modifier.border(1.dp, EisenColors.Foreground, shape)
                        else -> Modifier
                    }
                    Column(Modifier.weight(1f).clip(shape).background(EisenColors.Muted).then(border)
                        .semantics { contentDescription = day.description() }
                        .selectable(picked, role = Role.Button) { selected = index },
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(day.date.dayOfMonth.toString(), Modifier.padding(top = 3.dp).clearAndSetSemantics {},
                            color = if (today) EisenColors.Primary else EisenColors.Foreground,
                            style = MaterialTheme.typography.labelMedium)
                        Box(Modifier.height(29.dp)) { SportStrip(day, compact = false) }
                    }
                }
            }
        }
    }
    Legend(days)
    val day = days.getOrNull(selected) ?: return
    Column(Modifier.fillMaxWidth().background(EisenColors.Muted, RoundedCornerShape(14.dp))
        .padding(12.dp).semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(day.label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            if (day.sports.isNotEmpty() && day.sports.values.all { it > 0 }) Caption("${recapTime(day.seconds)} total")
        }
        if (day.sessions == 0) Caption("No sessions logged")
        for ((name, seconds) in day.sports) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LeadingIcon(sportIcon(name), sportTint(name))
                Text(name, Modifier.weight(1f))
                Text(if (seconds > 0) recapTime(seconds) else "–")
            }
        }
    }
}
