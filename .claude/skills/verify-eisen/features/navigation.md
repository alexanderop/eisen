# Navigation and large text

Use the food fixture with two routines and an empty training log. The gear leads to Settings, the date opens the week planner, the seven-day strip opens History and tapping a routine's Start workout runs that routine. Check that the bar stays visible during scrolling and that a focused editor takes the whole screen.

```sh
eisenctl launch --state food
eisenctl font 1.0 && eisenctl visible "Start workout" "View exercises" "Train" && eisenctl small && eisenctl shot today
eisenctl tap "Week planner" && eisenctl wait "Plan today" && eisenctl shot today-planner && eisenctl back
eisenctl tab Train && eisenctl wait Routines && eisenctl shot train
eisenctl tap "Quick actions" && eisenctl has "Start Workout A" "Choose timer" "Log weight" "Log food" && eisenctl shot quick-actions
eisenctl tap "Choose timer" && eisenctl wait Tabata && eisenctl back && eisenctl wait Routines
eisenctl tap Exercises && eisenctl wait "Search exercises" && eisenctl shot exercises
eisenctl tap "Hack Squat" && eisenctl wait Close && eisenctl shot detail && eisenctl tap Close
eisenctl tab Food && eisenctl wait "Manage" && eisenctl shot food && eisenctl tap "Manage" && eisenctl has "Saved meals" "Schedules" && eisenctl tap "Close"
eisenctl tab Progress && eisenctl wait History && eisenctl shot progress
eisenctl tap Medals && eisenctl tab Today
for i in 1 2 3 4; do eisenctl visible ".* workouts this week.*" 2> /dev/null && break; eisenctl scroll down; done
eisenctl tap ".* workouts this week\. Opens Progress\." && eisenctl wait "Nothing logged yet"
eisenctl tap "View routines" && eisenctl wait "New routine" && eisenctl tap "New routine" && eisenctl wait "Create routine" && eisenctl gone Progress && eisenctl shot editor && eisenctl back
eisenctl tap "Start workout" 2 && eisenctl wait Finish && eisenctl has "Workout B" && eisenctl shot workout-b && eisenctl back
eisenctl wait "Resume workout" && eisenctl tab Today && eisenctl wait "Resume workout"
eisenctl doctor && eisenctl cleanup
```

At large font scales check the timer duration, gram units, navigation labels and empty panel actions. Run the middle three lines at each scale.

```sh
eisenctl launch --state food
eisenctl font 1.3
eisenctl tab Train && eisenctl tap Timer && eisenctl tap Timers && eisenctl wait Tabata && eisenctl shot timer-13
eisenctl tab Food && eisenctl wait "Manage" && eisenctl shot food-13
eisenctl tab Progress && eisenctl wait History && eisenctl shot history-13
eisenctl font 2.0
eisenctl tab Train && eisenctl tap Timer && eisenctl tap Timers && eisenctl wait Tabata && eisenctl shot timer-20
eisenctl tab Food && eisenctl wait "Manage" && eisenctl shot food-20
eisenctl tab Progress && eisenctl wait History && eisenctl shot history-20
eisenctl doctor && eisenctl cleanup
```
