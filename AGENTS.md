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

## Read Order

For every BeamDocs task, start here and then use progressive disclosure:

0. `AI_LESSONS.md`
   Reusable lessons from Rafael's corrections and agent mistakes. Read this
   first when it exists, and update it before continuing whenever Rafael
   corrects a repeated mistake or the agent discovers one.
1. `BeamDocs_Project_Memory.md`
   Current product baseline, recent decisions, verification commands and open
   follow-ups. This is mandatory before product, architecture, UI or code work.
2. `BeamDocs_Development_Rules.md`
   Kotlin, Compose, Room, WorkManager, OCR, PDF/export/share, backup/restore,
   billing, privacy and verification rules.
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

- Product direction and current baseline: `BeamDocs_Project_Memory.md`.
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

Never add cloud OCR, cloud PDF processing, document uploads, required accounts,
tracking SDKs, broad storage permissions or logs containing raw OCR, document
titles, entity values, folder names, file paths, SAF URIs, signatures or backup
passwords unless Rafael explicitly approves a product direction change.

## Default Task Protocol

For implementation tasks:

1. Read `AI_LESSONS.md` if it exists, then read the required task context.
2. If Rafael corrects you, or you catch a repeated mistake, add one concise,
   reusable rule to `AI_LESSONS.md` before continuing.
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

Minimum default after meaningful Android code changes:

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"; $env:ANDROID_SDK_ROOT=$env:ANDROID_HOME; .\gradlew.bat :app:compileDebugKotlin --console=plain
git diff --check
```

When logic changes or tests are affected, run the relevant unit tests. Privacy
and security slices must include targeted leak/failure checks where practical.
UI layout changes should include screenshot/device QA when practical, especially
for Polish/German and 150%/200% font scale.

Do not claim success if verification failed or was not run.

## Git Discipline

- Do not stage, clean, format, revert or overwrite unrelated user changes.
- Commit only when Rafael asks.
- Keep commits small and scoped.
- Do not include IDE files, build outputs, QA screenshots, generated archives or
  temporary files unless explicitly requested.
- Before final response, check changed files and scoped diff.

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
