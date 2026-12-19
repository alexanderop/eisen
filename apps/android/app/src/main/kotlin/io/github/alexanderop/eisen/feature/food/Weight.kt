package io.github.alexanderop.eisen.feature.food

import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.core.convert
import io.github.alexanderop.eisen.core.wayTo
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/*
 * Body weight: one weight per day, the smoothed trend of it, what the lifter burns (calories eaten minus the change in
 * stored energy) and the calorie target that follows from a goal pace. Pure: the day and the time come in as values.
 * Weights are kept in kilograms; the screens show them in the unit of the settings.
 */

/** The weight of [day] (`2026-11-26`, the local calendar day), in kilograms. [at] is when it was logged. */
@Serializable
data class WeightEntry(val day: String, val kg: Double, val at: Long)

/** Lose, keep or gain: the direction of the goal pace. */
@Serializable
enum class GoalDirection(val label: String) {
    @SerialName("lose") LOSE("Lose"),
    @SerialName("maintain") MAINTAIN("Maintain"),
    @SerialName("gain") GAIN("Gain"),
}

/**
 * The weekly check-in that was answered: for the week starting on Monday [week], [took] the new [target] or kept [was]
 * (null: there was no calorie goal). Kept so the card does not come back that week, also after a restart.
 */
@Serializable
data class CheckInAnswer(val week: String, val took: Boolean, val target: Int, val was: Int? = null)

/**
 * A weight to reach by a day: [kg] by [day] (`2027-03-16`), chosen on [since] with the trend at [from] kilograms (null:
 * nothing was logged yet, and the first weight after is the start). Progress is how far the trend came from [from] to
 * [kg]. [from] is kept rather than read from the log again: a weight logged later on the day of [since] moves that
 * day's trend, and what it moved is progress.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class WeightTarget(
    val kg: Double,
    val day: String,
    val since: String,
    val from: Double? = null,
    /** What the lifter burned when the target was chosen, null when it was not known yet. Left out of the file while null. */
    @EncodeDefault(EncodeDefault.Mode.NEVER) val burn: Int? = null,
)

/**
 * Where the weight should go: [direction] at [pace] kilograms a week (0 for maintain). [adjust]: the weekly check-in offers
 * a new calorie target; off, the goal stays as the lifter set it. [checkIn]: the check-in answered last. [target]: the
 * weight to reach and the day to reach it by, null when none was chosen.
 * Files from before build 26 have none of it and load with these defaults.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class WeightGoal(
    val direction: GoalDirection = GoalDirection.MAINTAIN,
    val pace: Double = 0.0,
    val adjust: Boolean = true,
    val checkIn: CheckInAnswer? = null,
    /** Left out of the file while there is none, so a file from before it reads the same as one written now. */
    @EncodeDefault(EncodeDefault.Mode.NEVER) val target: WeightTarget? = null,
)

// Limits: every number of the weight log has its maximum here.

/** The lightest and heaviest weight that can be logged. Health Connect takes 0 to 1,000 kg. */
const val MIN_BODY_KG = 20.0
const val MAX_BODY_KG = 400.0

/** What the weight sheet starts at when nothing was ever logged. */
const val START_BODY_KG = 80.0

/** The fastest pace a goal can have, whatever the weight: a kilogram a week. */
const val MAX_PACE_KG = 1.0

/** And never more than this share of the body weight a week (about 1 %, the usual healthy limit). */
const val MAX_PACE_SHARE = 0.01

/** The pace without a weight to take 1 % of. */
const val PACE_WITHOUT_WEIGHT_KG = 0.5

/** The furthest day a weight target can have, counted from the day it was chosen: ten years. */
const val MAX_TARGET_DAYS = 3_660L

/** What the target sheet's day starts at: twelve weeks from today. */
const val START_TARGET_DAYS = 84L

/** Energy in a kilogram of body weight change, fat and lean together: the rule of thumb MacroFactor-style trackers use. */
const val KCAL_PER_KG = 7_700.0

/** Grams of protein a day per kilogram of body weight that the goal sheet offers (2 g/kg, for a lifter). */
const val PROTEIN_PER_KG = 2.0

/** What a day burns is never shown outside this range: a number past it says more about the log than about the body. */
const val MIN_EXPENDITURE = 1_000
const val MAX_EXPENDITURE = 6_000

/** The lowest calorie target the check-in or the goal sheet offers from a pace. */
const val MIN_TARGET_KCAL = 1_200

private fun finite(value: Double): Double = if (value.isFinite()) value else 0.0

private fun round(value: Double, scale: Int): Double = BigDecimal.valueOf(finite(value)).setScale(scale, RoundingMode.HALF_UP).toDouble()

private fun date(day: String): LocalDate? = runCatching { LocalDate.parse(day) }.getOrNull()

/** [kg] within [MIN_BODY_KG]..[MAX_BODY_KG], to a gram: enough that 180.0 lb comes back as 180.0 lb. */
fun bodyKg(kg: Double): Double = round(finite(kg).coerceIn(MIN_BODY_KG, MAX_BODY_KG), 3)

/** [entry] in its limits, or null when its day is not a date (a hand-edited file). */
fun weightWithin(entry: WeightEntry): WeightEntry? {
    val day = date(entry.day)?.toString() ?: return null
    return entry.copy(day = day, kg = bodyKg(entry.kg))
}

/** A weight log in its limits: one weight per day (the one listed last wins, as a second entry replaces the first), in the order of the days. */
fun weightsWithin(weights: List<WeightEntry>): List<WeightEntry> =
    weights.mapNotNull(::weightWithin).associateBy { it.day }.values.sortedBy { it.day }

/** [weights] with [entry] as the weight of its day: a second weight on the same day replaces the first. */
fun withWeight(weights: List<WeightEntry>, entry: WeightEntry): List<WeightEntry> = weightsWithin(weights.filter { it.day != entry.day } + entry)

/** The weight of [day], if one was logged. */
fun weightOf(weights: List<WeightEntry>, day: String): WeightEntry? = weights.firstOrNull { it.day == day }

/** The last weight logged on [day] or before it. */
fun weightUpTo(weights: List<WeightEntry>, day: String): WeightEntry? = weights.filter { it.day <= day }.maxByOrNull { it.day }

/** [kg] in [unit]. */
fun bodyIn(kg: Double, unit: WeightUnit): Double = convert(kg, WeightUnit.KG, unit)

/** A weight typed in [unit], in kilograms. */
fun bodyFrom(value: Double, unit: WeightUnit): Double = convert(finite(value), unit, WeightUnit.KG)

/** A weight as the lifter logs it, in the unit of the settings: to a hundredth, so 144.55 stays 144.55. */
fun bodyValue(value: Double): Double = round(value, 2)

/** [kg] as the weight sheet shows it: "144.55 kg", "82.4 kg", "80 kg". At most two decimals. */
fun bodyEntryText(kg: Double, unit: WeightUnit): String = "${entryNumberText(bodyIn(kg, unit))} ${unit.label}"

/** A number of the weight sheet: at most two decimals, none when they are zero. */
fun entryNumberText(value: Double): String {
    val rounded = BigDecimal.valueOf(finite(value)).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros()
    return if (rounded.signum() == 0) "0" else rounded.toPlainString()
}

/** "82.4 kg" or "181.7 lb": one decimal. */
fun bodyText(kg: Double, unit: WeightUnit): String = "${numberText(bodyIn(kg, unit))} ${unit.label}"

/** A change of weight with its sign: "−0.3 kg", "+0.2 lb", "0 kg". */
fun changeText(kg: Double, unit: WeightUnit): String {
    val shown = round(bodyIn(kg, unit), 1)
    return when {
        shown > 0 -> "+${numberText(shown)} ${unit.label}"
        shown < 0 -> "−${numberText(-shown)} ${unit.label}"
        else -> "0 ${unit.label}"
    }
}

// The trend

/**
 * How far the trend moves towards each new weight: 10 % a day. It is the exponentially smoothed average of The Hacker's
 * Diet (John Walker), which trend-weight apps follow; a smoothing of 0.1 weighs the days like a moving average of about
 * 19 days (2 / (n + 1)), the "20-day" trend MacroFactor users describe. A day without a weight carries the trend.
 */
const val TREND_SMOOTHING = 0.1

/** The trend on [day], and the weight logged that day if there is one. */
data class TrendDay(val day: String, val trend: Double, val weight: Double?)

/**
 * The trend of [weights], a day at a time from the first weight to [through]: the first weight starts it, each weight
 * after moves it [TREND_SMOOTHING] of the way to itself, a day without one keeps it. Empty before the first weight.
 */
fun trendOf(weights: List<WeightEntry>, through: String): List<TrendDay> {
    val sorted = weightsWithin(weights)
    val first = sorted.firstOrNull()?.let { date(it.day) } ?: return emptyList()
    val last = date(through) ?: return emptyList()
    if (last.isBefore(first)) return emptyList()
    val byDay = sorted.associate { it.day to it.kg }
    val days = mutableListOf<TrendDay>()
    var trend = sorted.first().kg
    var at = first
    while (!at.isAfter(last)) {
        val day = at.toString()
        val weight = byDay[day]
        if (weight != null && days.isNotEmpty()) trend += TREND_SMOOTHING * (weight - trend)
        days += TrendDay(day, trend, weight)
        at = at.plusDays(1)
    }
    return days
}

/** The trend on [day]: carried from the last weight before it; null before the first weight. */
fun trendAt(trend: List<TrendDay>, day: String): Double? = trend.lastOrNull { it.day <= day }?.takeIf { day >= trend.first().day }?.trend

/** How many days [from] is before [to]; 0 for a day that is not a date. */
fun daysBetween(from: String, to: String): Long {
    val a = date(from) ?: return 0
    val b = date(to) ?: return 0
    return ChronoUnit.DAYS.between(a, b)
}

/** How much the trend moved over the [days] days up to [day], in kilograms; null without a trend that long ago. */
fun trendChange(trend: List<TrendDay>, day: String, days: Long = 7): Double? {
    val now = trendAt(trend, day) ?: return null
    val before = trendAt(trend, plusDays(day, -days)) ?: return null
    return now - before
}

// What the lifter burns

/** The days what the lifter burns is worked out over, the last of them included. */
const val EXPENDITURE_DAYS = 21

/** The fewest days with food logged (and a trend) it needs. */
const val MIN_EXPENDITURE_DAYS = 14

/** Fewer weights than this over the window: the estimate rests on little and says so. */
const val FEW_WEIGH_INS = 6

/** Why an estimate is to be read with care. */
enum class EstimateNote {
    /** It came out past [MIN_EXPENDITURE]..[MAX_EXPENDITURE] and is shown at the edge. */
    CLAMPED,

    /** Fewer than [FEW_WEIGH_INS] weights over the window. */
    FEW_WEIGHTS,
}

/** What the lifter burns, or how far the app is from knowing it. */
sealed interface Estimate {
    /** [days] of the [needed] days with food logged and a weight trend. */
    data class Learning(val days: Int, val needed: Int = MIN_EXPENDITURE_DAYS) : Estimate

    /**
     * About [kcal] a day (to ten), from [intake] eaten on average over [days] logged days while the trend moved
     * [kgPerWeek], with [weighIns] weights over the window of [span] days ([EXPENDITURE_DAYS], fewer while the trend is younger).
     */
    data class Ready(
        val kcal: Int,
        val intake: Int,
        val kgPerWeek: Double,
        val days: Int,
        val weighIns: Int,
        val note: EstimateNote? = null,
        val span: Int = EXPENDITURE_DAYS,
    ) : Estimate
}

/** Calories out = calories in − change in stored energy: [intake] a day minus [kgPerDay] of trend change at [KCAL_PER_KG]. */
fun expenditureOf(intake: Double, kgPerDay: Double): Double = intake - kgPerDay * KCAL_PER_KG

/**
 * What the lifter burns over the [EXPENDITURE_DAYS] days up to [end]: the average eaten on the days with food logged,
 * minus the trend's change per day at [KCAL_PER_KG]. A day counts as logged when it has entries (all or nothing, the
 * way the owner logs). Only days after the trend started count; the change is the trend's from the day before the
 * window (or its first day) to [end]. Fewer than [MIN_EXPENDITURE_DAYS] such days: [Estimate.Learning].
 */
fun estimate(log: List<FoodEntry>, weights: List<WeightEntry>, end: String): Estimate {
    val trend = trendOf(weights, end)
    val first = trend.firstOrNull()?.day ?: return Estimate.Learning(0)
    val before = plusDays(end, -EXPENDITURE_DAYS.toLong())
    val base = if (first > before) first else before
    val eaten = log.filter { it.day > base && it.day <= end }.groupBy { it.day }.mapValues { (_, entries) -> entries.sumOf { it.kcal } }
    val days = eaten.size
    val span = daysBetween(base, end)
    if (days < MIN_EXPENDITURE_DAYS || span <= 0) return Estimate.Learning(days)
    val change = (trendAt(trend, end) ?: return Estimate.Learning(days)) - (trendAt(trend, base) ?: return Estimate.Learning(days))
    val perDay = change / span
    val intake = eaten.values.sum().toDouble() / days
    val raw = expenditureOf(intake, perDay)
    val kcal = roundToStep(raw, 10).coerceIn(MIN_EXPENDITURE, MAX_EXPENDITURE)
    val weighIns = weightsWithin(weights).count { it.day >= base && it.day <= end }
    val note = when {
        raw < MIN_EXPENDITURE || raw > MAX_EXPENDITURE -> EstimateNote.CLAMPED
        weighIns < FEW_WEIGH_INS -> EstimateNote.FEW_WEIGHTS
        else -> null
    }
    return Estimate.Ready(kcal, roundKcal(intake), perDay * 7, days, weighIns, note, span.toInt())
}

/** [value] to the nearest multiple of [step], halves up. */
fun roundToStep(value: Double, step: Int): Int = roundKcal(finite(value) / step) * step

// The goal pace and the target

/** The fastest pace [trendKg] allows: [MAX_PACE_SHARE] of it a week, never past [MAX_PACE_KG], to 10 g. */
fun maxPace(trendKg: Double?): Double {
    val share = trendKg?.let { it * MAX_PACE_SHARE } ?: PACE_WITHOUT_WEIGHT_KG
    return BigDecimal.valueOf(finite(share).coerceIn(0.0, MAX_PACE_KG)).setScale(2, RoundingMode.DOWN).toDouble()
}

/** [goal] in its limits: a pace from 0 to [most] kilograms a week (the sheet passes [maxPace] of the trend), 0 to maintain. */
fun weightGoalWithin(goal: WeightGoal, most: Double = MAX_PACE_KG): WeightGoal {
    val pace = if (goal.direction == GoalDirection.MAINTAIN) 0.0 else round(finite(goal.pace).coerceIn(0.0, most.coerceIn(0.0, MAX_PACE_KG)), 2)
    val answer = goal.checkIn?.let { it.copy(target = it.target.coerceIn(0, MAX_GOAL_KCAL), was = it.was?.coerceIn(0, MAX_GOAL_KCAL)) }
    return goal.copy(pace = pace, checkIn = answer?.takeIf { date(it.week) != null }, target = goal.target?.let(::targetWithin))
}

/**
 * [target] in its limits: a weight a scale can show, by a day after the day it was chosen and at most [MAX_TARGET_DAYS]
 * later. Null when one of its days is not a date or the day is not after [WeightTarget.since] (a hand-edited file).
 */
fun targetWithin(target: WeightTarget): WeightTarget? {
    val since = date(target.since) ?: return null
    val day = date(target.day) ?: return null
    if (!day.isAfter(since)) return null
    val last = since.plusDays(MAX_TARGET_DAYS)
    return WeightTarget(bodyKg(target.kg), (if (day.isAfter(last)) last else day).toString(), since.toString(), target.from?.let(::bodyKg), target.burn?.coerceIn(MIN_EXPENDITURE, MAX_EXPENDITURE))
}

// How hard a pace is

/** Losing: up to 0.5 % of the body weight a week is comfortable, up to 1 % ambitious, past that it costs muscle (Helms et al. 2014). */
const val LOSE_EASY_SHARE = 0.005
const val LOSE_FIRM_SHARE = 0.01

/** Gaining: up to 0.25 % a week can be mostly muscle, up to 0.5 % works for a beginner, past that it is mostly fat. */
const val GAIN_EASY_SHARE = 0.0025
const val GAIN_FIRM_SHARE = 0.005

/** The three zones of a pace: easy to hold, hard but fine for weeks, and too fast to plan for. */
enum class PaceZone { EASY, FIRM, TOO_FAST }

/** The upper ends of [PaceZone.EASY] and [PaceZone.FIRM] for [direction], as shares of the body weight a week. */
fun zoneLimits(direction: GoalDirection): Pair<Double, Double> =
    if (direction == GoalDirection.GAIN) GAIN_EASY_SHARE to GAIN_FIRM_SHARE else LOSE_EASY_SHARE to LOSE_FIRM_SHARE

/** The fastest pace a plan may have in [direction] at [trendKg]: the end of [PaceZone.FIRM], never past [MAX_PACE_KG]. */
fun firmPace(direction: GoalDirection, trendKg: Double): Double = (finite(trendKg) * zoneLimits(direction).second).coerceIn(0.0, MAX_PACE_KG)

/** The zone of [pace] kilograms a week in [direction] at [trendKg]. */
fun zoneOf(direction: GoalDirection, pace: Double, trendKg: Double): PaceZone = when {
    direction == GoalDirection.MAINTAIN || pace <= finite(trendKg) * zoneLimits(direction).first + 1e-9 -> PaceZone.EASY
    pace <= firmPace(direction, trendKg) + 1e-9 -> PaceZone.FIRM
    else -> PaceZone.TOO_FAST
}

/** The calories a day [kgPerWeek] takes from [expenditure], not rounded nor kept in limits: to see whether a limit is hit. */
fun rawTargetOf(expenditure: Int, kgPerWeek: Double): Double = expenditure + finite(kgPerWeek) * KCAL_PER_KG / 7

/** The fastest pace in [direction] whose target stays from [MIN_TARGET_KCAL] to [MAX_GOAL_KCAL], from [expenditure]. */
fun paceByCalories(expenditure: Int, direction: GoalDirection): Double = when (direction) {
    GoalDirection.LOSE -> (expenditure - MIN_TARGET_KCAL).toDouble()
    GoalDirection.GAIN -> (MAX_GOAL_KCAL - expenditure).toDouble()
    GoalDirection.MAINTAIN -> 0.0
}.coerceAtLeast(0.0) * 7 / KCAL_PER_KG

/** Whether [pace] in [direction] from [expenditure] takes a target past [MIN_TARGET_KCAL]..[MAX_GOAL_KCAL]. */
fun pastCalorieLimit(expenditure: Int, direction: GoalDirection, pace: Double): Boolean {
    val raw = rawTargetOf(expenditure, if (direction == GoalDirection.LOSE) -pace else pace)
    return raw < MIN_TARGET_KCAL - 1e-6 || raw > MAX_GOAL_KCAL + 1e-6
}

/**
 * The first day from [today] that reaches a weight [leftKg] away at no more than [most] kilograms a week; null when
 * [most] is none or the day is more than [MAX_TARGET_DAYS] away.
 */
fun earliestDay(today: String, leftKg: Double, most: Double): String? {
    if (!(most > 0.0) || !leftKg.isFinite()) return null
    val days = kotlin.math.ceil(kotlin.math.abs(leftKg) / most * 7 - 1e-9).toLong().coerceAtLeast(1)
    return if (days > MAX_TARGET_DAYS) null else plusDays(today, days)
}

// The forecast

/** The days the forecast takes the trend's pace over, and the fewest it needs. */
const val FORECAST_DAYS = 28L
const val MIN_FORECAST_DAYS = 14L

/** Under this many kilograms a week towards a target the trend does not get there: no forecast. */
const val MIN_FORECAST_PACE = 0.02

/**
 * How fast the trend moved up to [day], in kilograms a week with its sign: over the last [FORECAST_DAYS] days (at most
 * [most]: the days since a goal was set), or since it started when that is shorter; null with less than [MIN_FORECAST_DAYS] days of trend.
 */
fun recentPace(trend: List<TrendDay>, day: String, most: Long = FORECAST_DAYS): Double? {
    val first = trend.firstOrNull()?.day ?: return null
    val span = minOf(FORECAST_DAYS, most, daysBetween(first, day))
    if (span < MIN_FORECAST_DAYS) return null
    return (trendChange(trend, day, span) ?: return null) / span * 7
}

/**
 * The day the trend gets from [nowKg] to [targetKg] at [perWeek] kilograms a week (with its sign), counted from [today];
 * today when it is there, null when it moves the other way, barely moves, or would take more than [MAX_TARGET_DAYS].
 */
fun forecastDay(nowKg: Double, targetKg: Double, perWeek: Double, today: String): String? {
    val left = finite(targetKg) - finite(nowKg)
    if (kotlin.math.abs(left) < TARGET_REACHED_KG) return today
    if (perWeek * left <= 0 || kotlin.math.abs(perWeek) < MIN_FORECAST_PACE) return null
    val days = kotlin.math.ceil(left / perWeek * 7).toLong()
    return if (days > MAX_TARGET_DAYS) null else plusDays(today, days)
}

/** A weight this close to the target has reached it: half a tenth, what the screens round away. */
const val TARGET_REACHED_KG = 0.05

/**
 * The pace that takes the trend from [trendKg] to [targetKg] in [days] days: its direction and kilograms a week, not yet
 * cut to what a goal allows. Maintain when the trend is there already, or when there are no days left.
 */
fun paceFor(trendKg: Double, targetKg: Double, days: Long): Pair<GoalDirection, Double> {
    val left = finite(targetKg) - finite(trendKg)
    if (kotlin.math.abs(left) < TARGET_REACHED_KG || days <= 0) return GoalDirection.MAINTAIN to 0.0
    return (if (left > 0) GoalDirection.GAIN else GoalDirection.LOSE) to kotlin.math.abs(left) / days * 7
}

/**
 * How far the trend is on the way to a target: from [startKg] (the trend when the target was chosen, or the first
 * weight after it) over [nowKg] to [targetKg]. [fraction]: the share of the way done, 0 to 1 (a trend that went the
 * other way is 0). [leftKg]: target minus now, with its sign. [daysLeft]: to the target's day, negative once it passed.
 * [lineKg]: where a straight line from the start to the target is today. [perWeek]: the change a week that reaches the
 * target on its day, with its sign; null once it is reached or its day has come.
 */
data class TargetProgress(
    val startKg: Double,
    val nowKg: Double,
    val targetKg: Double,
    val fraction: Double,
    val leftKg: Double,
    val daysLeft: Long,
    val lineKg: Double,
    val perWeek: Double?,
    val reached: Boolean,
)

/** The progress to [target] as of [today], from [trend] (see [trendOf]); null before the first weight. */
fun targetProgress(target: WeightTarget, trend: List<TrendDay>, today: String): TargetProgress? {
    val now = trend.lastOrNull()?.trend ?: return null
    val start = target.from ?: trendAt(trend, target.since) ?: trend.first().trend
    // Reached within half a tenth; a target at the weight of the start, while the trend stays within half a kilogram.
    val way = wayTo(start, now, target.kg, daysBetween(target.since, target.day), daysBetween(target.since, today), TARGET_REACHED_KG, hold = 0.5)
    return TargetProgress(way.start, way.now, way.target, way.fraction, way.left, way.daysLeft, way.line, way.perWeek, way.reached)
}

/** The pace with its sign, in kilograms a week: negative to lose. */
fun signedPace(goal: WeightGoal): Double = when (goal.direction) {
    GoalDirection.LOSE -> -goal.pace
    GoalDirection.MAINTAIN -> 0.0
    GoalDirection.GAIN -> goal.pace
}

/** The calories a day that reach [kgPerWeek] from [expenditure]: rounded to 50, from [MIN_TARGET_KCAL] to [MAX_GOAL_KCAL]. */
fun targetOf(expenditure: Int, kgPerWeek: Double): Int =
    roundToStep(expenditure + finite(kgPerWeek) * KCAL_PER_KG / 7, 50).coerceIn(MIN_TARGET_KCAL, MAX_GOAL_KCAL)

/** Grams of protein a day for [kg] of body weight at [PROTEIN_PER_KG]. */
fun proteinFor(kg: Double): Int = roundKcal(finite(kg) * PROTEIN_PER_KG).coerceIn(1, MAX_GOAL_PROTEIN)

/** The Monday of the week [day] is in, as `2026-11-23`. */
fun mondayOf(day: String): String = weekOf(day).firstOrNull() ?: day

// Week by week

/**
 * A calendar week of the trend, Monday [week] to Sunday: how far the trend moved over it ([kg], negative when it fell),
 * from the end of the week before (the first weight for the first week) to its Sunday, or to the day asked for in the
 * week still running ([partial]). [weighIns]: the weights logged that week.
 */
data class WeekChange(val week: String, val kg: Double, val weighIns: Int, val partial: Boolean)

/**
 * Every week from the one of the first weight to the one of [through], newest first. The trend, not the scale, so one
 * salty dinner does not make a week look like a gain. Empty before the first weight.
 */
fun weeklyChanges(weights: List<WeightEntry>, through: String): List<WeekChange> {
    val trend = trendOf(weights, through)
    val first = trend.firstOrNull() ?: return emptyList()
    val logged = weightsWithin(weights)
    val weeks = mutableListOf<WeekChange>()
    var monday = mondayOf(first.day)
    while (monday <= through) {
        val sunday = plusDays(monday, 6)
        val end = if (sunday < through) sunday else through
        val from = trendAt(trend, plusDays(monday, -1)) ?: first.trend
        val to = trendAt(trend, end) ?: break
        weeks += WeekChange(monday, to - from, logged.count { it.day >= monday && it.day <= end }, partial = sunday > through)
        val next = plusDays(monday, 7)
        if (next <= monday) break
        monday = next
    }
    return weeks.asReversed()
}

/** How far the trend moved from the first weight to its last day, in kilograms; null before a second weight. */
fun totalChange(trend: List<TrendDay>): Double? {
    if (trend.count { it.weight != null } < 2) return null
    return trend.last().trend - trend.first().trend
}
