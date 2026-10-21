---
name: beamdocs-first-user
description: Prepare a screenshot-only first-use BeamDocs tester on a disposable local Android emulator. Use for a simulated new user exploration without source access; not for source review or implementation.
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
The tester receives only `tester.md` from this skill folder and screen results.
Read that file only when preparing or reviewing the tester instructions.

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
