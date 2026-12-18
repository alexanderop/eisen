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
