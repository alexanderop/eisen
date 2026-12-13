package io.github.alexanderop.eisen.core.ui

import androidx.compose.ui.graphics.vector.ImageVector

/*
 * The pictures of the sports, drawn for Eisen on the 24×24 grid of [pathIcon]: 2px round strokes, so they sit
 * next to the other icons. A sport is a name the lifter may have typed, so the picture is found by the name.
 */
object SportIcons {
    val Boxing = pathIcon(
        "Boxing",
        "M8 15V8a4 4 0 0 1 4-4h2a5 5 0 0 1 5 5v2.5a3.5 3.5 0 0 1-2 3.2V15z",
        "M8 9.5H6.5a2.25 2.25 0 0 0 0 4.5H8",
        "M8 15h9v5H8z",
        "M13 9h6",
    )
    val JumpRope = pathIcon(
        "Jump rope",
        "M5 2h2v6H5z",
        "M17 2h2v6h-2z",
        "M6 8v7a6 6 0 0 0 12 0V8",
    )
    val BattleRope = pathIcon(
        "Battle rope",
        "M3 6v12",
        "M3 9c3-4 4.5 4 7.5 0s4.5 4 7.5 0 2-1 3-1",
        "M3 15c3 4 4.5-4 7.5 0s4.5-4 7.5 0 2 1 3 1",
    )
    val CrossTrainer = pathIcon(
        "Cross trainer",
        "M3 21h18",
        "M7 12.5a3.5 3.5 0 1 0 0 7a3.5 3.5 0 1 0 0-7z",
        "M7 16l11 2.5",
        "M14 17.5 12 4h-3",
        "M19 18.5 17 6h3",
    )
    val Rowing = pathIcon(
        "Rowing",
        "M4 16 15 5",
        "M15 5l2.5-2.5a2.1 2.1 0 0 1 3 3L18 8z",
        "M2 20c2-1.5 3.5-1.5 5 0s3.5 1.5 5 0 3.5-1.5 5 0 3.5 1.5 5 0",
    )
    val Bike = pathIcon(
        "Bike",
        "M5.5 13.5a3.5 3.5 0 1 0 0 7a3.5 3.5 0 1 0 0-7z",
        "M18.5 13.5a3.5 3.5 0 1 0 0 7a3.5 3.5 0 1 0 0-7z",
        "M5.5 17 9 9h6.5l3 8",
        "M9 9l3.5 8L15.5 9",
        "M7.5 6h3",
        "M14 5h2.5",
    )
    val IndoorCycling = pathIcon(
        "Indoor cycling",
        "M3 21h18",
        "M16 10.5a4 4 0 1 0 0 8a4 4 0 1 0 0-8z",
        "M6 21l3-5 7-1.5",
        "M9 16 7.5 8",
        "M5.5 8H10",
        "M16 14.5 15 5h3.5",
        "M18 21l-1-2.6",
    )
    val Running = pathIcon(
        "Running",
        "M15 3a1.5 1.5 0 1 0 0 3a1.5 1.5 0 1 0 0-3z",
        "M14 9l-3 5 3.5 3-1 4.5",
        "M11 14l-2.5 3H4",
        "M14 9l-4 .5L8 12.5",
        "M14 9l2.5 3 3.5-.5",
    )
    val Walking = pathIcon(
        "Walking",
        "M12 2.5a1.5 1.5 0 1 0 0 3a1.5 1.5 0 1 0 0-3z",
        "M12 8.5v6l3 3 .5 4",
        "M12 14.5l-1.5 3.5-2 3.5",
        "M12 9l-3 2v3",
        "M12 9l3 2.5 1.5 1",
    )
    val Swimming = pathIcon(
        "Swimming",
        "M16.5 6a1.5 1.5 0 1 0 0 3a1.5 1.5 0 1 0 0-3z",
        "M4 12.5l5-4 2.5 1.5 2.5 3.5",
        "M2 16c2-1.5 3.5-1.5 5 0s3.5 1.5 5 0 3.5-1.5 5 0 3.5 1.5 5 0",
        "M2 20.5c2-1.5 3.5-1.5 5 0s3.5 1.5 5 0 3.5-1.5 5 0 3.5 1.5 5 0",
    )
    val Strength = pathIcon(
        "Strength",
        "M6.5 7v10",
        "M3 9.5v5",
        "M17.5 7v10",
        "M21 9.5v5",
        "M6.5 12h11",
    )
    val Other = pathIcon(
        "Other",
        "M3 12h4l3-7 4 14 3-7h4",
    )
}

/** The picture of [sport], whatever its case. A sport without one of its own gets the pulse line. */
fun sportIcon(sport: String): ImageVector = when (sport.trim().lowercase()) {
    "boxing" -> SportIcons.Boxing
    "jump rope" -> SportIcons.JumpRope
    "battle rope" -> SportIcons.BattleRope
    "cross trainer" -> SportIcons.CrossTrainer
    "rowing" -> SportIcons.Rowing
    "bike", "cycling" -> SportIcons.Bike
    "indoor cycling" -> SportIcons.IndoorCycling
    "running" -> SportIcons.Running
    "walking", "hiking" -> SportIcons.Walking
    "swimming" -> SportIcons.Swimming
    "strength" -> SportIcons.Strength
    else -> SportIcons.Other
}
