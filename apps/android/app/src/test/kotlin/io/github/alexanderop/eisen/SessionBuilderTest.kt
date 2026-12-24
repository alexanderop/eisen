package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.feature.workout.*
import org.junit.Assert.*
import org.junit.Test

class SessionBuilderTest {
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
        val run = ready.send(Msg.Live.Start).send(Msg.Live.Sets(listOf(StrengthSet("Bench press", 8))))
            .send(Msg.Live.Next, LATER + 10_000).send(Msg.Live.Round(1), LATER + 11_000)
        val saved = run.send(Msg.Live.Finish, LATER + 12_000).send(Msg.Activities.Save(), LATER + 13_000)
        val record = saved.state.activitySessions.first().routine
        assertEquals(1, record.blocks.last().metrics.rounds)
        assertEquals(steps.take(2), record.forRepeat().blocks)
        assertTrue(saved.state.timerSessions.isEmpty())
    }

    @Test fun cardioHasOneFinishAndNoExtraLeadIn() {
        val g = SessionGuide("Tabata", 3600, rounds = 4, work = 240, rest = 180, warmup = 900, cooldown = 1200)
        val run = stepOf().send(Msg.Activities.Plan).send(Msg.Activities.Put(0, guidedBlock("Bike", g))).send(Msg.Live.Start)
        val guide = LiveGuide(run.model, requireNotNull(run.state.liveTraining))
        assertEquals("Warm-up", guide.phase(899_999).label)
        assertEquals(240, guide.phase(900_000).left)
        assertEquals(180, guide.phase(1_140_000).left)
        assertEquals("Cooldown", guide.phase(2_400_000).label)
        val sounds = run.cmds.filterIsInstance<Cmd.ScheduleTimer>().single().sounds
        assertTrue(sounds.single { it.sound == "complete" }.at >= LATER + 3_600_000)
    }
}
