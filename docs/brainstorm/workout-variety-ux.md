# More interesting workout ideas

Built in the Android app. The rules live in [DESIGN.md](../../apps/android/DESIGN.md#find-a-workout). [Try the prototype](workout-variety-ux.html). It runs a copy of the generator before this change next to the proposed one, on the app's 155 movements.

## Why ideas feel the same today

`feature/timer/wod/Ideas.kt` draws two movements for EMOM and Tabata, three for AMRAP and For Time. It never draws more.
Every movement must have a different `Pattern`, so an abs-only workout is ruled out by design.
`build` always passes an empty `scheme`, so 21-15-9 never appears although `Wod` and the timer support it.
The only muscle choice is "Upper body".

5,000 draws with a kettlebell, 12 minutes (JavaScript copies of both generators):

| | Today | Proposal |
|---|---|---|
| 2 exercises | 51% | 9% |
| 3 exercises | 49% | 29% |
| 4 or more | 0% | 63% |
| Formats | 4 | 6 |

## What others do

- [CrossFit's 2003 template](https://library.crossfit.com/free/pdf/06_03_CF_Template.pdf) is "randomized within some parameters". It rotates one, two and three elements across cardio, bodyweight and weights. Two elements: 3 to 5 rounds for time. Three: 20 minutes for rounds. It is a coach's template, and the article says it did not generate the daily workouts.
- [CrossFit programming basics](https://crossfit.com/pro-coach/programming-basics-part-1): choose format, then priority, then movements that complement each other. Vary load, reps, time and movements. Most workouts take 8 to 15 minutes.
- [CrossFit formats](https://www.crossfit.com/essentials/crossfit-intentional-programming): couplets, chippers, intervals, five rounds for time.
- [SmartWOD](https://apps.apple.com/us/app/id1317933303): 5,000+ workouts in a database, filters for muscle group, movement and equipment.
- [The WOD Generator](https://apps.apple.com/us/app/id964854703): 15,000+ workouts, chipper and ladder categories, paid workouts around the patterns trained least this week. A reviewer asks to swap by pattern. Neither app publishes how it picks.
- [WorkoutGenerator](https://github.com/jflinter/WorkoutGenerator) (open source): random format, at least three movements, then reps solved to hit a difficulty target. No muscle data.
- [Abs workouts on BOXROX](https://www.boxrox.com/weakness-destroying-abs-workouts-for-crossfit-lovers-89765/): the interest comes from rep schemes such as 50-40-30-20-10, often with cardio between.
- [Baz-Valle 2019](https://pmc.ncbi.nlm.nih.gov/articles/PMC6934277): 21 trained men, 8 weeks. Exercises varied by an app raised motivation with similar strength and muscle gains. Small study, trained men only.

## Proposed generator

1. Pick a format that has not come up lately: Countdown, Chipper, Rounds, AMRAP, EMOM stations, Tabata mix.
2. Cast 2 to 9 movements. Neighbours use different muscles. With one muscle chosen they differ in angle: curl up, legs up, hold, twist.
3. Solve reps for the minutes and effort. Cap reps per movement.
4. Show a title, what makes it hard, the time and the muscles worked.

## App changes (as planned)

- `IdeaFilters`: a set of muscle groups and "cardio in between". Muscles replace the Focus row. "Kettlebell + bodyweight" and "Bodyweight only" are gone: owned equipment is favoured, and No equipment does the second.
- `core/Muscles.kt` already maps 134 of the 155 movements. The other 21 are mostly cardio. Core exercises need an angle tag.
- Swap one exercise replaces Keep. With six exercises, keeping one and reshuffling five is rarely what someone wants.
- Only EMOM stations need a new timer rule: an EMOM runs all its items each minute today. The other five formats fit the current `Wod`.

## Known limits

- Abs, chest or arms with "No floor exercises" often has no match. The screen names the setting to change.
- Arms without equipment is three kinds of push-up. That is a gap in the catalogue, not in the algorithm.
- Durations and rep caps are estimates. Time real runs before release.
- No Today card: an idea matters for Today only once it is chosen, and the chosen workout already has its place.

## Checked

Chromium at 390 and 728 px and in large text: filters, new idea, back, swap, no match. 10,565 generated workouts across equipment, muscles, times and limits stayed within the chosen muscles and 1.3 times the chosen minutes. These checks are of the prototype. The app has its own tests in `WorkoutIdeasTest`.
