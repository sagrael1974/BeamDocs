# BeamDocs Design System Drift Audit

**Status (docs audit 2026-10-21):** historical snapshot of 2026-07-25.

Date: 2026-07-25
Scope: audit-only, no production UI changes.

## Purpose

This document maps the remaining places where BeamDocs production UI can drift
from the canonical design system after the Quiet Professional palette and
rhythm cleanup slices.

Canonical source:
- `docs/design.md`

Mirror/reference:
- `docs/design.html`
- `BeamDocs_UI_System.md`
- `:core:ui` tokens, especially `Color.kt`, `BeamUi.kt`, `Shape.kt`, `Type.kt`
  and `Theme.kt`

Recent baseline commits observed during the audit:
- `d6a238a6 Align core UI rhythm tokens`
- `9d39e2ca Unify shared document card rhythm`
- `9ff7c5b5 Polish top-level screen rhythm`
- `85b799e8 Polish sheet and dialog consistency`
- `0d709d2b Polish core workflow UI`
- `88055117 Polish trust error states`
- `78a342e1 Add release QA matrix`
- `aa044759 Polish PostScan sheet consistency`

## Audit Commands

Run from the repository root:

```powershell
rg --count-matches "Color\(0x[0-9A-Fa-f]+\)" app core feature ui data domain -g "*.kt"
rg --count-matches "copy\(alpha\s*=" app core feature ui data domain -g "*.kt"
rg --count-matches "RoundedCornerShape\([0-9]" app core feature ui data domain -g "*.kt"
rg --count-matches "shadow\(|elevation\s*=\s*[0-9]" app core feature ui data domain -g "*.kt"
rg --count-matches "androidx\.compose\.material\.icons" app core feature ui data domain -g "*.kt"
rg --count-matches "\b[0-9]+\.dp\b" app core feature ui -g "*.kt"
rg -n "\b(accent|premium|processing)\b" app core feature ui data domain -g "*.kt"
```

## Summary

The palette foundation is in good shape. Direct `Color(0x...)` usage appears
confined to `:core:ui` token declarations and the palette contract test, which
is the expected location for raw hex values.

The remaining drift risk is mostly structural:
- local alpha recipes are still spread through feature UI call sites;
- a few local radii remain where a `BeamRadius` token likely fits;
- bottom/detail shell elevation appears tokenized through `BeamElevation`;
- hardcoded `.dp` usage is still broad, but much of it is legitimate geometry,
  icon-vector drawing, previews, tests or feature-local layout;
- Material Icons imports are guarded by test infrastructure rather than present
  in production UI.

This should not trigger a broad mass refactor. The next implementation slices
should fix drift only where it changes a repeated visual contract or creates a
real inconsistency on screen.

## Findings

### 1. Raw Colors

Observed direct hex color construction:
- `core/ui/src/main/java/.../theme/Color.kt`
- `core/ui/src/test/java/.../theme/LightModePaletteContractTest.kt`

Status: acceptable.

Reason: raw colors belong in token declarations and contract tests. No follow-up
cleanup is needed unless future searches find raw `Color(0x...)` usage inside
feature screens or app shell code.

### 2. Local Alpha Recipes

Observed spread:
- `core/ui/.../theme/BeamUi.kt`
- `ui/document-contract/.../OcrTextViewerDialog.kt`
- `app/.../navigation/AppShellComponents.kt`
- `app/.../navigation/NavGraph.kt`
- `feature/document/.../list/home/HomeEmptyState.kt`
- `feature/document/.../list/folders/FolderHubContent.kt`
- `feature/document/.../list/home/HomeDocumentRow.kt`
- `feature/document/.../detail/DocumentDetailScreen.kt`
- `feature/document/.../detail/components/*`
- `feature/postscan/.../PostScanReviewScreen.kt`
- `feature/postscan/.../PostScanReviewSessionRoute.kt`
- `feature/settings/...`
- `feature/signatures/.../SignDocumentScreen.kt`

Status: mixed.

Acceptable categories:
- token derivation inside `BeamUi.kt`;
- animated or progress-driven alpha;
- scrims, overlays and route transition affordances;
- preview/vector/canvas drawing where opacity is part of the illustration;
- one-off debug or preview surfaces.

Follow-up candidates:
- repeated bottom shell/bulk action/detail rail opacity recipes should move
  toward one shared shell visual contract;
- repeated border alpha recipes around document cards, Foldery rows and
  settings controls should become named palette/state values when touched;
- MaterialTheme alpha calls in feature screens should be replaced with
  `BeamColors` or `BeamStateAlpha` when they represent standard disabled,
  selected, pressed, focused, scrim or subtle-border states.

### 3. Local Radius Values

Observed production hits:
- `feature/postscan/.../components/FolderRowSelector.kt` uses `12.dp`.
- `feature/signatures/.../SignDocumentScreen.kt` uses `8.dp`.
- `feature/document/.../list/folders/FolderHubContent.kt` uses `14.dp`.
- `feature/document/.../list/components/ThumbnailBox.kt` uses `8.dp`.

Status: low volume, worth cleaning opportunistically.

Recommended mapping:
- `12.dp` should generally become `BeamRadius.md`.
- `8.dp` should generally become `BeamRadius.sm`, unless the thumbnail contract
  should instead use the dedicated thumbnail radius.
- `14.dp` has no canonical radius token. Either replace with nearby
  `BeamRadius.md` / `BeamRadius.lg`, or introduce a named feature-local token
  only if Foldery needs that exact geometry repeatedly.

### 4. Elevation And Shadows

Observed hits:
- `feature/document/.../list/components/BulkActionBar.kt`
- `feature/document/.../detail/DocumentDetailScreen.kt`

Status: acceptable.

Reason: all observed shadows use `BeamElevation.raised`, not raw numeric
elevation. The follow-up is visual, not mechanical: confirm that Detail rail,
bulk action bar and bottom shell share the same depth behavior in light/dark
QA.

### 5. Hardcoded Spacing And Sizes

Observed broad `.dp` usage in production and tests, especially:
- `core/ui/.../theme/BeamUi.kt`
- Beam icon vector files under `core/ui/.../icons/*`
- `feature/document/.../list/folders/FolderHubContent.kt`
- `feature/document/.../detail/DocumentDetailScreen.kt`
- `feature/document/.../detail/components/*`
- `feature/document/.../list/home/HomeEmptyState.kt`
- `feature/postscan/...`
- `feature/signatures/...`
- `feature/settings/...`

Status: expected after a token audit; requires slicing, not sweeping.

Acceptable categories:
- token declarations and contract tests;
- icon/vector geometry;
- canvas drawing;
- preview/debug-only code;
- stable page/PDF geometry;
- isolated feature-local layout that has not repeated enough to become a shared
  token.

Follow-up candidates:
- `FolderHubContent.kt` is the largest local-geometry cluster and should be
  audited as its own slice;
- `DocumentDetailScreen.kt` should get a rail/workspace rhythm pass only after
  screenshot QA confirms the current visual issue;
- `HomeEmptyState.kt` contains a canvas-heavy illustration and should not be
  mechanically tokenized, but its surface/alpha usage should be checked against
  Quiet Professional;
- PostScan folder picker and full-preview components have small local values
  that can be cleaned during the next PostScan polish pass.

### 6. Legacy Color Role Names

Observed references to `accent`, `premium` and `processing` are mostly:
- tests guarding old role removal;
- domain or OCR words such as "processing";
- preview names;
- local string variable naming in Home empty title accent copy.

Status: no broad token regression found.

Follow-up: avoid introducing new production color roles named `accent`,
`premium` or `processing`. Use `primary`, `secondary`, semantic badge roles,
feature-local semantic mappings or explicit migration tests.

### 7. Material Icons Imports

Observed hit:
- `app/src/test/java/.../architecture/ModuleDependencyDirectionTest.kt`

Status: acceptable.

Reason: this is the guard test that blocks production Material Icons imports.
No production UI import was found by this query.

## Priority Backlog

### P1: Alpha Role Consolidation

Target repeated opacity recipes in app shell, bottom rails, document cards,
Foldery and Settings. Do not remove animation alpha or canvas drawing alpha.

Suggested implementation style:
- add named tokens or thin semantic helpers only when at least two call sites
  share the same visual meaning;
- preserve light/dark behavior;
- add/update contract tests only for stable token APIs.

### P2: Radius Cleanup

Replace the low-volume local `RoundedCornerShape(8.dp/12.dp)` values with
`BeamRadius` where the mapping is obvious. Treat Foldery's `14.dp` as a design
decision instead of forcing it blindly.

### P3: Foldery Geometry Pass

Audit `FolderHubContent.kt` separately. It is large enough that mechanical
token cleanup could accidentally change behavior or responsive layout. Keep the
slice visual-only and verify populated/empty/search/root folder states.

### P4: Detail Rail And Workspace Rhythm Pass

Check whether Detail bottom rail, OCR collapsed/expanded states and PDF
workspace spacing still match the current bottom-shell rhythm. This should be
driven by screenshot/device QA, not static search alone.

### P5: Home Empty Illustration Surface Pass

Keep the illustration if it still supports the first-start moment, but verify
that its white/Sage alpha treatment does not feel louder than the Quiet
Professional palette.

## Recommended Next Slice

Implement a narrow **Alpha Role Consolidation Slice**:
- read `docs/design.md`, `BeamDocs_UI_System.md` and this audit;
- inspect app shell, bulk action bar and Detail rail first;
- replace only repeated standard alpha meanings with existing
  `BeamStateAlpha`, `BeamColors` or a named `BeamUi`/palette value;
- do not touch navigation behavior, scan/import/save, OCR, billing, privacy,
  backup or document data;
- verify with `:app:compileDebugKotlin --console=plain` and `git diff --check`;
- run screenshot/device QA only if the rail/shell visuals change materially.

## Scope Notes

This audit did not modify Kotlin, flow, navigation, billing, privacy, storage,
OCR, PostScan behavior or app UI. The untracked `qa/` directory was left
untouched.
