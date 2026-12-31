package io.github.alexanderop.eisen.screens

import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * The release journey (`.claude/skills/verify-eisen/release-journey`) on the JVM: the steps `eisenctl release-smoke`
 * takes on the signed APK in CI, taken here on a fresh install in bin/check. The release journey once failed only after
 * a push: on "+ Add" after the button became "+ Add food" (b67b8a9), and on "More options" after "Finish" showed on the
 * focused workout as well as on its overview (a746d00). Both fail this test now.
 *
 * The camera, photo picker, ML Kit and R8 stay with eisenctl. Like the phone, only `reach` scrolls a list.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi")
class ReleaseJourneyScreenTest {
    @get:Rule val app = EisenApp()
    private val screen get() = app.screen

    @Test fun `the release journey reaches every screen it names on a fresh install`() {
        val steps = journey()
        assertTrue("found only ${steps.size} steps in $JOURNEY", steps.size > 60)
        walk(steps)
    }

    @Test fun `the shorter way the phone takes, without the jvm steps, reaches its end too`() {
        val steps = phoneSteps(journey())
        assertTrue("found only ${steps.size} steps for the phone", steps.size > 25)
        // The emulator has five minutes in CI, at about four seconds a step.
        assertTrue("${steps.size} steps are too many for the emulator: put some between jvm begin and jvm end", steps.size <= 45)
        walk(steps)
    }

    @Test fun `the journey of the releases after b67b8a9 fails here - it tapped "+ Add"`() {
        assertFailsOnScreen("tab Food", """wait "Your first meal"""", """tap "\+ Add"""")
    }

    @Test fun `the journey before a746d00 fails here - "Finish" is on the focused workout too`() {
        assertFailsOnScreen("""wait "Start workout"""", """tap "Start workout"""", """wait "Finish"""", """tap "More options"""")
    }

    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    /** Shorter than a stall of a slow emulator, a swipe arrives without its moves and taps what it should scroll. */
    @Test fun `the phone's scroll outlasts a slow frame`() {
        val script = java.io.File("../../../.claude/skills/verify-eisen/bin/eisenctl").readText()
        val durations = Regex("input swipe 540 \\d+ 540 \\d+ (\\d+)").findAll(script).map { it.groupValues[1].toInt() }.toList()
        assertTrue("$durations", durations.size == 2 && durations.all { it >= 1_500 })
    }

    @Test fun `a control below the fold needs an explicit reach before the journey can use it`() {
        assertFailsOnScreen("""tap "Settings"""", """tap "About Eisen"""")
        take(Step(1, "", "reach", listOf("About Eisen")))
        take(Step(2, "", "wait", listOf("About Eisen")))
    }

    @Test fun `every phone block of the journey is one eisenctl has`() {
        val blocks = journey().filter { it.verb == "phone" }.map { it.args.single() }
        assertTrue("the journey has no phone block", blocks.isNotEmpty())
        val eisenctl = File("../../../.claude/skills/verify-eisen/bin/eisenctl").readText()
        for (block in blocks) assertTrue("eisenctl has no phone_$block", eisenctl.contains("\n    phone_$block() {"))
    }

    @Test fun `a step is read the way eisenctl reads it`() {
        assertEquals(listOf("""\+ Add food"""), parse(1, """tap "\+ Add food"""")!!.args)
        assertEquals(listOf("""Discard this workout\?""", "30"), parse(1, """wait "Discard this workout\\?" 30""")!!.args)
        assertEquals(listOf("a \"b\" \$c"), parse(1, """type "a \"b\" \${'$'}c"""")!!.args)
        assertEquals(null, parse(1, "  # a comment"))
        for (unsafe in listOf("""tap "${'$'}(rm -rf x)"""", "tap \"`x`\"", "tap x; rm y", "tap \"open")) {
            assertTrue(unsafe, runCatching { parse(1, unsafe) }.isFailure)
        }
    }

    private fun walk(steps: List<Step>) {
        for (step in steps) {
            try {
                take(step)
                // A phone takes a second or more for a step, and the journey relies on it: "Workout discarded" and its
                // Undo cover "New food" for six seconds. The clock moves as much here.
                screen.later(1)
            } catch (failure: Throwable) {
                throw AssertionError("release-journey:${step.line}: ${step.source}\n${failure.message}", failure)
            }
        }
    }

    private fun assertFailsOnScreen(vararg lines: String) {
        val steps = lines.mapIndexed { index, line -> requireNotNull(parse(index + 1, line)) }
        walk(steps.dropLast(1))
        val last = steps.last()
        val failure = runCatching { take(last) }.exceptionOrNull()
        assertTrue("expected ${last.source} to be unreachable, got $failure",
            failure?.message.orEmpty().contains("'${last.args.single()}' is not on screen"))
    }

    private fun take(step: Step) {
        val texts = step.args.map(::Regex)
        when (step.verb) {
            "tap" -> {
                screen.onScreen(texts.single()).performClick()
                screen.waitForIdle()
            }
            "wait" -> {
                // Open Food Facts can answer on another thread. Never scroll to satisfy a wait.
                screen.await(texts.first())
                screen.onScreen(texts.first())
            }
            "has" -> texts.forEach { screen.onScreen(it) }
            "reach" -> screen.find(texts.single())
            "tab" -> screen.tab(step.args.single())
            "back" -> screen.back()
            "type" -> screen.type(step.args.single())
            "offline" -> app.answers()
            "online" -> File(app.files, "off").deleteRecursively()
            "hide-keyboard", "shot", "phone", "jvm" -> Unit
            else -> error("no step '${step.verb}'")
        }
    }

    private class Step(val line: Int, val source: String, val verb: String, val args: List<String>)

    /** The steps eisenctl takes: none between `jvm begin` and `jvm end`. */
    private fun phoneSteps(steps: List<Step>): List<Step> {
        var jvm = false
        val phone = steps.filter { step ->
            if (step.verb != "jvm") return@filter !jvm
            val begins = when (step.args.single()) {
                "begin" -> true
                "end" -> false
                else -> error("release-journey:${step.line}: jvm begin or jvm end")
            }
            check(begins != jvm) { "release-journey:${step.line}: ${step.source} without its other half" }
            jvm = begins
            false
        }
        check(!jvm) { "release-journey: a jvm begin without a jvm end" }
        return phone
    }

    private fun journey(): List<Step> = JOURNEY.readLines().mapIndexedNotNull { index, line -> parse(index + 1, line) }

    /**
     * A line as eisenctl's `eval "set -- $line"` reads it, after the same check: words, and texts in double quotes with
     * no `$` or backquote in them. In those, a backslash before `\`, `"`, `$` or a backquote goes; before anything else
     * it stays (`\+` is the regex's).
     */
    private fun parse(number: Int, line: String): Step? {
        if (line.isBlank() || line.trimStart().startsWith("#")) return null
        require(SAFE.matches(line)) { "release-journey:$number: not a step eisenctl reads: $line" }
        val words = WORD.findAll(line).map { match ->
            match.groups[1]?.value?.let { quoted -> Regex("""\\([\\"$`])""").replace(quoted) { it.groupValues[1] } } ?: match.value
        }.toList()
        return Step(number, line, words.first(), words.drop(1))
    }

    private companion object {
        val JOURNEY = File("../../../.claude/skills/verify-eisen/release-journey")
        const val QUOTED = """"((?:[^"\\$`]|\\.)*)""""
        val SAFE = Regex("""[a-z-]+(?: +(?:$QUOTED|[A-Za-z0-9_.-]+))* *""")
        val WORD = Regex("""$QUOTED|[A-Za-z0-9_.-]+""")
    }
}
