package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.core.Accent
import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.core.loadText
import io.github.alexanderop.eisen.core.motionOf
import io.github.alexanderop.eisen.feature.workout.loadText
import io.github.alexanderop.eisen.feature.workout.targetText
import io.github.alexanderop.eisen.feature.workout.goalText

/*
 * What the app shows outside itself: the home-screen widgets and the launcher
 * shortcuts. All follow saved state and the local calendar, so `update` compares them before and after a change
 * and asks for a redraw (Cmd.RefreshHomeSurfaces) only when they differ. The widget and shortcut
 * adapters draw exactly this and decide nothing.
 */

/**
 * One exercise as the home screen's "Next up" card shows it. [load] is "80kg", "BW" or "BW + 10kg".
 * [reps] are seconds to hold when [timed].
 */
data class WidgetRow(val name: String, val sets: Int, val reps: Int?, val load: String, val timed: Boolean = false, val range: String? = null) {
    /** "5×5", "3×max" or "3×1:00". */
    val scheme: String get() = "$sets×${range ?: targetText(reps, timed)}"
}

/** What the widget shows: the running workout, or the next one as it is set up right now. */
data class WidgetContent(
    val running: Boolean,
    /** The workout the button starts. Null while one runs, or when there is no workout at all. */
    val routineId: String?,
    val name: String,
    val rows: List<WidgetRow>,
    val logged: Int,
    val total: Int,
    /** The colour of the button and the status line, the app's own. */
    val accent: Accent = Accent.LIME,
    /** The figure of the lift that is up, or of the first one after it that has a figure. */
    val figure: String? = null,
    /** The lift [figure] shows, so a widget that names one lift names that one. */
    val pictured: WidgetRow? = null,
) {
    /** A workout without exercises cannot start, like the disabled button on the home screen. */
    val canStart: Boolean get() = running || (routineId != null && rows.isNotEmpty())
}

fun widgetContent(state: AppState): WidgetContent = contentOf(state).copy(accent = state.settings.accent)

private fun contentOf(state: AppState): WidgetContent {
    val unit = state.settings.unit
    val active = state.active
    if (active != null) {
        val sets = active.exercises.flatMap { it.sets }
        val rows = active.exercises.map { log ->
            WidgetRow(log.name, log.sets.size, log.targetReps, loadText(log.equipment == Equipment.BODYWEIGHT, log.weight, unit), log.timed, log.repFloor?.let { log.goalText() })
        }
        val open = active.exercises.indices.filter { null in active.exercises[it].sets }
        val pictured = (open + active.exercises.indices).firstOrNull { motionOf(active.exercises[it].id) != null }
        return WidgetContent(
            running = true,
            routineId = null,
            name = active.name,
            rows = rows,
            logged = sets.count { it != null },
            total = sets.size,
            figure = pictured?.let { motionOf(active.exercises[it].id) },
            pictured = pictured?.let(rows::get),
        )
    }
    // nextRoutine assumes at least one workout. A broken import must not take the widget down with it.
    val next = (state.routines.firstOrNull { it.id == state.nextRoutineId } ?: state.routines.firstOrNull())?.let(state::upcoming)
        ?: return WidgetContent(running = false, routineId = null, name = "Eisen", rows = emptyList(), logged = 0, total = 0)
    val lifts = next.slots.mapNotNull { slot ->
        val exercise = state.findExercise(slot.exerciseId) ?: return@mapNotNull null
        val preview = state.previewLift(next, slot, exercise)
        exercise.id to WidgetRow(exercise.name, preview.sets.size, preview.targetReps,
            loadText(exercise.equipment == Equipment.BODYWEIGHT, preview.weight, unit), exercise.timed,
            preview.repFloor?.let { preview.goalText() })
    }
    val pictured = lifts.firstOrNull { (id) -> motionOf(id) != null }
    return WidgetContent(running = false, routineId = next.id, name = next.name, rows = lifts.map { it.second }, logged = 0, total = 0,
        figure = pictured?.let { motionOf(it.first) }, pictured = pictured?.second)
}

/**
 * A launcher shortcut. [routineId] is the workout it starts; null resumes the running one, the same
 * way the widget's button does. Its place in the list is its rank.
 */
data class ShortcutSpec(val id: String, val shortLabel: String, val longLabel: String, val routineId: String?)

/** Launchers show four at most. The phone may allow fewer; the adapter cuts the list to that. */
const val MAX_SHORTCUTS = 4

/** During a workout only "Resume". Otherwise one per workout, the one offered next first. */
fun shortcutsOf(state: AppState): List<ShortcutSpec> {
    if (state.active != null) return listOf(ShortcutSpec("resume", "Resume", "Resume workout", routineId = null))
    val routines = state.routines
    val next = routines.firstOrNull { it.id == state.nextRoutineId } ?: routines.firstOrNull() ?: return emptyList()
    return (listOf(next) + routines.filter { it.id != next.id }).take(MAX_SHORTCUTS).map { routine ->
        // Android refuses a shortcut without a label.
        val name = routine.name.ifBlank { "Workout" }
        ShortcutSpec("routine-${routine.id}", name, "Start $name", routine.id)
    }
}

/** The redraw of the widgets and shortcuts for the dated model. */
fun refreshHomeSurfaces(model: Model): Cmd.RefreshHomeSurfaces =
    Cmd.RefreshHomeSurfaces(widgetContent(model.state), shortcutsOf(model.state), wellnessWidgetContent(model))
