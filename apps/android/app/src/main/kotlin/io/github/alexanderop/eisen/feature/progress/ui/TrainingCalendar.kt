package io.github.alexanderop.eisen.feature.progress.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.core.holdText
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.Haptic
import io.github.alexanderop.eisen.core.ui.rememberHaptics
import io.github.alexanderop.eisen.core.ui.scrollFade
import io.github.alexanderop.eisen.feature.progress.CalendarDay
import io.github.alexanderop.eisen.feature.timer.activityNote
import io.github.alexanderop.eisen.feature.workout.activityDuration
import io.github.alexanderop.eisen.feature.workout.durationMinutes
import io.github.alexanderop.eisen.feature.workout.durationSeconds
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val GAP = 4.dp
private val CORNER = 5.dp

private fun CalendarDay.label(pattern: String) = date.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))

/** One line per workout or timer of the day: "Workout A, 50 min", "Tabata, 4:00", "Tabata (Jump rope), 4:00". */
private fun entries(day: CalendarDay): List<String> =
    day.workouts.map { workout ->
        val minutes = durationMinutes(workout)
        if (minutes == null) workout.name else "${workout.name}, $minutes min"
    } + day.timers.map { timer -> "${timer.name}${activityNote(timer)?.let { " ($it)" }.orEmpty()}, ${holdText(timer.seconds)}" } +
        day.activities.map { session -> "${session.routine.name}, ${activityDuration(session.routine.blocks.sumOf { it.durationSeconds })}" }

private fun describe(day: CalendarDay): String = entries(day).joinToString(", ")

/** Week and month use weekday columns. Longer ranges scroll horizontally by week. */
@Composable
fun TrainingCalendar(weeks: List<List<CalendarDay>>, range: ClosedRange<LocalDate>, today: String) {
    val haptics = rememberHaptics()
    var picked by rememberSaveable(range.start, range.endInclusive) { mutableStateOf<Long?>(null) }
    val selected = weeks.flatten().firstOrNull { it.time == picked && it.trained && it.date in range }
    val longRange = weeks.size > 6
    val rows = if (longRange) (0..6).map { index -> weeks.map { it[index] } } else weeks
    val scroll = rememberScrollState()
    val grid = if (longRange) Modifier.scrollFade(scroll).horizontalScroll(scroll).width(36.dp * weeks.size) else Modifier.fillMaxWidth()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Column(grid, verticalArrangement = Arrangement.spacedBy(GAP)) {
            Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(GAP)) {
                for (day in rows.first()) {
                    val label = when {
                        !longRange -> day.label("EEE")
                        day.date.dayOfMonth <= 7 && day.date in range -> day.label("LLL")
                        else -> ""
                    }
                    Text(label, Modifier.weight(1f), color = EisenColors.MutedForeground, fontSize = 11.sp, maxLines = 1)
                }
            }
            for (row in rows) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GAP)) {
                    for (day in row) {
                        if (day.date !in range) {
                            Spacer(Modifier.weight(1f))
                        } else {
                            Day(day, day.time == picked, day.date.toString() == today, {
                                picked = if (day.time == picked) null else day.time
                                haptics.perform(Haptic.TAP)
                            }, Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        FlowRow(
            Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .heightIn(min = 20.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (selected != null) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(selected.label("EEE, MMM d"), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    for (line in entries(selected)) Text(line, fontSize = 13.sp, color = EisenColors.MutedForeground)
                }
            } else {
                Text(stringResource(R.string.ui_tap_a_lit_day_to_see_the_workout), fontSize = 13.sp, color = EisenColors.MutedForeground)
            }
        }
    }
}

@Composable
private fun Day(day: CalendarDay, picked: Boolean, today: Boolean, onPick: () -> Unit, modifier: Modifier) {
    val trained = day.trained
    val primary = EisenColors.Primary
    val square = modifier.aspectRatio(1f)
    if (!trained) {
        Box(square.drawBehind { drawDay(today, picked = false, trained = false, primary) })
        return
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.88f else 1f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "press")
    val description = "${day.label("EEE, MMM d")}: ${describe(day)}"
    Box(
        square
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .drawBehind { drawDay(today, picked, trained = true, primary) }
            .semantics {
                contentDescription = description
                selected = picked
            }
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onPick),
    )
}

/** The rings sit outside the square with a gap in the card colour, like the web's box-shadows. */
private fun DrawScope.drawDay(today: Boolean, picked: Boolean, trained: Boolean, primary: Color) {
    val corner = CORNER.toPx()
    fun ring(spread: Float, color: Color) = drawRoundRect(
        color,
        topLeft = Offset(-spread, -spread),
        size = Size(size.width + spread * 2, size.height + spread * 2),
        cornerRadius = CornerRadius(corner + spread),
    )
    when {
        picked -> {
            ring(4.dp.toPx(), primary)
            ring(2.dp.toPx(), EisenColors.Card)
        }
        today -> {
            ring(3.5.dp.toPx(), EisenColors.Foreground)
            ring(2.dp.toPx(), EisenColors.Card)
        }
    }
    drawRoundRect(if (trained) primary else EisenColors.Muted, cornerRadius = CornerRadius(corner))
}
