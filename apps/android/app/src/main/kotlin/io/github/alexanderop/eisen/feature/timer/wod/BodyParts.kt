package io.github.alexanderop.eisen.feature.timer.wod

import io.github.alexanderop.eisen.core.Muscle
import io.github.alexanderop.eisen.core.muscleUse

/** What someone asks to train. [figure]: the exercise whose picture stands for it. */
enum class BodyPart(val figure: String) {
    ABS("situps"), CHEST("pushups"), BACK("kbRow"), SHOULDERS("dumbbellShoulderPress"),
    ARMS("dumbbellCurl"), LEGS("gobletSquat"), GLUTES("bodyweightBridge"),
}

fun bodyPartOf(muscle: Muscle): BodyPart = when (muscle) {
    Muscle.CORE -> BodyPart.ABS
    Muscle.CHEST -> BodyPart.CHEST
    Muscle.LATS, Muscle.UPPER_BACK, Muscle.LOWER_BACK -> BodyPart.BACK
    Muscle.FRONT_DELTS, Muscle.SIDE_DELTS, Muscle.REAR_DELTS -> BodyPart.SHOULDERS
    Muscle.BICEPS, Muscle.TRICEPS, Muscle.FOREARMS -> BodyPart.ARMS
    Muscle.QUADS, Muscle.HAMSTRINGS, Muscle.CALVES -> BodyPart.LEGS
    Muscle.GLUTES -> BodyPart.GLUTES
}

/** Whole-body movements the muscle statistics leave out. They still belong somewhere when someone asks for a muscle. */
private val wholeBody = mapOf(
    "climber" to listOf(BodyPart.ABS),
    "standup" to listOf(BodyPart.LEGS, BodyPart.ABS),
    "wallBall" to listOf(BodyPart.LEGS, BodyPart.SHOULDERS),
    "dbDevilPress" to listOf(BodyPart.GLUTES, BodyPart.SHOULDERS),
    "dbManMaker" to listOf(BodyPart.SHOULDERS, BodyPart.CHEST),
)

/** What a movement trains, the main target first. Empty for cardio. */
internal fun bodyPartsOf(id: String): List<BodyPart> {
    val use = muscleUse(id) ?: return wholeBody[id].orEmpty()
    return (listOf(use.primary) + use.assisting).map(::bodyPartOf).distinct()
}

/** The abs are one muscle in the statistics. An abs workout still needs variety, so it alternates between these. */
private val coreAngles = mapOf(
    "curl" to "situps crunch toeTouchCrunch vUp tuckUp kbSitUp",
    "legs" to "legRaise flutterKick hangingLegRaise hangingKneeRaise toesToBar kneesToElbows hangingLHold lSit",
    "hold" to "plank hollowHold hollowRock bearHold deadBug birdDog plankLegLift barbellRollout",
    "twist" to "bicycleCrunch shoulderTap plankReach hangingBicycle climber",
).flatMap { (angle, ids) -> ids.split(' ').map { it to angle } }.toMap()

/** Two movements with the same angle feel like the same exercise: two rows, two crunches. */
internal fun angleOf(movement: Movement): String =
    coreAngles[movement.id] ?: muscleUse(movement.id)?.movement ?: movement.pattern.name
