package io.github.alexanderop.eisen.feature.food.ui

import io.github.alexanderop.eisen.app.elm.mealLook
import io.github.alexanderop.eisen.app.elm.MealLook
import io.github.alexanderop.eisen.app.elm.proteinStatus
import io.github.alexanderop.eisen.feature.food.mealItemOf
import io.github.alexanderop.eisen.feature.food.MEAL_ICON
import androidx.compose.foundation.layout.widthIn
import io.github.alexanderop.eisen.core.ui.ChipLabelMax
import io.github.alexanderop.eisen.core.ui.scrollFade
import io.github.alexanderop.eisen.core.ui.largeText
import androidx.compose.material3.MaterialTheme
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
import io.github.alexanderop.eisen.feature.food.clockText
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
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import io.github.alexanderop.eisen.app.elm.canSaveMeal
import io.github.alexanderop.eisen.app.elm.copyOffer
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.app.elm.kcalHeadline
import io.github.alexanderop.eisen.app.elm.foodStreakText
import io.github.alexanderop.eisen.app.elm.planMismatch
import io.github.alexanderop.eisen.app.elm.weekPlan
import io.github.alexanderop.eisen.app.elm.openFoodDay
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.Eyebrow
import io.github.alexanderop.eisen.core.ui.Icons
import io.github.alexanderop.eisen.core.ui.SwipeHaptics
import io.github.alexanderop.eisen.core.ui.pathIcon
import io.github.alexanderop.eisen.core.ui.pressShapes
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

/** Tap the date for the calendar. Routine suggestions belong to today only, above the diary. */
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
    val covered = model.food.sheet != null
    // Which groups of the timeline are open: presentation only, by the id of their first entry.
    var open by rememberSaveable { mutableStateOf(emptyList<String>()) }
    // The entries picked for a meal: a long press starts it, a tap adds or takes one out, Back or the cross ends it.
    // Presentation only, like [open]; another day starts with none, and a deleted entry drops out.
    var picked by rememberSaveable(day.day) { mutableStateOf(emptyList<String>()) }
    val chosen = day.entries.filter { it.id in picked }
    val picking = chosen.isNotEmpty()
    val haptics = rememberHaptics()
    fun pick(ids: List<String>, on: Boolean) {
        picked = if (on) (picked + ids).distinct() else picked - ids.toSet()
        haptics.toggle(on)
    }
    BackHandler(enabled = picking && !covered) { picked = emptyList() }
    val strip = if (calendar) weekStrip(model) else null
    var menu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(EisenColors.Background).then(if (covered) Modifier.clearAndSetSemantics { } else Modifier)) {
        CenterAlignedTopAppBar(
            title = {
                TextButton(onClick = { calendar = !calendar }, modifier = Modifier.heightIn(min = 48.dp)
                    .semantics {
                        contentDescription = if (calendar) "Hide week" else "Show week"
                        stateDescription = day.title
                    }) {
                    Text(day.title, color = EisenColors.Foreground, style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
                    Icon(if (calendar) Icons.ChevronUp else Icons.ChevronDown, null)
                }
            },
            navigationIcon = {
                if (calendar) IconButton(onClick = { dispatch(Msg.Food.PreviousWeek) }) { Icon(ChevronLeft, contentDescription = "Previous week") }
            },
            actions = {
                if (strip != null) {
                    IconButton(onClick = { dispatch(Msg.Food.NextWeek) }, enabled = strip.canGoForward) { Icon(Icons.ChevronRight, contentDescription = "Next week") }
                }
                Box {
                    IconButton(onClick = { menu = true }, modifier = Modifier.size(48.dp)) { Icon(More, contentDescription = "More") }
                    // What is rare: one tap further away, and out of the way of the day.
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = EisenColors.Muted) {
                        if (copy != null && suggestions.isNotEmpty()) {
                            MenuItem("${copy.label} · ${kcalText(copy.kcal)} kcal", Copy) { menu = false; dispatch(Msg.Food.CopyDayBefore) }
                        }
                        MenuItem("Copy day as Markdown", Copy) { menu = false; dispatch(Msg.Food.CopyDay) }
                        if (canSaveMeal(model) && !picking) MenuItem("Save as meal", Icons.Plus) { menu = false; dispatch(Msg.Food.NewMeal) }
                        if (model.state.mealPreferences.any { it.hidden }) MenuItem("Restore hidden suggestions", Icons.Plus) {
                            menu = false
                            dispatch(Msg.Food.RestoreSuggestions)
                        }
                        MenuItem("Food data", Info) { menu = false; dispatch(Msg.Food.OpenCredit) }
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = EisenColors.Background),
            // A tab: the bar of the app already keeps it clear of the status bar.
            windowInsets = WindowInsets(0),
        )
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            strip?.let { item(key = "week") { WeekStripRow(it, dispatch) } }
            (checkIn(model) as? CheckIn.Shown)?.let { shown -> item(key = "check-in") { CheckInCard(shown, model.state.settings.unit, dispatch) } }
            val onToday = day.day == today(model)
            if (onToday) planMismatch(model)?.let { mismatch -> item(key = "plan-mismatch") { PlanMismatchCard(mismatch, dispatch) } }
            item(key = "summary") { DaySummary(model, day, firstVisit, if (onToday) foodStreakText(model) else null, dispatch) }
            if (suggestions.isNotEmpty() && !picking) {
                item(key = "usual") { UsualMeals(model, suggestions, dispatch) }
            }
            if (!picking && (meals.isNotEmpty() || again.isNotEmpty())) {
                item(key = "again") {
                    LogAgain(model, meals, again, onMeal = { dispatch(Msg.Food.AddMeal(it.id)) }) {
                        dispatch(Msg.Food.AddAgain(it.food.id, it.amount))
                    }
                }
            }
            if (!firstVisit) item(key = "diary") {
                Text("Food diary", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    color = EisenColors.Foreground, modifier = Modifier.padding(top = 6.dp).semantics { heading() })
            }
            if (day.entries.isEmpty()) {
                item(key = "empty") {
                    Column(Modifier.padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (firstDay) {
                            Column(Modifier.fillMaxWidth().clip(RowShape).background(EisenColors.Card).padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                FoodIconImage(MEAL_ICON, size = 56.dp)
                                Text("Log your first meal", fontWeight = FontWeight.Bold)
                                Text("Tap Add food to search, or scan a barcode. Your usual meals will appear here.",
                                    style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground, textAlign = TextAlign.Center)
                                if (firstVisit) TextButton(onClick = { dispatch(Msg.Food.OpenGoal) }) { Text("Set a goal") }
                            }
                        } else Text("Nothing logged on this day yet.", color = EisenColors.MutedForeground)
                    }
                }
                if (suggestions.isEmpty()) copy?.let { offer -> item(key = "copy") { CopyButton(offer) { dispatch(Msg.Food.CopyDayBefore) } } }
            }
            // The dailies still to come today, each at its time between the groups, before what has no time.
            val planned = if (day.day == today(model)) plannedToday(model) else emptyList()
            var shownPlanned = 0
            fun plannedUntil(minute: Int?) {
                while (shownPlanned < planned.size && (minute == null || planned[shownPlanned].minute < minute)) {
                    val daily = planned[shownPlanned++]
                    item(key = "planned-${daily.id}") {
                        PlannedRow(
                            daily,
                            mealLook(model, daily.items),
                            Modifier.animateItem(),
                            onLog = { dispatch(Msg.Food.LogDaily(daily.id)) },
                            onSkip = { dispatch(Msg.Food.SkipDaily(daily.id)) },
                        )
                    }
                }
            }
            for (group in day.groups) {
                plannedUntil(group.minute)
                val key = group.entries.first().id
                val single = group.entries.singleOrNull()
                if (single != null && group.minute != null) {
                    item(key = "one-${single.id}") {
                        SwipeToDelete(single.name, onDelete = { dispatch(Msg.Food.DeleteEntry(single.id)) }, modifier = Modifier.animateItem()) {
                            EntryRow(single, entryIcon(model, single), time = clockText(group.minute), picking, single.id in picked, onPick = { pick(listOf(single.id), it) }, onOpen = { dispatch(Msg.Food.OpenEntry(single.id)) })
                        }
                    }
                } else {
                    val shown = key in open
                    item(key = "group-$key") {
                        GroupRow(
                            group,
                            if (group.minute == null) MealLook(counted(group.entries.size, "food"), null, MEAL_ICON)
                            else mealLook(model, group.entries.map(::mealItemOf)),
                            shown,
                            Modifier.animateItem(),
                            // A long press picks the whole group and opens it, so single foods can be taken out again.
                            onPickAll = { pick(group.entries.map { it.id }, true); if (!shown) open = open + key },
                        ) { open = if (shown) open - key else open + key }
                    }
                    if (shown) {
                        items(group.entries, key = { it.id }) { entry ->
                            SwipeToDelete(entry.name, onDelete = { dispatch(Msg.Food.DeleteEntry(entry.id)) }, modifier = Modifier.animateItem().padding(start = 16.dp)) {
                                EntryRow(entry, entryIcon(model, entry), time = null, picking, entry.id in picked, onPick = { pick(listOf(entry.id), it) }, onOpen = { dispatch(Msg.Food.OpenEntry(entry.id)) })
                            }
                        }
                        if (model.state.meals.size < MAX_MEALS && !picking) {
                            item(key = "group-meal-$key") {
                                TextButton(onClick = { dispatch(Msg.Food.NewMealOf(group.entries.map { it.id })) }, modifier = Modifier.padding(start = 16.dp).heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 4.dp)) {
                                    Text("Save these as a meal", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        if (model.state.dailies.size < MAX_DAILIES && !picking) {
                            item(key = "group-daily-$key") {
                                TextButton(onClick = { dispatch(Msg.Food.NewDaily(group.entries.map { it.id })) }, modifier = Modifier.padding(start = 16.dp).heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 4.dp)) {
                                    Text("Log these every day", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
            plannedUntil(null)
            if (firstVisit) item(key = "manage") {
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    TextButton(onClick = { dispatch(Msg.Food.OpenMeals) }) { Text("Meals") }
                    TextButton(onClick = { dispatch(Msg.Food.OpenDailies) }) { Text("Daily foods") }
                }
            } else item(key = "diary-tools") {
                val dailies = model.state.dailies
                DiaryTools(
                    listOf(
                        DiaryTool("Meals", if (meals.isEmpty()) "None yet" else "${meals.size} saved") { dispatch(Msg.Food.OpenMeals) },
                        DiaryTool("Daily foods", if (dailies.isEmpty()) "None yet" else "${dailies.count { it.on }} on") { dispatch(Msg.Food.OpenDailies) },
                        DiaryTool("Goals", model.state.foodGoal.kcal?.let { "${kcalText(it)} kcal" } ?: "Not set") { dispatch(Msg.Food.OpenGoal) },
                    ),
                )
            }
            // Under the day's timeline too: the week against the plan, beside the weight it moves.
            if (onToday && !firstVisit) weekPlan(model)?.let { week -> item(key = "week-plan") { WeekPlanCard(week, dispatch) } }
            // Under the day's timeline, which keeps the first screen: the weight is one tap a morning, food many.
            item(key = "weight") {
                val weight = weightCard(model)
                if (firstVisit && weight == null) {
                    TextButton(onClick = { dispatch(Msg.Weight.Open()) }, modifier = Modifier.fillMaxWidth()) { Text("Log weight") }
                } else WeightCardRow(weight) { dispatch(Msg.Weight.Open()) }
            }
        }
        if (model.food.plate.isNotEmpty()) PlateWaiting(plateTotals(model.food.plate), model.food.plate.size) { dispatch(Msg.Food.OpenAdd) }
        if (picking) {
            PickBar(chosen, canSave = model.state.meals.size < MAX_MEALS, onClear = { picked = emptyList() }) {
                dispatch(Msg.Food.NewMealOf(chosen.map { it.id }))
                picked = emptyList()
            }
        } else {
            BottomActions(dispatch)
        }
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

/** The two daily numbers first. The remaining macros are one tap away. */
@Composable
private fun DaySummary(model: Model, day: FoodDay, firstVisit: Boolean, streak: String?, dispatch: (Msg) -> Unit) {
    var detailed by rememberSaveable { mutableStateOf(false) }
    val goal = day.goal
    val totals = day.totals
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(kcalHeadline(day), fontSize = 27.sp, fontWeight = FontWeight.ExtraBold, color = EisenColors.Foreground,
                modifier = Modifier.weight(1f).semantics { heading() })
            TextButton(onClick = { detailed = !detailed }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (detailed) "Less" else "Macros")
                Icon(if (detailed) Icons.ChevronUp else Icons.ChevronDown, null, modifier = Modifier.size(18.dp))
            }
        }
        if (goal.kcal != null || detailed) Bar("Calories", totals.kcal.toDouble(), goal.kcal?.toDouble(), kcalLine(totals.kcal, goal.kcal))
        WorkoutBonus(model, day, dispatch)
        if (goal.protein != null || totals.protein > 0 || detailed) {
            Bar("Protein", totals.protein, goal.protein?.toDouble(), macroText(totals.protein, goal.protein),
                goal.protein?.let { proteinStatus(totals.protein, it) } ?: "Protein")
        }
        if (detailed) {
            Bar("Carbs", totals.carbs, goal.carbs?.toDouble(), macroText(totals.carbs, goal.carbs))
            Bar("Fat", totals.fat, goal.fat?.toDouble(), macroText(totals.fat, goal.fat))
        }
        streak?.let { StreakLine(it) }
        if (!firstVisit && (goal == FoodGoal() || detailed)) {
            TextButton(onClick = { dispatch(Msg.Food.OpenGoal) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (goal == FoodGoal()) "Set a goal" else "Change goal")
            }
        }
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

/**
 * A tap on the meal reveals the original foods and portions.
 * The group without a time holds what was filled in later for this day.
 */
@Composable
private fun GroupRow(group: TimeGroup, look: MealLook, open: Boolean, modifier: Modifier, onPickAll: () -> Unit, onToggle: () -> Unit) {
    val time = group.minute?.let(::clockText) ?: "No time"
    val count = counted(group.entries.size, "food")
    val stacked = largeText()
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RowShape)
            .background(EisenColors.Card)
            .combinedClickable(role = Role.Button, onClickLabel = if (open) "Hide its foods" else "Show its foods", onLongClickLabel = "Pick its foods for a meal", onLongClick = onPickAll) { onToggle() }
            .semantics(mergeDescendants = true) {
                contentDescription = "$time, $count, ${kcalText(group.totals.kcal)} kcal"
                stateDescription = if (open) "Open" else "Closed"
            }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MealPicture(look)
        Column(Modifier.weight(1f)) {
            Text(look.title, fontWeight = FontWeight.SemiBold, color = EisenColors.Foreground, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("$time · ${gramsText(group.totals.protein)} protein", color = EisenColors.MutedForeground, fontSize = 13.sp)
            if (stacked) {
                DiaryCalories(group.totals.kcal)
                Text(count, color = EisenColors.MutedForeground, fontSize = 13.sp)
            }
        }
        if (!stacked) Column(horizontalAlignment = Alignment.End) {
            DiaryCalories(group.totals.kcal)
            Text(count, color = EisenColors.MutedForeground, fontSize = 13.sp)
        }
        Icon(if (open) Icons.ChevronUp else Icons.ChevronDown, contentDescription = null, tint = EisenColors.MutedForeground)
    }
}

/**
 * An entry: its picture, its name, its time when it stands alone in the timeline, its amount and its calories. A tap
 * changes it. The picture is decoration: the row reads the name.
 */
@Composable
private fun EntryRow(entry: FoodEntry, icon: FoodIcon, time: String?, picking: Boolean, picked: Boolean, onPick: (Boolean) -> Unit, onOpen: () -> Unit) {
    val amount = entry.amount?.let { amountText(it, entry.unit) }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RowShape)
            .background(if (picked) EisenColors.Primary.copy(alpha = 0.14f) else EisenColors.Card)
            .then(if (picked) Modifier.border(1.5.dp, EisenColors.Primary, RowShape) else Modifier)
            // While foods are picked for a meal a tap picks; else it changes the entry, and a long press starts picking.
            .combinedClickable(
                role = if (picking) Role.Checkbox else Role.Button,
                onClickLabel = if (picking) null else "Change",
                onLongClickLabel = if (picking) null else "Pick for a meal",
                onLongClick = if (picking) null else ({ onPick(true) }),
            ) { if (picking) onPick(!picked) else onOpen() }
            .semantics(mergeDescendants = true) {
                contentDescription = listOfNotNull(entry.name, amount, "${kcalText(entry.kcal)} kcal").joinToString(", ")
                if (picking) selected = picked
            }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (picking) PickMark(picked)
        RowIcon(icon)
        Column(Modifier.weight(1f)) {
            Text(entry.name, fontWeight = FontWeight.SemiBold, color = EisenColors.Foreground)
            val line = listOfNotNull(time, "Daily".takeIf { entry.daily != null }, amount).joinToString(" · ")
            val detail = if (time == null) line else listOf(line, "${gramsText(entry.protein)} protein").joinToString(" · ")
            if (detail.isNotEmpty()) Text(detail, color = EisenColors.MutedForeground, fontSize = 13.sp)
            if (largeText()) DiaryCalories(entry.kcal)
        }
        if (!largeText()) DiaryCalories(entry.kcal)
        // Says the row opens, as the arrow of a group says it unfolds.
        if (!picking) Icon(Icons.ChevronRight, contentDescription = null, tint = EisenColors.MutedForeground, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun DiaryCalories(kcal: Int) {
    Text("${kcalText(kcal)} kcal", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = EisenColors.Foreground)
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
        IconButton(onClick = onClear, modifier = Modifier.size(48.dp)) { Icon(Icons.Close, contentDescription = "Stop picking") }
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
            Text("${chosen.size} picked", fontWeight = FontWeight.Bold, color = EisenColors.Foreground)
            Text("${kcalText(totals.kcal)} kcal · ${gramsText(totals.protein)} protein", color = EisenColors.MutedForeground, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Button(onClick = onSave, enabled = canSave, modifier = Modifier.height(52.dp), shapes = pressShapes(14.dp), contentPadding = PaddingValues(horizontal = 16.dp)) {
            ButtonLabel("Save as meal")
        }
    }
}

/**
 * A daily still to come today: its time, its picture, its name and what it adds, dimmed, since it does not count yet.
 * The tick logs it now; "Skip" leaves it out today, with Undo. One that logs itself does so at its time.
 */
@Composable
private fun PlannedRow(daily: Daily, look: MealLook, modifier: Modifier, onLog: () -> Unit, onSkip: () -> Unit) {
    val totals = dailyTotals(daily)
    val when_ = if (daily.auto) "Planned ${clockText(daily.minute)}" else "To tick · ${clockText(daily.minute)}"
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RowShape)
            .border(1.dp, EisenColors.Border, RowShape)
            .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.alpha(0.5f)) { MealPicture(look) }
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = "${daily.name}, $when_, ${kcalText(totals.kcal)} kcal, not counted yet" }) {
            Text(daily.name, fontWeight = FontWeight.SemiBold, color = EisenColors.MutedForeground)
            Text("$when_ · ${kcalText(totals.kcal)} kcal", color = EisenColors.MutedForeground, fontSize = 14.sp)
        }
        TextButton(onClick = onSkip, modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Skip ${daily.name} today" }) {
            Text("Skip", fontWeight = FontWeight.SemiBold, color = EisenColors.MutedForeground)
        }
        IconButton(onClick = onLog, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Check, contentDescription = "Log ${daily.name} now", tint = EisenColors.Primary)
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
private val ChipIconSize = 24.dp

/**
 * The meals and the foods logged most often lately in one row that scrolls sideways: one tap logs one again, with Undo.
 * A meal has the colour of the app around it and says its calories; a food has its picture.
 */
@Composable
private fun LogAgain(model: Model, meals: List<Meal>, items: List<AgainItem>, onMeal: (Meal) -> Unit, onAdd: (AgainItem) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Eyebrow("Log again · one tap")
        val scroll = rememberScrollState()
        Row(Modifier.fillMaxWidth().scrollFade(scroll).horizontalScroll(scroll), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (meal in meals) {
                val kcal = kcalText(mealTotals(meal).kcal)
                SuggestionChip(
                    onClick = { onMeal(meal) },
                    label = { ChipLabel("${meal.name} · $kcal kcal") },
                    icon = { MealPicture(mealLook(model, meal.items, meal), ChipIconSize) },
                    modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Add meal ${meal.name}, $kcal kcal" },
                    colors = SuggestionChipDefaults.suggestionChipColors(containerColor = EisenColors.Primary.copy(alpha = 0.08f), labelColor = EisenColors.Foreground),
                    border = BorderStroke(1.dp, EisenColors.Primary.copy(alpha = 0.45f)),
                )
            }
            for (item in items) {
                val text = "${item.food.name} ${amountText(item.amount, item.food.unit)}"
                SuggestionChip(
                    onClick = { onAdd(item) },
                    label = { ChipLabel(text) },
                    icon = { FoodIconImage(iconOf(item.food), size = ChipIconSize) },
                    modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Add $text again" },
                    colors = SuggestionChipDefaults.suggestionChipColors(containerColor = EisenColors.Muted, labelColor = EisenColors.Foreground),
                    border = BorderStroke(1.dp, EisenColors.Border),
                )
            }
        }
    }
}

/** A chip's text with a plus after it: the chip logs, it is not a tag. */
@Composable
private fun ChipLabel(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(text, Modifier.widthIn(max = ChipLabelMax), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Icon(Icons.Plus, contentDescription = null, tint = EisenColors.Primary, modifier = Modifier.size(16.dp))
    }
}

/** A way into what the diary keeps: its name, how much of it there is, and where a tap goes. */
private class DiaryTool(val label: String, val detail: String, val onClick: () -> Unit)

/**
 * Meals, daily foods and goals as tiles side by side, each a card with an arrow, so it reads as something to tap and not
 * as a caption. A large font stacks them as rows.
 */
@Composable
private fun DiaryTools(tools: List<DiaryTool>) {
    if (largeText()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { for (tool in tools) DiaryTile(tool, Modifier.fillMaxWidth()) }
    } else {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (tool in tools) DiaryTile(tool, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
private fun DiaryTile(tool: DiaryTool, modifier: Modifier) {
    Row(
        modifier
            .heightIn(min = 56.dp)
            .clip(RowShape)
            .background(EisenColors.Card)
            .border(1.dp, EisenColors.Border, RowShape)
            .clickable(role = Role.Button, onClick = tool.onClick)
            .semantics(mergeDescendants = true) { contentDescription = "${tool.label} · ${tool.detail}" }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(tool.label, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = EisenColors.Foreground, maxLines = 2, overflow = TextOverflow.Ellipsis)
            // The arrow goes with the count, so a narrow tile keeps the whole name.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tool.detail, color = EisenColors.MutedForeground, fontSize = 13.sp, modifier = Modifier.weight(1f, fill = false))
                Icon(Icons.ChevronRight, contentDescription = null, tint = EisenColors.Primary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/** A line of the bar's menu: its picture and what it does. */
@Composable
private fun MenuItem(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text, fontWeight = FontWeight.SemiBold, color = EisenColors.Foreground) },
        leadingIcon = { Icon(icon, contentDescription = null, tint = EisenColors.MutedForeground, modifier = Modifier.size(20.dp)) },
        onClick = onClick,
    )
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
private fun BottomActions(dispatch: (Msg) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(EisenColors.Card).padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val tonal = ButtonDefaults.filledTonalButtonColors(containerColor = EisenColors.Muted, contentColor = EisenColors.Foreground)
        FilledTonalButton(onClick = { dispatch(Msg.Food.Scan) }, modifier = Modifier.width(60.dp).height(52.dp), shapes = pressShapes(14.dp), colors = tonal, contentPadding = PaddingValues(0.dp)) {
            Icon(ScanIcon, contentDescription = "Scan", modifier = Modifier.size(22.dp))
        }
        Button(onClick = { dispatch(Msg.Food.OpenAdd) }, modifier = Modifier.weight(1f).height(52.dp), shapes = pressShapes(14.dp), contentPadding = PaddingValues(horizontal = 8.dp)) {
            ButtonLabel("+ Add food")
        }
        FilledTonalButton(
            onClick = { dispatch(Msg.Food.OpenQuick) },
            modifier = Modifier.width(98.dp).height(52.dp),
            shapes = pressShapes(14.dp),
            colors = tonal,
            contentPadding = PaddingValues(horizontal = 8.dp),
        ) {
            if (largeText()) Text("+ kcal", Modifier.semantics { contentDescription = "Quick kcal" }, maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 16.sp))
            else ButtonLabel("Quick kcal")
        }
    }
}

/** A button's text on one line: a large font makes it smaller instead of breaking it. */
@Composable
internal fun ButtonLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 16.sp))
}

/**
 * Swiping an entry to the left deletes it, with Undo in the snackbar. It takes 40% of the width or a fling, so a
 * sloppy scroll deletes nothing. TalkBack gets the same as an action.
 */
@Composable
private fun SwipeToDelete(name: String, onDelete: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    // Not saved: an entry brought back by Undo comes back as a row, not as a swiped-away one.
    val state = remember { SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, positionalThreshold = { it * 0.4f }) }
    SwipeHaptics(state)
    SwipeToDismissBox(
        state = state,
        backgroundContent = {
            if (state.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                Row(
                    Modifier.fillMaxSize().clip(RowShape).background(EisenColors.Destructive).padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Trash, contentDescription = null, tint = OnDestructive)
                    Text("Delete", color = OnDestructive, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        },
        modifier = modifier.semantics { customActions = listOf(CustomAccessibilityAction("Delete $name") { onDelete(); true }) },
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        onDismiss = { onDelete() },
    ) {
        content()
    }
}
