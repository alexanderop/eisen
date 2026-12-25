package io.github.alexanderop.landing

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36],qualifiers="w360dp-h720dp-xhdpi")
class PracticeScreenTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private fun tap(text: String) {
        ui.onNodeWithText(text).performScrollTo().performClick()
    }
    private fun tab(text: String) { ui.onNodeWithText(text).performClick() }
    private fun has(text: String) { ui.onNodeWithText(text).assertExists() }

    @Test fun dailyPracticeWithoutPermissionAndUndo() {
        tap("Start daily practice")
        tap("Start set")
        tap("Practise without recording")
        tap("Felt natural")
        tap("Finish set")
        has("Set complete")
        tap("Undo last set")
        has("Record")
        tap("Practise without recording")
        tap("Finish set")
        tap("Next set")
        has("First draft")
        tap("Start set")
        tap("Practise without recording")
        tap("Finish set")
        tap("Next set")
        tap("Start set")
        tap("Show words")
        tap("Hide words")
        tap("Practise without recording")
        tap("Finish set")
        tap("Back to Today")
        tab("Progress")
        has("3 sets  ·  1 practice day")
    }

    @Test fun bookmarkRecallAndReveal() {
        tab("Phrases")
        tap("And yet …")
        ui.onNodeWithContentDescription("Save for recall").performClick()
        tap("From memory")
        tap("Start set")
        ui.onNodeWithText("The page loaded faster.").assertDoesNotExist()
        tap("Show words")
        has("The page loaded faster.")
        ui.onNodeWithContentDescription("Back").performClick()
        ui.activityRule.scenario.recreate()
        has("Resume practice")
        has("Ready to recall")
        tap("Resume practice")
        has("Show words")
    }
    @Test @Config(qualifiers="w320dp-h640dp-xhdpi")
    fun createAndRecoverAScript() {
        tab("Library")
        tap("My scripts")
        tap("Add a script")
        val fields=ui.onAllNodes(hasSetTextAction())
        fields[0].performTextInput("Demo plan")
        fields[1].performTextInput("First idea. Second idea.")
        tap("Discard draft")
        tab("Cancel")
        tap("Save script")
        has("Demo plan")
        tap("Demo plan")
        tap("Edit script")
        tap("Delete script")
        tab("Cancel")
        tap("Save script")
        has("Demo plan")
    }
    @Test fun ownExamplePersistsAndCanBeDeleted() {
        tab("Phrases")
        tap("In other words, …")
        tap("Your own words")
        tap("Start set")
        ui.onNode(hasSetTextAction()).performTextInput("In other words, the draft stays local.")
        tap("Practise without recording")
        tap("Finish set")
        tap("Back to Today")
        ui.activityRule.scenario.recreate()
        tab("Progress")
        has("In other words, the draft stays local.")
        ui.onNodeWithContentDescription("Delete set").performClick()
        tab("Delete")
        ui.onNodeWithText("In other words, the draft stays local.").assertDoesNotExist()
    }
}
