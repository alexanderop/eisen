package io.github.alexanderop.eisen.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.app.elm.BodyWidget as BodyFacts
import io.github.alexanderop.eisen.app.elm.NutritionWidget as NutritionFacts
import io.github.alexanderop.eisen.app.elm.WeekWidget
import io.github.alexanderop.eisen.app.elm.WellnessWidgets
import io.github.alexanderop.eisen.app.elm.wellnessWidgetContent
import io.github.alexanderop.eisen.app.runtime.Eisen
import io.github.alexanderop.eisen.app.runtime.StorageStatus
import io.github.alexanderop.eisen.feature.food.bodyText
import io.github.alexanderop.eisen.feature.food.changeText
import io.github.alexanderop.eisen.feature.home.platform.WellnessDestination
import io.github.alexanderop.eisen.feature.home.platform.WellnessWidgetLaunch
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.format.TextStyle
import kotlin.math.abs
import kotlin.math.min

/** Android keeps the concrete class names for placed widgets. All three share only the rendering plumbing. */
class NutritionWidget : WellnessWidget(WellnessDestination.ADD_FOOD)
class BodyWidget : WellnessWidget(WellnessDestination.BODY)
class WeeklyGoalsWidget : WellnessWidget(WellnessDestination.WEEK)

abstract class WellnessWidget(private val destination: WellnessDestination) : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        Eisen.begin(context)
        Eisen.afterOpen {
            try {
                if (Eisen.storageStatus is StorageStatus.ReadFailed) return@afterOpen
                // A launcher update can happen after midnight while Eisen is not open. Read the
                // clock here at the process entry point; the projection remains a pure function.
                val content = wellnessWidgetContent(Eisen.model.copy(now = System.currentTimeMillis(), zone = ZoneId.systemDefault()))
                for (id in ids) updateSized(context, manager, id) { wellnessViews(context, destination, content, it) }
            } finally {
                pending?.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, newOptions: Bundle) =
        onUpdate(context, manager, intArrayOf(id))

    companion object {
        fun updateAll(context: Context, content: WellnessWidgets) {
            val manager = context.getSystemService(AppWidgetManager::class.java) ?: return
            val providers = listOf(
                NutritionWidget::class.java to WellnessDestination.ADD_FOOD,
                BodyWidget::class.java to WellnessDestination.BODY,
                WeeklyGoalsWidget::class.java to WellnessDestination.WEEK,
            )
            for ((provider, destination) in providers) {
                for (id in manager.getAppWidgetIds(ComponentName(context, provider))) {
                    updateSized(context, manager, id) { wellnessViews(context, destination, content, it) }
                }
            }
        }
    }
}

/** The widget that opens [destination], drawn for one size. */
internal fun wellnessViews(context: Context, destination: WellnessDestination, snapshot: WellnessWidgets, size: SizeF): RemoteViews {
    fun pen(layout: Int) = WidgetPen(context, layout, snapshot.accent)
    val shape = shapeOf(context, size)
    return when (destination) {
        WellnessDestination.ADD_FOOD, WellnessDestination.FOOD -> when (shape) {
            WidgetShape.FULL -> nutritionFull(context, pen(R.layout.widget_nutrition), snapshot.nutrition, size)
            WidgetShape.MEDIUM -> nutritionMedium(context, pen(R.layout.widget_ring), snapshot.nutrition, size)
            WidgetShape.SIMPLE -> nutritionSimple(context, pen(R.layout.widget_simple), snapshot.nutrition, size)
        }
        WellnessDestination.BODY, WellnessDestination.WEIGH_IN ->
            if (shape == WidgetShape.SIMPLE) bodySimple(context, pen(R.layout.widget_simple), snapshot.body, size)
            else bodyStat(context, pen(R.layout.widget_stat), snapshot.body, size, shape)
        WellnessDestination.WEEK ->
            if (shape == WidgetShape.SIMPLE) weekSimple(context, pen(R.layout.widget_simple), snapshot.week, size)
            else weekStat(context, pen(R.layout.widget_stat), snapshot.week, size, shape)
    }.views
}

private fun WidgetPen.opens(context: Context, viewId: Int, destination: WellnessDestination) =
    views.setOnClickPendingIntent(viewId, PendingIntent.getActivity(
        context, 20 + destination.ordinal, WellnessWidgetLaunch.intent(context, destination),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    ))

/** With a button of its own the rest of the widget shows the day; without one the whole widget logs. */
private fun WidgetPen.foodTaps(context: Context, button: Boolean) {
    opens(context, android.R.id.background, if (button) WellnessDestination.FOOD else WellnessDestination.ADD_FOOD)
    show(R.id.widget_plus, button)
    if (button) {
        plus(R.id.widget_plus, R.string.widget_log_food)
        opens(context, R.id.widget_plus, WellnessDestination.ADD_FOOD)
    }
}

/** The calories in one number: what is left, what is over, or without a goal what was eaten. */
private class Calories(pen: WidgetPen, food: NutritionFacts) {
    private val goal = food.kcalGoal?.takeIf { it > 0 }
    private val left = goal?.minus(food.kcal)
    val fraction = goal?.let { food.kcal / it.toFloat() }
    val value = pen.number(abs(left ?: food.kcal))
    val label = pen.str(when {
        left == null -> R.string.widget_kcal_eaten
        left < 0 -> R.string.widget_kcal_over
        else -> R.string.widget_kcal_left
    })
    val color = pen.color(if (left != null && left < 0) R.color.widget_warn else R.color.widget_text)
    val eaten = goal?.let { pen.str(R.string.widget_amount_of, pen.number(food.kcal), pen.number(it)) }
}

private fun WidgetPen.proteinLine(food: NutritionFacts): String {
    val goal = food.proteinGoal
    return when {
        goal == null -> str(R.string.widget_protein_logged, food.protein)
        food.proteinGoalMet -> str(R.string.widget_protein_met, food.protein)
        else -> str(R.string.widget_protein_left, (goal - food.protein).coerceAtLeast(0))
    }
}

/** A ring of [size] with [value] over [label] inside it. Without a [fraction] the number stands alone. */
internal fun WidgetPen.ringWithNumber(fraction: Float?, color: Int, value: String, label: String, size: Float) {
    val stroke = size * 0.095f
    if (fraction != null) ring(R.id.widget_ring, fraction, size, stroke, color) else show(R.id.widget_ring, false)
    // The widest line that still fits the round hole at the height of the number and its label.
    val hole = (size - 2 * stroke) * 0.86f
    val number = (size / 4).coerceIn(26f, 36f)
    val shrink = shrinkTo((size - 2 * stroke) * 0.62f, number, 12f)
    text(R.id.widget_value, value, number * shrink, hole, WidgetPen.HEAVY)
    text(R.id.widget_label, label, 12f * shrink, hole * 0.88f)
}

private fun nutritionFull(context: Context, pen: WidgetPen, food: NutritionFacts, size: SizeF) = pen.apply {
    val calories = Calories(this, food)
    val inner = SizeF(size.width - 2 * PADDING, size.height - 2 * PADDING)
    val ring = min(inner.height, inner.width * 0.4f).coerceAtMost(150f)
    ringWithNumber(calories.fraction, calories.color, calories.value, calories.label, ring)
    val side = inner.width - 16 - if (calories.fraction == null) maxOf(widthOf(calories.value, 26f, WidgetPen.HEAVY), widthOf(calories.label, 12f, WidgetPen.NORMAL)) else ring
    val goal = food.proteinGoal?.takeIf { it > 0 }
    val protein = goal?.let { emphasis(context, "${number(food.protein)} / ${number(it)} g", number(food.protein), 0.8f) } ?: "${number(food.protein)} g"
    // A large font puts the amount under its name instead of squeezing both into one line.
    val name = str(R.string.widget_protein)
    val oneLine = widthOf(name, 13f, WidgetPen.NORMAL) + 8 + widthOf(protein, 15f, WidgetPen.BOLD) <= side
    text(R.id.widget_protein_label, name, 13f, side)
    text(R.id.widget_protein_value, protein.takeIf { oneLine }, 15f, side, WidgetPen.BOLD)
    text(R.id.widget_protein_below, protein.takeIf { !oneLine }, 15f, side, WidgetPen.BOLD)
    bar(goal?.let { food.protein / it.toFloat() }, color(R.color.widget_text))
    val used = lineHeight(15f) + (if (oneLine) 0f else lineHeight(13f)) + 13 + 8
    val eaten = calories.eaten?.takeIf { used + lineHeight(13f) + lineHeight(15f) <= inner.height }
    show(R.id.widget_eaten, eaten != null)
    show(R.id.widget_eaten_gap, eaten == null)
    if (eaten != null) {
        text(R.id.widget_eaten_label, str(R.string.widget_eaten), 13f, side - ACTION)
        text(R.id.widget_eaten_value, emphasis(context, eaten, number(food.kcal), 0.8f), 15f, side - ACTION, WidgetPen.BOLD)
    }
    foodTaps(context, button = true)
}

private fun nutritionMedium(context: Context, pen: WidgetPen, food: NutritionFacts, size: SizeF) = pen.apply {
    val calories = Calories(this, food)
    val width = size.width - 2 * PADDING
    val ring = min(width, size.height - 2 * PADDING - lineHeight(13f) - 4)
    ringWithNumber(calories.fraction, calories.color, calories.value, calories.label, ring)
    text(R.id.widget_line, proteinLine(food), 13f, width)
    opens(context, android.R.id.background, WellnessDestination.ADD_FOOD)
}

/** A number over its label, shrunk together when one row of the launcher is too low for them. */
internal fun WidgetPen.simple(value: CharSequence, label: CharSequence?, size: SizeF, taken: Float = 0f, below: Float = 0f) {
    val width = size.width - 2 * PADDING - taken
    val shrink = shrinkTo(size.height - 16 - below, *listOfNotNull(22f, if (label == null) null else 13f).toFloatArray())
    text(R.id.widget_value, value, 22f * shrink, width, WidgetPen.HEAVY)
    text(R.id.widget_label, label, 13f * shrink, width)
    show(R.id.widget_ring, false)
    show(R.id.widget_plus, false)
    show(R.id.widget_segments, false)
    show(R.id.widget_bar, false)
}

private fun nutritionSimple(context: Context, pen: WidgetPen, food: NutritionFacts, size: SizeF) = pen.apply {
    val calories = Calories(this, food)
    val button = hasActionRoom(size)
    val ring = min(44f, size.height - 16)
    simple(calories.value, calories.label, size, taken = (if (calories.fraction == null) 0f else ring + 12) + if (button) ACTION + 8 else 0f)
    calories.fraction?.let { ring(R.id.widget_ring, it, ring, 6f, calories.color) }
    foodTaps(context, button)
}

private fun WidgetPen.weight(context: Context, body: BodyFacts): CharSequence? =
    body.trendKg?.let { bodyText(it, body.unit) }?.let { emphasis(context, it, it.substringBeforeLast(' ')) }

private fun WidgetPen.weighIn(context: Context, viewId: Int) {
    plus(viewId, R.string.widget_log_weight)
    opens(context, viewId, WellnessDestination.WEIGH_IN)
}

private fun bodySimple(context: Context, pen: WidgetPen, body: BodyFacts, size: SizeF) = pen.apply {
    val weight = weight(context, body)
    // Without a weight the whole widget logs one: the button is only its sign and goes first.
    val button = hasActionRoom(size) || weight == null && fits(str(R.string.widget_weigh_in), 22f, size.width - 2 * PADDING - ACTION - 8, WidgetPen.HEAVY)
    simple(weight ?: str(R.string.widget_weigh_in), if (weight == null) null else changeLine(body, full = false), size, taken = if (button) ACTION + 8 else 0f)
    if (button) weighIn(context, R.id.widget_plus)
    opens(context, android.R.id.background, if (weight == null) WellnessDestination.WEIGH_IN else WellnessDestination.BODY)
}

private fun WidgetPen.changeLine(body: BodyFacts, full: Boolean): String =
    body.weekChangeKg?.let { str(R.string.widget_weight_change, changeText(it, body.unit)) } ?: str(if (full) R.string.widget_no_weight_trend else R.string.widget_trend_soon)

private fun bodyStat(context: Context, pen: WidgetPen, body: BodyFacts, size: SizeF, shape: WidgetShape) = pen.apply {
    val full = shape == WidgetShape.FULL
    val width = size.width - 2 * PADDING
    val weight = weight(context, body)
    val big = if (full) 32f else 28f
    val room = if (full) width - ACTION - 8 else width
    views.setInt(R.id.widget_label, "setMaxLines", 2)
    if (weight != null) {
        text(R.id.widget_value, weight, big, room, WidgetPen.HEAVY)
        stretch(R.id.widget_label, changeLine(body, full), 13f, room)
    } else {
        text(R.id.widget_value, str(R.string.widget_weigh_in), 24f, room, WidgetPen.HEAVY)
        val hint = str(R.string.widget_weigh_in_hint)
        val free = size.height - 2 * PADDING - lineHeight(24f) - if (full) 0f else ACTION
        show(R.id.widget_label, false)
        if (free >= 2 * lineHeight(13f)) stretch(R.id.widget_label, hint, 13f, room)
    }
    show(R.id.widget_days, false)
    show(R.id.widget_segments, false)
    show(R.id.widget_bar, false)
    show(R.id.widget_plus, false)
    show(R.id.widget_plus_end, false)
    val goal = goalLine(body).takeIf { full }
    footer(goal, goalDate(context, body).takeIf { full && goal != null }, width)
    val header = lineHeight(big) + lineHeight(13f) * if (widthOf(changeLine(body, full), 13f, WidgetPen.NORMAL) > room) 2 else 1
    val left = size.height - 2 * PADDING - (if (full) maxOf(header, ACTION) else header) - (if (goal == null) 0f else lineHeight(13f) + 6)
    trend(R.id.widget_chart, body.line, width, left - 2)
    if (full) weighIn(context, R.id.widget_plus) else if (weight == null) weighIn(context, R.id.widget_plus_end)
    opens(context, android.R.id.background, if (weight == null) WellnessDestination.WEIGH_IN else WellnessDestination.BODY)
}

/** A sentence that may take two lines at its own size before it shrinks. */
private fun WidgetPen.stretch(id: Int, text: String, sp: Float, width: Float) = text(id, text, sp, width * 1.8f)

private fun WidgetPen.goalLine(body: BodyFacts): String? = body.goalKg?.let {
    val goal = bodyText(it, body.unit)
    body.percent?.let { percent -> str(R.string.widget_goal_percent, goal, percent) } ?: str(R.string.widget_goal_weight, goal)
}

private fun WidgetPen.goalDate(context: Context, body: BodyFacts): String? {
    val days = body.goalDays
    return when {
        body.reached -> str(R.string.widget_goal_reached)
        days == null -> null
        days < 0 -> str(R.string.widget_goal_deadline_passed)
        days == 0L -> str(R.string.widget_goal_due_today)
        else -> context.resources.getQuantityString(R.plurals.widget_days_left, days.toInt(), days)
    }
}

/** Two facts at the ends of the last line. When both do not fit, the first one stays. */
private fun WidgetPen.footer(start: CharSequence?, end: CharSequence?, width: Float) {
    show(R.id.widget_footer, start != null)
    val both = start != null && end != null && widthOf(start, 13f, WidgetPen.NORMAL) + 12 + widthOf(end, 13f, WidgetPen.NORMAL) <= width
    text(R.id.widget_footer_start, start, 13f, width)
    text(R.id.widget_footer_end, end.takeIf { both }, 13f, width)
}

private fun WidgetPen.goalColor(week: WeekWidget) =
    if (week.workouts >= week.workoutGoal) accent.color.toInt() else color(R.color.widget_text)

private fun weekSimple(context: Context, pen: WidgetPen, week: WeekWidget, size: SizeF) = pen.apply {
    simple(emphasis(context, str(R.string.widget_workouts_count, week.workouts, week.workoutGoal), week.workouts.toString()), null, size, below = 16f)
    views.setTextColor(R.id.widget_value, goalColor(week))
    segments(week.workouts.toInt(), week.workoutGoal)
    opens(context, android.R.id.background, WellnessDestination.WEEK)
}

private fun weekStat(context: Context, pen: WidgetPen, week: WeekWidget, size: SizeF, shape: WidgetShape) = pen.apply {
    val full = shape == WidgetShape.FULL
    val width = size.width - 2 * PADDING
    val count = str(R.string.widget_workouts_count, week.workouts, week.workoutGoal)
    val short = str(R.string.widget_amount_of, week.workouts.toString(), week.workoutGoal.toString())
    text(R.id.widget_value, emphasis(context, if (full) count else short, week.workouts.toString()), if (full) 28f else 34f, width, WidgetPen.HEAVY)
    views.setTextColor(R.id.widget_value, goalColor(week))
    text(R.id.widget_label, str(R.string.widget_workouts_week).takeIf { !full }, 13f, width)
    show(R.id.widget_plus, false)
    show(R.id.widget_plus_end, false)
    show(R.id.widget_chart, false)
    val met = week.workouts >= week.workoutGoal
    val calories = week.calorieDays
    if (full) {
        show(R.id.widget_segments, false)
        show(R.id.widget_bar, false)
        // The circles are the point of this size: a very large font gives up the calorie line for them.
        val room = size.height - 2 * PADDING - lineHeight(28f) - DAY_CIRCLE - lineHeight(12f) - lineHeight(13f) - 9
        val start = if (calories == null) str(R.string.widget_no_calorie_target) else str(R.string.widget_calories_on_target)
        val end = calories?.let { str(R.string.widget_days_of_week, it) }
        footer(start.takeIf { room >= 0 && (end == null || widthOf(start + end, 13f, WidgetPen.NORMAL) + 12 <= width) }
            ?: calories?.takeIf { room >= 0 }?.let { str(R.string.widget_calorie_days, it) }, end, width)
        days(context, week, width / 7)
    } else {
        show(R.id.widget_days, false)
        segments(week.workouts.toInt(), week.workoutGoal)
        footer(if (met) str(R.string.widget_goal_met) else calories?.let { str(R.string.widget_calorie_days, it) }, null, width)
    }
    opens(context, android.R.id.background, WellnessDestination.WEEK)
}

private const val DAY_CIRCLE = 30f

private fun WidgetPen.days(context: Context, week: WeekWidget, width: Float) {
    show(R.id.widget_days, true)
    views.removeAllViews(R.id.widget_days)
    val locale = context.resources.configuration.locales[0]
    week.days.forEachIndexed { index, day ->
        val item = WidgetPen(context, R.layout.widget_day, accent)
        item.views.setInt(R.id.widget_day_circle, "setColorFilter", if (day.trained) accent.color.toInt() else color(R.color.widget_track))
        item.views.setInt(R.id.widget_day_check, "setColorFilter", accent.onColor.toInt())
        item.show(R.id.widget_day_check, day.trained)
        item.show(R.id.widget_day_rim, day.today)
        item.text(R.id.widget_day_letter, DayOfWeek.of(index + 1).getDisplayName(TextStyle.NARROW, locale), 12f, width)
        item.views.setTextColor(R.id.widget_day_letter, color(if (day.today) R.color.widget_text else R.color.widget_muted))
        views.addView(R.id.widget_days, item.views)
    }
}
