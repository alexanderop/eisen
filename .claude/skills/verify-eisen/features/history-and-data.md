# History and data

The Progress tab lists finished workouts and timer sessions, newest first, and shows progress as a
training calendar and charts. Settings can save all data to a file, send it, and restore it; a file
that is not a backup, is from a newer version, or is damaged is refused with the reason and changes
nothing. Duplicate workout or timer IDs count as damage. If saved data changes while the file
is loading, Settings shows “Restore cancelled because your data changed. Choose the backup again
to restore it.” A valid backup up to 16 MiB opens “Replace data on this device?” with the counts.
“Cancel” keeps the current data. “Replace local data” and “Erase everything” both turn sync off
and leave Health Connect records alone. A second restore or an erase also cancels the earlier read.

## Sub-features

- `history-log` lists what was done by week, one row per session. A tap opens the sets, the details and the actions in a sheet.
- A strength workout with a pulse and set times opens with `Highest pulse`, `Longest recovery` and the pulse over its
  exercises; an exercise opens its sets (`HeartReviewScreenTest`; `launch --state heart` shows it on a phone).
- `history-progress` shows the training calendar under History → Summary.
- `Strength` compares the first and latest completed lifts, total reps or longest holds. Tap an exercise for its chart.
- A strength goal: an exercise with a weight on it takes a weight to lift by a day (`Set a goal` under its chart: `Bench
  Press goal` with the number, described `goal weight 100 kg`, the day from the system's `Select date`, `Save goal`,
  `Remove goal` then `Save removal` or `Cancel`). Progress is how far the best workout with every rep done came from the best of the day the goal was
  chosen; a heavier weight with a missed rep does not count. The card is described `Goal Bench Press 100 kg by Mar 16,
  2027, 0% of the way, From 90 kg, best 90 kg, 10 kg to go, 111 days left, Takes +0.6 kg a week, On pace`, the list shows
  `Goal 100 kg by Mar 16, 2027 · 0%` under the exercise. The screen test `a weight to lift by a day in an exercise, ...`
  (`HistoryScreenTest`) walks it; only the picker's look needs a phone.
- `Body` shows readings, the trend and a calendar log. Tap a day to add or change a weight.
- `Medals` is the medal case. See `awards.md`.
- `Share recap` previews a week, month or year. The PNG groups long periods by week or month.
  The Markdown file also includes the daily table. Deselect Weight or Nutrition to omit it from both exports.
- `data-save` writes a backup through the system file picker.
- `data-restore` reads one, or refuses it and says why.
- `data-update` opens old data with a new build (an update, not a fresh install).

## How to get to it (user POV)

- Progress opens on `Overview`, with `Strength`, `Activities`, `Body` and `History` beside it. The header opens Medals and Share recap.
- Open Settings with the gear on Today. Under `Your data`, open `Backups and reset` for `Save backup`, `Send backup` and
  `Restore backup`.
- Installing a new build over the old app.

## Driving it with eisenctl

Preconditions: none for the first recipe; it starts on the `lifter` fixture (twelve workouts over
four weeks, seven timer sessions, the newest a Cindy of 14 rounds). `data-update` needs an emulator
whose app already has data (see there). The whole file takes about 45 seconds.

```sh
eisenctl launch --state lifter
```

**Log** (`history-log`). Newest first, under a heading per week with its sessions and time: `Cindy` with
`14 rounds · 20:00`, `AMRAP` with `2 rounds · 5:02` and `Stopped early`, then `Workout B` with
`4 lifts · 47 min` and `4 records`. A tap on `Workout B` opens its exercises, weights, sets
(described `Sets: 5, 5, 5, 5, 5`), `Record` tags and `RIR` line. The rows are the saved
sessions and workouts.

```sh
eisenctl tab Progress && eisenctl wait "Overview" && eisenctl shot 00-overview
eisenctl tap "History" && eisenctl wait "Training log"
eisenctl has "Cindy" "14 rounds · 20:00" "AMRAP" "Stopped early" "Workout B" "4 lifts · 47 min" && eisenctl small && eisenctl shot 01-history
eisenctl tap "Workout B" && eisenctl wait "Hack Squat" && eisenctl has "Sets: 5, 5, 5, 5, 5" "Share Workout B" "Edit Workout B" "More options for Workout B" && eisenctl shot 01b-workout
eisenctl tap "Close" && eisenctl wait "Cindy"
jq -e '(.timerSessions[0] | .name == "Cindy" and .rounds == 14 and .seconds == 1200) and (.timerSessions[1] | .name == "AMRAP" and (.completed | not)) and (.history | length == 12) and .history[0].name == "Workout B"' "$(eisenctl state 02-state)"
```

**History → Summary** (`history-progress`). Choose a calendar period to see training time, sessions, active days and new records. The current week also shows goals. Show breakdown lists sports, previous totals and personal bests. Body weight and Share recap remember the selected period. Look for `Consistency` in the selected period with a lit day per
workout or session (described like `<day>: Fran, 7:42` and `<day>: Workout A, 47 min`),
`Active weeks`, `Weeks in a row` and `Per week`. Open **Strength** and check Bench Press, up 10 kg from
80 to 90 kg. Tap it for its individual chart, sets and best. Below the exercise list, `All lifts`
shows several lifts together.

```sh
eisenctl tap "Summary" && eisenctl wait "Weekly goals" && eisenctl shot 02a-week
eisenctl tap "Year" && eisenctl wait "Time trained" && eisenctl visible "Sessions" "Active days" "New records" && eisenctl shot 02b-year
eisenctl tap "Show breakdown" && eisenctl wait "Training mix" && eisenctl shot 02c-details
eisenctl tap "Hide breakdown" && eisenctl wait "Time trained"
for i in 1 2 3 4 5; do eisenctl visible "Weeks in a row" 2> /dev/null && break; eisenctl adb shell input swipe 540 1700 540 1250 650; done
eisenctl has "Active weeks" "Weeks in a row" "Per week" && eisenctl shot 03-progress
eisenctl tap "Strength" && eisenctl wait "Active lifts" && eisenctl visible "4 weeks" "8 weeks" && eisenctl shot 03-active
eisenctl tap "Hide lifts" && eisenctl wait "Exercises" && eisenctl visible "Bench Press" "80 kg → 90 kg" && eisenctl shot 03-strength
eisenctl tap "Bench Press" && eisenctl wait "Bench Press over time" && eisenctl has "80 kg → 90 kg  ·  \+10 kg" "5 5 5 5 5" "Best ever" && eisenctl shot 03-bench
eisenctl tap "Close" && eisenctl wait "Exercises"
eisenctl font 2.0 && eisenctl visible "History" "Strength" "Body" "Medals" "Bench Press" && eisenctl shot 03-strength-large
eisenctl tap "Bench Press" && eisenctl wait "Bench Press over time" && eisenctl shot 03-bench-large
eisenctl tap "Close" && eisenctl font 1.0 && eisenctl wait "Exercises"
for i in 1 2 3; do eisenctl visible "All lifts" 2> /dev/null && break; eisenctl scroll down; done
eisenctl visible "All lifts"
```

**Recaps**. Open the picker from Body. Use Year so the report includes training even on a quiet week.

```sh
eisenctl tap "Body" && eisenctl wait "Log weight" && eisenctl shot 03a-weight
eisenctl tap "Share recap" && eisenctl wait "Week" && eisenctl tap "Year" && eisenctl wait "Share image"
eisenctl has "Share Markdown" "Previous year" && eisenctl shot 03b-recap && eisenctl tap "Close"
```

**Settings, data** (`data-save`, `data-restore`: entry points only). `Backups and reset` lists
`Save backup`, `Send backup`, `Restore backup`.

```sh
eisenctl tab Today && eisenctl wait "Settings" && eisenctl tap "Settings" && eisenctl wait "Personalise Today"
for i in 1 2 3 4; do eisenctl visible "Backups and reset" 2> /dev/null && break; eisenctl scroll down; done
eisenctl tap "Backups and reset" && eisenctl wait "Restore backup"
eisenctl has "Backups" "Save backup" "Send backup" && eisenctl shot 04-data
eisenctl doctor && eisenctl cleanup
```

**An update keeps the data** (`data-update`). Without `--fresh` or `--state`, `launch` installs the
new build over the data the emulator's app has; `eisenctl backup eisen.json` prints where that
file as it was before the install. Every workout and session is still there, nothing is running
that was not. Skip it, and say so, when the
emulator's app has no data (`backup/eisen.json` is missing).

```sh
eisenctl launch && test -s "$(eisenctl backup eisen.json)" && eisenctl shot 05-after-update
after="$(eisenctl state 06-after-update)" && jq -e --slurpfile before "$(eisenctl backup eisen.json)" '([.history[].id] == [$before[0].history[].id]) and ([.timerSessions[].id] == [$before[0].timerSessions[].id]) and (.active.id == $before[0].active.id) and (.version == 9)' "$after"
eisenctl doctor && eisenctl cleanup
```

## Gotchas

- `--state` moves the fixture's days by whole weeks so its newest entry is in the last seven days:
  the days in the rows change, the weekdays and times do not. Assert the rest of the line.
- `Save backup` and `Restore backup` open Android's file picker, which is another app: its handles
  are not Eisen's and change with the system image. They are not mapped; a refused import is covered
  by unit tests (`UpdateTest`, `DomainTest`), not by a journey here.
- Settings is no tab: the gear on Home (described `Settings`) opens it, `Back` at its top or the system back goes
  home. From a detail page, Back first returns to the list. Back clears a search before leaving Settings.
- With a workout running, `Unit` under `Weights` reads `Finish the current workout to change it.`
- `data-update` is only as good as the old data on the emulator. `cleanup` restores that data, so
  it stays available for the next run. A fixture is no stand-in: it is at the current version, so
  it proves no migration.
