package io.github.alexanderop.eisen.feature.share.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import io.github.alexanderop.eisen.app.elm.Recap
import io.github.alexanderop.eisen.app.elm.RecapPeriod
import io.github.alexanderop.eisen.app.elm.recapTime
import io.github.alexanderop.eisen.core.Accent
import io.github.alexanderop.eisen.core.counted

private const val RIGHT = WIDTH - PAD
private const val INK = Palette.FOREGROUND
private const val DIM = Palette.MUTED

/** One portrait card, with at most twelve rows and four sports. The file keeps the complete log. */
fun drawRecapImage(report: Recap, accent: Accent): Bitmap {
    val rowHeight = if (report.rows.size > 7) 58f else 74f
    val details = listOfNotNull(listOfNotNull(report.lifting, report.distance).joinToString("   ·   ").ifEmpty { null }, report.food)
    val sports = if (report.sports.size <= 4) report.sports else report.sports.take(3) +
        ("Other sports" to report.sports.drop(3).sumOf { it.second })
    val height = maxOf(1350, (886 + report.rows.size * rowHeight + sports.size * 56 + details.size * 46).toInt())
    val bitmap = Bitmap.createBitmap(WIDTH, height, Bitmap.Config.ARGB_8888)
    with(Card(Canvas(bitmap), accent)) {
        background(height)
        barbell(PAD, 61f, 62f, primary)
        font(800, 28f, 5f)
        text("EISEN", PAD + 84f, 91f, primary)
        font(700, 26f, 3f)
        text("${report.range.period.label.uppercase()} IN REVIEW", RIGHT, 91f, INK, Paint.Align.RIGHT)
        font(800, 72f, -2f)
        if (measure(report.range.title) > INNER) font(800, 57f, -1f)
        text(report.range.title, PAD, 203f, INK)
        font(500, 33f)
        val summary = report.summary.joinToString("   ·   ")
        if (measure(summary) > INNER) font(500, 26f)
        text(summary, PAD, 265f, DIM)

        fill(PAD, 312f, INNER, 224f, 32f, Palette.CARD)
        stroke(PAD, 312f, INNER, 224f, 32f, Palette.BORDER, 2f)
        val readings = report.measured
        val hasWeights = readings.isNotEmpty()
        if (report.activeDays == 0 && hasWeights) {
            metric(PAD + 36f, "AVERAGE WEIGHT", report.average.orEmpty(), counted(readings.size, "weigh-in"))
        } else {
            metric(PAD + 36f, "TRAINING TIME", recapTime(report.seconds), counted(report.sessions, "session"))
        }
        when (readings.size) {
            0 -> metric(PAD + 498f, "ACTIVE DAYS", report.activeDays.toString(), "of ${report.days.size} calendar days")
            1 -> metric(PAD + 498f, "WEIGHT", readings.first().weight.orEmpty(), readings.first().label)
            else -> metric(PAD + 498f, "WEIGHT CHANGE", report.change.orEmpty(),
                "${readings.first().weight} → ${readings.last().weight} · first to last")
        }

        font(700, 23f, 2f)
        val weekly = report.range.period == RecapPeriod.WEEK
        text(when (report.range.period) {
            RecapPeriod.WEEK -> "DAY"
            RecapPeriod.MONTH -> "WEEK"
            RecapPeriod.YEAR -> "MONTH"
        }, PAD, 614f, DIM)
        val peak = report.rows.maxOf { it.seconds }.coerceAtLeast(1L)
        if (hasWeights) {
            text(if (weekly) "WEIGHT" else "LAST WT", 475f, 614f, DIM, Paint.Align.RIGHT)
            text("CHANGE", 665f, 614f, DIM, Paint.Align.RIGHT)
        } else {
            text("TRAINING TIME", 340f, 614f, DIM)
        }
        text("SESS.", 804f, 614f, DIM, Paint.Align.RIGHT)
        text("TIME", RIGHT, 614f, DIM, Paint.Align.RIGHT)
        var y = 644f
        for (row in report.rows) {
            fill(PAD, y, INNER, 2f, 1f, Palette.BORDER)
            val mid = y + rowHeight / 2
            font(600, 32f)
            middleText(row.label, PAD, mid, INK)
            if (hasWeights) {
                middleText(row.weight ?: "—", 475f, mid, if (row.weight == null) DIM else INK, Paint.Align.RIGHT)
                middleText(row.change ?: "—", 665f, mid, if (row.change == null) DIM else primary, Paint.Align.RIGHT)
            } else {
                fill(340f, mid - 7f, 325f, 14f, 7f, Palette.BORDER)
                fill(340f, mid - 7f, 325f * row.seconds / peak, 14f, 7f, primary)
            }
            middleText(row.sessions.toString(), 804f, mid, if (row.sessions > 0) INK else DIM, Paint.Align.RIGHT)
            font(600, 28f)
            val time = if (row.seconds > 0) recapTime(row.seconds) else "—"
            if (measure(time) > 180f) font(600, 23f)
            middleText(time, RIGHT, mid, INK, Paint.Align.RIGHT)
            y += rowHeight
        }
        font(500, 26f)
        val note = when {
            !hasWeights -> "Time logged across workouts, timers and activities"
            weekly -> "Change from the previous day · — when unavailable"
            else -> "Last weigh-in and first-to-last change within each row"
        }
        text(note, PAD, y + 38f, DIM)
        y += 114f
        val maxTime = sports.maxOfOrNull { it.second }?.coerceAtLeast(1L) ?: 1L
        for ((sport, seconds) in sports) {
            font(600, 30f)
            text(fit(sport, 290f), PAD, y, INK)
            fill(390f, y - 18f, 370f, 14f, 7f, Palette.BORDER)
            fill(390f, y - 18f, 370f * seconds / maxTime, 14f, 7f, primary)
            text(recapTime(seconds), RIGHT, y, INK, Paint.Align.RIGHT)
            y += 56f
        }
        font(500, 30f)
        for (line in details) {
            text(fit(line, INNER), PAD, y + 18f, INK)
            y += 46f
        }
        font(600, 25f, 1f)
        text("Tracked with Eisen", PAD, height - 58f, DIM)
        text("Through ${report.range.end}", RIGHT, height - 58f, DIM, Paint.Align.RIGHT)
    }
    return bitmap
}

private fun Card.metric(x: Float, label: String, value: String, note: String) {
    font(700, 25f, 2f)
    text(label, x, 368f, DIM)
    var size = 68f
    font(800, size, -1f)
    while (measure(value) > 410 && size > 32f) {
        size -= 2f
        font(800, size, -1f)
    }
    text(value, x, 448f, primary)
    font(500, 28f)
    if (measure(note) > 410f) font(500, 23f)
    text(note, x, 493f, DIM)
}
