package io.github.alexanderop.eisen.app.runtime

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.app.state.Loaded
import io.github.alexanderop.eisen.app.state.StateJson
import io.github.alexanderop.eisen.feature.timer.TimerRun
import io.github.alexanderop.eisen.app.state.loadState
import io.github.alexanderop.eisen.app.elm.RestState
import io.github.alexanderop.eisen.app.elm.TimerPage
import io.github.alexanderop.eisen.app.elm.WodDraft
import io.github.alexanderop.eisen.app.elm.decodeDrafts
import io.github.alexanderop.eisen.app.elm.encodeDrafts
import io.github.alexanderop.eisen.app.elm.decodePlate
import io.github.alexanderop.eisen.app.elm.encodePlate
import io.github.alexanderop.eisen.feature.food.PlateItem
import io.github.alexanderop.eisen.app.state.encodeState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors

/**
 * Replaces this file with [text]: written next to it, flushed to the disk and renamed, so neither a crash
 * mid-write nor a power cut right after the rename can leave half a file or an empty one.
 */
private fun File.replaceWith(text: String) {
    val draft = File(parentFile, "$name.tmp")
    FileOutputStream(draft).use { out ->
        out.write(text.toByteArray())
        out.fd.sync()
    }
    if (!draft.renameTo(this)) writeText(text)
}

/** The state file in the app's private storage. The same JSON the PWA exports. */
internal object StateFile {
    private const val NAME = "eisen.json"
    private val writer = Executors.newSingleThreadExecutor()

    private const val UNREADABLE = "eisen.unreadable.json"

    /**
     * Null when there is no file yet or it cannot be read. What then happens is `init`'s business:
     * it starts fresh and the next write goes over this file, so what it held is kept beside it.
     */
    fun read(context: Context): AppState? {
        val text = runCatching { File(context.filesDir, NAME).readText() }.getOrNull()?.takeIf { it.isNotBlank() } ?: return null
        return when (val loaded = loadState(text)) {
            is Loaded.Ok -> loaded.state
            else -> {
                runCatching {
                    val copy = File(context.filesDir, UNREADABLE)
                    // An earlier unreadable file is kept under its date, never written over.
                    if (copy.exists() && copy.readText() != text) copy.renameTo(File(context.filesDir, "eisen.unreadable.${copy.lastModified()}.json"))
                    copy.writeText(text)
                }
                null
            }
        }
    }

    /** Off the main thread, one write after the other, so the newest state is the one that stays. */
    fun write(context: Context, state: AppState) {
        val target = File(context.filesDir, NAME)
        writer.execute {
            runCatching { target.replaceWith(encodeState(state)) }
        }
    }
}

/**
 * The running interval timer, in a small file next to the state. Not part of the state or of backups:
 * it only brings a run back after the process ended.
 */
internal object TimerFile {
    private const val NAME = "timer-run.json"
    private val writer = Executors.newSingleThreadExecutor()

    fun read(context: Context): TimerRun? =
        runCatching { StateJson.decodeFromString(TimerRun.serializer(), File(context.filesDir, NAME).readText()) }.getOrNull()

    /** Off the main thread, in order. Null deletes the file. */
    fun write(context: Context, run: TimerRun?) {
        val target = File(context.filesDir, NAME)
        writer.execute {
            runCatching {
                if (run == null) {
                    target.delete()
                } else {
                    target.replaceWith(StateJson.encodeToString(TimerRun.serializer(), run))
                }
            }
        }
    }
}

/**
 * The WOD builder's drafts, in a small file next to the state, so a draft survives the end of the
 * process. Not part of the state or of backups. Its shape is in `encodeDrafts`.
 */
internal object DraftFile {
    private const val NAME = "wod-draft.json"
    private val writer = Executors.newSingleThreadExecutor()

    fun read(context: Context): List<WodDraft> =
        runCatching { decodeDrafts(File(context.filesDir, NAME).readText()) }.getOrDefault(emptyList())

    /** Off the main thread, in order. No drafts deletes the file. */
    fun write(context: Context, drafts: List<WodDraft>) {
        val target = File(context.filesDir, NAME)
        writer.execute {
            runCatching {
                val text = encodeDrafts(drafts)
                if (text == null) {
                    target.delete()
                } else {
                    target.replaceWith(text)
                }
            }
        }
    }
}

/**
 * What is on the plate of the add screen, in a small file next to the state, so it survives the end of the process.
 * Not part of the state or of backups. Its shape is in `encodePlate`.
 */
internal object PlateFile {
    private const val NAME = "plate.json"
    private val writer = Executors.newSingleThreadExecutor()

    fun read(context: Context): List<PlateItem> =
        runCatching { decodePlate(File(context.filesDir, NAME).readText()) }.getOrDefault(emptyList())

    /** Off the main thread, in order. An empty plate deletes the file. */
    fun write(context: Context, plate: List<PlateItem>) {
        val target = File(context.filesDir, NAME)
        writer.execute {
            runCatching {
                val text = encodePlate(plate)
                if (text == null) {
                    target.delete()
                } else {
                    target.replaceWith(text)
                }
            }
        }
    }
}

/**
 * Android-only preferences. Their names and keys are the ones earlier versions used, so an update
 * keeps a running rest, the Health Connect switch and the "asked for notifications" mark.
 */
internal object Prefs {
    private const val REST = "rest"
    private const val HEALTH = "health_connect"
    private const val HEALTH_ENABLED = "sync_enabled"
    private const val WORKOUT = "workout_screen"
    private const val ASKED_NOTIFICATIONS = "askedNotifications"
    private const val TIMER = "timer_tab"
    private const val TIMER_PAGE = "page"

    fun rest(context: Context): RestState? {
        val prefs = context.getSharedPreferences(REST, Context.MODE_PRIVATE)
        val endsAt = prefs.getLong("endsAt", 0)
        if (endsAt <= 0) return null
        // The set that started it: added after build 19, so a rest kept by that build has neither.
        val set = prefs.getInt("set", -1).takeIf { it >= 0 }
        val exercise = prefs.getString("exercise", null)?.takeIf { set != null }
        return RestState(prefs.getLong("startedAt", 0), endsAt, prefs.getString("note", "") ?: "", exercise, set.takeIf { exercise != null })
    }

    fun saveRest(context: Context, rest: RestState?) = context.getSharedPreferences(REST, Context.MODE_PRIVATE).edit {
        if (rest == null) {
            clear()
        } else {
            putLong("startedAt", rest.startedAt).putLong("endsAt", rest.endsAt).putString("note", rest.note)
            if (rest.exerciseId != null && rest.set != null) putString("exercise", rest.exerciseId).putInt("set", rest.set) else remove("exercise").remove("set")
        }
    }

    fun healthEnabled(context: Context): Boolean =
        context.getSharedPreferences(HEALTH, Context.MODE_PRIVATE).getBoolean(HEALTH_ENABLED, false)

    fun saveHealthEnabled(context: Context, enabled: Boolean) =
        context.getSharedPreferences(HEALTH, Context.MODE_PRIVATE).edit { putBoolean(HEALTH_ENABLED, enabled) }

    fun notificationsAsked(context: Context): Boolean =
        context.getSharedPreferences(WORKOUT, Context.MODE_PRIVATE).getBoolean(ASKED_NOTIFICATIONS, false)

    fun markNotificationsAsked(context: Context) =
        context.getSharedPreferences(WORKOUT, Context.MODE_PRIVATE).edit { putBoolean(ASKED_NOTIFICATIONS, true) }

    fun timerPage(context: Context): TimerPage {
        val name = context.getSharedPreferences(TIMER, Context.MODE_PRIVATE).getString(TIMER_PAGE, null)
        return TimerPage.entries.firstOrNull { it.name == name } ?: TimerPage.WODS
    }

    fun saveTimerPage(context: Context, page: TimerPage) =
        context.getSharedPreferences(TIMER, Context.MODE_PRIVATE).edit { putString(TIMER_PAGE, page.name) }

    fun notificationsGranted(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
}

/** Reading and writing backup files the lifter picked, off the main thread. */
internal object Backups {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun read(context: Context, uri: String, done: (String?) -> Unit) {
        scope.launch {
            done(runCatching { context.contentResolver.openInputStream(Uri.parse(uri))?.use { it.readBytes().decodeToString() } }.getOrNull())
        }
    }

    fun write(context: Context, uri: String, json: String, done: (Boolean) -> Unit) {
        scope.launch {
            // "wt" empties the file first, so a shorter backup over an old one leaves no tail behind.
            done(runCatching { context.contentResolver.openOutputStream(Uri.parse(uri), "wt")?.use { it.write(json.toByteArray()) } != null }.getOrDefault(false))
        }
    }
}
