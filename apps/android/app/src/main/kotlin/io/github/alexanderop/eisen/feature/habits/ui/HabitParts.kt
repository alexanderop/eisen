package io.github.alexanderop.eisen.feature.habits.ui

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.habits.*
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle

internal val HabitColor.tint: Color get() = when (this) {
    HabitColor.PURPLE -> Color(0xFFB4A3FF)
    HabitColor.BLUE -> Color(0xFF7CBDF8)
    HabitColor.GREEN -> Color(0xFFAADE73)
    HabitColor.ORANGE -> Color(0xFFFFAB65)
    HabitColor.RED -> Color(0xFFFF8995)
    HabitColor.TEAL -> Color(0xFF71DAC6)
    HabitColor.YELLOW -> Color(0xFFFCD460)
    HabitColor.PINK -> Color(0xFFF39DE0)
}

/** The habit's colour as a ground its picture stands on. */
internal val HabitColor.ground: Color get() = tint.copy(alpha = .16f).compositeOver(EisenColors.Card)

/** A picture on a full [tint]. */
internal val HabitInk = Color(0xFF101218)

@get:StringRes
internal val HabitColor.label: Int get() = when (this) {
    HabitColor.PURPLE -> R.string.habit_purple
    HabitColor.BLUE -> R.string.habit_blue
    HabitColor.GREEN -> R.string.habit_green
    HabitColor.ORANGE -> R.string.habit_orange
    HabitColor.RED -> R.string.habit_red
    HabitColor.TEAL -> R.string.habit_teal
    HabitColor.YELLOW -> R.string.habit_yellow
    HabitColor.PINK -> R.string.habit_pink
}

@get:StringRes
internal val HabitSource.explained: Int? get() = when (this) {
    HabitSource.MANUAL -> null
    HabitSource.PROTEIN, HabitSource.CALORIES -> R.string.habit_from_food
    HabitSource.STEPS -> R.string.habit_from_steps
    HabitSource.STRENGTH -> R.string.habit_from_strength
    HabitSource.WORKOUT -> R.string.habit_from_workout
}

/** The solid pictures of the habits. Each is parsed the first time it shows. */
private object HabitArt {
    private var paths: Map<String, String>? = null
    private val icons = HashMap<HabitIcon, ImageVector>()

    fun of(context: Context, icon: HabitIcon): ImageVector = icons.getOrPut(icon) {
        val all = paths ?: context.assets.open("habits/icons.txt").bufferedReader().useLines { lines ->
            lines.associate { it.substringBefore(' ') to it.substringAfter(' ') }
        }.also { paths = it }
        ImageVector.Builder("Habit${icon.name}", 24.dp, 24.dp, 256f, 256f)
            .addPath(PathParser().parsePathString(all[icon.name].orEmpty()).toNodes(), fill = SolidColor(Color.Black))
            .build()
    }
}

@Composable
internal fun habitPicture(icon: HabitIcon): ImageVector {
    val context = LocalContext.current
    return remember(icon) { HabitArt.of(context, icon) }
}

@Composable
internal fun rememberIconWords(): HabitIconWords {
    val rows = stringArrayResource(R.array.habit_icon_words)
    return remember(LocalConfiguration.current) { HabitIconWords(rows.toList()) }
}

/** The habit's picture on its own colour. The lifter's accent says [done], as it does for a training day. */
@Composable
internal fun HabitMark(icon: HabitIcon, color: HabitColor, modifier: Modifier = Modifier, size: Dp = 48.dp, done: Boolean = false, shape: Shape = RoundedCornerShape(size * .3f)) {
    Box(modifier.size(size)) {
        Box(Modifier.matchParentSize().clip(shape).background(color.ground), contentAlignment = Alignment.Center) {
            Icon(habitPicture(icon), null, Modifier.size(size * .58f), tint = color.tint)
        }
        if (done) Box(Modifier.align(Alignment.BottomEnd).offset(3.dp, 3.dp).size(20.dp).clip(CircleShape).background(EisenColors.Primary), contentAlignment = Alignment.Center) {
            Icon(Icons.Check, null, Modifier.size(14.dp), tint = EisenColors.OnPrimary)
        }
    }
}

internal fun todayDate(model: Model): LocalDate = LocalDate.ofEpochDay(planningToday(model))

@Composable
internal fun amount(value: Double): String {
    val locale = LocalConfiguration.current.locales[0]
    return remember(value, locale) { NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 2 }.format(value) }
}

@Composable
internal fun statusLabel(status: HabitStatus) = stringResource(when (status) {
    HabitStatus.NOT_DUE -> R.string.habit_not_due
    HabitStatus.OPEN -> R.string.habit_open
    HabitStatus.COMPLETE -> R.string.habit_done
    HabitStatus.MISSED -> R.string.habit_missed
    HabitStatus.IN_PROGRESS -> R.string.habit_pending
})

@Composable
internal fun scheduleLabel(rule: HabitRule): String {
    val locale = LocalConfiguration.current.locales[0]
    return rule.weeklyDays?.let { stringResource(R.string.habit_weekly_days, it) }
        ?: if (rule.weekdays.size == 7) stringResource(R.string.habit_every_day)
        else rule.weekdays.sorted().joinToString(", ") { DayOfWeek.of(it).getDisplayName(TextStyle.SHORT, locale) }
}

@Composable
internal fun ruleLabel(rule: HabitRule): String {
    val sessions = rule.source == HabitSource.STRENGTH || rule.source == HabitSource.WORKOUT
    val goal = when {
        sessions -> stringResource(R.string.habit_sum_session)
        rule.kind != HabitKind.CHECK -> stringResource(
            if (rule.direction == HabitDirection.AVOID) R.string.habit_sum_most else R.string.habit_sum_least, amount(rule.target), rule.unit).trim()
        rule.direction == HabitDirection.AVOID -> stringResource(R.string.habit_none_at_all)
        else -> return scheduleLabel(rule)
    }
    return "$goal · ${scheduleLabel(rule)}"
}

/** Everything a row, a tile or a card says about one habit on one day, read once. */
internal data class HabitView(val habit: Habit, val rule: HabitRule, val day: LocalDate, val reading: HabitDay, val done: Boolean, val week: HabitWeek?, val streak: Int) {
    val fraction: Float get() = when {
        done -> 1f
        week != null -> week.done.toFloat() / week.target
        rule.kind == HabitKind.CHECK || rule.target <= 0 -> 0f
        else -> ((reading.value ?: 0.0) / rule.target).toFloat().coerceIn(0f, 1f)
    }
    val counts: Boolean get() = rule.source == HabitSource.MANUAL && rule.kind != HabitKind.CHECK
}

internal fun habitView(model: Model, habit: Habit, day: LocalDate, logs: HabitLogs): HabitView? {
    val rule = habit.ruleOn(day.toString()) ?: return null
    val streak = if (rule.weeklyDays == null && rule.kind == HabitKind.CHECK) habitStreak(model, habit, logs).now else 0
    return HabitView(habit, rule, day, habitReading(model, habit, day, logs), habitDone(model, habit, day, logs), habitWeek(model, habit, day, logs), streak)
}

@Composable
internal fun HabitView.status(): String = when {
    week != null && !counts -> stringResource(R.string.habit_week_of, week.done, week.target)
    rule.kind != HabitKind.CHECK -> stringResource(
        if (rule.direction == HabitDirection.AVOID) R.string.habit_of_most else R.string.habit_of,
        amount(reading.value ?: 0.0), amount(rule.target), rule.unit).trim()
    reading.status == HabitStatus.MISSED && rule.direction == HabitDirection.AVOID -> stringResource(R.string.habit_slipped)
    streak > 1 && reading.status != HabitStatus.MISSED -> stringResource(R.string.habit_streak, streak)
    else -> statusLabel(reading.status)
}

@Composable
internal fun HabitView.actionLabel(): String = when {
    rule.source != HabitSource.MANUAL -> stringResource(R.string.habit_source_named, habit.name)
    counts -> stringResource(R.string.habit_increment_named, habit.name, amount(rule.step()))
    reading.status == HabitStatus.COMPLETE -> stringResource(R.string.habit_clear_named, habit.name)
    else -> stringResource(R.string.habit_complete_named, habit.name)
}

/** One tap: tick it, add to it, or go to where it is counted. */
internal fun HabitView.act(today: LocalDate, haptics: Haptics, dispatch: (Msg) -> Unit, view: () -> Unit) {
    fun record(value: Double?, undo: Boolean = false) = dispatch(Msg.Habits.Record(habit.id, day.toString(), value, undo))
    when {
        rule.source != HabitSource.MANUAL -> when {
            day != today || rule.source == HabitSource.STEPS -> view()
            rule.source == HabitSource.PROTEIN || rule.source == HabitSource.CALORIES -> dispatch(Msg.Food.Open)
            else -> dispatch(Msg.Nav.SelectTab(Tab.WORKOUTS))
        }
        counts -> {
            haptics.perform(Haptic.STEP)
            record(((reading.value ?: 0.0) + rule.step()).coerceAtMost(MAX_HABIT_VALUE), undo = true)
        }
        reading.status == HabitStatus.COMPLETE -> { haptics.toggle(false); record(null) }
        else -> { haptics.toggle(true); record(if (rule.direction == HabitDirection.AVOID) 0.0 else 1.0) }
    }
}

/** A small spring when a habit is ticked. Drawing only. */
@Composable
internal fun Modifier.ticked(done: Boolean): Modifier {
    val scale = remember { Animatable(1f) }
    val spec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    var before by remember { mutableStateOf(done) }
    LaunchedEffect(done) {
        if (done && !before) { scale.snapTo(.75f); scale.animateTo(1f, spec) }
        before = done
    }
    return scale(scale.value)
}

@Composable
internal fun HabitTick(view: HabitView, onClick: () -> Unit) {
    val label = view.actionLabel()
    val status = view.status()
    Box(Modifier.size(56.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick)
        .semantics { contentDescription = label; stateDescription = status }.ticked(view.done), contentAlignment = Alignment.Center) {
        if (view.done) Box(Modifier.size(46.dp).clip(CircleShape).background(EisenColors.Primary), contentAlignment = Alignment.Center) {
            Icon(Icons.Check, null, tint = EisenColors.OnPrimary)
        } else ProgressRing(view.fraction, EisenColors.Foreground, 46.dp, 4.dp) {
            if (view.counts) Icon(Icons.Plus, null, Modifier.size(20.dp))
            else if (view.rule.source != HabitSource.MANUAL) Icon(Icons.ChevronRight, null, Modifier.size(20.dp), tint = EisenColors.MutedForeground)
        }
    }
}

/** [count] equal targets that share the width while each keeps 48 dp, else half of them on a second line. */
@Composable
internal fun EvenTargets(count: Int, modifier: Modifier = Modifier, item: @Composable (index: Int, modifier: Modifier) -> Unit) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 48.dp * count && !largeText()) count else (count + 1) / 2
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (row in (0 until count).chunked(columns)) Row(Modifier.fillMaxWidth()) {
                for (index in row) item(index, Modifier.weight(1f))
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
