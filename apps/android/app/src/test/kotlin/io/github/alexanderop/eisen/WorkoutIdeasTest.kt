package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.app.state.decodeState
import io.github.alexanderop.eisen.app.state.encodeState
import io.github.alexanderop.eisen.core.MOTIONS
import io.github.alexanderop.eisen.core.catalogExercise
import io.github.alexanderop.eisen.feature.timer.TimerMode
import io.github.alexanderop.eisen.feature.timer.WOD_MODES
import io.github.alexanderop.eisen.feature.timer.wod.*
import org.junit.Assert.*
import org.junit.Test

class WorkoutIdeasTest {
    private val byId = movements.associateBy { it.id }
    private val mix = IdeaFilters(setOf(Gear.KB, Gear.BAR, Gear.DB2), Focus.MIX)

    @Test fun everyMovementIsAnimatedAndUsesTheCatalogUnit() {
        assertEquals(movements.size, byId.size)
        assertEquals(MOTIONS.keys, byId.keys)
        for (m in movements) {
            assertEquals(m.id, Trait.TIMED in m.traits, requireNotNull(catalogExercise(m.id)).timed)
            assertTrue(m.id, m.amount > 0 && m.seconds > 0)
        }
    }

    @Test fun mixedIdeasAlwaysUseBothAndRespectTheTimeBudget() {
        for (mode in WOD_MODES) for (minutes in ideaMinutes) for (effort in Effort.entries) repeat(10) { seed ->
            val filters = mix.copy(mode = mode, minutes = minutes, effort = effort, advanced = true)
            val idea = requireNotNull(workoutIdea(filters, seed, "w"))
            assertEquals(idea, wod(idea))
            assertEquals(mode, idea.timer.mode)
            val moves = idea.items.map { byId.getValue(it.exerciseId) }
            assertEquals(setOf(Gear.KB, Gear.NONE), moves.map { it.gear }.toSet())
            assertEquals(moves.size, moves.distinctBy { it.pattern }.size)
            val work = idea.items.sumOf { it.amount * byId.getValue(it.exerciseId).seconds }
            for (item in idea.items) if (unilateral(item.exerciseId)) assertEquals(0, item.amount % 2)
            when (mode) {
                TimerMode.TABATA -> {
                    assertEquals(minutes * 60, (idea.timer.work + idea.timer.rest) * idea.timer.rounds)
                    assertTrue(idea.items.all { it.amount == 0 })
                }
                TimerMode.EMOM -> {
                    assertTrue(work <= 36.0)
                    assertEquals(minutes, idea.timer.rounds)
                }
                TimerMode.FOR_TIME -> assertTrue(work * idea.rounds < minutes * 60)
                else -> assertEquals(minutes * 60, idea.timer.work)
            }
        }
    }

    @Test fun equipmentAndSpaceAreHardLimitsEvenWhenKeepingAnExercise() {
        repeat(40) { seed ->
            val filters = IdeaFilters(gear = setOf(Gear.DB), compact = true, standing = true, quiet = true)
            val idea = requireNotNull(workoutIdea(filters, seed, "a"))
            assertEquals(idea, workoutIdea(filters, seed, "a"))
            for (item in idea.items) {
                val m = byId.getValue(item.exerciseId)
                assertTrue(m.gear in setOf(Gear.NONE, Gear.DB))
                assertTrue(m.traits.none { it in setOf(Trait.JUMP, Trait.ADVANCED, Trait.FLOOR, Trait.SPACE) })
            }
        }
        assertNull(workoutIdea(IdeaFilters(), 1, "x", kept = "boxJump"))
        assertNull(workoutIdea(IdeaFilters(focus = Focus.MIX), 1, "x"))
        assertNull(workoutIdea(IdeaFilters(mode = TimerMode.BOXING), 1, "x"))
        assertNull(workoutIdea(IdeaFilters(minutes = Int.MAX_VALUE), 1, "x"))
        assertNull(workoutIdea(IdeaFilters(focus = Focus.UPPER, standing = true), 1, "x"))
    }

    private fun Step.act(action: IdeaAction, id: String = "idea") = send(Msg.Wods.Ideas(action), id = id)
    private fun open() = stepOf().send(Msg.Nav.SelectTab(Tab.TIMER)).send(Msg.Nav.ShowTimerPage(TimerPage.WODS))
        .act(IdeaAction.Open).act(IdeaAction.Change(mix)).act(IdeaAction.Generate)

    @Test fun shuffleKeepsOneMovementAndBackRestoresExactWorkout() {
        val first = open()
        val a = requireNotNull(first.model.wods.ideas.current)
        val keep = a.items.first().exerciseId
        val second = first.act(IdeaAction.Keep(keep)).act(IdeaAction.Generate, "second")
        val b = requireNotNull(second.model.wods.ideas.current)
        assertTrue(b.items.any { it.exerciseId == keep })
        assertNotEquals(a.timer.mode, b.timer.mode)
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
}
