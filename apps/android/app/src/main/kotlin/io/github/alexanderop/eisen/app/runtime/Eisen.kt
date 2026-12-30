package io.github.alexanderop.eisen.app.runtime

import io.github.alexanderop.eisen.core.WallTime
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.alexanderop.eisen.app.elm.Env
import io.github.alexanderop.eisen.app.elm.Cmd
import io.github.alexanderop.eisen.app.elm.Next
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.Sub
import io.github.alexanderop.eisen.app.elm.UiEvent
import io.github.alexanderop.eisen.app.elm.subscriptions
import io.github.alexanderop.eisen.app.elm.update
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.feature.health.platform.HealthSync
import io.github.alexanderop.eisen.feature.workout.platform.Cues
import io.github.alexanderop.eisen.feature.workout.platform.RestSystem
import io.github.alexanderop.eisen.feature.timer.platform.TimerSounds
import io.github.alexanderop.eisen.feature.timer.platform.TimerSystem
import io.github.alexanderop.eisen.feature.home.platform.HomeSurfaces
import io.github.alexanderop.eisen.feature.food.DishAi
import io.github.alexanderop.eisen.feature.food.platform.DishReader
import io.github.alexanderop.eisen.feature.food.Online
import io.github.alexanderop.eisen.feature.food.platform.FoodRequests
import io.github.alexanderop.eisen.feature.food.platform.OpenFoodFactsClient
import java.time.ZoneId
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import java.util.UUID
import kotlin.random.Random

/**
 * The runtime of The Elm Architecture, and the only impure part of the app's logic:
 *
 * ```
 * Msg ──► update(msg, model, env) ──► Model ──► view(model, dispatch)
 *                                 └─► Cmds  ──► adapters (file, alarms, cues, Health Connect, widget, UI)
 * subscriptions(model) ──► Subs ──► sources that send Msgs (the rest, hold and interval timer clocks)
 * ```
 *
 * It holds the [model] as Compose state, runs [update] for every Msg passed to [dispatch], carries
 * out the Cmds through small adapters and starts or stops the [Sub]s that [subscriptions] asks for.
 * The adapters only do what a Cmd says: an `if` that decides behaviour belongs in `update`.
 *
 * What lives where in a screen:
 * - In the [Model]: everything that decides behaviour or has to survive (the saved data, the workout,
 *   the rest, what Undo can bring back, which tab and whether the workout shows).
 * - In `remember` / `rememberSaveable`: what is only presentation. A scroll position, an animation,
 *   the text being typed before it is sent, a sheet whose opening has no other consequence.
 *
 * Screens never read this object. `MainActivity` passes them the model (or the part they need) and
 * [dispatch]. Entry points without a screen (the rest alarms, the countdown service, the widget,
 * the launcher shortcuts) use [afterOpen] for a cold start.
 */
object Eisen {
    /** The current model. Only [dispatch] changes it, always on the main thread. */
    var model: Model by mutableStateOf(Model(freshState()))
        private set

    private val events = Channel<UiEvent>(capacity = 64, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /**
     * One-shot UI work the activity carries out: haptics, permission dialogs, the share sheet.
     * Snackbars are not here: [snackbars] shows them, so they outlive a recreated activity.
     */
    val uiEvents: Flow<UiEvent> = events.receiveAsFlow()

    /** The app's one snackbar queue. `MainActivity` puts its host on screen. */
    lateinit var snackbars: Snackbars
        private set

    private lateinit var app: Context
    private val main = Handler(Looper.getMainLooper())
    private val queue = ArrayDeque<Msg>()
    private var running = false
    private val sources = mutableMapOf<Sub, () -> Unit>()

    /** The same function every time, so a composable that takes it is skipped when nothing else changed. */
    val dispatch: (Msg) -> Unit = { msg -> dispatch(msg) }

    private lateinit var radio: HeartRadio
    private lateinit var health: HealthSync

    /** The Open Food Facts jobs. The search job ends with its answer, the next search, or [syncSources]. */
    private lateinit var foodRequests: FoodRequests
    private lateinit var storage: Persistence
    private var opening: java.util.concurrent.Future<Result<Next>>? = null
    private val waiting = ArrayDeque<() -> Unit>()
    private lateinit var answer: (Msg) -> Unit
    private var savedNotice: UiEvent.Snackbar? = null
    internal val storageStatus get() = storage.status

    /** Activities can draw a loading screen. Events wait in their original order. */
    fun begin(context: Context) {
        if (::app.isInitialized) return
        app = context.applicationContext
        snackbars = Snackbars(app, dispatch)
        RestSystem.init(app)
        TimerSystem.init(app)
        answer = sessionDispatch()
        radio = HeartRadio(app, answer)
        health = HealthSync(app, answer)
        foodRequests = OpenFoodFactsClient.requests(app)
        open()
    }

    private var generation = 0L

    private fun sessionDispatch(): (Msg) -> Unit {
        val session = ++generation
        return { msg ->
            if (Looper.myLooper() === Looper.getMainLooper()) {
                if (session == generation) dispatch(msg)
            } else main.post { if (session == generation) dispatch(msg) }
        }
    }

    private fun open() {
        storage = Persistence(app)
        opening = storage.read(::finishOpening)
    }

    /** Receivers keep their pending result until startup finishes, without waiting on the main thread. */
    fun afterOpen(block: () -> Unit) {
        if (opening == null) block() else waiting.addLast(block)
    }

    private fun finishOpening() {
        val task = opening ?: return
        opening = null
        val result = task.get()
        storage.opened(result)
        val initial = result.getOrNull()
        if (initial != null) {
            model = initial.first.copy(heart = radio.saved())
            runCommands(initial.second)
            syncSources()
            drainQueue()
        }
        while (waiting.isNotEmpty()) waiting.removeFirst().invoke()
    }

    internal fun retryStorage() {
        if (storage.status is StorageStatus.ReadFailed) {
            storage.reopening()
            opening = storage.read(::finishOpening)
        } else storage.retry()
    }

    @androidx.annotation.VisibleForTesting
    internal fun awaitWrites() = storage.drain()

    @androidx.annotation.VisibleForTesting
    fun restart(context: Context) {
        if (::app.isInitialized) {
            storage.close()
            sources.values.forEach { it() }
            sources.clear()
            main.removeCallbacksAndMessages(null)
            TimerSystem.hide()
            radio.close()
            health.close()
            foodRequests.close()
            snackbars.close()
            savedNotice = null
            while (events.tryReceive().isSuccess) Unit
        }
        queue.clear()
        waiting.clear()
        app = context.applicationContext
        snackbars = Snackbars(app, dispatch)
        RestSystem.init(app)
        TimerSystem.init(app)
        answer = sessionDispatch()
        radio = HeartRadio(app, answer)
        health = HealthSync(app, answer)
        foodRequests = OpenFoodFactsClient.requests(app)
        open()
        finishOpening()
    }

    /**
     * Runs [update] for [msg]. May be called from any thread: it hops to the main thread, and Msgs
     * are taken one after the other in the order they arrive. On the main thread it runs at once,
     * so the model is new when this returns, unless it was called from inside another update's Cmds;
     * then it runs right after that one.
     */
    fun dispatch(msg: Msg) {
        if (Looper.myLooper() !== Looper.getMainLooper()) {
            main.post { dispatch(msg) }
            return
        }
        queue.addLast(msg)
        if (opening == null && storage.status !is StorageStatus.ReadFailed) drainQueue()
    }

    private fun drainQueue() {
        if (running) return
        running = true
        try {
            while (true) {
                val next = queue.removeFirstOrNull() ?: break
                val now = System.currentTimeMillis()
                val env = Env(now, newSeed = { Random.nextInt(0, Int.MAX_VALUE) }, zone = ZoneId.systemDefault(), epoch = storage.epoch(now), newId = ::newId)
                val (updated, cmds) = update(next, model, env)
                model = updated
                runCommands(cmds)
                syncSources()
            }
        } finally {
            running = false
        }
    }

    private fun newId(): String = UUID.randomUUID().toString()

    private fun runCommands(commands: List<Cmd>) {
        storage.save(commands) {
            savedNotice?.let(snackbars::show)
            savedNotice = null
        }
        commands.forEach(::execute)
    }

    private fun execute(cmd: Cmd) {
        val dispatch = answer
        // One failing adapter must not take the others, or the app, down with it.
        runCatching {
            when (cmd) {
                is Cmd.Save, is Cmd.SaveTimer, is Cmd.SaveDraft, is Cmd.SavePlate -> Unit // One batch in runCommands.
                is Cmd.SaveRest -> Prefs.saveRest(app, cmd.rest)
                is Cmd.ScheduleHabitReminder -> io.github.alexanderop.eisen.feature.habits.platform.HabitSystem.schedule(app, cmd.at)
                is Cmd.NotifyHabits -> io.github.alexanderop.eisen.feature.habits.platform.HabitSystem.notify(app, cmd.names)
                is Cmd.ScheduleRestAlarms -> {
                    val clock = model.state.trainingEpoch ?: storage.epoch(System.currentTimeMillis())
                    RestSystem.schedule(cmd.tenAt?.let { clock.deadline(WallTime(it)) }, clock.deadline(WallTime(cmd.overAt)))
                }
                Cmd.CancelRestAlarms -> RestSystem.cancelAlarms()
                is Cmd.ShowRestCountdown -> RestSystem.showCountdown(cmd.notice)
                Cmd.HideRestCountdown -> RestSystem.hideCountdown()
                is Cmd.ShowRestOver -> RestSystem.showOver(cmd.notice)
                Cmd.HideRestOver -> RestSystem.hideOver()
                is Cmd.PlayCue -> Cues.play(app, cmd.cue)
                is Cmd.Vibrate -> Cues.vibrate(app, cmd.pattern)
                is Cmd.Beep -> Cues.beep(cmd.times)
                is Cmd.After -> main.postDelayed({ dispatch(cmd.msg) }, cmd.millis)
                Cmd.MarkNotificationsAsked -> Prefs.markNotificationsAsked(app)
                is Cmd.SaveStepsEnabled -> Prefs.saveStepsEnabled(app, cmd.enabled)
                is Cmd.SaveHealthEnabled -> Prefs.saveHealthEnabled(app, cmd.enabled)
                is Cmd.Health -> health.run(cmd.job)
                is Cmd.RefreshHomeSurfaces -> HomeSurfaces.refresh(app, cmd)
                is Cmd.ReadBackup -> Backups.read(app, cmd.uri) { dispatch(Msg.Data.BackupRead(it, cmd.id)) }
                is Cmd.WriteBackup -> Backups.write(app, cmd.uri, cmd.state) { dispatch(Msg.Data.BackupWritten(it)) }
                is Cmd.ScheduleTimer -> TimerSystem.schedule(cmd)
                is Cmd.ShowTimer -> TimerSystem.show(cmd.notice)
                Cmd.HideTimer -> TimerSystem.hide()
                is Cmd.PlayTimerSound -> TimerSounds.play(app, cmd.sound, cmd.fallback)
                is Cmd.PlayTimerSounds -> TimerSounds.playAll(app, cmd.sounds.map { it.at to it.sound }, cmd.fallback)
                is Cmd.SaveTimerPage -> Prefs.saveTimerPage(app, cmd.page)
                is Cmd.ProductDetails -> foodRequests.details(cmd.barcode, cmd.online) {
                    dispatch(Msg.Food.ProductDetails(cmd.barcode, cmd.online, it))
                }
                is Cmd.LookUpProduct -> foodRequests.product(cmd.barcode) { dispatch(Msg.Food.Looked(cmd.barcode, it)) }
                is Cmd.SearchFoods -> foodRequests.search(cmd.request, cmd.query) { dispatch(Msg.Food.Searched(cmd.request, it)) }
                Cmd.CheckDishAi -> DishReader.check(app) { dispatch(Msg.Food.DishAiChecked(it)) }
                Cmd.DownloadDishAi -> DishReader.download { ready -> dispatch(if (ready) Msg.Food.DishAiChecked(DishAi.READY) else Msg.Food.DishAiDownloadFailed) }
                // Listed one by one, so a new UiEvent does not compile until it says where it goes.
                is Cmd.Ui -> when (val event = cmd.event) {
                    is UiEvent.Snackbar -> if (event.afterSave && storage.status != StorageStatus.SAVED) {
                        savedNotice = event
                    } else snackbars.show(event)
                    is UiEvent.DismissSnackbar -> snackbars.dismiss(event.tag)
                    is UiEvent.Haptic,
                    UiEvent.RequestNotificationPermission,
                    UiEvent.RequestHealthPermission,
                    is UiEvent.RequestStepsPermission,
                    is UiEvent.RequestImportPermission,
                    is UiEvent.ShareBackup,
                    is UiEvent.CopyText,
                    is UiEvent.ShareText,
                    UiEvent.ScanBarcode,
                    is UiEvent.TakePhoto,
                    -> events.trySend(event)
                }
            }
        }.onFailure { Log.w("Eisen", "Command failed: ${cmd::class.simpleName}", it) }
    }

    /** Starts the sources the model asks for and stops the ones it no longer does. */
    private fun syncSources() {
        // The one search job lives while the model waits for its request: a new query, a closed add screen or an
        // answer cancels it (see FoodRequests).
        foodRequests.keep((model.food.add?.online as? Online.Searching)?.request)
        radio.sync(model)
        val wanted = subscriptions(model)
        val gone = sources.keys - wanted
        for (sub in gone) sources.remove(sub)?.invoke()
        for (sub in wanted - sources.keys) sources[sub] = start(sub)
    }

    /** Starts [sub] and returns what stops it. */
    private fun start(sub: Sub): () -> Unit = when (sub) {
        is Sub.WorkoutClock -> everySecond(sub.startedAt, Msg.App.WorkoutTick)
        is Sub.LiveClock -> everySecond(sub.anchor, Msg.Live.Tick)
        is Sub.RestClock -> everySecond(sub.endsAt, Msg.Rest.Tick)
        is Sub.HoldClock -> everySecond(sub.startsAt, Msg.Hold.Tick)
        is Sub.TimerClock -> everySecond(sub.anchor, Msg.Timer.Tick, sub.every)
        is Sub.TimerCue -> once(sub.at, Msg.Timer.Tick)
        is Sub.TodayAt -> once(sub.at, Msg.Home.Refresh)
        is Sub.Midnight -> once(sub.at, Msg.Food.DailyTime)
        is Sub.DailyClock -> once(sub.at, Msg.Food.DailyTime)
    }

    /** Sends [msg] once at [at] on the wall clock, a few milliseconds late. Returns what stops it. */
    private fun once(at: Long, msg: Msg): () -> Unit {
        val tick = Runnable { dispatch(msg) }
        main.postDelayed(tick, maxOf(0, at - System.currentTimeMillis()) + 5)
        return { main.removeCallbacks(tick) }
    }

    /** Sends [msg] each time a whole second (or [every] milliseconds) counted from [anchor] passes. Returns what stops it. */
    private fun everySecond(anchor: Long, msg: Msg, every: Long = 1000): () -> Unit {
        var cancelled = false
        val tick = object : Runnable {
            override fun run() {
                dispatch(msg)
                if (!cancelled) main.postDelayed(this, untilNextSecond(anchor, every))
            }
        }
        main.postDelayed(tick, untilNextSecond(anchor, every))
        return {
            cancelled = true
            main.removeCallbacks(tick)
        }
    }

    /**
     * Time to the next whole second (or [every] milliseconds) counted from [anchor], when the shown seconds change.
     * A few milliseconds late, so the tick lands just after the change and not just before it.
     */
    private fun untilNextSecond(anchor: Long, every: Long = 1000): Long = Math.floorMod(anchor - System.currentTimeMillis(), every) + 5
}
