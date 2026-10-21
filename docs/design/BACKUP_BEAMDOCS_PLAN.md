# BeamDocs — Backup BeamDocs for ordinary users

**Status (docs audit 2026-10-21):** historical. Implemented (sections marked
"Status: implemented 2026-08-12"). Current contract:
`BeamDocs_Project_Memory.md` -> Backup and restore and
`BeamDocs_Security_Privacy_Architecture.md`.

Revised 2026-08-12 after a code-assisted audit of the original draft. Changes
against that draft are marked **[REVISED]**, dropped items **[DROPPED]**, and
newly required work **[NEW]**.

## Summary

One primary path: the user taps **Backup BeamDocs**, produces an encrypted copy
of the whole library, and after a reinstall taps **Przywróć z kopii BeamDocs**
to get documents and folders back.

The file format stays `.bdbak`, but the extension is secondary in the UI. The
product term is **Backup BeamDocs**. Folder PDF copies remain an advanced
option: plain readable PDFs outside the app, not a full library backup.

Findings from the code audit that reshape the slice order:

1. Document titles, folder names and reminder titles **cannot** go into the
   `.bdbak` manifest — the manifest is written in cleartext. They go into a
   dedicated encrypted entry instead.
2. Backup and restore are fully in-memory today, and they run in
   `viewModelScope`. That is tolerable while `.bdbak` is a secondary feature; it
   is not tolerable once it becomes the recommended path. Streaming plus a
   worker is now Slice 0, ahead of everything else.
3. The password dialog has no confirmation field. On the primary path, a typo
   silently produces an archive that can never be opened — the worst possible
   failure for a feature whose entire purpose is not losing data.
4. Folders and favorites cannot be restored at all until
   `RestoredDocumentWrite` is extended; it currently drops both.

## Non-negotiable constraints found in the code

These outrank the product goals. Any slice that violates one is wrong.

| Constraint | Where | Why |
| --- | --- | --- |
| Header and manifest are stored as plaintext JSON | `BdbakArchiveCodec.build()`, [BdbakFormat.kt:65](../../data/backup/src/main/java/com/rafaelpaula/beamdocs/backup/data/BdbakFormat.kt) | Only entry payloads are AES-GCM encrypted. Anything put in the manifest leaks to any app that can read the SAF folder. |
| The whole manifest is already authenticated | `aadFor()` = `headerAad + manifestAad + entry`, [BdbakFormat.kt:421](../../data/backup/src/main/java/com/rafaelpaula/beamdocs/backup/data/BdbakFormat.kt) | Tamper detection exists. Confidentiality does not. Do not confuse the two. |
| `validateManifest` requires an exact `schemaVersion` match | [BdbakFormat.kt:177](../../data/backup/src/main/java/com/rafaelpaula/beamdocs/backup/data/BdbakFormat.kt) | Unlike `formatVersion`, which accepts a range. Bumping the manifest schema breaks every existing user file. |
| `MAX_ENTRY_COUNT = 2000`, `MAX_ENTRY_BYTES = 500 MB`, `MAX_ARCHIVE_BYTES = 2 GB` | `BdbakFormatLimits`, [BdbakFormat.kt:27](../../data/backup/src/main/java/com/rafaelpaula/beamdocs/backup/data/BdbakFormat.kt) | The 2 GB archive limit is far above the real Android heap. Limits need user-visible errors, not `OutOfMemoryError`. |
| Restored documents intentionally bypass the Free cap | `DocumentCreationCapacity.kt` KDoc, [DocumentCreationCapacity.kt:3](../../domain/documents/src/main/java/com/rafaelpaula/beamdocs/documents/domain/repository/DocumentCreationCapacity.kt) | "Pending review rows and restored documents intentionally do not use it." This is a recorded decision, not an oversight. |
| Folder names are unique, case-insensitive | `countByNameIgnoreCase` + SQLite unique constraint, [FoldersRepositoryImpl.kt:43](../../data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/repository/FoldersRepositoryImpl.kt) | Duplicating folders on restore would mean working around the app's own invariant. |
| `MAX_FOLDER_NAME_LENGTH = 32` | [FolderItem.kt:31](../../domain/folders/src/main/java/com/rafaelpaula/beamdocs/documents/domain/model/FolderItem.kt) | Any name-mangling scheme has to fit inside this. |
| Reminders are coupled to WorkManager | `WorkManagerReminderScheduler`, `DocumentReminder.reminderId: String` | Restoring rows without rescheduling produces silent dead reminders. Notification semantics is a protected area. |
| OCR enqueue after restore already exists | `enqueueOcrBestEffort`, [CommitBdbakRestoreUseCase.kt:102](../../data/backup/src/main/java/com/rafaelpaula/beamdocs/backup/data/usecase/CommitBdbakRestoreUseCase.kt) | This is a regression to protect, not new work. |
| Backup and restore run in `viewModelScope` | `createEncryptedBackup` / `restoreEncryptedBackup`, [SettingsViewModel.kt:492](../../feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/ui/SettingsViewModel.kt) | Leaving the screen clears the ViewModel and kills a multi-minute operation mid-write. |
| `RestoredDocumentWrite` carries no `folderId` and no `isFavorite` | [DocumentsRepository.kt:146](../../domain/documents/src/main/java/com/rafaelpaula/beamdocs/documents/domain/repository/DocumentsRepository.kt), `saveRestoredDocumentsAtomically` [DocumentsRepositoryImpl.kt:251](../../data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/repository/DocumentsRepositoryImpl.kt) | Folders and favorites cannot be restored without extending this contract. |
| Documents are encrypted at rest; readable copies land in `cacheDir` | `EncryptedSecureDocumentStore.prepareReadablePdf`, `DocumentEnvelopeCipher` (`BDPDF1` / `BDPDF2`) | Backup reads plaintext temp copies. Only one may exist at a time, and disk space must be checked. |
| `getDocuments()` excludes pending drafts (`isPending = 0`) | [DocumentsDao.kt:19](../../data/documents/src/main/java/com/rafaelpaula/beamdocs/documents/data/local/DocumentsDao.kt) | Intended: unreviewed scan drafts are not backed up. State it, do not "fix" it. |
| `data:backup` already depends on `:domain:folders` and `:domain:documents` | `data/backup/build.gradle.kts` | Folders and reminders are reachable without a new module edge. `DataBackupModuleBoundaryTest` still forbids feature/UI imports and classes declared in `backup.domain`. |

## Prerequisite P — Unblock `:data:backup` tests **[NEW]**

Not a slice. A technical prerequisite that carries no product change and must
land before Slice 0, in its own commit — otherwise no test in this plan can be
measured, and any "tests pass" claim about streaming or hardening is false.

`:data:backup:testDebugUnitTest` does not compile on this branch. Verified
2026-08-12:

```
e: CommitBdbakRestoreUseCaseTest.kt:239 Class 'FakeDocumentsRepository' is not
   abstract and does not implement abstract member 'saveDocument'.
e: CommitBdbakRestoreUseCaseTest.kt:252 'saveDocument' overrides nothing.
e: CommitBdbakRestoreUseCaseTest.kt:289 'saveSignedCopy' overrides nothing.
```

The fake drifted from the `DocumentsRepository` contract. Realign it, change
nothing else. Slice 3 extends `RestoredDocumentWrite` and will touch this fake
again — that is expected, and is not a reason to fold the two together.

## Slice 0 — Streaming, limits and hardening **[NEW]**

Blocks every other slice. Without it, the plan promises a whole-library backup
that OOMs on a realistic library.

Today `RunEncryptedBackupUseCase` reads every PDF into an in-memory `entries`
list, `BdbakArchiveCodec.build()` assembles a second full copy in a
`ByteArrayOutputStream`, and a third copy goes to `openOutputStream`. Restore is
symmetric: `readBdbakArchiveBytes()` loads the entire file into memory and
`BdbakRestoreStager` decrypts *all* entries before the commit step.

- Stream the archive entry by entry on write; never hold more than one document
  payload plus its ciphertext in memory. `BdbakArchiveCodec.build()` must be
  refactored into a writer over an `OutputStream`, and `parse()` into a
  sequential reader.
- **Sizes must be known before encryption.** The format writes header, then
  manifest, then entries; `aadFor()` binds the exact manifest bytes into every
  entry's AAD, and `BdbakRestoreStager` rejects any entry whose plaintext length
  differs from `manifestEntry.byteSize`. So the manifest — including each
  entry's exact plaintext size — has to be serialized before the first byte is
  encrypted. Do **not** solve this by decrypting every document twice or by
  caching the whole library in plaintext. Add a `plaintextSizeOf(path): Long?`
  to `SecureDocumentStore`: the envelope overhead is fixed per version
  (`BDPDF1` = magic 6 + nonce 12 + tag 16; `BDPDF2` additionally carries the
  wrapped DEK and a second nonce), so pass 1 is a cheap `length()` and a magic
  check. `core:storage` owns that knowledge; `data:backup` must not hardcode it.
- Ciphertext length under `AES/GCM/NoPadding` is deterministic
  (plaintext + 16 B tag), so the length prefix can be written before streaming
  the payload. Nothing about the format blocks streaming.
- Stage decrypted entries on disk (app cache) instead of in RAM, and wipe the
  staging directory in `finally` on every path.
- Read source documents one at a time through `withReadablePdf` /
  `openReadablePdfScope`; each call decrypts into `cacheDir`, so never hold more
  than one open scope. Check free space before starting and fail with a clear
  message instead of dying halfway.
- **[NEW] Move the operation off `viewModelScope`.** Today
  `SettingsViewModel.createEncryptedBackup` runs in `viewModelScope`, so
  navigating away from Settings cancels a backup mid-write. Use WorkManager —
  `data:backup` already has `hilt-work` and an `AutoBackupWorker` precedent —
  with progress surfaced back to the screen.
- **[NEW] The password must never leave the process.** It cannot go into the
  `WorkRequest` input `Data`, into DataStore, or into any log. That bounds what
  "survives leaving Settings" can mean, and the plan must say so explicitly:
  - the operation continues only while the process lives;
  - after process death the worker terminates without retry;
  - the partial temp file is deleted on the next launch;
  - the user starts the backup again.

  Without this, "backup survives leaving Settings" is a promise the design
  cannot keep. The mechanism has to be spelled out before implementation,
  because `AutoBackupWorker` solves none of it — it backs up plain PDFs and
  never handles a password:

  - a **process-local password provider**: an in-memory map from work id to
    `WipeablePassword`, populated when the user confirms the dialog, read once
    by the worker, and wiped in `finally` on every exit path;
  - the worker looks the password up by work id at `doWork()`;
  - **no password found → `Result.failure()`, never `Result.retry()`.** After a
    process restart the map is empty by construction, so a retry could only spin
    forever;
  - `WorkRequest` input `Data` carries **only the work id**. The destination SAF
    URI lives in the same process-local registry as the password, not in `Data`
    — `Data` is persisted by WorkManager, and a document URI is exactly the kind
    of path this project keeps out of durable storage and logs;
  - on failure or process death, the temp file is deleted at next launch and the
    user is told the backup did not finish.
- **[NEW] Validate the whole crypto header on parse, not just `iterations > 0`.**
  `validateHeader` ([BdbakFormat.kt:163](../../data/backup/src/main/java/com/rafaelpaula/beamdocs/backup/data/BdbakFormat.kt))
  accepts any positive iteration count, so a crafted header can demand
  `Int.MAX_VALUE` PBKDF2 iterations and hang the app before a single byte is
  decrypted. Reject, as an invalid file:
  - `kdfAlgorithm` other than the supported `PBKDF2_HMAC_SHA256`
    (today only non-blank is checked, and the value is otherwise ignored);
  - `iterations` outside the supported range — the calibrator's 120k–600k band,
    widened only as far as archives actually written by shipped versions
    require;
  - `saltBytes` outside a sane range;
  - a decoded salt whose real length disagrees with `saltBytes`;
  - an `archiveNonce` whose decoded length is not 12 bytes (today only
    non-blank is checked);
  - `kdfParams.version` other than the supported one.

  This is a standalone hardening fix and does not depend on the product work.
- **[NEW] Reserve an entry slot for the workspace payload — the document cap is
  1999, not 2000.** `MAX_ENTRY_COUNT = 2000` counts *all* archive entries, and
  `workspace_metadata` takes one, so a v1-workspace backup admits at most
  **1999 documents**. **Decision: cap documents at `MAX_ENTRY_COUNT - 1` rather
  than raising the constant** — the limit exists to bound parser work, and
  moving it for a product reason would blur that. Every mention of the limit,
  the user-facing "too many documents" copy in Slice 2, and the boundary tests
  must use 1999/2000 consistently: 1999 documents succeed, 2000 fail with the
  dedicated error.
- Write to a temporary file in the target folder and rename on success. Today an
  interrupted write leaves a corrupt `.bdbak` under the final name, which the
  user will believe is a valid backup.
- Turn the format limits into distinct, user-visible errors: too many documents
  (more than 1999, see the entry budget below), single document too large,
  library too large. `OutOfMemoryError`
  must never surface as the generic `Nie udało się utworzyć kopii`.
- Progress and cancellation: the operation is multi-second (calibrated PBKDF2
  targets ~500 ms alone, plus hundreds of MB of I/O). Define what happens when
  the screen is closed mid-run.

Verification: unit tests on the streaming codec round-trip; a large-library test
that would have OOM'd under the old path; interrupted-write test asserting no
final-name file is left behind.

## Slice 1 — Workspace payload **[REVISED]**

Original draft put names, folders, favorites and reminders into the manifest and
bumped the manifest schema. Both parts are replaced.

- Workspace metadata goes into a **dedicated encrypted entry**, encrypted like
  any document payload: `ref = "workspace_metadata"`, `kind = "workspace_v1"`,
  payload = JSON. It contains:
  - document titles, creation dates, page/file metadata;
  - folders (name, `isPinned`, stable ref) and document-to-folder assignment;
  - favorites;
  - reminders / due dates.
- The manifest stays technical: refs, kinds, byte sizes, timestamps. **No
  user-derived strings.**
- `BDBAK_MANIFEST_SCHEMA_VERSION` stays at `1`. **[REVISED]** Because the new
  data is an entry and not a manifest field, no schema bump and no
  `validateManifest` range change is needed, and old files keep working by
  construction.
- Restore of an archive without a `workspace_metadata` entry falls back to
  today's behavior (PDFs only). That is the backwards-compatibility story.
- Not in v1: OCR text, Smart metadata / entity values, signatures, app settings,
  billing/Pro, DataStore dump.
- `folderRef` on document entries currently carries the raw `folderId`. Switch to
  a ref that is stable inside the archive and resolved through the workspace
  payload.
- **[NEW]** The backup source is `getDocuments()`, which filters `isPending = 0`.
  Pending scan drafts are therefore excluded — correct, and worth stating in the
  plan so nobody "fixes" it later.
- **[NEW]** Reminders come from `observeCommittedReminders()`; pending reminders
  are excluded for the same reason.

Tamper handling needs no new mechanism **for v2 archives**: `aadFor()` binds the
full manifest bytes into every entry's AAD, so manifest tampering fails
decryption.

**[NEW] v1 archives are weaker and must be labelled as such.** For
`formatVersion == 1`, `aadFor()` returns `headerAad` only — the manifest is not
covered. A v1 file's manifest can be edited without breaking decryption; only
`byteSize` changes are caught, indirectly, by the stager's size check. Since
`BDBAK_MIN_SUPPORTED_FORMAT_VERSION = 1` keeps those files readable, state the
limitation in this document, keep every new backup at v2, and never let workspace
metadata be read from a v1 archive.

- **[NEW] Snapshot consistency. Decision: one consistent metadata snapshot,
  taken before PDF streaming begins.** Documents, folders and reminders come
  from three separate sources that the user can change mid-run. A document
  created after the snapshot simply belongs to the next backup. Three
  independent reads would produce archives whose manifest disagrees with its own
  payload, and an intermittent bug report nobody can reproduce.

  **[NEW] This needs a new abstraction; today's repositories cannot deliver it.**
  `DocumentsRepository`, `FoldersRepository` and `DocumentRemindersRepository`
  each expose independent `Flow`s that the caller collects with `first()`, so
  three `first()` calls are three separate reads at three separate moments.
  Add a `BackupSnapshotRepository` — domain interface, implementation in
  `data:documents` where `AppDatabase` lives — with a single
  `suspend fun snapshot(): BackupWorkspaceSnapshot` that reads documents,
  folders and committed reminders inside one `AppDatabase.withTransaction`.
  `data:backup` consumes only that interface. `FoldersRepositoryImpl` already
  uses `withTransaction`, so the pattern exists in the module.

  **[NEW] What happens when a PDF disappears between snapshot and streaming.**
  The manifest is built from the snapshot and declares an exact `byteSize` per
  entry, so a document that vanishes mid-run would leave a declared entry with
  no payload — which the stager rejects as `ENTRY_MISMATCH`, i.e. a silently
  unusable archive. The rule:
  - a **pre-pass** immediately before writing the manifest resolves every
    snapshot document to a readable file and its plaintext size; anything
    missing, unreadable or oversized is dropped there and counted as `skipped`,
    exactly as today, and never enters the manifest;
  - a failure **after** the manifest is written aborts the whole backup, deletes
    the temp file, and reports the generic create failure. No half-valid archive
    is ever left behind.

## Slice 2 — Creating a Backup BeamDocs

- `Utwórz backup BeamDocs` builds a workspace snapshot from documents, folders
  and library organization.
- Writes a new encrypted `.bdbak` into the remembered backup folder, via the
  temp-file-then-rename path from Slice 0.
- The user supplies a password on every run; the password is never stored.
- **[NEW] Add a password confirmation field on create.**
  `EncryptedBackupPasswordDialog` currently has a single field with a minimum of
  8 characters ([BackupSettingsScreen.kt:442](../../feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/ui/BackupSettingsScreen.kt)).
  A typo produces an archive that nobody — including the user — can ever open,
  and the mistake surfaces months later, after a reinstall. Confirmation field
  on create only; restore keeps a single field. Optionally a reveal toggle.
  Known limitation to accept, not fix here: the dialog holds the password in a
  Compose `String`, which cannot be wiped the way `WipeablePassword` wipes its
  `CharArray`.
- **[NEW] Human-readable file name.** `defaultBdbakFileName()` produces
  `beamdocs-1723449600000.bdbak`. For the primary user path this should be a
  date, e.g. `BeamDocs-2026-08-12.bdbak`, with a numeric suffix on collision.
- **[NEW] SAF flow changes with the remembered folder.** Today the screen uses
  `ACTION_CREATE_DOCUMENT`, so the system picks the location and resolves name
  collisions. Writing into a remembered tree means owning both: create under a
  temporary name, then `DocumentsContract.renameDocument` on success, and handle
  an existing same-day file explicitly.
- On success, record last-backup status: date, document count, outcome, and
  "some documents skipped" when applicable.
- UI messages stay plain:
  - `Kopia zapasowa BeamDocs ukończona.`
  - `Niektóre dokumenty nie zostały skopiowane.`
  - `Nie udało się utworzyć kopii. Sprawdź folder i spróbuj ponownie.`
- **[NEW]** Distinct copy for the format limits, e.g. `Biblioteka jest za duża,
  aby zmieścić się w jednej kopii.` A generic failure on the 2000th document is
  a support ticket waiting to happen.

## Slice 3 — Restoring a Backup BeamDocs **[REVISED]**

Split into four steps that land and are verified separately, instead of one
undifferentiated slice.

**3a — Documents and titles.** Restore replaces
`BdbakRestoreCommitNamePolicy.uniqueRestoredName`, which today produces
`Restored document_12_pdf.pdf`, with the title from the workspace payload,
deduplicated through the existing `FileNamingUtils.getUniqueName`.

**[NEW] Prerequisite for 3b and 3c:** `RestoredDocumentWrite` has no `folderId`
and no `isFavorite`, and `saveRestoredDocumentsAtomically` silently drops both
when it maps to `DocumentEntity`. Extend the domain contract and the mapping
first, otherwise folders and favorites cannot be restored inside the atomic
insert and would need a second, non-atomic pass.

**3b — Folders, merged by name. [REVISED]**

- Normalize the archived name with the **same** normalization as `createFolder`
  (`trim()` + `replace(Regex("\\s+"), " ")`) before comparing; otherwise
  `"Faktury "` and `"Faktury"` diverge and the insert throws
  `FolderAlreadyExists`.
- Match case-insensitively, consistent with `countByNameIgnoreCase`.
- Match found → assign documents to the existing folder and **do not touch its
  `isPinned`**. The user may have deliberately unpinned it; a month-old archive
  must not undo that.
- No match → `createFolder`, then apply the archived `isPinned` through
  `setFolderPinned` for newly created folders only.
- Empty name, name longer than 32 chars, or any other `createFolder` rejection →
  the document lands as **Unfiled** and the restore continues.

**3c — Favorites.** Straightforward flag restore on the newly created rows.

**3d — Reminders. [NEW]** Restoring rows is not enough: reminders must be
rescheduled through `ReminderScheduler.schedule`, and overdue due dates need an
explicit rule. Firing an immediate notification for an invoice that was due a
year ago is the wrong outcome — restore the row, skip the schedule for anything
already past due. **Approved 2026-08-12** — notification semantics is a
protected area, and this is the sign-off for exactly this rule: the row is
restored so the user can see the due date in the app, and no notification fires
for a date that has already passed.

`DocumentReminder.reminderId` is a `String` used as the WorkManager unique name.
Restore must **generate fresh ids** rather than reuse the archived ones — the
document ids change anyway, and reusing an id would collide with a reminder that
already exists in the current library. Write through `upsertReminder`, then
schedule.

**Cross-cutting rules.**

- Restore always merges as new; it never overwrites the current library.
- **[REVISED] Folders and documents commit in one transaction. Rollback is
  dropped.** Folders go through `FoldersRepository`, documents through
  `saveRestoredDocumentsAtomically` — two transactions, so a failure between
  them leaves empty folders that appeared out of nowhere. An earlier revision of
  this plan chose to roll those folders back. That is wrong, because of a race
  the rollback cannot see: between folder creation and the failed document
  insert, the user can file a freshly scanned document into one of those new
  folders. Rollback would then delete a folder the user is already using.

  **Decision: commit folders and documents in a single Room transaction.** With
  no window between the two, the race disappears and nothing needs undoing.
  Shape it as one write method owned by `data:documents`, where `AppDatabase`
  lives — symmetric with `BackupSnapshotRepository` on the read side:

  ```kotlin
  suspend fun saveRestoredWorkspaceAtomically(
      folders: List<RestoredFolderWrite>,
      documents: List<RestoredDocumentWrite>,
      reminders: List<RestoredReminderWrite>
  ): RestoredWorkspaceIds
  ```

  Two notes on the mechanics:
  - Do **not** add `createFolderWithoutTransaction`-style variants to
    `FoldersRepository`. Room's `withTransaction` nests: an inner call joins the
    outer transaction through the coroutine context, so existing repository
    methods can be reused inside the outer transaction unchanged.
  - Do **not** hand `AppDatabase` to `data:backup`. Keep the transaction behind
    the repository boundary; `data:backup` passes data in and gets ids back.
  - Keep all file work — `createDocumentFile`, `validatePdf`,
    `generateThumbnail`, `securePdf` — **outside** the transaction, exactly as
    `CommitBdbakRestoreUseCase` does today. The transaction covers row writes
    only and stays short. Files that were already written when the transaction
    fails are cleaned up by the existing `cleanupArtifacts` path.
- **[NEW] Restore never auto-retries. Decision, single option, no fingerprint.**
  If the process dies after the atomic insert but before the outcome is
  recorded, a WorkManager retry would import the whole library a second time.
  So restore work returns `Result.failure()` and never `Result.retry()`, and a
  user-initiated re-run is a plain new operation with no deduplication against
  earlier runs — consistent with merge-as-new, which already tolerates the user
  restoring the same archive twice on purpose. Archive-fingerprint idempotency
  is explicitly **not** part of v1; it would need durable state about past
  restores, which is a bigger design than the problem justifies.
- **[REVISED]** All-or-nothing applies to *password, archive integrity and the
  prepare stage* — those never modify current data. It does **not** apply to
  soft metadata mismatches: one unusable folder name, coming from an older app
  version with different rules, must not abort a whole restore.
- **[REVISED]** OCR re-enqueue after restore already exists in
  `CommitBdbakRestoreUseCase`. Keep it working; do not rebuild it.
- **[NEW]** Restored documents do **not** go through
  `autoBackupScheduler.enqueueNewPdf`, unlike every other creation path
  (`saveRestoredDocumentsAtomically` has no scheduler call). Consequence: after a
  restore, the PDF auto-copy folder does not contain the restored documents. This
  is probably deliberate — avoiding a several-hundred-file write storm — but it
  contradicts what Slice 5 tells the user about auto PDF copies. **Decision:
  after a successful restore, make one orchestrating call —
  `EnqueueAutoBackupCatchUpUseCase` — gated on auto PDF copies being enabled and
  the folder being available.**

  Be precise about what that means, because an earlier draft of this plan got it
  wrong: that use case loops over the documents and calls
  `autoBackupScheduler.enqueueNewPdf(id)` **per document**, so it enqueues one
  `AutoBackupWorker` per document, not one batch job. It is a single call, not a
  single unit of work. What keeps it acceptable is `enqueueUniqueWork` with
  `ExistingWorkPolicy.KEEP` per document id, which deduplicates, plus the fact
  that this is the same mechanism every other creation path already uses. No
  batching worker in v1 — it would be a new component with its own failure
  modes. If device QA shows that a several-hundred-document restore floods
  WorkManager, batching is the follow-up, tracked as a risk rather than built up
  front.

  **[NEW] Scope the call to the restored ids, not the whole library.** Today
  `EnqueueAutoBackupCatchUpUseCase` is a class whose `invoke(): Int` reads
  `getDocuments().first()` and sweeps **every** document. Called after a restore
  of 50 documents into a library of 1000, it would enqueue 1000 workers. That is
  not a catch-up; it is a full sweep, and it does not match how every other
  creation path behaves (`saveDocument` enqueues exactly the id it created).
  Add an id-scoped entry point and use it from restore:

  ```kotlin
  suspend fun forDocuments(documentIds: List<Long>): Int
  ```

  Note the type: document ids are `Long`, not `String`. Keep the existing no-arg
  `invoke()` — `SettingsViewModel` uses it for the deliberate full sweep after
  the user enables auto copies or picks a folder, and that call site must not
  change meaning.

  **The ids passed in are the ids the write returned, never ids derived from the
  archive.** Only documents that actually landed in the database get a catch-up
  worker; anything the restore dropped is not queued for an auto copy it has no
  row for. Take the list from the return value of the transactional write, after
  it commits — not from the staged entries, and not from the manifest.
- **[NEW]** Restore does **not** enforce the Free cap, per the recorded decision
  in `DocumentCreationCapacity.kt`. Rationale: restore recovers the user's own
  data, so gating it would violate the no-silent-data-loss guardrail, which
  ranks above monetization. It is not a paywall bypass — you must already own
  the documents to have them in an archive — and
  `DocumentCreationPolicy.allowsCreation` keeps blocking *new* scans while the
  committed count stays at or above 60. The gate sits on creation, not on
  possession, which is the right place. Today this property rests on a KDoc
  comment; Slice 7 pins it with a test.

## Slice 4 — Backup folder **[REVISED]**

The original draft added a second remembered folder alongside the existing PDF
auto-backup folder (`BACKUP_TREE_URI_KEY`, `BACKUP_FOLDER_ACCESS_STATE_KEY` and
the rest of that key set). That means two SAF pickers, two "access lost" states
and two sets of strings on a screen being sold as *simpler*.

- **[REVISED]** Use **one** `Folder kopii BeamDocs`, shared by both sections:
  SAF picker, display name, access state (not set / available / access lost),
  and a way to change it. Reuse the existing key set rather than duplicating it.
- If no folder is set, `Utwórz backup BeamDocs` asks for one first.
- **[NEW]** Accepted trade-off of sharing the folder: revoking SAF access takes
  down both features at once, and both surface the same "access lost" state. That
  is simpler to explain than two independent folders in two independent states.
- No automatic `.bdbak` after every change, and no stored password.
- The UI must state plainly:
  - `To hasło będzie potrzebne przy odzyskiwaniu dokumentów.`
  - `Bez hasła nie da się odtworzyć kopii.`

## Slice 5 — Backup settings screen redesign

**Status: implemented 2026-08-12.** The Settings screen now leads with Backup
BeamDocs and keeps readable PDF copies in a clearly marked advanced section.
Localization completion remains Slice 6 work.

- Two sections:
  - **Backup BeamDocs** as the primary/recommended one;
  - **Zaawansowane: Kopie PDF do folderu** below it.
- **Backup BeamDocs** section:
  - copy: `Zrób zaszyfrowaną kopię dokumentów i folderów, którą możesz odzyskać
    po reinstalacji aplikacji.`
  - shows `Folder kopii`, `Ostatni backup`, `Utwórz backup BeamDocs`,
    `Przywróć z kopii BeamDocs`.
  - `.bdbak` may appear only as a hint: `plik kopii BeamDocs (.bdbak)`.
- **Kopie PDF do folderu** section:
  - copy: `Tworzy czytelne kopie PDF w wybranym folderze. Nie odtwarza
    automatycznie całej biblioteki BeamDocs.`
  - holds auto PDF copies, full PDF copy now, and PDF recovery from a folder.
  - does not use "backup" as its primary label.
- Use `initialFullBackupCompleted` in the auto-PDF copy: if auto is on but the
  full PDF copy never ran, say so.
- **[NEW]** If the restore produced a library above the Free cap, surface a calm
  note rather than letting the user discover the block on their next scan. Copy
  only, no logic change.
- Remove the dead/legacy backup settings component after the UI migration.

## Slice 6 — Localization and plain copy

**[REVISED] The jargon problem spans two resource trees and eight locales.**
Measured 2026-08-12, `manifest` appears in user-facing `restore_auto_*` copy in
**16 files**: base English plus `de`, `es`, `fr`, `it`, `nl`, `pl`, `pt`, in
*both* `app/src/main/res` and `core/ui/src/main/res` (4 occurrences per file;
`es` has 1, i.e. it is only partly translated). In PL it reads
`Nie znaleziono manifestu backupu…`. These belong to the PDF-folder restore —
exactly the section this slice de-jargonizes. Budget accordingly; this is not a
PL/EN task. Localization keys are a protected area: rename keys only with
explicit scope.

**[NEW] The backup strings are duplicated across two modules, and the screen
reads `core:ui`.** `BackupSettingsScreen` imports
`com.rafaelpaula.beamdocs.core.ui.R` ([BackupSettingsScreen.kt:43](../../feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/ui/BackupSettingsScreen.kt)),
so the `app/src/main/res` copies are dead for this screen while still shipping.
Worse, `encrypted_backup_*` exists only in `values/`, `values-de/` and
`values-pl/` in both trees — **`es`, `fr`, `it`, `nl` and `pt` fall back to
English for the entire encrypted-backup UI**, which is the flow this plan
promotes to primary. Slice 6 must: edit `core/ui/src/main/res` as the live tree,
fill the five missing locales, and decide what happens to the duplicated `app/`
copies (removing them is a separate cleanup, not this plan's job).

**[NEW] There is no character-encoding problem in the Polish strings.**
Both `app/src/main/res/values-pl/strings.xml` and
`core/ui/src/main/res/values-pl/strings.xml` are valid UTF-8, contain zero
`U+FFFD`, and their diacritics are intact (`Nie udało się…`). If mojibake
appears, it is the reading terminal's code page, not the file. Do not open a
"fix PL encoding" task against a correct localization file.

- Full strings for the new names and messages in **all eight shipped locales**
  (base English plus `de`, `es`, `fr`, `it`, `nl`, `pl`, `pt`), not PL/EN only.
- Hard UI rule — no technical jargon in user-facing copy:
  - forbidden: `manifest`, `AAD`, `payload`, `encrypted payload`,
    `prepare failure`, `workspace manifest`;
  - use instead: `kopia BeamDocs`, `folder kopii`, `przywróć dokumenty`,
    `sprawdź hasło lub plik`.
- The PDF section must not use `backup` as a primary label:
  - allowed: `Kopie PDF`, `czytelne pliki PDF`, `eksport PDF`;
  - not allowed as a primary label: `backup PDF`, `folderowy backup`,
    `backup do folderu`.
- Restore copy: `Przywrócone dokumenty zostaną dodane jako nowe kopie. Obecna
  biblioteka nie zostanie nadpisana.`
- PDF section stays consistent on `kopie PDF`, `czytelne pliki PDF`,
  `poza BeamDocs` — never `pełny backup`.

## Slice 7 — Tests and QA

**Status: implemented 2026-08-12.** Existing codec, streaming, restore, folder,
reminder and Settings flow coverage was completed with focused tests for the
remaining pre-pass, process-local worker, localized copy, and envelope-size
contracts. No production backup behavior changed in this slice.

Codec tests:

- workspace payload round-trip;
- folders and document-to-folder assignment;
- favorites and reminders;
- **[REVISED]** no user-derived strings in the plaintext manifest — assert that
  the serialized manifest bytes contain no document title and no folder name;
- no OCR / Smart / raw path / SAF URI anywhere in the archive;
- tampered manifest is detected;
- **[NEW]** an archive with no `workspace_metadata` entry still restores as
  PDFs only.

Streaming tests **[NEW]**:

- large-library backup completes without loading the archive into memory;
- interrupted write leaves no file under the final name;
- over-limit library returns the dedicated error, not a generic failure;
- `plaintextSizeOf` matches the real decrypted length for both `BDPDF1` and
  `BDPDF2` envelopes — if this drifts, every restore fails on `SIZE_MISMATCH`;
- the backup survives leaving the Settings screen.

Use case tests:

- create Backup BeamDocs with folders and organization;
- restore recreates folders, documents, favorites and reminders;
- **[REVISED]** folder merge by name: existing folder is reused, its `isPinned`
  is untouched, and an invalid archived name lands the document as Unfiled
  without aborting the restore;
- wrong password / corrupt / tampered archive leaves the library unchanged;
- merge-as-new never overwrites existing data;
- OCR enqueue after restore is best-effort;
- **[NEW]** restore past `FREE_DOCUMENT_CAPACITY` succeeds, and the next scan
  afterwards returns `LimitReached`;
- **[NEW]** restored reminders get fresh ids and are scheduled, except overdue
  ones.

Settings tests:

- backup folder selection;
- lost folder access;
- manual create requires a password;
- last-backup status;
- PDF section shows the incomplete full-copy state;
- user-facing string scan for the backup screen blocks `manifest`, `AAD`,
  `payload`, and `backup` as the PDF section's primary label. **[NEW]** No such
  test exists yet; model it on `DataBackupModuleBoundaryTest`, which resolves
  paths **module-relative** (`File("src/main/java")`). Do not walk the repo root
  — stray worktree copies under `.claude/` make root-walking guard tests fail for
  reasons unrelated to the code.

Hardening tests **[NEW]**:

- 1999 documents plus the workspace entry succeed; 2000 documents fail with the
  dedicated "too many documents" error, not a generic failure;
- an archive whose header declares an out-of-range iteration count, a wrong
  algorithm, or a salt/nonce length mismatch is rejected at parse time instead
  of hanging;
- a worker started without a process-local password fails without retrying;
- a failed restore commits neither folders nor documents — the transaction rolls
  back as a unit, and a pre-existing folder that was merged into is untouched;
- a failed restore performs no second commit and adds no documents;
- the catch-up call after restore enqueues work for the committed ids only —
  not for the whole library, and not for entries the restore dropped;
- a document deleted between the snapshot and the streaming pre-pass is counted
  as `skipped` and does not appear in the manifest; a failure after the manifest
  is written aborts the backup and leaves no file behind.

Verification:

- **`:data:backup:testDebugUnitTest` must compile first** — it now does after
  Prerequisite P; any future slice must keep this gate green;
- targeted backup/settings tests;
- `:app:compileDebugKotlin --console=plain`;
- `git diff --check`;
- PL UI smoke at 100% and at 150/200% font scale where practical.

Measured on this branch, 2026-08-12:

| Check | Result |
| --- | --- |
| `:app:compileDebugKotlin` | passes |
| `:data:backup:testDebugUnitTest` | passes, including the new worker and pre-pass contracts |
| `:feature:settings:testDebugUnitTest` | passes, including the localized copy contract |
| `:core:storage:testDebugUnitTest` | passes, including `plaintextSizeOf` for BDPDF1/BDPDF2 |
| `git diff --check` | passes |
| PL UI smoke at 100% / 150% / 200% | skipped — slice 7 changed tests and docs only |

## Assumptions

- Backup BeamDocs v1 restores the library and its organization, but not
  OCR / Smart / signatures / settings / billing.
- Restore always adds new copies and never overwrites the current library.
- Restore does not enforce the Free cap; new scans stay gated afterwards.
- Folders are merged by normalized, case-insensitive name; they are never
  duplicated. Folders, documents and reminders commit in one transaction, so a
  failed restore creates none of them.
- A v1-workspace archive holds at most 1999 documents plus one workspace entry.
- Backup metadata is one transactional snapshot taken before file streaming;
  documents that vanish before the streaming pre-pass count as skipped.
- Restore never auto-retries; re-running it is a new, undeduplicated operation.
- Overdue reminders are restored as rows but never scheduled.
- A successful restore makes one orchestrating catch-up call **scoped to the
  restored document ids**, which enqueues one existing per-document worker each.
- `.bdbak` stays a technical term; the UI leads with **Backup BeamDocs**.
- Folder PDF copies remain an advanced export/archive of readable files, not a
  second full backup.

## Decisions

All approved 2026-08-12. Nothing here is left open; a slice that contradicts one
of these is wrong.

| Decision | Choice |
| --- | --- |
| Where the operation runs | WorkManager, not `viewModelScope`, with a process-local password provider and no retry when the password is absent. |
| Overdue reminders on restore | Restore the row, never schedule a past-due notification. |
| Restored documents and PDF auto-copies | One orchestrating call to `EnqueueAutoBackupCatchUpUseCase`, **scoped to the restored ids** via a new `forDocuments(List<Long>)`, which enqueues one existing per-document worker each, deduplicated by unique work name. The no-arg full sweep stays for its Settings call site. No new batching worker in v1. |
| Snapshot consistency | One transactional metadata snapshot before streaming starts, via a new `BackupSnapshotRepository`. |
| Restore retry | Never auto-retries; a user re-run is a new operation. No archive-fingerprint idempotency in v1. |
| Empty folders after a failed restore | Cannot happen: folders, documents and reminders commit in one Room transaction, behind a `data:documents` write method. Rollback logic is dropped — it raced with the user filing a document into a newly created folder. |
| Document cap | 1999 documents plus one workspace entry; do not raise `MAX_ENTRY_COUNT`. |
| Free cap on restore | Not enforced, per the recorded decision in `DocumentCreationCapacity.kt`. |
| Backup folder | One shared `Folder kopii BeamDocs` for both sections. |

The only item still worth a product opinion, and safe to defer until Slice 5
copy is written: whether to show a note after a restore that lands the library
above the Free cap, or stay silent and let the existing paywall speak at the
next scan.
