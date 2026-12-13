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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.FOOD_WEEK_DAYS
import io.github.alexanderop.eisen.app.elm.FoodWeek
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.Recap
import io.github.alexanderop.eisen.app.elm.TargetCard
import io.github.alexanderop.eisen.app.elm.foodWeek
import io.github.alexanderop.eisen.app.elm.goalWeeks
import io.github.alexanderop.eisen.app.elm.GoalWeeks
import io.github.alexanderop.eisen.app.elm.today
import io.github.alexanderop.eisen.app.elm.trainingSeconds
import io.github.alexanderop.eisen.app.elm.trainingTimes
import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.core.ui.EisenCard
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.ScreenBottom
import io.github.alexanderop.eisen.feature.progress.calendarWeeks
import io.github.alexanderop.eisen.feature.progress.weekStreak
import java.util.Locale

private const val WEEKS = 12

internal val Gutter = Modifier.padding(horizontal = 16.dp)

/** Training summary and recent trends inside History. */
@Composable
fun ProgressScreen(model: Model, dispatch: (Msg) -> Unit, report: Recap, picker: @Composable () -> Unit) {
    val state = model.state
    val now = remember(state, today(model), model.zone) { model.now }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = 4.dp, bottom = ScreenBottom),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val week = foodWeek(model.copy(now = now))
        val goalWeeks = goalWeeks(model.copy(now = now))
        val trained = state.history.isNotEmpty() || state.timerSessions.isNotEmpty() || state.activitySessions.isNotEmpty()
        if (trained || state.weights.isNotEmpty() || state.foodLog.isNotEmpty()) {
            PeriodOverview(model, report, picker)
            Text("Recent trends", Gutter.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        }
        if (!trained) {
            Section(Gutter) {
                Text("Finish your first workout and your progress shows up here.", color = EisenColors.MutedForeground)
            }
            week?.let { FoodSection(it, dispatch) }
            goalWeeks?.let { GoalSection(it) }
            return@Column
        }

        // A day with an interval timer is a training day. Volume and records stay with the workouts.
        Consistency(state, now)
        val times = remember(state.history, state.timerSessions, state.activitySessions, now) { trainingSeconds(state, now) }
        if (times.isNotEmpty()) {
            Section(Gutter) {
                SectionHead("Training time", "Last 7 days")
                Text(trainingTime(times.values.sum()), style = MaterialTheme.typography.headlineMedium)
                times.entries.sortedByDescending { it.value }.forEach { (sport, seconds) ->
                    Row(Modifier.fillMaxWidth()) {
                        Text(sport, Modifier.weight(1f))
                        Text(trainingTime(seconds), color = EisenColors.Primary)
                    }
                }
            }
        }
        week?.let { FoodSection(it, dispatch) }
        goalWeeks?.let { GoalSection(it) }
    }
}

private fun trainingTime(seconds: Long): String = when {
    seconds < 60 -> "$seconds s"
    seconds % 60 == 0L -> "${seconds / 60} min"
    else -> "${seconds / 60} min ${seconds % 60} s"
}

@Composable
private fun Consistency(state: AppState, now: Long) {
    val history = state.history
    val timers = state.timerSessions
    val activities = state.activitySessions
    val weeks = remember(history, timers, activities, now) {
        calendarWeeks(history, now, WEEKS, timers = timers, activities = activities)
    }
    val counts = weeks.map { week -> week.sumOf { it.workouts.size + it.timers.size + it.activities.size } }
    val firstTrained = counts.indexOfFirst { it > 0 }
    val streak = remember(history, timers, activities, now) { weekStreak(trainingTimes(state), now) }
    // Weeks before the first workout do not pull the average down.
    val perWeek = if (firstTrained == -1) 0.0 else counts.sum().toDouble() / (counts.size - firstTrained)

    Section(Gutter) {
        SectionHead("Consistency", "Last $WEEKS weeks")
        TrainingCalendar(weeks)
        Stats(
            listOf(
                Stat("This week", counts.last().toString()),
                Stat("Weeks in a row", streak.toString()),
                Stat("Per week", String.format(Locale.ROOT, "%.1f", perWeek)),
            ),
        )
    }
}

/** The last seven days of food: bars against the goal, the averages over the days logged, the days the protein goal was reached. */
@Composable
private fun FoodSection(week: FoodWeek, dispatch: (Msg) -> Unit) {
    Section(Gutter) {
        SectionHead("Food", "Last $FOOD_WEEK_DAYS days")
        FoodWeekBars(week) { day -> dispatch(Msg.Food.OpenDay(day)) }
        Stats(
            listOf(
                Stat("Avg kcal", week.averageKcal?.let { "%,d".format(Locale.US, it) } ?: "–", "per day logged"),
                Stat("Avg protein", week.averageProtein?.let { "$it g" } ?: "–", "per day logged"),
                Stat("Protein goal", week.proteinDays?.let { "$it of $FOOD_WEEK_DAYS" } ?: "–", if (week.proteinDays == null) "none set" else "days reached"),
            ),
        )
    }
}

/** The calorie goal week by week: how many days reached it and how many missed it. */
@Composable
private fun GoalSection(weeks: GoalWeeks) {
    Section(Gutter) {
        SectionHead("Calorie goal", "%,d kcal".format(Locale.US, weeks.goalKcal))
        GoalWeekRows(weeks)
    }
}

@Composable
internal fun Section(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    EisenCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), content = content)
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

internal class Stat(val label: String, val value: String, val note: String? = null)

@Composable
internal fun Stats(stats: List<Stat>) {
    Column(Modifier.padding(top = 16.dp)) {
        HorizontalDivider(color = EisenColors.Border)
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (stat in stats) {
                Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                    Text(stat.label, color = EisenColors.MutedForeground, fontSize = 12.sp)
                    Text(stat.value, style = MaterialTheme.typography.titleMedium)
                    stat.note?.let { Text(it, color = EisenColors.MutedForeground, fontSize = 12.sp) }
                }
            }
        }
    }
}
