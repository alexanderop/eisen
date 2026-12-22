package io.github.alexanderop.eisen.app.runtime

import io.github.alexanderop.eisen.app.elm.Cmd
import io.github.alexanderop.eisen.app.elm.decodeDrafts
import io.github.alexanderop.eisen.app.elm.decodePlate
import io.github.alexanderop.eisen.app.elm.encodeDrafts
import io.github.alexanderop.eisen.app.elm.encodePlate
import io.github.alexanderop.eisen.app.state.Loaded
import io.github.alexanderop.eisen.app.state.StateJson
import io.github.alexanderop.eisen.app.state.encodeState
import io.github.alexanderop.eisen.app.state.loadState
import io.github.alexanderop.eisen.feature.timer.TimerRun
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.StandardCopyOption

internal enum class ReadProblem { DAMAGED, NEWER_VERSION, STORAGE }

internal class StateReadFailure(val problem: ReadProblem) : IllegalStateException("Cannot read saved state: $problem")

private const val STATE = "eisen.json"
private const val RUN = "timer-run.json"
private const val PLATE = "plate.json"
private const val DRAFT = "wod-draft.json"
private val names = setOf(STATE, RUN, PLATE, DRAFT)

private fun File.readIfPresent(): String? = try {
    Files.newBufferedReader(toPath()).use { it.readText() }
} catch (_: NoSuchFileException) {
    null
}

private fun File.stage(text: String) {
    FileOutputStream(this).use { out ->
        out.write(text.toByteArray())
        out.fd.sync()
    }
}

private fun File.install(target: File) {
    Files.move(toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
}

/**
 * Single writer. A batch that changes multiple files stages every replacement before publishing
 * the commit marker. Until then all old files are intact. Once committed, replay is idempotent:
 * a missing staged file means its atomic move already completed. Never reuse a stage before replay.
 */
internal class LocalFiles(private val directory: File) {
    private val marker = File(directory, "pending-commit")
    private fun file(name: String) = File(directory, name)
    private fun stage(name: String) = file("$name.tmp")

    fun recover() {
        val actions = marker.readIfPresent()?.lines() ?: return
        for (action in actions) {
            val name = action.drop(1)
            check(name in names)
            when (action.first()) {
                '-' -> Files.deleteIfExists(file(name).toPath())
                '+' -> if (!Files.notExists(stage(name).toPath())) stage(name).install(file(name))
                else -> error("Invalid commit marker")
            }
        }
        Files.delete(marker.toPath())
    }

    fun state() = file(STATE).readIfPresent()?.let { text ->
        when (val loaded = loadState(text)) {
            is Loaded.Ok -> loaded.state
            is Loaded.TooNew -> throw StateReadFailure(ReadProblem.NEWER_VERSION)
            is Loaded.Broken, Loaded.NotJson, Loaded.NotEisen -> throw StateReadFailure(ReadProblem.DAMAGED)
        }
    }

    fun timer() = file(RUN).readIfPresent()?.let { StateJson.decodeFromString(TimerRun.serializer(), it) }
        ?.let { run -> run.copy(heart = run.heart?.takeIf { it.points.isNotEmpty() && it.valid() }) }
    fun drafts() = file(DRAFT).readIfPresent()?.let(::decodeDrafts).orEmpty()
    fun plate() = file(PLATE).readIfPresent()?.let(::decodePlate).orEmpty()

    fun write(commands: List<Cmd>) {
        recover()
        val changes = mutableMapOf<String, String?>()
        for (cmd in commands) when (cmd) {
            is Cmd.Save -> changes[STATE] = encodeState(cmd.state)
            is Cmd.SaveTimer -> changes[RUN] = cmd.run?.let { StateJson.encodeToString(TimerRun.serializer(), it) }
            is Cmd.SavePlate -> changes[PLATE] = encodePlate(cmd.plate)
            is Cmd.SaveDraft -> changes[DRAFT] = encodeDrafts(cmd.drafts)
            else -> Unit
        }
        if (changes.isEmpty()) return
        for ((name, value) in changes) if (value != null) stage(name).stage(value)
        if (changes.size == 1) {
            val (name, value) = changes.entries.single()
            if (value == null) Files.deleteIfExists(file(name).toPath()) else stage(name).install(file(name))
            return
        }
        val manifest = changes.entries.joinToString("\n") { (name, text) -> if (text == null) "-$name" else "+$name" }
        stage(marker.name).stage(manifest)
        stage(marker.name).install(marker)
        recover()
    }
}
