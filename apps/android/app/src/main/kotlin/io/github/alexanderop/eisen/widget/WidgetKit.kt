package io.github.alexanderop.eisen.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Bundle
import android.text.Layout
import android.text.Spannable
import android.text.SpannableString
import android.text.TextPaint
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.util.LruCache
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.core.Accent
import java.text.NumberFormat
import kotlin.math.min
import kotlin.math.roundToInt

/*
 * What the four home-screen widgets share: which layout fits the room the launcher gives, text that
 * shrinks before it is cut, and the ring and trend line, which RemoteViews can only show as pictures.
 */

/** One row high, about square, or wide enough for a picture beside the facts. */
internal enum class WidgetShape { SIMPLE, MEDIUM, FULL }

/** widget_padding and widget_action in widget_dimens.xml. */
internal const val PADDING = 14f
internal const val ACTION = 44f

private const val FULL_WIDTH = 240f
private const val TWO_ROWS = 120f

internal fun shapeOf(context: Context, size: SizeF): WidgetShape = when {
    size.height < maxOf(TWO_ROWS, twoRows(context)) -> WidgetShape.SIMPLE
    size.width < FULL_WIDTH -> WidgetShape.MEDIUM
    else -> WidgetShape.FULL
}

/** What a headline with two lines and a shape need. A very large font makes a low widget a one-row one. */
private fun twoRows(context: Context) = 2 * PADDING + lineHeight(context, 28f) + 2 * lineHeight(context, 13f) + 10

/** The height of a line of text, which grows with the phone's font size. */
private fun lineHeight(context: Context, sp: Float): Float = context.resources.displayMetrics.let {
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, it) / it.density * LINE
}

/** A line of the phone's font without extra padding, against its text size. */
private const val LINE = 1.2f

/** A one-row widget stretched over the screen has room for its button too. */
internal fun hasActionRoom(size: SizeF) = size.width >= FULL_WIDTH

/** Draws a placed widget: once per size the launcher may show it at, so it picks the one that fits, also on rotation. */
internal fun updateSized(context: Context, manager: AppWidgetManager, id: Int, build: (SizeF) -> RemoteViews) {
    val options = manager.getAppWidgetOptions(id)
    val sizes = options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java).orEmpty()
        .filter { it.width > 0 && it.height > 0 }.distinct().take(16)
    manager.updateAppWidget(id, if (sizes.isEmpty()) build(rangeSize(context, options)) else RemoteViews(sizes.associateWith(build)))
}

/** A launcher that reports no sizes only gives a range: narrow and tall in portrait, wide and short in landscape. */
private fun rangeSize(context: Context, options: Bundle): SizeF {
    val portrait = context.resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
    fun option(key: String, fallback: Int) = (options.getInt(key).takeIf { it > 0 } ?: fallback).toFloat()
    return if (portrait) {
        SizeF(option(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250), option(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 160))
    } else {
        SizeF(option(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 250), option(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110))
    }
}

/** Fills one layout. Lengths are in dp, text sizes in sp. */
internal class WidgetPen(private val context: Context, layout: Int, val accent: Accent) {
    val views = RemoteViews(context.packageName, layout)
    private val metrics = context.resources.displayMetrics
    private val density = metrics.density

    fun str(id: Int, vararg args: Any): String = context.getString(id, *args)
    fun color(id: Int) = context.getColor(id)
    fun number(value: Int): String = NumberFormat.getIntegerInstance(context.resources.configuration.locales[0]).format(value)

    fun lineHeight(sp: Float): Float = lineHeight(context, sp)

    /** How much lines of these sizes shrink to stand in [height]. Android grows small text more than large text, so it tries. */
    fun shrinkTo(height: Float, vararg lines: Float): Float {
        var share = 1f
        while (share > 0.4f && lines.sumOf { lineHeight(it * share).toDouble() } > height) share -= 0.04f
        return share
    }

    /** Whether [text] can stand in [width] once it shrank. */
    fun fits(text: CharSequence, sp: Float, width: Float, weight: Int = NORMAL): Boolean =
        widthOf(text, sp, weight) * smallest(sp) / lineHeight(sp) <= width - 1

    /** A line shrinks to this height before it ends in dots, however large the phone's font is. */
    private fun smallest(sp: Float) = sp * LINE * SMALLEST

    fun widthOf(text: CharSequence, sp: Float, weight: Int): Float {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, metrics)
            typeface = Typeface.create(Typeface.SANS_SERIF, weight, false)
            fontFeatureSettings = "tnum"
        }
        return Layout.getDesiredWidth(text, paint) / density
    }

    /** Shows [text] at [sp], or as much smaller as it needs to fit [width]. Null hides the line. */
    fun text(id: Int, text: CharSequence?, sp: Float, width: Float, weight: Int = NORMAL) {
        show(id, text != null)
        if (text == null) return
        var size = sp
        // A pixel of slack: the launcher rounds the text up.
        while (lineHeight(size) > smallest(sp) && widthOf(text, size, weight) > width - 1) size -= 0.5f
        views.setTextViewText(id, text)
        views.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, size)
    }

    fun show(id: Int, visible: Boolean) = views.setViewVisibility(id, if (visible) View.VISIBLE else View.GONE)

    /** The round button that logs something. [label] is what TalkBack says. */
    fun plus(id: Int, label: Int) {
        show(id, true)
        views.setContentDescription(id, str(label))
        views.setColorStateList(id, "setBackgroundTintList", ColorStateList.valueOf(accent.color.toInt()))
        views.setInt(id, "setColorFilter", accent.onColor.toInt())
    }

    fun startButton(text: String) {
        show(R.id.widget_button, true)
        views.setTextViewText(R.id.widget_button, text)
        views.setColorStateList(R.id.widget_button, "setBackgroundTintList", ColorStateList.valueOf(accent.color.toInt()))
        views.setTextColor(R.id.widget_button, accent.onColor.toInt())
    }

    fun ground(color: Int) = views.setColorStateList(android.R.id.background, "setBackgroundTintList", ColorStateList.valueOf(color))

    fun bar(fraction: Float?, color: Int) {
        show(R.id.widget_bar, fraction != null)
        if (fraction == null) return
        views.setProgressBar(R.id.widget_bar, 1000, (fraction.coerceIn(0f, 1f) * 1000).roundToInt(), false)
        views.setColorStateList(R.id.widget_bar, "setProgressTintList", ColorStateList.valueOf(color))
    }

    /** One piece per workout of the goal, or a plain bar once they would be too small to count. */
    fun segments(done: Int, target: Int) {
        val pieces = target in 1..MAX_SEGMENTS
        show(R.id.widget_segments, pieces)
        bar(if (pieces) null else done / target.coerceAtLeast(1).toFloat(), accent.color.toInt())
        views.removeAllViews(R.id.widget_segments)
        if (pieces) repeat(target) { index ->
            val piece = RemoteViews(context.packageName, R.layout.widget_segment)
            piece.setInt(R.id.widget_segment, "setColorFilter", if (index < done) accent.color.toInt() else color(R.color.widget_track))
            views.addView(R.id.widget_segments, piece)
        }
    }

    /** The app's progress ring. A full or overfull one closes. */
    fun ring(id: Int, fraction: Float, size: Float, stroke: Float, color: Int) {
        show(id, true)
        views.setImageViewBitmap(id, draw(size, size) {
            val paint = stroke(stroke)
            val box = RectF(stroke / 2, stroke / 2, size - stroke / 2, size - stroke / 2)
            paint.color = color(R.color.widget_track)
            drawOval(box, paint)
            paint.color = color
            if (fraction > 0) drawArc(box, -90f, 360 * min(1f, fraction), false, paint)
        })
    }

    /** The trend, oldest first. A day without a value yet ends the line before today. */
    fun trend(id: Int, line: List<Double?>, width: Float, height: Float) {
        val known = line.mapIndexedNotNull { day, kg -> kg?.let { day to it } }
        val visible = known.size > 1 && height >= MIN_CHART
        show(id, visible)
        if (!visible) return
        val low = known.minOf { it.second }
        val high = known.maxOf { it.second }
        // Less than a kilogram of change stays a gentle line instead of filling the height.
        val range = maxOf(high - low, 1.0)
        val top = (high + low + range) / 2
        views.setImageViewBitmap(id, draw(width, height) {
            val edge = DOT + 1f
            fun x(day: Int) = edge + day * (width - 2 * edge) / (line.size - 1)
            fun y(kg: Double) = (edge + (top - kg) / range * (height - 2 * edge)).toFloat()
            val path = Path()
            known.forEachIndexed { index, (day, kg) -> if (index == 0) path.moveTo(x(day), y(kg)) else path.lineTo(x(day), y(kg)) }
            val (lastDay, lastKg) = known.last()
            val area = Path(path).apply { lineTo(x(lastDay), height); lineTo(x(known.first().first), height); close() }
            val ink = accent.color.toInt()
            drawPath(area, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; alpha = 32 })
            drawPath(path, stroke(3f).apply { color = ink })
            val dot = Paint(Paint.ANTI_ALIAS_FLAG)
            drawCircle(x(lastDay), y(lastKg), DOT, dot.apply { color = color(R.color.widget_card) })
            drawCircle(x(lastDay), y(lastKg), DOT - 1.5f, dot.apply { color = ink })
        })
    }

    /** The first frame of the modelled exercise figure. False when it has no picture. */
    fun figure(id: Int, name: String?): Boolean {
        val picture = name?.let { figureStill(context, it) }
        show(id, picture != null)
        if (picture != null) views.setImageViewBitmap(id, picture)
        return picture != null
    }

    private fun stroke(width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = width
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private fun draw(width: Float, height: Float, block: Canvas.() -> Unit): Bitmap {
        val bitmap = Bitmap.createBitmap((width * density).roundToInt().coerceAtLeast(1), (height * density).roundToInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        bitmap.density = metrics.densityDpi
        val canvas = Canvas(bitmap)
        canvas.scale(density, density)
        canvas.block()
        return bitmap
    }

    companion object {
        const val NORMAL = 400
        const val BOLD = 700
        const val HEAVY = 800

        /** The share of its size at the normal font that a line may shrink to. */
        private const val SMALLEST = 0.6f
        private const val MAX_SEGMENTS = 10
        private const val MIN_CHART = 20f
        private const val DOT = 5.5f
    }
}

/** [text] with everything outside [strong] small and grey: "82.4" of "82.4 kg", "3" of "3 / 4 workouts". */
internal fun emphasis(context: Context, text: String, strong: String, rest: Float = 0.6f): CharSequence {
    val from = text.indexOf(strong).coerceAtLeast(0)
    val to = min(text.length, from + strong.length)
    return SpannableString(text).apply {
        for ((start, end) in listOf(0 to from, to to length)) if (start < end) {
            setSpan(RelativeSizeSpan(rest), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(ForegroundColorSpan(context.getColor(R.color.widget_muted)), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }
}

/** Decoded small: a RemoteViews carries its pictures to the launcher. */
private const val FIGURE_PIXELS = 360
private val figures = LruCache<String, Bitmap>(2)

private fun figureStill(context: Context, name: String): Bitmap? = figures.get(name) ?: runCatching {
    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.assets, "figures/$name.webp")) { decoder, _, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        decoder.setTargetSize(FIGURE_PIXELS, FIGURE_PIXELS)
    }
}.getOrNull()?.also { figures.put(name, it) }
