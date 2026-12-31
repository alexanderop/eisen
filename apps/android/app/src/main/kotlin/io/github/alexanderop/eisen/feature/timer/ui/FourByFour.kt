package io.github.alexanderop.eisen.feature.timer.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.app.elm.Heart
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.TimerSetup
import io.github.alexanderop.eisen.app.elm.TimerState
import io.github.alexanderop.eisen.app.elm.callsSummary
import io.github.alexanderop.eisen.core.HeartTrace
import io.github.alexanderop.eisen.core.bpm
import io.github.alexanderop.eisen.core.holdText
import io.github.alexanderop.eisen.core.second
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.timer.*
import io.github.alexanderop.eisen.feature.workout.ui.PrimaryButton
import io.github.alexanderop.eisen.feature.workout.ui.SecondaryButton
import io.github.alexanderop.eisen.feature.workout.ui.WorkoutSheet
import io.github.alexanderop.eisen.feature.workout.ui.filledHeart
import io.github.alexanderop.eisen.feature.workout.ui.outlineHeart
import kotlin.math.ceil

/*
 * The Norwegian 4×4: its card, setup, run and result. What the lifter should do is worked out in feature/timer/FourByFour.kt.
 */

private val Digits = TextStyle(fontFeatureSettings = "tnum")
private val UpArrow = pathIcon("More", "M12 20V4", "M5 11l7-7 7 7")
private val DownArrow = pathIcon("Less", "M12 4v16", "M5 13l7 7 7-7")
private val Steady = pathIcon("Hold", "M4 12h16")

/** The shape of the session for someone without ranges yet. */
private val SampleGoal = HeartGoal(157, 176, 130)

private fun laneColor(phase: TimerPhase) = if (phase == TimerPhase.WORK) EisenColors.Heat else EisenColors.Rest

/** The lane of [block] and, up to [until], the pulse. [x] and [y] turn seconds and beats into places. */
private fun DrawScope.lane(blocks: List<FourBlock>, goal: HeartGoal, block: FourBlock, from: Int, to: Int, alpha: Float, x: (Int) -> Float, y: (Float) -> Float) {
    val step = maxOf(1, (to - from) / 60)
    val seconds = (from..to step step).toList() + to
    val path = Path()
    seconds.forEachIndexed { index, second ->
        val high = y(fourLane(blocks, goal, second).high)
        if (index == 0) path.moveTo(x(second), high) else path.lineTo(x(second), high)
    }
    for (second in seconds.asReversed()) path.lineTo(x(second), y(fourLane(blocks, goal, second).low))
    path.close()
    drawPath(path, laneColor(block.phase).copy(alpha = alpha))
}

/** A line through the readings of [from] to [to]. A signal lost for more than five seconds leaves a gap. */
private fun DrawScope.pulse(trace: HeartTrace, from: Int, to: Int, width: Dp, x: (Int) -> Float, y: (Float) -> Float) {
    val path = Path()
    var last = -100
    for (point in trace.points) {
        val second = point.second
        if (second !in from..to) continue
        val at = Offset(x(second), y(point.bpm.toFloat()))
        if (second - last > 5) path.moveTo(at.x, at.y) else path.lineTo(at.x, at.y)
        last = second
    }
    drawPath(path, EisenColors.Destructive, style = androidx.compose.ui.graphics.drawscope.Stroke(width.toPx(), cap = StrokeCap.Round))
}

/** The whole session as one lane: the pulse it asks for, and the pulse there was. */
@Composable
private fun SessionLane(config: TimerConfig, height: Dp, modifier: Modifier = Modifier, trace: HeartTrace? = null, at: Int? = null) {
    val blocks = remember(config) { fourBlocks(config) }
    val goal = config.heart ?: SampleGoal
    val description = stringResource(R.string.four_session)
    Canvas(modifier.fillMaxWidth().height(height).semantics { contentDescription = description }) {
        val end = blocks.lastOrNull()?.end ?: return@Canvas
        val low = (goal.rest ?: goal.work) - 45f
        val high = (goal.top ?: goal.work) + 14f
        val x = { second: Int -> size.width * second / end }
        val y = { bpm: Float -> size.height * (1f - (bpm.coerceIn(low, high) - low) / (high - low)) }
        for (block in blocks) lane(blocks, goal, block, block.start, block.end - 1, if (trace == null) 0.75f else 0.35f, x, y)
        if (trace != null) pulse(trace, 0, end, 2.dp, x, y)
        if (at != null) drawLine(EisenColors.Foreground, Offset(x(at), 0f), Offset(x(at), size.height), 2.dp.toPx())
    }
}

/** The card on the Timers page, over the whole width as the lane needs it. */
@Composable
internal fun FourByFourCard(config: TimerConfig, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = EisenColors.Card, contentColor = EisenColors.Foreground),
        border = BorderStroke(1.dp, EisenColors.Border),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Box(Modifier.size(width = 28.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(EisenColors.Primary))
            Spacer(Modifier.height(12.dp))
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.Bottom) {
                Text(config.mode.title, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                Text(stringResource(R.string.four_minutes, minutes(config)), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = EisenColors.Primary)
            }
            Spacer(Modifier.height(4.dp))
            Text(modeLine(TimerMode.NORWEGIAN), fontSize = 14.sp, lineHeight = 18.sp, color = EisenColors.MutedForeground)
            Spacer(Modifier.height(14.dp))
            SessionLane(config, 48.dp, Modifier.clearAndSetSemantics {})
        }
    }
}

private fun minutes(config: TimerConfig): Int = ((timerSeconds(config) ?: 0) + 59) / 60

@Composable
internal fun FourByFourSetup(model: Model, setup: TimerSetup, dispatch: (Msg) -> Unit) {
    val config = setup.config
    val heart = model.heart
    val calls = model.state.settings.timerCalls
    val goal = fourByFourGoal(heart.maximum)
    var heartOpen by rememberSaveable { mutableStateOf(false) }
    var voiceOpen by rememberSaveable { mutableStateOf(false) }
    fun edit(changed: TimerConfig) = dispatch(Msg.Timer.Edit(changed))
    Column(Modifier.fillMaxSize()) {
        SetupHeader(config.mode, dispatch, setup.fromTrain)
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SessionLane(config.copy(heart = goal), 84.dp)
            Text(
                stringResource(R.string.four_minutes, minutes(config)),
                Modifier.fillMaxWidth(), textAlign = TextAlign.Center, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold,
            )
            lastSpare(model.state.timerSessions)?.let { spare ->
                Text(
                    stringResource(when (spare) { Spare.NONE -> R.string.four_last_none; Spare.JUST -> R.string.four_last_just; Spare.EASY -> R.string.four_last_easy }),
                    Modifier.fillMaxWidth(), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold,
                )
            }
            val full = stringResource(R.string.four_full)
            val short = stringResource(R.string.four_short)
            ChoiceGroup(listOf(FOUR_ROUNDS, 1), if (config.rounds == 1) 1 else FOUR_ROUNDS, { if (it == 1) short else full }, { edit(config.copy(rounds = it)) }, neutral = true)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.four_warmup), fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
                val off = stringResource(R.string.shared_off)
                val labels = FOUR_WARMUPS.associateWith { if (it == 0) off else stringResource(R.string.four_minutes, it / 60) }
                ChoiceGroup(FOUR_WARMUPS, FOUR_WARMUPS.firstOrNull { it == config.warmup } ?: FOUR_WARMUPS.first(), { labels.getValue(it) }, { edit(config.copy(warmup = it)) }, neutral = true)
            }
            SetupRow(
                outlineHeart, stringResource(R.string.four_heart),
                when {
                    heart.monitor == null -> stringResource(R.string.four_heart_none)
                    goal == null -> stringResource(R.string.four_heart_maximum)
                    else -> stringResource(R.string.four_heart_ranges, goal.work, goal.top ?: goal.work, goal.rest ?: goal.work)
                },
            ) { heartOpen = true }
            SetupRow(VoiceIcon, stringResource(R.string.shared_voice), callsSummary(calls)) { voiceOpen = true }
            Text(stringResource(R.string.four_doctor), style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground)
        }
        Button(
            onClick = { dispatch(Msg.Timer.Start) },
            modifier = Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 64.dp),
            shapes = pressShapes(16.dp),
        ) { Text(stringResource(R.string.shared_start), fontSize = 20.sp, fontWeight = FontWeight.ExtraBold) }
    }
    if (voiceOpen) VoiceSheet(calls, dispatch, onClose = { voiceOpen = false })
    if (heartOpen) WorkoutSheet(stringResource(R.string.four_heart), { heartOpen = false }) { close ->
        if (heart.monitor == null) MonitorPicker(heart, dispatch)
        else {
            Text(stringResource(R.string.four_heart_from), color = EisenColors.MutedForeground)
            if (goal != null) Text(stringResource(R.string.four_heart_ranges, goal.work, goal.top ?: goal.work, goal.rest ?: goal.work), fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            ZoneSetup(heart, dispatch)
            PrimaryButton(stringResource(R.string.shared_done)) { close() }
        }
    }
}

private class SteerText(val icon: androidx.compose.ui.graphics.vector.ImageVector, val text: String, val acts: Boolean)

/** What to do now. Without a pulse to go by, how it should feel. */
@Composable
private fun steerText(steer: Steer?, phase: TimerPhase, goal: HeartGoal?): SteerText = when (steer) {
    Steer.WARM_UP -> SteerText(Steady, stringResource(R.string.four_steer_warmup), false)
    Steer.BUILD -> SteerText(UpArrow, stringResource(R.string.four_steer_build, goal?.work ?: 0), false)
    Steer.HOLD -> SteerText(Steady, stringResource(R.string.four_steer_hold), false)
    Steer.MORE -> SteerText(UpArrow, stringResource(R.string.four_steer_more), true)
    Steer.LESS -> SteerText(DownArrow, stringResource(R.string.four_steer_less), true)
    Steer.FALL -> SteerText(DownArrow, stringResource(R.string.four_steer_fall), false)
    Steer.EASY -> SteerText(Steady, stringResource(R.string.four_steer_easy, goal?.rest ?: 0), false)
    Steer.SLOWER -> SteerText(DownArrow, stringResource(R.string.four_steer_slower), true)
    Steer.KEEP_MOVING -> SteerText(UpArrow, stringResource(R.string.four_steer_keep_moving), true)
    Steer.COOL_DOWN -> SteerText(Steady, stringResource(R.string.four_steer_cooldown), false)
    null -> when (phase) {
        TimerPhase.WORK -> SteerText(UpArrow, stringResource(R.string.four_feel_work), false)
        TimerPhase.REST -> SteerText(Steady, stringResource(R.string.four_feel_easy), false)
        TimerPhase.COOLDOWN, TimerPhase.DONE -> SteerText(Steady, stringResource(R.string.four_steer_cooldown), false)
        TimerPhase.READY, TimerPhase.WARMUP -> SteerText(Steady, stringResource(R.string.four_steer_warmup), false)
    }
}

/** A running 4×4: the time of the block, what to do with the effort, and the pulse in its lane. */
@Composable
internal fun FourByFourRun(state: TimerState.Running, heart: Heart, now: Long, dispatch: (Msg) -> Unit) {
    val run = state.run
    val config = run.config
    val paused = run.pausedAt != null
    val view = timerView(config, io.github.alexanderop.eisen.feature.timer.activeTime(run, now))
    val goal = config.heart
    val bpm = heart.bpm
    val steer = bpm?.let { steer(config, view, run.heart, it) }
    val text = steerText(steer, view.phase, goal)
    val hot = view.phase == TimerPhase.WORK && bpm != null && goal != null && bpm in goal.work..(goal.top ?: goal.work)
    val glow by animateFloatAsState(if (hot && !paused) 0.55f else 0f, MaterialTheme.motionScheme.slowEffectsSpec(), label = "heat")
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(EisenColors.Background)
            .drawBehind {
                // Seen from the corner of the eye. The check of the words is the steer line and the blocks.
                if (glow > 0f) drawRect(Brush.radialGradient(
                    listOf(EisenColors.Heat.copy(alpha = glow), Color.Transparent), Offset(size.width / 2, size.height), size.height * 0.5f,
                ))
            }
            .keepScreenOn()
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        val compact = maxHeight < 640.dp
        val height = maxHeight
        val skip = when (view.phase) {
            TimerPhase.WARMUP -> R.string.four_start_rounds
            TimerPhase.COOLDOWN -> R.string.four_finish
            else -> null
        }
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(
                    run.name, Modifier.align(Alignment.Center).padding(horizontal = 96.dp).semantics { heading() },
                    color = EisenColors.MutedForeground, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                FilledTonalButton(
                    onClick = { dispatch(Msg.Timer.End) },
                    modifier = Modifier.align(Alignment.CenterEnd).heightIn(min = 48.dp),
                    shapes = pressShapes(14.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = EisenColors.Muted, contentColor = EisenColors.Foreground),
                ) { Text(stringResource(R.string.shared_end), fontWeight = FontWeight.Bold, fontSize = 15.sp) }
            }
            // Large text scrolls here, so Pause never leaves the screen.
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = this.maxHeight),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly,
                ) {
                    PhaseAndClock(view, config, paused, if (compact) 64.sp else 88.sp)
                    Row(
                        Modifier.padding(vertical = 6.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val tint = if (text.acts) EisenColors.Warn else EisenColors.Foreground
                        Icon(text.icon, contentDescription = null, Modifier.size(26.dp), tint = tint)
                        Text(text.text, color = tint, fontSize = 23.sp, lineHeight = 28.sp, fontWeight = FontWeight.Black)
                    }
                    Surface(
                        Modifier.widthIn(max = 520.dp).fillMaxWidth(),
                        shape = CardShape, color = EisenColors.Card, contentColor = EisenColors.Foreground,
                        border = BorderStroke(if (text.acts) 2.dp else 1.dp, if (text.acts) EisenColors.Warn else if (hot) EisenColors.Foreground else EisenColors.Border),
                    ) {
                        val chart = (height * if (compact && skip != null) 0.19f else 0.27f).coerceIn(100.dp, 240.dp)
                        if (heart.monitor == null || goal == null) Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (heart.monitor != null) PulseNumber(bpm)
                            SessionLane(config, 72.dp, at = (view.elapsed / 1000).toInt())
                        } else Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            PulseNumber(bpm)
                            BlockLane(run, view, goal, bpm, text.text, chart)
                        }
                    }
                    if (goal != null && heart.monitor != null) ZoneBlocks(run, view, hot)
                }
            }
            Spacer(Modifier.height(10.dp))
            val controls = if (compact) 56.dp else 64.dp
            if (skip != null && !paused) {
                SecondaryButton(stringResource(skip), Modifier.widthIn(max = 520.dp)) { dispatch(Msg.Timer.SkipPhase) }
                Spacer(Modifier.height(8.dp))
            }
            PauseButton(paused, controls, dispatch)
        }
    }
    if (state.ending) EndSheet(dispatch)
}

@Composable
private fun PulseNumber(bpm: Int?) {
    val lost = stringResource(R.string.four_no_signal)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(if (bpm == null) outlineHeart else filledHeart, contentDescription = null, Modifier.size(24.dp), tint = if (bpm == null) EisenColors.MutedForeground else EisenColors.Destructive)
        Text(
            bpm?.toString() ?: lost,
            Modifier.semantics { if (bpm != null) contentDescription = "$bpm bpm" },
            fontSize = if (bpm == null) 20.sp else 36.sp, lineHeight = 40.sp, fontWeight = FontWeight.Black, style = Digits,
            color = if (bpm == null) EisenColors.MutedForeground else EisenColors.Foreground,
        )
    }
}

@Composable
private fun PhaseAndClock(view: TimerView, config: TimerConfig, paused: Boolean, size: TextUnit) {
    val word = when {
        paused -> R.string.four_word_paused
        view.phase == TimerPhase.READY -> R.string.four_word_ready
        view.phase == TimerPhase.WARMUP -> R.string.four_word_warmup
        view.phase == TimerPhase.WORK -> R.string.four_word_work
        view.phase == TimerPhase.REST -> R.string.four_word_easy
        else -> R.string.four_word_cooldown
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            stringResource(word), Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = phaseColor(view.phase, paused), fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Black, letterSpacing = 0.12.em, textAlign = TextAlign.Center,
        )
        Text(
            when (view.phase) {
                TimerPhase.WORK -> stringResource(R.string.four_round_of, view.round, config.rounds)
                TimerPhase.REST -> stringResource(R.string.four_then_round, view.round + 1, config.rounds)
                TimerPhase.READY, TimerPhase.WARMUP -> stringResource(R.string.four_then_round, 1, config.rounds)
                else -> stringResource(R.string.four_last_part)
            },
            fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.ExtraBold, color = EisenColors.Foreground,
        )
        val left = ceil((view.phaseLeft ?: 0) / 1000.0).toInt()
        Text(
            if (view.phase == TimerPhase.READY) "$left" else formatClock(left),
            color = EisenColors.Foreground, fontSize = size, lineHeight = size, fontWeight = FontWeight.Black, letterSpacing = (-0.04).em, maxLines = 1, style = Digits,
        )
    }
}

/** The block the run is in, with the way into the next one, and the pulse on its way through. */
@Composable
private fun BlockLane(run: TimerRun, view: TimerView, goal: HeartGoal, bpm: Int?, steer: String, height: Dp) {
    val blocks = remember(run.config) { fourBlocks(run.config) }
    val second = (view.elapsed / 1000).toInt()
    val index = blocks.indexOfFirst { second < it.end }.let { if (it == -1) blocks.lastIndex else it }
    val block = blocks.getOrNull(index) ?: return
    val trace = run.heart
    val easy = goal.rest ?: goal.work
    val marks = when (block.phase) {
        TimerPhase.WORK -> listOfNotNull(goal.work, goal.top)
        TimerPhase.REST -> listOf(easy)
        TimerPhase.WARMUP -> listOf(easy * 6 / 7, easy)
        else -> emptyList()
    }
    val measurer = rememberTextMeasurer()
    val label = TextStyle(color = EisenColors.MutedForeground, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    val description = if (bpm == null) stringResource(R.string.four_no_signal) else stringResource(R.string.four_chart, bpm, steer)
    Canvas(Modifier.fillMaxWidth().height(height).semantics { contentDescription = description }) {
        val from = maxOf(0, block.start - 20)
        val to = minOf(blocks.last().end - 1, block.end + 20)
        val low = if (block.phase == TimerPhase.WORK || block.phase == TimerPhase.REST) easy - 24f else easy - 54f
        val high = if (block.phase == TimerPhase.WARMUP) easy + 16f else (goal.top ?: goal.work) + 20f
        val room = if (marks.isEmpty()) 0f else 34.dp.toPx()
        val x = { at: Int -> (size.width - room) * (at - from) / maxOf(1, to - from) }
        val y = { value: Float -> size.height * (1f - (value.coerceIn(low, high) - low) / (high - low)) }
        for (part in blocks.subList(maxOf(0, index - 1), minOf(blocks.size, index + 2))) {
            lane(blocks, goal, part, maxOf(from, part.start), minOf(to, part.end - 1).coerceAtLeast(maxOf(from, part.start)), if (part == block) 0.28f else 0.12f, x, y)
        }
        for (mark in marks) {
            val text = measurer.measure("$mark", label)
            drawText(text, topLeft = Offset(size.width - text.size.width, y(mark.toFloat()) - text.size.height / 2))
        }
        if (trace != null) pulse(trace, from, second, 4.dp, x, y)
        if (bpm != null) {
            drawCircle(EisenColors.Card, 9.dp.toPx(), Offset(x(second), y(bpm.toFloat())))
            drawCircle(if (bpm in goal.work..(goal.top ?: goal.work)) EisenColors.Achievement else EisenColors.Destructive, 6.dp.toPx(), Offset(x(second), y(bpm.toFloat())))
        }
    }
}

/** Minutes in the zone: three blocks a round. A block once full stays full, whatever the pulse does next. */
@Composable
private fun ZoneBlocks(run: TimerRun, view: TimerView, hot: Boolean) {
    val config = run.config
    val held = run.heart?.let { secondsAtGoal(config, (view.elapsed / 1000).toInt(), it) }.orEmpty()
    Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FlowRow(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.four_in_zone), color = EisenColors.MutedForeground, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(formatClock(held.sum()), fontSize = 22.sp, fontWeight = FontWeight.Black, style = Digits, color = EisenColors.Foreground)
                Text(stringResource(R.string.four_of, formatClock(config.rounds * FOUR_TARGET_SECONDS)), color = EisenColors.MutedForeground, fontWeight = FontWeight.Bold, style = Digits)
            }
        }
        Row(Modifier.clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            for (round in 0 until config.rounds) Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                val current = view.phase == TimerPhase.WORK && view.round == round + 1
                val color = if (current && !hot) EisenColors.Heat.copy(alpha = 0.5f) else EisenColors.Heat
                for (minute in 0 until FOUR_TARGET_SECONDS / 60) ProgressTrack(
                    ((held.getOrNull(round) ?: 0) - minute * 60) / 60f, color, Modifier.weight(1f), height = 14.dp, animate = false,
                )
            }
        }
    }
}

/** The result of a 4×4 with a pulse: the time in the zone first, then where it came from. */
@Composable
internal fun FourByFourResult(session: TimerSession, review: FourReview, maximum: Int?, hero: TextUnit, dispatch: (Msg) -> Unit) {
    Text(
        formatClock(review.total), Modifier.semantics { heading() },
        color = EisenColors.Foreground, fontSize = hero, lineHeight = hero, fontWeight = FontWeight.Black, letterSpacing = (-0.03).em, style = Digits,
    )
    Text(stringResource(R.string.four_in_your_zone), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = EisenColors.Foreground)
    val target = formatClock(review.target)
    Text(
        if (review.total >= review.target) "✓ " + stringResource(R.string.four_target_done, target)
        else stringResource(R.string.four_target_short, formatClock(review.target - review.total), target),
        color = EisenColors.MutedForeground, fontWeight = FontWeight.Bold, style = Digits, textAlign = TextAlign.Center,
    )
    Surface(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(vertical = 14.dp), shape = CardShape, color = EisenColors.Card, contentColor = EisenColors.Foreground) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SessionLane(session.config, 80.dp, trace = session.heart)
            review.held.forEachIndexed { index, seconds ->
                val name = stringResource(R.string.heart_goal_round, index + 1)
                val time = stringResource(R.string.heart_goal_time_of, holdText(seconds), holdText(session.config.work))
                Row(
                    Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "$name, $time" },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("${index + 1}", fontWeight = FontWeight.Bold, style = Digits)
                    ProgressTrack(seconds.toFloat() / session.config.work, EisenColors.Heat, Modifier.weight(1f), height = 10.dp)
                    Text(time, color = EisenColors.MutedForeground, style = Digits)
                }
            }
            review.reached?.let { Text(stringResource(R.string.four_reached, holdText(it)), color = EisenColors.MutedForeground) }
        }
    }
    val peak = session.heart?.takeIf { it.points.isNotEmpty() }?.peak
    if (peak != null && maximum != null && peak in (maximum + 1)..250) {
        SecondaryButton(stringResource(R.string.four_new_maximum, peak), Modifier.widthIn(max = 520.dp)) { dispatch(Msg.HeartRate.Maximum(peak)) }
        Spacer(Modifier.height(14.dp))
    }
}

/** One question that says whether the effort was right. The setup of the next 4×4 repeats the advice. */
@Composable
internal fun SpareQuestion(session: TimerSession, dispatch: (Msg) -> Unit) {
    val labels = mapOf(
        Spare.NONE to stringResource(R.string.four_spare_none), Spare.JUST to stringResource(R.string.four_spare_just), Spare.EASY to stringResource(R.string.four_spare_easy),
    )
    Column(Modifier.widthIn(max = 520.dp).padding(top = 18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ChipChoice(stringResource(R.string.four_question), Spare.entries, session.spare, { labels.getValue(it) }, { dispatch(Msg.Timer.SetSpare(session.id, it)) }, centered = true)
        session.spare?.let {
            Text(
                stringResource(when (it) { Spare.NONE -> R.string.four_next_none; Spare.JUST -> R.string.four_next_just; Spare.EASY -> R.string.four_next_easy }),
                color = EisenColors.MutedForeground, textAlign = TextAlign.Center,
            )
        }
    }
}
