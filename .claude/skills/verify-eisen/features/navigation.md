# Navigation and large text

Use the food fixture with two routines and an empty training log. The gear leads to Settings, the date opens the week planner, the seven-day strip opens History and choosing a routine on Train puts it in the card at the top, where Start workout runs it. Check that the bar stays visible during scrolling and that a focused editor takes the whole screen.

```sh
eisenctl launch --state food
eisenctl font 1.0 && eisenctl visible "Start workout" "View exercises" "Train" && eisenctl small && eisenctl shot today
eisenctl tap "Week planner" && eisenctl wait "Plan today" && eisenctl shot today-planner && eisenctl back
eisenctl tab Train && eisenctl wait "Strength training" && eisenctl shot train
eisenctl tap "Quick actions" && eisenctl has "Log food" "Log weight" "Log steps" "Start Workout A" "Log activity" && eisenctl shot quick-actions && eisenctl back
eisenctl tap "Timer" && eisenctl wait Tabata && eisenctl back && eisenctl wait "Strength training"
eisenctl scroll down && eisenctl tap Exercises && eisenctl wait "Search exercises" && eisenctl shot exercises
eisenctl tap "Hack Squat" && eisenctl wait Close && eisenctl shot detail && eisenctl tap Close && eisenctl back && eisenctl wait "Strength training"
eisenctl tab Food && eisenctl wait "Manage" && eisenctl shot food && eisenctl tap "Manage" && eisenctl has "Saved meals" "Schedules" && eisenctl tap "Close"
eisenctl tab Progress && eisenctl wait History && eisenctl shot progress
eisenctl tap Medals && eisenctl tab Today
for i in 1 2 3 4; do eisenctl visible ".* workouts this week.*" 2> /dev/null && break; eisenctl scroll down; done
eisenctl tap ".* workouts this week\. Opens Progress\." && eisenctl wait "Nothing logged yet"
eisenctl tap "View routines" && eisenctl wait "New routine" && eisenctl tap "New routine" && eisenctl wait "Create routine" && eisenctl gone Progress && eisenctl shot editor && eisenctl back
for i in 1 2 3 4; do eisenctl visible "Workout B" 2> /dev/null && break; eisenctl scroll down; done
eisenctl tap "Workout B" && eisenctl wait "INSTEAD OF WORKOUT A" && for i in 1 2 3 4; do eisenctl visible "Start workout" 2> /dev/null && break; eisenctl scroll down; done
eisenctl tap "Start workout" && eisenctl wait Finish && eisenctl has "Workout B" && eisenctl shot workout-b && eisenctl back
eisenctl wait "Resume workout" && eisenctl tab Today && eisenctl wait "Resume workout"
eisenctl doctor && eisenctl cleanup
```

At large font scales check the timer duration, gram units, navigation labels and empty panel actions. Run the middle three lines at each scale.

```sh
eisenctl launch --state food
eisenctl font 1.3
eisenctl tab Train && for i in 1 2 3 4; do eisenctl has Timer 2>/dev/null && break; eisenctl scroll down; done
eisenctl tap Timer && eisenctl wait Tabata && eisenctl shot timer-13
eisenctl tab Food && eisenctl wait "Manage" && eisenctl shot food-13
eisenctl tab Progress && eisenctl wait History && eisenctl shot history-13
eisenctl font 2.0
eisenctl tab Train && for i in 1 2 3 4; do eisenctl has Timer 2>/dev/null && break; eisenctl scroll down; done
eisenctl tap Timer && eisenctl wait Tabata && eisenctl shot timer-20
eisenctl tab Food && eisenctl wait "Manage" && eisenctl shot food-20
eisenctl tab Progress && eisenctl wait History && eisenctl shot history-20
eisenctl doctor && eisenctl cleanup
```
