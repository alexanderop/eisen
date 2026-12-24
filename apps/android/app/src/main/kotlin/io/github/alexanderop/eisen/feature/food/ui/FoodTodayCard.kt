package io.github.alexanderop.eisen.feature.food.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.material3.LocalTextStyle
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import io.github.alexanderop.eisen.app.elm.todayRings
import io.github.alexanderop.eisen.core.ui.ProgressRing
import io.github.alexanderop.eisen.core.ui.ProgressTrack
import io.github.alexanderop.eisen.core.ui.TabularNumbers
import kotlin.math.roundToInt
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.foodToday
import io.github.alexanderop.eisen.app.elm.foodStreakText
import io.github.alexanderop.eisen.app.elm.kcalHeadline
import io.github.alexanderop.eisen.app.elm.kcalLine
import io.github.alexanderop.eisen.feature.food.macroText
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import io.github.alexanderop.eisen.core.ui.EisenCard
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.Eyebrow
import io.github.alexanderop.eisen.core.ui.pressShapes

/**
 * "Food today" on Home: the day's calories once, as a ring against the goal beside the same headline and kcal line as
 * the Food tab, the three macros as bars, and Scan and Add, one tap from logging. A tap on the card switches to the Food
 * tab. Below the workout, so "Start workout" stays on the first screen.
 */
@Composable
fun FoodTodayCard(model: Model, dispatch: (Msg) -> Unit, modifier: Modifier = Modifier) {
    val day = foodToday(model)
    val totals = day.totals
    val goal = day.goal
    val ring = todayRings(model).kcal
    EisenCard(modifier.fillMaxWidth(), onClick = { dispatch(Msg.Food.Open) }) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Eyebrow("Food today")
            if (day.entries.isEmpty() && goal.kcal == null && goal.protein == null && goal.carbs == null && goal.fat == null) {
                Text("Log your first meal to see calories and macros.", color = EisenColors.MutedForeground)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    // Without a goal there is nothing to fill: the number stands alone.
                    if ((goal.kcal ?: 0) > 0) {
                        // The lines beside it say the same in words, so TalkBack skips the ring.
                        ProgressRing(ring.fraction, if (ring.over) EisenColors.Warn else EisenColors.Primary, size = 72.dp, stroke = 8.dp, modifier = Modifier.clearAndSetSemantics {}) {
                            // A large font shrinks the number instead of pushing it out of the ring.
                            Text(
                                "${(ring.fraction * 100).roundToInt()}%",
                                Modifier.width(48.dp),
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 15.sp),
                            )
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(kcalHeadline(day), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = EisenColors.Foreground, modifier = Modifier.semantics { heading() })
                        Text(kcalLine(totals.kcal, goal.kcal), color = EisenColors.MutedForeground)
                        foodStreakText(model)?.let { StreakLine(it) }
                    }
                }
                Column(
                    // TalkBack reads the three as one sentence.
                    Modifier.clearAndSetSemantics {
                        contentDescription = "Protein ${macroText(totals.protein, goal.protein)}, carbs ${macroText(totals.carbs, goal.carbs)}, fat ${macroText(totals.fat, goal.fat)}"
                    },
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MacroRow("Protein", totals.protein, goal.protein)
                    MacroRow("Carbs", totals.carbs, goal.carbs)
                    MacroRow("Fat", totals.fat, goal.fat)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = { dispatch(Msg.Food.OpenScan) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shapes = pressShapes(14.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) { ButtonLabel("Scan") }
                Button(
                    onClick = { dispatch(Msg.Food.OpenAdd) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shapes = pressShapes(14.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) { ButtonLabel("+ Add food") }
            }
        }
    }
}

/** A macro of today: its name, "96 / 160 g" (or "96 g" without a goal), and with a goal a bar under them. */
@Composable
private fun MacroRow(label: String, eaten: Double, goal: Int?) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = EisenColors.MutedForeground, fontSize = 14.sp, modifier = Modifier.padding(end = 8.dp))
            Text(macroText(eaten, goal), fontSize = 14.sp, fontWeight = FontWeight.Bold, style = LocalTextStyle.current.merge(TabularNumbers))
        }
        if (goal != null && goal > 0) ProgressTrack((eaten / goal).toFloat(), EisenColors.Primary)
    }
}

/** A running streak on Home and the Food tab. */
@Composable
internal fun StreakLine(text: String) {
    // Not in the colour of the app: coloured text is something to tap.
    Text(text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = EisenColors.Foreground)
}
