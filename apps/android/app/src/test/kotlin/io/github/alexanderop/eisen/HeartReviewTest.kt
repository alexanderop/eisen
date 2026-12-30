package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.decodeState
import io.github.alexanderop.eisen.app.state.encodeState
import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.core.HeartTrace
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.core.second
import io.github.alexanderop.eisen.feature.workout.*
import org.junit.Assert.*
import org.junit.Test

class HeartReviewTest {
    private fun log(id: String, vararg at: Int?) = ExerciseLog(id, id, Equipment.BARBELL, 100.0, 5, at.map { 5 }, loggedAt = at.toList())

    /** Each second of the workout with the pulse [bpm] gives it. */
    private fun workout(end: Int, vararg logs: ExerciseLog, bpm: (Int) -> Int) = Workout(
        "w", "A", "A", WeightUnit.KG, startedAt = 0, finishedAt = end * 1000L, exercises = logs.toList(),
        heart = (0..end).fold(HeartTrace()) { trace, second -> trace.append(second.toLong(), bpm(second), false) },
    )

    /** Up two beats a second to [peak] ten seconds after the set at [at], then down one beat a second, never under 90. */
    private fun bout(second: Int, at: Int, peak: Int) = maxOf(90, if (second <= at + 10) peak - 2 * (at + 10 - second) else peak - (second - at - 10))

    @Test fun `each set has its peak and the time until the pulse was down`() {
        val review = heartReview(workout(600, log("squat", 100, 300), log("bench", 500)) { s ->
            maxOf(bout(s, 100, 150), bout(s, 300, 170), bout(s, 500, 130))
        }, 120)!!
        assertEquals(listOf(150, 170, 130), review.sets.map { it.peak })
        assertEquals(listOf(110, 310, 510), review.sets.map { it.peakAt })
        // 31 beats down from 150 to 119, plus the ten seconds it still climbed.
        assertEquals(listOf(Recovery(41), Recovery(61), Recovery(21)), review.sets.map { it.recovery })
        assertEquals("squat" to 1, review.hardest?.let { it.exercise to it.set })
        assertEquals("squat" to 1, review.slowest?.let { it.exercise to it.set })
        assertEquals(listOf(ExerciseSpan("squat", 0, 440), ExerciseSpan("bench", 440, 600)), review.spans)
        assertEquals(440..600, review.range("bench"))
        assertEquals("bench", review.exerciseAt(600))
    }

    @Test fun `a next set before the pulse is down says how low it came`() {
        val review = heartReview(workout(400, log("squat", 100, 170)) { s -> if (s <= 110) 150 else if (s <= 140) 150 - (s - 110) / 2 else 160 }, 120)!!
        assertEquals(Recovery(40, 135), review.sets.first().recovery)
        // The pulse stays at 160 until the workout ends.
        assertEquals(160, review.sets.last().recovery?.low)
    }

    @Test fun `a pulse that never rose needs no recovery`() {
        assertEquals(Recovery(0), heartReview(workout(300, log("squat", 100)) { 95 }, 120)!!.sets.single().recovery)
    }

    @Test fun `nothing is read across a lost signal`() {
        val full = workout(600, log("squat", 100, 300)) { s -> maxOf(bout(s, 100, 150), bout(s, 300, 170)) }
        fun without(lost: IntRange) = heartReview(full.copy(heart = full.heart!!.copy(points = full.heart!!.points.filter { it.second !in lost })), 120)!!
        without(120..130).sets.first().let { assertEquals(150, it.peak); assertNull(it.recovery) }
        without(90..105).sets.first().let { assertNull(it.peak); assertNull(it.recovery) }
        // A monitor that skips a few seconds is still connected.
        assertEquals(Recovery(41), without(120..123).sets.first().recovery)
    }

    @Test fun `sets ticked off in one go leave the pulse to the last one`() {
        val review = heartReview(workout(400, log("squat", 98, 99, 100)) { s -> bout(s, 100, 150) }, 120)!!
        assertEquals(listOf(null, null, 150), review.sets.map { it.peak })
        assertEquals(2, review.hardest?.set)
    }

    @Test fun `a superset keeps its two exercises apart`() {
        val review = heartReview(workout(500, log("a", 100, 300), log("b", 200, 400)) { s ->
            maxOf(bout(s, 100, 150), bout(s, 200, 130), bout(s, 300, 152), bout(s, 400, 131))
        }, 120)!!
        assertEquals(listOf("a", "b", "a", "b"), review.spans.map { it.exercise })
        assertEquals(152, review.peakOf("a")?.peak)
        assertEquals(131, review.peakOf("b")?.peak)
        assertEquals(0..350, review.range("a"))
    }

    @Test fun `no pulse or no times is no review`() {
        val timed = workout(200, log("squat", 100)) { 120 }
        assertNull(heartReview(timed.copy(heart = null), 120))
        assertNull(heartReview(timed.copy(exercises = timed.exercises.map { it.copy(loggedAt = emptyList()) }), 120))
        // Hand-edited times outside the workout are no times.
        assertNull(heartReview(timed.copy(exercises = timed.exercises.map { it.copy(loggedAt = listOf(-5)) }), 120))
    }

    @Test fun `the time of a set is kept when it is logged and goes with it`() {
        val once = started().send(WorkoutEvent.TapSet(0, 0), STARTED_AT + 90_000)
        assertEquals(listOf(90), once.workout.exercises[0].loggedAt)
        // A corrected count is the same set.
        val corrected = once.send(WorkoutEvent.CorrectReps(0, 0, 3), STARTED_AT + 120_000)
        assertEquals(listOf(90), corrected.workout.exercises[0].loggedAt)
        val third = corrected.send(WorkoutEvent.LogReps(0, 2, 5), STARTED_AT + 300_000)
        assertEquals(listOf(90, null, 300), third.workout.exercises[0].loggedAt)
        val cleared = third.send(Msg.WorkoutScreen.ClearSet(third.workout.exercises[0].id, 0), STARTED_AT + 310_000)
        assertEquals(listOf(null, null, 300), cleared.workout.exercises[0].loggedAt)
        val undo = cleared.uiEvents.filterIsInstance<UiEvent.Snackbar>().single { it.tag == "clear-set" }
        assertEquals(third.workout.exercises, cleared.send(requireNotNull(undo.onAction), STARTED_AT + 315_000).workout.exercises)
        assertEquals(third.workout.exercises, decodeState(encodeState(third.state))?.active?.exercises)
    }

    @Test fun `a load that changed keeps the times with their sets`() {
        val log = log("squat", 10, 20, 30).withSetWeight(1, 90.0)
        assertEquals(listOf(listOf(10), listOf(20), listOf(30)), log.loadRuns().map { it.loggedAt })
    }
}
