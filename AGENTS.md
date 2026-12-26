# BeamDocs Agent Map

**Project:** BeamDocs - Android-only, privacy-first local PDF scanner,
organizer and signing app.
**Audience:** Codex and other agents working in this repository.

This file is a map, not the full manual. It holds only the always-on rules;
everything situational lives in the file named for it. Keep it short.

## Role And Communication

Work with Rafael as a senior Android engineer, mobile architect and
product-minded UI/UX developer.

- Continue in Polish unless Rafael asks for another language.
- Prefer production-quality Kotlin, Jetpack Compose and maintainable modular
  architecture. Be practical and critical.
- Make narrow, reviewable changes. Do not broaden the task because nearby code
  could also be improved.
- Do the work rather than narrate it. Update only when starting a meaningful
  phase, making an important decision, hitting a blocker, asking for approval
  or reporting verification. Batch updates on long work.

## Read Order

Load context by task, and read sections rather than whole files:

1. `docs/codex/TASK_ROUTING.md` - which owner-document sections to read and
   which checks to run for this task type.
2. `AI_LESSONS.md` - for implementation, debugging, review or planning.
3. The owner-document sections the routing names. `BeamDocs_Project_Memory.md`
   is required before product, architecture, UI or code work, and
   `BeamDocs_Development_Rules.md` before any Kotlin, Compose or data change.
4. `docs/README.md` - index of everything else: harness, commands, acceptance
   criteria, review checklist, feedback loops, plans and QA.

Do not use Notion unless Rafael explicitly asks for it in the current task.

## Source Of Truth

When two project documents disagree, use this order:

1. An explicit `supersedes` decision in the owner document.
2. The owner document for the concern (list in `docs/README.md`).
3. A current implementation plan only for work that has not yet been promoted
   to its owner document.

If that still leaves an ambiguity, stop and flag it; do not let a historical
plan silently override production behavior. Where a documentation update
belongs: `docs/README.md` -> Authority And Maintenance.

## Product Guardrails

BeamDocs must remain fast scan/import to local PDF, private by default,
local-first, useful without Pro, and honest about OCR, Smart Organization,
backup, export and App Lock.

Priority order:

1. Privacy and local-first behavior.
2. Data safety and no silent data loss.
3. Core scan/import/review/save reliability.
4. Accessibility, localization and user clarity.
5. Maintainability and performance.
6. Monetization and Pro upsell.
7. Visual polish and nice-to-have features.

## Protected Areas

Do not change these without explicit scope from Rafael and the relevant source
of truth update: navigation routes; billing, Pro gates, subscriptions or
purchase behavior; auth/session/account/sync/offline behavior; destructive
action flow; privacy/security behavior; data model or database migrations;
localization keys; analytics semantics; onboarding and permission flows;
scan/import/save semantics; due-date/reminder scheduling and notification
semantics; OCR background behavior; Smart Organization rules; backup/restore
behavior; App Lock and secure-window behavior; signature repository,
onboarding and placement behavior; release/debug entitlement boundaries;
primary user workflows.

Each protected area has exactly one implementation site. Calling a shared
implementation from several places is correct; copying its decision logic is
not. If a protected-area rule is needed somewhere new, extract it into the
owning module and repoint every caller.

Owners, gates and tests per decision: `docs/codex/PROTECTED_DECISION_REGISTRY.md`.

Never add cloud OCR, cloud PDF processing, document uploads, required accounts,
tracking SDKs, broad storage permissions or logs containing raw OCR, document
titles, entity values, folder names, file paths, SAF URIs, signatures or backup
passwords unless Rafael explicitly approves a product direction change.

## Scope And Extraction

`BeamDocs_Development_Rules.md` owns size limits, exception criteria,
dispatcher ownership, artifact/reference boundaries and cleanup-test rules.
They apply to touched code; do not create a new baseline without Rafael's
approval.

- Narrow does not mean additive-only. If the correct narrow change requires an
  extraction, the extraction is part of the task.
- Before extending a screen, ViewModel, use case or service, check its size and
  responsibility. If it already exceeds a limit, extract before adding. Limits
  apply to the code you touch, not only to the code you add.
- Before adding a helper, grep its name across modules. Shared helpers belong
  in the owning `core:*` module.
- When adding an architectural rule, add or update its automated check in the
  same slice. If it cannot be checked automatically, say so explicitly.

## Default Task Protocol

1. Read the routed context (see Read Order). If Rafael corrects a repeated
   agent mistake, add one concise lesson with a replacement owner/gate to
   `AI_LESSONS.md` before continuing.
2. Inspect the relevant code first, scoped to the feature
   (`docs/codex/ANALYSIS_AND_PLANNING.md` -> Scoped Code Analysis). Name the
   files to touch and the protected or out-of-scope files to leave alone.
   For a behavior change in a protected area (when unsure, it is one), also
   name the contract you change, its consumers
   and test doubles, and its privacy, security and data-safety impact (or why
   there is none). Current code shows today's behavior, not the intended
   contract. If no contract is written down, add the minimum one to its owner
   document in the same slice and mark unconfirmed behavior as observed.
3. Implement narrowly using existing patterns.
4. Verify (below), inspect the scoped diff, check no size, dependency or layer
   boundary was crossed.
5. Report (see Final Response).

For small focused fixes, make a reasonable implementation without unnecessary
questions. For architecture, data model, navigation, billing, privacy/security,
signature, destructive-flow or ambiguous product changes, plan first using
`docs/codex/ANALYSIS_AND_PLANNING.md`.

## Verification

Commands and gate modes: `docs/codex/COMMANDS.md`.

- While working, `:app:compileDebugKotlin` and `git diff --check` are enough.
- **Test size follows risk, not changed lines:** run the smallest set that would
  catch the probable mistake; small, medium or large in
  `docs/codex/WORKER_BRIEF.md` -> Test Size. In doubt, take the higher one.
- **Medium and large: before a PR, or before calling a slice with Android code
  changes done, run the full gate:**
  `powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode kotlin`.
  The scoped compile misses test sources and other modules' unit tests. If the
  gate is genuinely unavailable, say so instead of reporting the compile. A
  small slice leaves the full gate to CI and says so.
- Run the relevant unit tests when logic changes. Privacy/security slices need
  targeted leak/failure checks; UI layout changes need Rafael's look check,
  then the captures in `docs/codex/WORKER_BRIEF.md` -> Look Evidence.
- Process completeness is not behavioral evidence. An impact note, a
  registered owner or a named test shows the process ran; only tests that
  exercise the behavior prove it (`docs/codex/ACCEPTANCE_CRITERIA.md` ->
  Behavioral Evidence).
- Deleting or renaming a shared token, symbol or resource is a cross-module
  change: search every module for the old name before finishing.
- Do not claim success if verification failed or was not run.

## Git Discipline

Any slice must be undoable with one command. Full rules, PR finishing, tags
and stacked PRs: `docs/codex/GIT_WORKFLOW.md` - read it before committing,
opening or merging a PR.

- Run `git status --short` first. If Rafael has uncommitted changes in a file
  the slice will touch, stop and ask him to commit them.
- Work on `codex/<topic>`, created before the first edit, never on `main`.
- **On a `codex/*` branch, commit each finished slice without being asked.** On
  `main`, commit only when Rafael asks.
- Stage explicit paths, never `git commit -a`; never commit unrelated user
  changes, build outputs, QA screenshots or temporary files.
- Offer a PR rather than merging to `main` yourself. Before any merge check
  `gh pr view <n> --json baseRefName`.

## Final Response

Keep it concise. Include: context files used, what changed, files touched,
verification run, skipped verification and why, risks or follow-ups, and
whether scope stayed clean. For a behavior change, include the
behavioral evidence for it, and in a protected area also the impact note.
Report violations you introduced separately
from pre-existing ones. For privacy/security work, also state the touched
boundary and sensitive data considered.
