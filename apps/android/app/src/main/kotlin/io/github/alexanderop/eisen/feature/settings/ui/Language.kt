package io.github.alexanderop.eisen.feature.settings.ui

import android.app.LocaleManager
import android.os.LocaleList
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.alexanderop.eisen.R
import io.github.alexanderop.eisen.core.ui.ChoiceGroup

// An empty override follows Android's preferred languages, including future changes.
@Composable
internal fun appLanguage(): String =
    LocalContext.current.getSystemService(LocaleManager::class.java).applicationLocales[0]?.language.orEmpty()

@Composable
internal fun languageLabel(tag: String): String = when (tag) {
    "de" -> "Deutsch"
    "en" -> "English"
    else -> stringResource(R.string.ui_system_default)
}

@Composable
internal fun LanguageOptions() {
    val manager = LocalContext.current.getSystemService(LocaleManager::class.java)
    // A preference change that leaves the effective locale unchanged need not recreate the activity.
    val current = appLanguage()
    var selected by remember(current) { mutableStateOf(current) }
    val options = listOf("", "de", "en")
    val labels = options.associateWith { languageLabel(it) }
    Section {
        ChoiceGroup(
            options = options,
            selected = selected,
            label = labels::getValue,
            onSelect = {
                manager.applicationLocales = LocaleList.forLanguageTags(it)
                selected = it
            },
            modifier = Modifier.padding(12.dp),
        )
    }
}
