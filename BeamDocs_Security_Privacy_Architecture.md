# BeamDocs Security And Privacy Architecture

Last updated: 2026-06-18

This file is the security and privacy source of truth for BeamDocs. It defines
the trust model, sensitive data boundaries, privacy-first architecture program,
security checklist and release gates for local-first document handling.

Use this file together with:

- `AGENTS.md` for operating rules and scope discipline.
- `BeamDocs_Project_Memory.md` for current product decisions.
- `BeamDocs_App_Flow.md` when a security/privacy change touches a user flow.
- `BeamDocs_Roadmap.md` for sequencing.

This file does not introduce new product scope by itself. Security work must
preserve existing BeamDocs behavior unless a slice explicitly changes it.

---

## Security North Star

BeamDocs should be safe to use for sensitive personal paperwork without asking
users to trust a BeamDocs cloud, account or remote document processor.

Core security promise:

- Documents stay local unless the user explicitly exports, shares or backs them
  up to a destination they choose.
- OCR and Smart Organization stay on device.
- Google ML Kit Document Scanner and Text Recognition are accepted local
  processing dependencies for the current scanner/OCR baseline. They currently
  bring Google/Firebase component discovery and DataTransport runtime classes
  transitively, but BeamDocs must not add direct Firebase, Crashlytics,
  analytics or DataTransport dependencies, and the app must continue removing
  `INTERNET` and `ACCESS_NETWORK_STATE` from the merged manifest.
  `:app:verifyReleasePrivacy` (build-logic `ReleasePrivacyRules`) enforces this
  on what ships: the merged release manifest holds exactly the allow-listed
  permissions, Firebase, DataTransport and Play services are pinned to the
  artifacts ML Kit brings today, only ML Kit may depend on Firebase or
  DataTransport, and every other dependency group is allow-listed. It sees
  resolved modules only: a local `files(...)` dependency and a new artifact
  inside an allowed group need review.
- Free remains useful; Pro adds speed, scale, signatures and organization power
  without dark patterns.
- Sensitive data must not leak through logs, UI state, navigation, persistence,
  temporary files, FileProvider exposure or diagnostics.

When security and convenience conflict, prefer privacy, data safety and honest
local-first behavior.

---

## Protected Assets

Treat these assets as sensitive in code, tests, logs, generated files, QA
artifacts and documentation.

| Asset | Examples | Required handling |
| --- | --- | --- |
| Document binaries | PDFs, imports, signed copies, temporary exports. | App-private storage or explicit user-chosen SAF destination. |
| Page images and thumbnails | Rendered pages, Home/List thumbnails, preview images. | Same sensitivity as document content. |
| OCR text and artifacts | Raw OCR text, canonical layout JSON, snippets, FTS data. | Local only; never log raw values. Since szukaj-b P5 (2026-12-19) one line of recognised text is shown on Search result lists; see Privacy Types And Logger baseline. |
| Smart metadata | Issuer, dates, amounts, document type evidence, confidence evidence. | Use stable keys; never log entity values. |
| User metadata | Titles, folder names, reminders, correction memory. | Avoid logs and crash/debug strings. |
| Notifications | Due-date notification titles, body text, lock-screen previews. | Privacy-aware copy only; no raw OCR, entity values, paths, URIs, backup details or technical errors. |
| SAF URIs and local paths | Source/destination URIs, internal files, share targets. | Operational boundary only; do not persist raw values. |
| Signatures | Saved signature images, placement artifacts, signed-copy temp data. | Local/private; Pro gate must remain stable; feature UI uses contracts while `:data:signatures` owns Android storage/processing. Every signature file write runs under one lock in `SignatureFileWriter` and replaces its target atomically from an encrypted staging file, so a failed or cancelled replacement keeps the previous saved signature. A new signature's PNG is encrypted while it is being compressed and is never written to disk in plaintext. |
| Backup material | Manifests, salts, nonces, password-derived keys, archive entries. | Versioned, bounded, validated and privacy-safe. |
| Error details | Exceptions, parser failures, crypto failures, restore failures. | Map to safe error codes and user-safe copy. |

---

## Threat Model

BeamDocs should be designed against realistic mobile threats:

- Another app or file picker provider observing files, paths or shared grants.
- Android system backup copying private data unexpectedly.
- Logs, crash reports or debug exports containing document content.
- Lock-screen notifications exposing more document context than the user
  expects.
- Persisted raw SAF URIs or local paths leaking through Room, DataStore,
  `SavedStateHandle`, navigation args or UI state strings.
- Malicious, corrupted or oversized PDFs and backup archives.
- Partial backup/restore/migration commits causing data loss or inconsistent
  document state.
- App Lock bypass through lifecycle, recents, deep links or background resume.
- Key invalidation after device credential or biometric changes.
- Future contributors accidentally adding analytics, cloud processing or broad
  storage permissions.

Out of scope unless explicitly approved:

- BeamDocs cloud document sync.
- Required account login.
- Cloud OCR or remote PDF processing.
- Enterprise threat models such as rooted-device forensic resistance as a
  release blocker. Rooted-device behavior can be documented as a limitation.

---

## Security Boundaries

### Storage Boundary

- Document envelope reads use reusable, geometrically grown output buffers and
  explicit GCM `doFinal` authentication. Failed decryption removes its unpublished
  plaintext output; callers expose a readable cache entry only after success.
  This preserves V1/V2 compatibility and avoids Android CipherInputStream's
  repeated allocation of a growing message-sized buffer (2026-09-13).
- Pending-session finalization (SEC2h-b, 2026-11-24) renders the thumbnail
  from the staged scan first, then copies the staged PDF and the render in one
  journalled commit: both refs are reserved and journalled under one intent
  before the first copy, and the row that names them closes the journal in the
  same transaction. Every failing or cancelled exit retires the reserved refs
  and their copies through the commit rollback, or leaves journal rows the
  recovery pass retires after the grace window; the staged input is never
  deleted by finalization, and the plaintext render is discarded in a
  non-cancellable context. A missing thumbnail still saves the document with a
  PDF-only commit, inside the same transaction as the session claim. The only
  finalization log is the renderer's `SafeErrorCode` for a missing preview;
  commit failures reach the caller as a result and log no ref, path or value.
  Contract `PendingScanDocumentWriter` (port in `:domain:documents`, owner
  `PendingScanDocumentRegistrar` in `:data:documents`; SEC2h-0, SEC2h-b;
  written down in K2a, 2026-11-24):
  - **Purpose:** turn a finalized review session into a document that owns
    encrypted copies of its PDF and preview, without losing the scan on any
    failure.
  - **Invariants:** (1) the preview is rendered first and best effort: no
    render still saves a PDF-only document inside the session-claim
    transaction; (2) PDF and render go through one journalled commit (commit
    journal contract in `BeamDocs_Project_Memory.md`), and the document PDF
    reads back as the staged plaintext; (3) finalization copies the staged
    input and never deletes it; (4) every failing or cancelled exit before the
    row retires the reserved refs and copies, or leaves journal rows recovery
    retires after the grace window; (5) a cancellation after the row committed
    keeps the document and its PDF (SEC2h-0); (6) the plaintext render is
    discarded on every path; (7) (observed) an existing row answers first and
    reserves nothing, and of two concurrent finalizers the loser gets the
    winner's row and only its own artifacts are taken back; (8) (observed) a
    PDF that could not be reserved or copied is `PdfUnavailable`, a failed
    thumbnail copy or a declined row is `NotWritten`; (9) the renderer's
    `SafeErrorCode` is the only finalization log.
  - **Consumers:** `FinalizePendingScanSessionUseCase` (`:app`), bound in
    `:app` `ArtifactModule`. Test doubles: a Mockito mock in
    `FinalizePendingScanSessionUseCaseTest`; `PendingScanRegistrarFixture`
    builds the registrar's own collaborators.
  - **Tests:** (1) `PendingScanDocumentRegistrarTest` "no render still saves
    the document with a pdf-only commit", `DocumentArtifactCommitterTest`
    "missing thumbnail still rolls back a declined session claim"; (2)
    `PendingScanDocumentRegistrarTest` "the staged pdf and its render are
    committed as refs in one commit", `PendingScanFinalizeJournalAndroidTest`
    `aFinalizedScanOwnsItsCopiesAndLeavesTheStagedScanUnchanged` and
    `aFinalizedScanPdfReadsBackAsTheStagedPlaintext`; (3)
    `aDeclinedRowRetiresTheCopiedPdfAndKeepsTheStagedScan`,
    `PendingScanDocumentRegistrarJournalTest` "a copy that throws cancellation
    retires the reserved refs and leaves the staged scan"; (4) same class "a
    failure after the insert rolls the row back and takes the copies back",
    "cancellation after the reservation committed leaves journal rows for
    recovery" and "finalize journals the pdf and a restart recovers it after
    the grace window", `aProcessDeathMidFinalizeIsRecoveredAfterTheGraceWindow`;
    (5) "cancellation after the row committed with a thumbnail keeps the
    document pdf", "cancellation after the row committed without a thumbnail
    keeps the document pdf", `PendingScanDocumentRegistrarAndroidTest`
    `aCancellationAfterTheRowCommittedKeepsTheDocumentPdfReadable`; (6) the
    tests of (2) and (4) assert the render is gone; (7)
    `PendingScanDocumentRegistrarTest` "an existing row answers first and
    reserves nothing" and "a lost race returns the canonical row and takes back
    only the losing artifacts",
    `twoConcurrentFinalizersLeaveOneCanonicalDocumentAndNoLosingArtifacts`; (8)
    "a pdf copy failure is pdf unavailable", "a reservation failure is pdf
    unavailable", "a thumbnail copy failure is not written" and "a declined row
    is not written and takes back every copy"; (9) no dedicated test, review
    checks it.
- Retention of abandoned scans (2026-10-26, C0.2): once its retention window
  has passed and its active lease has expired, an abandoned scan is released
  by the next cleanup pass that succeeds: its staged PDF is deleted and then
  its session row. A pass whose deletion fails, is cancelled or leaves the file
  behind keeps the row and a ref that still names the file, so a later pass
  retries; nothing is dropped while a file it names may remain. Cleanup runs
  from the documents list at startup, not on a timer, and opening the session
  before cleanup claims it restarts its window. Windows and the claim/release
  order are owned by `BeamDocs_App_Flow.md` (pending scan sessions).

- New local document files, generated thumbnails and canonical OCR/Smart
  artifact payloads must go through `SecureDocumentStore`, which is owned by
  `:core:storage`.
  Contract `SecureDocumentStore.deleteArtifact` (owner `:core:storage`,
  implementation `EncryptedSecureDocumentStore`; SEC2c; written down in K2a,
  2026-11-24):
  - **Purpose:** tell a caller whether an artifact file is really gone, so a
    durable cleanup signal (journal row, registry row, counted leftover) is
    dropped only when nothing is left behind.
  - **Invariants:** (1) the answer follows the end state, not the delete call:
    a file already missing, removed by another cleaner, or gone although the
    delete threw is `true`; (2) a file that stays, a throwing delete that
    leaves it, a non-empty directory or an unreadable end state is `false`;
    (3) a `false` logs one safe code and no path, a file missing on entry logs
    nothing; (4) (observed) the readable cache copy of an encrypted PDF or
    thumbnail is forgotten even when the deletion fails; (5) a caller holding
    a durable signal keeps it on `false`: recovery keeps its journal row,
    auto-restore counts the source as left over, the thumbnail replacer
    reports the render once, the orphan thumbnail sweep does not count it
    removed.
  - **Consumers:** `ArtifactCommitJournalRecovery`, `DocumentArtifactCommitter`,
    `A4CopyRegistrar`, `DocumentThumbnailReplacer`,
    `PendingScanThumbnailRenderer`, `AndroidPdfScanEnhancer`,
    `AndroidScanPdfOptimizer` (`:data:documents`), `RunAutoRestoreUseCase`
    (`:data:backup`), `RevisionSigningSeams` (`:data:signatures`), and
    `FileSystemOrphanThumbnailStore` (`:core:storage`) through the store. Test
    doubles: `FakeSecureDocumentStore` (`:data:documents`) and inline doubles
    in eleven test files, most of which answer `true` unconditionally.
  - **Tests:** (1) `EncryptedSecureDocumentStoreDeleteTest` "a source missing
    on entry is gone without a log", "a file another cleaner removed while
    delete answered false is gone without a log" and "a delete that throws
    after the file went is gone without a log"; (2) "a file that stays is not
    gone and logs only the safe code", "a delete that throws and leaves the
    file is not gone", "a non-empty directory on the real filesystem is not
    gone" and "an end-state check that throws is not gone and logs the safe
    code"; (3) the log assertions of (1) and (2); (4) "an encrypted pdf whose
    deletion fails still forgets its readable pdf cache", "an encrypted
    thumbnail whose deletion throws still forgets its readable thumbnail
    cache" and "a source missing on entry forgets no readable cache"; (5)
    `ArtifactCommitJournalRecoveryTest` "a file that will not delete leaves a
    claimed ref and the journal row", `RunAutoRestoreUseCaseTest` "a source the
    store reports as remaining is counted as left over",
    `DocumentThumbnailReplacerTest` "a release that leaves the render behind
    reports it once", `OrphanThumbnailSweepTest` "a deletion the store cannot
    confirm is counted and not reported as removed" and
    `FileSystemOrphanThumbnailStoreTest` "a deletion that leaves the file
    behind is not confirmed".
  Contract `SecureDocumentStore.deleteTextArtifact` (owner `:core:storage`,
  implementation `EncryptedSecureDocumentStore` through
  `SecureTextArtifactFiles`; SEC2j, 2026-11-24):
  - **Purpose:** tell the OCR result write and the deletion tail whether a
    stored OCR text file is gone, with the same end-state answer as
    `deleteArtifact`, so a file that stays is counted and left to the orphan
    text sweep instead of being forgotten silently.
  - **Invariants:** (1) a blank value, a value that names no file, a missing
    file, or a file gone although the delete answered `false` or threw is
    `true` without a log; (2) a value naming an existing file that is not an
    encrypted text artifact (inline text, a legacy or corrupt value) is never
    deleted and is `true` without a log (ruling O1: not this store's to
    remove); (3) an encrypted file that stays, a throwing delete that leaves
    it, or an end state that cannot be read is `false` with the one safe code
    `secure_text_artifact_delete_failed` and no path, document id or kind;
    (4) a text write that fails after part of its encrypted file is on disk
    returns no ref, logs `secure_text_artifact_write_failed` and, only when its
    cleanup cannot remove the file, the code of (3); the name still carries the
    document id, so the orphan text sweep takes the file; (5) a `false` never
    fails an OCR result: the write settles every file, counts the ones that
    stay in one `ocr_result_file_delete_failed` line (count only) and returns
    its own outcome.
  - **Consumers:** `DocumentOcrStateImpl` (OCR result settle) and
    `DocumentDeletionCoordinator` (deletion tail, answer unused: the sweep
    backs it) in `:data:documents`. Test doubles: `FakeSecureDocumentStore`
    (`:data:documents`) and inline doubles in eleven test files, which throw
    for a text call they do not support (K3a) or record it and answer `true`.
  - **Tests:** (1) `SecureTextArtifactDeleteEndStateTest` "an encrypted
    artifact that goes is gone without a log", "a blank value, a value naming
    no file and a missing file are gone without a log", "a file another
    cleaner removed while delete answered false is gone without a log" and "a
    delete that throws after the file went is gone without a log"; (2) "an
    existing file that is not an encrypted text artifact is kept and answers
    true without a log"; (3) "an encrypted artifact that stays is not gone and
    logs only the safe code", "a delete that throws and leaves the file is not
    gone" and "an end state that cannot be read is not gone and logs the safe
    code"; (4) "a partial encrypted file a failed write cannot remove is
    reported by code only", "a partial encrypted file the failed write removes
    leaves nothing and no delete code", and `OrphanTextArtifactSweepTest` "a
    partial file left by a failed write goes once the write is no longer
    live"; (5) `DocumentsRepositoryOcrWriteOutcomeTest`
    `aCommittedResultWhoseEarlierFilesStayStillSucceedsAndCountsThemOnce`,
    `aFailedWriteWhoseNewFilesStayReportsItsOwnFailureAndCountsThem` and
    `aSettleThatDeletesEverythingLogsNothing`.
- Room should store stable IDs, metadata, status and logical refs, not new raw
  public paths or raw artifact payloads.
- The encrypted store keeps new PDFs, thumbnails and OCR artifact payloads in
  app-private encrypted files. UI display may materialize short-lived decrypted
  PDF/thumbnail cache copies only for the current operation or short reusable
  read window. Reusable readable PDFs must use opaque cache names, source
  fingerprints, TTL bounds no longer than the store readable-cache policy,
  per-ref single-flight and background/App Lock cleanup. Freshly secured PDFs
  may seed this readable cache from the just-processed plaintext before the
  plaintext source is deleted, but the seeded file must follow the same opaque
  naming, fingerprint, TTL and cleanup rules as decrypted cache misses. Internal
  encrypted PDF read scopes, including OCR, validation, backup/export, signing
  and thumbnail generation, may reuse this same fingerprinted readable cache
  instead of producing independent per-operation decrypted temp files.
  Thumbnail readable copies must stay under `cacheDir/SecureThumbnailRead` and
  outside FileProvider roots; readable PDF copies may use the existing narrow
  `cacheDir/SecureDocumentRead` FileProvider root only after canonical-root and
  PDF validation.
- Readable operation caches are not the at-rest encryption boundary. They are
  short-lived compatibility/cache artifacts for Android renderers, share/open
  intents, OCR artifact reads and external scanner UI. `cacheDir/SecureDocumentRead`,
  `cacheDir/SecureThumbnailRead`, root OCR text-artifact temp files and ML Kit
  scanner cache such as `cacheDir/mlkit_docscan_ui_client` are aggressively
  cleared when the app backgrounds into App Lock, not only by TTL cleanup. ML
  Kit scanner cache cleanup is skipped while a scanner flow is active so the
  external scan activity is not disrupted.
- The first-page preview cache (`cacheDir/FirstPagePreviewCache`) keeps page-0
  previews on disk encrypted at rest (SEC2p, 2026-11-26). Each entry is a
  `DocumentEnvelopeCipher` v2 envelope `fpe-<slot>.enc`: the JPEG is
  compressed straight into `encryptStreaming`, so no plaintext JPEG reaches the
  disk, and a read decrypts with `decryptBytes` and decodes in memory with
  `BitmapFactory.decodeByteArray`, never through a plaintext file or
  `ReadableThumbnailCache`. The fingerprint `fpe-<slot>.meta` stays plaintext
  and holds the document ID and hashes only. Builds before SEC2p wrote
  plaintext `fpv-<slot>.jpg`, `.meta` and `-<ms>.tmp`; these are purged by
  name. App Lock background cleanup still empties the directory.
  Contract `FirstPagePreviewDiskStore` (owner `:core:storage`, used by
  `PdfFirstPagePreviewCache`; SEC2p):
  - **Purpose:** keep the page-0 preview speed layer without a plaintext page
    image at rest.
  - **Invariants:** (1) a published entry is a v2 envelope whose plaintext is
    exactly the compressed JPEG, and no plaintext JPEG file exists in the
    directory at any point of a write; (2) a failed compress, encryption or
    publish returns `FAILED` and leaves no entry, meta or temp of that slot;
    (3) the envelope is written to `fpe-<slot>-<ms>.tmp` and moved to the
    entry only after its stream is closed, with the meta written last, under
    the same lock every reader takes; a half pair is Missing to a reader and is
    not deleted by it, and a reader deletes a pair only on a fingerprint
    mismatch or a decrypt/decode failure of a complete pair; (4) a read
    decrypts only into memory and wipes the plaintext buffer after decoding;
    (5) a damaged entry reads as `Failed(DECODE_FAILED)`, its pair is deleted,
    the viewer renders page 0 from the PDF and the following write recreates
    the entry; (6) one idempotent purge deletes regular files named `fpv-*`
    by name only, before the first write of a process and from the startup
    leftover sweep whatever its time boundary, never an `fpe-` file, and
    legacy files are never read; (7) the 24 MiB limit counts encrypted
    entries and meta with oldest-first eviction, and the memory LRU, trim,
    states, fingerprint and log codes (`first_page_preview_cache_read` with
    source `disk`, `pdf_render_request_timing` status `preview_cache`) are
    unchanged.
  - **Consumers:** `PdfPageRepository` (page-0 read with an open session and
    the asynchronous write after a render), `AndroidSensitiveOperationCacheCleaner`
    (App Lock wipe and startup sweep), `FirstPagePreviewTempOwner`.
  - **Tests per invariant:** (1) `FirstPagePreviewDiskStoreTest` "a written
    entry is a v2 envelope whose plaintext is exactly the compressed JPEG" and
    "no plaintext JPEG file exists in the cache directory at any point of the
    write", `FirstPagePreviewEncryptedCacheInstrumentedTest` (real Bitmap and
    Keystore on the emulator); (2) "a failed compress, encryption or publish
    leaves no entry, meta or temp of the slot"; (3) "a read while the envelope
    is still streaming returns the previous entry and deletes nothing" and "a
    half pair is Missing to the reader and is not deleted by it"; (4) "a valid
    entry decrypts in memory into the decoder and the plaintext buffer is
    wiped" and the instrumented pixel check; (5) "a flipped ciphertext byte
    fails the read, deletes the pair, and the next write recreates it" and
    `PdfPageRepositoryTest` "a damaged encrypted preview falls back to a
    renderer render and the write recreates it"; (6) "the first write of a
    process purges legacy plaintext files by name and keeps new entries", "the
    purge is idempotent and safe after an interrupted run" and "the startup
    sweep purges legacy previews whatever the boundary and keeps encrypted
    entries"; (7) "the disk limit counts encrypted entries and meta and evicts
    the oldest first" and `AndroidSensitiveOperationCacheCleanerTest`.
- The ML Kit scanner leaves the whole scan as a plaintext PDF directly in
  `cacheDir/mlkit_docscan_ui_client`, whether or not App Lock is on (SEC2i).
  That one result file is deleted after the review session committed its own
  copy (`PendingScanSessionCreationResult.Success` for a scan), after a scanned
  signature is selected for signing (`SelectSigningSignatureResult.Selected`)
  and after a scanned signature is saved in Settings. The origin travels as the
  `ScannerOutput` type of the scanner result (never inferred from a path), and
  `AndroidScannerOutputCleaner` (`:core:scanner`, the one implementation)
  deletes only when the canonical path, both sides canonicalised, lies inside
  the canonical scanner directory. Only that file goes, never the directory or
  a sibling; a SAF import or picked image is never a `ScannerOutput`. An import
  failure keeps the file (the only copy). A failed cleanup is logged as
  `scanner_output_cleanup` with counts and an outcome code only, and never
  turns the success into a failure. What is left (failure, cancellation after
  the commit, a stale handoff preview, a failed cleanup) goes at a later start
  through `MlKitScannerOutputOwner` (`*.pdf` direct children) under the SEC2e
  time rule below. The first-page preview cache is unchanged.
  Contract `ScannerOutputCleaner` (owner `:core:scanner`, implementation
  `AndroidScannerOutputCleaner`, leftover owner `MlKitScannerOutputOwner` and App
  Lock contribution `MlKitScannerAppLockCache` all in `:core:scanner`, which
  depends on `:core:storage` for the sweep and wipe contracts; SEC2i-b):
  - **Purpose:** remove the one plaintext ML Kit result PDF once its content is
    held elsewhere, without ever risking the only copy.
  - **Invariants:** (1) only a `ScannerOutput` is deleted, never a SAF import or
    picked image; (2) only when the canonical file lies inside the canonical
    scanner directory, both sides canonicalised; (3) exactly that one regular
    file, never the directory or a sibling; (4) only after the session commit,
    `Selected` or a saved Settings signature; a failure keeps it; (5) a failed
    cleanup is counted and never turns the success into a failure, and a
    cancellation during it keeps a prepared signing selection; (6) leftovers go
    only under the SEC2e process-start time rule; (7) only `:core:scanner` main
    makes a `PdfReady` or `ScannerOutput` (internal constructors, no public
    `copy`, the mapper as the only producer); (8) the scanner directory name has
    one definition and the App Lock wipe clears it, unless a scanner is active,
    only through the `ExternalScannerCache` contribution. (observed) ML Kit
    returns a `file://` URI of a direct child of the directory; other schemes
    are refused.
  - **Consumers:** `ScanViewModel`, `SelectSigningSignatureUseCase`,
    `SignatureSettingsViewModel`, and `AndroidSensitiveOperationCacheCleaner`
    (`:core:storage`) through the `ExternalScannerCache` set bound in `:app`
    `SecureStorageModule`; test doubles `RecordingScannerOutputCleaner`, and
    scanner results only from `ScannerResultFixtures` (`:core:scanner` test
    fixtures).
  - **Tests:** (1) `ScanViewModelScannerOutputCleanupTest` "a SAF import is never
    discarded"; (2) `MlKitScannerOutputCleanupTest` "both sides are canonicalised
    before the containment check"; (3) same class "discard removes this result's
    file and keeps a second fresh result"; (4) `ScanViewModelScannerOutputCleanupTest`
    "scan success discards exactly this result's output after the session
    committed" (red before SEC2i); (5) "failed cleanup after a successful import
    leaves the import successful" and `SelectSigningSignatureScannerOutputTest` "a
    cancellation during the cleanup still returns the prepared selection";
    (6) `MlKitScannerOutputCleanupTest` "the startup sweep takes scanner results by
    age measured from process start"; (7) `ScannerOriginSealTest` (internal
    constructors and copy, the producer list, no URI factory, no
    invisible-reference suppression, fixtures only in test configurations) and
    `ScanBoundaryTest`; (8) `ProcessLeftoverOwnerBindingTest` "the app lock wipe
    clears the scanner directory through the production contribution" and
    `ModuleDependencyDirectionTest.storageMustNotDependOnTheScanner`.
- Plaintext temps a killed process left behind (SEC2e) are swept once per
  process by the startup maintenance, for families whose names are never
  reused: `SecureDocumentRead/pdf-<key>-<uuid>.tmp`,
  `FirstPagePreviewCache/fpe-<slot>-<ms>.tmp` (an encrypted envelope since
  SEC2p; the older plaintext `fpv-*` files are purged by name, see the
  first-page preview cache above), `cacheDir/sig-write-<n>.png`
  (written only by builds before SEC2e3)
  and the OCR text temps `cacheDir/<artifact>-<uuid>.txt` (plus the older
  `<artifact>.plain`). Each writer recognises its own names
  (`ProcessLeftoverOwner`); `AndroidSensitiveOperationCacheCleaner` runs them.
  A file goes only when its last-modified time is readable and earlier than
  the process start fixed in `ScannerApp.onCreate` minus 10 minutes; direct
  children and regular files only; a wall clock moved back past the margin
  since then skips these time-based families. The log carries one code with
  counts.
- SEC2f extends the same startup sweep to the processing files left in
  app-private `filesDir/Documents/*.pdf` and `filesDir/Thumbnails/*.jpg`.
  Only direct regular files with the lowercase writer extensions qualify.
  Linked files and linked owner directories are skipped. The D2 drain found
  no document rows naming legacy paths on the two checked installs. Legacy
  pending-scan paths no longer resolve to a file. Current scan, import,
  normalization, signing, restore and thumbnail flows adopt their output
  into secure storage before persisting a reference. The plaintext
  allocators reuse a name only after its old file is gone. New writes must
  have fresh modification times.
  The A4 move publishes a freshly written temp, and the plaintext PDF
  rename path was removed in SEC2g and the guard keeps it from returning. These families
  share SEC2e's cutoff, clock rollback handling and count-only aggregate.
  `ProcessLeftoverSweepTest` covers the filesystem rules and name reuse,
  `ProcessLeftoverOwnerBindingTest` pins the bindings, and
  `PlaintextStartupSweepWriterGuardTest` checks the writer invariant.
  Contract `ProcessLeftoverOwner` (owner `:core:storage`, run by
  `AndroidSensitiveOperationCacheCleaner` as `ProcessLeftoverSweep`, process
  start fixed in `ScannerApp.onCreate`; SEC2e, SEC2f; written down in K2a,
  2026-11-24):
  - **Purpose:** remove plaintext temps a killed process left behind, without
    touching a file a writer of this process may still use.
  - **Invariants:** (1) a file of a timed family goes only when its
    last-modified time is readable and earlier than the process start minus
    10 minutes; (2) only direct regular children with the owner's names or
    writer extensions qualify, links are not followed, and foreign names and
    other directories are kept and not counted; (3) every name a writer
    produces is recognised by its owner, a writer reuses a name only after the
    old file is gone, plaintext writers publish fresh timestamps, and the
    plaintext PDF rename path stays removed; (4) the boundary keeps its first
    recorded value; a wall clock moved back past the margin skips every timed
    family, while live-run owners still run; (5) the sweep runs once per
    process from the startup maintenance; (6) a failed or throwing deletion is
    counted and its file stays, an ordinary failure in one file or owner
    leaves the rest to run, and a cancellation propagates and stops the rest;
    (7) the bound owner set holds every core storage family, the scanner
    output and the signature write temp; (8) the log is one code
    (`process_leftover_sweep`) with counts only.
  - **Consumers:** `DocumentsStartupMaintenance` (`:feature:document`); owners
    in `ProcessLeftoverOwners` (`:core:storage`), `MlKitScannerOutputOwner`
    (`:core:scanner`) and `SignatureWriteTempOwner` (`:data:signatures`), bound
    in `:app` `SecureStorageModule`; live-run owner `RestoreStagingRuns`
    (below). Test double: `RecordingLeftoverSweep` in
    `DocumentsStartupMaintenanceTest`.
  - **Tests:** (1) `ProcessLeftoverSweepTest` "readable PDF decrypt temps
    older than the boundary minus margin go, all others stay", "first-page
    preview temps older than the boundary minus margin go, all others stay",
    "OCR text read and write temps older than the boundary minus margin go,
    all others stay" and "the PDF and thumbnail families share the process age
    cutoff", `ProcessLeftoverOwnerBindingTest` "signature write temps older
    than the boundary minus margin go, all others stay"; (2) "only direct
    children of the two private files directories with writer extensions are
    swept", "neither a linked owner directory nor a linked child is followed"
    and "foreign names, live cache entries and other directories are kept and
    not counted"; (3) "the names the writers produce are the names their
    owners recognise", "writers avoid a busy name until the sweep unlinks it
    and can then reuse it", `PlaintextStartupSweepWriterGuardTest` "the removed
    plaintext PDF rename path does not come back" and "plaintext PDF and JPEG
    writers do not publish old file timestamps"; (4) "the process start
    boundary keeps the first recorded value", "a wall clock moved back within
    the margin keeps the boundary, beyond it no sweep runs", "a clock rollback
    past the margin skips both private files families" and "live-run owners
    are swept with the boundary and without one, the timed families only with
    one"; (5) `DocumentsStartupMaintenanceTest` "the leftover sweep runs once
    per process against the boundary fixed at process start"; (6)
    `ProcessLeftoverSweepTest` "a failed deletion is counted and the file
    stays", "a deletion that throws is counted as failed", "one failing file
    does not stop the rest of its family", "an ordinary failure in one owner
    leaves the others to run" and "a cancellation in one owner propagates and
    stops the rest", `DocumentsStartupMaintenanceTest` "a cancelled sweep
    propagates and stops the rest of the maintenance"; (7)
    `ProcessLeftoverOwnerBindingTest` "the owner set holds every core storage
    family, the scanner output and the signature temp" and "the process
    leftover sweep is the cache cleaner that coordinates the owners"; (8) no
    dedicated test: the counts go through `PrivacyMetadata`, review checks the
    code.
- Restore staging (SEC2e2) is swept by liveness, not by time. Each restore is
  a run registered in the process-wide `RestoreStagingRuns` (`:data:backup`,
  one lock) before its first byte, and writes its decrypted entries as
  `cacheDir/BdbakRestoreStaging/<runId>-<n>.pdf` (random UUID run id). Its
  `finally` deletes every file of its run id, a half-written one included, and
  unregisters; the directory stays, and a cancelled run never touches a newer
  run's files. A staging file whose run is not active in this process is dead
  (the app has one process), as is every pre-SEC2e2 `entry_<n>.pdf`: it is
  removed at the next restore start and by the startup maintenance
  (`LiveRunLeftoverOwner`), whatever its age and also when the time-based
  families are skipped. Listing, the liveness check and the deletion run under
  the registry lock; foreign names are kept. The sweep logs one code
  (`restore_staging_sweep`) with counts only. App Lock decision A: the
  background wipe does not touch restore staging, so a restore keeps running
  while the app is in the background.
  Contract `RestoreStagingRuns` (owner `:data:backup`, a `LiveRunLeftoverOwner`
  of the startup sweep; SEC2e2; written down in K2a, 2026-11-24):
  - **Purpose:** keep decrypted restore entries on disk only while their
    restore runs, and remove what a killed or failed run left without waiting
    for a time margin.
  - **Invariants:** (1) a run is registered before its first byte, and a sweep
    never removes a live run's file, also between registration and write and
    during the write; (2) a run's end deletes every file of its run id, a
    half-written one included, and unregisters, on failure and cancellation
    too; the directory and other runs' files stay; (3) a file of a run that is
    not active, and every pre-SEC2e2 `entry_<n>.pdf`, is dead and goes at the
    next restore start and the next startup sweep, whatever its age and with
    or without a time boundary; (4) foreign names stay, and a failed deletion
    is counted while the sweep goes on; (5) the log is one code
    (`restore_staging_sweep`) with counts only; (6) the App Lock wipe does not
    touch restore staging (decision A).
  - **Consumers:** `RunEncryptedRestoreUseCase` and `BdbakRestoreStager`
    (`:data:backup`); the startup sweep through the `LiveRunLeftoverOwner`
    binding in `BackupBindingModule`. No test double: tests use the real
    registry (`PopulatedLibraryFixture`).
  - **Tests:** (1) `RestoreStagingRunsTest` "a run registered before its first
    write survives a sweep between the two and one during the write",
    `RunEncryptedRestoreUseCaseTest` "a sweep during a live restore leaves the
    run alone and the restore succeeds"; (2) `RestoreStagingRunsTest` "ending a
    run deletes its files by run id, a half-written one too, and leaves others
    and the directory", `RunEncryptedRestoreUseCaseTest` "a failure halfway
    through writing an entry leaves no file of that run" and "a cancelled
    restore still wipes the staging and the password"; (3)
    `RestoreStagingRunsTest` "dead runs of both name shapes go at once, live
    runs and foreign names stay" and "an ended run is dead, so a file of it
    written afterwards is swept", `RunEncryptedRestoreUseCaseTest` "dead runs
    of both name shapes go at restore start, however fresh, and foreign names
    stay", `ProcessLeftoverOwnerBindingTest` "dead restore runs go at the next
    start without waiting for the margin, with or without a boundary"; (4)
    `RestoreStagingRunsTest` "a failed deletion is counted and the sweep goes
    on" and "no staging directory sweeps nothing"; (5) "dead runs of both name
    shapes go at once, live runs and foreign names stay" (asserts the log
    line); (6) `AndroidSensitiveOperationCacheCleanerTest` "app lock clears
    readable PDFs and preserves restore staging".
- A new signature's PNG is never a plaintext file (SEC2e3, 2026-11-23; the
  Signatures row in the data table above). Contract signature PNG write
  (owner `:data:signatures` `SignatureRepository`, inside
  `SignatureFileWriter`'s replacement; stream encryption
  `DocumentEnvelopeCipher.encryptStreaming` owned by `:core:storage`; written
  down in K2a, 2026-11-24):
  - **Purpose:** store a newly drawn, scanned or picked signature encrypted
    without its PNG ever reaching disk in plaintext, and without risking the
    previous saved signature.
  - **Invariants:** (1) `saveAsDefault` and `prepareTransient` compress the PNG
    straight into the encrypting stream of the staging file; no plaintext PNG
    is written anywhere; (2) `encryptStreaming` writes the same v2 envelope as
    `encrypt`; (3) once the output file is opened, a writer failure or
    cancellation deletes the partial output and propagates unchanged, and a
    failed write never finalizes the cipher, so a truncated payload never gets
    a valid tag; a failure before the file is opened leaves an existing file
    alone; (4) a compression that answers `false`, a write that fails midway
    or a cancellation keeps the previous default and transient signature and
    leaves no file behind; (5) the `cacheDir/sig-write-<n>.png` name is no
    longer written; `SignatureWriteTempOwner` stays only so the startup sweep
    removes what an older build left; (6) a writer must not keep the stream
    after it returns.
  - **Consumers:** `encryptStreaming`: `SignatureRepository` only; the write
    path: `SignatureSettingsViewModel` (`saveAsDefault`) and
    `SelectSigningSignatureUseCase` (`prepareTransient`) through
    `SavedSignatureRepository`. Test doubles: `SavedSignatureRepository`
    doubles in eight test files; the compression seam `compressPng` of
    `SignatureRepository` for failure tests.
  - **Tests:** (1) `SignaturePlaintextFreeWriteTest`
    `save_as_default_never_puts_a_plaintext_png_on_disk` and
    `prepare_transient_never_puts_a_plaintext_png_on_disk`, whose disk scan is
    proven by `the_disk_scan_finds_a_planted_plaintext_png`; (2)
    `DocumentEnvelopeCipherTest` "encryptStreaming writes the same v2 envelope
    that decrypts to what the writer wrote"; (3) "encryptStreaming deletes the
    partial output and rethrows when the writer fails", "encryptStreaming
    rethrows cancellation unchanged and leaves no output" and "encryptStreaming
    leaves an existing file alone when the key fails before it is opened"; (4)
    `SignaturePlaintextFreeWriteTest`
    `a_compression_that_returns_false_keeps_the_previous_default_and_transient`,
    `a_write_that_fails_midway_keeps_the_previous_default_and_leaves_nothing`
    and `a_cancellation_midway_propagates_and_keeps_the_previous_default`,
    `SignatureFileWriterTest` "a write that fails part way keeps the previous
    signature"; (5) `SignatureWriteTempOwnerTest` "the write temp name older
    builds used is recognised, in the cache root", `ProcessLeftoverOwnerBindingTest`
    "signature write temps older than the boundary minus margin go, all others
    stay"; (6) no test: a caller rule in the KDoc, review checks it. The
    cipher-tag half of (3) has no test of its own; the deletion of the partial
    output covers its effect.
- There is no storage migration any more (D3 group 3). The plaintext/v1
  migration worker, its prepared-entry journal and its migration store were
  removed after the D2 drain report showed, on the only two installs, no
  document row naming a path and an empty journal. An empty
  `filesDir/StorageMigrationJournal/` directory left on a device holds no data.
  A `document_storage_migration` work item an older build left enqueued fails
  permanently once its worker class is gone; this was proved on the emulator,
  and no cleanup code exists for it. A v1 envelope is still read, and
  `copyArtifactToStorageKey` writes a v1 source it copies as v2.
- Read paths such as `getDocuments()`, `getDocument()` and
  `getDocumentFlow()` must not repair metadata or write Room rows. They may
  resolve an encrypted thumbnail ref into a short-lived readable cache path for
  display because Android image loaders require a readable file path. Thumbnail
  resolution for list/detail read APIs should run on the IO dispatcher, not on
  Main. The readable thumbnail cache may reuse the same short-lived cache file
  for the same secure thumbnail ref and dedupe concurrent materialization, but
  it must stay under `cacheDir/SecureThumbnailRead`, remain outside FileProvider
  roots, expire by store policy and be cleared by App Lock/background cache
  cleanup. Start's preview asks for new readable thumbnails only while Start
  collects its state; read while Start is not shown, it starts no decryption
  and, once the library is prewarmed, feeds no thumbnail refs (App Flow ->
  Start / Home Route -> "Return to Start"). Resolves already started finish as
  before.
- Temporary files must be scoped, named safely, cleaned after success/failure
  and excluded from broad sharing.
- PDFs imported from a SAF/content URI are untrusted streams. Enforce
  `PdfProcessingPolicy.MAX_PDF_FILE_BYTES` while copying into app storage;
  `statSize`, MIME type and display-name checks are useful preflight signals,
  not an authorization to write unbounded bytes. On a limit breach, delete the
  partial destination, surface the typed too-large outcome and log only a safe
  reason code.
- PDF normalization and A4-copy operations are document-processing storage
  work: readable inputs and rasterized temp outputs must remain app-private, be
  validated before commit, be deleted on failure, and report only safe reason
  codes/counts. Detail A4 copy always creates a new committed document and must
  leave the original unchanged. These paths must not log raw paths, SAF URIs,
  document names, OCR text, entity values or raw exception messages.

### Artifact Deletion Boundary

- Deleting a document is one path: `DeleteDocumentUseCase` cancels OCR for the
  document, then `DocumentDeletionCoordinator` takes a snapshot, runs one Room
  transaction and removes files in a `NonCancellable` tail. The transaction
  takes the artifact registry to `DELETED` and removes the document row last,
  so a process death always leaves a durable record of unfinished work rather
  than a file nothing points at.
- A registry artifact's file may be deleted only after a won claim: one Room
  transaction finds no owner column referencing the ref and moves it
  `REGISTERED -> DELETED` (or finds it already `DELETED`). An owned ref keeps
  its file whatever its state; a ref in any other state keeps its file and its
  journal row. The commit side refuses a ref that is no longer `REGISTERED`,
  so a document is never written against a file that is about to go. The
  journal row closes only after the file is confirmed gone. The one exception
  is a journal row whose ref cannot be decoded: no owner column can hold it and
  it names no file, so it is retired without a claim and nothing is deleted.
- The locator of a pre-registry artifact may not be written to Room. A path in
  a database column is the plaintext leak this architecture exists to prevent,
  and it would end up in every database backup.
- No file is deleted by a path read from a PDF, thumbnail or staged column
  (D3 group 2, 2026-11-05). Such a path names nothing: deleting the document,
  publishing a revision, repairing a thumbnail or releasing a scan session
  drops the reference and leaves the file the path named where it is. There is
  no deletion intent, no encrypted locator payload and no path-based recovery
  any more. This is safe only together with the D2 drain (no such column on
  A065 or the emulator) and with D1a (no writer of paths is left).
  Schema 34 (D3 group 5) dropped `legacy_artifact_delete_intents`; its
  migration refuses a database in which the table still holds a row.
  Path-based deletion and the legacy deletion-intent store are therefore gone,
  not dormant. What D3 did not change still holds: a registered artifact is
  deleted only after the won claim above, and an interrupted commit or
  deletion is recovered through `artifact_commit_journal`, which schema 34
  keeps.
- That guarantee covers state still visible in the database. A file no row
  names - one a build between D3 groups 2 and 5 left behind by dropping a path,
  or an older orphan in `filesDir/Documents` or `filesDir/Thumbnails` - is
  seen neither by the D2 drain report (removed in D5) nor by the
  `MIGRATION_33_34` refusal, which
  is why A065 receives no intermediate build.
- A thumbnail repair moves a column that holds no thumbnail ref (empty, or a
  path) onto a ref through `DocumentThumbnailReplacer` and retires nothing: a
  compare-and-set of the column inside the commit's transaction, and a lost
  compare-and-set or a failed copy takes back the reservation and the render.
  A row whose PDF is still a path is not converted: since D3 group 1 such a
  PDF resolves to nothing, so there is no source to render from.
- A cancellation after the deletion commit has started never skips the tail.
  The commit runs to its end, and whether the tail runs is decided from the
  outcome the transaction returned - never from whether an exception arrived -
  and the cancellation reaches the caller after the tail. Room can report a
  cancellation after committing.
- The three OCR text columns are journalled nowhere, so a process death between
  the deleting transaction and the tail that removes their files would leave
  encrypted OCR text of a deleted document on disk with nothing naming it, and
  a process death between an OCR result's files and its commit (or a settle
  whose delete fails) leaves encrypted OCR text of a living document that no
  column names. `OrphanTextArtifactSweep`, run by the background artifact pass,
  sweeps `filesDir/SecureTextArtifacts` by name: every artifact is written as
  `document_<id>_<kind>.bdtxt`, so the owner is read back from the file name.
  Contract `OrphanTextArtifactSweep` with `OrphanTextArtifactStore` (owner
  `:data:documents` and `:core:storage`; SEC2j, 2026-11-24, **supersedes** the
  D1 F4 rule "a missing ref is never evidence ... while the row exists the
  file is out of this sweep's scope"):
  - **Purpose:** remove encrypted OCR text that nothing will ever name again,
    for deleted and for living documents, without ever taking a file a
    committed or a still-running OCR write names.
  - **Invariants:** (1) only regular files directly in that one directory,
    only names whose id parses exactly, only after the grace window (5
    minutes), and no stored locator is ever followed into the directory;
    (2) a document with no row left loses every file, every kind, derived
    caches included (ruling O2); (3) a living document loses a file only when
    its kind is the layout, text snapshot or quality summary (bare or with the
    ` (<n>)` uniqueness suffix a reprocess appends) and none of its three
    `document_ocr_artifacts` columns resolves to it, compared by canonical
    path; inline text names no file, and a value whose canonical form cannot
    be read keeps the file; derived caches, registry `dtext` keys, editing
    payloads and any other name stay; (4) the pass lists the directory first,
    then takes the `LiveOcrResultWrites` snapshot, then reads the database; a
    document live in that snapshot is skipped whatever its files' age, and the
    OCR result write (`DocumentOcrStateImpl`, the only writer of these names)
    registers before its first file and unregisters after its files are
    settled, on success, failure and cancellation; the writer and the sweep
    share one `@Singleton` registry with no default; each deletion is decided
    again at the file, under the registry's lock that a registration waits
    for: a document registered since the snapshot, or a file whose modification
    time changed since the listing (a freed name written again), is kept; (5) a reader inside the
    artifact reader gate at the start, or before any deletion, stops the pass
    and asks to come back; a failed sweep is housekeeping and never asks;
    (6) the batch limit bounds deletion attempts, not the listing, and the
    database is asked in chunks of at most 500 ids; (7) results and logs are
    counts only, never a path, id or kind. (observed) The registry is in
    memory: a process death empties it with every write it tracked.
  - **Consumers:** `ArtifactMaterializationWorker` (`:app`), which runs the
    pass and comes back only for a busy reader gate.
  - **Tests:** (1) `FileSystemOrphanTextArtifactStoreTest` "a directory is
    never a candidate", "nothing outside the text artifact directory is seen
    at all", "a name the app did not write is not ours to delete", and
    `OrphanTextArtifactSweepTest` "an OCR text artifact younger than the grace
    window is never touched"; (2) "an OCR text artifact whose document is gone
    is swept", "every kind of a deleted document goes, derived caches and
    suffixed names included"; (3) "an old OCR result file of a living document
    that no column names is swept" (red on `main`), "every OCR result file of
    a living document without an OCR row is swept", "a file any of the three
    columns names is kept, compared by canonical path", "a living document's
    derived caches, foreign names and unparseable names are kept",
    `FileSystemOrphanTextArtifactStoreTest` "only the three OCR result kinds,
    bare or suffixed, are OCR results" and "a candidate is named only by a
    value resolving to its own canonical path"; (4) "a file of a document with
    a live OCR write is kept at any age", the forced-order "a result committed
    while the sweep reads the old columns survives and reads back",
    `DocumentsRepositoryOcrWriteOutcomeTest`
    `aCommittedWriteHoldsTheDocumentLiveFromTheFirstFileUntilItsFilesAreSettled`,
    `aFailedWriteHoldsTheDocumentLiveUntilItsFilesAreSettled`,
    `aCancelledWriteHoldsTheDocumentLiveUntilItsFilesAreSettled` and
    `aWriteThatFailsBeforeItsFirstFileStillLeavesTheRegistry`, `OrphanTextArtifactSweepTest`  "a file written again under a listed name after the listing is kept" and "a write registered after the snapshot keeps the file at the deletion",
    `LiveOcrResultWritesBindingContractTest`;
    (5) "a reader entering after the pass began stops it before the first
    deletion", "a pass while a reader is inside deletes nothing and asks to
    come back", "a failed sweep deletes nothing and does not ask to come
    back"; (6) "an orphan behind more files in use than the batch limit goes
    within one pass", "the batch limit bounds deletion attempts", "the
    database is asked in chunks under the bound-variable limit",
    `FileSystemOrphanTextArtifactStoreTest` "every old artifact is listed,
    however many there are"; (7) "a candidate never carries its path into a
    log line". Real Room on `BeamDocs_D0`:
    `LivingDocumentOrphanTextSweepAndroidTest` (files written without a
    commit are swept, a committed result survives and reads back, a previous
    result left by a failed delete is swept).
- Contract: one OCR result write per document at a time
  (`DocumentOcrStateImpl.updateOcrSuccessWithArtifact` with
  `OcrResultWriteLocks`, owner `:data:documents`; SEC2k, 2026-11-25), and
  status writes ordered by the same lock (`updateOcrStatus`; SEC2l,
  2026-11-25), and the post-review read-decide-write under it
  (`requestOcrIf`; SEC2n, 2026-11-25). Two
  writes for one document can overlap: `WorkManagerOcrScheduler` replaces a
  document's unique OCR work, and the cancelled worker may still be writing
  when the new one starts. `SecureTextArtifactFiles` names a file by the first
  name no existing file holds, so an overlapping write could save into a path
  another write had just freed and then delete it as "the earlier result", or
  a cancelled write could delete a path a newer committed row names.
  - **Purpose:** a write never deletes a file its own committed row or a newer
    committed row names, and every file a committed row names holds that
    write's result.
  - **Invariants:** (1) a write holds its document's lock from reading the
    earlier result until its files are settled, on success, file or row
    failure and cancellation alike, before and after the commit; (2) writes
    for different documents never wait for each other, and OCR extraction and
    analysis run outside the lock; (3) a write cancelled while it waits
    acquires nothing: it writes no file, commits nothing and leaves the holder
    alone; (4) a document's lock entry exists only while a write holds or
    waits on it, and is never removed while another write does; (5) the write
    registers in `LiveOcrResultWrites` before it waits for the lock, so a
    waiting write counts as live and only makes the orphan sweep skip the
    document, and unregisters after its files are settled. (observed) The lock
    is in memory and belongs to the `@Singleton` writer; like the registry, a
    process death empties it with every write it guarded. (6) In one process
    `updateOcrStatus` and `updateOcrSuccessWithArtifact` use the same lock for
    a document. If A already holds it, B may enter the DAO only after it is
    released. The lock orders writes; it does not reject a late write of an
    older run: a status write that waited behind a replaced worker's result
    lands after it and wins (NO_TEXT clears the text, FAILED keeps the text
    it passes, PROCESSING starts a new run and clears the text), but a late
    result that takes the lock after a newer run's status write still lands
    last. A run token (variant B, not built) would additionally reject such a
    late older write, even in one process. (7) Under the lock, before the DAO
    call, a status write checks its caller's cancellation: a caller already
    cancelled there gets a `CancellationException` and nothing is written,
    whether or not the lock was free. A cancellation after that check may
    coincide with the commit. (8) A status write may wait for a whole result
    write of the same document: the earlier result's read, the encrypted text
    file writes, the transaction and the settle; this includes the PENDING
    write of `EnqueueDocumentOcrUseCase`, which runs under `NonCancellable`
    (SEC2m): its caller's cancellation neither cuts that wait nor trips the
    check in (7), and reaches the caller after the scheduler call. (9) The
    lock is not reentrant: no status write is ever issued from inside a result
    write's lock (the block calls only the DAOs, the store and the logger;
    `OcrArtifactPersistence` and `OcrWorkProcessor` call the two writes one
    after the other, never one inside the other). A nested call would deadlock. The lock is released
    after a status write's DAO failure or cancellation as after a result
    write's. (10) `requestOcrIf` (SEC2n) holds the lock from reading the
    document's OCR status and text until its `PENDING` write, the scheduler
    call and any `FAILED` fallback are done; that fallback goes straight to
    the DAO, never through `updateOcrStatus`, because of (9); the sequence
    itself is the shared `markPendingThenRequestOcr` (SEC2o), into which
    `requestOcrIf` passes its DAO writes. Waiting for the
    lock and the read stay cancellable (nothing written, nothing requested);
    from a "start" decision on the block runs `NonCancellable`, and the
    caller's cancellation reaches it after the lock is released. A failed read
    or a missing row still requests OCR. App Flow C3 owns the decision.
  - **Consumers:** `OcrArtifactPersistence` (`:data:ocr`, run by `OcrWorker`),
    the only caller of the result write; `OcrWorkProcessor` (PROCESSING,
    FAILED, NO_TEXT) and `EnqueueDocumentOcrUseCase` (PENDING, FAILED on an
    enqueue failure) for status writes; `EnqueueDocumentOcrUseCase.afterPostScanReview`
    through `requestOcrIf` for the conditional request (10).
  - **Tests:** `OcrResultWriteSerializationTest`, over a fake disk that names
    files like `FileNamingUtils.getUniqueName`: (1) "a write that read the
    earlier result before an overlapping commit keeps every file its row
    names" and "an older write cancelled while it writes a file never removes
    a file the newer row names" (both red on `main`), "a following write does
    not read the row before the earlier write has settled its files", and "the
    lock is released after" a successful write, a file save failure, a row
    write failure, a cancellation before the commit and one reported after
    it; (2) "writes for different documents do not wait for each other"; (3)
    "a write cancelled while it waits for the document writes nothing and
    leaves the holder alone"; (4) "a lock entry stays while any writer holds
    or waits and goes with the last"; (5) `DocumentsRepositoryOcrWriteOutcomeTest`
    `aCommittedWriteHoldsTheDocumentLiveFromTheFirstFileUntilItsFilesAreSettled`
    and its failure and cancellation siblings, and
    `LiveOcrResultWritesBindingContractTest`, which also requires the writer to
    stay `@Singleton` and never be constructed in production sources;
    `OcrStatusWriteOrderingTest` (red on `main` where marked): (6) "a no text
    status waits for a cancelled result write parked in its commit and clears
    its text" and "a failed status with recognised text lands after a result
    write parked in its commit" (both red), "processing from a new run follows
    the earlier result and clears its text" (red); (7) "a status write whose
    caller is already cancelled writes nothing when the lock is free" (red)
    and "a status write cancelled while it waits for the document writes
    nothing" (red); (2) "status writes for different documents do not wait for
    each other" and "a parked status write does not hold up another document";
    (9) "the lock is released after a status write fails" and "after a status
    write is cancelled inside its DAO call", non-reentrancy by code read; (8)
    follows from (6) and is not timed by a test; (10) `PostReviewOcrRequestTest`
    (listed under App Flow C3, SEC2n), whose FAILED-fallback tests stop
    finishing when the fallback goes through `updateOcrStatus` (mutation, no
    timeout needed: the caller runs outside the test's children).
- The retired derived OCR cache (D1b, 2026-11-04) is a separate pass with its
  own rule; the orphan sweep keeps every limit above. Nothing writes the `OCR_DERIVED_*` kinds any more and nothing
  ever read their values, so `OcrDerivedCacheCleanup` deletes every regular
  file directly in `filesDir/SecureTextArtifacts` whose name parses exactly and
  whose kind is `ocr_derived_*` (uniqueness suffixes included), whether or not
  its document lives or a row still names it. The canonical kinds (layout, text
  snapshot, quality summary) never match. There is no grace window, because no
  write of these kinds can be in flight. The cache table went with schema 34
  (D3 group 5); the pass reports counts only, and another run is asked for
  only after progress.
- Schema 34 (D3 group 5, 2026-11-05) has no column an upgrade fills with a raw
  path. `pending_artifact_locators` and `pending_smart_summary_cleanup`, the
  plaintext escrow `MIGRATION_26_27` wrote, are dropped together with every
  migration below 33, and so are `legacy_artifact_delete_intents` and
  `document_ocr_derived_caches`. `MIGRATION_33_34` runs the transitional census
  inside its own transaction first and refuses before the first `DROP TABLE`
  while a dropped table holds a row, a `documents` or `pending_scan_sessions`
  locator column holds a path, a registry row is `MIGRATION_PENDING` (an
  unknown owner included), or a dropped table is missing. An overdue
  commit-journal row alone does not refuse, because version 34 keeps the
  journal and its recovery. The refusal message is built from fixed codes,
  never a count, path, ref or title; the rollback leaves the database at 33.
  There is no destructive fallback.

### OCR And Smart Boundary

- OCR runs on device.
- Raw OCR, canonical layout artifacts and entity values are document content.
- Canonical OCR layout JSON, OCR text snapshots, OCR quality summaries and
  derived Smart artifact JSON should be stored as `SecureDocumentStore` text
  artifact refs, not inline plaintext payloads. Legacy inline payloads remain
  restore/read compatible only until migration removes them.
- Page coverage (Slice 16c) lives inside the canonical layout JSON artifact:
  page indices and outcome enum names only, no text. It adds no Room column,
  no log value beyond page counts and no new storage location. Diagnostic
  events carry counts of failed and skipped pages, never page text.
- Encoding triage (Slice 16d) runs on device over text already in memory. It
  logs only the reason enum, a count of suspect pages and the page index of a
  rejected OCR candidate - never the damaged words, characters or page text.
  Test fixtures are synthetic.
- Smart Organization decisions must use stable model/domain keys, not localized
  UI strings.
- Smart Naming V2 must treat document names as a privacy-sensitive derived
  output. The user setting `DocumentNamingMode.DETAILED` can only relax naming
  after explicit validation, privacy evaluation and suppression; it must not
  render amounts, raw OCR snippets, raw entity values, emails, IBANs,
  government IDs, medical identifiers, redacted tokens or long identifiers into
  names. Private mode remains the default. The current Slice B baseline uses a
  domain `PrivacySafetyEvaluator` before rendering current name fields:
  `HIGH` fields may render, person-like issuers are `MEDIUM` suppression
  candidates, and `LOW` fields are never rendered into Private names.
- Pre-save header recognition is an in-memory UI helper, not a persistence
  boundary. It must not write raw header OCR text, layout JSON, suggested names
  or folder labels to Room/SecureDocumentStore before `Save document`. Its
  diagnostics may include only status, timing and confidence band. Safe header
  labels must come from an allowlist of generic document titles such as
  `Skierowanie`/`Referral`, never from arbitrary OCR lines, patient names,
  issuer names, addresses, access codes, barcodes, document IDs or medical
  details.
- Smart Naming V2 Slice D adds local, layout-aware field candidate extractors
  for issuer, document date, document number and amount. These extractors only
  produce `FieldCandidate` values with privacy safety, anchor/format/layout
  metadata and semantic confidence components; they do not render names, persist
  raw OCR/entity values, add diagnostics or change automatic rename behavior.
  Amount candidates remain `LOW` privacy and are extraction evidence only.
- Smart Naming V2 Slice E adds privacy-leakage metrics and local shadow stats.
  The allowed shadow surface is aggregate-only: leakage rates/counts,
  safe-suggestion coverage, suppression rate and `SHOWN` / `APPLIED` /
  `EDITED` / `IGNORED` counters. Shadow stats must not contain raw suggested
  names, OCR text, issuer/title values, paths, URIs or entity values, and must
  stay separate from Correction Memory learning.
- Smart Naming V2 Slice F adds bundled on-device ML Kit Language ID as a
  `:data:ocr` enhancer after local OCR. The domain boundary receives only
  `DetectedLanguage(code, confidenceBand)` and has no ML Kit dependency. The
  existing keyword heuristic remains the fallback for unavailable, failed or
  low-confidence language detection. Language ID must not log, persist or export
  raw OCR text, suggested names, issuer/title values, paths, URIs or entity
  values.
- Smart Naming V2 Slice G exposes naming privacy to PostScanReview and Detail
  through safe aggregates only. The OCR pipeline may persist
  `namingFinalPrivacyBand` and `namingSuppressedFieldCount` so UI can say that
  sensitive details were kept out of a suggested name. It must not persist or
  display raw suppressed candidates, OCR snippets, issuer/title/entity values,
  paths, URIs or technical suppression reason codes.
- **Supersedes 2026-09-26 (OCR naming quality):** new title candidates pass
  the same shared `PrivacySafetyEvaluator` and naming render policy as issuers;
  no second filter. Admission per context: ordinary commercial/administrative
  documents may render a concrete title or issuer after semantic and privacy
  validation; medical documents may render a concrete title only from a closed
  list of neutral labels and never render the issuer in new suggestions;
  identity documents or detected sensitive details block the raw title and the
  issuer and fall back to a safe taxonomy label or nothing; ambiguous
  candidates render no unresolved title. Sensitivity is judged from content
  evidence too, so a wrong category cannot unlock a sensitive header, and the
  absence of a detected identifier does not make a title safe. Person-name
  protection extends from issuers to title candidates. Candidate values and
  their normalized keys stay in memory only; diagnostics and reports may carry
  only case IDs, counts and closed reason codes (for example `BODY_ONLY`,
  `ADDRESS_LIKE`, `RECIPIENT_CONTEXT`, `SENSITIVE_DETAIL`,
  `AMBIGUOUS_CANDIDATES`). No candidate persistence, telemetry or new SDK.
  Plan: `docs/codex/OCR_NAMING_FOLDER_QUALITY_PLAN.md`. In code since slice 3
  (2026-09-26): `NamingPrivacyContext` in `DocumentNameGenerator`, closed
  markers in `NamingSensitivityEvidence`, the neutral list in
  `MedicalNeutralTitles`; candidate reasons are the closed
  `TitleBlockReason` codes. The contract report requires zero leaks.
  Slice 4a (2026-09-26): an issuer shaped like a person's name counts as an
  institution only through a whole institution word or a German compound
  ending (`PrivacySafetyEvaluator`); a marker inside a word (`Agata`,
  `Barbara`) no longer lifts person-name protection.
  Slice 4d (2026-09-26): `documents.suggestedNameBasis` stores only the closed
  `SuggestedNameBasis` code of a stored Smart name, never document text; a
  stand-alone title is stored only after the same privacy evaluation (HIGH
  name and final band) and carries no issuer, type or confidence.
  Accepted risk 2026-10-01 (Rafael): a title whose header reads "family word +
  person name" (`Zaświadczenie dla J. Kowalskiego`, `Rechnung für ...`) may
  show the name when person-name protection does not catch its form; the
  protection reliably catches only a trailing 2-3 word `Xxxx Xxxx` name. This
  is not treated as a leak: the user scans their own papers, the name already
  sits in the local PDF, titles are never logged and leave the device only
  through a share the user starts. The protection itself is unchanged, so the
  outcome depends on the name's form; widening or narrowing it is a separate
  product decision.
- Weak classifications must not become confident suggestions due only to random
  issuer/date/entity evidence.
- Debug and QA exports must be redacted before leaving the device workflow.

### URI Boundary

- SAF URIs should be represented as operational values such as
  `OperationalUri` and redacted for display/debug.
- Scan/import PDF picker callbacks must wrap the selected Android `Uri` in
  `OperationalUri` before calling `ScanViewModel`; the scan ViewModel public
  API must not accept raw `Uri`.
- Raw source or destination URIs must not flow into navigation args,
  `SavedStateHandle`, Room, DataStore, logs or UI state `toString()`.
- Exception: the user-selected backup folder SAF permission token may be stored
  in DataStore only through `OperationalUri.rawPersistablePermissionTokenForSafGrant()`
  so Android can restore persisted folder access across process restarts. Treat
  that token as sensitive operational state: never log it, show it, pass it
  through navigation or use it outside backup/restore folder access.
- URI permissions should be requested and retained only when required by the
  user-facing operation.

### Export And Share Boundary

- Export uses user-selected SAF destinations where possible.
- Share/open uses FileProvider with the narrowest PDF paths and minimal grants.
- Thumbnails, global external cache directories and internal implementation
  folders must not be exposed through broad FileProvider roots.
- Error copy must not expose raw paths, URIs or exception messages.
- Current Slice 04 baseline: FileProvider is non-exported, grants URI access
  per intent and exposes only app-private `Documents/`, `SecureDocumentRead/`
  PDF cache and the legacy external `Documents/` fallback. It must not expose
  root paths, broad cache roots, external cache, thumbnail folders,
  `SecureThumbnailRead`, OCR text-artifact temp files or secure implementation
  folders such as `SecureDocuments`, `SecureThumbnails` or
  `SecureTextArtifacts`.
- Share/open/print must expose only validated PDFs through `:core:storage`,
  validate the canonical path against the allowed PDF roots, require a `.pdf`
  extension and grant read access through `ClipData` plus
  `FLAG_GRANT_READ_URI_PERMISSION`. Do not add write grants to share/open/print
  intents.
- Share/open/print/bulk preparation must keep secure readable-copy
  materialization, file validation and FileProvider URI creation off Main
  through the existing `ShareManager` suspend APIs. UI code may start the
  chooser/activity or call `PrintManager.print()` only after it receives a
  validated intent/adapter. `SHARE` may use the short prepared-share TTL/cache;
  `VIEW` and `PRINT` must not rely on aggressive immediate cleanup after the
  external consumer has been handed its read-only URI.
- Detail Share may prewarm a prepared share only after explicit user intent and
  reuse it for a short 60s TTL. Reuse must be keyed by logical document key and
  source fingerprint, deduplicated per in-flight document, invalidated on
  mismatch/expiry/background/App Lock, and fast-path plaintext PDFs only when
  the canonical path is under a narrow configured FileProvider root. If a safe
  fingerprint or canonical-root validation is unavailable, fall back to
  on-demand materialization or fail closed.
- Recipient file names (2026-09-24): the manifest registers
  `BeamDocsFileProvider`, a `FileProvider` subclass with the same authority,
  roots, `exported="false"`, per-intent read grants and no separate process.
  It changes only `_display_name`. The share URI carries a random 128-bit
  token in the `bdn` query parameter, never the title; the name lives in
  `cacheDir/ShareDisplayNames`, outside every FileProvider root, encrypted with
  `DocumentEnvelopeCipher` for exactly 10 minutes and bound to the SHA-256 of
  the base URI. A missing, expired, mismatched or unreadable entry yields
  `Scan.pdf`, never the opaque cache file name. `ShareManager` fails closed
  when a name cannot be published: no Intent, no share sheet. A bulk share or
  cancelled hand-off discards only the tokens that operation published;
  shared PDFs and earlier tokens stay. The sensitive-cache cleaner does not
  delete published names; the store's own sweep and TTL do. Clearing app
  cache, losing the Keystore key or deleting the PDF is outside the
  guarantee.

### Backup And Restore Boundary

**2026-11-07 DQ10 data-set target (BK0; code in BK0a, BK2a, BK2b and BK2c,
done):** the data set itself (groups A-F) is owned by
`BeamDocs_App_Flow.md` -> Encrypted backup (.bdbak). This boundary adds:

- Version pairs. *Current since BK2a:* new archives are format v4 with
  workspace payload v3, which carries group A; format v3 carried payload v2
  with none of A-C. *Current since BK2b:* B extends payload v3 inside v4
  (an optional `learning` section; folders as archive refs, never ids).
  *Current since BK2c:* C extends it the same way (an optional
  `savedSignature`), and v4 ships only after BK2c. A format bump, not a payload-only bump:
  the v3 reader requires exactly workspace payload v2 (`BdbakRestorePlan`),
  so a v3 archive with a newer payload would be refused as invalid instead of
  unsupported.
- The A-C fields (`nameSource`, `requiresSignature`, original `sourceType`,
  manual document type and its provenance, correction-memory rules,
  correction and folder preferences, the opted-in saved signature) live only
  inside encrypted entries (the workspace entry for the metadata), never in
  the plaintext header or manifest. The manifest stays technical.
- Correction-memory rules may hold entity values (issuer keys). They have the
  sensitivity of document titles: encrypted entry only, never in logs,
  diagnostics or the manifest (*current since BK2b*: the learning records and
  their restore writes redact themselves in `toString`).
- The saved, reusable signature enters an archive only when the user opts in
  at export (off by default, never remembered). Restore never replaces a
  local saved signature, encrypted or legacy plaintext; a failed or
  interrupted restore keeps the existing one. The signature snapshot of an
  editable revision is unaffected: it is part of v3 today and always
  restores with its document. *Current since BK2c.*
- Saved-signature bytes never reach logs, `toString()` (redacted holders),
  WorkManager `Data` (only a `signature_skipped` flag travels) or a plaintext
  cache file: export decrypts the stored signature in memory
  (`DocumentEnvelopeCipher.decryptBytes`) and restore encrypts it straight
  from memory (`encryptBytes`). *Current since BK2c.*
- The decrypted workspace entry (titles, learning rules, the opted-in
  signature) is held in memory on restore, bounded by 16 MiB, and never
  written to the staging directory; it is zeroed when the restore ends on
  every path. Document payloads are still staged as files and wiped in
  `finally`. *Current since BK2c.*
- Same AAD binding as v2/v3: entry encryption authenticates the canonical
  header, the canonical manifest and per-entry metadata. v4 changes no
  cryptography.
- Readers up to v3 refuse a v4 archive with `UNSUPPORTED_VERSION` before any
  write (*current*: checked once against the `60f859a3` reader in BK2a). The
  v4 reader refuses v5 the same way (`BdbakHeaderHardeningTest`,
  `RunEncryptedRestoreUseCaseTest`) and keeps restoring v1-v3 with today's
  defaults, chosen by the reader (`BdbakDocumentOrigin.V1_TO_V3_DEFAULTS`).
- Unknown type provenance (*current since BK0a*, schema 35): migration 34 -> 35
  keeps every row's `analysisType` and `category` and marks the type `AUTO`.
  Consequence: a later OCR may replace even a real manual correction made
  before the migration, because correction memory records a rule only under
  conditions (a signal fingerprint) and never restores one document's choice.
- Never archived: OCR text and analysis results, app preferences, drafts and
  pending sessions, permissions, device keys, biometrics, App Lock and
  purchase state.

**2026-10-18 editable revision target (R0; implemented by R3d/R3e on
2026-10-18, device run pending):** the
following target supersedes v2-only writing and optional-workspace fallback
below only for the new revision-aware format. Legacy readers remain supported.

- Write revision-aware backups as `.bdbak` format v3 with required encrypted
  workspace payload v2. Retain v2 authenticated header/manifest/entry binding;
  no crypto downgrade. Current readers reject format versions above 2, avoiding
  silent PDF-only restoration by old apps. R3 must test this against old-reader
  fixtures, not assume a payload-version bump alone is sufficient.
- New readers retain v1 PDF-only and v2 legacy workspace/default semantics.
  Legacy PDFs become immutable sources with no editable elements; never infer
  lost stamps or a clean original. Plaintext folder backup stays compatibility
  PDF export of the current version and does not preserve editability.
- v3 requires a consistent source/current/element/signature snapshot and fully
  validated references. Missing/unsupported/tampered payload or owned assets
  fails restore before publication; never silently flatten or partially restore
  a revision. Remap references and retain editability. Existing library stays
  unchanged on failure.
- v3 schema: an edited document is four entries - `document_pdf` (current),
  `document_source_pdf`, `document_elements` (codec v2 plaintext) and
  `document_signature` (snapshot PNG) - each under its artifact ref; its
  workspace document carries `revision {revision, sourceRef, elementsRef,
  signatureRef}`. The elements payload must decode against that source ref,
  revision and the source's page count and name exactly that snapshot, on
  write and on restore. Restore re-encodes it for the newly minted source and
  snapshot refs inside the one restore intent. The 2 000-entry budget counts
  every entry, not documents. A document whose source is current stays one
  `document_pdf` entry. A backup skips (and counts) an edited document whose
  assets are unreadable or whose payload fails that check; it never archives
  it flattened.

- Current plaintext folder backup is compatibility-oriented and must not be
  expanded or marketed as secure backup.
- The secure backup format is `.bdbak`.
- New `.bdbak` archives are written as format v3. From v2 on, entry encryption
  authenticates the canonical header, canonical manifest and per-entry metadata
  such as ref, kind, byte size, created time and folder reference as AES-GCM
  AAD. v1 and v2 archives remain restore-compatible and restore at revision 0.
- Default restore mode is merge-as-new. Replace-all restore is out of scope
  unless explicitly approved.
- Restore must validate before commit and must not overwrite the current
  library by default.
- Encrypted restore uses prepare-then-commit: all document files, thumbnails and
  secure document artifacts are prepared and validated before one atomic Room
  metadata commit. Any prepare or transaction failure must clean prepared
  artifacts and restore zero documents.
- After the atomic Room commit succeeds, follow-up work such as OCR scheduling
  is best-effort and must not trigger rollback cleanup of prepared artifacts.
  Post-commit failures may be privacy-safely logged and recovered by retry or
  maintenance flows, but committed document rows must not be left pointing to
  deleted PDFs or thumbnails.
- Wrong password, tamper, corruption or interrupted restore must leave existing
  data unchanged.
- The backup password has exactly one owner at a time, and the owner closes it
  on every exit, cancellation included. Settings owns only the typed characters
  and wipes them on every exit, even when its coroutine never starts; it builds
  the `WipeablePassword` in the call that hands it to the backup repository.
  For a backup the repository owns it until the request is registered for the
  worker, then the worker; a caller that stops waiting must not close it, and
  a request the worker never took is discarded when the work finishes. For a
  restore the restore use case owns it. Use cases close it outside their
  `withContext`, because a cancelled caller never enters the block. Kept
  limit: if WorkManager drops the work before it runs while nobody waits, the
  request stays in the process-local registry until the process ends.
- The backup password fields (create and restore) declare themselves to the
  keyboard as password input, whether the password is shown or hidden, so the
  keyboard offers no suggestions for them and is asked not to learn what is
  typed (the keyboard app decides; it cannot be enforced).
- Backup UI consumes clean domain models plus the platform backup repository
  contract; SAF readers/writers, manifest refs, `.bdbak` staging and raw Android
  URI details remain inside `:data:backup`. Restore preview selected refs expose
  only safe UI fields to feature modules while data keeps the operational URI
  and entry list needed to restore.
- The encrypted workspace entry - not the manifest - carries document titles,
  folder names and reminders. Its payload is versioned separately from the
  archive; new optional fields are added without a version bump, and a reader
  that does not find one must fall back to the documented default rather than
  failing the restore. An unusable value restores as that default too.

### Editable Document Revision Boundary (2026-10-18 target)

R0 defines the contract; R1-R3 implement it before the R4 UI activates it.
Sensitive content includes entered text/date, signature pixels, geometry and
ordered element payloads, original/current PDFs and thumbnails.

- A versioned encrypted element payload and document-owned encrypted signature
  snapshot use the existing secure-storage boundary. Room stores only IDs,
  revision metadata and typed artifact references, not raw entered text. Settings
  signature replacement/deletion cannot mutate a committed document signature.
- One purpose-based access contract in `:domain:documents`, implemented in
  `:data:documents`, selects current for view/share/open/print/export/thumbnail/A4
  and source for editor/OCR/Smart/explicit original. Missing current content
  fails closed; it must never fall back to an unsigned source.
- Stage and validate PDF, thumbnail, payload and signature assets; publish
  references atomically in Room via the existing artifact commit/recovery owner.
  Preserve the prior revision until commit; reject stale saves; clean staging
  after failure/process interruption and retire old artifacts only after commit.
  A refresh failure after publication is not an uncommitted-save failure.
- Backup and active readers retain one consistent revision while cleanup runs.
  Deletion/orphan cleanup covers all owned assets. Cache identities include
  revision. OCR/Smart stay tied to source and do not learn entered content.
- No content/locators in logs, navigation or SavedStateHandle; drafts stay in
  memory and inherit secure-window/App Lock policy. No new permissions/SDKs.
- R1 implements `DocumentPdfAccess`/`DocumentPdfSelector`, purpose-matrix tests
  and `DocumentPdfSelectionBoundaryTest`. The PSI gate covers qualified,
  unqualified, callable, imported/aliased Kotlin reads and literal column names
  (including SQL), with named owners and no violation baseline. It does not
  resolve types, reflection, generated `componentN` or dynamically computed SQL
  identifiers. Private ambiguous domain fields and the existing module boundary
  gate complement that syntax check. R2/R3 still own active-reader retention,
  interruption, complete physical cleanup and revision-aware backup validation.
- R1's backup owner supplies one Room snapshot of source/current/editing refs.
  Until R3 writes archive v3, the v2 writer rejects any nonzero revision rather
  than exporting it without editability. No revision writer is activated by R1.
- **Page layout, target (R0, 2026-11-26; implementation pending,
  `docs/codex/PAGE_TOOLS_PLAN.md` sections 4.1-4.2, R1-R4 of that plan):**
  the encrypted element payload becomes v3 and carries the page layout (source
  page order plus an extra quarter turn per source index) beside the elements.
  No Room column, no migration and no archive format change; v2 payloads keep
  reading as source order without turns. Backup reads v3 before any build
  writes it: R4 (backup read) lands with or before R2 (first v3 writer), and
  restore rejects a malformed layout (non-quarter turn, missing or repeated
  page, wrong page count) before publication. The source stays byte for byte.
  `EDITOR` keeps selecting the raw source for the save renderer, the reset
  thumbnail and backup. The derived editing base (source plus layout, for the
  Fill preview and signature-field detection only) is plaintext document
  content: it lives only in the secure read scope of the editing session, is
  deleted on exit and on App Lock, and never enters routes, `SavedStateHandle`,
  FileProvider or logs. A PDF that is encrypted with an owner password is not
  laid out and is never rastered as a fallback.
- **Derived editing base (page tools R3a, 2026-11-27; supersedes the storage
  sentence of the bullet above: the base lives in its own private directory,
  not in the secure read scope):**
  - *Purpose:* the page Fill and sign draws on for a reordered or rotated
    revision: the raw source with the committed layout applied, in display
    order and rotation, so the viewer's `EDITING_BASE` and the Fill preview
    show what a save writes. Owner: `DerivedEditingBaseProvider`
    (`:data:signatures`) behind `DocumentEditingBaseAccess` (`:domain:documents`);
    directory owner `EditingBaseStore` (`:core:storage`). It is a named
    provider, not a `DocumentPdfPurpose` value: `DocumentPdfSelector` and the
    purpose enum are unchanged.
  - *Invariants:* (1) the plaintext base and its build temp exist only in
    `cacheDir/EditingBase/`, which no `FileProvider` root and no `ShareManager`
    document root contains; (2) it is built by `PageLayoutPdfWriter`, the
    function a revision save uses, with no stamps, into a temp file published
    only on success, so a refused write (encrypted source, writer error, out of
    memory) or a cancelled caller leaves no file; (3) one base per document
    revision, built once for concurrent requests; a new revision replaces it
    and a missing file is built again; (4) it is removed on `release` (editing
    ends, after a save, when the viewer is cleared), by the App Lock wipe
    (`clearReadableCaches`: every request made before the wipe, building or
    waiting on the build, ends refused with its temp deleted and the directory
    empty; only a request made after the wipe builds a base, and the viewer's
    resume after unlock makes that request) and by the cold-start sweep (`EditingBaseLeftoverOwner`); (5) share, print
    and open-with never get it: while the viewer shows it they get the current
    file; (6) the source layout (and a revision without a payload, or one that
    does not read, which Fill cannot open either) reads the raw `EDITOR` source
    and builds nothing; a payload that does not decode gets no base; `EDITOR` stays the raw source for
    the save renderer, the reset thumbnail and backup. Logs carry
    `SafeErrorCode`s only (`editing_base_*`), never paths, ids or layouts.
  - *Consumers:* the viewer's `EDITING_BASE` version
    (`RepositoryPdfViewerDocumentResolver`) and `PdfSigningRepository.renderPage`
    (Fill readability check and signature-field detection). The viewer also
    reads the committed layout through it to keep the page in view across the
    original and the display order (K3 row 3).
  - *Tests per invariant:* (1) `FileProviderHardeningConfigTest`,
    `ShareManagerTest` (a PDF in the directory is refused); (2)
    `DerivedEditingBaseInstrumentedTest` (page-for-page render equal to the
    saved revision, encrypted source refused) and the failure and cancellation
    cases of `DerivedEditingBaseProviderTest`; (3) `DerivedEditingBaseProviderTest`
    (single build, new revision, missing file); (4) `DerivedEditingBaseProviderTest`
    (release, release during a build, wipe refusing the building and the
    waiting request, no pre-wipe base handed out), `PdfViewerViewModelTest`
    (release calls, a refused request asked again on resume), `AndroidSensitiveOperationCacheCleanerTest`,
    `EditingBaseStoreTest`, `ProcessLeftoverSweepTest`,
    `ProcessLeftoverOwnerBindingTest`; (5) `PdfViewerViewModelTest` (external
    actions, also after resolving again and a resume); (6)
    `DerivedEditingBaseProviderTest` (source layout builds nothing),
    `CommittedLayoutReaderTest`, the unchanged `DocumentPdfSelectorTest`.
- **Layout-only payload read for Detail (page tools R3c, 2026-11-28):** the
  OCR coverage notice names displayed page numbers, so Detail reads the page
  order of the revision it shows. Owner: `DocumentRevisionReader.withLayoutPayload`
  (`:data:documents`), decoded by `CommittedLayoutReader` (`:data:signatures`)
  behind `CommittedPageLayoutQuery` (`:domain:documents`).
  - *Invariants:* (1) it decrypts the editing payload only, never the signature
    snapshot; (2) the bytes are borrowed: the decode runs inside the read on the
    same IO context, only the layout outcome (`Source`, `Applied(layout)` or
    `Unknown`) is returned, and the payload is wiped in `finally` on every exit,
    including a throwing decode and a caller cancelled before delivery, so no
    decrypted byte crosses a dispatcher boundary; (3) a missing or malformed
    row, a payload that does not read or decode, a page count other than the
    one Detail shows and a snapshot of another revision than the one shown are
    `Unknown`, and the notice then shows its title without page numbers; (4)
    the query is made only for a document with OCR layout JSON and a revision
    above 0, a failed query is `Unknown`, and nothing about it is logged.
  - *Tests:* (1)-(2) `DocumentRevisionReaderTest` (no signature registry
    lookup or signature-kind read even when the signature is registered and
    readable, while the full read of the same snapshot does request it; wipe
    whatever the block returns, after a throwing block and after a caller
    cancelled on a separate thread) and `CommittedLayoutReaderTest` (no
    signature lookup; wipe after decoded and undecodable payloads); (3) `CommittedLayoutReaderTest`;
    (4) `DocumentDetailViewModelTest`.
- **Full revision read (revision read wipe, 2026-11-28):** the committed
  editing payload and signature snapshot for the editor load and the revision
  save. Owner: `DocumentRevisionReader.read` (`:data:documents`).
  - *Invariants:* (1) every exit other than a returned `Read` leaves every
    buffer the read decrypted zeroed: (a) a readable payload with an unreadable
    signature snapshot (`Unreadable`), (b) any throw from the signature
    lookup or read, registry or store (for example a Room exception from the
    registry; `EncryptedDocumentPayloadStore` maps most file and crypto
    failures to `null`, which takes (a)), (c) a caller
    cancelled while the signature lookup is suspended, (d) a caller cancelled
    after the IO block finished, when `withContext` drops the result at its
    exit; (2) the exception or cancellation propagates unchanged, with no new
    result type and no log; (3) a returned `Read` carries the bytes intact, and
    ownership ends there: from then on they are the consumer's to wipe.
  - *Consumers:* `DefaultCommittedRevisionSource` ->
    `DocumentRevisionSigningRepository.loadRevision`, `.saveRevision` and
    `CommittedLayoutReader.read(documentId)`. Observed caller behavior, not
    changed by this entry: `LoadSigningSessionUseCase` decodes and wipes the
    signature PNG; `saveRevision` zeroes it on every exit (see "Revision save
    signature wipe" below).
  - *Tests:* `DocumentRevisionReaderTest`: (1a) unreadable signature snapshot,
    (1b) throwing signature lookup (registry) and throwing signature read
    (store seam), (1c) caller cancelled during the lookup,
    (1d) a signed and an unsigned result dropped at the dispatcher boundary
    (a manual caller dispatcher that queues the resumption of `read()`, then the
    caller is cancelled before it runs); (2) the propagation asserts of (1b)-(1d)
    and diff review for "no new log"; (3) a returned read hands over the very
    arrays it decrypted, unwiped.
- **Revision save signature wipe (2026-11-28):** the save side of the full
  revision read. Owner: `DocumentRevisionSigningRepository.saveRevision`
  (`:data:signatures`); the loader hand-off is owned by
  `SignatureRepository.loadSignatureBytes`.
  - *Buffers:* the committed snapshot PNG (`CommittedRevision.signaturePng`
    from the full revision read), the saved PNG a signature new to the session
    loads (`loadSignatureBytes`), and the loader's own decrypted array before
    it reaches its caller.
  - *Invariants:* (I1) the save owns each PNG array from its successful
    hand-off: the read returned a `Read`, or `loadSignatureBytes` returned;
    (I2) it keeps the array intact while `RevisionRenderer.render` (held bytes
    of `StampBitmapLoader`) or `RevisionPublisher.publish`
    (`DocumentRevisionCommitter` writes `RevisionSignature.New.pngBytes` into
    the snapshot during the commit) can read it; (I3) it zeroes it in one
    `finally` on every exit of `saveRevision`: an early validation return, a
    reset, a failed or throwing render, every publish outcome, the
    post-commit refresh, a throwing or cancelled saved-signature load, any
    other throw or cancellation, including exits before either consumer runs;
    outcomes, exceptions and cancellations propagate unchanged; (I4) an array
    `loadSignatureBytes` decrypted that `withContext` drops at its exit because
    the caller was cancelled is zeroed (through `producedOn`) and the
    cancellation propagates; a returned array is intact and the caller's.
  - *Consumers:* `SaveDocumentRevisionUseCase` (API unchanged),
    `PdfRevisionRenderer` / `StampBitmapLoader`, `DocumentRevisionCommitter`
    (does not wipe; ownership stays with the save); for (I4) the five
    `loadSignatureBytes` callers (`DocumentRevisionSigningRepository`,
    `SelectSigningSignatureUseCase`, `LoadSavedSignatureBitmapUseCase`,
    `BdbakSavedSignature`, the `StampBitmapLoader` fallback). Their own
    post-use wipes are not part of this entry (Project Memory, Open
    Follow-Ups).
  - *Test doubles:* `RevisionSaveFakes` (copies the bytes inside the render
    and publish calls), the `DocumentRevisionSigningRepositoryTest` fakes and
    `RevisionSaveDeviceHarness` (a fresh array per read and load; the fake
    publisher copies `New.pngBytes` while publishing).
  - *Tests:* (I1)/(I3) `RevisionSaveSignatureWipeTest`: every validation exit,
    the new and the kept signature through every render and publish outcome,
    reset, cancellation from render, publish, the reset thumbnail, the
    post-commit refresh and the saved-signature load; (I2) the same tests
    assert copies taken during render and publish, and on a device
    `RevisionSaveSnapshotDeviceTest` (`:app` androidTest, production
    committer) proves the committed snapshot decrypts to the fixture PNG;
    (I4) `SignatureLoadHandOffTest`. A dropped wipe is behaviourally tested,
    not statically detected (review only).

### Reminder And Notification Boundary

- Due-date reminders are local only. Nothing about a reminder leaves the device:
  no cloud scheduling, no push channel and no analytics carrying due dates,
  titles or reminder identifiers.
- `POST_NOTIFICATIONS` and `RECEIVE_BOOT_COMPLETED` are the only permissions the
  reminder path declares. Exact-alarm permissions are deliberately not requested;
  scheduling stays on WorkManager.
- The reschedule receiver is not exported and acts only on `BOOT_COMPLETED`,
  `TIME_SET` and `TIMEZONE_CHANGED`. It reads committed reminders locally and
  hands them to the scheduler; it renders nothing and logs nothing about them.
- The intent that opens a document from a notification addresses the activity
  explicitly. There is no exported intent filter and no public URL deep link, so
  no other app can ask BeamDocs to open a document. Its data URI carries an
  opaque notification identifier, never a document title, reminder id or path -
  the platform logs intent data system-side.
- A saved reminder must never depend on notification permission. Saving stays
  valid when notifications are blocked; the UI names which switch is off instead
  of reporting a generic failure.

### App Lock Boundary

- App Lock is a UX/security gate, not encryption.
- Debug/dev `adb run-as` access to the app sandbox is expected for debug builds
  and is not a valid release-security or App Lock bypass test. App Lock must
  block UI content, lifecycle resume exposure and recents/screenshot snapshots;
  encrypted storage must keep visible app-private files unreadable as plaintext
  PDF/JPG/OCR content.
- Use BiometricPrompt or device credential for v1; do not add a custom PIN.
- While the persisted App Lock setting is still loading, app content must not
  render behind the gate. When App Lock is enabled, `FLAG_SECURE` applies
  globally to app routes to protect recents/background snapshots.
- Sensitive screens should use `FLAG_SECURE` where appropriate:
  document preview, OCR viewer, signatures, backup and restore.
- Screenshot access is a user-controlled, DataStore-backed privacy preference
  that defaults to disabled. Its informed-consent dialog explains that
  screenshots, screen recordings and recent-app previews can expose document
  content. A stored consent intentionally overrides `FLAG_SECURE` for every
  route, including App Lock; revoking consent restores the normal route and
  App Lock policy immediately. This changes display-capture protection only,
  never the App Lock access gate or storage-encryption boundary.
- App Lock follows a session rule that reads no time (B3b, 2026-11-21): while
  App Lock is enabled, the app is locked when this process has no successful
  unlock yet or when the app went to the background after the last unlock. A
  real background therefore locks immediately, and the return stays locked
  until authentication succeeds, whatever the device clock says. The former
  zero timeout compared the device clock with a background timestamp, so a
  clock set back while BeamDocs was in the background skipped the unlock.
  Lock state lives in memory: a new process starts locked. Theme, locale or
  other configuration changes are not user backgrounding events and must not
  relock an already-unlocked active session.
- User-initiated trusted external activities from Settings, such as opening the
  privacy policy or Play Store rating page, do not relock an already-unlocked
  active session on immediate return. The trusted-external marker is one-shot
  and cleared when BeamDocs foregrounds again; ordinary backgrounding still
  locks immediately.
  Marker armed only after a start (PDF import picker 2026-11-28, Rafael;
  extended to every `:app` marker site except the scanner, slice C
  2026-11-28; the scanner follows its own form I3s below, slice 3
  2026-11-29). Owner: `startTrustedExternal` in
  `app/.../navigation/TrustedExternalLaunch.kt`.
  - **Purpose:** a start that cannot happen must not leave the marker armed,
    because an armed marker makes the next real background skip the lock and
    the readable-cache clearing, so decrypted readable caches would survive a
    background that should have cleared them and the app would reopen without
    the gate.
  - **Invariant (I3):** the marker is armed exactly once, only after a
    confirmed synchronous start success: `start` returned true. A failure
    (`start` returned false, or threw anything; the exception propagates as
    the same instance) arms nothing. Building the intent, any fallback between
    intents and the handling of a failure stay with each site and are
    unchanged: the privacy policy start and the store listing (`market://`,
    then the Play web page on `ActivityNotFoundException`) still propagate an
    unhandled failure; the reminder walk (`ReminderNotificationSettings`)
    still returns normally when no candidate resolved, and now arms nothing
    then; the import picker still shows its no-picker message. The marker
    stays one-shot and is cleared when BeamDocs foregrounds again. A start is
    asynchronous, so a successful start still returns without a lock gate.
  - **Consumers:** the four sites, each passing the marker callback (it
    reaches `AppLockViewModel.onTrustedExternalActivityStarted`, unchanged) to
    `startTrustedExternal`: `launchPrivacyPolicy` and `launchStoreListing` in
    `navigation/SettingsPlatformHostFactory.kt`, reached unchanged through
    `ShellDestinations` -> `SettingsSections` -> `SettingsPlatformHost`;
    `launchReminderNotificationSettings` in
    `navigation/ReminderNotificationHostFactory.kt`, reached unchanged through
    `DocumentWorkspaceDestinations` -> `DocumentDetailRoute` -> the
    saved-reminder snackbar in `ReminderNotificationHost`; and
    `launchImportPicker` in `navigation/ScanFlowLaunchers.kt`. Reminder target
    selection, the notification permission prompt and reminder scheduling
    keep their owners.
  - **Checks:** `TrustedExternalLaunchTest` (JVM, the rule itself);
    `TrustedExternalLaunchInstrumentedTest` (D1, each production function
    with a scripted `ContextWrapper`: success arms once after the start,
    `ActivityNotFoundException` and other failures propagate the same
    instance and arm nothing, the store fallback and reminder walk order,
    reminder exhaustion returns normally and arms nothing; mutations m1-m3,
    arming before the start at each of the three sites, each turn their
    cases red); `ImportPickerLaunchInstrumentedTest` (unchanged); a D0 run of
    the three entries showing the external screen with BeamDocs STOPPED in
    the same process and Back returning to the expected screen. That an
    unarmed real background locks and clears caches is pinned by
    `AppLockViewModelTest`. No check stops a caller arming the marker outside
    `startTrustedExternal` (see `docs/codex/PROTECTED_DECISION_REGISTRY.md`).
  - **Residual risk:** an external activity that does not take BeamDocs to
    `ON_STOP` (for example a translucent one) does not consume the marker, so
    it stays armed for the next Home; this is the pre-existing lifecycle
    policy, unchanged, and any change is a separate decision. The scanner is
    covered by I3s below.
- Scanner launch and the App Lock marker (I3s, slice 3 2026-11-29). Owners:
  the send-failure classifier `isIntentSenderStartFailure` in
  `core/scanner/.../scannerapi/ScannerStartFailure.kt` (moved there by
  `scanner-start-failure-message`, logic unchanged); the marker callbacks
  `launchScannerTrusted` and `disarmIfTrustedStartFailed` in
  `app/.../navigation/TrustedExternalLaunch.kt`; the skipped-background
  record and replay in `AppLockViewModel`.
  - **Purpose:** the scanner launch returns normally even when the scanner
    never starts: AndroidX activity catches the
    `IntentSender.SendIntentException` of `startIntentSenderForResult` and
    posts a `RESULT_CANCELED` result whose intent has the action
    `StartIntentSenderForResult.ACTION_INTENT_SENDER_REQUEST` and the extra
    `EXTRA_SEND_INTENT_EXCEPTION`. A marker left armed then would make the
    next real background skip the lock and the readable-cache clearing; a
    background the marker already skipped would stay skipped.
  - **Invariants (I3s):**

    | Case | Marker | Next real background |
    |---|---|---|
    | `launch` returns normally, scanner starts | armed once, after `launch` returned | the scanner's own `ON_STOP` is skipped (as before); `ON_START` on return consumes the marker |
    | `launch` throws synchronously | never armed; the same exception instance propagates (otherwise unhandled, as before) | locks and clears per policy |
    | posted send failure, delivered before any `ON_STOP` | disarmed when the result arrives | locks and clears per policy |
    | posted send failure, delivered after an `ON_STOP` that the marker skipped (`ON_START` not yet run) | disarmed, and the skipped background is applied at that moment: `backgroundedSinceUnlock`, lock per policy, `clearReadableCaches` with the `externalScannerActive` value recorded at that `ON_STOP` | the following `ON_START` (marker now false) refreshes the lock state, so the gate shows |
    | posted send failure, delivered after both a skipped `ON_STOP` and the `ON_START` that consumed the marker (main-thread stall) | marker already consumed; the skipped background is applied when the failure arrives, as above | the gate shows from that moment; content may have been visible between `ON_START` and the failure (residual risk) |
    | ordinary cancellation (user backs out; `RESULT_CANCELED` without the send-failure shape) | untouched (consumed by `ON_START`, as before) | unchanged |
    | configuration change while armed | `ON_STOP` with `configurationChangeInProgress` returns first and records nothing | unchanged |

    The skipped-background record is reset by every arm
    (`onTrustedExternalActivityStarted`), kept by the foreground that
    consumes the marker, and cleared by the replay. The replay shares one
    private function with `onAppBackgrounded`; the lock state is set before
    the cleaner runs, so a cleaner failure propagates with the app already
    locked. The classifier reads only the result code, the action and the
    presence of the extra; the intent and the exception are not logged,
    stored or forwarded. `ScannerClient.parseResult` calls the same
    classifier, so the send failure maps to `ScannerResult.ScanFailed`
    (`BeamDocs_App_Flow.md` -> Scan / Import, scanner start failure); the
    disarm and the replay above do not depend on that mapping.
  - **Consumers:** `ScannerLaunchEffects` (`navigation/ScanFlowEffects.kt`)
    calls `launchScannerTrusted` with the real `scanLauncher.launch`;
    `rememberScannerResultLauncher` (`navigation/ScanFlowLaunchers.kt`) runs
    `disarmIfTrustedStartFailed` on every scanner result, then the unchanged
    `onScannerActivityResult` in a `finally`; `NavGraph` builds
    `TrustedExternalCallbacks` from
    `AppLockViewModel.onTrustedExternalActivityStarted` and
    `onTrustedExternalActivityNotStarted`. Only the scanner result calls
    `onTrustedExternalActivityNotStarted`. The four I3 sites, the lifecycle
    caller (`AppShellEffects`), `AppLockUiState` and the cache cleaner are
    unchanged.
  - **Tests per invariant:** arm after `launch`, never on a throw:
    `TrustedExternalLaunchTest` (JVM). Posted send failure through the real
    activity registry (a cancelled `PendingIntent`): order launch, arm,
    disarm once, then the result handler: `ScannerResultLauncherInstrumentedTest`
    (D1); the same class pins the classifier negatives (null data, action
    without the extra, wrong or missing action with the extra, `RESULT_OK`)
    and that a throwing disarm still runs the result handler once and
    propagates. Failure before a background, after a skipped background, the
    stall order, the throwing cleaner, the configuration change and the
    unchanged successful start with a record reset by a new arm:
    `AppLockViewModelTest` (JVM). Mutations m1-m10 each turn these red
    (slice 3 report). Not automatically checked: that `NavGraph` passes
    `onNotStarted` and that `ScannerLaunchEffects` calls
    `launchScannerTrusted`; both are two-line wiring checked by review and by
    the real-scanner D0 run (Back from the scanner, and a finished scan, each
    return without the gate; Home then locks).
- The App Lock switch lives on the root Settings screen, so turning the gate on
  or off is a one-tap action. Enabling still requires a configured device
  credential and the system confirmation, and only persists on success.
  Disabling is immediate and does not re-authenticate: reaching Settings already
  requires an unlocked device, and App Lock is a UX/security gate, not
  encryption, so a prompt on disable adds friction without closing a threat.
- A confirmed credential in the enable flow must both persist the setting and
  report the unlock, so the background the credential dialog caused no longer
  counts as a background after the last unlock. Without that, the session rule
  gates the user immediately after they authenticated. A real
  minimize-and-return after App Lock is on must still lock immediately.
- App Lock on, no device credential (2026-12-23). Owners: the gate state and
  tap rules `AppLockGatePolicy` in `core/security/.../AppLockGatePolicy.kt`;
  the device-credential reads `DeviceCredential` in
  `app/.../applock/DeviceCredential.kt`; `AppLockOverlay` applies both.
  - **Purpose:** a locked app on a device without a secure lock must not be a
    dead end. Before, the unlock button did nothing and said nothing there.
    The gate now says what is missing and leads to Android's lock setup. The
    contract does not depend on how the state arose: removing the device lock
    while App Lock is on is the confirmed way, and device-to-device transfer
    is not excluded. In this state the gate cannot add protection, because
    anyone holding the device can set a new lock and then confirm it; it
    removes the dead end and keeps the setting.
  - **Invariants:**
    - C1, state: while the app is locked, the gate offers unlock when
      `KeyguardManager.isDeviceSecure` is true. When it is false, or there is
      no `KeyguardManager`, the gate shows the same icon and title, the body
      `app_lock_device_lock_required` and one always enabled button,
      `app_lock_set_device_lock_action`; the unlock button is not shown.
    - C2, setup: the button starts the first of `ACTION_SET_NEW_PASSWORD`,
      `ACTION_SECURITY_SETTINGS` and `ACTION_SETTINGS` that starts. It is a
      plain `startActivity`, not the unlock launcher, so the setup screen has
      no result that can reach the unlock handling. It is not a trusted
      external activity: the marker is not armed. When none starts, the gate
      stays as it is and the button can be pressed again.
    - C3, reads: the device state is read when the gate appears and on every
      `ON_RESUME`, in both directions, and is never saved; a recreated
      activity reads it again.
    - C4, no prompt: when an unlock tap gets no credential intent, nothing is
      launched, no prompt is pending and the gate changes to the C1 state
      without a device credential.
    - C5, unlock: only a confirmed credential (`RESULT_OK` of the prompt)
      unlocks; setting a device lock alone does not. A cancelled prompt, or
      one whose start throws `ActivityNotFoundException` or
      `SecurityException`, leaves the app locked, no prompt pending and the
      button enabled. Any other exception from a prompt or setup start is a
      defect and propagates.
    - C6, unchanged: this path never writes the App Lock setting, which stays
      on throughout. The session rule above, `FLAG_SECURE` and what is
      composed under the gate are the same in both states. Leaving for the
      setup screen is an ordinary background, so the existing readable-cache
      wipe runs then too (intended). "The return stays locked until
      authentication succeeds" stays true as written.
    - C7, one owner: `DeviceCredential` holds the only production reads of
      `isDeviceSecure` and `createConfirmDeviceCredentialIntent`, and the list
      of setup screens. No log line and no permission belongs to this path;
      the only device state read is whether there is a secure lock.
    - C8, low window: when the window is too low for the gate's content, the
      content scrolls, so the button stays reachable in both states. When the
      content fits, the action sits near the bottom of the safe drawing area.
  - **Measured, not guaranteed by Android:**
    - (observed) API 33 emulator without a device lock:
      `ACTION_SET_NEW_PASSWORD` opens the screen-lock choice,
      `ACTION_SECURITY_SETTINGS` the Security page (one tap more) and
      `ACTION_SETTINGS` the Settings home.
    - (observed) An API 34 emulator image without a Settings app starts none
      of the three; each start throws `ActivityNotFoundException`. What they
      open on API 34 with a Settings app is not measured.
    - (observed) On API 33 the way out pauses and stops the activity; one Back
      starts and resumes the same instance.
  - **Consumers:** `AppLockOverlay` (`navigation/AppLockOverlay.kt`), the one
    caller of `AppLockGate`; `rememberSettingsPlatformHost`
    (`navigation/SettingsPlatformHostFactory.kt`), whose enable flow in
    Settings is unchanged. Both take a `DeviceCredential` as a parameter; the
    test double is `FakeDeviceCredential` (androidTest).
  - **Tests per invariant** (`AppLockOverlayInstrumentedTest` drives the
    production overlay in the production shell with a fake device lock):
    - C1: `AppLockGatePolicyTest` (JVM), `AppLockGateModeInstrumentedTest`
      (body, single button, callback, enabled state) and
      `AppLockOverlayInstrumentedTest`
      (`firstShownWithoutADeviceLockAsksForOne`,
      `firstShownWithADeviceLockOffersUnlock`,
      `aDeviceWithoutAKeyguardServiceAsksForADeviceLock`).
    - C2: `AppLockGatePolicyTest` (order, first start wins, none starts) and
      `AppLockOverlayInstrumentedTest` (`setupStartsTheFirstScreenThatOpens`,
      `setupFallsBackInOrder`, `setupThatOpensNothingCanBeTriedAgain`: plain
      starts in order, never the unlock launcher).
    - C3: `AppLockOverlayInstrumentedTest`
      (`aDeviceLockSetWhileAwayIsSeenOnResume`,
      `aDeviceLockRemovedWhileAwayIsSeenOnResume`,
      `aRecreatedActivityReadsTheDeviceAgain`,
      `aDeviceLockRemovedDuringThePromptAsksForOneAfterTheCancel`).
    - C4: `AppLockGatePolicyTest` and `AppLockOverlayInstrumentedTest`
      (`unlockWithoutAPromptSaysADeviceLockIsNeeded`).
    - C5: `AppLockGatePolicyTest` (a prompt that does not start, other
      exceptions) and `AppLockOverlayInstrumentedTest`
      (`aPromptThatCannotStartCanBeTriedAgain`,
      `aCancelledPromptKeepsTheAppLockedAndTheButtonEnabled`,
      `onlyAConfirmedPromptUnlocks`).
    - C6: `AppLockGateCoversShellInstrumentedTest` (in both states the gate
      fills the window, takes the taps and is alone in the accessibility
      tree), `AppLockViewModelTest` (a background locks and wipes, the return
      stays locked) and `AppLockOverlayInstrumentedTest`
      (`leavingForSetupIsAnOrdinaryBackground`: the wipe on the way to setup;
      `setupDoesNotExemptTheNextBackgroundFromTheLock`: the marker is not
      armed).
    - C7: `DeviceCredentialOwnershipTest` (structural: it counts names in
      source) and `SettingsPlatformHostInstrumentedTest`.
    - C8: `AppLockGateLegibilityInstrumentedTest`
      (`inALowSplitScreenTheButtonCanBeReachedAndPressed` 360 x 320 dp,
      `inANarrowSplitScreenTheButtonCanBeReachedAndPressed` 320 x 360 dp,
      `onASmallPhoneOnItsSideTheButtonCanBeReachedAndPressed` 640 x 360 dp:
      PL, DE and FR up to 200 % text, both states). Lower windows and a real
      split screen have no committed test.
  - **Not proven by a test:** the real credential prompt and Android's setup
    screens opened from the gate (checked by hand), an API 34 image with a
    Settings app, a physical phone, and TalkBack.

---

## Privacy-First Trust Layer Program

Most trust-layer slices are now implemented and should be treated as baseline
architecture. Use this table as the boundary map for regression protection and
future changes. New trust-layer work still lands in small slices; do not combine
backup encryption, local storage encryption, migration and App Lock in one PR.

| Slice | Name | Scope | Exit gate |
| ---: | --- | --- | --- |
| 1 | Privacy Baseline | Remove direct Firebase/Crashlytics/BOM/plugin/metadata if present, confirm no real `INTERNET` or `ACCESS_NETWORK_STATE`, force `allowBackup=false`, keep analytics no-op/local. ML Kit may bring Firebase component/DataTransport runtime transitively only as a documented scanner/OCR exception. | Manifest/config tests, dependency check where useful, compile. |
| 2 | Privacy Types And Logger | Add privacy-safe logger, allowlisted metadata, safe error codes, redacted value types and no raw `Exception.message` in UI/logs. | Redaction/unit tests, compile. |
| 3 | Operational URI Boundary | Add `OperationalUri`/`RedactedUri`; block raw URI persistence and UI/debug leaks. | ViewModel/state tests and leak checks. |
| 4 | SAF Export And FileProvider Hardening | Harden export/share/open paths, default export naming and FileProvider roots. | Share/export smoke or tests, manifest/provider review. |
| 5 | SecureDocumentStore Interface First | Add gateway for PDF, thumbnail and OCR artifact reads/writes; wrap existing storage initially. | Existing behavior unchanged, repository tests. |
| 6 | Keystore Envelope Encryption | Encrypt new local document binaries/artifacts only. No existing-data migration in this slice. | Key/error/fallback tests. |
| 7 | Backup Format Skeleton | Define `.bdbak` limits, header, manifest schema and parser/writer bounds. | Compatibility and limit tests. |
| 8 | Encrypted Backup Create | Add wipeable password type, PBKDF2-HMAC-SHA256 MVP KDF, AES-256-GCM per-entry encryption and nonce discipline. | Wrong password/tamper/nonce tests. |
| 9 | Restore Staging | Validate encrypted backup into isolated staging before main-index commit. | Tamper/corruption/no-partial-commit tests. |
| 10 | Restore Commit Merge-As-New | Commit restored documents as new items with collision-safe IDs/names. | Collision and failed-restore tests. |
| 11 | Existing Storage Migration | Move existing PDF and thumbnail records into `SecureDocumentStore` with crash resume and rollback through an app-private migration journal. | Migration interruption and plaintext-leftover checks. |
| 12 | SecurityGate And App Lock | Add unlock gate, timeout/background behavior and sensitive-screen `FLAG_SECURE`. | Lifecycle, route and screenshot-policy checks. |

### June 2026 security scans (closed)

Two scans from 2026-06-14 were kept in `security_scans/` until 2026-11-21 and
removed from the tree then; git history keeps them (last present at `3254bc05`).
They describe code that has changed since. No finding is open:

- Privacy trust layer scan at `ea70f2df`, findings 1-7 (stable plaintext PDF
  cache, `.bdbak` AAD over mutable metadata, content before the App Lock state
  loads, partial restore commit, raw names/paths/exceptions in logs, unbounded
  restore read, document metadata in recents snapshots): the rescan at
  `3f0a2f85` found no issue on each of these surfaces.
- Rescan finding BD-RESCAN-001 (OCR enqueue failure after the restore commit
  deleted committed artifacts): fixed. Post-commit work runs best effort in
  `RestoreFollowUpScheduler`, the rule is under Security Boundaries (restore),
  and `CommitBdbakRestoreUseCaseTest.invoke_keepsCommittedArtifactsWhenOcrEnqueueFailsAfterAtomicSave`
  guards it.

---

## Secure Backup Format Constraints

Target `.bdbak` constraints:

- `MAX_ARCHIVE_BYTES = 2_147_483_648`
- `MAX_MANIFEST_BYTES = 1_048_576`
- `MAX_ENTRY_BYTES = 524_288_000`
- `MAX_ENTRY_COUNT = 2_000`
- `MAX_REF_LENGTH = 256`

Header expectations:

- magic
- version
- `kdfAlgorithm`
- KDF params
- salt
- archive nonce/material as required by the final format
- header covered as AES-GCM AAD

Manifest expectations:

- stable schema version
- no raw OCR text
- no raw entity values
- no local app paths
- no SAF URIs
- no billing/Pro state
- no DataStore dump
- only restore-safe metadata and logical refs

---

## Logging And Diagnostics

Smart Naming shadow diagnostics are stored only as local aggregate periods in DataStore. A period
contains the closed schema version/label, collection-start time and aggregate counters; a schema
change archives the prior aggregate and keeps at most five archived periods. Debug UI may show
only these closed labels, periods and counters. It must never accept free-form notes or expose
document names, OCR text, issuer/title/entity values, paths or URIs.

adb diagnostics: no component answers `adb` today (the D2 drain report, the only one, was removed
in D5 on 2026-11-07). A future one exists only in the debug source set, so the release manifest
has none, and is guarded by `android.permission.DUMP`, which only the shell and the system hold.
It only reads, answers through the broadcast result rather than logcat, and returns counts under
fixed keys; a failure names the exception class, never its message. File counts are made on the
device through `run-as`, so no file name leaves it; a listing, read or key that fails or is missing
reports `error` or `incomplete`, never zero.

Privacy Types And Logger baseline:

- Production code logs through `PrivacyLogger`; direct `Timber` usage is
  limited to app bootstrap and the logger boundary.
- Log calls accept `SafeErrorCode` plus `PrivacyMetadata` made from
  allowlisted `PrivacySafeString` values.
- Typed privacy metadata rejects unsafe keys instead of silently accepting or
  dropping them.
- `DocumentRef` is the log-safe document identity marker; raw document IDs,
  paths, URIs, OCR snippets and user labels must not be logged.
- Recognised text on Search result lists (szukaj-b P5, 2026-12-19; rules in
  `BeamDocs_App_Flow.md` -> "2026-12-19 Search match"): a result whose query
  word is found only in the recognised text shows one line of that text, the
  match highlighted, in the Search hosts only (Start and Dokumenty overlay,
  folder and nested list search). This is the first place where recognised
  text is visible on a list. The line follows the window's existing rules:
  with App Lock off, or with screenshot consent given, it can appear in
  screenshots and in the recent-apps preview, as titles do today; with App
  Lock on and no consent the window is secure (`BeamSecurityPolicy`, unchanged,
  pinned by `BeamSecurityPolicyTest`). Nothing is stored, logged or sent: the
  match is derived in memory, never saved in saved state, and the state and
  binding types of the list (`DocumentUiModel`, the list and Search UI states,
  the card status and bindings) print no user content in `toString` (counts,
  ids and flags only; `DocumentSearchMatchPrivacyTest`,
  `SearchMatchPrivacyInstrumentedTest`).
- Performance diagnostics may log timing events for app startup, list mapping,
  thumbnail cache reuse, secure PDF materialization, viewer open/render, share
  preparation, maintenance workers and scan/import commit steps. Allowed
  metadata remains limited to durations, counts, enum-like statuses, booleans
  and `DocumentRef.asMetadataValue()`.

Allowed:

- Stable error codes.
- Allowlisted technical reason codes.
- Counts, booleans and coarse status values.
- Redacted local QA exports when explicitly requested.

Forbidden:

- Raw OCR text.
- Document titles, file names, folder names or user-entered labels.
- Entity values such as issuer, IBAN, amount, address, phone or email.
- SAF URIs and local file paths.
- Signature image data or placement internals.
- Passwords, derived keys, salts/nonces tied to a user archive in logs.
- Raw `Exception.message` in UI or logs.

---

## Google Play Data Safety Direction

BeamDocs should aim for the narrowest truthful Data Safety posture:

- No account required for core local scanning.
- No BeamDocs document cloud.
- No external analytics or crash SDK by default unless explicitly approved.
- User-selected SAF providers may sync files according to the provider's own
  behavior; BeamDocs must describe this as user-chosen export/backup, not
  BeamDocs cloud.
- Billing data is handled by Google Play Billing when Pro is implemented.
- Current release billing boundary is intentionally fail-closed:
  `ProAccessManager` may read stored entitlement and accept upgrade requests,
  but production source sets must not contain fake Pro managers, hidden
  entitlement toggles or manual Pro status mutation. Until Google Play Billing
  is implemented, release upgrade requests do not unlock Pro locally.
- Temporary Pro QA may layer an in-memory debuggable-build override behind
  `ProAccessManager` so existing feature gates can be screenshot-tested as Pro.
  This override must not persist to DataStore, must reset on app restart, must
  be release-invisible and must not become a purchase/entitlement source.

Before release, verify the Data Safety form against actual dependencies,
permissions, logging, backup/export behavior and any diagnostic tooling.

---

## Security Checklist

Before completing a security/privacy slice, check:

- No new broad storage permission.
- No new external network path for document data.
- No raw sensitive values in logs, UI state strings, Room, DataStore or nav args.
- Debug screenshot and Pro QA toggles are unavailable in release builds and do
  not persist state across app restarts.
- FileProvider exposes only intended paths.
- Temporary files are cleaned on success/failure.
- Destructive operations preserve confirmation/undo behavior where appropriate.
- Backup/restore validates untrusted input and avoids partial commits.
- Migration is resumable or explicitly safe to retry.
- App Lock changes handle background/resume/deep-link behavior.
- App Lock/background hardening clears readable PDF/thumbnail/OCR temp/scanner
  UI caches where safe; do not treat debug `run-as` sandbox visibility as an
  App Lock failure.
- Notification copy and lock-screen preview behavior avoid raw sensitive values
  when reminders or background status are touched.
- Reminder work stays on WorkManager; no exact alarms, and no permission beyond
  `POST_NOTIFICATIONS` and `RECEIVE_BOOT_COMPLETED` is added for it.
- Broadcast receivers stay non-exported and act only on the actions they declare.
- Tests or manual checks match the touched boundary.

---

## Release Gates

Security/privacy release gates:

- Manifest privacy baseline is verified.
- No release build includes debug-only model/runtime assets without approval.
- No raw OCR/entity/path/URI/password leaks are known.
- FileProvider roots are reviewed.
- Backup/restore behavior is honest in UI copy.
- App Lock is either not shipped or tested against bypass-prone lifecycle paths.
- Due-date notification privacy is reviewed against lock-screen behavior.
- Google Play Data Safety matches runtime behavior.
- Final privacy/security risk note exists in release notes or project memory.
