package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.draft
import io.github.alexanderop.eisen.app.elm.restScreen
import io.github.alexanderop.eisen.app.elm.repsQuestion
import io.github.alexanderop.eisen.app.elm.hold
import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.feature.workout.ExerciseProgress
import io.github.alexanderop.eisen.app.elm.Feel
import io.github.alexanderop.eisen.feature.workout.Routine
import io.github.alexanderop.eisen.app.elm.Session
import io.github.alexanderop.eisen.feature.workout.Slot
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.app.elm.WorkoutEvent
import io.github.alexanderop.eisen.app.elm.active
import io.github.alexanderop.eisen.app.elm.AddTarget
import io.github.alexanderop.eisen.app.elm.BACKUP_RESTORED
import io.github.alexanderop.eisen.app.elm.Cmd
import io.github.alexanderop.eisen.app.elm.Cue
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.DeletedWorkout
import io.github.alexanderop.eisen.app.elm.Flags
import io.github.alexanderop.eisen.app.elm.HISTORY_SNACKBAR
import io.github.alexanderop.eisen.app.elm.HealthAvailability
import io.github.alexanderop.eisen.app.elm.HealthJob
import io.github.alexanderop.eisen.app.elm.HealthModel
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.BACKUP_TOO_NEW
import io.github.alexanderop.eisen.app.elm.NOT_A_BACKUP
import io.github.alexanderop.eisen.app.elm.Navigation
import io.github.alexanderop.eisen.app.elm.Notifications
import io.github.alexanderop.eisen.app.elm.PermissionCheck
import io.github.alexanderop.eisen.app.elm.REST_OVER_VIBRATION
import io.github.alexanderop.eisen.app.elm.RemovedSlot
import io.github.alexanderop.eisen.app.elm.RepsQuestion
import io.github.alexanderop.eisen.app.elm.RestScreen
import io.github.alexanderop.eisen.app.elm.RestState
import io.github.alexanderop.eisen.app.elm.SLOT_SNACKBAR
import io.github.alexanderop.eisen.app.elm.Sub
import io.github.alexanderop.eisen.app.elm.Tab
import io.github.alexanderop.eisen.app.elm.UiEvent
import io.github.alexanderop.eisen.app.elm.backupFileName
import io.github.alexanderop.eisen.app.elm.exerciseNamed
import io.github.alexanderop.eisen.app.elm.exercises
import io.github.alexanderop.eisen.app.elm.handlesBack
import io.github.alexanderop.eisen.app.elm.init
import io.github.alexanderop.eisen.app.elm.refreshHomeSurfaces
import io.github.alexanderop.eisen.app.elm.restOver
import io.github.alexanderop.eisen.app.elm.SETTLE_MS
import io.github.alexanderop.eisen.app.elm.Settling
import io.github.alexanderop.eisen.app.elm.showsWorkout
import io.github.alexanderop.eisen.app.elm.subscriptions
import io.github.alexanderop.eisen.app.elm.warmupKey
import io.github.alexanderop.eisen.app.state.encodeState
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.app.elm.order
import io.github.alexanderop.eisen.feature.timer.TimerConfig
import io.github.alexanderop.eisen.feature.timer.TimerMode
import io.github.alexanderop.eisen.feature.food.Food
import io.github.alexanderop.eisen.app.elm.TimerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import io.github.alexanderop.eisen.feature.timer.wod.WOD_LIBRARY
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import io.github.alexanderop.eisen.core.Accent
import io.github.alexanderop.eisen.core.FoodPictures
import io.github.alexanderop.eisen.app.elm.restCountdown
import io.github.alexanderop.eisen.app.elm.WodDraft
import io.github.alexanderop.eisen.app.elm.pending
import org.junit.Test

/**
 * Every Msg group besides the workout machine (see [WorkoutMachineTest]), through `update` alone:
 * for a Msg, the new Model and the Cmds it asks for.
 */
class UpdateTest {

    private fun routine(step: Step, id: String): Routine = step.state.routines.first { it.id == id }

    private val stopRest = listOf(Cmd.SaveRest(null), Cmd.CancelRestAlarms, Cmd.HideRestCountdown, Cmd.HideRestOver)

    private fun Step.snackbars(): List<UiEvent.Snackbar> = uiEvents.filterIsInstance<UiEvent.Snackbar>()

    // Routines

    @Test fun `Add names the new workout after the first free number and opens it`() {
        val added = stepOf().send(Msg.Routines.Add(), id = "r3")
        assertEquals(Routine("r3", "Workout 3", emptyList()), added.state.routines.last())
        assertEquals("r3", added.model.nav.routine)
        assertTrue(Cmd.Save(added.state) in added.cmds)

        val taken = stepOf().send(Msg.Routines.Rename("A", "Workout 3")).send(Msg.Routines.Add(openEditor = false), id = "r4")
        assertEquals("Workout 4", taken.state.routines.last().name)
        assertNull(taken.model.nav.routine)
    }

    @Test fun `Rename cuts the name and leaving a blank name gives it one`() {
        val long = stepOf().send(Msg.Routines.Rename("A", "x".repeat(40)))
        assertEquals(30, routine(long, "A").name.length)
        val blank = stepOf().send(Msg.Routines.Rename("A", "  "))
        assertEquals("  ", routine(blank, "A").name)
        assertEquals("Workout", routine(blank.send(Msg.Routines.CommitName("A")), "A").name)
        assertIgnored(stepOf(), Msg.Routines.CommitName("A"))
    }

    @Test fun `the last routine stays`() {
        val one = stepOf().send(Msg.Routines.Remove("B"))
        assertEquals(listOf("A"), one.state.routines.map { it.id })
        assertIgnored(one, Msg.Routines.Remove("A"))
        assertIgnored(stepOf(), Msg.Routines.Remove("nope"))
    }

    @Test fun `removing the routine offered next offers the first one and closes its editor`() {
        val open = stepOf().send(Msg.Routines.Select("B")).send(Msg.Nav.OpenRoutine("B"))
        val removed = open.send(Msg.Routines.Remove("B"))
        assertEquals("A", removed.state.nextRoutineId)
        assertNull(removed.model.nav.routine)
    }

    @Test fun `the next routine cannot change while a workout runs`() {
        assertEquals("B", stepOf().send(Msg.Routines.Select("B")).state.nextRoutineId)
        assertIgnored(started(), Msg.Routines.Select("B"))
    }

    @Test fun `a routine that is gone is not chosen as the next one`() {
        assertIgnored(stepOf(), Msg.Routines.Select("gone"))
    }

    @Test fun `AddSlot adds an exercise once with its default sets and a working weight`() {
        val added = stepOf().send(Msg.Routines.AddSlot("A", "dumbbellRow"))
        assertEquals(Slot("dumbbellRow", 3, 10), routine(added, "A").slots.last())
        assertTrue("dumbbellRow" in added.state.progress)
        assertIgnored(added, Msg.Routines.AddSlot("A", "dumbbellRow"))
        assertIgnored(stepOf(), Msg.Routines.AddSlot("A", "nope"))
        // Not even a working weight for an exercise added to a routine that is gone.
        assertIgnored(stepOf(), Msg.Routines.AddSlot("gone", "dumbbellRow"))
    }

    @Test fun `UpdateSlot changes sets and reps and ignores an index that is gone`() {
        val updated = stepOf().send(Msg.Routines.UpdateSlot("A", 0, Slot("hackSquat", 3, 8)))
        assertEquals(Slot("hackSquat", 3, 8), routine(updated, "A").slots[0])
        assertIgnored(stepOf(), Msg.Routines.UpdateSlot("A", 9, Slot("hackSquat", 3, 8)))
    }

    @Test fun `UpdateSlot from a card whose index went stale does not overwrite its neighbour`() {
        // Bench was at 1; after it moved down, index 1 holds Row. The old card's update is dropped.
        val moved = stepOf().send(Msg.Routines.MoveSlot("A", 1, 2))
        assertIgnored(moved, Msg.Routines.UpdateSlot("A", 1, Slot("bench", 3, 8)))
    }

    @Test fun `InsertSlot brings nothing back into a routine or for an exercise that is gone`() {
        assertIgnored(stepOf(), Msg.Routines.InsertSlot("gone", 0, Slot("dumbbellRow", 3, 10)))
        assertIgnored(stepOf(), Msg.Routines.InsertSlot("A", 0, Slot("custom-gone", 3, 10)))
    }

    @Test fun `removing a slot offers Undo and Undo puts it back once`() {
        val before = routine(stepOf(), "A").slots
        val removed = stepOf().send(Msg.Routines.RemoveSlot("A", "bench"))
        assertEquals(listOf("hackSquat", "row", "dips"), routine(removed, "A").slots.map { it.exerciseId })
        assertEquals(RemovedSlot("A", 1, before[1]), removed.model.undo.removedSlot)
        assertEquals(
            UiEvent.Snackbar("Removed Bench Press", actionLabel = "Undo", onAction = Msg.Routines.UndoRemoveSlot, tag = SLOT_SNACKBAR),
            removed.snackbars().single(),
        )
        val undone = removed.send(Msg.Routines.UndoRemoveSlot)
        assertEquals(before, routine(undone, "A").slots)
        assertNull(undone.model.undo.removedSlot)
        assertIgnored(undone, Msg.Routines.UndoRemoveSlot)
    }

    @Test fun `removing a slot without Undo or one that is gone`() {
        val quiet = stepOf().send(Msg.Routines.RemoveSlot("A", "bench", offerUndo = false))
        assertTrue(quiet.snackbars().isEmpty())
        assertNull(quiet.model.undo.removedSlot)
        assertIgnored(quiet, Msg.Routines.RemoveSlot("A", "bench"))
    }

    @Test fun `removing a slot is felt, unless haptics are off`() {
        assertEquals(listOf(Feel.TAP), stepOf().send(Msg.Routines.RemoveSlot("A", "bench")).feels)
        assertEquals(listOf(Feel.TAP), stepOf().send(Msg.Routines.RemoveSlot("A", "bench", offerUndo = false)).feels)
        val fresh = stepOf().state
        val off = stepOf(fresh.copy(settings = fresh.settings.copy(haptics = false)))
        assertTrue(off.send(Msg.Routines.RemoveSlot("A", "bench")).feels.isEmpty())
    }

    // Custom exercises

    @Test fun `AddCustom trims the name, finds a taken one and ignores an empty one`() {
        val created = stepOf().send(Msg.Exercises.AddCustom("  Cable Fly  ", Equipment.WEIGHT), id = "1")
        val fly = created.state.customExercises.single()
        assertEquals("custom-1", fly.id)
        assertEquals("Cable Fly", fly.name)
        assertEquals(fly, exerciseNamed(created.model, "cable fly"))

        assertIgnored(created, Msg.Exercises.AddCustom("CABLE FLY", Equipment.BARBELL))
        assertIgnored(stepOf(), Msg.Exercises.AddCustom("Bench Press", Equipment.BARBELL))
        assertIgnored(stepOf(), Msg.Exercises.AddCustom("   ", Equipment.BARBELL))
        assertEquals(40, stepOf().send(Msg.Exercises.AddCustom("y".repeat(50), Equipment.WEIGHT)).state.customExercises.single().name.length)
    }

    @Test fun `AddCustom adds the exercise where the picker was opened`() {
        val toRoutine = stepOf().send(Msg.Exercises.AddCustom("Cable Fly", Equipment.WEIGHT, AddTarget.Routine("B")), id = "1")
        assertEquals("custom-1", routine(toRoutine, "B").slots.last().exerciseId)

        val toWorkout = started().send(Msg.Exercises.AddCustom("Cable Fly", Equipment.WEIGHT, AddTarget.Workout), id = "1")
        assertEquals("custom-1", toWorkout.workout.exercises.last().id)
        assertEquals(toWorkout.workout, toWorkout.state.active)
    }

    @Test fun `DeleteCustom removes it from every routine and its weight, finished workouts keep it`() {
        val created = stepOf().send(Msg.Exercises.AddCustom("Cable Fly", Equipment.WEIGHT, AddTarget.Routine("A")), id = "1")
        assertTrue("custom-1" in created.state.progress)
        val deleted = created.send(Msg.Exercises.DeleteCustom("custom-1"))
        assertTrue(deleted.state.customExercises.isEmpty())
        assertTrue(routine(deleted, "A").slots.none { it.exerciseId == "custom-1" })
        assertFalse("custom-1" in deleted.state.progress)
    }

    @Test fun `DeleteCustom of a built-in exercise changes nothing`() {
        assertIgnored(stepOf(), Msg.Exercises.DeleteCustom("bench"))
    }

    // History

    private fun withHistory(): Step = started().send(WorkoutEvent.TapSet(0, 0)).send(WorkoutEvent.RequestFinish).send(WorkoutEvent.Confirm)

    @Test fun `Edit corrects a finished workout and keeps the working weights`() {
        val done = withHistory()
        val workout = done.state.history[0]
        val fixed = workout.exercises.map { it.copy(sets = it.sets.map { 5 }) }
        val edited = done.send(Msg.History.Edit(workout.id, fixed))
        assertEquals(fixed, edited.state.history[0].exercises)
        assertEquals(done.state.progress, edited.state.progress)
    }

    @Test fun `a swiped delete offers Undo, which puts the workout back where it was`() {
        val done = withHistory()
        val workout = done.state.history[0]
        val deleted = done.send(Msg.History.Delete(workout.id))
        assertTrue(deleted.state.history.isEmpty())
        assertEquals(DeletedWorkout(workout, 0), deleted.model.undo.deletedWorkout)
        assertEquals(
            UiEvent.Snackbar("Workout deleted", actionLabel = "Undo", onAction = Msg.History.UndoDelete, millis = 8_000L, tag = HISTORY_SNACKBAR),
            deleted.snackbars().single(),
        )
        val undone = deleted.send(Msg.History.UndoDelete)
        assertEquals(done.state.history, undone.state.history)
        assertIgnored(undone, Msg.History.UndoDelete)
        assertIgnored(undone, Msg.History.Restore(workout, 0))
    }

    @Test fun `all deletes offer recovery and ignore missing records`() {
        val done = withHistory()
        val deleted = done.send(Msg.History.Delete(done.state.history[0].id))
        assertTrue(deleted.state.history.isEmpty())
        assertEquals(Msg.History.UndoDelete, deleted.snackbars().single().onAction)
        assertIgnored(deleted, Msg.History.Delete("nope"))
    }

    @Test fun `Health Connect follows the history only while sync is on`() {
        val off = withHistory()
        assertTrue(off.cmds.none { it is Cmd.Health })

        val on = started().let { it.copy(model = it.model.copy(health = HealthModel(enabled = true))) }
            .send(WorkoutEvent.TapSet(0, 0)).send(WorkoutEvent.RequestFinish).send(WorkoutEvent.Confirm)
        val finished = on.state.history[0]
        assertTrue(Cmd.Health(HealthJob.Upsert(listOf(finished))) in on.cmds)

        val edited = on.send(Msg.History.Edit(finished.id, emptyList()))
        assertTrue(Cmd.Health(HealthJob.Upsert(listOf(edited.state.history[0]))) in edited.cmds)
        val deleted = edited.send(Msg.History.Delete(finished.id))
        assertTrue(Cmd.Health(HealthJob.Delete(listOf(finished.id))) in deleted.cmds)
        // A tapped set does not touch the history, so Health Connect is left alone.
        assertTrue(started().let { it.copy(model = it.model.copy(health = HealthModel(enabled = true))) }
            .send(WorkoutEvent.TapSet(0, 0)).cmds.none { it is Cmd.Health })
    }

    // Settings

    @Test fun `switching the unit converts the working weights and the bar`() {
        val dips = freshState(WeightUnit.KG).let { it.copy(progress = it.progress + ("dips" to ExerciseProgress(10.0, 0, 0.0))) }
        val lb = stepOf(dips).send(Msg.Settings.SetUnit(WeightUnit.LB))
        assertEquals(WeightUnit.LB, lb.state.settings.unit)
        assertEquals(45.0, lb.state.settings.bar, 0.0)
        assertEquals(175.0, lb.state.progress.getValue("hackSquat").weight, 0.0)
        assertEquals(22.5, lb.state.progress.getValue("dips").weight, 0.0)
        assertIgnored(lb, Msg.Settings.SetUnit(WeightUnit.LB))
    }

    @Test fun `an added weight of 0 stays 0 when the unit changes`() {
        val none = freshState(WeightUnit.KG).let { it.copy(progress = it.progress + ("dips" to ExerciseProgress(0.0, 0, 0.0))) }
        assertEquals(0.0, stepOf(none).send(Msg.Settings.SetUnit(WeightUnit.LB)).state.progress.getValue("dips").weight, 0.0)
    }

    @Test fun `the unit is locked during a workout and while a discard can be undone`() {
        assertIgnored(started(), Msg.Settings.SetUnit(WeightUnit.LB))
        val discarded = started().send(WorkoutEvent.RequestDiscard)
        assertIgnored(discarded, Msg.Settings.SetUnit(WeightUnit.LB))
        val forgotten = discarded.send(WorkoutEvent.Forget)
        assertEquals(WeightUnit.LB, forgotten.send(Msg.Settings.SetUnit(WeightUnit.LB)).state.settings.unit)
    }

    @Test fun `switching the sound on plays the cue once, off plays nothing`() {
        val off = stepOf().send(Msg.Settings.SetSound(false))
        assertFalse(off.state.settings.sound)
        assertTrue(off.cmds.none { it is Cmd.PlayCue })
        val on = off.send(Msg.Settings.SetSound(true))
        assertTrue(on.state.settings.sound)
        assertTrue(Cmd.PlayCue(Cue.REST_OVER) in on.cmds)
    }

    @Test fun `bar, rest times, haptics and increments`() {
        val edited = stepOf()
            .send(Msg.Settings.SetBar(15.0))
            .send(Msg.Settings.SetRestDone(120))
            .send(Msg.Settings.SetRestMissed(240))
            .send(Msg.Settings.SetHaptics(false))
            .send(Msg.Settings.SetIncrement("bench", 1.25))
        val settings = edited.state.settings
        assertEquals(listOf(15.0, 120.0, 240.0), listOf(settings.bar, settings.restDone.toDouble(), settings.restMissed.toDouble()))
        assertFalse(settings.haptics)
        assertEquals(1.25, edited.state.progress.getValue("bench").increment, 0.0)
        // Haptics off: a tapped set asks for no vibration.
        assertTrue(Step(edited.model).send(WorkoutEvent.Start).send(WorkoutEvent.TapSet(0, 0)).feels.isEmpty())
    }

    // Backups

    @Test fun `a valid backup replaces everything and stops the rest`() {
        val backup = freshState(WeightUnit.LB).copy(nextRoutineId = "B")
        val resting = started().send(WorkoutEvent.TapSet(0, 0))
        assertNotNull(resting.model.rest)
        val imported = resting.send(Msg.Data.Import(encodeState(backup)))
        assertEquals(backup, imported.state)
        assertEquals(Session.Idle, imported.session)
        assertNull(imported.model.rest)
        assertEquals(BACKUP_RESTORED, imported.model.dataNotice)
        assertTrue(imported.cmds.containsAll(stopRest + Cmd.Save(backup)))
    }

    @Test fun `a backup with a workout running brings it back running`() {
        val running = started().send(WorkoutEvent.TapSet(0, 0)).state
        val imported = stepOf().send(Msg.Data.Import(encodeState(running)))
        assertEquals(running.active, (imported.session as Session.Running).workout)
    }

    @Test fun `text that is no backup changes no data and says so`() {
        val before = stepOf()
        val refused = before.send(Msg.Data.Import("{\"not\":\"eisen\"}"))
        assertSame(before.state, refused.state)
        assertEquals(NOT_A_BACKUP, refused.model.dataNotice)
        assertTrue(refused.cmds.isEmpty())
        assertEquals(NOT_A_BACKUP, before.send(Msg.Data.Restore("content://bad")).send(Msg.Data.BackupRead(io.github.alexanderop.eisen.app.state.Loaded.NotJson, "w2")).model.dataNotice)
    }

    @Test fun `a backup that is too new or damaged changes no data and says which`() {
        val before = stepOf()
        val newer = before.send(Msg.Data.Import("{\"version\":99}"))
        assertSame(before.state, newer.state)
        assertEquals(BACKUP_TOO_NEW, newer.model.dataNotice)
        val damaged = before.send(Msg.Data.Import(encodeState(before.state).replaceFirst("\"restDone\":", "\"restGone\":")))
        assertSame(before.state, damaged.state)
        assertTrue(damaged.model.dataNotice, damaged.model.dataNotice!!.startsWith("That backup is damaged: ") && "restDone" in damaged.model.dataNotice!!)
        assertTrue(damaged.cmds.isEmpty())
    }

    @Test fun `backup files are read, written and shared through Cmds`() {
        val step = stepOf()
        assertEquals(listOf(Cmd.ReadBackup("content://a", "w2")), step.send(Msg.Data.Restore("content://a")).cmds)
        assertEquals(BACKUP_RESTORED, step.send(Msg.Data.Restore("content://a")).send(Msg.Data.BackupRead(io.github.alexanderop.eisen.app.state.Loaded.Ok(freshState()), "w2")).send(Msg.Data.ConfirmRestore("w2")).model.dataNotice)
        assertEquals(listOf(Cmd.WriteBackup("content://b", step.state)), step.send(Msg.Data.WriteBackup("content://b")).cmds)
        assertEquals("Backup saved.", step.send(Msg.Data.BackupWritten(true)).model.dataNotice)
        assertEquals("Could not save the backup.", step.send(Msg.Data.BackupWritten(false)).model.dataNotice)
        val shared = step.send(Msg.Data.SendBackup, now = 0)
        assertEquals(listOf(UiEvent.ShareBackup("eisen-backup-1970-01-01.json", step.state)), shared.uiEvents)
        assertEquals("eisen-backup-1970-01-01.json", backupFileName(0))
        assertEquals("Could not create the backup.", step.send(Msg.Data.SendFailed).model.dataNotice)
    }

    @Test fun `Reset erases everything but the unit`() {
        val lb = stepOf(freshState(WeightUnit.LB)).send(Msg.Routines.Add(), id = "r3")
        val resting = lb.send(WorkoutEvent.Start).send(WorkoutEvent.TapSet(0, 0))
        val reset = resting.send(Msg.Data.Reset)
        assertEquals(freshState(WeightUnit.LB), reset.state)
        assertEquals(Session.Idle, reset.session)
        assertNull(reset.model.rest)
        assertFalse(reset.model.nav.workoutOpen)
        assertNull(reset.model.nav.routine)
        assertEquals("All data erased.", reset.model.dataNotice)
        assertTrue(reset.cmds.containsAll(stopRest))
    }

    // Navigation

    @Test fun `back closes the workout, then the routine editor, then goes home`() {
        val running = started()
        assertTrue(showsWorkout(running.model))
        assertTrue(handlesBack(running.model))
        val closed = running.send(Msg.Nav.Back)
        assertFalse(showsWorkout(closed.model))
        assertNotNull(closed.state.active)

        val editing = stepOf().send(Msg.Nav.SelectTab(Tab.WORKOUTS)).send(Msg.Nav.OpenRoutine("B"))
        val list = editing.send(Msg.Nav.Back)
        assertEquals(Navigation(tab = Tab.WORKOUTS), list.model.nav)
        val home = list.send(Msg.Nav.Back)
        assertEquals(Tab.HOME, home.model.nav.tab)
        assertFalse(handlesBack(home.model))
        assertIgnored(home, Msg.Nav.Back)
    }

    @Test fun `the workout only shows while there is one`() {
        val open = stepOf().send(Msg.Nav.OpenWorkout)
        assertTrue(open.model.nav.workoutOpen)
        assertFalse(showsWorkout(open.model))
        assertIgnored(stepOf(), Msg.Nav.OpenRoutine("nope"))
    }

    @Test fun `saved navigation comes back, without a routine that is gone`() {
        val restored = stepOf().send(Msg.Nav.Restore(Tab.WORKOUTS, workoutOpen = false, routine = "gone"))
        assertEquals(Navigation(tab = Tab.WORKOUTS), restored.model.nav)
        assertEquals("B", stepOf().send(Msg.Nav.Restore(Tab.WORKOUTS, false, "B")).model.nav.routine)
    }

    @Test fun `a change of screen reads the clock, so Home and Progress date themselves with today`() {
        val progress = stepOf().send(Msg.Nav.SelectTab(Tab.HISTORY), now = 5_000)
        assertEquals(Tab.HISTORY, progress.model.nav.tab)
        assertEquals(5_000, progress.model.now)
        assertTrue(progress.cmds.isEmpty())
        // Selecting the tab that shows reads it too.
        assertEquals(6_000, progress.send(Msg.Nav.SelectTab(Tab.HISTORY), now = 6_000).model.now)
        val home = progress.send(Msg.Nav.Back, now = 9_000)
        assertEquals(Tab.HOME, home.model.nav.tab)
        assertEquals(9_000, home.model.now)
        // A move that changes nothing still hands back the same model.
        assertIgnored(home, Msg.Nav.Back)
        assertIgnored(home, Msg.Nav.CloseWorkout)
    }

    @Test fun `the discard question reads the clock when it is asked, for its minutes`() {
        val logged = started().send(WorkoutEvent.TapSet(0, 0))
        val asking = logged.send(WorkoutEvent.RequestDiscard, now = LATER + 17 * 60_000)
        assertTrue(asking.session is Session.ConfirmingDiscard)
        assertEquals(LATER + 17 * 60_000, asking.model.now)
        // The home screen after a finish dates itself with the end of the workout.
        val home = logged.send(WorkoutEvent.RequestFinish).send(WorkoutEvent.Confirm, now = LATER + 40 * 60_000)
        assertEquals(Session.Idle, home.session)
        assertEquals(LATER + 40 * 60_000, home.model.now)
    }

    @Test fun `a state file that cannot be read starts fresh, with the clock of the start`() {
        val (model, cmds) = init(Flags(null, savedRest = null, healthEnabled = false, notifications = Notifications(true, true), now = 7_000))
        assertEquals(freshState(), model.state)
        assertEquals(Session.Idle, model.session)
        assertEquals(7_000, model.now)
        assertEquals(listOf(refreshHomeSurfaces(freshState())), cmds)
    }

    @Test fun `the summary is dismissed, warmups ticked and the reps entry closed`() {
        val saved = started().send(WorkoutEvent.TapSet(0, 0)).send(WorkoutEvent.RequestFinish).send(WorkoutEvent.Confirm)
        assertNotNull(saved.model.lastChanges)
        assertNull(saved.send(Msg.Home.DismissSummary).model.lastChanges)

        val key = warmupKey("hackSquat", 0)
        val ticked = started().send(Msg.WorkoutScreen.ToggleWarmup(key))
        assertEquals(setOf("hackSquat:0"), ticked.model.warmupDone)
        assertTrue(ticked.send(Msg.WorkoutScreen.ToggleWarmup(key)).model.warmupDone.isEmpty())
        // A new workout starts with nothing ticked.
        assertTrue(ticked.send(WorkoutEvent.RequestDiscard).send(WorkoutEvent.Start).model.warmupDone.isEmpty())

        val asked = started().send(WorkoutEvent.TapSet(3, 0))
        assertEquals(RepsQuestion(3, 0, "dips", 8), asked.model.repsQuestion)
        assertNull(asked.send(Msg.WorkoutScreen.CloseRepsEntry).model.repsQuestion)
    }

    // The exercise tapped last (Workout A: hackSquat, bench, row, dips)

    private fun Step.order(): List<String> = order(run, model.settling?.id).map { it.log.id }

    @Test fun `the exercise tapped last holds its place, then rises once its wait is over`() {
        val tapped = started().send(WorkoutEvent.TapSet(2, 0))
        assertEquals(Settling("row", LATER), tapped.model.settling)
        assertTrue(Cmd.After(SETTLE_MS, Msg.WorkoutScreen.Settle("row", LATER)) in tapped.cmds)
        assertEquals(listOf("hackSquat", "bench", "row", "dips"), tapped.order())
        // Another tap starts the wait again: the first timer changes nothing.
        val again = tapped.send(WorkoutEvent.TapSet(2, 1), now = LATER + 1_000)
        assertEquals(Settling("row", LATER + 1_000), again.model.settling)
        assertIgnored(again, Msg.WorkoutScreen.Settle("row", LATER))
        val risen = again.send(Msg.WorkoutScreen.Settle("row", LATER + 1_000))
        assertNull(risen.model.settling)
        assertEquals(listOf("row", "hackSquat", "bench", "dips"), risen.order())
    }

    @Test fun `a finished exercise stays open while it settles, then sinks`() {
        val done = (0 until 5).fold(started()) { at, set -> at.send(WorkoutEvent.TapSet(0, set)) }
        assertEquals("hackSquat", done.order().first())
        val settled = done.send(Msg.WorkoutScreen.Settle("hackSquat", LATER))
        assertEquals(listOf("bench", "row", "dips", "hackSquat"), settled.order())
    }

    @Test fun `a tap on another exercise lets the one before take its place at once`() {
        val second = started().send(WorkoutEvent.TapSet(2, 0)).send(WorkoutEvent.TapSet(1, 0))
        assertEquals("bench", second.model.settling?.id)
        assertEquals(listOf("row"), second.run.ranking)
    }

    @Test fun `the first number picked on a set ends the hint for good, and logs like LogReps`() {
        val running = started()
        assertFalse(running.state.pickedReps)
        val picked = running.send(Msg.WorkoutScreen.PickReps(0, 0, 4))
        assertEquals(running.send(WorkoutEvent.LogReps(0, 0, 4)).workout, picked.workout)
        assertTrue(picked.state.pickedReps)
        assertEquals(1, picked.cmds.filterIsInstance<Cmd.Save>().size)
        assertEquals(Settling("hackSquat", LATER), picked.model.settling)
        // It stays after the workout, and a picker with nothing running changes nothing.
        val finished = picked.send(WorkoutEvent.RequestFinish).send(WorkoutEvent.Confirm)
        assertTrue(finished.state.pickedReps)
        assertIgnored(finished, Msg.WorkoutScreen.PickReps(0, 0, 4))
        assertIgnored(stepOf(), Msg.WorkoutScreen.PickReps(0, 0, 4))
    }

    @Test fun `a max-reps set settles when its count is logged, not when it is tapped`() {
        val asked = started().send(WorkoutEvent.TapSet(3, 0))
        assertNull(asked.model.settling)
        assertTrue(asked.cmds.none { it is Cmd.After })
        assertEquals(Settling("dips", LATER), asked.send(WorkoutEvent.LogReps(3, 0, 8)).model.settling)
    }

    @Test fun `a drag or a TalkBack move settles first, and a move goes by the settled order`() {
        val tapped = started().send(WorkoutEvent.TapSet(2, 0))
        val now = tapped.send(Msg.WorkoutScreen.SettleNow)
        assertNull(now.model.settling)
        assertEquals(listOf("row"), now.run.ranking)
        assertIgnored(now, Msg.WorkoutScreen.SettleNow)

        // Settled, row is on top; one place down puts it second.
        val moved = tapped.send(Msg.WorkoutScreen.MoveBy("row", 1))
        assertNull(moved.model.settling)
        assertTrue(moved.run.arranged)
        assertEquals(listOf("hackSquat", "row", "bench", "dips"), moved.order())
        assertIgnored(stepOf(), Msg.WorkoutScreen.MoveBy("row", 1))
    }

    @Test fun `a discarded workout forgets the exercise tapped last`() {
        val discarded = started().send(WorkoutEvent.TapSet(2, 0)).send(WorkoutEvent.RequestDiscard).send(WorkoutEvent.Confirm)
        assertNull(discarded.model.settling)
        assertIgnored(discarded, Msg.WorkoutScreen.Settle("row", LATER))
    }

    // The rest timer

    private fun resting(seconds: Int = 90): Step =
        started().send(Msg.Settings.SetRestDone(seconds)).send(WorkoutEvent.TapSet(0, 0))

    @Test fun `a rest sets both alarms, a short one only the end`() {
        val long = resting(20).model.rest!!
        assertTrue(Cmd.ScheduleRestAlarms(tenAt = long.endsAt - 10_000, overAt = long.endsAt) in resting(20).cmds)
        val short = resting(15)
        val rest = short.model.rest!!
        assertEquals(15_000, rest.endsAt - rest.startedAt)
        assertTrue(Cmd.ScheduleRestAlarms(tenAt = null, overAt = rest.endsAt) in short.cmds)
    }

    @Test fun `Extend adds 30 seconds, counted from now once the rest is over`() {
        val rest = resting().model.rest!!
        val extended = resting().send(Msg.Rest.Extend)
        assertEquals(rest.copy(endsAt = rest.endsAt + 30_000), extended.model.rest)
        assertTrue(Cmd.ScheduleRestAlarms(tenAt = rest.endsAt + 20_000, overAt = rest.endsAt + 30_000) in extended.cmds)

        val late = rest.endsAt + 5_000
        assertEquals(late + 30_000, resting().send(Msg.Rest.Extend, now = late).model.rest!!.endsAt)
        assertIgnored(started(), Msg.Rest.Extend)
    }

    @Test fun `the end of a rest plays the cue, shakes, notifies and lets the service go after the cue`() {
        val step = resting()
        val rest = step.model.rest!!
        val over = step.send(Msg.Rest.AlarmOver, now = rest.endsAt)
        assertEquals(
            listOf(
                Cmd.PlayCue(Cue.REST_OVER),
                Cmd.Vibrate(REST_OVER_VIBRATION),
                Cmd.ShowRestOver(restOver(rest)),
                Cmd.After(4_000, Msg.Rest.CueFinished(rest)),
            ),
            over.cmds,
        )
        // The rest stays until it is dismissed.
        assertEquals(rest, over.model.rest)
        assertEquals(listOf(Cmd.HideRestCountdown), over.send(Msg.Rest.CueFinished(rest)).cmds)
    }

    @Test fun `only the end of a rest beeps when its recording cannot play`() {
        assertTrue(Cue.REST_OVER.beepWhenSilent)
        assertFalse(Cue.TEN_SECONDS.beepWhenSilent)
    }

    @Test fun `with the sound off and no notifications the end only shakes`() {
        val quiet = resting().send(Msg.Settings.SetSound(false))
        val step = quiet.copy(model = quiet.model.copy(notifications = Notifications(granted = false, asked = true)))
        val rest = step.model.rest!!
        val over = step.send(Msg.Rest.AlarmOver, now = rest.endsAt)
        assertEquals(listOf(Cmd.Vibrate(REST_OVER_VIBRATION), Cmd.After(4_000, Msg.Rest.CueFinished(rest))), over.cmds)
    }

    @Test fun `an alarm left over from before an extend is ignored`() {
        val rest = resting().model.rest!!
        val extended = resting().send(Msg.Rest.Extend)
        assertIgnored(extended, Msg.Rest.AlarmOver)
        val stale = extended.send(Msg.Rest.AlarmOver, now = rest.endsAt)
        assertSame(extended.model, stale.model)
        assertTrue(stale.cmds.isEmpty())
        // The cue of a rest that was extended meanwhile does not stop the new countdown.
        assertTrue(extended.send(Msg.Rest.CueFinished(rest)).cmds.isEmpty())
        assertIgnored(started(), Msg.Rest.AlarmOver)
    }

    @Test fun `ten seconds before the end the warning plays, not at any other time`() {
        val step = resting()
        val rest = step.model.rest!!
        assertEquals(listOf(Cmd.PlayCue(Cue.TEN_SECONDS)), step.send(Msg.Rest.AlarmTen, now = rest.endsAt - 10_000).cmds)
        assertTrue(step.send(Msg.Rest.AlarmTen, now = rest.endsAt - 30_000).cmds.isEmpty())
        assertTrue(step.send(Msg.Rest.AlarmTen, now = rest.endsAt).cmds.isEmpty())
        assertTrue(step.send(Msg.Settings.SetSound(false)).send(Msg.Rest.AlarmTen, now = rest.endsAt - 10_000).cmds.isEmpty())
        assertIgnored(started(), Msg.Rest.AlarmTen)
    }

    @Test fun `dismissing a rest takes everything of it away`() {
        val dismissed = resting().send(Msg.Rest.Dismiss)
        assertNull(dismissed.model.rest)
        assertEquals(stopRest, dismissed.cmds)
        assertIgnored(dismissed, Msg.Rest.Dismiss)
    }

    @Test fun `a rest comes back after the process ended, but not without its workout`() {
        val rest = RestState(1_000, 91_000, "All reps done.")
        val running = started().state
        val (back, _) = init(Flags(running, rest, healthEnabled = false, notifications = Notifications(true, true)))
        assertEquals(rest, back.rest)
        assertTrue(back.nav.workoutOpen)

        val (gone, stale) = init(Flags(freshState(), rest, healthEnabled = true, notifications = Notifications(true, true)))
        assertNull(gone.rest)
        assertEquals(stopRest + Cmd.Health(HealthJob.CheckPermission(PermissionCheck.STARTUP)) + refreshHomeSurfaces(freshState()), stale)
    }

    // Restart: `init` is pure, so for every state that survives the end of the process one test says what it
    // puts back around it. A force-stop takes the alarms and the countdown, a kill the countdown and the
    // service; the commands are the same ones that set them, so they are harmless when those survived.

    /** What a restart must never do again: a cue, a vibration, or a rest that starts over. */
    private fun assertHarmless(cmds: List<Cmd>) =
        assertTrue("$cmds", cmds.none { it is Cmd.PlayCue || it is Cmd.Vibrate || it is Cmd.Beep || it is Cmd.SaveRest || it is Cmd.PlayTimerSound })

    @Test fun `restart during a rest puts back its alarms, its countdown and its screen`() {
        // QA build 19: after a force-stop during a rest nothing signalled its end.
        val resting = started().send(WorkoutEvent.TapSet(0, 0))
        val rest = resting.model.rest!!
        val now = rest.startedAt + 30_000
        val (back, cmds) = init(Flags(resting.state, rest, healthEnabled = false, notifications = Notifications(true, true), now = now))
        assertEquals(rest, back.rest)
        assertEquals(
            listOf(Cmd.ScheduleRestAlarms(tenAt = rest.endsAt - 10_000, overAt = rest.endsAt), Cmd.ShowRestCountdown(restCountdown(rest, now)), refreshHomeSurfaces(resting.state)),
            cmds,
        )
        assertHarmless(cmds)
        // The rest bar opens its screen: the rest names its set.
        assertEquals(RestScreen.Minimised(0, 0, "hackSquat"), back.restScreen)
        assertEquals(RestScreen.Shown(0, 0, "hackSquat"), Step(back).send(Msg.Rest.Open).model.restScreen)
        // Its clock ticks once the app shows.
        assertEquals(setOf(Sub.RestClock(rest.endsAt)), subscriptions(Step(back).send(Msg.App.Foreground(true)).model))
        // Inside its last ten seconds there is no warning left to set.
        val (late, lateCmds) = init(Flags(resting.state, rest, healthEnabled = false, notifications = Notifications(true, true), now = rest.endsAt - 5_000))
        assertEquals(rest, late.rest)
        assertTrue(Cmd.ScheduleRestAlarms(tenAt = null, overAt = rest.endsAt) in lateCmds)
    }

    @Test fun `restart after a rest ran out shows that it is over, once, without a cue`() {
        val resting = started().send(WorkoutEvent.TapSet(0, 0))
        val rest = resting.model.rest!!
        val (over, cmds) = init(Flags(resting.state, rest, healthEnabled = false, notifications = Notifications(true, true), now = rest.endsAt + 60_000))
        assertEquals(rest, over.rest)
        assertEquals(listOf(Cmd.HideRestCountdown, Cmd.ShowRestOver(restOver(rest)), refreshHomeSurfaces(resting.state)), cmds)
        assertHarmless(cmds)
        // Without notifications only the countdown goes.
        val (_, quiet) = init(Flags(resting.state, rest, healthEnabled = false, notifications = Notifications(false, true), now = rest.endsAt + 60_000))
        assertEquals(listOf(Cmd.HideRestCountdown, refreshHomeSurfaces(resting.state)), quiet)
    }

    @Test fun `restart with a rest kept by build 19 goes on without knowing its set`() {
        val resting = started().send(WorkoutEvent.TapSet(0, 0))
        val old = resting.model.rest!!.copy(exerciseId = null, set = null)
        val (back, cmds) = init(Flags(resting.state, old, healthEnabled = false, notifications = Notifications(true, true), now = old.startedAt + 1_000))
        assertEquals(old, back.rest)
        assertTrue(cmds.any { it is Cmd.ScheduleRestAlarms } && cmds.any { it is Cmd.ShowRestCountdown })
        assertNull(back.overlay)
    }

    @Test fun `restart during an interval timer puts back its sounds and its notification, paused only the notification`() {
        val config = io.github.alexanderop.eisen.feature.timer.TimerConfig(TimerMode.TABATA, 20, 10, 3)
        val run = io.github.alexanderop.eisen.feature.timer.TimerRun("t1", "Tabata", config, io.github.alexanderop.eisen.feature.timer.DEFAULT_TIMER_CALLS, startedAt = STARTED_AT)
        val flags = Flags(freshState(), savedRest = null, healthEnabled = false, notifications = Notifications(true, true), savedTimer = run, now = STARTED_AT + 30_000)
        val (going, cmds) = init(flags)
        assertEquals(TimerState.Running(run), going.timer)
        assertTrue(cmds.any { it is Cmd.ScheduleTimer } && cmds.any { it is Cmd.ShowTimer })
        assertHarmless(cmds)
        assertTrue(subscriptions(going).any { it is Sub.TimerClock })
        val (paused, quiet) = init(flags.copy(savedTimer = run.copy(pausedAt = STARTED_AT + 20_000)))
        assertTrue(quiet.any { it is Cmd.ShowTimer })
        assertTrue(quiet.none { it is Cmd.ScheduleTimer })
        assertTrue(subscriptions(paused).none { it is Sub.TimerClock })
    }

    @Test fun `restart during a workout opens it, and a kept WOD draft is offered, without writing anything`() {
        val running = started().send(WorkoutEvent.TapSet(0, 0)).state
        val (back, cmds) = init(Flags(running, savedRest = null, healthEnabled = false, notifications = Notifications(true, true)))
        assertTrue(back.nav.workoutOpen)
        assertEquals(running.active, back.session.active)
        assertEquals(listOf(refreshHomeSurfaces(running)), cmds)
        assertNull(back.overlay)

        val draft = WodDraft(WOD_LIBRARY.first(), WOD_LIBRARY.first())
        val (drafted, draftCmds) = init(Flags(freshState(), savedRest = null, healthEnabled = false, notifications = Notifications(true, true), savedDrafts = listOf(draft)))
        assertEquals(draft, drafted.wods.pending)
        assertTrue(draftCmds.none { it is Cmd.SaveDraft || it is Cmd.Save })
    }

    @Test fun `the first rest asks once to allow notifications and an answer shows the countdown`() {
        val unasked = started().let { it.copy(model = it.model.copy(notifications = Notifications(granted = false, asked = false))) }
        val asked = unasked.send(WorkoutEvent.TapSet(0, 0))
        assertEquals(listOf(Cmd.MarkNotificationsAsked, Cmd.Ui(UiEvent.RequestNotificationPermission)), asked.cmds.drop(1).take(2))
        assertTrue(asked.model.notifications.asked)
        assertTrue(asked.send(WorkoutEvent.TapSet(0, 1)).uiEvents.none { it == UiEvent.RequestNotificationPermission })

        val rest = asked.model.rest!!
        val allowed = asked.send(Msg.Rest.NotificationPermission(true), now = rest.startedAt + 1_000)
        assertTrue(allowed.model.notifications.granted)
        assertEquals(rest, allowed.model.rest)
        assertTrue(allowed.cmds.any { it is Cmd.ShowRestCountdown })
        // Almost over: running it again would change its cues.
        assertTrue(asked.send(Msg.Rest.NotificationPermission(true), now = rest.endsAt - 5_000).cmds.isEmpty())
        assertTrue(asked.send(Msg.Rest.NotificationPermission(false)).cmds.isEmpty())
    }

    @Test fun `the countdown clock runs only while a rest runs and the app shows`() {
        val visible = resting().send(Msg.App.Foreground(notificationsGranted = true))
        val rest = visible.model.rest!!
        assertEquals(setOf(Sub.RestClock(rest.endsAt)), subscriptions(visible.model))
        assertEquals(rest.startedAt + 5_000, visible.send(Msg.Rest.Tick, now = rest.startedAt + 5_000).model.now)
        assertTrue(subscriptions(visible.send(Msg.App.Background).model).isEmpty())
        assertEquals(setOf(Sub.WorkoutClock(visible.workout.startedAt)), subscriptions(visible.send(Msg.Rest.Dismiss).model))
        assertIgnored(started(), Msg.Rest.Tick)
    }

    // Launch from the widget or a shortcut

    @Test fun `a launch starts the routine it names and shows it`() {
        val launched = stepOf().send(Msg.App.LaunchWorkout("B", restored = false, fromHistory = false))
        assertEquals("B", launched.workout.routineId)
        assertTrue(showsWorkout(launched.model))
        // An unknown routine starts the one offered next.
        assertEquals("A", stepOf().send(Msg.App.LaunchWorkout("gone", false, false)).workout.routineId)
    }

    @Test fun `a launch counts once`() {
        assertIgnored(stepOf(), Msg.App.LaunchWorkout("B", restored = true, fromHistory = false))
        assertIgnored(stepOf(), Msg.App.LaunchWorkout("B", restored = false, fromHistory = true))
    }

    @Test fun `a launch during a workout resumes it`() {
        val closed = started().send(Msg.Nav.CloseWorkout)
        val resumed = closed.send(Msg.App.LaunchWorkout("B", false, false))
        assertSame(closed.session, resumed.session)
        assertTrue(showsWorkout(resumed.model))
    }

    @Test fun `a launch of a routine without exercises selects it and stays home`() {
        val empty = stepOf().send(Msg.Routines.Add(openEditor = false), id = "r3")
        val launched = empty.send(Msg.App.LaunchWorkout("r3", false, false))
        assertEquals("r3", launched.state.nextRoutineId)
        assertEquals(Session.Idle, launched.session)
        assertFalse(showsWorkout(launched.model))
    }

    // Health Connect switch

    @Test fun `turning sync on asks Health Connect only when it is not allowed yet`() {
        val checking = stepOf().send(Msg.Health.Toggle)
        assertEquals(listOf(Cmd.Health(HealthJob.CheckPermission(PermissionCheck.TOGGLE))), checking.cmds)
        val on = checking.send(Msg.Health.PermissionChecked(PermissionCheck.TOGGLE, granted = true, food = true, weight = true))
        assertTrue(on.model.health.enabled)
        assertTrue(on.model.health.food)
        assertTrue(on.model.health.weight)
        assertEquals(listOf(Cmd.SaveHealthEnabled(true)), on.cmds)
        // Allowed for workouts before food came: Health Connect asks, for food.
        assertEquals(listOf(UiEvent.RequestHealthPermission), checking.send(Msg.Health.PermissionChecked(PermissionCheck.TOGGLE, granted = true, food = false)).uiEvents)

        val asking = checking.send(Msg.Health.PermissionChecked(PermissionCheck.TOGGLE, granted = false))
        assertEquals(listOf(UiEvent.RequestHealthPermission), asking.uiEvents)
        val refused = asking.send(Msg.Health.PermissionResult(false))
        assertFalse(refused.model.health.enabled)
        assertEquals("Health Connect did not allow Eisen to write workouts.", refused.model.health.notice)
        assertEquals("Could not open Health Connect.", asking.send(Msg.Health.PermissionRequestFailed).model.health.notice)

        val off = on.send(Msg.Health.Toggle)
        assertFalse(off.model.health.enabled)
        assertEquals(listOf(Cmd.SaveHealthEnabled(false)), off.cmds)
    }

    @Test fun `sync turns off when the permission was taken away`() {
        val on = stepOf().let { it.copy(model = it.model.copy(health = HealthModel(enabled = true))) }
        assertFalse(on.send(Msg.Health.PermissionChecked(PermissionCheck.STARTUP, granted = false)).model.health.enabled)
        assertIgnored(on, Msg.Health.PermissionChecked(PermissionCheck.STARTUP, granted = true))
        assertFalse(on.send(Msg.Health.Revoked).model.health.enabled)
    }

    @Test fun `food follows the log into Health Connect only once food may be written`() {
        val old = HealthModel(enabled = true)
        val open = stepOf().let { it.copy(model = it.model.copy(health = old, now = LATER)) }.send(Msg.Food.Open).send(Msg.Food.OpenQuick)
        val logged = open.send(Msg.Food.SaveQuick(500, 30, "Pizza"), id = "q1")
        assertTrue("only the workouts' permission: no food written", logged.cmds.none { it is Cmd.Health })
        val allowed = open.copy(model = open.model.copy(health = old.copy(food = true)))
        val written = allowed.send(Msg.Food.SaveQuick(500, 30, "Pizza"), id = "q1")
        val entry = written.state.foodLog.single()
        assertTrue(Cmd.Health(HealthJob.Upsert(emptyList(), emptyList(), listOf(entry))) in written.cmds)
        val changed = written.send(Msg.Food.OpenEntry("q1")).send(Msg.Food.SaveQuick(600, 30, "Pizza"))
        assertTrue(Cmd.Health(HealthJob.Upsert(emptyList(), emptyList(), changed.state.foodLog)) in changed.cmds)
        val deleted = written.send(Msg.Food.DeleteEntry("q1"))
        assertTrue(Cmd.Health(HealthJob.Delete(emptyList(), listOf("q1"))) in deleted.cmds)
        // Undo writes it again; Sync past covers the log.
        assertTrue(Cmd.Health(HealthJob.Upsert(emptyList(), emptyList(), listOf(entry))) in deleted.send(Msg.Food.UndoDeleteEntry).cmds)
        assertEquals(listOf(Cmd.Health(HealthJob.SyncPast(emptyList(), emptyList(), listOf(entry)))), written.send(Msg.Health.SyncPast).cmds)
        assertEquals("0 workouts and 1 food synced.", written.send(Msg.Health.SyncPast).send(Msg.Health.SyncedPast(0, 1)).model.health.notice)
        // Sync off: nothing at all.
        val off = allowed.copy(model = allowed.model.copy(health = HealthModel(enabled = false, food = true)))
        assertTrue(off.send(Msg.Food.SaveQuick(500, 30, "Pizza")).cmds.none { it is Cmd.Health })
    }

    @Test fun `a lifter who allowed only workouts is asked for food in Settings, never at the start`() {
        // At the start the permission is checked, not asked for: workouts stay on, food is noted as missing.
        val (started, cmds) = init(Flags(freshState(), savedRest = null, healthEnabled = true, notifications = Notifications(true, true)))
        assertTrue(Cmd.Health(HealthJob.CheckPermission(PermissionCheck.STARTUP)) in cmds)
        val checked = Step(started).send(Msg.Health.PermissionChecked(PermissionCheck.STARTUP, granted = true, food = false))
        assertTrue(checked.model.health.enabled)
        assertFalse(checked.model.health.food)
        assertTrue(checked.uiEvents.isEmpty())
        // The Health rows check again when they show; "Write food too" asks.
        assertEquals(listOf(Cmd.Health(HealthJob.CheckAvailability), Cmd.Health(HealthJob.CheckPermission(PermissionCheck.ROWS))), checked.send(Msg.Health.RowsShown).cmds)
        val asking = checked.send(Msg.Health.AllowFood)
        assertEquals(listOf(UiEvent.RequestHealthPermission), asking.uiEvents)
        val yes = asking.send(Msg.Health.PermissionResult(granted = true, food = true, weight = true))
        assertTrue(yes.model.health.food && yes.model.health.enabled)
        assertIgnored(yes, Msg.Health.AllowFood)
        // A no keeps the workouts on (Health Connect asks for food and weight together, see WeightUpdateTest for weight alone).
        val no = asking.send(Msg.Health.PermissionResult(granted = true, food = false))
        assertTrue(no.model.health.enabled)
        assertFalse(no.model.health.food)
        assertEquals("Health Connect did not allow Eisen to write food and weight. Workouts are still synced.", no.model.health.notice)
        assertEquals("Health Connect did not allow Eisen to write food. Workouts and weights are still synced.", asking.send(Msg.Health.PermissionResult(granted = true, food = false, weight = true)).model.health.notice)
        // Allowed in Health Connect's own settings meanwhile: the rows see it.
        assertTrue(checked.send(Msg.Health.PermissionChecked(PermissionCheck.ROWS, granted = true, food = true)).model.health.food)
        assertFalse(yes.send(Msg.Health.FoodRevoked).model.health.food)
        assertTrue(yes.send(Msg.Health.FoodRevoked).model.health.enabled)
        assertIgnored(stepOf(), Msg.Health.AllowFood)
    }

    @Test fun `syncing past workouts runs once at a time and says how it went`() {
        val on = withHistory().let { it.copy(model = it.model.copy(health = HealthModel(enabled = true))) }
        val syncing = on.send(Msg.Health.SyncPast)
        assertEquals(HealthModel(enabled = true, syncing = true, notice = "Syncing…"), syncing.model.health)
        assertEquals(listOf(Cmd.Health(HealthJob.SyncPast(on.state.history))), syncing.cmds)
        assertIgnored(syncing, Msg.Health.SyncPast)
        assertEquals("1 workout synced.", syncing.send(Msg.Health.SyncedPast(1)).model.health.notice)
        assertEquals("3 workouts synced.", syncing.send(Msg.Health.SyncedPast(3)).model.health.notice)
        assertEquals("Could not reach Health Connect.", syncing.send(Msg.Health.SyncedPast(null)).model.health.notice)
        val revoked = syncing.send(Msg.Health.Revoked).send(Msg.Health.SyncedPast(0))
        assertEquals("Health Connect no longer allows Eisen to write workouts.", revoked.model.health.notice)
        assertFalse(revoked.model.health.syncing)
    }

    @Test fun `whether Health Connect is there is asked on every return to the app and when its rows show`() {
        val check = Cmd.Health(HealthJob.CheckAvailability)
        assertTrue(check in stepOf().send(Msg.App.Foreground(notificationsGranted = true)).cmds)
        assertEquals(listOf(check), stepOf().send(Msg.Health.RowsShown).cmds)

        val there = stepOf().send(Msg.Health.Availability(HealthAvailability.AVAILABLE))
        assertEquals(HealthAvailability.AVAILABLE, there.model.health.availability)
        assertTrue(there.cmds.isEmpty())
        assertIgnored(there, Msg.Health.Availability(HealthAvailability.AVAILABLE))
        assertEquals(
            HealthAvailability.NEEDS_INSTALL,
            there.send(Msg.Health.Availability(HealthAvailability.NEEDS_INSTALL)).model.health.availability,
        )
    }

    @Test fun `the haptics of a tap reach the UI as events`() {
        assertEquals(listOf(Feel.TAP), started().send(WorkoutEvent.TapSet(0, 0)).feels)
    }

    // Invariants

    /**
     * Thousands of Msgs in a random order, ones that make sense and ones that do not, and the rules
     * that must hold after every one of them. Seeded, so a failure comes back the same way.
     */
    @Test fun `the model keeps its rules whatever Msgs come in`() {
        // Every feature's Msgs, mixed as a lifter mixes them: food logged during a rest, a timer filed over the Food tab,
        // a recap over a food half entered. What each feature reaches is counted on a walk of its own (FoodWalkTest,
        // WorkoutWalkTest, HistoryWalkTest, and FinishOverFoodTest for the recap over food), so a change to one
        // feature's Msgs moves no other feature's counts; this walk only counts that the features meet.
        val reached = Reached()
        for (seed in 1L..480L) {
            val random = java.util.Random(seed)
            // The chips of "What was it?" come from a dice of their own, slipped in between the walk's Msgs, so
            // the walk itself stays the one it was and reaches what it reached before.
            val side = java.util.Random(seed * 7_919)
            // The food log's Msgs come from a dice of their own as well, now and then, so the walk stays the one it was.
            val food = java.util.Random(seed * 104_729)
            // And the weight log's, from a dice of its own. Every fourth walk starts with three weeks of weights and food
            // before it, so the weekly check-in is due on its first day (1970-01-01, a Thursday).
            val weighing = java.util.Random(seed * 15_485_863)
            val targets = java.util.Random(seed * 86_028_121)
            val photos = java.util.Random(seed * 32_452_843)
            // A new accent now and then, mid-workout or not, from a dice of its own too.
            val looks = java.util.Random(seed * 49_979_687)
            val packs = java.util.Random(seed * 141_650_939)
            // The dailies' Msgs, from a dice of their own.
            val dailies = java.util.Random(seed * 67_867_967)
            // The week plan, live sessions, working weights and what no other generator sends, from a dice of their own.
            val planning = java.util.Random(seed * 122_949_823)
            val start = if (seed % 4 == 0L) withHolds.copy(weights = threeWeeks.weights, foodLog = threeWeeks.foodLog, weightGoal = threeWeeks.weightGoal, foodGoal = threeWeeks.foodGoal) else withHolds
            val walker = Walker(start, reached)
            var now = STARTED_AT
            var main: Sent? = null
            repeat(300) { turn ->
                // Now and then the same Msg again right after it, as a bouncing thumb or a double tap sends it.
                val again = main != null && random.nextInt(5) == 0
                now += if (again) 30L + random.nextInt(700) else random.nextInt(120_000).toLong()
                val sent = Sent(if (again) main!!.msg else activityMsg(walker.model, side) ?: randomMsg(walker.model, random), now, "r$seed-$turn")
                main = sent
                walker.go(sent)
                // A Msg of the food log comes in between, from its own dice, so the walk's own Msgs stay the ones they were.
                foodMsg(walker.model, food)?.let { walker.go(Sent(it, now + 1 + food.nextInt(20), "f$seed-$turn")) }
                weightMsg(walker.model, weighing)?.let { walker.go(Sent(it, now + 21 + weighing.nextInt(20), "g$seed-$turn")) }
                targetMsg(walker.model, targets)?.let { walker.go(Sent(it, now + 101 + targets.nextInt(20), "t$seed-$turn")) }
                photoMsg(walker.model, photos)?.let { walker.go(Sent(it, now + 41 + photos.nextInt(20), "p$seed-$turn")) }
                dailyMsg(walker.model, dailies)?.let { walker.go(Sent(it, now + 81 + dailies.nextInt(20), "d$seed-$turn")) }
                if (planning.nextInt(6) == 0) {
                    val msg = when (planning.nextInt(4)) {
                        0 -> planMsg(walker.model, planning)
                        1 -> liveMsg(walker.model, planning)
                        2 -> restMsg(walker.model, planning)
                        else -> loadMsg(walker.model, planning)
                    }
                    walker.go(Sent(msg, now + 121 + planning.nextInt(20), "w$seed-$turn"))
                }
                if (packs.nextInt(25) == 0) walker.go(Sent(Msg.Settings.SetFoodPictures(FoodPictures.entries[packs.nextInt(FoodPictures.entries.size)]), now + 62, "k$seed-$turn"))
                if (looks.nextInt(25) == 0) walker.go(Sent(Msg.Settings.SetAccent(Accent.entries[looks.nextInt(Accent.entries.size)]), now + 61, "a$seed-$turn"))
            }
        }
        val sent = reached.sent.map(::kindName).toSet()
        val kinds = msgKinds().map(::kindName).toSet()
        assertEquals("no walk sends these Msgs: add them to a generator, or to UNWALKED with a reason", emptyList<String>(), (kinds - sent - UNWALKED.keys).sorted())
        assertEquals("UNWALKED lists Msgs that are gone or that a walk sends", emptyList<String>(), UNWALKED.keys.filter { it !in kinds || it in sent })
        assertTrue("only ${reached.finished} workouts finished", reached.finished >= 10)
        assertTrue("only ${reached.changed} Msgs changed the model", reached.changed >= 1_000)
        assertTrue("only ${reached.foodBesideTraining} food Msgs changed the log while a workout or a timer ran", reached.foodBesideTraining >= 100)
    }
}
