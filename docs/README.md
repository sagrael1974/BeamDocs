# BeamDocs Documentation Index

BeamDocs documentation is organized for progressive disclosure. Start with the
smallest file that can answer the task, then load deeper context only when the
work requires it.

## Authority And Maintenance

`AGENTS.md` is the entry map, not a second rulebook. The owner documents are:

- `BeamDocs_Project_Memory.md` for current cross-cutting product decisions.
- `BeamDocs_App_Flow.md` for production navigation and workflow.
- `BeamDocs_UI_System.md` for reusable UI decisions and design QA.
- `BeamDocs_Security_Privacy_Architecture.md` for privacy/security boundaries.
- `BeamDocs_Development_Rules.md` for engineering rules and verification.
- `BeamDocs_Roadmap.md` for sequencing only.

An explicit `supersedes` decision in an owner document wins. A plan is an
implementation reference until its accepted decision is promoted to an owner
document. `AI_LESSONS.md` contains only short recurring agent-failure patterns;
it must not become a second product or UI specification.

Route documentation updates to the smallest durable source of truth:

- Product/behavior/UX/technical decision: `BeamDocs_Project_Memory.md`.
- Reusable UI-system decision: `BeamDocs_UI_System.md`.
- Security/privacy decision: `BeamDocs_Security_Privacy_Architecture.md`.
- Reusable engineering rule or verification map: `BeamDocs_Development_Rules.md`.
- Workflow/navigation change: `BeamDocs_App_Flow.md`.
- Sequencing or milestone change: `BeamDocs_Roadmap.md`.
- Harness/process/checklist change: `docs/codex/`.
- Detailed implementation history: git history and committed docs, not
  `AGENTS.md`.

## Agent And Harness

- `docs/codex/COLD_START_REVEAL_PLAN.md` - plan zimnego startu: bramka splasha
  do gotowego Start (z miniaturami pierwszego ekranu), prawdziwe `Loading`,
  odsłonięcie w spoczynku, opóźniony statyczny skeleton, animowane logo.
  Pomiar wstępny w sekcji 1, status w sekcji 9.

- `docs/codex/DETAIL_ENTRY_SMOOTHNESS_PLAN.md` - plan płynnego wejścia PDF →
  Detail; kontrakt zachowania, osobny benchmark 350 ms i porównywalny baseline
  slice 0. Status wykonania i wyniki są zapisane w sekcji 6 planu.

- `docs/codex/LUMA_THIRD_PASS_PLAN.md` - plan: wielka pierwsza litera tytułu,
  status bez pigułek, nagłówek dnia z dwóch części, przygaszone miniatury w dark.
  Status: plan 2026-09-30, nic nie wdrożone.

- `docs/codex/LUMA_READABILITY_FOLLOWUP_PLAN.md` - plan czytelności list,
  osobnych liczników Start/Foldery i grafitowej powierzchni dolnej nawigacji.
  Slice'y 0-1 zakończone 2026-09-30: izolowany baseline, kontrakt i wspólny
  badge w skrótach Folderów; pełny gate Kotlin oraz device QA przeszły.
  Slice'y 2-5 oczekują.

- `docs/codex/OCR_NAMING_FOLDER_QUALITY_PLAN.md` - plan jakości nazw i folderów
  z OCR: tytuł → wystawca → typ → brak sugestii, ochrona prywatności
  kandydatów, jedna decyzja folderu w 8 językach, zestawy contract/tuning/holdout
  i metryki. Plan z 2026-09-26; slice'y 0-1 (baseline, harness contract/tuning/holdout)
  wykonane, slice'y 2-8 otwarte.

- `docs/codex/POSTSCAN_INTUITIVE_REVIEW_PLAN.md` - plan przeglądu PostScan:
  zmierzony formularz i pasek Save, wysokość PDF oddająca miejsce formularzowi
  (animacja 220 ms), wartości zapisu oddzielone od karty sugestii, uporządkowany
  arkusz. Plan z 2026-09-25; slice 0 (kontrakt) wykonany, slice'y 1-5 otwarte.

- `docs/codex/LUMA_VISUAL_POLISH_PLAN.md` - plan dopracowania typografii,
  akcji nagłówka i hierarchii dat po porównaniu z Luma; opcjonalna ocena
  neutralnego jasnego tła. Plan z 2026-09-25, bez implementacji i device QA.

- `docs/codex/FIXED_SHELL_PREMIUM_POLISH_PLAN.md` - plan stałych pasków Start,
  pełnoszerokiej nawigacji bez gradientów i etapowego porównania wyglądu listy;
  przygotowany 2026-09-24, implementacja i device QA jeszcze niewykonane.

- `docs/codex/LARGE_PDF_IMPORT_PLAN.md` - large-import allocation diagnosis and
  recovery through the existing session discard confirmation.

- `AGENTS.md` - short agent map and repository entry point.
- `AI_LESSONS.md` - short, expiring lessons from recurring agent failures.
- `docs/codex/PROJECT_HARNESS.md` - Codex-ready local development harness.
- `docs/codex/BEAMDOCS_PRODUCT_ARCHITECTURE_BRIEF.md` - product, privacy,
  Android-only MVP, architecture-risk and review-file briefing.
- `docs/codex/COMMANDS.md` - install, build, test, lint and QA commands.
- `docs/codex/TASK_ROUTING.md` - which owner-document sections to read and
  which checks to run, by task type.
- `docs/codex/GIT_WORKFLOW.md` - branches, commits, PRs, tags and stacked PRs.
- `docs/codex/ACCEPTANCE_CRITERIA.md` - done criteria by change type.
- `docs/codex/REVIEW_CHECKLIST.md` - practical code review checklist.
- `docs/codex/FEEDBACK_LOOPS.md` - reproducible local feedback loops.
- `docs/codex/ANALYSIS_AND_PLANNING.md` - how to analyze code before changing it
  and turn a task into a sliced, verifiable plan (the method behind "plan first").
- `docs/codex/POSTSCAN_SMART_REVIEW_PLAN.md` - implementation plan and record
  for the PostScan Smart Review rework (Slices 1'-8: OCR-before-PostScan,
  stable fingerprints, per-field save outcomes, high-confidence auto-apply,
  single Smart strip, three-decision sheet, shared visibility gate with Detail,
  preview retry). All slices landed and device-verified; F12 measured and kept
  at 720. Closed 2026-07-31.
- `docs/codex/DOCUMENT_OPEN_PERFORMANCE_PLAN.md` - implementation plan for the
  Home -> Detail -> PDF preview open path (Slices 0-7: measurement baseline,
  warmup wiring, duplicate DB read, single page-0 render, render queue cleanup,
  bitmap memory budget, Baseline Profile/macrobenchmark, technical debt).
  Slice 0 done (baseline measured 2026-08-01, 40 ms threshold set); Slice 3 next.
  Raw baseline data in `docs/codex/DOCUMENT_OPEN_baseline_results.csv`.
- `docs/codex/DESIGN_CONSISTENCY_PLAN.md` - implementation target revised
  2026-09-06 after the screenshot/code audit and Rafael's authorization to
  revise navigation. Covers labelled adaptive navigation, readable PostScan/cards,
  shared surfaces, selection, PDF preview, OCR output, signature drawing entry,
  welcome and backup disclosure. §2 maps audit findings to slices; §5 gives
  dependencies and delivery order (slice IDs are not execution order). The
  `d. MMM yyyy` date format and current entitlement model stay; application
  changes, the target board and device validation are not implemented/completed.
- `docs/codex/PDF_LIST_VISUAL_POLISH_PLAN.md` - approved staged contract for
  date-added groups, shared PDF-card presentation and scroll content below the
  floating bottom shell. Stage 0 records the private-safe baseline and synthetic
  fixture matrix; implementation begins with Stage 1.
- `docs/codex/PDF_CARD_COLUMNS_AND_SHELL_FADE_PLAN.md` - follow-up to the PDF-list
  polish after the 2026-09-15 screenshot review: card text in one column (no reserved
  name line, statuses under the folder, favorite as a thumbnail corner badge, menu
  centred on the thumbnail) and a draw-only edge fade where lists scroll under the
  bottom shell. Lists the stage 2-3 decisions it supersedes; stages 1-2 open.
- `docs/codex/FILL_AND_SIGN_LITE_PLAN.md` - approved 2026-10-16: text, date
  and check-mark elements on the in-place signing surface, saved in the one
  signed copy; a signature stays required. Supersedes the 2026-08-04
  single-stamp ceiling; slices 0A-5 not started.
- `docs/codex/DOCUMENT_LIST_POLISH_AND_NAMING_PLAN.md` - approved follow-up for
  list density/scroll polish and safe naming of only new OCR suggestions and
  signed copies. Slice 0 records the baseline, synthetic fixtures and owners.
- `docs/codex/OCR_TEXT_FORMATTING_PLAN.md` - readable recognized text: keeping the
  extracted lines in the stored text, one text for display, selection, copy and
  share, and a conservative reading order built from the geometry the OCR engines
  report. Records what landed and the device QA still open.
- `docs/codex/SELECTION_ACTION_BAR_PLAN.md` - calmer selection bar: `surfaceFloating`
  panel with `Udostępnij · Przenieś · Więcej` and `Usuń` in a `Więcej` sheet.
  Records the code baseline; slice 0 (owner-doc contract) landed, slices 1-3 open.
  Merging PDFs is a separate future plan.
- `docs/design/DESIGN_CONSISTENCY_TARGET_BOARD.md` - synthetic-state visual and
  QA board for the design-consistency slices. It records the approved target,
  component/token annotations and responsive stress frame; it is not a gallery
  of production screenshots.
- `docs/qa/release-qa-matrix.md` - final release QA matrix for light/dark,
  PL/DE, 360dp-class width, 100/150/200% font scale, core workflows and trust
  smoke.

## Product And Architecture

- `BeamDocs_Project_Memory.md` - current product baseline and decisions.
- `ARCHITECTURE.md` - top-level module and dependency map.
- `BeamDocs_Development_Rules.md` - implementation rules and verification map.
- `BeamDocs_Security_Privacy_Architecture.md` - privacy/security source of
  truth.
- `BeamDocs_App_Flow.md` - navigation and workflow source of truth.
- `BeamDocs_UI_System.md` - UI system and layout QA expectations.
- `BeamDocs_Roadmap.md` - sequencing, phases and release priorities.

## Design

- `docs/design/ARCHITECTURE_CLEANUP_PLAN.md` - sliced plan for dispatcher
  ownership, the missing use-case layer, single implementation sites for
  protected rules, module hygiene and the architecture gates.
- `docs/design/BeamDocs_Color_Migration_Slice_0_Inventory.md` - inventory and
  semantic migration map for the Obsidian + Mint + Indigo color migration.
- `docs/design/BeamDocs_Design_Principles.md` - BeamDocs-specific product UI
  principles mapped from general mobile guidance.
- `docs/design/BeamDocs_Design_Tokens.json` - design-token contract mapped to
  `BeamUi`, `BeamColors`, `BeamRadius` and Material 3.
- `docs/design/BeamDocs_Component_Patterns.md` - component and screen patterns
  for document, OCR, privacy, folder, viewer and signing workflows.
- `docs/design/BeamDocs_Foldery_Redesign_V1_Planned_ADR.md` - planned Slice 0
  contract for the Foldery Redesign V1 implementation series.
- `docs/design/BeamDocs_Redesign_Screen_Architect_Gate.md` - Slice 0.5
  screen-architect gate for Home Redesign, Ulubione and Detail preview-first.

## QA

- `docs/qa/release-qa-matrix.md` - repeatable Slice 7 / release QA checklist
  for top-level screens, search, PostScanReview, Detail/OCR, Paywall, Sign,
  Settings, backup and App Lock.
- `docs/qa/pdf-list-visual-polish-fixtures.md` - stable, non-sensitive fixture
  identifiers for PDF-list visual-polish tests and device QA.
- `docs/qa/share-display-name-qa.md` - recipient-side instrumented tests and
  WhatsApp/open-with/print QA for prepared share names (S5).

## Local Artifacts

Generated build outputs, device screenshots, XML dumps, design exports and
temporary QA files are scratch artifacts. Keep them out of commits unless Rafael
explicitly asks to preserve a specific artifact.
