# Dedupe Report

No cross-file dedupe merged independent findings.

- `BD-SEC-002` groups same-root privacy logging leaks in `PdfFileManager` and raw throwable logging in adjacent scan/OCR/signature flows because the remediation is the same: replace raw `Timber` calls with privacy-safe codes and remove raw path/name/Throwable logging.
- `BD-SEC-001`, `BD-SEC-003`, `BD-SEC-004`, `BD-SEC-005`, `BD-SEC-006` and `BD-SEC-007` remain separate proof tuples.
