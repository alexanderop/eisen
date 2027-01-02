# Eisen on Android

Use [UX principles](UX_PRINCIPLES.md) to decide what deserves attention and the
[task review](UX_REVIEW.md) to verify first use, repeat use and recovery.

Four destinations surround Quick actions while browsing. Train contains Timer. A wide, tall window uses a navigation rail. Narrow windows and large text use two rows instead of shrinking the labels. Both keep their icons, except at large text. Keep the same round Quick actions button everywhere, including Food. The local Add food button opens the plate. Log commits the selection to the diary.

| Destination | What belongs here |
| --- | --- |
| Today | Start or resume the next workout, preview exercises, see the week, log food and weight. The gear opens Settings. |
| Train | Open the current session or start the planned or next workout. Six fixed choices lead to training. Plan week stays in the heading, Exercises below the recent list. |
| Train → Strength training | Start empty, check the week, preview loads, choose, create, edit and reorder routines. |
| Train → WODs, Timer or Boxing | Open the WOD library, timer formats and presets, or the boxing coach directly. |
| Train → Cardio or Combine | Pick an editable cardio block or assemble a session. |
| Food | Read a day, log food, manage meals, daily foods and goals. |
| Progress | Overview shows the Monday–Sunday goal, planned and completed sessions, highlights and the next lift. Strength and Activities share the week picker. Strength also keeps long-term charts and goals. Body shows weigh-ins, trends and nutrition. History filters the editable training log by sport and opens the period summary. Medals and Share recap are in the header. |

A shortcut opens the information it names. For instance, the week on Today goes to History even after a visit to Medals. Direct tab selection can retain a section. Keep creation local and label it with the object being created. Active workouts and timers take over the screen. Back from a workout leaves it running.

## Building a screen

- Use the shared Compose kit in core/ui. ScreenTitle names a destination, SectionTabs switches between related pages, and ChoiceGroup changes a value. DetailHeader gives a child screen a named Back action. Keep the system gesture and that action consistent.
- Use the theme's headlineLarge for screen titles, titleLarge for sections, titleMedium for card names, bodyMedium for supporting text and labelLarge for controls. Keep the specialized tabular metrics and workout clocks legible at a distance.
- Use ScreenInset for outer gutters, ScreenBottom for list endings, 8 dp between related controls and 16 dp between groups. Reserve the tinted HeroCard for the current or next workout. Use EisenCard for one related group, plain rows for settings and EmptyPanel to explain the next step.
- Reserve the selected accent for primary actions. Follow [Color and emphasis](#color-and-emphasis). Pair color with a label or icon. Keep touch targets at least 48 dp, include an accessible alternative to drag and swipe, and allow rows to reflow at large text sizes.

## Color and emphasis

Reserve the user's accent for the action you want someone to find first. Start in neutral tones.
Use spacing, type weight, outlines and contrast to establish the reading order. An action can
be easy to spot without being bright. This follows the emphasis on hierarchy and reduced
visual noise in [Linear’s interface redesign](https://linear.app/changelog/2024-03-20-new-linear-ui).

| Role | Treatment | Workout example |
| --- | --- | --- |
| Primary action | Filled accent with contrasting text. Keep one filled primary action visible per surface. | Log, End rest, Next, Use weight |
| Important terminal action | Accent text and a familiar icon when a separate review follows | Finish with a flag |
| Secondary action | Neutral label, icon, outline or tonal surface | All exercises, View sets, Plates, Edit, ±15 seconds |
| Selection | High-contrast neutral fill, outline or checkmark. Expose the selected state to accessibility services. | Selected face, active exercise, current set |
| Information and progress | Neutral text and shapes. Make the most important number larger. | Completed sets, All sets logged |

Keep meaningful colors for actual warnings, destructive actions and data where the color
identifies something, such as a plate denomination inside the plate guide or a blue rest countdown. Always pair those
colors with text or a symbol. Use the neutral ProgressTrack default for goals. Never use the accent to decorate a heading, progress bar or
success message. Check in grayscale and with another accent. The primary action should
still be obvious and every status should still be distinguishable.

## Icons and labels

Give the space to the lifter's content. A familiar action beside its object is an icon alone. Use the word when it
carries something the picture cannot. Leave headings and explanatory text alone.

**Drop the word when all four are true:**

1. The picture is conventional: back, close, hide (down chevron), search, share, edit, delete, settings, more, play, plus, minus, previous, next.
2. The object is beside it, or it is the page itself.
3. A wrong tap is harmless or offers Undo.
4. It is an [ActionIcon](app/src/main/kotlin/io/github/alexanderop/eisen/core/ui/ActionIcon.kt), so a long press shows its name and TalkBack reads it.

**Keep the word** on the main button of a screen, on anything that carries data (Log 80kg × 5 reps), on a confirmation,
on destinations and tabs, and on Eisen's own actions (Finish, Do later, Add set, Plan week). Those get an icon and the word.

| Before | Now | What the space gives back |
| --- | --- | --- |
| Hide workout | Down chevron | The name of the workout |
| Edit cards | Pencil | One header row on Today at every text size |
| Record pill on a lift in a History session | Trophy | The name of the lift. The live New record badge keeps its words. |

- `UiConsistencyTest` rejects a raw icon button outside core/ui. Turn the tooltip off only for a handle that is dragged.

- Reuse [Icons and LeadingIcon](app/src/main/kotlin/io/github/alexanderop/eisen/core/ui/Components.kt) and
  [sportIcon](app/src/main/kotlin/io/github/alexanderop/eisen/core/ui/SportIcons.kt). Draw new symbols on the 24 dp grid with 2 dp rounded strokes.
  Use an 18 dp leading icon with a 6 dp gap inside a labelled control. Keep the entire row or button tappable.
- Let the label supply the accessible name. Pass null for a decorative icon. Give a standalone control an action
  label that identifies the object. The diary clock changes the time. The pencil beside the amount belongs to the entry row.
- Keep the selected accent for actions and completed days. Use the matching on-accent ink for a check inside a day.
  The rim marks today independently. Use foreground for standard controls, muted foreground for supporting information,
  Achievement gold for records, Warn for missed targets and Destructive for removal. Pair every state with text or shape.
- Preserve the label and the 48 dp target at large text sizes. LeadingIcon drops the extra glyph above 1.25×.
  Reflow the controls or let the list scroll. Check 320 and 360 dp widths at 1×, 1.3× and 2× with real data.

| Task or state | Visual cue | Working example |
| --- | --- | --- |
| Start, resume, hide, finish | Play, circular play, down chevron, flag | [Focus workout](app/src/main/kotlin/io/github/alexanderop/eisen/feature/workout/ui/FocusWorkout.kt) and [Train](app/src/main/kotlin/io/github/alexanderop/eisen/feature/workout/ui/WorkoutsScreen.kt) |
| Add a set, add an exercise, defer | Circled plus, dumbbell with plus, clock with arrow | Focus workout |
| Plan, log activity, choose timer | Calendar with plus, pulse, stopwatch | [Quick actions](app/src/main/kotlin/io/github/alexanderop/eisen/feature/shell/ui/QuickActions.kt). Reserve the bare plus for the launcher here. |
| Undo a step, skip rest | Curved arrow, skip forward | [Running timer](app/src/main/kotlin/io/github/alexanderop/eisen/feature/timer/ui/TimerRunScreen.kt). Undo corrects a tap. Back leaves a screen. |
| First lift, previous result, record | Sparkle, history clock, trophy with text. In History the trophy stands alone beside a lift, and with a count on a session. | Focus workout and [History](app/src/main/kotlin/io/github/alexanderop/eisen/feature/history/ui/HistoryScreen.kt) |
| Weekly goal reached, streak | Checked target, flame | [Progress](app/src/main/kotlin/io/github/alexanderop/eisen/feature/progress/ui/ProgressHero.kt) |
| Volume, sets, time, sport | Dumbbell, layers, stopwatch, sport symbol | [Weekly progress](app/src/main/kotlin/io/github/alexanderop/eisen/feature/progress/ui/WeeklyProgress.kt) |
| Equipment, workout format, movement limit | [WorkoutIcons](app/src/main/kotlin/io/github/alexanderop/eisen/core/ui/WorkoutIcons.kt), and the sport symbol where one exists | Find a workout |
| Effort | The faces of reps in reserve | Focus workout and Find a workout |
| More load or reps | Rising line or up arrow beside the signed change | Only show a weekly increase for a comparable result. Leave gaps, mixed loads and missed targets unmarked. |

## Pictures across screens

Keep the same picture when someone chooses, edits or confirms an item. Use the same rule for a
first result and for every later row. Show the name even if large text leaves no room for decoration.
For example, [Strength profile](app/src/main/kotlin/io/github/alexanderop/eisen/feature/progress/ui/InsightCard.kt)
uses ExerciseTile in every size and in detail, including before a comparison exists. Use the same tile
when adding an exercise to a planned session.

## Exercise figures

Use [ExerciseMotion](app/src/main/kotlin/io/github/alexanderop/eisen/core/ui/Motion.kt) for the same modelled
figure at every size, including timer and WOD rows. In a running benchmark, centre the largest square that
fits between the clocks and the exercise label. Keep the actions outside the scrolling content.
The figure holds its first frame when paused, off screen or with system animations off. Make new figures with the
[exercise-figures skill](../../.claude/skills/exercise-figures/SKILL.md), never from another product's clips.

## Food pictures

When a card ranks foods, show each food’s picture beside its name, including the second and third
results. Keep the same picture in the card preview, selected result and detail rows. For example,
Top 5 foods shows five pictures on a full Today card, three on medium and one on simple.
Use `FoodIconImage` for a fixed preview and `RowIcon` in lists so the name keeps its space on narrow
screens with large text. The name is the accessible label. The picture is decorative.

Use MealPicture for a schedule and RowIcon for its individual ingredients, just as in the saved meal
editor. Keep the chosen picture beside the post-workout confirmation until Undo or dismissal.
Today and the diary share FoodActions in the same order. Scan and Quick kcal flank Add food.
On Today, Quick kcal opens today's diary. In the diary it keeps the date being viewed.

Packaged foods have two styles, picked in Settings → Food pictures → Food picture style. **Plain packs** is the default: one flat colour
for the flavour, no text or logo, and the food always visible. Do not copy the colour or shape a brand is known for.
**Original packs** shows the real packages. Build for Google Play with `-Pplay`, which leaves those pictures and the
setting out. A new packaged food gets a plain picture first (`scripts/food-icons/unbranded.py`). Its label names the
food, never the brand. The picker still finds it by brand.

## Checking a change

Exercise real paths in NavigationScreenTest and the feature screen tests. Run bin/check. Use the navigation recipe under .claude/skills/verify-eisen/features for a screenshot set on the muted emulator. Inspect the selected tab, last reachable action, empty and populated data, and font scales 1.0, 1.3 and 2.0. Use the feature recipes for camera, audio routing and notification behavior.

## Reading a progress card

In Progress → Your stats, tap the row for detail or its pin to change Today.
History → Summary uses the same calendar dates for the overview, consistency, training time and food.
Current periods stop today. [Food bars](app/src/main/kotlin/io/github/alexanderop/eisen/feature/progress/ui/FoodWeekChart.kt)
show days for Week, weekly averages for Month and monthly averages for Year. Averages include only
logged days. Tap a group to reveal its days, tap again to collapse it or tap a day to open the diary.

Give the result a unit and a period even when large text hides the miniature chart.
Today uses the number of cards that fit on the row after wrapping. One card shows
the main result, comparison and supporting detail. Two keep the result and a short
comparison. Three keep the result and its context. Tapping any size opens the same detail.

On adaptive Today, keep the first workout choices together. Show the food diary ahead of
planning once someone has logged food. Group the weekday strip, remaining sessions and planner
in one card. The strip opens training history. Custom layouts keep Planner and This week independent.
Workout bonus shows only the calories credited to the target, never the fraction eaten.
Protein shows grams left when today's data is complete. An empty day offers Log food in
the detail. Back returns to the diary without adding anything. A previous date never offers
today's shortcut. Rank foods by days logged out of 28 at every size. Compare strength changes
on a shared scale centered at zero with signed text beside each lift.

For example, on Wednesday compare Volume lifted since Monday with Monday through
Wednesday of last week. Keep the average of full weeks separate. Label the baseline
and omit the comparison when history is missing. A recorded zero is still a result.
Use the result rows as an alternative to dragging on the chart. Selecting a result
changes the breakdown without changing the log. Close returns to the original page.
History details use rolling 1, 3 and 12 calendar months, anchored to local today, rather than a count
of readings. Full Body and Strength charts also retain All for older records. Missing days stay gaps,
the scale's rolling average and smoothed trend stay the same between ranges, and the compact Today
charts keep their existing quick summaries. Long result lists reveal older rows on demand. A range
with no readings offers the same choices so the lifter can recover by selecting a longer period.
The step chart includes older manual totals but Health Connect continues to read only its existing 28 days.
Body opens with why the weight does what it does. One sentence answers from the three weeks up to yesterday,
then come the bars (eaten, burned), what the food predicts beside what the trend did, the days that cause it and a
preview of eating another amount that never changes the goal. The burn is from the same three weeks, so the bars
always agree with the trend. The burn of the three weeks before only checks the food log: the food goes through the
same smoothing as the trend, so a new diet is not called a wrong log. When they disagree, list the possible causes,
say that the app cannot tell them apart and lead to the days that look short. Give no amount to eat while short days
may hide food. With too little data say what is missing and never guess a reason.
Show all numbers opens the detail below it. There the 7-day, 1-month and 3-month ranges align weigh-ins and calorie bars on the same calendar axis.
Tap either chart or use the day arrows to read the same date and its Monday–Sunday week. The week
compares first and last actual weigh-ins, not missing readings, and averages past logged food days
against their own goals. Current-day intake is visible but excluded from the week's energy balance.
The expenditure line is estimated using the three weeks before each displayed week, never that
week's own outcome; missing estimates and meals remain missing. This is context, not a body-fat or
water measurement. The longer history and the optional goal chart retain plan and forecast.
No additional Today card: existing weight and calorie cards cover the daily decisions; reviewing
the relationship belongs on Body.

## Muscle map and strength profile

Progress → Strength → Your stats opens both cards. Pin them individually or use the Strength preset.
Sets by muscle group and Last trained open the same map with different starting views. A working
set appears once in its original catalogue group. The anatomy estimate gives a primary muscle
one set and each major assistant half a set. Do not sum those credits to count workouts.
Exercise names from manual logs must identify a single catalogue exercise. Unmapped work stays
in the totals. Stripes indicate missing data, including absent effort ratings.

The map compares seven local days with the previous four complete seven-day windows after
35 days of log coverage. A weekly muscle target replaces that baseline until removed.
Before a baseline exists, start with raw set counts. Effort counts rated direct sets at 0–2 RIR.
Six is a display cap. These numbers describe training history and make no recovery predictions.

Strength profile compares each weighted lift's best estimated maximum in two adjacent 28-day
windows. It uses the same singles and 2–10 rep Epley estimates as Estimated 1RM. A changed
machine, range of motion or technique can invalidate a personal comparison. Competition
comparisons are opt-in. The selected category is stored locally with the rest of the backup.
Only bench press, squat and deadlift have competition references. A missing lift has no rank.
The cards rank personal changes, gains first. A shortened list keeps its last place for the biggest drop.

## Training cards with a baseline

[Plan follow-through](app/src/main/kotlin/io/github/alexanderop/eisen/feature/progress/ui/FollowThroughDetail.kt) lists every visit
of the last 28 days by date and name, with the 28 days before behind a switch. Each status has its own shape: a disc for completed,
a ring for missed, a diamond for extra and a dash for skipped. Skipped visits and visits still to come stay out of the score.
Rates are compared in points, since two periods rarely plan the same number of visits.

Active days compares four calendar weeks up to today with the same weekdays four weeks earlier. Until the log covers both
periods it names the date the comparison starts. Days before the first session never count as rest.
The [calendar](app/src/main/kotlin/io/github/alexanderop/eisen/feature/progress/ui/ActiveDaysCalendar.kt)
counts each date once. Full cards and the detail sheet show the two sports with the most time side by side.
Medium cards split the square by sport and Simple cards keep the count. In the sheet, select a date to see
all sports and their recorded times. The most recent active day starts selected.

[Workout duration](app/src/main/kotlin/io/github/alexanderop/eisen/feature/progress/ui/DurationRanges.kt) puts the sample size next to
every median. The typical range is the middle half of up to eight workouts and needs four of them. Last trained shows the
recency map with dated gaps and keeps groups that were never trained apart from long gaps.

The bundled OpenPowerlifting tables come from the public-domain [OpenIPF CSV](https://openpowerlifting.gitlab.io/opl-csv/bulk-csv.html).
Run `python3 apps/android/scripts/strength/generate.py /path/to/openipf-latest.zip` from the repository root
to rebuild them. The generated header records the source snapshot. Each group uses one latest
valid raw full meet per named lifter in that group, from sanctioned, tested meets in 2022–25.
Age and body weight are measured at the meet. The percentile counts half of ties. Matched
squat ranges use the middle 50% of lifters within 5 kg of the bench estimate rounded to 2.5 kg.
Groups and matched ranges require 100 lifters. The sample represents competitors.

## Weekly cards

Volume lifted, Weekly sets, Training time, Running and Weekly goal share one
[weekly analysis](app/src/main/kotlin/io/github/alexanderop/eisen/app/elm/WeeklyAnalytics.kt).
The headline, chart and [detail](app/src/main/kotlin/io/github/alexanderop/eisen/feature/progress/ui/WeekCards.kt)
read the same week. This week compares with the same weekdays last week, through the end of today's weekday.
A finished week compares with the full week before it. Every change names its baseline.

A gap means the week predates the first log of that metric. After that, a week without training is a recorded zero.
A first log after Monday leaves that week out of baselines and full-week averages. Without a comparable week the card omits the change and gives the date it unlocks. Before the first log it says what to do.
Full shows the change and its largest contributor, Medium the change, Simple the result and its period.
The detail opens a selected week by exercise, muscle, sport, day or session, down to the sets.
Milestones count single runs. They never add runs together.

## Editing Today

Edit cards, the pencil in the header, opens one draft. Settings → Today → Today layout opens the same one. The name and the morning weigh-in on that page save as they change. Add a card opens that draft's picker directly. Adding or featuring a metric on the default page retains its adaptive sections. A saved custom grid keeps its rows, including repeated cards. Long-press targets the exact copy.

Tap a card for actions or use its grip for a named destination. Above and Below create a row, Beside inserts after a card and Swap exchanges positions. Row tools reveals insertion, move and width handles. Tapping a width and dragging to it must have the same effect. Preserve reading order when pulling cards up or spilling them below.

Preview shows the dashboard without activating its controls. Save as template immediately stores a named copy independently of the draft. My templates previews and deletes saved copies. Use layout changes the draft. Only Save layout changes Today. Closing a changed draft asks before discarding it. Removing a card keeps its underlying data.

Unpinning from Progress or a card's detail saves at once. In the editor, removals take effect on Save layout. A removal follows [Delete a record](#delete-a-record). Undo restores every copy in its original row and position. Any later change to Today ends the offer.

## Training overview

[TrainingHub](app/src/main/kotlin/io/github/alexanderop/eisen/feature/workout/ui/TrainingHub.kt) keeps the six choices in the same order. Use two columns when space permits and one for large text or a narrow window. Use the selected accent for the main action. A first visit offers sample strength and WOD sessions below the choices. Once a session is active, reopening it takes precedence. Opening a paused session from Train leaves it paused.

Tap the name for a preview and the separate Play action for an immediate start. Recently trained combines up to four distinct choices across the training logs. Existing routines and WODs resolve to the current definition. Deleted WODs drop out. Free workouts and missing routines can become new routine drafts. For a timer, use the recorded settings without overwriting current defaults. For a combined session, clear measurements before repeating. The named entry points open their own destination regardless of the previous timer page.

## First workout

On a clean Today, Build my own workout opens a draft, Start empty workout starts on the first pick and Try a sample workout previews the unmodified samples before starting. On a populated dashboard the Start training card follows the workout and existing pins until the first strength workout. A saved grid decides its own order and visibility. Train → Strength training and Quick actions keep Start empty workout available even on a blank dashboard. Choosing the first exercise starts the clock. Free workouts keep the next scheduled routine unchanged.

New routines stay in a draft through activity recreation. Save routine adds to the rotation without logging a session. The [saved routine](app/src/main/kotlin/io/github/alexanderop/eisen/feature/workout/ui/RoutineSaved.kt) shows the exercises and offers Start workout, Make this my next workout and Schedule for another day. Choosing next changes the rotation immediately. Scheduling uses the shared calendar and time controls and commits a one-off visit only on Add to plan. Cancel preserves the routine. Save and start begins that routine immediately. Existing routines keep their inline editing. Save as routine from the recap or History copies logged set counts and the first completed count per exercise within routine limits. Exercise weights still belong to the lifter’s progression.

Focus checks the load on a first weighted set. All exercises adds lifts and sets to the running session. The finish review lists skipped lifts and is the final confirmation. The overview keeps its early-finish dialog.

During strength training a selected heart monitor gets a 48 dp [heart action](app/src/main/kotlin/io/github/alexanderop/eisen/feature/workout/ui/StrengthHeart.kt) in the toolbar, not a separate row. A filled heart beats only for incoming readings; a coloured outline shows connection setup and a muted outline shows no live signal. Tap for current BPM, the last recorded minute, workout average/peak, zone if enabled, and reconnect if needed. During rest, a small tappable card shows current BPM and a recent sparkline underneath the countdown; on short screens, effort controls keep their priority. The overview rest screen shows this card below its other information. It disappears when logging resumes. The named action and sheet use the same controls as the other focus panels; closing keeps the workout and rest running. No selected monitor means no extra toolbar action. Timers and cardio retain their persistent BPM display. No Today card: this is live training feedback that only matters while a workout is running. StrengthHeartScreenTest covers live, missing and stale readings, recovery, and closing; HeartScreenTest covers timer readings.

## Smart Comeback after a strength-training break

At the start of a fresh strength session, [ComebackSheet](app/src/main/kotlin/io/github/alexanderop/eisen/feature/workout/ui/ComebackSheet.kt) offers an adjustable return plan after at least seven days since the last logged strength session. It uses the existing wrapping choices and bottom-sheet apply/keep pattern; both paths are covered by ComebackScreenTest. The full preview compares working loads and set counts using the equipment increments. Leaving the sheet retains the usual plan. No Today card is needed because the choice belongs to the workout about to be logged, not a daily performance metric. Existing lighter plans and holds are not reduced twice. The return is an explicit choice, not a measured loss of strength, and an illness is not automatically considered recovered.

The default recommendations (7–13 days: 5%; 14–27: 10%; 28–55: 15%; 56+: 25%, editable 5–30%) are conservative product heuristics. At 14+ days, fewer sets is preselected (roughly two-thirds, at least one). Suggest RIR 3, not a fabricated rating. The next load builds from real completed sets, only offering a normal increment with a comfortable rated final set and the user's progression rules; the historical records are unchanged. [NSCA/CSCCa transition guidelines (2019)](https://www.nsca.com/about-us/position-statements/safe-return-to-training/) support reduced loading and volume during return. [Ogasawara et al. (2011)](https://pubmed.ncbi.nlm.nih.gov/21771261/) found no significant 1RM decline in their small group after three weeks off. Neither establishes the exact percentage schedule.

## Interaction catalogue

Start with the task. Each link points to a working example. Mark proposed controls **planned** until they ship.

### Change the app language

[Settings → Language](app/src/main/kotlin/io/github/alexanderop/eisen/feature/settings/ui/Language.kt)
uses a single-choice group. System default follows Android’s preferred languages, with English
as the fallback. Deutsch and English stay readable in either language. Selection applies immediately.
Choose System default to undo an override. Android stores the choice and also exposes it in App languages.
It is a device preference, so it has no Today card or entry in workout backups.

### Reuse translations

Search [shared English labels](app/src/main/res/values/shared.xml) and their
[German translations](app/src/main/res/values-de/shared.xml) before adding copy.
Use the same key for the same meaning, e.g. `stringResource(R.string.shared_cancel)`.
When another screen needs a message from `interface.xml`, move it to both `shared.xml` files,
rename its `ui_` prefix to `shared_` and update all callers. Keep screen-specific messages in
the two `interface.xml` files. Match meaning and grammar across languages. For example, a
pause button and the paused status need distinct messages even if a translation coincides.
Use default English resources and matching German resources in `values-de` for new interface copy.
Resolve them in Compose, keep stored identifiers and user-entered names unchanged, and use numbered
arguments or plurals for variable text.

### Log a set

Use [LabeledControl](app/src/main/kotlin/io/github/alexanderop/eisen/core/ui/LabeledControl.kt)
for a label beside a stepper or Plates. Let the control move below the label when they cannot
fit together. Give text buttons a minimum height so a second line remains visible. In the set
table, use the compact column label with the full accessible name. Keep the full label in forms.

[Focus](app/src/main/kotlin/io/github/alexanderop/eisen/feature/workout/ui/FocusWorkout.kt) uses the shared numeric steppers
[inline](app/src/main/kotlin/io/github/alexanderop/eisen/feature/workout/ui/SetInputs.kt) so the Log button can show the actual result
before the lifter commits. Typed measured training weights keep up to two decimal places, independent of
the plate or equipment step; +/− keep their normal increments, and the plate guide reports any unmatched load.
Reps can exceed the target up to 100. Zero records an attempt. When weight changes and more sets remain, the checkbox starts
on for the first set, off for later sets. The next-set preview shows the effect on this lift. Log commits once.
Hide workout, the down chevron, leaves the session running. Unlogged inputs are drafts. Timed holds keep their timer.

The full-width All exercises picker shows the next lift and includes Do later. View sets
opens the detailed table and Add set. Each completed set has a checkmark. The final unlogged
set has an outline until it is logged. Plates opens the animated guide with the working draft.
Use applies the preview to the draft only. Cancel and Back leave the draft alone.

During a running strength rest, the clock and its drain use the same fixed blue as interval rest,
turning amber for the final ten seconds. The named rest state and countdown remain visible; the End rest
action keeps the selected accent. The focus clock, full rest screen and minimised bar share this convention.

During rest and after the last set, each optional effort face and its number form one target.
Tap once to rate, tap another to change, or tap the selection again to clear. Keep the
countdown running throughout. The number and spoken description carry the exact RIR value.

Edit on a recorded row opens the set sheet. Save changes affects that row only. Cancel and Back discard edits.
Clear set offers Undo through the app snackbar while the workout remains unchanged. Undo restores effort, load
and any unexpired rest deadline. Switching lifts ends rest. Do later preserves completed work.
All exercises → Reorder exercises moves unfinished lifts with visible buttons. Replace is available before
logging the first set of a lift. A substitution uses the new exercise’s defaults and leaves the routine alone.

### Choose what to train

[Train](app/src/main/kotlin/io/github/alexanderop/eisen/feature/workout/ui/TrainOverview.kt) shows one workout with its loads
and one Start button: today's planned visit, otherwise the next routine in the rotation. Tapping another routine puts it in
that card and names what it replaces. Nothing is saved and the rotation stays put until the workout is logged. Tap the
usual routine to return. Edit opens the routine, or the week planner for a one-off session. Hold and drag reorders the
other routines, with Move up and Move down for TalkBack and Place in the rotation in the editor. A running workout replaces
Start with Resume. The suggested week follows the same rotation. Before the first training and plan, the week makes room
for Start empty workout, New routine and Plan week.

### Build a routine

[Add exercise](app/src/main/kotlin/io/github/alexanderop/eisen/feature/workout/ui/ExercisePicker.kt) uses the multi-select picker. Keep tap order across searches. Add confirms the selection, closing drops it. Create and add all commits the selected lifts and adds a custom exercise to the library. Only Train → Exercises offers library deletion. Removing a card from a routine leaves the library intact.

[Exercise cards](app/src/main/kotlin/io/github/alexanderop/eisen/feature/workout/ui/WorkoutsScreen.kt) use the shared steppers for sets, reps or hold time, and weight. A weight edit belongs to this routine. More options exposes progression, max effort, movement and removal. Discarding the draft keeps existing weights intact.

### Track a habit

[Habits](app/src/main/kotlin/io/github/alexanderop/eisen/feature/habits/ui/HabitsScreen.kt) is a page of Today: the bar stays, and only the habit form hides it, because a
tab would drop the draft. It shows one day in a card over its week, under the same PeriodNavigation as Progress. One tap ticks a habit or adds a step to a count, which offers Undo. A habit counted from a log opens that log.
The rest of the row opens the habit, where any day can be corrected below its month. Layout switches between Rows,
Tiles and History. The choice is saved and all three log the same way.

A new habit starts from an idea or a typed name, which also picks its icon. The form keeps its summary and the main
button in view. Back asks before it drops changes. Pause keeps a habit out of the day, Delete removes it with Undo.

The habit's own colour belongs to its solid picture and the ground of its tile. Done is the accent everywhere: the tick, a
full day of the week, a day in the month and in History. Progress below that is neutral. Controls keep the line icons. On Today, tap a habit picture on any card size to log it. Tap a completed
yes/no habit again to clear it. Medium and simple cards scroll sideways through the habits in a stable order.
The heading opens Habits, and an empty day offers the first habit. On the adaptive Today the card follows the workout once
a habit exists. Quick actions → Habits opens the page from every tab, also when a custom Today has no card for it.

Add icons in [icons.txt](scripts/habit-icons/icons.txt) with English and German search words, then run `generate.py` beside it.

### Look back at a session

[History](app/src/main/kotlin/io/github/alexanderop/eisen/feature/history/ui/HistoryLog.kt) lists one row per session under a heading per week
with its session count and time. The row carries the date, the name, one line of what it was and the number of records. It has no buttons.
A tap opens the session in a sheet with its sets, heart rate, calories, Share, Edit and Delete. Editing returns to that sheet with the correction applied.
Close and Back return to the same place in the list. Sets are in the foreground color and only a missed one is colored. The accent stays with actions.
In the Active days card, choosing a date lists each session separately (including same-sport sessions). A tap on a session opens the same History sheet; Close and Back return to the selected date, and deletion reveals the Undo snackbar.

### Delete a record

Use [recordDeleted](app/src/main/kotlin/io/github/alexanderop/eisen/app/elm/Update.kt) for a recoverable deletion.
[History](app/src/main/kotlin/io/github/alexanderop/eisen/feature/history/ui/HistoryScreen.kt) sends the same delete message from the session's sheet and the swipe on its row.
Timers and activities have a trash button in their sheet, workouts have Delete under More options. Manual step totals have a visible text action.
Food entries and weigh-ins follow the same rule. Save immediately and offer **Undo** for eight seconds,
extended by [Android accessibility settings](app/src/main/kotlin/io/github/alexanderop/eisen/app/runtime/Snackbars.kt).
Close covering sheets. Restore the original item once at its saved position with its timestamp.
A newer record with the same ID or day wins. Removing manual steps reveals any Health Connect reading.
A replacement snackbar or restart ends the offer. Confirm irreversible actions before committing them.

A saved timer has a visible trash action as well as swipe and TalkBack deletion. All three offer Undo.
For a weight, lift or daily step goal, [RemoveGoal](app/src/main/kotlin/io/github/alexanderop/eisen/core/ui/RemoveGoal.kt)
keeps the removal pending until Save removal. Cancel or Back returns to the editor without losing the target.
A weekly sport goal stays in its existing draft until Save weekly goals.

### Historical dates

Use [HistoricalDay and DayPickerDialog](app/src/main/kotlin/io/github/alexanderop/eisen/core/ui/DayPicker.kt) for
[weigh-ins](app/src/main/kotlin/io/github/alexanderop/eisen/feature/food/ui/WeightCards.kt) and [manual steps](app/src/main/kotlin/io/github/alexanderop/eisen/feature/progress/ui/StepsSheet.kt).
Today, Yesterday and Pick date wrap at large font sizes. The calendar stops at today.
OK selects a draft day. Cancel and Back leave the input and day intact. Show the previous reading
before Save replaces that day's record. Goal dates use the same dialog with future bounds.
The Food week strip browses the diary without editing a record.

### Start times

Use [TimeButton and VisitTimeDialog](app/src/main/kotlin/io/github/alexanderop/eisen/core/ui/TimeButton.kt) for wall time.
Keep the phone's clock format, minute precision, dial and keyboard. The scrollable dialog starts
with keyboard entry on short displays or at large text sizes. Set time, a workout shortcut or
Any time confirms once on [Today](app/src/main/kotlin/io/github/alexanderop/eisen/feature/home/ui/TodayFocus.kt) and
[Finish](app/src/main/kotlin/io/github/alexanderop/eisen/feature/home/ui/FinishScreen.kt). Cancel and Back leave the plan alone.
[Adding a visit](app/src/main/kotlin/io/github/alexanderop/eisen/feature/home/ui/Planner.kt) keeps the selection in the draft until Add to plan.
Food time edits stay in their enclosing form until Log or Save changes. The compact Time button on the plate logs all selected foods at the chosen wall time on the diary date. Today defaults to the current time; a past day stays untimed until a time is selected. Scanned food and Quick kcal use the same time picker. The diary clock opens that picker directly: Set time changes the displayed row or whole meal, Cancel and Back leave it intact. Export formats are independent.

### Durations

Use [SecondsWheel and ExactDuration](app/src/main/kotlin/io/github/alexanderop/eisen/core/ui/Duration.kt) for elapsed work and rest
in [timer setup](app/src/main/kotlin/io/github/alexanderop/eisen/feature/timer/ui/TimerScreen.kt) and
[planned intervals](app/src/main/kotlin/io/github/alexanderop/eisen/feature/workout/ui/SessionPlan.kt). Show holdText and speak the units.
The wheel offers quick stops plus the current value. Edit opens numeric entry in seconds for intervals.
For Time caps accept whole minutes or Off. An older cap between minute stops stays exact until replaced.
Set duration updates the setup or draft. Cancel leaves it intact. Save changes applies a session timer.
Save as preset opens an inline name field. Save writes the setup and Cancel leaves it unsaved.
Keep each field's limits and offer Off only for optional caps. Activity lengths and countdowns
use whole minutes. Rounds and repetitions are counts.

### Reorder a list

Use [moveActions](app/src/main/kotlin/io/github/alexanderop/eisen/core/ui/Reorder.kt) for TalkBack on vertical lists.
Offer Move up and Move down only in valid directions. Keep visible boundary buttons disabled.
In [activity plans](app/src/main/kotlin/io/github/alexanderop/eisen/feature/workout/ui/ActivitySheet.kt), Reorder activities allows repeated moves.
The week planner shares [the same controls](app/src/main/kotlin/io/github/alexanderop/eisen/core/ui/ReorderControls.kt).
Undo restores the removed block in its original position with its duration and settings.
Done reordering returns to the draft. Saving the session or routine persists the order.
Cancelling the draft discards it. Recorded session review preserves chronology.
Routine, WOD and boxing handles support dragging and the same accessible moves.
[Live exercises](app/src/main/kotlin/io/github/alexanderop/eisen/feature/workout/ui/WorkoutScreen.kt) move immediately among unfinished items only.
Do later defers an exercise and keeps its logged sets.

### Choose a food source

[Add food](app/src/main/kotlin/io/github/alexanderop/eisen/feature/food/ui/AddScreen.kt) pairs each picture with its target under search.
Dish photo estimates a plate on supported devices. Nutrition label reads a printed table. Scan barcode looks up a product.
Keep these choices in the scrolling list when height is limited or text is large. Cancelling a capture keeps the existing plate.

A plus on a result selects a portion for review. In the [diary](app/src/main/kotlin/io/github/alexanderop/eisen/feature/food/ui/FoodScreen.kt),
show the portion or meal calories before a one-tap repeat. Use Log or Log meal for immediate writes and keep Undo available.
Retain the food picture for recognition. The separate clock edits time.

### Combine diary rows

Foods logged together share one row by default. Opening Add food again and logging a new plate creates a new row,
even in the same minute. Combine beside Food diary selects whole rows. Select two or more, then confirm.
Back or Cancel discards the selection. Undo restores the previous rows. Manage meal offers Separate ingredients
and Ungroup all. These actions change the diary presentation only. Today continues to show the same nutrition totals.

### Repeat a usual meal

[Usually around now](app/src/main/kotlin/io/github/alexanderop/eisen/feature/food/ui/UsualMeals.kt) offers up to three meals
the diary supports. A tap on Log meal gets no extra credit: the entry already counts, and a bonus would keep the first
place first. A meal seen on screen steps back by a fifth each time its time passes and another meal was eaten. Eating it
again starts over. A coffee, a small snack, a day without the app and a meal listed below the eaten one do not count.
Why this meal? names the skips. After the same new portion twice, one button makes it the usual one. Nothing changes without it.

### Eat more or less today

[ExtraTodayChoice](app/src/main/kotlin/io/github/alexanderop/eisen/feature/food/ui/ExtraToday.kt) sits under today's
calories in Food and on the full Food card: −300, Normal, +300, +500 or Other. One tap applies it to today only. Normal, or
the lit chip again, takes it back. Other opens a stepper that changes nothing until Save for today. Each of the next five days
gets a fifth the other way, so the average stays where the goal has it. The line under the chips says so. There is no plan
to keep, because the lifter decides on the day.
Protein and fat stay and carbs carry the change. A day given more to eat covers its training: a workout then only logs its
calories and never raises the goal a second time. No day goes more than a quarter under the goal to even out others.
Medium and small Food cards open Food. The medium one names the change.

### First time logging a food

[DiscoverySnackbar](app/src/main/kotlin/io/github/alexanderop/eisen/feature/food/ui/DiscoverySnackbar.kt)
shows new foods above the existing Undo for three seconds. One food shows its picture, name and
number in the diary. Several share a count and up to three pictures. Count each food ID once across
all dates. Quick calories have no food ID. Undo or deleting the only entry removes it from the count.
Reduced motion skips the pop and particles. The confirmation and Undo keep their normal timeout.

### Review food grades

Food → Food grades ends the selected period on the diary date. Progress → Your stats and Today
use today. [GradeSheet](app/src/main/kotlin/io/github/alexanderop/eisen/feature/food/ui/GradeDetail.kt)
shows the share of all logged calories, including ungraded entries. A labelled chip filters the
ranking without requiring a tap on a chart segment. Most days counts distinct diary dates per food.
Most calories counts every portion. Show all clears the grade. Opening a label and comparing
another food in the same unit changes no entries. Back restores the report.

Request missing grades previews one request per known food in the selected period, excluding
quick calories and deliberately excluded labels. Why no grade? offers the same preview for one food.
As with food pictures, the user can omit barcodes, copy the text or cancel. Nothing is sent automatically.

Food grades on Today covers 30 days. Frequent foods saves a grade and rolling period. Closing
a changed filter keeps the original card. Update card replaces only the selected copy.
The grade uses the 2023 Nutri-Score calculation (or explicit versioned Open Food Facts 2023 data). Category-specific points include fat quality, energy, sugars, salt, protein, fibre and fruit/vegetable/legume content. Context warnings for sweeteners, polyols, processing and protein source are separate and do not cap the letter. Missing information is not silently scored as zero. The detail explains the source and available points; it cannot measure overall diet quality.

### Review a recurring food

Food → Manage → Food patterns and the dismissible diary suggestion open the same
[FoodSheet](app/src/main/kotlin/io/github/alexanderop/eisen/feature/food/ui/FoodPatternsSheet.kt).
Show distinct manual days through yesterday. Only offer a schedule when the time and portion
recur together. Review opens the existing schedule editor with Ask me selected. Closing
discards the draft. Only Save schedule can create it. Show paused and active schedules
instead of offering duplicates. Dismissing the diary prompt remembers that food id in the
saved state and never offers it automatically again; other foods can still be suggested.
Manage stays available for explicitly reviewing or scheduling the dismissed food.

### Quick actions and drafts

[Quick actions](app/src/main/kotlin/io/github/alexanderop/eisen/feature/shell/ui/QuickActions.kt) resumes active training first. Log follows as a row of tiles: Food, Weight and Steps. A tile shows one word and carries its full name, such as Log steps, for a screen reader. Habits is a row below them with the count of the day. Large text shows the same choices as full rows. Train holds today's planned visit or the next available routine, an empty workout and Log activity. Combine and timers open from Train, not from here. Cancelling a predictive gesture leaves the current screen in place.

[Steps](app/src/main/kotlin/io/github/alexanderop/eisen/feature/progress/ui/StepsSheet.kt) carries a typed total to an empty date. A saved total belongs to its day. Closing without Save steps changes nothing.
[New food](app/src/main/kotlin/io/github/alexanderop/eisen/feature/food/ui/FoodSheets.kt) keeps the entire form when opening the label reader. Close and Back return to that form. Review changes before applying a second reading. Missing fields retain their values only for matching units.
[Timers](app/src/main/kotlin/io/github/alexanderop/eisen/feature/timer/ui/TimerScreen.kt) remember mode settings as edited. Named presets change only with Update preset. Leaving an edited preset offers Keep editing or Discard changes.

### Plan a week or a cardio session

[Week planner](app/src/main/kotlin/io/github/alexanderop/eisen/feature/home/ui/Planner.kt) keeps Monday through Sunday in order.
Use [PeriodNavigation](app/src/main/kotlin/io/github/alexanderop/eisen/core/ui/PeriodNavigation.kt) for
the date range and previous and next actions in Planner, Progress and History. Only Planner can
advance past this week. Keep This week available there when browsing another week.
In Train, Edit routine opens the reusable routine. Open week planner leads to the dated session.
Save this week creates only the suggested dates. Move changes the draft and Customize carries the dates into the builder.
New plan starts on the visible week with no repeat. A day’s Add action also works alongside an existing session.
Move workout and Change workout edit one occurrence. The inline Undo stays inside the planner sheet and restores
the preceding schedule only while the saved plan still matches the edit.

[Cardio](app/src/main/kotlin/io/github/alexanderop/eisen/feature/home/ui/CardioPlanner.kt) uses wrapping choices
for any cardio, one fixed activity or a shortlist, and an optional duration. Add to plan saves one visit. Back drops an uncommitted selection.
Choose activity on Today or in the planner resolves only that date. Decide later reopens the choice.
An unspecified duration opens the normal editable 30-minute activity draft. Boxing selected as cardio counts
towards cardio minutes. Ordinary boxing logs keep their original classification.

### Record workout heart rate

In Settings → Training → Heart rate monitor, Find monitor requests Nearby devices only on demand.
Choose a broadcasting device by name and address suffix. Selection is immediate and local to the phone.
The [monitor screen](app/src/main/kotlin/io/github/alexanderop/eisen/feature/settings/ui/HeartSettings.kt)
checks the selected monitor while visible. Connected requires a valid live BPM. Outside training,
leaving the screen ends the preview and no samples are saved. Reconnect retries without forgetting.
Copy diagnostics copies the last 24 events and latest issues (including training) from this app
process, excluding names, addresses and pulse values. Back stops discovery. Forget monitor clears
diagnostics and stops collection without deleting saved sessions. Training works
without permission, and a lost signal replaces the reading while the connection retries.

The live header keeps the main clock visible. In the result or History, tap the heart rate summary to
inspect readings by elapsed second. The slider follows time so missing readings remain selectable gaps.
Rest is grey and named in the readout. Zones use the maximum and the zone starts selected when recording began. A strength workout shared as Markdown includes mean and peak BPM and the count of recorded seconds if it has a trace; missing seconds are never filled. Workouts without a trace share the same text as before.
Today keeps its existing resume and recap actions. A separate pulse card would repeat a reading without
its work or rest context.

### Train to a heart rate

The Heart rate row in the [setup of a plain timer](app/src/main/kotlin/io/github/alexanderop/eisen/feature/timer/ui/TimerScreen.kt)
opens the [goal sheet](app/src/main/kotlin/io/github/alexanderop/eisen/feature/timer/ui/TimerHeart.kt). Without a monitor
the sheet finds one first. A goal is a zone or a range: At least, and Not over, which can be Off. Breaks of a minute or
more also offer Not under for the rest. It starts Off, so the work alone is the simple case. Set goal applies the draft,
Close leaves the goal as it was and Remove goal trains without one. The goal belongs to the timer and its preset.

Zones are the lifter's own. The age suggests a maximum and the maximum suggests five zones. Every start can then be moved
between its neighbours, in Settings or from the sheet. Use suggested zones takes the changes back. A goal keeps the beats
it was set to when the zones change later.

Rounds of two minutes or more count alone. Shorter ones end before the pulse has caught up, so their goal counts over the
whole timer. The [pulse card](app/src/main/kotlin/io/github/alexanderop/eisen/feature/timer/ui/TimerHeart.kt) sits under the
clock: the beats, what they mean for the goal, and a bar with marks. The mark that counts now is bright. Red is the pulse
itself. Amber, with Ease off or Keep moving, asks for a change. Without a goal the card shows the zone, or the last minute.
A lost signal takes the number away. Tap the card to change the goal while the timer runs. With Rounds and rest on, the
voice says At goal, Ease off and Keep moving once per block and never over the coach. WODs, boxing and combined sessions
keep their room for the work and show the pulse in one line on top.

The result and History show the seconds in the range per round. Only seconds with a reading count.
Today has no card for it: a pulse says little without its workout.

### Train the Norwegian 4×4

[Norwegian 4×4](app/src/main/kotlin/io/github/alexanderop/eisen/feature/timer/ui/FourByFour.kt) has a card of its own on the
Timers page. It is a protocol, so its setup offers only what may change: four rounds or one, and a warm-up of 10 or 5 minutes
or none. Hard is 85 to 95% of the maximum pulse and easy about 70%, always worked out from the maximum at the start. It has no
goal sheet and no presets. Without a strap, or without a maximum, it runs by feel.

To hold a pulse for four minutes the effort has to fall, round after round. So the run steers the effort: one line says Build up,
Hold this effort, Push a little or Ease back, amber when something has to change. The pulse runs through a lane that climbs and
falls as a pulse does, so the first minute of a round never looks like a failure. Time in the zone fills three blocks a round and is
never taken away. The screen glows from below while the pulse is in the zone; the words and the blocks say the same.
The voice says how each block should feel and steers at most every 20 seconds, never over the coach. Start rounds ends the
warm-up after three beeps. Finish ends the cool-down and files a whole session.

The result leads with the time in the zone. Could you do one more round? is saved with the session, and the next setup repeats its
advice. A pulse above the maximum is offered as the new one, never taken over silently.
Today has an optional card from the catalogue, Norwegian 4×4, in all three sizes: sessions finished this week, of two. It appears
only when the lifter adds it. The rules are in [FourByFour.kt](app/src/main/kotlin/io/github/alexanderop/eisen/feature/timer/FourByFour.kt),
the studies in [norwegian-4x4-ux.md](../../docs/brainstorm/norwegian-4x4-ux.md). FourByFourScreenTest covers the whole session, the
one without a strap and the first visit.

### Match a workout's pulse to its exercises

A finished strength workout with a pulse and set times opens in History, and from Highest pulse on the finish screen, with the
[heart review panel](app/src/main/kotlin/io/github/alexanderop/eisen/feature/workout/ui/HeartReviewPanel.kt).
It names the set with the highest pulse and the one with the longest recovery, and gives both numbers for each exercise.
Slide along the line to read a moment. Tap an exercise for its sets; Whole workout or Back returns.
Red is the pulse, blue is a recovery: from the peak until the pulse is under the lifter's limit (120 bpm until Change).
`>2:13, still 121` means the next set came first. The rules are in
[HeartReview.kt](app/src/main/kotlin/io/github/alexanderop/eisen/feature/workout/HeartReview.kt): a peak is looked for from 45 seconds
before the logged set to 20 seconds after it, and nothing is read across more than 5 seconds without a reading.
Workouts from builds that kept no set times show the plain heart rate summary and say why. Today has no card for it: a pulse
says little without its exercises.

### Combine training steps

Train → Combine and Quick actions → Combine open the same draft. Quick actions also keeps Timer and
Start empty workout available directly. Use [Add step](app/src/main/kotlin/io/github/alexanderop/eisen/feature/workout/ui/StepPicker.kt)
to search across categories. Multiple picks are ordered, Undo removes the last choice and Cancel
leaves the session alone. In live training, Add activity → Add step queues the selection immediately
after the current activity. It does not restart the clock.

A workout in a session is a copy. Editing its targets does not edit the library. Strength uses the
session set logger. AMRAP and free-form circuits use a round counter. Fixed repeated bodyweight benchmarks use the exercise controls below. Timed steps use their own clocks.
Keep open-ended steps separate from fixed minutes in the estimate. Blue timer badges, gold
strength badges and neutral activity icons also have text labels. Use the existing Last activity
card to repeat a completed visit. Recent and Saved in the picker allow combining earlier sessions.
Save as routine keeps the plan. History counts the actual time once.

Create workout accepts counted movements such as “3 rounds of 10 push-ups, 15 squats” or
“12 min AMRAP: 5 pull-ups, 10 squats”. Review before adding. Keep unrecognized input visible for
correction. Warm-up + intervals + cooldown fits the cooldown to the session length. The ten-second
cue falls inside warm-up, and the final effort has no trailing rest. Other activities wait for the
lifter to switch equipment. See [SessionBuilderScreenTest](app/src/test/kotlin/io/github/alexanderop/eisen/screens/SessionBuilderScreenTest.kt).

### Follow a benchmark by exercise

Train → WODs → Venus and a Venus step in Combine share the
[exercise screen](app/src/main/kotlin/io/github/alexanderop/eisen/feature/workout/ui/BenchmarkScreen.kt).
Show the current exercise, next movement and elapsed time. One tap completes a movement. The last
movement advances the round automatically. Keep the primary action and Undo reachable while the
exercise content scrolls. A paused or restored run must never replay an old split cue.

Compare with the last completed matching prescription by default. Best and Off are explicit choices.
The top track shows the previous run at today's elapsed time. The bottom track advances on taps.
Only show a signed difference for the exercise just completed, for two seconds in reserved space.
A negative time means faster. Keep the full numbers in the round review. Without previous splits
show the known finish alone. Keep each workout in its own history and compare across both sources.
Today resumes the same session through its existing control.

### Find a workout

Train → WODs → Find a workout opens the
[idea generator](app/src/main/kotlin/io/github/alexanderop/eisen/feature/timer/wod/ui/WorkoutIdeas.kt).
The filters are [IdeaOptions](app/src/main/kotlin/io/github/alexanderop/eisen/feature/timer/wod/ui/IdeaOptions.kt).
Equipment and muscle tiles, minutes and effort are on the page. Format and Preferences are rows that show what is chosen and
open a sheet: one choice closes it, switches stay until Close. Every choice has a picture. Selections are white, with an
outline and a check on a tile, so Show ideas is the only accent among the filters. The tiles go from three or four in a row
to fewer before a word would break.
Equipment is a hard limit and is remembered. Muscles are a separate choice for today: several at once, Full body when none
is chosen. They are a hard limit too. Only when the equipment has fewer than four direct exercises are helping ones let in, and
the idea says so. Cardio in between adds at most one movement. "Least logged this week" chooses the two muscle groups
with the fewest sets in seven days, from logged lifting and saved WODs, and shows only when something was logged in four weeks.

There are six formats: Countdown, Chipper, Rounds, AMRAP, EMOM stations and Tabata mix. The
[generator](app/src/main/kotlin/io/github/alexanderop/eisen/feature/timer/wod/Ideas.kt) picks one that has not come up
lately, casts two to nine movements that contrast, and solves the reps for the minutes. The page says what is
special about the idea, how long it is likely to take and what it trains. The research is in
[workout-variety-ux](../../docs/brainstorm/workout-variety-ux.md).

Show one idea at a time. New idea draws again. The swap icon beside a movement replaces it with another for the same muscle, as a
new idea, so Previous takes back a swap as well as a draw. The icon is off when nothing else fits.
Changing filters is a draft until Show ideas, so Back restores the idea.
When nothing fits, say so and leave the filters as they are. Never loosen a filter silently.
Start runs the idea without adding it to My WODs. Save asks for a name and opens the saved WOD.

EMOM stations give every minute its own movement. The same switch, One exercise per interval, is in the WOD builder.

Every movement the generator can suggest has a 3D figure. Amounts are starting points for the chosen time.
There is no Today card: an idea is a passing choice, and a saved or finished one already appears in
the WOD library and Recently trained. See
[WorkoutIdeasScreenTest](app/src/test/kotlin/io/github/alexanderop/eisen/screens/WorkoutIdeasScreenTest.kt).

### Launcher widgets

Four opt-in widgets, each a fact of Today with the picture Today uses for it. `widget/WidgetKit.kt` holds what they
share. Every one has three layouts, chosen from the room the launcher gives, and falls back to the lower one when a
large font needs the height.

| Widget | Full (4×2) | Medium (2×2) | Simple (one row) |
|---|---|---|---|
| Calories & protein | calorie ring, protein bar, eaten, **+** | ring, protein left | small ring, calories left |
| Weight trend | weight, 7-day change, 30-day line, goal and time left, **+** | weight, change, line | weight, change |
| This week | workouts, seven day circles, calorie days | workouts, one piece per workout, calorie days | workouts, pieces |
| Next workout | figure, lifts that fit, Start or Resume | figure and its lift, Start; a ring of sets while running | the whole widget is Start or Resume |

- **Taps.** A widget with a **+** logs from it and opens the matching screen elsewhere: today's diary, Progress › Body.
  Calories without a **+** opens Add food, as the widget did before it had one. Without any weight the whole weight
  widget opens the weigh-in. This week opens the week planner. Nothing is logged until the user saves, and a tap
  during a workout leaves it running.
- **Icons.** The **+** is bare, with its name for TalkBack. Start and Resume keep the word: they are the main button.
- **States.** Over the calorie goal the ring closes in the warning colour. With no goal there is no ring and no bar,
  only what is logged. The weight line ends at the last weigh-in. A weekly goal above ten is a plain bar.
- **Text** shrinks before it ends in dots, and a line that still does not fit is left out.
  `WidgetLayoutScreenTest` holds that for every widget, size, language and font scale and leaves pictures in
  `app/build/widgets`.
- **The picker** shows the real widgets with sample data, never the lifter's own (`WidgetPreviews`).

No Today cards are needed: these facts already have theirs. The launcher owns placing, sizing and removal.
