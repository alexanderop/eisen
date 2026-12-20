# Eisen on Android

The bottom bar stays visible while browsing. It has five destinations.

| Destination | What belongs here |
| --- | --- |
| Today | Start or resume the next workout, preview exercises, see the week, log food and weight. The gear opens Settings. |
| Train | Manage the routine rotation, start a specific routine, browse exercises and create custom ones. |
| Timer | Pick a WOD, configure a timer or boxing session, start a saved preset. |
| Food | Read a day, log food, manage meals, daily foods and goals. |
| Progress | Overview shows the Monday–Sunday goal, planned and completed sessions, highlights and the next lift. Strength and Activities share the week picker. Strength also keeps long-term charts and goals. Body shows weigh-ins, trends and nutrition. History filters the editable training log by sport and opens the period summary. Medals and Share recap are in the header. |

A shortcut opens the information it names. For instance, the week on Today goes to History even after a visit to Medals. Direct tab selection can retain a section. Keep creation local and label it with the object being created. Active workouts and timers take over the screen. Back from a workout leaves it running.

## Building a screen

- Use the shared Compose kit in core/ui. ScreenTitle names a destination, SectionTabs switches between related pages, and ChoiceGroup changes a value. DetailHeader gives a child screen a named Back action. Keep the system gesture and that action consistent.
- Use the theme's headlineLarge for screen titles, titleLarge for sections, titleMedium for card names, bodyMedium for supporting text and labelLarge for controls. Keep the specialized tabular metrics and workout clocks legible at a distance.
- Use ScreenInset for outer gutters, ScreenBottom for list endings, 8 dp between related controls and 16 dp between groups. Reserve the tinted HeroCard for the current workout. Use EisenCard for one related group, plain rows for settings and EmptyPanel to explain the next step.
- Use the selected accent for actions and selection. Pair color with a label or icon. Keep touch targets at least 48 dp, include an accessible alternative to drag and swipe, and allow rows to reflow at large text sizes.

## Checking a change

Exercise real paths in NavigationScreenTest and the feature screen tests. Run bin/check. Use the navigation recipe under .claude/skills/verify-eisen/features for a screenshot set on the muted emulator. Inspect the selected tab, last reachable action, empty and populated data, and font scales 1.0, 1.3 and 2.0. Use the feature recipes for camera, audio routing and notification behavior.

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

The bundled OpenPowerlifting tables come from the public-domain [OpenIPF CSV](https://openpowerlifting.gitlab.io/opl-csv/bulk-csv.html).
Run `python3 apps/android/scripts/strength/generate.py /path/to/openipf-latest.zip` from the repository root
to rebuild them. The generated header records the source snapshot. Each group uses one latest
valid raw full meet per named lifter in that group, from sanctioned, tested meets in 2022–25.
Age and body weight are measured at the meet. The percentile counts half of ties. Matched
squat ranges use the middle 50% of lifters within 5 kg of the bench estimate rounded to 2.5 kg.
Groups and matched ranges require 100 lifters. The sample represents competitors.

## Editing Today

Edit cards opens one draft from the header or Settings. Add a card opens that draft's picker directly. Adding or featuring a metric on the default page retains its adaptive sections. A saved custom grid keeps its rows, including repeated cards. Long-press targets the exact copy.

Tap a card for actions or use its grip for a named destination. Above and Below create a row, Beside inserts after a card and Swap exchanges positions. Row tools reveals insertion, move and width handles. Tapping a width and dragging to it must have the same effect. Preserve reading order when pulling cards up or spilling them below.

Preview shows the dashboard without activating its controls. Save as template immediately stores a named copy independently of the draft. My templates previews and deletes saved copies. Use layout changes the draft. Only Save layout changes Today. Closing a changed draft asks before discarding it. Removing a card keeps its underlying data.

## First workout

The default Today includes Start training below the workout and any existing pins until the first strength workout. A saved grid decides its own order and visibility. Train and Quick actions keep Start empty workout available even on a blank dashboard. Choosing the first exercise starts the clock. Free workouts keep the next scheduled routine unchanged.

New routines stay in a draft through activity recreation. Save routine adds to the rotation without logging a session. Save and start begins that routine immediately. Existing routines keep their inline editing. Save as routine from the recap or History copies logged set counts and the first completed count per exercise within routine limits. Exercise weights still belong to the lifter’s progression.

Focus checks the load on a first weighted set. All exercises adds lifts and sets to the running session. The finish review lists skipped lifts and is the final confirmation. The overview keeps its early-finish dialog.
