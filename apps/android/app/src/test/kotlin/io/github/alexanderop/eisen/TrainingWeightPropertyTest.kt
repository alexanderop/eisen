package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.state.Loaded
import io.github.alexanderop.eisen.app.state.encodeState
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.app.state.loadState
import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.core.MAX_WEIGHT
import io.github.alexanderop.eisen.core.NumberEntry
import io.github.alexanderop.eisen.core.NumberEntryEvent
import io.github.alexanderop.eisen.core.TYPED_WEIGHT_SNAP
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.core.formatNumber
import io.github.alexanderop.eisen.core.numberEntryAfter
import io.github.alexanderop.eisen.core.stepFor
import io.github.alexanderop.eisen.core.typedValue
import io.github.alexanderop.eisen.feature.workout.weightAt
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.boolean
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.int
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class TrainingWeightPropertyTest {
    private val config = PropTestConfig(seed = 20270102L, iterations = 600)
    private val hundredths = Arb.int(-200_000..300_000)

    // Generate decimal strings independently of formatNumber and the production rounding code.
    private fun decimal(cents: Int) = BigDecimal.valueOf(cents.toLong(), 2).toPlainString()

    @Test fun `typed weights preserve every representable cent within equipment limits`() = runBlocking<Unit> {
        checkAll(config, hundredths) { cents ->
            for (equipment in Equipment.entries) for (unit in WeightUnit.entries) {
                val min = if (equipment == Equipment.BODYWEIGHT) 0.0 else stepFor(equipment, unit)
                val expected = (cents / 100.0).coerceIn(min, MAX_WEIGHT)
                val text = decimal(cents)
                val value = requireNotNull(typedValue(text, min, MAX_WEIGHT, TYPED_WEIGHT_SNAP))
                assertEquals(expected, value, 0.0)
                assertEquals(value, typedValue(text.replace('.', ','), min, MAX_WEIGHT, TYPED_WEIGHT_SNAP)!!, 0.0)
                assertEquals(value, typedValue(formatNumber(value), min, MAX_WEIGHT, TYPED_WEIGHT_SNAP)!!, 0.0)
            }
        }
    }

    @Test fun `typing and finishing keep the new weight or restore the original after invalid input`() = runBlocking<Unit> {
        checkAll(config, Arb.int(500..200_000), hundredths, Arb.boolean()) { beforeCents, cents, comma ->
            val before = beforeCents / 100.0
            val min = 2.5
            val target = (cents / 100.0).coerceIn(min, MAX_WEIGHT)
            val text = decimal(cents).let { if (comma) it.replace('.', ',') else it }
            fun advance(entry: NumberEntry, event: NumberEntryEvent, latest: Double) =
                numberEntryAfter(entry, event, latest, min, MAX_WEIGHT, TYPED_WEIGHT_SNAP)
            val opened = advance(NumberEntry.Showing, NumberEntryEvent.Start(before, decimal(beforeCents)), before)
            val typed = advance(opened.entry, NumberEntryEvent.Type(text), before)
            val latest = typed.send ?: before
            assertEquals(target, latest, 0.0)
            val finished = advance(typed.entry, NumberEntryEvent.Finish, latest)
            assertEquals(NumberEntry.Showing, finished.entry)
            assertNull(finished.send)
            assertNull(advance(finished.entry, NumberEntryEvent.Finish, latest).send)
            val invalid = advance(typed.entry, NumberEntryEvent.Type(text + "x"), latest)
            assertNull(invalid.send)
            val restored = advance(invalid.entry, NumberEntryEvent.Finish, latest)
            assertEquals(NumberEntry.Showing, restored.entry)
            assertEquals(before, restored.send ?: latest, 0.0)
        }
    }

    @Test fun `manually entered working and per set loads survive the real log action and backup`() = runBlocking<Unit> {
        checkAll(PropTestConfig(seed = 20270103L, iterations = 300), Arb.element(*WeightUnit.entries.toTypedArray()), Arb.int(500..200_000), Arb.int(500..200_000), Arb.boolean()) { unit, firstCents, secondCents, remaining ->
            val start = started(freshState(unit))
            val exercise = start.workout.exercises.first()
            val min = stepFor(exercise.equipment, unit)
            val first = firstCents / 100.0
            val second = secondCents / 100.0
            fun weight(cents: Int) = requireNotNull(typedValue(decimal(cents), min, MAX_WEIGHT, TYPED_WEIGHT_SNAP))
            val one = start.send(Msg.WorkoutScreen.LogSet(exercise.id, 0, 8, weight(firstCents), true))
            val two = one.send(Msg.WorkoutScreen.LogSet(exercise.id, 1, 7, weight(secondCents), remaining), now = LATER + 1_000)
            val log = two.state.active!!.exercises.first()
            assertEquals(first, log.weightAt(0), 0.0)
            assertEquals(second, log.weightAt(1), 0.0)
            assertEquals(8, log.sets[0])
            assertEquals(7, log.sets[1])
            assertEquals(if (remaining) second else first, log.weightAt(2), 0.0)
            assertEquals(Loaded.Ok(two.state), loadState(encodeState(two.state)))
        }
    }
}
