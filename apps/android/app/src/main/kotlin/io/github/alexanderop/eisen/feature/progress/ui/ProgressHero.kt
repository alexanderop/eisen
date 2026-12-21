package io.github.alexanderop.eisen.feature.progress.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.counted
import io.github.alexanderop.eisen.core.ui.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.random.Random

private val shortDate = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)
private val dayName = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)
private val Left = pathIcon("Previous", "m15 18-6-6 6-6")

@Composable
internal fun WeekPicker(week: ProgressWeek, offset: Int, change: (Int) -> Unit, choose: () -> Unit) {
    val monday = week.report.range.start
    val sunday = monday.plusDays(6)
    val dates = monday.format(shortDate) + " – " +
        (if (monday.month == sunday.month) sunday.dayOfMonth.toString() else sunday.format(shortDate))
    val label = when (offset) {
        0 -> "This week · $dates"
        -1 -> "Last week · $dates"
        else -> "$dates, ${sunday.year}"
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { change(offset - 1) }) { Icon(Left, "Previous week") }
        Row(Modifier.weight(1f).clickable(onClick = choose).heightIn(min = 48.dp),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            LeadingIcon(Icons.Calendar, EisenColors.MutedForeground)
            Text(label, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.labelLarge)
            Icon(Icons.ChevronDown, "Choose week", Modifier.size(19.dp))
        }
        IconButton(onClick = { change(offset + 1) }, enabled = offset < 0) { Icon(Icons.ChevronRight, "Next week") }
    }
}

@Composable
internal fun ProgressHero(model: Model, week: ProgressWeek, show: (String) -> Unit, pin: @Composable () -> Unit) {
    val today = planningToday(model)
    val goal = model.state.weeklyGoals.workouts
    val done = week.report.sessions
    val current = today in week.first..week.first + 6
    val next = week.scheduled.firstOrNull { !it.done && it.option != null && it.occurrence.entry.day >= today }
    val message = when {
        !current -> "${week.matched} of ${week.scheduled.size} planned visits complete".takeIf { week.scheduled.isNotEmpty() }
            ?: counted(week.report.activeDays, "active day")
        done >= goal -> "Weekly goal reached"
        next != null -> "${goal - done} left · ${next.option?.title} on ${LocalDate.ofEpochDay(next.occurrence.entry.day).format(dayName)}"
        else -> "${goal - done} left this week"
    }
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(0xff10171a))) {
        if (!current || done >= goal) Mountains(Modifier.matchParentSize(), current)
        else Box(Modifier.matchParentSize().background(Brush.linearGradient(listOf(Color(0xff232c23), Color(0xff151c1d)))))
        Column {
            Row(Modifier.fillMaxWidth().padding(end = 6.dp)) {
                Column(Modifier.weight(1f).clickable { show("goals") }.padding(start = 18.dp, end = 18.dp, top = 16.dp)) {
                    Text(if (current) "WEEKLY GOAL" else "WEEK IN REVIEW", fontSize = 11.sp,
                        fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp, color = Color(0xffd9e8e8))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                        Text("$done", fontSize = 32.sp, lineHeight = 39.sp, fontWeight = FontWeight.ExtraBold)
                        if (current) Text("/ $goal", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Text(if (current || done != 1) "sessions" else "session", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (current && done >= goal) LeadingIcon(Icons.Goal, EisenColors.Primary)
                        Text(message, Modifier.weight(1f, fill = false), fontSize = 14.sp)
                        Icon(Icons.ChevronRight, null, Modifier.size(17.dp))
                    }
                }
                pin()
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 9.dp, start = 2.dp, end = 2.dp)) {
                for (plan in week.plans) {
                    val day = LocalDate.ofEpochDay(plan.day)
                    val num = week.visits.count { it.day == plan.day }
                    val planned = plan.visits.any { !it.done && !it.occurrence.entry.skipped }
                    val now = plan.day == today
                    val desc = listOfNotNull(plan.label, if (now) "Today" else null, counted(num, "session"),
                        if (planned) (if (plan.day < today) "Missed visit" else "Planned") else null).joinToString(", ")
                    Column(Modifier.weight(1f).clickable { show("day:${plan.day}") }
                        .clearAndSetSemantics { contentDescription = desc }.padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(day.format(dayName).let { if (largeText()) it.take(1) else it }, fontSize = 12.sp,
                            color = if (now) EisenColors.Primary else Color(0xffc7cdd0))
                        val color = if (plan.day < today) EisenColors.Warn else EisenColors.Primary
                        Box((if (now) Modifier.border(1.5.dp, EisenColors.Primary, CircleShape) else Modifier)
                            .padding(3.dp).size(28.dp).then(if (planned) Modifier.border(1.dp, color, CircleShape) else Modifier)
                            .background(if (num > 0) EisenColors.Primary else Color(0x24ffffff), CircleShape),
                            contentAlignment = Alignment.Center) {
                            if (num > 0) Icon(Icons.Check, null, Modifier.size(17.dp), tint = EisenColors.OnPrimary)
                            else Text(day.dayOfMonth.toString(), fontSize = if (largeText()) 10.sp else 13.sp, lineHeight = if (largeText()) 12.sp else 16.sp,
                                maxLines = 1, color = if (planned) color else EisenColors.Foreground)
                        }
                    }
                }
            }
        }
    }
}

// The same mountain silhouette stays in place as the week changes. Only the sky warms on reaching the goal.
private fun ridge(seed: Int, trees: Int, vararg heights: Int): Path {
    val random = Random(seed)
    val path = Path().apply { moveTo(0f, 410f) }
    val forest = Path()
    for (x in 0..760 step 4) {
        val t = x / 760f * heights.lastIndex
        val i = t.toInt().coerceAtMost(heights.lastIndex - 1)
        val y = heights[i] + (heights[i + 1] - heights[i]) * (t - i) + random.nextInt(-5, 6)
        path.lineTo(x.toFloat(), y)
        if (trees > 0) {
            val h = random.nextInt(6, trees).toFloat()
            forest.moveTo(x - h / 5, y + 6)
            forest.lineTo(x.toFloat(), y - h)
            forest.lineTo(x + h / 5, y + 6)
            forest.close()
        }
    }
    path.lineTo(760f, 410f)
    path.close()
    path.addPath(forest)
    return path
}

@Composable
private fun Mountains(modifier: Modifier, warm: Boolean) {
    val hills = remember {
        listOf(ridge(1, 0, 170,120,190,160,119,172,140,165,106),
            ridge(2, 0, 170,190,224,160,193,142,201,153,180,123,147,81,135),
            ridge(3, 0, 117,157,166,214,177,200,224,172,139),
            ridge(4, 17, 162,192,231,247,254,217,180,154),
            ridge(5, 38, 122,207,250,265,231,195),
            ridge(6, 51, 197,233,246,291,265,244,218))
    }
    Canvas(modifier) {
        val sky = if (warm) listOf(Color(0xff393147), Color(0xffb66b59), Color(0xffffd282))
            else listOf(Color(0xff142d37), Color(0xff537d7c), Color(0xffcada9a))
        drawRect(Brush.verticalGradient(sky, endY = size.height * .64f))
        val sun = Offset(size.width * .74f, size.height * .25f)
        drawCircle(Brush.radialGradient(listOf(Color(0xc0fffbc8), Color.Transparent), sun, size.width * .27f), size.width * .27f, sun)
        drawCircle(Color(0xffffffcf), size.width * .057f, sun)
        val palette = listOf(if (warm) 0xffaa6960 else 0xff6d8980, if (warm) 0xff7c535a else 0xff476768,
            if (warm) 0xff583e4c else 0xff304f53, 0xff20393e, 0xff142a30, 0xff0e1d23)
        scale(size.width / 760f, size.height / 408f, Offset.Zero) {
            hills.forEachIndexed { index, path -> drawPath(path, Color(palette[index])) }
            for ((x,y) in listOf(434f to 93f, 463f to 70f, 495f to 91f)) {
                drawLine(Color(0xff1a3032), Offset(x - 8, y - 4), Offset(x, y), 2f)
                drawLine(Color(0xff1a3032), Offset(x, y), Offset(x + 8, y - 5), 2f)
            }
        }
        drawRect(Brush.horizontalGradient(0f to Color(0xd0081013), .45f to Color(0x88081013), .7f to Color.Transparent))
        drawRect(Brush.verticalGradient(.43f to Color.Transparent, .78f to Color(0xee10171a), 1f to Color(0xff10171a)))
    }
}
