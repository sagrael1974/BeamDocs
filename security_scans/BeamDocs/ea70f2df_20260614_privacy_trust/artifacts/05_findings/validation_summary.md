# Validation Summary

Validation method: static source-to-sink tracing plus existing test review. Dynamic UI/device reproduction was not rerun during this read-only scan. Earlier targeted tests for `BeamSecurityPolicyTest`, `.bdbak`, encrypted store and migration had passed in this thread.

| id | disposition | confidence | validation note |
| --- | --- | --- | --- |
| BD-SEC-001 | reportable | high | Per-entry restore commits are explicit in code; tests cover all-success and single-entry failure but not rollback after prior success. |
| BD-SEC-002 | reportable | high | Direct interpolation of sensitive names/paths and raw Throwable logging are present. |
| BD-SEC-003 | reportable | high | Plaintext cache file lifecycle is visible in `materializePdf`; cleanup is not scoped to normal caller completion. |
| BD-SEC-004 | reportable | medium | Crypto construction authenticates header bytes only; practical impact is metadata/ref tamper, not PDF plaintext recovery. |
| BD-SEC-005 | reportable | medium | Unknown-size stream path uses `readBytes()` before enforcing archive max; no runtime PoC generated. |
| BD-SEC-006 | reportable | medium-high | Initial state and render branch support a cold-start flash risk; no Compose lifecycle test exists. |
| BD-SEC-007 | reportable | medium | Window policy excludes top-level document surfaces; device recents timing was not rerun. |
