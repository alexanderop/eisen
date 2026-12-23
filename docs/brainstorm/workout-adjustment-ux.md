# From a stalled lift to a changed workout

[Try the adjustment](workout-adjustment-ux.html) · [Earlier exploration and training evidence](lift-progress-ux.md)

Decide what you would try for bench press. Before committing, predict what you will see on the next two Mondays. Check both workouts, then restore the old plan. What would you try for overhead press?

## Design decisions

- At Android 036e5e1 the routine editor in WorkoutsScreen.kt offers drag or repeated moves. UpdateData.kt already supports moving a slot directly to index zero. LiftPlanSheet.kt handles rep ranges separately from fixed reps. Bringing the exact edit into Progress saves a trip through both editors.
- Make the suggested adjustment visible before one action applies it. Hold weight and sets constant. If already first, skip the reorder suggestion. The two ranges are fictional examples chosen from the logged sets. A lower target can change the success label without improving performance. Compare actual reps and effort.
- [MacroFactor](https://help.macrofactorapp.com/en/articles/395-what-does-the-update-program-toggle-do) also separates session edits from program edits. Here the choice comes before training. Next workout is the default. Every time edits just the named routine. The following week is illustrative and assumes no intervening progression.
- Before shipping, bind a one-time override to the next matching routine, keep active sessions intact and revalidate the routine, lift and expected prescription at apply time. Reject stale suggestions and protect unsaved drafts. Restore the original snapshot only if subsequent changes will be preserved. Test a manual edit between preview and apply, a skipped day, app restart, and two independent changes. Keep Undo accessible from the card.

## Verification

Screen source and existing tests inspected. No Android changes, device run or human usability study. Browser checks at 320, 390 and 728 px covered empty state, history, cancel, both scopes, two routines, following week, undo, reopening and reset. Checked console, overflow and screenshots. This standalone simulation stores changes in memory until reset or reload. It has no workout execution or live storage.
