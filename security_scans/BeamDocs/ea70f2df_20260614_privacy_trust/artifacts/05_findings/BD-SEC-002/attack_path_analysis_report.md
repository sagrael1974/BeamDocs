# BD-SEC-002 Attack Path

Attack path:
1. User imports/scans/signs a document with a sensitive filename or provider path.
2. A storage, PDF, OCR or signing failure occurs.
3. Raw file names, paths or `Throwable` details are sent to Timber.
4. Debug logs, support exports, local QA artifacts or future crash logging can expose document metadata.

Counterevidence: BeamDocs currently has no approved external crash/analytics SDK. This lowers likelihood, but the privacy architecture explicitly forbids these log values because diagnostics often become support artifacts.

Severity: low / P3. Final decision: reportable.
