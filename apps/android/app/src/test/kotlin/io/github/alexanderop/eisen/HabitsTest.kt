package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.*
import io.github.alexanderop.eisen.feature.food.FoodEntry
import io.github.alexanderop.eisen.feature.habits.*
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.workout.ActivityBlock
import io.github.alexanderop.eisen.feature.workout.ActivityRoutine
import io.github.alexanderop.eisen.feature.workout.ActivitySession
import io.github.alexanderop.eisen.feature.workout.Workout
import java.io.File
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

    @Test fun aNewAutomaticWeeklyHabitCreditsEarlierNativeLogsInItsFirstWeek() {
        val friday = date.plusDays(4)
        val now = morning + 4 * 86_400_000
        fun at(offset: Long) = morning + offset * 86_400_000 - 3_600_000
        fun cardio(offset: Long, id: String) = ActivitySession(id, at(offset),
            ActivityRoutine("Cardio", listOf(ActivityBlock("Cross trainer", 20))))
        val strength = Workout("strength", "r", "Strength", WeightUnit.KG, at(0), at(0) + 60_000, emptyList())
        val native = freshState().copy(history = listOf(strength),
            activitySessions = listOf(cardio(-1, "previous-week"), cardio(0, "same-day"),
                cardio(1, "tuesday"), cardio(4, "today"), cardio(5, "future")))
        val rule = HabitRule(day, source = HabitSource.WORKOUT, kind = HabitKind.MEASURE, weeklyDays = 5)
        val added = stepOf(native).send(create(rule), now = now, id = "workouts")
        val item = added.state.habits.single()
        assertEquals(friday.toString(), item.rules.single().from)
        assertEquals(HabitWeek(3, 5), habitWeek(added.model, item, friday))
        // Credit the week without inventing retrospective check-ins or counting a second session on one day.
        assertEquals(HabitStatus.NOT_DUE, habitReading(added.model, item, date).status)
        assertNull(habitWeek(added.model, item, date.minusDays(1)))
        assertTrue(item.entries.isEmpty())
        assertEquals(native.activitySessions, added.state.activitySessions)
        assertEquals(native.history, added.state.history)
        val restored = requireNotNull(decodeState(backupJson(added.state)))
        assertEquals(HabitWeek(3, 5), habitWeek(added.model.copy(state = restored), restored.habits.single(), friday))
        val corrected = added.model.copy(state = added.state.copy(activitySessions =
            added.state.activitySessions.filterNot { it.id == "tuesday" }))
        assertEquals(HabitWeek(2, 5), habitWeek(corrected, item, friday))
        val nextWeek = added.send(Msg.Home.Refresh, now = morning + 7 * 86_400_000)
        assertEquals(HabitWeek(0, 5), habitWeek(nextWeek.model, item, date.plusDays(7)))
        val smaller = stepOf(native).send(create(rule.copy(weeklyDays = 3)), now = now, id = "smaller")
        assertTrue(habitDoneToday(smaller.model, smaller.state.habits.single()))
    }

    @Test fun firstWeekCreditDoesNotBackfillManualHabitsOrPausedAndEditedRules() {
        val wednesday = date.plusDays(2)
        val now = morning + 2 * 86_400_000
        val mondayWithSteps = initial().send(Msg.Steps.Log(day, 7100), now = morning)
        val rule = HabitRule(day, source = HabitSource.STEPS, kind = HabitKind.MEASURE, target = 7000.0, weeklyDays = 3)
        val added = mondayWithSteps.send(create(rule), now = now, id = "steps")
        assertEquals(HabitWeek(1, 3), habitWeek(added.model, added.state.habits.single(), wednesday))
        val paused = added.send(Msg.Habits.Pause("steps", true), now = now + 86_400_000)
        assertEquals(HabitWeek(0, 3), habitWeek(paused.model, paused.state.habits.single(), wednesday.plusDays(1)))
        val resumed = paused.send(Msg.Habits.Pause("steps", false), now = now + 2 * 86_400_000)
        assertEquals(HabitWeek(0, 3), habitWeek(resumed.model, resumed.state.habits.single(), wednesday.plusDays(2)))
        val manual = mondayWithSteps.send(create(HabitRule(day, weeklyDays = 3)), now = now, id = "manual")
        assertEquals(HabitWeek(0, 3), habitWeek(manual.model, manual.state.habits.single(), wednesday))
        assertEquals(HabitStatus.NOT_DUE, habitReading(manual.model, manual.state.habits.single(), date).status)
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
        val offered = originalToday(emptyList(), true).rows
        assertEquals(offered.size - 2, offered.indexOf(listOf("@habits")))
        val kept = originalToday(listOf("weight"), true, prioritizeHabits = true).rows
        assertEquals(kept.indexOf(listOf("@workout")) + 1, kept.indexOf(listOf("@habits")))
        assertEquals(1, kept.count { "@habits" in it })
    }

    @Test fun aStreakSkipsDaysOffAndWaitsForToday() {
        val rule = HabitRule("2026-12-14", weekdays = setOf(1, 2, 3, 4, 5))
        val days = listOf("2026-12-14", "2026-12-15", "2026-12-16", "2026-12-18", "2026-12-21", "2026-12-22", "2026-12-23", "2026-12-24", "2026-12-25")
        val habit = Habit("walk", "Walk", listOf(rule), entries = days.associateWith { 1.0 })
        val start = stepOf(freshState().copy(habits = listOf(habit))).send(Msg.Home.Refresh, now = morning)
        // Thursday the 17th was missed. The weekend is off, and Monday the 28th is today and still open.
        assertEquals(HabitStreak(6, 6), habitStreak(start.model, habit))
        val done = start.send(Msg.Habits.Record("walk", day, 1.0), now = morning)
        assertEquals(HabitStreak(7, 7), habitStreak(done.model, done.state.habits.single()))
        val slipped = start.send(Msg.Habits.Record("walk", day, 0.0), now = morning)
        assertEquals(HabitStreak(0, 6), habitStreak(slipped.model, slipped.state.habits.single()))
    }

    @Test fun aPastDayOwesNothingToAFlexibleWeeklyGoal() {
        val daily = Habit("read", "Read", listOf(HabitRule("2026-12-21")), entries = mapOf("2026-12-22" to 1.0))
        val weekly = Habit("sauna", "Sauna", listOf(HabitRule("2026-12-21", weeklyDays = 2)))
        val model = stepOf(freshState().copy(habits = listOf(daily, weekly))).send(Msg.Home.Refresh, now = morning).model
        assertEquals(HabitProgress(1, 1), habitProgress(model, LocalDate.parse("2026-12-22")))
        assertEquals(HabitProgress(0, 2), habitProgress(model, date))
        assertEquals(HabitProgress(0, 0), habitProgress(model, date.plusDays(1)))
    }

    @Test fun deletingOffersUndoAndPutsTheHabitBackInItsPlace() {
        val habits = listOf("a", "b", "c").map { Habit(it, it, listOf(HabitRule(day)), entries = mapOf(day to 1.0)) }
        val start = stepOf(freshState().copy(habits = habits)).send(Msg.Home.Refresh, now = morning)
        val gone = start.send(Msg.Habits.Delete("b"), now = morning)
        assertEquals(listOf("a", "c"), gone.state.habits.map { it.id })
        assertTrue(gone.cmds.any { it is Cmd.Ui && (it.event as? UiEvent.Snackbar)?.onAction == Msg.Habits.UndoDelete })
        val back = gone.send(Msg.Habits.UndoDelete, now = morning)
        assertEquals(habits, back.state.habits)
        assertEquals(habits, back.send(Msg.Habits.UndoDelete, now = morning).state.habits)
    }

    @Test fun addingToACountCanBeTakenBack() {
        val habit = Habit("w", "Water", listOf(HabitRule(day, kind = HabitKind.COUNT, target = 8.0, unit = "glasses")), entries = mapOf(day to 5.0))
        val start = stepOf(freshState().copy(habits = listOf(habit))).send(Msg.Home.Refresh, now = morning)
        val six = start.send(Msg.Habits.Record("w", day, 6.0, offerUndo = true), now = morning)
        val snack = six.cmds.filterIsInstance<Cmd.Ui>().map { it.event }.filterIsInstance<UiEvent.Snackbar>().single()
        assertEquals("Water: 6 glasses", snack.text)
        assertEquals(start.state, six.send(requireNotNull(snack.onAction), now = morning).state)
    }

    @Test fun aTapAddsAUsefulStep() {
        fun step(target: Int) = HabitRule(day, kind = HabitKind.COUNT, target = target.toDouble()).step()
        assertEquals(listOf(1.0, 1.0, 5.0, 5.0, 10.0, 500.0), listOf(2, 8, 10, 30, 100, 10_000).map(::step))
    }

    @Test fun theLayoutIsSavedAndOldFilesShowRows() {
        val tiles = initial().send(Msg.Habits.SetLayout(HabitLayout.TILES), now = morning)
        assertEquals(HabitLayout.TILES, decodeState(backupJson(tiles.state))?.settings?.habitLayout)
        assertEquals(HabitLayout.ROWS, decodeState(backupJson(freshState()))?.settings?.habitLayout)
    }

    private fun words(folder: String) = Regex("<item>(.*)</item>").findAll(File("src/main/res/$folder/habit_icons.xml").readText())
        .map { it.groupValues[1].replace("&amp;", "&") }.toList()

    @Test fun everyIconHasAPictureAndWordsInBothLanguages() {
        val names = HabitIcon.entries.map { it.name }
        val pictures = File("src/main/assets/habits/icons.txt").readLines()
        assertEquals(names, pictures.map { it.substringBefore(' ') })
        assertTrue(pictures.all { it.substringAfter(' ').startsWith("M") })
        for (folder in listOf("values", "values-de")) {
            assertEquals(names, words(folder).map { it.substringBefore(": ") })
            val labels = HabitIconWords(words(folder)).let { all -> HabitIcon.entries.map(all::label) }
            assertEquals("two icons share a name in $folder", emptyMap<String, Int>(), labels.groupingBy { it }.eachCount().filterValues { it > 1 })
        }
        // Saved by the first version of the feature.
        for (old in listOf("CHECK", "TRAINING", "WALK", "FOOD", "BOOK", "CLOCK", "HOME", "TARGET")) assertTrue(old, old in names)
    }

    @Test fun aNamedHabitGetsAFittingPicture() {
        val english = HabitIconWords(words("values"))
        val german = HabitIconWords(words("values-de"))
        assertEquals(listOf(HabitIcon.SNOWFLAKE, HabitIcon.TELEVISION, HabitIcon.COOKIE, HabitIcon.DOG, HabitIcon.BOOK, HabitIcon.STAR),
            listOf("Ice bath", "No TV", "Less sugar", "Walk the dog", "Read 10 pages", "Xyz").map(english::guess))
        assertEquals(listOf(HabitIcon.SNOWFLAKE, HabitIcon.BOOK, HabitIcon.WINE), listOf("Eisbad", "Lesen", "Kein Alkohol").map(german::guess))
        assertTrue(english.matches(HabitIcon.BED, "slee"))
        assertFalse(english.matches(HabitIcon.BED, "sleep run"))
    }
}
