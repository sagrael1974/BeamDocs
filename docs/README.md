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
- Active task status and QA notes: the relevant plan or `docs/qa/`.
- Small fixes: code and a commit only; `AGENTS.md` -> Git Discipline says when
  an agent commits on its own.
- Detailed implementation history: git history and committed docs, not
  `AGENTS.md`.

## Agent And Harness

- `AGENTS.md` - short agent map and repository entry point.
- `AI_LESSONS.md` - short, expiring lessons from recurring agent failures.
- `docs/codex/TASK_ROUTING.md` - which owner-document sections to read and
  which checks to run, by task type.
- `docs/codex/COMMANDS.md` - install, build, test, lint and QA commands, gate
  modes.
- `docs/codex/ANALYSIS_AND_PLANNING.md` - how to analyze code before changing it
  and turn a task into a sliced, verifiable plan (the method behind "plan first").
- `docs/codex/ACCEPTANCE_CRITERIA.md` - done criteria by change type.
- `docs/codex/REVIEW_CHECKLIST.md` - practical code review checklist.
- `docs/codex/PROTECTED_DECISION_REGISTRY.md` - each protected decision's
  owner, the gate that catches a bypass and the test that proves it; gaps
  written as `none`.
- `docs/codex/GIT_WORKFLOW.md` - branches, commits, PRs, tags and stacked PRs.
- `docs/codex/WORKER_BRIEF.md` - coordinator and workers (subagent by default): which
  steps a slice gets by what it changes, brief fields,
  acceptance criteria gate, Codex scope review, look check, independent QA
  agent, slice size, context cap, look evidence, review before PR.
- `docs/codex/AUTOPILOT.md` - scheduled coordinator runs (paused 2026-12-25): queue, state file,
  stop points and push calls to Rafael.
- `docs/codex/SCOPE_REVIEW_PROMPT.md` - the prompt `scripts/scope_review.py`
  sends to Codex for a scope-table review.
- `docs/codex/FEEDBACK_LOOPS.md` - reproducible local feedback loops.
- `docs/codex/PROJECT_HARNESS.md` - local development harness overview.
- `docs/codex/BEAMDOCS_PRODUCT_ARCHITECTURE_BRIEF.md` - historical reviewer
  snapshot from 2026-06-22. Current product and architecture facts live in
  `BeamDocs_Project_Memory.md` and `ARCHITECTURE.md`.

## Implementation Plans

A plan is an implementation reference until its decisions are promoted to an
owner document (see Authority And Maintenance). Plan files stay in
`docs/codex/` after they close, because code comments and owner documents link
to them. Add a new plan at the top of this list with its status, and update the
status here and in the plan header when the plan closes. A closed plan carries
`Closed — not part of the default read path` under its title: read it only for
the history of a decision, never as current rules.

Open:

- `docs/codex/WORK_ORDER_PLAN.md` - work order agreed with Rafael on
  2026-11-26: warm-up, Redesign B (tokens, then screens), page tools UI, ID/passport
  scan, PDF merge, Free/Pro and billing, release. Points to each topic's own plan.
  Short: next steps and open items only.
- `docs/codex/PAGE_TOOLS_PLAN.md` - persistent page rotation and page
  reorder of a saved document as a page layout in the document revision
  (`/Rotate` and page order, source untouched), then an optional CropBox
  crop. P1-P7 decided 2026-11-26; R0 done (target contracts, K3 inventory,
  measurement probes; A065: derived editing base, 150-page limit without
  elements); next R1; no production code yet.
- `docs/codex/FILL_SIGN_UX_POLISH_PLAN.md` - Fill and sign editor polish:
  K2V tool pill, offset frame, multiplicative resize, compact selection bar,
  on-screen size kept while typing (package A), plus the package B spike.
  R0-R4 and R6 done (R6 in #237, 2026-10-25); R0S, R5, R6A, R6B and R7-R10
  are TODO and not scheduled; the package A UX points in section 4b marked P
  await Rafael.

Closed (history only):

- `docs/codex/WORK_ORDER_HISTORY.md` - the work order plan as it stood on
  2026-12-25: PRs, quoted decisions and full descriptions of the open items of
  steps 0-2.
- `docs/codex/LIST_ENTRY_MOTION_PLAN.md` - list arrival at rest, one crossfade
  for every page change, spinner fix. Closed 2026-10-22 (L0-L4 in #230,
  Settings sub-screens in #231).
- `docs/codex/FILL_AND_SIGN_LITE_PLAN.md` - text, date and check-mark elements
  on the in-place signing surface, saved in the one signed copy. Closed
  2026-10-19 (#199); the checks left open are listed in its status.
- `docs/codex/COLD_START_REVEAL_PLAN.md` - splash gate until a ready Start,
  real `Loading`, reveal at rest, delayed static skeleton, animated logo.
  Closed 2026-10-13; follow-up candidates in section 8.
- `docs/codex/DETAIL_ENTRY_SMOOTHNESS_PLAN.md` - smooth PDF -> Detail entry with
  its own 350 ms benchmark. Closed 2026-10-08; slice 3 deferred by Rafael.
  Status and build provenance in section 6.
- `docs/codex/OCR_NAMING_FOLDER_QUALITY_PLAN.md` - OCR name and folder quality:
  title -> issuer -> type -> no suggestion, candidate privacy, one folder
  decision in 8 languages, contract/tuning/holdout sets. Closed 2026-10-05
  with Z1-Z5.
- `docs/codex/LUMA_THIRD_PASS_PLAN.md` - capital first title letter, statuses
  without pills, two-part day heading, dimmed dark thumbnails. S1-S5 merged
  2026-10-01 (#155, #156).
- `docs/codex/LUMA_READABILITY_FOLLOWUP_PLAN.md` - list readability, separate
  Start/Folders counters, graphite bottom navigation. Slices 0-5 done
  2026-09-30; the manual TalkBack pass stays open.
- `docs/codex/POSTSCAN_INTUITIVE_REVIEW_PLAN.md` - measured PostScan form and
  Save bar, PDF height that yields to the form, save values separated from the
  suggestion card, consistent sheet. Slices 0-5 done.
- `docs/codex/LUMA_VISUAL_POLISH_PLAN.md` - typography, header actions and date
  hierarchy after the Luma comparison. Stages 0-4 merged 2026-09-25 (#121);
  stage 5 (neutral light background) deferred.
- `docs/codex/FIXED_SHELL_PREMIUM_POLISH_PLAN.md` - fixed Start bars,
  full-width navigation, landscape rail. Stages 0-6 done 2026-09-24; open
  items in section 17.
- `docs/codex/SELECTION_ACTION_BAR_PLAN.md` - calm `surfaceFloating` selection
  bar with `Udostępnij · Przenieś · Więcej`. Closed with slices 0-3 (#104 and
  the accessibility slice). Merging PDFs is a separate future plan.
- `docs/codex/DOCUMENT_LIST_POLISH_AND_NAMING_PLAN.md` - list density and scroll
  polish, safe naming of new OCR suggestions and signed copies. Closed
  2026-09-17; finding 7 deferred, TalkBack not checked.
- `docs/codex/OCR_TEXT_FORMATTING_PLAN.md` - readable recognized text: stored
  lines, one text for display, selection, copy and share, geometry-based
  reading order. Landed; device QA still open (see the plan).
- `docs/codex/PDF_CARD_COLUMNS_AND_SHELL_FADE_PLAN.md` - card text in one
  column and a draw-only edge fade under the bottom shell. Stages 0-2 done
  2026-09-15.
- `docs/codex/PDF_LIST_VISUAL_POLISH_PLAN.md` - date-added groups, shared
  PDF-card presentation, content below the floating bottom shell. Stages 0-4
  merged 2026-09-15 (#81-#83).
- `docs/codex/DESIGN_CONSISTENCY_PLAN.md` - design-consistency target: labelled
  adaptive navigation, readable PostScan and cards, shared surfaces, selection,
  PDF preview, OCR output, signature drawing entry, welcome, backup disclosure.
  Delivered; the final audit (section 37) lists the open device checks.
  Visual target: `docs/design/DESIGN_CONSISTENCY_TARGET_BOARD.md`.
- `docs/codex/LARGE_PDF_IMPORT_PLAN.md` - large-import allocation diagnosis and
  recovery through the existing session discard confirmation. Done 2026-09-13.
- `docs/codex/SIGNATURE_FLOW_PLAN.md` - signing repair: page choice, page
  limit, drawn signature, overlay without rasterizing, encrypted signature
  store, positioning accessibility. Slices S0-S10 done (table in section 0).
- `docs/codex/POST_SIGN_FLOW_REDESIGN_PLAN.md` - shared "save" verb for
  post-scan actions, no blocking signed-copy dialog. Landed 2026-08-08
  (`8a46d6e3`).
- `docs/codex/DOCUMENT_OPEN_PERFORMANCE_PLAN.md` - Home -> Detail -> PDF preview
  open path. Closed 2026-08-02: slices 0, 1a, 2, 3 and 6 landed, slice 4
  reverted, 1b and 5 skipped. Baseline data in
  `docs/codex/DOCUMENT_OPEN_baseline_results.csv`.
- `docs/codex/DOCUMENT_DECRYPTION_ENVELOPE_PLAN.md` - v2 document envelope
  format. Closed 2026-08-02 (E0-E3).
- `docs/codex/DECRYPTION_STRONGBOX_TICKET.md` - multi-page decryption and
  StrongBox follow-up identified 2026-08-01. Delivered by
  `DOCUMENT_DECRYPTION_ENVELOPE_PLAN.md` (E0-E3).
- `docs/codex/POSTSCAN_SMART_REVIEW_PLAN.md` - PostScan Smart Review rework
  (slices 1'-8). Closed 2026-07-31; F12 measured and kept at 720.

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

Every file in `docs/design/` carries a status line under its title (docs audit
2026-10-21). On any conflict the owner documents above win.

Current reference:

- `docs/design/DESIGN_CONSISTENCY_TARGET_BOARD.md` - approved visual target and QA
  states; delivery in `docs/codex/DESIGN_CONSISTENCY_PLAN.md`.
- `docs/design/BeamDocs_Icon_System.md` - `BeamIcons` geometry and ownership.
- `docs/design/BeamDocs_Design_Tokens.json` - design-token contract mapped to
  `BeamUi`, `BeamColors`, `BeamRadius` and Material 3.
- `docs/design/BeamDocs_Designer_Token_Palette.md` - token review pack for designers.
- `docs/design/BeamDocs_Design_Principles.md`, `docs/design/BeamDocs_Component_Patterns.md` -
  draft principles and patterns; `BeamDocs_UI_System.md` wins.
- `docs/design/UX_AUDIT_FOLLOWUP_PLAN.md` - UX audit items, status checked 2026-10-09/15.
- `docs/design/ARCHITECTURE_REVISION_FOLLOW_UPS.md` - named architecture backlog.
- `docs/design/MONETIZATION_REDESIGN_PLAN.md` - proposed, not implemented; Rafael is
  preparing a new Free/Pro plan.

Historical (closed, implemented or superseded; kept for reasoning and history):

- Architecture: `docs/design/ARCHITECTURE_CLEANUP_PLAN.md`,
  `docs/design/ARCHITECTURE_REVISION_PLAN.md`, `docs/design/ARCHITECTURE_REVISION_CLOSURE.md`.
- Design-system cleanup: `docs/design/DESIGN_SYSTEM_REVIEW.md`,
  `docs/design/SECTION_NORM_AUDIT.md`, `docs/design/DESIGN_CLEANUP_IMPLEMENTATION_PLAN.md`,
  `docs/design/UI_STRUCTURE_REFACTOR_PLAN.md`, `docs/design/VISUAL_NORM_ROLLOUT_PLAN.md`,
  `docs/design/BeamDocs_Design_System_Drift_Audit.md`.
- Palette and light mode: `docs/design/BeamDocs_Color_Migration_Slice_0_Inventory.md`,
  `docs/design/BeamDocs_Light_Mode_Slice_0_Baseline.md`,
  `docs/design/BeamDocs_Light_Mode_Slice_8_Release_Notes.md`.
- Screens: `docs/design/BeamDocs_Redesign_Screen_Architect_Gate.md`,
  `docs/design/FOLDERS_REDESIGN_PLAN.md`, `docs/design/SETTINGS_IA_PLAN.md`,
  `docs/design/BACKUP_BEAMDOCS_PLAN.md`.
- Superseded, do not implement: `docs/design/BeamDocs_Foldery_Redesign_V1_Planned_ADR.md`,
  `docs/design/BeamDocs_Viewer_Overlay_Chrome_Plan.md`.
- Mockup prompts (pre-redesign UI, not specifications): `docs/design/MOCKUP_PROMPT.md`,
  `docs/design/MOCKUP_PROMPT_DETAIL.md`, `docs/design/MOCKUP_PROMPT_HOME.md`.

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
