package io.github.alexanderop.eisen.app.runtime

import android.util.Log
import io.github.alexanderop.eisen.MainActivity
import io.github.alexanderop.eisen.app.elm.*
import kotlinx.coroutines.*
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

/** Warm runtime reopen, then dispatch to the first submitted frame of the changed screen. */
internal fun MainActivity.measureStorageUi() {
    val view = window.decorView
    suspend fun frame(change: () -> Unit): Double {
        val start = System.nanoTime()
        return suspendCoroutine { done ->
            change()
            view.viewTreeObserver.registerFrameCommitCallback {
                done.resume((System.nanoTime() - start) / 1e6)
            }
            view.invalidate()
        }
    }
    CoroutineScope(Dispatchers.Main).launch {
        val app = applicationContext
        withContext(Dispatchers.IO) { runStorageProbe(app)?.join() }
        for (size in listOf(PROBE_SMALL, PROBE_LARGE)) {
            val seed = withContext(Dispatchers.Default) { probeState(size) }
            repeat(22) { i ->
                withContext(Dispatchers.IO) {
                    Eisen.awaitWrites()
                    LocalFiles(filesDir).write(listOf(Cmd.Save(seed)))
                }
                Prefs.saveRest(app, null)
                val load = frame {
                    Eisen.restart(app)
                    Eisen.dispatch(Msg.Nav.OpenWorkout)
                    Eisen.dispatch(Msg.App.Foreground(Prefs.notificationsGranted(app)))
                }
                check(Eisen.model.state.history.size == size.workouts)
                delay(400)
                val set = frame { Eisen.dispatch(Msg.Workout(WorkoutEvent.TapSet(0, 0))) }
                check(Eisen.model.state.active!!.exercises.first().sets.first() != null)
                withContext(Dispatchers.IO) { Eisen.awaitWrites() }
                Eisen.dispatch(Msg.Rest.Dismiss)
                Eisen.dispatch(Msg.Nav.CloseWorkout)
                Eisen.dispatch(Msg.Nav.SelectTab(Tab.FOOD))
                delay(500)
                val meal = frame { Eisen.dispatch(Msg.Food.AddMeal(seed.meals.first().id)) }
                check(Eisen.model.state.foodLog.size == size.foodEntries + seed.meals.first().items.size)
                if (i >= 2) Log.i("EisenStorage", "ui ${size.name} $load $set $meal")
                delay(250)
            }
        }
        Log.i("EisenStorage", "ui done")
    }
}
