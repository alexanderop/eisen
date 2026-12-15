package io.github.alexanderop.eisen.feature.workout.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.*
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.workout.*
import kotlinx.coroutines.delay

private enum class Panel { LIST, EDIT, LOAD, REVIEW }

@Composable
internal fun FocusWorkout(
    model: Model, run: Run, records: Set<String>, dispatch: (Msg) -> Unit,
    selected: String?, onSelect: (String) -> Unit, onOverview: () -> Unit, onWarmup: () -> Unit,
) {
    val workout = run.workout
    val logs = workout.exercises
    if (logs.isEmpty()) return
    val index = logs.indexOfFirst { it.id == selected }.coerceAtLeast(0)
    val log = logs[index]
    val next = log.sets.indexOfFirst { it == null }
    val following = (1 until logs.size).map { logs[(index + it) % logs.size] }.firstOrNull { null in it.sets }
    var panel by rememberSaveable(workout.id) { mutableStateOf<Panel?>(null) }
    var editing by rememberSaveable { mutableIntStateOf(0) }
    val rest = model.rest?.takeIf { it.exerciseId == log.id && it.endsAt > model.now && next >= 0 }
    val previous = rest?.set ?: log.sets.indexOfLast { it != null }.takeIf { it >= 0 }
    val history = remember(model.state.history, log.id) { lastTime(model.state.history, log.id) }
    val image = findExercise(model, log.id)?.image
    fun send(event: WorkoutEvent) = dispatch(Msg.Workout(event))
    fun edit(set: Int) {
        editing = set
        panel = Panel.EDIT
    }
    fun select(id: String) {
        if (id != log.id && model.rest != null) dispatch(Msg.Rest.Dismiss)
        onSelect(id)
        panel = null
    }
    // A bounce on Log must not hit End rest or Next in the same position.
    var lastPrimary by remember { mutableLongStateOf(-SET_TAP_GUARD_MILLIS) }
    fun primary() {
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastPrimary < SET_TAP_GUARD_MILLIS) return
        if (rest == null && next >= 0) lastPrimary = now
        when {
            rest != null -> dispatch(Msg.Rest.Dismiss)
            next < 0 && following != null -> select(following.id)
            next < 0 -> panel = Panel.REVIEW
            !log.timed && log.targetReps == null -> edit(next)
            else -> send(WorkoutEvent.TapSet(index, next))
        }
    }

    Column(Modifier.fillMaxSize().background(EisenColors.Background).windowInsetsPadding(WindowInsets.safeDrawing)) {
        Row(Modifier.fillMaxWidth().padding(end = 12.dp).heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { dispatch(Msg.Nav.CloseWorkout) }) { Icon(Icons.ChevronDown, "Back") }
            Text(workout.name, Modifier.weight(1f), fontWeight = FontWeight.Bold, maxLines = 2)
            Elapsed(workout.startedAt)
            TextButton(onClick = { panel = Panel.REVIEW }) { Text("Finish", fontWeight = FontWeight.Bold) }
        }
        Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            logs.forEach { item ->
                ProgressTrack(item.sets.count { it != null }.toFloat() / item.sets.size.coerceAtLeast(1), EisenColors.Primary, Modifier.weight(1f), 4.dp)
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val available = maxHeight
            val compact = available < 490.dp || largeText() || log.sets.size > 5
            val scroll = key(log.id) { rememberScrollState() }
            Column(
                Modifier.fillMaxWidth().verticalScroll(scroll).heightIn(min = available).padding(horizontal = 20.dp),
            ) {
                if (image != null && available >= 420.dp && (!largeText() || available >= 580.dp)) ExerciseArt(image, if (compact) 82 else (available.value * .28f).toInt().coerceIn(100, 188))
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(log.name, Modifier.weight(1f).semantics { heading() }, fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.8).sp)
                    TextButton(onClick = { panel = Panel.LIST }, modifier = Modifier.semantics { contentDescription = "All exercises" }) {
                        Icon(Icons.History, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("${index + 1}/${logs.size}")
                    }
                }
                if (history != null) Text("Last time · $history", color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
                else Text(
                    "${counted(log.sets.size, "set")} · " + when {
                        log.timed -> targetText(log.targetReps, true)
                        log.targetReps == null -> "Max reps"
                        else -> counted(log.targetReps, "rep")
                    },
                    color = EisenColors.MutedForeground,
                )
                if (log.id in records) Text("New record", color = EisenColors.Primary, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(16.dp))
                FocusSets(log, next, rest?.set, model.settings.trackRir) { set ->
                    if (log.timed && log.sets[set] == null) send(WorkoutEvent.TapSet(index, set)) else edit(set)
                }
                Spacer(Modifier.weight(1f))
                Column(
                    Modifier.fillMaxWidth().heightIn(min = 160.dp).padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    if (rest != null) InlineClock(rest, model.now, next, log, workout.unit, dispatch)
                    else Target(log, next, following, model) { panel = Panel.LOAD }
                }
                Spacer(Modifier.weight(1f))
            }
        }
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 8.dp)) {
            val title = when {
                rest != null -> "End rest"
                next < 0 -> following?.let { "Next · ${it.name}" } ?: "Review workout"
                log.timed -> "Start hold"
                log.targetReps == null -> "Enter reps"
                else -> "Log ${counted(log.targetReps, "rep")}"
            }
            Button(
                onClick = ::primary, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = if (rest == null) ButtonDefaults.buttonColors() else
                    ButtonDefaults.buttonColors(containerColor = Color(0xff24323a), contentColor = Color(0xffa6e5ff)),
            ) {
                if (next >= 0 && rest == null && !log.timed && log.targetReps != null) Icon(Icons.Check, null, Modifier.padding(end = 8.dp))
                Text(title, fontSize = 17.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
                if (rest == null && next >= 0 && !log.timed) {
                    if (log.targetReps != null) TextButton(onClick = { edit(next) }) { Text("Different reps") }
                    else lastReps(model.state.history, log.id, next)?.let { last ->
                        TextButton(onClick = { send(WorkoutEvent.TapSet(index, next)) }) { Text("Log ${counted(last, "rep")}") }
                    }
                }
                if (previous != null) {
                    TextButton(onClick = { edit(previous) }) {
                        Icon(Icons.Pencil, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Edit set ${previous + 1}" + if (rest != null && model.settings.trackRir && canRate(log, previous)) " or rate effort" else "")
                    }
                } else TextButton(onClick = { panel = Panel.LIST }) { Text("Exercises") }
            }
        }
    }
    fun close() { panel = null }
    when (panel) {
        Panel.LIST -> ExerciseList(workout, model, ::select, ::close, onOverview, onWarmup)
        Panel.EDIT, Panel.LOAD -> FocusEditor(log, index, if (panel == Panel.EDIT) editing else null, model, run.lastRir, ::send, ::close)
        Panel.REVIEW -> WorkoutReview(workout, ::close) {
            close()
            send(WorkoutEvent.RequestFinish)
        }
        null -> Unit
    }
}

@Composable
private fun Elapsed(start: Long) {
    var seconds by remember(start) { mutableIntStateOf(0) }
    LaunchedEffect(start) {
        while (true) {
            seconds = ((System.currentTimeMillis() - start).coerceAtLeast(0) / 1000).toInt()
            delay(1000)
        }
    }
    Icon(Icons.Timer, null, Modifier.size(16.dp), tint = EisenColors.MutedForeground)
    Text(formatClock(seconds), Modifier.padding(start = 4.dp), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun ExerciseArt(image: String, height: Int) {
    val picture = exerciseBitmap(image) ?: return
    val filter = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToScale(1.48f, 1.48f, 1.48f, 1f) }) }
    Box(Modifier.fillMaxWidth().height(height.dp).background(Brush.radialGradient(listOf(Color(0xff495747), Color.Transparent))), contentAlignment = Alignment.Center) {
        Image(picture, null, Modifier.fillMaxSize().padding(4.dp), colorFilter = filter)
    }
}

@Composable
private fun FocusSets(log: ExerciseLog, next: Int, resting: Int?, ratings: Boolean, edit: (Int) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = minOf(5, ((maxWidth.value + 8) / 56).toInt().coerceAtLeast(1))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            log.sets.indices.chunked(columns).forEach { group ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                    for (i in group) {
                        val reps = log.sets[i]
                        val isNext = i == next
                        val missed = reps != null && log.targetReps != null && reps < log.targetReps
                        val label = when (i) {
                            resting -> "Logged"
                            next -> "Next"
                            else -> "Set ${i + 1}"
                        }
                        val tint = when {
                            missed -> EisenColors.Warn
                            isNext -> EisenColors.Primary
                            reps != null -> EisenColors.OnPrimary
                            else -> EisenColors.MutedForeground
                        }
                        val background = when {
                            isNext || missed -> tint.copy(alpha = .09f)
                            reps == null -> EisenColors.Muted
                            else -> EisenColors.Primary
                        }
                        val rim = when {
                            i == resting -> EisenColors.Rest
                            isNext || missed -> tint
                            else -> Color.Transparent
                        }
                        val rir = rirOf(log, i)?.takeIf { ratings }
                        val text = (reps ?: log.targetReps)?.let { setText(it, log.timed) } ?: "–"
                        Column(
                            Modifier.weight(1f, fill = false).widthIn(max = 68.dp).clip(RoundedCornerShape(12.dp))
                                .clickable(role = Role.Button) { edit(i) }
                                .semantics(mergeDescendants = true) { contentDescription = "${log.name} set ${i + 1}, ${setDescription(log, reps, rir)}" },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
                                Box(Modifier.fillMaxSize().background(background, CircleShape).border(2.dp, rim, CircleShape), contentAlignment = Alignment.Center) {
                                    Text(text, Modifier.padding(4.dp), color = tint, fontWeight = FontWeight.Bold, maxLines = 1,
                                        autoSize = TextAutoSize.StepBased(10.sp, 21.sp))
                                }
                                if (reps != null && (!missed || rir != null)) {
                                    Box(Modifier.align(Alignment.TopEnd).size(20.dp).background(EisenColors.Primary, CircleShape)
                                        .border(2.dp, EisenColors.Background, CircleShape), contentAlignment = Alignment.Center) {
                                        if (rir != null) Text(rirText(rir), color = EisenColors.OnPrimary, fontSize = 10.sp, lineHeight = 12.sp)
                                        else Icon(Icons.Check, null, Modifier.size(13.dp), tint = EisenColors.OnPrimary)
                                    }
                                }
                            }
                            Text(label, Modifier.padding(top = 5.dp), color = when (i) {
                                next -> EisenColors.Primary
                                resting -> EisenColors.Rest
                                else -> EisenColors.MutedForeground
                            }, fontSize = 12.sp, maxLines = 1, autoSize = TextAutoSize.StepBased(9.sp, 12.sp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Target(log: ExerciseLog, next: Int, following: ExerciseLog?, model: Model, edit: () -> Unit) {
    val unit = model.settings.unit
    if (next < 0) {
        Eyebrow("Exercise complete", color = EisenColors.Primary)
        Text(if (log.timed) holdText(longestHold(log)) else counted(totalReps(log), "rep"),
            style = MaterialTheme.typography.headlineLarge, modifier = Modifier.padding(vertical = 8.dp))
        Hint(following?.let { "Up next · ${it.name}" } ?: "All exercises complete")
        return
    }
    Eyebrow("Set ${next + 1} of ${log.sets.size}", color = EisenColors.Primary)
    Row(
        Modifier.clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClickLabel = "Change working weight", onClick = edit)
            .semantics { contentDescription = "Working weight" }.padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val body = log.equipment == Equipment.BODYWEIGHT
        val metric = buildAnnotatedString {
            if (body && log.weight == 0.0) withStyle(SpanStyle(fontSize = .56.em)) { append("BW") }
            else {
                if (body) append("+")
                append(formatNumber(log.weight))
                withStyle(SpanStyle(fontSize = .44.em)) { append(" ${unit.label}") }
            }
            withStyle(SpanStyle(fontSize = .64.em, color = EisenColors.MutedForeground)) { append(" × ") }
            append(targetText(log.targetReps, log.timed))
        }
        Text(metric, Modifier.weight(1f, fill = false), fontWeight = FontWeight.ExtraBold, maxLines = 1,
            autoSize = TextAutoSize.StepBased(16.sp, 58.sp))
        Icon(Icons.Pencil, null, Modifier.size(18.dp), tint = EisenColors.MutedForeground)
    }
    Hint(when {
        log.timed -> "Tap Start hold when ready"
        log.targetReps == null -> "As many reps as you can"
        isPlateLoaded(log.equipment) -> platesText(log.weight, log.equipment, model.settings)
        else -> log.equipment.label
    })
}

@Composable
private fun InlineClock(rest: RestState, now: Long, next: Int, log: ExerciseLog, unit: WeightUnit, dispatch: (Msg) -> Unit) {
    val remaining = restSecondsLeft(rest, now)
    Eyebrow(rest.set?.let { "Rest · Set ${it + 1} logged" } ?: "Rest", color = EisenColors.Rest)
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
        fun adjust(more: Boolean) = dispatch(if (more) Msg.Rest.Lengthen else Msg.Rest.Shorten)
        RestAdjustment(false) { adjust(false) }
        Text(formatClock(remaining), Modifier.weight(1f, fill = false), fontWeight = FontWeight.ExtraBold,
            maxLines = 1, autoSize = TextAutoSize.StepBased(18.sp, 58.sp), style = LocalTextStyle.current.merge(TabularNumbers))
        RestAdjustment(true) { adjust(true) }
    }
    val total = (rest.endsAt - rest.startedAt).coerceAtLeast(1)
    ProgressTrack((rest.endsAt - now).toFloat() / total, EisenColors.Rest, Modifier.fillMaxWidth(.7f), 4.dp)
    Spacer(Modifier.height(10.dp))
    Hint("${rest.note} Next · Set ${next + 1} at ${fmtLoad(log.equipment, log.weight, unit)}")
}

@Composable
private fun RestAdjustment(more: Boolean, onClick: () -> Unit) {
    TextButton(onClick, Modifier.size(52.dp).semantics {
        contentDescription = if (more) "Rest 15 seconds more" else "Rest 15 seconds less"
    }, contentPadding = PaddingValues(0.dp), colors = ButtonDefaults.textButtonColors(
        containerColor = EisenColors.Rest.copy(alpha = .12f), contentColor = EisenColors.Rest,
    )) { Text(if (more) "+15s" else "−15s", maxLines = 1, autoSize = TextAutoSize.StepBased(11.sp, 15.sp)) }
}
