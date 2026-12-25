package io.github.alexanderop.eisen.feature.progress.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.ui.*
import java.time.LocalDate
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WeekDetail(
    model: Model, week: ProgressWeek, key: String, dispatch: (Msg) -> Unit,
    show: (String) -> Unit, change: (Int) -> Unit, close: () -> Unit,
) {
    val day = week.plans.find { key == "day:${it.day}" }
    val line = week.lines.find { key == "line:" + it.key }
    val visit = week.visits.find { key == "visit:" + it.id }
    val current = firstOfWeek(model)
    if (key == "calendar") {
        DayPickerDialog(week.report.range.start.toString(), "1900-01-01", today(model), { date ->
            close()
            change(Math.floorDiv(LocalDate.parse(date).toEpochDay() - current, 7L).toInt())
        }, close)
        return
    }
    val title = when (key) {
        "pick" -> "Choose week"
        "goals" -> if (week.first == current) stringResource(R.string.shared_weekly_goals) else "Plan and attendance"
        "volume" -> "Volume lifted"
        "records" -> "Personal bests"
        "nutrition" -> "Nutrition"
        else -> day?.label ?: line?.name ?: visit?.title ?: stringResource(R.string.shared_progress)
    }
    ModalBottomSheet(onDismissRequest = close, sheetState = rememberFullSheetState(), containerColor = EisenColors.Card) {
        Row(Modifier.fillMaxWidth().padding(start = ScreenInset, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            ActionIcon(Icons.Close, stringResource(R.string.shared_close), onClick = close)
        }
        key(key) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = ScreenInset)
                .padding(top = 12.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when {
                    key == "pick" -> {
                        for (offset in 0 downTo -3) {
                            val range = recapRange(LocalDate.parse(today(model)), RecapPeriod.WEEK, offset)
                            val label = when (offset) {
                                0 -> stringResource(R.string.shared_this_week)
                                -1 -> "Last week"
                                else -> "${-offset} weeks ago"
                            }
                            DetailRow(label, range.title) { close(); change(offset) }
                        }
                        TextButton(onClick = { show("calendar") }) { Text(stringResource(R.string.ui_choose_a_date)) }
                    }
                    key == "goals" -> {
                        if (week.first == current) weekProgress(model).forEach {
                            WeekHeading(it.label, "${it.done} / ${it.target}${it.unit}".trim())
                        }
                        Text("${week.matched} of ${week.scheduled.size} planned visits complete · ${counted(week.extra, "extra session")}")
                        Text(stringResource(R.string.ui_each_workout_timer_or_activity_counts_once_even_with_multiple_spo),
                            color = EisenColors.MutedForeground)
                        for (plan in week.plans) {
                            val count = week.visits.count { it.day == plan.day }
                            val schedule = schedule(plan, planningToday(model))
                            DetailRow(plan.label, (schedule + counted(count, "session")).joinToString(" · ")) { show("day:${plan.day}") }
                        }
                    }
                    day != null -> {
                        schedule(day, planningToday(model)).forEach { Text(it) }
                        val visits = week.visits.filter { it.day == day.day }
                        if (visits.isEmpty()) Text(stringResource(R.string.ui_no_sessions_logged))
                        else VisitList(visits, show)
                        TextButton(onClick = { show("goals") }) { Text(stringResource(R.string.ui_view_whole_week)) }
                    }
                    visit != null -> {
                        Text(listOf(formatDate(visit.time), visit.duration).filter(String::isNotBlank).joinToString(" · "))
                        visit.details.forEach { Text(it) }
                        TextButton(onClick = { show("day:${visit.day}") }) { Text("All sessions that day") }
                    }
                    key == "volume" -> {
                        Text(week.report.lifting.orEmpty())
                        Text(stringResource(R.string.ui_each_set_contributes_its_logged_load_multiplied_by_the_number_of))
                        VisitList(week.visits.filter { visit -> week.lifts.any { line -> line.points.any { it.session == visit.id } } }, show)
                    }
                    key == "records" -> {
                        val records = week.records
                        if (records.isEmpty()) Text(stringResource(R.string.ui_no_new_lifting_or_timed_workout_records_this_week))
                        records.forEach { WeekHeading(it.name, "${it.date} · ${it.result}") }
                        TextButton(onClick = { close(); dispatch(Msg.Nav.OpenMedals) }) { Text(stringResource(R.string.ui_view_medals)) }
                    }
                    key == "nutrition" -> {
                        Text(week.report.food ?: "No food logged this week.")
                        week.proteinGoal?.let { Text("${it} g protein goal reached on ${counted(week.proteinDays ?: 0, "day")}.") }
                        FoodDays(week.report) { close(); dispatch(it) }
                    }
                    line != null -> LineDetail(line, week, show) { view ->
                        close()
                        dispatch(Msg.Nav.ShowHistory(view))
                    }
                }
            }
        }
    }
}

private fun schedule(day: PlanDay, today: Long): List<String> = day.visits.map {
    val status = when {
        it.occurrence.entry.skipped -> "Skipped"
        it.done -> "Complete"
        day.day < today -> "Missed"
        else -> "Planned"
    }
    "$status · ${it.option?.title ?: "Removed routine"}"
}.ifEmpty { if (day.rest) listOf("Rest day") else emptyList() }

@Composable
internal fun VisitList(visits: List<ProgressVisit>, show: (String) -> Unit) {
    EisenCard {
        for (visit in visits) DetailRow(visit.title,
            (listOf(formatShortDate(visit.time), visit.duration) + visit.sports).filter(String::isNotBlank).joinToString(" · ")) {
            show("visit:" + visit.id)
        }
    }
}

@Composable
internal fun FoodDays(report: Recap, dispatch: (Msg) -> Unit) {
    for (day in report.days.asReversed()) {
        val detail = day.kcal?.let { "$it kcal · ${day.protein?.roundToInt()} g protein" } ?: "No food logged"
        DetailRow(day.label, detail) { dispatch(Msg.Food.OpenDay(day.date.toString())) }
    }
}

@Composable
private fun LineDetail(line: ResultLine, week: ProgressWeek, show: (String) -> Unit, open: (HistoryView) -> Unit) {
    var selected by remember { mutableStateOf<Long?>(null) }
    val point = line.points.find { it.time == selected } ?: line.latest
    val series = listOf(ChartSeries(line.key, line.name, line.tint(), line.points.map {
        ChartPoint(it.time, it.value, missed = it.missed)
    })) + if (line.measure == Measure.WEIGHT) listOf(ChartSeries("scale", "Scale", EisenColors.MutedForeground,
        line.points.mapNotNull { p -> p.scale?.let { ChartPoint(p.time, it) } }, dots = true)) else emptyList()
    WeekHeading(line.format(point.value), formatDate(point.time))
    Text(point.detail, color = EisenColors.MutedForeground)
    if (line.measure == Measure.LOAD && line.points.any { it.mixed }) {
        Text(stringResource(R.string.ui_the_line_shows_the_load_used_across_all_logged_sets_the_heaviest))
    }
    if (line.measure == Measure.WEIGHT && line.points.size > 1) Text(stringResource(R.string.ui_dots_are_scale_readings_the_line_smooths_daily_changes))
    if (line.points.size > 1) {
        TimeChart(series, selected, { selected = it }, line::format, ::formatShortDate, line.name, events = true)
        Text("Latest vs previous week · ${line.change(week.first)}", color = line.tint())
    } else Text(stringResource(R.string.ui_log_another_result_to_see_a_trend))
    week.nextLift?.takeIf { it.line.key == line.key }?.let {
        WeekHeading(it.action)
        Text(listOfNotNull(it.reason, it.warning).joinToString(" "))
    }
    if (line.measure == Measure.WEIGHT) {
        TextButton(onClick = { open(HistoryView.WEIGHT) }) { Text(stringResource(R.string.ui_view_body_weight_and_goal)) }
    }
    WeekHeading("Recent results")
    line.points.takeLast(10).asReversed().forEach { p ->
        val label = "${formatDate(p.time)} · ${line.format(p.value)}"
        val detail = if (p.missed) "Incomplete · ${p.detail}" else p.detail
        if (p.session != null && p.day >= week.first) DetailRow(label, detail) { show("visit:" + p.session) }
        else {
            Text(label, fontWeight = FontWeight.Bold)
            Text(detail, color = EisenColors.MutedForeground)
        }
    }
}
