package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.feature.food.proteinMet
import io.github.alexanderop.eisen.feature.food.Online
import io.github.alexanderop.eisen.feature.food.mealItemOf
import io.github.alexanderop.eisen.feature.food.AgainItem
import io.github.alexanderop.eisen.feature.food.AGAIN_SIZE
import io.github.alexanderop.eisen.feature.food.AGAIN_DAYS
import io.github.alexanderop.eisen.feature.food.Food
import io.github.alexanderop.eisen.feature.food.FoodIcon
import io.github.alexanderop.eisen.feature.food.iconOfEntry
import io.github.alexanderop.eisen.feature.food.FoodEntry
import io.github.alexanderop.eisen.feature.food.FoodGoal
import io.github.alexanderop.eisen.feature.food.SearchHit
import io.github.alexanderop.eisen.feature.food.PlateItem
import io.github.alexanderop.eisen.feature.food.TimeGroup
import io.github.alexanderop.eisen.feature.food.timeline
import io.github.alexanderop.eisen.feature.food.weekOf
import io.github.alexanderop.eisen.feature.food.dayOfMonth
import io.github.alexanderop.eisen.feature.food.commonFoods
import io.github.alexanderop.eisen.feature.food.usualAt
import io.github.alexanderop.eisen.feature.food.UsualMeal
import io.github.alexanderop.eisen.feature.food.usualMeals
import io.github.alexanderop.eisen.feature.food.Totals
import io.github.alexanderop.eisen.feature.food.again
import io.github.alexanderop.eisen.feature.food.dayAfter
import io.github.alexanderop.eisen.feature.food.dayTitle
import io.github.alexanderop.eisen.feature.food.entriesOf
import io.github.alexanderop.eisen.feature.food.isPastOrToday
import io.github.alexanderop.eisen.feature.food.kcalText
import io.github.alexanderop.eisen.feature.food.localDay
import io.github.alexanderop.eisen.feature.food.MAX_MEALS
import io.github.alexanderop.eisen.feature.food.dayBefore
import io.github.alexanderop.eisen.feature.food.entryMinute
import io.github.alexanderop.eisen.feature.food.mealName
import io.github.alexanderop.eisen.feature.food.roundKcal
import io.github.alexanderop.eisen.feature.food.searchFoods
import io.github.alexanderop.eisen.feature.food.totalsOf
import io.github.alexanderop.eisen.feature.food.Streak
import io.github.alexanderop.eisen.feature.food.kcalStreak
import io.github.alexanderop.eisen.feature.food.streakText

/*
 * What the Food screen and the Home card read from the model besides its fields. Pure, so a screen and a test see the same.
 */

/** Today in the phone's time zone, as of [Model.now]. */
fun today(model: Model): String = localDay(model.now, model.zone)

/**
 * A day of food: its [entries] in the order they were eaten, what they add up to, the goal, and whether the arrow
 * to the next day goes anywhere (never past today).
 */
data class FoodDay(
    val day: String,
    val title: String,
    val entries: List<FoodEntry>,
    val totals: Totals,
    val goal: FoodGoal,
    val canGoForward: Boolean,
    /** The entries grouped by when they were eaten, see [timeline]. */
    val groups: List<TimeGroup> = emptyList(),
    val bonus: Int = 0,
)

fun foodDay(model: Model, day: String): FoodDay {
    val now = today(model)
    val entries = entriesOf(model.state.foodLog, day)
    val goal = model.state.foodGoal.copy(kcal = goalOfDay(model.state, day).first, carbs = carbsGoalOf(model.state, day))
    val bonus = if (goal.kcal != null) model.state.workoutBonuses[day] ?: 0 else 0
    return FoodDay(day, dayTitle(day, now), entries, totalsOf(entries), goal,
        isPastOrToday(dayAfter(day), now), timeline(entries, model.zone, model.state.settings.groupFoods), bonus)
}

/** The day the Food screen shows, while it is open. */
fun openFoodDay(model: Model): FoodDay? = model.food.day?.let { foodDay(model, it) }

/** Today's food, for the Home card. */
fun foodToday(model: Model): FoodDay = foodDay(model, today(model))

/** Every food the phone knows: its own and scanned ones, then the plain ones. */
fun knownFoods(model: Model): List<Food> = model.state.foods + plainFoodsOf(model)

/** "Again": the foods logged most often lately, with their last amount. */
fun againItems(model: Model): List<AgainItem> = again(model.state.foodLog, { knownFood(model, it) }, model.now)

/**
 * What the add screen offers while nothing is typed: the foods usually logged around this time of day, the other ones
 * logged lately, and for a phone that has logged nothing yet a few common plain foods. Each with its usual amount.
 */
data class AddSuggestions(val usual: List<AgainItem>, val recent: List<AgainItem>, val common: List<AgainItem>)

fun addSuggestions(model: Model): AddSuggestions {
    val history = model.state.foodLog
    val usual = if (model.food.day != null && model.food.day != today(model)) emptyList()
        else usualFoods(model)
    val ids = usual.map { it.food.id }.toSet()
    val recent = history.asSequence()
        .filter { it.foodId != null && it.foodId !in ids && it.amount != null && model.now - it.at in 0 until AGAIN_DAYS * 86_400_000L }
        .sortedByDescending { it.at }.distinctBy { it.foodId }
        .mapNotNull { entry ->
            val food = entry.foodId?.let { knownFood(model, it) } ?: return@mapNotNull null
            AgainItem(food, entry.amount ?: return@mapNotNull null)
        }.take(AGAIN_SIZE).toList()
    val common = if (usual.isEmpty() && recent.isEmpty()) commonFoods(plainFoodsOf(model), model.state.foodLog) else emptyList()
    return AddSuggestions(usual, recent, common)
}

private fun trainingEnds(state: AppState): List<Long> =
    state.history.mapNotNull { it.finishedAt } + state.activitySessions.mapNotNull { it.finishedAt } + state.timerSessions.map { it.finishedAt }

private fun usualFoods(model: Model): List<AgainItem> =
    usualAt(model.state.foodLog, { knownFood(model, it) }, model.now, model.zone, trainingEnds(model.state))

/** Never forecast for a day being filled in later. Use actual finishes from all three training flows. */
fun suggestedMeals(model: Model): List<UsualMeal> {
    if (model.food.day != today(model)) return emptyList()
    return usualMealsToday(model)
}

internal fun usualMealsToday(model: Model): List<UsualMeal> {
    val state = model.state
    return usualMeals(state.foodLog, model.now, model.zone, { knownFood(model, it) }, trainingEnds(state),
        state.mealPreferences, state.meals, plannedToday(model), foodToday(model).goal, state.mealOffers).map { usual ->
        val look = mealLook(model, usual.meal.items)
        if (look.art == null) usual else usual.copy(meal = usual.meal.copy(name = look.title))
    }
}

/** What the search of the add screen finds on the phone for what is typed, best first. */
fun foodResults(model: Model): List<Food> {
    val add = model.food.add ?: return emptyList()
    val usual = if (model.food.day == today(model)) {
        usualFoods(model).map { it.food.id }.toSet()
    } else emptySet()
    return searchFoods(knownFoods(model), add.query, model.state.foodLog, usual = usual)
}

/** What Open Food Facts found that the phone does not already list. */
fun onlineResults(model: Model): List<SearchHit> {
    val results = (model.food.add?.online as? Online.Results)?.hits ?: return emptyList()
    val local = foodResults(model).map { it.id }.toSet()
    return results.filter { it.id !in local }
}

/** The item of the plate that holds [foodId], if one does: its row on the add screen shows it is on the plate. */
fun plateItemOfFood(model: Model, foodId: String): PlateItem? = model.food.plate.firstOrNull { it.entry.foodId == foodId }

/** The headline of a day: what is left of the goal, how far over it, or what was eaten without one. */
fun kcalHeadline(day: FoodDay): String {
    val goal = day.goal.kcal ?: return "${kcalText(day.totals.kcal)} kcal eaten"
    val left = goal - day.totals.kcal
    return if (left >= 0) "${kcalText(left)} kcal left" else "${kcalText(-left)} kcal over"
}

/** The calories against their goal, calm either way: "1,160 / 2,400 kcal", "2,520 / 2,400 kcal · 120 over", "1,160 kcal". */
fun kcalLine(kcal: Int, goal: Int?): String = when {
    goal == null -> "${kcalText(kcal)} kcal"
    kcal > goal -> "${kcalText(kcal)} / ${kcalText(goal)} kcal · ${kcalText(kcal - goal)} over"
    else -> "${kcalText(kcal)} / ${kcalText(goal)} kcal"
}

/** Days in a row on the calorie goal as of today, held in the direction of the weight goal. */
fun foodStreak(model: Model): Streak =
    kcalStreak(model.state.foodLog, today(model)) { day, kcal -> onPlan(model.state, day, kcal) }

/** The streak line under the calories, or null without a calorie goal. */
fun foodStreakText(model: Model): String? = foodStreak(model).takeIf { it.days > 0 }?.let { streakText(it, model.state.foodGoal.kcal) }

/** "Copy yesterday" on an empty day: what the day before holds. [label] is the button's text. */
data class CopyOffer(val label: String, val foods: Int, val kcal: Int)

/** What the empty day shown can copy from the day before it; null when the day has entries or the day before has none. */
fun copyOffer(model: Model): CopyOffer? {
    val day = openFoodDay(model) ?: return null
    if (day.entries.isNotEmpty()) return null
    val before = foodDay(model, dayBefore(day.day))
    if (before.entries.isEmpty()) return null
    val label = if (before.title == "Yesterday") "Copy yesterday" else "Copy ${before.title}"
    return CopyOffer(label, before.entries.size, before.totals.kcal)
}

/** Whether the entries of the day shown can become a meal: there are some, and room for one more meal. */
fun canSaveMeal(model: Model): Boolean = openFoodDay(model)?.entries?.isNotEmpty() == true && model.state.meals.size < MAX_MEALS

/**
 * The name a new meal of [entries] starts with, see [mealName]: by the dish when known, else by the hour, so a breakfast
 * saved in the evening is still a Breakfast. Without one that has a time of its own, by the hour it is made at.
 */
fun suggestedMealName(model: Model, entries: List<FoodEntry> = emptyList()): String {
    if (entries.size > 1 && timeline(entries, model.zone).singleOrNull()?.minute != null) {
        entries.map { it.diary?.name }.distinct().singleOrNull()?.let { return it }
        val look = mealLook(model, entries.map(::mealItemOf), null)
        if (look.art != null && model.state.meals.none { it.name.equals(look.title, ignoreCase = true) }) return look.title
    }
    val minute = entries.mapNotNull { entryMinute(it, model.zone) }.minOrNull()
    val hour = minute?.let { it / 60 } ?: java.time.Instant.ofEpochMilli(model.now).atZone(model.zone).hour
    return mealName(hour, model.state.meals.map { it.name })
}

/**
 * A day of the week strip over the Food tab: its calories, whether anything was logged, whether it is today, still to
 * come (not tappable) or the day shown.
 */
data class StripDay(val day: String, val name: String, val date: Int, val kcal: Int, val logged: Boolean, val today: Boolean, val future: Boolean, val shown: Boolean, val goal: Int? = null)

/** The week of the day shown, Monday first, against the calorie goal. [canGoForward]: a later week has a day that is not to come. */
data class WeekStrip(val days: List<StripDay>, val goalKcal: Int?, val canGoForward: Boolean)

/** The week strip of the Food tab, or null while the tab does not show. */
fun weekStrip(model: Model): WeekStrip? {
    val shown = model.food.day ?: return null
    val now = today(model)
    val days = weekOf(shown).map { day ->
        val entries = entriesOf(model.state.foodLog, day)
        StripDay(day, weekdayName(day), dayOfMonth(day), totalsOf(entries).kcal, entries.isNotEmpty(), day == now, !isPastOrToday(day, now), day == shown, goalOfDay(model.state, day).first)
    }
    return WeekStrip(days, model.state.foodGoal.kcal, days.none { it.today || it.future })
}

/** How many days the week of food in Progress shows, today the last. */
const val FOOD_WEEK_DAYS = 7

/** A day of the week of food: its calories and protein, whether anything was logged, and its short name ("Thu"). */
data class WeekDay(val day: String, val name: String, val kcal: Int, val protein: Double, val logged: Boolean, val goal: Int? = null)

/**
 * Food in the selected range, oldest first. The averages count only the days with something
 * logged (a day not logged is not a day of nothing eaten); null when none was. [proteinDays] is how many of them reached
 * the protein goal, null without one.
 */
data class FoodWeek(
    val days: List<WeekDay>,
    val goalKcal: Int?,
    val averageKcal: Int?,
    val averageProtein: Int?,
    val proteinDays: Int?,
    val loggedDays: Int,
)

/** The week of food as of [Model.now], or null when nothing was ever logged. */
fun foodWeek(model: Model): FoodWeek? {
    val log = model.state.foodLog
    if (log.isEmpty()) return null
    val today = today(model)
    val dates = generateSequence(today, ::dayBefore).take(FOOD_WEEK_DAYS).toList().reversed()
    val days = dates.map { date ->
        val entries = entriesOf(log, date)
        val totals = totalsOf(entries)
        WeekDay(date, weekdayName(date), totals.kcal, totals.protein, entries.isNotEmpty(), goalOfDay(model.state, date).first)
    }
    return foodStats(model.state, days)
}

fun recapFood(state: AppState, report: Recap): FoodWeek = foodStats(state, report.days.map { day ->
    val date = day.date.toString()
    WeekDay(date, weekdayName(date), day.kcal ?: 0, day.protein ?: 0.0, day.kcal != null, goalOfDay(state, date).first)
})

data class FoodGroup(val average: WeekDay, val days: List<WeekDay>)

fun foodGroups(week: FoodWeek, report: Recap): List<FoodGroup> {
    val byDate = week.days.associateBy { it.day }
    val groups = report.groups.map { group -> group.map { byDate.getValue(it.date.toString()) } }
    return groups.mapIndexed { i, days ->
        val logged = days.filter { it.logged }
        val name = if (report.range.period == RecapPeriod.YEAR) report.rows[i].label.take(3)
            else report.rows[i].label.substringAfter(" ")
        val average = WeekDay(days.first().day, name, if (logged.isEmpty()) 0 else roundKcal(logged.map { it.kcal }.average()),
            if (logged.isEmpty()) 0.0 else logged.map { it.protein }.average(), logged.isNotEmpty())
        FoodGroup(average, days)
    }
}

private fun foodStats(state: AppState, days: List<WeekDay>): FoodWeek {
    val logged = days.filter { it.logged }
    val goal = state.foodGoal
    return FoodWeek(
        days = days,
        goalKcal = goal.kcal,
        averageKcal = logged.takeIf { it.isNotEmpty() }?.let { roundKcal(it.sumOf { day -> day.kcal.toLong() }.toDouble() / it.size) },
        averageProtein = logged.takeIf { it.isNotEmpty() }?.let { roundKcal(it.sumOf { day -> day.protein } / it.size) },
        proteinDays = goal.protein?.let { target -> logged.count { proteinMet(it.protein, target) } },
        loggedDays = logged.size,
    )
}

/** "Thu" for `2026-11-26`. */
private fun weekdayName(day: String): String =
    runCatching { java.time.LocalDate.parse(day).dayOfWeek.name.take(3).lowercase().replaceFirstChar(Char::uppercase) }.getOrDefault(day)

/** The grid of pictures is open over the sheet of the Food tab. */
fun iconPickerOpen(model: Model): Boolean = when (val sheet = model.food.sheet) {
    is FoodSheet.Amount -> sheet.picker == IconPicker.Open
    is FoodSheet.Own -> sheet.picker == IconPicker.Open
    else -> false
}

/** The picture of an entry of the log: its food's while the phone knows it, else the guess from its name, else the plate. */
fun entryIcon(model: Model, entry: FoodEntry): FoodIcon = iconOfEntry(entry, entry.foodId?.let { knownFood(model, it) })

/** The picture of an item of the plate: as an entry's, or the food it was put on the plate with (a hit of the search). */
fun plateIcon(model: Model, item: PlateItem): FoodIcon = iconOfEntry(item.entry, item.entry.foodId?.let { knownFood(model, it) } ?: item.food)
