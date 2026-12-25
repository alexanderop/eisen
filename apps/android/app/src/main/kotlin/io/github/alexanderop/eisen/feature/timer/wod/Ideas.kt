package io.github.alexanderop.eisen.feature.timer.wod

import io.github.alexanderop.eisen.core.catalogExercise
import io.github.alexanderop.eisen.feature.timer.TimerConfig
import io.github.alexanderop.eisen.feature.timer.TimerMode
import io.github.alexanderop.eisen.feature.timer.WOD_MODES
import kotlin.math.floor
import kotlin.random.Random

enum class Focus { ANY, BODY, MIX, UPPER }
enum class Effort(val scale: Double) { EASY(.75), NORMAL(1.0), HARD(1.2) }

data class IdeaFilters(
    val gear: Set<Gear> = emptySet(),
    val focus: Focus = Focus.ANY,
    val minutes: Int = 12,
    val mode: TimerMode? = null,
    val effort: Effort = Effort.NORMAL,
    val advanced: Boolean = false,
    val noJump: Boolean = false,
    val standing: Boolean = false,
    val compact: Boolean = false,
    val quiet: Boolean = false,
)

val ideaMinutes = listOf(8, 12, 16, 20, 30)
private val byId = movements.associateBy { it.id }
fun unilateral(id: String) = Trait.UNILATERAL in byId[id]?.traits.orEmpty()

private fun IdeaFilters.allows(m: Movement): Boolean {
    val available = when (m.gear) {
        Gear.NONE -> true
        Gear.DB -> Gear.DB in gear || Gear.DB2 in gear
        Gear.BARBELL -> Gear.BARBELL in gear || Gear.RACK in gear || Gear.BENCH in gear
        Gear.RACK -> Gear.RACK in gear || Gear.BENCH in gear
        else -> m.gear in gear
    }
    if (!available) return false
    if (!advanced && Trait.ADVANCED in m.traits) return false
    if ((noJump || quiet) && Trait.JUMP in m.traits) return false
    if (compact && (Trait.SPACE in m.traits || m.gear in setOf(Gear.BARBELL, Gear.RACK, Gear.BENCH))) return false
    if (standing && Trait.FLOOR in m.traits) return false
    if (quiet && (m.gear in setOf(Gear.OUTDOORS, Gear.ROWER, Gear.BARBELL, Gear.RACK, Gear.BENCH, Gear.TARGET, Gear.BOX) ||
            m.id in setOf("standup", "climber", "kbClean", "kbSnatch", "dbSnatch", "dbClean"))) return false
    return when (focus) {
        Focus.BODY -> m.gear == Gear.NONE
        Focus.MIX -> m.gear == Gear.KB || m.gear == Gear.NONE
        Focus.UPPER -> m.pattern in setOf(Pattern.PUSH, Pattern.PULL) && catalogExercise(m.id)?.group in setOf("Back", "Chest", "Shoulders", "Arms")
        Focus.ANY -> true
    }
}

private fun Movement.fits(mode: TimerMode): Boolean = when (mode) {
    // Rapid transitions leave no time for a rack setup, travel or complex lifts.
    TimerMode.TABATA -> Trait.ADVANCED !in traits && Trait.METERS !in traits &&
        gear !in setOf(Gear.RACK, Gear.BENCH, Gear.BARBELL, Gear.TARGET) && Trait.UNILATERAL !in traits
    TimerMode.EMOM -> gear !in setOf(Gear.RACK, Gear.BENCH) && seconds <= 6.0
    TimerMode.AMRAP, TimerMode.FOR_TIME -> true
    TimerMode.BOXING -> false
}

private fun Movement.item(mode: TimerMode, effort: Effort): WodItem {
    val unit = when {
        Trait.TIMED in traits -> WodUnit.SECONDS
        Trait.METERS in traits -> WodUnit.METERS
        else -> WodUnit.REPS
    }
    val step = when {
        unit == WodUnit.METERS -> 10
        Trait.UNILATERAL in traits -> 2
        else -> 1
    }
    // A minute holds two movements with at most 18 s of work each, leaving time to switch and rest.
    val scaled = amount * effort.scale
    val target = if (mode == TimerMode.EMOM) minOf(scaled, 18.0 / seconds) else scaled
    val count = if (mode == TimerMode.TABATA) 0 else maxOf(1, floor(target / step).toInt()) * step
    return WodItem(id, count, unit, 0.0)
}

private fun IdeaFilters.build(id: String, mode: TimerMode, selection: List<Movement>): Wod {
    val items = selection.map { it.item(mode, effort) }
    val timer = when (mode) {
        TimerMode.TABATA -> TimerConfig(mode, 20, 10, minutes * 2)
        TimerMode.EMOM -> TimerConfig(mode, 60, 0, minutes)
        else -> TimerConfig(mode, minutes * 60, 0, 1)
    }
    val seconds = selection.zip(items).sumOf { (m, item) -> m.seconds * item.amount + 6.0 }
    val rounds = if (mode == TimerMode.FOR_TIME) (minutes * 60 * .85 / seconds).toInt().coerceAtLeast(1) else 1
    val name = catalogExercise(selection.first().id)?.name.orEmpty() + " · " + mode.title
    return wod(Wod(id, name, timer, rounds, emptyList(), items))
}

/** A seeded draw from compatible patterns. Construct valid pairs before sampling extra movements,
 * so even a very small equipment selection cannot fail through unlucky random draws. */
fun workoutIdea(
    filters: IdeaFilters, seed: Int, id: String, previous: List<Wod> = emptyList(),
    kept: String? = null, recent: Set<String> = emptySet(),
): Wod? {
    if (filters.minutes !in ideaMinutes) return null
    val random = Random(seed)
    val pool = movements.filter { filters.allows(it) }
    val modes = WOD_MODES.filter { filters.mode == null || it == filters.mode }
        .shuffled(random).sortedBy { it == previous.lastOrNull()?.timer?.mode }
    val history = previous.takeLast(6).asReversed().map { w -> w.items.map { it.exerciseId }.toSet() }
    for (mode in modes) {
        val choices = pool.filter { it.fits(mode) }
        val partners = choices.filter { kept == null || it.id == kept }.mapNotNull { first ->
            val compatible = choices.filter { other ->
                first.pattern != other.pattern && (filters.focus != Focus.MIX || first.gear != other.gear)
            }
            if (compatible.isEmpty()) null else first to compatible
        }
        if (partners.isEmpty()) continue
        val short = mode == TimerMode.EMOM || mode == TimerMode.TABATA
        var best: List<Movement>? = null
        var bestScore = Double.NEGATIVE_INFINITY
        repeat(48) {
            val (first, partnersForFirst) = partners.random(random)
            val second = partnersForFirst.random(random)
            val third = if (short) null else choices.filter { it.pattern != first.pattern && it.pattern != second.pattern }.randomOrNull(random)
            val selected = listOfNotNull(first, second, third)
            val ids = selected.map { it.id }.toSet()
            if (ids == history.firstOrNull() && previous.lastOrNull()?.timer?.mode == mode) return@repeat
            var score = random.nextDouble() * 2
            if (selected.any { it.gear != Gear.NONE }) score += 1
            score -= ids.count { it in recent } * .6
            score -= (selected.count { Trait.ADVANCED in it.traits } - 1).coerceAtLeast(0)
            // Prefer a simple setup, especially when the clock leaves only a brief transition.
            val stations = selected.map { it.gear }.filterNot { it == Gear.NONE }.distinct().size
            score -= (stations - 1).coerceAtLeast(0) * (if (short) 2.0 else .7)
            for ((index, old) in history.withIndex()) {
                score -= (ids.count { it in old } * 1.5 + if (old == ids) 8 else 0) / (index + 1)
            }
            if (score > bestScore) {
                best = selected
                bestScore = score
            }
        }
        best?.let { return filters.build(id, mode, it) }
    }
    return null
}
