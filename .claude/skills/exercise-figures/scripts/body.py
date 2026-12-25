"""Equipment-light WOD exercises, keyed for the shared Eisen figure."""
import math

from moves import add, HANG, plank

RIG = dict(grip=True, props=("rig",), rig=2.28, mat=(-.50, .58), mat_y=.68)

add("dead-hang", ("back", "biceps"), [
    (0, HANG),
    (1, dict(hip=(-.018, 1.25), lo=89, hi=89, leg=(-88, .97, .07)))],
    frames=26, back=True, view=(-119, 8), **RIG)
add("hanging-leg-raise", ("abs", "quads"), [
    (0, HANG | dict(knee=(1, 0, .35))),
    (.56, dict(hip=(-.055, 1.255), lo=84, hi=88, leg=(-40, .993, .07), pitch=-18)),
    (1, dict(hip=(-.105, 1.27), lo=73, hi=87, leg=(3, .995, .07), pitch=43))],
    frames=27, back=True, view=(-51, 9), **RIG)
add("hanging-knee-raise", ("abs",), [
    (0, HANG | dict(knee=(1, .01, .57))),
    (.42, dict(hip=(-.04, 1.255), lo=86, leg=(-78, .76, .09), pitch=-42)),
    (1, dict(hip=(-.14, 1.28), lo=69, hi=84, leg=(-25, .48, .10), pitch=-16))],
    frames=24, back=True, view=(-44, 9), **RIG)
add("scapular-pull-up", ("back",), [
    (0, HANG | dict(hand=(0, .31, 2.24))),
    (1, dict(hip=(.023, 1.295), lo=92, hi=94, leg=(-92, .99, .07)))],
    frames=19, back=True, shrug=-.055, view=(-139, 12), **RIG)

# Wall and box. Use a straight ankle, hip, shoulder line for each pushing exercise.
add("wall-sit", ("quads", "glutes"), [
    (0, dict(hip=(0, .523), foot=(.43, .14, .085), arm=(1, .95, .19))),
    (1, dict(hip=(0, .541), arm=(3, .95, .19)))],
    frames=20, back=True, props=("wall",), wall=-.149, mat=(-.156, .69), view=(-47, 10))
add("wall-push-up", ("chest", "triceps"), [
    (0, dict(hip=(.124, .937), lo=81, hi=81, neck=81, plant=1, hand=(.727, .265, 1.38), elbow=(-.1, 1, -1))),
    (1, dict(hip=(.312, .89), lo=68, hi=68, neck=69, elbow=(-.6, 1, -.65)))],
    frames=20, back=True, props=("wall",), wall=.779, grip=True, mat=(-.25, .79), view=(-112, 11))
add("box-step-up", ("quads", "glutes"), [
    (0, dict(arm=(-78, .65, .25))),
    (.23, dict(hip=(.012, .935), footR=(.13, .12, .55), armL=(-30, .65, .20), armR=(-106, .70, .25))),
    (.42, dict(hip=(.125, .927), footR=(.47, .12, .50), lo=71, hi=74, neck=82, armL=(-18, .64, .22))),
    (.61, dict(hip=(.355, 1.131), footL=(.08, .11, .355), pitchL=-54, armR=(-75, .70, .25), armL=(-66, .7, .23))),
    (.8, dict(hip=(.454, 1.33), lo=87, hi=89, neck=88, footL=(.21, .11, .612), pitchL=-30, armR=(-42, .65, .21), armL=(-98, .75, .25))),
    (1, dict(footL=(.47, .11, .50), pitchL=0, hip=(.465, 1.35), arm=(-80, .82, .25)))],
    frames=27, back=True, still=.45, props=("box",), box=(.30, .80, .415), mat=(-.28, .96), view=(-62, 12))
add("incline-push-up", ("chest", "triceps"), [
    (0, dict(hip=(-.33, .757), lo=40.5, hi=40.5, neck=45, foot=(-.99, .09, .194), pitch=-52,
             knee=(0, .05, -1), plant=1, hand=(.23, .23, .559), flat=1, elbow=(-1, .7, .12))),
    (.5, dict(hip=(-.252, .644), lo=31, hi=31, neck=40)),
    (1, dict(hip=(-.191, .54), lo=23, hi=23, neck=32))],
    frames=20, back=True, props=("box",), box=(.14, .62, .5), mat=(-1.12, .69), view=(-58, 12))
add("decline-push-up", ("chest", "shoulders"), [
    (0, dict(hip=(-.47, .586), lo=2, hi=2, neck=9, foot=(-1.33, .09, .555), pitch=-58,
             knee=(0, .02, -1), plant=1, hand=(0, .25, .055), flat=1, elbow=(-1, .7, .2))),
    (1, dict(hip=(-.492, .362), lo=-13, hi=-13, neck=-4))],
    frames=22, back=True, props=("box",), box=(-1.58, -1.08, .40), mat=(-1.63, .34), view=(-55, 10))
add("box-dip", ("triceps", "shoulders"), [
    (0, dict(hip=(.19, .543), lo=93, hi=93, neck=90, foot=(.875, .11, .09), pitch=42, knee=(0, .08, 1),
             plant=1, hand=(-.016, .21, .495), flat=1, elbow=(-1, .12, 0))),
    (1, dict(hip=(.19, .244), lo=90, hi=90, elbow=(-1, .16, -.2)))],
    frames=20, back=True, props=("box",), box=(-.46, 0, .44), mat=(-.55, 1.1), view=(-111, 12))
add("box-squat", ("quads", "glutes"), [
    (0, dict(foot=(.02, .16, .085))),
    (.53, dict(hip=(-.19, .75), lo=70, hi=73, neck=79, arm=(-26, .95, .20))),
    (1, dict(hip=(-.355, .566), lo=57, hi=62, neck=79, arm=(5, .96, .18)))],
    frames=22, back=True, props=("box",), box=(-.69, -.195, .45), mat=(-.79, .37), view=(-63, 14))
add("pogo-jumps", ("calves",), [
    (0, dict(hip=(0, .915), arm=(-58, .54, .23), foot=(0, .09, .085))),
    (.37, dict(hip=(0, 1.028), foot=(0, .09, .16), pitch=-37, arm=(-50, .59, .25))),
    (1, dict(hip=(0, 1.138), foot=(0, .09, .278), pitch=-59, arm=(-38, .62, .24)))],
    frames=9, back=True, view=(-108, 8))

# The neck stays neutral and the upper back stays against the mat in the bridge.
BRIDGE = dict(hip=(0, .117), lo=180, hi=179, neck=177, pitch=0, foot=(.51, .12, .085), knee=(0, .07, 1),
              plant=1, hand=(.025, .24, .068), flat=1, elbow=(0, 1, .05))
BRIDGED = dict(hip=(-.079, .368), lo=215, hi=204, neck=180)
BACK_MAT = dict(mat=(-.91, .84), view=(-80, 14))
add("glute-bridge-hold", ("glutes", "hamstrings"), [
    (0, BRIDGE | BRIDGED),
    (1, dict(hip=(-.069, .354), lo=213, hi=203))],
    frames=21, back=True, **BACK_MAT)
add("bodyweight-bridge", ("glutes", "hamstrings"), [
    (0, BRIDGE), (.47, dict(hip=(-.025, .252), lo=200, hi=191)), (1, BRIDGED)],
    frames=22, back=True, **BACK_MAT)
add("single-leg-bridge", ("glutes", "hamstrings"), [
    (0, BRIDGE | dict(freeL=1, legL=(32, .994, .12), pitchL=100)),
    (.48, dict(hip=(-.025, .252), lo=200, hi=191, legL=(40, .994, .12))),
    (1, BRIDGED | dict(legL=(48, .994, .12)))],
    frames=23, back=True, **BACK_MAT)

def alternate(base, left, right, steps=(), dwell=0):
    """Apply one side's targets after the other, returning to the same neutral position."""
    keys = [(0, base)]
    for start, suffix in ((0, "L"), (.5, "R")):
        swap = lambda s: s if suffix == "L" else ("L" if s == "R" else "R")
        def side(pair):
            return {k + swap(s): v for s, d in zip("LR", pair) for k, v in d.items()}
        for time, pair in steps:
            keys.append((start + time, side(pair)))
        keys.append((start + .25, side((left, right))))
        if dwell:
            keys.append((start + .25 + dwell, {}))
        for time, pair in reversed(steps):
            keys.append((start + .5 - time, side(pair)))
        if start == 0:
            keys.append((.5, base))
    return keys

add("bridge-march", ("glutes", "hamstrings"), alternate(
    BRIDGE | BRIDGED,
    dict(foot=(.29, .115, .618), pitch=43), {},
    steps=[(.1, (dict(foot=(.53, .12, .247), pitch=22), {}))]),
    frames=44, still=.75, **BACK_MAT)

# Supine exercises. The pole of the knee points up when the hip bends.
SUPINE = dict(hip=(0, .121), lo=180, hi=178, neck=171, foot=(.6, .12, .085),
              knee=(0, .05, 1), elbow=(0, .25, 1))
ARMS_DOWN = dict(plant=1, hand=(.03, .245, .069), flat=1, elbow=(0, 1, .01))
UP_LEGS = dict(free=1, leg=(85, .993, .09), pitch=133, knee=(-1, .01, .35))
CURL = dict(lo=164, hi=138, neck=121)
CORE_MAT = dict(mat=(-.93, 1.01), view=(-60, 16))
add("crunch", ("abs",), [
    (0, SUPINE | dict(arm=(4, .94, .22))),
    (1, CURL | dict(arm=(3, .97, .20)))],
    frames=18, back=True, **BACK_MAT)
add("toe-touch-crunch", ("abs",), [
    (0, SUPINE | UP_LEGS | dict(arm=(96, .96, .17))),
    (1, dict(lo=148, hi=128, neck=118, arm=(64, .985, .15), leg=(83, .991, .09)))],
    frames=19, back=True, mat=(-.93, .48), view=(-53, 12))
add("leg-raise", ("abs", "quads"), [
    (0, SUPINE | ARMS_DOWN | dict(free=1, leg=(6, .994, .075), pitch=58)),
    (.47, dict(leg=(44, .994, .075), pitch=93, knee=(-.35, .02, 1))),
    (1, dict(leg=(86, .994, .075), pitch=139, knee=(-1, .01, .3)))],
    frames=23, back=True, still=.55, **CORE_MAT)
add("flutter-kick", ("abs", "quads"), [
    (0, SUPINE | ARMS_DOWN | dict(hi=171, neck=151, free=1, legR=(4, .995, .10), pitchR=42, legL=(32, .995, .10), pitchL=70)),
    (1, dict(legR=(32, .995, .10), pitchR=70, legL=(4, .995, .10), pitchL=42))],
    frames=12, back=True, **CORE_MAT)

add("bicycle-crunch", ("abs", "quads"), [
    (0, SUPINE | CURL | dict(arm=(106, .36, .12), elbow=(.1, 1, .2), free=1,
                             legL=(12, .986, .095), pitchL=62, legR=(41, .615, .10), pitchR=20,
                             knee=(-.41, .015, 1), handL=(-.535, .131, .423), plantL=1, plantR=1,
                             handR=(-.531, .137, .424), elbowL=(.6, .35, .91), elbowR=(.3, 1, .43))),
    (.47, dict(hi=149, neck=129, leg=(19, .8, .10), pitch=43, elbow=(.36, .84, .64),
               hand=(-.571, .131, .392))),
    (1, dict(hi=138, neck=121, legR=(12, .986, .095), pitchR=62, legL=(41, .615, .10), pitchL=20,
             elbowR=(.6, .35, .91), elbowL=(.3, 1, .43), hand=(-.532, .135, .423)))],
    frames=21, back=True, **CORE_MAT)
add("v-up", ("abs", "quads"), [
    (0, SUPINE | dict(arm=(167, .98, .16), free=1, leg=(5, .99, .09), pitch=40)),
    (.4, dict(lo=166, hi=150, neck=143, arm=(113, .98, .17), leg=(29, .99, .09), pitch=67)),
    (1, dict(hip=(0, .135), lo=111, hi=88, neck=81, arm=(32, .98, .16),
             leg=(61, .995, .09), pitch=86))],
    frames=24, back=True, mat=(-1.19, 1.02), view=(-61, 13))
HOLLOW = SUPINE | dict(lo=168, hi=155, neck=136, free=1, leg=(16, .995, .077), pitch=49, arm=(149, .974, .14))
add("hollow-hold", ("abs", "quads"), [
    (0, HOLLOW),
    (1, dict(hi=153, neck=135, arm=(147, .974, .14), leg=(17, .995, .077)))],
    frames=21, back=True, mat=(-1.15, 1.08), view=(-59, 14))
add("hollow-rock", ("abs", "quads"), [
    (0, HOLLOW | dict(lo=179, hi=166, neck=147, arm=(160, .974, .14), leg=(27, .995, .077), pitch=60)),
    (1, dict(hip=(0, .132), lo=156, hi=143, neck=124, arm=(137, .974, .14), leg=(4, .995, .077), pitch=37))],
    frames=17, back=True, mat=(-1.15, 1.08), view=(-59, 14))
add("dead-bug", ("abs",), alternate(
    SUPINE | dict(free=1, leg=(46, .71, .105), pitch=74, arm=(90, .985, .18), knee=(-.35, .02, 1)),
    dict(leg=(5, .996, .11), pitch=42), dict(arm=(173, .985, .18)), dwell=.045),
    frames=64, still=.25, mat=(-1.22, 1.11), view=(-52, 23))
add("tuck-up", ("abs",), [
    (0, HOLLOW | dict(arm=(3, .965, .265))),
    (1, dict(hip=(0, .132), lo=119, hi=106, neck=92, arm=(-11, .957, .23),
             leg=(15, .55, .096), pitch=20))],
    frames=20, back=True, **CORE_MAT)
add("l-sit", ("abs", "triceps"), [
    (0, dict(hip=(0, .136), lo=91, hi=94, neck=85, plant=1, hand=(-.02, .226, .055), flat=1,
             free=1, leg=(3, .995, .076), pitch=35, knee=(0, .06, 1))),
    (1, dict(lo=92, hi=96, leg=(5, .995, .076), pitch=37))],
    frames=20, back=True, mat=(-.34, 1.13), view=(-60, 13))

# Floor supports. Fixed hands and ankles let the arm and leg chains follow the trunk.
def toe_plank(x, height, hand):
    # With toes tucked under the body, anchor the tip of the foot on the mat.
    ankle = .201
    angle = math.asin((height - ankle) / 1.37)
    tilt = math.degrees(angle)
    return plank(x, height, hand) | dict(foot=(x, .085, ankle), lo=tilt, hi=tilt, neck=tilt + 7,
                                        hip=(x + .87 * math.cos(angle), ankle + .87 * math.sin(angle)))


FRONT = toe_plank(-1.3, .61, 0)
SUPPORT = ("abs", "shoulders")
PUSH = ("chest", "triceps")
add("plank", SUPPORT, [
    (0, toe_plank(-1.35, .338, .235) | dict(elbow=(-1, .045, -1), hand=(.218, .19, .053))),
    (1, dict(hip=(-.487, .302), lo=6, hi=6, neck=14))],
    frames=20, back=True, mat=(-1.5, .47), view=(-47, 8))
add("shoulder-tap", SUPPORT, alternate(
    FRONT | dict(foot=(-1.293, .21, .201)),
    dict(hand=(-.082, -.09, .472), flat=0, elbow=(-1, .63, -.8)), {},
    steps=[(.123, (dict(hand=(.053, .14, .29), flat=.15, elbow=(-1, .7, -.3)), {}))]),
    frames=46, still=.75, mat=(-1.47, .42), view=(-29, 13))
add("plank-jack", SUPPORT, [
    (0, FRONT | dict(foot=(-1.3, .07, .201))),
    (.47, dict(hip=(-.49, .49), foot=(-1.308, .26, .245), lo=14, hi=14, neck=19)),
    (1, dict(hip=(-.51, .42), foot=(-1.272, .45, .201), lo=21, hi=21, neck=25))],
    frames=13, back=True, mat=(-1.48, .36), mat_y=.60, view=(-132, 22))
add("plank-reach", SUPPORT, alternate(
    FRONT | dict(foot=(-1.293, .20, .201)),
    dict(hand=(.49, .197, .756), flat=0, elbow=(-.1, .9, -.22)), {},
    steps=[(.102, (dict(hand=(.351, .219, .254), flat=.2, elbow=(-.5, .83, -.15)), {}))]),
    frames=48, still=.75, mat=(-1.47, .66), view=(-58, 12))
add("plank-leg-lift", ("glutes", "abs"), alternate(
    FRONT | dict(foot=(-1.3, .092, .201)),
    dict(foot=(-1.318, .095, .65), pitch=-107, knee=(0, 0, -1)), {},
    steps=[(.118, (dict(foot=(-1.331, .09, .385), pitch=-91), {}))]),
    frames=49, still=.25, mat=(-1.55, .35), view=(-116, 10))
add("pike-push-up", ("shoulders", "triceps"), [
    (0, dict(hip=(-.43, .805), lo=-33, hi=-33, neck=-45, foot=(-.967, .115, .146), pitch=-21,
             knee=(1, .18, -.4), plant=1, hand=(.193, .245, .055), flat=1, elbow=(-.95, .65, .21))),
    (.53, dict(hip=(-.372, .779), lo=-45, hi=-45, neck=-56)),
    (1, dict(hip=(-.295, .697), lo=-46, hi=-50, neck=-54))],
    frames=23, back=True, mat=(-1.11, .52), view=(-63, 12))
add("knee-push-up", PUSH, [
    (0, dict(hip=(-.394, .319), lo=36, hi=36, neck=43, foot=(-1.124, .102, .29), pitch=-95,
             knee=(0, 0, -1), plant=1, hand=(0, .246, .055), flat=1, elbow=(-1, .55, .18))),
    (1, dict(hip=(-.322, .158), lo=11, hi=11, neck=18))],
    frames=21, back=True, mat=(-1.34, .51), view=(-57, 8))
add("close-grip-push-up", ("triceps", "chest"), [
    (0, toe_plank(-1.31, .61, -.01) | dict(hand=(-.015, .104, .055), elbow=(-1, .6, .13))),
    (1, toe_plank(-1.31, .251, -.01) | dict(hand=(-.015, .104, .055), elbow=(-1, .6, .13)))],
    frames=21, back=True, mat=(-1.46, .38), view=(-29, 12))
add("wide-push-up", ("chest", "shoulders"), [
    (0, toe_plank(-1.32, .536, .0) | dict(hand=(0, .441, .055), elbow=(-.35, 1, .39))),
    (1, toe_plank(-1.32, .23, .0) | dict(hand=(0, .441, .055), elbow=(-.35, 1, .39)))],
    frames=21, back=True, mat=(-1.48, .4), mat_y=.54, view=(-26, 13))
add("squat-thrust", ("quads", "shoulders"), [
    (0, FRONT | dict(foot=(-1.3, .12, .201))),
    (.33, dict(hip=(-.483, .584), lo=1, hi=1, neck=5, foot=(-1.051, .154, .309), knee=(.41, .31, -.88))),
    (.74, dict(hip=(-.464, .536), lo=7, hi=5, neck=8, foot=(-.517, .195, .264), knee=(1, .61, -.35))),
    (1, dict(hip=(-.462, .431), lo=19, hi=14, neck=22, foot=(-.32, .16, .176), knee=(1, .66, 0), pitch=-37))],
    frames=17, back=True, mat=(-1.51, .42), view=(-65, 12))

# Prone back extensions, then work on hands and knees.
PRONE = dict(hip=(0, .118), lo=2, hi=2, neck=4, arm=(1, .987, .197), elbow=(0, .35, 1),
             free=1, leg=(181, .995, .088), knee=(0, 0, -1), pitch=-174)
ARCH = dict(lo=8, hi=15, neck=11, arm=(13, .982, .168), leg=(168, .996, .087))
EXTEND = dict(mat=(-1.12, 1.18), view=(-113, 15))
add("superman-hold", ("lower back", "glutes"), [
    (0, PRONE | ARCH),
    (1, dict(lo=7, hi=14, neck=9, arm=(11, .982, .168), leg=(170, .996, .087)))],
    frames=20, back=True, **EXTEND)
add("superman", ("lower back", "glutes"), [
    (0, PRONE), (1, ARCH)],
    frames=22, back=True, **EXTEND)
add("prone-swimmer", ("back", "glutes"), [
    (0, PRONE | dict(lo=5, hi=9, neck=10, armL=(17, .987, .18), armR=(-7, .987, .18),
                     legL=(181, .994, .095), legR=(165, .995, .095))),
    (1, dict(armR=(17, .987, .18), armL=(-7, .987, .18), legR=(181, .994, .095), legL=(165, .995, .095)))],
    frames=15, back=True, mat=(-1.12, 1.18), view=(-123, 23))

TABLE = dict(hip=(0, .49), lo=9, hi=10, neck=12, foot=(-.423, .1, .091),
             knee=(1, .035, -1), pitch=-165, hand=(.478, .2, .052), plant=1, flat=1, elbow=(-1, .31, .2))
add("bird-dog", ("abs", "lower back", "glutes"), alternate(
    TABLE,
    dict(foot=(-.852, .095, .355), pitch=-163),
    dict(hand=(.999, .178, .661), elbow=(0, .6, .35), flat=0),
    steps=[(.108, (dict(foot=(-.68, .105, .2)), dict(hand=(.785, .193, .234), flat=.43)))],
    dwell=.069),
    frames=72, still=.76, mat=(-1.13, 1.19), view=(-113, 13))
add("donkey-kick", ("glutes", "hamstrings"), [
    (0, TABLE),
    (.46, dict(footR=(-.625, .113, .45), pitchR=-123, kneeR=(.15, .02, -1))),
    (1, dict(footR=(-.379, .11, .962), pitchR=-26, kneeR=(-1, .02, -.35)))],
    frames=24, back=True, mat=(-.87, .83), view=(-126, 16))
add("bear-hold", ("abs", "quads"), [
    (0, TABLE | dict(foot=(-.46, .10, .201), pitch=-73, hip=(-.012, .554), lo=4, hi=4, neck=11)),
    (1, dict(hip=(-.009, .566), lo=2, hi=3))],
    frames=20, back=True, mat=(-.63, .85), view=(-49, 8))

# Legs and standing conditioning.
HANDS_UP = dict(arm=(24, .385, .07), elbow=(.36, .34, -1))
SPLIT = dict(hip=(-.38, .514), lo=80, hi=81, neck=87, footL=(-.821, .12, .201), pitchL=-65, kneeL=(1, .035, -1))
add("reverse-lunge", ("quads", "glutes"), [
    (0, HANDS_UP),
    (.3, dict(hip=(-.055, .918), footL=(-.334, .12, .226), pitchL=-32)),
    (.62, dict(hip=(-.29, .75), footL=(-.821, .12, .201), pitchL=-61, kneeL=(1, .04, -.83), lo=79, hi=82)),
    (1, SPLIT)],
    frames=23, back=True, mat=(-1.01, .38), view=(-67, 10))
add("split-squat", ("quads", "glutes"), [
    (0, SPLIT | dict(hip=(-.338, .829), arm=(-91, .978, .247), lo=87, hi=87, neck=90)),
    (1, SPLIT | dict(arm=(-85, .96, .24)))],
    frames=20, back=True, mat=(-1.03, .44), view=(-62, 12))
add("jump-squat", ("glutes", "quads", "calves"), [
    (0, dict(hip=(-.266, .466), lo=57, hi=61, neck=75, arm=(5, .938, .17), foot=(-.02, .16, .085))),
    (.41, dict(hip=(-.101, .826), lo=74, hi=82, neck=88, arm=(-77, .976, .23))),
    (.67, dict(hip=(0, 1.078), lo=88, hi=89, neck=90, foot=(-.016, .14, .219), pitch=-47, arm=(-114, .98, .21))),
    (1, dict(hip=(0, 1.261), foot=(-.033, .13, .396), pitch=-64, arm=(-121, .975, .24)))],
    frames=16, back=True, view=(-55, 10))
add("squat-pulse", ("quads", "glutes"), [
    (0, HANDS_UP | dict(hip=(-.25, .593), lo=59, hi=64, neck=76, foot=(0, .185, .085), knee=(1, .44, 0))),
    (1, dict(hip=(-.28, .435), lo=53, hi=58, neck=73))],
    frames=12, back=True, view=(-45, 10))
add("overhead-air-squat", ("quads", "glutes", "shoulders"), [
    (0, dict(arm=(90, .947, .332), elbow=(0, 1, 0), foot=(0, .185, .085), knee=(1, .46, .06))),
    (.55, dict(hip=(-.178, .72), lo=71, hi=78, neck=85, arm=(89, .947, .332))),
    (1, dict(hip=(-.25, .411), lo=59, hi=67, neck=81, arm=(90, .947, .332)))],
    frames=23, back=True, view=(-41, 12))
add("sumo-air-squat", ("quads", "glutes"), [
    (0, HANDS_UP | dict(hip=(0, .87), foot=(0, .437, .085), knee=(.8, .87, .1))),
    (.56, dict(hip=(-.14, .662), lo=75, hi=79, neck=86)),
    (1, dict(hip=(-.2, .47), lo=63, hi=71, neck=84))],
    frames=22, back=True, mat_y=.6, view=(-24, 13))
add("bodyweight-good-morning", ("glutes", "hamstrings", "lower back"), [
    (0, dict(hip=(0, .922), foot=(0, .155, .085), elbow=(.5, 1, .15), arm=(88, .33, .127))),
    (.5, dict(hip=(-.143, .892), lo=57, hi=58, neck=65, arm=(57, .33, .127))),
    (1, dict(hip=(-.295, .847), lo=19, hi=21, neck=28, arm=(23, .33, .127)))],
    frames=24, back=True, mat=(-.55, .55), view=(-115, 11))
add("bodyweight-calf-raise", ("calves",), [
    (0, dict(hip=(0, .944), foot=(0, .111, .085))),
    (1, dict(hip=(.091, 1.041), foot=(.09, .111, .184), pitch=-43))],
    frames=17, back=True, view=(-126, 8))

def steps(target, pitch, frames, hop):
    """Two steps, with a foot in contact except during the flight phase of the quicker drills."""
    poses = []
    for i, side in enumerate("LR"):
        other = "R" if side == "L" else "L"
        mid = dict(hip=(0, .93 + hop), lo=86, hi=86, neck=89, free=1, pitch=-27 if hop else 0,
                   leg=(-92, .966, .095), knee=(1, .025, 0), arm=(-61, .57, .225), elbow=(-1, .3, -.5))
        poses.append((i / 2, mid))
        high = dict(hip=(0, .93), leg=(-90, .973, .09), pitch=0)
        high["leg"+side], high["pitch"+side] = target, pitch
        high["arm"+side], high["arm"+other] = (-107, .59, .25), (-14, .627, .181)
        poses.append((i / 2 + .25, high))
    return dict(keys=poses, frames=frames, still=.75, mat=(-.56, .57))

add("high-knees", ("quads", "calves"), view=(-55, 9), **steps((-45, .697, .10), -25, 18, .088))
add("butt-kicks", ("hamstrings", "calves"), view=(-110, 10), **steps((-151, .317, .116), -108, 18, .088))
add("standing-march", ("quads", "abs"), view=(-52, 10), **steps((-58, .76, .11), -11, 38, 0))
add("star-jump", ("shoulders", "quads", "calves"), [
    (0, dict(hip=(-.215, .577), lo=48, hi=54, neck=65, plant=1, hand=(.17, .184, .43),
             elbow=(-1, .08, .02), foot=(-.021, .075, .085))),
    (.42, dict(hip=(0, .982), lo=83, hi=83, neck=88, hand=(.063, .524, 1.031), foot=(0, .11, .13), pitch=-24)),
    (.72, dict(hip=(0, 1.119), lo=88, hi=89, neck=90, hand=(.038, .721, 1.702), foot=(0, .36, .294), pitch=-44)),
    (1, dict(hip=(0, 1.207), hand=(.026, .594, 2.029), foot=(0, .573, .49), pitch=-55))],
    frames=16, back=True, mat=(-.35, .37), mat_y=.69, view=(-17, 7))
