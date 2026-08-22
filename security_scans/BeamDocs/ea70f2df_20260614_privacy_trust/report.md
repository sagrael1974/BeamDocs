# Security Review: BeamDocs Privacy Trust Layer

## Scope

- Scan mode: Codex Security scoped-path scan.
- In scope: backup/restore, `.bdbak`, local document encryption/storage, App Lock, `FLAG_SECURE`, URI/FileProvider boundaries, privacy logging and storage migration.
- Context used: `AGENTS.md`, `BeamDocs_Project_Memory.md`, `BeamDocs_Development_Rules.md`, `BeamDocs_Security_Privacy_Architecture.md`, `BeamDocs_App_Flow.md`.
- Threat model source: `security_scans/BeamDocs/threat_model.md`, copied from `BeamDocs_Security_Privacy_Architecture.md`.
- Validation mode: static source-to-sink review, subagent shard review, existing targeted tests previously run in this thread.
- Limitation: no new device UI screenshot/recents reproduction was run in this scan; UI timing findings are static/lifecycle validated.

### Scan Summary

| Field | Value |
| --- | --- |
| Reportable findings | 7 |
| Severity mix | 3 medium, 4 low |
| Confidence mix | 4 high, 3 medium |
| Coverage | 24 scoped worklist rows plus App Lock, backup, crypto, FileProvider and logging shards |
| Artifacts | `security_scans/BeamDocs/ea70f2df_20260614_privacy_trust/artifacts` |

## Threat Model

BeamDocs is a privacy-first, local-first Android document scanner. The security north star is that documents stay local unless the user explicitly exports, shares or backs them up to a destination they choose. OCR and Smart Organization stay on device. Sensitive data must not leak through logs, UI state, navigation, persistence, temporary files, FileProvider exposure or diagnostics.

Protected assets include document binaries, page images, thumbnails, OCR text and artifacts, Smart metadata, user metadata, SAF URIs, local paths, signatures, backup material and error details. Key boundaries are local storage, OCR/Smart, URI handling, export/share, backup/restore and App Lock.

Realistic threats include another app or picker provider observing files or grants, Android backup or recents snapshots exposing private data, logs or debug exports containing document content, persisted raw SAF URI/local paths, malicious or corrupted PDFs and backup archives, partial backup/restore/migration commits, and App Lock bypass through lifecycle, recents or background resume.

## Findings

| # | Title | Severity | Confidence |
| --- | --- | --- | --- |
| 1 | [Encrypted PDFs are materialized into stable plaintext cache files](#1-encrypted-pdfs-are-materialized-into-stable-plaintext-cache-files) | medium | high |
| 2 | [.bdbak AES-GCM AAD does not authenticate mutable manifest/ref metadata](#2-bdbak-aes-gcm-aad-does-not-authenticate-mutable-manifestref-metadata) | medium | medium |
| 3 | [App content can render before persisted App Lock state loads](#3-app-content-can-render-before-persisted-app-lock-state-loads) | medium | medium-high |
| 4 | [.bdbak restore can partially commit after staging success](#4-bdbak-restore-can-partially-commit-after-staging-success) | low | high |
| 5 | [Raw file names, paths and exceptions are logged in privacy-sensitive flows](#5-raw-file-names-paths-and-exceptions-are-logged-in-privacy-sensitive-flows) | low | high |
| 6 | [.bdbak restore can read an oversized unknown-length stream into memory](#6-bdbak-restore-can-read-an-oversized-unknown-length-stream-into-memory) | low | medium |
| 7 | [Top-level document metadata can be captured in recents/background snapshots](#7-top-level-document-metadata-can-be-captured-in-recentsbackground-snapshots) | low | medium |

### Confidence Scale

| Label | Meaning |
| --- | --- |
| high | Direct source, configuration, or runtime evidence supports the finding, with no material unresolved reachability or exploitability blocker. |
| medium | Source evidence supports a plausible issue, but runtime behavior, deployment configuration, role reachability, type constraints, or exploit reliability still need proof. |
| low | Weak or incomplete evidence; included only when follow-up candidates are explicitly desired. |

### [1] Encrypted PDFs are materialized into stable plaintext cache files

| Field | Value |
| --- | --- |
| Severity | medium |
| Confidence | high |
| Confidence rationale | Direct code evidence shows encrypted PDFs are decrypted to a stable cache file and not cleaned after normal use. |
| Category | Plaintext sensitive cache artifact |
| CWE | CWE-312 Cleartext Storage of Sensitive Information |
| Affected lines | `app/src/main/java/com/rafaelpaula/beamdocs/core/file/EncryptedSecureDocumentStore.kt:50`, `app/src/main/java/com/rafaelpaula/beamdocs/core/file/EncryptedSecureDocumentStore.kt:52`, `app/src/main/java/com/rafaelpaula/beamdocs/core/file/EncryptedSecureDocumentStore.kt:127` |

#### Summary

`materializePdf()` decrypts encrypted PDFs into `cacheDir/SecureDocumentRead/<name>.pdf` and returns that file. The cleanup path removes this readable copy only on failure or when the secure artifact is deleted, so normal preview/OCR/share/sign/backup usage can leave plaintext document copies at rest.

#### Validation

Static trace confirmed the decrypt-to-cache behavior. Counterevidence: app cache is private app storage and `allowBackup=false` is set. That lowers exposure but does not satisfy the encrypted-at-rest boundary.

#### Dataflow

Encrypted `.bdpdf` path -> `materializePdf()` -> `cipher.decrypt(storedFile, readableFile)` -> caller receives plaintext `File` -> cache file remains.

#### Reachability

Any user action that opens, OCRs, shares, signs or backs up an encrypted document can trigger materialization.

#### Severity

Medium: the issue weakens a core local encryption guarantee but does not by itself give another normal app access to the file. Severity would rise if cache files were included in backup, FileProvider exposure or diagnostics.

#### Remediation

Return scoped materialization handles that delete plaintext files after use, use per-call unique temp names, and add tests proving cache cleanup after share/open/OCR/sign/backup paths.

### [2] .bdbak AES-GCM AAD does not authenticate mutable manifest/ref metadata

| Field | Value |
| --- | --- |
| Severity | medium |
| Confidence | medium |
| Confidence rationale | Crypto construction is clear, but practical impact is limited to metadata/ref tampering rather than PDF plaintext recovery. |
| Category | Authenticated encryption metadata integrity gap |
| CWE | CWE-345 Insufficient Verification of Data Authenticity |
| Affected lines | `app/src/main/java/com/rafaelpaula/beamdocs/backup/data/BdbakFormat.kt:516`, `app/src/main/java/com/rafaelpaula/beamdocs/backup/data/BdbakFormat.kt:587`, `app/src/main/java/com/rafaelpaula/beamdocs/backup/data/BdbakFormat.kt:598`, `app/src/main/java/com/rafaelpaula/beamdocs/backup/domain/CommitBdbakRestoreUseCase.kt:112` |

#### Summary

`.bdbak` entry encryption authenticates only `headerAad`. Manifest fields and per-entry refs are parsed and later trusted, but they are not covered by AES-GCM AAD. A modified archive can change restore metadata without knowing the password as long as encrypted payload bytes still decrypt.

#### Validation

Static review confirmed `updateAAD(aad)` receives `headerAad` only. Restore names derive from mutable `manifestEntry.ref`.

#### Dataflow

Archive bytes -> parse unauthenticated manifest/ref -> decrypt entry with header-only AAD -> restore naming/metadata uses mutable manifest fields.

#### Reachability

A user restoring a backup from another source, cloud provider or transferred file can receive a tampered archive.

#### Severity

Medium: confidentiality of PDF bytes remains protected, but backup metadata integrity is part of the trusted restore boundary. Severity would rise if metadata later controlled overwrite, privileged routing or security settings.

#### Remediation

Authenticate the manifest bytes and entry ref/kind/size metadata as AAD, or encrypt/authenticate a canonical manifest blob. Add tamper tests that mutate `ref`, `folderRef`, `kind`, `createdAt` and entry mapping.

### [3] App content can render before persisted App Lock state loads

| Field | Value |
| --- | --- |
| Severity | medium |
| Confidence | medium-high |
| Confidence rationale | Lifecycle/state trace is direct, but no device timing reproduction was run in this scan. |
| Category | App Lock lifecycle race / transient sensitive UI exposure |
| CWE | CWE-200 Exposure of Sensitive Information to an Unauthorized Actor |
| Affected lines | `app/src/main/java/com/rafaelpaula/beamdocs/core/security/AppLockViewModel.kt:19`, `app/src/main/java/com/rafaelpaula/beamdocs/core/security/AppLockViewModel.kt:23`, `app/src/main/java/com/rafaelpaula/beamdocs/core/navigation/NavGraph.kt:247`, `app/src/main/java/com/rafaelpaula/beamdocs/core/navigation/NavGraph.kt:259` |

#### Summary

`appLockEnabled` starts as `false` while DataStore loads, and `AppLockUiState` starts unlocked. `NavGraph` renders the app whenever `isLocked` is false. On cold start or process recreation, content can appear before the persisted lock state emits.

#### Validation

Static trace confirmed the initial values and render branch. Existing `BeamSecurityPolicyTest` does not cover DataStore loading/render behavior.

#### Dataflow

Persisted App Lock enabled -> `stateIn(initialValue=false)` -> `refreshLockState()` sees false until flow emits -> `NavGraph` composes `NavHost`.

#### Reachability

Someone with physical proximity during cold start/process recreation can observe document UI before the gate appears.

#### Severity

Medium: this directly affects the App Lock trust boundary, but exposure is transient and local. Severity would rise with reliable reproduction showing document detail or OCR text flashes.

#### Remediation

Introduce an unknown/loading lock state that renders only a neutral lock/splash gate until App Lock preference is loaded. Add a Compose/ViewModel test for persisted enabled initial load.

### [4] .bdbak restore can partially commit after staging success

| Field | Value |
| --- | --- |
| Severity | low |
| Confidence | high |
| Confidence rationale | Direct source evidence shows per-entry commit and no rollback of earlier saved rows. |
| Category | Restore atomicity / partial commit integrity |
| CWE | CWE-703 Improper Check or Handling of Exceptional Conditions |
| Affected lines | `app/src/main/java/com/rafaelpaula/beamdocs/backup/domain/CommitBdbakRestoreUseCase.kt:30`, `app/src/main/java/com/rafaelpaula/beamdocs/backup/domain/CommitBdbakRestoreUseCase.kt:71`, `app/src/main/java/com/rafaelpaula/beamdocs/backup/domain/CommitBdbakRestoreUseCase.kt:42` |

#### Summary

After staging succeeds, restore commits entries one by one. If a later entry fails PDF validation, thumbnail generation, secure storage or repository save, earlier restored documents remain committed even though the restore reports failure/issues.

#### Validation

Static trace confirmed the loop and per-entry `saveDocument()`. Existing tests cover all-success and single-entry failure, but not rollback after a prior success.

#### Dataflow

Staged entries -> loop -> `commitEntry()` -> `saveDocument()` -> later entry failure -> aggregate `failed`.

#### Reachability

A corrupted or malicious password-valid backup can trigger partial restore if at least one entry is valid and a later entry fails after staging.

#### Severity

Low: this is a data-integrity and trust-contract issue, not remote compromise or overwrite of existing docs. Severity would rise if restore gained replace-all semantics or metadata overwrite behavior.

#### Remediation

Validate all staged PDFs and prepare all secure artifacts before any repository commit, or use a transaction/staging table with rollback. Add a test for valid first entry plus invalid second entry.

### [5] Raw file names, paths and exceptions are logged in privacy-sensitive flows

| Field | Value |
| --- | --- |
| Severity | low |
| Confidence | high |
| Confidence rationale | Direct string interpolation and raw Throwable logging are present in multiple sensitive flows. |
| Category | Sensitive information in logs |
| CWE | CWE-532 Insertion of Sensitive Information into Log File |
| Affected lines | `app/src/main/java/com/rafaelpaula/beamdocs/core/file/PdfFileManager.kt:74`, `app/src/main/java/com/rafaelpaula/beamdocs/core/file/PdfFileManager.kt:110`, `app/src/main/java/com/rafaelpaula/beamdocs/core/file/PdfFileManager.kt:191`, `app/src/main/java/com/rafaelpaula/beamdocs/scanner/ui/ScanViewModel.kt:310`, `app/src/main/java/com/rafaelpaula/beamdocs/documents/data/worker/OcrWorkProcessor.kt:154` |

#### Summary

Legacy paths log raw document file names, internal paths and raw exceptions. This violates BeamDocs' privacy logging boundary and can expose document metadata in debug/support logs.

#### Validation

Static review confirmed raw interpolation and raw throwable logging. Newer backup/share paths use `PrivacyLogger`, but older PDF/scan/OCR/signature paths still use raw `Timber`.

#### Dataflow

Imported display name or internal file path -> PDF/scan/OCR/signing failure -> `Timber.e/d` message or Throwable -> log output.

#### Reachability

Any user document operation that fails can reach the log path. The primary exposure is local QA/debug/support logs, not cloud telemetry.

#### Severity

Low: no external crash SDK is currently approved, but the product threat model explicitly treats logs and diagnostics as sensitive boundaries. Severity would rise if release builds collected these logs remotely.

#### Remediation

Replace raw `Timber` calls with `PrivacyLogger` and safe reason codes. Never log file names, paths, SAF URI details or raw `Throwable` objects. Add grep/unit tests for forbidden log patterns.

### [6] .bdbak restore can read an oversized unknown-length stream into memory

| Field | Value |
| --- | --- |
| Severity | low |
| Confidence | medium |
| Confidence rationale | Static trace confirms unbounded read when provider size is unknown; no runtime PoC was generated. |
| Category | Unbounded memory read / denial of service |
| CWE | CWE-400 Uncontrolled Resource Consumption |
| Affected lines | `app/src/main/java/com/rafaelpaula/beamdocs/backup/domain/RunEncryptedRestoreUseCase.kt:29`, `app/src/main/java/com/rafaelpaula/beamdocs/backup/domain/RunEncryptedRestoreUseCase.kt:38`, `app/src/main/java/com/rafaelpaula/beamdocs/backup/domain/RunEncryptedRestoreUseCase.kt:45` |

#### Summary

Restore checks `OpenableColumns.SIZE` when available, but if a provider does not report a size, it calls `readBytes()` before enforcing `MAX_ARCHIVE_BYTES`.

#### Validation

Static trace confirmed the optional size check and post-read limit. No SAF provider PoC was built.

#### Dataflow

Selected restore URI -> unknown size -> `openInputStream()` -> `readBytes()` -> post-read archive-size check.

#### Reachability

User must select a malicious or buggy SAF provider/source. Impact is app memory pressure or crash during restore.

#### Severity

Low: this is local, user-mediated availability impact. Severity would rise if restore became automatic or processed untrusted remote files without user selection.

#### Remediation

Read through a bounded stream helper that aborts once `MAX_ARCHIVE_BYTES + 1` is reached. Add a fake input stream test that exceeds the limit with unknown size.

### [7] Top-level document metadata can be captured in recents/background snapshots

| Field | Value |
| --- | --- |
| Severity | low |
| Confidence | medium |
| Confidence rationale | Route/window policy supports the issue, but device recents timing was not reproduced in this scan. |
| Category | Sensitive metadata exposure in system snapshots |
| CWE | CWE-200 Exposure of Sensitive Information to an Unauthorized Actor |
| Affected lines | `app/src/main/java/com/rafaelpaula/beamdocs/core/security/BeamSecurityPolicy.kt:24`, `app/src/main/java/com/rafaelpaula/beamdocs/core/navigation/NavGraph.kt:194` |

#### Summary

Sensitive task routes use `FLAG_SECURE`, but top-level routes that show document titles, thumbnails, folders and due dates are not included. App Lock records background state on `ON_STOP` and locks on next `ON_START`, so Android recents may capture metadata before the gate is shown.

#### Validation

Static route policy review confirmed top-level routes are excluded. No device screenshot QA was rerun.

#### Dataflow

Top-level document UI -> app background -> Android task snapshot -> recents view.

#### Reachability

Requires physical access or screen visibility to system recents. It affects metadata, not full document interaction.

#### Severity

Low: local metadata exposure, constrained by physical access. Severity would rise if thumbnails/text previews show high-detail document content.

#### Remediation

When App Lock is enabled, either apply `FLAG_SECURE` globally or swap to a neutral privacy cover before backgrounding. Add device QA for Home/Folders/Due dates recents snapshots.

## Reviewed Surfaces

| Surface | Risk Area | Outcome | Notes |
| --- | --- | --- | --- |
| `.bdbak` create/restore | Crypto, metadata integrity, resource limits | Reported | AAD metadata gap, partial commit, and unbounded unknown-size stream survived. |
| Local encrypted document store | Plaintext handling | Reported | Stable plaintext cache copy weakens encrypted-at-rest guarantee. |
| Privacy logging | Logs/diagnostics | Reported | Legacy raw `Timber` logging remains. |
| App Lock | Lifecycle route gate | Reported | Initial loading race survived; prompt cancel/back/deeplink bypasses were rejected. |
| FLAG_SECURE | Screenshots/recents | Reported | Top-level snapshot issue remains; sensitive task routes are covered. |
| FileProvider/share roots | Path exposure | Rejected | Private provider, grants, canonical root checks and PDF extension checks are present. |
| Local document AES-GCM | Nonce/key misuse | Rejected | Encryption does not manually supply IV; Android generates nonce. |
| Password handling | Backup password lifetime | Rejected | `CharArray` is copied/wiped and `WipeablePassword` is closed. |

## Open Questions And Follow Up

- Run a focused App Lock device QA pass for cold start, process death restore, background snapshots and recents on Home/Folders/Due dates.
- Add a follow-up implementation slice for privacy-safe logging across PDF, scan, OCR and signatures.
- Decide whether encrypted-at-rest claims require thumbnails and OCR artifacts to move behind `SecureDocumentStore`, not only PDFs.
