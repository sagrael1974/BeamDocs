# Finding Discovery Report

Scope: diff scan of commit `3f0a2f85` against `ea70f2df2cfdc71d528be873f44f172e1ca76701`.

Coverage: every row in `deep_review_input.csv` has a completion receipt in `work_ledger.jsonl`. Subagents were not used because the callable multi-agent tool policy requires explicit user authorization for subagents/delegation.

## Candidate Findings

### BD-RESCAN-001 - Restore cleanup can delete committed restored PDFs when OCR enqueue fails after DB commit

Affected locations:
- `app/src/main/java/com/rafaelpaula/beamdocs/backup/domain/CommitBdbakRestoreUseCase.kt:45` DB atomic restore metadata insert.
- `app/src/main/java/com/rafaelpaula/beamdocs/backup/domain/CommitBdbakRestoreUseCase.kt:48` OCR scheduler enqueue after DB commit.
- `app/src/main/java/com/rafaelpaula/beamdocs/backup/domain/CommitBdbakRestoreUseCase.kt:50-51` catch cleans prepared artifacts after any later exception.
- `app/src/main/java/com/rafaelpaula/beamdocs/documents/data/repository/DocumentsRepositoryImpl.kt:79-93` atomic insert returns IDs before enqueue.

Source: valid user-selected `.bdbak` restore plus a WorkManager/OCR scheduler exception after Room insert.

Broken control: prepare-then-commit protects pre-DB failures, but the catch scope still covers post-commit scheduler work and deletes files without rolling back committed rows.

Impact: restored rows can remain in the document library while their secure PDFs/thumbnails have been deleted, violating the no-partial-commit restore invariant.

Validation recommended: yes.
