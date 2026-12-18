package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.food.Estimate
import io.github.alexanderop.eisen.feature.food.EstimateNote
import io.github.alexanderop.eisen.feature.food.MAX_BODY_KG
import io.github.alexanderop.eisen.feature.food.MIN_BODY_KG
import io.github.alexanderop.eisen.feature.food.TrendDay
import io.github.alexanderop.eisen.feature.food.GoalDirection
import io.github.alexanderop.eisen.feature.food.MAX_TARGET_DAYS
import io.github.alexanderop.eisen.feature.food.START_BODY_KG
import io.github.alexanderop.eisen.feature.food.START_TARGET_DAYS
import io.github.alexanderop.eisen.feature.food.bodyFrom
import io.github.alexanderop.eisen.feature.food.bodyIn
import io.github.alexanderop.eisen.feature.food.daysBetween
import io.github.alexanderop.eisen.feature.food.paceFor
import io.github.alexanderop.eisen.feature.food.targetProgress
import io.github.alexanderop.eisen.feature.food.bodyText
import io.github.alexanderop.eisen.feature.food.bodyEntryText
import io.github.alexanderop.eisen.feature.food.bodyValue
import io.github.alexanderop.eisen.feature.food.changeText
import io.github.alexanderop.eisen.feature.food.dayBefore
import io.github.alexanderop.eisen.feature.food.dayTitle
import io.github.alexanderop.eisen.feature.food.estimate
import io.github.alexanderop.eisen.feature.food.kcalText
import io.github.alexanderop.eisen.feature.food.maxPace
import io.github.alexanderop.eisen.feature.food.plusDays
import io.github.alexanderop.eisen.feature.food.proteinFor
import io.github.alexanderop.eisen.feature.food.round1
import io.github.alexanderop.eisen.feature.food.signedPace
import io.github.alexanderop.eisen.feature.food.targetOf
import io.github.alexanderop.eisen.feature.food.trendAt
import io.github.alexanderop.eisen.feature.food.trendChange
import io.github.alexanderop.eisen.feature.food.totalChange
import io.github.alexanderop.eisen.feature.food.trendOf
import io.github.alexanderop.eisen.feature.food.weeklyChanges
import io.github.alexanderop.eisen.feature.food.weightOf
import io.github.alexanderop.eisen.feature.food.WeightGoal
import kotlin.math.abs

/*
 * What the weight card, the weight sheet, the goal sheet and History › Progress read from the model besides its fields.
 * Pure, so a screen and a test see the same. The numbers come as texts in the unit of the settings.
 */

/** The trend from the first weight to today. */
fun trendToday(model: Model): List<TrendDay> = trendOf(model.state.weights, today(model))

/** The trend weight of today in kilograms, null before the first weight. */
fun trendNow(model: Model): Double? = trendToday(model).lastOrNull()?.trend

/** What the lifter burns, from the food and the weights up to yesterday: today is still being eaten. */
fun burnNow(model: Model): Estimate = estimate(model.state.foodLog, model.state.weights, dayBefore(today(model)))

/** Which way the trend went over the last week. */
enum class Direction { DOWN, STEADY, UP }

/** A change of the trend under this, in kilograms a week, reads as steady. */
const val STEADY_KG = 0.05

/**
 * The weight card of the Food tab: [trend] as "82.4 kg", how much it moved over the last seven days ([change] "0.3 kg", its
 * way in [direction],
 * null with less than a week of trend), and whether today has a weight. Null before the first weight: the card asks
 * for one.
 */
data class WeightCard(
    val trend: String,
    val change: String?,
    val direction: Direction?,
    val loggedToday: Boolean,
    val label: String,
    /** How far the trend moved since the first weight, "−3.2 kg since Oct 1"; null before a second weight. */
    val total: String? = null,
    /** The weight to reach and how far along it is, "Goal 110 kg by Mar 16 · 42%"; null without one. */
    val goal: String? = null,
)

private fun measuredWeek(trend: List<TrendDay>, now: String): Double? {
    val from = plusDays(now, -7)
    if (trend.none { it.day > from && it.weight != null }) return null
    return trendChange(trend, now)
}

fun weightCard(model: Model): WeightCard? {
    val trend = trendToday(model)
    val now = trend.lastOrNull()?.trend ?: return null
    val unit = model.state.settings.unit
    val change = measuredWeek(trend, today(model))
    val direction = change?.let { directionOf(it) }
    val total = totalChange(trend)?.let { "${changeText(it, unit)} since ${shortDay(trend.first().day, today(model))}" }
    val goal = targetCard(model)?.let { "Goal ${it.title}" + (it.percent?.let { percent -> " · $percent" } ?: "") }
    val said = listOfNotNull("Weight trend ${bodyText(now, unit)}", change?.let { changeWords(it, unit) }, total, goal?.replace(" · ", ", ")).joinToString(", ")
    // The arrow says which way: the change is without its sign ("↓ 0.3 kg / week").
    return WeightCard(bodyText(now, unit), change?.let { bodyText(abs(it), unit) }, direction, weightOf(model.state.weights, today(model)) != null, said, total, goal)
}

/** "Nov 3", with the year when it is not the year of [today]: "Nov 3, 2025". */
fun shortDay(day: String, today: String): String {
    val date = runCatching { java.time.LocalDate.parse(day) }.getOrNull() ?: return day
    val month = date.month.name.take(3).lowercase().replaceFirstChar(Char::uppercase)
    return if (day.take(4) == today.take(4)) "$month ${date.dayOfMonth}" else "$month ${date.dayOfMonth}, ${date.year}"
}

/** The weeks Progress lists, newest first. */
const val SHOWN_WEEKS = 8

/** A row of the week-by-week list: "This week", "Last week" or "Week of Nov 16", the change "−0.4 kg", and "so far, 3 weights". */
data class WeekRow(val title: String, val change: String, val note: String, val label: String)

/** The last [SHOWN_WEEKS] calendar weeks of the trend, newest first. */
fun weekRows(model: Model): List<WeekRow> {
    val now = today(model)
    val unit = model.state.settings.unit
    val thisWeek = io.github.alexanderop.eisen.feature.food.mondayOf(now)
    return weeklyChanges(model.state.weights, now).take(SHOWN_WEEKS).map { week ->
        val title = when (week.week) {
            thisWeek -> "This week"
            plusDays(thisWeek, -7) -> "Last week"
            else -> "Week of ${shortDay(week.week, now)}"
        }
        val weights = if (week.weighIns == 0) "no weights" else io.github.alexanderop.eisen.core.counted(week.weighIns, "weight")
        val note = if (week.partial) "so far, $weights" else weights
        if (week.weighIns == 0) return@map WeekRow(title, "—", note, "$title: $note")
        val change = changeText(week.kg, unit)
        WeekRow(title, change, note, "$title: ${changeWords(week.kg, unit, perWeek = false)}, $note")
    }
}

private fun directionOf(kgPerWeek: Double): Direction = when {
    kgPerWeek <= -STEADY_KG -> Direction.DOWN
    kgPerWeek >= STEADY_KG -> Direction.UP
    else -> Direction.STEADY
}

/** "down 0.3 kg a week", as TalkBack says the arrow; without "a week" for the change of one week. */
private fun changeWords(kgPerWeek: Double, unit: WeightUnit, perWeek: Boolean = true): String {
    val per = if (perWeek) " a week" else ""
    return when (directionOf(kgPerWeek)) {
        Direction.DOWN -> "down ${bodyText(abs(kgPerWeek), unit)}$per"
        Direction.UP -> "up ${bodyText(kgPerWeek, unit)}$per"
        Direction.STEADY -> "steady"
    }
}

/** The weight sheet as it shows: its day's title, the limits of the number in the unit, and whether the day has a weight to delete. */
data class WeightSheetView(val title: String, val min: Double, val max: Double, val unit: WeightUnit, val logged: String?, val canGoForward: Boolean)

fun weightSheetView(model: Model): WeightSheetView? {
    val sheet = model.weight.sheet ?: return null
    val unit = model.state.settings.unit
    val now = today(model)
    return WeightSheetView(
        title = dayTitle(sheet.day, now),
        min = bodyValue(bodyIn(MIN_BODY_KG, unit)),
        max = bodyValue(bodyIn(MAX_BODY_KG, unit)),
        unit = unit,
        logged = weightOf(model.state.weights, sheet.day)?.let { bodyEntryText(it.kg, unit) },
        canGoForward = sheet.day < now,
    )
}

/** "About 2,750 kcal", or "Learning: 9 of 14 days". */
fun burnText(estimate: Estimate): String = when (estimate) {
    is Estimate.Learning -> "Learning: ${estimate.days} of ${io.github.alexanderop.eisen.core.counted(estimate.needed, "day")}"
    is Estimate.Ready -> "About ${kcalText(estimate.kcal)} kcal"
}

/** What a note on an estimate says, calmly. */
fun noteText(note: EstimateNote?): String? = when (note) {
    null -> null
    EstimateNote.CLAMPED -> "This looks off. Check for days logged only in part."
    EstimateNote.FEW_WEIGHTS -> "Based on few weights. Log a few more mornings."
}

/** The one line that says what a logged day means, wherever what the lifter burns shows. */
const val LOGGED_DAY_NOTE = "Counts a day with food logged as fully logged."

/**
 * The goal sheet's part about the weight: the trend, the fastest pace it allows (in the unit), what the lifter burns,
 * and the protein the trend suggests. [target] works out the calories for a pace in kilograms a week.
 */
data class GoalWeightView(val trendKg: Double?, val maxPace: Double, val unit: WeightUnit, val burn: Estimate, val protein: Int?) {
    fun target(goal: WeightGoal): Int? = (burn as? Estimate.Ready)?.let { targetOf(it.kcal, signedPace(goal)) }
}

fun goalWeightView(model: Model): GoalWeightView {
    val trend = trendNow(model)
    val unit = model.state.settings.unit
    // Down to a tenth, so the stepper's largest number is never past the limit.
    val most = kotlin.math.floor(bodyIn(maxPace(trend), unit) * 10 + 1e-9) / 10
    return GoalWeightView(trend, most, unit, burnNow(model), trend?.let(::proteinFor))
}

/** History › Progress › Weight over a range: the weights as dots, the trend as a line, and its three numbers. */
data class WeightChart(
    /** Each logged weight: local noon of its day, in the unit. */
    val weights: List<Pair<Long, Double>>,
    /** The trend, a point a day. */
    val trend: List<Pair<Long, Double>>,
    val trendText: String?,
    val changeText: String?,
    /** Since the first weight: "−3.2 kg", and "since Oct 1"; null before a second weight. */
    val totalText: String?,
    val totalSince: String?,
    /** The average change a week since the first weight, "−0.4 kg a week"; null with less than two weeks of trend. */
    val averageText: String?,
    val weeks: List<WeekRow>,
    val burn: Estimate,
    /** What the lifter burns as Progress shows it: "2,750" and "kcal a day", or "Learning" and "9 of 14 days", and a note to read it with. */
    val burnValue: String,
    val burnUnit: String,
    val burnNote: String?,
    /** What TalkBack says for the chart. */
    val summary: String,
)

/** The weight section over the last [days] days (all of them when null); null before the first weight: the empty state. */
fun weightChart(model: Model, days: Long?): WeightChart? {
    val trend = trendToday(model)
    if (trend.isEmpty()) return null
    val unit = model.state.settings.unit
    val now = today(model)
    val from = days?.let { plusDays(now, -it) } ?: trend.first().day
    fun noon(day: String): Long = runCatching { java.time.LocalDate.parse(day).atTime(12, 0).atZone(model.zone).toInstant().toEpochMilli() }.getOrDefault(0L)
    val shown = trend.filter { it.day >= from }
    val weights = shown.mapNotNull { day -> day.weight?.let { noon(day.day) to bodyIn(it, unit) } }
    val line = shown.filter { it.weight != null }.map { noon(it.day) to bodyIn(it.trend, unit) }
    val trendNow = trendAt(trend, now)
    val change = measuredWeek(trend, now)
    val burn = burnNow(model)
    val summary = listOfNotNull(
        "Weight over time, ${io.github.alexanderop.eisen.core.counted(weights.size, "weight")}",
        trendNow?.let { "trend ${bodyText(it, unit)}" },
        change?.let { changeWords(it, unit) },
        shown.firstOrNull()?.let { first ->
            val title = dayTitle(first.day, now)
            "from ${bodyText(first.trend, unit)} ${if (title == "Today" || title == "Yesterday") title.lowercase() else "on $title"}"
        },
    ).joinToString(", ")
    val (value, per) = when (burn) {
        is Estimate.Ready -> kcalText(burn.kcal) to "kcal a day"
        is Estimate.Learning -> "Learning" to "${burn.days} of ${io.github.alexanderop.eisen.core.counted(burn.needed, "day")}"
    }
    val total = totalChange(trend)
    val span = trend.size - 1
    val average = total?.takeIf { span >= 14 }?.let { "${changeText(it / span * 7, unit)} a week" }
    return WeightChart(
        weights, line, trendNow?.let { bodyText(it, unit) }, change?.let { changeText(it, unit) },
        total?.let { changeText(it, unit) }, total?.let { "since ${shortDay(trend.first().day, now)}" }, average, weekRows(model), burn, value, per, noteText((burn as? Estimate.Ready)?.note), summary)
}

/** Actual scale reading, distinct from the daily smoothed trend. */
fun latestReading(model: Model): Pair<String, String>? {
    val now = today(model)
    val entry = model.state.weights.lastOrNull { it.day <= now } ?: return null
    return bodyText(entry.kg, model.state.settings.unit) to "Latest · ${shortDay(entry.day, now)}"
}

// The weight to reach

/** A trend this close to the straight line to the target, in kilograms, is on it. */
const val ON_LINE_KG = 0.1

/**
 * The goal card of Progress › Body weight: [title] "110 kg by Mar 16", and how far the trend is on the way. [fraction] and
 * [percent] ("42%") are the share of the way done, [way] "From 104 kg · now 106.5 kg", [left] "3.5 kg to go · 93 days
 * left", [pace] "Takes +0.3 kg a week" and [line] where the trend is against a straight line to the target ("On pace",
 * "0.4 kg ahead of pace"). Before the first weight only the title: [fraction] and the texts after it are null.
 */
data class TargetCard(
    val title: String,
    val fraction: Float?,
    val percent: String?,
    val way: String?,
    val left: String?,
    val pace: String?,
    val line: String?,
    /** What TalkBack says for the whole card. */
    val label: String,
)

/** The goal card, null while no weight to reach is chosen. */
fun targetCard(model: Model): TargetCard? {
    val target = model.state.weightGoal.target ?: return null
    val unit = model.state.settings.unit
    val now = today(model)
    val title = "${bodyText(target.kg, unit)} by ${shortDay(target.day, now)}"
    val progress = targetProgress(target, trendToday(model), now) ?: return TargetCard(title, null, null, null, null, null, null, "Goal $title. Log a weight to see your progress.")
    val percent = "${kotlin.math.floor(progress.fraction * 100 + 1e-9).toInt()}%"
    val way = "From ${bodyText(progress.startKg, unit)} · now ${bodyText(progress.nowKg, unit)}"
    val days = when {
        progress.daysLeft > 0 -> "${io.github.alexanderop.eisen.core.counted(progress.daysLeft.toInt(), "day")} left"
        progress.daysLeft == 0L -> "today is the day"
        else -> "${shortDay(target.day, now)} has passed"
    }
    val left = if (progress.reached) "Reached" else "${bodyText(abs(progress.leftKg), unit)} to go · $days"
    val pace = progress.perWeek?.let { "Takes ${changeText(it, unit)} a week" }
    // Ahead: further along the way than the line, whichever way the target lies.
    val ahead = (progress.nowKg - progress.lineKg) * (if (progress.targetKg >= progress.startKg) 1 else -1)
    val line = when {
        progress.reached || progress.daysLeft <= 0 -> null
        abs(ahead) < ON_LINE_KG -> "On pace"
        ahead > 0 -> "${bodyText(ahead, unit)} ahead of pace"
        else -> "${bodyText(-ahead, unit)} behind pace"
    }
    val said = listOfNotNull("Goal $title", "$percent of the way", way.replace(" · ", ", "), left.replace(" · ", ", "), pace, line).joinToString(", ")
    return TargetCard(title, progress.fraction.toFloat(), percent, way, left, pace, line, said)
}

/**
 * The target sheet: what its number and its day start at ([value] in the unit, the target of now, else the trend, else
 * [START_BODY_KG]; [day] the target's, else [START_TARGET_DAYS] from today), the limits of both, and whether there is a
 * target to remove.
 */
data class TargetSheetView(val value: Double, val day: String, val min: Double, val max: Double, val firstDay: String, val lastDay: String, val unit: WeightUnit, val hasTarget: Boolean)

fun targetSheetView(model: Model): TargetSheetView {
    val unit = model.state.settings.unit
    val now = today(model)
    val target = model.state.weightGoal.target?.takeIf { it.day > now }
    return TargetSheetView(
        value = round1(bodyIn(target?.kg ?: trendNow(model) ?: START_BODY_KG, unit)),
        day = target?.day ?: plusDays(now, START_TARGET_DAYS),
        min = round1(bodyIn(MIN_BODY_KG, unit)),
        max = round1(bodyIn(MAX_BODY_KG, unit)),
        firstDay = plusDays(now, 1),
        lastDay = plusDays(now, MAX_TARGET_DAYS),
        unit = unit,
        hasTarget = model.state.weightGoal.target != null,
    )
}

/** "Tue, Mar 16, 2027": a day of the target sheet, always with its year. */
fun longDay(day: String): String {
    val date = runCatching { java.time.LocalDate.parse(day) }.getOrNull() ?: return day
    fun short(name: String) = name.take(3).lowercase().replaceFirstChar(Char::uppercase)
    return "${short(date.dayOfWeek.name)}, ${short(date.month.name)} ${date.dayOfMonth}, ${date.year}"
}

/**
 * What the target sheet says under its number and day: the pace [value] (in the unit) by [day] takes from the trend of
 * now, and that the goal pace follows it, up to the most a pace may be.
 */
fun targetNote(model: Model, value: Double, day: String): String {
    val unit = model.state.settings.unit
    val trend = trendNow(model) ?: return "Log a weight to see the pace this takes."
    val (direction, pace) = paceFor(trend, bodyFrom(value, unit), daysBetween(today(model), day))
    val most = maxPace(trend)
    val from = "from your trend of ${bodyText(trend, unit)}"
    return when {
        direction == GoalDirection.MAINTAIN -> "Your trend is ${bodyText(trend, unit)}: you are there. Your pace becomes Maintain."
        pace > most + 0.005 -> "That takes ${bodyText(pace, unit)} a week $from. Your pace becomes ${direction.label} at the most, ${bodyText(most, unit)} a week."
        else -> "That takes ${bodyText(pace, unit)} a week $from. Your pace becomes ${direction.label} ${bodyText(pace, unit)} a week."
    }
}
