package io.github.alexanderop.eisen.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.util.SizeF
import android.widget.RemoteViews
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.app.elm.BodyWidget as BodyFacts
import io.github.alexanderop.eisen.app.elm.NutritionWidget as NutritionFacts
import io.github.alexanderop.eisen.app.elm.TrainingDay
import io.github.alexanderop.eisen.app.elm.WeekWidget
import io.github.alexanderop.eisen.app.elm.WellnessWidgets
import io.github.alexanderop.eisen.app.elm.WidgetContent
import io.github.alexanderop.eisen.app.elm.WidgetRow
import io.github.alexanderop.eisen.core.Accent
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.home.platform.WellnessDestination

/**
 * What the widget picker shows: the real widgets with sample data, never the lifter's own. Android keeps a
 * preview until it is replaced and refuses too many in an hour, so each is sent once per build, language and accent.
 */
object WidgetPreviews {
    private const val PREFS = "widget_previews"
    private val size = SizeF(340f, 200f)

    fun publish(context: Context, accent: Accent) {
        val manager = context.getSystemService(AppWidgetManager::class.java) ?: return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val build = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
        val stamp = "$build ${context.resources.configuration.locales.toLanguageTags()} ${accent.name}"
        for ((provider, views) in previews(context, accent)) {
            val key = provider.simpleName
            if (prefs.getString(key, null) == stamp) continue
            val sent = manager.setWidgetPreview(ComponentName(context, provider), AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN, views())
            // Refused for now: the next refresh tries again.
            if (sent) prefs.edit().putString(key, stamp).apply()
        }
    }

    internal fun previews(context: Context, accent: Accent): Map<Class<*>, () -> RemoteViews> {
        val wellness = sampleWellness(accent)
        return mapOf(
            NextWorkoutWidget::class.java to { workoutViews(context, sampleWorkout(context, accent), size) },
            NutritionWidget::class.java to { wellnessViews(context, WellnessDestination.ADD_FOOD, wellness, size) },
            BodyWidget::class.java to { wellnessViews(context, WellnessDestination.BODY, wellness, size) },
            WeeklyGoalsWidget::class.java to { wellnessViews(context, WellnessDestination.WEEK, wellness, size) },
        )
    }

    internal fun sampleWellness(accent: Accent) = WellnessWidgets(
        NutritionFacts(kcal = 1540, kcalGoal = 2400, protein = 112, proteinGoal = 160, proteinGoalMet = false),
        BodyFacts(trendKg = 82.4, weekChangeKg = -0.4, goalKg = 80.0, goalDays = 40, percent = 62, reached = false, unit = WeightUnit.KG,
            line = listOf(83.6, 83.3, 83.5, 83.1, 83.2, 82.9, 83.0, 82.8, 82.8, 82.6, 82.7, 82.5, 82.5, 82.4)),
        WeekWidget(workouts = 3, workoutGoal = 4, calorieDays = 4,
            days = List(7) { TrainingDay("", trained = it in setOf(0, 2, 3), today = it == 4) }),
        accent,
    )

    internal fun sampleWorkout(context: Context, accent: Accent) = WidgetContent(
        running = false,
        routineId = "A",
        name = context.getString(R.string.widget_preview_name),
        rows = listOf(R.string.widget_preview_squat to "100kg", R.string.widget_preview_bench to "62.5kg", R.string.widget_preview_row to "60kg")
            .map { (name, load) -> WidgetRow(context.getString(name), 5, 5, load) },
        logged = 0,
        total = 0,
        accent = accent,
        figure = "squat",
    )
}
