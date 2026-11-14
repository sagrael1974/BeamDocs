# Worker Brief

How a coordinator session hands one build slice to a worker, and the rules
every worker follows. A brief is short: it fills in the slice-specific fields
below and points here for everything else.

This file owns the coordinator/worker process. Verification content stays in
its owner: done criteria in `ACCEPTANCE_CRITERIA.md`, review items in
`REVIEW_CHECKLIST.md`, commands and gate modes in `COMMANDS.md`, branches and
PRs in `GIT_WORKFLOW.md`.

Why these limits: the cost of a session is its turns times its context size.
Every turn re-reads the whole context. In the BK phase (2026-11) one worker ran
270 turns with context up to 573k and cost a third of the whole phase. A
subagent starts at about 20-35k tokens of context, and a separate session at
about 65-70k, so a subagent worker is about 15-20% cheaper for the same work.

## Roles

- **Coordinator:** picks the next slice, writes the scope table and gets
  Rafael's approval, starts the worker, relays any question to Rafael, checks
  the PR against the brief (PR state, head SHA, diff), merges only on Rafael's
  explicit "scal", records the result in the plan and cleans up.
- **Worker:** builds exactly the approved scope in its own worktree, verifies
  it, opens the PR and reports. It never merges and never enables auto-merge.

## Worker Kind

- **Default: a subagent** started by the coordinator (Claude Code `Agent`,
  general-purpose, `isolation: worktree`, model and effort from the table
  below). It cannot talk to Rafael and does not see the coordinator's memory,
  so everything it needs is in the brief.
  - Its first step is to create `codex/<topic>` from `origin/main` and
    confirm the base SHA from the brief.
  - Questions: it stops and returns a report whose first line is
    `QUESTION: <one question>`, with the options and its recommendation. The
    coordinator asks Rafael and resumes the same subagent with the answer
    (`SendMessage`), quoting his words.
  - A follow-up fix in the open PR goes to the same subagent while it is under
    the cap (see Context Cap And Handoff). Otherwise it goes to a fresh one.
- **Exception: a separate worker session**, only when the slice needs
  step-by-step device QA with Rafael on his phone, or when Rafael asks to
  watch or steer the worker himself.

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
7. Standing device and privacy rules the worker cannot read from memory: which
   devices must never run tests, and which local files are private.
8. The line: "Follow `docs/codex/WORKER_BRIEF.md`."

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
  when it starts the worker.
- If a Sonnet worker repeats the same mistake twice, or fails a gate for a
  reason it cannot explain, the coordinator hands the slice to a fresh Opus
  worker. It does not raise the effort of the same worker, whose large context
  keeps costing.
- Code in a protected area is never written by a model below Opus.

## Context Cap And Handoff

- **Subagent worker:** the cap is about 100 turns, because a subagent has no
  reliable way to read its own context size. At about 90 turns it finishes
  the current step and hands off.
- **Session worker:** it checks its context after each commit and before each
  gate or device run. The tool is loaded lazily, so it first runs
  `ToolSearch` with `select:mcp__ccd_session_mgmt__get_usage`, then calls
  `get_usage` for session `self`. Above about 250k tokens it hands off. Each
  report line for a commit includes the context size it read.
- **Handoff:** start no new work. Commit work in progress, push the branch and
  write `tmp/<slice>-handoff.md`: done, left, open findings, the exact next
  command. The report starts with `HANDOFF <branch> <sha>`, and the
  coordinator starts a fresh worker on that branch without waiting to be
  asked.
- The coordinator checks the real context of finished workers with its usage
  measurement and adjusts these caps when they prove wrong.

## Fewer Turns

- Send independent reads, searches and git queries together in one message.
- Make repetitive edits with one script, not one edit per site. Assert the
  match count first.
- The worker already starts in its own worktree: do not prefix every command
  with `cd <worktree> &&`.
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

The first line is the PR number, head SHA and verdict, or `HANDOFF`, or
`QUESTION`. Then, compactly, with tables and no log dumps, in at most about 30
lines:

- what changed and the files touched,
- the verification that ran and what was skipped and why,
- the review findings,
- risks and follow-ups.

A subagent's whole report enters the coordinator's context, so it must stay
short. A session worker's note is cut to about 400 characters, so its first
line must stand on its own.
