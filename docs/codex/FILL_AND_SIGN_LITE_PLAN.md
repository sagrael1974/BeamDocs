# Fill And Sign Lite Plan

**Closed — not part of the default read path.** Closed 2026-10-19 (#199); the checks left open are listed in its status. Current rules live in the owner documents (`docs/README.md`).

Status 2026-10-18: R0-R3g (contract, persisted revisions, save/load,
lifecycle, backup v3, consumer audit, device run) merged in #198, main
`0ed1cb71`. R4 (editor activation, see "R4 analysis and slice plan") is
approved; R4a (session model), R4b (revision load/save), R4c (entry,
top row, tool bar, contextual row), R4d (tap-to-place, keyboard field),
R4e (dirty exit), R4f (original preview) and R4g (signed copies retired)
are implemented on `codex/fill-and-sign-r4`. The editor saves revisions of the
same document, opens on the document with its own tools, places elements
where the page is tapped, types text in a field above the keyboard and asks
before leaving unsaved work; Detail shows and shares the original read-only.
R4c-R4f passed device QA on A065 on 2026-10-19
(`device-ok/2026-10-19-fill-sign-r4d1`, `-r4d2`; TalkBack not checked on
that phone).
Status 2026-10-19: **closed.** R4a-R4g and R5 merged in #199, main
`747ee16e`; R5 passed on A065 (`device-ok/2026-10-19-fill-sign-r5`, see
"R5 outcome"), with the fixes R5-M and R5-E. Left open, not closed by R5:
TalkBack on the editor (not checked on A065); the LIMIT block (Free limits
are being redesigned and re-verify the count rule); the ~520 artifact
registry rows committed `MISSING` before R5-M; the unused
`stamp_dialog_confirm` string; `BeamPageOverlaySurface` without a caller
outside its preview; a stale save answered with the generic save failure.
Follow-up approved 2026-10-19: **Slice Z - pinch zoom in the editor**
(section below), which supersedes R4d1's "zoom is off while editing";
merged in #200, main `863b26c8`.
Cleanup 2026-10-20 (see "Cleanup outcome"): the unused string, the unused
surface and the stale-save message are done; the `MISSING` rows are closed
without code. Still open: TalkBack on the editor and the LIMIT block.
The original implementation/QA history remains below. Code facts dated
2026-10-17 must be rechecked before each Android slice.

The revision section was reconciled from local branch
`codex/fill-and-sign-revision-plan`; the historical Status table below was kept
from the current checkout, not replaced by that older branch. Code facts in the
revision are dated 2026-10-17 and must be rechecked before implementation.

## Revision - editable document, optional signature (draft 2026-10-17; R0 2026-10-18)

### Historical assessment against 2026-10-17 code

The review identifies a product limitation, not a failure to implement the
approved plan. The original D2 deliberately requires a signature and a new copy.
Keep the completed rendering, placement, validation and accessibility work.

- `SignDocumentViewModel.saveSignedCopy` already passes all elements to
  `SaveSignedCopyUseCase`; text/date/check saving is implemented. Statements
  in owner documents saying "not implemented" need a factual status update
  when promoting the revised contract; device validation is still pending.
- `SaveSignedCopyUseCase` rejects anything other than exactly one signature.
  Removing only the UI guard would not enable filling without signing.
- `DetailSigningHost` selects its phase from `hasSignature` and automatically
  offers signature sources. This state machine must change, not just its label.
- `DetailActionRail` disables signing for `isSignedCopy`.
- `PdfSigningRepository` checks new-document capacity and calls
  `SignedCopyRegistrar`, which commits a new document and thumbnail. It does
  not update a saved editable revision.
- Saved text elements are session state, not an editable document payload.
  Reopening a flattened PDF cannot recover them reliably.

This historical assessment is source-based. The original attachment contained a discussion, not the
referenced screenshots; no screenshot/device inspection or competitor
verification was performed for that assessment. The 2026-10-18 UI handoff below adds a visual reference; it is not device evidence.

### Product contract (promoted by R0, runtime pending)

1. Keep one visible document and its stable document ID. Preserve an immutable
   source PDF and one current committed result. Repeated Save updates that
   result, without another library row; do not merely hide duplicate rows.
2. Detail remains the editing surface. Entry becomes "Fill"; the editor title is "Fill and sign". Editing
   replaces the normal bottom actions with a horizontally scrollable labelled
   toolbar: Text, Date, Check mark, Signature. OCR controls are hidden while
   editing. Save and exit remain reachable outside the scrolling toolbar.
3. No signature picker on entry. Open it only after Signature is chosen;
   dismissing it returns to editing, even when there is no signature. Keep
   the existing draw/scan/photo and optional save-for-next-time flows.
4. Keep at most one signature for this revision; permit text/date/check-only
   saves. Derive any internal edited/signed classification from committed elements, never from translated
   labels or the legacy source-document link. Preserve current element limits.
5. Reopen from the immutable source plus the saved ordered elements, not the
   flattened current result. The 2026-10-18 UI handoff below replaces the
   initial dialog/default-placement proposal with tap-to-place and an
   IME-adjacent text editor. Selecting an element exposes applicable actions.
6. Share/open/print use the current committed result. More offers "View
   original" when edits exist; that clearly labelled preview can share the
   clean original. Do not ask which version on every ordinary Share.
7. Save with no changes does no work. A new empty session cannot save. Removing
   every element from an already edited document and saving restores the
   original as current while keeping the document ID and metadata. Back with
   changes offers Save / Discard / Continue; Discard keeps the last commit.
8. Unsaved changes survive rotation but remain memory-only across process death;
   committed elements survive restart. Do not promise autosave. Saving blocks
   conflicting edits; failure leaves the draft retryable and the previous
   committed result usable.
9. Count the logical document once for Free capacity, including after filling.
   Editing at the limit remains possible. This explicitly changes the old
   signed-copy capacity rule as recorded in R0; billing itself is unchanged.
10. Use one document model, including pre-release flattened signed copies.
    Normalize those copies to ordinary documents with their existing PDF as
    immutable source and no editable elements. Preserve IDs, files and user
    metadata; do not merge or delete documents or infer removable stamps.
    Their baked-in signatures remain part of the source, but new elements can
    be added and edited through the same flow as any imported PDF. Retire the
    old signed-copy restriction/status derived from `signatureSourceDocumentId`
    and its runtime branching; handle legacy links only at migration/old-backup
    import boundaries. Do not recover a "clean original" from those links.
    Any edited/signed classification describes new committed elements, not detection of ink in
    arbitrary PDFs. Separate existing rows still count separately; normalization
    does not deduplicate them. An explicit independent-copy action, undo/redo,
    multiple editable signatures, images, shapes and AcroForm stay out of scope.

### Storage and privacy requirements

The suggestion to put entered text directly in Room is not suitable for the
current storage contract. Treat the element payload as sensitive document
content: encrypt a versioned payload through the existing secure storage
boundary; Room holds IDs, revision metadata and typed artifact references.
The payload preserves element IDs, kind, text, normalized geometry, page and
stacking order. A committed signature needs an owned encrypted snapshot, not
a mutable Settings-signature reference or a session cache file. Changing or
deleting the saved Settings signature must not alter existing documents.

Stage and validate output PDF, thumbnail, payload and new signature assets
before atomically publishing their references and revision in Room. Rendering
always starts from the source. Reuse the artifact commit/recovery owner; do not
implement a second filesystem transaction in the ViewModel. Files and Room
cannot share a single physical transaction: preserve the old committed refs
until publication, recover uncommitted staging after process death, and retire
superseded artifacts only after commit. Reject stale concurrent saves; a
post-commit refresh failure must not be reported as an uncommitted save.

Deletion, orphan cleanup and encrypted backup/restore must cover source,
current PDF, payload and signature snapshots. Restore must remap references
and retain editability. Define archive/workspace compatibility before choosing
a format change; do not silently restore only a flattened PDF as editable.
Legacy plaintext folder backup remains a PDF compatibility export, without
claiming it preserves the editing state.

OCR/Smart remain tied to the original document in this target; filling does
not rerun OCR or teach naming/folder rules. Current PDF/thumbnail/render caches
must invalidate by revision. Verify the original OCR panel is not presented as
recognition of newly entered bitmap text. No text, signatures, locators or
payloads in logs, navigation arguments or SavedStateHandle. App Lock and secure
window behavior remain in force.

### One owner for PDF selection (review correction)

Add one purpose-based PDF selection contract in `:domain:documents`, implemented
at the `:data:documents` boundary. Names below describe proposed purposes, not
existing symbols. Callers request a document ID and purpose; they never choose
between source/current refs or substitute one when another fails:

| Purpose | Selected content |
|---|---|
| View, share, open externally, print, PDF export, thumbnail, A4-copy input | Current committed PDF; source only when no edited revision exists. |
| OCR/Smart, editor base, explicit original preview/share | Immutable source PDF. |
| Encrypted backup | One consistent committed snapshot of source, current PDF, elements and owned signature assets, supplied by the same document owner. Not merely one selected PDF. |

Return typed references/read-scoped access and revision identity rather than
exposing raw storage columns. Missing or unreadable committed current content
is an error, never a silent fallback that sends an unsigned source. Resolve one
revision per operation; backup and long-running readers must retain access to
their selected assets while save/deletion cleanup runs. Current thumbnails and
preview cache keys follow that same revision.

Implement a PSI-based architecture gate using the existing
`KotlinSourceAnalyzer`/production source corpus in the same slice that adds the
contract. Gate direct source/current artifact-column reads across production
modules, including data adapters, not just feature code. Restrict allowed access
to named persistence/selection/migration owners; no package-wide exemption or
new violation baseline. Cover qualified, unqualified and aliased/imported access
with negative fixtures; a deliberate direct-read bypass must make the gate red.
The existing analyzer does not resolve types, so document and close coverage
gaps rather than claiming a syntax rule proves every possible access. Narrow
API visibility and removal of ambiguous public PDF fields complement the gate.
Also test the purpose matrix behavior and real share/OCR/backup call paths:
the static gate alone cannot prove a caller requested the correct purpose.

### Implementation sequence and evidence required

R0 records the contract; remaining packages require scoped code analysis. Before each package,
trace its remaining consumers, record exact files and confirm size limits.

| Package | Scope and existing entry points | Required evidence |
|---|---|---|
| R0: approved contract | Promote explicit supersedes for D2, copy/capacity and session rules into Project Memory/App Flow; storage rules into Security Architecture; toolbar into UI System; sequence into Roadmap. Original-preview navigation and backup compatibility are resolved in the R0 outcome below. | Docs gate; no conflicting owner rules; current save characterization retained. |
| R1: persisted revision ownership | `domain:signatures` element contracts; `domain:documents` purpose-based PDF access contract; `data:documents` `DocumentEntity`, `AppDatabase`, migrations, artifact ownership and selection implementation; `core:storage` encrypted payload seam. Add the PSI gate in this slice and migrate consumers before it passes; split R1 into smaller verified commits as needed. No public UI switch. | Migration preserves old IDs/files/user metadata and normalizes signed copies to ordinary documents; payload roundtrip/validation, purpose matrix, missing/tampered current refs fail without source fallback; negative gate fixtures, ownership/deletion tests. |
| R2: save/load revisions | `LoadSigningSessionUseCase`, `SaveSignedCopyUseCase`, data `PdfSigningRepository`, `SignedCopyRegistrar`/artifact committer seam; preserve existing overlay/raster strategies. Extract cohesive state responsibility before exceeding VM's 8 dependencies. | Text-only and signature-only saves, stable ID/count, reopen/edit/remove, repeated save without double stamping, signature independence, stale-save rejection; failures/cancellation/process interruption before and after publication preserve a readable committed state. |
| R3: lifecycle and consumers | `data:backup` workspace/restore staging and commit, `data:documents` deletion/registry; verify share/open/print/export/A4-copy/thumbnail/OCR/auto-backup consumers use R1's selection owner. Normalize old backup signed copies at import, not via a second runtime model. | Encrypted backup -> restore -> edit roundtrip; old backup normalization; wrong password/tamper/partial restore; snapshot consistency during save and reader-safe cleanup; delete removes owned assets; share/open/print and refreshed preview show current revision. No public activation before this passes. |
| R4: editor and original preview | `ui:signing-contract/InPlaceSigningUi`, feature `InPlaceSigningSession`, `SignDocumentViewModel`, `SigningElementsReducer`, `SignatureActionsPanel`, `DetailSigningHost`, `DetailActionRail`, Detail scaffold/menu; all 8 string sets and list/detail status mapping. | Real-host Compose tests for empty entry, source-sheet cancel, text-only save, saved reopen, dirty exit and original sharing; no signature-only gating left in callers. |
| R5: integrated device QA | Existing A065 QA plus new end-to-end revision cases; named external PDF readers. | Original unchanged, stable count at Free limit, saved editability after restart/restore, no duplicate strokes, all page rotations/crops and stacking; record build/commit/device and remaining failures. Tag only after Rafael confirms device QA. |

Every Android package must pass `codex_check.ps1 -Mode kotlin`; UI changes also
run `-Mode ui`. Storage packages need targeted migration/artifact/backup tests
and interruption checks beyond that gate. R0 uses `-Mode docs`.

UI verification: reuse `DetailRailShell`/`beamBottomBarSurface`, `BeamUi`
spacing and existing surfaces rather than inventing a second visual system.
The earlier text/date dialog is superseded as the target by the keyboard-
adjacent panel specified in the 2026-10-18 UI handoff below.
Test visible overflow affordance, scroll-to-focused tool, TalkBack reachability,
48 dp targets, zoom/pan versus element gestures, keyboard and landscape/side
panel, PL/DE at 100/150/200% font scale and increased display density. A toolbar
is accepted by those checks, not by assuming horizontal scroll fixes every fit.

Rollback: before user activation, revert implementation slices normally. After
new persisted revisions exist, do not downgrade the schema or delete editing
assets as rollback; disable entry with a compatible reader or ship a forward
repair. Full lifecycle tracing and migration design remain R1/R3 work, not
claims of completion from this review.

### R1 implementation breakdown - 2026-10-18

Analysis confirmed schema 32 and the existing ref-first commit journal. The
legacy `documents.fileUri` is the source locator, not a clean-original link to
another document. `DocumentArtifactRefs` already owns its dual-read identity.
Before R1, consumers received ambiguous `DocumentItem.fileUri/pdfPath/pdfRef`
values and backup additionally read the raw domain field. R1c moves those reads
behind the purpose owner.

1. **R1a - payload contract and encrypted seam.** Exact files:
   `domain/signatures/.../model/EditableDocumentElements.kt`, its codec and JVM
   tests; `core/storage/.../file/EncryptedDocumentPayloadStore.kt` and tests.
   Keep persisted identity/order, all text kinds, normalized placement, aspect
   ratio and an independently owned encrypted image ref for the one signature.
   Bind payload decoding to document/source/revision/page count. Reuse the text
   and thumbnail registry kinds; no new cipher or Settings-signature dependency.
   Encrypted bytes use the existing envelope cipher and opaque storage keys;
   reject missing/plaintext/tampered/oversized content, never the OCR inline
   fallback. No database or UI change in this sub-slice.
   Implementation and owning-module tests are complete. Independent read-only
   review found a same-key publication race; the singleton serializes writes
   and an eight-writer test now asserts one immutable winner. Tests also reject
   malformed UTF-16 before encoding, avoiding silent UTF-8 replacement. The full
   Kotlin gate passed on 2026-10-18; the final recheck includes this validation.
2. **R1b - persistence and lifecycle ownership.** Add schema/migration and
   revision references at `DocumentEntity`/`AppDatabase`; extend owner reference
   and deletion snapshot readers. Preserve source files, IDs and user metadata
   while normalizing legacy signed-copy links. Include exported schema and
   migration/ownership/deletion evidence.
   Implemented: schema 33 adds revision number/current PDF/payload/signature/
   source-thumbnail refs; 32->33 preserves all existing locators and metadata
   and clears only legacy signature-source links. New assets join the existing
   recovery/deletion journal, with duplicate refs retired once. The source
   thumbnail column stays null on migration: copying a legacy locator into it
   would outlive the materializer's rewrite of `thumbnailUri`.
   Verification 2026-10-18: full Kotlin gate passed; 2 JVM deletion-snapshot
   cases passed; MigrationTestHelper and Room ownership cases passed on A065
   (Android 16/API 36). The first device run exposed a missing `folders.isPinned`
   value in the test fixture, corrected before both cases passed. Independent
   read-only R1b review found no scoped defects. The tests cover SQL migration
   and owned-ref routing; reader retention and full physical revision deletion
   remain R3 evidence. No new revision writer or editor activation exists yet.
3. **R1c - purpose selection and consumers.** Add the domain contract and data
   owner; route viewer/share/export/print/thumbnail/A4 to current and OCR/Smart/
   editor/original to source. Migrate backup through the same snapshot owner;
   R3 owns the revision-aware archive format and retained snapshot lifecycle.
   Remove ambiguous public PDF fields and add PSI coverage over every shipped
   module with named persistence/selection owners and negative fixtures.
   Implemented as `DocumentPdfAccess`/`DocumentPdfSelector`. `withPdf` owns IO
   and keeps legacy file opening inside the data boundary; typed identity alone
   does not promise that a lazily minted legacy ref has already materialized.
   Ordinary view/share/open/print/A4 adapters consume explicitly named current
   values supplied by this owner. OCR, editor and SAF export use scoped access;
   pre-save Smart requests source identity. Ambiguous domain fields are private
   compatibility constructor parameters, never populated from raw columns by
   the production mapper. No fallback follows a current read/decryption failure.
   Backup receives one Room snapshot of source/current/editing refs; legacy
   archive v2 rejects nonzero revisions until R3 introduces v3.
   Evidence includes the complete purpose matrix, malformed/missing current,
   cancellation and legacy read tests; a real repository -> share/open/print
   mapping plus real OCR extraction test with source != current; and the v2
   refusal test. The real Room backup-snapshot test is compiled but awaits a
   device: Rafael disconnected the phone after R1b's migration/ownership pass.
   Independent R1c review found no confirmed regression and requested the real
   consumer/snapshot tests above. The PSI gate has no violation baseline or
   package-wide exemption; reflection, generated componentN and computed SQL
   names remain syntax-analysis limits, complemented by private domain fields.

Verification per code sub-slice: owning-module tests, scoped diff and full
`codex_check.ps1 -Mode kotlin`. R1b additionally needs device migration tests
when a device is available. R1c needs purpose-matrix and real consumer tests,
including no fallback from missing/corrupt current content. Schema rollback
after activation is forward-only as described above. UI, billing, OCR
scheduling and backup format activation remain outside R1.

R1a/R1b/R1c are implemented; the full Kotlin gate passed on 2026-10-18,
including all module tests and compilation of every androidTest source. The
real Room backup-snapshot test above remains unexecuted after the phone was
disconnected; migration/ownership device tests passed earlier. No dependency,
layer or size baseline was added. No UI visual/locale QA was run for this data
slice. The legacy runtime still creates flattened signed copies; the new
payload/columns are not written by that path. Next: R2 save/load revisions,
then R3 retained-reader cleanup/backup v3 before public activation.

### R2 implementation breakdown - 2026-10-18

Branch `codex/fill-and-sign-revision-r2`, stacked on the R1 tip.

1. **R2a - revision publication (`:data:documents`).** `DocumentRevisionCommitter`
   reserves, writes and publishes the stamped current PDF, current thumbnail,
   encrypted elements payload and optional signature snapshot through the
   existing `DocumentArtifactCommitter` journal (new `commitArtifacts` with
   encrypted-bytes sources). Inside the same Room transaction
   `RoomDocumentRevisionRows` re-reads the row; any column change since the
   save started is `Stale` and nothing is published. Superseded current/payload/
   signature/thumbnail artifacts retire through `ArtifactRetirement` and
   `RoomArtifactRetirementJournal`, extracted from the deletion coordinator and
   store and shared with them rather than copied; legacy thumbnail locators use
   the existing legacy-intent route. The source PDF is never retired.
   *Superseded: the legacy-intent route was removed by maintainability plan D3
   (group 2; store dropped with schema 34), recorded in D5.*
   Decision: the thumbnail is always regenerated (from the output, or from the
   source on reset) and never moved between columns, so `sourceThumbnailRef`
   remains reserved and unwritten. `EncryptedDocumentPayloadStore` gains a
   bounded (8 MiB) signature-snapshot kind under the image registry kind.
2. **R2b - save/load policy (`:domain:signatures`, `:data:signatures`).**
   `DocumentRevisionRepository` with `DocumentRevisionSigningRepository`:
   renders from the immutable source via `SourcePdfStamper` (extracted from
   `PdfSigningRepository`, shared with the legacy signed-copy path), never
   checks capacity and never creates a row. A signature new to the session is
   copied into a document-owned snapshot; a reopened signature is kept by its
   snapshot ref, so Settings changes cannot alter a revision. An empty list
   resets an edited document to its source. `DocumentRevisionReader` returns
   the payload and snapshot of one row read; a missing/undecodable payload or
   snapshot is `Unreadable`, never an empty edit. A post-commit refresh failure
   is still `Saved`.
3. **R2c - use case (`:feature:signatures`).** `SaveDocumentRevisionUseCase`
   does no work when the session equals what was loaded (an empty new session
   included) and otherwise saves against the loaded revision.

Not in R2: `SignDocumentViewModel`, `LoadSigningSessionUseCase` and
`SaveSignedCopyUseCase` still drive the legacy signed-copy flow. Wiring the new
load/save into the session state is R4 activation, after R3 (retained readers,
backup v3). No public behavior changed; legacy v2 backup still refuses any
nonzero revision.

Evidence: JVM `DocumentRevisionCommitterTest` (10: text-only, new/kept
signature, repeated save, reset, stale before/inside the transaction, payload
write failure, cancellation with legacy intent rollback (*superseded: legacy
intents removed by D3*), malformed/missing rows), `DocumentRevisionReaderTest` (3), `DocumentRevisionSigningRepositoryTest`
(11: text-only payload, snapshot adoption, reopen/re-save without Settings,
foreign snapshot, stale, output cleanup on stale/failed/cancelled publication,
post-commit refresh, reset, limits, unreadable payload), use-case test (3) and
the extended payload-store test. A mutation removing the revision guard turns
the stale test red. androidTest `RoomDocumentRevisionRowsTest` (real Room
transaction: columns, journal and registry move together; changed row writes
nothing) is compiled but not run: no device was connected. Process-death
interruption relies on the existing commit-journal recovery, whose behaviour is
unchanged and covered by its own tests; no new device interruption run was
made. The real `PdfRenderer` stamping path of a revision is untested on device.

R2d - review fixes (2026-10-18). A bounded review of R2 found that Room
returns from a committed transaction through `withContext`, so a caller
cancelled during the commit got a `CancellationException` for a written row;
the artifact committer then rolled back and `retireReserved` deleted the bytes
that row owned (pre-existing since S0-c, also on the import path). The commit
step now runs `NonCancellable` once started. The revision committer finishes
the retirement of a publication that ran instead of discarding its legacy
intents, the revision renderer discards plaintext outputs it finished for a
cancelled caller (`producedOn`), and a save zeroes the decrypted committed
payload. Each new JVM test fails without its fix. Left to R3: a deletion that
read its snapshot before a concurrent save misses the new revision's
artifacts, and an open reader can lose the current PDF to immediate
retirement.

### Historical branch and delivery order (2026-10-17 review correction)

This is a multi-package architecture change, not a toolbar polish slice. Keep
the completed Lite work and its required verification/device QA separate from
R0-R5. Recommended order: finish the existing stack, merge only on Rafael's
explicit instruction, then start R0 from updated main on a fresh branch. Verify
actual PR states/bases before any merge; retarget stacked children before
deleting their parent branch, as AGENTS.md requires. PR numbers/status quoted
in the discussion have not been verified by this document-only review.

Commit `7e66fdde` was made on `codex/fill-and-sign-lite-5`; do not rewrite that
shared branch merely to move the draft. This review correction lives on
`codex/fill-and-sign-revision-plan`, branched from that tip, and still contains
its ancestry. After the stack lands, reconcile the draft with main before R0;
do not cherry-pick already merged plan changes twice. No merge, push or PR
retarget is authorized by the pasted review itself.

The 2026-10-18 documentation update has now reconciled this revision onto a
fresh `codex/fill-and-sign-ui-plan` branch from the current main checkout.
Do not repeat the historical draft-transfer step or overwrite the Status table.

### Approval boundary

Rafael authorized starting the first slice on 2026-10-18. R0 promotes the
single-document, optional-signature and capacity contract and its protected
storage/backup/deletion boundaries as the implementation target. This does not
claim runtime completion or authorize adding features beyond this plan.

### R3 analysis and slice plan - 2026-10-18

Analysis read `RunEncryptedBackupUseCase`, `BackupSnapshotRepositoryImpl`,
`BdbakWorkspacePayload(Builder)`, `BdbakFormat` version checks,
`BdbakRestoreStager`, `CommitBdbakRestoreUseCase`, `DocumentDeletionCoordinator`,
`RoomDocumentDeletionStore`, `DocumentPdfSelector`, the viewer open path and the
R2 retirement route. Findings that shape the slices:

- **Retirement is immediate.** A revision save (and a deletion) removes the
  superseded encrypted files right after its transaction. Any reader that read
  the row earlier and opens the file later fails: `withPdf` briefly (row read ->
  decrypt), backup for the whole run (snapshot transaction -> per-document
  reads minutes later; a missing file after the manifest is written fails the
  archive). SQLite WAL lets a save commit while a backup's read transaction is
  open, so a lease taken after reading refs is too late.
- **Delete and save race.** `RoomDocumentDeletionStore` deletes by id without
  re-checking the row. A save that commits between the deletion snapshot and
  its transaction leaves the new current/payload/signature without an owner
  and without a journal row: an encrypted orphan nothing sweeps.
- **Old backups carry no signed-copy link.** Workspace v1 has no
  `signedFrom`/`requiresSignature` field; v1/v2 archives already restore as
  ordinary documents. "Normalize legacy signed copies at import" therefore
  means: v1/v2 restore stays revision 0 with no revision columns, proved by test.
- **The payload binds `documentId`.** `EditableDocumentElementsCodec` binds
  document id, source, revision and page count. Restore learns new document ids
  only inside its committing transaction, after encrypted bytes must already
  exist, so a whole-or-nothing v3 restore cannot write a payload bound to the
  new id. The source ref is freshly minted per document and already unique.
- **Restore treats every non-workspace entry as a PDF** (`documentEntries`), and
  `CommitBdbakRestoreUseCase` (268 lines) commits through `commitBatch` with one
  PDF and one thumbnail per document.
- **The viewer resolves an encrypted path, then opens a readable session**
  (`PdfPageRepository.openDocument`, `VIEWER_SESSION`). Once open it no longer
  needs the encrypted file; only the resolve -> open window and a reopen after
  App Lock cleanup re-resolve.

Decisions, approved by Rafael on 2026-10-18 as recommended:

1. **Reader gate:** an in-process reader epoch (`ArtifactReaderGate`). A reader
   enters before it reads a row and leaves when done; while any reader that
   entered before a retirement is active, typed-file deletion is deferred and
   the journal row stays open for the next recovery pass. Process death clears
   readers by definition. Rejected: per-ref leases (taken after the read, so
   racy under WAL) and copying files before retirement (doubles disk).
2. **Payload binding v2:** bind source ref, revision and page count, not
   document id. No v1 payload was ever written by an active path (the R2 writer
   is not wired to the editor), so v1 is replaced, not dual-read. Rejected: a
   two-phase restore that publishes revisions after the rows exist (a failure
   between phases silently drops filled content).
3. **Plain auto-backup stays flattened:** the folder mirror exports the current
   PDF and restoring from it yields ordinary documents without editability;
   `.bdbak` is the editable format. Confirm this is the intended honest
   behaviour (Settings copy unchanged).

Slices (each: owning-module tests, scoped diff, full `-Mode kotlin` gate,
commit on this stack):

- **R3a - reader-safe retirement** (`data:documents`): `ArtifactReaderGate`;
  `ArtifactRetirement.retireTyped` and the journal recovery pass defer deletion
  of `DELETED` artifacts while an earlier reader is active; `withPdf`, the
  backup snapshot+run and the plain auto-backup run hold the gate and release
  it on cancellation. Evidence: save during a held read keeps the old file
  readable, the next pass after release removes it, cancellation releases,
  a fresh gate (process death) deletes immediately; reservation rollback is
  unaffected.
  Implemented 2026-10-18: `ArtifactReaderGate` (process-wide reader count);
  `ArtifactRetirement` defers its typed and legacy tails and enqueues the
  background pass; `ArtifactCommitJournalRecovery` and
  `LegacyArtifactDeletionRecovery` sweep nothing while a reader is inside
  (*superseded: the legacy recovery was removed by D3 group 2*);
  readers are `DocumentPdfSelector.withPdf` and the encrypted, manual and
  automatic backup runs. The in-process rollback of a commit's own reservation
  is not gated. JVM tests for each owner fail with their gate check removed.
  Not covered here: consumers that resolve a path and open it later (viewer,
  share mapping) - R3f.
- **R3b - delete/save race** (`data:documents`): extract the row fingerprint
  now private to `RoomDocumentRevisionRows` into one owner; deletion commits
  carry it and the store refuses a changed row; the coordinator re-snapshots
  (bounded) and retries. Evidence: JVM race test (save lands between snapshot
  and transaction -> every owned asset of the new revision retired, none
  orphaned), Room androidTest, batch delete stays all-or-nothing.
  Implemented 2026-10-18: `DocumentEntity.artifactFingerprint()` is the one
  token for both the revision rows and deletion (named in the PSI gate's owner
  list in place of the copy it replaces); the deletion snapshot carries
  it, `RoomDocumentDeletionStore` checks every row before its first write and
  returns the stale ids, and the coordinator discards that plan and re-plans
  the whole batch (3 attempts, then it fails without deleting). JVM race and
  exhaustion tests fail with the stale handling removed. The Room case
  (`aRowThatChangedSinceItsSnapshotWritesNothing`) is compiled, not run: no
  device connected.
- **R3c - payload binding v2** (`domain:signatures`, `data:signatures`): codec
  binds source/revision/pageCount; R2 writer/reader updated; foreign-source and
  wrong-revision payloads still rejected. Evidence: codec tests, R2 tests green.
  Implemented 2026-10-18: `EditableDocumentElements` no longer carries a
  document id; the codec writes format version 2 (source ref, revision, page
  count) and refuses version 1 instead of reading it. The R2 repository builds
  and decodes the payload against the committed source and revision only.
  Codec tests prove a version 1 payload and a substituted source, revision or
  page count decode to nothing; the repository test proves a payload bound to
  another source or an older revision reopens as Unreadable. Removing the
  source check or reverting to version 1 turns them red.
- **R3d - archive v3 writer** (`data:backup`): `BDBAK_FORMAT_VERSION = 3`;
  entry kinds for source PDF, current PDF, elements payload and signature
  snapshot; workspace v2 adds per-document revision, entry refs and the
  archived binding; entry budget counts every entry; the v2 refusal of nonzero
  revisions is removed only here. Evidence: writer tests for revision 0 and
  edited documents, limits, gate held for the run, no plaintext outside the
  archive, a v3 header rejected by the v1..2 range check.
  Implemented 2026-10-18 (one commit with R3e): `BDBAK_FORMAT_VERSION = 3`;
  the pre-pass moved out of `RunEncryptedBackupUseCase` into
  `BdbakBackupPlanner`, which archives an edited document as current, source,
  elements and signature entries under their artifact refs, checks the payload
  against that binding (`BdbakRevisionBinding`, shared with restore) and skips
  the whole document when an asset is unreadable or the binding fails.
  Workspace payload v2 adds `revision`; the decoder reads v1 and v2 and fails
  the payload on a malformed revision. Payload and snapshot bytes come from
  `RevisionAssetReader` (implemented by `DocumentRevisionReader`) by the
  snapshot's refs; the source path comes with the snapshot (`sourcePdfPaths`).
  The streaming writer's read callback is now `suspend`. The v2 refusal of
  nonzero revisions is gone. The old-reader check asserts the version against
  the 1..2 range of the readers released so far; no old binary runs in a test.
- **R3e - archive v3 restore** (`data:backup`, `data:documents` commit seam):
  stager classifies entries by kind; a revision-aware archive that misses an
  entry, fails payload validation or names a foreign snapshot fails before any
  commit; documents commit through `commitArtifacts` with the payload
  re-encoded for the new source and snapshot refs in the one restore intent;
  `RestoredDocumentWrite` gains revision columns; thumbnail from current.
  Extract the per-document restore preparation before adding to the use case.
  Evidence: backup -> restore -> load -> edit -> save roundtrip, v1/v2 archives
  restore at revision 0, wrong password, tamper, truncated/partial archive and
  cancellation leave the library unchanged.
  Implemented 2026-10-18: `BdbakRestorePlanner` groups a staged archive; a v3
  archive needs workspace v2, known kinds and every revision entry claimed
  exactly once, else the restore reports `INVALID_ARCHIVE` before anything is
  prepared. `BdbakRestorePreparer` (extracted from the use case) validates the
  current and source PDFs (same page count), the snapshot and the payload
  binding. `BdbakRestoreArtifacts` lays every document out for one
  `commitArtifacts` intent and re-encodes the payload with
  `EditableDocumentElements.reboundTo` for the minted refs;
  `RestoredDocumentWrite.revision` writes the revision columns. `commitBatch`
  lost its last caller and was removed (its androidTests use
  `commitArtifacts`). JVM tests: writer -> stager -> restore roundtrip to the
  restored row and its rebound payload; refused archives and bindings reserve
  nothing; a refused payload write and a cancellation retire every reserved
  ref; v2 archives restore at revision 0. Nine mutations each turn a test red.
  Wrong password, tamper and truncation keep their existing stager tests. Not
  covered: load -> edit -> save after a restore and the Room/device path
  (`EncryptedBackupRestoreDeviceE2eTest`, `RevisionBackupSnapshotTest` now
  asserting `sourcePdfPaths`) - compiled, not run; R3g.
- **R3f - consumer audit**: table of share/open/print/export/A4/thumbnail/
  OCR/Smart/plain backup/viewer with the purpose each uses and its test; add
  missing tests (A4 and thumbnail follow current, OCR stays on source, viewer
  re-resolves once when an opened path is gone). No consumer reads a column.
  Implemented 2026-10-18. Every consumer reaches a PDF through
  `DocumentPdfSelector` (policy: `DocumentPdfSelectorTest` purpose matrix; no
  column read outside the named owners: `DocumentPdfSelectionBoundaryTest`):

  | Consumer | Reads | Through | Test |
  | --- | --- | --- | --- |
  | Share, open-with, print (Detail, viewer) | current | `getDocument` -> `VIEW` path -> `toShareableDocument` | `DocumentPdfConsumerIntegrationTest` |
  | Export (Save as) | current | `withPdf(EXPORT)`; no production caller in revision 6bf628de, so B4 deleted the unused `SavePdfToDestinationUseCase` | `DocumentPdfSelectorTest` (purpose matrix only) |
  | A4 eligibility and copy | current | `DocumentItem.currentPdfPath` (`VIEW`) | `DocumentPdfConsumerIntegrationTest` |
  | List thumbnail on save | current | rendered output of the revision | `DocumentRevisionSigningRepositoryTest` (hand-over; seam see below) |
  | Thumbnail repair | current | `storedPdf(THUMBNAIL)` | `DocumentPdfConsumerIntegrationTest` |
  | OCR | source | `withPdf(OCR)` | `DocumentPdfConsumerIntegrationTest` |
  | Smart pre-save header | source | `select(SMART)` | `DocumentDetailViewModelTest` |
  | Editor render, reset thumbnail | source | `withPdf(EDITOR)` | purpose matrix only (seam see below) |
  | Plain auto-backup | current (flattened) | `withPdf(PLAIN_BACKUP)` | `ExternalPdfBackupWriterTest` |
  | `.bdbak` | current + source | snapshot `PLAIN_BACKUP` + `EDITOR` paths | `RunEncryptedBackupUseCaseTest` |
  | Viewer | current | resolver `VIEW` path, readable session | `PdfViewerViewModelTest` |

  The viewer was the one consumer that opens a path resolved earlier (Detail
  hands its path over). When that open reports `SOURCE_UNAVAILABLE`, the
  viewer now resolves the document once more and opens a different path for
  the same document without asking again; the same path, a second miss or a
  renderer failure shows the open error. Share, print and open-with from the
  viewer follow the reopened document. Tests fail with the re-resolve, its
  error filter or the share update removed. Residual: Detail's share/print
  path is resolved with the row and is not re-resolved; a save reloads Detail,
  and a miss reports the existing file-missing error. `A4_COPY` is a declared
  purpose no consumer passes (A4 reads the `VIEW` path, also current); it is
  left for the A4 owner rather than rewired here. `PdfRevisionRenderer` in
  `RevisionSigningSeams.kt` (reads `EDITOR`, thumbnails its stamped output)
  has no JVM test (`SystemClock`); it is covered by the R3g device run.
- **R3g - device run** (when the phone is connected): pending
  `RoomDocumentRevisionRowsTest`, `RevisionBackupSnapshotTest`,
  `EncryptedBackupRestoreDeviceE2eTest` plus the new Room tests from R3b/R3e.
  Run 2026-10-18 on A065 (API 36, upright, unlocked): `:data:documents`
  70/70, `:data:signatures` 32/32, `:feature:document` 377/377. The first
  `:data:documents` run failed 4 cases (`RoomDocumentRevisionRowsTest` x3,
  `RevisionBackupSnapshotTest`): they mocked `SecureDocumentStore` with
  Mockito, which has no mock maker on a device. They now use a proxy store
  that only resolves storage keys (`PathOnlyDeviceFakes.kt`), and the unused
  `androidTestImplementation(libs.mockito.kotlin)` is gone, so a device mock
  fails at compile time. `RoomDocumentDeletionStoreTest` (R3b case) and
  `EditableRevisionMigrationTest` were green on the first run.
  `EncryptedBackupRestoreDeviceE2eTest` (`:app`, with Rafael's go-ahead and a
  data backup first) 1/1: the v3 writer with `DocumentRevisionReader`, a
  content-resolver destination and a clean-workspace restore without
  plaintext residue. Starting the app process migrated the phone's real
  database 32 -> 33 (`EditableRevisionMigration`); documents, folders and
  registry row counts and `integrity_check` are unchanged. A build from
  `main` (version 32) cannot open it until this stack lands; the pre-run
  copy restores it.
  Load -> edit -> save after a restore has no UI before R4.

Risks: archive v3 is a persisted format; once written by a release it must be
read forever, so R3d/R3e land together before any build reaches Rafael's
backups. Deferred deletion keeps superseded encrypted files until the next
recovery pass (bounded by the existing 5-minute grace window and worker
schedule). Rollback before activation is a normal revert of the slices.

### R4 analysis and slice plan - 2026-10-18

R0-R3g merged in #198 (main `0ed1cb71`). Branch `codex/fill-and-sign-r4`
from that main. Analysis read `SignDocumentViewModel` (364 lines, 8 deps =
limit), `SignDocumentUiState`, `SigningElementsReducer` (308),
`SigningPlacementStore`, `SignDocumentSession`, `InPlaceSigningSession`,
`InPlaceSigningUi`, `SignatureActionsPanel`, `LoadSigningSessionUseCase`,
`SaveDocumentRevisionUseCase`, `EditableRevision`, `DetailSigningHost`,
`DetailActionRail`, `DocumentDetailScreenParts` and the `isSignedCopy`
consumers. Findings that shape the slices:

- **The session is built around the signature.** The signature is not an
  element of a list: it is a `signaturePreview` bitmap plus a per-page
  `placementByPage` map that follows the page in view, persisted in
  `SavedStateHandle` by `SigningPlacementStore`. `canAddElement` requires a
  placed signature; `elements` prepends it. Loading fetches the saved default
  signature and runs OCR field detection. None of this fits an optional
  signature that sits on one page among other elements.
- **Load and save still use the legacy path.** `LoadSigningSessionUseCase`
  never reads the revision; `saveSignedCopy` returns early without a
  signature and calls `SaveSignedCopyUseCase` (exactly one signature, new
  row, capacity paywall). `SaveDocumentRevisionUseCase` and
  `DocumentRevisionRepository.loadRevision` exist (R2) but have no caller.
- **The host phase machine keys on `hasSignature`.** `DetailSigningHost`
  opens the source sheet whenever the loaded session has no signature, and
  dismissing that sheet leaves signing. `InPlaceSigningUi.rememberSession`
  hands the host `onSignedCopySaved(SignedCopy)` and a paywall callback.
- **Signed-copy branching is still live** through `signatureSourceDocumentId`
  (always null since migration 33): Detail rail disables Sign, the card menu
  hides Sign, title marker, card status, A4 eligibility. Dead at runtime, but
  it must go rather than be reinterpreted.
- **`DocumentItem` has no revision.** Detail cannot tell whether "Pokaż
  oryginał" applies; the purposes `ORIGINAL_PREVIEW`/`ORIGINAL_SHARE` exist
  in `DocumentPdfAccess` but nothing passes them.
- **Size.** The ViewModel is at its dependency limit and near 400 lines;
  draft, dirty-exit and save handling cannot be added to it. The reducer is
  near 400 lines as well.

Decisions proposed (recommended option first; protected: signature placement,
primary workflow, localization keys):

1. **Signature is one element on one page.** Choosing Signature opens the
   source sheet; the chosen signature is placed on the page in view and
   selected. OCR field detection stays, but only moves a just-placed
   signature when the detected field is on that page. It no longer follows
   paging, and `SigningPlacementStore` is removed (unsaved edits are
   memory-only by contract). Rejected: tap-to-place for the signature too
   (drops the existing detection for no user gain).
2. **Text, Date and Check are tap-to-place** as specified in the UI handoff;
   a successful insertion consumes the armed tool.
3. **`DocumentItem.revision`** (read from the existing column by the mapper,
   no schema change) is the one fact Detail uses for "Pokaż oryginał". No
   edited/signed badge derives from it (R0).
4. **The legacy signed-copy runtime is deleted in R4**, not kept behind a
   flag: `SaveSignedCopyUseCase`, `SignedCopyRegistrar` and the signed-copy
   branch of `PdfSigningRepository`, `SignedCopy`/paywall callbacks, and
   every `isSignedCopy` UI branch. The column stays for migration and old
   backup import only. The "keep this signature" opt-in stays.

Slices (each: owning-module tests, a mutation that turns its key test red,
scoped diff, full `-Mode kotlin`; UI slices also `-Mode ui`; commit on this
branch). Strings land in all eight languages in the slice that shows them.

- **R4a - session model** (`feature:signatures`): extract the editing
  state out of the ViewModel first (session holder + reducer split by
  concern) so later slices add no ViewModel lines. Then one ordered element
  list in which the signature is optional; signature bitmap held by element
  id; `canAddElement` from `StampLimits` only; remove `placementByPage`,
  `userMovedSignature`, `SigningPlacementStore`. The legacy save keeps its
  one-signature guard until R4b. Evidence: reducer tests (add without
  signature, signature on one page, paging does not move it, detection only
  on that page, limits), ViewModel rotation test without SavedStateHandle
  keys.
  Implemented 2026-10-18 (decisions 1-4 approved by Rafael as recommended).
  `SignDocumentUiState.elements` is the one ordered list; the signature is
  an element with an ordinary id, its ink in `signaturePreview`/`signaturePath`
  only while it exists. `SignatureElementReducer` owns putting ink (new
  signature on the page shown, selected; new ink on an existing one keeps its
  place), the height-aware default and the detected field (only for an
  unpositioned signature on the field's page; the page shown never changes).
  `SigningElementsReducer` is generic per element and its `sizeBounds`;
  removing the signature drops its ink and keep choice. Element commands
  moved to `SigningElementCommands` (the session binds to it); the ViewModel
  is 294 lines with 7 constructor parameters, no `SavedStateHandle`.
  `SigningPlacementStore` and the load result's placement fields are gone;
  the legacy save still requires one signature. Behaviour visible in the old
  UI: paging no longer carries the signature along, and a loaded saved
  signature is placed on the entry page only. JVM `:feature:signatures`
  114/114; four mutations (signature follows paging, field ignores page, add
  needs a signature, remove keeps ink) each turn their test red. The
  instrumented signing tests are compiled, not run (no device this slice).
- **R4b - load and save revisions** (`feature:signatures`,
  `ui:signing-contract`): load through `loadRevision` (elements + owned
  signature PNG); `Unreadable` shows an error and starts no editing; no
  saved-default signature is loaded on entry. Save through
  `SaveDocumentRevisionUseCase`: `Unchanged` does nothing, `Saved` emits a
  revision event, `Stale` and failures keep the session retryable. The
  contract replaces `onSignedCopySaved`/`onNavigateToCapacityPaywall` with
  `onRevisionSaved(documentId)`; Detail reloads the same document and shows
  `Zapisano zmiany`. Evidence: ViewModel tests (text-only save, reopen
  editable, repeated save, remove-all resets, stale, failure retry, cancel),
  host test that Save leaves editing only on success.
  Implemented 2026-10-18. `LoadSigningSessionUseCase` reads
  `loadRevision` (after the page/size gate, so an over-limit document reads
  nothing) and decodes the owned signature PNG, zeroing the bytes after the
  decode; an unreadable payload, or a committed signature without decodable
  ink, opens as `SigningUnavailableReason.Unreadable` with no revision, which
  the existing unavailable card explains. The saved default is only reported
  (`hasSavedSignature`), never placed. `SigningRevisionMapping` turns the
  committed elements into session elements with their ids, marking every
  placement user-positioned so neither the default sizing nor a detected
  field moves them; the ViewModel keeps that mapped form as the save baseline,
  so an untouched session is `Unchanged`. `save()` replaces
  `saveSignedCopy()` with the same ViewModel dependency count (7):
  `Unchanged` stays in the session, `Saved` promotes an opted-in one-off and
  emits `RevisionSaved(documentId)`, any `Failed` outcome shows
  `fill_sign_error_save` (or the specific size/page/placement message) and
  keeps the session saveable. The contract's `onSignedCopySaved`,
  `onNavigateToCapacityPaywall` and `SignedCopy` are gone; Detail's host
  leaves editing on `onRevisionSaved`, and the route reopens the viewer from
  the row on the page in view (`PdfViewerViewModel.reloadDocument`) and shows
  `fill_sign_changes_saved`. Strings added in all eight languages. Left for
  R4g: the now-unreached signed-copy toast in `:app`
  (`SignedCopyToastEffect`, `requestSignedCopyToast`), `SaveSignedCopyUseCase`
  and the old Save label; the old chrome still hides Add and Save until a
  signature exists (R4c). Evidence: JVM `:feature:signatures` 128/128; six
  mutations (load ignores the revision, committed placement unpositioned, no
  success event, failure ends the session, decrypted PNG kept, ink-less
  signature opens) each turn their test red; `DetailSigningSaveInstrumentedTest`
  covers the host.
- **R4c - entry and tool rail** (`feature:document`, `feature:signatures`):
  rail label `Wypełnij` for every document, editor title `Wypełnij i
  podpisz`, close and Save in the top row; bottom slot becomes the labelled
  horizontally scrollable toolbar (Text, Date, Check mark, Signature) on
  `DetailRailShell`; OCR controls hidden. `DetailSigningHost` loses the
  `hasSignature` phase: no sheet on entry, dismissing it returns to editing.
  Contextual row for the selected element (edit, resize, remove; signature
  change). Evidence: real-host Compose tests for empty entry, source-sheet
  cancel, Save disabled for an unchanged session, toolbar reachability at
  200 % font and TalkBack order.
  Split in two commits. **R4c1 implemented 2026-10-18:** the session is held
  by `DocumentDetailScreen` (`DocumentDetailContentHolders.signingSession`),
  so the top row, the page and the bottom slot drive one session. While
  editing, `DetailEditorTopBar` replaces the document's top bar at the same
  height: close (through `InPlaceSigningSession.close()`, which aborts a save
  in flight), `Wypełnij i podpisz`, and `Zapisz`, enabled by
  `SignDocumentUiState.canSave` (elements differ from the opened revision, no
  save/import in the way). The opened revision moved from the ViewModel into
  the state (`opened`). The bottom slot is `DetailEditorDock`: signing's
  `ContextRow` (keep-signature opt-in, limit note, or the reassurance; the
  unavailable card instead of the tools) over `DetailEditorToolbar` on
  `DetailRailShell` - Text, Date, Check mark, Signature, one row that scrolls
  sideways instead of cutting a label. Text/Date/Check go through
  `InPlaceSigningSession.addElement`; Signature opens the host's source sheet,
  which closes as soon as a source is picked and on dismiss returns to
  editing. `DetailSigningPhase` is Loading/Editing/Unavailable: no sheet on
  entry, no `hasSignature` in the contract. Rail label `Wypełnij`
  (`fill_sign_action_short`) on every document. Removed: the Cancel/Save bar,
  the Add menu, `SignatureActionRowFit` and their tests, and the five strings
  only they used. The Check tool keeps the existing `stamp_menu_check` label
  (`Ptaszek`) instead of the handoff's `Znak ✓`. Evidence: JVM
  `SignDocumentSessionTest` (7) and two ViewModel `canSave` tests; three
  mutations (Save ignores changes, close leaves while saving, tools before
  load) each turn their test red; real-screen
  `DetailEditorHostInstrumentedTest` (entry without sheet, Save only when
  changed, close/Back through the session, sheet cancel returns to editing,
  tools add through the session, 48 dp and whole labels at PL/DE 200 %,
  top row read before the tools).
  **R4c2 implemented 2026-10-18:** the selected element's actions left the
  page. `SigningSelectionRow` in the context row offers −/+ for every
  element, Change for the signature, Edit for text and dates and Remove for
  all of them - the signature included, which the old handle could not
  remove. The handle pill over the element (`SigningPlacementControls`,
  `SignatureHandleBarInstrumentedTest`) is gone; the contract's
  `onChangeSignature` moved from `PageOverlay` to `ContextRow`. The context
  row no longer shows the "original stays, signed copy" reassurance, which
  the revision model made untrue; its string is removed. Evidence:
  `SigningElementsInstrumentedTest` (actions under the page, not over it;
  signature resized and removed from the row), selection-row reachability at
  PL/DE 200 % in 320 dp; two device mutations (row not shown, signature
  without Remove) each turn their test red. `BeamPageOverlaySurface` in
  `:core:ui` now has no caller outside its preview (left for a cleanup).
- **R4d - tap-to-place and keyboard panel** (`feature:signatures`, viewer
  overlay): armed tool + tap converted through the existing page geometry and
  clamp; one field draft (new point or existing id) with live preview through
  `TextStampImageUseCase`; IME-adjacent panel (`Dodaj tekst` / `Zmień
  tekst`, input, `Anuluj`, `Gotowe`) on measured insets; Save disabled while
  a draft is open; `StampTextDialog` removed. Evidence: the handoff's
  Text -> tap -> type -> Done -> move/resize -> Save test, Date prefill,
  cancel new/existing, whitespace and long/diacritic text, IME Back/refocus,
  no duplicate insertion after Done.
  Split in two commits; Rafael chose (2026-10-18) that the page shrinks to
  fit above the keyboard (`adjustResize`, whole page visible) rather than
  keeping its size and panning to the point.
  **R4d1 implemented 2026-10-18:** Text, Date and Check mark arm the next tap
  on the page (`SignDocumentUiState.armedTool`, contract `armedTool` /
  `armTool`); the armed tool takes the Sage selection on the tool bar
  (`DetailRailActionSpec.isSelected`, announced as selected) and the context
  row and the page say where to tap. `SigningPageTapLayer` lies under the
  elements in the page overlay, so an element keeps its own touches and a
  swipe still pages; zoom is off while editing, so the overlay cell is the
  page and a tap is its fraction (*superseded 2026-10-19 by Slice Z: the
  editor zooms by pinch; the overlay stays inside the zoomed page, so a tap
  is still a page fraction*). A check mark is centred on the point at
  once; text and dates start there through the old dialog
  (`StampTextRequest.AddText/AddDate(at)`), vertically centred, and the
  existing clamp keeps them on the page. A successful insertion disarms the
  tool, a cancelled dialog or refused text keeps it, tapping the armed tool
  puts it away, and a tap with nothing armed clears the selection. For
  TalkBack an armed page is a button that says where to tap and adds in the
  middle of the page. Evidence: JVM `SigningTapToPlaceTest` (7) and
  `SignDocumentSessionTest` (10); three mutations (point ignored, tool kept
  after insertion, tap ignores the armed tool) each turn their test red;
  `SigningElementsInstrumentedTest` (check where tapped, tool put away, the
  second tap only deselects, TalkBack middle, no click on an unarmed page) and
  the Detail host test (only the armed tool shows selected).
  **R4d2 implemented 2026-10-19:** `StampTextDialog` is gone. Text and Date
  open one field draft (`SignDocumentUiState.textDraft`, memory only: a
  rotation keeps it through the ViewModel, process death drops it, nothing in
  SavedStateHandle) for a new point or an existing id; Edit in the context row
  opens it with the element's text. While it is open the context row is
  `SigningTextDraftPanel` - title (`Dodaj tekst` / `Dodaj datę` / the existing
  `Edytuj tekst` instead of the handoff's `Zmień tekst`, reusing localized
  keys), the field focused with the keyboard, `Anuluj` and `Gotowe`
  (`fill_sign_done`, 8 languages) - and Detail hides the tool bar and its
  reserved dock height (contract `isEditingText`). The workspace takes
  `imePadding` while editing, so the page shrinks above the field. The page
  shows the typed text in place through `SigningTextDraftReducer.shown` and
  the existing text-preview boundary; a tap on the page moves a new draft.
  Done (button or keyboard) applies the draft through the existing add/edit
  reducer - same normalization, cap and clamp - selects the element and
  saves nothing; whitespace cannot be applied, so clearing a field never
  deletes its element; a second Done finds no draft. Save is disabled while a
  draft is open (`canSave`). Cancel drops only the draft; an armed tool stays
  armed, as after the old dialog. Keyboard Back hides the keyboard and keeps
  the draft (tapping the field reopens it); until R4e, Back or close with the
  keyboard down cancels only the draft. Evidence: JVM `SigningTextDraftTest`
  (10) and `SignDocumentSessionTest` (12); five mutations (Save ignores the
  draft, whitespace applies, tap while typing adds, no live preview, close
  leaves while typing) and one device mutation (tools kept while typing) each turn their test red; `SigningElementsInstrumentedTest`
  (type -> live preview -> Done -> Save enabled, Date prefill, cancel new and
  existing, whitespace, no second element after Done), panel reachability at
  PL/DE 200 % in 320 dp, and the Detail host test (typing hides the tools and
  the page gains their room). Not covered by an automated test: the keyboard
  resizing the page on a device, IME Back/refocus, landscape with the keyboard
  open - R5 device QA.
- **R4e - dirty exit** (`feature:document`, `feature:signatures`): Back and
  close with changes or an open draft offer Save / Discard / Continue; Save
  applies a valid draft first, invalid input returns to the field; Discard
  restores the last commit. Evidence: host tests for each branch, unchanged
  exit without a dialog, rotation keeps draft and session.
  **R4e implemented 2026-10-19:** Back and the top row's close ask only when
  something would be lost: the page as shown - the open field applied - no
  longer equals the opened revision (`SigningExitReducer.close`). An empty or
  unedited field alone leaves without asking; a save in flight is aborted
  instead, as before. The question (`SignDocumentUiState.confirmingExit`,
  memory only like the elements, so a rotation asks again) is
  `SigningExitDialog` on the new `:core:ui` `BeamUnsavedChangesDialog`:
  `Odrzuć` (danger pill), `Kontynuuj edycję` (the dismiss, also Back and a tap
  outside) and `Zapisz`, title `Zapisać zmiany?` with a line saying the
  document stays as last saved; four new keys in all eight languages. Save
  applies a valid field first, as Done would, and saves; a field that cannot
  be applied (nothing typed) returns to the field, a signature still
  importing keeps editing, and a field that changed nothing just leaves. A
  failed save stays in the editor to be retried; only a successful one
  leaves. Discard drops the field and leaves; the next entry loads the last
  saved revision with a new session key. The interim R4d2 rule (close
  cancels only the field) is gone; the host is unchanged, as
  `InPlaceSigningSession.close` already went through the session.
  Evidence: JVM `SigningExitTest` (11) and five ViewModel tests (unchanged
  exit, Save applies the field then saves, failed save stays, Discard never
  saves, rotation keeps the question and the field); six mutations each turn
  their test red; full `kotlin` and `ui` gates green. On A065:
  `:feature:signatures` 48/48 - `SigningElementsInstrumentedTest` (unchanged
  close leaves, Keep editing returns to the text, Save applies then saves,
  Save returns to an empty field, Discard leaves) and the answers whole with
  48 dp targets at PL/DE 100/150/200 % - and `DetailEditorHostInstrumentedTest`
  24/24; one device mutation (Keep editing wired to Discard) turns its test
  red. The unchanged-close test reopens the signature the way the ViewModel
  loads a revision (committed elements count as placed by hand); a fixture
  without that let the page measurement re-size the signature into a change.
  Not covered by an automated test: the dialog over the open
  keyboard and a real rotation with the question open - both passed
  manual QA on A065 on 2026-10-19 (unchanged exit, Keep editing and Back,
  Save with an open field, Discard, Save back to an empty field, rotation
  with the question open).
- **R4f - original preview** (`domain/data:documents` mapper,
  `feature:document`): `DocumentItem.revision`; More shows `Pokaż oryginał`
  when revision > 0; read-only Detail mode titled `Oryginał` that opens the
  `ORIGINAL_PREVIEW` path, hides editing and ordinary share, offers
  `Udostępnij oryginał` (`ORIGINAL_SHARE`) and `Wróć do aktualnej wersji`;
  Back returns to current first; leaving Detail clears it. Evidence: host
  tests for entry, back order, original share purpose, no carry-over to
  ordinary Share.
  **R4f implemented 2026-10-19.** Rafael chose (2026-10-19) that the
  original mode's dock holds only its two actions - no Reminder, More, OCR
  dock or Smart tray, since Print and Open with in More act on the current
  file. `DocumentItem.revision` comes from the existing `revisionNumber`
  column; Detail's model has `hasOriginal` (revision > 0) and More lists
  `Pokaż oryginał` only then. Paths still come from the one selector:
  `DocumentPdfAccess.pdfPath(id, purpose)` resolves the same stored file as
  `withPdf`, for a consumer that hands a path on. The mode lives in
  `PdfViewerViewModel.version` (`CURRENT`/`ORIGINAL`), which already owns
  which file is open: it lives as long as the Detail entry, so rotation keeps
  it and leaving Detail clears it, and every reopen - resume after the
  background or App Lock, reload - reads the version shown, so a screen
  titled Original never comes back on the current file. The resolver reads
  the original only through `ORIGINAL_PREVIEW` and never stands it in for a
  missing current file (or the reverse); the current thumbnail does not
  stand in for the original's page. In the mode the top bar is titled
  `Oryginał` with its back arrow labelled `Wróć do aktualnej wersji`, Fill and
  the ordinary rail are gone, and `DetailOriginalDock` offers `Udostępnij
  oryginał` and `Wróć do aktualnej wersji` (one row while both labels fit on
  one line, stacked otherwise, keeping the reading dock's height). System and
  predictive Back return to the current version first. Sharing the original
  is `DocumentDetailAction.ShareOriginalClick`: the path is resolved through
  `ORIGINAL_SHARE` at the click and lives only in that one share event, so the
  loaded model and ordinary Share keep the current file (`ShareManager` keys
  prepared files by path as well); an unreadable original reports
  `error_file_missing` rather than sharing the current file. It is not warmed
  on press and adds no analytics event; the existing share-completed report
  covers it. Four keys in all eight languages. Evidence: JVM selector (paths
  per purpose, broken current never yields the original), mapper,
  `PdfViewerViewModelTest` (+3: page kept, resume reads the original, same
  version is a no-op, resolver purpose and no fallback),
  `DocumentDetailViewModelTest` (+3: one `ORIGINAL_SHARE` read, ordinary
  Share after it stays current, unreadable original, no original at revision
  0); four mutations (original falls back to current, resume reads current,
  original share through `SHARE`, Back leaves from the original - the last on
  A065) each turn their test red. On A065 the real-screen
  `DetailOriginalModeInstrumentedTest` 15/15 at PL 100/200 % and DE 200 % (More
  offers it only after a save, read-only title and two actions, original
  share then ordinary share, Back and the top arrow return to current, both
  actions whole with 48 dp targets) and the neighbouring Detail host tests
  35/35. Not covered by an automated test, passed manual QA on A065 on
  2026-10-19 instead: More offers the original only after a save; the page
  shows without the added elements and the dock has only the two actions;
  Back, the top arrow and the dock action return to current, and the next
  Back leaves; the shared original has no elements while ordinary Share
  after it has them; rotation, the background and App Lock keep the
  original; reopening Detail shows the current version.
- **R4g - retire signed copies** (`feature:*`, `data:signatures`,
  `data:documents`, `ui:document-contract`): delete the legacy save chain
  and every `isSignedCopy` branch (rail, card menu, title marker, card
  status, A4 eligibility) with their strings and tests; keep the column for
  migration/old backup import. Evidence: grep and PSI gate show no runtime
  reader of `signatureSourceDocumentId`; existing card/detail tests updated.
  Split in two deletions:
  - **R4g1 - legacy save chain** (done 2026-10-19): `SaveSignedCopyUseCase`,
    `PdfSigningRepository.createSignedCopy`, `SignedCopyRegistrar`,
    `SignedCopyNaming`, `SignedCopyArtifactCommitter`,
    `DocumentsRepository.saveSignedCopy`/`saveSignedCopyWithinLimit`, the
    `Success`/`LimitReached` outcomes only that chain produced, and the
    unreachable signed-copy snackbar in `:app` (`SignedCopyToastEffect`,
    `requestSignedCopyToast`), with their tests and the keys
    `share_signed_copy`, `signature_success_title` and
    `signature_signed_copy_success` in all eight languages. Stamping
    (`SourcePdfStamper`, `SignedCopyValidation`, the overlay/raster
    strategies) stays: revisions render through it. No runtime behaviour
    changes, since nothing reached the chain after R4b. Evidence: grep finds
    no remaining caller or key; full `kotlin` and `ui` gates green.
  - **R4g2 - `isSignedCopy` branches** (done 2026-10-19): the Detail rail
    no longer disables Fill and Sign, the card menu always offers Sign, the
    title marker and the card's signed-copy status are gone (the deadline is
    the card's only status), A4 eligibility no longer checks the column, and
    `DocumentItem.signatureSourceDocumentId`, `DocumentUiModel.isSignedCopy`
    and `DocumentDetailUiModel.isSignedCopy` are removed with the keys
    `signed_status`, `cd_sign_document_already_signed` and
    `document_card_signed_copy` in all eight languages. Since 32->33 clears
    the column, none of these branches could show for any row. The column
    stays on `DocumentEntity`. `SignedCopyColumnRetiredTest` (PSI) fails any
    production reference, declaration or SQL literal naming
    `signatureSourceDocumentId` or `isSignedCopy` outside `DocumentEntity`,
    `AppDatabase` and `EditableRevisionMigration`; a mapper extension reading
    the column turns it red. Card tests that used the signed-copy mark as
    their status now use an upcoming deadline. Evidence: full `kotlin` and
    `ui` gates green; on A065 the card markers, reminder pill, large-text and
    title-wrap tests 18/18.

- **R5-M - stable source ref for legacy documents** (done 2026-10-19,
  found in R5 KLAWIATURA, approved as M1+M2): a document whose `fileUri`
  still held a legacy path got its source ref minted lazily on read, with no
  escrow (*superseded: escrow and path reads removed by D3, schema 34*). The
  materialiser had no source for it, committed it `MISSING`,
  dropped the back-reference and left the path in the column, so the next
  read minted a new ref and the revision payload bound to the old one was
  rejected (`revision_payload_rejected`). `RoomArtifactMaterializationStore`
  now takes such a ref's source from `documents.fileUri` (plain path inside
  the legacy roots only), and the commit compare-and-sets that column to the
  same ref in the materialisation transaction. The legacy file is deleted
  only when no other living document names it. Payloads already bound to a
  lost ref (M3) are not repaired. Evidence: `LazyPendingRefMaterializationAndroidTest`
  on A065 (source ref equal before/after a pass, column rewritten, file kept
  when shared); three mutations red; full `kotlin` and `ui` gates green.
  Rafael declined M3: documents 1 and 32 are test data.
- **R5-E - the editor draws on the source** (done 2026-10-19, found in R5
  RESTART, approved): the in-place editor overlaid its elements on Detail's
  preview of the current file, which already carries them, so after a cold
  reopen every saved element showed twice (one baked, untappable). The
  viewer's render cache had hidden it in every same-session check.
  `PdfViewerVersion.EDITING_BASE` resolves `DocumentPdfPurpose.EDITOR` (the
  table's "editor base = immutable source") without the read-only Original
  chrome; `PdfViewerViewModel.onEditingChanged` switches to it while Fill and
  sign is on and back to current only from that base (an explicit Original
  view survives a recomposed entry), and `onRevisionSaved` shows the new
  current. Evidence: `PdfViewerViewModelTest` (switch, save, exit, Original
  kept, resolver purpose), `DetailSigningSaveInstrumentedTest` entry callback,
  A065 Detail host tests 45/45; five mutations red; full `kotlin` and `ui`
  gates green.
- **R5 outcome - 2026-10-19**, A065 (`7280e13d`, Android 16), build
  `b163ab6e`, Rafael's manual pass. EDYCJA, KLAWIATURA, STRONY, ZEWNĘTRZNE,
  RESTART, KOPIE and BACKUP passed. KLAWIATURA: a floating Gboard covers the
  field in landscape; Android reports no IME insets for a floating keyboard,
  so this is a system limitation (the user moves it), not a defect. The
  docked keyboard passed. ZEWNĘTRZNE: reader names were not recorded. RESTART
  first failed (R5-E) and passed after the fix; documents 1 and 32 stay
  unreadable as declined M3 test data. LIMIT skipped by Rafael's decision:
  Free limits are being redesigned, so the count rule is re-verified with
  that work. Found and fixed during R5: R5-M, R5-E.

R5 (device QA) follows R4g. Risks: R4a changes established signature
placement behaviour (decision 1); R4c-R4e are the first user-visible
activation, so no build with R4b but without R4c should reach Rafael's phone
as a daily driver. Rollback before R5 is a revert of the slices; persisted
revisions written by R4b are read by the R1-R3 code already on main.

### Slice Z - pinch zoom in the editor (approved 2026-10-19)

Rafael approved (2026-10-19) zooming the page in the Fill and Sign editor so
text, dates and check marks are easier to place: **two-finger pinch only, no
double tap in the editor** (a double-tap detector delays every single tap and
slows tap-to-place). This supersedes R4d1's "zoom is off while editing"
(today `DetailPreviewArea` passes `zoomEnabled = !signing.signingMode`).
Branch `codex/editor-zoom`, one commit per stage, order Z0-Z1-Z3-Z2-Z4.

| # | Content | Evidence |
|---|---|---|
| Z0 | Close this plan; mark R4d1's zoom-off decision superseded here and in `BeamDocs_App_Flow.md`; leave the deferred items open. | `docs` gate |
| Z1 | Gesture ownership is decided at the first down. First finger on an element: the whole gesture belongs to the element (a pinch scales the element even when the second finger lands outside it) and the page does not zoom. First finger off the elements: the gesture belongs to the page. Holds across 1->2->1 fingers and for movement below `touchSlop`. | Compose test with the real `SigningElementFrame`; mutation red |
| Z3 | The overlay learns the scale through an explicit `pageOverlay(pageIndex, scale)` (no CompositionLocal). Kept apart: touch target >= 48 dp on screen, constant visual handle size, constant frame stroke; the frame still encloses the scaled element. The move slop in `SignatureGrabGestures` is converted to screen distance (slop / scale). | On-screen hit checks at 1x and 3x, also at the page edge; PL/DE at 200 % font; mutations red |
| Z2 | Editor activation: pinch only, no double tap. One finger pans only above 1x; the pager is locked above 1x. Reset to 1x only after a successful save and a real exit; a failed save and Continue keep the view. The IME at 3x keeps the edited field visible and changes no stored coordinate. | Host tests: a tap at 2x places at the right page fraction; a pinch with an armed tool places nothing; a pan at 2x follows the finger exactly; no page change while zoomed, at the pan limit or when returning to 1x; a failed save keeps the view |
| Z4 | Device QA on A065 (numbered Polish blocks with a code word) and its outcome here. | `docs` gate |

Limits: no change to the stored format, payload or element coordinates (page
fractions). The ordinary Detail viewer keeps double-tap zoom. Maximum 4x
(`DocumentPageZoomDefaults.MaxScale`). No re-render while zoomed, so 3-4x
looks soft (accepted). The signature/element placement protected area is
covered by Rafael's approval.

**Slice Z outcome - 2026-10-19**, branch `codex/editor-zoom`:

- **Z0** `4179b740`: this plan closed, R4d1's zoom-off superseded here and in
  `BeamDocs_App_Flow.md`.
- **Z1** `03c30160`: an element consumes the first down of a gesture it
  starts; `SigningGestureOwnership` records the first pointer and the overlay's
  `signingPageGestures` drives an element's move/pinch with every finger and
  reports one-finger page taps; `ZoomableDocumentTransformBox` skips a gesture
  whose first down a child consumed. `SigningGestureOwnershipInstrumentedTest`
  (6); three mutations red.
- **Z3** `f812219b`: `pageOverlay(pageIndex, scale)` through the viewer,
  Detail and `InPlaceSigningUi.PageOverlay`; the frame divides touch target,
  handle reach, stroke, knob and both slops by the scale, and the overlay gives
  the elements a `ViewConfiguration` whose minimum touch target is divided too
  (Compose grows a small pointer target to 48 dp in its own, unzoomed pixels,
  which at 3x answered across about 144 dp on screen).
  `SigningZoomedElementInstrumentedTest` (6, on-screen bounds and pixels at
  1x/3x, page edge); six mutations red. The overlay draws no text, so PL/DE at
  200 % is covered by the unchanged reachability tests (green).
- **Z2** `68825c64`: `DocumentPageZoomGestures` (`Off`, `PinchOnly`,
  `PinchAndDoubleTap`) replaces the zoom boolean; the editor is `PinchOnly`
  and leaving it resets the zoom; paging (also TalkBack's page turns) is
  locked while a page is zoomed; the one-finger pan follows the finger, slop
  included; a smaller viewport re-clamps the offset. It also fixes a Z1
  regression: the pan read `positionChange()` after `consume()`.
  `DetailEditorZoomInstrumentedTest` (9); four mutations red. Dropped as
  unprovable: consuming the rest of a gesture after a pinch (the pager cannot
  take over mid-gesture anyway; its mutation survived).
- Evidence: A065 `:feature:signatures` 60/60, `:feature:document` 443/443,
  `:ui:pdf-viewer` 9/9; full `kotlin` and `ui` gates green.
- **Z4 device QA 2026-10-19**, A065 (`7280e13d`, Android 16), build
  `68825c64`, Rafael's manual pass: LUPA, SZCZYPCE, PRZESUW, KLAWISZ and ZAPIS
  passed. The ordinary viewer's double tap and pan were checked in PRZESUW. Not
  covered on the device: a failed save (host test only) and TalkBack.

**Cleanup outcome - 2026-10-20**, branch `codex/fill-sign-cleanup`, approved
by Rafael as one branch:

- `e69c5acf`: `stamp_dialog_confirm` (no reader since R4d2) removed in all
  eight languages; `BeamPageOverlaySurface` (only its own preview called it
  since R4c2) deleted. `BeamColors.onPaper` keeps its other users.
- `f53961b6`: `RevisionSaveOutcome.Stale` shows `fill_sign_error_stale`
  ("the document changed while you were editing it; close and reopen the
  editor") instead of `fill_sign_error_save`. The session keeps its base
  revision, so a retry after Stale is stale again; the generic message
  invited exactly that retry. Reloading the session on Stale was left out
  (save semantics). Evidence: `SignDocumentViewModelTest` (Stale and
  SaveFailed show different messages); the mapping reverted to the generic
  key turns it red; full `kotlin` gate green. A device test was not added:
  the ViewModel's use cases wrap repositories with dozens of methods and the
  device has no Mockito, which is out of proportion for one snackbar line.
- The ~520 registry rows committed `MISSING` before R5-M: closed without
  code. They exist only on A065 (the app never shipped), the R5-M fix stops
  new ones, `MISSING` never deletes a document, and a sweep would touch the
  protected artifact registry for no user value.

### R0 outcome - 2026-10-18

- Owner documents now explicitly supersede historical D2, extra-copy/capacity,
  signature-gated UI and session-only committed elements; implementation still
  follows the old model until the later slices land.
- Original preview is a read-only mode within Detail, entered through More,
  with explicit original title/share and return-to-current. Back returns to
  current first. No new independent editing surface or silent share switch.
- Backup compatibility: write archive v3 with required encrypted workspace v2;
  retain authenticated manifest binding. Old readers reject v3. New readers
  still read v1 PDFs and legacy v2 workspaces. Malformed revision-aware archives
  fail before publication, never degrade silently to flattened-only documents.
  Evidence: current `BdbakFormat` accepts versions 1..2; workspace decoder only
  accepts payload v1 and returns null otherwise. Compatibility tests belong to R3.
- Detail label stays Fill after save; no permanent completion/count badge.
  Contextual editor Sage selection does not change the normal equal-action dock.
- R0 adds no runtime architecture gate: R1 must introduce the PSI gate with its
  new contract; R2/R3 own the failure/consumer/backup checks specified above.
- Verification: docs gate, scoped diff and owner/plan consistency check. Android
  tests and device QA are not run for this documentation-only slice.
- R0 complete; R1-R5 pending. Do not repeat the draft-transfer step.

## UI handoff - keyboard-adjacent text editor (2026-10-18)

### Approval and reference

Rafael explicitly liked the text input directly above the keyboard and asked to
record how this design should look and work for the next implementing agent.
The subsequent request to start the first slice authorized R0 promotion of the target.
The following details specify the recommended implementation of that direction;
R0 resolutions are listed below. Read the owner documents and perform scoped
analysis before Android work; this handoff is not a claim of implementation.

![Three states: adding, editing text above the keyboard, saved preview](../design/fill-and-sign/keyboard-editor-reference.png)

The image is an AI-generated design reference, not a tested Compose screen.
Use its hierarchy and keyboard relationship, with actual BeamDocs components,
tokens and accessibility rules. Text in this specification wins over visual
generation artifacts. The paper's boxes are printed form content, not detected
AcroForm fields. No field detection or automatic field snapping is implied.
The green checkbox in the image is illustrative: exported text/date/check
stamps remain black under the existing renderer contract. The OS owns the
keyboard appearance; never implement the drawn keyboard as an app component.

### Visual structure and three states

1. **Adding:** Detail enters the existing in-place editor. Top row: close,
   `Wypełnij i podpisz`, `Zapisz`. Document occupies the remaining main area;
   retain source colours (white paper stays white in dark mode). Below the
   page, show a quiet page count and tool-specific hint outside the paper.
   Bottom tools: `Tekst`, `Data`, `Znak ✓`, `Podpis`, with icons and labels.
   Only the active tool receives the Sage selection treatment. No signature
   picker on entry and no requirement to place a signature first.
2. **Text editing:** keep the selected position visible in the document above
   an app-owned compact panel docked immediately above the IME. Panel contains
   `Dodaj tekst` / `Zmień tekst`, the text input and `Gotowe`. Date uses the
   same panel with the existing localized date prefill. Live draft text appears
   at its page position while typing. Hide the main tool rail while typing;
   do not stack tools, contextual actions, panel and IME together.
3. **After save:** leave edit mode only after successful commit and refresh
   the same document's current preview. Brief confirmation: `Zapisano zmiany`.
   No new library row, selection frame or permanent large success banner.
   Ordinary share uses the committed current version. This state depends on
   the separately approved and implemented R1-R3 revision model.

Use `BeamDocs_UI_System.md` tokens, not sampled image colours or new constants:
dark background/surfaces, Sage primary/selection, neutral secondary text and
existing destructive colour. Reuse Detail's bottom surface and spacing. Keep
48 dp targets and readable labels; allow the established adaptive/scrollable
toolbar fallback rather than shrinking labels at large font scale. The board
title and numbered captions are presentation annotations, not in-app UI.

### Interaction specification for R4

- Select Text, then tap the rendered page to choose an insertion point and
  open the panel with IME focus. Convert the point through existing page
  geometry, including zoom, crop and rotation; clamp with existing placement
  rules. Do not create a second coordinate or validation implementation.
- Maintain one temporary text-edit draft, linked to an existing element ID or
  a pending insertion point. Preview changes live without writing a PDF or
  publishing a committed revision. Preserve current normalization, single-line
  and length limits. Render through the existing text-preview boundary.
- `Gotowe` (and IME Done) validates and applies the field draft to the editing
  session, closes panel/IME and leaves the element selected. It does **not**
  save the document. Whitespace-only input cannot be applied; clearing an
  existing field must not silently delete that element.
- `Zapisz` is a document-level commit. While a text draft is open, require
  `Gotowe` first and keep document Save disabled. After Done, enable Save only
  for valid changes against the last committed state. Show progress and block
  duplicate commits; failure keeps the session retryable and the old saved
  version intact.
- Back while the IME is visible first hides the keyboard and preserves the
  draft/panel; refocusing restores it. Provide an accessible `Anuluj` action
  in the panel (not drawn in the compact reference): discard only this field
  draft and restore the previous element, or remove an unconfirmed insertion.
  Closing/leaving the editor with either a field draft or session changes uses
  the dirty-exit flow. Save from that flow validates/applies a valid field
  draft first; invalid input returns to the field instead of saving stale text.
- After Done, dragging moves the selected element and its handle resizes it.
  A tap on another element selects it; a background tap deselects. A successful
  insertion consumes add mode: background taps must not create accidental
  duplicates. Selecting an add tool again arms another insertion.
- With the keyboard closed, offer applicable actions in a compact contextual
  row above the tool rail, not a bubble covering the document text: text/date
  edit, resize and remove; signature change/resize/remove; check resize/remove.
  Reuse accessible move/resize actions; gestures cannot be the only method.
- Zoom/pan must remain distinct from placing/moving elements. Keyboard opening
  adjusts viewport/scroll to reveal the selected area, never its stored page
  coordinates. Do not repeatedly recenter the page on every keystroke.
- Use measured IME/window insets, not fixed keyboard heights. On short-height,
  landscape, large-font or hardware-keyboard layouts, keep input, Done/Cancel
  and a useful selected-page region reachable; use existing adaptive layout
  patterns and verify the fallback on device.
- Rotation retains the in-memory field draft and session; no raw text in
  navigation, logs or SavedStateHandle. Process death may lose unsaved edits;
  no autosave promise. Keep App Lock/secure-window policy on the panel.

### R0 resolutions (2026-10-18)

- The owner documents now record the single-document revision, capacity,
  migration, backup/deletion and original-preview targets. Runtime remains
  unchanged until the dependent implementation packages pass their gates.
- Detail label is `Wypełnij` before and after Save; editor title is
  `Wypełnij i podpisz`. Localize in all eight languages.
- Original is in `Więcej`, read-only within Detail with explicit original
  sharing and return to current; App Flow owns the complete behavior.
- No permanent `Wypełniony` or element-count badge. Use transient save feedback;
  existing neutral status styling remains, without claiming form completeness.
- Undo/redo remains out of scope. Remove is not equivalent to undo.

### Required evidence added to R4/R5

- Real-host Compose test: Text -> tap page -> focus/panel -> type -> live
  preview -> Done -> move/resize -> Save. Assert Done does not call document
  save, Save cannot publish an unconfirmed draft, and only successful Save
  exits editing. Test Date, cancel new/existing text, empty/long/diacritic text,
  IME Back/refocus, dirty exit with a pending field, retry after save failure,
  and no duplicate insertion from a background tap after Done.
- Verify IME appearance changes viewport only, including zoomed/cropped/rotated
  pages and fields near the bottom edge; preserve placement through IME hide
  and device rotation. Confirm reopened committed elements are editable.
- Device screenshots/video: all three reference states plus keyboard open at
  PL/DE 100/150/200%, narrow portrait, landscape and increased display size.
  Verify TalkBack focus/order, labelled actions and reachable 48 dp controls.
  Compare real populated UI to this reference; generated artwork is not QA.
- Full Kotlin gate and UI gate remain required for the implementation. This
  documentation-only update runs the docs gate and changes no runtime behavior.

## Problem

Documents that need a signature usually also need a date, a place, a name or a
tick in a box. BeamDocs signs in place, but anything else has to be written by
hand on paper or in another app, so the signing flow stops halfway.
`BeamDocs_Roadmap.md` lists this as candidate 5, "Fill and Sign Lite": simple
text/date overlays, saved as a new copy, original unchanged, no form engine.

Reference interaction (Tiny Scanner, reported by Rafael 2026-10-16): a button
opens a dialog with a text field; OK closes it and the text appears on the page
as a movable, resizable object, exactly like a signature.

## Supersedes

Approved 2026-10-16; recorded in Project Memory (Signatures) by Slice 0A:

- `signing-inplace-plan` Phase 3 (2026-08-04): "Fill & Sign fields NOT planned;
  a single signature stamp is the intended ceiling."
- `docs/codex/POST_SIGN_FLOW_REDESIGN_PLAN.md:62` positioning line: signing is
  "a convenience (single signature stamp), not a fill-and-sign tool".

The positioning stays "scanner + organizer". Fill and Sign Lite is the minimum
that makes signing a real form usable; it is still not a form editor (no
AcroForm, no field detection in the MVP, no fonts/colours menu).

## Outcome

On the existing signing surface in Detail, once a signature is placed, the user
can add through one **Add** action and a small menu:

- **Text**: a dialog with a single-line field; OK places it on the viewed page.
- **Date**: the same dialog, prefilled with today's date in the app language's
  format; OK places it.
- **Check mark**: placed at once, no dialog.

Every element moves, resizes and is removed the same way as the signature; a
tap on a text/date element selects it, and its handle offers Edit (reopens the
dialog) and Remove. Save writes **one** new copy with all elements; the original
stays unchanged, exactly as today.

Acceptance signal: a signed copy with signature + date + text + check mark,
opened in the in-app viewer and in two external readers (the system/Google PDF
viewer and one independent reader named in the QA steps), shows each element
where it was placed, upright, at the placed size, in the placed stacking order,
with diacritics intact; a signature-only save keeps the same strategy path,
page count, naming, outcome mapping, page geometry and a visually equivalent
signature render as before Slice 1.

## Code facts this plan rests on (verified 2026-10-16 on `origin/main` f6534a6d)

- Save path: `SignDocumentViewModel.saveSignedCopy` ->
  `SaveSignedCopyUseCase(documentId, placement, signaturePath)` ->
  `PdfSigningRepository.createSignedCopy(documentId, signatureRef, placement)`
  -> `signWithFallback(OverlaySigningStrategy, RasterSigningStrategy)` ->
  `SignedCopyRegistrar.register`. **One bitmap, one placement, one page.**
- `OverlaySigningStrategy` appends a content stream and draws an image XObject
  with the rotation/crop matrix from `SignatureOverlayGeometry`; the raster
  fallback redraws every page and paints the bitmap on one of them. Both are
  bitmap stamps: a text element rendered to a bitmap goes through them
  unchanged.
- Placement geometry, including 90/180/270° rotation and a crop box offset from
  the media box, is already pinned by JVM tests
  (`SignaturePlacementPdfMappingTest`). It is shared by every stamp, so the
  plan does not repeat that matrix per element type.
- Failure handling today: the output file is deleted when stamping throws, and
  `SignedCopyRegistrar.register` runs only after the stamped file exists.
- `SignaturePlacement` is normalized (0..1), `Serializable`, persisted per page
  in `SavedStateHandle` (`placementByPage`). The one-off signature itself is
  deliberately not persisted across process death.
- `SigningPlacementReducer` is the single funnel for drag/pinch/nudge/resize/
  field suggestion; it clamps with the **signature bitmap's aspect ratio**.
- `SignedCopyRegistrar` marks the copy through `signatureSourceDocumentId`;
  `SignedCopyNaming` adds no suffix. The list badge reads "signed".
- Signing is Free and Pro (Project Memory, Signatures); Design Slice 17
  superseded the earlier "no finger drawing" idea.
- The app ships **8 UI languages**: default (English), `pl`, `de`, `es`, `fr`,
  `it`, `nl`, `pt`.
- Text-field dialog precedent: `DetailRenameDialog` on `BeamDialog`. Compose
  dialogs inherit `FLAG_SECURE` from the activity (`SecureWindowEffect`).
- Size pressure (limits: Compose file 400, composable 120, ViewModel 400 lines /
  8 deps): `SignDocumentViewModel` 353 lines / 7 deps, `SignatureActionsPanel.kt`
  394, `DrawSignatureDialog.kt` 371, `data/.../PdfSigningRepository.kt` 266.
  `SignatureActionsPanel.kt` and the ViewModel cannot take this feature without
  an extraction first.

## Decisions (approved 2026-10-16)

**D1 - Product direction:** approved. Fill and Sign Lite enters the product;
Slice 0A records the `supersedes` above.

**D2 - Copy without a signature:** no (2a). Text/date/check complement a
signature. The rule is enforced in `SaveSignedCopyUseCase`, not only by UI
visibility: the stamp list must contain **exactly one** `Signature` stamp,
otherwise the use case returns `SignatureMissing` before any file or registry
row exists. Registrar, badge, naming and the data model stay untouched. A
signature-less "edited copy" kind is a later, separate protected-area plan.

**D3 - Text in the PDF:** bitmap (3a). The text is rendered to a transparent
bitmap on device (Android `Canvas` + system typeface) and stamped through the
existing strategies at the existing 240 DPI cap. No font embedding, no new
PDFBox surface, raster fallback unchanged. Accepted cost: the added text is not
selectable or searchable in the PDF.

**D4 - Entitlement:** Free, like signing. No slice touches billing or Pro gates.

## Element contract

- **Limits:** at most 20 added elements per document and 10 per page (the
  signature not counted). Add is disabled at the limit and a localized message
  says why.
- **Text input:** single line; pasted CR/LF become spaces; `trim()` only at the
  start and end, inner spaces kept; at most **80 Unicode code points**; empty
  after trim = OK disabled.
- **Readability floor:** an element can never be scaled below a minimum
  rendered height on the page (resize and default sizing both clamp to it). Long
  text therefore hits the page width before it becomes unreadable; the dialog
  limit plus this floor is the protection, not the character count alone.
- **Rendering:** black, system sans, padding from font metrics (ascent/descent)
  so diacritics, umlauts and descenders are never clipped; a glyph the system
  font lacks renders as the platform's fallback glyph and must not crash.
- **Date:** the app language's short date format with the year forced to four
  digits, built from `DateTimeFormatter` localized patterns, computed from an
  explicit `Clock` **and** `ZoneId`. Tests cover all 8 app languages. Editing a
  date keeps `kind = Date`; the kind only records how the element was created.
- **Check mark:** "✓" only in the MVP.
- **Stacking order:** a new element goes on top; save draws stamps in list
  order; a tap on overlapping elements selects the topmost; selection never
  reorders; frames and handles are UI only and never reach the PDF.
- **Session lifetime:** elements live in the retained ViewModel and survive a
  configuration change; they are not written to `SavedStateHandle`, so process
  death abandons the unsaved session (same rule as the one-off signature). This
  is a deliberate loss of unsaved fields, tested to happen cleanly.
- **Bitmap lifetime:** every stamp bitmap is released in `finally` on success,
  exception, cancellation and failed fallback. The raster path loads the stamps
  of the page being drawn, not all of them up front.

## Constraints

Protected areas touched (approved scope): **signature placement behaviour**
(multiple objects, selection, stacking), **localization keys** (new strings in
all 8 languages). Not touched: navigation routes, billing/Pro, data model and
migrations, scan/import/save semantics, App Lock/secure window (the dialog uses
`BeamDialog` and must not set its own `securePolicy`), signature repository and
onboarding.

Privacy: entered text is document content. BeamDocs does not log it (only
counts and `SafeErrorCode` markers), does not write it to `SavedStateHandle`
and does not transmit it; the field declares no autofill hints. Input goes
through the user's system keyboard (IME), which the app does not control.
Whether the field can ask the IME for no personalized learning
(`IME_FLAG_NO_PERSONALIZED_LEARNING`) without leaving Compose is checked in
Slice 4; Compose `KeyboardOptions` has no direct field for it, and no other
text field in the app sets it today, so it is a finding to report, not a gate.
The decrypted source stays inside `withReadablePdfSuspending` exactly as today.

Accessibility: every element keeps the non-drag move/resize alternative
(WCAG 2.5.7) the signature has; elements expose role, content, selection and
stacking to TalkBack; every control keeps a 48 dp touch target; the Add action,
its menu and the dialog are checked at 150%/200% font scale in Polish and
German at the narrowest supported width.

## Approach

Generalise "one signature stamp" into "a list of placed stamps" at each layer,
keeping the signature as one stamp among them, and keep every decision in its
current owner:

- domain: `PlacedStamp(content, placement)` where content is
  `Signature(ref)` or `Text(text, kind = Text|Date|Check)`; the repository
  takes `List<PlacedStamp>`; `SaveSignedCopyUseCase` owns the
  exactly-one-signature rule and the element limits.
- data: a `TextStampRenderer` turns a text stamp into a bitmap; the strategies
  stamp N bitmaps in list order (overlay: one load, one save; raster: per page,
  that page's stamps).
- feature: the reducer clamps by **the element's own aspect ratio** and the
  readability floor instead of reading `signaturePreview`; state holds an
  ordered element list plus a selection.

Rejected in one line each: a composite "signature + date" bitmap (cannot move
the date separately, which is the whole point); a second editing surface for
text (the single signing surface rule from 2026-09-14 stays); three direct
Text/Date/✓ buttons in the bar (does not fit at 200% font in German; one Add
action leaves room for later element types).

## Slices

A slice may consist of several small commits (extraction first, then
behaviour); each commit compiles, and the **whole slice** passes its gate before
it is called done. Work happens on `codex/fill-and-sign-lite`, one PR per
slice, stacked where a slice depends on an unmerged parent.

### Slice 0A - Decisions into the owner documents (docs only)

- Record D1-D4, the element contract and the `supersedes` line in
  `BeamDocs_Project_Memory.md`; update the signing section of
  `BeamDocs_App_Flow.md`; mark the Roadmap candidate as "planned"; note in the
  Roadmap's searchable-PDF item that Lite text is not searchable.
- Verification: `codex_check.ps1 -Mode docs`.

### Slice 0B - Characterization test of today's save

- androidTest on synthetic fixtures (portrait, landscape, page rotated 90°,
  encrypted -> raster fallback): a signature-only save records strategy path,
  page count, outcome, and a re-render of the signed page with the signature's
  bounding box in the expected area. This is the "before" for Slice 1 and stays
  as its regression test.
- Verification: `codex_check.ps1 -Mode kotlin` + the `:data:signatures`
  androidTest on the connected phone.

### Slice 1 - Multi-stamp save path, signature only (behaviour 1:1)

- Domain: `PlacedStamp` + `StampContent`; `PdfSigningRepository.createSignedCopy`
  takes `List<PlacedStamp>`; `SaveSignedCopyUseCase` builds the list and
  enforces exactly one `Signature` stamp and the element limits.
- Data: `SigningStrategy.sign(source, output, stamps)` draws in list order;
  overlay draws each stamp on its page in one pass; raster paints every stamp of
  the page being drawn; validation (`InvalidPlacement`) checks every stamp's
  page. Bitmaps released in `finally`. `PdfSigningRepository` stays under 300
  lines; stamp loading moves to a small `StampBitmapLoader` if it would not.
- Tests: 0B and the existing mapping/fallback tests stay green; JVM tests for
  the use case (no signature -> `SignatureMissing`, two signatures rejected,
  limits) and multi-stamp validation; androidTest with re-render: two stamps on
  one page, stamps on two pages, overlapping stamps in list order, forced raster
  with two stamps; a failure on the second stamp leaves no output file and no
  registry row. Prove the two-page test fails with a strategy that draws only
  the first stamp.
- No UI change. Device check: a normal signature save on A065.

### Slice 2 - Text stamp rendering and date format

- Domain: `DateStampFormat.today(locale, clock, zone)` (java.time, JVM-tested
  for all 8 languages, four-digit year, fixed clock and zone, a date near
  midnight across zones); `TextStampSpec` (CR/LF to space, edge trim, 80 code
  points, empty = not placeable).
- Data: `TextStampRenderer` - transparent ARGB bitmap at a fixed render height,
  black, system sans, metric-based padding; returns its aspect ratio. Check mark
  uses the same renderer with "✓".
- Repository maps `StampContent.Text` through the renderer.
- Tests: JVM spec tests (pasted newlines, inner spaces, 80 code points with
  emoji/combining marks, whitespace-only); androidTest renders "Zażółć gęślą
  jaźń", "Größe", "Ação", a long 80-character line and a missing glyph, and
  asserts no clipped rows at the top/bottom and a stable aspect. A save with a
  text stamp **next to a signature**, called through the repository, is
  re-rendered and the text's bounding box checked. The size cost per text stamp
  is **measured** here (`in_kb`/`out_kb`) and recorded in Status; until then it
  is a hypothesis.
- Still no UI.

### Slice 3A - Extract placement state out of the ViewModel

- Move element state and operations out of `SignDocumentViewModel` into a pure
  `SigningElementsReducer` (successor of `SigningPlacementReducer`, which moves,
  not retyped). Behaviour unchanged; existing reducer tests move with the code
  unchanged and stay green.

### Slice 3B - Several elements in the signing state

- State: ordered `elements: List<SigningElement>` (id, content, placement,
  aspect), `selectedElementId`; the signature is the element with `Signature`
  content. Clamping uses each element's aspect ratio and the readability floor.
  Add (on top) / edit / remove / select / move / resize; limits enforced.
- Persistence: the signature's placement keeps today's `SavedStateHandle`
  behaviour; text elements are session-only.
- Tests (JVM): add text keeps signature; new element on top; edit keeps order;
  topmost wins on overlap; remove selected clears selection; resize clamps by
  own aspect and the floor; field suggestion still applies to the signature
  only; limit reached disables add; a ViewModel recreated with the same
  `SavedStateHandle` after simulated process death has no text elements, no
  crash and the signature placement as today.

### Slice 4A - Split `SignatureActionsPanel.kt`

- Split by concern (source panel, bottom actions, save button, promote toggle)
  before adding anything. No behaviour change; existing Compose tests green.

### Slice 4B - UI: Add action, text dialog, multiple frames

- One **Add** action (icon + label) in the placement-phase bar, visible only
  once a signature is placed; it opens a small menu: Text, Date, Check mark.
  Save stays the single primary action.
- `StampTextDialog` on `BeamDialog`, following `DetailRenameDialog`: field,
  Cancel/OK, OK disabled for empty text, prefilled for Date and for Edit, no
  autofill hints; report whether no-personalized-learning can be set.
- `SignatureOverlay` draws one frame per element on the viewed page in list
  order; only the selected one shows the handle bar. Signature handle: Change
  (as today); text/date handle: Edit, Remove; check handle: Remove.
- New strings in all 8 languages (`values`, `-pl`, `-de`, `-es`, `-fr`, `-it`,
  `-nl`, `-pt`), apostrophes escaped, German with real umlauts.
- Tests: Compose tests for Add -> menu -> dialog -> OK -> frame, Edit reopens
  with the text, Remove, selection switch, overlap selects topmost; TalkBack
  semantics; reachability (squeeze) for the bar, menu and dialog at 200% font,
  German, narrowest width, 48 dp targets.

### Slice 5 - Save everything, device QA

- Save passes all elements to the use case; the use case still refuses a list
  without exactly one signature.
- Device QA on A065, numbered steps with a code word: pl and de, 100/150/200%
  font, portrait PDF, rotated PDF, scanned PDF, multi-page with elements on two
  pages, overlapping elements, TalkBack move/resize without drag, rotation
  keeps elements, the copy opened in the two named external readers.
- The QA record names the code word, app version, device model/API and commit
  hash; then tag `device-ok/<date>-fill-and-sign-lite` on that commit.

### Later (not in this plan)

- D2b: a copy without signature with an honest "edited" kind.
- Field hint: OCR finds "Data/Datum/Ort/Miejscowość" near a line and offers the
  date/text there (same pattern as `SignatureFieldKeywords` + field suggestion).
- Multi-line text, colour, "✗", more element types in the Add menu.

## Risks

- **Signature regression in Slice 1.** The save path is rewritten under a
  shipped feature. Mitigation: Slice 0B characterization stays as the
  regression test; the contract is same strategy path, page count, naming,
  outcome mapping, page geometry and a visually equivalent render, not
  byte-identical files (PDFBox may renumber objects and change metadata).
- **Partial output with several stamps.** Mitigation: register only after the
  output is complete; delete it on every failure; tested in Slice 1.
- **Reducer generalisation** can change how the signature clamps if the aspect
  source changes. Mitigation: moved tests stay unchanged and green (3A before
  3B).
- **Size gates**: two files are at the edge; 3A and 4A extract before adding.
  No new baseline entries.
- **Bitmap text is not searchable** (D3a). Accepted for Lite and recorded in
  the Roadmap's searchable-PDF item.
- **File size per text stamp** is unmeasured; Slice 2 measures it.
- **IME learning** cannot be fully controlled by the app; documented, not
  promised.
- Rollback: every slice reverts on its own; nothing writes a new database
  column or file format.

## Verification

Per slice: scoped compile while iterating, then the full gate before calling the
slice done:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode kotlin
```

Slices 0B, 1 and 2 also run the `:data:signatures` androidTests, 4A/4B the
`:feature:signatures` androidTests, on the connected phone; 4B runs the ui gate
before its PR. Slice 0A runs `-Mode docs`.

## Status

| Slice | State |
|-------|-------|
| 0A | done 2026-10-17 (docs only) |
| 0B | done 2026-10-17: `SignedCopySaveCharacterizationTest` (`:data:signatures` androidTest, A065 4/4). Covers the stamping half (`signWithFallback` + real strategies): path Overlay for portrait/landscape/rot 90, RasterFallback for encrypted (output unencrypted, rotation 0, visible size in points); re-render box, upright two-tone check, unsigned page blank. Proven to fail with raster y flipped and overlay rotation ignored. Registrar outcome mapping stays with `SignedCopyRegistrarTest` (JVM). |
| 1 | done 2026-10-17: `PlacedStamp`/`StampContent`/`StampLimits` (domain), use case owns exactly-one-signature (else `SignatureMissing`) and limits (else `InvalidPlacement`, before the repository); strategies take `List<StampSource>` decoded one at a time and recycled; `StampBitmapLoader`, `SignedCopyValidation`, `signIntoOutputOrDelete`. A text stamp is refused (`SaveFailed`) until Slice 2's renderer. A065: `:data:signatures` androidTests 24/24 incl. 0B; `MultiStampSigningTest` 7/7 fails with strategies drawing only the first stamp. No repository-level device test for "no registry row": register runs only after a returned stamp (structural). Device check 2026-10-17 on A065 (685a5078): normal signature save ok, logcat `signing_strategy_overlay`, 1 page. |
| 2 | done 2026-10-17: `TextStampSpec` (CR/LF to space, edge trim, 80 code points without splitting a surrogate pair, `CHECK_MARK`) and `DateStampFormat` (localized SHORT pattern, every year run outside quotes forced to `yyyy`, explicit `Clock` + `ZoneId`) in domain, JVM-tested for all 8 languages and midnight across zones; `TextStampRenderer` (black system sans at 96 px, height from the font's top/bottom metrics, grown only by a glyph that reaches past them; `layout()` gives the aspect without a bitmap); `StampBitmapLoader` renders `Text` at draw time (the `SaveFailed` branch is gone); the use case also refuses text `TextStampSpec.isPlaceable` rejects (`InvalidPlacement`). A065: `:data:signatures` androidTests 32/32 incl. `TextStampRendererTest` (5, also checks the device ICU date patterns) and `TextStampSaveTest` (text + signature through loader and both strategies, re-rendered boxes). The no-clipping test fails with a renderer that sizes by ascent/descent without padding (stacked accents "Ể Ǻ Ẫ"). Measured size cost on a blank A4 page, overlay, text box 35 % of page width: signature only 1.3 KB, + date 5.9 KB (~4.6 KB per date stamp), + 80-character line 5.6 KB (downscaled to the 240 dpi cap), + check mark 2.8 KB. Not through `PdfSigningRepository` itself (same 36-method fake limit as 0B). |
| 3A | done 2026-10-17: `SigningPlacementReducer` moved to `SigningElementsReducer` (git rename, bodies unchanged) and gained the page-change, page-aspect, move and resize transitions the ViewModel computed itself; `SigningPlacementStore` is now the only reader/writer of the three `SavedStateHandle` keys; the ViewModel's single `commit()` persists and publishes whatever the reducer returns (`null` = no write). `SignDocumentViewModel` 358 -> 326 lines, 7 deps. There was no separate reducer test class: the reducer is pinned through `SignDocumentViewModelTest`, whose 20 tests are unchanged and green. Added `page and placement survive a ViewModel recreated after process death`, proven to fail when `commit()` skips the store (no existing test did). |
| 3B | done 2026-10-17: the signature keeps its per-page `placementByPage` (persisted exactly as before, it follows the page shown); added text/date/check elements are a session-only `addedElements` list with `selectedElementId` and a monotonic `nextElementId`; `elements` exposes both in stacking order (signature at the bottom, then additions in the order added) and `canAddElement` asks `StampLimits.canAdd`. `SigningElementsReducer` adds add (on top, selected, just above the signature on the page shown) / edit (same id, order, kind, position and rendered height) / remove (not the signature) / select / select-at (topmost hit) / place / move / resize; text goes through `TextStampSpec.normalize` + `isPlaceable`. `SignatureScalePolicy` takes `StampSizeBounds` (default `Signature` = the old range, so signature maths is unchanged; `Text` = no width range, readability floor 1.2 % of page height, cap 12 %, default 1.8 %, max width the page minus margins). The aspect comes from the new domain contract `TextStampMeasurer`, implemented by `TextStampRenderer` and bound in `SignaturesBindingModule`. `StampContent.Text.toString()` redacts the text. ViewModel 362 lines / 8 deps (at the limit). `SignDocumentElementsTest` (13) covers the plan's list plus normalization, no-add-without-signature, the toString redaction and that nothing reaches `SavedStateHandle`; resize-by-own-aspect and topmost-wins proven to fail when broken. Not done here: re-clamping text elements when the page aspect arrives after they were added (no UI can add before the page renders; revisit in 4B). |
| 4A | done 2026-10-17: `SignatureActionsPanel.kt` (394 lines) split by concern with bodies moved verbatim (scripted, every removed non-import line re-added unchanged): `SignatureActionsPanel.kt` keeps only the docked `SignatureActionBar` (84), `SignatureSourcePanel.kt` the source sheet content and panel (154), `SignatureBottomActions.kt` Cancel/Save layout with its label measuring (121), `SignatureSaveButton.kt` (46), `SignaturePromoteToggle.kt` (49). Only imports changed (the unused `contentDescription` and `BeamAdaptiveContent` imports dropped). No behaviour change; the existing `:feature:signatures` androidTests (`SignatureBottomActionsLabelsInstrumentedTest`, `SignatureHandleBarInstrumentedTest`, `SigningSessionKeyInstrumentedTest`) are unchanged and green on A065 (28/28). |
| 4B | done 2026-10-17: one **Add** text button (icon + label) in the placement bar, shown once a signature is placed, opens a `BeamDropdownMenu` with Text, Date, Check mark; Save stays the only primary action; at the `StampLimits` Add is disabled and a line says why. `StampTextDialog` on `BeamDialog` (field, Cancel/OK, OK disabled while `TextStampSpec.normalize` leaves nothing, input capped as typed by the new `TextStampSpec.capLength`, no autofill hints, no own `securePolicy`); Date opens prefilled with `DateStampFormat.today(app locale, Clock.systemUTC(), ZoneId.systemDefault())`; the request holds only an element id, never text, and lives in plain `remember` like the draw dialog. `SignaturePlacementFrame` became `SigningElementFrame` (git rename): one frame per element on the page in stacking order, so the topmost takes the touch; touch-down selects, an unselected element only moves (no resize from a hidden knob); selection frame and handle only on the selected element, and with nothing selected that is the signature, as before. Handle: signature Change, text/date Edit + Remove, check Remove (`SigningHandleBar` with worded actions; `SignatureHandleBar` keeps its API). `SignaturePageFrame` carries `StampSizeBounds`, so pinching text is not pulled into the signature's width range. TalkBack: per element description (text/date read with their content, check by name), selected state, select on double tap, move/resize custom actions. The image inside a text frame is the save renderer's own bitmap through the new domain contract `TextStampPreviewRenderer` (PNG, rendered on `Dispatchers.Default` in `TextStampRenderer`), decoded by `TextStampImageUseCase`, which replaced the ViewModel's `TextStampMeasurer` dependency (still 8 deps, 366 lines). 25 strings in all 8 languages. Tests: `SigningElementsInstrumentedTest` (10: Add -> menu -> dialog -> frame, whitespace, date prefill, Edit, Remove, check mark, selection switch by touch, overlap topmost, limit, TalkBack move/resize) and `SigningAddElementReachabilityInstrumentedTest` (pl/de x 1/1.5/2x at 320 dp: Add, menu rows, dialog buttons, Edit/Remove handle keep 48 dp, stay in the column, Add label whole); A065 `:feature:signatures` androidTests 56/56. Proven red: elements drawn in reverse order (overlap), touch-down not selecting (selection switch, TalkBack), Add without its 48 dp minimum (1x). Decided: no re-clamp when a page aspect changes - every element clamps against its own page whenever it is moved, and Add needs a rendered page. Findings: Compose `KeyboardOptions` cannot ask the IME for `IME_FLAG_NO_PERSONALIZED_LEARNING` (only `PlatformImeOptions.privateImeOptions`), so the field does not set it; leaving Compose for one field was not worth it. **Save still stamps the signature only until Slice 5.** |
| 5 | save done 2026-10-17, device QA pending: `SignDocumentViewModel.saveSignedCopy` passes `SignDocumentUiState.elements` as stamps - the signature where it sits on the page shown, then text, date and check mark in the order they were added, which is the stacking order the surface draws; `SaveSignedCopyUseCase` is unchanged and still refuses a list without exactly one signature. JVM test `save passes text, date and check mark beside the signature in stacking order` (contents and placements in order); proven red against the signature-only save. Device QA 2026-10-17, code word STEMPEL, all steps ok: BeamDocs 1.0.0 (1) debug, A065 API 36, commit `0da49168` - portrait, rotated and scanned PDF, multi-page with elements on two pages, overlap order, rotation before save, TalkBack move/resize, pl/de at 150/200% font, copy opened in the Google Drive PDF viewer. Not done: the second, independent external reader (no independent reader on the device; the copy was not pulled to a desktop reader). Product feedback from this QA (signature required, a new copy per save, no re-edit) is answered by the revision proposal on `codex/fill-and-sign-revision-plan`, not by this slice. |
