package io.github.alexanderop.eisen.feature.food.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.NudgeLevel
import io.github.alexanderop.eisen.app.elm.PlanDayState
import io.github.alexanderop.eisen.app.elm.PlanFix
import io.github.alexanderop.eisen.app.elm.PlanMismatch
import io.github.alexanderop.eisen.app.elm.WeekPlan
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.Eyebrow
import io.github.alexanderop.eisen.core.ui.pathIcon
import io.github.alexanderop.eisen.feature.food.kcalText

/*
 * Staying on plan, on the Food tab: a card when the calorie goal points the other way of the weight goal, and the week
 * held against the plan, with a word that gets firmer the more days go off plan. Amber at most, never red.
 */

private val AlertCircle = pathIcon("AlertCircle", "M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18", "M12 8v5", "M12 16.5v.01")

private val Amber = EisenColors.Warn
private val AmberGround = Color(0xFF211B0C)
private val AmberEdge = Color(0xFF5A4512)
private val GoodGround = Color(0xFF1F2A0A)
private val GoodEdge = Color(0xFF3A4610)

@Composable
private fun PlanCard(ground: Color, edge: Color, content: @Composable () -> Unit) {
    OutlinedCard(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = ground, contentColor = EisenColors.Foreground),
        border = BorderStroke(1.dp, edge),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
    }
}

/** The plan does not add up: what eating the goal does, a scale of plan, burn and goal, and the three ways out. */
@Composable
internal fun PlanMismatchCard(mismatch: PlanMismatch, dispatch: (Msg) -> Unit) {
    PlanCard(EisenColors.Card, AmberEdge) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(AlertCircle, null, Modifier.size(22.dp), tint = Amber)
            Text(mismatch.title, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
        }
        Text(mismatch.text, fontSize = 15.sp, lineHeight = 22.sp)
        Scale(mismatch)
        PrimaryButton(mismatch.fixLabel + if (mismatch.xp > 0) " · +${mismatch.xp} XP" else "") { dispatch(Msg.Food.FixPlan(PlanFix.SWITCH)) }
        mismatch.slowerLabel?.let { label ->
            OutlinedButton(onClick = { dispatch(Msg.Food.FixPlan(PlanFix.SLOWER)) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(label, textAlign = TextAlign.Center)
            }
        }
        TextButton(onClick = { dispatch(Msg.Food.FixPlan(PlanFix.FLIP)) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(mismatch.flipLabel, color = EisenColors.MutedForeground, textAlign = TextAlign.Center)
        }
    }
}

/** Plan, burn and the goal of now on one line, so the gap between them can be seen. */
@Composable
private fun Scale(mismatch: PlanMismatch) {
    val marks = listOf(Triple("Plan", mismatch.fix, EisenColors.Primary), Triple("Burn", mismatch.burn, EisenColors.MutedForeground), Triple("Your goal", mismatch.goal, Amber))
        .sortedBy { it.second }
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics {
            contentDescription = "Plan ${kcalText(mismatch.fix)}, burn ${kcalText(mismatch.burn)}, your goal ${kcalText(mismatch.goal)} kcal"
        },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for ((label, kcal, color) in marks) {
            Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(EisenColors.Muted).padding(horizontal = 10.dp, vertical = 8.dp)) {
                Text(label.uppercase(), color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                Text(kcalText(kcal), fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

/** This week against the plan: the word for it, a bar a day against the plan line, and what the week is on course for. */
@Composable
internal fun WeekPlanCard(week: WeekPlan, dispatch: (Msg) -> Unit) {
    val nudge = week.nudge
    val (ground, edge, tint) = when (nudge?.level) {
        NudgeLevel.GOOD -> Triple(GoodGround, GoodEdge, EisenColors.Primary)
        NudgeLevel.FIRM, NudgeLevel.PICKY -> Triple(AmberGround, AmberEdge, Amber)
        NudgeLevel.CALM, null -> Triple(EisenColors.Card, EisenColors.Border, EisenColors.MutedForeground)
    }
    PlanCard(ground, edge) {
        if (nudge != null) {
            Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Eyebrow(nudge.eyebrow, color = tint)
                Text(nudge.title, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 24.sp)
                Text(nudge.text, fontSize = 15.sp, lineHeight = 22.sp)
            }
            if (nudge.changePlan) {
                OutlinedButton(
                    onClick = { dispatch(Msg.Food.OpenGoal) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    border = BorderStroke(1.dp, Amber),
                ) { Text(stringResource(R.string.ui_make_a_plan_that_fits), color = Amber, fontWeight = FontWeight.Bold) }
            }
        } else {
            Eyebrow(stringResource(R.string.shared_this_week))
        }
        WeekBars(week)
        val planned = week.planned
        val course = week.onCourse
        if (planned != null && course != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Tile(Modifier.weight(1f), "Planned this week", planned, EisenColors.Foreground)
                Tile(Modifier.weight(1f), "On course for", course, if (week.onTrack) EisenColors.Primary else Amber)
            }
        }
    }
}

@Composable
private fun WeekBars(week: WeekPlan) {
    val top = maxOf(week.days.maxOf { it.goal ?: 0 } * 3 / 2, week.days.maxOf { it.eaten ?: 0 }, 1)
    val height = 110.dp
    Column(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = week.label }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.fillMaxWidth().height(height)) {
            Row(Modifier.fillMaxWidth().height(height), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
                for (day in week.days) {
                    val share = ((day.eaten ?: 0).toFloat() / top).coerceIn(0f, 1f)
                    val color = when (day.state) {
                        PlanDayState.ON -> EisenColors.Primary
                        PlanDayState.OFF -> Amber
                        PlanDayState.TODAY -> Color(0xFF5A6A1E)
                        PlanDayState.OPEN, PlanDayState.TO_COME -> EisenColors.Border
                    }
                    Box(
                        Modifier.weight(1f).height(if (share > 0f) height * share else 4.dp)
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 3.dp, bottomEnd = 3.dp)).background(color),
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (day in week.days) {
                    val line = (day.goal ?: 0).toFloat() / top
                    Box(Modifier.weight(1f).padding(top = height * (1f - line)).height(2.dp)
                        .background(if (day.goal == null) Color.Transparent else EisenColors.MutedForeground.copy(alpha = 0.6f)))
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (day in week.days) {
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(day.label, color = EisenColors.MutedForeground, fontSize = 12.sp)
                    val mark = when (day.state) {
                        PlanDayState.ON -> "✓"
                        PlanDayState.OFF -> kcalText(day.excess)
                        PlanDayState.TODAY -> "today"
                        PlanDayState.OPEN, PlanDayState.TO_COME -> ""
                    }
                    Text(
                        mark, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                        color = if (day.state == PlanDayState.OFF) Amber else if (day.state == PlanDayState.ON) EisenColors.Primary else EisenColors.MutedForeground,
                    )
                }
            }
        }
    }
}

@Composable
private fun Tile(modifier: Modifier, label: String, value: String, color: Color) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(EisenColors.Muted).padding(horizontal = 14.dp, vertical = 12.dp).semantics(mergeDescendants = true) {}) {
        Text(label, color = EisenColors.MutedForeground, fontSize = 13.sp)
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = color)
    }
}
