package io.github.alexanderop.eisen.core.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import android.text.format.DateFormat
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Date
import java.util.TimeZone

/** A wall-clock minute has no date or zone. Format it without applying a second local offset. */
@Composable
internal fun rememberClockFormat(): (Int) -> String {
    val context = LocalContext.current
    return remember(LocalConfiguration.current, DateFormat.is24HourFormat(context)) {
        val format = DateFormat.getTimeFormat(context).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val display: (Int) -> String = { minute -> format.format(Date(minute * 60_000L)) }
        display
    }
}

@Composable
internal fun clockLabel(minute: Int) = rememberClockFormat()(minute)

/** Shared time button face, also usable when the parent must cover a whole screen while its dialog is open. */
@Composable
internal fun TimeTrigger(minute: Int?, compact: Boolean = false, onClick: () -> Unit) {
    if (minute == null) {
        TextButton(onClick = onClick) { Text(stringResource(R.string.shared_set_a_time)) }
    } else if (compact) {
        val shown = clockLabel(minute)
        TextButton(onClick = onClick, modifier = Modifier.heightIn(min = 48.dp)
            .semantics { contentDescription = "Time $shown" }) { Text("Time · $shown") }
    } else {
        val shown = clockLabel(minute)
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.heightIn(min = 56.dp).semantics { contentDescription = "Time $shown" },
        ) {
            Box(Modifier.padding(horizontal = 18.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
                Text(shown, fontSize = 32.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** The suggested time is only a starting point. Dismissing an unset time leaves it unset. */
@Composable
internal fun TimeButton(minute: Int?, suggestion: Int = 18 * 60, onChange: (Int) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    TimeTrigger(minute) { picking = true }
    if (picking) {
        TimeDialog(minute ?: suggestion, dismiss = { picking = false }) {
            picking = false
            onChange(it)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimeDialog(initial: Int, dismiss: () -> Unit, clear: (() -> Unit)? = null, title: String? = null, confirm: (Int) -> Unit) {
    val state = rememberTimePickerState(initial / 60, initial % 60, DateFormat.is24HourFormat(LocalContext.current))
    val compact = LocalConfiguration.current.screenHeightDp < 600 || largeText()
    var typing by rememberSaveable { mutableStateOf(compact) }
    BasicAlertDialog(onDismissRequest = dismiss) {
        Surface(shape = RoundedCornerShape(28.dp), color = EisenColors.Card) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(title ?: stringResource(R.string.ui_select_time), Modifier.fillMaxWidth().padding(start = 12.dp), style = MaterialTheme.typography.titleLarge)
                if (clear != null) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (hour in listOf(8, 10, 12, 16, 18, 19)) {
                            TextButton(onClick = { confirm(hour * 60) }) { Text(clockLabel(hour * 60)) }
                        }
                        TextButton(onClick = clear) { Text(stringResource(R.string.ui_any_time)) }
                    }
                }
                val colors = TimePickerDefaults.colors(
                    clockDialColor = EisenColors.Muted,
                    timeSelectorContainerColor = EisenColors.Muted,
                    periodSelectorContainerColor = EisenColors.Muted,
                )
                if (typing) TimeInput(state)
                else TimePicker(state, colors = colors, layoutType = TimePickerLayoutType.Vertical)
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    TextButton(onClick = { typing = !typing }) { Text(if (typing) stringResource(R.string.ui_clock) else stringResource(R.string.ui_keyboard)) }
                    TextButton(onClick = dismiss) { Text(stringResource(R.string.shared_cancel)) }
                    TextButton(onClick = { confirm(state.hour * 60 + state.minute) }) { Text(stringResource(R.string.ui_set_time)) }
                }
            }
        }
    }
}

/** A shortcut is itself a confirmation. The caller owns persistence or the enclosing draft. */
@Composable
internal fun VisitTimeDialog(minute: Int?, dismiss: () -> Unit, choose: (Int?) -> Unit) {
    TimeDialog(minute ?: 18 * 60, dismiss, clear = { choose(null) }) { choose(it) }
}
