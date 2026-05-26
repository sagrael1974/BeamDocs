# BeamDocs Agent Notes

Before making product or code decisions in this repo, read:

- `BeamDocs_Project_Memory.md`
- `BeamDocs_Roadmap.md`
- `BeamDocs_App_Flow.md` when navigation or workflow behavior is relevant

These are the canonical repo context documents. Do not rely on old summaries,
research dumps, or historical masterplans unless the user explicitly asks for
archive context.

`BeamDocs_Project_Memory.md` contains the current project context, product
direction, recent decisions, important screens, Free vs Pro behavior, Smart
Organization rules, localization notes, and verification commands.

`BeamDocs_Roadmap.md` contains the lightweight repo sequencing snapshot and
phase status. The active operational task board now lives in Notion:
`BeamDocs Design Roadmap Kanban`
(`https://www.notion.so/c1c3a7dd01b64f0ca6157eca9be4b737`).
Use Notion for current task status, priorities, owners, Definition of Done and
QA notes when Notion is available. Keep the roadmap as a compact, versioned
baseline for agents and code-adjacent decisions, not as the main kanban.
After any meaningful code, design, planning, QA, or product decision change,
update the relevant Notion kanban card before considering the work complete. If
no card exists, create one or ask Rafael where it should live.
`BeamDocs_App_Flow.md` contains the current app navigation and workflow map.

Current design reference:
- Rafael provided `scanner (1).zip` as the local v3 mockup/design-canvas pack.
  Do not commit this archive. Use it as a visual reference when present,
  especially `v3/scan-review-redesign.jsx`, `v3/settings-redesign.jsx`,
  `v3/doc-detail-redesign.jsx`, and `v3/home-redesign.jsx`.
- The active redesign direction is to translate those mockups into production
  Compose screen-by-screen while preserving real app behavior, localization,
  accessibility and stable model keys.

## Working Style

- Continue project discussion with the user in Polish unless they explicitly ask for another language.
- The user may test the app in German; do not assume German UI text means the conversation language should change.
- Prefer small, focused Android/Compose changes that match the existing code style.
- Do not tie app behavior to localized UI strings. Use stable keys and IDs for data/model decisions.
- After meaningful Android changes, run:

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"; $env:ANDROID_SDK_ROOT=$env:ANDROID_HOME; .\gradlew.bat :app:compileDebugKotlin --console=plain
```

When logic changes or tests are affected, also run:

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"; $env:ANDROID_SDK_ROOT=$env:ANDROID_HOME; .\gradlew.bat :app:testDebugUnitTest --console=plain
```

## Multi-Agent Support

When a task is broad, risky, or benefits from parallel specialist review
such as security, architecture, UI/UX, QA, performance, product analysis, local
AI/OCR quality, release readiness, or large refactors, proactively use available
multi-agent/sub-agent tools to split the work into focused reviews or
implementation checks.

Do not spawn agents for small, obvious, single-file tasks where it would add
overhead. The main agent remains responsible for final judgment, synthesis,
implementation decisions and verification.

When using sub-agents, summarize their roles and conclusions clearly for Rafael.

## UI Consistency

When adding or redesigning screens, prefer shared `BeamUi` tokens before adding
local `dp` values.

Use the existing baseline for:
- screen padding
- section spacing
- button height/radius
- input height/radius
- card radius
- sheet radius

One-off dimensions should be deliberate and local to a specific component need,
not a new visual pattern by accident.

## Compose File Structure

Avoid letting Compose screens grow into very large files. When a screen gains
multiple sections, dialogs, sheets, action bars, or repeated UI blocks, extract
focused composables into a nearby `components` package.

Prefer:
- route/state wiring in `FeatureRoute.kt`
- main screen layout in `FeatureScreen.kt`
- reusable or bulky UI pieces in `components/*`
- shared cross-feature UI in a higher-level shared `ui/components` package

Keep extracted components small, named by product meaning, and `internal` when
they are only used inside that feature.

## Planning Larger Product Blocks

For larger product areas such as signatures, paywall narrative, folder model,
adaptive layouts, or navigation structure, discuss the plan with the user before
implementing.

Small focused fixes can be implemented directly, but bigger product decisions
should be reviewed first.

