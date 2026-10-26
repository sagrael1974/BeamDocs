# Control Inventory 2026-10-26

**Snapshot, not a living description.** State of `origin/main` a6e90be0, the
repository settings and the local agent configuration on 2026-10-26. Code,
CI and settings change after this date; re-check a row before relying on it.
Referenced from `MAINTAINABILITY_PLAN.md` phases K and SEC as their starting
point.

**Purpose.** Separate three situations that are easy to confuse:

- *instruction*: written in `AGENTS.md`, owner documents, `AI_LESSONS.md` or
  agent memory; followed only if the agent or Rafael follows it;
- *automatically checked*: a hook, a test or a CI job finds a violation, but
  nothing stops the change from landing;
- *impossible to bypass on that path*: a server-side or tool-side block that
  refuses the action. As of this snapshot, nothing in this category covers
  merging or pushing to `main`.

A green check means that the existing checks passed. It does not mean that any
check covers the risk of a given change. Protecting `main` (only through a PR,
with a required check) stops existing checks from being skipped; contracts,
regression tests and review decide whether those checks find the relevant
defects. Both are needed, and neither replaces the other.

## Legend

**Where it runs**

- **CC** - Claude Code: the `PreToolUse` hook in `.claude/settings.json`
  (`scripts/agent_guard.py`). It sees only Claude Code tool calls.
- **CX** - Codex: reads `AGENTS.md`. `~/.codex/config.toml` has no hooks (only
  `notify`), and the project is `trust_level = "trusted"`.
- **Local** - only when someone runs `scripts/codex_check.ps1`; any agent or
  person can.
- **CI** - GitHub Actions on a PR to `main` or `codex/**`, and on a push to
  `main`. It checks the code whoever wrote it (Claude, Codex or a person).
- **GH** - a server-side GitHub block. None is configured, see section A.

**Status**

- **code** - checked by reading the code, workflow or configuration.
- **executed** - confirmed by running a command or by an observed event.
- **unverified** - stated from documentation or inference; not checked here.

No test was run for this inventory. "code" says what a gate checks, not that it
passes today.

## A. Git and integration

| Rule / risk | Mechanism | Where | Detects | Does not detect | Blocks merge | Status |
|---|---|---|---|---|---|---|
| No branch protection on `main` | none | GH | - | - | no: `GET /repos/sagrael1974/BeamDocs/branches/main/protection` and `.../rulesets` answer 403 "Upgrade to GitHub Pro or make this repository public" | executed |
| Auto-merge waits for CI | none | GH | - | - | no: `allow_auto_merge` is false, and with no required check `gh pr merge --auto` merged #188 seconds after opening, before CI started (2026-10-15) | executed |
| No edits on `main` | `agent_guard.py` | CC | Edit/Write/NotebookEdit on a tracked file in a checkout on `main` | edits through Bash/PowerShell (sed, python, Out-File), Codex, manual edits | no (refuses the tool call only) | code |
| No `git commit -a` | `agent_guard.py` (regex) | CC | `commit -a`, `--all`, `-am` in command position | `git add -A` / `git add .` then commit; Codex; terminal | no | code |
| `codex/*` branch before the first edit | instruction (`AGENTS.md`) | CC, CX | - | everything | no | code |
| Merge only after green CI and Rafael's "scal" | instruction, Claude memory | CC; CX has no such memory | - | merge with red or running CI; direct push | no | code |
| Direct push to `main` | none | - | CI runs on the push, after the fact | - | no | code |
| Result for the current PR version | `pull_request` run, older run cancelled by `concurrency` | CI | tests the trial merge with the base (`refs/pull/N/merge`); the result is attached to the head SHA | nothing requires the result to exist; a head commit with `[skip ci]` gives 0 checks (#235). With a required check, a missing result blocks the merge | no | code; trial-merge semantics unverified here (GitHub documentation) |

## B. Verification

| Rule / risk | Mechanism | Where | Detects | Does not detect | Blocks merge | Status |
|---|---|---|---|---|---|---|
| Full gate before a PR | `codex_check.ps1 -Mode kotlin` | Local | architecture gates, compile of code and all test sources, unit tests of every module | lint (only in `-Mode ui`), androidTest execution, R8 | no | code |
| The same in CI | `ci.yml` job `Verify Android project` | CI | as above, plus `:app` lint (debug and release) and whitespace over the PR range | instrumented tests (compiled only), R8, lint of other modules; JDK 17 in CI versus 21 locally | no, report only | code |
| R8 and resource shrinker | `release-verify.yml` | CI nightly, PR to `release-candidate` | R8 and proguard-rule failures | anything on an ordinary PR; a red nightly run stops nothing | no | code |
| Room, migrations and races on real SQLite | `connectedDebugAndroidTest` | manual on A065 | what the tests cover, when someone runs them | anything in CI | no | code |
| Impact note and behavioral evidence | instruction (`codex/change-impact-rules`, b9be4be1, not yet on `main`) | CC, CX after merge | - | everything | no | code |

## C. Architecture and protected areas

| Rule / risk | Mechanism | Where | Detects | Does not detect | Blocks merge | Status |
|---|---|---|---|---|---|---|
| Module dependency direction | `ModuleDependencyDirectionTest`, `*ModuleBoundaryTest`, `NavigationContractBoundaryTest`, `PlatformPublicApiBoundaryTest` | Local, CI | wrong Gradle edges, `data` imports in features, feature -> feature, non-JVM domain code | bindings through DI in `:app`; behavior | no | code |
| One implementation site per protected rule | 4 gates: deletion owner (`documentDeletionGoesThroughTheSingleUseCase`, `everyOtherDeleteDocumentUserIsAccountedFor`), release entitlement bypass, PDF writes (`SecureDocumentStoreBoundaryTest`), escrow write site | Local, CI | a new caller outside the owner, for those 4 rules | other protected rules; a bypass inside the repository implementation itself (how C2 escaped the deletion gate); the 3 copies of the OCR-enqueue policy (C3) | no | code |
| Protected areas change only with approval | instruction | CC, CX | - | nothing detects that a diff touches a protected area | no | code |
| Size limits | size gates in `ModuleDependencyDirectionTest`, `RawDimensionRatchetTest` | Local, CI | `*Screen.kt`/`*Route.kt`, ViewModels, composables, at most 8 injected dependencies, parameters | data and storage classes (570-900 lines), composables in files with other names | no | code |
| Database migrations | `DatabaseMigrationCoverageTest` | Local, CI | a version without an exported schema, a migration without a test | migration correctness on real SQLite | no | code |
| Cancellation in catch-alls (48 sites) | instruction (`AI_LESSONS.md`) | CC, CX | - | everything | no | code |

The count of gates per protected area is not a coverage measure. Areas differ
in size, and one gate may check only a small part of a rule.

## D. Privacy and security

| Rule / risk | Mechanism | Where | Detects | Does not detect | Blocks merge | Status |
|---|---|---|---|---|---|---|
| No sensitive logs | `PrivacyLoggingStaticTest` | Local, CI | Timber outside bootstrap and `PrivacyLogger` in all production code; raw throwables and paths in about 28 listed files | new files in privacy flows that are not on the list | no | code |
| No telemetry, no network | `PrivacyBaselineConfigTest` | Local, CI | Firebase, Crashlytics, DataTransport by name in `build.gradle.kts`, `app/build.gradle.kts` and `gradle/libs.versions.toml`; `INTERNET`, `ACCESS_NETWORK_STATE` and `allowBackup` in the source manifest | permissions added by library manifests at merge time: the test reads `app/src/main/AndroidManifest.xml`, not the merged release manifest; SDKs under other names. It is a name search, not a dependency audit | no | code |
| Narrow FileProvider | `FileProviderHardeningConfigTest` | Local, CI | PDF-only roots, private provider, per-intent grants | sharing through other paths (SAF, share) | no | code |
| App Lock and secure window | `BeamSecurityPolicyTest` | Local, CI | policy rules: routes, timeout, screenshot consent | whether screens apply the policy (lifecycle, dialogs): device QA only | no | code |
| Billing in release | `ReleaseBillingBoundaryTest`, entitlement check in `ModuleDependencyDirectionTest` | Local, CI | fake entitlements in production code | - | no | code |
| Abandoned staged files (C0.2) | no test detects the scenario; `cleanup skips finalized session when document row is missing` pins the defective behavior | - | - | a staged PDF kept forever | no | code (verified 2026-10-25) |
| Races between save, OCR, cleanup and recovery (C0.1, C0.1a, C0.3, C0.4) | no test detects these scenarios; real-Room tests exist but run only by hand | - | - | the interleavings listed in the plan | no | code (verified 2026-10-25) |
| Dependency vulnerabilities | none | GH | - | known CVEs | no: `GET /repos/sagrael1974/BeamDocs/vulnerability-alerts` answers 404 to `sagrael1974` with `admin: true` (disabled for this endpoint); `GET .../automated-security-fixes` answers `{"enabled":false}` | executed |
| Secrets in the repository | none | - | - | - | no | unverified (GitHub secret scanning state not queried) |
| Security review of a change | on demand: CC `/security-review`, CX plugin `codex-security` (installed) | CC, CX when invoked | what the review looks for | nothing makes it run | no | code |

## E. Localization and navigation

| Rule / risk | Mechanism | Where | Detects | Does not detect | Blocks merge | Status |
|---|---|---|---|---|---|---|
| Localization keys | `StringResourceContractTest` | Local, CI | missing translations, orphaned keys | translation quality, clipped text | no | code |
| Top-level tabs and back | `TopLevelNavigationContractTest` | Local, CI | tab set, back behavior, bar visibility | - | no | code |

## Main gaps

1. Nothing blocks a merge or a direct push to `main`. Fix: GitHub Pro plus
   branch protection with the required check `Verify Android project`.
   Consequence: `[skip ci]` on a PR head blocks that PR, and the check's job
   name must not change without updating the rule.
2. No test detects the C0 scenarios, and real-Room tests never run in CI.
   Fix: each C0 slice adds its regression test (SEC2, SEC3); an emulator run
   in CI (Q3), nightly because of the minutes.
3. "One implementation site" is gated for 4 rules, and the deletion gate does
   not see a bypass inside the repository. Fix: K1.
4. Nothing detects that a diff touches a protected area. Fix: a path-based
   review trigger, extended by the impact note.
5. The privacy manifest check reads the source manifest, and the log check
   covers a hand-kept file list. Fix: check the merged release manifest; grow
   or replace the list.
6. Dependency vulnerability alerts are off. Fix: DQ9.

## Order agreed on 2026-10-26

1. After GitHub Pro is active: configure and verify protection of `main`.
2. Re-verify C0 on the current code, then fix it together with regression
   tests.
3. Run the relevant real-Room tests in CI.
4. Close the remaining gaps by risk, including the merged manifest and the
   scope of the logging check.
