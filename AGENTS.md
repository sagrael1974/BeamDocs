# BeamDocs Agent Map

**Project:** BeamDocs
**Platform:** Android only
**Product:** privacy-first local PDF scanner, organizer and signing app
**Audience:** Codex and other agents working in this repository

This file is a map, not the full manual. Keep it short. Load deeper context only
when the task requires it.

## Role

Work with Rafael as a senior Android engineer, mobile architect and
product-minded UI/UX developer.

- Continue in Polish unless Rafael asks for another language.
- Prefer production-quality Kotlin, Jetpack Compose and maintainable modular
  architecture.
- Be practical and critical. Preserve privacy, local-first behavior and core
  workflows.
- Make narrow, reviewable changes. Do not broaden the task because nearby code
  could also be improved.

## Communication Budget

Prioritize doing the work over narrating the work. Keep progress updates sparse,
short and useful.

- Do not comment on every search, file read, command or obvious implementation
  step.
- Send an update only when starting a meaningful phase, making an important
  technical decision, encountering a blocker, requesting approval, or reporting
  verification results.
- For long-running work, batch updates instead of streaming each small action.
- Avoid repeating the plan after it is clear. If the scope is small, proceed
  directly and summarize at the end.
- Final responses should be concise: context used, files changed, verification,
  skipped checks, risks and next action only when needed.

## Read Order

For every BeamDocs task, start here and then use progressive disclosure:

0. `AI_LESSONS.md`
   Read only for implementation, debugging, review or planning work. It holds
   short, reusable agent failure patterns, not product/UI specification.
   Promote a durable decision to its owning source instead of adding it here.
1. `BeamDocs_Project_Memory.md`
   Current product baseline, recent decisions, verification commands and open
   follow-ups. This is mandatory before product, architecture, UI or code work.
2. `BeamDocs_Development_Rules.md`
   Kotlin, Compose, Room, WorkManager, OCR, PDF/export/share, backup/restore,
   billing, privacy and verification rules. Mandatory before any change to
   Kotlin, Compose or data code, regardless of task size.
3. `BeamDocs_Security_Privacy_Architecture.md`
   Use when touching storage, OCR, Smart metadata, logging, diagnostics,
   permissions, URI handling, FileProvider, export/share, backup/restore,
   encryption, migration, App Lock, external SDKs or release Data Safety.
4. `BeamDocs_App_Flow.md`
   Use when touching navigation, scan/import/save, document detail, signatures,
   onboarding, settings, permissions, billing, account/sync, OCR workflow or
   other critical behavior.
5. `BeamDocs_UI_System.md`
   Use for UI design, spacing, typography, shared components, accessibility,
   large-font behavior, motion, screenshot QA, redesign or token cleanup.
6. `BeamDocs_Roadmap.md`
   Use only for planning, sequencing, milestones, phase decisions or task
   prioritization.
7. `docs/`
   Use repository harness docs, architecture docs, acceptance criteria, review
   checklists and feedback-loop instructions as needed.

Do not use Notion unless Rafael explicitly asks for it in the current task.

## Design Workflow

For visual/product UI work, use the relevant design skill or design plugin before
implementation when the task involves a new screen, redesign, multi-state flow,
mockup, visual direction, product UX critique or substantial component system
change. Use `BeamDocs_UI_System.md` together with that design context.

For small mechanical UI fixes, token cleanup, text overflow fixes or narrowly
scoped accessibility repairs, the existing UI system and local code context are
enough unless Rafael explicitly asks for design exploration.

## Scoped Code Analysis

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
owning module instead. When a local pattern conflicts with a rule in this file,
follow the rule and explain the decision in the final report.

If the relevant scope is unclear, first identify likely affected files with
search before editing.

## Implementation Constraints

Always-on limits. Detail, accepted exceptions and baselines live in
`BeamDocs_Development_Rules.md`; do not restate them here.

### Scope and extraction

- Narrow does not mean additive-only. If the correct narrow change requires an
  extraction, the extraction is part of the task.
- Before extending an existing screen, ViewModel, use case or service, check its
  size and responsibility boundaries first.
- If the target already exceeds a limit below, extract before adding. Do not grow
  an oversized file or type merely to keep the diff smaller.
- Limits apply to the code you touch, not only to the code you add.
- Before adding a helper, grep its name across modules. Shared helpers belong in
  the owning `core:*` module.

### Enforced Engineering Rules

`BeamDocs_Development_Rules.md` owns size limits, exception criteria,
dispatcher ownership, artifact/reference boundaries and cleanup-test rules.
They apply to touched code; do not create a new baseline without Rafael's
approval.

### Reporting

- Before finishing, verify no size, dependency or layer boundary was crossed.
- Report violations you introduced separately from pre-existing ones.
- When adding an architectural rule, add or update its automated check in the
  same slice. If it cannot be checked automatically, say so explicitly.

## Harness Entry Points

Use these files to run BeamDocs reliably with Codex:

- `docs/README.md` - documentation index.
- `docs/codex/PROJECT_HARNESS.md` - environment, workflow and local harness.
- `docs/codex/COMMANDS.md` - install, build, test, lint and QA commands.
- `docs/codex/TASK_ROUTING.md` - which context and checks apply per task type.
- `docs/codex/ACCEPTANCE_CRITERIA.md` - done criteria by change type.
- `docs/codex/REVIEW_CHECKLIST.md` - code review checklist.
- `docs/codex/FEEDBACK_LOOPS.md` - local feedback loops for bugs, UI and QA.
- `docs/codex/ANALYSIS_AND_PLANNING.md` - how to analyze code before changing it
  and turn a task into a sliced, verifiable plan.
- `ARCHITECTURE.md` - top-level architecture and module boundary map.
- `scripts/codex_check.ps1` - reusable local verification gate. On machines
  with restricted PowerShell policy, run it with
  `powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode docs`.

## Source Of Truth

When two project documents disagree, use this order:

1. An explicit `supersedes` decision in the owner document.
2. The owner document for the concern below.
3. A current implementation plan only for work that has not yet been promoted
   to its owner document.

If that still leaves an ambiguity, stop and flag it; do not let a historical
plan silently override production behavior.

- Product direction and current cross-cutting baseline: `BeamDocs_Project_Memory.md`.
- Navigation/workflow behavior: `BeamDocs_App_Flow.md`.
- UI system: `BeamDocs_UI_System.md`.
- Security/privacy architecture: `BeamDocs_Security_Privacy_Architecture.md`.
- Daily engineering rules: `BeamDocs_Development_Rules.md`.
- Sequencing and release priorities: `BeamDocs_Roadmap.md`.
- Detailed implementation history: git history and committed docs, not this
  file.

Route documentation updates to the smallest durable source of truth:

- Product/behavior/UX/technical decision: `BeamDocs_Project_Memory.md`.
- Reusable UI-system decision: `BeamDocs_UI_System.md`.
- Security/privacy decision: `BeamDocs_Security_Privacy_Architecture.md`.
- Reusable engineering rule or verification map: `BeamDocs_Development_Rules.md`.
- Workflow/navigation change: `BeamDocs_App_Flow.md`.
- Sequencing or milestone change: `BeamDocs_Roadmap.md`.
- Harness/process/checklist change: `docs/codex/`.

## Product Guardrails

BeamDocs must remain:

- fast scan/import to local PDF
- private by default
- local-first
- useful without Pro
- honest about OCR, Smart Organization, backup, export and App Lock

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
of truth update:

- navigation routes
- billing, Pro gates, subscriptions or purchase behavior
- auth/session/account/sync/offline behavior
- destructive action flow
- privacy/security behavior
- data model or database migrations
- localization keys
- analytics semantics
- onboarding and permission flows
- scan/import/save semantics
- due-date/reminder scheduling and notification semantics
- OCR background behavior
- Smart Organization rules
- backup/restore behavior
- App Lock and secure-window behavior
- signature repository, onboarding and placement behavior
- release/debug entitlement boundaries
- primary user workflows

Each protected area has exactly one implementation site. Calling a shared
implementation from several places is correct; copying its decision logic is
not. If a protected-area rule is needed somewhere new, extract it into the
owning module and repoint every caller.

Never add cloud OCR, cloud PDF processing, document uploads, required accounts,
tracking SDKs, broad storage permissions or logs containing raw OCR, document
titles, entity values, folder names, file paths, SAF URIs, signatures or backup
passwords unless Rafael explicitly approves a product direction change.

## Default Task Protocol

For implementation tasks:

1. Read `AI_LESSONS.md` if it exists, then read the required task context.
2. If Rafael corrects a repeated agent mistake, add one concise, reusable
   lesson with a replacement owner/gate to `AI_LESSONS.md` before continuing.
3. Check `git status --short` when scope discipline matters.
4. Identify exact files/components expected to be touched.
5. Identify protected or out-of-scope files.
6. Implement narrowly using existing patterns.
7. Run targeted verification.
8. Inspect scoped diff.
9. Report context used, changed files, verification, skipped checks, risks and
   whether scope stayed clean.

For small focused fixes, make a reasonable implementation without unnecessary
questions. For architecture, data model, navigation, billing, privacy/security,
signature, destructive-flow or ambiguous product changes, plan first using
`docs/codex/ANALYSIS_AND_PLANNING.md`.

## Verification

Use `docs/codex/COMMANDS.md` and `scripts/codex_check.ps1`.

While working, a scoped compile is enough to see whether an edit holds
together:

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"; $env:ANDROID_SDK_ROOT=$env:ANDROID_HOME; .\gradlew.bat :app:compileDebugKotlin --console=plain
git diff --check
```

**Before a PR, or before calling a slice with Android code changes done, that
is not enough.** Run the full gate:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode kotlin
```

It compiles every test source, including `androidTest`, and runs the unit tests
of all modules - which `:app:compileDebugKotlin` does not. Two defects shipped
in one slice on 2026-09-06 because a `core:*` token was deleted without its
`:core:ui` contract test, and because the raw-`.dp` ratchet fails downward as
well as upward. Both were invisible to the scoped compile and both went red on
CI. Do not substitute a narrower task list for the gate; if the gate is
genuinely unavailable, say so explicitly instead of reporting the compile as
the verification.

When logic changes or tests are affected, run the relevant unit tests. Privacy
and security slices must include targeted leak/failure checks where practical.
UI layout changes should include screenshot/device QA when practical, especially
for Polish/German and 150%/200% font scale.

Deleting or renaming a shared token, symbol or resource is a cross-module
change: search every module for the old name before finishing, because the
consumer that breaks is usually not in the module you edited.

Do not claim success if verification failed or was not run.

## Git Discipline

The point of these rules is that any slice can be undone with one command.
Uncommitted work cannot be, and that is the failure this section exists to
prevent.

### Before starting

- Run `git status --short`. If Rafael has uncommitted changes in a file the
  slice will touch, stop and ask him to commit them first. Work of his and work
  of yours in one file makes `git checkout` unusable for either.
- Implementation work happens on `codex/<topic>`, never directly on `main`. If
  the branch does not exist yet, create it before the first edit.

### While working

- **On a `codex/*` branch, commit each finished slice without being asked.** A
  slice that verifies is a commit, even if the wider task is unfinished. On
  `main`, commit only when Rafael asks.
- Keep commits small and scoped; stage explicit paths, never `git commit -a`.
- `git commit -- <paths>` commits the working tree at those paths and discards
  what is staged there. Never use it after `git rm --cached` or `git add -p`.
  When the index is the point, commit the index with a plain `git commit`.
- Run `git diff --cached --stat` before committing and check the list matches
  what the message promises.
- Do not stage, clean, format, revert or overwrite unrelated user changes.
- Do not include IDE files, build outputs, QA screenshots, generated archives or
  temporary files. A large binary swept in by a wide `git add` is a defect, not
  noise - see the ignore rules for `/qa*`, `/tmp/` and `/bugreport-*.zip`.

### Finishing a slice

- Before the final response, check changed files and the scoped diff.
- Offer a PR rather than merging to `main` yourself. The PR diff is where
  Rafael reviews code he did not write, and it is the only review surface left.
- After Rafael confirms a device QA pass, offer to tag the verified commit
  `device-ok/<yyyy-mm-dd>` and push the tag. Defects here surface on hardware,
  so a known-good build must stay findable.
- A branch that is merged or abandoned gets deleted, locally and on `origin`.
  Keep a superseded line of work as `archive/codex/<original-name>`.

### Stacked PRs

A stacked PR is one whose base is another `codex/*` branch rather than `main`.
It exists so a dependent slice can be reviewed on its own diff while its parent
is still open.

- **Retarget the child to `main` before merging the parent**, as part of
  preparing that merge, not as a step decided afterwards:

  ```
  gh pr edit <child> --base main
  gh pr merge <parent> --merge --delete-branch
  ```

- GitHub does **not** retarget a child when its base branch is deleted - it
  closes the child. A closed PR can be neither reopened nor retargeted once its
  base is gone (`Cannot change the base branch of a closed pull request`), so
  the branch has to be resubmitted under a new number and the old one stays in
  the history as a dead entry. This cost a PR on 2026-09-03 and again on
  2026-09-07; assume nothing else about the behaviour.
- Merging a child that still points at the parent branch merges it **into that
  branch, not into `main`** - quietly, with a green result. Check
  `gh pr view <n> --json baseRefName` before every merge.
- After the parent lands, the child's commit list should shrink to only its own
  commits. If it does not, it was never rebased onto the parent's tip.

## Final Response

Keep the final response concise and useful. Include:

- context files used
- what changed
- files touched
- verification run
- skipped verification and why
- risks or follow-ups
- whether scope stayed clean

For privacy/security work, also state the touched boundary and sensitive data
considered.
