package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.feature.food.AgainItem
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
import io.github.alexanderop.eisen.feature.food.goalRange
import io.github.alexanderop.eisen.feature.food.onGoal
import io.github.alexanderop.eisen.feature.food.plusDays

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
)

fun foodDay(model: Model, day: String): FoodDay {
    val now = today(model)
    val entries = entriesOf(model.state.foodLog, day)
    return FoodDay(day, dayTitle(day, now), entries, totalsOf(entries), model.state.foodGoal, isPastOrToday(dayAfter(day), now), timeline(entries, model.zone))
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
    val usual = usualAt(model.state.foodLog, { knownFood(model, it) }, model.now, model.zone)
    val ids = usual.map { it.food.id }.toSet()
    val recent = againItems(model).filter { it.food.id !in ids }
    val common = if (usual.isEmpty() && recent.isEmpty()) commonFoods(plainFoodsOf(model), model.state.foodLog) else emptyList()
    return AddSuggestions(usual, recent, common)
}

/** What the search of the add screen finds on the phone for what is typed, best first. */
fun foodResults(model: Model): List<Food> {
    val add = model.food.add ?: return emptyList()
    return searchFoods(knownFoods(model), add.query, model.state.foodLog)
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
    kcalStreak(model.state.foodLog, model.state.foodGoal.kcal, model.state.weightGoal.direction, today(model))

/** The streak line under the calories, or null without a calorie goal. */
fun foodStreakText(model: Model): String? = streakText(foodStreak(model), model.state.foodGoal.kcal)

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
 * The name a new meal of [entries] starts with, see [mealName]: by the hour the first of them was eaten, so the breakfast
 * saved in the evening is still a Breakfast. Without one that has a time of its own, by the hour it is made at.
 */
fun suggestedMealName(model: Model, entries: List<FoodEntry> = emptyList()): String {
    val minute = entries.mapNotNull { entryMinute(it, model.zone) }.minOrNull()
    val hour = minute?.let { it / 60 } ?: java.time.Instant.ofEpochMilli(model.now).atZone(model.zone).hour
    return mealName(hour, model.state.meals.map { it.name })
}

/**
 * A day of the week strip over the Food tab: its calories, whether anything was logged, whether it is today, still to
 * come (not tappable) or the day shown.
 */
data class StripDay(val day: String, val name: String, val date: Int, val kcal: Int, val logged: Boolean, val today: Boolean, val future: Boolean, val shown: Boolean)

/** The week of the day shown, Monday first, against the calorie goal. [canGoForward]: a later week has a day that is not to come. */
data class WeekStrip(val days: List<StripDay>, val goalKcal: Int?, val canGoForward: Boolean)

/** The week strip of the Food tab, or null while the tab does not show. */
fun weekStrip(model: Model): WeekStrip? {
    val shown = model.food.day ?: return null
    val now = today(model)
    val days = weekOf(shown).map { day ->
        val entries = entriesOf(model.state.foodLog, day)
        StripDay(day, weekdayName(day), dayOfMonth(day), totalsOf(entries).kcal, entries.isNotEmpty(), day == now, !isPastOrToday(day, now), day == shown)
    }
    return WeekStrip(days, model.state.foodGoal.kcal, days.none { it.today || it.future })
}

/** How many days the week of food in Progress shows, today the last. */
const val FOOD_WEEK_DAYS = 7

/** A day of the week of food: its calories and protein, whether anything was logged, and its short name ("Thu"). */
data class WeekDay(val day: String, val name: String, val kcal: Int, val protein: Double, val logged: Boolean)

/**
 * The last [FOOD_WEEK_DAYS] days of food for Progress, oldest first. The averages count only the days with something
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

/** The week of food as of [Model.now], or null when nothing was ever logged: then Progress shows no Food section. */
fun foodWeek(model: Model): FoodWeek? {
    val log = model.state.foodLog
    if (log.isEmpty()) return null
    val today = today(model)
    val dates = generateSequence(today, ::dayBefore).take(FOOD_WEEK_DAYS).toList().reversed()
    val days = dates.map { date ->
        val entries = entriesOf(log, date)
        val totals = totalsOf(entries)
        WeekDay(date, weekdayName(date), totals.kcal, totals.protein, entries.isNotEmpty())
    }
    val logged = days.filter { it.logged }
    val goal = model.state.foodGoal
    return FoodWeek(
        days = days,
        goalKcal = goal.kcal,
        averageKcal = logged.takeIf { it.isNotEmpty() }?.let { roundKcal(it.sumOf { day -> day.kcal }.toDouble() / it.size) },
        averageProtein = logged.takeIf { it.isNotEmpty() }?.let { roundKcal(it.sumOf { day -> day.protein } / it.size) },
        proteinDays = goal.protein?.let { target -> logged.count { it.protein >= target } },
        loggedDays = logged.size,
    )
}

/** How many weeks the calorie goal in Progress looks back, this week the first. */
const val GOAL_WEEKS = 8

/**
 * What a day made of the calorie goal: [REACHED] it, [MISSED] it (something was logged, off the goal), [UNLOGGED] (a day
 * gone by with nothing logged), [OPEN] (today, not on the goal yet), or [NONE]: a day to come, or one before the first
 * food was ever logged.
 */
enum class GoalMark { REACHED, MISSED, UNLOGGED, OPEN, NONE }

/** A day of a week of the calorie goal, with its short name ("Thu") and its calories. */
data class GoalDay(val day: String, val name: String, val kcal: Int, val mark: GoalMark)

/** A week, Monday first: "This week", "Last week" or "Nov 9 – 15", and how many of its days reached and missed the goal. */
data class GoalWeek(val label: String, val days: List<GoalDay>) {
    val reached: Int get() = days.count { it.mark == GoalMark.REACHED }
    val missed: Int get() = days.count { it.mark == GoalMark.MISSED }
    val unlogged: Int get() = days.count { it.mark == GoalMark.UNLOGGED }

    /** "4 reached · 2 missed", and " · 1 not logged" for the days gone by without food. */
    val summary: String
        get() = listOfNotNull("$reached reached", "$missed missed", "$unlogged not logged".takeIf { unlogged > 0 }).joinToString(" · ")
}

/** The weeks against the calorie goal, newest first, and [counts]: which calories count as a day reached. */
data class GoalWeeks(val goalKcal: Int, val counts: String, val weeks: List<GoalWeek>)

/**
 * The last [GOAL_WEEKS] weeks against the calorie goal as of [Model.now], from the week of the first food logged on; null
 * without a goal or a log. Every day is held against the goal as it is now, in the direction of the weight goal, the
 * way the streak holds it ([onGoal]): the app keeps no history of goals. Today counts once it is on the goal and misses
 * nothing before the day is over.
 */
fun goalWeeks(model: Model): GoalWeeks? {
    val goal = model.state.foodGoal.kcal?.takeIf { it > 0 } ?: return null
    val log = model.state.foodLog
    val today = today(model)
    val first = log.minOfOrNull { it.day } ?: return null
    val direction = model.state.weightGoal.direction
    val kcalOf = log.groupBy { it.day }.mapValues { (_, entries) -> totalsOf(entries).kcal }
    val weeks = generateSequence(today) { plusDays(it, -7) }.take(GOAL_WEEKS).map(::weekOf)
        .takeWhile { week -> week.isNotEmpty() && week.last() >= first }
        .mapIndexed { back, week ->
            val days = week.map { day ->
                val kcal = kcalOf[day]
                val mark = when {
                    day > today || day < first -> GoalMark.NONE
                    kcal != null && onGoal(kcal, goal, direction) -> GoalMark.REACHED
                    day == today -> GoalMark.OPEN
                    kcal == null -> GoalMark.UNLOGGED
                    else -> GoalMark.MISSED
                }
                GoalDay(day, weekdayName(day), kcal ?: 0, mark)
            }
            GoalWeek(weekLabel(back, week), days)
        }.toList()
    val range = goalRange(goal, direction)
    val counts = if (range.first == range.last) "${kcalText(goal)} kcal" else "${kcalText(range.first)} to ${kcalText(range.last)} kcal"
    return GoalWeeks(goal, "A day counts at $counts", weeks)
}

/** "This week", "Last week", then the days: "Nov 9 – 15", "Nov 30 – Dec 6". */
private fun weekLabel(back: Int, week: List<String>): String = when (back) {
    0 -> "This week"
    1 -> "Last week"
    else -> runCatching {
        val from = java.time.LocalDate.parse(week.first())
        val to = java.time.LocalDate.parse(week.last())
        val month = { date: java.time.LocalDate -> date.month.name.take(3).lowercase().replaceFirstChar(Char::uppercase) }
        "${month(from)} ${from.dayOfMonth} – " + if (from.month == to.month) "${to.dayOfMonth}" else "${month(to)} ${to.dayOfMonth}"
    }.getOrDefault(week.first())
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
