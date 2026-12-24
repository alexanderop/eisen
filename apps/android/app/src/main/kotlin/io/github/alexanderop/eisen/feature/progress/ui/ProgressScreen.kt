package io.github.alexanderop.eisen.feature.progress.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.FoodWeek
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.Recap
import io.github.alexanderop.eisen.app.elm.TargetCard
import io.github.alexanderop.eisen.app.elm.recapFood
import io.github.alexanderop.eisen.app.elm.today
import io.github.alexanderop.eisen.core.ui.EisenCard
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.Icons
import io.github.alexanderop.eisen.core.ui.LeadingIcon
import io.github.alexanderop.eisen.core.ui.ScreenBottom
import io.github.alexanderop.eisen.feature.progress.calendarWeeks
import java.time.temporal.ChronoUnit
import java.util.Locale

internal val Gutter = Modifier.padding(horizontal = 16.dp)

/** Selected calendar period inside History. */
@Composable
fun ProgressScreen(model: Model, dispatch: (Msg) -> Unit, report: Recap, picker: @Composable () -> Unit) {
    val state = model.state
    val range = report.range

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = 4.dp, bottom = ScreenBottom),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val trained = state.history.isNotEmpty() || state.timerSessions.isNotEmpty() || state.activitySessions.isNotEmpty()
        if (!trained && state.weights.isEmpty() && state.foodLog.isEmpty()) {
            Section(Gutter) {
                Text("Finish your first workout and your progress shows up here.", color = EisenColors.MutedForeground)
            }
            return@Column
        }
        PeriodOverview(model, report, picker)
        if (report.sessions > 0) Consistency(model, report)
        if (report.seconds > 0) {
            Section(Gutter) {
                PeriodHead("Training time", range.title)
                Text(trainingTime(report.seconds), style = MaterialTheme.typography.headlineMedium)
                report.sports.filter { it.second > 0 }.forEach { (sport, seconds) ->
                    Row(Modifier.fillMaxWidth()) {
                        Text(sport, Modifier.weight(1f))
                        Text(trainingTime(seconds), color = EisenColors.Primary)
                    }
                }
            }
        }
        if (report.food != null) {
            val food = remember(state, report) { recapFood(state, report) }
            FoodSection(food, report, dispatch)
        }
    }
}

private fun trainingTime(seconds: Long): String = when {
    seconds < 60 -> "$seconds s"
    seconds % 60 == 0L -> "${seconds / 60} min"
    else -> "${seconds / 60} min ${seconds % 60} s"
}

@Composable
private fun Consistency(model: Model, report: Recap) {
    val state = model.state
    val range = report.range
    val weeks = remember(state, range, model.zone, today(model)) {
        val count = ChronoUnit.WEEKS.between(range.start.minusDays(range.start.dayOfWeek.value - 1L), range.end).toInt() + 1
        val end = range.end.plusDays(1).atStartOfDay(model.zone).toInstant().toEpochMilli() - 1
        val cutoff = minOf(model.now, end)
        calendarWeeks(state.history.filter { it.startedAt <= cutoff }, cutoff, count, model.zone,
            timers = state.timerSessions.filter { it.startedAt <= cutoff },
            activities = state.activitySessions.filter { it.loggedAt <= cutoff })
    }
    val counts = report.days.groupBy { it.date.minusDays(it.date.dayOfWeek.value - 1L) }
        .values.map { week -> week.sumOf { it.sessions } }
    // Give the current, unfinished week time to continue a streak.
    val pending = range.end.toString() == today(model) && counts.last() == 0
    val streak = (if (pending) counts.dropLast(1) else counts).takeLastWhile { it > 0 }.size
    Section(Gutter) {
        PeriodHead("Consistency", range.title)
        TrainingCalendar(weeks, range.start..range.end, today(model))
        Stats(
            listOf(
                Stat("Active weeks", counts.count { it > 0 }.toString()),
                Stat("Weeks in a row", streak.toString(), icon = Icons.Streak.takeIf { streak > 0 }),
                Stat("Per week", String.format(Locale.ROOT, "%.1f", counts.average())),
            ),
        )
    }
}

@Composable
private fun FoodSection(week: FoodWeek, report: Recap, dispatch: (Msg) -> Unit) {
    Section(Gutter) {
        PeriodHead("Food", report.range.title)
        FoodWeekBars(week, report) { day -> dispatch(Msg.Food.OpenDay(day)) }
        Stats(
            listOf(
                Stat("Avg kcal", week.averageKcal?.let { "%,d".format(Locale.US, it) } ?: "–", "per day logged"),
                Stat("Avg protein", week.averageProtein?.let { "$it g" } ?: "–", "per day logged"),
                Stat("Protein goal", week.proteinDays?.let { "$it of ${week.days.size}" } ?: "–", if (week.proteinDays == null) "none set" else "days reached"),
            ),
        )
    }
}

@Composable
internal fun Section(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    EisenCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), content = content)
    }
}

@Composable
private fun PeriodHead(title: String, dates: String) {
    FlowRow(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(title, Modifier.padding(end = 12.dp).semantics { heading() }, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(dates, color = EisenColors.MutedForeground, fontSize = 15.sp)
    }
}

@Composable
internal fun SectionHead(title: String, aside: String) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            title,
            Modifier.weight(1f).semantics { heading() },
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(aside, color = EisenColors.MutedForeground, fontSize = 15.sp)
    }
}

/**
 * A goal with a day and how far along it is: the title and the percent, the bar, and the lines under it (from where to
 * where, what is left, what it takes). [unmeasured] stands in while there is nothing to measure yet.
 */
@Composable
internal fun GoalWay(goal: TargetCard, unmeasured: String) {
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp).clearAndSetSemantics { contentDescription = goal.label }) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.Bottom) {
            Text(goal.title, style = MaterialTheme.typography.headlineSmall)
            goal.percent?.let { Text(it, style = MaterialTheme.typography.titleLarge, color = EisenColors.Primary) }
        }
        val fraction = goal.fraction
        if (fraction == null) {
            Text(unmeasured, Modifier.padding(top = 4.dp), color = EisenColors.MutedForeground)
        } else {
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp).height(10.dp),
                color = EisenColors.Primary,
                trackColor = EisenColors.Border,
                drawStopIndicator = {},
            )
            for (line in listOfNotNull(goal.way, goal.left, listOfNotNull(goal.pace, goal.line).joinToString(" · ").ifEmpty { null })) {
                Text(line, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

internal class Stat(val label: String, val value: String, val note: String? = null, val icon: ImageVector? = null)

@Composable
internal fun Stats(stats: List<Stat>) {
    Column(Modifier.padding(top = 16.dp)) {
        HorizontalDivider(color = EisenColors.Border)
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (stat in stats) {
                Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                    Text(stat.label, color = EisenColors.MutedForeground, fontSize = 12.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        stat.icon?.let { LeadingIcon(it, EisenColors.Primary) }
                        Text(stat.value, style = MaterialTheme.typography.titleMedium)
                    }
                    stat.note?.let { Text(it, color = EisenColors.MutedForeground, fontSize = 12.sp) }
                }
            }
        }
    }
}
