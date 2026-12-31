package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.feature.timer.HeartGoal
import io.github.alexanderop.eisen.app.elm.IdeaAction

import io.github.alexanderop.eisen.app.elm.draft
import io.github.alexanderop.eisen.app.elm.restScreen
import io.github.alexanderop.eisen.app.elm.hold
import io.github.alexanderop.eisen.feature.timer.boxing.BOXING_TEMPLATES
import io.github.alexanderop.eisen.feature.timer.boxing.BOXING_MOVES
import io.github.alexanderop.eisen.feature.timer.boxing.BoxingCues
import io.github.alexanderop.eisen.feature.timer.boxing.BoxingRoom
import io.github.alexanderop.eisen.feature.timer.boxing.BoxingRound
import io.github.alexanderop.eisen.feature.timer.boxing.BoxingStance
import io.github.alexanderop.eisen.feature.timer.boxing.BoxingStyle
import io.github.alexanderop.eisen.feature.timer.boxing.BoxingTheme
import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.feature.workout.Adjustment
import io.github.alexanderop.eisen.feature.workout.LiftEdit
import io.github.alexanderop.eisen.feature.workout.withoutLoads
import io.github.alexanderop.eisen.feature.workout.MAX_RIR
import io.github.alexanderop.eisen.feature.workout.Routine
import io.github.alexanderop.eisen.feature.workout.Slot
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.app.elm.WorkoutEvent
import io.github.alexanderop.eisen.app.elm.active
import io.github.alexanderop.eisen.app.elm.AddTarget
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.HealthAvailability
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.PermissionCheck
import io.github.alexanderop.eisen.app.elm.RestScreen
import io.github.alexanderop.eisen.app.elm.RestState
import io.github.alexanderop.eisen.app.elm.Tab
import io.github.alexanderop.eisen.app.elm.exercises
import io.github.alexanderop.eisen.app.elm.exportJson
import io.github.alexanderop.eisen.app.elm.warmupKey
import io.github.alexanderop.eisen.feature.timer.TimerCalls
import io.github.alexanderop.eisen.feature.timer.TimerConfig
import io.github.alexanderop.eisen.feature.timer.TimerMode
import io.github.alexanderop.eisen.app.elm.HistoryView
import io.github.alexanderop.eisen.app.elm.timerRun
import io.github.alexanderop.eisen.feature.timer.wod.SCHEMES
import io.github.alexanderop.eisen.feature.timer.wod.WOD_LIBRARY
import io.github.alexanderop.eisen.feature.timer.wod.WodItem
import io.github.alexanderop.eisen.feature.timer.wod.WodUnit
import io.github.alexanderop.eisen.feature.timer.wod.wod
import io.github.alexanderop.eisen.app.elm.TimerPage
import io.github.alexanderop.eisen.app.elm.WodFilter
import org.junit.Assert.assertTrue
import org.junit.Test
import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.app.state.freshState

/** Goals a lifter sets, and numbers nobody could. */
private val heartGoals = listOf(null, HeartGoal(160, 180, 100), HeartGoal(140), HeartGoal(900, -4, 5_000))

/** A Msg about the current model, or about things that are not there (an index too far, an id that is gone). */
internal fun randomMsg(model: Model, random: java.util.Random): Msg {
    fun <T> pick(items: List<T>): T = items[random.nextInt(items.size)]
    fun index(size: Int): Int = random.nextInt(size + 2) - 1
    val state = model.state
    val routine = pick(state.routines)
    val routineId = if (random.nextInt(8) == 0) "gone" else routine.id
    val exerciseId = pick(exercises(model).map { it.id }.take(12) + listOf("plank", "deadHang") + state.customExercises.map { it.id } + "nope")
    val slotIndex = index(routine.slots.size)
    val slot = routine.slots.getOrNull(slotIndex) ?: Slot(exerciseId, 3, 5)
    val logs = model.session.active?.exercises.orEmpty()
    val exercise = index(logs.size)
    val set = random.nextInt(7) - 1
    val workoutId = state.history.getOrNull(index(state.history.size))?.id ?: "gone"
    val tap = { Msg.Workout(WorkoutEvent.TapSet(exercise, set)) }
    // A tap on a set of a timed exercise, which opens the hold timer when the set is open.
    val timed = logs.indices.filter { logs[it].timed }
    val tapHold = { Msg.Workout(WorkoutEvent.TapSet(if (timed.isEmpty()) exercise else pick(timed), random.nextInt(4))) }
    // The reps wheel corrects a logged set (the rest screen's most of the time), or a set that is not there.
    val logged = logs.indices.filterNot { logs[it].timed }.flatMap { i -> logs[i].sets.indices.filter { logs[i].sets[it] != null }.map { i to it } }
    val corrected = model.restScreen?.let { it.exercise to it.set }?.takeIf { random.nextInt(4) > 0 }
        ?: logged.takeIf { it.isNotEmpty() && random.nextBoolean() }?.let { pick(it) } ?: (exercise to set)
    val correct = { Msg.Workout(WorkoutEvent.CorrectReps(corrected.first, corrected.second, random.nextInt(8) - 1)) }
    // The next open set of the exercise with a target count closest to done, on the workout screen, so exercises
    // get to their last set, which opens the "set done" screen. Random taps rarely get that far.
    val open = logs.indices.filter { i -> !logs[i].timed && logs[i].targetReps != null && null in logs[i].sets }
    val tapNext = {
        when {
            open.isEmpty() -> tap()
            !model.nav.workoutOpen -> Msg.Nav.OpenWorkout
            else -> open.minBy { i -> logs[i].sets.count { it == null } }.let { i -> Msg.Workout(WorkoutEvent.TapSet(i, logs[i].sets.indexOf(null))) }
        }
    }
    // The chips rate the rest screen's set most of the time, with ratings in and out of range.
    val rate = { Msg.Workout(WorkoutEvent.RateSet(corrected.first, corrected.second, (random.nextInt(8) - 2).takeIf { it >= -1 })) }
    // While an interval timer runs, its own Msgs come most of the time: it covers everything else.
    if (model.timer != null && random.nextInt(4) > 0) {
        return pick(
            listOf(
                Msg.Timer.Tick, Msg.Timer.Tick, Msg.Timer.Tick, Msg.Timer.Pause, Msg.Timer.Resume, Msg.Timer.Resume, Msg.Timer.End,
                Msg.Timer.KeepGoing, Msg.Timer.SaveAndEnd, Msg.Timer.Discard, Msg.Timer.Finish, Msg.Timer.Tap, Msg.Timer.Tap,
                Msg.Timer.Untap, Msg.Timer.CorrectRounds(1), Msg.Timer.CorrectRounds(-1),
                Msg.Timer.Done, Msg.Timer.Again, Msg.Nav.Back, Msg.Timer.Release(model.timerRun?.id ?: "gone"),
                Msg.Timer.UndoFinish, Msg.Timer.Tap, Msg.Timer.SkipRest, Msg.Timer.DontCount, Msg.Timer.SkipPhase,
                Msg.Timer.SetSpare(model.state.timerSessions.firstOrNull()?.id ?: "gone", pick(listOf(null) + io.github.alexanderop.eisen.feature.timer.Spare.entries)),
            ),
        )
    }
    // A boxing setup's own Msgs come most of the time while it is open: its round sheet, templates, style and listening.
    val boxing = model.timerSetup?.takeIf { it.config.mode == TimerMode.BOXING }
    if (boxing != null && model.timer == null && random.nextInt(3) > 0) {
        val rounds = boxing.config.rounds
        val ownIds = boxing.config.boxing?.own.orEmpty().map { it.id } + "own-99"
        val at = boxing.sheet?.index ?: index(rounds)
        return pick(
            listOf(
                { Msg.Timer.OpenRound(index(rounds)) },
                { Msg.Timer.CloseRound },
                { Msg.Timer.EditRound(at, BoxingRound(pick(BoxingTheme.entries), random.nextInt(20) - 2, pick(listOf(0, 7, 15, 20, 30, 60)))) },
                { Msg.Timer.EditRound(at, BoxingRound(pick(BoxingTheme.entries), random.nextInt(20) - 2, pick(listOf(0, 7, 15, 20, 30, 60)))) },
                { Msg.Timer.CopyToAll(at) },
                { Msg.Timer.ApplyTemplate(random.nextInt(BOXING_TEMPLATES.size + 1)) },
                { Msg.Timer.UndoTemplate },
                { Msg.Timer.SetStyle(pick(BoxingStyle.entries)) },
                { Msg.Timer.Listen(at) },
                { Msg.Timer.PlayCombo(pick(listOf("six", "jab", "nope"))) },
                { Msg.Timer.MoveRound(index(rounds), index(rounds)) },
                { Msg.Timer.DuplicateRound(index(rounds)) },
                { Msg.Timer.RemoveRound(index(rounds)) },
                { Msg.Timer.ForgetTemplate(boxing.template?.at ?: 0) },
                { Msg.Timer.EditRound(at, (boxing.config.boxing?.rounds?.getOrNull(at) ?: BoxingRound(BoxingTheme.MIX, 6, 0)).copy(pick = listOf(pick(listOf("jab", "jab-cross-hook", "six", "nope"))))) },
                { Msg.Timer.Edit(boxing.config.copy(rounds = random.nextInt(18) - 1, work = random.nextInt(700), rest = random.nextInt(320))) },
                { Msg.Timer.Edit(boxing.config.copy(boxing = null)) },
                { Msg.Timer.SavePreset(pick(listOf("", "Sparring"))) },
                { Msg.Timer.UpdatePreset },
                { Msg.Timer.Start },
                { Msg.Nav.Back },
                // The coach's second round: reminders, the non-stop finish, stance, room and the lifter's own combinations.
                { Msg.Timer.EditRound(at, (boxing.config.boxing?.rounds?.getOrNull(at) ?: BoxingRound(BoxingTheme.MIX, 6, 0)).copy(cues = pick(BoxingCues.entries), burnout = pick(listOf(0, 15, 30, 20)))) },
                { Msg.Timer.SetStance(pick(BoxingStance.entries)) },
                { Msg.Timer.SetRoom(pick(BoxingRoom.entries)) },
                { Msg.Timer.SaveOwn(null, List(random.nextInt(8)) { pick(BOXING_MOVES).id + if (random.nextInt(20) == 0) "x" else "" }, pick(listOf(null, at))) },
                { Msg.Timer.SaveOwn(pick(ownIds), List(1 + random.nextInt(6)) { pick(BOXING_MOVES).id }) },
                { Msg.Timer.DeleteOwn(pick(ownIds)) },
                { Msg.Timer.UndoDeleteOwn },
                { Msg.Timer.ListenMoves(List(random.nextInt(4)) { pick(BOXING_MOVES).id }) },
                { Msg.Timer.PlayCombo(pick(ownIds)) },
                { Msg.Timer.EditRound(at, BoxingRound(pick(listOf(BoxingTheme.OWN, BoxingTheme.BUILD, BoxingTheme.WARMUP)), 6, 0, ownIds.take(random.nextInt(2)))) },
            ),
        )()
    }
    // The builder's own Msgs come most of the time while it is open, as they would from the lifter.
    val draft = model.wods.draft
    val wodIds = WOD_LIBRARY.map { it.id }.take(4) + state.wods.map { it.id } + "gone"
    val ownId = state.wods.getOrNull(index(state.wods.size))?.id ?: "gone"
    if (draft != null && model.timer == null && random.nextInt(3) > 0) {
        val items = draft.wod.items
        val at = index(items.size)
        val item = items.getOrNull(at) ?: WodItem(exerciseId, 5, WodUnit.REPS, 0.0)
        return pick(
            listOf(
                { Msg.Wods.Rename(pick(listOf("", "  ", "Burner", "z".repeat(60)))) },
                { Msg.Wods.SetMode(pick(TimerMode.entries)) },
                { Msg.Wods.SetTimer(TimerConfig(if (random.nextInt(4) > 0) draft.wod.timer.mode else pick(TimerMode.entries), random.nextInt(900) - 10, random.nextInt(60), random.nextInt(70) - 2)) },
                { Msg.Wods.SetRounds(random.nextInt(70) - 2) },
                { Msg.Wods.SetStations(random.nextBoolean()) },
                { Msg.Wods.SetScheme(pick(SCHEMES + listOf(emptyList(), listOf(0, 5, 2000), List(14) { it }))) },
                { Msg.Wods.AddItem(exerciseId) },
                { Msg.Wods.AddItems(listOf(exerciseId, pick(WOD_LIBRARY).items.first().exerciseId, "nope")) },
                { Msg.Wods.UpdateItem(at, item.copy(amount = random.nextInt(12_000) - 5, unit = pick(WodUnit.entries), load = random.nextInt(1200) * 0.5 - 20)) },
                { Msg.Wods.MoveItem(index(items.size), index(items.size)) },
                { Msg.Wods.RemoveItem(at, item.exerciseId) },
                { Msg.Wods.Save },
                { Msg.Wods.Save },
                { Msg.Wods.Leave },
                { Msg.Wods.KeepEditing },
                { Msg.Wods.Discard },
                { Msg.Nav.Back },
                { Msg.Exercises.AddCustom(pick(listOf("Sled Push", "burpee")), pick(Equipment.entries), AddTarget.Wod) },
            ),
        )()
    }
    // While a hold timer is open, its own Msgs come half the time, as they would from the lifter and the clock.
    if (model.hold != null && random.nextBoolean()) return pick(listOf(Msg.Hold.SkipLeadIn, Msg.Hold.Stop, Msg.Hold.Cancel, Msg.Hold.Tick, Msg.Hold.Tick))
    val choices: List<() -> Msg> = listOf(
        { Msg.Workout(WorkoutEvent.Start) }, tap, tap, tap, tap, tap, tap, tapHold, tapHold, tapHold,
        { Msg.Workout(WorkoutEvent.LogReps(exercise, set, random.nextInt(12).takeIf { it > 0 })) },
        { Msg.Workout(WorkoutEvent.LogHold(exercise, set, random.nextInt(100))) },
        correct, correct, correct, correct, correct, correct,
        rate, rate, rate, rate, tapNext, tapNext, tapNext,
        { Msg.Rest.Rated(model.restScreen ?: RestScreen.Shown(0, 0, "nope"), random.nextInt(MAX_RIR + 1)) },
        { Msg.Settings.SetTrackRir(random.nextInt(4) > 0) },
        { Msg.Hold.SkipLeadIn },
        { Msg.Hold.Stop },
        { Msg.Hold.Stop },
        { Msg.Hold.Cancel },
        { Msg.Hold.Tick },
        { Msg.Hold.Tick },
        { Msg.Hold.Tick },
        { Msg.Workout(WorkoutEvent.SetWeight(exercise, random.nextInt(200) * 2.5 - 10)) },
        { Msg.Workout(WorkoutEvent.SetWorkingWeight(exerciseId, random.nextInt(100) * 2.5)) },
        { Msg.Workout(WorkoutEvent.AddExercise(exerciseId)) },
        { Msg.Workout(WorkoutEvent.RemoveExercise(exercise)) },
        { Msg.Workout(WorkoutEvent.Defer(exercise)) },
        { Msg.Workout(WorkoutEvent.Move(exercise, index(logs.size))) },
        { Msg.Workout(WorkoutEvent.Rise(exerciseId)) },
        // Finishing takes two Msgs in a row, so they come more often than the rest.
        { Msg.Workout(WorkoutEvent.RequestFinish) },
        { Msg.Workout(WorkoutEvent.RequestFinish) },
        { Msg.Workout(WorkoutEvent.RequestFinish) },
        { Msg.Workout(WorkoutEvent.RequestDiscard) },
        { Msg.Workout(WorkoutEvent.Confirm) },
        { Msg.Workout(WorkoutEvent.Confirm) },
        { Msg.Workout(WorkoutEvent.Confirm) },
        { Msg.Workout(WorkoutEvent.Confirm) },
        { Msg.Workout(WorkoutEvent.Cancel) },
        { Msg.Workout(WorkoutEvent.Undo) },
        { Msg.Workout(WorkoutEvent.Forget) },
        { Msg.WorkoutScreen.ToggleWarmup(warmupKey(exerciseId, set)) },
        { Msg.WorkoutScreen.CloseRepsEntry },
        // Holding a set: a number picked (the rest screen's set, a logged one or any), or the reps question.
        { Msg.WorkoutScreen.PickReps(corrected.first, corrected.second, random.nextInt(8) - 1) },
        { Msg.WorkoutScreen.PickReps(exercise, set, random.nextInt(8) - 1) },
        { Msg.Workout(WorkoutEvent.EnterReps(exercise, set)) },
        { Msg.WorkoutScreen.Settle(exerciseId, model.settling?.since ?: 0) },
        { Msg.WorkoutScreen.SettleNow },
        { Msg.WorkoutScreen.MoveBy(exerciseId, if (random.nextBoolean()) 1 else -1) },
        { Msg.Nav.SelectTab(pick(Tab.entries)) },
        { Msg.Nav.OpenWorkout },
        { Msg.Nav.CloseWorkout },
        { Msg.Nav.OpenRoutine(routineId) },
        { Msg.Nav.CloseRoutine },
        { Msg.Nav.Back },
        { Msg.Nav.Restore(pick(Tab.entries), random.nextBoolean(), routineId) },
        { Msg.Home.DismissSummary },
        { Msg.Routines.Select(routineId) },
        { Msg.Routines.Add(random.nextBoolean()) },
        { Msg.Routines.Rename(routineId, pick(listOf("", "  ", "Push", "x".repeat(40)))) },
        { Msg.Routines.CommitName(routineId) },
        { Msg.Routines.Move(index(state.routines.size), index(state.routines.size)) },
        { Msg.Routines.Remove(routineId) },
        { Msg.Routines.AddSlot(routineId, exerciseId) },
        { Msg.Routines.UpdateSlot(routineId, slotIndex, slot.copy(sets = 1 + random.nextInt(6))) },
        { Msg.Routines.Adjust(routine, LiftEdit(slot.exerciseId, pick(listOf(Adjustment.FIRST, Adjustment.RANGE)),
            routine.withoutLoads().slots), random.nextBoolean()) },
        { Msg.Routines.UndoAdjustment(routineId, state.nextEdits[routineId] ?: model.undo.liftEdits[routineId]?.edit
            ?: LiftEdit(slot.exerciseId, Adjustment.FIRST, routine.withoutLoads().slots)) },
        { Msg.Routines.MoveSlot(routineId, index(routine.slots.size), index(routine.slots.size)) },
        { Msg.Routines.RemoveSlot(routineId, slot.exerciseId, random.nextBoolean()) },
        { Msg.Routines.InsertSlot(routineId, index(routine.slots.size), Slot(exerciseId, 3, 5)) },
        { Msg.Routines.UndoRemoveSlot },
        { Msg.Exercises.AddCustom(pick(listOf("", "Cable Fly", "bench press", "Curl", "Hang")), pick(Equipment.entries), pick(listOf(null, AddTarget.Routine(routineId), AddTarget.Workout)), random.nextBoolean()) },
        { Msg.Exercises.DeleteCustom(exerciseId) },
        { Msg.History.Edit(workoutId, state.history.firstOrNull { it.id == workoutId }?.exercises.orEmpty().reversed()) },
        { Msg.History.Delete(workoutId) },
        { Msg.History.UndoDelete },
        { model.undo.deletedWorkout?.let { Msg.History.Restore(it.workout, index(state.history.size)) } ?: Msg.History.UndoDelete },
        { Msg.Settings.SetUnit(pick(WeightUnit.entries)) },
        { Msg.Settings.SetBar(random.nextInt(30).toDouble()) },
        { Msg.Settings.SetRestDone(random.nextInt(400)) },
        { Msg.Settings.SetRestMissed(random.nextInt(400)) },
        { Msg.Settings.SetSound(random.nextBoolean()) },
        { Msg.Settings.SetHaptics(random.nextBoolean()) },
        { Msg.Settings.SetRestFullScreen(random.nextBoolean()) },
        { Msg.Settings.SetIncrement(exerciseId, random.nextInt(5) * 1.25) },
        { Msg.Data.Import(exportJson(model)) },
        { Msg.Data.Import("not a backup") },
        { Msg.Data.Restore("content://backup") },
        { Msg.Data.BackupRead(if (random.nextBoolean()) io.github.alexanderop.eisen.app.state.Loaded.NotJson else io.github.alexanderop.eisen.app.state.Loaded.NotEisen, model.restoreId ?: "stale") },
        { Msg.Data.WriteBackup("content://backup") },
        { Msg.Data.BackupWritten(random.nextBoolean()) },
        { Msg.Data.SendBackup },
        { Msg.Data.SendFailed },
        { Msg.Data.Reset },
        { Msg.Rest.Extend },
        { Msg.Rest.Dismiss },
        { Msg.Rest.Shorten },
        { Msg.Rest.Lengthen },
        { Msg.Rest.Minimise },
        { Msg.Rest.Open },
        { Msg.Rest.AlarmTen },
        { Msg.Rest.AlarmOver },
        { Msg.Rest.CueFinished(model.rest ?: RestState(0, 0, "")) },
        { Msg.Rest.Tick },
        { Msg.Rest.NotificationPermission(random.nextBoolean()) },
        { Msg.Health.Toggle },
        { Msg.Health.PermissionChecked(pick(PermissionCheck.entries), random.nextBoolean()) },
        { Msg.Health.PermissionResult(random.nextBoolean()) },
        { Msg.Health.PermissionRequestFailed },
        { Msg.Health.SyncPast },
        { Msg.Health.SyncedPast(if (random.nextBoolean()) null else random.nextInt(5)) },
        { Msg.Health.Revoked },
        { Msg.Health.RowsShown },
        { Msg.Health.Availability(pick(HealthAvailability.entries)) },
        { Msg.App.Foreground(random.nextBoolean()) },
        { Msg.App.Background },
        { Msg.Timer.Open(pick(TimerMode.entries)) },
        { Msg.Timer.Open(pick(TimerMode.entries)) },
        { Msg.Timer.OpenPreset(state.timerPresets.getOrNull(index(state.timerPresets.size))?.id ?: "gone") },
        { Msg.Timer.Edit(TimerConfig(model.timerSetup?.config?.mode ?: pick(TimerMode.entries), random.nextInt(90) - 5, random.nextInt(40), random.nextInt(5))) },
        { Msg.Timer.Edit(TimerConfig(model.timerSetup?.config?.mode ?: pick(TimerMode.entries), 240, 60 + random.nextInt(60), 4, heart = pick(heartGoals))) },
        { Msg.Timer.SetHeartGoal(pick(heartGoals)) },
        { Msg.Timer.CloseSetup },
        { Msg.Timer.SetCalls(TimerCalls(random.nextInt(7) - 1, random.nextBoolean(), random.nextBoolean(), random.nextBoolean(), random.nextBoolean())) },
        { Msg.Timer.PlaySample },
        { Msg.Timer.SavePreset(pick(listOf("", "Finisher", "x".repeat(60)))) },
        { Msg.Timer.UpdatePreset },
        { Msg.Timer.EditName(pick(listOf("", "Burner", "y".repeat(60)))) },
        { Msg.Timer.StartPreset(state.timerPresets.getOrNull(index(state.timerPresets.size))?.id ?: "gone") },
        { Msg.Timer.DeletePreset(state.timerPresets.getOrNull(index(state.timerPresets.size))?.id ?: "gone") },
        { Msg.Timer.UndoDeletePreset },
        { Msg.Timer.Start },
        { Msg.Timer.Start },
        { Msg.Timer.Start },
        { Msg.Timer.DeleteSession(state.timerSessions.getOrNull(index(state.timerSessions.size))?.id ?: "gone") },
        { Msg.Timer.UndoDeleteSession },
        // What a finished timer was: from the history's sheet, for a timer that is there or not.
        { Msg.Timer.Tick },
        { Msg.Nav.ShowHistory(pick(HistoryView.entries)) },
        { Msg.Nav.ShowTimerPage(pick(TimerPage.entries)) },
        { Msg.Wods.Ideas(pick(listOf(IdeaAction.Open, IdeaAction.Generate, IdeaAction.Back, IdeaAction.Previous, IdeaAction.Start, IdeaAction.Swap(random.nextInt(-1, 9))))) },
        { Msg.Wods.Filter(pick(WodFilter.entries)) },
        {
            pick(
                listOf(
                    Msg.Wods.Search(pick(listOf("", " ", "pu", "fran", "x".repeat(80), model.wods.query))),
                    Msg.Wods.CloseSuggestions,
                    Msg.Wods.SearchMovement(pick(listOf("Pull-ups", "Thruster"))),
                    Msg.Wods.ClearSearch,
                ),
            )
        },
        { Msg.Wods.Open(pick(wodIds)) },
        { Msg.Wods.Close },
        { Msg.Wods.Start(pick(wodIds)) },
        { Msg.Wods.Start(pick(wodIds)) },
        { Msg.Wods.Start(pick(wodIds)) },
        { Msg.Wods.New },
        { Msg.Wods.New },
        { Msg.Wods.Edit(ownId) },
        { Msg.Wods.Copy(pick(wodIds)) },
        { Msg.Wods.Delete(ownId) },
        { Msg.Wods.UndoDelete },
        { Msg.Wods.ContinueDraft },
        { Msg.Wods.DiscardDraft },
        { Msg.App.LaunchWorkout(if (random.nextBoolean()) null else routineId, random.nextInt(4) == 0, random.nextInt(4) == 0) },
    )
    return pick(choices)()
}

/** Both workouts start with a hold and a max hold, so the hold timer comes up often. */
internal val withHolds: AppState = freshState(WeightUnit.KG).let { fresh ->
    fresh.copy(routines = fresh.routines.map { it.copy(slots = listOf(Slot("plank", 3, 30), Slot("deadHang", 2, null)) + it.slots) })
}

/** Two sets an exercise at most, so exercises reach their last set, and the "set done" screen, more often. */
private val twoSets: AppState = withHolds.copy(routines = withHolds.routines.map { routine -> routine.copy(slots = routine.slots.map { it.copy(sets = minOf(it.sets, 2)) }) })

/**
 * Workouts and their timers on a walk of their own: sets, holds, rests, ratings, interval timers, WODs and boxing,
 * all from [randomMsg]. No food, weight or "What was it?" Msg comes in between, so a change there moves none of these
 * counts; UpdateTest's walk mixes them with the rest of the app.
 */
class WorkoutWalkTest {
    @Test fun `workouts and their timers reach every flow on a walk of their own`() {
        val reached = Reached()
        for (seed in 1L..WORKOUT_SEEDS) {
            val random = java.util.Random(seed)
            val walker = Walker(if (seed % 2 == 0L) twoSets else withHolds, reached)
            var now = STARTED_AT
            var main: Sent? = null
            repeat(WORKOUT_TURNS) { turn ->
                // Now and then the same Msg again right after it, as a bouncing thumb or a double tap sends it.
                val again = main != null && random.nextInt(5) == 0
                now += if (again) 30L + random.nextInt(700) else random.nextInt(120_000).toLong()
                val sent = Sent(if (again) main!!.msg else randomMsg(walker.model, random), now, "r$seed-$turn")
                main = sent
                walker.go(sent)
            }
        }
        with(reached) {
            assertTrue("only $finished workouts finished", finished >= 10)
            assertTrue("only $held holds were logged by the timer", held >= 5)
            assertTrue("only $screens rest screens opened", screens >= 20)
            assertTrue("only $corrected sets were corrected", corrected >= 5)
            assertTrue("only $picked open sets were logged by a picked number", picked >= 5)
            assertTrue("only $rated sets were rated", rated >= 20)
            assertTrue("only $prefilled sets came with the rating of the set before", prefilled >= 20)
            assertTrue("only $doneScreens set done screens opened", doneScreens >= 5)
            assertTrue("only $questions reps questions were asked", questions >= 5)
            assertTrue("only $bounced taps came within the guard after the tap that logged their set", bounced >= 20)
            assertTrue("only $timed timers started", timed >= 30)
            assertTrue("only $filed timers were filed", filed >= 15)
            assertTrue("only $ranOut timers ran out by themselves", ranOut >= 3)
            assertTrue("only $drafted builders opened", drafted >= 50)
            assertTrue("only $wodsSaved WODs were saved", wodsSaved >= 20)
            assertTrue("only $wodRuns WODs started", wodRuns >= 20)
            assertTrue("only $wodsFiled runs of WODs were filed", wodsFiled >= 5)
            assertTrue("only $undone finished runs were undone", undone >= 3)
            assertTrue("only $guarded taps on a result were too early", guarded >= 1)
            assertTrue("only $boxingRuns boxing runs started", boxingRuns >= 5)
            assertTrue("only $boxingEdits boxing plans were edited", boxingEdits >= 50)
            assertTrue("only $ownSaved own combinations were saved", ownSaved >= 20)
        }
    }
}

private const val WORKOUT_SEEDS = 480L
private const val WORKOUT_TURNS = 300
