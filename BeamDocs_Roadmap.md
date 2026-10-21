# BeamDocs Roadmap

Last updated: 2026-10-21

This roadmap captures the current product direction after the Document
Intelligence V3/V3.1 work. Keep `BeamDocs_Project_Memory.md` as the full
project context; use this file as the practical sequencing guide.

## Status - 2026-10-21

Most sections below were written in May-June 2026 and are kept as history;
each carries a dated status line where it no longer describes open work.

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

- Document Intelligence V4.0 is complete; major DI expansion is frozen, except
  for the approved 2026-08-19 Smart Naming + Smart Organization Quality Pass
  (slices 0–7). This is a finite quality/hardening scope, not a new DI
  initiative: it ends after the documented slices land and may not add cloud
  processing, automatic user-visible organization, or silent renaming of
  existing documents. Further DI work needs a new explicit product decision.
- Free users can search saved OCR text after recognition finishes. Pro should
  no longer be positioned around basic OCR search; keep Pro value focused on
  Smart Organization automation, scale, signatures, advanced sorting and faster
  organization workflows.
- Phase 3 P0/P0a is complete and should be treated as the baseline, not work to
  redo.
- Phase 3 P1 Home/component split is implemented and manually verified on
  branch `feat/bulk-action-bar`.
- Phase 3 P2 Search, filters and retrieval states are implemented, compile/unit
  verified and smoke-tested on device.
- Phase 3 P3/P4 product direction was updated after flow review: the primary
  Home action should scan immediately, while PostScanReview should be a
  check-and-decide screen before intentional save.
- Phase 3 P3 direct scan flow is implemented and user-verified on device: the
  Home FAB primary action opens ML Kit directly, while PDF import is exposed as
  a secondary Home action.
- P0b token cleanup remains incremental: clean touched files as P1/P2/P3/P4/P5
  work continues instead of doing a separate large sweep first. Slices 01-06
  are implemented and accepted through `26e5988`; the parent P0b card remains
  open as an ongoing standards tracker.
- PostScan fresh scan/import QA is closed as of 2026-06-02. Rafael verified
  normal scan, PDF import, sticky Save, folder picker/create folder,
  preview/share/print, discard cleanup and relevant PL/DE 150%/200% font-scale
  behavior on device. Follow-up fixes were limited to large-font Home/Settings
  layout and localization strings; no PostScan workflow changes were needed.
- Next UI consistency topic from 2026-06-04: run a focused
  Sheet/Dialog/Menu consistency pass. Scope should cover overflow menus,
  folder move/picker sheets, create/rename folder dialogs and destructive
  confirmation surfaces, aligning them to one BeamDocs surface/spacing/action
  pattern without changing underlying folder/document behavior.
- Architecture Hardening Stage 2 is closed on branch
  `codex/architecture-hardening-stage-2`. The final baseline keeps `:app` as
  the navigation/composition root, routes feature UI through core/domain
  contracts instead of data implementations, removes accepted production
  dependency-direction exceptions, and enforces the architecture gates through
  `ModuleDependencyDirectionTest`. Remaining modular work should be separate
  feature-extraction or release-hardening slices, not a continuation of Stage 2.
- Scan quality toggle is a future product slice after performance QA, not part
  of the current fast-default scan path. The technical hook exists as internal
  `ScanProcessingMode.HIGH_QUALITY`, which can run Auto Clean and A4
  rasterization, while production scanning stays `FAST` so PostScanReview opens
  quickly. A later slice should decide the UX copy and placement, likely a
  small explicit option such as "Higher quality, slower", then wire UI state and
  persistence without changing import PDF semantics.
- OCR v1 Foundation execution is now split into gated slices. Treat it as
  production hardening, not a UI redesign:
  - [x] Slice 00 - plan and scope: define `DocumentOcrArtifact` as the OCR
    layout source of truth, keep `documents.extractedText` as a derived
    snapshot, and keep existing UI/Smart behavior unchanged until each gate
    passes.
  - [x] Slice 01 - persistence foundation: add the 1:1 Room artifact table,
    DAO and migration path without switching worker behavior.
  - [x] Slice 02 - canonical layout contract: normalize existing OCR/native
    extraction into a stable pages/blocks/lines JSON artifact with hashes and
    round-trip/hash tests.
  - [x] Slice 03 - worker write path: update OCR success to write artifact and
    derived `documents.extractedText` atomically, while old documents still
    fall back to the document snapshot.
  - [x] Slice 04 - source triage: keep API 35 native PDF text as an
    opportunistic path, add per-page source decision reporting and ensure
    born-digital PDFs do not regress.
  - [x] Slice 05 - page quality scoring: add deterministic page-level quality
    summary and use high-contrast fallback only for low-quality OCR pages.
  - [x] Slice 06 - derived entities cache: derive safe typed entities from
    canonical layout, never from localized UI text, and keep raw values out of
    logs/debug exports.
  - [x] Slice 07 - structural segmentation: add conservative deterministic
    segments such as header, address, payment, body, footer and table-like.
  - [x] Slice 08 - Smart weighting: feed entities/segments into the existing
    understanding boundary with guards so weak OCR/classification cannot become
    high confidence.
  - [x] Slice 09 - corpus regression gate: run PL/DE/EN redacted corpus checks
    for source choice, word count, entity hits, quality score, Smart confidence
    and performance.
  - [x] Slice 10 - Go/No-Go: close migration safety, atomic writes, source
    triage, cache invalidation, privacy-safe debug and real-device performance
    before calling OCR v1 ready. Local code/test audit is green as of
    2026-06-04; final release confidence still needs one phone smoke pass on a
    real device with OCR fixtures.
- QA sequencing decision from 2026-06-02: full screenshot/device/accessibility
  QA moves to the final pre-release hardening pass. During feature work, run
  only focused smoke checks after risky changes plus compile/unit verification;
  do not pull the full PL/DE, 150%/200%, light/dark QA matrix forward unless a
  specific regression needs it.
- Design audit checkpoint from 2026-05-23: do not redesign BeamDocs from
  scratch. Stabilize the existing v5 design-canvas direction as the target:
  BeamDocs-native teal palette, compact local document desk, outcome-led Pro
  value, shared action/status components, and PL/DE/font-scale resilience.
  Paywall v6, Home recent-documents correctness, Signature P1 and the first
  P6/font-scale baseline are done. Remaining design work should be pulled from
  targeted Backlog cards, with PostScan fresh-flow QA and main workflow
  stabilization ahead of broad new visual work.
- Recent commits:
  - `9cac9d7` - `Improve OCR worker reliability and observation`
  - `7dbc73c` - `Start OCR P0 quality guardrails`
  - `4763648` - `Add Smart Recognition V1 foundation`
  - `db75dbb` - `Update project memory after reliability pass`
  - `925361e` - `Handle document action failures`
  - `8827c98` - `Type signed PDF errors`
  - `dc68d43` - `Add Beam UI touch target foundation`
  - `64abc4e` - `Continue Phase 3 UI refactor`
  - `edc0ccd` - `Update project memory for Phase 3 P0 closure`
  - `6d2f889` - `Document roadmap status workflow`
  - `7e0effb` - `Split home list components`
  - `b0cb6c1` - `Fix search empty state rendering`
  - `cab2b96` - `Complete P2 search filter states`
  - `8e162d2` - `Start P3 direct scan flow`
  - `26e5988` - `Polish modal and signature UI tokens`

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

Planned slices:

- [x] Slice 01 - Privacy Baseline
  - Remove direct Firebase/Crashlytics/BOM/plugin/metadata if present.
  - Confirm no real `INTERNET` or `ACCESS_NETWORK_STATE` requirement.
  - Force `allowBackup=false`.
  - Keep analytics as no-op/local contract with no SDK/network telemetry.
  - Add manifest/config tests.
  - Document ML Kit scanner/text-recognition as the only accepted source of
    Firebase component/DataTransport runtime transitives; strict no-DataTransport
    feasibility remains a separate future architecture decision.

- [x] Slice 02 - Privacy Types And Logger
  - Add privacy-safe logger and allowlisted metadata.
  - Add `SafeErrorCode`, `PrivacySafeString` and `DocumentRef` style value
    types.
  - Enforce redacted `toString()` and no raw `Exception.message` in UI/logs.
  - Done locally: `PrivacyLogger`, `PrivacyMetadata`, `PrivacySafeString`,
    `SafeErrorCode` and `DocumentRef` are implemented and used across OCR,
    Smart, storage, signatures, share/export and backup/restore paths.
  - Verification passed: `PrivacyTypesTest`, `PrivacyLoggingStaticTest`,
    relevant feature tests using `PrivacyLogger`, `:app:compileDebugKotlin` and
    `git diff --check`.

- [x] Slice 03 - Operational URI Boundary
  - Add `OperationalUri` and `RedactedUri`.
  - Keep SAF URIs at operation boundaries only.
  - Block raw URI flow into nav args, `SavedStateHandle`, Room, DataStore, logs
    and UI state strings.
  - Add ViewModel/state leak tests.
  - Done locally: picker callbacks wrap selected URIs immediately,
    backup-folder DataStore state exposes `PersistedSafPermissionToken` instead
    of raw strings, Settings/backup/signature entrypoints accept
    `OperationalUri`, and privacy tests assert redacted token string behavior.

- [x] Slice 04 - SAF Export And FileProvider Hardening
  - Harden `SavePdfToDestinationUseCase(documentId, destination:
    OperationalUri)` or equivalent.
  - Use SAF `CreateDocument("application/pdf")` where appropriate.
  - Narrow FileProvider PDF share/open paths.
  - Remove thumbnails/global external cache roots from share exposure.
  - Done locally: FileProvider is private and exposes only internal
    `Documents/`, `SecureDocumentRead/` PDF cache and legacy external
    `Documents/`; no root, broad cache, external-cache, thumbnail or
    `SecureThumbnailRead` roots are exposed. Share/open/print use read-only
    intent grants with `ClipData`, `ShareManager` rejects non-PDF files and
    files outside the configured roots, and SAF export writes to an
    `OperationalUri` destination using the `application/pdf` contract.
  - Verification passed: `FileProviderHardeningConfigTest`,
    `SavePdfToDestinationUseCaseTest`, `ShareManagerTest`,
    `:app:compileDebugKotlin` as part of the targeted test run, and
    `git diff --check`. Device smoke for share/open/print/SAF export remains a
    release QA check, not an implementation blocker.

- [x] Slice 05 - SecureDocumentStore Interface First
  - Add `SecureDocumentStore` as the gateway for PDF, thumbnail and OCR artifact
    reads/writes.
  - Introduce logical refs and read/write APIs.
  - Initially wrap existing storage where needed.
  - Block new raw public paths in Room.
  - Done locally: `SecureDocumentStore` gates PDF, thumbnail and text-artifact
    reads/writes; repository, scanner, OCR, export/share, signatures,
    backup/restore and migration paths use the store contract instead of
    creating new public raw paths directly.
  - Verification passed: `SecureDocumentStoreBoundaryTest`,
    `EncryptedSecureDocumentStoreTest`, repository/export/share tests,
    `:app:compileDebugKotlin` and `git diff --check`.

- [x] Slice 06 - Keystore Envelope Encryption For New Documents
  - Add per-file encryption for new local document binaries/artifacts only.
  - Protect per-file DEK with Android Keystore app key.
  - Handle StrongBox/hardware-backed fallback and key invalidation cases.
  - Do not migrate existing storage in this slice.
  - Done locally: `DocumentEnvelopeCipher`,
    `AndroidKeystoreDocumentEncryptionKeyProvider` and
    `EncryptedSecureDocumentStore` encrypt new local PDFs, thumbnails and OCR
    text artifacts while materializing only short-lived readable operation
    copies where Android APIs require files.
  - Verification passed: `DocumentEnvelopeCipherTest`,
    `EncryptedSecureDocumentStoreTest`, device encrypted-store smoke checks,
    `:app:compileDebugKotlin` and `git diff --check`.

- [x] Slice 07 - `.bdbak` Backup Format Skeleton
  - Add archive limits and format constraints.
  - Define header, version, KDF params, salt/nonce material and AES-GCM AAD.
  - Add manifest schema, parser/writer limits and compatibility tests.
  - Done locally: `.bdbak` header, manifest, entry models, format limits,
    parser/build codec and compatibility/limit validation live in the backup
    data layer.
  - Verification passed: `BdbakArchiveCodecTest`, `:app:compileDebugKotlin`
    and `git diff --check`.

- [x] Slice 08 - Encrypted Backup Create
  - Add wipeable `BackupPassword` boundary.
  - Use PBKDF2-HMAC-SHA256 MVP KDF with versioned params and 300-800 ms target
    calibration.
  - Use AES-256-GCM with per-entry 12-byte CSPRNG nonce and no nonce reuse.
  - Done locally: encrypted `.bdbak` creation uses versioned KDF params,
    per-entry AES-GCM encryption, nonce tracking and authenticated metadata,
    wired through `RunEncryptedBackupUseCase` and Settings backup UI state.
  - Verification passed: `BdbakArchiveCodecTest`,
    `SettingsViewModelBackupFlowTest`, `:app:compileDebugKotlin` and
    `git diff --check`.

- [x] Slice 09 - Encrypted Restore Staging
  - Add encrypted restore staging inside `SecureDocumentStore`.
  - Validate header/AAD/manifest/entries before any main-index commit.
  - Wrong password, tamper or corruption must leave existing data unchanged.
  - Done locally: `RunEncryptedRestoreUseCase` reads bounded `.bdbak` input and
    `BdbakRestoreStager` validates parse/decryption/header/manifest/entry
    consistency before any Room commit.
  - Verification passed: `RunEncryptedRestoreUseCaseTest`,
    `BdbakRestoreStagerTest`, tamper/wrong-password/entry mismatch tests,
    `:app:compileDebugKotlin` and `git diff --check`.

- [x] Slice 10 - Restore Commit Merge-As-New
  - Commit restored documents as new committed copies.
  - Resolve logical ID/name collisions with new IDs and safe names.
  - Never overwrite existing committed documents by default.
  - Done locally: `CommitBdbakRestoreUseCase` commits staged restore entries as
    new documents, resolves name collisions, validates prepared artifacts and
    avoids replacing existing committed documents.
  - Verification passed: `CommitBdbakRestoreUseCaseTest`,
    `SettingsViewModelBackupFlowTest`, `:app:compileDebugKotlin` and
    `git diff --check`.

- [x] Slice 11 - Existing Storage Migration
  - Existing committed PDF and thumbnail refs are migrated into
    `SecureDocumentStore`.
  - Crash resume uses an app-private prepared-migration journal; uncommitted
    prepared secure copies rollback, committed entries retry plaintext cleanup.
  - Plaintext leftovers after successful migration are surfaced as migration
    issues through safe counts and remain retried on later worker runs.

- [x] Slice 11b - Readable Cache Cleanup Hardening
  - Clear readable operation caches on background/App Lock lock where safe:
    `SecureDocumentRead`, `SecureThumbnailRead`, root OCR text-artifact temp
    files and ML Kit scanner UI cache such as `mlkit_docscan_ui_client`.
  - Skip ML Kit scanner cache cleanup while a scanner flow is active so the
    external scan activity is not disrupted.
  - Keep this scoped to cache hygiene. Do not treat debug `adb run-as` sandbox
    visibility as a release-security failure or App Lock bypass.
  - Verified with targeted unit tests and a device cache-count smoke check after
    App Lock/background.

- [x] Slice 12 - SecurityGate / App Lock
  - Add `SecurityGate`, `AppLockState` and `RequireUnlockUseCase`.
  - Use BiometricPrompt/device credential; no custom PIN in v1.
  - Add timeout/background behavior.
  - Apply `FLAG_SECURE` only to sensitive screens such as document preview, OCR
    viewer, signatures, backup and restore.
  - Closed on 2026-06-14 after final A065 / Android 16 QA: app launch and
    resume with App Lock enabled render only the App Lock gate, Back on the gate
    does not move routes underneath it, `Unlock` opens the system credential /
    biometric prompt from `com.android.systemui`, cancelling the prompt returns
    to the locked gate, and the BeamDocs activity window reports `SECURE` while
    locked. The manifest has no external deep-link filters beyond the launcher,
    so route QA focused on external activity entry/resume plus the internal
    gate policy. Targeted App Lock unit tests, `installDebug`,
    `compileDebugKotlin` and BeamDocs crash-buffer check passed.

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
- Keep `:feature:backup` as a reserved boundary until a focused backup UI split
  is explicitly scoped.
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

- Design implementation checkpoint from 2026-05-24:
  - Rafael provided `scanner (1).zip` as the current local mockup/design-canvas
    reference. Do not commit the archive; use the v3 files inside it as the
    visual target for the current redesign pass.
  - PostScanReview has been moved toward `v3/scan-review-redesign.jsx` compact
    direction with v3 palette tokens, larger fixed-height preview, compact
    actions, combined name/folder card, compact Smart suggestion bar and a
    pill-shaped sticky save CTA.
  - Document Detail has been moved toward `v3/doc-detail-redesign.jsx` with a
    larger preview, primary Open PDF / Sign overlay, compact secondary actions,
    inline chips, a combined OCR card, inline Smart suggestion and separated
    destructive delete row.
  - Home has been moved toward `v3/home-redesign.jsx`, with Rafael's product
    correction applied: the bottom dock now contains only the dominant Scan
    document CTA. Import remains in the top navigation; Folder and Sign stay
    contextual.
  - Settings has been moved toward `v3/settings-redesign.jsx` grouped-card
    direction with v3 palette tokens, a Free-only Pro upgrade card, grouped
    sections, local-first
    privacy focus and no analytics row.
  - Theme selector copy was shortened across locales (`Default` / `Domyślny` /
    `Standard` etc.) and the theme cards were centered/padded.
  - Active Notion kanban task titles/descriptions were translated into Polish
    while leaving schema/status values stable.
  - `:app:compileDebugKotlin --console=plain` passed after the pass.
- OCR / Smart recognition checkpoint from 2026-05-24:
  - Rafael confirmed that OCR and document recognition quality must be treated
    as a product-quality commitment because Smart Organization is advertised as
    user value.
  - Seven new Notion kanban cards were added for the OCR Quality Pass:
    render/preprocessing, coherent OCR status/analysis persistence, safer
    confidence gates, structured ML Kit blocks/lines, native text extraction
    for imported PDFs, honest OCR/Smart UX copy, and benchmark fixtures.
  - Rafael added that recognition must work across document languages. A new
    P1 Notion card tracks multilingual recognition, starting with PL/DE/EN while
    keeping document language independent from app locale.
  - Major new Document Intelligence features remain frozen, but this quality
    pass is allowed because it improves the reliability of the existing
    advertised OCR/Smart promise.
- Smart Recognition V1 architecture checkpoint from 2026-05-26:
  - Active implementation spec lives in Notion:
    `Smart Recognition V1: lokalna hybrydowa architektura OCR/AI`
    (`https://www.notion.so/36c14d57d6ef81a8aec6c137d4bb3c4a`).
  - Direction: keep ML Kit as the local OCR engine, then add a measured
    local understanding layer: manifest-driven fixtures/benchmarks,
    candidate extraction with evidence/penalties, shared confidence thresholds,
    explicit naming policy, and only later a small on-device TFLite/LiteRT
    classifier as a helper signal.
  - V1 language scope is PL/DE/EN. The model must run offline, never replace
    deterministic safeguards, start in shadow mode, and fall back to rules if
    unavailable or low-confidence.
- Smart Recognition V1 foundation committed in `4763648`:
  manifest-driven fixtures, shared thresholds, naming policy, `OcrDocumentText`,
  candidate/evidence/penalty models and `DocumentCandidateExtractor` are now in
  the repo. The final analyzer behavior remains deterministic; the new
  candidate layer prepares ranking/fusion and future shadow-mode model work.
- Smart Recognition fixture/naming cleanup now adds redacted ING bank/FATCA
  fixtures and keeps the approach scalable: normalize only real-case issuer OCR
  variants, detect reusable FATCA/CRS title patterns, and filter technical OCR
  codes from names instead of building a global bank list.
- Smart benchmark + UnderstandingEngine foundation is implemented locally:
  `DocumentUnderstandingEngine` is now the fusion/confidence/naming decision
  layer over deterministic candidates, with a shadow-mode model signal slot for
  later TFLite/LiteRT comparison. A manifest-driven benchmark report covers 10
  approved fixtures across PL/DE/EN, reports confidence bands and name
  include/exclude checks, and currently passes all approved fixtures while
  flagging the German ING bank letter as medium-confidence rather than
  overconfident.
- Smart shadow-model boundary is implemented locally: `DocumentTypeModelClassifier`
  is injected into `DocumentAnalyzer`, the default implementation is NoOp, and
  the benchmark now compares `ruleType` vs `modelType` / `modelConfidence` /
  `agreement` while final behavior remains deterministic. The model contract is
  fixed to TFLite/LiteRT CPU at `models/document_type_v1.tflite`, with `.tflite`
  asset compression disabled for future packaging.
- Smart benchmark quality gates + dataset expansion is implemented locally:
  the manifest now has 25 approved fixtures across PL/DE/EN, including three
  degraded OCR cases and negative OTHER cases. The benchmark enforces minimum
  fixture count, per-language coverage, degraded coverage, zero visible OTHER
  false positives and no high-confidence failed cases before any model work is
  trusted.
- Smart benchmark latency/report polish is implemented locally: the benchmark
  reports confidence-band counts, model-agreement counts and latency
  min/median/p95/max, and gates Smart-only pipeline p95 at <=25 ms. Current
  local targeted baseline is 25/25 passing with p95 around 3.85 ms.
- Real OCR fixture pack from Rafael's manual QA is implemented locally:
  redacted InterRisk insurance, ZBK housing/media settlement, ZKM
  payment/invoice proof and ING-DiBa bank-letter fixtures are in the benchmark.
  Current targeted Smart baseline is 29/29 passing with PL=13, DE=7, EN=9,
  11 real OCR fixtures, zero visible OTHER false positives and p95 around
  3.75 ms.
- OCR text usability/entity-highlighting follow-up is tracked in Notion as
  `OCR text selection + smart entity highlighting`
  (`https://www.notion.so/36c14d57d6ef81e8a597eccfbd4d968f`). Direction:
  open OCR text in a full-screen viewer instead of expanding a long inline
  block in Detail, let users select/copy OCR fragments, keep copy-all in the
  OCR card/viewer, preserve readable line/block layout where available with raw
  OCR fallback, and later render subtle smart highlights for global entities
  such as IBAN, amounts, dates, email, phone and URL, with country-specific
  detector slots behind `DocumentUnderstandingEngine`.
- Smart P1 entity-evidence follow-up is tracked in Notion as
  `Smart P1: podpiac encje OCR do lokalnego UnderstandingEngine`
  (`https://www.notion.so/36d14d57d6ef814a8a0bc5db8d425ad0`). Direction:
  promote OCR entity recognition from a viewer-only helper into a domain input
  for `DocumentUnderstandingEngine`. Detected amounts, dates, IBAN, PL bank
  accounts, email, phone, URL and references should become typed evidence for
  candidate extraction/fusion and future local model shadow mode. Keep this
  defensive: entities may support confidence, naming and document-type
  reasoning, but must not rescue weak classifications into confident Smart
  suggestions or leak raw sensitive values into logs.
- Smart P1 entity-evidence execution is technically closed locally on the same
  Notion card. Implemented slices include:
  - OCR entity detectors moved behind shared `OcrTextEntityReader`, used by
    both `DocumentAnalyzer` and the OCR viewer.
  - Entity evidence is attached to candidates as conservative `ENTITY`
    evidence without raw values, and cannot rescue weak classifications.
  - Benchmark/report output separates rule, entity, model-shadow and final
    decision fields.
  - PostScanReview/Detail confidence gates hide stale or low-confidence Smart
    suggestions while keeping basic OCR/status visible.
  - OCR recovery copy distinguishes full OCR failure from partial readable text.
  - `OcrFlowObserver` records sanitized OCR pipeline events for render,
    preprocess, recognition, retry, partial failure and analysis boundaries.
  - ML Kit blocks/lines are now carried through `OcrExtractionResult` into
    `OcrDocumentText` as page/block/line indices for future layout-aware
    issuer/title/date extraction.
  - `DocumentEntityExtractor` now uses layout-aware ranking for issuer/date
    extraction: top-page/top-block lines are preferred, table-like lower blocks
    are penalized, and labelled date lines win over later table dates.
  - The benchmark now includes three approved synthetic table-heavy fixtures:
    EN invoice table, DE invoice table with multiple dates, and PL housing-fee
    table. These guard issuer/date/name against table rows while accepting
    medium-confidence recognition as honest for complex OCR.
  - Rafael's first monitor-scan OCR fixture is approved:
    `pl_deo_monitor_invoice_001`, expected as
    `Intaxo Invoice 2015-08-08` under the current neutral naming policy
    (Rafael's product correction: title should read closer to `Faktura Intaxo`,
    not weak `Usugowa DEO`). It guards against noisy service-company fragments,
    hardware/table terms, redaction placeholders and a later 2016 date leaking
    into the name.
  - Rafael's second monitor-scan OCR fixture is approved:
    `pl_housing_monitor_bank_false_positive_001`, expected as `HOUSING_FEES`
    / receipt despite a visible `Konto bankowe` line. It guards against a bank
    false positive, normalizes noisy `Administraca Domow...` issuer text to
    `Administracja Domow Mieszkalnych`, parses compact OCR dates like
    `01.022023r`, and forbids bank/folder wording in the generated name.
  - Rafael's third monitor-scan OCR fixture is approved:
    `de_ing_umsatzdetails_monitor_001`, expected as `ING Umsatzdetails
    2020-12-07` instead of the unchanged PDF-style name. It treats
    `Umsatzdetails` as a bank document title and guards against transaction
    counterparty, amount, upload timestamp and redaction placeholders leaking
    into the name. The approved benchmark set is now 35 fixtures.
  - The ING PDF has no text layer, and OCR can corrupt the second German IBAN
    (`DEG9 Z001...`). The domain entity detector now has a full German IBAN
    regex plus a narrow OCR-confusion fallback so both IBAN-like spans can be
    highlighted while keeping arbitrary codes out.
  - Local QA automation exists for Rafael's scan batches:
    `scripts/export_ocr_qa_from_device.ps1` pulls the debug Room DB through ADB
    and emits redacted OCR/Smart Markdown + JSON under `qa_ocr_exports/`, so
    fixture candidates no longer require manual screenshot OCR copying.
  - The first exporter-driven scan fixture is approved:
    `en_ing_fatca_crs_monitor_001`. It keeps noisy ING FATCA/CRS as `TAX`
    with `ING FATCA CRS Self-certification`, blocks date-of-birth leakage into
    the name, and prevents `ref`/`no` regexes from capturing word fragments like
    `ered`, `for` or `tionality2`. The approved benchmark set is now 36 fixtures.
  - The second exporter-driven scan fixture is approved:
    `pl_big_infomonitor_monitor_001`. It keeps BIG InfoMonitor as an official
    debt-registry letter despite bank/account wording, and date extraction now
    prefers Polish issue-place dates (`Warszawa, 27 czerwca 2024 r.`) over
    postal-stamp dates (`2024-07-01`). The approved benchmark set is now 37
    fixtures.
  - Rafael's four-scan exporter batch is approved:
    `pl_zbk_media_settlement_monitor_001`,
    `pl_poczta_polska_authorization_monitor_001`,
    `pl_zkm_payment_notice_monitor_001`, and
    `pl_interrisk_home_insurance_monitor_001`. It adds gates for degraded
    Poczta Polska authorization OCR, ZBK housing/media naming, ZKM payment
    notice date/reference priority and InterRisk policy naming. The approved
    benchmark set is now 41 fixtures.
  - Narrow fixes from that batch: noisy `pelnonmocnictno pocztowe` now maps to
    `OFFICIAL_LETTER` / `Pelnomocnictwo pocztowe`; InterRisk no longer leaks
    the label `seria` as a document number; date ranking scores multiple dates
    in one OCR line so `wezwanie ... data` beats later cash-receipt dates and
    insurance periods keep the start date.
  - Multilingual OCR P1 closure is implemented and closed in Notion:
    synthetic FR/ES/IT/PT/NL fixture coverage now adds invoice, receipt, bank,
    tax, insurance and silent OTHER negatives for each new language. The
    benchmark gates require each new language to cover all six expected types,
    keep OTHER below visible Smart suggestion, and keep p95 <= 25 ms. Current
    baseline: 74/74 approved fixtures passing with by_language={de=12, en=11,
    es=6, fr=6, it=6, nl=6, pl=21, pt=6}.
    The newest DE real fixtures are redacted dental invoices from phone smoke
    QA, covering invoice-vs-medical/bank context, invoice-date selection and
    redacted address/person issuer noise. Phone DB QA also added a redacted
    Agentur-fur-Arbeit job-proposal fixture so footer bank details do not turn
    work letters into bank documents.
  - Follow-up: harden QA exporter redaction. The current report redacts some
    long uppercase/address fragments as `REDACTED_IBAN`; app-side entity
    detection is stricter, but QA artifacts should align with it.
  - Done locally: QA exporter redaction now requires valid IBAN checksum for
    normal IBANs, keeps the narrow German OCR-confused IBAN fallback, and adds
    explicit person/address redaction for Rafael's scan QA. It is covered by
    `scripts/test_export_ocr_qa_from_db.py`.
  - PostScan Smart hints now show the suggested document name before proposed
    folder text, and the primary action applies the name before offering folder
    creation. This fixes the mismatch where Detail could accept a suggested
    name but the after-scan review made that suggestion too easy to miss.
- OCR P0 first guardrails committed in `7dbc73c`:
  `OcrRenderPolicy` now owns OCR bitmap sizing with unit coverage, and repository
  tests protect the OCR status/analysis contract so non-`DONE` states clear
  stale Smart metadata while atomic success still writes text/status/analysis
  together.
- Full app audit checkpoint from 2026-05-24:
  - Multi-agent review covered security, privacy, architecture, UI/UX, product
    quality, QA and release readiness. New Notion cards were added under
    `Audyt aplikacji 2026-05-24`.
- Release blockers are now explicit and narrower: replace fake billing/Pro
  toggles before release, verify no hidden entitlement bypass remains in release
  builds, keep pending-vs-committed scan/import semantics covered by QA,
  re-check large PDF memory/page/file-size guards for import/OCR/signing, keep
  release builds free of debug-only LiteRT/model assets unless explicitly
  approved, and run final Error States Map plus full P6 QA shortly before
  deployment.
  - Important P1 follow-ups now focus on release confidence rather than
    re-deciding completed architecture: real-phone OCR v1 smoke, privacy-safe QA
    exporter parity as new fixture types appear, focused `.bdbak` backup/restore
    smoke, splitting the largest Compose screens, shared token reconciliation
    and instrumented smoke tests.

## Current Principle

BeamDocs should become a polished, local-first document desk:

- scan/import quickly
- organize privately on-device
- suggest names and folders without pretending to be perfect
- learn from explicit user choices
- make Pro feel useful through speed, scale, signatures, Smart Organization and
  privacy-focused workflows

## Phase 1 - Document Intelligence V4.0 - Done

Status: implemented and verified. Keep this section as historical implementation
context, not as active work.

Goal completed: local folder learning was added, then major Document
Intelligence expansion was paused.

Scope:
- Add Local Correction Memory for folder suggestions.
- Learn from explicit user actions only.
- Use `analysisType + normalizedIssuer` as the V4.0 key.
- Do not use title-based memory yet.
- Do not add LLM, fuzzy matching or local ML yet.
- Keep the feature silent in UI for now.

Implementation shape:
- New Room table: `document_correction_preferences`.
- Database version: 9.
- Migration: `MIGRATION_8_9`.
- Non-null key columns:
  - `analysisType`
  - `normalizedIssuerKey`
  - `normalizedTitleKey`, fixed to `__NONE__` in V4.0
  - `folderId`
- Atomic SQLite upsert:
  - insert first use with `count = 1`
  - on conflict increment `count` and update `lastUsedAt`
- Separate `CorrectionMemoryRepository`.
- `MIN_WRITE_CONFIDENCE = 0.4f`.
- `MIN_SUGGESTION_COUNT = 2`.
- Skip `OTHER`, empty issuer and low-confidence cases.
- Skip bulk-move learning in V4.0.

Suggestion order:

```text
Correction Memory: analysisType + normalizedIssuer
-> existing category folder preference
-> category alias/default folder
-> no folder
```

Verification:
- Normalizer tests.
- DAO atomic increment/ranking tests.
- Repository confidence/count tests.
- Regression tests for existing Document Intelligence fixtures.
- Full Kotlin compile and unit tests.

Definition of done:
- A BNP/Panda-style issuer choice can be learned after repeated explicit folder
  decisions.
- Existing category preference behavior still works.
- No new UI is required.
- Changes are committed before moving on.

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
`docs/codex/OCR_NAMING_FOLDER_QUALITY_PLAN.md` (closed 2026-10-05); the "Next"
items 21-22 below were taken over by those plans.

Source: Rafael review and multi-agent analysis on 2026-05-24. Track active
execution in Notion under the new Polish OCR/Smart cards.

Product principle:
- If BeamDocs advertises OCR, Smart names, categories and folders, the app must
  either recognize documents well or communicate uncertainty honestly.
- Basic OCR can stay useful for Free users, but Pro Smart automation must not
  look magical when the underlying confidence is weak.

P0 scope:
- Render PDF pages for OCR with adaptive quality instead of a fixed ~1200px
  long-edge bitmap in `OcrManager`.
- Add safe preprocessing before ML Kit: white background, grayscale/contrast and
  optional light sharpening with memory guards.
- Make OCR text, analysis metadata and `DONE` status consistent for UI
  observers; avoid a finished OCR state without coherent Smart metadata.
- Add WorkManager backoff/attempt handling and clearer final failure behavior.
- Fix `IGNORED_PHRASES` so noise sections do not still score document types.
- Gate confidence so issuer/date cannot rescue a weak type into a confident
  Smart suggestion.

Implemented P0 baseline:
- `OcrRenderPolicy` centralizes OCR bitmap sizing and is covered by
  `OcrRenderPolicyTest` for low-resolution upscaling, normal document target
  sizing and max-pixel memory guard.
- `OcrManager` delegates sizing to that policy; current behavior is measured
  and test-protected before further ML Kit preprocessing changes.
- `OcrImagePreprocessor` now owns OCR bitmap cleanup after PDF render: white
  background, row-by-row grayscale conversion, robust histogram tone mapping and
  conservative contrast. The pure tone-mapping behavior is covered by
  `OcrImagePreprocessorTest`.
- `DocumentsRepositoryImplTest` now protects status/analysis consistency:
  non-`DONE` status updates clear `category`, `suggestedName` and all
  `analysis*` fields; partial OCR failures can keep readable text without stale
  Smart metadata; successful OCR+analysis remains atomic via
  `updateOcrSuccessWithAnalysis(...)`.

Next P0 steps:
1. Done locally: worker logic moved into pure `OcrWorkProcessor`, with
   `OcrTextExtractor` and `DocumentIntelligenceAnalyzer` interfaces. Unit tests
   cover success, no text, extract null, partial page failure, analyzer
   exception, transient retry and final failure.
2. Done locally: added `getDocumentFlow(id)` through DAO/repository and moved
   PostScanReview / Detail away from `delay(1500)` polling. `DocumentDetailViewModel`
   now observes a single document Flow and receives OCR/status/Smart updates
   from Room.
3. Done locally: preprocessing/render tuning has a focused preprocessor and
   targeted OCR unit tests.
4. Done locally: PostScanReview distinguishes full OCR failure from partial
   readable text, while Smart suggestions remain gated until OCR is reliable.
5. Done locally: OCR Flow observation has a sanitized `OcrFlowObserver` trail
   for render, preprocess, recognition, retry, partial failure and analysis
   boundaries.
6. Done locally: ML Kit block/line layout is preserved in
   `OcrExtractionResult` and passed to Smart as structured `OcrDocumentText`.
7. Done locally: `DocumentEntityExtractor` uses structured layout in issuer
   and date ranking, preferring top-page/top-block lines and labelled dates
   while penalizing table-like lower blocks.
8. Done locally: the benchmark now has three approved synthetic table-heavy
   fixtures across EN/DE/PL. Current expected behavior is medium-confidence
   but correct issuer/date/name, with table rows forbidden in names.
9. Done locally: added Rafael's first real monitor-scan invoice OCR fixture
   (`pl_deo_monitor_invoice_001`) and normalized the leading `ntaxo` OCR variant
   to issuer `Intaxo`, preventing weak `Usugowa DEO` from becoming the name.
10. Done locally: added Rafael's second real monitor-scan housing-fee OCR
    fixture (`pl_housing_monitor_bank_false_positive_001`) and made housing-fee
    evidence outrank a generic `Konto bankowe` mention, with compact date
    parsing for `01.022023r`.
11. Done locally: adjusted PostScan Smart hint priority so suggested names are
    visible/actionable before proposed folder creation, matching Detail's Smart
    suggestion behavior.
12. Done locally: added Rafael's third real monitor-scan ING transaction details
    fixture (`de_ing_umsatzdetails_monitor_001`) and mapped `Umsatzdetails` to
    a bank document title so the suggested name becomes `ING Umsatzdetails
    2020-12-07`.
13. Done locally: reviewed the ING PDF and confirmed it has no extractable text
    layer; added German IBAN entity detection hardening for OCR-confused IBANs
    such as `DEG9 Z001...` so the second IBAN-like span is not missed.
14. Done locally: added and smoke-tested an ADB-based OCR QA exporter for
    connected debug devices, producing redacted Markdown/JSON from `scanner_db`.
15. Done locally: used the exporter on Rafael's first new scan and added
    `en_ing_fatca_crs_monitor_001`, fixing date-of-birth leakage and false
    reference extraction from noisy English words.
16. Done locally: used the exporter on Rafael's second new scan and added
    `pl_big_infomonitor_monitor_001`, fixing Polish issue-place date extraction
    so official letters prefer `Warszawa, 27 czerwca 2024 r.` over postal dates.
17. Done locally: used the exporter on Rafael's four-scan batch and added ZBK,
    Poczta Polska, ZKM and InterRisk monitor fixtures. Benchmark is 41/41.
18. Done locally: tightened QA exporter redaction so real IBANs require checksum,
    German OCR-confused IBANs stay supported, and person/address patterns are
    explicitly redacted instead of being accidentally hidden by broad IBAN logic.
19. Done locally: first PostScanReview / Detail UX polish slice. Smart
    suggestions now show calm user-facing copy with the proposed name as the
    main value and recognized type/folder as secondary context; Detail uses the
    same confidence gate as PostScanReview. The OCR viewer keeps reading,
    selection, copy-all and subtle entity highlights, but no longer shows an
    entity-count/debug summary strip.
20. Done locally after 2026-05-28 phone QA: fixed duplicate document thumbnails
    found after 7 rapid scans. `PdfFileManager.generateThumbnail()` now creates
    unique thumbnail files, document rename refreshes the thumbnail, and
    repository reads repair existing duplicate `thumbnailUri` values. Added a
    Notion QA card and pushed the fix to PR #4.
21. Next: Smart naming-policy polish from the same QA batch. Known examples:
    remove noisy suffixes such as `erred` and `seria`, and avoid mixed-language
    names like Polish ZBK/ZKM documents labelled with `Housing Fees` or
    `Invoice` unless that is intentionally localized by UI.
22. Then: continue PostScanReview / Detail visual/device QA, then move to the
    next UX polish item. Add more real fixtures only when a new scan exposes a
    concrete recognition bug.

P1 scope:
- Keep structured ML Kit line/block information in a runtime model and use it
  for issuer/title/date extraction where it improves accuracy.
- For imported digital PDFs, try local native text extraction before OCR
  rasterization; OCR remains fallback for scanned/image-only pages.
- Treat document language as independent from the app locale. Start with PL,
  DE and EN classifier/entity fixtures and keep the design open for additional
  languages.
- Avoid awkward mixed-language suggested names. Prefer neutral stable naming or
  map document type labels at the UI layer when language-specific text is shown.
- Tighten PostScanReview/Detail UX: show confident recognition only above the
  right threshold, use possible-suggestion language for medium confidence, and
  disable/hide copy actions when there is no OCR text.

P2 QA scope:
- Build fixtures and benchmarks for degraded OCR, small-font invoices, receipts,
  housing-fee tables, bank documents with personal-data sections, and OTHER
  documents with issuer/date that must not produce aggressive suggestions.
- Include PL/DE/EN fixtures for the main advertised categories so OCR quality
  and Smart recognition are not accidentally tuned only to Polish documents.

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

Implementation order:
1. Done: add `document_intelligence_manifest.csv` for OCR fixtures with expected type,
   category, issuer, title, date, name include/exclude checks, confidence
   bounds, language, quality, source kind, label status and privacy level.
2. Done: convert fixture tests to the manifest and keep current approved cases passing
   before refactoring behavior.
3. Done: extract shared `RecognitionThresholds` for hidden / possible / detected
   states (`<0.40`, `0.40-0.69`, `>=0.70`) so UI, naming and foldering use the
   same confidence contract.
4. Done: extract `DocumentNamingPolicy`: official letters/forms with a recognized
   title should omit scan dates; invoice/bank/receipt-like documents may keep
   dates when useful; section labels such as `DANE WIERZYCIELA` must not become
   titles.
5. Done: introduce `OcrDocumentText` as the stable input model, initially wrapping
   current cleaned OCR text and later carrying ML Kit page/block/line metadata.
6. Partly done: introduce `DocumentCandidateExtractor`; candidates carry type
   scores, extracted entities, evidence and penalties so cases can rank as "a
   bit bank-like, but strongly official letter" instead of relying on
   single-pass keyword wins.
7. Done locally: introduced `DocumentUnderstandingEngine` as the
   fusion/confidence layer over deterministic candidates and future model
   signals.
8. Done locally: added smart-only benchmark reporting without full OCR text in
   logs.
9. Done locally: added the shadow model boundary and rules-vs-model benchmark
   columns. The default model classifier returns no signal until a real local
   asset exists.
10. Done locally: expanded benchmark fixtures to 25 and added quality gates for
   per-language coverage, degraded OCR, OTHER false-visible protection and
   high-confidence failures.
11. Next: train or source a small redacted-fixture-compatible local
   TFLite/LiteRT document-type classifier, add it at
   `models/document_type_v1.tflite`, and keep it in shadow mode until benchmark
   data proves an improvement.
12. Done locally: added latency/report polish to the Smart benchmark and a p95
   latency gate for the local Smart-only pipeline.
13. Done locally: added Rafael's redacted real OCR fixture pack for insurance,
   housing/media settlement, payment/invoice proof and ING-DiBa bank-letter OCR.
14. Later only after shadow benchmark gains are proven: add fusion scoring and
   finally a debug/internal `hybridEnabled` rollout.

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

Home quick-action follow-up:
- Decision from 2026-05-25 UI/UX audit follow-up: do not add bottom navigation
  for now. Keep Home/Documents as the scanner-first document hub. Folders stay
  contextual through chips/sections/sheets; the next Home pass should simplify
  the current hub rather than replacing it with `Documents / Folders / More`.
- Populated Home now uses a subtle bottom dock with only the main Scan document
  CTA. Do not restore Import, Folder or Sign as bottom dock actions unless the
  product direction changes again.
- PDF import belongs in the Home top navigation and empty-state secondary CTA.
  Folder creation belongs in the folder/filter chip flow. Sign belongs in
  explicit document/detail/signature flows and must never sign an arbitrary
  first/last document implicitly.

Home polish checkpoint - 2026-05-19:
- Empty/start Home, populated Home spacing, recent-document cards, quick-action
  contrast and localized compact quick-action labels are now the active visual
  baseline for this branch.
- Keep the first-start empty screen only for a truly empty workspace. When the
  last document is deleted but folders still exist, keep the populated Home
  shell so the user's workspace context does not disappear.

Design audit checkpoint - 2026-05-23:
- Treat `design/beamdocs-design-canvas-v5-polish.html` and the v4/v5 app-style
  canvases as the current visual target, not as literal copy. The direction is
  teal-first, local-first, compact, practical and premium without becoming a
  marketing landing page.
- Home is closest to the intended product. Paywall, PostScanReview, Detail,
  Sign and Settings still need to be brought into the same design generation.
- Highest-risk mismatch: `PaywallScreen` currently uses hardcoded dark/blue
  styling and should be brought into the BeamDocs token system before deeper
  polish.
- Product correctness issue: Home "Recent documents" must mean recent documents
  globally. It must not filter to `folderId == null`; unfiled is a filter/chip,
  not the definition of recent.
- Shared component need: avoid four equal action columns on compact screens.
  Add or reuse an adaptive action pattern such as `BeamActionGrid` /
  `BeamQuickActions` that can become 2x2 or vertical on narrow phones and larger
  font scales.
- Shared status need: continue moving OCR/signature/folder/pro status UI toward
  semantic Beam components instead of local colors, hardcoded alpha values and
  one-off chips.
- Shared modal need: all bottom sheets, centered dialogs and action surfaces
  should converge on a Beam sheet/dialog system. Tracked in Notion as
  `Beam sheet/dialog system consistency`
  (`https://www.notion.so/36c14d57d6ef817380cbf7b889dbbb10`). Scope includes
  add/replace signature, delete confirmations, new folder/rename, selection,
  sort, move-to-folder, Settings language/theme and the future OCR viewer
  full-screen variant. Use shared primitives for sheet header, drag handle,
  radius, spacing, primary/secondary/destructive actions and PL/DE/150% checks.

### P0 - Design System & Tokens - Completed

Status: completed in `dc68d43` and follow-up cleanup in `64abc4e`. Do not redo
P0/P0a; use the new tokens/components as the baseline for later Phase 3 work.

Audit reference (2026-05-17): hardcoded `dp` / touch-target sweep across 141
`.kt` files. Tokens exist in `BeamUi.kt` but are not applied consistently;
~180–220 real fixes (excluding spacers, `strokeWidth`, decorative icons).

Existing tokens to use (do not re-invent local values):

```text
BeamUi.space4 … space48
BeamUi.minTouchTarget = 48.dp
BeamUi.iconSm / iconMd / iconLg
BeamRadius.xs … sheet, pill
```

Scope:
- Extend `BeamUi.kt` with missing UI/layout tokens:
  - `itemSpacing`
  - `compactSpacing`
  - `chipHeight`
  - `listRowMinHeight`
  - `fabPadding`
  - `thumbnailSize`
  - `statusChipHeight`
- Keep the existing palette for now; evaluate color polish after the layout
  hierarchy is fixed.
- Consider a small shared composable e.g. `BeamIconButton` (min touch target +
  icon size token) to stop regressions on icon-only actions.

Definition of done:
- Home refactor can be built mostly from shared tokens.
- New components do not introduce accidental spacing/radius patterns.

### P0a - Critical Touch Targets - Completed

Status: completed. The real interactive targets in detail OCR/actions,
post-scan OCR retry, settings icon surfaces and signature placement/actions now
use at least 48dp. Keep the table below as the original audit reference only.

Problem: clickable elements visually below 44–48dp minimum (Material / WCAG).

| File | Issue | Priority |
|------|--------|----------|
| `DetailOcrSection.kt` | Refresh icon 14dp + clickable | Critical |
| `DetailDangerZone.kt` | Delete icon 18dp, no 48dp wrapper | Critical |
| `SignDocumentScreen.kt` | clickable ~16dp | Critical |
| `DocumentActionsSection.kt` | Share/Edit/Move icons 18dp | High |
| `HomeTopBar.kt` | control 34dp | High |
| `SettingsScreen.kt` | two icons 42dp | High |
| `InlineOcrRetry.kt` | retry icons 16/18dp | High |
| `FolderPickerSheet.kt` | folder row icon 22dp (if clickable) | Medium |
| `SignatureCompactRow.kt` | icon 22dp (if clickable) | Medium |
| `SmartHintSurface.kt` | hint icons 18/28dp (if clickable) | Medium |

Audit correction after implementation:
- `HomeTopBar.kt` 34dp was the decorative app/logo surface, while Settings uses
  a normal `IconButton`.
- `SettingsScreen.kt` row icons were decorative inside 72dp rows; they were
  still visually aligned to `BeamUi.minTouchTarget` as polish.
- `DetailDangerZone.kt`, `DocumentActionsSection.kt` and `InlineOcrRetry.kt`
  were fixed by enforcing minimum height on the actual buttons, not by making
  decorative icons individually clickable.
- `SignDocumentScreen.kt` was fixed by wrapping the signature image/corners in a
  transparent min-48dp drag target while keeping PDF coordinates based on the
  visual signature size.

Pattern:

```kotlin
// Before: Icon(…, Modifier.size(14.dp).clickable { … })
// After:
Box(
    modifier = Modifier.size(BeamUi.minTouchTarget).clickable { onRetry() },
    contentAlignment = Alignment.Center
) {
    Icon(…, modifier = Modifier.size(BeamUi.iconMd))
}
```

Definition of done:
- All listed critical/high targets use at least `BeamUi.minTouchTarget`.
- Decorative icons without `.clickable` may stay small.
- Manual spot-check on device: Refresh, Delete, retry OCR, Settings, Home top
  bar, sign screen controls.

### P0b - Hardcoded dp → Token Refactor (by file priority) - Incremental

Status: open, incremental. P0b should happen while touching each screen in
P1/P2/P3/P4/P5. Do not block product flow work on a repo-wide dp sweep.
Slices 01-06 are implemented and accepted as of 2026-06-01; keep the parent
P0b card open for future touched-file cleanup instead of reopening completed
slice work.

Top files by violation count (spacing + radius + icon sizes — not spacers-only):

| File | ~hardcoded dp | Notes |
|------|----------------|--------|
| `DocumentsScreen.kt` | 73 | Urgent — do during P1 Home split where possible |
| `SettingsScreen.kt` | 64 | `640.dp` → `maxContentWidthMedium`; `99.dp` → `BeamRadius.pill` |
| `SignDocumentScreen.kt` | 30 | After P0a |
| `DetailOcrSection.kt` | 25 | Pair with P0a |
| `DetailSmartSuggestionSection.kt` | 23 | |
| `PaywallScreen.kt` | 23 | Pair with P5 |
| `MySignatureSection.kt` | 16 | |
| `FolderOptionsBottomSheet.kt` | 16 | |
| `FolderPickerSheet.kt` | 15 | |
| `ViewSelector.kt` | 14 | |

Common mappings:

| Hardcoded | Token |
|-----------|--------|
| 4–48 spacing | `BeamUi.space*` |
| 6/8 radius | `BeamRadius.xs` / `sm` |
| 12/16/20 radius | `BeamRadius.md` / `lg` / `xl` |
| 16/20/24 icons | `BeamUi.iconSm` / `Md` / `Lg` |
| 64/72 thumbnails | `BeamUi.thumbnailCompact` / `Medium` |

Explicitly OK (no change required):
- `Spacer` width/height
- `strokeWidth`, `BorderStroke(1.dp)`
- `Icon` without `.clickable` (status/decoration)
- `999.dp` pill radius (= `BeamRadius.pill`)
- small `CircularProgressIndicator` loaders

Definition of done:
- No new hardcoded layout `dp` in touched Phase 3 screens except documented
  exceptions.
- Top 4 files refactored; remaining files tracked or cleaned when edited.

Estimated effort (audit): ~7 dev-days total. P0a is already done; remaining
effort should be folded into later feature/refactor commits.

### P1 - Home Implementation & Component Split - Implemented

Status: implemented across `64abc4e` and `7e0effb`, then manually verified by
the user on 2026-05-17. Treat this as the current baseline, not work to redo.

Scope:
- Decompose `documents/ui/list/home/` into focused, product-named components:
  - `HomeTopBar.kt`: BeamDocs title, static Pro badge, Settings.
  - `HomeSearchRow.kt`: primary search entry below the header.
  - `HomeQuickFilters.kt`: visible views with counts.
  - `RecentDocumentsSection.kt`: 3-5 recent documents and "See all".
  - `HomeDocumentRow.kt`: thumbnail, title, metadata, folder/status chips.
  - `FoldersSection.kt`: folder list and secondary "New folder" action.
  - `HomeFolderRow.kt`: folder row with count and overflow.
  - `HomeEmptyState.kt`: compact empty state inside the hub layout.
  - `AddSourceSheet.kt`: source selection opened by the FAB.
- Keep route/state wiring in `DocumentsRoute.kt`.
- Keep main composition in `HomeDashboardContent.kt`.
- `DocumentsScreen.kt` has been reduced toward screen-shell responsibility:
  header, list and document card UI now live in focused `components/` files.
- Quick filters on Home are intentional shortcuts into the filtered list view;
  Home chips render neutral state, while the active filter is shown in the list
  header / view selector.

Target Home structure:

```text
BeamDocs + PRO + Settings
Search row
Quick filters
Recent documents / empty content
Folders
Extended FAB: Scan
```

Done:
- Home no longer feels like a landing page.
- Empty and populated Home share the same structural hierarchy.
- Important actions are scannable and not visually competing.
- `HomeDashboardContent` is now mainly orchestration/layout.
- `HomeTopBar`, `HomeSearchRow`, `HomeQuickFilters`,
  `RecentDocumentsSection`, `HomeDocumentRow`, `FoldersSection`,
  `HomeFolderRow`, `HomeEmptyState` and `AddSourceSheet` are wired from stable
  state/actions.
- `DocumentsHeaderToolbar`, `DocumentsList` and `DocumentCard` are extracted
  into `documents/ui/list/components/`.
- Compile and unit tests passed after extraction.
- Manual app check passed after the split.

Remaining P1/P2-adjacent follow-up:
- Run Polish/German screenshot QA before deeper P2/P3 work if visual polish is
  changed again.
- Correct Home recent documents so the section uses the actual recent document
  list, not only unfiled documents. Keep unfiled count and navigation inside the
  relevant chip/filter.
- Review the Home import affordance. The secondary import action should read as
  PDF import, not a generic attachment.
- Replace brittle bottom padding values for the bottom action dock with a
  token/inset-driven approach when touching Home layout again.

### P2 - Search, Filters & Retrieval States

Status: completed. Commit `b0cb6c1` fixed the reported search-empty rendering
bug and reduced list flicker when clearing search. Commit `cab2b96` completed
the remaining P2 filter state wiring for Home quick filters and list retrieval
states. Compile/unit tests passed and the flow was smoke-tested on device.

Scope:
- Make `HomeSearchRow` the primary search entry.
- Remove or rewire the old top-bar search icon so it is not a dead/duplicated
  action.
- Search state includes back, focus, clear, results and empty result state.
- Quick filters are visible on Home with counts:
  - All
  - To sign
  - Unfiled
  - This month
  - Receipts
  - Invoices
- Use stable models and keys only:
  - `QuickFilter`
  - category keys
  - `folderId`
  - `requiresSignature`
- Free users can search saved OCR text; do not restore a Pro-only OCR search hint.

Definition of done:
- Search always produces a visible state change. Search with no matches now
  shows a centered empty state instead of a blank screen.
- Empty search/filter states include a clear reset action.
- No behavior depends on translated labels.
- Home quick filters route through stable `QuickFilter` values and the list
  header / view selector / empty states now correctly reflect `To sign` and
  `Unfiled` in addition to date/category filters.

### P3 - Primary Scan Flow Cleanup

Status: implemented and user-verified on device. BeamDocs should behave like a fast scanner app: tap Scan ->
scanner opens. This supersedes the older idea that the main FAB must open a
three-option add-source sheet before normal scanning.

Implemented so far:
- Home FAB now dispatches `ScanClick` directly and uses the scan label.
- `ScanClick` already starts ML Kit with `requiresSignature = false`.
- PDF import is available from Home as a secondary icon action and from the
  empty-state secondary CTA.
- `compileDebugKotlin` passed after the wiring change.
- User device check confirmed that the primary Scan action opens ML Kit
  immediately.

Scope:
- Extended FAB / primary CTA label: `Scan` / localized equivalent.
- Primary Home scan action opens ML Kit Scanner immediately, with no mandatory
  bottom sheet before normal scanning.
- PDF import remains available as a secondary action, not as a blocker in front
  of the main scan flow.
- Do not make `Scan to sign` a primary source option. Normal scan stays normal;
  signing is offered after save from document menu/detail.
- Keep `AddSourceSheet` only if still useful as a secondary/menu surface; it is
  not the default path for the primary Scan action.
- Free signature route goes to paywall before entering the sign editor after
  save, not by asking every normal scan whether it is a signature workflow.
- Do not set `requiresSignature` during a normal scan. Signature state belongs
  to post-save document actions unless the user explicitly chooses to sign.
- "New folder" becomes a secondary action in `FoldersSection`, not a competing
  primary tile.
- Folder/document overflow actions should have meaningful accessibility labels.
- Scanner entry (ML Kit): treat as Phase 3 UX — consider manual capture default,
  clearer escape from aggressive auto-capture, pre-scan mode hint when feasible
  within ML Kit constraints.

Definition of done:
- The primary action scans immediately.
- PDF import is still discoverable without slowing normal scanning.
- Signature intent is handled after save via document menu/detail, not as a
  question on every scan.
- Folder management remains accessible but visually secondary.
- Polish/German labels fit and do not leak English.

### P4 - PostScanReview: Check, Decide, Save

Status 2026-10-21: superseded by `docs/codex/POSTSCAN_SMART_REVIEW_PLAN.md`
(closed 2026-07-31) and `docs/codex/POSTSCAN_INTUITIVE_REVIEW_PLAN.md`
(slices 0-5 done); the current PostScan contract is in `BeamDocs_App_Flow.md`
and `BeamDocs_UI_System.md`. The text below is history.

Original status: in progress. First slice implemented: preview is clickable, quick
actions are visible under preview, normal review no longer asks about
signatures, and Discard uses explicit confirmation before deleting the pending
scan.
Flow P0 implemented on 2026-05-25: scan/import rows are hidden pending documents
until `Save document`; Home/list/search/folder counts exclude pending rows;
discard/back from pending review prompts before deleting the draft; scan quota is
counted on commit, not on initial capture.
Flow P1 cleanup implemented on 2026-05-25: OCR scheduling is centralized behind
`OcrScheduler`, discard/delete cancels the document's unique OCR work before
deleting files, and Home/list startup removes hidden pending drafts older than
24 hours.
Second slice implemented and manually verified on device: Smart suggestions are
consolidated into one calm `Sugestie BeamDocs` / `BeamDocs suggestions` card
with recognized type, suggested name, proposed folder and the relevant actions.
Third slice implemented: Preview opens a full-screen in-app BeamDocs preview
dialog with first-page PDF rendering plus Share and Print actions in the top
bar.
2026-05-24 v3 visual pass implemented: scan review uses the v3 palette,
larger fixed-height preview, compact OCR/status treatment and pill-shaped
sticky save action. Compile passed; final screenshot/font-scale QA remains.
Design audit follow-up from 2026-05-23: the current concept is correct, but the
action hierarchy still needs a resilience pass. Avoid making Preview, Share,
Print and Discard look like four equally important actions on compact screens.
Discard should read as a protected/destructive escape path, not as a normal
utility action.

Product role:
- PostScanReview answers: **Is this scan OK, and what do you want to do with it?**
- User mental model: scan is ready -> preview/share/print/discard if needed ->
  name/folder -> save only when intended.
- OCR runs in the background and must not block review or quick actions.

Scope:
- Rework `PostScanReviewScreen` around:
  - `PostScanTopBar`
  - large `DocumentPreviewCard` with tap-to-open full preview
  - `PostScanQuickActionsRow`: Preview, Share, Print, Discard
  - `OcrMetadataRow`: compact OCR/status + date/page metadata
  - `DocumentNameSection`
  - `FolderSection`
  - one consolidated `SmartSuggestionCard`
  - sticky `SaveDocumentBottomBar`
  - `DiscardScanDialog`
  - `FullDocumentPreviewScreen`
- Implemented in slice 1:
  - clickable preview currently opens the existing PDF viewer intent
  - quick actions: Preview, Share, Print, Discard
  - Discard confirmation deletes the pending document and returns to documents
  - Save document remains the only sticky bottom CTA
  - normal scans save with `requiresSignature = false`
  - consolidated SmartSuggestionCard replaces stacked log-like smart hints
  - full-screen in-app preview dialog renders the first PDF page and keeps
    Share/Print available
- Use **Discard**, not **Delete**, before the user intentionally saves the scan.
  Confirm with copy similar to: "This scan will not be saved in BeamDocs."
- Remove the normal "document to sign" section from PostScanReview. Signing is
  handled after save through document menu/detail.
- Add full document preview:
  - top bar with back, Share, Print and overflow if needed
  - zoomable/full PDF preview where feasible
  - optional page indicator (`Page 1 of N`)
- Quick actions sit under the preview. Sticky bottom remains dedicated to the
  primary save action.
- Quick actions must be PL/DE/font-scale safe. Prefer an adaptive action grid,
  wrapped row, or overflow pattern over four fixed equal columns when labels do
  not fit cleanly.
- The Smart suggestion card should stay calm and local-first: recognized type,
  suggested name, proposed folder and a subtle trust note that processing is
  local. Avoid magical/AI-heavy language unless a real feature requires it.
- Smart suggestions should be one calm card, not multiple log-like messages:
  recognized type/name/folder suggestion, with actions such as `Use folder` and
  `Undo name`.
- Folder row should show proposed folder directly, e.g. `Taxes` + `Suggested`,
  instead of forcing the user to connect separate messages.
- Human-readable smart names should prefer:
  `Document type - place/company - year`, not raw OCR titles.
- Bottom content padding must account for the sticky CTA so content is never
  clipped on small/tall devices.
- Free users: show basic OCR status; gate Smart automation copy without making
  the screen feel like a paywall trap after work is done.
- Show page count when multi-page (Pro): e.g. `3 strony zeskanowane`.
- Polish Polish strings:
  - `Utworz` -> `Utwórz`
  - `Nie udalo sie` -> `Nie udało się`
  - similar missing diacritics found during the pass.

Definition of done:
- User can preview, share, print or discard immediately after scanning.
- Save is intentional; unsaved/pending scan cleanup is correct when discarded.
- Primary save action is visible and not clipped.
- User feels control, not "waiting on OCR".
- Smart suggestions help without dominating the screen.
- Large imported PDFs are usable.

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
(#199, which retired signed copies) replaced this scope.

Scope:
- First-time signing: if no saved signature, show a short guided step (scan or
  gallery — **not** finger drawing) before the full placement editor.
- On compact screens, signature source actions should wrap or stack. Do not use
  three equal one-line buttons if German or large font scale can clip them.
- Reuse saved signature prominently (`Use saved signature` / Settings sync).
- After signed copy is saved: success feedback with **Open** and **Share**
  (snackbar or light sheet) plus copy that the original is unchanged.
- Consider grouping original vs signed copy on the list (later polish; not
  blocking P3b).

Definition of done:
- New Pro user can complete first signature without guessing the editor.
- Post-sign flow reinforces trust (copy saved, original untouched).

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

Suggested commit strategy from current branch state:
1. Done: `BeamUi` tokens + P0a critical touch targets (`dc68d43`).
2. Started: Home component split and shared adaptive components (`64abc4e`).
3. Done: P1 Home behavior/component split and manual QA (`7e0effb`).
4. Done: P2 Home search + quick filters polish (`b0cb6c1`, `cab2b96`).
5. Done: P3 primary Scan opens ML Kit directly; PDF import becomes secondary.
6. Next after the 2026-05-23 audit: Paywall v6 outcome rewrite + copy
   corrections.
7. Done in the 2026-05-24 v3 pass: Home bottom dock cleanup; the dock now only
   contains Scan, with Import in top navigation and Folder/Sign contextual.
8. Continue P4/PostScan or Detail polish only when a specific product issue is
   found; do not run broad screenshot QA until final hardening.
9. Then: Signature first-time + post-sign success.
11. Then: Settings trust/privacy ordering.
12. Then: Error states map + strings, kept focused to concrete failure paths.
13. Last before release: full P6 QA Matrix and QA fixes.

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
