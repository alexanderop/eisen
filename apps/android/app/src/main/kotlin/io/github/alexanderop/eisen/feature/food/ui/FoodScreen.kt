package io.github.alexanderop.eisen.feature.food.ui

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import io.github.alexanderop.eisen.core.ui.LeadingIcon
import io.github.alexanderop.eisen.app.elm.mealLook
import io.github.alexanderop.eisen.app.elm.MealLook
import io.github.alexanderop.eisen.app.elm.proteinStatus
import io.github.alexanderop.eisen.feature.food.mealItemOf
import io.github.alexanderop.eisen.feature.food.MEAL_ICON
import androidx.compose.foundation.layout.widthIn
import io.github.alexanderop.eisen.core.ui.ActionIcon
import io.github.alexanderop.eisen.core.ui.ChipLabelMax
import io.github.alexanderop.eisen.core.ui.scrollFade
import io.github.alexanderop.eisen.core.ui.largeText
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.foundation.selection.toggleable
import io.github.alexanderop.eisen.feature.food.mealArt
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import io.github.alexanderop.eisen.core.ui.rememberHaptics
import io.github.alexanderop.eisen.feature.food.totalsOf
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import io.github.alexanderop.eisen.app.elm.StripDay
import io.github.alexanderop.eisen.app.elm.WeekStrip
import io.github.alexanderop.eisen.app.elm.weekStrip
import io.github.alexanderop.eisen.feature.food.FoodGoal
import io.github.alexanderop.eisen.feature.food.MAX_MEALS
import io.github.alexanderop.eisen.feature.food.TimeGroup
import io.github.alexanderop.eisen.feature.food.minuteOfDay
import io.github.alexanderop.eisen.core.ui.clockLabel
import io.github.alexanderop.eisen.feature.food.macroText
import io.github.alexanderop.eisen.app.elm.kcalLine
import io.github.alexanderop.eisen.app.elm.CheckIn
import io.github.alexanderop.eisen.app.elm.checkIn
import io.github.alexanderop.eisen.app.elm.weightCard
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import io.github.alexanderop.eisen.app.elm.foodWeek
import io.github.alexanderop.eisen.feature.food.roundKcal
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.FoodDay
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.CopyOffer
import io.github.alexanderop.eisen.app.elm.againItems
import io.github.alexanderop.eisen.app.elm.suggestedMeals
import io.github.alexanderop.eisen.app.elm.entryIcon
import io.github.alexanderop.eisen.app.elm.plannedToday
import io.github.alexanderop.eisen.app.elm.today
import io.github.alexanderop.eisen.feature.food.Daily
import io.github.alexanderop.eisen.feature.food.MAX_DAILIES
import io.github.alexanderop.eisen.feature.food.dailyTotals
import io.github.alexanderop.eisen.feature.food.FoodIcon
import io.github.alexanderop.eisen.feature.food.iconOf
import io.github.alexanderop.eisen.app.elm.Nutrient
import io.github.alexanderop.eisen.app.elm.canSaveMeal
import io.github.alexanderop.eisen.app.elm.copyOffer
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.app.elm.kcalHeadline
import io.github.alexanderop.eisen.app.elm.foodStreakText
import io.github.alexanderop.eisen.app.elm.diaryPatterns
import io.github.alexanderop.eisen.feature.food.MAX_DAILIES
import io.github.alexanderop.eisen.app.elm.planMismatch
import io.github.alexanderop.eisen.app.elm.weekPlan
import io.github.alexanderop.eisen.app.elm.openFoodDay
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.Eyebrow
import io.github.alexanderop.eisen.core.ui.Icons
import io.github.alexanderop.eisen.core.ui.SwipeHaptics
import io.github.alexanderop.eisen.core.ui.pathIcon
import io.github.alexanderop.eisen.core.ui.pressShapes
import io.github.alexanderop.eisen.feature.share.ui.ImageIcon
import io.github.alexanderop.eisen.feature.food.foodPatternPrompt
import io.github.alexanderop.eisen.feature.food.AgainItem
import io.github.alexanderop.eisen.feature.food.Meal
import io.github.alexanderop.eisen.feature.food.mealTotals
import io.github.alexanderop.eisen.feature.food.FoodEntry
import io.github.alexanderop.eisen.feature.food.amountText
import io.github.alexanderop.eisen.feature.food.gramsText
import io.github.alexanderop.eisen.feature.food.kcalText
import io.github.alexanderop.eisen.feature.food.plateTotals

private val ChevronLeft = pathIcon("ChevronLeft", "m15 18-6-6 6-6")
private val Copy = pathIcon("Copy", "M10 8h10a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H10a2 2 0 0 1-2-2V10a2 2 0 0 1 2-2z", "M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2")
internal val More = pathIcon("More", "M5 12h.01", "M12 12h.01", "M19 12h.01")
private val Info = pathIcon("Info", "M12 2a10 10 0 1 0 0 20a10 10 0 1 0 0-20z", "M12 16v-4", "M12 8h.01")
internal val ScanIcon = pathIcon("Scan", "M3 7V5a2 2 0 0 1 2-2h2", "M17 3h2a2 2 0 0 1 2 2v2", "M21 17v2a2 2 0 0 1-2 2h-2", "M7 21H5a2 2 0 0 1-2-2v-2", "M7 8v8", "M11 8v8", "M14 8v8", "M17 8v8")
private val RowShape = RoundedCornerShape(14.dp)
private val OnDestructive = Color(0xFF2B0A0A)

/** Tap the date for the calendar. Routine suggestions follow the diary on today only. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodScreen(model: Model, dispatch: (Msg) -> Unit) {
    val day = openFoodDay(model) ?: return
    val suggestions = remember(model.state, model.food.day, model.now / 60_000L, model.zone, model.plainFoods) { suggestedMeals(model) }
    val again = remember(model.state.foodLog, model.state.foods, model.plainFoods, model.now / 60_000L) { againItems(model) }
    var calendar by rememberSaveable { mutableStateOf(false) }
    val meals = model.state.meals
    val copy = copyOffer(model)
    val firstDay = day.day == today(model) && model.state.foodLog.isEmpty()
    val firstVisit = firstDay && day.goal == FoodGoal() && meals.isEmpty() && model.state.dailies.isEmpty()
    // Under an open sheet the screen is out of reach, for TalkBack too.
    var manage by rememberSaveable { mutableStateOf(false) }
    var gradesOpen by rememberSaveable(day.day) { mutableStateOf(false) }
    var sourcesOpen by rememberSaveable(day.day) { mutableStateOf(false) }
    var rotation by rememberSaveable { mutableStateOf(false) }
    var patternsOpen by rememberSaveable { mutableStateOf(false) }
    val patterns = remember(model.state.foodLog, model.state.foods, model.state.dailies, model.state.plainIcons,
        model.plainFoods, today(model), model.zone) { diaryPatterns(model) }
    val full = model.state.dailies.size >= MAX_DAILIES
    var weekly by rememberSaveable { mutableStateOf(false) }
    var groupId by rememberSaveable(day.day) { mutableStateOf<String?>(null) }
    val selectedGroup = day.groups.firstOrNull { it.entries.first().id == groupId }
    var editingIds by rememberSaveable(day.day) { mutableStateOf<List<String>?>(null) }
    val editingTime = editingIds?.let { ids -> day.groups.firstOrNull { it.entries.map(FoodEntry::id) == ids } }
    val covered = gradesOpen || sourcesOpen || patternsOpen || rotation || editingTime != null || model.food.sheet != null || manage || weekly || selectedGroup != null
    // Multi-select keeps ingredients inline so a pick can span meals.
    var open by rememberSaveable { mutableStateOf(emptyList<String>()) }
    // The entries picked for a meal: a long press starts it, a tap adds or takes one out, Back or the cross ends it.
    // Presentation only, like [open]; another day starts with none, and a deleted entry drops out.
    var picked by rememberSaveable(day.day) { mutableStateOf(emptyList<String>()) }
    val chosen = day.entries.filter { it.id in picked }
    var combineMode by rememberSaveable(day.day) { mutableStateOf(false) }
    val combining = combineMode && day.groups.size > 1
    val picking = combining || chosen.isNotEmpty()
    fun stopPicking() {
        picked = emptyList()
        combineMode = false
    }
    val haptics = rememberHaptics()
    fun pick(ids: List<String>, on: Boolean) {
        picked = if (on) (picked + ids).distinct() else picked - ids.toSet()
        haptics.toggle(on)
    }
    BackHandler(enabled = picking && !covered) { stopPicking() }
    val strip = if (calendar) weekStrip(model) else null
    val onToday = day.day == today(model)
    val review = checkIn(model) as? CheckIn.Shown
    Column(Modifier.fillMaxSize().background(EisenColors.Background).then(if (covered) Modifier.clearAndSetSemantics { } else Modifier)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (calendar) ActionIcon(ChevronLeft, stringResource(R.string.ui_previous_week), onClick = { dispatch(Msg.Food.PreviousWeek) })
            Row(
                Modifier.weight(1f).heightIn(min = 48.dp)
                    .clickable(role = Role.Button) { calendar = !calendar }
                    .semantics { contentDescription = if (calendar) "Hide week" else "Show week"; stateDescription = day.title },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(day.title, Modifier.weight(1f, fill = false).semantics { heading() }, fontSize = 26.sp,
                    fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Icon(if (calendar) Icons.ChevronUp else Icons.ChevronDown, null, tint = EisenColors.Primary)
            }
            if (strip != null) ActionIcon(
                Icons.ChevronRight,
                "Next week",
                onClick = { dispatch(Msg.Food.NextWeek) },
                enabled = strip.canGoForward,
            )
            TextButton(onClick = { manage = true }, contentPadding = PaddingValues(4.dp)) {
                Icon(Icons.Settings, null, Modifier.size(19.dp), tint = EisenColors.Foreground)
                Text(stringResource(R.string.ui_manage), Modifier.padding(start = 5.dp), color = EisenColors.Foreground, fontSize = 14.sp)
            }
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 16.dp),
        ) {
            strip?.let { item(key = "week") { WeekStripRow(it, dispatch) } }
            if (!firstVisit) item(key = "summary") {
                DaySummary(model, day, if (onToday) foodStreakText(model) else null, dispatch, { gradesOpen = true }) { sourcesOpen = true }
            }
            if (onToday) items(plannedToday(model), key = { "planned-${it.id}" }) { daily ->
                PlannedRow(daily, mealLook(model, daily.items), Modifier.animateItem().padding(top = 10.dp),
                    onOpen = { dispatch(Msg.Food.EditDaily(daily.id)) },
                    onLog = { dispatch(Msg.Food.LogDaily(daily.id)) },
                    onSkip = { dispatch(Msg.Food.SkipDaily(daily.id)) })
            }
            if (!picking && (meals.isNotEmpty() || again.isNotEmpty())) {
                item(key = "again") {
                    LogAgain(model, meals, again, onMeal = { dispatch(Msg.Food.AddMeal(it.id)) }) {
                        dispatch(Msg.Food.AddAgain(it.food.id, it.amount))
                    }
                }
            }
            if (onToday && !picking && !full) {
                foodPatternPrompt(patterns, model.state.dismissedFoodPatterns)?.let { pattern ->
                    item(key = "patterns") {
                        PatternPrompt(pattern, { patternsOpen = true }, { dispatch(Msg.Food.DismissPattern(pattern.food.id)) })
                    }
                }
            }
            if (day.entries.isEmpty()) {
                item(key = "empty") {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 42.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FoodIconImage(MEAL_ICON, size = 108.dp)
                        Text(if (firstDay) stringResource(R.string.ui_your_first_meal) else stringResource(R.string.ui_nothing_logged_on_this_day_yet), fontWeight = FontWeight.Bold, fontSize = 21.sp, textAlign = TextAlign.Center)
                        Text(if (firstVisit) stringResource(R.string.ui_tap_add_food_to_pick_what_you_ate_you_can_set_daily_targets_anyti) else stringResource(R.string.ui_add_a_food_or_repeat_a_favorite),
                            modifier = Modifier.widthIn(max = 260.dp), fontSize = 14.sp, color = EisenColors.MutedForeground, textAlign = TextAlign.Center)
                        if (firstVisit) GradeLinks({ sourcesOpen = true }, { gradesOpen = true })
                        if (day.goal == FoodGoal()) TextButton(onClick = { dispatch(Msg.Food.OpenGoal) }) { Text(stringResource(R.string.ui_set_daily_targets)) }
                    }
                }
                if (suggestions.isEmpty()) copy?.let { offer -> item(key = "copy") { CopyButton(offer) { dispatch(Msg.Food.CopyDayBefore) } } }
            } else item(key = "diary") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        DiaryHeading(stringResource(R.string.ui_food_diary), stringResource(R.string.ui_1_s_kcal_eaten, kcalText(day.totals.kcal)))
                    }
                    if (!picking && day.groups.size > 1) TextButton(onClick = { combineMode = true }) {
                        Text(stringResource(R.string.diary_combine))
                    }
                }
            }
            for ((index, group) in day.groups.withIndex()) {
                val key = group.entries.first().id
                val single = group.entries.singleOrNull()
                val shape = RoundedCornerShape(
                    topStart = if (index == 0) 18.dp else 0.dp, topEnd = if (index == 0) 18.dp else 0.dp,
                    bottomStart = if (index == day.groups.lastIndex) 18.dp else 0.dp, bottomEnd = if (index == day.groups.lastIndex) 18.dp else 0.dp,
                )
                item(key = "diary-$key") {
                    val editTime: (() -> Unit)? = if (picking) null else ({ editingIds = group.entries.map(FoodEntry::id) })
                    Column(Modifier.animateItem().clip(shape).background(EisenColors.Card)) {
                        if (index > 0) HorizontalDivider(color = EisenColors.Border)
                        if (single != null) {
                            SwipeEntry(single.name, enabled = !picking, onSwipe = { dispatch(Msg.Food.DeleteEntry(single.id)) }) {
                                EntryRow(single, entryIcon(model, single), group.minute?.let { clockLabel(it) } ?: stringResource(R.string.ui_no_time), picking, single.id in picked,
                                    onPick = { pick(listOf(single.id), it) }, onOpen = { dispatch(Msg.Food.OpenEntry(single.id)) }, onTime = editTime)
                            }
                        } else {
                            GroupRow(group, groupLook(model, group), picking && !combining && key in open, editTime,
                                checked = if (combining) key in picked else null,
                                onPickAll = { pick(group.entries.map { it.id }, true); open = open + key }) {
                                if (combining) pick(group.entries.map { it.id }, key !in picked)
                                else if (!picking) groupId = key else open = if (key in open) open - key else open + key
                            }
                        }
                    }
                }
                if (picking && !combining && key in open) items(group.entries, key = { "pick-${it.id}" }) { entry ->
                    EntryRow(entry, entryIcon(model, entry), null, true, entry.id in picked, { pick(listOf(entry.id), it) }, {})
                }
            }
            if (onToday && review != null) item(key = "check-in") {
                TextButton(onClick = { weekly = true }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                    Icon(Icons.Progress, null)
                    Text(stringResource(R.string.ui_weekly_check_in_available), Modifier.padding(horizontal = 8.dp))
                    Icon(Icons.ChevronRight, null)
                }
            }
            if (onToday) planMismatch(model)?.let { mismatch -> item(key = "plan-mismatch") {
                Box(Modifier.padding(top = 12.dp)) { PlanMismatchCard(mismatch, dispatch) }
            } }
            if (suggestions.isNotEmpty() && !picking) item(key = "usual") {
                Box(Modifier.padding(top = 12.dp)) { UsualMeals(model, suggestions, dispatch) }
            }
        }
        if (model.food.plate.isNotEmpty()) PlateWaiting(plateTotals(model.food.plate), model.food.plate.size) { dispatch(Msg.Food.OpenAdd) }
        if (combining) {
            val count = day.groups.count { it.entries.first().id in picked }
            Column(Modifier.background(EisenColors.Card).padding(horizontal = 12.dp, vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.diary_combine_hint), Modifier.weight(1f))
                    ActionIcon(Icons.Close, stringResource(R.string.shared_cancel), onClick = { stopPicking() })
                }
                PrimaryButton(stringResource(R.string.diary_combine_confirm), enabled = count >= 2) {
                    dispatch(Msg.Food.Combine(picked.toSet()))
                    stopPicking()
                }
            }
        } else if (picking) {
            PickBar(chosen, canSave = model.state.meals.size < MAX_MEALS, onClear = { picked = emptyList() }) {
                dispatch(Msg.Food.NewMealOf(chosen.map { it.id }))
                picked = emptyList()
            }
        } else {
            FoodActions(dispatch, Modifier.background(EisenColors.Background).padding(horizontal = 12.dp, vertical = 10.dp))
        }
    }
    if (patternsOpen) FoodPatternsSheet(patterns, full, close = { patternsOpen = false }, review = {
        patternsOpen = false
        dispatch(Msg.Food.SchedulePattern(it))
    }, schedules = {
        patternsOpen = false
        dispatch(Msg.Food.OpenDailies)
    })
    if (manage) ManageFood(model, picking, copy.takeIf { suggestions.isNotEmpty() },
        onRotation = { manage = false; rotation = true },
        onPatterns = { manage = false; patternsOpen = true }, onWeek = { manage = false; weekly = true }, close = { manage = false }) {
        if (it !is Msg.Food.DiaryPreferences) manage = false
        dispatch(it)
    }
    if (gradesOpen) GradeSheet(model, day.day, dispatch) { gradesOpen = false }
    if (sourcesOpen) FoodSheet(stringResource(R.string.ui_nutrient_sources), { sourcesOpen = false }) {
        var nutrient by rememberSaveable { mutableStateOf(Nutrient.PROTEIN) }
        SourceDetail(model, day.day, nutrient) { nutrient = it }
    }
    if (rotation) FoodRotationSheet(model) { rotation = false }
    if (weekly) FoodSheet(stringResource(R.string.shared_weekly_check_in), { weekly = false }) {
        if (review != null) CheckInCard(review, model.state.settings.unit) { weekly = false; dispatch(it) }
        val week = foodWeek(model)
        if (week == null) Text(stringResource(R.string.ui_log_food_to_see_your_week_here), color = EisenColors.MutedForeground)
        else {
            Text("${counted(week.loggedDays, "day")} logged in the last 7 days", color = EisenColors.MutedForeground)
            for (date in week.days) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(date.name)
                Text(if (date.logged) "${kcalText(date.kcal)} kcal" else "—", fontWeight = FontWeight.Bold)
            }
        }
        weekPlan(model)?.let { week -> WeekPlanCard(week) { weekly = false; dispatch(it) } }
        SecondaryButton(stringResource(R.string.ui_review_targets)) { weekly = false; dispatch(Msg.Food.OpenGoal) }
    }
    if (editingTime != null) {
        val now = minuteOfDay(model.now, model.zone)
        var minute by rememberSaveable(editingIds) { mutableStateOf(editingTime.minute) }
        val entries = editingTime.entries
        val label = entries.singleOrNull()?.name ?: counted(entries.size, "food")
        FoodSheet(stringResource(R.string.shared_change_time), { editingIds = null }) {
            Text("$label · ${day.title}", fontWeight = FontWeight.SemiBold)
            TimeField(minute, now) { minute = it }
            PrimaryButton(if (entries.size == 1) stringResource(R.string.ui_save_time) else "Set time for all $label", enabled = minute != null) {
                val selected = minute ?: return@PrimaryButton
                editingIds = null
                dispatch(Msg.Food.ChangeGroupTime(entries.map(FoodEntry::id), selected))
            }
        }
    }
    if (selectedGroup != null) GroupSheet(model, selectedGroup, close = { groupId = null }) {
        groupId = null
        dispatch(it)
    }
    FoodSheets(model, dispatch)
}

/**
 * The week of the day shown: a small bar per day against the goal (or against the fullest day without one), today in
 * the colour of the app, the day shown on a tile. A tap opens a day; a day to come is not tappable. A swipe moves a
 * week, as the arrows of the bar do, never into the weeks to come.
 */
@Composable
private fun WeekStripRow(strip: WeekStrip, dispatch: (Msg) -> Unit) {
    Column {
        val scale = strip.days.maxOf { it.kcal }.coerceAtLeast(1)
        var dragged by remember { mutableFloatStateOf(0f) }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= StripCellWidth * strip.days.size) {
                Row(
                    Modifier.fillMaxWidth().pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragStart = { dragged = 0f },
                            onDragEnd = {
                                if (dragged > 80.dp.toPx()) dispatch(Msg.Food.PreviousWeek) else if (dragged < -80.dp.toPx()) dispatch(Msg.Food.NextWeek)
                            },
                        ) { _, amount -> dragged += amount }
                    },
                ) {
                    for (day in strip.days) StripCell(day, scale, Modifier.weight(1f)) { dispatch(Msg.Food.OpenDay(day.day)) }
                }
            } else {
                // A narrow phone: each day keeps a 48 dp target and the week scrolls under the thumb; the arrows move a week.
                val scroll = rememberScrollState()
                Row(Modifier.fillMaxWidth().scrollFade(scroll).horizontalScroll(scroll)) {
                    for (day in strip.days) StripCell(day, scale, Modifier.width(StripCellWidth)) { dispatch(Msg.Food.OpenDay(day.day)) }
                }
            }
        }
    }
}

@Composable
private fun StripCell(day: StripDay, scale: Int, modifier: Modifier, onOpen: () -> Unit) {
    val label = listOfNotNull("${day.name} ${day.date}", if (day.logged) "${kcalText(day.kcal)} kcal" else null, if (day.today) "today" else null).joinToString(", ")
    Column(
        modifier
            .heightIn(min = 72.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (day.shown) EisenColors.Muted else Color.Transparent)
            .then(if (day.future) Modifier else Modifier.clickable(role = Role.Button, onClickLabel = "Show") { onOpen() })
            .semantics(mergeDescendants = true) {
                contentDescription = label
                selected = day.shown
            }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(day.name.take(1), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (day.today) EisenColors.Primary else EisenColors.MutedForeground)
        Box(Modifier.width(10.dp).height(28.dp).clip(RoundedCornerShape(5.dp)).background(EisenColors.Muted), contentAlignment = Alignment.BottomCenter) {
            val fraction = (day.kcal.toFloat() / (day.goal ?: scale)).coerceIn(0f, 1f)
            if (fraction > 0f) Box(Modifier.fillMaxWidth().fillMaxHeight(fraction).clip(RoundedCornerShape(5.dp)).background(if (day.future) EisenColors.Muted else EisenColors.Primary))
        }
        Text(day.date.toString(), fontSize = 13.sp, fontWeight = if (day.shown) FontWeight.Bold else FontWeight.Normal, color = if (day.future) EisenColors.MutedForeground else EisenColors.Foreground)
    }
}

/** The narrowest a day of the week strip gets: a target of 48 dp. */
private val StripCellWidth = 48.dp

private val Flame = pathIcon("Calories", "M12 22c4.4 0 8-3.1 8-8 0-3.1-1.6-5.8-4-8 .2 2-1 4-2.6 4.7C14 6 10 2 10 2s.3 4.6-2.9 8C5 12 4 13.3 4 15a8 8 0 0 0 8 7Z")
private val Protein = pathIcon("Protein", "M6 15a6 6 0 0 1 0-8l3-3a7 7 0 0 1 10 10l-3 3a6 6 0 0 1-8 0l-3 3a2 2 0 1 1-2-2l3-3Z", "M12 6q3-1 4 2")

@Composable
private fun GradeLinks(sources: () -> Unit, grades: () -> Unit) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        TextButton(onClick = sources) { Text(stringResource(R.string.ui_nutrient_sources)) }
        TextButton(onClick = grades) { Text(stringResource(R.string.ui_food_grades)) }
    }
}

@Composable
private fun DaySummary(model: Model, day: FoodDay, streak: String?, dispatch: (Msg) -> Unit, grades: () -> Unit, sources: () -> Unit) {
    var detailed by rememberSaveable { mutableStateOf(false) }
    val goal = day.goal
    val totals = day.totals
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(19.dp))
        .background(Brush.horizontalGradient(listOf(Color(0xFF1D211C), Color(0xFF181A1E))))) {
        Row(
            Modifier.fillMaxWidth()
                .clickable(role = Role.Button, onClickLabel = if (detailed) "Hide macros" else "Show macros") { detailed = !detailed }
                .semantics { contentDescription = "Macros"; stateDescription = if (detailed) "Expanded" else "Collapsed" }
                .padding(vertical = 16.dp),
        ) {
            Metric(stringResource(R.string.ui_calories), totals.kcal, goal.kcal, "kcal", Flame, EisenColors.Primary, kcalHeadline(day), Modifier.weight(1f))
            Box(Modifier.width(1.dp).height(78.dp).align(Alignment.CenterVertically).background(EisenColors.Border))
            Metric(stringResource(R.string.ui_protein), roundKcal(totals.protein), goal.protein, "g", Protein, Color(0xFF84CAFF),
                if (goal.protein != null && roundKcal(totals.protein) > goal.protein)
                    "${roundKcal(totals.protein) - goal.protein} g protein over"
                else proteinStatus(totals.protein, goal.protein), Modifier.weight(1f))
        }
        if (detailed) Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            HorizontalDivider(color = EisenColors.Border)
            Bar(stringResource(R.string.ui_calories), totals.kcal.toDouble(), goal.kcal?.toDouble(), kcalLine(totals.kcal, goal.kcal))
            Bar(stringResource(R.string.ui_protein), totals.protein, goal.protein?.toDouble(), macroText(totals.protein, goal.protein))
            Bar(stringResource(R.string.ui_carbs), totals.carbs, goal.carbs?.toDouble(), macroText(totals.carbs, goal.carbs))
            Bar(stringResource(R.string.ui_fat), totals.fat, goal.fat?.toDouble(), macroText(totals.fat, goal.fat))
            TextButton(onClick = { dispatch(Msg.Food.OpenGoal) }) { Text(stringResource(R.string.ui_edit_targets)) }
        }
        GradeLinks(sources, grades)
        WorkoutBonus(model, day, dispatch)
        streak?.let { StreakLine(it) }
    }
}

@Composable
private fun Metric(label: String, eaten: Int, goal: Int?, unit: String, icon: ImageVector, tint: Color, description: String, modifier: Modifier) {
    val status = when {
        goal == null -> "eaten"
        eaten > goal -> "over"
        else -> "left"
    }
    val value = if (goal == null) eaten else kotlin.math.abs(goal - eaten)
    Column(modifier.padding(horizontal = 15.dp).semantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(icon, null, Modifier.size(16.dp), tint = tint)
            Text("$label $status", fontSize = 13.sp, lineHeight = 17.sp, color = Color(0xFFD0D4DA))
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(kcalText(value), Modifier.weight(1f, fill = false).alignByBaseline(), fontWeight = FontWeight.Bold,
                autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = 34.sp), maxLines = 1)
            Text(unit, Modifier.alignByBaseline(), fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Color(0xFFD0D4DA))
        }
        if (goal != null && goal > 0) Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Color(0xFF383C41))) {
            val fraction = (eaten.toFloat() / goal).coerceIn(0f, 1f)
            if (fraction > 0) Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).clip(CircleShape).background(tint))
        }
    }
}

@Composable
private fun DiaryHeading(title: String, detail: String) {
    FlowRow(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 9.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(title, Modifier.semantics { heading() }, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Text(detail, color = EisenColors.MutedForeground, fontSize = 13.sp)
    }
}

/** A labelled bar: what was eaten against the goal, full at the goal and past it. Without a goal only the number. */
@Composable
private fun Bar(label: String, value: Double, goal: Double?, text: String, display: String = label) {
    Column(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            contentDescription = "$label $text"
            if (goal != null && goal > 0) progressBarRangeInfo = ProgressBarRangeInfo((value / goal).toFloat().coerceIn(0f, 1f), 0f..1f)
        },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(display, color = EisenColors.MutedForeground, modifier = Modifier.padding(end = 8.dp))
            Text(text, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, color = EisenColors.Foreground)
        }
        if (goal != null && goal > 0) {
            val fraction = (value / goal).toFloat().coerceIn(0f, 1f)
            Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(EisenColors.Muted)) {
                if (fraction > 0f) Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(EisenColors.Primary))
            }
        }
    }
}

private fun groupLook(model: Model, group: TimeGroup): MealLook {
    val automatic = if (group.minute == null) MealLook(counted(group.entries.size, "food"), null, MEAL_ICON)
        else mealLook(model, group.entries.map(::mealItemOf))
    val choice = group.entries.firstNotNullOfOrNull { it.diary } ?: return automatic
    return automatic.copy(title = choice.name ?: automatic.title, art = mealArt(choice.picture) ?: automatic.art)
}

private enum class GroupAction(val label: String) {
    RENAME("Rename meal"), PICTURE("Change picture"), SEPARATE("Separate ingredients"), ALL("Ungroup all")
}

@Composable
private fun GroupSheet(model: Model, group: TimeGroup, close: () -> Unit, dispatch: (Msg) -> Unit) {
    val look = groupLook(model, group)
    val ids = group.entries.map { it.id }
    val choice = group.entries.firstNotNullOfOrNull { it.diary }
    var menu by remember { mutableStateOf(false) }
    var action by rememberSaveable { mutableStateOf<GroupAction?>(null) }
    var selected by rememberSaveable { mutableStateOf(listOf<String>()) }
    var name by rememberSaveable { mutableStateOf(look.title) }
    var picture by rememberSaveable { mutableStateOf(choice?.picture) }
    FoodSheet(action?.label ?: look.title, close, actions = {
        if (action == null && ids.size > 1) Box {
            ActionIcon(More, stringResource(R.string.ui_manage_meal), onClick = { menu = true })
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                for (option in GroupAction.entries) DropdownMenuItem(text = { Text(option.label) }, onClick = {
                    menu = false
                    if (option == GroupAction.ALL) dispatch(Msg.Food.Separate(ids, ids.toSet())) else action = option
                })
            }
        }
    }) {
        if (action != null) {
            if (action == GroupAction.SEPARATE) {
                Text(stringResource(R.string.ui_choose_foods_to_show_separately_times_and_nutrition_stay_the_same))
                Column(Modifier.clip(RowShape)) {
                    for (entry in group.entries) EntryRow(entry, entryIcon(model, entry), null, true, entry.id in selected,
                        { selected = if (it) selected + entry.id else selected - entry.id }, {})
                }
                PrimaryButton("Separate ${counted(selected.size, "ingredient")}", enabled = selected.isNotEmpty()) {
                    dispatch(Msg.Food.Separate(ids, selected.toSet()))
                }
            } else {
                Text(stringResource(R.string.ui_only_this_diary_entry_will_change), color = EisenColors.MutedForeground)
                if (action == GroupAction.RENAME) {
                    NameField(name) { name = it }
                    TextButton(onClick = { dispatch(Msg.Food.EditGroup(ids, null, choice?.picture)) }) { Text(stringResource(R.string.ui_use_automatic_name)) }
                } else ChooseMealPicture(mealLook(model, group.entries.map(::mealItemOf)), picture) { picture = it }
                PrimaryButton(stringResource(R.string.shared_save_changes), enabled = name.isNotBlank()) {
                    dispatch(Msg.Food.EditGroup(ids, if (action == GroupAction.RENAME) name else choice?.name, picture))
                }
            }
            SecondaryButton(stringResource(R.string.shared_cancel)) { action = null; selected = emptyList(); name = look.title; picture = choice?.picture }
            return@FoodSheet
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MealPicture(look, 64.dp)
            Column {
                look.extras?.let { Text(it, color = EisenColors.MutedForeground) }
                Text("${kcalText(group.totals.kcal)} kcal · ${gramsText(group.totals.protein)} protein", fontWeight = FontWeight.Bold)
                Text(listOfNotNull(openFoodDay(model)?.title, group.minute?.let { clockLabel(it) }).joinToString(" · "), color = EisenColors.MutedForeground)
            }
        }
        Text(stringResource(R.string.ui_ingredients), fontWeight = FontWeight.SemiBold)
        Column(Modifier.clip(RowShape).background(EisenColors.Muted)) {
            group.entries.forEachIndexed { index, entry ->
                if (index > 0) HorizontalDivider(color = EisenColors.Border)
                SwipeEntry(entry.name, separate = true, onSwipe = { dispatch(Msg.Food.Separate(ids, setOf(entry.id))) }) {
                    EntryRow(entry, entryIcon(model, entry), null, false, false, {}, { dispatch(Msg.Food.OpenEntry(entry.id)) })
                }
            }
        }
        if (model.state.meals.size < MAX_MEALS) SecondaryButton(stringResource(R.string.shared_save_as_meal)) { dispatch(Msg.Food.NewMealOf(ids)) }
        if (model.state.dailies.size < MAX_DAILIES) SecondaryButton(stringResource(R.string.shared_schedule_meal)) { dispatch(Msg.Food.NewDaily(ids)) }
        RemoveFromDiary { dispatch(Msg.Food.DeleteGroup(ids)) }
    }
}

@Composable
private fun Modifier.diarySelection(picked: Boolean, muted: Boolean = false): Modifier =
    if (picked) background(EisenColors.Primary.copy(alpha = 0.14f)).border(1.5.dp, EisenColors.Primary, RowShape)
    else background(if (muted) EisenColors.Muted else EisenColors.Card)

@Composable
private fun GroupRow(group: TimeGroup, look: MealLook, open: Boolean, onTime: (() -> Unit)?, checked: Boolean?, onPickAll: () -> Unit, onToggle: () -> Unit) {
    val time = group.minute?.let { clockLabel(it) } ?: stringResource(R.string.ui_no_time)
    val count = counted(group.entries.size, "food")
    val stacked = largeText()
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .diarySelection(checked == true)
            .then(if (checked != null) Modifier.toggleable(checked, role = Role.Checkbox) { onToggle() }
                else Modifier.combinedClickable(role = Role.Button, onClickLabel = if (open) "Hide its foods" else "Show its foods", onLongClickLabel = "Pick its foods for a meal", onLongClick = onPickAll) { onToggle() })
            .semantics(mergeDescendants = true) {
                contentDescription = "$time, $count, ${kcalText(group.totals.kcal)} kcal"
                if (checked == null) stateDescription = if (open) "Open" else "Closed"
            }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (checked != null) PickMark(checked)
        MealPicture(look, rowIconSize()?.let { 48.dp })
        Column(Modifier.weight(1f)) {
            Text(look.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = EisenColors.Foreground, maxLines = 2, overflow = TextOverflow.Ellipsis)
            look.extras?.let { Text(it, color = EisenColors.MutedForeground, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis) }
            Text("$time · ${gramsText(group.totals.protein)} protein", color = EisenColors.MutedForeground, fontSize = 13.sp)
            if (stacked) {
                DiaryCalories(group.totals.kcal)
                Text(count, color = EisenColors.MutedForeground, fontSize = 13.sp)
            }
        }
        if (!stacked) DiaryCalories(group.totals.kcal)
        if (onTime != null) DiaryClock("$count, $time", onTime)
        else if (checked == null) Icon(if (open) Icons.ChevronUp else Icons.ChevronRight, null, Modifier.size(18.dp), tint = EisenColors.MutedForeground)
    }
}

/**
 * An entry: its picture, its name, its time when it stands alone in the timeline, its amount and its calories. A tap
 * changes it. The picture is decoration: the row reads the name.
 */
@Composable
private fun EntryRow(entry: FoodEntry, icon: FoodIcon, time: String?, picking: Boolean, picked: Boolean, onPick: (Boolean) -> Unit, onOpen: () -> Unit, onTime: (() -> Unit)? = null) {
    val amount = entry.amount?.let { amountText(it, entry.unit) }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = if (time == null) 62.dp else 76.dp)
            .diarySelection(picked, muted = time == null)
            // While foods are picked for a meal a tap picks; else it changes the entry, and a long press starts picking.
            .combinedClickable(
                role = if (picking) Role.Checkbox else Role.Button,
                onClickLabel = if (picking) null else "Change",
                onLongClickLabel = if (picking || time == null) null else "Pick for a meal",
                onLongClick = if (picking || time == null) null else ({ onPick(true) }),
            ) { if (picking) onPick(!picked) else onOpen() }
            .semantics(mergeDescendants = true) {
                contentDescription = listOfNotNull(entry.name, amount, "${kcalText(entry.kcal)} kcal").joinToString(", ")
                if (picking) selected = picked
            }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (picking) PickMark(picked)
        rowIconSize()?.let { FoodIconImage(icon, size = if (time == null) it else 48.dp) }
        Column(Modifier.weight(1f)) {
            Text(entry.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = EisenColors.Foreground)
            val line = listOfNotNull(time, "Daily".takeIf { entry.daily != null }, amount).joinToString(" · ")
            val detail = when {
                picking -> line
                time == null -> listOf(line, stringResource(R.string.shared_edit)).filter { it.isNotEmpty() }.joinToString(" · ")
                else -> listOfNotNull(time, "Daily".takeIf { entry.daily != null }, "${gramsText(entry.protein)} protein").joinToString(" · ")
            }
            if (onTime != null && !picking) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Pencil, null, Modifier.size(14.dp), tint = EisenColors.MutedForeground)
                    Text(amount ?: stringResource(R.string.shared_edit), color = EisenColors.Foreground, fontSize = 13.sp)
                }
            }
            if (detail.isNotEmpty()) Text(detail, color = EisenColors.MutedForeground, fontSize = 13.sp)
            if (largeText()) DiaryCalories(entry.kcal)
        }
        if (!largeText()) DiaryCalories(entry.kcal)
        if (onTime != null) DiaryClock("${entry.name}, $time", onTime)
        else if (!picking) Icon(Icons.ChevronRight, contentDescription = null, tint = EisenColors.MutedForeground, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun DiaryClock(label: String, onClick: () -> Unit) {
    ActionIcon(ClockIcon, "Change time for $label", onClick = onClick, tint = EisenColors.Primary)
}

@Composable
private fun DiaryCalories(kcal: Int) {
    Column(horizontalAlignment = Alignment.End) {
        Text(kcalText(kcal), fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text("kcal", fontSize = 12.sp, lineHeight = 14.sp, color = EisenColors.MutedForeground)
    }
}

/** The round mark of a row while foods are picked: filled with a tick when it is picked, an empty ring when not. */
@Composable
private fun PickMark(picked: Boolean) {
    Box(
        Modifier.size(24.dp).clip(CircleShape)
            .then(if (picked) Modifier.background(EisenColors.Primary) else Modifier.border(2.dp, EisenColors.MutedForeground, CircleShape)),
        contentAlignment = Alignment.Center,
    ) {
        if (picked) Icon(Icons.Check, contentDescription = null, tint = EisenColors.OnPrimary, modifier = Modifier.size(16.dp))
    }
}

/**
 * The bar at the bottom while foods are picked, in place of Scan, Add and kcal: how many, what they add up to, the cross
 * that ends picking and "Save as meal", which opens the new meal with them.
 */
@Composable
private fun PickBar(chosen: List<FoodEntry>, canSave: Boolean, onClear: () -> Unit, onSave: () -> Unit) {
    val totals = totalsOf(chosen)
    Row(
        Modifier.fillMaxWidth().background(EisenColors.Card).padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ActionIcon(Icons.Close, stringResource(R.string.ui_stop_picking), onClick = onClear, button = Modifier.size(48.dp))
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
            Text("${chosen.size} picked", fontWeight = FontWeight.Bold, color = EisenColors.Foreground)
            Text("${kcalText(totals.kcal)} kcal · ${gramsText(totals.protein)} protein", color = EisenColors.MutedForeground, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Button(onClick = onSave, enabled = canSave, modifier = Modifier.height(52.dp), shapes = pressShapes(14.dp), contentPadding = PaddingValues(horizontal = 16.dp)) {
            ButtonLabel(stringResource(R.string.shared_save_as_meal))
        }
    }
}

/**
 * A daily still to come today: its time, its picture, its name and what it adds, dimmed, since it does not count yet.
 * The tick logs it now; "Skip" leaves it out today, with Undo. One that logs itself does so at its time.
 */
@Composable
private fun PlannedRow(daily: Daily, look: MealLook, modifier: Modifier, onOpen: () -> Unit, onLog: () -> Unit, onSkip: () -> Unit) {
    val totals = dailyTotals(daily)
    val when_ = clockLabel(daily.minute) + if (daily.auto) " · Automatic" else " · Awaiting you"
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RowShape)
            .background(Color(0xFF191F1B))
            .padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MealPicture(look, rowIconSize())
        Column(Modifier.weight(1f).heightIn(min = 48.dp).clickable(onClick = onOpen).semantics(mergeDescendants = true) { contentDescription = "${daily.name}, $when_, ${kcalText(totals.kcal)} kcal, not counted yet" }) {
            Text(daily.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Text(when_, color = EisenColors.MutedForeground, fontSize = 13.sp)
        }
        TextButton(onClick = onSkip, modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Skip ${daily.name} today" }) {
            Text(stringResource(R.string.ui_skip), fontWeight = FontWeight.SemiBold)
        }
        FilledTonalButton(onClick = onLog, modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Log ${daily.name} now" },
            shapes = pressShapes(14.dp), contentPadding = PaddingValues(horizontal = 12.dp),
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = EisenColors.Muted, contentColor = EisenColors.Foreground)) {
            Text(stringResource(R.string.shared_log))
        }
    }
}

/** "Copy yesterday" on an empty day, with what it copies. */
@Composable
private fun CopyButton(offer: CopyOffer, onCopy: () -> Unit) {
    FilledTonalButton(
        onClick = onCopy,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        shapes = pressShapes(14.dp),
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = EisenColors.Muted, contentColor = EisenColors.Foreground),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(offer.label, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text("${counted(offer.foods, "food")} · ${kcalText(offer.kcal)} kcal", color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** The picture in a chip of "Log again". */
private val ChipIconSize = 32.dp

/**
 * The meals and the foods logged most often lately in one row that scrolls sideways: one tap logs one again, with Undo.
 * A meal has the colour of the app around it and says its calories; a food has its picture.
 */
@Composable
private fun LogAgain(model: Model, meals: List<Meal>, items: List<AgainItem>, onMeal: (Meal) -> Unit, onAdd: (AgainItem) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        DiaryHeading("Log again", "One tap")
        val scroll = rememberScrollState()
        Row(Modifier.fillMaxWidth().scrollFade(scroll).horizontalScroll(scroll), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (meal in meals) {
                val kcal = kcalText(mealTotals(meal).kcal)
                SuggestionChip(
                    onClick = { onMeal(meal) },
                    label = { ChipLabel(meal.name, "$kcal kcal") },
                    icon = { MealPicture(mealLook(model, meal.items, meal), ChipIconSize) },
                    modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Add meal ${meal.name}, $kcal kcal" },
                    shape = RoundedCornerShape(16.dp),
                    colors = SuggestionChipDefaults.suggestionChipColors(containerColor = EisenColors.Card, labelColor = EisenColors.Foreground),
                    border = BorderStroke(1.dp, EisenColors.Border),
                )
            }
            for (item in items) {
                val text = "${item.food.name} ${amountText(item.amount, item.food.unit)}"
                SuggestionChip(
                    onClick = { onAdd(item) },
                    label = { ChipLabel(item.food.name, amountText(item.amount, item.food.unit)) },
                    icon = { FoodIconImage(iconOf(item.food), size = ChipIconSize) },
                    modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Add $text again" },
                    shape = RoundedCornerShape(16.dp),
                    colors = SuggestionChipDefaults.suggestionChipColors(containerColor = EisenColors.Card, labelColor = EisenColors.Foreground),
                    border = BorderStroke(1.dp, EisenColors.Border),
                )
            }
        }
    }
}

/** Show the serving before a one-tap repeat. */
@Composable
private fun ChipLabel(text: String, portion: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Column {
            Text(text, Modifier.widthIn(max = ChipLabelMax), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(portion, style = MaterialTheme.typography.labelSmall, color = EisenColors.MutedForeground)
        }
        Text(stringResource(R.string.shared_log), color = EisenColors.Primary, fontWeight = FontWeight.Bold)
    }
}

/** A way into what the diary keeps: its name, how much of it there is, and where a tap goes. */
@Composable
private fun ManageFood(model: Model, picking: Boolean, copy: CopyOffer?, onRotation: () -> Unit, onPatterns: () -> Unit, onWeek: () -> Unit, close: () -> Unit, dispatch: (Msg) -> Unit) {
    val goal = model.state.foodGoal
    val targets = listOfNotNull(goal.kcal?.let { "${kcalText(it)} kcal" }, goal.protein?.let { "$it g protein" })
    val weight = weightCard(model)
    val count = model.state.dailies.count { it.on }
    FoodSheet("Manage food", close) {
        val settings = model.state.settings
        Column(Modifier.clip(RowShape).background(EisenColors.Muted)) {
            ManageRow(stringResource(R.string.ui_daily_targets), targets.joinToString(" · ").ifEmpty { stringResource(R.string.ui_set_calories_and_protein) }, TargetIcon) { dispatch(Msg.Food.OpenGoal) }
            ManageRow(stringResource(R.string.ui_saved_meals), "${model.state.meals.size} saved", SaveIcon) { dispatch(Msg.Food.OpenMeals) }
            ManageRow(stringResource(R.string.ui_food_patterns), stringResource(R.string.ui_repeated_foods_and_suggested_schedules), Icons.Progress, onPatterns)
            ManageRow(stringResource(R.string.ui_schedules), if (count > 0) "$count active" else stringResource(R.string.ui_plan_food_for_specific_days), ClockIcon) { dispatch(Msg.Food.OpenDailies) }
            ManageRow(stringResource(R.string.shared_weight), weight?.label ?: stringResource(R.string.ui_record_a_weigh_in), Icons.Scale) { dispatch(Msg.Weight.Open()) }
            ManageRow(stringResource(R.string.shared_weekly_check_in), stringResource(R.string.ui_review_your_week), Icons.Progress, onWeek)
            ManageRow(stringResource(R.string.shared_share_food_rotation), stringResource(R.string.ui_your_top_10_foods_as_a_story), ImageIcon, onRotation)
        }
        Column {
            if (copy != null) MenuItem("${copy.label} · ${kcalText(copy.kcal)} kcal", Copy) { dispatch(Msg.Food.CopyDayBefore) }
            if (canSaveMeal(model) && !picking) MenuItem(stringResource(R.string.shared_save_as_meal), Icons.Plus) { dispatch(Msg.Food.NewMeal) }
            if (model.state.mealPreferences.any { it.hidden }) MenuItem("Restore hidden suggestions", Icons.Plus) { dispatch(Msg.Food.RestoreSuggestions) }
            MenuItem("Copy day as Markdown", Copy) { dispatch(Msg.Food.CopyDay) }
            MenuItem("Food data", Info) { dispatch(Msg.Food.OpenCredit) }
        }
        Text(stringResource(R.string.ui_diary_preferences), fontWeight = FontWeight.Bold)
        DiarySwitch("Automatically group foods", stringResource(R.string.diary_group_help), settings.groupFoods) {
            dispatch(Msg.Food.DiaryPreferences(it, settings.recognizeMeals))
        }
        DiarySwitch("Recognize meal names", "Suggest a name and picture from the ingredients.", settings.recognizeMeals) {
            dispatch(Msg.Food.DiaryPreferences(settings.groupFoods, it))
        }
    }
}

@Composable
private fun DiarySwitch(title: String, detail: String, checked: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = change),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(detail, color = EisenColors.MutedForeground, fontSize = 13.sp)
        }
        Switch(checked, onCheckedChange = null)
    }
}

private val SaveIcon = pathIcon("Save", "M6 3h12v18l-6-4-6 4z")
private val TargetIcon = pathIcon("Target", "M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0Z", "M16 12a4 4 0 1 1-8 0 4 4 0 1 1 8 0Z")
private val ClockIcon = pathIcon("Clock", "M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0Z", "M12 7v5l3 2")

@Composable
private fun ManageRow(title: String, subtitle: String, icon: ImageVector, onOpen: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(role = Role.Button, onClick = onOpen).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(21.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, fontSize = 13.sp, color = EisenColors.MutedForeground)
        }
        Icon(Icons.ChevronRight, null, Modifier.size(18.dp), tint = EisenColors.MutedForeground)
    }
}

@Composable
private fun MenuItem(text: String, icon: ImageVector, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(text, fontSize = 14.sp) },
        leadingIcon = { Icon(icon, null, Modifier.size(20.dp), tint = EisenColors.MutedForeground) }, onClick = onClick)
}

/** A plate left on the add screen: what is on it, and a tap goes back to it. */
@Composable
private fun PlateWaiting(totals: io.github.alexanderop.eisen.feature.food.Totals, foods: Int, onOpen: () -> Unit) {
    TextButton(onClick = onOpen, modifier = Modifier.fillMaxWidth().background(EisenColors.Card).heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 16.dp)) {
        Text("On the plate: ${counted(foods, "food")} · ${kcalText(totals.kcal)} kcal", fontWeight = FontWeight.SemiBold)
    }
}

/** The add screen as the one wide button, with Scan and quick kcal beside it, at the bottom where the thumb is. */
@Composable
internal fun FoodActions(dispatch: (Msg) -> Unit, modifier: Modifier = Modifier, fromToday: Boolean = false) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val label = stringResource(R.string.shared_add_food)
        val style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold)
        val measured = rememberTextMeasurer().measure(label, style)
        val labelWidth = with(LocalDensity.current) { measured.size.width.toDp() }
        val scanWidth = 60.dp
        val quickWidth = 98.dp
        val gap = 8.dp
        val padding = 8.dp
        val stacked = largeText() || labelWidth + padding * 2 + scanWidth + quickWidth + gap * 2 + 24.dp > maxWidth
        val tonal = ButtonDefaults.filledTonalButtonColors(containerColor = EisenColors.Muted, contentColor = EisenColors.Foreground)

        @Composable fun Add(modifier: Modifier) {
            Button(onClick = { dispatch(Msg.Food.OpenAdd) }, modifier = modifier.heightIn(min = 52.dp),
                shapes = pressShapes(14.dp), contentPadding = PaddingValues(horizontal = padding)) {
                if (!stacked) LeadingIcon(Icons.Plus)
                Text(label, style = style, textAlign = TextAlign.Center)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            if (stacked) Add(Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                FilledTonalButton(onClick = { dispatch(if (fromToday) Msg.Food.OpenScan else Msg.Food.Scan) },
                    modifier = (if (stacked) Modifier.weight(1f) else Modifier.width(scanWidth)).heightIn(min = 52.dp),
                    shapes = pressShapes(14.dp), colors = tonal, contentPadding = PaddingValues(0.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (!stacked) Icon(ScanIcon, null, Modifier.size(20.dp))
                        Text("Scan", style = style)
                    }
                }
                if (!stacked) Add(Modifier.weight(1f))
                FilledTonalButton(onClick = { dispatch(Msg.Food.OpenQuick) },
                    modifier = (if (stacked) Modifier.weight(1f) else Modifier.width(quickWidth)).heightIn(min = 52.dp),
                    shapes = pressShapes(14.dp), colors = tonal, contentPadding = PaddingValues(0.dp)) {
                    if (stacked) Text("+ kcal", Modifier.semantics { contentDescription = "Quick kcal" }, style = style)
                    else ButtonLabel("Quick kcal")
                }
            }
        }
    }
}

/** A button's text on one line: a large font makes it smaller instead of breaking it. */
@Composable
internal fun ButtonLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 16.sp))
}

/**
 * A left swipe separates an ingredient inside a meal or deletes a standalone entry. Both offer Undo. It takes 40% of the width or a fling, so a
 * sloppy scroll deletes nothing. TalkBack gets the same as an action.
 */
@Composable
private fun SwipeEntry(name: String, separate: Boolean = false, enabled: Boolean = true, onSwipe: () -> Unit, content: @Composable () -> Unit) {
    if (!enabled) {
        content()
        return
    }
    val action = if (separate) "Separate" else stringResource(R.string.shared_delete)
    val ink = if (separate) MaterialTheme.colorScheme.onPrimary else OnDestructive
    // Not saved: an entry brought back by Undo comes back as a row, not as a swiped-away one.
    val state = remember { SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, positionalThreshold = { it * 0.4f }) }
    SwipeHaptics(state)
    SwipeToDismissBox(
        state = state,
        backgroundContent = {
            if (state.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                Row(
                    Modifier.fillMaxSize().clip(RowShape).background(if (separate) MaterialTheme.colorScheme.primary else EisenColors.Destructive).padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!separate) Icon(Icons.Trash, contentDescription = null, tint = ink)
                    Text(action, color = ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        },
        modifier = Modifier.semantics { customActions = listOf(CustomAccessibilityAction("$action $name") { onSwipe(); true }) },
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        onDismiss = { onSwipe() },
    ) {
        content()
    }
}
