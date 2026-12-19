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
import io.github.alexanderop.eisen.feature.food.bodyKg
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
import io.github.alexanderop.eisen.feature.food.FORECAST_DAYS
import io.github.alexanderop.eisen.feature.food.MIN_FORECAST_DAYS
import io.github.alexanderop.eisen.feature.food.MIN_FORECAST_PACE
import io.github.alexanderop.eisen.feature.food.MIN_TARGET_KCAL
import io.github.alexanderop.eisen.feature.food.PaceZone
import io.github.alexanderop.eisen.feature.food.earliestDay
import io.github.alexanderop.eisen.feature.food.firmPace
import io.github.alexanderop.eisen.feature.food.forecastDay
import io.github.alexanderop.eisen.feature.food.paceByCalories
import io.github.alexanderop.eisen.feature.food.pastCalorieLimit
import io.github.alexanderop.eisen.feature.food.recentPace
import io.github.alexanderop.eisen.feature.food.roundKcal
import io.github.alexanderop.eisen.feature.food.zoneLimits
import io.github.alexanderop.eisen.feature.food.zoneOf
import kotlin.math.abs

/*
 * What the weight card, the weight sheet, the goal sheet and History › Progress read from the model besides its fields.
 * Pure, so a screen and a test see the same. The numbers come as texts in the unit of the settings.
 */

fun weighedToday(model: Model): Boolean = weightOf(model.state.weights, today(model)) != null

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
    return WeightCard(bodyText(now, unit), change?.let { bodyText(abs(it), unit) }, direction, weighedToday(model), said, total, goal)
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
    /** The straight line from where the goal started to the goal, from the first day shown; empty without a goal. */
    val plan: List<Pair<Long, Double>> = emptyList(),
    /** Where the trend's recent pace takes it by the goal's day, from today; empty without a forecast. */
    val forecast: List<Pair<Long, Double>> = emptyList(),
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
    val goal = model.state.weightGoal.target
    val progress = goal?.let { targetProgress(it, trend, now) }
    val plan = if (goal == null || progress == null || progress.reached || goal.day < from) emptyList() else {
        val all = daysBetween(goal.since, goal.day).coerceAtLeast(1)
        val start = if (goal.since > from) goal.since else from
        val atStart = progress.startKg + (progress.targetKg - progress.startKg) * daysBetween(goal.since, start).coerceIn(0, all) / all
        listOf(noon(start) to bodyIn(atStart, unit), noon(goal.day) to bodyIn(goal.kg, unit))
    }
    val forecast = goal?.let { target -> goalReport(model)?.forecastLine?.let { (a, b) -> listOf(noon(now) to bodyIn(a, unit), noon(target.day) to bodyIn(bodyKg(b), unit)) } }.orEmpty()
    return WeightChart(
        weights, line, plan, forecast, trendNow?.let { bodyText(it, unit) }, change?.let { changeText(it, unit) },
        total?.let { changeText(it, unit) }, total?.let { "since ${shortDay(trend.first().day, now)}" }, average, weekRows(model), burn, value, per, noteText((burn as? Estimate.Ready)?.note),
        summary + (goal?.takeIf { plan.isNotEmpty() }?.let { ", dashed: the plan to ${bodyText(it.kg, unit)} by ${shortDay(it.day, now)}" } ?: "") + (if (forecast.isNotEmpty()) ", dotted: the forecast" else ""))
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

/** "Aug 14, 2027": a day with its year, whatever year it is now. */
fun dayWithYear(day: String): String {
    val date = runCatching { java.time.LocalDate.parse(day) }.getOrNull() ?: return day
    return "${date.month.name.take(3).lowercase().replaceFirstChar(Char::uppercase)} ${date.dayOfMonth}, ${date.year}"
}

/** A number to a hundredth at most: "0.45", "0.4", "1". */
private fun hundredths(value: Double): String {
    val rounded = java.math.BigDecimal.valueOf(if (value.isFinite()) value else 0.0).setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros()
    return if (rounded.signum() == 0) "0" else rounded.toPlainString()
}

/** A pace with its sign, to a hundredth: "−0.45 kg a week", "+0.2 lb a week". */
fun paceText(kgPerWeek: Double, unit: WeightUnit): String {
    val shown = hundredths(bodyIn(abs(kgPerWeek), unit))
    val sign = when {
        shown == "0" -> ""
        kgPerWeek < 0 -> "−"
        else -> "+"
    }
    return "$sign$shown ${unit.label} a week"
}

/** The names of the three zones, easy to too fast, for [direction]. */
fun zoneNames(direction: GoalDirection): List<String> =
    if (direction == GoalDirection.GAIN) listOf("Lean gain", "Fast gain", "Mostly fat") else listOf("Comfortable", "Ambitious", "Too fast")

private fun zoneLine(direction: GoalDirection, zone: PaceZone): String = if (direction == GoalDirection.GAIN) {
    when (zone) {
        PaceZone.EASY -> "Slow enough that most of it can be muscle."
        PaceZone.FIRM -> "Works for a beginner. Expect some fat with it."
        PaceZone.TOO_FAST -> "More than training can turn into muscle. Pick a later day."
    }
} else {
    when (zone) {
        PaceZone.EASY -> "Easy to hold for months, and it keeps your strength."
        PaceZone.FIRM -> "Doable, but hunger and lifts will tell. Best for 6 to 12 weeks."
        PaceZone.TOO_FAST -> "Over 1% of your weight a week costs muscle. Pick a later day."
    }
}

/**
 * What the target sheet shows under its number and day, for [value] (in the unit) by [day] from the trend of now: the
 * pace with its share of the body weight, its zone (a marker on a bar of three: [marker] from 0 to 1), what the lifter
 * burns and the calories a day that reach it. A pace too fast, or one that takes the calories under [MIN_TARGET_KCAL],
 * blocks the save: [save] is null and [earliest] is the first day that is not too fast. [kcal] is the calorie goal Save
 * sets, null when it sets none (no trend, no burn yet, maintain or blocked).
 */
data class GoalPlan(
    val pace: String?,
    val share: String?,
    val zones: List<String>,
    val zone: PaceZone?,
    val marker: Float,
    val verdict: String?,
    val why: String?,
    val burn: String?,
    val eat: String?,
    val gap: String?,
    val note: String?,
    val earliest: String?,
    val save: String?,
    val kcal: Int?,
    /** What TalkBack says for the verdict card. */
    val label: String,
) {
    /** The button that takes [earliest]: "Move the day to Aug 14, 2027". */
    val move: String? get() = earliest?.let { "Move the day to ${dayWithYear(it)}" }
}

private fun burnLine(burn: Estimate): String = when (burn) {
    is Estimate.Ready -> "You burn about ${kcalText(burn.kcal)} kcal a day"
    is Estimate.Learning -> "Learning what you burn: ${burn.days} of ${io.github.alexanderop.eisen.core.counted(burn.needed, "day")} with food and a weight. The calories come once it knows."
}

fun goalPlan(model: Model, value: Double, day: String): GoalPlan {
    val unit = model.state.settings.unit
    val now = today(model)
    val trend = trendNow(model) ?: return GoalPlan(null, null, emptyList(), null, 0f, null, null, null, null, null, "Log a weight to see the pace this takes.", null, "Save goal", null, "Log a weight to see the pace this takes.")
    val burn = burnNow(model)
    val ready = burn as? Estimate.Ready
    val kg = bodyFrom(value, unit)
    val (direction, pace) = paceFor(trend, kg, daysBetween(now, day))
    if (direction == GoalDirection.MAINTAIN) {
        val note = "Your trend is ${bodyText(trend, unit)}: you are there. Your pace becomes Maintain" + (ready?.let { " at about ${kcalText(it.kcal)} kcal a day." } ?: ".")
        return GoalPlan(null, null, emptyList(), null, 0f, null, null, null, null, null, note, null, "Save goal", null, note)
    }
    val signed = if (direction == GoalDirection.LOSE) -pace else pace
    val share = pace / trend
    val limits = zoneLimits(direction)
    val calories = ready?.let { pastCalorieLimit(it.kcal, direction, pace) } == true
    val zone = if (calories) PaceZone.TOO_FAST else zoneOf(direction, pace, trend)
    val blocked = zone == PaceZone.TOO_FAST
    val names = zoneNames(direction)
    val why = if (calories && direction == GoalDirection.LOSE && zoneOf(direction, pace, trend) != PaceZone.TOO_FAST) "This needs under ${kcalText(MIN_TARGET_KCAL)} kcal a day. Pick a later day." else zoneLine(direction, zone)
    val most = minOf(firmPace(direction, trend), ready?.let { paceByCalories(it.kcal, direction) } ?: Double.MAX_VALUE)
    val earliest = if (blocked) earliestDay(now, kg - trend, most)?.takeIf { it > day } else null
    val kcal = if (blocked) null else ready?.let { targetOf(it.kcal, signed) }
    val eat = kcal?.let { "Eat about ${kcalText(it)} kcal a day" }
    val gap = if (ready == null) null else kcal?.let { "${kcalText(abs(it - ready.kcal))} kcal ${if (direction == GoalDirection.GAIN) "over" else "under"} what you burn" }
    val paced = paceText(signed, unit)
    val shareText = "${hundredths(share * 100)}% of your weight"
    val marker = (share / (limits.second * 1.5)).toFloat().coerceIn(0f, 1f)
    val burnText = if (blocked) null else burnLine(burn)
    val save = when {
        blocked -> null
        kcal != null -> "Save goal · eat ${kcalText(kcal)} kcal"
        else -> "Save goal"
    }
    val label = listOfNotNull(paced, shareText, names[zone.ordinal], why, burnText, eat, gap).joinToString(". ") { it.trimEnd('.') } + "."
    return GoalPlan(paced, shareText, names, zone, marker, names[zone.ordinal], why, burnText, eat, gap, null, earliest, save, kcal, label)
}

/** How a goal stands: going well, needing a look, or not to be told yet. */
enum class Tone { GOOD, WARN, UNSURE }

/** One line of the goal's "why" card: a short [tag] ("+60 kcal", "Fine"), what it means and the numbers. */
data class Reason(val tag: String, val title: String, val detail: String, val good: Boolean)

/** A way back onto a goal that fell behind: what its button says. */
data class Choice(val title: String, val detail: String)

/** Weights over the last three weeks a forecast needs. */
private const val FORECAST_WINDOW = 21L

/** Logging that counts as solid: food on three of four days, a weight on three of seven. */
private const val SOLID_FOOD_SHARE = 0.75
private const val SOLID_WEIGHT_SHARE = 3.0 / 7

/** A calorie difference under this is no difference. */
private const val KCAL_SAME = 50

/** A forecast up to this many days after the goal's day is on time. */
private const val LATE_DAYS = 7L

/**
 * The goal on Progress › Body: [title] "100 kg by Jun 19", [status] ("0.7 kg behind plan", "On plan", "Trend is unsure"),
 * the share of the way done, the [forecast] day at the trend's pace of the last four weeks, the [reasons] it is ahead or
 * behind (what was eaten against the target, what the lifter burns against the start, how solid the log is), and when
 * it is late, two ways back: [keep] the day and eat [catchUpKcal], or [move] the day to [moveTo].
 */
data class GoalReport(
    val title: String,
    val status: String,
    val tone: Tone,
    val fraction: Float?,
    val percent: String?,
    val way: String?,
    val forecastHead: String?,
    val forecast: String?,
    val forecastNote: String?,
    val whyHead: String?,
    val reasons: List<Reason>,
    val keep: Choice?,
    val move: Choice?,
    val catchUpKcal: Int?,
    val catchUpPace: Pair<GoalDirection, Double>?,
    val moveTo: String?,
    /** Unsure, and today has no weight: the card offers to log it. */
    val logToday: Boolean,
    /** Where the trend is going: the forecast's line on the chart, from today to the goal's day, in kilograms. */
    val forecastLine: Pair<Double, Double>?,
    val label: String,
)


/** "About 0.05 kg a week" for a difference of [kcal] a day. */
private fun kcalWeek(kcal: Int, unit: WeightUnit): String = "About ${hundredths(bodyIn(abs(kcal) * 7 / io.github.alexanderop.eisen.feature.food.KCAL_PER_KG, unit))} ${unit.label} a week."

/** "4 days early", "About 10 weeks after Jun 19", "Right on the day". */
private fun timing(forecast: String, target: String, now: String): String {
    val late = daysBetween(target, forecast)
    return when {
        abs(late) <= 1 -> "Right on the day"
        late < 0 && -late < 14 -> "${io.github.alexanderop.eisen.core.counted((-late).toInt(), "day")} early"
        late < 0 -> "About ${io.github.alexanderop.eisen.core.counted(kotlin.math.round(-late / 7.0).toInt(), "week")} early"
        late < 14 -> "${io.github.alexanderop.eisen.core.counted(late.toInt(), "day")} after ${shortDay(target, now)}"
        else -> "About ${io.github.alexanderop.eisen.core.counted(kotlin.math.round(late / 7.0).toInt(), "week")} after ${shortDay(target, now)}"
    }
}

/** The goal on Progress, null while there is none. */
fun goalReport(model: Model): GoalReport? {
    val target = model.state.weightGoal.target ?: return null
    val unit = model.state.settings.unit
    val now = today(model)
    val title = "${bodyText(target.kg, unit)} by ${shortDay(target.day, now)}"
    val trend = trendToday(model)
    val progress = targetProgress(target, trend, now)
        ?: return GoalReport(title, "No weight yet", Tone.UNSURE, null, null, null, null, null, null, null, emptyList(), null, null, null, null, null, true, null, "Goal $title. Log a weight to see your progress.")
    val percent = "${kotlin.math.floor(progress.fraction * 100 + 1e-9).toInt()}%"
    val losing = progress.targetKg < progress.startKg
    val left = "${bodyText(abs(progress.leftKg), unit)} to go"
    val way = "${bodyText(progress.startKg, unit)} → ${bodyText(progress.nowKg, unit)} · " + if (progress.reached) "reached" else left
    if (progress.reached) {
        return GoalReport(title, "Reached", Tone.GOOD, 1f, "100%", way, null, null, null, null, emptyList(), null, null, null, null, null, false, null, "Goal $title, reached, ${way.replace(" · ", ", ")}")
    }
    val weights = model.state.weights
    // Only the days since the goal was set say how it goes: the forecast waits two weeks for them.
    val goalDays = daysBetween(target.since, now)
    if (goalDays < MIN_FORECAST_DAYS) {
        val from = shortDay(plusDays(target.since, MIN_FORECAST_DAYS), now)
        val note = "The forecast needs two weeks of your new plan."
        return GoalReport(
            title, "Just started", Tone.GOOD, progress.fraction.toFloat(), percent, way, "Forecast", "From $from", note, null, emptyList(), null, null, null, null, null,
            weightOf(weights, now) == null, null, "Goal $title, just started, $percent of the way, ${way.replace(" · ", ", ")}, forecast from $from. $note",
        )
    }
    val weighIns = weights.count { it.day > plusDays(now, -FORECAST_WINDOW) && it.day <= now }
    val recent = recentPace(trend, now, goalDays)
    val burn = burnNow(model)
    val ready = burn as? Estimate.Ready
    val unsure = weighIns < io.github.alexanderop.eisen.feature.food.FEW_WEIGH_INS || recent == null
    val passed = progress.daysLeft <= 0
    val ahead = (progress.nowKg - progress.lineKg) * (if (progress.targetKg >= progress.startKg) 1 else -1)
    val (status, tone) = when {
        unsure -> "Trend is unsure" to Tone.UNSURE
        passed -> "${shortDay(target.day, now)} has passed" to Tone.WARN
        abs(ahead) < ON_LINE_KG -> "On plan" to Tone.GOOD
        ahead > 0 -> "${bodyText(ahead, unit)} ahead of plan" to Tone.GOOD
        else -> "${bodyText(-ahead, unit)} behind plan" to Tone.WARN
    }
    val weeksAll = daysBetween(target.since, target.day) / 7.0
    val plan = if (weeksAll > 0) abs(progress.targetKg - progress.startKg) / weeksAll else 0.0
    val verb = if (losing) "lose" else "gain"
    val forecast = if (unsure || recent == null) null else forecastDay(progress.nowKg, progress.targetKg, recent, now)
    val (head, value, note) = when {
        unsure -> Triple(
            "Forecast", "Not yet",
            if (recent == null) "Needs two weeks of weights." else "Needs ${io.github.alexanderop.eisen.feature.food.FEW_WEIGH_INS} weights in the last 3 weeks. You have $weighIns.",
        )
        else -> {
            val over = if (minOf(FORECAST_DAYS, goalDays, daysBetween(trend.first().day, now)) >= FORECAST_DAYS) "At your pace of the last 4 weeks" else "At your pace since you set the goal"
            val pace = "You $verb ${hundredths(bodyIn(abs(recent ?: 0.0), unit))} ${unit.label} a week, the plan is ${hundredths(bodyIn(plan, unit))}."
            val moved = if (abs(recent) < MIN_FORECAST_PACE) "Your trend barely moves." else "Your trend goes the other way: ${paceText(recent, unit)}."
            if (forecast == null) Triple(over, "Not at this pace", "$moved The plan is to $verb ${hundredths(bodyIn(plan, unit))} ${unit.label} a week.")
            else Triple(over, shortDay(forecast, now), "${timing(forecast, target.day, now)}. $pace")
        }
    }
    val late = !unsure && (passed || forecast == null || daysBetween(target.day, forecast) > LATE_DAYS)

    // The last four weeks up to yesterday (today is still being eaten), none of them before the goal.
    val yesterday = dayBefore(now)
    val window = minOf(FORECAST_DAYS, goalDays)
    val from = plusDays(yesterday, -window)
    val eaten = model.state.foodLog.filter { it.day > from && it.day <= yesterday }.groupBy { it.day }.mapValues { (_, entries) -> entries.sumOf { it.kcal } }
    val intake = eaten.takeIf { it.isNotEmpty() }?.let { roundKcal(it.values.sum().toDouble() / it.size) }
    val reasons = if (unsure) {
        listOfNotNull(
            if (weighIns < io.github.alexanderop.eisen.feature.food.FEW_WEIGH_INS) Reason(
                "$weighIns of ${io.github.alexanderop.eisen.feature.food.FEW_WEIGH_INS}", "Too few weights",
                "${io.github.alexanderop.eisen.core.counted(weighIns, "weight")} in the last 3 weeks. Log ${io.github.alexanderop.eisen.feature.food.FEW_WEIGH_INS - weighIns} more mornings.", false,
            ) else if (recent == null) Reason("New", "Too little trend", "The forecast needs two weeks of weights.", false) else null,
            (burn as? Estimate.Learning)?.let { Reason("${it.days} of ${it.needed}", "Too few days with food", "What you burn is not known until then.", false) },
            Reason("Kept", "Your goal stays as it is", "Nothing changes until the numbers are back.", true),
        )
    } else {
        // Compare the average eaten with the target for those same logged days, including workouts.
        val goals = eaten.keys.mapNotNull { goalOfDay(model.state, it).first }
        val goal = goals.takeIf { it.isNotEmpty() && it.size == eaten.size }?.let { roundKcal(it.average()) }
        val food = if (goal != null && intake != null) {
            val diff = intake - goal
            val hurts = if (losing) diff > 0 else diff < 0
            val numbers = "${kcalText(intake)} eaten, ${kcalText(goal)} planned."
            when {
                abs(diff) < KCAL_SAME -> Reason("On it", "You eat what you planned", numbers, true)
                hurts -> Reason("${signedKcal(diff)} kcal", if (diff > 0) "You ate over your target" else "You ate under your target", "$numbers ${kcalWeek(diff, unit)}", false)
                else -> Reason("${signedKcal(diff)} kcal", if (diff > 0) "You ate over your target" else "You ate under your target", "$numbers That helps.", true)
            }
        } else null
        val burned = if (ready != null && target.burn != null) {
            val diff = ready.kcal - target.burn
            val hurts = if (losing) diff < 0 else diff > 0
            val numbers = "${kcalText(target.burn)} when you set the goal, ${kcalText(ready.kcal)} now."
            when {
                abs(diff) < KCAL_SAME -> Reason("Steady", "Your burn has not moved", "About ${kcalText(ready.kcal)} kcal, as when you set the goal.", true)
                hurts -> Reason("${signedKcal(diff)} kcal", if (diff < 0) "You burn less than at the start" else "You burn more than at the start", "$numbers ${kcalWeek(diff, unit)}", false)
                else -> Reason("${signedKcal(diff)} kcal", if (diff < 0) "You burn less than at the start" else "You burn more than at the start", "$numbers That helps.", true)
            }
        } else null
        val weighed = weights.count { it.day > from && it.day <= now }
        val solid = eaten.size >= window * SOLID_FOOD_SHARE && weighed >= window * SOLID_WEIGHT_SHARE
        val logged = "${eaten.size} of $window days with food, ${io.github.alexanderop.eisen.core.counted(weighed, "weight")}."
        val log = if (solid) Reason("Fine", "Your logging is solid", "$logged The numbers can be trusted.", true)
        else Reason("${eaten.size} of $window", "Gaps in your log", "$logged Days without food make the burn less sure.", false)
        listOfNotNull(food, burned, log)
    }
    val whyHead = when {
        unsure -> "Why there is no forecast"
        late -> "Why you are behind"
        else -> "What is working"
    }

    // Two ways back for a goal that is late: keep its day and eat what reaches it, or move the day to the forecast.
    val catchUp = if (!late || passed || ready == null) null else paceFor(progress.nowKg, progress.targetKg, progress.daysLeft).takeIf { (direction, pace) ->
        direction != GoalDirection.MAINTAIN && zoneOf(direction, pace, progress.nowKg) != PaceZone.TOO_FAST && !pastCalorieLimit(ready.kcal, direction, pace)
    }
    val catchUpKcal = if (ready == null) null else catchUp?.let { (direction, pace) -> targetOf(ready.kcal, if (direction == GoalDirection.LOSE) -pace else pace) }
    val keep = if (catchUpKcal == null) null else catchUp?.let { (direction, pace) ->
        val zone = zoneOf(direction, pace, progress.nowKg)
        Choice("Keep ${shortDay(target.day, now)} · eat ${kcalText(catchUpKcal)} kcal", "${paceText(if (direction == GoalDirection.LOSE) -pace else pace, unit)} from now. ${zoneNames(direction)[zone.ordinal]}.")
    }
    val moveTo = if (late) forecast?.takeIf { it > now && it != target.day } else null
    val move = moveTo?.let {
        Choice("Move the day to ${shortDay(it, now)}", intake?.let { kcal -> "Keep eating as now, about ${kcalText(kcal)} kcal." } ?: "Keep your target as it is.")
    }
    val line = if (unsure || passed || recent == null) null else progress.nowKg to (progress.nowKg + recent * progress.daysLeft / 7)
    val said = listOfNotNull("Goal $title", status, "$percent of the way", way.replace(" · ", ", "), "$head: $value", note).joinToString(", ")
    return GoalReport(
        title, status, tone, progress.fraction.toFloat(), percent, way, head, value, note, whyHead, reasons, keep, move,
        catchUpKcal, catchUp, moveTo, unsure && weightOf(weights, now) == null, line, said,
    )
}
