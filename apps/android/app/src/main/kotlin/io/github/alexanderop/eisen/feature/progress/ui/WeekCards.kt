package io.github.alexanderop.eisen.feature.progress.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.ui.*

private const val MAX_PIPS = 7
private const val TOP_DRIVERS = 3

@Composable
private fun Muted(text: String) {
    Text(text, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun WeekSection(title: String) {
    Text(title, Modifier.padding(top = 4.dp).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
}

/** "1 session to go", "Goal reached · 1 extra". A finished week has nothing left to go. */
private fun goalStatus(done: Int, goal: Int, current: Boolean): String = when {
    done > goal -> "Goal reached · ${done - goal} extra"
    done == goal -> "Goal reached"
    current -> "${counted(goal - done, "session")} to go"
    else -> "${counted(goal - done, "session")} short of the goal"
}

/** Done sessions carry a check, open ones stay outlined, so the state reads without color. */
@Composable
private fun GoalPips(card: ProgressCard, done: Int, goal: Int) {
    val tint = card.tint()
    if (goal > MAX_PIPS) {
        ProgressTrack(done.toFloat() / goal, tint, animate = false)
        return
    }
    FlowRow(Modifier.clearAndSetSemantics { contentDescription = "$done of ${counted(goal, "session")} done" },
        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(goal) { i ->
            if (i < done) Box(Modifier.size(20.dp).background(tint, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Check, null, Modifier.size(13.dp), tint = EisenColors.Background)
            } else Box(Modifier.size(20.dp).border(1.5.dp, EisenColors.MutedForeground, CircleShape))
        }
    }
}

/** The full card: result, fair comparison, what made the difference and eight weeks of context. */
@Composable
internal fun WeekCard(card: ProgressCard, week: WeekAnalysis) {
    val now = week.current
    val value = now.value
    val goal = card.goal?.takeIf { it > 0 }
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CardTitle(card)
        if (value == null) {
            Muted(week.metric.empty)
            return@Column
        }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically) {
            CardValue(card)
            if (goal != null) GoalPips(card, value.toInt(), goal)
            else now.comparison?.let { Badge(card.signed(it.delta), card.tint()) }
        }
        Muted(when {
            goal != null -> "${goalStatus(value.toInt(), goal, true)} · This week"
            now.comparison != null -> "This week vs ${now.comparison.label}"
            else -> "This week so far · " + now.missing.orEmpty()
        })
        card.weekLeader(week, now)?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        Sparkline(card, Modifier.fillMaxWidth().height(62.dp), 8, grid = true)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            for (label in listOf(card.points.takeLast(8).first().label, "8 weeks", stringResource(R.string.shared_this_week))) {
                Text(label, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** Two per row keeps the comparison. Three per row keeps the result and its period. */
@Composable
internal fun ColumnScope.WeekTile(card: ProgressCard, week: WeekAnalysis, third: Boolean) {
    val now = week.current
    val value = now.value
    val goal = card.goal?.takeIf { it > 0 }
    when {
        value == null -> TileNote(week.metric.prompt)
        goal != null -> {
            val done = value.toInt()
            TileValue("${card.number(value)} / $goal", third)
            if (third) {
                ProgressTrack(done.toFloat() / goal, card.tint(), animate = false)
                TileNote(if (done >= goal) "Goal reached" else "${goal - done} to go")
            } else {
                GoalPips(card, done, goal)
                TileNote(goalStatus(done, goal, true))
            }
        }
        else -> {
            TileValue(card.reading(value), third)
            if (!third) TileNote(card.weekChange(now) ?: now.missing.orEmpty())
            Spacer(Modifier.weight(1f))
            Sparkline(card, Modifier.fillMaxWidth().height(if (third) 20.dp else 34.dp), if (third) 4 else 8)
        }
    }
    TileNote(stringResource(R.string.shared_this_week))
    if (third && week.metric == WeekMetric.VOLUME) now.comparison?.let {
        Muted("${it.label} · ${card.reading(it.baseline)}")
    }
}

/** The selected week of the detail sheet. The numbers match the card because both read the same [WeekReading]. */
@Composable
internal fun WeekHeadline(card: ProgressCard, week: WeekReading) {
    val value = week.value
    val goal = card.goal?.takeIf { it > 0 }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Muted(week.label)
        if (value == null) {
            Text(stringResource(R.string.ui_no_history), style = MaterialTheme.typography.titleLarge)
        } else {
            FlowRow(itemVerticalAlignment = Alignment.Bottom) {
                Text(card.number(value), style = TabularNumbers, fontSize = 42.sp, fontWeight = FontWeight.Bold)
                Text(card.reading(value).substringAfter(' '), Modifier.padding(start = 6.dp, bottom = 4.dp),
                    color = EisenColors.MutedForeground, style = MaterialTheme.typography.titleMedium)
            }
            if (goal != null) {
                GoalPips(card, value.toInt(), goal)
                val status = goalStatus(value.toInt(), goal, week.current)
                Text(if (week.current) status else "$status · Current goal", style = MaterialTheme.typography.labelLarge)
            }
        }
        val then = week.comparison
        if (then == null) week.missing?.let { Muted(it) }
        else {
            Text(card.weekChange(week).orEmpty(), color = card.tint(), style = MaterialTheme.typography.labelLarge)
            Muted("${card.reading(then.baseline)} then" + if (week.current) " · The same weekdays are compared." else "")
        }
    }
}

/** What moved the selected week, what it is made of and the records behind it. */
@Composable
internal fun WeekBreakdown(card: ProgressCard, analysis: WeekAnalysis, week: WeekReading) {
    if (week.value == null) return
    val metric = analysis.metric
    val drivers = remember(analysis, week) { analysis.drivers(week) }
    if (drivers.isNotEmpty()) {
        WeekSection("What changed")
        Muted("Compared with ${week.comparison?.label}")
        var showAll by rememberSaveable(week.start) { mutableStateOf(false) }
        for (driver in if (showAll) drivers else drivers.take(TOP_DRIVERS)) {
            PairLine(driver.label, "${card.reading(driver.before)} → ${card.reading(driver.now)}", card.signed(driver.delta))
        }
        if (drivers.size > TOP_DRIVERS) TextButton(onClick = { showAll = !showAll }) {
            Text(if (showAll) stringResource(R.string.ui_show_fewer_changes) else "Show all ${drivers.size} changes")
        }
    }
    WeekSection(if (metric == WeekMetric.RUNNING) "Runs" else "What counted")
    var split by rememberSaveable { mutableStateOf(metric.splits.first()) }
    if (metric.splits.size > 1) ChoiceGroup(metric.splits, split, { it.label }, { split = it })
    val groups = remember(analysis, week, split) { analysis.groups(week, split) }
    if (groups.isEmpty()) Muted("Nothing logged in this period.")
    key(week.start, split) {
        var open by rememberSaveable { mutableStateOf<String?>(null) }
        Column {
            for (group in groups) {
                HorizontalDivider(color = EisenColors.Border)
                GroupRow(card, metric, group, open == group.key) { open = if (open == group.key) null else group.key }
            }
        }
    }
    if (metric == WeekMetric.VOLUME) {
        val records = remember(analysis, week) { analysis.records(week) }
        if (records.isNotEmpty()) WeekSection("Lift records")
        for (record in records) PairLine(record.name, record.date, record.result)
        analysis.best?.let { best ->
            WeekSection("Heaviest week")
            PairLine(best.label, if (best.start == week.start) "The week you are viewing" else null, card.reading(best.value))
        }
    }
    if (metric == WeekMetric.RUNNING) RunMilestones(card, analysis)
}

@Composable
private fun PairLine(label: String, detail: String?, value: String) {
    FlowRow(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
        Column {
            Text(label)
            if (!detail.isNullOrEmpty()) Muted(detail)
        }
        Text(value, fontWeight = FontWeight.SemiBold, style = TabularNumbers)
    }
}

@Composable
private fun GroupRow(card: ProgressCard, metric: WeekMetric, group: WeekGroup, open: Boolean, toggle: () -> Unit) {
    // One session is always one: its duration says more than the count.
    val value = if (metric == WeekMetric.SESSIONS) "" else card.reading(group.value)
    if (group.lines.isEmpty()) {
        PairLine(group.label, group.detail, value)
        return
    }
    Column(Modifier.fillMaxWidth().clickable(role = Role.Button,
        onClickLabel = if (open) "Hide what counted" else "Show what counted", onClick = toggle)
        .semantics { stateDescription = if (open) "Expanded" else "Collapsed" }
        .heightIn(min = 52.dp).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Column(Modifier.weight(1f)) {
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(group.label, fontWeight = FontWeight.SemiBold)
                    Text(value, style = TabularNumbers, fontWeight = FontWeight.SemiBold)
                }
                Muted(listOfNotNull(group.detail, group.percent?.let { "$it%" }).joinToString(" · "))
            }
            Icon(if (open) Icons.ChevronUp else Icons.ChevronDown, null, Modifier.size(18.dp), tint = EisenColors.MutedForeground)
        }
        group.percent?.let { ProgressTrack(it / 100f, card.tint(), animate = false) }
        if (open) for (line in group.lines) {
            Column(Modifier.fillMaxWidth().padding(start = 12.dp, top = 4.dp)) {
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(line.label, style = MaterialTheme.typography.bodyMedium)
                    Text(card.reading(line.value), style = MaterialTheme.typography.bodyMedium.merge(TabularNumbers))
                }
                Muted(line.detail)
            }
        }
    }
}

@Composable
private fun RunMilestones(card: ProgressCard, analysis: WeekAnalysis) {
    WeekSection("Distance milestones")
    val longest = analysis.longest
    if (longest == null) {
        Muted("Add a distance to a run to reach your first milestone.")
        return
    }
    PairLine("Longest run", formatDate(longest.at), card.reading(longest.value / 1000))
    val milestones = analysis.milestones()
    for (milestone in milestones) if (milestone.reached != null) PairLine(milestone.label, "First reached", milestone.reached)
    milestones.firstOrNull { it.reached == null }?.let {
        PairLine("Next · ${it.label}", null, "${card.reading((it.meters - longest.value) / 1000)} beyond your longest")
    }
}

@Composable
internal fun StreakRuns(history: StreakHistory) {
    WeekSection("Your streaks")
    Muted(history.context)
    for (run in history.shownRuns()) {
        val tags = listOfNotNull("Current".takeIf { run.current }, "Best".takeIf { run.weeks == history.best })
        PairLine(run.dates, tags.joinToString(" · "), counted(run.weeks, "week"))
    }
}
