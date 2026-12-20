package io.github.alexanderop.eisen.screens

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.test.*
import io.github.alexanderop.eisen.core.Accent
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FoodRotationScreenTest {
    @get:Rule val app = EisenApp("food")

    @Test fun emptyDiaryExplainsHowToStart() = with(app.screen) {
        tab("Food")
        tap("Manage")
        tap("Share food rotation")
        has("Log a food to start your rotation. Quick calories don’t have a picture.")
        gone("Share story")
        tap("Close")
        has("Manage")
    }

    @Test @Fixture("food-history") @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun shareUsesTheEditedStoryAndHandsOffOnlyAPng() = with(app.screen) {
        tab("Food")
        tap("Manage")
        tap("Share food rotation")
        await(Regex("My food rotation, Apple, Banana.*Skyr Natur"))
        onNode(hasSetTextAction()).performTextReplacement("Training fuel")
        tap("Mint")
        await(Regex("Training fuel, Apple, Banana.*Skyr Natur"))
        tap("Share story")
        val shadow = shadowOf(activity)
        waitUntil(5_000) { shadow.peekNextStartedActivity()?.action == Intent.ACTION_CHOOSER }
        val send = requireNotNull(shadow.nextStartedActivity.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java))
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("image/png", send.type)
        assertEquals("Eisen · Training fuel", send.getStringExtra(Intent.EXTRA_TITLE))
        assertFalse(send.hasExtra(Intent.EXTRA_TEXT))
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        val uri = requireNotNull(send.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java))
        val bytes = requireNotNull(activity.contentResolver.openInputStream(uri)).use { it.readBytes() }
        val image = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        assertEquals(1080, image.width)
        assertEquals(1920, image.height)
        val background = Accent.MINT.color.toInt()
        assertEquals(background, image.getPixel(0, 0))
        // The eight real food pictures in this fixture form three rows of stickers.
        for (y in listOf(625, 1030, 1435)) {
            assertTrue("Missing stickers at $y", (66..1014).any { image.getPixel(it, y) != background })
        }
    }
}
