---
name: ux-research
description: "Do UX research about an Eisen Android flow. Use for UX/UI reviews, newcomer walkthroughs and usability problems. Research other apps, prioritize fixes and prototype. Skip routine code changes."
---

# UX research for Eisen

Start from the problem in the user's own words. Turn it into a task a person can attempt without knowing the controls. For example, “Put protein next to steps and keep the rest of Today intact.” Identify the starting state, what success looks like and what the person might lose. Infer the feature from the conversation when clear. If the task is still ambiguous, ask one focused question.

Respect explicit limits such as “research only”, “no web”, “no agents” or “brainstorm first”. For a normal research request, complete the review and prototype together. Leave production code unchanged.

## Investigate before choosing a solution

Read [UX principles](../../../apps/android/UX_PRINCIPLES.md) and use the
[task review](../../../apps/android/UX_REVIEW.md) to define success, unchanged data and
recovery before the walkthrough. Give participants only the goal.

Read the project's AGENTS.md and apps/android/DESIGN.md. Record the Android revision and relevant local changes. Trace the real route through Compose, state updates and screen tests. Check existing fixtures and prior concepts in docs/brainstorm, treating concepts as proposals. Inspect the running flow or rendered screens where feasible. Report exactly what you inspected.

Ask independent subagents to work in parallel. Give each the user's task and a narrow brief. Keep them read-only and reserve the prototype and final recommendation for yourself. Give reviewers the current checkout or evidence, without steering them toward a proposed solution.

- **New user.** Walk through the first visit and a populated example. For each consequential step, say what is visible, what you expect a tap to do, what happens and where someone might hesitate. Include how to find the feature again. Identify strengths worth keeping and cite actual controls and source locations.
- **Interaction and accessibility.** Try the same task without relying on hidden gestures. Check alternatives to drag, action labels, touch targets, large text, narrow screens, focus and feedback. Trace cancellation, mistakes, undo and persistence after reopening where relevant. Identify one concrete failure case to test.
- **Other apps and research.** Search the web for comparable tasks in relevant products and credible usability articles or platform guidance. Verify direct sources, including official help where available. Describe the sequence, tradeoffs and applicability to Eisen. Distinguish an app's design choice from evidence of usability. Keep private user data and code out of searches.

In T3 Code, follow the owner's current subagent preferences. Unless explicitly overridden, check orchestration capabilities and use `delegate_task` with `target.providerInstanceId` set to `claudeAgent` and `target.model` to `claude-opus-5-5`. If unavailable, tell the owner and wait for approval before switching. Outside T3 use the host's available subagents. If that host lacks delegation, perform the three reviews separately yourself and disclose that. If research tools are unavailable, identify the evidence gap and omit unverified claims.

## Decide what to improve

Lead with blockers and separate observed failures from hypotheses. For a full audit, use
the task review scorecard with evidence per criterion. Report missing coverage explicitly.
Keep focused reviews unscored. Never treat a prototype or agent walkthrough as human testing.

Reconcile conflicting findings against the actual Android behavior. Prioritize blocked tasks, unintended changes and hard-to-recover mistakes ahead of cosmetic polish. For each important finding connect **current behavior → consequence → proposed change → how to verify it**. Give a clear first recommendation and explain what should stay. Link relevant code or tests and place direct research links beside the claims they support. Label inferred friction as a hypothesis. An expert walkthrough does not establish how real users performed.

## Let the owner try it

Use the checkout containing the flow under review when the task depends on unpublished work. For a new independent prototype, run `bin/task start <topic>-ux` and use the printed directory. Keep an evidence-only review read-only.

Build a self-contained HTML prototype under `docs/brainstorm/<topic>-ux.html` in that checkout. Preserve unrelated work and existing prototypes. Reuse Eisen's Android visual language, labels and relevant artwork. Use fictional data and no live writes. Keep the scope to the shortest end-to-end task that tests the recommendation.

- Include a first visit, populated state and any relevant customization or recovery. Let the owner switch examples and reset. Show meaningful state changes, including what survives saving and what Cancel or Undo restores. Indicate the limits of the simulation.
- Keep task instructions outside the app. Give the owner a goal without revealing the solution. A useful test asks the person to predict an outcome before committing a change.
- Exercise the primary path and a recovery path. Check narrow and typical phone widths for clipping and reachable actions. Inspect screenshots and console output, fix problems and repeat affected checks. State what ran and what could not be verified.
- In T3 Code use `html_preview` on the file, then `html_render` with the measured content height. Follow the tools' layout rules. Without inline rendering, provide a link to the standalone file. No server is needed.

Deliver a concise verdict, prioritized fixes with reasons, what worked well, the prototype link and a few uncoached usability tasks. For a substantial review, save the evidence and test plan beside the prototype as `<topic>-ux.md`. Clearly separate prototype checks, Android checks and human testing.

## When the owner asks to proceed

A research request ends with the findings and tryable design. On an explicit implementation request, carry forward the agreed changes, preserve existing data and advanced use cases, and follow the project's worktree, regression test, review and verification instructions. Treat the prototype's simplifications as design choices to revisit. Push only when requested to a clear destination. For a requested Android push, follow the release and verify publication with `bin/release-status` before claiming the APK is available.
