package io.github.alexanderop.eisen.screens

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.util.SizeF
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.RemoteViews
import android.widget.TextView
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.app.elm.WellnessWidgets
import io.github.alexanderop.eisen.app.elm.WidgetContent
import io.github.alexanderop.eisen.core.Accent
import io.github.alexanderop.eisen.feature.home.platform.WellnessDestination
import io.github.alexanderop.eisen.widget.WidgetPreviews
import io.github.alexanderop.eisen.widget.wellnessViews
import io.github.alexanderop.eisen.widget.workoutViews
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Every widget at the sizes a launcher gives, in both languages and with large text: nothing is cut, squeezed out of
 * the widget or drawn over a button. The pictures land in build/widgets for a look.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w400dp-h800dp-xhdpi")
class WidgetLayoutScreenTest {
    private val sizes = listOf(
        SizeF(340f, 160f), SizeF(260f, 130f), SizeF(390f, 230f), SizeF(160f, 160f), SizeF(130f, 122f), SizeF(180f, 230f),
        SizeF(160f, 72f), SizeF(130f, 56f), SizeF(340f, 72f), SizeF(600f, 100f),
    )

    private fun context(language: String, font: Float): Context = RuntimeEnvironment.getApplication().let { app ->
        app.createConfigurationContext(Configuration(app.resources.configuration).apply {
            setLocale(Locale.forLanguageTag(language))
            fontScale = font
        })
    }

    private fun widgets(context: Context): Map<String, (SizeF) -> RemoteViews> {
        val sample = WidgetPreviews.sampleWellness(Accent.LIME)
        val over = sample.copy(
            nutrition = sample.nutrition.copy(kcal = 2540, protein = 162, proteinGoalMet = true),
            body = sample.body.copy(reached = true, percent = 100),
            week = sample.week.copy(workouts = 4),
        )
        val first = sample.copy(
            nutrition = sample.nutrition.copy(kcal = 0, protein = 0),
            body = sample.body.copy(trendKg = null, weekChangeKg = null, goalKg = null, goalDays = null, percent = null, line = emptyList()),
            week = sample.week.copy(workouts = 0, workoutGoal = 12, calorieDays = null, days = sample.week.days.map { it.copy(trained = false) }),
        )
        val noGoals = sample.copy(
            nutrition = sample.nutrition.copy(kcalGoal = null, proteinGoal = null),
            body = sample.body.copy(weekChangeKg = null, goalKg = null, goalDays = null, percent = null),
        )
        val next = WidgetPreviews.sampleWorkout(context, Accent.LIME)
        val workouts = mapOf(
            "next" to next,
            "running" to next.copy(running = true, routineId = null, logged = 8, total = 15),
            "empty" to WidgetContent(running = false, routineId = null, name = "Eisen", rows = emptyList(), logged = 0, total = 0),
            "plain" to next.copy(figure = null, accent = Accent.PINK),
        )
        fun all(state: String, facts: WellnessWidgets) = listOf(WellnessDestination.ADD_FOOD, WellnessDestination.BODY, WellnessDestination.WEEK)
            .associate { place -> "${place.name.lowercase()}-$state" to { size: SizeF -> wellnessViews(context, place, facts, size) } }
        return all("sample", sample) + all("over", over) + all("first", first) + all("no-goals", noGoals) +
            workouts.mapKeys { "workout-${it.key}" }.mapValues { (_, content) -> { size: SizeF -> workoutViews(context, content, size) } }
    }

    private fun laidOut(context: Context, views: RemoteViews, size: SizeF): View {
        val density = context.resources.displayMetrics.density
        val width = (size.width * density).roundToInt()
        val height = (size.height * density).roundToInt()
        return views.apply(context, FrameLayout(context)).apply {
            measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
            layout(0, 0, width, height)
        }
    }

    private fun shown(view: View): List<View> = when {
        view.visibility != View.VISIBLE -> emptyList()
        view is ViewGroup -> listOf(view) + (0 until view.childCount).flatMap { shown(view.getChildAt(it)) }
        else -> listOf(view)
    }

    private fun bounds(root: View, view: View) = Rect(0, 0, view.width, view.height).also { (root as ViewGroup).offsetDescendantRectToMyCoords(view, it) }

    private fun problems(root: View): List<String> {
        val views = shown(root)
        val texts = views.filterIsInstance<TextView>().filter { it.text.isNotEmpty() }
        val buttons = views.filter { it.id in setOf(R.id.widget_plus, R.id.widget_plus_end, R.id.widget_button) }
        val whole = Rect(0, 0, root.width, root.height)
        return buildList {
            for (text in texts) {
                val layout = text.layout
                if (layout == null || (0 until layout.lineCount).any { layout.getEllipsisCount(it) > 0 }) add("'${text.text}' is cut")
                if (layout != null && layout.height > text.height) add("'${text.text}' is squeezed")
                if (!whole.contains(bounds(root, text))) add("'${text.text}' leaves the widget")
                for (button in buttons) if (button !== text) {
                    // The words themselves: a line may be wider than what it says.
                    val words = bounds(root, text).apply { right = left + (0 until layout.lineCount).maxOf { layout.getLineWidth(it) }.toInt() }
                    if (Rect.intersects(words, bounds(root, button))) add("'${text.text}' runs under a button")
                }
            }
            for (button in buttons) if (!whole.contains(bounds(root, button)) || button.height < 44 * root.resources.displayMetrics.density - 1) add("a button is squeezed")
        }
    }

    @Test fun nothingIsCutAtAnySizeLanguageOrFontScale() {
        val folder = File("build/widgets").apply { deleteRecursively(); mkdirs() }
        val found = mutableListOf<String>()
        for (language in listOf("en", "de")) for (font in listOf(1f, 1.3f, 2f)) {
            val context = context(language, font)
            for ((name, build) in widgets(context)) {
                val roots = sizes.map { laidOut(context, build(it), it) }
                sizes.zip(roots).forEach { (size, root) -> problems(root).forEach { found += "$language ${font}x $name ${size.width.toInt()}x${size.height.toInt()}: $it" } }
                sheet(roots, File(folder, "$name-$language-$font.png"))
            }
        }
        assertTrue(found.joinToString("\n", "${found.size} problems\n"), found.isEmpty())
    }

    private fun sheet(roots: List<View>, file: File) {
        val gap = 20
        val rows = roots.chunked(3)
        val bitmap = Bitmap.createBitmap(rows.maxOf { row -> row.sumOf { it.width + gap } } + gap, rows.sumOf { row -> row.maxOf { it.height } + gap } + gap, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap).apply { drawColor(0xFF5B5673.toInt()) }
        var y = gap
        for (row in rows) {
            var x = gap
            for (view in row) {
                canvas.save()
                canvas.translate(x.toFloat(), y.toFloat())
                view.draw(canvas)
                canvas.restore()
                x += view.width + gap
            }
            y += row.maxOf { it.height } + gap
        }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 90, it) }
    }

    @Test fun eachSizeShowsItsOwnLayout() {
        val context = context("en", 1f)
        val build = widgets(context)
        fun view(name: String, size: SizeF) = laidOut(context, build.getValue(name)(size), size)
        fun View.says(id: Int) = findViewById<TextView>(id).text.toString()
        val full = view("add_food-sample", sizes[0])
        assertEquals("860", full.says(R.id.widget_value))
        assertEquals("112 / 160 g", full.says(R.id.widget_protein_value))
        assertEquals("Log food", full.findViewById<ImageView>(R.id.widget_plus).contentDescription)
        assertEquals("48 g protein left", view("add_food-sample", sizes[3]).says(R.id.widget_line))
        assertEquals("kcal over", view("add_food-over", sizes[6]).says(R.id.widget_label))
        assertEquals("Weigh in", view("body-first", sizes[3]).says(R.id.widget_value))
        val week = view("week-sample", sizes[0])
        assertEquals(7, week.findViewById<ViewGroup>(R.id.widget_days).childCount)
        assertEquals(4, view("week-sample", sizes[3]).findViewById<ViewGroup>(R.id.widget_segments).childCount)
        assertEquals("A goal too large to count is a bar", View.VISIBLE, view("week-first", sizes[3]).findViewById<View>(R.id.widget_bar).visibility)
        assertEquals("Start", view("workout-next", sizes[6]).says(R.id.widget_value))
        assertEquals("Resume Workout A", view("workout-running", sizes[3]).says(R.id.widget_line))
        assertEquals(View.GONE, view("workout-empty", sizes[0]).findViewById<View>(R.id.widget_button).visibility)
    }
}
