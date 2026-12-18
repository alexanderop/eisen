package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.feature.workout.completedLoad
import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.core.convert
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.formatNumber
import io.github.alexanderop.eisen.core.holdText
import io.github.alexanderop.eisen.feature.workout.longestHold
import io.github.alexanderop.eisen.feature.workout.recordEvents
import io.github.alexanderop.eisen.feature.workout.totalReps
import io.github.alexanderop.eisen.feature.timer.wod.bestText
import java.time.Instant
import java.time.LocalDate

/** Compare Monday–Wednesday to Monday–Wednesday, and a completed month to the entire preceding month. */
internal fun comparisonRange(range: RecapRange): RecapRange {
    val previous = recapRange(range.start, range.period, -1)
    val end = when (range.period) {
        RecapPeriod.WEEK -> range.end.minusWeeks(1)
        RecapPeriod.MONTH -> if (range.end.dayOfMonth == range.end.lengthOfMonth()) previous.end else range.end.minusMonths(1)
        RecapPeriod.YEAR -> range.end.minusYears(1)
    }
    return previous.copy(end = end)
}

data class PersonalBest(val name: String, val date: String, val result: String)

data class ProgressOverview(
    val previous: Recap,
    val records: List<PersonalBest>,
    val goals: List<GoalProgress>,
)

internal fun personalBests(model: Model, range: RecapRange): List<PersonalBest> {
    val unit = model.state.settings.unit
    // A personal best must beat the lifter's entire earlier history, even outside the selected period.
    val records = recordEvents(model.state.history).asReversed().mapNotNull { event ->
        val workout = event.workout
        val day = Instant.ofEpochMilli(workout.startedAt).atZone(model.zone).toLocalDate()
        if (day !in range.start..range.end || workout.startedAt > model.now) return@mapNotNull null
        val log = event.log
        val value = when {
            log.equipment != Equipment.BODYWEIGHT -> "${formatNumber(convert(log.completedLoad(), workout.unit, unit))} ${unit.label}"
            log.timed -> holdText(longestHold(log))
            else -> counted(totalReps(log), "rep")
        }
        PersonalBest(log.name, shortDay(day.toString(), today(model)), value)
    }
    val wodRecords = model.state.timerSessions.mapNotNull { session ->
        if (session.wodId == null || session.startedAt > model.now) return@mapNotNull null
        val day = Instant.ofEpochMilli(session.startedAt).atZone(model.zone).toLocalDate()
        if (day !in range.start..range.end || !wasWodRecord(model.state.timerSessions, session)) return@mapNotNull null
        PersonalBest(session.name, shortDay(day.toString(), today(model)), bestText(session))
    }
    return records + wodRecords
}

fun progressOverview(model: Model, range: RecapRange): ProgressOverview {
    val currentWeek = recapRange(LocalDate.parse(today(model)), RecapPeriod.WEEK, 0)
    return ProgressOverview(
        previous = recap(model, comparisonRange(range)),
        records = personalBests(model, range),
        goals = if (range == currentWeek) weekProgress(model) else emptyList(),
    )
}
