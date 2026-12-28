package io.github.alexanderop.eisen.feature.progress.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.app.elm.HistoryRange
import io.github.alexanderop.eisen.core.ui.ChoiceGroup
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.largeText

@Composable
internal fun HistoryRange.label(): String = stringResource(when (this) {
    HistoryRange.MONTH -> R.string.ui_history_one_month
    HistoryRange.THREE_MONTHS -> R.string.ui_history_three_months
    HistoryRange.YEAR -> R.string.ui_history_twelve_months
    HistoryRange.ALL -> R.string.ui_history_all
})

@Composable
internal fun HistoryRangePicker(
    range: HistoryRange, onChange: (HistoryRange) -> Unit, modifier: Modifier = Modifier, allTime: Boolean = false,
) {
    val labels = mapOf(HistoryRange.MONTH to HistoryRange.MONTH.label(), HistoryRange.THREE_MONTHS to HistoryRange.THREE_MONTHS.label(),
        HistoryRange.YEAR to HistoryRange.YEAR.label(), HistoryRange.ALL to HistoryRange.ALL.label())
    val compact = largeText()
    if (compact) Text(stringResource(R.string.ui_history_months), modifier = modifier, color = EisenColors.MutedForeground)
    ChoiceGroup(if (allTime) HistoryRange.entries else HistoryRange.monthRanges, range,
        { if (compact && it.months != null) it.months.toString() else labels.getValue(it) }, onChange,
        modifier, description = { labels.getValue(it) })
}
