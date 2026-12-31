package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.core.*
import io.github.alexanderop.eisen.feature.food.*
import io.github.alexanderop.eisen.feature.timer.*
import io.github.alexanderop.eisen.feature.workout.*
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

/** A chart point belongs to its original session. Multiple blocks in one visit never add extra visits. */
data class ResultPoint(
    val time: Long, val day: Long, val value: Double, val detail: String,
    val missed: Boolean = false, val mixed: Boolean = false, val scale: Double? = null,
    val session: String? = null,
)

enum class Measure { LOAD, REPS, HOLD, TIME, ROUNDS, WEIGHT }

data class ResultLine(
    val key: String, val name: String, val sport: String, val measure: Measure,
    val points: List<ResultPoint>, val unit: WeightUnit, val image: String? = null,
    val exercise: String? = null, val lowerIsBetter: Boolean = false,
) {
    val latest get() = points.last()
    fun format(value: Double): String = when (measure) {
        Measure.TIME, Measure.HOLD -> holdText(value.roundToInt())
        Measure.ROUNDS -> counted(value.roundToInt(), "round")
        Measure.REPS -> counted(value.roundToInt(), "rep")
        else -> "${formatNumber(value)} ${unit.label}"
    }

    /** Compare the most recent result to the prior calendar week only. Don't infer a result from a gap. */
    private fun priorWeek(first: Long) = points.lastOrNull { it.day in first - 7 until first && !it.missed }

    fun increased(first: Long): Boolean {
        val prior = priorWeek(first) ?: return false
        return !latest.missed && !latest.mixed && latest.value - prior.value >= .001
    }

    fun change(first: Long): String {
        if (latest.missed) return if (measure == Measure.TIME || measure == Measure.ROUNDS) "Incomplete" else "Missed target"
        if (latest.mixed) return "Mixed loads"
        val prior = priorWeek(first)
            ?: return if (points.size == 1) "First result" else "No comparison"
        val difference = latest.value - prior.value
        if (abs(difference) < .001) return "Unchanged"
        if (lowerIsBetter) return format(abs(difference)) + if (difference < 0) " faster" else " slower"
        return (if (difference > 0) "+" else "−") + format(abs(difference))
    }
}

data class ProgressVisit(
    val id: String, val time: Long, val day: Long, val title: String, val sports: List<String>,
    val duration: String, val details: List<String>,
)

data class NextLift(val line: ResultLine, val action: String, val reason: String, val misses: Int, val warning: String?)

class ProgressWeek(
    val report: Recap, val plans: List<PlanDay>, val visits: List<ProgressVisit>,
    val records: List<PersonalBest>, val lines: List<ResultLine>, val nextLift: NextLift?, val proteinGoal: Int?,
) {
    val first = report.range.start.toEpochDay()
    val lifts = lines.filter { it.sport == "Strength" && it.measure in listOf(Measure.LOAD, Measure.REPS, Measure.HOLD) }
    val weight = lines.firstOrNull { it.measure == Measure.WEIGHT }
    val activities = lines.filter { it.measure == Measure.TIME || it.measure == Measure.ROUNDS }
    val highlights = listOfNotNull(
        lifts.firstOrNull { !it.latest.missed && it.measure == Measure.LOAD } ?: lifts.firstOrNull(),
        activities.firstOrNull { it.lowerIsBetter } ?: activities.firstOrNull(), weight,
    )
    val scheduled = plans.flatMap { it.visits }.filterNot { it.occurrence.entry.skipped }
    val matched = scheduled.count { it.done }
    val extra = (report.sessions - matched).coerceAtLeast(0)
    val proteinDays = proteinGoal?.let { goal -> report.days.count { proteinMet(it.protein ?: 0.0, goal) } }
}

private fun nextLift(model: Model, lines: List<ResultLine>): NextLift? {
    val unit = model.settings.unit
    val candidates = lines.mapNotNull { line ->
        val id = line.exercise ?: return@mapNotNull null
        val last = lastLogged(model.state.history, id) ?: return@mapNotNull null
        val progress = model.state.planFor(last.workout.routineId, id)
        val log = last.log
        if (log.targetReps == null || log.equipment == Equipment.BODYWEIGHT || last.workout.startedAt > model.now) return@mapNotNull null
        val misses = progress.fails
        if (last.workout.startedAt != line.latest.time) return@mapNotNull null
        val old = convert(log.weight, last.workout.unit, unit)
        val same = abs(progress.weight - old) < .01
        val action = when {
            same -> "Repeat"
            progress.weight > old && outcome(log) == Outcome.SUCCESS -> "Next"
            else -> "Working weight"
        }
        val reason = when {
            same && outcome(log) == Outcome.SUCCESS && log.completedLoad() < log.weight -> "A set was lighter than planned."
            misses > 1 -> "$misses missed targets in a row."
            misses == 1 -> "One missed target."
            progress.weight < old && outcome(log) == Outcome.FAIL -> "Your working weight was reduced after missed reps."
            outcome(log) == Outcome.SUCCESS -> "All sets complete."
            else -> "Check your last sets."
        }
        val warning = if (misses == progress.rules.resetAfter - 1) {
            val to = deloadWeight(progress.weight, log.equipment, unit, model.settings.bar, progress.rules.reduction)
            "One more miss offers a reset to ${formatWeight(to, unit)}."
                .takeIf { to < progress.weight }
        } else null
        NextLift(line, "$action ${line.format(progress.weight)}", reason, misses, warning)
    }
    return candidates.maxByOrNull { it.misses }
}

/** A card and the weekly report must compare the same sets, including manual strength blocks. */
internal data class LiftReading(val key: String, val name: String, val measure: Measure, val value: Double)

internal fun liftMeasure(equipment: Equipment, timed: Boolean) = when {
    equipment != Equipment.BODYWEIGHT -> Measure.LOAD
    timed -> Measure.HOLD
    else -> Measure.REPS
}

internal fun liftKey(id: String, equipment: Equipment, timed: Boolean) = "lift:$id:${liftMeasure(equipment, timed)}"

internal fun liftReading(log: ExerciseLog, from: WeightUnit, unit: WeightUnit): LiftReading {
    val measure = liftMeasure(log.equipment, log.timed)
    val value = when (measure) {
        Measure.LOAD -> liftIn(convert(log.completedLoad(), from, WeightUnit.KG), unit)
        Measure.HOLD -> longestHold(log).toDouble()
        else -> totalReps(log).toDouble()
    }
    return LiftReading("lift:${log.id}:$measure", log.name, measure, value)
}

internal fun manualReading(key: String, group: List<StrengthSet>, match: Exercise?, unit: WeightUnit): LiftReading {
    val loaded = group.any { it.grams > 0 } && match?.equipment != Equipment.BODYWEIGHT
    val measure = if (loaded) Measure.LOAD else Measure.REPS
    val value = if (loaded) liftIn(group.minOf { it.grams } / 1000.0, unit) else group.sumOf { it.reps }.toDouble()
    val series = match?.let { "lift:${it.id}" } ?: "manual:$key"
    return LiftReading("$series:$measure", match?.name ?: group.first().exercise, measure, value)
}

fun progressWeek(model: Model, report: Recap): ProgressWeek {
    val first = report.range.start.toEpochDay()
    val end = report.range.end.toEpochDay()
    val cutoff = minOf(model.now, report.range.end.plusDays(1).atStartOfDay(model.zone).toInstant().toEpochMilli() - 1)
    val unit = model.settings.unit
    val visits = mutableListOf<ProgressVisit>()
    val lines = linkedMapOf<String, ResultLine>()
    val points = mutableMapOf<String, MutableList<ResultPoint>>()
    fun add(key: String, name: String, sport: String, measure: Measure, p: ResultPoint,
            image: String? = null, exercise: String? = null, faster: Boolean = false) {
        val list = points.getOrPut(key) { mutableListOf() }
        lines.getOrPut(key) { ResultLine(key, name, sport, measure, list, unit, image, exercise, faster) }
        list.add(p)
    }
    val catalogue = exercises(model).groupBy { it.name.trim().lowercase() }
    for (workout in model.state.history) {
        if (workout.startedAt > cutoff) continue
        val at = workout.startedAt
        val day = model.epochDay(at)
        val id = "w:" + workout.id
        val details = mutableListOf<String>()
        for (log in workout.exercises) {
            if (log.sets.none { it != null }) continue
            val exercise = findExercise(model, log.id)
            val loads = log.sets.indices.filter { log.sets[it] != null }.map { log.weightAt(it) }
            val mixed = loads.distinct().size > 1
            val (key, name, measure, value) = liftReading(log, workout.unit, unit)
            val sets = log.loadRuns().filter { part -> part.sets.any { it != null } }.joinToString(" · ") { part ->
                loadText(part, workout.unit) + " × " + part.sets.joinToString(" ") { it?.let { count -> setText(count, part.timed) } ?: "–" }
            }
            val detail = listOfNotNull(sets, rirLine(log), if (mixed) "Top set ${formatWeight(loads.max(), workout.unit)}" else null).joinToString(" · ")
            details.add("${log.name} · $detail")
            add(key, name, "Strength", measure,
                ResultPoint(at, day, value, detail, outcome(log) == Outcome.FAIL, mixed, session = id), exercise?.image, log.id)
        }
        if (day >= first) visits.add(ProgressVisit(id, at, day, workout.name, listOf("Strength"),
            durationMinutes(workout)?.let { "$it min" }.orEmpty(), details))
    }
    for (session in model.state.activitySessions) {
        val at = session.loggedAt
        if (at > cutoff) continue
        val day = model.epochDay(at)
        val id = "a:" + session.id
        val blocks = session.routine.blocks
        if (day >= first) visits.add(ProgressVisit(id, at, day, session.routine.name,
            blocks.map { it.sport }.distinct(), activityDuration(blocks.sumOf { it.durationSeconds }),
            blocks.flatMap { block ->
                listOf("${block.sport} · ${activityDuration(block.durationSeconds)}", block.metricSummary(), block.metrics.notes)
                    .filter(String::isNotBlank) + block.metrics.sets.map { it.summary(unit) }
            }))
        val sets = blocks.flatMap { it.metrics.sets }
        for ((key, group) in sets.groupBy { it.exercise.trim().lowercase() }) {
            val match = catalogue[key]?.singleOrNull()?.takeUnless { it.timed }
            val (series, name, measure, value) = manualReading(key, group, match, unit)
            val info = group.joinToString(" · ") { it.summary(unit) }
            val top = if (measure == Measure.LOAD) " · Top set ${formatWeight(liftIn(group.maxOf { it.grams } / 1000.0, unit), unit)}" else ""
            add(series, name, "Strength", measure,
                ResultPoint(at, day, value, "Activity sets · $info$top", mixed = group.map { it.grams }.distinct().size > 1, session = id),
                match?.image, match?.id)
        }
        // Combine repeated blocks of the same sport within this visit. Compare only like distances or round formats.
        for ((sport, group) in blocks.groupBy { it.sport.lowercase() }) {
            if (sport == "strength" && group.any { it.metrics.sets.isNotEmpty() }) continue
            val label = group.first().sport
            val seconds = group.sumOf { it.durationSeconds }
            val distance = group.sumOf { it.metrics.distanceMeters?.toLong() ?: 0L }
            val rounds = group.sumOf { it.metrics.rounds ?: 0 }
            val info = group.joinToString(" · ") { listOf(activityDuration(it.durationSeconds), it.metricSummary()).filter(String::isNotBlank).joinToString(" · ") }
            val result = ResultPoint(at, day, seconds.toDouble(), info, session = id)
            when {
                distance > 0 && group.all { it.metrics.distanceMeters != null } -> {
                    val length = if (distance % 1000 == 0L) "${distance / 1000} km" else "$distance m"
                    add("distance:$sport:$distance", "$length $label", label, Measure.TIME, result, faster = true)
                }
                rounds > 0 && group.size == 1 -> {
                    val config = group.first().tabata
                    val format = config?.let { "${it.work}/${it.rest}/${it.intervals}" } ?: "logged"
                    add("rounds:$sport:$format", label, label, Measure.ROUNDS, result.copy(value = rounds.toDouble()))
                }
                else -> add("time:$sport", label, label, Measure.TIME, result)
            }
        }
    }
    for (session in model.state.timerSessions) {
        val at = session.startedAt
        if (at > cutoff) continue
        val day = model.epochDay(at)
        val id = "t:" + session.id
        val sport = session.activity?.label ?: "Intervals"
        val info = sessionLine(session)
        if (day >= first) visits.add(ProgressVisit(id, at, day, session.name, listOf(sport), holdText(session.seconds), listOf(info)))
        val wod = session.wodId
        val mode = session.config.mode
        val completed = timerOutcome(session) == TimerOutcome.COMPLETED
        val byRounds = wod != null && mode == TimerMode.AMRAP
        val faster = wod != null && mode == TimerMode.FOR_TIME
        val value = if (byRounds) session.rounds else session.seconds
        val key = wod?.let { "wod:$it:$mode" } ?: "timer:$sport:${session.config.copy(warmup = 0, cooldown = 0)}"
        add(key, session.name, sport, if (byRounds) Measure.ROUNDS else Measure.TIME,
            ResultPoint(at, day, value.toDouble(), info, !completed, session = id), faster = faster)
    }
    for (p in trendOf(model.state.weights, report.range.end.toString())) {
        val kg = p.weight ?: continue
        val date = LocalDate.parse(p.day)
        val at = date.atStartOfDay(model.zone).toInstant().toEpochMilli()
        add("body", "Weight trend", "Weight", Measure.WEIGHT, ResultPoint(at, date.toEpochDay(),
            round1(bodyIn(p.trend, unit)), "Scale reading · ${bodyText(kg, unit)}", scale = round1(bodyIn(kg, unit))))
    }
    val available = lines.values.map { line ->
        val title = if (line.measure == Measure.WEIGHT && line.points.size == 1) "Scale reading" else line.name
        line.copy(name = title, points = line.points.sortedBy { it.time })
    }
        .filter { it.latest.day in first..end }.sortedByDescending { it.latest.time }
    return ProgressWeek(report, plannedWeek(model, first), visits.sortedByDescending { it.time }, personalBests(model, report.range), available,
        if (first == firstOfWeek(model)) nextLift(model, available) else null, dailyProteinGrams(model.state))
}
