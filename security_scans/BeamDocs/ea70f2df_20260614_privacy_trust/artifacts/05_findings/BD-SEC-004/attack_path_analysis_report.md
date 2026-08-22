# BD-SEC-004 Attack Path

Attack path:
1. Attacker obtains a valid `.bdbak` archive but not the password.
2. Attacker edits manifest/ref/folder metadata or same-size entry mapping.
3. Restore decrypts entry ciphertext successfully because AAD excludes the manifest/ref.
4. BeamDocs trusts modified metadata for restore naming and organization.

Counterevidence: attacker cannot decrypt or forge PDF bytes without the password, and byte-size mismatches are detected. The practical impact is metadata integrity, not document confidentiality.

Severity: medium / P2. Final decision: reportable.
