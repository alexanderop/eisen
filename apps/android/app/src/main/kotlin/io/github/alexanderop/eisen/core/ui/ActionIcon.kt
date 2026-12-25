package io.github.alexanderop.eisen.core.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/**
 * An action shown as a picture alone. TalkBack reads [label] and a long press shows it, so nobody has to guess.
 * DESIGN.md#icons-and-labels says when an action may go without its word.
 *
 * [modifier] places the control, [button] sizes and describes the button itself, [glyph] changes the picture.
 * A [container] colour fills the button. A handle that is dragged turns [tooltip] off, as a held finger moves it.
 */
@Composable
fun ActionIcon(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    button: Modifier = Modifier,
    glyph: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = Color.Unspecified,
    container: Color = Color.Unspecified,
    shape: Shape = CircleShape,
    tooltip: Boolean = true,
) {
    Named(label, modifier, tooltip) {
        val picture = @Composable { Icon(icon, label, glyph, tint = tint.takeOrElse { LocalContentColor.current }) }
        if (container.isSpecified) {
            FilledIconButton(onClick, button, enabled, shape,
                IconButtonDefaults.filledIconButtonColors(containerColor = container, contentColor = tint), content = picture)
        } else IconButton(onClick, button, enabled, content = picture)
    }
}

/** The trophy beside a lift or a timer in a dense row, where the word would push out its name. */
@Composable
internal fun RecordMark() {
    Named("Record") { Icon(Icons.Trophy, stringResource(R.string.ui_record), Modifier.size(18.dp), tint = EisenColors.Achievement) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Named(label: String, modifier: Modifier = Modifier, tooltip: Boolean = true, content: @Composable () -> Unit) {
    // TooltipBox applies its modifier inside its own layout, where an align() has no effect.
    Box(modifier) {
        if (tooltip) TooltipBox(
            positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
            tooltip = { PlainTooltip { Text(label) } },
            state = rememberTooltipState(),
            content = content,
        ) else content()
    }
}
