# Validation Report: BD-RESCAN-001

## Title
Restore cleanup can delete committed restored PDFs when OCR enqueue fails after DB commit

## Validation Rubric
- [x] Restore metadata can be committed before OCR enqueue runs.
- [x] OCR enqueue is inside the same broad `try` as prepare and DB commit.
- [x] The broad `catch` deletes prepared secure PDFs/thumbnails after any later exception.
- [x] There is no DB rollback/delete after `saveRestoredDocumentsAtomically` returns IDs.
- [x] Existing tests cover repository save failure but not scheduler failure after commit.

## Source, Sink, Preconditions
- Source/precondition: user-selected valid `.bdbak` restore reaches `CommitBdbakRestoreUseCase` with one or more staged entries; WorkManager/OCR scheduler throws after the Room insert has returned IDs.
- Root control: `CommitBdbakRestoreUseCase.kt:45-48` commits restored metadata, then enqueues OCR.
- Sink: `CommitBdbakRestoreUseCase.kt:50-51` catches the enqueue exception and calls `prepared.cleanupArtifacts()`.
- Supporting DB commit evidence: `DocumentsRepositoryImpl.kt:79-93` maps restored writes to entities and calls `dao.insertAllAtomically(entities)`, returning inserted IDs before OCR enqueue.

## Evidence
`CommitBdbakRestoreUseCase` performs prepare, atomic DB insert, OCR enqueue, and artifact cleanup under one `try`. Once `saveRestoredDocumentsAtomically` returns, Room rows are committed. If `ocrScheduler.enqueue` throws for any inserted ID, control reaches the catch and deletes the prepared file artifacts, but no code removes or rolls back the committed rows. The returned result says `restored=0`, while the database can still contain restored documents whose `fileUri`/`thumbnailUri` point to deleted files.

`OcrScheduler.enqueue` is a plain non-Result method. Its WorkManager implementation calls `workManager.enqueueUniqueWork(...)`; the interface does not make enqueue failure impossible, and existing callers elsewhere often treat enqueue failures as recoverable/loggable rather than a reason to delete committed data.

Existing targeted tests passed, but they do not cover this exact post-commit scheduler failure. `CommitBdbakRestoreUseCaseTest` covers save failure cleanup and invalid prepared entry abort, not a throwing `FakeOcrScheduler` after successful `saveRestoredDocumentsAtomically`.

## Validation Method
Static code trace plus existing targeted test review. A dynamic PoC would require adding a disposable test harness that injects a throwing `OcrScheduler`; the code path is direct enough that static validation is sufficient for reportability.

## Disposition
Reportable. Confidence: High.

## Minimal Fix
Narrow the `try/catch` so cleanup only covers prepare and DB insert failures before commit. After IDs are committed, enqueue OCR best-effort per ID with safe logging, or return success and leave OCR retry/repair to a follow-up path. Do not delete restored artifacts after DB commit unless committed rows are also atomically removed.
