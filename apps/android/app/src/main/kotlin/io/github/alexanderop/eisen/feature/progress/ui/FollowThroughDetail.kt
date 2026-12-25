package io.github.alexanderop.eisen.feature.progress.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.ui.*
import java.time.LocalDate
import kotlin.math.roundToInt

private val VisitStatus.tint get() = when (this) {
    VisitStatus.COMPLETED -> Sky
    VisitStatus.MISSED -> EisenColors.Warn
    VisitStatus.EXTRA -> Mint
    VisitStatus.SKIPPED, VisitStatus.PENDING -> EisenColors.MutedForeground
}

/** A shape per status, so the calendar reads without its colours. */
@Composable
private fun VisitMark(status: VisitStatus, modifier: Modifier = Modifier.size(12.dp)) {
    val color = status.tint
    Canvas(modifier) {
        val line = 2.dp.toPx()
        when (status) {
            VisitStatus.COMPLETED -> drawCircle(color)
            VisitStatus.MISSED, VisitStatus.PENDING -> drawCircle(color, size.minDimension / 2 - line / 2, style = Stroke(line))
            VisitStatus.EXTRA -> drawPath(Path().apply {
                moveTo(size.width / 2, 0f)
                lineTo(size.width, size.height / 2)
                lineTo(size.width / 2, size.height)
                lineTo(0f, size.height / 2)
                close()
            }, color)
            VisitStatus.SKIPPED -> drawLine(color, Offset(line, size.height / 2), Offset(size.width - line, size.height / 2), line, StrokeCap.Round)
        }
    }
}

@Composable
internal fun FollowThroughDetail(insight: FollowThrough) {
    var earlier by rememberSaveable { mutableStateOf(false) }
    ChoiceGroup(listOf(false, true), earlier, { if (it) "Previous 28" else "Last 28 days" }, { earlier = it },
        description = { if (it) "Previous 28 days" else "Last 28 days" })
    val period = if (earlier) insight.previous else insight.current
    val fraction = period.fraction
    if (fraction == null) EmptyPanel(stringResource(R.string.ui_no_visits_due), if (earlier) "Nothing was planned for ${period.label}."
        else "Planned visits count here once their day has passed or you complete them.")
    else {
        val percent = "${(fraction * 100).roundToInt()}%"
        Headline(period.label, period.result, "planned visits", badge = "$percent followed", tint = Sky)
        ProgressTrack(fraction, Sky, height = 9.dp)
    }
    if (!earlier && fraction != null) {
        insight.comparison?.let { Text("$it · ${insight.previous.result}", style = MaterialTheme.typography.bodyMedium) }
            ?: Caption("No visits were due in the previous 28 days. A comparison starts once your plan covers them.")
    }
    if (period.visits.isEmpty()) return
    VisitCalendar(period, today = insight.current.last)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (status in VisitStatus.entries) {
            val count = period.count(status)
            // The three the score is about stay in view at zero.
            if (count == 0 && status > VisitStatus.EXTRA) continue
            Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VisitMark(status)
                Text("${status.label} · $count", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    InsightSection("Visits")
    Column {
        for ((i, visit) in period.visits.asReversed().withIndex()) {
            if (i > 0) HorizontalDivider(color = EisenColors.Border)
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(vertical = 8.dp).semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                VisitMark(visit.status)
                Column(Modifier.weight(1f)) {
                    Text(visit.name, fontWeight = FontWeight.SemiBold)
                    Caption(visit.label)
                    if (largeText()) Text(visit.status.label, color = visit.status.tint)
                }
                if (!largeText()) Text(visit.status.label, color = visit.status.tint, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** The 28 days under their weekdays. The rows below say the same in words, so the grid has one short description. */
@Composable
private fun VisitCalendar(period: FollowPeriod, today: Long) {
    val byDay = period.visits.groupBy { it.day }
    val lead = LocalDate.ofEpochDay(period.first).dayOfWeek.value - 1
    val cells = List<Long?>(lead) { null } + (period.first..period.last)
    val said = "${period.label}. ${counted(period.completedVisits, "visit")} completed, ${period.missed} missed, ${period.extra} extra."
    Column(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = said }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (label in "MTWTFSS") Text(label.toString(), Modifier.weight(1f), textAlign = TextAlign.Center,
                color = EisenColors.MutedForeground, style = MaterialTheme.typography.labelMedium)
        }
        for (week in cells.chunked(7)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (slot in 0 until 7) {
                val day = week.getOrNull(slot)
                if (day == null) {
                    Spacer(Modifier.weight(1f))
                    continue
                }
                val shape = RoundedCornerShape(8.dp)
                val visits = byDay[day].orEmpty()
                Column(
                    Modifier.weight(1f).heightIn(min = 44.dp).clip(shape)
                        .background(if (visits.isEmpty()) Color.Transparent else EisenColors.Muted)
                        .then(if (day == today) Modifier.border(2.dp, EisenColors.Foreground, shape) else Modifier)
                        .padding(vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(LocalDate.ofEpochDay(day).dayOfMonth.toString(), style = MaterialTheme.typography.labelMedium,
                        color = if (visits.isEmpty()) EisenColors.MutedForeground else EisenColors.Foreground)
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        for (visit in visits.take(3)) VisitMark(visit.status, Modifier.size(9.dp))
                    }
                }
            }
        }
    }
}
