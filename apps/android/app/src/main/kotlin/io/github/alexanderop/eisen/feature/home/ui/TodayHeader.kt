package io.github.alexanderop.eisen.feature.home.ui

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.awards.ui.LevelChip
import io.github.alexanderop.eisen.feature.workout.activityDuration
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TodayBar(model: Model, dispatch: (Msg) -> Unit, level: Boolean = true, edit: (() -> Unit)? = null) {
    var planner by rememberSaveable { mutableStateOf(false) }
    val day = LocalDate.ofEpochDay(planningToday(model))
    val format = stringResource(if (edit == null) R.string.ui_eeee_mmm_d else R.string.ui_mmm_d)
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                TextButton(onClick = { planner = true }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                    Text(day.format(DateTimeFormatter.ofPattern(format, androidx.compose.ui.platform.LocalConfiguration.current.locales[0])),
                        Modifier.weight(1f, fill = false), color = Color.White, fontWeight = FontWeight.SemiBold)
                    Icon(Icons.ChevronDown, stringResource(R.string.shared_week_planner), Modifier.size(18.dp), tint = Color.White)
                }
            }
            if (level) LevelChip(model, dispatch)
            if (edit != null && model.state.todayLayout?.rows?.none { "@habits" in it } == true)
                ActionIcon(Icons.Check, stringResource(R.string.habit_title), onClick = { dispatch(Msg.Habits.Open) }, tint = Color.White)
            if (edit != null) ActionIcon(Icons.Pencil, stringResource(R.string.shared_edit_cards), onClick = edit, tint = Color.White)
            ActionIcon(Icons.Gear, stringResource(R.string.shared_settings), onClick = { dispatch(Msg.Nav.SelectTab(Tab.SETTINGS)) }, tint = Color.White)
        }
    }
    if (planner) {
        val close = { planner = false }
        ModalBottomSheet(onDismissRequest = close, sheetState = rememberFullSheetState(), containerColor = EisenColors.Card) {
            Planner(model, dispatch, close)
        }
    }
}

@Composable
internal fun TodayHeader(
    model: Model, view: TodayView, dispatch: (Msg) -> Unit, artwork: Boolean, level: Boolean,
    top: Boolean, edit: (() -> Unit)?,
) {
    val minute = localMinute(model)
    val moment = view.moment
    val image = when {
        moment == TodayMoment.REST -> R.drawable.today_rest
        moment == TodayMoment.FINISHED || minute >= 20 * 60 -> R.drawable.today_night
        moment == TodayMoment.READY || minute >= 17 * 60 -> R.drawable.today_sunset
        else -> R.drawable.today_morning
    }
    val name = model.state.greetingName.takeIf { it.isNotBlank() }?.let { ", $it" }.orEmpty()
    val title = when (moment) {
        TodayMoment.REST -> stringResource(R.string.ui_rest_day)
        TodayMoment.ACTIVE -> stringResource(R.string.shared_in_progress)
        TodayMoment.READY -> stringResource(R.string.ui_ready_to_train)
        TodayMoment.FINISHED -> stringResource(R.string.ui_nice_work_1_s, name)
        TodayMoment.PLAN -> when {
            minute < 720 -> if (name.isEmpty()) stringResource(R.string.ui_good_morning) else stringResource(R.string.ui_morning_1_s, name)
            minute < 1020 -> stringResource(R.string.ui_good_afternoon_1_s, name)
            else -> stringResource(R.string.ui_good_evening_1_s, name)
        }
    }
    val time = view.visit?.occurrence?.entry?.minute
    val description = when (moment) {
        TodayMoment.PLAN -> time?.let { stringResource(R.string.ui_your_session_is_at_1_s, clockLabel(it)) }
        TodayMoment.REST -> view.yesterday?.let { stringResource(R.string.ui_you_trained_for_1_s_yesterday, activityDuration(it.seconds)) }
        TodayMoment.FINISHED -> view.recap?.title
        else -> null
    }
    val compact = moment == TodayMoment.ACTIVE || moment == TodayMoment.READY
    Box(Modifier.fillMaxWidth()) {
        if (artwork) Image(painterResource(image), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        if (artwork) Box(Modifier.matchParentSize().background(Brush.verticalGradient(
            0f to Color.Black.copy(alpha = .46f), .38f to Color.Transparent,
            .71f to EisenColors.Background.copy(alpha = .65f), 1f to EisenColors.Background,
        )))
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 4.dp)) {
            if (top) TodayBar(model, dispatch, level, edit)
            Spacer(Modifier.height(when {
                !artwork -> 8.dp
                compact -> 48.dp
                else -> 68.dp
            }))
            Text(title, Modifier.semantics { heading() }, fontWeight = FontWeight.ExtraBold,
                fontSize = if (compact) 28.sp else 32.sp, lineHeight = 37.sp, letterSpacing = (-1).sp)
            description?.let { Text(it, Modifier.padding(top = 5.dp), color = EisenColors.Foreground) }
        }
    }
}
