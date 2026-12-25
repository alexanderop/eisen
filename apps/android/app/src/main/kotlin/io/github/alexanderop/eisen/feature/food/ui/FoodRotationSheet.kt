package io.github.alexanderop.eisen.feature.food.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.Accent
import io.github.alexanderop.eisen.core.ui.ChoiceGroup
import io.github.alexanderop.eisen.feature.food.FoodIcon
import io.github.alexanderop.eisen.feature.food.guessIcon
import io.github.alexanderop.eisen.feature.food.iconOf
import io.github.alexanderop.eisen.feature.share.ui.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

private const val DefaultHeadline = "My food rotation"

@Composable
internal fun FoodRotationSheet(model: Model, close: () -> Unit) {
    val day = planningToday(model)
    val foods = remember(model.state.foodLog, day) { foodRotation(model) }
    FoodSheet("Food rotation", close) {
        if (foods.isEmpty()) {
            Text(stringResource(R.string.ui_log_a_food_to_start_your_rotation_quick_calories_don_t_have_a_pic))
            return@FoodSheet
        }
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        var headline by rememberSaveable { mutableStateOf(DefaultHeadline) }
        var color by rememberSaveable { mutableStateOf(Accent.LIME) }
        var busy by remember { mutableStateOf(false) }
        var failed by remember { mutableStateOf(false) }
        val title = headline.trim().ifEmpty { DefaultHeadline }
        val pictures = LocalFoodPictures.current
        val icons = foods.map { food ->
            drawableOf(knownFood(model, food.id)?.let(::iconOf) ?: guessIcon(food.name) ?: FoodIcon.PLATE, pictures)
        }
        val date = LocalDate.ofEpochDay(day)
        var picture by remember(icons, date, color) { mutableStateOf<Picture?>(null) }
        var renderedTitle by remember(icons, date, color) { mutableStateOf("") }
        LaunchedEffect(icons, date, title, color) {
            // Keep the last preview while typing. Only the matching render may be shared.
            if (picture != null) delay(180)
            picture = withContext(Dispatchers.Default) {
                runCatching { Picture.Ready(drawFoodStory(context.resources, icons, date, title, color)) }
                    .getOrElse { Picture.Failed }
            }
            renderedTitle = title
        }
        Preview(picture, "$renderedTitle, ${foods.joinToString { it.name }}", Modifier.align(Alignment.CenterHorizontally))
        OutlinedTextField(
            value = headline, onValueChange = { if (it.length <= 38) headline = it.replace('\n', ' ') },
            label = { Text(stringResource(R.string.ui_headline)) }, placeholder = { Text(DefaultHeadline) },
            suffix = { Text("${headline.length}/38") },
            singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth(),
        )
        ChoiceGroup(listOf(Accent.LIME, Accent.MINT, Accent.VIOLET), color, { it.label }, { color = it })
        val ready = picture.takeIf { renderedTitle == title } as? Picture.Ready
        if (failed) Text(stringResource(R.string.shared_couldn_t_share_this_file_try_again))
        if (picture == Picture.Failed) Text(stringResource(R.string.ui_couldn_t_draw_the_image_try_another_color))
        ShareRow(ImageIcon, "Share story", "9:16 PNG · Up to 10 foods from the last 28 days", ready != null && !busy) {
            if (ready != null && !busy) {
                busy = true
                failed = false
                scope.launch {
                    failed = runCatching {
                        shareFile(context, "eisen-food-rotation-$date.png", "Eisen · $title", "image/png") {
                            ready.bitmap.writePng(it)
                        }
                    }.isFailure
                    busy = false
                }
            }
        }
    }
}
