package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.core.MAX_WEIGHT
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.feature.workout.MAX_BAR
import io.github.alexanderop.eisen.feature.workout.MAX_INCREMENT
import io.github.alexanderop.eisen.feature.workout.MAX_REST_SECONDS
import io.github.alexanderop.eisen.feature.workout.RECOVERED_UNDER
import io.github.alexanderop.eisen.feature.workout.logWithin
import io.github.alexanderop.eisen.feature.workout.slotWithin
import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.app.state.Loaded
import io.github.alexanderop.eisen.feature.workout.Slot
import io.github.alexanderop.eisen.feature.workout.Routine
import io.github.alexanderop.eisen.feature.workout.convertProgress
import io.github.alexanderop.eisen.core.customExercise
import io.github.alexanderop.eisen.feature.workout.defaultSlot
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.app.state.loadState
import io.github.alexanderop.eisen.core.unitDefaults

/*
 * The Msgs that edit the saved data: routines, exercises, history, settings, backups, and the
 * Health Connect switch. They mirror the PWA's store.ts. Because the state is immutable, a change
 * names what it changes by id or index where the web mutates an object.
 */

/**
 * The list with the item at [from] taken out and put back at [to]. The same list when an index
 * is outside it, so a stale index from a drag or an old screen changes nothing.
 */
internal fun <T> List<T>.moved(from: Int, to: Int): List<T> {
    if (from !in indices || to !in indices || from == to) return this
    return toMutableList().apply { add(to, removeAt(from)) }
}

internal fun <T> List<T>.replaced(index: Int, value: T): List<T> = mapIndexed { at, item -> if (at == index) value else item }

/** The same model when nothing changed, so a Msg that does nothing hands back what it got. */
internal fun Model.withState(change: (AppState) -> AppState): Model {
    val next = change(state)
    return if (next == state) this else copy(state = next)
}

/** The state with its settings changed. */
internal inline fun AppState.settings(change: (io.github.alexanderop.eisen.app.state.Settings) -> io.github.alexanderop.eisen.app.state.Settings): AppState = copy(settings = change(settings))

private fun Model.routine(id: String) = nav.draftRoutine?.takeIf { it.id == id } ?: state.routines.find { it.id == id }

private fun Model.editRoutine(id: String, added: String? = null, change: (Routine) -> Routine): Model {
    val current = routine(id) ?: return this
    val edited = change(current)
    if (edited == current) return this
    if (nav.draftRoutine?.id == id) return nav { it.copy(draftRoutine = edited) }
    return withState { state ->
        val ready = if (added == null) state else state.ensureProgress(added)
        ready.copy(routines = ready.routines.map { if (it.id == id) edited else it })
    }
}

private fun beginRoutine(model: Model, source: String?, env: Env): Next {
    val workout = model.state.history.find { it.id == source }
    if (source != null && workout == null) return model.only()
    val slots = workout?.exercises.orEmpty().mapNotNull { log ->
        val reps = log.sets.filterNotNull()
        if (reps.isEmpty() || model.state.findExercise(log.id) == null) null
        else slotWithin(Slot(log.id, reps.size, reps.first().takeIf { it > 0 }), log.timed)
    }
    val draft = Routine(env.newId(), workout?.name.orEmpty().take(ROUTINE_NAME_LENGTH), slots)
    return model.closeFinish().nav {
        it.copy(tab = Tab.WORKOUTS, routine = null, draftRoutine = draft, trainPage = TrainPage.STRENGTH)
    }.only()
}

private fun saveRoutine(model: Model, msg: Msg.Routines.Save, env: Env): Next {
    val draft = model.nav.draftRoutine ?: return model.only()
    if (draft.id != msg.id || draft.slots.isEmpty() || draft.slots.any { model.state.findExercise(it.exerciseId) == null }) return model.only()
    if (msg.start && (workoutRunning(model) || model.state.liveTraining != null)) return model.only()
    val routine = draft.copy(name = draft.name.trim().ifEmpty { "Workout ${model.state.routines.size + 1}" })
    val saved = model.nav { it.copy(draftRoutine = null) }.withState { state ->
        val ready = routine.slots.fold(state) { acc, slot -> acc.ensureProgress(slot.exerciseId) }
        ready.copy(routines = ready.routines + routine, nextRoutineId = if (msg.start) routine.id else ready.nextRoutineId)
    }
    return if (msg.start) workout(WorkoutEvent.Start, saved, env)
    else saved and Cmd.Ui(UiEvent.Snackbar("Routine saved · ${routine.name}"))
}

private fun startEmpty(model: Model, id: String, env: Env): Next {
    val closed = model.nav { it.copy(pickingFirst = false) }
    val exercise = model.state.findExercise(id) ?: return closed.only()
    val slot = if (exercise.timed) defaultSlot(exercise).copy(sets = 1) else Slot(id, 1, null)
    return workout(WorkoutEvent.Start, closed, env, Routine(FREE_WORKOUT, "My workout", listOf(slot)))
}

// Routines

internal fun routines(msg: Msg.Routines, model: Model, env: Env): Next = when (msg) {
    is Msg.Routines.Adjust -> adjustLift(model, msg)
    is Msg.Routines.UndoAdjustment -> undoLift(model, msg)
    is Msg.Routines.Begin -> beginRoutine(model, msg.workoutId, env)
    is Msg.Routines.Save -> saveRoutine(model, msg, env)
    is Msg.Routines.PickFirst -> model.nav { it.copy(pickingFirst = msg.open) }.only()
    is Msg.Routines.StartEmpty -> startEmpty(model, msg.exerciseId, env)
    is Msg.Routines.Select ->
        // The running workout stays what it is; choosing applies to the next one. A routine that is gone
        // (a stale tap) is not chosen: the next workout always names one that exists.
        if (model.state.active != null || model.state.routines.none { it.id == msg.id }) model.only()
        else model.withState { it.copy(nextRoutineId = msg.id) }.only()
    is Msg.Routines.Add -> {
        val taken = model.state.routines.map { it.name }.toSet()
        var number = model.state.routines.size + 1
        while ("Workout $number" in taken) number++
        val routine = Routine(env.newId(), "Workout $number", emptyList())
        val added = model.withState { it.copy(routines = it.routines + routine) }
        (if (msg.openEditor) added.nav { it.copy(routine = routine.id) } else added).only()
    }
    is Msg.Routines.Rename -> model.editRoutine(msg.id) { it.copy(name = msg.name.take(ROUTINE_NAME_LENGTH)) }.only()
    // An empty name would leave a blank card.
    is Msg.Routines.CommitName -> model.editRoutine(msg.id) { if (it.name.isBlank() && model.nav.draftRoutine?.id != msg.id) it.copy(name = "Workout") else it }.only()
    // The next workout is kept by id, so it stays the same workout.
    is Msg.Routines.Move -> model.withState { it.copy(routines = it.routines.moved(msg.from, msg.to)) }.only()
    is Msg.Routines.Remove -> {
        val state = model.state
        if (state.routines.size <= 1 || state.routines.none { it.id == msg.id }) {
            model.only()
        } else {
            val routines = state.routines.filter { it.id != msg.id }
            val next = if (state.nextRoutineId == msg.id) routines[0].id else state.nextRoutineId
            val nav = if (model.nav.routine == msg.id) model.nav.copy(routine = null) else model.nav
            model.withState { it.copy(routines = routines, nextRoutineId = next) }.copy(nav = nav).only()
        }
    }
    is Msg.Routines.AddSlot -> addSlot(model, msg.routineId, msg.exerciseId)
    is Msg.Routines.SetLoad -> model.editRoutine(msg.routineId) { routine ->
        if (msg.weight !in 0.0..MAX_WEIGHT) return@editRoutine routine
        val slot = routine.slots.find { it.exerciseId == msg.exerciseId } ?: return@editRoutine routine
        val current = slot.plan ?: progressOf(model, msg.exerciseId)
        if (current.weight == msg.weight) return@editRoutine routine
        val changed = slot.copy(plan = current.copy(weight = msg.weight, wins = 0, fails = 0))
        routine.copy(slots = routine.slots.map { if (it.exerciseId == msg.exerciseId) changed else it })
    }.only()
    is Msg.Routines.UpdateSlot -> model.editRoutine(msg.routineId) { routine ->
        // Only the same exercise: a stale index from a card that moved must not overwrite its neighbour.
        if (routine.slots.getOrNull(msg.index)?.exerciseId == msg.slot.exerciseId) {
            routine.copy(slots = routine.slots.replaced(msg.index, slotWithin(msg.slot, model.state.findExercise(msg.slot.exerciseId)?.timed == true)))
        } else {
            routine
        }
    }.only()
    is Msg.Routines.MoveSlot -> model.editRoutine(msg.routineId) {
        it.copy(slots = it.slots.moved(msg.from, msg.to))
    }.only()
    is Msg.Routines.RemoveSlot -> removeSlot(msg, model)
    is Msg.Routines.InsertSlot -> insertSlot(model, msg)
    Msg.Routines.UndoRemoveSlot -> {
        val removed = model.undo.removedSlot
        if (removed == null) {
            model.only()
        } else {
            insertSlot(model.undo { it.copy(removedSlot = null) }, Msg.Routines.InsertSlot(removed.routineId, removed.index, removed.slot))
        }
    }
}

private fun addSlot(model: Model, routineId: String, exerciseId: String): Next {
    val exercise = model.state.findExercise(exerciseId) ?: return model.only()
    // A routine that is gone gets nothing, not even a working weight for the exercise.
    return model.editRoutine(routineId, exerciseId) { routine ->
        if (routine.slots.any { it.exerciseId == exerciseId }) routine else routine.copy(slots = routine.slots + defaultSlot(exercise))
    }.only()
}

private fun removeSlot(msg: Msg.Routines.RemoveSlot, model: Model): Next {
    val slots = model.routine(msg.routineId)?.slots ?: return model.only()
    val index = slots.indexOfFirst { it.exerciseId == msg.exerciseId }
    if (index == -1) return model.only()
    val removed = model.editRoutine(msg.routineId) { it.copy(slots = it.slots.filterIndexed { at, _ -> at != index }) }
    // A tap is felt when the slot goes, so a swipe that removed something feels different from one that did not.
    val felt = if (model.state.settings.haptics) listOf(Cmd.Ui(UiEvent.Haptic(Feel.TAP))) else emptyList()
    if (!msg.offerUndo) return removed and felt
    val name = model.state.findExercise(msg.exerciseId)?.name ?: "Deleted exercise"
    // A second remove replaces the first snackbar, so only the newest one can be undone.
    return removed.undo { it.copy(removedSlot = RemovedSlot(msg.routineId, index, slots[index])) } and felt + Cmd.Ui(
        UiEvent.Snackbar("Removed $name", actionLabel = "Undo", onAction = Msg.Routines.UndoRemoveSlot, tag = SLOT_SNACKBAR),
    )
}

private fun insertSlot(model: Model, msg: Msg.Routines.InsertSlot): Next {
    // An Undo after the routine or the lifter's own exercise was deleted brings nothing back.
    val exercise = model.state.findExercise(msg.slot.exerciseId) ?: return model.only()
    return model.editRoutine(msg.routineId, exercise.id) { routine ->
        if (routine.slots.any { it.exerciseId == exercise.id }) return@editRoutine routine
        routine.copy(slots = routine.slots.toMutableList().apply {
            add(msg.index.coerceIn(0, size), slotWithin(msg.slot, exercise.timed))
        })
    }.only()
}

// Exercises

internal fun exercises(msg: Msg.Exercises, model: Model, env: Env): Next = when (msg) {
    is Msg.Exercises.AddCustom -> {
        val trimmed = msg.name.trim().take(EXERCISE_NAME_LENGTH)
        if (trimmed.isEmpty()) {
            model.only()
        } else {
            // A taken name gives the exercise that has it, built-in or own.
            val existing = exerciseNamed(model, trimmed)
            val exercise = existing ?: customExercise("custom-${env.newId()}", trimmed, msg.equipment, msg.timed)
            val created = if (existing != null) model else model.withState { it.copy(customExercises = it.customExercises + exercise) }
            when (val target = msg.addTo) {
                null -> created.only()
                is AddTarget.Routine -> addSlot(created, target.id, exercise.id)
                AddTarget.FirstExercise -> startEmpty(created, exercise.id, env)
                AddTarget.Workout -> workout(WorkoutEvent.AddExercise(exercise.id), created, env)
                AddTarget.Wod -> wods(Msg.Wods.AddItem(exercise.id), created, env)
            }
        }
    }
    // Only the lifter's own: a built-in exercise is never deleted, nor taken out of the routines this way.
    is Msg.Exercises.DeleteCustom -> if (model.state.customExercises.none { it.id == msg.id } ||
        model.nav.draftRoutine?.slots?.any { it.exerciseId == msg.id } == true
    ) model.only() else model.withState { state ->
        state.copy(
            customExercises = state.customExercises.filter { it.id != msg.id },
            routines = state.routines.map { routine -> routine.copy(slots = routine.slots.filter { it.exerciseId != msg.id }) },
            progress = state.progress - msg.id,
        )
    }.only()
}

// History

internal fun history(msg: Msg.History, model: Model): Next = when (msg) {
    is Msg.History.Edit -> model.withState { state ->
        state.copy(history = state.history.map { if (it.id == msg.id) it.copy(exercises = msg.exercises.map(::logWithin)) else it })
    }.only()
    is Msg.History.Delete -> {
        val index = model.state.history.indexOfFirst { it.id == msg.id }
        if (index == -1) {
            model.only()
        } else {
            val workout = model.state.history[index]
            val deleted = model.withState { state -> state.copy(history = state.history.filter { it.id != msg.id }) }
            deleted.undo { it.copy(deletedWorkout = DeletedWorkout(workout, index)) } and
                recordDeleted("Workout deleted", Msg.History.UndoDelete, HISTORY_SNACKBAR)
        }
    }
    is Msg.History.Restore -> restoreWorkout(model, msg.workout, msg.index)
    Msg.History.UndoDelete -> {
        val deleted = model.undo.deletedWorkout
        if (deleted == null) model.only()
        else restoreWorkout(model.undo { it.copy(deletedWorkout = null) }, deleted.workout, deleted.index)
    }
    is Msg.History.OpenActivity -> {
        val sheet = ActivitySheet(msg.id)
        // Only over the log, for a timer that is filed and not a WOD.
        if (model.activitySheet == sheet || !activitySheetFits(model, sheet)) model.only() else model.overlay(OverlayEvent.PickActivity(sheet)).only()
    }
    Msg.History.CloseActivity -> model.overlay(OverlayEvent.ActivityClosed).only()
}

private fun restoreWorkout(model: Model, workout: io.github.alexanderop.eisen.feature.workout.Workout, index: Int): Next {
    if (model.state.history.any { it.id == workout.id }) return model.only()
    return model.withState { state ->
        state.copy(history = state.history.toMutableList().apply { add(index.coerceIn(0, size), workout) })
    }.only()
}

// Settings

internal fun settings(msg: Msg.Settings, model: Model, env: Env): Next {
    fun edit(change: (io.github.alexanderop.eisen.app.state.Settings) -> io.github.alexanderop.eisen.app.state.Settings): Model =
        model.withState { it.settings(change) }
    return when (msg) {
        is Msg.Settings.SetUnit -> setUnit(model, msg)
        is Msg.Settings.SaveNutrition -> if (model.nav.tab == Tab.SETTINGS) {
            saveNutritionGoal(model.copy(now = env.now, zone = env.zone), msg.goal).only()
        } else model.only()
        is Msg.Settings.SetBar -> edit { it.copy(bar = msg.bar.coerceIn(0.0, MAX_BAR)) }.only()
        is Msg.Settings.SetRestDone -> edit { it.copy(restDone = msg.seconds.coerceIn(0, MAX_REST_SECONDS)) }.only()
        is Msg.Settings.SetRestMissed -> edit { it.copy(restMissed = msg.seconds.coerceIn(0, MAX_REST_SECONDS)) }.only()
        is Msg.Settings.SetSound -> {
            val next = edit { it.copy(sound = msg.on) }
            // The lifter hears what switching it on does.
            if (msg.on && !model.state.settings.sound) next and Cmd.PlayCue(Cue.REST_OVER) else next.only()
        }
        is Msg.Settings.SetHaptics -> edit { it.copy(haptics = msg.on) }.only()
        is Msg.Settings.SetRestFullScreen -> edit { it.copy(restFullScreen = msg.on) }.only()
        is Msg.Settings.SetTrackRir -> edit { it.copy(trackRir = msg.on) }.only()
        is Msg.Settings.SetRecoveredUnder -> edit { it.copy(recoveredUnder = msg.bpm.coerceIn(RECOVERED_UNDER)) }.only()
        is Msg.Settings.SetAccent -> edit { it.copy(accent = msg.accent) }.only()
        is Msg.Settings.SetFoodPictures -> edit { it.copy(foodPictures = msg.pictures) }.only()
        is Msg.Settings.LightRoutine -> if (model.state.active != null) model.only() else model.withState { state ->
            state.copy(routines = state.routines.map { if (it.id == msg.routine) it.copy(lightNext = msg.on) else it })
        }.only()
        is Msg.Settings.LiftPlan -> saveRules(model, msg)
        is Msg.Settings.NextLoad -> chooseLoad(model, msg)
        is Msg.Settings.SetIncrement -> model.withState { state -> state.editProgress(msg.id) { it.copy(increment = msg.increment.coerceIn(0.0, MAX_INCREMENT)) } }.only()
    }
}

/**
 * Converts the working weights. Blocked during a workout so its log stays in one unit, and
 * while a discarded workout can still be undone, for the same reason.
 */
private fun setUnit(model: Model, msg: Msg.Settings.SetUnit): Next {
    val from = model.state.settings.unit
    if (model.session is Session.WithRun || msg.unit == from) return model.only()
    fun Slot.converted() = copy(plan = plan?.let { convertProgress(it, model.state.findExercise(exerciseId)?.equipment ?: Equipment.BARBELL, from, msg.unit) })
    fun Routine.converted() = copy(slots = slots.map { it.converted() })
    return model.withState { state ->
        state.copy(
            routines = state.routines.map { it.converted() },
            progress = state.progress.mapValues { (id, entry) ->
                convertProgress(entry, state.findExercise(id)?.equipment ?: Equipment.BARBELL, from, msg.unit)
            },
        ).settings { it.copy(unit = msg.unit, bar = unitDefaults(msg.unit).bar) }
    // A routine still being made and a removed exercise that can come back have weights too.
    }.nav { it.copy(draftRoutine = it.draftRoutine?.converted()) }
    .undo { undo -> undo.copy(removedSlot = undo.removedSlot?.let { it.copy(slot = it.slot.converted()) }) }
    // An open weight sheet shows its number in the new unit.
    .weight { weight -> weight.copy(sheet = weight.sheet?.let { it.copy(value = io.github.alexanderop.eisen.feature.food.round1(io.github.alexanderop.eisen.core.convert(it.value, from, msg.unit))) }) }.only()
}

// Backups

const val NOT_A_BACKUP = "That file is not an Eisen backup. Nothing was changed."
const val BACKUP_TOO_NEW = "That backup is from a newer version of Eisen. Update the app, then import it again. Nothing was changed."

/** What the lifter is told about a file that could not be imported. */
fun refusal(loaded: Loaded): String? = when (loaded) {
    is Loaded.Ok -> null
    Loaded.NotJson, Loaded.NotEisen -> NOT_A_BACKUP
    is Loaded.TooNew -> BACKUP_TOO_NEW
    is Loaded.Broken -> "That backup is damaged: ${loaded.reason}. Nothing was changed."
}
const val BACKUP_RESTORED = "Backup restored."

internal fun data(msg: Msg.Data, model: Model, env: Env): Next = when (msg) {
    is Msg.Data.Import -> import(model.copy(restoreId = null, restorePreview = null), loadState(msg.json))
    is Msg.Data.Restore -> {
        val id = env.newId()
        model.copy(restoreId = id, restorePreview = null, dataNotice = null) and Cmd.ReadBackup(msg.uri, id)
    }
    is Msg.Data.BackupRead -> when {
        msg.id != model.restoreId || model.restorePreview != null -> model.only()
        msg.result !is Loaded.Ok -> model.copy(restoreId = null, dataNotice = refusal(msg.result)).only()
        else -> model.copy(restorePreview = msg.result.state).only()
    }
    is Msg.Data.CancelRestore -> if (msg.id != model.restoreId) model.only()
        else model.copy(restoreId = null, restorePreview = null).only()
    is Msg.Data.ConfirmRestore -> if (msg.id != model.restoreId || model.restorePreview == null) model.only()
        else import(model.copy(restoreId = null, restorePreview = null), Loaded.Ok(model.restorePreview))
    is Msg.Data.WriteBackup -> model and Cmd.WriteBackup(msg.uri, model.state)
    is Msg.Data.BackupWritten -> model.copy(dataNotice = if (msg.ok) "Backup saved." else "Could not save the backup.").only()
    Msg.Data.SendBackup -> model and Cmd.Ui(UiEvent.ShareBackup(backupFileName(env.now), model.state))
    Msg.Data.SendFailed -> model.copy(dataNotice = "Could not create the backup.").only()
    Msg.Data.Reset -> {
        val (stopped, cmds) = stopRest(model)
        stopped.nav { it.copy(workoutOpen = false, routine = null, draftRoutine = null, pickingFirst = false) }.copy(
            heart = Heart(),
            state = freshState(model.state.settings.unit),
            session = Session.Idle,
            lastChanges = null,
            lastAwards = null,
            medalShine = emptySet(),
            wods = WodsModel(),
            timerSetup = null,
            boxingRemoved = emptyList(),
            pendingStart = null,
            overlay = overlayAfter(model.overlay, OverlayEvent.Cleared),
            undo = Undo(),
            food = model.food.copy(plate = emptyList(), add = null, sheet = null),
            activityDraft = null,
            weight = WeightModel(),
            health = HealthModel(availability = model.health.availability),
            restoreId = null,
            restorePreview = null,
            dataNotice = "All data erased.",
        ) and cmds + disableSync(model)
    }
}

private fun disableSync(model: Model): List<Cmd> = buildList {
    if (model.health.enabled) add(Cmd.SaveHealthEnabled(false))
    if (model.health.steps.enabled) add(Cmd.SaveStepsEnabled(false))
}

/** A backup's workout replaces the running one, its rest goes, and a discarded one can no longer come back. */
private fun import(model: Model, loaded: Loaded): Next {
    val parsed = when (loaded) {
        is Loaded.Ok -> loaded.state
        else -> return model.copy(dataNotice = refusal(loaded)).only()
    }
    val (stopped, cmds) = stopRest(model)
    val routine = stopped.nav.routine?.takeIf { id -> parsed.routines.any { it.id == id } }
    return stopped.nav { it.copy(routine = routine, draftRoutine = null, pickingFirst = false) }.copy(
        // Importing an old backup must never start live cues or a foreground service.
        state = parsed.copy(liveTraining = null, trainingEpoch = null, pendingNutrition = emptySet()),
        session = Session.restore(parsed),
        lastChanges = null,
        lastAwards = null,
        medalShine = emptySet(),
        overlay = overlayAfter(model.overlay, OverlayEvent.Cleared),
        undo = Undo(),
        activityDraft = null,
        weight = WeightModel(),
        health = HealthModel(availability = model.health.availability),
        dataNotice = BACKUP_RESTORED,
    ) and cmds + disableSync(model)
}


// Health Connect

private const val HEALTH_REFUSED = "Health Connect did not allow Eisen to write workouts."

/** What a refusal of food, of weight or of both leaves out, while workouts are still written. */
private fun partRefused(food: Boolean, weight: Boolean): String? {
    val missing = listOfNotNull("food".takeIf { !food }, "weight".takeIf { !weight })
    if (missing.isEmpty()) return null
    val synced = if (food) "Workouts and food are" else if (weight) "Workouts and weights are" else "Workouts are"
    return "Health Connect did not allow Eisen to write ${missing.joinToString(" and ")}. $synced still synced."
}

internal fun health(msg: Msg.Health, model: Model, env: Env): Next {
    val health = model.health
    fun switched(on: Boolean, notice: String? = health.notice): Next {
        val next = model.health { it.copy(enabled = on, notice = notice) }
        return if (on == health.enabled) next.only() else next and Cmd.SaveHealthEnabled(on)
    }
    fun allowed(food: Boolean, weight: Boolean, next: Next): Next =
        if (next.first.health.food == food && next.first.health.weight == weight) next else next.first.health { it.copy(food = food, weight = weight) } to next.second
    val result = when (msg) {
        is Msg.Health.NutritionWritten -> {
            val pending = model.state.pendingNutrition
            if (pending.isEmpty()) return model.only()
            val written = msg.entries.associateBy { it.id }
            val remaining = model.state.foodLog.filter { it.id in pending && written[it.id] != it }.map { it.id }.toSet()
            model.withState { it.copy(pendingNutrition = remaining) }.only()
        }
        Msg.Health.ImportWorkouts -> {
            if (health.importId != null || health.availability != HealthAvailability.AVAILABLE) return model.only()
            val id = env.newId()
            model.health { it.copy(importId = id, notice = "Reading workouts…") } and Cmd.Health(HealthJob.ReadWorkouts(id, env.now, mayAsk = true))
        }
        is Msg.Health.AskToImport -> if (msg.id != health.importId) model.only() else model and Cmd.Ui(UiEvent.RequestImportPermission(msg.id))
        is Msg.Health.ImportPermission -> when {
            msg.id != health.importId -> model.only()
            !msg.granted -> model.health { it.copy(importId = null, notice = "Allow exercise access in Health Connect to import workouts.") }.only()
            else -> model and Cmd.Health(HealthJob.ReadWorkouts(msg.id, env.now, mayAsk = false))
        }
        is Msg.Health.Imported -> finishImport(msg, model, env.now)
        Msg.Health.Toggle ->
            if (health.enabled) switched(false, notice = null)
            // Already allowed, for example after turning sync off and on again: no need to ask.
            else model.health { it.copy(notice = null) } and Cmd.Health(HealthJob.CheckPermission(PermissionCheck.TOGGLE))
        is Msg.Health.PermissionChecked -> when (msg.purpose) {
            // All allowed: on. One missing: Health Connect asks, for the ones that are missing.
            PermissionCheck.TOGGLE -> if (msg.granted && msg.food && msg.weight) allowed(true, true, switched(true)) else model and Cmd.Ui(UiEvent.RequestHealthPermission)
            // Taken away in Health Connect while the app was away: show the switch as off. A missing permission for
            // food or weight is only noted, never asked for at the start.
            PermissionCheck.STARTUP, PermissionCheck.ROWS -> allowed(msg.food, msg.weight, if (!msg.granted && health.enabled) switched(false) else model.only())
        }
        is Msg.Health.PermissionResult ->
            // "Write food too" or "Write weight too" asks while sync is on: a refusal there leaves the workouts on.
            if (health.enabled && msg.granted) allowed(msg.food, msg.weight, model.health { it.copy(notice = partRefused(msg.food, msg.weight)) }.only())
            else allowed(msg.food && msg.granted, msg.weight && msg.granted, switched(msg.granted, notice = if (msg.granted) null else HEALTH_REFUSED))
        Msg.Health.AllowFood -> if (!health.enabled || health.food) model.only() else model.health { it.copy(notice = null) } and Cmd.Ui(UiEvent.RequestHealthPermission)
        Msg.Health.FoodRevoked -> if (!health.food) model.only() else model.health { it.copy(food = false) }.only()
        Msg.Health.AllowWeight -> if (!health.enabled || health.weight) model.only() else model.health { it.copy(notice = null) } and Cmd.Ui(UiEvent.RequestHealthPermission)
        Msg.Health.WeightRevoked -> if (!health.weight) model.only() else model.health { it.copy(weight = false) }.only()
        Msg.Health.PermissionRequestFailed -> model.health { it.copy(notice = "Could not open Health Connect.") }.only()
        Msg.Health.SyncPast ->
            if (health.syncing) model.only()
            else model.health { it.copy(syncing = true, notice = "Syncing…") } and
                Cmd.Health(
                    HealthJob.SyncPast(
                        model.state.history,
                        model.state.timerSessions,
                        if (health.food) model.state.foodLog else emptyList(),
                        if (health.weight) model.state.weights else emptyList(),
                        model.state.localActivities(),
                    ),
                )
        is Msg.Health.SyncedPast -> {
            val count = msg.count
            val notice = when {
                count == null -> "Could not reach Health Connect."
                !health.enabled -> "Health Connect no longer allows Eisen to write workouts."
                else -> {
                    val parts = listOfNotNull(counted(count, "workout"), counted(msg.foods, "food").takeIf { msg.foods > 0 }, counted(msg.weights, "weight").takeIf { msg.weights > 0 })
                    "${if (parts.size == 1) parts[0] else parts.dropLast(1).joinToString(", ") + " and " + parts.last()} synced."
                }
            }
            model.health { it.copy(syncing = false, notice = notice) }.only()
        }
        Msg.Health.Revoked -> switched(false)
        // While sync is on, the rows also learn whether food may be written: it may have been allowed in Health Connect.
        Msg.Health.RowsShown -> model and listOfNotNull(Cmd.Health(HealthJob.CheckAvailability), Cmd.Health(HealthJob.CheckPermission(PermissionCheck.ROWS)).takeIf { health.enabled })
        is Msg.Health.Availability ->
            if (msg.availability == health.availability) model.only()
            else model.health { it.copy(availability = msg.availability) }.only()
    }
    val (next, commands) = result
    if (msg !is Msg.Health.PermissionChecked && msg !is Msg.Health.PermissionResult) return result
    if (!next.health.enabled || !next.health.food || next.state.pendingNutrition.isEmpty()) return result
    val entries = next.state.foodLog.filter { it.id in next.state.pendingNutrition }
    return if (entries.isEmpty()) result else next and commands + Cmd.Health(HealthJob.Upsert(emptyList(), food = entries))
}
