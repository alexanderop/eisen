package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.Cmd
import io.github.alexanderop.eisen.app.elm.DailySheet
import io.github.alexanderop.eisen.app.elm.Env
import io.github.alexanderop.eisen.app.elm.Flags
import io.github.alexanderop.eisen.app.elm.FoodSheet
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.Notifications
import io.github.alexanderop.eisen.app.elm.Sub
import io.github.alexanderop.eisen.app.elm.init
import io.github.alexanderop.eisen.app.elm.plannedToday
import io.github.alexanderop.eisen.app.elm.subscriptions
import io.github.alexanderop.eisen.app.elm.update
import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.app.state.Loaded
import io.github.alexanderop.eisen.app.state.encodeState
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.app.state.loadState
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.food.DAILY_CATCH_UP_DAYS
import io.github.alexanderop.eisen.feature.food.Daily
import io.github.alexanderop.eisen.feature.food.EVERY_DAY
import io.github.alexanderop.eisen.feature.food.FoodEntry
import io.github.alexanderop.eisen.feature.food.FoodUnit
import io.github.alexanderop.eisen.feature.food.MAX_DAILIES
import io.github.alexanderop.eisen.feature.food.MealItem
import io.github.alexanderop.eisen.feature.food.dailyWithin
import io.github.alexanderop.eisen.feature.food.daysText
import io.github.alexanderop.eisen.feature.food.dueDailies
import io.github.alexanderop.eisen.feature.food.firstDay
import io.github.alexanderop.eisen.feature.food.plannedDailies
import io.github.alexanderop.eisen.feature.timer.DEFAULT_TIMER_CALLS
import io.github.alexanderop.eisen.feature.timer.TimerConfig
import io.github.alexanderop.eisen.feature.timer.TimerMode
import io.github.alexanderop.eisen.feature.timer.TimerRun
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

/** Dailies: what is due when, what the day plans, every transition of their sheet through `update`, and the restart. */
class DailyTest {
    private val berlin: ZoneId = ZoneId.of("Europe/Berlin")
    private val whey = MealItem("own:whey", "Whey", 50.0, FoodUnit.G, kcal = 190, protein = 39.0)
    private val milk = MealItem("fdc:milk", "Milk", 300.0, FoodUnit.ML, kcal = 140, protein = 13.0)

    /** The shake: whey and milk at 07:30 every day, from Monday the 23rd. */
    private val shake = Daily("s", "Protein shake", listOf(whey, milk), minute = 450, from = "2026-11-23")

    /** [hour]:[minute] on [day] of November 2026 in Berlin. */
    private fun at(day: Int, hour: Int, minute: Int = 0): Long = ZonedDateTime.of(2026, 11, day, hour, minute, 0, 0, berlin).toInstant().toEpochMilli()

    private fun due(dailies: List<Daily>, now: Long, done: Map<String, String> = emptyMap(), log: List<FoodEntry> = emptyList()) = dueDailies(dailies, done, log, now, berlin)

    // What is due

    @Test fun `a daily logs itself once its time has come, at its time, one entry per item, once a day`() {
        assertEquals(emptyList<FoodEntry>(), due(listOf(shake), at(23, 7, 29)).first)
        val (entries, done) = due(listOf(shake), at(23, 7, 30))
        assertEquals(listOf("daily:s:2026-11-23", "daily:s:2026-11-23.2"), entries.map { it.id })
        assertEquals(listOf("Whey" to 190, "Milk" to 140), entries.map { it.name to it.kcal })
        assertTrue(entries.all { it.day == "2026-11-23" && it.at == at(23, 7, 30) && it.daily == "s" })
        assertEquals(mapOf("s" to "2026-11-23"), done)
        // Looked at again the same day: nothing more.
        assertEquals(emptyList<FoodEntry>(), due(listOf(shake), at(23, 22), done, entries).first)
        // Before its time it is done up to yesterday, so tomorrow does not fill in today.
        assertEquals(mapOf("s" to "2026-11-22"), due(listOf(shake), at(23, 7)).second)
    }

    @Test fun `seen first at noon, the entry is dated at the daily's time, not at noon`() {
        val entry = due(listOf(shake.copy(from = "2026-11-24")), at(24, 12)).first.first()
        assertEquals(at(24, 7, 30), entry.at)
    }

    @Test fun `days the app was not opened are filled in, at most a week back and never before the daily was made`() {
        val (entries, done) = due(listOf(shake), at(27, 8), mapOf("s" to "2026-11-24"))
        assertEquals(listOf("2026-11-25", "2026-11-26", "2026-11-27"), entries.map { it.day }.distinct())
        assertEquals("2026-11-27", done["s"])
        // A month away: only the last week, today included.
        val away = due(listOf(shake.copy(from = "2026-10-01")), at(30, 8), mapOf("s" to "2026-10-02")).first.map { it.day }.distinct()
        assertEquals(DAILY_CATCH_UP_DAYS, away.size)
        assertEquals("2026-11-24", away.first())
        // Made on the 25th: nothing for the days before.
        assertEquals(listOf("2026-11-25", "2026-11-26"), due(listOf(shake.copy(from = "2026-11-25")), at(26, 8)).first.map { it.day }.distinct())
    }

    @Test fun `days of the week it skips, a daily switched off and one that asks first log nothing`() {
        // Monday, Wednesday, Friday; the 24th is a Tuesday.
        val mwf = shake.copy(days = listOf(1, 3, 5), from = "2026-11-24")
        assertEquals(emptyList<FoodEntry>(), due(listOf(mwf), at(24, 9)).first)
        assertEquals("2026-11-24", due(listOf(mwf), at(24, 9)).second["s"])
        assertEquals(1, due(listOf(mwf), at(25, 9), mapOf("s" to "2026-11-24")).first.map { it.day }.distinct().size)
        assertEquals(emptyList<FoodEntry>() to emptyMap<String, String>(), due(listOf(shake.copy(on = false)), at(25, 9)))
        assertEquals(emptyList<FoodEntry>() to emptyMap<String, String>(), due(listOf(shake.copy(auto = false)), at(25, 9)))
    }

    @Test fun `a day done, skipped, or with an entry of the daily is not logged again`() {
        assertEquals(emptyList<FoodEntry>(), due(listOf(shake), at(25, 9), mapOf("s" to "2026-11-25")).first)
        // A copied day brought the shake along: it counts.
        val copied = FoodEntry("c1", "own:whey", "Whey", 50.0, kcal = 190, at = at(25, 6), day = "2026-11-25", daily = "s")
        assertEquals(emptyList<FoodEntry>(), due(listOf(shake), at(25, 9), mapOf("s" to "2026-11-24"), listOf(copied)).first)
    }

    @Test fun `the day plans what counts for it and is not done, in the order of the time`() {
        val coffee = Daily("c", "Coffee", listOf(milk), minute = 420, from = "2026-11-23")
        assertEquals(listOf("c", "s"), plannedDailies(listOf(shake, coffee), emptyMap(), emptyList(), "2026-11-25").map { it.id })
        assertEquals(listOf("c"), plannedDailies(listOf(shake, coffee), mapOf("s" to "2026-11-25"), emptyList(), "2026-11-25").map { it.id })
        assertEquals(emptyList<Daily>(), plannedDailies(listOf(shake.copy(from = "2026-11-26")), emptyMap(), emptyList(), "2026-11-25"))
    }

    @Test fun `a new daily starts today while its time is to come, else tomorrow`() {
        assertEquals("2026-11-25", firstDay(450, at(25, 7), berlin))
        assertEquals("2026-11-26", firstDay(450, at(25, 7, 30), berlin))
    }

    @Test fun `a daily from a file is put in its limits`() {
        assertNull(dailyWithin(shake.copy(items = emptyList())))
        assertNull(dailyWithin(shake.copy(id = " ")))
        val odd = dailyWithin(shake.copy(name = "  ", minute = 5_000, days = listOf(9, 3, 3, 0), from = "never"))
        assertEquals("Whey", odd?.name)
        assertEquals(24 * 60 - 1, odd?.minute)
        assertEquals(listOf(3), odd?.days)
        assertEquals("", odd?.from)
        assertEquals(EVERY_DAY, dailyWithin(shake.copy(days = listOf(8)))?.days)
    }

    @Test fun `days read as words`() {
        assertEquals("Every day", daysText(EVERY_DAY))
        assertEquals("Weekdays", daysText(listOf(5, 4, 3, 2, 1)))
        assertEquals("Weekends", daysText(listOf(6, 7)))
        assertEquals("Mon, Wed, Fri", daysText(listOf(1, 3, 5)))
    }

    // Through update

    private fun Step.food(msg: Msg, now: Long = at(25, 10), id: String = "n1"): Step =
        update(msg, model, Env(now, zone = berlin) { id }).let { (next, cmds) -> Step(next, cmds) }

    private fun Step.ignores(msg: Msg, now: Long = at(25, 10)) {
        val after = food(msg, now)
        assertSame("$msg changed the model", model, after.model)
        assertTrue("$msg asked for ${after.cmds}", after.cmds.isEmpty())
    }

    private val Step.dailySheet get() = (model.food.sheet as? FoodSheet.Daily)?.sheet

    /** Wednesday the 25th at 10:00: the Food tab with the whey logged at 07:30. */
    private fun logged(): Step {
        val entry = FoodEntry("e1", "own:whey", "Whey", 50.0, kcal = 190, protein = 39.0, at = at(25, 7, 30), day = "2026-11-25")
        return Step(Model(freshState(WeightUnit.KG).copy(foodLog = listOf(entry)), now = at(25, 10), zone = berlin)).food(Msg.Food.Open)
    }

    /** The whey made a daily from its entry of today. */
    private fun made(): Step = logged().food(Msg.Food.NewDaily(listOf("e1")))
        .food(Msg.Food.ToggleDailyDay(6)).food(Msg.Food.ToggleDailyDay(7))
        .food(Msg.Food.SetDailyTime(450)).food(Msg.Food.SetDailyAuto(true))
        .food(Msg.Food.SaveDaily("Shake"), id = "d1")

    @Test fun `a weekday schedule asks first by default and automatic logging is opt in`() {
        val edit = logged().food(Msg.Food.NewDaily(listOf("e1"))).dailySheet as DailySheet.Edit
        assertEquals("Whey" to 480, edit.name to edit.minute)
        assertTrue(!edit.auto && edit.days == (1..5).toList())
        val saved = made()
        val daily = saved.state.dailies.single()
        assertEquals(Daily("d1", "Shake", listOf(MealItem("own:whey", "Whey", 50.0, kcal = 190, protein = 39.0)), 450, EVERY_DAY, true, "2026-11-25"), daily)
        assertEquals(mapOf("d1" to "2026-11-25"), saved.state.dailyDone)
        assertEquals(DailySheet.All, saved.dailySheet)
        assertEquals(logged().state.foodLog, saved.state.foodLog)
        assertEquals(emptyList<Daily>(), plannedToday(saved.model))
        // The next morning, the Food tab opened at 08:00: the shake is there, at 07:30.
        val tomorrow = saved.food(Msg.Food.CloseSheet).food(Msg.Food.Open, now = at(26, 8))
        assertEquals(listOf("daily:d1:2026-11-26" to at(26, 7, 30)), tomorrow.state.foodLog.drop(1).map { it.id to it.at })
    }

    @Test fun `the sheet sets the time, the days, the mode and the amounts, and a save without a day does nothing`() {
        val edit = logged().food(Msg.Food.NewDaily(listOf("e1")))
            .food(Msg.Food.SetDailyTime(1_000_000)).food(Msg.Food.ToggleDailyDay(6)).food(Msg.Food.ToggleDailyDay(9))
            .food(Msg.Food.SetDailyAuto(false)).food(Msg.Food.SetDailyAmount(0, 30.0))
        val sheet = edit.dailySheet as DailySheet.Edit
        assertEquals(24 * 60 - 1, sheet.minute)
        assertEquals((1..6).toList(), sheet.days)
        assertEquals(false, sheet.auto)
        assertEquals(30.0, sheet.rows[0].amount)
        val saved = edit.food(Msg.Food.SaveDaily("Shake"), id = "d1").state.dailies.single()
        assertEquals(114 to 30.0, saved.items[0].kcal to saved.items[0].amount)
        val none = (1..6).fold(edit) { at, day -> at.food(Msg.Food.ToggleDailyDay(day)) }
        none.ignores(Msg.Food.SaveDaily("Shake"))
        edit.ignores(Msg.Food.SaveDaily(" "))
        edit.ignores(Msg.Food.RemoveDailyItem(3))
    }

    @Test fun `a planned daily can be logged or skipped and either action undone`() {
        val planned = made().food(Msg.Food.CloseSheet).food(Msg.Food.Open, now = at(26, 7))
        assertEquals(listOf("d1"), plannedToday(planned.model).map { it.id })
        val ticked = planned.food(Msg.Food.LogDaily("d1"), now = at(26, 7, 5))
        assertEquals(listOf("daily:d1:2026-11-26" to at(26, 7, 5)), ticked.state.foodLog.drop(1).map { it.id to it.at })
        assertEquals(emptyList<Daily>(), plannedToday(ticked.model))
        val undone = ticked.food(Msg.Food.UndoDaily, now = at(26, 7, 6))
        assertEquals(planned.state.foodLog, undone.state.foodLog)
        assertEquals(plannedToday(planned.model), plannedToday(undone.model))
        // Its time comes: nothing more.
        assertEquals(ticked.state.foodLog, ticked.food(Msg.Food.DailyTime, now = at(26, 7, 31)).state.foodLog)
        val skipped = planned.food(Msg.Food.SkipDaily("d1"), now = at(26, 7, 5))
        assertEquals(emptyList<Daily>(), plannedToday(skipped.model))
        assertEquals(planned.state.foodLog, skipped.food(Msg.Food.DailyTime, now = at(26, 8)).state.foodLog)
        val back = skipped.food(Msg.Food.UndoDaily, now = at(26, 7, 6))
        assertEquals(listOf("d1"), plannedToday(back.model).map { it.id })
        planned.ignores(Msg.Food.LogDaily("gone"), now = at(26, 7, 5))
    }

    @Test fun `the clock of the next daily runs while the app shows, and its tick logs it`() {
        val planned = made().food(Msg.Food.CloseSheet).food(Msg.Food.Open, now = at(26, 7)).let { it.copy(model = it.model.copy(visible = true)) }
        assertTrue(Sub.DailyClock(at(26, 7, 30)) in subscriptions(planned.model))
        assertTrue(subscriptions(planned.model.copy(visible = false)).none { it is Sub.DailyClock })
        val ticked = planned.food(Msg.Food.DailyTime, now = at(26, 7, 30))
        assertEquals(listOf("daily:d1:2026-11-26"), ticked.state.foodLog.drop(1).map { it.id })
        assertTrue(subscriptions(ticked.model).none { it is Sub.DailyClock })
    }

    @Test fun `switched off it logs nothing, and on again it starts with its next time, not the days it was off`() {
        val off = made().food(Msg.Food.SwitchDaily("d1", false))
        assertEquals(off.state.foodLog, off.food(Msg.Food.Open, now = at(28, 9)).state.foodLog)
        val on = off.food(Msg.Food.SwitchDaily("d1", true), now = at(28, 9))
        assertEquals("2026-11-29", on.state.dailies.single().from)
        assertEquals(listOf("2026-11-29"), on.food(Msg.Food.Open, now = at(29, 9)).state.foodLog.drop(1).map { it.day })
    }

    @Test fun `a deleted daily goes with its done day, and what it logged stays`() {
        val logged = made().food(Msg.Food.Open, now = at(26, 9))
        val gone = logged.food(Msg.Food.OpenDailies, now = at(26, 9)).food(Msg.Food.EditDaily("d1"), now = at(26, 9)).food(Msg.Food.DeleteDaily("d1"), now = at(26, 9))
        assertEquals(emptyList<Daily>(), gone.state.dailies)
        assertEquals(emptyMap<String, String>(), gone.state.dailyDone)
        assertEquals(logged.state.foodLog, gone.state.foodLog)
        assertEquals(DailySheet.All, gone.dailySheet)
    }

    @Test fun `no more dailies than the limit`() {
        val full = (1..MAX_DAILIES + 2).fold(logged()) { at, i -> at.food(Msg.Food.NewDaily(listOf("e1"))).food(Msg.Food.SaveDaily("D$i"), id = "d$i") }
        assertEquals(MAX_DAILIES, full.state.dailies.size)
        full.food(Msg.Food.CloseSheet).ignores(Msg.Food.NewDaily(listOf("e1")))
    }

    @Test fun `after a restart the days the app was closed are filled in, and the file keeps dailies and done days`() {
        val state: AppState = made().state
        val json = encodeState(state)
        val read = (loadState(json) as Loaded.Ok).state
        assertEquals(state.dailies, read.dailies)
        assertEquals(state.dailyDone, read.dailyDone)
        val (model, cmds) = init(Flags(read, savedRest = null, healthEnabled = false, notifications = Notifications(granted = true, asked = true), now = at(28, 12), zone = berlin))
        assertEquals(listOf("2026-11-26", "2026-11-27", "2026-11-28"), model.state.foodLog.drop(1).map { it.day })
        assertTrue(cmds.any { it is io.github.alexanderop.eisen.app.elm.Cmd.Save })
        // Started again the same day: nothing twice.
        val (again, _) = init(Flags(model.state, savedRest = null, healthEnabled = false, notifications = Notifications(granted = true, asked = true), now = at(28, 13), zone = berlin))
        assertEquals(model.state.foodLog, again.state.foodLog)
        // A file without dailies reads as none, and an entry written without a daily has none.
        assertTrue(!encodeState(logged().state).contains("\"daily\""))
    }

    @Test fun `a timer that ran out and a daily that logged itself while the app was closed are both in the last save`() {
        val run = TimerRun("t1", "Tabata", TimerConfig(TimerMode.TABATA, work = 20, rest = 10, rounds = 3), DEFAULT_TIMER_CALLS, startedAt = at(26, 6))
        val flags = Flags(made().state, savedRest = null, healthEnabled = false, notifications = Notifications(true, true), now = at(26, 9), savedTimer = run, zone = berlin)
        val (model, cmds) = init(flags)
        assertEquals(1, model.state.timerSessions.size)
        assertTrue(model.state.foodLog.any { it.id == "daily:d1:2026-11-26" })
        assertEquals(model.state, cmds.filterIsInstance<Cmd.Save>().last().state)
    }
}
