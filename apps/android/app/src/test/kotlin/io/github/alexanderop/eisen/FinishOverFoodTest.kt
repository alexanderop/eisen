package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.app.elm.FoodSheet
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.Tab
import io.github.alexanderop.eisen.app.elm.WorkoutEvent
import io.github.alexanderop.eisen.app.elm.showsWorkout
import io.github.alexanderop.eisen.app.state.AppState
import io.github.alexanderop.eisen.app.state.freshState
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.feature.food.Food
import io.github.alexanderop.eisen.feature.food.FoodSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A recap lies over the screen its workout was finished on. Back from it finds a food half entered there as it was
 * left: the amount typed, the plate, nothing logged. The walks hold the same rule for every Msg (see [checkRules]).
 */
class FinishOverFoodTest {
    private val skyr = Food("off:4056489000006", "Skyr Natur", "Milbona", "4056489000006", kcal = 60.0, protein = 11.0, pack = 450.0, source = FoodSource.SCANNED)
    private val oats = Food("fdc:173904", "Oats", kcal = 379.0, protein = 13.2, serving = 80.0, source = FoodSource.PLAIN)

    @Test fun `Back from a recap over a food half entered finds it as it was left, and it still adds as typed`() {
        // A workout runs. On the Food tab oats go on the plate, then skyr is picked and 225 g typed, not added yet.
        val typing = Step(Model(freshState(WeightUnit.KG).copy(foods = listOf(skyr)), plainFoods = listOf(oats)))
            .send(Msg.Workout(WorkoutEvent.Start), now = STARTED_AT, id = "w1")
            .send(Msg.Nav.SelectTab(Tab.FOOD))
            .send(Msg.Food.OpenAdd)
            .send(Msg.Food.PlateAdd(oats.id), id = "p1")
            .send(Msg.Food.Pick(skyr.id))
            .send(Msg.Food.SetAmount(225.0))
        assertEquals(225.0, (typing.model.food.sheet as FoodSheet.Amount).amount, 0.0)

        // The workout is finished from its screen, which lies over the Food tab.
        val recap = typing.send(Msg.Nav.OpenWorkout).send(WorkoutEvent.TapSet(0, 0)).send(WorkoutEvent.RequestFinish).send(WorkoutEvent.Confirm)
        assertNotNull(recap.model.finish)
        assertEquals(1, recap.state.history.size)
        assertEquals(emptyList<Any>(), recap.state.foodLog)

        val back = recap.send(Msg.Nav.Back)
        assertNull(back.model.finish)
        assertFalse(showsWorkout(back.model))
        assertEquals(Tab.FOOD, back.model.nav.tab)
        assertEquals(typing.model.food.add, back.model.food.add)
        assertEquals(typing.model.food.sheet, back.model.food.sheet)
        assertEquals(typing.model.food.plate, back.model.food.plate)

        // What was typed before the recap is what goes on the plate and into the log.
        val logged = back.send(Msg.Food.ConfirmAmount, id = "p2").send(Msg.Food.LogPlate, id = "e1")
        assertEquals(listOf(oats.name to 80.0, skyr.name to 225.0), logged.state.foodLog.map { it.name to it.amount })
        assertEquals(1, logged.state.history.size)
    }

    @Test fun `a recap over any food screen gives it back as it was`() {
        // The Food tab on its own dice, and now and then the recap of the day's workout over it, then left again. Every
        // Msg goes through checkRules, which holds that a recap leaves the food under it as it was.
        val reached = Reached()
        for (seed in 1L..RECAP_SEEDS) {
            val around = java.util.Random(seed)
            val food = java.util.Random(seed * 104_729)
            val photos = java.util.Random(seed * 32_452_843)
            val recaps = java.util.Random(seed * 49_979_687)
            val walker = Walker(trained, reached)
            var now = STARTED_AT + 600_000
            repeat(RECAP_TURNS) { turn ->
                now += around.nextInt(120_000).toLong()
                // Over the recap the lifter only leaves it: mostly by Back, else by Done, a tab, "+ Add food" or Undo.
                if (walker.model.finish != null) {
                    val leave = if (recaps.nextInt(4) > 0) Msg.Nav.Back else listOf(Msg.Home.DismissSummary, Msg.Nav.SelectTab(Tab.FOOD), Msg.Food.OpenAdd, Msg.Home.UndoFinishMeal)[recaps.nextInt(4)]
                    walker.go(Sent(leave, now, "x$seed-$turn"))
                    return@repeat
                }
                aroundFood(walker.model, around)?.let { walker.go(Sent(it, now, "o$seed-$turn")) }
                foodMsg(walker.model, food)?.let { walker.go(Sent(it, now + 1 + food.nextInt(20), "f$seed-$turn")) }
                photoMsg(walker.model, photos)?.let { walker.go(Sent(it, now + 41 + photos.nextInt(20), "p$seed-$turn")) }
                if (recaps.nextInt(3) == 0) walker.go(Sent(Msg.Home.OpenSummary, now + 61, "s$seed-$turn"))
            }
        }
        assertTrue("only ${reached.recapsOverFood} recaps over a food half entered were left by Back", reached.recapsOverFood >= 50)
    }
}

/** The day's workout, finished at its start, so Today's "View session recap" has a recap to show. */
private val trained: AppState = stepOf().send(Msg.Workout(WorkoutEvent.Start), now = STARTED_AT, id = "w1")
    .send(Msg.Workout(WorkoutEvent.TapSet(0, 0)), now = STARTED_AT + 60_000).send(Msg.Workout(WorkoutEvent.RequestFinish), now = STARTED_AT + 120_000)
    .send(Msg.Workout(WorkoutEvent.Confirm), now = STARTED_AT + 120_000).state

private const val RECAP_SEEDS = 20L
private const val RECAP_TURNS = 200
