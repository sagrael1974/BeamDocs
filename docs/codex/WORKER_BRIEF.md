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

## Steps By Slice Kind

What a slice touches decides which steps it gets (Rafael, 2026-12-06: the
full chain ran on every slice, and on SEC2k-SEC2l coordinator, QA and review
were about 60% of a slice's cost):

| Slice touches | Scope | Codex scope review | QA agent | `Contract and impact` |
|---|---|---|---|---|
| Data model, persistence or a file lifecycle, a migration, backup/restore, privacy or security | scope table | yes | yes | full |
| Any other protected area (`AGENTS.md` -> Protected Areas) | scope table | yes | no | full |
| Nothing protected | short scope in the approval message | no | no | one line |

- A slice that touches more than one row gets the highest one.
- If it is unclear whether a slice touches a protected area, it does.
- The acceptance criteria gate, the verification tier, the full gate, the
  review before the PR and Rafael's "scal" apply to every row.

## Roles

- **Coordinator:** picks the next slice, writes the scope with testable
  acceptance criteria, has Codex review it when its kind needs that (see
  Codex Scope Review) and gets Rafael's approval, starts the worker and, when
  its kind needs one, the QA agent, relays any question to Rafael, checks the
  PR against the brief (PR
  state, head SHA, diff, `codex_check.ps1 -Mode pr -PrNumber <n>`), merges
  only on Rafael's explicit "scal". Merge and cleanup are one command,
  `scripts/finish_slice.py` (`COMMANDS.md` -> Finish Slice).
- **Worker:** builds exactly the approved scope in its own worktree, verifies
  it, opens the PR and reports. The PR body has a `## Contract and impact`
  section (`ACCEPTANCE_CRITERIA.md` -> Process Completeness; one line when
  nothing protected is touched); right after
  `gh pr create` the worker runs `codex_check.ps1 -Mode pr` and fixes the body
  if it fails. It never merges and never enables auto-merge.
- **QA agent:** a separate subagent that never sees the worker's context. It
  writes the slice's test scenarios before the build and checks the PR against
  them after it (see Independent QA). It never changes the worker's branch.

- **No PR only for status.** A slice's plan row goes into that slice's own
  PR: right after `gh pr create` the worker adds it (one line with the PR
  number, no merge SHA) as its last commit, before it reports the head SHA.
  A status change with no PR of its own (an item closed, deferred or
  reordered, a finding added to the queue) stays in the coordinator's handoff
  and goes into the next PR. Rafael, 2026-12-06: #391 and #392 each took a
  branch, a gate, CI and a "scal" only to record status.

- **Only the coordinator starts sessions.** A worker, a QA agent or any
  side session never starts or proposes another session or session card; it
  lists every follow-up it finds in its report, and the coordinator adds them
  to one queue in `WORK_ORDER_PLAN.md` for Rafael (02.12.2026: chains of
  sessions three levels deep left follow-ups scattered across eight sessions).

Order of one slice, full chain: acceptance criteria gate → Codex scope review →
Rafael's approval → QA scenarios → build → review → QA check → Rafael's
"scal". A slice skips the steps its kind does not get (Steps By Slice Kind).

## Acceptance Criteria Gate

A slice does not start until each acceptance criterion in its scope can
be checked. This holds for a scope table and for a short scope in the approval
message (what changes, what stays out, the criteria as a short list; no
`tmp/<slice>/scope.md`):

- Each criterion names an observable result in a given situation, for example
  "when the archive is damaged after an authenticated entry, restore returns
  `DAMAGED_ARCHIVE` and keeps the workspace unchanged".
- Each criterion says how it will be checked: a JVM test, an instrumented test
  on the emulator, or a named device step.
- Vague criteria ("works correctly", "handles errors", "looks good") are
  rewritten by the coordinator before approval. If only Rafael can say what
  the right result is, the coordinator asks him in the same approval question.
- Failure, cancellation and cleanup paths from `ACCEPTANCE_CRITERIA.md` ->
  Behavioral Evidence get their own criteria when the slice touches them.

## Codex Scope Review

The scope table of a slice that touches a protected area gets a second review
by Codex before Rafael approves it. A slice that touches nothing protected has
no scope table and no Codex round (Steps By Slice Kind).
Until 2026-11 Rafael pasted each table into Codex and its findings back; each
review found something to fix. The coordinator now runs that loop itself, so
Rafael sees one approval question with both reviews already in it.

1. Write the table to `tmp/<slice>/scope.md` in the main checkout and run
   `scripts/scope_review.py` with the plan file (`COMMANDS.md` -> Scope
   Review). Only its last line and `round-<n>.md` enter the context.
2. Judge each finding against the code, as with any agent's claim: accept it
   and revise the table, or reject it with the reason. Codex writing it does
   not make it right, and disagreeing with the coordinator does not make it
   wrong.
3. One round is the default. Accepted findings are fixed in the table and
   go to Rafael without another round. Run a second round, and never a
   third, only when round 1 had a blocker, so Codex confirms the fix, or
   when the coordinator rejects a blocker or major finding, so Codex sees
   the answer. For it, write the answer to each finding in
   `tmp/<slice>/scope-reply.md` and run again with `--reply`; the same
   Codex thread continues. Rafael, 2026-11-28: each resumed round re-reads
   the whole thread and costs more tokens than the first. The last line
   reports the tokens of each round.
4. Ask Rafael once, with the final table, a short list of what changed after
   Codex's review, and every finding still disputed: Codex's view, the
   coordinator's view and a recommendation. Exit 3 (still OPEN after the
   last round) or exit 1 (Codex failed) is stated in that question; a failed
   review is never reported as clean.

- A product or protected-scope question either reviewer raises goes to
  Rafael. Neither reviewer decides it.
- Codex runs on `gpt-6.2-sol` at high effort, set in the script (Rafael,
  2026-11-28: `gpt-6.2-astra` used too many tokens). It does not follow his
  `~/.codex/config.toml`, and it counts against his ChatGPT plan's limits.
- Rafael may still review a table in the Codex app himself; the script only
  replaces the pasting.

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
3. Approved scope and its acceptance criteria, verbatim from the scope table
   or the approved message, plus anything out of scope. Not the QA scenarios.
4. Files to touch and protected or out-of-scope files to leave alone.
5. Risk tier (see Verification), model and effort (see Model And Effort), and
   the device to use, with its serial.
6. Anything already found that the worker must not re-derive: facts with file
   paths and line numbers.
7. Standing device and privacy rules the worker cannot read from memory: which
   devices must never run tests, and which local files are private.
8. Contract: for a behavior change in a protected area, the contract it
   changes and its owner
   document. If none is written down, the worker writes it there in the four
   fields (purpose, invariants, consumers, tests per invariant), marks
   behavior no owner document or Rafael confirms as "(observed)", and fills in
   the PR's `## Contract and impact` section. For other slices the field and
   the section are one line: "None: no protected area touched." or "None: no
   behavior change".
9. The line: "Follow `docs/codex/WORKER_BRIEF.md`."

## Slice Size

- Aim for at most about 100 worker turns: one behavior change, its tests and
  one device run.
- If the scope has independent groups (for example a format change, a UI
  dialog and a device suite), the coordinator splits it into sub-slices
  (a/b/c) before starting the worker.
- **Batch small Light-tier slices.** The coordinator costs about 1M units per
  slice whatever its size (T2, 2026-11-14: about two thirds of a five-file
  slice). Neighboring Light-tier slices in the same area go through one
  coordinator cycle: one scope and approval, one worker, one PR with one
  commit per slice. Unrelated Full-tier slices are never batched; findings of
  one review chain follow the next point.
- **Batch one review chain.** Findings that a review or QA run turns up after
  a slice go into one follow-up slice, not one slice each, when all of these
  hold:
  - they break the same invariant at its single implementation site (one
    owner module, one protected-area decision), for example "OCR status and
    result writes of one document are ordered, and the PENDING write and the
    OCR request stay together";
  - Rafael approves them in one scope table, one acceptance criterion per
    finding, each with its check;
  - none needs a product or protected-scope decision he has not made yet, a
    data-model or migration change, or its own device proof on a real phone;
  - the batch fits this section's turn budget and, when a QA agent runs, its
    budget (about 10 scenarios).

  The batch is one worker, one PR with one commit per finding in scope-table
  order, one review, one QA run and one gate. Before the scope table the
  coordinator maps every writer and call site of the invariant, so the
  chain's later findings land in this batch instead of the next review. Stay
  micro when any condition fails, when the fix reverts a reported regression,
  or when a finding can only be judged after the earlier fix is merged and
  running. Measured on SEC2k-SEC2l (2026-11-25): coordinator, QA and review
  were about 60% of a slice's cost.
- **Short briefs for the Light tier:** fill in the fields and point to this
  file. Do not restate its rules in the brief.

## Model And Effort

Most of a session's cost is the context it re-reads every turn. Effort mainly
changes how long the model thinks and answers. That is about 10-15% of the
cost, so the model choice saves more than lowering the effort.

| Task | Model | Effort |
|---|---|---|
| Coordinator: scope table for a protected area, judging a pasted review | Opus | high |
| Coordinator: routine (start a worker, check a PR, merge, cleanup) | Opus | medium |
| Worker, Full tier | Opus | medium; high only if it stalls |
| Worker, Light tier | Sonnet | medium |
| Text-only fix in an open PR, copy, translations | Sonnet | low |
| Cleanup (worktrees, branches, archiving), dashboard update | Sonnet | low |
| Read-only search or lookup (subagent) | Haiku | default |
| Review before the PR | same as the worker | medium |
| QA agent | Opus | medium |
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

### Coordinator Cap

From 2026-11-14 to 2026-11-25 the coordinators cost 44% of all work, against
24% in the BK phase. The long coordinator sessions ran several slices each,
with context of 300-590k (for example SEC2k-SEC2o in one session at 403k, and
K1/K3a at 462k over 268 turns). The worker cap moved the cost into the
coordinator.

- **Scope of a session:** one coordinator session runs at most two slices, or
  one batch (Light-tier or review chain).
- **Context check:** after each merge, and before starting a new slice, the
  coordinator calls `get_usage` for session `self` (load it first with
  `ToolSearch` `select:mcp__ccd_session_mgmt__get_usage`).
- **Cap:** above about 200k tokens it starts no new slice. It finishes the
  current step, writes a handoff to
  `.claude/compaction/<yyyy-mm-dd>-<hhmm>-<slice>-summary.md` (state, open
  items, next slice, leftovers, status changes not yet in a PR), and tells Rafael to
  continue in a new session from that file.
- **Autopilot:** a scheduled coordinator run follows this file too, plus
  `AUTOPILOT.md` for how it starts, where it stops and how it calls Rafael.
- **No digging in the coordinator:** reading outside sources, measuring and
  writing plans happen in a subagent or a separate short session, not in the
  coordinator's own context.

## Fewer Turns

These rules bind every agent in a slice: the worker, the QA agent and the
reviewer. Every brief, the QA agent's included, says so.

- Send independent reads, searches and git queries together in one message.
- Make repetitive edits with one script, not one edit per site. Assert the
  match count first.
- Each agent already starts in its own worktree or checkout: do not prefix
  every command with `cd <worktree> &&`.
- Batch the emulator steps of one scenario or check into one script (install,
  launch, taps, dump, screenshot), not one `adb` call per step. The default
  script is `scripts/qa/run_scenario.py` (scenario JSON, evidence under
  `tmp/`; format in `docs/codex/COMMANDS.md` -> Device QA).
- Gradle and adb output goes to a log file. Only a grep or tail summary enters
  the context.

## A Slice Ends Clean

What a slice created on disk disappears at the merge (Rafael, 2026-12-21: 38
stale agent worktrees and 188 old log folders had left drive C: with 12 GiB
free). These rules bind every agent in a slice. At the merge
`scripts/finish_slice.py` clears `.claude/worktrees` and the log folders
named below (`COMMANDS.md` -> Finish Slice); nothing checks the emulator rule:

- No checkout or copy of the repository outside `.claude/worktrees`.
- Whoever creates an emulator snapshot or a copy of an AVD removes it before
  its report.
- Worker and QA logs go only to `tmp/codex-<branch>/` and `tmp/<slice>-qa/`,
  so the finishing script can recognise them.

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
  no copied protected-area logic. In Claude Code this is `/code-review medium`,
  always with the level written out: without one, the command reuses the
  level typed last (in T3 four reviews ran at high).
- Run the review once per slice. After fixing its findings, re-run the
  affected tests, not the review. A second review is needed only when a fix
  changes behavior beyond the finding, and the report says why.
- **Full tier, or any slice that changes behavior:** the independent review is
  required. If it cannot run, the worker stops and reports that, and does not
  substitute a self-review.
- **Light tier without a behavior change** (copy, docs, build config): a
  self-review of the diff against `REVIEW_CHECKLIST.md` is enough. The report
  says "self-review" and lists what it checked.
- The coordinator does not weaken this in a brief ("if available, otherwise
  ..."). An exception is a decision for Rafael.
- Fix confirmed findings in the slice and re-run the affected tests.
- List each finding as fixed, or rejected with a reason, in the report.

The review checks the code. The QA agent below checks the behavior, and it is
independent of the worker; the review is not.

## Independent QA

When a slice touches the data model, persistence or a file lifecycle, a
migration, backup/restore, privacy or security, the agent that wrote the code
does not judge whether it works. A separate QA
subagent does that, from scenarios the worker never sees.

Every other slice has no QA agent (Rafael, 2026-12-06; in T1 and T3 it was
29-42% of a slice's cost). There the worker proves the behavior: for each
acceptance criterion a test, or an emulator step it ran when the result is
only visible on screen, listed per criterion in its report. The review before
the PR still applies, and so does Rafael's device check where the brief names
one.

**Before the build (scenarios):**

- The coordinator starts the QA subagent with the approved scope, the
  acceptance criteria and the files in scope. It does not get the worker's
  brief extras or any of the worker's output.
- The QA agent reads the current code read-only and writes
  `tmp/<slice>-qa/scenarios.md` in the main checkout (git-ignored, outside
  the worker's worktree). For each criterion: setup, action, expected
  observable result, and how to check it. Add the failure, cancellation and
  cleanup paths the criterion implies.
- It reports the scenario count and any criterion it could not turn into a
  check. The coordinator resolves those before the worker starts.
- The worker is not given the scenarios. It builds from the criteria.

**Proportion (from T1, 2026-11-14):** in T1 the QA agent cost more than the
worker (42% of the slice) for a two-file change. It wrote 33 scenarios and
re-ran the full gates the worker had already run. In T3 (2026-11-15) it still
reached 29%: 124 turns, 53 of them commands prefixed with `cd` and 41 single
`adb` calls.

- **Scenario budget:** about 10. Group scenarios by risk (one scenario per
  thing that could break), not
  one per criterion line. More than that needs a reason in the report.
- **Dependency and toolchain bumps:** the scenarios come from the upgrade's
  risk list (release notes and changed defaults that touch this code), checked
  with a chosen set of tests on the emulator, not a re-test of the whole app.
- **Gates are not QA's job:** the kotlin, ui and release gates run in the
  worker and in CI. QA does not re-run them. It runs only the tests and
  emulator steps that prove its scenarios.
- **Effort:** the brief always names the QA agent's model and effort from the
  table. The default is medium.
- **Turns:** Fewer Turns applies to the QA agent. Its emulator steps for one
  scenario run as one script: write the scenario as JSON and run
  `python -I scripts/qa/run_scenario.py <scenario.json> --serial <serial> --out tmp/<slice>-qa/<name>`
  (emulator `BeamDocs_D0`/`BeamDocs_D1`/`BeamDocs_D2` only; see Device QA in `COMMANDS.md`).
- Target: QA at about 15-20% of a slice's cost. The coordinator checks this in
  its usage measurement.

**After the PR (check):**

- The coordinator resumes the same QA subagent (`SendMessage`) with the PR
  number and head SHA, or starts a fresh one if it is over the cap.
- The QA agent checks out the PR head in its own worktree. For each scenario
  it records the evidence: the test that covers it (read, not assumed from
  its name) and its result, or an emulator step it ran. It runs the tests it
  cites, scoped to their module or class, not the full gate. For a gate
  result it cites CI on the same head SHA.
- A scenario without evidence is a failure, even if the code looks right.
- It may write a throwaway test in its own worktree to prove a failure, and
  attaches it to the report. It never commits to the worker's branch.
- Devices: the emulator from the brief only, never Rafael's phone.

**Result:**

- First line `QA PASS <pr> <sha>` or `QA FAIL <pr> <sha>`, then a table:
  scenario, evidence, result.
- On `QA FAIL` the coordinator sends the failed scenarios, with their expected
  results, to the worker as a fix list, not the whole scenario file. After the
  fix the QA agent checks again.
- After two failed rounds the coordinator stops and asks Rafael.
- For a slice with a QA agent, the coordinator offers "scal" only after
  `QA PASS`.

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
