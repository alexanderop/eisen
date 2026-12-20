package io.github.alexanderop.eisen.screens

import androidx.compose.material3.Text
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import io.github.alexanderop.eisen.core.Accent
import io.github.alexanderop.eisen.core.CATALOG
import io.github.alexanderop.eisen.core.ui.exerciseBitmap
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.EisenTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ThemeScreenTest {
    @get:Rule val screen = createComposeRule()

    @Test fun exercisePicturesDecodeAsSquareTiles() {
        screen.setContent {
            for (exercise in CATALOG) {
                val bitmap = requireNotNull(exerciseBitmap(exercise.image)) { exercise.name }
                assertEquals(exercise.name, bitmap.width, bitmap.height)
            }
        }
        screen.waitForIdle()
    }

    @Test fun unstyledTextOutsideTheScaffoldIsReadableForEveryAccent() {
        screen.setContent {
            for (accent in Accent.entries) EisenTheme(accent) { Text(accent.name) }
        }
        for (accent in Accent.entries) {
            val layouts = mutableListOf<TextLayoutResult>()
            screen.onNodeWithText(accent.name).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            val color = layouts.single().layoutInput.style.color
            assertEquals(accent.name, EisenColors.Foreground, color)
            assertTrue(accent.name, (color.luminance() + 0.05) / (EisenColors.Background.luminance() + 0.05) >= 4.5)
        }
    }
}
