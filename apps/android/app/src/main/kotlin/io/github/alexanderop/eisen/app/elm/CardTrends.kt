package io.github.alexanderop.eisen.app.elm

import java.time.LocalDate

/** Monday first. The last row stops today so future days never look missed. */
data class StreakHistory(val sessions: List<List<Int>>, val best: Int, val runs: List<WeekRun> = emptyList())

internal fun longestWeekRun(days: List<LocalDate>): Int {
    val mondays = days.map { it.minusDays(it.dayOfWeek.value - 1L) }.toSortedSet()
    var best = 0
    var run = 0
    var previous: LocalDate? = null
    for (monday in mondays) {
        run = if (previous?.plusWeeks(1) == monday) run + 1 else 1
        best = maxOf(best, run)
        previous = monday
    }
    return best
}

/** Average of recorded readings only, including the selected day. */
internal fun rollingWeights(points: List<CardPoint>): List<Double> =
    points.mapIndexed { i, point ->
        points.subList(0, i + 1).takeLastWhile { it.date > point.date.minusDays(7) }
            .mapNotNull { it.value }.average()
    }
