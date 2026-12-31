package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.PhotoFailure
import io.github.alexanderop.eisen.app.elm.PhotoSource
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.app.elm.AmountFor
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.PermissionCheck
import io.github.alexanderop.eisen.app.elm.Tab
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.app.elm.FoodSheet
import io.github.alexanderop.eisen.app.elm.Lookup
import io.github.alexanderop.eisen.feature.food.Online
import io.github.alexanderop.eisen.app.elm.MealSheet
import io.github.alexanderop.eisen.feature.food.dayBefore
import io.github.alexanderop.eisen.feature.food.plusDays
import io.github.alexanderop.eisen.app.elm.ScanFailure
import io.github.alexanderop.eisen.feature.food.Food
import io.github.alexanderop.eisen.feature.food.FoodIcon
import io.github.alexanderop.eisen.app.elm.iconPickerOpen
import io.github.alexanderop.eisen.feature.food.FoodSource
import io.github.alexanderop.eisen.feature.food.FoodUnit
import io.github.alexanderop.eisen.feature.food.ProductAnswer
import io.github.alexanderop.eisen.feature.food.SearchAnswer
import io.github.alexanderop.eisen.feature.food.WeightEntry
import org.junit.Assert.assertTrue
import org.junit.Test

private val savedLabels = listOf("4311501070628", "4311501065525", "0038000138416", "3017620422003", "5000168001142").map(::savedLabel) +
    io.github.alexanderop.eisen.feature.food.LabelText(emptyList())

/**
 * Now and then a Msg of the food log: the screen, its sheets, the lookup with an answer of any kind (also one
 * beyond every limit), the search, Again, Undo, own foods and the goal, for things that are there and that are not.
 * Null most of the time: the walk's own Msg comes then.
 */
internal fun foodMsg(model: Model, food: java.util.Random): Msg? {
    if (food.nextInt(if (model.food.day == null) 6 else 2) != 0) return null
    // Now and then Health Connect's side of food, from this dice so the walk's own Msgs stay the ones they were.
    if (food.nextInt(25) == 0) {
        return when (food.nextInt(4)) {
            0 -> Msg.Health.PermissionChecked(PermissionCheck.entries[food.nextInt(PermissionCheck.entries.size)], food.nextBoolean(), food.nextBoolean())
            1 -> Msg.Health.PermissionResult(food.nextBoolean(), food.nextBoolean())
            2 -> Msg.Health.AllowFood
            else -> Msg.Health.FoodRevoked
        }
    }
    fun <T> pick(items: List<T>): T = items[food.nextInt(items.size)]
    val foods = model.state.foods
    val log = model.state.foodLog
    val barcodes = listOf("4056489000006", "3017620422003", "5449000000996", "4260999999990", "123")
    val foodId = pick(foods.map { it.id } + "gone")
    val entryId = pick(log.map { it.id } + "gone")
    val sheet = model.food.sheet
    val add = model.food.add
    val looking = ((sheet as? FoodSheet.LookingUp)?.lookup as? Lookup.Looking)?.barcode
    val searching = (add?.online as? Online.Searching)?.request
    val plateId = pick(model.food.plate.map { it.entry.id } + "gone")
    val found = Food("off:${pick(barcodes)}", pick(listOf("Skyr", "", "x".repeat(90))), "Brand", null, pick(listOf(60.0, 539.0, 1e12, -4.0)), pick(listOf(11.0, 400.0)), source = FoodSource.SCANNED, pack = pick(listOf(null, 450.0, 1e9)), unit = pick(FoodUnit.entries))
    // The Food screen covers the history's sheet "What was it?": it opens now and then, and is closed as often.
    if (model.food.day == null) return if (food.nextInt(4) != 0) null else pick(listOf(Msg.Food.Open, Msg.Food.Open, Msg.Food.OpenAdd, Msg.Food.OpenScan, Msg.Food.ScanFailed(pick(ScanFailure.entries)), Msg.Food.Scanned(pick(barcodes))))
    // An answer comes for what is being looked up or searched most of the time, as from the network.
    if (looking != null && food.nextInt(3) > 0) {
        return Msg.Food.Looked(looking, pick(listOf(ProductAnswer.Found(found), ProductAnswer.Found(found), ProductAnswer.NotFound, ProductAnswer.NoKcal("Cornedbeef"), ProductAnswer.Offline, ProductAnswer.Busy)))
    }
    // The grid of pictures over the add sheet or the own food form: opened, a picture chosen, or put away.
    if ((sheet is FoodSheet.Amount || sheet is FoodSheet.Own) && food.nextInt(5) == 0) {
        val any = FoodIcon.entries
        return if (iconPickerOpen(model)) pick(listOf(Msg.Food.PickIcon(pick(any)), Msg.Food.PickIcon(pick(any)), Msg.Food.CloseIcons, Msg.Nav.Back))
        else pick(listOf(Msg.Food.OpenIcons, Msg.Food.OpenIcons, Msg.Food.PickIcon(pick(any))))
    }
    // A plate item has no time field. Usually adjust its portion, then save the change.
    if (sheet is FoodSheet.Amount && sheet.target is AmountFor.OnPlate && food.nextInt(4) > 0) {
        val current = model.food.plate.firstOrNull { it.entry.id == sheet.target.id }?.entry?.amount
        return if (sheet.amount == current) Msg.Food.SetAmount(pick(listOf(12.5, 80.0, 225.0, 450.0, 1e9))) else Msg.Food.ConfirmAmount
    }
    // An open sheet is used most of the time, as the lifter would: an amount chosen and added, a quick entry saved.
    if (sheet is FoodSheet.Amount && food.nextInt(3) > 0) return pick(listOf(Msg.Food.SetAmount(pick(listOf(12.5, 80.0, 225.0, 450.0, 1e9))), Msg.Food.SetTime(pick(listOf(0, 450, 1439))), Msg.Food.ConfirmAmount))
    if (sheet is FoodSheet.Quick && food.nextInt(3) > 0) return Msg.Food.SaveQuick(pick(listOf(0, 500, 850, Int.MAX_VALUE)), pick(listOf(null, 40)), pick(listOf("", "Pizza")), pick(listOf(null, 0, 720, Int.MIN_VALUE)))
    // The add screen is used most of the time while it is open: the search, `+`, the plate.
    if (add != null && sheet == null && searching == null && food.nextInt(3) > 0) {
        val results = (add.online as? Online.Results)?.hits.orEmpty().map { it.id }
        val ids = results + foods.map { it.id } + model.plainFoods.map { it.id } + "gone"
        return pick(
            listOf(
                Msg.Food.Search(pick(listOf("", "sky", "oats", "nutella", "z".repeat(90)))), Msg.Food.SubmitSearch, Msg.Food.Pick(pick(ids)),
                Msg.Food.PlateAdd(pick(ids)), Msg.Food.PlateAdd(pick(ids)), Msg.Food.PlateAdd(pick(ids)), Msg.Food.PlateMeal(pick(model.state.meals.map { it.id } + "gone")),
                Msg.Food.OpenPlateItem(plateId), Msg.Food.RemovePlateItem(plateId), Msg.Food.SetTime(pick(listOf(0, 495, 1439))), Msg.Food.LogPlate, Msg.Food.ClearPlate,
                Msg.Food.Scan, Msg.Food.TypeBarcode, Msg.Food.OpenQuick, Msg.Food.CloseAdd,
            ),
        )
    }
    // A single scan answers, or the next barcode is typed.
    if (add?.barcodeMode != null && food.nextInt(2) == 0) {
        return if (add.barcodeMode == io.github.alexanderop.eisen.app.elm.BarcodeMode.SCANNING) pick(listOf(Msg.Food.Scanned(pick(barcodes)), Msg.Food.Scanned(pick(barcodes)), Msg.Food.ScanFailed(pick(ScanFailure.entries))))
        else pick(listOf(Msg.Food.LookUp(pick(barcodes)), Msg.Food.LookUp(pick(barcodes)), Msg.Food.CloseSheet))
    }
    // The meals' sheet is used most of the time while it is open.
    val meals = model.state.meals
    val mealId = pick(meals.map { it.id } + "gone")
    val mealSheet = (sheet as? FoodSheet.Meal)?.sheet
    if (mealSheet != null && food.nextInt(3) > 0) {
        val dayEntries = log.filter { it.day == model.food.day }.map { it.id }
        val rows = (mealSheet as? MealSheet.Edit)?.rows?.size ?: 0
        return when (mealSheet) {
            is MealSheet.Pick -> pick(listOf(Msg.Food.TogglePick(pick(dayEntries + "gone")), Msg.Food.SaveNewMeal(pick(listOf("", "Breakfast", "b".repeat(90)))), Msg.Food.SaveNewMeal("Lunch")))
            MealSheet.All -> pick(listOf(Msg.Food.EditMeal(mealId), Msg.Food.AddMeal(mealId), Msg.Food.DeleteMeal(mealId)))
            is MealSheet.Edit -> pick(
                listOf(
                    Msg.Food.SetMealAmount(food.nextInt(rows + 2) - 1, pick(listOf(1.0, 40.0, 225.0, 1e9, Double.NaN))),
                    Msg.Food.RemoveMealItem(food.nextInt(rows + 2) - 1),
                    Msg.Food.SaveMeal(pick(listOf("", "Big breakfast"))),
                    Msg.Food.DeleteMeal(pick(listOf(mealSheet.id, mealId))),
                ),
            )
        }
    }
    if (sheet is FoodSheet.Own && food.nextInt(3) > 0) {
        return pick(listOf(Msg.Food.SaveOwn(pick(listOf("", "Bread", "y".repeat(90))), pick(listOf(250.0, 1e9)), pick(listOf(9.0, 1e9)), pick(listOf(null, 0.0, 40.0)), pick(listOf(null, 3.0)), pick(listOf(null, 0.0, 50.0, 1e9))), Msg.Food.DeleteOwn(sheet.id ?: "gone")))
    }
    // A hit comes with its numbers, or without them (the search index leaves them out for many products).
    val hit = io.github.alexanderop.eisen.feature.food.SearchHit(pick(barcodes.take(4)), "Skyr", "Brand", null)
    if (searching != null && food.nextInt(3) > 0) return Msg.Food.Searched(searching, pick(listOf(SearchAnswer.Found(listOf(io.github.alexanderop.eisen.feature.food.hitOf(found), hit)), SearchAnswer.Offline, SearchAnswer.Busy)))
    val choices: List<() -> Msg> = listOf(
        { Msg.Nav.SelectTab(pick(listOf(Tab.HOME, Tab.HISTORY))) }, { Msg.Nav.SelectTab(Tab.HISTORY) }, { Msg.Nav.Back }, { Msg.Food.PreviousWeek }, { Msg.Food.NextWeek }, { Msg.Food.Scan },
        { Msg.Food.Scanned(pick(barcodes)) }, { Msg.Food.Scanned(pick(barcodes)) }, { Msg.Food.ScanFailed(pick(ScanFailure.entries)) },
        { Msg.Food.TypeBarcode }, { Msg.Food.LookUp(pick(barcodes)) }, { Msg.Food.Retry },
        { Msg.Food.Looked(pick(barcodes), ProductAnswer.Found(found)) },
        { Msg.Food.Pick(pick(foods.map { it.id } + found.id + "gone")) },
        { Msg.Food.SetAmount(pick(listOf(0.0, 12.5, 225.0, 450.0, 1e9, -3.0))) }, { Msg.Food.SetTime(pick(listOf(-5, 0, 450, 1439, Int.MAX_VALUE))) },
        { Msg.Food.NewMealOf(listOf(entryId, pick(log.map { it.id } + "gone"))) },
        { Msg.Food.ConfirmAmount }, { Msg.Food.ConfirmAmount }, { Msg.Food.ConfirmAmount },
        { Msg.Food.OpenEntry(entryId) }, { Msg.Food.OpenEntry(entryId) },
        { Msg.Food.DeleteEntry(entryId) }, { Msg.Food.UndoDeleteEntry },
        { Msg.Food.AddAgain(foodId, pick(listOf(100.0, 450.0, 1e9))) }, { Msg.Food.UndoAgain },
        { Msg.Food.OpenQuick }, { Msg.Food.SaveQuick(pick(listOf(0, 850, Int.MAX_VALUE)), pick(listOf(null, 40, Int.MAX_VALUE)), pick(listOf("", "Pizza"))) },
        { Msg.Food.NewOwn(pick(listOf("", "Bread"))) }, { Msg.Food.EditOwn(pick(foods.filter { it.source == FoodSource.OWN }.map { it.id } + "gone")) },
        { Msg.Food.SaveOwn(pick(listOf("", "Bread", "y".repeat(90))), pick(listOf(250.0, 1e9)), pick(listOf(9.0, 1e9)), pick(listOf(null, 0.0, 40.0)), pick(listOf(null, 3.0)), pick(listOf(null, 0.0, 50.0, 1e9))) },
        { Msg.Food.DeleteOwn(pick(foods.filter { it.source == FoodSource.OWN }.map { it.id } + "gone")) },
        { Msg.Food.SetExtra(pick(listOf(-300, 0, 500, 500, Int.MAX_VALUE, Int.MIN_VALUE))) },
        { Msg.Food.OpenGoal }, { Msg.Food.SaveGoal(pick(listOf(0, 2400, Int.MAX_VALUE)), pick(listOf(0, 160, Int.MAX_VALUE)), pick(listOf(0, 289, Int.MAX_VALUE)), pick(listOf(0, 67, -1))) },
        { Msg.Food.OpenAdd }, { Msg.Food.OpenAdd }, { Msg.Food.Search(pick(listOf("", "s", "sky", "oats", "z".repeat(90)))) }, { Msg.Food.SubmitSearch },
        { Msg.Food.CloseAdd }, { Msg.Food.PlateAdd(foodId) }, { Msg.Food.OpenPlateItem(plateId) }, { Msg.Food.RemovePlateItem(plateId) },
        { Msg.Food.ClearPlate }, { Msg.Food.LogPlate },
        { Msg.Food.Searched(pick(listOf("stale", searching ?: "none")), SearchAnswer.Found(listOf(io.github.alexanderop.eisen.feature.food.hitOf(found)))) },
        { Msg.Food.OpenCredit }, { Msg.Food.CloseSheet },
        { Msg.Food.CopyDay }, { Msg.Food.ShareDay },
        { Msg.Food.OpenIcons }, { Msg.Food.PickIcon(pick(FoodIcon.entries)) }, { Msg.Food.CloseIcons },
        { Msg.Food.NewMeal }, { Msg.Food.NewMeal }, { Msg.Food.OpenMeals }, { Msg.Food.EditMeal(mealId) },
        { Msg.Food.AddMeal(mealId) }, { Msg.Food.AddMeal(mealId) }, { Msg.Food.UndoAdded },
        { Msg.Food.CopyDayBefore }, { Msg.Food.CopyDayBefore }, { Msg.Food.DeleteMeal(mealId) },
        { Msg.Food.TogglePick(entryId) }, { Msg.Food.SaveNewMeal("Dinner") }, { Msg.Food.SaveMeal("Dinner") },
        { Msg.Food.OpenDay(pick(listOf("2026-11-20", "1970-01-01", "2999-01-01", "not a day"))) },
        // A day of the week strip: yesterday and today come most often, as from the strip.
        { Msg.Food.OpenDay(dayBefore(io.github.alexanderop.eisen.app.elm.today(model))) }, { Msg.Food.OpenDay(io.github.alexanderop.eisen.app.elm.today(model)) },
        { Msg.Food.OpenDay(dayBefore(io.github.alexanderop.eisen.app.elm.today(model))) }, { Msg.Food.OpenDay(io.github.alexanderop.eisen.app.elm.today(model)) },
    )
    return pick(choices)()
}

/**
 * Three weeks before the walk's first day (Thursday 1970-01-01): 80 kg every morning, 2,500 kcal a day, a goal of 2,400
 * kcal, to lose 0.5 kg a week with the check-in on.
 */
internal val threeWeeks = freshState(WeightUnit.KG).copy(
    weights = (0..21).map { io.github.alexanderop.eisen.feature.food.WeightEntry(io.github.alexanderop.eisen.feature.food.plusDays("1969-12-07", it.toLong()), 80.0, 0) },
    foodLog = (1..21).map { io.github.alexanderop.eisen.feature.food.FoodEntry("h$it", name = "Food", kcal = 2_500, at = 0, day = io.github.alexanderop.eisen.feature.food.plusDays("1969-12-07", it.toLong())) },
    foodGoal = io.github.alexanderop.eisen.feature.food.FoodGoal(2_400, 160),
    weightGoal = io.github.alexanderop.eisen.feature.food.WeightGoal(io.github.alexanderop.eisen.feature.food.GoalDirection.LOSE, 0.5),
)

/**
 * The photo of a label, from dice of its own: "Photo of the label" on the add screen or "Read from a photo" in a new
 * food's form now and then, its steps answered as the camera and the recognizer would (real reads of real photos: a
 * table, one per 100 ml, a label of portions, a misread one, the front of a jar, nothing), and its Msgs stale or out of
 * place now and then.
 */
internal fun photoMsg(model: Model, dice: java.util.Random): Msg? {
    fun <T> pick(items: List<T>): T = items[dice.nextInt(items.size)]
    val sheet = model.food.sheet
    val step = (sheet as? FoodSheet.Photo)?.step
    val stale = { pick(listOf(Msg.Food.ChoosePhoto(pick(PhotoSource.entries)), Msg.Food.PhotoChosen, Msg.Food.PhotoCancelled, Msg.Food.LabelRecognized(pick(savedLabels)), Msg.Food.LabelFailed(pick(PhotoFailure.entries)), Msg.Food.RetryPhoto, Msg.Food.TypeItIn, Msg.Food.ReadLabel())) }
    return when {
        step != null && dice.nextInt(5) == 0 -> stale()
        step == io.github.alexanderop.eisen.app.elm.LabelStep.Choose -> pick(listOf(Msg.Food.ChoosePhoto(pick(PhotoSource.entries)), Msg.Food.ChoosePhoto(pick(PhotoSource.entries)), Msg.Food.CloseSheet))
        step is io.github.alexanderop.eisen.app.elm.LabelStep.Waiting -> pick(listOf(Msg.Food.PhotoChosen, Msg.Food.PhotoChosen, Msg.Food.PhotoCancelled, Msg.Food.LabelFailed(pick(PhotoFailure.entries))))
        step == io.github.alexanderop.eisen.app.elm.LabelStep.Reading -> pick(listOf(Msg.Food.LabelRecognized(pick(savedLabels)), Msg.Food.LabelRecognized(pick(savedLabels)), Msg.Food.LabelFailed(PhotoFailure.UNREADABLE)))
        step != null -> pick(listOf(Msg.Food.RetryPhoto, Msg.Food.TypeItIn, Msg.Food.CloseSheet))
        sheet == null && model.food.add != null && dice.nextInt(15) == 0 -> Msg.Food.ReadLabel()
        sheet is FoodSheet.Own && sheet.read == null && dice.nextInt(10) == 0 -> Msg.Food.ReadLabel(pick(listOf("", "Quark")))
        dice.nextInt(40) == 0 -> stale()
        else -> null
    }
}

/**
 * Now and then a Msg of the dailies: made of the day's entries (and of none), its sheet's time, days, mode and
 * amounts (also beyond every limit), saved, switched, deleted, ticked and skipped (also ones that are gone), its clock.
 * Null most of the time.
 */
internal fun dailyMsg(model: Model, dice: java.util.Random): Msg? {
    val sheet = (model.food.sheet as? FoodSheet.Daily)?.sheet
    // Not over the add screen, where none of them belongs: the walk's searches and plates stay the ones they were.
    if (model.food.add != null || dice.nextInt(if (sheet != null) 2 else 8) != 0) return null
    fun <T> pick(items: List<T>): T = items[dice.nextInt(items.size)]
    val dailyId = pick(model.state.dailies.map { it.id } + "gone")
    val planned = io.github.alexanderop.eisen.app.elm.plannedToday(model).map { it.id }
    when (sheet) {
        is io.github.alexanderop.eisen.app.elm.DailySheet.Edit -> {
            // Exercise opt-in automatic logging as well as manual confirmation.
            if (sheet.id == null && !sheet.auto && dice.nextBoolean()) return Msg.Food.SetDailyAuto(true)
            val index = dice.nextInt(sheet.rows.size + 2) - 1
            return pick(
                listOf(
                    Msg.Food.SetDailyTime(pick(listOf(-5, 0, 450, 1439, Int.MAX_VALUE))), Msg.Food.ToggleDailyDay(pick(listOf(0, 1, 4, 7, 9))),
                    Msg.Food.SetDailyAuto(dice.nextBoolean()), Msg.Food.SetDailyAmount(index, pick(listOf(1.0, 30.0, 1e9, Double.NaN))),
                    Msg.Food.RemoveDailyItem(index), Msg.Food.SaveDaily(pick(listOf("", "Shake", "s".repeat(90)))), Msg.Food.SaveDaily("Shake"),
                    Msg.Food.DeleteDaily(sheet.id ?: dailyId), Msg.Food.CloseSheet,
                ),
            )
        }
        io.github.alexanderop.eisen.app.elm.DailySheet.All ->
            return pick(listOf(Msg.Food.EditDaily(dailyId), Msg.Food.SwitchDaily(dailyId, dice.nextBoolean()), Msg.Food.DeleteDaily(dailyId), Msg.Food.CloseSheet))
        null -> Unit
    }
    val entries = model.state.foodLog.filter { it.day == model.food.day }.map { it.id }
    return pick(
        listOf(
            Msg.Food.NewDaily(listOf(pick(entries + "gone"))), Msg.Food.NewDaily(entries), Msg.Food.OpenDailies,
            Msg.Food.LogDaily(pick(planned + dailyId)), Msg.Food.SkipDaily(pick(planned + dailyId)), Msg.Food.UndoDaily,
            Msg.Food.DailyTime, Msg.Food.LogDaily(pick(planned + dailyId)), Msg.Food.OpenDay(dayBefore(io.github.alexanderop.eisen.app.elm.today(model))),
        ),
    )
}

/** The weight to reach: its sheet opened and closed, a target saved (also one no sheet could send) and removed. And a weight to lift, set and removed. */
internal fun targetMsg(model: Model, dice: java.util.Random): Msg? {
    if (dice.nextInt(if (model.weight.target) 2 else 25) != 0) return null
    fun <T> pick(items: List<T>): T = items[dice.nextInt(items.size)]
    val today = io.github.alexanderop.eisen.app.elm.today(model)
    val lift = pick(listOf("bench", "hackSquat", "row", "dips", "plank", "no such exercise"))
    return when (dice.nextInt(11)) {
        9 -> Msg.Weight.CatchUp
        10 -> Msg.Weight.MoveDay
        6, 7 -> Msg.LiftGoals.Set(lift, pick(listOf(110.0, 62.5, 1e9, 0.0, -3.0, Double.NaN)), pick(listOf(plusDays(today, 90), plusDays(today, 1), today, "2999-01-01", "not a day")))
        8 -> Msg.LiftGoals.Clear(lift)
        0 -> Msg.Weight.OpenTarget
        1 -> Msg.Weight.CloseTarget
        2 -> Msg.Weight.ClearTarget
        else -> Msg.Weight.SetTarget(pick(listOf(110.0, 75.5, 1e9, -3.0, Double.NaN)), pick(listOf(plusDays(today, 90), plusDays(today, 1), today, "2999-01-01", "not a day")))
    }
}

/**
 * Now and then a Msg of the weight log: the sheet and its numbers (also ones beyond every limit), days to come and
 * days that are none, Take and Keep on a card that shows and on one that does not, the goal sheet's pace, and
 * Health Connect's side of weight. Null most of the time.
 */
internal fun weightMsg(model: Model, dice: java.util.Random): Msg? {
    val shown = io.github.alexanderop.eisen.app.elm.checkIn(model) is io.github.alexanderop.eisen.app.elm.CheckIn.Shown
    if (dice.nextInt(if (model.weight.sheet != null || shown) 2 else 6) != 0) return null
    fun <T> pick(items: List<T>): T = items[dice.nextInt(items.size)]
    val today = io.github.alexanderop.eisen.app.elm.today(model)
    if (model.weight.sheet != null && dice.nextInt(4) > 0) {
        return pick(listOf(Msg.Weight.SetValue(pick(listOf(80.0, 82.4, 181.7, 1e9, -3.0, Double.NaN))), Msg.Weight.PickDay(plusDays(today, -21)), Msg.Weight.PickDay(today), Msg.Weight.PickDay(plusDays(today, 1)), Msg.Weight.Save, Msg.Weight.Save, Msg.Weight.Delete, Msg.Weight.Close))
    }
    if (shown && dice.nextInt(3) > 0) return pick(listOf(Msg.Weight.TakeCheckIn, Msg.Weight.KeepCheckIn))
    // A plan that does not add up is answered now and then; the dice is only thrown while there is one.
    if (io.github.alexanderop.eisen.app.elm.planMismatch(model) != null && dice.nextInt(3) == 0) {
        return Msg.Food.FixPlan(pick(io.github.alexanderop.eisen.app.elm.PlanFix.entries))
    }
    if (model.food.sheet == FoodSheet.Goal && dice.nextInt(2) == 0) {
        val plan = io.github.alexanderop.eisen.feature.food.WeightGoal(pick(io.github.alexanderop.eisen.feature.food.GoalDirection.entries), pick(listOf(0.3, 0.8, 1e9, -1.0, Double.NaN)), dice.nextBoolean())
        return Msg.Food.SaveGoal(pick(listOf(0, 2_400, Int.MAX_VALUE)), pick(listOf(0, 160)), 0, 0, plan)
    }
    return when (dice.nextInt(20)) {
        0 -> Msg.Health.PermissionChecked(pick(PermissionCheck.entries), dice.nextBoolean(), dice.nextBoolean(), dice.nextBoolean())
        1 -> Msg.Health.PermissionResult(dice.nextBoolean(), dice.nextBoolean(), dice.nextBoolean())
        2 -> pick(listOf(Msg.Health.AllowWeight, Msg.Health.WeightRevoked))
        3, 4 -> Msg.Food.Open
        5 -> Msg.Food.OpenGoal
        6 -> Msg.Nav.SelectTab(Tab.HISTORY)
        7 -> pick(listOf(Msg.Weight.TakeCheckIn, Msg.Weight.KeepCheckIn, Msg.Weight.UndoDelete, Msg.Weight.Close))
        8 -> Msg.Weight.Open(pick(listOf("2999-01-01", "not a day", dayBefore(today), "1969-12-20")))
        else -> Msg.Weight.Open()
    }
}

/**
 * The app around the Food tab, from the food walk's own dice: the tab chosen again from elsewhere, the app put away
 * and brought back. Null most of the time.
 */
internal fun aroundFood(model: Model, dice: java.util.Random): Msg? = when {
    model.food.day == null && dice.nextInt(4) == 0 -> Msg.Nav.SelectTab(Tab.FOOD)
    dice.nextInt(40) == 0 -> Msg.App.Background
    dice.nextInt(40) == 0 -> Msg.App.Foreground(dice.nextBoolean())
    else -> null
}

/**
 * The Food tab on a walk of its own: the food log, the plate, meals, dailies, photos of labels, the weight log, its
 * goals, targets and check-ins, each from the dice it has in the app's walk. No workout, timer or history Msg comes,
 * so a change there moves none of these counts; UpdateTest's walk mixes them with the rest of the app.
 */
class FoodWalkTest {
    @Test fun `the food log reaches every flow on a walk of its own`() {
        val reached = Reached()
        for (seed in 1L..FOOD_SEEDS) {
            val around = java.util.Random(seed)
            val food = java.util.Random(seed * 104_729)
            val weighing = java.util.Random(seed * 15_485_863)
            val targets = java.util.Random(seed * 86_028_121)
            val photos = java.util.Random(seed * 32_452_843)
            val dailies = java.util.Random(seed * 67_867_967)
            // Every fourth walk starts with three weeks of weights and food before it, so the weekly check-in is due.
            val walker = Walker(if (seed % 4 == 0L) threeWeeks else freshState(WeightUnit.KG), reached)
            var now = STARTED_AT
            repeat(FOOD_TURNS) { turn ->
                now += around.nextInt(120_000).toLong()
                aroundFood(walker.model, around)?.let { walker.go(Sent(it, now, "o$seed-$turn")) }
                foodMsg(walker.model, food)?.let { walker.go(Sent(it, now + 1 + food.nextInt(20), "f$seed-$turn")) }
                weightMsg(walker.model, weighing)?.let { walker.go(Sent(it, now + 21 + weighing.nextInt(20), "g$seed-$turn")) }
                targetMsg(walker.model, targets)?.let { walker.go(Sent(it, now + 101 + targets.nextInt(20), "t$seed-$turn")) }
                photoMsg(walker.model, photos)?.let { walker.go(Sent(it, now + 41 + photos.nextInt(20), "p$seed-$turn")) }
                dailyMsg(walker.model, dailies)?.let { walker.go(Sent(it, now + 81 + dailies.nextInt(20), "d$seed-$turn")) }
            }
            // New schedules start tomorrow. Reopen the diary the next morning, then confirm a pending food.
            now += 32 * 60 * 60 * 1000L
            walker.go(Sent(Msg.Food.Open, now, "morning-$seed"))
            io.github.alexanderop.eisen.app.elm.plannedToday(walker.model).firstOrNull()?.let {
                walker.go(Sent(Msg.Food.LogDaily(it.id), now + 1, "confirm-$seed"))
            }
        }
        with(reached) {
            assertTrue("only $foodLogged foods were logged", foodLogged >= 200)
            assertTrue("only $foodsFound products were found by their barcode", foodsFound >= 10)
            assertTrue("only $foodChanged entries were changed", foodChanged >= 20)
            assertTrue("only $ownFoodsSaved own foods were saved", ownFoodsSaved >= 10)
            assertTrue("only $foodsEdited own foods were edited or deleted", foodsEdited >= 10)
            assertTrue("only $iconsPicked pictures were chosen", iconsPicked >= 10)
            assertTrue("only $labelsRead photos of labels were read, $labelsFound filled the form", labelsRead >= 10 && labelsFound >= 5)
            assertTrue("only $lookups barcodes were looked up", lookups >= 30)
            assertTrue("only $searches searches were sent", searches >= 20)
            assertTrue("only $mealsSaved meals were saved", mealsSaved >= 20)
            assertTrue("only $dailiesSaved dailies were saved", dailiesSaved >= 20)
            assertTrue("only $dailiesLogged times a daily was logged", dailiesLogged >= 5)
            assertTrue("only $mealsChanged meals were changed or deleted", mealsChanged >= 20)
            assertTrue("only $mealsAdded meals were added", mealsAdded >= 20)
            assertTrue("only $daysCopied days were copied", daysCopied >= 5)
            assertTrue("only $foodSynced food changes went to Health Connect", foodSynced >= 5)
            assertTrue("only $platesLogged plates were logged", platesLogged >= 20)
            assertTrue("only $plated foods went on the plate", plated >= 100)
            assertTrue("only $plateEdits items of the plate were changed", plateEdits >= 10)
            assertTrue("only $runs barcode actions started", runs >= 20)
            assertTrue("only $weighed weights were saved", weighed >= 100)
            assertTrue("only $targetsSet weights to reach were set", targetsSet >= 20)
            assertTrue("only $liftGoalsSet weights to lift were set", liftGoalsSet >= 20)
            assertTrue("only $weightsDeleted weights were deleted", weightsDeleted >= 20)
            assertTrue("only $checkInsShown check-ins were shown", checkInsShown >= 20)
            assertTrue("only $checkInsTaken check-ins were taken", checkInsTaken >= 5)
            assertTrue("only $checkInsKept check-ins were kept", checkInsKept >= 5)
            assertTrue("only $weightSynced weights went to Health Connect", weightSynced >= 5)
        }
    }
}

private const val FOOD_SEEDS = 480L
private const val FOOD_TURNS = 300
