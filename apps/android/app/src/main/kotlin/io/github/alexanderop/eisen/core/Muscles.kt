package io.github.alexanderop.eisen.core

import io.github.alexanderop.eisen.core.Muscle.*

/** Stable keys for weekly targets. A broad catalogue group alone cannot identify a muscle. */
enum class Muscle(val label: String, val group: String) {
    QUADS("Quads", "Legs"), HAMSTRINGS("Hamstrings", "Legs"), GLUTES("Glutes", "Legs"), CALVES("Calves", "Legs"),
    CHEST("Chest", "Chest"), LATS("Lats", "Back"), UPPER_BACK("Upper back", "Back"), LOWER_BACK("Lower back", "Back"),
    FRONT_DELTS("Front delts", "Shoulders"), SIDE_DELTS("Side delts", "Shoulders"), REAR_DELTS("Rear delts", "Shoulders"),
    BICEPS("Biceps", "Arms"), TRICEPS("Triceps", "Arms"), FOREARMS("Forearms", "Arms"), CORE("Core", "Core"),
}

const val MAX_MUSCLE_TARGET = 100
fun validMuscleTarget(key: String, sets: Int) = sets in 1..MAX_MUSCLE_TARGET && Muscle.entries.any { it.name == key }

data class MuscleUse(val primary: Muscle, val assisting: List<Muscle>, val movement: String)

// A training estimate. Only major assisting muscles count. No credits for incidental stabilization.
private val uses = buildMap {
    fun assign(ids: String, movement: String, primary: Muscle, vararg assisting: Muscle) {
        val use = MuscleUse(primary, assisting.toList(), movement)
        for (id in ids.split(' ')) put(id, use)
    }
    assign("hackSquat squat frontSquat legPress gobletSquat egymSquat airSquat pistolSquat", "Squat / press", QUADS, GLUTES)
    assign("lunge splitSquat bodyweightLunge", "Single leg", QUADS, GLUTES)
    assign("legExtension wallSit", "Knee extension", QUADS)
    assign("romanianDeadlift", "Hip hinge", HAMSTRINGS, GLUTES, LOWER_BACK)
    assign("hipThrust gluteBridgeHold", "Hip extension", GLUTES, HAMSTRINGS)
    assign("legCurl", "Knee flexion", HAMSTRINGS)
    assign("calfRaise", "Calves", CALVES)
    assign("bench inclineBench dumbbellBench inclineDumbbellPress egymChestPress dips pushups", "Horizontal press", CHEST, TRICEPS, FRONT_DELTS)
    assign("chestFly", "Chest fly", CHEST)
    assign("closeGripBench", "Horizontal press", TRICEPS, CHEST, FRONT_DELTS)
    assign("deadlift", "Hip hinge", GLUTES, HAMSTRINGS, LOWER_BACK, QUADS)
    assign("row tBarRow dumbbellRow cableRow egymSeatedRow", "Horizontal pull", UPPER_BACK, LATS, BICEPS, REAR_DELTS)
    assign("latPulldown egymLatPulldown pullups chinups", "Vertical pull", LATS, BICEPS, UPPER_BACK)
    assign("backExtension supermanHold", "Back extension", LOWER_BACK, GLUTES)
    assign("deadHang farmersCarry", "Grip", FOREARMS)
    assign("cleanAndJerk snatch hangPowerClean", "Olympic lift", GLUTES, QUADS, UPPER_BACK)
    assign("kettlebellSwing", "Hip hinge", GLUTES, HAMSTRINGS)
    assign("ohp dumbbellShoulderPress egymShoulderPress handstandPushup", "Vertical press", FRONT_DELTS, SIDE_DELTS, TRICEPS)
    assign("thruster pushJerk", "Vertical press", FRONT_DELTS, TRICEPS, QUADS)
    assign("lateralRaise", "Shoulder raise", SIDE_DELTS)
    assign("rearDeltFly facePull", "Rear delts", REAR_DELTS, UPPER_BACK)
    assign("shrug", "Shrug", UPPER_BACK)
    assign("barbellCurl dumbbellCurl hammerCurl", "Elbow flexion", BICEPS, FOREARMS)
    assign("skullCrusher tricepsPushdown overheadTricepsExtension", "Elbow extension", TRICEPS)
    assign("hangingLegRaise situps abWheel cableCrunch egymAbdominalCrunch egymRotaryTorso plank sidePlank hollowHold lSit toesToBar", "Core", CORE)
    // Additional movements
    assign("kbDeadlift kbClean kbSnatch kbSuitcaseDeadlift kbSingleLegRdl kbSingleArmSwing kbGluteBridge dbRdl dbSnatch dbClean bodyweightBridge singleLegBridge bridgeMarch donkeyKick bodyweightGoodMorning sumoDeadlift sumoDeadliftHighPull powerClean goodMorning barbellGluteBridge snatchGripDeadlift", "Hip hinge", GLUTES, HAMSTRINGS)
    assign("kbSumoHighPull", "High pull", UPPER_BACK, GLUTES)
    assign("kbReverseLunge kbSplitSquat dbReverseLunge boxStepUp reverseLunge bodyweightSplitSquat barbellReverseLunge barbellSplitSquat", "Single leg", QUADS, GLUTES)
    assign("kbPress kbPushPress kbCleanPress dbPushPress pikePushUp pushPress", "Vertical press", FRONT_DELTS, TRICEPS)
    assign("kbFrontSquat kbThruster dbThruster dbFrontSquat boxSquat jumpSquat squatPulse overheadAirSquat sumoAirSquat overheadSquat medicineBallSquat", "Squat / press", QUADS, GLUTES)
    assign("kbRow dbBentRow dbRenegadeRow pendlayRow", "Horizontal pull", UPPER_BACK, LATS, BICEPS)
    assign("kbSuitcaseMarch kbRackMarch kbOverheadMarch dbFarmerMarch", "Loaded carry", CORE, FOREARMS)
    assign("kbFloorPress dbFloorPress wallPushUp inclinePushUp declinePushUp kneePushUp widePushUp", "Horizontal press", CHEST, TRICEPS, FRONT_DELTS)
    assign("kbSitUp hangingKneeRaise crunch toeTouchCrunch legRaise flutterKick bicycleCrunch vUp hollowRock deadBug tuckUp shoulderTap plankReach plankLegLift birdDog bearHold barbellRollout hangingLHold hangingBicycle kneesToElbows", "Core", CORE)
    assign("kbPullover", "Pullover", LATS, CHEST)
    assign("kbGobletCurl", "Elbow flexion", BICEPS, FOREARMS)
    assign("dbFrontRaise", "Shoulder raise", FRONT_DELTS)
    assign("scapularPullUp chestToBar flexedArmHang", "Vertical pull", LATS, BICEPS, UPPER_BACK)
    assign("boxDip closeGripPushUp", "Elbow extension", TRICEPS, CHEST)
    assign("superman proneSwimmer", "Back extension", LOWER_BACK, GLUTES)
    assign("bodyweightCalfRaise barbellCalfRaise", "Calves", CALVES)
}

fun muscleUse(id: String): MuscleUse? = uses[id]
