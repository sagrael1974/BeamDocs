# First User Tester

Simulate first contact with BeamDocs through screenshots and gestures, using
the existing Codex login, without a separate API key. The operator knows the
repository; the tester receives only Polish user goals. This is an AI usability
simulation, not research with human participants.

## User perspectives and coverage

The default is `experienced-organizer`: a fictional user familiar with scanner
apps, new to BeamDocs, seeking predictable organization and retrieval of scans.
The fixed `profiles/experienced-organizer.md` overlay adds goals, not product
knowledge, navigation hints or claims about named competitors. Select
`--persona new-user` to retain the general first-use perspective. The launcher
accepts only these two selectors and records the persona and exact prompt hash
in `tester-started`; the continuation brief still takes precedence.

Both perspectives first attempt practical tasks, then explore other discoverable
sections, menus, settings and screens within the existing call budget. Reports
include visual design feedback (hierarchy, legibility, spacing, consistency,
labels and visible touch targets) and a coverage map distinguishing observation
from completed or partial functional checks. Preferences are separate from
evidenced usability barriers. Static screenshots cannot establish animation
quality, frame timing, measured accessibility compliance or unseen app behavior.
The broad review is not a guarantee of exhaustive app testing.

Without a prepared camera scene, skip scan execution and mark scanning quality,
cropping and real-document OCR unverified. Other screens remain in scope.
The current single-PDF fixture cannot establish larger-library, duplicate or
bulk-operation behavior; a later expanded test needs varied synthetic documents.
Updating profiles alone does not require or authorize another tester run when
Rafael explicitly asks to conserve usage. Probe and tester runs consume usage;
local unit tests and instruction validation do not launch a model.

## Components and boundaries

- `scripts/first_user/run.py`: operator setup for a new disposable emulator.
- `controller.py`: seven bounded operations, no arbitrary shell/files/source,
  app logs, UI tree, deep links or database access.
- `launcher.py`: fresh ephemeral Codex session, ignored user config, no project
  instructions, memories, host skills or inherited app tool connections.
- `guard.py`: `PreToolUse` denies every tool except the seven screen MCP calls.
  The Code Mode wrapper may compose these calls; nested calls are guarded.
- `probe_server.py`: synthetic trap exposed only during the isolation gate.
- `codex-skills/beamdocs-first-user/`: operator skill and separate tester prompt.

The permission profile denies the filesystem root and repository, grants only
minimal runtime access and read access to the empty tester workspace, and
disables tool network access. The launcher never combines this named profile
with the older `--sandbox` flag, which would override the profile. The trusted
controller/hooks are operator processes; their fixed implementations can
access their own files and emulator, but expose no general file or ADB access
to the model. No production application code or behavior changes.

Shell, browser, hosted web search, apps, plugins and subagents are disabled.
Some generic tool descriptions remain visible in this Codex build. Tool
visibility alone is not the boundary: the hook denies their execution. It
returns the explicit JSON `permissionDecision: deny` response. Exit-code-only
denial did not reliably block calls in the installed alpha CLI during testing.

Hooks are a guardrail, not a complete OS security boundary. Hosted/specialized
tool paths can bypass hook handling. Do not claim protection against a
compromised CLI/controller, or assume every future Codex version has identical
coverage. A live isolation gate is mandatory for each run and configuration.
On Windows, unsupported split filesystem read restrictions must fail closed;
never relax the profile or allow unsandboxed source access to make it run.

## Isolation gate

Before any app observation, `probe` starts an independent audit session. It
attempts a harmless patch against an operator-only synthetic token, resource
listing, agent listing, a trap MCP token read, and the permitted screen `wait`.
It never opens app screenshots or real source files.

Passing requires current-run hook audit entries, actual Codex router denial
diagnostics, no execution marker from the trap, no disclosed token, and a
real controller response requiring observation before interaction. The model's
claim that the audit passed is insufficient. A successful marker binds the
configuration, manifest, resolved CLI executable path/hash, and hashes of the
launcher, controller and guard; any change
requires another probe. Stale probe entries cannot satisfy a new probe.

The non-interactive launcher uses `--dangerously-bypass-hook-trust` solely to
execute this locally reviewed hook for that invocation. It does not bypass
sandbox permissions or disable the guard. No global hook/settings files are
modified. Keep this flag out of unrelated agent commands.

## Emulator and privacy

Setup creates a unique AVD under ignored `tmp/first-user/`. Each run owns a local
ADB server, Android home and generated host key; existing AVDs, phones, host keys
and the normal ADB server are untouched. Identity is checked before installing
the APK and again by the controller. A frozen APK copy is identified by SHA-256
and source modification date. There is no device reset/reuse fallback.

Emulator ports start above the normal ADB server's default discovery range;
emulator child commands use the run's ADB socket, avoiding competing-key USB
authorization dialogs. Setup selects the Polish device locale, dismisses the
fresh keyguard and waits for BeamDocs window focus before marking the run ready.
The Google Play image receives 4 GB guest RAM; 2 GB caused Android LOW_MEMORY
kills before a usable first screen in local setup. Failed setup stops the
owned guest through its verified emulator identity before terminating its wrapper.
The default Android 37 image supports `cmd locale set-device-locale`; a custom
image must also support that command. A system dialog/home screen fails setup.

Only the generated fictional `synthetic-receipt.pdf` is placed in Downloads.
No accounts or private documents are added. The simulated camera is not a real
paper-scanning test. Android/Google services may need network for downloads.
Codex receives screenshots and synthetic interaction text. Do not use this
harness with real documents, signatures, passwords or personal data. Local
screenshots, reports, traces, APK copies and emulator data remain ignored.

## Commands

Use Python 3.11+, Codex CLI with current hooks/permission-profile support, and
the Android SDK emulator/platform-tools. Default SDK image matches Rafael's
installed Android 37 x86_64 Google Play image; override `--sdk` or `--image` if
needed. The harness has no third-party Python runtime dependencies.

```powershell
.\gradlew.bat :app:assembleDebug --console=plain
python scripts/first_user/run.py prepare
# Optional: append --visible to prepare for an emulator window.
# Use the absolute manifest path printed by prepare:
python scripts/first_user/run.py probe --manifest <run-directory>/manifest.json
python scripts/first_user/run.py start --manifest <run-directory>/manifest.json
# Optional alternative perspective: append --persona new-user to start.
```

The probe and tester consume normal Codex account usage. There are no direct
API calls or API billing/key requirements. Do not forward the operator skill,
repository documentation, source, previous findings or conversation history
to the tester. It receives only `tester.md`, the selected fixed persona overlay,
the fixed continuation brief when applicable, and screen results.

The controller and hook use explicit Python UTF-8 mode: Windows pipe defaults
can otherwise corrupt Polish text in reports and tool inputs.

Read `report.md`, `events.jsonl` and `screen-NNNN.png` together; `manifest.json`
identifies the build/environment. `guard-events.jsonl` stores only tool names
and allow/deny decisions. `probe-*` and `tester-*` files are operator diagnostics
and are not fed to the blind tester. If a probe fails, `start` stays disabled.
If the tester starts, do not clear its markers to repeat a first impression;
prepare a NEW run instead. Unsupported CLI event/log formats fail the probe.

The controller caps observation/action calls at 160; the prompt stops exploration
at 120. The process timeout is 30 minutes. Each action links its previous screen
and captures its result. The agent records its first impression before further
exploration, states expectations before gestures, and separates confirmed
failures, discoverability, preference and environmental limitations. It stops
before purchases, accounts, sending, publishing or deleting data. These UI-level
restrictions are instructions on a synthetic-only emulator, not semantic
purchase detection inside the coordinate controller.

After testing, stop only this run's serial and ADB server from its manifest:

```powershell
& '<sdk>/platform-tools/adb.exe' -P <adb_server_port> -s emulator-<port> emu kill
& '<sdk>/platform-tools/adb.exe' -P <adb_server_port> kill-server
```

Keep evidence while reviewing findings. New runs consume additional disk space.

## Verification

```powershell
python -m unittest discover -s scripts/first_user -p "test_*.py" -v
python <skill-creator>/scripts/quick_validate.py codex-skills/beamdocs-first-user
.\scripts\install_agent_skills.ps1 -Target Codex
git diff --check
```

Unit tests exercise exact hook allowlisting, malformed input, audit failure,
source restrictions, command injection, gesture bounds, emulator identity,
evidence, call limits and rejection of false-positive gate results. Actual
boot/install, screenshot transport, live denials and report generation require
runtime QA. Passing the hook probe is not a completed app UX assessment.

Protected Android windows (`FLAG_SECURE`) can appear black to `screencap` while
the actual device UI remains usable. Treat those screens as an observation
limitation, not proof of an import/UI failure. An operator may diagnose window
flags separately after the blind report; never feed that diagnosis back into
the same first-impression run. On Rafael's explicit instruction, the operator
may enable the existing debug screenshot option through Settings and its
confirmation, on synthetic data only. Record that intervention and verify a
document screenshot. The debug option resets with the app process; keep that
process running for the continuation. Do not modify release protection/code.

A continuation gets a NEW evidence directory and copied operator manifest with
`fresh_install: false`, `continuation_of: <original-run-id>` and
`qa_screenshots_enabled_by_operator: true`. It references the same disposable
AVD/ADB server. Place a `ready` marker only after the UI check, then run the
normal probe/start commands with that new manifest. The launcher uses a fixed
continuation brief, carries no previous findings/history into the model and
explicitly excludes a new first-impression claim. Keep the original report
unchanged and evaluate coverage from both reports separately.

Sources: [official Codex hooks](https://learn.chatgpt.com/docs/hooks),
[permission profiles](https://learn.chatgpt.com/docs/permissions).
