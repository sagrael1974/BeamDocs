# BeamDocs Project Harness

This is the local operating harness for agents. It makes the repository legible,
bootstrappable and verifiable without relying on memory or external tools.

## Environment

BeamDocs is developed on Windows with PowerShell.

Required local tools:

- JDK compatible with the Android Gradle Plugin.
- Android SDK installed under `%LOCALAPPDATA%\Android\Sdk`.
- Gradle wrapper from this repository: `.\gradlew.bat`.
- Optional Android device/emulator for UI/device QA.
- Python only for local OCR QA/model scripts.

SDK variables and every command: `docs/codex/COMMANDS.md`.

## Where The Loop Lives

- Task loop and read order: `AGENTS.md` -> Read Order and Default Task Protocol.
- Gate modes of `scripts/codex_check.ps1`: `docs/codex/COMMANDS.md` -> Harness
  Script.
- Dirty tree, staging and scratch artifacts: `docs/codex/GIT_WORKFLOW.md` and
  `docs/README.md` -> Local Artifacts.
- Feedback loops per change type: `docs/codex/FEEDBACK_LOOPS.md`.

## Continuous Integration

Two workflows, with different jobs:

- `.github/workflows/ci.yml` (`verify`) - runs for pushes to `main` and for pull
  requests based on `main` or on `codex/**`, so a stacked PR is covered too.
  It checks the pushed range with `git diff --check`, the architecture gates,
  every module's unit tests, `lintDebug` in every module, and
  `:app:compileReleaseKotlin` plus `lintRelease` in every module. It does **not** run R8 or the shrinker.
  A change that touches only documentation (`*.md` and `docs/**`, never
  `Privacy_Policy.md`, `AGENTS.md`, the protected-decision registry or a
  source set; `scripts/ci_docs_only_change.sh`)
  runs the whitespace check and skips the Gradle steps, so the job still
  reports success in well under a minute. Do not replace this with a
  workflow-level `paths-ignore`: a required check that never reports blocks
  the PR. A new test that reads a documentation file must be added to the
  script's exception list.
- `.github/workflows/release-verify.yml` (`bundle`) - `:app:bundleRelease`, the
  only place R8 and the resource shrinker run. Triggered by pull requests based
  on `release-candidate`, by `workflow_dispatch`, and nightly. Only the
  PR-triggered run can ever be a required check; the nightly build is an extra
  net, not a gate.

`main` is a protected branch (read back from the GitHub API on 2026-12-05 and
2026-12-06): the `Verify Android project` check is required, for administrators
too. The branch does not have to be up to date with `main` (`strict: false`)
and no review is required. A documentation-only PR gets the same check from the
short docs-only run described above. Read the protection back before relying on
it after a change of the GitHub plan or of the repository settings.
