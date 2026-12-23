package io.github.alexanderop.eisen.app.runtime

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.alexanderop.eisen.app.elm.Cmd
import io.github.alexanderop.eisen.app.elm.Flags
import io.github.alexanderop.eisen.app.elm.Next
import io.github.alexanderop.eisen.app.elm.init as initialModel
import io.github.alexanderop.eisen.app.elm.Notifications
import io.github.alexanderop.eisen.feature.food.platform.PlainFoodAsset
import io.github.alexanderop.eisen.core.TimerEpoch
import io.github.alexanderop.eisen.core.WallTime
import io.github.alexanderop.eisen.core.ElapsedTime
import java.time.ZoneId
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

internal sealed interface StorageStatus {
    data object LOADING : StorageStatus
    data class ReadFailed(val reason: ReadProblem) : StorageStatus
    data object SAVING : StorageStatus
    data object WRITE_FAILED : StorageStatus
    data object SAVED : StorageStatus
}

/** Only the I/O thread opens files. Main owns the current revision and the latest unconfirmed snapshots. */
internal class Persistence(private val app: Context) {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var boot = 0
    private var revision = 0L
    private val pending = mutableMapOf<Class<out Cmd>, Cmd>()
    var status by mutableStateOf<StorageStatus>(StorageStatus.LOADING)
        private set

    fun epoch(now: Long) = TimerEpoch.sample(boot, WallTime(now), ElapsedTime(SystemClock.elapsedRealtime()))

    fun read(ready: () -> Unit) = worker.submit<Result<Next>> {
        val result = runCatching {
            val files = LocalFiles(app.filesDir)
            files.recover()
            val state = files.state()
            val timer = files.timer()
            val drafts = files.drafts()
            val plate = files.plate()
            val foods = PlainFoodAsset.read(app)
            boot = Settings.Global.getInt(app.contentResolver, Settings.Global.BOOT_COUNT, 0)
            val now = System.currentTimeMillis()
            initialModel(Flags(
                state = state, savedRest = Prefs.rest(app), healthEnabled = Prefs.healthEnabled(app), stepsEnabled = Prefs.stepsEnabled(app),
                notifications = Notifications(Prefs.notificationsGranted(app), Prefs.notificationsAsked(app)),
                now = now, savedTimer = timer, epoch = epoch(now), timerPage = Prefs.timerPage(app),
                savedDrafts = drafts, savedPlate = plate, plainFoods = foods, foodLabels = PlainFoodAsset.labels(app), zone = ZoneId.systemDefault(),
            ))
        }.onFailure { Log.e("Eisen", "Opening local data failed", it) }
        main.post(ready)
        result
    }

    fun reopening() {
        status = StorageStatus.LOADING
    }

    fun opened(result: Result<Next>) {
        status = when (val failure = result.exceptionOrNull()) {
            null -> StorageStatus.SAVED
            is StateReadFailure -> StorageStatus.ReadFailed(failure.problem)
            else -> StorageStatus.ReadFailed(ReadProblem.STORAGE)
        }
    }

    private var onSaved: (() -> Unit)? = null

    fun save(commands: List<Cmd>, saved: () -> Unit) {
        val writes = commands.filter { it is Cmd.Save || it is Cmd.SaveTimer || it is Cmd.SaveDraft || it is Cmd.SavePlate }
        if (writes.isEmpty()) return
        onSaved = saved
        writes.forEach { pending[it.javaClass] = it }
        submit()
    }

    fun retry() {
        if (status == StorageStatus.WRITE_FAILED) submit()
    }

    private fun submit() {
        val id = ++revision
        val batch = pending.values.toList()
        status = StorageStatus.SAVING
        worker.execute {
            val result = runCatching { LocalFiles(app.filesDir).write(batch) }
                .onFailure { Log.e("Eisen", "Local save failed", it) }
            main.post {
                if (revision == id) {
                    if (result.isSuccess) {
                        pending.clear()
                        status = StorageStatus.SAVED
                        onSaved?.invoke()
                        onSaved = null
                    } else status = StorageStatus.WRITE_FAILED
                }
            }
        }
    }

    fun drain() = worker.submit(Runnable {}).get(10, TimeUnit.SECONDS)

    fun close() {
        worker.shutdown()
        check(worker.awaitTermination(10, TimeUnit.SECONDS))
        main.removeCallbacksAndMessages(null)
    }
}
