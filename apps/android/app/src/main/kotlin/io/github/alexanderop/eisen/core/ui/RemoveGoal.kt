package io.github.alexanderop.eisen.core.ui

import io.github.alexanderop.eisen.R
import androidx.compose.ui.res.stringResource
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable

/** A covering sheet can hide the app snackbar. Keep removal pending until explicitly saved. */
@Composable
internal fun RemoveGoal(label: String, description: String, remove: () -> Unit) {
    var pending by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { pending = true }) { Text(label, color = EisenColors.Destructive) }
    if (pending) AlertDialog(
        onDismissRequest = { pending = false },
        title = { Text("Remove $description?") },
        text = { Text(stringResource(R.string.ui_your_logged_history_will_stay_unchanged)) },
        confirmButton = {
            TextButton(onClick = { pending = false; remove() }) { Text(stringResource(R.string.ui_save_removal), color = EisenColors.Destructive) }
        },
        dismissButton = { TextButton(onClick = { pending = false }) { Text(stringResource(R.string.shared_cancel)) } },
    )
}
