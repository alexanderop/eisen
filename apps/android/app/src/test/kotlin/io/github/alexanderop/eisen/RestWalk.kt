package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.TodayLayout
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.core.Muscle
import io.github.alexanderop.eisen.feature.habits.*
import io.github.alexanderop.eisen.feature.food.WeightGoal
import io.github.alexanderop.eisen.feature.food.dayBefore
import io.github.alexanderop.eisen.feature.timer.TimerMode
import io.github.alexanderop.eisen.feature.timer.boxing.KnownCombos

/**
 * The kinds of Msg no walk sends, each with why. A new kind of Msg fails UpdateTest's walk until a generator sends it or
 * it is listed here: planned workouts and live sessions went unwalked for weeks, and most of their bugs with them.
 */
internal val UNWALKED: Map<String, String> = listOf(
    "Food.ApplyLabel", "Food.DishRead", "Food.PhotoResult", "Food.ProductDetails", "Food.PutDish", "Food.ReadDish",
    "Food.ReadProduct", "Food.ResumePhoto", "Food.ReviewPicture", "Food.SearchDish",
).associateWith { "needs the answer of a photo, a model or Open Food Facts: LabelFlowTest, DishTest, OnlineSearchTest, FoodRequestsTest" }

/** What the other generators leave out: Today's own Msgs, steps, the diary's groups, imports, a boxing setup's pickers. */
internal fun restMsg(model: Model, dice: java.util.Random): Msg {
    fun <T> pick(items: List<T>): T = items[dice.nextInt(items.size)]
    val state = model.state
    val today = today(model)
    val entries = state.foodLog.map { it.id }.shuffled(dice).take(1 + dice.nextInt(3))
    val foodId = pick(state.foodLog.mapNotNull { it.foodId } + "gone")
    val layout = pick(TodayPreset.entries).layout()
    val step = model.health.steps
    val monitor = Monitor("AA:BB:CC:DD:EE:FF", "Strap")
    val habitId = pick(state.habits.map { it.id } + "gone")
    val home = listOf(
        Msg.Habits.Open, Msg.Habits.Close, Msg.Habits.Reschedule, Msg.Habits.Reminder(model.now),
        Msg.Habits.Save(null, "Walk", "", HabitRule(today), HabitColor.GREEN, HabitIcon.WALK, null),
        Msg.Habits.Record(habitId, today, pick(listOf(null, 0.0, 1.0, -1.0)), dice.nextBoolean()),
        Msg.Habits.Delete(habitId), Msg.Habits.UndoDelete, Msg.Habits.SetLayout(pick(HabitLayout.entries)),
        Msg.Habits.Pause(habitId, dice.nextBoolean()),
        Msg.HeartRate.Preview(true), Msg.HeartRate.Preview(false), Msg.HeartRate.Reconnect, Msg.HeartRate.CopyDiagnostics,
        Msg.HeartRate.Scan, Msg.HeartRate.Found(monitor), Msg.HeartRate.Status("Signal lost"),
        Msg.HeartRate.Select(monitor), Msg.HeartRate.Maximum(190), Msg.HeartRate.Reading(143), Msg.HeartRate.Reading(80 + dice.nextInt(120)),
        Msg.Settings.SetRecoveredUnder(80 + dice.nextInt(120)), Msg.HeartRate.Zones(pick(listOf(null, listOf(100, 120, 140, 160), listOf(200, 10, 10, 999), listOf(1)))),
        Msg.Home.OpenSummary, Msg.Home.LogFinishMeal(entries, 1 + dice.nextInt(4)), Msg.Home.UndoFinishMeal, Msg.Home.Refresh,
        Msg.Home.SelectMusclePeriod(pick(MusclePeriod.entries)), Msg.Home.MuscleTarget(pick(Muscle.entries), pick(listOf(null, 10, -4, 9_999))),
        Msg.Home.StrengthReference(pick(listOf(null, "gone"))), Msg.Home.Template(pick(listOf("", "Mine")), pick(listOf(null, layout))),
        Msg.Home.SetCards(pick(listOf(emptyList(), listOf("steps", "weight", "@food")))), Msg.Home.SetLayout(pick(listOf(layout, TodayLayout()))),
        Msg.Home.UndoUnpin, Msg.Home.Preferences(pick(listOf("", "Alex", "x".repeat(60))), dice.nextBoolean()),
        Msg.Nav.OpenMedals, Msg.Nav.OpenProgress, Msg.Nav.ShowTrain(pick(TrainPage.entries)), Msg.Routines.PickFirst(dice.nextBoolean()), Msg.App.WorkoutTick,
    )
    val body = listOf(
        Msg.Steps.Log(pick(listOf(today, dayBefore(today), "2999-01-01", "not a day")), pick(listOf(null, 8_000, -1, Int.MAX_VALUE))), Msg.Steps.UndoDelete,
        Msg.Steps.Goal(pick(listOf(null, 10_000, -1, Int.MAX_VALUE))), Msg.Steps.Connect, Msg.Steps.Disconnect, Msg.Steps.Refresh,
        Msg.Steps.Permission(step.request ?: "stale", dice.nextBoolean()), Msg.Steps.Read(step.request ?: "stale", pick(listOf(null, mapOf(today to 5_000, "not a day" to 3)))),
        Msg.Health.ImportWorkouts, Msg.Health.AskToImport(model.health.importId ?: "stale"), Msg.Health.ImportPermission(model.health.importId ?: "stale", dice.nextBoolean()),
        Msg.Health.Imported(model.health.importId ?: "stale", pick(listOf(null, emptyList()))), Msg.Health.NutritionWritten(state.foodLog.take(2)),
        Msg.Activities.SetCalories(pick(listOf(CalorieSession.Draft, CalorieSession.Lift(state.history.firstOrNull()?.id ?: "gone"), CalorieSession.Activity(state.activitySessions.firstOrNull()?.id ?: "gone"))), pick(listOf(null, 300, -1, Int.MAX_VALUE)), dice.nextBoolean()),
    )
    val food = listOf(
        Msg.Food.ChangeGroupTime(entries, pick(listOf(450, -5, Int.MAX_VALUE))), Msg.Food.EditGroup(entries, pick(listOf(null, "", "Lunch")), null),
        Msg.Food.Combine(entries.toSet()), Msg.Food.Separate(entries, entries.take(1).toSet()), Msg.Food.UndoGroup, Msg.Food.DeleteGroup(entries), Msg.Food.DiaryPreferences(dice.nextBoolean(), dice.nextBoolean()),
        Msg.Food.CopyText("a line"), Msg.Food.Usual(entries, pick(UsualAction.entries)), Msg.Food.UsualSeen(suggestedMeals(model).firstOrNull()?.preference?.ids ?: entries), Msg.Food.RestoreSuggestions, Msg.Food.LogAdjusted, Msg.Food.RememberPortions,
        Msg.Food.SaveUsual(pick(listOf("", "Usual"))), Msg.Food.SchedulePattern(foodId), Msg.Food.DismissPattern(foodId), Msg.Food.ScheduleFood(foodId), Msg.Food.ScheduleMeal(state.meals.firstOrNull()?.id ?: "gone"),
        Msg.Food.DishAiChecked(pick(io.github.alexanderop.eisen.feature.food.DishAi.entries)), Msg.Food.DownloadDishAi, Msg.Food.DishAiDownloadFailed, Msg.Food.DishFailed(pick(DishFailure.entries)),
        Msg.Settings.SaveNutrition(Msg.Food.SaveGoal(2_200, pick(listOf(0, 160)), weight = WeightGoal())),
    )
    val own = model.timerSetup?.config?.boxing?.own?.firstOrNull()?.id ?: "own-9"
    val boxing = listOf(
        Msg.Timer.Open(TimerMode.BOXING), Msg.Timer.NewCombo(pick(listOf(null, 0, 99))), Msg.Timer.EditOwn(own), Msg.Timer.CloseCombo,
        Msg.Timer.OpenPicks, Msg.Timer.PickAll, Msg.Timer.PickNone, Msg.Timer.TogglePick(pick(listOf("jab", own))), Msg.Timer.ClosePicks,
        Msg.Timer.SetKnownCombos(KnownCombos(listOf("jab"), enabled = dice.nextBoolean())), Msg.Wods.ChooseCustom, Msg.Wods.TypeScheme(pick(listOf("", "21-15-9", "x"))),
    )
    val lift = state.history.firstOrNull()
    val logged = state.active?.exercises?.firstOrNull { log -> log.sets.any { it != null } }
    val data = listOfNotNull(
        Msg.Data.ConfirmRestore(model.restoreId ?: "stale"), Msg.Data.CancelRestore(model.restoreId ?: "stale"),
        Msg.Data.BackupRead(io.github.alexanderop.eisen.app.state.Loaded.Ok(freshState()), model.restoreId ?: "stale"),
        Msg.Settings.LightRoutine(pick(state.routines).id, dice.nextBoolean()),
        Msg.WorkoutScreen.Comeback(state.active?.id ?: "gone", pick(listOf(null, 5, 10, 25, -5, 100)), dice.nextBoolean()),
        Msg.Settings.NextLoad(lift?.id ?: "gone", lift?.exercises?.firstOrNull()?.id ?: "bench", pick(listOf(null, 60.0, -5.0, 1e9))),
        logged?.let { Msg.WorkoutScreen.RestoreSet(state.active, it, null) },
        Msg.WorkoutScreen.RestoreSet(started().workout, started().workout.exercises.first(), null),
    )
    return pick(pick(listOf(home, body, food, boxing, data)))
}
