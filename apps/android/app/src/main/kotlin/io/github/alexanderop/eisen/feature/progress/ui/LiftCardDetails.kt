package io.github.alexanderop.eisen.feature.progress.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.Equipment
import io.github.alexanderop.eisen.core.ui.*

private val TileShape = RoundedCornerShape(12.dp)

/**
 * The selected session of a lift card: its date, the big number, the change over the range and, for a
 * weight on a barbell, the bar loaded with one way to make it up. A plate machine gets the per-side row
 * without the bar. Dumbbells, stacks, bodyweight and unknown equipment get neither.
 */
@Composable
internal fun LiftHeadline(model: Model, card: ProgressCard, point: CardPoint, change: String?) {
    val session = point.lift
    val measure = session?.measure ?: liftMeasureOf(card.key) ?: Measure.LOAD
    val value = point.value
    val loadout = if (session != null && value != null) liftLoadout(session, value, model.settings.bar) else null
    var open by rememberSaveable(card.key) { mutableStateOf(false) }
    val tint = card.tint()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val stacked = largeText()
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) {},
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${point.label} · ${liftLabel(measure)}", color = EisenColors.MutedForeground, fontSize = 13.sp)
                if (value == null) {
                    Text(stringResource(R.string.shared_no_entry), style = MaterialTheme.typography.titleLarge)
                } else {
                    val (number, unit) = liftHeadline(measure, value, card.unit)
                    FlowRow(itemVerticalAlignment = Alignment.Bottom) {
                        Text(number, style = TabularNumbers, fontSize = if (stacked) 40.sp else if (number.length > 4) 38.sp else 48.sp, lineHeight = 54.sp,
                            fontWeight = FontWeight.ExtraBold, letterSpacing = (-1.8).sp)
                        if (unit.isNotEmpty()) Text(unit, Modifier.padding(start = 6.dp, bottom = 8.dp),
                            color = EisenColors.MutedForeground, fontSize = 20.sp, fontWeight = FontWeight.Medium)
                    }
                }
                if (change != null) ChangeBadge(change, tint, measure)
            }
            if (loadout != null && loadout.onBar && !stacked) {
                BarbellArt(loadout, Modifier.fillMaxWidth(.46f).height(146.dp))
            }
        }
        if (loadout != null && loadout.onBar && stacked) {
            BarbellArt(loadout, Modifier.align(Alignment.CenterHorizontally).size(168.dp, 150.dp))
        }
        if (loadout != null) PerSide(loadout, open) { open = !open }
    }
}

@Composable
private fun ChangeBadge(change: String, tint: Color, measure: Measure) {
    Row(Modifier.clip(RoundedCornerShape(8.dp)).background(tint.copy(alpha = .11f)).padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        if (change.startsWith("+")) Icon(if (measure == Measure.REPS) Icons.Up else Icons.Trend, null, Modifier.size(16.dp), tint = tint)
        Text(change, color = tint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** "Per side · 20 + 15 + 1.25 kg", opening to the sum that makes the weight. */
@Composable
private fun PerSide(loadout: LiftLoadout, open: Boolean, toggle: () -> Unit) {
    val motion = MaterialTheme.motionScheme
    Column {
        Row(Modifier.fillMaxWidth().clip(TileShape).background(EisenColors.Muted)
            .clickable(role = Role.Button, onClickLabel = if (open) "Hide the plate sum" else "Show the plate sum", onClick = toggle)
            .semantics { stateDescription = if (open) "Expanded" else "Collapsed" }
            .heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (loadout.remainder > 0) stringResource(R.string.ui_approx_per_side) else stringResource(R.string.ui_per_side), color = EisenColors.MutedForeground, fontSize = 13.sp)
            Text(loadout.perSideText, Modifier.weight(1f), textAlign = TextAlign.End, fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold, style = TabularNumbers)
            Icon(if (open) Icons.ChevronUp else Icons.ChevronDown, null, Modifier.size(16.dp))
        }
        AnimatedVisibility(open,
            enter = expandVertically(motion.defaultSpatialSpec()) + fadeIn(motion.defaultEffectsSpec()),
            exit = shrinkVertically(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec())) {
            Text(loadout.explanation, Modifier.padding(top = 10.dp, bottom = 6.dp),
                color = EisenColors.MutedForeground, fontSize = 13.sp)
        }
    }
}

/** Each logged set of the selected session and what they add up to. A set at its own weight shows that weight. */
@Composable
internal fun LiftSets(point: CardPoint) {
    val session = point.lift ?: return
    val perRow = if (largeText()) 2 else 3
    val weights = session.mixed || (session.equipment == Equipment.BODYWEIGHT && session.sets.any { it.load != null })
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (row in session.sets.chunked(perRow)) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (set in row) {
                    Column(Modifier.weight(1f).fillMaxHeight().clip(TileShape).background(EisenColors.Muted)
                        .semantics(mergeDescendants = true) {}.padding(horizontal = 10.dp, vertical = 9.dp)) {
                        Text("Set ${set.number}", color = EisenColors.MutedForeground, fontSize = 12.sp)
                        Text(set.countText(), style = TabularNumbers, fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold)
                        if (weights) Text(session.loadText(set.load), color = EisenColors.MutedForeground, fontSize = 12.sp)
                    }
                }
                repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Text(session.caption, Modifier.padding(top = 2.dp), color = EisenColors.MutedForeground, fontSize = 13.sp)
    }
}
