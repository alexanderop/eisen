package io.github.alexanderop.eisen.screens

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.text.TextLayoutResult
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.progressCards
import io.github.alexanderop.eisen.app.runtime.Eisen
import io.github.alexanderop.eisen.app.state.TodayLayout
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w390dp-h900dp-xhdpi")
class ResponsiveCardsScreenTest {
    @get:Rule val app = EisenApp("lifter")

    @Test fun lastPinAloneGetsTheSameFullChartInPreviewAndOnToday() = with(app.screen) {
        tap("Add a card")
        tap("Add Weekly goal")
        tap("Add card")
        tap("Add Bench Press")
        tap("Preview")
        assertTrue("+10 kg" in texts() && "6 sessions" in texts())
        tap("Save layout")
        has("+10 kg", "6 sessions")
    }

    private fun Screen.row(vararg keys: String) {
        runOnUiThread { Eisen.dispatch(Msg.Home.SetLayout(TodayLayout(listOf(keys.toList())))) }
        waitForIdle()
    }

    @Test @Fixture("food-history")
    fun aFoodRankingGoesFromFiveToThreeToOneAndStillOpensTheFullList(): Unit = with(app.screen) {
        fun hasApplePicture() = onNodeWithTag("food-picture:APPLE", useUnmergedTree = true).assertIsDisplayed()
        row("top-foods")
        inView("Days logged and totals · Last 28 days", "Apple", "Banana", "Milk, 2% fat")
        hasApplePicture()
        row("top-foods", "@food")
        inView("Apple", "Banana", "Chicken breast, grilled", "Last 28 days", "kcal left · Protein 0 / 160 g")
        hasApplePicture()
        gone("Milk, 2% fat")
        row("top-foods", "@food", "steps")
        app.restart()
        inView("Apple", "14 of 28 days", "2,400", "kcal left", "Steps")
        hasApplePicture()
        gone("Banana")
        val tiles = listOf("Top 5 foods", "Food diary", "Steps").map { find(it).fetchSemanticsNode().boundsInRoot }
        for ((a, b) in tiles.zipWithNext()) {
            assertTrue(a.right < b.left)
            assertEquals(a.width, b.width, 1f)
            assertEquals(a.height, b.height, 1f)
        }
        tap("Top 5 foods")
        has("Log Apple again", "Milk, 2% fat", "Total protein")
        onNode(hasTestTag("food-picture:BANANA") and hasAnyAncestor(isSelectable()),
            useUnmergedTree = true).assertExists()
    }

    @Test @Fixture("food-history")
    fun frequentFoodsShowPicturesBeyondTheFirstResult(): Unit = with(app.screen) {
        row("frequent-grade:B:30d")
        inView("Apple")
        has(Regex("Banana · .* days"))
        onNodeWithTag("food-picture:BANANA", useUnmergedTree = true).assertExists()
    }

    @Test @Fixture("food-history")
    fun progressShowsTheLeadingFoodBesideItsRanking(): Unit = with(app.screen) {
        tab("Progress")
        find("Top 5 foods").performScrollTo()
        onNode(hasTestTag("food-picture:APPLE") and hasAnySibling(hasText("Top 5 foods")),
            useUnmergedTree = true).assertIsDisplayed()
    }

    @Test @Fixture("food-weight")
    fun nutrientCardsShowThreeTwoOrOneSourcesAndOpenTheSameBreakdown() = with(app.screen) {
        row("protein-sources")
        inView("Protein sources", "Dinner", "Lunch", "Breakfast", "Last 7 days")
        row("protein-sources", "steps")
        inView("Dinner", "Lunch", "Steps")
        gone("Breakfast")
        row("protein-sources", "steps", "sessions")
        inView("Dinner", "39%", "Last 7 days")
        gone("Lunch")
        tap("Protein sources")
        has("Dinner", "Lunch", "Breakfast", "Share of total")
    }

    @Test fun comparisonAndTrendKeepTheirExerciseWhenResized() = with(app.screen) {
        row("big-three")
        inView("Heaviest sets · All time", "90 kg × 5", "140 kg × 5")
        row("big-three", "1rm:bench")
        inView("Heaviest sets", "Bench", "Bench Press", "105 kg", "Best · 105 kg")
        row("big-three", "1rm:bench", "rep-records:deadlift")
        inView("Best · kg", "Squat", "Bench", "90", "140", "Bench Press", "105 kg", "Nov 18", "140 kg", "5 reps")
        gone("Best · 105 kg")
        tap("Estimated 1RM")
        has("Recent workouts", "Remove from Today")
    }

    @Config(qualifiers = "w320dp-h710dp-xhdpi")
    @Test fun aThirdWrappingOntoItsOwnLineGetsAFullChartWithoutChangingTheLayout() = with(app.screen) {
        row("sessions", "time", "lift:bench:LOAD")
        inView("Weekly goal", "Training time", "Bench Press", "+10 kg", "6 sessions", "25 reps × 90 kg · 2,250 kg total volume")
        assertEquals(3, persistedState().todayLayout?.rows?.single()?.size)
    }

    @Test fun aHiddenSectionFreesItsSpaceForTheVisibleCards() = with(app.screen) {
        row("big-three", "@recovery", "1rm:bench")
        inView("Heaviest sets", "Best · 105 kg")
        gone("After training")
        row("@recovery", "1rm:bench")
        inView("Workout A · Nov 18 · 90 kg × 5", "All-time best · 105 kg")
    }

    // Legacy graphics measures every character at one pixel, including spaces.
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w360dp-h800dp-xhdpi")
    @Test fun everyStatFamilyHasAReadableTitleAndSharesTheRowEvenlyAtAllWidths() = with(app.screen) {
        val options = runOnIdle { progressCards(Eisen.model).options }
        val overflow = mutableListOf<String>()
        for (columns in 1..3) {
            for (group in options.chunked(columns)) {
                val tiles = if (group.size == columns) group else options.takeLast(columns)
                row(*tiles.map { it.key }.toTypedArray())
                val bounds = tiles.map { card ->
                    val layouts = mutableListOf<TextLayoutResult>()
                    onAllNodesWithText(card.title, useUnmergedTree = true).onFirst()
                        .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
                    val text = layouts.single()
                    if (text.hasVisualOverflow) overflow.add("${card.title} in $columns columns at ${text.size}")
                    find(card.title).fetchSemanticsNode().boundsInRoot
                }
                for ((left, right) in bounds.zipWithNext()) {
                    assertTrue(left.right < right.left)
                    assertEquals(left.width, right.width, 1f)
                    assertEquals(left.height, right.height, 1f)
                }
            }
        }
        assertTrue(overflow.joinToString("\n"), overflow.isEmpty())
    }
}
