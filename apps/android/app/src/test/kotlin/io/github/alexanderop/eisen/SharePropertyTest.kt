package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.share.SharedExercise
import io.github.alexanderop.eisen.feature.share.SharedWorkout
import io.github.alexanderop.eisen.feature.share.decodeShared
import io.github.alexanderop.eisen.feature.share.encodeShared
import io.github.alexanderop.eisen.feature.workout.MAX_HELD_SECONDS
import io.github.alexanderop.eisen.feature.workout.MAX_HOLD_SECONDS
import io.github.alexanderop.eisen.feature.workout.MAX_REPS
import io.github.alexanderop.eisen.feature.workout.MAX_SETS
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.boolean
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.enum
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.long
import io.kotest.property.arbitrary.map
import io.kotest.property.arbitrary.orNull
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Any workout within the limits of a link comes back out of it. ShareTest holds the format against the PWA's own links. */
class SharePropertyTest {
    private val config = PropTestConfig(seed = 20261231L, iterations = 1_000)

    // What JSON escapes, what UTF-8 needs several bytes for, and spaces that only some trims remove.
    private val names = Arb.list(Arb.element("a", "Ü", "💪", "\"", "\\", "/", "\n", "\t", "\u0001", " ", "﻿", " ", "<", "#", "0"), 0..39)
        .map { "S" + it.joinToString("") }

    private val exercises = arbitrary {
        val timed = Arb.boolean().bind()
        SharedExercise(
            name = names.bind(),
            bodyweight = Arb.boolean().bind(),
            weight = Arb.int(0..1_000_000).bind() / 100.0,
            targetReps = Arb.int(1..(if (timed) MAX_HOLD_SECONDS else MAX_REPS)).orNull().bind(),
            sets = Arb.list(Arb.int(0..(if (timed) MAX_HELD_SECONDS else 999)).orNull(), 1..MAX_SETS).bind(),
            record = Arb.boolean().bind(),
            timed = timed,
        )
    }

    private val workouts = arbitrary {
        SharedWorkout(
            name = names.bind(),
            unit = Arb.enum<WeightUnit>().bind(),
            startedAt = Arb.long(0L..100_000_000L).bind() * 60_000,
            minutes = Arb.long(1L..100_000L).orNull().bind(),
            exercises = Arb.list(exercises, 1..40).bind(),
        )
    }

    @Test fun `any workout survives the trip through a link`() = runBlocking<Unit> {
        checkAll(config, workouts) { workout ->
            val code = encodeShared(workout)
            assertTrue(code, code.all { it.isLetterOrDigit() || it == '-' || it == '_' })
            assertEquals(workout, decodeShared(code))
        }
    }
}
