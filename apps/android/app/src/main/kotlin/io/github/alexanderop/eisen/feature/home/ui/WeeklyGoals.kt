package io.github.alexanderop.eisen.feature.home.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.Model
import io.github.alexanderop.eisen.app.elm.cardioSports
import io.github.alexanderop.eisen.app.elm.dailyProteinGrams
import io.github.alexanderop.eisen.app.elm.goalSports
import io.github.alexanderop.eisen.core.ui.ChoiceGroup
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.IntStepper
import io.github.alexanderop.eisen.feature.workout.*

@Composable
internal fun GoalEditor(model: Model, onSave: (WeeklyGoals) -> Unit, onClose: () -> Unit) {
    var goals by remember(model.state.weeklyGoals) { mutableStateOf(model.state.weeklyGoals) }
    var adding by remember { mutableStateOf(false) }
    val choices = remember(model.state) { goalSports(model.state) }
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(stringResource(R.string.shared_weekly_goals), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.ui_monday_to_sunday_set_optional_goals_to_zero_to_turn_them_off), color = EisenColors.MutedForeground)
        GoalNumber("Workouts", goals.workouts, MAX_WEEKLY_SESSIONS, min = 1) { goals = goals.copy(workouts = it) }
        GoalNumber("Active days", goals.activeDays, 7) { goals = goals.copy(activeDays = it) }
        GoalNumber("Protein days", goals.proteinDays, 7) { goals = goals.copy(proteinDays = it) }
        val grams = dailyProteinGrams(model.state)
        Text(
            if (grams == null) "Set a daily protein target in Food to count protein days." else "Days reaching $grams g of protein.",
            color = EisenColors.MutedForeground,
        )
        GoalNumber("Cardio minutes", goals.cardioMinutes, MAX_WEEKLY_MINUTES, step = 5) { goals = goals.copy(cardioMinutes = it) }
        Text(cardioSports.joinToString(" · ") + " · Boxing planned as cardio", color = EisenColors.MutedForeground, style = MaterialTheme.typography.bodySmall)
        goals.sports.forEach { goal ->
            key(goal.sport) {
                fun replace(new: SportGoal) {
                    goals = goals.copy(sports = goals.sports.map { if (it.sport == goal.sport) new else it })
                }
                HorizontalDivider(color = EisenColors.Border)
                Text(goal.sport, style = MaterialTheme.typography.titleMedium)
                ChoiceGroup(listOf(false, true), goal.minutes, { if (it) "Minutes" else "Sessions" }, {
                    replace(goal.copy(minutes = it, target = if (it) 30 else 1))
                })
                GoalNumber(
                    if (goal.minutes) "Minutes per week" else "Sessions per week",
                    goal.target, if (goal.minutes) MAX_WEEKLY_MINUTES else MAX_WEEKLY_SESSIONS,
                    min = 1, step = if (goal.minutes) 5 else 1,
                ) { replace(goal.copy(target = it)) }
                TextButton(onClick = { goals = goals.copy(sports = goals.sports - goal) }) { Text("Remove ${goal.sport} goal") }
            }
        }
        val available = choices.filter { sport -> goals.sports.none { it.sport.equals(sport, ignoreCase = true) } }
        if (available.isNotEmpty()) {
            OutlinedButton(onClick = { adding = !adding }) { Text(if (adding) stringResource(R.string.ui_hide_sports) else stringResource(R.string.ui_add_sport_goal)) }
            if (adding) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                available.forEach { sport ->
                    FilledTonalButton(onClick = {
                        goals = goals.copy(sports = goals.sports + SportGoal(sport, 1))
                        adding = false
                    }) { Text(sport) }
                }
            }
        }
        Button(onClick = { onSave(goals) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.ui_save_weekly_goals)) }
        TextButton(onClick = onClose) { Text(stringResource(R.string.shared_cancel)) }
    }
}

@Composable
private fun GoalNumber(label: String, value: Int, limit: Int, min: Int = 0, step: Int = 1, change: (Int) -> Unit) {
    Text(label, style = MaterialTheme.typography.titleMedium)
    IntStepper(value, change, label, step = step, min = min, max = limit, snap = 1)
}
