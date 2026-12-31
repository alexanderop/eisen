# Stay in the zone: ideas for the timer's heart rate goal

Status: proposal, nothing built. Try it in [zone-motivation-ux.html](zone-motivation-ux.html). The pulse is simulated.
Baseline: `origin/main` at 4555392, read from the source (`TimerHeart.kt`, `HeartGoal.kt`, `HeartGoalResult.kt`). The Android app was not run.

## What holds it back now

1. The goal is a pulse, not an amount of time. Nothing gets finished.
2. Time at the goal is 14 sp text under "At goal". The phone lies on the floor.
3. In a Tabata the voice says "At goal" once in the whole timer (`block = 0`). Falling out of the range is silent.
4. The result is one line with no comparison to the last time.

## Proposal, in build order

1. **Time to fill.** The goal gets a time. The card shows pulse and time in the zone at the same size, with a block per 15 seconds. Blocks cool when you fall out and never empty.
2. **Voice that follows.** Each full minute, falling out (at most every 30 s), target done. Never over the coach, as today.
3. **Heat.** The screen glows from below while in the zone. Text and check mark say the same without colour. No pulsing with reduced motion.
4. **Result.** Time in the zone first, compared with the last timer with the same work, rest, rounds and range. Offers the next target.

Left out: a warm-up that waits for 130 bpm (owner said no), points, streaks, leaderboards, and any reward above the upper limit.

## Today

Time in the zone could add up over the week. All three sizes and the empty state are in the prototype. DESIGN.md says "Today has no card for it", so this needs the owner's decision.

## Evidence

- Orangetheory: a point per minute in the top zones, 12 or more per class, shown live.
- Myzone Zone Match: hold your tile's colour on the target colour, ends with a personal best percentage.
- Peloton Strive Score: compared live with your typical score.
- Ketcheson et al. 2015, n = 20: rewards for reaching the target pulse raised time above it and enjoyment. https://equis.cs.queensu.ca/~equis/pubs/2015/ketcheson-chiplay-15.pdf
- VR cycling 2025, n = 18, preprint: better at holding the zone, motivation ratings unchanged. https://arxiv.org/abs/2508.13095
- Pulse lags in intervals of a minute or less, so early rounds cannot count. https://pmc.ncbi.nlm.nih.gov/articles/PMC12294763

The studies are small and none measured long-term adherence.

## Checked

Prototype only: every jump, the three session types, setup through to the result, first time, goal sheet, 340 px width, no console errors. No human testing.
