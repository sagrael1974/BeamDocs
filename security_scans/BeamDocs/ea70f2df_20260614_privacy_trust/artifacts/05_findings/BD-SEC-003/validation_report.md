# BD-SEC-003 Validation

Finding: encrypted PDFs are materialized into stable plaintext cache files.

Rubric:
- [x] Sensitive source: encrypted local document PDFs.
- [x] Sink: plaintext file under `cacheDir/SecureDocumentRead`.
- [x] Missing guard: no scoped caller lifecycle cleanup after normal use.
- [x] Impact: weakens encryption-at-rest guarantees.
- [x] Counterevidence checked: cleanup occurs on decrypt failure and document delete, not after share/OCR/sign/backup usage.

Evidence: `EncryptedSecureDocumentStore.kt:50` chooses a stable readable cache file; `:52` decrypts into it; `:127` deletes the cache copy only when the secure artifact is deleted.

Disposition: reportable. Confidence: high.
