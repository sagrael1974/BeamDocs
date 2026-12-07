# BeamDocs AI Lessons

Short, reusable failure patterns for agents. This is not a product, UI or
architecture manual: put durable decisions in their owner document and remove
the lesson once the owner document and an automated gate make it redundant.

## When To Read And Update

- Read this file for implementation, debugging, review and planning work; do
  not load it for a small documentation-only task unless it is being changed.
- Add a lesson only after Rafael corrects a repeated mistake or the same agent
  failure has occurred twice. State the trigger, the correct action and the
  owner document or gate that will eventually replace it.
- Keep one lesson per failure pattern. Delete a lesson when its durable rule and
  automated check are established.

## Active Lessons

- Do not reintroduce a rejected user action as a QA prerequisite. Check the
  current product decision in Project Memory; OCR triage QA uses a fresh test
  import, not a user-facing manual OCR rerun.
- Before declaring an architecture slice blocked, inspect existing contracts
  and every consumer. Distinguish a missing implementation from a missing
  contract; do not infer ownership from adjacent modules.
- In a UI audit with screenshots and source access, inspect the relevant layout
  and navigation code before diagnosing a visual defect.
- Do not call a composable untestable because of DI. `hiltViewModel()` is a
  default argument; pass test instances or extract a small internal host that
  the production caller uses. A test that bypasses the changed branch, or a
  trace slice name counted as instances, proves nothing about it. Owner:
  `docs/codex/ACCEPTANCE_CRITERIA.md` once a host-level test rule lands there.
- A visual fix is not verified by passing pixel endpoints or compilation alone.
  Compare the populated screen with the reference at the same scroll state;
  the UI System owns the intended effect and device QA verifies it.
- Treat an approved plan as a checklist. Review every slice and acceptance
  criterion; report an unavailable verification explicitly.
- A failed scoped verification gate remains part of the task. Diagnose and fix
  its scoped cause; if a harness drifted from a current contract, repair that
  harness in the same pass.
- Do not trust an adjacent pattern when it conflicts with a documented
  boundary. Check the owner rules and report the deliberate choice.
- Architecture checks that inspect Kotlin structure use PSI, not regex or
  hand-rolled bracket-depth parsing. Normalize CRLF before `KtPsiFactory` and
  use relocated `org.jetbrains.kotlin.com.intellij.*` imports.
- A named `String` is not a typed artifact reference. Trace the whole handoff,
  including legacy branches; keep artifact production, adoption, row write and
  cleanup in the data boundary when a raw locator could otherwise cross layers.
- The module layer gate classifies package names as well as Gradle modules.
  Check both ends before placing shared code; `:core:platform` is not a generic
  escape hatch for Android runtime types.
- A dual-read migration can create a registry row on first read. Any operation
  that consumes or deletes the legacy artifact must retire that row in the same
  ownership boundary; test the legacy branch, not only the typed-ref path.
- A visible flash or blink is a timing defect, and reading the code guesses at
  it twice as fast as measuring settles it. When a device is reachable, capture
  `adb shell screenrecord`, split it with `ffmpeg` and read per-frame
  luminance; pair it with `logcat` for the window and lifecycle marks. Black
  frames with a surviving PID mean an activity relaunch with no starting
  window, not a wrong theme colour.
- A Back rule is measured on a device before it is written into an owner
  document or a scope table. A written rule and a handler that looks like it
  decides Back are not what the app does: the dispatcher picks the handler
  registered last, so composition order decides (S4b, 2026-12-07: four
  statements said a tab root backgrounds the task; the host popped to Start).
  Measure with `adb shell input keyevent 4` and the resumed activity, then pin
  it with a dispatcher-driven instrumented test on a real `NavHost`. Owner:
  `BeamDocs_App_Flow.md` "Back on a tab root"; gate: none, the pin test
  `ShellTabSwitchInstrumentedTest` is behavioural, run by hand.
