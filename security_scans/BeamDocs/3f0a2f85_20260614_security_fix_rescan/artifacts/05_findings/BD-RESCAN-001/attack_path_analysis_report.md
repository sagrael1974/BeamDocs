# Attack Path Analysis: BD-RESCAN-001

## Title
Restore cleanup can delete committed restored PDFs when OCR enqueue fails after DB commit

## Affected Lines
- `app/src/main/java/com/rafaelpaula/beamdocs/backup/domain/CommitBdbakRestoreUseCase.kt:45-48` commits restored document rows, then enqueues OCR.
- `app/src/main/java/com/rafaelpaula/beamdocs/backup/domain/CommitBdbakRestoreUseCase.kt:50-51` catches the later exception and deletes prepared artifacts.
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/data/repository/DocumentsRepositoryImpl.kt:79-93` performs the atomic restored-document Room insert.

## Attack Path Steps
1. User runs encrypted `.bdbak` restore with valid entries.
2. Restore staging succeeds and `CommitBdbakRestoreUseCase` prepares secure PDFs and thumbnails.
3. `saveRestoredDocumentsAtomically(...)` commits restored metadata rows and returns document IDs.
4. `ocrScheduler.enqueue(id)` throws after commit, for example due to WorkManager initialization/state failure.
5. The broad catch runs `prepared.cleanupArtifacts()`, deleting the secure PDFs/thumbnails while committed rows remain.
6. The app can show restored library records whose file paths now point to deleted artifacts; the operation reports failure even though metadata was already committed.

## Attack Path Facts
- Assumptions: The `.bdbak` restore flow is a real production user workflow; OCR scheduling can throw because the interface is not typed as no-fail and delegates to WorkManager.
- In-scope status: In scope. The repository threat model explicitly treats backup/restore partial commits and data loss as security/privacy boundaries.
- Exposure/vector: Local user-driven restore, not network-exposed. Vector: `none/local-app-workflow`.
- Attacker input control: A malicious/corrupt archive is not required for this exact path; the trigger is a post-commit scheduler exception. A crafted large restore may increase operational pressure, but scheduler failure is the key precondition.
- Auth scope: Same-device, same-user workflow.
- Cross-boundary behavior: The issue crosses the restore data-safety boundary, not an authorization or tenant boundary.
- Impact surface: Runtime data integrity and local document availability. It can leave committed metadata pointing to deleted private artifacts.
- Mitigations present: Prepare phase validates all entries before commit; Room insert is atomic; pre-commit failures clean artifacts correctly.
- Counterevidence: The DB insert itself is atomic and existing tests cover save failure. This does not defeat the finding because the vulnerable exception point is after `saveRestoredDocumentsAtomically` returns.
- Blindspots: No dynamic throwing-scheduler PoC was added to the target tree during this scan. Static trace is direct and existing tests show the missing coverage gap.
- Confidence: High for bug existence; medium for practical frequency.

## Severity Calibration
Impact: medium for BeamDocs because restore no-partial-commit is a declared privacy/data-safety invariant and deleting document artifacts after DB commit can cause local data loss/inconsistent records.

Likelihood: low to medium. The restore flow is reachable by normal users, but exploitation depends on a scheduler exception after DB commit rather than broad attacker-controlled input.

Final severity: Low (`P3`). This is not high/critical: there is no remote reachability, auth bypass, code execution, cross-user impact, or data exfiltration. It remains reportable because BeamDocs explicitly treats restore atomicity and no silent data loss as security/privacy release criteria.

## Final Policy Decision
Reportable as P3/low.

## Recommended Fix
Move OCR enqueue outside the rollback/cleanup catch after the DB commit has succeeded. Treat enqueue as best-effort per ID with privacy-safe logging, or ensure any post-commit failure rolls back committed rows and artifacts together. Add a unit test with a throwing `OcrScheduler` asserting that committed restored documents keep their artifacts and return a coherent result.
