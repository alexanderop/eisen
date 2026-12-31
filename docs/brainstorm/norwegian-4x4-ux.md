# A timer of its own for the Norwegian 4×4

Status: built. DESIGN.md says how it works now. The prototype is [norwegian-4x4-ux.html](norwegian-4x4-ux.html), with a simulated pulse.
Before, a 4×4 was a Tabata set to 4:00 / 3:00 / 4 (`origin/main` at 4555392).

## From study to screen

| Finding | Source | Screen |
| --- | --- | --- |
| 4 × 4 min at 90–95% of maximum, 3 min at 70%. VO2max up 7.2% in 8 weeks, three times a week | [Helgerud 2007](https://pubmed.ncbi.nlm.nih.gov/17414804/), 40 men in 4 groups, abstract only | The session's shape |
| Later work by the same field uses 85–95% | [Acala 2020](https://pmc.ncbi.nlm.nih.gov/articles/PMC7399937/), n = 39 | Hard range 85–95% of the lifter's maximum |
| Power fell 75, 63, 59, 54% of peak while the pulse stayed in range | Acala 2020 | One steer line: push, hold, ease back. The voice asks for less speed each round |
| 85% reached after about 1.3 min in round 1. 12.9 of 16 min in range | Acala 2020 | The lane rises first. Target 3 min per round |
| Pulse fell by 2: add effort. Near 95%: take some away | Acala 2020, method | The steering rules |
| Reach 90% during round 1, within 1–2 min in the others. No need for 100% at the end. You should be able to do one more | [NTNU](https://www.ntnu.edu/cerg/advice) | The question after the last round. Nothing rewards going over |
| 10 min warm-up, 5 min cool-down, 40 min in all | [Tjønna 2013](https://doi.org/10.1371/journal.pone.0065382) | Both are part of the timer. Warm-up 10, 5 or off |
| 1 × 4: +10%. 4 × 4: +13%. p = 0.08, 26 inactive overweight men randomized, groups of 11 and 13 reported | Tjønna 2013 | Short day: 1 round, 19 min |
| Largest effects at 2–3 a week, no clear gain from the third | [2025 study](https://pmc.ncbi.nlm.nih.gov/articles/PMC12451023/), n = 26, exploratory | Today: 1 of 2 this week |

## Build order

1. The timer: ranges from the maximum, warm-up, rounds, easy parts, cool-down.
2. The lane and the steer line, with the voice.
3. The result per round and the question about one more round.
4. Short day and the Today card.

## Left out

- Shrinking intervals (HIDIT): more time near VO2max in 12 cyclists, but it is a different session.
- A last round at 100%: NTNU calls the benefit negligible.

## Open

- An estimated maximum can be 10 or more beats off, and every range follows from it.
- The steering thresholds come from cycling with measured power. Try them on real recordings before building the voice.
- People with a heart condition should ask a doctor first. The setup says so.

## Checked in the prototype

Setup, first time, every phase, three pacing examples, short day from Start to Result, 340 px width, no console errors. No human testing.
