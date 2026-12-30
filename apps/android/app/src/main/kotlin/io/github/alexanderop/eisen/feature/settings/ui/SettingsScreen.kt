package io.github.alexanderop.eisen.feature.settings.ui

import androidx.compose.ui.platform.LocalWindowInfo
import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import io.github.alexanderop.eisen.app.elm.HealthAvailability
import io.github.alexanderop.eisen.core.ui.ActionIcon
import io.github.alexanderop.eisen.core.ui.largeText
import io.github.alexanderop.eisen.feature.workout.MAX_REST_SECONDS
import io.github.alexanderop.eisen.feature.workout.MAX_BAR
import io.github.alexanderop.eisen.feature.workout.MAX_INCREMENT
import io.github.alexanderop.eisen.core.MAX_WEIGHT
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import io.github.alexanderop.eisen.core.Accent
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.BuildConfig
import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.core.Exercise
import io.github.alexanderop.eisen.feature.workout.ExerciseProgress
import io.github.alexanderop.eisen.feature.workout.RIR_BOOST_FROM
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.app.elm.WorkoutEvent
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.backupFileName
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.app.elm.findExercise
import io.github.alexanderop.eisen.app.elm.progressOf
import io.github.alexanderop.eisen.app.elm.settings
import io.github.alexanderop.eisen.app.elm.workoutRunning
import io.github.alexanderop.eisen.core.incrementStep
import io.github.alexanderop.eisen.core.stepFor
import io.github.alexanderop.eisen.core.typedIncrementSnap
import io.github.alexanderop.eisen.core.typedWeightSnap
import io.github.alexanderop.eisen.core.unitDefaults
import io.github.alexanderop.eisen.feature.health.ui.HealthConnectRows
import io.github.alexanderop.eisen.core.ui.ADDED_WEIGHT_HINT
import io.github.alexanderop.eisen.core.ui.AddedWeightStepper
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.ExerciseTile
import io.github.alexanderop.eisen.core.ui.Haptic
import io.github.alexanderop.eisen.core.ui.Icons
import io.github.alexanderop.eisen.core.ui.IntStepper
import io.github.alexanderop.eisen.core.ui.Stepper
import io.github.alexanderop.eisen.core.ui.fmt
import io.github.alexanderop.eisen.core.ui.fmtLoad
import io.github.alexanderop.eisen.core.ui.formatClock
import io.github.alexanderop.eisen.core.ui.pathIcon
import io.github.alexanderop.eisen.core.ui.rememberHaptics
import io.github.alexanderop.eisen.feature.timer.ui.TimerCallsControls
import kotlinx.coroutines.launch
import io.github.alexanderop.eisen.core.ui.rememberFullSheetState

private val LayoutIcon = pathIcon("Layout", "M3 3h18v7H3z", "M3 14h7v7H3z", "M14 14h7v7h-7z")
private val GoalIcon = pathIcon("Goal", "M2 12a10 10 0 1 0 20 0a10 10 0 1 0-20 0", "M7 12a5 5 0 1 0 10 0a5 5 0 1 0-10 0", "M12 12h.01")
private val HeartIcon = pathIcon("Heart", "M12 21 3.5 12.5C-2 6.5 6 0 12 6c6-6 14 0.5 8.5 6.5Z")
private val ScaleIcon = pathIcon(
    "Scale",
    "M12 3v18",
    "m19 8 3 8a5 5 0 0 1-6 0zV7",
    "M3 7h1a17 17 0 0 0 8-2 17 17 0 0 0 8 2h1",
    "m5 8 3 8a5 5 0 0 1-6 0zV7",
    "M7 21h10",
)
private val WeightIcon = pathIcon(
    "Weight",
    "M9 5a3 3 0 1 0 6 0a3 3 0 1 0-6 0",
    "M6.5 8a2 2 0 0 0-1.905 1.46L2.1 18.5A2 2 0 0 0 4 21h16a2 2 0 0 0 1.925-2.54L19.4 9.5A2 2 0 0 0 17.48 8Z",
)
private val TimerIcon = pathIcon("Timer", "M10 2h4", "M12 14l3-3", "M4 14a8 8 0 1 0 16 0a8 8 0 1 0-16 0")
private val HourglassIcon = pathIcon(
    "Hourglass",
    "M5 22h14",
    "M5 2h14",
    "M17 22v-4.172a2 2 0 0 0-.586-1.414L12 12l-4.414 4.414A2 2 0 0 0 7 17.828V22",
    "M7 2v4.172a2 2 0 0 0 .586 1.414L12 12l4.414-4.414A2 2 0 0 0 17 6.172V2",
)
private val GaugeIcon = pathIcon("Gauge", "m12 14 4-4", "M3.34 19a10 10 0 1 1 17.32 0")
private val VolumeIcon = pathIcon(
    "Volume",
    "M11 4.702a.705.705 0 0 0-1.203-.498L6.413 7.587A1.4 1.4 0 0 1 5.416 8H3a1 1 0 0 0-1 1v6a1 1 0 0 0 1 1h2.416a1.4 1.4 0 0 1 .997.413l3.383 3.384A.705.705 0 0 0 11 19.298z",
    "M16 9a5 5 0 0 1 0 6",
    "M19.364 18.364a9 9 0 0 0 0-12.728",
)
private val VibrateIcon = pathIcon(
    "Vibrate",
    "m2 8 2 2-2 2 2 2-2 2",
    "m22 8-2 2 2 2-2 2 2 2",
    "M9 5h6a1 1 0 0 1 1 1v12a1 1 0 0 1-1 1H9a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1z",
)
private val DownloadIcon = pathIcon("Download", "M12 15V3", "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4", "m7 10 5 5 5-5")
private val UploadIcon = pathIcon("Upload", "M12 3v12", "m17 8-5-5-5 5", "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4")
private val ShareIcon = pathIcon(
    "Share",
    "M15 5a3 3 0 1 0 6 0a3 3 0 1 0-6 0",
    "M3 12a3 3 0 1 0 6 0a3 3 0 1 0-6 0",
    "M15 19a3 3 0 1 0 6 0a3 3 0 1 0-6 0",
    "M8.59 13.51 15.42 17.49",
    "M15.41 6.51 8.59 10.49",
)
private val TrashIcon = pathIcon(
    "Trash",
    "M10 11v6",
    "M14 11v6",
    "M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6",
    "M3 6h18",
    "M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2",
)
private val UpdateIcon = pathIcon("Update", "M2 12a10 10 0 1 0 20 0a10 10 0 1 0-20 0", "m16 12-4-4-4 4", "M12 16V8")
private val ExternalIcon = pathIcon("External", "M15 3h6v6", "M10 14 21 3", "M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6")
private val TagIcon = pathIcon(
    "Tag",
    "M12.586 2.586A2 2 0 0 0 11.172 2H4a2 2 0 0 0-2 2v7.172a2 2 0 0 0 .586 1.414l8.704 8.704a2.426 2.426 0 0 0 3.42 0l6.58-6.58a2.426 2.426 0 0 0 0-3.42z",
    "M7 7.5a.5 .5 0 1 0 1 0a.5 .5 0 1 0-1 0",
)
private val PaletteIcon = pathIcon(
    "Palette",
    "M12 22a1 1 0 0 1 0-20 10 9 0 0 1 10 9 5 5 0 0 1-5 5h-2.25a1.75 1.75 0 0 0-1.4 2.8l.3.4a1.75 1.75 0 0 1-1.4 2.8z",
    "M13 6.5a.5 .5 0 1 0 1 0a.5 .5 0 1 0-1 0",
    "M17 10.5a.5 .5 0 1 0 1 0a.5 .5 0 1 0-1 0",
    "M6 12.5a.5 .5 0 1 0 1 0a.5 .5 0 1 0-1 0",
    "M8 7.5a.5 .5 0 1 0 1 0a.5 .5 0 1 0-1 0",
)
private val CommitIcon = pathIcon("Commit", "M9 12a3 3 0 1 0 6 0a3 3 0 1 0-6 0", "M3 12h6", "M15 12h6")

private const val RELEASES_URL = "https://github.com/alexanderop/eisen/releases"

private val UNITS @Composable get() = listOf(WeightUnit.KG to stringResource(R.string.ui_kilograms), WeightUnit.LB to stringResource(R.string.ui_pounds))

/** Bars come in odd weights (a 33lb women's bar, a 7kg technique bar), so a typed one is kept finer than the plates. */
private const val BAR_SNAP = 0.5

/** A rest is typed in seconds, because a number keyboard has no ":". */
private const val REST_TYPED_IN = " sec"
private const val REST_SNAP = 5

/** What the open sheet changes. Kept over a rotation as a short text, see [EditingSaver]. */
private sealed interface Editing {
    data object WeightUnit : Editing
    data object Bar : Editing
    data object RestDone : Editing
    data object RestMissed : Editing
    data object Accent : Editing

    /** The working weight (or the added weight) of exercise [id]. */
    data class Exercise(val id: String) : Editing
}

private const val EXERCISE_KEY = "exercise:"

/** [Editing] as `unit`, `bar`, `restDone`, `restMissed`, `accent` or `exercise:<id>`, which saved state can hold. */
private val EditingSaver = Saver<Editing?, String>(
    save = { editing ->
        when (editing) {
            null -> null
            Editing.WeightUnit -> "unit"
            Editing.Bar -> "bar"
            Editing.RestDone -> "restDone"
            Editing.RestMissed -> "restMissed"
            Editing.Accent -> "accent"
            is Editing.Exercise -> EXERCISE_KEY + editing.id
        }
    },
    restore = { key ->
        when {
            key == "unit" -> Editing.WeightUnit
            key == "bar" -> Editing.Bar
            key == "restDone" -> Editing.RestDone
            key == "restMissed" -> Editing.RestMissed
            key == "accent" -> Editing.Accent
            key.startsWith(EXERCISE_KEY) -> Editing.Exercise(key.removePrefix(EXERCISE_KEY))
            else -> null
        }
    },
)

/** Every exercise that is part of a workout, once. Bodyweight ones are here for their added weight. */
private fun workoutExercises(model: Model): List<Exercise> =
    model.state.routines.flatMap { routine -> routine.slots.map { it.exerciseId } }.distinct()
        .mapNotNull { findExercise(model, it) }

/**
 * The settings list. Every change is a Msg; `update` decides what follows (the sound preview, the unit
 * lock during a workout, stopping the rest on a restore). Which sheet or dialog is open stays here:
 * opening one changes nothing else. The file pickers stay here too, as Android needs an activity for
 * them, but they only hand the picked file on: the runtime reads and writes it.
 */
@Composable
internal fun SettingsScreen(model: Model, dispatch: (Msg) -> Unit, pictureStyle: @Composable () -> Unit, edit: (SettingsEditor) -> Unit) {
    val settings = model.settings
    val uriHandler = LocalUriHandler.current
    val haptics = rememberHaptics()
    var editing by rememberSaveable(stateSaver = EditingSaver) { mutableStateOf<Editing?>(null) }
    var erasing by rememberSaveable { mutableStateOf(false) }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) dispatch(Msg.Data.WriteBackup(uri.toString()))
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) dispatch(Msg.Data.Restore(uri.toString()))
    }

    fun toggleSound() {
        // Switching it on plays the cue once: `update` asks for that.
        dispatch(Msg.Settings.SetSound(!settings.sound))
        haptics.toggle(!settings.sound)
    }

    fun toggleRestFullScreen() {
        dispatch(Msg.Settings.SetRestFullScreen(!settings.restFullScreen))
        haptics.toggle(!settings.restFullScreen)
    }

    fun toggleTrackRir() {
        dispatch(Msg.Settings.SetTrackRir(!settings.trackRir))
        haptics.toggle(!settings.trackRir)
    }

    fun toggleHaptics() {
        dispatch(Msg.Settings.SetHaptics(!settings.haptics))
        haptics.toggle(!settings.haptics)
    }

    val exercises = remember(model.state.routines, model.state.customExercises) { workoutExercises(model) }
    val exerciseRow: @Composable (Exercise) -> Unit = { exercise ->
        SettingRow(
            leading = { ExerciseTile(exercise.image, exercise.name, size = 36.dp) },
            label = exercise.name,
            value = fmtLoad(exercise.equipment, progressOf(model, exercise.id).weight, settings.unit),
            onClick = { editing = Editing.Exercise(exercise.id) },
        )
    }
    SettingsDirectory(
        onExit = { dispatch(Msg.Nav.Back) },
        exercises = exercises,
        exerciseRow = exerciseRow,
        row = { entry, match, open ->
            when (entry) {
                Entry.TODAY -> SettingRow(stringResource(entry.title), Icons.Home, description = match ?: stringResource(R.string.ui_name_morning_weigh_in_and_cards), onClick = open)
                Entry.GOALS -> SettingRow(stringResource(entry.title), GoalIcon, description = match ?: stringResource(R.string.ui_weekly_activity_steps_and_nutrition), onClick = open)
                Entry.WEIGHTS -> SettingRow(
                    stringResource(entry.title), WeightIcon,
                    description = match ?: stringResource(R.string.ui_1_s_2_s_bar, UNITS.first { it.first == settings.unit }.second, fmt(settings.bar, settings.unit)),
                    onClick = open,
                )
                Entry.REST -> SettingRow(
                    stringResource(entry.title), TimerIcon,
                    description = match ?: stringResource(R.string.ui_1_s_after_a_set_2_s_after_a_miss, formatClock(settings.restDone), formatClock(settings.restMissed)),
                    onClick = open,
                )
                Entry.VOICE -> SettingRow(stringResource(entry.title), VolumeIcon, description = match ?: stringResource(R.string.ui_interval_announcements_and_beeps), onClick = open)
                Entry.LANGUAGE -> SettingRow(stringResource(entry.title), Icons.Settings, value = languageLabel(appLanguage()), onClick = open)
                Entry.ACCENT -> SettingRow(
                    stringResource(entry.title), PaletteIcon, value = settings.accent.label, swatch = Color(settings.accent.color),
                    onClick = { editing = Editing.Accent },
                )
                Entry.HAPTICS -> SwitchRow(VibrateIcon, stringResource(entry.title), settings.haptics, ::toggleHaptics)
                Entry.HEART -> SettingRow(stringResource(entry.title), HeartIcon, description = model.heart.monitor?.name ?: stringResource(R.string.ui_bluetooth_strap_or_watch), onClick = open)
                Entry.HEALTH -> SettingRow(
                    stringResource(entry.title), HeartIcon,
                    description = when (model.health.availability) {
                        HealthAvailability.AVAILABLE -> if (model.health.enabled) stringResource(R.string.ui_workout_sync_on) else stringResource(R.string.ui_import_or_sync_workouts)
                        HealthAvailability.NEEDS_INSTALL -> stringResource(R.string.ui_install_or_update_health_connect)
                        HealthAvailability.UNAVAILABLE -> stringResource(R.string.ui_unavailable_on_this_phone)
                    },
                    onClick = open,
                )
                Entry.BACKUPS -> SettingRow(stringResource(entry.title), DownloadIcon, description = match ?: stringResource(R.string.ui_save_send_or_restore_a_backup), onClick = open)
                // Without a style to pick, the page would hold a single row. Open what that row opens.
                Entry.PICTURES -> SettingRow(
                    stringResource(entry.title), Icons.Food,
                    description = match ?: stringResource(if (BuildConfig.ORIGINAL_PACKS) R.string.ui_style_and_missing_pictures else R.string.ui_review_matches_and_copy_picture_requests),
                    onClick = if (BuildConfig.ORIGINAL_PACKS) open else { { edit(SettingsEditor.PICTURES) } },
                )
                Entry.ABOUT -> SettingRow(stringResource(entry.title), TagIcon, description = stringResource(R.string.ui_version_1_s_check_for_updates, BuildConfig.VERSION_NAME), onClick = open)
            }
        },
    ) { page ->
        when (page) {
            Entry.LANGUAGE -> LanguageOptions()
            Entry.TODAY -> {
                Section { TodayPreferences(model.state.greetingName, model.state.morningWeighIn) { name, weighIn -> dispatch(Msg.Home.Preferences(name, weighIn)) } }
                Section {
                    SettingRow(stringResource(R.string.shared_today_layout), LayoutIcon, description = stringResource(R.string.ui_choose_and_arrange_cards), onClick = { edit(SettingsEditor.LAYOUT) })
                }
            }
            Entry.PICTURES -> {
                Section(stringResource(R.string.shared_food_picture_style)) { pictureStyle() }
                Section {
                    SettingRow(
                        stringResource(R.string.shared_missing_pictures), Icons.Food,
                        description = stringResource(R.string.ui_review_matches_and_copy_picture_requests), onClick = { edit(SettingsEditor.PICTURES) },
                    )
                }
            }
            Entry.GOALS -> Section {
                SettingRow(
                    stringResource(R.string.shared_weekly_goals), GoalIcon,
                    description = counted(model.state.weeklyGoals.workouts, "workout") + " per week",
                    onClick = { edit(SettingsEditor.WEEKLY) },
                )
                SettingRow(
                    stringResource(R.string.shared_daily_step_goal), Icons.Progress,
                    description = model.state.stepGoal?.let { "%,d steps per day".format(java.util.Locale.US, it) } ?: stringResource(R.string.ui_no_target_set),
                    onClick = { edit(SettingsEditor.STEPS) },
                )
                SettingRow(stringResource(R.string.shared_nutrition_goals), Icons.Food, description = stringResource(R.string.ui_calories_macros_and_weight_plan), onClick = { edit(SettingsEditor.NUTRITION) })
            }
            Entry.WEIGHTS -> {
                Section(stringResource(R.string.ui_equipment)) {
                    SettingRow(
                        icon = ScaleIcon,
                        label = stringResource(R.string.shared_unit),
                        description = if (workoutRunning(model)) stringResource(R.string.ui_finish_the_current_workout_to_change_it) else null,
                        value = UNITS.first { it.first == settings.unit }.second,
                        enabled = !workoutRunning(model),
                        onClick = { editing = Editing.WeightUnit },
                    )
                    SettingRow(icon = WeightIcon, label = stringResource(R.string.shared_bar_weight), value = fmt(settings.bar, settings.unit), onClick = { editing = Editing.Bar })
                }
                Section(stringResource(R.string.shared_progression)) {
                    SwitchRow(
                        icon = GaugeIcon,
                        label = stringResource(R.string.shared_track_reps_in_reserve),
                        description = stringResource(R.string.ui_rate_a_set_with_one_tap_after_it_1_s_or_more_left_, RIR_BOOST_FROM),
                        checked = settings.trackRir,
                        onToggle = ::toggleTrackRir,
                    )
                }
                Section(stringResource(R.string.shared_working_weights)) {
                    if (exercises.isEmpty()) Note(stringResource(R.string.ui_no_exercises_in_your_workouts))
                    for (exercise in exercises) exerciseRow(exercise)
                }
            }
            Entry.REST -> Section {
                SettingRow(icon = TimerIcon, label = stringResource(R.string.shared_after_a_full_set), value = formatClock(settings.restDone), onClick = { editing = Editing.RestDone })
                SettingRow(
                    icon = HourglassIcon,
                    label = stringResource(R.string.shared_after_missed_reps),
                    value = formatClock(settings.restMissed),
                    onClick = { editing = Editing.RestMissed },
                )
                SwitchRow(icon = HourglassIcon, label = stringResource(R.string.shared_full_screen_rest_timer), checked = settings.restFullScreen, onToggle = ::toggleRestFullScreen)
                SwitchRow(icon = VolumeIcon, label = stringResource(R.string.shared_sound_when_rest_ends), checked = settings.sound, onToggle = ::toggleSound)
            }
            Entry.VOICE -> Section { TimerCallsControls(settings.timerCalls, dispatch) }
            Entry.HEART -> HeartSettings(model.heart, dispatch)
            Entry.HEALTH -> Section { HealthConnectRows(model.health, dispatch) }
            Entry.BACKUPS -> {
                Section(stringResource(R.string.ui_backups)) {
                    model.dataNotice?.let { Note(it, live = true) }
                    SettingRow(
                        icon = DownloadIcon,
                        label = stringResource(R.string.shared_save_backup),
                        description = stringResource(R.string.ui_save_a_copy_of_your_log_and_settings_android_may_also_back_up_thi),
                        trailing = Trailing.NONE,
                        onClick = { save.launch(backupFileName(model.now)) },
                    )
                    SettingRow(
                        icon = ShareIcon,
                        label = stringResource(R.string.shared_send_backup),
                        description = stringResource(R.string.ui_email_it_or_keep_it_in_another_app),
                        trailing = Trailing.NONE,
                        onClick = { dispatch(Msg.Data.SendBackup) },
                    )
                    SettingRow(
                        icon = UploadIcon,
                        label = stringResource(R.string.shared_restore_backup),
                        trailing = Trailing.NONE,
                        // Some file managers do not call a .json file JSON, so any file can be picked and is checked after.
                        onClick = { restore.launch(arrayOf("application/json", "*/*")) },
                    )
                }
                Section(stringResource(R.string.ui_reset)) {
                    SettingRow(
                        icon = TrashIcon,
                        label = stringResource(R.string.shared_erase_all_data),
                        tone = EisenColors.Destructive,
                        trailing = Trailing.NONE,
                        onClick = { erasing = true },
                    )
                }
            }
            Entry.ABOUT -> Section {
                SettingRow(
                    icon = UpdateIcon,
                    label = stringResource(R.string.ui_check_for_updates),
                    description = stringResource(R.string.ui_opens_github_where_new_versions_of_the_app_are_dow),
                    trailing = Trailing.EXTERNAL,
                    onClick = { runCatching { uriHandler.openUri(RELEASES_URL) } },
                )
                SettingRow(icon = TagIcon, label = stringResource(R.string.ui_version), value = BuildConfig.VERSION_NAME, trailing = Trailing.NONE)
                SettingRow(icon = CommitIcon, label = stringResource(R.string.ui_build), value = BuildConfig.COMMIT, trailing = Trailing.NONE)
            }
            // These controls are edited directly in the directory.
            Entry.ACCENT, Entry.HAPTICS -> Unit
        }
    }

    when (val target = editing) {
        null -> Unit
        Editing.WeightUnit -> UnitSheet(
            current = settings.unit,
            onPick = { unit ->
                dispatch(Msg.Settings.SetUnit(unit))
                haptics.perform(Haptic.TOGGLE_ON)
            },
            onClose = { editing = null },
        )
        // A tap recolours the app behind the sheet at once, so the sheet stays open as its own preview.
        Editing.Accent -> AccentSheet(
            current = settings.accent,
            onPick = { accent ->
                dispatch(Msg.Settings.SetAccent(accent))
                haptics.perform(Haptic.TOGGLE_ON)
            },
            onClose = { editing = null },
        )
        Editing.Bar -> NumberSheet(
            title = stringResource(R.string.shared_bar_weight),
            hint = stringResource(R.string.ui_the_empty_bar_plates_and_warmups_are_worked_out_fr),
            onClose = { editing = null },
        ) {
            Stepper(
                value = settings.bar,
                onValueChange = { bar -> dispatch(Msg.Settings.SetBar(bar)) },
                step = unitDefaults(settings.unit).step,
                min = 0.0,
                max = MAX_BAR,
                label = "bar weight",
                format = { fmt(it, settings.unit) },
                snap = BAR_SNAP,
                large = true,
            )
        }
        Editing.RestDone -> NumberSheet(
            title = stringResource(R.string.ui_rest_after_a_full_set),
            hint = stringResource(R.string.ui_the_timer_starts_when_you_log_a_set_with_all_reps),
            onClose = { editing = null },
        ) {
            IntStepper(
                value = settings.restDone,
                onValueChange = { seconds -> dispatch(Msg.Settings.SetRestDone(seconds)) },
                step = 15,
                min = 15,
                max = MAX_REST_SECONDS,
                label = "rest after a full set",
                format = ::formatClock,
                snap = REST_SNAP,
                large = true,
                typedSuffix = REST_TYPED_IN,
            )
        }
        Editing.RestMissed -> NumberSheet(
            title = stringResource(R.string.ui_rest_after_missed_reps),
            hint = stringResource(R.string.ui_a_longer_rest_gives_the_next_set_a_fair_chance),
            onClose = { editing = null },
        ) {
            IntStepper(
                value = settings.restMissed,
                onValueChange = { seconds -> dispatch(Msg.Settings.SetRestMissed(seconds)) },
                step = 30,
                min = 30,
                max = MAX_REST_SECONDS,
                label = "rest after missed reps",
                format = ::formatClock,
                snap = REST_SNAP,
                large = true,
                typedSuffix = REST_TYPED_IN,
            )
        }
        is Editing.Exercise -> {
            val exercise = findExercise(model, target.id)
            if (exercise == null) {
                // A restored backup can drop the exercise while its sheet is open.
                LaunchedEffect(target) { editing = null }
            } else if (exercise.equipment == Equipment.BODYWEIGHT) {
                AddedWeightSheet(exercise, progressOf(model, exercise.id), settings.unit, dispatch, onClose = { editing = null })
            } else {
                WorkingWeightSheet(exercise, progressOf(model, exercise.id), settings.unit, dispatch, onClose = { editing = null })
            }
        }
    }

    val preview = model.restorePreview
    val request = model.restoreId
    if (preview != null && request != null) {
        val current = model.state
        val workouts = current.history.size + current.timerSessions.size + current.activitySessions.size
        val incoming = preview.history.size + preview.timerSessions.size + preview.activitySessions.size
        val cancel = { dispatch(Msg.Data.CancelRestore(request)) }
        AlertDialog(
            onDismissRequest = cancel,
            title = { Text(stringResource(R.string.ui_replace_data_on_this_device)) },
            text = {
                Text(
                    "Replace your workouts ($workouts), food entries (${current.foodLog.size}), weights (${current.weights.size}), routines and settings " +
                        "with the backup (${counted(incoming, "workout")}, ${counted(preview.foodLog.size, "food entry", "food entries")}, ${counted(preview.weights.size, "weight")}). " +
                        (if (current.active != null) stringResource(R.string.ui_your_current_workout_will_be_replaced) else "") +
                        stringResource(R.string.ui_sync_will_turn_off_health_connect_records_will_stay_unchanged_thi),
                )
            },
            confirmButton = { TextButton(onClick = { dispatch(Msg.Data.ConfirmRestore(request)) }) { Text(stringResource(R.string.ui_replace_local_data)) } },
            dismissButton = { TextButton(onClick = cancel) { Text(stringResource(R.string.shared_cancel)) } },
        )
    }

    if (erasing) {
        AlertDialog(
            onDismissRequest = { erasing = false },
            title = { Text(stringResource(R.string.ui_confirm_erase_all_data)) },
            text = {
                Text(
                    stringResource(R.string.ui_this_erases_your_log_routines_and_settings_on_this_device_sync_wi) +
                        stringResource(R.string.ui_save_a_backup_first_if_you_might_want_them_back),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        // `update` stops the rest too and puts "All data erased." in the model.
                        dispatch(Msg.Data.Reset)
                        erasing = false
                        editing = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = EisenColors.Destructive),
                ) { Text(stringResource(R.string.ui_erase_everything)) }
            },
            dismissButton = { TextButton(onClick = { erasing = false }) { Text(stringResource(R.string.shared_cancel)) } },
        )
    }
}

@Composable
private fun Note(text: String, live: Boolean = false) {
    Text(
        text,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            .then(if (live) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier),
        fontSize = 13.sp,
        color = EisenColors.MutedForeground,
    )
}

/** Saved as they change, like the other switches. The field keeps what is typed, since the saved name is trimmed. */
@Composable
private fun TodayPreferences(savedName: String, weighIn: Boolean, save: (String, Boolean) -> Unit) {
    var name by rememberSaveable { mutableStateOf(savedName) }
    OutlinedTextField(
        name,
        {
            name = it.take(24)
            save(name, weighIn)
        },
        label = { Text(stringResource(R.string.shared_first_name_optional)) },
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp), singleLine = true,
    )
    SwitchRow(ScaleIcon, stringResource(R.string.shared_morning_weigh_in), weighIn, { save(name, !weighIn) })
}

private enum class Trailing { CHEVRON, EXTERNAL, NONE }

/** One line of the settings list: an icon, a label and what the setting is right now. The whole line is the tap target. */
@Composable
private fun SettingRow(
    label: String,
    icon: ImageVector? = null,
    leading: (@Composable () -> Unit)? = null,
    description: String? = null,
    value: String? = null,
    /** A dot of colour after [value], for the accent. */
    swatch: Color? = null,
    tone: Color = EisenColors.Foreground,
    trailing: Trailing = Trailing.CHEVRON,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val stacked = value != null && (largeText() || LocalWindowInfo.current.containerDpSize.width < 360.dp)
    val supporting = listOfNotNull(value?.takeIf { stacked }, description).joinToString("\n")
    val action = if (onClick != null) Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick) else Modifier
    ListItem(
        headlineContent = { Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium) },
        modifier = action.heightIn(min = 56.dp).alpha(if (enabled) 1f else 0.5f),
        supportingContent = if (supporting.isEmpty()) null else { { Text(supporting, style = MaterialTheme.typography.bodyMedium) } },
        leadingContent = leading ?: icon?.let { { Icon(it, contentDescription = null, modifier = Modifier.size(24.dp)) } },
        trailingContent = if ((value == null || stacked) && trailing == Trailing.NONE) null else {
            {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (value != null && !stacked) {
                        Text(value, fontSize = 15.sp, color = EisenColors.MutedForeground)
                    }
                    if (swatch != null) {
                        Spacer(Modifier.width(10.dp))
                        Box(Modifier.size(22.dp).background(swatch, CircleShape))
                    }
                    when (trailing) {
                        Trailing.CHEVRON -> {
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Trailing.EXTERNAL -> Icon(ExternalIcon, contentDescription = stringResource(R.string.ui_opens_in_the_browser), modifier = Modifier.size(18.dp))
                        Trailing.NONE -> Unit
                    }
                }
            }
        },
        colors = ListItemDefaults.colors(
            containerColor = Color.Transparent,
            headlineColor = tone,
            leadingIconColor = tone,
            supportingColor = EisenColors.MutedForeground,
            trailingIconColor = EisenColors.MutedForeground,
        ),
    )
}

/** The row itself is the switch, so there is no small control to aim for. */
@Composable
private fun SwitchRow(icon: ImageVector, label: String, checked: Boolean, onToggle: () -> Unit, description: String? = null) {
    ListItem(
        headlineContent = { Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium) },
        supportingContent = description?.let { { Text(it, fontSize = 13.sp, color = EisenColors.MutedForeground) } },
        modifier = Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = { onToggle() }).heightIn(min = 56.dp),
        leadingContent = { Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp)) },
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent, leadingIconColor = EisenColors.Foreground),
    )
}

/** A bottom sheet with a title and a close button. `close` slides it away before [onClose] runs. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Sheet(title: String, onClose: () -> Unit, content: @Composable ColumnScope.(close: () -> Unit) -> Unit) {
    val sheetState = rememberFullSheetState()
    val scope = rememberCoroutineScope()
    val close: () -> Unit = { scope.launch { sheetState.hide() }.invokeOnCompletion { onClose() } }
    ModalBottomSheet(onDismissRequest = onClose, sheetState = sheetState) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f).semantics { heading() })
            ActionIcon(Icons.Close, stringResource(R.string.shared_close), onClick = close)
        }
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) { content(close) }
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, modifier = Modifier.fillMaxWidth(), fontSize = 13.sp, color = EisenColors.MutedForeground, textAlign = TextAlign.Center)
}

@Composable
private fun DoneButton(onClick: () -> Unit) {
    Button(onClick = onClick, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
        Text(stringResource(R.string.shared_done), fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable
private fun UnitSheet(current: WeightUnit, onPick: (WeightUnit) -> Unit, onClose: () -> Unit) {
    Sheet(stringResource(R.string.shared_unit), onClose) { close ->
        Column(Modifier.selectableGroup()) {
            UNITS.forEachIndexed { index, (unit, label) ->
                if (index > 0) HorizontalDivider(color = EisenColors.Border)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp)
                        .selectable(selected = unit == current, role = Role.RadioButton, onClick = {
                            onPick(unit)
                            close()
                        })
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, fontSize = 17.sp, modifier = Modifier.weight(1f))
                    RadioButton(selected = unit == current, onClick = null)
                }
            }
        }
        Hint(stringResource(R.string.ui_your_weights_are_converted_and_rounded_to_what_the_plates_can_loa))
    }
}

/**
 * A round swatch per [Accent]. The picked one carries a check and a ring, so it does not rest on colour
 * alone, and TalkBack reads each as a radio button with its name.
 */
@Composable
private fun AccentSheet(current: Accent, onPick: (Accent) -> Unit, onClose: () -> Unit) {
    Sheet(stringResource(Entry.ACCENT.title), onClose) { close ->
        FlowRow(
            Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            for (accent in Accent.entries) {
                val picked = accent == current
                Column(
                    Modifier.widthIn(min = 64.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .selectable(selected = picked, role = Role.RadioButton, onClick = { onPick(accent) })
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.size(SWATCH)
                            .then(if (picked) Modifier.border(3.dp, Color(accent.color), CircleShape).padding(6.dp) else Modifier.padding(3.dp))
                            .background(Color(accent.color), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (picked) Icon(Icons.Check, contentDescription = null, tint = Color(accent.onColor), modifier = Modifier.size(26.dp))
                    }
                    Text(
                        accent.label,
                        modifier = Modifier.padding(top = 6.dp),
                        fontSize = 14.sp,
                        fontWeight = if (picked) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (picked) EisenColors.Foreground else EisenColors.MutedForeground,
                    )
                }
            }
        }
        Hint(stringResource(R.string.ui_buttons_rings_and_highlights_the_timers_keep_their_amber_and_blue))
        DoneButton(close)
    }
}

private val SWATCH = 54.dp

@Composable
private fun NumberSheet(title: String, hint: String, onClose: () -> Unit, stepper: @Composable () -> Unit) {
    Sheet(title, onClose) { close ->
        Box(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp), contentAlignment = Alignment.Center) { stepper() }
        Hint(hint)
        DoneButton(close)
    }
}

/** The weight added to a bodyweight exercise. It never goes up by itself, so there is no increment to set. */
@Composable
private fun AddedWeightSheet(exercise: Exercise, progress: ExerciseProgress, unit: WeightUnit, dispatch: (Msg) -> Unit, onClose: () -> Unit) {
    Sheet(exercise.name, onClose) { close ->
        Column(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.shared_added_weight), fontSize = 13.sp, color = EisenColors.MutedForeground)
            AddedWeightStepper(
                value = progress.weight,
                onValueChange = { dispatch(Msg.Workout(WorkoutEvent.SetWorkingWeight(exercise.id, it))) },
                unit = unit,
                label = "${exercise.name} added weight",
                large = true,
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
            )
        }
        Hint(ADDED_WEIGHT_HINT)
        DoneButton(close)
    }
}

/** The weight the next workout starts with, and how much is added after a workout with all reps. */
@Composable
private fun WorkingWeightSheet(exercise: Exercise, progress: ExerciseProgress, unit: WeightUnit, dispatch: (Msg) -> Unit, onClose: () -> Unit) {
    val step = stepFor(exercise.equipment, unit)
    val increment = incrementStep(unit)
    Sheet(exercise.name, onClose) { close ->
        Box(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp), contentAlignment = Alignment.Center) {
            Stepper(
                value = progress.weight,
                onValueChange = { dispatch(Msg.Workout(WorkoutEvent.SetWorkingWeight(exercise.id, it))) },
                step = step,
                min = step,
                max = MAX_WEIGHT,
                label = "${exercise.name} weight",
                format = { fmt(it, unit) },
                snap = typedWeightSnap(exercise.equipment, unit),
                large = true,
            )
        }
        Hint(stringResource(R.string.ui_the_weight_your_next_workout_starts_with_changing_it_clears_misse))
        HorizontalDivider(color = EisenColors.Border)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (exercise.timed) stringResource(R.string.shared_add_after_all_holds) else stringResource(R.string.shared_add_after_all_reps), color = EisenColors.MutedForeground, modifier = Modifier.weight(1f))
            Stepper(
                value = progress.increment,
                onValueChange = { dispatch(Msg.Settings.SetIncrement(exercise.id, it)) },
                step = increment,
                min = increment,
                max = MAX_INCREMENT,
                label = "weight added after a full workout",
                format = { "+${fmt(it, unit)}" },
                snap = typedIncrementSnap(unit),
            )
        }
        DoneButton(close)
    }
}
