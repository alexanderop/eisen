package io.github.alexanderop.eisen.screens

import android.app.AlarmManager
import android.os.SystemClock
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode
import io.github.alexanderop.eisen.app.runtime.Eisen
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.core.unitDefaults
import io.github.alexanderop.eisen.feature.workout.ui.plateColor
import io.github.alexanderop.eisen.feature.workout.weightAt
import io.github.alexanderop.eisen.core.ui.EisenColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FocusWorkoutScreenTest {
    @get:Rule val app = EisenApp()

    private fun Screen.checkRows(vararg rows: String) {
        tap("View sets")
        has(*rows)
        tap("Close")
    }

    @Test fun aboveTargetRepsAndAOneSetLoadSurviveCorrectionUndoAndRestart() = with(app.screen) {
        tap("Start workout")
        tap("Increase reps")
        tap("Decrease weight")
        has("Next set · 77.5kg × 5 reps")
        tap("Use weight for remaining sets")
        has("Next set · 80kg × 5 reps")
        tap("Log 77.5kg × 6 reps")
        val deadline = runOnIdle { requireNotNull(Eisen.model.rest).endsAt }
        tap("2 reps in reserve")
        tap("Edit set 1")
        tap("Increase reps")
        tap("Cancel")
        checkRows("Hack Squat set 1, 6 reps, 2 in reserve, 77.5kg")
        tap("Edit set 1")
        tap("Increase reps")
        tap("Save changes")
        later(3)
        tap("Edit set 1")
        tap("Clear set")
        has("SET 1 OF 5", "Undo")
        tap("Undo")
        assertEquals(deadline, runOnIdle { Eisen.model.rest?.endsAt })
        has("End rest")
        checkRows("Hack Squat set 1, 7 reps, 2 in reserve, 77.5kg")
        app.restart()
        has("End rest")
        checkRows("Hack Squat set 2, not logged, 80kg")
        tap("End rest")
        has("Log 80kg × 5 reps")
        tap("Hide workout")
        tap("Resume workout")
        has("SET 2 OF 5")
        tap("Finish")
        tap("Finish workout")
        val log = persistedState().history.first().exercises.first()
        assertEquals(7, log.sets.first())
        assertEquals(5, log.targetReps)
        assertEquals(77.5, log.setWeights.first())
    }

    @Test fun manuallyTypedOffGridWeightMatchesTheLogButtonAndSurvivesRestart() = with(app.screen) {
        tap("Start workout")
        tap("weight 80")
        type("88")
        has("Log 88kg × 5 reps")
        // Tap Log while the number is still being edited, as on the phone with the keyboard open.
        tap("Log 88kg × 5 reps")
        has("End rest")
        checkRows("Hack Squat set 1, 5 reps, 88kg")
        assertEquals(88.0, persistedState().active!!.exercises.first().weightAt(0), 0.0)
        app.restart()
        has("End rest")
        checkRows("Hack Squat set 1, 5 reps, 88kg")
        tap("Edit set 1")
        tap("weight 88")
        type("88,25")
        tap("Save changes")
        checkRows("Hack Squat set 1, 5 reps, 88.25kg")
        assertEquals(88.25, persistedState().active!!.exercises.first().weightAt(0), 0.0)
        tap("End rest")
        has("Log 88kg × 5 reps")
        tap("Increase weight")
        has("Log 90.5kg × 5 reps")
        tap("Decrease weight")
        has("Log 88kg × 5 reps")
    }

    @Test fun changingTheOrderAndSubstitutingAWaitingLiftOnlyAffectsToday() = with(app.screen) {
        tap("Start workout")
        val routines = persistedState().routines
        tap("View sets")
        tap("Add set")
        has("SET 1 OF 6")
        tap("Log 80kg × 5 reps")
        tap("All exercises")
        tap("Do later")
        has("Bench Press", "SET 1 OF 5")
        gone("End rest")
        tap("All exercises")
        tap("Reorder exercises")
        tap("Move Barbell Row up")
        tap("Done reordering")
        assertEquals("row", persistedState().active?.exercises?.first()?.id)
        tap("Replace Bench Press")
        tap("Close")
        has("Bench Press")
        tap("All exercises")
        tap("Replace Bench Press")
        tap("Search exercises")
        type("deadlift")
        tap("Deadlift")
        has("Deadlift")
        tap("All exercises")
        gone("Bench Press")
        tap("Hack Squat")
        has("SET 2 OF 6")
        tap("All exercises")
        gone("Replace Hack Squat")
        app.restart()
        val state = persistedState()
        assertEquals(routines, state.routines)
        assertEquals(listOf("row", "deadlift", "dips", "hackSquat"), state.active?.exercises?.map { it.id })
        assertEquals(5, state.active?.exercises?.last()?.sets?.first())
    }

    @Test fun everyPlateSizeHasADistinctColorInBothUnits() {
        for (unit in WeightUnit.entries) {
            val plates = unitDefaults(unit).plates
            assertEquals(plates.size, plates.map { plateColor(it, unit) }.distinct().size)
        }
    }

    @Test fun barbellGuideFollowsWorkingWeightAndTheActualSetDuringRest() = with(app.screen) {
        tap("Start workout")
        tap("All exercises")
        tap("Bench Press")
        gone("20 + 10 kg per side", "Use weight for remaining sets")
        tap("Plates")
        inView("20 + 10 kg per side")
        tap("Increase weight")
        tap("Cancel")
        has("Log 80kg × 5 reps")
        tap("Plates")
        repeat(2) { tap("Increase weight") }
        has("20 + 10 + 2.5 kg per side", "Add 2.5 kg per side")
        inView("20 + 10 + 2.5 kg per side", "Use 85kg")
        tap("Use 85kg")
        gone("20 + 10 + 2.5 kg per side")
        has("Use weight for remaining sets")
        tap("Log 85kg × 5 reps")
        tap("Edit set 1")
        repeat(2) { tap("Decrease weight") }
        has("Remove 2.5 kg per side")
        tap("Save changes")
        inView("End rest", "Add 2.5 kg per side")
    }

    @Test fun elapsedTimeContinuesWithoutARestAndAfterReopening() = with(app.screen) {
        tap("Start workout")
        later(3.2)
        has("0:03")
        app.restart()
        later(2)
        has("0:05")
    }

    @Test fun restAlarmsFollowElapsedTimeEvenWhenTheScreenIsOff() = with(app.screen) {
        tap("Start workout")
        tap("Log 80kg × 5 reps")
        has("End rest")
        val alarms = shadowOf(activity.getSystemService(AlarmManager::class.java)).scheduledAlarms
        val deadlines = alarms.filter { it.type == AlarmManager.ELAPSED_REALTIME_WAKEUP }
            .map { (it.triggerAtMs - SystemClock.elapsedRealtime() + 999) / 1000 }.sorted()
        assertEquals(listOf(80L, 90L), deadlines)
    }

    private fun Screen.restColor(expected: Color) {
        // Identify the rendered countdown, not a sampled model value: a frame can tick between reads.
        val layout = mutableListOf<TextLayoutResult>()
        onNodeWithTag("inline-rest-countdown").assertIsDisplayed()
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layout) }
        val color = layout.single().layoutInput.style.color
        assertEquals(expected, color)
        assertTrue((color.luminance() + 0.05) / (EisenColors.Background.luminance() + 0.05) >= 4.5)
    }

    @Test fun inlineRestKeepsTheExercisePickerAndAdvancesWhenTimeRunsOut() = with(app.screen) {
        tap("Start workout")
        has("Hack Squat", "SET 1 OF 5", "Log 80kg × 5 reps", "All exercises")
        val title = mutableListOf<TextLayoutResult>()
        find("Hack Squat").performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(title) }
        assertEquals(EisenColors.Foreground, title.single().layoutInput.style.color)
        val first = find("All exercises").fetchSemanticsNode().boundsInRoot.top
        doubleTap("Log 80kg × 5 reps")
        has("End rest", "Set 1 · Reps in reserve · Optional", "Hack Squat", "1 OF 5 LOGGED")
        restColor(EisenColors.Rest)
        assertEquals(first, find("All exercises").fetchSemanticsNode().boundsInRoot.top, 1f)
        assertEquals(json("[5,null,null,null,null]"), saved("active.exercises.0.sets"))
        tap("Rest 15 seconds more")
        tap("Rest 15 seconds less")
        later(81)
        restColor(EisenColors.Warn)
        tap("Rest 15 seconds more")
        restColor(EisenColors.Rest)
        tap("Rest 15 seconds less")
        restColor(EisenColors.Warn)
        later(10)
        has("SET 2 OF 5", "Log 80kg × 5 reps")
        gone("End rest")
        tap("Decrease reps")
        tap("Log 80kg × 4 reps")
        has("Set 2 · Reps in reserve · Optional", "End rest")
        has(Regex("Missed reps.*"))
        assertEquals(json("[5,4,null,null,null]"), saved("active.exercises.0.sets"))
    }

    @Test fun inspectingExerciseProgressAndRatingTheSetDoNotInterruptRest() = with(app.screen) {
        tap("Start workout")
        inView("All exercises", "View sets", "Weight (kg)", "Reps")
        checkRows("Set", "kg", "Reps", "RIR")
        tap("Log 80kg × 5 reps")
        inView("Edit set 1", "End rest", "1 rep in reserve", "4 or more reps in reserve")
        tap("2 reps in reserve")
        find("2 reps in reserve").assertIsSelected()
        assertEquals(json("[2]"), saved("active.exercises.0.rir"))
        tap("All exercises")
        has("Exercise 1 of 4", "Switching exercises ends this rest.", "1 / 5")
        find("Hack Squat").assertIsSelected()
        tap("Close")
        later(3)
        inView("End rest", "Set 1 · Reps in reserve · 2 reps left")
        tap("2 reps in reserve")
        assertEquals(json("null"), saved("active.exercises.0.rir"))
        tap("1 rep in reserve")
        tap("End rest")
        tap("Log 80kg × 5 reps")
        find("1 rep in reserve").assertIsSelected()
        tap("3 reps in reserve")
        assertEquals(json("[1,3]"), saved("active.exercises.0.rir"))
        tap("View sets")
        tap(Regex("Hack Squat set 1,.*"))
        has("Edit set 1", "Save changes")
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w360dp-h710dp-xhdpi")
    @Test fun fiveSetsStayAccessibleOnACompactPhone() = with(app.screen) {
        tap("Start workout")
        inView("View sets", "weight 80", "Log 80kg × 5 reps")
        checkRows("Hack Squat set 1, not logged, 80kg", "Hack Squat set 5, not logged, 80kg")
        tap("Log 80kg × 5 reps")
        checkRows("Hack Squat set 1, 5 reps, 80kg", "Hack Squat set 5, not logged, 80kg")
        inView("View sets",
            "REST REMAINING", "1 rep in reserve", "Edit set 1", "End rest")
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w360dp-h710dp-xhdpi", fontScale = 2f)
    @Test fun largeTypeKeepsTheWorkoutActionsReadableWithoutBreakingWords() = with(app.screen) {
        tap("Start workout")
        for (label in listOf("Finish", "All exercises", "View sets")) {
            val result = mutableListOf<TextLayoutResult>()
            find(label).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(result) }
            assertEquals(label, 1, result.single().lineCount)
        }
        tap("Decrease weight")
        has("Next set · 77.5kg × 5 reps")
        tap("Log 77.5kg × 5 reps")
        inView("Edit set 1", "End rest")
    }

    @Config(fontScale = 2f)
    @Test fun largeTextKeepsTheTimerAndEffortChoicesReachable() = with(app.screen) {
        tap("Start workout")
        inView("Increase weight", "Decrease reps", "Log 80kg × 5 reps")
        tap("Log 80kg × 5 reps")
        inView("All exercises", "View sets", "Rest 15 seconds less", "Rest 15 seconds more",
            "0 reps in reserve", "4 or more reps in reserve", "Edit set 1", "End rest")
    }

    @Config(qualifiers = "w360dp-h710dp-xhdpi")
    @Test fun aLongExerciseFollowsTheNextSetAndKeepsRestControlsInView() = with(app.screen) {
        tab("Train")
        tap("Strength training")
        tap("Edit routine")
        tap("Hack Squat")
        repeat(3) { tap("Increase sets") }
        tap("Back")
        tab("Today")
        tap("Start workout")
        inView("SET 1 OF 8")
        repeat(7) { set ->
            tap("Log 80kg × 5 reps")
            later(1)
            checkRows("Hack Squat set ${set + 2}, not logged, 80kg")
            inView("Set ${set + 1} · Reps in reserve · Optional",
                "Rest 15 seconds more", "Edit set ${set + 1}", "End rest")
            tap("End rest")
        }
        inView("FINAL SET", "View sets", "Decrease reps", "Log 80kg × 5 reps")
    }

    @Test fun aCorrectionAndANewWorkingWeightKeepTheEarlierSetsThroughRestart() = with(app.screen) {
        tap("Start workout")
        tap("Log 80kg × 5 reps")
        tap("Edit set 1")
        tap("Decrease weight")
        tap("2 reps in reserve")
        tap("Save changes")
        has("End rest")
        assertEquals(json("[77.5]"), saved("active.exercises.0.setWeights"))
        assertEquals(json("[2]"), saved("active.exercises.0.rir"))
        later(1)
        tap("End rest")
        tap("Increase weight")
        tap("Use weight for remaining sets")
        tap("Log 82.5kg × 5 reps")
        app.restart()
        has("Hack Squat", "End rest")
        checkRows("Hack Squat set 1, 5 reps, 2 in reserve, 77.5kg",
            "Hack Squat set 3, not logged, 82.5kg")
        assertEquals(json("82.5"), saved("active.exercises.0.weight"))
        assertEquals(json("[77.5]"), saved("active.exercises.0.setWeights"))
        tap("Finish")
        has("2 of 18 sets logged")
        has("Finish workout", "Keep training")
        tap("Finish workout")
        has("Workout saved")
        assertEquals(json("[77.5]"), saved("history.0.exercises.0.setWeights"))
    }

    @Test fun unloggedValuesStayWithTheirLiftWhenSwitchingEquipment() = with(app.screen) {
        tap("Start workout")
        tap("Decrease weight")
        tap("Increase reps")
        tap("All exercises")
        tap("Bench Press")
        has("Log 80kg × 5 reps")
        tap("All exercises")
        tap("Hack Squat")
        has("Log 77.5kg × 6 reps")
        assertEquals(listOf<Int?>(null, null, null, null, null), persistedState().active?.exercises?.first()?.sets)
    }

    @Test fun switchEquipmentMidRestAndReturnToTheSameSet() = with(app.screen) {
        tap("Start workout")
        tap("Log 80kg × 5 reps")
        tap("All exercises")
        tap("Bench Press")
        gone("End rest")
        has("Bench Press", "SET 1 OF 5")
        tap("All exercises")
        tap("Hack Squat")
        has("SET 2 OF 5")
        tap("All exercises")
        tap("Bench Press")
        tap("All exercises")
        tap("Warmup")
        has("Workout", "Focus")
        tap("Focus")
        has("Bench Press", "SET 1 OF 5")
    }

    @Test fun lastSetStaysInPlaceUntilNextExerciseAndMaxRepsAreEditable() = with(app.screen) {
        tap("Start workout")
        repeat(5) { set ->
            tap("Log 80kg × 5 reps")
            later(1)
            if (set < 4) tap("End rest")
        }
        has("ALL SETS LOGGED", "Next · Bench Press", "How many reps did you have left?")
        tap("0 reps in reserve")
        has("Set 5 · Reps in reserve · None left")
        checkRows("Hack Squat set 5, 5 reps, 0 in reserve, 80kg")
        later(3)
        tap("Next · Bench Press")
        has("Bench Press", "SET 1 OF 5")
        tap("All exercises")
        tap("Dips")
        tap("Log BW × 8 reps")
        has("REST REMAINING", "End rest")
        gone("Set 1 · Reps in reserve · Optional", "RIR")
        tap("Edit set 1")
        tap("Clear set")
        has("SET 1 OF 3")
        gone("End rest")
    }
}
