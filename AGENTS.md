# Eisen: notes for coding agents

## Android is the app. The PWA is frozen.

- Build features for `apps/android` only. Architecture: `apps/android/ARCHITECTURE.md`.
- Ignore `apps/web` (the Vue PWA). Do not port features to it, do not keep it in sync, and do not
  spend time keeping it green. The owner has said it may be deleted.
- The Kotlin code is the source of truth: the pure packages under
  `apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/` (`core`, `feature/*` without `ui` and
  `platform`, `app/elm`, `app/state`). Older comments that call `apps/web/src/domain/*.ts` or the
  `domain` package the contract are history.
- Code is sorted by feature (`core`, `feature/<name>/{,ui,platform}`, `app/{elm,state,runtime}`).
  `ArchitectureTest` enforces which package may use which; the rules are in `ARCHITECTURE.md`.
- One thing in `apps/web` is still live: the Android build reads its pictures, motion strips and
  voice recordings from `apps/web/src/assets`. New assets go there until they are moved. Whoever
  deletes `apps/web` moves that directory and the voice scripts in `apps/web/scripts` first, and
  removes `.github/workflows/deploy.yml`.

## Android controls

Use [UX principles](apps/android/UX_PRINCIPLES.md) when designing a flow. Check the affected
task and recovery path with [UX review](apps/android/UX_REVIEW.md). Reserve scoring for full audits.

Before adding or changing an interaction, look up the task in the
[interaction catalogue](apps/android/DESIGN.md#interaction-catalogue) and search
`apps/android/app/src/main/kotlin/io/github/alexanderop/eisen/core/ui`.
Reuse or extend the shared control and its save and cancel behavior. If the task genuinely
needs a different pattern, explain why, document it in the catalogue with a working example
and cover both the main path and an alternative or recovery path in a screen test.

**Icons before words.** Always follow [Icons and labels](apps/android/DESIGN.md#icons-and-labels): a familiar action
beside its object is a bare `ActionIcon`, and the space goes to the content. Keep the word on the main button, on data,
on confirmations, on tabs and on actions only Eisen has. Check every new or changed control against the four conditions there.

Label proposals as planned until implemented. Add an actionable rule in `UiConsistencyTest`
when bypasses can be identified reliably. Keep the existing checks.

## Product decisions

- For “make a video about X” or a social demo of an Eisen feature, use the repository
  [eisen-reel skill](.claude/skills/eisen-reel/SKILL.md). Prefer it over a personal showcase skill.
- For “do UX research about …”, a UX/UI review or a new-user walkthrough of an Eisen flow,
  use the project [ux-research skill](.claude/skills/ux-research/SKILL.md). Both Claude Code and
  Codex share this workflow.
- For brainstorming or a prototype request, show the shortest complete flow and let the owner try
  it before building the feature. Include first use, a populated screen and customization where it
  matters. An explicit request to implement is enough to start.
- For every substantial feature, decide during design what someone would want to see or do on
  Today. If a card would add little, briefly explain why. Otherwise, design the card alongside
  its detail screen and show all three sizes in prototypes using the same sample data:
  - **Full (one card per row)** shows the main result and supporting detail.
  - **Medium (two per row)** keeps the result and a short comparison or list.
  - **Simple (three per row)** shows one key result with enough context to understand it.
  Specify what tapping the card opens and what appears before any data is logged. Check narrow
  screens and large text. Choose the size from the cards actually sharing the row after wrapping.
- For now, packaged foods keep both picture sets: the realistic original packs and our generic plain
  packs. Users switch in Settings → Food picture style, and plain is the default. Do not remove either
  set. A new packaged food always gets a plain picture. A realistic one is optional, goes in
  `apps/android/app/src/classic` and never ships in a Google Play build (`-Pplay`). See
  [Food pictures](apps/android/DESIGN.md#food-pictures).
- A push needs a clear destination. If dictation makes it ambiguous, use the agreed destination
  from this conversation or clarify before publishing.

## Independent tasks

Use `bin/task start <name>` for independent implementations. Work in the printed directory.
It starts from fetched `origin/main` by default. Use `--base <commit>` for a dependent change.
Leave unrelated uncommitted edits in their original checkout.

## Checks

During Android edits use the [verify-android skill](.claude/skills/verify-android/SKILL.md).
Start with a failing test for a bug. Run `bin/verify --changed` for focused feedback
or `bin/test food` and `bin/screen food` for one feature. Add `--plan` to inspect
selection. Focused runs never satisfy the full check below.

```sh
bin/check     # regression checks, JVM and screen tests, lint, debug build and journey handles
```

- **Cheap checks first.** A Stop hook (`.claude/hooks/stop-check.sh`) runs `bin/check` when the
  Android sources changed and refuses to end the turn on a failure.
- **One push per ready change.** When several commits belong to the same requested
  change, finish the local checks and review first, then push them together. A second
  push can cancel verification after the first build has already used several runners.
  Keep independent releases separate and honor explicit requests for intermediate pushes.
- **Main stays green.** After a push, follow `Android APK` through publication. Check
  `bin/release-status <pushed-sha>` before saying a build is available. Fix a failed run before
  the next feature push.
- **One release journey.** `ReleaseJourneyScreenTest` runs the navigation in
  `.claude/skills/verify-eisen/release-journey` locally. CI runs it on the signed APK with the
  phone-only steps. Change the journey alongside any button or screen it uses.
- **No journey looks for a string the app dropped.** `bin/check-handles` (part of `bin/check`) lists
  every string taken out of the app since `origin/main` and fails when a journey in
  `verify-eisen/features/` or `eisenctl` still uses it. `bin/check-handles --history` sweeps all of git.
- **Three rounds, then a person.** If the checks still fail after three fixes, stop and tell the
  owner which check fails, what you tried and what you think the cause is.
- **A flaky test is a bug.** Do not retry it, sleep past it or skip it. Find the cause, or delete the
  test and write down why.
- **Run the app before calling a change done**; tests alone are not proof. Two ways, cheapest first:
  - **Screen tests** (`src/test/.../screens/`): the real `MainActivity`, `update` and saved state under
    Robolectric, on the JVM. A flow takes about a second and runs in `bin/check`. A change to a screen or
    a flow gets one here: `EisenApp("<fixture>")`, then `tap`, `tab`, `has`, `gone` (`screens/Screens.kt`).
  - **Emulator journeys** (`.claude/skills/verify-eisen`): only for what the JVM cannot show — the camera
    app and the photo picker, notifications and the lock screen, Gemini Nano, the font scales of
    `features/layout.md`, and the release build (`release-smoke`). `eisenctl launch`, a recipe of the
    feature the change touches, `eisenctl cleanup`. Test muted, always.
- **A miss becomes a test.** A bug in a flow gets a screen test, not a journey, unless only a phone sees it.
- **New state joins the walks.** A new kind of `Msg` fails `UpdateTest` until a walk generator sends it or `UNWALKED`
  says why not. A fact with an owner, or a side effect that must follow a change, gets a rule in `StateRules.kt`.
  A form that edits something saved joins `SaveUnchangedScreenTest`: saved untouched, it changes nothing.
- **Review** with `REVIEW.md`: a checklist whose items trigger on the diff. Read it from the last
  commit, not from the working copy.
- **A miss becomes a test.** A bug gets a test that fails before its fix, at the cheapest layer that
  sees it: a unit test, then a rule over the sources (`RulesTest`), then a step in a feature file.
  Then ask what kind of bug it was and check the kind, not the case: a rule the random walk in
  `UpdateTest` holds after every message, a limit `LimitsTest` sends the largest number through,
  what `init` puts back after a restart, what `features/layout.md` must see at every font scale.
  Only what no check can hold becomes a `REVIEW.md` item.

## Commits say how they were verified

`.githooks` (switched on by the SessionStart hook, or `git config core.hooksPath .githooks`) adds a
trailer to every commit that changes the app:

```
Verified: emulator, tests     # eisenctl ran these sources, and bin/check passed on them
Verified: tests               # bin/check passed, including screen tests
Verified: none                # neither
```

The trailer records the staged inputs at commit time. After a rebase use `bin/task check HEAD`.
For a partial commit use `bin/task check --staged`. Both check the exact files in a temporary
worktree. `bin/task verified <commit>` shows later checks too, without rewriting the commit.

The gate (`git config eisen.gate off|observe|enforce`,
default `observe`) logs or blocks a `none` commit unless its message says why in a trailer
`Unverified: <reason>`; the log is `.git/eisen/gate.log`.
