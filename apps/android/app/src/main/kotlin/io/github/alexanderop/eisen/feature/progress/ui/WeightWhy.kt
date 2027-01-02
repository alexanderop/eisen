package io.github.alexanderop.eisen.feature.progress.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.core.formatNumber
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.PeriodNavigation
import io.github.alexanderop.eisen.core.ui.largeText
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/*
 * The top of Progress › Body: one sentence that says why the weight does what it does, the two bars behind it, the days
 * that cause it and a preview of eating another amount. The numbers come from [weightWhy].
 */

private val OverColor = EisenColors.Heat
private val UnderColor = EisenColors.Rest

private fun dayLabel(day: Long): String = LocalDate.ofEpochDay(day).format(DateTimeFormatter.ofPattern("EEE, MMM d"))
private fun shortLabel(day: Long): String = LocalDate.ofEpochDay(day).format(DateTimeFormatter.ofPattern("MMM d"))
private fun weekdayMark(day: Long): String = LocalDate.ofEpochDay(day).dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault())
private fun near(kcal: Int): String = insightKcalText((kcal / 10.0).roundToInt() * 10)

@Composable
private fun names(days: List<DayOfWeek>): String {
    val locale = LocalLocale.current.platformLocale
    val names = days.map { it.getDisplayName(TextStyle.FULL, locale) }
    return if (names.size < 2) names.joinToString()
    else stringResource(R.string.why_names_and, names.dropLast(1).joinToString(), names.last())
}

@Composable
private fun headline(why: WeightWhy): String = stringResource(when (why.verdict) {
    WhyVerdict.LEARNING -> R.string.why_learning
    WhyVerdict.GAPS -> R.string.why_gaps
    WhyVerdict.FEW_WEIGHTS -> R.string.why_few_weights
    WhyVerdict.IMPLAUSIBLE -> R.string.why_implausible
    WhyVerdict.EVEN -> if (why.pace < 0) R.string.why_even_lose else if (why.pace > 0) R.string.why_even_gain else R.string.why_even
    WhyVerdict.OVER -> R.string.why_over
    WhyVerdict.UNDER -> R.string.why_under
    WhyVerdict.HIDDEN -> R.string.why_hidden
    WhyVerdict.MISMATCH -> R.string.why_mismatch
})

@Composable
private fun explanation(why: WeightWhy, unit: WeightUnit): String {
    val few = why.heavy.size in 1..3
    val jump = why.jump
    return when (why.verdict) {
        WhyVerdict.LEARNING -> stringResource(R.string.why_learning_detail, why.foodDays, why.foodDays + why.daysLeft)
        WhyVerdict.GAPS -> stringResource(R.string.why_gaps_detail, why.foodDays, why.days.size, why.daysLeft)
        WhyVerdict.FEW_WEIGHTS -> stringResource(R.string.why_few_weights_detail, why.weighIns)
        WhyVerdict.IMPLAUSIBLE -> stringResource(R.string.why_implausible_detail)
        WhyVerdict.EVEN -> when {
            few && why.pace < 0 -> stringResource(R.string.why_even_days, near(-why.under), names(why.heavy))
            why.pace == 0.0 -> stringResource(R.string.why_even_good)
            else -> stringResource(R.string.why_even_gap)
        }
        WhyVerdict.OVER -> if (few) stringResource(R.string.why_over_days, names(why.heavy)) else stringResource(R.string.why_over_daily)
        WhyVerdict.UNDER -> stringResource(R.string.why_under_detail)
        WhyVerdict.HIDDEN -> if (jump == null) "" else stringResource(R.string.why_hidden_detail,
            insightWeightText(jump.kg, unit), jump.days, insightKcalText(tissueKcal(jump.kg)))
        WhyVerdict.MISMATCH -> stringResource(R.string.why_mismatch_detail,
            insightWeightChangeText(why.predicted ?: 0.0, unit), insightWeightChangeText(why.change ?: 0.0, unit))
    }
}

@Composable
internal fun WeightWhySection(model: Model, dispatch: (Msg) -> Unit) {
    val why = remember(model.state, today(model), model.zone) { weightWhy(model) }
    val unit = model.settings.unit
    val first = why.days.first().date
    val last = why.days.last().date
    var selected by rememberSaveable(last.toEpochDay()) { mutableLongStateOf(last.toEpochDay()) }
    val scope = rememberCoroutineScope()
    val readout = remember { BringIntoViewRequester() }
    fun show(day: LocalDate) {
        selected = day.toEpochDay()
        scope.launch { readout.bringIntoView() }
    }
    /** The newest of [days], then an older one with each tap, then the newest again. */
    fun next(days: List<LocalDate>) = (days.lastOrNull { it.toEpochDay() < selected } ?: days.lastOrNull())?.let(::show)
    Section {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(headline(why), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
            Text(explanation(why, unit))
            val ate = why.ate
            val burn = why.burn
            if (ate != null && burn != null) {
                EnergyBars(ate, burn, earlier = why.verdict == WhyVerdict.MISMATCH)
                GapLine(why, burn)
                Text(stringResource(if (why.verdict == WhyVerdict.MISMATCH) R.string.why_basis_earlier else R.string.why_basis),
                    color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
                Paces(why, unit)
            }
            if (why.verdict == WhyVerdict.MISMATCH) Causes(why)
            if (why.answered && why.short.isNotEmpty()) Text(
                stringResource(if (why.verdict == WhyVerdict.MISMATCH) R.string.why_short_check else R.string.why_short_note, why.short.size), color = EisenColors.Warn)
            val ask = if (why.verdict == WhyVerdict.GAPS) why.missing else why.short
            if (ask.isNotEmpty()) OutlinedButton(onClick = { next(ask) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(if (why.verdict == WhyVerdict.GAPS) R.string.why_show_missing else R.string.why_show_short))
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = EisenColors.Border)
            Text(stringResource(R.string.why_days_heading), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            Days(why, selected, unit) { selected = it }
            Column(Modifier.bringIntoViewRequester(readout)) {
                PeriodNavigation("day", dayLabel(selected), selected < last.toEpochDay(), { selected += it },
                    previousEnabled = selected > first.toEpochDay(),
                    previousLabel = stringResource(R.string.why_previous_day), nextLabel = stringResource(R.string.why_next_day))
                DayReadout(why, selected, unit, dispatch)
            }
            if (burn != null && why.verdict != WhyVerdict.MISMATCH) {
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = EisenColors.Border)
                TypicalWeek(why)
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = EisenColors.Border)
                WhatIf(model, why, burn, unit)
            }
        }
    }
}

/** Both bars on one scale. The part that differs is coloured, so the gap is seen before it is read. */
@Composable
private fun EnergyBars(ate: Int, burn: Int, earlier: Boolean) {
    val most = maxOf(ate, burn, 1).toFloat()
    val eatLabel = stringResource(R.string.why_you_eat)
    val burnLabel = stringResource(if (earlier) R.string.why_you_burned else R.string.why_you_burn)
    Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        EnergyBar(eatLabel, ate, most) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(minOf(ate, burn) / most).background(EisenColors.Foreground))
            if (ate > burn) Box(Modifier.fillMaxHeight().fillMaxWidth().background(OverColor))
            else if (ate < burn) Box(Modifier.fillMaxHeight().fillMaxWidth().background(UnderColor.copy(alpha = .45f)))
        }
        EnergyBar(burnLabel, burn, most) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(burn / most).background(EisenColors.MutedForeground))
        }
    }
}

@Composable
private fun EnergyBar(label: String, kcal: Int, most: Float, bar: @Composable () -> Unit) {
    val value = near(kcal)
    val line = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "$label: $value kcal" }
    val track: @Composable (Modifier) -> Unit = { modifier ->
        Row(modifier.height(24.dp).clip(RoundedCornerShape(6.dp))) { bar() }
    }
    if (largeText()) Column(line, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(label, Modifier.weight(1f))
            Text(value, fontWeight = FontWeight.Bold)
        }
        track(Modifier.fillMaxWidth())
    } else Row(line, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, Modifier.width(92.dp))
        track(Modifier.weight(1f))
        Text(value, Modifier.width(48.dp), fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
    }
}

@Composable
private fun GapLine(why: WeightWhy, burn: Int) {
    val gap = why.gap ?: return
    val earlier = why.verdict == WhyVerdict.MISMATCH
    Text(
        when {
            earlier -> stringResource(if (gap > 0) R.string.why_gap_more_before else R.string.why_gap_less_before, near(abs(gap)))
            abs(gap) < 100 -> stringResource(R.string.why_gap_none)
            gap > 0 -> stringResource(R.string.why_gap_more, near(gap))
            else -> stringResource(R.string.why_gap_less, near(-gap))
        },
        style = MaterialTheme.typography.titleMedium,
    )
    val needed = why.needed ?: return
    val amount = insightKcalText(abs(needed))
    Text(stringResource(if (needed < 0) R.string.why_needed_less else R.string.why_needed_more, amount, near(burn + gap + needed)))
}

/** What the food says, what the trend did and what the goal asks, as the same number: a change a week. */
@Composable
private fun Paces(why: WeightWhy, unit: WeightUnit) {
    val change = why.change ?: return
    val predicted = why.predicted
    val cells = listOfNotNull(
        predicted?.let { Triple(stringResource(R.string.why_food_predicts), insightWeightChangeText(it, unit), EisenColors.Foreground) },
        Triple(stringResource(R.string.why_trend_shows), insightWeightChangeText(change, unit),
            if (why.verdict == WhyVerdict.MISMATCH) EisenColors.Warn else EisenColors.Foreground),
        Triple(stringResource(R.string.why_your_goal), if (why.pace == 0.0) stringResource(R.string.why_goal_keep) else insightWeightChangeText(why.pace, unit), EisenColors.Foreground),
    )
    Column(Modifier.padding(top = 8.dp)) {
        HorizontalDivider(color = EisenColors.Border)
        if (largeText()) Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((label, value, color) in cells) Value(label, value, color)
        } else Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((label, value, color) in cells) Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                Text(label, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
                Text(value, color = color, style = MaterialTheme.typography.titleLarge)
            }
        }
        HorizontalDivider(color = EisenColors.Border)
        Text(stringResource(if (why.late) R.string.why_per_week_late else R.string.why_per_week), Modifier.padding(top = 6.dp),
            color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun Value(label: String, value: String, color: Color = EisenColors.Foreground, swatch: Color? = null) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (swatch != null) Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(swatch))
        Text(label, Modifier.weight(1f))
        Text(value, color = color, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
    }
}

/** The app cannot tell these apart, so it lists them and starts with the one the lifter can check. */
@Composable
private fun Causes(why: WeightWhy) {
    val lighter = (why.change ?: 0.0) < (why.predicted ?: 0.0)
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.why_causes), style = MaterialTheme.typography.titleMedium)
        val causes = if (lighter) listOf(R.string.why_cause_over_logged, R.string.why_cause_burn_up, R.string.why_cause_water_down)
            else listOf(R.string.why_cause_missing_food, R.string.why_cause_burn_down, R.string.why_cause_water_up)
        for (cause in causes) Text("• " + stringResource(cause))
        Text(stringResource(R.string.why_causes_unknown), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun Days(why: WeightWhy, selected: Long, unit: WeightUnit, select: (Long) -> Unit) {
    val muted = EisenColors.MutedForeground
    val primary = EisenColors.Primary
    val times = remember(why) { why.days.map { it.date.toEpochDay() } }
    val scaleName = stringResource(R.string.insights_scale)
    val trendName = stringResource(R.string.insights_trend)
    val foodName = stringResource(R.string.insights_intake)
    val weight = remember(why, unit, primary, scaleName, trendName) {
        fun points(value: (InsightDay) -> Double?) = why.days.mapNotNull { day -> value(day)?.let { ChartPoint(day.date.toEpochDay(), insightWeightIn(it, unit)) } }
        listOf(ChartSeries("scale", scaleName, muted, points { it.scale }, dots = true), ChartSeries("trend", trendName, primary, points { it.trend }))
    }
    val food = remember(why, foodName) {
        val burn = why.burn ?: 0
        val doubtful = why.short.toSet()
        fun bars(id: String, color: Color, keep: (InsightDay, Int) -> Boolean) = ChartSeries(id, foodName, color,
            why.days.mapNotNull { day -> day.kcal?.minus(burn)?.takeIf { keep(day, it) }?.let { ChartPoint(day.date.toEpochDay(), it.toDouble()) } }, bars = true)
        if (why.burn == null) listOf(bars("food", muted) { _, _ -> true })
        else listOf(
            bars("over", OverColor) { day, gap -> gap > 0 && day.date !in doubtful },
            bars("under", UnderColor) { day, gap -> gap <= 0 && day.date !in doubtful },
            bars("short", EisenColors.Warn) { day, _ -> day.date in doubtful },
        ).filter { it.points.isNotEmpty() }
    }
    val detail = dayText(why, selected, unit)
    if (weight.any { it.points.isNotEmpty() }) {
        Text(stringResource(R.string.why_weight_legend), color = muted, style = MaterialTheme.typography.bodySmall)
        TimeChart(weight, selected, { it?.let(select) }, ::formatNumber, ::shortLabel, stringResource(R.string.why_weight_chart),
            axisTimes = times, activeDescription = detail, timeMark = ::weekdayMark)
    }
    if (food.any { it.points.isNotEmpty() }) {
        Text(stringResource(if (why.burn == null) R.string.why_food_legend_plain else if (food.any { it.id == "short" }) R.string.why_food_legend_short else R.string.why_food_legend),
            color = muted, style = MaterialTheme.typography.bodySmall)
        TimeChart(food, selected, { it?.let(select) }, { signedKcal(it.roundToInt()).takeIf { why.burn != null } ?: insightKcalText(it.roundToInt()) }, ::shortLabel,
            stringResource(R.string.why_food_chart), axisTimes = times, zeroBased = true, activeDescription = detail, timeMark = ::weekdayMark)
    }
}

@Composable
private fun dayText(why: WeightWhy, selected: Long, unit: WeightUnit): String {
    val day = why.days.first { it.date.toEpochDay() == selected }
    val kcal = day.kcal
    val burn = why.burn
    val food = when {
        kcal == null -> stringResource(R.string.why_no_food)
        burn == null -> "${insightKcalText(kcal)} kcal"
        kcal > burn -> stringResource(R.string.why_day_over, insightKcalText(kcal), near(kcal - burn))
        else -> stringResource(R.string.why_day_under, insightKcalText(kcal), near(burn - kcal))
    }
    return listOfNotNull(food, day.scale?.let { insightWeightText(it, unit) }).joinToString(" · ")
}

@Composable
private fun DayReadout(why: WeightWhy, selected: Long, unit: WeightUnit, dispatch: (Msg) -> Unit) {
    val day = LocalDate.ofEpochDay(selected)
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
        Text(dayText(why, selected, unit), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, fontWeight = FontWeight.Bold)
        TextButton(onClick = { dispatch(Msg.Food.OpenDay(day.toString())) }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.why_open_day))
        }
    }
}

@Composable
private fun TypicalWeek(why: WeightWhy) {
    Text(stringResource(R.string.why_week_heading), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
    val over = if (why.heavy.size in 1..3) stringResource(R.string.why_week_over_days, names(why.heavy)) else stringResource(R.string.why_week_over)
    Value(stringResource(R.string.why_week_under), "${signedKcal(why.under)} kcal", swatch = UnderColor)
    Value(over, "${signedKcal(why.over)} kcal", swatch = OverColor)
    Value(stringResource(R.string.why_week_left), "${signedKcal(why.under + why.over)} kcal")
    Text(stringResource(R.string.why_week_rule), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
}

/** A preview: it never touches the calorie goal. */
@Composable
private fun WhatIf(model: Model, why: WeightWhy, burn: Int, unit: WeightUnit) {
    val range = whatIfRange(burn)
    var kcal by rememberSaveable { mutableIntStateOf(whatIfStart(model, burn)) }
    val shown = kcal.coerceIn(range.first, range.last)
    val pace = whatIfPace(shown, burn)
    val amount = stringResource(R.string.why_if_amount, insightKcalText(shown))
    val change = stringResource(R.string.why_if_pace, insightWeightChangeText(pace, unit))
    val name = stringResource(R.string.why_if_slider)
    Text(stringResource(R.string.why_if_heading), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
    Slider(
        value = shown.toFloat(),
        onValueChange = { kcal = (it / WHAT_IF_STEP).roundToInt() * WHAT_IF_STEP },
        valueRange = range.first.toFloat()..range.last.toFloat(),
        steps = (range.last - range.first) / WHAT_IF_STEP - 1,
        colors = SliderDefaults.colors(thumbColor = EisenColors.Primary, activeTrackColor = EisenColors.Primary,
            inactiveTrackColor = EisenColors.Border, activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent),
        modifier = Modifier.semantics { contentDescription = name; stateDescription = "$amount, $change" },
    )
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(amount, style = MaterialTheme.typography.titleMedium)
        Text(change, style = MaterialTheme.typography.titleMedium)
    }
    why.trend?.let { trend ->
        val day = LocalDate.parse(today(model)).plusDays(WHAT_IF_DAYS).toEpochDay()
        Text(stringResource(R.string.why_if_result, insightWeightText(trend + pace * WHAT_IF_DAYS / 7, unit), shortLabel(day), insightWeightText(trend, unit)))
    }
    Text(stringResource(R.string.why_if_note), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
}
