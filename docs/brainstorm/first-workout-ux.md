# Can I log my first workout in Eisen?

20 December 2026 · Android 467b541 · [Try the proposed flow](first-workout-ux.html)

**Implementation note** — The findings below describe the pre-change revision. The Android implementation keeps the existing Today editor and adds a separate Start training card. Start empty workout opens the picker and starts timing when you choose the first exercise. Train and Quick actions remain available without that card. My templates manages saved copies separately from Save layout. The Android [design notes](../../apps/android/DESIGN.md) describe the shipped behavior.

**Make it obvious how to record the set someone just did.** A newcomer at a bench can launch Workout A immediately. That puts them on Hack Squat at 80 kg. Getting a blank log with a familiar exercise picker is much harder. The greatest risk is that someone concludes Eisen only supports its own program.

This is an expert walkthrough of the Android checkout with fresh and populated state. The findings below are hypotheses about hesitation and abandonment. No Play Store build, store listing, install funnel, uninstall data or human participants were studied. The scenario starts at the first app screen.

## Today belongs to the user

The first workout is a suggested starting layout. Keep **Edit cards** in the header on day one and every day afterward, including a deliberately empty Today. Preserve the Settings entry and the existing [Today editor](../../apps/android/DESIGN.md#editing-today), including sizes, repeated cards, presets and accessible move controls.

- Use the Workout card for starting, resuming and creating routines. Offer the sample separately so someone can hide the suggestion without losing their start button. Starting, finishing, saving a routine or returning after an update must never replace a saved layout or reinsert a hidden card.
- Keep workout actions in Train and resume available through Quick actions. Hiding a card must never delete training data, abandon a running session or make an action unreachable.
- Preview a draft, explicitly save it or discard the changes. Restore defaults is also a draft change. Preserve custom layouts across restarts. In the concept only, layout changes last until reset or reload.
- Test with the uncoached task “Put steps first, remove the sample and log a workout. Come back tomorrow. What changed?” Repeat with every card hidden, restore Workout and check the same log.

## What a newcomer encounters

### 1 · I have just done eight bench presses

**First priority.** Today says Next up, Workout A, 4 exercises · 18 sets, Start workout. A tap starts that exact routine. The chevron previews the lifts and reveals the A/B selector. Choosing a chip also changes the next routine. Both samples start with Hack Squat. The 80 kg value comes from the catalogue before anyone has entered a weight. Someone may read it as personalized, or record it accidentally. The visible Change weight and Different reps controls are valuable.

There *is* an unplanned route. The central Quick actions menu offers Start workout, Plan a session, Log activity and Start timer. Start workout launches the selected routine. Log activity → Strength → Start training opens a different logger with a typed exercise name, reps and load. A blank load means bodyweight. It retains the fields for quick repeats. A person looking for a live lifting session has little reason to choose a label that sounds like a retrospective entry.

**Change** — Give first-time users Start empty workout, Create routine and a labeled sample with its own start action. Use the existing exercise catalogue for improvised lifting. Keep the mixed-sport route for people combining strength with other activities. Explain the Quick actions destinations in plain language. Ask for the person's actual load the first time, allow bodyweight and reuse confirmed values on later sets. Preserve one-tap start for returning lifters.

**Verify** — From a clean install, record Bench Press, 30 kg × 8. Only that set should appear in History. Ask where the number on a sample came from before the person logs anything.

[Defaults](../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/app/state/State.kt#L229) · [A/B](../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/feature/workout/Program.kt#L53) · [Today](../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/feature/home/ui/HomeScreen.kt#L385) · [Quick actions](../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/feature/shell/ui/QuickActions.kt#L69) · [Typed sets](../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/feature/workout/ui/SportDetails.kt#L20) · [Live strength test](../../apps/android/app/src/test/kotlin/io/github/alexanderop/eisen/screens/LiveTrainingScreenTest.kt#L75)

### 2 · I brought my own plan

**First priority.** Train → Routines → Rotation → New routine opens Edit routine. Name and Add exercise are clear. Search, choose a lift and its sets and reps open for editing. There is no Save or Start in the editor. Back returns to the list where the populated card has Start workout. Today can still point at Workout A. The separate Exercises library creates a catalogue entry without putting it into a routine.

I reproduced an unintended change. On a fresh install, New routine → Back → restart leaves an empty Workout 3 alongside A and B. It lacks a Start button. Selecting it on Today directs the user back to Train. A casual look has changed the rotation.

**Change** — Stage new routines until Save routine or Save and start. Describe the former as planning for later. Leave existing routines intact on cancel. Ask about discarding only when the person has made edits. Put Add exercise on an empty routine card and show where a newly saved plan can be started. Use “Add to this routine” in the picker and “Save to library” in the catalogue.

**Verify** — Open and leave, then restart. No extra card should exist. Make a two-exercise plan for Friday. Confirm zero sessions today, then start the correct plan directly and confirm the sample routines still exist.

[Creation and ordering](../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/app/elm/UpdateData.kt#L57) · [Cards](../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/feature/workout/ui/WorkoutsScreen.kt#L208) · [Editor](../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/feature/workout/ui/WorkoutsScreen.kt#L310) · [Library test](../../apps/android/app/src/test/kotlin/io/github/alexanderop/eisen/screens/NavigationScreenTest.kt#L146)

### 3 · The machine is busy. I want to add something else

**First priority.** Focus opens on one lift. The Exercises / Next strip (accessible name All exercises) opens a list. Then Workout overview opens another screen. Add exercise is below the exercise cards. The picker supports search and custom creation. Editing a routine in Train instead applies to future workouts. There is a helpful warning in that editor. Changing exercises during rest also warns that rest will end.

The routine editor changes set counts. In a running routine I found no equivalent for an extra set. The edit sheet handles weight, increment, deferral and removal. The picker excludes lifts already present. Different reps changes a set's result. It cannot record a sixth set of five.

**Change** — Put Add exercise directly in the exercise list and give the current lift a visible extra-set action. Keep the overview for people managing the whole session. Mark changes “This workout only”. Offer to reuse the result after saving. Keep the existing rest warning and correction controls.

**Verify** — Add a second lift during rest, do an extra set and fix a mistaken rep count. Check that the first set, saved plan and history remain correct after reopening. Do this without gestures.

[Exercise list](../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/feature/workout/ui/FocusSheets.kt#L25) · [Overview and picker](../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/feature/workout/ui/WorkoutScreen.kt#L313) · [Edit actions](../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/feature/workout/ui/WorkoutScreen.kt#L370) · [Routine sets](../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/feature/workout/ui/WorkoutsScreen.kt#L513)

### 4 · I logged a set. Can I leave?

**Next priority.** Keep Log 5 reps, Different reps, Edit set, the rest countdown and End rest. The first rest can trigger Android notification permission while the rest clock continues. Reps in reserve appears alongside the timer. The user may think rating effort or enabling notifications is mandatory. Back minimizes the session. Today and Quick actions both support Resume workout. A restart preserves progress.

**Change** — Say “How many more reps could you have done? Optional.” Explain lock-screen alerts before requesting permission and allow “Later”. After minimizing, show “Workout still running · Resume”. Keep confirm and Undo for discards.

**Verify** — Decline permission on a clean phone, skip rating, leave the app, reopen and correct the set. Confirm the timer and one logged set survive. Repeat with TalkBack.

[Rest request](../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/app/elm/Update.kt#L605) · [Focus controls](../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/feature/workout/ui/FocusWorkout.kt#L143) · [Correction and restart](../../apps/android/app/src/test/kotlin/io/github/alexanderop/eisen/screens/FocusWorkoutScreenTest.kt#L130)

### 5 · I’m done. Where did it go?

**Next priority.** With one set logged in Focus, Finish → Finish early → Finish workout asks twice after the initial tap. The review already lists skipped lifts. The second warning explains what happens to progression. Workout saved, Details, the week and next visit are useful. Done returns to Today. The week shortcut and Progress → History find the record, but the recap offers no direct History link.

**Change** — Put skipped lifts and the existing next-time weight rule in one review. Offer Save workout with the logged set count and Keep training. Preserve the separate empty-session safeguard. Follow with View history and optional Save as routine. Explain whether that routine copies performed sets or the original prescription. The prototype uses logged counts and the first logged reps and load per exercise. Validate this choice for variable sets.

**Verify** — Finish after one set. Ask the person what counts before saving. Find the exact set after restarting, then repeat the workout without duplicating history.

[Review](../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/feature/workout/ui/FocusSheets.kt#L72) · [Second confirmation](../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/feature/workout/ui/WorkoutScreen.kt#L401) · [Recap](../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/feature/home/ui/FinishScreen.kt#L52) · [History](../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/feature/history/ui/HistoryScreen.kt#L222)

## Related first-use checks

- Logging a run already completed and starting one now share the activity sheet. Test whether a person can distinguish Save session from Start training and avoid counting a planned run. Keep Save routine only where it avoids a false log.
- The plus menu already makes food, steps and weight available across tabs. Keep that reach. Test whether people can find it from Progress, and whether they expect Add a card on Today to record data or change the dashboard.
- The overview's [five-column set grid](../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/feature/workout/ui/ExerciseCards.kt#L305) and [completed row](../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/feature/workout/ui/ExerciseCards.kt#L153) need a narrow-phone check. At 320 dp and 2× text, complete a long-named exercise, verify the name, badge and results remain readable, measure 48 dp targets and check TalkBack distinguishes identical logged and pending values. Reflow these rows if needed. These are inspection risks, not observed clipping in Android.

## What other products suggest

[StrengthLog](https://help.strengthlog.com/help-article/how-to-record-a-workout/) offers both templates and empty starts, then search or custom creation. [Hevy](https://help.hevyapp.com/hc/en-us/articles/35361530647959-How-to-Log-a-Workout-in-the-Hevy-App-Step-by-Step-Guide) explicitly names the empty start and allows exercises and sets as the person trains. Empty starts cost more entry on repeat visits, a reason to promote saved routines once chosen. [Nielsen Norman Group on empty states](https://www.nngroup.com/articles/empty-state-interface-design/) recommends a direct path to the key task. Here the empty state is a lack of personal workouts even though sample data fills the screen. These precedents inform the design. They establish no retention effect for Eisen.

## Test with newcomers

Recruit both people bringing a plan from another tracker and those who want a starter workout. Give each a clean phone, with no tour. Split first exposure between current Android and the concept. Use the same tasks, leave the facilitator silent and record first tap, wrong paths, time to first accurate set, help, abandonments and unexpected saved data. Ask “What do you expect to happen?” before commitments. Avoid teaching labels. Alternate the first two tasks across participants.

1. “You just bench pressed 30 kg eight times. Record that. You did six the second time. Add a row, too.”
2. “Prepare two lifts for Friday. You haven’t trained today. Change your mind and start over.”
3. “You have no plan. Find something you could follow and see what equipment you’ll need before committing.”
4. “You entered one rep too many. Fix it. Answer a message, come back and end the workout early.”
5. “It’s Friday. Show me what you lifted last time and do that workout again.”

Treat a wrong saved load, accidental session, lost set or inability to start without help as a release concern. Compare correct unaided completion by task. If product analytics are available with consent, compare first accurate save and later return separately. A short session alone cannot tell us why someone left.

## Evidence and limits

- Ran 51 existing Robolectric screen tests in Navigation, FocusWorkout, Workout, Finish, Planning, WorkoutBonus, LiveTraining and History. All passed. Two temporary fresh-state probes also passed for abandoned routine persistence and creating a Bench Press routine, starting it and reaching Add exercise through the overview. The probes were removed after the audit. The [harness](../../apps/android/app/src/test/kotlin/io/github/alexanderop/eisen/screens/Screens.kt#L92) runs MainActivity and pre-grants notifications.
- Checked the [interactive concept](first-workout-ux.html) in Chromium at 320 and 390 CSS pixels. Exercised entry, extra sets, correction, resume, discard and undo, adding another lift, review, save, history, reuse, draft cancellation, sample start and returning state. Checked overflow, screenshots and console errors. The simulation covers strength only, uses local artwork and resets on reload. It leaves out the rest clock, OS dialogs, automatic progression, the full grid editor and full navigation.
- No production edits. No physical device, TalkBack, Android font-scale runs or real-user tests. The earlier [planner concept](workout-planner.html) concerns scheduling. This audit focuses on getting a correct record before asking people to organize their week.

## Keep more than one version of Today

Android already stores named layouts. Today → Edit cards → Layouts → Save preset → enter a name → Add preset → Save layout. The last tap commits both the active layout and the preset collection. To restore one, open Layouts, preview the named layout, choose Use layout, then Save layout. [Android screen coverage](../../apps/android/app/src/test/kotlin/io/github/alexanderop/eisen/screens/TodayMovesScreenTest.kt#L97) verifies restoration after restart. [Backup coverage](../../apps/android/app/src/test/kotlin/io/github/alexanderop/eisen/TodayDropTest.kt#L58) verifies the named layout survives export and import.

The concept changes when saving takes effect. Save as template keeps a named copy immediately, independently of the current draft. Canceling card edits leaves that copy intact. My templates exposes preview, use and delete. Save layout applies the selected arrangement to Today. A repeated name changes the action to Replace template. Each copy stores the arrangement, so metrics and workout status stay current. Prototype data lasts only until reset or reload.

Test by saving Gym day and Rest day, discarding changes to the current dashboard, switching between both and deleting the active template without losing the visible cards. The prototype passed this flow at 320 and 390 CSS pixels.
