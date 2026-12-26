package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.core.muscleUse
import io.github.alexanderop.eisen.feature.timer.wod.Gear
import io.github.alexanderop.eisen.feature.timer.wod.Idea
import io.github.alexanderop.eisen.feature.timer.wod.IdeaFilters
import io.github.alexanderop.eisen.feature.timer.wod.BodyPart
import io.github.alexanderop.eisen.feature.timer.wod.Wod
import io.github.alexanderop.eisen.feature.timer.wod.findWod
import io.github.alexanderop.eisen.feature.timer.wod.swapMovement
import io.github.alexanderop.eisen.feature.timer.wod.bodyPartOf
import io.github.alexanderop.eisen.feature.timer.wod.wod
import io.github.alexanderop.eisen.feature.timer.wod.workoutIdea

enum class IdeaPage { CLOSED, FILTERS, PREVIEW }

/** An idea with the filters it came from. [dropped]: movements swapped out of it, so a swap does not bring them straight back. */
data class WorkoutIdea(val filters: IdeaFilters, val idea: Idea, val dropped: Set<String> = emptySet()) {
    val workout get() = idea.workout
}
data class IdeaBrowser(
    val page: IdeaPage = IdeaPage.CLOSED,
    val history: List<WorkoutIdea> = emptyList(),
    val filters: IdeaFilters = IdeaFilters(),
    val noMatch: Boolean = false,
) {
    val shown get() = history.lastOrNull()
    val current get() = shown?.workout
}

sealed interface IdeaAction {
    data object Open : IdeaAction
    data object Back : IdeaAction
    data object Filters : IdeaAction
    data class Change(val filters: IdeaFilters) : IdeaAction
    data object Generate : IdeaAction
    /** Another movement in this place. It is a new idea, so Previous takes it back. */
    data class Swap(val index: Int) : IdeaAction
    data object Previous : IdeaAction
    data class Save(val id: String, val name: String) : IdeaAction
    data object Start : IdeaAction
}

internal fun ideaStep(action: IdeaAction, model: Model, env: Env): Next {
    if (model.wods.draft != null || model.wods.detail != null || model.timerSetup != null ||
        model.nav.tab != Tab.TIMER || model.nav.timerPage != TimerPage.WODS) return model.only()
    val browser = model.wods.ideas
    val current = browser.current
    val preview = browser.page == IdeaPage.PREVIEW
    fun show(next: IdeaBrowser) = model.wods { it.copy(ideas = next, suggesting = false) }.only()
    return when (action) {
        IdeaAction.Open -> {
            val gear = Gear.entries.filterTo(mutableSetOf()) { it != Gear.NONE && it.name in model.state.settings.wodGear }
            show(if (current == null) IdeaBrowser(IdeaPage.FILTERS, filters = IdeaFilters(gear))
                else browser.copy(page = IdeaPage.PREVIEW, noMatch = false))
        }
        IdeaAction.Back -> {
            val cancel = browser.page == IdeaPage.FILTERS && current != null
            show(browser.copy(page = if (cancel) IdeaPage.PREVIEW else IdeaPage.CLOSED, noMatch = false,
                filters = browser.history.lastOrNull()?.filters ?: IdeaFilters()))
        }
        IdeaAction.Filters -> if (!preview) model.only() else show(browser.copy(page = IdeaPage.FILTERS, noMatch = false))
        is IdeaAction.Change -> if (browser.page != IdeaPage.FILTERS) model.only()
            else show(browser.copy(filters = action.filters, noMatch = false))
        is IdeaAction.Swap -> {
            val shown = browser.shown
            if (!preview || shown == null) return model.only()
            val out = shown.workout.items.getOrNull(action.index)?.exerciseId ?: return model.only()
            val dropped = shown.dropped + out
            val idea = swapMovement(shown.filters, shown.idea, action.index, env.newSeed(), env.newId(), dropped) ?: return model.only()
            show(browser.copy(history = browser.history.takeLast(29) + WorkoutIdea(shown.filters, idea, dropped), noMatch = false))
        }
        IdeaAction.Previous -> {
            if (!preview || browser.history.size < 2) return model.only()
            val earlier = browser.history.dropLast(1)
            show(IdeaBrowser(IdeaPage.PREVIEW, earlier, earlier.last().filters))
        }
        IdeaAction.Generate -> {
            if (browser.page == IdeaPage.CLOSED) return model.only()
            val filters = browser.filters
            val recent = model.state.timerSessions.asSequence().mapNotNull { it.wodId }.take(3)
                .mapNotNull { findWod(model.state.wods, it) }.flatMap { it.items }.map { it.exerciseId }.toSet()
            val idea = workoutIdea(filters, env.newSeed(), env.newId(), browser.history.map { it.idea }, recent)
                ?: return show(browser.copy(noMatch = true))
            val history = browser.history.takeLast(29) + WorkoutIdea(filters, idea)
            val next = IdeaBrowser(IdeaPage.PREVIEW, history, filters)
            val gear = filters.gear.mapTo(mutableSetOf()) { it.name }
            model.wods { it.copy(ideas = next) }.withState { it.copy(settings = it.settings.copy(wodGear = gear)) }.only()
        }
        is IdeaAction.Save -> {
            if (!preview || current == null || current.id != action.id || action.name.isBlank()) return model.only()
            val saved = wod(current.copy(name = action.name))
            val next = model.withState { state ->
                if (findWod(state.wods, saved.id) != null) state else state.copy(wods = state.wods + saved)
            }
            next.wods { it.copy(ideas = browser.copy(page = IdeaPage.CLOSED), detail = saved.id,
                query = "", suggesting = false, filter = WodFilter.ALL) }.only()
        }
        IdeaAction.Start -> if (!preview || current == null || model.pendingStart != null) model.only()
            else startWod(model, findWod(model.state.wods, current.id) ?: current, env)
    }
}

private const val REST_DAYS = 7L
private const val KNOWN_DAYS = 28L

/**
 * The two muscle groups with the fewest sets in the last seven days, from logged lifting and from finished WODs that
 * are still in the library. Null when nothing was logged in four weeks: then everything is equally untrained.
 */
fun leastTrained(model: Model): Set<BodyPart>? {
    val today = planningToday(model)
    val sets = BodyPart.entries.associateWith { 0 }.toMutableMap()
    var known = false
    fun credit(id: String, at: Long, count: Int) {
        val ago = today - model.epochDay(at)
        val target = muscleUse(id)?.primary?.let(::bodyPartOf) ?: return
        if (count <= 0 || ago !in 0 until KNOWN_DAYS) return
        known = true
        if (ago < REST_DAYS) sets[target] = sets.getValue(target) + count
    }
    for (workout in model.state.history) for (log in workout.exercises) credit(log.id, workout.startedAt, log.sets.count { it != null })
    for (session in model.state.timerSessions) {
        val done = session.wodId?.let { findWod(model.state.wods, it) } ?: continue
        for (item in done.items) credit(item.exerciseId, session.startedAt, session.rounds.coerceIn(1, 5))
    }
    return if (known) sets.entries.sortedBy { it.value }.take(2).map { it.key }.toSet() else null
}
