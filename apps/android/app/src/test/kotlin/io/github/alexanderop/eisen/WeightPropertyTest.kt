package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.state.Loaded
import io.github.alexanderop.eisen.app.state.encodeState
import io.github.alexanderop.eisen.app.state.loadState
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.food.WeightEntry
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.bind
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class WeightPropertyTest {
    private val now = Instant.parse("2026-11-26T12:00:00Z").toEpochMilli()
    private val config = PropTestConfig(seed = 20261126L, iterations = 300)

    private sealed interface Edit {
        data class Save(val day: String, val kg: Double) : Edit
        data class Cancel(val day: String, val kg: Double) : Edit
        data class Delete(val day: String) : Edit
        data object Undo : Edit
    }

    // Revisit a small calendar often. Each edit opens its own sheet so removing an
    // earlier edit during shrinking still leaves a meaningful sequence.
    private val edits = Arb.bind(
        Arb.element("2026-11-23", "2026-11-24", "2026-11-25"),
        Arb.int(2000..40000),
        Arb.int(0..4),
    ) { day, hundredths, action ->
        when (action) {
            0 -> Edit.Undo
            1 -> Edit.Delete(day)
            2 -> Edit.Cancel(day, hundredths / 100.0)
            else -> Edit.Save(day, hundredths / 100.0)
        }
    }

    @Test fun `the log agrees with a calendar after every edit and survives a backup`() = runBlocking<Unit> {
        checkAll(config, Arb.list(edits, 1..40)) { history ->
            var step = stepOf()
            val calendar = sortedMapOf<String, WeightEntry>()
            var deleted: WeightEntry? = null
            history.forEachIndexed { index, edit ->
                val time = now + index
                fun send(msg: Msg) { step = step.send(msg, now = time) }
                when (edit) {
                    is Edit.Save -> {
                        send(Msg.Weight.Open(edit.day))
                        send(Msg.Weight.SetValue(edit.kg))
                        send(Msg.Weight.Save)
                        if (calendar[edit.day]?.kg != edit.kg) {
                            calendar[edit.day] = WeightEntry(edit.day, edit.kg, time)
                        }
                    }
                    is Edit.Cancel -> {
                        send(Msg.Weight.Open(edit.day))
                        send(Msg.Weight.SetValue(edit.kg))
                        send(Msg.Weight.Close)
                    }
                    is Edit.Delete -> {
                        if (edit.day in calendar) {
                            send(Msg.Weight.Open(edit.day))
                            send(Msg.Weight.Delete)
                            deleted = calendar.remove(edit.day)
                        }
                    }
                    Edit.Undo -> {
                        send(Msg.Weight.UndoDelete)
                        deleted?.let { calendar.putIfAbsent(it.day, it) }
                        deleted = null
                    }
                }
                assertNull(step.model.weight.sheet)
                assertEquals("After $edit", calendar.values.toList(), step.state.weights)
            }
            assertEquals(Loaded.Ok(step.state), loadState(encodeState(step.state)))
        }
    }

    @Test fun `switching an open entry to pounds preserves its mass when saved`() = runBlocking<Unit> {
        checkAll(config, Arb.int(2000..40000)) { hundredths ->
            val kg = hundredths / 100.0
            val saved = stepOf().send(Msg.Weight.Open(), now)
                .send(Msg.Weight.SetValue(kg), now)
                .send(Msg.Settings.SetUnit(WeightUnit.LB), now)
                .send(Msg.Weight.Save, now)
            // The unit switch rounds to a tenth of a pound, storage to a gram.
            assertEquals(WeightUnit.LB, saved.state.settings.unit)
            assertEquals(kg, saved.state.weights.single().kg, 0.024)
        }
    }
}
