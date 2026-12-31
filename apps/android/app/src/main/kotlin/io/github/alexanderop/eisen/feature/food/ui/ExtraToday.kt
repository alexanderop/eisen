package io.github.alexanderop.eisen.feature.food.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.app.elm.ExtraToday
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.extraToday
import io.github.alexanderop.eisen.app.elm.signedKcal
import io.github.alexanderop.eisen.core.ui.ChipChoice
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.IntStepper
import io.github.alexanderop.eisen.feature.food.EVEN_OUT_DAYS
import io.github.alexanderop.eisen.feature.food.EXTRA_STEP
import io.github.alexanderop.eisen.feature.food.MAX_EXTRA_KCAL
import io.github.alexanderop.eisen.feature.food.kcalText
import kotlin.math.abs

private val Presets = listOf(-300, 0, 300, 500)

/** "Eat more or less today?": one tap on the day itself. The line under it says what the next days do about it. */
@Composable
internal fun ExtraTodayChoice(model: Model, dispatch: (Msg) -> Unit, modifier: Modifier = Modifier) {
    val extra = extraToday(model) ?: return
    var other by rememberSaveable { mutableStateOf(false) }
    val presets = Presets.filter { it >= extra.least }
    val normal = stringResource(R.string.ui_extra_normal)
    val otherLabel = stringResource(R.string.ui_extra_other)
    val own = extra.kcal !in presets
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ChipChoice(
            title = stringResource(R.string.ui_extra_title),
            // Null is the amount of the lifter's own.
            options = presets.map { Choice(it) } + Choice(null),
            selected = if (own) Choice(null) else Choice(extra.kcal),
            label = { (kcal) ->
                when (kcal) {
                    null -> if (own) signedKcal(extra.kcal) else otherLabel
                    0 -> normal
                    else -> signedKcal(kcal)
                }
            },
            onSelect = { choice ->
                when {
                    // The lit chip: a preset goes back to the usual day, an own amount opens again.
                    choice == null -> if (own) other = true else dispatch(Msg.Food.SetExtra(0))
                    choice.kcal == null -> other = true
                    else -> dispatch(Msg.Food.SetExtra(choice.kcal))
                }
            },
            neutral = true,
        )
        ExtraNote(extra)
    }
    if (other) OtherExtra(extra, dispatch) { other = false }
}

private data class Choice(val kcal: Int?)

@Composable
private fun ExtraNote(extra: ExtraToday) {
    val lines = listOfNotNull(
        if (extra.kcal != 0) nextDaysText(extra.kcal) else null,
        when {
            extra.evening < 0 -> stringResource(R.string.ui_extra_evens_less, kcalText(-extra.evening))
            extra.evening > 0 -> stringResource(R.string.ui_extra_evens_more, kcalText(extra.evening))
            else -> null
        },
        extra.floor?.let { stringResource(R.string.ui_extra_floor, kcalText(it)) },
    )
    for (line in lines) Text(line, color = EisenColors.MutedForeground, fontSize = 13.sp)
}

@Composable
private fun nextDaysText(kcal: Int): String {
    val each = kcalText(abs(ExtraToday.perDay(kcal)))
    return if (kcal > 0) stringResource(R.string.ui_extra_next_less, EVEN_OUT_DAYS, each) else stringResource(R.string.ui_extra_next_more, EVEN_OUT_DAYS, each)
}

/** An amount of the lifter's own. Nothing changes until Save. */
@Composable
private fun OtherExtra(extra: ExtraToday, dispatch: (Msg) -> Unit, close: () -> Unit) {
    var kcal by rememberSaveable { mutableIntStateOf(extra.kcal) }
    FoodSheet(stringResource(R.string.ui_extra_title), close) {
        IntStepper(
            value = kcal, onValueChange = { kcal = it }, label = "calories for today", step = EXTRA_STEP,
            min = extra.least, max = MAX_EXTRA_KCAL, format = { "${signedKcal(it)} kcal" },
        )
        Text(stringResource(R.string.ui_extra_goal_today, kcalText(extra.goalWithExtra(kcal))), fontWeight = FontWeight.Bold)
        if (kcal != 0) Text(nextDaysText(kcal), color = EisenColors.MutedForeground)
        PrimaryButton(stringResource(R.string.ui_extra_save)) {
            dispatch(Msg.Food.SetExtra(kcal))
            close()
        }
    }
}
