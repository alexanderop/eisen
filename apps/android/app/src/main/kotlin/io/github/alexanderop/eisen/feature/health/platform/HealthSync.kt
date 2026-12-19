package io.github.alexanderop.eisen.feature.health.platform

import android.content.Context
import android.util.Log
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.ExerciseSegment
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.MealType
import androidx.health.connect.client.records.NutritionRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.units.Energy
import androidx.health.connect.client.units.Mass
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import io.github.alexanderop.eisen.BuildConfig
import io.github.alexanderop.eisen.feature.food.FoodEntry
import io.github.alexanderop.eisen.feature.food.WeightEntry
import io.github.alexanderop.eisen.feature.timer.TimerSession
import io.github.alexanderop.eisen.feature.workout.ActivitySession
import io.github.alexanderop.eisen.app.elm.activityRecordId
import io.github.alexanderop.eisen.feature.workout.Workout
import io.github.alexanderop.eisen.app.elm.HealthAvailability
import io.github.alexanderop.eisen.app.elm.HealthJob
import io.github.alexanderop.eisen.app.elm.Msg
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancel
import java.time.ZoneId
import java.time.Period
import io.github.alexanderop.eisen.app.elm.STEP_DAYS
import io.github.alexanderop.eisen.app.state.MAX_DAILY_STEPS

/**
 * Health Connect's adapter: carries out the [HealthJob]s that `update` asks for and answers with Msgs.
 * Which workouts to write or remove, and whether sync is on at all, is decided in `update`.
 *
 * Health Connect can disappear, be updated or have its permission taken away at any time. Every call
 * is made off the main thread and any failure just skips the write: losing a sync is better than a crash.
 */
internal class HealthSync(private val app: Context, private val dispatch: (Msg) -> Unit) {
    companion object {
        val WRITE_PERMISSION: String = HealthPermission.getWritePermission(ExerciseSessionRecord::class)

        /** `android.permission.health.WRITE_NUTRITION`: what was eaten, asked for together with the workouts. */
        val FOOD_PERMISSION: String = HealthPermission.getWritePermission(NutritionRecord::class)

        /** `android.permission.health.WRITE_WEIGHT`: the weights of the log, asked for together with the rest. */
        val WEIGHT_PERMISSION: String = HealthPermission.getWritePermission(WeightRecord::class)
        val PERMISSIONS: Set<String> = setOf(WRITE_PERMISSION, FOOD_PERMISSION, WEIGHT_PERMISSION)

        // Import is opt-in. The normal sync switch never asks to read from other apps.
        val READ_STEPS = HealthPermission.getReadPermission(StepsRecord::class)
        val READ_EXERCISE = HealthPermission.getReadPermission(ExerciseSessionRecord::class)
        val READ_HEART = HealthPermission.getReadPermission(HeartRateRecord::class)
        val READ_DISTANCE = HealthPermission.getReadPermission(DistanceRecord::class)
        val IMPORT_PERMISSIONS = setOf(READ_EXERCISE, READ_HEART, READ_DISTANCE)

        private const val TAG = "EisenHealth"
        // Keep binder calls small even for years of history.
        private const val BATCH = 100
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Writes run one after the other in the order they were asked for. Otherwise a delete could
     * overtake the insert of the same workout and leave it in Health Connect.
     */
    private val jobs = Channel<suspend () -> Unit>(Channel.UNLIMITED)

    fun close() {
        jobs.cancel()
        scope.cancel()
    }

    init {
        scope.launch {
            for (job in jobs) {
                // One job that fails in a way [guarded] does not catch must not end the queue: every later
                // sync of the process would wait in it forever.
                try {
                    job()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Throwable) {
                    Log.w(TAG, "a Health Connect job failed", failure)
                }
            }
        }
    }

    /** Whether Health Connect is installed and usable on this phone, as `HealthConnectClient.SDK_*`. */
    private fun status(context: Context): Int = HealthConnectClient.getSdkStatus(context)

    fun run(job: HealthJob) {
        when (job) {
            // Not queued behind a long sync: the switch should answer at once.
            is HealthJob.CheckPermission -> scope.launch {
                val granted = guarded { client()?.permissionController?.getGrantedPermissions() }
                if (granted == null) {
                    // An unavailable provider is not a revocation. Keep pending automatic entries.
                    if (job.purpose == io.github.alexanderop.eisen.app.elm.PermissionCheck.TOGGLE) dispatch(Msg.Health.PermissionRequestFailed)
                    return@launch
                }
                dispatch(Msg.Health.PermissionChecked(job.purpose, WRITE_PERMISSION in granted, FOOD_PERMISSION in granted, WEIGHT_PERMISSION in granted))
            }
            is HealthJob.ReadSteps -> scope.launch { readSteps(job) }
            is HealthJob.ReadWorkouts -> enqueue { importWorkouts(job) }
            is HealthJob.Upsert -> enqueue { guarded { upsert(job.workouts, job.timers, job.food, job.weights, job.activities) } }
            is HealthJob.Delete -> enqueue { guarded { delete(job.ids, job.food, job.weights) } }
            is HealthJob.SyncPast -> enqueue {
                val written = guarded { upsert(job.workouts, job.timers, job.food, job.weights, job.activities) }
                dispatch(Msg.Health.SyncedPast(written?.workouts, written?.foods ?: 0, written?.weights ?: 0))
            }
            // Answered at once: the activity asks before its first frame, so Settings never shows a stale row.
            HealthJob.CheckAvailability -> dispatch(Msg.Health.Availability(availability()))
        }
    }

    /** Health Connect aggregates across sources. Local-day periods follow daylight saving changes. */
    private suspend fun readSteps(job: HealthJob.ReadSteps) {
        val result = try {
            val client = client()
            when {
                client == null -> Msg.Steps.Read(job.id, null)
                READ_STEPS !in client.permissionController.getGrantedPermissions() -> Msg.Steps.Permission(job.id, false)
                else -> {
                    val start = job.until.toLocalDate().minusDays(STEP_DAYS - 1L).atStartOfDay()
                    val rows = client.aggregateGroupByPeriod(AggregateGroupByPeriodRequest(
                        metrics = setOf(StepsRecord.COUNT_TOTAL),
                        timeRangeFilter = TimeRangeFilter.between(start, job.until),
                        timeRangeSlicer = Period.ofDays(1),
                    ))
                    Msg.Steps.Read(job.id, rows.mapNotNull { row ->
                        val total = row.result[StepsRecord.COUNT_TOTAL] ?: return@mapNotNull null
                        if (total !in 0L..MAX_DAILY_STEPS.toLong()) return@mapNotNull null
                        row.startTime.toLocalDate().toString() to total.toInt()
                    }.toMap())
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: SecurityException) {
            Msg.Steps.Permission(job.id, false)
        } catch (_: Exception) {
            Msg.Steps.Read(job.id, null)
        }
        dispatch(result)
    }

    /** Missing read access must never turn off write sync, even when revoked mid-import. */
    private suspend fun importWorkouts(job: HealthJob.ReadWorkouts) {
        val result = try {
            val client = client()
            val grants = client?.permissionController?.getGrantedPermissions().orEmpty()
            when {
                client == null -> Msg.Health.Imported(job.id, null)
                READ_EXERCISE in grants -> Msg.Health.Imported(job.id, client.readWorkouts(app.packageName, job.until, grants))
                job.mayAsk -> Msg.Health.AskToImport(job.id)
                else -> Msg.Health.ImportPermission(job.id, false)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            Msg.Health.Imported(job.id, null)
        }
        dispatch(result)
    }

    private fun availability(): HealthAvailability = when (status(app)) {
        HealthConnectClient.SDK_AVAILABLE -> HealthAvailability.AVAILABLE
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthAvailability.NEEDS_INSTALL
        else -> HealthAvailability.UNAVAILABLE
    }

    private fun enqueue(job: suspend () -> Unit) {
        jobs.trySend(job)
    }

    /** Null when Health Connect cannot be used on this phone right now. */
    private fun client(): HealthConnectClient? =
        if (status(app) == HealthConnectClient.SDK_AVAILABLE) runCatching { HealthConnectClient.getOrCreate(app) }.getOrNull()
        else null

    /**
     * Runs [block], reporting a revoked permission and swallowing every other failure, an [Error] from
     * the Health Connect library too: a sync that cannot run is skipped, and a past sync still answers.
     */
    private suspend fun <T> guarded(block: suspend () -> T): T? = try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: SecurityException) {
        dispatch(Msg.Health.Revoked)
        null
    } catch (failure: Throwable) {
        Log.w(TAG, "Health Connect failed", failure)
        null
    }


    /** How many records one upsert wrote: workouts and timers, food entries, weights. */
    private data class Written(val workouts: Int, val foods: Int, val weights: Int)

    /** What was written, or null when Health Connect is not there. */
    private suspend fun upsert(
        workouts: List<Workout>, timers: List<TimerSession>, food: List<FoodEntry>,
        weights: List<WeightEntry>, activities: List<ActivitySession>,
    ): Written? {
        val client = client() ?: return null
        val granted = client.permissionController.getGrantedPermissions()
        if (WRITE_PERMISSION !in granted) {
            dispatch(Msg.Health.Revoked)
            return Written(0, 0, 0)
        }
        val foods = if (food.isEmpty()) 0 else if (FOOD_PERMISSION !in granted) 0.also { dispatch(Msg.Health.FoodRevoked) } else writeFood(client, food)
        val weighed = if (weights.isEmpty()) 0 else if (WEIGHT_PERMISSION !in granted) 0.also { dispatch(Msg.Health.WeightRevoked) } else writeWeights(client, weights)
        // Newer than anything written before, so an edited workout replaces its old record.
        val version = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val records = workouts.mapNotNull { workout ->
            // A record Health Connect would refuse is skipped, not allowed to fail the whole batch.
            runCatching { sessionFields(workout, zone)?.let { record(workout.id, version, it) } }.getOrNull()
        } + timers.mapNotNull { timer ->
            runCatching { timerSessionFields(timer, zone)?.let { record(timer.id, version, it) } }.getOrNull()
        } + activities.mapNotNull { activity ->
            runCatching { activityFields(activity, zone)?.let { record(activityRecordId(activity.id), version, it) } }.getOrNull()
        }
        for (batch in records.chunked(BATCH)) client.insertRecords(batch)
        return Written(records.size, foods, weighed)
    }

    /** Weights as weight records, one per day, rewritten by their day's id. The number written. */
    private suspend fun writeWeights(client: HealthConnectClient, weights: List<WeightEntry>): Int {
        val version = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val records = weights.mapNotNull { entry ->
            runCatching {
                weightFields(entry, zone)?.let { fields ->
                    // Typed by the lifter: a manual entry, not a scale's measurement.
                    WeightRecord(fields.time, fields.offset, Mass.kilograms(fields.kg), Metadata.manualEntry(clientRecordId = fields.id, clientRecordVersion = version))
                }
            }.getOrNull()
        }
        for (batch in records.chunked(BATCH)) client.insertRecords(batch)
        if (BuildConfig.DEBUG) logWeightsBack(client, records)
        return records.size
    }

    /** Debug builds only, like [logReadBack]: the weights just written as Health Connect holds them. Needs `READ_WEIGHT`, declared only in the debug manifest. */
    private suspend fun logWeightsBack(client: HealthConnectClient, records: List<WeightRecord>) {
        if (records.isEmpty()) return
        try {
            val ids = records.mapNotNull { it.metadata.clientRecordId }.toSet()
            val range = TimeRangeFilter.between(records.minOf { it.time }, records.maxOf { it.time }.plusMillis(1))
            for (record in client.readRecords(ReadRecordsRequest(WeightRecord::class, range)).records.filter { it.metadata.clientRecordId in ids }) {
                Log.i(TAG, "read back ${record.metadata.clientRecordId}: ${record.weight.inKilograms} kg at ${record.time}")
            }
        } catch (_: SecurityException) {
            Log.i(TAG, "read back skipped: READ_WEIGHT not granted")
        }
    }

    /** Food entries as nutrition records, rewritten by their id like workouts. The number written. */
    private suspend fun writeFood(client: HealthConnectClient, food: List<FoodEntry>): Int {
        val version = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val records = food.mapNotNull { entry -> runCatching { nutritionFields(entry, zone)?.let { nutrition(entry.id, version, it) } }.getOrNull() }
        for (batch in records.chunked(BATCH)) client.insertRecords(batch)
        val sent = records.mapTo(mutableSetOf()) { it.metadata.clientRecordId }
        val automatic = food.filter { it.daily != null && it.id in sent }
        if (automatic.isNotEmpty()) dispatch(Msg.Health.NutritionWritten(automatic))
        if (BuildConfig.DEBUG) logReadBack(client, records)
        return records.size
    }

    /**
     * Debug builds only: reads back the nutrition records just written and logs what Health Connect holds, the
     * emulator's witness (Health Connect's own screens leave protein out). Needs `READ_NUTRITION`, which only the debug
     * manifest declares and nothing in the app asks for; without it this logs that and does nothing.
     */
    private suspend fun logReadBack(client: HealthConnectClient, records: List<NutritionRecord>) {
        if (records.isEmpty()) return
        try {
            val ids = records.mapNotNull { it.metadata.clientRecordId }.toSet()
            val range = TimeRangeFilter.between(records.minOf { it.startTime }, records.maxOf { it.endTime })
            for (record in client.readRecords(ReadRecordsRequest(NutritionRecord::class, range)).records.filter { it.metadata.clientRecordId in ids }) {
                Log.i(
                    TAG,
                    "read back ${record.metadata.clientRecordId}: ${record.name}, ${record.energy?.inKilocalories} kcal, " +
                        "protein ${record.protein?.inGrams} g, carbs ${record.totalCarbohydrate?.inGrams} g, fat ${record.totalFat?.inGrams} g, " +
                        "meal type ${record.mealType}, ${record.startTime} to ${record.endTime}",
                )
            }
        } catch (_: SecurityException) {
            Log.i(TAG, "read back skipped: READ_NUTRITION not granted")
        }
    }

    private suspend fun delete(ids: List<String>, food: List<String>, weights: List<String>) {
        val client = client() ?: return
        for (batch in ids.chunked(BATCH)) client.deleteRecords(ExerciseSessionRecord::class, emptyList(), batch)
        for (batch in food.chunked(BATCH)) client.deleteRecords(NutritionRecord::class, emptyList(), batch)
        for (batch in weights.map(::weightRecordId).chunked(BATCH)) client.deleteRecords(WeightRecord::class, emptyList(), batch)
    }

    private fun nutrition(id: String, version: Long, fields: NutritionFields) = NutritionRecord(
        startTime = fields.start,
        startZoneOffset = fields.startOffset,
        endTime = fields.end,
        endZoneOffset = fields.endOffset,
        // Typed or picked by the lifter, nothing measured.
        metadata = Metadata.manualEntry(clientRecordId = id, clientRecordVersion = version),
        energy = Energy.kilocalories(fields.kcal),
        protein = fields.protein?.let(Mass::grams),
        totalCarbohydrate = fields.carbs?.let(Mass::grams),
        totalFat = fields.fat?.let(Mass::grams),
        name = fields.name,
        mealType = MealType.MEAL_TYPE_UNKNOWN,
    )

    private fun record(id: String, version: Long, fields: SessionFields) = ExerciseSessionRecord(
        startTime = fields.start,
        startZoneOffset = fields.startOffset,
        endTime = fields.end,
        endZoneOffset = fields.endOffset,
        // Sets are tapped in by hand, nothing is measured by a sensor.
        metadata = Metadata.manualEntry(clientRecordId = id, clientRecordVersion = version),
        exerciseType = fields.exerciseType,
        title = fields.title,
        notes = fields.notes.ifEmpty { null },
        segments = fields.segments.map { ExerciseSegment(it.start, it.end, it.type, it.repetitions) },
    )

}
