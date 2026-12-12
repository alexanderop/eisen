package io.github.alexanderop.eisen

import io.github.alexanderop.eisen.feature.food.GoalDirection
import io.github.alexanderop.eisen.feature.food.OverGoal
import io.github.alexanderop.eisen.feature.food.overGoal
import io.github.alexanderop.eisen.feature.food.overGoalConfirm
import io.github.alexanderop.eisen.feature.food.overGoalNote
import io.github.alexanderop.eisen.feature.food.overGoalText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The brake on the calorie goal: when food about to be logged takes a day past it, and the words that say so. */
class OverGoalTest {
    @Test fun `a change that adds past the goal brakes, by how much it lands over`() {
        assertEquals(OverGoal(2400, 2600, 300, true), overGoal(2400, 2400, 2900, 2600, GoalDirection.MAINTAIN, today = true))
        assertEquals(OverGoal(2700, 2600, 400, false), overGoal(2700, 2700, 3000, 2600, GoalDirection.LOSE, today = false))
        // Landing on the goal exactly is not over it.
        assertNull(overGoal(2400, 2400, 2600, 2600, GoalDirection.MAINTAIN, today = true))
    }

    @Test fun `no brake without a goal, while gaining, or for a change that takes kcal away`() {
        assertNull(overGoal(2400, 2400, 2900, null, GoalDirection.MAINTAIN, today = true))
        assertNull(overGoal(2400, 2400, 2900, 0, GoalDirection.MAINTAIN, today = true))
        assertNull(overGoal(2400, 2400, 2900, 2600, GoalDirection.GAIN, today = true))
        // An entry made smaller on a day that is over already: that helps, it is not braked.
        assertNull(overGoal(3000, 3000, 2800, 2600, GoalDirection.MAINTAIN, today = true))
        assertNull(overGoal(3000, 3000, 3000, 2600, GoalDirection.MAINTAIN, today = true))
    }

    @Test fun `the warning says what was eaten, or that the day is over already`() {
        assertEquals("You've had 2,400 of 2,600 kcal today. With this you'd be 300 kcal over.", overGoalText(OverGoal(2400, 2600, 300, true)))
        assertEquals("You're already 150 kcal over your 2,600 kcal goal today. With this you'd be 650 over.", overGoalText(OverGoal(2750, 2600, 650, true)))
        assertEquals("You've had 0 of 2,600 kcal that day. With this you'd be 1,000 kcal over.", overGoalText(OverGoal(0, 2600, 1000, false)))
        assertEquals("Tap again to go 300 kcal over", overGoalConfirm(OverGoal(2400, 2600, 300, true)))
        assertEquals(" · 300 kcal over your goal", overGoalNote(OverGoal(2400, 2600, 300, true)))
        assertEquals("", overGoalNote(null))
    }
}
