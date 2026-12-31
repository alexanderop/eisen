package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.IdeaAction

import io.github.alexanderop.eisen.app.elm.activitySheet
import io.github.alexanderop.eisen.app.elm.activitySheetFits
import io.github.alexanderop.eisen.app.elm.draft
import io.github.alexanderop.eisen.app.elm.flushHeart
import io.github.alexanderop.eisen.app.elm.restScreen
import io.github.alexanderop.eisen.app.elm.repsQuestion
import io.github.alexanderop.eisen.app.elm.hold
import io.github.alexanderop.eisen.feature.workout.MAX_HELD_SECONDS
import io.github.alexanderop.eisen.feature.workout.canRate
import io.github.alexanderop.eisen.feature.workout.rirOf
import io.github.alexanderop.eisen.app.elm.Session
import io.github.alexanderop.eisen.app.elm.WorkoutEvent
import io.github.alexanderop.eisen.app.elm.active
import io.github.alexanderop.eisen.app.elm.AmountFor
import io.github.alexanderop.eisen.app.elm.Cmd
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.HealthJob
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.RestScreen
import io.github.alexanderop.eisen.app.elm.Sub
import io.github.alexanderop.eisen.app.elm.UiEvent
import io.github.alexanderop.eisen.app.elm.exercises
import io.github.alexanderop.eisen.app.elm.holdFits
import io.github.alexanderop.eisen.app.elm.refreshHomeSurfaces
import io.github.alexanderop.eisen.app.elm.today
import io.github.alexanderop.eisen.app.elm.restScreenFits
import io.github.alexanderop.eisen.app.elm.showsWorkout
import io.github.alexanderop.eisen.app.elm.subscriptions
import io.github.alexanderop.eisen.app.elm.order
import io.github.alexanderop.eisen.feature.timer.MAX_OPEN_TIMER_SECONDS
import io.github.alexanderop.eisen.feature.timer.TimerMode
import io.github.alexanderop.eisen.feature.timer.timerConfig
import io.github.alexanderop.eisen.feature.timer.countsRoundsByTap
import io.github.alexanderop.eisen.app.elm.FoodSheet
import io.github.alexanderop.eisen.app.elm.Lookup
import io.github.alexanderop.eisen.feature.food.Online
import io.github.alexanderop.eisen.feature.food.mealItemOf
import io.github.alexanderop.eisen.feature.food.entriesOf
import io.github.alexanderop.eisen.feature.food.dayBefore
import io.github.alexanderop.eisen.app.elm.foodToday
import io.github.alexanderop.eisen.app.elm.openFoodDay
import io.github.alexanderop.eisen.feature.food.Food
import io.github.alexanderop.eisen.feature.food.PRODUCT_REQUESTS_PER_MINUTE
import io.github.alexanderop.eisen.feature.food.ProductAnswer
import io.github.alexanderop.eisen.feature.food.SEARCH_REQUESTS_PER_MINUTE
import io.github.alexanderop.eisen.feature.food.isPastOrToday
import io.github.alexanderop.eisen.feature.food.localDay
import io.github.alexanderop.eisen.feature.timer.timerSeconds
import io.github.alexanderop.eisen.app.elm.TimerState
import io.github.alexanderop.eisen.app.elm.TAP_GUARD_MILLIS
import io.github.alexanderop.eisen.app.elm.timerRun
import io.github.alexanderop.eisen.app.elm.MAX_QUERY
import io.github.alexanderop.eisen.app.elm.RESULT_GUARD_MILLIS
import io.github.alexanderop.eisen.app.elm.SET_TAP_GUARD_MILLIS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import io.github.alexanderop.eisen.feature.timer.wod.findWod
import io.github.alexanderop.eisen.feature.timer.wod.isLibraryWod
import io.github.alexanderop.eisen.feature.timer.wod.wod
import io.github.alexanderop.eisen.app.elm.draftFile
import io.github.alexanderop.eisen.app.elm.fitting
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import io.github.alexanderop.eisen.app.state.AppState

/*
 * The property walks: Msgs sent through `update`, and after every one of them every rule in [checkRules]. The app's
 * walk in [UpdateTest] mixes every feature's Msgs. FoodWalkTest, WorkoutWalkTest and HistoryWalkTest each walk one
 * feature with its own dice and count what that feature reached, and FinishOverFoodTest walks the recap over the Food
 * tab, so a change to one feature's Msgs moves no other feature's counts.
 */

/** A Msg of the walk with the time and the id it was sent with, so a part of the walk can be sent again. */
data class Sent(val msg: Msg, val now: Long, val id: String)

/** Where a walk stands: the step, and when each set (exercise id and index) was last logged from open by a tap. */
data class Walk(val step: Step, val opened: Map<Pair<String, Int>, Long> = emptyMap())

private fun wasRunningRun(step: Step) = (step.model.timer as? TimerState.Running)?.run

/**
 * What the walks reached, counted by [checkRules], so a generator that only ever sends ignored Msgs fails too. A walk
 * asserts the counts of its own feature only.
 */
class Reached {
    /** The kinds of Msg sent, for the check that no kind is forgotten. */
    val sent = mutableSetOf<Class<*>>()
    var finished = 0
    var changed = 0
    var held = 0
    var screens = 0
    var corrected = 0
    var picked = 0
    var rated = 0
    var doneScreens = 0
    var questions = 0
    var timed = 0
    var filed = 0
    var ranOut = 0
    var wodsSaved = 0
    var wodRuns = 0
    var wodsFiled = 0
    var drafted = 0
    var undone = 0
    var guarded = 0
    var boxingRuns = 0
    var boxingEdits = 0
    var ownSaved = 0
    var activitiesSet = 0
    var sheets = 0
    var foodLogged = 0
    var foodsFound = 0
    var foodChanged = 0
    var ownFoodsSaved = 0
    var foodsEdited = 0
    var iconsPicked = 0
    var labelsRead = 0
    var labelsFound = 0
    var lookups = 0
    var searches = 0
    var mealsSaved = 0
    var dailiesSaved = 0
    var dailiesLogged = 0
    var mealsChanged = 0
    var mealsAdded = 0
    var daysCopied = 0
    var foodSynced = 0
    var platesLogged = 0
    var plated = 0
    var plateEdits = 0
    var runs = 0
    var weighed = 0
    var targetsSet = 0
    var prefilled = 0
    var liftGoalsSet = 0
    var weightsDeleted = 0
    var checkInsShown = 0
    var checkInsTaken = 0
    var checkInsKept = 0
    var weightSynced = 0
    var bounced = 0
    var historyEdited = 0
    var historyDeleted = 0
    var historyRestored = 0
    var foodBesideTraining = 0
    var recapsOverFood = 0
}

/**
 * One walk from [start]. Every Msg [go] sends goes through [checkRules]; on a failure the walk is cut down to the Msgs
 * the failure needs, so the report is a handful of lines and not three hundred.
 */
class Walker(private val start: AppState, private val reached: Reached) {
    private val trail = mutableListOf<Sent>()
    private var walk = Walk(stepOf(start))
    val model: Model get() = walk.step.model

    fun go(sent: Sent) {
        trail += sent
        reached.sent += sent.msg.javaClass
        walk = runCatching { checkRules(walk, sent, reached) }.getOrElse { failure ->
            val shortest = shrink(trail) { part -> runCatching { part.fold(Walk(stepOf(start))) { at, next -> checkRules(at, next, Reached()) } }.isFailure }
            throw AssertionError("${failure.message}\nShortest walk that fails, ${shortest.size} of ${trail.size} Msgs:\n${shortest.joinToString("\n") { "  ${it.id} at ${it.now}: ${it.msg}" }}", failure)
        }
    }
}

/** Every kind of Msg the app has: the classes in [Msg] and its groups that are one themselves. */
internal fun msgKinds(group: Class<*> = Msg::class.java): List<Class<*>> = group.declaredClasses.filter { Msg::class.java.isAssignableFrom(it) }
    .flatMap { if (it.isInterface) msgKinds(it) else listOf(it) }

/** "Timer.Start", as it is written after `Msg.`. */
internal fun kindName(kind: Class<*>): String = kind.name.substringAfter("Msg$").replace('$', '.')

/** One Msg and every rule that must hold after it. Gives back where the walk stands then. */
fun checkRules(walk: Walk, sent: Sent, reached: Reached): Walk {
    val step = walk.step
    val (msg, now, id) = sent
    val after = step.send(msg, now = now, id = id)
    val where = "$id, $msg"
    // Orders of input nobody scripted (QA build 19: a double tap saved 4 instead of 5).
    // A set that was open is never left below its target by a tap that came faster than the guard.
    val event0 = (msg as? Msg.Workout)?.event
    var opened = walk.opened
    if (event0 is WorkoutEvent.TapSet && step.session is Session.Running) {
        val log = step.workout.exercises.getOrNull(event0.exercise)
        val before = log?.sets?.getOrNull(event0.set)
        val logged = after.session.active?.exercises?.getOrNull(event0.exercise)?.sets?.getOrNull(event0.set)
        if (log != null && before == null && logged != null) opened = opened + ((log.id to event0.set) to now)
        val since = log?.let { opened[it.id to event0.set] }
        if (log != null && before != null && since != null && now - since in 0 until SET_TAP_GUARD_MILLIS) {
            assertEquals("$where: a set logged ${now - since} ms ago was counted down", before, logged)
            reached.bounced++
        }
    }
    // A set's count only changes through a Msg that names that set, or the hold timer that holds it.
    val activeBefore = step.session.active
    val activeAfter = after.session.active
    if (activeBefore != null && activeAfter != null && activeBefore.id == activeAfter.id && msg !is Msg.Data) {
        for (log in activeAfter.exercises) {
            val old = activeBefore.exercises.firstOrNull { it.id == log.id } ?: continue
            for (set in old.sets.indices) {
                if (old.sets[set] == log.sets.getOrNull(set)) continue
                fun names(exercise: Int, at: Int) = activeBefore.exercises.getOrNull(exercise)?.id == log.id && at == set
                val named = when {
                    msg is Msg.WorkoutScreen.PickReps -> names(msg.exercise, msg.set)
                    msg is Msg.WorkoutScreen.LogSet -> log.id == msg.id && msg.set == set
                    msg is Msg.WorkoutScreen.ClearSet -> log.id == msg.id && msg.set == set
                    msg is Msg.Hold || msg is Msg.App.Foreground -> step.model.hold?.let { names(it.exercise, it.set) } ?: false
                    else -> when (val event = event0) {
                        is WorkoutEvent.TapSet -> names(event.exercise, event.set)
                        is WorkoutEvent.LogReps -> names(event.exercise, event.set)
                        is WorkoutEvent.CorrectReps -> names(event.exercise, event.set)
                        is WorkoutEvent.LogHold -> names(event.exercise, event.set)
                        else -> false
                    }
                }
                assertTrue("$where changed set $set of ${log.id} from ${old.sets[set]} to ${log.sets.getOrNull(set)}", named)
            }
        }
    }
    // A running rest of a logged set can always be opened: something lies over the workout for it,
    // and a rest screen there is the one of that set.
    val running = after.model.rest
    if (running != null && after.model.timer !is TimerState.Running) {
        val restId = running.exerciseId
        val restSet = running.set
        val restLog = after.session.active?.exercises?.firstOrNull { it.id == restId }
        if (restLog != null && restSet != null && restLog.sets.getOrNull(restSet) != null) assertNotNull("$where: a rest runs with no screen to open", after.model.overlay)
        (after.model.overlay as? RestScreen)?.takeIf { it !is RestScreen.SetDone }?.let { screen ->
            assertEquals(where, restId to restSet, screen.exerciseId to screen.set)
            assertEquals(where, after.session.active?.exercises?.indexOfFirst { it.id == screen.exerciseId }, screen.exercise)
        }
    }

    checkStateRules(step, msg, after, where)
    // Pure: the same Msg on the same model at the same time gives the same answer.
    assertEquals(where, after, step.send(msg, now = now, id = id))
    // The workout belongs to the session.
    assertEquals(where, after.session.active, after.state.active)
    // The file is written exactly when the saved state changed, with that state.
    val saves = after.cmds.filterIsInstance<Cmd.Save>()
    assertEquals(where, if (after.state != step.state) listOf(Cmd.Save(after.state)) else emptyList<Cmd>(), saves)
    checkSavedFiles(step, after, where)
    // The widget and the shortcuts are redrawn exactly when what they show changed, with that.
    val surfaces = refreshHomeSurfaces(after.model)
    val redraws = after.cmds.filterIsInstance<Cmd.RefreshHomeSurfaces>()
    val refreshChanged = after.state != step.state || today(after.model) != today(step.model)
    assertEquals(where, if (refreshChanged && surfaces != refreshHomeSurfaces(step.model)) listOf(surfaces) else emptyList<Cmd>(), redraws)
    // There is always a next workout, and it exists.
    val ids = after.state.routines.map { it.id }
    assertTrue(where, after.state.nextRoutineId in ids)
    // The editor never shows a routine that is gone.
    assertTrue(where, after.model.nav.routine == null || after.model.nav.routine in ids)
    // Every slot is a known exercise, at most once per routine.
    val known = exercises(after.model).map { it.id }.toSet()
    for (routine in after.state.routines) {
        assertTrue(where, routine.slots.all { it.exerciseId in known })
        assertEquals(where, routine.slots.size, routine.slots.map { it.exerciseId }.toSet().size)
    }
    // A hold timer only exists over an open set of a timed exercise of the running workout on
    // screen, and its clock runs as long as it does.
    after.model.hold?.let { hold ->
        assertTrue(where, after.session is Session.Running)
        assertTrue(where, holdFits(after.model, hold))
        assertTrue(where, showsWorkout(after.model))
        assertTrue(where, Sub.HoldClock(hold.startsAt) in subscriptions(after.model))
    }
    if (after.model.hold == null) assertTrue(where, subscriptions(after.model).none { it is Sub.HoldClock })
    // An open rest screen belongs to the running rest and a logged set of its exercise, and
    // never shows with a hold timer.
    // The "set done" screen has no rest and never minimises.
    after.model.restScreen?.let { screen ->
        if (screen is RestScreen.SetDone) {
            assertNull(where, after.model.rest)
            if (step.model.restScreen != screen) reached.doneScreens++
        } else {
            assertNotNull(where, after.model.rest)
        }
        assertTrue(where, restScreenFits(after.model, screen))
        if (step.model.restScreen == null) reached.screens++
    }
    // A reps question belongs to a max-reps set of the workout on screen; what lies over the workout always fits it.
    after.model.repsQuestion?.let { question ->
        assertTrue(where, showsWorkout(after.model))
        assertEquals(where, question.exerciseId, after.model.session.active?.exercises?.getOrNull(question.exercise)?.id)
        if (step.model.repsQuestion == null) reached.questions++
    }
    assertEquals(where, fitting(after.model, after.model.overlay), after.model.overlay)
    // A rating only ever sits on a logged set with a target count of reps, and never past the sets.
    for (log in after.state.history.flatMap { it.exercises } + after.state.active?.exercises.orEmpty()) {
        assertTrue(where, log.rir.size <= log.sets.size)
        for (set in log.rir.indices) if (log.rir[set] != null) assertTrue(where, canRate(log, set) && rirOf(log, set) != null)
    }
    // A set that was open and is logged starts with the rating of the set before (or with what was said last, as
    // the first of its exercise), and with none where ratings are off; nothing else ever fills a rating in.
    val ranBefore = (step.session as? Session.Running)?.run
    val ranAfter = (after.session as? Session.WithRun)?.run
    if (ranBefore != null && ranAfter != null && ranBefore.workout.id == ranAfter.workout.id && (msg as? Msg.Workout)?.event !is WorkoutEvent.RateSet) {
        for (old in ranBefore.workout.exercises) {
            val new = ranAfter.workout.exercises.firstOrNull { it.id == old.id } ?: continue
            if (old.sets.size != new.sets.size) continue
            for (set in new.sets.indices) {
                if (old.sets[set] == null && new.sets[set] != null) {
                    val expected = if (step.state.settings.trackRir) io.github.alexanderop.eisen.feature.workout.prefilledRir(old, set, ranBefore.lastRir) else null
                    assertEquals(where, expected, rirOf(new, set))
                    if (expected != null) reached.prefilled++
                } else if (new.sets[set] != null) {
                    assertEquals(where, rirOf(old, set), rirOf(new, set))
                }
            }
        }
    }
    // The wheels, the chips and putting the screen away or back never touch the rest, its alarms or its notification.
    val event = (msg as? Msg.Workout)?.event
    if (event is WorkoutEvent.CorrectReps || event is WorkoutEvent.RateSet || event is WorkoutEvent.SetWeight || msg == Msg.Rest.Minimise || msg == Msg.Rest.Open) {
        assertEquals(where, step.model.rest, after.model.rest)
        assertTrue(where, after.cmds.none { it is Cmd.SaveRest || it is Cmd.ScheduleRestAlarms || it is Cmd.CancelRestAlarms || it is Cmd.ShowRestCountdown })
        assertEquals(where, step.model.repsQuestion, after.model.repsQuestion)
    }
    // Any workout message writes the waiting heart readings, also one that changes nothing else.
    if (event is WorkoutEvent.RateSet && after.model != step.model.flushHeart()) {
        reached.rated++
        assertEquals(where, event.rir, rirOf(after.workout.exercises[event.exercise], event.set))
        assertEquals(where, step.workout.exercises[event.exercise].sets, after.workout.exercises[event.exercise].sets)
    }
    // A number picked on a logged set only corrects it, like the wheel: the rest runs on untouched.
    if (msg is Msg.WorkoutScreen.PickReps && step.session is Session.Running) {
        val before = step.workout.exercises.getOrNull(msg.exercise)
        assertTrue(where, after.state.pickedReps)
        if (before != null && before.sets.getOrNull(msg.set) != null) {
            assertEquals(where, step.model.rest, after.model.rest)
            assertTrue(where, after.cmds.none { it is Cmd.SaveRest || it is Cmd.ScheduleRestAlarms || it is Cmd.CancelRestAlarms || it is Cmd.ShowRestCountdown })
        } else if (before != null && before.targetReps != null && !before.timed && msg.set in before.sets.indices && msg.reps in 0..io.github.alexanderop.eisen.feature.workout.MAX_LOGGED_REPS) {
            assertEquals(where, msg.reps, after.workout.exercises[msg.exercise].sets[msg.set])
            reached.picked++
        }
    }
    if (event is WorkoutEvent.CorrectReps && after.model != step.model.flushHeart()) {
        reached.corrected++
        assertEquals(where, step.model.restScreen, after.model.restScreen)
        assertEquals(where, event.reps, after.workout.exercises[event.exercise].sets[event.set])
    }
    // The timer logs a set of its own exercise only, never more than its target.
    val before = step.model.hold
    if (before != null && after.model.hold == null && msg is Msg.Hold && after.session is Session.Running) {
        val logged = after.workout.exercises.getOrNull(before.exercise)?.sets?.getOrNull(before.set)
        if (logged != null) {
            reached.held++
            assertTrue(where, logged in 1..(before.target ?: MAX_HELD_SECONDS))
        }
    }
    // An interval timer: a run covers the rest and everything over the workout, and its clock runs while it goes.
    val run = after.model.timerRun
    if (run != null) {
        assertNull(where, after.model.rest)
        assertNull(where, after.model.overlay)
        val tick = if (run.config.mode == TimerMode.BOXING) 500L else 1000L
        assertEquals(where, run.pausedAt == null, Sub.TimerClock(run.startedAt + run.paused, tick) in subscriptions(after.model))
    } else {
        assertTrue(where, subscriptions(after.model).none { it is Sub.TimerClock })
    }
    // A WOD run keeps the time of every tap, one per tap and in order; a plain timer keeps none.
    for (kept in listOfNotNull(run, (after.model.timer as? TimerState.Finished)?.undo)) {
        if (kept.wod != null) {
            assertEquals(where, kept.taps, kept.splits.size)
            assertEquals(where, kept.splits.sorted(), kept.splits)
        } else {
            assertTrue(where, kept.splits.isEmpty())
        }
    }
    // A skipped rest never adds a split or a tap.
    if (msg == Msg.Timer.SkipRest && run != null && wasRunningRun(step) != null) {
        assertEquals(where, wasRunningRun(step)!!.splits, run.splits)
        assertEquals(where, wasRunningRun(step)!!.taps, run.taps)
    }
    // The result does not answer within a second of showing: that is the thumb of the last tap.
    val shown = step.model.timer as? TimerState.Finished
    if (shown != null && msg is Msg.Timer && now - shown.at in 0 until RESULT_GUARD_MILLIS &&
        (msg == Msg.Timer.UndoFinish || msg == Msg.Timer.Done || msg == Msg.Timer.Again || msg == Msg.Timer.DontCount || msg is Msg.Timer.CorrectRounds)
    ) {
        assertSame(where, step.model, after.model)
        reached.guarded++
    }
    // The run is kept in its file exactly when it changed, with that run. A heart reading comes every second, so
    // those are written in batches of 15 and may change nothing but the trace.
    val kept = after.cmds.filterIsInstance<Cmd.SaveTimer>()
    val reading = msg is Msg.HeartRate.Reading && run != null
    if (reading) assertEquals(where, step.model.timerRun, run?.copy(heart = step.model.timerRun?.heart))
    val due = run != step.model.timerRun && (!reading || (run?.heart?.points?.size ?: 0) % 15 == 0)
    assertEquals(where, if (due) listOf(Cmd.SaveTimer(run)) else emptyList<Cmd>(), kept)
    if (run != null && step.model.timerRun == null) reached.timed++
    // A round counts only when the one before is at least the tap guard ago.
    val wasRunning = step.model.timer as? TimerState.Running
    if (msg == Msg.Timer.Tap && run != null && wasRunning != null && run.taps > wasRunning.run.taps) {
        val last = wasRunning.tappedAt
        assertTrue(where, last == null || now - last >= TAP_GUARD_MILLIS)
    }
    // A corrected result is the same session as the one in the history.
    val finishedTimer = after.model.timer as? TimerState.Finished
    if (msg is Msg.Timer.CorrectRounds && finishedTimer != null && after.model != step.model) {
        assertTrue(where, finishedTimer.session.rounds >= 0)
        assertTrue(where, finishedTimer.session in after.state.timerSessions)
    }
    // The history of timers only grows by a run that ended, with numbers it can have.
    if (msg is Msg.Timer && msg != Msg.Timer.UndoDeleteSession && after.state.timerSessions.size != step.state.timerSessions.size) {
        if (after.state.timerSessions.size > step.state.timerSessions.size) {
            val ended = step.model.timerRun
            val session = after.state.timerSessions.first()
            assertNotNull(where, ended)
            assertEquals(where, ended!!.id, session.id)
            assertEquals(where, session, (after.model.timer as? TimerState.Finished)?.session)
            // The last tap of a WOD is filed with the run, so the run its result can bring back has it.
            val filedRun = (after.model.timer as? TimerState.Finished)?.undo ?: ended
            assertEquals(where, filedRun.splits.takeIf { filedRun.wod != null && it.isNotEmpty() }, session.splits)
            assertTrue(where, session.seconds in 0..(timerSeconds(session.config) ?: MAX_OPEN_TIMER_SECONDS))
            assertTrue(where, session.finishedAt >= session.startedAt && session.rounds >= 0)
            if (!countsRoundsByTap(session.config.mode)) assertTrue(where, session.rounds <= session.config.rounds)
            reached.filed++
            if (session.completed && msg != Msg.Timer.Finish && msg != Msg.Timer.Tap) reached.ranOut++
        } else {
            assertTrue(where, msg is Msg.Timer.DeleteSession || msg == Msg.Timer.UndoFinish || msg == Msg.Timer.DontCount)
        }
    }
    // The lifter's WODs: ids of their own, never a benchmark's, each in its limits; the draft too, but for its name.
    val own = after.state.wods.map { it.id }
    assertEquals(where, own.size, own.toSet().size)
    assertTrue(where, own.none(::isLibraryWod))
    for (saved in after.state.wods) assertEquals(where, wod(saved), saved)
    after.model.wods.draft?.let { draft ->
        assertEquals(where, wod(draft.wod).copy(name = draft.wod.name), draft.wod)
        if (step.model.wods.draft == null) reached.drafted++
    }
    after.model.wods.detail?.let { assertNotNull(where, findWod(after.state.wods, it)) }
    // The suggestions only open over something typed, and the search fits its field.
    assertTrue(where, !after.model.wods.suggesting || after.model.wods.query.isNotBlank())
    assertTrue(where, after.model.wods.query.length <= MAX_QUERY)
    // The draft file is written exactly when what it keeps changed, with that.
    val keptAfter = draftFile(after.model.wods.builder)
    assertEquals(where, if (keptAfter != draftFile(step.model.wods.builder)) listOf(Cmd.SaveDraft(keptAfter)) else emptyList<Cmd>(), after.cmds.filterIsInstance<Cmd.SaveDraft>())
    // A finished WOD run is complete only with every step tapped off; Undo brings back the run its last tap ended.
    val ended = (step.model.timer as? TimerState.Finished)?.undo
    if (msg == Msg.Timer.UndoFinish && ended != null && after.model != step.model) {
        reached.undone++
        assertEquals(where, ended.taps - 1, after.model.timerRun!!.taps)
        assertTrue(where, after.state.timerSessions.none { it.id == ended.id })
    }
    // A boxing plan always has one round per round and stays in its limits, wherever it is kept,
    // and a boxing run always has the seed that picks its combinations.
    val setup = after.model.timerSetup
    val configs = listOfNotNull(setup?.config, run?.config, (after.model.timer as? TimerState.Finished)?.session?.config) +
        after.state.timerConfigs.values + after.state.timerPresets.map { it.config } + after.state.timerSessions.map { it.config }
    for (config in configs.filter { it.mode == TimerMode.BOXING }) {
        assertEquals(where, timerConfig(config), config)
        assertEquals(where, config.rounds, config.boxing!!.rounds.size)
    }
    if (run?.config?.mode == TimerMode.BOXING) {
        assertNotNull(where, run.seed)
        if (run.id != step.model.timerRun?.id) reached.boxingRuns++
    }
    setup?.sheet?.let { assertTrue(where, it.index in 0 until setup.config.rounds && setup.config.mode == TimerMode.BOXING) }
    // A run waits for the notification question only while none goes, and a boxing setup's edits are its mode's last config.
    if (after.model.pendingStart != null) assertNull(where, run)
    // One opened from a saved timer is that timer's until "Update preset", and leaves the mode's own plan alone.
    if (setup?.config?.mode == TimerMode.BOXING && setup.presetId == null && step.model.timerSetup?.presetId == null && msg is Msg.Timer && step.model.timerSetup?.config != setup.config && msg !is Msg.Timer.Open && msg !is Msg.Timer.OpenPreset && msg !is Msg.Timer.StartPreset) {
        assertEquals(where, setup.config, after.state.timerConfigs[TimerMode.BOXING])
    }
    if (setup?.config?.mode == TimerMode.BOXING && step.model.timerSetup?.config?.boxing != setup.config.boxing && step.model.timerSetup?.config?.mode == TimerMode.BOXING) reached.boxingEdits++
    // A boxing plan is always within its limits: the lifter's own combinations valid and unique, every pick one the round can call.
    setup?.config?.boxing?.let { plan ->
        assertEquals(where, plan, io.github.alexanderop.eisen.feature.timer.boxing.boxingPlan(plan, plan.rounds.size))
        assertEquals(where, plan.own.map { it.id }.distinct(), plan.own.map { it.id })
        assertTrue(where, plan.own.size <= io.github.alexanderop.eisen.feature.timer.boxing.MAX_OWN_COMBOS)
        if (msg is Msg.Timer.SaveOwn && plan.own != step.model.timerSetup?.config?.boxing?.own) reached.ownSaved++
    }
    if (msg == Msg.Wods.Save && after.state != step.state) reached.wodsSaved++
    // What a finished timer was: a WOD never has one, the result says the same as the history, and a chip
    // changes the activity of the one session it names and nothing else of the history.
    assertTrue(where, after.state.timerSessions.none { it.wodId != null && it.activity != null })
    (after.model.timer as? TimerState.Finished)?.session?.let { shownSession ->
        after.state.timerSessions.firstOrNull { it.id == shownSession.id }?.let { assertEquals(where, it.activity, shownSession.activity) }
    }
    // (A run that ran out before the Msg is filed first, whatever the Msg: only without one is the chip all that happened.)
    if (msg is Msg.Timer.SetActivity && step.model.timerRun == null && after.state != step.state) {
        reached.activitiesSet++
        assertEquals(where, step.state.copy(timerSessions = after.state.timerSessions.map { if (it.id == msg.id) it.copy(activity = null) else it }), step.state.copy(timerSessions = step.state.timerSessions.map { if (it.id == msg.id) it.copy(activity = null) else it }))
        assertEquals(where, msg.activity, after.state.timerSessions.first { it.id == msg.id }.activity)
    }
    // The sheet "What was it?" only lies over the log, for a plain timer that is filed.
    after.model.activitySheet?.let { sheet ->
        assertTrue(where, activitySheetFits(after.model, sheet))
        if (step.model.activitySheet == null) reached.sheets++
    }
    // A run carries a WOD exactly when it was started from one, and leaves the setups of the modes alone.
    if (run != null && run.id != step.model.timerRun?.id) {
        val expected = when {
            msg is Msg.Wods.Ideas && msg.action == IdeaAction.Start -> step.model.wods.ideas.current?.let { findWod(step.state.wods, it.id) ?: it }
            msg is Msg.Wods.Start -> findWod(step.state.wods, msg.id)
            msg == Msg.Timer.Again -> (step.model.timer as? TimerState.Finished)?.wod?.let { findWod(step.state.wods, it.id) ?: it }
            msg == Msg.Timer.UndoFinish -> (step.model.timer as? TimerState.Finished)?.undo?.wod
            // A run that waited for the notification question starts with its answer.
            msg is Msg.Rest.NotificationPermission -> step.model.pendingStart?.wod
            else -> null
        }
        assertEquals(where, expected, run.wod)
        if (run.wod != null) {
            reached.wodRuns++
            assertEquals(where, step.state.timerConfigs, after.state.timerConfigs)
        }
    }
    // A filed run of a WOD is filed under its id, and its result shows the WOD.
    if (after.state.timerSessions.size > step.state.timerSessions.size && msg is Msg.Timer && msg != Msg.Timer.UndoDeleteSession) {
        val session = after.state.timerSessions.first()
        assertEquals(where, step.model.timerRun?.wod?.id, session.wodId)
        assertEquals(where, step.model.timerRun?.wod, (after.model.timer as TimerState.Finished).wod)
        if (session.wodId != null) reached.wodsFiled++
    }
    // The food log. A day adds up to the sum of its entries, on the Food screen and on the Home card.
    val log = after.state.foodLog
    openFoodDay(after.model)?.let { day ->
        assertEquals(where, log.filter { it.day == day.day }.sortedBy { it.at }, day.entries)
        assertEquals(where, day.entries.sumOf { it.kcal }, day.totals.kcal)
        // The timeline holds every entry of the day once, and its groups add up to the day.
        assertEquals(where, day.entries.map { it.id }.sorted(), day.groups.flatMap { group -> group.entries.map { it.id } }.sorted())
        assertEquals(where, day.totals.kcal, day.groups.sumOf { it.totals.kcal })
        assertTrue(where, isPastOrToday(day.day, localDay(now, java.time.ZoneOffset.UTC)))
    }
    val today = foodToday(after.model)
    assertEquals(where, log.filter { it.day == today.day }.sumOf { it.kcal }, today.totals.kcal)
    // An entry never changes but by its own sheet: editing or deleting its food leaves it as it was.
    val sheetBefore = step.model.food.sheet
    val edited = ((sheetBefore as? FoodSheet.Amount)?.target ?: (sheetBefore as? FoodSheet.Quick)?.target as? AmountFor.Entry)?.let { (it as? AmountFor.Entry)?.id }
    for (entry in log) {
        val old = step.state.foodLog.firstOrNull { it.id == entry.id } ?: continue
        if (old != entry) {
            // A group's own Msgs name its entries: how they are grouped, or their time, and nothing they were made of.
            val grouped = (msg is Msg.Food.Combine || msg is Msg.Food.EditGroup || msg is Msg.Food.Separate || msg == Msg.Food.UndoGroup) && entry.copy(diary = old.diary) == old
            val moved = msg is Msg.Food.ChangeGroupTime && entry.id in msg.ids && entry.copy(at = old.at) == old
            assertTrue("$where changed the entry ${entry.id}", grouped || moved || (msg == Msg.Food.ConfirmAmount || msg is Msg.Food.SaveQuick) && edited == entry.id || msg is Msg.Data)
            reached.foodChanged++
        }
    }
    if (msg is Msg.Food.SaveOwn || msg is Msg.Food.DeleteOwn || msg is Msg.Food.EditOwn) {
        assertEquals(where, step.state.foodLog, log)
        if (after.state.foods != step.state.foods) reached.foodsEdited++
    }
    // Making, changing or deleting a meal never changes the log.
    if (msg is Msg.Food.SaveNewMeal || msg is Msg.Food.SaveMeal || msg is Msg.Food.DeleteMeal || msg is Msg.Food.SetMealAmount || msg is Msg.Food.RemoveMealItem) {
        assertEquals(where, step.state.foodLog, log)
        if (after.state.meals.size > step.state.meals.size) reached.mealsSaved++
        if (after.state.meals != step.state.meals && msg !is Msg.Food.SaveNewMeal) reached.mealsChanged++
    }
    // Only the meal Msgs change the meals; a backup or a Reset brings or clears them.
    if (msg !is Msg.Food && msg !is Msg.Data) assertEquals(where, step.state.meals, after.state.meals)
    // A meal adds exactly its items, on the day shown, after what was there.
    if (msg is Msg.Food.AddMeal && log != step.state.foodLog) {
        val meal = step.state.meals.first { it.id == msg.id }
        assertEquals(where, step.state.foodLog, log.take(step.state.foodLog.size))
        val added = log.drop(step.state.foodLog.size)
        assertEquals(where, meal.items, added.map(::mealItemOf))
        assertTrue(where, added.all { it.day == step.model.food.day })
        reached.mealsAdded++
    }
    // A copied day adds exactly the entries of the day before, to an empty day.
    if (msg == Msg.Food.CopyDayBefore && log != step.state.foodLog) {
        val day = step.model.food.day ?: ""
        assertEquals(where, emptyList<Any>(), step.state.foodLog.filter { it.day == day })
        val added = log.drop(step.state.foodLog.size)
        assertEquals(where, entriesOf(step.state.foodLog, dayBefore(day)).map { it.copy(id = "", at = 0, day = "") }, added.map { it.copy(id = "", at = 0, day = "") })
        reached.daysCopied++
    }
    // Health Connect follows the food log exactly while sync is on and food may be written.
    val health = after.cmds.filterIsInstance<Cmd.Health>().map { it.job }
    val foodWritten = health.filterIsInstance<HealthJob.Upsert>().flatMap { it.food } + health.filterIsInstance<HealthJob.SyncPast>().flatMap { it.food }
    val foodRemoved = health.filterIsInstance<HealthJob.Delete>().flatMap { it.food }
    if (after.model.health.enabled && step.model.health.food && after.model.health.food && msg !is Msg.Health) {
        val before = step.state.foodLog.associateBy { it.id }
        assertEquals(where, log.filter { before[it.id] != it }, foodWritten)
        assertEquals(where, step.state.foodLog.map { it.id }.filter { id -> log.none { it.id == id } }, foodRemoved)
        if (foodWritten.isNotEmpty()) reached.foodSynced++
    } else if (msg !is Msg.Health && (!step.model.health.food || !step.model.health.enabled)) {
        assertEquals(where, emptyList<Any>(), foodWritten + foodRemoved)
    }
    // Ids stay unique, whatever logged them.
    assertEquals(where, log.size, log.map { it.id }.toSet().size)
    // A daily logs at most once a day, whatever logged it: by itself, ticked, or a copied day that brought it along.
    val batches = log.filter { it.daily != null }.groupBy { it.daily to it.day }.mapValues { (_, entries) -> entries.map { it.id.substringBefore('.') }.toSet() }
    assertTrue("$where logged a daily twice on a day: ${batches.filterValues { it.size > 1 }}", batches.values.all { it.size <= 1 })
    if (log.count { it.daily != null } > step.state.foodLog.count { it.daily != null }) reached.dailiesLogged++
    // Only the food Msgs change the dailies; a backup or a Reset brings or clears them. None of them changes an entry.
    if (msg !is Msg.Food && msg !is Msg.Data) assertEquals(where, step.state.dailies, after.state.dailies)
    if (after.state.dailies.size > step.state.dailies.size) reached.dailiesSaved++
    // No number of the food log beyond its limit.
    val broken = foodOutOfLimits(after.state)
    assertTrue("$where: $broken", broken.isEmpty())
    // A sheet lies only over the Food screen, and Open Food Facts gets no more than its limits allow.
    if (after.model.food.sheet != null) assertNotNull(where, after.model.food.day)
    after.cmds.filterIsInstance<Cmd.LookUpProduct>().forEach { cmd ->
        assertEquals(where, Lookup.Looking(cmd.barcode), (after.model.food.sheet as? FoodSheet.LookingUp)?.lookup)
        reached.lookups++
    }
    after.cmds.filterIsInstance<Cmd.SearchFoods>().forEach { cmd ->
        assertEquals(where, Online.Searching(cmd.query, cmd.request), after.model.food.add?.online)
        reached.searches++
    }
    // The plate. Logging it adds exactly its items, on the day shown, after what was there, and empties it.
    val plateBefore = step.model.food.plate
    val plate = after.model.food.plate
    if (msg == Msg.Food.LogPlate && log != step.state.foodLog) {
        assertEquals(where, step.state.foodLog, log.take(step.state.foodLog.size))
        val added = log.drop(step.state.foodLog.size)
        assertEquals(where, plateBefore.map { it.entry.copy(id = "", at = 0, day = "") }, added.map { it.copy(id = "", at = 0, day = "") })
        // An explicitly chosen plate time is a wall time of the selected diary day, not the save instant.
        val expectedAt = step.model.food.add?.minute?.let { minute ->
            step.model.food.day?.let { io.github.alexanderop.eisen.feature.food.atOfDay(it, minute, after.model.zone) }
        } ?: now
        assertTrue(where, added.all { it.day == step.model.food.day && it.at == expectedAt })
        assertEquals(where, emptyList<Any>(), plate)
        reached.platesLogged++
    }
    // Nothing but Log, Clear and taking an item off makes the plate smaller (and a Reset, which erases all).
    val gone = plateBefore.map { it.entry.id } - plate.map { it.entry.id }.toSet()
    if (gone.isNotEmpty()) {
        assertTrue("$where took $gone off the plate", msg == Msg.Food.LogPlate || msg == Msg.Food.ClearPlate || msg == Msg.Data.Reset || msg is Msg.Food.RemovePlateItem && gone == listOf(msg.id))
    }
    if (plate.size > plateBefore.size) reached.plated++
    if (plate.size == plateBefore.size && plate != plateBefore) reached.plateEdits++
    // The plate stays in its limits, and its file is written exactly when it changed, with it.
    assertTrue(where, plate.size <= io.github.alexanderop.eisen.feature.food.MAX_PLATE_ITEMS)
    assertEquals(where, plate.size, plate.map { it.entry.id }.toSet().size)
    assertTrue("$where: ${plateOutOfLimits(plate)}", plateOutOfLimits(plate).isEmpty())
    assertEquals(where, if (plate != plateBefore) listOf(Cmd.SavePlate(plate)) else emptyList<Cmd>(), after.cmds.filterIsInstance<Cmd.SavePlate>())
    // The add screen only lies over the Food tab, and a sheet for the plate only over the add screen.
    if (after.model.food.add != null) assertNotNull(where, after.model.food.day)
    val target = (after.model.food.sheet as? FoodSheet.Amount)?.target ?: (after.model.food.sheet as? FoodSheet.Quick)?.target
    if (target == AmountFor.Plate || target is AmountFor.OnPlate) assertNotNull(where, after.model.food.add)
    if (target is AmountFor.OnPlate) assertTrue(where, plate.any { it.entry.id == target.id })
    // A camera result never adds food. Only a deliberate tap can launch the scanner.
    if (msg is Msg.Food.Scanned || msg is Msg.Food.Looked && (step.model.food.sheet as? FoodSheet.LookingUp)?.direct == false) {
        assertEquals(where, plateBefore, plate)
        assertEquals(where, step.state.foodLog, log)
    }
    if (UiEvent.ScanBarcode in after.uiEvents) assertTrue(where, msg == Msg.Food.Scan || msg == Msg.Food.OpenScan)
    if (after.model.food.add?.barcodeMode != null && step.model.food.add?.barcodeMode == null) reached.runs++
    assertTrue(where, after.model.food.lookups.count { now - it < 60_000 } <= PRODUCT_REQUESTS_PER_MINUTE)
    assertTrue(where, after.model.food.searches.count { now - it < 60_000 } <= SEARCH_REQUESTS_PER_MINUTE)
    if (log.size > step.state.foodLog.size && msg is Msg.Food) reached.foodLogged++
    if (msg is Msg.Food.Looked && msg.answer is ProductAnswer.Found && after.model.food.sheet is FoodSheet.Amount && step.model.food.sheet is FoodSheet.LookingUp) reached.foodsFound++
    if (msg is Msg.Food.SaveOwn && after.state.foods.size > step.state.foods.size) reached.ownFoodsSaved++
    // A picture changes no number: of no entry, no food, nothing on the plate.
    if (msg is Msg.Food.PickIcon || msg is Msg.Food.ReviewPicture || msg == Msg.Food.OpenIcons || msg == Msg.Food.CloseIcons) {
        assertEquals(where, step.state.foodLog, log)
        assertEquals(where, step.state.foods.map { it.copy(icon = null, pictureOrigin = null) }, after.state.foods.map { it.copy(icon = null, pictureOrigin = null) })
        assertEquals(where, step.model.food.plate, after.model.food.plate)
        if (after.state != step.state) reached.iconsPicked++
    }
    // A photo of a label read, alone, adds no food and no entry and changes no number of one: it only fills a form.
    if (msg is Msg.Food.ReadLabel || msg is Msg.Food.ChoosePhoto || msg == Msg.Food.PhotoChosen || msg == Msg.Food.PhotoCancelled ||
        msg is Msg.Food.LabelRecognized || msg is Msg.Food.LabelFailed || msg == Msg.Food.RetryPhoto || msg == Msg.Food.TypeItIn
    ) {
        assertEquals(where, step.state, after.state)
        assertEquals(where, step.model.food.plate, after.model.food.plate)
        if (msg is Msg.Food.LabelRecognized && step.model.food.sheet != after.model.food.sheet) reached.labelsRead++
        if ((after.model.food.sheet as? FoodSheet.Own)?.read != null && (step.model.food.sheet as? FoodSheet.Own)?.read == null) reached.labelsFound++
    }
    // The photo's flow only lies over the Food tab.
    if (after.model.food.sheet is FoodSheet.Photo) assertNotNull(where, after.model.food.day)
    // The picture of a food the phone keeps changes only by the grid, its own form, a new answer of Open Food Facts
    // that is kept (a lookup, or a hit added or logged), a backup or a Reset; the choices for plain foods only by the grid.
    for (food in after.state.foods) {
        val old = step.state.foods.firstOrNull { it.id == food.id } ?: continue
        val kept = msg is Msg.Food.Looked || msg == Msg.Food.ConfirmAmount || msg == Msg.Food.LogPlate
        if (old.icon != food.icon) assertTrue(where, msg is Msg.Food.PickIcon || msg is Msg.Food.ReviewPicture || msg is Msg.Food.SaveOwn || kept || msg is Msg.Data)
    }
    if (after.state.plainIcons != step.state.plainIcons) assertTrue(where, msg is Msg.Food.PickIcon || msg is Msg.Food.ReviewPicture || msg is Msg.Data)
    // The weight log: one weight a day, in order, every number in its limits.
    val weightBroken = weightOutOfLimits(after.state)
    assertTrue("$where: $weightBroken", weightBroken.isEmpty())
    // The weights change only by the sheet's Save, its Delete and the Undo of it, a backup or a Reset.
    if (after.state.weights != step.state.weights) {
        assertTrue(where, msg == Msg.Weight.Save || msg == Msg.Weight.Delete || msg == Msg.Weight.UndoDelete || msg is Msg.Data)
        if (msg == Msg.Weight.Save) {
            val sheet = step.model.weight.sheet
            assertNotNull(where, sheet)
            assertEquals(where, step.state.weights.filter { it.day != sheet!!.day }, after.state.weights.filter { it.day != sheet!!.day })
            reached.weighed++
        }
        if (msg == Msg.Weight.Delete) reached.weightsDeleted++
    }
    // The calorie target changes only by a tap on Take or by the goal sheet's Save (or a backup, a Reset); the
    // goal pace and the check-in's answer only by those and by Keep.
    if (after.state.foodGoal != step.state.foodGoal) assertTrue(where, msg == Msg.Weight.TakeCheckIn || msg is Msg.Food.SaveGoal || msg is Msg.Settings.SaveNutrition || msg is Msg.Food.FixPlan || msg is Msg.Weight.SetTarget || msg == Msg.Weight.CatchUp || msg is Msg.Data)
    if (after.state.weightGoal != step.state.weightGoal) assertTrue(where, msg == Msg.Weight.TakeCheckIn || msg == Msg.Weight.KeepCheckIn || msg is Msg.Food.SaveGoal || msg is Msg.Settings.SaveNutrition || msg is Msg.Food.FixPlan || msg is Msg.Weight.SetTarget || msg == Msg.Weight.ClearTarget || msg == Msg.Weight.CatchUp || msg == Msg.Weight.MoveDay || msg is Msg.Data)
    // The goal of a day is kept from the moment it changes: a change of the calorie goal or its direction leaves
    // a mark of today, so the days before keep the goal they were logged under.
    if (msg !is Msg.Data && (after.state.foodGoal.kcal != step.state.foodGoal.kcal || after.state.weightGoal.direction != step.state.weightGoal.direction)) {
        val mark = after.state.goalMarks.lastOrNull()
        assertEquals(where, io.github.alexanderop.eisen.app.elm.today(after.model) to (after.state.foodGoal.kcal ?: 0), mark?.day to mark?.kcal)
    }
    // A weight to lift changes only by its sheet's Save and Remove (or a backup, a Reset), and only an exercise
    // with a weight on it has one.
    if (after.state.liftGoals != step.state.liftGoals) {
        assertTrue(where, msg is Msg.LiftGoals || msg is Msg.Data)
        if (msg is Msg.LiftGoals.Set) reached.liftGoalsSet++
    }
    for (id in after.state.liftGoals.keys - step.state.liftGoals.keys) if (msg is Msg.LiftGoals) assertTrue(where, io.github.alexanderop.eisen.app.elm.findExercise(after.model, id)?.let { io.github.alexanderop.eisen.feature.workout.canHaveLiftGoal(it) } == true)
    // The weight to reach changes only by its sheet's Save and Remove (or a backup, a Reset), and is always a day
    // to come as of the day it was chosen.
    if (after.state.weightGoal.target != step.state.weightGoal.target) assertTrue(where, msg is Msg.Weight.SetTarget || msg == Msg.Weight.ClearTarget || msg == Msg.Weight.MoveDay || msg is Msg.Data)
    if (msg is Msg.Weight.SetTarget || msg == Msg.Weight.ClearTarget) assertFalse(where, after.model.weight.target)
    if (msg is Msg.Weight.SetTarget && after.state.weightGoal.target != step.state.weightGoal.target) reached.targetsSet++
    // The target sheet never lies under the weight sheet's, and goes with the screen it lay over.
    if (after.model.weight.target && msg != Msg.Weight.OpenTarget) assertTrue(where, step.model.weight.target)
    val checkedBefore = io.github.alexanderop.eisen.app.elm.checkIn(step.model)
    val checked = io.github.alexanderop.eisen.app.elm.checkIn(after.model)
    if (msg == Msg.Weight.TakeCheckIn && after.state != step.state) {
        // Only a card on screen can be taken, and its target is then the goal.
        assertTrue(where, checkedBefore is io.github.alexanderop.eisen.app.elm.CheckIn.Shown)
        assertEquals(where, (checkedBefore as io.github.alexanderop.eisen.app.elm.CheckIn.Shown).offer.target, after.state.foodGoal.kcal)
        assertTrue(where, checked is io.github.alexanderop.eisen.app.elm.CheckIn.Taken)
        reached.checkInsTaken++
    }
    if (msg == Msg.Weight.KeepCheckIn && after.state != step.state) {
        assertEquals(where, step.state.foodGoal, after.state.foodGoal)
        assertTrue(where, checked is io.github.alexanderop.eisen.app.elm.CheckIn.Kept)
        reached.checkInsKept++
    }
    // The card counts as shown only once the Food tab shows it. One seen this week stays seen when the check-in is turned on again.
    if (checked is io.github.alexanderop.eisen.app.elm.CheckIn.Shown && checkedBefore !is io.github.alexanderop.eisen.app.elm.CheckIn.Shown) {
        assertTrue(where, io.github.alexanderop.eisen.app.elm.showsFood(after.model) || step.model.weight.shown == after.model.weight.shown)
        reached.checkInsShown++
    }
    // The weight sheet is of a day that is not to come, at a number in the limits.
    after.model.weight.sheet?.let { sheet ->
        assertTrue(where, isPastOrToday(sheet.day, localDay(now, java.time.ZoneOffset.UTC)))
        val kg = io.github.alexanderop.eisen.feature.food.bodyFrom(sheet.value, after.state.settings.unit)
        assertTrue("$where: ${sheet.value}", kg in io.github.alexanderop.eisen.feature.food.MIN_BODY_KG - 0.05..io.github.alexanderop.eisen.feature.food.MAX_BODY_KG + 0.05)
    }
    // Health Connect follows the weights exactly while sync is on and weight may be written.
    val weightWritten = health.filterIsInstance<HealthJob.Upsert>().flatMap { it.weights } + health.filterIsInstance<HealthJob.SyncPast>().flatMap { it.weights }
    val weightRemoved = health.filterIsInstance<HealthJob.Delete>().flatMap { it.weights }
    if (after.model.health.enabled && step.model.health.weight && after.model.health.weight && msg !is Msg.Health) {
        val before = step.state.weights.associateBy { it.day }
        assertEquals(where, after.state.weights.filter { before[it.day] != it }, weightWritten)
        assertEquals(where, step.state.weights.map { it.day }.filter { day -> after.state.weights.none { it.day == day } }, weightRemoved)
        if (weightWritten.isNotEmpty()) reached.weightSynced++
    } else if (msg !is Msg.Health && (!step.model.health.weight || !step.model.health.enabled)) {
        assertEquals(where, emptyList<Any>(), weightWritten + weightRemoved)
    }
    // A recap lies over the screen it finished on: coming up it leaves the Food screen under it as it was, and Back
    // takes only the recap away, so a food half entered is still there to add.
    if (step.model.finish == null && after.model.finish != null) {
        assertEquals(where, step.model.food.add, after.model.food.add)
        assertEquals(where, step.model.food.sheet, after.model.food.sheet)
        assertEquals(where, step.model.food.plate, after.model.food.plate)
    }
    if (msg == Msg.Nav.Back && step.model.finish != null) {
        assertNull(where, after.model.finish)
        assertEquals(where, step.model.nav, after.model.nav)
        assertEquals(where, step.model.food, after.model.food)
        if (step.model.food.add != null || step.model.food.sheet != null) reached.recapsOverFood++
    }
    // The log of workouts loses a workout only by a delete (or a backup, a Reset). One put back by Undo or Restore
    // does not count as finished.
    if (after.state.history.size < step.state.history.size) assertTrue(where, msg is Msg.History.Delete || msg is Msg.Data)
    if (msg is Msg.History.Edit && after.state.history != step.state.history) reached.historyEdited++
    if (msg is Msg.History.Delete && after.state.history.size < step.state.history.size) reached.historyDeleted++
    if (msg is Msg.History && after.state.history.size > step.state.history.size) reached.historyRestored++
    if (after.state.history.size > step.state.history.size && after.session.active == null && msg !is Msg.History && msg !is Msg.Data) reached.finished++
    // The features meet: food changed while a workout or an interval timer ran.
    if (msg is Msg.Food && after.state.foodLog != step.state.foodLog && (step.session is Session.Running || step.model.timerRun != null)) reached.foodBesideTraining++
    if (after.model != step.model) reached.changed++
    return Walk(after, opened)
}
