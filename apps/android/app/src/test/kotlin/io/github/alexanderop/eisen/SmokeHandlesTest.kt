package io.github.alexanderop.eisen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * The release journey (`eisenctl release-smoke`) runs only in CI, on the signed APK, after a push. It finds what to tap
 * and wait for by its whole text, so a button renamed in the app breaks it there and nowhere sooner: "+ Add" became
 * "+ Add food" in b67b8a9 and every release failed at `tap \+ Add` for three pushes. This holds each of its texts against
 * the app's strings, in `bin/check`, before the push. The steps of its journey file also run as a screen test
 * (`ReleaseJourneyScreenTest`); this is what still holds the steps only a phone takes, eisenctl's `phone_<block>`s.
 */
class SmokeHandlesTest {

    private val eisenctl = File("../../../.claude/skills/verify-eisen/bin/eisenctl")
    private val journey = File("../../../.claude/skills/verify-eisen/release-journey")
    private val sources = File("src/main/kotlin").walkTopDown().filter { it.extension == "kt" }.toList()

    /** Texts of the journey that are not a string of the app, with the reason. A stale entry fails the test too. */
    private val notAppStrings = mapOf(
        "Photo taken on .*" to "Android's photo picker names the photo, not the app",
        "serving 50 g" to "the label's form puts the field's name and its value together in Compose",
    )

    /** `${...}` (one level of braces inside) and `$name`: what a Kotlin string fills in at run time. */
    private val template = Regex("""\$\{(?:[^{}]|\{[^{}]*\})*\}|\$[A-Za-z_][\w.]*""")
    private val literal = Regex(""""((?:[^"\\]|\\.)*)"""")

    /**
     * Every string of the app as a pattern: its filled-in parts match anything. A string that is nearly all filled in
     * ("+$x", "${n}d") would match any text, so it counts only with a fixed part of five characters or more.
     */
    private val appStrings: List<Regex> = sources.flatMap { file ->
        file.readLines().flatMap { line ->
            literal.findAll(template.replace(line, "\u0000")).mapNotNull { match ->
                val parts = match.groupValues[1].split('\u0000')
                if (match.groupValues[1].isEmpty() || (parts.size > 1 && parts.maxOf { it.length } < 5)) null
                else Regex(parts.joinToString(".*") { Regex.escape(it) }, RegexOption.DOT_MATCHES_ALL)
            }.toList()
        }
    }

    /** The texts `release-smoke` taps, waits for and expects, in eisenctl and in its journey, as written (regexes). */
    private fun handles(): Set<String> {
        val text = eisenctl.readText()
        val start = text.indexOf("\n  release-smoke)")
        assertTrue("no release-smoke in $eisenctl", start >= 0)
        val end = Regex("""\n  [a-z][a-z-]*\)\n""").find(text, start + 20)?.range?.first ?: text.length
        val body = text.substring(start, end)
        val steps = journey.readLines().joinToString("\n") { line -> line.replace(Regex("""^(tap|wait|has|reach) """), "go $1 ") }
        return Regex("""go (?:tap|wait|has|visible|reach) ((?:"(?:[^"\\]|\\.)*"\s*)+)""").findAll("$body\n$steps")
            .flatMap { call -> literal.findAll(call.groupValues[1]).map { it.groupValues[1] } }
            .filterNot { it.startsWith("$") }
            .toSet()
    }

    /** eisenctl's handle as a sample text: `\+` and `\\+` are a plus, `.*` some text. */
    private fun sample(handle: String): String = handle.replace(Regex("""\\+([+?()])"""), "$1").replace(".*", "7")

    private fun labels(directory: String): Map<String, String> {
        val parser = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        val strings = parser.parse(File("src/main/res/$directory/interface.xml")).getElementsByTagName("string")
        return (0 until strings.length).associate { index ->
            val node = strings.item(index)
            node.attributes.getNamedItem("name").nodeValue to node.textContent.trim('"').replace("\\'", "'")
        }
    }

    private val english = labels("values")

    private fun known(handle: String): Boolean = sample(handle).let { text ->
        text in english.values || appStrings.any { it.matches(text) }
    }

    @Test fun `German interface has the same messages and format arguments as English`() {
        val german = labels("values-de")
        assertEquals(english.keys, german.keys)
        val argument = Regex("""%[0-9]+[$][a-zA-Z]""")
        fun arguments(text: String) = argument.findAll(text).map { it.value }.sorted().toList()
        english.forEach { (key, text) ->
            assertTrue(key, german.getValue(key).isNotBlank())
            assertEquals(key, arguments(text), arguments(german.getValue(key)))
        }
    }

    @Test fun `every text the release journey looks for is a string of the app`() {
        val handles = handles()
        assertTrue("found only ${handles.size} texts in release-smoke", handles.size > 30)
        val missing = handles.filterNot { known(it) || it in notAppStrings }
        assertEquals(
            "release-smoke looks for texts the app does not have (renamed? fix the journey in eisenctl):\n${missing.joinToString("\n")}\n",
            emptyList<String>(), missing,
        )
        val stale = notAppStrings.keys.filter { it !in handles || known(it) }
        assertEquals("these exceptions are no longer needed, remove them: $stale", emptyList<String>(), stale)
    }

    @Test fun `a renamed button is caught, and a nearly empty string matches nothing`() {
        // The plus is now a decorative icon beside the label.
        assertTrue(!known("""\+ Add"""))
        assertTrue(!known("""\+ Add food"""))
        assertTrue(known("Add food"))
        assertTrue(!known("Frobnicate"))
    }
}
