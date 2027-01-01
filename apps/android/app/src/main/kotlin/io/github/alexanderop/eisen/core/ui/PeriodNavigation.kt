package io.github.alexanderop.eisen.core.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val shortDate = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)

internal fun weekLabel(monday: LocalDate, offset: Int): String {
    val sunday = monday.plusDays(6)
    val dates = monday.format(shortDate) + " – " +
        (if (monday.month == sunday.month) sunday.dayOfMonth.toString() else sunday.format(shortDate))
    return when (offset) {
        0 -> "This week · $dates"
        -1 -> "Last week · $dates"
        else -> "$dates, ${sunday.year}"
    }
}

@Composable
internal fun PeriodNavigation(
    period: String, label: String, nextEnabled: Boolean, shift: (Int) -> Unit,
    previousEnabled: Boolean = true, previousLabel: String = "Previous $period", nextLabel: String = "Next $period",
    center: (@Composable (String) -> Unit)? = null,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        ActionIcon(Icons.ChevronLeft, previousLabel, onClick = { shift(-1) }, enabled = previousEnabled)
        Box(Modifier.weight(1f).heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
            if (center != null) center(label)
            else Text(label, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge)
        }
        ActionIcon(Icons.ChevronRight, nextLabel, onClick = { shift(1) }, enabled = nextEnabled)
    }
}
