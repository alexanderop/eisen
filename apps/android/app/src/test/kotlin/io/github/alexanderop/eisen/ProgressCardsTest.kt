package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.*
import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.food.WeightEntry
import io.github.alexanderop.eisen.feature.workout.*
import org.junit.Assert.*
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class ProgressCardsTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val now = ZonedDateTime.of(2026, 11, 25, 10, 0, 0, 0, zone).toInstant().toEpochMilli()
    private val model = Model(freshState(), now = now, zone = zone)

    @Test fun defaultsAndEmptyLayoutsAreDistinctInBackups() {
        val fresh = model.state
        assertNull(decodeState(backupJson(fresh))?.todayCards)
        val choice = listOf("sessions", "sessions", "  ", "protein")
        val edited = stepOf(fresh).send(Msg.Home.SetCards(choice))
        assertEquals(listOf("sessions", "protein"), edited.state.todayCards)
        assertTrue(Cmd.Save(edited.state) in edited.cmds)
        assertEquals(edited.state, decodeState(backupJson(edited.state)))
        val empty = edited.send(Msg.Home.SetCards(emptyList()))
        assertEquals(emptyList<String>(), decodeState(backupJson(empty.state))?.todayCards)
        assertIgnored(empty, Msg.Home.SetCards(emptyList()))
    }

    @Test fun liftSeriesUseTheLoggedUnitAndOnlySetsThatWereLogged() {
        val bench = ExerciseLog("bench", "Bench Press", Equipment.BARBELL, 80.0, 5, listOf(5, 5, null),
            setWeights = listOf(90.0, 80.0, 20.0))
        val reps = ExerciseLog("pull", "Pull-up", Equipment.BODYWEIGHT, 0.0, null, listOf(6, null, 8))
        val hold = reps.copy(id = "plank", name = "Plank", timed = true, sets = listOf(45, 50, null))
        val workout = Workout("first", "a", "A", WeightUnit.KG, now - 86_400_000, now, listOf(bench, reps, hold))
        val later = workout.copy(id = "later", startedAt = now, unit = WeightUnit.LB,
            exercises = listOf(bench.copy(weight = 200.0, setWeights = emptyList()), reps.copy(sets = listOf(null))))
        val future = later.copy(id = "future", startedAt = now + 1)
        val state = model.state.copy(history = listOf(future, later, workout))
        val cards = progressCards(model.copy(state = state))
        val card = cards.pinned.first()
        assertEquals(listOf(80.0, 90.7), card.points.map { it.value })
        assertEquals("+10.7 kg", card.change(8))
        assertEquals(14.0, cards.byKey["lift:pull:REPS"]?.latest)
        assertEquals(50.0, cards.byKey["lift:plank:HOLD"]?.latest)
        assertEquals(2.0, cards.byKey["sessions"]?.latest)
    }

    @Test fun weekStartsOnLocalMondayAndDiaryGapsStayEmpty() {
        val run = ActivityBlock("Running", 20, SportMetrics(distanceMeters = 5000))
        val strength = ActivityBlock("Strength", 10, SportMetrics(sets = listOf(StrengthSet("Bench Press", 5, 80000))))
        val monday = ZonedDateTime.of(2026, 11, 23, 0, 0, 0, 0, zone).toInstant().toEpochMilli()
        val visit = ActivitySession("one", monday, ActivityRoutine("Mixed", listOf(run, strength)))
        val state = model.state.copy(activitySessions = listOf(visit, visit.copy(id = "two", loggedAt = monday - 1)),
            weights = listOf(WeightEntry("2026-11-24", 81.2, monday), WeightEntry("2026-11-26", 90.0, now + 1)))
        val cards = progressCards(model.copy(state = state)).byKey
        assertEquals(1.0, cards["sessions"]?.latest)
        assertEquals(2.0, cards["streak"]?.latest)
        assertEquals(30.0, cards["time"]?.latest)
        assertEquals(5.0, cards["running"]?.latest)
        assertEquals(400.0, cards["volume"]?.latest)
        assertEquals(80.0, cards["lift:bench:LOAD"]?.latest)
        assertEquals(81.2, cards["weight"]?.latest)
        assertNull(cards["protein"]?.latest)
        assertNull(cards["energy"]?.latest)
    }
}
