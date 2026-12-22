package io.github.alexanderop.eisen.feature.settings.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.BuildConfig
import io.github.alexanderop.eisen.core.Accent
import io.github.alexanderop.eisen.core.Exercise
import io.github.alexanderop.eisen.core.ui.*

internal enum class SettingsEditor { LAYOUT, STEPS, WEEKLY, NUTRITION, PICTURES, PICTURE_STYLE }

private enum class Group(val title: String) {
    TODAY("Today and goals"), TRAINING("Training"), APP("App preferences"), DATA("Your data"),
}

/** Search the words people use as well as the labels. Show which control matched inside a page. */
internal enum class Entry(val title: String, private val group: Group, terms: String, vararg topics: Pair<String, String>) {
    PERSONAL("Personalise Today", Group.TODAY, "personalize profile first name greeting morning weigh-in weigh in home"),
    LAYOUT("Today layout", Group.TODAY, "edit home screen dashboard choose arrange cards progress rows artwork level"),
    GOALS("Goals", Group.TODAY, "targets",
        "Weekly goals" to "workouts activity active days cardio minutes sport",
        "Daily step goal" to "steps walking",
        "Nutrition goals" to "food calories kcal protein carbs fat macros weight plan pace"),
    WEIGHTS("Weights", Group.TRAINING, "strength lifting",
        "Unit" to "units kg kilograms lb pounds",
        "Bar weight" to "equipment barbell plates",
        "Working weights" to "exercises increments",
        "Track reps in reserve" to "rir progression"),
    REST("Rest timer", Group.TRAINING, "duration",
        "After a full set" to "reps done",
        "After missed reps" to "miss",
        "Full-screen rest timer" to "full screen",
        "Sound when rest ends" to "audio alert"),
    HEART("Heart rate monitor", Group.TRAINING, "bluetooth strap sensor pulse garmin polar bpm zones"),
    VOICE("Timer voice", Group.TRAINING, "intervals audio sound announcements countdown",
        "Time left, every" to "minutes",
        "Halfway" to "half",
        "Last 30 and 10 seconds" to "final",
        "Rounds and rest" to "phases",
        "3-2-1 beeps" to "beeps",
        "Play sample" to "preview"),
    ACCENT("Accent colour", Group.APP, "color theme appearance " + Accent.entries.joinToString(" ") { it.label }),
    HAPTICS("Vibrate on taps", Group.APP, "vibration haptics feedback"),
    PICTURES("Food pictures", Group.APP, "icons missing general request copy food bilder lebensmittel symbole"),
    PICTURE_STYLE("Food picture style", Group.APP, "icons packs plain original classic old new brand bilder symbole"),
    ABOUT("About Eisen", Group.APP, "version build check for updates github releases"),
    HEALTH("Health Connect", Group.DATA, "sync past workouts import food weight permissions google fit samsung health"),
    BACKUPS("Backups and reset", Group.DATA, "file back up",
        "Save backup" to "copy export",
        "Send backup" to "share email",
        "Restore backup" to "import",
        "Erase all data" to "delete");

    private val keywords = "${group.title} $title $terms".lowercase()
    private val controls = topics.associate { (label, aliases) -> label to "$label $aliases".lowercase() }

    fun match(words: List<String>): String? {
        val remaining = words.filterNot { it in keywords }
        if (remaining.isEmpty()) return null
        return controls.entries.firstOrNull { (_, text) -> remaining.all { it in text } }?.key
    }

    companion object {
        fun results(words: List<String>): Map<String, List<Entry>> =
            entries.filter { entry -> (entry != PICTURE_STYLE || BuildConfig.ORIGINAL_PACKS) && (words.all { it in entry.keywords } || entry.match(words) != null) }
                .groupBy { it.group.title }
    }
}

@Composable
internal fun SettingsDirectory(
    onExit: () -> Unit,
    exercises: List<Exercise>,
    exerciseRow: @Composable (Exercise) -> Unit,
    row: @Composable (Entry, match: String?, open: () -> Unit) -> Unit,
    detail: @Composable (Entry) -> Unit,
) {
    var page by rememberSaveable { mutableStateOf<Entry?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    val scroll = rememberScrollState()
    val focus = LocalFocusManager.current
    fun back() {
        focus.clearFocus()
        when {
            page != null -> page = null
            query.isNotEmpty() -> query = ""
            else -> onExit()
        }
    }
    BackHandler(enabled = page != null || query.isNotEmpty(), onBack = ::back)
    Column(Modifier.fillMaxSize().keyboardPadding()) {
        val current = page
        DetailHeader(current?.title ?: "Settings", ::back)
        if (current != null) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = ScreenBottom)) {
                detail(current)
            }
        } else {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search settings") },
                leadingIcon = { Icon(Icons.Search, null) },
                trailingIcon = if (query.isEmpty()) null else {
                    { ActionIcon(Icons.Close, "Clear search", onClick = { query = "" }) }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.extraLarge,
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenInset, vertical = 6.dp),
            )
            val words = remember(query) { query.lowercase().trim().split(Regex("\\s+")) }
            val groups = remember(words) { Entry.results(words) }
            val matches = remember(words, exercises) {
                if (query.isBlank()) emptyList() else exercises.filter { exercise ->
                    words.all { it in exercise.name.lowercase() }
                }
            }
            val listScroll = if (query.isBlank()) scroll else key(query) { rememberScrollState() }
            Column(Modifier.fillMaxWidth().verticalScroll(listScroll).padding(bottom = ScreenBottom)) {
                if (matches.isNotEmpty()) Section("Working weights") {
                    for (exercise in matches) exerciseRow(exercise)
                }
                if (groups.isEmpty() && matches.isEmpty()) {
                    EmptyPanel("No settings found", "Try a different word, like colour, steps or backup.") {
                        TextButton(onClick = { query = "" }) { Text("Show all settings") }
                    }
                }
                for ((title, items) in groups) {
                    Section(title) {
                        items.forEachIndexed { index, item ->
                            if (index > 0) HorizontalDivider(Modifier.padding(start = 56.dp), color = EisenColors.Border)
                            row(item, item.match(words)) {
                                focus.clearFocus()
                                page = item
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun Section(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = ScreenInset).padding(top = 16.dp)) {
        if (title != null) {
            Text(
                title, Modifier.padding(start = 4.dp, bottom = 8.dp).semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
        }
        EisenCard(Modifier.fillMaxWidth(), content = content)
    }
}
