package io.github.alexanderop.eisen.feature.food.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.BuildConfig
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.knownFood
import io.github.alexanderop.eisen.app.elm.plainFoodsOf
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.feature.food.FoodIcon
import io.github.alexanderop.eisen.feature.food.FoodPicture
import io.github.alexanderop.eisen.feature.food.PictureOrigin
import io.github.alexanderop.eisen.feature.food.describePicture
import io.github.alexanderop.eisen.feature.food.loggedPictures
import io.github.alexanderop.eisen.feature.food.pictureRequests

@Composable
internal fun FoodPicturesSheet(model: Model, dispatch: (Msg) -> Unit, close: () -> Unit) {
    val pictures = remember(model.state.foodLog, model.state.foods, model.plainFoods, model.state.plainIcons) {
        loggedPictures(model.state.foodLog, plainFoodsOf(model) + model.state.foods)
    }
    val missing = pictures.filter { it.general }
    var all by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var bulk by rememberSaveable { mutableStateOf(false) }
    var limit by rememberSaveable { mutableIntStateOf(30) }
    FoodSheet("Food pictures", close) {
        if (pictures.isEmpty()) {
            Text(stringResource(R.string.ui_no_named_foods_logged_yet_log_a_food_to_see_how_eisen_picks_its_p))
        } else {
            if (missing.isEmpty()) Text(stringResource(R.string.ui_all_logged_foods_have_a_specific_picture))
            else {
                Text("General or missing pictures · ${missing.size}", fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.ui_each_food_appears_once_review_the_text_before_copying), color = EisenColors.MutedForeground)
                PrimaryButton("Copy all requests (${missing.size})") { bulk = true }
            }
            SecondaryButton(if (all) "Show general and missing only" else "Show all logged foods") { all = !all }
            val visible = if (all) pictures else missing
            visible.take(limit).forEach { picture ->
                PictureRow(picture, Modifier.clickable(role = Role.Button) { selected = picture.key })
            }
            if (visible.size > limit) SecondaryButton(stringResource(R.string.shared_show_more_foods)) { limit += 30 }
        }
    }
    pictures.firstOrNull { it.key == selected }?.let {
        PictureExplanation(it, model, dispatch) { selected = null }
    }
    if (bulk && missing.isNotEmpty()) RequestPreview(missing, dispatch) { bulk = false }
}

@Composable
private fun PictureRow(picture: FoodPicture, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FoodIconImage(picture.icon)
        Column(Modifier.weight(1f)) {
            Text(picture.name, fontWeight = FontWeight.Bold)
            if (picture.brand.isNotBlank()) Text(picture.brand, color = EisenColors.MutedForeground)
            Text("${picture.icon.label} · ${picture.reason}", color = EisenColors.Primary)
        }
    }
}

@Composable
internal fun WhyPicture(model: Model, dispatch: (Msg) -> Unit, foodId: String?, name: String) {
    var open by rememberSaveable(foodId, name) { mutableStateOf(false) }
    SecondaryButton(stringResource(R.string.ui_why_this_picture)) { open = true }
    if (open) {
        val food = foodId?.let { knownFood(model, it) }
        PictureExplanation(describePicture(foodId.orEmpty(), name, food), model, dispatch) { open = false }
    }
}

@Composable
private fun PictureExplanation(picture: FoodPicture, model: Model, dispatch: (Msg) -> Unit, close: () -> Unit) {
    var preview by rememberSaveable { mutableStateOf(false) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    var undo by rememberSaveable { mutableStateOf(false) }
    var previous by rememberSaveable { mutableStateOf<FoodIcon?>(null) }
    var origin by rememberSaveable { mutableStateOf<PictureOrigin?>(null) }
    FoodSheet("Why this picture?", close) {
        PictureRow(picture)
        Text(picture.explanation)
        picture.suggestion?.let { Text("Eisen would suggest ${it.label} today.") }
        PrimaryButton(stringResource(R.string.ui_preview_picture_request)) { preview = true }
        if (picture.editable) {
            Text(stringResource(R.string.ui_choosing_a_picture_changes_every_entry_for_this_food), color = EisenColors.MutedForeground)
            SecondaryButton(stringResource(R.string.ui_choose_a_picture)) { choosing = true }
            if (undo) SecondaryButton(stringResource(R.string.ui_undo_picture_change)) {
                dispatch(Msg.Food.ReviewPicture(picture.key, previous, origin))
                undo = false
            }
        }
    }
    if (choosing) IconPickerSheet(picture.icon, onPick = { icon ->
        knownFood(model, picture.key)?.let {
            previous = it.icon
            origin = it.pictureOrigin
            undo = true
            dispatch(Msg.Food.ReviewPicture(it.id, icon, PictureOrigin.CHOSEN))
        }
        choosing = false
    }, onClose = { choosing = false })
    if (preview) RequestPreview(listOf(picture), dispatch) { preview = false }
}

@Composable
private fun RequestPreview(pictures: List<FoodPicture>, dispatch: (Msg) -> Unit, close: () -> Unit) {
    RequestSheet(
        if (pictures.size == 1) "Picture request" else "Picture requests",
        pictures.size, pictures.any { it.barcode != null }, "What should it show? (optional)", dispatch, close,
    ) { barcodes, note -> pictureRequests(pictures, barcodes, note, BuildConfig.VERSION_NAME) }
}

@Composable
internal fun RequestSheet(
    title: String, count: Int, hasBarcode: Boolean, prompt: String,
    dispatch: (Msg) -> Unit, close: () -> Unit, preview: (Boolean, String) -> List<String>,
) {
    var barcodes by rememberSaveable { mutableStateOf(true) }
    var note by rememberSaveable { mutableStateOf("") }
    var part by rememberSaveable { mutableIntStateOf(0) }
    val pages = remember(preview, barcodes, note) { preview(barcodes, note) }
    val index = part.coerceIn(pages.indices)
    val text = pages[index]
    var copied by remember(text) { mutableStateOf(false) }
    FoodSheet(title, close) {
        Text(stringResource(R.string.ui_only_the_preview_text_goes_to_the_clipboard_paste_it_into_a_messa))
        if (count == 1) OutlinedTextField(
            value = note, onValueChange = { note = it.take(160) }, singleLine = true,
            label = { Text(prompt) }, modifier = Modifier.fillMaxWidth(),
        )
        if (hasBarcode) Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(barcodes, role = Role.Checkbox) { barcodes = it; part = 0 },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Checkbox(checked = barcodes, onCheckedChange = null)
            Text(stringResource(R.string.ui_include_product_barcodes))
        }
        if (pages.size > 1) {
            Text("Part ${index + 1} of ${pages.size}. Paste each part before copying the next.")
            if (index > 0) SecondaryButton(stringResource(R.string.ui_previous_part)) { part = index - 1 }
            if (index < pages.lastIndex) SecondaryButton(stringResource(R.string.ui_next_part)) { part = index + 1 }
        }
        PrimaryButton(when {
            pages.size > 1 -> "Copy part ${index + 1}"
            count == 1 -> "Copy request"
            else -> "Copy ${count} requests"
        }) {
            dispatch(Msg.Food.CopyText(text))
            copied = true
        }
        SecondaryButton(if (copied) stringResource(R.string.shared_done) else stringResource(R.string.shared_cancel), close)
        Text(stringResource(R.string.shared_preview), fontWeight = FontWeight.Bold)
        text.split("\n\n").forEach { Text(it) }
    }
}
