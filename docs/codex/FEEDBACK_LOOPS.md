# Feedback Loops

Agents should tighten the loop between change, evidence and follow-up.

## Bug Reproduction Loop

1. Read the reported behavior and identify the smallest affected flow.
2. Inspect existing tests and recent changes.
3. Reproduce with a unit test, static check, build failure, device action or
   screenshot where practical.
4. Implement the narrow fix.
5. Re-run the same evidence path.
6. Add the missing rule to docs/tests/scripts if the failure is likely to recur.

## UI Loop

1. Identify target screen, primary action and protected interactions.
2. Check `BeamDocs_UI_System.md`.
3. Make the smallest layout/design change.
4. Compile.
5. Run screenshot/device QA when practical.
6. When text or layout changes, show Rafael the working screen, then take the
   captures in `WORKER_BRIEF.md` -> Look Evidence.
7. Report what was visually checked and what remains deferred.

## Privacy/Security Loop

1. Identify the touched boundary: storage, URI, OCR, logs, export/share,
   backup/restore, App Lock, billing or release.
2. Read `BeamDocs_Security_Privacy_Architecture.md`.
3. Add or run tests for the boundary.
4. Search for raw sensitive values where practical.
5. Verify failure behavior.
6. Include a privacy/security note in the final response.

## OCR/Smart QA Loop

1. Keep OCR and Smart Organization local.
2. Use stable keys/model values, not localized UI strings.
3. Prefer fixtures and redacted QA exports over one-off manual claims.
4. Do not log raw OCR text, entity values, titles, paths or URIs.
5. Run targeted intelligence tests and corpus gates when behavior changes.

## Release QA Loop

1. Start from `docs/qa/release-qa-matrix.md`.
2. Verify the candidate build on a 360dp-class device across light/dark,
   Polish/German and 1.0/1.5/2.0 font scale where required.
3. Capture only local, non-sensitive artifacts unless Rafael asks to preserve
   a specific artifact.
4. Convert failures into small scoped follow-up fixes instead of broadening the
   release pass.
5. Restore device overrides such as `font_scale`, `wm size` and `wm density`.

## Review Feedback Loop

When review feedback exposes a repeated pattern:

- fix the immediate issue
- decide whether it belongs in docs, tests, lint/static checks or scripts
- keep the encoded rule small and actionable
- avoid turning `AGENTS.md` into a long change log
