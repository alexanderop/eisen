package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.app.state.cleanTodayCards
import io.github.alexanderop.eisen.app.state.cleanLayouts
import io.github.alexanderop.eisen.feature.food.localDay
import io.github.alexanderop.eisen.core.TimerEpoch
import io.github.alexanderop.eisen.feature.timer.aligned
import io.github.alexanderop.eisen.feature.workout.HOLD_LEAD_IN_SECONDS
import io.github.alexanderop.eisen.feature.workout.MAX_HELD_SECONDS
import io.github.alexanderop.eisen.feature.workout.MAX_LOGGED_REPS
import io.github.alexanderop.eisen.core.MAX_WEIGHT
import io.github.alexanderop.eisen.feature.workout.canRate
import io.github.alexanderop.eisen.feature.timer.wod.findWod
import io.github.alexanderop.eisen.feature.workout.rirOf

/*
 * The one place where the model changes. Pure and total: the same Msg on the same Model with the same
 * Env gives the same result, and a Msg that makes no sense right now gives the model back with no Cmds.
 * Each group of Msgs has its own function; the workout delegates to the machine in WorkoutMachine.kt
 * (Elm's nested update) and turns what it asks for into model changes and Cmds.
 */

/** The new model and what the runtime has to do about it. */
typealias Next = Pair<Model, List<Cmd>>

internal fun Model.only(): Next = this to emptyList()

internal infix fun Model.and(cmds: List<Cmd>): Next = this to cmds

internal infix fun Model.and(cmd: Cmd): Next = this to listOf(cmd)

private fun Model.alignTimer(env: Env): Model {
    val running = timer as? TimerState.Running ?: return this
    val run = running.run.aligned(env.epoch)
    if (run === running.run) return this
    val shift = run.startedAt - running.run.startedAt
    return copy(timer = running.copy(run = run, tappedAt = running.tappedAt?.plus(shift)), now = env.now)
}

fun update(msg: Msg, model: Model, env: Env): Next {
    val training = model.alignTraining(env.epoch, env.now)
    val aligned = training.alignTimer(env)
    val ready = when (msg) {
        is Msg.Workout, is Msg.Activities, is Msg.Data -> aligned.flushHeart()
        is Msg.Live -> if (msg == Msg.Live.Tick) aligned else aligned.flushHeart()
        else -> aligned
    }
    val (next, commands) = reduce(msg, ready, env)
    if (aligned === model) return follow(model, next, commands, env.epoch)

    // Audio is already relative. Update retained deadlines and notices unless the action replaced them.
    val extra = buildList {
        val current = next.timerRun
        if (aligned !== training && current != null) {
            if (commands.none { it is Cmd.SaveTimer }) add(Cmd.SaveTimer(current))
            if (commands.none { it is Cmd.ShowTimer }) add(Cmd.ShowTimer(timerNotice(current, env.now, next.state)))
        }
        val live = next.state.liveTraining
        if (training !== model && live != null && !live.reviewing && current == null && commands.none { it is Cmd.ShowTimer }) {
            add(liveNotice(live, env.now))
        }
        val rest = next.rest
        if (rest != null && rest != model.rest && commands.none { it is Cmd.SaveRest }) {
            add(Cmd.SaveRest(rest))
            addAll(restoreRestCmds(rest, env.now, next.notifications.granted))
        }
    }
    return follow(model, next, commands + extra, env.epoch)
}

private fun reduce(msg: Msg, model: Model, env: Env): Next {
    val (next, cmds) = when (msg) {
        is Msg.HeartRate -> model.heartUpdate(msg, env.now)
        is Msg.Live -> liveUpdate(msg, model, env)
        is Msg.Activities -> activities(msg, model, env)
        is Msg.Planning -> planning(msg, model, env)
        is Msg.Workout -> touch(msg.event, model, env)
        is Msg.WorkoutScreen -> workoutScreen(msg, model, env)
        is Msg.Nav -> nav(msg, if (model.finish != null && msg is Msg.Nav.SelectTab) model.closeFinish() else model, env)
        is Msg.Steps -> steps(msg, model, env)
        is Msg.Habits -> habits(msg, model, env)
        is Msg.Home -> when (msg) {
            Msg.Home.Refresh -> {
                val refreshed = model.copy(now = env.now, zone = env.zone)
                // A visible diary refresh may cross midnight. Leave explicitly selected past dates alone.
                val followsToday = model.food.day == today(model) && today(model) != today(refreshed)
                withDailies(if (followsToday) refreshed.food { it.copy(day = today(refreshed)) } else refreshed).only()
            }
            is Msg.Home.SelectMusclePeriod -> model.copy(musclePeriod = msg.period).only()
            is Msg.Home.MuscleTarget -> model.withState {
                val name = msg.muscle.name
                when {
                    msg.sets == null -> it.copy(muscleTargets = it.muscleTargets - name)
                    io.github.alexanderop.eisen.core.validMuscleTarget(name, msg.sets) ->
                        it.copy(muscleTargets = it.muscleTargets + (name to msg.sets))
                    else -> it
                }
            }.only()
            is Msg.Home.StrengthReference -> model.withState {
                if (msg.key == null || io.github.alexanderop.eisen.feature.progress.competitionSample(msg.key) != null)
                    it.copy(strengthReference = msg.key) else it
            }.only()
            is Msg.Home.SetCards -> editToday(model) {
                if (it.todayLayout == null) it.copy(todayCards = cleanTodayCards(msg.keys)) else it
            }
            is Msg.Home.Template -> model.withState { state ->
                val name = msg.name.trim().take(32)
                if (name.isEmpty() || (msg.layout != null && TodayPreset.entries.any { it.label.equals(name, true) })) state
                else state.copy(todayPresets = if (msg.layout == null) state.todayPresets - name
                    else state.todayPresets + (name to msg.layout.cleaned()))
            }.only()
            is Msg.Home.SetLayout -> editToday(model) {
                val layout = msg.layout.cleaned()
                it.copy(todayLayout = layout, todayCards = null, morningWeighIn = layout.hasWeighIn,
                    todayPresets = msg.presets?.cleanLayouts() ?: it.todayPresets)
            }
            Msg.Home.UndoUnpin -> undoUnpin(model)
            is Msg.Home.Preferences -> model.withState {
                val layout = it.todayLayout?.withWeighIn(msg.weighIn)
                it.copy(greetingName = msg.name.trim().take(24), morningWeighIn = msg.weighIn, todayLayout = layout)
            }.only()
            Msg.Home.OpenSummary -> {
                val recap = todayView(model).recap
                if (recap == null || (recap.workout == null && recap.blocks.isEmpty())) model.only()
                else model.showFinish(recap, env).only()
            }
            is Msg.Home.LogFinishMeal -> logFinishMeal(model, msg, env)
            Msg.Home.UndoFinishMeal -> undoFinishMeal(model)
            Msg.Home.DismissSummary -> model.closeFinish().only()
        }
        is Msg.Routines -> routines(msg, model, env)
        is Msg.Exercises -> exercises(msg, model, env)
        is Msg.History -> history(msg, model)
        is Msg.Settings -> settings(msg, model, env)
        is Msg.Data -> data(msg, model, env)
        is Msg.Hold -> hold(msg, model, env)
        is Msg.Timer -> timer(msg, model, env)
        is Msg.Wods -> wods(msg, model, env)
        is Msg.Food -> food(msg, if (model.finish != null && msg == Msg.Food.OpenAdd) model.closeFinish() else model, env)
        is Msg.Weight -> weight(msg, model, env)
        is Msg.LiftGoals -> liftGoals(msg, model, env)
        is Msg.Rest -> {
            val (answered, cmds) = rest(msg, model, env)
            // A run that waited for the notification question starts with its answer.
            if (msg is Msg.Rest.NotificationPermission && answered.pendingStart != null) {
                val (started, more) = startPending(answered, env)
                started to cmds + more
            } else {
                answered to cmds
            }
        }
        is Msg.Health -> health(msg, model, env)
        is Msg.App -> app(msg, model, env)
    }
    // Where the clock is read anew, what the dailies log by themselves is logged: the app back in front, another tab, the Food tab.
    val dated = if (msg is Msg.App.Foreground || msg is Msg.Nav.SelectTab || msg == Msg.Food.Open) withDailies(next) else next
    return dated and cmds
}

/** The tag of the "Workout discarded" snackbar, so it goes away when the discard can no longer be undone. */
const val DISCARD_SNACKBAR = "discard"
const val HISTORY_SNACKBAR = "history"

internal fun recordDeleted(text: String, undo: Msg, tag: String) =
    Cmd.Ui(UiEvent.Snackbar(text, actionLabel = "Undo", onAction = undo, millis = 8_000L, tag = tag))

const val SLOT_SNACKBAR = "slot"

/** How long "Workout discarded" offers Undo. Longer than a plain snackbar: a whole workout is at stake. */
const val DISCARD_UNDO_MS = 6_000L

private fun Model.liveRuns(): Boolean = state.liveTraining?.reviewing == false

/**
 * What every change brings along, decided once here instead of in each branch: the file is written
 * when the saved state changed, Health Connect follows the history, the widget and the shortcuts
 * follow when what they show changed, the "Workout discarded" snackbar goes once the discard
 * can no longer be undone, the Undo of an unpin goes with the next edit of Today, and what lies over
 * the workout goes once it no longer belongs to it (see [fitting]). The timer service goes with the live session and
 * shows it once notifications are allowed.
 */
private fun follow(before: Model, after: Model, cmds: List<Cmd>, epoch: TimerEpoch?): Next {
    // The workout belongs to the session. Nothing else may put a different one on disk.
    var model = if (after.state.active == after.session.active) after else after.withState { it.copy(active = after.session.active) }
    if (model.state.routines !== before.state.routines || model.state.nextEdits !== before.state.nextEdits) {
        model = model.cleanLiftEdits()
    }
    if (model.food.photo != null && !model.food.waitingForPhoto() && !model.food.readingPhoto()) {
        model = model.food { it.copy(photo = null) }
    }
    if (model.habitsOpen && model.nav.tab != Tab.HOME) model = model.copy(habitsOpen = false)
    val extra = mutableListOf<Cmd>()
    // Foreground or a set edit can cross the deadline and unsubscribe the clock before its final tick.
    val live = model.state.liveTraining
    if (live != null && !live.reviewing && live.over(model.now) && !live.over(before.now) &&
        cmds.none { it is Cmd.ShowTimer }) {
        extra += liveNotice(live, model.now)
    }
    // However the session ended (finished, thrown away, erased, replaced by a backup), its service, notification and
    // voice end with it. An interval timer has the same service and keeps it.
    if (before.liveRuns() && !model.liveRuns() && model.timer == null && Cmd.HideTimer !in cmds) extra += Cmd.HideTimer
    // Notifications allowed after the start: what runs has none yet.
    if (model.notifications.granted && !before.notifications.granted && (cmds + extra).none { it is Cmd.ShowTimer }) {
        val run = model.timerRun
        if (run != null) extra += Cmd.ShowTimer(timerNotice(run, model.now, model.state))
        else if (live != null && !live.reviewing) extra += liveNotice(live, model.now)
    }
    // Saving or dismissing the review ends the persisted session in the very same write.
    if (model.state.liveTraining?.reviewing == true && model.activityDraft == null) {
        model = model.withState { it.copy(liveTraining = null) }
    }
    // A backup, an erase, a finished or discarded workout, a closed workout screen, a removed or moved
    // exercise, an ended rest: what lay over the workout goes (a hold timer without logging).
    if (model.liveMinimised && model.state.liveTraining?.reviewing != false) model = model.copy(liveMinimised = false)
    if (model.finish != null && (model.nav.tab != before.nav.tab || model.state.active != null ||
            model.state.liveTraining != null || model.activityDraft != null || model.timer != null)) {
        model = model.closeFinish()
    }
    val fits = fitting(model, model.overlay)
    if (fits != model.overlay) model = model.copy(overlay = fits)
    // A backup or an erase took the WOD away whose detail showed.
    val detail = model.wods.detail
    if (detail != null && findWod(model.state.wods, detail) == null) model = model.wods { it.copy(detail = null) }
    // The draft file holds the builder's draft and the ones kept from before the process ended.
    val kept = draftFile(model.wods.builder)
    if (kept != draftFile(before.wods.builder)) extra += Cmd.SaveDraft(kept)
    // The plate file holds what is on the plate, so nothing collected is lost when the process ends.
    if (model.food.plate != before.food.plate) extra += Cmd.SavePlate(model.food.plate)
    // The medal case marks what is new when it opens, and from then on it counts as seen.
    if (showsMedals(model) && !showsMedals(before)) {
        val earned = earnedMedalIds(model.state, model.zone, model.now)
        model = model.copy(medalShine = earned - model.state.seenMedals.toSet()).withState { withMedalsSeen(it, earned) }
    }
    // The weekly check-in's card counts as shown once the Food tab shows it.
    if (showsCheckInCard(model)) model = checkInAfter(model, CheckInEvent.SEEN).first
    if (before.session is Session.Discarded && model.session !is Session.Discarded) {
        extra += Cmd.Ui(UiEvent.DismissSnackbar(DISCARD_SNACKBAR))
    }
    // Today changed since the unpin (or a backup replaced it): the old page must not come back over it.
    if (model.undo.unpinned?.after?.let { it != model.state.todayPins() } == true) model = model.undo { it.copy(unpinned = null) }
    if (before.undo.unpinned != null && model.undo.unpinned == null) extra += Cmd.Ui(UiEvent.DismissSnackbar(TODAY_SNACKBAR))
    if (model.state.pendingNutrition.isNotEmpty() && (model.state.foodLog !== before.state.foodLog || !model.health.enabled)) {
        val ids = if (model.health.enabled) model.state.foodLog.mapTo(mutableSetOf()) { it.id } else emptySet()
        model = model.withState { it.copy(pendingNutrition = it.pendingNutrition.intersect(ids)) }
    }
    if (before.listenHeart && !model.listenHeart) model = model.copy(heart = model.heart.copy(bpm = null, status = null))
    val timed = model.state.withTrainingClock(epoch)
    if (timed !== model.state) model = model.copy(state = timed)
    if (model.state !== before.state && model.state != before.state) {
        // A slow file picker provider must never overwrite edits made after Restore.
        if (model.restoreId != null) {
            model = model.copy(restoreId = null, restorePreview = null, dataNotice = "Restore cancelled because your data changed. Choose the backup again to restore it.")
        }
        extra += Cmd.Save(model.state)
        val followed = model.state.activitySessions !== before.state.activitySessions ||
            model.state.history !== before.state.history || model.state.timerSessions !== before.state.timerSessions ||
            (model.health.food && model.state.foodLog !== before.state.foodLog) || (model.health.weight && model.state.weights !== before.state.weights)
        if (model.health.enabled && followed) extra += healthFollows(before.state, model.state, food = model.health.food, weight = model.health.weight)
    }
    // Also refresh on the local calendar rolling over, even without a saved edit.
    if (model.state != before.state || today(model) != today(before)) {
        val surfaces = refreshHomeSurfaces(model)
        if (surfaces != refreshHomeSurfaces(before)) extra += surfaces
    }
    // A changed definition, checked item or native reading can change the next alarm.
    if (cmds.none { it is Cmd.ScheduleHabitReminder } &&
        (before.state != model.state || before.health.steps != model.health.steps ||
            before.notifications != model.notifications || today(before) != today(model) || before.zone != model.zone) &&
        (before.state.habits.any { it.reminderMinute != null } || model.state.habits.any { it.reminderMinute != null })) {
        if (nextHabitReminder(before) != nextHabitReminder(model)) extra += Cmd.ScheduleHabitReminder(nextHabitReminder(model))
    }
    return model to cmds + extra
}

/**
 * Health Connect follows the history: a new or edited workout is written, a deleted one removed.
 * A finished workout is new in the history, so it is written here too. Restoring a backup disables sync.
 * Finished interval timers are followed the same way, and, when [food] may be written, the food log: a new or changed
 * entry is written as a nutrition record, a deleted one removed; when [weight] may be written, the weights the same way, by
 * their day.
 */
internal fun healthFollows(before: AppState, after: AppState, food: Boolean = false, weight: Boolean = false): List<Cmd> {
    val old = before.history.associateBy { it.id }
    val now = after.history.map { it.id }.toSet()
    val oldTimers = before.timerSessions.associateBy { it.id }
    val nowTimers = after.timerSessions.map { it.id }.toSet()
    // External records belong to the app that measured them. Never echo or delete them.
    val oldActivities = before.localActivities().associateBy { it.id }
    val activities = after.localActivities().associateBy { it.id }
    val removed = before.history.map { it.id }.filter { it !in now } + before.timerSessions.map { it.id }.filter { it !in nowTimers } +
        (oldActivities.keys - activities.keys).map(::activityRecordId)
    val changedActivities = activities.values.filter { oldActivities[it.id] != it }
    val changed = after.history.filter { old[it.id] != it }
    val changedTimers = after.timerSessions.filter { oldTimers[it.id] != it }
    val oldEntries = if (food) before.foodLog.associateBy { it.id } else emptyMap()
    val nowEntries = if (food) after.foodLog.map { it.id }.toSet() else emptySet()
    val removedEntries = if (food) before.foodLog.map { it.id }.filter { it !in nowEntries } else emptyList()
    val changedEntries = if (food) after.foodLog.filter { oldEntries[it.id] != it } else emptyList()
    val oldWeights = if (weight) before.weights.associateBy { it.day } else emptyMap()
    val removedWeights = if (weight) before.weights.map { it.day }.filter { day -> after.weights.none { it.day == day } } else emptyList()
    val changedWeights = if (weight) after.weights.filter { oldWeights[it.day] != it } else emptyList()
    return buildList {
        if (removed.isNotEmpty() || removedEntries.isNotEmpty() || removedWeights.isNotEmpty()) add(Cmd.Health(HealthJob.Delete(removed, removedEntries, removedWeights)))
        if (changed.isNotEmpty() || changedTimers.isNotEmpty() || changedEntries.isNotEmpty() || changedWeights.isNotEmpty() || changedActivities.isNotEmpty()) {
            add(Cmd.Health(HealthJob.Upsert(changed, changedTimers, changedEntries, changedWeights, changedActivities)))
        }
    }
}

// The workout

internal fun workout(event: WorkoutEvent, model: Model, env: Env, planned: io.github.alexanderop.eisen.feature.workout.Routine? = null): Next {
    if (model.state.liveTraining != null && (event == WorkoutEvent.Start || event == WorkoutEvent.Undo)) return model.only()
    val result = transition(model.session, model.state, event, env, planned)
    if (result.effects.isEmpty() && result.session == model.session && result.state == model.state) return model.only()
    var next = model.copy(session = result.session, state = result.state)
    // Another stage of the workout shows something else (the discard question with its "N min", the home
    // screen after a finish), so the clock is read again for it.
    if (result.session::class != model.session::class) next = next.copy(now = env.now)
    // Undo brings the discarded workout back on screen, where it was.
    if (model.session is Session.Discarded && result.session is Session.Running) next = next.nav { it.copy(workoutOpen = true) }
    if (event is WorkoutEvent.LogReps) next = next.overlay(OverlayEvent.Answered)
    if (event is WorkoutEvent.Move || event is WorkoutEvent.Defer || event is WorkoutEvent.RemoveExercise) next = next.overlay(OverlayEvent.Reordered)
    if (next.settling != null && next.session.active == null) next = next.copy(settling = null)

    val cmds = mutableListOf<Cmd>()
    // The rest goes with the exercise that started it: there is no set left whose screen it could open.
    val restOf = next.rest?.exerciseId
    if (event is WorkoutEvent.RemoveExercise && restOf != null && next.session.active?.exercises?.none { it.id == restOf } == true) {
        val (stopped, more) = stopRest(next)
        next = stopped
        cmds += more
    }
    for (effect in result.effects) {
        when (effect) {
            // The interval timer covers the workout: no rest starts under it.
            is Effect.StartRest -> if (next.timer !is TimerState.Running) {
                val id = next.session.active?.exercises?.getOrNull(effect.exercise)?.id
                val (rested, more) = startRest(next, effect.seconds, effect.note, env, id, effect.set)
                // Every rest opens its screen, also after one that was minimised.
                val screen = id?.let {
                    if (rested.state.settings.restFullScreen) RestScreen.Shown(effect.exercise, effect.set, it) else RestScreen.Minimised(effect.exercise, effect.set, it)
                }
                next = if (screen == null) rested else rested.overlay(OverlayEvent.Rest(screen))
                cmds += more
            }
            Effect.StopRest -> {
                val (stopped, more) = stopRest(next)
                next = stopped
                cmds += more
            }
            // No rest after the last set. The screen still opens, without a clock, to rate that set.
            is Effect.LastSet -> {
                val log = next.session.active?.exercises?.getOrNull(effect.exercise)
                val settings = next.state.settings
                if (log != null && settings.trackRir && settings.restFullScreen && canRate(log, effect.set)) {
                    next = next.overlay(OverlayEvent.Rest(RestScreen.SetDone(effect.exercise, effect.set, log.id)))
                }
            }
            is Effect.Haptic -> if (next.state.settings.haptics) cmds += Cmd.Ui(UiEvent.Haptic(effect.kind))
            is Effect.AskReps -> {
                val log = next.session.active?.exercises?.getOrNull(effect.exercise)
                if (log != null) next = next.overlay(OverlayEvent.AskReps(RepsQuestion(effect.exercise, effect.set, log.id, effect.reps)))
            }
            is Effect.OpenHold -> {
                val log = next.session.active?.exercises?.getOrNull(effect.exercise)
                if (log != null && next.timer !is TimerState.Running) {
                    val hold = HoldTimer(effect.exercise, effect.set, log.id, log.targetReps, startsAt = env.now + HOLD_LEAD_IN_SECONDS * 1000L)
                    next = next.nav { it.copy(workoutOpen = true) }.overlay(OverlayEvent.Hold(hold)).copy(now = env.now)
                }
            }
            // A new workout forgets the last summary and the ticked warmups, and shows itself.
            is Effect.Started -> next = next.undo { it.copy(liftEdits = it.liftEdits - effect.workout.routineId) }
                .nav { it.copy(workoutOpen = true) }
                .copy(lastChanges = null, lastAwards = null, warmupDone = emptySet())
            // The XP the workout brought and the medals not seen before, which count as seen once the card shows them.
            is Effect.Saved -> {
                val brought = savedAwards(model.state, next.state, env.now, env.zone)
                next = next.showFinish(strengthRecap(next.state.history.first()), env)
                    .copy(lastChanges = effect.changes, lastAwards = brought)
                    .withState { withMedalsSeen(it, brought.medals.map { medal -> medal.id }.toSet()) }
            }
            is Effect.DiscardedWorkout -> {
                next = next.nav { it.copy(workoutOpen = false) }
                cmds += Cmd.Ui(
                    UiEvent.Snackbar(
                        text = "Workout discarded",
                        actionLabel = "Undo",
                        onAction = Msg.Workout(WorkoutEvent.Undo),
                        // Gone without Undo: the discard is final and the unit can change again.
                        onDismiss = Msg.Workout(WorkoutEvent.Forget),
                        millis = DISCARD_UNDO_MS,
                        tag = DISCARD_SNACKBAR,
                    ),
                )
            }
        }
    }
    // A chip on the "set done" screen closes it a moment later, so the lifter sees the choice land.
    val screen = next.restScreen
    if (event is WorkoutEvent.RateSet && event.rir != null && screen is RestScreen.SetDone && screen.exercise == event.exercise && screen.set == event.set) {
        cmds += Cmd.After(RATED_CLOSE_MS, Msg.Rest.Rated(screen, event.rir))
    }
    return next and cmds
}

/** How long the "set done" screen stays after a rating. */
const val RATED_CLOSE_MS = 400L

/**
 * How long the exercise tapped last holds its place before it rises to the top (or sinks, once
 * finished). The tap after a full set is how missed reps are entered: the card must not jump away
 * under the thumb. A manual order wins over the rising, see `order` in `app/elm/WorkoutMachine.kt`.
 */
const val SETTLE_MS = 2_500L

/**
 * [workout], plus the settling of the exercise the event worked on: a tap on a set with a target, or
 * the count of a max-reps set (its tap only opens the entry). The exercise settling before takes its
 * place at once, so only one card holds still at a time. Each tap starts the wait again.
 */
private fun touch(event: WorkoutEvent, model: Model, env: Env): Next {
    val (worked, cmds) = workout(event, model, env)
    val logs = (model.session as? Session.Running)?.run?.workout?.exercises
    val touched = when (event) {
        // A timed set settles when the timer logs it or a tap clears it, not when the tap opens the timer.
        is WorkoutEvent.TapSet -> logs?.getOrNull(event.exercise)?.takeIf {
            if (it.timed) it.sets.getOrNull(event.set) != null else it.targetReps != null
        }
        is WorkoutEvent.LogReps -> logs?.getOrNull(event.exercise)
        is WorkoutEvent.LogHold -> logs?.getOrNull(event.exercise)
        // Listed one by one, so a new event does not compile until it says whether it settles an exercise.
        // A correction or a rating from the rest screen changes no set from open to logged, so nothing moves.
        // Asking for the count of a max-reps set logs nothing yet.
        WorkoutEvent.Start, is WorkoutEvent.EnterReps, is WorkoutEvent.CorrectReps, is WorkoutEvent.RateSet, is WorkoutEvent.SetWeight, is WorkoutEvent.SetWorkingWeight, is WorkoutEvent.AddSet, is WorkoutEvent.AddExercise,
        is WorkoutEvent.RemoveExercise, is WorkoutEvent.Defer, is WorkoutEvent.Move, is WorkoutEvent.Rise,
        WorkoutEvent.FinishReviewed, WorkoutEvent.RequestFinish, WorkoutEvent.RequestDiscard, WorkoutEvent.Confirm, WorkoutEvent.Cancel,
        WorkoutEvent.Undo, WorkoutEvent.Forget,
        -> null
    }
    if (touched == null || worked === model || worked.session !is Session.Running) return worked and cmds
    val id = touched.id
    val (settled, risen) = if (worked.settling?.id != id) settle(worked, env) else worked.only()
    return settled.copy(settling = Settling(id, env.now)) and cmds + risen + Cmd.After(SETTLE_MS, Msg.WorkoutScreen.Settle(id, env.now))
}

/** The exercise tapped last takes its place: it rises to the top when it is started and not finished. */
private fun settle(model: Model, env: Env): Next {
    val id = model.settling?.id ?: return model.only()
    return workout(WorkoutEvent.Rise(id), model.copy(settling = null), env)
}

// Apply both fields in one update so saves, records and notifications see the same result.
private fun logSet(msg: Msg.WorkoutScreen.LogSet, model: Model, env: Env): Next {
    val run = (model.session as? Session.Running)?.run ?: return model.only()
    val index = run.workout.exercises.indexOfFirst { it.id == msg.id }
    val log = run.workout.exercises.getOrNull(index) ?: return model.only()
    if (log.timed || msg.set !in log.sets.indices || log.sets[msg.set] != null ||
        msg.reps !in 0..MAX_LOGGED_REPS || !msg.weight.isFinite() || msg.weight !in 0.0..MAX_WEIGHT) return model.only()
    val count = WorkoutEvent.LogReps(index, msg.set, msg.reps)
    val weight = WorkoutEvent.SetWeight(index, msg.weight, if (msg.remaining) null else msg.set, keepLogged = true)
    // Set the working load before logging, so only previously completed sets retain the old load.
    if (msg.remaining && msg.weight != log.weight) {
        val (weighted, changes) = workout(weight, model, env)
        val (result, more) = touch(count, weighted, env)
        return result and changes + more
    }
    val (logged, cmds) = touch(count, model, env)
    if (msg.weight == log.weight) return logged and cmds
    val (result, more) = workout(weight, logged, env)
    return result and cmds + more
}

private fun clearSet(msg: Msg.WorkoutScreen.ClearSet, model: Model, env: Env): Next {
    val run = (model.session as? Session.Running)?.run ?: return model.only()
    val index = run.workout.exercises.indexOfFirst { it.id == msg.id }
    val log = run.workout.exercises.getOrNull(index) ?: return model.only()
    if (log.sets.getOrNull(msg.set) == null) return model.only()
    val event = if (log.timed) WorkoutEvent.TapSet(index, msg.set) else WorkoutEvent.LogReps(index, msg.set, null)
    val (next, commands) = touch(event, model, env)
    val cleared = next.session.active ?: return model.only()
    if (cleared == run.workout) return model.only()
    val undo = Msg.WorkoutScreen.RestoreSet(cleared, log, model.rest)
    return next and commands + recordDeleted("Set ${msg.set + 1} cleared", undo, "clear-set")
}

private fun restoreSet(msg: Msg.WorkoutScreen.RestoreSet, model: Model, env: Env): Next {
    val run = (model.session as? Session.Running)?.run ?: return model.only()
    // A heart checkpoint copies the workout but preserves the exact exercise revision.
    if (run.workout.id != msg.cleared.id || run.workout.exercises !== msg.cleared.exercises) return model.only()
    val logs = run.workout.exercises.map { if (it.id == msg.original.id) msg.original else it }
    val restored = model.copy(session = Session.Running(run.workout { it.copy(exercises = logs) }))
    val rest = msg.rest ?: return restored.only()
    if (rest.endsAt <= env.now || model.rest != null || model.timer is TimerState.Running) return restored.only()
    val index = logs.indexOfFirst { it.id == rest.exerciseId }
    val set = rest.set ?: return restored.only()
    val id = logs.getOrNull(index)?.id ?: return restored.only()
    return beginRest(restored.overlay(OverlayEvent.Rest(RestScreen.Minimised(index, set, id))), rest, true, env)
}

private fun workoutScreen(msg: Msg.WorkoutScreen, model: Model, env: Env): Next = when (msg) {
    is Msg.WorkoutScreen.Comeback -> chooseComeback(msg, model)
    is Msg.WorkoutScreen.ToggleWarmup -> {
        val done = model.warmupDone
        model.copy(warmupDone = if (msg.key in done) done - msg.key else done + msg.key).only()
    }
    Msg.WorkoutScreen.CloseRepsEntry -> model.overlay(OverlayEvent.CloseReps).only()
    is Msg.WorkoutScreen.PickReps -> pickReps(msg, model, env)
    is Msg.WorkoutScreen.Settle ->
        if (model.settling == Settling(msg.id, msg.since)) settle(model, env) else model.only()
    Msg.WorkoutScreen.SettleNow -> settle(model, env)
    is Msg.WorkoutScreen.MoveBy -> moveBy(msg, model, env)
    is Msg.WorkoutScreen.LogSet -> logSet(msg, model, env)
    is Msg.WorkoutScreen.ClearSet -> clearSet(msg, model, env)
    is Msg.WorkoutScreen.RestoreSet -> restoreSet(msg, model, env)
}

/**
 * A number picked on a set: [WorkoutEvent.LogReps] does the logging. The first pick also tells the
 * workout screen that the lifter knows the gesture, so its hint goes, for good.
 */
private fun pickReps(msg: Msg.WorkoutScreen.PickReps, model: Model, env: Env): Next {
    if (model.session !is Session.Running) return model.only()
    val (picked, cmds) = touch(WorkoutEvent.LogReps(msg.exercise, msg.set, msg.reps), model, env)
    return (if (picked.state.pickedReps) picked else picked.withState { it.copy(pickedReps = true) }) and cmds
}

/** Moves an open exercise one place among the open ones, counted in the order the screen shows once settled. */
private fun moveBy(msg: Msg.WorkoutScreen.MoveBy, model: Model, env: Env): Next {
    if (model.session !is Session.Running) return model.only()
    val (settled, risen) = settle(model, env)
    val run = (settled.session as? Session.Running)?.run ?: return settled and risen
    val open = order(run, settling = null).filterNot { it.done }
    val from = open.indexOfFirst { it.log.id == msg.id }
    if (from == -1) return settled and risen
    val (moved, cmds) = workout(WorkoutEvent.Move(from, from + msg.step), settled, env)
    return moved and risen + cmds
}

// Navigation

internal fun nav(msg: Msg.Nav, model: Model, env: Env): Next {
    val nav = model.nav
    // The Timer tab tapped again while it shows: back to the top of its page. A builder with changes asks first.
    if (msg is Msg.Nav.SelectTab && msg.tab == Tab.TIMER && nav.tab == Tab.TIMER && model.timer == null) {
        val top = model.wods { it.copy(detail = null, ideas = it.ideas.copy(page = IdeaPage.CLOSED)) }.nav { it.copy(timerTop = it.timerTop + 1) }.copy(timerSetup = null, now = env.now)
        return if (model.wods.draft != null && nav.timerPage == TimerPage.WODS) wods(Msg.Wods.Leave, top, env) else top.only()
    }
    if (msg is Msg.Nav.ShowTimerPage) {
        // A named entry opens its list even after another tab hid a detail or setup.
        val base = if (msg.root) model.copy(timerSetup = null).wods { it.copy(detail = null, ideas = it.ideas.copy(page = IdeaPage.CLOSED)) } else model
        if (msg.page == nav.timerPage) return base.only()
        return base.nav { it.copy(timerPage = msg.page) }.copy(now = env.now) and Cmd.SaveTimerPage(msg.page)
    }
    val next = when (msg) {
        is Msg.Nav.ShowTimerPage -> nav
        is Msg.Nav.SelectTab -> nav.copy(tab = msg.tab,
            // Train tapped again while it shows: from the planner or the library back to the overview.
            trainPage = if (msg.tab == Tab.WORKOUTS && (nav.tab == Tab.WORKOUTS || model.liveMinimised)) TrainPage.OVERVIEW else nav.trainPage,
            timerOrigin = if (msg.tab == Tab.TIMER) nav.tab else Tab.WORKOUTS)
        is Msg.Nav.ShowHistory -> nav.copy(history = msg.view)
        Msg.Nav.OpenProgress -> nav.copy(tab = Tab.HISTORY, history = HistoryView.OVERVIEW, progressTop = nav.progressTop + 1)
        is Msg.Nav.ShowTrain -> nav.copy(tab = Tab.WORKOUTS, trainPage = msg.page, routine = null, draftRoutine = null)
        Msg.Nav.OpenTrainingLog -> nav.copy(tab = Tab.HISTORY, history = HistoryView.LOG)
        Msg.Nav.OpenMedals -> nav.copy(tab = Tab.HISTORY, history = HistoryView.MEDALS)
        Msg.Nav.OpenWorkout -> nav.copy(workoutOpen = true)
        Msg.Nav.CloseWorkout -> nav.copy(workoutOpen = false)
        is Msg.Nav.OpenRoutine -> if (model.state.routines.any { it.id == msg.id }) nav.copy(routine = msg.id) else nav
        Msg.Nav.CloseRoutine -> nav.copy(routine = null, draftRoutine = null)
        // The interval timer over everything asks before it ends, its result goes back to the Timer tab.
        // A hold timer closes first, without logging, and the rest screen goes down to the bar. Then the
        // history's sheet "What was it?", the workout (it keeps running), then the routine editor, a boxing round's sheet or the timer's setup, then any tab goes home.
        Msg.Nav.Back -> when {
            model.timer is TimerState.Running -> return timer(if ((model.timer as TimerState.Running).ending) Msg.Timer.KeepGoing else Msg.Timer.End, model, env)
            model.timer is TimerState.Finished -> return timer(Msg.Timer.Done, model, env)
            model.finish != null -> return model.closeFinish().only()
            model.habitsOpen && !showsWorkout(model) -> return model.copy(habitsOpen = false).only()
            model.hold != null -> return model.overlay(OverlayEvent.HoldClosed).only()
            showsRestScreen(model) -> return rest(Msg.Rest.Minimise, model, env)
            model.activitySheet != null -> return history(Msg.History.CloseActivity, model)
            // The weight sheet lies over the Food tab or Progress, and over a sheet of neither.
            model.weight.sheet != null && !showsWorkout(model) -> return weight(Msg.Weight.Close, model, env)
            model.weight.target && !showsWorkout(model) -> return weight(Msg.Weight.CloseTarget, model, env)
            showsWorkout(model) -> nav.copy(workoutOpen = false)
            // A sheet over the Food tab or its add screen goes first, then the add screen, then the tab.
            iconPickerOpen(model) -> return food(Msg.Food.CloseIcons, model, env)
            model.food.sheet != null -> return food(Msg.Food.CloseSheet, model, env)
            model.food.add != null -> return food(Msg.Food.CloseAdd, model, env)
            nav.tab == Tab.WORKOUTS && openRoutine(model) != null -> nav.copy(routine = null, draftRoutine = null)
            nav.tab == Tab.WORKOUTS && nav.trainPage != TrainPage.OVERVIEW -> nav.copy(trainPage = TrainPage.OVERVIEW)
            nav.tab == Tab.TIMER && model.timerSetup?.sheet != null -> return timer(Msg.Timer.CloseRound, model, env)
            nav.tab == Tab.TIMER && model.timerSetup != null -> return timer(Msg.Timer.CloseSetup, model, env)
            // The builder asks before it loses changes; the detail goes back to the list.
            nav.tab == Tab.TIMER && nav.timerPage == TimerPage.WODS && model.wods.draft != null -> return wods(Msg.Wods.Leave, model, env)
            nav.tab == Tab.TIMER && nav.timerPage == TimerPage.WODS && model.wods.detail != null -> return wods(Msg.Wods.Close, model, env)
            nav.tab == Tab.TIMER && nav.timerPage == TimerPage.WODS && model.wods.ideas.page != IdeaPage.CLOSED -> return ideaStep(IdeaAction.Back, model, env)
            nav.tab == Tab.TIMER -> nav.copy(tab = nav.timerOrigin, timerOrigin = Tab.WORKOUTS)
            nav.tab != Tab.HOME -> nav.copy(tab = Tab.HOME)
            else -> nav
        }
        is Msg.Nav.Restore -> Navigation(
            tab = msg.tab,
            history = msg.history,
            trainPage = msg.trainPage,
            workoutOpen = msg.workoutOpen,
            draftRoutine = msg.draft?.takeIf { draft ->
                msg.tab == Tab.WORKOUTS && msg.routine == null && model.state.routines.none { it.id == draft.id }
            },
            routine = msg.routine?.takeIf { id -> model.state.routines.any { it.id == id } },
            timerPage = nav.timerPage,
        )
    }
    // Build 24 kept the Food screen over Home: it comes back as the Food tab.
    val shown = if (msg is Msg.Nav.Restore && msg.food) next.copy(tab = Tab.FOOD) else next
    val food = foodWithTab(model.food, shown.tab, retapped = msg is Msg.Nav.SelectTab && msg.tab == Tab.FOOD && nav.tab == Tab.FOOD, today = localDay(env.now, env.zone))
    // Whatever comes on screen reads the clock, so Home and Progress date themselves with today even
    // when nothing ticked. Selecting the tab that shows does too. A move that changes nothing is ignored.
    // The weight sheet goes with the screen it lay over.
    val weighing = if (shown.tab != nav.tab || shown.workoutOpen != nav.workoutOpen || shown.history != nav.history) model.weight.copy(sheet = null, target = false) else model.weight
    val closedHabits = if (msg is Msg.Nav.SelectTab || shown.tab != Tab.HOME) model.copy(habitsOpen = false) else model
    return when {
        shown != nav || food != model.food -> closedHabits.copy(nav = shown, food = food, weight = weighing, now = env.now, zone = if (food != model.food) env.zone else model.zone)
        msg is Msg.Nav.SelectTab -> closedHabits.copy(now = env.now)
        else -> closedHabits
    }.only()
}

/**
 * The Food tab and its day go together: the tab opens on today (also when it is tapped while it shows), any other tab
 * leaves no day and no sheet behind. What is on the plate stays.
 */
private fun foodWithTab(food: FoodModel, tab: Tab, retapped: Boolean, today: String): FoodModel = when {
    tab == Tab.FOOD && (food.day == null || retapped) -> food.copy(day = today, followToday = true, sheet = null)
    tab != Tab.FOOD && food.day != null -> food.copy(day = null, followToday = true, add = null, sheet = null)
    else -> food
}

// The hold timer

/** A cue this late is not given: the hold started or ended while the app was away. */
private const val HOLD_CUE_LATE_MILLIS = 2_000L

/** One short pulse when the hold starts. */
val HOLD_START_VIBRATION: List<Long> = listOf(0, 150)

/** Three pulses when a countdown ends, like the end of a rest. */
val HOLD_END_VIBRATION: List<Long> = listOf(0, 300, 120, 300, 120, 300)

private fun holdCues(model: Model, beeps: Int, vibration: List<Long>): List<Cmd> = buildList {
    if (model.state.settings.sound) add(Cmd.Beep(beeps))
    if (model.state.settings.haptics) add(Cmd.Vibrate(vibration))
}

private fun hold(msg: Msg.Hold, model: Model, env: Env): Next {
    val hold = model.hold ?: return model.only()
    return when (msg) {
        Msg.Hold.SkipLeadIn ->
            if (hold.started || env.now >= hold.startsAt) model.only()
            else holdClock(model.hold { it.copy(startsAt = env.now) }.copy(now = env.now), env)
        Msg.Hold.Stop -> when {
            // Before the hold there is only Cancel and the skip.
            env.now < hold.startsAt -> model.only()
            // Its end passed before the tick that logs it: the whole target counts.
            env.now >= holdEndsAt(hold) -> holdClock(model.copy(now = env.now), env)
            else -> {
                val seconds = heldSeconds(hold, env.now)
                val closed = model.overlay(OverlayEvent.HoldClosed).copy(now = env.now)
                if (seconds < 1) closed.only() else touch(WorkoutEvent.LogHold(hold.exercise, hold.set, seconds), closed, env)
            }
        }
        Msg.Hold.Cancel -> model.overlay(OverlayEvent.HoldClosed).copy(now = env.now).only()
        Msg.Hold.Tick -> holdClock(model.copy(now = env.now), env)
    }
}

/**
 * Moves the hold timer to [Env.now]: the start of the hold is signalled once, and a hold whose end
 * has come is logged in full and signalled. Late signals are left out, so a hold that ended while
 * the app was away is logged without a beep on return.
 */
private fun holdClock(model: Model, env: Env): Next {
    val hold = model.hold ?: return model.only()
    val cmds = mutableListOf<Cmd>()
    var next = model
    if (!hold.started && env.now >= hold.startsAt) {
        next = next.hold { it.copy(started = true) }
        if (env.now - hold.startsAt <= HOLD_CUE_LATE_MILLIS) cmds += holdCues(model, beeps = 1, HOLD_START_VIBRATION)
    }
    val end = holdEndsAt(hold)
    if (env.now < end) return next and cmds
    if (env.now - end <= HOLD_CUE_LATE_MILLIS) cmds += holdCues(model, beeps = 3, HOLD_END_VIBRATION)
    val (logged, more) = touch(WorkoutEvent.LogHold(hold.exercise, hold.set, hold.target ?: MAX_HELD_SECONDS), next.overlay(OverlayEvent.HoldClosed), env)
    return logged and cmds + more
}

// The rest timer

/** Ten seconds before the end the lifter hears a warning. */
const val WARN_SECONDS = 10

/** A shorter rest would get the warning right after it started. */
const val WARN_MIN_REST_SECONDS = 20
const val EXTEND_SECONDS = 30

/** What "−15s" and "+15s" on the rest screen take away and add. */
const val ADJUST_SECONDS = 15

/** Long enough for the spoken cue to finish before the countdown service lets go. */
const val CUE_MILLIS = 4_000L

/** An "over" alarm this much early still counts: the system may fire a little before the time. */
private const val OVER_EARLY_MILLIS = 500L

/** The "ten seconds" alarm may come a little late; after this it is no warning any more. */
private const val TEN_LATE_MILLIS = 2_000L

/** Three strong pulses: felt in a pocket, different from any tap. */
val REST_OVER_VIBRATION: List<Long> = listOf(0, 300, 120, 300, 120, 300)

private fun startRest(model: Model, seconds: Int, note: String, env: Env, exerciseId: String?, set: Int): Next {
    val rest = RestState(env.now, env.now + seconds * 1000L, note, exerciseId, set.takeIf { exerciseId != null })
    val (started, cmds) = beginRest(model, rest, warn = seconds >= WARN_MIN_REST_SECONDS, env)
    // The first rest asks to allow notifications, so the next ones count down on the lock screen.
    // The rest starts whatever the answer is.
    if (started.notifications.granted || started.notifications.asked) return started and cmds
    return started.notifications { it.copy(asked = true) } and
        listOf(Cmd.MarkNotificationsAsked, Cmd.Ui(UiEvent.RequestNotificationPermission)) + cmds
}

/** Runs [rest]: kept for after the process ends, alarms set, countdown shown, an old "over" notice gone. */
private fun beginRest(model: Model, rest: RestState, warn: Boolean, env: Env): Next {
    val tenAt = rest.endsAt - WARN_SECONDS * 1000L
    return model.copy(rest = rest, now = env.now) and listOf(
        Cmd.SaveRest(rest),
        Cmd.ScheduleRestAlarms(tenAt = tenAt.takeIf { warn && it > env.now }, overAt = rest.endsAt),
        Cmd.HideRestOver,
        Cmd.ShowRestCountdown(restCountdown(rest, env.now)),
    )
}

internal fun stopRestCmds(): List<Cmd> = listOf(Cmd.SaveRest(null), Cmd.CancelRestAlarms, Cmd.HideRestCountdown, Cmd.HideRestOver)

internal fun stopRest(model: Model): Next = if (model.rest == null) model.only() else model.copy(rest = null) and stopRestCmds()

private fun rest(msg: Msg.Rest, model: Model, env: Env): Next {
    val current = model.rest
    val sound = model.state.settings.sound
    return when (msg) {
        Msg.Rest.Extend -> {
            if (current == null) return model.only()
            beginRest(model, current.copy(endsAt = maxOf(current.endsAt, env.now) + EXTEND_SECONDS * 1000L), warn = true, env)
        }
        Msg.Rest.Dismiss -> stopRest(model)
        // Moved like an extend: the alarms and the notification follow the new end.
        Msg.Rest.Shorten -> {
            if (current == null || env.now >= current.endsAt) return model.only()
            beginRest(model, current.copy(endsAt = maxOf(env.now, current.endsAt - ADJUST_SECONDS * 1000L)), warn = true, env)
        }
        Msg.Rest.Lengthen -> {
            if (current == null) return model.only()
            beginRest(model, current.copy(endsAt = maxOf(current.endsAt, env.now) + ADJUST_SECONDS * 1000L), warn = true, env)
        }
        Msg.Rest.Minimise -> model.overlay(OverlayEvent.Minimise).only()
        is Msg.Rest.Rated -> {
            // Only while the chip that sent it is still the rating: another choice made since keeps the screen.
            val log = model.session.active?.exercises?.getOrNull(msg.screen.exercise)
            if (log != null && rirOf(log, msg.screen.set) == msg.rir) model.overlay(OverlayEvent.Rated(msg.screen)).only() else model.only()
        }
        Msg.Rest.Open -> {
            val opened = model.overlay(OverlayEvent.Open)
            if (opened === model) model.only() else opened.copy(now = env.now).only()
        }
        Msg.Rest.AlarmTen -> {
            val left = (current ?: return model.only()).endsAt - env.now
            if (sound && left in 1..(WARN_SECONDS * 1000L + TEN_LATE_MILLIS)) model and Cmd.PlayCue(Cue.TEN_SECONDS) else model.only()
        }
        Msg.Rest.AlarmOver -> {
            if (current == null) return model.only()
            // Extended meanwhile: the old alarm is not the end any more.
            if (env.now < current.endsAt - OVER_EARLY_MILLIS) return model.only()
            val cmds = buildList {
                if (sound) add(Cmd.PlayCue(Cue.REST_OVER))
                add(Cmd.Vibrate(REST_OVER_VIBRATION))
                if (model.notifications.granted) add(Cmd.ShowRestOver(restOver(current)))
                add(Cmd.After(CUE_MILLIS, Msg.Rest.CueFinished(current)))
            }
            model.copy(now = env.now) and cmds
        }
        // Still the same rest: nothing counts down any more, so the service can go.
        is Msg.Rest.CueFinished -> if (model.rest == msg.rest) model and Cmd.HideRestCountdown else model.only()
        Msg.Rest.Tick -> if (current == null) model.only() else model.copy(now = env.now).only()
        is Msg.Rest.NotificationPermission -> {
            val allowed = model.notifications { it.copy(granted = msg.granted) }
            // The rest started before the answer came, so it has no notification yet. Running it again
            // with nothing added shows one. Not for short or ending rests, whose cues it would change.
            if (msg.granted && current != null && current.endsAt - current.startedAt >= WARN_MIN_REST_SECONDS * 1000L &&
                current.endsAt - env.now > (WARN_SECONDS + 1) * 1000L
            ) {
                beginRest(allowed, current.copy(endsAt = maxOf(current.endsAt, env.now)), warn = true, env)
            } else {
                allowed.only()
            }
        }
    }
}

// The app and its ways in

private fun app(msg: Msg.App, model: Model, env: Env): Next = when (msg) {
    // Health Connect may have been installed, updated or removed while the app was away.
    // A hold that ended while the app was away is logged now.
    is Msg.App.Foreground -> {
        // The phone may be in another time zone now: "today" of the food log follows it.
        val shown = model.notifications { it.copy(granted = msg.notificationsGranted) }
            .copy(visible = true, now = env.now, zone = env.zone).followToday(env)
        val (checked, cmds) = holdClock(shown, env)
        val checks = buildList {
            add(Cmd.Health(HealthJob.CheckAvailability))
            if (checked.state.habits.any { it.reminderMinute != null }) add(Cmd.ScheduleHabitReminder(nextHabitReminder(checked)))
            if (checked.health.retryNutritionOnReturn && checked.health.enabled && checked.state.pendingNutrition.isNotEmpty()) {
                add(Cmd.Health(HealthJob.CheckPermission(PermissionCheck.ROWS)))
            }
        }
        val ready = checked.health { it.copy(retryNutritionOnReturn = false) }
        val (updated, reads) = steps(Msg.Steps.Refresh, ready, env)
        updated and checks + cmds + reads
    }
    Msg.App.WorkoutTick -> if (model.visible && showsWorkout(model)) model.copy(now = env.now).only() else model.only()
    Msg.App.Background -> model.copy(visible = false)
        .health { it.copy(retryNutritionOnReturn = it.enabled && model.state.pendingNutrition.isNotEmpty()) }.only()
    is Msg.App.LaunchWorkout -> launch(msg, model, env)
}

private fun launch(msg: Msg.App.LaunchWorkout, model: Model, env: Env): Next {
    if (model.state.liveTraining != null || msg.restored || msg.fromHistory) return model.only()
    // Resume: the running workout just shows.
    if (model.session.active != null) return model.nav { it.copy(workoutOpen = true) }.only()
    val routines = model.state.routines
    if (routines.isEmpty()) return model.only()
    val id = msg.routineId
    val selected = if (id != null && routines.any { it.id == id }) model.withState { it.copy(nextRoutineId = id) } else model
    // A workout whose exercises were all deleted cannot start. The app opens on the home screen.
    return workout(WorkoutEvent.Start, selected, env)
}
