package io.github.alexanderop.eisen.feature.timer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.app.elm.Heart
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.core.HeartTrace
import io.github.alexanderop.eisen.core.ui.ChipChoice
import io.github.alexanderop.eisen.core.ui.ChoiceGroup
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.HeartTrend
import io.github.alexanderop.eisen.core.ui.Icons
import io.github.alexanderop.eisen.core.ui.Wheel
import io.github.alexanderop.eisen.core.ui.WheelBox
import io.github.alexanderop.eisen.core.ui.formatClock
import io.github.alexanderop.eisen.core.ui.largeText
import io.github.alexanderop.eisen.core.zone
import io.github.alexanderop.eisen.core.zoneRange
import io.github.alexanderop.eisen.feature.timer.DEFAULT_HEART_GOAL
import io.github.alexanderop.eisen.feature.timer.DEFAULT_HEART_TOP
import io.github.alexanderop.eisen.feature.timer.HEART_GOAL_GAP
import io.github.alexanderop.eisen.feature.timer.HEART_RANGE_GAP
import io.github.alexanderop.eisen.feature.timer.MAX_HEART_TOP
import io.github.alexanderop.eisen.feature.timer.heartGoal
import io.github.alexanderop.eisen.feature.timer.heartGoalText
import io.github.alexanderop.eisen.feature.timer.heartStops
import io.github.alexanderop.eisen.feature.timer.HeartGoal
import io.github.alexanderop.eisen.feature.timer.MAX_WORK_HEART
import io.github.alexanderop.eisen.feature.timer.MIN_REST_HEART
import io.github.alexanderop.eisen.feature.timer.MIN_WORK_HEART
import io.github.alexanderop.eisen.feature.timer.PulseState
import io.github.alexanderop.eisen.feature.timer.PulseView
import io.github.alexanderop.eisen.feature.timer.TimerConfig
import io.github.alexanderop.eisen.feature.timer.TimerPhase
import io.github.alexanderop.eisen.feature.timer.TimerRun
import io.github.alexanderop.eisen.feature.timer.TimerView
import io.github.alexanderop.eisen.feature.timer.hasHeartRest
import io.github.alexanderop.eisen.feature.timer.heartByRound
import io.github.alexanderop.eisen.feature.timer.pulseView
import io.github.alexanderop.eisen.feature.timer.restHeartGoal
import io.github.alexanderop.eisen.feature.workout.ui.PrimaryButton
import io.github.alexanderop.eisen.feature.workout.ui.WorkoutSheet
import io.github.alexanderop.eisen.feature.workout.ui.filledHeart
import io.github.alexanderop.eisen.feature.workout.ui.outlineHeart

/** "Zone 4 · 160–180" where the goal is one of the lifter's zones, else "160–180". */
@Composable
private fun goalName(goal: HeartGoal, heart: Heart): String {
    val zones = heart.zones ?: return heartGoalText(goal)
    val zone = (2..5).firstOrNull { zoneGoal(it, zones, heart.maximum ?: return@firstOrNull false) == goal.copy(rest = null) } ?: return heartGoalText(goal)
    return stringResource(R.string.strength_heart_zone, zone) + " · " + heartGoalText(goal)
}

/** A zone as a goal. The last one has no limit: over it there is nothing to ease back into. */
private fun zoneGoal(zone: Int, zones: List<Int>, maximum: Int): HeartGoal? {
    val range = zoneRange(zone, zones, maximum)
    return heartGoal(HeartGoal(range.first, range.last.takeIf { zone < 5 }))
}

/** The value of the "Heart rate" row in a timer's setup. */
@Composable
internal fun heartGoalSummary(heart: Heart, config: TimerConfig): String {
    val goal = config.heart
    val rest = restHeartGoal(config)
    return when {
        heart.monitor == null -> stringResource(R.string.heart_goal_connect)
        goal == null -> stringResource(R.string.heart_goal_off)
        rest != null -> stringResource(R.string.heart_goal_row_rest, goalName(goal, heart), rest)
        else -> stringResource(R.string.heart_goal_row, goalName(goal, heart))
    }
}

/**
 * The goal of a timer: a zone or a range of the lifter's own to hold in the work and, where the breaks are long enough,
 * the pulse not to fall under in them. Without a monitor it finds one first. Nothing changes until "Set goal".
 * [resting] opens on the rest.
 */
@Composable
internal fun HeartGoalSheet(heart: Heart, config: TimerConfig, dispatch: (Msg) -> Unit, resting: Boolean = false, onSet: (HeartGoal?) -> Unit, onClose: () -> Unit) {
    WorkoutSheet(stringResource(R.string.heart_goal_title), onClose) { close ->
        if (heart.monitor == null) {
            MonitorPicker(heart, dispatch)
            return@WorkoutSheet
        }
        val saved = config.heart
        var work by rememberSaveable { mutableIntStateOf(saved?.work ?: DEFAULT_HEART_GOAL) }
        var top by rememberSaveable { mutableStateOf(if (saved == null) DEFAULT_HEART_TOP else saved.top) }
        var rest by rememberSaveable { mutableStateOf(saved?.rest) }
        var restShown by rememberSaveable { mutableStateOf(resting && saved != null) }
        var zonesShown by rememberSaveable { mutableStateOf(false) }
        if (zonesShown) {
            BackHandler { zonesShown = false }
            ZoneSetup(heart, dispatch)
            PrimaryButton(stringResource(R.string.shared_done)) { zonesShown = false }
            return@WorkoutSheet
        }
        /** The limit stays over the start and the rest under it, wherever the start goes. */
        fun set(goal: HeartGoal) {
            val next = heartGoal(goal) ?: return
            work = next.work
            top = next.top
            rest = next.rest
        }
        val goal = HeartGoal(work, top, rest)
        val breaks = hasHeartRest(config)
        val editsRest = breaks && restShown
        val off = stringResource(R.string.shared_off)
        if (breaks) {
            val workLabel = stringResource(R.string.heart_goal_work, heartGoalText(goal))
            val restLabel = stringResource(R.string.heart_goal_rest, rest?.toString() ?: off)
            ChoiceGroup(listOf(false, true), restShown, { if (it) restLabel else workLabel }, { restShown = it }, neutral = true)
        }
        Text(
            stringResource(if (editsRest) R.string.heart_goal_rest_hint else if (heartByRound(config)) R.string.heart_goal_by_round else R.string.heart_goal_whole),
            color = EisenColors.MutedForeground,
        )
        if (editsRest) {
            BpmWheel(stringResource(R.string.heart_goal_not_under), rest ?: 0, listOf(0) + heartStops(MIN_REST_HEART, work - HEART_GOAL_GAP, rest), off, Modifier.fillMaxWidth()) { rest = it.takeIf { bpm -> bpm > 0 } }
        } else {
            val zones = heart.zones
            val maximum = heart.maximum
            if (zones != null && maximum != null) {
                val goals = (2..5).associateWith { zoneGoal(it, zones, maximum) }
                val labels = goals.mapValues { (zone, range) -> stringResource(R.string.strength_heart_zone, zone) + " · " + range?.let(::heartGoalText).orEmpty() }
                ChipChoice(stringResource(R.string.heart_goal_zone), (2..5).toList(), goals.keys.firstOrNull { goals[it] == goal.copy(rest = null) }, { labels.getValue(it) }, { zone ->
                    goals[zone]?.let { set(it.copy(rest = rest)) }
                })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BpmWheel(stringResource(R.string.heart_goal_at_least), work, heartStops(MIN_WORK_HEART, MAX_WORK_HEART, work), off, Modifier.weight(1f)) { set(goal.copy(work = it)) }
                BpmWheel(stringResource(R.string.heart_goal_not_over), top ?: 0, listOf(0) + heartStops(work + HEART_RANGE_GAP, MAX_HEART_TOP, top), off, Modifier.weight(1f)) { set(goal.copy(top = it.takeIf { bpm -> bpm > 0 })) }
            }
            TextButton(onClick = { zonesShown = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(if (zones == null) R.string.heart_goal_zones_set_up else R.string.heart_goal_zones_edit), color = EisenColors.Foreground, fontWeight = FontWeight.Bold)
            }
        }
        PrimaryButton(stringResource(R.string.heart_goal_set)) {
            onSet(goal)
            close()
        }
        TextButton(
            onClick = {
                onSet(null)
                close()
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) { Text(stringResource(if (saved == null) R.string.heart_goal_without else R.string.heart_goal_remove), color = EisenColors.Foreground, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun BpmWheel(label: String, value: Int, choices: List<Int>, off: String, modifier: Modifier, onChange: (Int) -> Unit) {
    WheelBox(label, modifier) {
        Wheel(
            labels = remember(choices, off) { choices.map { if (it == 0) off else "$it" } },
            selected = choices.indexOf(value).coerceAtLeast(0),
            onSettle = { onChange(choices[it]) },
            label = label,
            spoken = { if (choices[it] == 0) off else "${choices[it]} bpm" },
            rowHeight = 48.dp,
        )
    }
}

private class PulseText(val head: String, val detail: String?, val tint: Color = EisenColors.Foreground, val check: Boolean = false)

@Composable
private fun pulseText(pulse: PulseView, config: TimerConfig, bpm: Int, zones: List<Int>?): PulseText? {
    val goal = config.heart?.let(::heartGoalText).orEmpty()
    val rest = restHeartGoal(config) ?: 0
    val byRound = heartByRound(config)
    return when (pulse.state) {
        PulseState.NO_GOAL -> zones?.let { PulseText(stringResource(R.string.strength_heart_zone, zone(bpm, it)), null) }
        PulseState.READY -> PulseText(stringResource(R.string.heart_goal_number, goal), stringResource(if (byRound) R.string.heart_goal_each_round else R.string.heart_goal_whole_timer))
        PulseState.CLIMBING -> PulseText(
            stringResource(R.string.heart_goal_to_go, pulse.gap),
            if (pulse.held > 0) stringResource(R.string.heart_goal_held, formatClock(pulse.held)) else stringResource(R.string.heart_goal_number, goal),
        )
        PulseState.AT_GOAL -> PulseText(
            stringResource(R.string.heart_goal_at),
            stringResource(if (byRound) R.string.heart_goal_this_round else R.string.heart_goal_in_total, formatClock(pulse.held)), check = true,
        )
        PulseState.OVER -> PulseText(stringResource(R.string.heart_goal_ease_off), stringResource(R.string.heart_goal_over, pulse.gap, config.heart?.top ?: 0), EisenColors.Warn)
        PulseState.RECOVERING -> PulseText(stringResource(R.string.heart_goal_recover), stringResource(R.string.heart_goal_down, pulse.gap))
        PulseState.ABOVE_REST -> PulseText(stringResource(R.string.heart_goal_above, rest), stringResource(R.string.heart_goal_spare, pulse.gap), check = true)
        PulseState.UNDER_REST -> PulseText(stringResource(R.string.heart_goal_keep_moving), stringResource(R.string.heart_goal_under, pulse.gap, rest), EisenColors.Warn)
    }
}

/**
 * The live pulse of a plain timer under its clock: the number, what it means for the goal, and a bar with a mark where
 * the goal is. Without a goal it shows the zone, or the last minute where no maximum is set. A tap changes the goal.
 * [small] leaves out the numbers under the bar.
 */
@Composable
internal fun PulseCard(heart: Heart, run: TimerRun, view: TimerView, small: Boolean, onClick: () -> Unit) {
    val config = run.config
    val bpm = heart.bpm
    val pulse = bpm?.let { pulseView(config, view, run.heart, it) }
    val text = if (bpm == null || pulse == null) PulseText(stringResource(R.string.heart_goal_no_signal), heart.status ?: stringResource(R.string.strength_heart_connecting))
    else pulseText(pulse, config, bpm, heart.zones)
    val change = stringResource(R.string.heart_goal_change)
    val warns = pulse?.state == PulseState.UNDER_REST || pulse?.state == PulseState.OVER
    Surface(
        onClick = onClick,
        modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth().semantics { onClick(change, null) },
        shape = RoundedCornerShape(18.dp),
        color = EisenColors.Card,
        contentColor = EisenColors.Foreground,
        border = BorderStroke(if (warns) 2.dp else 1.dp, if (warns) EisenColors.Warn else if (pulse?.state == PulseState.AT_GOAL) EisenColors.Foreground else EisenColors.Border),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = if (small) 8.dp else 12.dp), verticalArrangement = Arrangement.spacedBy(if (small) 6.dp else 12.dp)) {
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PulseHeart(bpm != null, if (small) 22.dp else 28.dp)
                    val size = if (small) 32.sp else 46.sp
                    Text(
                        bpm?.toString() ?: "–",
                        Modifier.semantics { if (bpm != null) contentDescription = "$bpm bpm" },
                        fontSize = size, lineHeight = size, fontWeight = FontWeight.Black, letterSpacing = (-0.03).em,
                        color = if (bpm == null) EisenColors.MutedForeground else EisenColors.Foreground,
                        style = Numbers,
                    )
                }
                if (text != null) Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (text.check) Icon(Icons.Check, contentDescription = null, Modifier.size(18.dp))
                        Text(text.head, color = text.tint, fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.ExtraBold, style = Numbers)
                    }
                    text.detail?.let { Text(it, color = EisenColors.MutedForeground, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, style = Numbers) }
                }
            }
            val goal = config.heart
            val zones = heart.zones
            val trace = run.heart
            when {
                goal != null -> GoalBar(bpm, goal, restHeartGoal(config), view.phase == TimerPhase.REST && (heartByRound(config) || restHeartGoal(config) != null), numbers = !small)
                zones != null -> ZoneBar(bpm?.let { zone(it, zones) }, numbers = !small)
                bpm != null && trace != null && trace.points.isNotEmpty() -> HeartTrend(trace, Modifier.fillMaxWidth().height(if (small) 16.dp else 36.dp))
            }
        }
    }
}

private val Numbers = TextStyle(fontFeatureSettings = "tnum")

@Composable
private fun PulseHeart(live: Boolean, size: Dp) = Icon(
    if (live) filledHeart else outlineHeart, contentDescription = null, Modifier.size(size),
    tint = if (live) EisenColors.Destructive else EisenColors.MutedForeground,
)

/** The pulse as a red bar with a mark at both ends of the [goal] and at [rest]. What counts now is bright. */
@Composable
private fun GoalBar(bpm: Int?, goal: HeartGoal, rest: Int?, resting: Boolean, numbers: Boolean) {
    val low = minOf(goal.work - 60, (rest ?: goal.work) - 20)
    val high = (goal.top ?: goal.work) + 20
    fun at(value: Int) = ((value - low).toFloat() / (high - low)).coerceIn(0f, 1f)
    val top = goal.top ?: goal.work
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val width = maxWidth
        Column {
            Box(Modifier.fillMaxWidth().height(18.dp), contentAlignment = Alignment.CenterStart) {
                Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(EisenColors.Border)) {
                    if (goal.top != null) Box(Modifier.offset(x = width * at(goal.work)).width(width * (at(top) - at(goal.work))).fillMaxHeight().background(EisenColors.MutedForeground.copy(alpha = if (resting) 0.25f else 0.55f)))
                    if (bpm != null) Box(Modifier.fillMaxWidth(at(bpm).coerceAtLeast(0.02f)).fillMaxHeight().clip(CircleShape).background(EisenColors.Destructive))
                }
                for (mark in listOfNotNull(goal.work, goal.top, rest)) {
                    val current = (mark == rest) == resting
                    Box(Modifier.offset(x = width * at(mark) - 4.dp).width(8.dp).height(18.dp).background(EisenColors.Card), contentAlignment = Alignment.Center) {
                        Box(Modifier.width(4.dp).height(if (current) 18.dp else 12.dp).clip(CircleShape).background(if (current) EisenColors.Foreground else EisenColors.MutedForeground))
                    }
                }
            }
            // The range has one label under its middle: at its ends they would run into each other.
            if (numbers) Box(Modifier.fillMaxWidth()) {
                BarLabel(goal.top?.let { "${goal.work}–$it" } ?: "${goal.work}", width * ((at(goal.work) + at(top)) / 2), !resting)
                if (rest != null) BarLabel("$rest", width * at(rest), resting)
            }
        }
    }
}

@Composable
private fun BarLabel(text: String, middle: Dp, current: Boolean) = Text(
    text, Modifier.offset(x = middle - 40.dp).width(80.dp), textAlign = TextAlign.Center, fontSize = 13.sp, fontWeight = FontWeight.Bold,
    color = if (current) EisenColors.Foreground else EisenColors.MutedForeground, style = Numbers, maxLines = 1,
)

/** The five zones with the current one lit. */
@Composable
private fun ZoneBar(zone: Int?, numbers: Boolean) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (step in 1..5) Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(4.dp)).background(if (step == zone) EisenColors.Destructive else EisenColors.Border))
            if (numbers) Text("$step", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (step == zone) EisenColors.Foreground else EisenColors.MutedForeground)
        }
    }
}

/** The live pulse in one line, over a WOD, a boxing round or a session, which need the rest of the screen. */
@Composable
fun PulseLine(heart: Heart, trace: HeartTrace?) {
    val bpm = heart.bpm
    val label = if (bpm == null) heart.status ?: stringResource(R.string.strength_heart_connecting)
    else stringResource(R.string.strength_heart_bpm, bpm) + (heart.zones?.let { " · " + stringResource(R.string.strength_heart_zone, zone(bpm, it)) } ?: "")
    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PulseHeart(bpm != null, 20.dp)
        Text(label, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleLarge, color = if (bpm == null) EisenColors.MutedForeground else EisenColors.Foreground)
        if (bpm != null && trace != null && !largeText()) HeartTrend(trace)
    }
}
