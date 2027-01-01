# PStack for T3 Code

This is an optional, manually started [T3 Code workflow](https://t3.codes/docs/workflows).
It runs on your T3 server. Adding it to Eisen does not start a job on GitHub.

## Install

Register the Eisen checkout in T3 Code, select a default model for the project,
and enable **Settings → Labs → Workflows**. Review [pstack.ts](workflows/pstack.ts)
before installing it. From the registered checkout root, run the following on the
server with the default T3 home.

```sh
mkdir -p ~/.t3/workflows
cp -i .t3/workflows/pstack.ts ~/.t3/workflows/pstack.ts
```

If you already have a local copy, compare it before overwriting it. The installed
copy is shared across projects. Pulling changes to Eisen does not update it.

## Try a read-only task

```sh
t3 workflow start pstack \
  --input "{\"project\":\"$PWD\",\"task\":\"Identify the full Android check command. Read only.\"}" \
  --key eisen-check-command-1
```

Use a new key for each new run. Reusing the same key returns the existing run.
Follow progress and answer approvals in **Workflows**. If the launcher is outside
your PATH, use `~/.t3/bin/t3`.

## What to expect

The first stage opens a worktree from `origin/main` by default. You can supply
`baseRef` in the input. Local uncommitted changes are outside that worktree.
Intake picks a route. A bug fix goes through reproduction, implementation,
verification, review and delivery. A failed check can send the patch back for
rework, with three build attempts total. A coding task leaves the patch in its
worktree. Explicit external operations have a separate approval step.

All roles share one thread. The agent reports test outcomes and chooses among
the allowed transitions. Inspect the diff and check output before shipping.
The workflow does not independently enforce a successful `bin/check`.

Adapted from Factory Code's PStack blueprint (Open Factory Spec 0.2.0).
The upstream MIT notice is included in the workflow file.
