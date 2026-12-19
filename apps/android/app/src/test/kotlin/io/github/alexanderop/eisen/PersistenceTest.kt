package io.github.alexanderop.eisen

import android.app.Application
import android.os.Looper
import io.github.alexanderop.eisen.app.elm.Cmd
import io.github.alexanderop.eisen.app.elm.WorkoutEvent
import io.github.alexanderop.eisen.app.runtime.LocalFiles
import io.github.alexanderop.eisen.app.runtime.Persistence
import io.github.alexanderop.eisen.app.runtime.StorageStatus
import io.github.alexanderop.eisen.feature.food.quickPlateItem
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

/** Use the real writer without starting Eisen's own writer or a screen. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
@LooperMode(LooperMode.Mode.PAUSED)
class PersistenceTest {
    private val app = RuntimeEnvironment.getApplication()
    private val disk = LocalFiles(app.filesDir)
    private val writer = Persistence(app)
    private val acknowledgements = mutableListOf<String>()

    @After fun close() = writer.close()

    private fun finishWrites() {
        writer.drain()
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test fun `a late success cannot acknowledge a failed set or lose it on retry`() {
        val start = started()
        val logged = start.send(WorkoutEvent.TapSet(0, 0))
        writer.save(start.cmds) { acknowledgements += "start" }
        // Complete the first write, but leave its success queued on the main thread.
        writer.drain()
        assertEquals(start.state, disk.state())

        val blocker = app.filesDir.resolve("eisen.json.tmp")
        check(blocker.mkdir())
        writer.save(logged.cmds) { acknowledgements += "set" }
        finishWrites()
        assertEquals(StorageStatus.WRITE_FAILED, writer.status)
        assertTrue(acknowledgements.isEmpty())
        assertEquals(start.state, disk.state())

        check(blocker.delete())
        writer.retry()
        finishWrites()
        assertEquals(StorageStatus.SAVED, writer.status)
        assertEquals(logged.state, disk.state())
        assertEquals(listOf("set"), acknowledgements)
    }

    @Test fun `a later workout save also commits the plate still waiting to be saved`() {
        val plate = listOf(quickPlateItem(230, 15, "Toast", "slice"))
        val blocker = app.filesDir.resolve("plate.json.tmp")
        check(blocker.mkdir())
        writer.save(listOf(Cmd.SavePlate(plate))) { acknowledgements += "plate" }
        finishWrites()
        assertEquals(StorageStatus.WRITE_FAILED, writer.status)
        assertTrue(disk.plate().isEmpty())

        check(blocker.delete())
        val start = started()
        writer.save(start.cmds) { acknowledgements += "start" }
        finishWrites()
        assertEquals(StorageStatus.SAVED, writer.status)
        assertEquals(start.state, disk.state())
        assertEquals(plate, disk.plate())
        assertEquals(listOf("start"), acknowledgements)
    }
}
