package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.feature.food.EXPENDITURE_DAYS
import io.github.alexanderop.eisen.feature.food.Estimate
import io.github.alexanderop.eisen.feature.food.EstimateNote
import io.github.alexanderop.eisen.feature.food.GoalDirection
import io.github.alexanderop.eisen.feature.food.KCAL_PER_KG
import io.github.alexanderop.eisen.feature.food.MIN_EXPENDITURE_DAYS
import io.github.alexanderop.eisen.feature.food.MIN_TARGET_KCAL
import io.github.alexanderop.eisen.feature.food.TREND_SMOOTHING
import io.github.alexanderop.eisen.feature.food.TrendDay
import io.github.alexanderop.eisen.feature.food.estimate
import io.github.alexanderop.eisen.feature.food.roundToStep
import io.github.alexanderop.eisen.feature.food.signedPace
import io.github.alexanderop.eisen.feature.food.trendAt
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.abs

/*
 * Why the weight does what it does: one answer from the three weeks up to yesterday. What is eaten against what is
 * burned explains the trend; the burn of the three weeks before checks the food log. Weights in kilograms. Pure.
 */

enum class WhyVerdict {
    /** Not enough logged days since the lifter started. */
    LEARNING,

    /** Started long enough ago, but too many days have no food. */
    GAPS,

    /** Enough food, too few weigh-ins. */
    FEW_WEIGHTS,

    /** The log and the weight give a burn no body has. */
    IMPLAUSIBLE,

    /** The trend holds. */
    EVEN,
    OVER,
    UNDER,

    /** The trend falls while the last readings jumped up. */
    HIDDEN,

    /** The trend does not do what the food and the earlier burn say it should. */
    MISMATCH,
}

/** The scale rose by [kg] in [days] days. */
data class ScaleJump(val kg: Double, val days: Int)

/**
 * [ate] and [burn] are averages a day. [burn] comes from the same three weeks, so it always agrees with the trend;
 * only a [WhyVerdict.MISMATCH] shows the burn of the three weeks before, the one the food was checked against.
 * [change] and [predicted] are kilograms of trend a week; [predicted] is null without that earlier burn. [late]: the
 * trend needs more weeks to show all of what the food does. [needed]: what to change a day for the goal pace, with its sign.
 * [under] and [over] add up the days below and above the burn, for a week. [short]: days with less than half
 * the food of a usual day. Something may be missing there, which makes the burn read too low, so no amount to eat is
 * given from it.
 */
data class WeightWhy(
    val verdict: WhyVerdict,
    val days: List<InsightDay>,
    val foodDays: Int,
    val weighIns: Int,
    val direction: GoalDirection,
    val pace: Double,
    val trend: Double? = null,
    val ate: Int? = null,
    val burn: Int? = null,
    val change: Double? = null,
    val predicted: Double? = null,
    val late: Boolean = false,
    val needed: Int? = null,
    val heavy: List<DayOfWeek> = emptyList(),
    val under: Int = 0,
    val over: Int = 0,
    val jump: ScaleJump? = null,
    val short: List<LocalDate> = emptyList(),
    val missing: List<LocalDate> = emptyList(),
) {
    /** What is eaten above (or below) what is burned, a day. */
    val gap: Int? get() = if (ate != null && burn != null) ate - burn else null
    /** The answer rests on a burn: the bars, the week's sum and the preview have something to say. */
    val answered: Boolean get() = burn != null
    val daysLeft: Int get() = (MIN_EXPENDITURE_DAYS - foodDays).coerceAtLeast(0)
}

/** A trend that moves less than this a week holds: a tenth is the smallest change the screen shows. */
private const val HOLDS_KG = 0.1

/** How far the trend may be from what the food says before the log is questioned, in kilograms a week (275 kcal a day). */
private const val MISMATCH_KG = 0.25

/** A weekday this far over the burn on average carries the surplus. */
private const val HEAVY_KCAL = 150

/** A reading this far above one of the days before, and this far above the trend, is a jump. During a loss the trend runs above the scale already. */
private const val JUMP_KG = 0.7
private const val ABOVE_TREND_KG = 0.3
private const val JUMP_DAYS = 4L

private fun kgAWeek(kcal: Double): Double = kcal * 7 / KCAL_PER_KG

/**
 * What the trend would do a week if [days] were eaten against [burn]. The trend follows a change slowly, and only on
 * days with a weigh-in, so the food is sent through the same smoothing. Without it every new diet would look like a
 * wrong food log for its first weeks. [start] is the trend before the first day and [slope] its kilograms a day then:
 * a trend in motion runs (1 − s) / s weigh-ins behind the scale.
 */
private fun predictedTrend(days: List<InsightDay>, ate: Double, burn: Int, start: Double, slope: Double, daysPerWeighIn: Double): Double {
    var weight = start + slope * daysPerWeighIn * (1 - TREND_SMOOTHING) / TREND_SMOOTHING
    var trend = start
    for (day in days) {
        weight += ((day.kcal?.toDouble() ?: ate) - burn) / KCAL_PER_KG
        if (day.scale != null) trend += TREND_SMOOTHING * (weight - trend)
    }
    return (trend - start) * 7 / days.size
}

/** A jump of the newest reading, when it is from today or yesterday. */
private fun scaleJump(readings: List<TrendDay>, today: LocalDate): ScaleJump? {
    val last = readings.lastOrNull { it.weight != null } ?: return null
    val at = LocalDate.parse(last.day)
    val kg = last.weight ?: return null
    if (at < today.minusDays(1) || kg - last.trend < ABOVE_TREND_KG) return null
    val from = (at.minusDays(JUMP_DAYS)).toString()
    val low = readings.filter { it.weight != null && it.day >= from && it.day < last.day }.minByOrNull { it.weight ?: kg } ?: return null
    val rise = kg - (low.weight ?: return null)
    return if (rise < JUMP_KG) null else ScaleJump(rise, (at.toEpochDay() - LocalDate.parse(low.day).toEpochDay()).toInt())
}

private fun disagree(predicted: Double, change: Double): Boolean =
    abs(predicted - change) > MISMATCH_KG || (predicted * change < 0 && minOf(abs(predicted), abs(change)) >= HOLDS_KG)

fun weightWhy(model: Model): WeightWhy {
    val now = LocalDate.parse(today(model))
    val last = now.minusDays(1)
    val first = last.minusDays(EXPENDITURE_DAYS - 1L)
    val days = weightInsightDays(model, first, last)
    val eaten = days.mapNotNull { day -> day.kcal?.let { day to it } }
    val readings = trendToday(model)
    val goal = model.state.weightGoal
    val own = burnNow(model)
    val usual = eaten.map { it.second }.sorted().let { if (it.isEmpty()) 0 else it[it.size / 2] }
    val short = eaten.filter { it.second < usual / 2 }.map { it.first.date }
    val started = (model.state.foodLog.map { it.day } + model.state.weights.map { it.day }).minOrNull()
    val base = WeightWhy(
        WhyVerdict.LEARNING, days, eaten.size, days.count { it.scale != null }, goal.direction, signedPace(goal), readings.lastOrNull()?.trend,
        missing = if (started == null) emptyList() else days.filter { it.kcal == null && it.date.toString() >= started }.map { it.date },
        short = short,
    )
    if (own !is Estimate.Ready) return when {
        base.foodDays >= MIN_EXPENDITURE_DAYS -> base.copy(verdict = WhyVerdict.FEW_WEIGHTS)
        started != null && started <= first.toString() && eaten.isNotEmpty() -> base.copy(verdict = WhyVerdict.GAPS)
        else -> base
    }
    when (own.note) {
        EstimateNote.FEW_WEIGHTS -> return base.copy(verdict = WhyVerdict.FEW_WEIGHTS)
        EstimateNote.CLAMPED -> return base.copy(verdict = WhyVerdict.IMPLAUSIBLE)
        null -> Unit
    }
    val before = first.minusDays(1).toString()
    val earlier = (estimate(model.state.foodLog, model.state.weights, before) as? Estimate.Ready)
        ?.takeIf { it.note == null && it.span == EXPENDITURE_DAYS && it.days >= 18 }
    val start = trendAt(readings, before)
    val predicted = if (earlier == null || start == null) null
        else predictedTrend(days, own.intake.toDouble(), earlier.kcal, start, earlier.kgPerWeek / 7, earlier.span.toDouble() / earlier.weighIns)
    val change = own.kgPerWeek
    val mismatch = predicted != null && disagree(predicted, change)
    val burn = if (mismatch && earlier != null) earlier.kcal else own.kcal
    val jump = scaleJump(readings, now)
    val verdict = when {
        mismatch -> WhyVerdict.MISMATCH
        jump != null && change <= -HOLDS_KG -> WhyVerdict.HIDDEN
        abs(change) < HOLDS_KG -> WhyVerdict.EVEN
        change < 0 -> WhyVerdict.UNDER
        else -> WhyVerdict.OVER
    }
    val target = roundToStep(own.kcal + base.pace * KCAL_PER_KG / 7, 10)
    val needed = roundToStep((target - own.intake).toDouble(), 10)
    return base.copy(
        verdict = verdict, ate = own.intake, burn = burn, change = change, predicted = predicted,
        late = predicted != null && abs(kgAWeek((own.intake - burn).toDouble()) - predicted) >= HOLDS_KG,
        needed = needed.takeIf { !mismatch && short.isEmpty() && verdict != WhyVerdict.HIDDEN && abs(it) >= 100 && target >= MIN_TARGET_KCAL },
        heavy = if (short.isNotEmpty()) emptyList() else DayOfWeek.entries.filter { weekday ->
            val sums = eaten.filter { it.first.date.dayOfWeek == weekday }.map { it.second }
            sums.isNotEmpty() && sums.average() >= burn + HEAVY_KCAL
        },
        under = roundToStep(eaten.sumOf { minOf(0, it.second - burn) } * 7.0 / eaten.size, 10),
        over = roundToStep(eaten.sumOf { maxOf(0, it.second - burn) } * 7.0 / eaten.size, 10),
        jump = jump,
    )
}

// The preview under it: nothing of it is saved.

const val WHAT_IF_STEP = 50
const val WHAT_IF_DAYS = 28L

/** The preview's slider goes from the lowest target the app offers to well past the burn. */
fun whatIfRange(burn: Int): IntRange = MIN_TARGET_KCAL..maxOf(3_500, roundToStep(burn + 500.0, WHAT_IF_STEP))

/** Eating [kcal] a day against [burn]: kilograms a week. */
fun whatIfPace(kcal: Int, burn: Int): Double = kgAWeek((kcal - burn).toDouble())

/** The preview starts at the calorie goal, or at what is burned without one. */
fun whatIfStart(model: Model, burn: Int): Int {
    val range = whatIfRange(burn)
    return roundToStep((model.state.foodGoal.kcal ?: burn).toDouble(), WHAT_IF_STEP).coerceIn(range.first, range.last)
}

/** About how much a rise of [kg] in body tissue takes, to a hundred kcal. */
fun tissueKcal(kg: Double): Int = roundToStep(kg * KCAL_PER_KG, 100)
