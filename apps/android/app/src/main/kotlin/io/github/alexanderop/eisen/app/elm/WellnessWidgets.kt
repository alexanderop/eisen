package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.core.Accent
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.food.daysBetween
import io.github.alexanderop.eisen.feature.food.proteinMet
import io.github.alexanderop.eisen.feature.food.roundKcal
import io.github.alexanderop.eisen.feature.food.targetProgress
import io.github.alexanderop.eisen.feature.food.plusDays
import io.github.alexanderop.eisen.feature.food.trendChange
import java.time.LocalDate
import kotlin.math.roundToInt

/** Small, pure facts for the three health widgets, calculated from the same diary and goals as Today. */
data class NutritionWidget(val kcal: Int, val kcalGoal: Int?, val protein: Int, val proteinGoal: Int?, val proteinGoalMet: Boolean)
data class BodyWidget(val trendKg: Double?, val weekChangeKg: Double?, val goalKg: Double?, val goalDays: Long?, val percent: Int?, val reached: Boolean, val unit: WeightUnit)
data class WeekWidget(val workouts: Long, val workoutGoal: Int, val calorieDays: Int?)
data class WellnessWidgets(val nutrition: NutritionWidget, val body: BodyWidget, val week: WeekWidget, val accent: Accent)

fun wellnessWidgetContent(model: Model): WellnessWidgets {
    val state = model.state
    val day = today(model)
    val food = foodToday(model)
    val trend = trendToday(model)
    // A flat carried trend without a recent measurement is not a measured zero change.
    val change = if (trend.any { it.day > plusDays(day, -7) && it.weight != null }) trendChange(trend, day) else null
    val target = state.weightGoal.target
    val progress = target?.let { targetProgress(it, trend, day) }
    val first = LocalDate.ofEpochDay(firstOfWeek(model)).toString()
    val days = (firstOfWeek(model)..planningToday(model)).map { LocalDate.ofEpochDay(it).toString() }
    val eaten = eatenByDay(state).filterKeys { it >= first && it <= day }
    // Count logged days actually on their own historical target; do not reward an empty diary.
    val calorieDays = if (days.any { goalOfDay(state, it).first != null }) eaten.count { (date, kcal) -> onPlan(state, date, kcal) } else null
    val training = weekProgress(model).first()
    return WellnessWidgets(
        NutritionWidget(food.totals.kcal, food.goal.kcal, roundKcal(food.totals.protein), food.goal.protein,
            food.goal.protein?.let { proteinMet(food.totals.protein, it) } == true),
        BodyWidget(trend.lastOrNull()?.trend, change, target?.kg, target?.let { daysBetween(day, it.day) },
            progress?.let { (it.fraction * 100).roundToInt() }, progress?.reached == true, state.settings.unit),
        WeekWidget(training.done, training.target, calorieDays),
        state.settings.accent,
    )
}
