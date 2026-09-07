# Acceptance Criteria

Use these criteria before calling a task done.

## All Changes

- Scope stayed inside the requested task.
- Protected flows were not changed without explicit approval.
- Existing project patterns were followed.
- Unrelated user changes were not reverted, staged or reformatted.
- Verification was run or skipped with a concrete reason.
- Final response names touched files, verification, skipped checks and risks.

## Documentation

- The doc has a clear owner/purpose.
- It links to deeper sources instead of duplicating large sections.
- Commands are copyable and match the current project structure.
- `git diff --check` passes.

## Kotlin / Domain Logic

- Business rules live outside composables.
- Errors are typed or mapped to safe user-facing states.
- Targeted tests cover changed logic and important edge cases.
- `:app:compileDebugKotlin` passes, and `codex_check.ps1 -Mode kotlin` passes
  before the change is offered as a PR or reported as done.

## Compose UI

- One clear primary action remains visible where relevant.
- Loading, empty, error and success states are preserved or improved.
- Polish/German and long labels are considered.
- 150%/200% font scale is checked or explicitly deferred.
- Touch targets remain at least 48dp.
- Screenshot/device QA is run when practical for layout-sensitive changes.

## Privacy / Security

- No raw OCR, document titles, entity values, paths, SAF URIs, signatures or
  password material enter logs, UI state, Room, DataStore or navigation args.
- FileProvider/SAF/share/export scopes remain narrow.
- Temporary readable caches are scoped and cleaned according to policy.
- Backup/restore/storage changes cover failure and rollback behavior.
- Final response includes the touched privacy boundary and residual risk.

## Architecture

- Module dependency direction remains valid.
- Domain modules stay JVM-only.
- Feature modules do not depend on data implementation packages.
- New exceptions are documented with owner, reason and removal plan.
- `ModuleDependencyDirectionTest` passes when architecture boundaries are
  touched.

## Release-Oriented Work

- Fake Pro entitlements and hidden toggles remain out of release source sets.
- Debug-only model/runtime assets are excluded unless explicitly approved.
- Manifest permissions and dependencies match the privacy/Data Safety story.
- Release build/checks are run or clearly deferred.
- `docs/qa/release-qa-matrix.md` is completed or any missing rows are tracked
  as scoped release follow-ups.
