package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.app.state.MAX_DAILY_STEPS
import io.github.alexanderop.eisen.app.state.validStepDay
import io.github.alexanderop.eisen.feature.food.localDay
import java.time.Instant
import java.time.LocalDate

const val STEP_DAYS = 28

/** Only the opt-in survives a restart. Readings are a snapshot of Health Connect, never written back. */
data class StepSync(
    val enabled: Boolean = false,
    val request: String? = null,
    val totals: Map<String, Int> = emptyMap(),
    val notice: String? = null,
)

fun Model.stepTotal(day: String): Int? = state.dailySteps[day] ?: health.steps.totals[day]

internal fun stepCard(model: Model, historyStart: LocalDate? = null): ProgressCard {
    val end = LocalDate.ofEpochDay(planningToday(model))
    // The chart can show old manual totals, without expanding Health Connect permissions or its read window.
    val start = historyStart ?: end.minusDays(STEP_DAYS - 1L)
    val points = generateSequence(start) { it.plusDays(1) }.takeWhile { it <= end }.map { date ->
        CardPoint(date, model.stepTotal(date.toString())?.toDouble())
    }.toList()
    return ProgressCard("steps", "Steps", CardGroup.ACTIVITY, "steps", "Daily step count", points, model.state.stepGoal)
}

internal fun steps(msg: Msg.Steps, model: Model, env: Env): Next {
    val sync = model.health.steps
    fun show(next: StepSync) = model.health { it.copy(steps = next) }
    fun off(notice: String? = null) = show(StepSync(notice = notice)) and
        if (sync.enabled) listOf(Cmd.SaveStepsEnabled(false)) else emptyList()
    fun read(id: String): Next {
        val until = Instant.ofEpochMilli(env.now).atZone(env.zone).toLocalDateTime()
        return show(sync.copy(request = id, notice = null)) and Cmd.Health(HealthJob.ReadSteps(id, until))
    }
    return when (msg) {
        is Msg.Steps.Log -> {
            if (!validStepDay(msg.day) || msg.day > localDay(env.now, env.zone) ||
                (msg.total != null && msg.total !in 0..MAX_DAILY_STEPS) || model.state.dailySteps[msg.day] == msg.total) return model.only()
            val previous = model.state.dailySteps[msg.day]
            val changed = model.copy(now = env.now, zone = env.zone).withState {
                it.copy(dailySteps = if (msg.total == null) it.dailySteps - msg.day else it.dailySteps + (msg.day to msg.total))
            }
            if (msg.total != null || previous == null) return changed.only()
            changed.undo { it.copy(deletedSteps = msg.day to previous) } and
                recordDeleted("Manual steps removed", Msg.Steps.UndoDelete, "steps")
        }
        Msg.Steps.UndoDelete -> {
            val deleted = model.undo.deletedSteps ?: return model.only()
            val cleared = model.undo { it.copy(deletedSteps = null) }
            if (deleted.first in model.state.dailySteps) return cleared.only()
            cleared.withState { it.copy(dailySteps = it.dailySteps + deleted) }.only()
        }
        is Msg.Steps.Goal -> if (msg.total == model.state.stepGoal || (msg.total != null && msg.total !in 1..MAX_DAILY_STEPS)) model.only()
            else model.withState { it.copy(stepGoal = msg.total) }.only()
        Msg.Steps.Connect -> {
            if (sync.enabled || sync.request != null || model.health.availability != HealthAvailability.AVAILABLE) return model.only()
            val id = env.newId()
            show(sync.copy(request = id, notice = null)) and Cmd.Ui(UiEvent.RequestStepsPermission(id))
        }
        Msg.Steps.Refresh -> if (!sync.enabled || sync.request != null) model.only() else read(env.newId())
        Msg.Steps.Disconnect -> off()
        is Msg.Steps.Permission -> when {
            msg.id != sync.request -> model.only()
            !msg.granted -> off("Allow step access in Health Connect or enter a daily total.")
            else -> read(msg.id)
        }
        is Msg.Steps.Read -> {
            if (msg.id != sync.request) return model.only()
            if (msg.totals == null) return show(sync.copy(request = null, totals = emptyMap(), notice = "Couldn’t refresh steps. Try again.")).only()
            val end = LocalDate.parse(localDay(env.now, env.zone))
            val range = end.minusDays(STEP_DAYS - 1L).toString()..end.toString()
            val totals = msg.totals.filter { (day, value) -> day in range && validStepDay(day) && value in 0..MAX_DAILY_STEPS }
            val notice = if (totals.isEmpty()) "No steps found in Health Connect yet." else null
            show(StepSync(enabled = true, totals = totals, notice = notice)) and
                if (sync.enabled) emptyList() else listOf(Cmd.SaveStepsEnabled(true))
        }
    }
}
