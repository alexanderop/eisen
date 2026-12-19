package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.feature.food.EXPENDITURE_DAYS
import io.github.alexanderop.eisen.feature.food.Estimate
import io.github.alexanderop.eisen.feature.food.EstimateNote
import io.github.alexanderop.eisen.feature.food.FEW_WEIGH_INS
import io.github.alexanderop.eisen.feature.food.KCAL_PER_KG
import io.github.alexanderop.eisen.feature.food.MAX_EXPENDITURE
import io.github.alexanderop.eisen.feature.food.MIN_EXPENDITURE
import io.github.alexanderop.eisen.feature.food.bodyFrom
import io.github.alexanderop.eisen.feature.food.bodyIn
import io.github.alexanderop.eisen.feature.food.bodyText
import io.github.alexanderop.eisen.feature.food.changeText
import io.github.alexanderop.eisen.feature.food.dayBefore
import io.github.alexanderop.eisen.feature.food.entriesOf
import io.github.alexanderop.eisen.feature.food.expenditureOf
import io.github.alexanderop.eisen.feature.food.kcalText
import io.github.alexanderop.eisen.feature.food.plusDays
import io.github.alexanderop.eisen.feature.food.round1
import io.github.alexanderop.eisen.feature.food.roundKcal
import io.github.alexanderop.eisen.feature.food.roundToStep
import io.github.alexanderop.eisen.feature.food.weightOf
import kotlin.math.abs

/*
 * What the lifter burns, explained: never a number alone. The sum it is (what was eaten plus what the body gave up, or
 * minus what it stored), what it rests on, the days still missing while it learns, the explainer's two sliders, and why
 * the weekly check-in's number moved. Pure, so a screen and a test read the same; weights in the unit of the settings.
 */

/** A part of the sum under this many kcal a day reads as none: the weight held. */
const val STEADY_BURN_KCAL = 10

/** How far the estimate can be trusted, as the chip beside it says. */
enum class BurnQuality(val label: String) {
    SOLID("Solid estimate"),
    FEW_WEIGHTS("Few weigh-ins"),
}

/**
 * What the lifter burns as a sum: [ate] a day on average plus [body] (what the body gave up a day; negative: what was
 * stored) is [kcal]. [sentence] says it in words, [logged] and [weighIns] what it rests on.
 */
data class BurnSum(
    val kcal: Int,
    val ate: Int,
    val body: Int,
    val sentence: String,
    val logged: String,
    val weighIns: String,
    val quality: BurnQuality,
    val note: String?,
) {
    /** The middle term of the sum, as its label and its number: "From your body" "+220", "Stored" "−150", "Weight held" "0". */
    val bodyLabel: String get() = when {
        body >= STEADY_BURN_KCAL -> "From your body"
        body <= -STEADY_BURN_KCAL -> "Stored"
        else -> "Weight held"
    }
    val bodyText: String get() = signedKcal(body)

    /** What TalkBack reads for the sum. */
    val label: String get() = "You burn ${kcalText(kcal)} kcal a day: you ate ${kcalText(ate)}, ${bodyLabel.lowercase()} ${signedKcal(body)}."
}

/** "+220", "−150", "0": kcal with their sign. */
fun signedKcal(kcal: Int): String = when {
    kcal > 0 -> "+${kcalText(kcal)}"
    kcal < 0 -> "−${kcalText(-kcal)}"
    else -> "0"
}

/** "3 weeks" for a span of whole weeks, else "16 days". */
private fun spanText(days: Int): String = if (days > 0 && days % 7 == 0) counted(days / 7, "week") else counted(days, "day")

/** What the burn is worked out over, beside its title: "last 21 days"; nothing while it learns. */
fun burnSpanText(burn: Estimate): String = (burn as? Estimate.Ready)?.let { "last ${counted(it.span, "day")}" }.orEmpty()

/** "0.6 kg", or "a little" for a change the unit's tenth rounds away. */
private fun amountText(kg: Double, unit: WeightUnit): String = if (round1(bodyIn(abs(kg), unit)) < 0.1) "a little" else bodyText(abs(kg), unit)

/**
 * [burn] as a sum, or null when it was cut to its range ([EstimateNote.CLAMPED]): then eaten and burnt are not a sum
 * that says anything, and the note asks the lifter to look at the log instead.
 */
fun burnSum(burn: Estimate.Ready, unit: WeightUnit): BurnSum? {
    if (burn.note == EstimateNote.CLAMPED) return null
    val body = burn.kcal - burn.intake
    val change = burn.kgPerWeek * burn.span / 7
    val over = spanText(burn.span)
    val sentence = when {
        body >= STEADY_BURN_KCAL ->
            "Your trend dropped ${amountText(change, unit)} in $over. That's about ${kcalText(body)} kcal a day your body covered on top of what you ate."
        body <= -STEADY_BURN_KCAL ->
            "Your trend rose ${amountText(change, unit)} in $over. That's about ${kcalText(-body)} kcal a day you stored instead of burning."
        else -> "Your trend held over $over, so you burn about what you eat."
    }
    return BurnSum(
        kcal = burn.kcal,
        ate = burn.intake,
        body = body,
        sentence = sentence,
        logged = "${burn.days} of ${counted(burn.span, "day")} logged",
        weighIns = counted(burn.weighIns, "weigh-in"),
        quality = if (burn.note == EstimateNote.FEW_WEIGHTS) BurnQuality.FEW_WEIGHTS else BurnQuality.SOLID,
        note = noteText(burn.note),
    )
}

/** A day of the strip while the estimate learns: food logged on it, a weight logged on it. */
data class LearningDay(val day: String, val food: Boolean, val weighed: Boolean)

/**
 * While the estimate learns: [days] of [needed] logged days, what is [left] to do, the last [EXPENDITURE_DAYS] days up to
 * yesterday as a strip, and the [weighIns] over them against the [FEW_WEIGH_INS] that make the number steady.
 */
data class BurnLearning(
    val days: Int,
    val needed: Int,
    val left: String,
    val recent: List<LearningDay>,
    val weighIns: Int,
    val foodLine: String,
    val weightLine: String,
) {
    val enoughWeights: Boolean get() = weighIns >= FEW_WEIGH_INS
    val fraction: Float get() = if (needed <= 0) 1f else (days.toFloat() / needed).coerceIn(0f, 1f)
}

fun burnLearning(model: Model, burn: Estimate.Learning): BurnLearning {
    val end = dayBefore(today(model))
    val recent = (EXPENDITURE_DAYS - 1 downTo 0).map { back ->
        val day = plusDays(end, -back.toLong())
        LearningDay(day, entriesOf(model.state.foodLog, day).isNotEmpty(), weightOf(model.state.weights, day) != null)
    }
    val weighIns = recent.count { it.weighed }
    val missing = (burn.needed - burn.days).coerceAtLeast(1)
    return BurnLearning(
        days = burn.days,
        needed = burn.needed,
        left = "${counted(missing, "more day")} with food logged and you'll see your burn.",
        recent = recent,
        weighIns = weighIns,
        foodLine = "${burn.days} done. Whole days only.",
        weightLine = if (weighIns >= FEW_WEIGH_INS) "$weighIns so far." else "$weighIns so far. Fewer works, but the number is shakier.",
    )
}

// The explainer's two sliders

/** The explainer's intake slider: from, to and its step, kcal a day. */
const val TRY_MIN_KCAL = 1_500
const val TRY_MAX_KCAL = 3_500
const val TRY_STEP_KCAL = 50

/** The explainer's weight slider goes this far either way, in kilograms over the window. */
const val TRY_MAX_KG = 2.0

/** Where the explainer starts without an estimate: a common day and a slow loss. */
const val TRY_START_KCAL = 2_400
const val TRY_START_KG = -0.6

/** How far the weight slider goes either way in [unit], to a tenth: 2 kg, 4.4 lb. */
fun tryMaxChange(unit: WeightUnit): Double = round1(bodyIn(TRY_MAX_KG, unit))

/** The explainer's sum for [intake] kcal a day while the trend moved [change] (in [unit]) over the window. */
data class BurnTry(val intake: Int, val change: Double, val kcal: Int, val body: Int, val changeText: String, val sentence: String)

fun burnTry(intake: Int, change: Double, unit: WeightUnit): BurnTry {
    val most = tryMaxChange(unit)
    val eaten = intake.coerceIn(TRY_MIN_KCAL, TRY_MAX_KCAL)
    val moved = round1(change.coerceIn(-most, most))
    val kg = bodyFrom(moved, unit)
    val kcal = roundToStep(expenditureOf(eaten.toDouble(), kg / EXPENDITURE_DAYS), 10).coerceIn(MIN_EXPENDITURE, MAX_EXPENDITURE)
    val body = kcal - eaten
    val sentence = when {
        body >= STEADY_BURN_KCAL -> "You lost ${amountText(kg, unit)}, so your body covered about ${kcalText(body)} kcal a day on top of what you ate."
        body <= -STEADY_BURN_KCAL -> "You gained ${amountText(kg, unit)}, so about ${kcalText(-body)} kcal a day went into storage instead of being burned."
        else -> "Your weight held, so what you ate is what you burn."
    }
    return BurnTry(eaten, moved, kcal, body, if (abs(moved) < 0.05) "flat" else changeText(kg, unit), sentence)
}

/** Where the explainer's sliders start: the lifter's own numbers when there is an estimate, else a common example. */
fun burnTryStart(burn: Estimate, unit: WeightUnit): Pair<Int, Double> = when (burn) {
    is Estimate.Ready -> roundToStep(burn.intake.toDouble(), TRY_STEP_KCAL).coerceIn(TRY_MIN_KCAL, TRY_MAX_KCAL) to
        round1(bodyIn(burn.kgPerWeek * EXPENDITURE_DAYS / 7, unit)).coerceIn(-tryMaxChange(unit), tryMaxChange(unit))
    is Estimate.Learning -> TRY_START_KCAL to round1(bodyIn(TRY_START_KG, unit))
}

// Why the check-in's number moved

/** A line of the check-in's "why": what moved, from what to what, and what it added to the burn. */
data class WhyRow(val title: String, val detail: String, val change: String)

/**
 * The weekly check-in as the card shows it: a [headline], last week's burn [before] and [now], why it moved (or, the
 * first time, the [sum] it is), and the [target] for the goal's pace against what it [was], with the [math] behind it.
 */
data class CheckInView(
    val headline: String,
    val before: String?,
    val now: String,
    val why: List<WhyRow>,
    val sum: BurnSum?,
    val paceTitle: String,
    val was: String?,
    val target: String,
    val math: String,
)

fun checkInView(offer: CheckInOffer, unit: WeightUnit): CheckInView {
    val burn = offer.burn
    val before = offer.before?.takeIf { it.note != EstimateNote.CLAMPED && burn?.note != EstimateNote.CLAMPED }
    val now = offer.expenditure
    val headline = when {
        before == null -> "You burn about ${kcalText(now)} kcal a day"
        now - before.kcal >= STEADY_BURN_KCAL -> "Your burn went up ${kcalText(now - before.kcal)} kcal"
        before.kcal - now >= STEADY_BURN_KCAL -> "Your burn went down ${kcalText(before.kcal - now)} kcal"
        else -> "Your burn held at ${kcalText(now)} kcal"
    }
    val why = if (before == null || burn == null) emptyList() else listOf(
        WhyRow("What you ate", "${kcalText(before.intake)} → ${kcalText(burn.intake)} a day", signedKcal(burn.intake - before.intake)),
        WhyRow(
            "Your weight",
            if (before.span == burn.span) {
                "trend ${changeText(before.kgPerWeek * before.span / 7, unit)} → ${changeText(burn.kgPerWeek * burn.span / 7, unit)} over ${spanText(burn.span)}"
            } else {
                "trend ${changeText(before.kgPerWeek, unit)} → ${changeText(burn.kgPerWeek, unit)} a week"
            },
            signedKcal((burn.kcal - burn.intake) - (before.kcal - before.intake)),
        ),
    )
    val pace = offer.pace
    val paceKcal = roundKcal(abs(pace) * KCAL_PER_KG / 7)
    val paceTitle = when {
        pace < 0 -> "To lose ${bodyText(-pace, unit)} a week"
        pace > 0 -> "To gain ${bodyText(pace, unit)} a week"
        else -> "To keep your weight"
    }
    val terms = when {
        pace < 0 -> "${kcalText(now)} burn − ${kcalText(paceKcal)} for your pace"
        pace > 0 -> "${kcalText(now)} burn + ${kcalText(paceKcal)} for your pace"
        else -> "Your burn of ${kcalText(now)}"
    }
    val limited = offer.target != roundToStep(now + pace * KCAL_PER_KG / 7, 50)
    return CheckInView(
        headline = headline,
        before = before?.let { kcalText(it.kcal) },
        now = kcalText(now),
        why = why,
        sum = if (before == null) burn?.let { burnSum(it, unit) } else null,
        paceTitle = paceTitle,
        was = offer.was?.let(::kcalText),
        target = kcalText(offer.target),
        math = if (limited) "$terms, kept within the goal's limits." else "$terms, to the nearest 50.",
    )
}
