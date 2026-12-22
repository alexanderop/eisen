package io.github.alexanderop.eisen.feature.food.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.core.FoodPictures
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.feature.food.FoodIcon

/** Packages of four kinds, among them the ones that changed the most. */
private val SAMPLES =
    listOf(FoodIcon.RUEHL_SNICKERDOODLES, FoodIcon.EHRMANN_HAZELNUT, FoodIcon.ZILLERTAL_HONIGMILCH, FoodIcon.BODY_ATTACK_STRAWBERRY)

/** Each style shows the same foods, so the choice is made by looking. A tap saves it, the sheet stays open to compare. */
@Composable
internal fun PictureStyleSheet(current: FoodPictures, dispatch: (Msg) -> Unit, close: () -> Unit) {
    FoodSheet("Food picture style", close) {
        Column(Modifier.selectableGroup()) {
            FoodPictures.entries.forEachIndexed { index, pictures ->
                if (index > 0) HorizontalDivider(color = EisenColors.Border)
                Row(
                    Modifier.fillMaxWidth()
                        .selectable(pictures == current, role = Role.RadioButton) { dispatch(Msg.Settings.SetFoodPictures(pictures)) }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(pictures.label, style = MaterialTheme.typography.titleMedium)
                        Text(pictures.description, style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground)
                        FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CompositionLocalProvider(LocalFoodPictures provides pictures) {
                                for (icon in SAMPLES) FoodIconImage(icon, size = 48.dp)
                            }
                        }
                    }
                    RadioButton(selected = pictures == current, onClick = null)
                }
            }
        }
        Text(
            "Changes packaged foods only. Your diary and the pictures you chose stay the same.",
            style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground,
        )
    }
}
