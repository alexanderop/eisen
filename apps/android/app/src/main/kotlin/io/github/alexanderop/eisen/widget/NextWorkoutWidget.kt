package io.github.alexanderop.eisen.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.SizeF
import android.util.TypedValue
import android.widget.RemoteViews
import io.github.alexanderop.eisen.MainActivity
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.app.elm.WidgetContent
import io.github.alexanderop.eisen.app.elm.WidgetRow
import io.github.alexanderop.eisen.app.runtime.Eisen
import io.github.alexanderop.eisen.core.Accent
import io.github.alexanderop.eisen.feature.home.platform.HomeSurfaces
import io.github.alexanderop.eisen.feature.home.platform.WorkoutLaunch
import kotlin.math.min

/**
 * The "Next workout" home-screen widget. It shows what the home screen's "Next up" card shows,
 * with a button that starts that workout, or resumes the one that runs. It draws the
 * [WidgetContent] that `update` computed (see `app/elm/HomeSurfaces.kt`): the button sends an
 * intent that `MainActivity` turns into `Msg.App.LaunchWorkout`.
 */
class NextWorkoutWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        Eisen.begin(context)
        Eisen.afterOpen {
            try {
                val content = HomeSurfaces.latest?.widget ?: return@afterOpen
                for (id in ids) render(context, manager, id, content)
            } finally {
                pending?.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, newOptions: Bundle) {
        onUpdate(context, manager, intArrayOf(id))
    }

    companion object {
        fun updateAll(context: Context, content: WidgetContent) {
            val manager = context.getSystemService(AppWidgetManager::class.java) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, NextWorkoutWidget::class.java))
            for (id in ids) render(context, manager, id, content)
        }
    }
}

private fun render(context: Context, manager: AppWidgetManager, id: Int, content: WidgetContent) =
    updateSized(context, manager, id) { workoutViews(context, content, it) }

internal fun workoutViews(context: Context, content: WidgetContent, size: SizeF): RemoteViews {
    fun pen(layout: Int) = WidgetPen(context, layout, content.accent)
    return when (shapeOf(context, size)) {
        WidgetShape.FULL -> workoutFull(context, pen(R.layout.widget_workout), content, size)
        WidgetShape.MEDIUM ->
            if (content.running) workoutRing(context, pen(R.layout.widget_ring), content, size)
            else workoutMedium(context, pen(R.layout.widget_workout_medium), content, size)
        WidgetShape.SIMPLE -> workoutSimple(context, pen(R.layout.widget_simple), content, size)
    }.views
}

private fun WidgetPen.action(content: WidgetContent) = str(if (content.running) R.string.widget_resume else R.string.widget_start)

private fun WidgetPen.button(context: Context, content: WidgetContent) {
    show(R.id.widget_button, content.canStart)
    if (!content.canStart) return
    startButton(action(content))
    views.setOnClickPendingIntent(R.id.widget_button, startWorkout(context, content.routineId))
}

/** The start button as wide as its word: the paddings of WidgetButton around it. */
private fun WidgetPen.buttonWidth(content: WidgetContent) = if (content.canStart) widthOf(action(content), 15f, WidgetPen.BOLD) + 36 else 0f

private fun workoutFull(context: Context, pen: WidgetPen, content: WidgetContent, size: SizeF) = pen.apply {
    val panel = min(size.height, size.width * 0.36f)
    val art = figure(R.id.widget_art, content.figure)
    show(R.id.widget_art_panel, art)
    if (art) views.setViewLayoutWidth(R.id.widget_art_panel, panel, TypedValue.COMPLEX_UNIT_DIP)
    val width = size.width - (if (art) panel else 0f) - 2 * PADDING
    text(R.id.widget_name, content.name, 20f, width, WidgetPen.HEAVY)
    text(R.id.widget_status, str(R.string.widget_sets_logged, content.logged, content.total).takeIf { content.running }, 13f, width)
    bar(if (content.running) content.logged / content.total.coerceAtLeast(1).toFloat() else null, accent.color.toInt())
    // The launcher may reuse the views it shows, so old rows have to go before new ones are added.
    views.removeAllViews(R.id.widget_rows)
    val row = lineHeight(14f) + 4
    val free = size.height - 2 * PADDING - lineHeight(20f) - 2 - (if (content.running) lineHeight(13f) + 18 else 0f) -
        if (content.canStart) ACTION else lineHeight(13f)
    val shown = (free / row).toInt().coerceIn(0, content.rows.size)
    for (lift in content.rows.take(shown)) views.addView(R.id.widget_rows, liftRow(context, lift, width, accent))
    val hidden = content.rows.size - shown
    val more = when {
        !content.canStart && content.rows.isEmpty() -> str(R.string.widget_no_exercises)
        hidden > 0 -> str(R.string.widget_more_lifts, hidden).takeIf { fits(it, 13f, width - buttonWidth(content) - 8) }
        else -> null
    }
    // The empty line keeps its room, so the button stays at the end of the row.
    views.setInt(R.id.widget_more, "setMaxLines", if (content.rows.isEmpty()) 3 else 1)
    text(R.id.widget_more, more ?: "", 13f, if (content.rows.isEmpty()) width * 2 else width - buttonWidth(content) - 8)
    button(context, content)
    views.setOnClickPendingIntent(android.R.id.background, openApp(context))
}

private fun liftRow(context: Context, lift: WidgetRow, width: Float, accent: Accent) = WidgetPen(context, R.layout.widget_row, accent).run {
    val load = widthOf(lift.load, 14f, WidgetPen.BOLD) + 8
    val sets = widthOf(lift.scheme, 13f, WidgetPen.NORMAL) + 8
    // The name and the weight matter most: the sets go when the three do not fit.
    val name = widthOf(lift.name, 14f, WidgetPen.NORMAL)
    val withSets = name + load + sets <= width
    text(R.id.widget_row_name, lift.name, 14f, width - load - if (withSets) sets else 0f)
    text(R.id.widget_row_sets, lift.scheme.takeIf { withSets }, 13f, width)
    text(R.id.widget_row_weight, lift.load, 14f, width * 0.6f, WidgetPen.BOLD)
    views.setViewPadding(android.R.id.background, 0, 0, 0, (4 * context.resources.displayMetrics.density).toInt())
    views
}

private fun workoutMedium(context: Context, pen: WidgetPen, content: WidgetContent, size: SizeF) = pen.apply {
    ground(color(R.color.widget_figure_ground))
    val width = size.width - 2 * PADDING
    text(R.id.widget_name, content.name, 20f, width, WidgetPen.HEAVY)
    val first = content.pictured ?: content.rows.firstOrNull()
    if (first == null) text(R.id.widget_line, str(R.string.widget_no_exercises_short), 13f, width)
    else text(R.id.widget_line, "${first.name} ${first.load}", 13f, width)
    // The figure stands in the corner the button leaves. Its picture has an empty edge, which may touch both.
    val art = min(size.height - PADDING - lineHeight(20f) - lineHeight(13f), size.width - buttonWidth(content) - 4)
    if (art >= MIN_ART) {
        if (figure(R.id.widget_art, content.figure)) {
            views.setViewLayoutWidth(R.id.widget_art, art, TypedValue.COMPLEX_UNIT_DIP)
            views.setViewLayoutHeight(R.id.widget_art, art, TypedValue.COMPLEX_UNIT_DIP)
        }
    } else show(R.id.widget_art, false)
    button(context, content)
    views.setOnClickPendingIntent(android.R.id.background, openApp(context))
}

private fun workoutRing(context: Context, pen: WidgetPen, content: WidgetContent, size: SizeF) = pen.apply {
    val width = size.width - 2 * PADDING
    val ring = min(width, size.height - 2 * PADDING - lineHeight(13f) - 4)
    ringWithNumber(content.logged / content.total.coerceAtLeast(1).toFloat(), accent.color.toInt(), content.logged.toString(),
        str(R.string.widget_of_sets, content.total), ring)
    text(R.id.widget_line, str(R.string.widget_resume_name, content.name), 13f, width)
    views.setOnClickPendingIntent(android.R.id.background, startWorkout(context, content.routineId))
}

/** One row is one button: the whole widget starts or resumes. */
private fun workoutSimple(context: Context, pen: WidgetPen, content: WidgetContent, size: SizeF) = pen.apply {
    simple(if (content.canStart) action(content) else content.name, if (content.canStart) content.name else str(R.string.widget_no_exercises_short), size)
    if (content.canStart) {
        ground(accent.color.toInt())
        views.setTextColor(R.id.widget_value, accent.onColor.toInt())
        views.setTextColor(R.id.widget_label, accent.onColor.toInt())
    }
    views.setOnClickPendingIntent(android.R.id.background, if (content.canStart) startWorkout(context, content.routineId) else openApp(context))
}

/** A figure smaller than this says nothing. */
private const val MIN_ART = 56f

private fun immutable() = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

private fun openApp(context: Context): PendingIntent {
    // The launcher's own intent, so a running app comes to the front as it was instead of restarting.
    val intent = Intent(context, MainActivity::class.java)
        .setAction(Intent.ACTION_MAIN)
        .addCategory(Intent.CATEGORY_LAUNCHER)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
    return PendingIntent.getActivity(context, 0, intent, immutable())
}

private fun startWorkout(context: Context, routineId: String?): PendingIntent =
    PendingIntent.getActivity(context, 1, WorkoutLaunch.intent(context, routineId), immutable())
