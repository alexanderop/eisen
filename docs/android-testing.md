# Where to test an Eisen change

Keep most decisions in pure Kotlin. For failures that depend on the order of Android callbacks,
test the adapter directly. Reserve full screen flows for what a lifter sees and does, and run a
device when the operating system or the packaged app can change the outcome.

## One example across the pyramid

When a lifter logs a set, several things can go wrong independently. Choose the first row that can
reproduce the failure. A new feature rarely needs a new test in every row.

| What could go wrong? | Where to test it | Evidence to assert |
| --- | --- | --- |
| A double tap logs the wrong number of reps | JVM, `WorkoutMachineTest` and `UpdateTest` | Send messages through `Steps.kt` with controlled times. Check the set and the save command. Add an invariant if it must hold for every sequence. |
| A file is half replaced on restart | JVM, `LocalFilesTest` | Interrupt a batch in a temporary directory, reopen and check every affected file. |
| An old success reports a newer failed write as saved | Robolectric, [PersistenceTest](../apps/android/app/src/test/kotlin/io/github/alexanderop/eisen/PersistenceTest.kt) | Finish worker I/O while holding main-thread callbacks. Check the acknowledgement, retry and read the actual files. |
| The lifter sees “Workout saved” while storage is full | Robolectric, `screens/RuntimeScreenTest` | Drive the real activity, check the error, tap Retry and verify the workout after reopening. |
| A rest alarm disappears when the process dies, or R8 breaks an entry point | Muted emulator, [workout journey](../.claude/skills/verify-eisen/features/workout.md) or `release-smoke` | Check the system notification after the kill or launch the minified APK. Recreating the activity alone cannot establish either. |

The writer tests also cover a failed plate save followed by a workout save. The pending plate must
reach disk alongside the workout even when the workout command says nothing about food. Using the
real writer with a [paused main looper](https://robolectric.org/javadoc/4.18/org/robolectric/annotation/LooperMode.Mode.html)
makes the ordering reproducible without sleeps, manual taps or a second writer at app startup.

## What the suite costs

Local snapshot on 2026-12-13, including the two writer tests. All 1,046 tests passed.
These groups describe what ran. The Gradle task name alone makes every one look like a unit test.

| Group | Cases | Sum of reported case times |
| --- | ---: | ---: |
| JVM domain, update examples, fixtures and file tests | 950 | 1.82 s |
| Seeded walk through `update` | 1 | 16.56 s |
| Architecture and source rules | 14 | 3.31 s |
| Robolectric writer integration | 2 | 1.62 s |
| Robolectric screen harness, including runtime checks | 79 | 15.42 s |

The walk covers 480 seeds × 300 turns plus interleaved messages. Its failure report shrinks the
sequence. Every file a walk writes is also read back and must hold the same data
(`SavedFileRules.kt`), because loading silently drops what is outside its limits. Keep that coverage in the full check. For quick feedback during an edit, run the relevant
class first. The times above sum JUnit XML `testcase` durations from one run, including startup costs
where charged. They exclude emulator journeys. The whole local check took 51.2 s including lint and
the debug build. Use repeated measurements before changing the suite for speed.

From the repository root with the Android JDK and SDK configured, run a focused check and then the gate.

```sh
(cd apps/android && ./gradlew :app:testDebugUnitTest --tests '*PersistenceTest')
bin/check
```

## Signed APK verification

See [Signed APK verification](android-release.md) for the release checks and local commands.

## Next improvements, in priority order

1. **Try one visual regression check.** The [layout journey](../.claude/skills/verify-eisen/features/layout.md)
   records a real failure where large text displaced the rest countdown and controls. Start with
   one deterministic rest screen at 2× font size. Verify that a deliberately clipped countdown
   fails the comparison and an unchanged render is stable on CI before growing the image set.
   Keep the emulator checks for actual touch bounds and system layout.
2. **Keep the fast feedback loop.** If the full check gets slower, profile the seeded walk before
   removing screen tests. Keep all seeds, invariants and shrinking in the gate.

## How other Android teams split the work

- [Android's testing strategy](https://developer.android.com/training/testing/fundamentals/strategies)
  distinguishes units, components, features, applications and release candidates. Scope and execution
  environment are separate choices. [Android's Robolectric guidance](https://developer.android.com/training/testing/local-tests/robolectric)
  explains why device behavior still needs a device.
- [Loop Habit Tracker](https://github.com/iSoron/uhabits/blob/dev/build.sh) separates its core build
  from medium and large instrumented tests. Eisen already has a similar separation through pure
  packages, architecture checks and emulator journeys.
- [Now in Android's testing guide](https://github.com/android/nowinandroid/wiki/Testing-strategy-and-how-to-test)
  uses fakes for isolated behavior and screenshot comparisons for visual changes. It also documents
  host differences when generating reference images. [Android's screenshot guidance](https://developer.android.com/training/testing/ui-tests/screenshot)
  explains why a small, deliberately chosen set is easier to review.
- [Slack's Android team](https://slack.engineering/android-ui-automation-part-1-building-trust/)
  describes starting UI tests in prepared states and limiting them to the interaction under test.
  Eisen's shared fixtures and recorded food responses already serve this purpose.
