package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.feature.food.DiaryChoice
import io.github.alexanderop.eisen.feature.food.MAX_MEAL_NAME
import io.github.alexanderop.eisen.feature.food.mealArt
import io.github.alexanderop.eisen.feature.food.Food
import io.github.alexanderop.eisen.feature.food.FoodEntry
import io.github.alexanderop.eisen.feature.food.FoodGoal
import io.github.alexanderop.eisen.feature.food.FoodIcon
import io.github.alexanderop.eisen.feature.food.key
import io.github.alexanderop.eisen.feature.food.dayMarkdown
import io.github.alexanderop.eisen.feature.food.weightOf
import io.github.alexanderop.eisen.feature.food.FoodSource
import io.github.alexanderop.eisen.feature.food.FoodUnit
import io.github.alexanderop.eisen.feature.food.MAX_AMOUNT
import io.github.alexanderop.eisen.feature.food.MAX_FOOD_QUERY
import io.github.alexanderop.eisen.feature.food.MIN_AMOUNT
import io.github.alexanderop.eisen.feature.food.PRODUCT_REQUESTS_PER_MINUTE
import io.github.alexanderop.eisen.feature.food.ProductAnswer
import io.github.alexanderop.eisen.feature.food.Failure
import io.github.alexanderop.eisen.feature.food.Online
import io.github.alexanderop.eisen.feature.food.SearchEvent
import io.github.alexanderop.eisen.feature.food.searchAfter
import io.github.alexanderop.eisen.feature.food.amountText
import io.github.alexanderop.eisen.feature.food.barcodeProblem
import io.github.alexanderop.eisen.feature.food.dayAfter
import io.github.alexanderop.eisen.feature.food.dayBefore
import io.github.alexanderop.eisen.feature.food.entryOf
import io.github.alexanderop.eisen.feature.food.foodOfEntry
import io.github.alexanderop.eisen.feature.food.foodIconNamed
import io.github.alexanderop.eisen.feature.food.foodWithin
import io.github.alexanderop.eisen.feature.food.goalWithin
import io.github.alexanderop.eisen.feature.food.GoalDirection
import io.github.alexanderop.eisen.feature.food.carbsAndFatFor
import io.github.alexanderop.eisen.feature.food.kcalText
import io.github.alexanderop.eisen.feature.awards.Xp
import io.github.alexanderop.eisen.feature.food.isPastOrToday
import io.github.alexanderop.eisen.feature.food.localDay
import io.github.alexanderop.eisen.feature.food.normalBarcode
import io.github.alexanderop.eisen.feature.food.quickEntry
import io.github.alexanderop.eisen.feature.food.round1
import io.github.alexanderop.eisen.feature.food.startAmount
import io.github.alexanderop.eisen.feature.food.underLimit
import io.github.alexanderop.eisen.feature.food.withRequest
import io.github.alexanderop.eisen.feature.food.entryIds
import io.github.alexanderop.eisen.feature.food.plusDays
import io.github.alexanderop.eisen.feature.food.maxPace
import io.github.alexanderop.eisen.feature.food.weightGoalWithin
import io.github.alexanderop.eisen.feature.food.weekOf
import io.github.alexanderop.eisen.feature.food.atOfDay
import io.github.alexanderop.eisen.feature.food.entryMinute
import io.github.alexanderop.eisen.feature.food.plateItemOf
import io.github.alexanderop.eisen.feature.food.plateItemOfMeal
import io.github.alexanderop.eisen.feature.food.plateItemWithAmount
import io.github.alexanderop.eisen.feature.food.quickPlateItem
import io.github.alexanderop.eisen.feature.food.PictureOrigin

/*
 * The food log: the Food screen, its sheets, the scanner's answer and Open Food Facts. The one place the Food
 * screen and its sheet change; the lookup and the online search have machines of their own, [lookupAfter] and
 * [onlineAfter]. Every food Msg reads the clock and the time zone, so "today" is the day the phone is in.
 */

internal fun food(msg: Msg.Food, model: Model, env: Env): Next {
    val current = model.followToday(env)
    val (next, cmds) = foodStep(msg, current, env)
    if (msg is Msg.Food.ChoosePhoto) {
        val event = (cmds.singleOrNull() as? Cmd.Ui)?.event as? UiEvent.TakePhoto
        val food = next.food
        if (event != null && food.day != null) {
            val form = (food.sheet as? FoodSheet.Photo)?.form
            val request = PendingPhoto(env.newId(), event.purpose, event.source, food.day, food.followToday,
                food.add?.query, form?.name, form?.barcode, form?.direct == true, form?.icon, form?.note, form?.draft, food.add?.minute)
            return next.food { it.copy(photo = request) } and cmds
        }
    }
    // Ignore stale taps even when the clock crossed midnight. The midnight alarm itself always advances the day.
    if (msg != Msg.Food.DailyTime && msg != Msg.Food.Open && cmds.isEmpty() &&
        (next === current || next.copy(now = current.now, zone = current.zone) == current)) return model.only()
    return next to cmds
}

internal fun Model.followToday(env: Env): Model {
    if (food.day == null || !food.followToday) return this
    val day = localDay(env.now, env.zone)
    return if (food.day == day) this else copy(now = env.now, zone = env.zone, food = food.copy(day = day))
}

/** Both entry points apply the same limits and reconcile the weight plan with today's trend. */
internal fun saveNutritionGoal(model: Model, msg: Msg.Food.SaveGoal): Model {
    val plan = msg.weight?.let {
        weightGoalWithin(model.state.weightGoal.copy(direction = it.direction, pace = it.pace, adjust = it.adjust), maxPace(trendNow(model)))
    }
    val goal = goalWithin(FoodGoal(msg.kcal, msg.protein, msg.carbs, msg.fat))
    return model.withState { withGoalChange(model, it.copy(foodGoal = goal, weightGoal = plan ?: it.weightGoal)) }
}

private fun foodStep(msg: Msg.Food, model: Model, env: Env): Next {
    val timed = model.copy(now = env.now, zone = env.zone)
    val today = localDay(env.now, env.zone)
    val open = model.food.day != null
    val add = model.food.add
    return when (msg) {
        is Msg.Food.ResumePhoto -> if (!open || model.food.sheet != null || add != null) model.only()
            else timed.food(msg.request::resume).followToday(env).only()
        is Msg.Food.PhotoResult -> if (msg.id != model.food.photo?.id) model.only()
            else when (val answer = msg.answer) {
                Msg.Food.PhotoChosen, Msg.Food.PhotoCancelled, is Msg.Food.LabelRecognized, is Msg.Food.LabelFailed,
                is Msg.Food.DishRead, is Msg.Food.DishFailed -> foodStep(answer, model, env)
                else -> model.only()
            }
        Msg.Food.Open -> timed.onFoodTab(today).food { it.copy(day = today, followToday = true, add = null, sheet = null) }.only()
        // The phone is asked for its model each time: it may have come, or gone, since the last one.
        Msg.Food.OpenAdd -> addAfter(AddEvent.Open, timed.onFoodTab(today)).let { (next, cmds) -> if (next.food.add == null) next and cmds else next and cmds + Cmd.CheckDishAi }
        Msg.Food.OpenScan -> timed.onFoodTab(today).food { it.copy(day = today, followToday = true, add = null, sheet = null) } and Cmd.Ui(UiEvent.ScanBarcode)
        Msg.Food.CloseAdd -> addAfter(AddEvent.Close, model)
        Msg.Food.PreviousWeek -> if (add != null) model.only() else model.food.day?.let { day -> timed.food { it.copy(day = plusDays(day, -7), followToday = false) }.only() } ?: model.only()
        // The week after, on the same weekday, or on today when that is still to come. Nothing from the week of today.
        Msg.Food.NextWeek -> {
            val day = model.food.day ?: return model.only()
            if (add != null || today in weekOf(day)) return model.only()
            val next = plusDays(day, 7)
            timed.food { it.copy(day = if (isPastOrToday(next, today)) next else today, followToday = next >= today) }.only()
        }
        Msg.Food.Scan -> when {
            add != null -> addAfter(AddEvent.Scan, timed)
            open -> model and Cmd.Ui(UiEvent.ScanBarcode)
            else -> model.only()
        }
        is Msg.Food.Scanned -> {
            // Consume a single result even when the lookup is instant. A second callback must not reset an edited portion.
            if (add != null && add.barcodeMode != BarcodeMode.SCANNING) return model.only()
            val ready = if (add == null) timed.onFoodTab(today) else addAfter(AddEvent.ScanEnded(), timed).first
            val code = normalBarcode(msg.barcode)
            if (code.isEmpty()) ready.only() else lookupAfter(ready, LookupEvent.Start(code), env)
        }
        is Msg.Food.ScanFailed -> when {
            add != null -> addAfter(AddEvent.ScanEnded(if (msg.why == ScanFailure.CANCELLED) null else scanNote(msg.why)), timed)
            else -> timed.onFoodTab(today).food { it.copy(sheet = FoodSheet.Barcode(scanNote(msg.why))) }.only()
        }
        Msg.Food.TypeBarcode -> when {
            add != null -> addAfter(AddEvent.Type, timed)
            open -> timed.food { it.copy(sheet = FoodSheet.Barcode()) }.only()
            else -> model.only()
        }
        is Msg.Food.LookUp -> {
            val code = msg.barcode.trim()
            if (!open || barcodeProblem(code) != null) model.only() else lookupAfter(timed, LookupEvent.Start(normalBarcode(code), direct = add?.barcodeMode == BarcodeMode.TYPING), env)
        }
        Msg.Food.ReadProduct -> {
            val sheet = model.food.sheet as? FoodSheet.Amount ?: return model.only()
            model.only().readProduct(sheet.food)
        }
        is Msg.Food.ProductDetails -> {
            val code = msg.barcode
            if (code !in model.food.loadingProducts) return model.only()
            if (!msg.online && msg.json == null && underLimit(model.food.lookups, env.now, PRODUCT_REQUESTS_PER_MINUTE)) {
                return model.food { it.copy(lookups = withRequest(it.lookups, env.now)) } and Cmd.ProductDetails(code, true)
            }
            val shown = (model.food.sheet as? FoodSheet.Amount)?.food?.barcode
            model.food {
                it.copy(loadingProducts = it.loadingProducts - code,
                    productDetails = if (shown == code && msg.json != null) code to msg.json else it.productDetails)
            }.only()
        }
        is Msg.Food.Looked -> lookupAfter(model, LookupEvent.Answer(normalBarcode(msg.barcode), msg.answer), env)
        Msg.Food.Retry -> lookupAfter(timed, LookupEvent.Retry, env)
        is Msg.Food.Pick -> pickFood(timed, msg.foodId, direct = false, env)
        is Msg.Food.PlateAdd -> pickFood(timed, msg.foodId, direct = true, env)
        is Msg.Food.SetAmount -> {
            val sheet = model.food.sheet as? FoodSheet.Amount ?: return model.only()
            val amount = if (msg.amount.isFinite()) round1(msg.amount.coerceIn(MIN_AMOUNT, MAX_AMOUNT)) else sheet.amount
            if (amount == sheet.amount) model.only() else model.food { it.copy(sheet = sheet.copy(amount = amount)) }.only()
        }
        is Msg.Food.SetTime -> {
            val minute = msg.minute.coerceIn(0, 24 * 60 - 1)
            val sheet = model.food.sheet
            when {
                sheet is FoodSheet.Amount && (sheet.target is AmountFor.Entry || sheet.target == AmountFor.Log) ->
                    if (minute == sheet.minute) model.only() else model.food { it.copy(sheet = sheet.copy(minute = minute)) }.only()
                sheet == null && add != null && model.food.plate.isNotEmpty() ->
                    if (minute == add.minute) model.only() else model.food { it.copy(add = add.copy(minute = minute)) }.only()
                else -> model.only()
            }
        }
        Msg.Food.ConfirmAmount -> confirmAmount(timed, env, today)
        is Msg.Food.OpenEntry -> {
            val entry = model.state.foodLog.firstOrNull { it.id == msg.id }
            if (!open || add != null || entry == null) return model.only()
            val sheet = sheetOf(model, entry, AmountFor.Entry(entry.id))
            timed.food { it.copy(sheet = if (sheet is FoodSheet.Amount) sheet.copy(minute = entryMinute(entry, env.zone)) else sheet) }.only()
        }
        is Msg.Food.OpenPlateItem -> {
            val item = model.food.plate.firstOrNull { it.entry.id == msg.id }
            if (add == null || item == null) return model.only()
            timed.food { it.copy(sheet = sheetOf(model, item.entry, AmountFor.OnPlate(item.entry.id), item.food)) }.only()
        }
        is Msg.Food.DeleteEntry -> deleteEntries(model, setOf(msg.id))
        is Msg.Food.ChangeGroupTime -> {
            val group = openFoodDay(model)?.groups?.firstOrNull { it.entries.map(FoodEntry::id) == msg.ids }
                ?: return model.only()
            if (add != null || model.food.sheet != null || msg.minute !in 0..1439) return model.only()
            val ids = group.entries.mapTo(mutableSetOf(), FoodEntry::id)
            timed.withState { state ->
                state.copy(foodLog = state.foodLog.map { entry ->
                    if (entry.id in ids) entry.copy(at = timeOf(entry, msg.minute, env)) else entry
                })
            }.only()
        }
        is Msg.Food.DiaryPreferences -> model.withState {
            it.copy(settings = it.settings.copy(groupFoods = msg.group, recognizeMeals = msg.recognize))
        }.only()
        is Msg.Food.EditGroup -> {
            val choice = DiaryChoice(name = msg.name?.trim()?.take(MAX_MEAL_NAME)?.ifBlank { null }, picture = mealArt(msg.picture)?.key)
            changeDiary(model, msg.ids, "Meal updated") {
                choice.copy(combinedId = it.diary?.combinedId).takeUnless { updated -> updated == DiaryChoice() }
            }
        }
        is Msg.Food.Combine -> {
            if (add != null || model.food.sheet != null || msg.ids.size < 2) return model.only()
            val day = openFoodDay(model) ?: return model.only()
            val groups = day.groups.filter { group -> group.entries.any { it.id in msg.ids } }
            val entries = groups.flatMap { it.entries }
            // Only complete, still visible rows of the open day can be combined.
            if (groups.size < 2 || entries.map { it.id }.toSet() != msg.ids) return model.only()
            val custom = entries.firstNotNullOfOrNull { it.diary?.takeIf { d -> d.name != null || d.picture != null } }
            val choice = DiaryChoice(name = custom?.name, picture = custom?.picture, combinedId = env.newId())
            updateChoices(model, entries, "Meal combined") { choice }
        }
        is Msg.Food.Separate -> {
            if (msg.selected.isEmpty() || !msg.ids.containsAll(msg.selected)) return model.only()
            changeDiary(model, msg.ids, if (msg.selected.size == 1) "Ingredient separated" else "Ingredients separated") {
                if (it.id in msg.selected) DiaryChoice(separate = true) else it.diary
            }
        }
        Msg.Food.UndoGroup -> model.restoreChoices(model.undo.diaryChoices).undo { it.copy(diaryChoices = emptyMap()) }.only()
        is Msg.Food.DeleteGroup -> {
            val group = openFoodDay(model)?.groups?.firstOrNull { it.entries.map(FoodEntry::id) == msg.ids }
                ?: return model.only()
            deleteEntries(model, group.entries.map(FoodEntry::id).toSet())
        }
        Msg.Food.UndoDeleteEntry -> {
            val deleted = model.undo.deletedFoodEntries
            if (deleted.isEmpty()) return model.only()
            val back = model.undo { it.copy(deletedFoodEntries = emptyList()) }
            val entries = back.state.foodLog.toMutableList()
            val ids = entries.mapTo(mutableSetOf()) { it.id }
            for ((entry, index) in deleted) if (ids.add(entry.id)) entries.add(index.coerceAtMost(entries.size), entry)
            back.withState { it.copy(foodLog = entries) }.only()
        }
        is Msg.Food.AddAgain -> addAgain(timed, msg, env, today)
        Msg.Food.UndoAgain -> {
            val id = model.undo.againEntry ?: return model.only()
            model.undo { it.copy(againEntry = null) }.withState { state -> state.copy(foodLog = state.foodLog.filter { it.id != id }) }.only()
        }
        // On the add screen a quick entry goes on the plate, on the day it is logged at once.
        Msg.Food.OpenQuick -> when {
            open -> timed.food { it.copy(sheet = FoodSheet.Quick(if (add != null) AmountFor.Plate else AmountFor.Log)) }.only()
            model.nav.tab == Tab.HOME -> timed.onFoodTab(today).food {
                it.copy(day = today, followToday = true, add = null, sheet = FoodSheet.Quick(AmountFor.Log))
            }.only()
            else -> model.only()
        }
        is Msg.Food.SaveQuick -> saveQuick(timed, msg, env, today)
        is Msg.Food.NewOwn -> if (!open) model.only() else timed.food { it.copy(sheet = FoodSheet.Own(name = msg.name.trim())) }.only()
        is Msg.Food.EditOwn -> {
            val own = model.state.foods.firstOrNull { it.id == msg.id && it.source == FoodSource.OWN }
            if (!open || own == null) model.only() else timed.food { it.copy(sheet = FoodSheet.Own(id = msg.id, icon = own.icon)) }.only()
        }
        is Msg.Food.SaveOwn -> saveOwn(timed, msg, env)
        is Msg.Food.DeleteOwn -> {
            if (model.state.foods.none { it.id == msg.id && it.source == FoodSource.OWN }) return model.only()
            val sheet = model.food.sheet
            val new = (sheet as? FoodSheet.Amount)?.let { it.food.id == msg.id && (it.target == AmountFor.Log || it.target == AmountFor.Plate) } == true
            val stays = sheet !is FoodSheet.Own && !new
            // What was logged of it, and what is on the plate, stays as it was: they keep their own numbers.
            timed.withState { state -> state.copy(foods = state.foods.filter { it.id != msg.id }) }.food { it.copy(sheet = if (stays) sheet else null) }.only()
        }
        is Msg.Food.DishAiChecked, Msg.Food.ReadDish, Msg.Food.DownloadDishAi, Msg.Food.DishAiDownloadFailed, is Msg.Food.DishRead,
        is Msg.Food.DishFailed, Msg.Food.PutDish, is Msg.Food.SearchDish,
        -> dishAfter(msg, model, env)
        // The camera and the photo picker serve the label and the dish: the sheet that is open says which.
        is Msg.Food.ReadLabel, is Msg.Food.ChoosePhoto, Msg.Food.PhotoChosen, Msg.Food.PhotoCancelled, is Msg.Food.LabelRecognized,
        Msg.Food.ApplyLabel, is Msg.Food.LabelFailed, Msg.Food.RetryPhoto, Msg.Food.TypeItIn,
        -> if (model.food.sheet is FoodSheet.Dish) dishAfter(msg, model, env) else labelAfter(msg, model)
        Msg.Food.OpenIcons -> iconAfter(IconEvent.Open, model)
        is Msg.Food.PickIcon -> iconAfter(IconEvent.Pick(msg.icon), model)
        Msg.Food.CloseIcons -> iconAfter(IconEvent.Close, model)
        Msg.Food.OpenGoal -> if (!open || add != null) model.only() else timed.food { it.copy(sheet = FoodSheet.Goal) }.only()
        is Msg.Food.SaveGoal -> {
            if (model.food.sheet != FoodSheet.Goal) return model.only()
            saveNutritionGoal(timed, msg).food { it.copy(sheet = null) }.only()
        }
        is Msg.Food.SetExtra -> setExtra(timed, msg.kcal).only()
        is Msg.Food.FixPlan -> {
            val mismatch = planMismatch(model) ?: return model.only()
            val goal = model.state.foodGoal
            val weight = model.state.weightGoal
            val (kcal, plan) = when (msg.choice) {
                PlanFix.SWITCH -> mismatch.fix to weight.copy(pace = mismatch.pace)
                PlanFix.SLOWER -> (mismatch.slower ?: mismatch.fix) to weight.copy(pace = if (mismatch.slower != null) SLOWER_PACE else mismatch.pace)
                PlanFix.FLIP -> mismatch.goal to weight.copy(direction = mismatch.flip, pace = if (mismatch.flip == GoalDirection.MAINTAIN) 0.0 else mismatch.flipPace)
            }
            // Carbs and fat that were set are filled from the rest again, as the check-in does.
            val fill = if (goal.carbs != null && goal.fat != null) carbsAndFatFor(kcal, goal.protein ?: 0) else null
            val after = withGoalChange(
                timed,
                model.state.copy(
                    foodGoal = goalWithin(goal.copy(kcal = kcal, carbs = fill?.first ?: goal.carbs, fat = fill?.second ?: goal.fat)),
                    weightGoal = weightGoalWithin(plan, maxPace(trendNow(model))),
                ),
            )
            val earned = !planXpEarned(model.state) && planXpEarned(after)
            timed.withState { after } and Cmd.Ui(UiEvent.Snackbar("Plan: ${kcalText(kcal)} kcal a day${if (earned) " · +${Xp.PLAN} XP" else ""}", tag = WEIGHT_SNACKBAR))
        }
        is Msg.Food.Search -> {
            if (add == null) return model.only()
            val query = msg.query.take(MAX_FOOD_QUERY)
            if (query == add.query) model.only() else model.food { it.copy(add = add.copy(query = query)) }.only()
        }
        Msg.Food.SubmitSearch -> onlineAfter(timed, SearchEvent.Submit(add?.query.orEmpty()), env)
        is Msg.Food.Searched -> onlineAfter(model, SearchEvent.Answer(msg.request, msg.answer), env)
        Msg.Food.OpenCredit -> if (!open) model.only() else timed.food { it.copy(sheet = FoodSheet.Credit) }.only()
        is Msg.Food.CopyText -> if (msg.text.isBlank()) model.only() else model and listOf(Cmd.Ui(UiEvent.CopyText(msg.text)))
        is Msg.Food.ReviewPicture -> {
            val food = knownFood(model, msg.foodId) ?: return model.only()
            if (model.state.foodLog.none { it.foodId == food.id }) return model.only()
            model.withPicture(food.copy(icon = msg.icon, pictureOrigin = msg.origin)).only()
        }
        // The day on screen as Markdown. Nothing of the app changes: the text is worked out again for "Share".
        Msg.Food.CopyDay, Msg.Food.ShareDay -> {
            val day = openFoodDay(model) ?: return model.only()
            if (day.entries.isEmpty()) return model and Cmd.Ui(UiEvent.Snackbar("Nothing is logged on this day."))
            val text = dayMarkdown(day.day, day.entries, day.goal, model.zone, weightOf(model.state.weights, day.day), model.state.settings.unit)
            if (msg == Msg.Food.ShareDay) model and Cmd.Ui(UiEvent.ShareText(text))
            else model and listOf(Cmd.Ui(UiEvent.CopyText(text)), Cmd.Ui(UiEvent.Snackbar("Copied as Markdown", actionLabel = "Share", onAction = Msg.Food.ShareDay)))
        }
        Msg.Food.CloseSheet -> {
            val sheet = model.food.sheet ?: return model.only()
            if (sheet is FoodSheet.Photo && sheet.form != null) model.food { it.copy(sheet = sheet.form, photo = null) }.only()
            else addAfter(AddEvent.SheetClosed, model.food { it.copy(sheet = null) })
        }
        // A bar of the week: that day, never one to come.
        is Msg.Food.OpenDay -> if (!isPastOrToday(msg.day, today)) model.only() else timed.onFoodTab(today).food { it.copy(day = msg.day, followToday = msg.day == today, add = null, sheet = null) }.only()
        is Msg.Food.PlateMeal -> {
            val meal = model.state.meals.firstOrNull { it.id == msg.id }
            if (add == null || meal == null) return model.only()
            plateAfter(PlateEvent.Put(meal.items.zip(entryIds(env.newId(), meal.items.size), ::plateItemOfMeal)), model.food { it.copy(sheet = null) }, env)
        }
        is Msg.Food.RemovePlateItem -> plateAfter(PlateEvent.Remove(msg.id), model, env)
        Msg.Food.ClearPlate -> plateAfter(PlateEvent.Clear, model, env)
        Msg.Food.LogPlate -> plateAfter(PlateEvent.Log, timed, env)
        Msg.Food.OpenMeals, Msg.Food.NewMeal, is Msg.Food.NewMealOf, is Msg.Food.TogglePick, is Msg.Food.SaveNewMeal, is Msg.Food.EditMeal,
        is Msg.Food.SetMealAmount, is Msg.Food.RemoveMealItem, is Msg.Food.SaveMeal, is Msg.Food.DeleteMeal,
        is Msg.Food.Usual, is Msg.Food.UsualSeen, Msg.Food.RestoreSuggestions, Msg.Food.LogAdjusted, Msg.Food.RememberPortions, is Msg.Food.SaveUsual,
        is Msg.Food.AddMeal, Msg.Food.CopyDayBefore, Msg.Food.UndoAdded,
        -> mealAfter(msg, timed, env)
        Msg.Food.OpenDailies, is Msg.Food.SchedulePattern, is Msg.Food.DismissPattern, is Msg.Food.ScheduleFood, is Msg.Food.ScheduleMeal, is Msg.Food.NewDaily, is Msg.Food.EditDaily, is Msg.Food.SetDailyTime, is Msg.Food.ToggleDailyDay,
        is Msg.Food.SetDailyAuto, is Msg.Food.SetDailyAmount, is Msg.Food.RemoveDailyItem, is Msg.Food.SaveDaily, is Msg.Food.DeleteDaily,
        is Msg.Food.SwitchDaily, is Msg.Food.LogDaily, is Msg.Food.SkipDaily, Msg.Food.UndoDaily, Msg.Food.DailyTime,
        -> dailyAfter(msg, timed, env)
    }
}

/**
 * The sheet that changes [entry] (of the log, or an item of the plate, as [target] says): its add sheet, worked out from
 * [food] or the food it was logged of, or from its own numbers when that food is gone; quick kcal has none.
 */
private fun sheetOf(model: Model, entry: FoodEntry, target: AmountFor, food: Food? = null): FoodSheet {
    val amount = entry.amount
    val per100 = food ?: entry.foodId?.let { knownFood(model, it) } ?: foodOfEntry(entry)
    return if (amount == null || per100 == null) FoodSheet.Quick(target) else FoodSheet.Amount(per100, amount, target)
}

/**
 * A food of the add screen: a tap opens its add sheet for the plate, a `+` ([direct]) puts it on the plate at its usual
 * amount. A hit of the online search without its numbers is looked up by its barcode first.
 */
private fun pickFood(model: Model, id: String, direct: Boolean, env: Env): Next {
    val add = model.food.add ?: return model.only()
    val hit = (add.online as? Online.Results)?.hits?.firstOrNull { it.id == id }
    val found = knownFood(model, id) ?: hit?.food
    return when {
        found != null -> landed(model, found, direct, env)
        // The search did not carry its calories: the product is looked up by its barcode, which has them.
        hit != null -> lookupAfter(model, LookupEvent.Start(hit.barcode, direct), env)
        else -> model.only()
    }
}

private fun scanNote(why: ScanFailure): String = when (why) {
    ScanFailure.CANCELLED -> "No barcode scanned. Type its digits instead."
    ScanFailure.INSTALLING -> "Google Play services is downloading the scanner, once. Type this barcode, and tap Scan again in a minute."
    ScanFailure.UNAVAILABLE -> "This phone has no scanner from Google Play services. Type the barcode instead."
    ScanFailure.FAILED -> "The scanner did not work. Type the barcode instead."
}

/**
 * The Food tab on screen, on the day it shows or on [today] when it was not showing. The tab and its day go together:
 * the day is null on every other tab (see `nav` in Update.kt).
 */
internal fun Model.onFoodTab(today: String): Model =
    nav { it.copy(tab = Tab.FOOD) }.food { it.copy(day = it.day ?: today) }

/** The day what is logged now goes to: the one the Food screen shows, else today. */
private fun logDay(model: Model, today: String): String = model.food.day ?: today

/** A food the phone knows: one it keeps (scanned or own) or a plain one, with the picture the lifter chose for it. */
fun knownFood(model: Model, id: String): Food? =
    model.state.foods.firstOrNull { it.id == id } ?: model.plainFoods.firstOrNull { it.id == id }?.let { withPlainIcon(model, it) }

/** A plain food with the picture the lifter chose for it, if he chose one. */
internal fun withPlainIcon(model: Model, food: Food): Food =
    model.state.plainIcons[food.id]?.let(::foodIconNamed)?.let { food.copy(icon = it, pictureOrigin = PictureOrigin.CHOSEN) } ?: food

/** The plain foods, each with the picture the lifter chose for it. */
fun plainFoodsOf(model: Model): List<Food> =
    if (model.state.plainIcons.isEmpty()) model.plainFoods else model.plainFoods.map { withPlainIcon(model, it) }

/** The food the phone keeps for [barcode], the lifter's own before a scanned one. */
fun foodWithBarcode(model: Model, barcode: String): Food? =
    model.state.foods.filter { it.barcode == barcode }.minByOrNull { if (it.source == FoodSource.OWN) 0 else 1 }

/** [food] kept by the phone: a product of Open Food Facts once found needs no network again. Plain foods are the app's. */
internal fun Model.keeping(food: Food): Model {
    if (food.source == FoodSource.PLAIN) return this
    val kept = foodWithin(food)
    return withState { state ->
        val others = state.foods.filter { it.id != kept.id }
        if (state.foods.any { it == kept }) state else state.copy(foods = others + kept)
    }
}

private fun confirmAmount(model: Model, env: Env, today: String): Next {
    val sheet = model.food.sheet as? FoodSheet.Amount ?: return model.only()
    val log = model.state.foodLog
    val closed = model.food { it.copy(sheet = null) }
    return when (val target = sheet.target) {
        AmountFor.Log -> {
            val day = logDay(model, today)
            val at = sheet.minute?.let { atOfDay(day, it, env.zone) } ?: env.now
            val entry = entryOf(sheet.food, sheet.amount, env.newId(), at, day)
            added(closed.keeping(sheet.food), listOf(entry), "Logged 1 food")
        }
        AmountFor.Plate -> plateAfter(PlateEvent.Put(listOf(plateItemOf(sheet.food, sheet.amount, env.newId()))), closed, env)
        is AmountFor.Entry -> {
            val old = log.firstOrNull { it.id == target.id } ?: return closed.only()
            val at = timeOf(old, sheet.minute, env)
            // Only its time changed: it keeps the numbers it was logged with, also when its food was edited since.
            val changed = if (sheet.amount == old.amount) old.copy(at = at)
                else entryOf(sheet.food, sheet.amount, old.id, at, old.day).copy(name = old.name, foodId = old.foodId, unit = old.unit, daily = old.daily, diary = old.diary)
            closed.withState { state -> state.copy(foodLog = state.foodLog.map { if (it.id == target.id) changed else it }) }.only()
        }
        is AmountFor.OnPlate -> {
            val item = model.food.plate.firstOrNull { it.entry.id == target.id } ?: return closed.only()
            plateAfter(PlateEvent.Change(plateItemWithAmount(item, sheet.food, sheet.amount)), closed, env)
        }
    }
}

/** When [entry] was eaten once its time of day is set to [minute]: on its own day, so it has a time from then on. */
private fun timeOf(entry: FoodEntry, minute: Int?, env: Env): Long =
    if (minute == null || minute == entryMinute(entry, env.zone)) entry.at else atOfDay(entry.day, minute, env.zone) ?: entry.at

private fun Model.restoreChoices(choices: Map<String, DiaryChoice?>): Model = withState { state ->
    state.copy(foodLog = state.foodLog.map { if (it.id in choices) it.copy(diary = choices[it.id]) else it })
}

private fun changeDiary(model: Model, ids: List<String>, text: String, choice: (FoodEntry) -> DiaryChoice?): Next {
    val group = openFoodDay(model)?.groups?.firstOrNull { it.entries.size > 1 && it.entries.map(FoodEntry::id) == ids }
        ?: return model.only()
    return updateChoices(model, group.entries, text, choice)
}

private fun updateChoices(model: Model, entries: List<FoodEntry>, text: String, choice: (FoodEntry) -> DiaryChoice?): Next {
    val before = entries.associate { it.id to it.diary }
    val after = entries.associate { it.id to choice(it) }
    if (before == after) return model.only()
    return model.restoreChoices(after).undo { it.copy(diaryChoices = before) } and
        listOf(Cmd.Ui(UiEvent.Snackbar(text, actionLabel = "Undo", onAction = Msg.Food.UndoGroup, millis = FOOD_UNDO_MS, tag = FOOD_SNACKBAR)))
}

private fun deleteEntries(model: Model, ids: Set<String>): Next {
    val deleted = model.state.foodLog.mapIndexedNotNull { index, entry ->
        if (entry.id in ids) DeletedFoodEntry(entry, index) else null
    }
    if (deleted.isEmpty()) return model.only()
    val name = deleted.singleOrNull()?.entry?.name ?: "${deleted.size} foods"
    val felt = if (model.state.settings.haptics) listOf(Cmd.Ui(UiEvent.Haptic(Feel.TAP))) else emptyList()
    val target = when (val sheet = model.food.sheet) {
        is FoodSheet.Amount -> sheet.target
        is FoodSheet.Quick -> sheet.target
        else -> null
    }
    val closed = if (target is AmountFor.Entry && target.id in ids) model.food { it.copy(sheet = null) } else model
    return closed.withState { state -> state.copy(foodLog = state.foodLog.filterNot { it.id in ids }) }
        .undo { it.copy(deletedFoodEntries = deleted) } and
        felt + recordDeleted("Deleted $name", Msg.Food.UndoDeleteEntry, FOOD_SNACKBAR)
}

private fun addAgain(model: Model, msg: Msg.Food.AddAgain, env: Env, today: String): Next {
    val food = knownFood(model, msg.foodId) ?: return model.only()
    if (model.food.day == null) return model.only()
    val entry = entryOf(food, msg.amount, env.newId(), env.now, logDay(model, today))
    val felt = if (model.state.settings.haptics) listOf(Cmd.Ui(UiEvent.Haptic(Feel.TAP))) else emptyList()
    val text = "Added ${entry.name}, ${amountText(entry.amount ?: 0.0, entry.unit)}"
    // One tap is easy to make by mistake: it can be taken back.
    return model.withState { it.copy(foodLog = it.foodLog + entry) }.undo { it.copy(againEntry = entry.id) }.food { it.copy(sheet = null) } and
        felt + model.foodConfirmation(text, listOf(entry), Msg.Food.UndoAgain)
}

private fun saveQuick(model: Model, msg: Msg.Food.SaveQuick, env: Env, today: String): Next {
    val sheet = model.food.sheet as? FoodSheet.Quick ?: return model.only()
    if (msg.kcal <= 0) return model.only()
    val closed = model.food { it.copy(sheet = null) }
    return when (val target = sheet.target) {
        AmountFor.Log -> {
            val day = logDay(model, today)
            val at = msg.minute?.let { atOfDay(day, it, env.zone) } ?: env.now
            val entry = quickEntry(msg.kcal, msg.protein, msg.name, env.newId(), at, day)
            closed.withState { it.copy(foodLog = it.foodLog + entry) }.only()
        }
        AmountFor.Plate -> plateAfter(PlateEvent.Put(listOf(quickPlateItem(msg.kcal, msg.protein, msg.name, env.newId()))), closed, env)
        is AmountFor.Entry -> {
            val old = model.state.foodLog.firstOrNull { it.id == target.id } ?: return closed.only()
            val changed = quickEntry(msg.kcal, msg.protein, msg.name, old.id, timeOf(old, msg.minute, env), old.day).copy(daily = old.daily, diary = old.diary)
            closed.withState { state -> state.copy(foodLog = state.foodLog.map { if (it.id == target.id) changed else it }) }.only()
        }
        is AmountFor.OnPlate -> {
            if (model.food.plate.none { it.entry.id == target.id }) return closed.only()
            plateAfter(PlateEvent.Change(quickPlateItem(msg.kcal, msg.protein, msg.name, target.id)), closed, env)
        }
    }
}

private fun saveOwn(model: Model, msg: Msg.Food.SaveOwn, env: Env): Next {
    val sheet = model.food.sheet as? FoodSheet.Own ?: return model.only()
    if (msg.name.isBlank()) return model.only()
    val old = sheet.id?.let { id -> model.state.foods.firstOrNull { it.id == id && it.source == FoodSource.OWN } }
    if (sheet.id != null && old == null) return model.food { it.copy(sheet = null) }.only()
    // An optional number left at 0 is not given.
    fun given(value: Double?) = value?.takeIf { it > 0 }
    val food = foodWithin(
        Food(
            id = old?.id ?: "own:${env.newId()}",
            name = msg.name,
            brand = old?.brand.orEmpty(),
            barcode = old?.barcode ?: sheet.barcode,
            kcal = msg.kcal,
            protein = msg.protein,
            carbs = given(msg.carbs),
            fat = given(msg.fat),
            // A label read from a photo may be per 100 ml.
            unit = old?.unit ?: sheet.read?.unit ?: FoodUnit.G,
            serving = given(msg.serving),
            pack = old?.pack,
            source = FoodSource.OWN,
            icon = sheet.icon,
            pictureOrigin = sheet.icon?.let { PictureOrigin.CHOSEN },
        ),
    )
    // Entries already logged keep their numbers; only the food changes. Then it can be logged, or it goes on the plate.
    val saved = model.withState { state ->
        if (old != null) state.copy(foods = state.foods.map { if (it.id == food.id) food else it }) else state.copy(foods = state.foods + food)
    }
    return landed(saved, food, direct = sheet.direct, env)
}

/** Show the local portion immediately. Only a missing full product needs a network request. */
private fun Next.readProduct(food: Food): Next {
    val code = food.barcode ?: return this
    if (food.source != FoodSource.SCANNED || barcodeProblem(code) != null ||
        code in first.food.loadingProducts || first.food.productDetails?.first == code) return this
    return first.food { it.copy(loadingProducts = it.loadingProducts + code) } and (second + Cmd.ProductDetails(code, false))
}

/**
 * Where a food goes once it is known (picked, found by its barcode, saved as an own food): without the add screen its
 * add sheet opens to log it; on the add screen its add sheet opens for the plate, or, [direct], it goes straight onto
 * the plate at its usual amount and a run of typed barcodes goes on with the next one.
 */
internal fun landed(model: Model, food: Food, direct: Boolean, env: Env): Next {
    val start = startAmount(food, model.state.foodLog)
    val add = model.food.add
    return when {
        add == null -> model.food { it.copy(sheet = FoodSheet.Amount(food, start)) }.only()
        !direct -> model.food { it.copy(sheet = FoodSheet.Amount(food, start, AmountFor.Plate)) }.only()
        else -> {
            val (put, cmds) = plateAfter(PlateEvent.Put(listOf(plateItemOf(food, start, env.newId()))), model.food { it.copy(sheet = null) }, env)
            // A full plate ends the run: its snackbar says why.
            if (put.food.plate == model.food.plate) addAfter(AddEvent.SheetClosed, put).let { (ended, more) -> ended to cmds + more }
            else addAfter(AddEvent.Landed(food.name), put).let { (next, more) -> next to cmds + more }.readProduct(food)
        }
    }
}

// The pictures

internal sealed interface IconEvent {
    data object Open : IconEvent
    data class Pick(val icon: FoodIcon) : IconEvent
    data object Close : IconEvent
}

/**
 * Whether the add sheet [sheet] offers its food's picture to change: for a food the phone knows, or one it is about to
 * log or put on the plate (a hit of the search, kept once it is logged). Not for an entry whose food is gone.
 */
fun canPickIcon(model: Model, sheet: FoodSheet.Amount): Boolean =
    sheet.target == AmountFor.Log || sheet.target == AmountFor.Plate || knownFood(model, sheet.food.id) != null

/** Plain foods keep overrides separately. Unlogged search hits travel with their sheet until saved. */
private fun Model.withPicture(food: Food): Model {
    val current = this.food.sheet as? FoodSheet.Amount
    val shown = if (current?.food?.id == food.id) {
        val updated = current.food.copy(icon = food.icon, pictureOrigin = food.pictureOrigin)
        food { it.copy(sheet = current.copy(food = updated)) }
    } else this
    return when {
        state.foods.any { it.id == food.id } -> shown.withState { state ->
            state.copy(foods = state.foods.map {
                if (it.id == food.id) it.copy(icon = food.icon, pictureOrigin = food.pictureOrigin) else it
            })
        }
        plainFoods.any { it.id == food.id } -> shown.withState { state ->
            val overrides = if (food.pictureOrigin == PictureOrigin.CHOSEN && food.icon != null)
                state.plainIcons + (food.id to food.icon.key) else state.plainIcons - food.id
            state.copy(plainIcons = overrides)
        }
        else -> shown
    }
}

/** The grid of pictures after [event]. The one place it changes, see [IconPicker]. A picture changes no number. */
internal fun iconAfter(event: IconEvent, model: Model): Next {
    val sheet = model.food.sheet
    fun with(next: FoodSheet) = model.food { it.copy(sheet = next) }
    return when (sheet) {
        is FoodSheet.Own -> when (event) {
            IconEvent.Open -> if (sheet.picker == IconPicker.Open) model.only() else with(sheet.copy(picker = IconPicker.Open)).only()
            IconEvent.Close -> if (sheet.picker == IconPicker.Closed) model.only() else with(sheet.copy(picker = IconPicker.Closed)).only()
            // The form keeps it until "Save food".
            is IconEvent.Pick -> if (sheet.picker == IconPicker.Closed) model.only() else with(sheet.copy(icon = event.icon, picker = IconPicker.Closed)).only()
        }
        is FoodSheet.Amount -> when (event) {
            IconEvent.Open -> if (sheet.picker == IconPicker.Open || !canPickIcon(model, sheet)) model.only() else with(sheet.copy(picker = IconPicker.Open)).only()
            IconEvent.Close -> if (sheet.picker == IconPicker.Closed) model.only() else with(sheet.copy(picker = IconPicker.Closed)).only()
            is IconEvent.Pick -> {
                if (sheet.picker == IconPicker.Closed) return model.only()
                val food = sheet.food.copy(icon = event.icon, pictureOrigin = PictureOrigin.CHOSEN)
                with(sheet.copy(picker = IconPicker.Closed)).withPicture(food).only()
            }
        }
        else -> model.only()
    }
}

// The lookup

internal sealed interface LookupEvent {
    /** [direct]: what is found goes straight onto the plate. */
    data class Start(val barcode: String, val direct: Boolean = false) : LookupEvent
    data class Answer(val barcode: String, val answer: ProductAnswer) : LookupEvent
    data object Retry : LookupEvent
}

/** The lookup after [event], with the sheet it leads to and the request it sends. The one place it changes, see [Lookup]. */
internal fun lookupAfter(model: Model, event: LookupEvent, env: Env): Next {
    val looking = model.food.sheet as? FoodSheet.LookingUp
    val current = looking?.lookup
    fun sheet(next: FoodSheet?) = model.food { it.copy(sheet = next) }
    fun request(code: String, direct: Boolean): Next {
        if (!underLimit(model.food.lookups, env.now, PRODUCT_REQUESTS_PER_MINUTE)) return sheet(FoodSheet.LookingUp(Lookup.Failed(code, Failure.BUSY), direct)).only()
        return sheet(FoodSheet.LookingUp(Lookup.Looking(code), direct)).food { it.copy(lookups = withRequest(it.lookups, env.now)) } and Cmd.LookUpProduct(code)
    }
    return when (event) {
        is LookupEvent.Start -> {
            val known = foodWithBarcode(model, event.barcode)
            when {
                known != null -> landed(model, known, event.direct, env)
                current is Lookup.Looking && current.barcode == event.barcode -> model.only()
                else -> request(event.barcode, event.direct)
            }
        }
        LookupEvent.Retry -> if (current is Lookup.Failed) request(current.barcode, looking.direct) else model.only()
        is LookupEvent.Answer -> {
            if (current !is Lookup.Looking || current.barcode != event.barcode) return model.only()
            val direct = looking.direct
            when (val answer = event.answer) {
                is ProductAnswer.Found -> {
                    val found = foodWithin(answer.food.copy(barcode = event.barcode, source = FoodSource.SCANNED))
                    landed(model.keeping(found), found, direct, env)
                }
                ProductAnswer.NotFound -> sheet(FoodSheet.Own(barcode = event.barcode, note = "Open Food Facts does not know this barcode. Add it as your own food.", direct = direct)).only()
                is ProductAnswer.NoKcal -> sheet(FoodSheet.Own(barcode = event.barcode, name = answer.name, note = "Open Food Facts has no calories for this product. Add them from its label.", direct = direct)).only()
                ProductAnswer.Offline -> sheet(FoodSheet.LookingUp(Lookup.Failed(event.barcode, Failure.OFFLINE), direct)).only()
                ProductAnswer.Busy -> sheet(FoodSheet.LookingUp(Lookup.Failed(event.barcode, Failure.BUSY), direct)).only()
            }
        }
    }
}

// The online search

/**
 * The online search after [event]: the app's side of [searchAfter], which decides. Here only what crosses features:
 * there is no search without the add screen, the search's request times live in [FoodModel.searches], new request ids
 * come from [Env], and a request becomes [Cmd.SearchFoods].
 */
internal fun onlineAfter(model: Model, event: SearchEvent, env: Env): Next {
    val add = model.food.add ?: return model.only()
    val step = searchAfter(add.online, model.food.searches, event, env.now, env.newId)
    if (step.online === add.online && step.sent === model.food.searches) return model.only()
    val next = model.food { it.copy(add = add.copy(online = step.online), searches = step.sent) }
    return step.request?.let { next and Cmd.SearchFoods(it.query, it.request) } ?: next.only()
}

/** The entry of the log with [id]. */
fun foodEntry(model: Model, id: String): FoodEntry? = model.state.foodLog.firstOrNull { it.id == id }
