package io.github.alexanderop.eisen.core.ui

/*
 * The pictures of equipment, movement limits and workout formats, on the grid of [pathIcon]. What already had a
 * picture keeps it: a jump rope, a rower, a run and a barbell are [SportIcons], a finish line is [Icons.Finish].
 */
object WorkoutIcons {
    val Body = pathIcon("Body", "M12 2.5a2 2 0 1 0 0 4 2 2 0 1 0 0-4z", "M4 9.5q8 2.5 16 0", "M12 11v4", "M8.5 21.5 12 15l3.5 6.5")
    val Kettlebell = pathIcon("Kettlebell", "M8.3 10.2 7.5 6.5Q7 3 10 3h4q3 0 2.5 3.5l-.8 3.7", "M12 9a6.5 6.5 0 0 0-4.5 11.2h9A6.5 6.5 0 0 0 12 9z")
    val KettlebellPlus = pathIcon("Kettlebell plus", "M6.3 11.2 5.5 8Q5.2 5 8 5h2q2.8 0 2.5 3l-.8 3.2",
        "M9 10.5a5.5 5.5 0 0 0-3.8 9.5h7.6A5.5 5.5 0 0 0 9 10.5z", "M19 3v6M16 6h6")
    val Dumbbell = pathIcon("Dumbbell", "M9 12h6M6 7h3v10H6zM15 7h3v10h-3zM3 9.5v5M21 9.5v5")
    val Dumbbells = pathIcon("Dumbbells", "M9 6.5h6M6 3.5h3v6H6zM15 3.5h3v6h-3zM3 5.5v2M21 5.5v2",
        "M9 17.5h6M6 14.5h3v6H6zM15 14.5h3v6h-3zM3 16.5v2M21 16.5v2")
    val PullUpBar = pathIcon("Pull-up bar", "M3 2.5h18M8 2.5 9.5 11h5L16 2.5", "M12 5.5a1.2 1.2 0 1 0 0 2.4 1.2 1.2 0 1 0 0-2.4z",
        "M12 11v5.5", "M9.5 21.5l2.5-5 2.5 5")
    val Rack = pathIcon("Rack", "M7 3v18M17 3v18M4.5 21h5M14.5 21h5M1.5 9h21M3 5.5v7M21 5.5v7")
    val Bench = pathIcon("Bench", "M1.5 6h21M5 2.5v7M19 2.5v7M4 15h16M7.5 15v6.5M16.5 15v6.5")
    val Box = pathIcon("Box", "M12 3l8 4.5v9L12 21l-8-4.5v-9z", "M4 7.5l8 4.5 8-4.5M12 12v9")
    val Wall = pathIcon("Wall", "M3 4h18v16H3zM3 9.3h18M3 14.7h18M9 4v5.3M15 9.3v5.4M9 14.7V20")
    val Ball = pathIcon("Ball", "M12 3a9 9 0 1 0 0 18 9 9 0 1 0 0-18z", "M5.8 5.5q5 6.5 0 13M18.2 5.5q-5 6.5 0 13")
    val WallBall = pathIcon("Wall ball", "M15 2a6 6 0 1 0 0 12 6 6 0 1 0 0-12z", "M15 6.5a1.5 1.5 0 1 0 0 3 1.5 1.5 0 1 0 0-3z",
        "M6 15a3.5 3.5 0 1 0 0 7 3.5 3.5 0 1 0 0-7z")
    val Anything = pathIcon("Anything", "M12 2.5l4.5 7.5h-9z", "M7 14a3.5 3.5 0 1 0 0 7 3.5 3.5 0 1 0 0-7z", "M14 14h7v7h-7z")
    val UpperBody = pathIcon("Upper body", "M12 2a2.7 2.7 0 1 0 0 5.4A2.7 2.7 0 1 0 12 2z",
        "M3.5 17v-2.5q0-4 4.5-4h8q4.5 0 4.5 4V17", "M7.5 14.5 9 21.5h6l1.5-7")
    val Intervals = pathIcon("Intervals", "M3 6h5v12H3zM11.5 14v4M15 6h5v12h-5z")
    val NoJump = pathIcon("No jumping", "M12 21V3M7.5 7.5 12 3l4.5 4.5", "M4.5 18.5l15-7")
    val NoFloor = pathIcon("No floor", "M5 11.5a1.8 1.8 0 1 0 0 3.6 1.8 1.8 0 1 0 0-3.6z", "M9.5 14.5H21M2 19.5h20", "M5 4l14 18")
    val SmallSpace = pathIcon("Small space", "M8 3v3a2 2 0 0 1-2 2H3M21 8h-3a2 2 0 0 1-2-2V3M3 16h3a2 2 0 0 1 2 2v3M16 21v-3a2 2 0 0 1 2-2h3")
    val Quiet = pathIcon("Quiet", "M11 5 6 9H3v6h3l5 4z", "M16 9l5 6M21 9l-5 6")
    val Advanced = pathIcon("Advanced", "M12 3l2.7 5.6 6.1.8-4.5 4.2 1.1 6.1L12 16.8l-5.4 2.9 1.1-6.1L3.2 9.4l6.1-.8z")

    /** How hard it is, from the hardest (0) to the easiest (4): the faces of the reps in reserve. */
    val Effort = listOf(
        "M7 9l3 2-3 1m10-3-3 2 3 1 M8 17q4-5 8 0",
        "M7 9l3 1m4 0 3-1 M9 16q3-2 6 0",
        "M8 9v1m8-1v1 M9 15h6",
        "M8 9v1m8-1v1 M8 15q4 4 8 0",
        "M7 10q1.5-3 3 0m4 0q1.5-3 3 0 M7 14q5 7 10 0",
    ).mapIndexed { index, face -> pathIcon("Effort$index", "M12 1.5a10.5 10.5 0 1 1 0 21a10.5 10.5 0 1 1 0-21Z", face) }
}
