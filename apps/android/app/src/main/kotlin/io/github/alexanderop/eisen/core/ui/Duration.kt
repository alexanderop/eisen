package io.github.alexanderop.eisen.core.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.holdText

@Composable
internal fun WheelBox(header: String, modifier: Modifier, content: @Composable () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(EisenColors.Card)
            .border(1.dp, EisenColors.Border, RoundedCornerShape(14.dp))
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(header, color = EisenColors.MutedForeground, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        content()
    }
}

@Composable
internal fun DurationRow(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.(MutableState<String?>) -> Unit,
) {
    val editing = rememberSaveable { mutableStateOf<String?>(null) }
    Row(if (editing.value == null) modifier else Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)) { content(editing) }
}

@Composable
internal fun SecondsWheel(
    header: String,
    value: Int,
    choices: List<Int>,
    row: Dp,
    modifier: Modifier,
    editing: MutableState<String?>,
    off: String? = null,
    onChange: (Int) -> Unit,
) {
    if (editing.value != null) {
        if (editing.value == header) ExactDuration(header, value, choices, { editing.value = null }, onChange)
        return
    }
    WheelBox(header, modifier) {
        Wheel(
            labels = remember(choices) { choices.map { if (it == 0 && off != null) off else holdText(it) } },
            selected = choices.indexOf(value).coerceAtLeast(0),
            onSettle = { onChange(choices[it]) },
            label = header,
            spoken = { index -> spokenSeconds(choices[index], off) },
            rowHeight = row,
            onType = { editing.value = header },
        )
        TextButton(onClick = { editing.value = header }, contentPadding = PaddingValues(horizontal = 4.dp)) {
            Text("Edit ${header.lowercase()}")
        }
    }
}

internal fun spokenSeconds(seconds: Int, off: String?): String = when {
    seconds == 0 && off != null -> off
    seconds < 60 -> counted(seconds, "second")
    seconds % 60 == 0 -> counted(seconds / 60, "minute")
    else -> "${counted(seconds / 60, "minute")} ${counted(seconds % 60, "second")}"
}

/** Keep the typed value local until confirmation, even when the wheel edits a live setup. */
@Composable
internal fun ExactDuration(title: String, value: Int, choices: List<Int>, close: () -> Unit, change: (Int) -> Unit) {
    androidx.activity.compose.BackHandler(onBack = close)
    // Only the optional For Time cap includes zero. Its quick stops and new entries use whole minutes.
    val cap = 0 in choices
    val unit = if (cap) 60 else 1
    val label = if (cap) "Minutes" else "Seconds"
    val limits = if (cap) 1..(choices.last() / unit) else choices.first()..choices.last()
    val initial = value.takeIf { it > 0 && it % unit == 0 }?.let { (it / unit).toString() }.orEmpty()
    var input by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length)))
    }
    val seconds = input.text.toIntOrNull()?.takeIf { it in limits }?.times(unit)
    val focus = remember { FocusRequester() }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(
            value = input,
            onValueChange = { next ->
                if (next.text.length <= 4 && next.text.all { it in '0'..'9' }) input = next
            },
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
            label = { Text(label) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            isError = seconds == null && input.text.isNotEmpty(),
        )
        LaunchedEffect(Unit) { focus.requestFocus() }
        if (cap && value % unit != 0) Text("Current cap · ${holdText(value)}")
        Text(seconds?.let { spokenSeconds(it, null) } ?: "$label · ${limits.first}–${limits.last}")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (cap) TextButton(onClick = { change(0); close() }) { Text(stringResource(R.string.shared_off)) }
            TextButton(onClick = close) { Text(stringResource(R.string.shared_cancel)) }
            TextButton(enabled = seconds != null, onClick = { seconds?.let(change); close() }) { Text(stringResource(R.string.ui_set_duration)) }
        }
    }
}
