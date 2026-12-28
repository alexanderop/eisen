package io.github.alexanderop.eisen.app.elm

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Rolling calendar months, anchored to the lifter's local today (not the last logged reading). */
enum class HistoryRange(val months: Long?) {
    MONTH(1), THREE_MONTHS(3), YEAR(12), ALL(null);

    fun start(today: LocalDate): LocalDate? = months?.let(today::minusMonths)
    fun days(today: LocalDate): Long? = start(today)?.let { ChronoUnit.DAYS.between(it, today) }

    fun contains(date: LocalDate, today: LocalDate): Boolean = date <= today &&
        (start(today)?.let { date >= it } ?: true)

    companion object {
        val monthRanges = listOf(MONTH, THREE_MONTHS, YEAR)
    }
}

fun ProgressCard.history(range: HistoryRange, today: LocalDate): List<CardPoint> =
    points.filter { range.contains(it.date, today) }
