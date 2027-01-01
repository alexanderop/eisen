package io.github.alexanderop.eisen

import androidx.compose.ui.res.stringResource
import io.github.alexanderop.eisen.feature.food.ui.LocalFoodPictures
import io.github.alexanderop.eisen.feature.shell.ui.QuickActions
import io.github.alexanderop.eisen.feature.shell.ui.SettingsPage
import io.github.alexanderop.eisen.feature.shell.ui.TodayPage
import io.github.alexanderop.eisen.feature.workout.ui.LiveTrainingScreen
import io.github.alexanderop.eisen.feature.workout.ui.ActivitySheet
import androidx.compose.foundation.layout.Row
import io.github.alexanderop.eisen.app.elm.timerRun
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import io.github.alexanderop.eisen.core.ui.LocalHapticsEnabled
import android.Manifest
import androidx.compose.runtime.key
import io.github.alexanderop.eisen.app.elm.CalorieSession
import io.github.alexanderop.eisen.app.elm.PendingPhoto
import io.github.alexanderop.eisen.app.elm.waitingForPhoto
import io.github.alexanderop.eisen.app.state.StateJson
import io.github.alexanderop.eisen.app.runtime.Backups
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import io.github.alexanderop.eisen.app.runtime.ReadProblem
import io.github.alexanderop.eisen.app.runtime.StorageStatus
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Snackbar
import io.github.alexanderop.eisen.app.runtime.EisenVisuals
import io.github.alexanderop.eisen.feature.food.ui.DiscoverySnackbar
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.health.connect.client.PermissionController
import io.github.alexanderop.eisen.app.elm.Feel
import io.github.alexanderop.eisen.app.elm.HistoryView
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.Tab
import io.github.alexanderop.eisen.app.elm.TrainPage
import io.github.alexanderop.eisen.app.elm.openRoutine
import io.github.alexanderop.eisen.app.elm.BAR_TABS
import io.github.alexanderop.eisen.app.elm.UiEvent
import io.github.alexanderop.eisen.app.elm.handlesBack
import io.github.alexanderop.eisen.app.elm.showsWorkout
import io.github.alexanderop.eisen.app.elm.showsFood
import io.github.alexanderop.eisen.feature.food.ui.FoodScreen
import io.github.alexanderop.eisen.feature.food.ui.WorkoutCaloriesAction
import io.github.alexanderop.eisen.feature.food.ui.AddFoodScreen
import io.github.alexanderop.eisen.feature.food.ui.TargetSheet
import io.github.alexanderop.eisen.feature.food.ui.WeightSheet
import io.github.alexanderop.eisen.feature.food.platform.BarcodeScanner
import io.github.alexanderop.eisen.feature.food.platform.DishReader
import io.github.alexanderop.eisen.feature.food.platform.LabelReader
import io.github.alexanderop.eisen.app.elm.DishFailure
import io.github.alexanderop.eisen.app.elm.PhotoFailure
import io.github.alexanderop.eisen.app.elm.PhotoFor
import io.github.alexanderop.eisen.app.elm.PhotoSource
import androidx.activity.result.PickVisualMediaRequest
import android.net.Uri
import io.github.alexanderop.eisen.app.elm.ScanFailure
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.feature.health.platform.HealthSync
import io.github.alexanderop.eisen.app.runtime.Eisen
import io.github.alexanderop.eisen.app.runtime.Prefs
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.EisenTheme
import io.github.alexanderop.eisen.core.ui.Haptic
import io.github.alexanderop.eisen.core.ui.Icons
import io.github.alexanderop.eisen.core.ui.LeadingIcon
import io.github.alexanderop.eisen.feature.history.ui.HistoryScreen
import io.github.alexanderop.eisen.feature.history.ui.HistorySessionDetail
import io.github.alexanderop.eisen.feature.workout.ui.HeartReviewPanel
import io.github.alexanderop.eisen.feature.progress.ui.LocalCalendarSessionDetail
import io.github.alexanderop.eisen.app.elm.LogItem
import io.github.alexanderop.eisen.app.elm.deleteMessage
import io.github.alexanderop.eisen.feature.home.ui.TodayBar
import io.github.alexanderop.eisen.feature.workout.ui.LiveToday
import io.github.alexanderop.eisen.feature.home.ui.FinishScreen
import io.github.alexanderop.eisen.feature.home.ui.Planner
import io.github.alexanderop.eisen.feature.timer.ui.TimerOverlay
import io.github.alexanderop.eisen.feature.timer.ui.TimerScreen
import io.github.alexanderop.eisen.core.ui.rememberHaptics
import io.github.alexanderop.eisen.feature.workout.Routine
import io.github.alexanderop.eisen.feature.workout.ui.ExercisePickerSheet
import io.github.alexanderop.eisen.app.elm.AddTarget
import io.github.alexanderop.eisen.app.elm.exercises
import io.github.alexanderop.eisen.feature.workout.ui.WorkoutScreen
import io.github.alexanderop.eisen.feature.workout.ui.NextLoads
import io.github.alexanderop.eisen.feature.workout.ui.WorkoutSessionHost
import io.github.alexanderop.eisen.feature.workout.ui.WorkoutsScreen
import io.github.alexanderop.eisen.feature.home.platform.WorkoutLaunch
import io.github.alexanderop.eisen.feature.home.platform.WellnessWidgetLaunch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val SAVED_PHOTO = "pendingPhoto"
private const val SAVED_TAB = "tab"
private const val SAVED_WORKOUT_OPEN = "workoutOpen"
private const val SAVED_ROUTINE_DRAFT = "routineDraft"
private const val SAVED_ROUTINE = "routine"
private const val SAVED_TRAIN_PAGE = "trainPage"
private const val SAVED_HISTORY = "history"
/** Build 24 kept the Food screen over Home under this key; read so such a saved state comes back on the Food tab. */
private const val SAVED_FOOD = "food"

/**
 * The one activity. It turns what Android tells it (intents, start and stop, saved state) into Msgs,
 * and draws the model: the tabs, or the workout. Screens get the model (or the part they need) and
 * [Eisen.dispatch] from [App].
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Eisen.begin(applicationContext)
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        // After the process ended, the model starts over; the tab and the open workout come back from here.
        savedInstanceState?.let { saved ->
            val tab = saved.getString(SAVED_TAB)?.let { name -> Tab.entries.firstOrNull { it.name == name } } ?: Tab.HOME
            val history = saved.getString(SAVED_HISTORY)?.let { name -> HistoryView.entries.firstOrNull { it.name == name } } ?: HistoryView.OVERVIEW
            Eisen.dispatch(
                Msg.Nav.Restore(
                    tab, saved.getBoolean(SAVED_WORKOUT_OPEN), saved.getString(SAVED_ROUTINE), history,
                    food = saved.getBoolean(SAVED_FOOD),
                    trainPage = saved.getString(SAVED_TRAIN_PAGE)?.let { name -> TrainPage.entries.firstOrNull { it.name == name } } ?: TrainPage.OVERVIEW,
                    draft = saved.getString(SAVED_ROUTINE_DRAFT)?.let {
                        runCatching { StateJson.decodeFromString(Routine.serializer(), it) }.getOrNull()
                    },
                ),
            )
            saved.getString(SAVED_PHOTO)?.let { json ->
                runCatching { StateJson.decodeFromString(PendingPhoto.serializer(), json) }
                    .getOrNull()?.let { Eisen.dispatch(Msg.Food.ResumePhoto(it)) }
            }
        }
        // The widget or a launcher shortcut may have opened the app to start a workout.
        WorkoutLaunch.message(intent, restored = savedInstanceState != null)?.let(Eisen.dispatch)
        WellnessWidgetLaunch.messages(intent, restored = savedInstanceState != null).forEach(Eisen.dispatch)
        if (savedInstanceState?.getBoolean("habitsOpen") == true ||
            (savedInstanceState == null && intent.action == io.github.alexanderop.eisen.feature.habits.platform.ACTION_OPEN_HABITS))
            Eisen.dispatch(Msg.Habits.Open)
        setContent {
            EisenTheme(Eisen.model.state.settings.accent) {
                CompositionLocalProvider(
                    LocalHapticsEnabled provides Eisen.model.state.settings.haptics,
                    LocalFoodPictures provides Eisen.model.state.settings.foodPictures,
                ) {
                    val status = Eisen.storageStatus
                    if (status != StorageStatus.LOADING && status !is StorageStatus.ReadFailed) {
                        App(Eisen.model, Eisen.dispatch, status == StorageStatus.SAVED)
                    }
                    if (status == StorageStatus.WRITE_FAILED || status is StorageStatus.ReadFailed) {
                        val problem = (status as? StorageStatus.ReadFailed)?.reason
                        AlertDialog(
                            onDismissRequest = {},
                            title = { Text(if (problem == null) stringResource(R.string.ui_changes_not_saved) else stringResource(R.string.ui_cannot_open_your_data)) },
                            text = {
                                Text(when (problem) {
                                    null -> stringResource(R.string.ui_keep_eisen_open_free_up_storage_and_retry_to_save_)
                                    ReadProblem.NEWER_VERSION -> stringResource(R.string.ui_update_eisen_to_open_this_newer_data_your_file_is_)
                                    ReadProblem.DAMAGED -> stringResource(R.string.ui_your_saved_data_looks_damaged_eisen_left_the_origi)
                                    ReadProblem.STORAGE -> stringResource(R.string.ui_your_files_have_been_left_in_place_check_your_stor)
                                })
                            },
                            confirmButton = { TextButton(onClick = Eisen::retryStorage) { Text(stringResource(R.string.ui_retry)) } },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        WorkoutLaunch.message(intent, restored = false)?.let(Eisen.dispatch)
        WellnessWidgetLaunch.messages(intent, restored = false).forEach(Eisen.dispatch)
        if (intent.action == io.github.alexanderop.eisen.feature.habits.platform.ACTION_OPEN_HABITS) Eisen.dispatch(Msg.Habits.Open)
    }

    override fun onStart() {
        super.onStart()
        // Notifications may have been allowed or taken away in the system settings meanwhile.
        Eisen.dispatch(Msg.App.Foreground(notificationsGranted = Prefs.notificationsGranted(this)))
    }

    override fun onStop() {
        Eisen.dispatch(Msg.App.Background)
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val food = Eisen.model.food
        food.photo?.takeIf { food.waitingForPhoto() }?.let {
            outState.putString(SAVED_PHOTO, StateJson.encodeToString(PendingPhoto.serializer(), it))
        }
        val nav = Eisen.model.nav
        outState.putBoolean("habitsOpen", Eisen.model.habitsOpen)
        outState.putString(SAVED_TAB, nav.tab.name)
        outState.putBoolean(SAVED_WORKOUT_OPEN, nav.workoutOpen)
        outState.putString(SAVED_ROUTINE, nav.routine)
        nav.draftRoutine?.let { outState.putString(SAVED_ROUTINE_DRAFT, StateJson.encodeToString(Routine.serializer(), it)) }
        outState.putString(SAVED_HISTORY, nav.history.name)
        outState.putString(SAVED_TRAIN_PAGE, nav.trainPage.name)
    }
}

private val Tab.label: Int
    get() = when (this) {
        Tab.HOME -> R.string.shared_today
        Tab.WORKOUTS -> R.string.shared_train
        Tab.TIMER -> R.string.shared_timer
        Tab.FOOD -> R.string.shared_food
        Tab.HISTORY -> R.string.shared_progress
        Tab.SETTINGS -> R.string.shared_settings
    }

private val Tab.icon: ImageVector
    get() = when (this) {
        Tab.HOME -> Icons.Home
        Tab.WORKOUTS -> Icons.Workouts
        Tab.TIMER -> Icons.Timer
        Tab.FOOD -> Icons.Food
        Tab.HISTORY -> Icons.Progress
        Tab.SETTINGS -> Icons.Settings
    }

@Composable
private fun EisenSnackbarHost(modifier: Modifier = Modifier) {
    SnackbarHost(Eisen.snackbars.host, modifier) { data ->
        val visuals = data.visuals as? EisenVisuals
        if (visuals?.discovery == null) Snackbar(data)
        else DiscoverySnackbar(visuals.discovery, data, visuals.expanded.value)
    }
}

@Composable
private fun App(model: Model, dispatch: (Msg) -> Unit, saved: Boolean) {
    UiEvents(dispatch)
    // First of all back handlers, so the ones further in (a screen's own) come before it.
    // Back closes the workout (it keeps running), then goes home from any other tab.
    var progress by remember { mutableFloatStateOf(0f) }
    PredictiveBackHandler(enabled = handlesBack(model)) { events ->
        try {
            events.collect { progress = it.progress }
            dispatch(Msg.Nav.Back)
        } finally {
            progress = 0f
        }
    }
    Box(Modifier.fillMaxSize().graphicsLayer {
        scaleX = 1f - 0.06f * progress
        scaleY = scaleX
    }) {
        // The root joins the calendar and History without creating a feature dependency cycle.
        val sessionDetail: @Composable (LogItem, () -> Unit, () -> Unit) -> Unit = { item, close, leave ->
            val haptics = rememberHaptics()
            HistorySessionDetail(model, item, dispatch, calories = { WorkoutCaloriesAction(model, it, dispatch) },
                onDelete = { leave(); dispatch(item.deleteMessage()); haptics.perform(Haptic.TAP) },
                close = close, leave = leave)
        }
        CompositionLocalProvider(LocalCalendarSessionDetail provides sessionDetail) {
            AppContent(model, dispatch, saved)
        }
    }
}

@Composable
private fun AppContent(model: Model, dispatch: (Msg) -> Unit, saved: Boolean) {
    // Above both branches: the discard question shows on the workout and on the home screen.
    WorkoutSessionHost(model.session, model.now, dispatch)

    // Keep an explicit exercise selection while the workout is minimised, even before its first set.
    var selectedExercise by rememberSaveable(model.state.active?.id) { mutableStateOf<String?>(null) }

    // An interval timer covers everything, a running workout too, which stays as it is underneath.
    val timer = model.timer
    if (timer != null) {
        ShowOverLockScreen()
        // A plain timer shows the pulse in a card of its own. A WOD and boxing keep their room for the work: a line on top.
        val line = model.timerRun?.let { it.wod != null || it.config.mode == io.github.alexanderop.eisen.feature.timer.TimerMode.BOXING } == true
        WithHeart(model, line) { TimerOverlay(timer, model.state, model.heart, model.now, dispatch) }
        return
    }

    val live = model.state.liveTraining
    if (live != null && !live.reviewing && !model.liveMinimised) {
        ShowOverLockScreen()
        WithHeart(model) { LiveTrainingScreen(model, live, dispatch) }
        return
    }

    if (showsWorkout(model)) {
        ShowOverLockScreen()
        Box(Modifier.fillMaxSize()) {
            WorkoutScreen(model, dispatch, selectedExercise) { selectedExercise = it }
            EisenSnackbarHost(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 72.dp))
        }
        return
    }

    if (model.finish != null) {
        // Keep the receipt at the chosen lift across the writer's temporary progress indicator.
        val receipt = rememberSaveableStateHolder()
        if (saved) receipt.SaveableStateProvider(model.finish.recap.endedAt) {
            FinishScreen(model, model.finish, dispatch, heart = { workout, review ->
                HeartReviewPanel(model, workout, review, emptySet(), dispatch)
            }) { NextLoads(model, dispatch) }
        }
        else androidx.compose.material3.LinearProgressIndicator()
        return
    }

    // The add screen covers the tabs like the workout: the plate at its bottom, the app's snackbars above it.
    if (showsFood(model) && model.food.add != null) {
        AddFoodScreen(model, dispatch) { EisenSnackbarHost() }
        return
    }

    if (model.nav.pickingFirst) {
        ExercisePickerSheet(
            exercises = exercises(model), exclude = emptySet(),
            onPick = { dispatch(Msg.Routines.StartEmpty(it)) },
            onDismiss = { dispatch(Msg.Routines.PickFirst(false)) },
            onCreate = { name, equipment, timed ->
                dispatch(Msg.Exercises.AddCustom(name, equipment, AddTarget.FirstExercise, timed))
            },
        )
    }
    ActivitySheet(model, dispatch) { WorkoutCaloriesAction(model, CalorieSession.Draft, dispatch) }
    val tab = model.nav.tab
    val screens = rememberSaveableStateHolder()
    val selected = if (tab == Tab.TIMER) Tab.WORKOUTS else tab
    val editingPreset = tab == Tab.TIMER && model.timerSetup?.let { io.github.alexanderop.eisen.app.elm.setupChanged(model, it) } == true
    // The form of a habit hides the bar: a tab would drop its draft without asking.
    var habitForm by rememberSaveable { mutableStateOf(false) }
    val habitPages = rememberSaveableStateHolder()
    // Leaving Habits by a tab ends the visit: the next one starts on the list, not on an old page.
    LaunchedEffect(model.habitsOpen) { if (!model.habitsOpen) habitPages.removeState("habits") }
    val visible = selected in BAR_TABS && !(model.habitsOpen && habitForm) && !editingPreset && (tab != Tab.WORKOUTS || openRoutine(model) == null)
    val size = LocalWindowInfo.current.containerDpSize
    val scale = LocalDensity.current.fontScale
    val rail = visible && size.width >= 840.dp && size.height >= (480 * scale).dp
    val stacked = size.width < (360 * scale).dp
    Row(Modifier.fillMaxSize()) {
        if (rail) {
            NavigationRail(containerColor = EisenColors.Card) {
                QuickActions(model, dispatch)
                for (item in BAR_TABS) {
                    NavigationRailItem(
                        selected = selected == item,
                        onClick = { dispatch(Msg.Nav.SelectTab(item)) },
                        icon = { Icon(item.icon, null) },
                        label = { Text(stringResource(item.label)) },
                    )
                }
            }
        }
        // The next pin may be the last item in the list. Keep it reachable while Undo is showing.
        val reserveUndo = model.undo.unpinned != null && (tab == Tab.HOME || tab == Tab.HISTORY)
        Scaffold(
            containerColor = EisenColors.Background,
            snackbarHost = {
                if (!reserveUndo) EisenSnackbarHost(Modifier.padding(bottom = if (showsFood(model)) 72.dp else 0.dp))
            },
            bottomBar = {
                Column {
                    if (reserveUndo) EisenSnackbarHost(if (rail) Modifier.navigationBarsPadding() else Modifier)
                    if (visible && !rail) DestinationBar(model, selected, stacked, dispatch)
                }
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                // Each tab keeps its scroll position and open sections while another one shows.
                screens.SaveableStateProvider(tab) {
                    when (tab) {
                        Tab.HOME -> if (model.habitsOpen) {
                            habitPages.SaveableStateProvider("habits") {
                                io.github.alexanderop.eisen.feature.habits.ui.HabitsScreen(model, dispatch) { habitForm = it }
                            }
                        } else if (live != null && model.liveMinimised) {
                            LiveToday(model, live, dispatch) { TodayBar(model, dispatch) }
                        } else TodayPage(model, dispatch, selectedExercise)
                        Tab.WORKOUTS -> WorkoutsScreen(model, dispatch) { back -> Planner(model, dispatch, null, back) }
                        Tab.TIMER -> TimerScreen(model, dispatch)
                        Tab.FOOD -> FoodScreen(model, dispatch)
                        Tab.HISTORY -> androidx.compose.runtime.key(model.nav.progressTop) {
                            HistoryScreen(model, dispatch) { WorkoutCaloriesAction(model, it, dispatch) }
                        }
                        Tab.SETTINGS -> SettingsPage(if (saved) model else model.copy(dataNotice = null), dispatch, selectedExercise)
                    }
                }
                // The weight is logged from the Food diary, from Progress and from Today.
                WeightSheet(model, dispatch)
                // The weight to reach is set from Progress.
                if (model.weight.target) TargetSheet(model, dispatch)
            }
        }
    }
}

@Composable
private fun DestinationBar(model: Model, selected: Tab, stacked: Boolean, dispatch: (Msg) -> Unit) {
    if (stacked) {
        Surface(color = EisenColors.Card) {
            Row(Modifier.fillMaxWidth().navigationBarsPadding(), verticalAlignment = Alignment.CenterVertically) {
                for (pair in BAR_TABS.chunked(2)) {
                    if (pair.first() == Tab.FOOD) QuickActions(model, dispatch)
                    Column(Modifier.weight(1f)) {
                        for (item in pair) {
                            val current = selected == item
                            Row(
                                Modifier.fillMaxWidth().selectable(current, role = Role.Tab) {
                                    dispatch(Msg.Nav.SelectTab(item))
                                }.heightIn(min = 48.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                LeadingIcon(item.icon, if (current) EisenColors.Primary else EisenColors.MutedForeground)
                                Text(stringResource(item.label), style = MaterialTheme.typography.labelLarge,
                                    textDecoration = if (current) TextDecoration.Underline else null,
                                    color = if (current) EisenColors.Primary else EisenColors.Foreground)
                            }
                        }
                    }
                }
            }
        }
        return
    }
    NavigationBar(containerColor = EisenColors.Card) {
        for (item in BAR_TABS) {
            if (item == Tab.FOOD) QuickActions(model, dispatch, Modifier.weight(1f))
            NavigationBarItem(
                selected = selected == item,
                onClick = { dispatch(Msg.Nav.SelectTab(item)) },
                icon = { Icon(item.icon, null) },
                label = { Text(stringResource(item.label)) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = EisenColors.OnPrimary,
                    selectedTextColor = EisenColors.Primary,
                    indicatorColor = EisenColors.Primary,
                    unselectedIconColor = EisenColors.MutedForeground,
                    unselectedTextColor = EisenColors.MutedForeground,
                ),
            )
        }
    }
}

/**
 * Carries out the one-shot UI events `update` asks for: haptics, the system permission dialogs and
 * the share sheet. The answers go back as Msgs. Snackbars are shown by the runtime's queue.
 */
@Composable
private fun UiEvents(dispatch: (Msg) -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val haptics by rememberUpdatedState(rememberHaptics())
    val scope = rememberCoroutineScope()
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        dispatch(Msg.Rest.NotificationPermission(granted))
    }
    var offerAlerts by rememberSaveable { mutableStateOf(false) }
    if (offerAlerts) {
        // Every way out answers: a timer waits for it to start.
        fun answer(ask: Boolean) {
            offerAlerts = false
            if (ask) notifications.launch(Manifest.permission.POST_NOTIFICATIONS) else dispatch(Msg.Rest.NotificationPermission(false))
        }
        AlertDialog(
            onDismissRequest = { answer(ask = false) },
            title = { Text(stringResource(R.string.ui_show_timers_on_your_lock_screen)) },
            text = { Text(stringResource(R.string.ui_allow_notifications_to_follow_rest_and_training_timers_outside_ei)) },
            confirmButton = {
                TextButton(onClick = { answer(ask = true) }) { Text(stringResource(R.string.shared_continue)) }
            },
            dismissButton = { TextButton(onClick = { answer(ask = false) }) { Text(stringResource(R.string.ui_not_now)) } },
        )
    }
    val health = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted ->
        dispatch(Msg.Health.PermissionResult(HealthSync.WRITE_PERMISSION in granted, HealthSync.FOOD_PERMISSION in granted, HealthSync.WEIGHT_PERMISSION in granted))
    }
    var stepRequest by rememberSaveable { mutableStateOf<String?>(null) }
    val stepPermission = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted ->
        stepRequest?.let { dispatch(Msg.Steps.Permission(it, HealthSync.READ_STEPS in granted)) }
        stepRequest = null
    }
    var importId by rememberSaveable { mutableStateOf<String?>(null) }
    val importWorkouts = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted ->
        importId?.let { dispatch(Msg.Health.ImportPermission(it, HealthSync.READ_EXERCISE in granted)) }
        importId = null
    }
    var photoId by rememberSaveable { mutableStateOf<String?>(null) }
    val request = Eisen.model.food.photo
    if (request != null && request.id == photoId && Eisen.model.food.waitingForPhoto()) {
        key(request.id) { PhotoLauncher(request, dispatch) }
    }
    LaunchedEffect(Unit) {
        Eisen.uiEvents.collect { event ->
            when (event) {
                is UiEvent.Haptic -> haptics.perform(event.feel.haptic())
                UiEvent.RequestNotificationPermission -> offerAlerts = true
                is UiEvent.RequestStepsPermission -> {
                    stepRequest = event.id
                    runCatching { stepPermission.launch(setOf(HealthSync.READ_STEPS)) }.onFailure {
                        stepRequest = null
                        dispatch(Msg.Steps.Permission(event.id, false))
                    }
                }
                is UiEvent.RequestImportPermission -> {
                    importId = event.id
                    runCatching { importWorkouts.launch(HealthSync.IMPORT_PERMISSIONS) }.onFailure {
                        importId = null
                        dispatch(Msg.Health.ImportPermission(event.id, false))
                    }
                }
                UiEvent.RequestHealthPermission ->
                    runCatching { health.launch(HealthSync.PERMISSIONS) }.onFailure { dispatch(Msg.Health.PermissionRequestFailed) }
                is UiEvent.ShareBackup -> scope.launch {
                    runCatching { shareBackup(context, event.fileName, event.state) }.onFailure { dispatch(Msg.Data.SendFailed) }
                }
                is UiEvent.CopyText -> runCatching {
                    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Eisen", event.text))
                }
                is UiEvent.ShareText -> runCatching {
                    val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, event.text) }
                    context.startActivity(Intent.createChooser(send, null))
                }
                UiEvent.ScanBarcode -> activity?.let { BarcodeScanner.scan(it, dispatch) } ?: dispatch(Msg.Food.ScanFailed(ScanFailure.UNAVAILABLE))
                is UiEvent.TakePhoto -> photoId = Eisen.model.food.photo?.id
                is UiEvent.Snackbar, is UiEvent.DismissSnackbar -> Unit
            }
        }
    }
}

/** A separate activity-result registration for each request, restored without launching twice. */
@Composable
private fun PhotoLauncher(request: PendingPhoto, dispatch: (Msg) -> Unit) {
    val context = LocalContext.current.applicationContext
    val id = request.id
    fun finish(answer: Msg.Food) {
        if (request.source == PhotoSource.CAMERA) LabelReader.discard(context, id)
        dispatch(Msg.Food.PhotoResult(id, answer))
    }
    fun read(uri: Uri?) {
        if (uri == null) return finish(Msg.Food.PhotoCancelled)
        dispatch(Msg.Food.PhotoResult(id, Msg.Food.PhotoChosen))
        when (request.purpose) {
            PhotoFor.LABEL -> LabelReader.read(context, uri) { text ->
                finish(if (text != null) Msg.Food.LabelRecognized(text) else Msg.Food.LabelFailed(PhotoFailure.UNREADABLE))
            }
            PhotoFor.DISH -> DishReader.read(
                context, uri, done = { finish(Msg.Food.DishRead(it)) },
                unreadable = { finish(Msg.Food.DishFailed(DishFailure.UNREADABLE)) },
                failed = { finish(Msg.Food.DishFailed(DishFailure.MODEL)) },
            )
        }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        read(if (taken) LabelReader.cameraUri(context, id) else null)
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia(), ::read)
    var launched by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(id) {
        if (launched) return@LaunchedEffect
        launched = true
        runCatching {
            when (request.source) {
                PhotoSource.CAMERA -> camera.launch(LabelReader.cameraUri(context, id))
                PhotoSource.PICKER -> picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        }.onFailure {
            finish(if (request.purpose == PhotoFor.DISH) Msg.Food.DishFailed(DishFailure.NO_APP) else Msg.Food.LabelFailed(PhotoFailure.NO_APP))
        }
    }
}

private fun Feel.haptic(): Haptic = when (this) {
    Feel.TAP -> Haptic.TAP
    Feel.WARNING -> Haptic.WARNING
    Feel.SUCCESS -> Haptic.SUCCESS
    Feel.DONE -> Haptic.DONE
}

/** Writes the backup into the folder the FileProvider shares and opens the share sheet with it. */
private suspend fun shareBackup(context: Context, name: String, state: io.github.alexanderop.eisen.app.state.AppState) {
    val file = withContext(Dispatchers.IO) {
        val folder = File(context.cacheDir, "backups")
        // Only the newest file is kept, so old backups do not pile up in the cache.
        folder.mkdirs()
        folder.listFiles()?.forEach { it.delete() }
        File(folder, name).apply { writeBytes(Backups.encode(state)) }
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "application/json"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TITLE, name)
        clipData = ClipData.newRawUri(name, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, null))
}

/**
 * While the workout or an interval timer shows, it also shows on top of the lock screen: the next
 * set is one tap away without unlocking the phone. Every other screen stays behind the lock.
 */
@Composable
private fun ShowOverLockScreen() {
    val activity = LocalActivity.current ?: return
    DisposableEffect(activity) {
        activity.setShowWhenLocked(true)
        onDispose { activity.setShowWhenLocked(false) }
    }
}

@Composable
private fun WithHeart(model: Model, running: Boolean = true, content: @Composable () -> Unit) {
    val heart = model.heart
    if (!running || heart.monitor == null) return content()
    Column(Modifier.fillMaxSize().statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        val trace = when {
            model.timerRun != null -> model.timerRun?.heart
            model.state.liveTraining != null -> heart.activity ?: model.state.liveTraining?.heart
            else -> heart.lift ?: model.state.active?.heart
        }
        io.github.alexanderop.eisen.feature.timer.ui.PulseLine(heart, trace)
        Box(Modifier.weight(1f)) { content() }
    }
}
