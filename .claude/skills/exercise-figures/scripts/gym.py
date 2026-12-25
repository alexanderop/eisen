"""Eisen barbell, pull-up rig and gym movements. Distances are in metres."""
import math

from moves import BAR, FLAT, HANG, UP, add, hang, hold


def grip(pose, x, y, z, pole):
    """Aim the bar at the centres of both fists, accounting for the 42 mm from wrist to palm."""
    lo, hi = math.radians(pose["lo"]), math.radians(pose["hi"])
    dx = x - pose["hip"][0] - .19 * math.cos(lo) - .28 * math.cos(hi)
    dz = z - pose["hip"][1] - .19 * math.sin(lo) - .28 * math.sin(hi)
    direction = (dx, y - .188, dz)
    distance = math.hypot(*direction)
    along = [v / distance for v in direction]
    projected = sum(a * b for a, b in zip(along, pole))
    bend = [b - a * projected for a, b in zip(along, pole)]
    # Forearm and palm point the same way. Solve the triangle from the bar back to the elbow.
    fore = .26 + .042
    reach = min(distance, .591)
    axis = (reach**2 + fore**2 - .29**2) / (2 * reach)
    offset = math.sqrt(fore**2 - axis**2) / math.hypot(*bend)
    wrist = tuple(v - .042 * (a * axis - b * offset) / fore for v, a, b in zip((x, y, z), along, bend))
    return pose | dict(hand=wrist, plant=1, elbow=pole)


def spine(x, z, angle, neck=None):
    return dict(hip=(x, z), lo=angle, hi=angle, neck=angle if neck is None else neck)


def rack_bar(pose, front=False, press=False):
    """Hold the bar against the front delts or across the upper back as the torso tilts."""
    lo, hi = math.radians(pose["lo"]), math.radians(pose["hi"])
    ahead = .116 if front else -.105
    x = pose["hip"][0] + .19 * math.cos(lo) + .324 * math.cos(hi) + ahead * math.sin(hi)
    z = pose["hip"][1] + .19 * math.sin(lo) + .324 * math.sin(hi) - ahead * math.cos(hi)
    if press:
        return grip(pose, x, .276, z, (.56, .57, -1))
    if front:
        return grip(pose, x, .37, z, (1, .08, -.14))
    return grip(pose, x, .365, z, (-.48, .55, -1))


STANCE = dict(foot=(-.055, .174, .085), knee=(1, .48, 0))
UPRIGHT = UP | STANCE
SQUAT_POSES = [
    (0, UPRIGHT),
    (.48, spine(-.19, .719, 61, 69)),
    (1, spine(-.25, .436, 51, 65)),
]
FRONT_POSES = [
    (0, spine(-.095, .934, 90) | STANCE),
    (.5, spine(-.224, .71, 76, 80)),
    (1, spine(-.289, .435, 68, 80)),
]
add("squat", ("quads", "glutes"), [(t, rack_bar(p)) for t, p in SQUAT_POSES],
    frames=29, back=True, view=(-123, 10), **BAR)
add("front-squat", ("quads", "abs"), [(t, rack_bar(p, True)) for t, p in FRONT_POSES],
    frames=29, back=True, view=(-53, 12), **BAR)
add("overhead-squat", ("quads", "shoulders"), [
    (t, grip(p, .005, .425, p["hip"][1] + .47 * math.sin(math.radians(p["hi"])) + .535, (.2, 1, .08)))
    for t, p in SQUAT_POSES], frames=29, back=True, view=(-49, 8), **BAR)
add("good-morning", ("hamstrings", "glutes", "lower back"), [
    (0, rack_bar(UPRIGHT)),
    (.52, rack_bar(spine(-.265, .852, 56, 61))),
    (1, rack_bar(spine(-.41, .773, 24, 28)))],
    frames=27, back=True, view=(-122, 11), **BAR)
add("barbell-calf-raise", ("calves",), [
    (0, rack_bar(UPRIGHT)),
    (.82, rack_bar(spine(.018, 1.012, 90)) | dict(foot=(-.03, .174, .166), pitch=-32)),
    (1, {})], frames=17, back=True, view=(-134, 5), **BAR)

SPLIT_BOTTOM = spine(-.414, .485, 78, 82) | dict(footL=(-.89, .14, .195), pitchL=-66, kneeL=(1, .12, -1))
SPLIT_TOP = spine(-.37, .821, 83, 87) | dict(footR=(.0, .14, .085), footL=(-.89, .14, .195), pitchL=-66,
                                             kneeL=(1, .12, -1), kneeR=(1, .16, 0))
add("barbell-split-squat", ("quads", "glutes"), [
    (0, rack_bar(SPLIT_TOP)), (1, rack_bar(SPLIT_BOTTOM))],
    frames=23, back=True, view=(-61, 9), mat=(-1.08, .37), **BAR)
add("barbell-reverse-lunge", ("quads", "glutes"), [
    (0, rack_bar(UP | dict(foot=(0, .14, .085), kneeR=(1, .16, 0)))),
    (.31, rack_bar(spine(-.12, .88, 85)) | dict(footL=(-.48, .14, .235), pitchL=-42)),
    (.57, rack_bar(SPLIT_TOP)),
    (1, rack_bar(SPLIT_BOTTOM))], frames=31, back=True, view=(-57, 8), mat=(-1.08, .37), **BAR)

# Hinges and pulls. The bar is kept close to the shins, knees and thighs on the ascent.
BACK = (-1, .28, .12)
LOCKOUT = spine(-.054, .935, 90) | FLAT
RDL_MIDDLE = spine(-.293, .855, 57, 62)
RDL_LOW = spine(-.434, .781, 21, 28)
add("romanian-deadlift", ("glutes", "hamstrings", "lower back"), [
    (0, grip(LOCKOUT, .094, .256, .842, BACK)),
    (.52, grip(RDL_MIDDLE, .12, .256, .675, BACK)),
    (1, grip(RDL_LOW, .055, .256, .367, BACK))],
    frames=27, back=True, view=(-121, 10), **BAR)
add("barbell-row", ("back", "biceps"), [
    (0, grip(spine(-.37, .77, 32, 36) | FLAT, .135, .289, .456, BACK)),
    (.55, grip(spine(-.37, .77, 32, 36), .01, .289, .644, BACK)),
    (1, grip(spine(-.37, .77, 32, 36), -.039, .289, .811, BACK))],
    frames=21, back=True, view=(-115, 14), **BAR)
PENDLAY = spine(-.394, .69, 10, 16)
add("pendlay-row", ("back", "biceps"), [
    (0, grip(PENDLAY | FLAT, .157, .30, .195, BACK)),
    (.16, {}),
    (.55, grip(PENDLAY, .142, .30, .433, BACK)),
    (.77, grip(PENDLAY, .089, .30, .562, BACK)),
    (1, grip(PENDLAY, -.023, .30, .617, BACK))],
    frames=23, back=True, view=(-123, 17), **BAR)
WIDE = dict(foot=(-.058, .342, .085), knee=(.8, 1.1, 0))
SUMO = [
    (0, grip(spine(-.32, .437, 46, 61) | WIDE, .031, .152, .195, BACK)),
    (.44, grip(spine(-.285, .655, 53, 64), .061, .152, .443, BACK)),
    (.75, grip(spine(-.174, .793, 69, 75), .076, .152, .683, BACK)),
    (1, grip(spine(-.052, .91, 90), .084, .152, .777, BACK)),
]
add("sumo-deadlift", ("glutes", "quads", "hamstrings"), SUMO,
    frames=26, back=True, still=.1, view=(-34, 12), **BAR)
add("sumo-deadlift-high-pull", ("glutes", "quads", "shoulders"), [
    *((t * .57, pose) for t, pose in SUMO),
    (.79, grip(spine(-.052, .91, 90), .141, .152, 1.106, (-.1, 1, .52))),
    (1, grip(spine(-.052, .91, 90), .123, .152, 1.387, (-.14, 1, .62)))],
    frames=26, back=True, view=(-31, 8), **BAR)
add("snatch-grip-deadlift", ("glutes", "hamstrings", "back"), [
    (0, grip(spine(-.402, .478, 32, 48) | STANCE, .031, .449, .195, BACK)),
    (.5, grip(spine(-.39, .71, 39, 49), .095, .449, .506, BACK)),
    (1, grip(LOCKOUT, .101, .449, .898, BACK))],
    frames=28, back=True, still=.31, view=(-140, 16), **BAR)

# Pressing and the clean. Clear the chin on the way up, then stack the bar over mid-foot.
PRESS_START = rack_bar(spine(-.051, .934, 92, 99) | FLAT, True, press=True)
PRESS_CHIN = grip(spine(-.051, .934, 96, 101), .134, .276, 1.59, (.47, .83, -.75))
PRESS_TOP = grip(UP, .001, .276, 1.985, (.11, 1, -.22))
add("overhead-press", ("shoulders", "triceps"), [
    (0, PRESS_START), (.33, PRESS_CHIN), (.69, grip(UP, .083, .276, 1.83, (.4, 1, -.44))), (1, PRESS_TOP)],
    frames=24, back=True, still=.62, view=(-41, 10), **BAR)
add("push-press", ("shoulders", "quads", "triceps"), [
    (0, PRESS_START),
    (.2, rack_bar(spine(-.115, .799, 86), True, press=True)),
    (.34, grip(spine(-.009, .992, 94, 103), .146, .276, 1.647, (.55, 1, -.52)) |
        dict(foot=(-.012, .13, .146), pitch=-22)),
    (.48, PRESS_TOP | FLAT), (.58, {}),
    (.76, PRESS_CHIN), (.91, PRESS_START)],
    frames=45, still=.35, view=(-49, 9), **BAR)
CLEAN_LOW = grip(spine(-.407, .466, 34, 50) | FLAT, .068, .37, .195, BACK)
CLEAN_MID = grip(spine(-.37, .707, 44, 58), .13, .37, .502, BACK)
CLEAN_HIGH = grip(spine(-.07, .926, 84), .085, .37, .86, BACK)
add("power-clean", ("glutes", "hamstrings", "back"), [
    (0, CLEAN_LOW), (.035, {}), (.18, CLEAN_MID), (.253, CLEAN_HIGH),
    (.299, grip(spine(.015, .995, 98), .15, .37, 1.002, (-.31, 1, .6)) |
        dict(foot=(-.03, .13, .155), pitch=-25)),
    (.344, grip(spine(-.009, .925, 96), .167, .37, 1.218, (-.17, 1, -.24)) |
        dict(foot=(-.017, .154, .169), pitch=-9)),
    (.412, grip(spine(-.09, .816, 88), .138, .37, 1.232, (.35, .39, -1)) |
        dict(foot=(-.043, .171, .134), pitch=-7)),
    (.49, rack_bar(spine(-.175, .729, 78, 82), True) | STANCE | dict(pitch=0)),
    (.61, rack_bar(UPRIGHT, True)), (.647, {}),
    (.73, grip(spine(-.056, .93, 92), .154, .37, 1.37, (.36, .51, -1))),
    (.794, grip(spine(-.04, .915, 93), .216, .37, 1.164, (.1, 1, -.16))),
    (.852, CLEAN_HIGH | FLAT), (.923, CLEAN_MID)],
    frames=58, still=.48, view=(-131, 12), **BAR)
add("barbell-shrug", ("shoulders", "back"), [
    (0, LOCKOUT | hang(.273, -74)), (.84, dict(neck=84)), (1, {})],
    frames=17, back=True, shrug=.065, view=(-132, 13), **BAR)
add("barbell-curl", ("biceps",), [
    (0, grip(LOCKOUT, .098, .23, .846, (-1, .3, -.3))),
    (.44, grip(LOCKOUT, .254, .23, 1.078, (-1, .3, -.6))),
    (.72, grip(LOCKOUT, .202, .23, 1.275, (-.56, .3, -1))),
    (1, grip(LOCKOUT, .104, .23, 1.395, (-.15, .16, -1)))],
    frames=23, back=True, still=.72, view=(-48, 10), **BAR)


def bench_press(name, width, work, pole, angle):
    lying = spine(0, .563, 180) | dict(foot=(.516, .225, .085), knee=(.52, .2, 1))
    top = .563 + math.sqrt(.586**2 - (width - .188)**2)
    add(name, work, [
        (0, grip(lying, -.466, width, top, pole)),
        (.5, grip(lying, -.436, width, .896, pole)),
        (1, grip(lying, -.364, width, .69, pole))],
        frames=26, back=True, still=.8, view=(angle, 25), props=("barbell", "bench"),
        grip=True, mat=(-1.0, .88), mat_y=.49)


bench_press("bench-press", .378, ("chest", "triceps"), (.68, .87, -.85), -50)
bench_press("close-grip-bench", .201, ("triceps", "chest"), (1, .45, -.62), -119)

# A bridge rotates about the shoulder blades. The plates ride with the hip crease.
def bridge(angle):
    rad = math.radians(angle)
    x, z = -.47 - .47 * math.cos(rad), .115 - .47 * math.sin(rad)
    pose = spine(x, z, angle, 180) | dict(foot=(.426, .145, .085), knee=(.1, .29, 1))
    return grip(pose, x - .008 + .131 * math.sin(rad), .257, z - .131 * math.cos(rad), (.15, 1, -.5))


add("barbell-glute-bridge", ("glutes", "hamstrings"), [
    (0, bridge(180)), (.86, bridge(213)), (1, {})],
    frames=23, back=True, mat=(-.92, .76), view=(-58, 12), **BAR)


def rollout(thigh, trunk, bar):
    # The knee is the pivot. Keep the shin resting on the mat and the plates rolling along it.
    angle = math.radians(thigh)
    pose = spine(.44 * math.cos(angle), .052 + .44 * math.sin(angle), trunk) | dict(
        foot=(-.425, .1, .078), pitch=-143, knee=(.72, .03, -1))
    return grip(pose, bar, .237, .195, (-1, .3, -.35))


add("barbell-rollout", ("abs", "shoulders"), [
    (0, rollout(93, 30, .588)), (.39, rollout(68, 11, 1.021)),
    (.73, rollout(39, -5, 1.369)), (1, rollout(22, -7, 1.461))],
    frames=31, back=True, mat=(-.66, 1.71), view=(-65, 16), **BAR)

# Grip targets on the rig are fixed throughout the lift.
RIG = dict(grip=True, props=("rig",), rig=2.28, mat=(-.5, .61), mat_y=.68)


def rig(pose, width=.264, pole=(-.16, 1, -.45)):
    return grip(HANG | pose, 0, width, 2.28, pole)


HANGING = spine(0, 1.237, 90)
TUCKED = spine(-.164, 1.275, 76, 80)
L_HOLD = spine(-.127, 1.254, 79, 84)
add("hanging-l-hold", ("abs", "quads"), [
    (0, rig(L_HOLD | dict(leg=(2, .995, .077), knee=(.34, .05, 1), pitch=43))),
    (1, rig(spine(-.121, 1.26, 79, 84) | dict(leg=(-.8, .995, .077), knee=(.34, .05, 1), pitch=41)))],
    frames=22, back=True, view=(-52, 8), **RIG)
add("hanging-bicycle", ("abs", "quads"), [
    (0, rig(TUCKED | dict(legL=(-66, .986, .104), legR=(-41, .367, .105), pitchR=-22, pitchL=-53))),
    (.25, rig(TUCKED | dict(legL=(-62, .692, .104), legR=(-57, .723, .105), pitchR=-39, pitchL=-36))),
    (.5, rig(TUCKED | dict(legR=(-66, .986, .104), legL=(-41, .367, .105), pitchR=-53, pitchL=-22))),
    (.75, rig(TUCKED | dict(legR=(-62, .692, .104), legL=(-57, .723, .105), pitchR=-36, pitchL=-39)))],
    frames=40, view=(-63, 8), **RIG)
add("knees-to-elbows", ("abs", "back"), [
    (0, rig(HANGING)),
    (.46, rig(TUCKED | dict(leg=(-63, .57, .1), pitch=-32))),
    (.77, rig(spine(-.32, 1.405, 60, 74) | dict(leg=(-18, .38, .124), knee=(.48, .16, 1), pitch=-16))),
    (1, rig(spine(-.45, 1.705, 35, 55) | dict(leg=(3, .46, .148), knee=(.13, .3, 1), pitch=0), pole=(-1, .2, -.18)))],
    frames=28, back=True, view=(-58, 7), **RIG)
CHIN_ABOVE = spine(-.108, 1.746, 97, 81) | dict(leg=(-99, .976, .078), pitch=-47)
add("flexed-arm-hang", ("back", "biceps"), [
    (0, rig(CHIN_ABOVE, .234, (-.17, .54, -1))),
    (1, rig(spine(-.105, 1.727, 97, 81) | dict(leg=(-95, .976, .078), pitch=-43), .234, (-.17, .54, -1)))],
    frames=23, back=True, view=(-126, 8), **RIG)
add("chest-to-bar", ("back", "biceps"), [
    (0, rig(HANGING, .31)),
    (.47, rig(spine(-.084, 1.517, 98) | dict(leg=(-84, .966, .075)), .31, (-.48, .66, -.86))),
    (.8, rig(spine(-.074, 1.764, 102, 91) | dict(leg=(-81, .968, .075)), .31, (-.68, .65, -1))),
    (1, rig(spine(.038, 1.886, 113, 99) | dict(leg=(-85, .974, .075)), .31, (-.78, .65, -1)))],
    frames=26, back=True, view=(-111, 6), **RIG)

# One pass of the rope under each jump. The rope curve makes two revolutions per complete loop.
add("single-under", ("calves",), [
    (i / 8, dict(hip=(0, z), foot=(-.018, .086, foot), pitch=pitch, arm=(-75, .864 + (z - .916) * .405, .36),
                 elbow=(-1, .21, -.2), rope=90 - i * 90)) for i, (z, foot, pitch) in enumerate(
        [(.916, .085, 0), (.957, .131, -12), (1.05, .237, -30), (.956, .131, -12)] * 2)],
    frames=26, grip=True, props=("rope",), view=(-43, 9))
add("medicine-ball-squat", ("quads", "glutes"), [
    (0, UPRIGHT | hold(.244, 1.36) | dict(plant=1, elbow=(.17, .69, -1))),
    (.5, spine(-.216, .7, 73, 78) | hold(.184, 1.062)),
    (1, spine(-.297, .437, 64, 77) | hold(.144, .766))],
    frames=24, back=True, grip=True, props=("ball",), view=(-51, 10))
