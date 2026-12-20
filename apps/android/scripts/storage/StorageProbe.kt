// Storage benchmark for GitHub issue #6. Not part of the app: copy this file into a disposable build's
// app/src/main/kotlin/io/github/alexanderop/eisen/app/runtime/ and call runStorageProbe(context).
// It lives in app.runtime because LocalFiles and Cmd are internal to the app module.
package io.github.alexanderop.eisen.app.runtime

import android.content.Context
import android.os.Build
import android.os.Trace
import android.util.Log
import io.github.alexanderop.eisen.app.elm.Cmd
import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.app.state.Loaded
import io.github.alexanderop.eisen.app.state.StateJson
import io.github.alexanderop.eisen.app.state.encodeState
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.app.state.loadState
import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.core.catalogExercise
import io.github.alexanderop.eisen.feature.food.Food
import io.github.alexanderop.eisen.feature.food.FoodEntry
import io.github.alexanderop.eisen.feature.food.FoodSource
import io.github.alexanderop.eisen.feature.food.Meal
import io.github.alexanderop.eisen.feature.food.MealItem
import io.github.alexanderop.eisen.feature.workout.ExerciseLog
import io.github.alexanderop.eisen.feature.workout.Workout
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.encodeToJsonElement
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.ceil
import kotlin.random.Random

private const val TAG = "EisenStorage"
private val running = AtomicBoolean(false)

/** Sizes of a synthetic history. Same seed, same bytes: runs on two phones compare. */
internal data class ProbeSize(
    val name: String,
    val workouts: Int,
    val exercisesPerWorkout: Int,
    val setsPerExercise: Int,
    val foodEntries: Int,
    val foods: Int,
    val meals: Int,
    val seed: Int,
) {
    val sets get() = workouts * exercisesPerWorkout * setsPerExercise
}

internal val PROBE_SMALL = ProbeSize("small", workouts = 100, exercisesPerWorkout = 5, setsPerExercise = 4, foodEntries = 1_000, foods = 50, meals = 5, seed = 6)
internal val PROBE_LARGE = ProbeSize("large", workouts = 1_000, exercisesPerWorkout = 5, setsPerExercise = 4, foodEntries = 10_000, foods = 300, meals = 20, seed = 6)

/**
 * Runs the benchmark on its own thread and returns at once. Results go to logcat under [TAG].
 * Uses only `cacheDir/eisen-storage-probe`, deleted afterwards; the app's own eisen.json is never touched.
 */
fun runStorageProbe(context: Context, repetitions: Int = 30, warmup: Int = 5): Thread? {
    if (!running.compareAndSet(false, true)) {
        Log.i(TAG, "skipped reason=already-running")
        return null
    }
    val app = context.applicationContext
    return Thread({
        try {
            val root = File(app.cacheDir, "eisen-storage-probe/${System.currentTimeMillis()}")
            storageProbe(root, repetitions, warmup, deviceLine(app)) { Log.i(TAG, it) }
        } catch (error: Throwable) {
            Log.e(TAG, "done ok=false error=${error::class.simpleName}: ${error.message}", error)
        } finally {
            running.set(false)
        }
    }, "EisenStorageProbe").apply { start() }
}

/**
 * Writes the synthetic [size] history as the app's real eisen.json, for measuring the UI by hand on a large file.
 * Only for a disposable install: it refuses when a state already exists. Restart the app afterwards.
 */
fun seedStorageProbeState(context: Context, large: Boolean = true): Thread {
    val app = context.applicationContext
    return Thread({
        val files = LocalFiles(app.filesDir)
        if (File(app.filesDir, "eisen.json").exists()) {
            Log.i(TAG, "seed ok=false reason=eisen.json-exists")
            return@Thread
        }
        val size = if (large) PROBE_LARGE else PROBE_SMALL
        val state = probeState(size)
        files.write(listOf(Cmd.Save(state)))
        Log.i(TAG, "seed ok=true dataset=${size.name} bytes=${File(app.filesDir, "eisen.json").length()} restart=required")
    }, "EisenStorageSeed").apply { start() }
}

private fun deviceLine(context: Context): String {
    val info = context.packageManager.getPackageInfo(context.packageName, android.content.pm.PackageManager.PackageInfoFlags.of(0))
    val debuggable = (context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
    return "device manufacturer=${Build.MANUFACTURER} model=${Build.MODEL} sdk=${Build.VERSION.SDK_INT} abi=${Build.SUPPORTED_ABIS.firstOrNull()} " +
        "fingerprint=${Build.FINGERPRINT} build=${info.versionName}(${info.longVersionCode}) debuggable=$debuggable"
}

/** The whole benchmark against [root]. Plain JVM apart from Trace, so a Robolectric test can run it. True when every check passed. */
internal fun storageProbe(root: File, repetitions: Int, warmup: Int, header: String, log: (String) -> Unit): Boolean {
    val started = System.nanoTime()
    log(header)
    log("config repetitions=$repetitions warmup=$warmup dir=${root.absolutePath}")
    var ok = true
    try {
        for (size in listOf(PROBE_SMALL, PROBE_LARGE)) {
            val dir = File(root, size.name).apply { mkdirs() }
            ok = Bench(size, dir, repetitions, warmup, log).run() && ok
        }
    } finally {
        root.deleteRecursively()
    }
    log("done ok=$ok totalMs=${(System.nanoTime() - started) / 1_000_000}")
    return ok
}

private class Bench(val size: ProbeSize, val dir: File, val repetitions: Int, val warmup: Int, val log: (String) -> Unit) {
    val stateFile = File(dir, "eisen.json")
    var ok = true

    fun run(): Boolean {
        val base = probeState(size)
        LocalFiles(dir).write(listOf(Cmd.Save(base)))
        log("dataset name=${size.name} workouts=${size.workouts} sets=${size.sets} foodEntries=${size.foodEntries} foods=${size.foods} meals=${size.meals} seed=${size.seed} bytes=${stateFile.length()}")
        check("initial", base)
        load()
        val afterSets = logSets(base)
        saveMeals(afterSets)
        recovery(base)
        return ok
    }

    /** Opening, as Persistence.read does it: recover, read the file, parse, migrate and check. */
    fun load() {
        val read = Samples(); val parse = Samples(); val total = Samples()
        val first = timed { LocalFiles(dir).apply { recover() }.state() }.second
        log("timing dataset=${size.name} op=load phase=firstTotal n=1 ms=${fmt(first)} note=page-cache-warm")
        repeat(warmup + repetitions) { i ->
            val keep = i >= warmup
            val (bytes, tRead) = timed("load:read") { Files.readAllBytes(stateFile.toPath()) }
            val (_, tParse) = timed("load:parse") { loadState(String(bytes)) }
            val (_, tTotal) = timed("load:total") { LocalFiles(dir).apply { recover() }.state() }
            if (keep) { read += tRead; parse += tParse; total += tTotal }
        }
        val bytes = stateFile.length()
        report("load", "read", read, bytes)
        report("load", "parse", parse, bytes)
        report("load", "total", total, bytes)
    }

    /** Logging one set of the active workout, the save that happens most. */
    fun logSets(base: AppState): AppState {
        var state = base
        val slots = state.active!!.exercises.flatMapIndexed { e, log -> log.sets.indices.map { e to it } }
        return writes("logSet", repetitions + warmup, { i ->
            val (e, s) = slots[i % slots.size]
            val active = state.active!!
            val exercises = active.exercises.mapIndexed { index, log ->
                if (index != e) log else log.copy(
                    sets = log.sets.toMutableList().also { it[s] = 5 - (i % 3) },
                    rir = log.sets.indices.map { if (it == s) i % 4 else log.rir.getOrNull(it) },
                )
            }
            state = state.copy(active = active.copy(exercises = exercises))
            state
        })
    }

    /** Logging a saved meal (its items become entries) and updating that meal, in one save. */
    fun saveMeals(base: AppState): AppState {
        var state = base
        val day = LocalDate.of(2026, 12, 20)
        return writes("saveMeal", repetitions + warmup, { i ->
            val meal = state.meals[i % state.meals.size]
            val at = day.atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli() + i * 60_000L
            val entries = meal.items.mapIndexed { n, item ->
                FoodEntry("probe-meal-$i-$n", item.foodId, item.name, item.amount, item.unit, item.kcal, item.protein, item.carbs, item.fat, at, day.toString())
            }
            val updated = meal.copy(items = meal.items.map { it.copy(amount = it.amount?.let { a -> if (a >= 400) 100.0 else a + 10 }) })
            state = state.copy(foodLog = state.foodLog + entries, meals = state.meals.map { if (it.id == meal.id) updated else it })
            state
        })
    }

    /**
     * For each repetition: the change to the model (main thread in the app), serialization, the disk steps of
     * LocalFiles' single-file path on the already encoded bytes, then the real LocalFiles.write end to end.
     */
    fun writes(op: String, count: Int, change: (Int) -> AppState): AppState {
        val mutate = Samples(); val encode = Samples(); val write = Samples(); val fsync = Samples(); val rename = Samples()
        val disk = Samples(); val save = Samples()
        var last: AppState? = null
        var bytes = 0
        repeat(count) { i ->
            val keep = i >= warmup
            val (state, tMutate) = timed("$op:mutate") { change(i) }
            val (data, tEncode) = timed("$op:encode") { encodeState(state).toByteArray() }
            val tmp = File(dir, "eisen.json.tmp")
            val (out, tWrite) = timed("$op:disk:write") { FileOutputStream(tmp).also { it.write(data) } }
            val (_, tSync) = timed("$op:disk:fsync") { out.use { it.fd.sync() } }
            val (_, tRename) = timed("$op:disk:rename") {
                Files.move(tmp.toPath(), stateFile.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            }
            val (_, tSave) = timed("$op:localFilesWrite") { LocalFiles(dir).write(listOf(Cmd.Save(state))) }
            if (keep) {
                mutate += tMutate; encode += tEncode; write += tWrite; fsync += tSync; rename += tRename
                disk += tWrite + tSync + tRename; save += tSave
            }
            bytes = data.size
            last = state
        }
        report(op, "mutate", mutate, bytes)
        report(op, "encode", encode, bytes)
        report(op, "diskWrite", write, bytes)
        report(op, "diskFsync", fsync, bytes)
        report(op, "diskRename", rename, bytes)
        report(op, "disk", disk, bytes)
        report(op, "localFilesWrite", save, bytes)
        val final = last!!
        check(op, final)
        return final
    }

    /** Crashes simulated by leaving the files as a killed process would. A new LocalFiles is what a restart builds. */
    fun recovery(base: AppState) {
        val next = base.copy(foodLog = base.foodLog + FoodEntry("probe-recovery", null, "Quick", null, kcal = 500, at = 1L, day = "2026-12-20"))
        val nextBytes = encodeState(next).toByteArray()
        val tmp = File(dir, "eisen.json.tmp")
        val marker = File(dir, "pending-commit")
        val timer = File(dir, "timer-run.json")

        fun reset() {
            dir.listFiles()?.forEach { it.delete() }
            LocalFiles(dir).write(listOf(Cmd.Save(base)))
        }

        fun commitMarker(text: String) {
            val staged = File(dir, "pending-commit.tmp")
            FileOutputStream(staged).use { it.write(text.toByteArray()); it.fd.sync() }
            Files.move(staged.toPath(), marker.toPath(), StandardCopyOption.ATOMIC_MOVE)
        }

        fun case(name: String, expected: AppState, extra: () -> Boolean = { true }) {
            val (result, ms) = timed("recovery:$name") { runCatching { LocalFiles(dir).apply { recover() }.state() } }
            val loaded = result.getOrNull()
            val pass = loaded == expected && !marker.exists() && extra()
            ok = ok && pass
            log("recovery dataset=${size.name} case=$name ok=$pass ms=${fmt(ms)} error=${result.exceptionOrNull()?.message}")
        }

        // Killed while staging: a torn tmp and no marker. The old file stays; the next save overwrites the tmp.
        reset()
        FileOutputStream(tmp).use { it.write(nextBytes, 0, nextBytes.size / 2) }
        case("tornStage", base)
        LocalFiles(dir).write(listOf(Cmd.Save(next)))
        case("saveAfterTornStage", next)

        // Killed after a multi-file batch committed its marker, before any move.
        reset()
        timer.writeText("{}")
        FileOutputStream(tmp).use { it.write(nextBytes); it.fd.sync() }
        commitMarker("+eisen.json\n-timer-run.json")
        case("committedBatch", next) { !timer.exists() && !tmp.exists() }

        // Killed halfway through replaying that batch: eisen.json already moved, marker still there.
        reset()
        timer.writeText("{}")
        FileOutputStream(tmp).use { it.write(nextBytes); it.fd.sync() }
        commitMarker("+eisen.json\n-timer-run.json")
        Files.move(tmp.toPath(), stateFile.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        case("halfReplayed", next) { !timer.exists() }

        // The main file itself torn (no atomic rename, or flash damage). Expected: DAMAGED, and no older copy to fall back to.
        reset()
        val whole = stateFile.readBytes()
        stateFile.writeBytes(whole.copyOf(whole.size / 2))
        val (result, ms) = timed("recovery:tornMain") { runCatching { LocalFiles(dir).apply { recover() }.state() } }
        val problem = (result.exceptionOrNull() as? StateReadFailure)?.problem
        val pass = problem == ReadProblem.DAMAGED
        ok = ok && pass
        log("recovery dataset=${size.name} case=tornMain ok=$pass ms=${fmt(ms)} problem=$problem fallback=none")
        reset()
    }

    /** A fresh reader gets back exactly the state that was written. */
    fun check(op: String, expected: AppState) {
        val loaded = (loadState(stateFile.readText()) as? Loaded.Ok)?.state
        val same = loaded == expected
        ok = ok && same
        val diff = if (same || loaded == null) "" else " differs=" + differingFields(expected, loaded).joinToString(",")
        log("roundtrip dataset=${size.name} op=$op ok=$same history=${loaded?.history?.size} foodLog=${loaded?.foodLog?.size} meals=${loaded?.meals?.size}$diff")
    }

    fun report(op: String, phase: String, samples: Samples, bytes: Number) {
        log("timing dataset=${size.name} op=$op phase=$phase n=${samples.size} median=${fmt(samples.percentile(50.0))} p95=${fmt(samples.percentile(95.0))} min=${fmt(samples.min())} max=${fmt(samples.max())} bytes=$bytes unit=ms")
        log("samples dataset=${size.name} op=$op phase=$phase ms=${samples.values.joinToString(",") { fmt(it) }}")
    }

    fun <T> timed(section: String, block: () -> T): Pair<T, Double> {
        Trace.beginSection("$TAG:${size.name}:$section".take(127))
        try {
            return timed(block)
        } finally {
            Trace.endSection()
        }
    }
}

private fun differingFields(a: AppState, b: AppState): List<String> {
    val x = StateJson.encodeToJsonElement(a) as JsonObject
    val y = StateJson.encodeToJsonElement(b) as JsonObject
    return (x.keys + y.keys).filter { x[it] != y[it] }
}

private fun <T> timed(block: () -> T): Pair<T, Double> {
    val start = System.nanoTime()
    val value = block()
    return value to (System.nanoTime() - start) / 1_000_000.0
}

private class Samples {
    val values = mutableListOf<Double>()
    val size get() = values.size
    operator fun plusAssign(value: Double) { values += value }
    fun min() = values.minOrNull() ?: Double.NaN
    fun max() = values.maxOrNull() ?: Double.NaN

    /** Nearest rank: p95 of 30 samples is the 29th smallest. */
    fun percentile(p: Double): Double {
        if (values.isEmpty()) return Double.NaN
        val sorted = values.sorted()
        return sorted[(ceil(p / 100 * sorted.size).toInt() - 1).coerceIn(0, sorted.lastIndex)]
    }
}

private fun fmt(ms: Double) = "%.3f".format(java.util.Locale.ROOT, ms)

private val PROBE_EXERCISES = listOf("hackSquat", "bench", "row", "ohp", "deadlift", "dips", "pullups")

private fun ean13(random: Random): String {
    val digits = List(12) { if (it == 0) 4 else random.nextInt(10) }
    val sum = digits.mapIndexed { i, d -> if (i % 2 == 0) d else d * 3 }.sum()
    return digits.joinToString("") + ((10 - sum % 10) % 10)
}

private fun round1(value: Double) = Math.round(value * 10) / 10.0

/**
 * A five-year history at [size]: workouts every other day with weighted sets and reps in reserve, scanned foods
 * with barcodes, several entries a day and saved meals, plus an active workout with empty sets to log into.
 * Values already sit inside the limits loadState applies, so a round trip compares equal.
 */
internal fun probeState(size: ProbeSize): AppState {
    val random = Random(size.seed)
    val start = LocalDate.of(2021, 12, 20)
    val days = 5 * 365
    val base = freshState(WeightUnit.KG)

    fun log(id: String, sets: Int, filled: Boolean): ExerciseLog {
        val exercise = catalogExercise(id)!!
        val body = exercise.equipment == Equipment.BODYWEIGHT
        return ExerciseLog(
            id = id,
            name = exercise.name,
            equipment = exercise.equipment,
            weight = if (body) 0.0 else 20.0 + 2.5 * random.nextInt(0, 60),
            targetReps = if (body) null else 5,
            sets = List(sets) { if (filled) random.nextInt(3, 9) else null },
            rir = if (filled) List(sets) { random.nextInt(0, 5) } else emptyList(),
        )
    }

    val history = List(size.workouts) { w ->
        val day = start.plusDays((w.toLong() * days) / size.workouts)
        val startedAt = day.atTime(18, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        val ids = List(size.exercisesPerWorkout) { PROBE_EXERCISES[(w + it) % PROBE_EXERCISES.size] }
        Workout(
            id = "probe-workout-$w",
            routineId = if (w % 2 == 0) "A" else "B",
            name = if (w % 2 == 0) "Workout A" else "Workout B",
            unit = WeightUnit.KG,
            startedAt = startedAt,
            finishedAt = startedAt + 3_600_000,
            exercises = ids.map { log(it, size.setsPerExercise, filled = true) },
        )
    }.reversed()

    val foods = List(size.foods) { f ->
        Food(
            id = "probe-food-$f",
            name = "Probe food $f",
            brand = "Brand ${f % 17}",
            barcode = ean13(random),
            kcal = round1(random.nextDouble(20.0, 600.0)),
            protein = round1(random.nextDouble(0.0, 30.0)),
            carbs = round1(random.nextDouble(0.0, 80.0)),
            fat = round1(random.nextDouble(0.0, 40.0)),
            serving = 100.0,
            pack = 500.0,
            source = FoodSource.SCANNED,
        )
    }

    fun portion(food: Food): Triple<Double, Int, Double> {
        val amount = (random.nextInt(5, 40) * 10).toDouble()
        return Triple(amount, (food.kcal * amount / 100).toInt(), round1(food.protein * amount / 100))
    }

    val foodLog = List(size.foodEntries) { n ->
        val day = start.plusDays((n.toLong() * days) / size.foodEntries)
        val food = foods[random.nextInt(foods.size)]
        val (amount, kcal, protein) = portion(food)
        FoodEntry(
            id = "probe-entry-$n",
            foodId = food.id,
            name = food.name,
            amount = amount,
            kcal = kcal,
            protein = protein,
            carbs = round1(food.carbs!! * amount / 100),
            fat = round1(food.fat!! * amount / 100),
            at = day.atTime(8 + n % 12, 0).toInstant(ZoneOffset.UTC).toEpochMilli(),
            day = day.toString(),
        )
    }

    val meals = List(size.meals) { m ->
        Meal(
            id = "probe-meal-$m",
            name = "Meal $m",
            items = List(3 + m % 4) {
                val food = foods[random.nextInt(foods.size)]
                val (amount, kcal, protein) = portion(food)
                MealItem(food.id, food.name, amount, food.unit, kcal, protein, round1(food.carbs!! * amount / 100), round1(food.fat!! * amount / 100))
            },
        )
    }

    val activeStart = LocalDate.of(2026, 12, 20).atTime(18, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
    val active = Workout(
        id = "probe-active",
        routineId = "A",
        name = "Workout A",
        unit = WeightUnit.KG,
        startedAt = activeStart,
        finishedAt = null,
        exercises = PROBE_EXERCISES.take(size.exercisesPerWorkout).map { log(it, 5, filled = false) },
    )

    return base.copy(history = history, active = active, foods = foods, foodLog = foodLog, meals = meals)
}
