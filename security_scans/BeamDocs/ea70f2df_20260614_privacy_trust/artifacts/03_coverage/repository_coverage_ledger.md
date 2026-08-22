| row | boundary | files checked | family | disposition | evidence |
| --- | --- | --- | --- | --- | --- |
| COV-001 | .bdbak restore | CommitBdbakRestoreUseCase, BdbakRestoreStager, RunEncryptedRestoreUseCase | restore integrity/no partial commit | reportable BD-SEC-001 | Per-entry commit can leave earlier restored docs committed when later entry fails. |
| COV-002 | privacy logging | PdfFileManager, ScanViewModel, PrivacyLogger | sensitive path/name logging | reportable BD-SEC-002 | FileName/path values reach Timber error messages. |
| COV-003 | local document crypto | DocumentEnvelopeCipher, DocumentEncryptionKeyProvider, EncryptedSecureDocumentStore | AES-GCM nonce/key misuse | suppressed | Encryption init lets provider generate nonce; decrypt uses stored GCMParameterSpec; no manual encrypt IV. |
| COV-004 | FileProvider/share | ShareManager, file_paths.xml, AndroidManifest.xml | broad provider exposure/path traversal | suppressed | Canonical path and .pdf extension required before FileProvider URI; roots are narrow plus legacy external documents. |
| COV-005 | App Lock route gate | AppLockGate, AppLockViewModel, NavGraph | lock bypass | suppressed | Locked state suppresses NavHost/FAB/bottom nav and consumes Back; prompt cancel refreshes locked state. |
| COV-006 | FLAG_SECURE | BeamSecurityPolicy, SecureWindowEffect | screenshot protection gaps | deferred | Route-level policy covers main sensitive routes; full device/screenshot QA not rerun in this scan. |
