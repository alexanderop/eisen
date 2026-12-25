"""Eisen's exercise figure: a body built from numbers, posed by the keyframes in moves.py. No outside model or footage.

blender -b --factory-startup -P figure.py -- <move> <out dir> [--px 480] [--sheet N]

Writes one transparent PNG a frame, in playing order and starting at the frame that also serves as the still picture.
--sheet N writes only N frames spread over the movement, to look at a pose quickly.
"""
import bpy, sys, math, os, json
from mathutils import Vector as V, Matrix
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from moves import MOVES, sample

argv = sys.argv[sys.argv.index("--") + 1:]
name, out = argv[:2]
opt = lambda k, d: int(argv[argv.index(k) + 1]) if k in argv else d
PX, SHEET = opt("--px", 480), opt("--sheet", 0)
move = MOVES[name]
SHIN, THIGH, UPPER, FORE = .43, .44, .29, .26
Y = V((0, 1, 0))

# --- colours: the figure white, what works and every outline in Eisen's lime, equipment in graphite
def lin(h):
    c = [int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)]
    return [x / 12.92 if x <= .04045 else ((x + .055) / 1.055) ** 2.4 for x in c] + [1]
WHITE, LIME, STEEL, MAT_COLOR = lin("DADDE3"), lin("C6F432"), lin("4A515E"), lin("1B1E24")

def mix(a, b, t): return a + (b - a) * t
def smooth(t): t = max(0, min(1, t)); return t * t * (3 - 2 * t)
def ray(deg): return V((math.cos(math.radians(deg)), 0, math.sin(math.radians(deg))))
def front(u): return V((u.z, 0, -u.x))   # the belly side of a spine that points along u

def ik(a, c, la, lb, pole):
    """The joint between a and c, and c itself, moved closer when the limb cannot reach."""
    d = c - a; n = max(.08, min(d.length, (la + lb) * .999)); u = d.normalized()
    k = (la * la - lb * lb + n * n) / (2 * n)
    p = pole - u * pole.dot(u)
    if p.length < 1e-4: p = V((0, 0, 1)) - u * u.z
    return a + u * k + p.normalized() * math.sqrt(max(0, la * la - k * k)), a + u * n

# --- meshes
def sphere(seg=14, ring=9):
    vs, fs = [V((0, 0, 1))], []
    for i in range(1, ring):
        for j in range(seg):
            a, b = math.pi * i / ring, 2 * math.pi * j / seg
            vs.append(V((math.sin(a) * math.cos(b), math.sin(a) * math.sin(b), math.cos(a))))
    vs.append(V((0, 0, -1))); q = lambda i, j: 1 + (i - 1) * seg + j % seg
    for j in range(seg):
        fs.append((0, q(1, j), q(1, j + 1))); fs.append((len(vs) - 1, q(ring - 1, j + 1), q(ring - 1, j)))
        for i in range(1, ring - 1): fs.append((q(i, j), q(i + 1, j), q(i + 1, j + 1), q(i, j + 1)))
    return vs, fs
SPH, BALL = sphere(), sphere(40, 24)

class Body:
    def __init__(s): s.parts, s.muscles, s.props = [], [], []
    def ell(s, c, u, v, w, r, into=None):
        """An ellipsoid of flesh, or with into the space in which the body is lit as working."""
        m = Matrix((u.normalized() * r[0], v.normalized() * r[1], w.normalized() * r[2])).transposed()
        if into is not None: s.muscles.append((c, m.inverted())); return
        s.parts.append(([c + m @ p for p in SPH[0]], SPH[1]))
    def limb(s, a, b, stops):
        """A round limb along a→b. stops: (place 0..1, radius)."""
        for (t0, r0), (t1, r1) in zip(stops, stops[1:]):
            n = max(2, int((b - a).length * (t1 - t0) / .012))
            for i in range(n + 1):
                f = i / n; r = mix(r0, r1, smooth(f)); c = a.lerp(b, mix(t0, t1, f))
                s.parts.append(([c + p * r for p in SPH[0]], SPH[1]))
    # equipment
    def tube(s, pts, r, m, closed=False, seg=20):
        vs, fs, n = [], [], len(pts)
        for i, p in enumerate(pts):
            q0 = pts[i - 1] if i or closed else p; q1 = pts[(i + 1) % n] if i < n - 1 or closed else p
            d = (q1 - q0).normalized(); a = d.cross(V((0, 0, 1)) if abs(d.z) < .9 else V((1, 0, 0))).normalized()
            if i:                                              # carry the ring along so that it does not twist
                a = last - d * last.dot(d); a.normalize()
            last = a; b = d.cross(a)
            vs += [p + (a * math.cos(2 * math.pi * j / seg) + b * math.sin(2 * math.pi * j / seg)) * r for j in range(seg)]
        for i in range(n if closed else n - 1):
            for j in range(seg):
                k = (i + 1) % n
                fs.append((i * seg + j, i * seg + (j + 1) % seg, k * seg + (j + 1) % seg, k * seg + j))
        if not closed: fs += [tuple(range(seg)), tuple(range((n - 1) * seg, n * seg))[::-1]]
        s.props.append((vs, fs, m))
    def ring(s, c, axis, R, r, m):
        a = axis.cross(V((0, 0, 1)) if abs(axis.z) < .9 else V((1, 0, 0))).normalized(); b = axis.normalized().cross(a)
        s.tube([c + (a * math.cos(2 * math.pi * i / 48) + b * math.sin(2 * math.pi * i / 48)) * R for i in range(48)], r, m, True, 10)
    def disc(s, c, axis, R, h, m, rim=LIME):
        n = axis.normalized(); s.tube([c - n * h / 2, c + n * h / 2], R, m, seg=48)
        for k in (-1, 1): s.ring(c + n * h / 2 * k, n, R - .006, .010, "edge")
    def block(s, x0, x1, y0, y1, z0, z1, m):
        vs = [V((x, y, z)) for x in (x0, x1) for y in (y0, y1) for z in (z0, z1)]
        s.props.append((vs, [(0, 1, 3, 2), (4, 6, 7, 5), (0, 4, 5, 1), (2, 3, 7, 6), (0, 2, 6, 4), (1, 5, 7, 3)], m))
    def frame(s, pts, r=.011): s.tube(pts, r, "edge", True, 10)

def build(t):
    p, b = sample(move, t), Body(); work = move["work"]
    lit = lambda m, *a: b.ell(*a, 1) if m in work else None
    lo, hi, nk = ray(p["lo"]), ray(p["hi"]), ray(p["neck"])
    hip = V((p["hip"][0], 0, p["hip"][1])); waist = hip + lo * .19; chest = waist + hi * .20; top = chest + hi * .11
    f0, f1 = front(lo), front(hi); mid = (lo + hi).normalized(); fm = front(mid)
    b.ell(hip + lo * .02, lo, Y, f0, (.125, .150, .108))
    b.ell(waist - lo * .04, mid, Y, fm, (.17, .130, .094))
    b.ell(waist + hi * .06, hi, Y, f1, (.19, .143, .102))
    b.ell(chest - hi * .01, hi, Y, f1, (.165, .178, .116))
    b.ell(top - hi * .02, hi, Y, f1, (.085, .175, .082))
    if "abs" in work:
        for k in range(4):
            c, u, f = (hip + lo * (.055 + .072 * k), lo, f0) if k < 2 else (waist + hi * (.072 * (k - 2) + .01), hi, f1)
            for s in (1, -1):
                q = c + Y * s * .037 + f * (.083 + .006 * k)
                b.ell(q - f * .004, u, Y, f, (.040, .040, .022)); lit("abs", q, u, Y, f, (.050, .060, .060))
    lit("lower back", waist - fm * .09, mid, Y, fm, (.17, .085, .06))
    b.limb(top, top + hi * .03 + nk * .06, [(0, .072), (1, .056)])
    b.ell(top + hi * .03 + nk * .160 + front(nk) * .016, nk, Y, front(nk), (.112, .090, .098))
    palms, ankles, fore = [], [], []
    for side_name, s in (("L", 1), ("R", -1)):                 # R is the side nearer the camera
        side = Y * s; g = lambda k: p[k + side_name]; flip = lambda v: V((v[0], s * v[1], v[2]))
        pc = chest + side * .074 + f1 * .062 + hi * .025
        b.ell(pc, hi, side, f1, (.080, .098, .050)); lit("chest", pc + f1 * .02, hi, side, f1, (.088, .098, .085))
        lat = chest + side * .10 - f1 * .045 - hi * .02
        b.ell(lat, hi, side, f1, (.15, .075, .060))
        lit("back", lat - f1 * .03 - side * .015, hi, side, f1, (.17, .095, .075))
        # leg: the ankle is a place in the world (foot) or a direction and reach from the hip (leg), by free
        h = hip + side * .092; fx, fy, fz = g("foot"); deg, reach, ly = g("leg")
        swing = h + ray(deg) * reach * (THIGH + SHIN); swing.y = s * ly
        knee, ank = ik(h, V((fx, s * fy, fz)).lerp(swing, g("free")), THIGH, SHIN, flip(g("knee")))
        td, sd = (knee - h).normalized(), (ank - knee).normalized(); kf, sf = td.cross(Y).normalized(), sd.cross(Y).normalized()
        b.limb(h, knee, [(0, .088), (.3, .086), (.75, .062), (1, .054)])
        b.limb(knee, ank, [(0, .054), (.28, .056), (.7, .042), (1, .038)])
        calf = knee - sf * .024 + sd * .125
        b.ell(calf, sd, side, sf, (.105, .042, .045)); lit("calves", calf - sf * .03, sd, side, sf, (.135, .065, .055))
        b.ell(h.lerp(knee, .48) + kf * .028, td, side, kf, (.17, .062, .056))
        lit("quads", h.lerp(knee, .53) + kf * .052, td, side, kf, (.200, .085, .062))
        lit("hamstrings", h.lerp(knee, .55) - kf * .055, td, side, kf, (.185, .080, .055))
        gl = h - f0 * .038 - lo * .005 - side * .004
        b.ell(gl, lo, side, f0, (.120, .090, .080)); lit("glutes", gl - f0 * .03, lo, side, f0, (.120, .110, .088))
        toe = ray(g("pitch")); up = toe.cross(Y); out_ = side * .18
        # The soles reach a little below the floor: smoothing the body takes that much away again.
        fwd = (toe + out_).normalized(); heel = ank - toe * .030 - up * .054; ball = ank + fwd * .120 - up * .060
        tip = ank + fwd * .172 - up * .066
        b.limb(ank, heel, [(0, .042), (1, .042)]); b.limb(ank - up * .010, ball, [(0, .044), (1, .038)])
        b.limb(heel, ball, [(0, .042), (1, .041)]); b.limb(ball, tip, [(0, .041), (1, .034)])
        ankles.append(ank)
        # arm: likewise a place in the world (hand) or a direction and reach from the shoulder (arm), by plant
        sh = top + side * .188 + hi * (move.get("shrug", 0) * t - .03)
        hx, hy, hz = g("hand"); deg, reach, ay = g("arm")
        swing = sh + ray(deg) * reach * (UPPER + FORE); swing.y = s * ay
        el, wr = ik(sh, swing.lerp(V((hx, s * hy, hz)), g("plant")), UPPER, FORE, flip(g("elbow")))
        ad, fd = (el - sh).normalized(), (wr - el).normalized()
        b.limb(top + side * .05 + hi * .005, sh, [(0, .066), (1, .064)])
        ux = Y - ad * ad.y; ux = ux.normalized() if ux.length > .05 else V((1, 0, 0))
        b.ell(sh + ad * .035, ad, ux, ad.cross(ux), (.105, .070, .072))
        lit("shoulders", sh + ad * .03 + side * .015, ad, ux, ad.cross(ux), (.115, .095, .095))
        b.limb(sh, el, [(0, .060), (.45, .053), (1, .043)]); b.limb(el, wr, [(0, .043), (.25, .046), (1, .032)])
        bk = -(fd - ad * fd.dot(ad)); bk = bk.normalized() if bk.length > .05 else (-f1 - ad * -f1.dot(ad)).normalized()
        w = bk.cross(ad)
        b.ell(sh.lerp(el, .5) + bk * .020, ad, w, bk, (.105, .040, .038))
        lit("triceps", sh.lerp(el, .52) + bk * .045, ad, w, bk, (.125, .062, .050))
        lit("biceps", sh.lerp(el, .55) - bk * .045, ad, w, bk, (.110, .058, .050))
        if move.get("grip"):
            c = wr + fd * .042; b.ell(c, fd, side, fd.cross(side), (.052, .046, .044)); palms.append(c)
        else:
            hd = fd.lerp(V((1, 0, -.12)), g("flat")).normalized(); sd2 = (side - hd * side.dot(hd)).normalized()
            b.ell(wr + hd * .055 - V((0, 0, .016 * g("flat"))), hd, sd2, hd.cross(sd2), (.090, .048, .034)); palms.append(wr + hd * .06)
        fore.append(fd)
    equip(b, p, palms, fore, hip, ankles)
    return b

def equip(b, p, palms, fore, hip, ankles):
    fd = (fore[0] + fore[1]).normalized()
    have, c = move.get("props", ()), (palms[0] + palms[1]) / 2
    if "barbell" in have:                                      # always where the hands really are
        b.tube([c - Y * .74, c + Y * .74], .014, "steel")
        for s in (1, -1): b.disc(c + Y * s * .60, Y, .19, .045, "steel"); b.tube([c + Y * s * .625, c + Y * s * .66], .035, "steel")
    if "kettlebell" in have:
        k = c + fd * .155; w = Y; n = fd.cross(Y).normalized()
        b.props.append(([k + v * .098 for v in BALL[0]], BALL[1], "steel")); b.ring(k, fd, .0985, .008, "edge")
        arc = [-Y * .062 + fd * .085, -Y * .070 + fd * .03, -Y * .050 + fd * .0, Y * .050 + fd * .0, Y * .070 + fd * .03, Y * .062 + fd * .085]
        b.tube([c + v for v in arc], .015, "steel")
    if "kb-low" in have or "kb-right" in have or "kb-cradle" in have:
        # The bell hangs from the grip. During the clean the handle rotates around the hand.
        if "kb-right" in have:
            c = palms[1]
            roll, swing = map(math.radians, p["ball"])
            down = V((math.sin(swing), -math.sin(roll) * math.cos(swing), -math.cos(roll) * math.cos(swing)))
            across = V((0, math.cos(roll), -math.sin(roll)))
            # At the rack and overhead the sphere rests against the outside of the forearm.
            arm = fore[1]
            if roll > 0:
                outside = V((-.65, -1, 0))
                normal = (outside - arm * arm.dot(outside)).normalized()
                rack = normal * .866 - arm * .5
                blend = min(1, math.degrees(roll) / 40) * max(0, min(1, (arm.z - .05) * 1.5))
                down = down.lerp(rack, blend).normalized()
                across = (across - down * down.dot(across)).normalized()
        else:
            down, across = V((0, 0, -1)), Y
        if "kb-cradle" in have: c -= down * .15  # held at the sides of the sphere
        k = c + down * .15
        b.props.append(([k + v * .09 for v in BALL[0]], BALL[1], "steel"))
        b.ring(k, down, .0905, .007, "edge")
        arc = ((-.055, .09), (-.087, .035), (-.069, 0), (.069, 0), (.087, .035), (.055, .09))
        b.tube([c + across * y + down * z for y, z in arc], .015, "steel")
    if "db-pair" in have or "db-right" in have or "db-switch" in have:
        # Neutral to pronated grips, with separate plate ends and a short handle.
        turn = math.radians(p["ball"][0])
        for i, hand in enumerate(palms):
            if "db-right" in have and i == 0: continue
            if "db-switch" in have and i != int(p["ball"][1] >= 0): continue
            axis = V((math.cos(turn), (1 if i else -1) * math.sin(turn), 0))
            arm = fore[i]
            free = max(0, min(1, (hand.z - .16) / .40))
            if move.get("neutral_grip"):
                # The hand follows the curl. Plates stay level when planted on the floor.
                neutral = V((-arm.z, 0, arm.x))
                turned = neutral * math.cos(turn) + neutral.cross(arm) * ((1 if i else -1) * math.sin(turn))
                axis = V((1, 0, 0)).lerp(turned, free).normalized()
            elif "db-switch" in have or "db-right" in have:
                axis = (axis - arm * arm.dot(axis) * free).normalized()
            b.tube([hand - axis * .095, hand + axis * .095], .017, "steel")
            for sign in (-1, 1): b.disc(hand + sign * .105 * axis, axis, .077, .062, "steel")
    if "ball" in have:
        k = V((p["ball"][0], 0, p["ball"][1]))
        b.props.append(([k + v * .15 for v in BALL[0]], BALL[1], "steel"))
        for a in (V((1, 0, .4)), V((-.4, 0, 1))): b.ring(k, a, .1505, .007, "edge")
    if "target" in have:
        x, z = move["target"]; b.disc(V((x, 0, z)), V((1, 0, 0)), .17, .03, "steel")
    if "box" in have:
        x0, x1, z = move["box"]; b.block(x0, x1, -.30, .30, 0, z, "steel")
        for h in (z, .004): b.frame([V((x0, -.30, h)), V((x1, -.30, h)), V((x1, .30, h)), V((x0, .30, h))])
        for x in (x0, x1):
            for y in (-.30, .30): b.tube([V((x, y, 0)), V((x, y, z))], .011, "edge", seg=10)
    if "wall" in have:
        x, z = move["wall"], 2.0; b.block(x, x + .03, -.42, .42, 0, z, "mat")
        b.frame([V((x, -.42, 0)), V((x, .42, 0)), V((x, .42, z)), V((x, -.42, z))])
    if "rig" in have:
        z = move["rig"]; b.tube([V((0, -.62, z)), V((0, .62, z))], .017, "edge")
        for y in (-.62, .62): b.tube([V((0, y, 0)), V((0, y, z + .03))], .022, "steel")
    if "rope" in have:
        a = ray(p["rope"]); w = (palms[0].y - palms[1].y) / 2; pts = []
        for i in range(49):
            u = math.pi * i / 48; pts.append(c - Y * w * math.cos(u) * (1 - .25 * math.sin(u)) + a * .985 * math.sin(u) ** .7)
        b.tube(pts, .008, "edge", seg=8)
        for q in palms: b.tube([q - Y * .05, q + Y * .05], .016, "steel")
    if "bench" in have:
        b.block(-.87, .24, -.145, .145, .39, .45, "steel")
        b.frame([V((x, y, .404)) for x, y in ((-.87, -.145), (.24, -.145), (.24, .145), (-.87, .145))], .007)
        for x in (-.72, .12):
            b.block(x - .04, x + .04, -.04, .04, .045, .39, "steel")
            b.block(x - .05, x + .05, -.25, .25, 0, .05, "steel")
    if "rower" in have:
        b.block(-.98, .62, -.045, .045, .20, .25, "steel"); b.frame([V((-.98, -.047, .252)), V((.62, -.047, .252)), V((.62, .047, .252)), V((-.98, .047, .252))], .007)
        b.block(hip.x - .15, hip.x + .11, -.15, .15, .255, .295, "steel")
        b.frame([V((hip.x - .15, -.15, .29)), V((hip.x + .11, -.15, .29)), V((hip.x + .11, .15, .29)), V((hip.x - .15, .15, .29))], .008)
        b.block(-.94, -.89, -.16, .16, 0, .20, "steel"); b.block(.80, .86, -.18, .18, 0, .20, "steel")
        wheel = V((.86, 0, .42)); b.disc(wheel, Y, .25, .12, "steel"); b.ring(wheel - Y * .062, Y, .12, .008, "edge")
        for q in ankles:                                       # the foot plates
            n = ray(p["pitchL"]); u = n.cross(Y); k = q - u * .098 + n * .05
            b.tube([k - n * .15, k + n * .15], .02, "steel")
        b.tube([c - Y * .20, c + Y * .20], .016, "steel"); b.tube([c, wheel + V((-.10, 0, .16))], .006, "edge", seg=8)

# --- the scene
sc = bpy.context.scene
for o in list(bpy.data.objects): bpy.data.objects.remove(o)
r = sc.render; r.engine = "BLENDER_EEVEE"; r.resolution_x = r.resolution_y = PX; r.film_transparent = True
r.image_settings.color_mode = "RGBA"; sc.view_settings.view_transform = "Standard"
sc.eevee.taa_render_samples = 48; sc.eevee.use_raytracing = True
world = bpy.data.worlds.new("w"); sc.world = world; world.use_nodes = True
world.node_tree.nodes["Background"].inputs[0].default_value = (.55, .62, .75, 1)
world.node_tree.nodes["Background"].inputs[1].default_value = .22

def mat(name, color, rough=.5, emit=0, attr=False):
    m = bpy.data.materials.new(name); m.use_nodes = True; n = m.node_tree.nodes; l = m.node_tree.links
    s = n["Principled BSDF"]; s.inputs["Roughness"].default_value = rough
    s.inputs["Base Color"].default_value = color; s.inputs["Emission Color"].default_value = color
    s.inputs["Emission Strength"].default_value = emit
    if attr:
        a = n.new("ShaderNodeAttribute"); a.attribute_name = "work"
        x = n.new("ShaderNodeMix"); x.data_type = "RGBA"
        x.inputs[6].default_value = WHITE; x.inputs[7].default_value = LIME
        l.new(a.outputs["Fac"], x.inputs[0]); l.new(x.outputs[2], s.inputs["Base Color"])
        s.inputs["Emission Color"].default_value = LIME
        k = n.new("ShaderNodeMath"); k.operation = "MULTIPLY"; k.inputs[1].default_value = .22
        l.new(a.outputs["Fac"], k.inputs[0]); l.new(k.outputs[0], s.inputs["Emission Strength"])
    return m
MATS = {"skin": mat("skin", WHITE, .48, attr=True), "edge": mat("edge", LIME, .6, .75),
        "mat": mat("mat", MAT_COLOR, .8), "steel": mat("steel", STEEL, .45)}

def slab(x0, x1, hy, z0, z1, m):
    bpy.ops.mesh.primitive_cube_add(size=1, location=((x0 + x1) / 2, 0, (z0 + z1) / 2))
    o = bpy.context.object; o.scale = (x1 - x0, hy * 2, z1 - z0); bpy.ops.object.transform_apply(scale=True)
    v = o.modifiers.new("b", "BEVEL"); v.width = .01; v.segments = 8; o.data.materials.append(MATS[m])
x0, x1 = move["mat"]; hy = move.get("mat_y", .40)
slab(x0, x1, hy, -.022, 0, "mat"); slab(x0 - .014, x1 + .014, hy + .014, -.040, -.016, "edge")

# The frames, in playing order: there and back, or once around. The still one comes first.
n = move["frames"]
order = [i / (n - 1) for i in range(n)] if move["back"] else [i / n for i in range(n)]
if SHEET: order = [i / (SHEET - 1 if move["back"] else SHEET) for i in range(SHEET)]
elif move["back"]: order += order[-2:0:-1]
if not SHEET:
    k = min(range(len(order)), key=lambda i: abs(order[i] - move["still"])); order = order[k:] + order[:k]

# The camera frames the whole movement by itself.
az, elv = move.get("view", (-50, 12)); a, e = math.radians(az), math.radians(elv)
d = V((math.cos(a) * math.cos(e), math.sin(a) * math.cos(e), math.sin(e)))
right = V((-math.sin(a), math.cos(a), 0)); upv = d.cross(right)
pts = [V((x, y, -.04)) for x in (x0, x1) for y in (-hy, hy)]
for i in range(13):
    q = build(i / 12)
    for v, _ in q.parts: pts += v[::11]
    if i % 3 == 0:
        for v, _, _ in q.props: pts += v
flat = [(q.dot(right), q.dot(upv), q.dot(d)) for q in pts]
cu, cv, width = 0, 0, 4
for _ in range(12):                                            # what is nearer looks bigger, which moves the edges again
    away = width * 85 / 36
    us = [cu + (u - cu) * away / (away - w) for u, v, w in flat]; vs = [cv + (v - cv) * away / (away - w) for u, v, w in flat]
    cu, cv = (max(us) + min(us)) / 2, (max(vs) + min(vs)) / 2
    width = max(max(us) - min(us), max(vs) - min(vs)) * 1.08
target = right * cu + upv * cv
cam = bpy.data.objects.new("cam", bpy.data.cameras.new("cam")); sc.collection.objects.link(cam); sc.camera = cam
cam.data.lens = 85; cam.location = target + d * width * 85 / 36; cam.rotation_euler = (-d).to_track_quat("-Z", "Y").to_euler()

def light(az2, el2, power, size, color):
    q, w = math.radians(az + az2), math.radians(el2); c = V((-.1, 0, .7))
    v = V((math.cos(q) * math.cos(w), math.sin(q) * math.cos(w), math.sin(w)))
    o = bpy.data.objects.new("l", bpy.data.lights.new("l", "AREA")); sc.collection.objects.link(o)
    o.data.energy, o.data.size, o.data.color = power, size, color
    o.location = c + v * 3.2; o.rotation_euler = (-v).to_track_quat("-Z", "Y").to_euler()
light(-42, 48, 125, 1.6, (1, .98, .95)); light(60, 15, 28, 2.5, (.7, .82, 1)); light(165, 40, 150, 1.2, (.86, .93, 1))

def obj(vs, fs, m):
    me = bpy.data.meshes.new("o"); me.from_pydata(vs, [], fs); me.materials.append(MATS[m])
    o = bpy.data.objects.new("o", me); sc.collection.objects.link(o); return o

def skin(b):
    vs, fs = [], []
    for v, f in b.parts: k = len(vs); vs += v; fs += [tuple(k + j for j in q) for q in f]
    o = obj(vs, fs, "skin")
    m = o.modifiers.new("r", "REMESH"); m.mode = "VOXEL"; m.voxel_size = .0085
    m = o.modifiers.new("s", "SMOOTH"); m.factor = .5; m.iterations = 24
    me = bpy.data.meshes.new_from_object(o.evaluated_get(bpy.context.evaluated_depsgraph_get()))
    bpy.data.objects.remove(o); o = bpy.data.objects.new("body", me); sc.collection.objects.link(o)
    me.attributes.new("work", "FLOAT", "POINT").data.foreach_set("value", [
        max((smooth((1 - (inv @ (v.co - c)).length) / .16) for c, inv in b.muscles), default=0) for v in me.vertices])
    me.materials.clear(); me.materials.append(MATS["skin"]); me.shade_smooth()
    return o

os.makedirs(out, exist_ok=True)
done = {}
for i, t in enumerate(order):
    r.filepath = f"{out}/{i:03d}.png"
    if round(t, 5) in done:                                    # the way back shows the same frames
        with open(done[round(t, 5)], "rb") as a, open(r.filepath, "wb") as c: c.write(a.read())
        continue
    b = build(t); objs = [skin(b)]
    for v, f, m in b.props:
        o = obj(v, f, m)
        if len(v) > 8: o.data.shade_smooth(); o.modifiers.new("e", "EDGE_SPLIT").split_angle = math.radians(40)
        objs.append(o)
    bpy.ops.render.render(write_still=True); done[round(t, 5)] = r.filepath
    for o in objs: me = o.data; bpy.data.objects.remove(o); bpy.data.meshes.remove(me)
print("FRAMES", len(order))
