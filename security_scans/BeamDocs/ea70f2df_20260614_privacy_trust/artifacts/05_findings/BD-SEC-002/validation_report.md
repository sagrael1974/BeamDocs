# BD-SEC-002 Validation

Finding: raw file names, paths and exceptions are logged in privacy-sensitive flows.

Rubric:
- [x] Sensitive source: imported display names, generated document names, internal paths, SAF/provider exceptions.
- [x] Sink: `Timber.e/d` log calls.
- [x] Missing guard: values bypass `PrivacyLogger`, `SafeErrorCode` and redaction wrappers.
- [x] Impact: debug/log/QA collection can expose sensitive metadata.
- [x] Counterevidence checked: some newer backup/share paths use redacted URI or privacy logger, but legacy PDF/scan/OCR/signature paths do not.

Evidence: `PdfFileManager.kt:74`, `:77`, `:110`, `:142`, `:171`, `:191`, `:201`; `ScanViewModel.kt:259`, `:310`, `:319`, `:334`; `OcrWorkProcessor.kt:106`, `:154`; signature repository logging.

Disposition: reportable. Confidence: high.
