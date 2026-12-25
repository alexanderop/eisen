---
name: exercise-figures
description: Make or change the animated 3D figures that show an exercise in Eisen, white with the working muscles in lime. Use to add a figure for an exercise, fix a movement, change the figure's look or camera, add equipment, or render them again. Skip for food pictures, exercise photos and feature videos.
---

# Make an exercise figure

The figure is code: a body built from numbers, posed by a few keyframes and rendered by Blender without a window.
Nothing is drawn by hand or by an image model, so every figure has the same body, light and style.

**Keep it original.** Look at how people do the movement. Never feed, trace or convert another product's clips or
models, such as MoveKit's. Their license does not allow it, and this repository is public.

Needs `brew install --cask blender` and `brew install ffmpeg webp`.

## Add a movement

1. **Keys.** Add an `add("<name>", ...)` to the collection it belongs to: [body.py](scripts/body.py) for bodyweight and
   core, [bells.py](scripts/bells.py) for kettlebells and dumbbells, [gym.py](scripts/gym.py) for barbells, the bench and
   the pull-up bar. The benchmarks' own are in [moves.py](scripts/moves.py), whose top explains every field.
   Start from the closest existing movement. Two to four keys do for most. Later keys only name what changes.
   - Returns the way it came (squat, press): `back=True`, and the keys end in the middle of the repetition.
   - Goes around (run, burpee, clean): leave `back` out. The last key flows into the first.
   - `work` names the muscles to light, two or three: chest, back, shoulders, biceps, triceps, abs, lower back,
     glutes, quads, hamstrings, calves.
   - `still` is the moment (0..1) that identifies the exercise without motion. The file starts there.
   - `view=(around, above)` turns the camera, which frames the movement by itself. -50 looks from the front. Use about
     -110 when the glutes or hamstrings work and -128 for the back, so that the lit muscles face the camera.
   - `props`: barbell, kettlebell, ball, db-pair, db-right, db-switch, bench, target, box, wall, rig,
     rope, rower. With `grip=True` the hands close, and a
     bar or bell follows them. New equipment goes in `equip` in [figure.py](scripts/figure.py): graphite with a lime edge.
2. **Look.** Run `.claude/skills/exercise-figures/scripts/render --sheet <name>` and open the picture it prints. It
   takes about ten seconds. Check that:
   - someone who trains would name the exercise, and the order and depth of the movement are right;
   - feet and hands stand on the floor, and nothing passes through the floor, the body or the equipment;
   - no knee or elbow bends the wrong way, and the joints do not jump between two pictures;
   - the lit muscles are visible in at least part of the movement, and nothing is cut off at the edge.
3. **Render.** Run `scripts/render <name>` (without `--sheet`) for the finished loop in
   `apps/web/src/assets/figures/<name>.webp`: 480 px, 20 frames a second, usually 80 to 300 KB. Without a name it
   renders all of them, which takes several minutes. Run that in the background.
4. **Connect.** Add the exercise and its figure to
   [AdditionalExercises.kt](../../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/core/AdditionalExercises.kt),
   its muscles to `Muscles.kt`, and its equipment, pattern and amount to
   [Movements.kt](../../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/feature/timer/wod/Movements.kt), so
   that Find a workout can suggest it. `WorkoutIdeasTest` fails while one of them is missing. Two exercises may share a
   figure. Only the benchmark movements in `Motions.kt` still have a flat strip in `assets/motions`.
5. **Prove.** Run `bin/verify --class MotionsTest`, then look at the figure moving in the app: Train → Timer → a WOD with
   the exercise → tap its row. Follow [verify-eisen](../verify-eisen/SKILL.md) for the emulator.

## Where the app shows it

`ExerciseMotion` in [Motion.kt](../../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/core/ui/Motion.kt)
shows the figure from 80 dp and the flat strip below that, where thin limbs are hard to read. The banner of a WOD uses the
figure too. It stands still off screen, while paused and when the system's animations are off.

## Change the look of all figures

Body, colours, light and equipment are in `figure.py`. Try the change with `--sheet` on `air-squat`, `push-up`,
`pull-up` and `deadlift`, which cover standing, lying, hanging and a barbell. Then render all of them, so that no two
figures differ in style.

## Traps

- **Two Blenders at a time.** Six at once froze the Mac's graphics driver for good, without an error. If a render stops
  making progress, end its `blender` process and render that movement again.
- Smoothing takes about a centimetre off every surface. Thin parts, soles and palms are modelled bigger for that reason.
- A limb that cannot reach its target stops short instead of stretching. If a hand misses the bar, move the shoulder.
- Angles are not wrapped: from -140 to 20 an arm swings down and forward, from 220 to 20 up and over.
