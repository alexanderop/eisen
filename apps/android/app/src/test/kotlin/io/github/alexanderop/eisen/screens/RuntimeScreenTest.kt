package io.github.alexanderop.eisen.screens

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.runtime.Eisen
import android.app.Service
import android.view.ViewGroup
import android.view.HapticFeedbackConstants
import androidx.core.view.descendants
import android.content.Intent
import android.os.VibrationAttributes
import android.os.Vibrator
import io.github.alexanderop.eisen.feature.timer.platform.TimerService
import io.github.alexanderop.eisen.feature.workout.platform.RestService
import io.github.alexanderop.eisen.feature.workout.platform.Cues
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RuntimeScreenTest {
    @get:Rule val app = EisenApp("short-timers")

    @Test fun cueServicesRestartUnlessExplicitlyStopped() {
        fun <S : Service> checkService(type: Class<S>, stop: String) {
            val controller = Robolectric.buildService(type).create()
            try {
                val service = controller.get()
                assertEquals(Service.START_STICKY, service.onStartCommand(null, 0, 1))
                assertEquals(Service.START_NOT_STICKY, service.onStartCommand(Intent(stop), 0, 2))
            } finally {
                controller.destroy()
            }
        }
        checkService(RestService::class.java, "io.github.alexanderop.eisen.rest.STOP")
        checkService(TimerService::class.java, "io.github.alexanderop.eisen.timer.STOP")
    }

    @Test fun backgroundCuesReachTheVibratorAsAlarms() {
        val context = app.screen.activity
        val vibrator = shadowOf(context.getSystemService(Vibrator::class.java))
        Cues.vibrate(context, listOf(0L, 150L))
        val attributes = vibrator.vibrationAttributesFromLastVibration as VibrationAttributes
        assertEquals(VibrationAttributes.USAGE_ALARM, attributes.usage)
    }

    @Test fun reEnablingHapticsReachesTheCurrentViewWithoutRecreation() = with(app.screen) {
        runOnUiThread { Eisen.dispatch(Msg.Settings.SetHaptics(false)) }
        app.restart()
        val original = activity
        tap("Settings")
        tap("Vibrate on taps")
        back()
        tap("Start workout")
        val views = (activity.window.decorView as ViewGroup).descendants.toList()
        assertSame(original, activity)
        views.forEach { it.performHapticFeedback(HapticFeedbackConstants.REJECT) }
        tap("Log 5 reps")
        tap("Log set")
        assertTrue(views.any { shadowOf(it).lastHapticFeedbackPerformed() == HapticFeedbackConstants.VIRTUAL_KEY })
        runOnUiThread {
            Eisen.dispatch(Msg.Settings.SetHaptics(false))
            views.forEach { it.performHapticFeedback(HapticFeedbackConstants.REJECT) }
            Eisen.dispatch(Msg.Workout(WorkoutEvent.TapSet(0, 1)))
        }
        waitForIdle()
        assertFalse(views.any { shadowOf(it).lastHapticFeedbackPerformed() == HapticFeedbackConstants.VIRTUAL_KEY })
    }

    @Test fun failedReadsKeepTheOriginalUntilItCanBeOpened() = with(app.screen) {
        val file = app.files.resolve("eisen.json")
        Eisen.awaitWrites()
        val good = file.readBytes()
        file.writeText("{")
        runOnUiThread { Eisen.restart(activity) }
        activityRule.scenario.recreate()
        has("Cannot open your data", "Your saved data looks damaged. Eisen left the original file untouched.")
        runOnUiThread { Eisen.dispatch(Msg.Settings.SetHaptics(false)) }
        tap("Retry")
        await("Cannot open your data")
        Eisen.awaitWrites()
        assertEquals("{", file.readText())
        val newer = """{"version":999}"""
        file.writeText(newer)
        tap("Retry")
        await("Update Eisen to open this newer data. Your file is untouched.")
        assertEquals(newer, file.readText())
        file.writeBytes(good)
        tap("Retry")
        await("Start workout")
        gone("Cannot open your data")
    }

    @Test fun failedWorkoutSaveKeepsTheLastGoodFileAndRetries() = with(app.screen) {
        tap("Start workout")
        tap("Log 5 reps")
        tap("Log set")
        tap("Finish")
        has("Finish workout", "Keep training")
        val previous = saved()
        val blocker = java.io.File(app.files, "eisen.json.tmp")
        check(blocker.mkdir())
        tap("Finish workout")
        await("Changes not saved")
        gone("Workout saved")
        assertEquals(previous, saved())
        check(blocker.delete())
        tap("Retry")
        has("Workout saved")
        app.restart()
        assertEquals(json("\"Workout A\""), saved("history.0.name"))
        assertNull(Eisen.model.state.active)
    }

    @Test fun completedRunsLeaveNoClockBehind() = with(app.screen) {
        tab("Train")
        tap("Timer")
        tap("Timers")
        tap("Start Quick Tabata")
        later(40)
        has("Completed")
        tap("Again")
        later(2)
        tap("Pause")
        val paused = Eisen.model.now
        assertTrue(subscriptions(Eisen.model).none { it is Sub.TimerClock })
        later(4)
        assertEquals(paused, Eisen.model.now)
    }
}
