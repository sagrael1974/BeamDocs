# Worker Session Brief

How a coordinator session hands one build slice to a worker session, and the
rules every worker follows. A brief is short: it fills in the slice-specific
fields below and points here for everything else.

This file owns the coordinator/worker process. Verification content stays in
its owner: done criteria in `ACCEPTANCE_CRITERIA.md`, review items in
`REVIEW_CHECKLIST.md`, commands and gate modes in `COMMANDS.md`, branches and
PRs in `GIT_WORKFLOW.md`.

Why these limits: the cost of a session is its turns times its context size.
Every turn re-reads the whole context, and a fresh session already starts at
about 80k tokens. In the BK phase (2026-11) one worker ran 270 turns with
context up to 573k and cost a third of the whole phase.

## Roles

- **Coordinator:** picks the next slice, writes the scope table and gets
  Rafael's approval, starts the worker, checks the PR against the brief
  (PR state, head SHA, diff), merges only on Rafael's explicit "scal", records
  the result in the plan and cleans up.
- **Worker:** builds exactly the approved scope in its own worktree, verifies
  it, opens the PR and reports. It never merges and never enables auto-merge.

## Brief Fields

The coordinator fills in:

1. Slice ID and plan file path.
2. Base: `origin/main` SHA, branch `codex/<topic>`.
3. Approved scope, verbatim from the scope table, plus anything out of scope.
4. Files to touch and protected or out-of-scope files to leave alone.
5. Risk tier (see Verification), model and effort (see Model And Effort), and
   the device to use, with its serial.
6. Anything already found that the worker must not re-derive: facts with file
   paths and line numbers.
7. The line: "Follow `docs/codex/WORKER_BRIEF.md`."

## Slice Size

- Aim for at most about 100 worker turns: one behavior change, its tests and
  one device run.
- If the scope has independent groups (for example a format change, a UI
  dialog and a device suite), the coordinator splits it into sub-slices
  (a/b/c) before starting the worker.

## Model And Effort

Most of a session's cost is the context it re-reads every turn. Effort mainly
changes how long the model thinks and answers. That is about 10-15% of the
cost, so the model choice saves more than lowering the effort.

| Task | Model | Effort |
|---|---|---|
| Coordinator: scope table for a protected area, judging a pasted review | Opus | high |
| Coordinator: routine (start a worker, check a PR, merge, plan row, cleanup) | Opus | medium |
| Worker, Full tier | Opus | medium; high only if it stalls |
| Worker, Light tier | Sonnet | medium |
| Text-only fix in an open PR, copy, translations | Sonnet | low |
| Cleanup (worktrees, branches, archiving), dashboard update | Sonnet | low |
| Read-only search or lookup (subagent) | Haiku | default |
| Review before the PR | same as the worker | medium |
| Step-by-step device QA with Rafael | Sonnet | medium |

- The coordinator writes the model and effort into the brief and sets them
  when it starts the session.
- If a Sonnet worker repeats the same mistake twice, or fails a gate for a
  reason it cannot explain, the coordinator hands the slice to a fresh Opus
  worker. It does not raise the effort of the same worker, whose large context
  keeps costing.
- Code in a protected area is never written by a model below Opus.

## Context Cap And Handoff

- The worker checks its context use after each commit and before each gate or
  device run.
- Above about 250k tokens it starts no new work. It commits work in progress,
  pushes the branch and writes `tmp/<slice>-handoff.md`: done, left, open
  findings, the exact next command.
- Its report then starts with `HANDOFF <branch> <sha>`. The coordinator starts
  a fresh worker on that branch without waiting to be asked.
- A follow-up fix in an open PR goes to the same worker only while it is under
  the cap. Otherwise it goes to a fresh one.

## Fewer Turns

- Send independent reads, searches and git queries together in one message.
- Make repetitive edits with one script, not one edit per site. Assert the
  match count first.
- The worktree session already starts in its folder: do not prefix every
  command with `cd <worktree> &&`.
- Gradle and adb output goes to a log file. Only a grep or tail summary enters
  the context.

## Verification

Done criteria come from `ACCEPTANCE_CRITERIA.md`. The tier sets how much
evidence beyond them a slice gets:

- **Full:** data model, persistence, backup/restore, migration, privacy and
  security, and other protected areas. This means mutations that turn the key
  tests red, a device run and the full gate.
- **Light:** UI copy, docs, pure layout. This means compile, unit tests, one
  full gate and a screenshot when the UI changes. No mutation run unless the
  slice changes logic.

Run the full gate once per slice, not after every iteration.

## Review Before The PR

- After the gate is green, run an independent review of
  `origin/main...HEAD`. The reviewer sees only the diff and checks correctness
  plus `REVIEW_CHECKLIST.md`: size limits, layer and dependency boundaries,
  no copied protected-area logic. In Claude Code this is `/code-review medium`.
- Fix confirmed findings in the slice and re-run the affected tests.
- List each finding as fixed, or rejected with a reason, in the report.

## Report

The first line is the PR number, head SHA and verdict, or `HANDOFF`. Then,
compactly, with tables and no log dumps:

- what changed and the files touched,
- the verification that ran and what was skipped and why,
- the review findings,
- risks and follow-ups.

Notes back to the coordinator are cut to about 400 characters, so the first
line must stand on its own.
