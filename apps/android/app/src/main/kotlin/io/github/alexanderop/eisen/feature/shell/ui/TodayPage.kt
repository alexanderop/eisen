package io.github.alexanderop.eisen.feature.shell.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import io.github.alexanderop.eisen.app.elm.*
import io.github.alexanderop.eisen.core.ui.EisenCard
import io.github.alexanderop.eisen.feature.home.ui.HomeScreen
import io.github.alexanderop.eisen.feature.home.ui.TodayEditor
import io.github.alexanderop.eisen.feature.progress.ui.*

/** Join the dashboard, the stats gallery and the editor without either feature importing the other. */
@Composable
internal fun TodayPage(model: Model, dispatch: (Msg) -> Unit, selectedExercise: String?) {
    val cards = rememberProgressCards(model)
    val layout = model.state.todayLayout
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var selected by rememberSaveable { mutableStateOf<Int?>(null) }
    val origin = remember { CardOrigin() }
    val edit: (String) -> Unit = { editing = it }
    val header = if (layout == null) todayProgressHeader(cards, dispatch, edit) else null
    HomeScreen(model, dispatch, selectedExercise, cards, layout, edit, header ?: {}) { card, columns, index ->
        val source = remember { CardOrigin() }
        val size = if (columns == 1) Modifier.fillMaxWidth() else Modifier.fillMaxSize()
        EisenCard(size.trackCard(source), onClick = { origin.bounds = source.bounds; selected = index }) {
            TodayStat(card, columns)
        }
    }
    selected?.let { index ->
        cards.pinned.getOrNull(index)?.let { CardDetail(model, it, cards, dispatch, index, origin) { selected = null } }
    }
    editing?.let { focus ->
        TodayLayoutEditor(model, cards, focus, dispatch, selectedExercise) { editing = null }
    }
}

@Composable
internal fun TodayLayoutEditor(
    model: Model, cards: ProgressCards, focus: String, dispatch: (Msg) -> Unit, selectedExercise: String?, close: () -> Unit,
) {
    TodayEditor(model, cards, focus, dispatch, selectedExercise, close, picker = { keys, back, add ->
        CardPicker(cards, keys, back, sections = true, add = add)
    }) { card, columns, _ ->
        EisenCard(if (columns == 1) Modifier.fillMaxWidth() else Modifier.fillMaxSize()) { TodayStat(card, columns) }
    }
}
