# Codex Task Routing

Use this file to choose the smallest useful context and verification set.

## Owner Documents And When To Read Them

Read sections, not whole files. The owner documents are long; the headings
below are their `##` sections.

- `AI_LESSONS.md` - short agent failure patterns. Read for implementation,
  debugging, review or planning work; skip for a small docs-only task.
- `BeamDocs_Project_Memory.md` - product baseline and current decisions.
  Required before product, architecture, UI or code work, in this shape:
  - always: `Product Baseline` up to `Current product decisions:` (core
    promise and main loop);
  - `Current product decisions:` is a long list split into `###`
    subsections; read only the ones for the area: `Cross-cutting rules`
    (always), `Shell and navigation`, `Launch, startup and performance`,
    `Scan, import and PostScan`, `Start, document list and search`,
    `Document Detail, viewer and share`, `Foldery`, `Smart Naming, OCR and
    Smart Organization`, `Signing`, `Reminders and due dates`, `Settings and
    onboarding`, `Visual system, dialogs and design`, `Privacy, security and
    storage`, `Backup and restore`, `Billing and Free vs Pro`. Entries inside a
    subsection keep their original order, so "the entry above/below" still
    points at its neighbour;
  - then only the sections for the area: `Design Baseline` and
    `Current Screens` (UI), `Free vs Pro` (billing), `OCR And Smart
    Organization` (OCR/Smart), `Localization`, `Architecture And Code Style`
    (architecture), `Device QA`, `Open Follow-Ups` (planning).
- `BeamDocs_Development_Rules.md` - required before any change to Kotlin,
  Compose or data code, regardless of task size. Always read `Core
  Principles`, `Repo Hygiene` and `Verification Map`; then the sections for
  the touched area (Compose, ViewModel, Room, WorkManager, OCR, PDF/export,
  backup, App Lock, billing, dependencies, localization).
- `BeamDocs_Security_Privacy_Architecture.md` - when touching storage, OCR,
  Smart metadata, logging, diagnostics, permissions, URI handling,
  FileProvider, export/share, backup/restore, encryption, migration, App Lock,
  external SDKs or release Data Safety.
- `BeamDocs_App_Flow.md` - when touching navigation, scan/import/save, document
  detail, signatures, onboarding, settings, permissions, billing, account/sync,
  OCR workflow or other critical behavior.
- `BeamDocs_UI_System.md` - for UI design, spacing, typography, shared
  components, accessibility, large-font behavior, motion, screenshot QA,
  redesign or token cleanup.
- `BeamDocs_Roadmap.md` - only for planning, sequencing, milestones, phase
  decisions or task prioritization.
- `docs/codex/GIT_WORKFLOW.md` - before committing, opening or merging a PR,
  tagging, deleting a branch or working with stacked PRs.
- `docs/codex/ANALYSIS_AND_PLANNING.md` - scoped code analysis before every
  implementation; the planning method for "plan first" tasks.
- `docs/codex/ACCEPTANCE_CRITERIA.md` - before calling any behavior change
  done: always `Process Completeness` and `Behavioral Evidence`, then the
  section for the change type.
- `docs/codex/REVIEW_CHECKLIST.md` - self-review before reporting a code slice
  done, and every PR review.

Implementation plans are not on this list. Read an open plan (`docs/README.md`
-> Implementation Plans) only when the task belongs to it. A plan marked
`Closed — not part of the default read path` is history: read it only to trace
why a decision was made.

## Documentation Only

Read:

- `AGENTS.md`
- affected docs
- `docs/README.md`

Verify:

- `git diff --check`
- inspect scoped docs diff

## Kotlin / Compose Implementation

Read:

- `BeamDocs_Project_Memory.md` (sections, see above)
- `BeamDocs_Development_Rules.md` (sections, see above)
- feature-specific source files
- callers, consumers and test doubles of any contract you change
- `BeamDocs_UI_System.md` for UI/layout changes
- `BeamDocs_App_Flow.md` for workflow/navigation changes

Verify:

- `ACCEPTANCE_CRITERIA.md` -> `Process Completeness` and `Behavioral
  Evidence` for behavior changes
- `REVIEW_CHECKLIST.md` self-review of the scoped diff
- targeted unit tests when logic changes
- `:app:compileDebugKotlin` while working
- the tests of the slice's size (`WORKER_BRIEF.md` -> Test Size); medium and
  large run `codex_check.ps1 -Mode kotlin` before calling the slice done or
  opening a PR (see `docs/codex/COMMANDS.md`)
- `git diff --check`
- screenshot/device QA when layout-sensitive

## Architecture Or Module Boundary

Read:

- `ARCHITECTURE.md`
- `BeamDocs_Development_Rules.md`
- relevant Gradle files and tests

Verify:

- `ModuleDependencyDirectionTest`
- affected module tests
- `:app:compileDebugKotlin`
- `git diff --check`

## Privacy / Security

Read:

- `BeamDocs_Security_Privacy_Architecture.md`
- `BeamDocs_Development_Rules.md`
- `BeamDocs_Project_Memory.md`
- `BeamDocs_App_Flow.md` if user workflow is touched

Verify:

- targeted privacy/security tests
- leak/static checks where practical
- failure/rollback tests for storage, backup, restore or crypto
- `:app:compileDebugKotlin`
- `git diff --check`

Final response must include a privacy/security note.

## OCR / Smart Organization

Read:

- `BeamDocs_Project_Memory.md`
- `BeamDocs_Development_Rules.md`
- privacy architecture if OCR text, artifacts, logging or diagnostics are
  touched

Verify:

- targeted OCR/Smart domain tests
- corpus/benchmark tests when classifier behavior changes
- privacy-safe logging review
- compile and diff check

## Backup / Restore / Storage

Read:

- `BeamDocs_Security_Privacy_Architecture.md`
- `BeamDocs_Development_Rules.md`
- `BeamDocs_App_Flow.md` if UI/workflow changes

Verify:

- wrong password, tamper, corruption, interruption or no-partial-commit tests
  where relevant
- storage/FileProvider tests for export/share/open changes
- compile and diff check

## Billing / Pro / Release

Read:

- `BeamDocs_Project_Memory.md`
- `BeamDocs_Development_Rules.md`
- `BeamDocs_Security_Privacy_Architecture.md`

Verify:

- release entitlement boundary tests
- dependency/asset checks for debug-only model/runtime assets
- release build or scoped release check when practical
- compile and diff check

## UI Design / Token Cleanup

Read:

- `BeamDocs_UI_System.md`
- `BeamDocs_Project_Memory.md`
- relevant feature source
- v3 mockups only when the task explicitly asks for redesign/matching

For visual/product UI work, use the relevant design skill or design plugin
before implementation when the task involves a new screen, redesign,
multi-state flow, mockup, visual direction, product UX critique or substantial
component system change. Use `BeamDocs_UI_System.md` together with that design
context.

For small mechanical UI fixes, token cleanup, text overflow fixes or narrowly
scoped accessibility repairs, the existing UI system and local code context are
enough unless Rafael explicitly asks for design exploration.

Verify:

- compile
- screenshot/device QA when practical
- `WORKER_BRIEF.md` -> Look Check and Look Evidence when text/layout is touched
- diff check

Keep token cleanup slices narrow. Do not mix with behavior, navigation, billing,
storage, OCR or signature changes unless explicitly scoped.
