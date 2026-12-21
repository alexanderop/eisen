package io.github.alexanderop.eisen.benchmark

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test

private const val APP = "io.github.alexanderop.eisen.performance"

private fun MacrobenchmarkScope.visit(tab: String, ready: String) {
    requireNotNull(device.wait(Until.findObject(By.text(tab)), 5_000)) { "Missing $tab" }.click()
    check(device.wait(Until.hasObject(By.text(ready)), 5_000)) { "Missing $ready" }
    val x = device.displayWidth / 2
    val height = device.displayHeight
    device.swipe(x, height * 3 / 4, x, height / 4, 25)
    device.waitForIdle()
}

class EisenProfile {
    @get:Rule val profile = BaselineProfileRule()

    @Test fun startupAndBrowsing() = profile.collect(packageName = APP) {
        pressHome()
        startActivityAndWait()
        visit("Food", "Manage")
        visit("Progress", "Overview")
        visit("Today", "Train")
    }
}

class EisenBenchmark {
    @get:Rule val benchmark = MacrobenchmarkRule()

    private fun startup(mode: CompilationMode) = benchmark.measureRepeated(
        packageName = APP,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = mode,
        startupMode = StartupMode.COLD,
        iterations = 5,
        setupBlock = { pressHome() },
    ) { startActivityAndWait() }

    @Test fun cold() = startup(CompilationMode.None())

    @Test fun profiled() = startup(CompilationMode.Partial(baselineProfileMode = BaselineProfileMode.Require))

    @Test fun browsing() = benchmark.measureRepeated(
        packageName = APP,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.None(),
        iterations = 5,
        setupBlock = { startActivityAndWait() },
    ) {
        visit("Food", "Manage")
        visit("Progress", "Overview")
        visit("Today", "Train")
    }
}
