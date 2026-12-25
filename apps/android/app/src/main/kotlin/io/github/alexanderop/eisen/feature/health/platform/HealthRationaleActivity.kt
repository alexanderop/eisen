package io.github.alexanderop.eisen.feature.health.platform

import android.os.Bundle
import androidx.compose.ui.res.stringResource
import io.github.alexanderop.eisen.R
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexanderop.eisen.core.ui.EisenColors
import io.github.alexanderop.eisen.core.ui.EisenTheme

private val PARAGRAPHS = listOf(
    "When sync is on, Eisen writes finished workouts, timers and activity sessions to Health Connect, each food you log as " +
        "nutrition and each weight you log as your weight, so they show up in apps like Google Fit, Samsung Health or Garmin Connect.",
    "What is written: when the workout started and ended, its name, and the exercises with their weight, " +
        "sets and reps. Editing or deleting a workout in History changes or removes it in Health Connect too.",
    "For food: its name, calories, protein, carbs and fat, on the day you logged it for. Changing or deleting an " +
        "entry changes or removes it in Health Connect too.",
    "For weight: the weight in kilograms, on the day you logged it for. Changing or deleting it changes or removes it " +
        "in Health Connect too.",
    "For an activity session, Eisen writes one record with the sports and their durations. For a manual entry, " +
        "the time you log it is used as the end time.",
    "If you connect steps, Eisen reads daily totals for the last 28 days when you open Eisen or tap Refresh steps. " +
        "Disconnect in Steps to stop reading and clear those totals. Only steps entered by hand are saved in your log and backups.",
    "Only when you tap Import workouts, Eisen reads exercise sessions from the last seven days. " +
        "If you allow it, Eisen also reads distance and average heart rate for each session from the recording app.",
    "Imports stay in local history and backups, including the source app. Deleting an import in Eisen leaves the original alone. " +
        "Eisen never sends imported sessions back to Health Connect. Revoke access at any time in Health Connect.",
    "Android may back up your log and settings to your Google account and transfer them to a new device. " +
        "Backups you save or share also include your log and settings.",
    "Looking up a barcode or submitting an online food search sends the barcode or search terms to Open Food Facts. " +
        "Photos are processed on your phone.",
    "Eisen has no account and no server. " +
        "Which apps can read your workouts is up to you, in the Health Connect settings.",
    "Turn sync off any time in Eisen's settings. Erasing local data or restoring a backup turns sync off and keeps existing Health Connect records.",
)

/**
 * The privacy screen Health Connect opens from its permission dialog and its app settings
 * (the "privacy policy" link). Health Connect requires an app to have one before it grants anything.
 */
class HealthRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        setContent {
            EisenTheme {
                Column(
                    Modifier.fillMaxSize().background(EisenColors.Background).safeDrawingPadding()
                        .verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        "Eisen and Health Connect",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = EisenColors.Foreground,
                        modifier = Modifier.semantics { heading() },
                    )
                    for (paragraph in PARAGRAPHS) Text(paragraph, fontSize = 16.sp, color = EisenColors.Foreground)
                    Button(onClick = ::finish, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Text(stringResource(R.string.shared_done), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }
            }
        }
    }
}
