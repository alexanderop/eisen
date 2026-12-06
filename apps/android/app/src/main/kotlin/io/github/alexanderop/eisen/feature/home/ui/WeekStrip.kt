package io.github.alexanderop.eisen.feature.home.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.Tab
import io.github.alexanderop.eisen.app.elm.WEEK_GOAL
import io.github.alexanderop.eisen.app.elm.TrainingDay
import io.github.alexanderop.eisen.app.elm.todayRings
import io.github.alexanderop.eisen.app.elm.trainingStats
import io.github.alexanderop.eisen.app.elm.trainingDays
import io.github.alexanderop.eisen.core.ui.EisenCard
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.Eyebrow
import io.github.alexanderop.eisen.core.ui.TabularNumbers

/**
 * The top of Today: the last seven days as dots, filled where something was trained, and how many of the week's three
 * workouts are done. Slim, so the workout below it leads the page. A tap opens Progress.
 */
@Composable
fun WeekStrip(model: Model, dispatch: (Msg) -> Unit) {
    val week = todayRings(model).week
    val days = trainingDays(model)
    // Before the first training there is no count to show, only where it will go.
    val started = trainingStats(model.state, model.now) != null
    EisenCard(Modifier.fillMaxWidth(), onClick = { dispatch(Msg.Nav.SelectTab(Tab.HISTORY)) }) {
        Column(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp).clearAndSetSemantics { contentDescription = week.description },
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
                Eyebrow("Last 7 days", Modifier.padding(end = 8.dp))
                if (started) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            week.value,
                            color = if (week.fraction >= 1f) EisenColors.Primary else EisenColors.Foreground,
                            fontWeight = FontWeight.ExtraBold,
                            style = LocalTextStyle.current.merge(TabularNumbers),
                        )
                        Text("workouts", color = EisenColors.MutedForeground, fontSize = 13.sp)
                    }
                } else {
                    Text("$WEEK_GOAL a week fills it", color = EisenColors.MutedForeground, fontSize = 13.sp)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                days.forEach { Day(it) }
            }
        }
    }
}

@Composable
private fun Day(day: TrainingDay) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val dot = Modifier.size(22.dp).clip(CircleShape).background(if (day.trained) EisenColors.Primary else EisenColors.Muted)
        // Today has a rim, trained or not yet.
        Box(if (day.today) dot.border(2.dp, EisenColors.Foreground, CircleShape) else dot)
        Text(
            day.letter,
            color = if (day.today) EisenColors.Foreground else EisenColors.MutedForeground,
            fontSize = 12.sp,
            fontWeight = if (day.today) FontWeight.Bold else FontWeight.Normal,
        )
    }
}
