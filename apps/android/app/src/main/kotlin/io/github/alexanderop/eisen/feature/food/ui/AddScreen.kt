package io.github.alexanderop.eisen.feature.food.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.FilledTonalButton
import io.github.alexanderop.eisen.app.elm.mealLook
import io.github.alexanderop.eisen.app.elm.MealLook
import io.github.alexanderop.eisen.app.elm.openFoodDay
import io.github.alexanderop.eisen.app.elm.afterMeal
import io.github.alexanderop.eisen.feature.food.mealItemOf
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.foundation.shape.RoundedCornerShape
import io.github.alexanderop.eisen.feature.food.gramsText
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.AddScreen
import io.github.alexanderop.eisen.feature.food.MIN_ONLINE_QUERY
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.feature.food.Online
import io.github.alexanderop.eisen.app.elm.addSuggestions
import io.github.alexanderop.eisen.app.elm.foodResults
import io.github.alexanderop.eisen.app.elm.onlineResults
import io.github.alexanderop.eisen.app.elm.plateIcon
import io.github.alexanderop.eisen.app.elm.plateItemOfFood
import io.github.alexanderop.eisen.feature.food.FoodIcon
import io.github.alexanderop.eisen.feature.food.MEAL_ICON
import io.github.alexanderop.eisen.feature.food.iconOfHit
import io.github.alexanderop.eisen.feature.food.iconOf
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.ui.ActionIcon
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.Eyebrow
import io.github.alexanderop.eisen.core.ui.pathIcon
import io.github.alexanderop.eisen.core.ui.Icons
import io.github.alexanderop.eisen.core.ui.largeText
import io.github.alexanderop.eisen.core.ui.TimeTrigger
import io.github.alexanderop.eisen.core.ui.TimeDialog
import androidx.compose.ui.platform.LocalFocusManager
import io.github.alexanderop.eisen.feature.food.localDay
import io.github.alexanderop.eisen.feature.food.minuteOfDay
import io.github.alexanderop.eisen.feature.food.AgainItem
import io.github.alexanderop.eisen.feature.food.DishAi
import io.github.alexanderop.eisen.feature.food.MAX_FOOD_QUERY
import io.github.alexanderop.eisen.feature.food.PlateItem
import io.github.alexanderop.eisen.feature.food.amountText
import io.github.alexanderop.eisen.feature.food.entryOf
import io.github.alexanderop.eisen.feature.food.kcalText
import io.github.alexanderop.eisen.feature.food.mealTotals
import io.github.alexanderop.eisen.feature.food.plateTotals
import io.github.alexanderop.eisen.app.elm.UsualAction
import io.github.alexanderop.eisen.app.elm.suggestedMeals

/**
 * The add screen over the Food tab: it stays open while foods are collected on the plate. The search and Scan at the top,
 * the foods usual at this time, the meals, and the plate pinned at the bottom with one button that logs it all. `+` puts
 * a food on the plate at its usual amount; a tap on the row opens its amount first. [snackbars] shows the app's
 * snackbars above the plate.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddFoodScreen(model: Model, dispatch: (Msg) -> Unit, snackbars: @Composable () -> Unit) {
    val add = model.food.add ?: return
    var pickingTime by rememberSaveable(model.food.day) { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val now = minuteOfDay(model.now, model.zone)
    val minute = add.minute ?: now.takeIf { model.food.day == localDay(model.now, model.zone) }
    // A modal time picker must cover the search as well as the plate, including for TalkBack.
    val covered = model.food.sheet != null || pickingTime
    // Not under the Scaffold of the tabs: the surface gives the texts their colour.
    Surface(color = EisenColors.Background, contentColor = EisenColors.Foreground) {
    BoxWithConstraints {
    val compact = maxHeight < 420.dp || largeText()
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.navigationBars).then(if (covered) Modifier.clearAndSetSemantics { } else Modifier)) {
        CenterAlignedTopAppBar(
            title = { Text(stringResource(R.string.shared_add_food), fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() }) },
            navigationIcon = {
                ActionIcon(Icons.Back, stringResource(R.string.shared_back), onClick = { dispatch(Msg.Food.CloseAdd) })
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = EisenColors.Background),
        )
        SearchRow(add.query, dispatch)
        val showDish = model.food.dishAi != DishAi.MISSING
        if (!compact) CaptureActions(showDish, dispatch, Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                // Keep the plate reachable with large type or a landscape keyboard.
                if (compact) item(key = "capture") { CaptureActions(showDish, dispatch) }
                item(key = "instructions") {
                    Text(stringResource(R.string.ui_choose_foods_then_tap_log_tap_a_portion_to_edit), color = EisenColors.MutedForeground,
                        fontSize = 14.sp, modifier = Modifier.padding(vertical = 4.dp))
                }
                if (add.query.isBlank()) suggestions(model, dispatch) else results(model, add, dispatch)
            }
            Box(Modifier.align(Alignment.BottomCenter)) { snackbars() }
        }
        if (model.food.plate.isNotEmpty()) PlateBar(model, model.food.plate, compact, minute, {
            focus.clearFocus()
            pickingTime = true
        }, dispatch)
        else if (!compact) Text(stringResource(R.string.ui_no_foods_selected), Modifier.align(Alignment.CenterHorizontally).padding(vertical = 16.dp),
            color = EisenColors.MutedForeground, fontSize = 14.sp)
    }
    }
    }
    FoodSheets(model, dispatch)
    if (pickingTime) TimeDialog(minute ?: now, dismiss = { pickingTime = false }) {
        pickingTime = false
        dispatch(Msg.Food.SetTime(it))
    }
}

@Composable
private fun CaptureActions(showDish: Boolean, dispatch: (Msg) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp), maxItemsInEachRow = if (largeText()) 1 else 3) {
        @Composable
        fun Capture(icon: ImageVector, label: String, action: Msg.Food) {
            FilledTonalButton(
                onClick = { dispatch(action) }, modifier = Modifier.weight(1f).heightIn(min = 60.dp),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                if (largeText()) {
                    Icon(icon, null, Modifier.padding(end = 8.dp).size(21.dp))
                    Text(label, style = MaterialTheme.typography.labelMedium)
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(icon, null, Modifier.size(21.dp))
                        Text(label, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
        if (showDish) Capture(DishIcon, "Dish photo", Msg.Food.ReadDish)
        Capture(LabelIcon, "Nutrition label", Msg.Food.ReadLabel())
        Capture(ScanIcon, "Scan barcode", Msg.Food.Scan)
    }
}

/** The search field. */
@Composable
private fun SearchRow(query: String, dispatch: (Msg) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = query,
            onValueChange = { dispatch(Msg.Food.Search(it.take(MAX_FOOD_QUERY))) },
            label = { Text(stringResource(R.string.shared_search_foods)) },
            shape = RoundedCornerShape(15.dp),
            singleLine = true,
            leadingIcon = { Icon(Icons.Search, contentDescription = null) },
            trailingIcon = if (query.isEmpty()) null else ({
                ActionIcon(Icons.Close, stringResource(R.string.shared_clear_search), onClick = { dispatch(Msg.Food.Search("")) })
            }),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { dispatch(Msg.Food.SubmitSearch) }),
            modifier = Modifier.weight(1f),
        )
    }
}

private val LabelIcon = pathIcon("Label", "M7 3h10a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z", "M9 8h6", "M9 12h6", "M9 16h4")
private val DishIcon = pathIcon("Dish", "M4 8h3l2-3h6l2 3h3v11H4z", "M12 16.5a3.5 3.5 0 1 0 0-7a3.5 3.5 0 1 0 0 7")

/** With nothing typed: the foods usual at this time, the other recent ones (or common ones for a new phone), the meals, and the other ways in. */
private fun androidx.compose.foundation.lazy.LazyListScope.suggestions(model: Model, dispatch: (Msg) -> Unit) {
    val suggested = addSuggestions(model)
    fun section(title: String, items: List<AgainItem>) {
        if (items.isEmpty()) return
        item(key = "head-$title") { Eyebrow(title, Modifier.padding(top = 12.dp, bottom = 4.dp)) }
        items(items, key = { "$title-${it.food.id}" }) { item ->
            val adds = entryOf(item.food, item.amount, "", 0, "")
            FoodRow(
                name = item.food.name,
                icon = iconOf(item.food),
                detail = "${amountText(item.amount, item.food.unit)} · ${kcalText(adds.kcal)} kcal",
                onPlate = plateItemOfFood(model, item.food.id),
                onOpen = { dispatch(Msg.Food.Pick(item.food.id)) },
                onPlus = { dispatch(Msg.Food.PlateAdd(item.food.id)) },
                dispatch = dispatch,
            )
        }
    }
    val plateIds = model.food.plate.mapNotNull { it.entry.foodId }.toSet()
    val routine = suggestedMeals(model).firstOrNull { choice ->
        val ids = choice.preference.ids
        ids.size > 1 && (plateIds.isEmpty() || ids.any { it in plateIds }) && ids.any { it !in plateIds }
    }
    if (routine != null) {
        val missing = routine.meal.items.filter { it.foodId !in plateIds }
        item(key = "usual-meal") {
            Eyebrow(if (plateIds.isEmpty()) "Usually around now" else "Usually together", Modifier.padding(vertical = 6.dp))
            val seen = if (plateIds.isEmpty()) Modifier.noteSeen(routine.preference.ids, model.food.day, dispatch) else Modifier
            Box(seen) { SecondaryButton(stringResource(R.string.ui_add_missing_foods, missing.joinToString(" + ") { it.name.substringBefore(',') })) {
                dispatch(Msg.Food.Usual(routine.preference.ids, UsualAction.PLATE))
            } }
        }
    }
    section("Usual at this time", suggested.usual)
    val meals = model.state.meals
    if (meals.isNotEmpty()) {
        item(key = "head-meals") { Eyebrow(stringResource(R.string.ui_meals), Modifier.padding(top = 12.dp, bottom = 4.dp)) }
        items(meals, key = { "meal-${it.id}" }) { meal ->
            FoodRow(
                name = meal.name,
                icon = MEAL_ICON,
                meal = mealLook(model, meal.items, meal),
                detail = "${counted(meal.items.size, "food")} · ${kcalText(mealTotals(meal).kcal)} kcal",
                onPlate = null,
                onOpen = { dispatch(Msg.Food.PlateMeal(meal.id)) },
                onPlus = { dispatch(Msg.Food.PlateMeal(meal.id)) },
                dispatch = dispatch,
            )
        }
    }
    section("Recent", suggested.recent)
    section("Common foods", suggested.common)
    item(key = "ways") {
        Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton(stringResource(R.string.ui_type_a_barcode)) { dispatch(Msg.Food.TypeBarcode) }
            SecondaryButton(stringResource(R.string.ui_new_food)) { dispatch(Msg.Food.NewOwn()) }
            SecondaryButton(stringResource(R.string.ui_quick_kcal)) { dispatch(Msg.Food.OpenQuick) }
        }
    }
}

/** With something typed: what the phone knows, then what Open Food Facts found for a submitted search. */
private fun androidx.compose.foundation.lazy.LazyListScope.results(model: Model, add: AddScreen, dispatch: (Msg) -> Unit) {
    val query = add.query
    val local = foodResults(model)
    val online = onlineResults(model)
    if (local.isEmpty()) item(key = "none") { Text("Nothing on this phone matches “${query.trim()}”.", color = EisenColors.MutedForeground, modifier = Modifier.padding(vertical = 8.dp)) }
    items(local, key = { "local-${it.id}" }) { food ->
        val brand = food.brand.takeIf { it.isNotBlank() }?.let { "$it · " }.orEmpty()
        FoodRow(
            name = food.name,
            icon = iconOf(food),
            detail = "$brand${per100Text(food)} per 100 ${food.unit.label}",
            onPlate = plateItemOfFood(model, food.id),
            onOpen = { dispatch(Msg.Food.Pick(food.id)) },
            onPlus = { dispatch(Msg.Food.PlateAdd(food.id)) },
            dispatch = dispatch,
        )
    }
    item(key = "online") { Eyebrow(stringResource(R.string.ui_open_food_facts), Modifier.padding(top = 12.dp, bottom = 4.dp)) }
    when (val state = add.online) {
        is Online.Searching -> item(key = "searching") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(Modifier.size(24.dp), color = EisenColors.Primary, strokeWidth = 3.dp)
                Text("Searching for “${state.query}”…")
            }
        }
        is Online.Failed -> item(key = "failed") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(failureText(state.why), color = EisenColors.Warn)
                SecondaryButton(stringResource(R.string.ui_search_again)) { dispatch(Msg.Food.SubmitSearch) }
            }
        }
        is Online.Results -> {
            if (online.isEmpty()) item(key = "nothing") { Text("Nothing more found for “${state.query}”.", color = EisenColors.MutedForeground) }
            items(online, key = { "hit-${it.id}" }) { hit ->
                val brand = hit.brand.takeIf { it.isNotBlank() }?.let { "$it · " }.orEmpty()
                val food = hit.food
                FoodRow(
                    name = hit.name,
                    icon = iconOfHit(hit),
                    detail = "$brand${if (food != null) "${per100Text(food)} per 100 ${food.unit.label}" else "tap to look up its calories"}",
                    onPlate = plateItemOfFood(model, hit.id),
                    onOpen = { dispatch(Msg.Food.Pick(hit.id)) },
                    onPlus = { dispatch(Msg.Food.PlateAdd(hit.id)) },
                    dispatch = dispatch,
                )
            }
            if (state.query != query.trim() && query.trim().length >= MIN_ONLINE_QUERY) item(key = "again") { SecondaryButton(stringResource(R.string.ui_search_open_food_facts)) { dispatch(Msg.Food.SubmitSearch) } }
        }
        Online.Idle -> if (query.trim().length >= MIN_ONLINE_QUERY) item(key = "ask") { SecondaryButton(stringResource(R.string.ui_search_open_food_facts)) { dispatch(Msg.Food.SubmitSearch) } }
    }
    item(key = "new") { Box(Modifier.padding(top = 10.dp)) { SecondaryButton("New food “${query.trim()}”") { dispatch(Msg.Food.NewOwn(query)) } } }
}

/**
 * A food (or a meal) of the add screen: its picture, a tap on the row opens its amount, `+` puts it on the plate. A food
 * on the plate shows a check instead, which takes it off again. The picture is decoration: the row reads the name.
 */
@Composable
private fun FoodRow(name: String, icon: FoodIcon, meal: MealLook? = null, detail: String, onPlate: PlateItem?, onOpen: () -> Unit, onPlus: () -> Unit, dispatch: (Msg) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (meal == null) RowIcon(icon) else MealPicture(meal)
        Column(
            Modifier
                .weight(1f)
                .heightIn(min = 56.dp)
                .clickable(role = Role.Button, onClickLabel = when {
                    onPlate != null -> "Edit portion"
                    meal == null -> "Choose the amount"
                    else -> "Put on the plate"
                }) {
                    if (onPlate != null) dispatch(Msg.Food.OpenPlateItem(onPlate.entry.id)) else onOpen()
                }
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(name, fontWeight = FontWeight.SemiBold)
            val entry = onPlate?.entry
            if (entry == null) Text(detail, color = EisenColors.MutedForeground, fontSize = 13.sp)
            else Text(listOfNotNull(entry.amount?.let { amountText(it, entry.unit) }, "${kcalText(entry.kcal)} kcal", stringResource(R.string.shared_edit)).joinToString(" · "),
                color = EisenColors.Primary, fontSize = 13.sp)
        }
        if (onPlate != null) {
            ActionIcon(
                Icons.Check,
                "Take $name off the plate",
                onClick = { dispatch(Msg.Food.RemovePlateItem(onPlate.entry.id)) },
                button = Modifier.size(48.dp).semantics { stateDescription = "On the plate" },
                tint = EisenColors.Primary,
                container = EisenColors.Primary.copy(alpha = 0.12f),
            )
        } else {
            ActionIcon(
                Icons.Plus,
                "Put $name on the plate",
                onClick = onPlus,
                button = Modifier.size(48.dp),
                tint = EisenColors.Foreground,
                container = EisenColors.Muted,
            )
        }
    }
}

/** Selection stays pending until the single Log action. The editor never adds a second portion. */
@Composable
private fun PlateBar(model: Model, plate: List<PlateItem>, compact: Boolean, minute: Int?, onTime: () -> Unit, dispatch: (Msg) -> Unit) {
    var editing by rememberSaveable { mutableStateOf(false) }
    val totals = plateTotals(plate)
    val summary = "${counted(plate.size, "food")} · ${kcalText(totals.kcal)} kcal"
    val day = openFoodDay(model)
    Column(Modifier.fillMaxWidth().background(EisenColors.Card).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { editing = true }
            .semantics { contentDescription = "Plate, $summary" }, verticalAlignment = Alignment.CenterVertically) {
            Text("${plate.size} selected · ${gramsText(totals.protein)} protein", Modifier.weight(1f), fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.ui_edit_portions), color = EisenColors.Primary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        if (!compact && day != null) {
            Text(stringResource(R.string.ui_after_logging), color = EisenColors.MutedForeground, fontSize = 13.sp, lineHeight = 16.sp)
            Text(afterMeal(day, totals), fontSize = 14.sp, lineHeight = 17.sp)
        }
        TimeTrigger(minute, compact = true, onClick = onTime)
        PrimaryButton("Log $summary") { dispatch(Msg.Food.LogPlate) }
    }
    if (editing && model.food.sheet == null) FoodSheet("Edit portions", { editing = false }) {
        for (item in plate) {
            val entry = item.entry
            val amount = entry.amount?.let { amountText(it, entry.unit) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RowIcon(plateIcon(model, item))
                Column(Modifier.weight(1f).heightIn(min = 52.dp)
                    .clickable(role = Role.Button, onClickLabel = "Change") { dispatch(Msg.Food.OpenPlateItem(entry.id)) }
                    .semantics { contentDescription = listOfNotNull(entry.name, amount, "${kcalText(entry.kcal)} kcal").joinToString(", ") }) {
                    Text(entry.name, fontWeight = FontWeight.SemiBold)
                    Text(listOfNotNull(amount, "${kcalText(entry.kcal)} kcal").joinToString(" · "), color = EisenColors.MutedForeground, fontSize = 13.sp)
                }
                ActionIcon(Icons.Close, "Take ${entry.name} off the plate", onClick = { dispatch(Msg.Food.RemovePlateItem(entry.id)) })
            }
        }
        if (day != null) Text(afterMeal(day, totals), fontWeight = FontWeight.SemiBold)
        PrimaryButton(stringResource(R.string.shared_done)) { editing = false }
        TextButton(onClick = { dispatch(Msg.Food.ClearPlate) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.ui_clear_selection)) }
    }
}
