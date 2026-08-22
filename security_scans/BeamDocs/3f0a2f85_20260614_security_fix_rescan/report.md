# Security Review: BeamDocs commit 3f0a2f85 security fix rescan

## Scope

- Scan mode: Codex Security diff scan of commit `3f0a2f85` (`Fix security scan findings`) against parent `ea70f2df2cfdc71d528be873f44f172e1ca76701`.
- In-scope code: changed BeamDocs Android source files in backup/restore, `.bdbak` crypto format, secure document store, share/open/print, App Lock, secure window policy, OCR/signature/scanner privacy logging, and restored-document repository writes.
- Context used: `AGENTS.md`, `BeamDocs_Project_Memory.md`, `BeamDocs_Development_Rules.md`, `BeamDocs_Security_Privacy_Architecture.md`, `BeamDocs_App_Flow.md`, and the per-scan copied threat model at `artifacts/01_context/threat_model.md`.
- Artifacts reviewed: `artifacts/02_discovery/deep_review_input.csv`, `work_ledger.jsonl`, `finding_discovery_report.md`, `artifacts/05_findings/BD-RESCAN-001/validation_report.md`, and `attack_path_analysis_report.md`.
- Runtime/test status: targeted unit tests passed for App Lock/security policy, `.bdbak`, restore commit, bounded restore read, encrypted readable cache, and privacy logging static checks. Initial sandboxed Gradle run failed due network restriction while downloading Gradle; rerun outside sandbox passed.
- Explicit exclusions: current uncommitted working-tree docs/UI changes and prior `security_scans/` artifacts were not part of the scan target. Test files were used as supporting evidence but the source-like diff worklist contained 25 main-source rows.
- Limitation: subagent dispatch was not used because callable multi-agent tool policy requires explicit user authorization for subagents/delegation; the parent agent completed and ledgered every diff row.

### Scan Summary

| Field | Value |
| --- | --- |
| Reportable findings | 1 |
| Severity mix | 1 low |
| Confidence mix | 1 high |
| Coverage | 25/25 diff-scoped source-like rows completed in `work_ledger.jsonl` |
| Validation mode | Static trace plus existing targeted test review; targeted unit suite passed |
| Final report | `security_scans/BeamDocs/3f0a2f85_20260614_security_fix_rescan/report.md` |
| HTML report | `security_scans/BeamDocs/3f0a2f85_20260614_security_fix_rescan/report.html` |

## Threat Model

# BeamDocs Security And Privacy Architecture

BeamDocs should be safe to use for sensitive personal paperwork without asking users to trust a BeamDocs cloud, account or remote document processor.

Core security promise:

- Documents stay local unless the user explicitly exports, shares or backs them up to a destination they choose.
- OCR and Smart Organization stay on device.
- Sensitive data must not leak through logs, UI state, navigation, persistence, temporary files, FileProvider exposure or diagnostics.
- When security and convenience conflict, prefer privacy, data safety and honest local-first behavior.

Protected assets include document binaries, page images/thumbnails, OCR text/artifacts, Smart metadata, user metadata, SAF URIs/local paths, signatures, backup material, and error details.

Repository threat model highlights:

- Another app or file picker provider observing files, paths or shared grants.
- Android system backup copying private data unexpectedly.
- Logs, crash reports or debug exports containing document content.
- Persisted raw SAF URIs or local paths leaking through Room, DataStore, `SavedStateHandle`, navigation args or UI state strings.
- Malicious, corrupted or oversized PDFs and backup archives.
- Partial backup/restore/migration commits causing data loss or inconsistent document state.
- App Lock bypass through lifecycle, recents, deep links or background resume.
- Key invalidation after device credential or biometric changes.
- Future contributors accidentally adding analytics, cloud processing or broad storage permissions.

Security boundaries relevant to this scan:

- Storage boundary: new local document files move through `SecureDocumentStore`; temporary files must be scoped, safely named, cleaned, and not broadly shared.
- URI/export/share boundary: SAF and FileProvider paths must stay narrow; errors must not expose paths, URIs, or raw exception messages.
- Backup/restore boundary: `.bdbak` restore must validate before commit, merge as new, never overwrite by default, and wrong password, tamper, corruption, or interrupted restore must leave existing data unchanged.
- App Lock boundary: App Lock is a UX/security gate, not encryption; route/background behavior and `FLAG_SECURE` must avoid sensitive snapshot exposure.
- Logging boundary: logs may contain stable error codes, allowlisted reason codes, counts, booleans, and coarse status only; raw OCR, filenames, folder names, entity values, SAF URIs, paths, signatures, password material, and raw exception messages are forbidden.

## Findings

| # | Finding | Severity | Confidence |
| --- | --- | --- | --- |
| 1 | [Restore cleanup can delete committed restored PDFs when OCR enqueue fails after DB commit](#1-restore-cleanup-can-delete-committed-restored-pdfs-when-ocr-enqueue-fails-after-db-commit) | low | high |

### Confidence Scale

| Label | Meaning |
| --- | --- |
| high | Direct source, configuration, or runtime evidence supports the finding, with no material unresolved reachability or exploitability blocker. |
| medium | Source evidence supports a plausible issue, but runtime behavior, deployment configuration, role reachability, type constraints, or exploit reliability still need proof. |
| low | Weak or incomplete evidence; include only when the user explicitly wants follow-up candidates in the final report. |

### [1] Restore cleanup can delete committed restored PDFs when OCR enqueue fails after DB commit

| Field | Value |
| --- | --- |
| Severity | low |
| Confidence | high |
| Confidence rationale | Source trace directly shows DB insert returns before OCR enqueue and that the catch deletes prepared artifacts without rolling back committed rows; only runtime frequency remains uncertain. |
| Category | Restore atomicity / inconsistent local data commit |
| CWE | CWE-459 Incomplete Cleanup; CWE-664 Improper Control of a Resource Through its Lifetime |
| Affected lines | `app/src/main/java/com/rafaelpaula/beamdocs/backup/domain/CommitBdbakRestoreUseCase.kt:45-51`; `app/src/main/java/com/rafaelpaula/beamdocs/documents/data/repository/DocumentsRepositoryImpl.kt:79-93` |

#### Summary

The restore fix correctly prepares all artifacts before the atomic Room insert, but the post-commit OCR enqueue still runs inside the same broad `try/catch`. If `ocrScheduler.enqueue` throws after `saveRestoredDocumentsAtomically` has returned inserted IDs, the catch runs `prepared.cleanupArtifacts()`. That deletes the secure PDFs and thumbnails even though the restored rows can already be committed in Room.

This matters because BeamDocs treats restore no-partial-commit behavior as a privacy/data-safety invariant. The current control is sufficient for pre-commit failures, but it is too broad for failures after the DB commit boundary.

#### Validation

Method: static code trace plus existing targeted test review.

Validation checklist:

- [x] Restore metadata can be committed before OCR enqueue runs.
- [x] OCR enqueue is inside the same broad `try` as prepare and DB commit.
- [x] The broad `catch` deletes prepared secure PDFs/thumbnails after any later exception.
- [x] There is no DB rollback/delete after `saveRestoredDocumentsAtomically` returns IDs.
- [x] Existing tests cover repository save failure but not scheduler failure after commit.

Evidence: `CommitBdbakRestoreUseCase.kt:45-48` calls `saveRestoredDocumentsAtomically(...)` and then `ids.forEach(ocrScheduler::enqueue)`. `CommitBdbakRestoreUseCase.kt:50-51` catches any exception from either operation and calls `prepared.cleanupArtifacts()`. `DocumentsRepositoryImpl.kt:79-93` commits the restored rows through `dao.insertAllAtomically(entities)` and returns IDs before OCR scheduling occurs.

Remaining uncertainty: no dynamic throwing-scheduler PoC was added to the target tree during this scan. The source path is direct enough for high confidence; the practical frequency depends on WorkManager/runtime failure behavior.

#### Dataflow

User-selected `.bdbak` restore -> `BdbakRestoreStager` success -> `CommitBdbakRestoreUseCase.prepareEntry` writes/validates/secures all entries -> `documentsRepository.saveRestoredDocumentsAtomically` commits Room rows -> `ocrScheduler.enqueue` throws -> broad catch -> `prepared.cleanupArtifacts` deletes committed artifacts -> library rows can point at missing files.

#### Reachability

The path is reachable from the normal local Data & Backup restore workflow with a valid encrypted backup. It is not network-exposed and does not cross users or tenants. The realistic failure condition is a WorkManager/OCR scheduler exception after Room insert. The repository does not prove enqueue is impossible to fail: `OcrScheduler.enqueue` is a plain method and the WorkManager implementation delegates directly to `enqueueUniqueWork`.

Counterevidence considered: the new `saveRestoredDocumentsAtomically` API does make the DB insert itself atomic, and existing tests cover invalid prepared entries and repository save failure. That does not defeat this finding because the vulnerable cleanup happens after the DB transaction returns.

#### Severity

Final severity is low. Impact is meaningful for BeamDocs because it can violate restore atomicity and create local data loss/inconsistent records, but likelihood is constrained to a same-device restore plus post-commit scheduler failure. There is no evidence of remote reachability, auth bypass, code execution, cross-user impact, or data exfiltration.

Additional evidence that would raise severity: a reliable user-controlled way to force scheduler failure after commit at scale while preserving committed broken rows. Evidence that would lower severity: a proven WorkManager/DI guarantee that `ocrScheduler.enqueue` cannot throw in this path, or code that catches enqueue failures before artifact cleanup.

#### Remediation

Narrow the rollback/cleanup catch so it only covers prepare and DB insert failures before the commit boundary. After IDs are committed, enqueue OCR best-effort per ID with privacy-safe logging, or implement a real post-commit rollback that deletes committed rows and artifacts together. Add a unit test with a throwing `OcrScheduler` asserting that committed restored documents keep their artifacts and the result remains coherent.

## Reviewed Surfaces

| Surface | Risk Area | Outcome | Notes |
| --- | --- | --- | --- |
| `.bdbak` format and AAD | Tamper resistance | No issue found | v2 AAD includes header, canonical manifest bytes, and per-entry metadata; v1 remains compatibility-only. |
| Encrypted restore stream read | Oversized archive handling | No issue found | `readBdbakArchiveBytes` aborts once the stream exceeds the max archive limit. |
| Restore commit | No partial commit | Reported | BD-RESCAN-001 covers post-DB-commit scheduler failure cleanup. |
| SecureDocumentStore readable cache | Plaintext cache lifecycle | No issue found | Stable deterministic `materializePdf` cache was removed; internal reads cleanup in `finally`, share copies are unique TTL cache. |
| FileProvider share/open/print | Scoped PDF exposure | No issue found | ShareManager uses `createShareablePdfCopy` and keeps allowed roots constrained to app document roots and `SecureDocumentRead`. |
| App Lock startup gate | Locked content under gate | No issue found | `isInitializing` prevents `NavHost`, shell and FAB composition while the persisted setting is unknown. |
| Secure window policy | Recents/snapshot exposure | No issue found | `appLockEnabled` now forces secure window globally; sensitive-route behavior remains. |
| Privacy logging cleanup | Raw path/exception leakage | No issue found | Touched privacy flows now use safe reason strings; static privacy test blocks raw Throwable/path/message patterns in the scoped files. |

## Open Questions And Follow Up

- Fix BD-RESCAN-001 in `CommitBdbakRestoreUseCase.kt` by moving OCR enqueue outside the artifact-cleanup rollback scope, then rerun this diff scan against the fix commit.
- Add the missing throwing-scheduler unit test to `CommitBdbakRestoreUseCaseTest` so future restore atomicity changes cannot reintroduce this exact post-commit cleanup bug.
