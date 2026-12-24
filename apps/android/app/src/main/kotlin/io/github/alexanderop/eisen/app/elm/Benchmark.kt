package io.github.alexanderop.eisen.app.elm

import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.core.*
import io.github.alexanderop.eisen.feature.timer.*
import io.github.alexanderop.eisen.feature.timer.wod.*
import io.github.alexanderop.eisen.feature.workout.*
import kotlin.math.roundToInt

/** Fixed, repeated bodyweight circuits. Timed rests, changing reps and loads keep their specialised runners. */
data class BenchmarkPlan(val id: String, val name: String, val rounds: Int, val moves: List<Pair<Exercise, Int>>) {
    val steps = moves.size * rounds
    fun exercise(index: Int) = moves[index % moves.size].first
    fun line(index: Int) = "${moves[index % moves.size].second} × ${exercise(index).name}"
    fun round(index: Int) = index / moves.size + 1
}

private val benchmarks = WOD_LIBRARY.filter { wod ->
    wod.timer.mode == TimerMode.FOR_TIME && wod.rounds > 1 && wod.scheme.isEmpty() &&
        wod.items.size > 1 && wod.items.all { it.unit == WodUnit.REPS && it.amount > 0 && it.load == 0.0 &&
            catalogExercise(it.exerciseId)?.equipment == Equipment.BODYWEIGHT }
}.associate { wod ->
    val moves = wod.items.mapNotNull { item -> catalogExercise(item.exerciseId)?.let { it to item.amount } }
    wod.id to BenchmarkPlan(wod.id, wod.name, wod.rounds, moves)
}

fun benchmark(wod: Wod): BenchmarkPlan? = benchmarks[wod.id]?.takeIf {
    WOD_LIBRARY.any { source -> source.id == wod.id && sameWork(source, wod) }
}

// Old session plans have no WOD id. Require the exact ordered prescription, never match on title alone.
fun benchmark(block: ActivityBlock): BenchmarkPlan? {
    val guide = block.guide ?: return null
    if (guide.format != "For Time" || guide.scheme.isNotEmpty()) return null
    return benchmarks.values.firstOrNull { plan ->
        plan.name == block.sport && plan.rounds == guide.rounds && plan.moves.size == guide.lines.size &&
            guide.lines.indices.all { guide.lines[it] == plan.line(it) }
    }
}

fun liveBenchmark(live: LiveTraining): BenchmarkPlan? = benchmark(live.current)?.takeIf {
    // An in-flight session from before exercise timestamps keeps its round controls.
    live.completedRounds == live.exerciseSplits.size / it.moves.size
}

/** Read-only projection. A session step never writes another workout to the timer history. */
fun benchmarkHistory(app: AppState): List<TimerSession> = buildList {
    addAll(app.timerSessions)
    for (visit in app.activitySessions) visit.routine.blocks.forEachIndexed { index, block ->
        val plan = benchmark(block) ?: return@forEachIndexed
        val guide = block.guide ?: return@forEachIndexed
        val seconds = block.durationSeconds
        if (block.metrics.rounds != plan.rounds || (guide.work > 0 && seconds >= guide.work)) return@forEachIndexed
        add(TimerSession(
            id = "step:${visit.id}:$index", name = plan.name,
            config = TimerConfig(TimerMode.FOR_TIME, guide.work, 0, 1),
            startedAt = visit.startedAt ?: visit.loggedAt, finishedAt = visit.finishedAt ?: visit.loggedAt,
            seconds = seconds, rounds = plan.rounds, completed = true, wodId = plan.id,
            splits = block.exerciseSplits.takeIf { it.size == plan.steps },
        ))
    }
}

data class PaceRun(val seconds: Int, val splits: List<Double>)

fun BenchmarkPlan.reference(history: List<TimerSession>, target: PaceTarget): PaceRun? {
    if (target == PaceTarget.OFF) return null
    val runs = history.filter { it.wodId == id && it.config.mode == TimerMode.FOR_TIME &&
        it.rounds == rounds && timerOutcome(it) == TimerOutcome.COMPLETED }
    val run = if (target == PaceTarget.BEST) runs.minByOrNull { it.seconds } else runs.maxByOrNull { it.startedAt }
    run ?: return null
    val splits = run.splits.orEmpty().takeIf { it.size == steps && it.first() >= 0 &&
        it.zipWithNext().all { (a, b) -> b >= a } && kotlin.math.abs(it.last() - run.seconds) <= 1 }
    return PaceRun(run.seconds, splits.orEmpty())
}

fun splitDuration(splits: List<Double>, index: Int): Double =
    splits[index] - (splits.getOrNull(index - 1) ?: 0.0)

fun splitDifference(today: List<Double>, reference: List<Double>, index: Int): Int =
    (splitDuration(today, index) - splitDuration(reference, index)).roundToInt()

fun canUndoBenchmark(live: LiveTraining): Boolean {
    val plan = liveBenchmark(live) ?: return false
    val last = live.done.lastOrNull() ?: return false
    return live.reviewing && live.exerciseSplits.size == plan.steps && last.exerciseSplits == live.exerciseSplits &&
        benchmark(last) == plan
}
