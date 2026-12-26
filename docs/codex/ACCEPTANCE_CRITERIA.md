# Acceptance Criteria

Use these criteria before calling a task done.

## All Changes

- Scope stayed inside the requested task.
- Protected flows were not changed without explicit approval.
- Existing project patterns were followed.
- Unrelated user changes were not reverted, staged or reformatted.
- Verification was run or skipped with a concrete reason.
- The final response follows `AGENTS.md` -> Final Response.

## Process Completeness

For every behavior change in a protected area (`AGENTS.md` -> Protected
Areas). These show that the process ran; none of them
proves that the behavior is correct, cleans up or is secure.

- A PR that changes production code and touches no protected area keeps the
  section as one line, `None: no protected area touched.`, and the items
  below do not apply to it (Rafael, 2026-12-06). The line is the author's
  claim: review judges it, and a PR that turns out to touch a protected area
  owes the full section. When unsure, it is a protected area.
- The PR body has a `## Contract and impact` section. It names the changed
  contract, its owning module, its consumers and test doubles, and the
  protected boundaries it touches.
- The same section has an impact note for privacy, security and data safety:
  affected data, boundaries, failure modes and the verification chosen, or one
  line on why no relevant impact is expected.
- When the PR changes production code (any path under `src/main/`),
  `codex_check.ps1 -Mode pr` fails without that section (K2b). It checks
  presence only; review judges the content.
- A missing contract is written down in its owner document in the same slice,
  at minimum size, with four fields: purpose, invariants, consumers, and the
  tests that prove each invariant (for a bug fix, a test that failed before
  the fix). A check that each listed test exists proves completeness only.
  Current code is not automatically the intended contract:
  behavior that neither an owner document nor Rafael confirms is marked as
  observed, and a conflict is flagged, not documented as intended.
- A protected decision still has one implementation site. Several callers are
  correct; a copied policy or a path that bypasses the owner is not.

## Behavioral Evidence

Apply the items that match the change. These are what prove behavior.

- Bug fix: a regression test that fails before the fix and passes after it.
  If that cannot be shown, say so and why. New features and refactors need
  tests for the changed behavior, not a before/after failure.
- Changed repository or contract semantics: the affected consumers and test
  doubles are checked. Where practical, one shared contract test runs against
  both the production implementation and the fake. A test that runs only
  against a fake does not show that production meets the contract.
- Persistence or file lifecycle: the applicable write, abandon, cancel,
  failure, restart and cleanup paths are covered, including that data still
  in use is kept.
- Concurrency fix: the test forces the competing operations into the order
  that failed. A smoke or happy-path run that passes is not evidence that a
  race is fixed.
- A static gate (owner registry, directory list, naming or existence check)
  is reported as a structural check. It shows that a rule's shape holds, not
  that the behavior is correct.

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
  before the change is offered as a PR or reported as done; for a small slice
  (`WORKER_BRIEF.md` -> Test Size) green CI replaces the local gate.

## Compose UI

- One clear primary action remains visible where relevant.
- Loading, empty, error and success states are preserved or improved.
- Polish/German and long labels are considered.
- The look check and the look evidence (`WORKER_BRIEF.md` -> Look Check, Look
  Evidence) are done or explicitly deferred.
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
