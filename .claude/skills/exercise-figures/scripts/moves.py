"""Every movement the figure can do, as a few keyframes. figure.py turns them into pictures.

Space: x forward, y to the side (given for one side, mirrored for the other), z up, in metres. The floor is z = 0.
Angles: degrees in the x-z plane. 0 points forward, 90 up, 180 back, -90 down.

A key is (time 0..1, what changed since the key before). Fields:
  hip (x, z)      lo, hi, neck   where the lower spine, upper spine and neck point: 90 upright, 0 face down, 180 on the back
  foot (x, y, z)  ankle in the world; .085 is flat on the floor    pitch   where the toes point: 0 flat, -60 on the toes
  leg (angle, reach 0..1, y)  ankle seen from the hip              free    0 uses foot, 1 uses leg
  hand (x, y, z)  wrist in the world                               plant   0 uses arm, 1 uses hand
  arm (angle, reach 0..1, y)  wrist seen from the shoulder         flat    1 lays the palm on the floor
  knee, elbow (x, y, z)  the direction the joint points to         ball (x, z), rope (angle)  equipment
A leg or arm field with L or R at the end moves one side only. R is the side nearer the camera.

A body: hip to shoulder .50, thigh .44, shin .43, upper arm .29, forearm .26. Standing, the hip is at .935.
"""
import math

SIDED = {"foot": 3, "pitch": 1, "leg": 3, "free": 1, "knee": 3, "hand": 3, "plant": 1, "arm": 3, "flat": 1, "elbow": 3}
PLAIN = {"hip": 2, "lo": 1, "hi": 1, "neck": 1, "ball": 2, "rope": 1}
FIELDS = {**PLAIN, **{k + s: n for k, n in SIDED.items() for s in "LR"}}

STAND = dict(hip=(0, .935), lo=90, hi=90, neck=90, foot=(-.01, .13, .085), pitch=0, leg=(-90, .99, .1), free=0,
             knee=(1, .3, 0), hand=(0, .25, .9), plant=0, arm=(-88, .98, .25), flat=0, elbow=(-1, .3, 0), ball=(0, 1), rope=0)
MOVES = {}

def spread(d):
    """The sided fields for both sides."""
    o = {}
    for k, v in d.items():
        for name in ([k + "L", k + "R"] if k in SIDED else [k]):
            v2 = tuple(v) if isinstance(v, (tuple, list)) else (v,)
            assert name in FIELDS and len(v2) == FIELDS[name], f"{name}={v}"
            o[name] = v2
    return o

def add(name, work, keys, frames=24, back=False, still=None, **more):
    """back: the movement returns the way it came, so the keys end in its middle. Otherwise the last key meets the first."""
    state, full = spread(STAND), []
    for t, change in keys:
        state = {**state, **spread(change)}; full.append((t, state))
    MOVES[name] = dict(work=work, keys=full, frames=frames, back=back, still=1 if still is None and back else still or 0,
                       mat=more.pop("mat", (-.46, .46)), **more)

def sample(move, t):
    """The pose at t: every number on a smooth curve through its keys that never overshoots them (PCHIP)."""
    keys, back = move["keys"], move["back"]
    ts = [k[0] for k in keys]; n = len(ts)
    out = {}
    for f, size in FIELDS.items():
        vals = []
        for c in range(size):
            ys = [k[1][f][c] for k in keys]
            if back: T, P = ts, ys
            else:                                              # around the corner; a rope may have turned meanwhile
                turn = 720 if f == "rope" else 0
                T = [ts[-1] - 1] + ts + [1 + ts[0], 1 + ts[1 % n]]
                P = [ys[-1] + turn] + ys + [ys[0] - turn, ys[1 % n] - turn]
            m = len(T); h = [T[i + 1] - T[i] for i in range(m - 1)]; d = [(P[i + 1] - P[i]) / h[i] for i in range(m - 1)]
            s = [0.0] * m
            for i in range(1, m - 1):
                if d[i - 1] * d[i] > 0:
                    a, b = 2 * h[i] + h[i - 1], h[i] + 2 * h[i - 1]; s[i] = (a + b) / (a / d[i - 1] + b / d[i])
            i = max(0, min(m - 2, next((j for j in range(m - 1) if t <= T[j + 1] and t >= T[j]), m - 2)))
            u = (t - T[i]) / h[i]
            vals.append((2 * u**3 - 3 * u**2 + 1) * P[i] + (u**3 - 2 * u**2 + u) * h[i] * s[i]
                        + (3 * u**2 - 2 * u**3) * P[i + 1] + (u**3 - u**2) * h[i] * s[i + 1])
        out[f] = tuple(vals) if size > 1 else vals[0]
    return out

# --- poses that several movements share
def plank(ankle, top, hand):
    """Straight from the ankles to the shoulders, which are at height top."""
    d = math.asin((top - .115) / 1.37); deg = math.degrees(d)
    return dict(hip=(ankle + .87 * math.cos(d), .115 + .87 * math.sin(d)), lo=deg, hi=deg, neck=deg + 7,
                foot=(ankle, .085, .115), pitch=-68, knee=(0, 0, -1), hand=(hand, .255, .055), plant=1, flat=1, elbow=(-1, .62, .25))
OUT = dict(elbow=(.1, 1, 0))
def rack(y=.24): return dict(arm=(12, .30, y), elbow=(1, .2, -.4))
def hang(y=.27, a=-76): return dict(arm=(a, .97, y), elbow=(-1, .3, 0))
def over(y=.27, a=88, r=.97): return dict(arm=(a, r, y), elbow=(.1, 1, 0))
TIPTOE = dict(foot=(-.03, .13, .145), pitch=-38)
FLAT = dict(foot=(-.03, .13, .085), pitch=0)
FLOOR = dict(hip=(-.42, .53), lo=33, hi=30, neck=48, foot=(-.06, .13, .085), pitch=0)
KNEES = dict(hip=(-.44, .73), lo=38, hi=36, neck=52)
UP = dict(hip=(-.03, .935), lo=90, hi=90, neck=90)
BAR = dict(grip=True, props=("barbell",), mat_y=.44)

# --- bodyweight
add("air-squat", ("quads", "glutes"), [
    (0, dict(foot=(-.01, .17, .085), knee=(1, .32, 0), arm=(-84, .98, .22))),
    (.5, dict(hip=(-.17, .71), lo=72, hi=74, neck=84, arm=(-25, .98, .20))),
    (1, dict(hip=(-.30, .43), lo=50, hi=54, neck=76, arm=(6, .98, .17)))], back=True)
add("push-up", ("chest", "triceps"), [(0, plank(-1.31, .615, 0)), (1, plank(-1.31, .235, 0))],
    back=True, mat=(-1.50, .38), view=(-46, 6))
add("sit-up", ("abs",), [
    (0, dict(hip=(0, .115), lo=180, hi=178, neck=176, foot=(.60, .13, .085), knee=(0, .1, 1), arm=(176, .98, .13), elbow=(0, .3, 1))),
    (.3, dict(lo=170, hi=150, neck=146, arm=(135, .98, .13))),
    (.65, dict(lo=128, hi=104, neck=100, arm=(45, .98, .13))),
    (1, dict(lo=100, hi=72, neck=72, arm=(-4, .98, .13)))], back=True, still=.6, mat=(-1.08, .86), view=(-48, 14))
add("lunge", ("quads", "glutes"), [
    (0, dict(arm=(-84, .60, .19), elbow=(-.5, 1, 0))),
    (.5, dict(hip=(.12, .88), footR=(.50, .12, .20), pitchR=12)),
    (1, dict(hip=(.42, .49), footR=(.86, .12, .085), pitchR=0, footL=(-.05, .13, .15), pitchL=-52, kneeL=(1, .1, -1)))],
    frames=26, back=True, mat=(-.40, 1.16), view=(-74, 11))
add("pistol-squat", ("quads", "glutes"), [
    (0, dict(footR=(-.01, .05, .085), freeL=1, legL=(-62, .97, .11), pitchL=25, arm=(-10, .98, .17), kneeL=(0, 0, 1))),
    (.5, dict(hip=(-.16, .68), lo=70, hi=70, neck=82, legL=(-30, .97, .11), pitchL=55, arm=(2, .98, .17))),
    (1, dict(hip=(-.27, .36), lo=50, hi=50, neck=74, legL=(0, .97, .11), pitchL=80, arm=(8, .98, .17)))], back=True, mat=(-.52, .78))
def climb(k):
    a, b = dict(foot=(-1.25, .085, .115), pitch=-68, knee=(0, 0, -1)), dict(foot=(-.56, .11, .19), pitch=-62, knee=(1, .1, -.2))
    return {f + s: v for s, side in zip("LR", (a, b) if k else (b, a)) for f, v in side.items()}
CLIMB = dict(hip=(-.50, .53), lo=7, hi=8, neck=16, hand=(.0, .22, .055), plant=1, flat=1, elbow=(-1, .5, 0))
add("climbers", ("abs", "shoulders"), [(0, CLIMB | climb(0)), (.12, climb(0)), (.5, climb(1)), (.62, climb(1))], frames=20, mat=(-1.46, .36), view=(-46, 9))
def jack(a, w, z, hop=0):
    r = math.radians(a); return dict(hand=(.05, .188 + .53 * math.cos(r), z + .47 + .53 * math.sin(r)), hip=(0, z), foot=(0, w, .085 + hop), pitch=-hop * 250)
add("jumping-jack", ("shoulders", "calves"), [
    (0, dict(plant=1, elbow=(-1, 0, -.3), knee=(1, .4, 0)) | jack(-80, .09, .925)), (.25, jack(-42, .16, .96, .09)), (.5, jack(2, .27, .98, .13)),
    (.75, jack(44, .38, .93, .08)), (1, jack(76, .46, .855))], frames=14, back=True, mat=(-.40, .40), mat_y=.66, view=(-18, 9))
add("tuck-jump", ("quads", "calves"), [
    (0, {}), (.18, dict(hip=(-.26, .62), lo=52, hi=54, neck=68, arm=(-140, .95, .25))),
    (.34, dict(hip=(0, 1.08), lo=86, hi=88, neck=88, foot=(-.03, .13, .22), pitch=-60, arm=(35, .95, .22), leg=(-92, .97, .1))),
    (.44, dict(hip=(0, 1.36), lo=80, hi=68, neck=78, free=1, leg=(-58, .42, .1), pitch=-30, arm=(-32, .80, .20))), (.54, {}),
    (.65, dict(hip=(0, 1.08), lo=86, hi=84, free=0, foot=(-.02, .13, .22), arm=(-10, .9, .22))),
    (.74, dict(hip=(-.22, .66), lo=58, hi=60, neck=74, foot=(-.01, .13, .085), pitch=0, arm=(-20, .95, .22)))], frames=40, still=.48)
add("burpee", ("chest", "quads"), [
    (0, dict(arm=(-86, .97, .25))),
    (.13, dict(hip=(-.20, .42), lo=40, hi=26, neck=30, foot=(-.03, .13, .125), pitch=-28, hand=(.36, .24, .055), plant=1, flat=1, elbow=(-1, .5, 0), knee=(1, .5, 0))),
    (.27, plank(-.92, .615, .36)), (.40, plank(-.92, .225, .36)), (.53, plank(-.92, .615, .36)),
    (.66, dict(hip=(-.20, .42), lo=40, hi=26, neck=30, foot=(-.03, .13, .125), pitch=-28, knee=(1, .5, 0), elbow=(-1, .5, 0))),
    (.80, dict(hip=(0, 1.13), lo=90, hi=92, neck=90, foot=(-.02, .11, .29), pitch=-62, plant=0, flat=0, arm=(84, .96, .20), knee=(1, .3, 0), elbow=(.2, 1, 0))),
    (.91, dict(hip=(-.10, .82), lo=78, hi=80, foot=(-.01, .13, .085), pitch=0, arm=(-20, .93, .24), elbow=(-.6, .6, -.4)))],
    frames=54, still=.27, mat=(-1.12, .70))
add("standup", ("abs", "glutes"), [
    (0, dict(hip=(-.30, .125), lo=180, hi=180, neck=178, foot=(.54, .12, .08), pitch=78, knee=(0, .15, 1), arm=(4, .95, .26), elbow=(-1, .5, 0), hand=(-.62, .30, .055))),
    (.07, {}),
    (.24, dict(lo=118, hi=100, neck=94, foot=(.27, .14, .085), pitch=0, plant=1, flat=1)),
    (.42, dict(hip=(.06, .36), lo=56, hi=48, neck=66, foot=(.22, .15, .10), plant=0, flat=0, arm=(-15, .95, .2), knee=(1, .4, .1))),
    (.58, dict(hip=(.23, .935), lo=90, hi=90, neck=90, foot=(.22, .14, .085), arm=(-86, .97, .25), knee=(1, .3, 0))),
    (.68, {}),
    (.82, dict(hip=(.04, .36), lo=58, hi=50, neck=66, arm=(-15, .95, .2), knee=(1, .4, .1))),
    (.91, dict(hip=(-.24, .13), lo=122, hi=112, neck=108, foot=(.30, .14, .085), arm=(-30, .95, .24), knee=(0, .15, 1)))],
    frames=60, still=.24, mat=(-1.20, .84))
add("run", ("quads", "hamstrings", "calves"), (lambda leg, arm: [
    (i / 8, dict(hip=(0, .93 + .025 * math.cos(4 * math.pi * (i / 8 - .3))), lo=82, hi=81, neck=86, free=1, elbow=(-1, .25, -.5), knee=(1, .05, .1),
        legL=leg[i][:3], pitchL=leg[i][3], legR=leg[(i + 4) % 8][:3], pitchR=leg[(i + 4) % 8][3], armR=arm[i], armL=arm[(i + 4) % 8])) for i in range(8)])(
    [(-70, .985, .07, 6), (-86, .965, .06, 0), (-103, .985, .06, -12), (-120, .97, .06, -58), (-128, .76, .07, -100), (-102, .56, .08, -75), (-62, .58, .08, -28), (-54, .78, .08, 0)],
    [(-14, .62, .13), (-32, .62, .16), (-62, .60, .20), (-98, .58, .24), (-112, .58, .25), (-92, .60, .24), (-55, .60, .20), (-24, .62, .15)]),
    frames=16, still=.02, mat=(-.62, .62), view=(-58, 9))
add("box-jump", ("quads", "glutes", "calves"), [
    (0, {}), (.14, dict(hip=(-.26, .62), lo=50, hi=52, neck=66, arm=(-145, .95, .25))),
    (.25, dict(hip=(.12, 1.10), lo=78, hi=80, neck=84, foot=(.04, .13, .26), pitch=-55, arm=(20, .95, .22))),
    (.34, dict(hip=(.40, 1.24), lo=66, hi=66, neck=78, foot=(.50, .13, .78), pitch=-8, arm=(8, .95, .20), knee=(1, .35, .3))),
    (.43, dict(hip=(.44, 1.00), lo=54, hi=56, neck=74, foot=(.68, .14, .585), pitch=0, arm=(0, .95, .20))),
    (.56, dict(hip=(.67, 1.435), lo=90, hi=90, neck=90, arm=(-86, .97, .25), knee=(1, .3, 0))), (.64, {}),
    (.79, dict(hip=(.24, .96), lo=70, hi=74, neck=80, footR=(-.02, .12, .11), pitchR=-14, arm=(-70, .92, .27))),
    (.92, dict(hip=(.02, .93), lo=88, hi=88, neck=88, foot=(-.01, .13, .085), pitch=0, footL=(.10, .13, .12)))],
    frames=56, still=.43, props=("box",), box=(.46, .96, .50), mat=(-.42, 1.10), view=(-58, 12))

# --- on a bar or a wall
HANG = dict(hip=(0, 1.24), hand=(0, .28, 2.24), plant=1, free=1, leg=(-93, .97, .07), pitch=-62, elbow=(-.2, 1, -.3))
add("pull-up", ("back", "biceps"), [(0, HANG), (1, dict(hip=(-.05, 1.64), lo=95, hi=99, neck=92, leg=(-102, .93, .07), elbow=(.1, .8, -1)))],
    frames=24, back=True, grip=True, props=("rig",), rig=2.28, mat=(-.46, .46), mat_y=.68, view=(-128, 8))
add("toes-to-bar", ("abs",), [
    (0, HANG | dict(hand=(0, .24, 2.24), knee=(1, 0, .3))),
    (.5, dict(hip=(-.10, 1.27), lo=80, hi=84, neck=84, leg=(-22, .97, .07), pitch=30)),
    (1, dict(hip=(-.27, 1.36), lo=62, hi=66, neck=76, leg=(66, .97, .07), pitch=118))],
    frames=26, back=True, grip=True, props=("rig",), rig=2.28, still=.62, mat=(-.52, .52), mat_y=.68, view=(-38, 7))
add("handstand-push-up", ("shoulders", "triceps"), [
    (0, dict(hip=(.02, 1.135), lo=-91, hi=-91, neck=-94, free=1, leg=(88, .985, .08), pitch=118, knee=(-1, 0, 0), hand=(0, .27, .055), plant=1, flat=1, elbow=(-1, .7, 0))),
    (1, dict(hip=(.02, .835), lo=-90, hi=-88, neck=-86))], back=True, props=("wall",), wall=.22, mat=(-.52, .24), mat_y=.42, view=(-128, 9))

# --- with a weight
add("deadlift", ("glutes", "hamstrings", "lower back"), [(0, FLOOR | hang(a=-88)), (.5, KNEES | hang(a=-77)), (1, UP | hang(a=-78))],
    frames=26, back=True, still=.35, view=(-112, 12), **BAR)
add("thruster", ("quads", "shoulders"), [
    (0, FLAT | UP | rack()), (.26, dict(hip=(-.27, .44), lo=64, hi=72, neck=84, knee=(1, .45, 0), foot=(-.03, .17, .085))),
    (.32, {}), (.52, UP | rack()), (.68, over()), (.76, {}), (.92, rack())], frames=50, still=.29, **BAR)
add("push-jerk", ("shoulders", "triceps"), [
    (0, FLAT | UP | rack()), (.14, {}), (.26, dict(hip=(-.07, .80), lo=88)), (.36, dict(hip=(0, .99)) | TIPTOE | dict(arm=(45, .55, .26), elbow=(.7, .7, -.2))),
    (.48, dict(hip=(-.10, .80), lo=82, hi=88, foot=(-.03, .19, .085), pitch=0) | over()), (.62, UP | FLAT), (.74, {}), (.92, rack())], frames=50, still=.62, **BAR)
CATCH = dict(hip=(-.18, .72), lo=74, hi=80, neck=88, foot=(-.03, .18, .085), pitch=0, knee=(1, .4, 0)) | rack()
PULL = dict(hip=(.02, .995), lo=93, hi=94, neck=94) | TIPTOE
add("hang-power-clean", ("glutes", "hamstrings", "back"), [
    (0, FLAT | UP | hang()), (.16, KNEES | dict(hip=(-.32, .78), lo=48, hi=46) | hang(a=-82)), (.30, PULL | hang(a=-76)),
    (.38, dict(arm=(-52, .52, .28), elbow=(-.2, 1, .5))), (.47, CATCH), (.62, FLAT | UP | rack()), (.74, {}), (.88, hang(a=-68) | dict(hip=(-.06, .90), lo=84))],
    frames=52, still=.16, view=(-108, 11), **BAR)
LOW = dict(hip=(-.27, .42), lo=62, hi=70, neck=84, foot=(-.03, .19, .085), pitch=0, knee=(1, .5, 0))
add("clean-and-jerk", ("quads", "glutes", "shoulders"), [
    (0, FLOOR | hang(a=-88)), (.04, {}), (.12, KNEES | hang(a=-78)), (.19, PULL | hang(a=-76)), (.24, dict(arm=(-52, .52, .28), elbow=(-.2, 1, .5))),
    (.31, LOW | rack()), (.42, FLAT | UP | rack()), (.48, dict(hip=(-.07, .80))),
    (.57, dict(hip=(.0, .72), footR=(.36, .14, .085), pitchR=0, footL=(-.44, .14, .145), pitchL=-45, kneeL=(1, .1, -.6)) | over()),
    (.68, FLAT | UP | dict(knee=(1, .3, 0))), (.76, {}), (.84, rack()), (.92, KNEES | hang(a=-76))], frames=72, still=.57, mat=(-.70, .66), **BAR)
add("snatch", ("glutes", "back", "shoulders"), [
    (0, FLOOR | dict(hip=(-.44, .48), lo=31, hi=27) | hang(.40, -88)), (.05, {}), (.16, KNEES | hang(.40, -77)), (.26, PULL | hang(.40, -76)),
    (.33, dict(arm=(-38, .55, .40), elbow=(-.2, 1, .6))), (.43, LOW | over(.40, 98, .88)), (.50, {}), (.64, FLAT | UP | over(.40, 90, .88)), (.73, {}),
    (.83, dict(hip=(-.10, .88), lo=80, hi=80, arm=(-50, .75, .40), elbow=(-.5, 1, 0))), (.92, KNEES | hang(.40, -77))], frames=64, still=.46, view=(-60, 11), **BAR)
add("kettlebell-swing", ("glutes", "hamstrings"), [
    (0, dict(hip=(-.34, .74), lo=30, hi=27, neck=44, foot=(-.03, .22, .085), knee=(1, .4, 0), arm=(-122, .97, .045), elbow=(0, 1, 0))),
    (.45, dict(hip=(-.15, .87), lo=62, hi=62, neck=72, arm=(-72, .97, .045))),
    (1, dict(hip=(-.02, .915), lo=92, hi=91, neck=90, arm=(4, .97, .045)))], frames=20, back=True, still=0, grip=True, props=("kettlebell",),
    mat=(-.56, .56), view=(-108, 11))
def hold(x, z): return dict(ball=(x, z), hand=(x - .07, .135, z - .03))
add("wall-ball", ("quads", "shoulders"), [
    (0, dict(hip=(-.27, .44), lo=64, hi=70, neck=88, foot=(-.03, .17, .085), knee=(1, .45, 0), plant=1, elbow=(.3, .5, -1)) | hold(.26, 1.00 - .10)),
    (.05, {}),
    (.22, dict(hip=(-.01, .935), lo=88, hi=90, neck=96) | hold(.26, 1.42)), (.32, dict(hip=(0, .98), foot=(-.03, .17, .135), pitch=-34) | hold(.30, 1.95)),
    (.44, dict(ball=(.50, 2.40), hip=(-.01, .935), foot=(-.03, .17, .085), pitch=0)), (.50, dict(ball=(.56, 2.46))), (.57, dict(ball=(.48, 2.36))),
    (.70, hold(.32, 1.86)), (.82, dict(hip=(-.08, .82), lo=82, hi=84) | hold(.27, 1.35))], frames=46, still=.03, props=("ball", "target"), target=(.74, 2.46),
    mat=(-.50, .56), view=(-60, 8))
add("double-under", ("calves",), [
    (0, dict(hip=(-.05, .895), lo=87, hi=90, foot=(-.02, .08, .085), arm=(-66, .74, .36), elbow=(-1, .2, -.2), rope=80)),
    (.25, dict(hip=(0, 1.02), lo=90, foot=(-.02, .08, .20), pitch=-55, rope=-100)), (.5, dict(hip=(0, 1.10), foot=(-.02, .08, .28), pitch=-60, rope=-280)),
    (.75, dict(hip=(0, 1.02), foot=(-.02, .08, .20), pitch=-50, rope=-460))], frames=18, still=.5, grip=True, props=("rope",), view=(-42, 9))
ROW = dict(foot=(.42, .09, .36), pitch=42, knee=(0, .12, 1))
add("row", ("back", "quads"), [
    (0, ROW | dict(hip=(.01, .40), lo=66, hi=58, neck=78, arm=(-6, .98, .11), elbow=(-.4, .4, -1))),
    (.55, dict(hip=(-.40, .40), lo=84, hi=80, neck=86, arm=(-12, .98, .11))),
    (1, dict(hip=(-.44, .40), lo=108, hi=110, neck=96, arm=(-52, .52, .12), elbow=(-1, .35, -.3)))], frames=26, back=True, grip=True, props=("rower",),
    mat=(-1.10, 1.20), mat_y=.36, view=(-62, 12))

# Each collection registers additional movement keys.
import body, bells, gym
