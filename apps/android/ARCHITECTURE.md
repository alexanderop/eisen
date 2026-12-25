# Eisen Android: architecture

The app follows The Elm Architecture. One immutable `Model`, one `update` function that is the only
place it changes, side effects as plain data (`Cmd`), and a small runtime that carries them out.

```
            Msg (a tap, an alarm, a widget intent, an answer from Health Connect)
             │
             ▼
   update(msg, model, env) ──────────────► Cmds ──► runtime adapters ──► may send a Msg back
   app/elm/Update.kt                                (file, alarms, cues, Health Connect,
   pure, no Android                                  widget, shortcuts, snackbars, UI events)
             │
             ▼
          Model ──► view(model, dispatch)      MainActivity → screens in feature/*/ui/
             │
             └──► subscriptions(model): Set<Sub> ──► runtime starts/stops sources (the rest and hold clocks)
```

## Packages

Code is sorted by feature, under `io.github.alexanderop.eisen`:

```
core/               the pure kernel every feature uses: units, typed numbers, the exercise catalogue, motions
core/ui/            the shared Compose kit: components, formats, haptics, motion tiles, reorder, theme, wheel
feature/<name>/     a feature's pure code         workout, timer (+ boxing, wod), progress, share, awards
feature/<name>/ui/  its screens                   workout, timer, progress, share, history, home, settings, health, awards
feature/<name>/platform/  its Android side        workout (rest), timer, home (shortcuts), health
app/elm/            the program: Model, Msg, Cmd, Sub, update, selectors, the workout machine
app/state/          AppState, its JSON, migrations and loadState
app/runtime/        Eisen (the runtime), storage, snackbars, EisenApp
```

`MainActivity` (root package) and `widget/NextWorkoutWidget` keep their old class names on purpose:
Android stores them outside the app (the launcher icon and pinned shortcuts point at the activity, a
placed widget at its provider), and a new name would drop the lifter's home-screen widget on update.

A package segment `ui`, `platform` or `runtime` is Android code; everything else under `core`,
`feature` and `app` is pure. `ArchitectureTest` checks on the compiled classes:

1. `core` depends on nothing else of the app; `core.ui` only on `core`.
2. Pure code uses no `ui`, `platform` or `runtime` package and nothing from `android..`, `androidx..`,
   `java.io..`, `java.net..`.
3. A feature's pure code uses `core`, its own feature and the features in the test's `featureEdges`
   table, never `app`.
4. A feature's `ui` uses its own feature, `core`, `core.ui`, `app.elm`, `app.state`, other features'
   pure code through `featureEdges` and their `ui` through `uiEdges`. Never another feature's
   `platform` or `runtime`.
5. Only `app.elm` and `app.state` among the pure code know the features together.
6. No cycles between features.

Every table entry carries its reason, and a test fails when one is no longer used. Adding an edge is
a decision: first ask whether the code belongs in `core` or in the program. `RulesTest` checks the
source of every pure package as well: no `!!`, no `throw`, no clock, no dice, no Android or IO import.

## The four types

| Type | File | What it is |
| --- | --- | --- |
| `Model` | `app/elm/Model.kt` | Everything that decides behaviour: the saved `AppState` (its JSON and `STATE_VERSION` are shared with the PWA), the workout `Session`, the rest and its full screen, the hold timer, `lastChanges`, ticked warmups, the reps question, the settling exercise, navigation, Undo data, Health Connect, notifications, `dataNotice`, `visible` and `now`. `Flags` and `init` make the first one. |
| `Msg` | `app/elm/Msg.kt` | Everything that can happen, grouped: `Workout(event)`, `WorkoutScreen`, `Nav`, `Home`, `Routines`, `Exercises`, `History`, `LiftGoals`, `Settings`, `Data`, `Hold`, `Rest`, `Health`, `App`. Named after what happened, not what to do. |
| `Cmd` | `app/elm/Cmd.kt` | A side effect as data: `Save`, the rest's alarms, notifications and cues, the hold timer's `Beep`, `After(millis, msg)`, `Health(job)`, `RefreshHomeSurfaces(widget, shortcuts)`, backups, and `Ui(event)` for what the screen does once (snackbar, haptic, permission dialog, share sheet). |
| `Sub` | `app/elm/Sub.kt` | A source that sends Msgs while the model asks for it. `RestClock`, a tick per second while a rest runs and the app shows, and `HoldClock`, a tick per second while the hold timer of a timed set is open. |

The rest of `app/elm/`:

- `Update.kt`, `UpdateData.kt`, `UpdateTimer.kt`, `UpdateWod.kt`: `update` and its sub-updates, plus `follow`, which adds what every
  change brings along: `Save` when the saved state changed, Health Connect following the history,
  `RefreshHomeSurfaces` when the widget or the shortcuts would look different.
- `Selectors.kt`: what screens read besides fields (`nextRoutine`, `progressOf`, `showsWorkout`, ...).
- `HomeSurfaces.kt`: `widgetContent(state)`, `shortcutsOf(state)` and the dated
  `wellnessWidgetContent(model)` projection in WellnessWidgets.kt, what the widgets and launcher shortcuts show.
  The diary widgets also render from the dated model on Android’s periodic update (including when the activity is shut).
- `WorkoutMachine.kt`: the workout state machine. `update` delegates `Msg.Workout(event)` to it
  (Elm's nested update). Every state lists every event, so a new event does not compile until each state
  says what it does with it.

### A feature's own machine: the online food search

A part of a feature with its own states, events and effects can live in the feature's pure code as a small machine
that never sees the `Model`. The online food search is the first: `feature/food/OnlineSearch.kt`.

```
searchAfter(online, sent, event, now, newRequest) -> SearchStep(online, sent, request?)
```

The runtime supplies the clock and a request ID generator. Only an accepted submission consumes an ID.

| Layer | Owns |
| --- | --- |
| `feature/food` `searchAfter` | every decision: the shortest query, one request per running query, the rate limit, which answer counts |
| `app/elm` `onlineAfter` | what crosses features: no search without the add screen, `FoodModel.searches`, ids from `Env`, a `SearchRequest` becomes `Cmd.SearchFoods` |
| `app/runtime` + `FoodRequests` | Android I/O: the one search job, its cancellation, the answer back as `Msg.Food.Searched` |

Worked example, milk then oats then milk again (`OnlineSearchTest`, `FoodUpdateTest`):

1. `SubmitSearch` on "milk": `searchAfter` asks `newRequest()` for `r1`, shows `Searching("milk", r1)` and returns
   `SearchRequest(r1, "milk")`. `onlineAfter` sends `Cmd.SearchFoods("milk", r1)`; the runtime starts its job.
2. "oats", then "milk" again: `r2`, then `r3`. Each new `Cmd.SearchFoods` cancels the job before it, and
   `syncSources` cancels any job whose request the model no longer waits for.
3. The answer of `r1` still arrives (it was on the wire). `Searched(r1, ...)` meets `Searching("milk", r3)`:
   another request, so the model comes back the same. Matching by the query "milk" would have shown it.
4. `Searched(r3, Found)` shows `Results("milk", hits)`.

The same query text can identify several requests. Each request gets a unique ID from `Env.newId`.
Tests can supply predictable IDs without relying on a global counter.

The runtime holds one `FoodRequests`, made by `OpenFoodFactsClient.requests`. The search job ends with its answer,
the next search, or when `syncSources` sees the model no longer waits for its request (the add screen closed, an
answer shown); `restart` closes them all. A cancelled job never answers, so a search the lifter left never shows as
offline. Cancellation reaches the read: `cancellableGet` returns at once and disconnects the blocked
`HttpURLConnection`. A barcode lookup is a job of its own on `Dispatchers.IO`, never queued behind a search.

The next candidate is the barcode lookup (`lookupAfter`): the same shape of state, rate limit and an answer matched
to what was asked. Extract it only if the move makes `UpdateFood.kt` shorter, as this one did.

`Env(now, newId)` is passed into `update` with every Msg. Elm would ask for the time and new ids with a
Cmd; one value is simpler here and keeps `update` pure, since a test passes its own.

## The runtime and the adapters

`app/runtime/Eisen.kt` is the only impure part of the logic. It holds the model as Compose state, runs
`update` on the main thread for each Msg passed to `dispatch`, carries out the Cmds, and starts or stops
the `Sub`s that `subscriptions` asks for. The clock and `UUID` are read only here.

| Where | Adapter |
| --- | --- |
| `app/runtime/Storage.kt` | the state file, Android preferences, backup files |
| `app/runtime/Snackbars.kt` | the one snackbar queue |
| `feature/workout/platform/` | alarms, the countdown service and notifications (`RestSystem`, `RestService`), cues and vibration (`Cues`), the alarm receiver |
| `feature/timer/platform/` | the interval timer's service, notification, voice and beeps (`TimerSystem`, `TimerSounds`) |
| `feature/health/platform/HealthSync.kt` | Health Connect |
| `feature/food/platform/` | Open Food Facts (`OpenFoodFactsClient`, its jobs in `FoodRequests`), the barcode scanner, the label and dish readers |
| `feature/home/platform/`, `widget/` | the launcher shortcuts and the debounce of widget and shortcuts (`HomeSurfaces`); the widgets themselves (`widget/NextWorkoutWidget`, `widget/WellnessWidget`), what they draw with (`widget/WidgetKit.kt`) and the pictures of the widget picker (`WidgetPreviews`) |
| `MainActivity` | the one-shot `UiEvent`s: haptics, permission dialogs, the share sheet |

An adapter does what its Cmd says and nothing else. If it needs an `if` that decides behaviour (which
shortcuts, whether a cue may beep, what an unreadable file means), the decision belongs in `update` and
travels in the Cmd. Plumbing stays in the adapter: the widget's 600 ms debounce, the phone's shortcut
limit, comparing the shortcuts against what the launcher already has.

Process entry points only translate an Android callback into a Msg: `MainActivity`, `EisenApp`,
`RestReceiver`, `RestService`, `NextWorkoutWidget`, `HealthRationaleActivity`. They are the only places
outside `app/runtime/` that touch `Eisen.model` or `Eisen.dispatch`.

## Views

A composable is a function of the model (or the slice it needs) and `dispatch: (Msg) -> Unit`, or of
narrower lambdas for leaf components. It reads no global and no clock: the time comes from `model.now`,
which `update` refreshes on `App.Foreground`, on every change of screen (`Nav`, a workout that starts,
asks to discard, or ends) and every second during a rest. Frame clocks for animations are fine.

### Model or `remember`?

- **Model**: anything that decides behaviour or has to survive. The saved data, the workout session,
  the rest, what an Undo can bring back, the tab and whether the workout shows, notices that stay
  on screen, the exercise that holds its place on the workout screen for a moment (`settling`: it
  decides the order of the list, and its timer is a `Cmd.After`).
- **`remember` / `rememberSaveable`**: pure presentation. Scroll position, animations, the text being
  typed before it is sent, a sheet whose opening has no other consequence.

If you are unsure: would a test of the feature need it? Then it belongs in the Model.

### `LocalHapticsEnabled`, the one environment value

Small presentation haptics (a stepper tick, a drag tick) fire from the view with `rememberHaptics()`.
They need the lifter's "Vibrate on taps" setting, deep inside sheets and rows that otherwise only need
a number and a callback. `MainActivity` provides it once from `model.state.settings.haptics`, the way a
theme is provided, instead of handing it through every layer. It is read-only and comes from the model,
so the view still reads no global. Haptics that belong to a behaviour (a logged set, a finished workout,
the discard warning) do not use it: they come from `update` as `UiEvent.Haptic`.

## Adding a feature

Example: a "Skip warmups" button on the workout screen.

1. **Msg**: `data object SkipWarmups : WorkoutScreen` in `Msg.kt`. Carry only what the screen knows; time
   and new ids come from `Env`.
2. **update**: in `workoutScreen` (`Update.kt`), return the new model and the Cmds:
   ```kotlin
   Msg.WorkoutScreen.SkipWarmups -> model.copy(warmupDone = allWarmupKeys(model)).only()
   ```
   (`allWarmupKeys` would be a new selector in `Selectors.kt`.)
   A Msg that makes no sense right now returns the same model and no Cmds. Saving, Health Connect and
   the widget follow by themselves in `follow`: do not add those Cmds by hand.
3. **Cmd and adapter** (only if Android has to do something): add a `Cmd` (or a `UiEvent` for something
   the screen does once) and handle it in `Eisen.execute`. The `when` is exhaustive, so the compiler
   points there. If the adapter has an answer, it dispatches a Msg.
4. **view**: `onClick = { dispatch(Msg.WorkoutScreen.SkipWarmups) }`.
5. **test**: send the Msg through `update` and assert the model and the Cmds (below).

## Testing

Everything testable goes through `update` alone. `app/src/test/.../Steps.kt` has a small driver:

```kotlin
val step = started().send(WorkoutEvent.TapSet(0, 0))      // Msg.Workout(...) through update
assertEquals(RestState(LATER, LATER + 90_000, "All reps done."), step.model.rest)
assertTrue(Cmd.ScheduleRestAlarms(LATER + 80_000, LATER + 90_000) in step.cmds)
assertIgnored(stepOf(), Msg.Rest.Extend)                  // same model back, no Cmds
```

- `WorkoutMachineTest`: the workout machine.
- `UpdateTest`: every other Msg group, `init` and `subscriptions`. It ends with a property test that
  sends thousands of random Msgs (sensible and stale ones) and checks the rules after each: `update` is
  pure, the workout belongs to the session, `Save` comes exactly when the saved state changed,
  `RefreshHomeSurfaces` exactly when the widget or the shortcuts changed, there is always a next
  workout, and routines only hold known exercises, each once.
- `HomeSurfacesTest`: what the widget and the shortcuts show.

Run `./gradlew :app:testDebugUnitTest` from `apps/android`.

### Shrinking a failing sequence

Use Kotest Property inside a JUnit test when you can describe the expected result independently.
`WeightPropertyTest` compares the real update loop with a calendar keyed by day. Generate a list
of complete edits so Kotest can remove steps while shrinking a failure. Keep the model and
calendar inside `checkAll` so each attempt starts fresh. The longer seeded walks still cover
interactions across features.

From `apps/android`, replay the fixed seed with
`./gradlew :app:testDebugUnitTest --tests '*WeightPropertyTest'`. To explore another sequence,
change the seed in `PropTestConfig`. On failure, look in `app/build/reports/tests/testDebugUnitTest/index.html`
for the shrunk input. Turn it into a focused regression test and keep the property.

## Threads

`Eisen.dispatch` may be called from any thread. It hops to the main thread and takes Msgs one after
the other in arrival order. At startup `EisenApp` calls `Eisen.begin`. A worker recovers any
interrupted commit, reads the files and builds the initial model. Events wait until it is ready.
Receivers use `goAsync` and `Eisen.afterOpen`. A sticky service can show a temporary notification
while the files open. Once open, main-thread dispatch updates the model synchronously.

`Persistence` sends each batch of snapshots to one writer. `LocalFiles` stages replacements in the
same directory and publishes a replayable commit marker for multi-file changes. The UI acknowledges
a save only after the latest batch succeeds. Read failures leave existing data untouched. A failed
write retains the latest snapshots for retry. The screen harness waits for this writer and reads
the committed file for assertions.

## Device evidence

[Workout recovery, rest rendering, storage benchmarks and the persistence decision](scripts/epic/README.md)
include the disposable build commands and measurements for issues #4, #6, #7 and #8.
