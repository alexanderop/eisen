# PStack for T3 Code

This is an optional, manually started [T3 Code workflow](https://t3.codes/docs/workflows).
It runs on your T3 server. Adding it to Eisen does not start a job on GitHub.

## Reading the workflow

Start with the [workflow file](workflows/pstack.ts). Search for these names
to jump between sections.

| Section | What it controls |
| --- | --- |
| [`export default workflow`](workflows/pstack.ts#L30) | Runs one stage at a time, limits retries and asks for approval |
| [`stages`](workflows/pstack.ts#L135) | Lists the worker and allowed next steps for each stage, in priority order |
| [`prompts`](workflows/pstack.ts#L266) | Describes the task for each stage |
| [`workers`](workflows/pstack.ts#L451) | Gives each role its instructions and PStack principles |

For example, follow the bug-fix route from `intake` to `reproduce`. A localized
fix goes to `build`, then `verify` and `review`. Either check can send the work
back to `build`. A passing review goes to `deliver`.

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
Each run allows up to three build attempts. A coding task leaves the patch in
its worktree. Explicit external operations have a separate approval step.

All roles share one thread. The agent reports test outcomes and chooses among
the allowed transitions. Inspect the diff and check output before shipping.
The workflow does not independently enforce a successful `bin/check`.

Adapted from Factory Code's PStack blueprint (Open Factory Spec 0.2.0).
The upstream MIT notice is included in the workflow file.
