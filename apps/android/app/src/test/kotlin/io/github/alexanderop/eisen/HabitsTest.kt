package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.*
import io.github.alexanderop.eisen.feature.food.FoodEntry
import io.github.alexanderop.eisen.feature.habits.*
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class HabitsTest {
    private val morning = Instant.parse("2026-12-28T08:00:00Z").toEpochMilli()
    private val day = "2026-12-28"
    private val date = LocalDate.parse(day)
    private fun create(rule: HabitRule = HabitRule(day), id: String? = null, reminder: Int? = null) =
        Msg.Habits.Save(id, "Walk", "", rule, HabitColor.TEAL, HabitIcon.WALK, reminder)
    private fun initial() = stepOf().send(Msg.Home.Refresh, now = morning)

    @Test fun manualChecksAreExplicitCorrectableAndRestorable() {
        val added = initial().send(create(), now = morning, id = "habit1")
        val item = added.state.habits.single()
        assertEquals(day, item.rules.single().from)
        assertEquals(HabitStatus.OPEN, habitReading(added.model, item, date).status)
        val checked = added.send(Msg.Habits.Record("habit1", day, 1.0), now = morning)
        assertEquals(HabitStatus.COMPLETE, habitReading(checked.model, checked.state.habits.single(), date).status)
        val same = checked.send(Msg.Habits.Record("habit1", day, 1.0), now = morning)
        assertEquals(checked.state, same.state)
        assertEquals(checked.state.habits, decodeState(backupJson(checked.state))?.habits)
        val cleared = same.send(Msg.Habits.Record("habit1", day, null), now = morning)
        assertEquals(HabitStatus.OPEN, habitReading(cleared.model, cleared.state.habits.single(), date).status)
        assertEquals(cleared.state, cleared.send(Msg.Habits.Record("habit1", "2026-12-29", 1.0), now = morning).state)
        assertEquals(emptyList<Habit>(), decodeState(backupJson(freshState()))?.habits)
    }

    @Test fun avoidanceAndRestDaysNeverCountMissingAsSuccess() {
        val rule = HabitRule(day, direction = HabitDirection.AVOID, weekdays = setOf(1, 3, 5))
        val added = initial().send(create(rule), now = morning, id = "habit1")
        val habit = added.state.habits.single()
        assertEquals(HabitStatus.OPEN, habitReading(added.model, habit, date).status)
        val checked = added.send(Msg.Habits.Record("habit1", day, 0.0), now = morning)
        val tomorrow = checked.send(Msg.Home.Refresh, now = morning + 86_400_000)
        assertEquals(HabitStatus.COMPLETE, habitReading(tomorrow.model, checked.state.habits.single(), date).status)
        assertEquals(HabitStatus.NOT_DUE, habitReading(tomorrow.model, checked.state.habits.single(), date.plusDays(1)).status)
        assertEquals(HabitRate(1, 1, 0), habitRate(tomorrow.model, checked.state.habits.single(), date.plusDays(1), 2))
    }

    @Test fun smartHabitDefaultsComeFromNativeTargetsWithoutEditingThem() {
        val state = freshState().copy(foodGoal = io.github.alexanderop.eisen.feature.food.FoodGoal(kcal = 2600, protein = 190), stepGoal = 8500)
        val model = stepOf(state).model
        assertEquals(190, habitDefaultTarget(model, HabitSource.PROTEIN))
        assertEquals(2600, habitDefaultTarget(model, HabitSource.CALORIES))
        assertEquals(8500, habitDefaultTarget(model, HabitSource.STEPS))
        assertEquals(1, habitDefaultTarget(model, HabitSource.WORKOUT))
        assertEquals(state, model.state)
    }

    @Test fun autoHabitsFollowExistingLogsAndDoNotWriteDuplicates() {
        val rule = HabitRule(day, source = HabitSource.STEPS, kind = HabitKind.MEASURE, target = 7000.0)
        val added = initial().send(create(rule), now = morning, id = "habit1")
        val item = added.state.habits.single()
        assertEquals(HabitStatus.OPEN, habitReading(added.model, item, date).status)
        val logged = added.send(Msg.Steps.Log(day, 7100), now = morning)
        assertEquals(HabitStatus.COMPLETE, habitReading(logged.model, item, date).status)
        assertEquals(emptyMap<String, Double>(), logged.state.habits.single().entries)
        val changed = logged.send(Msg.Steps.Log(day, 4000), now = morning)
        assertEquals(HabitStatus.IN_PROGRESS, habitReading(changed.model, item, date).status)
        assertEquals(changed.state, changed.send(Msg.Habits.Record("habit1", day, 1.0), now = morning).state)
        val missing = changed.send(Msg.Steps.Log(day, null), now = morning)
        assertEquals(HabitStatus.OPEN, habitReading(missing.model, item, date).status)
    }

    @Test fun caloriesAreProvisionalTodayAndHistoricalTargetChangesAreDated() {
        val rule = HabitRule(day, source = HabitSource.CALORIES, kind = HabitKind.MEASURE,
            direction = HabitDirection.AVOID, target = 2500.0, unit = "kcal")
        val initial = stepOf(freshState().copy(foodLog = listOf(FoodEntry("meal", null, "Lunch", kcal = 2400, at = morning, day = day))))
        val added = initial.send(create(rule), now = morning, id = "habit1")
        assertEquals(HabitStatus.IN_PROGRESS, habitReading(added.model, added.state.habits.single(), date).status)
        val tomorrow = morning + 86_400_000
        val edit = added.send(create(rule.copy(target = 2200.0), id = "habit1"), now = tomorrow)
        val item = edit.state.habits.single()
        assertEquals(2500.0, item.ruleOn(day)?.target ?: 0.0, 0.0)
        assertEquals(2200.0, item.ruleOn(date.plusDays(1).toString())?.target ?: 0.0, 0.0)
        assertEquals(HabitStatus.COMPLETE, habitReading(edit.model, item, date).status)
        assertEquals(HabitStatus.OPEN, habitReading(edit.model, item, date.plusDays(1)).status)
    }

    @Test fun weeklyGoalCountsDistinctDatesAndPauseKeepsEarlierEntries() {
        val added = initial().send(create(HabitRule(day, weeklyDays = 2)), now = morning, id = "habit1")
        val checked = added.send(Msg.Habits.Record("habit1", day, 1.0), now = morning)
            .send(Msg.Habits.Record("habit1", day, 1.0), now = morning)
        assertEquals(HabitWeek(1, 2), habitWeek(checked.model, checked.state.habits.single(), date))
        val tomorrow = morning + 86_400_000
        val second = checked.send(Msg.Habits.Record("habit1", date.plusDays(1).toString(), 1.0), now = tomorrow)
        assertEquals(HabitWeek(2, 2), habitWeek(second.model, second.state.habits.single(), date.plusDays(1)))
        val paused = second.send(Msg.Habits.Pause("habit1", true), now = tomorrow + 86_400_000)
        assertEquals(HabitStatus.NOT_DUE, habitReading(paused.model, paused.state.habits.single(), date.plusDays(2)).status)
        assertEquals(2, paused.state.habits.single().entries.size)
    }

    @Test fun reminderFollowsOptInAndIsCancelledWhenNoHabitsRemainDue() {
        val added = initial().send(create(reminder = 20 * 60), now = morning, id = "habit1")
        val at = Instant.parse("2026-12-28T20:00:00Z").toEpochMilli()
        assertTrue(Cmd.ScheduleHabitReminder(at) in added.cmds)
        val fired = added.send(Msg.Habits.Reminder(at), now = at + 1000)
        assertTrue(Cmd.NotifyHabits(listOf("Walk")) in fired.cmds)
        val paused = fired.send(Msg.Habits.Pause("habit1", true), now = at + 1000)
        assertTrue(Cmd.ScheduleHabitReminder(null) in paused.cmds)
        assertFalse(paused.send(Msg.Habits.Reminder(at), now = at + 2000).cmds.any { it is Cmd.NotifyHabits })
    }

    @Test fun openingAndClosingDoesNotChangeTheExistingFourTabs() {
        val start = initial()
        val open = start.send(Msg.Habits.Open, now = morning)
        assertTrue(open.model.habitsOpen)
        assertEquals(listOf(Tab.HOME, Tab.WORKOUTS, Tab.FOOD, Tab.HISTORY), BAR_TABS)
        assertFalse(open.send(Msg.Nav.Back, now = morning).model.habitsOpen)
        assertEquals(start.state, open.state)
        assertTrue(originalToday(emptyList(), true).rows.any { "@habits" in it })
    }
}
