# Reviewed Surfaces

| Surface | Risk Area | Outcome | Notes |
| --- | --- | --- | --- |
| `.bdbak` format and AAD | Tamper resistance | No issue found | v2 AAD includes header, canonical manifest bytes, and per-entry metadata; v1 remains compatibility-only. |
| Encrypted restore stream read | Oversized archive handling | No issue found | `readBdbakArchiveBytes` aborts once the stream exceeds the max archive limit. |
| Restore commit | No partial commit | Reported | BD-RESCAN-001 covers post-DB-commit scheduler failure cleanup. |
| SecureDocumentStore readable cache | Plaintext cache lifecycle | No issue found | Stable deterministic `materializePdf` cache was removed; internal reads cleanup in `finally`, share copies are unique TTL cache. |
| FileProvider share/open/print | Scoped PDF exposure | No issue found | ShareManager uses `createShareablePdfCopy` and keeps allowed roots constrained to app document roots and `SecureDocumentRead`. |
| App Lock startup gate | Locked content under gate | No issue found | `isInitializing` prevents `NavHost`, shell and FAB composition while the persisted setting is unknown. |
| Secure window policy | Recents/snapshot exposure | No issue found | `appLockEnabled` now forces secure window globally; sensitive-route behavior remains. |
| Privacy logging cleanup | Raw path/exception leakage | No issue found | Touched privacy flows now use safe reason strings; static privacy test blocks raw Throwable/path/message patterns in the scoped files. |
