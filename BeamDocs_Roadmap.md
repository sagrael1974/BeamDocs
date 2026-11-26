# BeamDocs Roadmap

Last updated: 2026-10-21

This roadmap captures the current product direction after the Document
Intelligence V3/V3.1 work. Keep `BeamDocs_Project_Memory.md` as the full
project context; use this file as the practical sequencing guide.

## Status - 2026-10-21

Most sections below were written in May-June 2026 and are kept as history;
each carries a dated status line where it no longer describes open work.
Completed May-June sections were condensed on 2026-10-21; the full earlier
text is in `git show b8143d3f:BeamDocs_Roadmap.md`.

- Plan status (open/closed, with dates and PRs) is owned by `docs/README.md`
  -> Plans; do not duplicate it here.
- Fill and Sign: the revision sequence below is closed (R0-R3 in #198, R4-R5
  in #199, 2026-10-19), followed by editor pinch zoom (#200) and a cleanup
  (#201). Open: TalkBack on the editor and the LIMIT check.
- Release boundary: CI, shrinker and release signing landed in #29
  (2026-09-03); the minified build passed a full device chain with a
  throwaway key the same day. BeamDocs has never shipped.
- Billing and Free/Pro limits: Rafael is writing a new Free/Pro plan. Until it
  lands, the Free/Pro copy and P5 below are not current targets; do not act on
  them.
- The release order is still the Near-Term Recommended Sequence at the end of
  this file.
- 2026-11-26: the order of the next feature and design work (Redesign B, page
  tools, ID/passport scan, PDF merge, then Free/Pro and billing, then release)
  is `docs/codex/WORK_ORDER_PLAN.md`. Redesign B is no longer paused.

## 2026-10-18 Fill and Sign revision sequence

Status 2026-10-19: closed. R0-R3 merged in #198, R4-R5 in #199; R5 passed on
device (`device-ok/2026-10-19-fill-sign-r5`). Open checks:
`docs/codex/FILL_AND_SIGN_LITE_PLAN.md` status.

R0 records the revised contract in the owner documents; no Android behavior is
changed by R0. **Supersedes** the new-copy-only direction in candidate 5 below.
The existing Lite renderer/placement/save implementation is retained.

1. R0: owner decisions, original-preview flow, keyboard panel and backup
   compatibility (documentation slice).
2. R1: encrypted editable revision ownership, migration and one PDF selection
   owner with its PSI gate; no public activation.
3. R2: atomic save/load revisions, stable ID/count and failure recovery.
4. R3: complete backup/restore/deletion/reader lifecycle; v3 archive with
   required workspace v2, backwards reading of legacy v1/v2 archives.
5. R4: optional-signature editor, keyboard-adjacent input and original preview.
6. R5: integrated device QA, external PDF readers and restore/edit verification.

R1-R3 must pass before activating R4. Each Android slice needs the full Kotlin
gate; UI also needs the UI gate and device QA. Exact scope/status and reference:
`docs/codex/FILL_AND_SIGN_LITE_PLAN.md`. R0 is not proof of runtime completion.

## Status Snapshot - 2026-06-14 (historical)

Condensed 2026-10-21; the full snapshot with its commit list is in
`git show b8143d3f:BeamDocs_Roadmap.md`. What still applies:

- Document Intelligence V4.0 is complete; major DI expansion is frozen, except
  for the approved 2026-08-19 Smart Naming + Smart Organization Quality Pass
  (slices 0-7). That pass is a finite quality/hardening scope and may not add
  cloud processing, automatic user-visible organization, or silent renaming of
  existing documents. Further DI work needs a new explicit product decision.
- Free users can search saved OCR text after recognition finishes; Pro is not
  positioned around basic OCR search.
- P0b token cleanup stays incremental: clean only files the current slice
  touches.
- Scan quality toggle is a future product slice. The internal
  `ScanProcessingMode.HIGH_QUALITY` can run Auto Clean and A4 rasterization;
  production scanning stays `FAST` so PostScanReview opens quickly. A later
  slice decides the UX copy and placement without changing import semantics.
- OCR v1 Foundation slices 00-10 are done: `DocumentOcrArtifact` is the OCR
  layout source of truth and `documents.extractedText` a derived snapshot;
  source triage, page quality scoring, derived entities, structural
  segmentation, Smart weighting and the corpus regression gate are in place.
- QA sequencing (2026-06-02): full screenshot/device/accessibility QA belongs
  to the final pre-release pass; feature work runs focused smoke checks plus
  compile/unit verification.

## Privacy-First Trust Layer Program - 2026-06-13

Goal: make the local-first privacy promise technically enforceable before
release-scale hardening. This is an architecture program, not a redesign and not
a product-scope expansion.

Source documents:
- `BeamDocs_Security_Privacy_Architecture.md` owns the threat model, sensitive
  data boundaries, trust-layer sequence, backup/encryption/App Lock constraints
  and security release gates.
- `BeamDocs_Development_Rules.md` owns daily implementation rules and
  verification expectations.
- `AGENTS.md` owns agent workflow, scope discipline and when to read each
  source of truth.

Sequencing rules:
- Keep each slice small, reviewable and compiling.
- Do not combine backup encryption, local storage encryption, existing-data
  migration and App Lock in one PR.
- Preserve current BeamDocs behavior unless a slice explicitly changes it.
- Current plaintext folder backup remains compatibility-oriented; do not expand
  or market it as secure backup.
- Target secure backup format is `.bdbak`.
- Default restore mode remains merge-as-new. Replace-all restore is out of
  scope unless Rafael explicitly approves it.

Slices (all done; per-slice detail and verification lists are in
`git show b8143d3f:BeamDocs_Roadmap.md`):

| Slice | Delivered |
| --- | --- |
| 01 Privacy Baseline | No Firebase/Crashlytics SDK, no `INTERNET` need, `allowBackup=false`, no-op analytics; ML Kit is the only accepted source of Firebase/DataTransport transitives. |
| 02 Privacy Types And Logger | `PrivacyLogger`, `PrivacyMetadata`, `PrivacySafeString`, `SafeErrorCode`, `DocumentRef`; no raw `Exception.message` in UI/logs. |
| 03 Operational URI Boundary | `OperationalUri`/`RedactedUri`; SAF URIs only at operation boundaries, never in nav args, `SavedStateHandle`, Room, DataStore, logs or UI strings. |
| 04 SAF Export And FileProvider | Private FileProvider with PDF-only roots, read-only grants, `ShareManager` root checks, SAF export to an `OperationalUri`. |
| 05 SecureDocumentStore | One gateway for PDF, thumbnail and OCR artifact reads/writes; no new raw public paths in Room. |
| 06 Keystore Envelope Encryption | Per-file DEK under an Android Keystore key for new documents (`DocumentEnvelopeCipher`, `EncryptedSecureDocumentStore`). |
| 07-10 `.bdbak` backup | Format skeleton, encrypted create (PBKDF2-HMAC-SHA256, AES-256-GCM, per-entry nonce), staged restore that leaves data unchanged on wrong password/tamper, merge-as-new commit. |
| 11 / 11b Storage migration, cache cleanup | Existing PDFs/thumbnails migrated with a crash-resume journal; readable caches cleared on background/App Lock lock. |
| 12 SecurityGate / App Lock | BiometricPrompt/device credential, no custom PIN, `FLAG_SECURE` on sensitive screens; closed 2026-06-14 after A065 QA. |

Verification baseline for every slice:
- `git diff --check`.
- `.\gradlew.bat :app:compileDebugKotlin --console=plain`, unless the slice is
  documentation-only.
- Targeted unit/config/manifest/storage tests where the slice changes logic.
- Leak checks for raw URI/path/password/OCR/entity values where practical.
- Failure/rollback tests for crypto, backup, restore and migration slices.

## Architecture Hardening Stage 2 - 2026-06-15

Status: closed. Stage 2 followed the post-modularization hardening plan and
ended with documentation plus the full test/compile gate.

Completed baseline:
- Privacy static tests discover current module source roots and report module,
  relative file and named pattern.
- Scan/import PDF callbacks cross the privacy boundary through
  `OperationalUri`; `ScanViewModel` does not expose raw picker `Uri` inputs.
- Settings, signatures and backup feature UI depend on core/domain contracts,
  while DataStore, SAF, `.bdbak`, restore staging and PDF signing
  implementations stay in `:data:*`.
- `ModuleDependencyDirectionTest` has no accepted production exceptions and
  blocks feature-to-data dependencies/imports plus non-JVM-pure domain imports.
- App-shell navigation structure is split into app-level destination and shell
  component files while `NavHost`, route wiring, launchers, bottom shell/FAB and
  protected flows remain in `:app`.

Follow-ups outside Stage 2:
- Split remaining oversized Compose screens only through dedicated product-area
  slices.
- Run release-hardening checks for fake Pro entitlement removal, `.bdbak`
  backup/restore smoke, App Lock resume behavior and final Data Safety review.
- Do not add new architecture-gate exceptions without a specific decision,
  documented rationale and a small removal plan.

## Architecture Hardening Stage 3 - Enforced Boundaries And Use-Case Ownership

Status: implemented. Stage 3 is now the current architecture boundary baseline,
not upcoming work.

Completed baseline:
- Release-safe billing uses `ProAccessManager`; production callers can request
  upgrade flow but cannot manually mutate Pro state.
- Regression gates cover production source sets, feature presentation
  boundaries, fake entitlement bypasses, feature-to-data imports and JVM-pure
  domain modules.
- Scan/import staging orchestration sits behind `CreatePendingScanSessionUseCase`;
  quota/eligibility is enforced at the use-case boundary. (The earlier
  `CommitScannedDocumentUseCase` was superseded by the `PendingScanSession`
  model and deleted once it was found to be unreachable.)
- Signing uses focused session/save/select use cases instead of ViewModel-owned
  signing orchestration.
- Settings state ownership is split by area, and backup platform/data ownership
  moved behind `:data:backup`.
- Remaining allowlisted package or screen-size cleanup is follow-up work and
  should not be treated as a reason to redo Stage 3.

## Pre-RC Release-First Plan

Status: planned next execution sequence. This replaces the earlier idea of
running large UI refactors before release blockers. Release gates come first;
behavior-preserving UI refactors are optional maintenance before RC.

Permanent rule:
- Each slice starts with context + `git status --short`, keeps unrelated changes
  untouched, implements narrowly, runs targeted verification, inspects scoped
  diff, commits only real slice changes and pushes the branch when requested.

Slices:
- [ ] Slice 0 - Baseline and scope cleanup
  - Confirm Stage 3 is the current baseline.
  - Remove only local untracked build/QA scratch artifacts if they appear.
  - Run `git diff --check` and review status before any commit.
- [ ] Slice 1 - Billing and Pro boundary verification
  - Verify release has no fake Pro bypass, hidden purchase toggle, hardcoded Pro
    entitlement or manual Pro mutation.
  - Keep `ProAccessManager` as the boundary; until BillingClient exists, release
    upgrade remains fail-closed / billing unavailable.
  - Run `ReleaseBillingBoundaryTest`, entitlement checks in
    `ModuleDependencyDirectionTest`, compile and release assemble/check when the
    environment allows.
- [ ] Slice 2 - Privacy and trust release gate
  - Verify `SecureDocumentStore`, encrypted storage, `.bdbak`, staged restore,
    App Lock, secure-window/background gate and cache cleanup still hold.
  - Run privacy baseline/logging/FileProvider/storage/backup/App Lock tests and
    focused backup/restore smoke for wrong password, tamper and merge-as-new.
- [ ] Slice 3 - OCR/Smart and release asset gate
  - Verify OCR/Smart remain local, release excludes debug-only LiteRT/model
    assets, and shadow model output does not affect final user-visible
    decisions.
  - Run corpus gate, release asset/source-set inspection, compile/release check
    and a real-phone OCR smoke when available.
- [ ] Slice 4 - Main workflow release smoke
  - Smoke scan/import -> PostScanReview -> save/discard, Detail open/share/sign,
    Folders search/unfiled/pinned, Due dates, Settings backup/restore/App Lock
    and Paywall/Pro boundary.
  - Commit only release-blocking fixes found by the smoke.
- [ ] Slice 5 - Optional Settings screen refactor
  - Behavior-preserving extraction only; no route, copy, backup/restore, App
    Lock, state model or contract changes.
- [ ] Slice 6 - Optional PostScanReview screen refactor
  - Behavior-preserving extraction only; preserve sticky Save, OCR background
    behavior, discard cleanup, quota and pending-vs-committed semantics.
- [ ] Slice 7 - Optional FolderHub refactor
  - Behavior-preserving extraction only; preserve `FolderHubUiMapper`, `Unfiled`
    first/system behavior, counts, folder actions and metadata semantics.
- [ ] Slice 8 - Optional SignDocument screen refactor
  - Behavior-preserving extraction only; preserve Pro gate, signature repository,
    signed-copy storage and original-unchanged semantics.
- [ ] Slice 9 - Cross-screen Material and accessibility audit
  - Check back behavior, sheet/dialog dismiss, destructive confirmations, focus
    order, content descriptions, 48dp touch targets, PL/DE/EN and 150%/200%
    font scale without visual redesign.
- [ ] Slice 10 - Final release QA / RC gate
  - Run full smoke, relevant tests, release assemble/check, `git diff --check`
    and final scoped status review.
  - Fix only release-blocking regressions before creating a release candidate.

History (condensed 2026-10-21): the 2026-05-24..06 design, OCR/Smart and
audit checkpoints that stood here, including fixture-by-fixture notes and
Notion links, are in `git show b8143d3f:BeamDocs_Roadmap.md`. What still applies from them:

- Release blockers: no fake billing/Pro path in release builds (billing waits
  for the Free/Pro replan, see Status at the top), pending-vs-committed
  scan/import semantics covered by QA, large-PDF guards for import, OCR and
  signing, release builds without debug-only LiteRT/model assets, and the final
  Error States Map plus P6 QA shortly before deployment.
- OCR and recognition quality is a product commitment because Smart
  Organization is advertised. Recognition follows the document language,
  independent of the app locale.
- The Smart benchmark is manifest-driven
  (`document_intelligence_manifest.csv`, redacted fixtures only). Real-scan
  fixtures come through `scripts/export_ocr_qa_from_device.ps1`, whose
  redaction is covered by `scripts/test_export_ocr_qa_from_db.py`. Add a
  fixture only when a scan exposes a concrete recognition bug.

## Current Principle

BeamDocs should become a polished, local-first document desk:

- scan/import quickly
- organize privately on-device
- suggest names and folders without pretending to be perfect
- learn from explicit user choices
- make Pro feel useful through speed, scale, signatures, Smart Organization and
  privacy-focused workflows

## Phase 1 - Document Intelligence V4.0 - Done

Status: implemented and verified; history (full section in `git show b8143d3f:BeamDocs_Roadmap.md`).

Local Correction Memory learns folder suggestions from explicit user actions
only, keyed by `analysisType + normalizedIssuer` (table
`document_correction_preferences`, `MIGRATION_8_9`; title key fixed to
`__NONE__`). Writes need `MIN_WRITE_CONFIDENCE = 0.4f`, suggestions
`MIN_SUGGESTION_COUNT = 2`; `OTHER`, empty issuers, low confidence and bulk
moves are skipped. It is silent in the UI. Suggestion order:

```text
Correction Memory: analysisType + normalizedIssuer
-> existing category folder preference
-> category alias/default folder
-> no folder
```

## Phase 2 - Freeze Document Intelligence - Active

Goal: stop expanding DI after V4.0 and avoid getting trapped in endless edge
case work.

Allowed after freeze:
- Fix clear regressions.
- Add bad OCR cases as fixtures when they expose a real bug.
- Tune obvious weights if a fixture proves the issue.
- Improve OCR input quality, status consistency, confidence gates and UX copy
  when they make existing Smart Organization promises more trustworthy.

Not planned immediately:
- Title memory.
- Negative feedback.
- Local ML classifier.
- Local LLM.
- Broad fuzzy matching as a new classifier strategy. Narrow deterministic OCR
  confusion variants are allowed only when backed by fixtures.
- FTS.
- User-facing evidence/debug UI.

Reason:
- After V4.0, the foundation is strong enough:
  - scoring engine
  - evidence/debug logs
  - real fixtures
  - medical/bank/housing support
  - category folder preferences
  - issuer-based correction memory
- The app now needs product polish and broader workflow quality.

## OCR Quality Pass - 2026-05 (historical)

Status 2026-10-21: history. Later OCR work ran through
`docs/codex/OCR_TEXT_FORMATTING_PLAN.md` and
`docs/codex/OCR_NAMING_FOLDER_QUALITY_PLAN.md` (closed 2026-10-05), which took
over its open items (naming-policy polish, PostScan/Detail QA).

Product principle (still valid): if BeamDocs advertises OCR, Smart names,
categories and folders, the app must either recognize documents well or
communicate uncertainty honestly. Basic OCR stays useful for Free users; Smart
automation must not look magical when confidence is weak.

Delivered in this pass (2026-05, condensed; the 22-step log is in `git show b8143d3f:BeamDocs_Roadmap.md`):
`OcrRenderPolicy` bitmap sizing, `OcrImagePreprocessor`, the pure
`OcrWorkProcessor`, consistent OCR status/analysis writes, document `Flow`
observation instead of polling, the sanitized `OcrFlowObserver`, ML Kit
block/line layout in `OcrDocumentText`, layout-aware issuer/date ranking in
`DocumentEntityExtractor`, German OCR-confused IBAN detection, the redacted QA
exporter, and a first PostScan/Detail Smart copy polish.

## Smart Recognition V1 - Foundation Implemented, Model Later

Source: Rafael review plus multi-agent architecture review on 2026-05-26.
Track execution in Notion under `Smart Recognition V1: lokalna hybrydowa
architektura OCR/AI`.

Principles:
- Do not add a local model before the quality harness exists. First make
  current recognition measurable through a manifest-driven fixture benchmark.
- Do not replace rules with ML. V1 should be a local hybrid:
  ML Kit OCR -> structured text -> rule/candidate signals -> fusion/confidence
  -> naming/folder suggestion. A small TFLite/LiteRT model may only add a
  helper type-classification signal.
- Preserve privacy: no cloud, no upload of OCR/PDF text, no raw user data in
  committed fixtures without explicit consent and redaction.

Status (implementation order condensed 2026-10-21; full list in `git show b8143d3f:BeamDocs_Roadmap.md`):
- Done: the manifest benchmark, shared `RecognitionThresholds` (`<0.40`
  hidden, `0.40-0.69` possible, `>=0.70` detected), `DocumentNamingPolicy`,
  `OcrDocumentText`, `DocumentCandidateExtractor` (partly),
  `DocumentUnderstandingEngine`, the shadow model boundary
  (`DocumentTypeModelClassifier`, NoOp by default), quality gates, latency
  reporting with a p95 gate, and the real redacted fixture pack.
- Open: a small local TFLite/LiteRT document-type classifier at
  `models/document_type_v1.tflite`, kept in shadow mode until the benchmark
  proves an improvement; only then fusion scoring and an internal
  `hybridEnabled` rollout. Release stays NoOp without model assets.

Initial quality gates:
- Approved fixtures pass 100%.
- Negative/OTHER fixtures produce zero confident Smart suggestions above 0.40.
- PL/DE/EN each have at least one approved fixture.
- Suggested names do not contain manifest `must_not_contain` tokens.
- Smart-only analyzer latency stays fast enough for background OCR work.

## Full App Audit Backlog - 2026-05-24

Status 2026-10-21: not re-audited as a whole. Landed since: pending scan
sessions (`PendingScanSession`), encrypted local storage, FileProvider
narrowing and `.bdbak` backup (Privacy-First Trust Layer slices above), Room
migration tests, and `docs/codex/LARGE_PDF_IMPORT_PLAN.md` (2026-09-13).
Billing stays open behind the Free/Pro replan.

Source: Rafael request and multi-agent audit on 2026-05-24. Track execution in
Notion under the Polish audit cards.

P0 release / correctness scope:
- Real billing must replace release-facing fake entitlement paths. Hidden Pro
  toggles and fake purchase success may exist only in debug/internal builds.
- Scan/import review now uses a pending document contract: the technical file
  and hidden DB row can exist before Save, but library visibility and scan quota
  are committed only when the user saves from PostScanReview.
- Large PDF paths need page/size/memory limits and recovery before OCR/signature
  work can be considered production-safe.
  First guard slice implemented on 2026-05-25: copied PDFs are validated before
  thumbnail/DB/OCR work, unreadable/empty/oversized PDFs get explicit localized
  errors, import/OCR/signing are capped at 30 pages, and signing renders pages
  at a bounded width to reduce bitmap memory pressure. Remaining work:
  progress/cancel UX and real large-PDF benchmark fixtures.

P1 architecture, security and UX scope:
- Validate imported PDFs before copying/processing, including corrupted,
  encrypted, 0-page, unknown-length and huge files.
- Sanitize diagnostics and logs so BeamDocs never leaks document content, OCR
  text, suggested names, paths or user file names through crash/log tooling.
- Decide the encrypted-at-rest policy for PDFs, OCR text, Room metadata and
  saved signatures; align privacy/paywall copy with the actual implementation.
- Add an `OcrScheduler`/use-case boundary, make Detail/PostScan observe document
  Flow updates, and move the current thumbnail self-healing/duplicate repair
  out of `getDocuments()` into an explicit background maintenance path once the
  immediate QA bug is safely covered.
- Split very large Compose files only along real feature/component boundaries.
- Finish UI quality follow-ups: PostScan/Detail action hierarchy, v3/v5 token
  reconciliation, Signature redesign, and PL/DE/font-scale resilience.
- Add instrumented smoke tests for the main app loop and Pro gates.

P2 hardening scope:
- Room schema export and migration tests.
- Unified error model across repositories/use cases/ViewModels.
- FileProvider narrowing, backup/data-extraction defense-in-depth, release
  manifest/dependency audit and Home recent-documents ordering guard.

## Phase 3 - Premium UI/UX Refactoring

Goal: transform BeamDocs into a professional, fast document hub:

```text
Scan quickly -> save smartly -> find later
```

Product direction:
- Do not add major new features first.
- Build a stronger document-centered home experience.
- Make search, quick filters, folders and document status visible and fast.
- Keep the main action obvious: scanning/adding documents.
- Treat privacy and Pro as product value, not text-heavy side areas.

Design contract:
- Use `BeamUi` tokens before adding local dimensions.
- `BeamUi.minTouchTarget` (48dp) is mandatory for every `.clickable` icon-only
  control — wrap small icons in a `Box(Modifier.size(minTouchTarget))`, do not
  make 14–22dp icons directly clickable.
- Do not introduce a new color palette during the first pass.
- Avoid layout decisions based on localized UI strings.
- Keep icon-only actions accessible with meaningful content descriptions.
- Empty and populated states should feel like variants of the same document hub,
  not separate products.

History: the 2026-05-19..05-25 Home quick-action, Home polish and design-audit
checkpoints (bottom dock with Scan only, no bottom navigation, v5 canvas
target) are superseded by the 2026-09 fixed shell and the current
`BeamDocs_UI_System.md`; full text in `git show b8143d3f:BeamDocs_Roadmap.md`.

### P0-P4 - Completed or Superseded (condensed 2026-10-21)

Full sections, audit tables and commit references: `git show b8143d3f:BeamDocs_Roadmap.md`.

- P0 Design System & Tokens - completed (`dc68d43`, `64abc4e`). Use `BeamUi`
  spacing/icon tokens, `BeamUi.minTouchTarget` and `BeamRadius` as the
  baseline; do not redo.
- P0a Critical Touch Targets - completed. Every clickable control is at least
  48dp; enforce the height on the real button or wrap a small icon in a
  `Box(Modifier.size(BeamUi.minTouchTarget))`, never make a 14-22dp icon
  clickable directly.
- P0b Hardcoded dp -> tokens - open, incremental: no new hardcoded layout `dp`
  in touched screens. Mappings: 4-48 spacing -> `BeamUi.space*`; 6/8 radius ->
  `BeamRadius.xs`/`sm`; 12/16/20 radius -> `BeamRadius.md`/`lg`/`xl`; 16/20/24
  icons -> `BeamUi.iconSm`/`Md`/`Lg`. Explicitly fine: `Spacer` sizes,
  `strokeWidth`, `BorderStroke(1.dp)`, non-clickable decorative icons, the
  `BeamRadius.pill` radius and small progress loaders.
- P1 Home component split - implemented 2026-05-17; the Home structure it
  described was later replaced by the fixed shell (2026-09-24).
- P2 Search, filters and retrieval states - completed (`b0cb6c1`, `cab2b96`).
  Search always produces a visible state, empty states offer a reset, and no
  behavior depends on translated labels. Search later moved to the full-screen
  `SearchOverlay` (2026-09-16).
- P3 Primary scan flow - implemented: Scan opens ML Kit immediately, PDF import
  is secondary, normal scans never set `requiresSignature`, signing is offered
  after save.
- P4 PostScanReview - superseded by `docs/codex/POSTSCAN_SMART_REVIEW_PLAN.md`
  (closed 2026-07-31) and `docs/codex/POSTSCAN_INTUITIVE_REVIEW_PLAN.md`
  (slices 0-5); the contract is in `BeamDocs_App_Flow.md` and
  `BeamDocs_UI_System.md`. Its product role still holds: PostScanReview answers
  "is this scan OK, and what do you want to do with it?"; OCR runs in the
  background and never blocks review; Save is intentional and Discard is
  confirmed.

### P5 - Paywall Outcome Rewrite

Status: next high-priority design slice after the 2026-05-23 audit. This should
move ahead of deeper PostScan/Detail polish because it affects trust, Pro
conversion and product coherence.

Paywall timing rule (product):
- Show paywall **before** the blocked action whenever possible:
  - page limit — before starting ML Kit (keep post-scan over-limit as edge case
    only)
  - folder limit — on create/rename when limit reached
  - signatures — before sign editor or sign-required flow, never after save +
    "Sign now"
  - Smart/OCR premium — before premium automation UI; basic OCR status may stay
    visible on Free

Scope:
- Rewrite paywall around outcomes, not a dense feature dump.
- Bring Paywall into the BeamDocs visual system:
  - teal-first brand signal
  - neutral surfaces from `MaterialTheme` / `BeamSurface`
  - `BeamUi` spacing and `BeamRadius`
  - no separate blue-gradient brand direction
  - no `Color.White` / hardcoded dark surface as the default structure
- Primary story:
  - find documents faster
  - unlimited scanning
  - smart names and folders
  - advanced sorting and faster organization workflows
  - local PDF signatures
  - private, local-first workflow
- Make "one-time purchase / no subscription" visible high on the screen when
  that is the intended business model.
- Keep entry-context copy for scan limits, signatures and search/OCR.
- Keep Free vs Pro comparison lower on the screen.
- Restore/manage purchase may remain a placeholder while `FakePurchaseManager`
  is still used.
- Correct Free/Pro copy to match current product rules:
  - Free: 20 scanned pages per month, up to 3 folders, manual naming/foldering,
    PDF import, local storage, basic OCR/status visibility and basic local OCR
    text search.
  - Pro: unlimited scanned pages, multi-page PDFs, unlimited folders, local PDF
    signatures, Smart Organization, smart names/categories/folders, preferred
    folder memory, advanced sorting and faster organization workflows.
- Do not imply cloud backup/sync or remote AI. Smart Organization is local and
  deterministic unless a future feature explicitly changes that.
- Paywall benefit icons must be selected from stable source/context keys, not
  by searching localized display text.

Definition of done:
- User understands Pro value in a few seconds.
- Paywall is less text-heavy and more outcome-led.
- Paywall looks like BeamDocs, not a separate blue product.
- Scan limit, signature, folder-limit and search/OCR entry sources have
  context-aware copy.
- Polish/German text and font scale 150%/200% do not clip the CTA, comparison
  rows or restore/footer actions.

### P3b - Signature First-Time & Post-Sign Success

Status 2026-10-21: superseded. `docs/codex/SIGNATURE_FLOW_PLAN.md` (S0-S10),
`docs/codex/POST_SIGN_FLOW_REDESIGN_PLAN.md` (2026-08-08) and Fill and Sign
(#199, which retired signed copies) replaced this scope; the original text is
in `git show b8143d3f:BeamDocs_Roadmap.md`.

### P3c - Error States Map

Status: implementation baseline is done. Do not pull this forward as near-term
feature work. Rafael moved the remaining Error States Map verification to the
final pre-release hardening pass, after the main workflow has stabilized.

Scope:
- Document and verify UX for:
  - scan cancelled
  - scanner unavailable / scan failed
  - save PDF failed / no storage
  - import not a PDF / import failed
  - OCR failed / no text (recovery on PostScanReview and Detail only when
    needed)
  - signed copy creation failed
  - share failed (no target app)
- Use typed errors + `@StringRes` (existing `ScanError` pattern); add missing
  cases and QA checklist entries.

2026-05-25 first P3c slice:
- Signature signed-copy creation now returns a typed `SignedPdfOutcome` instead
  of nullable success/failure. The UI can distinguish missing signature,
  unreadable PDF and too-many-pages PDF, reusing localized PDF guard errors
  where appropriate.

2026-05-25 second P3c slice:
- Detail, post-scan review and document-list share paths no longer fail
  silently when a file is missing or Android has no target app.
- Open PDF and print actions now show localized user-facing errors when the
  external PDF viewer/print handoff cannot be started.

Definition of done:
- Each failure has a clear message and at least one recovery or dismiss path.
- No silent failures in the main loop.

### P6 - Final QA Matrix

Device QA reference: `7280e13d` (Test Android Apps workflow, 2026-05-17).
Screenshot and UI-audit conclusions are captured in this roadmap and
`BeamDocs_Project_Memory.md`; raw research dumps are not canonical repo docs.

Status: deferred to the final pre-release hardening pass. Do not treat this as
the next active implementation slice while core workflow work is still moving.
During feature work, use focused smoke checks only:

```text
compileDebugKotlin
targeted unit tests when logic changes
small manual smoke for the changed workflow
```

Verification order:

```text
compileDebugKotlin
testDebugUnitTest
installDebug
manual screenshot QA
fixes
compileDebugKotlin again
```

Required screenshot QA:
- Empty Home PL, light and dark — no search row/chips when zero documents;
  compact empty hub, CTAs not clipped.
- Populated Home PL, light.
- Populated Home DE, light — long labels on chips, settings, sheets.
- Search active.
- Search empty result (`search_empty_for_query`).
- Quick filter empty with visible reset CTA.
- Home primary Scan opens ML Kit directly; PDF import remains discoverable as a
  secondary action.
- PostScanReview normal (preview/check/decide, compact OCR).
- PostScanReview Free (quota + Smart upsell not dominant).
- PostScanReview quick actions: Preview, Share, Print, Discard.
- PostScanReview discard confirmation and cleanup behavior.
- PostScanReview import (`Review PDF`).
- Paywall per source (scan limit, signature, folder).
- Paywall v6 PL/DE, 360px width, light/dark where supported, and 150% / 200%
  font scale.
- Sign flow: first-time no signature, saved signature, signed copy detail.
- Font scale 150% and 200% for Home, PostScanReview and Paywall.

Touch-target QA (P0a regression check):
- P0a is complete. During later QA, spot-check Refresh on Detail OCR, Delete,
  InlineOcrRetry, Settings rows, Home top bar and Sign screen controls so the
  48dp baseline does not regress.

Phase 3 QA findings to verify fixed:
- Home empty state not a landing page; hero/secondary CTA fit on screen.
- Settings spacing/density polish; theme/language sheets unchanged pattern.
- Paywall narrative covers full Pro bundle, not only multi-page PDF.
- Paywall uses BeamDocs teal/token system, not the old blue-gradient visual
  direction.
- Home recent documents show recent documents globally, including documents
  already placed in folders.
- PostScanReview and Detail action rows do not clip Polish/German labels or
  large font-scale labels.
- Scanner auto-capture behavior acceptable or mitigated.

Definition of done:
- Main workflows look coherent across small and large phones.
- German UI labels fit without awkward overflow.
- Common spacing/radius/typography patterns are consistent.
- The first 30 seconds of app use feel polished and tool-like.

The 2026-05 commit strategy that stood here is history; the release order is
the Near-Term Recommended Sequence at the end of this file.

## Phase 4 - Core Workflow Stabilization

Goal: make the main product loop dependable.

Main loop:

```text
Scan/import -> OCR -> PostScanReview -> save/folder/sign -> list/detail
```

Work items:
- Stabilize scan-to-save and imported PDF behavior when concrete issues are
  found.
- Stabilize document open/share, folder move/rename/delete and signed-copy
  handling when concrete issues are found.
- Keep Free/Pro gates unchanged unless a specific gate bug is identified.
- Improve error states and empty states where needed.
- Run only focused smoke checks for touched workflows; full device/screenshot
  QA belongs to P6 final hardening.

Definition of done:
- The everyday document workflow is smooth without needing developer knowledge.
- Failed OCR/import/signature states are understandable and recoverable.
- Full matrix QA is ready to run as the final release-hardening pass, not as a
  prerequisite for every intermediate feature slice.

## Phase 5 - Local Backup / Export

Status 2026-10-21: implemented as the encrypted `.bdbak` backup and
merge-as-new restore (Privacy-First Trust Layer slices 07-10). Remaining work is
item 11 of the Near-Term Recommended Sequence.

Goal: strengthen the local-first privacy promise.

Candidate scope:
- Export local documents and metadata to a user-chosen ZIP.
- Include folders, document metadata, thumbnails and signature assets where
  appropriate.
- Plan restore/import separately if needed.
- Consider encryption/password design before committing to encrypted backups.

Why this matters:
- It is a strong privacy-friendly differentiator.
- It makes local-only storage feel safer.
- It can become a meaningful Pro feature.

## Market-Informed PDF Workflow Candidates

Context from 2026-06-06 keyword research:
- Generic scanner demand (`pdf scanner`, `scan to pdf`, `document scanner`,
  `scanner app`) confirms BeamDocs should keep the fast scanner loop as the
  first product promise.
- Task-intent demand around `merge pdf`, `edit pdf`, `split pdf`, `sign pdf`,
  `searchable pdf` and `text from image` suggests the strongest expansion path
  is a local mobile PDF workflow, not a broad cloud/AI suite.
- Treat `edit pdf` carefully. BeamDocs should not promise full text editing
  inside arbitrary PDFs until there is a realistic production-quality engine.
  Prefer honest page-level editing and fill/sign tools.

Priority candidates:
1. Merge PDF
   - User selects multiple saved documents and creates one new merged PDF.
   - Provide an ordering/reorder step before saving the merged copy.
   - Never overwrite originals.
   - Good Pro candidate; consider a small Free allowance only if it improves
     discoverability without weakening Pro value.
2. Searchable PDF export
   - Convert recognized OCR text into an exported PDF with a searchable text
     layer where technically feasible.
   - Keep processing on device and make the privacy/local-first claim explicit.
   - This is a stronger Pro pillar than basic in-app OCR search, which remains
     Free after OCR finishes.
   - Text added through Fill and Sign Lite is stamped as a bitmap (decision D3,
     2026-10-16), so it is not selectable or searchable; a searchable layer
     would not cover it without a separate change.
3. Page tools
   - Add page-level `edit pages` actions before any full PDF editor claim:
     reorder pages, delete pages, rotate pages and split/extract selected pages
     into a new PDF.
   - Rotate and reorder pages (then an optional crop) is **planned, not
     implemented**: `docs/codex/PAGE_TOOLS_PLAN.md` (2026-10-23, decisions
     2026-11-26), R0 done, next R1.
   - Preserve the existing BeamDocs rule that destructive changes are explicit
     and recoverable where practical; prefer saving edited output as a copy
     when risk is high.
4. Text from image / extract text
   - Make OCR output more visible as a user task: copy text, open text and
     share text from Detail/OCR viewer.
   - Later consider photo/image import to extract text, but do not add a
     competing Home primary action before the scan/import loop is stable.
5. Fill and Sign Lite - **implemented; revision closed 2026-10-19 (#199)**
   (approved 2026-10-16, revised target 2026-10-18, Free;
   `docs/codex/FILL_AND_SIGN_LITE_PLAN.md`, contract in Project Memory)
   - Extend the existing signature direction with simple text/date overlays for
     forms.
   - Revised target: retain the immutable original and replace the current
     result of the same logical document; saved elements remain editable.
   - Avoid positioning this as a full form engine until AcroForm handling,
     field detection and PDF compatibility are deliberately designed.

Sequencing guidance:
- Do not pull these ahead of release-blocking billing, main workflow
  stabilization, final QA or privacy/security hardening.
- When Phase 4 is stable, evaluate `Merge PDF` and `Searchable PDF export` as
  the first market-informed product expansion candidates.
- Any implementation must stay local-first, offline-capable and privacy-safe;
  no cloud conversion, external OCR or remote PDF processing by default.

## Later Candidate - Local Desktop Dashboard

Goal: let users organize BeamDocs documents comfortably from a desktop browser
without adding cloud sync, accounts or remote document processing.

Product direction:
- BeamDocs on the phone remains the source of truth.
- User starts a temporary local session from the app and scans a QR code on the
  computer.
- The desktop browser opens a local dashboard served by the phone on the same
  network.
- V1 should focus on browsing and organization: list documents, preview/open
  PDFs, search/filter, rename, move to folders, create folders and download a
  PDF copy.
- Avoid destructive desktop actions in V1, or require confirmation on the
  phone before delete/bulk delete.
- Treat this as a local desktop companion, not sync, backup or a cloud mirror.

Security/privacy requirements:
- Use an encrypted local session for document metadata/PDF transfer. Prefer
  application-level encrypted payloads for V1 so the browser UX is not blocked
  by self-signed local HTTPS certificate warnings.
- QR code should carry only the local address plus a short-lived pairing token
  or one-time session secret.
- Session keys must live only in memory and expire automatically.
- The phone must show active connection state and provide an immediate
  disconnect action.
- Do not store pairing secrets in app storage or browser localStorage.
- Do not log document names, OCR text, file paths, entity values or transferred
  payloads.
- Clearly explain any required local networking permission as local-only
  desktop access, not Internet/cloud behavior.

Sequencing guidance:
- Do not pull this ahead of release-blocking billing, main workflow
  stabilization, final QA, privacy/security hardening or the first local PDF
  workflow candidates.
- Before implementation, make a separate architecture plan covering Android
  local server choice, browser crypto handshake, LAN/network restrictions,
  permission copy, Pro/Free gating and device QA.

## Later Candidates

Document Intelligence - Violation Notice Intelligence:
- Later candidate, not part of the current MVP due-date slice.
- Goal: recognize traffic/parking/toll penalty notices as a dedicated Smart
  subtype family instead of treating all of them as generic `OFFICIAL_LETTER`
  or letting payment footers push them into `BANK`.
- Keep the first implementation internal if needed: map UI category to
  `Other/Inne` until Rafael explicitly decides to add a visible `Mandaty i
  oplaty` folder/category.
- Proposed internal subtype family:
  - `official_traffic_fine` - police, city, public authority or transport
    enforcement.
  - `municipal_parking_notice` - municipal paid-parking / public-zone notices.
  - `private_parking_charge` - private parking operator / contractual penalty.
  - `toll_or_access_penalty` - road tolls, low-emission zones, congestion or
    access penalties.
  - `unknown_violation_notice` - penalty-like notice with insufficient subtype
    confidence.
- Suggested normalized fields: `document_category`, `issuer_type`, `country`,
  `language`, `document_type`, `issuer_name`, `violation_type`, `amount`,
  `currency`, `plate_number`, `notice_number`, `event_date`,
  `payment_due_date`, `keywords_matched`, `confidence` and optional
  `possible_document_types`.
- Detection should be dictionary/scoring based by `country -> subtype ->
  keywords[]`, not one global "mandat" regex. Combine:
  - layout hints such as official logo/crest, payment section, case number,
    barcode, license plate data.
  - keyword scoring such as `Verwarnung + Polizei + Kennzeichen` for
    `official_traffic_fine`, or `Parkraum + Vertragsstrafe + Parkschein` for
    `private_parking_charge`.
  - entity extraction such as plate number, amount, event date, due date,
    location, issuer and case/reference number.
- Multicountry keyword starter set:
  - PL official: `mandat`, `wezwanie`, `grzywna`, `straz miejska`, `policja`,
    `GITD`, `oplata dodatkowa`.
  - PL parking: `strefa platnego parkowania`, `wezwanie do oplaty`,
    `oplata dodatkowa`, `parking`, `regulamin parkingu`.
  - UK official: `penalty charge notice`, `fixed penalty notice`,
    `notice of intended prosecution`, `traffic enforcement`.
  - UK parking: `parking charge notice`, `civil enforcement`,
    `pay and display`, `private parking`, `car park management`.
  - DE official: `Verwarnung`, `Bussgeld`, `Anhorung`,
    `Ordnungswidrigkeit`, `Zentraldienst der Polizei`, `Polizei`, `Stadt`,
    `Ordnungsamt`, `Kennzeichen`, `Tatvorwurf`.
  - DE parking: `Vertragsstrafe`, `Kontrollentgelt`, `Parkraum`,
    `Parkschein`, `Parkraumbewirtschaftung`.
  - FR official: `amende`, `contravention`, `forfait post-stationnement`.
  - FR parking: `stationnement`, `avis de paiement`, `FPS`, `redevance`.
  - NL official: `boete`, `beschikking`, `CJIB`,
    `naheffingsaanslag parkeerbelasting`.
  - NL parking: `parkeerbelasting`, `parkeerbon`, `parkeerkosten`,
    `handhaving`.
  - ES official: `multa`, `sancion`, `denuncia`, `ayuntamiento`, `DGT`.
  - ES parking: `aparcamiento`, `zona azul`, `estacionamiento regulado`,
    `aviso de pago`.
  - IT official: `multa`, `verbale`, `sanzione`, `polizia municipale`,
    `accertamento`.
  - IT parking: `parcheggio`, `mancato pagamento`, `avviso`,
    `strisce blu`.
  - PT official: `multa`, `coima`, `auto de contraordenacao`, `aviso`.
  - PT parking: `estacionamento`, `aviso de pagamento`, `EMEL`, `parque`.
- Example private parking normalized result:

```json
{
  "document_category": "violation_notice",
  "issuer_type": "private_operator",
  "country": "DE",
  "language": "de",
  "document_type": "private_parking_charge",
  "issuer_name": "ParkRaum Management GmbH",
  "violation_type": "parking_without_valid_ticket",
  "amount": 36.00,
  "currency": "EUR",
  "plate_number": "DS-L2404",
  "notice_number": "1063",
  "event_date": "2026-03-06",
  "payment_due_date": null,
  "keywords_matched": ["Parkraum", "Parkschein", "Vertragsstrafe", "Kontrollentgelt"],
  "confidence": 0.95
}
```

- Example official German traffic fine normalized result:

```json
{
  "document_category": "violation_notice",
  "issuer_type": "government",
  "country": "DE",
  "language": "de",
  "document_type": "official_traffic_fine",
  "issuer_name": "Zentraldienst der Polizei Brandenburg",
  "violation_type": "speeding",
  "amount": 40.00,
  "currency": "EUR",
  "plate_number": "DS-L2404",
  "keywords_matched": ["Verwarnung", "Anhorung", "Polizei", "Geschwindigkeit"],
  "confidence": 0.97
}
```

Source note from Rafael's pasted file, normalized:
- These are two different document types and OCR should eventually treat them
  as separate classes: an official Brandenburg warning/hearing traffic fine and
  a private parking charge / contractual penalty / parking surveillance notice.
  Classification should distinguish at least police/official fines, municipal
  parking notices and private parking operator charges.
- The first document shows `Land Brandenburg`, `Zentraldienst der Polizei`,
  `Verwarnung mit Anhorung`, speed/paragraf context and looks like an official
  traffic-offence letter.
- The second document shows `PARKRAUM Management`, `Parkschein`,
  `Vertragsstrafe/Kontrollentgelt`, case number and payment data, so it looks
  like a private parking charge rather than a police fine.
- Do not train/anchor the model only on the word "mandat". Across Europe these
  documents may appear as notice, penalty, charge, contravention, verbale,
  coima, boete or `oplata dodatkowa`; the user expectation is that BeamDocs
  understands "this is a traffic or parking penalty".

Document Intelligence V4.1:
- title memory
- negative feedback
- correction memory export/import
- optional debug/evidence UI

Advanced OCR/Layout:
- ML Kit OCR quality pass: BeamDocs already uses on-device Google ML Kit Text
  Recognition for raw OCR; future work should improve how PDF pages are
  rendered/fed into ML Kit, evaluate language/script options, and reuse
  structured blocks/lines/positions where they improve naming, folders or
  signature-field hints.
- use structured OCR blocks/lines/positions more deeply
- improve issuer/title/date extraction using layout
- benchmark accuracy on a larger fixture set

Privacy/Security (2026-10-21: App Lock, the encrypted signature store and the
encrypted `.bdbak` backup are implemented; see the Trust Layer slices and
`docs/codex/SIGNATURE_FLOW_PLAN.md`):
- AndroidX Security investigation
- biometric app lock (done: Trust Layer slice 12)
- encrypted signature storage (done: signature flow plan)
- encrypted backup design (done: `.bdbak`)

Performance:
- OCR retry/queue polish
- thumbnail/cache rebuild jobs
- memory profiling for large PDFs

UI architecture/design debt:
- Next slice candidate: Sheet/Dialog/Menu consistency pass. Standardize
  `DropdownMenu` floating surfaces, bottom-sheet picker rows, create/rename
  folder dialogs, folder move UI and destructive confirmation styling. Prefer
  shared BeamDocs primitives such as `BeamSheetActionRow`, `BeamPickerRow` or a
  shared folder-name dialog only if they reduce real duplication. Keep behavior,
  validation, destructive confirmations and navigation unchanged.
- Done (2026-09-17 shared card, 2026-09-24 rows): every saved-document list
  renders one `HomeDocumentCard`/`HomeDocumentRow` with a
  `DocumentCardPresentation`; the separate `DocumentCard` is gone.
- Detail metadata chips follow-up: make `Folder` and `Category` chips
  actionable on Document Detail. `Folder` should open the existing move/folder
  picker. `Category` should open a controlled document-type picker with stable
  category keys, not arbitrary user-created categories. Categories remain the
  Smart/document-type layer; folders remain the user's flexible organization
  layer. Manual category changes must win for the document and should later feed
  explicit correction/learning only through stable model keys.

Commercial polish:
- onboarding
- paywall narrative
- Pro entitlement clarity
- store screenshots and launch assets

## Near-Term Recommended Sequence

Re-checked 2026-10-21: still the release order. Item 8 (billing) waits for
Rafael's Free/Pro replan.

```text
1. Keep major Document Intelligence expansion frozen.
2. Treat P0/P0a as complete; do not redo.
3. Treat P1/P2/P3/PostScan fresh QA, Paywall v6, P0b Slices 01-06 and the
   privacy/trust-layer slices as completed baseline, not work to redo.
4. During feature work, clean P0b tokens only in files touched by the current
   slice; do not start a broad visual sweep.
5. Keep OCR/Smart behavior fixture-guarded and honest. OCR v1 is locally green;
   one real-phone smoke remains a release-confidence check.
6. Keep Smart Recognition model work behind QA / Decision Gate. Release stays
   NoOp and excludes LiteRT/model assets until a real benchmark proves value.
7. Stabilize the main workflow with focused smoke checks: scan/import,
   PostScanReview, save/discard, Detail open/share/sign, folders, due dates,
   backup/restore and App Lock resume.
8. Replace fake billing/Pro toggles and verify release entitlement boundaries
   before any store-production candidate.
9. Split oversized Compose screens only through dedicated product-area slices;
   do not mix extraction with behavior or privacy/security changes.
10. Run final Error States Map re-audit and full P6 QA Matrix shortly before
    deployment, after the main workflow is stable.
11. Keep local backup/export as implemented baseline; future backup work should
    focus on `.bdbak` release smoke, restore failure behavior and copy clarity.
```
