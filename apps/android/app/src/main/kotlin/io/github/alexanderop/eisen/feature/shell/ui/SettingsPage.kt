package io.github.alexanderop.eisen.feature.shell.ui

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.rememberFullSheetState
import io.github.alexanderop.eisen.feature.food.ui.NutritionGoalSheet
import io.github.alexanderop.eisen.feature.food.ui.FoodPicturesSheet
import io.github.alexanderop.eisen.feature.food.ui.PictureStyleSheet
import io.github.alexanderop.eisen.feature.home.ui.GoalEditor
import io.github.alexanderop.eisen.feature.progress.ui.StepGoalSheet
import io.github.alexanderop.eisen.feature.progress.ui.rememberProgressCards
import io.github.alexanderop.eisen.feature.settings.ui.SettingsEditor
import io.github.alexanderop.eisen.feature.settings.ui.SettingsScreen

/** The same editors as Today, the planner, Food and Progress, without coupling those features to Settings. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsPage(model: Model, dispatch: (Msg) -> Unit, selectedExercise: String?) {
    var editor by rememberSaveable { mutableStateOf<SettingsEditor?>(null) }
    val close = { editor = null }
    SettingsScreen(model, dispatch) { editor = it }
    when (editor) {
        null -> Unit
        SettingsEditor.PICTURES -> FoodPicturesSheet(model, dispatch, close)
        SettingsEditor.PICTURE_STYLE -> PictureStyleSheet(model.state.settings.foodPictures, dispatch, close)
        SettingsEditor.LAYOUT -> TodayLayoutEditor(model, rememberProgressCards(model), null, dispatch, selectedExercise, false, close)
        SettingsEditor.STEPS -> StepGoalSheet(model, dispatch, close)
        SettingsEditor.NUTRITION -> NutritionGoalSheet(model, { dispatch(Msg.Settings.SaveNutrition(it)); close() }, close)
        SettingsEditor.WEEKLY -> ModalBottomSheet(
            onDismissRequest = close, sheetState = rememberFullSheetState(), containerColor = EisenColors.Card,
        ) {
            GoalEditor(model, onSave = { dispatch(Msg.Planning.Goals(it)); close() }, onClose = close)
        }
    }
}
