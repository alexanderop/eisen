---
name: verify-android
description: Choose and run fast Kotlin and Robolectric checks while editing Eisen Android. Use for reproducing a bug, verifying a feature change, choosing targeted tests or reading a failed Gradle run. For device journeys use verify-eisen.
---

# Verify an Android edit

Work from the repository root. Start with the smallest observable failure. For a bug,
add the regression test and see it fail before changing the implementation.

1. Find the relevant test under `apps/android/app/src/test/kotlin`. Run
   `bin/verify --class FoodGradesTest` or name a method with `ClassTest.method`.
   Repeat `--class` to include another class in the same Gradle invocation.
2. While editing, use `bin/compile` for compiler feedback, `bin/test food` for logic,
   or `bin/screen food` for real activity flows on Robolectric. For grades alone use
   `bin/test grades` and `bin/screen grades`. See `bin/verify --help` for all groups.
3. Run `bin/verify --changed --plan` to inspect the selection, then `bin/verify --changed`.
   It compares the working tree including new files with the merge base of HEAD and
   origin/main. It combines mapped features and edited test classes. Shared code,
   deleted tests and unknown inputs select all JVM and screen tests. If the base is
   missing, fetch origin/main or choose classes explicitly. These mappings are
   heuristics. Include affected callers when a behavior crosses features.
4. Read the exit status and the first actionable error. The latest Gradle run writes
   scope, seconds, counts and failures to `verify/focused.json`. A compile error may
   leave old XML behind. Do not retry a flaky test. Follow the three-round rule.
5. For visual changes, check the relevant scenario and recovery path. For device-only
   behavior follow `verify-eisen` and the current device instructions. To compare
   existing shots, use `bin/verify --compare BEFORE.png AFTER.png` with the same
   device, fixture, font scale and viewport. Every differing pixel counts, including
   clocks. Inspect both images and the highlighted diff on a mismatch. A pixel diff
   cannot show whether a button works.
6. Before handing off an app change run `bin/check`. For a partial commit use
   `bin/task check --staged`. Only these full checks can provide test evidence.
   Report what passed, what failed and any device coverage still missing.
