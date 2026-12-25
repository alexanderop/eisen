package io.github.alexanderop.landing

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36],qualifiers="w412dp-h915dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReviewScreenTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private fun capture(name: String) {
        val bitmap = ui.onRoot().captureToImage().asAndroidBitmap()
        Assert.assertTrue(bitmap.width > 0)
        val file = File("build/screens/$name.png")
        file.parentFile?.mkdirs()
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
    }
    private fun tap(text: String) = ui.onNodeWithText(text).performScrollTo().performClick()

    @Test fun reviewARealWaveformThenDiscardAudio() {
        capture("today")
        ui.onNodeWithText("Phrases").performClick()
        capture("phrases")
        tap("And yet …")
        capture("setup")
        tap("Start set")
        capture("prompt")
        val bytes = requireNotNull(javaClass.getResource("/1.pcm")).readBytes()
        val samples = ShortArray(bytes.size/2)
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples)
        val take=Take(samples,analyze(samples))
        ui.runOnIdle {
            ui.activity.latest=take
            ui.activity.first=take
            ui.activity.navigate(Page.Review)
        }
        capture("review")
        ui.onNodeWithText("Replay gap").assertExists()
        tap("Finish set")
        ui.onNodeWithText("Summary added to Progress. No audio kept.").assertExists()
        ui.runOnIdle {
            Assert.assertNull(ui.activity.latest)
            Assert.assertNull(ui.activity.first)
            Assert.assertNull(ui.activity.journal.log.single().clip)
        }
    }
}
