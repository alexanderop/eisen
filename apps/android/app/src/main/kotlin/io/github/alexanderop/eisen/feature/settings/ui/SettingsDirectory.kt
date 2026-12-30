package io.github.alexanderop.eisen.feature.settings.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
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

internal enum class SettingsEditor { LAYOUT, STEPS, WEEKLY, NUTRITION, PICTURES }

private enum class Group(val title: Int) {
    TODAY(R.string.ui_today_and_goals), TRAINING(R.string.shared_training), APP(R.string.ui_app_preferences), DATA(R.string.ui_your_data),
}

/** Search the words people use as well as the labels. Show which control matched inside a page. */
internal enum class Entry(val title: Int, private val group: Group, terms: String, vararg topics: Pair<Int, String>) {
    TODAY(R.string.shared_today, Group.TODAY, "home screen dashboard",
        R.string.shared_first_name_optional to "personalize personalise profile greeting",
        R.string.shared_morning_weigh_in to "weigh in weight scale",
        R.string.shared_today_layout to "edit choose arrange cards progress rows artwork level"),
    GOALS(R.string.ui_goals, Group.TODAY, "targets",
        R.string.shared_weekly_goals to "workouts activity active days cardio minutes sport",
        R.string.shared_daily_step_goal to "steps walking",
        R.string.shared_nutrition_goals to "food calories kcal protein carbs fat macros weight plan pace"),
    WEIGHTS(R.string.ui_weights, Group.TRAINING, "strength lifting",
        R.string.shared_unit to "units kg kilograms lb pounds",
        R.string.shared_bar_weight to "equipment barbell plates",
        R.string.shared_working_weights to "exercises increments",
        R.string.shared_track_reps_in_reserve to "rir progression"),
    REST(R.string.ui_rest_timer, Group.TRAINING, "duration",
        R.string.shared_after_a_full_set to "reps done",
        R.string.shared_after_missed_reps to "miss",
        R.string.shared_full_screen_rest_timer to "full screen",
        R.string.shared_sound_when_rest_ends to "audio alert"),
    HEART(R.string.ui_heart_rate_monitor, Group.TRAINING, "bluetooth strap sensor pulse garmin polar bpm zones"),
    VOICE(R.string.ui_timer_voice, Group.TRAINING, "intervals audio sound announcements countdown",
        R.string.shared_time_left_every to "minutes",
        R.string.ui_halfway to "half",
        R.string.ui_last_30_and_10_seconds to "final",
        R.string.ui_rounds_and_rest to "phases",
        R.string.ui_3_2_1_beeps to "beeps",
        R.string.shared_play_sample to "preview"),
    LANGUAGE(R.string.ui_language, Group.APP, "language sprache deutsch englisch german english system automatic automatisch"),
    ACCENT(R.string.ui_accent_colour, Group.APP, "color theme appearance " + Accent.entries.joinToString(" ") { it.label }),
    HAPTICS(R.string.ui_vibrate_on_taps, Group.APP, "vibration haptics feedback"),
    PICTURES(R.string.ui_food_pictures, Group.APP, "icons general food bilder lebensmittel symbole",
        R.string.shared_food_picture_style to "packs plain original classic old new brand",
        R.string.shared_missing_pictures to "copy request review"),
    ABOUT(R.string.ui_about_eisen, Group.APP, "version build check for updates github releases"),
    HEALTH(R.string.shared_health_connect, Group.DATA, "sync past workouts import food weight permissions google fit samsung health"),
    BACKUPS(R.string.ui_backups_and_reset, Group.DATA, "file back up",
        R.string.shared_save_backup to "copy export",
        R.string.shared_send_backup to "share email",
        R.string.shared_restore_backup to "import",
        R.string.shared_erase_all_data to "delete");

    private val aliases = terms.lowercase()
    private val controls = topics.toMap()

    fun match(words: List<String>, resources: android.content.res.Resources): String? {
        val keywords = "${resources.getString(group.title)} ${resources.getString(title)} $aliases".lowercase()
        val remaining = words.filterNot { it in keywords }
        if (remaining.isEmpty()) return ""
        for ((id, terms) in controls) {
            if (id == R.string.shared_food_picture_style && !BuildConfig.ORIGINAL_PACKS) continue
            val label = resources.getString(id)
            if (remaining.all { it in "$label $terms".lowercase() }) return label
        }
        return null
    }

    companion object {
        fun results(words: List<String>, resources: android.content.res.Resources) =
            entries.mapNotNull { entry -> entry.match(words, resources)?.let { entry to it } }
                .groupBy { it.first.group.title }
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
        DetailHeader(stringResource(current?.title ?: R.string.shared_settings), ::back)
        if (current != null) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = ScreenBottom)) {
                detail(current)
            }
        } else {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.ui_search_settings)) },
                leadingIcon = { Icon(Icons.Search, null) },
                trailingIcon = if (query.isEmpty()) null else {
                    { ActionIcon(Icons.Close, stringResource(R.string.shared_clear_search), onClick = { query = "" }) }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.extraLarge,
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenInset, vertical = 6.dp),
            )
            val words = remember(query) { query.lowercase().trim().split(Regex("\\s+")) }
            val resources = androidx.compose.ui.platform.LocalResources.current
            val groups = Entry.results(words, resources)
            val matches = remember(words, exercises) {
                if (query.isBlank()) emptyList() else exercises.filter { exercise ->
                    words.all { it in exercise.name.lowercase() }
                }
            }
            val listScroll = if (query.isBlank()) scroll else key(query) { rememberScrollState() }
            Column(Modifier.fillMaxWidth().verticalScroll(listScroll).padding(bottom = ScreenBottom)) {
                if (matches.isNotEmpty()) Section(stringResource(R.string.shared_working_weights)) {
                    for (exercise in matches) exerciseRow(exercise)
                }
                if (groups.isEmpty() && matches.isEmpty()) {
                    EmptyPanel(stringResource(R.string.ui_no_settings_found), stringResource(R.string.ui_try_a_different_word_like_colour_steps_or_backup)) {
                        TextButton(onClick = { query = "" }) { Text("Show all settings") }
                    }
                }
                for ((title, items) in groups) {
                    Section(stringResource(title)) {
                        items.forEachIndexed { index, (item, match) ->
                            if (index > 0) HorizontalDivider(Modifier.padding(start = 56.dp), color = EisenColors.Border)
                            row(item, match.ifEmpty { null }) {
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
