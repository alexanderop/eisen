package io.github.alexanderop.eisen.feature.timer.wod

import io.github.alexanderop.eisen.core.catalogExercise
import io.github.alexanderop.eisen.feature.timer.TimerConfig
import io.github.alexanderop.eisen.feature.timer.TimerMode
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * How a workout is put together. A shape is more than its timer: a countdown and a chipper both run against the
 * clock and feel nothing alike. [weight] is how often it comes up, [from] the shortest time it is offered for unasked.
 */
enum class IdeaShape(val mode: TimerMode, val title: String, val weight: Double, val from: Int = 0) {
    /** Two or three movements, the reps change every round: 21-15-9. */
    COUNTDOWN(TimerMode.FOR_TIME, "Countdown", 1.2),
    /** One trip through a long list. */
    CHIPPER(TimerMode.FOR_TIME, "Chipper", 1.2, from = 12),
    ROUNDS(TimerMode.FOR_TIME, "Rounds", 1.0),
    AMRAP(TimerMode.AMRAP, "AMRAP", 1.1),
    /** Another movement every minute. */
    STATIONS(TimerMode.EMOM, "EMOM", 1.1),
    TABATA(TimerMode.TABATA, "Tabata", 0.8),
}

enum class Effort(val scale: Double) { EASY(.75), NORMAL(1.0), HARD(1.2) }

data class IdeaFilters(
    val gear: Set<Gear> = emptySet(),
    /** Empty: the whole body. */
    val targets: Set<BodyPart> = emptySet(),
    /** One movement that raises the pulse between the chosen muscles. */
    val cardio: Boolean = false,
    val minutes: Int = 12,
    val shape: IdeaShape? = null,
    val effort: Effort = Effort.NORMAL,
    val advanced: Boolean = false,
    val noJump: Boolean = false,
    val standing: Boolean = false,
    val compact: Boolean = false,
    val quiet: Boolean = false,
)

/** A generated workout. [estimate]: minutes a For Time is likely to take, null when the clock decides. */
data class Idea(val shape: IdeaShape, val workout: Wod, val estimate: Int? = null)

val ideaMinutes = listOf(8, 12, 16, 20, 30)
private val byId = movements.associateBy { it.id }
fun unilateral(id: String) = Trait.UNILATERAL in byId[id]?.traits.orEmpty()

private val RACKS = setOf(Gear.BARBELL, Gear.RACK, Gear.BENCH)
private val NO_WEIGHT = setOf(Gear.NONE, Gear.BAR, Gear.WALL, Gear.BOX)
private val LOUD = setOf("standup", "climber", "kbClean", "kbSnatch", "dbSnatch", "dbClean")
/** Fine as filler, dull as a highlight. */
private val PLAIN = setOf("standingMarch", "buttKicks", "squatPulse", "wallPushUp", "jumpingJack", "wallSit", "bridgeMarch",
    "pogoJumps", "toeTouchCrunch", "donkeyKick")
/** With fewer direct movements than this, ones that only help are let in, and the page says so. */
const val FEW_DIRECT = 4
private const val CHANGEOVER = 6.0
/** Reps slow down as someone tires. */
private const val FATIGUE = 1.2

private val Movement.cardio get() = pattern == Pattern.CARDIO && bodyPartsOf(id).isEmpty()
private val Movement.main get() = bodyPartsOf(id).firstOrNull()
private val Movement.kind get() = if (cardio) 0 else if (gear in NO_WEIGHT) 1 else 2
private val Movement.unit get() = when {
    Trait.TIMED in traits -> WodUnit.SECONDS
    Trait.METERS in traits -> WodUnit.METERS
    else -> WodUnit.REPS
}

/** Upper body, lower body, core or cardio. */
private fun Movement.region(): Int = when (main) {
    null -> 0
    BodyPart.ABS -> 1
    BodyPart.LEGS, BodyPart.GLUTES -> 2
    BodyPart.CHEST, BodyPart.BACK, BodyPart.SHOULDERS, BodyPart.ARMS -> 3
}

private fun IdeaFilters.allows(m: Movement): Boolean {
    val available = when (m.gear) {
        Gear.NONE -> true
        Gear.DB -> Gear.DB in gear || Gear.DB2 in gear
        Gear.BARBELL -> gear.any { it in RACKS }
        Gear.RACK -> Gear.RACK in gear || Gear.BENCH in gear
        else -> m.gear in gear
    }
    return available &&
        (advanced || Trait.ADVANCED !in m.traits) &&
        (!noJump && !quiet || Trait.JUMP !in m.traits) &&
        (!compact || Trait.SPACE !in m.traits && m.gear !in RACKS) &&
        (!standing || Trait.FLOOR !in m.traits) &&
        (!quiet || m.gear !in RACKS + setOf(Gear.OUTDOORS, Gear.ROWER, Gear.TARGET, Gear.BOX) && m.id !in LOUD)
}

/** How many movements these filters have that train a chosen muscle first of all. Null for the whole body. */
fun directMoves(filters: IdeaFilters): Int? =
    if (filters.targets.isEmpty()) null else movements.count { filters.allows(it) && it.main in filters.targets }

private fun IdeaFilters.pool(): List<Movement> {
    val allowed = movements.filter { allows(it) }
    if (targets.isEmpty()) return allowed
    val direct = allowed.filter { it.main in targets }
    val helping = if (direct.size >= FEW_DIRECT) emptyList() else allowed.filter { m -> m !in direct && bodyPartsOf(m.id).any { it in targets } }
    return direct + helping + if (cardio) allowed.filter { it.cardio } else emptyList()
}

private fun Movement.fits(shape: IdeaShape): Boolean = when (shape) {
    // Rapid transitions leave no time for a rack setup, travel, changing sides or complex lifts.
    IdeaShape.TABATA -> Trait.ADVANCED !in traits && Trait.METERS !in traits && Trait.UNILATERAL !in traits &&
        gear !in RACKS && gear != Gear.TARGET
    IdeaShape.STATIONS -> gear != Gear.RACK && gear != Gear.BENCH
    // The scheme counts reps, so everything in it has to.
    IdeaShape.COUNTDOWN -> unit == WodUnit.REPS && seconds <= 5.0
    IdeaShape.CHIPPER, IdeaShape.ROUNDS, IdeaShape.AMRAP -> true
}

/** How many movements a shape takes. Even turns where the clock hands them out. */
private fun IdeaShape.sizes(minutes: Int): List<Int> = when (this) {
    IdeaShape.COUNTDOWN -> listOf(2, 3)
    IdeaShape.CHIPPER -> when {
        minutes <= 12 -> listOf(5, 6)
        minutes <= 20 -> listOf(6, 7, 8)
        else -> listOf(7, 8, 9)
    }
    IdeaShape.ROUNDS -> listOf(3, 4, 5)
    IdeaShape.AMRAP -> if (minutes < 12) listOf(3) else listOf(3, 4, 5)
    IdeaShape.STATIONS -> listOf(3, 4, 5).filter { minutes % it == 0 }
    IdeaShape.TABATA -> listOf(4, 6, 8).filter { minutes * 2 % it == 0 }
}

/** An amount someone would write on a board, even for movements that change sides. */
private fun Movement.nice(value: Double): Int {
    val sides = Trait.UNILATERAL in traits
    // Sixty is plenty of anything that takes a second or longer.
    val capped = if (unit == WodUnit.REPS && seconds >= 1) minOf(value, 60.0) else value
    val step = when {
        unit == WodUnit.METERS -> 50
        sides -> if (capped >= 20) 10 else 2
        unit == WodUnit.SECONDS || capped >= 20 -> 5
        else -> 1
    }
    return maxOf(1, (capped / step).roundToInt()) * step
}

private fun List<Double>.weighted(random: Random): List<Int> =
    indices.sortedByDescending { this[it] / -ln(1 - random.nextDouble() * .999999) }

/** Fill [size] places one by one: each goes to the movement that contrasts most with the ones before it. */
private fun IdeaFilters.cast(pool: List<Movement>, size: Int, shape: IdeaShape, history: List<Set<String>>, recent: Set<String>, random: Random): List<Movement> {
    val cast = mutableListOf<Movement>()
    val stations = if (shape == IdeaShape.CHIPPER) 3 else 2
    while (cast.size < size) {
        val used = cast.map { it.gear }.filterNot { it == Gear.NONE }.toSet()
        val last = cast.lastOrNull()
        val next = pool.filter { m ->
            m !in cast && (m.gear == Gear.NONE || m.gear in used || used.size < stations) &&
                !(m.cardio && cast.any { it.cardio } && (targets.isNotEmpty() || size < 6))
        }.maxByOrNull { m ->
            var score = random.nextDouble() * 3.2
            if (m.id in PLAIN) score -= 1.6
            if (m.kind == 2) score += .9
            if (gear.isNotEmpty() && used.isEmpty() && m.gear != Gear.NONE) score += 1.2
            score -= cast.count { angleOf(it) == angleOf(m) } * 3
            if (last != null) {
                if (last.main == m.main && targets.size != 1) score -= 2
                if (last.kind != m.kind) score += .8
                // Two in a row on the bar end with the grip, not with the muscle.
                if (last.gear == Gear.BAR && m.gear == Gear.BAR) score -= 2
            }
            if (targets.isEmpty()) {
                if (cast.none { it.region() == m.region() }) score += 1.5
            } else {
                if (m.main !in targets && !m.cardio) score -= 2
                if (cast.none { it.main == m.main }) score += 2.5
            }
            if (m.id in recent) score -= .6
            for ((ago, ids) in history.withIndex()) if (m.id in ids) score -= 2.2 / (ago + 1)
            score
        } ?: break
        cast += next
    }
    return cast
}

/** Rep schemes, worked through for time. The odd ones are out for movements that change sides. */
private val COUNTDOWNS = listOf(
    listOf(21, 15, 9), listOf(27, 21, 15, 9), listOf(30, 20, 10), listOf(40, 30, 20, 10), listOf(50, 40, 30, 20, 10),
    listOf(20, 16, 12, 8, 4), (10 downTo 1).toList(), (1..10).toList(), listOf(2, 4, 6, 8, 10, 12), listOf(12, 10, 8, 6, 4, 2),
    listOf(15, 12, 9, 6, 3), listOf(24, 18, 12, 6),
)

private class Reps(val items: List<WodItem>, val rounds: Int = 1, val scheme: List<Int> = emptyList(), val seconds: Double? = null)

private fun Movement.item(amount: Int) = WodItem(id, amount, unit, 0.0)

/** The reps that fill the clock. Null when the movements cannot. */
private fun IdeaFilters.solve(shape: IdeaShape, cast: List<Movement>, random: Random): Reps? {
    val pace = effort.scale
    val limit = minutes * 60.0
    val budget = limit * .85
    return when (shape) {
        IdeaShape.COUNTDOWN -> {
            val perRep = cast.sumOf { it.seconds } * FATIGUE
            fun cost(scheme: List<Int>) = scheme.sum() * perRep + scheme.size * cast.size * CHANGEOVER
            val scheme = COUNTDOWNS.filter { scheme ->
                (cast.none { Trait.UNILATERAL in it.traits } || scheme.all { it % 2 == 0 }) &&
                    cast.all { scheme.sum() <= it.amount * 13 && scheme.max() <= it.amount * 4.2 } &&
                    // Asked for by name it may end early, and the estimate says so.
                    cost(scheme) in (if (this.shape == null) limit * .55 else 0.0)..limit * .97
            }.minByOrNull { abs(cost(it) - budget * pace) + random.nextDouble() * 90 } ?: return null
            Reps(cast.map { it.item(it.amount) }, scheme.size, scheme, cost(scheme))
        }
        IdeaShape.CHIPPER -> {
            fun items(share: Double) = cast.map { m ->
                val most = m.amount * when {
                    m.unit == WodUnit.SECONDS -> 3.0
                    m.unit == WodUnit.METERS -> 8.0
                    m.kind == 2 || m.pattern == Pattern.PUSH || Trait.ADVANCED in m.traits -> 3.5
                    else -> 5.0
                }
                m.item(m.nice(minOf(share / (m.seconds * FATIGUE), most)))
            }
            // Rounding up and a hard effort can both run over the cap, so take less until it fits.
            val fitting = generateSequence(budget / cast.size * pace) { it * .9 }.take(12)
                .map(::items).firstOrNull { work(cast, it) <= limit * .97 } ?: return null
            Reps(fitting, seconds = work(cast, fitting))
        }
        IdeaShape.ROUNDS -> {
            val wanted = random.nextInt(3, 6)
            val share = budget / wanted / cast.size * pace
            val items = cast.map { m ->
                m.item(m.nice(minOf(share / (m.seconds * FATIGUE), m.amount * if (m.unit == WodUnit.REPS) 2.2 else 4.0)))
            }
            val round = work(cast, items)
            // Small rounds are repeated until the time is used, large ones stop before the cap.
            val rounds = maxOf(if (round * wanted < limit * .5) (limit * .8 / round).toInt().coerceAtMost(8) else wanted, 2)
                .coerceAtMost((limit * .95 / round).toInt())
            if (rounds < 2) null else Reps(items, rounds, seconds = rounds * round)
        }
        IdeaShape.AMRAP -> {
            val simple = cast.size == 3 && cast.all { it.unit == WodUnit.REPS && Trait.UNILATERAL !in it.traits }
            if (simple && effort == Effort.NORMAL && random.nextDouble() < .6)
                Reps(cast.sortedBy { it.amount }.zip(listOf(5, 10, 15)) { m, reps -> m.item(reps) })
            else Reps(cast.map { it.item(it.nice(it.amount * pace)) })
        }
        // At most 40 of the 60 seconds, so there is time to rest and change.
        IdeaShape.STATIONS -> Reps(cast.map { m ->
            var amount = m.nice(minOf(36 * pace, 40.0) / m.seconds.coerceAtLeast(.3)).coerceAtMost(m.nice(m.amount * 2.5))
            val step = if (Trait.UNILATERAL in m.traits) 2 else 1
            while (amount * m.seconds > 40 && amount > step) amount -= step
            m.item(amount)
        })
        IdeaShape.TABATA -> Reps(cast.map { it.item(0) })
    }
}

private fun work(cast: List<Movement>, items: List<WodItem>): Double =
    cast.zip(items).sumOf { (m, item) -> item.amount * m.seconds * FATIGUE + CHANGEOVER }

private fun IdeaFilters.build(id: String, shape: IdeaShape, cast: List<Movement>, reps: Reps): Idea {
    val timer = when (shape.mode) {
        TimerMode.TABATA -> TimerConfig(TimerMode.TABATA, 20, 10, minutes * 2)
        TimerMode.EMOM -> TimerConfig(TimerMode.EMOM, 60, 0, minutes)
        else -> TimerConfig(shape.mode, minutes * 60, 0, 1)
    }
    val name = "${catalogExercise(cast.first().id)?.name.orEmpty()} · ${shape.title}"
    val workout = wod(Wod(id, name, timer, reps.rounds, reps.scheme, reps.items, stations = shape == IdeaShape.STATIONS))
    return Idea(shape, workout, reps.seconds?.let { (it / 60).roundToInt().coerceAtLeast(1) })
}

/**
 * A seeded draw: pick a shape that has not come up lately, cast movements that contrast, then solve the reps for the
 * clock. A shape the filters cannot fill gives way to the next one, so a small selection still gets an idea.
 */
fun workoutIdea(filters: IdeaFilters, seed: Int, id: String, previous: List<Idea> = emptyList(), recent: Set<String> = emptySet()): Idea? {
    if (filters.minutes !in ideaMinutes) return null
    val random = Random(seed)
    val pool = filters.pool()
    val lately = previous.takeLast(6).asReversed()
    val history = lately.map { idea -> idea.workout.items.map { it.exerciseId }.toSet() }
    val shapes = IdeaShape.entries.filter { if (filters.shape != null) it == filters.shape else filters.minutes >= it.from }
    val order = shapes.map { shape ->
        shape.weight * when (lately.indexOfFirst { it.shape == shape }) {
            -1 -> 1.6
            0 -> .02
            1 -> .3
            2 -> .7
            else -> 1.0
        }
    }.weighted(random)
    for (shape in order.map { shapes[it] }) {
        val choices = pool.filter { it.fits(shape) }
        val sizes = shape.sizes(filters.minutes)
        // Asked for by name, a shape makes do with what there is.
        val least = if (filters.shape != null || shape != IdeaShape.CHIPPER && shape != IdeaShape.TABATA) 2 else 4
        if (choices.size < least) continue
        repeat(8) {
            val size = minOf(sizes.random(random), choices.size)
            val cast = filters.cast(choices, size, shape, history, recent, random)
            // Asking for more than the few combinations there are must not come back with the same one.
            val again = cast.map { it.id }.toSet() == history.firstOrNull() && shape == lately.firstOrNull()?.shape
            if (cast.size < 2 || again && it < 7) return@repeat
            val reps = filters.solve(shape, cast, random) ?: return@repeat
            return filters.build(id, shape, cast, reps)
        }
    }
    return null
}

/** What could stand in for the movement at [index]: it trains the same muscle and works with the shape and the equipment. */
fun swapChoices(filters: IdeaFilters, idea: Idea, index: Int): List<String> {
    val old = byId[idea.workout.items.getOrNull(index)?.exerciseId] ?: return emptyList()
    val used = idea.workout.items.map { it.exerciseId }
    return movements.filter { m ->
        filters.allows(m) && m.fits(idea.shape) && m.id !in used && m.main == old.main && m.cardio == old.cardio &&
            (Trait.UNILATERAL !in m.traits || idea.workout.scheme.all { it % 2 == 0 })
    }.map { it.id }
}

/** [idea] with another movement at [index] that takes about as long. [seen] ones only come back when nothing else is left. */
fun swapMovement(filters: IdeaFilters, idea: Idea, index: Int, seed: Int, id: String, seen: Set<String> = emptySet()): Idea? {
    val choices = swapChoices(filters, idea, index)
    val next = byId[choices.filterNot { it in seen }.ifEmpty { choices }.randomOrNull(Random(seed))] ?: return null
    val item = idea.workout.items[index]
    val seconds = item.amount * (byId[item.exerciseId]?.seconds ?: return null)
    var amount = when {
        idea.shape == IdeaShape.TABATA -> 0
        idea.shape == IdeaShape.COUNTDOWN -> next.amount
        else -> next.nice(minOf(seconds / next.seconds, next.amount * 5.0))
    }
    val step = if (Trait.UNILATERAL in next.traits) 2 else 1
    if (idea.shape == IdeaShape.STATIONS) while (amount * next.seconds > 40 && amount > step) amount -= step
    val items = idea.workout.items.mapIndexed { at, old -> if (at == index) next.item(amount) else old }
    val name = "${catalogExercise(items.first().exerciseId)?.name.orEmpty()} · ${idea.shape.title}"
    return idea.copy(workout = wod(idea.workout.copy(id = id, name = name, items = items)))
}

/** What the workout trains, the most work first. Null stands for cardio. */
fun trains(workout: Wod): List<BodyPart?> {
    val work = linkedMapOf<BodyPart?, Double>()
    for (item in workout.items) {
        val m = byId[item.exerciseId] ?: continue
        val seconds = when {
            workout.scheme.isNotEmpty() -> workout.scheme.sum() * m.seconds
            item.amount == 0 -> 20.0
            else -> item.amount * m.seconds
        }
        val targets: List<BodyPart?> = bodyPartsOf(m.id).ifEmpty { listOf(null) }
        for ((at, target) in targets.withIndex()) work[target] = (work[target] ?: 0.0) + if (at == 0) seconds else seconds / 2
    }
    return work.entries.sortedByDescending { it.value }.map { it.key }
}
