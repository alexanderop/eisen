package io.github.alexanderop.eisen.screens

import android.content.Intent
import android.os.SystemClock
import android.widget.FrameLayout
import android.widget.TextView
import io.github.alexanderop.eisen.MainActivity
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.app.elm.HistoryView
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.Tab
import io.github.alexanderop.eisen.app.elm.TrainPage
import io.github.alexanderop.eisen.app.elm.wellnessWidgetContent
import io.github.alexanderop.eisen.app.runtime.Eisen
import io.github.alexanderop.eisen.feature.home.platform.WellnessDestination
import io.github.alexanderop.eisen.feature.home.platform.WellnessWidgetLaunch
import io.github.alexanderop.eisen.widget.wellnessViews
import java.io.File
import java.util.TimeZone
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * The real launcher RemoteViews, PendingIntent and MainActivity lifecycle, without ActivityScenario:
 * injecting a new intent into an ActivityScenario from the Compose rule can leave its lifecycle
 * monitor waiting for destruction. The existing screen journeys exercise rendering of these same
 * navigation states; check the runtime state directly at the launcher boundary.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WellnessWidgetScreenTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private var zone: TimeZone? = null

    @Before fun installFoodFixture() {
        zone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone(BERLIN))
        SystemClock.setCurrentTimeMillis(NOW)
        shadowOf(context).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        Eisen.awaitWrites()
        File("../../../.claude/skills/verify-eisen/fixtures/food.json")
            .copyTo(File(context.filesDir, "eisen.json"), overwrite = true)
        Eisen.restart(context)
    }

    @After fun restoreZone() {
        Eisen.awaitWrites()
        TimeZone.setDefault(zone)
    }

    @Test fun caloriesWidgetOpensTodaysAddFoodAndBackKeepsTheDiary() {
        val views = wellnessViews(context, WellnessDestination.ADD_FOOD, wellnessWidgetContent(Eisen.model))
        val tile = views.apply(context, FrameLayout(context))
        assertEquals("2,400 kcal left", tile.findViewById<TextView>(R.id.wellness_primary).text.toString())
        assertEquals("160 g protein left", tile.findViewById<TextView>(R.id.wellness_secondary).text.toString())
        assertTrue(tile.performClick())
        val intent = shadowOf(context).nextStartedActivity
        assertEquals(WellnessDestination.ADD_FOOD.action, intent.action)
        val diary = Eisen.model.state.foodLog
        val controller = Robolectric.buildActivity(MainActivity::class.java, intent).create()
        try {
            assertEquals(Tab.FOOD, Eisen.model.nav.tab)
            assertNotNull(Eisen.model.food.add)
            assertEquals(diary, Eisen.model.state.foodLog)
            Eisen.dispatch(Msg.Nav.Back)
            assertNull(Eisen.model.food.add)
            assertEquals(Tab.FOOD, Eisen.model.nav.tab)
            assertEquals(diary, Eisen.model.state.foodLog)
        } finally {
            controller.destroy()
        }
    }

    @Test fun bodyAndWeekOpenExistingDestinationsAndIgnoreRestoredIntents() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).create()
        try {
            val body = WellnessWidgetLaunch.intent(context, WellnessDestination.BODY)
            assertTrue(WellnessWidgetLaunch.messages(Intent(body), restored = true).isEmpty())
            controller.newIntent(body)
            assertEquals(Tab.HISTORY, Eisen.model.nav.tab)
            assertEquals(HistoryView.WEIGHT, Eisen.model.nav.history)
            controller.newIntent(WellnessWidgetLaunch.intent(context, WellnessDestination.WEEK))
            assertEquals(Tab.WORKOUTS, Eisen.model.nav.tab)
            assertEquals(TrainPage.PLAN, Eisen.model.nav.trainPage)
        } finally {
            controller.destroy()
        }
    }
}
