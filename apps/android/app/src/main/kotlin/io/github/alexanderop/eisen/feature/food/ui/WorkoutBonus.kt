package io.github.alexanderop.eisen.feature.food.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.food.dayTitle
import io.github.alexanderop.eisen.feature.food.kcalText

private val Bolt = pathIcon("Workout bonus", "M13 2 3 14h8l-1 8 11-13h-9z")

private fun bonusText(kcal: Int) = "+${kcalText(kcal)} kcal workout bonus"

/** Reopen the same log from the recap, History or the day's breakdown. */
@Composable
internal fun WorkoutCaloriesAction(model: Model, session: CalorieSession, dispatch: (Msg) -> Unit, recap: Boolean = false) {
    val log = calorieLog(model, session) ?: return
    val earned = log.bonus
    var reveal by remember(earned) { mutableStateOf(!recap || earned == 0) }
    if (!reveal) LaunchedEffect(earned) { reveal = true }
    val amount by animateIntAsState(if (reveal) earned else 0, MaterialTheme.motionScheme.slowEffectsSpec(), label = "Workout bonus")
    EditCalories(model, log, dispatch) {
        Icon(Bolt, null, Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(when {
            log.kcal == null -> "Log calories burned"
            earned > 0 -> bonusText(amount)
            else -> "${kcalText(log.kcal)} active kcal · Log only"
        }, Modifier.weight(1f), fontWeight = FontWeight.Bold)
        if (log.kcal != null) Icon(Icons.Pencil, stringResource(R.string.ui_edit_calories), Modifier.size(18.dp))
        else Icon(Icons.ChevronRight, null, Modifier.size(18.dp))
    }
}

@Composable
internal fun WorkoutBonus(model: Model, day: FoodDay, dispatch: (Msg) -> Unit) {
    val goal = day.goal.kcal ?: return
    if (day.bonus == 0) return
    var expanded by rememberSaveable(day.day) { mutableStateOf(false) }
    TextButton(onClick = { expanded = !expanded }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Icon(Bolt, null, Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(bonusText(day.bonus), Modifier.weight(1f), fontWeight = FontWeight.Bold)
        Icon(if (expanded) Icons.ChevronUp else Icons.ChevronDown, if (expanded) "Hide breakdown" else "Show breakdown")
    }
    if (expanded) {
        EisenCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GoalLine("Base goal", goal - day.bonus)
                for (log in bonusLogs(model, day.day)) key(log.session) {
                    EditCalories(model, log, dispatch) {
                        Text(log.title, Modifier.weight(1f))
                        Text("+${kcalText(log.bonus)} kcal")
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Pencil, stringResource(R.string.ui_edit_calories), Modifier.size(16.dp))
                    }
                }
                HorizontalDivider(color = EisenColors.Border)
                GoalLine(if (day.day == today(model)) "Today’s goal" else "Day’s goal", goal)
            }
        }
    }
}

@Composable
private fun GoalLine(title: String, kcal: Int) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(title, color = EisenColors.MutedForeground)
        Text("${kcalText(kcal)} kcal", fontWeight = FontWeight.Bold)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditCalories(model: Model, log: CalorieLog, dispatch: (Msg) -> Unit, label: @Composable RowScope.() -> Unit) {
    var open by rememberSaveable(log.session) { mutableStateOf(false) }
    TextButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), content = label)
    if (!open) return
    val isToday = log.day == today(model)
    var input by rememberSaveable { mutableStateOf(log.kcal?.toString().orEmpty()) }
    var add by rememberSaveable { mutableStateOf(log.addToGoal) }
    val kcal = input.takeIf { it.all(Char::isDigit) }?.toIntOrNull()?.takeIf { it in 1..MAX_ACTIVE_KCAL }
    val invalid = input.isNotEmpty() && kcal == null
    fun save(value: Int?) {
        open = false
        dispatch(Msg.Activities.SetCalories(log.session, value, add))
    }
    ModalBottomSheet(onDismissRequest = { open = false }, sheetState = rememberFullSheetState(),
        containerColor = EisenColors.Card, contentColor = EisenColors.Foreground) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.ui_calories_burned), style = MaterialTheme.typography.headlineSmall)
            Text("${log.title} · ${dayTitle(log.day, today(model))}", color = EisenColors.MutedForeground)
            OutlinedTextField(
                input, { input = it }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text(stringResource(R.string.ui_active_calories)) }, suffix = { Text("kcal") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), isError = invalid,
                supportingText = {
                    Text(if (invalid) "Enter 1 to ${kcalText(MAX_ACTIVE_KCAL)} whole kcal." else "Use the active calories from your watch or machine.")
                },
            )
            if (log.extra > 0) {
                Text(stringResource(R.string.ui_extra_covers_workout, kcalText(log.extra)), color = EisenColors.MutedForeground)
            } else if (log.goal != null) {
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(add, role = Role.Switch, onValueChange = { add = it }),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(if (isToday) stringResource(R.string.ui_add_to_today_s_goal) else stringResource(R.string.ui_add_to_this_day_s_goal), Modifier.weight(1f))
                    Switch(checked = add, onCheckedChange = null)
                }
                val next = log.preview(kcal ?: 0, add)
                if (next != null && (!add || kcal != null)) {
                    val change = if (next == log.goal) kcalText(next) else "${kcalText(log.goal)} → ${kcalText(next)}"
                    Text("${if (add) "Goal" else "Log only"} · $change kcal", color = EisenColors.Primary, fontWeight = FontWeight.Bold)
                }
                Text(stringResource(R.string.ui_if_your_goal_already_includes_this_workout_switch_this_off_to_log), color = EisenColors.MutedForeground)
            } else Text(stringResource(R.string.ui_no_calorie_goal_for_this_day_this_will_only_log_the_workout_calor), color = EisenColors.MutedForeground)
            if (log.session == CalorieSession.Draft) {
                Text(stringResource(R.string.ui_the_diary_updates_when_you_save_the_session), color = EisenColors.MutedForeground)
            }
            Button(onClick = { if (kcal != null) save(kcal) }, enabled = kcal != null, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text(stringResource(R.string.ui_save_calories))
            }
            if (log.kcal != null) TextButton(onClick = { save(null) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.ui_remove_calories), color = EisenColors.Destructive)
            }
        }
    }
}
