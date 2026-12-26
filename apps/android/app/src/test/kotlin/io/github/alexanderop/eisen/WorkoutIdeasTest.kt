package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.decodeState
import io.github.alexanderop.eisen.app.state.encodeState
import io.github.alexanderop.eisen.core.MOTIONS
import io.github.alexanderop.eisen.core.catalogExercise
import io.github.alexanderop.eisen.feature.timer.TimerMode
import io.github.alexanderop.eisen.feature.timer.TimerSession
import io.github.alexanderop.eisen.feature.timer.timerView
import io.github.alexanderop.eisen.feature.timer.TimerConfig
import io.github.alexanderop.eisen.feature.timer.wod.*
import org.junit.Assert.*
import org.junit.Test

class WorkoutIdeasTest {
    private val byId = movements.associateBy { it.id }
    private val mix = IdeaFilters(setOf(Gear.KB, Gear.BAR, Gear.DB2), setOf(BodyPart.ABS, BodyPart.LEGS))

    @Test fun everyMovementIsAnimatedAndUsesTheCatalogUnit() {
        assertEquals(movements.size, byId.size)
        assertEquals(MOTIONS.keys, byId.keys)
        for (m in movements) {
            assertEquals(m.id, Trait.TIMED in m.traits, requireNotNull(catalogExercise(m.id)).timed)
            assertTrue(m.id, m.amount > 0 && m.seconds > 0)
        }
    }

    private val everything = Gear.entries.toSet() - Gear.NONE
    private fun parts(id: String) = trains(Wod("x", "", TimerConfig(TimerMode.TABATA, 20, 10, 8), 1, emptyList(), listOf(WodItem(id, 0, WodUnit.REPS, 0.0)))).filterNotNull()

    @Test fun everyShapeFillsTheClockAndStaysInsideIt() {
        for (shape in IdeaShape.entries) for (minutes in ideaMinutes) for (effort in Effort.entries) repeat(12) { seed ->
            val filters = IdeaFilters(setOf(Gear.KB, Gear.BAR, Gear.DB2), minutes = minutes, shape = shape, effort = effort)
            val idea = requireNotNull(workoutIdea(filters, seed, "w")) { "$shape $minutes $effort $seed" }
            val w = idea.workout
            val at = "$shape $minutes $effort $seed ${w.items}"
            assertEquals(w, wod(w))
            assertEquals(shape.mode, w.timer.mode)
            assertEquals(at, w.items.size, w.items.distinctBy { it.exerciseId }.size)
            val seconds = w.items.map { it.amount * byId.getValue(it.exerciseId).seconds }
            for (item in w.items) if (unilateral(item.exerciseId) && w.scheme.isEmpty()) assertEquals(at, 0, item.amount % 2)
            when (shape) {
                IdeaShape.TABATA -> {
                    assertEquals(minutes * 60, (w.timer.work + w.timer.rest) * w.timer.rounds)
                    assertTrue(at, w.items.all { it.amount == 0 } && w.items.size >= 4)
                }
                IdeaShape.STATIONS -> {
                    assertTrue(at, w.stations && seconds.all { it <= 40.0 })
                    assertEquals(minutes, w.timer.rounds)
                    assertEquals("$at: everything gets the same turns", 0, minutes % w.items.size)
                }
                IdeaShape.AMRAP -> assertEquals(minutes * 60, w.timer.work)
                IdeaShape.COUNTDOWN -> {
                    assertTrue(at, w.scheme.size >= 3 && w.items.all { it.unit == WodUnit.REPS })
                    assertTrue(at, w.items.sumOf { byId.getValue(it.exerciseId).seconds } * w.scheme.sum() < minutes * 60)
                }
                IdeaShape.CHIPPER, IdeaShape.ROUNDS -> assertTrue(at, seconds.sum() * w.rounds < minutes * 60)
            }
            if (shape == IdeaShape.CHIPPER) assertTrue(at, w.items.size >= 5 && w.rounds == 1)
            idea.estimate?.let { assertTrue("$at: $it min", it in 1..minutes) }
        }
    }

    /** The complaint this was built for: always two or three exercises, and the same again. */
    @Test fun ideasInARowDiffer() {
        val seen = mutableListOf<Idea>()
        repeat(300) { seed -> seen += requireNotNull(workoutIdea(IdeaFilters(setOf(Gear.KB)), seed, "w", seen.takeLast(6))) }
        assertEquals(IdeaShape.entries.toSet(), seen.map { it.shape }.toSet())
        assertTrue(seen.count { it.workout.items.size >= 4 } > seen.size / 2)
        for ((before, after) in seen.zipWithNext())
            assertNotEquals(before.workout.items.map { it.exerciseId }.toSet(), after.workout.items.map { it.exerciseId }.toSet())
        val same = seen.zipWithNext().count { (a, b) -> a.shape == b.shape }
        assertTrue("$same of 299 repeat the format", same < 30)
    }

    @Test fun chosenMusclesAreTheWholeWorkout() {
        for (gear in listOf(emptySet(), setOf(Gear.KB), setOf(Gear.BAR), everything)) for (part in BodyPart.entries) for (minutes in ideaMinutes) repeat(6) { seed ->
            val filters = IdeaFilters(gear, setOf(part), minutes = minutes)
            val idea = requireNotNull(workoutIdea(filters, seed, "w")) { "$gear $part $minutes" }
            val direct = requireNotNull(directMoves(filters))
            for (item in idea.workout.items) {
                val trained = parts(item.exerciseId)
                assertTrue("$gear $part: ${item.exerciseId}", if (direct >= FEW_DIRECT) trained.first() == part else part in trained)
            }
            val withCardio = requireNotNull(workoutIdea(filters.copy(cardio = true), seed, "w"))
            assertTrue(withCardio.workout.items.count { parts(it.exerciseId).isEmpty() } <= 1)
        }
        val both = setOf(BodyPart.ABS, BodyPart.GLUTES)
        repeat(30) { seed ->
            val idea = requireNotNull(workoutIdea(IdeaFilters(targets = both), seed, "w"))
            assertEquals(both, idea.workout.items.map { parts(it.exerciseId).first() }.toSet())
        }
    }

    @Test fun equipmentAndSpaceAreHardLimitsAlsoWhenSwapping() {
        repeat(40) { seed ->
            val filters = IdeaFilters(gear = setOf(Gear.DB), compact = true, standing = true, quiet = true)
            var idea = requireNotNull(workoutIdea(filters, seed, "a"))
            assertEquals(idea, workoutIdea(filters, seed, "a"))
            for (index in idea.workout.items.indices) idea = swapMovement(filters, idea, index, seed, "b") ?: idea
            assertEquals(idea.workout.items.size, idea.workout.items.distinctBy { it.exerciseId }.size)
            for (item in idea.workout.items) {
                val m = byId.getValue(item.exerciseId)
                assertTrue(m.gear in setOf(Gear.NONE, Gear.DB))
                assertTrue(m.traits.none { it in setOf(Trait.JUMP, Trait.ADVANCED, Trait.FLOOR, Trait.SPACE) })
            }
        }
        assertNull(workoutIdea(IdeaFilters(minutes = Int.MAX_VALUE), 1, "x"))
        assertNull(workoutIdea(IdeaFilters(targets = setOf(BodyPart.ABS), standing = true), 1, "x"))
    }

    @Test fun aSwapTrainsTheSameMuscleAndStaysInsideTheMinute() {
        val filters = IdeaFilters(everything, shape = IdeaShape.STATIONS, advanced = true)
        repeat(60) { seed ->
            val idea = requireNotNull(workoutIdea(filters, seed, "a"))
            for ((index, old) in idea.workout.items.withIndex()) {
                val swapped = swapMovement(filters, idea, index, seed, "b") ?: continue
                val new = swapped.workout.items[index]
                assertNotEquals(old.exerciseId, new.exerciseId)
                assertEquals(parts(old.exerciseId).firstOrNull(), parts(new.exerciseId).firstOrNull())
                assertTrue(new.amount > 0 && new.amount * byId.getValue(new.exerciseId).seconds <= 40)
                assertEquals(idea.workout.items - old, swapped.workout.items - new)
            }
        }
    }

    @Test fun stationsTakeTurnsAndAnOldWodKeepsItsFile() {
        val idea = requireNotNull(workoutIdea(IdeaFilters(shape = IdeaShape.STATIONS), 3, "s")).workout
        assertEquals(idea.items + idea.items.first(), (1..idea.items.size + 1).map { roundItems(idea, it).single() })
        assertFalse(wod(idea.copy(timer = TimerConfig(TimerMode.AMRAP, 600, 0, 1))).stations)
        assertFalse(sameWork(idea, idea.copy(stations = false)))
        val state = stepOf().state
        assertEquals(state.copy(wods = listOf(idea)), decodeState(encodeState(state.copy(wods = listOf(idea)))))
        assertFalse("stations" in encodeState(state.copy(wods = listOf(idea.copy(stations = false)))))
    }

    @Test fun theBuilderKeepsStationsWhileTryingAnotherFormat() {
        val building = stepOf().send(Msg.Wods.New).send(Msg.Wods.AddItems(listOf("plank", "situps"))).send(Msg.Wods.SetMode(TimerMode.EMOM)).send(Msg.Wods.SetStations(true))
        assertTrue(building.model.wods.draft!!.wod.stations)
        val amrap = building.send(Msg.Wods.SetMode(TimerMode.AMRAP)).send(Msg.Wods.SetStations(true))
        assertFalse(amrap.model.wods.draft!!.wod.stations)
        assertTrue(amrap.send(Msg.Wods.SetMode(TimerMode.EMOM)).model.wods.draft!!.wod.stations)
        val saved = building.send(Msg.Wods.Save)
        assertEquals("EMOM 10 × 1:00 · one each", wodFormat(saved.state.wods.single()))
        val started = saved.send(Msg.Wods.Start(saved.state.wods.single().id))
        val run = started.model.timerRun!!
        fun heading(second: Int) = roundCard(run, timerView(run.config, (10 + second) * 1000L), started.state)?.heading
        assertEquals("Round 1 of 10 · next ${catalogExercise("situps")!!.name}", heading(5))
        assertEquals("Round 2 of 10 · next ${catalogExercise("plank")!!.name}", heading(65))
        assertEquals("Round 10 of 10", heading(545))
    }

    private fun Step.act(action: IdeaAction, id: String = "idea") = send(Msg.Wods.Ideas(action), id = id)
    private fun open() = stepOf().send(Msg.Nav.SelectTab(Tab.TIMER)).send(Msg.Nav.ShowTimerPage(TimerPage.WODS))
        .act(IdeaAction.Open).act(IdeaAction.Change(mix)).act(IdeaAction.Generate)

    @Test fun swapChangesOneMovementAndBackRestoresExactWorkout() {
        val first = open()
        val a = requireNotNull(first.model.wods.ideas.current)
        val second = first.act(IdeaAction.Swap(0), "second")
        val b = requireNotNull(second.model.wods.ideas.current)
        assertNotEquals(a.items[0].exerciseId, b.items[0].exerciseId)
        assertEquals(a.items.drop(1), b.items.drop(1))
        assertEquals("second", b.id)
        assertEquals(second.model, second.act(IdeaAction.Swap(99)).model)
        val back = second.act(IdeaAction.Previous)
        assertEquals(a, back.model.wods.ideas.current)
        val cancelled = back.act(IdeaAction.Filters).act(IdeaAction.Change(IdeaFilters())).act(IdeaAction.Back)
        assertEquals(mix, cancelled.model.wods.ideas.filters)
        val action = IdeaAction.Save(a.id, "Garage")
        val saved = cancelled.act(action).act(action)
        assertEquals(listOf(a.copy(name = "Garage")), saved.state.wods)
        assertNull(saved.model.timerRun)
        assertEquals(saved.state, decodeState(encodeState(saved.state)))
        assertEquals(setOf("KB", "BAR", "DB2"), saved.state.settings.wodGear)
    }

    @Test fun startUsesPreviewWithoutAddingAnythingToMyWods() {
        val first = open()
        val started = first.act(IdeaAction.Start, "timer")
        assertEquals(first.model.wods.ideas.current, started.model.timerRun?.wod)
        assertTrue(started.state.wods.isEmpty())
        assertEquals(first.state.timerConfigs, started.state.timerConfigs)
    }

    @Test fun leastTrainedNeedsALogAndLooksAtTheLastSevenDays() {
        assertNull(leastTrained(stepOf().model))
        val done = { id: String, wod: String -> TimerSession(id, "", TimerConfig(TimerMode.FOR_TIME, 600, 0, 1), LATER, LATER + 1, 300, 5, true, wodId = wod) }
        val everythingBut = wod(Wod("own", "", TimerConfig(TimerMode.FOR_TIME, 600, 0, 1), 1, emptyList(),
            BodyPart.entries.filterNot { it == BodyPart.ABS || it == BodyPart.BACK }.map { WodItem(it.figure, 10, WodUnit.REPS, 0.0) }))
        val model = stepOf().model
        val logged = model.copy(now = LATER, state = model.state.copy(wods = listOf(everythingBut), timerSessions = listOf(done("t", "own"))))
        assertEquals(setOf(BodyPart.ABS, BodyPart.BACK), leastTrained(logged))
        assertNull(leastTrained(logged.copy(now = LATER + 40 * 86_400_000L)))
    }
}
