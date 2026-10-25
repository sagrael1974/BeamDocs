# Maintainability Plan

**Status:** draft 2026-10-24, updated 2026-10-25 with phase C0 from the
data-safety review. Nothing is implemented. T1 (Room 2.8.5) is paused,
uncommitted, in its own worktree. Every slice waits for Rafael.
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
first install a schema reset costs at least two release cycles, and so does any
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
3. The schema starts the first release at version 1, without upgrade-only code.
   Every later change gets a migration, an exported schema and a test, as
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
  decision D6.
- `AGENTS.md`: no new gate baseline without Rafael's approval. Every ratchet
  proposed below is listed as a decision.
- Rafael prefers simplicity over reach. Where a choice is between keeping a
  compatibility layer and dropping an edge case, this plan drops the edge case
  and states the cost.
- Closed plans stay in `docs/codex/` because code and owner documents link to
  them (`docs/README.md`). Phase H does not move them.
- One concern per slice. No slice mixes a library upgrade, a behaviour change
  and a refactor.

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
  against `SupportSQLiteDatabase`. After the D phase there are no migrations
  left to port, so it becomes cheap then (slice T7).
- **Adding detekt or ktlint as the first step.** The project's own PSI gates
  already cover the structural rules that matter. A generic linter with a big
  baseline adds noise before it adds value. It is an optional slice (Q6).
- **Archiving closed plans into another folder.** This would break links from
  code and owner documents. Phase H keeps them out of the read path instead.

## 5. Decisions Needed From Rafael

| # | Question | Recommendation | Why the alternative is worse |
|---|---|---|---|
| D1 | Reset the Room schema to version 1 before the first release, and delete the upgrade-only bridges (phase D)? | Yes, before any other data-model work. This also decides review findings 4 and 5: with yes, D3 deletes the code they live in; with no, slice C0.6 fixes them. | Keeping them means paying for legacy and registry and escrow in every data slice. After release, removing them costs two release cycles. |
| D2 | Keep restore support for `.bdbak` archives written before the reset? | No. Re-export your own backup after the reset, then raise `BDBAK_MIN_SUPPORTED_FORMAT_VERSION`. | Only your own archives exist, and keeping old-format support keeps the legacy-locator restore path alive. |
| D3 | Approve the cancellation ratchet as a counted baseline (48 → 0), so slices C1a-C1c can land one module family at a time? | Yes, as a number like `RawDimensionRatchetTest`, not a file list. | A zero gate would force all 28 files into one large slice. |
| D4 | Expired pending drafts: delete them through `DeleteDocumentUseCase` as one batch transaction (all-or-nothing), or one draft per call? | One per call: the same order rule, and a failure leaves only that draft. | A batch rolls back every draft when one fails, so stale drafts stay longer. |
| D5 | Toolchain target: AGP 9.x and Kotlin 2.4.x now (phase T), or only what libraries force? | Full current stable before release. | Hilt 2.59+ already needs AGP 9, and every month on 8.x widens the jump. |
| D6 | Supersede the "split only at the ninth dependency" rule for `DocumentsViewModel`, so Home and Folders can move into their reserved modules (phase F)? | Yes, for this one class, with the reason recorded. | Otherwise `:feature:home` and `:feature:folders` stay empty indefinitely. In that case F3 should delete them instead. |
| D7 | `:feature:backup`: activate it, or delete the reservation? | Delete it. Backup UI lives in Settings, and no split is planned. | An empty module costs a gate entry and confuses the module map. |
| D8 | New tooling: lint for every module with a baseline (Q1), Dependabot (T8), a screenshot-test plugin (Q4), coverage (Q5)? | Q1 and T8 yes. Q4 and Q5 as separate, later decisions. | Each adds a dependency or an external service, so each needs its own yes. |

## 6. Measured Baseline (2026-10-24, `origin/main` 3887d89e)

| Metric | Value | Target | Phase |
|---|---|---|---|
| Full-row read-modify-write of a document outside a transaction (`dao.getById` → `dao.update(entity.copy(...))`) | 4 in `DocumentsRepositoryImpl`: `updateOcrStatus`, `renameDocumentWithNameSource`, `repairMissingThumbnail`, `repairDuplicateThumbnails` | 0, gated | C0 |
| FINALIZED pending sessions whose document is gone, kept forever with their staged PDF | every abandoned scan older than 24 h (deterministic) | 0 | C0 |
| Cleanups whose eligibility check is separate from their deletion | 2: stale drafts (`cleanupPendingDocumentsOlderThan`), commit-journal recovery (`ArtifactCommitJournalRecovery.sweep`) | 0 | C0 |
| Committed restore entries that a follow-up failure turns into "0 restored" | `RunAutoRestoreUseCase` (folder move, OCR enqueue after commit) | 0 | C0 |
| Suspend functions with a catch-all and no `CancellationException` handling (heuristic, upper bound) | 48 in 28 files: `feature/document` 18, `data/documents` 7, `app` 6, `core/storage` 5, `data/backup` 4, `domain/folders` 3, `ui/document-contract` 3, `feature/settings` 2 | 0, gated | C |
| Deletion paths that bypass `DeleteDocumentUseCase` | 1: expired pending drafts, `DocumentsRepositoryImpl.cleanupPendingDocumentsOlderThan`, with OCR cancelled after deletion in `DocumentsStartupMaintenance` | 0 | C |
| Private copies of "enqueue OCR best effort" | 3 (`FinalizePendingScanSessionUseCase`, `CreateA4CopyUseCase`, `DocumentPostScanReviewCommands`). Two different policies: status write versus enqueue only. | 1 | C |
| Room version / migrations / exported schemas | v33 / 32 / 17 (17-33) | v1 / 0 / 1 | D |
| "legacy" occurrences in production Kotlin | ~386 | ~0 | D |
| Migration and bridge code including tests | ~6.8k lines | removed | D |
| Toolchain | AGP 8.13.2, Gradle 8.13, Kotlin 2.0.21, KSP 2.0.21-1.0.28 (KSP1), Hilt 2.52, Room 2.6.1, JVM target 11, compile/target SDK 35 | see T | T |
| `DocumentsRepository` methods / test fakes / `unsupported()` stubs | 34 / 23 / 113 | role contracts, < 20 stubs | B |
| Files with hard-coded `Dispatchers.IO` | 24 | composition root only | B |
| Files reading the wall clock directly | 37 (versus 33 using an injected `() -> Long` or `Clock`) | clock implementation only | B |
| `PackageConvention` exceptions / split packages / core→domain exceptions | 13 / 10 / 2 | 0 / ≤ 4 / 0 | B |
| `:feature:document` size | 23.3k lines; `list/` 13.9k in 113 files | Home and Folders in their own modules | F |
| Reserved empty modules | 3 | 0 | F |
| Production non-UI files over 500 lines (no gate today) | 7 (`BeamUi` 899, `AppDatabase` 703, `PdfPageRepository` 685, `DocumentsRepositoryImpl` 674, `BdbakFormat` 652, `ShareManager` 571, `PdfFirstPagePreviewCache` 543) | gated | S |
| Composable files escaping the screen-file gate by name (`isComposeScreenFile` matches only `*Screen.kt` and `*Route.kt`) | e.g. `OcrTextViewer.kt` 532 | covered | S |
| Gated files at 360-400 of 400 lines | 16 | warned | S |
| CI coverage | unit tests and `:app` lint only; 113 androidTest files run by hand; JDK 17 in CI, 21 locally | all-module lint, emulator smoke, one JDK | Q |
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

### Phase C0: Data-safety fixes (from the 2026-10-25 review)

Source: an external data-safety review of 3887d89e (2026-10-25, report and
probe tests kept outside the repository). Each finding below was checked
against the code on 2026-10-25. All seven were confirmed. Priorities are
re-rated here by consequence and by how likely the interleaving is on a real
device, and the review's finding numbers are kept in brackets. Phase C0 runs
before C1, D, T, B and F. Every slice is protected and needs Rafael's scope
approval first.

| Slice | Finding | Priority | Why this priority |
|---|---|---|---|
| C0.1 | [1] OCR status write can undo a Save | P1 | The most likely of all: OCR is started on purpose while the document is still a PostScan draft. 3 more sites share the pattern. |
| C0.2 | [6] Abandoned FINALIZED sessions keep their staged PDF | P1 | Deterministic, not a race. An encrypted copy of a scan the user never saved stays on disk forever. Privacy is priority 1. The review rated it P2. |
| C0.3 (= C2) | [2] Stale-draft cleanup can delete a document saved meanwhile | P1 by consequence | Very rare (draft older than 24 h, Save in a millisecond window during startup maintenance), but the loss is a saved document. |
| C0.4 | [3] Recovery can delete a file whose commit just landed | P2 high | Real check-then-delete race. It needs a commit longer than 5 minutes or a wall-clock jump, plus a concurrent materialization pass. This code is not legacy, so it survives phase D. The review rated it P1. |
| C0.5 | [7] Auto-restore reports "0 restored" after a follow-up failure | P2 | Committed documents stay. A retry duplicates them, because auto-restore has no dedupe. |
| C0.6 | [4] Cancellation after a committed deletion discards legacy recovery data; [5] a failed legacy-intent prepare does not stop the deletion | P2 | Both damage only legacy (pre-registry) artifacts: `discard` touches only legacy intents, and typed artifacts are swept later by journal recovery. **Bound to D1:** with D1 = yes, D3 deletes this code and C0.6 is dropped. With D1 = no, C0.6 is done. |

**C0.1. Targeted document writes (protected: scan/save semantics, OCR
status).** Replace the 4 full-row read-modify-write sites in
`DocumentsRepositoryImpl` with `@Query UPDATE` statements that set only the
columns the operation owns:
- `updateOcrStatus` (:327): sets `extractedText`, `ocrStatus` and the analysis
  columns, using `CASE` on the status for the "clear analysis unless DONE"
  rule, `WHERE id = :id`. It never writes `isPending`, `fileName`, `folderId`
  or `fileUri`.
- `renameDocumentWithNameSource` (:269): sets `fileName`, `nameSource` and the
  renamed `fileUri`.
- `repairMissingThumbnail` (:560) and `repairDuplicateThumbnails` (:578): set
  `thumbnailUri` as a compare-and-set
  (`WHERE id = :id AND thumbnailUri IS :old`), so a repair never overwrites a
  thumbnail that changed while it rendered.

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

**C0.3 = C2** (finding [2]). C2 moves ahead of C1, and its slice text
(phase C) gains the atomic precondition.

**C0.4. Atomic recovery claim (protected: artifact lifecycle).**
`ArtifactCommitJournalRecovery.sweep` checks `isReferencedByOwner`, and
`retireReserved` then deletes the file, with no synchronisation against
`commitRow`. The 5-minute grace window and `ArtifactReaderGate` only narrow
the window. The encrypted restore path does not pass the reader gate, and the
worker's `WRITE_TAG` check covers backup jobs only. The fix makes the decision
and the deletion exclusive: recovery claims the intent atomically ("no owner
references the ref, and nobody else holds the claim") before it touches the
file. `commitRow` refuses an intent that has been claimed, so a commit that
loses the claim rolls back instead of publishing a row whose file is about to
go. Prefer a registry state transition if the existing states can express the
claim. If the claim needs a new column, it is a schema change: approve it
together with D1/D2, so that it lands in the version-1 schema rather than as a
migration D2 deletes. Raising the timeout is not a fix.
*Verify:* the review's probe
(`recoveryMustNotDeleteAnArtifactCommittedAfterTheOwnerCheck`) as a JVM
regression test, both orders (commit first, claim first), a real-Room
interleaving test, and the existing journal-recovery suite.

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

**C0.6. Legacy deletion safety (only if D1 = no).**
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

With D1 = yes, these lines are deleted in D3 instead. Until D3 lands, the
exposure is limited to legacy artifacts on Rafael's own device.

### Phase C: Correctness

**C1. Cancellation-safe catching.** Add
`suspendRunCatching`/`catchNonCancellation` to `:core:common`. It rethrows
`CancellationException` and keeps the `Result` shape that existing call sites
use. Add the PSI gate `SuspendCatchAllCancellationTest`: a catch of
`Exception`/`Throwable`, or a `runCatching`, inside a suspend function or a
suspend lambda must rethrow cancellation or use the helper. The ratchet starts
at the C1 count (D3) and fails in both directions.
- C1a `core/storage`, `data/*`, `domain/folders` (16 sites).
- C1b `feature/*`, `ui/document-contract` (23 sites).
- C1c `:app` (6 sites); ratchet reaches 0, the counter becomes a zero gate, and
  the cancellation lesson leaves `AI_LESSONS.md` because the gate now owns it.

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
through `DeleteDocumentUseCase` (per D4), and the repository method that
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
*Verify:* the review's probe (`staleDraftSelectionMustNotDeleteAConcurrentSave`)
as a regression test, plus a real-Room test where the Save commits between
selection and transaction; an order test (OCR cancel before delete on the
expired path); a test that a saved document is never touched; the gate; device
QA that a stale draft
disappears after the startup delay.
*Done:* 0 bypasses.

**C3. One OCR enqueue policy (protected: OCR background behaviour).** First
diff the three copies and write down which behaviour is intended for each
caller:
- the status write `PENDING` then `FAILED` on failure, used by A4 copy and
  PostScan;
- enqueue only, used by finalize;
- the snapshot check, used by PostScan only.

Then add one use case in `:domain:ocr` with explicit parameters for the real
differences, and repoint all three callers. If a difference turns out to be
accidental, report it to Rafael. Do not unify it silently.
*Verify:* each caller's existing tests, plus a policy table test.
*Done:* 1 implementation site.

### Phase D: Data transition (protected; D1 and D2)

**D0. Preconditions.** Rafael confirms again that no build has reached another
device. Then take a `.bdbak` of Rafael's own A065 data with the current build,
and do a test restore of that archive into a clean install, to prove the
round trip before anything is deleted.

**D1. Inventory.** Classify every bridge class, table, column, worker and test
as one of:
- (a) upgrade-only, removed by the reset: escrow and `pending_artifact_locators`,
  `LegacyArtifactDeletionRecovery`, `LegacyDeletionIntentStore`,
  `LegacyDeletionTargetPolicy`, `LegacyArtifactLocatorResolver`,
  `legacy_artifact_delete_intents`, `LegacySecureDocumentStore`,
  `MigrateExistingDocumentStorageUseCase` with its worker and scheduler,
  `ArtifactRegistryMigration`, `pending_smart_summary_cleanup`;
- (b) runtime crash safety, kept: `ArtifactCommitJournalRecovery`, the deletion
  journal, `ArtifactMaterializer`'s staging drain. Verify each "kept" verdict
  in the code; `ArtifactMaterializer` also drains `PENDING_SCAN_*` staging.

Record the table in this plan before D2. Include
`document_ocr_derived_caches` (follow-up item 1), which the reset can settle.

**D2. Schema reset.** Set `AppDatabase` to `version = 1` with the current v33
entities. Delete all `MIGRATION_*` objects and their registration in
`AppModule`. Replace the exported schemas with `1.json`. Rewrite
`AppDatabaseMigrationTest` into a "schema 1 opens and matches the export" test
plus a template for the first real migration. Update
`DatabaseMigrationCoverageTest` to start at 1.
*Never* add `fallbackToDestructiveMigration` to production. The A065 build
needs an uninstall, then the D0 restore.
*Verify:* `:data:documents` unit tests and connected tests on a phone, the
kotlin gate, a fresh install, the D0 restore, and scan → save → reopen.

**D3. Remove the upgrade-only bridges** (the D1 class (a) list), one cohesive
group per commit:
1. escrow and locator;
2. legacy deletion;
3. plaintext storage migration;
4. smart-summary cleanup.

Retire the gates that only guarded them (`EscrowLocatorWriteSiteTest`,
`SignedCopyColumnRetiredTest` if it becomes vacuous) and update the
`PrivacyLoggingStaticTest` path list in the same commit. Group 2 removes the
code of review findings [4] and [5] (legacy intents in
`DocumentDeletionCoordinator` and `ArtifactRetirement`). If the coordinator's
typed-artifact path keeps a `commitDeletion` call, it still needs the C1
transaction boundary rule.
*Verify:* the kotlin and privacy gates, and the deletion and backup suites.

**D4. Backup format floor (D2).** Raise `BDBAK_MIN_SUPPORTED_FORMAT_VERSION`,
and remove the legacy-locator branch of restore staging and its ADR-4
integration test.
*Verify:* wrong password, tamper, corruption and no-partial-commit tests stay
green, and an old archive is rejected with the existing "unsupported version"
message.

**D5. Promote and freeze.** Update `BeamDocs_Security_Privacy_Architecture.md`
(the artifact deletion boundary), the Project Memory deletion baseline (it
names schema 30) and `ARCHITECTURE_REVISION_CLOSURE.md` (escrow condition
closed). Add a Development Rules entry: from the first release on, the schema
is never reset again.

### Phase T: Toolchain (D5)

Latest stable versions, checked 2026-10-24 against developer.android.com, the
KSP and Dagger release pages and kotlinlang.org:

| Component | Current | Latest stable | Note |
|---|---|---|---|
| Room | 2.6.1 | 2.8.5 | Kotlin 2.0+ language; KSP2 recommended; minSdk 23. 2.8.5 throws `IllegalStateException` for suspending queries after the database is closed. Room 3.0.3 (`androidx.room3`) is a separate KMP line without `SupportSQLite`. |
| AGP | 8.13.2 | 9.4.0 | Gradle 9.6.0 minimum, JDK 17, API up to 37. AGP 9 has built-in Kotlin; follow the "Migrate to built-in Kotlin" guide. |
| Gradle | 8.13 | 9.6.0 | Moves with AGP. |
| Kotlin | 2.0.21 | 2.4.20 | |
| KSP | 2.0.21-1.0.28 (KSP1) | 2.3.12 (KSP2) | KSP1 is deprecated. |
| Hilt / Dagger | 2.52 | 2.60.1 | Hilt Gradle plugin needs AGP 9 (2.59+); Hilt minSdk 23 (2.60). |
| androidx.hilt | 1.2.0 | 1.4.0 | |
| Lifecycle | 2.8.7 | 2.11.0 | |
| Navigation | 2.8.5 | 2.10.2 | Routes must not change. |
| Activity | 1.9.3 | 1.13.0 | |
| Core | 1.15.0 | 1.19.1 | |
| AppCompat | 1.7.0 | 1.8.0 | |
| DataStore | 1.1.1 | 1.3.0 | |
| WorkManager | 2.9.1 | 2.12.0 | |
| Benchmark / baseline profile | 1.3.4 | 1.5.0 | |
| ProfileInstaller | 1.4.1 | 1.4.1 | current |
| Not yet checked | | | coroutines 1.9.0, serialization 1.7.3, Compose BOM 2026.06.01, Coil 2.7.0, Timber, ML Kit, pdfbox-android, LiteRT 1.4.2, test libraries; checked in T0 |

**T0. Compatibility matrix.** Check the remaining rows and each library's
minimum Kotlin, AGP and compileSdk. Write the upgrade order into this table
before T2.

**T1. Room 2.6.1 → 2.8.5** (paused on `codex/room-2-8`, uncommitted). This is
the smallest bump Room 2.8.5 allows, and it does not compile on KSP1: the
processor fails with an `AbstractMethodError` in kotlinx-serialization. So
the slice also sets `ksp.useKSP2=true`, which Room recommends for Kotlin 2.
With KSP2, Hilt 2.52 fails in `:app` (`Expected @HiltAndroidApp to have a
value`), so the slice raises Hilt to 2.57.2, the newest release that does not
need AGP 9. `:data:documents` compiles and `33.json` is unchanged. The build
with Hilt 2.57.2 has not been run yet. Any change to the *schema* itself is a
blocker.
*Verify:* the kotlin and release gates; `:data:documents` connected tests on a
phone when one is available; a grep for code that queries after `close()`
(restore staging).

**T2. One JDK.** Use Gradle toolchains (`jvmToolchain(17)`) in `build-logic`
and set `jvmTarget` 11 → 17, so CI (JDK 17) and local runs (JDK 21) compile
and test the same way. This removes the JDK 17 vs 21 locale-test divergence.

**T3. Kotlin 2.4.x + KSP 2.3.x (KSP2) + Compose compiler plugin**, together in
one slice, because compiler plugins move together. This unblocks LiteRT 2.1,
whose catalog comment names the Kotlin pin.
*Verify:* the kotlin gate, the release gate (R8), a composition-traced check on
the list and Detail (the Compose compiler changes stability inference).

**T4. Gradle 9.6 + AGP 9.4 + Hilt 2.60.1 + built-in Kotlin.** Drop the
`kotlin-android` plugin per the AGP 9 guide. Update `build-logic` conventions
and the baseline-profile plugin.
*Verify:* all gates, a release bundle, and baseline profile generation.

**T5. AndroidX families**, one family per commit: lifecycle, navigation,
activity+core+appcompat, work+androidx.hilt, datastore, benchmark.
*Verify:* the kotlin gate per family; for navigation, a device back-stack smoke
(routes protected, so no route edits).

**T6. compileSdk / targetSdk (protected: permissions, notifications,
behaviour).** compileSdk goes to the newest that AGP 9.4 supports (37).
targetSdk goes to the level Google Play requires on the release date; check
the policy page then. Each behaviour change for the new level gets a QA row in
`docs/qa/release-qa-matrix.md`.

**T7. Room 3 (optional, after D).** Only if a reason appears: KMP, or an end
of support for 2.x. With no migrations left, the port is a package and DAO
rename, plus replacing any `SupportSQLite` use with the driver API.

**T8. Update cadence (D8).** Add Dependabot version updates for Gradle, weekly,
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

**B2. Injected dispatchers.** Replace hard-coded `Dispatchers.IO` with
`CoroutineDispatchers` in data and core. Move `withContext` out of the two
`:feature:postscan` use cases into the repositories they call (Development
Rules: the repository owns IO). Gate: `Dispatchers.IO`/`Default` appear only in
`PlatformModule` and the application scope.
*Verify:* the kotlin gate; the timing gate on A065 is unchanged.

**B3. One time source.** Add one `WallClock` contract in `:core:common`, the
injected `() -> Long` already used in about 17 places, made a named type, plus
monotonic `TimeSource` for durations, which telemetry should use instead of
`currentTimeMillis` differences. Order: domain (2 files), then data, then
feature, then app. Gate: no `System.currentTimeMillis()` outside the clock
implementation.
*Verify:* expiry tests (pending drafts, reminders, App Lock timeout) become
deterministic.

**B4. App worker package.** Move the 9 app-owned workers and schedulers from
`documents.data.worker` to an app package such as `com.rafaelpaula.beamdocs.work`.
This removes 9 of the 13 `PackageConvention` exceptions; the manifest and Hilt
wiring are unchanged. The export pair (`SavePdfToDestinationUseCase`,
`SafPdfDestinationWriter`) goes to an app export package (2 more). After D3 the
migration exceptions are gone too. Only `DocumentAnalyzer` remains, tied to the
Smart Recognition decision.

**B5. Split packages.** Move the app-owned `core.billing`, `core.common` and
`core.security` files into app packages (3). Give `:domain:folders` and
`:domain:ocr` their own `model`/`repository`/`usecase`/`classifier`
namespaces (4 entries). The `core.preferences` split ends with the settings
contract move in B6. Billing files move without any logic change; that is
still protected, so the move needs approval.

**B6. core→domain exceptions (optional).** Move the backup and
saved-signature contracts out of `:core:platform`, and the document-settings
contracts out of `:core:settings`, so that neither depends on domain.

### Phase F: Feature structure (D6, D7; protected: startup, navigation wiring)

**F1. Characterization.** `DocumentsViewModel` has one test file (thumbnails).
Before any split, add per-mode tests: Home, Folders and List state, events,
selection, and back. They pin today's behaviour.

**F2. Split `DocumentsViewModel`** into one state holder per destination,
reusing the already extracted `DocumentsListStreams`, `DocumentsDocumentActions`
and `DocumentsFolderActions`. Route strings and the back stack stay unchanged;
only the ViewModel per destination in `DocumentListDestinations` changes.
*Verify:* the F1 tests, the kotlin gate, the device nav smoke, and the list
entry motion check from `LIST_ENTRY_MOTION_PLAN.md`.

**F3. Activate `:feature:home` and `:feature:folders`.** Move each entry point
together with its own screens. List UI shared by both goes to
`:ui:document-contract`, never feature→feature. Delete the `:feature:backup`
reservation (D7). Reserved empty modules reach 0.

**F4. Startup maintenance out of the list ViewModel.** Run
`DocumentsStartupMaintenance` from the app startup path, once per process
after the first frame, with the same delay and the same semantics. It no
longer runs from `DocumentsViewModel.init`, so it stops depending on which tab
opens first.

### Phase S: Size and readability

**S1. Name-independent Compose gate.** `isComposeScreenFile` matches any
production file whose top-level declarations are mostly `@Composable` (PSI),
not only `*Screen.kt` and `*Route.kt`. Files newly caught get extracted in the
same slice, or a baseline approved by Rafael.

**S2. Line limit for non-UI classes.** Add a 500-line limit for production
non-UI files, starting from a baseline of the 7 in section 6. `AppDatabase`
drops out after D2 and `DocumentsRepositoryImpl` after B1. `BeamUi` (token
table) gets a recorded exception, because tokens are data.

**S3. Near-limit warning.** The size gates print, without failing, every gated
file at ≥ 90% of its limit, so a slice that touches one plans the extraction
in its own scope.

### Phase Q: Quality and CI

**Q1. Lint for every module (D8).** Add a `lint {}` convention in
`build-logic` (`checkDependencies = true` on `:app`, or per-module lint tasks
in CI) and a one-time `lint-baseline.xml` that may only shrink.
`warningsAsErrors` for a short list (new API, missing translations, wrong
thread).

**Q2. CI = local gate.** CI runs `codex_check.ps1 -Mode kotlin` semantics (all
test sources compiled, all modules' unit tests) on the T2 toolchain.

**Q3. Instrumented smoke in CI.** First fix or quarantine the known androidTest
failures on A065 (memory note
`androidtest-preexisting-failures`). Then add a GitHub Actions emulator job or
Gradle Managed Device for a small suite: schema-1 open, deletion transaction,
`.bdbak` round trip and scan-save. Nightly, not per PR, because of minutes.

**Q4. Screenshot tests for shared components (optional, D8).** Compose
Preview Screenshot Testing on `:core:ui` and the document card, in light and
dark, PL and DE, at 100/150/200% font scale. It replaces part of the manual
font-scale QA and does not replace device QA.

**Q5. Coverage report (optional, D8).** Report only, no threshold, for
`:domain:*` and `:data:*`.

**Q6. Formatter (optional).** ktlint or ktfmt with Kotlin official style, as
one formatting commit, so later diffs carry only real changes.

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

## 8. Sequence

```text
M1 → C0.1 → C0.2 → C0.3 (= C2) → C0.4 → C0.5 → (C0.6 only if D1 = no)
   → C1a-c → C3 → (D1 approved) D0 → D1 → D2 → D3 → D4 → D5
   → T0 → T1 (already started) → T2 → T3 → T4 → T5 → T6 → T8
   → B1 → B2 → B3 → B4 → B5 → (B6)
   → F1 → F2 → F3 → F4
S1-S3, Q1-Q3 and H1-H3 can be interleaved after T2; Q4-Q6 and T7 are optional.
```

Feature work may continue in parallel with everything except phases C0 and D.
C0 touches the save, OCR, deletion and restore paths that feature work also
uses. No new data-model change lands between D0 and D2, because it would need
a migration that D2 then deletes. If C0.4 needs a schema column, it waits for
D2 and lands in the version-1 schema.

## 9. Risks And Rollback

| Risk | Where | Mitigation / rollback |
|---|---|---|
| A targeted `UPDATE` misses a column the old full-row write carried | C0.1 | One test per column the operation owns, and a test that the columns it does not own survive a concurrent write. |
| An orphan check deletes a staged PDF that is still needed | C0.2 | Absence comes from a DAO existence query, never from a read that can fail. The active lease is respected. Synthetic device check before merge. |
| The recovery claim blocks a legitimate commit | C0.4 | Tests for both orders. A commit that loses the claim rolls back cleanly, and the user sees the existing failure, not a missing document. |
| Honest restore counts change user-facing messages | C0.5 | Any new message key goes through protected-scope approval; the existing messages stay for the existing outcomes. |
| Rafael's own documents lost in the schema reset | D2 | D0 backup plus a verified restore before the uninstall; the old APK and archive are kept until D5. |
| A runtime safety mechanism removed as "legacy" | D3 | The D1 classification is reviewed before deletion; commit groups are revertable one by one; the deletion and backup suites run per group. |
| Compiler upgrade changes Compose stability or performance | T3, T4 | Composition-traced check and the release A/B per Development Rules → UI frame performance; revert the slice. |
| Navigation library changes back behaviour | T5 | Device back-stack smoke; the navigation family is its own commit. |
| targetSdk behaviour changes (notifications, permissions, edge-to-edge) | T6 | QA rows per change; protected-scope approval. |
| Repository role split hides a behaviour change | B1 | One implementation class, binding only; the kotlin gate. |
| ViewModel split breaks list motion or state restore | F2 | F1 characterization tests plus device QA; revert the slice. |
| The cancellation fix changes failure UI | C1 | Only the cancellation path changes; tests prove that ordinary failures still show their error. |

## 10. Verification Per Slice

- Every slice: `git diff --check`; `codex_check.ps1 -Mode kotlin` before
  calling it done.
- Data safety (C0.1-C0.6): plus the slice's adopted review probe as a JVM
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
| C0.1-C0.6 | added 2026-10-25 from the review, findings verified in code; waiting for Rafael | — |
| T1 Room 2.8.5 | paused, uncommitted (`codex/room-2-8`): Room 2.8.5 + KSP2 + Hilt 2.57.2; `:app` build not yet run | — |
| all others | waiting for Rafael | — |
