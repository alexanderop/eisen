package io.github.alexanderop.eisen.feature.health.platform

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import io.github.alexanderop.eisen.app.elm.WEEK_MILLIS
import io.github.alexanderop.eisen.app.elm.endMillis
import io.github.alexanderop.eisen.app.elm.startMillis
import io.github.alexanderop.eisen.feature.workout.ActivityBlock
import io.github.alexanderop.eisen.feature.workout.ActivityRoutine
import io.github.alexanderop.eisen.feature.workout.ActivitySession
import io.github.alexanderop.eisen.feature.workout.MAX_ACTIVITY_NAME
import io.github.alexanderop.eisen.feature.workout.SportField
import io.github.alexanderop.eisen.feature.workout.SportMetrics
import io.github.alexanderop.eisen.feature.workout.activityDuration
import io.github.alexanderop.eisen.feature.workout.durationSeconds
import io.github.alexanderop.eisen.feature.workout.valid
import kotlinx.coroutines.CancellationException
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

private val sportTypes = mapOf(
    "Boxing" to ExerciseSessionRecord.EXERCISE_TYPE_BOXING,
    "Cross trainer" to ExerciseSessionRecord.EXERCISE_TYPE_ELLIPTICAL,
    "Running" to ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
    "Walking" to ExerciseSessionRecord.EXERCISE_TYPE_WALKING,
    "Hiking" to ExerciseSessionRecord.EXERCISE_TYPE_HIKING,
    "Bike" to ExerciseSessionRecord.EXERCISE_TYPE_BIKING,
    "Indoor cycling" to ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY,
    "Rowing" to ExerciseSessionRecord.EXERCISE_TYPE_ROWING,
    "Strength" to ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
    "Yoga" to ExerciseSessionRecord.EXERCISE_TYPE_YOGA,
    "Pilates" to ExerciseSessionRecord.EXERCISE_TYPE_PILATES,
    "Climbing" to ExerciseSessionRecord.EXERCISE_TYPE_ROCK_CLIMBING,
    "Tennis" to ExerciseSessionRecord.EXERCISE_TYPE_TENNIS,
    "Badminton" to ExerciseSessionRecord.EXERCISE_TYPE_BADMINTON,
    "Intervals" to ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING,
)

/** One visit, one record. Keep the sequence in notes even for sports without Health Connect segments. */
internal fun activityFields(session: ActivitySession, zone: ZoneId): SessionFields? {
    if (session.origin != null || !session.routine.valid() || session.startMillis >= session.endMillis) return null
    val start = Instant.ofEpochMilli(session.startMillis)
    val end = Instant.ofEpochMilli(session.endMillis)
    val sport = session.routine.blocks.singleOrNull()?.sport
    val type = sportTypes.entries.firstOrNull { it.key.equals(sport, ignoreCase = true) }?.value
    return SessionFields(
        start, zone.rules.getOffset(start), end, zone.rules.getOffset(end),
        title = session.routine.name,
        notes = session.routine.blocks.joinToString("\n") { "${it.sport} · ${activityDuration(it.durationSeconds)}" },
        segments = emptyList(),
        exerciseType = type ?: ExerciseSessionRecord.EXERCISE_TYPE_OTHER_WORKOUT,
    )
}

private val typeLabels = sportTypes.entries.associate { it.value to it.key } + mapOf(
    ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL to "Running",
    ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER to "Swimming",
    ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL to "Swimming",
    ExerciseSessionRecord.EXERCISE_TYPE_ROWING_MACHINE to "Rowing",
    ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING to "Strength",
)

/** A stable external record key handles repeated reads even when the source has corrected the time. */
internal fun importedSession(
    ownPackage: String, source: String, recordId: String, title: String?, type: Int,
    start: Long, end: Long, metrics: SportMetrics,
): ActivitySession? {
    if (source.isBlank() || source == ownPackage || recordId.isBlank() || end <= start) return null
    val seconds = (end - start) / 1000
    if (seconds !in 1L..86400L) return null
    val label = title?.filterNot { it.isISOControl() }?.take(MAX_ACTIVITY_NAME)?.trim()?.takeIf { it.isNotBlank() }
    val sport = typeLabels[type] ?: label ?: "Other workout"
    val block = ActivityBlock(sport, (seconds.toInt() + 59) / 60, metrics = metrics, seconds = seconds.toInt())
    return ActivitySession("hc:$source:$recordId", start, ActivityRoutine(label ?: sport, listOf(block)), source, start, end)
}

internal suspend fun HealthConnectClient.readWorkouts(
    ownPackage: String, until: Long, grants: Set<String>,
): List<ActivitySession> {
    val since = until - WEEK_MILLIS
    val range = TimeRangeFilter.between(Instant.ofEpochMilli(since), Instant.ofEpochMilli(until))
    val workouts = mutableListOf<ActivitySession>()
    var token: String? = null
    do {
        val page = readRecords(ReadRecordsRequest(ExerciseSessionRecord::class, range, pageToken = token))
        for (record in page.records) {
            val source = record.metadata.dataOrigin.packageName
            val start = record.startTime.toEpochMilli()
            val end = record.endTime.toEpochMilli()
            if (source == ownPackage || start < since || end > until) continue
            val metrics = workoutMetrics(record, grants)
            val session = importedSession(ownPackage, source, record.metadata.id, record.title, record.exerciseType, start, end, metrics)
            if (session != null) workouts.add(session)
        }
        token = page.pageToken
    } while (!token.isNullOrEmpty())
    return workouts
}

/** Read aggregates only from the recording app and only inside the workout. No raw samples are retained. */
private suspend fun HealthConnectClient.workoutMetrics(record: ExerciseSessionRecord, grants: Set<String>): SportMetrics {
    val heart = HealthSync.READ_HEART in grants
    val distance = HealthSync.READ_DISTANCE in grants
    if (!heart && !distance) return SportMetrics()
    return try {
        val data = aggregate(
            AggregateRequest(
                metrics = buildSet {
                    if (heart) add(HeartRateRecord.BPM_AVG)
                    if (distance) add(DistanceRecord.DISTANCE_TOTAL)
                },
                timeRangeFilter = TimeRangeFilter.between(record.startTime, record.endTime),
                dataOriginFilter = setOf(record.metadata.dataOrigin),
            ),
        )
        SportMetrics(
            heartRate = data[HeartRateRecord.BPM_AVG]?.toInt()?.takeIf { it in SportField.HEART_RATE.range },
            distanceMeters = data[DistanceRecord.DISTANCE_TOTAL]?.inMeters?.roundToInt()?.takeIf { it in SportField.DISTANCE.range },
        )
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        // Optional data may be unavailable even while exercise access is granted.
        SportMetrics()
    }
}
