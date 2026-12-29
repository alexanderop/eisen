package io.github.alexanderop.eisen.feature.food.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.AmountFor
import io.github.alexanderop.eisen.feature.food.Failure
import io.github.alexanderop.eisen.app.elm.FoodSheet
import io.github.alexanderop.eisen.app.elm.Lookup
import io.github.alexanderop.eisen.feature.food.MIN_ONLINE_QUERY
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.paceWarning
import io.github.alexanderop.eisen.app.elm.planMath
import io.github.alexanderop.eisen.app.elm.planBonusText
import io.github.alexanderop.eisen.feature.food.productJson
import io.github.alexanderop.eisen.feature.food.savedFoodJson
import io.github.alexanderop.eisen.feature.food.planAddsUp
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.feature.food.Online
import io.github.alexanderop.eisen.app.elm.againItems
import io.github.alexanderop.eisen.app.elm.IconPicker
import io.github.alexanderop.eisen.app.elm.canPickIcon
import io.github.alexanderop.eisen.feature.food.FoodIcon
import io.github.alexanderop.eisen.feature.food.guessIcon
import io.github.alexanderop.eisen.feature.food.iconOf
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import io.github.alexanderop.eisen.app.elm.foodEntry
import io.github.alexanderop.eisen.app.elm.foodResults
import io.github.alexanderop.eisen.app.elm.onlineResults
import io.github.alexanderop.eisen.app.elm.plateItemOfFood
import io.github.alexanderop.eisen.core.ui.ActionIcon
import io.github.alexanderop.eisen.core.ui.ConfirmButton
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.Eyebrow
import io.github.alexanderop.eisen.core.ui.Icons
import io.github.alexanderop.eisen.core.ui.IntStepper
import io.github.alexanderop.eisen.core.ui.TimeButton
import io.github.alexanderop.eisen.core.ui.Stepper
import io.github.alexanderop.eisen.core.ui.pressShapes
import io.github.alexanderop.eisen.core.ui.rememberFullSheetState
import io.github.alexanderop.eisen.feature.food.Food
import io.github.alexanderop.eisen.feature.food.FoodSource
import io.github.alexanderop.eisen.feature.food.MAX_AMOUNT
import io.github.alexanderop.eisen.feature.food.MAX_FOOD_NAME
import io.github.alexanderop.eisen.feature.food.MAX_FOOD_QUERY
import io.github.alexanderop.eisen.feature.food.MAX_GOAL_KCAL
import io.github.alexanderop.eisen.feature.food.MAX_GOAL_PROTEIN
import io.github.alexanderop.eisen.feature.food.MAX_GOAL_CARBS
import io.github.alexanderop.eisen.feature.food.MAX_GOAL_FAT
import io.github.alexanderop.eisen.feature.food.carbsAndFatFor
import io.github.alexanderop.eisen.feature.food.MAX_KCAL_PER_100
import io.github.alexanderop.eisen.feature.food.MAX_MACRO_PER_100
import io.github.alexanderop.eisen.feature.food.MAX_QUICK_KCAL
import io.github.alexanderop.eisen.feature.food.MAX_QUICK_PROTEIN
import io.github.alexanderop.eisen.feature.food.MIN_AMOUNT
import io.github.alexanderop.eisen.feature.food.MAX_DAILIES
import io.github.alexanderop.eisen.feature.food.SearchHit
import io.github.alexanderop.eisen.feature.food.amountChips
import io.github.alexanderop.eisen.feature.food.amountText
import io.github.alexanderop.eisen.feature.food.barcodeProblem
import io.github.alexanderop.eisen.feature.food.entryOf
import io.github.alexanderop.eisen.feature.food.proteinReported
import io.github.alexanderop.eisen.feature.food.labelFor
import io.github.alexanderop.eisen.feature.food.kcalText
import io.github.alexanderop.eisen.feature.food.numberText
import io.github.alexanderop.eisen.feature.food.entryMinute
import io.github.alexanderop.eisen.feature.food.minuteOfDay
import io.github.alexanderop.eisen.feature.food.localDay
import kotlinx.coroutines.launch
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import io.github.alexanderop.eisen.app.elm.LOGGED_DAY_NOTE
import io.github.alexanderop.eisen.app.elm.goalWeightView
import io.github.alexanderop.eisen.app.elm.noteText
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.ui.ChoiceGroup
import io.github.alexanderop.eisen.feature.food.Estimate
import io.github.alexanderop.eisen.feature.food.GoalDirection
import io.github.alexanderop.eisen.feature.food.PROTEIN_PER_KG
import io.github.alexanderop.eisen.feature.food.WeightGoal
import io.github.alexanderop.eisen.feature.food.bodyFrom
import io.github.alexanderop.eisen.feature.food.bodyIn
import io.github.alexanderop.eisen.feature.food.round1
import io.github.alexanderop.eisen.app.elm.LabelStep
import io.github.alexanderop.eisen.app.elm.NutritionDraft
import io.github.alexanderop.eisen.app.elm.PhotoFailure
import io.github.alexanderop.eisen.app.elm.PhotoSource
import io.github.alexanderop.eisen.feature.food.FoodUnit
import io.github.alexanderop.eisen.feature.food.LabelMark
import io.github.alexanderop.eisen.feature.food.LabelValue

/** The one sheet over the Food screen, as the model says. */
@Composable
internal fun FoodSheets(model: Model, dispatch: (Msg) -> Unit) {
    val close = { dispatch(Msg.Food.CloseSheet) }
    when (val sheet = model.food.sheet) {
        null -> Unit
        is FoodSheet.Amount -> AmountSheet(model, sheet, dispatch, close)
        is FoodSheet.Quick -> QuickSheet(model, sheet.target, model.state.dailies.size < MAX_DAILIES, changing(model, sheet.target), minuteOfDay(model.now, model.zone), model.zone, dispatch, close)
        is FoodSheet.Own -> OwnSheet(sheet, sheet.id?.let { id -> model.state.foods.firstOrNull { it.id == id } }, dispatch, close)
        FoodSheet.Goal -> NutritionGoalSheet(model, dispatch, close)
        is FoodSheet.Barcode -> BarcodeSheet(sheet.note, dispatch, close)
        is FoodSheet.LookingUp -> LookupSheet(sheet.lookup, dispatch, close)
        FoodSheet.Credit -> CreditSheet(close)
        is FoodSheet.Meal -> MealSheets(model, sheet.sheet, dispatch, close)
        is FoodSheet.Photo -> PhotoSheet(sheet.step, dispatch, close)
        is FoodSheet.Dish -> DishSheet(model, sheet.step, dispatch, close)
        is FoodSheet.Daily -> DailySheets(model, sheet.sheet, dispatch, close)
    }
}

/** The entry or the plate item a sheet for [target] changes; null for a new one. */
private fun changing(model: Model, target: AmountFor): io.github.alexanderop.eisen.feature.food.FoodEntry? = when (target) {
    AmountFor.Log, AmountFor.Plate -> null
    is AmountFor.Entry -> foodEntry(model, target.id)
    is AmountFor.OnPlate -> model.food.plate.firstOrNull { it.entry.id == target.id }?.entry
}

/** What the button of a sheet for [target] says it does with [kcal]. */
internal fun confirmText(target: AmountFor, kcal: Int): String = when (target) {
    AmountFor.Log -> "Add ${kcalText(kcal)} kcal"
    AmountFor.Plate -> "Add ${kcalText(kcal)} kcal to the plate"
    is AmountFor.Entry -> "Save changes"
    is AmountFor.OnPlate -> "Update selection"
}

/** A bottom sheet with a title and a close button, like the workout's. [full]: opens all the way, for the ones that type. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FoodSheet(title: String, onDismiss: () -> Unit, actions: @Composable () -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    val state = rememberFullSheetState()
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, containerColor = EisenColors.Card) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(title, Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            actions()
            ActionIcon(
                Icons.Close,
                stringResource(R.string.shared_close),
                onClick = { scope.launch { state.hide() }.invokeOnCompletion { onDismiss() } },
                tint = EisenColors.MutedForeground,
                container = EisenColors.Muted,
            )
        }
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            content()
        }
    }
}

@Composable
internal fun PrimaryButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shapes = pressShapes(14.dp)) {
        Text(text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable
internal fun SecondaryButton(text: String, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        shapes = pressShapes(14.dp),
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = EisenColors.Muted, contentColor = EisenColors.Foreground),
    ) {
        Text(text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

/** A label above its control, so both keep their room at a large font. */
@Composable
internal fun Field(label: String, control: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = EisenColors.MutedForeground)
        control()
    }
}

/** "60 kcal · 11 g protein" of a food per 100. */
internal fun per100Text(food: Food): String = "${numberText(food.kcal)} kcal · ${numberText(food.protein)} g protein"

/**
 * The add sheet: the food's picture (a tap changes it, when [canPickIcon] applies), what the food has per 100, the amount by chips
 * (½, 1, 2 of the serving or the pack) or typed, and a button that says what it adds.
 */
@Composable
private fun AmountSheet(model: Model, sheet: FoodSheet.Amount, dispatch: (Msg) -> Unit, close: () -> Unit) {
    val food = sheet.food
    val adds = entryOf(food, sheet.amount, "", 0, "")
    val icon = iconOf(food)
    val details = model.food.productDetails?.takeIf { it.first == food.barcode }?.second
    val knownProtein = remember(food, details) { proteinReported(food, details) }
    val label = remember(food, details, model.foodLabels) { labelFor(food, model.foodLabels, details) }
    var showLabel by rememberSaveable(food.id) { mutableStateOf(false) }
    FoodSheet(food.name, close) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            PictureButton(icon, enabled = canPickIcon(model, sheet)) { dispatch(Msg.Food.OpenIcons) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (food.brand.isNotBlank()) Text(food.brand, color = EisenColors.MutedForeground)
                Text(if (knownProtein) per100Text(food) else "${numberText(food.kcal)} kcal", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text("per 100 ${food.unit.label}", color = EisenColors.MutedForeground)
            }
        }
        if (food.source == FoodSource.SCANNED || food.source == FoodSource.PLAIN) {
            LabelCheck(label) { showLabel = true }
        }
        if (sheet.target is AmountFor.Entry) {
            foodEntry(model, sheet.target.id)?.let { WhyPicture(model, dispatch, it.foodId, it.name) }
        }
        if (sheet.target == AmountFor.Plate && plateItemOfFood(model, food.id) != null) {
            Text(stringResource(R.string.ui_already_on_your_plate_add_another_portion), color = EisenColors.Warn, fontWeight = FontWeight.SemiBold)
        }
        val chips = amountChips(food)
        if (chips.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (chip in chips) {
                    FilterChip(
                        selected = chip.amount == sheet.amount,
                        onClick = { dispatch(Msg.Food.SetAmount(chip.amount)) },
                        label = { Text(chip.label, fontWeight = FontWeight.SemiBold) },
                        modifier = Modifier.heightIn(min = 48.dp).widthIn(min = 56.dp).semantics { if (chip.label.length <= 2) contentDescription = "${chip.label} = ${amountText(chip.amount, food.unit)}" },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = EisenColors.Muted,
                            labelColor = EisenColors.Foreground,
                            selectedContainerColor = EisenColors.Primary,
                            selectedLabelColor = EisenColors.OnPrimary,
                        ),
                        border = null,
                    )
                }
            }
        }
        Field(if (food.unit.label == "ml") "Or millilitres" else "Or grams") {
            Stepper(
                value = sheet.amount,
                onValueChange = { dispatch(Msg.Food.SetAmount(it)) },
                step = 10.0,
                snap = 1.0,
                min = MIN_AMOUNT,
                max = MAX_AMOUNT,
                label = "amount",
                format = { amountText(it, food.unit) },
            )
        }
        PortionMacros(food, adds, knownProtein)
        val target = sheet.target
        if (target is AmountFor.Entry || target == AmountFor.Log) {
            val now = minuteOfDay(model.now, model.zone)
            val minute = sheet.minute ?: now.takeIf { target == AmountFor.Log && model.food.day == localDay(model.now, model.zone) }
            TimeField(minute, now) { dispatch(Msg.Food.SetTime(it)) }
        }
        PrimaryButton(confirmText(target, adds.kcal)) { dispatch(Msg.Food.ConfirmAmount) }
        if (target is AmountFor.Entry) EntryActions(target, model.state.dailies.size < MAX_DAILIES, dispatch)
        if (food.source == FoodSource.SCANNED) ProductData(food, details, dispatch)
        if (target is AmountFor.OnPlate) SecondaryButton(stringResource(R.string.ui_remove_from_selection)) { dispatch(Msg.Food.RemovePlateItem(target.id)) }
        if (food.source == FoodSource.OWN && (target == AmountFor.Log || target == AmountFor.Plate)) {
            TextButton(onClick = { dispatch(Msg.Food.EditOwn(food.id)) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.ui_edit_food), fontWeight = FontWeight.SemiBold)
            }
        }
    }
    if (showLabel) LabelSheet(food, label, dispatch) { showLabel = false }
    if (sheet.picker == IconPicker.Open) IconPickerSheet(icon, onPick = { dispatch(Msg.Food.PickIcon(it)) }, onClose = { dispatch(Msg.Food.CloseIcons) })
}

@Composable
private fun ProductData(food: Food, details: String?, dispatch: (Msg) -> Unit) {
    LaunchedEffect(food.barcode) { dispatch(Msg.Food.ReadProduct) }
    var open by rememberSaveable(food.id) { mutableStateOf(false) }
    TextButton(onClick = { open = true }) { Text(stringResource(R.string.ui_open_food_facts_data)) }
    if (!open) return
    val product = details ?: remember(food) { productJson(food) }
    val json = product ?: remember(food) { savedFoodJson(food) }
    FoodSheet("Open Food Facts", { open = false }) {
        Text(food.name, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        food.barcode?.let { Text("Barcode $it") }
        Text(
            if (details != null) "Full product data from Open Food Facts."
            else if (product != null) "Product fields received when Eisen imported this food."
            else "The original response wasn’t saved. This JSON shows only the values stored by Eisen.",
            color = EisenColors.MutedForeground,
        )
        SecondaryButton(stringResource(R.string.ui_copy_json)) { dispatch(Msg.Food.CopyText(json)) }
        for (part in json.chunked(8000)) Text(part, fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 19.sp)
    }
}

/**
 * A food's picture on top of its sheet, 64 dp. A tap opens the grid of pictures; TalkBack says "Picture: Milk" and that a
 * tap changes it. [enabled] false: the picture only shows (an entry whose food is gone).
 */
@Composable
private fun PictureButton(icon: FoodIcon, enabled: Boolean, onOpen: () -> Unit) {
    val focus = LocalFocusManager.current
    Box(
        Modifier
            .size(HeaderIconSize + 8.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(EisenColors.Muted)
            .then(if (enabled) Modifier.clickable(role = Role.Button, onClickLabel = "Change the picture") {
                focus.clearFocus()
                onOpen()
            } else Modifier)
            .semantics(mergeDescendants = true) { contentDescription = "Picture: ${icon.label}" },
        contentAlignment = Alignment.Center,
    ) {
        FoodIconImage(icon, size = HeaderIconSize)
    }
}

/**
 * Quick kcal for a meal out: calories, protein if known, a name if wanted. Opens with the keyboard on the calories.
 * [entry]: the quick entry or plate item it changes, null for a new one, which [target] logs or puts on the plate.
 */
@Composable
private fun QuickSheet(model: Model, target: AmountFor, canSchedule: Boolean, entry: io.github.alexanderop.eisen.feature.food.FoodEntry?, now: Int, zone: java.time.ZoneId, dispatch: (Msg) -> Unit, close: () -> Unit) {
    var kcal by rememberSaveable { mutableIntStateOf(entry?.kcal ?: 0) }
    // -1: no time of its own (yet).
    var minute by rememberSaveable { mutableIntStateOf(entry?.let { entryMinute(it, zone) } ?: -1) }
    var protein by rememberSaveable { mutableIntStateOf(entry?.protein?.toInt() ?: 0) }
    var name by rememberSaveable { mutableStateOf(entry?.name?.takeIf { it != io.github.alexanderop.eisen.feature.food.QUICK_NAME }.orEmpty()) }
    FoodSheet(if (entry == null) "Quick kcal" else "Change entry", close) {
        Field("Calories") {
            IntStepper(value = kcal, onValueChange = { kcal = it }, label = "calories", step = 50, snap = 1, min = 0, max = MAX_QUICK_KCAL, format = { "${kcalText(it)} kcal" }, autoFocus = entry == null)
        }
        Field("Protein, if you know it") {
            IntStepper(value = protein, onValueChange = { protein = it }, label = "protein", step = 5, snap = 1, min = 0, max = MAX_QUICK_PROTEIN, format = { "$it g" })
        }
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(MAX_FOOD_NAME) },
            label = { Text(stringResource(R.string.ui_name_optional)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth(),
        )
        val timed = target is AmountFor.Entry || target == AmountFor.Log
        if (timed) TimeField(minute.takeIf { it >= 0 } ?: now.takeIf { target == AmountFor.Log && model.food.day == localDay(model.now, zone) }, now) { minute = it }
        PrimaryButton(confirmText(target, kcal), enabled = kcal > 0) {
            dispatch(Msg.Food.SaveQuick(kcal, protein.takeIf { it > 0 }, name, minute.takeIf { it >= 0 && timed }))
        }
        if (target is AmountFor.Entry) {
            if (entry != null && entry.name != io.github.alexanderop.eisen.feature.food.QUICK_NAME) {
                WhyPicture(model, dispatch, entry.foodId, entry.name)
            }
            EntryActions(target, canSchedule, dispatch)
        }
        if (target is AmountFor.OnPlate) SecondaryButton(stringResource(R.string.ui_remove_from_selection)) { dispatch(Msg.Food.RemovePlateItem(target.id)) }
    }
}

@Composable
private fun EntryActions(target: AmountFor.Entry, canSchedule: Boolean, dispatch: (Msg) -> Unit) {
    if (canSchedule) SecondaryButton(stringResource(R.string.ui_schedule_this_food)) { dispatch(Msg.Food.NewDaily(listOf(target.id))) }
    RemoveFromDiary { dispatch(Msg.Food.DeleteEntry(target.id)) }
}

@Composable
internal fun RemoveFromDiary(onRemove: () -> Unit) {
    TextButton(onClick = onRemove, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Icon(Icons.Trash, null, tint = EisenColors.Destructive)
        Text(stringResource(R.string.ui_remove_from_diary), Modifier.padding(start = 8.dp), color = EisenColors.Destructive)
    }
}

@Composable
internal fun TimeField(minute: Int?, now: Int, onChange: (Int) -> Unit) {
    Field("Time") {
        TimeButton(minute, suggestion = now, onChange = onChange)
    }
}

/**
 * An own food: name, calories and protein per 100 g, carbs and fat if wanted, a serving if there is one. Also where a
 * barcode lands that Open Food Facts does not know, or knows without calories, with the barcode and the name filled in;
 * and where a photo of the label lands, its values filled in, each marked "read" or "check", the name to type. A new
 * food's values can be read from a photo too.
 */
@Composable
private fun OwnSheet(sheet: FoodSheet.Own, editing: Food?, dispatch: (Msg) -> Unit, close: () -> Unit) {
    val read = sheet.read
    var name by rememberSaveable(read) { mutableStateOf(editing?.name ?: sheet.name) }
    var kcal by rememberSaveable(read) { mutableDoubleStateOf(editing?.kcal ?: sheet.draft?.kcal ?: read?.kcal?.value ?: 0.0) }
    var protein by rememberSaveable(read) { mutableDoubleStateOf(editing?.protein ?: sheet.draft?.protein ?: read?.protein?.value ?: 0.0) }
    var carbs by rememberSaveable(read) { mutableDoubleStateOf(editing?.carbs ?: sheet.draft?.carbs ?: read?.carbs?.value ?: 0.0) }
    var fat by rememberSaveable(read) { mutableDoubleStateOf(editing?.fat ?: sheet.draft?.fat ?: read?.fat?.value ?: 0.0) }
    var serving by rememberSaveable(read) { mutableDoubleStateOf(editing?.serving ?: sheet.draft?.serving ?: read?.serving ?: 0.0) }
    val unit = editing?.unit ?: read?.unit ?: FoodUnit.G
    // Until a picture is chosen, the one the name typed suggests.
    val icon = sheet.icon ?: guessIcon(name, barcode = editing?.barcode ?: sheet.barcode) ?: FoodIcon.PLATE
    val focus = remember { FocusRequester() }
    // Filled from a photo: the name is what is left to type.
    LaunchedEffect(read) { if (read != null) focus.requestFocus() }
    FoodSheet(if (editing == null) "New food" else "Edit food", close) {
        sheet.note?.let { Text(it, color = EisenColors.Warn) }
        (editing?.barcode ?: sheet.barcode)?.let { Text("Barcode $it", color = EisenColors.MutedForeground) }
        if (read != null) Text(readNote(read.values), color = EisenColors.MutedForeground)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            PictureButton(icon, enabled = true) { dispatch(Msg.Food.OpenIcons) }
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(MAX_FOOD_NAME) },
                label = { Text(stringResource(R.string.shared_name)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                modifier = Modifier.weight(1f).focusRequester(focus),
            )
        }
        val per = "per 100 ${unit.label}"
        // A new food's values can be read from a photo of its label: beside the head of the values, so the form keeps its room.
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
            Eyebrow("Per 100 ${unit.label}")
            if (editing == null) {
                TextButton(onClick = { dispatch(Msg.Food.ReadLabel(name, NutritionDraft(kcal, protein, carbs, fat, serving, read))) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (read == null) stringResource(R.string.ui_read_from_a_photo) else stringResource(R.string.ui_read_another_photo), fontWeight = FontWeight.SemiBold)
                }
            }
        }
        // A value read from the photo keeps its mark while it is the value read.
        fun mark(value: Double, from: LabelValue?): LabelMark? = from?.takeIf { it.value == value }?.mark
        MarkedField("Calories", mark(kcal, read?.kcal)) {
            Stepper(value = kcal, onValueChange = { kcal = it }, step = 5.0, snap = 0.1, min = 0.0, max = MAX_KCAL_PER_100, label = "calories $per", format = { "${numberText(it)} kcal" })
        }
        MarkedField("Protein", mark(protein, read?.protein)) {
            Stepper(value = protein, onValueChange = { protein = it }, step = 1.0, snap = 0.1, min = 0.0, max = MAX_MACRO_PER_100, label = "protein $per", format = { "${numberText(it)} g" })
        }
        MarkedField("Carbs (optional)", mark(carbs, read?.carbs)) {
            Stepper(value = carbs, onValueChange = { carbs = it }, step = 1.0, snap = 0.1, min = 0.0, max = MAX_MACRO_PER_100, label = "carbs $per", format = { if (it == 0.0) "None" else "${numberText(it)} g" })
        }
        MarkedField("Fat (optional)", mark(fat, read?.fat)) {
            Stepper(value = fat, onValueChange = { fat = it }, step = 1.0, snap = 0.1, min = 0.0, max = MAX_MACRO_PER_100, label = "fat $per", format = { if (it == 0.0) "None" else "${numberText(it)} g" })
        }
        Field("Serving (optional)") {
            Stepper(value = serving, onValueChange = { serving = it }, step = 10.0, snap = 1.0, min = 0.0, max = MAX_AMOUNT, label = "serving", format = { if (it == 0.0) "None" else "${numberText(it)} ${unit.label}" })
        }
        PrimaryButton(stringResource(R.string.ui_save_food), enabled = name.isNotBlank()) {
            dispatch(Msg.Food.SaveOwn(name, kcal, protein, carbs, fat, serving))
        }
        if (editing != null) {
            ConfirmButton("Delete food", "Tap again to delete", onConfirm = { dispatch(Msg.Food.DeleteOwn(editing.id)) }, modifier = Modifier.fillMaxWidth())
            Text(stringResource(R.string.shared_what_you_logged_of_it_keeps_its_numbers), color = EisenColors.MutedForeground, fontSize = 13.sp)
        }
    }
    if (sheet.picker == IconPicker.Open) IconPickerSheet(icon, onPick = { dispatch(Msg.Food.PickIcon(it)) }, onClose = { dispatch(Msg.Food.CloseIcons) })
}

/** What the form says above the values a photo filled in. */
internal fun readNote(values: List<LabelValue?>): String = buildString {
    append("Read from the photo of the label.")
    if (values.any { it?.mark == LabelMark.CHECK }) append(" Look at the values marked check before you save: they do not add up, or the photo did not say all.")
    if (values.any { it == null }) append(" What it could not read is empty.")
}

/**
 * A field of the own food form with how its value came from a photo: "read", or "check" when it should be looked at. In
 * the same calm colours as the rest; TalkBack says "Calories read from the photo" (", check it").
 */
@Composable
private fun MarkedField(label: String, mark: LabelMark?, control: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, color = EisenColors.MutedForeground)
            if (mark != null) {
                val name = label.substringBefore(" (")
                Text(
                    if (mark == LabelMark.READ) "read" else "check",
                    color = if (mark == LabelMark.READ) EisenColors.MutedForeground else EisenColors.Foreground,
                    fontWeight = if (mark == LabelMark.READ) FontWeight.Normal else FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(EisenColors.Muted)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                        .clearAndSetSemantics { contentDescription = if (mark == LabelMark.READ) "$name read from the photo" else "$name read from the photo, check it" },
                )
            }
        }
        control()
    }
}

/** The photo of a label: camera or photo, the wait, the reading, and what to do when it found nothing. */
@Composable
private fun PhotoSheet(step: LabelStep, dispatch: (Msg) -> Unit, close: () -> Unit) {
    FoodSheet("Photo of the label", close) {
        when (step) {
            is LabelStep.Review -> {
                val old = step.draft
                val result = step.result
                val unit = old.previous?.unit ?: FoodUnit.G
                val same = unit == result.unit
                Text("Check the label · per 100 ${result.unit.label}", style = MaterialTheme.typography.titleLarge)
                Text(if (same) stringResource(R.string.ui_values_missing_from_the_photo_stay_as_entered)
                    else "Units changed from ${unit.label} to ${result.unit.label}. Using the photo replaces all values, including the serving.")
                fun change(title: String, before: Double, after: Double?, suffix: String): String {
                    val previous = if (same) "${numberText(before)} → " else ""
                    return "$title  $previous${after?.let { numberText(it) } ?: "—"} $suffix"
                }
                result.kcal?.let { Text(change("Calories", old.kcal, it.value, "kcal")) }
                result.protein?.let { Text(change("Protein", old.protein, it.value, "g")) }
                result.carbs?.let { Text(change("Carbs", old.carbs, it.value, "g")) }
                result.fat?.let { Text(change("Fat", old.fat, it.value, "g")) }
                result.serving?.let { Text(change("Serving", old.serving, it, result.unit.label)) }
                PrimaryButton(stringResource(R.string.ui_use_photo_values)) { dispatch(Msg.Food.ApplyLabel) }
                SecondaryButton(stringResource(R.string.ui_keep_my_entries), close)
            }
            LabelStep.Choose -> {
                Text(stringResource(R.string.ui_the_nutrition_table_straight_on_close_enough_that_its_numbers_fil))
                PrimaryButton(stringResource(R.string.shared_take_a_photo)) { dispatch(Msg.Food.ChoosePhoto(PhotoSource.CAMERA)) }
                SecondaryButton(stringResource(R.string.shared_choose_a_photo)) { dispatch(Msg.Food.ChoosePhoto(PhotoSource.PICKER)) }
            }
            is LabelStep.Waiting -> Waiting(if (step.source == PhotoSource.CAMERA) "Waiting for the camera…" else "Waiting for the photo…")
            LabelStep.Reading -> Waiting("Reading the label…")
            LabelStep.NothingFound -> {
                Text(stringResource(R.string.ui_no_nutrition_table_found_on_this_photo_one_straight_on_with_sharp))
                PrimaryButton(stringResource(R.string.shared_try_again)) { dispatch(Msg.Food.RetryPhoto) }
                SecondaryButton(stringResource(R.string.ui_type_it_in)) { dispatch(Msg.Food.TypeItIn) }
            }
            is LabelStep.Failed -> {
                Text(
                    when (step.why) {
                        PhotoFailure.NO_APP -> "This phone has no app for that. Choose a photo instead."
                        PhotoFailure.UNREADABLE -> "This photo could not be read."
                    },
                )
                PrimaryButton(stringResource(R.string.shared_try_again)) { dispatch(Msg.Food.RetryPhoto) }
                SecondaryButton(stringResource(R.string.ui_type_it_in)) { dispatch(Msg.Food.TypeItIn) }
            }
        }
    }
}

@Composable
internal fun Waiting(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CircularProgressIndicator(Modifier.size(24.dp), color = EisenColors.Primary, strokeWidth = 3.dp)
        Text(text)
    }
}

/**
 * The calories, protein, carbs and fat a day should reach; 0 is no goal (carbs and fat are optional). "Fill carbs and
 * fat from the rest" works out the two from the calories left after protein, so nobody has to do the arithmetic. Below
 * them the weight goal: lose, maintain or gain at a pace of at most 1 % of the trend weight a week, the calories that
 * pace takes from what the lifter burns, and "Adjust my target each week" for the weekly check-in.
 */
@Composable
internal fun NutritionGoalSheet(model: Model, onSave: (Msg.Food.SaveGoal) -> Unit, close: () -> Unit) {
    val goal = model.state.foodGoal
    val plan = model.state.weightGoal
    val weight = goalWeightView(model)
    val unit = weight.unit
    var kcal by rememberSaveable { mutableIntStateOf(goal.kcal ?: 0) }
    var protein by rememberSaveable { mutableIntStateOf(goal.protein ?: 0) }
    var carbs by rememberSaveable { mutableIntStateOf(goal.carbs ?: 0) }
    var fat by rememberSaveable { mutableIntStateOf(goal.fat ?: 0) }
    var direction by rememberSaveable { mutableStateOf(plan.direction) }
    // The pace in the unit of the settings, to a tenth. Until the stepper changes it the goal keeps its own, which is finer.
    val shownPace = round1(bodyIn(plan.pace, unit)).coerceAtMost(weight.maxPace)
    var pace by rememberSaveable { mutableDoubleStateOf(shownPace) }
    var adjust by rememberSaveable { mutableStateOf(plan.adjust) }
    val chosen = WeightGoal(direction, if (pace == shownPace) plan.pace else bodyFrom(pace, unit), adjust)
    FoodSheet("Goal per day", close) {
        Field("Calories") {
            IntStepper(value = kcal, onValueChange = { kcal = it }, label = "calorie goal", step = 50, snap = 1, min = 0, max = MAX_GOAL_KCAL, format = { if (it == 0) "None" else "${kcalText(it)} kcal" })
        }
        Field("Protein") {
            IntStepper(value = protein, onValueChange = { protein = it }, label = "protein goal", step = 5, snap = 1, min = 0, max = MAX_GOAL_PROTEIN, format = { if (it == 0) "None" else "$it g" })
        }
        weight.protein?.let { suggested ->
            SecondaryButton("Protein from your weight: $suggested g") { protein = suggested }
            Text("${numberText(PROTEIN_PER_KG)} g a day per kg of your trend weight.", color = EisenColors.MutedForeground, fontSize = 13.sp)
        }
        Field("Carbs (optional)") {
            IntStepper(value = carbs, onValueChange = { carbs = it }, label = "carbs goal", step = 5, snap = 1, min = 0, max = MAX_GOAL_CARBS, format = { if (it == 0) "None" else "$it g" })
        }
        Field("Fat (optional)") {
            IntStepper(value = fat, onValueChange = { fat = it }, label = "fat goal", step = 5, snap = 1, min = 0, max = MAX_GOAL_FAT, format = { if (it == 0) "None" else "$it g" })
        }
        val fill = carbsAndFatFor(kcal, protein)
        if (fill != null) {
            SecondaryButton(stringResource(R.string.ui_fill_carbs_and_fat_from_the_rest)) {
                carbs = fill.first
                fat = fill.second
            }
            Text(stringResource(R.string.ui_fat_a_quarter_of_the_calories_carbs_the_rest_after_protein), color = EisenColors.MutedForeground, fontSize = 13.sp)
        }
        HorizontalDivider(color = EisenColors.Border)
        Eyebrow(stringResource(R.string.ui_weight_goal))
        ChoiceGroup(GoalDirection.entries, direction, { it.label }, { direction = it })
        if (direction != GoalDirection.MAINTAIN) {
            Field("Pace") {
                Stepper(
                    value = pace,
                    onValueChange = { pace = it },
                    step = 0.1,
                    snap = 0.1,
                    min = 0.0,
                    max = weight.maxPace,
                    label = "pace",
                    format = { "${numberText(it)} ${unit.label} a week" },
                )
            }
            Text("At most 1% of your weight a week: ${numberText(weight.maxPace)} ${unit.label}.", color = EisenColors.MutedForeground, fontSize = 13.sp)
        }
        when (val burn = weight.burn) {
            is Estimate.Ready -> {
                val target = weight.target(chosen) ?: burn.kcal
                Text("You burn about ${kcalText(burn.kcal)} kcal. For this goal: ${kcalText(target)} kcal a day.", color = EisenColors.Foreground)
                planMath(burn.kcal, direction, chosen.pace, unit)?.let { Text(it, color = EisenColors.MutedForeground, fontSize = 13.sp) }
                paceWarning(direction, chosen.pace)?.let { Text(it, color = EisenColors.Warn, fontSize = 13.sp) }
                noteText(burn.note)?.let { Text(it, color = EisenColors.MutedForeground, fontSize = 13.sp) }
                if (target != kcal) SecondaryButton("Use ${kcalText(target)} kcal${planBonusText(model.state)}") { kcal = target }
                if (kcal > 0 && !planAddsUp(kcal, direction, burn.kcal)) {
                    Text("${kcalText(kcal)} kcal doesn't fit this goal: you burn about ${kcalText(burn.kcal)}.", color = EisenColors.Warn, fontSize = 13.sp)
                }
            }
            is Estimate.Learning -> Text("Learning what you burn: ${burn.days} of ${counted(burn.needed, "day")} with food and a weight.", color = EisenColors.MutedForeground)
        }
        Text(LOGGED_DAY_NOTE, color = EisenColors.MutedForeground, fontSize = 13.sp)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(value = adjust, role = Role.Switch, onValueChange = { adjust = it }),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.ui_adjust_my_target_each_week), fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.ui_each_monday_a_check_in_offers_a_new_target_from_what_you_ate_and), color = EisenColors.MutedForeground, fontSize = 13.sp)
            }
            Switch(checked = adjust, onCheckedChange = null)
        }
        PrimaryButton(stringResource(R.string.shared_save_goal)) { onSave(Msg.Food.SaveGoal(kcal, protein, carbs, fat, chosen)) }
    }
}

/** Typing a barcode: when the scanner gave none, or from the search. */
@Composable
private fun BarcodeSheet(note: String?, dispatch: (Msg) -> Unit, close: () -> Unit) {
    // A new note is a new barcode to type: after one landed on the plate the field starts empty again.
    var code by rememberSaveable(note) { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(note) { focus.requestFocus() }
    val problem = barcodeProblem(code)
    FoodSheet("Type a barcode", close) {
        note?.let { Text(it, color = EisenColors.MutedForeground) }
        OutlinedTextField(
            value = code,
            onValueChange = { typed -> code = typed.filter(Char::isDigit).take(14) },
            label = { Text(stringResource(R.string.ui_barcode)) },
            singleLine = true,
            isError = problem != null && code.length >= 8,
            supportingText = { if (problem != null && code.length >= 8) Text(problem) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { if (problem == null) dispatch(Msg.Food.LookUp(code)) }),
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
        )
        PrimaryButton(stringResource(R.string.ui_look_up), enabled = problem == null) { dispatch(Msg.Food.LookUp(code)) }
    }
}

/** A barcode being looked up, or the lookup that got no answer, with Try again. */
@Composable
private fun LookupSheet(lookup: Lookup, dispatch: (Msg) -> Unit, close: () -> Unit) {
    FoodSheet("Barcode ${lookup.barcode}", close) {
        when (lookup) {
            is Lookup.Looking -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(Modifier.size(24.dp), color = EisenColors.Primary, strokeWidth = 3.dp)
                Text(stringResource(R.string.ui_looking_it_up_at_open_food_facts))
            }
            is Lookup.Failed -> {
                Text(failureText(lookup.why), color = EisenColors.Warn)
                PrimaryButton(stringResource(R.string.shared_try_again)) { dispatch(Msg.Food.Retry) }
                SecondaryButton(stringResource(R.string.ui_type_another_barcode)) { dispatch(Msg.Food.TypeBarcode) }
            }
        }
    }
}

internal fun failureText(why: Failure): String = when (why) {
    Failure.OFFLINE -> "No network. Check the connection and try again."
    Failure.BUSY -> "Open Food Facts is busy. Try again in a minute."
}

/** Where the food data comes from, its licences, and what leaves the phone. */
@Composable
private fun CreditSheet(close: () -> Unit) {
    val links = TextLinkStyles(SpanStyle(color = EisenColors.Primary, textDecoration = TextDecoration.Underline))
    FoodSheet("Food data", close) {
        Text("Food data: Open Food Facts (ODbL) and USDA FoodData Central", fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Text(
            buildAnnotatedString {
                append("Products come from ")
                withLink(LinkAnnotation.Url("https://openfoodfacts.org", links)) { append("Open Food Facts") }
                append(", a free database made by its contributors, under the Open Database License (ODbL).")
            },
        )
        Text(
            buildAnnotatedString {
                append("The plain foods (rice, eggs, oats, ...) come from ")
                withLink(LinkAnnotation.Url("https://fdc.nal.usda.gov", links)) { append("USDA FoodData Central") }
                append(", in the public domain.")
            },
        )
        Text("A barcode you scan or type, and a search you send, go to Open Food Facts. Android may back up your food log to your Google account. It is included in backups you share and written to Health Connect if you enable food sync.")
        Text("A photo of a label is read on this phone and then thrown away: it is not kept, and not sent anywhere.")
        Text("A photo of a dish is shown to Gemini Nano, the model Android keeps on this phone, and then thrown away: it is not kept, and not sent anywhere. The model names the foods and guesses their amounts; the calories come from the foods on this phone.")
    }
}
