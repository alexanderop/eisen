package io.github.alexanderop.eisen.feature.workout.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.alexanderop.eisen.R

/** Keep the stored sport stable for matching plans and logs across language changes. */
@Composable
internal fun sportLabel(sport: String): String = when (sport) {
    "Cross trainer" -> stringResource(R.string.ui_hub_cross_trainer)
    "Running" -> stringResource(R.string.ui_hub_running)
    "Bike" -> stringResource(R.string.ui_hub_bike)
    "Indoor cycling" -> stringResource(R.string.ui_hub_indoor_cycling)
    "Rowing" -> stringResource(R.string.ui_hub_rowing)
    "Swimming" -> stringResource(R.string.ui_hub_swimming)
    "Walking" -> stringResource(R.string.ui_hub_walking)
    "Jump rope" -> stringResource(R.string.ui_hub_jump_rope)
    "Battle rope" -> stringResource(R.string.ui_hub_battle_rope)
    "Boxing" -> stringResource(R.string.shared_hub_boxing)
    "Strength" -> stringResource(R.string.shared_strength)
    else -> sport
}
