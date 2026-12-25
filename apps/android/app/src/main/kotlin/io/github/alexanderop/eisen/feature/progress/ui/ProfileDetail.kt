package io.github.alexanderop.eisen.feature.progress.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.*
import io.github.alexanderop.eisen.core.ui.*
import io.github.alexanderop.eisen.feature.progress.*

@Composable
internal fun ProfileDetail(model: Model, profile: StrengthProfile, dispatch: (Msg) -> Unit) {
    var compare by rememberSaveable { mutableStateOf(profile.sampleSize != null) }
    ChoiceGroup(listOf(false, true), compare, { if (it) "Competition" else "My progress" }, { compare = it })
    if (compare) Competition(model, profile, dispatch) else {
        InsightSection("Strength by movement")
        if (profile.lifts.isEmpty()) EmptyPanel(stringResource(R.string.ui_no_recent_weighted_sets), stringResource(R.string.ui_log_1_10_reps_with_weight_to_start_your_profile))
        else {
            Caption("Best estimated one-rep max · Last 28 days vs previous 28. For machines, use the same setup each time.")
            val strongest = profile.changing.firstOrNull { (it.change ?: 0) > 0 && minOf(it.previousCount, it.recentCount) >= 2 }
            if (strongest != null) Badge("${strongest.exercise.name} · ${strongest.delta}", EisenColors.Primary)
            for ((movement, lifts) in profile.byChange.groupBy { it.movement }) {
                InsightSection(movement)
                EisenCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for ((index, lift) in lifts.withIndex()) {
                            if (index > 0) HorizontalDivider(color = EisenColors.Border)
                            ProfileLiftRow(lift) {
                                Text(lift.exercise.name, style = MaterialTheme.typography.titleMedium)
                                val from = lift.previous?.let { "${it.estimatedWeight} → " }.orEmpty()
                                Text("$from${lift.recent.estimatedWeight} · ${lift.delta}")
                            }
                            if (lift.sessions.size >= 2) {
                                PlotReadings(lift.sessions.map { it.estimate }, EisenColors.Primary,
                                    Modifier.fillMaxWidth().height(46.dp), grid = true)
                                Caption("${counted(lift.sessions.size, "session")} · Last 8 weeks")
                            }
                            Caption("${lift.recent.set} · ${lift.recent.date} · ${lift.context}")
                            lift.previous?.let { Caption("Previous · ${it.set} · ${it.date}") }
                            lift.effortNote?.let { Caption(it) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Competition(model: Model, profile: StrengthProfile, dispatch: (Msg) -> Unit) {
    val saved = model.state.strengthReference
    var editing by rememberSaveable(saved) { mutableStateOf(saved == null) }
    if (editing) {
        Caption("Optional · Compare barbell bench press, squat and deadlift with competitive powerlifters. Your group stays on this device and in your backups.")
        var sex by rememberSaveable { mutableStateOf(saved?.take(1)) }
        var age by rememberSaveable { mutableStateOf(saved?.getOrNull(1)?.digitToIntOrNull()) }
        var band by rememberSaveable { mutableStateOf(saved?.getOrNull(2)?.digitToIntOrNull() ?: suggestedCompetitionBand(model)) }
        ChipChoice("Competition category", listOf("F", "M"), sex, { if (it == "F") "Women" else "Men" }, { sex = it })
        ChipChoice("Age", competitionAges.indices.toList(), age, { competitionAges[it] }, { age = it })
        ChipChoice("Body weight · kg", competitionWeights.indices.toList(), band, { competitionWeights[it] }, { band = it })
        val key = "$sex$age$band"
        val sample = competitionSample(key)
        if (sample == null && sex != null && age != null && band != null) Caption("Fewer than 100 lifters in this group. No comparison available.")
        Button(enabled = sample != null, onClick = { dispatch(Msg.Home.StrengthReference(key)); editing = false }) {
            Text(stringResource(R.string.ui_compare_lifts))
        }
        if (saved != null) TextButton(onClick = { editing = false }) { Text(stringResource(R.string.shared_cancel)) }
    } else if (saved != null) {
        val category = if (saved.first() == 'M') "Men" else "Women"
        InsightSection("$category · ${competitionAges[saved[1].digitToInt()]} · ${competitionWeights[saved[2].digitToInt()]} kg")
        Caption("${profile.sampleSize} lifters · A percentile of 50 is the middle of this group.")
        profile.comparison?.let { Badge(it, EisenColors.Primary) }
        for (lift in profile.ranked) {
            val rank = lift.percentile ?: continue
            val label = when (rank) {
                0 -> "<1"
                100 -> ">99"
                else -> rank.toString()
            }
            ProfileLiftRow(lift) {
                Text("${lift.exercise.name} · ${lift.estimate}", style = MaterialTheme.typography.titleMedium)
            }
            ProgressTrack(rank / 100f, EisenColors.Foreground, height = 10.dp)
            Caption("Percentile $label · ${lift.recent.set} · ${lift.recent.date}")
        }
        if (profile.ranked.size < 2) Caption("Log two different benchmark lifts within 28 days to see which ranks higher. Machines stay in My progress.")
        profile.range?.let {
            InsightSection("Similar bench results")
            Caption("Of ${it.size} lifters who benched ${formatNumber(it.benchKg - 5)}–${formatNumber(it.benchKg + 5)} kg, the middle half squatted ${formatNumber(it.lower)}–${formatNumber(it.upper)} kg.")
        }
        OutlinedButton(onClick = { editing = true }) { Text(stringResource(R.string.ui_change_group)) }
        TextButton(onClick = { dispatch(Msg.Home.StrengthReference(null)) }) { Text(stringResource(R.string.ui_turn_off_comparisons)) }
    }
    Caption("OpenPowerlifting · Tested raw full meets at IPF affiliates, 2022–25. Latest result per lifter in each group. Gym estimates can differ from judged singles. Rankings describe lifts, not muscle balance.")
}
