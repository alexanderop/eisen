package io.github.alexanderop.eisen.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.app.elm.WellnessWidgets
import io.github.alexanderop.eisen.app.elm.wellnessWidgetContent
import io.github.alexanderop.eisen.app.runtime.Eisen
import io.github.alexanderop.eisen.app.runtime.StorageStatus
import io.github.alexanderop.eisen.feature.food.bodyText
import io.github.alexanderop.eisen.feature.food.changeText
import io.github.alexanderop.eisen.feature.home.platform.WellnessDestination
import io.github.alexanderop.eisen.feature.home.platform.WellnessWidgetLaunch
import java.time.ZoneId
import kotlin.math.abs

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
                for (id in ids) manager.updateAppWidget(id, wellnessViews(context, destination, content))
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
                val ids = manager.getAppWidgetIds(ComponentName(context, provider))
                if (ids.isNotEmpty()) manager.updateAppWidget(ids, wellnessViews(context, destination, content))
            }
        }
    }
}

private data class Lines(val title: String, val primary: String, val secondary: String, val detail: String?)

internal fun wellnessViews(context: Context, destination: WellnessDestination, snapshot: WellnessWidgets): RemoteViews {
    fun str(id: Int, vararg args: Any) = context.getString(id, *args)
    val lines = when (destination) {
        WellnessDestination.ADD_FOOD -> {
            val food = snapshot.nutrition
            val remaining = food.kcalGoal?.minus(food.kcal)
            val primary = when {
                remaining == null -> str(R.string.widget_kcal_logged, food.kcal)
                remaining < 0 -> str(R.string.widget_kcal_over, abs(remaining))
                else -> str(R.string.widget_kcal_left, remaining)
            }
            val protein = food.proteinGoal?.minus(food.protein)
            val secondary = when {
                protein == null -> str(R.string.widget_protein_logged, food.protein)
                food.proteinGoalMet -> str(R.string.widget_protein_met, food.protein)
                else -> str(R.string.widget_protein_left, protein)
            }
            Lines(str(R.string.widget_nutrition_label), primary, secondary, str(R.string.widget_log_food))
        }
        WellnessDestination.BODY -> {
            val body = snapshot.body
            val primary = body.trendKg?.let { bodyText(it, body.unit) } ?: str(R.string.widget_no_weight)
            val secondary = body.weekChangeKg?.let { str(R.string.widget_weight_change, changeText(it, body.unit)) }
                ?: str(R.string.widget_no_weight_trend)
            val detail = body.goalKg?.let {
                val goal = bodyText(it, body.unit)
                val days = body.goalDays
                val date = when {
                    body.reached -> str(R.string.widget_goal_reached)
                    days == null -> ""
                    days < 0 -> str(R.string.widget_goal_deadline_passed)
                    days == 0L -> str(R.string.widget_goal_due_today)
                    else -> context.resources.getQuantityString(R.plurals.widget_days_left, days.toInt(), days)
                }
                val detail = body.percent?.let { pct -> str(R.string.widget_goal_percent, goal, pct) }
                    ?: str(R.string.widget_goal_weight, goal)
                listOf(detail, date).filter { it.isNotBlank() }.joinToString(" · ")
            }
            Lines(str(R.string.widget_weight_label), primary, secondary, detail ?: str(R.string.widget_weight_details))
        }
        WellnessDestination.WEEK -> {
            val week = snapshot.week
            Lines(
                str(R.string.widget_week_label),
                str(R.string.widget_workouts_count, week.workouts, week.workoutGoal),
                week.calorieDays?.let { str(R.string.widget_calorie_days, it) } ?: str(R.string.widget_no_calorie_target),
                str(R.string.widget_week_details),
            )
        }
    }
    val views = RemoteViews(context.packageName, R.layout.widget_wellness)
    views.setTextViewText(R.id.wellness_title, lines.title)
    views.setTextViewText(R.id.wellness_primary, lines.primary)
    views.setTextViewText(R.id.wellness_secondary, lines.secondary)
    views.setTextViewText(R.id.wellness_detail, lines.detail)
    views.setViewVisibility(R.id.wellness_detail, if (lines.detail == null) View.GONE else View.VISIBLE)
    views.setTextColor(R.id.wellness_detail, snapshot.accent.color.toInt())
    views.setOnClickPendingIntent(android.R.id.background, PendingIntent.getActivity(
        context, 20 + destination.ordinal, WellnessWidgetLaunch.intent(context, destination),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    ))
    return views
}
