package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.*
import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.food.WeightEntry
import io.github.alexanderop.eisen.feature.food.FoodEntry
import io.github.alexanderop.eisen.feature.food.FoodGoal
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
        val unconfigured = progressCards(model)
        assertTrue(unconfigured.pinned.isEmpty())
        assertEquals(Msg.Home.SetCards(listOf("protein")), unconfigured.toggle("protein"))
        val choice = listOf("sessions", "sessions", "  ", "protein")
        val edited = stepOf(fresh).send(Msg.Home.SetCards(choice))
        assertEquals(listOf("sessions", "sessions", "protein"), edited.state.todayCards)
        assertTrue(Cmd.Save(edited.state) in edited.cmds)
        assertEquals(edited.state, decodeState(backupJson(edited.state)))
        val empty = edited.send(Msg.Home.SetCards(emptyList()))
        assertEquals(emptyList<String>(), decodeState(backupJson(empty.state))?.todayCards)
        assertIgnored(empty, Msg.Home.SetCards(emptyList()))
    }

    @Test fun longLayoutsKeepEveryOccurrenceInOrder() {
        val keys = List(500) { if (it % 3 == 0) "time" else "sessions" }
        val state = stepOf(model.state).send(Msg.Home.SetCards(keys)).state
        assertEquals(keys, decodeState(backupJson(state))?.todayCards)
        val cards = progressCards(model.copy(state = state))
        assertEquals(keys, cards.pinned.map { it.key })
        assertEquals(Msg.Home.SetCards(keys.filterNot { it == "time" }), cards.toggle("time"))
    }

    @Test fun sourcesUseTheSelectedDateAndOnlyKnownNutrients() {
        val end = java.time.LocalDate.of(2026, 11, 24)
        fun item(offset: Int, name: String, carbs: Double?) = FoodEntry("$offset", name = name,
            kcal = 100, protein = 10.0, carbs = carbs, at = now, day = end.plusDays(offset.toLong()).toString())
        val log = listOf(item(-30, "Old", 50.0), item(-29, "Rice", 30.0), item(-6, "Egg", 0.0),
            item(-2, "rice", 10.0), item(0, "Rice", 20.0), item(0, "Quick kcal", null), item(1, "Tomorrow", 80.0))
        val data = model.copy(state = model.state.copy(foodLog = log))
        val week = SourceWindow(data, end, 7)
        val carbs = week.sources(Nutrient.CARBS)
        assertEquals(3, carbs.logged)
        assertEquals(1, carbs.missing)
        assertEquals(30.0, carbs.mix.total, 0.0)
        assertEquals("100%", carbs.share(0))
        assertEquals(listOf(end.minusDays(2) to 10.0, end to 20.0), carbs.breakdown(carbs.mix.parts.single()))
        assertEquals(400.0, week.sources(Nutrient.CALORIES).mix.total, 0.0)
        assertEquals(4, week.sources(Nutrient.FAT).missing)
        assertEquals(60.0, SourceWindow(data, end, 30).sources(Nutrient.CARBS).mix.total, 0.0)
        assertEquals(20.0, SourceWindow(data, end, 1).sources(Nutrient.CARBS).mix.total, 0.0)
        val cards = progressCards(data)
        for (nutrient in Nutrient.entries) {
            val sources = requireNotNull(cards.byKey.getValue(nutrient.key).sources)
            assertEquals(if (sources.mix.total > 0) 100 else 0, sources.percentages.sum())
            assertEquals(7, sources.mix.days)
        }
    }

    @Test fun proteinSourcesUseDiaryDatesAndKeepSmallSlicesInTheTotal() {
        val foods = listOf("Egg", "egg", "Peas", "Bread", "Milk", "Rice", "Old", "Future")
        val log = foods.mapIndexed { i, food ->
            val day = when (food) {
                "Old" -> "2026-11-18"
                "Future" -> "2026-11-26"
                "Egg" -> "2026-11-19"
                else -> "2026-11-25"
            }
            io.github.alexanderop.eisen.feature.food.FoodEntry("$i", name = food, kcal = 120, protein = 10.0, at = now, day = day)
        }
        val mix = progressCards(model.copy(state = model.state.copy(foodLog = log))).byKey.getValue("protein-sources").mix
        assertEquals(60.0, mix?.total)
        assertEquals(5, mix?.parts?.size)
        assertEquals(100, mix?.percentages?.sum())
        assertEquals(Slice("Egg", 20.0), mix?.slices?.first())
        assertEquals(Slice("Other", 20.0), mix?.slices?.last())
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
        assertTrue(cards.pinned.isEmpty())
        val card = cards.byKey.getValue("lift:bench:LOAD")
        assertEquals(listOf(80.0, 90.7), card.points.map { it.value })
        assertEquals("+10.7 kg", card.change(8))
        assertEquals(14.0, cards.byKey["lift:pull:REPS"]?.latest)
        assertEquals(50.0, cards.byKey["lift:plank:HOLD"]?.latest)
        assertEquals(2.0, cards.byKey["sessions"]?.latest)
        assertEquals(8.0, cards.byKey["weekly-sets"]?.latest)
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
        assertEquals(listOf(Slice("Running", 40.0), Slice("Strength", 20.0)), cards["training-mix"]?.mix?.slices)
        assertEquals(5.0, cards["running"]?.latest)
        assertEquals(400.0, cards["volume"]?.latest)
        assertEquals(1.0, cards["weekly-sets"]?.latest)
        assertEquals("1 set", cards["weekly-sets"]?.summary)
        assertEquals(80.0, cards["lift:bench:LOAD"]?.latest)
        assertEquals(81.2, cards["weight"]?.latest)
        assertNull(cards["protein"]?.latest)
        assertNull(cards["energy"]?.latest)
    }

    @Test fun nutritionChartsDistinguishMissingMacrosFromZeroAndShowTheDailyGoal() {
        val meal = FoodEntry("1", name = "Toast", kcal = 120, carbs = 15.5, fat = 0.0, day = "2026-11-25", at = now)
        val state = model.state.copy(foodGoal = FoodGoal(carbs = 220, fat = 65), foodLog = listOf(
            meal, meal.copy(id = "2", carbs = 10.1), meal.copy(id = "3", day = "2026-11-24", carbs = null, fat = null),
            meal.copy(id = "4", day = "2026-11-26", carbs = 100.0)))
        val cards = progressCards(model.copy(state = state)).byKey
        assertEquals(listOf(null, null, 25.6), cards.getValue("carbs").points.takeLast(3).map { it.value })
        assertEquals(220, cards.getValue("carbs").goal)
        assertEquals(listOf(null, 0.0), cards.getValue("fat").points.takeLast(2).map { it.value })
        assertEquals(65, cards.getValue("fat").goal)
    }

    @Test fun trendUsesOnlyRecordedWeighInsAndMatchesTheDiary() {
        val weighed = model.copy(state = model.state.copy(weights = listOf(
            WeightEntry("2026-11-20", 80.0, now), WeightEntry("2026-11-24", 82.0, now),
            WeightEntry("2026-11-26", 90.0, now + 1))))
        val chart = progressCards(weighed).byKey.getValue("weight-trend")
        assertEquals(listOf(80.0, 80.2), chart.points.map { it.value })
        assertEquals(trendNow(weighed), chart.latest)
    }

    @Test fun catalogFindsVariantsAndFiltersCardsByTopic() {
        val cards = progressCards(model)
        fun results(search: String, shelf: CardShelf = CardShelf.ALL) =
            cards.catalog(search, shelf, true).groups.values.flatten().map { it.card.key }
        assertTrue("goal:bench" in results("BENCH goal"))
        assertTrue("duration:B" in results("duration workout b"))
        assertTrue("weight-trend" in results("scale", CardShelf.BODY))
        assertEquals(setOf("protein", "fat", "carbs"), results("macros", CardShelf.FOOD).toSet())
        assertEquals(Nutrient.entries.map { it.key }, results("nutrient sources", CardShelf.FOOD))
        assertFalse("goal:bench" in results("bench", CardShelf.CHARTS))
        assertTrue(cards.catalog("", CardShelf.TODAY, false).sections.isEmpty())
        assertEquals(listOf(TodaySection.BONUS), cards.catalog("bonus workout", CardShelf.TODAY, true).sections)
    }
}
