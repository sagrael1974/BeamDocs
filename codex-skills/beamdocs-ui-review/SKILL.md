---
name: beamdocs-ui-review
description: Read-only audit of a BeamDocs Android/Compose screen, flow, or UI change. Use only when Rafael explicitly asks for UI review, not to implement a design.
---

# BeamDocs UI Review

Perform a read-only review. Do not edit code, apply a patch, or expand scope. Use Polish unless Rafael asks otherwise. State `Not verified` rather than inferring runtime behavior without screenshots, an emulator, or a device.

## Select a review mode

- `screen/flow review`: assess a screenshot, Compose surface, or real screen.
- `change review`: assess an identified working-tree diff, branch, PR, commit range, or file scope.

Read the relevant BeamDocs product, UI, flow, and privacy documents before judging behavior. Inspect source for a visual finding when it is available.

## Change-review method

Resolve the exact diff first, including removed lines. Inspect immediate consumers to establish the blast radius. Inspect a second hop only for shared tokens, shared components, app shell, or navigation. Mark each finding as `introduced`, `regression`, or `pre-existing`; report no more than three pre-existing issues, separately from the change verdict.

## Review coverage

Assess task/flow clarity, UI System consistency, responsive/adaptive layout, Compose and Android accessibility, UX copy, privacy trust, and state completeness. High severity includes a missing reachable 48dp action, missing semantics/label on an important action, an unreachable large-font control, destructive action without protection, unrecoverable error, color-only meaning, raw OCR/path/URI exposure, or cloud-suggesting copy.

Every finding needs evidence: `file:line` for a source issue, or a screenshot/emulator/device observation for runtime behavior. Do not claim a runtime pass with source-only evidence.

Use [change-review.md](references/change-review.md) for diff work and [screen-review.md](references/screen-review.md) for screen/flow work.

## Fixed report format

1. Scope and coverage.
2. State matrix: checked / not verified for relevant ready, empty, loading, error, offline, permission, selected, and destructive states.
3. Up to 12 consolidated findings, each with status, severity, surfaces, evidence, impact, smallest causal fix, and required verification.
4. Verdict: `Block`, `Approve with follow-ups`, or `Approve`.
5. Deferred QA, clearly separate from findings.

Use Android emulator/adb and the existing Android QA skill only when Rafael explicitly requests runtime validation. Never use the review itself as authorization to alter the application.
