# Is Eisen ready for Google Play?

22 December 2026 · Android f8dfee7 · [Try the proposed first visit](play-store-ux.html)

**Not yet.** The training flow is in good shape. Store requirements, first launch and a few
accessibility gaps need work. Production code is unchanged.

Paths are relative to `apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/`
unless they start with `res/`, `AndroidManifest.xml` or `build.gradle.kts`.

## A. Needed for the store

| # | Current state | Change | Check |
| --- | --- | --- | --- |
| A1 | No public privacy policy. The text opens only from Health Connect (`feature/health/platform/HealthRationaleActivity.kt:29`). [Rule](https://support.google.com/googleplay/android-developer/answer/16679511) | Host one policy. Link it in About, the listing and Health Connect. | Screen test opens it from About |
| A2 | Check for updates opens GitHub downloads (`feature/settings/ui/SettingsScreen.kt:186`). [Rule](https://support.google.com/googleplay/android-developer/answer/16559646) | Hide in the Play build | Screen test for the Play variant |
| A3 | About 63 food pictures show brand packaging, counted by eye over all 213 (`res/drawable-nodpi`). [Rule](https://support.google.com/googleplay/android-developer/answer/9888072) | Generic art and labels. Keep brand words as search aliases. | Look through the picture picker |
| A4 | No medical disclaimer. [Rule](https://support.google.com/googleplay/android-developer/answer/16679511) | Add to the store description and About | Read the listing |
| A5 | The rest timer declares `mediaPlayback`, and `USE_EXACT_ALARM` is reviewed by Play (`AndroidManifest.xml:14,69`). [Service rule](https://support.google.com/googleplay/android-developer/answer/13392821) · [Alarm rule](https://support.google.com/googleplay/android-developer/answer/16558241) | Consider `specialUse` for rest. Prepare the alarm justification or a fallback. | Rest ends on time with the screen off |

Also required: health and data safety forms, store graphics and a Play upload pipeline. Some personal
accounts need [12 testers for 14 days](https://support.google.com/googleplay/android-developer/answer/14151465).

## B. First launch

| # | Current state | Change | Check |
| --- | --- | --- | --- |
| B1 | Always kilograms (`app/elm/Model.kt:525`) | Default from the phone's country and offer kg/lb on Today | Fresh start with a US locale shows lb |
| B2 | Workout A opens at 80 kg. First weigh-in offers Save 80 kg (`feature/food/Weight.kt:81`). One tap records a number nobody entered. | Require a first value, then reuse it | Log is disabled until a weight is entered |
| B3 | Today offers five ways to start or plan training, two in the primary style (`feature/home/ui/HomeScreen.kt:304`). The weekly count appears twice. | One primary start. Show the week after the first workout. | Test with newcomers |
| B4 | A goal of 3 workouts nobody set (`feature/workout/TrainingPlan.kt:103`) | Show the count until a goal is chosen | Fresh start shows no goal |
| B5 | Progress lists dozens of empty stats | Show one empty panel, reveal stats as data arrives | Screen test with no history |

## C. Accessibility and lost work

| # | Current state | Change | Check |
| --- | --- | --- | --- |
| C1 | Weight and reps buttons do not announce the new value (`core/ui/Components.kt:429`) | Add the value as state | TalkBack |
| C2 | The large target is labelled Working weight without its number (`feature/workout/ui/FocusWorkout.kt:294`) | Include the value | Semantics test, TalkBack |
| C3 | Closing New food drops typed values (`feature/food/ui/FoodSheets.kt:437`) | Ask before discarding changes | Type, Back, Keep editing |
| C4 | Planner, session and weekly goal drafts use plain `remember` (`feature/home/ui/Planner.kt:66`) | Save them | Recreate the activity mid-edit |
| C5 | Input outlines are 1.46:1 (`core/ui/Theme.kt:75`) | `#646A75` for inputs, at least 3:1 | Contrast unit test |
| C6 | Clear selection empties the plate without Undo (`app/elm/UpdatePlate.kt:112`) | Undo | Clear, Undo, same plate |

## D. Polish

- Timer opens on WODs, an unexplained term. Open Timers first.
- Hide Food pictures and the Build row from release builds, or provide a contact link.
- Link data credits and open-source licences from About.
- A drop such as −15,063 kg appears in the same lime as a gain. Use a neutral color.
- Sample routine still shows after weeks of use. Edit cards touches the level badge.
- Food's title says Today, the name of another tab. Training mix shows 549.6 min.
- Use one English spelling and one date language.
- Remove goal and Remove target need Undo.

## Decisions for the owner

- `minSdk = 36` limits installs to Android 16 and newer. The older versions' behavior is untested.
- The app is dark only. A light theme is optional.
- Backup is JSON only. A CSV export would open in a spreadsheet.

## Keep

- The set logging, rest and finish screens.
- Starting without an account or a plan. Search, unknown barcodes and a missing network each offer a next step.
- Clear warnings for restore and erase. Alternatives to dragging and holding.

## Evidence and limits

- **Rendered:** real activity in Robolectric at 411 × 914 dp, 320 dp with 1.3× text, 360 dp with
  2× text, and 800 dp. Fresh, lifter and food fixtures. The temporary capture test was removed.
- **Code:** three independent reviews. TalkBack output is inferred from code.
- **Prototype:** log, Undo, finish and repeat were exercised. Rendered at 728 and 320 px.
- **Not tested:** a phone or emulator, TalkBack, Health Connect, the camera, the signed release or
  rest sound under Android 17. `Cues.kt:30` uses navigation audio, which
  [new background limits](https://developer.android.com/about/versions/17/behavior-changes-17) may silence.
- **Human testing:** none. No score is given because of these gaps.

## Tasks for five newcomers

1. “You just did 8 bench presses at a weight you know. Record it.”
2. “Find that set again tomorrow.”
3. “Record what you had for breakfast. Then correct the amount.”
4. “Find out what information leaves your phone.”
5. “Time 5 rounds of 30 seconds work and 15 seconds rest.”

Give only the goal. Before each save ask, “What do you expect to happen?”
