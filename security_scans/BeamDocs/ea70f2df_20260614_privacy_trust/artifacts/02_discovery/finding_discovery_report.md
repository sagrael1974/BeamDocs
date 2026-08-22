# Finding Discovery Report

Scope: BeamDocs privacy/trust layer: backup/restore, local document encryption/storage, App Lock, FLAG_SECURE, URI/FileProvider boundaries, privacy logging, storage migration support.

Threat model source: `security_scans/BeamDocs/threat_model.md`, copied from `BeamDocs_Security_Privacy_Architecture.md`.

## Candidates

| id | title | status |
| --- | --- | --- |
| BD-SEC-001 | `.bdbak` restore can partially commit after staging success | candidate |
| BD-SEC-002 | Raw file names, paths and exceptions are logged in privacy-sensitive flows | candidate |
| BD-SEC-003 | Encrypted PDFs are materialized into stable plaintext cache files | candidate |
| BD-SEC-004 | `.bdbak` AES-GCM AAD does not authenticate mutable manifest/ref metadata | candidate |
| BD-SEC-005 | `.bdbak` restore can read an oversized unknown-length stream into memory | candidate |
| BD-SEC-006 | App content can render before persisted App Lock state loads | candidate |
| BD-SEC-007 | Top-level document metadata can be captured in recents/background snapshots | candidate |

## Suppressed / Non-Findings

- Local document AES-GCM encryption does not pass a manual IV during encryption; Android generates the nonce and decrypt uses the stored nonce.
- FileProvider share/open path checks require a materialized PDF, `.pdf` extension and canonical path under allowed roots.
- Back does not bypass App Lock once locked; the locked-state BackHandler consumes navigation.
- Prompt cancellation does not unlock; only `Activity.RESULT_OK` calls `onUnlockSucceeded()`.
- No exported deep links were found in the manifest.
- `Intent.EXTRA_SUBJECT = document.fileName` on user-initiated share is a metadata exposure tradeoff, but not promoted as a primary security finding in this scan.
