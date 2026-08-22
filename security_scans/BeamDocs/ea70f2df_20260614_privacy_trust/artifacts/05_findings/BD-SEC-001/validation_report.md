# BD-SEC-001 Validation

Finding: `.bdbak` restore can partially commit after staging success.

Rubric:
- [x] User-controlled input: selected `.bdbak` archive contents after password-based decrypt.
- [x] Sink/control: `saveDocument()` commits each restored document to the main repository.
- [x] Missing guard: no all-entry PDF validation or transaction before the first main-index commit.
- [x] Impact: partial restore despite `COMMIT_FAILED`.
- [x] Counterevidence checked: staging validates encryption/manifest/size, but not PDF validity for every entry.

Evidence: `CommitBdbakRestoreUseCase.kt:30` loops entries; `:71` calls `documentsRepository.saveDocument`; `:42` only increments `failed` after later failures. Existing tests do not cover valid first entry plus invalid later entry rollback.

Disposition: reportable. Confidence: high.
