package io.github.alexanderop.eisen

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class UiConsistencyTest {
    private val root = File("src/main/kotlin/io/github/alexanderop/eisen")

    private fun violations(path: String, source: String): List<String> = buildList {
        val stripped = Regex("""(?s)/\*.*?\*/|//[^\n]*|"[^"\n]*"""").replace(source) {
            it.value.map { c -> if (c == '\n') c else ' ' }.joinToString("")
        }
        // Preserve line numbers and resolve Material aliases before matching calls.
        val aliases = Regex("""(?m)^import androidx\.compose\.material3\.(\w+) as (\w+)$""")
            .findAll(stripped).associate { it.groupValues[2] to it.groupValues[1] }
        val code = if (aliases.isEmpty()) stripped else Regex("""\b\w+\b""").replace(stripped) { aliases[it.value] ?: it.value }
        fun check(pattern: String, reason: String, replacement: String, section: String) {
            Regex(pattern).findAll(code).forEach {
                val line = code.take(it.range.first).count { c -> c == '\n' } + 1
                add("$path:$line $reason. Use $replacement (apps/android/DESIGN.md#$section)")
            }
        }
        if (path != "core/ui/Reorder.kt") {
            Regex("""\bCustomAccessibilityAction\s*\(\s*"Move (up|down|earlier|later)" """.trim()).findAll(source).forEach {
                if (stripped[it.range.first] == 'C') {
                    val line = source.take(it.range.first).count { c -> c == '\n' } + 1
                    add("$path:$line Duplicated move action. Use moveActions (apps/android/DESIGN.md#reorder-a-list)")
                }
            }
        }
        if (path != "core/ui/TimeButton.kt")
            check("""\b(?:TimePicker|TimeInput|(?:remember)?TimePickerState)\s*\(""",
                "Raw clock picker", "TimeButton", "start-times")
        if (path != "core/ui/DayPicker.kt")
            check("""\b(?:DatePicker(?:Dialog)?|(?:remember)?DatePickerState)\s*\(""",
                "Raw date picker", "DayPickerDialog", "historical-dates")
        check("""\bis24Hour\s*=\s*(?:true|false)\b|\b(?:remember)?TimePickerState\s*\([^,()]*,[^,()]*,\s*(?:true|false)\b""",
            "Forced clock format", "TimeButton with the phone preference", "start-times")
    }

    @Test fun sharedPickersOwnMaterialStateAndControls() {
        val files = root.walk().filter { it.extension == "kt" }.toList()
        assertTrue(files.isNotEmpty())
        val failures = files.flatMap { violations(it.relativeTo(root).invariantSeparatorsPath, it.readText()) }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test fun diagnosticsPointToTheCallAndItsReplacement() {
        val errors = violations("feature/Sample.kt", "// TimePicker()\nDatePicker(state)\nrememberTimePickerState(8, 0, true)\nTimeInput(state)")
        assertEquals(4, errors.size)
        assertTrue("moveActions" in violations("List.kt", "CustomAccessibilityAction(\"Move later\") {}").single())
        val alias = "import androidx.compose.material3.DatePicker as Calendar\nCalendar(state)"
        assertTrue("Sample.kt:2" in violations("Sample.kt", alias).single())
        assertTrue(errors.any { "Sample.kt:2" in it && "DayPickerDialog" in it && "#historical-dates" in it })
        assertTrue(errors.any { "Sample.kt:3" in it && "TimeButton" in it && "#start-times" in it })
        assertEquals(1, violations("core/ui/TimeButton.kt", "rememberTimePickerState(is24Hour = false)").size)
        assertTrue(violations("feature/Export.kt", "formatClock(seconds)\nformat(\"HH:mm\")").isEmpty())
    }
}
