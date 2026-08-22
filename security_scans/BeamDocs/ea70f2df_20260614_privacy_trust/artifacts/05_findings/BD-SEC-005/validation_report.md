# BD-SEC-005 Validation

Finding: `.bdbak` restore can read an oversized unknown-length stream into memory.

Rubric:
- [x] User-controlled source: SAF `Uri` selected for restore.
- [x] Sink: `InputStream.readBytes()`.
- [x] Missing guard: streaming read cap when `OpenableColumns.SIZE` is absent or unreliable.
- [x] Impact: memory pressure or crash.
- [x] Counterevidence checked: known sizes over the limit are rejected before read, and post-read size is checked.

Evidence: `RunEncryptedRestoreUseCase.kt:29` size is optional; `:38-39` reads all bytes before `:45` enforces max archive size.

Disposition: reportable. Confidence: medium.
