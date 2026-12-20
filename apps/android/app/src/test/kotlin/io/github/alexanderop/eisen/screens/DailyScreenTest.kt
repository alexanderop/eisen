package io.github.alexanderop.eisen.screens

import android.os.SystemClock
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Daily foods on the `food` fixture: an entry made a daily, the next morning planned and then logged by itself at its time
 * while the app shows, the morning after skipped, the skip undone and ticked, and a restart that logs nothing twice. The
 * clock jumps a day with [SystemClock.setCurrentTimeMillis] and a restart, as a phone left alone overnight.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DailyScreenTest {
    @get:Rule val app = EisenApp("food")
    private val screen get() = app.screen

    private val day = 24 * 60 * 60 * 1000L

    /** The name and day of everything logged. */
    private fun bananas() = savedRows("foodLog", "name", "day")

    @Test fun `a food eaten every day logs itself at its time, and is ticked or skipped before it`() {
        screen.tab("Food")
        screen.tap("+ Add food")
        screen.tap("Put Banana on the plate")
        screen.tap("Log 1 food · 105 kcal")
        screen.tap("Banana, 118 g, 105 kcal")
        screen.tap("Schedule this food…")
        screen.has("Save schedule", "Automatically", "Ask me")
        screen.has("From tomorrow · Confirmation required")
        screen.tap("Automatically")
        screen.tap("Save schedule")
        screen.has("Schedules", "08:00 · Weekdays · logs itself")
        screen.tap("Close")
        screen.tap("Manage")
        screen.has("1 active")
        screen.tap("Close")
        assertEquals(json("""[["Banana", 480, true]]"""), savedRows("dailies", "name", "minute", "auto"))
        // Made of what was eaten today: today counts, nothing is planned or logged twice.
        screen.gone("Log Banana now")
        assertEquals(json("""[["Banana", "2026-11-25"]]"""), bananas())

        // The next morning, two minutes before its time: planned, not counted. Then its time comes while the app shows.
        SystemClock.setCurrentTimeMillis(NOW + day - 7_320_000)
        app.restart()
        screen.tab("Food")
        screen.has("Banana, 08:00 · Automatic, 105 kcal, not counted yet", "Log Banana now", "Skip Banana today")
        screen.later(150)
        screen.gone("Log Banana now")
        screen.has("08:00 · Daily · 1 g protein")
        assertEquals(json("""[["Banana", "2026-11-25"], ["Banana", "2026-11-26"]]"""), bananas())
        // Dated at its time, 08:00, and marked as the daily's.
        assertEquals(json("${NOW + day - 7_200_000}"), saved("foodLog.1.at"))
        assertEquals(saved("dailies.0.id"), saved("foodLog.1.daily"))

        // The morning after: skipped, the skip undone, then ticked early. A restart logs nothing twice.
        SystemClock.setCurrentTimeMillis(NOW + 2 * day - 10_800_000)
        app.restart()
        screen.tab("Food")
        screen.tap("Skip Banana today")
        screen.has("Skipped Banana today")
        screen.gone("Log Banana now")
        screen.tap("Undo")
        screen.tap("Log Banana now")
        screen.gone("Log Banana now")
        assertEquals(json("""[["Banana", "2026-11-25"], ["Banana", "2026-11-26"], ["Banana", "2026-11-27"]]"""), bananas())
        SystemClock.setCurrentTimeMillis(NOW + 2 * day + 3_600_000)
        app.restart()
        screen.tab("Food")
        assertEquals(json("""[["Banana", "2026-11-25"], ["Banana", "2026-11-26"], ["Banana", "2026-11-27"]]"""), bananas())
    }

    @Test fun `a daily switched off logs nothing, and one that asks first waits to be ticked`() {
        screen.tab("Food")
        screen.tap("+ Add food")
        screen.tap("Put Banana on the plate")
        screen.tap("Log 1 food · 105 kcal")
        screen.tap("Banana, 118 g, 105 kcal")
        screen.tap("Schedule this food…")
        screen.tap("Ask me")
        screen.tap("Save schedule")
        screen.has("08:00 · Weekdays · asks first")
        screen.tap("Close")
        SystemClock.setCurrentTimeMillis(NOW + day + 3_600_000)
        app.restart()
        screen.tab("Food")
        // Past its time and still waiting: it asks first. Undo restores the pending schedule.
        screen.tap("Log Banana now")
        screen.has("Logged Banana")
        screen.tap("Undo")
        assertEquals(json("""[["Banana", "2026-11-25"]]"""), bananas())
        screen.has("Banana, 08:00 · Awaiting you, 105 kcal, not counted yet")
        screen.tap("Manage")
        screen.tap("Schedules")
        screen.tap("Banana on")
        screen.tap("Close")
        screen.gone("Log Banana now")
        screen.tap("Manage")
        screen.has("Plan food for specific days")
        assertEquals(json("""[["Banana", "2026-11-25"]]"""), bananas())
    }

    @Test fun `the weekdays shortcut restores the five weekdays and the time opens a clock`() {
        screen.tab("Food")
        screen.tap("+ Add food")
        screen.tap("Put Banana on the plate")
        screen.tap("Log 1 food · 105 kcal")
        screen.tap("Banana, 118 g, 105 kcal")
        screen.tap("Schedule this food…")
        screen.has("Weekdays", "Time 08:00")
        // The weekend on: the line above the days says what is left.
        screen.tap("Sat")
        screen.tap("Sun")
        screen.has("Every day")
        screen.tap("Weekdays")
        screen.has("Weekdays · 08:00")
        screen.tap("Sat")
        screen.tap("Sun")
        screen.has("Every day · 08:00")
        // The clock opens over the sheet; set without a change, the time stays.
        screen.tap("Time 08:00")
        screen.has("Set time", "Cancel")
        screen.tap("Set time")
        screen.gone("Set time")
        screen.tap("Save schedule")
        screen.has("08:00 · Every day · asks first")
        assertEquals(json("""[[[1, 2, 3, 4, 5, 6, 7], 480]]"""), savedRows("dailies", "days", "minute"))
    }
}
