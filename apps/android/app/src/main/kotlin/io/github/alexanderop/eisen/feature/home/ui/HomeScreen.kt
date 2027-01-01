package io.github.alexanderop.eisen.feature.home.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import io.github.alexanderop.eisen.core.ui.LeadingIcon
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import io.github.alexanderop.eisen.app.state.TodayLayout
import io.github.alexanderop.eisen.core.ui.ProgressTrack
import io.github.alexanderop.eisen.core.ui.rememberClockFormat
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import io.github.alexanderop.eisen.core.ui.rememberFullSheetState
import io.github.alexanderop.eisen.app.elm.*
import androidx.compose.ui.text.style.TextOverflow
import io.github.alexanderop.eisen.core.ui.ChipLabelMax
import io.github.alexanderop.eisen.core.ui.ChipRow
import io.github.alexanderop.eisen.feature.workout.minutes
import io.github.alexanderop.eisen.core.ui.largeText
import io.github.alexanderop.eisen.core.counted
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.github.alexanderop.eisen.core.ui.gridColumnLimit
import io.github.alexanderop.eisen.core.ui.CompactTile
import io.github.alexanderop.eisen.core.ui.TileNote
import io.github.alexanderop.eisen.core.ui.TileValue
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.feature.workout.Workout
import io.github.alexanderop.eisen.feature.workout.targetText
import io.github.alexanderop.eisen.feature.workout.goalText
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.sportIcon
import io.github.alexanderop.eisen.core.ui.pressShapes
import io.github.alexanderop.eisen.core.ui.ExerciseTile
import io.github.alexanderop.eisen.core.ui.fmtLoad
import io.github.alexanderop.eisen.core.ui.ButtonHeight
import io.github.alexanderop.eisen.core.ui.EisenCard
import io.github.alexanderop.eisen.core.ui.TabularNumbers
import androidx.compose.material3.LocalTextStyle
import io.github.alexanderop.eisen.core.ui.Eyebrow
import io.github.alexanderop.eisen.feature.share.ui.ShareWorkoutSheet
import io.github.alexanderop.eisen.feature.habits.ui.HabitCompactCard
import io.github.alexanderop.eisen.feature.habits.ui.HabitTodayCard
import io.github.alexanderop.eisen.feature.food.ui.FoodTodayCard
import io.github.alexanderop.eisen.feature.food.ui.WeightCardRow
import io.github.alexanderop.eisen.core.ui.Icons
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size

/** One exercise of the workout on the card. [load] is "80kg", "BW" or "BW + 10kg". */
private class ExerciseRow(val id: String, val name: String, val image: String?, val sets: Int, val goal: String, val load: String)

/** The running workout as it was started, or the next one as it is set up right now. */
private fun rows(model: Model): List<ExerciseRow> {
    val unit = model.settings.unit
    val active = model.state.active
    if (active != null) {
        return active.exercises.map { log ->
            ExerciseRow(
                log.id,
                log.name,
                findExercise(model, log.id)?.image,
                log.sets.size,
                log.goalText(),
                fmtLoad(log.equipment, log.weight, unit),
            )
        }
    }
    val next = nextRoutine(model)
    return next.slots.mapNotNull { slot ->
        val exercise = findExercise(model, slot.exerciseId) ?: return@mapNotNull null
        val preview = model.state.previewLift(next, slot, exercise)
        ExerciseRow(
            exercise.id,
            exercise.name,
            exercise.image,
            preview.sets.size,
            preview.goalText(),
            fmtLoad(exercise.equipment, preview.weight, unit),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeScreen(
    model: Model, dispatch: (Msg) -> Unit, selectedExercise: String?, cards: ProgressCards,
    layout: TodayLayout?, edit: ((TodaySlot?) -> Unit)?, progressHeader: LazyListScope.() -> Unit,
    editing: TodayEditing? = null, add: (() -> Unit)? = null, adaptiveDashboard: Boolean = layout == null,
    stat: @Composable (ProgressCard, Int, Int) -> Unit,
) {
    val view = remember(model.state, model.now, model.zone) { todayView(model) }
    val moment = view.moment
    var planner by rememberSaveable { mutableStateOf(false) }
    var expanded by rememberSaveable { mutableStateOf<TodaySection?>(null) }
    val openPlanner = { planner = true }
    val editPage: (() -> Unit)? = edit?.let { open -> { open(null) } }
    val level = layout?.level ?: true
    val artwork = layout?.artwork ?: true
    val active = moment == TodayMoment.ACTIVE
    val morning = localMinute(model) < 720 && moment == TodayMoment.PLAN
    val original = layout ?: model.adaptiveToday(model.state.todayCards.orEmpty(), morning)
    val source = editing?.drag?.preview?.layout ?: original
    if (editing != null) androidx.compose.runtime.SideEffect { editing.drag.showingOriginal = source === original }
    val header = editing == null && source.rows.firstOrNull() == listOf("@greeting")
    val preview = edit == null && editing == null
    val columns = gridColumnLimit()
    fun visible(key: String) = when (TodaySection.of(key)) {
        TodaySection.WEEK -> !adaptiveDashboard
        TodaySection.OPEN -> moment == TodayMoment.PLAN && view.visit == null &&
            (!adaptiveDashboard || view.next != null || recoverySuggestion(model) != null)
        TodaySection.RECOVERY -> moment == TodayMoment.FINISHED
        TodaySection.LAST -> !active && model.state.activitySessions.isNotEmpty()
        TodaySection.WORKOUT, TodaySection.START -> !active
        null -> key in cards.byKey || (editing != null && key.isEmpty())
        else -> true
    }
    // Preserve the saved slot through wrapping and conditional cards. Hidden items never shrink a visible neighbour.
    val rows = source.rows.flatMapIndexed { r, row ->
        if (header && r == 0) return@flatMapIndexed emptyList()
        row.indices.map { TodaySlot(r, it) }.filter { editing != null || visible(source[it]) }.chunked(columns)
    }
    val scroll = editing?.scroll ?: key(layout, cards.keys, moment, view.visit?.occurrence?.planId) { rememberLazyListState() }
    editing?.reveal?.let { row ->
        LaunchedEffect(row) {
            val index = rows.indexOfFirst { it.first().row == row }
            scroll.scrollToItem(if (index < 0) 0 else index + 1)
            editing.revealed()
        }
    }
    // On the adaptive page the shortcut to customize pins sits just after the workout and its habits, even with no pins.
    val workoutRow = source.rows.indexOfFirst { TodaySection.WORKOUT.key in it }
    val leadRow = if (source.rows.getOrNull(workoutRow + 1) == listOf(TodaySection.HABITS.key)) workoutRow + 1 else workoutRow
    val progressStart = if (layout == null) rows.indexOfFirst { it.first().row > leadRow } else -1
    TodayList(scroll, original, cards, edit, editing) { drag ->
        item("header") {
            if (header) {
                TodayTile(Modifier, drag, null, TodaySlot(0, 0), TodaySection.GREETING.title, preview) {
                    TodayHeader(model, view, dispatch, artwork, level, top = true, edit = editPage)
                }
            } else if (editing == null) FixedTodayItem(preview) {
                Box(Modifier.padding(start = 16.dp, end = 8.dp)) { TodayBar(model, dispatch, level, editPage) }
            }
        }
        // An active workout is fixed even on a completely blank page.
        if (active && editing == null) item("active") {
            FixedTodayItem(preview) {
                Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) { NextCard(model, dispatch, selectedExercise) }
            }
        }
        var pin = 0
        for ((index, slots) in rows.withIndex()) {
            if (index == progressStart) progressHeader()
            val row = slots.map { source[it] }
            val first = pin
            pin += row.count { it in cards.byKey }
            item(if (editing == null) "today-$index-${row.joinToString()}" else "editor-$index") {
                val inset = if (editing == null && row == listOf("@greeting")) 0.dp else 16.dp
                val firstLine = rows.getOrNull(index - 1)?.first()?.row != slots.first().row
                val padding = when {
                    editing?.showRows == true && firstLine -> 0.dp
                    editing != null -> 6.dp
                    row == listOf("@workout") -> 6.dp
                    else -> 10.dp
                }
                val pinRow = layout == null && row.first() in cards.byKey
                Column(if (editing == null) Modifier else Modifier.animateContentSize(MaterialTheme.motionScheme.fastSpatialSpec())) {
                    if (editing?.showRows == true && firstLine) RowHandles(editing, slots.first().row)
                    Box {
                        Row(Modifier.fillMaxWidth().padding(horizontal = inset).padding(top = padding, bottom = if (pinRow) 0.dp else padding)
                            .then(if (row.size == 1) Modifier else Modifier.height(IntrinsicSize.Min)),
                            horizontalArrangement = Arrangement.spacedBy(if (pinRow) 10.dp else 8.dp)) {
                            var position = first
                            for (slot in slots) {
                                val key = source[slot]
                                val section = TodaySection.of(key)
                                val card = cards.byKey[key]
                                val title = if (key.isEmpty()) "" else cards.cardName(key)
                                val modifier = Modifier.weight(1f).then(if (row.size == 1) Modifier else Modifier.fillMaxHeight())
                                val cardIndex = position
                                if (card != null) position++
                                val accessible = if (edit == null || editing != null) modifier else modifier.semantics {
                                    customActions = listOf(CustomAccessibilityAction("Edit $title") { edit(slot); true })
                                }
                                TodayTile(accessible, drag, editing, slot, title, preview) {
                                    when {
                                        key.isEmpty() -> EmptyTodaySlot()
                                        editing != null -> {
                                            val summary = when {
                                                !visible(key) -> stringResource(R.string.ui_hidden_today)
                                                section != null -> sectionTile(model, view, section, rememberClockFormat()).let {
                                                    if (section == TodaySection.FOOD) "${it.value} ${it.hint}" else "${it.value} · ${it.hint}"
                                                }
                                                else -> card?.caption.orEmpty()
                                            }
                                            EditorCard(title, summary, row.size > 1)
                                        }
                                        card != null -> stat(card, row.size, cardIndex)
                                        section == null -> Unit
                                        row.size == 1 -> HomeSection(section, model, view, dispatch, artwork, morning, openPlanner, adaptive = adaptiveDashboard)
                                        section == TodaySection.HABITS -> HabitCompactCard(model, row.size == 3, dispatch)
                                        else -> CompactSection(section, model, view, third = row.size == 3) {
                                            when (section) {
                                                TodaySection.FOOD, TodaySection.BONUS -> dispatch(Msg.Food.Open)
                                                TodaySection.WEIGH -> dispatch(Msg.Weight.Open())
                                                TodaySection.WEEK -> dispatch(Msg.Nav.OpenTrainingLog)
                                                TodaySection.PLANNER, TodaySection.OPEN -> planner = true
                                                TodaySection.PROGRESS -> dispatch(Msg.Nav.OpenProgress)
                                                else -> expanded = section
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (editing?.showRows == true && drag.preview == null) BesideHandle(editing, slots)
                    }
                }
            }
        }
        if (layout != null && add != null) item {
            TextButton(onClick = add, modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp)) {
                Icon(Icons.Plus, null)
                Text(if (rows.isEmpty()) stringResource(R.string.ui_add_your_first_card) else stringResource(R.string.shared_add_a_card))
            }
        }
    }
    val section = expanded
    if (planner || section != null) {
        val close = { planner = false; expanded = null }
        ModalBottomSheet(onDismissRequest = close, sheetState = rememberFullSheetState(), containerColor = EisenColors.Card) {
            if (planner) Planner(model, dispatch, close)
            else if (section != null) Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)) {
                HomeSection(section, model, view, { close(); dispatch(it) }, artwork, morning, openPlanner)
            }
        }
    }
}

@Composable
private fun CompactSection(section: TodaySection, model: Model, view: TodayView, third: Boolean, open: () -> Unit) {
    val tile = sectionTile(model, view, section, rememberClockFormat())
    EisenCard(Modifier.fillMaxSize(), onClick = open) {
        CompactTile(section.title, third, EisenColors.Primary) {
            TileValue(tile.value, third)
            tile.fraction?.let { ProgressTrack(it, animate = false) }
            TileNote(if (third) tile.hint else tile.detail)
        }
    }
}

@Composable
private fun SectionLink(section: TodaySection, model: Model, view: TodayView, open: () -> Unit) {
    val tile = sectionTile(model, view, section, rememberClockFormat())
    EisenCard(Modifier.fillMaxWidth(), onClick = open) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(section.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Icon(Icons.ChevronRight, null, tint = EisenColors.MutedForeground)
            }
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically) {
                Text(tile.value, color = EisenColors.Primary, style = MaterialTheme.typography.titleLarge)
                Text(tile.detail, color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
            }
            tile.fraction?.let { ProgressTrack(it, animate = false) }
        }
    }
}

@Composable
private fun HomeSection(
    section: TodaySection, model: Model, view: TodayView, dispatch: (Msg) -> Unit,
    artwork: Boolean, morning: Boolean, plan: () -> Unit, adaptive: Boolean = false,
) {
    when (section) {
        TodaySection.GREETING -> TodayHeader(model, view, dispatch, artwork, level = false, top = false, edit = null)
        TodaySection.START -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val action = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            Button(onClick = { dispatch(Msg.Routines.Begin()) }, modifier = action) {
                Text(stringResource(R.string.ui_build_my_own_workout))
            }
            Text(stringResource(R.string.ui_choose_exercises_sets_and_weights_save_for_later_or_start_now), color = EisenColors.MutedForeground,
                style = MaterialTheme.typography.bodyMedium)
            FilledTonalButton(onClick = { dispatch(Msg.Routines.PickFirst(true)) }, modifier = action) {
                LeadingIcon(Icons.Play)
                Text(stringResource(R.string.shared_start_empty_workout))
            }
            Text(stringResource(R.string.ui_pick_your_first_exercise_to_start_the_clock), color = EisenColors.MutedForeground,
                style = MaterialTheme.typography.bodyMedium)
            val samples = io.github.alexanderop.eisen.feature.workout.defaultRoutines().filter { it in model.state.routines }
            if (samples.isNotEmpty()) {
                var choosing by rememberSaveable { mutableStateOf(false) }
                TextButton(onClick = { choosing = !choosing }, modifier = action) {
                    Text(if (choosing) stringResource(R.string.ui_hide_sample_workouts) else stringResource(R.string.ui_try_a_sample_workout))
                }
                if (choosing) samples.forEach { sample ->
                    Text(sample.name, style = MaterialTheme.typography.titleMedium)
                    Text(sample.slots.mapNotNull { findExercise(model, it.exerciseId)?.name }.joinToString(" · "))
                    FilledTonalButton(onClick = {
                        dispatch(Msg.App.LaunchWorkout(sample.id, restored = false, fromHistory = false))
                    }, modifier = action) { Text(stringResource(R.string.shared_start_named_workout, sample.name)) }
                }
            }
        }
        TodaySection.WORKOUT -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            when {
                view.recap != null -> RecapFocus(view.recap, dispatch)
                view.moment == TodayMoment.REST -> RestFocus(model, view.next, dispatch, plan)
                view.visit != null -> VisitFocus(model, view.visit, view.moment == TodayMoment.READY, dispatch)
                else -> NextCard(model, dispatch)
            }
            if (view.visit != null && view.recap == null && model.state.plan.size > 1) {
                val others = remember(model.state, planningToday(model), model.zone, view.visit) {
                    plannedWeek(model, planningToday(model)).first().visits.filter {
                        it.pending() && (it.occurrence.entry.target.cardio != null || view.visit.occurrence.entry.target.cardio != null)
                    }
                }
                others.filter { it.occurrence != view.visit.occurrence }.forEach {
                    VisitFocus(model, it, false, dispatch)
                }
            }
        }
        TodaySection.RECOVERY -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Food, null)
                Text("Protein · ${todayProtein(model).label}", Modifier.weight(1f), color = EisenColors.MutedForeground)
                TextButton(onClick = { dispatch(Msg.Food.OpenAdd) }) { Text(stringResource(R.string.shared_log_food)) }
            }
            view.visit?.let { VisitFocus(model, it, false, dispatch) }
        }
        TodaySection.OPEN -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (adaptive && view.next == null) RecoveryCard(model, dispatch)
            else OpenDayFocus(model, view.next, dispatch, plan)
        }
        TodaySection.PLANNER -> PlannerCard(model, dispatch, includeWeek = adaptive)
        TodaySection.WEEK -> WeekStrip(model, dispatch)
        TodaySection.FOOD -> FoodTodayCard(model, dispatch)
        TodaySection.WEIGH -> Column {
            if (morning) MorningWeight(model, dispatch)
            else WeightCardRow(weightCard(model)) { dispatch(Msg.Weight.Open()) }
        }
        TodaySection.LAST -> LastActivity(model, dispatch)
        TodaySection.BONUS -> SectionLink(section, model, view) { dispatch(Msg.Food.Open) }
        TodaySection.PROGRESS -> SectionLink(section, model, view) { dispatch(Msg.Nav.OpenProgress) }
        TodaySection.HABITS -> HabitTodayCard(model, dispatch)
    }
}

@Composable
private fun LastActivity(model: Model, dispatch: (Msg) -> Unit) {
    model.state.activitySessions.firstOrNull()?.let { last ->
        EisenCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Eyebrow(stringResource(R.string.ui_last_activity_session))
                Text(last.routine.name, style = MaterialTheme.typography.titleLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    last.routine.blocks.map { it.sport }.distinctBy { it.lowercase() }.forEach { sport ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(sportIcon(sport), contentDescription = null, Modifier.size(20.dp), tint = EisenColors.Primary)
                            Text(sport, color = EisenColors.MutedForeground)
                        }
                    }
                }
                FilledTonalButton(onClick = { dispatch(Msg.Activities.Repeat(last.id)) }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.ui_repeat_1_s_min, last.routine.minutes))
                }
            }
        }
    }
}

@Composable
internal fun ShareButton(workout: Workout, history: List<Workout>) {
    var sharing by rememberSaveable { mutableStateOf(false) }
    FilledTonalButton(
        onClick = { sharing = true },
        modifier = Modifier.fillMaxWidth().heightIn(min = ButtonHeight),
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = EisenColors.Muted, contentColor = EisenColors.Foreground),
    ) {
        Text(stringResource(R.string.ui_share_workout), fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
    if (sharing) ShareWorkoutSheet(workout, history, onDismiss = { sharing = false })
}

@Composable
private fun NextCard(model: Model, dispatch: (Msg) -> Unit, selected: String? = null) {
    val active = model.state.active
    val routines = model.state.routines
    val next = nextRoutine(model)
    val rows = rows(model)
    var expanded by rememberSaveable(active?.id) { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth()) {
        // Children pad themselves, so the chip row can scroll to the card's edges.
        Column(Modifier.padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val inset = Modifier
            val onTint = EisenColors.MutedForeground
            if (active == null) Eyebrow(stringResource(R.string.shared_next_up), inset, color = onTint)
            else {
                val sets = active.exercises.flatMap { it.sets }
                val done = sets.count { it != null }
                Text("$done of ${counted(sets.size, "set")} logged", color = EisenColors.Primary)
                if (sets.isNotEmpty()) ProgressTrack(done.toFloat() / sets.size)
            }
            if (active == null && routines.size > 1 && (expanded || rows.isEmpty())) {
                ChipRow(Modifier.fillMaxWidth(), selected = routines.indexOfFirst { it.id == next.id }) {
                    items(routines, key = { it.id }) { routine ->
                        FilterChip(
                            selected = routine.id == next.id,
                            onClick = { expanded = true; dispatch(Msg.Routines.Select(routine.id)) },
                            label = { Text(routine.name, Modifier.widthIn(max = ChipLabelMax), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier.heightIn(min = 48.dp),
                            shape = CircleShape,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = EisenColors.Muted,
                                labelColor = EisenColors.MutedForeground,
                                selectedContainerColor = EisenColors.Primary,
                                selectedLabelColor = EisenColors.OnPrimary,
                            ),
                            border = null,
                        )
                    }
                }
            }
            if (active != null) {
                val current = active.exercises.firstOrNull { it.id == (selected ?: model.rest?.exerciseId) }
                    ?: active.exercises.firstOrNull { null in it.sets }
                current?.let { log ->
                    val set = log.sets.indexOfFirst { it == null }
                    val note = if (set < 0) stringResource(R.string.ui_complete) else stringResource(R.string.ui_set_1_s_of_2_s, set + 1, log.sets.size)
                    Text("${log.name} · $note", color = EisenColors.MutedForeground)
                }
            }
            if (active != null || (rows.isEmpty() && routines.size == 1)) Text(
                active?.name ?: next.name,
                modifier = inset.semantics { heading() },
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.4).sp,
            )
            if (rows.isNotEmpty() && active != null) {
                Text(
                    "${counted(rows.size, "exercise")} · ${counted(rows.sumOf { it.sets }, "set")}",
                    modifier = inset,
                    color = onTint.copy(alpha = 0.8f),
                    fontSize = 15.sp,
                )
            }
            if (active == null && model.state.history.isEmpty() && next in io.github.alexanderop.eisen.feature.workout.defaultRoutines()) {
                Text(stringResource(R.string.ui_sample_routine_choose_your_own_weights), color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
            }
            if (rows.isEmpty()) {
                TextButton(onClick = {
                    dispatch(Msg.Nav.ShowTrain(TrainPage.STRENGTH))
                    dispatch(Msg.Nav.OpenRoutine(next.id))
                }) { LeadingIcon(Icons.AddExercise); Text(stringResource(R.string.shared_add_exercise)) }
                Text(
                    stringResource(R.string.ui_add_exercises_to_this_routine_in_train),
                    modifier = inset.padding(vertical = 12.dp),
                    color = EisenColors.MutedForeground,
                )
            } else {
                val expansion = stringResource(if (expanded) R.string.ui_expanded else R.string.ui_collapsed)
                val preview = if (expanded) stringResource(R.string.shared_hide_exercises) else stringResource(R.string.shared_view_exercises)
                if (active == null) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f).clickable(role = Role.Button) { expanded = !expanded }
                            .semantics { stateDescription = expansion }.heightIn(min = 48.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(next.name, Modifier.weight(1f, fill = false),
                                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Icon(if (expanded) Icons.ChevronUp else Icons.ChevronDown, preview)
                            }
                            Text("${counted(rows.size, "exercise")} · ${counted(rows.sumOf { it.sets }, "set")}",
                                color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (!largeText()) StartWorkout(dispatch, Modifier, true)
                    }
                } else {
                    TextButton(onClick = { expanded = !expanded }, contentPadding = PaddingValues(0.dp)) { Text(preview) }
                }
                val last = model.state.history.firstOrNull()?.startedAt
                val returning = last != null && model.now - last >= 14L * 86_400_000
                if (active == null && (expanded || returning || next.lightNext) && next.slots.any {
                    it.reps != null && findExercise(model, it.exerciseId)?.equipment != io.github.alexanderop.eisen.core.Equipment.BODYWEIGHT
                }) {
                    Text(when {
                        next.lightNext -> stringResource(R.string.ui_lighter_workout_planned_your_normal_weights_resume_afterwards)
                        returning -> stringResource(R.string.ui_back_after_two_weeks_or_more_try_fewer_sets_with_lighter_weights)
                        else -> stringResource(R.string.ui_for_a_lighter_day_halve_the_sets_and_reduce_the_weight_on_targete)
                    }, color = onTint, style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { dispatch(Msg.Settings.LightRoutine(next.id, !next.lightNext)) }) {
                        Text(if (next.lightNext) stringResource(R.string.ui_restore_normal_workout) else stringResource(R.string.ui_make_next_workout_lighter))
                    }
                }
                if (expanded) Column(inset.padding(top = 4.dp)) {
                    rows.forEach { row ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ExerciseTile(row.image, row.name, size = 40.dp)
                            if (largeText()) {
                                Column(Modifier.weight(1f)) {
                                    Text(row.name)
                                    Text("${row.sets}×${row.goal} · ${row.load}", color = EisenColors.MutedForeground)
                                }
                                return@Row
                            }
                            Text(row.name, modifier = Modifier.weight(1f))
                            Text("${row.sets}×${row.goal}", color = EisenColors.MutedForeground, style = LocalTextStyle.current.merge(TabularNumbers))
                            Text(
                                row.load,
                                modifier = Modifier.widthIn(min = 76.dp),
                                maxLines = 1,
                                style = LocalTextStyle.current.merge(TabularNumbers),
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.End,
                            )
                        }
                    }
                }
            }
            val button = inset.fillMaxWidth().heightIn(min = ButtonHeight)
            if (active != null) {
                Button(onClick = { dispatch(Msg.Nav.OpenWorkout) }, modifier = button, shape = MaterialTheme.shapes.medium) {
                    LeadingIcon(Icons.Resume)
                    Text(stringResource(R.string.shared_resume_workout), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
                // The same question and Undo as the workout screen's menu, see WorkoutSessionHost.
                TextButton(
                    onClick = { dispatch(Msg.Workout(WorkoutEvent.RequestDiscard)) },
                    modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = EisenColors.Destructive),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                ) {
                    Text(stringResource(R.string.shared_discard_workout), style = MaterialTheme.typography.labelLarge)
                }
            } else if (largeText() || rows.isEmpty()) {
                StartWorkout(dispatch, button, rows.isNotEmpty())
            }
        }
    }
}

@Composable
private fun StartWorkout(dispatch: (Msg) -> Unit, modifier: Modifier, enabled: Boolean) {
    Button(onClick = { dispatch(Msg.Workout(WorkoutEvent.Start)) }, enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp), shapes = pressShapes(14.dp)) {
        LeadingIcon(Icons.Play)
        Text(stringResource(R.string.shared_start_workout), fontWeight = FontWeight.Bold)
    }
}
