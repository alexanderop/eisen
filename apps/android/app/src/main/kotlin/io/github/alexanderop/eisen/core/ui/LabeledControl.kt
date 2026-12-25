package io.github.alexanderop.eisen.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Measure the label and control independently so a wide control wraps below the full label. */
@Composable
internal fun LabeledControl(
    label: String,
    modifier: Modifier = Modifier,
    color: Color = EisenColors.MutedForeground,
    control: @Composable () -> Unit,
) {
    FlowRow(
        modifier.fillMaxWidth().heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = color)
        control()
    }
}
