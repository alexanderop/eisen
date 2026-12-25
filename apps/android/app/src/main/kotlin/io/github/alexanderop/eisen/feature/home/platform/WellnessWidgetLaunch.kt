package io.github.alexanderop.eisen.feature.home.platform

import android.content.Context
import android.content.Intent
import io.github.alexanderop.eisen.MainActivity
import io.github.alexanderop.eisen.app.elm.HistoryView
import io.github.alexanderop.eisen.app.elm.Msg
import io.github.alexanderop.eisen.app.elm.TrainPage

/** Routes public launcher taps to existing app navigation. Nothing is logged until the user saves. */
enum class WellnessDestination(val action: String) {
    ADD_FOOD("io.github.alexanderop.eisen.WIDGET_ADD_FOOD"),
    BODY("io.github.alexanderop.eisen.WIDGET_BODY"),
    WEEK("io.github.alexanderop.eisen.WIDGET_WEEK"),
    // The place in this list is part of the request code of a placed widget: add at the end.
    FOOD("io.github.alexanderop.eisen.WIDGET_FOOD"),
    WEIGH_IN("io.github.alexanderop.eisen.WIDGET_WEIGH_IN"),
}

object WellnessWidgetLaunch {
    fun intent(context: Context, destination: WellnessDestination): Intent =
        Intent(context, MainActivity::class.java).setAction(destination.action)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

    fun messages(intent: Intent?, restored: Boolean): List<Msg> {
        val destination = WellnessDestination.entries.firstOrNull { it.action == intent?.action } ?: return emptyList()
        intent?.action = null
        if (restored || (intent?.flags ?: 0) and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return emptyList()
        // Close only the workout's screen, never the running workout itself.
        return listOf(Msg.Nav.CloseWorkout) + when (destination) {
            WellnessDestination.ADD_FOOD -> listOf(Msg.Food.Open, Msg.Food.OpenAdd)
            WellnessDestination.BODY -> listOf(Msg.Nav.OpenProgress, Msg.Nav.ShowHistory(HistoryView.WEIGHT))
            WellnessDestination.WEEK -> listOf(Msg.Nav.ShowTrain(TrainPage.PLAN))
            WellnessDestination.FOOD -> listOf(Msg.Food.Open)
            WellnessDestination.WEIGH_IN -> listOf(Msg.Nav.OpenProgress, Msg.Nav.ShowHistory(HistoryView.WEIGHT), Msg.Weight.Open())
        }
    }
}
