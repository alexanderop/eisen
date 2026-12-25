"""Eisen movements using one kettlebell or one or two dumbbells."""
from moves import add, plank

SQUAT = ("quads", "glutes")
HINGE = ("glutes", "hamstrings")
PRESS = ("shoulders", "triceps")
ROW = ("back", "biceps")
GOBLET = dict(arm=(-8, .41, .079), elbow=(.18, .34, -1))
SINK = dict(hip=(-.25, .48), lo=58, hi=61, neck=77, knee=(1, .6, 0))
DOWN = dict(hip=(-.18, .522), lo=37, hi=38, neck=52)
SUMO = dict(foot=(.005, .235, .085), knee=(1, .7, 0), arm=(-72, .95, .05))
UP = dict(hip=(0, .935), lo=90, hi=90, neck=90)
LUNGE = dict(hip=(-.43, .49), footL=(-.89, .12, .202), pitchL=-54, kneeL=(1, .1, -1), lo=83, hi=85)
STEP = dict(footL=(-.44, .12, .22), pitchL=-42, hip=(-.12, .87), kneeL=(1, .1, -.4))


def lift(name, prop, work, keys, view=(-55, 11), frames=22, **options):
    add(name, work, keys, grip=True, props=(prop,), view=view, frames=frames, back=True, **options)


lift("goblet-squat", "kb-low", SQUAT, [
    (0, GOBLET | dict(foot=(0, .17, .085))),
    (.56, dict(hip=(-.16, .69), lo=72, hi=75, neck=85)),
    (1, SINK | dict(arm=(-16, .47, .079)))])
lift("kb-deadlift", "kb-low", HINGE, [
    (0, SUMO), (.55, dict(hip=(-.21, .78), lo=54, hi=55, neck=65, arm=(-86, .95, .05))),
    (1, DOWN | dict(arm=(-94, .95, .05)))], view=(-116, 10))
lift("kb-sumo-high-pull", "kb-low", ("glutes", "shoulders", "quads"), [
    (0, SUMO | DOWN | dict(arm=(-94, .95, .05))),
    (.5, UP | dict(arm=(-64, .89, .05))),
    (1, dict(arm=(-8, .40, .055), elbow=(-.1, 1, .42)))], view=(-30, 7))
lift("kb-reverse-lunge", "kb-low", SQUAT, [
    (0, GOBLET), (.45, STEP), (1, LUNGE)], mat=(-1.1, .48))
lift("kb-split-squat", "kb-low", SQUAT, [
    (0, GOBLET | LUNGE | dict(hip=(-.39, .82))), (1, LUNGE)], mat=(-1.1, .48), view=(-105, 12))

# A rack position with the forearm vertical and the bell resting on the outside of it.
RACK = dict(armR=(6, .30, .20), elbowR=(.25, .6, -1), ball=(46, -8))
OVER = dict(armR=(88, .98, .21), elbowR=(0, 1, -.2), ball=(45, -19))
HALFWAY = dict(armR=(51, .65, .26), elbowR=(0, 1, -.3))
DIP = dict(hip=(-.065, .79), lo=84, hi=86, neck=90)
FREE = dict(armL=(-36, .86, .50))
LOAD = dict(hip=(-.32, .74), lo=29, hi=28, neck=43, foot=(-.03, .225, .085), knee=(1, .52, 0),
            armR=(-124, .96, .025), elbowR=(0, 1, 0), armL=(-148, .9, .40), ball=(0, -37))
DRIVE = dict(hip=(-.115, .885), lo=65, hi=66, neck=73, armR=(-71, .95, .09), armL=(-105, .86, .41), ball=(0, 18))
CATCH = dict(armR=(-36, .56, .19), elbowR=(-1, .85, -.6), ball=(45, 10))
lift("kb-press", "kb-right", PRESS, [
    (0, RACK | FREE), (.5, HALFWAY), (1, OVER)])
lift("kb-push-press", "kb-right", ("shoulders", "quads"), [
    (0, RACK | FREE), (.28, DIP), (.63, UP | HALFWAY), (1, OVER)], frames=19, still=.34)
lift("kb-front-squat", "kb-right", SQUAT, [
    (0, RACK | FREE | dict(foot=(0, .17, .085))),
    (1, SINK | dict(armL=(-10, .95, .48), armR=(-11, .33, .21)))])
lift("kb-thruster", "kb-right", ("quads", "shoulders"), [
    (0, OVER | FREE | dict(foot=(0, .17, .085))),
    (.30, HALFWAY), (.45, RACK), (1, SINK | dict(armR=(-11, .33, .21)))], frames=26, still=.24)
lift("kb-clean", "kb-right", ("glutes", "biceps"), [
    (0, LOAD), (.38, DRIVE), (.63, UP | CATCH), (1, RACK | FREE)], frames=19, view=(-72, 10))
lift("kb-clean-press", "kb-right", ("glutes", "shoulders", "biceps"), [
    (0, LOAD), (.18, DRIVE), (.35, UP | CATCH), (.53, RACK | FREE),
    (.63, {}), (.81, HALFWAY), (1, OVER)], frames=33, still=.54)
lift("kb-snatch", "kb-right", ("glutes", "shoulders"), [
    (0, LOAD), (.27, DRIVE), (.51, UP | dict(armR=(-9, .77, .205), elbowR=(-1, .8, .4), ball=(20, 42))),
    (.74, dict(armR=(53, .78, .255), elbowR=(-.4, 1, .12), ball=(58, 20)) | FREE),
    (1, OVER)], frames=22, still=.72)
lift("kb-single-arm-swing", "kb-right", HINGE, [
    (0, LOAD), (.47, DRIVE),
    (1, UP | FREE | dict(armR=(2, .98, .1), ball=(0, 91)))], view=(-116, 10), frames=18)
BENT = dict(hip=(-.29, .804), lo=30, hi=27, neck=40, footL=(.20, .16, .085), footR=(-.32, .16, .085),
            armL=(-65, .78, .21), elbowL=(-1, .6, .1), armR=(-85, .96, .32), elbowR=(-1, .14, .2))
PULL = dict(armR=(-114, .42, .32))
lift("kb-row", "kb-right", ROW, [(0, BENT), (1, PULL)], view=(-127, 16), mat=(-.55, .50))
SUITCASE = dict(armR=(-90, .96, .31), armL=(-61, .8, .37), ball=(0, 0))
lift("kb-suitcase-deadlift", "kb-right", HINGE, [
    (0, SUITCASE), (.53, dict(hip=(-.17, .76), lo=61, hi=63, neck=73)),
    (1, DOWN | dict(armL=(-14, .88, .40)))], view=(-126, 14))
lift("kb-single-leg-rdl", "kb-right", HINGE, [
    (0, SUITCASE | dict(footL=(0, .045, .085), freeR=1, legR=(-97, .94, .12))),
    (.53, dict(hip=(-.12, .91), lo=55, hi=56, neck=62, legR=(-131, .98, .14), pitchR=-34, armL=(-44, .75, .58))),
    (1, dict(hip=(-.23, .86), lo=16, hi=16, neck=26, legR=(-169, .99, .14), pitchR=-72, armL=(-26, .4, .67)))],
    view=(-112, 11), mat=(-1.19, .74), frames=28)

# In-place carries allow training in a small space.
def march(name, prop, arms, muscles):
    down = dict(foot=(.0, .095, .085), pitch=0, hip=(0, .935))
    add(name, muscles, [
        (0, down | arms), (.12, dict(footR=(.13, .11, .38), pitchR=-25, hip=(0, .92))),
        (.24, dict(footR=(.405, .105, .52), pitchR=-12, hip=(.02, .93))),
        (.36, dict(footR=(.13, .11, .38), pitchR=-25, hip=(0, .92))),
        (.50, down), (.62, dict(footL=(.13, .11, .38), pitchL=-25, hip=(0, .92))),
        (.74, dict(footL=(.405, .105, .52), pitchL=-12, hip=(.02, .93))),
        (.86, dict(footL=(.13, .11, .38), pitchL=-25, hip=(0, .92)))],
        grip=True, props=(prop,), view=(-46, 9), frames=34, still=.24, mat=(-.42, .65))


march("kb-suitcase-march", "kb-right", SUITCASE, ("abs", "quads"))
march("kb-rack-march", "kb-right", RACK | dict(armL=(-80, .96, .29)), ("abs", "quads", "biceps"))
march("kb-overhead-march", "kb-right", OVER | dict(armL=(-80, .96, .29)), ("abs", "quads", "shoulders"))
SUPINE = dict(hip=(0, .115), lo=180, hi=179, neck=178, foot=(.56, .13, .085), knee=(0, .1, 1))
PRESS_START = dict(arm=(76, .46, .344), elbow=(.75, .9, -.8))
PRESS_END = dict(arm=(87, .97, .21))
BASE = dict(mat=(-.91, .81), view=(-42, 18))
lift("kb-floor-press", "kb-right", ("chest", "triceps"), [
    (0, SUPINE | PRESS_START | dict(armL=(12, .88, .37), elbowL=(0, 1, -.2), ball=(49, -10))),
    (1, dict(armR=(87, .98, .21), ball=(44, -15)))], still=.36, **BASE)
lift("kb-glute-bridge", "kb-cradle", HINGE, [
    (0, SUPINE | dict(foot=(.43, .14, .085), hand=(-.055, .097, .30), plant=1, elbow=(0, .65, -1))),
    (1, dict(hip=(-.09, .345), lo=208, hi=208, hand=(-.16, .097, .51)))], view=(-113, 15), mat=(-.95, .76))
lift("kb-sit-up", "kb-low", ("abs",), [
    (0, SUPINE | dict(arm=(70, .7, .07), elbow=(.93, .9, -.6))),
    (.41, dict(lo=163, hi=142, neck=132, arm=(52, .69, .07))),
    (.68, dict(lo=128, hi=104, neck=99, arm=(29, .64, .07))),
    (1, dict(lo=102, hi=82, neck=81, arm=(11, .53, .07)))], still=.59, **BASE)
lift("kb-pullover", "kb-low", ("back", "chest"), [
    (0, SUPINE | dict(arm=(92, .932, .078), elbow=(-1, .6, -.1))),
    (1, dict(arm=(163, .93, .078), elbow=(-.25, .6, -1)))],
    mat=(-1.28, .81), view=(-62, 18), still=.81)
lift("kb-goblet-curl", "kb-low", ("biceps",), [
    (0, dict(arm=(-65, .95, .06), elbow=(-1, .4, -.35))),
    (.49, dict(arm=(-39, .73, .06), elbow=(-.5, .2, -1))),
    (1, GOBLET | dict(arm=(1, .44, .06)))], view=(-64, 10), still=.79)

# Paired dumbbell movements. The first coordinate of ball sets the grip angle.
DB = "db-pair"
NEUTRAL = dict(arm=(-87, .96, .31), elbow=(-1, .2, -.2))
DB_RACK = dict(arm=(24, .33, .348), elbow=(.65, 1, -.65), ball=(37, 1))
DB_OVER = dict(arm=(86, .96, .295), elbow=(-.24, 1, -.12), ball=(78, 1))
DB_MID = dict(arm=(58, .62, .416), elbow=(-.24, 1, -.16), ball=(66, 1))
DB_LOW = dict(arm=(20, .33, .427), elbow=(-.24, 1, -.58), ball=(78, 1))
lift("shoulder-press", DB, PRESS, [
    (0, DB_LOW), (.47, DB_MID), (1, DB_OVER)], view=(-26, 10), still=.51)
lift("db-push-press", DB, ("shoulders", "quads"), [
    (0, DB_RACK), (.27, DIP), (.59, UP | DB_MID), (1, DB_OVER)], frames=19, still=.31, view=(-40, 11))
lift("db-front-squat", DB, SQUAT, [
    (0, DB_RACK | dict(foot=(0, .185, .085))), (1, SINK | dict(arm=(4, .36, .34)))])
lift("db-thruster", DB, ("quads", "shoulders"), [
    (0, DB_OVER | dict(foot=(0, .185, .085))), (.27, DB_MID), (.43, DB_RACK),
    (1, SINK | dict(arm=(4, .36, .34)))], frames=25, still=.25)
lift("db-rdl", DB, HINGE, [
    (0, dict(arm=(-68, .96, .265), ball=(56, 1))),
    (.47, dict(hip=(-.17, .87), lo=60, hi=61, neck=65, arm=(-86, .965, .265))),
    (1, dict(hip=(-.34, .755), lo=17, hi=18, neck=27, arm=(-91, .978, .256)))], view=(-112, 9))
lift("db-reverse-lunge", DB, SQUAT, [
    (0, NEUTRAL), (.45, STEP), (1, LUNGE)], mat=(-1.12, .43), view=(-57, 14))
lift("row-dumbbell", "db-right", ROW, [(0, BENT), (1, PULL)], view=(-110, 17), mat=(-.55, .50))
lift("db-bent-row", DB, ROW, [
    (0, dict(hip=(-.31, .75), lo=37, hi=34, neck=45, arm=(-85, .96, .31), elbow=(-1, .14, .2))),
    (1, dict(arm=(-118, .45, .32)))], view=(-132, 20))
lift("db-clean", DB, ("glutes", "biceps", "shoulders"), [
    (0, NEUTRAL | dict(hip=(-.27, .73), lo=44, hi=42, neck=57)),
    (.4, UP | dict(arm=(-63, .80, .345))),
    (.66, dict(arm=(-19, .52, .35), elbow=(-.6, 1, -.14), ball=(15, 1))),
    (.88, DB_RACK | DIP), (1, UP)], frames=22, still=.84, neutral_grip=True)
lift("db-floor-press", DB, ("chest", "triceps"), [
    (0, SUPINE | PRESS_START | dict(ball=(72, 1))), (1, PRESS_END)], still=.35, **BASE)
lift("biceps-curl", DB, ("biceps",), [
    (0, NEUTRAL | dict(ball=(35, 1))),
    (.5, dict(arm=(-45, .68, .30), ball=(81, 1), elbow=(-.44, .10, -1))),
    (1, dict(arm=(0, .365, .285), elbow=(0, .10, -1)))], view=(-38, 13), still=.62)
lift("hammer-curl", DB, ("biceps",), [
    (0, NEUTRAL),
    (.5, dict(arm=(-46, .71, .31), elbow=(-.48, .10, -1))),
    (1, dict(arm=(0, .426, .29), elbow=(0, .10, -1)))], view=(-58, 12), still=.67, neutral_grip=True)
lift("lateral-raise", DB, ("shoulders",), [
    (0, NEUTRAL), (.49, dict(arm=(-86, .69, .56))), (1, dict(arm=(0, .12, .717)))],
    view=(-21, 12), mat_y=.61)
lift("reverse-fly", DB, ("shoulders", "back"), [
    (0, dict(hip=(-.29, .773), lo=29, hi=30, neck=40, arm=(-85, .96, .29), elbow=(-1, 0, -.2))),
    (.50, dict(arm=(-92, .68, .565))), (1, dict(arm=(-88, .1, .72)))],
    view=(-151, 34), mat_y=.56)
lift("db-front-raise", DB, ("shoulders",), [
    (0, dict(arm=(-79, .966, .292), elbow=(0, 1, -.7), ball=(28, 1))),
    (1, dict(arm=(1, .962, .255), ball=(83, 1)))], view=(-55, 11))
march("db-farmer-march", DB, NEUTRAL, ("abs", "quads"))

# Alternating snatch. The hands exchange a single dumbbell on the ground.
def snatch(side):
    other = "L" if side == "R" else "R"
    sign = 1 if side == "R" else -1

    def pose(pose, working, resting, tilt, direction):
        return pose | {
            "arm" + side: working, "arm" + other: resting, "ball": (tilt, sign),
            "elbow" + side: direction, "elbow" + other: (-1, .6, .2),
        }

    reset = dict(hip=(-.32, .40), lo=26, hi=26, neck=45, foot=(.0, .235, .085), knee=(1, .8, 0),
                 arm=(-88, .867, .031), elbow=(-1, .6, .2), ball=(0, 0))
    thigh = pose(dict(hip=(-.23, .79), lo=51, hi=51, neck=64),
                 (-83, .96, .06), (-131, .77, .44), 0, (-1, .5, .2))
    rise = pose(UP, (-12, .57, .29), (-64, .90, .43), 46, (-.5, 1, .5))
    high = pose(UP, (60, .74, .34), (-41, .80, .53), 71, (-.6, 1, .15))
    lock = pose(UP, (88, .98, .222), (-54, .82, .46), 85, (0, 1, -.2))
    return [(0, reset), (.15, thigh), (.275, rise), (.38, high), (.45, lock), (.49, {}),
            (.59, high), (.69, rise), (.83, thigh), (.955, reset | dict(ball=(0, sign)))]


add("db-snatch", ("glutes", "shoulders"), [
    ((i + t) / 2, key) for i, side in enumerate(("R", "L")) for t, key in snatch(side)
], frames=84, grip=True, props=("db-switch",), view=(-41, 12), still=.22)


# Keep the dumbbells planted during push-ups and move one at a time for renegade rows.
def support(height):
    # The standard plank anchors ankles at .115. Raise the whole chain for the steeper toe angle.
    pose = plank(-1.07, height - .087, .16)
    x, z = pose["hip"]
    return pose | dict(hip=(x, z + .087), foot=(-1.07, .177, .202), hand=(.16, .332, .116), flat=0)


HIGH, LOW = support(.651), support(.265)
ROW_R = HIGH | dict(handR=(-.075, .34, .54), elbowR=(-1, .37, .4))
ROW_L = HIGH | dict(handL=(-.075, .34, .54), elbowL=(-1, .37, .4))
LONG_MAT = dict(mat=(-1.25, .64), mat_y=.50)
add("db-renegade-row", ("abs", "back", "biceps"), [
    (0, HIGH), (.23, ROW_R), (.47, HIGH), (.53, HIGH), (.76, ROW_L), (.98, HIGH)],
    frames=56, grip=True, props=(DB,), view=(-75, 12), still=.23, **LONG_MAT)
CROUCH = dict(hip=(-.292, .418), foot=(-.082, .132, .085), knee=(1, .37, 0), pitch=0, lo=27, hi=27,
              neck=42, hand=(.16, .332, .116), plant=1, elbow=(-1, .5, .1), ball=(0, 1))
HOP = dict(hip=(-.31, .525), foot=(-.59, .146, .278), knee=(.7, .3, -1), pitch=-58, lo=13, hi=14, neck=26,
           hand=(.16, .332, .116), plant=1, elbow=(-1, .5, .2))
SWING = dict(hip=(-.25, .74), lo=42, hi=43, neck=54, arm=(-106, .95, .36), plant=0, elbow=(-1, .4, 0))
DRIVE_UP = dict(hip=(-.07, .918), lo=87, hi=87, neck=90, arm=(-45, .90, .35), elbow=(-1, .52, .12))
SWING_UP = dict(arm=(16, .88, .395), elbow=(-.5, 1, .2), ball=(42, 1))
LOCKOUT = UP | DB_OVER | dict(hip=(-.082, .935))
add("db-devil-press", ("chest", "glutes", "shoulders"), [
    (0, CROUCH), (.065, HOP), (.13, HIGH), (.22, LOW), (.31, HIGH), (.375, HOP), (.44, CROUCH),
    (.52, SWING), (.60, DRIVE_UP), (.68, SWING_UP), (.76, LOCKOUT), (.78, {}),
    (.85, DB_RACK), (.94, SWING | dict(arm=(-85, .96, .39), ball=(0, 1)))],
    frames=86, grip=True, props=(DB,), view=(-60, 12), still=.76, neutral_grip=True, **LONG_MAT)
add("db-man-maker", ("chest", "back", "shoulders", "quads"), [
    (0, CROUCH), (.042, HOP), (.083, HIGH), (.14, LOW), (.19, HIGH),
    (.25, ROW_R), (.31, HIGH), (.37, ROW_L), (.43, HIGH), (.48, HOP), (.525, CROUCH),
    (.589, SWING), (.644, DRIVE_UP | dict(arm=(-54, .67, .334))),
    (.69, DB_RACK | DIP), (.74, SINK | dict(arm=(1, .39, .355))),
    (.83, LOCKOUT), (.85, {}), (.9, DB_RACK), (.965, SWING | dict(arm=(-85, .96, .39), ball=(0, 1)))],
    frames=120, grip=True, props=(DB,), view=(-57, 14), still=.25, neutral_grip=True, **LONG_MAT)
