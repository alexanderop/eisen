package io.github.alexanderop.eisen.feature.food.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.food.*

@Composable
internal fun PatternPrompt(pattern: FoodPattern, open: () -> Unit, dismiss: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(14.dp)).background(EisenColors.Card),
        verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).clickable(role = Role.Button, onClick = open).padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            RowIcon(iconOf(pattern.food))
            Column(Modifier.weight(1f)) {
                Text("Schedule ${pattern.food.name}?", fontWeight = FontWeight.Bold)
                Text("Logged on ${pattern.days} of the last 28 days", color = EisenColors.MutedForeground, fontSize = 14.sp)
                Text("Review food patterns", color = EisenColors.Primary, fontWeight = FontWeight.SemiBold)
            }
        }
        IconButton(onClick = dismiss) { Icon(Icons.Close, "Dismiss food patterns", tint = EisenColors.MutedForeground) }
    }
}

@Composable
internal fun FoodPatternsSheet(patterns: List<FoodPattern>, full: Boolean, close: () -> Unit,
                               review: (String) -> Unit, schedules: () -> Unit) {
    FoodSheet("Food patterns", close) {
        Text("Last 28 days through yesterday · Manual logs only", color = EisenColors.MutedForeground)
        if (patterns.isEmpty()) {
            Text("No repeats yet", fontWeight = FontWeight.Bold)
            Text("Foods appear here after you log them on three different days. Scheduled entries don’t count.")
        }
        val (ready, other) = patterns.partition { it.schedule != null }
        if (ready.isNotEmpty()) {
            Eyebrow("Worth scheduling")
            Text("Similar portions around the same time on at least 3 of the last 4 matching weekdays. You choose what gets logged.",
                color = EisenColors.MutedForeground, fontSize = 14.sp)
            if (full) Text("Schedule limit reached. Manage your schedules to make room.")
            for (pattern in ready) {
                val draft = pattern.schedule ?: continue
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(EisenColors.Muted).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PatternName(pattern, "${amountText(draft.amount, pattern.food.unit)} · ${daysText(draft.weekdays)} · ${clockLabel(draft.minute)}")
                    val total = 4 * draft.weekdays.size
                    ProgressTrack(draft.matches.toFloat() / total, EisenColors.Primary)
                    Text("${draft.matches} of $total days matched this schedule", fontSize = 14.sp)
                    if (!full) SecondaryButton("Review schedule") { review(pattern.food.id) }
                }
            }
        }
        if (other.isNotEmpty()) {
            Eyebrow("Also logged often")
            for (pattern in other) {
                val existing = pattern.existing
                val status = when {
                    existing == null -> ""
                    existing.on -> " · Scheduled"
                    else -> " · Schedule paused"
                }
                PatternName(pattern, "${pattern.days} days$status")
            }
        }
        SecondaryButton("Manage schedules", schedules)
    }
}

@Composable
private fun PatternName(pattern: FoodPattern, detail: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        RowIcon(iconOf(pattern.food))
        Column(Modifier.weight(1f)) {
            Text(pattern.food.name, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text(detail, color = EisenColors.MutedForeground, fontSize = 14.sp)
        }
    }
}
