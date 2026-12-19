package io.github.alexanderop.eisen.app.runtime

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.net.toUri
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.app.state.Loaded
import io.github.alexanderop.eisen.app.state.backupJson
import io.github.alexanderop.eisen.app.state.loadState
import io.github.alexanderop.eisen.app.elm.RestState
import io.github.alexanderop.eisen.app.elm.TimerPage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.InputStream
import java.io.ByteArrayOutputStream

/**
 * Android-only preferences. Their names and keys are the ones earlier versions used, so an update
 * keeps a running rest, the Health Connect switch and the "asked for notifications" mark.
 */
internal object Prefs {
    private const val REST = "rest"
    private const val HEALTH = "health_connect"
    private const val HEALTH_ENABLED = "sync_enabled"
    private const val STEPS_ENABLED = "read_steps"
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

    fun stepsEnabled(context: Context): Boolean =
        context.getSharedPreferences(HEALTH, Context.MODE_PRIVATE).getBoolean(STEPS_ENABLED, false)

    fun saveStepsEnabled(context: Context, enabled: Boolean) =
        context.getSharedPreferences(HEALTH, Context.MODE_PRIVATE).edit { putBoolean(STEPS_ENABLED, enabled) }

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

    // Bound the bytes actually delivered. A document provider may not know the length.
    const val MAX_BYTES = 16 * 1024 * 1024

    fun decode(stream: InputStream, limit: Int = MAX_BYTES): Loaded {
        val bytes = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = stream.read(buffer, 0, minOf(buffer.size, limit - bytes.size() + 1))
            if (count < 0) break
            if (bytes.size() + count > limit) return Loaded.Broken("file exceeds the backup size limit")
            bytes.write(buffer, 0, count)
        }
        return loadState(bytes.toString("UTF-8"))
    }

    fun read(context: Context, uri: String, done: (Loaded) -> Unit) {
        scope.launch {
            val loaded = try {
                context.contentResolver.openInputStream(uri.toUri())?.use { decode(it) } ?: Loaded.NotJson
            } catch (_: Exception) {
                Loaded.NotJson
            }
            done(loaded)
        }
    }

    fun encode(state: AppState): ByteArray = backupJson(state).toByteArray().also { check(it.size <= MAX_BYTES) }

    fun write(context: Context, uri: String, state: AppState, done: (Boolean) -> Unit) {
        scope.launch {
            // "wt" empties the file first, so a shorter backup over an old one leaves no tail behind.
            done(runCatching {
                val bytes = encode(state)
                context.contentResolver.openOutputStream(uri.toUri(), "wt")?.use { it.write(bytes) } != null
            }.getOrDefault(false))
        }
    }
}
