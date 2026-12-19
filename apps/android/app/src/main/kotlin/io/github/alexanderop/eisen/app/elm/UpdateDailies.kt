package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.feature.food.Daily
import io.github.alexanderop.eisen.feature.food.EVERY_DAY
import io.github.alexanderop.eisen.feature.food.MAX_AMOUNT
import io.github.alexanderop.eisen.feature.food.MAX_DAILIES
import io.github.alexanderop.eisen.feature.food.MAX_MEAL_ITEMS
import io.github.alexanderop.eisen.feature.food.MIN_AMOUNT
import io.github.alexanderop.eisen.feature.food.atOfDay
import io.github.alexanderop.eisen.feature.food.dailyWithin
import io.github.alexanderop.eisen.feature.food.dueDailies
import io.github.alexanderop.eisen.feature.food.entriesOf
import io.github.alexanderop.eisen.feature.food.entriesOfDaily
import io.github.alexanderop.eisen.feature.food.entryMinute
import io.github.alexanderop.eisen.feature.food.firstDay
import io.github.alexanderop.eisen.feature.food.itemWithAmount
import io.github.alexanderop.eisen.feature.food.localDay
import io.github.alexanderop.eisen.feature.food.mealItemOf
import io.github.alexanderop.eisen.feature.food.mealName
import io.github.alexanderop.eisen.feature.food.minuteOfDay
import io.github.alexanderop.eisen.feature.food.plannedDailies
import io.github.alexanderop.eisen.feature.food.round1

/*
 * Dailies: what the lifter eats every day, logged by itself at its time or ticked on the day. The sheet of the dailies
 * changes only in [dailyAfter]; what is due is logged only in [withDailies]. Nothing here changes an entry that is already
 * logged: a daily keeps its own numbers, like a meal.
 */

/**
 * [model] with what its dailies log as of its clock: the entries due (see [dueDailies]) and the days they are done on.
 * The same model when nothing is due. Called where the clock is read anew: the start, the app coming to the front, a tab,
 * the Food tab opening, and [Msg.Food.DailyTime].
 */
internal fun withDailies(model: Model): Model {
    val state = model.state
    if (state.dailies.isEmpty()) return model
    val (due, done) = dueDailies(state.dailies, state.dailyDone, state.foodLog, model.now, model.zone)
    val ids = state.foodLog.map { it.id }.toSet()
    val entries = due.filter { it.id !in ids }
    if (entries.isEmpty() && done == state.dailyDone) return model
    val pending = if (model.health.enabled) state.pendingNutrition + entries.map { it.id } else state.pendingNutrition
    return model.withState { it.copy(foodLog = it.foodLog + entries, dailyDone = done, pendingNutrition = pending) }
}

/** The dailies still to come today, as the Food tab shows them on today. */
fun plannedToday(model: Model): List<Daily> =
    plannedDailies(model.state.dailies, model.state.dailyDone, model.state.foodLog, localDay(model.now, model.zone))

/** When the next daily that logs itself is due today, on the wall clock; null when none is. */
fun nextDailyAt(model: Model): Long? {
    val today = localDay(model.now, model.zone)
    return plannedToday(model).filter { it.auto }.mapNotNull { atOfDay(today, it.minute, model.zone) }.minOrNull()
}

/** The sheet of the dailies after [msg], with the dailies and the log it changes. [model] has read the clock. */
internal fun dailyAfter(msg: Msg.Food, model: Model, env: Env): Next {
    val today = localDay(env.now, env.zone)
    val day = model.food.day
    val current = (model.food.sheet as? FoodSheet.Daily)?.sheet
    val edit = current as? DailySheet.Edit
    val dailies = model.state.dailies
    fun sheet(next: DailySheet?) = model.food { it.copy(sheet = next?.let(FoodSheet::Daily)) }
    fun editing(change: (DailySheet.Edit) -> DailySheet.Edit): Next {
        val sheet = edit ?: return model.only()
        val next = change(sheet)
        return if (next == sheet) model.only() else sheet(next).only()
    }
    return when (msg) {
        Msg.Food.OpenDailies -> if (day == null || model.food.add != null || current == DailySheet.All) model.only() else sheet(DailySheet.All).only()
        is Msg.Food.NewDaily -> {
            if (day == null || model.food.add != null || dailies.size >= MAX_DAILIES) return model.only()
            val picked = entriesOf(model.state.foodLog, day).filter { it.id in msg.ids }.take(MAX_MEAL_ITEMS)
            if (picked.isEmpty()) return model.only()
            val minute = entryMinute(picked.first(), env.zone) ?: minuteOfDay(env.now, env.zone)
            val name = picked.singleOrNull()?.name ?: mealName(minute / 60, dailies.map { it.name })
            val rows = picked.map { mealItemOf(it).let { item -> MealRow(item, item.amount) } }
            sheet(DailySheet.Edit(null, name, rows, minute, EVERY_DAY, auto = true, doneToday = day == today)).only()
        }
        is Msg.Food.EditDaily -> {
            val daily = dailies.firstOrNull { it.id == msg.id } ?: return model.only()
            if (day == null || edit?.id == daily.id) return model.only()
            sheet(DailySheet.Edit(daily.id, daily.name, daily.items.map { MealRow(it, it.amount) }, daily.minute, daily.days, daily.auto)).only()
        }
        is Msg.Food.SetDailyTime -> editing { it.copy(minute = msg.minute.coerceIn(0, 24 * 60 - 1)) }
        is Msg.Food.ToggleDailyDay -> editing { if (msg.day !in 1..7) it else it.copy(days = if (msg.day in it.days) it.days - msg.day else (it.days + msg.day).sorted()) }
        is Msg.Food.SetDailyAuto -> editing { it.copy(auto = msg.auto) }
        is Msg.Food.SetDailyAmount -> editing { sheet ->
            val row = sheet.rows.getOrNull(msg.index)
            val old = row?.amount
            if (row == null || old == null) return@editing sheet
            val amount = if (msg.amount.isFinite()) round1(msg.amount.coerceIn(MIN_AMOUNT, MAX_AMOUNT)) else old
            sheet.copy(rows = sheet.rows.mapIndexed { i, it -> if (i == msg.index) it.copy(amount = amount) else it })
        }
        is Msg.Food.RemoveDailyItem -> editing { sheet -> if (msg.index !in sheet.rows.indices) sheet else sheet.copy(rows = sheet.rows.filterIndexed { i, _ -> i != msg.index }) }
        is Msg.Food.SaveDaily -> {
            val sheet = edit ?: return model.only()
            if (msg.name.isBlank() || sheet.rows.isEmpty() || sheet.days.isEmpty()) return model.only()
            val items = sheet.rows.map { row -> row.amount?.let { itemWithAmount(row.saved, it) } ?: row.saved }
            val old = sheet.id?.let { id -> dailies.firstOrNull { it.id == id } }
            if (sheet.id != null && old == null) return sheet(null).only()
            if (old == null) {
                if (dailies.size >= MAX_DAILIES) return model.only()
                // Made of what was eaten today: today is done. Else it starts with its next time to come.
                val from = if (sheet.doneToday) today else firstDay(sheet.minute, env.now, env.zone)
                val daily = dailyWithin(Daily(env.newId(), msg.name, items, sheet.minute, sheet.days, sheet.auto, from)) ?: return model.only()
                sheet(DailySheet.All).withState { state ->
                    state.copy(dailies = state.dailies + daily, dailyDone = if (sheet.doneToday) state.dailyDone + (daily.id to today) else state.dailyDone)
                }.only()
            } else {
                val daily = dailyWithin(old.copy(name = msg.name, items = items, minute = sheet.minute, days = sheet.days, auto = sheet.auto)) ?: return model.only()
                sheet(DailySheet.All).withState { state -> state.copy(dailies = state.dailies.map { if (it.id == daily.id) daily else it }) }.only()
            }
        }
        is Msg.Food.DeleteDaily -> {
            if (dailies.none { it.id == msg.id }) return model.only()
            val gone = model.withState { state -> state.copy(dailies = state.dailies.filter { it.id != msg.id }, dailyDone = state.dailyDone - msg.id) }
            if (edit?.id == msg.id) gone.food { it.copy(sheet = FoodSheet.Daily(DailySheet.All)) }.only() else gone.only()
        }
        is Msg.Food.SwitchDaily -> {
            val daily = dailies.firstOrNull { it.id == msg.id } ?: return model.only()
            if (daily.on == msg.on) return model.only()
            // On again: nothing for the days it was off, and nothing for a time already gone by today.
            val switched = if (msg.on) daily.copy(on = true, from = maxOf(daily.from, firstDay(daily.minute, env.now, env.zone))) else daily.copy(on = false)
            model.withState { state -> state.copy(dailies = state.dailies.map { if (it.id == daily.id) switched else it }) }.only()
        }
        is Msg.Food.LogDaily -> {
            val daily = plannedToday(model).firstOrNull { it.id == msg.id }
            if (daily == null || day != today) return model.only()
            val entries = entriesOfDaily(daily, today, env.now)
            val felt = if (model.state.settings.haptics) listOf(Cmd.Ui(UiEvent.Haptic(Feel.TAP))) else emptyList()
            model.withState { state -> state.copy(foodLog = state.foodLog + entries, dailyDone = state.dailyDone + (daily.id to today)) } and felt
        }
        is Msg.Food.SkipDaily -> {
            val daily = plannedToday(model).firstOrNull { it.id == msg.id }
            if (daily == null || day != today) return model.only()
            model.undo { it.copy(skippedDaily = SkippedDaily(daily.id, model.state.dailyDone[daily.id])) }
                .withState { state -> state.copy(dailyDone = state.dailyDone + (daily.id to today)) } and
                Cmd.Ui(UiEvent.Snackbar("Skipped ${daily.name} today", actionLabel = "Undo", onAction = Msg.Food.UndoSkipDaily, millis = FOOD_UNDO_MS, tag = FOOD_SNACKBAR))
        }
        Msg.Food.UndoSkipDaily -> {
            val skipped = model.undo.skippedDaily ?: return model.only()
            val back = model.undo { it.copy(skippedDaily = null) }
            if (model.state.dailies.none { it.id == skipped.id }) return back.only()
            back.withState { state ->
                state.copy(dailyDone = skipped.done?.let { state.dailyDone + (skipped.id to it) } ?: (state.dailyDone - skipped.id))
            }.let(::withDailies).only()
        }
        Msg.Food.DailyTime -> withDailies(model).only()
        else -> model.only()
    }
}
