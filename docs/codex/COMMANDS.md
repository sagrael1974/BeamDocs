# BeamDocs Commands

Run commands from the repository root in PowerShell.

## BeamDocs Agent Skills

Validate the versioned skills without changing an installation:

```powershell
.\scripts\install_agent_skills.ps1 -Target Codex
```

Install or update all three skills. Existing BeamDocs skill folders are backed
up under the destination; unrelated skills are left untouched.

```powershell
.\scripts\install_agent_skills.ps1 -Target Codex -Apply
.\scripts\install_agent_skills.ps1 -Target Claude -Apply
```

For an isolated install test, use a temporary destination. `-WhatIf` performs
validation and reports the action without writing files.

```powershell
.\scripts\install_agent_skills.ps1 -Target Codex -Destination <temp-path> -Apply -WhatIf
```

## Android Environment

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"
$env:ANDROID_SDK_ROOT=$env:ANDROID_HOME
```

## JDK

Local builds and tests run on JDK 17, the same as CI (Temurin 17), so JVM tests
see the same locale data. The bytecode target stays 11; toolchain and target
are separate settings.

- Install: `winget install EclipseAdoptium.Temurin.17.JDK`.
- Verify detection: `.\gradlew.bat javaToolchains` must list Temurin 17.
- The Gradle daemon JDK comes from `gradle/gradle-daemon-jvm.properties`
  (`toolchainVersion=17`); `JAVA_HOME` no longer picks it. `gradlew.bat` itself
  still needs any JDK in `JAVA_HOME` or on `PATH` to start the thin client.
- Kotlin, KSP and test tasks use `jvmToolchain(17)` from `BuildLogic.kt` (and
  `app`, `benchmark`).
- Android Studio itself stays on its bundled JBR; Gradle in the IDE should use
  the daemon JVM criteria or JDK 17.
- There is no toolchain auto-download. A missing JDK 17 fails with a
  "No matching toolchain" or daemon JVM criteria error: install it, do not
  add a resolver plugin.

## Build Checks

The Kotlin daemon can be flaky on this machine. If its connection fails but
Gradle falls back to compiling without it and ends with `BUILD SUCCESSFUL`, the
run is valid. Use `--no-daemon` when stability matters.

Compile the main debug Kotlin surface:

```powershell
.\gradlew.bat :app:compileDebugKotlin --console=plain
```

Assemble debug APK:

```powershell
.\gradlew.bat :app:assembleDebug --console=plain
```

Release candidate build check. Use `bundleRelease`, not `assembleRelease`: the
App Bundle is the shipping artifact, and it is what runs R8 and the resource
shrinker over the real output.

```powershell
.\gradlew.bat :app:bundleRelease --console=plain
```

### Release signing

`signingConfigs` in `app/build.gradle.kts` reads four values, from
`local.properties` first and the environment second:

| `local.properties` key | Environment variable |
|---|---|
| `beamdocs.signing.storeFile` | `BEAMDOCS_SIGNING_STORE_FILE` |
| `beamdocs.signing.storePassword` | `BEAMDOCS_SIGNING_STORE_PASSWORD` |
| `beamdocs.signing.keyAlias` | `BEAMDOCS_SIGNING_KEY_ALIAS` |
| `beamdocs.signing.keyPassword` | `BEAMDOCS_SIGNING_KEY_PASSWORD` |

`storeFile` resolves relative to the repository root. There are three outcomes
and no fourth:

1. **None of the four set** - unsigned bundle, on purpose. This is what CI does.
   An unsigned bundle still validates R8, the shrinker and `src/release`.
2. **All four set and the keystore exists** - signed bundle.
3. **Anything partial, or a keystore named but not on disk** - the build fails
   at configuration time with a message naming the missing keys. It never
   degrades quietly to an unsigned artifact.

`local.properties`, `*.jks` and `*.keystore` are gitignored. Do not put the
keystore or any of these values into the repository, CI secrets or a log.

## Tests

Default unit test suite:

```powershell
.\gradlew.bat :app:testDebugUnitTest --console=plain
```

Architecture gate:

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.rafaelpaula.beamdocs.architecture.*" --console=plain
```

Privacy gate:

```powershell
.\gradlew.bat :core:privacy:test --tests "com.rafaelpaula.beamdocs.core.privacy.*" --console=plain
.\gradlew.bat :app:testDebugUnitTest --tests "com.rafaelpaula.beamdocs.core.privacy.*" --console=plain
.\gradlew.bat :app:verifyReleasePrivacy --console=plain
```

`:app:verifyReleasePrivacy` (build-logic plugin `beamdocs.release.privacy`) checks
what the release ships: the merged release manifest must hold exactly the
allow-listed permissions, and the release runtime classpath may only contain
allow-listed groups, the pinned Firebase, DataTransport and Play services
artifacts, and Firebase or DataTransport only behind ML Kit. It needs manifest
merging and dependency resolution only, no R8. CI runs it in the release
compile-and-lint step; `-Mode privacy`, `-Mode release` and `-Mode all` run it.

OCR and Smart Recognition:

```powershell
.\gradlew.bat :domain:documents:test --tests "com.rafaelpaula.beamdocs.documents.domain.intelligence.*" --console=plain
.\gradlew.bat :app:testDebugUnitTest --tests "com.rafaelpaula.beamdocs.documents.domain.intelligence.*" --console=plain
```

Backup/restore examples:

```powershell
.\gradlew.bat :data:backup:test --console=plain
.\gradlew.bat :feature:settings:test --tests "com.rafaelpaula.beamdocs.settings.ui.*Backup*" --console=plain
```

## Lint And Formatting Signals

Android lint, every module:

```powershell
.\gradlew.bat lintDebug --console=plain
```

The task name is unqualified on purpose, like the unit-test steps: `:app:lintDebug`
does not lint library modules (`:app` has no `checkDependencies`), and 19 library
errors went unseen that way until slice T6a. `-Mode ui` and `-Mode all` run this;
`-Mode release` runs `lintRelease` the same way, and CI runs both. Warm with no
source change it costs about 10 s; a change in a shared module such as `:core:ui`
re-analyses every module that depends on it (`lintDebug lintRelease` together: 3 min 37 s,
2026-11-16). Pass `--continue` to see every failing module
in one run instead of stopping at the first.

Whitespace/conflict check:

```powershell
git diff --check
```

Scoped diff:

```powershell
git diff -- <path1> <path2>
```

## Harness Script

Documentation-only gate:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode docs
```

Kotlin implementation gate:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode kotlin
```

While working, `:app:compileDebugKotlin` plus `git diff --check` is enough to
see whether an edit holds together. Before a PR, or before calling a slice with
Android code changes done, it is not: run this gate. It compiles every test
source, including `androidTest`, and runs the unit tests of all modules - which
`:app:compileDebugKotlin` does not. Two defects shipped in one slice on
2026-09-06 because a `core:*` token was deleted without its `:core:ui` contract
test, and because the raw-`.dp` ratchet fails downward as well as upward. Both
were invisible to the scoped compile and both went red on CI. Do not substitute
a narrower task list for the gate; if the gate is genuinely unavailable, say so
explicitly instead of reporting the compile as the verification.

The `kotlin` and `all` modes invoke `compileDebugUnitTestKotlin`, `compileTestKotlin`,
`compileDebugAndroidTestKotlin`, `testDebugUnitTest` and `test` **unqualified**, so
every module that owns those tasks runs. Do not narrow them back to a module list: a
named list is what let a feature module's test sources stop compiling unnoticed,
because only `:app` and `:core:privacy` were ever named.

Instrumentation sources are compiled, never run, by this gate — running them needs a
connected device. Compiling them is not optional: they were left out of every gate
once, and `:app`'s androidTest sat broken for weeks with the whole suite green.

UI/layout gate:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode ui
```

Privacy/security gate (privacy unit tests and `:app:verifyReleasePrivacy`):

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode privacy
```

Release-oriented gate. Runs the billing boundary tests, the release privacy gate,
`lintRelease` in every module and `:app:bundleRelease` - the only local gate that
exercises R8 and the resource shrinker. `-Mode all` deliberately leaves release out; it is the slow one.

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode release
```

PR contract section check (K2b). Run after `gh pr create` on the PR's branch,
or anywhere with `-PrNumber <n>` (the coordinator does so before a merge). It
reads the PR through `gh`; when any changed path lies under `src/main/`, it
fails unless the body has a `## Contract and impact` heading. Presence only:
review judges what the section says; a PR that touches no protected area has
it as one line (`ACCEPTANCE_CRITERIA.md` -> Process Completeness). It skips `git diff --check`, because it
checks the PR on GitHub, not the working tree.

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode pr -PrNumber <n>
```

## Device QA

The root `gradle.properties` must keep
`android.injected.androidTest.leaveApksInstalledAfterRun=true`.
`DeviceQaInstallSafetyContractTest` guards this setting. AGP's default connected
test cleanup uninstalls the target and test APKs; uninstalling BeamDocs removes
its local data. A matching APK signature and `adb install -r` do not protect
against that later cleanup. Never override this property to `false` on a device
with existing BeamDocs data. Verify signing before install and preserve App Lock.
The option and its default are documented in the
[AGP cleanup issue](https://issuetracker.google.com/issues/295039976).

List devices:

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"
& "$env:ANDROID_HOME\platform-tools\adb.exe" devices
```

Install debug APK:

```powershell
.\gradlew.bat :app:installDebug --console=plain
```

Use device/screenshot QA for UI work when practical, especially Polish/German,
small screens, light/dark and 150%/200% font scale.

### Scripted emulator scenarios

One command runs a whole scenario from a JSON file and leaves evidence
(stdlib Python, `scripts/qa/`):

```powershell
python -I scripts/qa/run_scenario.py scripts/qa/examples/smoke_launch.json --serial emulator-5554 --out tmp/<slice>-qa/smoke
python -I scripts/qa/test_device.py   # unit tests, no device needed
```

- **Device guard:** runs only on `emulator-NNNN` whose `adb emu avd name` is
  `BeamDocs_D0`, `BeamDocs_D1` or `BeamDocs_D2`. Any other serial (phones, other AVDs) is
  refused with a non-zero exit before any other adb command. There is no
  override.
- **Scenario:** `{"name": "...", "steps": [...]}`. Step `kind` values:
  `install` (`apk`; always `install -r`), `launch`, `tap`, `keyevent` (`key`),
  `wait_for` (`timeout_ms`, default 10000), `assert_present`, `assert_absent`,
  `dump`, `screenshot`, `font_scale` (`value`), `wm_size` (`size` as
  `WIDTHxHEIGHT` or `reset`), `back`, `sleep_ms` (`ms`).
- **Selectors** (`tap`, `wait_for`, `assert_*`): exactly one of `text`,
  `resource_id`, `content_desc`; `"match": "contains"` for substring (default
  exact); `tap` also takes `index`. `tap`, `wait_for`, `assert_*` and `dump`
  accept `"windows": true` (`uiautomator dump --windows`, for keyboard nodes).
- **Failure:** stops at the first failed step unless the step has
  `"continue_on_fail": true`; the scenario then still ends `FAIL`.
- **Output:** stdout is `PASS|FAIL <n> <kind> <detail>` per step and a final
  `SCENARIO PASS|FAIL <name>`; exit 0 only on PASS. `--out` gets numbered
  `NN_<kind>.xml` / `.png`, `result.json` and `log.txt`. Keep `--out` under the
  git-ignored `tmp/`. App screens are FLAG_SECURE, so screenshots are black;
  the runner records that and the dump is the evidence.
- `font_scale` and `wm_size` persist on the emulator: end the scenario with
  `font_scale` 1.0 and `wm_size` `reset`, and reset by hand after a failed run.
  `assert_absent` fails when no BeamDocs node is on screen (a crash dialog or
  the launcher would otherwise prove nothing).
- `scripts/qa/test_device.py` is not part of `codex_check.ps1`; run it by hand
  after editing `scripts/qa/`.
- Never uninstalls, never clears data. Start the emulator first
  (`emulator -avd BeamDocs_D0`); if `adb devices` shows it `unauthorized`, run
  `adb -s emulator-5554 reconnect`.
- **`BeamDocs_D2`** (Android < 14 checks, for example 200% font scale): AVD on
  `system-images;android-33;google_apis;x86_64`, pixel_6 profile, headless
  (`emulator -avd BeamDocs_D2 -no-window -no-audio`). `hw.ramSize=4096` must be
  written in the AVD `config.ini` (the emulator ignores `4G` and boots with 2
  GB). Observed once on `emulator-5554`; always identify it with
  `adb -s <serial> emu avd name`, never by port. Create it with
  `android sdk install` (cmdline-tools 23.0 replaces `sdkmanager`) and
  `avdmanager create avd`. Synthetic library seeding: generate small text-only
  PDFs on the host (one title of 60+ characters with Polish letters), push them
  to `/sdcard/Download/bdqa/`, run `MEDIA_SCANNER_SCAN_FILE` for each, then in the
  app use Start -> Import PDF -> bdqa -> file -> Save document (one file per
  import; the first launch shows onboarding, "Start for free"). Give one
  document a due date through Document options -> Add reminder (accept the
  notification permission). No document in D2 is real.

### Redesign B token sheet

The 12 PNG that Rafael checks (F4b) come from one instrumented run on
`BeamDocs_D1` and reach the host only when that run's own assertions passed.
No other device, phone or AVD is used.

1. `adb devices` only lists the devices. The chosen `emulator-NNNN` must
   answer `BeamDocs_D1` to `adb -s <serial> emu avd name`. If none, or more
   than one, answers `BeamDocs_D1`, stop: there is no run without an
   unambiguous serial.
2. Run the test on that serial, passing the full HEAD SHA. The root
   `gradle.properties` keeps `leaveApksInstalledAfterRun=true` (see Device QA):

   ```powershell
   $env:ANDROID_SERIAL = "<serial>"
   .\gradlew.bat :core:ui:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.rafaelpaula.beamdocs.core.ui.theme.RedesignBTokenSheetInstrumentedTest" "-Pandroid.testInstrumentationRunnerArguments.beamdocsSheetSha=<full SHA of HEAD>" --console=plain
   ```

   The test empties its output directory first and writes `manifest.json`
   (SHA, run id, 12 names, mode, language, scale, size, SHA-256) last, after
   every assertion. A red run leaves PNGs without a manifest.
3. Publish the set with the same serial and SHA:

   ```powershell
   python -I scripts/qa/pull_token_sheet.py --serial <serial> --sha <full SHA of HEAD>
   ```

   It copies to `tmp/redesign-b-token-sheet/<first 8 of the SHA>/` (or
   `--dest-root <dir>`) only when the manifest exists and names this SHA,
   exactly the 12 PNGs are there, and every size and SHA-256 matches; any
   other outcome exits non-zero and leaves the previous set untouched.
   `python -I scripts/qa/test_pull_token_sheet.py` tests it without a device;
   like `test_device.py` it is not part of `codex_check.ps1`.

## Document Open Performance

Generate the local Baseline Profile for the Home -> Detail first-page path:

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"
$env:ANDROID_SDK_ROOT=$env:ANDROID_HOME
.\gradlew.bat :app:generateBaselineProfile --console=plain
```

Run the local macrobenchmark gate for document opening. This requires a
connected device or emulator seeded with at least one saved document on Home:

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"
$env:ANDROID_SDK_ROOT=$env:ANDROID_HOME
.\gradlew.bat :benchmark:connectedCheck --console=plain
```

For the final release QA pass, use `docs/qa/release-qa-matrix.md` as the
screen/state checklist and record any blocked or deferred rows with a concrete
owner.

## OCR Image Smoke

Synthetic contract templates drawn on the device as PDF text and as pixels only,
read by the real OCR path and analysed by the production pipeline (OCR naming
quality plan, slice 8). Uses the `:data:ocr` library test APK only, so the
installed app and its documents are untouched. Needs a connected device with
API 35+. The privacy-safe report lands in `qa-ocr-image/<timestamp>/` (ignored):

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\ocr_image_qa.ps1
```

Quality numbers are recorded, not enforced; the run fails only on a text source
from the wrong path, a leaked declared value, a report outside its grammar or an
incomplete report. The report is the file the test writes to its additional
test output, pulled by AGP; logcat is not a source (on A065 it dropped up to a
quarter of the rows with every summary line intact). Completeness means one
`image_row` per manifest template x rendering and summary lines that count the
same cases; check any saved report with
`.\scripts\ocr_image_report_check.ps1 -Report <path>` (prints nothing when
complete). Run on an idle device and machine. Since
slice 8c there are six templates per language (two contract, four title
context), 240 cases, about two minutes on A065. Since pre-save S1 (report v2)
every PDF is also read by the real pre-save header recognizer; its name is
reported in separate `presave_*` fields, and a seventh template per language
ends its title just inside the 40 % header crop (280 cases). Since pre-save
S4.0 five header layout templates per language draw their own layout (sizes,
alignment, letter-spaced capitals, two columns): 12 templates, 480 cases.

## OCR QA Export

Use only for local, redacted OCR/Smart QA:

```powershell
.\scripts\export_ocr_qa_from_device.ps1
python scripts/test_export_ocr_qa_from_db.py
```

## App Data Snapshot (phase D0)

Encrypted `run-as` snapshot of the app's private data for the phase D rollback
(maintainability plan, D0 step 4). Run it from Git Bash, never PowerShell. The
output file must be outside every git work tree; `/c/...` and `C:/...` paths
both work. Never uninstall between take and restore.

```bash
bash scripts/app_data_snapshot.sh take <serial> C:/Users/<you>/BeamDocs-snapshots/<name>.enc
bash scripts/app_data_snapshot.sh restore <serial> C:/Users/<you>/BeamDocs-snapshots/<name>.enc --confirm-wipe <serial>
python -I scripts/test_app_data_snapshot.py
```

## `.bdbak` Uninstall Proof (BK4)

Proves that a `.bdbak` restores the full DQ10 data set after a real uninstall
and on another device. Emulators only: the script checks the serial is an
emulator and that `adb emu avd name` equals the given `BeamDocs_D*` name before
every uninstall. Run it from Git Bash; the work directory must be outside the
repository and holds only synthetic data (archive, expected fingerprint, phase
logs). `restore` reuses the archive that `export-uninstall-restore` left there.
`BeamDocs_D1` is an AVD on `system-images;android-34;aosp_atd;x86_64` (headless).

```bash
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest
bash scripts/bdbak_uninstall_proof.sh export-uninstall-restore emulator-5554 BeamDocs_D0 C:/Users/<you>/bk4-proof
bash scripts/bdbak_uninstall_proof.sh restore <d1-serial> BeamDocs_D1 C:/Users/<you>/bk4-proof
python -I scripts/test_bdbak_uninstall_proof.py
```

A phase passes only when exactly its test ran and passed; a skip is an error.
`BdbakUninstallProofDeviceTest` is skipped in a regular
`connectedDebugAndroidTest`, which also uninstalls the app after its run.

## Agent Guard Hook

`scripts/agent_guard.py` is a Claude Code `PreToolUse` hook for two rules from
`AGENTS.md` -> Git Discipline: it refuses file edits in a checkout on `main`
(ignored paths excepted; the branch is read from the edited file's own
checkout, so worktrees are judged by their own branch) and refuses
`git commit -a`/`--all`. Codex does not run Claude hooks; for Codex the rules
stay text in `AGENTS.md`. Start a session with `BEAMDOCS_ALLOW_MAIN_EDIT=1` to
allow edits on `main` for that session.

```powershell
python -I scripts/test_agent_guard.py
```

It is wired in the tracked `.claude/settings.json`:

```json
{
  "hooks": {
    "PreToolUse": [
      {
        "matcher": "Edit|Write|NotebookEdit|Bash|PowerShell",
        "hooks": [
          {
            "type": "command",
            "command": "python -I \"$CLAUDE_PROJECT_DIR/scripts/agent_guard.py\"",
            "timeout": 15
          }
        ]
      }
    ]
  }
}
```

## Scope Review

`scripts/scope_review.py` sends a slice's scope table to Codex for review
(`WORKER_BRIEF.md` -> Codex Scope Review; only a slice that touches a
protected area has one). It needs the Codex CLI on `PATH`
(`npm install -g @openai/codex`, signed in with Rafael's account).

```powershell
python -I scripts/scope_review.py --scope tmp/<slice>/scope.md --out tmp/<slice>/scope-review --plan <plan file>
python -I scripts/scope_review.py --scope tmp/<slice>/scope.md --out tmp/<slice>/scope-review --reply tmp/<slice>/scope-reply.md
python -I scripts/test_scope_review.py
```

- Round 1 starts a Codex thread with `docs/codex/SCOPE_REVIEW_PROMPT.md`;
  `--reply` resumes it with the revised table and the coordinator's answer.
- Codex runs on `gpt-6.2-sol` at high effort (`MODEL` and `EFFORT` in the
  script), with `--sandbox read-only` and no MCP servers. A round at high
  effort takes several minutes; run it in the background.
- Status is OPEN when a blocker or major finding is left, otherwise CLEAN,
  counted from the findings rather than Codex's verdict. Last stdout line:
  `scope-review round=<n> status=CLEAN|OPEN blocker=<b> major=<m> minor=<k> tokens_in=<i> cached=<c> tokens_out=<o> out=<path>`
  (token counts from Codex's `turn.completed` events, `?` when it reported none).
- Exit 1 fails closed (Codex error, no thread id, answer not valid JSON);
  exit 3 means still OPEN after `--max-rounds` (default 2: one round, plus
  one follow-up only when WORKER_BRIEF allows it): ask Rafael.

## Finish Slice

`scripts/finish_slice.py` merges an approved PR and cleans up after it. The
coordinator runs it only after Rafael's explicit "scal" for that PR.

```powershell
python -I scripts/finish_slice.py --pr <n> --head-sha <sha> [--skip-ci] [--keep-remote] [--dry-run]
python -I scripts/finish_slice.py --prune-only [--dry-run]
python -I scripts/test_finish_slice.py
```

- It fails closed (exit 1, no merge, no cleanup) when the PR is closed, its
  base is not `main`, an open PR is stacked on its branch, its head differs
  from `--head-sha`, `codex_check.ps1 -Mode pr -PrNumber <n>` fails, or the
  branch's worktree has uncommitted changes.
- It merges with `gh pr merge --merge --match-head-commit`, never with
  `--delete-branch`, `--auto` or `--admin`. `--skip-ci` adds the skip-CI
  marker to the merge subject. Success is read from `gh pr view`
  (`MERGED` plus a merge commit), not from the `gh` exit code.
- Cleanup: copies the worktree's `tmp/` to `<main checkout>/tmp/<branch>/`
  (SHA256 verified), removes the worktree (with a `\\?\` `rd` fallback on
  Windows), deletes the local and, unless `--keep-remote`, the remote branch,
  then `git fetch origin --prune`. It never changes the main checkout's
  branch. Re-running it on a merged PR does the cleanup only; what is already
  gone is reported as absent.
- It also deletes the throwaway `worktree-agent-<id>` branch of an isolated
  agent worktree (`.claude/worktrees/agent-<id>`) when it is an ancestor of
  `origin/main`; otherwise it keeps it and says so.
- Then it clears what the slice left on disk (`WORKER_BRIEF.md` -> A Slice
  Ends Clean). A problem in this pass never fails a finished merge:
  - **Agent worktrees** under `<main checkout>/.claude/worktrees` are removed
    with `git worktree remove` (no `--force`) when they are registered, clean,
    detached or on their own `worktree-agent-<id>` branch, not locked, with
    HEAD in `origin/main`, and either at a commit of the merged PR or with
    nothing created or changed in them for 24 hours. A worker of another
    running slice sits clean at the tip of `main` before its first commit;
    the 24 hours protect it. Every worktree that stays is printed with the
    reason. The list is read again right before each removal, and a changed
    HEAD, branch or lock keeps the worktree. If git fails halfway (long
    paths) after dropping the registration, the script deletes the rest.
    Ignored files in such a worktree, its own `tmp/` included, go with it:
    only the PR branch's worktree has its `tmp/` copied.
  - **Leftover folders** there are removed when they are not a registered
    worktree, hold no registered worktree and no `.git` entry at any depth,
    and hold nothing newer than 24 hours.
  - **Log folders** in `<main checkout>/tmp` are removed when they are
    top-level directories named `codex-*`, `*-qa`, `*-qa-check`, `*-worker`,
    `*-worker<n>`, `*-mutations*`, `*-red`, `*-green`, `*-trace` or
    `*-timing*`, hold nothing newer than 14 days, and contain no `boards`
    folder and no `*scope*.md` or `*brief*.md` file at any depth. Files and
    folders with other names are never touched.
  - Before every delete in this pass the resolved path must be a direct
    child of one of those two folders, not a link, and hold neither the main
    checkout, the current directory nor the running script; otherwise the
    folder stays. The pass never runs `git worktree prune`.
  - It ends with the size of both folders and the drive's free space, and a
    `WARNING` line when the two hold more than 5 GiB together or the drive
    has under 30 GiB free. A warning is text only.
- `--prune-only` runs that pass without a merge and takes no `--pr`. With no
  merged PR the 24-hour rule decides for every worktree. Last line:
  `pruned worktrees=<n> folders=<n> tmp=<n> cleanup=ok|partial`.
- `--dry-run` prints the commands it would run and every folder it would
  remove, and runs only read-only ones. Before the merge it counts the PR's
  commits as merged, so the list matches the real run.
- Last stdout line, for the report:
  `merged #<n> merge=<sha8> head=<sha8> cleanup=ok`, `cleanup=partial` (the
  pass above left something; its `leftover` lines name each folder) or
  `cleanup=leftover:<path>` (the PR branch's own worktree). All three are
  exit 0; remove what is left by hand.

Run it from a checkout at current `origin/main`: it uses that checkout's
`scripts/codex_check.ps1`, and the main checkout often sits on an older
`codex/*` branch whose script has no `-PrNumber`. Use a detached tools
worktree (the main checkout stays the first `git worktree list` entry):

```powershell
git worktree add --detach ..\BeamDocs-tools origin/main   # once
git fetch origin                                          # before each use
git -C ..\BeamDocs-tools checkout --detach origin/main
python -I ..\BeamDocs-tools\scripts\finish_slice.py --pr <n> --head-sha <sha>
```
