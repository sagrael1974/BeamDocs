# BeamDocs Product And Architecture Brief

Last updated: 2026-06-22

Historical snapshot, not maintained. Current product decisions live in
`BeamDocs_Project_Memory.md`, the module map in `ARCHITECTURE.md`. Where this
brief disagrees with them, they win.

This document is a compact reviewer brief for BeamDocs. It describes the
current Android app, the privacy/local-first assumptions, the Android-only MVP
decision, the main architecture risks, and the most important files/modules to
inspect when reviewing the APK codebase.

Use it together with:

- `BeamDocs_Project_Memory.md`
- `BeamDocs_Development_Rules.md`
- `BeamDocs_Security_Privacy_Architecture.md`
- `BeamDocs_App_Flow.md`
- `ARCHITECTURE.md`

## Product Description

BeamDocs is an Android-only, privacy-first local PDF scanner, organizer and
signing app for everyday personal paperwork: invoices, receipts, contracts, tax
documents, housing letters, insurance documents, bank paperwork, notes and
similar files.

The core user loop is:

```text
Home -> Scan/Import -> PostScanReview -> Save -> List/Detail/Sign
```

The main product promise is:

- Fast scan or PDF import into a local PDF.
- Private by default: document files, OCR, Smart Organization, signatures and
  metadata stay on the device.
- Useful free version; Pro adds scale, speed and automation rather than basic
  access.
- OCR and Smart suggestions are local, confidence-based and reversible.
- Signing creates a new signed copy and never overwrites the original document.
- Backup/restore is explicit and user-controlled, not hidden cloud sync.

Primary product surfaces:

- `Home / Documents`: document hub, scan FAB, import action, search, filters,
  recent documents and due-date preview.
- `PostScanReview`: review-first decision screen before a scan/import becomes
  a committed library document.
- `Document Detail`: saved-document workspace with local PDF viewer, share,
  OCR text, folder movement, due dates, signing and explicit external open.
- `Settings`: language/theme, privacy, data/backup, App Lock, signature
  settings and Pro entry points.
- `Paywall`: Pro boundary for scan scale, signatures, folders and automation.

## Privacy And Local-First Assumptions

BeamDocs should be safe for sensitive personal documents without requiring a
BeamDocs account, cloud OCR, cloud PDF processing or analytics SDKs.

Current privacy assumptions:

- No BeamDocs document cloud.
- No required account for the core scan/import/save workflow.
- No broad storage permission as a workaround for Android picker behavior.
- Scan uses Google ML Kit Document Scanner through the local Android scanner
  flow.
- OCR uses local ML Kit Text Recognition and local document intelligence.
- New PDFs, thumbnails and OCR/Smart artifact payloads go through
  `SecureDocumentStore`.
- Encrypted local storage and `.bdbak` encrypted backup/restore are current
  trust-layer baseline behavior.
- Share/open/print uses narrow FileProvider exposure with read-only grants.
- Export/backup uses user-selected SAF destinations.
- Logs and diagnostics must not contain OCR text, document titles, folder
  names, file names, paths, SAF URIs, entity values, signatures or passwords.
- App Lock is a UI/lifecycle/screenshot gate, not the encryption boundary.
  Encrypted storage is the at-rest boundary.

Sensitive data categories:

- PDF binaries, rendered page images and thumbnails.
- OCR text, canonical OCR layout, FTS content and Smart metadata.
- Document titles, folder names, reminders and correction memory.
- SAF URIs, local paths, FileProvider targets and backup destinations.
- Signature images and placement artifacts.
- Backup passwords, salts, nonces and archive entries.

Important privacy rule for reviewers: a change can compile and still be
unacceptable if it leaks sensitive values through logs, navigation args,
`SavedStateHandle`, Room, DataStore, debug strings, generated QA artifacts or
FileProvider roots.

## Android-Only MVP Decision

BeamDocs MVP is intentionally Android-only.

Reasons:

- The core value depends on Android-native document capture, SAF, FileProvider,
  WorkManager, Room, biometric/device credential flows and local PDF rendering.
- The privacy promise is stronger and easier to verify with a single local
  platform boundary.
- The current release risk is in scan/import/review/save reliability,
  encrypted storage, backup/restore, App Lock, billing boundaries and large PDF
  handling, not in cross-platform reach.
- Kotlin + Jetpack Compose + modular Gradle is the production architecture for
  this APK.

Out of scope for MVP unless Rafael explicitly changes product direction:

- iOS, desktop or web clients.
- BeamDocs account, cloud sync or document upload.
- Cloud OCR, remote PDF cleanup or remote Smart Organization.
- Tracking SDKs, Crashlytics, analytics pipelines or broad telemetry.
- Broad storage permissions or custom all-files PDF browsers.

## Current Architecture Diagnosis

The architecture is no longer a simple monolith. It has a modular Gradle shape:

```text
:app
:core:*
:domain:*
:data:*
:feature:*
:ui:document-contract
:test-utils:*
```

The direction is healthy: domain modules own JVM-safe contracts, data modules
own Android/data implementations, feature modules own UI/ViewModels, and `:app`
owns root navigation, DI aggregation and worker wiring.

The main architectural risks are practical, not theoretical:

1. Scan/import review is still the most complex flow.
   `PendingScanSession` is the right long-term direction, but it currently
   bridges staged sessions, WorkManager finalization, hidden pending document
   rows, OCR enqueue, root handoff UI and the legacy `postScanReview/{id}` route.
   Reviewers should focus on idempotency, cleanup, restart recovery, double-save
   prevention, quota counting and no raw path/URI leakage.

2. The `:app` module remains a large composition root.
   This is expected for the current stage, but it still wires Room, workers,
   DI bindings, security gate, billing boundary, navigation and some legacy
   app-local use cases. Reviewers should guard against feature logic drifting
   back into app shell.

3. Some feature surfaces are large and sensitive.
   PostScanReview, Detail, PDF Viewer, Settings/Backup and Sign Document combine
   UI complexity with privacy-sensitive state. Reviewers should look for
   ViewModels owning platform details, composables doing business logic, unsafe
   UI state strings and large-font/localization regressions.

4. Storage/readable-cache behavior is a privacy and correctness hotspot.
   Encrypted storage is baseline, but Android render/share/OCR paths need
   readable temp files. The cache policy must keep opaque names, TTL/fingerprint
   checks, single-flight materialization, background/App Lock cleanup and narrow
   FileProvider roots.

5. Backup/restore is high risk because it handles untrusted input and data
   safety.
   Wrong password, tamper, corruption, interruption, partial commit and
   merge-as-new behavior are release-grade concerns.

6. Billing/Pro is a release boundary.
   Debug QA overrides may exist, but release builds must not include hidden Pro
   toggles, fake purchase success or manual entitlement mutation.

7. OCR/Smart Recognition should remain honest and local.
   Smart suggestions must stay confidence-gated. Release must not package
   debug-only model/runtime assets unless a later explicit decision approves it.
   Raw OCR/entity data must stay out of logs, diagnostics and benchmark reports.

8. UI polish is real product risk.
   BeamDocs is document-heavy and multilingual. Polish/German strings and
   150%/200% font scale can break compact surfaces. Reviewers should treat
   accessibility and large-font behavior as release quality, not cosmetic work.

## Audit Closure Checklist

Current audit posture as of 2026-06-22:

- [x] Modular direction gates exist for module dependencies, feature/data
  imports, domain JVM purity, release entitlement bypasses and feature
  ViewModel platform boundaries.
- [x] Pending scan sessions, hidden pending row visibility, finalization,
  restart recovery and cleanup are implemented as the current scan/import
  review foundation.
- [x] FileProvider remains intentionally narrow. `SecureDocumentRead` is the
  conscious compatibility exception for validated readable PDFs, with
  canonical-root validation, PDF-only exposure, `ClipData`, read-only grants and
  no broad/root/thumbnail/global-cache paths.
- [x] `ScanViewModel` scan launch is now a clean UI effect boundary:
  `ScanUiEffect.LaunchScanner(pageLimit)` carries only launch parameters.
  App Shell owns the Activity Result launcher, asks `:core:scanner` for the
  platform launch request, maps `ActivityResult` through the scanner adapter and
  then calls `ScanViewModel.onScannerResult(ScannerResult)`.
  `ScannerResult.PdfReady` exposes only `OperationalUri`, not raw Android `Uri`,
  so scan feature entrypoints stay inside the operational URI boundary.
- [x] Signature ViewModel hotspot cleanup is closed: the explicit ViewModel
  platform-boundary exceptions were removed because preview decoding and
  signed-copy path orchestration now live behind signing use cases.
- [ ] P3 package allowlist cleanup remains follow-up hygiene, not a
  release-blocking rebuild, unless a touched slice makes one entry easy and
  safe to remove.
- [ ] Release/privacy QA remains open: billing fail-closed release boundary,
  privacy/static gates, FileProvider review, debug-only asset exclusion and
  device smoke for scan/import/review/save.

## Most Important Modules To Inspect

### App Shell And Composition Root

- `app/src/main/java/com/rafaelpaula/beamdocs/MainActivity.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/ScannerApp.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/navigation/NavGraph.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/navigation/AppDestinations.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/navigation/ScanReviewTransitionPolicy.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/core/di/` — seven thematic Hilt
  modules (`DatabaseModule`, `PlatformModule`, `RepositoryModule`,
  `ArtifactModule`, `SecureStorageModule`, `SchedulerModule`, `OcrScanModule`)
  plus `BillingModule`

Review focus: route ownership, scan handoff state, DI boundaries, worker wiring,
release-safe billing, and no feature/data leakage into the app shell beyond
composition responsibilities.

### Scan, Import And Pending Review

- `core/scanner/src/main/java/com/rafaelpaula/beamdocs/scanner/scannerapi/ScannerClient.kt`
- `core/scanner/src/main/java/com/rafaelpaula/beamdocs/scanner/scannerapi/ScannerOptionsFactory.kt`
- `feature/scan/src/main/java/com/rafaelpaula/beamdocs/scanner/ui/ScanViewModel.kt`
- `feature/scan/src/main/java/com/rafaelpaula/beamdocs/scanner/usecase/CreatePendingScanSessionUseCase.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/data/worker/FinalizePendingScanSessionUseCase.kt`
- `domain/documents/src/main/java/com/rafaelpaula/beamdocs/documents/domain/model/PendingScanSession.kt`
- `domain/documents/src/main/java/com/rafaelpaula/beamdocs/documents/domain/repository/PendingScanSessionRepository.kt`
- `data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/repository/PendingScanSessionRepositoryImpl.kt`
- `data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/local/PendingScanSessionDao.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/data/worker/PendingScanSessionFinalizeWorker.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/data/worker/WorkManagerPendingScanSessionFinalizeScheduler.kt`
- `feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewSessionRoute.kt`
- `feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewSessionViewModel.kt`
- `feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/FinalizePendingScanSessionUseCase.kt`
- `feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/DiscardPendingScanSessionUseCase.kt`
- `feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/CompletePendingScanSessionReviewUseCase.kt`
- `feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewHandoffSurface.kt`

Review focus: session IDs only in routes, no raw URI/path leakage, staged PDF
cleanup, finalization idempotency, restart recovery, hidden pending row
visibility, OCR cancellation on discard, and save-vs-finalize semantics.

### Documents, Room And Repository Boundary

- `domain/documents/src/main/java/com/rafaelpaula/beamdocs/documents/domain/repository/`:
  the document roles `DocumentQueries`, `DocumentCommands`, `DocumentCreation`,
  `PendingDocuments`, `DocumentOcrState`, `DocumentDeletion` and
  `DocumentMaintenance`; all but `DocumentDeletion` are implemented by the one
  `@Singleton` `DocumentsRepositoryImpl`, and `DocumentDeletion` by the
  `@Singleton` `DocumentDeletionImpl` beside it
- `domain/documents/src/main/java/com/rafaelpaula/beamdocs/documents/domain/model/DocumentItem.kt`
- `data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/local/AppDatabase.kt`
- `data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/local/DocumentsDao.kt`
- `data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/local/DocumentEntity.kt`
- `data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/local/DocumentMappers.kt`
- `data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/repository/DocumentsRepositoryImpl.kt`
- `data/documents/schemas/com.rafaelpaula.beamdocs.documents.data.local.AppDatabase/19.json`

Review focus: Room migration safety, hidden pending documents staying hidden,
read APIs staying side-effect free, secure refs rather than raw public paths,
thumbnail resolution off Main, and no sensitive inline OCR/Smart payloads for
new writes.

### Secure Storage, PDF, Share And Viewer

- `core/storage/src/main/java/com/rafaelpaula/beamdocs/core/file/SecureDocumentStore.kt`
- `core/storage/src/main/java/com/rafaelpaula/beamdocs/core/file/EncryptedSecureDocumentStore.kt`
- `core/storage/src/main/java/com/rafaelpaula/beamdocs/core/file/SecureDocumentStoreFactory.kt`
- `core/storage/src/main/java/com/rafaelpaula/beamdocs/core/file/ShareManager.kt`
- `core/storage/src/main/java/com/rafaelpaula/beamdocs/core/file/PdfViewerSessionManager.kt`
- `feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/viewer/PdfViewerRoute.kt`
- `feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/viewer/PdfViewerViewModel.kt`

Review focus: encrypted at-rest storage, readable cache lifecycle, FileProvider
root validation, PDF-only read grants, viewer session cleanup on background/App
Lock, renderer bounds and large PDF behavior.

### OCR, Smart Naming And Smart Recognition

- `data/ocr/src/main/java/com/rafaelpaula/beamdocs/ocr/data/worker/OcrWorker.kt`
- `data/ocr/src/main/java/com/rafaelpaula/beamdocs/ocr/data/worker/OcrWorkProcessor.kt`
- `data/ocr/src/main/java/com/rafaelpaula/beamdocs/ocr/data/worker/WorkManagerOcrScheduler.kt`
- `data/ocr/src/main/java/com/rafaelpaula/beamdocs/ocr/data/OcrManager.kt`
- `data/ocr/src/main/java/com/rafaelpaula/beamdocs/ocr/data/OcrRenderPolicy.kt`
- `domain/ocr/src/main/java/com/rafaelpaula/beamdocs/core/ocr/CanonicalOcrLayout.kt`
- `domain/documents/src/main/java/com/rafaelpaula/beamdocs/documents/domain/intelligence/DocumentIntelligenceAnalyzer.kt`
- `domain/documents/src/main/java/com/rafaelpaula/beamdocs/documents/domain/intelligence/DocumentUnderstandingEngine.kt`
- `domain/documents/src/main/java/com/rafaelpaula/beamdocs/documents/domain/naming/DocumentNamingContracts.kt`
- `domain/documents/src/main/java/com/rafaelpaula/beamdocs/documents/domain/naming/extractors/LayoutAwareFieldExtractors.kt`
- `domain/documents/src/main/java/com/rafaelpaula/beamdocs/documents/domain/naming/SmartNamingShadowStatsRecorder.kt`

Review focus: local-only OCR, no raw OCR/entity logging, typed failures,
partial OCR handling, confidence-gated suggestions, privacy-safe name
generation, release/debug model boundary and benchmark/export redaction.

### Document UI Surfaces

- `feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentsRoute.kt`
- `feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/DocumentsViewModel.kt`
- `feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/home/HomeDashboardContent.kt`
- `feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailScreen.kt`
- `feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/DocumentDetailViewModel.kt`
- `feature/postscan/src/main/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewScreen.kt`
- `ui/document-contract/src/main/java/com/rafaelpaula/beamdocs/documents/ui/contract/DocumentDetailController.kt`
- `ui/document-contract/src/main/java/com/rafaelpaula/beamdocs/documents/ui/contract/DocumentDetailUiState.kt`
- `ui/document-contract/src/main/java/com/rafaelpaula/beamdocs/documents/ui/contract/DocumentDetailUiModel.kt`
- `core/ui/src/main/java/com/rafaelpaula/beamdocs/core/ui/theme/BeamUi.kt`

Review focus: Compose state ownership, no business logic in composables, no raw
sensitive values in UI state/debug strings, large-font behavior, PL/DE copy
length, stable lazy-list keys and responsive document-heavy layouts.

### Backup, Restore And SAF Export

- `data/backup/src/main/java/com/rafaelpaula/beamdocs/backup/data/BdbakFormat.kt`
- `data/backup/src/main/java/com/rafaelpaula/beamdocs/backup/data/BdbakRestoreStager.kt`
- `data/backup/src/main/java/com/rafaelpaula/beamdocs/backup/data/BackupManifestBuilder.kt`
- `data/backup/src/main/java/com/rafaelpaula/beamdocs/backup/data/ManualBackupManifestCodec.kt`
- `data/backup/src/main/java/com/rafaelpaula/beamdocs/backup/data/AutoBackupManifestCodec.kt`
- `data/backup/src/main/java/com/rafaelpaula/beamdocs/backup/data/ExternalPdfBackupWriter.kt`
- `data/backup/src/main/java/com/rafaelpaula/beamdocs/backup/data/ExternalPdfBackupReader.kt`
- `data/backup/src/main/java/com/rafaelpaula/beamdocs/backup/data/usecase/RunEncryptedBackupUseCase.kt`
- `data/backup/src/main/java/com/rafaelpaula/beamdocs/backup/data/usecase/RunEncryptedRestoreUseCase.kt`
- `data/backup/src/main/java/com/rafaelpaula/beamdocs/backup/data/usecase/CommitBdbakRestoreUseCase.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/domain/export/SavePdfToDestinationUseCase.kt`

Review focus: SAF permission handling, archive bounds, wrong-password/tamper
behavior, prepare-then-commit restore, merge-as-new semantics, no OCR/entity/
signature/billing/DataStore leakage in manifests, and no data loss on failure.

### Security, App Lock, Privacy Types And Billing

- `core/privacy/src/main/java/com/rafaelpaula/beamdocs/core/privacy/PrivacyLogger.kt`
- `core/privacy/src/main/java/com/rafaelpaula/beamdocs/core/privacy/PrivacyMetadata.kt`
- `core/privacy/src/main/java/com/rafaelpaula/beamdocs/core/privacy/SafeErrorCode.kt`
- `core/privacy/src/main/java/com/rafaelpaula/beamdocs/core/privacy/OperationalUri.kt`
- `core/security/src/main/java/com/rafaelpaula/beamdocs/core/security/BeamSecurityPolicy.kt`
- `core/security/src/main/java/com/rafaelpaula/beamdocs/core/security/SensitiveOperationCacheCleaner.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/core/security/AppLockGate.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/core/security/AppLockViewModel.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/core/security/SecureWindowEffect.kt`
- `core/common/src/main/java/com/rafaelpaula/beamdocs/core/billing/ProAccessManager.kt`
- `core/common/src/main/java/com/rafaelpaula/beamdocs/core/billing/ProEntitlementDebugController.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/core/billing/LocalProAccessManager.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/core/billing/LocalProEntitlementDebugController.kt`
- `app/src/main/java/com/rafaelpaula/beamdocs/paywall/ui/PaywallScreen.kt`

Review focus: privacy-safe logs, App Lock lifecycle behavior, secure-window
coverage, cache cleanup on background, release-invisible debug overrides and
fail-closed Pro behavior.

### Signatures

- `domain/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/domain/repository/PdfSigningRepository.kt`
- `data/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/data/SignatureRepository.kt`
- `data/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/data/PdfSigningRepository.kt`
- `feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/usecase/LoadSigningSessionUseCase.kt`
- `feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/usecase/SaveSignedCopyUseCase.kt`
- `feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SignDocumentScreen.kt`
- `feature/signatures/src/main/java/com/rafaelpaula/beamdocs/signatures/ui/SignDocumentViewModel.kt`

Review focus: no original overwrite, Pro gate stability, signature image
privacy, placement math, signed-copy storage through `SecureDocumentStore`, and
large-font/bottom-action ergonomics.

## High-Value Tests And Gates

Start with these when reviewing architecture or release readiness:

- `app/src/test/java/com/rafaelpaula/beamdocs/architecture/ModuleDependencyDirectionTest.kt`
- `core/privacy/src/test/java/com/rafaelpaula/beamdocs/core/privacy/PrivacyLoggingStaticTest.kt`
- `app/src/test/java/com/rafaelpaula/beamdocs/core/privacy/PrivacyBaselineConfigTest.kt`
- `app/src/test/java/com/rafaelpaula/beamdocs/core/privacy/FileProviderHardeningConfigTest.kt`
- `app/src/test/java/com/rafaelpaula/beamdocs/core/privacy/SecureDocumentStoreBoundaryTest.kt`
- `app/src/test/java/com/rafaelpaula/beamdocs/core/billing/ReleaseBillingBoundaryTest.kt`
- `data/documents/src/androidTest/java/com/rafaelpaula/beamdocs/documents/data/local/AppDatabaseMigrationTest.kt`
- `data/documents/src/androidTest/java/com/rafaelpaula/beamdocs/documents/data/local/DocumentsDaoPendingVisibilityTest.kt`
- `feature/postscan/src/test/java/com/rafaelpaula/beamdocs/documents/ui/postscan/PostScanReviewSessionViewModelTest.kt`
- `feature/postscan/src/test/java/com/rafaelpaula/beamdocs/documents/ui/postscan/FinalizePendingScanSessionUseCaseTest.kt`
- `feature/postscan/src/test/java/com/rafaelpaula/beamdocs/documents/ui/postscan/DiscardPendingScanSessionUseCaseTest.kt`
- `data/ocr/src/test/java/com/rafaelpaula/beamdocs/ocr/data/worker/OcrWorkProcessorTest.kt`
- `core/storage/src/test/java/com/rafaelpaula/beamdocs/core/file/EncryptedSecureDocumentStoreTest.kt`
- `core/storage/src/test/java/com/rafaelpaula/beamdocs/core/file/ShareManagerTest.kt`
- `data/backup/src/test/java/com/rafaelpaula/beamdocs/backup/data/BdbakArchiveCodecTest.kt`
- `data/backup/src/test/java/com/rafaelpaula/beamdocs/backup/data/BdbakRestoreStagerTest.kt`
- `data/backup/src/test/java/com/rafaelpaula/beamdocs/backup/data/usecase/CommitBdbakRestoreUseCaseTest.kt`

Default documentation verification:

```powershell
git diff --check
```

Default meaningful Android code verification:

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"; $env:ANDROID_SDK_ROOT=$env:ANDROID_HOME; .\gradlew.bat :app:compileDebugKotlin --console=plain
git diff --check
```

## Reviewer Questions

When reviewing BeamDocs, ask these first:

- Does the change preserve local-first behavior?
- Does it keep raw document content, OCR, paths, URIs, titles and entity values
  out of logs, nav args, saved state, Room/DataStore and diagnostics?
- Does scan/import still have a recoverable path through cancel, failure,
  restart, discard and save?
- Can any double-tap, retry, rotation or WorkManager rerun double-create,
  double-save, double-count quota or delete the wrong artifact?
- Are FileProvider grants narrow, PDF-only and read-only?
- Does backup/restore fail without data loss on wrong password, tamper,
  corruption or interruption?
- Is Pro behavior fail-closed in release?
- Are Polish/German and 150%/200% font scale still usable on touched screens?
- Did the change stay inside the intended module boundary?
