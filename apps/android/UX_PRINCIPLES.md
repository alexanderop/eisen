# Designing for lifters

**During training, ask for as little attention as possible. During planning and review,
give people enough context to make a decision.**

Start with the task below. Use [DESIGN.md](DESIGN.md) to choose controls and
[UX_REVIEW.md](UX_REVIEW.md) to check the result. The examples here guide design
decisions. The [interaction catalogue](DESIGN.md#interaction-catalogue) describes shipped behavior.

## Decide what deserves attention

| Moment | First thing the lifter needs | Keep available on demand |
| --- | --- | --- |
| First visit | A way to train today, even without a plan | Samples and routine setup |
| Between sets | Current lift, load, reps and the next action | History, substitutions and editing |
| Rest | Time remaining and what comes next | Timer settings |
| Logging food | Food, portion, date and what will be recorded | Nutrition breakdown and reusable meals |
| Reviewing progress | What changed, over which period and in what units | Individual entries and corrections |

When two actions compete, ask which one someone would reach for with one hand between sets.
Give that action the strongest emphasis. When there are several equally valid choices, such as
selecting an exercise, emphasize the choices as a group. Avoid suggesting a default by accident.

## Make the first attempt possible and the tenth fast

1. **Start with a useful outcome.** An empty screen should explain what will appear and offer
   a first step. Ask for setup or a permission when the task needs it. If someone declines
   camera access, keep manual entry available.
2. **Show what people would otherwise have to remember.** Put the previous performance beside
   the current set. Label suggestions clearly so an old result cannot be mistaken for a logged set.
3. **Keep the frequent path short.** Reuse safe choices, expose corrections nearby and put
   advanced settings behind a descriptive label. Check whether a shortcut still works with a
   populated history and whether a newcomer can find the same outcome without knowing a gesture.

## Make the consequences predictable

4. **Name what changes.** Distinguish selecting a food from logging it. Show the affected date,
   quantity and scope before saving. Say when a change also affects later sets or a saved routine.
5. **Respect interruptions.** Support system Back, including a cancelled predictive Back gesture.
   Leaving an active workout must keep it running. Make resuming obvious. Preserve position and
   input across resizing. Explain what happens to unsaved work before someone loses it.
6. **Make errors cheap to correct.** Prefer Undo when reversal is reliable. Confirm consequential
   changes that cannot be undone. On failure keep the input, explain the problem and offer a next
   step. A retry or double tap must not duplicate a record.

## Make the screen work at a glance

7. **Establish a reading order.** Use type, space and grouping before adding another surface.
   Keep the value, unit and time period together. Distinguish missing data from a measured zero.
   Give charts a readable summary. Reserve strong color and motion for meaningful changes.
8. **Design for reach and perception.** Keep repeated actions within easy reach and apart from
   destructive controls. Provide named alternatives to gestures. Pair color, sound and motion
   with persistent cues. Someone training with a muted phone should still know when rest ends.
9. **Adapt to the available space.** Let labels wrap and controls move before reducing type.
   Keep actions clear of system bars and the keyboard. On wide windows use extra space for related
   context, such as a selected workout beside its history. Keep selection stable as the window changes.
10. **Acknowledge input immediately.** Show progress if work continues. Distinguish pending from
    saved. Keep existing data readable during refresh. Never make the next set wait for decoration.

## Decide what belongs on Today

Ask what decision or action the card helps with today. If the answer is only “open settings”,
explain why the existing destination is enough. Otherwise design the empty state, tap destination
and all three sizes together. Use the same data and choose the size after the row wraps.

For example, a **proposed** weekly goal card could open the selected week's training history.

| Full | Medium | Simple |
| --- | --- | --- |
| 2 of 3 sessions this week · Mon and Wed complete · 1 left | 2 of 3 this week · 1 left | 2/3 sessions this week |

With a goal but no sessions, show 0 of 3. Without a goal, show the session count alone.
Keep the period and unit readable even when space is tight.

## Research behind these choices

- [Android UX quality](https://developer.android.com/quality/user-experience) and
  [Google's Material 3 Expressive studies](https://design.google/library/expressive-material-design-google-research)
  inform emphasis, grouping and visual feedback. Test whether the intended action is easier to find in Eisen.
- [Usability heuristics](https://www.nngroup.com/articles/ten-usability-heuristics/) inform recognition,
  feedback, error prevention and recovery.
- [Predictive Back](https://developer.android.com/design/ui/mobile/guides/patterns/predictive-back),
  [layout basics](https://developer.android.com/design/ui/mobile/guides/layout-and-content/layout-basics)
  and [adaptive quality](https://developer.android.com/docs/quality-guidelines/adaptive-app-quality)
  guide navigation and resizing. [Android 17](https://developer.android.com/about/versions/17/behavior-changes-17)
  removes the large-screen orientation and resizing opt-out for apps targeting API 37 or higher.
