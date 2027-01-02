# Food

The lifter logs what he eats in as few taps as a phone in one hand allows, on the Food tab. Manage opens daily targets, saved meals, schedules, weight, the weekly check-in and data tools. New schedules start on weekdays at 08:00 and ask for confirmation by default. The add screen stays open
while foods are collected on a plate: `+` puts a food on it at its usual amount, a tap on the row picks the amount first,
and Scan shows one product and its portion for confirmation. One button logs the whole plate.
The foods usual at this time of day come first. The day shows what is left of the goal, the calories and the three
macros (calm past a goal: "120 over"), a timeline of what was eaten together, and a week strip opened by tapping the date. Foods eaten often
come back as "Again" chips that log with one tap, meals log in one tap, an empty day copies the day before, and Progress › History ›
Summary shows the last seven days. A weight a day gives a smoothed trend and, with the food, what the lifter burns; once a
week a check-in offers a new calorie target from it, which changes nothing until it is taken. A product without a barcode
is added from a photo of its nutrition table, read on the phone. The food story stays on the phone until the lifter chooses a recipient.

## Sub-features

- `food-card` the "Food today" card on Home: the kcal line of the day, the three macros in one line, Scan and Add; a tap
  switches to the Food tab.
- `food-rotation` Food → Manage → Share food rotation, also available from the Top 5 foods detail. Edit the
  headline or choose Lime, Mint or Violet, then Share story opens the Android chooser with a 1080 × 1920 PNG.
  The stickers represent up to ten foods by distinct days logged in the last 28 days. Quick calories are excluded.
  FoodRotationScreenTest checks the empty diary and reads the attachment from the chooser.
- `food-tab` the Food tab: the day's title, the week strip, the summary, the timeline, Scan,
  `Add food` and quick kcal at the bottom; a waiting plate shows above them.
- `food-routines` appears below today’s diary with `USUALLY AROUND NOW` or `AFTER TRAINING` after at least three days of similar
  meals. `Log meal` adds every ingredient with one Undo. `Adjust` previews a change before logging, saving a meal or
  choosing usual portions. The options menu explains the suggestion, prioritizes it or hides it. Manage restores hidden
  suggestions. The JVM screen tests use `food-routine` for the breakfast at 10:00.
- `food-strip` the week strip: the seven days of the week of the day shown as bars against the goal, today marked, a tap
  opens a day, a day to come is not tappable, the arrows (or a swipe) move a week, never into the future.
- `food-macros` calories, protein, carbs and fat against their goals; past a goal "N over" in the same colours.
- `food-streak` the calorie streak, under today's calories on the Home card and the Food tab (today only): "N days in a
  row on goal", "· today keeps it going" while today is not on goal yet, "· best N" when an earlier run was longer. Hidden until a streak starts. A day is on goal within a tenth of the calorie goal, in the
  direction of the weight goal: losing up to the goal, gaining at least the goal, maintaining either side. Every day is
  held against today's goal. Nothing without a calorie goal.
- `food-extra` "Eat more or less today?" under today's calories and on the full Food card: `−300`, `Normal`, `+300`, `+500`
  and `Other`, today only. The next five days each carry a fifth the other way. `ExtraTodayScreenTest` covers undo, restart,
  an own amount and a workout logged on a day that was given more.
- `food-goal` the goal sheet: calories, protein, carbs and fat (the last two optional), "Fill carbs and fat from the rest".
- `food-dish` "Dish photo" beside `Scan barcode` and `Nutrition label` under the food search field, only on a phone that has Gemini Nano
  (Android's AICore, asked through ML Kit's Prompt API each time the add screen opens): the camera app or the photo
  picker, the photo shown to the model on the phone and thrown away, the foods it names found among the foods the phone
  knows at the grams it guessed, `Put 3 foods on the plate`, and `Search` for a name the phone knows no food for. The
  calories are the foods', never the model's.
- `food-copy` "Copy day as Markdown" under `Manage` in the Food tab's bar: the day shown, as Markdown, on the clipboard; "Share" on its
  snackbar opens the share sheet with the same text.
- `food-add` the add screen: search, Scan, `USUAL AT THIS TIME`, `RECENT` (or `COMMON FOODS` on a new phone), `MEALS`,
  `Type a barcode`, `New food`, `Quick kcal` (`Scan barcode`, `Nutrition label` and `Dish photo` sit below search); `+` on a row, a check on a row that
  is on the plate.
- `food-plate` shows the selected count and protein, `Edit portions` and `Log N foods · X kcal`. A tap on a selected row edits that portion. Undo restores the previous diary. Unlogged selections survive leaving the screen or app.
- `food-schedules` in Manage lets you choose a food or saved meal. New schedules start tomorrow, weekdays at 08:00, with `Ask me` selected. `Log` and `Skip` both offer Undo. Tap a diary entry to schedule its displayed portion without changing the diary.
- `food-usual` the foods usual around this time of day, the most often logged first.
- `food-run` Scan opens the product and portion for review. Only `Add X kcal to the plate` adds it. Closing leaves
  the plate alone. Both return to Add food and the camera opens only on the next tap of Scan. A product already on
  the plate shows "Already on your plate. Add another portion?" The manual entry offered after a scanner failure
  also opens the review. Choosing `Type a barcode` directly still collects successive barcodes on the plate.
- `food-lookup` a barcode the phone knows needs no network; one Open Food Facts knows is kept.
- `food-own` an own food from its form.
- `food-quick` quick kcal: on the day logged at once, on the add screen onto the plate.
- `food-pictures` one illustration per group. Saved meals can override the automatic picture with `Change meal picture`.
  Unrelated items keep their individual names when expanded. In the food fixture, search for milk, put Milk, whole on
  the plate, clear search and add Whey protein powder. Expect PROTEIN SHAKE, 259 kcal and 129 g protein left after logging.
  On compact displays expand the plate to see the projection. Log, expand the shake and check both portions.
  `ShakeScreenTest` verifies the saved picture, repeat logging and the workout recap's Log shake and Undo actions.
- `food-timeline` the day's entries grouped by logging action, with Combine and Undo across rows; a group opens to its entries; "Save as meal"; an entry's time changed from its sheet.
- `food-again` one tap logs a food again, with Undo. The row stays above the diary alongside usual meals.
- `food-edit` a tap on an entry changes its amount (and time). Remove from diary and swipe both offer Undo.
- `food-days` earlier days: logged there, not today.
- `food-search` what the phone knows filters as it is typed; "Search Open Food Facts" asks Search-a-licious once; a hit
  without its calories is looked up by its barcode.
- `food-meals` "Save as meal" makes a meal; its chip logs every food of it with Undo; Manage → Saved meals opens a meal to log, schedule, edit or remove.
- `food-pick` a long press on an entry picks it for a meal (a long press on a group picks all of it); then a tap picks or
  drops an entry, across the groups; the bar `N picked` with `Stop picking` and `Save as meal` takes the place of Scan and
  Add; Back stops picking. The sheet `New meal` shows the picture, the suggested dish name or time of day, the
  calories with a bar of protein, carbs and fat (described `2 foods · 375 kcal · 51 g protein, 45 g carbs, 1 g fat`),
  `IN THIS MEAL` with `Take <name> out` and `MORE FROM THIS DAY` with `Add <name>`. Saved: `Saved <name>. One tap under
  Log again adds it.` On the JVM: `FoodScreenTest` "two foods eaten apart become a meal".
- `food-copy` "Copy yesterday" on an empty day logs what the day before holds, with Undo.
- `food-week` Progress › History › Summary › Food: the last seven days; a bar opens its day on the Food tab.
- `food-credit` where the data comes from, and what leaves the phone.
- `food-weight` the weight row in Manage (the trend and change a week) and its sheet: one
  weight a day in the unit of the settings, an earlier day by its arrow, a second weight replaces the first, Delete with
  Undo.
- `food-burn` what the lifter burns: calories eaten a day minus the trend's change at 7,700 kcal per kg over 21 days, once
  14 days with food logged count (a "Learning" ring, "9/14", and the last 21 days as a strip before). Shown as a sum: a bar
  of what was eaten plus what the body gave up (or minus what it stored), a sentence, "N of 21 days logged", "N weigh-ins",
  and "How is this worked out?", which opens an explainer with two sliders under it.
- `food-plan` staying on plan: a calorie goal that points the other way of the weight goal ("Your plan doesn't add up",
  with "Switch to X kcal · +50 XP", "Start slower", "Keep X and change my goal to Gain"), the goal sheet's "X kcal doesn't
  fit this goal", and the week against the plan in Manage → Weekly check-in ("THIS WEEK", a bar a day, "Planned this week",
  "On course for") with a word that gets firmer the more days go off plan. Days on plan earn 30 XP once they are over;
  "Comeback" and "Plan week" medals in the case.
- `food-pace` the goal sheet's weight goal: lose, maintain or gain at most 1% of the trend a week, the calories that pace
  takes, protein from the weight, "Adjust my target each week".
- `food-check-in` the weekly check-in on the Food tab: the burn last week and now, why it moved ("What you ate", "Your
  weight"), "To lose 0.5 kg a week" with the old goal struck through and the new target, Take or Keep;
  gone for the week once answered, back after a restart while it is not.
- `food-weight-progress` Progress › Body: the weights as dots, the trend as a line, the range, the trend, its
  change a week and what the lifter burns, `Log weight`.
- `food-weight-why` Progress › Body, under the latest weight: why the weight moves or holds, `You eat` against `You burn`, the
  days above and below the burn, `What if you ate…` as a preview. `--state food-weight-mismatch`: the log does not fit
  the weight, `Show a day that looks short` picks the day and `Open food log` leads to it. `Show all numbers` opens the week's detail.
- `food-weight-target` Progress › Body › `Goal`: a weight to reach by a day (`Set a weight goal`: the number, the
  day from the date picker, the pace it takes), then how far the trend came from where it stood: the share of the way, what
  is left, the days left, the change a week it takes and whether the trend is ahead of a straight line or behind it. The
  goal pace follows the target. The Weight row in Manage shows the trend. `Change weight goal`, `Remove weight goal` then `Save removal` or `Cancel`.
- `food-label` "Nutrition label" beside `Scan barcode` under the food search field, and "Read from a photo" in a new food's form: the
  camera app or the system's photo picker (no permission for either), the photo read on the phone by ML Kit and thrown
  away, and the own food form filled per 100 g or ml with the serving the label names, the name empty and focused, each
  value marked `read` or `check` (calm, no warning colour); "No nutrition table found" with `Try again` and `Type it in`.
  Nothing is saved or logged until `Save food`.
- `food-icons` a picture of what each food is, left of its name: in the day's entries, the add screen's rows, the plate,
  the "Again" chips, and 64 dp on top of the add sheet. A scanned product normally uses its Open Food Facts category.
  "High Protein Pudding Schoko" gets the plum Protein pudding tub even under dairy desserts.
  "High Protein Milchreis Zimt" gets the brown rice pudding cup, also by barcode. Ehrmann puddings use
  the flavour next to the cup. Andechser Skyr matches by barcode or brand and name. Pizzas match by barcode or topping
  across brands, e.g. "Pizza Diavolo" shows Pizza Diavola and "Thunfischpizza" shows Pizza Tonno.
  "Andechs Skyr" means the plain cup. A plain food has its own
  picture. Otherwise the app guesses from the English or German name and falls back to a plate. Tap the picture on
  the add sheet or own food form to open the picture grid. "Find a picture" accepts English and German
  names, including "Haehnchenbrust". The choice is kept.

- Open a named diary entry and tap "Why this picture?" to review the reason. A saved picture with no
  recorded origin stays a saved picture. Choose a picture, undo the change, or preview a request.
- Settings → Food pictures → Food picture style switches packaged foods between "Plain packs" (the default, no brands) and "Original
  packs". The sheet shows both with the same four foods. A `-Pplay` build has no original packs and no such setting.
- Settings → Food pictures → Missing pictures lists distinct logged foods, newest first. "Copy all requests" always previews
  only general and missing pictures, including when "Show all logged foods" is on. Check that the barcode
  switch updates the text. Cancel leaves the clipboard unchanged. Copy includes no times, amounts or nutrition.

## How to get to it (user POV)

The `Food` tab, or Home › the "Food today" card (`FOOD TODAY`, `Scan`, `Add food`, `Quick kcal`). On the Food tab: the day at the top (`Show week` reveals
`Previous week` and `Next week`), with `Manage` (`Copy day as Markdown`, `Save as meal`, `Food data`);
the days of the week (described `Wed 25, 1,366 kcal`, today `..., today`). `Macros` expands the summary and reveals
`Edit targets`. `Log again` offers one-tap logging. Open a diary group (`07:30, 3 foods, 546 kcal`) or an entry
(`Skyr Natur, 450 g, 270 kcal`) to edit it. `Scan`, `Add food` and `Quick kcal` stay at the bottom. On the add screen
use `Search foods` and `Put <name> on the plate`, then `Edit portions` or `Log N foods · X kcal`.
Manage → Weight opens the weight sheet with `Pick date`,
`Today`, `Yesterday`, the number (described `weight 82.4 kg`, a tap types it), `Save 82.4 kg` and, for a day with a weight,
`Delete`. On or after a Monday with enough data, `WEEKLY CHECK-IN` in Manage → Weekly check-in with `Take X kcal` and `Keep Y kcal`. The
goal sheet (Manage → Daily targets) has `WEIGHT GOAL` below the macros: `Lose`, `Maintain`, `Gain`, the pace (described `pace 0.5 kg a
week`), `Adjust my target each week`. `Progress` › `Body`: `3 months`, `1 year`, `All`, the chart (described
`Weight over time, N weights, trend ...`), `Trend`, `Change`, `You burn`, `Log weight`. Its `Goal` card: `Set a weight goal`
(then `Change weight goal`) opens `Weight goal` with the number (described `goal weight 80 kg`, a tap types it), the day
(`Tue, Mar 16, 2027`, a tap opens the system's `Select date` with `Change to next month`, days described `Tuesday, March
16, 2027`, `OK`) with `Two weeks earlier`, `Two weeks later`, `3 months`, `6 months`, `12 months`. Under them the verdict,
described `−0.21 kg a week. 0.25% of your weight. Comfortable. ... Eat about X kcal a day. Y kcal under what you burn.`
(`Comfortable`/`Ambitious`/`Too fast`, gaining `Lean gain`/`Fast gain`/`Mostly fat`); then `Save goal · eat X kcal`
(it sets the calorie goal too), or for a pace too fast `Move the day to Feb 2, 2027` in its place; `Remove weight goal` then `Save removal` or `Cancel`.
With a goal the chart adds a dashed plan (summary `..., dashed: the plan to 80 kg by Mar 16, 2027`) and a dotted forecast,
and the card is described `Goal 80 kg by Mar 16, 2027, <status>, 9% of the way, 83.3 kg → 82.9 kg, 2.9 kg to go, ...`:
`Just started` and `Forecast` `From <day>` for its first two weeks, then `On plan`, `0.4 kg behind plan`, `Trend is
unsure`, a forecast day, `Why you are behind` / `What is working` / `Why there is no forecast`, and when late `Pick one`
with `Keep <day> · eat X kcal` and `Move the day to <day>`. The screen test `a weight to reach by a day, ...`
(`FoodScreenTest`) walks the sheet; `GoalPlanTest` the forecast and the two ways back (a goal falls behind only after
weeks, so no journey reaches it); only the picker's look needs a phone.

The photo of a label: on the add screen, `Nutrition label` under the search; the sheet
`Photo of the label` with `Take a photo` and `Choose a photo`; the picker's photos described `Photo taken on Nov 27,
2026 4:20 PM`; then the form `New food` with "Read from the photo of the label.", `Read another photo` beside `PER 100
G`, and each value read marked by a chip described `Calories read from the photo` (or `..., check it`) above its number
(`calories per 100 g 200 kcal`). A new food's form offers `Read from a photo` beside `PER 100 G`; with a barcode nobody
knew above it, `Save food` is below the fold. A photo without a table: "No nutrition table found on this photo. ..."
with `Try again` and `Type it in`.

The pictures are decoration next to a name and have no description of their own; the add sheet's picture and the own food
form's are buttons described `Picture: Skyr`, and open the sheet `Picture` with one cell per picture, each described by its
name (`Milk`, `Protein shake`, `Oats and muesli`, ...) and selected or not.

## Driving it with eisenctl

Preconditions: `--state food`: fresh data, a goal of 2,400 kcal and 160 g protein, and `Skyr Natur` (Milbona, 60 kcal
and 11 g protein per 100 g, a pack of 450 g) found before by its barcode `4056489000006`, so typing it needs no network.
Nothing is logged. `--state food-history` adds two weeks of eight foods at fixed times of day (see `SKILL.md`).
`--state food-weight` holds four weeks, Monday to Sunday, of three meals a day (two days without any) and most mornings'
weights (84.2 kg down to 82.4 kg, six mornings without, one 1.5 kg high), a goal of 2,400 kcal and to lose 0.5 kg a week; the
driver moves it so its last day is the Sunday before today, so the check-in is due and its numbers are the same whatever
day the journey runs: 2,650 kcal burnt the week before, 2,740 now ("Your burn went up 90 kcal"), a target of 2,200.

Open Food Facts is not asked: a debug build answers from the app's `files/off/` when that folder exists
(`product/<barcode>.json`, `search/<query>.json`; a missing file is no network). The recipes copy the real answers saved
for the tests (`apps/android/app/src/test/resources/off`) there. The recipes use the separate `Type a barcode`
action. `AddFoodScreenTest` supplies the barcode from the camera, adjusts a portion, adds it, then dismisses a
second scan of the same product. The scanner's own screen is driven by `eisenctl release-smoke`.

**One food in two taps, and a typed barcode onto the plate** (`food-card`, `food-tab`, `food-add`, `food-plate`,
`food-lookup`). Home shows the card under the workout. `Add food` on the card opens the add screen; a new phone offers common
foods; `+` and `Log` log a banana. The Skyr's barcode lands on the plate immediately while a background request checks for missing product data, the sheet stays for the next one; `Log 1 food · 270 kcal` logs it.

```sh
eisenctl launch --state food
eisenctl adb shell "run-as io.github.alexanderop.eisen mkdir -p files/off/product"
eisenctl visible "Settings" && for i in 1 2 3 4; do eisenctl visible "FOOD TODAY" "Add food" 2> /dev/null && break; eisenctl scroll down; done
eisenctl visible "FOOD TODAY" "2,400 kcal left" "0 / 2,400 kcal" "Protein 0 / 160 g, carbs 0 g, fat 0 g" "Scan" "Add food" && eisenctl small && eisenctl shot 01-home-card
eisenctl tap "Add food" && eisenctl wait "COMMON FOODS" && eisenctl has "Add food" "Search foods" "Scan barcode" "Banana" && eisenctl tap "Put Banana on the plate" && eisenctl wait "Log 1 food · 105 kcal" && eisenctl has "Take Banana off the plate" && eisenctl tap "Log 1 food · 105 kcal" && eisenctl wait "Logged 1 food"
eisenctl has "2,295 kcal left" "Banana, 118 g, 105 kcal" && eisenctl shot 02-banana
eisenctl tap "Add food" && eisenctl wait "Search foods" && eisenctl tap "Type a barcode" && eisenctl wait "Look up"
eisenctl type 4056489000006 && eisenctl tap "Look up" && eisenctl wait "Skyr Natur is on the plate, 1 food now. Type the next barcode, or close this." && eisenctl shot 03-typed-run
grep -q "answered product 4056489000006 from files/off" "$(eisenctl log)"
eisenctl tap "Close" && eisenctl wait "Log 1 food · 270 kcal" && eisenctl visible "Plate, 1 food · 270 kcal" "Edit portions" "Log 1 food · 270 kcal" && eisenctl tap "Log 1 food · 270 kcal" && eisenctl wait "2,025 kcal left" && eisenctl has "Skyr Natur, 450 g, 270 kcal" "Combine" && eisenctl shot 04-day
jq -e '(.foodLog | map([.name, .amount, .kcal]) == [["Banana", 118, 105], ["Skyr Natur", 450, 270]]) and (.foodLog[1].foodId == "off:4056489000006") and (.foodLog[1].protein == 49.5)' "$(eisenctl state 05-state)"
eisenctl tab Today && eisenctl wait "Settings" && for i in 1 2 3 4 5 6; do eisenctl visible "2,025 kcal left" 2> /dev/null && break; eisenctl scroll down; done && eisenctl has "2,025 kcal left" && eisenctl has "375 / 2,400 kcal" "Protein 51 / 160 g, carbs [0-9]+ g, fat [0-9]+ g" && eisenctl shot 06-home-after
eisenctl doctor && eisenctl cleanup
```

**A run of typed barcodes: known, found, not found and no network, onto the plate** (`food-run`, `food-lookup`,
`food-own`, `food-plate`). Four barcodes one after the other without leaving the sheet: the Skyr the phone knows, Nutella
found and kept, `4260999999990` not found (its own food form, saved, and the run goes on), and a Coca-Cola first without
an answer, then with it. The plate opens; Nutella goes to half, the Coca-Cola comes off; one button logs the rest.

```sh
eisenctl launch --state food
eisenctl adb shell "rm -rf /data/local/tmp/eisen-off" && eisenctl adb push apps/android/app/src/test/resources/off /data/local/tmp/eisen-off > /dev/null
eisenctl adb shell "run-as io.github.alexanderop.eisen sh -c 'mkdir -p files/off/product && cp /data/local/tmp/eisen-off/product/4260999999990.json /data/local/tmp/eisen-off/product/3017620422003.json files/off/product/'"
eisenctl tab Food && eisenctl wait "2,400 kcal left" && eisenctl tap "Add food" && eisenctl wait "Search foods" && eisenctl tap "Type a barcode" && eisenctl wait "Look up"
eisenctl type 4056489000006 && eisenctl tap "Look up" && eisenctl wait "Skyr Natur is on the plate, 1 food now.*"
eisenctl type 3017620422003 && eisenctl tap "Look up" && eisenctl wait "Nutella is on the plate, 2 foods now.*"
eisenctl type 4260999999990 && eisenctl tap "Look up" && eisenctl wait "Open Food Facts does not know this barcode. Add it as your own food." && eisenctl has "Barcode 4260999999990" "Read from a photo" && eisenctl shot 07-own-food
eisenctl tap "Name" && eisenctl type "Tante Emma Quark" && eisenctl back && eisenctl tap "calories per 100 g 0 kcal" && eisenctl type 70 && eisenctl back
for i in 1 2 3; do eisenctl visible "Save food" 2> /dev/null && break; eisenctl scroll down; done
eisenctl tap "Save food" && eisenctl wait "Tante Emma Quark is on the plate, 3 foods now.*"
eisenctl type 5449000000996 && eisenctl tap "Look up" && eisenctl wait "No network. Check the connection and try again." && eisenctl visible "Try again" && eisenctl shot 08-no-network
eisenctl adb shell "run-as io.github.alexanderop.eisen cp /data/local/tmp/eisen-off/product/5449000000996.json files/off/product/"
eisenctl tap "Try again" && eisenctl wait "Coca-Cola Original is on the plate, 4 foods now.*" && eisenctl tap "Close" && eisenctl wait "Log 4 foods · 2,641 kcal"
eisenctl tap "Plate, 4 foods · 2,641 kcal" && eisenctl wait "Nutella, 400 g, 2,156 kcal" && eisenctl shot 09-plate-open
eisenctl tap "Nutella, 400 g, 2,156 kcal" && eisenctl wait "Update selection" && eisenctl has "Remove from selection" "½ = 200 g" && eisenctl shot 10-plate-item && eisenctl tap "½ = 200 g" && eisenctl wait "Update selection" && eisenctl tap "Update selection"
eisenctl wait "Nutella, 200 g, 1,078 kcal" && eisenctl tap "Take Coca-Cola Original off the plate" && eisenctl tap "Done" && eisenctl wait "Log 3 foods · 1,418 kcal" && eisenctl tap "Log 3 foods · 1,418 kcal" && eisenctl wait "Logged 3 foods" && eisenctl has "982 kcal left"
jq -e '(.foods | map(select(.source == "own" and .barcode == "4260999999990" and .kcal == 70)) | length == 1) and (.foods | map(.id) | index("off:3017620422003") != null) and (.foodLog | map(.kcal) == [270, 1078, 70]) and ([.foodLog[].at] | unique | length == 1)' "$(eisenctl state 11-state)"
eisenctl adb shell "rm -r /data/local/tmp/eisen-off"
eisenctl doctor && eisenctl cleanup
```

**Combine two logs and undo** (`food-timeline`). Log a plate and then a banana separately.
Expect two rows, then a single meal with the same calories, then the original rows after Undo.

```sh
eisenctl launch --state food
eisenctl tab Food
eisenctl wait "Add food"
eisenctl tap "Add food"
eisenctl wait "Put Banana on the plate"
eisenctl tap "Put Banana on the plate"
eisenctl tap "Put Oats, rolled on the plate"
eisenctl wait "Log 2 foods · 408 kcal"
eisenctl tap "Log 2 foods · 408 kcal"
eisenctl wait "Add food"
eisenctl tap "Add food"
eisenctl wait "Put Banana on the plate"
eisenctl tap "Put Banana on the plate"
eisenctl wait "Log 1 food · 105 kcal"
eisenctl tap "Log 1 food · 105 kcal"
eisenctl wait Combine
eisenctl shot rows
eisenctl tap Combine
eisenctl wait "Combine into one meal"
eisenctl tap ".*, 2 foods, 408 kcal"
eisenctl tap "Banana, 118 g, 105 kcal"
eisenctl shot select
eisenctl tap "Combine into one meal"
eisenctl wait ".*, 3 foods, 513 kcal"
eisenctl shot combined
eisenctl tap Undo
eisenctl wait Combine
eisenctl doctor
eisenctl cleanup
```

**Usual at this time, a breakfast of usual foods in five taps, and the timeline** (`food-usual`, `food-add`,
`food-plate`, `food-timeline`, `food-edit`). On two weeks of history `USUAL AT THIS TIME` holds the food eaten nearest
this time of day (the fixture has one every three hours, so the recipe works it out from the phone's clock; the one
before or after it may be there too, the most recent first). `Add food`, `+` on the first three rows, `Log`: one group of
three in the timeline, which opens to its entries. An entry's hour is typed in its sheet; it stays in the group.

```sh
eisenctl launch --state food-history
t=$(( 10#$(eisenctl adb shell date +%H | tr -d '\r') * 60 + 10#$(eisenctl adb shell date +%M | tr -d '\r') )) && usual="$(echo 'Milk, 2% fat|Banana|Oats, rolled|Skyr Natur|Rice, white, cooked|Apple|Chicken breast, grilled|Cottage cheese, 2% fat' | cut -d'|' -f$(( t / 180 + 1 )))" && echo "now $t, usual $usual"
eisenctl tab Food && eisenctl wait "2,400 kcal left" && eisenctl tap "Add food" && eisenctl wait "USUAL AT THIS TIME"
eisenctl texts | sed -n '/^text=USUAL AT THIS TIME/,/^text=RECENT/p' | grep -q "^text=$usual	" && eisenctl has "RECENT" && eisenctl shot 12-usual
eisenctl tap "Put .* on the plate" 1 && eisenctl wait "Plate, 1 food · .*" && eisenctl wait "Put .* on the plate" && eisenctl tap "Put .* on the plate" 1 && eisenctl wait "Plate, 2 foods · .*"
eisenctl wait "Put .* on the plate" && eisenctl tap "Put .* on the plate" 1 && eisenctl wait "Plate, 3 foods · .*" && eisenctl shot 13-breakfast-plate
eisenctl tap "Log .* kcal" && eisenctl wait "Logged 3 foods" && eisenctl tap "[0-9]{1,2}:[0-9]{2}(.[AP]M)?, 3 foods, .* kcal"
eisenctl has "$usual, [0-9.]+ (g|ml), [0-9,]+ kcal" "Ingredients" && eisenctl shot 14-timeline
for i in 1 2 3; do eisenctl visible "Save as meal" 2> /dev/null && break; eisenctl scroll down; done
eisenctl visible "Save as meal"
# Dragging down at the top dismisses the sheet. Scroll back only if the ingredient is out of view.
if ! eisenctl visible "$usual, [0-9.]+ (g|ml), [0-9,]+ kcal" 2> /dev/null; then eisenctl scroll up; fi
jq -e --arg usual "$usual" '(.foodLog | length == 115) and (.foodLog[112:] | map(.name) | index($usual) != null) and ([.foodLog[112:][].at] | unique | length == 1)' "$(eisenctl state 15-state)"
eisenctl tap "$usual, [0-9.]+ (g|ml), [0-9,]+ kcal" && eisenctl wait "Save changes" && eisenctl tap "Time [0-9]{1,2}:[0-9]{2}(.[AP]M)?" && eisenctl wait "Select time"
# Choose an hour six hours away, keeping the current AM/PM half when applicable.
if eisenctl visible Keyboard 2>/dev/null; then eisenctl tap Keyboard; fi
nh=$(( (t / 60 + 5) % 12 + 1 ))
eisenctl wait Clock && eisenctl type "$(printf %02d "$nh")" && eisenctl tap "Set time" && eisenctl wait "Save changes" && eisenctl shot 16-entry-time && eisenctl tap "Save changes"
eisenctl wait "[0-9]{1,2}:[0-9]{2}(.[AP]M)?, 3 foods, .* kcal" && jq -e '[.foodLog[112:][].at] | unique | length == 2' "$(eisenctl state 17-state)"
eisenctl doctor && eisenctl cleanup
```

**Macros, the goal and its fill, the week strip and yesterday, quick kcal, the credit** (`food-macros`, `food-goal`,
`food-strip`, `food-days`, `food-quick`, `food-credit`). "Fill carbs and fat from the rest" makes 289 g carbs and 67 g fat
of 2,400 kcal and 160 g protein. A quick 2,520 kcal goes past the goal: "120 kcal over", in the same colours. Yesterday,
a tap on the strip, takes 500 kcal that today does not count; the next week is not to be had; the Food tab tapped again
is today.

```sh
eisenctl launch --state food
eisenctl tab Food && eisenctl wait "2,400 kcal left" && eisenctl tap "Show week" && eisenctl tap "Macros" && eisenctl visible "Hide week" "Previous week" "Manage" "Calories 0 / 2,400 kcal" "Protein 0 / 160 g" "Carbs 0 g" "Fat 0 g" "Edit targets" && eisenctl small
eisenctl tap "Edit targets" && eisenctl wait "Goal per day" && eisenctl scroll down && eisenctl tap "Fill carbs and fat from the rest" && eisenctl has "carbs goal 289 g" "fat goal 67 g" && eisenctl shot 18-goal
for i in 1 2 3; do eisenctl visible "Save goal" 2> /dev/null && break; eisenctl scroll down; done
eisenctl tap "Save goal"
eisenctl wait "Carbs 0 / 289 g" && eisenctl has "Fat 0 / 67 g" && eisenctl tap "Quick kcal" && eisenctl wait "Add 0 kcal" && eisenctl type 2520 && eisenctl wait "Add 2,520 kcal" && eisenctl tap "Add 2,520 kcal"
eisenctl wait "120 kcal over" && eisenctl has "Calories 2,520 / 2,400 kcal · 120 over" && eisenctl shot 19-over
y="$(date -v-1d '+%a %-d')" && { eisenctl has "$y(, .*)?" 2> /dev/null || eisenctl tap "Previous week"; }
eisenctl tap "$y(, .*)?" && eisenctl wait "Yesterday" && eisenctl has "Nothing logged on this day yet." "2,400 kcal left" && eisenctl tap "Quick kcal" && eisenctl wait "Add 0 kcal" && eisenctl type 500 && eisenctl tap "Add 500 kcal" && eisenctl wait "1,900 kcal left" && eisenctl shot 20-yesterday
eisenctl has "$y, 500 kcal" && eisenctl tab Food && eisenctl wait "Hide week" && eisenctl has "120 kcal over" ".*, 2,520 kcal, today" && eisenctl shot 21-week-strip
eisenctl tap "Next week" && eisenctl has "Hide week"
jq -e '(.foodGoal == {"kcal": 2400, "protein": 160, "carbs": 289, "fat": 67}) and (.foodLog | map(.kcal) == [2520, 500]) and (.foodLog[1].day < .foodLog[0].day)' "$(eisenctl state 22-state)"
eisenctl tap "Manage" && eisenctl tap "Food data" && eisenctl wait "Food data: Open Food Facts \(ODbL\) and USDA FoodData Central" && eisenctl shot 23-credit && eisenctl tap "Close"
eisenctl doctor && eisenctl cleanup
```

**Search, Again, change and delete with Undo** (`food-search`, `food-again`, `food-edit`). Typing filters the phone's
foods; the button asks Open Food Facts once; a hit without calories is looked up by its barcode when tapped, its amount
picked for the plate. After the Skyr is logged its chip logs it again with one tap; Undo takes that back. A tap on an
entry and `½` make it 225 g; a swipe deletes it and Undo brings it back.

```sh
eisenctl launch --state food
eisenctl adb shell "rm -rf /data/local/tmp/eisen-off" && eisenctl adb push apps/android/app/src/test/resources/off /data/local/tmp/eisen-off > /dev/null
eisenctl adb shell "run-as io.github.alexanderop.eisen sh -c 'mkdir -p files/off/search files/off/product && cp /data/local/tmp/eisen-off/search/skyr.json files/off/search/ && cp /data/local/tmp/eisen-off/product/4337185761638.json files/off/product/'"
eisenctl tab Food && eisenctl wait "2,400 kcal left" && eisenctl tap "Add food" && eisenctl wait "Search foods" && eisenctl tap "Search foods" && eisenctl type skyr && eisenctl wait "Skyr Natur"
# When no soft keyboard is visible, Back closes Add food.
if eisenctl adb shell dumpsys input_method | grep -q 'mIsInputViewShown=true'; then eisenctl back; fi
eisenctl tap "Search Open Food Facts" && eisenctl wait "Skyr Vanille" && eisenctl has "Skyr Natur" "OPEN FOOD FACTS" "K Classic · tap to look up its calories" && eisenctl shot 24-search
grep -q "answered search skyr from files/off (found)" "$(eisenctl log)"
eisenctl tap "K Classic · tap to look up its calories" && eisenctl wait "Add 64 kcal to the plate" && eisenctl has "Skyr natur" "K-Classic" "64 kcal · 11 g protein" "1 serving 100 g" "1 pack 500 g" && eisenctl shot 25-hit-looked-up && eisenctl tap "Close"
eisenctl tap "Put Skyr Natur on the plate" && eisenctl wait "Log 1 food · 270 kcal" && eisenctl tap "Log 1 food · 270 kcal" && eisenctl wait "2,130 kcal left"
for i in 1 2 3; do eisenctl visible "Add Skyr Natur 450 g again" 2> /dev/null && break; eisenctl scroll down; done
eisenctl visible "Add Skyr Natur 450 g again" && eisenctl tap "Add Skyr Natur 450 g again" && eisenctl wait "Added Skyr Natur, 450 g"
grep -qE "^text=Combine" "$(eisenctl shot 26-again | sed 's/png$/txt/')" && eisenctl tap "Undo" && eisenctl wait "Skyr Natur, 450 g, 270 kcal"
eisenctl tap "Skyr Natur, 450 g, 270 kcal" && eisenctl wait "Save changes" && eisenctl tap "½ = 225 g" && eisenctl wait "Save changes" && eisenctl tap "Save changes" && eisenctl wait "Skyr Natur, 225 g, 135 kcal"
set -- $(eisenctl texts | grep -E '^content-desc=Skyr Natur, 225 g, 135 kcal' | grep -oE '[0-9]+') && eisenctl adb shell input swipe 960 $(( ($4 + $6) / 2 )) 120 $(( ($4 + $6) / 2 )) 250
eisenctl wait "Deleted Skyr Natur" && grep -q "^text=Your first meal" "$(eisenctl shot 27-deleted | sed 's/png$/txt/')" && eisenctl tap "Undo" && eisenctl wait "Skyr Natur, 225 g, 135 kcal"
jq -e '.foodLog | map([.amount, .kcal]) == [[225, 135]]' "$(eisenctl state 28-state)"
eisenctl adb shell "rm -r /data/local/tmp/eisen-off"
eisenctl doctor && eisenctl cleanup
```

**The plate is kept: left, and across a restart** (`food-plate`). A banana on the plate, the add screen left: the Food
tab says what waits on the plate, Home asks nothing. The app is stopped and started again: the plate is still there,
in its file; `Clear` empties it without logging.

```sh
eisenctl launch --state food
eisenctl tab Food && eisenctl wait "2,400 kcal left" && eisenctl tap "Add food" && eisenctl wait "COMMON FOODS" && eisenctl tap "Put Banana on the plate" && eisenctl wait "Log 1 food · 105 kcal"
eisenctl tap "Back" && eisenctl wait "On the plate: 1 food · 105 kcal" && eisenctl shot 29-plate-waiting && eisenctl tab Today && eisenctl wait "Settings"
eisenctl adb shell "run-as io.github.alexanderop.eisen cat files/plate.json" | grep -q '"name":"Banana"'
eisenctl adb shell am force-stop io.github.alexanderop.eisen && eisenctl adb shell am start -n io.github.alexanderop.eisen/.MainActivity > /dev/null && eisenctl wait "Start workout"
eisenctl tab Food && eisenctl wait "On the plate: 1 food · 105 kcal" && eisenctl tap "On the plate: 1 food · 105 kcal" && eisenctl wait "Log 1 food · 105 kcal" && eisenctl has "Take Banana off the plate" && eisenctl shot 30-plate-after-restart
eisenctl tap "Edit portions" && eisenctl tap "Clear selection" && eisenctl wait "COMMON FOODS" && eisenctl gone "Log 1 food · 105 kcal"
! eisenctl adb shell "run-as io.github.alexanderop.eisen ls files" | grep -q plate.json
jq -e '.foodLog == []' "$(eisenctl state 31-state)"
eisenctl doctor && eisenctl cleanup
```

**Meals, copy yesterday and the week** (`food-meals`, `food-copy`, `food-week`). Yesterday, opened on the strip, gets the
Skyr and the oats from the plate; "Save as meal" makes them a meal under the name of the time of day (Breakfast, Lunch,
Snack or Dinner, so the recipe matches any). Today is empty: "Copy yesterday" logs both, Undo takes them back, and the
meal's chip logs both again with one tap. The meal is changed (the oats to 40 g, the Skyr out) and deleted; the log keeps
its numbers. Summary shows this calendar week (on Monday go to the previous week for yesterday); the bar of yesterday opens it on the Food tab.

```sh
eisenctl launch --state food
y="$(date -v-1d '+%a %-d')" && eisenctl tab Food && eisenctl wait "2,400 kcal left" && eisenctl tap "Show week" && { eisenctl has "$y" 2> /dev/null || eisenctl tap "Previous week"; }
eisenctl tap "$y" && eisenctl wait "Yesterday" && eisenctl tap "Add food" && eisenctl wait "Search foods" && eisenctl tap "Type a barcode" && eisenctl wait "Look up" && eisenctl type 4056489000006 && eisenctl tap "Look up" && eisenctl wait "Skyr Natur is on the plate.*" && eisenctl tap "Close"
eisenctl tap "Search foods" && eisenctl type oats && eisenctl wait "Oats, rolled" && eisenctl back && eisenctl tap "Put Oats, rolled on the plate" && eisenctl wait "Log 2 foods · 573 kcal" && eisenctl tap "Log 2 foods · 573 kcal" && eisenctl wait "1,827 kcal left"
eisenctl tap "Manage" && eisenctl tap "Save as meal" && eisenctl wait "Save meal" && eisenctl visible "New meal" "Name of the meal" "Breakfast|Lunch|Snack|Dinner" "2 foods · 573 kcal · 60 g protein, .* carbs, .* fat" "Save meal" && eisenctl shot 32-new-meal
eisenctl tap "Save meal" && eisenctl wait "Log again" && eisenctl has "Add meal (Breakfast|Lunch|Snack|Dinner), 573 kcal"
eisenctl tab Food && eisenctl wait "Today" && eisenctl visible "Nothing logged on this day yet." "Copy yesterday" "2 foods · 573 kcal" && eisenctl shot 33-copy-offer
eisenctl tap "Copy yesterday" && eisenctl wait "Copied 2 foods" && grep -q "^content-desc=1,827 kcal left" "$(eisenctl shot 34-copied | sed 's/png$/txt/')" && eisenctl tap "Undo" && eisenctl wait "2,400 kcal left"
for i in 1 2 3; do eisenctl visible "Add meal .*, 573 kcal" 2> /dev/null && break; eisenctl scroll down; done
eisenctl tap "Add meal .*, 573 kcal" && eisenctl wait "Added .*, 2 foods" && grep -q "^content-desc=1,827 kcal left" "$(eisenctl shot 35-meal-added | sed 's/png$/txt/')"
jq -e '(.meals | length == 1 and (.[0].items | map([.name, .amount, .kcal]) == [["Skyr Natur", 450, 270], ["Oats, rolled", 80, 303]])) and (.foodLog | length == 4) and ([.foodLog[2:][] | [.name, .amount, .kcal]] == [["Skyr Natur", 450, 270], ["Oats, rolled", 80, 303]])' "$(eisenctl state 36-state)"
eisenctl tap "Manage" && eisenctl tap "Saved meals" && eisenctl wait "Saved meals" && eisenctl tap "Breakfast|Lunch|Snack|Dinner" && eisenctl tap "Edit meal" && eisenctl wait "Change meal"
eisenctl tap "amount of Oats, rolled 80 g" && eisenctl type 40 && eisenctl back && eisenctl wait "152 kcal · 5 g protein" && eisenctl tap "Remove Skyr Natur" && eisenctl wait "1 food · 152 kcal · 5 g protein" && eisenctl shot 37-meal-changed
eisenctl tap "Save meal" && eisenctl wait "1 food · 152 kcal"
jq -e '(.meals[0].items | map([.name, .amount, .kcal]) == [["Oats, rolled", 40, 152]]) and (.foodLog | map(.kcal) == [270, 303, 270, 303])' "$(eisenctl state 38-state)"
eisenctl tap "Breakfast|Lunch|Snack|Dinner" && eisenctl tap "Remove saved meal" && eisenctl tap "Tap again to delete" && eisenctl wait "Saved meals"
jq -e '(.meals == []) and (.foodLog | map(.kcal) == [270, 303, 270, 303])' "$(eisenctl state 39-state)"
eisenctl tap "Close" && eisenctl wait "1,827 kcal left" && eisenctl tab Progress && eisenctl tap "History" && eisenctl tap "Summary" && eisenctl wait "Week"
if [ "$(date +%u)" = 1 ]; then eisenctl tap "Previous week"; fi
for i in 1 2 3; do eisenctl visible "Avg kcal" 2> /dev/null && break; eisenctl scroll down; done
eisenctl visible "Food" "Goal 2,400 kcal" "[A-Z][a-z]{2}, 573 kcal, 60 g protein" "Avg kcal" "573" "60 g" "0 of [1-7]" && eisenctl small && eisenctl shot 40-week
eisenctl tap "[A-Z][a-z]{2}, 573 kcal, 60 g protein" && eisenctl wait "Yesterday" && eisenctl has "1,827 kcal left" && eisenctl shot 41-bar-opens-day
eisenctl doctor && eisenctl cleanup
```

**Log a weight, correct it, an earlier day, delete with Undo; what the lifter burns is still learning** (`food-weight`,
`food-burn`, `food-weight-progress`). The card asks for a first weight; the sheet starts at 80 kg and takes 82.4 typed. A
second weight today replaces the first. Yesterday gets 82.8 by the arrow: the trend starts at 82.8 and today's 82.1 moves
it a tenth of the way, to 82.73. Today's weight deleted and brought back by Undo. Progress shows both weights and "Learning",
no day with food yet.

```sh
eisenctl launch --state food
eisenctl tab Food && eisenctl wait "2,400 kcal left"
eisenctl tap "Manage"
eisenctl visible "Weight" "Record a weigh-in" && eisenctl small && eisenctl shot 42-weight-card-empty
eisenctl tap "Weight" && eisenctl wait "Save 80 kg" && eisenctl visible "Weight" "Pick date" "Today" "weight 80 kg" "Save 80 kg" && eisenctl small
eisenctl tap "weight 80 kg" && eisenctl type 82.4 && eisenctl back && eisenctl wait "Save 82.4 kg" && eisenctl shot 43-logging && eisenctl tap "Save 82.4 kg"
eisenctl tap "Manage" && eisenctl wait "Weight trend 82.4 kg" && eisenctl visible "Weight" && eisenctl shot 44-weight-card
eisenctl tap "Weight" && eisenctl wait "Logged 82.4 kg on this day. Save replaces it." && eisenctl tap "weight 82.4 kg" && eisenctl type 82.1 && eisenctl back && eisenctl wait "Save 82.1 kg" && eisenctl tap "Save 82.1 kg" && eisenctl tap "Manage" && eisenctl wait "Weight trend 82.1 kg"
eisenctl tap "Weight" && eisenctl wait "Save 82.1 kg" && eisenctl tap "Yesterday" && eisenctl wait "Yesterday" && eisenctl tap "weight 82.1 kg" && eisenctl type 82.8 && eisenctl back && eisenctl wait "Save 82.8 kg" && eisenctl tap "Save 82.8 kg"
eisenctl tap "Manage" && eisenctl wait "Weight trend 82.7 kg"
jq -e '(.weights | map(.kg) == [82.8, 82.1]) and (.weights[0].day < .weights[1].day)' "$(eisenctl state 45-state)"
eisenctl tap "Weight" && eisenctl wait "Delete" && eisenctl tap "Delete" && eisenctl wait "Deleted the weight of today"
eisenctl shot 46-deleted && eisenctl tap "Undo" && eisenctl tap "Manage" && eisenctl wait "Weight trend 82.7 kg.*" && eisenctl tap "Close"
jq -e '.weights | map(.kg) == [82.8, 82.1]' "$(eisenctl state 47-state)"
eisenctl tab Progress && eisenctl tap "Body" && eisenctl wait "Log weight"
eisenctl visible "Body" "Log weight" "Your answer needs two weeks of food."
for i in 1 2 3 4 5; do eisenctl visible "Trend" "82.7 kg" 2> /dev/null && break; eisenctl scroll down; done
eisenctl visible "Trend" "82.7 kg" && eisenctl has "Weight over time, 2 weights, trend 82.7 kg, from 82.8 kg yesterday" && eisenctl small && eisenctl shot 48-progress
for i in 1 2 3 4; do eisenctl visible "You burn" "Learning" 2> /dev/null && break; eisenctl scroll down; done
eisenctl visible "You burn" "Learning" "0 of 14 days" && eisenctl shot 48-progress-learning
eisenctl doctor && eisenctl cleanup
```

**The weekly check-in taken; the weights and the trend in Progress** (`food-check-in`, `food-burn`, `food-weight-progress`).
Four weeks of food and weights: the Food tab shows the check-in with last week's numbers. Take makes 2,200 kcal the goal
and the card goes, also after a restart. Progress draws 22 weights as dots under the trend line.

```sh
eisenctl launch --state food-weight
eisenctl tab Food && eisenctl tap "Manage" && eisenctl tap "Weekly check-in" && eisenctl wait "WEEKLY CHECK-IN"
eisenctl visible "WEEKLY CHECK-IN" "Your burn went up 90 kcal" "Why it changed" "To lose 0.5 kg a week" "Take 2,200 kcal" "Keep 2,400 kcal" && eisenctl small && eisenctl shot 49-check-in
eisenctl tap "Take 2,200 kcal" && eisenctl wait "Target this week: 2,200 kcal" && eisenctl has "2,200 kcal left" && eisenctl shot 50-taken
eisenctl gone "Weekly check-in available"
jq -e '(.foodGoal.kcal == 2200) and (.weightGoal.checkIn | .took and .target == 2200 and .was == 2400)' "$(eisenctl state 51-state)"
eisenctl adb shell am force-stop io.github.alexanderop.eisen && eisenctl adb shell am start -n io.github.alexanderop.eisen/.MainActivity > /dev/null && eisenctl wait "Start workout"
eisenctl tab Food && eisenctl wait "2,200 kcal left" && eisenctl gone "Weekly check-in available"
eisenctl tap "Manage"
eisenctl visible "Weight" "Weight trend 83.3 kg.*" && eisenctl shot 52-weight-card && eisenctl tap "Close"
eisenctl tab Progress && eisenctl tap "Body" && eisenctl wait "Log weight"
eisenctl has "You eat: .* kcal" "You burn: .* kcal" && eisenctl shot 53-progress-why
for i in 1 2 3 4 5; do eisenctl visible "1 month" "Weight over time, 22 weights, .*" "Change" 2> /dev/null && break; eisenctl scroll down; done
eisenctl visible "Body" "1 month" "3 months" "12 months" "All" "Weight over time, 22 weights, trend 83.3 kg, .*" "Trend" "83.3 kg" "Change" && eisenctl small && eisenctl shot 53-progress-weight
eisenctl tap "All" && eisenctl has "Weight over time, 22 weights, trend 83.3 kg, .*, from 84.2 kg on .*"
for i in 1 2 3 4 5; do eisenctl visible "You burn" "kcal a day" 2> /dev/null && break; eisenctl scroll down; done
eisenctl visible "You burn" "[0-9],[0-9]{3}" "kcal a day" && eisenctl shot 53-burn
eisenctl doctor && eisenctl cleanup
```

**The check-in after a restart, the goal pace, the switch off and on, and the check-in kept** (`food-check-in`, `food-pace`).
The card comes back after the app is stopped with it open. The goal sheet's pace goes to 0.6 kg a week and the switch
off: the card goes and nothing of the goal changes. Switched on again the card is back with the target of the new pace
(2,740 − 0.6 × 1,100 = 2,080, to 50: 2,100); Keep leaves 2,400.

```sh
eisenctl launch --state food-weight
eisenctl tab Food && eisenctl tap "Manage" && eisenctl tap "Weekly check-in" && eisenctl wait "WEEKLY CHECK-IN"
eisenctl adb shell am force-stop io.github.alexanderop.eisen && eisenctl adb shell am start -n io.github.alexanderop.eisen/.MainActivity > /dev/null && eisenctl wait "Start workout"
eisenctl tab Food && eisenctl tap "Manage" && eisenctl tap "Weekly check-in" && eisenctl wait "WEEKLY CHECK-IN" && eisenctl has "To lose 0.5 kg a week" "Take 2,200 kcal"
eisenctl tap "Close" && eisenctl tap "Macros"
for i in 1 2 3; do eisenctl visible "Edit targets" 2> /dev/null && break; eisenctl scroll down; done
eisenctl tap "Edit targets" && eisenctl wait "Goal per day" && eisenctl has "Protein from your weight: 167 g"
for i in 1 2 3 4; do eisenctl visible "Save goal" 2> /dev/null && break; eisenctl scroll down; done
eisenctl visible "WEIGHT GOAL" "Lose" "Maintain" "Gain" "pace 0.5 kg a week" "Adjust my target each week" "Save goal" && eisenctl has "At most 1% of your weight a week: 0.8 kg." "You burn about [0-9],[0-9]{3} kcal. For this goal: [0-9],[0-9]{3} kcal a day." && eisenctl small && eisenctl shot 54-goal-pace
eisenctl tap "Increase pace" && eisenctl wait "pace 0.6 kg a week" && eisenctl tap "Adjust my target each week" && eisenctl tap "Save goal" && eisenctl wait "Edit targets"
eisenctl scroll up && eisenctl scroll up && eisenctl wait "2,400 kcal left" && eisenctl gone "Weekly check-in available"
eisenctl shot 55-switch-off
jq -e '(.weightGoal == {"direction": "lose", "pace": 0.6, "adjust": false, "checkIn": null}) and (.foodGoal == {"kcal": 2400, "protein": 160, "carbs": null, "fat": null})' "$(eisenctl state 56-state)"
eisenctl tap "Edit targets" && eisenctl wait "Goal per day" && for i in 1 2 3 4; do eisenctl visible "Save goal" 2> /dev/null && break; eisenctl scroll down; done
eisenctl tap "Adjust my target each week" && eisenctl tap "Save goal" && eisenctl wait "Manage" && eisenctl scroll up && eisenctl scroll up
eisenctl tap "Manage" && eisenctl tap "Weekly check-in" && eisenctl wait "WEEKLY CHECK-IN" && eisenctl has "To lose 0.6 kg a week" "Take 2,100 kcal" "Keep 2,400 kcal" && eisenctl tap "Keep 2,400 kcal"
eisenctl wait "2,400 kcal left" && eisenctl gone "Weekly check-in available"
jq -e '(.foodGoal.kcal == 2400) and (.weightGoal.adjust) and (.weightGoal.checkIn | (.took | not) and .target == 2100 and .was == 2400)' "$(eisenctl state 57-state)"
eisenctl doctor && eisenctl cleanup
```

**Pictures: a category's, a name's, and one chosen that stays** (`food-icons`, `food-lookup`, `food-own`). A typed barcode
takes its category's picture, an own food's follows its name and changes, a wrong one corrected stays after a restart. Edeka's Milch (`4311501065525`, a saved real answer filed
under `en:milks`) is answered from the local file and shows a milk carton; the Skyr the phone knew from build 25 has no
picture stored and shows the Skyr its name gives. The Skyr picture becomes ice cream from its plate item (Back first
puts the grid away without a choice). A new own food starts on the plate and follows the name typed ("Hafermilch" is
milk); the grid makes it oats. After a restart the Skyr still shows ice cream.

```sh
eisenctl launch --state food
eisenctl adb shell "rm -rf /data/local/tmp/eisen-off" && eisenctl adb push apps/android/app/src/test/resources/off /data/local/tmp/eisen-off > /dev/null
eisenctl adb shell "run-as io.github.alexanderop.eisen sh -c 'mkdir -p files/off/product && cp /data/local/tmp/eisen-off/product/4311501065525.json files/off/product/'"
eisenctl tab Food && eisenctl wait "2,400 kcal left" && eisenctl tap "Add food" && eisenctl wait "Search foods" && eisenctl tap "Type a barcode" && eisenctl wait "Look up"
eisenctl type 4311501065525 && eisenctl tap "Look up" && eisenctl wait "Milch is on the plate, 1 food now.*"
eisenctl type 4056489000006 && eisenctl tap "Look up" && eisenctl wait "Skyr Natur is on the plate, 2 foods now.*" && eisenctl tap "Close" && eisenctl wait "Log 2 foods · 910 kcal"
eisenctl tap "Plate, 2 foods · 910 kcal" && eisenctl wait "Milch, 1000 ml, 640 kcal" && eisenctl shot 58-plate-pictures
eisenctl tap "Milch, 1000 ml, 640 kcal" && eisenctl wait "Update selection" && eisenctl visible "Picture: Milk" "Update selection" && eisenctl shot 59-milk-sheet && eisenctl tap "Close"
eisenctl wait "Skyr Natur, 450 g, 270 kcal" && eisenctl tap "Skyr Natur, 450 g, 270 kcal" && eisenctl wait "Update selection" && eisenctl has "Picture: Skyr"
eisenctl tap "Picture: Skyr" && eisenctl wait "Picture" && eisenctl visible "Picture" "Close" && eisenctl has "Milk" "Yogurt" "Cinnamon rice pudding" && eisenctl small && eisenctl shot 60-picker
eisenctl back && eisenctl wait "Update selection" && eisenctl has "Picture: Skyr" && eisenctl tap "Picture: Skyr" && eisenctl wait "Picture"
for i in 1 2 3 4; do eisenctl visible "Ice cream" 2> /dev/null && break; eisenctl scroll down; done
eisenctl visible "Ice cream" && eisenctl has "Cookie" && eisenctl tap "Ice cream"
eisenctl wait "Picture: Ice cream" && eisenctl has "Update selection" && eisenctl shot 61-picked && eisenctl tap "Close"
jq -e '(.foods | map(select(.id == "off:4311501065525"))[0].icon == "milk") and (.foods | map(select(.id == "off:4056489000006"))[0].icon == "ice_cream")' "$(eisenctl state 62-state)"
eisenctl tap "Done" && eisenctl wait "Log 2 foods · 910 kcal"
for i in 1 2 3 4; do eisenctl visible "New food" 2> /dev/null && break; eisenctl scroll down; done
eisenctl tap "New food" && eisenctl wait "Save food" && eisenctl has "Picture: Plate"
eisenctl tap "Name" && eisenctl type "Hafermilch" && eisenctl back && eisenctl wait "Picture: Milk" && eisenctl shot 63-own-follows-name
eisenctl tap "Picture: Milk" && eisenctl wait "Picture"
for i in 1 2 3 4; do eisenctl visible "Oats and muesli" 2> /dev/null && break; eisenctl scroll down; done
eisenctl tap "Oats and muesli" && eisenctl wait "Picture: Oats and muesli"
eisenctl tap "calories per 100 g 0 kcal" && eisenctl type 45 && eisenctl back && eisenctl tap "Save food" && eisenctl wait "Add 45 kcal to the plate" && eisenctl has "Picture: Oats and muesli" && eisenctl tap "Close"
eisenctl wait "Log 2 foods · 910 kcal" && eisenctl tap "Log 2 foods · 910 kcal" && eisenctl wait "Logged 2 foods"
jq -e '.foods | map(select(.source == "own" and .name == "Hafermilch"))[0].icon == "cereal"' "$(eisenctl state 64-state)"
eisenctl adb shell am force-stop io.github.alexanderop.eisen && eisenctl adb shell am start -n io.github.alexanderop.eisen/.MainActivity > /dev/null && eisenctl wait "Start workout"
eisenctl tab Food && eisenctl wait "1,490 kcal left" && eisenctl tap "[0-9]{1,2}:[0-9]{2}(.[AP]M)?, 2 foods, 910 kcal" && eisenctl wait "Skyr Natur, 450 g, 270 kcal" && eisenctl shot 65-day-after-restart
eisenctl tap "Skyr Natur, 450 g, 270 kcal" && eisenctl wait "Save changes" && eisenctl has "Picture: Ice cream" && eisenctl tap "Close"
eisenctl adb shell "rm -r /data/local/tmp/eisen-off"
eisenctl doctor && eisenctl cleanup
```

**A food from a photo of its label: read, marked, saved and logged; a label to check; a photo with no table**
(`food-label`, `food-own`, `food-plate`, `food-credit`). The photos are real ones of Open Food Facts (CC BY-SA), in
`fixtures/labels/`: Gut & Günstig's Vanille Eis (a grid of 100 g and a portion of 50 g), Spaghetti with the head of its table
cut off (so every value is to check), and the front of a Nutella jar. Each is pushed to the emulator's pictures and picked in
the system's photo picker. The first pick backgrounds the task and kills Eisen with the picker open to check that
the result reaches the restored form. The camera app is not driven (the emulator's is a virtual
scene). The ice cream fills the form with 200 kcal, 1.6 g protein, 25.5 g carbs, 10.1 g fat and a serving of 50 g, each
`read`; named and saved, its amount for the plate starts at the serving, and the plate logs it.

```sh
eisenctl launch --state food
eisenctl adb shell "rm -f /sdcard/Pictures/eisen-label-*.jpg" && eisenctl adb push .claude/skills/verify-eisen/fixtures/labels/vanille-eis.jpg /sdcard/Pictures/eisen-label-vanille-eis.jpg > /dev/null && eisenctl adb shell content call --uri content://media --method scan_volume --arg external_primary > /dev/null
eisenctl tab Food && eisenctl wait "2,400 kcal left" && eisenctl tap "Add food" && eisenctl wait "Search foods"
for i in 1 2 3 4 5; do eisenctl visible "Nutrition label" "New food" 2> /dev/null && break; eisenctl scroll down; done
eisenctl visible "Type a barcode" "Nutrition label" "New food" && eisenctl small && eisenctl shot 66-label-entry
eisenctl tap "Nutrition label" && eisenctl wait "Choose a photo" && eisenctl visible "Photo of the label" "Take a photo" "Choose a photo" "Close" && eisenctl small && eisenctl shot 67-label-choice
eisenctl tap "Choose a photo" && eisenctl wait "Photo taken on .*"
# The picker is translucent. Home stops the underlying activity so Android saves its state.
eisenctl adb shell am start -W -a android.intent.action.MAIN -c android.intent.category.HOME
# Home can be drawn before Eisen has stopped. Kill only after the system holds its saved bundle.
for i in 1 2 3 4 5 6 7 8 9 10; do state="$(eisenctl adb shell dumpsys activity activities | grep -A38 'Hist.*io.github.alexanderop.eisen/.MainActivity')"; echo "$state" | grep -q 'mHaveState=true' && break; done
echo "$state" | grep -q 'mHaveState=true'
before="$(eisenctl adb shell pidof io.github.alexanderop.eisen | tr -d '\r')" && test -n "$before"
eisenctl adb shell "run-as io.github.alexanderop.eisen kill -9 $before"
eisenctl adb shell am start -W -n io.github.alexanderop.eisen/.MainActivity && eisenctl wait "Photo taken on .*"
eisenctl pick-photo && eisenctl wait "Calories read from the photo" 20
after="$(eisenctl adb shell pidof io.github.alexanderop.eisen | tr -d '\r')" && test -n "$after" && test "$after" != "$before"
eisenctl has "New food" "Read from the photo of the label." "Read another photo" "Calories read from the photo" "Protein read from the photo" "calories per 100 g 200 kcal" "protein per 100 g 1.6 g" && eisenctl shot 68-label-read
grep -q "EisenFood: label photo read" "$(eisenctl log)"
eisenctl type "Vanille Eis" && eisenctl back && eisenctl wait "Picture: Ice cream" && for i in 1 2 3; do eisenctl visible "Save food" 2> /dev/null && break; eisenctl scroll down; done
eisenctl has "Carbs read from the photo" "Fat read from the photo" "carbs per 100 g 25.5 g" "fat per 100 g 10.1 g" "serving 50 g" && eisenctl small && eisenctl shot 69-label-read-below
jq -e '(.foods | length == 1) and (.foodLog == [])' "$(eisenctl state 70-state-unsaved)"
eisenctl tap "Save food" && eisenctl wait "Add 100 kcal to the plate" && eisenctl has "200 kcal · 1.6 g protein" "1 serving 50 g" && eisenctl tap "Add 100 kcal to the plate"
eisenctl wait "Log 1 food · 100 kcal" && eisenctl tap "Log 1 food · 100 kcal" && eisenctl wait "Logged 1 food" && eisenctl has "Vanille Eis, 50 g, 100 kcal" && eisenctl shot 71-label-logged
jq -e '(.foods | map(select(.source == "own" and .name == "Vanille Eis" and .kcal == 200 and .protein == 1.6 and .carbs == 25.5 and .fat == 10.1 and .serving == 50 and .unit == "g")) | length == 1) and (.foodLog | map([.name, .amount, .kcal]) == [["Vanille Eis", 50, 100]])' "$(eisenctl state 72-state)"
eisenctl adb shell "rm -f /sdcard/Pictures/eisen-label-*.jpg" && eisenctl adb push .claude/skills/verify-eisen/fixtures/labels/spaghetti.jpg /sdcard/Pictures/eisen-label-spaghetti.jpg > /dev/null && eisenctl adb shell content call --uri content://media --method scan_volume --arg external_primary > /dev/null
eisenctl tap "Add food" && eisenctl wait "Search foods" && for i in 1 2 3 4 5; do eisenctl visible "New food" 2> /dev/null && break; eisenctl scroll down; done
eisenctl tap "New food" && eisenctl wait "Read from a photo" && eisenctl tap "Read from a photo" && eisenctl wait "Choose a photo" && eisenctl tap "Choose a photo" && eisenctl wait "Photo taken on .*" && eisenctl pick-photo
eisenctl wait "Calories read from the photo, check it" 20 && eisenctl has "Protein read from the photo, check it" "calories per 100 g 368 kcal" "protein per 100 g 12 g" && eisenctl shot 73-label-check
eisenctl back && eisenctl tap "Close" && eisenctl wait "Search foods"
eisenctl adb shell "rm -f /sdcard/Pictures/eisen-label-*.jpg" && eisenctl adb push .claude/skills/verify-eisen/fixtures/labels/nutella-front.jpg /sdcard/Pictures/eisen-label-nutella-front.jpg > /dev/null && eisenctl adb shell content call --uri content://media --method scan_volume --arg external_primary > /dev/null
for i in 1 2 3 4 5; do eisenctl visible "Nutrition label" 2> /dev/null && break; eisenctl scroll down; done
eisenctl tap "Nutrition label" && eisenctl wait "Choose a photo" && eisenctl tap "Choose a photo" && eisenctl wait "Photo taken on .*" && eisenctl pick-photo
eisenctl wait "No nutrition table found on this photo.*" 20 && eisenctl visible "Try again" "Type it in" && eisenctl small && eisenctl shot 74-label-nothing
eisenctl tap "Type it in" && eisenctl wait "Read from a photo" && eisenctl has "calories per 100 g 0 kcal" && eisenctl tap "Close" && eisenctl wait "Search foods"
jq -e '(.foods | length == 2) and (.foodLog | length == 1)' "$(eisenctl state 75-state-after)"
eisenctl tap "Back" && eisenctl wait "Manage" && eisenctl tap "Manage" && eisenctl tap "Food data" && eisenctl wait "A photo of a label is read on this phone and then thrown away: it is not kept, and not sent anywhere." && eisenctl tap "Close"
eisenctl adb shell "rm -f /sdcard/Pictures/eisen-label-*.jpg" && eisenctl adb shell content call --uri content://media --method scan_volume --arg external_primary > /dev/null
eisenctl doctor && eisenctl cleanup
```

**Copy the day as Markdown, and share it** (`food-copy`). `Copy day as Markdown` under `Manage` in the Food tab's bar puts the day
shown on the clipboard: a heading with the date, the totals against the goal, a table of what was eaten with a total
row, and that day's weight. An empty day says so and copies nothing. The clipboard is read back by pasting it into the
search field (which keeps its first characters); `Share` on the snackbar opens the system's share sheet with the same text.

```sh
eisenctl launch --state food && eisenctl tab Food && eisenctl wait "Manage" && eisenctl tap "Manage" && eisenctl visible "Copy day as Markdown" "Food data" && eisenctl back
eisenctl tap "Manage" && eisenctl tap "Copy day as Markdown" && eisenctl wait "Nothing is logged on this day\."
eisenctl tap "Add food" && eisenctl wait "Search foods" && eisenctl tap "Put Oats, rolled on the plate" && eisenctl tap "Put Banana on the plate" && eisenctl wait "Log 2 foods · 408 kcal" && eisenctl tap "Log 2 foods · 408 kcal" && eisenctl wait "1,992 kcal left"
eisenctl tap "Manage" && eisenctl tap "Copy day as Markdown" && eisenctl wait "Copied as Markdown" && eisenctl has "Share" && eisenctl shot 80-copied
eisenctl tap "Share" && eisenctl wait "## Food · [A-Z][a-z]{2}, [A-Z][a-z]{2} [0-9]+, 20[0-9]{2}&#10;&#10;\*\*408 kcal\*\* of 2,400 · Protein 12\.1 of 160 g · Carbs 81\.9 g · Fat 5\.1 g&#10;.*\| Oats, rolled \| 80 g \| 303 \| 10\.8 g \| 55 g \| 4\.7 g \|&#10;.*\| \*\*Total\*\* \|  \| \*\*408\*\* \| \*\*12\.1 g\*\* \| \*\*81\.9 g\*\* \| \*\*5\.1 g\*\* \|&#10;" && eisenctl shot 81-share && eisenctl back
eisenctl wait "Manage" && eisenctl tap "Add food" && eisenctl wait "Search foods" && eisenctl tap "Search foods" && eisenctl adb shell input keyevent 279 && eisenctl wait "## Food · .*\*\*408 kcal\*\* of 2,400 · Protein"
eisenctl cleanup
```

**A photo of a dish: hidden without the model, and with it the foods named go onto the plate** (`food-dish`,
`food-plate`, `food-credit`). The emulator has no Gemini Nano, so the first half is the real answer of the phone: the
button is not there, and the log says `dish model: MISSING`. For the second half `eisenctl dish` writes `files/dish-ai.txt`,
which a debug build answers with instead of asking a model (a release build never reads it; `cleanup` clears it with the
app's data): the screens, the reading of the answer and the matching are the app's own, the model's judgement is not
tested here. That needs a phone that has the model. Any photo serves: the answer is the file's.

```sh
eisenctl launch --fresh && eisenctl tab Food && eisenctl wait "Add food" && eisenctl tap "Add food" && eisenctl wait "Search foods"
for i in 1 2 3 4 5; do eisenctl visible "Quick kcal" 2> /dev/null && break; eisenctl scroll down; done
eisenctl has "Nutrition label" && eisenctl gone "Dish photo" && grep -q "EisenFood: dish model: MISSING" "$(eisenctl log)" && eisenctl shot 82-dish-no-model
eisenctl dish "rice, cooked; 180\nchicken breast, grilled; 150\n- **Broccoli, cooked**; 90 g\nchicken curry; 250"
eisenctl adb shell "rm -f /sdcard/Pictures/eisen-label-*.jpg" && eisenctl adb push .claude/skills/verify-eisen/fixtures/labels/nutella-front.jpg /sdcard/Pictures/eisen-label-dish.jpg > /dev/null && eisenctl adb shell content call --uri content://media --method scan_volume --arg external_primary > /dev/null
eisenctl tap "Back" && eisenctl wait "Add food" && eisenctl tap "Add food" && eisenctl wait "Search foods"
for i in 1 2 3 4 5; do eisenctl visible "Quick kcal" 2> /dev/null && break; eisenctl scroll down; done
eisenctl visible "Scan barcode" "Nutrition label" "Dish photo" "Quick kcal" && eisenctl small && eisenctl shot 83-dish-entry
eisenctl tap "Dish photo" && eisenctl wait "Choose a photo" && eisenctl visible "Photo of a dish" "Take a photo" "Choose a photo" "Close" && eisenctl small && eisenctl shot 84-dish-choice
eisenctl tap "Choose a photo" && eisenctl wait "Photo taken on .*" && eisenctl pick-photo && eisenctl wait "Put 3 foods on the plate · 493 kcal" 20
eisenctl visible "Rice, white, cooked, 180 g, 234 kcal" "Chicken breast, grilled, 150 g, 227 kcal" "Broccoli, cooked, 90 g, 32 kcal" "NOT ON THIS PHONE" "chicken curry" "Search chicken curry" "Another photo" && eisenctl small && eisenctl shot 85-dish-found
grep -q "EisenFood: dish photo read" "$(eisenctl log)"
eisenctl tap "Put 3 foods on the plate · 493 kcal" && eisenctl wait "Log 3 foods · 493 kcal" && eisenctl has "Plate, 3 foods · 493 kcal" && eisenctl shot 86-dish-plate
for i in 1 2 3 4 5 6 7 8; do eisenctl visible "Dish photo" 2> /dev/null && break; eisenctl scroll down; done
eisenctl tap "Dish photo" && eisenctl wait "Choose a photo" && eisenctl tap "Choose a photo" && eisenctl wait "Photo taken on .*" && eisenctl pick-photo && eisenctl wait "Search chicken curry" 20
eisenctl tap "Another photo" && eisenctl wait "Choose a photo" && eisenctl tap "Close" && eisenctl wait "Log 3 foods · 493 kcal"
eisenctl tap "Log 3 foods · 493 kcal" && eisenctl wait "Logged 3 foods" && eisenctl has "493 kcal eaten" && eisenctl shot 87-dish-logged
eisenctl tap "Add food" && eisenctl wait "Search foods"
for i in 1 2 3 4 5; do eisenctl visible "Dish photo" 2> /dev/null && break; eisenctl scroll down; done
eisenctl tap "Dish photo" && eisenctl wait "Choose a photo" && eisenctl tap "Choose a photo" && eisenctl wait "Photo taken on .*" && eisenctl pick-photo && eisenctl wait "Search chicken curry" 20
eisenctl tap "Search chicken curry" && eisenctl wait "Nothing on this phone matches “chicken curry”\." && eisenctl has "Log 3 foods · 493 kcal" && eisenctl shot 88-dish-search
eisenctl font 2.0 && eisenctl tap "Back" && eisenctl wait "Add food" && eisenctl tap "Add food" && eisenctl wait "Search foods"
for i in 1 2 3 4 5 6 7 8 9 10 11 12; do eisenctl visible "Dish photo" 2> /dev/null && break; eisenctl scroll down; done
eisenctl visible "Dish photo" && eisenctl small && eisenctl tap "Dish photo" && eisenctl wait "Choose a photo" && eisenctl visible "Take a photo" "Choose a photo" "Close" && eisenctl small
eisenctl tap "Choose a photo" && eisenctl wait "Photo taken on .*" && eisenctl pick-photo && eisenctl wait "Rice, white, cooked, 180 g, 234 kcal" 20 && eisenctl small && eisenctl shot 89-dish-found-2x
for i in 1 2 3 4 5 6; do eisenctl visible "Another photo" 2> /dev/null && break; eisenctl scroll down; done
eisenctl visible "Search chicken curry" "Put 3 foods on the plate · 493 kcal" "Another photo" && eisenctl small && eisenctl tap "Close" && eisenctl font 1.0
eisenctl tap "Back" && eisenctl wait "Manage" && eisenctl tap "Manage" && eisenctl tap "Food data" && eisenctl wait "A photo of a dish is shown to Gemini Nano.*" && eisenctl tap "Close"
eisenctl adb shell "rm -f /sdcard/Pictures/eisen-label-*.jpg" && eisenctl adb shell content call --uri content://media --method scan_volume --arg external_primary > /dev/null
eisenctl cleanup
```

**Review a product twice** (`food-run`, `food-add`, `food-plate`). Open the same portion sheet as a scan through
local search. Confirm half a pack, then close the second review. Only the first portion should be logged.

```sh
eisenctl launch --state food
eisenctl tab Food && eisenctl wait "Add food" && eisenctl tap "Add food" && eisenctl wait "Search foods"
eisenctl tap "Search foods" && eisenctl type skyr && eisenctl wait "Skyr Natur"
# When no soft keyboard is visible, Back closes Add food.
if eisenctl adb shell dumpsys input_method | grep -q 'mIsInputViewShown=true'; then eisenctl back; fi
eisenctl tap "Skyr Natur" && eisenctl wait "Add 270 kcal to the plate" && eisenctl visible "Skyr Natur" "Milbona" "60 kcal · 11 g protein" "½ = 225 g" "Close"
eisenctl tap "½ = 225 g" && eisenctl wait "Add 135 kcal to the plate" && eisenctl small && eisenctl shot 90-review
eisenctl tap "Add 135 kcal to the plate" && eisenctl wait "Plate, 1 food · 135 kcal" && eisenctl visible "Scan barcode" "Log 1 food · 135 kcal"
eisenctl tap "Skyr Natur" && eisenctl wait "Already on your plate\. Add another portion\?" && eisenctl small && eisenctl shot 91-repeat
eisenctl tap "Close" && eisenctl wait "Plate, 1 food · 135 kcal" && eisenctl tap "Log 1 food · 135 kcal" && eisenctl wait "Skyr Natur, 225 g, 135 kcal"
jq -e '(.foodLog | map([.name, .amount, .kcal]) == [["Skyr Natur", 225, 135]])' "$(eisenctl state 92-logged)"
eisenctl doctor && eisenctl cleanup
```

## Gotchas

- `--state` moves the food log of a fixture by whole weeks so its newest day is one of the seven days before the phone's
  today: today starts empty, the weekdays and the times of day stay. The `food` fixture holds no entries, so every recipe
  but the one on `food-history` logs on the day it runs, and "yesterday" is filled from the screen.
- `food-history` has a food every three hours; `t / 180` (minutes since midnight) picks the one nearest now, which is
  always within the two hours of "usual at this time". The emulator's clock is not set: the recipe reads it.
- Yesterday on the week strip is described by its weekday and date (`Wed 25`, with `, 500 kcal` once something is
  logged). On a Monday it is in the week before: the recipes tap `Previous week` first when it is not on screen.
- `eisenctl` reads no stdin, so the saved answers go to the app with `adb push` and a `cp` under `run-as`.
  `launch --state` clears the app's data, `files/off` with it.
- The Undo snackbars of the food log last 8 seconds and a dump takes about two: the recipes `wait` for the
  snackbar, check the screen in the dump of the shot (its `.txt`) and tap `Undo` right after.
- An entry is one node for TalkBack, described "name, amount, kcal" (`Skyr Natur, 450 g, 270 kcal`): that is the
  handle to tap or swipe. Entries logged together form a group (`16:50, 2 foods, 375 kcal`) whose
  entries show once it is tapped; an entry alone is its own row. The chip `½` is described `½ = 225 g`.
- The typed barcode sheet of a run says what landed and how many foods are on the plate ("Skyr Natur is on the plate,
  2 foods now. ..."): each note is a new one, which empties the field for the next barcode.
- A new meal is named by the hour it is made at (Breakfast before 11, Lunch before 15, a Snack before 18, then
  Dinner): the meal recipe matches any of them. The bars of the week in Progress are named by weekday; a tap takes the
  first match, and the first bar with 573 kcal is yesterday's.
- Search-a-licious leaves `nutriments` out of many hits (all of the German "skyr" ones in November 2026): such a hit
  says "tap to look up its calories" and a tap is a product lookup by its barcode, the one request it costs.
- `food-weight`'s check-in reads up to the Sunday before today and the driver moves the fixture so that is its last day: its
  numbers are fixed. What the lifter burns on the card of the goal sheet and in Progress reads up to yesterday, so it moves
  with the weekday a journey runs on; the recipes match it by its shape. The trend is the same any day (a day without a
  weight carries it), its change a week is not.
- The weight sheet starts at the day's weight, else the last one before it, else 80 kg; its number is typed by tapping it
  (`weight 80 kg`), like the add sheet's grams. "Protein from your weight" is 2 g per kg of the trend (83.3 kg: 167 g).
- The goal sheet has the weight goal under the macros: "Save goal" is below the fold, the recipes scroll to it.
- Open the check-in from Manage → Weekly check-in after saving a weight goal.
- The pictures have no handle in a row (TalkBack reads the name once): the recipe checks them on the sheets
  (`Picture: Milk`) and in the saved JSON (`"icon": "milk"`), and the shots show them. A food without a picture of its own
  (the Skyr of the `food` fixture, saved by build 25) has no `icon` in the file at all.
- The grid of pictures is a second sheet over the add sheet: `back` puts away the grid only; the sheet stays.
- The real scanner is not driven here: on the emulator Google Play services first has to download its module
  ("Waiting for the Barcode UI module to be downloaded"), and then it needs a camera. `Scan` then opens
  `Type a barcode` with "Google Play services is downloading the scanner, once." (the app asks for the module; a second
  Scan a minute later opens the camera). `eisenctl release-smoke` taps it and puts away whichever shows.
- The photo of a label goes in through the system's photo picker: the recipe pushes the picture to `/sdcard/Pictures/`, has
  the media store scan it (`content call --uri content://media --method scan_volume`), and taps the first `Photo taken on
  ...`, the newest. It deletes its pictures again (also before pushing, so only one of them is ever there). `launch` and
  `cleanup` do not touch the pictures. The camera app is not driven: on the emulator it photographs a virtual room, which
  reads as "No nutrition table found" (tried by hand).
- The form a photo fills opens with the keyboard on the name, which covers the lower fields: the recipe checks the upper ones,
  types the name, puts the keyboard away and scrolls. A value keeps its mark only while it is the value read.
- Reading the ice cream takes about a quarter of a second on the emulator; the recipe gives it 20 seconds.

