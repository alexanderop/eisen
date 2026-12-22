# Does Eisen use icons where words cost space?

22 December 2026 · Android 08750c1 · [Try the prototype](icon-actions-ux.html)

**Implemented 22 December 2026.** Fixes 1 to 5 are in the app and the rule is in [Icons and labels](../../apps/android/DESIGN.md#icons-and-labels). The findings below describe the app before the change. The items under Later are still open.

**Mostly yes.** History rows, headers and close buttons already use bare icons. Four places still let a word push out content or lose an icon. Copy WhatsApp's chat header, not its look everywhere: an icon works there because the action is conventional and used daily. Eisen's own actions (Do later, Finish, Plan week) have no picture people already know.

## The rule

Drop the word only when all four hold. Otherwise keep icon and word.

1. The glyph is conventional: back, close, search, share, edit, delete, settings, more, play, plus or minus.
2. The object is next to it, or it is the page itself.
3. A wrong tap is harmless or has Undo.
4. A long press shows the name, and TalkBack reads action and object.

Always keep words on the main button, on anything carrying data ("Log 145kg × 5 reps"), on two-tap confirmations and on tabs.

## Fix, in order

| # | Now | Consequence | Change | Check |
| --- | --- | --- | --- | --- |
| 1 | [History](../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/feature/history/ui/HistoryScreen.kt#L631) puts a "Record" pill on each lift | At 360 dp the name renders as "Overh / ead / Press" | Trophy only in lift rows, read aloud as "Record". Keep the words on the live "New record" | No lift name breaks inside a word at 360 dp |
| 2 | [Focus](../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/feature/workout/ui/FocusWorkout.kt#L93) header says "Hide workout" (144 of 360 dp) | The title renders as "Worko…" | Chevron only, about 96 dp back. [Live training](../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/feature/workout/ui/LiveTrainingScreen.kt#L77) and the rest timer already do this | "Workout A" is not truncated at 360 dp |
| 3 | [The bar](../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/MainActivity.kt#L350) drops its icons below 380 dp × font scale | 360 dp phones, and 411 dp phones above about 1.08× text, get four words in two rows | Keep icon and word in one row at 360 dp and 1×. Keep two rows for large text | Labels stay on one line at 360 dp, 1× |
| 4 | [Today](../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/feature/home/ui/TodayHeader.kt#L60) says "Edit cards" (114 dp), on a row of its own when space is short | Crowds the date and level | Pencil only. "Add a card" and Settings remain as worded routes | From a clean install, someone finds card editing unprompted |
| 5 | No icon in the app has a tooltip | A sighted person cannot look up Pin, the medal or the card grip | One shared `ActionIcon(icon, label)` with a long-press tooltip. `UiConsistencyTest` rejects raw `IconButton` outside `core/ui` | The rule fails on a planted raw call |

Later: Move up / Move down in the routine editor as arrows, the pencil for Edit on Train, and one glyph for "Take … off the plate" ([a check in results, a cross on the plate](../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/feature/food/ui/AddScreen.kt#L357)).

## Leave alone

Log, Start workout, Finish, Add set, Do later, Scan, Quick kcal, Manage, Pause, End, Skip rest. These are pressed mid-set, or their picture could mean something else.

One reviewer wanted to keep the words on Hide workout too. The rendered title settles it: the word costs the workout's name, a mistap is undone by Resume, and two sibling screens already use the bare chevron.

## Research

- [NN/g](https://www.nngroup.com/articles/icon-usability/) (2014) names only home, print and search as near-universal, and advises visible labels, "particularly critical" for navigation. It is stricter than the rule above. Dropping a word under the rule is a tradeoff for space, not something this source endorses.
- [Android](https://developer.android.com/develop/ui/compose/components/icon-button) allows icon buttons for "an icon with a clear meaning" and "common or frequently used actions". Its [tooltip page](https://developer.android.com/develop/ui/compose/components/tooltip) describes a plain tooltip for icon buttons, shown on long press.
- The WhatsApp comparison rests on the owner's one chat screenshot.

## What was checked

- **Android:** Today, Train, Food, Progress, History, Focus and rest were rendered from the real app under Robolectric at 360 × 780 dp, 1× text, and control sizes measured. Source was read for the rest. No emulator or phone was used. Large text was not rendered.
- **Prototype:** no overflow and no target under 48 dp at 360 and 320 dp widths. Hide and resume, delete and Undo, cancel and save of the card layout all ran. It simplifies the screens and saves nothing.
- **People:** nobody was tested. Whether newcomers read the bare pencil and chevron correctly is a hypothesis.

## Ask someone, without hints

1. Leave this workout running and check Today. Before you tap: what will happen to your sets?
2. Which lifts were records?
3. Change what Today shows, then change your mind.
