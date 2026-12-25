package io.github.alexanderop.eisen.feature.food.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.BurnLearning
import io.github.alexanderop.eisen.app.elm.BurnQuality
import io.github.alexanderop.eisen.app.elm.BurnSum
import io.github.alexanderop.eisen.app.elm.CheckInView
import io.github.alexanderop.eisen.app.elm.STEADY_BURN_KCAL
import io.github.alexanderop.eisen.app.elm.TRY_MAX_KCAL
import io.github.alexanderop.eisen.app.elm.TRY_MIN_KCAL
import io.github.alexanderop.eisen.app.elm.TRY_STEP_KCAL
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.burnLearning
import io.github.alexanderop.eisen.app.elm.burnSum
import io.github.alexanderop.eisen.app.elm.burnTry
import io.github.alexanderop.eisen.app.elm.burnTryStart
import io.github.alexanderop.eisen.feature.food.Estimate
import io.github.alexanderop.eisen.app.elm.signedKcal
import io.github.alexanderop.eisen.app.elm.tryMaxChange
import io.github.alexanderop.eisen.core.WeightUnit
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.Eyebrow
import io.github.alexanderop.eisen.core.ui.pathIcon
import io.github.alexanderop.eisen.feature.food.FEW_WEIGH_INS
import io.github.alexanderop.eisen.feature.food.MIN_EXPENDITURE_DAYS
import io.github.alexanderop.eisen.feature.food.kcalText
import kotlin.math.roundToInt

/*
 * What the lifter burns, never as a number alone: the sum it comes from, what it rests on, what is missing while it
 * learns, and an explainer with two sliders to play with. Shared by History › Progress › Body and the weekly check-in.
 */

private val Check = pathIcon("Check", "M20 6 9 17l-5-5")
private val Alert = pathIcon("Alert", "M12 8v5", "M12 16.5v.01")
private val Chevron = pathIcon("ChevronDown", "m6 9 6 6 6-6")

/** What the body gave up: calm blue, told apart from the lime of what was eaten. */
private val BodyColor = EisenColors.Rest

/** What was stored: grey, nothing alarming. */
private val StoredColor = Color(0xFF4A5160)

/**
 * The sum as a bar and its three terms: what was eaten, what the body gave up (or stored), what was burnt. A loss draws
 * eaten + body = burnt; a gain draws burnt + stored = eaten, so the bar is always the larger of the two.
 */
@Composable
internal fun BurnBar(ate: Int, body: Int, kcal: Int, label: String) {
    Column(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = label }, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val stored = body < 0
        val part = kotlin.math.abs(body)
        val first = if (stored) kcal else ate
        Row(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp)), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Box(Modifier.weight(first.coerceAtLeast(1).toFloat()).height(14.dp).background(EisenColors.Primary))
            if (part >= STEADY_BURN_KCAL) Box(Modifier.weight(part.toFloat()).height(14.dp).background(if (stored) StoredColor else BodyColor))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Term(Modifier.weight(1f), "You ate", kcalText(ate), EisenColors.Primary)
            Term(
                Modifier.weight(1f),
                when {
                    body >= STEADY_BURN_KCAL -> "From your body"
                    body <= -STEADY_BURN_KCAL -> "Stored"
                    else -> "Weight held"
                },
                signedKcal(body),
                if (stored) StoredColor else BodyColor,
            )
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                Text("= You burn", color = EisenColors.MutedForeground, fontSize = 13.sp)
                Text(kcalText(kcal), fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        }
    }
}

@Composable
private fun Term(modifier: Modifier, label: String, value: String, swatch: Color) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(swatch))
            Text(label, color = EisenColors.MutedForeground, fontSize = 13.sp)
        }
        Text(value, fontWeight = FontWeight.Bold, fontSize = 18.sp)
    }
}

@Composable
private fun Chip(text: String, icon: Boolean = true, tint: Color = EisenColors.Foreground) {
    Row(
        Modifier.clip(CircleShape).background(EisenColors.Muted).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon) Icon(Check, null, Modifier.size(14.dp), tint = EisenColors.Primary)
        Text(text, fontSize = 13.sp, color = tint, fontWeight = if (icon) FontWeight.Normal else FontWeight.SemiBold)
    }
}

/** History › Progress › Body: what the lifter burns, ready or still learning, and the explainer under it. */
@Composable
internal fun BurnPanel(model: Model, burn: Estimate, note: String?) {
    val unit = model.state.settings.unit
    val start = burnTryStart(burn, unit)
    when (burn) {
        is Estimate.Ready -> BurnReady(burnSum(burn, unit), burn.kcal, note, start, unit)
        is Estimate.Learning -> BurnLearningView(burnLearning(model, burn), start, unit)
    }
}

/** History › Progress › Body: what the lifter burns, the sum it is, what it rests on, and the explainer. */
@Composable
private fun BurnReady(sum: BurnSum?, kcal: Int, note: String?, start: Pair<Int, Double>, unit: WeightUnit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(kcalText(kcal), fontSize = 44.sp, fontWeight = FontWeight.ExtraBold)
            Text("kcal a day", Modifier.padding(bottom = 8.dp), color = EisenColors.MutedForeground, fontSize = 16.sp)
        }
        if (sum != null) {
            BurnBar(sum.ate, sum.body, sum.kcal, sum.label)
            Text(sum.sentence, color = EisenColors.Foreground, fontSize = 15.sp, lineHeight = 22.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(sum.logged)
                Chip(sum.weighIns)
                Chip(sum.quality.label, icon = false, tint = if (sum.quality == BurnQuality.SOLID) EisenColors.Primary else EisenColors.Warn)
            }
        }
        note?.let { Text(it, color = EisenColors.MutedForeground, fontSize = 14.sp) }
        HowItWorks("How is this worked out?", start, unit)
    }
}

/** History › Progress › Body while the estimate learns: how far, the last days as a strip, and what is still missing. */
@Composable
private fun BurnLearningView(learning: BurnLearning, start: Pair<Int, Double>, unit: WeightUnit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Ring(learning.fraction, "${learning.days}/${learning.needed}", "${learning.days} of ${counted(learning.needed, "day")}")
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.ui_learning), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                Text(learning.left, color = EisenColors.Foreground, fontSize = 15.sp, lineHeight = 22.sp)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth()) {
                Text("Last ${counted(learning.recent.size, "day")}", Modifier.weight(1f), color = EisenColors.MutedForeground, fontSize = 13.sp)
                Text("yesterday", color = EisenColors.MutedForeground, fontSize = 13.sp)
            }
            val food = learning.recent.count { it.food }
            Row(
                Modifier.fillMaxWidth().clearAndSetSemantics {
                    contentDescription = "Food logged on $food of the last ${counted(learning.recent.size, "day")}, weighed on ${learning.weighIns}"
                },
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                for (day in learning.recent) {
                    Column(Modifier.weight(1f).height(26.dp).clip(RoundedCornerShape(4.dp)).background(if (day.food) EisenColors.Primary else EisenColors.Muted)) {
                        Box(Modifier.weight(1f))
                        if (day.weighed) Box(Modifier.fillMaxWidth().height(6.dp).background(BodyColor))
                    }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Legend(EisenColors.Primary, "Food logged")
                Legend(BodyColor, "Weighed")
                Legend(EisenColors.Muted, "Nothing")
            }
        }
        Todo(learning.days >= learning.needed, "Log food on ${counted(MIN_EXPENDITURE_DAYS, "day")}", learning.foodLine)
        Todo(learning.enoughWeights, "Weigh in $FEW_WEIGH_INS+ times", learning.weightLine)
        HowItWorks("Why does it need 2 weeks?", start, unit)
    }
}

@Composable
private fun Ring(fraction: Float, text: String, label: String) {
    val primary = EisenColors.Primary
    val track = EisenColors.Muted
    Box(Modifier.size(88.dp).clearAndSetSemantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(88.dp)) {
            val stroke = 10.dp.toPx()
            val inset = stroke / 2
            val arc = Size(size.width - stroke, size.height - stroke)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(stroke))
            drawArc(primary, -90f, 360f * fraction, false, Offset(inset, inset), arc, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Text(text, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun Legend(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Text(text, color = EisenColors.MutedForeground, fontSize = 13.sp)
    }
}

@Composable
private fun Todo(done: Boolean, title: String, detail: String) {
    Row(Modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(if (done) Check else Alert, null, Modifier.size(22.dp), tint = if (done) EisenColors.Primary else EisenColors.Warn)
        Column {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(detail, color = EisenColors.MutedForeground, fontSize = 15.sp)
        }
    }
}

/** A button that opens the explainer under it, and closes it again. */
@Composable
internal fun HowItWorks(title: String, start: Pair<Int, Double>, unit: WeightUnit) {
    var open by rememberSaveable { mutableStateOf(false) }
    OutlinedButton(
        onClick = { open = !open },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { stateDescription = if (open) "Expanded" else "Collapsed" },
    ) {
        Text(title, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
        Icon(Chevron, null, Modifier.size(20.dp))
    }
    if (open) BurnExplainer(start, unit)
}

/**
 * How what the lifter burns is worked out: two sliders (eaten a day, the trend over three weeks) and the sum they make,
 * then the three steps in words and what makes it more accurate. Nothing here is saved: it is a place to play.
 */
@Composable
internal fun BurnExplainer(start: Pair<Int, Double>, unit: WeightUnit) {
    var intake by rememberSaveable { mutableIntStateOf(start.first) }
    var change by rememberSaveable { mutableDoubleStateOf(start.second) }
    val shown = burnTry(intake, change, unit)
    val most = tryMaxChange(unit)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            "No watch guess. Eisen works it out from what you ate and what your weight did. If you eat 2,400 a day and your weight stays flat, you burn about 2,400.",
            color = EisenColors.Foreground, fontSize = 15.sp, lineHeight = 22.sp,
        )
        Eyebrow(stringResource(R.string.ui_try_it))
        SliderRow("Eaten a day, on average", "${kcalText(shown.intake)} kcal") {
            Slider(
                value = shown.intake.toFloat(),
                onValueChange = { intake = (it / TRY_STEP_KCAL).roundToInt() * TRY_STEP_KCAL },
                valueRange = TRY_MIN_KCAL.toFloat()..TRY_MAX_KCAL.toFloat(),
                steps = (TRY_MAX_KCAL - TRY_MIN_KCAL) / TRY_STEP_KCAL - 1,
                colors = sliderColors(),
                modifier = Modifier.semantics { contentDescription = "Eaten a day" },
            )
        }
        SliderRow("Weight trend over 3 weeks", shown.changeText) {
            Slider(
                value = shown.change.toFloat(),
                onValueChange = { change = (it * 10).roundToInt() / 10.0 },
                valueRange = (-most).toFloat()..most.toFloat(),
                steps = (most * 20).roundToInt() - 1,
                colors = sliderColors(),
                modifier = Modifier.semantics { contentDescription = "Weight trend over 3 weeks" },
            )
        }
        BurnBar(shown.intake, shown.body, shown.kcal, "You burn ${kcalText(shown.kcal)} kcal a day")
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(EisenColors.Muted).padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Text(stringResource(R.string.ui_you_burn), color = EisenColors.MutedForeground, fontSize = 13.sp)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(kcalText(shown.kcal), fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
                Text("kcal a day", Modifier.padding(bottom = 6.dp), color = EisenColors.MutedForeground)
            }
            Text(shown.sentence, color = EisenColors.Foreground, fontSize = 14.sp, lineHeight = 20.sp)
        }
        Eyebrow(stringResource(R.string.ui_three_steps))
        Step(1, "Average what you ate", "Last 21 days, up to yesterday. Days with nothing logged are skipped, not counted as zero.")
        Step(2, "Smooth out your weight", "Water and salt make the scale jump. The trend line above ignores the jumps.")
        Step(3, "Turn kilos into calories", "1 kg of body weight is about 7,700 kcal. Losing weight means your body paid the difference; gaining means you stored the extra.")
        Column(Modifier.semantics(mergeDescendants = true) {}) {
            Text(stringResource(R.string.ui_make_it_more_accurate), fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.semantics { heading() })
            Text(
                "Log whole days or nothing. A half-logged day makes your burn look too low. Weigh in most mornings, before breakfast.",
                color = EisenColors.MutedForeground, fontSize = 14.sp, lineHeight = 20.sp,
            )
        }
    }
}

@Composable
private fun sliderColors() = SliderDefaults.colors(
    thumbColor = EisenColors.Primary,
    activeTrackColor = EisenColors.Primary,
    inactiveTrackColor = EisenColors.Border,
    activeTickColor = Color.Transparent,
    inactiveTickColor = Color.Transparent,
)

@Composable
private fun SliderRow(label: String, value: String, slider: @Composable () -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth()) {
            Text(label, Modifier.weight(1f), fontSize = 15.sp)
            Text(value, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
        slider()
    }
}

@Composable
private fun Step(number: Int, title: String, text: String) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(28.dp).clip(CircleShape).background(EisenColors.Primary), contentAlignment = Alignment.Center) {
            Text("$number", color = EisenColors.OnPrimary, fontWeight = FontWeight.ExtraBold)
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold)
            Text(text, color = EisenColors.MutedForeground, fontSize = 14.sp, lineHeight = 20.sp)
        }
    }
}

/** The check-in's middle: last week and now, why the number moved (or the sum, the first time), and the new target. */
@Composable
internal fun CheckInBody(view: CheckInView, start: Pair<Int, Double>, unit: WeightUnit) {
    Text(view.headline, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
    val before = view.before
    if (before != null) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tile(Modifier.weight(1f), "Last week", before, false)
            Tile(Modifier.weight(1f), "Now", view.now, true)
        }
    }
    if (view.why.isNotEmpty()) {
        Column {
            Text(stringResource(R.string.ui_why_it_changed), fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.padding(bottom = 4.dp))
            for (row in view.why) {
                HorizontalDivider(color = EisenColors.Border)
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 10.dp).semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(row.title, fontSize = 15.sp)
                        Text(row.detail, color = EisenColors.MutedForeground, fontSize = 13.sp)
                    }
                    Text(row.change, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        }
    }
    view.sum?.let { sum ->
        BurnBar(sum.ate, sum.body, sum.kcal, sum.label)
        Text(sum.sentence, fontSize = 14.sp, lineHeight = 20.sp)
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(EisenColors.Muted).padding(horizontal = 16.dp, vertical = 14.dp)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(view.paceTitle, color = EisenColors.MutedForeground, fontSize = 13.sp)
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            view.was?.let {
                Text(it, Modifier.padding(bottom = 4.dp), color = EisenColors.MutedForeground, fontSize = 17.sp, textDecoration = TextDecoration.LineThrough)
                Text("→", Modifier.padding(bottom = 4.dp), color = EisenColors.MutedForeground, fontSize = 17.sp)
            }
            Text(view.target, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
            Text("kcal a day", Modifier.padding(bottom = 4.dp), color = EisenColors.MutedForeground)
        }
        Text(view.math, color = EisenColors.MutedForeground, fontSize = 13.sp)
    }
    HowItWorks("How your burn is worked out", start, unit)
}

@Composable
private fun Tile(modifier: Modifier, label: String, value: String, now: Boolean) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier.clip(shape).background(EisenColors.Muted)
            .then(if (now) Modifier.border(2.dp, EisenColors.Primary, shape) else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .semantics(mergeDescendants = true) {},
    ) {
        Text(label, color = EisenColors.MutedForeground, fontSize = 13.sp)
        Text(value, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
    }
}
