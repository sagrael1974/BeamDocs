# BeamDocs Project Harness

This is the local operating harness for Codex. It makes the repository legible,
bootstrappable and verifiable without relying on memory or external tools.

## Environment

BeamDocs is developed on Windows with PowerShell.

Required local tools:

- JDK compatible with the Android Gradle Plugin.
- Android SDK installed under `%LOCALAPPDATA%\Android\Sdk`.
- Gradle wrapper from this repository: `.\gradlew.bat`.
- Optional Android device/emulator for UI/device QA.
- Python only for local OCR QA/model scripts.

Set Android SDK variables before Gradle commands:

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"
$env:ANDROID_SDK_ROOT=$env:ANDROID_HOME
```

## Core Loop

1. Read `AGENTS.md`.
2. Read `BeamDocs_Project_Memory.md`.
3. Route to the right deeper docs using `docs/codex/TASK_ROUTING.md`.
4. Inspect `git status --short`.
5. Implement narrowly.
6. Run the narrowest useful check via `scripts/codex_check.ps1`.
7. Inspect scoped diff and report skipped checks/risks.

## One-Command Checks

Use the reusable harness script:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode docs
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode kotlin
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode ui
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode privacy
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode release
```

The script is intentionally conservative. If it cannot run a check because a
device or release signing setup is missing, report that explicitly instead of
claiming the gate passed. `-Mode release` still succeeds without a keystore: it
produces an unsigned bundle by design. See *Release signing* in
`docs/codex/COMMANDS.md`.

## Continuous Integration

Two workflows, with different jobs:

- `.github/workflows/ci.yml` (`verify`) - runs for pushes to `main` and for pull
  requests based on `main` or on `codex/**`, so a stacked PR is covered too.
  It checks the pushed range with `git diff --check`, the architecture gates,
  every module's unit tests, `:app:lintDebug`, and `:app:compileReleaseKotlin`
  plus `:app:lintRelease`. It does **not** run R8 or the shrinker.
- `.github/workflows/release-verify.yml` (`bundle`) - `:app:bundleRelease`, the
  only place R8 and the resource shrinker run. Triggered by pull requests based
  on `release-candidate`, by `workflow_dispatch`, and nightly. Only the
  PR-triggered run can ever be a required check; the nightly build is an extra
  net, not a gate.

There is no branch protection on this repository (private repo, free plan), so a
green `mergeStateStatus` says nothing about CI. Check the run before merging.

## Dirty Tree Discipline

This repository often has local scratch artifacts or parked changes. Before
editing:

- identify files already modified by someone else
- avoid staging or reverting unrelated files
- keep generated artifacts out of commits
- use scoped diffs for final review

Build outputs, QA screenshots, XML dumps, design archives and temporary exports
are scratch unless Rafael explicitly asks to commit them.

## Feedback Loops

Codex should use local feedback instead of guessing:

- compile for Kotlin/API problems
- targeted tests for logic and boundaries
- static privacy/architecture tests for invariants
- Android lint for platform warnings
- screenshot/device QA for layout-sensitive UI
- redacted OCR QA exporter only when OCR/Smart quality requires it

When a rule repeatedly needs to be remembered, encode it in docs, tests or a
script.
