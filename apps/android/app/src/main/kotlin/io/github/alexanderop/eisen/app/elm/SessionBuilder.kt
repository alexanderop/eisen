package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.feature.timer.*
import io.github.alexanderop.eisen.feature.timer.wod.*
import io.github.alexanderop.eisen.feature.workout.*

data class SessionChoice(val title: String, val category: String, val steps: List<ActivityBlock>)

fun sessionChoices(model: Model): List<SessionChoice> = buildList {
    fun choice(name: String, category: String, steps: List<ActivityBlock>) {
        if (validBlocks(steps)) add(SessionChoice(name, category, steps))
    }
    fun step(name: String, category: String, block: ActivityBlock) = choice(name, category, listOf(block))
    fun timer(name: String, config: TimerConfig, wod: Wod? = null) {
        val lines = wod?.let { wodLines(it, wodFind(model), model.state.settings.unit) }.orEmpty()
        if (wod != null && lines.size != wod.items.size) return
        // A combined session knows a 4×4 as rounds with a warm-up and a cooldown.
        val format = if (config.mode == TimerMode.NORWEGIAN) TimerMode.TABATA.title else config.mode.title
        val guide = SessionGuide(format, timerSeconds(config) ?: 1200, lines,
            wod?.let { wodRounds(it) } ?: config.rounds, config.work, config.rest, wod?.scheme.orEmpty(), config.warmup, config.cooldown)
        step(name, if (wod == null) "Timers" else "WODs", guidedBlock(name, guide))
    }

    model.state.activitySessions.distinctBy { it.routine }.forEach {
        choice(it.routine.name, "Recent", it.routine.forRepeat().blocks)
    }
    model.state.activityRoutines.forEach { choice(it.name, "Saved", it.forRepeat().blocks) }
    model.state.timerPresets.forEach { timer(it.name, it.config) }
    model.state.wods.forEach { timer(wodName(it), it.timer, it) }
    model.state.routines.forEach { routine ->
        val lines = routine.slots.mapNotNull { slot ->
            val exercise = findExercise(model, slot.exerciseId) ?: return@mapNotNull null
            "${exercise.name} · ${slot.sets} × ${targetText(slot.reps, exercise.timed)}"
        }
        step(routine.name, "Strength", guidedBlock(routine.name, SessionGuide("Strength", 1800, lines)))
    }
    cardioSports.forEach {
        step(it, "Cardio", ActivityBlock(it, 15, mode = TrainingMode.COUNTDOWN))
    }
    listOf("Warm-up" to 15, "Cooldown" to 15, "Rest" to 2).forEach { (name, minutes) ->
        step(name, "Recovery", ActivityBlock(name, minutes, mode = TrainingMode.COUNTDOWN))
    }
    TIMER_MODES.forEach { timer(it.title, lastTimerConfig(model, it)) }
    WOD_LIBRARY.forEach { timer(wodName(it), it.timer, it) }
    exercises(model).forEach { ex ->
        step(ex.name, "Strength", guidedBlock(ex.name, SessionGuide("Strength", 600, listOf(ex.name))))
    }
}
