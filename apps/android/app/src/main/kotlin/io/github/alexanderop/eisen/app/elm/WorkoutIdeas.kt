package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.feature.timer.wod.Gear
import io.github.alexanderop.eisen.feature.timer.wod.IdeaFilters
import io.github.alexanderop.eisen.feature.timer.wod.Wod
import io.github.alexanderop.eisen.feature.timer.wod.findWod
import io.github.alexanderop.eisen.feature.timer.wod.wod
import io.github.alexanderop.eisen.feature.timer.wod.workoutIdea

enum class IdeaPage { CLOSED, FILTERS, PREVIEW }
data class WorkoutIdea(val filters: IdeaFilters, val workout: Wod)
data class IdeaBrowser(
    val page: IdeaPage = IdeaPage.CLOSED,
    val history: List<WorkoutIdea> = emptyList(),
    val filters: IdeaFilters = IdeaFilters(),
    val kept: String? = null,
    val noMatch: Boolean = false,
) {
    val current get() = history.lastOrNull()?.workout
}

sealed interface IdeaAction {
    data object Open : IdeaAction
    data object Back : IdeaAction
    data object Filters : IdeaAction
    data class Change(val filters: IdeaFilters) : IdeaAction
    data object Generate : IdeaAction
    data class Keep(val id: String) : IdeaAction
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
        is IdeaAction.Keep -> if (!preview || current?.items?.none { it.exerciseId == action.id } != false) model.only()
            else show(browser.copy(kept = action.id.takeUnless { it == browser.kept }, noMatch = false))
        IdeaAction.Previous -> {
            if (!preview || browser.history.size < 2) return model.only()
            val earlier = browser.history.dropLast(1)
            show(IdeaBrowser(IdeaPage.PREVIEW, earlier, earlier.last().filters))
        }
        IdeaAction.Generate -> {
            if (browser.page == IdeaPage.CLOSED) return model.only()
            val filters = browser.filters
            val kept = browser.kept.takeIf { preview }
            val recent = model.state.timerSessions.asSequence().mapNotNull { it.wodId }.take(3)
                .mapNotNull { findWod(model.state.wods, it) }.flatMap { it.items }.map { it.exerciseId }.toSet()
            val idea = workoutIdea(filters, env.newSeed(), env.newId(), browser.history.map { it.workout }, kept, recent)
                ?: return show(browser.copy(noMatch = true))
            val history = browser.history.takeLast(29) + WorkoutIdea(filters, idea)
            val next = IdeaBrowser(IdeaPage.PREVIEW, history, filters, kept)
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
