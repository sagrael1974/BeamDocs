# BD-SEC-001 Attack Path

Attack path:
1. User restores a password-valid `.bdbak` from a malicious, corrupted or buggy provider/source.
2. Staging decrypts all entries and returns success.
3. Commit writes the first valid entry to the main document repository.
4. A later entry fails PDF validation, secure storage or repository save.
5. Restore returns an issue state, but earlier documents remain committed and OCR may already be queued.

Counterevidence: existing documents are not overwritten; failed entry artifacts are cleaned. This limits severity but does not satisfy the plan's no-partial-commit invariant.

Severity: low / P3. Impact is integrity and user trust, not remote compromise. Final decision: reportable.
