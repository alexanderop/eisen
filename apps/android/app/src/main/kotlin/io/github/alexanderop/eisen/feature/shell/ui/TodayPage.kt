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
    var editing by rememberSaveable { mutableStateOf(false) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var focus by remember { mutableStateOf<TodaySlot?>(null) }
    var selected by rememberSaveable { mutableStateOf<Int?>(null) }
    val origin = remember { CardOrigin() }
    val edit: (TodaySlot?) -> Unit = { focus = it; adding = false; editing = true }
    val add = { adding = true; focus = null; editing = true }
    val header = todayProgressHeader(cards.keys.isEmpty(), add)
    HomeScreen(model, dispatch, selectedExercise, cards, layout, edit, header, add = add) { card, columns, index ->
        val source = remember { CardOrigin() }
        val size = if (columns == 1) Modifier.fillMaxWidth() else Modifier.fillMaxSize()
        EisenCard(size.trackCard(source), onClick = { origin.bounds = source.bounds; selected = index }) {
            TodayStat(card, columns)
        }
    }
    selected?.let { index ->
        cards.pinned.getOrNull(index)?.let { CardDetail(model, it, cards, dispatch, index, origin) { selected = null } }
    }
    if (editing) {
        TodayLayoutEditor(model, cards, focus, dispatch, selectedExercise, adding) { editing = false }
    }
}

@Composable
internal fun TodayLayoutEditor(
    model: Model, cards: ProgressCards, focus: TodaySlot?, dispatch: (Msg) -> Unit, selectedExercise: String?, adding: Boolean, close: () -> Unit,
) {
    TodayEditor(model, cards, focus, dispatch, selectedExercise, adding, close, picker = { keys, back, add ->
        CardPicker(cards, keys, back, add = add)
    }) { card, columns, _ ->
        EisenCard(if (columns == 1) Modifier.fillMaxWidth() else Modifier.fillMaxSize()) { TodayStat(card, columns) }
    }
}
