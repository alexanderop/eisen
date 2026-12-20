package io.github.alexanderop.eisen.feature.food.ui

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import io.github.alexanderop.eisen.core.Accent
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/** Export and preview use the same pixels. Keep the top and bottom clear for story controls. */
internal fun drawFoodStory(resources: Resources, icons: List<Int>, date: LocalDate, title: String, color: Accent): Bitmap {
    val bitmap = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(color.color.toInt())
    val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color.onColor.toInt()
        typeface = Typeface.DEFAULT_BOLD
        textSize = 36f
    }
    canvas.drawText("LAST 28 DAYS", 66f, 190f, ink)
    ink.textAlign = Paint.Align.RIGHT
    canvas.drawText(date.format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH)).uppercase(), 1014f, 190f, ink)
    canvas.drawText("FOOD DIARY", 1014f, 1742f, ink)
    ink.strokeWidth = 3f
    ink.alpha = 100
    canvas.drawLine(66f, 222f, 1014f, 222f, ink)
    canvas.drawLine(66f, 1660f, 1014f, 1660f, ink)
    ink.alpha = 255
    ink.typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD_ITALIC)
    ink.textSize = 78f
    ink.textAlign = Paint.Align.LEFT
    canvas.drawText("EISEN", 66f, 1752f, ink)
    ink.textAlign = Paint.Align.CENTER
    val heading = title.uppercase()
    ink.textSize = 122f
    if (ink.measureText(heading) > 936f) ink.textSize *= 936f / ink.measureText(heading)
    canvas.drawText(heading, 540f, 332f - (ink.ascent() + ink.descent()) / 2, ink)

    val rows = when (icons.size) {
        1, 2 -> listOf(icons.size)
        3 -> listOf(2, 1)
        4 -> listOf(2, 2)
        5 -> listOf(3, 2)
        6 -> listOf(2, 2, 2)
        7 -> listOf(2, 3, 2)
        8 -> listOf(3, 2, 3)
        9 -> listOf(3, 3, 3)
        else -> listOf(3, 2, 3, 2)
    }
    val height = 1210f / rows.size
    val angles = listOf(8f, -13f, 15f, -6f, -16f)
    var index = 0
    rows.forEachIndexed { row, count ->
        val width = minOf(964f / count, height * 1.32f)
        repeat(count) { column ->
            val x = 540f + (column - (count - 1) / 2f) * width
            val y = 425f + (row + .5f) * height
            val image = requireNotNull(BitmapFactory.decodeResource(resources, icons[index]))
            canvas.save()
            canvas.rotate(angles[index % angles.size], x, y)
            canvas.sticker(image, x, y, minOf(width, height) * .91f)
            canvas.restore()
            index++
        }
    }
    return bitmap
}

private fun Canvas.sticker(image: Bitmap, x: Float, y: Float, size: Float) {
    val scale = size / maxOf(image.width, image.height)
    val w = image.width * scale / 2
    val h = image.height * scale / 2
    val bounds = RectF(x - w, y - h, x + w, y + h)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { color = Color.WHITE }
    val mask = image.extractAlpha()
    // Expand the silhouette in all directions to make a white sticker edge.
    repeat(16) {
        val angle = it * Math.PI / 8
        bounds.offsetTo(x - w + 8f * cos(angle).toFloat(), y - h + 8f * sin(angle).toFloat())
        drawBitmap(mask, null, bounds, paint)
    }
    bounds.offsetTo(x - w, y - h)
    drawBitmap(image, null, bounds, paint)
}
