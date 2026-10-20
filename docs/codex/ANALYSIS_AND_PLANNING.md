# Analysis And Planning Playbook

How to understand BeamDocs code before changing it, and how to turn a task into a
plan worth executing. This is the method behind "plan first" in `AGENTS.md`.

Use this for anything non-trivial: architecture, data model, navigation, billing,
privacy/security, signatures, destructive flows, cross-module change or an
ambiguous product ask. Skip the formal plan for small, obvious, single-file
fixes (see "When To Skip").

## Core Principles

- Understand before you touch. The cost of reading is always lower than the cost
  of an unscoped change.
- Read the existing pattern first, then match it. Do not invent a second way to
  do a thing the codebase already does.
- Narrow beats broad. A plan's job is to shrink the change, not to catalogue
  every improvement nearby.
- Name what you will NOT touch. Protected areas (see `AGENTS.md`) are part of the
  plan, not an afterthought.
- A plan is a hypothesis. State how you will verify it and what would prove it
  wrong.

## Scoped Code Analysis

This applies to every implementation task, including the small ones that skip
the formal plan.

Before implementation, inspect the relevant existing application code. Scope the
analysis to the feature, screen, component, module or flow being modified.

For example, when changing `PdfPreviewScreen`, inspect that screen, its
ViewModel or state holder, related UI components, navigation entry, theme usage
and any data or repository calls it depends on.

Do not scan the entire application unless the change affects shared
architecture, global state, navigation, design system, persistence, networking
or cross-feature behavior.

Prefer using existing local abstractions before introducing new ones. Extending
a local pattern means calling or composing it, not copying its decision logic.
If the same business or policy rule would exist in two places, extract it to the
owning module instead. When a local pattern conflicts with a rule in
`AGENTS.md`, follow the rule and explain the decision in the final report.

If the relevant scope is unclear, first identify likely affected files with
search before editing.

## Phase 1 - Analysis

Goal: know enough to predict which files change and how, before writing code.

1. Restate the task in one sentence. If you cannot, the task is unclear - ask
   Rafael instead of guessing.
2. Load the smallest useful context via `docs/codex/TASK_ROUTING.md`. Do not read
   everything; read what the task type routes you to.
3. Locate the ground truth in code. Find the real entry points, not the file you
   assumed. Trace one full path end to end (call site -> logic -> storage/UI).
4. Map the existing pattern. How does the codebase already solve adjacent
   problems? Naming, module boundaries, error handling, threading, DI.
5. Check history. `git log`/`git blame` on the target area often explains why the
   current shape exists and what already failed. Read `AI_LESSONS.md`.
6. Identify the blast radius:
   - callers and callees of what you will change
   - tests that cover it
   - protected areas it borders (`AGENTS.md` -> Protected Areas)
   - privacy/security surface (storage, OCR text, URIs, logs, crypto)
7. Write down the unknowns. Anything you are assuming rather than verifying is a
   risk - either confirm it in code or flag it in the plan.

Analysis is done when you can name the exact files to change, the pattern to
follow, and the parts you must not disturb.

## Phase 2 - Planning

Goal: a plan someone else could execute and verify without re-deriving your
reasoning.

1. Define the outcome and its acceptance signal. What observable behavior proves
   this is done? Route to `docs/codex/ACCEPTANCE_CRITERIA.md`.
2. Choose the smallest change that reaches the outcome. Prefer extending an
   existing seam over adding a new one.
3. Slice the work (see "Slice Design"). Each slice is independently
   compilable, verifiable and reviewable.
4. For each slice, state: files touched, pattern followed, verification, and the
   protected areas deliberately left alone.
5. Sequence to reduce risk. Put measurement/characterization first, the
   risky/irreversible step where it can be verified in isolation, cleanup last.
6. Pre-register verification. Name the exact tests/commands per slice (from
   `docs/codex/COMMANDS.md`), not "will test later".
7. List risks and rollbacks. For irreversible steps (migrations, crypto, backup
   format, storage layout) describe the failure and the recovery.

## Slice Design

A good slice:

- compiles and passes its checks on its own
- changes one concern; does not mix behavior with token cleanup, navigation or
  storage changes
- has a diff a reviewer can hold in their head
- can be reverted without unwinding later slices

The existing `*_PLAN.md` files in `docs/codex/` are the reference shape: numbered
slices, each with intent, scope and a done/measured marker. Match that shape for
new plans.

Order slices so that:

1. Baseline / measurement / characterization lands first (you cannot claim an
   improvement without a before).
2. The load-bearing or irreversible change lands where it is verifiable alone.
3. Follow-ups, cleanup and tech-debt land last and are individually optional.

## Risk And Protected Areas

Before finalizing, cross-check the plan against `AGENTS.md` -> Protected Areas
and the priority order (privacy and local-first first, visual polish last).

- If a slice touches a protected area, stop and get explicit scope from Rafael
  and update the relevant source of truth.
- Never introduce cloud OCR/processing, uploads, required accounts, tracking
  SDKs, broad storage permissions, or logs containing raw OCR / titles / entity
  values / paths / SAF URIs / signatures / backup passwords without an explicit
  product-direction change.
- Privacy/security slices must plan for the failure case (wrong password, tamper,
  corruption, interruption) and no-partial-commit, not just the happy path.

## Plan Document Template

For plans worth persisting, add a `docs/codex/<FEATURE>_PLAN.md` and index it in
`docs/README.md`. Suggested structure:

```
# <Feature> Plan

Problem      - one paragraph: what is wrong / needed and why now.
Outcome      - the observable done-state and its acceptance signal.
Constraints  - protected areas, privacy/security surface, priority order.
Approach     - the chosen shape and why, plus rejected alternatives in one line.
Slices       - numbered; each: intent, files, verification, done marker.
Risks        - irreversible steps, failure modes, rollback.
Verification - commands/tests per slice (from COMMANDS.md).
Status       - updated as slices land; keep measured numbers.
```

Keep the plan the source of truth for that work: update slice status and measured
values as they land, the same way `POSTSCAN_SMART_REVIEW_PLAN.md` and
`DOCUMENT_OPEN_PERFORMANCE_PLAN.md` do.

## When To Skip The Formal Plan

Make a reasonable change directly, without a written plan, when the task is:

- a single-file, single-concern fix with an obvious correct shape
- a mechanical UI/token/text-overflow repair inside the existing UI system
- a narrowly scoped, non-protected change with clear existing precedent

Even then, still: confirm the pattern, keep scope clean, and verify before
claiming success.

## Anti-Patterns

- Starting to edit before tracing one full path through the code.
- Broadening scope because nearby code "could also be improved."
- Planning verification as "I'll test it" instead of naming the checks.
- A slice that only compiles after the next slice also lands.
- Claiming success without running the verification (see `AGENTS.md` ->
  Verification).
- Duplicating an existing pattern instead of extending it.

## Verification Of This Method

A task followed this playbook when the final response can state: the context
actually read, the files touched, the protected areas left alone, the checks that
ran, and whether scope stayed clean - which is exactly what `AGENTS.md` -> Final
Response already requires.
