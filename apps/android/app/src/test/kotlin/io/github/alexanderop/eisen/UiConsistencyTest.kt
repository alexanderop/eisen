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
        check("""\bProgressTrack\s*\([^\n]*?,\s*(?:color\s*=\s*)?EisenColors\.Primary\b""",
            "Action accent on a progress track", "the neutral ProgressTrack default", "color-and-emphasis")
        if (!path.startsWith("core/ui/"))
            check("""\b\w*Icon(?:Toggle)?Button\s*\(""",
                "Raw icon button without a long-press name", "ActionIcon", "icons-and-labels")
        if (path == "feature/shell/ui/QuickActions.kt")
            check("""\bAction\s*\(\s*Icons\.Plus\b""",
                "Generic plus inside Quick actions", "an icon for the destination or action", "icons-and-labels")
        if (path == "feature/food/ui/AddScreen.kt")
            check("""\b(?:Action)?Icon\s*\(\s*(?:DishIcon|ScanIcon|LabelIcon)\b""",
                "Unlabelled capture shortcut", "Capture with a visible label", "choose-a-food-source")
        if (path != "core/ui/Reorder.kt") {
            Regex("""\bCustomAccessibilityAction\s*\(\s*"Move (up|down|earlier|later)" """.trim()).findAll(source).forEach {
                if (stripped[it.range.first] == 'C') {
                    val line = source.take(it.range.first).count { c -> c == '\n' } + 1
                    add("$path:$line Duplicated move action. Use moveActions (apps/android/DESIGN.md#reorder-a-list)")
                }
            }
        }
        if (path != "core/ui/TimeButton.kt")
            check("""\b(?:(?:TimePicker(?:Dialog)?|TimeInput)\s*\(|(?:remember)?TimePickerState\b)""",
                "Raw clock picker", "TimeButton", "start-times")
        if (path != "core/ui/DayPicker.kt")
            check("""\b(?:DatePicker(?:Dialog)?\s*\(|(?:remember)?DatePickerState\b)""",
                "Raw date picker", "DayPickerDialog", "historical-dates")
        // A named setting elsewhere (for example an export preference) is unrelated to the Material clock.
        Regex("""\b(?:remember)?TimePickerState\s*\(""").findAll(code).forEach { call ->
            var depth = 1
            var start = call.range.last + 1
            var position = 0
            for (i in start until code.length) {
                when (code[i]) {
                    '(' -> depth++
                    ')' -> depth--
                }
                if (depth == 0 || depth == 1 && code[i] == ',') {
                    val arg = code.substring(start, i).trim()
                    if (arg.matches(Regex("""is24Hour\s*=\s*(true|false)""")) ||
                        position == 2 && arg in setOf("true", "false")) {
                        val line = code.take(code.indexOf(arg, start)).count { it == '\n' } + 1
                        add("$path:$line Forced clock format. Use TimeButton with the phone preference (apps/android/DESIGN.md#start-times)")
                    }
                    if (depth == 0) break
                    start = i + 1
                    position++
                }
            }
        }
    }

    @Test fun sharedLabelsUseResourcesInTextButtonsAndIcons() {
        val shared = labels("values", "shared").entries.associate { it.value to it.key }
        val literal = Regex("""\b(?:Text|PrimaryButton|SecondaryButton|ScreenTitle|DetailHeader|ActionIcon|Icon)\(\s*(?:[\w.]+,\s*)?"([^"\n]+)"\s*[,)]""")
        val problems = root.walk().filter { it.extension == "kt" }.flatMap { file ->
            val source = file.readText()
            literal.findAll(source).mapNotNull { match ->
                val key = shared[match.groupValues[1]] ?: return@mapNotNull null
                val line = source.take(match.range.first).count { it == '\n' } + 1
                "${file.relativeTo(root)}:$line Use stringResource(R.string.$key) for this shared label."
            }
        }.toList()
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    @Test fun sharedPickersOwnMaterialStateAndControls() {
        val files = root.walk().filter { it.extension == "kt" }.toList()
        assertTrue(files.isNotEmpty())
        val failures = files.flatMap { violations(it.relativeTo(root).invariantSeparatorsPath, it.readText()) }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test fun iconRulesDistinguishTheLauncherFromItsChoices() {
        val quick = "feature/shell/ui/QuickActions.kt"
        assertTrue(violations(quick, "Icon(Icons.Plus, description)").isEmpty())
        assertTrue("destination" in violations(quick, "Action(Icons.Plus, label)").single())
        val food = "feature/food/ui/AddScreen.kt"
        assertTrue(violations(food, "Capture(LabelIcon, title, action)").isEmpty())
        assertTrue("visible label" in violations(food, "Icon(LabelIcon, description)").single())
    }

    @Test fun everyBareIconCanShowItsName() {
        val path = "feature/Sample.kt"
        for (raw in listOf("IconButton(close) {}", "FilledTonalIconButton(onClick = close) {}", "IconToggleButton(on, set) {}"))
            assertTrue(raw, "ActionIcon" in violations(path, raw).single())
        assertTrue(violations(path, "ActionIcon(Icons.Close, name, onClick = close)").isEmpty())
        assertTrue(violations("core/ui/ActionIcon.kt", "IconButton(close) {}").isEmpty())
    }

    @Test fun neutralProgressKeepsTheAccentForActions() {
        assertTrue(violations("feature/Example.kt", "ProgressTrack(fraction, animate = false)").isEmpty())
        assertTrue("neutral" in violations("feature/Example.kt", "ProgressTrack(fraction, EisenColors.Primary)").single())
    }

    @Test fun clockRulesStayWithThePicker() {
        val path = "core/ui/TimeButton.kt"
        assertTrue(violations("feature/Export.kt", "val is24Hour = true").isEmpty())
        val forced = "rememberTimePickerState(hour(), minute(),\n    true)"
        assertTrue("TimeButton.kt:2" in violations(path, forced).single())
        assertEquals(1, violations("feature/Sample.kt", "TimePickerDialog(onDismissRequest = {})").size)
        assertEquals(1, violations("feature/Sample.kt", "val picker: DatePickerState").size)
        assertTrue(violations(path, "TimeInput(state)\nTimePicker(state)").isEmpty())
        assertTrue(violations("core/ui/DayPicker.kt", "DatePicker(state)").isEmpty())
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
