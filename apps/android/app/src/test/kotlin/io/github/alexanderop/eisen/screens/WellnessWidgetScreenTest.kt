package io.github.alexanderop.eisen.screens

import android.content.Intent
import android.widget.FrameLayout
import android.widget.TextView
import io.github.alexanderop.eisen.MainActivity
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.app.elm.wellnessWidgetContent
import io.github.alexanderop.eisen.app.runtime.Eisen
import io.github.alexanderop.eisen.feature.home.platform.WellnessDestination
import io.github.alexanderop.eisen.feature.home.platform.WellnessWidgetLaunch
import io.github.alexanderop.eisen.widget.wellnessViews
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

/** Inflate the actual RemoteViews and exercise its launcher PendingIntent through MainActivity. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WellnessWidgetScreenTest {
    @get:Rule val app = EisenApp("food")
    private val screen get() = app.screen

    private fun deliver(activity: MainActivity, intent: Intent) {
        ReflectionHelpers.callInstanceMethod<Void>(activity, "onNewIntent", ReflectionHelpers.ClassParameter.from(Intent::class.java, intent))
    }

    private fun awaitHome() {
        println("[widget test] await saved Home")
        screen.has("Today", "2,400 kcal left")
        println("[widget test] Home ready")
    }

    @Test fun caloriesWidgetOpensTodaysAddFoodAndBackKeepsTheDiary() {
        awaitHome()
        screen.runOnUiThread {
            println("[widget test] inflate calories")
            val activity = screen.activity
            val views = wellnessViews(activity, WellnessDestination.ADD_FOOD, wellnessWidgetContent(Eisen.model))
            val tile = views.apply(activity, FrameLayout(activity))
            assertEquals("2,400 kcal left", tile.findViewById<TextView>(R.id.wellness_primary).text.toString())
            assertEquals("160 g protein left", tile.findViewById<TextView>(R.id.wellness_secondary).text.toString())
            assertTrue(tile.performClick())
            val intent = shadowOf(RuntimeEnvironment.getApplication()).nextStartedActivity
            assertEquals(WellnessDestination.ADD_FOOD.action, intent.action)
            println("[widget test] deliver calories")
            deliver(activity, intent)
        }
        println("[widget test] verify add food")
        screen.has("Add food", "Search foods")
        screen.back()
        screen.has("2,400 kcal left", "Add food")
    }

    @Test fun bodyOpensExistingDestinationAndIgnoresRestoredIntents() {
        awaitHome()
        screen.runOnUiThread {
            println("[widget test] deliver body")
            val activity = screen.activity
            assertTrue(WellnessWidgetLaunch.messages(WellnessWidgetLaunch.intent(activity, WellnessDestination.BODY), restored = true).isEmpty())
            deliver(activity, WellnessWidgetLaunch.intent(activity, WellnessDestination.BODY))
        }
        println("[widget test] verify body")
        screen.has("Body", "Log weight")
    }

    @Test fun weekOpensExistingPlanner() {
        awaitHome()
        screen.runOnUiThread {
            println("[widget test] deliver week")
            val activity = screen.activity
            deliver(activity, WellnessWidgetLaunch.intent(activity, WellnessDestination.WEEK))
        }
        println("[widget test] verify week")
        screen.has("Week planner", "New plan")
    }
}
