# Review one Android task

Use [the principles](UX_PRINCIPLES.md) to judge the experience and
[the catalogue](DESIGN.md#interaction-catalogue) to check consistency. For a small UI change,
run the affected task and its recovery path. Reserve the full scorecard for a UX audit.

## 1. Define success before looking at controls

Write down the starting data, the goal, the observable result and what must stay unchanged.
Give participants only the goal. Let them choose their route. Record any help they need.

| Starting state | Prompt for the participant | Reviewer checks |
| --- | --- | --- |
| Fresh install on Today, no plan | “Record three sets of eight bench presses at 60 kg today.” | One finished session with three correct sets survives reopening. No routine required. |
| Active workout with two sets logged | “Check yesterday's food, then carry on training.” | Same session, sets and elapsed time. No duplicate workout. |
| Yesterday's diary has one 250 g serving | “You actually ate 150 g of that food yesterday. Correct your diary.” | One 150 g entry yesterday. Today's totals are unchanged. |

Before a consequential action, ask “What do you expect to happen?” Afterward, ask
“How can you tell?” Count an assisted completion separately from an independent one.

## 2. Try to break the flow

- **First and repeat use.** Start empty, then with realistic history, long names and large
  values. Try finding the feature again from Today. Check what happens when data is missing.
- **Interruption and mistakes.** Change a value, cancel, then repeat and save. Try Back and
  cancelling the Back gesture. Leave and return, then reopen after saving. Check the actual
  records, including anything that should have stayed unchanged.
- **Adverse conditions.** Where relevant, try a denied permission, offline use, slow response,
  repeated tap and retry. Confirm that work is preserved and the next step stays visible.
- **Layout.** Check 320 and 360 dp widths at 1×, 1.3× and 2× text. Open the keyboard, scroll
  to the last action, rotate and resize into a wide window. Check Today card wrapping if affected.
  Use the [layout journey](../../.claude/skills/verify-eisen/features/layout.md) for phone checks.
- **Access.** Complete the task with TalkBack, without drag or swipe-only controls, and with
  sound off. Check focus order, names, values, units and changed states. Measure touch targets
  (at least 48 × 48 dp) and contrast (4.5:1 for normal text, 3:1 for large text) in both themes.
  See [Android accessibility](https://developer.android.com/guide/topics/ui/accessibility/apps)
  and [testing guidance](https://developer.android.com/guide/topics/ui/accessibility/testing).

## 3. Report blockers before points

**Block release of the affected flow** if a supported user cannot complete the core task,
including with assistive technology, or if it loses, corrupts or unintentionally commits data.
A high score cannot override a blocker. Flag suspected blockers for reproduction.
Rank other findings by consequence, frequency and ease of recovery.

For each finding give the starting state, observed behavior, consequence, proposed change
and a check that would catch a regression. Label inferred confusion as a hypothesis.
Keep at least one thing that already works well.

## 4. Score a full audit

These weights express Eisen's priorities. They are a review aid, not a Google standard or
a measured success rate. Score the same task and conditions when comparing revisions.

| Criterion | Points | Evidence to look for |
| --- | ---: | --- |
| Task clarity | 15 | The goal, current state and consequence of the next action are clear. |
| Discoverability | 15 | A first-time route is visible without hidden gestures or coaching. |
| Efficiency | 10 | Repeat use avoids redundant entry, setup and confirmations. |
| Visual hierarchy | 10 | The next action and key value stand out from supporting detail. |
| Consistency | 10 | Labels, Back, saving and cancellation match the catalogue. |
| Accessibility | 10 | The access checks above pass with meaningful feedback. |
| Error prevention and recovery | 10 | Mistakes are reversible or guarded. Retry preserves work. |
| Feedback | 5 | Pending, completed and failed actions are distinguishable. |
| Adaptability | 5 | Layout checks pass without losing state or access to actions. |
| Performance | 5 | Input responds promptly on device, including with populated data. |
| Visual identity and polish | 5 | Type, spacing, icons and motion reinforce the task. |

Award full points for a demonstrated pass, half for a completed task with observed friction,
and zero for a failed criterion. Cite evidence per row. Mark missing evidence **untested**.
For a partial review report earned points against the tested weight and list gaps.
For example, clarity passes and discoverability needs coaching, so the result is 22.5/30
with 70 points untested. Only give a total out of 100 when every row was checked.

## 5. Leave a reproducible record

Copy this into the review. Omit the score for a focused check.

~~~text
Task, revision, fixture, device and settings
Expected result and unchanged data
Verdict, blockers and first recommended change
Evidence by source — code, screen tests, device, prototype, human sessions
Findings in priority order, what to keep and how to verify each fix
Score by criterion, evidence, coverage and untested conditions
Human sessions only — independent / assisted / failed counts, time, wrong turns and confidence
~~~

A prototype can test a proposed interaction. It cannot prove Android persistence, TalkBack
behavior or device performance. Report human outcomes only for observed participants.
