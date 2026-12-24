package io.github.alexanderop.eisen.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics

@Composable
internal fun ReorderActivities(active: Boolean, toggle: () -> Unit) {
    TextButton(onClick = toggle) { Text(if (active) "Done reordering" else "Reorder activities") }
}

@Composable
internal fun ReorderRow(label: String, index: Int, count: Int, move: (Int, Int) -> Unit) {
    Column {
        Text("${index + 1}. $label", Modifier.semantics { customActions = moveActions(index, count, move) })
        FlowRow {
            TextButton(enabled = index > 0, onClick = { move(index, index - 1) }) { Text("Move up") }
            TextButton(enabled = index < count - 1, onClick = { move(index, index + 1) }) { Text("Move down") }
        }
    }
}
