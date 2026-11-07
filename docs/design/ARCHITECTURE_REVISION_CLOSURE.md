# Architecture revision closure — 2026-08-22

`ARCHITECTURE_REVISION_PLAN` is closed for the implemented 4F and 1B baseline.
The escrow bridge remains a future release condition: remove it only after the
last supported pre-27 upgrade path is retired and released evidence shows the
pending queue is empty.

**Closed (maintainability plan D3, schema 34, 2026-11-05):** the escrow
condition is met. D2 measured the pending queue empty on the only two
installs, every migration below 33 (including the pre-27 upgrade path) was
retired, and schema 34 dropped `pending_artifact_locators` and
`pending_smart_summary_cleanup`; `MIGRATION_33_34` refuses a database in which
either still holds a row.

## P1 finalisation race

`documents.pendingSessionId` remains the durable arbiter. The registrar now
distinguishes a row created by this call from a canonical row created by a
concurrent call. The closing transaction conditionally finalizes the pending
session; a loser retires only its own reserved refs, copied bytes and thumbnail.
The use case enqueues OCR only for the created result.

Evidence:

- JVM registrar collision cleanup and use-case OCR tests passed.
- `:data:documents` device test passed with two concurrent finalizers, real
  Room and envelope storage: one document, one final session and no open
  artifact journal.

## S0 QA evidence

- A4 device test passed with real normalization, Room and envelope storage:
  original retained; committed row is ref-only; decrypted output is a readable
  portrait A4 PDF with a thumbnail.
- ADR-4 integration test passed in `:data:backup`: both legacy-locator and
  ref-first archives go through payload, `.bdbak`, staging and restore into
  fresh refs without `MIGRATION_PENDING`.
- Device E2E passed in `:app`: an encrypted synthetic PDF was backed up and
  restored through a real `ContentResolver` URI into isolated clean storage;
  it preserved metadata and readable bytes, closed the artifact journal and
  wiped restore staging.

## Gates

- `codex_check.ps1 -Mode kotlin` passed: architecture suite 39/39 and the
  full Kotlin gate completed.
- `codex_check.ps1 -Mode release` passed: billing boundary tests and
  `:app:assembleRelease`.
- `git diff --check` passed.

## Named follow-ups outside this plan

See [ARCHITECTURE_REVISION_FOLLOW_UPS.md](ARCHITECTURE_REVISION_FOLLOW_UPS.md)
for `document_ocr_derived_caches`, `smart_name_privacy_note` and the feature
SAF token/URI boundary. They are not blockers for this closure.
