package io.github.alexanderop.eisen.feature.progress.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.ui.*
import java.util.Locale

@Composable
fun WeeklyProgress(model: Model, dispatch: (Msg) -> Unit, week: ProgressWeek, offset: Int, change: (Int) -> Unit) {
    val view = model.nav.history
    val cards = rememberProgressCards(model)
    var panel by rememberSaveable(week.first, view) { mutableStateOf<String?>(null) }
    val show: (String) -> Unit = { panel = it }
    val header: @Composable () -> Unit = {
        WeekPicker(week, offset, change) { show("pick") }
        Column(Modifier.fillMaxWidth().padding(horizontal = ScreenInset), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            when (view) {
                HistoryView.STRENGTH -> {
                    if (week.report.sets > 0) {
                        EisenCard(Modifier.fillMaxWidth(), onClick = { show("volume") }) {
                            val volume = String.format(Locale.US, "%,d", week.report.volume)
                            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1.3f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        LeadingIcon(Icons.Workouts, EisenColors.MutedForeground)
                                        Text(stringResource(R.string.ui_volume_lifted), style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground)
                                    }
                                    Text("$volume ${week.report.unit.label}", style = MaterialTheme.typography.titleLarge)
                                }
                                Column(Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        LeadingIcon(Icons.Sets, EisenColors.MutedForeground)
                                        Text(stringResource(R.string.ui_working_sets), style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground)
                                    }
                                    Text(week.report.sets.toString(), style = MaterialTheme.typography.titleLarge)
                                }
                                Icon(Icons.ChevronRight, null, tint = EisenColors.MutedForeground)
                            }
                        }
                        WeekHeading(stringResource(R.string.shared_exercises), "Latest attempt")
                    }
                    if (week.lifts.isEmpty()) Text(stringResource(R.string.ui_no_sets_logged_this_week), color = EisenColors.MutedForeground)
                    else {
                        Results(week.lifts, week.first, show, details = true)
                        NextLiftCard(week, show)
                    }
                    if (offset == 0) StatList(model, cards, dispatch, listOf(CardGroup.TRAINING))
                    if (model.state.history.isNotEmpty()) WeekHeading("Long-term trends")
                }
                HistoryView.ACTIVITIES -> {
                    if (offset == 0) StatList(model, cards, dispatch, listOf(CardGroup.ACTIVITY))
                    WeekHeading("Time by sport", recapTime(week.report.seconds))
                    if (week.visits.isEmpty()) EmptyWeek(dispatch)
                    else {
                        Text("${counted(week.report.sessions, "session")} on ${counted(week.report.activeDays, "active day")}",
                            color = EisenColors.MutedForeground)
                        EisenCard {
                            week.report.sports.forEach { (sport, seconds) ->
                                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        LeadingIcon(sportIcon(sport), EisenColors.MutedForeground)
                                        Text(sport, Modifier.weight(1f))
                                        Text(recapTime(seconds))
                                    }
                                    LinearProgressIndicator(
                                        progress = { seconds.toFloat() / week.report.seconds.coerceAtLeast(1) },
                                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                        color = Blue, trackColor = EisenColors.Border,
                                    )
                                }
                            }
                        }
                        week.report.distance?.let { Text(it) }
                        if (week.activities.isNotEmpty()) {
                            WeekHeading("Results", "vs previous week")
                            Results(week.activities, week.first, show)
                        }
                        WeekHeading("Sessions")
                        VisitList(week.visits, show)
                    }
                }
                else -> {
                    ProgressHero(model, week, show) {
                        if (offset == 0) cards.byKey["sessions"]?.let { PinButton(it, cards, dispatch) }
                    }
                    if (offset == 0) StatList(model, cards, dispatch, showGoal = false)
                    if (week.highlights.isNotEmpty()) {
                        WeekHeading("Highlights", if (offset == 0) "vs last week" else "vs previous week")
                        Results(week.highlights, week.first, show)
                    }
                    if (week.visits.isEmpty() && offset == 0) EmptyWeek(dispatch)
                    NextLiftCard(week, show)
                    WeekHeading("Week in detail")
                    EisenCard {
                        DetailRow(if (offset == 0) stringResource(R.string.shared_weekly_goals) else "Plan and attendance",
                            "${counted(week.report.sessions, "session")} · ${recapTime(week.report.seconds)}") { show("goals") }
                        DetailRow("Personal bests", counted(week.records.size, "new record")) { show("records") }
                        DetailRow("Nutrition", week.report.food ?: "No food logged") { show("nutrition") }
                        DetailRow("Summary", "Week, month, year and streaks") { dispatch(Msg.Nav.ShowHistory(HistoryView.PROGRESS)) }
                    }
                }
            }
        }
    }
    if (view == HistoryView.STRENGTH) {
        StrengthScreen(model, dispatch, week.lifts.isNotEmpty(), cards, header)
    } else {
        key(view, week.first) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = ScreenBottom)) { header() }
        }
    }
    panel?.let { key ->
        WeekDetail(model, week, key, dispatch, show, change) { panel = null }
    }
}

@Composable
private fun EmptyWeek(dispatch: (Msg) -> Unit) {
    EmptyPanel(stringResource(R.string.ui_no_sessions_yet), stringResource(R.string.ui_finish_a_workout_run_a_timer_or_log_an_activity_to_see_your_resul)) {
        TextButton(onClick = { dispatch(Msg.Nav.ShowTrain(TrainPage.STRENGTH)) }) { Text(stringResource(R.string.shared_view_routines)) }
        TextButton(onClick = { dispatch(Msg.Nav.SelectTab(Tab.TIMER)) }) { Text(stringResource(R.string.shared_open_timer)) }
    }
}

@Composable
internal fun WeekHeading(title: String, hint: String = "") {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        if (hint.isNotEmpty()) Text(hint, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun DetailRow(title: String, detail: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground)
        }
        Icon(Icons.ChevronRight, null, tint = EisenColors.MutedForeground)
    }
}

private val Blue = Color(0xff81c7ff)
private val Violet = Color(0xffc7a6ff)

@Composable
internal fun ResultLine.tint() = when (measure) {
    Measure.WEIGHT -> Violet
    Measure.TIME, Measure.ROUNDS -> Blue
    else -> EisenColors.Primary
}

@Composable
private fun Results(lines: List<ResultLine>, first: Long, show: (String) -> Unit, details: Boolean = false) {
    EisenCard {
        for ((index, line) in lines.withIndex()) {
            if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = EisenColors.Border)
            val color = line.tint()
            Row(Modifier.fillMaxWidth().clickable { show("line:" + line.key) }.padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val icon = when (line.measure) {
                    Measure.WEIGHT -> Icons.Scale
                    Measure.TIME, Measure.ROUNDS -> sportIcon(line.sport)
                    else -> Icons.Workouts
                }
                if (details && line.image != null) ExerciseTile(line.image, line.name, size = 52.dp)
                else Box(Modifier.size(36.dp).background(color.copy(alpha = .12f), CircleShape), contentAlignment = Alignment.Center) {
                    Icon(icon, null, Modifier.size(21.dp), tint = color)
                }
                Column(Modifier.weight(1f)) {
                    Text(line.name, style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                        Text(line.format(line.latest.value), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (line.measure == Measure.LOAD && line.increased(first)) LeadingIcon(Icons.Trend, color)
                            if (line.measure == Measure.REPS && line.increased(first)) LeadingIcon(Icons.Up, color)
                            Text(line.change(first), color = if (line.latest.missed) EisenColors.Warn else color,
                                style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (details) Text(line.latest.detail, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
                }
                if (!details && !largeText() && line.points.size > 1) Sparkline(line.points.takeLast(12), color)
                Icon(Icons.ChevronRight, null, Modifier.size(18.dp), tint = EisenColors.MutedForeground)
            }
        }
    }
}

@Composable
private fun Sparkline(points: List<ResultPoint>, color: Color) {
    Canvas(Modifier.size(62.dp, 30.dp)) {
        val low = points.minOf { it.value }
        val span = points.maxOf { it.value } - low
        val coords = points.mapIndexed { i, point ->
            val y = if (span == 0.0) .5f else ((point.value - low) / span).toFloat()
            Offset(size.width * i / points.lastIndex, size.height * (1f - y))
        }
        coords.zipWithNext { a, b -> drawLine(color, a, b, 2.dp.toPx(), StrokeCap.Round) }
        drawCircle(color, 3.dp.toPx(), coords.last())
    }
}

@Composable
private fun NextLiftCard(week: ProgressWeek, show: (String) -> Unit) {
    val lift = week.nextLift ?: return
    WeekHeading("Next lift")
    EisenCard(onClick = { show("line:" + lift.line.key) }) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(lift.line.name.uppercase(), style = MaterialTheme.typography.labelMedium,
                    letterSpacing = 1.sp, color = EisenColors.Primary)
                Text(lift.action, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(lift.reason, style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground)
            }
            lift.line.image?.let { ExerciseTile(it, lift.line.name, size = 80.dp) }
            Icon(Icons.ChevronRight, null, tint = EisenColors.MutedForeground)
        }
    }
}
