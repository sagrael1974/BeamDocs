# BD-SEC-003 Attack Path

Attack path:
1. A secure document is opened for preview/OCR/share/sign/backup.
2. `materializePdf()` decrypts the encrypted artifact to a deterministic cache PDF.
3. The caller receives a `File`, but the store has no use-scoped cleanup contract.
4. Plaintext document content remains in app cache until delete or later overwrite.

Counterevidence: app cache is private app storage and `allowBackup=false` is set. This lowers attacker reachability, but the issue still violates the encrypted-storage boundary and increases impact for local backup/debug/root/forensic scenarios.

Severity: medium / P2. Final decision: reportable.
