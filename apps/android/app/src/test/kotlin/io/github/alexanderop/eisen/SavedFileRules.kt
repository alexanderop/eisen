package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.Cmd
import io.github.alexanderop.eisen.app.elm.decodeDrafts
import io.github.alexanderop.eisen.app.elm.decodePlate
import io.github.alexanderop.eisen.app.elm.encodeDrafts
import io.github.alexanderop.eisen.app.elm.encodePlate
import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.app.state.Loaded
import io.github.alexanderop.eisen.app.state.StateJson
import io.github.alexanderop.eisen.app.state.encodeState
import io.github.alexanderop.eisen.app.state.loadState
import io.github.alexanderop.eisen.feature.share.decodeShared
import io.github.alexanderop.eisen.feature.share.encodeShared
import io.github.alexanderop.eisen.feature.share.toShared
import io.github.alexanderop.eisen.feature.timer.TimerRun
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull

/**
 * What a walk writes comes back the same after a restart. Loading drops or corrects what is outside its limits
 * without a word, so an update that lets such a value through loses the lifter's data on the next start.
 */
fun checkSavedFiles(before: Step, after: Step, where: String) {
    for (cmd in after.cmds) when (cmd) {
        is Cmd.Save -> assertReloads(cmd.state, where)
        is Cmd.SaveTimer -> cmd.run?.let {
            assertEquals("$where: the timer came back different", it, StateJson.decodeFromString(TimerRun.serializer(), StateJson.encodeToString(TimerRun.serializer(), it)))
        }
        is Cmd.SavePlate -> encodePlate(cmd.plate)?.let { assertEquals("$where: the plate came back different", cmd.plate, decodePlate(it)) }
        is Cmd.SaveDraft -> encodeDrafts(cmd.drafts)?.let { assertEquals("$where: the drafts came back different", cmd.drafts, decodeDrafts(it)) }
        else -> Unit
    }
    if (after.state.history === before.state.history) return
    val old = before.state.history.toSet()
    for (workout in after.state.history) {
        if (workout in old) continue
        val shared = toShared(workout)
        if (shared.exercises.isNotEmpty()) assertNotNull("$where: the link of \"${workout.name}\" does not open", decodeShared(encodeShared(shared)))
    }
}

private fun assertReloads(state: AppState, where: String) {
    val text = encodeState(state)
    val loaded = loadState(text)
    if (loaded == Loaded.Ok(state)) return
    if (loaded !is Loaded.Ok) throw AssertionError("$where: the saved state does not load: $loaded")
    // The whole state is thousands of characters: name only the parts that changed.
    val saved = StateJson.encodeToJsonElement(AppState.serializer(), state) as Map<*, *>
    val back = StateJson.encodeToJsonElement(AppState.serializer(), loaded.state) as Map<*, *>
    val parts = saved.keys.filter { saved[it] != back[it] }.joinToString("\n") { "$it\n  saved:  ${saved[it]}\n  loaded: ${back[it]}" }
    throw AssertionError("$where: the state came back different: ${parts.ifEmpty { "only in what the JSON does not show" }}")
}
