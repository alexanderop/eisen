package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.core.convert
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.formatNumber
import io.github.alexanderop.eisen.feature.food.bodyText
import io.github.alexanderop.eisen.feature.food.changeText
import io.github.alexanderop.eisen.feature.food.gramsText
import io.github.alexanderop.eisen.feature.food.kcalText
import io.github.alexanderop.eisen.feature.food.roundKcal
import io.github.alexanderop.eisen.feature.food.totalsOf
import io.github.alexanderop.eisen.feature.share.sharedStats
import io.github.alexanderop.eisen.feature.share.toShared
import io.github.alexanderop.eisen.feature.workout.durationMinutes
import io.github.alexanderop.eisen.feature.workout.durationSeconds
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToLong

enum class RecapPeriod(val label: String) { WEEK("Week"), MONTH("Month"), YEAR("Year") }

private fun LocalDate.label(pattern: String) = format(DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH))

data class RecapRange(val period: RecapPeriod, val start: LocalDate, val end: LocalDate) {
    val dates = start.label(if (start.year == end.year) "MMM d" else "MMM d, yyyy") + " – " + end.label("MMM d, yyyy")
    val title = when (period) {
        RecapPeriod.WEEK -> dates
        RecapPeriod.MONTH -> start.label("MMMM yyyy")
        RecapPeriod.YEAR -> start.year.toString()
    }
    val fileStem = "eisen-${period.label.lowercase()}-$start"
}

fun recapRange(today: LocalDate, period: RecapPeriod, offset: Int): RecapRange {
    val back = offset.coerceAtMost(0).toLong()
    val start = when (period) {
        RecapPeriod.WEEK -> today.minusDays(today.dayOfWeek.value - 1L).plusWeeks(back)
        RecapPeriod.MONTH -> today.withDayOfMonth(1).plusMonths(back)
        RecapPeriod.YEAR -> today.withDayOfYear(1).plusYears(back)
    }
    val last = when (period) {
        RecapPeriod.WEEK -> start.plusDays(6)
        RecapPeriod.MONTH -> start.withDayOfMonth(start.lengthOfMonth())
        RecapPeriod.YEAR -> start.withDayOfYear(start.lengthOfYear())
    }
    return RecapRange(period, start, minOf(today, last))
}

fun recapTime(seconds: Long): String = buildList {
    if (seconds >= 3600) add("${seconds / 3600}h")
    if (seconds / 60 % 60 > 0) add("${seconds / 60 % 60}m")
    if (seconds % 60 > 0 || seconds == 0L) add("${seconds % 60}s")
}.joinToString(" ")

data class RecapDay(
    val date: LocalDate,
    val kg: Double?,
    val weight: String?,
    val change: String?,
    val workouts: Int,
    val timers: Int,
    val activities: Int,
    val sports: Map<String, Long>,
    val kcal: Int?,
    val protein: Double?,
    val volume: Double = 0.0,
    val runningMeters: Long = 0,
    val sets: Int = 0,
) {
    val label = date.label("EEE, MMM d")
    val sessions = workouts + timers + activities
    val seconds = sports.values.sum()
}

data class RecapRow(val label: String, val weight: String?, val change: String?, val sessions: Int, val seconds: Long)

data class Recap(
    val range: RecapRange,
    val days: List<RecapDay>,
    val unit: WeightUnit,
    val lifting: String?,
    val distance: String?,
    val reps: Long,
    val sets: Int = 0,
    val volume: Long = 0,
) {
    val sessions = days.sumOf { it.sessions }
    val workouts = days.sumOf { it.workouts }
    val timers = days.sumOf { it.timers }
    val activities = days.sumOf { it.activities }
    val activeDays = days.count { it.sessions > 0 }
    val seconds = days.sumOf { it.seconds }
    val sports = days.flatMap { it.sports.entries }.groupBy { it.key.lowercase() }.values
        .map { entries -> entries.first().key to entries.sumOf { it.value } }.sortedByDescending { it.second }
    val measured = days.filter { it.kg != null }
    val change = measuredChange(days)
    val average = measured.mapNotNull { it.kg }.takeIf { it.isNotEmpty() }?.let { bodyText(it.average(), unit) }
    val summary = listOf(counted(workouts, "workout"), counted(timers, "timer"),
        counted(activities, "activity", "activities"), counted(activeDays, "active day"))
    val food = days.filter { it.kcal != null }.takeIf { it.isNotEmpty() }?.let {
        val kcal = roundKcal(it.mapNotNull { day -> day.kcal }.average())
        val protein = it.mapNotNull { day -> day.protein }.average()
        "${kcalText(kcal)} kcal · ${gramsText(protein)} protein / logged day (${it.size})"
    }
    val empty = activeDays == 0 && measured.isEmpty() && food == null

    private fun measuredChange(group: List<RecapDay>): String? {
        val readings = group.mapNotNull { it.kg }
        return if (readings.size < 2) null else changeText(readings.last() - readings.first(), unit)
    }

    /** Keep a year legible on a single image. The full daily log stays in the file. */
    val groups = days.groupBy { day ->
        when (range.period) {
            RecapPeriod.WEEK -> day.date
            RecapPeriod.MONTH -> day.date.minusDays(day.date.dayOfWeek.value - 1L)
            RecapPeriod.YEAR -> day.date.withDayOfMonth(1)
        }
    }.values.toList()
    val rows = groups.map { group ->
        val first = group.first()
        val label = when (range.period) {
            RecapPeriod.WEEK -> first.label
            RecapPeriod.MONTH -> first.date.label("MMM d") + if (group.size > 1) "–${group.last().date.dayOfMonth}" else ""
            RecapPeriod.YEAR -> first.date.label("MMMM")
        }
        val delta = if (range.period == RecapPeriod.WEEK) first.change else measuredChange(group)
        RecapRow(label, group.lastOrNull { it.weight != null }?.weight, delta, group.sumOf { it.sessions }, group.sumOf { it.seconds })
    }
}

/** Use the same session dates as History, and the selected diary day even for backdated entries. */
fun recap(model: Model, period: RecapPeriod, offset: Int): Recap =
    recap(model, recapRange(LocalDate.parse(today(model)), period, offset))

internal fun recap(model: Model, range: RecapRange): Recap {
    val state = model.state
    val unit = state.settings.unit
    fun date(at: Long) = Instant.ofEpochMilli(at).atZone(model.zone).toLocalDate()
    val start = range.start.atStartOfDay(model.zone).toInstant().toEpochMilli()
    val endExclusive = range.end.plusDays(1).atStartOfDay(model.zone).toInstant().toEpochMilli()
    val window = start..minOf(model.now, endExclusive - 1)
    val lifts = state.history.filter { it.startedAt in window }.groupBy { date(it.startedAt) }
    val timers = state.timerSessions.filter { it.startedAt in window }.groupBy { date(it.startedAt) }
    val sports = state.activitySessions.filter { it.loggedAt in window }.groupBy { date(it.loggedAt) }
    val diary = range.start.toString()..range.end.toString()
    val food = state.foodLog.filter { it.day in diary }.groupBy { it.day }
    val weights = state.weights.associate { it.day to it.kg }
    var sets = 0
    var reps = 0L
    var volume = 0.0
    var meters = 0L
    val days = generateSequence(range.start) { it.plusDays(1) }.takeWhile { it <= range.end }.map { day ->
        val previousSets = sets
        var dayVolume = 0.0
        var runningMeters = 0L
        val totals = linkedMapOf<String, Long>()
        fun add(sport: String, seconds: Long) {
            val name = totals.keys.firstOrNull { it.equals(sport, ignoreCase = true) } ?: sport
            totals[name] = (totals[name] ?: 0L) + seconds
        }
        val workouts = lifts[day].orEmpty()
        workouts.forEach {
            add("Strength", (durationMinutes(it) ?: 0) * 60)
            val stats = sharedStats(toShared(it))
            sets += stats.sets
            reps += stats.reps
            dayVolume += convert(stats.volume, it.unit, unit)
        }
        val runs = timers[day].orEmpty()
        runs.forEach { add(it.activity?.label ?: "Intervals", it.seconds.toLong()) }
        val activities = sports[day].orEmpty()
        activities.forEach { session ->
            session.routine.blocks.forEach { block ->
                add(block.sport, block.durationSeconds.toLong())
                meters += block.metrics.distanceMeters ?: 0
                if (block.sport.equals("Running", true)) runningMeters += block.metrics.distanceMeters ?: 0
                sets += block.metrics.sets.size
                reps += block.metrics.sets.sumOf { it.reps.toLong() }
                dayVolume += convert(block.metrics.sets.sumOf { it.grams / 1000.0 * it.reps }, WeightUnit.KG, unit)
            }
        }
        volume += dayVolume
        val kg = weights[day.toString()]
        val previous = weights[day.minusDays(1).toString()]
        val nutrition = food[day.toString()]?.let(::totalsOf)
        RecapDay(day, kg, kg?.let { bodyText(it, unit) },
            if (kg != null && previous != null) changeText(kg - previous, unit) else null,
            workouts.size, runs.size, activities.size, totals, nutrition?.kcal, nutrition?.protein, dayVolume, runningMeters, sets - previousSets)
    }.toList()
    val lifting = if (sets == 0) null else counted(sets, "set") +
        if (volume > 0) " · ${String.format(Locale.US, "%,d", volume.roundToLong())} ${unit.label} lifted" else ""
    return Recap(range, days, unit, lifting, if (meters > 0) "${formatNumber(meters / 1000.0)} km" else null, reps, sets, volume.roundToLong())
}

/** Remove private values before either renderer sees them, including changes based on earlier readings. */
fun Recap.forSharing(weight: Boolean, nutrition: Boolean): Recap {
    if (weight && nutrition) return this
    return copy(days = days.map { day ->
        day.copy(
            kg = day.kg.takeIf { weight },
            weight = day.weight.takeIf { weight },
            change = day.change.takeIf { weight },
            kcal = day.kcal.takeIf { nutrition },
            protein = day.protein.takeIf { nutrition },
        )
    })
}
