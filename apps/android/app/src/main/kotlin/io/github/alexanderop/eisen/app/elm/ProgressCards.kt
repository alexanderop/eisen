package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.app.state.TodayLayout
import io.github.alexanderop.eisen.app.state.pinnedToday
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
    TRAINING("Strength insights", ""), LIFTS("Strength", "sessions"), VOLUME("Training volume", "weeks"),
    ACTIVITY("Activity", "weeks"), WEIGHT("Body", "readings"), FOOD("Nutrition", "days")
}

private val shortDay = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)

/** A missing diary day is a gap, never evidence that the lifter ate nothing. */
data class CardPoint(
    val date: LocalDate, val value: Double?,
    val lift: LiftSession? = null,
    val sources: List<Slice> = emptyList(),
) {
    val label: String get() = date.format(shortDay)
}

data class Slice(val label: String, val value: Double)

class CardMix(
    val days: Int, entries: List<Slice>,
    val daily: List<Pair<LocalDate, List<Slice>>> = emptyList(),
) {
    val parts = entries.filter { it.value > 0 }.groupBy { it.label.trim().lowercase() }.values
        .map { group -> Slice(group.first().label, group.sumOf { it.value }) }
        .sortedByDescending { it.value }
    val total = parts.sumOf { it.value }
    val slices = if (parts.size <= 4) parts else parts.take(3) + Slice("Other", parts.drop(3).sumOf { it.value })
    // Assign leftover points to the largest remainders so the legend always adds up to 100%.
    val percentages = percentagesFor(slices)
    internal fun percentagesFor(slices: List<Slice>): List<Int> {
        val shares = slices.map { it.value / total * 100 }
        val rounded = shares.map { it.toInt() }.toMutableList()
        val order = shares.indices.sortedByDescending { shares[it] - rounded[it] }
        for (i in order.take(100 - rounded.sum())) rounded[i]++
        return rounded
    }
}

data class ProgressCard(
    val key: String, val title: String, val group: CardGroup, val unit: String,
    val description: String, val points: List<CardPoint>, val goal: Int? = null,
    val mix: CardMix? = null,
    val insight: TrainingInsight? = null,
    val streakHistory: StreakHistory? = null,
    val averages: List<Double> = emptyList(),
    val sources: NutrientSources? = null,
) {
    val family get() = if (insight?.subject == null) key else key.substringBefore(':')
    val summary get() = when {
        key == "steps" -> if (latest == null) "Log your daily total" else "${reading(latest)} today"
        else -> insight?.headline ?: (reading(latest) + mix?.let { " · ${it.days} days" }.orEmpty())
    }
    val caption get() = listOfNotNull(insight?.subject, summary).joinToString(" · ")
    val latest get() = mix?.total ?: points.lastOrNull()?.value
    val weekly get() = (group == CardGroup.ACTIVITY && key != "steps" && insight !is WorkoutDuration) || group == CardGroup.VOLUME
    val bars get() = weekly || group == CardGroup.FOOD || key == "steps"
    fun number(value: Double): String = if (value >= 1000 && value % 1.0 == 0.0)
        String.format(Locale.US, "%,d", value.toLong()) else formatNumber(value)

    fun reading(value: Double?): String = if (value == null) "No entry" else when (unit) {
        "steps" -> if (value == 1.0) "1 step" else "${number(value)} steps"
        "weeks", "sessions", "reps", "sets" -> counted(value.toInt(), unit.dropLast(1))
        else -> "${number(if (mix != null) round1(value) else value)} $unit"
    }

    fun change(count: Int) = if (count < 2 || points.size < 2) null
        else change(points[(points.size - count).coerceAtLeast(0)], points.last())

    fun change(start: CardPoint, end: CardPoint): String? {
        if (goal != null) return null
        val delta = (end.value ?: return null) - (start.value ?: return null)
        return when {
            abs(delta) < .005 -> "No change"
            else -> (if (delta > 0) "+" else "−") + reading(abs(delta))
        }
    }
}

class ProgressCards(all: List<ProgressCard>, saved: List<String>?, private val layout: TodayLayout? = null) {
    val byKey = all.associateBy { it.key }
    private val families = all.groupBy { it.family }
    fun variants(card: ProgressCard) = families.getValue(card.family)
    val options = families.values.map { it.first() }
    val keys = saved.orEmpty().filter { it in byKey }
    val pinned = keys.mapNotNull(byKey::get)
    private val counts = keys.groupingBy { it }.eachCount()
    fun copies(key: String) = counts[key] ?: 0
    fun toggle(key: String): Msg.Home {
        val remove = copies(key) > 0
        if (layout == null) return Msg.Home.SetCards(if (remove) keys.filterNot { it == key } else keys + key)
        val rows = if (remove) layout.rows.map { row -> row.filterNot { it == key } }.filter { it.isNotEmpty() }
            else layout.rows + listOf(listOf(key))
        return Msg.Home.SetLayout(layout.copy(rows = rows))
    }

    /** Detail actions refer to a single visible pin, even when two rows show the same stat. */
    fun editPin(index: Int, replacement: String?): Msg.Home {
        if (layout == null) return Msg.Home.SetCards(keys.toMutableList().apply {
            if (replacement == null) removeAt(index) else set(index, replacement)
        })
        var at = 0
        val rows = layout.rows.map { row ->
            row.mapNotNull { key -> if (key in byKey && at++ == index) replacement else key }
        }.filter { it.isNotEmpty() }
        return Msg.Home.SetLayout(layout.copy(rows = rows))
    }
}

private const val CARD_HISTORY = 12

/** Include older lifts even on a rest week. Never mix holding time, added weight and repetitions. */
private fun liftCards(model: Model): List<ProgressCard> {
    val unit = model.settings.unit
    val catalogue = exercises(model)
    val byName = catalogue.groupBy { it.name.trim().lowercase() }
    val byId = catalogue.associateBy { it.id }
    // Resolve the set breakdown only for sessions that fit in the card history.
    class Sample(val time: Long, val reading: LiftReading, val details: () -> LiftSession)
    val readings = linkedMapOf<String, MutableList<Sample>>()
    fun add(time: Long, reading: LiftReading, details: () -> LiftSession) {
        readings.getOrPut(reading.key) { mutableListOf() }.add(Sample(time, reading, details))
    }
    for (workout in model.state.history) {
        if (workout.startedAt > model.now) continue
        for (log in workout.exercises) {
            if (log.sets.any { it != null }) add(workout.startedAt, liftReading(log, workout.unit, unit)) {
                liftSession(log, workout.unit, unit)
            }
        }
    }
    for (session in model.state.activitySessions) {
        if (session.loggedAt > model.now) continue
        val sets = session.routine.blocks.flatMap { it.metrics.sets }
        for ((key, group) in sets.groupBy { it.exercise.trim().lowercase() }) {
            val match = byName[key]?.singleOrNull()?.takeUnless { it.timed }
            add(session.loggedAt, manualReading(key, group, match, unit)) {
                manualLiftSession(group, match, unit)
            }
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
        val recent = series.sortedBy { it.time }.takeLast(CARD_HISTORY)
        val latest = recent.last().reading
        card(latest.key, latest.name, latest.measure, recent.map { sample ->
            CardPoint(LocalDate.ofEpochDay(model.epochDay(sample.time)), sample.reading.value, sample.details())
        })
    }.sortedByDescending { it.points.last().date }
    val routines = model.state.routines.flatMap { it.slots }.map { it.exerciseId }.toSet()
    val pinned = model.state.pinnedToday.toSet()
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
    val training = trainingTimes(state).filter { it <= model.now }
    val prior = training.filter { it < before }
    val lastMonday = start.minusWeeks(1).atStartOfDay(model.zone).toInstant().toEpochMilli()
    var streak = if (prior.any { it >= lastMonday }) weekStreak(prior, before - 1, model.zone) else 0
    val streaks = weekly { week ->
        if (week.any { it.sessions > 0 }) streak++ else if (week.last().date < today) streak = 0
        streak.toDouble()
    }
    val trainingDays = days.takeLast(28).map { day ->
        day.date to day.sports.map { (sport, seconds) -> Slice(sport, seconds / 60.0) }
    }
    val trainingMix = CardMix(28, trainingDays.flatMap { it.second }, trainingDays)
    val diary = recent.first().date.toString()..today.toString()
    val meals = state.foodLog.filter { it.day in diary }.groupBy { it.day }
    val protein = recent.map { day ->
        CardPoint(day.date, day.protein?.roundToInt()?.toDouble(), sources =
            meals[day.date.toString()].orEmpty().map { Slice(it.name, it.protein) })
    }
    val window = SourceWindow(model, today, 7)
    val sourceCards = Nutrient.entries.map { nutrient ->
        val sources = window.sources(nutrient)
        ProgressCard(nutrient.key, nutrient.title, CardGroup.FOOD, nutrient.unit,
            "Logged ${nutrient.label.lowercase()} by food over the last 7 days", emptyList(),
            mix = sources.mix, sources = sources)
    }
    // A diary may have calories but no macro breakdown. Keep missing readings distinct from logged zeroes.
    fun macro(value: (FoodEntry) -> Double?) = recent.map { day ->
        val values = meals[day.date.toString()].orEmpty().mapNotNull(value)
        CardPoint(day.date, if (values.isEmpty()) null else round1(values.sum()))
    }
    // Include the six days preceding the visible range when averaging its first reading.
    val weights = state.weights.filter { it.day <= today.toString() }.takeLast(CARD_HISTORY + 6).map {
        CardPoint(LocalDate.parse(it.day), bodyValue(bodyIn(it.kg, unit)))
    }
    val cards = trainingCards(model, days) + liftCards(model) + listOf(
        ProgressCard("volume", "Volume lifted", CardGroup.VOLUME, unit.label, "Weight × reps each week",
            weekly { it.sumOf(RecapDay::volume).roundToLong().toDouble() }),
        ProgressCard("weekly-sets", "Weekly sets", CardGroup.VOLUME, "sets", "Completed strength sets per week, including logged activities",
            weekly { it.sumOf(RecapDay::sets).toDouble() }),
        stepCard(model),
        ProgressCard("sessions", "Weekly goal", CardGroup.ACTIVITY, "sessions", "Sessions completed each week",
            weekly { it.sumOf(RecapDay::sessions).toDouble() }, state.weeklyGoals.workouts),
        ProgressCard("time", "Training time", CardGroup.ACTIVITY, "min", "Total training time each week",
            weekly { round1(it.sumOf(RecapDay::seconds) / 60.0) }),
        ProgressCard("training-mix", "Training mix", CardGroup.ACTIVITY, "min", "Training time by sport",
            emptyList(), mix = trainingMix),
        ProgressCard("streak", "Week streak", CardGroup.ACTIVITY, "weeks", "Consecutive weeks with a session",
            streaks, streakHistory = StreakHistory(weeks.map { week -> week.map { it.sessions } },
                longestWeekRun(training.map { LocalDate.ofEpochDay(model.epochDay(it)) }))),
        ProgressCard("running", "Running", CardGroup.ACTIVITY, "km", "Logged running distance each week",
            weekly { it.sumOf(RecapDay::runningMeters) / 1000.0 }),
        ProgressCard("weight", "Body weight", CardGroup.WEIGHT, unit.label, "Scale readings",
            weights.takeLast(CARD_HISTORY), averages = rollingWeights(weights).takeLast(CARD_HISTORY)),
        ProgressCard("weight-trend", "Weight trend", CardGroup.WEIGHT, unit.label, "Smoothed body weight at each weigh-in, using the same trend as the weight diary",
            trendToday(model).filter { it.weight != null }.takeLast(CARD_HISTORY).map {
                CardPoint(LocalDate.parse(it.day), bodyValue(bodyIn(it.trend, unit)))
            }),
        ProgressCard("carbs", "Carbs", CardGroup.FOOD, "g", "Daily carbohydrates from foods with recorded carbs",
            macro(FoodEntry::carbs), state.foodGoal.carbs),
        ProgressCard("fat", "Fat", CardGroup.FOOD, "g", "Daily fat from foods with recorded fat",
            macro(FoodEntry::fat), state.foodGoal.fat),
        ProgressCard("protein", "Protein", CardGroup.FOOD, "g", "Daily protein intake",
            protein, dailyProteinGrams(state)),
        ProgressCard("top-foods", "Top 5 foods", CardGroup.FOOD, "",
            "Most frequently eaten foods by days logged in the last 28 days. Ties favor more recent days. Quick calorie entries are excluded.",
            emptyList(), insight = topFoods(state.foodLog, today)),
        ProgressCard("energy", "Calories", CardGroup.FOOD, "kcal", "Daily energy intake",
            recent.map { CardPoint(it.date, it.kcal?.toDouble()) }, goalOfDay(state, today.toString()).first?.takeIf { it > 0 }),
    )
    return ProgressCards(cards + sourceCards, state.pinnedToday, state.todayLayout)
}
