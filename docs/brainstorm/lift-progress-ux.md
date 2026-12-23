# Which active lifts are moving?

[Try the prototype](lift-progress-ux.html) · Android 036e5e1 · fictional December log

Find the lift with the clearest uninterrupted gain. Explain what happened on bench and decide what to try next. Predict what saving will change, then undo it. Repeat with a muscle growth goal.

## What to change first

1. **Show the path between the endpoints.** [StrengthScreen](../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/feature/progress/ui/StrengthScreen.kt#L140) already opens a lift from a row. Its first and latest weights hide two trips back to 80 kg. [ProgressData](../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/feature/progress/ui/ProgressData.kt#L53) includes past routines. Add an active view inside Progress → Strength. Keep all history, pins, goals and long ranges available. Test with an archived winner and two struggling current lifts. Both struggling lifts should appear.
2. **Count confirmed resets accurately.** [Progression](../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/feature/workout/Progression.kt#L68) offers a reduction after misses. [LiftPlanning](../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/app/elm/LiftPlanning.kt#L75) edits the next plan. [Chart data](../../apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/feature/progress/ui/ProgressData.kt#L131) only establishes a lower load. Store the accepted reason and workout reference going forward. Verify a declined offer, manual edit, planned light day, unknown historical drop and confirmed reset after restart. Only the last counts. Avoid guessing from old data.
3. **Explain before advising.** Put the existing per-set ratings beside reps. Support chart taps, previous and next buttons and spoken dates, targets and misses. A blank rating stays blank. Check that the selected date, table and marker agree for every metric. Preserve the existing [history and goal journeys](../../apps/android/app/src/test/kotlin/io/github/alexanderop/eisen/screens/HistoryScreenTest.kt#L131).

## Proposed rules to test

Active means in a current routine with a log in the last 28 days. Compare four or eight weeks. Match exercise, equipment, work sets and targets, normalize units and separate changed prescriptions. Require four comparable sessions to classify. Keep sparse, mixed, timed, bodyweight and historical data reachable without forcing a load ranking.

- Up every session requires all targets met and every working weight higher, with no dips or resets. Rank by percentage change and show count and actual weights. This favors lighter starting loads and more opportunities to train. It measures the log, not physiological strength or speed.
- Worth a look requires three or more misses at the same target without improvement over the best comparable rep total and no later breakthrough. Prioritize confirmed resets then misses. Exclude planned recovery, incomplete logs and unknown causes from failure counts. A planned light day breaks the literal uninterrupted streak but should never trigger a warning. A recovery to a new best clears the prompt. Give mixed or stable histories a neutral section.
- Building reps compares the same load and set count. A change in reported effort alone deserves context. Avoid interpreting a missing RIR as zero.
- These are product hypotheses. The mock uses curated examples and preassigned groups. Session points are evenly spaced and each sparkline has its own scale. Save keeps an idea per lift until reset or reload. No plan is edited.

## Evidence and limits

[Fitbod](https://fitbod.me/blog/how-fitbod-helps-break-plateaus-even-if-youre-an-experienced-lifter/) pairs trends with suggestions. [Alpha Progression](https://alphaprogression.com/en/glossary/reps-in-reserve) allows optional per-set effort. These are design precedents. Neither establishes the right trigger for Eisen.

[ACSM](https://pubmed.ncbi.nlm.nih.gov/41843416/) and an [exercise order meta-analysis](https://pubmed.ncbi.nlm.nih.gov/32077380/) support prioritizing a strength goal early in the workout. Offer this only when the log shows the lift comes later. Three sessions is a convenient follow-up, not a validated deadline. If already first, review comparable technique, rest and load increments before proposing a different exercise. When muscle growth is the priority, a consistent alternative is reasonable if preferred. [Variation review](https://pubmed.ncbi.nlm.nih.gov/35438660/) cautions against frequent rotation.

[Reduced training](https://pubmed.ncbi.nlm.nih.gov/41730991/) and [cessation](https://pubmed.ncbi.nlm.nih.gov/38274324/) trials used different interventions and populations. Neither tested the bench reset rule. [Rep progression trial](https://pmc.ncbi.nlm.nih.gov/articles/PMC9528903/) studied lower body training. [RIR review](https://pubmed.ncbi.nlm.nih.gov/35247203/) describes self-report limitations.

## Verification

Source walkthrough and screen test inspection only for Android. Chromium smoke checks at 320, 390 and 728 px covered first visit, both ranges, all lifts, session navigation, all chart metrics, changing goals, saving, reopening, undo and reset. Checked horizontal overflow, console and screenshots. No live data, device run, TalkBack or human study. Next observe whether someone distinguishes a reset from a planned recovery day, finds a rep gain without prompting and correctly anticipates the effect of Save idea.
