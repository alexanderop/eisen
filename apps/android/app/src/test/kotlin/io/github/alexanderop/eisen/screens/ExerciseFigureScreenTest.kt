package io.github.alexanderop.eisen.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import io.github.alexanderop.eisen.core.MOTIONS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Native graphics decodes and draws the real figures, so a missing or broken one shows as an empty tile here. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w400dp-h860dp-xhdpi")
class ExerciseFigureScreenTest {
    @get:Rule val app = EisenApp("lifter")

    /** Grey pixels between these heights in dp. Only the shading of a modelled figure is grey: the flat strips are white. */
    private fun shaded(shot: String, from: Int, to: Int): Int = with(app.screen) {
        waitForIdle()
        val view = activity.window.decorView
        val picture = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        runOnUiThread { view.draw(Canvas(picture)) }
        File("build/figures").apply { mkdirs() }.resolve("$shot.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val scale = activity.resources.displayMetrics.density
        val top = (from * scale).toInt()
        val rows = (to * scale).toInt() - top
        val pixels = IntArray(view.width * rows).also { picture.getPixels(it, 0, view.width, 0, top, view.width, rows) }
        pixels.count {
            val (r, g, b) = listOf(it shr 16 and 0xFF, it shr 8 and 0xFF, it and 0xFF)
            r in 110..205 && maxOf(r, g, b) - minOf(r, g, b) < 28
        }
    }

    /** The loops that play now. */
    private fun playing(view: View = app.screen.activity.window.decorView): List<ImageView> = when (view) {
        is ImageView -> listOfNotNull(view.takeIf { (it.drawable as? AnimatedImageDrawable)?.isRunning == true })
        is ViewGroup -> (0 until view.childCount).flatMap { playing(view.getChildAt(it)) }
        else -> emptyList()
    }

    @Test fun `every figure is a loop the phone can play`() {
        val assets = app.screen.activity.assets
        for (name in MOTIONS.values.toSet()) {
            val figure = ImageDecoder.decodeDrawable(ImageDecoder.createSource(assets, "figures/$name.webp"))
            assertTrue("$name is a ${figure.javaClass.simpleName}", figure is AnimatedImageDrawable)
        }
    }

    @Test fun `Venus shows the figure in its detail and on the exercise being done`() {
        val screen = app.screen
        screen.tab("Train")
        screen.tap("Timer")
        screen.tap("Venus")
        val detail = shaded("venus-detail", from = 70, to = 210)
        assertTrue("$detail shaded pixels in the detail", detail > 3000)
        assertEquals("loops in banner and exercise rows", 6, playing().size)
        screen.tap("Start")
        screen.later(10)
        val running = shaded("venus-running", from = 165, to = 440)
        assertTrue("$running shaded pixels while running", running > 6000)
        val figure = playing().single()
        assertTrue("figure fills the available width", figure.width >= screen.activity.window.decorView.width * .9f)
        assertEquals("square figure", figure.width, figure.height)
        screen.tap("Push-ups done →")
        shaded("venus-situps", from = 165, to = 440)
        assertEquals(figure.width, playing().single().width)
        screen.tap("Pause")
        assertEquals("loops while paused", 0, playing().size)
    }
}
