package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.core.*
import io.github.alexanderop.eisen.feature.food.round1
import io.github.alexanderop.eisen.feature.workout.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private fun LocalDate.text(pattern: String) = format(DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH))
private fun LocalDate.monday() = minusDays(dayOfWeek.value - 1L)

enum class WeekSplit(val label: String) {
    MUSCLE("Muscles"), EXERCISE("Exercises"), SPORT("Sports"), DAY("Days"), SESSION("Sessions"), RUN("Runs")
}

/** [empty] and [prompt] say what unlocks the card before its first log, in full and on a tile. */
enum class WeekMetric(val splits: List<WeekSplit>, val empty: String, val prompt: String) {
    VOLUME(listOf(WeekSplit.EXERCISE, WeekSplit.SESSION), "Log a set in a workout to see the weight you lift each week.", "Log a set"),
    SETS(listOf(WeekSplit.MUSCLE, WeekSplit.EXERCISE, WeekSplit.SESSION), "Log a set in a workout to see your sets each week.", "Log a set"),
    TIME(listOf(WeekSplit.SPORT, WeekSplit.DAY, WeekSplit.SESSION), "Finish a workout, timer or activity to see your training time.", "Finish a workout"),
    RUNNING(listOf(WeekSplit.RUN), "Log a running activity with its distance to see your weekly total.", "Log a run"),
    SESSIONS(listOf(WeekSplit.SESSION), "Finish a workout, timer or activity to start your week.", "Finish a workout"),
}

/** What one exercise, sport or run added to a session. [value] is exact: kg or lb, sets, seconds, meters or sessions. */
class WeekEntry(
    val session: String, val at: Long, val date: LocalDate, val title: String,
    val name: String, val group: String, val value: Double, detail: () -> String,
) {
    val detail: String by lazy(detail)
}

/** The same weekdays one week earlier, both ends included. */
data class WeekComparison(val value: Double, val baseline: Double, val start: LocalDate, val end: LocalDate, val label: String) {
    val delta get() = value - baseline
}

/** [value] is null before the first log of the metric. A week without training after that is a recorded zero. */
data class WeekReading(
    val start: LocalDate, val end: LocalDate, val current: Boolean, val value: Double?,
    val comparison: WeekComparison?, val missing: String?,
) {
    val label get() = if (current) "This week so far" else "Week of ${start.text("MMM d")}"
}

data class WeekLine(val label: String, val detail: String, val value: Double)
data class WeekGroup(val key: String, val label: String, val detail: String, val value: Double, val percent: Int?, val lines: List<WeekLine>)
data class WeekDriver(val label: String, val before: Double, val now: Double) {
    val delta get() = now - before
}
data class RunMilestone(val label: String, val meters: Int, val reached: String?)

private val RUN_MILESTONES = listOf("5 km" to 5_000, "10 km" to 10_000, "Half marathon" to 21_097, "Marathon" to 42_195)

/** One source for the headline, chart, comparison and breakdown of a weekly card, so they cannot disagree. */
class WeekAnalysis internal constructor(
    val metric: WeekMetric, private val entries: List<WeekEntry>, private val today: LocalDate, count: Int,
    private val records: (WeekReading) -> List<PersonalBest> = { emptyList() },
) {
    private val byWeek = entries.groupBy { it.date.monday() }
    private val first = entries.minOfOrNull { it.date }
    val logged get() = first != null
    // A first log midweek gives no information about the preceding days.
    private val firstFullWeek = first?.let { it.plusDays(6).monday() }
    val comparisonStart = firstFullWeek?.plusWeeks(1)?.text("MMM d")

    private fun missingDistance(start: LocalDate, end: LocalDate) =
        metric == WeekMetric.RUNNING && between(start, end).any { it.value == 0.0 }

    fun fullWeekValues(points: List<CardPoint>): List<Double> {
        val start = firstFullWeek ?: return emptyList()
        return points.filter { it.date >= start && it.date < today.monday() && !missingDistance(it.date, it.date.plusDays(6)) }.mapNotNull { it.value }
    }
    val weeks = (count - 1 downTo 0).map { reading(today.monday().minusWeeks(it.toLong())) }
    val current = weeks.last()

    private fun shown(value: Double) = when (metric) {
        WeekMetric.VOLUME -> value.roundToLong().toDouble()
        WeekMetric.TIME -> round1(value / 60)
        WeekMetric.RUNNING -> value / 1000
        else -> value
    }

    private fun between(start: LocalDate, end: LocalDate) = byWeek[start.monday()].orEmpty().filter { it.date in start..end }
    private fun total(items: List<WeekEntry>) = shown(items.sumOf { it.value })

    fun reading(day: LocalDate): WeekReading {
        val start = day.monday()
        val end = minOf(start.plusDays(6), today)
        val current = today <= start.plusDays(6)
        val value = when {
            first != null && end >= first -> total(between(start, end))
            // The goal counts from zero on the first day. Other metrics have no history yet.
            metric == WeekMetric.SESSIONS && current -> 0.0
            else -> null
        }
        val from = start.minusDays(7)
        val to = end.minusDays(7)
        val incomplete = missingDistance(start, end) || missingDistance(from, to)
        val comparison = if (incomplete || value == null || firstFullWeek == null || from < firstFullWeek) null else {
            val label = when {
                !current -> "the week of ${from.text("MMM d")}"
                end == start -> "last Monday"
                end.dayOfWeek == DayOfWeek.SUNDAY -> "last week"
                else -> "Mon–${end.text("EEE")} last week"
            }
            WeekComparison(value, total(between(from, to)), from, to, label)
        }
        val missing = when {
            comparison != null -> null
            first == null -> metric.empty
            value == null -> "Before your first log on ${first.text("MMM d")}."
            incomplete -> "A run is missing its distance. Only logged distances count."
            current -> "Comparison starts $comparisonStart, after a full week of history."
            else -> "No full week of history to compare yet."
        }
        return WeekReading(start, end, current, value, comparison, missing)
    }

    /** What the week is made of. Days and sessions run newest first, everything else largest first. */
    fun groups(week: WeekReading, split: WeekSplit): List<WeekGroup> {
        val items = between(week.start, week.end).withIndex()
        val grouped = items.groupBy { (i, it) ->
            when (split) {
                WeekSplit.MUSCLE -> it.group
                WeekSplit.EXERCISE, WeekSplit.SPORT -> it.name.trim().lowercase()
                WeekSplit.DAY -> it.date.toString()
                WeekSplit.SESSION -> it.session
                WeekSplit.RUN -> "${it.session}:$i"
            }
        }.mapValues { (_, group) -> group.map { it.value } }
        // Largest remainders, as in Training mix, so the shares add up to 100%.
        val mix = CardMix(7, grouped.map { (key, group) -> Slice(key, group.sumOf { it.value }) })
        val shares = mix.parts.map { it.label }.zip(mix.percentagesFor(mix.parts)).toMap()
        val rows = grouped.map { (key, group) ->
            val one = group.first()
            val day = one.date.text("EEE, MMM d")
            val single = split == WeekSplit.RUN || metric == WeekMetric.SESSIONS
            val visits = group.distinctBy { it.session }.size
            WeekGroup(key,
                label = when (split) {
                    WeekSplit.MUSCLE -> one.group
                    WeekSplit.EXERCISE, WeekSplit.SPORT -> one.name
                    WeekSplit.DAY -> day
                    else -> one.title
                },
                detail = when {
                    single -> "$day · ${one.detail}"
                    split == WeekSplit.SESSION -> day
                    else -> counted(visits, "session")
                },
                value = total(group), percent = shares[key].takeUnless { single }, lines = when {
                    single -> emptyList()
                    split == WeekSplit.MUSCLE -> group.groupBy { it.name.trim().lowercase() }.values.map { lift ->
                        WeekLine(lift.first().name, lift.map { "${it.date.text("EEE, MMM d")} · ${it.title}" }.distinct().joinToString("\n"), total(lift))
                    }.sortedByDescending { it.value }
                    else -> group.map {
                        WeekLine(when (split) {
                            WeekSplit.SESSION -> it.name
                            WeekSplit.DAY -> "${it.title} · ${it.name}"
                            else -> "${it.date.text("EEE, MMM d")} · ${it.title}"
                        }, it.detail, total(listOf(it)))
                    }
                }) to group.maxOf { it.at }
        }
        val newest = split == WeekSplit.DAY || split == WeekSplit.SESSION || split == WeekSplit.RUN
        return (if (newest) rows.sortedByDescending { it.second } else rows.sortedByDescending { it.first.value }).map { it.first }
    }

    /** The largest movers between the two compared periods. Never reads the rest of the earlier week. */
    fun drivers(week: WeekReading): List<WeekDriver> {
        val then = week.comparison ?: return emptyList()
        val split = metric.splits.first()
        if (split == WeekSplit.RUN || split == WeekSplit.SESSION) return emptyList()
        fun totals(items: List<WeekEntry>) =
            items.groupBy { if (split == WeekSplit.MUSCLE) it.group.lowercase() else it.name.trim().lowercase() }
        val now = totals(between(week.start, week.end))
        val before = totals(between(then.start, then.end))
        return (now.keys + before.keys).map { key ->
            val one = (now[key] ?: before[key]).orEmpty().first()
            WeekDriver(if (split == WeekSplit.MUSCLE) one.group else one.name, total(before[key].orEmpty()), total(now[key].orEmpty()))
        }.filter { abs(it.delta) >= .005 }.sortedByDescending { abs(it.delta) }
    }

    fun leader(week: WeekReading): WeekGroup? {
        val groups = groups(week, metric.splits.first()).filter { it.value > 0 }
        return if (metric == WeekMetric.SESSIONS) null else groups.maxByOrNull { it.value }
    }

    /** The highest week on record. Null until there are two weeks to choose from. */
    val best: WeekReading? = if (byWeek.size < 2) null else
        byWeek.maxByOrNull { (_, items) -> total(items) }?.key?.let(::reading)?.takeIf { (it.value ?: 0.0) > 0 }

    fun records(week: WeekReading): List<PersonalBest> = records.invoke(week)

    val longest: WeekEntry? get() = entries.filter { it.value > 0 }.maxByOrNull { it.value }

    /** Single runs only: two short runs in one session never add up to a milestone. */
    fun milestones(): List<RunMilestone> = RUN_MILESTONES.map { (label, meters) ->
        RunMilestone(label, meters, entries.filter { it.value >= meters }.minByOrNull { it.at }?.date?.text("MMM d, yyyy"))
    }
}

internal fun ProgressCard.signed(delta: Double): String =
    if (abs(delta) < .005) "No change" else (if (delta > 0) "+" else "−") + reading(abs(delta))

/** "+800 kg vs Mon–Wed last week". Null without comparable history. */
internal fun ProgressCard.weekChange(week: WeekReading): String? = week.comparison?.let {
    if (abs(it.delta) < .005) "Same as ${it.label}" else "${signed(it.delta)} vs ${it.label}"
}

/** The one line that explains the full card. */
internal fun ProgressCard.weekLeader(analysis: WeekAnalysis, week: WeekReading): String? {
    val top = analysis.leader(week) ?: return null
    val lead = if (analysis.metric == WeekMetric.RUNNING) "Longest run · ${reading(top.value)}"
        else "Most from ${top.label} · ${reading(top.value)}"
    val records = analysis.records(week).size
    return if (records == 0) lead else "$lead · ${counted(records, "lift record")}"
}

/** "90 kg × 5, 5, 4", one part per load, in the order they were done. */
internal fun LiftSession.setsText(): String {
    val runs = mutableListOf<Pair<Double?, MutableList<LiftSet>>>()
    for (set in sets) if (runs.lastOrNull()?.first == set.load && runs.isNotEmpty()) runs.last().second.add(set)
        else runs.add(set.load to mutableListOf(set))
    return runs.joinToString(" · ") { (load, sets) ->
        "${loadText(load)} × " + sets.joinToString(", ") { if (it.timed) holdText(it.count) else it.count.toString() }
    }
}

/** Every session once, with the same rules as the weekly recap. */
internal fun weekAnalyses(model: Model, count: Int): Map<WeekMetric, WeekAnalysis> {
    val unit = model.settings.unit
    val entries = WeekMetric.entries.associateWith { mutableListOf<WeekEntry>() }
    val catalogue = exercises(model)
    val byId = catalogue.associateBy { it.id }
    val byName = catalogue.groupBy { it.name.trim().lowercase() }
    fun group(exercise: Exercise?) = exercise?.group?.takeIf { it in GROUPS } ?: "Other"

    class Visit(val id: String, val at: Long, val title: String) {
        val date: LocalDate = LocalDate.ofEpochDay(model.epochDay(at))
        fun add(metric: WeekMetric, name: String, value: Double, group: String = name, detail: () -> String) {
            entries.getValue(metric).add(WeekEntry(id, at, date, title, name, group, value, detail))
        }
    }
    for (workout in model.state.history) {
        if (workout.startedAt > model.now) continue
        val visit = Visit("w:${workout.id}", workout.startedAt, workout.name)
        val minutes = durationMinutes(workout)
        val duration = minutes?.let { "$it min" } ?: "No duration recorded"
        visit.add(WeekMetric.SESSIONS, "Strength", 1.0) { "Strength · $duration" }
        visit.add(WeekMetric.TIME, "Strength", (minutes ?: 0) * 60.0) { duration }
        for (log in workout.exercises) {
            val logged = log.sets.indices.filter { log.sets[it] != null }
            if (logged.isEmpty()) continue
            val exercise = byId[log.id]
            val name = exercise?.name ?: log.name
            val volume = if (log.timed) 0.0 else logged.sumOf { convert(log.weightAt(it), workout.unit, unit) * (log.sets[it] ?: 0) }
            val sets = { liftSession(log, workout.unit, unit).setsText() }
            visit.add(WeekMetric.VOLUME, name, volume, group(exercise), sets)
            visit.add(WeekMetric.SETS, name, logged.size.toDouble(), group(exercise), sets)
        }
    }
    for (session in model.state.timerSessions) {
        if (session.startedAt > model.now) continue
        val visit = Visit("t:${session.id}", session.startedAt, session.name)
        val sport = session.activity?.label ?: "Intervals"
        val duration = activityDuration(session.seconds)
        visit.add(WeekMetric.SESSIONS, sport, 1.0) { "$sport · $duration" }
        visit.add(WeekMetric.TIME, sport, session.seconds.toDouble()) { duration }
    }
    for (session in model.state.activitySessions) {
        if (session.loggedAt > model.now) continue
        val visit = Visit("a:${session.id}", session.loggedAt, session.routine.name)
        val blocks = session.routine.blocks
        val sports = blocks.map { it.sport }.distinctBy { it.lowercase() }.joinToString(", ")
        visit.add(WeekMetric.SESSIONS, sports, 1.0) { "$sports · ${activityDuration(blocks.sumOf { it.durationSeconds })}" }
        for (block in blocks) {
            val duration = activityDuration(block.durationSeconds)
            visit.add(WeekMetric.TIME, block.sport, block.durationSeconds.toDouble()) { duration }
            if (block.sport.equals("Running", ignoreCase = true)) {
                val meters = block.metrics.distanceMeters ?: 0
                visit.add(WeekMetric.RUNNING, block.sport, meters.toDouble()) {
                    if (meters == 0) "$duration · No distance logged"
                    else "$duration · ${holdText((block.durationSeconds / (meters / 1000.0)).roundToInt())} /km"
                }
            }
            for ((key, sets) in block.metrics.sets.groupBy { it.exercise.trim().lowercase() }) {
                val match = byName[key]?.singleOrNull()
                val name = match?.name ?: sets.first().exercise
                val lift = manualLiftSession(sets, match, unit)
                visit.add(WeekMetric.VOLUME, name, lift.volume, group(match)) { lift.setsText() }
                visit.add(WeekMetric.SETS, name, sets.size.toDouble(), group(match)) { lift.setsText() }
            }
        }
    }
    val today = LocalDate.ofEpochDay(planningToday(model))
    // Timed workouts keep their records out of a card about lifting.
    val lifting = model.copy(state = model.state.copy(timerSessions = emptyList()))
    return entries.mapValues { (metric, list) ->
        WeekAnalysis(metric, list, today, count) { week ->
            if (metric == WeekMetric.VOLUME) personalBests(lifting, RecapRange(RecapPeriod.WEEK, week.start, week.end)) else emptyList()
        }
    }
}

/** Consecutive training weeks. A run that reached last week is still open until Sunday. */
data class WeekRun(val start: LocalDate, val weeks: Int, val current: Boolean, val dates: String)

/** Every streak, newest first. */
internal fun weekRuns(days: List<LocalDate>, today: LocalDate): List<WeekRun> {
    val spans = mutableListOf<Pair<LocalDate, LocalDate>>()
    for (monday in days.map { it.monday() }.toSortedSet()) {
        val last = spans.lastOrNull()
        if (last?.second?.plusWeeks(1) == monday) spans[spans.lastIndex] = last.first to monday
        else spans.add(monday to monday)
    }
    fun date(day: LocalDate) = day.text(if (day.year == today.year) "MMM d" else "MMM d, yyyy")
    return spans.asReversed().map { (start, last) ->
        val current = last >= today.monday().minusWeeks(1)
        WeekRun(start, ChronoUnit.WEEKS.between(start, last).toInt() + 1, current,
            "${date(start)} – ${if (current) "now" else date(last.plusDays(6))}")
    }
}

/** Where the current run stands against the best one, and what keeps it alive. */
internal val StreakHistory.context: String get() {
    if (best == 0) return "Train once this week to start a streak."
    val now = runs.firstOrNull { it.current }?.weeks ?: 0
    val standing = if (now == best) "matched by your current streak" else "${counted(best - now, "week")} to match it"
    val open = now > 0 && sessions.lastOrNull().orEmpty().all { it == 0 }
    return "Personal best · ${counted(best, "week")} · $standing." + if (open) " Train by Sunday to keep your streak." else ""
}

/** The newest streaks plus the best one, however old it is. */
internal fun StreakHistory.shownRuns(limit: Int = 6): List<WeekRun> {
    val recent = runs.take(limit)
    val top = runs.firstOrNull { it.weeks == best }
    return if (top == null || top in recent) recent else recent + top
}
