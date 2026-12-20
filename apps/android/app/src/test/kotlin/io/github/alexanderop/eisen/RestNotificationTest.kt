package io.github.alexanderop.eisen

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import io.github.alexanderop.eisen.app.elm.RestOver
import io.github.alexanderop.eisen.feature.workout.platform.RestSystem
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class RestNotificationTest {
    @Test fun `restoring the same completion updates one notification without alerting again`() {
        val app = RuntimeEnvironment.getApplication()
        val manager = app.getSystemService(NotificationManager::class.java)
        val over = RestOver("Rest is over", "Start your next set.", 1_000L)
        RestSystem.init(app)
        RestSystem.showOver(over)
        RestSystem.showOver(over)
        val notification = manager.activeNotifications.single().notification
        assertTrue(notification.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0)
    }
}
