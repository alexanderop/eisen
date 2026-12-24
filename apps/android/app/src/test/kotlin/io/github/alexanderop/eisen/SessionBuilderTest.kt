package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.feature.workout.*
import io.github.alexanderop.eisen.core.PaceTarget
import org.junit.Assert.*
import org.junit.Test

class SessionBuilderTest {
    @Test fun movementDeltaIsIndependentOfTheOverallGap() {
        val today = listOf(200.0, 263.0, 426.0, 616.0)
        val last = listOf(195.0, 257.0, 418.0, 628.0)
        assertEquals(-20, splitDifference(today, last, 3))
        assertEquals(5, splitDifference(today, last, 0))
    }

    @Test fun lastAndBestUseCompletedVisitsFromEitherRouteWithoutInventingSplits() {
        val step = stepOf()
        val venus = sessionChoices(step.model).first { it.title == "Venus" }.steps.single()
        val plan = requireNotNull(benchmark(venus))
        val block = venus.copy(minutes = 30, seconds = 1800, metrics = SportMetrics(rounds = 4))
        val visit = ActivitySession("visit", LATER, ActivityRoutine("Morning", listOf(block)))
        val history = benchmarkHistory(step.state.copy(activitySessions = listOf(visit)))
        val last = history.single()
        val best = last.copy(id = "timer", startedAt = LATER - 1000, seconds = 1200, splits = (1..12).map { it * 100.0 })
        val stopped = last.copy(id = "stop", startedAt = LATER + 1000, seconds = 20, completed = false)
        val runs = listOf(best, stopped, last)
        assertEquals(PaceRun(1800, emptyList()), plan.reference(runs, PaceTarget.LAST))
        assertEquals(PaceRun(1200, best.splits.orEmpty()), plan.reference(runs, PaceTarget.BEST))
        assertNull(plan.reference(runs, PaceTarget.OFF))
        assertNull(benchmark(block.copy(guide = requireNotNull(block.guide).copy(rounds = 3))))
    }

    @Test fun circuitInputMustBeComplete() {
        assertNull(describeCircuit("3 rounds of 5 squats, push-ups"))
        assertNull(describeCircuit("0 rounds of 10 squats"))
        assertNull(describeCircuit("like Venus, replace rows with lunges"))
        assertEquals(listOf("50 push-ups", "20 lunges", "50 air squats"),
            describeCircuit("Like Venus, 3 rounds, replace sit-ups with lunges")?.lines)
        assertEquals(720, describeCircuit("12 min AMRAP: 5 pull-ups, 10 squats")?.seconds)
        assertEquals(3, describeCircuit("3 rounds of 12 box jumps and 10 squats")?.rounds)
    }

    @Test fun mixedPlanInsertsAtomicallyAndNeverInheritsAResult() {
        val plan = stepOf().send(Msg.Activities.Plan)
        val library = sessionChoices(plan.model)
        val strength = library.first { it.category == "Strength" }.steps.single()
        val venus = library.first { it.title == "Venus" }.steps.single()
        assertEquals(TrainingMode.STRENGTH, strength.mode)
        assertEquals(3, venus.guide?.lines?.size)
        val steps = listOf(strength, venus, ActivityBlock("Cooldown", 15))
        val ready = plan.send(Msg.Activities.Insert(0, steps))
        assertEquals(steps, ready.model.activityDraft?.blocks)
        assertIgnored(ready, Msg.Activities.Insert(1, listOf(venus, ActivityBlock("Too long", 1440))))
        val run = ready.send(Msg.Live.Start()).send(Msg.Live.Sets(listOf(StrengthSet("Bench press", 8))))
            .send(Msg.Live.Next, LATER + 10_000).send(Msg.Live.Round(1), LATER + 11_000)
        val firstRound = run.send(Msg.Live.Round(1), LATER + 12_000).send(Msg.Live.Round(1), LATER + 13_000)
        val saved = firstRound.send(Msg.Live.Finish, LATER + 14_000).send(Msg.Activities.Save(), LATER + 15_000)
        val record = saved.state.activitySessions.first().routine
        assertEquals(1, record.blocks.last().metrics.rounds)
        assertEquals(steps.take(2), record.forRepeat().blocks)
        assertTrue(saved.state.timerSessions.isEmpty())
    }

    @Test fun cardioHasOneFinishAndNoExtraLeadIn() {
        val g = SessionGuide("Tabata", 3600, rounds = 4, work = 240, rest = 180, warmup = 900, cooldown = 1200)
        val run = stepOf().send(Msg.Activities.Plan).send(Msg.Activities.Put(0, guidedBlock("Bike", g))).send(Msg.Live.Start())
        val guide = LiveGuide(run.model, requireNotNull(run.state.liveTraining))
        assertEquals("Warm-up", guide.phase(899_999).label)
        assertEquals(240, guide.phase(900_000).left)
        assertEquals(180, guide.phase(1_140_000).left)
        assertEquals("Cooldown", guide.phase(2_400_000).label)
        val sounds = run.cmds.filterIsInstance<Cmd.ScheduleTimer>().single().sounds
        assertTrue(sounds.single { it.sound == "complete" }.at >= LATER + 3_600_000)
    }
}
