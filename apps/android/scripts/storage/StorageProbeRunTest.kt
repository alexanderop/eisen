package io.github.alexanderop.eisen.app.runtime

import android.app.Application
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class StorageProbeRunTest {
    @Test
    fun probeRunsAndEveryCheckPasses() {
        val lines = mutableListOf<String>()
        val root = File(System.getProperty("java.io.tmpdir"), "eisen-probe-test-${System.nanoTime()}")
        val ok = storageProbe(root, repetitions = 5, warmup = 1, header = "device jvm") { lines += it; println("EisenStorage: $it") }
        assertTrue(lines.filter { "ok=false" in it }.joinToString("\n"), ok)
        assertTrue(!root.exists())
    }

    @Test
    fun entryPointsCompileAgainstContext() {
        val context = RuntimeEnvironment.getApplication()
        runStorageProbe(context, repetitions = 2, warmup = 0)?.join()
        seedStorageProbeState(context, large = false).join()
        assertTrue(File(context.filesDir, "eisen.json").length() > 0)
    }
}
