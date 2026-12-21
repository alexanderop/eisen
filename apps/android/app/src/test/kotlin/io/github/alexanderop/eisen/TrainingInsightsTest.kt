package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.workout.*
import org.junit.Assert.*
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

/** What the training cards compare, and what they say when there is nothing to compare with. Wednesday, November 25. */
class TrainingInsightsTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val now = ZonedDateTime.of(2026, 11, 25, 10, 0, 0, 0, zone).toInstant().toEpochMilli()
    private val base = Model(freshState(WeightUnit.KG), now = now, zone = zone)
    private val today = planningToday(base)
    private val bench = ExerciseLog("bench", "Bench Press", Equipment.BARBELL, 90.0, 5, listOf(5, 5))

    private fun lift(daysAgo: Int, log: ExerciseLog = bench, minutes: Int = 35, routine: String = "A"): Workout {
        val finish = now - daysAgo * 86_400_000L
        return Workout("$daysAgo-$routine-${log.id}", routine, "Workout $routine", WeightUnit.KG, finish - minutes * 60_000L, finish, listOf(log))
    }

    private fun cards(history: List<Workout>) = progressCards(base.copy(state = base.state.copy(history = history))).byKey
    private fun duration(key: String, history: List<Workout>) = cards(history).getValue(key).insight as WorkoutDuration

    @Test fun typicalDurationIsTheMiddleHalfAndRoutinesCompareTheirOwnMedians() {
        val history = listOf(40, 44, 48, 52, 200).mapIndexed { i, minutes -> lift(10 + i, minutes = minutes) } +
            lift(1, minutes = 30, routine = "B") + lift(2, minutes = 34, routine = "B")
        val a = duration("duration:A", history)
        assertEquals(48.0, a.median)
        assertEquals(44..52, a.stats.typical)
        assertEquals("48 min median · 5 workouts", a.headline)
        assertEquals(listOf("A" to 5, "B" to 2), a.routines.map { it.id to it.stats.count })
        assertNull("two workouts have no typical range", a.routines.last().stats.typical)
        assertEquals("30–34 min", a.routines.last().stats.spread)
        val (longer, shorter) = a.routines.map { it.name }
        assertEquals("$longer is 16 min longer than $shorter", a.comparison)
        assertNull(duration("duration", emptyList()).comparison)
        assertEquals("No timed workouts yet", duration("duration", emptyList()).headline)
    }

    @Test fun activeDaysCompareTheSameWeekdaysOnceTheLogCoversBothPeriods() {
        fun active(vararg ago: Int) = cards(ago.map { lift(it) }).getValue("active-days").insight as ActiveDays
        // From Monday, November 2. The period before runs from October 5 to Wednesday, October 28.
        val covered = active(0, 1, 2, 27, 28, 51, 52)
        assertEquals(3, covered.active)
        val previous = requireNotNull(covered.previous).map { it.date.toEpochDay() }
        assertEquals(listOf(today - 51, today - 28), listOf(previous.first(), previous.last()))
        assertEquals(covered.days.size, previous.size)
        assertEquals(2, covered.before)
        assertEquals("+1 day vs the 4 weeks before", covered.comparison)

        val short = active(0, 30)
        assertNull("days before the first session are not rest days", short.change)
        assertEquals("Comparison starts Mon, Dec 14", short.comparison)
        assertNull(active().comparison)
    }

    @Test fun planVisitsAreDatedNamedAndMatchedOnceAcrossBothPeriods() {
        val target = PlanTarget("A", true)
        fun once(id: String, ago: Long, changes: Map<Long, PlanChange> = emptyMap(), minute: Int? = null, what: PlanTarget = target) =
            TrainingPlan(id, today - ago, what, 0, changes, minute)
        val run = ActivitySession("run", now - 2 * 86_400_000L, ActivityRoutine("Easy run", listOf(ActivityBlock("Running", 30))))
        val state = base.state.copy(
            history = listOf(lift(28), lift(9), lift(9, minutes = 20).copy(id = "second"), lift(5), lift(3, routine = "B")),
            activitySessions = listOf(run),
            plan = listOf(
                once("outside", 56), once("missed before", 55), once("done before", 28), once("done", 9),
                once("moved into the window", 40, mapOf(today - 40 to PlanChange(today - 5, target))),
                once("skipped", 3, mapOf(today - 3 to PlanChange(today - 3, target, skipped = true))),
                once("deleted routine", 1, what = PlanTarget("gone", true)),
                once("tonight", 0, minute = 1200), once("flexible", 0), once("tomorrow", -1),
            ))
        fun follow(plan: List<TrainingPlan>) =
            progressCards(base.copy(state = state.copy(plan = plan))).byKey.getValue("plan-follow").insight as FollowThrough
        val all = follow(state.plan)
        assertEquals(listOf(
            today - 9 to VisitStatus.COMPLETED, today - 9 to VisitStatus.EXTRA, today - 5 to VisitStatus.COMPLETED,
            today - 3 to VisitStatus.EXTRA, today - 3 to VisitStatus.SKIPPED, today - 2 to VisitStatus.EXTRA,
            today - 1 to VisitStatus.MISSED, today to VisitStatus.PENDING, today to VisitStatus.PENDING,
        ), all.current.visits.map { it.day to it.status }.sortedWith(compareBy<Pair<Long, VisitStatus>>({ it.first }, { it.second })))
        val routine = base.state.routines.first { it.id == "A" }.name
        assertEquals(setOf(routine), all.current.visits.filter { it.status == VisitStatus.COMPLETED }.map { it.name }.toSet())
        assertEquals("Easy run", all.current.visits.last { it.status == VisitStatus.EXTRA }.name)
        assertEquals("Planned visit", all.lastMissed?.name)
        assertEquals("2 of 3 completed", all.headline)
        assertEquals("1 of 2", all.previous.result)
        assertEquals("+17 points vs the previous 28 days", all.comparison)

        val fresh = follow(state.plan.filter { it.id == "done" })
        assertEquals(1f, fresh.fraction)
        assertNull("nothing was due before", fresh.comparison)
        val unplanned = follow(emptyList())
        assertEquals("No visits due", unplanned.headline)
        assertEquals(5, unplanned.extra)
    }

    @Test fun strengthChangesRankGainsAndKeepTheBiggestDropInAShortList() {
        fun week(ago: Int, vararg loads: Pair<String, Double>) = loads.map { (id, kg) -> lift(ago, bench.copy(id = id, weight = kg)) }
        val history = week(30, "bench" to 100.0, "squat" to 100.0, "deadlift" to 100.0, "legPress" to 100.0) +
            week(2, "bench" to 110.0, "squat" to 120.0, "deadlift" to 90.0, "legPress" to 105.0, "ohp" to 50.0)
        val profile = cards(history).getValue("strength-profile").insight as StrengthProfile
        assertEquals(listOf("squat", "bench", "legPress", "deadlift", "ohp"), profile.byChange.map { it.exercise.id })
        assertEquals(listOf("squat", "bench", "deadlift"), profile.topChanges(3).map { it.exercise.id })
        assertEquals(4, profile.topChanges(9).size)
    }

    @Test fun lastTrainedDatesItsGapsAndSeparatesNeverFromLongAgo() {
        val insight = cards(listOf(lift(40))).getValue("last-trained").insight as LastTrained
        assertEquals("Fri, Oct 16", insight.report.date(insight.trained.single().daysAgo))
        assertFalse("Chest" in insight.never.map { it.name })
        assertNull(insight.report.date(insight.never.first().daysAgo))
        val heat = insight.report.heat(MapMode.RECENT)
        assertEquals(0f, heat["Chest"])
        assertTrue("Quads" in heat)
        assertNull(heat["Quads"])
    }
}
