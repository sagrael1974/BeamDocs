# Codex Task Routing

Use this file to choose the smallest useful context and verification set.

## Documentation Only

Read:

- `AGENTS.md`
- affected docs
- `docs/README.md`

Verify:

- `git diff --check`
- inspect scoped docs diff

## Kotlin / Compose Implementation

Read:

- `BeamDocs_Project_Memory.md`
- `BeamDocs_Development_Rules.md`
- feature-specific source files
- `BeamDocs_UI_System.md` for UI/layout changes
- `BeamDocs_App_Flow.md` for workflow/navigation changes

Verify:

- targeted unit tests when logic changes
- `:app:compileDebugKotlin`
- `git diff --check`
- screenshot/device QA when layout-sensitive

## Architecture Or Module Boundary

Read:

- `ARCHITECTURE.md`
- `BeamDocs_Development_Rules.md`
- relevant Gradle files and tests

Verify:

- `ModuleDependencyDirectionTest`
- affected module tests
- `:app:compileDebugKotlin`
- `git diff --check`

## Privacy / Security

Read:

- `BeamDocs_Security_Privacy_Architecture.md`
- `BeamDocs_Development_Rules.md`
- `BeamDocs_Project_Memory.md`
- `BeamDocs_App_Flow.md` if user workflow is touched

Verify:

- targeted privacy/security tests
- leak/static checks where practical
- failure/rollback tests for storage, backup, restore or crypto
- `:app:compileDebugKotlin`
- `git diff --check`

Final response must include a privacy/security note.

## OCR / Smart Organization

Read:

- `BeamDocs_Project_Memory.md`
- `BeamDocs_Development_Rules.md`
- privacy architecture if OCR text, artifacts, logging or diagnostics are
  touched

Verify:

- targeted OCR/Smart domain tests
- corpus/benchmark tests when classifier behavior changes
- privacy-safe logging review
- compile and diff check

## Backup / Restore / Storage

Read:

- `BeamDocs_Security_Privacy_Architecture.md`
- `BeamDocs_Development_Rules.md`
- `BeamDocs_App_Flow.md` if UI/workflow changes

Verify:

- wrong password, tamper, corruption, interruption or no-partial-commit tests
  where relevant
- storage/FileProvider tests for export/share/open changes
- compile and diff check

## Billing / Pro / Release

Read:

- `BeamDocs_Project_Memory.md`
- `BeamDocs_Development_Rules.md`
- `BeamDocs_Security_Privacy_Architecture.md`

Verify:

- release entitlement boundary tests
- dependency/asset checks for debug-only model/runtime assets
- release build or scoped release check when practical
- compile and diff check

## UI Design / Token Cleanup

Read:

- `BeamDocs_UI_System.md`
- `BeamDocs_Project_Memory.md`
- relevant feature source
- v3 mockups only when the task explicitly asks for redesign/matching

Verify:

- compile
- screenshot/device QA when practical
- Polish/German and 150%/200% font scale when text/layout is touched
- diff check

Keep token cleanup slices narrow. Do not mix with behavior, navigation, billing,
storage, OCR or signature changes unless explicitly scoped.
