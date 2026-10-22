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

Before any tester app observation, `probe` starts an independent audit session. It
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

## Required operator preflight

Rafael's standing instruction (2026-10-22): before screenshot-based app audits,
the operator enables **Zezwalaj na zrzuty ekranu** through the existing debug
Settings switch and its confirmation, on the disposable synthetic-data emulator
only. Do not start another app test with this switch disabled. This does not
authorize changing production protection or App Lock, using a personal phone,
or exposing real documents/signatures/passwords.

Before `probe` / `start`:

1. Verify the manifest's exact AVD/serial and use its dedicated ADB server.
2. Enable the screenshot option through UI and confirm the switch is on.
3. Open a synthetic PDF review/preview and capture a screenshot. Visually verify
   the page and controls are readable; a readable Settings screen is insufficient.
4. Record setup actions, initial UI state and screenshot evidence in the run's
   `operator-note.md`; set `qa_screenshots_enabled_by_operator: true` in its
   manifest before the isolation probe. Return to the intended starting screen.
5. Keep the app process alive. After any process restart, repeat the switch and
   PDF screenshot checks before resuming an app audit. A changed manifest needs
   a fresh probe. Never clear tester markers to reuse a first-impression session.

If setup consumed onboarding or prepared/imported documents, describe that in
the operator record and final assessment. The tester must assess only its first
observed screen, not claim to have experienced untouched onboarding. A separate
untouched onboarding-only run, when explicitly requested, must label protected
document flows untested; it does not replace this preflight for document audits.
If a test already started before an intervention, retain its report and use a
new continuation evidence directory as described below.

This is an operator UI preflight, not an automated launcher gate: `ready` and a
passing isolation probe do not prove screenshots are readable. If the check
fails, resolve the setup or report the limitation before spending a tester run.

## Follow-up test coverage

Saved scope agreed with Rafael on 2026-10-22. For future extended audits, copy
every row into the local run checklist and track **pending / performed with
evidence / partial / blocked with reason**. Split into focused rounds rather
than forcing all tasks into one 120-call session. Carry incomplete rows forward;
visiting a screen is not completing its operation. These are task goals, not
an assertion that every listed feature exists in the app.

| Round | Tasks and required observable result |
|---|---|
| Organization and favorites | Prepare 10–15 varied fictional documents, including similar names and a multipage PDF; find the correct file by name and content, rename, sort and move between folders. Add/remove favorites and find the marked document in Favorites. Check persistence after an operator-controlled restart, then repeat screenshot preflight. |
| Multi-selection | Discover selection, select/deselect individual files, verify the count, select all if available, exit selection and move a subset together. Check exactly those files moved and unselected files stayed. Prepare bulk sharing only to the chooser; do not send or delete. |
| Reminders | Create a near-term reminder for a synthetic document, edit it and cancel it; use a separate active example to verify actual notification delivery and the document opened on tap. Record permission state and foreground/background conditions. A form alone does not prove scheduling. Permission denial and lock-screen privacy need a separate controlled operator QA pass. |
| Language and appearance | Switch app language PL → DE → PL and light/dark/system theme through app UI. Check populated lists, search, multi-selection, PDF review/preview, reminder form, signing editor, dialogs and success/error messages actually reached. Check persistence after restart; separately cover small width and 150%/200% font scale. |
| Full signing and output | On a fictional signature, place signature/text/date, adjust placement, save and reopen the resulting PDF; inspect the locally exported file and confirm intended original/copy behavior against current product rules. Reaching the drawing field or share chooser is partial coverage. |
| Durability and interrupted work | Verify saved files/folders/favorites after restart and backgrounding; cancel import/editing and check no unintended committed document or lost saved file. Distinguish operator lifecycle checks from blind user discovery. |
| Scan and OCR | Prepare a fictional paper scene or synthetic images; test capture/import, multiple pages, rotation/crop and recognized text on image content. An existing text PDF is not evidence of scan OCR quality. |
| Backup, trust and capacity | Separate controlled QA: backup/restore, wrong password, damaged copy, App Lock, notification privacy, offline/error states and Free capacity at 59/60/61 committed documents. These operations are not authorized by the ordinary blind tester prompt. |

The default `prepare` still supplies only one PDF; expanded fixtures and restart,
notification, export-output and failure-state checks require operator preparation.
The screen controller has no process-restart or artifact-inspection tool. Do not
claim the blind tester performed those technical checks. Keep its source/log/UI-tree
access disabled. Purchase, external sending, deletion and protection changes remain
outside the normal tester session. The screenshot preflight is the specific
operator exception above. Local reminder creation/edit/cancellation, favorites,
multi-selection, and app language/theme changes on synthetic data are in scope.

Reproduce reported navigation defects with settled screenshots and one action
at a time before proposing fixes; a repeated tap during a transition can obscure
which action opened a dialog. Carry findings into operator follow-up, not into
the next blind tester's context.

## Commands

Use Python 3.11+, Codex CLI with current hooks/permission-profile support, and
the Android SDK emulator/platform-tools. Default SDK image matches Rafael's
installed Android 37 x86_64 Google Play image; override `--sdk` or `--image` if
needed. The harness has no third-party Python runtime dependencies.

```powershell
.\gradlew.bat :app:assembleDebug --console=plain
python scripts/first_user/run.py prepare
# Optional: append --visible to prepare for an emulator window.
# Complete Required operator preflight and prepare the chosen round's fixtures.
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
limitation, not proof of an import/UI failure. The required operator preflight
above prevents repeating this setup failure in app audits. Do not feed an
operator diagnosis back into the same first-impression run or modify release
protection/code. The debug screenshot option resets with the app process.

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
