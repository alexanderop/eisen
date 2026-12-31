package io.github.alexanderop.eisen.app.state

import io.github.alexanderop.eisen.feature.workout.TrainingPlan
import io.github.alexanderop.eisen.feature.workout.LiftEdit
import io.github.alexanderop.eisen.feature.workout.LiftGoal
import io.github.alexanderop.eisen.feature.workout.WeeklyGoals
import io.github.alexanderop.eisen.feature.workout.liftGoalsWithin
import io.github.alexanderop.eisen.feature.workout.withoutLoads
import io.github.alexanderop.eisen.feature.workout.withinLimits
import io.github.alexanderop.eisen.feature.workout.LiveTraining
import io.github.alexanderop.eisen.feature.workout.ActivityRoutine
import io.github.alexanderop.eisen.feature.workout.ActivitySession
import io.github.alexanderop.eisen.feature.workout.valid
import io.github.alexanderop.eisen.feature.habits.Habit
import io.github.alexanderop.eisen.feature.habits.HabitLayout
import io.github.alexanderop.eisen.feature.habits.MAX_HABITS
import io.github.alexanderop.eisen.feature.habits.validated
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.intOrNull
import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.core.Exercise
import io.github.alexanderop.eisen.core.Accent
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.core.catalogExercise
import io.github.alexanderop.eisen.core.unitDefaults
import io.github.alexanderop.eisen.feature.workout.ExerciseProgress
import io.github.alexanderop.eisen.feature.workout.Progress
import io.github.alexanderop.eisen.feature.workout.Routine
import io.github.alexanderop.eisen.feature.workout.slotWithin
import io.github.alexanderop.eisen.feature.workout.Workout
import io.github.alexanderop.eisen.feature.workout.WorkoutCalories
import io.github.alexanderop.eisen.feature.workout.MAX_WORKOUT_KCAL
import io.github.alexanderop.eisen.feature.workout.defaultRoutines
import io.github.alexanderop.eisen.feature.workout.nextRoutineId
import io.github.alexanderop.eisen.feature.workout.startProgress
import io.github.alexanderop.eisen.feature.workout.validPlan
import io.github.alexanderop.eisen.feature.timer.DEFAULT_TIMERS
import io.github.alexanderop.eisen.feature.timer.FRESH_TIMERS
import io.github.alexanderop.eisen.feature.timer.DEFAULT_TIMER_CALLS
import io.github.alexanderop.eisen.feature.timer.TimerCalls
import io.github.alexanderop.eisen.feature.timer.boxing.KnownCombos
import io.github.alexanderop.eisen.feature.timer.TimerConfig
import io.github.alexanderop.eisen.core.TimerEpoch
import io.github.alexanderop.eisen.feature.timer.TimerMode
import io.github.alexanderop.eisen.feature.timer.TimerPreset
import io.github.alexanderop.eisen.feature.timer.TimerSession
import io.github.alexanderop.eisen.feature.timer.timerConfig
import io.github.alexanderop.eisen.feature.timer.wod.Wod
import io.github.alexanderop.eisen.feature.timer.wod.isLibraryWod
import io.github.alexanderop.eisen.feature.timer.wod.wod
import io.github.alexanderop.eisen.feature.food.Daily
import io.github.alexanderop.eisen.feature.food.MAX_DAILIES
import io.github.alexanderop.eisen.feature.food.dailyWithin
import io.github.alexanderop.eisen.feature.food.weekdayOf
import io.github.alexanderop.eisen.feature.food.Food
import io.github.alexanderop.eisen.feature.food.FoodEntry
import io.github.alexanderop.eisen.feature.food.FoodGoal
import io.github.alexanderop.eisen.feature.food.entryWithin
import io.github.alexanderop.eisen.feature.food.foodIconNamed
import io.github.alexanderop.eisen.feature.food.foodWithin
import io.github.alexanderop.eisen.feature.food.goalWithin
import io.github.alexanderop.eisen.feature.food.MAX_MEALS
import io.github.alexanderop.eisen.feature.food.Meal
import io.github.alexanderop.eisen.feature.food.MealOffer
import io.github.alexanderop.eisen.feature.food.MealPreference
import io.github.alexanderop.eisen.feature.food.mealOffersWithin
import io.github.alexanderop.eisen.feature.food.mealPreferencesWithin
import io.github.alexanderop.eisen.feature.food.mealWithin
import io.github.alexanderop.eisen.feature.food.WeightEntry
import io.github.alexanderop.eisen.core.FoodPictures
import io.github.alexanderop.eisen.feature.food.GoalMark
import io.github.alexanderop.eisen.feature.food.WeightGoal
import io.github.alexanderop.eisen.feature.food.eveningOut
import io.github.alexanderop.eisen.feature.food.extrasWithin
import io.github.alexanderop.eisen.feature.food.goalMarksWithin
import io.github.alexanderop.eisen.feature.food.weightGoalWithin
import io.github.alexanderop.eisen.feature.food.weightsWithin

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class Settings(
    val unit: WeightUnit,
    val bar: Double,
    /** Rest in seconds after a set with all reps. */
    val restDone: Int,
    /** Rest in seconds after a set with missed reps. */
    val restMissed: Int,
    val sound: Boolean,
    /** Short vibration when a set, a stepper or a finished workout is tapped. */
    val haptics: Boolean,
    /** The rest opens as a full screen with the wheels. Off: only the small bar, which still opens it on a tap. */
    val restFullScreen: Boolean = true,
    /** What the voice of the interval timers says. One setting for all of them. */
    val timerCalls: TimerCalls = DEFAULT_TIMER_CALLS,
    /** The rest screen asks for the reps in reserve after a set, and a high final rating can offer a larger jump. */
    val trackRir: Boolean = true,
    /** The colour of buttons, rings and highlights. Older files have none: lime, the colour they had. */
    val accent: Accent = Accent.LIME,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val wodGear: Set<String> = emptySet(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val groupFoods: Boolean = true,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val recognizeMeals: Boolean = true,
    /** How packaged foods are drawn. */
    @EncodeDefault(EncodeDefault.Mode.NEVER) val foodPictures: FoodPictures = FoodPictures.PLAIN,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val habitLayout: HabitLayout = HabitLayout.ROWS,
    /** The pulse a lifter counts as recovered between sets, see `heartReview`. */
    @EncodeDefault(EncodeDefault.Mode.NEVER) val recoveredUnder: Int = io.github.alexanderop.eisen.feature.workout.DEFAULT_RECOVERED_UNDER,
)

/** The same shape the PWA stores and exports, so a backup moves between the two apps. */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class AppState(
    val version: Int,
    val settings: Settings,
    /**
     * Working weight per exercise id. A bodyweight exercise has an entry only while weight is added
     * to it (fails and increment 0). Older builds of both apps ignore such an entry.
     */
    val progress: Progress,
    val routines: List<Routine>,
    /** The workout the home screen offers next. */
    val nextRoutineId: String,
    val customExercises: List<Exercise>,
    val active: Workout?,
    /** Finished workouts, newest first. */
    val history: List<Workout>,
    /**
     * The lifter has picked the reps of a set by holding it once, so the workout screen no longer explains
     * how. Older files have no such field and older builds ignore it: no migration.
     */
    val pickedReps: Boolean = false,
    /**
     * The foods the phone knows besides the plain ones shipped in the app: the ones found by their barcode or
     * the search of Open Food Facts, kept so they need no network again, and the lifter's own. Older files have
     * no such field and older builds ignore it: no migration.
     */
    val foods: List<Food> = emptyList(),
    /**
     * The pictures the lifter chose for plain foods, by the food's id, as the picture's name (`"fdc:173944": "banana"`): the
     * plain foods themselves are the app's and are not kept here. Older files have no such field and older builds ignore
     * it: no migration. A name this build does not know is dropped when the file is read.
     */
    val plainIcons: Map<String, String> = emptyMap(),
    /** What was eaten, in the order it was logged. Each entry keeps its own numbers. */
    val foodLog: List<FoodEntry> = emptyList(),
    /** Automatic entries awaiting a successful Health Connect write. Never exported. */
    @EncodeDefault(EncodeDefault.Mode.NEVER) val pendingNutrition: Set<String> = emptySet(),
    /** The calories and protein a day should reach; either may be missing. */
    val foodGoal: FoodGoal = FoodGoal(),
    /**
     * The lifter's meals: named lists of foods with their amounts, each logged in one tap. Older files have no such
     * field and older builds ignore it: no migration.
     */
    val meals: List<Meal> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val mealPreferences: List<MealPreference> = emptyList(),
    /** The usual meals shown in the last four weeks, see [MealOffer]. Missing in older files, ignored by older builds: no migration. */
    @EncodeDefault(EncodeDefault.Mode.NEVER) val mealOffers: List<MealOffer> = emptyList(),
    /**
     * What the lifter eats every day, logged by itself or ticked, see [Daily]. Older files have no such field and older
     * builds ignore it: no migration. Left out of the file while empty, so a file without dailies saves as it was.
     */
    @EncodeDefault(EncodeDefault.Mode.NEVER) val dailies: List<Daily> = emptyList(),
    /**
     * The last day each daily is done on, by its id: logged, ticked, skipped or passed by. It is never logged again on that
     * day or before it, not even after its entry was deleted. Left out of the file while empty.
     */
    @EncodeDefault(EncodeDefault.Mode.NEVER) val dailyDone: Map<String, String> = emptyMap(),
    /** Food ids whose unsolicited schedule suggestion was dismissed. Manual review and scheduling remain available.
     * Optional in backups, so older files and builds are unaffected. */
    @EncodeDefault(EncodeDefault.Mode.NEVER) val dismissedFoodPatterns: Set<String> = emptySet(),
    /**
     * The lifter's weights in kilograms, one per day, in the order of the days. Older files have no such field and
     * older builds ignore it: no migration.
     */
    val weights: List<WeightEntry> = emptyList(),
    /** Manual observations and dated habit targets; automatic values remain derived from the existing logs. */
    @EncodeDefault(EncodeDefault.Mode.NEVER) val habits: List<Habit> = emptyList(),
    /** The goal pace, whether the weekly check-in adjusts the calorie target, and the check-in answered last. */
    val weightGoal: WeightGoal = WeightGoal(),
    /**
     * The calorie goal and its direction as they were from each day on ([GoalMark]), so a day is held against its own
     * goal. Left out of the file while the goal never changed: older files read as before, older builds ignore it.
     */
    @EncodeDefault(EncodeDefault.Mode.NEVER) val goalMarks: List<GoalMark> = emptyList(),
    /**
     * What the lifter gave a day more (or less) than its goal, by day. The days after it even it out by themselves
     * ([eveningOut]). Left out of the file while empty: older files read as before, older builds ignore it.
     */
    @EncodeDefault(EncodeDefault.Mode.NEVER) val goalExtras: Map<String, Int> = emptyMap(),
    /** Saved interval timers, in the order the Timer tab shows them. */
    val timerPresets: List<TimerPreset> = emptyList(),
    /** One manually entered total per local calendar day. Device readings stay out of the backup. */
    @EncodeDefault(EncodeDefault.Mode.NEVER) val dailySteps: Map<String, Int> = emptyMap(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val stepGoal: Int? = null,
    /** Ordered slots, including repeats. Both an unset layout and a cleared layout show no cards. */
    @EncodeDefault(EncodeDefault.Mode.NEVER) val todayCards: List<String>? = null,
    /** Once the whole page is customized, its rows own the progress pins too. */
    @EncodeDefault(EncodeDefault.Mode.NEVER) val muscleTargets: Map<String, Int> = emptyMap(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val strengthReference: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val todayLayout: TodayLayout? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val todayPresets: Map<String, TodayLayout> = emptyMap(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val greetingName: String = "",
    @EncodeDefault(EncodeDefault.Mode.NEVER) val morningWeighIn: Boolean = true,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val plan: List<TrainingPlan> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val weeklyGoals: WeeklyGoals = WeeklyGoals(),
    /** The weight to lift by a day, by exercise id. See [LiftGoal]. Left out of the file while there is none. */
    @EncodeDefault(EncodeDefault.Mode.NEVER) val liftGoals: Map<String, LiftGoal> = emptyMap(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val liveTraining: LiveTraining? = null,
    /** Local boot reference for the active strength or live workout. Never transfer it between phones. */
    @EncodeDefault(EncodeDefault.Mode.NEVER) val trainingEpoch: TimerEpoch? = null,
    /** Manual sessions snapshot their blocks so forgetting a routine leaves history intact. */
    @EncodeDefault(EncodeDefault.Mode.NEVER) val activitySessions: List<ActivitySession> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val activityRoutines: List<ActivityRoutine> = emptyList(),
    /** Finished interval timers, newest first. */
    val timerSessions: List<TimerSession> = emptyList(),
    /** The config each mode was last started with, so it opens the way the lifter left it. */
    val timerConfigs: Map<TimerMode, TimerConfig> = FRESH_TIMERS,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val knownCombos: KnownCombos = KnownCombos(),
    /** The lifter's own WODs, in the order the Timer tab shows them. The benchmarks are code, see [WOD_LIBRARY]. */
    val wods: List<Wod> = emptyList(),
    /**
     * The medals the lifter has seen: in the medal case, or on the card of a saved workout. Everything else of the
     * awards (XP, level, which medals are earned) is worked out from the history and never saved. Older files have no
     * such field and older builds ignore it: no migration. Not written while empty, so a file without medals stays as it was.
     */
    @EncodeDefault(EncodeDefault.Mode.NEVER) val seenMedals: List<String> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER) val nextEdits: Map<String, LiftEdit> = emptyMap(),
) {
    /** What each day carries for the [goalExtras] before it. Derived once per snapshot, like the bonuses. */
    val goalEvening: Map<String, Int> by lazy { eveningOut(goalExtras) }

    /**
     * Derived once per snapshot. Streaks and medals can look up many days in one pass. A day that was given more to eat
     * has its training in that already: the workout's calories do not raise its goal a second time.
     */
    val workoutBonuses: Map<String, Int> by lazy {
        val logged = history.asSequence().mapNotNull { it.calories } + activitySessions.asSequence().mapNotNull { it.calories }
        logged.filter { it.addToGoal && (goalExtras[it.day] ?: 0) <= 0 }.groupingBy { it.day }.fold(0) { total, entry ->
            (total + entry.kcal).coerceAtMost(1_000_000)
        }
    }
}

const val STATE_VERSION = 9

private val ORIGINAL_IDS = listOf("hackSquat", "bench", "row", "ohp", "deadlift")

private fun catalogProgress(ids: List<String>, unit: WeightUnit): Progress {
    val progress = linkedMapOf<String, ExerciseProgress>()
    for (id in ids) {
        val exercise = catalogExercise(id)
        if (exercise != null && exercise.equipment != Equipment.BODYWEIGHT) progress[id] = startProgress(exercise, unit)
    }
    return progress
}

fun freshState(unit: WeightUnit = WeightUnit.KG): AppState {
    val routines = defaultRoutines()
    return AppState(
        version = STATE_VERSION,
        settings = Settings(unit, unitDefaults(unit).bar, restDone = 90, restMissed = 300, sound = true, haptics = true),
        progress = catalogProgress(routines.flatMap { routine -> routine.slots.map { it.exerciseId } }, unit),
        routines = routines,
        nextRoutineId = routines[0].id,
        customExercises = emptyList(),
        active = null,
        history = emptyList(),
        timerPresets = emptyList(),
        timerSessions = emptyList(),
        timerConfigs = FRESH_TIMERS,
        wods = emptyList(),
    )
}

val StateJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

private val PrettyJson = Json(StateJson) { prettyPrint = true }

fun backupJson(state: AppState): String = encodeState(state.copy(pendingNutrition = emptySet(), trainingEpoch = null), pretty = true)

fun encodeState(state: AppState, pretty: Boolean = false): String =
    (if (pretty) PrettyJson else StateJson).encodeToString(AppState.serializer(), state)

/** What reading a stored state or a backup came to: the state, or why there is none. */
sealed interface Loaded {
    data class Ok(val state: AppState) : Loaded

    /** Not JSON at all: some other file. */
    data object NotJson : Loaded

    /** JSON, but not a state of this app. */
    data object NotEisen : Loaded

    /** Written by a newer build than this one. */
    data class TooNew(val version: Int) : Loaded

    /** A state of this app that cannot be read: what the reader stumbled over. */
    data class Broken(val reason: String) : Loaded
}

// Duplicate keys break Compose lists and make edits by id ambiguous. Refuse the
// entire import before replacing any local data, including an active workout.
private fun AppState.hasDuplicateKeys(): Boolean =
    routines.distinctBy { it.id }.size != routines.size ||
        routines.any { routine -> routine.slots.distinctBy { it.exerciseId }.size != routine.slots.size } ||
        history.distinctBy { it.id }.size != history.size ||
        habits.distinctBy { it.id }.size != habits.size ||
        timerSessions.distinctBy { it.id }.size != timerSessions.size ||
        timerPresets.distinctBy { it.id }.size != timerPresets.size ||
        active?.exercises?.let { logs -> logs.distinctBy { it.id }.size != logs.size } == true

/** Reads a stored state or a backup of any version, and says why when it cannot. */
fun loadState(json: String): Loaded {
    val element = try {
        StateJson.parseToJsonElement(json)
    } catch (_: SerializationException) {
        return Loaded.NotJson
    }
    val version = element.obj()?.get("version").int() ?: return Loaded.NotEisen
    if (version > STATE_VERSION) return Loaded.TooNew(version)
    return try {
        val migrated = migrate(element)
        if (!isAppState(migrated)) return Loaded.NotEisen
        val state = StateJson.decodeFromJsonElement<AppState>(migrated)
        if (state.hasDuplicateKeys()) return Loaded.Broken("duplicate workout or timer IDs")
        val custom = state.customExercises.associateBy { it.id }
        if (custom.size != state.customExercises.size || custom.keys.any { catalogExercise(it) != null }) {
            return Loaded.Broken("duplicate exercise IDs")
        }
        for (routine in state.routines) for (slot in routine.slots) {
            val exercise = catalogExercise(slot.exerciseId) ?: custom[slot.exerciseId]
            if (slot.plan?.validPlan() == false) return Loaded.Broken("invalid progression plan")
            if (slot != slotWithin(slot, exercise?.timed == true)) return Loaded.Broken("invalid sets or reps in a routine")
        }
        Loaded.Ok(inLimits(correctPlainFoodReferences(state)))
    } catch (error: Exception) {
        Loaded.Broken(error.message.orEmpty().lineSequence().first().take(REASON_LENGTH))
    }
}

/**
 * Older catalogues called the USDA skin-only record "Potatoes, raw". Restore those references to
 * the intended whole-potato record, without rewriting historical diary values or saved meal portions.
 * Apply on every load (including imported backups); already-corrected states are unchanged.
 */
private fun correctPlainFoodReferences(state: AppState): AppState {
    val old = "fdc:170032"
    val replacement = "fdc:170026"
    fun id(value: String) = if (value == old) replacement else value
    fun ids(values: List<String>) = values.map(::id)
    // An explicitly chosen setting for the new id wins over the obsolete one.
    fun <T> keys(values: Map<String, T>): Map<String, T> =
        when {
            old !in values -> values
            replacement in values -> values - old
            else -> (values - old) + (replacement to values.getValue(old))
        }
    return state.copy(
        foodLog = state.foodLog.map { entry -> if (entry.foodId == old) entry.copy(foodId = replacement) else entry },
        meals = state.meals.map { meal -> meal.copy(items = meal.items.map { item ->
            if (item.foodId == old) item.copy(foodId = replacement) else item
        }) },
        dailies = state.dailies.map { daily -> daily.copy(items = daily.items.map { item ->
            if (item.foodId == old) item.copy(foodId = replacement) else item
        }) },
        plainIcons = keys(state.plainIcons),
        dismissedFoodPatterns = state.dismissedFoodPatterns.map(::id).toSet(),
        mealPreferences = state.mealPreferences.map { it.copy(ids = ids(it.ids), amounts = keys(it.amounts)) },
        mealOffers = state.mealOffers.map { it.copy(ids = ids(it.ids)) },
    )
}

const val MAX_DAILY_STEPS = 999_999
internal fun validStepDay(day: String) = day.length == 10 && day >= "1900-01-01" && weekdayOf(day) != null

internal fun cleanTodayCards(keys: List<String>): List<String> =
    keys.filter { it.isNotBlank() && it.length <= 256 }

private const val REASON_LENGTH = 140

/** The state of a stored state or a backup of any version. Null when [loadState] has none. */
fun decodeState(json: String): AppState? = (loadState(json) as? Loaded.Ok)?.state

/** What a file holds that has limits of its own: the WODs, boxing plans with one round per round, the foods, what was eaten, the goal and the meals, and the weights with their goal. */
private fun inLimits(state: AppState): AppState {
    fun clean(trace: io.github.alexanderop.eisen.core.HeartTrace?) = trace?.takeIf { it.points.isNotEmpty() && it.valid() }
    fun validCalories(value: WorkoutCalories?) = value?.takeIf { it.kcal in 1..MAX_WORKOUT_KCAL && it.day.length == 10 && weekdayOf(it.day) != null }
    fun boxing(config: TimerConfig) = if (config.mode == TimerMode.BOXING || config.mode == TimerMode.NORWEGIAN || config.heart != null) timerConfig(config) else config
    return state.copy(
        settings = state.settings.copy(recoveredUnder = state.settings.recoveredUnder.coerceIn(io.github.alexanderop.eisen.feature.workout.RECOVERED_UNDER)),
        greetingName = state.greetingName.trim().take(24),
        liveTraining = state.liveTraining?.takeIf { it.valid() }?.let { it.copy(heart = clean(it.heart)) },
        active = state.active?.copy(calories = null, heart = clean(state.active.heart)),
        history = state.history.map { it.copy(calories = validCalories(it.calories), heart = clean(it.heart)) },
        activitySessions = state.activitySessions.filter { it.valid() }.distinctBy { it.id }
            .map { it.copy(calories = validCalories(it.calories), heart = clean(it.heart)) },
        activityRoutines = state.activityRoutines.filter { it.valid() }.distinctBy { it.name.lowercase() },
        plan = state.plan.mapNotNull { it.withinLimits()?.withoutLoads() }.distinctBy { it.id },
        weeklyGoals = state.weeklyGoals.withinLimits(),
        liftGoals = liftGoalsWithin(state.liftGoals),
        nextEdits = state.nextEdits.filter { (id, edit) ->
            state.routines.any { it.id == id && it.withoutLoads().slots == edit.expected } &&
                edit.expected.any { it.exerciseId == edit.source } &&
                (edit.weight == null || edit.weight in 0.0..io.github.alexanderop.eisen.core.MAX_WEIGHT)
        },
        wods = ownWods(state.wods),
        dailySteps = state.dailySteps.filter { (day, value) -> validStepDay(day) && value in 0..MAX_DAILY_STEPS },
        stepGoal = state.stepGoal?.takeIf { it in 1..MAX_DAILY_STEPS },
        todayCards = if (state.todayLayout == null) state.todayCards?.let(::cleanTodayCards) else null,
        muscleTargets = state.muscleTargets.filter { (key, sets) -> io.github.alexanderop.eisen.core.validMuscleTarget(key, sets) },
        strengthReference = state.strengthReference?.takeIf { io.github.alexanderop.eisen.feature.progress.competitionSample(it) != null },
        todayLayout = state.todayLayout?.cleaned(),
        todayPresets = state.todayPresets.cleanLayouts(),
        morningWeighIn = state.todayLayout?.hasWeighIn ?: state.morningWeighIn,
        knownCombos = state.knownCombos.validated(),
        timerConfigs = state.timerConfigs.mapValues { (_, config) -> boxing(config) },
        timerPresets = state.timerPresets.map { it.copy(config = boxing(it.config)) },
        timerSessions = state.timerSessions.map { it.copy(config = boxing(it.config), heart = clean(it.heart)) },
        foods = state.foods.map(::foodWithin).distinctBy { it.id },
        plainIcons = state.plainIcons.filter { (id, icon) -> id.isNotBlank() && foodIconNamed(icon) != null }.mapValues { (_, icon) -> icon.trim() },
        foodLog = state.foodLog.map(::entryWithin).distinctBy { it.id },
        foodGoal = goalWithin(state.foodGoal),
        mealPreferences = mealPreferencesWithin(state.mealPreferences),
        mealOffers = mealOffersWithin(state.mealOffers),
        meals = state.meals.mapNotNull(::mealWithin).distinctBy { it.id }.take(MAX_MEALS),
        habits = state.habits.mapNotNull { it.validated() }.take(MAX_HABITS),
        dailies = state.dailies.mapNotNull(::dailyWithin).distinctBy { it.id }.take(MAX_DAILIES),
        dailyDone = state.dailyDone.filter { (id, day) -> state.dailies.any { it.id == id } && weekdayOf(day) != null },
        dismissedFoodPatterns = state.dismissedFoodPatterns.filter { it.isNotBlank() }.toSet(),
        weights = weightsWithin(state.weights),
        weightGoal = weightGoalWithin(state.weightGoal),
        goalMarks = goalMarksWithin(state.goalMarks),
        goalExtras = extrasWithin(state.goalExtras),
        seenMedals = state.seenMedals.filter { it.isNotBlank() && it.length <= MEDAL_ID_LENGTH }.distinct().take(MAX_SEEN_MEDALS),
    )
}

/** A medal id is short ("record:hackSquat"); a longer one in a file is not one of this app's. */
private const val MEDAL_ID_LENGTH = 80

/** Far more medals than the case has: a hand-edited file cannot grow the state without end. */
private const val MAX_SEEN_MEDALS = 500

/**
 * The lifter's WODs from a file, brought into their limits. A hand-edited one with the id of a
 * benchmark or of an earlier one would hide that one, so it is left out.
 */
private fun ownWods(wods: List<Wod>): List<Wod> = wods.map(::wod).filterNot { isLibraryWod(it.id) }.distinctBy { it.id }

private fun JsonElement?.obj(): JsonObject? = this as? JsonObject
private fun JsonElement?.arr(): JsonArray? = this as? JsonArray
private fun JsonElement?.prim(): JsonPrimitive? = (this as? JsonPrimitive)?.takeIf { it !is JsonNull }
private fun JsonElement?.int(): Int? = prim()?.takeIf { !it.isString }?.let { it.intOrNull ?: it.doubleOrNull?.takeIf { d -> d % 1.0 == 0.0 }?.toInt() }
private fun JsonElement?.num(): Double? = prim()?.takeIf { !it.isString }?.doubleOrNull
private fun JsonElement?.str(): String? = prim()?.takeIf { it.isString }?.content
/** What JavaScript's `String(value)` gives for the values an id can be. */
private fun JsonElement?.text(): String = prim()?.content ?: "undefined"

private fun JsonObject.with(vararg entries: Pair<String, JsonElement>): JsonObject = JsonObject(this + entries)
private fun JsonObject.without(vararg keys: String): JsonObject = JsonObject(this - keys.toSet())

/** Starting weights that version 2 shipped with, to tell an untouched install from an edited one. */
private val V2_START = mapOf(
    WeightUnit.KG to mapOf("hackSquat" to 20.0, "bench" to 20.0, "row" to 30.0, "ohp" to 20.0, "deadlift" to 40.0),
    WeightUnit.LB to mapOf("hackSquat" to 50.0, "bench" to 45.0, "row" to 65.0, "ohp" to 45.0, "deadlift" to 95.0),
)

/** Version 4 workouts carry their own name and copy each exercise's name and equipment. */
private fun upgradeWorkout(workout: JsonElement): JsonElement {
    val source = workout.obj() ?: return workout
    val type = source["type"]
    val exercises = (source["exercises"].arr() ?: JsonArray(emptyList())).mapNotNull { it.obj() }.map { log ->
        val id = log["id"].text()
        val exercise = catalogExercise(id)
        log.with(
            "name" to JsonPrimitive(exercise?.name ?: id),
            "equipment" to StateJson.encodeToJsonElement(exercise?.equipment ?: Equipment.BARBELL),
        )
    }
    return source.without("type", "exercises").with(
        "routineId" to (type ?: JsonNull),
        "name" to JsonPrimitive("Workout ${type.text()}"),
        "exercises" to JsonArray(exercises),
    )
}

private fun fiveDeadliftSets(routine: JsonElement): JsonElement {
    val source = routine.obj() ?: return routine
    val slots = source["slots"].arr() ?: return routine
    return source.with(
        "slots" to JsonArray(
            slots.map { slot ->
                val entry = slot.obj()
                if (entry != null && entry["exerciseId"].str() == "deadlift" && entry["sets"].int() == 1 && entry["reps"].int() == 5) {
                    entry.with("sets" to JsonPrimitive(5))
                } else {
                    slot
                }
            },
        ),
    )
}

/** Brings a stored state or backup from any older version up to the current one. */
fun migrate(value: JsonElement): JsonElement {
    var data = value.obj() ?: return value

    // Version 1 had the barbell squat where the hack squat is now. Its logs carry over.
    if (data["version"].int() == 1) {
        val text = StateJson.encodeToString(JsonObject.serializer(), data.with("version" to JsonPrimitive(2)))
            .replace("\"id\":\"squat\"", "\"id\":\"hackSquat\"")
            .replace("\"squat\":{", "\"hackSquat\":{")
        data = StateJson.parseToJsonElement(text) as JsonObject
    }

    val unit = if (data["settings"].obj()?.get("unit").str() == "lb") WeightUnit.LB else WeightUnit.KG

    // Version 3 changed the starting weights. An install still on the old ones gets the new ones.
    if (data["version"].int() == 2) {
        val progress = data["progress"].obj()
        val untouched = data["history"].arr()?.isEmpty() == true &&
            data["active"] is JsonNull &&
            ORIGINAL_IDS.all { id -> progress?.get(id).obj()?.get("weight").num() == V2_START.getValue(unit)[id] }
        data = data.with("version" to JsonPrimitive(3))
        if (untouched) data = data.with("progress" to StateJson.encodeToJsonElement(catalogProgress(ORIGINAL_IDS, unit)))
    }

    // Version 4 made workouts editable: the fixed A/B program became two ordinary workouts.
    if (data["version"].int() == 3) {
        val defaults = catalogProgress(ORIGINAL_IDS, unit)
        val stored = data["progress"].obj()
        val progress = ORIGINAL_IDS.associateWith { id ->
            val entry = stored?.get(id).obj()
            val base = defaults.getValue(id)
            base.copy(
                weight = entry?.get("weight").num() ?: base.weight,
                fails = entry?.get("fails").int() ?: base.fails,
            )
        }
        val active = data["active"]
        data = data.without("nextType").with(
            "version" to JsonPrimitive(4),
            "progress" to StateJson.encodeToJsonElement(progress),
            "routines" to StateJson.encodeToJsonElement(defaultRoutines()),
            "nextRoutineId" to JsonPrimitive(if (data["nextType"].str() == "B") "B" else "A"),
            "customExercises" to JsonArray(emptyList()),
            "active" to (if (active == null || active is JsonNull) JsonNull else upgradeWorkout(active)),
            "history" to JsonArray((data["history"].arr() ?: JsonArray(emptyList())).map(::upgradeWorkout)),
        )
    }

    // Version 5 made the deadlift 5×5 too. A workout still on the old single set gets all five.
    if (data["version"].int() == 4) {
        data = data.with("version" to JsonPrimitive(5))
        data["routines"].arr()?.let { routines -> data = data.with("routines" to JsonArray(routines.map(::fiveDeadliftSets))) }
    }

    // Version 6 added vibration on taps. It starts switched on.
    if (data["version"].int() == 5) {
        data = data.with("version" to JsonPrimitive(6))
        data["settings"].obj()?.let { settings -> data = data.with("settings" to settings.with("haptics" to JsonPrimitive(true))) }
    }

    // Version 7 added the interval timers, their voice and the last config of each mode.
    if (data["version"].int() == 6) {
        data = data.with(
            "version" to JsonPrimitive(7),
            "timerPresets" to JsonArray(emptyList()),
            "timerSessions" to JsonArray(emptyList()),
            "timerConfigs" to StateJson.encodeToJsonElement(FRESH_TIMERS),
        )
        data["settings"].obj()?.let { settings ->
            data = data.with("settings" to settings.with("timerCalls" to StateJson.encodeToJsonElement(DEFAULT_TIMER_CALLS)))
        }
    }

    // Version 8 added the lifter's own WODs.
    if (data["version"].int() == 7) {
        data = data.with("version" to JsonPrimitive(8), "wods" to JsonArray(emptyList()))
    }

    // Version 9 added the boxing timer.
    if (data["version"].int() == 8) {
        val configs = data["timerConfigs"].obj() ?: JsonObject(emptyMap())
        data = data.with(
            "version" to JsonPrimitive(9),
            "timerConfigs" to configs.with("boxing" to StateJson.encodeToJsonElement(DEFAULT_TIMERS.getValue(TimerMode.BOXING))),
        )
    }

    return data
}

fun isAppState(value: JsonElement): Boolean {
    val data = value.obj() ?: return false
    return data["version"].int() == STATE_VERSION &&
        data["history"] is JsonArray &&
        data["routines"].arr()?.isNotEmpty() == true &&
        data["customExercises"] is JsonArray &&
        data["settings"] is JsonObject &&
        data["progress"] is JsonObject
}
