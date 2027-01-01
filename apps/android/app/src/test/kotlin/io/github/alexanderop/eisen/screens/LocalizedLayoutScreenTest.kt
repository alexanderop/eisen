package io.github.alexanderop.eisen.screens

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.text.TextLayoutResult
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.runtime.Eisen
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Native graphics measures real glyphs. A matching semantics label alone can still be cut off. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "de-w320dp-h710dp-xhdpi", fontScale = 2f)
class LocalizedLayoutScreenTest {
    @get:Rule val app = EisenApp("lifter")

    private fun Screen.readable(label: String) {
        val layouts = mutableListOf<TextLayoutResult>()
        onAllNodesWithText(label, useUnmergedTree = true).onLast()
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val text = layouts.single()
        assertTrue("$label clipped in ${text.size}", text.size.width > 0 && !text.didOverflowHeight &&
            text.multiParagraph.height <= text.size.height + 1 && text.getLineEnd(text.lineCount - 1, true) == label.length)
        for (line in 1 until text.lineCount) {
            val at = text.getLineStart(line)
            assertFalse("$label split at $at", label[at - 1].isLetter() && label[at].isLetter())
        }
    }

    @Test @Config(fontScale = 1.25f)
    fun quickActionTilesKeepTheirWordsWhole() = with(app.screen) {
        tap("Schnellaktionen")
        for (label in listOf("Essen", "Gewicht", "Schritte")) readable(label)
        has("Schritte eintragen")
    }

    @Test fun habitsKeepTheirWordsWholeOnASmallPhone() = with(app.screen) {
        runOnUiThread { Eisen.dispatch(Msg.Habits.Open) }
        readable("Gewohnheiten")
        for (label in listOf("Wähle deine erste Gewohnheit", "Krafttraining", "Wasser trinken")) { find(label); readable(label) }
        tap("Wasser trinken")
        for (label in listOf("Ziel pro Tag", "Erinnerung", "8 Gläser · Jeden Tag", "Gewohnheit hinzufügen")) { find(label); readable(label) }
        tap("Gewohnheit hinzufügen")
        readable("0 von 1 erledigt")
        readable("Wasser trinken")
        tap("Ansicht")
        tap("Kacheln")
        find("0 von 8 Gläser")
        readable("Wasser trinken")
        readable("0 von 8 Gläser")
    }

    @Test fun overviewKeepsTheRoutineNameAndBothActions() = with(app.screen) {
        tap("Training starten")
        tap("Alle Übungen")
        tap("Trainingsübersicht")
        readable("Workout A")
        readable("Beenden")
        assertTrue(find("Zurück").fetchSemanticsNode().boundsInRoot.right <= find("Beenden").fetchSemanticsNode().boundsInRoot.left)
        tap("Zurück")
        has("Training fortsetzen")
    }

    @Test fun setTableKeepsTheRepsHeadingAndFullAccessibleName() = with(app.screen) {
        tap("Training starten")
        tap("Sätze anzeigen")
        readable("Wdh.")
        onAllNodesWithContentDescription("Wiederholungen", useUnmergedTree = true).onLast().assertExists()
        tap("Schließen")
        has("Sätze anzeigen")
    }

    @Test fun editorGivesLabelsAndButtonsTheirOwnSpace() = with(app.screen) {
        tab("Training")
        readable("Krafttraining")
        readable("Kombinieren")
        tap("Krafttraining")
        tap("Routine bearbeiten")
        tap("Hack Squat")
        readable("Wiederholungen")
        readable("Gewicht")
        readable("Übung hinzufügen")
        tap("Übung hinzufügen")
        has("Übungen suchen")
    }

    @Test fun restClockAndBothActionsFitTogether() = checkRest()

    @Test @Config(fontScale = 1f)
    fun normalSizeUndoAlsoFitsOnNarrowPhones() = checkRest()

    private fun checkRest() = with(app.screen) {
        tab("Training")
        tap("Timer")
        runOnUiThread { Eisen.dispatch(Msg.Wods.Start("wod-ares")) }
        later(10)
        repeat(4) {
            later(1)
            runOnUiThread { Eisen.dispatch(Msg.Timer.Tap) }
        }
        // Observe the recomposed rest state. The live clock can tick between layout queries.
        has("Überspringen")
        val labels = texts()
        readable(labels.single { it.matches(Regex("""[0-9]+:[0-9]{2}""")) })
        readable(labels.single { it.endsWith(" · Cap 30:00") })
        readable("Pausieren")
        readable("Überspringen")
        readable("Rückgängig")
        tap("Rückgängig")
        gone("Überspringen")
    }

    @Test fun workoutIdeasFitWithTheirActions() = with(app.screen) {
        tab("Training")
        tap("WODs")
        tap("Workout finden")
        for (label in listOf("Was hast du da?", "Kettlebell", "Klimmzugstange", "12", "Mittel", "Weitere Wünsche", "Ideen zeigen")) readable(label)
        tap("Kettlebell")
        tap("Bauch")
        for (label in listOf("Ganzer Körper", "Schultern", "Cardio dazwischen")) readable(label)
        tap("Ideen zeigen")
        has("Idee 1")
        for (label in listOf("Filter", "Neue Idee", "Als eigenes WOD speichern", "Starten")) readable(label)
        tap("Neue Idee")
        has("Idee 2")
        tap("Vorherige")
        has("Idee 1")
    }

    @Test fun foodActionsUseTheSameNameAsTheHint() = with(app.screen) {
        tab("Essen")
        readable("Bewertungen")
        readable("Lebensmittel hinzufügen")
        tap("Lebensmittel hinzufügen")
        has("Lebensmittel suchen")
    }
}
