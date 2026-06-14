# BD-SEC-005 Attack Path

Attack path:
1. User selects a `.bdbak` from a malicious or buggy SAF provider that omits size.
2. BeamDocs opens the stream and calls `readBytes()`.
3. Provider streams data larger than the archive limit.
4. App allocates until memory pressure/crash before rejecting the archive.

Counterevidence: this is user-mediated and local, not remote unauthenticated input. It is a bounded availability/privacy-hardening issue.

Severity: low / P3. Final decision: reportable.
