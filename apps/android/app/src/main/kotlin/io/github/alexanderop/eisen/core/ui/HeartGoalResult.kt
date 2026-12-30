package io.github.alexanderop.eisen.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.core.holdText

/**
 * How long the pulse was at its [goal]: a bar per round of [round] seconds, or one line where [held] is the whole timer.
 * [rest]: seconds of the breaks at [restGoal] or above it, and all of their seconds with a reading.
 */
@Composable
fun HeartGoalResult(goal: String?, round: Int, held: List<Int>, restGoal: Int?, rest: Pair<Int, Int>?) {
    if (goal == null || held.isEmpty()) return
    Surface(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(vertical = 8.dp), shape = MaterialTheme.shapes.medium, color = EisenColors.Card, contentColor = EisenColors.Foreground) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Total(stringResource(R.string.heart_goal_work_result, goal), holdText(held.sum()))
            if (held.size > 1) held.forEachIndexed { index, seconds ->
                val name = stringResource(R.string.heart_goal_round, index + 1)
                val time = stringResource(R.string.heart_goal_time_of, holdText(seconds), holdText(round))
                Row(
                    Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "$name, $time" },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("${index + 1}", style = numbers, fontWeight = FontWeight.Bold)
                    ProgressTrack(seconds.toFloat() / round.coerceAtLeast(1), color = EisenColors.Destructive, modifier = Modifier.weight(1f), height = 10.dp)
                    Text(time, style = numbers, color = EisenColors.MutedForeground)
                }
            }
            if (rest != null && restGoal != null) Total(
                stringResource(R.string.heart_goal_rest_result, restGoal),
                stringResource(R.string.heart_goal_time_of, holdText(rest.first), holdText(rest.second)),
            )
        }
    }
}

private val numbers: TextStyle
    @Composable get() = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")

@Composable
private fun Total(label: String, value: String) {
    FlowRow(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = EisenColors.MutedForeground)
        Text(value, style = numbers, fontWeight = FontWeight.Bold)
    }
}
