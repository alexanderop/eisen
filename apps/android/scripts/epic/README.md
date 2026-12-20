# Android architecture measurements

Issues #4, #6, #7 and #8, 20 December 2026. Pixel 8 AVD `eisen361`, Android 16 API 36,
Google APIs arm64, BE4B.251210.005/14574095. Minified, non-debuggable local release
1.0.0 (1), debug signing key. Baseline 56c3a18. Each experiment used its own application
ID and synthetic data. The build script copies a Git revision into a temporary directory.
It substitutes logging for rest sound and vibration. No probe runs in the shipped app.

From the repo root, set JAVA_HOME, ANDROID_HOME and ANDROID_SERIAL for a disposable emulator.
Run one probe at a time. Leave the screen on, keep the host idle and start each with a fresh install.

```sh
mode=storage  # or life, frames, counts
python3 apps/android/scripts/epic/build.py "$mode"  # optional second argument 56c3a18 for baseline
# Use the APK path printed last
pkg=io.github.alexanderop.eisen.probe.$mode
adb install -g "$apk"
adb shell am start -n "$pkg/io.github.alexanderop.eisen.MainActivity"
# After collecting results, remove only that probe
adb uninstall "$pkg"
```

## #7 · Rest clock

Use Workout A → All exercises → Workout overview. Log five reps, choose Next set,
log the second set, minimise the clock. Scroll down and up twice (45% of the viewport
per gesture, 600 ms pauses), dismiss the clock and repeat. Both sets stayed at five
reps, the third remained empty, and the list scrolled in both directions. Run these
commands around each sequence on the frames build.

```sh
adb shell dumpsys gfxinfo "$pkg" reset
# Perform the four scrolls
adb shell dumpsys gfxinfo "$pkg" framestats > /tmp/frames.txt
python3 apps/android/scripts/epic/frames.py /tmp/frames.txt
```

Android retains a rolling window. Times below are milliseconds from intended vsync
to frame completion for flag-zero frames. Each row is a single sample window.

| Version | Clock | Frames | Median | p95 | Past deadline |
| --- | --- | ---: | ---: | ---: | ---: |
| Baseline | Off | 89 | 19.13 | 63.57 | 20 |
| Baseline | On | 119 | 25.48 | 29.97 | 1 |
| Deferred tint draw | Off | 85 | 17.64 | 23.71 | 9 |
| Deferred tint draw | On | 119 | 24.10 | 26.78 | 0 |

The no-clock windows also varied substantially. These emulator timings cannot establish
a general speedup. The repeatable difference was in the separate counts build.
Use `adb logcat -v epoch -s Recompose:I` and tally each name in ten stationary seconds
after transitions settle. The probe adds a Compose SideEffect to count successful
compositions. No counters ran in the frame build.

| Component | No rest, before / after | Rest, before / after |
| --- | ---: | ---: |
| WorkoutScreen | 10 / 10 | 10 / 10 |
| ExerciseCard | 30 / 30 | 30 / 30 |
| SetsGrid | 30 / 30 | 30 / 30 |
| ModeSwitch | 0 / 0 | 0 / 0 |
| RestBand | 0 / 0 | 466 / 10 |

The workout clock yields to RestClock while resting. Both change Model.now once
a second. WorkoutScreen receives the model and creates ordered rows, last-set lists
and controls for each visible card. The same three cards and grids recomposed on
each tick either way. The mode switch reads the mode and was skipped. No evidence
justified changing the list API. RestBand read the animated fraction in composition
to size a background box. Reading it in drawBehind keeps the animation smooth while
the clock text and controls update once a second. The tint still starts at the leading
edge, including RTL, and its width is clamped through spring overshoot.

## #6 · Five years of history

Run storage and capture `adb logcat --pid=$(adb shell pidof "$pkg") -s EisenStorage:I`
until `ui done`. Seed 6 generates 100 workouts, 2,000 sets and 1,000 diary entries
(276,570 bytes) or 1,000 workouts, 20,000 sets and 10,000 entries (2,712,793 bytes).
The benchmark uses a disposable cache directory. It measures read, decode and
validation, or encode and staged disk write including sync and atomic rename.
The full LocalFiles operation is a separate measurement, so columns need not sum.
Five warmups, 30 measured repetitions, nearest-rank percentiles. Values are median / p95 in ms.

| Dataset | Operation | JSON | Disk | Full LocalFiles | Final bytes |
| --- | --- | ---: | ---: | ---: | ---: |
| Small | Open | 6.66 / 15.07 | 0.15 / 0.79 | 9.77 / 15.73 | 276570 |
| Small | Set | 1.65 / 2.90 | 0.87 / 2.65 | 2.59 / 6.06 | 276585 |
| Small | Meal | 1.47 / 2.30 | 0.86 / 1.07 | 2.31 / 2.68 | 303951 |
| Large | Open | 45.87 / 50.30 | 0.98 / 1.36 | 48.28 / 55.46 | 2712793 |
| Large | Set | 15.93 / 16.90 | 2.68 / 3.36 | 19.03 / 21.11 | 2712808 |
| Large | Meal | 16.03 / 17.24 | 2.51 / 4.59 | 18.50 / 19.39 | 2742168 |

For writes the probe fills or edits a set, then logs meal items and edits their
saved portions. It verifies equality after reopening each batch. Both datasets
passed round trips and all five recovery cases. An incomplete stage preserves the
previous file and the next save succeeds. A committed batch replays even if one
file was already installed. A torn primary file reports DAMAGED. There is no
automatic fallback copy. These are simulated interruption states on real storage.

### UI latency

After the disk probe finishes, UiProbe resets the seed between iterations. It uses
Eisen.restart, logs a set and adds a saved meal through the actual dispatcher.
The interval ends at Android's next window frame commit callback. This is a proxy
for visual feedback, excluding physical input, display scanout and animation completion.
A warm runtime restart includes synchronous reopening and initial composition. It
does not measure process startup. Writes run on the Persistence worker. The UI samples
are independent of the disk samples and cannot be subtracted from them.

| Dataset | Reopen | Log set | Add saved meal |
| --- | ---: | ---: | ---: |
| Small | 23.71 / 30.48 | 27.89 / 44.19 | 57.41 / 64.88 |
| Large | 63.09 / 71.13 | 24.52 / 27.99 | 97.35 / 100.69 |

20 measured repetitions per size after two warmups. Each log line beginning
`ui small` or `ui large` gives the three milliseconds in table order. Sort each
column independently and take ranks 10 and 19. The page cache was warm throughout.
Emulator results should be checked on target hardware before making latency guarantees.

## #8 · Keep snapshots and the existing preferences

JSON processing dominates disk time. A large save costs about 19 ms on the
single writer and set feedback did not slow down with history size. The food
screen took about 40 ms longer to reflect an addition. Profile its computations
and rendering on hardware first. A database would still need to populate the full
model for today's selectors. There is no demonstrated save backlog or evidence
that changing the storage layer would remove that delay. No Room prototype or
migration is warranted by this run. Revisit if device traces show writes queuing
or opening the full history blocking the first useful screen.

Elm owns live state. Persistence serializes Cmd.Save snapshots, tracks outstanding
revisions and acknowledges only the latest. LocalFiles owns the durable snapshot.
Keep version 9 and the existing backupJson/loadState import path. Exports omit
pending nutrition writes and the device clock epoch. No migration or rollback
step is needed for this change.

If a future benchmark justifies a Room experiment, isolate one collection in a
disposable build. Compare the same inputs including model reconstruction. Before
any rollout, import into a transaction keyed by stable IDs and mark completion
only after validating counts and a round trip. Interrupted imports must leave
the original snapshot authoritative and restart safely. Switch to one authoritative
writer at cutover. Deliver reads, failures and confirmations to Elm through messages,
keeping Android types outside update. Retain the old snapshot until a compatible
export of newer writes is verified. Rollback must materialize those newer writes
in the old format before switching back. Exercise backup import on both sides.

Rest deadlines live only until dismissal or the end of the workout, but receivers
need them after process loss. Health sync opt-ins, notification onboarding and
the last timer page survive across sessions on this installation. Workout settings
travel with the user's backup. No observed preference consistency failure or
latency justifies adding DataStore or moving these lifetimes into one store.

## #4 · Recovery on a real Android runtime

EisenApp starts the process singleton before MainActivity, services and receivers.
Activity recreation keeps that model. MainActivity saves navigation, the open
workout flag, routine draft and pending photo in the Android bundle. Compose
rememberSaveable values can follow the task. Local remember values, transient
dialogs and undo state are not durable. Starting a new task cannot rely on its
predecessor's saved bundle.

onStop sends Background and Sub.kt drops the visible rest clock. The deadline
is independent of the display ticks. RestSystem schedules warning and completion
alarms, and RestReceiver dispatches their messages even if the app must start
again. Persistence loads the active workout from eisen.json and the deadline from
Prefs. init reconciles them and reschedules only future alarms. An expired rest
can refresh its notification without playing a cue. Android now receives
FLAG_ONLY_ALERT_ONCE on that notification, preventing a second heads-up alert
when the same completion is posted again. RestNotificationTest failed before
that change. UpdateTest covers expired, future and orphaned rests.

Run the life build on a clean install with notifications granted. It logs the
first set after three seconds and calls Activity.recreate three seconds later.
Watch `adb logcat -s Epic:I`. After the second Activity appears, press Home.
The probe kills its own background process after 1.2 seconds. Wait five seconds,
reopen, then press Home again and stay away until five seconds past the logged
deadline. Reopen, background once more and reopen after five seconds. Check
the process IDs, set count, end time, cue logs and the next available set.
This simulates process death, preserving the task and alarms. Android force-stop
also removes alarms and leaves the package stopped until manually started.

Verified on the emulator above. PID 7290 logged one set at 1797776343553 ms
and recreated the Activity three seconds later. PID 7357 reopened with the same
deadline (1797776433553 ms) and one set. The screen showed 1:16 remaining at
the capture. After the second background kill, PID 7412 delivered one ten-second
warning, one completion at deadline +4 ms and one vibration command. Returning
at +4.93 s and cold reopening in PID 7498 at +13.65 s left set two ready and
set one at five reps. No cue replayed or banner reappeared on the cold reopen.
These counts are muted command logs, not acoustic measurements.
