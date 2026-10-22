---
name: beamdocs-first-user
description: Prepare a screenshot-only BeamDocs user simulation on a disposable Android emulator, with experienced-organizer or new-user perspectives, broad screen coverage and visual design feedback. Use without source access; not for source review or implementation.
---

# BeamDocs First User

This skill is for the operator preparing a separate tester. Do not perform the
blind test in a conversation that already knows the application. Do not pass
this skill, repository instructions, source, product documentation, expected
navigation, past findings or conversation history to the tester.

Use the repository's `scripts/first_user/run.py` to prepare a disposable emulator
and start a new, ephemeral Codex CLI session with the existing login, without
an API key. A live hook isolation probe must pass before testing. See
`docs/codex/FIRST_USER_TESTER.md` for operator commands and verified limitations.
The tester receives only `tester.md`, the selected fixed profile and screen results.
Read that file only when preparing or reviewing the tester instructions.
The default `experienced-organizer` profile uses `profiles/experienced-organizer.md`:
new to BeamDocs, familiar with scanner apps, focused on organizing and finding scans.
Use `start --persona new-user` for the general first-use perspective instead.
Both include task exploration, a broad screen/design review and an evidence-based
coverage map. Neither guarantees exhaustive functional coverage. Without a prepared
camera scene, skip scan execution and mark scanning unverified. Honor explicit
requests to edit instructions only: do not launch a probe, emulator or tester.

Before each app audit, read `FIRST_USER_TESTER.md` sections **Required operator
preflight** and **Follow-up test coverage**. Rafael has authorized the operator
to enable the existing debug screenshot option through Settings and its
confirmation on this disposable synthetic-data emulator. Verify a readable PDF
screenshot before starting the tester; recheck after every app-process restart.
Record setup interventions and do not claim untouched first launch after setup.
Carry every coverage row into the run's checklist, with evidence or an explicit
pending reason. Prepare multiple fixtures for organization/multi-selection;
the default single PDF is insufficient. Do not silently mark remaining rounds
complete after a broad screen tour. Do not forward the operator checklist or
past findings to the blind tester; its reusable task goals live in `tester.md`.

Use synthetic documents exclusively. Preparing this tester does not authorize
clearing an existing app, connecting a personal phone, making purchases, sharing
documents with recipients, or changing production code. Capture a setup failure
as an environment limitation, not a product finding.

The controller exposes only screenshots and bounded input gestures; it has no
source-reading, log, UI-tree, deep-link, database or arbitrary shell operation.
The launcher disables other context sources, denies source filesystem access
and uses a PreToolUse allowlist for screen calls. Generic tool descriptions may
remain visible; actual prohibited execution must fail the live probe. Hooks
are a guardrail, not a complete OS boundary against a compromised CLI/controller
or untested tool paths. Do not describe a failed probe as an isolated run.
