# Maintainability Plan

**Status:** draft 2026-10-24, updated 2026-10-25 with phase C0 from the
data-safety review and with two review rounds on the plan itself (phase D
rewritten, decisions renamed DQ1-DQ8 so they cannot be confused with slices
D0-D5). Updated 2026-10-26 with the planned phases K (module contracts) and
SEC (security and lifecycle evidence), which grow with the C0 fixes and do not
gate them. Updated 2026-10-30: DQ1 approved with a proven `run-as` snapshot
as the A065 rollback (phase D, D0), and phase BK added as a release condition
for complete `.bdbak` restore (three review rounds). Progress per slice is in
section 11 (Status); T1 (Room 2.8.5) and T2 (one JDK) merged 2026-11-14. Every slice waits for Rafael.
**Baseline:** `origin/main` 3887d89e, measured 2026-10-24. Re-measure before a
slice starts; the numbers below go stale.

## 1. Problem

BeamDocs is in good shape by the usual measures. There are no TODO, FIXME or
`@Deprecated` markers, no `runBlocking` or `GlobalScope`, and the size and
platform-boundary baselines are empty. Test code is roughly the same size as
production code. The debt that remains sits in a few places, and each one makes
the next feature or bug fix more expensive than it should be:

- some writes and cleanups race with each other or skip their own leftovers, so
  a saved document can lose its save and an abandoned scan can keep an
  encrypted copy on disk (phase C0);
- coroutine cancellation is swallowed in production catch-alls, so a cancelled
  operation can be logged and shown as a failure;
- the data layer still carries upgrade bridges for an installed base that does
  not exist;
- the toolchain is pinned two years back and has started to block libraries;
- a few contracts are wider than their callers need, which multiplies test
  fakes;
- one feature module holds almost a quarter of the production code and blocks
  three reserved modules;
- some rules hold only by convention: dispatchers, clock, file size outside UI,
  lint outside `:app`.

The cheapest moment to fix most of this is before the first release. After the
first install a migration squash costs at least two release cycles, and so does any
data-format bridge.

## 2. Outcome

The app is "easy to keep developing" when the following holds, and every point
is either enforced by a gate or measured by a number in section 9:

1. A failure path never hides cancellation. Gate:
   `SuspendCatchAllCancellationTest` at zero. Cleanup after a transaction
   depends on whether the transaction ran, not on whether an exception arrived.
   No document row is rewritten from an earlier full read outside a
   transaction. A cleanup that decides "this is still a draft" or "nobody owns
   this file" makes that decision atomically with the deletion.
2. Each protected rule has one implementation site. Document deletion goes only
   through `DeleteDocumentUseCase`, and OCR enqueue goes through one policy.
3. The schema starts the first release at version 34, without upgrade-only
   code. Existing databases migrate 33 → 34 in place, and new installs create
   34 directly; no step requires uninstalling the app. Every later change gets
   a migration, an exported schema and a test, as
   `DatabaseMigrationCoverageTest` already requires.
4. The toolchain is on current stable lines and is updated on a schedule, not
   when something breaks.
5. A consumer depends on the narrowest contract it uses, and test fakes are
   shared instead of copied.
6. Threading and time are injected everywhere outside the composition root.
7. Feature modules match product areas, and no module is reserved but empty.
8. CI runs what the local gate runs, plus lint for every module and a small
   instrumented smoke.
9. The docs an agent must read stay small, and closed plans stay out of the
   default read path.

## 3. Constraints

- Priority order from `AGENTS.md`: privacy, then data safety, then core
  reliability, ahead of maintainability. No slice may weaken an earlier
  priority to buy a later one.
- Protected areas are touched in phases D (data model, migrations,
  backup/restore), C0 (scan/save semantics, destructive flow, OCR status,
  backup/restore, retention), C2 and C3 (destructive flow, OCR background behaviour), F
  (startup, navigation wiring) and T5 (targetSdk behaviour). Each of those
  slices needs Rafael's explicit scope before code, using the protected-scope
  message: table, measured effect, what stays untouched, one question.
- Standing rule (`docs/design/ARCHITECTURE_REVISION_FOLLOW_UPS.md` item 4): a
  class at 8/8 constructor dependencies is split only when a slice needs a
  ninth. Slice F2 proposes superseding it for `DocumentsViewModel`, and that is
  decision DQ6.
- `AGENTS.md`: no new gate baseline without Rafael's approval. Every ratchet
  proposed below is listed as a decision.
- Rafael prefers simplicity over reach. Where a choice is between keeping a
  compatibility layer and dropping an edge case, this plan drops the edge case
  and states the cost.
- Closed plans stay in `docs/codex/` because code and owner documents link to
  them (`docs/README.md`). Phase H does not move them.
- One concern per slice. No slice mixes a library upgrade, a behaviour change
  and a refactor.
- Document keys live in Android Keystore and are deleted on uninstall. No step
  of this plan may require uninstalling a device whose data must survive, and
  a file copy of app data is not a backup of encrypted documents (phase D).

## 4. Approach

The plan fixes the debt in place, phase by phase, with a gate landing in the
same slice as each fix, so it cannot come back. Phases run in risk order:
correctness first, then the data transition (it only gets more expensive),
then the toolchain (it unblocks libraries and tooling), then structure.

Rejected alternatives:

- **Big-bang rewrite or a "clean architecture" restructure.** The module map
  and gates are already sound. A rewrite would throw away 400+ test files of
  behaviour proof.
- **Room 3 now.** It drops `SupportSQLite`, and all 32 migrations are written
  against `SupportSQLiteDatabase`. After the D phase only `MIGRATION_33_34` is
  left to port, so it becomes cheap then (slice T7).
- **Adding detekt or ktlint as the first step.** The project's own PSI gates
  already cover the structural rules that matter. A generic linter with a big
  baseline adds noise before it adds value. It is an optional slice (Q6).
- **Archiving closed plans into another folder.** This would break links from
  code and owner documents. Phase H keeps them out of the read path instead.

## 5. Decisions Needed From Rafael

| # | Question | Recommendation | Why the alternative is worse |
|---|---|---|---|
| DQ1 | Squash the Room schema in place to version 34 before the first release (migrations 1 → 33 removed, one kept `MIGRATION_33_34`), and delete the upgrade-only bridges once the drain is proven (phase D)? | **Approved 2026-10-30** with conditions: the A065 rollback is a full `run-as` snapshot of the app data on the same install (Keystore key kept), proven on an emulator with the target builds before v34 reaches A065 (D0); `.bdbak` is an additional fallback with known limits; accepting data loss is not a precondition; if the rollback proof fails, D3 stays blocked. Complete `.bdbak` restore is its own release condition (phase BK), not part of phase D. C0.6 is done either way. | Keeping them means paying for legacy and registry and escrow in every data slice. After release, removing them costs two release cycles. |
| DQ2 | Keep restore support for existing `.bdbak` archives (format v1-v3)? | **Approved 2026-11-07:** reading v1-v3 stays supported. It costs nothing: restore mints fresh refs and has no legacy-locator branch. D4 pins it with preserved archives. | Raising the floor buys nothing and makes older archives on the backup folder unrestorable. |
| DQ3 | Approve the cancellation ratchet as a baseline that shrinks to 0, so slices C1a-C1c can land one module family at a time? | Yes, as an exact-match list of identifiable sites (file, declaration, kind, ordinal), not a count (changed 2026-10-28 after the C1 review: a count lets a fixed site hide a new one). Applied in C1.0: 84 sites. | A zero gate would force all 48 files into one large slice. |
| DQ4 | Expired pending drafts: delete them through `DeleteDocumentUseCase` as one batch transaction (all-or-nothing), or one draft per call? | One per call: the same order rule, and a failure leaves only that draft. | A batch rolls back every draft when one fails, so stale drafts stay longer. |
| DQ5 | Toolchain target: AGP 9.x and Kotlin 2.4.x now (phase T), or only what libraries force? | Full current stable before release. | Hilt 2.59+ already needs AGP 9, and every month on 8.x widens the jump. |
| DQ6 | Supersede the "split only at the ninth dependency" rule for `DocumentsViewModel`, so Home and Folders can move into their reserved modules (phase F)? | **Decided 2026-11-21: no (variant B).** One `DocumentsViewModel` stays; F2 is struck from this plan. At 351 lines and 8 dependencies the class is inside both limits, no planned slice needs a ninth dependency, and F1 pinned the list contract (tab switch resets, return from Detail keeps). Separate ViewModels could keep that contract too, but today the rebuild cost and regression risk outweigh the gain. Revisit when a concrete feature shows a responsibility boundary or needs a ninth dependency. F3 deletes `:feature:home` and `:feature:folders` instead. | Otherwise `:feature:home` and `:feature:folders` stay empty indefinitely. In that case F3 should delete them instead. |
| DQ7 | `:feature:backup`: activate it, or delete the reservation? | **Decided 2026-11-21: delete it**, in F3 together with `:feature:home` and `:feature:folders` (Rafael: "Tak, usuń wszystkie trzy"). Backup UI lives in Settings, and no split is planned. | An empty module costs a gate entry and confuses the module map. |
| DQ8 | New tooling: lint for every module with a baseline (Q1), Dependabot (T8), a screenshot-test plugin (Q4), coverage (Q5)? | Q1 and T8 yes. Q4 and Q5 as separate, later decisions. | Each adds a dependency or an external service, so each needs its own yes. |
| DQ9 | Dependency vulnerability scanning (SEC4): GitHub Dependabot security alerts, an OSV-Scanner job in CI, or neither? | **Decided 2026-11-25** (Rafael: "Po 1.12, z Actions"): Dependabot security alerts with GitHub's automatic dependency submission, enabled after 2026-12-01 when Actions minutes return (SEC4). | Without it a known CVE in a library is noticed only by chance. An extra scanner job adds CI minutes and a second report for the same data. |
| DQ10 | Which data must a new `.bdbak` keep (phase BK)? | **Approved 2026-11-07** (after an external review, checked on `main` `3999dcee`). Kept today: PDFs, titles, folders, favourites, reminders, editable revisions; the thumbnail is regenerated from the current PDF. Added: **A** `nameSource`, `requiresSignature`, the original `sourceType` (restore writes `restore` today, which loses the A4 copy and import naming rules) and a manual document type with a provenance marker (schema 35: today a manual choice and the analysis share `category`/`analysisType`, and the OCR result write overwrites both; existing rows count as unknown provenance and migration 34 -> 35 keeps their `analysisType` and `category` and marks them `AUTO`, decided 2026-11-07: a later OCR may therefore replace even a real manual correction made before the migration, because correction memory records a rule only under conditions (a signal fingerprint) and never restores the choice for one document); **B** correction-memory rules, correction preferences and folder preferences, only in the encrypted workspace entry, folder ids remapped also inside `targetKey`, a second import of the same archive does not raise learning counters again; **C** the saved signature only when the user opts in at export ("include saved signature", off by default, because the UI promises it stays on this device); a local signature wins, restore reports the skip, and a failed or interrupted restore keeps the existing one. Excluded: **D** OCR text and analysis (restore queues OCR after the commit, best effort, so the message promises an attempt to recognise the text again, not reprocessing or an identical result); **E** app preferences; **F** drafts and pending sessions; never permissions, device keys, biometrics, App Lock or purchase state. The export shows this scope before the archive is written. New archives are format v4; v1-v3 restore by their existing rules; an older app refuses v4 as unsupported before writing anything. | Without a fixed list the BK criteria cannot be tested, and every later field becomes an ad-hoc format change. |

## 6. Measured Baseline (2026-10-24, `origin/main` 3887d89e)

| Metric | Value | Target | Phase |
|---|---|---|---|
| Full-row read-modify-write of a document outside a transaction (`dao.getById` → `dao.update(entity.copy(...))`) | 4 in `DocumentsRepositoryImpl`: `updateOcrStatus`, `renameDocumentWithNameSource`, `repairMissingThumbnail`, `repairDuplicateThumbnails` | 0, gated | C0 |
| FINALIZED pending sessions whose document is gone, kept forever with their staged PDF | every abandoned scan older than 24 h (deterministic) | 0 | C0 |
| Cleanups whose eligibility check is separate from their deletion | 2: stale drafts (`cleanupPendingDocumentsOlderThan`), commit-journal recovery (`ArtifactCommitJournalRecovery.sweep`) | 0 | C0 |
| Committed restore entries that a follow-up failure turns into "0 restored" | `RunAutoRestoreUseCase` (folder move, OCR enqueue after commit) | 0 | C0 |
| Suspend functions with a catch-all and no `CancellationException` handling (heuristic, upper bound) | 48 in 28 files: `feature/document` 18, `data/documents` 7, `app` 6, `core/storage` 5, `data/backup` 4, `domain/folders` 3, `ui/document-contract` 3, `feature/settings` 2. Superseded by the PSI gate on `2ab512a5` (C1.0): 84 in 48 files | 0, gated | C |
| Deletion paths that bypass `DeleteDocumentUseCase` | 1: expired pending drafts, `DocumentsRepositoryImpl.cleanupPendingDocumentsOlderThan`, with OCR cancelled after deletion in `DocumentsStartupMaintenance` | 0 | C |
| Private copies of "enqueue OCR best effort" | 3 (`FinalizePendingScanSessionUseCase`, `CreateA4CopyUseCase`, `DocumentPostScanReviewCommands`). Two different policies: status write versus enqueue only. | 1 | C |
| Room version / migrations / exported schemas | v33 / 32 / 17 (17-33) | v34 / 1 (`33 → 34`, kept) / 2 (`33.json` for its test, `34.json`) | D |
| "legacy" occurrences in production Kotlin | ~386 | ~0 | D |
| Migration and bridge code including tests | ~6.8k lines | removed | D |
| Toolchain | AGP 8.13.2, Gradle 8.13, Kotlin 2.0.21, KSP 2.0.21-1.0.28 (KSP1), Hilt 2.52, Room 2.6.1, JVM target 11, compile/target SDK 35 | see T | T |
| `DocumentsRepository` methods / test fakes / `unsupported()` stubs | 34 / 23 / 113 | role contracts, < 20 stubs | B |
| Files with hard-coded `Dispatchers.IO` | 24 | composition root only | B |
| Files reading the wall clock directly | 37 (versus 33 using an injected `() -> Long` or `Clock`) | clock implementation only | B |
| `PackageConvention` exceptions / split packages / core→domain exceptions | 13 / 10 / 2 | 4 (3 workers kept by WorkManager, `DocumentAnalyzer`) / ≤ 4 / 0; B6 approved 1 source with 2 pinned pairs (`:core:platform`, see B6) | B |
| `:feature:document` size | 23.3k lines; `list/` 13.9k in 113 files | Home and Folders in their own modules | F |
| Reserved empty modules | 3 | 0 | F |
| Production non-UI files over 500 lines (no gate today) | 7 (`BeamUi` 899, `AppDatabase` 703, `PdfPageRepository` 685, `DocumentsRepositoryImpl` 674, `BdbakFormat` 652, `ShareManager` 571, `PdfFirstPagePreviewCache` 543) | gated | S |
| Composable files escaping the screen-file gate by name (`isComposeScreenFile` matches only `*Screen.kt` and `*Route.kt`) | e.g. `OcrTextViewer.kt` 532 | covered | S |
| Gated files at 360-400 of 400 lines | 16 | warned | S |
| CI coverage | every module's unit tests, unit-test and androidTest sources compiled, `:app` lint only; 113 androidTest files never *run* outside a manual device run; JDK 17 in CI, 21 locally | all-module lint, emulator smoke, one JDK | Q |
| Files with `@Preview` | 2 | shared components | Q |
| Tracked markdown | ~42k lines (84 files) plus 48 `security_scans/` files | read path ≤ owner docs | H |

## 7. Slices

Each slice compiles and passes `codex_check.ps1 -Mode kotlin` on its own, is
one commit or a short series on its own `codex/*` branch, and can be reverted
alone. "Protected" means the slice needs Rafael's scope approval first.

### Phase M: Measurement

**M1. Debt metrics report.** Add a non-failing JVM test,
`MaintainabilityMetricsReport`, in the `:app` architecture suite. It prints the
section 6 numbers from `ProductionSourceCorpus` and `KotlinSourceAnalyzer`
(PSI, not regex, per `AI_LESSONS.md`). Every later slice quotes its
before/after numbers from it.
*Verify:* the test prints the table and the values match section 6, give or
take what landed since. *Done:* numbers in section 9.

*Struck 2026-11-22* (Rafael: "ok m1 mozna skreslic"). M1 never landed, and
every slice since measured its own before/after numbers by a recorded command.
Most section 6 metrics are now held by failing gates, which is stronger than a
printed report: cancellation catch-alls (exact-match ratchet to 0), hard-coded
dispatchers (`DispatcherOwnershipTest`), wall-clock reads
(`WallClockOwnershipTest`), file sizes and near-limit warnings (S1-S3, S2
ceilings), deletion owners and the OCR enqueue site (C2, C3), lint (Q1),
protected owners (K1 registry). Migrations, "legacy", toolchain and empty
modules were closed by phases D, T and F. No code.

### Phase C0: Data-safety fixes (from the 2026-10-25 review)

Source: an external data-safety review of 3887d89e (2026-10-25, report and
probe tests kept outside the repository). Each finding below was checked
against the code on 2026-10-25. All seven were confirmed. Priorities are
re-rated here by consequence and by how likely the interleaving is on a real
device, and the review's finding numbers are kept in brackets. Phase C0 runs
before C1, D, T, B and F. Every slice is protected and needs Rafael's scope
approval first. Two review rounds on the plan itself (2026-10-25) added
C0.1a, made C0.4 independent of phase D, and kept C0.6 until D3 actually
lands.

| Slice | Finding | Priority | Why this priority |
|---|---|---|---|
| C0.1 | [1] OCR status write can undo a Save | P1 | The most likely of all: OCR is started on purpose while the document is still a PostScan draft. 3 more sites share the pattern. |
| C0.1a | Rename of a registry-owned document (found while verifying [1]) | P1 | Probably an existing defect: `renamePdf` moves the storage-key file and `fileUri` receives a raw path instead of the ref. Detail rename and PostScan save both go through it. Confirm with a test first. |
| C0.2 | [6] Abandoned FINALIZED sessions keep their staged PDF | P1 | Deterministic, not a race. An encrypted copy of a scan the user never saved stays on disk forever. Privacy is priority 1. The review rated it P2. |
| C0.3 (= C2) | [2] Stale-draft cleanup can delete a document saved meanwhile | P1 by consequence | Very rare (draft older than 24 h, Save in a millisecond window during startup maintenance), but the loss is a saved document. |
| C0.4 | [3] Recovery can delete a file whose commit just landed | P1 by consequence | Real check-then-delete race. It needs a commit longer than 5 minutes or a wall-clock jump, plus a concurrent materialization pass; how often that happens is not measured. This code is not legacy, so it survives phase D, and it is fixed on the current schema before D starts. |
| C0.5 | [7] Auto-restore reports "0 restored" after a follow-up failure | P2 | Committed documents stay. A retry duplicates them, because auto-restore has no dedupe. |
| C0.6 | [4] Cancellation after a committed deletion discards legacy recovery data; [5] a failed legacy-intent prepare does not stop the deletion | P2 | Both damage only legacy (pre-registry) artifacts: `discard` touches only legacy intents, and typed artifacts are swept later by journal recovery. Legacy data exists on A065 today, so C0.6 is done regardless of DQ1. It is retired only when D3 lands after the verified drain (D2 exit check). A decision alone does not retire it. |
| C0.7 | Cancellation after a new document's commit rolls back a written row (found while fixing [4]) | P2 | Same Room child-coroutine defect as C0.6, in `DocumentArtifactCommitter.commitSources`. The C0.4 owner check kept every file, but the plaintext sources of a committed document stayed on disk. Kept out of C0.6 on purpose. |
| C0.8 | Envelope storage migration rolls back a landed write (found while analysing C1) | P1 by consequence | Same Room child-coroutine defect, in `MigrateExistingDocumentStorageUseCase`: a cancellation reported after `updateDocumentStorage` committed deleted the secure copies the row already named. Resume had two more deletions of a file the row still names (thumbnail-only migration, v1 source). Done before C1.0 because data safety outranks maintainability. |
| C0.9 | OCR result write deletes files by exception, not by outcome (found while classifying C1a) | P1 by consequence | `DocumentsRepositoryImpl.updateOcrSuccessWithArtifact` deletes the new OCR text files on any failure of the `@Transaction` DAO write, so a cancellation Room reports after its commit would leave the row naming deleted files, and the old files are never removed. A second defect at the same write: a result with no derived cache keeps the old cache row while its files are deleted. Done before C1a because data safety outranks maintainability. |

**C0.1. Targeted document writes (protected: scan/save semantics, OCR
status).** Replace the 4 full-row read-modify-write sites in
`DocumentsRepositoryImpl` with `@Query UPDATE` statements that set only the
columns the operation owns:
- `updateOcrStatus` (:327): sets `extractedText`, `ocrStatus` and the analysis
  columns, using `CASE` on the status for the "clear analysis unless DONE"
  rule, `WHERE id = :id`. It never writes `isPending`, `fileName`, `folderId`
  or `fileUri`.
- `renameDocumentWithNameSource` (:269): its write becomes targeted in
  C0.1a, together with the identity fix, because the two cannot be separated.
- `repairMissingThumbnail` (:560) and `repairDuplicateThumbnails` (:578): set
  `thumbnailUri` as a compare-and-set
  (`WHERE id = :id AND thumbnailUri IS :old`), so a repair never overwrites a
  thumbnail that changed while it rendered. When the compare-and-set loses,
  the repair deletes the thumbnail file it just generated, so a lost race
  leaves no orphan.

Then remove the full-row `@Update` from `DocumentsDao` if no caller is left.
Otherwise, add a PSI gate that allows it only inside a `@Transaction` body. The
removal is the structural gate, and is preferred.
*Verify:* the review's probe (`ocrStatusMustNotUndoAConcurrentSave`) adopted
as a JVM regression test for each of the 4 sites (Save, rename, folder move
and revision change between the read and the write). A real-Room interleaving
test in `:data:documents:connectedDebugAndroidTest` (a library test APK, so it
never touches the app's database). Device QA: scan, wait for OCR in PostScan,
save, rename, and the document stays saved under its new name.
*Done:* 0 full-row read-modify-write sites.

**C0.1a. Rename keeps artifact identity (protected: scan/save semantics,
artifact lifecycle).** `renameDocumentWithNameSource` resolves `fileUri`
through `DocumentArtifactPaths.pdfPath`, and
`EncryptedSecureDocumentStore.renamePdf` (:304) moves the encrypted file to a
new file named after the title. The method then writes that raw path into
`fileUri`. For a registry-owned document, this means the storage-key file is
gone, the registry row points at nothing, and the document column holds a path
again. Existing tests (`DocumentsRepositoryImplTest` :889-963) cover only
legacy-path documents.
1. Write a failing test for a ref-owned document: after a rename, `fileUri`
   is the same ref, the storage-key file exists, and the registry row is
   unchanged.
2. Fix: renaming a ref-owned document changes only `fileName` and
   `nameSource`, with one targeted `UPDATE`. It never touches the file, the
   ref, the storage key or the revision columns (`currentPdfRef`,
   `editingPayloadRef`, `signatureSnapshotRef`, `sourceThumbnailRef`). The
   legacy-path branch keeps its current behaviour until D3 removes it.
3. Check whether a device already holds renamed ref documents (column holds a
   path, registry row without a file). If so, add a repair to the slice that
   re-adopts such a file under a fresh ref through the existing commit path.
*Verify:* the new tests, the PostScan save tests, `DocumentPdfSelectionBoundaryTest`,
and device QA (rename in Detail, rename at PostScan save, reopen, share).

**C0.2. Release abandoned FINALIZED sessions (protected: retention,
destructive flow).** `PendingScanSessionRepositoryImpl.cleanupExpiredSessions`
(:84-86) skips a FINALIZED session whose document is gone, so the session row
and its staged PDF are kept on every later pass too. The skip came in with the
baseline import `f1bc3bd5` without a recorded reason, and
`cleanup skips finalized session when document row is missing` pins it.
First establish what it protects: most likely `getDocument` returning `null`
for a reason other than an absent row. Then:
- check absence with a DAO existence query, never with `getDocument`, so a
  read failure is never read as "the document is gone";
- an absent document makes the session an orphan: release the staged PDF and
  the thumbnail (no owner is left; removal must be idempotent when deletion
  already took the thumbnail) and delete the row;
- keep the active-lease rule unchanged;
- coordinate the two maintenance steps in `DocumentsStartupMaintenance`, so
  deleting a stale draft with a session also releases that session. Reversing
  the two calls is not enough, because sessions already orphaned on a device
  must be released too.

Replace the pinning test with one that proves the release, and add a test for
the two-step maintenance sequence. Record the retention rule ("an abandoned
scan leaves nothing behind after its retention window") in
`BeamDocs_Security_Privacy_Architecture.md`.
*Verify:* the repository tests; a device check that a scan left in PostScan
leaves no staged file after the window. Use synthetic data, and check the
session table and the staging directory by count, never by content.

*Done 2026-10-26, differently from the text above:* `getDocument` returns
`null` only for an absent row, so the skip protected no read failure. It kept
a recovery that cannot succeed: `recoverForReviewEntry` turns the session into
FINALIZE_FAILED, but the retry returns `AlreadyFinalized` for the deleted id
and `finalizeIfUnclaimed` needs `documentId IS NULL`. The orphan rule
therefore covers FINALIZED, FINALIZING and FINALIZE_FAILED (approved as
extension B). The thumbnail is not released: the document owns it. The two
maintenance steps stay as they are, because drafts already run first.
Cleanup claims each session (conditional `UPDATE`) and drops the row only
after its files are confirmed gone.

**C0.2c. PostScan for a session whose document is gone (follow-up, needs a
product decision).** `recoverForReviewEntry` offers a retry that cannot
succeed, and the finalize worker reports `AlreadyFinalized` for a document id
that no longer exists. Decide what the user sees (e.g. "this scan was
deleted", close the review) and stop the worker from reporting success.
Cleanup releases these sessions after one day either way since C0.2.

*Done 2026-10-26 (PR #243, `3eaea7a9`), variant A:* the session reads as gone
(existing unavailable-file error, no retry, back without the discard dialog,
no status write, no enqueue); the use case returns the terminal `DocumentGone`.
The row check moved to `:domain:documents` and serves recovery and the worker.
Only a missing row counts; an unavailable PDF keeps the normal path. No
navigation path to this state was found (draft cleanup runs only from the
documents list), so the fix is defensive. Open aside: the error screen still
shows the disabled Save and the Discard button (pre-existing).

**C0.3 = C2** (finding [2]). C2 moves ahead of C1, and its slice text
(phase C) gains the atomic precondition.

**C0.4. Atomic recovery claim (protected: artifact lifecycle).**
`ArtifactCommitJournalRecovery.sweep` checks `isReferencedByOwner`, and
`retireReserved` then deletes the file, with no synchronisation against
`commitRow`. The 5-minute grace window and `ArtifactReaderGate` only narrow
the window. The encrypted restore path does not pass the reader gate, and the
worker's `WRITE_TAG` check covers backup jobs only. Raising the timeout is not
a fix.

The fix uses the current schema. `ArtifactState.DELETED` is terminal and a ref
is never reused, so no new column is needed and nothing waits for phase D.
- **Recovery claim:** in one Room transaction, recovery checks that no owner
  references the ref and moves the registry row `REGISTERED → DELETED` (the
  existing conditional `ArtifactRegistryDao.updateState`). Only a won claim
  continues. Then it deletes the file, and closes the journal last, so the
  durable signal survives a crash.
- **Commit side:** `RoomArtifactCommitStore.commitRow` checks, inside its own
  transaction, that every reserved ref is still `REGISTERED`, next to its
  existing journal check (:92). A commit whose ref was claimed fails and rolls
  back. It never publishes a row whose file is about to go.
- **Restart after the claim and before the file deletion:** the ref is
  `DELETED` and the journal is open. The next pass deletes the file, `retire`
  answers `ALREADY_RETIRED`, and the journal is closed.
- `retireReserved` currently deletes the file before it retires the ref. The
  in-process rollback in `DocumentArtifactCommitter` uses it too, and moves to
  the same claim-first order.

*Verify:* the review's probe
(`recoveryMustNotDeleteAnArtifactCommittedAfterTheOwnerCheck`) as a JVM
regression test, and real-Room tests in `:data:documents:connectedDebugAndroidTest`
for both race orders (commit wins, claim wins) and for a restart between the
claim and the file deletion. Run the existing journal-recovery suite.

**C0.5. Honest auto-restore result (protected: backup/restore).** In
`RunAutoRestoreUseCase` (:152), count an entry as restored right after its
commit. Run the folder move and OCR enqueue as follow-ups, in the
`RestoreFollowUpScheduler` pattern that encrypted restore already uses. A
follow-up failure is counted and reported separately, and the batch continues.
`AutoRestoreCoordinator.run` (`feature/settings`, :87) stops replacing every
exception with "0 restored", and rethrows cancellation (also a C1 site). If
the result needs a new user-facing message, that is a localization-key change
and goes into the approval message. Duplicate prevention on a retry
(auto-restore has no dedupe) is a separate product decision, not part of this
slice.
*Verify:* tests for a folder failure and an OCR-enqueue failure after commit:
the restored count is right, the batch completes, and cancellation still
propagates.

**C0.6. Legacy deletion safety (always; retired only by D3).**
- [4] `DocumentDeletionCoordinator.delete` (:107) runs `commitDeletion` under
  `NonCancellable`, the same fix R2d gave `DocumentArtifactCommitter`. A
  cancellation that arrives during the commit is rethrown after the tail, and
  `discard` runs only when the transaction did not run. The fake must model
  Room's behaviour (cancellation reported after commit), as
  `FakeArtifactCommitDatabase.commitRow` already does.
- [5] `ArtifactRetirement.plan` (:65): `LegacyDeletionIntentPrepareResult.Failed`
  aborts the deletion before the owner row goes, and discards the payloads
  already prepared. `Quarantined` keeps its separate policy. Add failure
  injection for IO and encryption errors, in a batch and in revision artifact
  retirement.

Legacy artifacts exist on A065 today, and the app stays in use until D3, so
the fix is needed whatever DQ1 decides. D3 deletes these lines only after the
D2 exit check has shown that no legacy data is left.

**C0.9. OCR result write decides cleanup by outcome (protected: OCR
background behaviour, artifact lifecycle).** Found while classifying the C1a
sites (2026-10-29), adjusted after a pasted review. Both defects are read
from the code and confirmed by a red test before any fix.
- The OCR text files of a result are written before the `@Transaction`
  `DocumentsDao.updateOcrSuccessWithArtifact`. The repository decides
  cleanup in `runCatching(...).onFailure`, so any exception deletes the new
  files, including a cancellation Room reports after it committed (the
  defect of C0.6-C0.8); the old files are then deleted by nobody, and
  `sweepOrphanTextArtifacts` never removes files of a living document.
- With no derived cache in the result (`OcrArtifactPersistence` builds one
  only with a layout hash and a text snapshot), the DAO keeps the old cache
  row, while the repository deletes that row's files after the write.

Acceptance:
- write fails before its commit: the old OCR data stays readable, the new
  files are removed, the failure reaches the caller;
- write commits, then the caller's cancellation arrives: the new data stays
  readable, the old files are removed under `NonCancellable`, then the
  cancellation reaches the caller;
- the outcome cannot be established: no file the row may name is deleted
  (a leaked file is the accepted cost);
- a result without a derived cache never deletes files a stored cache row
  still names;
- JVM tests red before the fix, and a real-Room probe in
  `:data:documents:connectedDebugAndroidTest` on A065 for the
  commit-then-cancel order.

The C1 baseline entry `DocumentsRepositoryImpl.updateOcrSuccessWithArtifact`
leaves the list in this slice.

### Phase C: Correctness

**C1. Cancellation-safe catching.** Contract revised after the C1 review
(2026-10-28); C1.0 lands it without fixing any site.
- **C1.0 (contract, no site fixes).** `:core:common` gains
  `suspendRunCatching` (catches `Throwable` like `runCatching`; after a failure
  `ensureActive()` rethrows only this coroutine's cancellation, so an inner
  `withTimeout` or a foreign cancelled job stays a failure and a
  `NonCancellable` tail keeps its failures) and `runCatchingNonSuspending`
  (non-inline, non-suspend lambda: a classification for blocks that cannot
  suspend, the tool for cleanup loops). The PSI gate
  `SuspendCatchAllCancellationTest` accepts only propagation shapes: a sibling
  `catch (CancellationException)` before the catch-all whose last statement is
  an unconditional `throw` of it, with no `return`/`break`/`continue`; a
  catch-all starting with `ensureActive()`; a catch-all starting with
  `if (e is CancellationException) throw e`; a catch-all ending in an
  unconditional `throw e`. Baseline: exact-match list (DQ3), measured on
  `2ab512a5`: **84 sites in 48 files** (54 `runCatching`, 27
  `catch Exception`, 3 `catch Throwable`); 64 more sites already propagate.
  Policy in Development Rules -> Error Handling -> Cancellation.
- No mechanical `catch (Exception)` -> helper: it widens the catch to
  `Throwable`. Keep the catch type and start it with
  `currentCoroutineContext().ensureActive()`.
- C1a `core/storage` (8), `data/documents` (12), `data/backup` (9),
  `data/ocr` (5), `data/signatures` (4), `domain/folders` (4),
  `domain/documents` (1): 43 sites, 42 once C0.9 has taken
  `updateOcrSuccessWithArtifact`. `data/backup`, `data/ocr` and
  `data/signatures` see `:core:common` only through the `api` of
  `:core:storage`; C1a declares it directly.
- C1b `feature/document` (25), `feature/settings` (6), `feature/postscan` (1),
  `ui/document-contract` (3): 35 sites.
- C1c `:app` (6 sites); the list reaches 0, the gate becomes a zero gate, and
  the cancellation lesson leaves `AI_LESSONS.md` because the gate now owns it.
- Gate limits (no type resolution): a Flow-operator block counts only inside a
  suspend function (0 sites missed on `2ab512a5`); `catch (RuntimeException)`
  and `catch (IllegalStateException)` also catch cancellation and are not
  gated. Classified 2026-10-29 on `2ab512a5`: all 5 production catches sit in
  non-suspend functions whose `try` body has no suspension point and nothing
  that throws a `CancellationException` (no `runBlocking`, `Future.get`,
  `await`), so none can receive cancellation and none is a C1 site:
  `BeamDocsFileProvider.displayNameFor` (`RuntimeException`, store read on a
  provider binder thread), `EncryptedLegacyDeletionIntentStore.read` and
  `EncryptedShareDisplayNameStore.read` (`IllegalStateException` from the cipher's
  `error("unsupported_document_envelope")` = corrupt envelope),
  `EncryptedShareDisplayNameStore.write` (`IllegalStateException`, encrypt + file I/O),
  `DocumentDueDateCandidateDetector.parseDate` (`RuntimeException` from
  `LocalDate.of`). The limit stays: a new such catch in suspend code is not
  caught by the gate.

For each site: rethrow cancellation, and move cleanup that must survive
cancellation into `withContext(NonCancellable)`. Send no UI event after
cancellation.

Transaction boundary rule (review findings [4] and [7], and the R2d memory
note on Room): Room's `withTransaction` can report a cancellation *after* it
committed. Around a commit, cleanup or rollback depends on whether the
transaction ran (a returned value or flag, or the commit step under
`NonCancellable`), never on whether an exception arrived. Sites:
- `DocumentDeletionCoordinator.delete`, through C0.6 or D3;
- `AutoRestoreCoordinator.run`, in C0.5;
- every new commit wrapper.

Test fakes for these sites report cancellation after commit, as
`FakeArtifactCommitDatabase.commitRow` does.
*Verify:* per family, a cancellation test that also checks cleanup (for
example, `DocumentDetailDocumentActions.delete` sends no `ShowError` when
cancelled, and `FolderCommands` never returns `Failed` for a cancellation).
Run the module unit tests and the kotlin gate.
*Done:* gate at 0.

**C2. One deletion path for expired drafts (= C0.3; protected: destructive
flow, OCR; runs in phase C0).** `DocumentsRepository` gains a query for
expired pending-draft ids. `DocumentsStartupMaintenance` deletes each one
through `DeleteDocumentUseCase` (per DQ4), and the repository method that
deletes inside the data layer goes away. `documentStore.cleanupExpiredCaches()`
stays a separate maintenance call. Extend `ModuleDependencyDirectionTest`
(`documentDeletionOwners`) so the repository implementation calls
`DocumentDeleter` only from `deleteDocument` and `deleteDocuments`.

Atomic precondition (finding [2]): today the candidate query and the deletion
are separate. `DocumentDeletionCoordinator` re-plans a row that changed, and
then still deletes it, so a Save that lands between the two is deleted. The
expired-draft deletion therefore carries its eligibility (`isPending = 1 AND
createdAt < cutoff`) into `commitDeletion`, which re-checks it inside the
deletion transaction. An ineligible row is skipped: it is not re-planned, and
it is not an error. The ordinary user delete keeps its unconditional
semantics. OCR cancel still comes first.

Contract for a concurrent Save (approved 2026-10-27 after a review round):
- **Skip keeps everything.** A skipped row writes nothing: its prepared
  payloads are discarded, and its row, files, registry states, journal and
  legacy intents stay as they were.
- **Skip restores OCR.** OCR cancel comes first, so the sequence Save →
  enqueue OCR → cleanup cancel → skipped delete stops the saved document's
  OCR. A cancelled worker writes no status (`OcrWorkProcessor` rethrows the
  cancellation), and `PostScanOcrEnqueuePolicy` will not enqueue again for
  `PENDING`/`PROCESSING`, so the document would stay without OCR for good.
  Therefore `DeleteDocumentUseCase` enqueues OCR again after a skip when the
  row still exists and its OCR is unfinished (`NONE`, `PENDING`,
  `PROCESSING`). A skipped row can only be saved or gone, because `createdAt`
  never changes. Cost: when the cancel hit no work, OCR runs twice; the result
  is the same.
- **Cancel is a request, not a guarantee.** `OcrScheduler.cancel` calls
  `cancelUniqueWork()` and does not wait. For a deleted row the safety comes
  from the row writes: a late worker finds `getDocument == null`, and the
  targeted `UPDATE` from C0.1 matches no row. An order test proves only the
  order of the calls. Open hypothesis, not part of C0.3: a worker already past
  extraction may still write OCR artifacts through `persistSuccess` after any
  deletion, user delete included (to check under SEC2).
- **One draft per call, cancellation propagates.** An ordinary failure of one
  draft does not stop the others; a `CancellationException` always stops the
  loop.
- **No defaults for fakes.** The new `DocumentsRepository` members are
  abstract; the seven fakes implement them explicitly (`unsupported()` where a
  test does not use them). A shared fake adapter stays with K3.

*Verify:* the review's probe (`staleDraftSelectionMustNotDeleteAConcurrentSave`)
as a regression test, plus a real-Room test where the Save commits between
selection and transaction and the skipped row keeps its files, registry
states, and has no journal row or legacy intent; an order test (OCR cancel
before delete on the expired path); use-case tests for the OCR restore (skip
with unfinished OCR enqueues, skip with finished OCR and a real deletion do
not); a maintenance test that cancellation stops the loop and an ordinary
failure does not; a device test with real WorkManager that enqueue → cancel →
enqueue leaves non-cancelled work; a test that a saved document is never
touched; the gate; device QA smoke (start, list, pending-draft count by
count). A draft cannot be aged on A065 without editing the database, so the
24-hour rule is proven by the JVM and Room tests only.
*Done:* 0 bypasses.

*Implemented 2026-10-27 (PR #244), with one widening after a review round:*
the OCR repair runs for every outcome but a deletion (skip, failure, and a
cancellation inside or right after the deletion), in `NonCancellable`, and the
failure or cancellation reaches the caller afterwards. The no-import
accounting check now covers every deleting member, not only `deleteDocument`
(the gap was older for `deleteDocuments`).

**C3. One OCR enqueue policy (protected: OCR background behaviour).** First
diff the three copies and write down which behaviour is intended for each
caller:
- the status write `PENDING` then `FAILED` on failure, used by A4 copy and
  PostScan;
- enqueue only, used by finalize;
- the snapshot check, used by PostScan only.

Then add one use case in `:domain:documents` with explicit parameters for the
real differences, and repoint all three callers. It cannot live in
`:domain:ocr`: `:domain:documents` depends on `:domain:ocr`, and the use case
needs `DocumentsRepository`. `DeleteDocumentUseCase` already sits in
`:domain:documents` with `OcrScheduler` for the same reason. If a difference turns out to be
accidental, report it to Rafael. Do not unify it silently.
*Verify:* each caller's existing tests, plus a policy table test.
*Done:* 1 implementation site.

### Phase D: Data transition (protected; DQ1 and DQ2)

**Target state.** The schema ends at **version 34**. An existing database
migrates 33 → 34 in place. A new install creates version 34 directly. The
migrations 1 → 33 and every upgrade-only bridge are gone. The single
`MIGRATION_33_34` is **kept**, with its exported `33.json` and its test,
because any surviving v33 database (a second device, an emulator image, an old
backup of the app's files) cannot open without it. "Zero migrations" is not a
goal. Older migrations are only removed once the oldest supported version is
known (Room migration rules, developer.android.com, "Migrate your Room
database").

**Constraint: never uninstall a device whose data must survive.** The
document key is generated in Android Keystore
(`AndroidKeystoreDocumentEncryptionKeyProvider`, StrongBox when available),
and the system deletes app keys on uninstall. A file copy of the app's data
(`run-as tar`) is therefore *not* a backup of encrypted documents across an
uninstall, and reinstalling an old APK over such a copy does not make them
readable again. Keys are not exportable, so the copy never contains the key.
On the *same* install, with the key kept, such a copy is the planned A065
rollback (D0); that it restores the full state is a hypothesis until D0 proves
it. The only backup independent of that key is `.bdbak`: its key comes from the
user's password through PBKDF2. `.bdbak` restore always mints fresh refs, so
it does not depend on legacy locators either.

What `.bdbak` keeps: documents (PDF), editable revisions, folders (name,
pinned), reminders, favourites, titles, page count, size and creation time.

What it does **not** keep: OCR text and OCR artifacts, all analysis columns
(`category`, `suggestedName`, `analysis*`, `naming*`, `suggestedNameBasis`),
`nameSource`, `requiresSignature`, `sourceType`, folder preferences, correction
preferences and correction-memory rules, pending drafts and sessions, and
DataStore settings. OCR is re-run after a restore. The rest is lost if
`.bdbak` ever has to be used. That is why `.bdbak` is only the second fallback
in phase D, and why accepting that loss is **not** a precondition for D3
(DQ1, 2026-10-30). Closing the gap itself is phase BK.

**D0. Preconditions** (DQ1 conditions, 2026-10-30).
1. Rafael confirms again that no build with data to keep has reached another
   device (first confirmed 2026-09-02). That fact alone does not prove every
   kept database is at 33: D0 records the schema version of every device and
   emulator image that must still be supported. Confirmed again 2026-10-30:
   A065 is the only device with data to keep, at schema 33. The old install
   on emulator `Pixel_9` is not supported.
2. On A065, inventory with counts only: files under the external app
   directory (`getExternalFilesDir()/Documents` is an allowed document root in
   `ShareManager`, outside `/data/data/<package>`); that the installed build
   is debuggable and `run-as` works (it requires a debuggable package); the
   signing key and `versionCode` of both APKs, the current and the v34 one.
   Measured 2026-10-30: API 36, 4 KB pages, debuggable, `run-as` works,
   `scanner_db` at 33, external app directory empty, no `sqlite3` on the
   phone (`tar`, `sha256sum`, `find`, `od` exist). Repeat right before v34.
3. On A065, export a `.bdbak` with the current build and keep the password:
   once before D2, again right before v34. This is the second fallback, with
   the limits listed above.
4. **Snapshot procedure.** Defined once and used unchanged on the emulator
   and on A065, through `scripts/app_data_snapshot.sh`:
   - *take:* `force-stop`, then copy through `run-as`: `databases/` with its
     `-wal` and `-shm` files, `files/` (DataStore lives in `files/datastore/`),
     `no_backup/` (the WorkManager database lives here) and `shared_prefs/`.
     `cache/` and `code_cache/` are not copied: readable temporary copies do
     not belong in a snapshot. Any other directory with files stops the take;
     so would files in the external app directory, which step 2 checks;
   - *restore:* with the app stopped, delete the current data first, `cache/`
     included, then extract the snapshot exactly. Never unpack it over files
     that v34 left. A damaged or undecryptable snapshot is refused before the
     first delete;
   - *keep:* outside every git work tree, encrypted (AES-256 with PBKDF2,
     password typed by Rafael), deleted after the acceptance window (step 6).
     Output is limited to directory names, file counts and aggregate digests;
     no file names or per-value hashes leave the device.
5. **Emulator proof** with synthetic data, using the step 4 procedure through
   `run-as`. Restoring an emulator snapshot proves nothing, because it also
   rolls back system state. Version 34 does not exist before D3, so D0 runs
   with a throwaway probe build (version bump and an empty migration, never
   merged, never on A065). That proves the procedure, not the real migration:
   D3 repeats all three paths with the final build.
   - *in place:* old build → v34 build (33 → 34), then open, render and share
     every document;
   - *rollback:* snapshot → install v34, migrate, use it → stop → restore the
     snapshot → compare → `adb install -r` of the old build → compare again.
     Both comparisons run **with the app stopped**, before it starts: the
     aggregate digest and file count per directory, and on the emulator also
     row count and content hash per table (fixed row order, one canonical
     encoding per value), computed on the host because the images have no
     `sqlite3`. Only then start the app, because WorkManager, OCR and
     maintenance may legitimately change data on start, and check behaviour:
     documents open and render, edits stay editable, drafts, OCR text,
     corrections, preferences, the saved signature, and a reminder that is
     actually delivered (not only a JobScheduler entry; `force-stop` cancels
     the jobs and WorkManager reschedules them on the next start);
   - *fallback:* `.bdbak` export, real uninstall, install of the v34 build,
     restore, then open every restored document. This proves the restore is
     independent of the deleted Keystore key.

   v34 is installed on A065 only after all three passed. If the rollback
   proof fails, D3 stays blocked; the plan does not fall back to "accept the
   loss".

   **Result 2026-10-30** (emulator `BeamDocs_D0`, API 37, 16 KB pages; probe
   build; synthetic data: 3 saved documents with OCR, a draft, a folder, a
   favourite, 2 reminders, a type correction, an embedded signature and a
   saved signature). All three paths passed.
   - *in place:* 33 → 34, every document opened and shared.
   - *rollback:* a title changed on v34 was gone; 45 files and 26 tables
     identical to the pre-migration state, both after the restore and after
     `adb install -r`; schema back at 33. Signature still editable, OCR text,
     favourite and saved signature present. The reminder set before the
     snapshot was delivered as a real notification after the rollback. The
     draft and the type correction are proven by the table comparison only
     (no resume path in the UI; the info sheet value was not read).
   - *fallback:* after a real uninstall, v34 restored 3 documents, the folder,
     the title and 2 reminders from `.bdbak`; every document opened and
     shared, the signature stayed editable and OCR ran again. As listed
     above, correction rules and preferences, folder preferences and the
     draft were not restored.
   - The old build crashes on a v34 database ("migration from 34 to 33 was
     required"), which confirms why a restore precedes `adb install -r`.
   - Refusals proven: output inside a work tree, missing wipe confirmation,
     wrong password, damaged file, unknown data directory; the device stayed
     unchanged. A mismatch after restore is reported, and an extra file is
     removed by the wipe.
   Not proven: StrongBox behaviour (the emulator has none, and a restore does
   not touch the key), the real migration, and the procedure on A065 itself.
   The first `.bdbak` of step 3 was exported by Rafael on A065 on 2026-10-30;
   the second one is due right before v34.

   Steps 6 and 7 run at the end of D3, with the final build, not in D0.
6. **Acceptance window on A065.** Take the snapshot right before installing
   v34; between the snapshot and Rafael's "odbiór ok" there is no normal use,
   so the window stays short. The comparison uses the aggregate digests from
   step 4 on the phone, because A065 has no `sqlite3` for table hashes; equal
   digests prove the files byte-identical, which covers every table. The
   report keeps only mismatch counts and the verdict. "Odbiór ok" ends the
   controlled test; it does not prove that no defect shows up later.
7. Recovery on A065 depends on what happened:
   - **The migration refused** (throws, rolls back): the database is still at
     33. The same signing key and `versionCode` allow `adb install -r` of the
     previous build *without* uninstalling, and the Keystore keys stay.
   - **The migration succeeded and a defect shows up inside the window:**
     restore the step 4 snapshot and `adb install -r` the old build. Anything
     done after the snapshot is lost, which is why the window has no normal
     use.
   - **A defect shows up after the window:** the snapshot is gone or too old,
     and the old build cannot open v34. The plan writes no 34 → 33 downgrade
     migration (code that would never be exercised for real). The way out is
     a fix-forward build that runs on 34. If documents are damaged, the
     `.bdbak` from step 3 is restored *into* that fixed v34 build: restore
     runs inside the installed app, so nothing is uninstalled, and what
     `.bdbak` does not keep (listed above) is lost. Restore adds documents
     as new (merge-as-new, unchanged), so restoring into a damaged library
     leaves the damaged entries next to the restored ones.

**D1. Inventory.** Classify every bridge class, table, column, worker, file
store and test as one of:
- (a) upgrade-only, removed in D3: escrow and `pending_artifact_locators`,
  `pending_smart_summary_cleanup`, `LegacyArtifactDeletionRecovery`,
  `LegacyDeletionIntentStore` with its payloads in
  `filesDir/LegacyDeletionIntents/`, `LegacyDeletionTargetPolicy`,
  `LegacyArtifactLocatorResolver`, `legacy_artifact_delete_intents`,
  `LegacySecureDocumentStore`, `MigrateExistingDocumentStorageUseCase` with its
  worker, scheduler and `PreparedMigrationJournal`, `ArtifactRegistryMigration`,
  and the legacy-path branches of `DocumentArtifactPaths`;
- (b) runtime crash safety, kept: `ArtifactCommitJournalRecovery`, the
  deletion journal, `ArtifactMaterializer`'s staging drain. Verify each "kept"
  verdict in the code; `ArtifactMaterializer` also drains `PENDING_SCAN_*`
  staging.

Record the table in this plan before D2. It also decides
`document_ocr_derived_caches` (follow-up item 1) and fixes the **final entity
set** that version 34 is generated from.

**Result 2026-10-30** (read only, against `main` `67ca4112`; no device, no app
code). The classification below holds, but the code contradicts the plan in
seven places. Findings F1-F3 make the D2 exit conditions and the
`MIGRATION_33_34` refusal unreachable as written. How many rows are affected on
A065 is unknown until the D2 report. **The corrections below were approved by
Rafael on 2026-10-30; D2 starts after D1a and D1b.**

- **F1. The OCR columns are not legacy, they are the live format.** Every
  successful OCR writes `SecureTextArtifactFiles.save`'s absolute path into
  `document_ocr_artifacts` (3 columns) and `document_ocr_derived_caches` (2),
  through `DocumentsRepositoryImpl.updateOcrSuccessWithArtifact`. Nothing writes
  a ref there except the 26 -> 27 upgrade. "No OCR column holds a path" can
  therefore never be true, and the refusal would stop every database that has
  one OCR result.
- **F2. Thumbnail repair still writes paths.** `DocumentThumbnailRepair.adopt`
  stores the `generateThumbnail` path in `documents.thumbnailUri`. Scan, A4 copy,
  auto-restore and revisions all commit refs; this is the only other runtime
  path writer.
- **F3. A path in `thumbnailUri` never drains.** Lazy minting covers only
  `DOCUMENT_PDF` and `PENDING_SCAN_PDF` (`DocumentArtifactRefs`), and
  `RoomArtifactMaterializationStore.ownerColumnLocatorOf` reads only
  `DOCUMENT_PDF`. Such a row has no registry entry, so the existing drain never
  sees it.
- **F4. `LegacyArtifactDeletionRecovery` holds one runtime job.**
  `sweepOrphanTextArtifacts` removes OCR files of deleted documents; those files
  are journalled nowhere (F1). Deleting the class as listed in (a) would lose
  that sweep. It moves out before group 2, and the worker keeps calling it.
- **F5. `ArtifactMaterializer` is (a), not (b).** The plan's reason for keeping
  it was the `PENDING_SCAN_*` staging drain, but new sessions are born
  `REGISTERED` (`RegistryPendingScanArtifactAccess.register`). Only the migration
  and a legacy column mint `MIGRATION_PENDING`, so with F2 fixed and D2 at zero
  nothing feeds it. `ArtifactMaterializationWorker` stays for commit recovery and
  the F4 sweep (name unchanged).
- **F6. `LegacySecureDocumentStore` is already dead.** No production reference
  outside its own file, so no drain condition applies.
- **F7. `fileUri` paths drain only after a read.** A legacy row gets its pending
  ref from `DocumentPdfSelector.select`, not from the worker. The list does not
  select; a detail read or `BackupSnapshotRepositoryImpl` does. The D2 report
  has to count such rows separately, and one full backup mints them.

| Item | Verdict | Removal condition, D3 group | Evidence |
|---|---|---|---|
| `pending_artifact_locators`, `ArtifactEscrowDao`, `PendingArtifactLocatorResolver` | (a) | rows 0, group 1 | one writer, `MIGRATION_26_27` |
| `ArtifactMaterializer`, `RoomArtifactMaterializationStore`, `ArtifactMaterializationStore` | (a), changed (F5) | `MIGRATION_PENDING` 0, group 1 | no runtime mint after F2 |
| `LegacyArtifactLocatorResolver`, `ArtifactReadPathResolver` legacy branch, `DocumentArtifactRefs` mint | (a) | paths in `fileUri`, `thumbnailUri`, session columns 0, group 1 | dual-read only |
| `DocumentArtifactPaths.pdfPath`, `stagedPdfPath`, `thumbnailPath` legacy branches | (a) | same, group 1 | a ref path stays |
| `DocumentArtifactPaths.ocrTextValue` | **(b), changed (F1)** | stays, path, inline text and ref all remain valid | live OCR read and delete |
| `legacy_artifact_delete_intents`, its DAO and entity, `RoomLegacyDeletionRecords` | (a) | rows 0, group 2 | intents only for path columns |
| `LegacyDeletionIntentStore`, `filesDir/LegacyDeletionIntents/`, `LegacyDeletionTargetPolicy` | (a) | payloads 0, group 2 | also a dependency of the materializer store |
| `LegacyArtifactDeletionRecovery` intent sweep and payload sweep | (a) | group 2 | |
| `LegacyArtifactDeletionRecovery.sweepOrphanTextArtifacts`, `OrphanTextArtifactStore` | **(b), changed (F4)** | moves to its own class first | OCR files have no journal |
| `ArtifactRetirement` legacy half, `DocumentDeletionCoordinator` legacy tail | (a) | group 2 | typed half and `deleteTextArtifact` stay |
| `MigrateExistingDocumentStorageUseCase`, `DocumentStorageMigrationWorker`, its scheduler and `MainActivity` enqueue, `SecureDocumentMigrationStore`, `updateDocumentStorage`, `DocumentStorageLocation` | (a) | journal empty, plaintext 0, group 3 | one-time unique work |
| `PreparedMigrationJournal`, `filesDir/StorageMigrationJournal/prepared.tsv` | (a) | no open line, group 3 | |
| `updateLegacyRename` and the path branch of the document rename in `DocumentsRepositoryImpl` | (a) | group 1 | legacy rows only |
| `LegacySecureDocumentStore` | (a), dead (F6) | none, group 3 | no reference |
| `PendingSmartSummaryCleanup*`, `SmartSummaryCleanup`, `pending_smart_summary_cleanup` | (a) | rows 0, group 4 | one writer, `MIGRATION_26_27` |
| `MIGRATION_1_2` ... `MIGRATION_32_33`, `ArtifactRegistryMigration`, `EditableRevisionMigration`, older exports | (a) | none beyond v34, group 5 | migrations only |
| `ArtifactCommitJournalRecovery`, `artifact_commit_journal`, `ArtifactReaderGate`, typed deletion journal | (b) | stays | ref-first commits and backups use them |
| `DocumentEnvelopeCipher` v1 read | (b) | stays | the storage migration skips registered artifacts, so a v1 file can stay |
| `ArtifactMaterializationWorker` | (b), narrowed | keeps commit recovery and the F4 sweep | name stays |
| `DocumentThumbnailRepair`, `DocumentThumbnailRepairWorker` | (b) | writes refs after D1a | F2 |

**Final entity set for version 34: 10 of 14 tables.** Kept: `documents`,
`document_ocr_artifacts`, `document_reminders`, `folders`, `folder_preferences`,
`document_correction_preferences`, `document_correction_memory_rules`,
`pending_scan_sessions`, `artifact_registry`, `artifact_commit_journal`. Dropped:
`pending_artifact_locators`, `pending_smart_summary_cleanup`,
`legacy_artifact_delete_intents`, and through D1b `document_ocr_derived_caches`,
as approved.

`MIGRATION_33_34` only drops tables and changes no kept column. These columns
stay, because removing them means rebuilding the table on minSdk 29 for no
behaviour: `documents.signatureSourceDocumentId` (retired, so
`SignedCopyColumnRetiredTest` stays useful and only loses its migration owners),
`documents.sourceThumbnailRef` (reserved, never written),
`artifact_registry.ownerType` and `ownerId` (empty after the drain).

**`document_ocr_derived_caches`: removed (D1b).** No code reads the stored
values: the only reads of the row are the deletion snapshot and the previous-row
cleanup, while Smart analysis, the due-date detector and the OCR viewer compute
entities and segments again in memory. The content is typed metadata without raw
values, so this is a cost argument, not a privacy one: one table and two files
per OCR result that nothing uses. Dropping the table alone would orphan the
`document_<id>_ocr_derived_*.bdtxt` files, because `sweepOrphanTextArtifacts`
spares living documents; the follow-up asks to preserve that cleanup.

**Corrections:**
- **D1a (protected, before D2).** The repair commits through `commitThumbnail`
  and treats a path-shaped column as due for replacement: render, commit the ref,
  delete the old file. That fixes F2 and F3 without new materializer branches,
  because a thumbnail can be rendered again. A row whose PDF is missing keeps its
  path and shows up in the D2 count.
- **D1b (protected, before D2).** Stop writing the derived cache, and delete its
  files and rows on v33 with a bounded pass in the worker. D2 gains two counters:
  rows and files of the derived kinds.
- **OCR exception (F1).** The OCR text columns stay "path, inline text or ref" in
  version 34. The D2 counter for them becomes "no `MIGRATION_PENDING` row of an
  `OCR` owner type", and `MIGRATION_33_34` no longer checks them. Moving OCR to
  ref-first writes was rejected as the recommendation: it would replace the
  file-name orphan sweep with a journal and reopen the C0.9 write path, for a
  column that is only ever read through one function.
- **D3.** Group 2 starts by moving the F4 sweep; F5 moves the materializer into
  group 1; the "(a)/(b)" list above replaces the one at the top of D1.

Tests follow their group: group 1 retires or rewrites `ArtifactMaterializerTest`,
`ArtifactMaterializerUpgradeAndroidTest`, `LazyPendingRefMaterializationAndroidTest`,
`LegacyArtifactLocatorResolverTest`, `RoomDocumentArtifactStoreDualReadTest`,
`ArtifactReadPathResolverTest` and `EscrowLocatorWriteSiteTest`; group 2
`LegacyArtifactDeletionRecoveryTest` (the sweep's cases move),
`EncryptedLegacyDeletionIntentStoreTest`, `LegacyDeletionTargetPolicyTest`, and
trims `DocumentDeletionCoordinatorTest`, `DocumentRevisionCommitterTest`,
`DocumentDeletionCancellationAndroidTest`; group 3
`MigrateExistingDocumentStorageUseCaseTest`,
`DocumentStorageMigrationWorkerResultPolicyTest`,
`WorkManagerDocumentStorageMigrationSchedulerTest`,
`DocumentStorageUpdateCancellationAndroidTest`, `PreparedMigrationJournalTest`,
`LegacySecureDocumentStoreTest`; group 4 `SmartSummaryCleanupTest`; group 5
`MigrationLadderTest`, `ArtifactRegistryMigrationTest`,
`EditableRevisionMigrationTest`, with `AppDatabaseMigrationTest` and
`DatabaseMigrationCoverageTest` rewritten as listed in D3.
`RegistryPendingScanArtifactAccessTest`, `DocumentRowWritesTest`,
`ModuleDependencyDirectionTest`, `SecureDocumentStoreBoundaryTest` and
`PrivacyLoggingStaticTest` are edited, not removed.

**D1a. Thumbnail repair writes refs** (protected; scope approved by Rafael
2026-10-30 after a scope review; base `67ca4112`, branch
`codex/d1a-thumbnail-refs`, merged 2026-11-04 as #257, `389a875c`). `DocumentThumbnailRepair` leaves
`DocumentsRepositoryImpl` for its own injected class behind a domain interface,
so the repository keeps 8 dependencies and loses `repairThumbnails`; the class
owns `dispatchers.io`. Conditions, each pinned by a test:
1. The write goes through `commitThumbnail`, with the compare-and-set inside the
   callback; `replaceThumbnail == 0` returns `null`, because any non-null value
   means commit.
2. The old file goes through `ArtifactRetirement`: payload before the
   transaction, intent inside it, `discard` only when the write did not land. An
   old path may be a readable image in `Thumbnails/`, so a best-effort delete is
   not enough. As in `DocumentRevisionCommitter`, the injected constructor of
   `DocumentThumbnailReplacer` builds it, with 8 dependencies.
3. The rendered file stays the repair's on a lost compare-and-set, a failed copy
   and a cancellation before the commit: column, registry and file are checked in
   each case. `storedThumbnailLocator` goes; that ownership does not.
4. The commit's own `NonCancellable` runs the write, with its outcome captured inside the block.
   `commitSources` calls `ensureActive()` after the commit, and treating that as
   a failure would discard the payload of a published intent (the C0.6 trap).
5. `updateDocumentStorage` checks and writes atomically, so a committed ref
   survives a storage migration that read the row earlier. Forced-order Room test.
6. A row whose `fileUri` is still a path is not converted: `isRegistryOwned` is
   "either column", so a thumbnail ref would take that row out of the storage
   migration. The repair mints the PDF ref through `select` instead, and the
   thumbnail follows on a later run. A forced-order Room test proves that recovery
   deletes a readable thumbnail after its last owner and keeps a file another
   document names through a `file://` alias.

F2 closes only when the D2 count of `thumbnailUri` paths reaches zero, because
the rows of condition 6 keep their path until then. A row without a thumbnail and
with a path in `fileUri` gets its thumbnail later than today, on a later run.

**D1b. Retire the derived OCR cache** (protected; scope approved by Rafael
2026-11-04 after a scope review; base `389a875c`, branch
`codex/d1b-derived-cache`, merged 2026-11-04 as #258, `41449bef`). The OCR write stops building and storing the cache:
`OcrDerivedEntityCacheBuilder`, `OcrDerivedCacheWrite`, `upsertOcrDerivedCache`
and the `derivedCache` parameter of the OCR success write go. What that saves is
the one extra entity-reader and segmenter call per OCR write that only fed the
cache; Smart analysis, the due-date detector and the OCR viewer keep their own
calls. A new `OcrDerivedCacheCleanup` pass in `ArtifactMaterializationWorker`
deletes what is left. Conditions, each pinned by a test:
1. Deletion rule: only regular files directly in `SecureTextArtifacts` whose name
   passes `SecureTextArtifactNaming.documentIdOf` and whose kind is
   `ocr_derived_*`, uniqueness suffixes and old smart summaries included. A
   living document, or a row that still names the file, does not protect it. No
   grace window, because after D1b no code writes these kinds.
   `OCR_LAYOUT`, `OCR_TEXT_SNAPSHOT` and `OCR_QUALITY_SUMMARY` are never touched.
2. Listing is shared with the orphan sweep, qualification is not: the derived
   filter runs before the batch limit, so canonical OCR files cannot fill a
   batch, and the orphan sweep keeps its own rules.
3. Cache rows are deleted on their own, in bounded batches, independent of the
   files: an interruption between the two leaves work the next pass finishes.
4. Retry needs progress. Files: the pass asks for another run only when it
   removed at least one file and there were more candidates than it tried.
   Rows: only after a full batch was deleted. A full batch whose deletions all
   fail asks for no retry. Candidates are tried in random order (injected), so
   a file that cannot be deleted does not hide the others for good.
5. Cancellation propagates; a document deleted in parallel stays consistent
   (its tail may delete a file the pass already removed).
6. Reports are counts only. The table, its entity, `MIGRATION_33_34`, the
   deletion snapshot's read of the row and the `OCR_DERIVED_*` enum entries stay
   until D3. `LegacyArtifactDeletionRecovery` is not touched (F4 stays in D3).

The security architecture gains a narrow rule for this retirement next to the
orphan sweep, whose own limits do not change.

**D2. Drain and prove.** After D1a and D1b, still on version 33, run the existing drain
(`ArtifactMaterializationWorker`: commit recovery, legacy deletion recovery,
materialization, smart-summary cleanup) until a debug-only report, counts
only, shows every exit condition at zero on A065 and on the emulator:
- `artifact_registry` rows in `MIGRATION_PENDING` (owner types `DOCUMENT_*`
  and `PENDING_SCAN_*`);
- document columns holding a path instead of a ref: `fileUri`,
  `thumbnailUri`, the revision columns. A `fileUri` path with no pending row
  is counted on its own, because only a read mints it (D1, F7);
- pending-session columns holding a path: `stagedPdfRef`, `thumbnailRef`;
- rows in `document_ocr_derived_caches` and `document_<id>_ocr_derived_*.bdtxt`
  files (D1b). The `document_ocr_artifacts` text columns are not counted: they
  stay path, inline text or ref in version 34 (D1, F1);
- rows in `pending_artifact_locators`, `pending_smart_summary_cleanup` and
  `legacy_artifact_delete_intents`;
- payload files in `filesDir/LegacyDeletionIntents/`;
- an unfinished `PreparedMigrationJournal`, and leftover plaintext files from
  the storage migration;
- open `artifact_commit_journal` rows older than the grace window.

The report never prints a path, title or ref. If a counter does not reach
zero, its mechanism stays, and D3 is blocked for that group.

**D2 scope** (protected; approved by Rafael 2026-11-04; base `41449bef`, branch
`codex/d2-drain-report`, merged 2026-11-04 as #259, `e8ab83de`; closed
2026-11-04, see the result below item 6). The drain itself needs no new code: `MainActivity`
enqueues `ArtifactMaterializationWorker` (`KEEP`) on every start. The slice only
adds the report, and the report only reads.
1. **Database census.** `TransitionalStateCensus` in `:data:documents` (main),
   read-only on `SupportSQLiteDatabase`, so D3's `MIGRATION_33_34` refusal calls
   the same rule instead of copying it. Counters: `MIGRATION_PENDING` rows per
   `ownerType` (enum names); path values in `fileUri` (split into with and
   without a pending `DOCUMENT_PDF` row, F7), `thumbnailUri` and the four
   revision columns; in `stagedPdfRef` and `thumbnailRef`; rows in
   `document_ocr_derived_caches`, `pending_artifact_locators`,
   `pending_smart_summary_cleanup` and `legacy_artifact_delete_intents`;
   `artifact_commit_journal` rows older than the recovery grace window. A path
   is `ArtifactRefCodec.isLegacyLocator`: a non-blank value not shaped like a
   ref. The dual-read `classify` uses the same function, so the census and the
   readers cannot disagree; a value shaped like a ref that does not decode is
   unreadable before and after D3, so it is not a path. The OCR text columns
   are not counted (F1).
2. **Trigger.** A receiver in `app/src/debug` only, guarded by
   `android:permission="android.permission.DUMP"` so only `adb shell` can call
   it. It returns `key=count` lines and a verdict through `setResultData`;
   nothing goes to logcat, and the release build has no receiver.
3. **File counts.** The host script `scripts/drain_report.sh` calls the receiver
   and counts files on the device through `run-as ... | wc -l`: `document_*_ocr_derived_*` files (a
   superset of the D1b rule, so zero is conclusive), payloads in
   `LegacyDeletionIntents/`, lines in `StorageMigrationJournal/prepared.tsv`.
   No file name leaves the device. A065 has no `sqlite3`, which is why the
   database part runs in the app. The report fails closed (review finding on
   #259): a directory or file that exists but cannot be read counts as
   `error`, never zero, and a missing or cut-off answer is `incomplete`. Exit
   code 0 drained, 1 not drained, 2 incomplete; only 0 proves the drain.
4. **Not instrumentation on A065.** `connectedDebugAndroidTest` uninstalls the
   app and with it the Keystore key; the census is tested on the emulator only.
5. **Tests.** Room androidTest on seeded v33 rows, each counter 0 → 1; mutations;
   `PrivacyLoggingStaticTest` gains the new paths.
6. **Procedure.** Emulator `BeamDocs_D0` first, then A065 with `adb install -r`
   of the merged debug build (never an uninstall), several app starts, the
   report. If the F7 counter is not zero, Rafael exports one full `.bdbak`,
   which mints those rows, and the report runs again. Rafael chose on
   2026-11-04 to keep the 2026-10-30 `.bdbak` as the backup for the A065 run,
   with no fresh export first.

**D2 result** (2026-11-04, merged debug build `e8ab83de`, `adb install -r`,
`firstInstallTime` unchanged, three app starts, then `scripts/drain_report.sh`):

| Device | `schema` | Counters | Verdict |
|---|---|---|---|
| A065 (`7280e13d`, Rafael's data) | 33 | all 25 at 0 (22 database, 3 file) | `drained`, exit 0 |
| `BeamDocs_D0` (synthetic data) | 33 | all 25 at 0 | `drained`, exit 0 |

On A065 the F7 counter (`paths.documents.fileUri.unminted`) was already 0, so
no `.bdbak` export was needed. Logcat held only the system's own `adbd` and
`ActivityManager` lines for the broadcast, nothing from the app. No D3 group is
blocked by a counter. Limit: the report has no coverage counter (rows read), so
it proves that no transitional value is left, not how many rows it inspected.

**D3. Remove the bridges and land version 34**, one cohesive group per
commit, the version bump last:
1. escrow and locator, with `ArtifactMaterializer` and the path branches listed
   in the D1 table;
2. legacy deletion, after `sweepOrphanTextArtifacts` has moved to its own class
   (D1, F4): this also removes the code of review findings [4] and [5]
   (C0.6). If the coordinator's typed-artifact path keeps a `commitDeletion`
   call, it still needs the C1 transaction boundary rule;
3. plaintext storage migration;
4. smart-summary cleanup;
5. **the schema step:** delete `MIGRATION_1_2` … `MIGRATION_32_33` and their
   registration in `DatabaseModule` (`addMigrations`). Remove the bridge entities. Set `version = 34`.
   Export `34.json`, keep `33.json` for the migration test, and delete the
   older exports. Add `MIGRATION_33_34`. It first verifies that every
   transitional table is empty, and that no document or session column
   still holds a path. If any of that is not empty, it throws a safe error code
   (no paths, no counts that identify content), so the transaction rolls back
   and the database stays at 33. Only then does it drop the transitional
   tables. It never relies on the earlier manual measurement alone.

Retire the gates that only guarded the removed code (`EscrowLocatorWriteSiteTest`,
not `SignedCopyColumnRetiredTest`, see D1), and update the
`PrivacyLoggingStaticTest` path list in the same commit. Rewrite
`AppDatabaseMigrationTest` as "33 → 34 on a populated v33 database, plus the
refusal on a non-empty transitional table", and point
`DatabaseMigrationCoverageTest` at 33 → 34.
*Never* add `fallbackToDestructiveMigration`.
*Verify:* the kotlin and privacy gates; the deletion and backup suites;
`:data:documents:connectedDebugAndroidTest` (migration and refusal on real
Room); the D0 emulator paths again with the final build; then A065 in place.

**D3 delivery.** One branch and one PR per group, merged in order. A065 gets
no intermediate build, only the final v34 build after group 5 (D0 steps 6-7).

**D3 group 1 scope: escrow and locator** (protected; approved by Rafael
2026-11-04 after a scope review; base `e8ab83de`, branch
`codex/d3-g1-escrow-locator`). Group 1 changes **reads and minting only**. It
removes the materializer, the escrow read, the dual-read resolver and lazy
minting:
- `ArtifactMaterializer`, `RoomArtifactMaterializationStore` and
  `ArtifactMaterializationStore` go; the worker stops calling
  `materializeBatch`, and its output loses `materialized`, `missing`,
  `failed`, `processable_pending` and `staging_pending`. The worker keeps its
  name and the retry policy of its other passes;
- `PendingArtifactLocatorResolver` goes (already without a production caller);
- `ArtifactReadPathResolver` goes; its readers call
  `ArtifactStoragePathResolver` directly, and a read no longer enqueues the
  worker;
- `LegacyArtifactLocatorResolver.legacyValueOf` and its escrow dependency go.
  `classify` stays: the OCR columns (F1) and the deletion snapshot (group 2)
  still need the path shape;
- `DocumentArtifactPaths.pdfPath`, `stagedPdfPath` and `thumbnailPath` return
  `null` for a path; `DocumentArtifactRefs` returns `null` instead of minting;
- `ArtifactRegistry.mintPendingMigration`, `markMaterialized`,
  `hasPendingMigrations`, the registry DAO's `processablePending*` and
  `stagingPendingCount`, `DocumentsDao.adoptPdfRef`, `storedPdfLocator` and
  `updateLegacyRename` go, with the path branch of the document rename;
- `promoteLegacyStagedPdf` and the non-ref fallback in
  `PendingScanThumbnailRenderer` go (not in the D1 table);
- the D1a condition 6 mint through `select` in `DocumentThumbnailRepair`
  becomes dead and goes.

**Approved behaviour of the transitional state**, each pinned by a test:

| Column holding a path | After group 1 |
|---|---|
| `documents.fileUri` | PDF unavailable (`Unavailable`, `select` is `null`), nothing minted; a rename changes only the name columns |
| `documents.thumbnailUri` | no thumbnail; the document and its PDF still work, and `DocumentThumbnailRepair` replaces it as a missing thumbnail (the D1a path) |
| `pending_scan_sessions.stagedPdfRef` | the save returns `PdfUnavailable` before any write: no document row, no registry row, session and staged file unchanged |
| `pending_scan_sessions.thumbnailRef` | no session preview; saving a valid PDF still works, because the save renders its thumbnail from the staged PDF and never reads this column |

A ref whose registry row is `MIGRATION_PENDING` has no storage key and was
readable only through the escrow. After group 1 it is unreadable too, OCR
included: `ocrTextValue` keeps paths, inline text and refs with a storage key,
and loses the escrow read. D2 justifies this (`migration_pending` 0 for all
seven owner types on A065 and the emulator).

**Deletion of paths is unchanged until group 2**: the deletion snapshot's
legacy target, the `Legacy` branches of `PendingScanArtifactAccess.remove` and
`filesNamedBy` (session cleanup; added to group 2, missing from the D1 table)
and the legacy half of `ArtifactRetirement`. Group 1 removes only their
`legacyValueOf` call. The storage migration keeps reading and writing paths
until group 3.

**Stays until group 5:** the `pending_artifact_locators` table and entity,
`MIGRATION_26_27`, and `EscrowLocatorWriteSiteTest`, because the table and its
one writer exist until then (a correction: the D1 test list put the gate in
group 1). `ArtifactEscrowDao` stays with `deletePendingLocator` (group 2) and
its smart-summary queries (group 4).

**Tests.** Removed: `ArtifactMaterializerTest`,
`ArtifactMaterializerUpgradeAndroidTest`,
`LazyPendingRefMaterializationAndroidTest`,
`RoomArtifactMaterializationStoreCancellationTest` (missing from the D1 list),
`ArtifactReadPathResolverTest`, `RoomDocumentArtifactStoreDualReadTest`; the
others are edited. New: the four column rows above; a `MIGRATION_PENDING` ref
with an escrow row reads as `null` for PDF, staged and OCR and enqueues
nothing; refs with a storage key still resolve after the resolvers are
simplified (PDF, staged, thumbnail, OCR); OCR paths and inline text pass
through; the worker's retry policy for its remaining passes is unchanged; a
failed save leaves no partial document. Mutations on the new behaviour.
*Verify:* kotlin and ui gates, `:data:documents:connectedDebugAndroidTest` on
`BeamDocs_D0`; nothing on A065.

**D3 group 1 built** on `codex/d3-g1-escrow-locator` (`9b5042ed`, `9dc38239`,
`b7c9bb64`, base `e8ab83de`), merged 2026-11-04 as #260 (`0e6b4d77`), CI green. One finding beyond the scope table:
`getDocumentStorageLocations` read through `pdfPath`, so the new read rule
would have hidden a legacy row's own files from the storage migration's "a file
the row names is never deleted" check. The storage migration therefore keeps a
named path view (`DocumentArtifactPaths.storageMigrationPdfPath` and
`storageMigrationThumbnailPath`), which goes with it in group 3. Verification:
kotlin gate green on `9b5042ed` (later commits touch tests only), ui gate green,
unit tests `:data:documents` 372, `:core:artifact` 31 and `:app` 385 green,
device suite 132/132 on `BeamDocs_D0`, 14/14 mutations killed (two survived the
first run because their tests were too weak, fixed in `9dc38239`), nothing on
A065. Follow-ups noticed, not changed: `SecureDocumentStore.renamePdf` and
`StagedPreviewSource.Consumable` have no production caller or producer left.

**D3 group 2 scope: legacy deletion** (protected; approved by Rafael
2026-11-05 after an external scope review; base `0e6b4d77`, worktree created
from that SHA, branch `codex/d3-g2-legacy-deletion`). One PR, two commits, so
each half can be undone on its own.

*Commit 1 moves the F4 sweep and changes no behaviour.*
`sweepOrphanTextArtifacts` moves out of `LegacyArtifactDeletionRecovery` into
its own class (`OrphanTextArtifactSweep`, asking `DocumentsDao.existingIds`).
`LegacyArtifactDeletionRecovery.runPending` keeps delegating to it, so the call
from `ArtifactRetirement.runPendingLegacy` stays (it fires only when a plan has
legacy intents), and the worker output key
`legacy_orphan_text_artifacts_removed` stays. Reader gate, batch limit, grace
window and retry stay as they are. The sweep's test cases move with it, split
into two results: a busy reader gate asks for a retry, a failed OCR sweep does
not (new; only "a swept artifact does not retry" existed).

*Commit 2 removes legacy deletion.* The worker calls the sweep directly, and
its key loses the `legacy_` prefix. Removed:
- `LegacyArtifactDeletionRecovery`, `LegacyDeletionRecords`,
  `RoomLegacyDeletionRecords`, `LegacyDeletionRecoveryReport` and the worker
  keys `legacy_deletions_*` and `legacy_orphan_payloads_removed`;
- `LegacyDeletionIntentStore` with `EncryptedLegacyDeletionIntentStore`,
  `LegacyDeletionTargetPolicy`, `payloadDir()` and `legacyRoots()`; the layout
  keeps only `textArtifactDir()` and is renamed `TextArtifactStorageLayout`;
- `LegacyArtifactDeleteIntentDao`, its `AppDatabase` accessor and
  `DatabaseModule` provider, and `intentDao` in
  `RoomArtifactRetirementJournal`;
- the legacy half of `ArtifactRetirement` (`discard`, `runPendingLegacy`,
  `LegacyDeletionIntentUnavailableException`): this is the code of C0.6
  findings [4] and [5];
- `LegacyArtifactTarget`, `LegacyArtifactDeleteIntent`,
  `DocumentDeletionSnapshot.legacyArtifacts`, `pendingArtifactIdOf`,
  `DocumentDeletionOutcome.legacyIntentsOpened`;
- `DocumentRevisionRow.legacyThumbnail` and the failure handling around
  `plan`, which can no longer fail;
- the retirement in `DocumentThumbnailReplacer` and
  `DocumentThumbnailRows.legacyThumbnailOf` (its plan never held a typed
  artifact); the replacer keeps the compare-and-set through `commitThumbnail`;
- the `Legacy` branches of `PendingScanArtifactAccess.remove` and
  `filesNamedBy`;
- `ArtifactEscrowDao.deletePendingLocator` and
  `ArtifactOwnerReferenceDao.documentLocatorsNaming`.

Stays: the typed half of `ArtifactRetirement`, the `NonCancellable` deletion
commit with its captured outcome (C1), `ocrTextValues` through
`deleteTextArtifact` (F1), the `legacy_artifact_delete_intents` table and
entity until group 5 (the census keeps counting it), and
`scripts/drain_report.sh` unchanged (D0 steps 6-7 still need it).

**Approved behaviour (variant A): a path names nothing, on reads (group 1) and
on deletion.**

| Column holding a path | After group 2 |
|---|---|
| `documents.fileUri` or `thumbnailUri`, document deleted | the row goes; the file is not touched; no intent, no payload |
| `documents.thumbnailUri`, revision save or thumbnail repair | the column gets the new ref; the old file stays |
| `pending_scan_sessions.stagedPdfRef` or `thumbnailRef`, cleanup | `release*` answers `true` and the session row goes; the file stays |

Variant B (a best-effort delete in the tail, no intent) was rejected: it keeps
the root check of `LegacyDeletionTargetPolicy`, the code D3 removes, for a
state that exists nowhere.

**What makes variant A safe, and what does not.** A is safe only under three
conditions together: the D2 drain (all 25 counters 0 on A065 and `BeamDocs_D0`),
no writer of paths since D1a, and no intermediate build on A065 (only the final
v34). The `MIGRATION_33_34` refusal protects only against state still visible
in the database: once an intermediate build deletes a row or overwrites a
column, a file it named (a readable image in `filesDir/Thumbnails` included)
stays on disk and v34 cannot see it. The drain itself has the same limit: it
counts paths in columns, intent payloads and journal lines, not files in
`filesDir/Documents` or `filesDir/Thumbnails` that no row names. That is true
today, independent of D3; whether the census or the group 3 condition
"plaintext 0" covers such files is a question for the group 3 scope.

**Tests.** Removed: `LegacyArtifactDeletionRecoveryTest` (after its sweep cases
moved), `EncryptedLegacyDeletionIntentStoreTest`, `LegacyDeletionTargetPolicyTest`.
Inverted (the file now stays), with separate coverage of rejecting and of
cleaning up a session kept: `RegistryPendingScanArtifactAccessTest` (`removing a
legacy value...`, `removing the legacy staged pdf...`),
`PendingScanDocumentRegistrarAndroidTest`
(`aDiscardedLegacySessionStillDeletesItsStagedFileAndMintsNoRow`),
`PendingScanSessionCleanupAndroidTest` (`aLegacyStagedPathIsStillDeletedByCleanup`),
and the four D1a cases in `DocumentThumbnailRepairAndroidTest` that require the
old readable thumbnail to go. `DocumentDeletionCancellationAndroidTest` moves
its C1 proof to a typed artifact (the file goes and the journal row closes
despite a cancellation after the commit), shown by a mutation to still catch a
skipped tail. Trimmed: `DocumentDeletionCoordinatorTest` (five legacy cases,
[4] and [5] among them), `DocumentRevisionCommitterTest` (four legacy cases),
`DocumentThumbnailReplacerTest` (store and policy fakes), the
`PrivacyLoggingStaticTest` path list. New: the three rows above (no file goes,
no intent, no payload), the moved sweep giving the same result, the worker's
retry policy unchanged. Mutations on the new behaviour.

**Docs in the same PR**, because they would otherwise describe removed code:
`BeamDocs_Development_Rules.md` (the transitional rule covers deletion),
`BeamDocs_Security_Privacy_Architecture.md` (the whole legacy recovery block:
the intent store, payloads and cancellation, "a failed decrypt is never
consent", the four roots, closing an intent, the payload sweep; the OCR sweep
paragraph stays and names its new class), and the C0.6 entry in
`BeamDocs_Project_Memory.md`. The schema-30 baseline and
`ARCHITECTURE_REVISION_CLOSURE.md` stay with D5.
*Verify:* kotlin and ui gates, `:data:documents:connectedDebugAndroidTest` on
`BeamDocs_D0` (`ANDROID_SERIAL=emulator-5554`); nothing on A065.

**D3 group 2 merged** 2026-11-05 as #261 (`a12b6a04`), CI green, built on
`codex/d3-g2-legacy-deletion` (`2819346a`, `6d2efd4b`, base `0e6b4d77`). Verification on the unmutated head
`6d2efd4b`: kotlin gate green on the second run (the first was red only on the
Smart corpus p95, 27.2 ms against 25 ms, on the "Slient" power plan with the
emulator running; no Smart code touched, rerun unchanged), ui gate green, unit
tests `:data:documents` 349, `:app` 383 debug / 375 release, `:core:storage`
219, `:core:privacy` 9 and `:core:artifact` 31 green, device suite 130/130 on
`BeamDocs_D0` (132 in group 1: legacy-only cases removed, one row-with-paths
case added), 10/10 unit mutations killed, and the C1 device mutation
(`ensureActive()` before `runTail`) turned both cancellation cases red; nothing
on A065. One change beyond the scope list: besides `deletePendingLocator`,
commit 2 also removes `ArtifactEscrowDao.pendingLocator` and
`deletePendingLocatorIfUnchanged`, which had no production caller left after
group 1 (only Mockito stubs in `DocumentsRepositoryImplTest`, removed with
them).

**D3 group 3 scope: plaintext storage migration** (protected; approved by
Rafael 2026-11-05 after an external scope review with four corrections; base
`a12b6a04`, worktree created from that SHA, branch
`codex/d3-g3-storage-migration`). One PR.

**Why removal is safe, and where.** On A065 and `BeamDocs_D0` the D2 report
confirmed both states the migration still acts on: no document row that needs
migrating (no path in `fileUri` or `thumbnailUri`) and an empty journal
(`files.storage_migration_journal_lines=0`). Both matter:
`resumePreparedMigrations` replays the journal before the `isRegistryOwned`
check, and an entry whose row is gone (`current == null`) still reaches
`settle`, which can delete files. The claim covers only the installs the D2
report measured; no other install exists.

Removed:
- `MigrateExistingDocumentStorageUseCase` and `DocumentStorageMigrationResult`;
- `DocumentStorageMigrationWorker` with its result policy,
  `DocumentStorageMigrationScheduler` and
  `WorkManagerDocumentStorageMigrationScheduler`, the `SchedulerModule`
  binding, and the field and `enqueue()` call in `MainActivity`;
- `SecureDocumentMigrationStore` with `PreparedDocumentStorageMigration` and
  `SecureDocumentMigrationCopyResult`, its `SecureStorageModule` binding, and
  the migration half of `EncryptedSecureDocumentStore`:
  `createSecureMigrationCopy`, `createSecureThumbnailMigrationCopy`,
  `createSecureUpgradeCopy`, `writeV2Copy`, `deleteMigratedPlaintext`,
  `deleteSecureMigrationCopy`, the four journal operations and the
  `formatVersion` override;
- `PreparedMigrationJournal`; an empty `StorageMigrationJournal/` directory left
  on a device holds no data and stays;
- `LegacySecureDocumentStore` (dead, F6);
- `DocumentsRepository.getDocumentStorageLocations` (with its `emptyList()`
  default) and `updateDocumentStorage`, their implementations, the private
  `isRegistryOwned` in `DocumentsRepositoryImpl`,
  `DocumentsDao.updateDocumentStorage`, and `DocumentStorageLocation`;
- `DocumentArtifactPaths.storageMigrationPdfPath` and
  `storageMigrationThumbnailPath`.

Stays: the v1 read and `reEncryptV1ToV2`, because the production
`copyArtifactToStorageKey` (artifact commit, staged promotion, artifact store)
still converts a v1 source; `isPdfRegistered` and `isThumbnailRegistered`
(thumbnail repair); `scripts/drain_report.sh` with its journal counter (D0
steps 6-7).

**Orphaned WorkManager work: no cleanup code, proven on the device.** WorkManager
documents that pending work whose worker class is gone fails permanently, and
the app uses `HiltWorkerFactory`. That is accepted only with this proof on
`BeamDocs_D0`: on the base build, prepare a `document_storage_migration` work
item in state `ENQUEUED` under the same unique name (a throwaway helper with an
unmet constraint, never committed; the base build's `KEEP` leaves it alone) and
record its ID; `install -r` the group 3 build, no uninstall; let the constraint
be met and show that the same ID reaches `FAILED`, the app starts, and the logs
reveal no document path or URI. A start alone proves nothing, because the
worker normally finishes before an update.

**Tests.** Removed: `MigrateExistingDocumentStorageUseCaseTest`,
`DocumentStorageMigrationWorkerResultPolicyTest`,
`WorkManagerDocumentStorageMigrationSchedulerTest`,
`DocumentStorageUpdateCancellationAndroidTest`,
`DocumentStorageUpdateRaceAndroidTest` (missing from the D1 list),
`PreparedMigrationJournalTest`, `LegacySecureDocumentStoreTest`, the two
storage-migration cases in `DocumentArtifactPathsTest`, and the migration cases
in `EncryptedSecureDocumentStoreTest`. Moved: the v1 → v2 case of
`createSecureMigrationCopy` becomes a case of `copyArtifactToStorageKey`,
keeping the checks of the target format and of the decrypted bytes; no store
test covers `copyArtifactToStorageKey` today. Edited: every fake or stub of the
removed repository members, the three exceptions in
`ModuleDependencyDirectionTest`, the name list in
`DocumentPdfSelectionBoundaryTest`, the `PrivacyLoggingStaticTest` path list,
and the stale `app/.../LegacySecureDocumentStore.kt` path in
`SecureDocumentStoreBoundaryTest`. The thumbnail repair keeps its condition;
its KDoc and the assertion message in `DocumentThumbnailRepairAndroidTest` stop
naming the storage migration as the row's owner.

**Mutations, matched to what each test detects:** restoring a violation whose
`ModuleDependencyDirectionTest` exception is gone fails that test; logging a raw
path in `EncryptedSecureDocumentStore` (still on the `PrivacyLoggingStaticTest`
list) fails that test, while recreating the delisted journal file would not
and is no mutation; copying a v1 source unchanged in `copyArtifactToStorageKey`
fails the moved case.

**Docs in the same PR:** `BeamDocs_Development_Rules.md` (the migration
compare-and-set rule and the "until D3 group 3" exception),
`BeamDocs_Security_Privacy_Architecture.md` and `BeamDocs_Project_Memory.md`
where they describe the migration, its worker or its journal. Historical plans
(`DOCUMENT_DECRYPTION_ENVELOPE_PLAN.md`, `ARCHITECTURE_REVISION_PLAN.md`) stay.

**Out of scope, follow-ups:** `SecureDocumentStore.securePdf` with
`ReadablePdfCache.seedFromPlaintext` (no production caller; tests use it as a
helper) joins `renamePdf` and `StagedPreviewSource.Consumable`; the interface
default of `copyArtifactToStorageKey`.

**Files in the legacy roots (the group 2 question).** D2 counted journal entries
and path columns, not files. A separate read-only measurement counts files in
`filesDir/Documents` and `filesDir/Thumbnails` (counts only, through `run-as`)
on A065 and `BeamDocs_D0` before D0 step 6. It is not part of group 3:
`savePdf` still writes plaintext into `filesDir/Documents` today and the commit
deletes its sources best effort, so such a file is not a legacy-only state, and
the storage migration never touched a file no row names. A positive count calls
for finding the files' owner and origin before any decision to delete them; the
count alone decides nothing.
*Verify:* kotlin, ui and privacy gates; `:data:documents:connectedDebugAndroidTest`
on `BeamDocs_D0` (`ANDROID_SERIAL=emulator-5554`); the WorkManager proof above;
nothing on A065.

**D3 group 3 merged** 2026-11-05 as #262 (`765574ad`), CI green, one commit
`2e395d0b` on `codex/d3-g3-storage-migration` (base `a12b6a04`), built in a
separate worker session. Verification on the unmutated head: kotlin, ui and
privacy gates green on the first run; unit tests `:app` 350 (release),
`:core:storage` 208, `:core:privacy` 9, `:data:documents` 342, `:data:backup`
147, `:data:ocr` 130, `:domain:documents` 573, `:feature:document` 465; device
suite 124/124 on `BeamDocs_D0` (130 in group 2: the six cases of the two removed
storage-update device tests left); 4/4 mutations killed (two
`ModuleDependencyDirectionTest` violations, a raw path logged in
`EncryptedSecureDocumentStore`, a v1 source copied unchanged); the first
`PrivacyLoggingStaticTest` mutation survived only because the task was
UP-TO-DATE and turned red with `--rerun`. WorkManager proof: work ID
`94353460-6226-4add-b551-88445960f3c1` was `ENQUEUED` on a throwaway base
variant (`requiresCharging`, never committed), stayed `ENQUEUED` after
`install -r` of the group 3 build, and reached `FAILED` (`ClassNotFoundException`)
once charging was on; the app starts, no `FATAL EXCEPTION`, no document path or
URI in the app or WorkManager logs. `BeamDocs_D0` stays on the group 3 build
(schema 33); nothing on A065. Beyond the scope list, mechanical: the
`KnownSplitPackage` entry for `documents.domain.migration` (exact-match gate),
five `DocumentsRepositoryImplTest` cases of removed methods, and a dead path in
`BEAMDOCS_PRODUCT_ARCHITECTURE_BRIEF.md`. Follow-ups left untouched: the
`SecureDocumentStoreBoundaryTest` walk covers only `:app`, repo-walking static
tests can stay UP-TO-DATE when another module changes, the
`DocumentArtifactPaths` class KDoc still says "until D3 group 2", and the log
code `storage_migration_enqueue_timing` now times only the materialization
enqueue. All four fixed in #263 (`0a27d11f`, 2026-11-05, CI green): the boundary
test walks every module's production sources, a `build-logic` convention plugin
(`beamdocs.repository.scanning.tests`, in `:app`, `:core:privacy` and
`:feature:settings`) reruns repo-scanning tests when a scanned source changes
(rule added to `BeamDocs_Development_Rules.md`; nothing yet forces a new
scanning module to apply it), the KDoc is corrected, and the log code is now
`artifact_materialization_enqueue_timing`.

**D3 group 4 scope: smart-summary cleanup** (protected; approved by Rafael
2026-11-05 after an external scope review with three clarifications; base
`765574ad`, worktree created from that SHA, branch
`codex/d3-g4-smart-summary-cleanup`). One PR.

**Why removal is safe, and where.** The D2 report showed on A065 and
`BeamDocs_D0` zero rows in `pending_smart_summary_cleanup` and zero files in
`files.derived_ocr_cache`, whose `ocr_derived_` name prefix also covers the
`OCR_DERIVED_SMART_SUMMARY` kind. The table's only writer is `MIGRATION_26_27`,
which copies every non-empty `smartSummaryJson` into
`pending_smart_summary_cleanup.locator` and runs only on an upgrade from a
version below 27. The proof has a limit: D1b removes the matching
`ocr_derived_*` files and the rows of `document_ocr_derived_caches`, never the
escrow rows, so after group 4 an upgrade of an older database would leave a raw
path in Room until group 5 drops the table. That is acceptable only because
A065 and `BeamDocs_D0` are the whole set of installs D3 has to keep behaving
(nothing ever reached another device), both are at v33 with an empty escrow,
upgrades from below 27 are not supported (group 5 deletes migrations 1 → 33),
and until then `MIGRATION_33_34` refuses a non-empty transitional table.

Removed:
- `SmartSummaryCleanup`, `SmartSummaryCleanupStore`,
  `RoomSmartSummaryCleanupStore`, `PendingSmartSummaryCleanup`,
  `SmartSummaryCleanupResult`, and the `ArtifactModule` binding;
- in `ArtifactMaterializationWorker`: the pass, the output keys
  `smart_summaries_deleted` and `smart_summaries_failed`, and the result
  policy's parameter; the KDoc's "two retirement cleanups" becomes one. The
  class name, `UNIQUE_WORK_NAME` and `createRequest()` stay;
- `ArtifactEscrowDao` entirely (only the two smart-summary queries were left),
  `AppDatabase.artifactEscrowDao()` and the `DatabaseModule` provider;
- the dead `escrowDao` mocks in `DocumentsRepositoryImplTest` (its two
  `verifyNoInteractions(escrowDao)` check a mock nothing receives, so they
  always pass), `DocumentRowWritesTest`, `DocumentThumbnailRepairTest` and
  `DocumentsRepositoryOcrWriteOutcomeTest`.

Stays until group 5: `PendingSmartSummaryCleanupEntity` and the table,
`MIGRATION_26_27`, the census counter, `EscrowLocatorWriteSiteTest`, and the
escrow write rule in `BeamDocs_Security_Privacy_Architecture.md`. Stays for
good: `OCR_DERIVED_SMART_SUMMARY` and `OcrDerivedCacheCleanup` (D1b, by name
prefix). No owner document names the pass, so the docs change is the worker
KDoc only.

**Tests.** Removed: `SmartSummaryCleanupTest` and
`ArtifactMaterializationWorkerResultPolicyTest.toWorkResult_retriesWhenASmartSummaryCleanupFailed`.
Rewritten: `toWorkResult_succeedsWhenEveryRemainingPassIsDone` asserts that
neither retired key is in `outputData.keyValueMap`. *Mutation:* dropping
`derivedCacheCleanup.needsRetry` from the retry condition fails the existing
policy test that isolates it as the only reason to retry.

**No WorkManager proof.** The worker's full class name, `UNIQUE_WORK_NAME` and
request stay, so a persisted request still finds its class. Execution and retry
change, and are covered by the policy test, the mutation, and the existing
`OcrDerivedCacheCleanupAndroidTest` on `BeamDocs_D0`, which creates an
`OCR_DERIVED_SMART_SUMMARY` file.
*Verify:* kotlin, ui and privacy gates; `:data:documents:connectedDebugAndroidTest`
on `BeamDocs_D0` (`ANDROID_SERIAL=emulator-5554`); nothing on A065.

**D3 group 4 merged** 2026-11-05 as #264 (`c3627552`), CI green, one commit
`b7084059` on `codex/d3-g4-smart-summary-cleanup` (base `765574ad`), built in a
separate worker session. Verification on the unmutated head: kotlin, ui and
privacy gates green; unit tests `:data:documents` 339 (debug and release),
`:app` 357 debug / 349 release; device suite 124/124 on `BeamDocs_D0`, including
`TransitionalStateCensusTest` (14) and `OcrDerivedCacheCleanupAndroidTest` (4);
the mutation (dropping `derivedCacheCleanup.needsRetry`) failed
`toWorkResult_retriesWhenTheDerivedCacheRetirementMadeProgressWithMoreLeft`, run
with `--rerun`. A grep over all modules leaves the table named only by the
entity, `MIGRATION_26_27`, the census and `EscrowLocatorWriteSiteTest`. No
change beyond the scope list; nothing on A065.

**D3 group 5 scope: the schema step** (protected; approved by Rafael
2026-11-05 after an external scope review that added the refusal rule and the
per-schema report criteria; base `0a27d11f`, worktree created from that SHA,
branch `codex/d3-g5-schema-34`). One PR.

Removed:
- `MIGRATION_1_2` ... `MIGRATION_32_33` and the companion helpers only they use
  (`requiredOwners`, `allOwners`, `tableHasColumn`); `ArtifactRegistryMigration`
  and `EditableRevisionMigration`. `ALL_MIGRATIONS` holds `MIGRATION_33_34`
  only, so `DatabaseModule` keeps its single `addMigrations` call;
- the four bridge entities: `PendingArtifactLocatorEntity`,
  `PendingSmartSummaryCleanupEntity`, `LegacyArtifactDeleteIntentEntity`,
  `DocumentOcrDerivedCacheEntity`;
- the row half of the derived-cache retirement (D1b): `DocumentsDao`'s
  `getOcrDerivedCacheByDocumentId` and `deleteOcrDerivedCacheBatch`,
  `OcrDerivedCacheRows` with `RoomOcrDerivedCacheRows` and its `ArtifactModule`
  binding, the result's `rowsDeleted` and its retry branch, and the worker key
  `derived_cache_rows_deleted`. `OcrDerivedCacheCleanup` keeps its file pass. The
  deletion snapshot reads the three `document_ocr_artifacts` columns only;
- the exported schemas `17.json` ... `32.json`. `33.json` stays, `34.json` is
  added.

`version = 34` with the 10 entities of the final entity set (D1). The new
`MIGRATION_33_34` lives in its own file next to `AppDatabase`.

**A. The refusal.** `MIGRATION_33_34` runs the census first and refuses before
its first `DROP TABLE` when any of these is above zero: a row in one of the four
dropped tables, a path in a census column of `documents` or
`pending_scan_sessions`, or any `migration_pending.*` counter, `unknown`
included. A missing dropped table at v33 is a refusal too. `commit_journal.overdue`
alone does not refuse: version 34 keeps the journal and its recovery. Because
`TransitionalStateCounts.isDrained` covers every counter, the migration gets its
own refusal rule instead of reusing it. The thrown message is built from fixed
keys only: no count, path, ref or title. The throw rolls the transaction back,
so the database stays at 33 (D0 step 7, "the migration refused").

**B. The drain report, checked per schema version.** Today `drain_report.sh`
requires `schema=`, a census verdict and the three file keys, but no database
key: `schema=33 verdict=drained` with zero file counters exits 0. Group 5
closes that gap instead of making it permanent:
- at v33 the census requires all four dropped tables and reports their four
  `rows.*` keys; the script requires exactly the 22 v33 database keys;
- at v34 exactly those four tables must be absent; the census reports the 18
  remaining keys (path columns, `migration_pending.*`,
  `commit_journal.overdue`) and the script requires exactly those. The file
  counters stay required on both versions;
- a missing or unknown key exits 2 (incomplete), whatever the census verdict
  says. A positive `commit_journal.overdue` still exits 1 in the report,
  although the migration itself may pass;
- the key list now lives in the census and in the script; any drift between
  them fails closed (exit 2), never as a false zero.

`DrainReportReceiver`, `scripts/drain_report.sh`, its test and the reporting
code go in D5, after D0 steps 6-7. The checks the permanent `MIGRATION_33_34`
needs stay.

**Stays:** the columns `documents.signatureSourceDocumentId`,
`documents.sourceThumbnailRef`, `artifact_registry.ownerType` and `ownerId` (no
table rebuild on minSdk 29); `OCR_DERIVED_*`; `artifact_commit_journal` and its
recovery. *Never* `fallbackToDestructiveMigration`.

**Tests.** Removed: `MigrationLadderTest`, `ArtifactRegistryMigrationTest`,
`EditableRevisionMigrationTest`, `EscrowLocatorWriteSiteTest`. Rewritten:
`AppDatabaseMigrationTest` as 33 -> 34 on a populated v33 database (every kept
table's rows survive, the four tables are gone, `34.json` validates); one
refusal case per refusing group (dropped-table row, document path, session
path, `migration_pending` including `unknown`, a missing dropped table), each
asserting the expected refusal code, `user_version` 33 and unchanged rows; a
positive case where an overdue journal row alone lets the migration pass and
the row keeps its content. Edited: `DatabaseMigrationCoverageTest` (target 34,
`UNPROVEN_TARGETS` empty), `SignedCopyColumnRetiredTest` (only the entity owns
the name), `PrivacyLoggingStaticTest` path list; `TransitionalStateCensusTest`
moves to a v33 database through `MigrationTestHelper.createDatabase(33)` and
gains the v34 key set; `OcrDerivedCacheCleanupAndroidTest`,
`OcrResultWriteCancellationAndroidTest`,
`DocumentDeletionCancellationAndroidTest`, `DocumentThumbnailRepairAndroidTest`
and `PendingScanSessionCleanupAndroidTest` lose their assertions on the dropped
tables; `test_drain_report.py` gains a full v33 answer, a full v34 answer, a
required key removed while `verdict=drained` stays, and an unknown key.

**Mutations:** dropping one refusing group from the rule; `DROP` before the
census, which must fail on the asserted refusal code, because a rollback after
a plain "no such table" error would also leave `user_version` 33 and the rows
intact; letting `commit_journal.overdue` refuse; removing one required key from
the script's v33 or v34 list.

**Docs in the same PR:** `BeamDocs_Security_Privacy_Architecture.md` (the
escrow write rule, "stays in schema 33", the drain report paragraph) and
`BeamDocs_Development_Rules.md` (the 26 -> 27 escrow sentence).

*Verify:* kotlin and privacy gates; the deletion and backup suites;
`:data:documents:connectedDebugAndroidTest` on `BeamDocs_D0`
(`ANDROID_SERIAL=emulator-5554`); then the D0 emulator paths with the final
build (in place, rollback, fallback). Before D0 step 6, the separate read-only
file count in `filesDir/Documents` and `filesDir/Thumbnails` on A065 and
`BeamDocs_D0` (group 3 scope, "Files in the legacy roots"): the database report
does not see orphaned files there. A065 only after all of that, in place, as D0
steps 6-7.

**D3 group 5 merged** 2026-11-05 as #265 (`9deab04d`), CI green, one commit
`2638a88a` on `codex/d3-g5-schema-34` (base `0a27d11f`), built in a separate
worker session. Verification on the unmutated head: kotlin and privacy gates
green; unit tests `:data:documents` 334 (debug and release), `:app` 354 debug /
346 release, `:core:privacy` 9; backup suites `:data:backup` 147 and
`:feature:settings` 90; `test_drain_report.py` 23/23; device suite 115/115 on
`BeamDocs_D0` (`AppDatabaseMigrationTest` 9, `TransitionalStateCensusTest` 18);
5/5 mutations killed (a refusing group dropped, `DROP` before the census failing
on the asserted code, `transitional_table_missing` instead of
`transitional_rows`, the overdue journal refusing, one key removed from each
script list). Beyond the scope list, mechanical: the refusal code
`unclassified` for a census counter no group claims, so a later counter cannot
pass silently; the script also rejects a duplicated key and an unknown schema
(exit 2); the androidTest fixture `Version33Rows.kt`; two removed migration
files dropped from `DocumentPdfSelectionBoundaryTest`; `EscrowLocatorWriteSiteTest`
dropped from the Development Rules verification table; "five OCR columns" corrected
to three in the Security doc. Left for D5: stale mentions in
`BeamDocs_Project_Memory.md`, `BeamDocs_Roadmap.md` and historical design plans.
Nothing on A065. Next: the D0 emulator paths with the final build, the
legacy-root file count on both devices, then D0 steps 6-7 on A065.

**D0 paths with the final build** (2026-11-05, emulator `BeamDocs_D0`, worker
session; old build `0a27d11f` at schema 33, new build `9deab04d` at schema 34).
All three paths passed. The emulator's app data had been cleared since
2026-10-30, so the synthetic set was rebuilt on the old build in the same scope:
3 documents with OCR, a draft, a folder, a favourite, 2 reminders, a type change,
an embedded and a saved signature.
- *Before:* drain report `schema=33`, the 22 database keys and 3 file keys,
  `drained`, exit 0. Legacy roots: `files/Documents` and `files/Thumbnails` do
  not exist (0/0).
- *In place:* 33 -> 34 without a crash; drain report `schema=34`, exactly the 18
  database keys and 3 file keys, exit 0; every document opened, scrolled and
  shared, the shared PDF rendered 2/2 pages.
- *Rollback* (two full cycles; the first snapshot's reminder was set in the wrong
  time zone): with the app stopped, after the restore and again after
  `adb install -r` of the old build, the state equalled the snapshot: 4
  directories and 37 files (script fingerprint and per-file host hashes), 26
  tables with equal row counts and content hashes, `user_version` 33. Changes
  made on v34 were gone. On the old build documents opened, OCR text showed, the
  embedded signature stayed editable, the saved signature, folder, favourite and
  both reminders were there, and the reminder set before the snapshot arrived as
  a real notification on `document_reminders` (set 20:45, delivered 20:51
  emulator time, JobScheduler delay).
- *Fallback:* `.bdbak` export on the old build, real uninstall (emulator only),
  fresh v34 install, restore: 3 documents, the folder assignment, the favourite,
  titles and 2 reminders came back; every document opened and shared, OCR ran
  again, the embedded signature stayed editable. Not restored, as listed in D0:
  the draft, folder preferences, the manual type change, `nameSource`, the saved
  signature. A reminder at 09:00 came back with `reminderTime` NULL: that is the
  archive's normalization (`ReminderSchedulePolicy.timeForArchive` stores null
  for the default time), not a loss.
- *Not proven:* StrongBox, correction rules and preferences (a type change wrote
  no `document_correction_*` row, so those tables were empty), resuming the draft
  from the UI (table comparison only), and the procedure on A065.
The emulator stays on v34 with the restored synthetic data (drain report
`drained`, exit 0). Next: the A065 legacy-root count, the second `.bdbak`, and
D0 steps 6-7.

**A065 on version 34** (2026-11-05, D0 steps 2, 3, 6 and 7). Done in place, no
uninstall; Rafael's data, so counts only.
- *Before* (installed build from 2026-11-04, `e8ab83de`, debuggable,
  `versionCode` 1): `run-as` works; external app directory 0 files;
  `files/Documents` and `files/Thumbnails` exist with 0 files each, so A065 holds
  no orphaned legacy-root files either; only the four snapshot directories plus
  `cache` and `code_cache`; drain report `schema=33`, all 25 keys at 0,
  `drained`, exit 0.
- *Rollback APK:* the installed `base.apk` pulled byte-exact from the phone (a
  rebuild of `e8ab83de` was not byte-identical). It, the v34 APK and the
  installed app share the debug certificate (`4a8e7944…`) and `versionCode` 1.
- *Step 3:* Rafael exported the second `.bdbak` with the old build.
- *Step 6:* snapshot taken by Rafael (`app_data_snapshot.sh take`, his
  password, outside every work tree): 71 files (`databases` 5, `files` 61,
  `no_backup` 3, `shared_prefs` 2). The first attempt refused correctly ("archive
  holds 0 files, device has 71"), nothing written: with `MSYS_NO_PATHCONV=1` the
  script hands `openssl` an unconverted `/c/...` path that it cannot open; a
  `C:/...` output path works. Follow-up: normalize the snapshot path in the
  script (`cygpath -m`), because `restore` would fail the same way and report it
  as a wrong password.
- *Install:* `adb install -r` of `9deab04d`, `firstInstallTime` unchanged
  (2026-10-05). Rafael started the app; 33 -> 34 ran; drain report `schema=34`,
  exactly 21 keys (18 database, 3 file) at 0, `drained`, exit 0; no BeamDocs
  entry in the crash buffer.
- *Acceptance:* Rafael checked the library, opened and scrolled documents, OCR
  text, a share, editing an embedded signature, favourites, folders, reminders,
  the saved signature and search, and answered "odbiór ok". That ends the
  controlled test (step 6); it does not prove that no defect shows up later
  (step 7: after the window the way out is a fix-forward build, with the second
  `.bdbak` restored into it if documents are damaged).
The snapshot is deleted after the acceptance window. **D3 is complete**; D4 and
D5 remain.

**D4. Backup compatibility (DQ2).** No format change. Old `.bdbak` archives stay
restorable, because restore mints fresh refs and the archive has no
legacy-locator branch. `BDBAK_MIN_SUPPORTED_FORMAT_VERSION` stays where it
is. The slice only adds a restore test of a v1/v2/v3 archive into the
version-34 build.

*Scope approved 2026-11-07 (after an external review that corrected the v1
commit and split v2):* four synthetic `.bdbak` files, each written once by the
code of one commit and kept as test resources. The JVM test and the emulator
test read the same preserved bytes; nothing is rebuilt by the current codec.

| Archive | Written by | Pinned after restore into Room v34 |
|---|---|---|
| v1 | `ea70f2df` (parent of `3f0a2f85`, which already writes v2) | the PDF decrypts with the historical header-only AAD and has the expected content |
| early v2 | `3f0a2f85` | the PDF restores although the archive has no workspace entry |
| late v2 | `5254bac8` (`ea020a48^`) | the PDF gets back a specific synthetic title, folder and favourite state |
| v3 | `bab47e8a` | an edited document gets back its current PDF, its source PDF and the linked edit elements |

v2 first wrote PDFs only; the workspace entry came later without a format
bump. The early v2 file is what catches a reader that starts to require the
workspace entry for every v2 archive, which the late v2 file alone would not.

- *Provenance:* a README per file names the commit, the test password, the
  archive's SHA-256 and the expected restore result. All data is synthetic;
  no archive from A065.
- *Old commits:* `ea70f2df` and `3f0a2f85` are not in `main`'s history (they
  live on `archive/*` branches, backup code still in `:app`, June toolchain).
  The worker first checks that a minimal JVM test at each commit can write the
  archive; if a commit does not build, it stops and reports instead of
  reconstructing the format by hand.
- *Tests:* a JVM restore test in `:data:backup` (runs in CI on every release)
  and a device test on `BeamDocs_D0` that restores each file through the normal
  restore path and reads the restored PDF. Nothing on A065.
- *Mutations:* every deliberate regression (the v1 AAD branch, the workspace
  gate, the v3 revision path, a reader requiring workspace for v2) is caught by
  at least one named test; a shared path may fail several cases at once.
- *Unchanged:* production format code, `BDBAK_MIN_SUPPORTED_FORMAT_VERSION`,
  the schema and the restore semantics (merge-as-new).
- *Verify:* kotlin and privacy gates, `:data:backup:testDebugUnitTest`, the
  device test on `BeamDocs_D0`.

This is the preserved-archive part of BK1 done early; BK1 extends the same
fixtures.

*Merged 2026-11-07 as #267 (`2b24a55c`).* Files under
`data/backup/src/test/resources/bdbak-preserved/` (README with commit,
password, SHA-256 and expected result), read by
`PreservedBdbakArchiveRestoreTest` (JVM, 5/5) and
`PreservedBdbakRestoreDeviceTest` (`BeamDocs_D0`, 4/4). **D4 is complete.**

**D5. Promote and freeze.** Update `BeamDocs_Security_Privacy_Architecture.md`
(the artifact deletion boundary and the legacy intent store, both removed),
the Project Memory deletion baseline (it names schema 30) and
`ARCHITECTURE_REVISION_CLOSURE.md` (escrow condition closed). Add Development
Rules entries:
- from the first release on, every schema change gets a migration, an
  exported schema and a test;
- a migration is only removed once the oldest supported version is decided;
- no procedure may require uninstalling a device with user data.

*Scope approved 2026-11-07 (after an external review, each point checked on
`main` `3999dcee`).* The D2 removal condition is met: A065 is on schema 34 and
Rafael answered "odbiór ok" (D0 steps 6-7).

| # | Change | Where |
|---|---|---|
| 1 | Remove the drain report | `DrainReportReceiver.kt`, the whole `app/src/debug/AndroidManifest.xml` (it holds only that receiver), `scripts/drain_report.sh`, `scripts/test_drain_report.py`, "Drain Report (phase D2)" in `docs/codex/COMMANDS.md` |
| 2 | Cut the census to what `MIGRATION_33_34` uses | `TransitionalStateCensus.kt`: `count(db, schema = 33)` and `DROPPED_TABLES` stay; `reportLines()`, `isDrained` and the v34 count go, with their cases in `TransitionalStateCensusTest`. If `toString()` stays it prints keys and counts only, without `reportLines()`, and the leak assertion keeps checking it. The `Migration33To34` KDoc stops pointing at `isDrained`. |
| 3 | Guard lists | `PrivacyLoggingStaticTest` drops the receiver path. `DocumentPdfSelectionBoundaryTest` keeps `TransitionalStateCensus.kt` (the migration still reads the locator columns); only its D2 comment changes. |
| 4 | Security doc | `BeamDocs_Security_Privacy_Architecture.md`: path-based deletion and the legacy intent store are removed (D3); the deletion rules for registered artifacts and recovery through `artifact_commit_journal` still hold. The adb diagnostics paragraph no longer names a current component. |
| 5 | Project Memory | the deletion baseline (names schema 30), C0.6's legacy intent rules, the boundary reference and "the table goes in version 34", with the same distinction as row 4 |
| 6 | Escrow closure | `docs/design/ARCHITECTURE_REVISION_CLOSURE.md`: the escrow release condition is closed by D3 (schema 34) |
| 7 | Development Rules | the three entries above; the first replaces "Schema changes require migrations and targeted tests where practical" instead of standing next to it |
| 8 | Historical plans | `ARCHITECTURE_REVISION_PLAN.md`, `FILL_AND_SIGN_LITE_PLAN.md`: a `superseded` note at each affected passage, naming D3/D5, not a rewrite |

- *Unchanged:* `MIGRATION_33_34` and its refusals, the kept columns (see D3),
  `artifact_commit_journal`, the `.bdbak` format. `BeamDocs_Roadmap.md` stays:
  its migration mention (`MIGRATION_8_9`, Phase 1 Done) records a delivered
  step; the worker re-checks it for D3 terms and changes nothing if it finds
  none.
- *Mutation:* skip `sessionColumnPaths` in the census;
  `AppDatabaseMigrationTest.aPathInASessionLocatorColumnRefuses` must fail.
  Unmutated, it asserts `session_paths`, `user_version` 33 and unchanged rows,
  and `anOverdueCommitJournalRowAloneDoesNotRefuseAndKeepsItsContent` still
  passes.
- *Verify:* kotlin and privacy gates; full
  `:data:documents:connectedDebugAndroidTest` on `BeamDocs_D0`
  (`ANDROID_SERIAL=emulator-5554`); a repo-wide search for `DrainReport`,
  `drain_report`, `reportLines` and `isDrained` returns only plan history.
  Nothing on A065.

**D5 merged** 2026-11-07 as #269 (`2281a2a9`, head `bb73fc0c`), CI green,
built in a worker session on `codex/d5-promote-freeze`. Rows 1-8 as scoped;
the census now accepts only schema 33 (any other version refuses as
`unknown_schema`), and the code `transitional_table_present` went with the v34
path, since nothing used it. A review round removed a second "where practical"
from the Room rules. Verification on the unmutated head: kotlin gate (5274
unit tests) and privacy gate green; `:data:documents:connectedDebugAndroidTest`
113/113 on `BeamDocs_D0` (115 before, minus the two v34 census cases); the
`sessionColumnPaths` mutation failed exactly
`aPathInASessionLocatorColumnRefuses`; the repo-wide search is empty.
Nothing on A065. **Phase D is complete.**

### Phase BK: Complete backup restore (release condition; protected; DQ10)

Phase D protects one migration on one phone. It does not give what Rafael
requires of a backup: the whole library restored from `.bdbak` in a newer
BeamDocs, or on a new phone. Phase BK is that requirement, as a **condition
for the first release**, not a promise of a later plan. It is independent of
phase D and may run before, between or after D slices, but not between D0 and
D3 if it needs a schema change.

**Release condition.** A newer BeamDocs restores every supported older
`.bdbak` format (today v1-v3), also after an uninstall and on another device,
with the backup password. A new archive keeps the agreed set of user data and
the relations between them (DQ10). Every release runs compatibility tests on
preserved archives written by older builds. An old archive cannot give back
data it never stored; the restore says so instead of pretending.

**Acceptance criteria**, each pinned by a test:
- documents, editable revisions, embedded signatures, manual corrections,
  organisation (folders, favourites, folder preferences) and reminders
  survive export → restore, with their relations (`nameSource`,
  `requiresSignature`);
- a document skipped while writing the archive is reported as a skip, never
  as full success (the use case counts `skipped` and Settings shows it today;
  BK adds the test that pins it);
- an archive newer than the app is refused safely (`BdbakFormat` returns
  `UNSUPPORTED_VERSION` today; BK pins it);
- a wrong password, a damaged archive and an interrupted restore leave the
  existing library unchanged;
- merge-as-new stays the restore semantics (product behaviour, App Flow);
  the limits of restoring into a damaged library are stated in the user
  documentation, not changed.

**Slices** (each waits for Rafael; scope table first, protected area):
- **BK0. Data set.** DQ10 approved 2026-11-07 (groups A-F). The list goes into
  App Flow and the security architecture document before code, including what
  moves into the encrypted workspace entry (never the plaintext manifest), the
  opt-in for the saved signature with the new wording of
  `signature_local_private_note` (localization keys are protected), and the
  export screen that states the scope. Unknown type provenance: `AUTO` (see
  DQ10).
  *Scope approved 2026-11-07 (after an external review checked on `main`
  `2281a2a9`); documentation only, pushed branch without a PR (the PR comes
  with BK0a):*

  | # | Document | Adds |
  |---|---|---|
  | 1 | `BeamDocs_App_Flow.md` | a subsection "Encrypted backup (.bdbak)": what an archive keeps today and after BK (A-C), the exclusions D-F, the export screen stating the scope before writing, the saved-signature opt-in (off by default), restore (merge-as-new; the local saved signature wins and the skip is reported; v1-v3 archives get today's defaults; an older app refuses v4). The folder-backup restore paragraph says it is about folder backup. Each point marked *current* or *target (BK0a/BK2/BK3)* |
  | 2 | `BeamDocs_Security_Privacy_Architecture.md` | "Backup And Restore Boundary": both version pairs (today format v3 + workspace payload v2; target format v4 + payload v3), the A-C fields only in the encrypted workspace entry and never in the manifest, correction rules may hold entity values, the saved signature only on opt-in, the same AAD binding, readers up to v3 refuse v4. "Manifest expectations" unchanged |
  | 3 | `BeamDocs_Development_Rules.md` | Backup And Restore Rules: every new persisted user decision goes into the `.bdbak` workspace or onto the App Flow exclusion list in the same change. Not checkable automatically yet; BK2 adds a column-inventory test |
  | 4 | `BeamDocs_Project_Memory.md` | Backup and restore: a dated DQ10 decision entry pointing at App Flow |
  | 5 | App Flow and Security | unknown type provenance = `AUTO`, with the consequence stated in DQ10 |

  Precisions: the opt-in and "local wins" cover only the saved, reusable
  signature; the signature snapshot of an editable revision is part of v3
  today and always stays on the restored document, whatever the opt-in or a
  local signature. OCR after restore is queued after the commit and the queue
  call itself can fail, so the user text promises an attempt: "After the
  restore BeamDocs will try to recognise the text again", not reprocessing.
  Out of scope: code, strings (the new `signature_local_private_note` text and
  the export screen land with the code slices; BK0 only describes them),
  schema, format.
  **BK0 written** 2026-11-07 on `codex/bk0-bdbak-data-set` (`d00f0af1` plus a
  rewrap commit), worker session, docs only, pushed without a PR: App Flow
  gains "Encrypted backup (.bdbak)" (kept today, added by BK, unknown
  provenance, never archived, export, restore; each point *current* or
  *target*), the folder-backup restore paragraph names its path, Security's
  "Backup And Restore Boundary" gains the DQ10 block with both version pairs,
  Development Rules the persisted-decision rule, Project Memory the DQ10
  entry. It reaches `main` with the BK0a PR (the branch is its base).
- **BK0a. Type provenance (schema 35).** A provenance marker for the document
  type; the OCR result write keeps a manual type. Migration 34 -> 35 with an
  exported schema and a test (Development Rules, D5). Acceptance: the
  migration keeps the current type and category and marks every row `AUTO`;
  after the first manual type change on schema 35 both fields stay consistent
  even when an OCR started earlier finishes later (the OCR write checks
  provenance when it writes, not when it starts). (The restore criterion moved
  to BK2: it needs the archive to carry the marker.)
  *Scope approved 2026-11-07 (after an external review checked on `main`
  `2281a2a9`), branch based on `codex/bk0-bdbak-data-set`, so the BK0 docs land
  with this PR.* Only a **manual type change** in Detail sets `USER`; Smart
  acceptance and post-scan review never change `typeSource` (post-scan OCR
  starts only after the review is saved, so `USER` there would freeze a
  pre-analysis value). Choosing the type already selected, with a matching
  category, stays a no-op without a write.

  | # | Change |
  |---|---|
  | 1 | `DocumentTypeSource { AUTO, USER }`, column `documents.typeSource TEXT NOT NULL DEFAULT 'AUTO'`, converter, following `DocumentNameSource` |
  | 2 | `MIGRATION_34_35`: `ADD COLUMN` with default `AUTO`, `analysisType`/`category` untouched; `35.json` exported; `ALL_MIGRATIONS` = 33→34, 34→35 |
  | 3 | A narrow DAO write for the manual change: `analysisType`, `category` and `typeSource = 'USER'` in one `UPDATE`. `changeDocumentType` stops sending issuer, date, confidence, fingerprint and suggested name from the screen model (a late screen write would restore stale OCR fields). `updateDocumentAnalysis` goes if nothing else calls it |
  | 4 | `USER` protected in all three writers, each inside its own `UPDATE`: `updateOcrSuccessWithAnalysis` (type and category kept, the rest written), `updateOcrStatus` (for `USER` no clearing of type and category on PENDING, PROCESSING, FAILED or NO_TEXT; the rest of the analysis clears as today; `AUTO` clears as today), `updateSmartMetadata` (category kept for `USER`, `suggestedName` as today) |
  | 5 | Tests: migration 34→35 on a populated v34 database and the 33→35 chain; `AUTO` overwritten and cleared as today; `USER` survives PROCESSING, success and failure of a re-run OCR (row read after each); a Smart write with the old category after a manual change; the reverse order (OCR, then manual change) keeps both the manual type and the fresh OCR fields. `DatabaseMigrationCoverageTest` derives its target from the schemas, so `35.json` plus the literal-35 migration test suffice |
  | 6 | Mutations: protection removed from each of the three writers (each fails a named test); the migration default `USER` (fails the migration test) |

  Out of scope: domain model and UI (the field leaves the data layer in BK2),
  backup. Device: `ADD COLUMN` only; emulator first; on A065 it runs at the
  next install, no uninstall, a fresh `.bdbak` before that install.

  **BK0 + BK0a merged** 2026-11-07 as #270 (`6f7bd934`, head `0508d427`), CI
  green, worker session on `codex/bk0a-type-provenance` (base: the BK0 docs
  branch). `Migration34To35` adds only `typeSource` (default `AUTO`); the new
  `updateManualDocumentType` is the only `USER` writer and `updateDocumentAnalysis`
  is gone; `updateOcrStatus`, `updateOcrSuccessWithAnalysis` and
  `updateSmartMetadata` keep a `USER` type inside their `UPDATE`; no full-row
  REPLACE write touches an existing document. `DocumentTypeSource` stays in the
  data layer until BK2. Verification: kotlin gate (3620 unit tests) and
  privacy gate green; `:data:documents` device 122/122 on `BeamDocs_D0`
  (`Migration34To35Test` 3, `DocumentTypeProvenanceDaoTest` 6); 4/4 mutations
  caught by named tests; emulator in-place 34 -> 35 with a manual type kept.
  App Flow and Security now mark BK0a as current. Not yet on A065.
- **BK1. Preserved archives.** Today the tests build archives in code
  (`RevisionArchiveFixtures`); no archive written by an older build is kept.
  BK1 adds synthetic `.bdbak` files from the current build (v3) and from
  v1/v2 where a build can still write them, plus the restore suite that every
  release runs. This also covers D4.
  *Scope approved 2026-11-07 (after an external review, each point checked on
  `main` `6f7bd934`).* D4 (#267) already keeps v1, early v2, late v2 and v3,
  and the `:data:backup` writer is unchanged since `bab47e8a`. What is left:
  no preserved archive carries a reminder or a pinned folder, nothing pins the
  defaults that restore forces on v1-v3 today (BK2 must keep them for v1-v3),
  and no release step runs the suite (CI skips Gradle on docs-only changes,
  `release-verify.yml` only builds `bundleRelease`, `codex_check -Mode release`
  runs no backup test).

  | # | Adds | Checked by |
  |---|---|---|
  | 1 | `v3-full-6f7bd934.bdbak`, written once by `main` `6f7bd934` the D4 way (throwaway JVM test in a temporary worktree, nothing committed from it): two folders (one pinned), a favourite document in a folder, a plain document, an edited document with a signature, a reminder with time, option and source; synthetic data only | - |
  | 2 | `sourceType`, both folders with `isPinned`, and the reminder fields handed to the write (the JVM recorder starts keeping reminders; today it drops them) | JVM `PreservedBdbakArchiveRestoreTest` |
  | 3 | For **every** preserved archive the Room rows after restore have `nameSource = USER`, `requiresSignature = false`, `sourceType = restore`, `typeSource = AUTO` (set in `DocumentsRepositoryImpl.saveRestoredDocumentsAtomically` and the entity default, invisible to the JVM test); for v3-full the reminder points at the right restored document | device `PreservedBdbakRestoreDeviceTest` on `BeamDocs_D0` |
  | 4 | Directory guard: the exact name sets of the directory, the README SHA table and the test registry are equal, and each file's real bytes hash to its README SHA. That a file came from the named commit stays a manual check, which the README says | JVM |
  | 5 | A `PreservedBdbak*` step in `codex_check.ps1 -Mode release`; one line in `docs/qa/release-qa-matrix.md` (Release Build Gate) naming it | script |
  | 6 | README: restore into Room v35, the new row. Development Rules, Backup And Restore Rules: a format or payload change adds a preserved archive written by the commit before it (not checkable automatically; said so) | - |

  Mutations, each caught by a named test: restore drops reminders; restore
  loses `isPinned`; restore writes a `nameSource` other than `USER` (removing
  the assignment proves nothing, the entity default is `USER`); a `.bdbak`
  without a README row; a wrong SHA in the README.
  Out of scope: production format code, `BDBAK_MIN_SUPPORTED_FORMAT_VERSION`,
  the schema, merge-as-new, `ci.yml`, `release-verify.yml`, A065; format v4,
  the newer-archive refusal and `typeSource` in the archive (BK2); the skip
  report (BK3). Verify: kotlin and privacy gates,
  `:data:backup:testDebugUnitTest`, the device test on `BeamDocs_D0`,
  `codex_check -Mode release` step run once.
  *Merged 2026-11-07 as #271 (`60f859a3`, head `9ae68335`, CI green).*
  `v3-full-6f7bd934.bdbak` (SHA-256 `7fb4e0fa...`), JVM `PreservedBdbak*` 8/8
  (restore 6, `PreservedBdbakDirectoryGuardTest` 2), device on `BeamDocs_D0`
  7/7 (Room defaults asserted for every archive), kotlin/privacy/full release
  gates green, 6/6 mutations caught (one beyond the plan: `isPinned` lost in
  the Room write; the `nameSource` mutation used `GENERATED`, the enum has no
  `AUTO`). **BK1 is complete**; BK2 next.
- **BK2. Payload extension.** Archive format v4 with a new workspace payload
  version carries the DQ10 fields; restore stops forcing `nameSource = USER`,
  `requiresSignature = false` and `sourceType = restore` when the archive has
  the value, and keeps the old behaviour for v1-v3. Format v4 rather than a
  payload-only bump: the v3 reader requires exactly workspace v2
  (`BdbakRestorePlan`), so a v3 archive with a newer payload would be refused
  as invalid instead of unsupported. Tests: v1-v3 preserved archives (D4)
  still restore; a reader refuses an archive newer than its maximum format
  (today's v3 reader given a v4 archive, the v4 reader given v5) with
  `UNSUPPORTED_VERSION` before any write; re-importing the same archive does
  not count learning observations twice; a manual type correction survives a
  restore and the OCR re-run after it (moved from BK0a).
  *Split approved 2026-11-07 (after an external review, each point checked on
  `main` `60f859a3`)* into three slices, merged separately:
  **BK2a** format v4 + payload v3 + group A; **BK2b** group B (learning
  data); **BK2c** group C (saved-signature opt-in, the export screen that
  states the scope, the new `signature_local_private_note` wording in 8
  locales). **Release boundary:** v4 ships only after BK2c; no release between
  BK2a and BK2c. Until then BK2b/BK2c extend payload v3 inside v4 (a reader
  from BK2a reads a later archive's group A and ignores nothing it needs; an
  archive from a BK2a build simply lacks B/C). If a release is needed earlier,
  BK2b/BK2c bump the format instead.

  **BK2a scope (approved):**

  | # | Adds | Facts on `60f859a3` |
  |---|---|---|
  | 1 | Writer: `BDBAK_FORMAT_VERSION = 4`, workspace payload v3. Every document record carries `nameSource`, `requiresSignature`, its original `sourceType`, and `manualType {analysisType, category}` only when `typeSource = USER` (present = USER, absent = AUTO) | AUTO values would be overwritten by the post-restore OCR anyway (`DocumentsDao` CASE guards) and analysis is excluded group D |
  | 2 | Export reads provenance: `DocumentTypeSource` moves to the domain model, `DocumentItem` gets `typeSource`, mappers both ways | `DocumentMappers` drops `typeSource`; `toEntity` would reset it to AUTO |
  | 3 | Reader: per-format payload mapping (v3 -> payload v2, v4 -> payload v3). For v4 every PDF needs exactly one complete workspace record: a missing record, a duplicate `ref`, a malformed record or an incomplete `manualType` is `Invalid` before any commit. The reader picks today's defaults for v1-v3 (`USER`, `false`, `restore`, `AUTO`); `RestoredDocumentWrite` gets the fields and `saveRestoredDocumentsAtomically` writes what it is given | Today `decode` uses `mapNotNull` (drops bad records), the planner accepts a PDF without a record, `associateBy` keeps the last duplicate; `BdbakRestorePlan` requires payload == 2 |
  | 4 | Tests: export -> restore -> OCR keeps the manual type and category (JVM + device); a v4 round trip incl. an `AUTO` document with an analysis result whose `analysisType`/`category` do NOT reach the payload; v4 reader given v5 -> `INVALID_ARCHIVE`, zero restored, commit never called (use-case level, permanent); the real pre-change reader (`60f859a3`, temporary worktree) given a v4 archive refuses before any write (one-off, result in the PR); the BK1 device test keeps the v1-v3 defaults | `toEncryptedRestoreError` maps `UNSUPPORTED_VERSION` to `INVALID_ARCHIVE`; refusal is tested only in the codec today |
  | 5 | Column inventory: reads the newest exported Room schema; every column of every table is classified as archived, restored locally (new ids, remapped refs, regenerated thumbnail), excluded D/E/F, local infrastructure (`artifact_registry`, `artifact_commit_journal`) or pending BK2b (the three learning tables). An unclassified table or column fails, also in schema 36 | promised in BK0 (Development Rules) |
  | 6 | Docs: App Flow and Security mark group A *current*; preserved-archive README unchanged (`v3-full-6f7bd934` is the archive before the change) | BK1 rule |

  Out of scope: groups B and C, folder backup restore (`RunAutoRestoreUseCase`),
  a "made by a newer app" message (new localization key; own slice if wanted),
  App Lock, schema changes. Privacy boundary: the new fields live only in the
  encrypted workspace entry, never in the plaintext manifest.
  *Verify:* kotlin and privacy gates, `:data:backup`, `:data:documents`,
  `:feature:settings` unit tests, device tests on `BeamDocs_D0`, named
  mutations.
  *BK2a merged 2026-11-12 as #272 (`5bc5e9ba`, head `250b1087`, CI green).*
  JVM `:data:backup` 163, `:data:documents` 336, `:feature:settings` 90;
  kotlin + privacy gates green; device `BeamDocs_D0` 8/8 (backup, incl. v4
  export -> restore -> OCR) and `:data:documents` 122/122; 9/9 mutations
  caught; the `60f859a3` reader given a v4 archive: `INVALID_ARCHIVE`, nothing
  restored, commit never called. `35.json` unchanged. Group A defaults live
  in `BdbakDocumentOrigin.V1_TO_V3_DEFAULTS`; `BdbakColumnInventoryTest`
  classifies all 10 tables. Found in review, moved to BK3: `sourceType`
  allow-list. **BK2a is complete**; BK2b next (scope first).

  **BK2b direction (scope comes separately):** counters of the same logical
  key merge with `max(local, archived)` (no schema change; a second import
  does not raise them); the acceptance test restores the same archive twice
  with folder remapping (the second import mints new local ids, folder ids
  live in `targetKey` and `ruleId`); export skips FOLDER rules whose folder no
  longer exists (pre-existing: deleting a folder leaves its rules, no FK).

  **BK2b scope (approved 2026-11-12, facts on `main` `5bc5e9ba`):**

  | # | Adds | Facts on `5bc5e9ba` |
  |---|---|---|
  | 1 | Payload v3 (inside format v4, no bump) gets an optional `learning` section: correction-memory rules, correction preferences, folder preferences. Folders travel as the positional `folderRef`, never as ids (a FOLDER rule's `targetKey` too); `ruleId` is not archived, restore rebuilds it. Absent section = empty (a BK2a archive); a present but malformed section, or an unknown `folderRef`, is `Invalid` before any write | rule unique key `(analysisType, normalizedIssuerKey, normalizedTitleKey, targetKind, targetKey)`; `ruleId` = those five joined with `\|` (`CorrectionMemoryRepositoryImpl.ruleId`) |
  | 2 | Export reads the three tables inside the snapshot transaction and skips FOLDER rules and `folder_preferences` whose folder no longer exists | `BackupSnapshotRepositoryImpl` has 7 deps: take the DAOs from the injected `database`; `folder_preferences` and the rules have no FK, `document_correction_preferences` has CASCADE |
  | 3 | Restore: `saveRestoredWorkspaceAtomically` takes `learning` and writes it in the same transaction, with the folder map `resolveFolderIds()` already returns there. A row whose folder did not resolve is skipped. The `ruleId` builder moves to one site shared with `CorrectionMemoryRepositoryImpl`. `RestoredWorkspaceIds` unchanged | `RestoredWorkspaceRepositoryImpl` 5 -> 6 deps (one writer); `CommitBdbakRestoreUseCase` stays at 6 |
  | 4 | **Merge contract:** a new row keeps the archived dates. When a row with the same logical key (after folder remapping) exists, `lastUsedAt` takes the later date, `createdAt` the earlier, and each counter separately the larger value (`max`, never a sum). `folder_preferences` has only `lastUsedAt`. Restoring is not a use of a rule or preference | 365-day window only filters the preferred folder (`getBestPreference`); 30-day pruning only touches rules with `positiveCount = 1 AND negativeCount > 0`. Keeping the dates leaves Smart Organization behaviour unchanged |
  | 5 | Tests: JVM codec round trip, strict refusal, a BK2a archive without the section. Device (`BeamDocs_D0`): the same archive restored twice into a populated library with a same-name folder gives counters equal to `max`; a FOLDER rule's `targetKey` and `ruleId` carry the local folder id; an orphaned FOLDER rule is not exported; fixed dates checked exactly after restore for a new row and for a collision in both directions (archive newer, local newer). Named mutations: sum instead of max; `ruleId` not remapped; orphan not skipped; absent section refused; `lastUsedAt` = restore time | — |
  | 6 | Column inventory: `PENDING_BK2B` columns become archived (id columns and `ruleId` restored locally); the `PENDING_BK2B` fate is removed | — |
  | 7 | Preserved archive: a v4 archive written by `5bc5e9ba` (group A, no learning section) joins the suite (BK1 rule). Docs: App Flow and Security mark group B *current* | — |

  Out of scope: group C, the `sourceType` allow-list (BK3), a format bump,
  schema changes, ranking and pruning logic, stale FOLDER rules in the live
  database (pre-existing; only skipped on export). Privacy boundary: issuer and
  title keys come from document content; they live only in the encrypted
  workspace entry, never in the manifest or in logs.
  *Verify:* kotlin and privacy gates, `:data:backup`, `:data:documents`,
  `:feature:settings` unit tests, device tests on `BeamDocs_D0` (incl. `:app`
  backup androidTest), named mutations.
  *BK2b merged 2026-11-12 as #273 (`d2a1f5e7`, head `7df74788`, CI green).*
  JVM `:data:backup` 177, `:data:documents` 342, `:feature:settings` 90;
  kotlin + privacy gates green; device `BeamDocs_D0` `:data:documents`
  123/123, `:app` backup 10/10; mutations m1-m6 caught (m6, added in review:
  the learning decoder accepts every string the database can hold, an empty
  one included, so an archive the export allowed is never refused on
  restore; folder refs stay checked by membership). `35.json` unchanged.
  Writer `RestoredLearningWriter`, merge `RestoredLearningMerge`, one
  `ruleId` site `CorrectionMemoryRuleId`; preserved archive `v4-5bc5e9ba`
  added. Aside (not this slice): a full `:app` androidTest run on the API 37
  emulator fails 42 UI navigation tests with `InputManager.getInstance`
  (Espresso), unchecked on `main`. **BK2b is complete**; BK2c next (scope
  first).

  **BK2c scope (approved 2026-11-12 after an external review, facts on `main`
  `d2a1f5e7`):**

  | # | Adds | Facts on `d2a1f5e7` |
  |---|---|---|
  | 1 | Payload v3 (inside format v4, no bump) gets an optional `savedSignature` (PNG bytes, base64) in the encrypted `workspace_metadata` entry; no separate archive entry. Absent = no signature (BK2a/BK2b archives) | a separate entry would show in the plaintext manifest (presence, size); `MAX_DOCUMENT_ENTRY_COUNT` leaves exactly one non-PDF slot, taken by the workspace entry |
  | 2 | **One validation path, before the commit:** field type, base64, size cap, dimensions and that the PNG decodes are checked while planning; any failure is `Invalid` before anything is reserved or written. After a successful commit the already-validated bytes go to the signature repository. The decoder sits behind an interface (JVM tests use a fake, the real `BitmapFactory` decoder is proven on device). Reader and writer share one cap constant, so restore accepts everything export can write | `BdbakRestorePlanner.plan` decodes the workspace from the staged file before the commit (`BdbakRestorePlan.kt:20`); staging is deleted in `CommitBdbakRestoreUseCase`'s `finally` |
  | 3 | **Workspace entry in memory:** the stager keeps the decrypted workspace entry in memory with an explicit size limit instead of a plaintext cache file; BK2a/BK2b archives still read. Export refuses (error, no archive) a workspace payload over that limit. No plaintext workspace or signature bytes stay on disk after success, failure or cancellation | today every decrypted entry is written as `entry_N.pdf` (`BdbakRestoreStager.kt:82`) and wiped with plain `delete()` (`RunEncryptedRestoreUseCase.wipe`); this already holds titles and learning rules |
  | 4 | Export: `EncryptedBackupRequest` gets `includeSavedSignature` (in memory only, like the password); the use case reads the signature through the repository. Opt-in given but the signature cannot be read: the archive is still written, documents `skipped` unchanged, the run is reported with issues through the **whole path** (use case result, worker output `Data`, coordinator, persisted last-run state `COMPLETED_WITH_ISSUES` with a new flag `encryptedLastSignatureSkipped`, message). PDFs and signature skipped together get their own message; no outcome hides another | the worker passes only `exported`, `skipped`, `error` (`EncryptedBackupWorker.kt:53`); the coordinator derives issues from `skipped` (`EncryptedBackupCoordinator.kt:143`); the last-run line would read "0 skipped" |
  | 5 | Export UI: the create dialog shows the scope note and an "Include saved signature" switch, visible only when a saved signature exists, off on every run, not remembered (a remembered choice would be a new preference, group E) | `EncryptedBackupPasswordDialog` 125 lines; `BackupSettingsViewModel` 278 lines, 3 deps |
  | 6 | Restore: written **only after a successful commit**, never inside or before it. A new `SavedSignatureRepository` method checks under the existing `files.locked` lock for **both** forms (`default_signature.enc` and the legacy `default_signature.png`): any local signature wins, also when its migration fails; otherwise staging + replace. `EncryptedRestoreResult` gets `NOT_IN_ARCHIVE / RESTORED / KEPT_LOCAL / FAILED`; a failed commit leaves the signature untouched. Message priority: error > failed documents > signature outcome > success | legacy plaintext file migrated only on read (`SignatureRepository.kt:69`); `CommitBdbakRestoreUseCase` at 6 deps, so the write goes to `RunEncryptedRestoreUseCase` (2 -> 3); fakes get explicit `unsupported()`; `RunEncryptedBackupUseCase` has 6 constructor params: check the limit, extract first if needed |
  | 7 | Strings in 8 locales (protected, approved): changed `signature_local_private_note` = "BeamDocs stores your reusable signature on this device. You can choose to include it when you create an encrypted backup."; changed `encrypted_restore_password_body` = "Enter the backup password. Restored documents are added as new copies, and BeamDocs will then try to recognise their text again."; new `encrypted_backup_scope_note` = "Included: documents, edits, folders, favourites, reminders and what BeamDocs learned from your sorting. Not included: recognised text, app settings and unfinished scans."; new `encrypted_backup_include_signature` = "Include saved signature"; new `encrypted_backup_finished_signature_skipped` = "Backup created, but the saved signature could not be included."; new `encrypted_backup_finished_pdfs_and_signature_skipped` = "Backup created, but some PDFs and the saved signature were skipped."; new `encrypted_backup_last_signature_skipped` = "The saved signature was not included." (a full sentence appended to the last-run line); new `encrypted_restore_signature_kept_local` = "Restore finished. Restored documents were added as new copies. The saved signature on this device was kept."; new `encrypted_restore_signature_failed` = "Restore finished, but the saved signature from the backup could not be restored." | `encrypted_backup_last_completed_with_issues` has a skipped-count placeholder |
  | 8 | Tests: JVM codec round trip, absent field, malformed field (bad base64, over cap, not a PNG) -> `Invalid`; a damaged PNG with a valid header -> `INVALID_ARCHIVE`, zero documents, also when the device has its own signature; a valid PNG whose write fails after the commit -> `FAILED`, restored count kept; only the legacy `.png` present -> kept, also when migration fails; opt-in + unreadable signature + all PDFs written -> valid archive, `skipped = 0`, `COMPLETED_WITH_ISSUES`, signature message (through worker and coordinator); switch off + a signed editable revision -> the document restores editable and no saved signature appears; staging empty after success, failure and cancellation. Device (`BeamDocs_D0`): opt-in export -> restore with no local signature (signature decodes) and with one (kept); real decoder refuses the damaged PNG. Named mutations: switch on by default; signature written before the commit; local overwritten; legacy `.png` ignored; field written without opt-in; malformed accepted; validation moved after the commit; signature skip reported as full success; workspace staged to disk. Screenshot QA of the dialog in PL/DE at 200% font scale (no TalkBack) | — |
  | 9 | Preserved archive: a v4 archive written by `d2a1f5e7` (group B learning, no signature) joins the suite (BK1 rule). Docs: App Flow and Security mark group C *current*, the restore promise about OCR moves into the restore dialog | — |

  Out of scope: the PDF folder copy (`RunAutoBackupUseCase`), a "made by a
  newer app" message, the `sourceType` allow-list (BK3), a format bump,
  remembering the switch, `backup_beamdocs_desc`. Privacy boundary: the PNG
  bytes never reach logs, `toString()`, WorkManager `Data` or a plaintext
  cache file; the manifest stays technical.
  *Verify:* kotlin and privacy gates, `:data:backup`, `:data:signatures`,
  `:feature:settings`, `:core:settings` unit tests, device tests on
  `BeamDocs_D0` (incl. `:app` backup androidTest), named mutations, dialog
  screenshots.
  *BK2c merged 2026-11-12 as #274 (`272fa353`, head `c83e45b8`, CI green).*
  JVM `:data:backup` 197, `:data:signatures` 35, `:feature:settings` 96;
  kotlin + privacy gates green on `ce3977ed`; device `BeamDocs_D0` `:app`
  backup 14/14, `:data:signatures` 19/19 (five restore branches incl. legacy
  `.png` with failed migration); mutations 11/12 caught. Not run: m1 (switch
  on by default) and the Compose dialog tests, because every Compose test
  fails on API 37 with `InputManager.getInstance` (Espresso 3.6.1, fixed by
  T5); the switch was checked off by default in the real app instead, and
  PL/DE dialog screenshots at 200 % font scale were taken outside the repo.
  Deviations accepted: `ImageDecoder` instead of `BitmapFactory` (it accepted
  a damaged PNG with a valid header); `loadSignatureBytes` decrypts in memory;
  `BdbakBackupPlanner` injected so `RunEncryptedBackupUseCase` stays at 6
  params; scrolling only in the create dialog. Found in review and fixed in
  the PR: `settings_signature_add_body` no longer promises the saved signature
  never leaves the device. All BK2c translations in 8 locales approved by
  Rafael. `35.json` unchanged. Preserved archive `v4-d2a1f5e7` added. Open:
  re-run m1 and the dialog tests once T5 lands. **BK2c is complete**; v4 may
  ship; BK3 next (scope first).
- **BK3. Failure safety.** Tests for wrong password, damage and an
  interrupted restore against a populated library, and for the skip report.
  Added 2026-11-12 (found reviewing BK2a #272): a v4 record's `sourceType` is
  accepted as any non-blank string; the reader refuses a value outside the
  known constants (`scan`, `import`, `restore`) as `Invalid` before any write,
  with a named test and mutation. Low risk (the archive is password
  authenticated and written by the app), cheap to close.

  **BK3 scope (approved 2026-11-12, checked on `main` `272fa353` with an
  external review).** Facts: stager tests already refuse a wrong password,
  tampered or truncated archives without a partial stage, but none asserts a
  populated library stays unchanged, none runs on real Room; the worker test
  checks `KEY_SKIPPED` only for 0 and `DataBackupRepository` reads it with
  default 0; `BdbakDocumentOriginJson.decode` accepts any non-blank
  `sourceType` while `BdbakDocumentOrigin.of` exports the Room value
  unchecked (history: only `scan`, `import`, `restore` ever written).
  `DocumentArtifactCommitter.commitRow` runs the library transaction in
  `NonCancellable`, so a cancellation inside it may end in a full write; a
  rollback after reservation retires the reserved refs through the journal,
  leaving new `DELETED` rows in `artifact_registry` (ADR-2: never resurrected).
  The validating `BdbakRestorePlanner` runs inside `CommitBdbakRestoreUseCase`.

  | # | Change | Checked by |
  |---|---|---|
  | 1 | The v4 `sourceType` set `{scan, import, restore}` lives once in `:domain:documents` next to `SOURCE_TYPE_*`. The reader refuses any other value as `Invalid`. Export replaces an unknown value with `restore` (a substitute used only in the archive; the Room row stays unchanged) | JVM: a local row `camera` -> export -> restore succeeds with `restore`, the source row still `camera`; an authenticated v4 archive holding `camera` -> `INVALID_ARCHIVE`, zero artifact reservations, zero library writes; the exact v4 set pinned by a test. Mutations: reader check removed; writer passes the unknown value through |
  | 2 | Skip report through the whole chain: worker -> `outputData` -> the production mapping in `DataBackupRepository` -> `EncryptedBackupResult.skipped = 2` (extract a small pure mapping if the inline one cannot be tested) | JVM. Mutation: the read side zeroes the counter. The existing coordinator test (`skippedCount = 1`, message) stays |
  | 3 | JVM shared "populated library" fixture (documents, folder, reminder, learning, saved signature): wrong password, damaged archive, truncated archive, cancellation during staging, cancellation forced deterministically after reservation and before the library transaction | fakes unchanged, no staging residue |
  | 4 | Device `BeamDocs_D0`, real Room and files. Wrong password, damaged archive, interrupted staging: all 10 tables and the files identical before and after. Cancellation after reservation (same hook as #3) | earlier rows and files identical; no new documents, no live refs, no open journal entries, no staging residue; new `DELETED` rows in `artifact_registry` allowed |
  | 5 | Docs. Development Rules (Backup And Restore): a new `sourceType` value needs a format bump; a new writer cannot repair an existing v4 archive that already holds a non-standard value (stated risk). App Flow: the limits of restoring into a damaged library. Process death: reserved artifacts are recovered by the journal; a separate process-death test stays outside BK3. Plan record | not checkable automatically (said so) |

  Out of scope: restore logic beyond #1, a process-death test,
  merge-as-new, a format bump, BK4, the T5 dialog re-runs, A065.
  Verify: kotlin and privacy gates, `:data:backup`, `:data:documents`,
  `:domain:documents`, `:feature:settings` unit tests, the device test on
  `BeamDocs_D0`, the named mutations.
  *BK3 merged 2026-11-12 as #275 (`96002df7`, head `ad7d151b`, CI green).*
  `BDBAK_V4_SOURCE_TYPES` in `DocumentItem.kt`; reader refuses others,
  export writes `restore` in their place. Skip count 2 proven through the
  real worker and `DataBackupRepository`'s read (WorkManager mocked, no
  extraction). JVM `PopulatedLibraryRestoreFailureTest` 8 tests
  (cancellation after reservation forced at the first artifact copy); device
  `BdbakRestoreFailureDeviceTest` 5 tests (library from `v3-full` + `v4` +
  signature, all 10 tables non-empty; interrupted staging via a named pipe;
  after reservation only new `DELETED` registry rows). JVM `:data:backup`
  208, `:data:documents` 342, `:domain:documents` 573, `:feature:settings`
  96; device backup package 19/19; kotlin, privacy and docs gates green
  (kotlin on `a71bad10`; `ad7d151b` only removes a trailing space, CI
  green); 4/4 mutations caught (one beyond the plan: a value added to the
  set). Noted, not changed: a damaged ciphertext reports `WRONG_PASSWORD`
  (AEAD cannot tell the two apart; message wording is a BK4 candidate); the
  "row keeps `camera`" assertion checks the test object, not the library
  row. **BK3 is complete**; BK4 next (scope first).
- **BK4. Device proof.** Export on one install, real uninstall (emulator, or
  a second device), restore, compare documents, metadata, edits and relations.

  **BK4 scope (approved 2026-11-13 after an external review, facts on `main`
  `2ada971e`).** Facts: `EncryptedBackupRestoreDeviceE2eTest` exports and
  restores inside one install; `PreservedBdbakRestoreDeviceTest` restores
  preserved archives and `BdbakRestoreFailureDeviceTest` uses them for failure
  cases. None proves a v4 restore after an uninstall or on another device.
  `BdbakDeviceRestoreWiring.database()` uses `Room.inMemoryDatabaseBuilder`,
  so an empty library after a start proves nothing. The document key is the
  Keystore alias `beamdocs_local_document_aes_v1`. `DocumentNameSource` is
  `GENERATED`, `USER`, `SMART_APPLIED`; a manual type writes
  `typeSource = USER` with `analysisType` and `category`. The archive carries
  the document `createdAt` and `pageCount`; a reminder has title, due date,
  time, option, source and its document. The D0 manual fallback (2026-10-30)
  covered v3 only. Image `android-34/aosp_atd/x86_64` is local.

  | # | Change | Checked by |
  |---|---|---|
  | 1 | Two-phase androidTest in `:app` `backup`, production use cases, real Keystore, a named on-disk Room database opened by both phases. Phase `export` seeds a full DQ10 library: all three `nameSource` values, `requiresSignature`, `sourceType` scan and import, a manual type (`typeSource = USER` with `analysisType` and `category`), an editable revision with an embedded signature, folders incl. a pinned one, a favourite, two reminders (one at the default time), group B (rules, correction and folder preferences), group C (saved signature, opt-in). The expected fingerprint is read from the seeded library before the export. Both phases run only with an explicit instrumentation argument | device |
  | 2 | Content fingerprint without ids, refs or paths: PDF SHA-256 (current and source), title, `createdAt`, page count, the group A fields, folder by name, favourite; reminders (title, date, time incl. null, option, source, linked document); revision elements; folders (name, pinned); learning (`targetKey` with the folder name, counters, dates). The saved signature and the embedded signature are checked separately, so losing one cannot hide behind the other. Named expected differences: ids and refs, OCR and analysis (D), thumbnails, preferences (E), drafts (F). A mismatch logs only the field name, never values | JVM test of the comparison |
  | 3 | Host script, fails closed. Every `adb` call is pinned to an explicit serial; before any uninstall the script checks the expected AVD name, not only "is an emulator". D0: export; alias present; `adb uninstall` and the package is gone; reinstall; alias absent before the first operation that could create the key; library empty; restore; compare. Each phase confirms that exactly the named test ran; a skip is a script error. Synthetic data only; archive and fingerprint stay in a temp folder | script test (AVD guard, pinned serial, skip = error) |
  | 4 | D1: a new AVD `BeamDocs_D1` (`android-34/aosp_atd/x86_64`) restores the same archive exported on D0 and matches the same fingerprint | device |
  | 5 | Mutations: restore forces `nameSource = USER`; export drops the learning section; restore loses the saved signature (the embedded one stays). "No uninstall" twice: (a) the normal script stops while the package still exists; (b) a separate restore-phase run on the same install fails on the existing alias | each caught for the expected reason |
  | 6 | Docs: the BK1 release-gate step gains the uninstall and second-device proof; the script goes into `docs/codex/COMMANDS.md`; plan record | not checkable automatically |

  Acceptance: one export on D0, two successful restores of the same archive
  (D0 after the uninstall, D1), both equal to one fingerprint taken before the
  export, the mutations caught for the expected reasons. Out of scope: BK4b
  (the "wrong password or damaged file" message, strings in 8 locales), the
  SAF/UI path (Compose tests wait for T5), A065, a format bump, restore logic.
  *Verify:* kotlin and privacy gates, `:data:backup` and `:app` unit tests,
  the script on `BeamDocs_D0` and `BeamDocs_D1`, the named mutations.
  *BK4 merged 2026-11-13 as #277 (`6bd48c64`, head `909f8c55`, CI green).*
  Two-phase `BdbakUninstallProofDeviceTest` on a named on-disk database,
  fingerprint `BdbakContentFingerprint` in `app/src/sharedTest` (JVM 8/8),
  `scripts/bdbak_uninstall_proof.sh` (script test 12/12 with a fake adb).
  D0 (`emulator-5554`, API 37): export, uninstall, package gone, reinstall,
  alias absent, restore equal to the fingerprint (94 fields). D1 (new
  `BeamDocs_D1`, `aosp_atd` API 34, `emulator-5558`): the same archive, equal.
  5/5 mutations caught for the expected reasons (production ones on
  `8a5771d1`; later review fixes touch only the fingerprint and the script,
  D0 and D1 re-run on the head). Kotlin gate green on the head; the privacy
  gate was not reported. Release step in `docs/qa/release-qa-matrix.md`,
  commands in `COMMANDS.md`. No production code. Not re-run on a device: the
  existing `EncryptedBackupRestoreDeviceE2eTest`, whose archive tree class
  moved to `FileProviderBackupDocumentTree` (compiled). Review: 4 fixed, 1
  skipped (duplicated backup use-case wiring in two tests), 1 rejected.
  **BK4 is complete**; phase BK done except BK4b (message wording, scope
  first).
- **BK4b. Damaged archive vs. wrong password.** Found in BK3: a damaged
  archive tells the user to check the password.

  **BK4b scope (approved 2026-11-13 after an external review, facts on `main`
  `6bd48c64`), variant B (detect and reword).** Facts: `BdbakRestoreStager`
  derives one key from the password and decrypts the entries in order; its
  `runCatching` (around line 74) wraps `head.aadFor(...)` and the whole
  `BdbakArchiveCipher.decrypt()` (`BdbakStreamingArchive.kt:30`,
  `Cipher.doFinal`), so it catches every throwable, `OutOfMemoryError`
  included; a bad GCM tag throws `AEADBadTagException`. The workspace entry
  stays in memory (around line 84), so `staged` can be empty after an entry
  already authenticated. `RunEncryptedRestoreUseCase.kt:177` maps a stage
  `DECRYPTION_FAILED` and a bare `formatError == DECRYPTION_FAILED` to
  `WRONG_PASSWORD`. `EncryptedRestoreError` is not persisted; it reaches only
  `EncryptedBackupCoordinator.kt:210`. `INVALID_ARCHIVE` also covers
  `UNSUPPORTED_VERSION`. BK3's damage tests flip a byte in the last entry and
  assert only `assertNotNull(error)`. The shared manifest is in the AAD, so a
  changed manifest can fail the first entry: that case stays ambiguous.

  | # | Change | Checked by |
  |---|---|---|
  | 1 | Stager: a new stage error `DAMAGED` only when (a) the failure is an `AEADBadTagException` from the decrypt and (b) an earlier entry, the workspace entry included, already authenticated under the same key. Every other case keeps today's behaviour (the first entry failing, a wrong password, any other exception) | JVM stager: wrong password -> `DECRYPTION_FAILED`; first entry damaged -> `DECRYPTION_FAILED`; a later PDF damaged -> `DAMAGED`; a valid workspace first and a damaged PDF second -> `DAMAGED`; a non-tag exception after a good entry -> not `DAMAGED`; no partial stage and no plaintext workspace left in every case |
  | 2 | New `EncryptedRestoreError.DAMAGED_ARCHIVE`. The use case maps `DAMAGED` to it, never to `WRONG_PASSWORD` (no `DECRYPTION_FAILED` format error on that result, or checked first). The coordinator gives it its own message. `INVALID_ARCHIVE` (incl. a newer format) and the truncated-file path (`PARSE_FAILED`) unchanged | JVM use case and coordinator, exact value up to the message resource. `PopulatedLibraryRestoreFailureTest` and the device `BdbakRestoreFailureDeviceTest` (byte flipped in the last entry) require exactly `DAMAGED_ARCHIVE` and still check the library is identical; the truncated test does not require this diagnosis |
  | 3 | Strings in 8 locales (protected, approved): changed `encrypted_restore_wrong_password` = "Could not unlock this backup. Check the password and try again. If the password is correct, the file may be damaged."; new `encrypted_restore_damaged_archive` = "This backup file is damaged and cannot be restored. The current library was not changed." (PL: "Nie udało się odblokować tego backupu. Sprawdź hasło i spróbuj ponownie. Jeśli hasło jest poprawne, plik może być uszkodzony." / "Ten plik backupu jest uszkodzony i nie można go przywrócić. Obecna biblioteka nie została zmieniona.") | Rafael approves the translations in the PR |
  | 4 | Mutations: the "earlier entry authenticated" condition removed; the condition inverted (a wrong password reported as damage); any exception accepted instead of `AEADBadTagException`; the workspace not counted as an authenticated entry; the coordinator maps `DAMAGED_ARCHIVE` to the generic message | each caught for the expected reason |
  | 5 | Docs: App Flow encrypted-backup subsection (both messages, when each appears, the first entry stays ambiguous), plan record | not checkable automatically |

  Out of scope: a format change (a password verifier would settle the first
  entry too), a "made by a newer app" message, narrowing the `runCatching`
  for other throwables such as OOM (they keep today's mapping; noted), the
  SAF/UI path, A065.
  *Verify:* kotlin and privacy gates, `:data:backup` and `:feature:settings`
  unit tests, `BdbakRestoreFailureDeviceTest` on `BeamDocs_D0`, the named
  mutations.
  *BK4b merged 2026-11-13 as #278 (`c9c867d0`, head `285f85c5`, CI green).*
  `bdbakDecryptFailureError` in `BdbakRestoreStager.kt` returns `DAMAGED`
  only for an `AEADBadTagException` after an authenticated entry (the
  workspace included); the `DAMAGED` result carries no `DECRYPTION_FAILED`
  format error and the use case checks it first. JVM stager 11/11,
  `PopulatedLibraryRestoreFailureTest` 9/9 (last entry damaged ->
  `DAMAGED_ARCHIVE`, first entry damaged -> `WRONG_PASSWORD`), coordinator
  12/12; device `BeamDocs_D0` backup package 21 passed, 2 skipped (the BK4
  phases); kotlin gate green on `cb6f99da`; 5/5 mutations. The ES damaged
  message changed in review to "copia de seguridad"; all 8 locales approved
  by Rafael. Not tested through the whole stager: a non-tag throwable after
  a good entry (covered at the function level, no injection point added).
  The privacy gate was not reported. Noted, not changed: the stager's
  `runCatching` still maps every throwable (OOM included) to
  `DECRYPTION_FAILED`. **BK4b is complete; phase BK is complete.**

*Verify:* the kotlin and privacy gates, `:data:backup:testDebugUnitTest`,
`:data:documents:testDebugUnitTest`, `:feature:settings:testDebugUnitTest`,
and BK4 on a device.

### Phase T: Toolchain (DQ5)

**T0. Compatibility matrix — done 2026-11-07** (read-only worker session; the
first table was checked 2026-10-24). Today on `main`: compileSdk 35, targetSdk
35, minSdk 29, JVM target 11, Gradle 8.13. Latest stable comes from Maven
metadata (Google Maven, Maven Central) and GitHub releases; requirements from
each published AAR (`aar-metadata.properties`: minimum compileSdk and AGP;
manifest minSdk) and, for Kotlin, from the `kotlin-stdlib` version in the POM
(a consumer reads metadata at most one minor ahead, so stdlib 2.4.x needs
Kotlin 2.3+). "nd" = not documented.

| Component | `main` | Latest stable (date) | Requires: Kotlin / AGP / compileSdk / minSdk | Lands in |
|---|---|---|---|---|
| Gradle | 8.13 | 9.9.0 (11-06) | KGP 2.4.2x tested up to Gradle 9.7.0 | T4, pinned to 9.6-9.7 |
| AGP | 8.13.2 | 9.5.1 (11-05) | Gradle 9.6, JDK 17, API up to 37; built-in Kotlin | T4, 9.3.x (see below) |
| Kotlin | 2.0.21 | 2.4.21 (10-08) | tested with AGP 8.5.2-**9.3.1**, Gradle 7.6.3-9.7.0 | T3 = 2.3.21, T4b = 2.4.21 |
| KSP | 2.0.21-1.0.28 (KSP1) | 2.3.13 (10-30) | nd | T1 (KSP2 flag), T3 = 2.3.14 |
| Hilt / Dagger | 2.52 | 2.60.1 (07-06) | 2.60: Kotlin 2.2+, Gradle plugin needs AGP 9 (2.59+), minSdk 23 | T1 = 2.57.2 (stdlib 2.1.21), T3 = 2.58, T4 = 2.60.1 |
| Room | 2.6.1 | 2.8.5 (09-09) | Kotlin 2.0 language, KSP2 recommended / 8.1.1 / 34 / 23; throws for suspending queries after `close()`. Room 3 (`androidx.room3`) is a separate KMP line | T1 |
| androidx.hilt navigation-compose | 1.2.0 | 1.4.0 (07-01) | 2.2.20 / **9.1.0 / 37** / 23 | T5, after T6a |
| androidx.hilt work | 1.2.0 | 1.4.0 (07-01) | 2.2.20 / 8.1.1 / 34 / 23 | T5 |
| Lifecycle | 2.8.7 | 2.11.0 (06-17) | 2.1.20 / 8.1.1 / 34 / 23 | T5 |
| Navigation compose | 2.8.5 | 2.10.2 (09-23) | 2.1.20 / **9.1.0 / 37** / 24; routes must not change | T5, after T6a |
| Activity compose | 1.9.3 | 1.13.0 (03-11) | 2.1.20 / 8.9.1 / **36** / 23 | T5, after T6a |
| Core | 1.15.0 | 1.19.1 (09-23) | 2.1.20 / **9.1.0 / 37** / 23 | T5, after T6a |
| Core splashscreen | 1.0.1 | 1.2.0 (2025-11-05) | 2.0.21 / 8.6.0 / 35 / 21 | T5 (fits today) |
| AppCompat | 1.7.0 | 1.8.0 (08-12) | 2.1.20 / 8.1.1 / 34 / 23 | T5 |
| DataStore | 1.1.1 | 1.3.0 (10-21) | 2.2.20 / 8.1.1 / 34 / 24 | T5 |
| WorkManager | 2.9.1 | 2.12.0 (09-23) | 2.1.20 / 8.6.0 / 35 / 24 | T5 |
| Benchmark / baseline profile | 1.3.4 | 1.5.0 (09-09) | 2.1.20 / 8.1.1 / 34 / 24; plugin support for AGP 9 nd | T5 (plugin with T4) |
| ProfileInstaller | 1.4.1 | 1.4.1 | current | — |
| Compose BOM | 2026.06.01 (ui 1.11.4, m3 1.4.0) | 2026.09.00 (ui 1.12.1, m3 1.4.0) | ui: 2.1.20 / **9.1.0 / 37** / 23 | T5, after T6a |
| kotlinx-coroutines | 1.9.0 | 1.11.0 (05-08) | Kotlin 2.1+ | T3 |
| kotlinx-serialization-json | 1.7.3 | 1.12.0 (10-19) | Kotlin 2.3+ (1.11.0: 2.2+) | T3 = 1.11.0, T4b = 1.13.0 |
| Coil | 2.7.0 (`io.coil-kt`, last 2.x) | 3.6.3 (09-18, `io.coil-kt.coil3`) | Kotlin 2.3+ / — / 37 / 23; package rename | T5c |
| Timber | 5.0.1 | 5.0.1 | current | — |
| ML Kit document scanner | 16.0.0-beta1 | 16.0.0 stable (2025-09-29) | minSdk 23 | T5 (fits today) |
| ML Kit language-id / text-recognition | 17.0.6 / 16.0.1 | same | current | — |
| LiteRT | 1.4.2 | 2.3.2 (10-26) | minSdk 24; `InterpreterApi` now in `litert-api` (transitive); pulls `ai-delivery 0.1.1-alpha01` | after T3, own decision (alpha dependency) |
| pdfbox-android | 2.0.27.0 | 2.0.27.0 (2023) | current; no advisory for it or upstream pdfbox 2.0.25+ | — |
| JUnit 4 | 4.13.2 | 4.13.2 | current | — |
| AndroidX Test (ext.junit / runner / Espresso / UiAutomator) | 1.2.1 / 1.6.2 / 3.6.1 / 2.3.0 | 1.3.0 / 1.7.0 / 3.7.0 / 2.4.1 | minSdk 21-23 | T5, test family |
| Mockito / mockito-kotlin | 5.11.0 / 5.3.1 | 5.24.0 / 6.4.0 (09-23) | mockito-kotlin 6 is a major | T5, test family |

**Order constraints from T0:**
- Five libraries (core 1.19, navigation-compose 2.10, androidx.hilt
  navigation-compose 1.4, Compose BOM 2026.09, Coil 3) need compileSdk 37 and
  AGP 9.1+; activity 1.13 needs compileSdk 36. They cannot land in T5 while
  compileSdk stays 35, so compileSdk moves into its own step T6a right after
  T4, and T5 follows it. targetSdk stays the protected T6.
- Kotlin 2.4.20-2.4.21 is tested only up to AGP 9.3.1 and Gradle 9.7.0. T4
  therefore takes AGP 9.3.x and Gradle 9.6-9.7, and moves to AGP 9.4+ once a
  Kotlin release lists it (re-check at T4 start).
- serialization 1.12 and Coil 3 need Kotlin 2.3+ (after T3); Hilt 2.60 needs
  Kotlin 2.2+ and AGP 9 (T4). Hilt 2.57.2 stays the right bridge for T1.
- `kotlinOptions {}` (`app/build.gradle.kts`, `benchmark/build.gradle.kts`)
  becomes `compilerOptions` in T3; that Kotlin 2.2 turns it into an error is
  not confirmed on an official page, so T3 verifies it on the build. The
  `kotlin-android` plugin (app, benchmark, `AndroidLibraryConventionPlugin`,
  root `build.gradle.kts`) goes in T4.
- coroutines 1.11 tightens `kotlinx-coroutines-test` deprecations; `main` uses
  none of the affected APIs. No security advisory for any catalog library.

**T1. Room 2.6.1 → 2.8.5 — done 2026-11-14** (#281, `286df972`). This is
the smallest bump Room 2.8.5 allows, and it does not compile on KSP1: the
processor fails with an `AbstractMethodError` in kotlinx-serialization. So
the slice also sets `ksp.useKSP2=true`, which Room recommends for Kotlin 2.
With KSP2, Hilt 2.52 fails in `:app` (`Expected @HiltAndroidApp to have a
value`), so the slice raises Hilt to 2.57.2, the newest release that does not
need AGP 9. Restarted from `main` `d4da8022` (the paused pre-phase-D attempt
was dropped); diff is two catalog lines and one property, no hand-written
Kotlin, schema or test change. From Room 2.7 KSP generates Kotlin, so the
generated DAO code changed.
*Result:* kotlin and release gates green (R8 also forced without cache);
`:data:documents` connected 123/123 on `BeamDocs_D0`, including the
cancellation tests (deletion 3/3, artifact commit 2/2, OCR write 2/2, stable
over 3 reruns, assertions unedited) and migrations (`Migration34To35Test` 3/3,
`AppDatabaseMigrationTest` 9/9); upgrade from the `main` build to the T1 build
on `BeamDocs_D0`: same `scanner_db` identity hash, no Hilt/Room errors, all 7
`@HiltWorker` factories generated, `ArtifactMaterializationWorker` SUCCESS.
Independent QA: PASS. Nothing on A065. The only production `Room` builder is
never closed, so "queries after `close()`" can only reach androidTest teardown.
*Accepted deviation:* `33/34/35.json` are unchanged, but a regenerated
`35.json` is shorter (Room 2.7+ omits default fields such as `"notNull":
false` and empty `foreignKeys`); identity hash and SQL are equal. Room does not
rewrite a semantically equal file, so the first new export (`36.json`) will
show the shorter format. Transitive moves: `androidx.sqlite` 2.4.0 → 2.6.2,
`annotation-experimental` 1.4.1 → 1.5.0, `kotlin-stdlib` 2.1.20 → 2.1.21.
*Risks carried to T3:* KSP2 on KSP 1.0.28 is a preview mode; its incremental
behaviour over a long dev loop is untested. The release build was built, not
run on a device.

**T2. One JDK — done 2026-11-14** (#283, `d4c96b0d`). Local builds and
tests now run on JDK 17, the same as CI, which removes the JDK 17 vs 21
locale-test divergence. Scope changed at approval after an external review:
toolchain and bytecode target are separate settings, so the **target stays
11** (the planned `jvmTarget` 11 → 17 is dropped: it adds nothing on Android,
where D8 rewrites the bytecode; revisit only if AGP 9 in T4 requires it). The
slice sets `jvmToolchain(17)` in `BuildLogic.kt` (both conventions) and in
`app`/`benchmark`, and adds `gradle/gradle-daemon-jvm.properties`
(`toolchainVersion=17`, no download URLs), so the Gradle daemon, the Kotlin
compiler, KSP and `build-logic` also run on 17. No foojay resolver: a local
Temurin 17 is required (`COMMANDS.md` → JDK); `gradlew.bat` still starts its
thin client on any JDK from `JAVA_HOME`/`PATH`. Android Studio stays on its
JBR.
*Result:* `javaToolchains` detects Temurin 17.0.21; `--version` shows the
daemon JVM from the criteria file; an uncached `--info --rerun-tasks` run of
`:domain:signatures:test` and `:feature:settings:testDebugUnitTest` launched
the test executors from the JDK 17 `java.exe`, `DateStampFormatTest` 5/5;
`javap` major version 55 (`:core:common`, `:app`); kotlin and release gates
green, `:benchmark:assemble` green; CI and a manual `release-verify` run
(43632740442) green on head `e142478b`; install and launch smoke on
`BeamDocs_D0` (alive after 12 s, no FATAL). Light tier: no QA agent, no
mutations. The worker skipped `/code-review`; the coordinator read the
33-line diff instead (no findings).

**T3. Kotlin 2.3.21 + KSP 2.3.14 + Hilt 2.58 — done 2026-11-15** (#285,
`25c17bf6`). The planned Kotlin 2.4 was cut to 2.3 at approval after an
external review: AGP 8.13.2 ships R8 8.13.19, which the Android Kotlin support
table lists for Kotlin 2.3, while Kotlin 2.4 needs R8 9.1.29 (AGP 9.1+); Hilt
2.57.2 bundles `kotlin-metadata-jvm` 2.1.21 (reads metadata up to 2.2), 2.58
bundles 2.2.20 (up to 2.3) and is the last Hilt Gradle plugin without AGP 9;
KSP 2.3.13 has a parallel-execution regression (#3286) fixed in 2.3.14;
serialization 1.12.0/1.13.0 are built with Kotlin 2.4.10, so they wait.
Coroutines 1.11.0, serialization 1.11.0, `kotlinOptions` -> `compilerOptions`
(target 11), `ksp.useKSP2` removed (KSP 2.3 is KSP2 only).
Approved extras: `@OptIn(K1Deprecation)` on the test PSI parser's
`psiFactory`; `arrayOf<Any>` in `PostScanImportSheetInstrumentedTest`
(Kotlin 2.3 rejects the inferred intersection type); unused
`compileOnly(ksp.gradle.plugin)` removed from `build-logic` (kotlin-dsl on
Gradle 8.13 cannot read 2.3 metadata); lint `LaunchDuringComposition`
disabled in `:app` **until T5**, because activity-compose's `lint.jar` shades
its own metadata reader (1.9.3 reads up to 2.1, 1.10.1, the last for
compileSdk 35, up to 2.2). Serialization 1.8+ rejects non-numeric content in
`intOrNull`/`longOrNull`/`floatOrNull` that 1.7.3 truncated (`"12:34"` -> 12);
accepted as fail-closed (valid archives and OCR layouts are byte-identical).
*Result:* kotlin, ui and release gates green, CI green on head `b7aa94c2`;
`:app` tests 362/362 identical base vs head (architecture 80/80), a throwaway
violation turned the PSI gate red at its file:line; Compose compiler reports:
restartable/skippable counts unchanged in 9 modules (only
`DocumentTransitionCoordinator` stable -> unstable, callers still skippable);
composition trace on `BeamDocs_D0` (3 synthetic PDFs, Home -> open and Detail
entry, base vs head): no composition increase. Independent QA PASS 10/10
(upgrade over existing data, OCR, backup round trip, `:data:documents` 19/19,
minified release). Not covered: list fling prefetch with a full screen, true
cold start (tracing-perfetto 1.0.1 crashes on COLD), Compose UI instrumented
tests on API 37 (Espresso 3.6 `InputManager.getInstance`, also on base; T5).
*Follow-ups:* `launch(NonCancellable)` deprecation
(`PostScanReviewSessionViewModel.kt:310`), annotation default-target
warnings, stale Kotlin 2.0.21 mentions (LiteRT catalog comment,
`BeamDocs_Project_Memory.md` LiteRT note).

**T4 and T4b re-scoped 2026-11-16** (Rafael's "Ruszaj" after a pasted review).
After T3 settled on Kotlin 2.3.21, the old T4 (AGP 9.3 on Kotlin 2.3) fell
outside every published range: KGP 2.3.20-2.3.21 is listed for Gradle up to
9.3.0 and AGP up to 9.0.0 (kotlinlang.org table), the Android Kotlin-support
table lists Kotlin 2.3 for AGP 8.2.2-8.13 only, and R8 9.x before 9.0.28 does
not support Kotlin 2.3. AGP 9.3 needs Gradle 9.5+. Kotlin 2.4 needs R8 9.1.29
(AGP 9.1+). So the structural migration (AGP 9, built-in Kotlin) goes first on
the Kotlin it was built with, and the compiler moves together with AGP 9.3 in
T4b. Patch versions above a table's literal maximum are a deliberate choice,
proven by the slice's own checks, not by the table.

**T4. Gradle 9.3.1 + AGP 9.0.x (newest patch) + Hilt 2.60.1 + Benchmark
1.5.0 + built-in Kotlin; Kotlin stays 2.3.21.** Drop `kotlin-android`
(catalog, root build, `app`, `benchmark`, `AndroidLibraryConventionPlugin`,
`BuildLogic.configureKotlinAndroid`). Benchmark 1.5.0 is the first release
whose baseline-profile plugin no longer needs `newDsl=false` on AGP 9 (the
library and the plugin share `version.ref`). Keep
`android.onlyEnableUnitTestForTheTestedBuildType=false`, so
`testReleaseUnitTest` keeps running `app/src/test` against the release variant
(release `DocumentTypeModelBindingModule`); `ReleaseBillingBoundaryTest` itself
runs through `testDebugUnitTest`. Accept the other AGP 9.0 defaults (no
`resValue`, unique namespaces, keep rules with `{ *; }`, no own consumer
rules, explicit `targetSdk`), proven by the checks below.
*Verify:* resolved versions reported (AGP, KGP, Kotlin compiler, Compose
compiler plugin, KSP, R8; stop if R8 < 9.0.28), and the composition trace is
skipped only if the compiler is unchanged; full kotlin gate; explicit
`:app:testReleaseUnitTest` with test counts on `main` and on T4; release gate
(`lintRelease`, `bundleRelease`); `releaseCompileClasspath` and
`releaseRuntimeClasspath` diffs plus version mismatches between them; merged
R8 configuration diff (temporary `-printconfiguration`, library rules
included); baseline profile generated on `BeamDocs_D0` (not committed);
`:data:documents` connected on `BeamDocs_D0`; on `BeamDocs_D0`, upgrade from
the `main` build without uninstalling, same signing key, then the data check
(document count, open an existing PDF, the saved signature, search existing
OCR text, folders, settings; the Room identity hash is one part of it) and, on
the minified release, PDF import and save, signing and OCR.
*Result:* merged 2026-11-16 as #287 (`db1f4b54`, head `a9186f83`, base
`63f2377f`, CI green). AGP 9.0.1, Gradle 9.3.1, KGP and compiler 2.3.21, KSP
2.3.14, R8 9.0.32. Two approved additions: `ColdStartBenchmark.kt` moved to
the Benchmark 1.5 `TraceProcessor` API (4 lines), and
`android.r8.strictFullModeForKeepRules=false`. Independent QA found that strict
full mode drops the no-arg constructor that WorkManager 2.9.1's InputMerger
rule relied on, so every work request failed in a minified build (import, OCR);
the merged rule text was identical, only a device run showed it. Revisit the
opt-out after the WorkManager bump in T5 and before AGP 10. Built-in Kotlin
needs `kotlin.directories` for `src/sharedTest/java`. Accepted:
`useConstraints=false` lets `:app` compile against lower versions than it ships
(runtime unchanged). Baseline profile generation on `BeamDocs_D0` passed on the
third run (low-memory kills; `main` with 1.3.4 fails there on API 37).
*Follow-ups:* explicit KGP pin, wrapper `distributionSha256Sum` and CI wrapper
validation, the DETAIL_ENTRY plan's 1.3.4 profile fingerprint, the stale LiteRT
Kotlin 2.0.21 comment.

**T4b. Kotlin 2.4.21 + AGP 9.3.x (at least 9.3.2) + Gradle 9.6-9.7 +
serialization 1.13.0**, after T4. No structural changes are planned; any
incompatibility found sends the scope back for review. Pin the exact versions
before the start (AGP 9.3.2 fixes a lint crash on JDK 17, issue 522845800;
Kotlin 2.4.21 is listed up to AGP 9.3.1 and Gradle 9.7.0). Hilt is already
2.60.1 from T4, the first release that reads Kotlin 2.4 metadata (#5190).
Risks carried from T3: the test PSI parser uses the K1 `KotlinCoreEnvironment`
(opt-in today, may be removed later); other AndroidX `lint.jar` files may shade
old metadata readers too, so grep lint output for "maximum supported version";
`LaunchDuringComposition` stays off until T5. AGP 9.1+ repackages R8 output to
the unnamed package by default, and AGP 9.3 ties resource shrinking to
optimization: check both against the release build.
*Verify:* kotlin, ui and release gates; the JSON fixtures stay byte-identical;
the composition-traced check (the compiler changes).
*Scope pinned 2026-11-16* (Rafael's "Ruszaj" after a pasted review): Kotlin
2.4.21 (KGP, compiler, Compose plugin, `kotlin-compiler-embeddable`), AGP
9.3.3, Gradle 9.7.1, serialization 1.13.0; KSP 2.3.14, Hilt 2.60.1, Room
2.8.5 and coroutines 1.11.0 unchanged; the stale Hilt and LiteRT catalog
comments fixed; no change under `src/`; the T4 opt-outs stay. 9.3.3 and 9.7.1
are patches above the KGP table's literal maximum (9.3.1, 9.7.0), chosen on
purpose and proven by the checks. `KotlinCoreEnvironment`, `K1Deprecation` and
`KtPsiFactory` are still in `kotlin-compiler-embeddable` 2.4.21; no
`StrongSkipping`/`IntrinsicRemember` flags are set. Order: frozen `db1f4b54`
artifacts first, then resolved versions, KSP/Room/Hilt/PSI, lint, and the
emulator last. Stop on: R8 < 9.1.29, an actual KSP/Room/Hilt/PSI
incompatibility, the strict opt-out no longer honoured, any new suppression,
keep rule or opt-out, any `src/` change, any regression against a criterion.
*Criteria:* resolved versions; kotlin gate; explicit `:app:testReleaseUnitTest`
and test IDs with status (passed/failed/skipped) equal to `main`, reports kept
before filtered reruns; PSI gate non-vacuous by a temporary violation reverted
with `git checkout` (never committed); deterministic JSON of fixed data equal
to `main`, `BdbakArchiveCodecTest`, `BdbakRestoreStagerTest`,
`PopulatedLibraryRestoreFailureTest` and the preserved-archive tests green;
release gate, lint output without "maximum supported version"; final DEX keeps
the `<init>()` the keep rules need (InputMergers and the T4 list) and
`mapping.txt` keeps WorkManager worker and InputMerger names; work enqueued on a
minified `main` build and left pending runs after the upgrade to T4b, same
work ID, same signer and applicationId; composition trace per the T3 protocol
(`tmp/t3-trace/NOTES.md`: `nonMinifiedRelease`, 3 synthetic PDFs,
`DocumentOpenBenchmark` WARM x3, `DetailEntryWarmBenchmark` blockA x5, slices
per composable, fail if any composable's head minimum exceeds the base
maximum) plus Compose compiler restartable/skippable counts; `am kill-all`
applied equally to base and head; baseline profile on `BeamDocs_D0`;
`:data:documents` connected; independent QA of the upgrade with data, the
minified import, OCR, signing and a `.bdbak` round trip including an archive
made on `main`.
*Approved exception 2026-11-16:* `kotlin-compiler-embeddable` 2.4.21 adds three
ERROR-level opt-in markers to the calls the test PSI parser makes
(`CompilerConfiguration.Internals`, `MessageCollectorAccess`,
`CoreEnvironmentDeprecation`). They are added to the existing local `@OptIn`
in the test-only `KotlinSourceAnalyzer.kt` (a property setter for the message
collector only if the API needs it); no global flags, suppressions or weaker
rules, no production change. Proof: full kotlin gate, and a named rule reports
a temporary violation and passes again after it is reverted.
*Widened (A+) the same day:* the three markers compile, but
`KotlinCoreEnvironment.createForProduction` 2.4.21 throws "Extensions storage
is not registered" at runtime, so every analyzer-based test failed. The same
test file therefore also registers an empty
`CompilerPluginRegistrar.ExtensionStorage()` (one import, two lines) under a
fourth marker, `ExperimentalCompilerApi`, plus a comment pointing to TK1. The
architecture gates now depend on an experimental compiler API as well; TK1
covers it.
*Result:* merged 2026-11-16 as #288 (`90860e6d`, head `5b0b9bd2`, base
`db1f4b54`, CI green). AGP 9.3.3, Gradle 9.7.1, Kotlin 2.4.21, KSP 2.3.14,
R8 9.3.28, serialization 1.13.0; the A+ test-only change is the only one under
`src/`. Test IDs 5783 = 5783, all passed; PSI gate proven red and green
(`SuspendCatchAllCancellationTest`); JSON bytes and exception classes equal;
final DEX keeps the seven `<init>()`, worker and InputMerger names unchanged;
renamed classes in the unnamed package 1113 -> 8583. Independent QA PASS on
`BeamDocs_D0`: reminder work enqueued on minified `main` ran after the upgrade
under the same work ID; data kept on debug and minified upgrades (same Room
hash); minified import, OCR, signing; `.bdbak` from `main` and from T4b
restored. Composition trace PASS (T3 rule held; ties at most), on the existing
50-document D0 library instead of `pm clear`. Findings: serialization 1.13
rejects JSON nested about 600 levels deep that 1.11 parsed (the OCR-layout
caller uses `runCatching`, archive parsers return null on both; no user
effect); the Kotlin 2.4 Compose compiler moves 91 classes and 282 parameters
in 58 composables to runtime stability checks, restartable/skippable flags
unchanged, no composition increase. With `am force-stop` before an upgrade on
API 37, `ReminderRescheduleReceiver` re-enqueues reminders under new IDs
(platform plus existing behaviour, also on `main`).
*Follow-ups:* `gradlew.bat` 9.7.1 falls through after "Java not found"
(generated upstream); D0 holds about 50 of the 60 Free documents.

**TK1. Successor to `KotlinCoreEnvironment` for the test PSI parser.** Before
the next Kotlin update after T4b, find and verify what replaces the
`KotlinCoreEnvironment` API that Kotlin 2.4.21 marks for rework, and of the experimental `CompilerPluginRegistrar.ExtensionStorage` it now requires (the
architecture gates in `app/src/test/.../architecture` depend on it). Research
and a verified choice; the solution is not decided yet.
*Decided 2026-11-22* (Rafael, variant B after a pasted review): Kotlin 2.4.21 names no successor (`CoreEnvironmentDeprecation` says only "planned to be reworked"); the parser moves one layer down to the unmarked IntelliJ core environment. The UTF-8 BOM normalization is a separate PR.
*Result:* merged 2026-11-22 as #312 (`18b1bfc3`, head `129ee0c3`, base `4ead93e3`, CI green). `KotlinSourceAnalyzer.psiFactory` = `IdeaStandaloneExecutionSetup.doSetup()` (required: without it the environment cannot find a home path) + `KotlinCoreApplicationEnvironment` (`.kt` file type, `KotlinParserDefinition`) + `KotlinCoreProjectEnvironment` + `KtPsiFactory`; all five opt-ins, `CompilerConfiguration` and `ExtensionStorage` gone; only that file changed. Evidence: compiles without opt-ins, `KotlinSourceAnalyzerTest` alone in a fresh JVM 25/25; `DebugUtil.psiToString` dumps of 1538 files at `4ead93e3` through the real `parse()`, same file list, sha256 equal excluding the analyzer itself, the same 2 BOM files with 14/12 error elements; kotlin gate on base and head, test IDs 6008 = 6008; `WallClockOwnershipTest` red on a seeded `System.currentTimeMillis()`, green after the revert. `/code-review medium` once, 3 findings rejected with reasons. Not checked: Kotlin 2.5.0-RC (information for the 2027-01 dependency day only). No stability guarantee exists for any `kotlin-compiler-embeddable` API; this path only removes the opt-in markers. One Sonnet worker, 47 tool uses, ~109k tokens.
*Follow-up:* two `androidTest` files start with a UTF-8 BOM, so `parse()`/`analyze()` lose their `package` and declarations; `DatabaseMigrationCoverageTest` parses `androidTest` through the analyzer. Small PR: strip U+FEFF in both inputs, one test covering both.
*Follow-up result:* merged 2026-11-22 as #313 (`e4ae9d8e`, head `174c6be0`, base `18b1bfc3`, CI green): one private `normalize()` (one leading U+FEFF dropped, CRLF/CR to LF) used by `parse()` and `analyze()`; tests `leadingBomAndCrlfAreNormalizedByBothEntryPoints`, `bomAwayFromTheStartIsKept`. The two BOM files: 14/12 error elements -> 0/0 with their packages; strip removed -> BOM test red; kotlin gate green, test IDs 6012 = 6008 + 4. Limit: the `analyze()` model has no BOM-sensitive field, so that half proves the shared path only. `/code-review medium`: `SuspendCatchAllScanner.sitesIn` counts lines in its own normalized text, so after this change a site at column 0 of a BOM file is reported one line early (no BOM file in main/release) -> own PR (lines from `file.text`, test with BOM and `runCatching` at a line start).
*Scanner result:* merged 2026-11-22 as #314 (`197c7425`, head `4be81506`, base `e4ae9d8e`, CI green): `SuspendCatchAllScanner.sitesIn` passes the raw source to `parse()` and counts lines in `file.text`; test `lineNumbersHoldForABomPrefixedCrlfSourceWhenASiteStartsAtColumnZero` red on the old computation (expected 2, was 1); `SuspendCatchAllCancellationTest` 7/7; kotlin gate green, test IDs 6014 = 6012 + 2 (recounted by the coordinator). `/code-review medium`: 0 bugs, 1 nit rejected. Other scanners with their own normalization not searched.

**T6a. compileSdk 37 only.** Right after T4, before T5, because five T5
libraries need compileSdk 37 and AGP 9.1+ (T0). compileSdk only: targetSdk
and every behaviour change stay in T6.
*Verify:* the kotlin and release gates; no `targetSdk` change in the diff.
*Scope pinned 2026-11-16* (Rafael's "Ruszaj" after a pasted review; Light
tier, no QA agent, self-review): `compileSdk` 35 -> 37 in `app`, `benchmark`
and `AndroidLibraryConventionPlugin`; no change to app, library or test
sources, the convention plugin's `compileSdk` assignment being the only
`build-logic` edit; `targetSdk`/`testOptions.targetSdk` stay 35. Runtime
behaviour is an assumption to verify: a newer compile SDK can bind calls to
newer APIs (as `List.removeFirst()` did at 35), caught by lint `NewApi` and a
smoke run. *Criteria:* kotlin and release gates; `:app:assembleRelease`,
`:app:assembleDebug`, `:core:storage:assembleDebugAndroidTest` and the
`:benchmark` APK all show target 35 and compile 37; lint of the app (debug and
release) and of every Android module on the convention compared issue by issue
with `90860e6d` on the same JDK and toolchain, no baseline update or
suppression; smoke on `BeamDocs_D0` (install without uninstall, launch, import
picker). Stop on any source change, new lint error, new suppression or opt-out,
or a `targetSdk` change. An SDK or licence problem in CI is reported as an
environment issue, not fixed inside the slice.
*Result:* merged 2026-11-16 as #289 (`1a84b0d9`, head `6d7ca5fa`, base
`90860e6d`, CI green). Three `compileSdk` lines; `android-37.0` resolved
without a DSL change. Kotlin and release gates green; the four APKs show
compile 37 and target 35; lint of 26 reports compared issue by issue: none
added, 3 warnings gone (the "newer compileSdk" notices and a lint-cache
difference). Smoke on `BeamDocs_D0` clean. Found outside the slice: 19
pre-existing lint errors in six library modules that no gate ran; handled in
its own session (`codex/library-lint`).

**T5. AndroidX families**, after T6a, one family per commit: lifecycle,
navigation, activity+core+appcompat+splashscreen, work+androidx.hilt,
datastore, Compose BOM, benchmark, tests (AndroidX Test, Mockito,
mockito-kotlin 6), ML Kit document scanner 16.0.0 stable.
*Verify:* the kotlin gate per family; for navigation, a device back-stack smoke
(routes protected, so no route edits); for Compose, a composition-traced check
on the list and Detail.
*Split 2026-11-17* (Rafael's "Ruszaj T5-test" after a pasted review): three
PRs, each compared with its own direct base. Benchmark is already 1.5.0 (T4).
- **T5-test:** AndroidX Test and Mockito. It goes first, so the Compose
  instrumented tests run on API 37 again before the runtime and UI bumps.
- **T5a runtime:** lifecycle 2.11.0; activity 1.13.0 + core 1.19.1 +
  appcompat 1.8.0 + splashscreen 1.2.0, with `LaunchDuringComposition`
  re-enabled; work 2.12.0 + hilt-work 1.4.0; DataStore 1.3.0; ML Kit scanner
  16.0.0. Removing the R8 strict opt-out is its own revertible commit, kept only
  if minified work requests run on the device.
  *Criteria* (tightened 2026-11-18 after a pasted review, Rafael "Ruszaj T5a"):
  - `LaunchDuringComposition` is enabled again and lint shows no "maximum
    supported version". If that fails, the worker stops with a question; a
    deviation needs Rafael's explicit yes and a follow-up row here.
  - The resolved debug and minified runtime classpaths, diffed against `main`,
    show that Compose UI, M3 and navigation are not lifted transitively (an
    unchanged BOM line is not proof).
  - Back (activity 1.12+ moved `BackHandler` onto `NavigationEvent`):
    instrumented on `BeamDocs_D1`: a cancelled back gesture leaves Detail in
    place, a completed one goes back exactly once, and a dialog takes back
    without closing the screen below it. On `BeamDocs_D0`: a real gesture,
    also after the app returns from the background.
  - WorkManager upgrade on `BeamDocs_D0`, same applicationId and signer, no
    data clear, as **two independent runs**, debug and minified
    (`benchmarkRelease`), each starting from the old WM database: snapshot
    `t5a-base` is saved before any upgrade and restored before the second
    run. In each run:
    - before the install, an OCR job and a future reminder are proven ENQUEUED;
    - after it, the same work IDs run; the OCR text shows at the document and
      in search; the reminder fires once, with no duplicate; one backup or
      finalize job succeeds;
    - settings are kept.
    If D0 cannot take a snapshot, the second run starts from a fresh `main`
    install on `BeamDocs_D1` and the report says so.
  - R8 opt-out removal: on the minified build both the job kept from before
    the upgrade and a job requested after it succeed, and logcat shows 0
    `WM-InputMerger` and 0 `NoSuchMethodException`.
  - Scanner: the document scan opens, cancels, returns a result and saves a
    PDF; the signature scan in signature settings and during signing opens,
    cancels and returns a result, with no behaviour change. If D0 cannot do
    this, the report says "not verified".
  - Gates: the kotlin gate per family, the release gate before the PR.
  - Known limit: WM 2.9.1 cannot open a database migrated by 2.12.0, so a
    reverted commit is a code rollback only; the device rollback is the
    snapshot. No user is affected (never shipped).
  - Handoff to a fresh worker only after a finished family, with SHAs, gate
    results and the state of D0, D1 and the snapshot.
- **T5b UI:** navigation-compose 2.10.2; hilt-navigation-compose 1.4.0 plus
  `hilt-lifecycle-viewmodel-compose`, for which the catalog, the 5 modules and
  the imports in 16 files move (`hiltViewModel` is deprecated in 1.4.0) while
  ViewModel owners, keys and arguments stay; Compose BOM 2026.09.00.
  *Criteria:*
  - M3 stays 1.4.0 on the runtime classpath.
  - The route diff is empty.
  - Back-stack and state-restore smoke on D0.
  - Trace per the T3 protocol, plus restartable/skippable counts.
  - PL/DE renders at 200 % of the list, Detail and dialogs. `screencap` is
    black on D0 because of FLAG_SECURE.
  *T5b follow-up: shared DocumentsViewModel owner* (Rafael 2026-11-18, "A
  jako tymczasowy, punktowy wyjątek w T5b"). From T5b on, lint reports
  `UnrememberedGetBackStackEntry` on `sharedDocumentsViewModelOrLocal`
  (`app/.../navigation/AppDestinations.kt`); T5b suppresses it on that one
  function only and keeps the existing owner selection. The rule is not new;
  why it is reported only from this build is not established. A switch of the
  owner during an exit transition is a hypothesis: reproduce it in a real flow
  first. Fix: remember the owner keyed by `NavBackStackEntry`, with a test of
  owner stability across recomposition, exit and re-entry; then remove the
  suppression.
  *T5b C7 decision* (Rafael 2026-11-18, "Tak, A"): **accepted deviation from
  C7; the effect on smoothness is not verified.** Not a PASS.
  - Composition trace (T3 protocol, `BeamDocs_D0`, base `3870f020` vs head
    `341d954b`): FAIL by the strict rule, 10/11/9 entries with head min > base
    max (open / Detail / Detail window). The trace structure changed: new or
    renamed library slices (`rememberHiltViewModelFactory`,
    `AnimatedContentImpl`, `DeferredTransitionCleanupEffect`,
    `trackActiveMutableState`, `rememberNavHostEventHandler`); the existing
    `LocalNavigationEventDispatcherOwner.current` rises 17-18 -> 23-25; app
    medians rise too (`DocumentDetailScreen` 5 -> 7, `DetailPreviewPanel`
    3 -> 5, `BeamColors.current` 103 -> 113); document-open total median
    5248 -> 5724 (+9 %). No app entry has head min > base max; that does not
    prove there is no increase. Evidence `BeamDocs/tmp/t5b-trace`.
  - Frame timing A/B (`benchmarkRelease`, criteria pre-registered): two series
    on D0, both INCONCLUSIVE. Series 1 invalid (base drift 170 -> 299 -> 571 ms
    open CPU P50). Series 2 after a cold boot stopped by its pre-registered
    drift rule after 1A/1B/2A (base open CPU P50 22.5 -> 46.8 ms, scroll
    9.8 -> 48.8 ms) although load, memory and swap had settled; cause not
    established. D0 cannot hold a stable baseline for six blocks. Evidence
    `BeamDocs/tmp/t5b-timing`, `tmp/t5b-timing2`.
  - Follow-ups: (1) measure smoothness (frame timing, overruns, time to a ready
    Detail; document open and list scroll) on a physical device before the
    release, together with T5c and T6; the method and device are Rafael's
    call. (2) `DocumentOpenBenchmark` looks for the stale label "Miniatura
    dokumentu" (the app says "Miniaturka dokumentu"), waits its 10 s timeout
    every iteration without failing, and so never measured time to a ready
    Detail; fix the label and make a missing node fail the benchmark.
- **Bans for the whole of T5:** no deleted test, no `@Ignore`, no weakened
  assertion.
*T5-test result:* merged 2026-11-18 as #291 (`7d31a519`, head `926a85d1`,
base `3070e1cb`, CI green).
- **Versions:** ext.junit 1.3.0, runner 1.7.0, Espresso 3.7.0, UiAutomator
  2.4.1, Mockito 5.24.0, mockito-kotlin 6.4.0. No test source changed.
- **Approved addition** ("Tak, dodaj i dokończ"):
  `androidTestImplementation(espresso-core)` in `:ui:pdf-viewer`. Compose
  `ui-test` 1.11.4 pulls Espresso 3.5.0 transitively, so a module that does not
  declare Espresso keeps the API 37 `InputManager.getInstance` crash.
- **JVM:** kotlin gate green; test IDs 5805 = 5805 with 0 skipped. Three latency
  gates (`DocumentIntelligence*`) were red on base under emulator load
  (p95 25.1-28.8 ms against 25 ms) and green at head.
- **`BeamDocs_D0` (API 37), at head:**
  - `:feature:document` 509/518, `:feature:postscan` 10/10,
    `:feature:settings` 70/73, `:ui:pdf-viewer` 16/17.
  - All pass: `:core:storage` 21, `:core:ui` 8, `:data:documents` 123,
    `:data:ocr` 21, `:data:settings` 1, `:data:signatures` 37,
    `:feature:signatures` 77, `:ui:document-contract` 7.
  - On base every Compose test failed before the test code ran.
- **Every red test classified on `BeamDocs_D1` (API 34), base and head:**
  - Pre-existing:
    - `DetailEditorImeScreenSizeInstrumentedTest#aTapOnTheCompensatedPage…`
    - `BackupSettingsScreenInstrumentedTest#theCreateDialogStates…`, which
      has not been green since BK2c.
  - API-37 only (red on D0, green on D1 at base and head), mostly
    PixelCopy/`forceRedraw` timeouts:
    - `DocumentCardLargeText…At150Percent`
    - `FolderGroupSurfaceRender…` ×3
    - `FolderHubShortcutRow…`
    - `HomeStartHeader#restoredList…`
    - `DocumentCardThumbnailRepair…` ×2
    - `PdfViewerPlaceholderContinuity…`
    - `SettingsDisclosureLargeText#backupExpanded[it]/[pl]` (47.999992dp
      < 48dp)
- **BK2c m1 finally run:** the switch defaulting to on makes
  `EncryptedBackupCreateDialogLargeTextInstrumentedTest` red 8/8, and it is
  green 8/8 after the revert.
- **Not run:** `:app:connected*` on D0 (it would uninstall the synthetic
  library), A065.
- **Cost:** three Sonnet workers, because `:feature:document` takes about 6 h
  on D0 with two emulators running.
*Follow-ups:*
- Fix the two pre-existing red tests.
- Look at the API-37 PixelCopy timeouts and the 48dp rounding on D0.
- Run the full `:app` instrumented suite on API 37 without wiping D0.

*T5a result:* merged 2026-11-18 as #292 (`3870f020`, head `f65216ec`, base
`7d31a519`, CI green). One family per commit.
- **Versions:** lifecycle 2.11.0; activity 1.13.0, core 1.19.1, appcompat
  1.8.0, splashscreen 1.2.0; WorkManager 2.12.0 with androidx.hilt work 1.4.0;
  DataStore 1.3.0; ML Kit document scanner 16.0.0. The R8 strict keep-mode
  opt-out is removed in its own commit (`9d1ac9b1`). Lint
  `LaunchDuringComposition` is enabled again with 0 findings.
- **Approved fix (A, "Tak, A z dodatkami"):** activity 1.12+ moves Compose
  `BackHandler` to `NavigationEvent`, so swapping the `OnBackPressedDispatcher`
  no longer hid Home under the scanner (`ShellInertLayer` test red 0 → 2).
  - `ShellInertLayer` now owns a child `NavigationEventDispatcher` and turns
    it off from a `SideEffect`. The review found that the library's
    `rememberNavigationEventDispatcherOwner(enabled)` applies `enabled` in a
    `LaunchedEffect`, a frame too late.
  - `navigationevent-compose` 1.0.0 is declared directly.
  - `ShellBackHandlers` uses `LocalActivity`.
  - `WorkerParameters` in 3 worker tests gets an `EmptyCoroutineContext`.
- **Proof:**
  - Classpath diff, debug and minified: Compose, M3 and navigation are
    unchanged. New: navigationevent 1.0.0. Shifted: savedstate 1.4.0,
    tracing 2.0.1.
  - `BeamDocs_D1`: ShellInertLayer 4/4 (the same-frame test is red 3/3 on
    `9d1ac9b1`), DetailBack 4/4 with 3 new tests (M1-M3 caught),
    HomeStartHeader 6/6, PostScanReview 2/2.
  - Two WorkManager upgrade runs on `BeamDocs_D0` from snapshot `t5a-base2`,
    one debug and one minified `benchmarkRelease`:
    - the WorkManager DB goes from version 20 to 24;
    - OCR interrupted by the upgrade resumes under the same work ID;
    - reminders fire once with kept IDs;
    - finalize, backup and new OCR succeed;
    - 0 `InputMerger` and 0 `NoSuchMethodException` errors;
    - the mapping keeps `OverwritingInputMerger <init>()`.
  - Minified scanner, share and signature-scanner smokes are clean.
  - Real Back gestures on D0 (Detail cancel and complete, background/return).
  - App Lock Back checked on a throwaway AVD with a PIN (Back while locked is
    consumed and the route is kept; normal after unlock).
  - kotlin and release gates green.
  - Independent QA: PASS WITH GAPS, no failures; the App Lock gap is closed.
- **Known limit:** WorkManager 2.9.1 cannot open the migrated DB, so a device
  rollback is the snapshot only. No user is affected (never shipped).
- **Environment:** `BeamDocs_D0` RAM raised 2 → 4 GB (approved; `4096`, not
  `4G`). At 2 GB a 150-page OCR ran out of memory. The base snapshot is now
  `t5a-base2`.
- **Cost:** four Opus workers and one QA agent. Worker 2's run was invalid
  because of the out-of-memory failure. Worker 3 ended its turn while waiting
  for its own gate and left no report.
*Follow-ups:*
- The legacy `LocalOnBackPressedDispatcherOwner` swap in `ShellInertLayer` is
  probably dead: remove it, or prove it with a legacy-callback test.
- `LocalContext as? Activity` at `AppShellEffects.kt:46` (App Lock lifecycle),
  `AppShellSurface.kt:183`, `ScanFlowEffects.kt:161` and
  `ScanFlowLaunchers.kt:52`: use `LocalActivity`.
- Missing tests:
  - an instrumented test of the `feature:document` predictive Back handler
    (once/cancel) on `NavigationEvent`;
  - a second Back after a dialog leaves Detail once;
  - OCR text searchable after the upgrade;
  - exactly one reminder notification.

*T5b result:* merged 2026-11-18 as #293 (`348a9f34`, head `341d954b`, base
`3870f020`, CI green) on Rafael's "Scal". One family per commit.
- **Versions:** navigation-compose 2.10.2; hilt-navigation-compose replaced by
  `hilt-lifecycle-viewmodel-compose` 1.4.0 (import moved in the 16 files,
  owners, keys and arguments unchanged; the unused catalog alias removed);
  Compose BOM 2026.09.00 (ui 1.12.1, M3 stays 1.4.0).
- **Approved deviations:** navigation-compose declared in `:feature:settings`
  androidTest (it came only through hilt-navigation-compose); navigationevent
  1.0.0 -> 1.1.2 in the catalog (pulled by navigation 2.10.2), savedstate
  1.4.0 -> 1.5.0, and `legacy-support-core-utils`, `print`, `documentfile`,
  `dynamicanimation`, `localbroadcastmanager`, `transition` leave the
  classpath (no code references them); `@SuppressLint
  ("UnrememberedGetBackStackEntry")` on `sharedDocumentsViewModelOrLocal`
  only (see the follow-up above); C7 accepted as a deviation, smoothness not
  verified (see "T5b C7 decision" above).
- **Proof:** C3 only import lines plus the suppression; C4 compiler warnings
  16 = 16; Compose compiler restartable/skippable counts unchanged in 9
  modules; 20 PL/DE renders at fontScale 2.0 pixel-identical base vs head; JVM
  test IDs 5805 = 5805; lint 0 errors (warnings 119 -> 116, `GradleDependency`);
  kotlin, ui and release gates; base-vs-head back-stack and state-restore smoke
  on `BeamDocs_D0` identical. Independent QA PASS 10/10, including a throwaway
  NavHost-inside-`ShellInertLayer` test on navigationevent 1.1.2 (4/4) and the
  existing Back tests on D1 (29/29).
- **Cost:** two Opus build workers (the first hit the turn cap after three
  questions), QA, a Sonnet trace agent and two Opus timing agents.
*Follow-ups:* the two in "T5b C7 decision", the shared DocumentsViewModel
owner, and D0's timing drift (a cold boot gives one clean block, degradation
within ~30 min; cause not established).

**T5c. Coil 2 → 3.** Its own slice after T5: Coil 2.7.0 → 3.6.3 (needs
compileSdk 37 and Kotlin 2.3+, both on `main`). Scope pinned 2026-11-19 on
`origin/main` 348a9f34 (Rafael: variant A, after a pasted review checked in
the code and in Coil 3.6.3 source):
- **Catalog:** keep the `libs.coil.compose` alias; change only group
  (`io.coil-kt.coil3`) and version in `gradle/libs.versions.toml`. The seven
  `build.gradle.kts` files do not change.
- **Imports:** `coil.*` → `coil3.*` in `BeamThumbnail.kt`,
  `ThumbnailWarmup.kt`, `DetailOpeningContent.kt`, `PdfViewerPageItem.kt` and
  `ThumbnailWarmupInstrumentedTest.kt` (`Coil.setImageLoader/reset` → the
  `SingletonImageLoader` API). `PdfViewerRoute.kt` and `PdfViewerScreen.kt`
  only hold an unused `AsyncImage` import: delete it.
- **The cache-key rule (the reason this slice is not a rename).** Coil 3 no
  longer adds the file's mtime to the cache key by default
  (`FileUriKeyer` appends `-<lastModified>` only when
  `addLastModifiedToFileCacheKey` is true; its default is false). The D3-2
  thumbnail repair and the refresh after an edit depend on it (see Coil 2
  measurement: same path, new mtime → miss; deleted file → error). For a local
  file there is no disk-cache layer: `FileUriFetcher` reads the source file
  on every memory miss, so "memory and disk keys" reduces to the memory key.
  Variant A: one loader builder with `addLastModifiedToFileCacheKey(true)` in
  `:core:ui` (the owning module); `ScannerApp` implements
  `SingletonImageLoader.Factory` and returns it. Tests that install a loader
  use that builder; no test or call site repeats the flag.
- **Tests:**
  1. New `:app` instrumented test on the singleton from the application
     context (the `:app` runner is `AndroidJUnitRunner`, so the application is
     `ScannerApp`): load a red synthetic thumbnail by its absolute path
     String, prove a memory hit on the second identical request, overwrite it
     blue at the same path, set and check a different mtime, repeat the
     identical request without clearing any cache → blue pixel. Must be red
     with the flag removed from the production builder (record the run).
  2. `ThumbnailWarmupInstrumentedTest` stays the proof of a memory hit after
     warm-up.
  3. `DocumentCardThumbnailRepairInstrumentedTest` (`:feature:document`, whose
     test app is not `ScannerApp`, so today it runs on the default singleton)
     stays the proof that a removed copy repairs itself; it installs the
     shared builder. Prove it fails on Coil 3 without the flag.
- **Not in scope:** the 4096 px decode cap only applies to what Coil decodes
  (stored thumbnails); the viewer draws rendered pages from a `Bitmap`, so no
  page-size measurement here. Smoothness on a physical device stays with T6
  before the release (T5b follow-up).
*Verify:* the full kotlin gate; release dependency graph has no Coil 2
(`io.coil-kt:`) and no `coil-network-*` / OkHttp from Coil; the three tests
above on D0; on a device, a thumbnail refreshes after an edit (Fill and Sign
save). That last step is a regression check, not evidence for the flag: every
commit gets a new artifact id and the readable copy is named by a hash of the
secure path (`ReadableThumbnailCache.kt:88`), so an edit changes the Coil key
anyway. The only same-path rewrite is the readable copy rebuilt after a
cleanup or TTL delete (App Lock); its evidence is the repair test, plus an
App Lock run on D0 if it can be driven there (QA, 2026-11-19).
*T5c result:* merged 2026-11-19 as #294 (`2bcc399a`, head `c4e42563`, base
`348a9f34`, CI green). Added in review: `ImageLoaderConfigurationSiteTest`
(only `BeamImageLoader.kt` and `ScannerApp.kt` import the loader API). QA PASS
(11 scenarios); not evidenced: the PDF viewer placeholder (import only) and
App Lock on D0 (PIN setup; covered by the repair test). Local kotlin gate red
only on `DocumentIntelligenceCorpusGateTest` p95, red on `main` on the same
host too (power plan); CI green. Follow-ups: `:feature:postscan`, `:settings`
and `:signatures` declare Coil without importing it.

**T6. targetSdk (protected: permissions, notifications, behaviour).**
targetSdk goes to the level Google Play requires on the release date; check
the policy page then. Each behaviour change for the new level gets a QA row in
`docs/qa/release-qa-matrix.md`.
Scope approved 2026-11-19 on `origin/main` 2bcc399a (after a pasted review;
Rafael: "Tak, ruszaj", including the API 36 image download). The spare phone
(Redmi Note 8 Pro, Android 11 / API 30) cannot show target-36 behaviour and is
not used in T6:
- **Level 36.** Play policy page (read 11-19): new apps and updates must target
  API 36 since 2026-08-31; the extension to 2026-11-01 has passed; no 2027
  level is announced. 37 would switch on Android 17 behaviour changes with no
  release need. `compileSdk` stays 37.
- **Change:** `targetSdk` 35 → 36 in `app/build.gradle.kts:116`,
  `benchmark/build.gradle.kts:15` and `testOptions` in
  `AndroidLibraryConventionPlugin.kt:26`; QA rows in the release matrix.
- **Code scan (11-19):** no production code change identified as needed.
  Edge-to-edge already on (`enableEdgeToEdge()`, no opt-out); predictive Back
  already on (`enableOnBackInvokedCallback="true"`, Detail uses
  `PredictiveBackHandler`, no `onBackPressed` override); no orientation,
  resizability or aspect-ratio attributes; no `elegantTextHeight`, fixed-rate
  executors, health or Bluetooth APIs, `MediaStore.getVersion()`,
  `intentMatchingFlags` (Safer Intents is opt-in), media permissions;
  `INTERNET` removed (local network n/a); GPU syscall filtering is not
  target-gated. Every Android 16 target change gets a matrix row, with a
  one-line reason where it does not apply. This is a finding, not a PASS:
  PASS comes from QA.
- **Criteria:**
  1. Merged release manifest: `targetSdkVersion=36`; final permission set
     including library contributions, no `INTERNET` (after the kotlin and
     release gates).
  2. Real Back gesture on an API 36 emulator in Detail: a cancelled gesture
     keeps the document open, a completed one goes back exactly once, with a
     dialog open it closes only the dialog. (`DetailBackOnReleaseInstrumentedTest`
     drives the dispatcher programmatically, so it does not prove system
     integration.) D0 is API 37; an API 36 image is not installed, so this
     needs a throwaway AVD, deleted afterwards.
  3. On D0, minified build: scanner launch → return with a result → save →
     open the synthetic PDF.
  4. On D0 with an `sw600dp`+ window: an open document keeps its state across
     the resize and its actions stay reachable.
  5. Reminder after a reboot: one delivered notification.
  6. App Lock: Back to the document is blocked, and the Recents preview is
     covered with default privacy settings.
- Nothing on A065.

**T7. Room 3 (optional, after D).** Only if a reason appears: KMP, or an end
of support for 2.x. With only `MIGRATION_33_34` left, the port is a package and DAO
rename, plus replacing any `SupportSQLite` use with the driver API.

**T8. Update cadence (DQ8).** Add Dependabot version updates for Gradle, weekly,
grouped per family, or a monthly "dependency day" if Rafael rejects the
service. Record the cadence in Development Rules → Dependency Rules.

### Phase B: Boundaries and contracts

**B1. Role contracts for `DocumentsRepository`.** Split the 34-method contract
into roles:
- `DocumentQueries` (reads, streams);
- `DocumentCommands` (rename, favourite, type, folder);
- `PendingDocuments` (pending and commit);
- `DocumentOcrState`;
- `DocumentMaintenance`.

`DocumentsRepositoryImpl` implements all of them, so behaviour cannot change,
and Hilt binds each role to the same instance. Repoint consumers to the
narrowest role, one feature per commit. Shared fakes per role go into
`:test-utils:common`.
*Verify:* the kotlin gate, and the `unsupported()` count from M1.
*Done:* < 20 stubs.

**B1 approved scope (2026-11-20, Rafael: "Tak ruszaj"; base `39b0112c`).**
This supersedes the five roles and the shared fakes above. A read-only
analysis of `39b0112c` found:
- 33 members and 33 production consumers in 11 modules;
- 6 hand-written fakes with 70 throwing stubs. M1 never landed, so the old
  "113" baseline cannot be reproduced.

Scope:
- **Step 0, no behaviour change.**
  - Delete the 5 members nothing calls in production: `getDocumentFlow(id)`,
    `getDocumentsByFolder`, `updateDocumentNameSource`,
    `commitPendingDocument`, `updateOcrSuccessWithAnalysis`.
  - Delete the unused injection in `DocumentDetailPostScanActions` and the
    unused import in `NavGraph.kt`.
  - Move test-only uses first. For example, the `DocumentDetailViewModelTest`
    fake holds the save on `allowCommit.await()` inside `commitPendingDocument`,
    and that synchronisation must survive.
- **Seven roles in `:domain:documents`:** `DocumentQueries`,
  `DocumentCommands`, `DocumentCreation`, `PendingDocuments`,
  `DocumentOcrState`, `DocumentDeletion`, `DocumentMaintenance`.
  - Interface method bodies go. `renameDocument(id, name)` → `USER` moves into
    `DocumentsRepositoryImpl`. Default argument values stay.
- **Deletion boundary closes in the first role commit.**
  - `deleteDocument`, `deleteDocuments` and `deleteExpiredPendingDraft` move to
    `DocumentDeletion`. The transitional `DocumentsRepository` loses all three,
    inherited ones included.
  - `DeleteDocumentUseCase` is repointed at once, to `DocumentDeletion` +
    `DocumentQueries`. It reads the surviving row and re-enqueues unfinished
    OCR.
  - The analyzer does not resolve types. Its existing name/receiver negative
    case (`repository.deleteDocument(id)` without the role import) and the
    `DocumentDeleter` access check are kept. The gate also checks the
    `DocumentDeletion` type.
- **Hilt.** The scope moves from `bindDocumentsRepository` to
  `@Singleton class DocumentsRepositoryImpl`, with one `@Binds` per role.
- **Repoint.**
  - Each consumer moves to its narrowest role or roles, one module per commit.
  - `:feature:document` takes three commits: list, detail, viewer.
  - Last, `DocumentsRepository` is deleted.
  - Fakes stay local to their tests and implement only the roles their subject
    uses.

| Creation path | Member | Result to keep |
|---|---|---|
| A4 copy (`A4CopyRegistrar`) | `createDocumentWithinLimit` | `LimitReached` at the Free limit, no row |
| Save a pending scan (`SavePostScanReviewUseCase`) | `commitPendingDocumentWithinLimit` | refused at the Free limit, no count increase |
| Auto-restore (`RunAutoRestoreUseCase`) | `saveDocument` | restored row saved |
| Archive restore (`RestoredWorkspaceRepositoryImpl`) | `saveRestoredDocumentsAtomically` | all rows or none |

Acceptance:
1. Throwing stubs in fakes drop from 70 to ≤ 10, by the same command recorded
   in the PR.
2. No production class depends on `DocumentsRepository`, and read-only
   consumers depend on `DocumentQueries` alone.
3. The deletion gate is red for a non-owner calling a delete member, with or
   without the role import.
4. *Changed 2026-11-20 by Rafael (option 1).*
   - **New criterion.** A JVM DI-contract test runs in CI on every PR. It names
     all seven roles. It checks `@Singleton` on `DocumentsRepositoryImpl`. It
     checks that `RepositoryModule` is installed in `SingletonComponent` and
     has exactly one `@Binds` per role, with a `DocumentsRepositoryImpl`
     parameter and the role as return type. It goes red when `@Singleton` is
     removed or when one binding is missing.
   - **Superseded.** The `@HiltAndroidTest` with a global `HiltGraphTestRunner`
     was dropped together with its runner, filter, annotation and test
     dependencies. Its D0 `assertSame` result is kept as evidence for
     `3de258f2` only.
5. Manual rename stores `DocumentNameSource.USER`, checked by a test.
6. At the Free limit, saving a pending scan and making an A4 copy are refused
   and the document count does not grow. Checked by tests.
7. On D0: scan → save → delete → OCR. Backup and restore with a check of the
   result, through `EncryptedBackupRestoreDeviceE2eTest`.
8. Kotlin gate and full gate pass.

Tier: Full, with a worker subagent and independent QA. Nothing runs on A065.

**B2. Injected dispatchers.** Replace hard-coded `Dispatchers.IO` with
`CoroutineDispatchers` in data and core. Move `withContext` out of the two
`:feature:postscan` use cases into the repositories they call (Development
Rules: the repository owns IO). Gate: `Dispatchers.IO`/`Default` appear only in
`PlatformModule` and the application scope.
*Verify:* the kotlin gate; the timing gate on A065 is unchanged.

**B2 approved scope (2026-11-20, Rafael: "Tak, ruszaj"; base `6945858c`).**
This supersedes the verify line above. A read-only analysis of `6945858c`
found that `CoroutineDispatchers` (`:core:common`) is already bound in
`PlatformModule` and injected in 36 files, and that 37 hard-coded
`Dispatchers.IO`/`Default` remain in 24 production files.

Scope:
- **Repoint to the injected `CoroutineDispatchers`** (`io`, `default`), one
  module per commit, no behaviour change:
  - `:data:signatures` (16 sites: `SignatureRepository`,
    `PdfSigningRepository`, `OverlaySigningStrategy`, `RasterSigningStrategy`,
    `RevisionSigningSeams`, `TextStampRenderer`);
  - `:data:backup` (10: `ExternalPdfBackupReader`/`Writer`,
    `SafBackupFolderAccess`, `CommitBdbakRestoreUseCase`,
    `RunAutoRestoreUseCase`, `RunEncryptedBackupUseCase`,
    `RunEncryptedRestoreUseCase`);
  - `:data:ocr` (3: `OcrManager`, `AndroidPreSaveHeaderRecognizer`,
    `AndroidMlKitLanguageDetector`);
  - `:data:documents` (1: `AndroidPdfScanEnhancer`);
  - `:app` (3: `FinalizePendingScanSessionUseCase`,
    `WorkManagerPendingScanSessionFinalizeScheduler`,
    `SavePdfToDestinationUseCase`).
- **`:feature:postscan`.** `CompletePendingScanSessionReviewUseCase` and
  `DiscardPendingScanSessionUseCase` lose `withContext(Dispatchers.IO)`. Every
  blocking callee owns its IO in its repository or implementation. Each callee
  gets a written verdict (main-safe Room suspend, already owns IO, or gains
  `withContext(dispatchers.io)` with a test).
- **Delete `PdfPageRenderer`** (`:core:storage`): no production or test caller.
  Its path entry in `PrivacyLoggingStaticTest` goes too.
- **`OcrTextViewer`** (`:ui:document-contract`) keeps `Dispatchers.Default` in
  `produceState` as a recorded gate exception: a stateless composable has no
  injection seam, and moving the preparation into a ViewModel is UI work
  outside B2.
- **Gate.** `DispatcherOwnershipTest` in `app/src/test/.../architecture/`, on
  `ProductionSourceCorpus`. `Dispatchers.IO`/`Default` (also through a member
  import) may appear only in `PlatformModule`, the `appScope` in
  `ScannerApp` and `OcrTextViewer`, each with a reason.
- **Out of scope:** `Dispatchers.Main` sites (including the
  `PdfViewerSessionCoordinator` internal constructor), test sources, B3 time
  source, any behaviour change in signing, backup, OCR or scan/save.

Acceptance:
1. `git grep -nE "Dispatchers\.(IO|Default)" -- '**/src/main/**'` lists only
   the three allowed files. The command and its output are in the PR.
2. `DispatcherOwnershipTest` is green and goes red (mutation, JVM) for: a new
   `withContext(Dispatchers.IO)` in a data file; a constructor default built
   from `Dispatchers.IO`; `import kotlinx.coroutines.Dispatchers.IO` with a
   bare `IO`.
3. For one repointed class in each of signatures, backup, OCR, documents and
   app, a JVM test injects a distinct test dispatcher and shows the blocking
   work ran on it.
4. The two postscan use cases, called from a single-thread "main" test
   dispatcher, run every blocking callee on the injected `io`. A cancellation
   during a repository call is rethrown, not mapped to `Failed`. JVM tests;
   the callee verdict list is in the PR.
5. `PdfPageRenderer` has no reference left in any module (`git grep`).
6. On D0 (instrumented or named device step): scan → save → OCR finishes;
   discard a pending scan; Fill and Sign with the saved signature; encrypted
   backup and restore through `EncryptedBackupRestoreDeviceE2eTest`.
7. Kotlin gate and full gate pass.

Timing on A065 is not run: production dispatchers are the same objects, and
nothing runs on A065. Tier: Full, with a worker subagent and independent QA.

**B3. One time source.** Use the contract that already exists:
`java.time.Clock`, with `SystemDefaultZoneClock` in `:core:common` as the
production instance (already injected, for example, by
`WorkManagerReminderScheduler` and `DocumentListDateContextSource`). Do not add
a new wall-clock type. Replace the injected `() -> Long` parameters (about 17
places) and the direct `System.currentTimeMillis()` reads with an injected
`Clock`. Keep the zone behaviour `SystemDefaultZoneClock` was made for.
Durations are a separate concern. Telemetry and timing logs move to a monotonic
source (`kotlin.time.TimeSource.Monotonic`, or `SystemClock.elapsedRealtime`
behind a small injected interface where tests need control), instead of
subtracting two `currentTimeMillis` values. Order: domain (2 files), then
data, then feature, then app. Gate: no `System.currentTimeMillis()` outside
`SystemDefaultZoneClock` and the monotonic source.
*Verify:* expiry tests (pending drafts, reminders, App Lock timeout) become
deterministic.

**B3 split (2026-11-20, Rafael: "Tak, ruszaj B3a" after a pasted review; base
`58a2af9f`).** This supersedes the paragraph above. A read-only inventory of
`58a2af9f` found, outside `SystemDefaultZoneClock`, 85 direct
`System.currentTimeMillis()` calls in 36 production files and 15
`System::currentTimeMillis` references: 100 sites in 50 files. About 44 lines
are duration pairs (`startedAt` ... `now - startedAt`). 18 `() -> Long`
parameters sit in 14 files, and several serve both a duration and a wall-clock
comparison (`ReadablePdfCache`, `ReadableThumbnailCache`,
`PdfFirstPagePreviewCache`, `ShareManager`). `Clock` is **not** bound in Hilt:
`WorkManagerReminderScheduler` and `DocumentListDateContextSource` get
`SystemDefaultZoneClock` from a second `@Inject` constructor, and
`rememberReminderSheetState` from a composable default. Two PRs, in this order.

**B3a. Durations to a monotonic source** (Light tier: worker subagent,
coordinator self-review, no device step).
- Every duration measured as the difference of two wall-clock reads moves to a
  monotonic source: `kotlin.time.TimeSource.Monotonic` directly, or an injected
  `TimeSource.WithComparableMarks` where a test controls time. No new interface
  type. The injected one is bound once in `PlatformModule`
  (`TimeSource.Monotonic`); the constructor parameter takes no default.
- A `() -> Long` that serves both purposes is split: the duration reads move to
  the monotonic source, the wall-clock reads keep the existing lambda until B3b.
- **Detail entry timing.** The start (`remember` in
  `DocumentWorkspaceDestinations`, and the default in
  `DocumentDetailRouteContracts`) and the end (`DocumentWorkspaceTelemetry`)
  move together onto the same base. The default in the route contract goes.
- **Optimizer budget.** The `maxElapsedMs` check in `AndroidScanPdfOptimizer`
  moves into a small pure class with an injected time source. The optimizer
  itself has no test and runs on `PdfRenderer` (no Robolectric in the module).
- Log keys, units and field sets stay as they are (analytics semantics).
- **Out of scope:** wall-clock reads and the `Clock` binding (B3b); the gate
  (B3b); sites already monotonic (`uptimeMillis` in `StartupReveal`,
  `MainActivity` and the debug probes, `elapsedRealtime` in `:data:signatures`,
  `nanoTime` in `BdbakFormat` and the signature temp file name); `:benchmark`;
  test sources beyond the new seams.

Acceptance:
1. No production code subtracts two wall-clock reads. The PR lists every
   remaining `currentTimeMillis` site, each marked as a wall-clock use: that
   list is the B3b inventory.
2. A JVM test drives `DocumentWorkspaceTelemetry` with a test time source and
   gets the exact detail-entry duration; start and end come from the same
   source.
3. A JVM test of the budget class: at exactly 2500 ms the next page may still
   start, at 2501 ms the result is `TimeBudgetExceeded`. Mutating `>` to `>=`
   turns it red.
4. Log metadata keys and units are unchanged; `PrivacyLoggingStaticTest` and
   the other privacy gates are green.
5. Kotlin gate and full gate pass.

**B3b. Wall clock, `Clock` in Hilt, gate** (Full tier: worker subagent,
independent QA, D0 step). Its own scope approval comes after B3a merges; the
direction agreed so far:
- `@Provides Clock = SystemDefaultZoneClock` in `PlatformModule`. `Clock`
  constructor parameters take no default; the second `@Inject` constructors go.
  The composable `rememberReminderSheetState` has no injection seam; whether it
  keeps `SystemDefaultZoneClock` as a recorded exception is decided at B3b
  approval. The sheet keeps re-reading the clock when the reminder is
  confirmed.
- Wall-clock reads repoint to the injected `Clock`, including the wall-clock
  half of every split lambda, `LocalDate.now()` (4), `Clock.systemUTC()` in
  `SignDocumentSession` and `Date()` in `FileNamingUtils`. Default arguments
  built from the clock in domain interfaces and Room entities are removed;
  callers pass `clock.millis()` (no schema change).
- **Gate** (Kotlin PSI on `ProductionSourceCorpus`): no
  `System.currentTimeMillis()` call and no `System::currentTimeMillis`
  reference; no zero-argument `Instant/LocalDate/LocalDateTime/ZonedDateTime
  .now()`; no `Clock.system*`; no `Date()`. `now(clock)` with an argument is
  allowed. Exceptions: `SystemDefaultZoneClock`, and the one existing call in
  `Migration33To34` (that call, not the file).
- Tests: `DocumentsStartupMaintenanceTest` checks the exact cutoff from a fake
  clock instead of `any()`; `DocumentReminderCommands` `createdAt`/`updatedAt`
  from a fake clock; the Hilt-provided `Clock` is `SystemDefaultZoneClock`
  (that it follows a zone change is `SystemDefaultZoneClockTest`'s job); App
  Lock timeout from a fake clock.
- D0: return from background with App Lock active; zone change with a saved
  reminder.
- Kotlin gate and full gate pass, separately for each PR.

**B3b approved scope (2026-11-21, Rafael: "Tak, ruszaj B3b" after a pasted
review; base `99ece1f6`).** This supersedes the B3b direction above where they
differ. Inventory on `99ece1f6`: 53 `currentTimeMillis` lines (calls and
references) in 38 production files, 51 in 36 files without
`SystemDefaultZoneClock` and `Migration33To34`; 11 wall-clock `() -> Long`
parameters; `Date()` in `FileNamingUtils`; `LocalDate.now()` in
`RestoreFollowUpScheduler`, `DocumentDetailEnrichmentLoader` and the `today`
defaults of `buildReminderUiModels` and `documentDetailReminderStatus`;
`Clock.systemUTC()` in `SignDocumentSession`. One PR, one commit per module;
App Lock gets its own commit with its tests and the contract change.

Decisions:
- **App Lock, variant A: the lock decision uses no time.** Locked when App Lock
  is enabled and either this process has no unlock yet or the app went to the
  background after the last unlock. `timeoutMillis` and the `nowMillis`
  parameters go. The timeout is fixed at 0 (zero-timeout policy), so the
  subtraction only added a hole: `refreshLockState()` recomputes on foreground
  from the device clock, and setting the clock back while BeamDocs is in the
  background returned without unlock. Lock state lives in memory, so a new
  process starts locked.
- `rememberReminderSheetState` keeps its `SystemDefaultZoneClock` default as a
  recorded exception: a composable has no injection seam, and
  `confirmSelection()` re-reads the clock.
- `BeamDocsFileProvider` builds its `EncryptedShareDisplayNameStore` with
  `SystemDefaultZoneClock` directly. It is a construction root outside Hilt
  that a recipient cold-starts, and a failure there silently yields
  `Scan.pdf`; a Hilt entry point would add a dependency on that silent path.
  `EncryptedSecureDocumentStore` and `ShareManager` are Hilt-built and get the
  injected `Clock`.
- From B3a: thumbnail cleanup throttle monotonic with a nullable first mark,
  file age on `Clock`; prepared share 60 s TTL monotonic, `expiresAtMillis` on
  `Clock`; share-name sweep stays on `Clock`.

Acceptance (check in brackets):
1. `Clock` is provided once, in `PlatformModule`, as `SystemDefaultZoneClock`.
   The second `@Inject` constructors of `WorkManagerReminderScheduler` and
   `DocumentListDateContextSource` are gone. No `Clock` parameter has a default
   except the reminder sheet's. [JVM test on the provider; gate]
2. PSI gate on `ProductionSourceCorpus`: no `System.currentTimeMillis()` call
   or `System::currentTimeMillis` reference; no zero-argument `now()` on
   `Instant`, `LocalDate`, `LocalDateTime` or `ZonedDateTime`; no
   `Clock.system*`; no `Date()`; `SystemDefaultZoneClock` referenced only in
   its own file, `PlatformModule`, the `rememberReminderSheetState` default and
   `BeamDocsFileProvider`. Exception: the one call in `Migration33To34` (that
   call, not the file). [JVM gate; mutation: a forbidden read added to a
   production file turns it red]
3. App Lock: after background and return to the foreground the app stays
   locked until a successful authentication. A configuration change, the
   one-shot trusted external return from Settings and the return after
   credential confirmation do not relock; caches are still cleared on
   background; a new ViewModel with App Lock enabled is locked once the setting
   loads. [JVM tests on `AppLockViewModel`/`AppLockUiState`, existing ones
   kept; mutation: the foreground return clears the lock → red] Both
   timestamp-based App Lock descriptions in
   `BeamDocs_Security_Privacy_Architecture.md` are rewritten to the session
   rule.
4. Share recipient cold start: `recipientColdStartsTheProviderAfterItsProcessDied`
   passes (the recipient reads the prepared name, not `Scan.pdf`).
   [instrumented, `:core:storage`, D0]
5. Prepared share, with the monotonic source and `Clock` moved independently:
   valid at exactly 60 000 ms, expired at 60 001 ms; expired at
   `expiresAtMillis` on `Clock` whatever the monotonic time. [JVM; mutation
   `>`→`>=` red]
6. Thumbnail cache: the first cleanup after start runs immediately; another
   within the throttle is skipped and one after it runs (monotonic); a file
   older than the TTL by `Clock` is removed and a younger one kept. [JVM;
   mutation on the throttle comparison red]
7. `DocumentsStartupMaintenanceTest` checks the exact cutoff from a fake clock
   instead of `any()`; `DocumentReminderCommands` writes `createdAt` and
   `updatedAt` from a fake clock. [JVM]
8. Clock-built default arguments in domain interfaces and Room entities are
   gone; callers pass `clock.millis()`; the Room schema JSON is unchanged.
   [diff of `schemas/`]
9. Log keys and units unchanged; privacy gates green.
   [`PrivacyLoggingStaticTest` and the privacy gate]
10. D0: (a) App Lock on, background, return → locked; (b) App Lock on,
    background, set the emulator clock back, return → locked; (c) with a saved
    reminder, change the time zone → the detail screen still shows the saved
    date and time and the reminder is not lost. [named device steps on
    `BeamDocs_D0`]
11. Kotlin gate and full gate pass.

Out of scope: sites already monotonic (`StartupReveal`, `MainActivity`, debug
probes, `:data:signatures`, `BdbakFormat`), `:benchmark`, schema changes,
reminder scheduling semantics, test sources beyond the new seams.

**B3b mid-build decisions (2026-11-21, Rafael: "Tak, ruszaj" after a pasted
review; branch head `4c34a889`).**
- The injected `Clock` gave `DocumentsRepositoryImpl` 9 `@Inject` dependencies
  (limit 8; `ModuleDependencyDirectionTest`). No baseline growth: the
  `DocumentDeletion` role moves to a `@Singleton DocumentDeletionImpl` in
  `:data:documents` that takes `DocumentDeleter` and `CoroutineDispatchers`
  and carries the three current method bodies unchanged (each switches to
  `dispatchers.io`; `deleteDocuments(ids)` stays one call, one coordinator
  transaction). The repository keeps `Clock` and drops `DocumentDeleter`.
  `DocumentRoleBindingContractTest` names all seven roles explicitly: six on
  the shared `DocumentsRepositoryImpl`, `DocumentDeletion` on the new class.
  `ModuleDependencyDirectionTest` replaces the repository with the new class
  in `documentDeletionOwners` and moves
  `theRepositoryReachesTheDeleterOnlyFromItsDeletionMembers` onto it.
  `PostScanDispatcherOwnershipIntegrationTest` passes a real
  `DocumentDeletionImpl` to `DeleteDocumentUseCase`, so the discard test
  proves deletion still runs on the injected IO dispatcher.
  `DeleteDocumentUseCase` stays the only domain entry and still cancels OCR
  first.
- The prepared-share 60 s TTL counts deep sleep (the B3a decision):
  `ShareManager` gets its own qualified time source backed by
  `SystemClock.elapsedRealtimeNanos`. The shared
  `TimeSource.WithComparableMarks` binding (`TimeSource.Monotonic`, used by
  the optimizer budget and the thumbnail throttle) is unchanged.

**B4. App package hygiene without moving workers.** WorkManager persists a
worker's fully qualified class name, and `HiltWorkerFactory` resolves it by
that name. A renamed worker class therefore breaks every work item already
scheduled under the old name, a reminder due next week among them. So the
worker classes **keep their fully qualified names**. Their logic may move into
other files or classes, but the `package` line of a worker stays. What moves:
- the four schedulers (`WorkManagerReminderScheduler`,
  `WorkManagerDocumentThumbnailRepairScheduler`,
  `WorkManagerPendingScanSessionFinalizeScheduler`,
  `WorkManagerDocumentStorageMigrationScheduler`) and
  `FinalizePendingScanSessionUseCase` go to an app package such as
  `com.rafaelpaula.beamdocs.work`. Nothing persists their names;
- the export pair (`SavePdfToDestinationUseCase`, `SafPdfDestinationWriter`)
  goes to an app export package.

Phase D3 removes `MigrateExistingDocumentStorageUseCase` and
`DocumentStorageMigrationWorker` with their exceptions. That leaves 4 of the
13 `PackageConvention` exceptions:
- the three remaining workers (`DocumentReminderWorker`,
  `DocumentThumbnailRepairWorker`, `PendingScanSessionFinalizeWorker`), whose
  reason becomes "WorkManager persists the class name";
- `DocumentAnalyzer`, which is tied to the Smart Recognition decision.

Also check why `ArtifactMaterializationWorker` and its scheduler, which sit in
the same package, have no exception entry.

Rejected: renaming the workers with an "anything scheduled is re-enqueued"
step. That needs, for every worker, the unique work name, its `inputData`
keys and the source to rebuild them from. It also needs a safe answer for a
process death between the cancel and the re-enqueue. That is too much risk
for a package name.
*Verify:* the kotlin gate; on a device, a reminder scheduled before the
install of the B4 build still fires after it.

**B4 approved scope (2026-11-21, measured on `origin/main` `6bf628de`;
Rafael: "tak" after a pasted review).** Findings that changed the plan text:
D3 already removed the storage-migration scheduler, so three schedulers move,
not four. `ArtifactMaterializationWorker` and its scheduler have no exception
because their `package` line is already `com.rafaelpaula.beamdocs.worker`;
only their files sit in `documents/data/worker/`. That existing package is the
target, not a new `work`. The export pair is dead: in this revision "Save as"
has no production caller (`PdfDestinationWriter` is consumed only by
`SavePdfToDestinationUseCase`, which only its test calls), so it is deleted,
not moved. Work names (`document_reminder_*`, `document_thumbnail_repair`, the
pending-session name) are string constants in the workers and the contract,
not scheduler class names. Light tier with one D0 step, no QA agent.

Acceptance criteria:
1. `WorkManagerReminderScheduler`, `WorkManagerDocumentThumbnailRepairScheduler`,
   `WorkManagerPendingScanSessionFinalizeScheduler` and
   `FinalizePendingScanSessionUseCase`, with their tests, declare
   `com.rafaelpaula.beamdocs.worker` and live in its directory; only the
   `package` and `import` lines change. [`git diff -M` shows renames]
2. The two ArtifactMaterialization files and their two tests move into the
   `worker/` directory; their `package` lines are unchanged. [diff]
3. Deleted: `SavePdfToDestinationUseCase.kt` (with `PdfDestinationWriter`),
   `SafPdfDestinationWriter.kt`, the `bindPdfDestinationWriter` binding in
   `SecureStorageModule` and `SavePdfToDestinationUseCaseTest`.
   `DocumentPdfPurpose.EXPORT` stays (the PDF selector and its test name it).
   [zero hits for the three class names in sources]
4. `PackageConvention` exceptions go from 10 to 4. The three worker entries
   (`DocumentReminderWorker`, `DocumentThumbnailRepairWorker`,
   `PendingScanSessionFinalizeWorker`) get both fields rewritten: the reason is
   that WorkManager stores the fully qualified class name when work is
   enqueued; the removal plan allows a rename only once work stored under the
   old name is still handled. `DocumentAnalyzer` is unchanged.
   [`ModuleDependencyDirectionTest`, diff]
5. New gate in its own test file: seven fully qualified worker names written
   as literals are compared with the set of `ListenableWorker` subclasses
   discovered independently in every production module. It fails on a
   rename, a package move, a removal or an eighth worker missing from the
   list. [JVM; mutations: one worker's package changed, one extra worker
   added -> red]
6. Docs: `BEAMDOCS_PRODUCT_ARCHITECTURE_BRIEF.md` paths;
   `BeamDocs_Project_Memory.md` "hardened SAF export" narrowed to the SAF
   backup writers, which remain (`ExternalPdfBackupWriter`,
   `BdbakDestinationWriter`, `AutoBackupManifestWriter`), with "in revision
   6bf628de Save as has no production caller"; `POSTSCAN_SMART_REVIEW_PLAN.md`
   link; the `FILL_AND_SIGN_LITE_PLAN.md` Export row. [diff]
7. D0 update: schedule a reminder on the `origin/main` build, read its
   WorkManager work UUID from the app's WorkManager database (no
   `dumpsys jobscheduler` before delivery), install the B4 build with
   `adb install -r` (no data clear, no reboot, no time change, do not re-save
   the reminder), then the same UUID ends `SUCCEEDED` and the notification is
   delivered. `REPLACE` plus the boot/time reschedule receiver would otherwise
   let a new work item mask the result. [named device steps on `BeamDocs_D0`]
8. Kotlin gate and full gate pass; `/code-review medium` once.

Out of scope: worker bodies and packages, work names and `inputData` keys,
`:data:backup` and `:data:ocr` workers, `DocumentAnalyzer`,
`DocumentPdfPurpose.EXPORT`, B5 packages.

**B5. Split packages.** Move the app-owned `core.billing`, `core.common` and
`core.security` files into app packages (3). Give `:domain:folders` and
`:domain:ocr` their own `model`/`repository`/`usecase`/`classifier`
namespaces (4 entries). The `core.preferences` split ends with the settings
contract move in B6. Billing files move without any logic change; that is
still protected, so the move needs approval.

**B5 approved scope (2026-11-21, measured on `origin/main` `cd9abcff`;
Rafael: "Tak, ruszaj" after a pasted review, variant A).** Findings that
changed the plan text: the baseline holds 9 split packages, not 10. Moves are
31 files (20 production, 11 tests) carrying 48 top-level declarations
(`FolderItem.kt` alone also declares `FolderFilter`, `FolderException`,
`findByProposedName`). No fully qualified name of a moved declaration is
persisted: Room stores `OcrStatus` by `name`/`valueOf`, kotlinx JSON writes
enum value names, no R8 rule, WorkManager data or saved state names them, so
there is no device step. `scripts/codex_check.ps1:91` runs the release billing
step with `--tests "com.rafaelpaula.beamdocs.core.billing.*"`; after the move
it would match nothing while the kotlin gate stays green. Light tier by
behaviour (no logic change), but billing, App Lock / secure window and Smart
Organization code moves, so an Opus worker, `/code-review medium`, no QA agent.

Acceptance criteria:
1. `:app` moves: `LocalProAccessManager`, `LocalProEntitlementDebugController`
   and `ReleaseBillingBoundaryTest` to `com.rafaelpaula.beamdocs.billing`;
   `StringResourceProviderImpl`, `SystemTimeChangeSignalsImpl` to
   `com.rafaelpaula.beamdocs.platform`; `AppLockGate`, `AppLockViewModel`,
   `SecureWindowEffect` and `AppLockViewModelTest` to
   `com.rafaelpaula.beamdocs.applock`. [`git diff -M` renames]
2. `:domain:folders` moves from `documents.domain.{classifier,model,repository,usecase}`
   to `com.rafaelpaula.beamdocs.folders.domain.{classifier,model,repository,usecase}`
   (11 production files, 9 tests). `:domain:ocr` moves `OcrStatus` and
   `OcrArtifactWrite` into the existing `com.rafaelpaula.beamdocs.documents.domain.ocr`
   package, owned only by `:domain:ocr`. [diff]
3. Every moved file and every caller changes only `package` and `import`
   lines plus mechanical rewrites of fully qualified references in code and
   KDoc (known: `RepositoryModule.kt:133,139`, `DocumentMappers.kt:73-81`,
   `DocumentsAction.kt:44,48`, `DocumentDetailFolderCommands.kt:20` KDoc,
   `FinalizePendingScanSessionUseCase.kt:101` KDoc,
   `PostScanDraftRestorationInstrumentedTest.kt:47`). [diff; zero hits for the
   old fully qualified name of each of the 48 declarations in `*.kt`, `*.kts`,
   `*.ps1`, `*.sh`, `*.pro`, `*.xml`]
4. `KnownSplitPackage` baseline is exactly `core.preferences` and
   `documents.domain.intelligence`; the three `core-imports-feature-ui`
   `AppLockGate` entries in `MonolithPackageBoundaryTest` are removed as
   resolved. [`ModuleDependencyDirectionTest`, `MonolithPackageBoundaryTest`]
5. The release billing step filters on `com.rafaelpaula.beamdocs.billing.*`,
   and that exact command runs `ReleaseBillingBoundaryTest` (test count > 0 in
   its result XML). [command log]
6. Docs: moved paths in `BEAMDOCS_PRODUCT_ARCHITECTURE_BRIEF.md` and
   `docs/design/BACKUP_BEAMDOCS_PLAN.md`. Historical `security_scans/` reports
   stay as they are. [diff]
7. Kotlin gate and full gate pass; `/code-review medium` once.

Out of scope: any logic change in billing, App Lock, secure window or folder
classification; `core.preferences` (B6); `documents.domain.intelligence`;
`core.ocr` in `:domain:ocr`; the B4 workers.

**B6. core→domain exceptions (optional).** Move the backup and
saved-signature contracts out of `:core:platform`, and the document-settings
contracts out of `:core:settings`, so that neither depends on domain.

**B6 approved scope (2026-11-21, measured on `origin/main` `f5fca7bc`;
Rafael: "Tak, ruszaj" after a pasted review, variant A).** Findings that
changed the plan text: `:core:settings` depends on `:domain:documents` only
for `DocumentNamingMode` in two `SettingsRepository` members
(`documentNamingModeFlow`, `setDocumentNamingMode`);
`DocumentSettingsRepository` already lives in `:core:common`. The
`:core:platform` contracts (`BackupRepository`, `BackupFolderGrant`,
`SavedSignatureRepository`, `SignatureSource`) take `OperationalUri` from the
Android library `:core:privacy` (it wraps `android.net.Uri`), while
`:domain:backup` and `:domain:signatures` are JVM libraries, so they cannot
move without Android domain modules or a change to the privacy boundary; that
is its own architecture decision, and the signature repository is protected.
The gate matched an exception by source module only
(`ModuleDependencyDirectionTest.kt:670`), so `:core:platform` could add any
`:domain:*` dependency unnoticed. No fully qualified name moved here is
persisted: DataStore stores the naming mode by `name`. Light tier (no
behaviour change), one Opus worker, `/code-review medium`, no QA agent, no
device run.

Acceptance criteria:
1. New domain-owned contract `DocumentNamingSettings` in
   `com.rafaelpaula.beamdocs.documents.domain.naming` (`:domain:documents`)
   with `documentNamingModeFlow: Flow<DocumentNamingMode>` and
   `suspend fun setDocumentNamingMode(mode: DocumentNamingMode)`; both members
   leave `SettingsRepository`. `DataStoreSettingsRepository` implements it and
   `RepositoryModule` binds it with `@Binds` to the same implementation.
   Callers (`OcrDocumentAnalysis`, `SettingsRootViewModel`) inject the new
   contract. [diff]
2. Data compatibility unchanged: key `document_naming_mode`, write
   `mode.name`, read `PRIVATE` when the value is missing or unknown. [diff of
   `DataStoreSettingsRepository` limited to the interface list and imports]
3. Gradle: `:core:settings` drops `api(project(":domain:documents"))`;
   `:feature:settings` declares its own `:domain:documents` dependency; no
   other module loses a type it used transitively. [kotlin gate]
4. Tests use typed fakes of the new contract, not name-based dispatch:
   `OcrWorkProcessorTest`, `SettingsRootViewModelTest`,
   `BdbakDeviceRestoreWiring` and `OcrImageQualitySmokeInstrumentedTest`
   (its `Proxy` answers `"getDocumentNamingModeFlow"` by name; the
   `OcrDocumentAnalysis` constructor change gives it a typed fake). [diff;
   0 hits for `DocumentNamingMode` members on `SettingsRepository` fakes]
5. `SettingsRepository.kt` moves from package
   `com.rafaelpaula.beamdocs.core.preferences` to
   `com.rafaelpaula.beamdocs.core.settings` (the module namespace). Callers
   change only `package`/`import` lines and mechanical fully qualified
   references. Zero hits for the old fully qualified names of
   `SettingsRepository`, `BackupSettings`, `BackupFolderAccessState` and
   `BackupLastOutcomeState` in `*.kt`, `*.kts`, `*.ps1`, `*.sh`, `*.pro`,
   `*.xml`. `ThemeMode` and `DocumentSettingsRepository` stay in
   `core.preferences` (`:core:common`). `KnownSplitPackage` baseline is exactly
   `documents.domain.intelligence`. [diff; `ModuleDependencyDirectionTest`]
6. The core→domain gate compares actual `source → target` pairs with an
   allowed pair list and fails on a difference in either direction (an
   allowed pair no longer declared, or an undeclared new pair). Allowed list
   is exactly `:core:platform → :domain:backup` and
   `:core:platform → :domain:signatures`, with the real reason
   (`OperationalUri` from Android `:core:privacy`, JVM domain modules) and
   "no removal planned; needs its own architecture decision". Proven by a
   temporary mutation of each direction. [test log]
7. Docs: moved path in owner documents that cite `SettingsRepository`;
   historical `security_scans/` reports stay. [diff]
8. Full gate `codex_check.ps1 -Mode kotlin` (architecture, unit tests,
   `androidTest` compile) and `git diff --check` pass; `/code-review medium`
   once.

Out of scope: moving the `:core:platform` contracts, `OperationalUri`,
`ThemeMode`, `DocumentSettingsRepository`, `documents.domain.intelligence`,
any naming or Smart Organization logic, DataStore keys.

### Phase F: Feature structure (DQ6, DQ7; protected: startup, navigation wiring)

**F1. Characterization.** Only `DocumentsViewModelThumbnailTest` constructs
`DocumentsViewModel`, but much of its behaviour is already pinned around it:
`DocumentsScreenModesTest`, `DocumentsRouteStateTest`, `DocumentsListSortingTest`,
`QuickFilterTest`, `MoveRequestSelectionTest` and the `home/` and `folders/`
test packages (19 entries in `feature/document/src/test/.../ui/list/`). First
list which state, event, selection and back behaviour of each mode those
already cover. Then add ViewModel-level tests only for the gaps. They pin
today's behaviour before F2.
*Scope pinned 2026-11-21* (Rafael's "Tak, ruszaj", variant A, after a pasted
review checked on `origin/main` `61d65f0b`). Tests only: no production,
navigation or androidTest change. Light tier (no behaviour change), Opus
worker, no QA agent; mutation proofs for the order tests.
- *Contract (A):* F1 pins what the user can observe, as in
  `BeamDocs_App_Flow.md` -> "Supersedes the reset of shared list state"
  (2026-09-17): moving between Start, Foldery, Ulubione and a nested list
  starts the target with an empty query, empty selection and the filters of
  that entry; coming back from Detail, Settings or Reminders, and a rotation,
  keep query, results, filters and selection. Reminders uses the same
  ViewModel but calls neither `entryResetGuard` nor `enter*`. Sharing one
  instance (thumbnail cache, folder subscription, one maintenance run) is an
  implementation detail F2 may change.
- *Already covered, not repeated:* nested-list entry for `ALL`, `UNASSIGNED`
  and `RECENT`, and Home entry, in `DocumentsViewModelThumbnailTest`; the
  reset decision in `RouteEntryResetGuardTest`.
- *Criteria (JVM tests through `DocumentsViewModel`, new files, shared
  fixture extracted from `DocumentsViewModelThumbnailTest.createViewModel`
  without changing its assertions):*
  1. `enterTopLevel(Folders)` and `enterTopLevel(Favorites)` clear query and
     selection and set the entry filters of `topLevelEntryView`.
  2. Successful bulk move: `DocumentsMoved` is emitted before the selection is
     cleared. The test turns red when `events.send` and `clearSelection` are
     swapped in `DocumentsFolderActions.moveDocuments` (mutation proof); a
     check of the event plus the final state after `advanceUntilIdle()` does
     not count. Same folder (`AlreadyInTarget`): selection cleared, no
     `DocumentsMoved`. Failure: selection kept, `Error(error_move_failed)`.
  3. Folder delete: a filter on the deleted folder becomes `All` before
     `FolderDeleted` is emitted (mutation proof by swapping the order); a
     filter on another folder stays.
  4. Document delete: `ConfirmDelete` removes only the deleted ids from the
     selection before `DocumentsDeleted(count)` is emitted (mutation proof).
  5. Selection: toggle adds and removes; `ClearSelection`; `DeleteSelected`,
     `ShareSelected` and `MoveToFolder` act on the selection read at dispatch,
     not when the coroutine starts.
  6. Action to event: `DeleteClick` -> `RequestDeleteConfirmation`,
     `ShareClick` -> `ShareDocument`, `ShareSelected` ->
     `ShareSelectedDocuments`, `SignNow` -> `NavigateToSignDocument`,
     `DeleteReminder` -> `ReminderDeleted`, `CreateFolder` ->
     `FolderCreated`, `CreateFolderFromSearch` -> `FolderCreatedFromSearch`,
     `RenameFolder` -> `FolderRenamed`, `SetFolderPinned` ->
     `FolderPinnedChanged` (pinned count read from the current folders),
     `RequestDeleteFolder` -> `ShowFolderOptions`, `CreateAndMoveToFolder`
     and `CreateAndMoveDocumentToFolder` -> folder created and documents moved.
  7. Once per instance: `prewarmFullLibraryState` subscribes once however
     often it is called; startup maintenance is scheduled once per
     ViewModel instance.
  8. Analytics (no-op `AnalyticsTracker`, observed with Mockito): selection
     started and cleared, bulk and single move opened, each with its count.
- *Gates:* `:feature:document` unit tests, the full kotlin gate once; each
  mutation proof reported red-then-green from an unmutated final run.
- *Out of scope:* any `src/main` change, `sharedDocumentsViewModelOrLocal`
  (T5b follow-up), Compose and androidTest, the reminders route. A test that
  shows a behaviour that looks wrong pins it as is and is reported.
*Result:* merged 2026-11-21 as #304 (`559edb9a`, head `5eb221bd`, base
`61d65f0b`, CI green). Corrections to the criteria table, pinned as the code
does it: `SingleMoveOpened` tracks no count; `CreateAndMoveToFolder` and
`CreateAndMoveDocumentToFolder` emit only `DocumentsMoved(count, name, newId)`,
no `FolderCreated`. Pinned as is, questionable, for F2: a bulk move clears the
whole selection afterwards, so a row selected while the move ran is
deselected but not moved; `SetFolderPinned` reads the pin count from
`folders.value`, which is 0 while nothing subscribes to `folders`
(`WhileSubscribed`), so a split state holder must keep that subscription or
read the count another way; a prewarm collector keeps the date-context loop
running until `viewModelScope` is cancelled.

**F2. Split `DocumentsViewModel`** (**struck 2026-11-21, DQ6 = no**; kept
for the record and for a later revisit) into one state holder per destination,
reusing the already extracted `DocumentsListStreams`, `DocumentsDocumentActions`
and `DocumentsFolderActions`. Route strings and the back stack stay unchanged;
only the ViewModel per destination in `DocumentListDestinations` changes.
*Verify:* the F1 tests, the kotlin gate, the device nav smoke, and the list
entry motion check from `LIST_ENTRY_MOTION_PLAN.md`.
*Added 2026-11-21 (F1 scope review):* F1 tests one instance, so F2 also
checks real transitions: Start -> Foldery -> Start shows no old selection or
query, and list -> Detail -> list keeps them. Visiting another destination
must not schedule startup maintenance again (its final owner is F4). Decide
which state holder delivers `ReminderDeleted` to the reminders screen, which
collects the same `events` today. Thumbnail-cache sharing and the number of
folder subscriptions are F2's technical choices, judged by the motion check.
Needs DQ6 first.

**F3. Delete the empty `:feature:home` and `:feature:folders`** (changed
2026-11-21 after DQ6 = no; was "activate"). Home and Folders UI stays in
`:feature:document`. Remove both modules, their `settings.gradle.kts` and
`:app` entries and their `reservedEmptyModules` entries, and update the owner
documents that describe them as reserved. `:feature:backup` stays until DQ7
is decided separately.
*Scope pinned 2026-11-21* (DQ7 = delete, "Tak, usuń wszystkie trzy"; base
`origin/main` `559edb9a`). All three modules hold only a `build.gradle.kts`.
Light tier (build config and docs, no behaviour change): Sonnet worker, no QA,
no device, self-review.
- *Changes:* delete `feature/home/`, `feature/folders/`, `feature/backup/`;
  the three `include` lines in `settings.gradle.kts`; the three
  `implementation(project(...))` lines in `app/build.gradle.kts`; the three
  `reservedEmptyModules` entries in `ModuleDependencyDirectionTest` (the list
  becomes empty, the gate and its rule stay); the three entries in the tracked
  `.idea/gradle.xml`. Owner docs: `BeamDocs_Development_Rules.md` (the two
  reservation bullets become one line saying Home and Folders UI live in
  `:feature:document` and backup UI in `:feature:settings`, DQ6/DQ7),
  `BeamDocs_Project_Memory.md` (no "slice-ready" modules),
  `BeamDocs_Roadmap.md` (drop the "keep `:feature:backup` reserved" follow-up).
- *Criteria:* (1) no hit for `:feature:home`, `:feature:folders`,
  `:feature:backup` or `feature.home|folders|backup` outside the closed
  `ARCHITECTURE_CLEANUP_PLAN.md`, `ARCHITECTURE_REVISION_PLAN.md` and this plan;
  (2) `includedModulesEitherShipSourcesOrAreDocumentedReservations` proven
  both ways: red with a module removed but its entry kept (stale), red with an
  empty module included without an entry, green on the final unmutated run;
  (3) the full kotlin gate green and `:app:assembleDebug` passes.
- *Out of scope:* any production source, the empty-module rule in Dev Rules,
  the closed historical plans.
*Result:* merged 2026-11-21 as #305 (`40ca991d`, head `997fb541`, base
`559edb9a`, CI green). Reserved empty modules 3 -> 0.

**F4. Startup maintenance out of the list ViewModel.** Run
`DocumentsStartupMaintenance` from the app startup path, once per process
after the first frame, with the same delay and the same semantics. It no
longer runs from `DocumentsViewModel.init`, so it stops depending on which tab
opens first.
*Condition (Rafael 2026-11-21):* keep the maintenance deferral, so that after
the move to app startup it does not compete with the first frame. A separate
slice from F3.
*Scope pinned 2026-11-21* (Rafael's "Tak, ruszaj", variant A, after a pasted
review checked on `origin/main` `40ca991d`). Full tier (startup, expired-draft
deletion): Opus worker, QA agent, `/code-review medium`, D0.
- *Trigger (A):* the 2 500 ms delay counts from the first `startup.reveal` in
  the process (`StartupRevealGate.onRevealed` in `MainActivity`, any reason,
  the cap and `LOCKED` included). That means the gate let the screen through,
  not that a fully drawn frame exists. A process started by WorkManager or a
  receiver without a screen runs no maintenance. With App Lock on, the
  maintenance runs before unlock (local cleanup, nothing shown).
- *Once per process:* `DocumentsStartupMaintenance` becomes `@Singleton` and
  atomically reserves its one attempt before `launch`; the reservation
  survives completion. It runs in its own process-lifetime scope (injected
  `CoroutineDispatchers`, no `Dispatchers.*`), so finishing the activity does
  not cancel it while the process lives. Rotation, a new activity in the same
  process and the list destinations schedule nothing more.
- *Semantics unchanged:* expired caches -> drafts older than 24 h (one per
  call through `DeleteDocumentUseCase.deleteExpiredDraft`: OCR cancelled
  first, re-checked as an expired draft inside the deletion transaction) ->
  expired pending scan sessions -> thumbnail repair enqueue; failure and
  cancellation handling as today.
- *Criteria:*
  1. `DocumentsViewModel` no longer depends on the maintenance (constructor
     8 -> 7); creating it and entering every list mode runs no cleanup and no
     enqueue (JVM, replaces the F1 once-per-instance maintenance test; the
     thumbnail test keeps its content-first assertions).
  2. On a shared test clock: no `cleanupExpiredCaches()` at 2 499 ms after
     the trigger, exactly one at 2 500 ms, none again after completion or a
     second trigger (JVM; mutation proofs: delay removed, guard removed).
  3. The three existing `DocumentsStartupMaintenanceTest` scenarios keep
     their assertions; only their calls change from `schedule(this)`.
  4. A debug marker without document data marks the start of the
     maintenance; `pending_drafts_cleanup_timing` marks the end of cleanup.
  5. D0, same PID: the start marker comes at least 2 500 ms after the first
     `startup.reveal`; Back after reveal but before 2.5 s still completes it;
     rotation and reopening the app in that process add no second start.
  6. D0: a cold start from a reminder notification runs it exactly once
     without opening the list by hand; a cold start with App Lock on
     (`LOCKED`) runs it once.
  7. Full kotlin gate green; `BeamDocs_Project_Memory.md` startup maintenance
     paragraph updated.
- *Out of scope:* the cleanup rules themselves, navigation routes,
  `sharedDocumentsViewModelOrLocal`, `ScannerApp`, artifact materialization.
- *Changed 2026-11-21: variant Z replaces the reveal trigger* (Rafael's
  "zatwierdzam wariant Z", after `/code-review medium` on PR #306 head
  `8eb8a224`). Why: the draft query is `isPending = 1 AND createdAt < cutoff`
  (`DocumentsDao.kt:47`); an active lease protects the pending scan session,
  not its document row. A process restored straight into PostScan reveals as
  `OTHER_ROUTE`/`ACQUISITION`; before F4 no list ViewModel existed there, with
  A the cleanup would delete the draft on screen after 2.5 s.
  - Start, Folders or Favorites visible and active (resumed, not locked, no
    acquisition) for 2 500 ms continuously -> only then the one attempt per
    process is reserved and the maintenance runs (process scope from then on).
    PostScan, a scan starting, App Lock or leaving the app before that cancels
    the wait; the next library entry gets a new chance.
  - A reminder that opens Detail with Start only under the splash: the
    maintenance waits for the return to the library; Back at 0.92 s likewise.
    Criteria 5 and 6 above change accordingly (no run in those cases).
  - A draft passing 24 h after the attempt in a long-lived process goes at
    the next qualifying process start (accepted). DAO deletion rules stay out
    of F4.
  - Decisive checks: process restored into PostScan with a draft > 24 h,
    wait > 2.5 s, Save, open the saved PDF; a transient Start < 2.5 s, then a
    later library return runs the maintenance exactly once. Full kotlin gate
    on the final PR head before merge. D0 `accelerometer_rotation=0` is the
    state found after the earlier run (original value unknown, not restored).
*Result:* merged 2026-11-21 as #306 (`3c2a9265`, head `9113dc98`, base
`40ca991d`, CI green, full kotlin gate green on the head). `DocumentsStartupMaintenance`
moved to `documents.startup` (`tryStart()` reserves + runs, `startAfterDwell`
waits 2 500 ms with a final re-read); pure `startupMaintenanceEligible` in
`app/.../navigation/StartupMaintenanceTrigger.kt` (documents tab, splash lifted,
no reminder deep link pending, resumed, `StartupState.Documents`, no
acquisition). Mutations red: delay removed, reservation before the wait,
locked ignored, re-read removed, `collectLatest` -> `collect`. QA PASS 10/10
on D0, incl. PostScan restore with a 25 h draft (saved, `deletedCount=0`) and
App Lock (Rafael set PIN + App Lock, then turned both off). Gaps: S10 "Home
within 1 s after unlock" has no device evidence (JVM + S7 only). Noted, not
F4: the cold-start splash often lifts on the 900 ms cap (`CAP_LOADING`)
before the lock state is known. Two workers (first near the turn cap after
the variant Z change) + QA.

### Phase S: Size and readability

**S1. Name-independent Compose gate.** `isComposeScreenFile` matches any
production file whose top-level declarations are mostly `@Composable` (PSI),
not only `*Screen.kt` and `*Route.kt`. Files newly caught get extracted in the
same slice, or a baseline approved by Rafael.

**S2. Line limit for non-UI classes.** Add a 500-line limit for production
non-UI files, starting from a baseline of the 7 in section 6. `AppDatabase`
drops out after D3. `DocumentsRepositoryImpl` stays in the baseline: B1 splits
the contract, not the implementation, so the file does not shrink unless a
later slice splits the implementation by role. `BeamUi` (token table) gets a
recorded exception, because tokens are data.
*Scope pinned 2026-11-21* (Rafael's "ruszać z S2" after a pasted review
checked on `origin/main` `d36aba89`). Light tier (test gates and docs, no
production change): Sonnet worker, self-review, no QA, no device.
- *Corpus:* `ProductionSourceCorpus` (`main` and `release`); a file is in the
  S2 gate when `ComposeFileGate.isGated` is false, its name does not end in
  `ViewModel.kt`, and it is not the `BeamUi.kt` exception. The gate and the S3
  near-limit report use the same list. Limit 500 lines.
- *Baseline with a numeric ceiling:* `PdfPageRepository.kt` 686,
  `BdbakFormat.kt` 674, `ShareManager.kt` 585, `PdfFirstPagePreviewCache.kt`
  549, each with owner, reason and removal plan. The ceiling is a number the
  gate enforces (key matching alone does not): e.g. `PdfPageRepository.kt` at
  686 or 680 passes, 687 fails, at 500 or less the gate asks to remove the
  entry; going 680 -> 686 still passes (accepted for S2). Other size gates
  keep their key-only baseline (empty today).
- *`BeamUi.kt` exception:* exact path, S2 gate only, described as the existing
  token and adaptive layout rules file (`actionColumns`, `layoutFor`,
  `adaptivePolicyFor`), skipped without refactor; S1 may still gate it if its
  content changes.
- *S3:* the near-limit report lists S2 files of 450-500 lines inclusive
  (today 6: `DocumentsRepositoryImpl.kt` 493, `SignatureRepository.kt` 485,
  `DocumentEntityExtractor.kt` 480, `LayoutAwareFieldExtractors.kt` 467,
  `ReadablePdfCache.kt` 455, `DocumentTypeClassifier.kt` 451 — checks the
  first report only; the count may change later).
- *Criteria:* (1) JVM tests pin the boundaries 449 (nothing), 450 and 500
  (warn), 501 (violation needing an entry), and the ceiling cases above;
  (2) mutations red then green from an unmutated final run: a baseline entry
  removed, and a baselined file grown past its ceiling; (3) a stale entry (file
  at or under 500) fails with "remove the entry"; (4) the full kotlin gate
  passes and its console shows the 450-500 list; (5) Development Rules state
  the limit, the ceiling and the `BeamUi.kt` exception.
- *Out of scope:* any production file (no extraction in the four baselined
  files), the limits 400/120/8.
*Result:* merged 2026-11-21 as #308 (`3254bc05`, head `e4742859`, base
`d36aba89`, CI green, full kotlin gate green on the head). `NonUiFileSizeGate`
+ `nonUiSizeBaseline` (numeric ceilings 686/674/585/549; reasons and removal
plans written by the worker, shown to Rafael before merge); report section
"Non-UI files at 450-500" (6 files, as measured). Mutations red: ShareManager
entry removed, PdfPageRepository.kt at 687. Tests and docs only. One Sonnet
worker, 35 tool uses, ~106k, self-review.

**S3. Near-limit warning.** The size gates print, without failing, every gated
file at ≥ 90% of its limit, so a slice that touches one plans the extraction
in its own scope.

*S1 + S3 scope pinned 2026-11-21* (Rafael's "Tak, ruszaj" after a pasted
review checked on `origin/main` `3c2a9265`). One cycle, one PR, Light tier:
Sonnet worker, `/code-review medium` (production UI code moves), no QA agent,
no device. Measured: S1 newly catches only `OcrTextViewer.kt` (532 lines,
10 of 14 top-level declarations `@Composable`); `BeamUi.kt` has no
`@Composable` function and stays out.
- *S1 rule:* a production file is gated when (a) as today its name ends in
  `Screen.kt` or `Route.kt` and its text contains `@Composable`, or (b) more
  than half of its top-level declarations are `@Composable` functions, counted
  by PSI with `@Preview` functions left out of numerator and denominator.
  The definition goes into `BeamDocs_Development_Rules.md` -> Compose Rules.
- *Split:* `OcrRecognizedTextSurface`, `OcrTextBlockView`,
  `ocrEmptyBodyForStatus` and `buildHighlightedBlockText` move to a new file
  in the same package; `ocrViewerSubstatus` (one caller, `DocumentTextPanel`)
  stays `private` in `OcrTextViewer.kt`. Pure move, `internal` only where a
  cross-file call needs it, no behaviour or string change.
  `ColorMigrationGuardTest` (reads only `OcrTextViewer.kt`, asserts
  `highlightColor = palette.secondary` and `contentColor = palette.secondary`)
  assigns each assertion to the file that holds it and checks the forbidden
  colour roles in both files.
- *S3:* gated files of 360-400 lines and gated composables of 108-120 lines,
  inclusive, are listed without failing in the output of
  `codex_check.ps1 -Mode kotlin`; one line more is a violation. No warning for
  parameter counts: at a limit of 8 it would fire only at 8, with no lead time.
- *Criteria:* (1) JVM classification tests on inline sources: non-screen file
  mostly `@Composable` -> gated; `*Screen.kt` with `@Composable` -> gated;
  `*Route.kt` without `@Composable` -> not gated; exactly 50% -> not gated; a
  `BeamUi`-like file -> not gated; adding a `@Preview` does not change the
  result. (2) Mutation: restore the original viewer and delete the new file ->
  the gate fails with exactly `OcrTextViewer.kt` 532 > 400; green after the
  split, from an unmutated final run. (3) Existing `buildHighlightedBlockText`
  / OCR viewer tests and `ColorMigrationGuardTest` green. (4) The full kotlin
  gate passes and its console shows the near-limit list (expected today:
  `BottomNavScanAction.kt` 399, `PostScanReviewSessionRoute.kt` 390,
  `DocumentDetailRoute.kt` 389, `BulkActionBar.kt` 371, the remaining
  `OcrTextViewer.kt` if ≥ 360).
- *Out of scope:* the limits (400/120/8), the empty size baseline, S2.
*Result:* merged 2026-11-21 as #307 (`d36aba89`, head `8dbd3058`, base
`3c2a9265`, CI green, full kotlin gate green on the head). `ComposeFileGate`
(+ `TopLevelCounts` in `KotlinSourceAnalyzer`), `OcrTextViewer.kt` 532 -> 353
+ `OcrRecognizedTextSurface.kt` 202 (verbatim move, one `private` ->
`internal`), `SizeGateNearLimitReport` writes
`app/build/reports/size-gate-near-limit.txt`, printed by `codex_check.ps1`.
First list: 4 files (`BottomNavScanAction.kt` 399 — next change there needs an
extraction) and 12 composables at 108-120 lines. Mutation: exactly
`OcrTextViewer.kt` 532 > 400 red. Review: 4 nits, all rejected with reasons.
One Sonnet worker, 52 tool uses, ~144k.

### Phase Q: Quality and CI

**Q1. Lint for every module (DQ8).** Add a `lint {}` convention in
`build-logic` (`checkDependencies = true` on `:app`, or per-module lint tasks
in CI) and a one-time `lint-baseline.xml` that may only shrink.
`warningsAsErrors` for a short list (new API, missing translations, wrong
thread).

*Q1 remainder, scope approved 2026-11-21* ("zatwierdzam Q1 z pięcioma
wskazanymi regułami", with two corrections from a pasted review, both checked
in the code). #290 already lints every module in `codex_check` (`-Mode ui`,
`release`, `all`) and CI (`lintDebug`, `lintRelease`), so no
`checkDependencies`. Measured on `00205a06`, 22 Android modules: 0 errors, 119
warnings, 6 hints; no `lint {}`, baseline or `lint.xml` anywhere.
- One convention plugin in `build-logic`, applied by the library convention
  and by `:app`. Exactly five rules become errors: `NewApi`, `InlinedApi`,
  `MissingTranslation`, `MissingQuantity`, `WrongThread`. Every other rule keeps
  its current severity; no `checkOnly`, no global `warningsAsErrors`.
- `LintBaselineFixed` is an error, so a fixed entry that stays in a baseline
  fails the build. A hand-added entry is still caught only by diff review.
- Baselines hold only today's violations of the five rules: 24
  `MissingQuantity` in `:core:ui` (`many` missing in es/fr/it/pt) and 1
  `InlinedApi` in `:core:notifications`. Two files, no others. The six
  `TrustAllX509TrustManager` from the bouncycastle jar and all other warnings
  stay visible as warnings.
- Acceptance: `lintDebug` and `lintRelease` green in every module (`-Mode
  kotlin` skips lint), the full kotlin gate, CI. Mutations, not committed:
  a `NewApi` violation and a plural without `many` turn lint red; fixing one
  baselined issue turns it red with id `LintBaselineFixed`, and removing exactly
  that entry turns it green again.
- Out of scope: fixing the existing warnings (the `many` forms are a
  translation change, a separate slice), `:benchmark`, CI and `codex_check`.
- One Sonnet worker, self-review, no QA agent, no device.

*Result:* merged 2026-11-21 as #310 (`64eecdab`, head `4e92cba3`, base
`00205a06`, CI green) on Rafael's "Scal". `AndroidLintConventionPlugin`
(`beamdocs.android.lint`) applied by the library convention and `:app`; AGP 9
exposes `lint` as a property, so the plugin uses `lint.apply {}`. Baselines
`core/ui` (24 `MissingQuantity`) and `core/notifications` (1 `InlinedApi`),
set only where the file exists; lint does not create a missing baseline by
itself, so they were seeded empty, generated with `updateLintBaseline` and
filtered to the five ids. After: 0 errors, 94 warnings, 8 hints (two new
`LintBaseline` information hints), the same for `lintDebug` and `lintRelease`.
Full kotlin gate green. Mutations red as specified (M1 `NewApi`, M2 four
`MissingQuantity`, M3 `LintBaselineFixed`, green again after removing exactly
that entry). One Sonnet worker, 59 tool uses, ~105k. Q1 done.

**Q2. Dropped (2026-10-25).** CI already runs what `-Mode kotlin` runs:
`compileDebugUnitTestKotlin compileTestKotlin compileDebugAndroidTestKotlin`
(`.github/workflows/ci.yml`:76-77) and `testDebugUnitTest test` in every
module. Running instrumentation on a device is Q3. The only CI change left
from this area is the JDK alignment in T2.

**Q3. Instrumented smoke in CI.** First fix or quarantine the known androidTest
failures on A065 (memory note
`androidtest-preexisting-failures`). Then add a GitHub Actions emulator job or
Gradle Managed Device for a small suite: a fresh install creating v34, the
33 → 34 migration on a populated database (including its refusal on
non-empty transitional data), deletion transaction,
`.bdbak` round trip and scan-save. Nightly, not per PR, because of minutes.

*Decided 2026-11-22* (Rafael: "q3, pasuje twoja sugestia"): no CI emulator
job for now. The repository is private, so Actions minutes count against the
plan limit. Q3 becomes a local smoke script on the synthetic emulator
`BeamDocs_D0` (never A065) for the same small suite, run as a step of the
release gate. *Deferred 2026-11-22* (Rafael: "wdrożymy krótko przed
wydaniem"): built shortly before the release, not now; it is an item of the
release gate and an exit criterion in `docs/qa/release-qa-matrix.md` on
`codex/release-rollout-plan`. The suite list above predates schema 35.
Before the script is scoped, re-check on D0 that no library
androidTest is known red (none known since 2026-10-18) and re-check each suite
item against current `main`. Revisit a CI emulator job when the repository
becomes public or minutes stop being a constraint.

**Q4. Screenshot tests for shared components (optional, DQ8).** Compose
Preview Screenshot Testing on `:core:ui` and the document card, in light and
dark, PL and DE, at 100/150/200% font scale. It replaces part of the manual
font-scale QA and does not replace device QA.

**Q5. Coverage report (optional, DQ8).** Report only, no threshold, for
`:domain:*` and `:data:*`.

**Q6. Formatter (optional).** ktlint or ktfmt with Kotlin official style, as
one formatting commit, so later diffs carry only real changes.

*Decided 2026-11-25* (Rafael: "zostawimy to na koniec"): last, only when no code
branch is open. Checked on `main` `8954ad82`: no formatter and no `.editorconfig`,
1587 `.kt` files. Costs that set the timing: one commit over most files (add
`.git-blame-ignore-revs`), rebases of every open code branch, and the size gates
(S2 numeric ceilings, exact-match Compose baselines) re-measured in the same slice,
because formatting changes line counts. Recommended tool: ktfmt (fewer options,
fewer style debates than ktlint). One slice: format, blame-ignore file, gate numbers,
then a format check in `codex_check`.

### Phase H: Docs and repository hygiene

**H1. Read path.** Mark every closed plan's header `Closed — not part of the
default read path`. Keep `TASK_ROUTING.md` routing only to owner documents and
open plans. Files are not moved (see Constraints).

**H2. `security_scans/`.** The June 2026 scans describe code that has changed
since. Remove them from the tree (git history keeps them) after Rafael
confirms, and record the findings' status in
`BeamDocs_Security_Privacy_Architecture.md` if any are still open.

**H3. Small leftovers.** Fix the stale "Firebase" comment in
`gradle.properties` (no Firebase dependency exists). Each phase closes by
promoting its rules to the owner documents.

*Result (H1-H3, one slice):* merged 2026-11-21 as #309 (`00205a06`, head
`a2706fae`, base `3254bc05`, CI green) on Rafael's "Scal po zielonym CI".
H1: 23 closed plans in `docs/codex/` carry the marker; `docs/README.md` splits
open (Fill and Sign polish only) from closed, adds the missing List Entry Motion
entry, corrects the Fill and Sign polish status and marks the StrongBox ticket
as delivered by the envelope plan; `TASK_ROUTING.md` already routed only to
owner documents and now says when a plan is read. H2: Rafael chose "H1-H3
razem" after being told the deletion needs his yes; 48 files removed; no
finding was open (rescan at `3f0a2f85` cleared 1-7, BD-RESCAN-001 fixed and
test-guarded), recorded in the Security doc's Trust Layer section.
`PrivacyLoggingStaticTest` keeps `security_scans` in its skip list (harmless).
H3: comment fixed. Docs and one comment only, no Kotlin gate. Phase H done.

### Phase K: Module contracts (planned; grows with C0)

**Status:** planned 2026-10-26. K is not a precondition for C0 and does not
run as its own step before it. Each C0 slice adds its piece; the K1 gate lands
once at least two protected decisions are registered. The process rule is
already written down on branch `codex/change-impact-rules`: `AGENTS.md` ->
Default Task Protocol and Verification, `ACCEPTANCE_CRITERIA.md` -> Process
Completeness and Behavioral Evidence. Starting point: the dated snapshot
`docs/codex/CONTROL_INVENTORY_2026-10-26.md` (state of a6e90be0), which lists
each rule's mechanism, where it runs, what it misses and whether it blocks a
merge. Re-check a row before relying on it; the snapshot is not kept current.

**Problem.** Rules and owners are described, but spread over the owner
documents, and only some of them are tied to tests. For example, deletion
through `DeleteDocumentUseCase` and `DocumentDeletionCoordinator` is
documented, but nothing lists which implementation owns each protected
decision. The C0 findings are the cost: an OCR status write in the data layer
undoes a Save (C0.1), the rename tests cover legacy paths only (C0.1a), a
cleanup bypasses the deletion owner (C2), and the OCR enqueue policy exists in
three copies (C3). Counts of fakes or test files are not evidence of weak
coverage by themselves; scenarios and assertions are.

**K1. Protected-decision registry.** One table: protected decision -> owning
implementation -> tests that prove it. Its gate blocks a second implementation
of the rule and any path that bypasses the owner, as `documentDeletionOwners`
already does for `DocumentDeleter`. It never limits how many callers use the
owner. *Measured:* protected decisions with a registered owner and a gate;
target: every protected area listed in `AGENTS.md`.

*K1 first slice (inventory), scope approved 2026-11-21* ("Tak, ruszaj K1",
after a pasted review whose points were checked on `64eecdab`). No registry
exists; individual owner gates do (deletion owners in
`ModuleDependencyDirectionTest`, `DispatcherOwnershipTest`,
`WallClockOwnershipTest`, `RevisionArtifactOwnershipTest` (a Room behaviour
test in `:data:documents` androidTest), `DetailBackOwnershipTest`,
`SharedSurfaceOwnershipTest`, `PostScanPreviewSessionOwnerTest`,
`WorkerClassNameContractTest`, the release billing boundary, the cancellation
zero gate).
- New `docs/codex/PROTECTED_DECISION_REGISTRY.md`, linked from `AGENTS.md`
  (Protected Areas) and `docs/README.md`. One row per protected decision; one
  of the 18 areas in `AGENTS.md` may have several rows with different owners.
  Columns: area, decision, owning implementation, what the gate detects, the
  test that proves the behaviour, where it runs (JVM, androidTest, manual). A
  gap is written as `none` with a reason; no shared "covered" label. Bypass
  protection counts for a decision only when its gate actually detects that
  violation.
- A JVM validator next to the `:app` architecture tests: every area in the
  `AGENTS.md` list has at least one row, every named file and test exists, an
  empty cell without `none` fails. The registry and `AGENTS.md` are declared
  as test task inputs, so a table-only change does not leave the test
  UP-TO-DATE.
- `scripts/ci_docs_only_change.sh` treats the registry and `AGENTS.md` as
  read by tests, so a PR that changes only the table runs the full CI.
- Done when every area is accounted for, every gap is explicit and the named
  files and tests exist. Mutations, not committed: a removed area row, a
  missing file or test, an empty cell without `none` turn the validator red;
  the CI script answers "full run" for a registry-only diff.
- Out of scope: new gates for the gaps found (later slices, the first K3
  among them), K2 wording (a small commit with the next behaviour slice), Q3.
- One Opus worker, self-review, no QA agent, no device.

*Result:* merged 2026-11-22 as #311 (`4ead93e3`, head `63c2509f`, base
`64eecdab`, CI green) on Rafael's "Scal". Registry: 49 decisions across the 18
areas, 28 with a gate that detects a bypass, 31 with a behaviour test, the rest
`none: <reason>`; partial gates say what they miss.
`ProtectedDecisionRegistryTest` checks areas, paths, `path#function` targets
and empty cells (it cannot check that a gate detects what its cell claims; the
worker read each gate). `PROJECT_HARNESS.md` docs-only sentence updated too.
Mutations red as specified; table-only change re-ran the test without
`--rerun-tasks`; the CI script returns a full run for registry-only and
AGENTS.md-only diffs. One Opus worker, 121 tool uses, ~216k.
Gaps for later K1/K3 slices: no second-implementation gate for the Pro
entitlement source, the Free limit, the post-scan save, folder decision and
learning, backup write and restore commit, the App Lock/secure-window decision
and `FLAG_SECURE`, signature writer/limits/gestures, reminder notification
content, the Detail Back handler, the session creator; no gate for broad
storage permissions or non-Firebase telemetry SDKs; removing the
`FLAG_DEBUGGABLE` check of the debug Pro override is undetected and untested;
`LocalProAccessManager` and `PrivacyLogger` have no unit tests; no test for
which destructive actions confirm, the signature source panel, analytics event
meaning, a write race against a Save, runtime role identity, scan-to-open end
to end, or the window flag (device only); migrations, artifact refs, device
backup and signing gestures are androidTest only (CI compiles them).
*Decided 2026-11-22* (Rafael, "Odłóż do wydania"): the debug Pro override gap is not closed by a test. The override will not be in the release build: at release preparation it is removed from release or moved to `src/debug` (with a release no-op binding covering `benchmarkRelease`/`nonMinifiedRelease`), together with the pending Free/Pro plan. Until then `LocalProEntitlementDebugController` stays in `src/main` and its runtime `FLAG_DEBUGGABLE` check is the only guard; nothing has shipped. Release-preparation item, next to SEC4/DQ9.

*K1 release privacy gate, scope approved 2026-11-22* (Rafael: "Tak, ruszaj
K1", base `c725a5f8`). Closes the registry gaps "no gate for broad
storage permissions or non-Firebase telemetry SDKs" by checking what actually
ships, not only the source files.
Measured on `c725a5f8` (temporary detached worktree, removed):
- Merged release manifest
  (`processReleaseMainManifest`): exactly 5 permissions: `POST_NOTIFICATIONS`,
  `RECEIVE_BOOT_COMPLETED`, `WAKE_LOCK`, `FOREGROUND_SERVICE`,
  `com.rafaelpaula.beamdocs.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`. The last
  three come from libraries (expected: WorkManager and `androidx.core`; the
  worker confirms the source of each). No storage permission, no `INTERNET`,
  no `ACCESS_NETWORK_STATE`. Registry row "No broad storage permission; the
  manifest declares only notification and boot permissions" is therefore
  imprecise about the merged manifest and is corrected in this slice.
- `releaseRuntimeClasspath`: Firebase (`firebase-annotations`,
  `firebase-components`, `firebase-encoders`, `firebase-encoders-json`) and
  DataTransport (`transport-api`, `transport-backend-cct`, `transport-runtime`)
  are present, entered only from ML Kit (`com.google.mlkit:common`,
  `language-id`, `language-id-common`, `vision-common`,
  `play-services-mlkit-document-scanner`,
  `play-services-mlkit-text-recognition-common`). This is the documented
  exception (Security and Privacy Architecture, Roadmap "ML Kit is the only
  accepted source"), so a plain group ban would be red on day one. Google Play
  services artifacts: `play-services-base`, `-basement`, `-tasks`,
  `-mlkit-document-scanner`, `-mlkit-text-recognition`,
  `-mlkit-text-recognition-common`. 26 non-`androidx` groups in total; no
  OkHttp on `main` (Coil 3 without a network module).

Scope:
1. A build-logic convention plugin (`beamdocs.release.privacy`) applied by
   `:app`, registering one verification task for the `release` variant that
   reads the variant's merged manifest through the AGP artifacts API and the
   resolved `releaseRuntimeClasspath` graph. One implementation site for the
   rules; each allow-list entry carries a reason.
2. Permissions: the merged release manifest's permission set must equal an
   allow-list (the 5 above). Exact match, so a new permission from any library
   is red, and a gate that reads an empty or wrong file is red too.
3. Dependencies, also fail-closed:
   - every resolved module's group is in a group allow-list (the 26 groups
     plus `androidx.*`), so an unknown SDK is red without naming it in advance;
   - inside `com.google.firebase`, `com.google.android.datatransport` and
     `com.google.android.gms`, the artifact set must equal the lists above;
   - every edge into a Firebase or DataTransport artifact from outside those
     two groups comes from `com.google.mlkit:*` or
     `com.google.android.gms:play-services-mlkit-*`.
4. Wiring: the CI step "Compile and lint the release variant" and the
   `codex_check` `privacy` and `release` modes run the task. It needs only
   manifest merging and dependency resolution, no R8.
5. Docs: registry rows for network permissions, cloud telemetry and broad
   storage permissions point at the new gate (and the storage row is corrected);
   Security and Privacy Architecture names the gate in the ML Kit paragraph;
   COMMANDS lists the task. A dependency-day note: an ML Kit or Play services
   update that changes the restricted sets turns the gate red on purpose and
   needs a reviewed allow-list change.
- Mutations, not committed, each red: a storage permission added in a library
  module's manifest; `tools:node="remove"` dropped from `INTERNET`;
  `firebase-analytics` added to `:app`; an unknown-group SDK (for example
  `io.sentry:sentry-android`) added; a Firebase artifact added directly to
  `:app` (bypassing ML Kit); the task pointed at an empty manifest. Each green
  again after the revert.
- Out of scope: K3a; `debug`, `benchmarkRelease` and `nonMinifiedRelease` (not
  shipped); what ML Kit does with DataTransport at runtime (documented
  exception, unchanged); removing any existing dependency or permission;
  `PrivacyBaselineConfigTest` stays as the source-level check.
- Protected areas touched: privacy/security behaviour and permission flows,
  as a gate only; no app behaviour change.
- One Opus worker (medium), independent `/code-review medium`, no QA agent
  (no app behaviour change; the mutations are the evidence), no device.
  Tightened at start from "Sonnet, self-review": `WORKER_BRIEF.md` puts
  privacy work in the Full tier and never lets a model below Opus write it.

*K1 release gate built 2026-11-22* as PR #316 (head `98771e5f`, base
`c725a5f8`); merged 2026-11-22 as `4fe21321` on Rafael's "Sprawdź CI i
scal" after CI was green on that head. Variant A (Rafael: "Zatwierdzam wariant A"): `ProtectedDecisionRegistryTest`
accepts a Gradle gate only through an explicit file list (today only
`ReleasePrivacyRules.kt`), and an unrelated file in the same directory is still
rejected. The task runs in the CI release step and in `codex_check` `privacy`,
`release` and `all` (once); not in `kotlin` (Rafael: keep it that way).
Mutations m1-m6 red, green after revert. Documented as undetected: `files(...)`
dependencies and a new artifact inside an allowed group. Evidence
`BeamDocs/tmp/k1-release-privacy-worker`. One Opus worker, ~55 turns.
*Follow-up K1b (small, not started):* negative cases for an unresolved
dependency and an unreadable manifest in the release gate.

*K1b scope approved 2026-11-22: variant A* (Rafael: six separate real-build
trials, green -> red -> green, are enough evidence; return to B only if a trial
finds a defect or shows a gate path cannot be checked reliably through Gradle).
Recording rules from the approval: if u1 stops at manifest merging, the release
is proven blocked but the gate's own "dependency X is unresolved" message stays
unverified and is reported so; for r1-r5 the full log is searched for an
absolute path and the user name, and a path printed by Gradle before the parser
runs (e.g. r5) is a separate finding with the source of the message. Results
go in this plan; the registry changes only if a finding needs it.
Read on `origin/main` `3459d50d`: both paths exist but were never exercised.
`ReleasePrivacyRules.readManifestPermissions` returns a `Result` (namespace
aware, DOCTYPE disallowed, secure processing; `require` for a missing
`<manifest>` root or an empty `android:name`), and `verify()` turns a failure
into "merged release manifest is unreadable: <reason> (rule: fail closed)",
where the reason is our own `require` message or only the exception class name,
because parser and I/O messages can carry absolute paths.
`toReleaseGraph` collects `UnresolvedDependencyResult`, and
`dependencyViolations` reports "dependency X is unresolved".
Open question the slice answers: with an unresolvable coordinate, Gradle may
fail earlier (manifest merging resolves the same graph), so the gate's own
message may never show. The build is red either way; the slice records which
failure fires.

Cases, each red, each green again after revert:
- u1: an unresolvable coordinate (for example `com.example:missing:1.0`)
  added to `:app` release; record whether the gate or an earlier task fails.
- r1: malformed XML; r2: a DOCTYPE declaration; r3: a root other than
  `<manifest>`; r4: a `<uses-permission>` without `android:name`; r5: the
  manifest file missing. Each fails with the fail-closed message, and no
  failure output contains an absolute path or a user name (privacy check).

Two ways to keep the evidence (the decision for Rafael):
- **A (recommended):** temporary mutations only, as in K1 (same fixture
  approach as m6), logged under `tmp/`, results recorded here and in the
  registry row note. No code change unless a case does not fail closed or
  leaks a path; such a fix is reported first.
- **B:** permanent JVM tests for `ReleasePrivacyRules` in `build-logic`
  (r1-r5 as unit tests, u1 as a graph-model test), plus running build-logic
  tests in CI and `codex_check`. Lasting coverage, but new test
  infrastructure for a path that only fires when the build is already broken.
- Out of scope: new rules, changes to the allow-lists, `files(...)`
  dependencies, new artifacts inside allowed groups.
- One Sonnet worker (A: mutations and docs only) or Opus (B: code), self-review
  for A, `/code-review medium` for B; no QA agent, no device.

*K1b done 2026-11-22* (trials on detached `origin/main` `3459d50d`, nothing
committed; every trial green -> red -> green; evidence `BeamDocs/tmp/k1b-worker`):
- u1 unresolvable `com.example:missing:1.0`: the build stops at
  `:app:processReleaseMainManifest` ("Could not find ..."), before the gate.
  Release proven blocked; u1 alone does not verify the gate's message. u1b
  (same dependency, manifest input repointed to a copy of the real merged
  manifest) reaches the gate: "dependency com.example:missing:1.0 is unresolved
  (rule: the release graph must resolve completely)". Verified.
- r1 malformed XML and r2 DOCTYPE: "unreadable: SAXParseException (rule: fail
  closed)"; the JDK parser also prints "[Fatal Error] <basename>:line:col" to
  stderr (basename only). r3 wrong root and r4 permission without name: the
  gate's own `require` messages. No absolute path or user name in any of them.
- r5 missing file: Gradle's input validation fails `:app:verifyReleasePrivacy`
  before the task action runs, and prints the absolute path (with the user
  name) plus a problems-report link. Source is Gradle, not the gate; it only
  appears when the AGP merged-manifest output is missing, i.e. an already
  broken build. Recorded, not fixed.
- No defect found, so B (build-logic tests) is not needed; the registry is
  unchanged. One Sonnet worker, 22 tool uses.

**K2. Minimal contracts for touched modules.** Written when a slice first
changes a module's behavior, in the owner document for its concern: purpose,
invariants, consumers, and the tests that prove each invariant. Current code
is not automatically the intended contract; behavior that neither an owner
document nor Rafael confirms is marked as observed. A check that each listed
test exists is a completeness check only. *Measured:* C0-touched modules with
a contract; every invariant backed by a behavior test, and for a bug fix by a
test that failed before the fix.
*Status 2026-11-21:* the rule already applies by hand (`ACCEPTANCE_CRITERIA.md`
Process Completeness, `REVIEW_CHECKLIST.md`), and Development Rules describes
module responsibilities. Left: add the four fields (purpose, invariants,
consumers, tests) to that rule and apply it in the next behaviour slice.
*Done 2026-11-22* (PR #320, merged as `fe6f743d`, head `16fced98`): the four
fields are in `ACCEPTANCE_CRITERIA.md` Process Completeness and in
`REVIEW_CHECKLIST.md`. Not checkable automatically; review applies it.
*K2 audit 2026-11-24:* none of PRs #321-#330 (SEC2c-SEC2h-b) wrote a contract in the
four fields. Contracts exist as prose in the privacy doc and Project Memory and as
KDoc; only #321 and #329 name a contract in the PR body; no owner document has a
place for contracts in this shape. Cause: only the review checks the rule,
`WORKER_BRIEF.md` brief fields do not name it, and the coordinator's briefs left it
out. SEC2i gets it in its own PR (added to the running worker). Rafael ("Tak",
both, after SEC2i):
- **K2a, backfill (docs only):** four-field contracts, in their owner documents, for
  the areas changed since 2026-11-22: commit journal (committer, recovery, live
  intents), scan finalize, staged session, delete-by-end-state, startup leftover
  sweeps, restore staging. Existing tests are mapped to invariants; behaviour no
  owner document or Rafael confirms is marked "(observed)".
- **K2b, enforcement:** a "Contract" field in `WORKER_BRIEF.md` brief fields, a
  required "Contract and impact" section in the PR body, and a light check in
  `codex_check` that a PR changing production code has that section (presence
  only, not content).

*K2a merged 2026-11-24* as PR #333 (`8d95d97e`, head `2fdf7ff3`, base `a007be5f`,
[skip ci] merge subject) on Rafael's "Scal"; docs only, done in the coordinator
session (no worker). Seven four-field contracts: in `BeamDocs_Project_Memory.md`
the commit journal (committer, recovery, live intents; 11 invariants) and
`PendingScanSessionCreator` (staged session, 6); in
`BeamDocs_Security_Privacy_Architecture.md` `PendingScanDocumentWriter` (finalize,
9), `SecureDocumentStore.deleteArtifact` (end state, 5), `ProcessLeftoverOwner`
(startup sweep, 8), `RestoreStagingRuns` (6) and the SEC2e3 signature PNG write
(6, added on Rafael's "Tak, dopisz SEC2e3"). Marked "(observed)": validation
before storage work, finalize's existing-row and lost-race answers, its
`PdfUnavailable`/`NotWritten` mapping, the readable-cache drop on a failed
delete. No test, review only: one shared `LiveCommitIntents`, finalize's only
log, the count-only sweep log, an `encryptStreaming` writer keeping the stream,
the cipher tag on a failed streaming write. A script matched every cited test
name to an `@Test` function in the repo (existence only). Not covered: SEC2a and
SEC2b (merged before the K2 rule).

*K2b merged 2026-11-24* as PR #334 (`1db2d542`, head `821d2a62`, base `8d95d97e`,
[skip ci]) on Rafael's "Scal". `codex_check.ps1 -Mode pr [-PrNumber <n>]` reads
the PR through `gh` and fails when a changed path lies under `src/main/` and the
body has no `## Contract and impact` heading (presence only; it skips
`git diff --check`). It runs after `gh pr create` (worker) and before a merge
(coordinator); the pre-PR gate cannot see a PR body. `WORKER_BRIEF.md` field 8
"Contract" (old field 8 is 9); `ACCEPTANCE_CRITERIA.md`, `REVIEW_CHECKLIST.md`,
`GIT_WORKFLOW.md`, `COMMANDS.md` name the section and the mode. Proven on real
PRs: #329 and #330 exit 1, #331 and #332 exit 0, #333 not required; a branch
without a PR fails. Limits: nothing runs it automatically (CI does not call it),
and only `src/main/` counts as production code. Both branches and worktrees
removed, local and on origin.

**K3. Shared contract tests for test doubles.** One abstract suite per
contract, run against both the production implementation and the shared fake,
so a fake cannot drift from production. Starts with the `DocumentsRepository`
roles in B1. *Measured:* fakes covered by a contract suite out of all fakes
of that contract.

*Re-planned 2026-11-22* (Rafael chose the K1 release privacy gate first, after
a pasted review checked on `c725a5f8`). B1 kept fakes local to their tests, so
the `DocumentsRepository` start is gone. The first K3 candidate is
`SecureDocumentStore` (one production implementation, about 19 test doubles in
14 files and 6 modules by a rough grep), but its risk is smaller than first
stated: `EncryptedSecureDocumentStoreTest` already proves a text artifact is
encrypted, readable and deletable by ref, and `DocumentsRepositoryImplTest`
already fails if raw text instead of the ref reaches the DAO. The real gap is
the interface defaults (`saveTextArtifact(...) = text`,
`readTextArtifact(ref) = ref`, and the other defaulted members) that a new
store would inherit silently. **K3a, narrow, after the K1 release gate:**
text-artifact save, read and delete become abstract; every direct test double
is adjusted in the same slice so it compiles on its own; a double used only
for PDFs fails the test with a clear message on an unexpected text-artifact
call; the legacy read path in `SecureTextArtifactFiles.read` (a value that is
not an encrypted file is returned as stored text) stays unchanged. No shared
fake and no `testFixtures` until several tests need the same behaviour. The
other defaulted members are counted in the K3a scope, not assumed.

*K3a scope approved 2026-11-22* (Rafael: "Zatwierdzam K3a do budowy", with
the three refinements below; base `4fe21321`).
Measured on `origin/main` `4fe21321`:
- `SecureDocumentStore` has 9 members with a default body:
  `saveTextArtifact = text`, `readTextArtifact = ref`, `deleteTextArtifact =
  Unit`, `cleanupExpiredCaches = Unit`, `openReadablePdfScope = null`,
  `artifactPath = null`, `copyArtifactToStorageKey = Failed`,
  `plaintextSizeOf` = file length, `readableThumbnailPath` = identity. One
  production implementation, `EncryptedSecureDocumentStore`, overrides all 9.
- Production calls the text members only from `DocumentsRepositoryImpl`
  (save, read via `documentStore::readTextArtifact`, delete) and
  `DocumentDeletionCoordinator` (delete).
- 12 hand-written test doubles implement the interface directly:
  `PdfViewerSessionManagerTest`, `ShareManagerTest` (2),
  `ExternalPdfBackupWriterTest`, `CommitBdbakRestoreUseCaseTest`,
  `RunAutoRestoreUseCaseTest`, `RunEncryptedBackupUseCaseTest`,
  `A4CopyRegistrarTest`, `DocumentDeletionCoordinatorTest`,
  `data/documents` `FakeSecureDocumentStore.kt`, `OcrWorkProcessorTest`,
  `DocumentDetailViewModelTest`. Only `DocumentDeletionCoordinatorTest`
  overrides a text member today (`deleteTextArtifact`). 3 doubles delegate
  (`object : SecureDocumentStore by store`) and about 18 test files use a
  Mockito mock; neither needs a change.
- Overrides of the other 6 defaults among the 12 doubles: `artifactPath` 6,
  `copyArtifactToStorageKey` 5, `openReadablePdfScope` 1, `plaintextSizeOf` 1,
  `cleanupExpiredCaches` 0, `readableThumbnailPath` 0.

Scope:
1. `saveTextArtifact`, `readTextArtifact` and `deleteTextArtifact` lose their
   default body. `EncryptedSecureDocumentStore` and the legacy read path in
   `SecureTextArtifactFiles.read` stay unchanged; no production behaviour
   change.
2. Each of the 12 doubles implements the three members in the same slice. A
   double whose subject never stores text fails the test on any call with one
   clear message ("text artifact call on a PDF-only test double"). A double
   whose subject does use text gets an explicit in-memory implementation whose
   ref is not the text. Which doubles need which is found by running their
   tests, not assumed.
3. A small guard test in `:core:storage` fails when any of the three members
   gets a default body again (JVM reflection: the interface method is not a
   default method).
4. The other 6 defaults stay. Making them abstract would add about 50
   throwing stubs, against B1's stub reduction, and their defaults fail safe
   for the current single implementation. Two are recorded as risks for any
   future second store: `cleanupExpiredCaches = Unit` would leave decrypted
   readable copies, and `readableThumbnailPath` = identity would hand out the
   encrypted file.
5. Registry: no row covers OCR text at rest today (the nearest, "PDF storage
   writes go through the encrypted document store", is about PDFs). Add one
   privacy row: OCR text artifacts are stored encrypted through explicit store
   members; owner `EncryptedSecureDocumentStore`; gate = the guard test;
   behaviour = `EncryptedSecureDocumentStoreTest#text artifacts are encrypted
   readable and deletable by ref`.
- Acceptance: the kotlin gate green once; the guard test green; test count
  not lower than on `main`. Mutations, not committed, each red: a default body
  restored on `saveTextArtifact` (guard test); a temporary text call added in
  the subject of a PDF-only double, e.g. `ShareManager` (that test fails with
  the message); `DocumentDeletionCoordinatorTest`'s double made a no-op on
  delete (an existing deletion test fails, or the gap is reported).
- Refinements at approval:
  - Behaviour is chosen per member, not per double. The
    `DocumentDeletionCoordinatorTest` double keeps its recording
    `deleteTextArtifact` (`textDeleted`); its save and read fail as unexpected.
    The no-op-delete mutation must turn red a named test there (for example
    `every OCR value goes to deleteTextArtifact and none to deleteArtifact`).
  - The guard test is first run against the unchanged interface and must be
    red, naming all three members; only then are the defaults removed. If it
    is green on today's code, the detection (`Method.isDefault` under this
    project's Kotlin JVM-default mode) is fixed before going on.
  - The registry row names the exact violation the gate detects: "a default
    body restored on one of the three text members". The behaviour column
    stays the production store test; legacy inline values are already covered
    by `SecureTextArtifactFilesTest#an inline value is returned unchanged`.
  - The other 6 stay out: the production store overrides all of them
    (`plaintextSizeOf`'s default would return the on-disk, encrypted length).
- Out of scope: the other 6 defaults, a shared fake, `testFixtures`, Mockito
  mocks, delegating doubles, K1b.
- Protected area: privacy (OCR text at rest), tests and interface only. One
  Opus worker (medium), independent `/code-review medium`, no QA agent (no
  production behaviour change; the mutations are the evidence), no device.

*K3a merged 2026-11-22* as PR #317 (`3459d50d`, head `04556c40`, base
`4fe21321`, CI green) on Rafael's "Sprawdź CI i scal". Guard `SecureDocumentStoreTextContractTest` (checks `Method.isDefault`
and `DefaultImpls`) was red on the unchanged interface naming all three
members, green after. All 12 doubles throw on every text member except
`DocumentDeletionCoordinatorTest`, which keeps its recording delete: no
subject under test calls a text member, so no in-memory implementation was
needed. Mutations m1-m3 red (m3: 3 of 23 tests, including the named one).
Kotlin gate green; `@Test` count 3412 -> 3413. Review: two nits rejected
(owner file, `unsupported()` helper), `plaintextSizeOf`/`readableThumbnailPath`
fail-open defaults noted as pre-existing. Evidence `BeamDocs/tmp/k3a-worker`.
One Opus worker, ~30 turns.

### Phase SEC: Security and lifecycle evidence (planned; grows with C0)

**Status:** planned 2026-10-26, on the same terms as phase K: grown by the C0
slices, never a precondition for them. Its starting point is the same
snapshot, `CONTROL_INVENTORY_2026-10-26.md`, sections D and "Main gaps".
Neither K nor SEC makes the app secure
through documentation or static checks. They make missing evidence visible;
correctness comes from the behavior tests each fix adds.

**SEC1. Impact note on every behavior change.** In effect through the
`codex/change-impact-rules` rules once merged: affected data, boundaries,
failure modes and verification, or why no relevant impact is expected. This is
process completeness, not a gate. *Measured:* by hand in review, slice reports
and PRs that carry the note.

**SEC2. File-lifecycle tests.** For each file family the app writes (staged
scans, thumbnails, readable caches, backup staging, export temp files, legacy
deletion payloads): tests for write, abandon, cancel, failure, restart and
cleanup, and that files still in use survive. A directory registry may back
this as a structural check, but alone it would not have caught C0.2: the
staged PDF sat in an allowed directory and was never released. Starts with
C0.2. *Measured:* file families with the full lifecycle suite out of all
families.

Known gaps from C0.1 (2026-10-26): no sweep releases orphaned files in
`SecureThumbnails` (thumbnail repair keeps the file when the read-back after a
failure fails, and logs `thumbnail_repair_release_failed` when a release does
not take), and `deleteArtifact()` confirms nothing, so callers must check
`exists()` themselves. Both belong to the thumbnail family's lifecycle suite.

*Diagnosis 2026-11-22 (read-only, `origin/main` `3459d50d`)* of the B2 device
finding "after a PostScan discard the pending thumbnail file stays on disk
although its registry row is `DELETED`" (B2 device steps (b); a second such
file from 2026-11-19). Mechanism from the code, not yet reproduced by a test:
1. Finalization (`PendingScanDocumentRegistrar` -> `finalizeIfUnclaimed`)
   writes the adopted thumbnail ref into both `documents.thumbnailUri` and
   `pending_scan_sessions.thumbnailRef`. No production code reads the session
   column afterwards except cleanup (which skips it when `documentId != null`)
   and the owner check below.
2. `DiscardPendingScanSessionUseCase` deletes the document first and the
   session second. The deletion transaction moves the thumbnail ref to
   `DELETED` and journals it; the tail calls
   `ArtifactCommitJournalRecovery.retireReserved`, whose `claim` asks
   `ArtifactOwnerReferenceDao`, which also counts
   `pending_scan_sessions.thumbnailRef`. The session still names the ref, so
   the answer is `OWNED`: the journal row is closed and the file is left.
3. `deleteSession` then keeps the thumbnail because `documentId != null`
   ("the document owns it"). Nothing names the file any more; no sweep exists
   for `SecureThumbnails` (the known gap above).
The same path applies to deleting any scanned document while its `FINALIZED`
session is still kept (`FINALIZED_RETENTION_MILLIS` = 1 day), and plausibly to
a thumbnail replaced within that day (revision save, repair). The PDF is not
affected: the session holds only its staged ref. The orphan is the encrypted
copy (written by `copyArtifactToStorageKey`), so it is unreadable without the
Keystore key, but a deleted document leaves data on the device.

*SEC2a scope approved 2026-11-22* (Rafael: "Tak, ruszaj SEC2a"; from a colleague's review that Rafael
passed on, points checked on `3459d50d`). A release
precondition: a deleted document must not leave its thumbnail behind.
One ownership rule: **a session owns its thumbnail only while `documentId` is
null.** The condition uses `documentId`, not the status, because a discard
sets `DISCARDED` (`updateStatus` leaves `documentId` alone) before the
document is deleted.
1. `PendingScanSessionDao.finalizeIfUnclaimed` stops copying the adopted
   thumbnail ref into the session: it sets `thumbnailRef = NULL`;
   `PendingScanDocumentRegistrar` no longer passes it. The document is the only
   owner. No schema change; the column stays.
2. `ArtifactOwnerReferenceDao.pendingScanSessionsReference` becomes
   `stagedPdfRef = :ref OR (thumbnailRef = :ref AND documentId IS NULL)`, so
   sessions written by an earlier build (both columns naming the same ref)
   no longer block deletion. This query is the only owner check
   (`RoomArtifactCommitJournalStore.claim`); its KDoc is updated.
3. Session cleanup is unchanged (`deleteSession` / `releaseExpired` already
   leave the thumbnail to the document when `documentId != null`).
Acceptance, on `BeamDocs_D0` with real Room (`:data:documents`
androidTest) unless stated:
- A1 (red before the fix): an old-shape row pair (session with `documentId`
  and `thumbnailRef` = the document's `thumbnailUri`, a synthetic encrypted
  thumbnail on disk, its path recorded before the call). Deleting the
  document through `DocumentDeletionCoordinator` while the session exists,
  then deleting the session, leaves no file at that path. `DELETED` in the
  registry is not enough: it already passes today.
- A2 (regression guard): cleanup of a `FINALIZED` session whose document
  still exists keeps the document's thumbnail file and `thumbnailUri`.
- A3: a new finalization writes `documents.thumbnailUri` and leaves
  `pending_scan_sessions.thumbnailRef` null (`PendingScanDocumentRegistrar`
  androidTest).
- A4: the owner check still protects a session's staged PDF and a thumbnail
  of a session without `documentId` (DAO test).
- Mutations, not committed: the old owner query restored -> A1 red; the
  `documentId IS NULL` condition dropped so a session never owns a thumbnail
  -> A4 red; finalize writing the ref again -> A3 red.
- Kotlin gate green; `connectedDebugAndroidTest` for `:data:documents` on D0
  green.
- Out of scope: removing files already orphaned on devices (own, checkable
  step later), dropping the column (schema), the staged-PDF rules, a
  `SecureThumbnails` sweep.
- Protected areas: destructive flow and scan/save semantics, behaviour
  change. Full tier per `WORKER_BRIEF.md`: Opus worker (medium), QA agent
  (Opus, medium) with scenarios before the build, `/code-review medium`,
  emulator D0 only, never A065.

*SEC2a merged 2026-11-22* as PR #318 (`e0f6970f`, head `a86d9d6d`, base
`3459d50d`, CI green) on Rafael's "Sprawdź CI i scal". Production change: `finalizeIfUnclaimed` sets `thumbnailRef = NULL`;
the owner query is `stagedPdfRef = :ref OR (thumbnailRef = :ref AND documentId
IS NULL)`. New `FinalizedSessionThumbnailOwnershipAndroidTest`: on unchanged
code 3 of 5 red (both A1 paths, the A4 rule), green after; A2 guards green
before and after. Mutations m1-m3 red. Kotlin gate green and
`:data:documents:connectedDebugAndroidTest` 132/132 on `BeamDocs_D0` (on
`903d8fa4`, before a review commit touching a KDoc and the test file; affected
classes 14/14 after it). QA PASS 10/10 on `adcbdb0a`; S3 (recovery after a
killed tail) and S4 (cancellation after the deletion commit) proved only by a
throwaway QA test (`BeamDocs/tmp/sec2a-qa/check/QaSec2aThrowawayAndroidTest.kt`),
S10 (revision save within retention) only through the shared claim path.
On Rafael's "Tak, dodaj do PR" S3 and S4 became committed tests in
`FinalizedSessionThumbnailOwnershipAndroidTest` (head `a86d9d6d`): with the
old owner query 5 of 9 red (S3, S4, both A1, A4), 9/9 green on D0 after.
Not fixed: thumbnails orphaned by earlier builds; a session that held its own
thumbnail before finalization loses it unreleased (pre-existing, no
production writer). Thumbnail repair is not a replacement path (it returns
early for a registered ref). Evidence `BeamDocs/tmp/sec2a-worker`,
`BeamDocs/tmp/sec2a-qa`.

*SEC2b scope approved 2026-11-22* (Rafael: "Tak, ruszaj SEC2b"; base
`e0f6970f`): remove the thumbnail files earlier builds orphaned. Read on
`origin/main` `e0f6970f`:
- `SecureThumbnails` holds two name shapes. An adopted artifact is
  `<storageKey>.bdthumb`, and the key is `dthumb-<artifactId>`
  (`ArtifactStorageKeys.of`). `generateThumbnail` writes encrypted render
  sources as `<sanitized base name>.bdthumb`, deleted after a commit only best
  effort; an interrupted copy can leave `*.tmp`.
- A SEC2a orphan is a `dthumb-<id>.bdthumb` file whose registry row is
  `DELETED`, that no owner column names and that has no open journal row.
- Retired registry rows are never pruned today (`pruneRetired` has no
  production caller), so the `DELETED` row is still there as evidence.
- Pattern to follow: `OrphanTextArtifactSweep` (store listing in `:core:storage`,
  grace window 5 min, batch 24, `ArtifactReaderGate`, counts only), run by
  `ArtifactMaterializationWorker`.

Scope:
1. `OrphanThumbnailSweep` next to `OrphanTextArtifactSweep`, run by the same
   worker after commit recovery. It lists only `dthumb-<id>.bdthumb` files
   written before now minus the grace window and deletes a file only when all
   hold: the registry row exists and is retired (`DELETED`/`EXPIRED`); no owner
   names the ref (the same `ArtifactOwnerReferenceDao` checks, SEC2a rule); no
   open journal row for the artifact; the reader gate is idle. Deletion is
   confirmed by `exists()` afterwards.
2. Everything else stays and is only counted: a key-shaped file with no
   registry row or a live state, a name-shaped render source, a `*.tmp`.
   Whether those go is a later decision, made from the counts.
3. Output is counts only (removed, kept per reason) in the worker's `Data`;
   no file names, paths or ids in logs (render-source names can derive from
   document names).
4. A note in Development Rules (or the artifact doc) that pruning retired
   registry rows must not land before this sweep has run, because a pruned row
   turns an orphan into "unknown".
Acceptance:
- JVM tests per decision branch; `:data:documents` androidTest on an emulator
  with real Room and the encrypted store: an old `DELETED`, unowned, unjournalled
  thumbnail is physically removed; each kept case stays on disk (owned by a
  document, owned by a session without `documentId`, `REGISTERED`, open
  journal row, younger than the grace window, no registry row, name-shaped,
  `*.tmp`) and is counted under its reason.
- Mutations, not committed, each red: state check dropped; owner check
  dropped; journal check dropped; grace window dropped.
- Kotlin gate green; connected `:data:documents` green on the emulator.
- Phone step, only on Rafael's separate OK after the merge: install the debug
  build on A065 the usual way, let the worker run, compare on-device counts of
  `dthumb-*.bdthumb`, other `*.bdthumb` and `*.tmp` before and after (counts
  computed on the device, never a file listing). No automated test on A065.
- Out of scope: deleting name-shaped or `*.tmp` files, orphan PDFs, readable
  caches, registry pruning.
- Protected areas: destructive flow and data safety. Full tier: Opus worker
  (medium), QA agent (Opus, medium), `/code-review medium`, emulator only.
- Refinements before the build (from the QA agent's read of `e0f6970f`,
  checked; all make deletion stricter or the sweep actually reach orphans):
  - Only `DELETED` counts as retired for a thumbnail: `ArtifactRecord` allows
    `EXPIRED` only for `STAGED_PDF`, so a thumbnail row in `EXPIRED` is corrupt
    and is kept and counted, never deleted.
  - The batch limit applies to deletions, not to the listing. Taking the first
    24 key-shaped files would reach only live thumbnails in a library with 24
    or more documents. A test with more live thumbnails than the limit must
    still remove the orphan.
  - Name parsing is exact: `dthumb-<uuid>.bdthumb` only; temp copies
    (`dthumb-<uuid>.bdthumb.<uuid>.tmp`) and other names are not candidates.
  - The owner check gets the codec form of the ref (`dthumb:<uuid>`), never the
    file stem; a mutation passing the stem must turn a test red.
  - Kept and counted as well: a registry row of another kind; a persisted
    `storageKey` that differs from the file stem.
  - The journal check needs a new query: an open row for this artifact under
    any intent.
  - Deletion goes through `SecureDocumentStore.deleteArtifact` (which also
    forgets the readable-cache entry) and is confirmed with `exists()`.
  - Counts reach the worker output only on a successful run; a retried run
    carries none.

*SEC2b built 2026-11-22* as PR #319 (head `8de1a8f9`, base `e0f6970f`), not
merged. `OrphanThumbnailSweep` + `OrphanThumbnailStore`; owner check
extracted to `ArtifactOwnerReferenceDao.isReferencedByOwner` (also used by
`claim`); new `hasOpenRow` and `getByIds` queries; 12 kept reasons, counts
only. JVM 19 + 9 + worker policy tests; device matrix and starvation (48 live
+ 1 orphan) green; kotlin gate and `:data:documents` connected 138/138 on D0.
Worker mutations m1-m6 red (on the first commit); QA re-ran listing-limit,
state and owner on the head: red. QA FAIL 1/10: S8 has no test pinning the
worker order (backup check -> recovery -> text sweep -> thumbnail sweep), and
`PrivacyLoggingStaticTest` does not list the two new files; both sent back to
the worker. Evidence `BeamDocs/tmp/sec2b-worker`, `BeamDocs/tmp/sec2b-qa`.
Fixed at head `f3b1509f`: the step sequence moved into
`ArtifactMaintenancePass.run` (no behaviour change) with
`ArtifactMaintenancePassTest` (order and backup-in-progress; a swap of
recovery and the thumbnail sweep turns it red), and `PrivacyLoggingStaticTest`
lists both new files. QA re-check: PASS 10/10.
*SEC2b merged 2026-11-22* as PR #319 (`9afff3fa`, head `f3b1509f`, CI
green) on Rafael's "Sprawdź CI i scal". Phone step on A065 (his "Tak, po
scaleniu"): app data backed up by `run-as tar` (no uninstall), main debug
installed with `adb install -r`, DB migrated 34 -> 35, app opened. Counts on
the device: `SecureThumbnails` 12 files before and 12 after, all
`dthumb-<uuid>.bdthumb`, none name-shaped or `*.tmp`. The backup copy explains
it: all 12 files map to `REGISTERED` registry rows (11 documents with a
thumbnail plus one more live ref), and none of the 20 `DELETED` thumbnail rows
has a file. The phone held no SEC2a orphan (the B2 orphans were on the D0
emulator), so nothing was there to remove; whether the worker has run on the
phone yet was not observed.
*Struck 2026-11-22:* deleting name-shaped render sources and `*.tmp` (scope
point 2) is dropped, because the phone count was 0 for both. Revisit only if
a later count shows such files.

*SEC2c scope approved 2026-11-22* (Rafael: "Tak, ruszaj", after a colleague's
review he passed on; all four points checked on `origin/main` `fe6f743d`):
`SecureDocumentStore.deleteArtifact` confirms its result (the known gap from
C0.1). Today it returns `Unit`, logs only a thrown exception, and ignores
`File.delete() == false`; callers that need the truth look again themselves.
1. `deleteArtifact(path): Boolean` means "the file is gone afterwards". Result
   and log follow the **end state**, not `File.delete()`: a file missing on
   entry, or one another cleaner removed while `delete()` returned `false`,
   gives `true` without `secure_document_delete_failed`; a file still present,
   or a failing end-state check, gives `false` and that safe code (no path).
2. Readable-cache invalidation keeps today's boundary: for a source recognised
   as encrypted on entry (`cipher.isEncrypted` before the attempt),
   `forgetDeletedArtifact` runs on both caches even when the deletion fails;
   a source missing on entry is not encrypted by that check, so nothing is
   forgotten.
3. Callers that look again use the result instead, each keeping its own
   diagnostics: `ArtifactCommitJournalRecovery.deleteArtifact` (a file that
   stays keeps the journal row open for a retry), `DocumentThumbnailReplacer.release`
   (`thumbnail_repair_release_failed`), `RunAutoRestoreUseCase.discardSources`
   (still counts the files that *remain*), `FileSystemOrphanThumbnailStore.delete`
   (`OrphanThumbnailSweep` already gets a `Boolean` from it, no change there),
   `AndroidPdfScanEnhancer.cleanupPartial` and `AndroidScanPdfOptimizer.cleanupPartial`
   (their own debug codes). Best-effort callers (committer source cleanup, A4
   discard, revision signing) ignore the result explicitly; their behaviour
   does not change.
4. The 13 test implementations (one in `androidTest`) implement the new
   signature explicitly; no interface default.
Acceptance:
- JVM or store-level tests: missing source -> `true`, no log;
  `delete() == false` but the file is gone -> `true`, no log (this separates
  the contract from returning `File.delete()`); file remains -> `false` and the
  safe code; end-state check throws -> `false` and the safe code; encrypted
  source whose deletion fails -> both caches forgotten; missing source -> no
  cache call.
- Recovery: when the store reports the file remaining, `retireReserved`
  returns `false` and the journal row stays open (test).
- `discardSources` counts remaining files exactly as before (test).
- Mutations, not committed, each red: return `File.delete()`; always `true`;
  skip the end-state check.
- Kotlin gate green; connected tests for touched androidTest classes on D0.
- Out of scope: `deleteTextArtifact` (same gap, goes to the SEC2d inventory),
  any change to what gets deleted or when.
- Protected areas: data safety, destructive flow (contract only, no behaviour
  change intended). Full tier: Opus worker (medium), QA agent (Opus, medium),
  `/code-review medium`, emulator only.

*SEC2c built 2026-11-22/23* as PR #321 (base `fe6f743d`), not merged.
`EncryptedSecureDocumentStore.deleteArtifact` answers by end state through an
internal `deleteFile`/`fileExists` seam (Hilt keeps the public `@Inject`
constructor); recovery, thumbnail replacer, auto-restore `discardSources`,
orphan-thumbnail store, enhancer and optimizer use the result with their own
codes; 13 doubles, 7 Mockito `Unit` answers and 2 androidTest proxies return an
explicit end state. New `EncryptedSecureDocumentStoreDeleteTest` (10) and a
`RunAutoRestoreUseCaseTest` remaining-count case. Kotlin gate green; worker
mutations M1-M5 red; `:data:documents` connected on D0 18/18 (QA 28/28).
QA PASS 11/11 on `1253fbbd`, CI green there. On Rafael's "Tak, dodaj test"
(2026-11-23) the coordinator added two `DocumentThumbnailReplacerTest` cases
pinning `thumbnail_repair_release_failed` (head `57a17746`; a log-only mutation
and an always-log mutation each turn exactly one new test red). Open note, no
code change: best-effort callers drop the `Boolean` implicitly rather than
"explicitly" as criterion 3 says; behaviour unchanged. Evidence
`BeamDocs/tmp/sec2c-worker`, `BeamDocs/tmp/sec2c-qa`, `BeamDocs/tmp/sec2c-coord`.
*SEC2c merged 2026-11-23* as PR #321 (`3625676e`, head `57a17746`, CI green)
on Rafael's "Sprawdź CI i scal".

*SEC2d scope approved 2026-11-22* (same answer): docs only, an inventory of
file families with the SEC2 lifecycle phases. One row per family that has a
different owner or a different safe moment of deletion (the starting list of
about 11 will change). Per row: directory or name shape, writer, cleaner, and
for each phase (write, abandon, cancel, failure, restart, cleanup, files in use
survive) a concrete test, a gap, or a justified "n/a". The late OCR
`persistSuccess` after document deletion (C0.3 open hypothesis) and the
`deleteTextArtifact` gap are recorded as items to check. It gives the SEC2
metric its denominator; later code slices are picked from its gaps.

*SEC2d result 2026-11-22* (read-only inventory on `origin/main` `fe6f743d` by a
Sonnet agent; the coordinator re-checked three claims in code: staged `register`
copies without a journal row, the sensitive cache cleaner runs only from
`AppLockViewModel.onAppBackgrounded` with App Lock on, and the `SecureDocumentRead`
TTL sweep takes `.pdf` only. Every other cell is code reading, a hypothesis until a
test or slice proves it.) Metric: **6 of 21 families** have every phase covered.

Scope: main source sets of all modules; Room DB, Keystore key and SAF user-owned export folders are not app-private file families (SAF writers are listed only where the app creates partial files). Paths in the "Location" column are under `filesDir` (F) or `cacheDir` (C) unless SAF. Test cells: `Class `test name`` (JVM `src/test` unless marked AT = androidTest). Names were read; where a test is generic (kind-agnostic) that is said.

**SEC2d 1. Families**

| # | Family | Location / name shape | Writer(s) | Cleaner(s) / safe moment |
|---|---|---|---|---|
| 1 | Document PDFs (encrypted) | F `SecureDocuments/dpdf-<uuid>.bdpdf` | `EncryptedSecureDocumentStore.copyArtifactToStorageKey:171` (via DocumentArtifactCommitter, DocumentRevisionCommitter:133, promoteStaged, restore) | `ArtifactCommitJournalRecovery.retireReserved:123/deleteArtifact:158`, via `ArtifactRetirement.retireTyped` from `DocumentDeletionCoordinator.runTail:185` and committer rollback. Safe: row gone + journal claim won + `ArtifactReaderGate` idle |
| 2 | Staged scan PDFs (pending sessions) | F `SecureDocuments/spdf-<uuid>.bdpdf` | `RegistryPendingScanArtifactAccess.register:134` from `DataPendingScanSessionCreator.persist:64` | `PendingScanSessionRepositoryImpl.cleanupExpiredSessions:90/releaseExpired:117`, `deleteSession:69` (`releaseStagedPdf:187`). Safe: session DISCARDED, or FINALIZED >1d, FAILED >7d, READY >14d, orphan >1d, lease expired, claimForRelease won. Runs from `DocumentsStartupMaintenance:90` |
| 3 | Interrupted-copy temps | F `SecureDocuments|SecureThumbnails|SecureTextArtifacts/<key>.<ext>.<uuid>.tmp` | `copyArtifactToStorageKey:171`; `EncryptedDocumentPayloadStore.write:~39` | Same call `finally`/`also{temporary.delete()}` only. After a kill: nothing (`OrphanThumbnailStore` counts `temporary` and leaves it). Safe: any `.tmp` older than the grace window |
| 4 | Document thumbnails, key-addressed | F `SecureThumbnails/dthumb-<uuid>.bdthumb` | `copyArtifactToStorageKey` via DocumentArtifactCommitter:90/118, DocumentThumbnailReplacer, restore | Journal recovery / retireTyped (as 1); `OrphanThumbnailSweep` (worker pass); `releaseThumbnail:193` for old-shape sessions. Safe: no owner column, no open journal row, older than grace, reader gate idle |
| 5 | Thumbnail render sources | F `SecureThumbnails/<sanitized title>.bdthumb` (name derives from title) | `EncryptedSecureDocumentStore.generateThumbnail:213` -> `createSecureThumbnailFile:279` | The caller after adoption (committer "plaintext sources", Replacer `releases the render`). No sweep: `OrphanThumbnailStore` counts it as `notKeyShaped` and leaves it. Safe: once adopted or caller aborts |
| 6 | OCR text artifacts | F `SecureTextArtifacts/document_<id>_<kind>[_n].bdtxt` (kinds ocr_quality_summary/ocr_layout/ocr_text_snapshot; retired `ocr_derived_*`) | `SecureTextArtifactFiles.save:27` <- `DocumentsRepositoryImpl.updateOcrSuccessWithArtifact:346` <- `OcrArtifactPersistence.persistSuccess:48` | `DocumentsRepositoryImpl.settleFiles:353-355` (previous refs / rollback), `DocumentDeletionCoordinator.runTail:187`, `OrphanTextArtifactSweep:77`, `OcrDerivedCacheCleanup` (derived kinds). Safe: row gone + >5 min + reader gate idle; previous refs only after the new row committed |
| 7 | Revision payloads | F `SecureTextArtifacts/dtext-<uuid>.bdtxt` (editing elements <=32 KiB), `SecureThumbnails/dthumb-<uuid>.bdthumb` (signature snapshot <=8 MiB) | `EncryptedDocumentPayloadStore.write:~36` <- DocumentRevisionCommitter:139/147, BdbakRestorePreparation:168/181 | Typed-artifact retirement + journal recovery (as 1). Snapshots also `OrphanThumbnailSweep` (owner check includes `signatureSnapshotRef`). `dtext-*` is NOT seen by `OrphanTextArtifactStore` (only `document_<id>_*`) |
| 8 | Legacy plaintext `Documents/` | F `Documents/<sanitized title>[-n].pdf`, `<base>-<uuid>.a4.pdf` | `PdfFileManager.savePdf:62`, `createDocumentFile:165` <- AndroidPdfScanEnhancer:37, AndroidScanPdfOptimizer:44, A4CopyRegistrar:76, SourcePdfStamper:59, PendingScanArtifactPipeline:214-217 | Per caller: `PendingScanArtifactPipeline.cleanupAll`/`discard`, `DocumentArtifactCommitter` step 4 (best effort), A4CopyRegistrar. NO sweep of the directory anywhere (grep listFiles). Safe: after adoption or discard. Also exposed by FileProvider `file_paths.xml` (`Documents/`) |
| 9 | Legacy plaintext `Thumbnails/` | F `Thumbnails/<title>.jpg` | `PdfFileManager.generateThumbnail:139` | `EncryptedSecureDocumentStore.secureGeneratedThumbnail` deletes the plain file after encrypting; no sweep. Safe: right after encrypt |
| 10 | Readable PDF cache (also share/view/print copies, decrypt temps) | C `SecureDocumentRead/<base>-<key>.pdf`, `<base>-<uuid>.tmp`, scratch from `newTempFileFor:332` | `ReadablePdfCache:168/219/332`; share copy via `createShareablePdfCopy`->`prepareReusable` (ShareManager:414) | `ReadablePdfCache.sweep:305` (`.pdf` only, TTL 10 min, from `DocumentsStartupMaintenance` -> `cleanupExpiredCaches`), `forgetDeletedArtifact:261`, `withReadablePdf` finally (deleteOnClose), `AndroidSensitiveOperationCacheCleaner` (App Lock background only). Safe: TTL elapsed and no reader/recipient |
| 11 | Share display names (+ FileProvider tokens) | C `ShareDisplayNames/<32hex>.bdname` + staging | `EncryptedShareDisplayNameStore.write:187` <- ShareManager:167 | `sweepExpired/sweep:239` (first write per process, <=1/min, startup maintenance), `discard:174`. Safe: TTL 10 min; deliberately survives the lock wipe |
| 12 | Readable thumbnail cache | C `SecureThumbnailRead/<base>-<key>.jpg` | `ReadableThumbnailCache.materializeSingleFlight` (decrypts straight to final path, no tmp) | `cleanupExpired:64` (`.jpg` only, TTL, throttled), `pruneStaleEntries:70`, `forgetDeletedArtifact:80`, lock cleaner. Safe: TTL and no reader |
| 13 | First-page preview cache | C `FirstPagePreviewCache/fpv-<slot>.jpg|.meta|*-<ms>.tmp` | `PdfFirstPagePreviewCacheDelegate.writeRenderedBitmap:301` (tmp :317) <- PdfPageRepository:359-367 | Delegate invalidation :392-400, `enforceDiskLimit:451` (size cap), lock cleaner |
| 14 | PdfRenderer warmup file | C `beamdocs_pdf_renderer_warmup.pdf` | `PdfHandoffRenderCoordinator.prewarm:48` (synthetic PDF, `writeWarmupPdf:102`) | `warmupFile.delete()` right after use (:67); overwritten by next prewarm |
| 15 | Text-artifact plaintext temps | C `<name>.bdtxt.plain` (write), `<name>.bdtxt-<uuid>.txt` (read) | `SecureTextArtifactFiles.save:30`, `read:47` | Same call `also{plainTemp.delete()}`; lock cleaner `isSensitiveTextArtifactTemp` |
| 16 | Backup restore staging (plaintext PDFs) | C `BdbakRestoreStaging/entry_<n>.pdf` | `BdbakRestoreStager.stage:106` (<- `RunEncryptedRestoreUseCase:59/76`) | `RunEncryptedRestoreUseCase.wipe:150` at restore start (:73) and in `finally` (:132). Not in lock cleaner, no startup sweep |
| 17 | Backup write temps (SAF) | SAF `<name>.bdbak.part`; partial PDFs/manifests in the user's tree | `BdbakDestinationWriter.open:33-61`; `ExternalPdfBackupWriter:191/218/230`; `AutoBackupManifestWriter:41-72` | `BdbakDestinationWriter.discard:71`, next `open` deletes leftover `.part` (:42), writer `deleteDocument` on copy failure, `deleteManifest`. (In-app side only reads via family 10) |
| 18 | Saved signature | F `signatures/default_signature.enc`, `.enc.part`, legacy `default_signature.png` | `SignatureRepository.saveAsDefault/promoteToDefault/restoreDefaultIfAbsent` via `SignatureFileScope.replace` | `replace` finally `staging.deleteRecursively`; `deleteDefaultSignature:208`; `migrateLegacyDefaultIfNeeded:290` (`secureDelete`) |
| 19 | Transient signature | C `signatures-transient/transient_signature.enc` (+ `.part`) | `SignatureRepository.prepareTransient` | `clearTransient:214` from `ScannerApp:56` (every launch), `SignDocumentViewModel:91`, app-lock `clearTransientStateForAppLock` |
| 20 | Signature write temp | C `sig-write-<nanoTime>.png` (plaintext PNG) | `SignatureRepository.writePng:252` | `finally secureDelete:261`. Not in lock cleaner, no startup sweep |
| 21 | ML Kit scanner cache | C `mlkit_docscan_ui_client/*` (written by Play Services, not by the app) | Google ML Kit document scanner | `AndroidSensitiveOperationCacheCleaner:52` only, and only when App Lock is on and app backgrounded and no scanner active (`AppLockViewModel:56`). No delete after import |

**SEC2d 2. Lifecycle phases (T = test, GAP, n/a = justified)**

Phases: **W** write, **A** abandon, **C** cancel, **F** failure, **R** restart (process death/recovery), **CL** cleanup, **U** files in use survive.

| # | W | A | C | F | R | CL | U |
|---|---|---|---|---|---|----|---|
| 1 | AT DocumentArtifactCommitterAndroidTest `anAdoptedPdfStillOpensUnderItsStorageKey` | ArtifactCommitJournalRecoveryTest `an unfinished commit loses its file and its ref` | DocumentArtifactCommitterTest `cancellation that arrives with a declined row still takes the copies back` (+AT DocumentArtifactCommitCancellationAndroidTest) | DocumentArtifactCommitterTest `a failed copy retires every reserved ref and leaves nothing behind` | ArtifactCommitJournalRecoveryTest `a cancellation after the claim leaves a claimed ref the next pass finishes` | DocumentDeletionCoordinatorTest `a typed artifact is journalled in the transaction and its file removed afterwards` | ArtifactCommitJournalRecoveryTest `nothing is swept while a reader is inside the gate, and the next pass finishes it` |
| 2 | DataPendingScanSessionCreatorTest `scan creates a ready review session from the validated staged pdf` | PendingScanSessionCleanupTest `sessions without a document release staged pdf and thumbnail after their window` | GAP (persist catch-cancellation branch `DataPendingScanSessionCreator:~84` with NonCancellable discard has no test) | DataPendingScanSessionCreatorTest `session write failure removes every staged artifact` | GAP (kill between `register:64` and `upsertSession:83`: only the registry is minted, no journal row; no sweep for `spdf`) | PendingScanSessionCleanupTest `a finalized session whose document is gone releases its staged pdf and row`; AT PendingScanSessionCleanupAndroidTest `anOrphanedSessionLeavesNoStagedFileAndNoLiveRef` | PendingScanSessionCleanupTest `an orphan whose lease is still active is kept`, `a session opened after the read is not released` |
| 3 | n/a: temp, never a product | GAP (kill mid-copy leaves `.tmp`, never deleted) | n/a: copy is blocking, no cancel point | GAP for `copyArtifactToStorageKey` (no test of tmp removal on failure); payload variant covered by EncryptedDocumentPayloadStoreTest `encryption failure removes staging and never publishes a file` | GAP (no sweeper; `FileSystemOrphanThumbnailStoreTest` `an interrupted copy is temporary, never a candidate` pins that it is left) | GAP (no deleter) | n/a: temp is private to the writing call |
| 4 | DocumentThumbnailReplacerTest `an empty column gets a ref` | OrphanThumbnailSweepTest `a deleted unowned unjournalled thumbnail is removed` (+AT OrphanThumbnailSweepAndroidTest `anOrphanIsRemovedAndEveryOtherCaseStaysUnderItsReason`) | DocumentThumbnailReplacerTest `a cancellation before the write keeps the column and releases the render` | DocumentThumbnailReplacerTest `a failed copy keeps the column and takes everything back` | OrphanThumbnailSweepTest `a thumbnail with an open journal row stays` + recovery (as 1) | FileSystemOrphanThumbnailStoreTest `a key-shaped thumbnail older than the cutoff is a candidate and deletes through the secure store`, `a deletion that leaves the file behind is not confirmed` | OrphanThumbnailSweepTest `a reader entering mid-pass stops the pass before it deletes` |
| 5 | EncryptedSecureDocumentStoreTest `generated thumbnail is encrypted and materialized only through readable cache` | GAP (kill after render, before adoption: title-named file stays forever) | PendingScanDocumentRegistrarTest `cancellation during render removes promotion in an active cleanup context`; DocumentThumbnailReplacerTest `a cancellation before the write keeps the column and releases the render` | DocumentThumbnailReplacerTest `a lost compare-and-set keeps the column and takes everything back` | GAP (no recovery for non-key-shaped sources) | DocumentArtifactCommitterTest `commit hands the row fresh refs and removes the plaintext sources` | n/a: private to its caller until adopted |
| 6 | DocumentsRepositoryOcrWriteOutcomeTest `aCommittedWriteKeepsTheNewFilesAndRemovesTheEarlierOnes`; SecureTextArtifactFilesTest `round trips OCR text through an encrypted file` | n/a: background worker, no user flow to abandon | DocumentsRepositoryOcrWriteOutcomeTest `aCancellationBeforeTheCommitKeepsTheEarlierResultAndRemovesTheNewFiles`, `aCancellationWhileTheFilesAreWrittenStopsBeforeTheRow`; AT OcrResultWriteCancellationAndroidTest `aCancellationAfterTheCommitLeavesExactlyTheFilesTheRowNames` | DocumentsRepositoryOcrWriteOutcomeTest `aFailureBeforeTheCommitKeepsTheEarlierResultAndRemovesTheNewFiles` | GAP for a LIVING document (kill between file write and row commit, or after commit before `settleFiles`: sweep checks only that the document exists). Deleted document: OrphanTextArtifactSweepTest `an OCR text artifact whose document is gone is swept` | SecureTextArtifactFilesTest `delete removes an encrypted artifact and ignores an inline value`; DocumentDeletionCoordinatorTest `every OCR value goes to deleteTextArtifact and none to deleteArtifact` | OrphanTextArtifactSweepTest `a pass while a reader is inside deletes nothing and asks to come back`, `an OCR text artifact younger than the grace window is never touched` |
| 7 | EncryptedDocumentPayloadStoreTest `roundtrip is encrypted without plaintext files or overwriting committed bytes`; DocumentRevisionCommitterTest `a new signature becomes a document-owned snapshot named by the payload` | DocumentRevisionCommitterTest `a row that changed before the transaction rolls every reserved artifact back` | DocumentRevisionCommitterTest `cancellation inside the transaction propagates and publishes nothing` | DocumentRevisionCommitterTest `a payload that cannot be written leaves the committed revision untouched` | ArtifactCommitJournalRecoveryTest (kind-agnostic; no `dtext`/payload case; `dtext-*` has no second sweep) | DocumentRevisionCommitterTest `a repeated save keeps the signature snapshot and retires the previous revision`; DocumentDeletionCoordinatorTest `a revision saved between snapshot and transaction is deleted with its new artifacts` | DocumentRevisionCommitterTest `a save while a reader is inside keeps the superseded files until the next pass` |
| 8 | DataPendingScanSessionCreatorTest `scan creates a ready review session from the validated staged pdf` | n/a: the pipeline is one suspend call, no user-visible wait state | GAP (pipeline `prepareOnIo` NonCancellable cleanup has no test; no PendingScanArtifactPipelineTest). Only A4CopyRegistrarTest `cancelled normalization propagates and still deletes the temp output` | DataPendingScanSessionCreatorTest `validation failure deletes staged artifact and does not create a session`, `optimization replaces staged pdf and releases original only after session write` | GAP (kill anywhere in the pipeline or committer step 4 leaves a title-named plaintext PDF; nothing sweeps `Documents/`) | DocumentArtifactCommitterTest `commit hands the row fresh refs and removes the plaintext sources`; `a source that refuses to be deleted still leaves a committed document` (pins the leak) | n/a: caller-private until committed |
| 9 | EncryptedSecureDocumentStoreTest `generated thumbnail is encrypted and materialized only through readable cache` | n/a: sync, caller-private | n/a: blocking render | GAP (`generateThumbnail` catch returns null and leaves a partial jpg; no test) | GAP (no sweep) | same test (asserts the plain thumbnail is gone) | n/a: caller-private |
| 10 | EncryptedSecureDocumentStoreTest `secure pdf seeds reusable readable cache from plaintext source` | n/a: cache | n/a: blocking decrypt | EncryptedSecureDocumentStoreTest `failed readable pdf materialization clears inflight and cache file` | GAP (a kill leaves `<base>-<uuid>.tmp`; TTL sweep deletes `.pdf` only; wiped only by App Lock). TTL part: EncryptedSecureDocumentStoreTest `expired readable pdf cache is materialized again` | EncryptedSecureDocumentStoreTest `deleting one secure artifact preserves other readable pdf cache entries`; AndroidSensitiveOperationCacheCleanerTest `clears readable document thumbnail and text artifact temp caches`; DocumentsStartupMaintenanceTest (verifies `cleanupExpiredCaches`) | GAP (TTL sweep is mtime-only; no test of sweep vs open viewer/share recipient). Only EncryptedSecureDocumentStoreTest `readable pdf scope uses seeded cache without deleting it after OCR read` |
| 11 | EncryptedShareDisplayNameStoreTest `a new instance reads a name published by another` | ShareManagerTest `clearing a preparation that is still running discards its name`, `open-with discards its name when the intent cannot be built and print keeps it` | ShareManagerTest `cancelled bulk share discards its names and rethrows` | EncryptedShareDisplayNameStoreTest `an interrupted write publishes no token and leaves no file`; ShareManagerTest `bulk share rolls back its own names when the third name fails` | EncryptedShareDisplayNameStoreTest `the first write of a process sweeps expired entries and interrupted writes` | EncryptedShareDisplayNameStoreTest `maintenance sweep removes expired entries and keeps live ones`, `discard removes only its own entry and ignores malformed tokens` | EncryptedShareDisplayNameStoreTest `live entries are never evicted to make room`; AndroidSensitiveOperationCacheCleanerTest (share name survives the lock wipe) |
| 12 | ReadableThumbnailCacheTest `decrypts once and reuses the readable copy` | n/a: cache | n/a: blocking decrypt | GAP (partial jpg removal in the catch at `materializeSingleFlight` has no test) | ReadableThumbnailCacheTest `the first read after start sweeps at once` | ReadableThumbnailCacheTest `cleanupExpired sweeps immediately and restarts the window`, `forgetDeletedArtifact removes the readable copy` | GAP (TTL sweep vs a reader holding the path untested; only `concurrent readable thumbnail requests share one cache file` in EncryptedSecureDocumentStoreTest) |
| 13 | GAP (delegate disk write untested; PdfPageRepositoryTest `fresh first page render populates versioned preview cache` uses a fake gateway) | n/a: cache | GAP | GAP (tmp/meta cleanup on write failure :337-339) | GAP (`*.tmp` after kill is never removed: `enforceDiskLimit` takes `.jpg`/`.meta` only; corrected 2026-11-23) | AndroidSensitiveOperationCacheCleanerTest `clears readable document thumbnail and text artifact temp caches` (FirstPagePreviewCache dir; lock only) | n/a: a vanished file is a cache miss |
| 14 | n/a: synthetic content | n/a | n/a | n/a | n/a: overwritten by next prewarm | n/a: holds no user data | n/a |
| 15 | SecureTextArtifactFilesTest `leaves no plaintext behind after a write or a read` | n/a: sync | n/a: blocking | SecureTextArtifactFilesTest `a failed read cleans up its temporary file too` | GAP (kill leaves plaintext OCR; only the App Lock wipe cleans, no startup sweep) | AndroidSensitiveOperationCacheCleanerTest `clears readable document thumbnail and text artifact temp caches` | n/a: private to the call |
| 16 | BdbakRestoreStagerTest `stage_decryptsEntriesToStagingFilesInsteadOfMemory` | n/a: nothing staged before a restore starts | RunEncryptedRestoreUseCaseTest `a cancelled restore still wipes the staging and the password`; PopulatedLibraryRestoreFailureTest `cancellationDuringStagingLeavesTheLibraryUnchangedAndNoStagedPlaintext` | BdbakRestoreStagerTest `stage_rejectsWrongPasswordWithoutPartialStage`, `stage_reportsDamageWhenALaterPdfFailsAuthenticationWithoutPartialStage` | GAP (kill leaves plaintext PDFs until the NEXT restore; not in lock cleaner) | AT EncryptedBackupRestoreDeviceE2eTest (assert "staging is wiped on successful restore", name not listed here); RunEncryptedRestoreUseCaseTest (cancel case) | n/a: single restore run |
| 17 | BdbakDestinationWriterTest `open_writesUnderPartNameAndPromotesOnlyWhenFinished` | n/a: nothing created before a folder is chosen | GAP (`RunEncryptedBackupUseCase.writeArchive` cancel -> `discard`; only `discard_deletesThePartFile` on the writer exists) | BdbakDestinationWriterTest `open_failsWithoutLeavingAFileWhenThePartRenameIsRejected`; ExternalPdfBackupWriterTest `writeManualSnapshot_deletesPartialPdfWhenCopyVerificationFails` | BdbakDestinationWriterTest `open_removesLeftoverPartFilesFromAnInterruptedRun` | BdbakDestinationWriterTest `discard_deletesThePartFile` | RunEncryptedBackupUseCaseTest `theWholeRunIsOneReaderFromTheSnapshotOnAndLeavesOnCancellation` |
| 18 | AT SignatureEncryptionTest `saved_default_is_encrypted_at_rest_and_readable_via_repo` | n/a: no multi-step flow | AT SignatureReplacementTest `cancelled_save_and_promote_keep_the_previous_default_and_release_the_lock` | SignatureFileWriterTest `a write that fails part way keeps the previous signature` | SignatureFileWriterTest `a staging file left behind by a dead writer is discarded before writing` | AT SignatureEncryptionTest `delete_removes_the_signature_from_disk`, `legacy_plaintext_default_is_migrated_and_wiped` | SignatureFileWriterTest `concurrent writes run one at a time and leave one complete signature` |
| 19 | AT SignatureReplacementTest `promote_to_default_replaces_the_previous_default` (uses `prepareTransient`) | SignDocumentViewModelTest `signing again with a new session drops the one-off signature` | SignatureFileWriterTest `a caller cancelled while waiting for the lock writes nothing and does not block the next one` (generic) | SignatureFileWriterTest `a write that fails part way keeps the previous signature` (generic) | GAP (`ScannerApp:56` `clearTransient()` at launch has no test pinning the call) | SignDocumentViewModelTest `scanning in the signing screen keeps a transient and does not mark a saved signature`/`leaving keep-signature unchecked does not promote the transient` (VM-level only) | n/a: single user |
| 20 | AT SignatureEncryptionTest `reading_and_writing_leave_no_plaintext_in_cache` | n/a | n/a: blocking | GAP (failure path of `writePng` leaves/cleans temp: no test) | GAP (kill leaves a plaintext signature PNG in cacheDir; not in lock cleaner) | same test (success path) | n/a |
| 21 | n/a: third-party writer | GAP (scan abandoned/not imported leaves pages until an App Lock wipe) | GAP | n/a: not our write | GAP (no startup sweep; no App Lock = never cleaned) | AndroidSensitiveOperationCacheCleanerTest `clears readable document thumbnail and text artifact temp caches` | AndroidSensitiveOperationCacheCleanerTest `keeps external scanner cache when scanner is active` |

**SEC2d 3. Items to check**

**1. Late OCR write (`persistSuccess`, data/ocr).**
- Order in `DocumentsRepositoryImpl.updateOcrSuccessWithArtifact:328-380`: `saveTextArtifact` files first (`secureText:346`), then `dao.updateOcrSuccessWithArtifact:364` in one transaction, then `settleFiles:353`. `persistSuccess` (OcrArtifactPersistence:~48) holds no document-exists check; `OcrWorkProcessor:~45` loads the document once, then runs extraction/analysis, so the window is long.
- Document deleted meanwhile: `updateOcrSuccessWithAnalysis` is an UPDATE (0 rows, no error), `upsertOcrArtifact` inserts into `document_ocr_artifacts` whose FK has `onDelete = CASCADE` (DocumentOcrArtifactEntity:11-15), so with Room's FK enforcement the insert throws, the catch calls `settleFiles()` with `committed = false`, and the new files are deleted (`newArtifactRefs.forEach(deleteTextArtifact)`). Ids are AUTOINCREMENT (`DocumentEntity:18`), so a late write cannot hit a different document. DeleteDocumentUseCase also calls `ocrScheduler.cancel` (:37/50/76).
- Not covered: kill after files written and before commit, or after commit before `settleFiles` (previous refs). `OrphanTextArtifactSweep:77` only removes `candidate.documentId !in living`, so these files of a LIVING document are never removed (leak, encrypted). For a DELETED document it does remove them after the 5 min grace when the worker pass runs and the reader gate is idle (OrphanTextArtifactSweepTest `an OCR text artifact whose document is gone is swept`).
- Tests: none for "document deleted during OCR persist" (the FK-failure branch is not driven with a real DB; DocumentsRepositoryOcrWriteOutcomeTest `aFailureBeforeTheCommitKeepsTheEarlierResultAndRemovesTheNewFiles` uses a throwing fake DAO). Closest AT: OcrResultWriteCancellationAndroidTest.
- Also: `DocumentDeletionCoordinator` snapshots OCR refs BEFORE its transaction; files written after the snapshot but before the row delete are not in the snapshot, so only the sweep removes them.

**2. `SecureTextArtifactFiles.delete:58-62` ignores `File.delete() == false`** (also only deletes when `cipher.isEncrypted(file)`, so a corrupt/non-envelope file under a ref is silently kept). `EncryptedSecureDocumentStore.deleteTextArtifact:228` returns Unit. Callers relying on it:
- `DocumentsRepositoryImpl.settleFiles:353` -> `deleteStoredOcrArtifactRefs:488-491` (previous refs after commit): a failed delete leaves old files for a LIVING document; the sweep never takes them (see item 1).
- `DocumentsRepositoryImpl:355` (rollback of new refs after a failed/cancelled write): same leak for living or gone docs (the gone case is swept later).
- `DocumentDeletionCoordinator.runTail:187` (`runCatchingNonSuspending`): relies on the sweep as backup; the sweep's own delete (`TextArtifactDirectory.delete`) does confirm (`delete() || !exists()`), so this caller is covered by `OrphanTextArtifactSweep`.
- `SecureTextArtifactFiles.save:35` failure path calls `secureFile.delete()` directly (also unconfirmed).
- No test for a delete that returns false (SecureTextArtifactFilesTest has only the success case).

**Extra findings (not asked, same inventory):**
3. Nothing sweeps legacy plaintext `Documents/` or `Thumbnails/` (families 8, 9); filenames derive from document titles. A kill during the pending-scan pipeline, or a failed `DocumentArtifactCommitter` step 4, leaves a plaintext titled PDF forever. FileProvider also exposes `Documents/`.
4. Staged PDF `register` (RegistryPendingScanArtifactAccess:134) mints a registry ref but writes no journal row; a kill before `upsertSession` leaves an orphan `spdf-*.bdpdf` that no sweep (journal, thumbnail, text) covers.
5. `.tmp` copy leftovers in the three Secure* dirs are counted but never deleted (family 3); `.pdf`/`.jpg`-only TTL sweeps leave `*.tmp` in `SecureDocumentRead` (family 10).
6. Plaintext temps outside the lock cleaner list: `sig-write-*.png`, `BdbakRestoreStaging` (families 16, 20); and the lock cleaner runs only with App Lock enabled (`AppLockViewModel:56`), which also means the ML Kit cache (21) and `FirstPagePreviewCache` are never wiped without App Lock.
7. `SecureDocumentStore.securePdf` and `renamePdf` have no production callers (dead interface members writing title-named `.bdpdf`).
8. `PendingScanSessionStatus.CREATING` is never released by `cleanupExpiredSessions` (`isExpiredForCleanup` returns false; `DataPendingScanSessionCreator` writes READY_FOR_REVIEW directly, so likely unused).

**SEC2d 4. Summary**

21 families, 6 with all phases covered (test or justified n/a): #1, #4, #7, #11, #18 and #14 (all n/a, synthetic file). 30 GAP cells in total. Per phase: W 1, A 3, C 5, F 5, R 13, CL 1, U 2. Restart (R) is the weak phase: #2, 3, 5, 6 (living doc), 8, 9, 10, 13, 15, 16, 19, 20, 21.

*SEC2e scope approved 2026-11-23* (Rafael: "Tak, ruszaj SEC2e", after a
colleague's review he passed on; every point checked on `origin/main`
`3625676e`): plaintext temps that a killed process leaves in `cacheDir` are
removed at startup. Only families whose names are never reused; the restore
staging (`entry_<n>.pdf`, reused) is SEC2e2, because qualification and deletion
there must be coordinated with the restore.
Families (writer -> name shape):
- readable PDF decrypt temps, `ReadablePdfCache:168/219` ->
  `SecureDocumentRead/<base>-<uuid>.tmp`;
- first-page preview temps, `PdfFirstPagePreviewCacheDelegate:317` ->
  `FirstPagePreviewCache/fpv-<slotKey>-<ms>.tmp`;
- signature write temp, `SignatureRepository.writePng` ->
  `cacheDir/sig-write-<nanoTime>.png`;
- OCR text read temps, `SecureTextArtifactFiles.read` ->
  `cacheDir/<artifact name>-<uuid>.txt`;
- OCR text write temp, `SecureTextArtifactFiles.save`: today
  `cacheDir/<artifact name>.plain`, reused per document and kind. It becomes
  unique (`<artifact name>-<uuid>.plain`), so no reuse race exists; the old
  shape is written only by older builds and may be removed.
Rules:
1. Each writer recognises and removes its own names (artifact names through
   `SecureTextArtifactNaming`; signatures in `:data:signatures`, which
   `:core:storage` cannot depend on). `AndroidSensitiveOperationCacheCleaner`
   coordinates: it collects the owners' sweeps (Hilt set) and hands them the
   boundary. No new module dependency direction.
2. The boundary is fixed once per process at `Application.onCreate` (no IO).
   A file is removed only when its last-modified time is readable and earlier
   than the boundary minus a 10-minute margin. Equal, later, future or
   unreadable (0) times keep the file. A fresh orphan after a quick restart
   therefore waits for the next qualifying start (accepted).
3. Called once per process from `DocumentsStartupMaintenance` (the existing
   attempt after the 2.5 s library dwell). An ordinary failure lets the draft
   cleanup and the thumbnail-repair enqueue still run; cancellation propagates.
4. Output: one fixed event code with counts (removed, kept, failed); no names
   or paths.
5. Unchanged: `.pdf` in `SecureDocumentRead` (TTL), `ShareDisplayNames`,
   `SecureThumbnailRead`, the App Lock wipe, the ML Kit cache.
Acceptance:
- JVM tests on a real temp directory per family: a file older than the
  boundary minus margin is removed; equal, newer, future and unreadable times
  are kept; foreign names, `ShareDisplayNames` entries and `.pdf` cache entries
  are kept; a failed deletion is counted.
- A deterministic test of a file in use after the wall clock moved back
  (within the margin): kept.
- OCR write temp: `save` writes a unique name and still leaves no plaintext;
  an old-shape `.bdtxt.plain` from an earlier process is removed.
- Wiring test: maintenance runs the sweep once per process; a thrown ordinary
  exception still lets draft cleanup and thumbnail repair run; a cancellation
  propagates.
- Mutations, not committed, each red: time condition dropped; margin dropped;
  pattern widened (e.g. any `*.tmp`/`*.png`); sweep not called; boundary taken
  lazily at sweep time.
- Kotlin gate green.
- Out of scope: restore staging (SEC2e2), ML Kit cache, `Documents/` and
  `Thumbnails/` (SEC2f candidate), `spdf-*` orphans, encrypted `*.tmp` in the
  Secure* dirs, the App Lock wipe list.
- Protected areas: privacy/security, destructive flow. Full tier: Opus worker
  (medium), QA agent (Opus, medium), `/code-review medium`, emulator only.
Coordinator rulings before the build (from the QA agent's scenario pass):
- The OCR write temp becomes `<artifact name>-<uuid>.txt`, not `.plain`: the
  App Lock wipe predicate (`.bdtxt-*.txt`) already matches it, so the wipe
  list stays unchanged and does not lose the write temp. Still unique, so no
  reuse race.
- Sweeps look only at direct children of their own directory (`cacheDir` root,
  `SecureDocumentRead`, `FirstPagePreviewCache`), regular files only, never
  recursing or following links.
- Deletion goes through an injectable seam so a failed deletion is testable
  OS-neutrally; it is counted as failed.
- Each owner's sweep is isolated: an ordinary failure in one does not stop the
  others; cancellation propagates.
- "Kept" counts only the app's own name shapes; foreign names are not counted.
- The boundary is a value stored in `ScannerApp.onCreate`; the sweep receives
  it, never reads the clock for it.

*SEC2e built 2026-11-23* as PR #322 (head `30dd7151`, base `3625676e`), not
merged. Owners (`ReadablePdfDecryptTempOwner`, `FirstPagePreviewTempOwner`,
`SecureTextArtifactTempOwner` in `:core:storage`, `SignatureWriteTempOwner` in
`:data:signatures`) join a Hilt set; `ProcessLeftoverSweep` /
`ProcessStartBoundary` in `:core:storage` (not `:core:security`: no new gradle
edge); `AndroidSensitiveOperationCacheCleaner` coordinates; one
`process_leftover_sweep` code with counts. Deviations: the draft cleanup moved
verbatim into `StalePendingDraftCleanup` (8-dependency gate); after review the
boundary also tracks elapsed real time and gives no sweep when the wall clock
fell back more than the margin. Kotlin gate green on `21eebd4b` (later commits:
review fixes, affected tests re-run); worker mutations red. QA PASS 14/14 on
`30dd7151`, incl. D0 end to end (5 old owned files removed, fresh, `.pdf`,
`ShareDisplayNames` and foreign files kept; symlinks not followed; logcat counts
only). Residual: removing `record()` from `ScannerApp` turns no JVM test red
(`:app` has no Robolectric); only the D0 run proves it. Follow-ups: the App
Lock wipe misses `sig-write-*.png` (pre-existing); SEC2e2 restore staging.
Evidence `BeamDocs/tmp/sec2e-worker`, `BeamDocs/tmp/sec2e-qa`.
*SEC2e merged 2026-11-23* as PR #322 (`3b8eb999`, head `30dd7151`, CI green)
on Rafael's "Sprawdź CI i scal".

*SEC2e3 and SEC2e2 scope approved 2026-11-23* (Rafael: "Tak, ruszaj", after a
colleague's review of the first proposal; its four points were checked on
`origin/main` `3b8eb999` and all held). Two PRs, SEC2e3 first.

SEC2e3, signature write without a plaintext file. Today `SignatureRepository.writePng`
(:251) writes `cacheDir/sig-write-<nanoTime>.png` in plaintext, encrypts it and
wipes it in `finally`; the App Lock wipe does not know the name. Instead of adding
it to the wipe, the file goes away:
- `DocumentEnvelopeCipher` gains an encrypt entry point that hands the caller the
  encrypting stream (same v2 envelope as `encryptV2Stream`). `writePng` calls
  `Bitmap.compress` straight into it, inside the existing atomic `replace`.
  `compress` returning `false` aborts the replacement and keeps the previous
  default or transient. No in-memory PNG accumulator: `WipeableByteArrayOutputStream.wipe()`
  zeroes only the current array, and the PNG length is unknown before compression.
- `SignatureWriteTempOwner` stays (leftovers of older builds); its KDoc says so.
- Acceptance: for `saveAsDefault` and `prepareTransient`, no plaintext PNG exists
  on disk at any moment of the write (checked while the encrypting stream is
  being written, not after return; `signatures-transient/transient_signature.enc`
  is expected), and the decrypted signature equals the expected PNG; reverting
  to the old `writePng` turns that test red (mutation, not committed);
  `compress` returning `false` keeps the previous signature. Instrumented tests
  in `:data:signatures` (existing home of `SignatureEncryptionTest`). Kotlin gate.
- Unchanged: the App Lock wipe list, the startup sweep, signature formats.
- Tier: Opus worker (protected: signatures), independent QA (Sonnet, ~5
  scenarios), `/code-review medium`, no manual device run.

SEC2e2, restore staging. Today every restore uses `cacheDir/BdbakRestoreStaging/entry_<n>.pdf`,
wipes the whole directory at start and in `finally`, and only the settings
ViewModel's `isBusy()` keeps restores apart. A cancelled run still in blocking IO
can wipe a newer run's files; the newer run then fails as a whole (the commit is
one intent, all or nothing) or is refused by validation. `BdbakRestoreStager:106-110`
writes a file before adding it to `staged`, so list-based cleanup misses a
half-written file.
- Each run gets a `runId`, registered in a process-wide registry of active runs
  (`:data:backup`, one lock) before its first byte; files are `<runId>-<n>.pdf`.
  Its `finally` deletes its files by `runId` prefix, on every path, including a
  half-written one, and unregisters. The directory itself stays.
- Liveness instead of a time boundary: a staging file whose run is not active in
  this process is dead (the app has one process; only an androidTest manifest in
  `:core:storage` declares another), so it is removed at restore start and in the
  once-per-process startup maintenance (SEC2e), without the 10-minute margin. Old
  `entry_<n>.pdf` names count as dead. Listing and the liveness check run under
  the registry lock, so a run registering meanwhile is never touched. Needs a
  small extension point in `:core:storage` next to `ProcessLeftoverOwner`; the
  worker picks the narrowest one (no new module dependency direction).
- App Lock (decision A): the background wipe does not touch restore staging, so a
  restore keeps running when the app goes to the background.
- Acceptance (forced-order JVM tests unless noted): two overlapping restores,
  the older cancelled one's `finally` leaves the newer one's files and the newer
  one succeeds; a failure halfway through writing one entry leaves no file of
  that run; a sweep between registration and first write leaves the active run
  alone; a leftover of a dead run (new or old shape) is removed at the next start
  without waiting 10 minutes, and at the next restore start; foreign names are
  kept; one fixed log code with counts only. Tests that asserted the directory is
  gone now assert no files remain. Mutations red: registry check dropped, prefix
  deletion back to list, registration after first write. D0: kill during restore,
  immediate restart, leftover gone after the library dwell; a new restore succeeds.
  Kotlin gate.
- Docs: `BeamDocs_Security_Privacy_Architecture.md` gets the staging rule and the
  App Lock decision A.
- Out of scope: encrypted staging or restore straight into the secure store
  (changes the commit), the App Lock wipe list.
- Tier: Full. Opus worker (medium), QA agent (Opus, medium), `/code-review
  medium`, emulator D0 only.

*SEC2e3 merged 2026-11-23* as PR #323 (`94408e47`, head `638709eb`, CI green,
QA PASS 5/5) on Rafael's "Scal #323". `DocumentEnvelopeCipher.encryptStreaming`
(shared `encryptV2Into`); a failed write deletes the output and never finalizes
the tag, which now also holds for `encrypt`/`encryptBytes` (before, `use` closed
the `CipherOutputStream` on a failure and tagged a truncated payload).
`SignatureRepository` seam `compressPng`; `SignatureWriteTempOwner.newFile`
removed. Mutations red: old temp-file `writePng`, ignored `false`. Limits: the
check covers files only; Conscrypt buffers the GCM plaintext in RAM until close
(same as `encrypt`/`encryptBytes` before). Follow-up candidate: no `fsync` before
the signature's atomic move (pre-existing). Evidence `BeamDocs/tmp/sec2e3-qa`
and `BeamDocs/tmp/sec2e3-worker`.

*SEC2e2 merged 2026-11-23* as PR #324 (`7fb649ed`, head `3bc5cee5`, CI green,
QA PASS 11/11 on `5b092480`) on Rafael's "scal i posprzątaj". `RestoreStagingRuns`
(`:data:backup`, @Singleton, one lock) registers a UUID run before the first byte,
names entries `<runId>-<n>.pdf`, `end()` deletes by run id, `sweepDeadRuns()`
removes files of inactive runs and old `entry_<n>.pdf` under the lock, log
`restore_staging_sweep` with counts. `:core:storage` gained `LiveRunLeftoverOwner`
(Hilt set) and `ProcessLeftoverSweep.sweep(Long?)`: with no boundary the
time-based families are skipped, the liveness sweep still runs
(`timeFamilies=skipped|swept` in the log). Mutations red (worker and QA):
registry check dropped, list-based delete, registration after first write.
D0: planted files (worker) and a real kill during a restore of a 57 MB synthetic
`.bdbak` with 8 staged entries (QA): `removed=8` after the cold start, a new
restore succeeded and the killed run committed nothing. Decision A test added by
Rafael's colleague (`3bc5cee5`, `AndroidSensitiveOperationCacheCleanerTest`).
Minor: `end()` does not count a failed delete (the next sweep takes the file).
D0 now holds 16 extra synthetic restored documents. Evidence
`BeamDocs/tmp/sec2e2-qa`, `BeamDocs/tmp/sec2e2-worker`.
Next SEC2 candidates (SEC2d extra findings, not re-verified): SEC2f plaintext
`Documents/`/`Thumbnails/` sweep; `spdf-*` register without a journal row;
encrypted `*.tmp` in Secure* dirs; ML Kit/first-page caches never wiped without
App Lock; late OCR write leaking a living document's text files; dead
`securePdf`/`renamePdf`, unused `CREATING`.

*SEC2f* (2026-11-23). Scope checked on `7fb649ed`: `filesDir/Documents/` and
`Thumbnails/` are the live plaintext working area of scan import, enhancer,
optimizer, A4 normalization/copy, auto restore and `generateThumbnail`; every
flow adopts its output within one call; no row, journal or worker input names a
path there (legacy pending paths resolve to nothing since D3). Variant A
(startup sweep with the SEC2e time rule) proposed; variant B (moving the
working area) declined for now. Built by Rafael's colleague as `8df2c350`
(base `7fb649ed`): `PlaintextPdfLeftoverOwner`/`PlaintextThumbnailLeftoverOwner`,
`directoryIn(cacheDir, filesDir)`, owner directory must not be a symlink,
`PlaintextStartupSweepWriterGuardTest`. Independent QA PASS 10/10 (scenarios
from base code before the diff; mutations red; D0 sweep and an import right
after a cold start). Local full gate passed on `8df2c350` (CI minutes out until
12-01, required check off). PR #325 merged 2026-11-23 as `9b9a6b83` on Rafael's "Scal" ([skip ci] merge subject). Limits: the guard picks
writers by file list and allocation calls; uppercase `.PDF`/`.JPG` leftovers are
not swept. Evidence `BeamDocs/tmp/sec2f-qa`.

*SEC2g scope 2026-11-23* (Rafael: "ok usuń martwy kod"; Light tier, no behaviour
change). Checked on `9b9a6b83`: `SecureDocumentStore.securePdf` and `renamePdf`
have no production caller; `PdfFileManager.renameFile` is reached only from
`renamePdf`. Remove the three, their overrides in every test fake, the rename
tests, and the `never().renamePdf` verifications; tests that used `securePdf` as a
fixture get a test-source helper that creates an encrypted document through the
store's real API (no new production API for tests). The SEC2f guard keeps its
"no rename path" test as a regression guard, its rename exceptions go; the privacy
doc's SEC2f sentence about the inactive rename path is updated.
`PendingScanSessionStatus.CREATING` is NOT dead: `Converters.toPendingScanSessionStatus`
maps any unknown stored status to it, and cleanup never releases it (SEC2d item 8),
so it stays; a later protected-scope decision.
*SEC2g merged 2026-11-23* as PR #326 (`23dad234`, head `fd483433`, local full gate
green, [skip ci] merge subject) on Rafael's "Scal i posprzątaj". Also removed
`ReadablePdfCache.seedFromPlaintext`/`onArtifactRenamed` (dead through this slice)
and the `copyBufferBytes` parameter only they used. Test fixtures go through
`copyArtifactToStorageKey` helpers in test sources (`EncryptedStoreTestSupport.kt`,
`EncryptedSeedSupport.kt`). Removed tests: only those of the removed behaviour
(cache seeding from plaintext, rename). Evidence `BeamDocs/tmp/sec2g-worker`.

*SEC2h scope approved 2026-11-23* (Rafael: "Tak, w tej kolejności", after a
colleague's review; every point checked on `23dad234`). Three PRs in this order.
Phone copy of 2026-11-22 (counts only): 0 orphan `spdf`, every `SecureDocuments`
file has a registry row, 5 `dpdf` registry rows REGISTERED without owner and
without a file (2026-10-21/22) - out of scope for all three.

SEC2h-0, finalize must not delete a committed document's PDF (data loss).
`PendingScanDocumentRegistrar.savePendingDocument`: `committer.commitThumbnail`
writes the document row (`fileUri` = promoted `dpdf`) and finalizes the session in
one transaction, then `ensureActive()` delivers a cancellation that arrived during
the commit. The registrar's `catch (Throwable)` then calls `discardProduced`, whose
`artifacts.remove(promoted, DOCUMENT_PDF)` deletes without an owner check: the saved
document points at a deleted PDF, and the staged copy goes with the FINALIZED
session after a day. Finalize runs in a worker, so a WorkManager/system stop can
land there. Code-derived, not reproduced on a device.
- On a failure or cancellation the promoted PDF (and the rendered thumbnail source)
  is removed only when no committed row owns it; cancellation still propagates.
- Siblings: check every `DocumentArtifactCommitter` caller for the same pattern
  (cleanup after a cancellation that arrives after the commit) and fix those that
  delete a file a committed row owns.
- Acceptance: regression test through `savePendingDocument` with a cancellation
  delivered after the row is committed: the document row exists and its PDF still
  opens; a cancellation or failure before the commit still removes the promoted PDF;
  mutation back to the unconditional `remove` is red. Local full gate. Tier Full:
  Opus worker, QA Opus, `/code-review medium`; device run only if the test needs
  real Room (`:data:documents` androidTest on D0).

SEC2h-a, scan session through the commit journal. `DataPendingScanSessionCreator.persist`
adopts the staged PDF with `committer.commitArtifacts([File(STAGED_PDF, path)]) { upsertSession }`
instead of `register` plus a separate upsert; `register` goes. Recovery already
checks `pending_scan_sessions.stagedPdfRef` owners. Acceptance:
- Cancellation has two correct outcomes: transaction rolled back -> no session, the
  reserved copy is taken back; Room already committed -> the cancellation reaches
  the caller and the session and its readable PDF survive. Either way the
  pipeline's intermediate files (`obsoletePlainArtifacts`) are cleaned. Copy
  failure stays `SAVE_IO_ERROR`, session write failure `SESSION_SAVE_FAILED`.
- Kill test reproduces the post-restart state (after the copy, before the owner
  write), not a thrown exception: with a controlled clock the file stays before
  the 5-minute window, the first recovery pass after it deletes the unowned copy
  and closes the journal row.
- Real Room test forces the journal close to fail after `upsertSession` and asserts
  the session write rolled back too.
- Mutations red: journal close outside the transaction, back to `register`.
  D0 scan/import smoke. Local full gate. Tier Full.

SEC2h-b, promotion at finalize through the journal (dpdf copy and thumbnail in one
commit, a source kind that copies the encrypted staged file without deleting it).
Scoped after SEC2h-a; the SEC2h-0 regression test moves with it.

*SEC2h-0 merged 2026-11-23* as PR #327 (`f05e3549`, head `22200d0a`, local full
gate green on the head, [skip ci] merge subject) on Rafael's "Scal i posprzątaj".
Independent QA PASS 9/9 on `6de1648b` (JVM fresh run + D0). The data loss was
reproduced on real Room on D0 (unconditional remove -> committed PDF `Missing`).
Fix: `discardProduced` removes the promoted PDF only when
`ArtifactOwnerReferenceDao.isReferencedByOwner` finds no owner after the
transaction; a failing check keeps the file and logs
`pending_finalize_owner_check_failed` (code only). Second path found by QA:
`commitThumbnail(null)`/`commitArtifacts(emptyList())` now run through
`commitRowOnly` (NonCancellable `commitRow` + row capture, then `ensureActive`),
so an empty-sources commit always finishes before a cancellation reaches the
caller (also affects `Reset(null)` and an empty `.bdbak` workspace; QA found no
caller harmed). Sibling audit: Replacer, A4, bdbak/auto restore delete only
plaintext/generated files; RevisionCommitter `Reset(null)` safe (2 JVM tests).
Registrar now has 8 constructor dependencies (limit). Follow-up: nothing sweeps
an unowned `dpdf` left by a failed owner check. Evidence `BeamDocs/tmp/sec2h0-qa`,
`BeamDocs/tmp/sec2h0-worker`.

*SEC2h-a merged 2026-11-24* as PR #328 (`e29c4aa7`, head `a765051f`, [skip ci]
merge subject) on Rafael's "Scal i posprzątaj". Worker stopped by Rafael's usage
limit on 11-23 before the gate and was resumed from its local commit. Local full
gate green on `a2e3cca7`; later commits test-only. Independent QA PASS 16/16 on
`2f0f6988` (JVM fresh run, real-Room `PendingScanSessionCommitAndroidTest` 3/3 on
D0, mutations incl. back-to-`register` and close-outside-transaction red; import
smoke on D0). `register`/`discardRegistered` removed; the session stores exactly
`ArtifactRefCodec.encode`; the creator never removes a ref; log codes unchanged.
Grace-window race (copy + commit slower than 5 min) confirmed fail-safe by QA:
SQLite serialises claim and commit, the late commit is refused, result
`SESSION_SAVE_FAILED`; residual leak only if that rollback's delete also fails.
QA's two stronger assertions added on Rafael's "Tak, dodaj" (no result on a
post-commit cancel; plaintext kept until the session write), both mutation-red.
Project Memory gained the rule. Evidence `BeamDocs/tmp/sec2h-a-qa`,
`BeamDocs/tmp/sec2h-a-worker`. Next: SEC2h-b scope.

*SEC2h-b scope 2026-11-24* (checked on `e29c4aa7`; a colleague's review accepted
with three corrections, Rafael: "Tak, najpierw SEC2h-b0"). Split into two PRs.

SEC2h-b0, recovery must not claim a commit in flight. `ArtifactCommitJournalRecovery`
treats a missing target file as already deleted (`deleteArtifact`: `!exists -> true`)
and closes the journal row. `copyArtifactToStorageKey` writes a `.tmp` and publishes
with `renameTo` at the end, so a copy slower than the 5-minute grace window can
publish a file after recovery claimed its ref and closed the row. In process the
refused commit's rollback deletes it; a process death between `renameTo` and that
rollback leaves a file under a `DELETED` ref with no journal row, which nothing
finds again. Every `commitSources` caller shares this path (scan session creator,
thumbnail replacer, A4 copy, revisions, `.bdbak` and auto restore), so it is a
pre-existing defect, not one SEC2h-b adds. Fix: an in-process `@Singleton`
registry of live commit intents in `:data:documents`. The committer registers the
intent before `reserve` and unregisters it in a `NonCancellable` `finally` after
commit or rollback. The recovery pass never claims a live intent, whatever its age,
and counts it as deferred. The app is one process (no `android:process`) and
recovery runs in it (`ArtifactMaterializationWorker`), so a journal row of a dead
process can have no copy running. The grace window stays as a second guard. The
committer's own rollback calls `retireReserved` directly and is not blocked.
Acceptance:
- Copy stopped before `renameTo`, clock past the grace window, recovery pass: the
  intent is not claimed, the journal row stays open and the ref stays `REGISTERED`;
  released, the copy publishes and the commit succeeds with the row owning the ref
  and the journal empty. JVM test with a controlled clock plus a real-Room
  `:data:documents` androidTest on D0.
- Separate kill case kept: a journal row not registered as live (dead process),
  older than the window, is recovered (file deleted, journal closed); younger is not.
- An intent is unregistered on every exit (commit, declined row, copy failure,
  reservation failure, cancellation), so a later pass of a finished intent's
  surviving row still recovers it.
- Committer and recovery share one instance (no default constructor value).
- Live rows do not consume the recovery batch: a dead due row behind more than
  `limit` live rows is recovered in the same pass, and `deferred` counts a row that
  is both live and young once (added from the QA scenarios: one `.bdbak` restore
  reserves its whole workspace under one intent).
- Mutations red: live check removed from recovery; unregister before the rollback
  finishes (observed by a recovery pass while the rollback is paused); registration
  after `reserve`.
- Local full gate. Tier Full: Opus worker, QA Opus, `/code-review medium`.

SEC2h-b, promotion at finalize through the journal (after SEC2h-b0). PDF copy and
optional thumbnail in one `commitArtifacts`; new `CommitArtifactSource.KeptFile`
(copied like `File`, never deleted after commit or rollback, redacted `toString`).
Order: render from staged, then commit. `DocumentCommitResult.Failed` carries the
failed source index for `COPY_FAILED`; the registrar keeps `Existing` first, then
PDF copy failure -> `PdfUnavailable`, thumbnail copy failure -> `NotWritten`;
reservation failure -> `PdfUnavailable` (one shared reservation now; a
thumbnail-only reservation failure used to give `NotWritten`). A missing render
still saves the document without a thumbnail. Removed: owner check and its log
code in the registrar (8 -> 6 dependencies), `promoteToDocumentPdf`,
`DocumentArtifactStore.promoteStaged` and its implementation, the renderer's
promoted-copy fallback, `RoomDocumentArtifactStorePromotionTest`. The SEC2h-0
regression test moves to the new path. Privacy doc Storage Boundary passage on
promoted-output cleanup updated. Untouched: staged lifecycle and retention,
session creator, `FinalizePendingScanSessionUseCase`, schema, `Existing` retry,
OCR enqueue, the 5 historical `dpdf` rows on the phone, `CREATING`.

*SEC2h-b0 merged 2026-11-24* as PR #329 (`775059a0`, head `a45f7814`, base `e29c4aa7`,
[skip ci] merge subject) on Rafael's "Scal". `LiveCommitIntents` (`@Singleton`, counted map) in `:data:documents`; the
committer registers before `reserve` and unregisters in a `finally` around the whole
commit, rollback included; recovery excludes live intents in `due(..., liveIntentIds)`
(`NOT IN`, no schema change) plus a per-row `isLive` check, `deferredCount` = young OR
live. `retireReserved`/`retireTyped` and the window value unchanged; no default for the
registry; 6 `:data:backup` fixtures and `BdbakDeviceRestoreWiring` share one instance.
Journal rows of `ArtifactRetirement` are never registered and stay covered by the
window and the claim (QA showed them recovered while a commit is live). Accepted
trade-off: a commit hung inside a live process stays deferred until the process ends.
Worker: local full gate green on `46cd27f8`, 8 mutations red, 46 D0 tests green.
Independent QA PASS 10/10 on `46cd27f8` (JVM 87/87 incl. a throwaway test, D0 20/20,
mutations red). After QA, KDoc-only commit `a45f7814` (grace window named the second
guard; compile checked). Evidence `BeamDocs/tmp/sec2h-b0-qa`, `BeamDocs/tmp/sec2h-b0-worker`.

*SEC2h-b acceptance 2026-11-24* (checked on `775059a0`; a colleague's review accepted
with three refinements, Rafael: "Tak, wariant A" - the shared committer stays
unchanged). Tier Full: Opus worker, QA Opus, `/code-review medium`, local full gate,
`:data:documents` androidTest on D0.
1. Success: one document row; the row owns the new `DOCUMENT_PDF` ref and the
   thumbnail ref, `session.documentId` names that row, the journal is empty, the
   staged file still exists unchanged, the plaintext render is deleted. JVM + real
   Room on D0.
2. Cancellation (variant A, committer unchanged). A cancellation delivered at a
   suspension point before the copy finishes (render, reservation, a copy that
   throws `CancellationException`): no row, staged untouched, render deleted.
   After a thrown copy the reserved refs are retired and the journal is empty. A
   cancellation that reaches `reserve` after its transaction committed is rethrown
   without a rollback (`DocumentArtifactCommitter` 183-186, unchanged under variant
   A): those refs stay `REGISTERED` with open journal rows until the recovery pass
   after the window retires them (QA finding, checked on `775059a0`). A cancellation of the `Job` while a real
   synchronous copy is held on a controlled barrier, after which the copy returns
   success: the commit completes (row, readable PDF, staged intact) and the
   cancellation reaches the caller. A fake copy that throws does not count for
   the second case. The SEC2h-0 test (cancellation after the row committed) moves
   to the new path. JVM + D0.
3. Results: `Existing` first (no reservation). PDF copy failure -> `PdfUnavailable`,
   thumbnail copy failure -> `NotWritten`, reservation failure -> `PdfUnavailable`.
   A lost race (`Existing` after a declined row): only the losing attempt's
   artifacts go, the winner's PDF still opens. Every failing branch: refs retired,
   journal empty, staged intact. JVM; plus a new D0 test forcing a declined row
   write that checks the `dpdf` file, the ref state and the empty journal.
4. No render: the document is saved without a thumbnail, PDF-only commit. JVM.
5. Finalize journals the PDF. Through the registrar: before the first copy, journal
   rows for the PDF and the optional thumbnail exist under one `intentId`. After a
   simulated restart (empty `LiveCommitIntents`): before the grace window the files
   stay; after it, recovery deletes the orphaned targets, closes the rows and keeps
   the staged file. A hand-made journal row does not count. JVM, controlled clock,
   plus a real-Room twin on D0 (QA finding).
6. `CommitArtifactSource.KeptFile` is never deleted after commit or rollback; its
   `toString` is redacted; `File` is still deleted after commit. JVM (committer).
7. Removed: `promoteToDocumentPdf`, `DocumentArtifactStore.promoteStaged` and its
   implementation, the renderer's promoted-copy fallback,
   `RoomDocumentArtifactStorePromotionTest`, the registrar's owner check and its log
   code; registrar 8 -> 6 dependencies. A grep of `*.kt` across all modules finds no
   old name (KDoc in `DocumentArtifactCommitter` included; historical plan docs keep
   theirs). `isReferencedByOwner` stays (sweep and journal store use it). Tests that
   compare a whole `Failed` value are updated to the new value, not weakened to
   `is Failed`.
8. Mutations red: `KeptFile` deleted like `File`; failed source index ignored on
   `COPY_FAILED`; the `dpdf` copy back outside the journal.
9. Privacy doc Storage Boundary passage on promoted-output cleanup updated; logs
   carry `SafeErrorCode` only.

*SEC2h-b merged 2026-11-24* as PR #330 (`7e322eea`, head `c0bffae8`, base `775059a0`,
[skip ci] merge subject) on Rafael's "Scal". Finalize commits the staged PDF as
`CommitArtifactSource.KeptFile` and the optional render as `File` in one
`commitArtifacts`; `Failed` carries `failedSourceIndex`; registrar 8 -> 6 dependencies;
`promoteToDocumentPdf`, `promoteStaged` (and `ArtifactWriteResult`, its only user), the
renderer fallback and `RoomDocumentArtifactStorePromotionTest` removed; committer
cancellation unchanged (variant A). Worker: local full gate green on `0eb4c77d` (later
commits doc and test only), 3 mutations red (JVM and D0), D0 27/27. `/code-review medium`:
one doc finding fixed, two rejected as plan-mandated. Independent QA PASS 11/11 on
`5bf9d828` (JVM `:data:documents` 397, `:data:backup` 233, `:data:signatures` 39; D0
23/23). After QA, `c0bffae8` adds a D0 test that the committed PDF reads back as the
staged plaintext (no second envelope), 6/6 green on D0; not mutation-proven. Open product
question (not a defect): a thumbnail copy failure fails the whole save (`NotWritten`)
instead of saving PDF-only. Evidence `BeamDocs/tmp/sec2h-b-qa`, `BeamDocs/tmp/sec2h-b-worker`.

*SEC2i scope approved 2026-11-24* (Rafael: "Ruszaj", variant A, after a colleague's
review with four refinements; checked on `7e322eea`). ML Kit scanner output left in
plaintext. Device fact on `BeamDocs_D0` (App Lock off, synthetic data, counts only):
after a scan, `cache/mlkit_docscan_ui_client` holds 1 file (`%PDF-`, the whole scan)
after return, after "Save document", after backgrounding, after a process restart and
after reopening and cancelling the scanner. Nothing in the app deletes it; only
`clearReadableCaches`, called from `AppLockViewModel:56` when App Lock is on.
Variant B (wipe on every background without App Lock) declined: backgrounding says
nothing about whether the import finished reading the file.
Scope:
- Document scan: after `PendingScanSessionCreationResult.Success` for a SCAN source
  (one `commitArtifacts { upsertSession }` since SEC2h-a), delete that result's file.
  A failed cleanup is counted and the import stays successful. Import failure keeps
  the file (the only copy); the startup sweep takes it later.
- Signatures: a scanned signature PDF is deleted after `SelectSigningSignatureResult.Selected`
  (signing session) and after the signature is saved (`SignatureSettingsScreen` path).
- Deletion requires both: the result came from the ML Kit scanner, and its canonical
  path lies inside `cacheDir/mlkit_docscan_ui_client`. Only that one file goes.
- Startup sweep: a `ProcessLeftoverOwner` for `mlkit_docscan_ui_client` under the
  SEC2e time rule (boundary fixed at process start; older than boundary minus 10 min
  goes; equal, newer, future or unreadable stay).
- Untouched: App Lock behaviour (incl. active-scanner skip), SAF imports, first-page
  preview cache (separate product decision), schema.
Acceptance:
1. Saved scan, App Lock off: this result's file is gone, a second fresh result file
   in the same directory survives, the document opens. JVM + D0 device step.
2. Scan discarded later in review: the file is already gone after import. D0.
3. Import failure: the file stays; a later process start past the window removes it. JVM.
4. Cleanup failure after a successful import: counted, import result unchanged. JVM.
5. Signature: after `Selected` (and after a saved settings signature) the scanned PDF
   is gone; on D0 the signature can still be placed and the signed document saved.
6. A SAF source is never deleted and stays readable; a path outside the scanner
   directory (incl. via `..`/symlink) is never deleted. JVM.
7. Startup sweep: files just below, exactly at and just above the threshold, measured
   from process start even when the sweep runs later; a result written just before the
   process start survives the sweep and still imports. JVM.
8. App Lock regression: existing `AppLockViewModelTest` incl. the active-scanner case green.
9. Logs carry counts only; privacy doc and Project Memory passages updated.
10. Mutations red: deletion before the session commit; whole-directory wipe instead of
    one file; ML Kit/SAF distinction dropped; sweep without the time rule.
Tier Full: Opus worker, QA Opus, `/code-review medium`, local full gate, D0 only.
Refined from the QA scenarios (2026-11-24):
- "Came from ML Kit" is carried as a type from the scanner result (today `PdfReady`,
  `SelectSigningSignatureRequest.Pdf` and the settings `onPdf` carry only an
  `OperationalUri`); the document path already has `sourceType` SCAN vs IMPORT. The
  canonical-path containment is a second, independent check, so mutation 10c is
  distinguishable from a path-only check.
- Criterion 1 needs the D0 step (canonical `/data/user/0` vs `/data/data`): a
  one-sided canonicalisation would silently delete nothing.
- A cancellation after the session row committed, or a stale handoff preview that
  never calls `onScannerResult`, leaves the file for the startup sweep: safe and
  accepted.
- The worker checks on D0 whether ML Kit writes a direct child of the scanner dir;
  if it uses a subdirectory, the owner covers it.
- `ProcessLeftoverOwnerBindingTest` gets the new owner. Criterion 9 is checked by
  reading the diff.

*SEC2i merged 2026-11-24* as PR #331 (`3754e1f4`, head `999c8702`, base `7e322eea`,
[skip ci] merge subject) on Rafael's "Scal". `ScannerOutput` origin type in
`:core:scanner`, one deletion rule `AndroidScannerOutputCleaner` in `:core:storage`
(canonical containment + `file` scheme), discard after the session commit, after
`Selected` (in `NonCancellable`, review fix) and after a saved settings signature;
`MlKitScannerOutputOwner` under the SEC2e time rule. K2 contract with six invariants
in the privacy doc. Worker: local full gate green on `999c8702`, 5 mutations red,
D0 scan/sibling/sweep/signing steps. Independent QA PASS 10/10 (86 JVM tests, 4 own
mutations, D0 incl. the Settings signature path). ML Kit writes a direct child via
`file://` (observed on D0).

*SEC2i-b scope 2026-11-24* (Rafael: "Scal i zrób te dwie uwagi"; the two QA findings
of SEC2i, no behaviour change):
1. Seal the origin: no production code outside `:core:scanner` can make a
   `ScannerOutput` (or a `ScannerResult.PdfReady`) from an arbitrary URI; today the
   public `PdfReady` constructor and `copy` allow it. Tests get a test-only way in.
2. Reverse the module edge: drop `:core:storage` -> `:core:scanner` (it puts the ML Kit
   scanner library on storage's classpath). `:core:scanner` owns its output cleaner and
   its leftover owner and depends on `:core:storage`; the scanner directory name has one
   owner, and the App Lock wipe of that directory keeps working without a copied
   constant.
Acceptance:
1. A compile-time or structural check proves that code outside `:core:scanner` main
   cannot construct `ScannerOutput`/`PdfReady` from a URI (a source in another module
   that tries fails to compile, or a gate test fails on it); mutation: re-open the
   constructor -> the check is red.
2. `:core:storage` has no dependency on `:core:scanner` (build file and dependency
   report); no module except the scanner wiring gets ML Kit through storage.
3. Behaviour unchanged: every SEC2i test (scan VM, signature use case, settings VM,
   cleaner, sweep, binding with the same owner set) and `AppLockViewModelTest` green
   without weakened assertions; the App Lock wipe still clears the scanner dir unless
   a scanner is active (test).
4. D0 smoke: one real scan + save leaves 0 scanner files and the document opens;
   startup sweep still removes an old scanner file.
5. Docs: Development Rules scanner bullet and the privacy-doc K2 contract (owner,
   consumers) match the new layout; "Contract and impact" section in the PR.
Tier Full (protected privacy rule moves): Opus worker, `/code-review medium`, local
full gate, D0 smoke, small independent QA (about 5 scenarios).
Refined from the QA scenarios (2026-11-24):
- Criterion 1 needs a persistent structural gate test (a compile-only seal cannot
  stay red in CI): it fails when `ScannerOutput`/`PdfReady` is constructible outside
  `:core:scanner` main (public constructor, a public `copy` on the data class -
  `@ConsistentCopyVisibility` or not a data class - or a public factory taking a
  URI, or `@Suppress("INVISIBLE_*")` around them). The mutation re-opens the seal.
- Criterion 2 gets a core-to-core rule in `ModuleDependencyDirectionTest`
  (`:core:storage` must not depend on `:core:scanner`), mutation re-adds the edge.
- Criterion 3: the App Lock scanner-dir wipe is proven through the production
  wiring (an `:app` binding/wiring test), not a directory passed in by hand.
  `ScanBoundaryTest` may change, but still pins no raw `Uri` in the public model and
  the mapper as the only producer. Test and assert counts of the SEC2i tests do not drop.

*SEC2i-b merged 2026-11-24* as PR #332 (`a007be5f`, head `3ecc1bb9`, base `3754e1f4`,
[skip ci] merge subject) on Rafael's "Scal". `PdfReady` internal constructor +
`@ConsistentCopyVisibility` (without it `copy` stays public on Kotlin 2.4.21, checked
with javap); tests reach it through `:core:scanner` test fixtures only.
`ScannerOriginSealTest` (7) pins constructor, copy, producers, URI factories,
`@Suppress("INVISIBLE_*")` (which does compile on 2.4.21) and fixture use. `:core:scanner`
owns `AndroidScannerOutputCleaner`, `MlKitScannerOutputOwner` and the one directory
name (`MlKitScannerCache`), depends on `:core:storage`; storage takes the App Lock wipe
directory through an `ExternalScannerCache` `@IntoSet` contribution, proven by an
`:app` wiring test. A re-added storage -> scanner edge fails as a Gradle cycle;
`ModuleDependencyDirectionTest.storageMustNotDependOnTheScanner` adds the rule. SEC2i
test/assert counts unchanged (binding test 6/15 -> 7/21). Worker: local full gate
green on `3ecc1bb9`, 8 mutations red, D0 smoke. Independent QA PASS 6/6 (own seal
and wiring mutations, compile probes, dependency reports, D0). K2 invariants 7-8.
Evidence `BeamDocs/tmp/sec2i-b-qa`, `BeamDocs/tmp/sec2i-b-worker`. Next: K2a, K2b (both merged 2026-11-24, see K2).
Remaining SEC2 candidates from the SEC2d inventory, to re-verify on `origin/main`
before scoping: OCR text artifacts of a living document (a kill between the file
write and the commit, and `deleteTextArtifact` ignoring a failed delete, leave
files the sweep never takes); the first-page preview cache (`fpv-*.jpg`,
plaintext, bounded only by its size cap) is never wiped without App Lock, a
product decision as much as a gap.

*SEC2j scope 2026-11-24* (checked on `1db2d542`; variant A, criteria 3, 10 and
11 refined from a pasted review that approved the direction; awaiting Rafael's go).
OCR text files of a living document. Re-verified on `main`:
- `DocumentsRepositoryImpl.updateOcrSuccessWithArtifact` (:328) writes the new
  `document_<id>_<kind>.bdtxt` files, then commits the row, then settles files
  (C0.9). A kill after the files and before the commit, or after the commit and
  before the previous result's files go, leaves encrypted OCR text no column
  names. `OrphanTextArtifactSweep` (:77) removes only files whose document row
  is gone; the security doc says so on purpose ("A missing ref is never
  evidence ... while the row exists the file is out of this sweep's scope").
  Changing that is the decision of this slice.
- `SecureTextArtifactFiles.delete` (:58) ignores `File.delete() == false` and
  `deleteTextArtifact` returns `Unit`; the save failure path deletes unchecked.
  Callers: `settleFiles` both branches, `DocumentDeletionCoordinator` tail
  (:187, already backed by the sweep).
- Only one writer of these names: `updateOcrSuccessWithArtifact` (three kinds:
  layout, text snapshot, quality summary). `OCR_DERIVED_*` files belong to the
  D1b cleanup (`RetiredOcrCacheArtifactStore`). Registry `dtext` storage keys and
  `EDITING_ELEMENTS` payloads live in the same directory but never carry the
  `document_` prefix, so `documentIdOf` refuses them.
- `DocumentsRepositoryImpl` is at 8/8 constructor dependencies and 493/500
  lines, so the OCR result write has to leave it before it gains anything.

Variant A (recommended): end-state delete plus the sweep extended to living
documents, guarded by an in-process live-write registry like SEC2h-b0.
Variant B: end-state delete plus the grace window alone (no registry, no
extraction); correctness would rest on timing, which SEC2h-b0 rejected for
commits.

Acceptance criteria (variant A):
1. `deleteTextArtifact` answers the end state, as `deleteArtifact` does since
   SEC2c: a value that names no file, a missing file, or a file gone despite a
   throw is `true` without a log; a file that stays, a throw that leaves it or an
   unreadable end state is `false` with one safe code. JVM tests in
   `:core:storage`; every test double updated (K3a: abstract members).
2. A `false` while settling an OCR result never fails the result; it is counted
   in one count-only log code. JVM test.
3. The sweep removes a file of a living document when its kind is layout, text
   snapshot or quality summary, none of that document's three columns resolves
   to it (canonical paths), it is older than the grace window, no OCR write for
   that document is live, and no reader is inside the gate. Order: list the
   directory, then take the live snapshot, then read the columns; a document
   live in that snapshot is skipped whatever its files' age. A write that
   registers after the snapshot cannot own a listed file (it registers before
   its first file). JVM test, red on `main`. Forced-order test (review 11-24):
   the sweep has listed and holds the old columns, the writer commits a new
   result and unregisters, then the sweep decides: the committed file survives
   and reads back through the stored ref. The decision never rests on columns
   read before the live check. The reader gate is checked again before the
   first deletion, as `OrphanThumbnailSweep` does: a reader entering after the
   pass started stops it before it deletes (forced-order test).
4. Kept, each with a JVM test: a file any of the three columns names; a young
   file; a file of a document with a live OCR write, at any age; `OCR_DERIVED_*`
   files; names without the `document_` prefix; unparseable names; other
   directories. A deleted document's files go as before (existing tests green).
5. The live registry (`@Singleton`, no default, shared by the writer and the
   sweep) holds the document from before the first file is written until its
   files are settled, on success, failure and cancellation. JVM tests; a binding
   test pins the shared instance.
6. Real Room (`:data:documents` androidTest on D0): files written with no commit
   (simulated kill) are swept after the grace window on a living document; a
   committed result's files survive the pass; a previous result's file left by a
   failed delete is swept.
7. Extraction: the OCR result write leaves `DocumentsRepositoryImpl` into its own
   class in `:data:documents`; the repository stays within 8 dependencies and
   500 lines; the C0.9 tests stay green unchanged in intent. If the
   `DocumentOcrState` role moves, `DocumentRoleBindingContractTest` follows in
   the same slice.
8. Docs: the security doc's sweep rule and Project Memory's C0.9 line are
   superseded, with the K2 four-field contract for the sweep and for
   `deleteTextArtifact`; PR body has `## Contract and impact`.
9. Logs: counts only, never a path, id or kind.
10. Progress under the batch limit (review 11-24): today
    `FileSystemOrphanTextArtifactStore.candidates` (:63) applies `.take(limit)`
    before the database decides, so 24 old files in use can hide an orphan at
    position 25 forever (already true for deleted documents, since living
    documents' files are listed too). The limit bounds deletion attempts, not
    candidates, as `OrphanThumbnailSweep` does since SEC2b; registry reads are
    chunked. JVM test: more files in use than the limit, plus one orphan behind
    them: the orphan goes within one pass, every used file stays.
11. A failed write of the file itself (review 11-24):
    `SecureTextArtifactFiles.save` (:25) deletes a half-written encrypted file
    unchecked and returns no ref. It reports the end state like (1) (one safe
    code when the file stays, nothing else), and the sweep takes what stays: the
    name carries the document id, no ref is needed. JVM test forces a partial
    encrypted file to remain after an encryption failure: no path, id or kind in
    any log; the next pass after the grace window (registry released) removes it.
Coordinator rulings from the QA scenarios (11 written, `BeamDocs/tmp/sec2j-qa`):
O1, a value naming an existing file that is not an encrypted text artifact is
never deleted and answers `true` without a log (not this store's to remove; a
legacy or corrupt value would otherwise log on every settle). O2, a deleted
document's files go as before, every kind; the three-kind filter applies to
living documents only. Fact added: `artifactFileFor` (`SecureTextArtifactFiles`
:69) appends a uniqueness suffix when a file of that kind exists, so the kind
filter must accept suffixed names; a reprocess is the main orphan source.
Proof that matters most: after a process death the orphan goes, and in a live
process a file Room has just committed stays readable (6 and the forced-order
test of 3 together).
Tier: Full. Mutations red (no live check, no column comparison, no kind filter,
delete answer ignored, columns read before the live snapshot, reader gate only
at entry, limit applied before the database), full gate, D0 androidTest run, independent QA agent,
`/code-review medium`. Untouched: the OCR pipeline and scheduling, the
deletion flow, the D1b cleanup, the first-page preview cache.

*SEC2j built 2026-11-25* as PR #335 (head `4fb8004e`, base `1db2d542`). One Opus worker (stopped once by the 5-hour usage limit, resumed with its
context). `DocumentOcrStateImpl` takes the OCR result write out of
`DocumentsRepositoryImpl` (now 7 dependencies, 352 lines; role rebound,
`DocumentRoleBindingContractTest` updated); `@Singleton LiveOcrResultWrites`;
`deleteTextArtifact` answers by end state through `EndStateFileDeletion` (shared
with `deleteArtifact`); the sweep takes living documents' unnamed files (three
kinds, suffixed names, canonical paths), list -> live snapshot -> columns, limit
on deletion attempts, columns read in chunks of 500, and a per-file live and
identity recheck under the registry lock before each deletion (from the review:
a recreated name could otherwise be deleted). New DAO projection, no schema
change. Red on `1db2d542`: an unnamed, old, suffixed layout file of a living
document was kept. Worker: local full gate green on `4fb8004e`, D0 5/5,
11 mutations red, `-Mode pr` green (coordinator re-ran it). Independent QA PASS
11/11 on `4fb8004e`: its own scoped JVM runs, 4 throwaway tests (reader after the
first deletion, failed delete counts as an attempt, `/data/data` vs
`/data/user/0` alias kept, throwing column read deletes nothing), D0 9/9, its
own mutation (snapshot after the column read) red. Not covered: a real kill
between the commit and the settle (the failed-delete case reaches the same end
state). Deferred, pre-existing (moved code): two overlapping OCR writes for one
document can make the second settle delete its own committed file through a
reused name; undeletable orphans at the front of the listing can use the attempt
budget on every pass (same design as `OrphanThumbnailSweep`). Evidence
`BeamDocs/tmp/sec2j-worker`, `BeamDocs/tmp/sec2j-qa`.

*SEC2j merged 2026-11-25* as PR #335 (`441595c7`, head `4fb8004e`, base `1db2d542`,
[skip ci] merge subject) on Rafael's "scal" after QA PASS 11/11 and `-Mode pr`.
Cleaned: local and origin branch, both agent branches, worker worktree
unregistered (its empty folder stays locked by a process's working directory;
delete it later). Open SEC2 work, each only on Rafael's OK:
(1) overlapping OCR result writes for one document: `artifactFileFor` reuses a
freed name, so the second write's settle can delete the file its own committed
row names (pre-existing, moved unchanged into `DocumentOcrStateImpl`);
(2) undeletable orphans at the front of the listing can spend the attempt budget
on every pass of the text sweep (same design as `OrphanThumbnailSweep`);
(3) the first-page preview cache decision (plaintext `fpv-*.jpg`, never wiped
without App Lock).

*SEC2k merged 2026-11-25* as PR #336 (`aa78321d`, head `14505e77`, base `441595c7`,
[skip ci] merge subject) on Rafael's "scal" after QA PASS 10/10 and `-Mode pr`.
Fixes open item (1). Rafael chose a per-document lock over skipping the write's own
new refs: the skip missed a second path (`getUniqueName` checks `exists()` before the
file is created, so two writes can pick one path, and a cancelled older write's
failure settle deletes a file the newer committed row names). `OcrResultWriteLocks`
(one entry per document while a writer holds or waits; last one out removes it) is
held in `DocumentOcrStateImpl` from reading the earlier result to the end of
`settleFiles()`; `LiveOcrResultWrites` unchanged. Evidence: `OcrResultWriteSerializationTest`
11 tests (first-free-name fake, gated order, no sleep), 7/11 red without the lock;
mutations M1-M5 red; full `-Mode kotlin` gate green on `7d5e2c9f` (head only added an
`:app` binding test + docs, re-run 3/3); D0 smoke (built-in PDF text path, not ML Kit;
no re-OCR in the UI). Synthetic document "Sec2k-synthetic2" left on D0. Cleaned: worker
worktree, local and origin branch. Review follow-up, pre-existing and out of scope:
`updateOcrStatus` takes no lock, so a replaced worker's late DONE can land after a newer
run's NO_TEXT/PROCESSING (contract marks it "(observed)"). Still open: (2) sweep
starvation, recorded only as possible with 24 repeat failures and a stable order
(`listFiles()` does not guarantee one; no real trigger shown); (3) the `fpv-*` retention
decision.

*SEC2l merged 2026-11-25* as PR #337 (`53a63ae7`, head `70146639`, base `aa78321d`,
[skip ci] merge subject) on Rafael's "scal" after QA PASS 6/6 (reduced QA, approved) and
`-Mode pr`. Variant A with Rafael's refinements: `updateOcrStatus` takes the same
per-document `OcrResultWriteLocks` lock as the result write and checks cancellation under
it before the DAO; the DAO query is unchanged. The lock orders writes, it does not reject a
late write of an older run (variant B, a run token, would; not chosen). Contract invariants
(6)-(9) in `BeamDocs_Security_Privacy_Architecture.md`: ordering, cancellation boundary,
wait cost (a post-scan PENDING may wait for a whole result write; untimed), non-reentrancy
(code read only). Evidence: `OcrStatusWriteOrderingTest` 9 tests, 6 red on `aa78321d`
(reproduced by QA); M1/M2 red; full `-Mode kotlin` gate green on the head;
`DocumentsDaoTargetedWritesTest` 3/3 and an OCR smoke on D0 (native PDF text path).
Cleaned: worker worktree (a background process held it until the worker was stopped),
local and origin branch. Review follow-up, pre-existing and out of scope:
`EnqueueDocumentOcrUseCase.withStatus` can skip the enqueue when Room commits PENDING and
then reports the caller's cancellation. Also observed: a READY OCR artifact row stays after
a later NO_TEXT/FAILED (Detail shows layout only on DONE).

*SEC2m merged 2026-11-25* as PR #338 (`8954ad82`, head `81bc011a`, base `53a63ae7`,
[skip ci] merge subject) on Rafael's "scal" after QA PASS (narrow QA, 5 scenarios) and
`-Mode pr`. Variant A with Rafael's two corrections: `withStatus` runs PENDING, enqueue and
the report-then-FAILED fallback in one `withContext(NonCancellable)`, then
`ensureActive()`; `afterPostScanReview` also checks cancellation after a snapshot read that
returned normally (review fix; the read stays cancellable). Contract in
`BeamDocs_App_Flow.md` C3 (four fields) with Rafael's guarantee wording; SEC2l invariant (8)
aligned. Pinned behaviour changed on purpose: a cancelled caller whose PENDING write fails
now gets the report and FAILED (use-case test and the two caller tests updated). Evidence:
AC1-AC3 and both caller tests red on `53a63ae7` (reproduced by QA); M1-M3 red; full
`-Mode kotlin` gate green on the head. AC6 JVM only: the A4 copy has no UI entry point and
the post-scan path that reaches `withStatus` could not be driven on D0. Cleaned: worker
worktree, local and origin branch.

**Open findings for later (each only on Rafael's OK):**
- **A4 copy has no UI entry, by documented decision (not a defect).** No screen sends
  `DocumentDetailAction.CreateA4Copy`; `canCreateA4Copy` is computed but not read.
  `BeamDocs_Project_Memory.md:305-309` and `:1937-1939` keep A4 copy as a storage/document
  capability, removed from the Detail overflow on purpose; a user-facing action needs a
  separate approved surface decision. Product question for Rafael, no urgency: reintroduce
  it through that decision, or remove the capability (use case, writer, action, tests).
- ~~Post-scan snapshot outside the SEC2l lock~~: fixed by SEC2n (below).
- ~~**`onEnqueueFailed` throwing skips FAILED**~~: fixed by SEC2o (below).
- ~~**Duplicated post-decision sequence (since SEC2n)**~~: fixed by SEC2o (below).
- From SEC2j: ~~(2) sweep starvation~~: closed as won't-fix 2026-11-26 (below);
  ~~(3) `fpv-*` retention decision~~: fixed by SEC2p (below). ~~Observed: READY OCR artifact
  row kept after a later NO_TEXT/FAILED~~: closed as won't-fix 2026-11-26 (below).

*SEC2n merged 2026-11-25* as PR #339 (`7b4af1d0`, head `7c723078`, base `8954ad82`,
[skip ci] merge subject) on Rafael's "scal" after QA PASS 6/6 and `-Mode pr`. Variant A after
a pasted review (Rafael: the race needs only one PROCESSING write in the gap to interrupt a
running recognition; a re-run may end FAILED/NO_TEXT, so the earlier result is not
guaranteed back). New abstract `DocumentOcrState.requestOcrIf(id, shouldRequest, request,
onRequestFailed)` under `OcrResultWriteLocks`: lock wait, read (`getOcrRequestRow`
projection, no schema change) and the policy stay cancellable; from a "start" decision the
PENDING write, the scheduler lambda and report-then-FAILED (FAILED straight through the DAO:
the lock is not reentrant) run `NonCancellable`, then `ensureActive()`. Policy only in
`PostScanOcrEnqueuePolicy`; the `enqueue` call stays in the use case. Beyond the brief: the
unused `DocumentQueries` parameter of the use case removed (13 test constructions, one
androidTest line). Evidence: `PostReviewOcrRequestTest` 13 tests; M1 (read outside the
lock, the base order) red, reproduced by QA; M2-M5 red; full `-Mode kotlin` gate green on
`3b3e9b98` (later: KDoc, DAO method moved, one added test 13/13); D0 smoke import +
post-scan save to DONE. Cleaned: local and origin branch, worktree unregistered (its empty
folder stays locked by a process's working directory, like SEC2j's).

*SEC2o merged 2026-11-25* as PR #340 (`99d04556`, head `4b684465`, [skip ci] merge subject)
on Rafael's "scal". It closes two findings above. (a) One site for the post-decision
sequence: `withStatus` (SEC2m) and `requestOcrIf` (SEC2n) both call
`markPendingThenRequestOcr` (`:domain:documents`, `domain/usecase/OcrRequestSequence.kt`;
not `domain.ocr`, which `:domain:ocr` owns: the split-package gate caught it) and pass their
own status writes (`withStatus` through `updateOcrStatus`, which takes the lock;
`requestOcrIf` straight to the DAO under the lock it holds). Each caller hands on its own
cancellation after the helper, so both lock-wait boundaries stay as they were. (b) FAILED is
written in `finally`; a throwing report callback still reaches the caller. Today's callbacks
do not throw (latent gap). Contract notes in `BeamDocs_App_Flow.md` C3 (SEC2m invariant 2,
SEC2n invariant 4) and `BeamDocs_Security_Privacy_Architecture.md` (OCR write lock
invariant 10). Evidence: two new tests (use case + real `DocumentOcrStateImpl`); without the
`try/finally` exactly those two are red; local full gate green. No device QA (no UI or
worker path change). Cleaned: worktree, local and origin branch.

*SEC2p merged 2026-11-26* as PR #345 (`c6b5d22c`, head `8557a939`, base `ea5c3962`,
[skip ci] merge subject) on Rafael's "Scal". Closes the `fpv-*` retention finding. Measured
first on A065 (60 trials per variant, `pdf_render_request_timing`, threshold 50 ms p95):
rendering instead of the plaintext disk cache cost +55 ms, so the disk cache stays;
decrypting an encrypted entry in RAM cost p95 28 ms against 10 ms plaintext and 105 ms
render. Built: page-0 previews are `DocumentEnvelopeCipher` v2 envelopes `fpe-<slot>.enc`,
JPEG compressed straight into `encryptStreaming` (no plaintext JPEG on disk), read by
`decryptBytes` + `decodeByteArray` in memory. Disk storage extracted into
`FirstPagePreviewDiskStore` (`:core:storage`, `core.file`); `PdfFirstPagePreviewCache.kt`
549 -> 472 lines, its S2 ceiling removed. Publication: ciphertext temp, renamed after the
stream closes, meta last. Legacy plaintext `fpv-*` purged by name before the first write
of a process and from the startup leftover sweep (not only from
`DocumentsStartupMaintenance`, which a direct document open skips). Meta stays plaintext
with document ID and hashes only. Contract in `BeamDocs_Security_Privacy_Architecture.md`
-> Storage Boundary (7 invariants). Evidence: `FirstPagePreviewDiskStoreTest` 13 tests,
instrumented test 3/3 on D0 with the real Keystore key, 5 mutations red, full gate green on
`753b6439`, `-Mode pr` on `8557a939`; QA PASS 10/10 on D0; criterion 10 on A065: p95 31 ms
(median 27, 60/60 valid, limit 63 ms), legacy `fpv-*` 50 -> 0. Cleaned: worker worktree,
local, agent and origin branches; local evidence folders deleted 2026-11-26.

**Closed as won't-fix 2026-11-26** (Rafael "Tak, wszystko"):
- Sweep starvation (`OrphanTextArtifactSweep`, `OrphanThumbnailSweep`, 24-attempt budget):
  needs 24 repeated failures with a stable `listFiles()` order; no real trigger.
- READY OCR artifact row kept after a later NO_TEXT/FAILED: harmless, Detail shows the
  layout only on DONE.

**Still parked:** A4 copy UI entry (product surface decision for Rafael, see the first
item above). No other SEC2 finding is open.

**SEC3. Forced-ordering race tests.** Every concurrency fix gets a test that
forces the failing order: JVM tests with controlled suspension points, plus
real Room in `:data:documents:connectedDebugAndroidTest`. An emulator smoke
(Q3) or a passing happy path does not count as race evidence. Starts with
C0.1, C0.3 and C0.4. *Measured:* concurrency fixes with a forced-order test.

**SEC4. Dependency vulnerability scanning (DQ9).** Lands with T8.

*Decided 2026-11-25* (Rafael: "Po 1.12, z Actions"): Dependabot security alerts,
fed by GitHub's automatic dependency submission. For Gradle, GitHub's docs list no
static detection of dependencies (transitive included); the dependency graph comes from
automatic dependency submission, a built-in Actions workflow that resolves build-time
dependencies, so it costs Actions minutes in this private repository. Enable it after
2026-12-01, when the minutes return, together with restoring the required CI check.
Enabling is a repository settings change: Rafael does it, or the agent does it on his
explicit OK. Before enabling, check that alerts are available for this private repository
on the current plan, then confirm the first submission run lists Gradle dependencies
(direct and transitive). No Dependabot version-update PRs: T8's quarterly dependency day
stays. The app is not released, so nobody is exposed meanwhile; an open alert is part of
the release gate.

## 8. Sequence

```text
M1 (struck) → C0.1 → C0.1a → C0.2 → C0.3 (= C2) → C0.4 → C0.5 → C0.6 → C0.7 → C0.8
   → C1.0 → C0.9 → C1a-c → C3 → (DQ1 approved) D0 → D1 → D1a → D1b → D2 (drain, proven) → D3 (bridges,
     then version 34 last) → D4 → D5
   → T0 (done) → T1 (done) → T2 (done) → T3 (done) → T4 (done) → T4b (done) → T6a (done) → T5-test (done) → T5a (done) → T5b (done) → T5c (done) → T6 (done) → T8 (done)
   → B1 (done) → B2 (done) → B3a (done) → B3b (done) → B4 (done) → B5 (done) → B6 (done)
   → F1 (done) → F2 (struck, DQ6 = no) → F3 (done) → F4 (done)
S1-S3, Q1-Q3 and H1-H3 can be interleaved after T2; Q4-Q6 and T7 are optional.
K and SEC grow with C0: each C0 slice adds its K2 contract and its SEC2/SEC3
tests; the K1 gate lands once two protected decisions are registered, K3 with
B1, SEC4 with T8.
BK0-BK4 (DQ10) are a release condition, independent of D; a BK slice with a
schema change does not land between D0 and D3.
```

C0 starts by re-verifying each finding on the current `origin/main`; a finding
that no longer reproduces is closed with that evidence, not fixed blind.

Feature work may continue in parallel with everything except phases C0 and D.
C0 touches the save, OCR, deletion and restore paths that feature work also
uses. No new data-model change lands between D0 and D3, because it would
have to be folded into `MIGRATION_33_34`. C0.4 needs no schema change.

## 9. Risks And Rollback

| Risk | Where | Mitigation / rollback |
|---|---|---|
| A targeted `UPDATE` misses a column the old full-row write carried | C0.1 | One test per column the operation owns, and a test that the columns it does not own survive a concurrent write. |
| An orphan check deletes a staged PDF that is still needed | C0.2 | Absence comes from a DAO existence query, never from a read that can fail. The active lease is respected. Synthetic device check before merge. |
| The recovery claim blocks a legitimate commit | C0.4 | Tests for both orders. A commit that loses the claim rolls back cleanly, and the user sees the existing failure, not a missing document. |
| Honest restore counts change user-facing messages | C0.5 | Any new message key goes through protected-scope approval; the existing messages stay for the existing outcomes. |
| Rafael's own documents lost in the schema step | D3 | No uninstall: A065 migrates in place, and the Keystore key stays. *Refused migration* (throws, rolls back, stays at 33): `adb install -r` of the previous build. *Successful migration, defect inside the acceptance window*: restore the D0 `run-as` snapshot and `adb install -r` the old build; work done after the snapshot is lost. *Defect after the window* (database at 34, the old build cannot open it): a fix-forward build on 34; if data is damaged, restore the D0 `.bdbak` into that build, without an uninstall, losing what `.bdbak` does not keep. No 34 → 33 downgrade migration. The in-place path and the snapshot rollback must both pass on the emulator with the target builds first; if the rollback proof fails, D3 stays blocked. |
| The snapshot itself leaks sensitive data | D0 | The Room database is not encrypted and holds titles and folder names: the snapshot stays outside the repository, encrypted, and is deleted after the acceptance window; reports carry counts and verdicts only. |
| A runtime safety mechanism removed as "legacy" | D3 | The D1 classification is reviewed before deletion; D2 proves each group's counters are zero; commit groups are revertable one by one; the deletion and backup suites run per group. |
| Moving app workers breaks scheduled work | B4 | Worker classes keep their fully qualified names; only schedulers and use cases move. |
| Compiler upgrade changes Compose stability or performance | T3, T4 | Composition-traced check and the release A/B per Development Rules → UI frame performance; revert the slice. |
| Navigation library changes back behaviour | T5 | Device back-stack smoke; the navigation family is its own commit. |
| targetSdk behaviour changes (notifications, permissions, edge-to-edge) | T6 | QA rows per change; protected-scope approval. |
| Repository role split hides a behaviour change | B1 | One implementation class, binding only; the kotlin gate. |
| ViewModel split breaks list motion or state restore | F2 (struck) | F1 characterization tests plus device QA; revert the slice. |
| The cancellation fix changes failure UI | C1 | Only the cancellation path changes; tests prove that ordinary failures still show their error. |

## 10. Verification Per Slice

- Every slice: `git diff --check`; `codex_check.ps1 -Mode kotlin` before
  calling it done.
- Data safety (C0.1-C0.9): plus the slice's adopted review probe as a JVM
  regression test, which must fail without the fix, and a real-Room
  interleaving test in `:data:documents:connectedDebugAndroidTest` where the
  finding is a race. C0.5 also needs `:data:backup:testDebugUnitTest` and
  `:feature:settings:testDebugUnitTest`.
- Data and deletion (C2, D2-D4): plus `:data:documents:testDebugUnitTest`,
  `:data:backup:testDebugUnitTest`, and `:data:documents:connectedDebugAndroidTest`
  on a phone.
- Privacy surface (D3, D4, B4): plus `-Mode privacy`.
- Toolchain (T1-T6): plus `-Mode release` (R8, resource shrinker, billing
  boundary).
- UI-affecting (F2, F3, S1, Q4, T3): plus `-Mode ui` and device QA in PL/DE at
  150%/200%.

## 11. Status

| Slice | State | Measured |
|---|---|---|
| C0.1a | merged #240 (`c05f64ec`) 2026-10-26; device QA ok, tag `device-ok/2026-10-26-c0-1a` | rename keeps the ref for registry-owned documents |
| C0.1 | merged #241 (`9fbe82b3`) 2026-10-27; device QA ok, tag `device-ok/2026-10-26-c0-1` | full-row read-modify-writes 5 → 0 (plan counted 4; revision publication also converted), `@Update` of `DocumentEntity` removed and gated by `DocumentRowWriteSiteTest`; 7 defect tests red → green |
| C0.2 | PR #242 merged 2026-10-26 (`f74af9f7`; slice `822ae039` + review fixes `32b55148`: DISCARDED terminal, files deleted before refs are retired); C0.2c merged as PR #243 (`3eaea7a9`): JVM tests red → green, A065 UI test 2/2 | A065 before: 0 sessions, 0 staged files, all 15 `spdf` refs DELETED (no live orphan); proof by 16 cleanup JVM tests + 1 PostScan VM test and 5 device tests on real Room, resolver and files (15 mutations killed in total); final A065 run on `32b55148` 11/11 |
| C0.3 | merged #244 (`4a242e09`) 2026-10-27 (slice `17934d0f`, WorkManager device test `3fc58081`, review round `f89afc9e`); gate green, A065 smoke ok | expired-draft deletions outside the deletion owner 1 → 0; probe red before fix on real Room; 8 mutations killed; A065 Room 14/14, WorkManager 2/2 |
| C0.4 | merged #245 (`4efb46aa`) 2026-10-27 (slice `2ade553e`); approved with four review conditions (inner-join REGISTERED count, owner check before `ALREADY_RETIRED` on every path, stage-failure tests, Artifact Deletion Boundary) and the `retireUndecodable` exception; gate green, A065 smoke ok | file deletions without a won claim 3 callers → 0; review probe red before fix (JVM); A065 Room 38/38 incl. 4 forced-order race tests; 7 mutations killed (4 JVM, 3 A065) |
| C0.5 | merged #246 (`f1b33974`) 2026-10-27 (slice `28e68f24`, review round `5c5a0592`: unambiguous "or" wording in 8 locales, diagnostics logged on cancellation); approved with six review corrections (independent folder/OCR handling, per-document `followUpFailed`, unresolvable named folder is a failure, non-throwing cleanup, sheet warning for mixed results, coordinator `finally`) and new key `restore_auto_follow_up_issues` (8 locales); gate green | committed entries lost from the count on a follow-up failure → 0; probes red before fix (2 use case, 1 coordinator); 12 JVM mutations killed; A065 sheet 16/16 at font scale 2.0 in 8 languages |
| C0.6 | merged #247 (`23d07034`) 2026-10-28 (slice `f10c655f`, docs `be07549a`, review round `3ddce2df` + `19c2fcec` + `9983f9b8`); approved with variant A (a failed legacy intent fails the revision save) and five review corrections; the review round fixed a device-test race and a production gap it exposed: `NonCancellable` alone still handed a cancelled caller `JobCancellationException` after commit (Room's transaction is a child coroutine), so the outcome is captured inside the block; gate green on the Performance plan | legacy files orphaned by a cancelled or intent-less deletion → 0; 10 JVM probes red before fix; A065 Room red 2/2 before fix, 20/20 runs green after; 13 JVM mutations killed |
| C0.7 | merged #248 (`926a03cd`) 2026-10-28 (fix `02fce580`, docs + device test `b0b6b1ca`); the committer captures the written row inside the `NonCancellable` block and decides from it, not from the exception; a written row deletes its plaintext sources before the cancellation reaches the caller; gate green on the Performance plan | committed rows offered for take-back after cancellation → 0, plaintext sources left behind → 0; probe red before fix (2 claims, expected 0) once the fake models Room's child coroutine; A065 Room red 1/240 before fix, 201/201 runs green after; 4 JVM mutations killed, 1 equivalent kept |
| C0.8 | merged #249 (`2ab512a5`) 2026-10-29 (fix + tests + device probe `1fc0adcc`, unreachable rollback guard removed `49f51253`, docs `a1d27af4`); one `settle` from the re-read row decides resume and a failed write, each moved artifact checked on its own; a cancelled write keeps both sides and the journal; gate green on the Slient plan | migration deletions of a file the row still names 3 paths → 0; 7 JVM probes red before fix; A065 Room mechanism (cancellation after the committed storage `UPDATE`) 50/50 via repository and 50/50 via DAO, deterministic; 22/22 JVM green after; 12 JVM mutations killed |
| C1.0 | merged #250 (`5053e820`) 2026-10-29 (head `9e5fa7d3`, base `2ab512a5`); helpers `suspendRunCatching` + `runCatchingNonSuspending` in `:core:common`, PSI gate `SuspendCatchAllCancellationTest` with an exact-match list, policy in Development Rules; no site fixed; gate green on the Slient plan | sites swallowing cancellation: 84 in 48 files pinned (heuristic said 76: +10 missed, −2 false); helpers 8/8, gate 7/7; 16 mutations killed (s4 after a test-snippet fix) |
| C0.9 | merged #251 (`9a9f323b`) 2026-10-29 (fix + tests + baseline `b1cfab7b`, test pins + Project Memory `f3e1b8ad`); the `@Transaction` write runs under `NonCancellable` and records its commit, one `settleFiles()` decides from that flag alone: committed deletes the earlier files (earlier cache files only when the result carries a new cache), otherwise the new files; cancellation and failures rethrown after settling; gate green on the Performance plan | cancellation baseline 84 → 83; JVM probes 3 red / 3 green before fix, 7/7 after; `:data:documents` 381/381; A065 Room mechanism (cancellation at `END TRANSACTION` after the OCR artifact `INSERT`) 50/50 red → 50/50 green; 9 JVM mutations killed |
| C1a | merged #252 (`fbc6484c`) 2026-10-29 (head `5a720529`, base `9a9f323b`; A+B `2fe83e7f`, D `7d9a8c2c` + `b54ee20e`, C `5851fc2e`, E `5a720529`); 42 sites in `core/storage`, `data/*`, `domain/folders`, `domain/documents`: non-suspend blocks to `runCatchingNonSuspending`, suspend blocks to `suspendRunCatching`, `catch (Exception)` kept and started with `ensureActive()` where widening to `Throwable` would change behaviour; `:core:common` declared in `data/backup`, `data/ocr`, `data/signatures`; gate green on the Slient plan | cancellation baseline 83 → 41, 0 left in C1a modules; mutations D 10/10, C 4/4 + A065 device probe (`resolveFolderIds` red before, 6/6 green after), E 4/6 (e5 text sweep and e6 encrypted restore survive by design: guards behind `withContext`); `renderPage` has no JVM test (SystemClock + PdfRenderer) |
| C1b | merged #253 (`b9f90d3d`) 2026-10-29 (head `fe6acb66`, base `fbc6484c`; G1/G4/G5 `0d517b71`, G2/G3 `290c6d23`, G6 `25457959`, review round `fe6acb66`); 35 sites in `feature/document`, `feature/settings`, `feature/postscan`, `ui/document-contract`: screen actions keep `catch (Exception)` + `ensureActive()`, best-effort steps to `suspendRunCatching`, never-suspending calls classified (`runCatchingNonSuspending`, plain functions); the backup password has one owner per step (coordinator owns only the typed characters, repository until the worker request is registered, use cases close it outside `withContext`), contract in the `BackupRepository` KDoc and the security architecture doc; progress flags reset once in a `finally` around the operation, reporting after it (review round, incl. the C0.5 auto-restore sibling); gate green on the Performance plan | cancellation baseline 41 → 6 (only `:app`, C1c); red before fix: 14 + 14 + 7 + 4 interleavings; 43/43 mutations as expected (G4 `discard` survives by design: `ensureActive()` is a no-op under `NonCancellable`); kept limits: a reminder write cancelled after its commit has no alarm until the next reschedule, a request WorkManager drops before it runs stays in the process-local registry |
| C1c | merged #254 (`7d64647e`) 2026-10-29 (head `7581d816`, base `b9f90d3d`; sites + empty list `9c5fe8dc`, zero gate `7581d816`); the last 6 sites in `:app`: thumbnail repair worker and correction-memory boost to `suspendRunCatching`, `getState` (`Future.get`) classified with `runCatchingNonSuspending`, viewer share/open/print catch in non-suspend functions; `SuspendCatchAllCancellationBaseline.kt` deleted, `SuspendCatchAllCancellationTest` is a zero gate (zero detected sites, scanner limits stated); Development Rules -> Cancellation takes the testing advice, the cancellation lesson left `AI_LESSONS.md`; scope review accepted (empty list in commit 1, tests observe the call's own exit, analyzer foreign-cancellation guard, share/open/print smoke); gate green on Slient | cancellation baseline 6 → 0; red before fix: worker + analyzer cancelled-caller tests; 7/7 mutations; `ShareManagerTest` 28/28; A065 smoke share/open/print ok; kept limits: `getState` still blocks in `Future.get` and still reads a failed read as `Missing` |
| C3 | merged #255 (`a0ff2b73`) 2026-10-29 (head `9658c664` = `main` with C1c merged in, base `b9f90d3d`; use case + callers `da312f27`, gate + App Flow `d776d091`, review round `ce3ad4d7`); six enqueue sites found, not three: `EnqueueDocumentOcrUseCase` (`:domain:documents`) with three named modes - `withoutStatus` (finalize, .bdbak restore, auto-restore; no status write, callers keep their own catch), `withStatus` (A4 copy; report before `FAILED`), `afterPostScanReview` (`PostScanOcrEnqueuePolicy`); `DeleteDocumentUseCase` repair stays a direct enqueue on purpose; `OcrEnqueueSiteTest` pins who may import `OcrScheduler` and call `enqueue` (by name); two scope reviews accepted (exception shapes per caller, report order, status write clears text and analysis, named modes, real use case in caller tests; gate receiver-agnostic, unused Discard import removed, App Flow wording); CI green on the combined C1c + C3 state; gate green on the Performance plan | 1 implementation site for OCR after a document write (+ the deletion repair); 14 policy-table tests; 12/12 mutations; no device test (adapter, WorkManager parameters and deletion boundary unchanged); found, not fixed: `REPLACE` restarts running OCR, `PENDING` written before `enqueue`, docs conflict on OCR at finalize (Development Rules + App Flow first-review paragraph vs. code) |
| Phase D | rewritten 2026-10-25: in-place squash to v34, `MIGRATION_33_34` kept, drain proof before removal, no uninstall; rollback split into refused vs. successful migration after the third review round. DQ1 approved 2026-10-30 after three more review rounds: `run-as` snapshot of the same install as the A065 rollback, proven on the emulator first (compare with the app stopped, then behaviour incl. a delivered reminder), `.bdbak` second fallback, no "accept the loss" precondition. D0 procedure and emulator proof done 2026-10-30 (probe build, all three paths passed, `scripts/app_data_snapshot.sh`, #256 merged as 67ca4112); step 1 confirmed, first `.bdbak` of step 3 exported; D0 closed except for the second export and steps 6-7, which run at the end of D3. D1 inventory recorded 2026-10-30 against `67ca4112`: seven findings, 10 of 14 tables stay; D1a, D1b and the OCR exception approved 2026-10-30. D1a built on `codex/d1a-thumbnail-refs` (`ad5af562`, `f0f584f7`, base `67ca4112`), merged 2026-11-04 as #257 (`389a875c`): kotlin and ui gates green, CI green, 21/21 mutations, `:data:documents` device suite 118/118 on `BeamDocs_D0`, nothing on A065; `DocumentThumbnailRepairWorker` not run on a device. D1b built on `codex/d1b-derived-cache` (`4a0c2452`, base `389a875c`), merged 2026-11-04 as #258 (`41449bef`), CI green: kotlin and ui gates green (first kotlin run red only on the Smart corpus p95 under the "Slient" power plan with an emulator running), 17/17 mutations plus one surviving guard, `:data:documents` device suite 122/122 on `BeamDocs_D0`, nothing on A065. D2 scope approved 2026-11-04 (DB census in `:data:documents` shared with D3, debug-only `DUMP`-guarded receiver, file counts through `run-as`); merged 2026-11-04 as #259 (`e8ab83de`, head `e0137875`), CI green: kotlin and ui gates green, `:data:documents` device suite 136/136 on `BeamDocs_D0`, 13/13 Kotlin mutations, script tests 14/14 after the fail-closed review fix; D2 closed 2026-11-04: drain report on the merged build `drained` (exit 0, all 25 counters 0) on A065 and on `BeamDocs_D0`, no `.bdbak` export needed; D3 delivered one PR per group: group 1 (escrow and locator) merged 2026-11-04 as #260 (`0e6b4d77`), CI and gates green, 132/132 device suite on `BeamDocs_D0`, 14/14 mutations, nothing on A065; group 2 (legacy deletion) scope approved 2026-11-05 after an external review (variant A: a path names nothing on deletion either); merged 2026-11-05 as #261 (`a12b6a04`), CI green, 130/130 device suite on `BeamDocs_D0`, 10/10 mutations, nothing on A065; group 3 (storage migration) scope approved 2026-11-05 after an external review (four corrections: the guarantee limited to the installs D2 measured, a WorkManager proof by work ID, v1 coverage moved to `copyArtifactToStorageKey`, mutations matched to the gates); merged 2026-11-05 as #262 (`765574ad`), CI green, 124/124 device suite on `BeamDocs_D0`, 4/4 mutations, WorkManager proof by work ID passed, nothing on A065; group 4 (smart-summary cleanup) scope approved 2026-11-05 after an external review (three clarifications: the D2 proof bounded to A065 and `BeamDocs_D0`, the worker test asserts the retired keys are gone, no WorkManager proof because the class and request stay); merged 2026-11-05 as #264 (`c3627552`), CI green, 124/124 device suite on `BeamDocs_D0`, mutation killed, nothing on A065; the four group 3 follow-ups fixed in #263 (`0a27d11f`); group 5 (schema 34) scope approved 2026-11-05 after an external review (own refusal rule without `commit_journal.overdue`, the drain report's key set checked per schema version, the DROP-first mutation asserts the refusal code); merged 2026-11-05 as #265 (`9deab04d`), CI green, 115/115 device suite on `BeamDocs_D0`, 5/5 mutations, nothing on A065; D0 paths with the final build passed on `BeamDocs_D0` 2026-11-05 (in place, rollback with a delivered reminder, fallback; legacy roots 0/0); A065 migrated in place to 34 on 2026-11-05 (legacy roots 0/0, second `.bdbak`, snapshot 71 files, drain report `schema=34` drained, "odbiór ok"); D3 complete, D4 and D5 next; follow-up: snapshot script path normalization (fixed in #266, `bab47e8a`); DQ2 approved and D4 scope approved 2026-11-07 after an external review (four preserved archives: v1 from `ea70f2df`, early v2 from `3f0a2f85`, late v2 from `5254bac8`, v3 from `bab47e8a`; JVM and `BeamDocs_D0` tests read the same bytes); D4 merged 2026-11-07 as #267 (`2b24a55c`, head `5d3e94ea`), CI green: JVM test 5/5, device test 4/4 on `BeamDocs_D0`, `:data:backup` 152/152, kotlin and privacy gates green, 4/4 mutations caught (JVM only), no production code; the old `EncryptedBackupRestoreDeviceE2eTest` fails on `main` since D3 group 1 (#260: it seeds `fileUri` with a path), test-only fix merged 2026-11-07 as #268 (`3999dcee`, head `b0829df3`, CI green: the source PDF is seeded through the production committer under a ref; 5/5 with the D4 tests on `BeamDocs_D0`); D5 merged 2026-11-07 as #269 (`2281a2a9`, head `bb73fc0c`, CI green: drain report removed, census cut to schema 33, owner docs promoted, `:data:documents` device 113/113, mutation caught); **phase D complete** | — |
| Phase BK | planned 2026-10-30 as a release condition (complete `.bdbak` restore after uninstall and on another device, preserved-archive compatibility suite); DQ10 approved 2026-11-07 (A-F, format v4, type provenance needs schema 35 in BK0a); unknown provenance = `AUTO`; BK0 docs and BK0a (schema 35, `typeSource`) merged 2026-11-07 as #270 (`6f7bd934`, CI green, device 122/122, 4/4 mutations); BK1 merged 2026-11-07 as #271 (`60f859a3`: v3-full archive, Room-level defaults on device, directory guard, release-gate step; device 7/7, 6/6 mutations); BK2 split into BK2a/b/c 2026-11-07, v4 ships after BK2c; BK2a merged 2026-11-12 as #272 (`5bc5e9ba`, device 8/8 + 122/122, 9/9 mutations); BK2b merged 2026-11-12 as #273 (`d2a1f5e7`: learning data, archived dates kept, max merge; m1-m6 caught); BK2c scope approved 2026-11-12 (signature in the workspace entry, validated before the commit, workspace entry in memory, legacy `.png` counts as local); BK2c merged 2026-11-12 as #274 (`272fa353`: saved-signature opt-in, 11/12 mutations, m1 and Compose dialog tests wait for T5); BK3 scope approved 2026-11-12 (`sourceType` set with an export substitute, skip count through the `Data` read, populated-library failure tests incl. cancellation after reservation); BK3 merged 2026-11-12 as #275 (`96002df7`: 4/4 mutations, device 19/19); BK4 scope approved 2026-11-13 (two-phase uninstall proof on `BeamDocs_D0` with an on-disk database and alias checks, the same archive on a second AVD `BeamDocs_D1`, one fingerprint from before the export); BK4 merged 2026-11-13 as #277 (`6bd48c64`: D0 after uninstall and D1 equal to one fingerprint, 5/5 mutations); BK4b scope approved 2026-11-13 (variant B: `DAMAGED` only on `AEADBadTagException` after an authenticated entry incl. the workspace, new `DAMAGED_ARCHIVE` message, reworded wrong-password message); BK4b merged 2026-11-13 as #278 (`c9c867d0`: 5/5 mutations, device 21 passed); **phase BK complete** | — |
| T0 | done 2026-11-07 (read-only worker): matrix in Phase T; order changed to T4 (AGP 9.3.x, Gradle 9.6-9.7) → T6a (compileSdk 37) → T5 → T5c (Coil 3) → T6 (targetSdk) | — |
| T1 Room 2.8.5 | merged 2026-11-14 as #281 (`286df972`, head `a2e57ee0`, base `d4da8022`, CI green): Room 2.8.5 + `ksp.useKSP2=true` + Hilt 2.57.2, config only; kotlin and release gates green; independent QA PASS; regenerated `35.json` shorter but semantically equal (accepted) | `:data:documents` device 123/123 on `BeamDocs_D0` (cancellation tests unedited, 3 reruns stable); upgrade over a 2.6.1 `scanner_db` clean; no mutations (no logic change); nothing on A065 |
| T2 One JDK | merged 2026-11-14 as #283 (`d4c96b0d`, head `e142478b`, base `2845907a`, CI and manual release-verify green): `jvmToolchain(17)` + daemon JVM criteria 17, bytecode target stays 11 (scope change at approval); kotlin and release gates green, `:benchmark:assemble` green | test executors on JDK 17 proven by an uncached `--info` run, `DateStampFormatTest` 5/5; major version 55; smoke launch on `BeamDocs_D0`; Light tier, no QA agent, no mutations; nothing on A065 |
| T3 Kotlin 2.3.21 | merged 2026-11-15 as #285 (`25c17bf6`, head `b7aa94c2`, base `099a6a96`, CI green): Kotlin 2.3.21 + KSP 2.3.14 + Hilt 2.58 + coroutines 1.11.0 + serialization 1.11.0, `compilerOptions`; scope cut from 2.4 at approval (R8 8.13.19, Hilt metadata); `LaunchDuringComposition` off until T5; kotlin, ui and release gates green | independent QA PASS 10/10 on `BeamDocs_D0`; composition trace base vs head: no increase; PSI gate proven non-vacuous; no mutations (no logic change); nothing on A065 |
| T4 AGP 9.0.1 | merged 2026-11-16 as #287 (`db1f4b54`, head `a9186f83`, base `63f2377f`, CI green): Gradle 9.3.1 + AGP 9.0.1 + Hilt 2.60.1 + Benchmark 1.5.0 + built-in Kotlin, Kotlin stays 2.3.21; re-scoped at approval (AGP 9.3 moved to T4b); R8 strict keep mode opted out after QA FAIL round 1; kotlin and release gates green | QA PASS round 2 on `BeamDocs_D0`: upgrade from `main` keeps data (same database digest), minified `benchmarkRelease` import, OCR, signing, DataStore, German UI, 0 WorkManager errors; unit test counts equal to `main` (app debug 362, release 354); `:data:documents` 123/123; no composition trace (compiler unchanged); nothing on A065 |
| T4b Kotlin 2.4.21 | merged 2026-11-16 as #288 (`90860e6d`, head `5b0b9bd2`, base `db1f4b54`, CI green): Kotlin 2.4.21 + AGP 9.3.3 + Gradle 9.7.1 + serialization 1.13.0; approved test-only PSI opt-ins and empty `ExtensionStorage` (A+), TK1 added; kotlin and release gates green | QA PASS on `BeamDocs_D0` (pending work resumed by work ID, upgrades keep data, minified flows, `.bdbak` from `main`); test IDs 5783 = 5783; trace PASS; `:data:documents` 123/123; baseline profile first attempt; nothing on A065 |
| T6a compileSdk 37 | merged 2026-11-16 as #289 (`1a84b0d9`, head `6d7ca5fa`, base `90860e6d`, CI green): `compileSdk` 35 -> 37 in three places, targets stay 35; Light tier, self-review | four APKs compile 37 / target 35; lint issue-by-issue diff: none added; smoke on `BeamDocs_D0`; nothing on A065 |
| T5-test AndroidX Test + Mockito | merged 2026-11-18 as #291 (`7d31a519`, head `926a85d1`, base `3070e1cb`, CI green): ext.junit 1.3.0, runner 1.7.0, Espresso 3.7.0, UiAutomator 2.4.1, Mockito 5.24.0, mockito-kotlin 6.4.0, plus the approved Espresso line in `:ui:pdf-viewer`; Light tier, self-review | kotlin gate; test IDs 5805 = 5805; Compose instrumented tests run on API 37 again (`BeamDocs_D0`), every red test classified on `BeamDocs_D1` base/head (2 pre-existing, 11 API-37-only, 0 regressions); BK2c m1 red 8/8, green after the revert; nothing on A065 |
| T5a AndroidX runtime | merged 2026-11-18 as #292 (`3870f020`, head `f65216ec`, base `7d31a519`, CI green): lifecycle 2.11.0, activity 1.13.0, core 1.19.1, appcompat 1.8.0, splashscreen 1.2.0, WorkManager 2.12.0 + hilt work 1.4.0, DataStore 1.3.0, ML Kit scanner 16.0.0, R8 strict opt-out removed, lint `LaunchDuringComposition` on; approved fix A (`ShellInertLayer` owns a `NavigationEventDispatcher`, switched off in composition) | QA PASS WITH GAPS (no failures); D1 Back tests incl. a same-frame test red 3/3 before the fix; two WorkManager upgrade runs (debug, minified) keep work IDs, 0 `InputMerger`; App Lock Back on a throwaway AVD; kotlin and release gates; WorkManager DB downgrade impossible (snapshot rollback); D0 now 4 GB; nothing on A065 |
| T5b AndroidX UI | merged 2026-11-18 as #293 (`348a9f34`, head `341d954b`, base `3870f020`, CI green): navigation-compose 2.10.2, `hilt-lifecycle-viewmodel-compose` 1.4.0 (import move in 16 files), Compose BOM 2026.09.00 (M3 1.4.0); approved: settings androidTest navigation dependency, navigationevent 1.1.2, lint suppression on `sharedDocumentsViewModelOrLocal`, C7 deviation | QA PASS 10/10; routes unchanged; compiler counts and PL/DE 200 % renders unchanged; D0 back-stack/state-restore smoke base = head; composition trace FAIL by the strict rule (library structure change, app medians up); frame timing INCONCLUSIVE twice (D0 drift) -> smoothness not verified; kotlin, ui, release gates; nothing on A065 |
| T5c Coil 3 | merged 2026-11-19 as #294 (`2bcc399a`, head `c4e42563`, base `348a9f34`, CI green): Coil 3.6.3 (`io.coil-kt.coil3`, alias kept), imports `coil3.*`, one `beamImageLoaderBuilder` in `:core:ui` with `addLastModifiedToFileCacheKey(true)`, `ScannerApp` as `SingletonImageLoader.Factory`, guard test for the single loader site; Full tier | QA PASS; release graph: no Coil 2, no coil-network/OkHttp; same-path new-mtime test and repair test red without the flag; warm-up memory hit; Fill and Sign refresh on D0; minified `benchmarkRelease` shows thumbnails; viewer and App Lock not evidenced; nothing on A065 |
| T6 targetSdk 36 | merged 2026-11-19 as #295 (`d6e9f78b`, head `2ce98a6c`, base `2bcc399a`, CI green): `targetSdk` 35 -> 36 in three places; `release-qa-matrix.md` gains a 12-row target-36 table (QA corrected the adaptive-layout row: ML Kit's portrait scanner activity); no production code; Full tier | QA PASS on throwaway `BeamDocs_D2` (API 36, gesture nav): real Back cancel / once / dialog-only, App Lock Back stays locked, Recents blank; merged manifest same permissions, no `INTERNET`; lint 35 = 36; D0 minified scan -> save -> open, sw720dp keeps state; reboot reminder: one notification, but not delivered in the background for 40+ min on base and head alike (API 37 emulator, not a T6 regression; follow-up session); nothing on A065 |
| T8 Update cadence | 2026-11-20, PR #296 (docs only): Rafael chose a quarterly dependency day (January, April, July, October) over Dependabot. Rule in Development Rules → Dependency Rules: read-only version check, then one family per slice; Kotlin/KSP/AGP/Gradle together; no update service before release preparation. Next: 2027-01 | docs gate; not checked automatically |
| B1 Document roles | merged 2026-11-20 as #297 (`6945858c`, head `cf2658a0`, base `39b0112c`, CI green): `DocumentsRepository` (33 members) deleted. Five dead members removed. Seven roles (`DocumentQueries`, `DocumentCommands`, `DocumentCreation`, `PendingDocuments`, `DocumentOcrState`, `DocumentDeletion`, `DocumentMaintenance`), `@Singleton` impl, one `@Binds` per role, every consumer on its narrowest role. Criterion 4 changed by Rafael to the JVM `DocumentRoleBindingContractTest` (global Hilt runner dropped). Deletion gate checks call shape in every file; the SAF writers allow only their own receivers. Full tier, 3 workers (handoff at cap) | QA PASS (10 scenarios; S2 failed twice → fixed, re-checked). Stubs 72 → 4 (script in the PR body). Mutations red: deletion gate (7 probes), `@Singleton`, USER rename, both DAO limit checks. D0: scan → viewer → OCR → delete, encrypted backup 6/6, `:data:documents` 37/37, OCR androidTests; Hilt identity on `3de258f2` only. Known gate limits without type resolution: a role parameter named like an SAF receiver, bare calls in `with(…)`. Nothing on A065 |
| B2 Injected dispatchers | merged 2026-11-20 as #298 (`58a2af9f`, head `63af4758`, base `6945858c`, CI green): 37 hard-coded `Dispatchers.IO`/`Default` in 24 files repointed to the injected `CoroutineDispatchers` (signatures 16, backup 10, OCR 3, documents 1, app 3), one module per commit. PostScan use cases dropped `withContext`; the staged-path resolution in `RegistryPendingScanArtifactAccess` ran `mkdirs` and now owns its `io` (integration test with real repositories). `PdfPageRenderer` deleted. Gate `DispatcherOwnershipTest` scans main, release and debug, counts each allowed site (`PlatformModule`, `ScannerApp` `appScope`, `OcrTextViewer`) with a reason, and catches qualified and aliased references, member imports and parameter defaults; it does not resolve a type alias for a dispatcher type. Mutations: worker M1-M9 and QA Q1-Q3 red. D0: `EncryptedBackupRestoreDeviceE2eTest` 6/6, signatures instrumented 37/37, scan → save → OCR, discard, Fill and Sign. QA PASS 10/10. Two workers (first handed off at ~95 turns). Found, not fixed: `SavePdfToDestinationUseCase` + `SafPdfDestinationWriter` have no production caller (B4 should delete, not move, them); after a PostScan discard the pending thumbnail file stays on disk while its registry row is DELETED (pre-existing, unverified, own diagnosis task). Evidence `BeamDocs/tmp/b2-*`. |
| B3a Durations to a monotonic source | merged 2026-11-20 as #299 (`99ece1f6`, head `6f7559fc`, base `58a2af9f`, CI green): every log duration that subtracted two wall-clock reads now uses `TimeSource.Monotonic` marks (27 files, one module per commit); duration-only `() -> Long` seams removed, mixed lambdas keep only wall-clock reads. Detail entry: navigation passes a `TimeMark` that `DocumentWorkspaceTelemetry` measures from (JVM test, exact durations from `TestTimeSource`); the route-contract default is gone. Optimizer budget moved into `ScanPdfOptimizationTimeBudget` with an injected `TimeSource.WithComparableMarks` bound in `PlatformModule` (JVM test 2500 continues / 2501 `TimeBudgetExceeded`; `>`→`>=` mutation red 2/4). Log keys and units unchanged. Full gate 5849/0. `/code-review medium` 10 findings, 1 fixed (KDoc). No device run (not required); the optimizer's use of the budget class has no test. 52 wall-clock `currentTimeMillis` sites remain (inventory in the PR body). For B3b, a pasted review (accepted, verified in code) proposes: thumbnail cleanup throttle monotonic with a nullable first mark (first cleanup after start stays immediate), file age stays on `Clock`; prepared share splits its 60 s in-memory TTL (monotonic, counting sleep) from the absolute `expiresAtMillis` (`Clock`); share-name sweep stays on `Clock` (clock set back sweeps early on purpose); App Lock time base is its own security decision: `BeamSecurityPolicy` computes `now - backgroundedAt >= timeout`, so setting the device clock back skips the unlock today; `elapsedRealtime` closes that but resets on reboot, so acceptance covers background return, sleep, new process and device restart. One Opus worker, 79 tool uses. Evidence `BeamDocs/tmp/b3a-worker`. |
| B3b Wall clock, `Clock` in Hilt, gate | merged 2026-11-21 as #300 (`6bf628de`, head `ffdf93e8`, base `99ece1f6`, CI green) on Rafael's "Scal" after QA PASS 12/12. `Clock` provided once in `PlatformModule` as `SystemDefaultZoneClock`; the second `@Inject` constructors are gone; 51 wall-clock sites in 36 files repointed, plus `Date()`, `LocalDate.now()` (incl. the `today` defaults) and `Clock.systemUTC()`; clock-built defaults in domain interfaces and Room entities removed (schema diff empty). Gate `WallClockOwnershipTest` (PSI, main/release/debug, incl. static imports, method references, `SystemDefaultZoneClock` sites); exceptions by exact site: its own file, `PlatformModule`, `BeamDocsFileProvider`, the `rememberReminderSheetState` default, one call in `Migration33To34`. App Lock variant A: no time in the lock decision (`unlockedInThisProcess`, `backgroundedSinceUnlock`), security doc rewritten. Mid-build: `DocumentDeletion` moved to `@Singleton DocumentDeletionImpl` (repository back to 8 deps; B1 contract names all seven roles); prepared-share TTL on a qualified `@ElapsedRealtime` source (counts deep sleep). Mutations red: gate (8 forms), App Lock foreground return (3/11), share TTL `>`→`>=`, thumbnail throttle. D0: recipient cold start 6/6; zone change GMT → +14 keeps the reminder date (time of day not proven, that reminder had none); App Lock with Rafael entering the PIN: background return LOCKED, clock set back 2 h while backgrounded LOCKED (base returned unlocked), cancelled prompt LOCKED, new process LOCKED; D0 cleaned (no screen lock, App Lock off, auto time). Full gate 5861/0 before the last review fix; CI on the head. `/code-review medium`: session-cleanup time read restored, stale comment; rejected with reason: `Calendar.getInstance()`/`OffsetDateTime.now()`/`LocalTime.now()` not in the gate (none in production, follow-up candidate). Two Opus workers (first handed off at the turn cap) + QA. Pre-existing, noted: `SETTINGS_IA_PLAN.md:230` names the old App Lock fields; the reminder edit sheet starts an overdue date at today. Evidence `BeamDocs/tmp/b3b-worker`, `tmp/b3b-worker2`, `tmp/b3b-qa`. |
| B4 App package hygiene without moving workers | merged 2026-11-21 as #301 (`cd9abcff`, head `63ae4b1a`, base `6bf628de`, CI green) on Rafael's "Scal po zielonym CI". The three schedulers, `FinalizePendingScanSessionUseCase` and their tests moved to `com.rafaelpaula.beamdocs.worker` (package and import lines only); the ArtifactMaterialization pair and its two tests moved into the `worker/` directory, packages unchanged. The three worker classes keep their fully qualified names (`PendingScanSessionFinalizeWorker` gains two imports only). Dead export deleted: `SavePdfToDestinationUseCase` with `PdfDestinationWriter`, `SafPdfDestinationWriter`, the `SecureStorageModule` binding and the test; `DocumentPdfPurpose.EXPORT` kept. `PackageConvention` exceptions 10 → 4, the three worker entries rewritten (reason: WorkManager stores the class name at enqueue; removal only once work stored under the old name is still handled). Gate `WorkerClassNameContractTest`: seven literal FQNs vs PSI-discovered `ListenableWorker` subclasses (main/release/debug, type and import aliases followed, local classes reported); mutations red: package move, extra worker. D0: reminder work `e77ae09c…` enqueued on the `origin/main` build as `documents.data.worker.DocumentReminderWorker`, `adb install -r` of the B4 build (no reboot, time change or re-save), notification at the due minute, same UUID `SUCCEEDED` after one attempt, no new row. Full gate passed; `/code-review medium` once: alias discovery, local-class reporting and a Project Memory rewrap fixed; rejected with reason: the `documents.data.worker` ↔ `worker` package cycle (workers cannot move), export deletion (approved), simple-name false positive (fails closed), corpus re-parse cost (~2.3 s). Noted, not fixed: `DataDocumentsModuleBoundaryTest` does not name the new `worker` prefix (module direction already blocks `:data` → `:app`); historical plan docs name the classes without paths. One Opus worker, 126 tool uses, ~206k tokens, no QA agent. Evidence `BeamDocs/tmp/b4-worker`. |
| B5 Split packages | merged 2026-11-21 as #302 (`f5fca7bc`, head `892b0146`, base `cd9abcff`, CI green) on Rafael's "Scal po zielonym CI". 31 renames (20 production, 11 tests): `:app` billing → `com.rafaelpaula.beamdocs.billing`, `StringResourceProviderImpl`/`SystemTimeChangeSignalsImpl` → `platform`, App Lock and secure window → `applock`; `:domain:folders` → `folders.domain.{classifier,model,repository,usecase}`; `OcrStatus`, `OcrArtifactWrite` → existing `documents.domain.ocr`. Callers change only `package`/`import` lines plus six fully qualified references; old FQNs of 59 declarations (48 production) have 0 hits in 1626 files. Split packages 9 → 2 (`core.preferences` for B6, `documents.domain.intelligence`); the three `AppLockGate` `core-imports-feature-ui` monolith entries resolved (list now empty). `codex_check.ps1` release billing filter → `com.rafaelpaula.beamdocs.billing.*`, that command ran `ReleaseBillingBoundaryTest` (tests=1); correction: the old filter would have failed with "No tests found" in release mode, not passed silently. Kotlin gate green; `/code-review medium` once, three nits rejected with reasons. Noted, not fixed: `SETTINGS_IA_PLAN.md:232` cites the old `AppLockViewModel` path; the new app top-level packages (like `navigation`, `paywall`, `worker`) get no layer in `MonolithPackageBoundaryTest`; `BACKUP_BEAMDOCS_PLAN.md` cites `FolderItem.kt:31` for a constant on line 41 (pre-existing). No device, QA or mutation run (no logic change, no persisted FQN). One Opus worker, 61 tool uses, ~143k tokens. Evidence `BeamDocs/tmp/b5-worker`. |
| B6 core→domain exceptions | merged 2026-11-21 as #303 (`61d65f0b`, head `d8121d9c`, base `f5fca7bc`, CI green) on Rafael's "Scal po zielonym CI". New domain contract `DocumentNamingSettings` (`documents.domain.naming`) takes `documentNamingModeFlow`/`setDocumentNamingMode` out of `SettingsRepository`; `DataStoreSettingsRepository` implements it (diff: imports and interface list only, key/write/default unchanged), `RepositoryModule` binds it; `OcrDocumentAnalysis` and `SettingsRootViewModel` inject it; typed fakes replace the name-based `"getDocumentNamingModeFlow"` proxy case. `:core:settings` drops `api(:domain:documents)`, `:feature:settings` declares it. `SettingsRepository.kt` moved to package `core.settings` (40 importers, 86 occurrences; 0 hits for the four old FQNs); split packages 2 → 1 (`documents.domain.intelligence`). Gate: core→domain exceptions are `source → target` pairs, new `coreToDomainDependencyExceptionsMatchDeclaredDependencies` compares allowed and declared pairs both ways; allowed exactly `:core:platform → :domain:backup` and `→ :domain:signatures` (reason `OperationalUri` from Android `:core:privacy`, JVM domain modules; removal: none planned). Core→domain exceptions 2 sources → 1 source with 2 pinned pairs. Mutations red: removing an allowed pair (platform compile skipped with `-x`), adding a third `:domain:*` pair; architecture tests 26/26 green unmutated. Kotlin gate green on `9a391fb6` (review commit docs only); `/code-review medium` once: 3 doc fixes (incl. pre-existing Project Memory `ThemeMode` in `:core:ui`), 1 rejected ("none planned" is approved wording). No device, QA or mutation of production behaviour (no behaviour change). One Opus worker, 64 tool uses, ~163k tokens. Evidence `BeamDocs/tmp/b6-worker`. |
| F1 Characterization | merged 2026-11-21 as #304 (`559edb9a`, head `5eb221bd`, base `61d65f0b`, CI green) on Rafael's "scal i posprzątaj". Tests only, no `src/main` change. New `DocumentsViewModelTestFixture` (fakes and factory moved from `DocumentsViewModelThumbnailTest`, which keeps 36 = 36 test IDs with unchanged bodies; `recordDeliveredEvents` snapshots selection and filter at emission); `DocumentsViewModelSelectionTest` (11), `DocumentsViewModelEventsTest` (18), `DocumentsViewModelOncePerInstanceTest` (2). Mutations red, then green unmutated: send/clear swap in bulk move (re-run red by the coordinator: 2 of 18), folder-delete announce before filter reset, document-delete announce before selection update, selection read inside `launch`, prewarm guard removed. Kotlin gate green; `/code-review medium` once: shared analytics tracker (exposed `trackBulkMoveCompleted`), prewarm test by child-job set, maintenance test without the copied delay, fixture KDoc fixed; two rejected (moved fakes verbatim, thin wrappers keep test bodies). No device, no QA (no behaviour change). One Opus worker, 98 tool uses, ~220k tokens. | — |
| F3 Delete empty feature modules | merged 2026-11-21 as #305 (`40ca991d`, head `997fb541`, base `559edb9a`, CI green) on Rafael's "zielone scal i posprzątaj". `:feature:home`, `:feature:folders`, `:feature:backup` deleted (DQ6 = no, DQ7 = delete): directories, `settings.gradle.kts`, `app/build.gradle.kts`, `.idea/gradle.xml`; `reservedEmptyModules` empty (gate and rule kept); Development Rules, Project Memory and Roadmap updated. Remaining name hits only in the closed `ARCHITECTURE_CLEANUP_PLAN.md` and `ARCHITECTURE_REVISION_PLAN.md`. Gate proven both ways (stale entry red, undocumented empty module red, unmutated green); kotlin gate green, `:app:assembleDebug` passes. Self-review (Light tier). One Sonnet worker, 37 tool uses, ~82k tokens. | — |
| TK1 Test PSI parser environment | merged 2026-11-22 as #312 (`18b1bfc3`, head `129ee0c3`, base `4ead93e3`, CI green): `KotlinCoreEnvironment` + `ExtensionStorage` replaced by the parser-only `KotlinCoreApplicationEnvironment`/`KotlinCoreProjectEnvironment`, five opt-ins removed, one test file; Light tier, `/code-review medium` | PSI dumps of 1538 files equal (sha256, analyzer excluded); test IDs 6008 = 6008; `WallClockOwnershipTest` seeded red/green; Kotlin 2.5.0-RC not checked; BOM follow-up merged as #313 (`e4ae9d8e`), scanner line numbers as #314 (`197c7425`) |
| Closing docs | merged 2026-11-22 as #320 (`fe6f743d`, head `16fced98`, base `9afff3fa`, CI green) on Rafael's "Scal i posprzątaj"; branch and worktree removed. OCR at finalization: Rafael confirmed the code ("Tak, kod jest prawdą"); Development Rules (OCR And Smart Rules) and App Flow (post-scan contract, review-flow contract) now say finalization enqueues OCR best-effort and Save re-enqueues only when there would be no OCR, as Project Memory already did. K2 four fields added | docs only; SEC2b render-source/`*.tmp` deletion struck (phone 0); Q4-Q6 and T7 stay optional until a reason appears |
| K2a, K2b Contract backfill and enforcement | K2a merged 2026-11-24 as #333 (`8d95d97e`, head `2fdf7ff3`), K2b as #334 (`1db2d542`, head `821d2a62`), both [skip ci] on Rafael's "Scal": seven four-field contracts in Project Memory and the security doc; `codex_check.ps1 -Mode pr` requires `## Contract and impact` when `src/main/` changes, brief field 8 "Contract" | cited test names matched to `@Test` functions (existence only); `-Mode pr` exit 1 on #329/#330, 0 on #331/#332/#333; no Kotlin gate (no app code) |
| Phases K, SEC | planned 2026-10-26; grown with the C0 slices, not a precondition for them; process rule on `codex/change-impact-rules` | — |
| all others | waiting for Rafael | — |
