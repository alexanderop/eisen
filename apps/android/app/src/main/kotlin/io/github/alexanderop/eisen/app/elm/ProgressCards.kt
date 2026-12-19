package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.core.*
import io.github.alexanderop.eisen.feature.food.*
import io.github.alexanderop.eisen.feature.progress.weekStreak
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class CardGroup(val label: String, val period: String) {
    LIFTS("Strength", "sessions"), VOLUME("Training volume", "weeks"),
    ACTIVITY("Activity", "weeks"), WEIGHT("Body", "readings"), FOOD("Nutrition", "days")
}

private val shortDay = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)

/** A missing diary day is a gap, never evidence that the lifter ate nothing. */
data class CardPoint(val date: LocalDate, val value: Double?) {
    val label: String get() = date.format(shortDay)
}

data class ProgressCard(
    val key: String, val title: String, val group: CardGroup, val unit: String,
    val description: String, val points: List<CardPoint>, val goal: Int? = null,
) {
    val latest get() = points.lastOrNull()?.value
    val weekly get() = group == CardGroup.ACTIVITY || group == CardGroup.VOLUME
    val bars get() = weekly || group == CardGroup.FOOD
    fun number(value: Double): String = if (value >= 1000 && value % 1.0 == 0.0)
        String.format(Locale.US, "%,d", value.toLong()) else formatNumber(value)

    fun reading(value: Double?): String = if (value == null) "No entry" else when (unit) {
        "weeks", "sessions", "reps" -> counted(value.toInt(), unit.dropLast(1))
        else -> "${number(value)} $unit"
    }

    fun change(count: Int): String? {
        val recent = points.takeLast(count)
        if (recent.size < 2 || goal != null) return null
        val delta = (latest ?: return null) - (recent.first().value ?: return null)
        return when {
            abs(delta) < .005 -> "No change"
            else -> (if (delta > 0) "+" else "−") + reading(abs(delta))
        }
    }
}

class ProgressCards(val options: List<ProgressCard>, saved: List<String>?) {
    val byKey = options.associateBy { it.key }
    private val starter = buildList {
        val lifts = options.filter { it.group == CardGroup.LIFTS && it.points.isNotEmpty() }
        (lifts.find { it.key == "lift:bench:LOAD" } ?: lifts.firstOrNull())?.let { add(it.key) }
        add("sessions")
        if (byKey["weight"]?.latest != null) add("weight")
        else if (lifts.isNotEmpty()) add("time")
    }
    val keys = saved?.filter { it in byKey } ?: starter
    val pinned = keys.mapNotNull(byKey::get)
    fun toggle(key: String) = Msg.Home.SetCards(if (key in keys) keys - key else keys + key)
}

private const val CARD_HISTORY = 12

/** Include older lifts even on a rest week. Never mix holding time, added weight and repetitions. */
private fun liftCards(model: Model): List<ProgressCard> {
    val unit = model.settings.unit
    val catalogue = exercises(model)
    val byName = catalogue.groupBy { it.name.trim().lowercase() }
    val byId = catalogue.associateBy { it.id }
    val readings = linkedMapOf<String, MutableList<Pair<Long, LiftReading>>>()
    fun add(time: Long, reading: LiftReading) {
        readings.getOrPut(reading.key) { mutableListOf() }.add(time to reading)
    }
    for (workout in model.state.history) {
        if (workout.startedAt > model.now) continue
        for (log in workout.exercises) {
            if (log.sets.any { it != null }) add(workout.startedAt, liftReading(log, workout.unit, unit))
        }
    }
    for (session in model.state.activitySessions) {
        if (session.loggedAt > model.now) continue
        val sets = session.routine.blocks.flatMap { it.metrics.sets }
        for ((key, group) in sets.groupBy { it.exercise.trim().lowercase() }) {
            val match = byName[key]?.singleOrNull()?.takeUnless { it.timed }
            add(session.loggedAt, manualReading(key, group, match, unit))
        }
    }
    fun card(key: String, title: String, measure: Measure, points: List<CardPoint>): ProgressCard {
        val (label, description) = when (measure) {
            Measure.REPS -> "reps" to "Total reps per session"
            Measure.HOLD -> "s" to "Longest hold per session"
            else -> unit.label to "Weight lifted across all logged sets per session"
        }
        return ProgressCard(key, title, CardGroup.LIFTS, label, description, points)
    }
    val logged = readings.values.map { series ->
        val recent = series.sortedBy { it.first }.takeLast(CARD_HISTORY)
        val latest = recent.last().second
        card(latest.key, latest.name, latest.measure, recent.map { (at, reading) ->
            CardPoint(LocalDate.ofEpochDay(model.epochDay(at)), reading.value)
        })
    }.sortedByDescending { it.points.last().date }
    val routines = model.state.routines.flatMap { it.slots }.map { it.exerciseId }.toSet()
    val pinned = model.state.todayCards.orEmpty().toSet()
    val unlogged = (routines + byId.keys).mapNotNull { id ->
        val exercise = byId[id] ?: return@mapNotNull null
        val key = liftKey(id, exercise.equipment, exercise.timed)
        if (key in readings || (id !in routines && key !in pinned)) return@mapNotNull null
        card(key, exercise.name, liftMeasure(exercise.equipment, exercise.timed), emptyList())
    }
    return logged + unlogged
}

fun progressCards(model: Model): ProgressCards {
    val state = model.state
    val unit = model.settings.unit
    val today = LocalDate.ofEpochDay(planningToday(model))
    // Read the log once for all twelve weeks. The final bucket ends today, even mid-week.
    val start = LocalDate.ofEpochDay(firstOfWeek(model)).minusWeeks(CARD_HISTORY - 1L)
    val days = recap(model, RecapRange(RecapPeriod.WEEK, start, today)).days
    val weeks = days.chunked(7)
    fun weekly(value: (List<RecapDay>) -> Double) = weeks.map { CardPoint(it.first().date, value(it)) }
    val recent = days.takeLast(CARD_HISTORY)

    // Start with the unbroken run immediately before the chart. Only a *finished* empty week breaks it.
    val before = start.atStartOfDay(model.zone).toInstant().toEpochMilli()
    val prior = trainingTimes(state).filter { it < before }
    val lastMonday = start.minusWeeks(1).atStartOfDay(model.zone).toInstant().toEpochMilli()
    var streak = if (prior.any { it >= lastMonday }) weekStreak(prior, before - 1, model.zone) else 0
    val streaks = weekly { week ->
        if (week.any { it.sessions > 0 }) streak++ else if (week.last().date < today) streak = 0
        streak.toDouble()
    }
    val cards = liftCards(model) + listOf(
        ProgressCard("volume", "Volume lifted", CardGroup.VOLUME, unit.label, "Weight × reps each week",
            weekly { it.sumOf(RecapDay::volume).roundToLong().toDouble() }),
        ProgressCard("sessions", "Weekly goal", CardGroup.ACTIVITY, "sessions", "Sessions completed each week",
            weekly { it.sumOf(RecapDay::sessions).toDouble() }, state.weeklyGoals.workouts),
        ProgressCard("time", "Training time", CardGroup.ACTIVITY, "min", "Total training time each week",
            weekly { round1(it.sumOf(RecapDay::seconds) / 60.0) }),
        ProgressCard("streak", "Week streak", CardGroup.ACTIVITY, "weeks", "Consecutive weeks with a session",
            streaks),
        ProgressCard("running", "Running", CardGroup.ACTIVITY, "km", "Logged running distance each week",
            weekly { it.sumOf(RecapDay::runningMeters) / 1000.0 }),
        ProgressCard("weight", "Body weight", CardGroup.WEIGHT, unit.label, "Scale readings",
            state.weights.filter { it.day <= today.toString() }.takeLast(CARD_HISTORY).map {
                CardPoint(LocalDate.parse(it.day), bodyValue(bodyIn(it.kg, unit)))
            }),
        ProgressCard("protein", "Protein", CardGroup.FOOD, "g", "Daily protein intake",
            recent.map { CardPoint(it.date, it.protein?.roundToInt()?.toDouble()) }, dailyProteinGrams(state)),
        ProgressCard("energy", "Calories", CardGroup.FOOD, "kcal", "Daily energy intake",
            recent.map { CardPoint(it.date, it.kcal?.toDouble()) }, state.foodGoal.kcal?.takeIf { it > 0 }),
    )
    return ProgressCards(cards, state.todayCards)
}
