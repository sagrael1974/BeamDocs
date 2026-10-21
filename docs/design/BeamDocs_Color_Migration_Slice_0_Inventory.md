# BeamDocs Color Migration - Slice 0 Inventory

**Status (docs audit 2026-10-21):** historical. Inventory for the
Obsidian/Mint/Indigo migration, which Quiet Professional superseded on
2026-07-25. Current tokens: `BeamDocs_UI_System.md`.

Date: 2026-07-21
Scope: documentation-only inventory for the Obsidian + Mint + Indigo color migration.

## Goal

Slice 0 records the current production color usage without changing UI,
navigation, product behavior, billing, OCR, storage or privacy behavior. Later
slices should use this file as a migration map, not as permission to broaden a
slice.

## Inventory Commands

Production source roots were scanned with:

```powershell
rg --count-matches "Color\(" app core data domain feature ui -g "*.kt" | Select-String "src\\main|src/main"
rg --count-matches "Color\.(White|Black|Transparent)" app core data domain feature ui -g "*.kt" | Select-String "src\\main|src/main"
rg --count-matches "\.copy\(alpha\s*=" app core data domain feature ui -g "*.kt" | Select-String "src\\main|src/main"
rg --count-matches "\b(accent|premium|processing|success|warning|error)\b" app core data domain feature ui -g "*.kt" | Select-String "src\\main|src/main"
rg --count-matches "MaterialTheme\.colorScheme\.(primaryContainer|secondary|tertiary)" app core data domain feature ui -g "*.kt" | Select-String "src\\main|src/main"
```

The broad `accent/premium/processing/success/warning/error` scan intentionally
overmatches non-color code such as domain result names, log statuses and typed
errors. Only UI/theme color-bearing usages are classified below.

## Baseline Counts

| Pattern | Production hit shape | Notes |
| --- | ---: | --- |
| Direct `Color(...)` | 158 matches | Mostly theme token definitions, vector icon paths, Foldery attention helpers, Home empty illustration, technical PDF/OCR/signature white canvases. |
| `Color.White/Black/Transparent` | 43 matches | Includes vector path defaults, transparent selected/unselected backgrounds, modal/page transparent surfaces and technical bitmap/PDF render backgrounds. |
| `.copy(alpha = ...)` | 137 matches | State overlays, scrims, illustration fades, surface translucency, selected/focused borders and technical preview fades. |
| `primaryContainer/secondary/tertiary` direct Material mapping | 9 matches | Highest-risk semantic debt: shared filter chip, Paywall Pro surfaces, legacy Detail signed/OCR/status surfaces, Settings theme preview accent. |

## Priority Files

| File | Current usage | Slice owner | Target classification |
| --- | --- | --- | --- |
| `core/ui/src/main/java/com/rafaelpaula/beamdocs/core/ui/theme/Color.kt` | Current palette constants, old `Accent*`, `Premium*`, `Processing*`, success/warning/error pairs, preview overlay and badge tokens. | Slice 1 | Token foundation; move to symmetric Obsidian/Mint/Indigo roles. |
| `core/ui/src/main/java/com/rafaelpaula/beamdocs/core/ui/theme/BeamUi.kt` | `BeamPalette` exposes old `accent`, `premium`, `processing`; `BeamStateLayer` hardcodes alpha values. | Slice 1 | Add explicit roles and `BeamStateAlpha`; keep status roles semantically separate. |
| `core/ui/src/main/java/com/rafaelpaula/beamdocs/core/ui/theme/Theme.kt` | Material mapping uses transparent surface tint and current primary/error only. | Slice 1 | Map Material primary to Mint, secondary to Indigo, tertiary to neutral fallback, inverse roles explicit. |
| `core/ui/src/main/java/com/rafaelpaula/beamdocs/core/ui/components/BeamFilterChip.kt` | Selected chip uses `MaterialTheme.colorScheme.primaryContainer`. | Slice 2 | Selection/action state via `BeamPalette`/state layer, not raw Material container. |
| `core/ui/src/main/java/com/rafaelpaula/beamdocs/core/ui/components/BeamThumbnail.kt` | Signature marker uses `BeamSemanticColors.signature` (teal legacy) and placeholder uses Material on-surface variant. | Slice 2 | Signed/signature marker should resolve through success/signature semantic token; placeholder remains neutral. |
| `app/src/main/java/com/rafaelpaula/beamdocs/paywall/ui/PaywallScreen.kt` | Pro/chips/value cards/plan highlights use `primaryContainer`; CTA uses primary; purchase note uses success. | Slice 3 | PRO surfaces to secondary/Indigo, purchase CTA stays primary/Mint, trust/base surfaces neutral. |
| `feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/components/DetailSmartSuggestionSection.kt` | Smart card, icon, border and title use primary. | Slice 3 | Smart/OCR/PRO family should move to secondary/Indigo. |
| `feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/components/DetailOcrSection.kt` | OCR pending/processing/done use primary; no-text uses tertiary; failed uses error. | Slice 3 | Processing/info to secondary, no-text to warning, failed to error, done to success or neutral depending surface. |
| `feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/components/DetailHeader.kt` | Signed status uses `secondary`. | Slice 3 | Signed status to success, not secondary/Indigo. |
| `feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/detail/components/DocumentInfoSection.kt` | Signed notice uses `secondary`; card surface uses Material surface variant alpha. | Slice 3 | Signed notice to success; card surface to neutral semantic surface. |
| `feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/folders/FolderHubContent.kt` | Attention panel has local amber `Color(...)` helpers and alpha overlays; selected chips use primary/transparent. | Slice 3 | Attention/reminder to warning tokens; passive folder/chip/icon surfaces neutral unless selected/action. |
| `feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/home/HomeEmptyState.kt` | Empty illustration uses local cyan HEX values, `beamColors.accent`, `accent.copy(...)`, `Color.White`, `Color.Transparent`. | Slice 4 | Illustration allowlist or named scan visual token; CTA remains primary/Mint. |
| `feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/list/home/HomeDocumentRow.kt` | Favorite thumbnail uses local `FavoriteThumbnailGold = Color(0xFFFFC107)`. | Slice 4 | Favorite selected state should use favorite semantic token; passive actions neutral. |
| `feature/settings/src/main/java/com/rafaelpaula/beamdocs/settings/ui/SettingsDesignTokens.kt` | Settings `pro` maps to `beam.premium`. | Slice 4 | PRO maps to secondary/Indigo role after token foundation. |

## Old Usage To New Semantic Role

| Old/current usage | Current meaning | New role |
| --- | --- | --- |
| `MaterialTheme.colorScheme.primary` for buttons, Scan FAB, selected bottom nav and selected document checks | Real action/selection | Keep as `primary` / Mint. |
| `MaterialTheme.colorScheme.primary` in Smart suggestions and OCR processing/info | Smart/OCR semantic signal | Move to `secondary` / Indigo. |
| `MaterialTheme.colorScheme.primaryContainer` in Paywall Pro chips, value icons, trust block and highlighted Pro plan | Mixed Pro, trust and highlight | PRO/highlight to `secondaryContainer`; trust/base surfaces to neutral surfaces. |
| `MaterialTheme.colorScheme.primaryContainer` in `BeamFilterChip` selected state | Generic selection | Use `BeamStateLayer.selectedContainer` or explicit selected surface + selected content. |
| `MaterialTheme.colorScheme.secondary` for signed copies | Signed/success state | Move to `success`; signed must not use Indigo. |
| `MaterialTheme.colorScheme.tertiary` for OCR no-text | Warning/recoverable attention | Move to `warning`; tertiary remains neutral fallback. |
| `BeamPalette.accent` / `Accent*` | Legacy indigo-ish visual emphasis, mostly Home illustration | Replace with named `secondary` or an allowlisted illustration/scan visual token. |
| `BeamPalette.premium` / `Premium*` | Legacy amber Pro treatment | Replace with `secondary`/Indigo for PRO. Warning/amber remains warning only. |
| `BeamPalette.processing` / `Processing*` | Legacy blue OCR/processing info | Replace with `secondary`/Indigo unless a status-specific processing token is kept as an alias to secondary. |
| Local Foldery attention HEX helpers | Warning/reminder/attention panel | Replace with warning container/content/border tokens. |
| Local Home empty cyan scan HEX values | Illustration scan beam asset | Either remove, or allowlist behind a named scan illustration token. |
| Local favorite gold `Color(0xFFFFC107)` | Favorite thumbnail marker | Replace with favorite semantic token, not primary, warning or secondary. |
| `Color.White` in Android PDF/OCR/signature bitmap rendering | Technical page/render background | Allowlist as asset/rendering white, not UI theme color. |
| `Color.Black` in vector icon path definitions | Vector default path paint | Allowlist in BeamIcons vector definitions; tint is supplied by callers. |
| `Color.Transparent` for unselected backgrounds, page surfaces, sheets, vector gaps | Structural transparency | Keep where it expresses absence of fill/surface; future scrims should use `BeamStateAlpha.ModalScrim`. |
| `.copy(alpha = ...)` for scrims and state overlays | State/scrim alpha | Move recurring state values to `BeamStateAlpha`; keep animation/progress alpha local where dynamic. |

## Baseline For Legacy Roles

| Role | Current source | Current meaning | Migration decision |
| --- | --- | --- | --- |
| `accent` | `BeamPalette.accent`, `AccentLight`, `AccentDark`, `accentCont`; consumed prominently by `HomeEmptyState`. | Legacy visual emphasis, closest to old Indigo. | Do not add new uses. Slice 1 should replace with `secondary` or isolate an illustration token. Slice 5 should add a non-increase guard. |
| `premium` | `BeamPalette.premium`, `PremiumLight`, `PremiumDark`, `SettingsPalette.pro`, `premiumBorder`, `BeamSemanticColors.premium`. | Pro/upsell, currently amber and semantically confused with warning. | Migrate PRO to `secondary`/Indigo. Leave amber only for warning/reminder/attention. |
| `processing` | `BeamPalette.processing`, `ProcessingLight/Dark`, processing badge tokens and OCR-related surfaces. | OCR/processing/info status, currently blue. | Migrate Smart/OCR/processing to `secondary`/Indigo or a status alias backed by secondary. Failed stays error; no-text stays warning. |

## Allowlist Candidates

These should not be blindly migrated in feature slices:

| Area | Files | Reason |
| --- | --- | --- |
| Android PDF/OCR/signature white render canvases | `core/storage`, `data/ocr`, `data/signatures`, `feature/scan`, `app/navigation/NavGraph.kt` bitmap/PDF setup lines | White is page or bitmap content, not app UI chrome. |
| Beam icon vectors | `core/ui/src/main/java/.../icons/*` | `Color.Black` is vector path default; runtime tint comes from `Icon`. |
| Transparent structural fills | selection backgrounds, viewer page surfaces, menu/sheet defaults | Transparency is often layout/state structure, not palette debt. |
| Home empty illustration | `HomeEmptyState.kt` | It is a drawn illustration; migration should either name the token or explicitly allowlist the asset colors. |

## Follow-Up Verification For Later Slices

- Slice 1: completed on 2026-07-21. Palette contract tests now cover
  light/dark values, Material mapping, inverse roles, tertiary contrast, status
  pairs and `BeamStateAlpha`.
- Slice 2: verify shared component previews/goldens if available.
- Slice 3: visually check Paywall, Detail OCR/Smart/signed and Foldery
  attention in light/dark.
- Slice 4: visually check Home empty, PostScan recovery, Settings theme/pro and
  Signature.
- Slice 5: implemented on 2026-07-21. App unit tests now enforce non-increase
  guards for legacy `accent`, `premium` and `processing` color roles, plus
  scoped semantic guards for Paywall, Detail Smart/OCR/signed and Foldery
  attention/folder visuals. Core UI tests now cover additional text, icon,
  selected-state, secondary and structural contrast pairs. Reduce the guard
  baselines as later migration slices remove compatibility aliases.

## Slice 0 Verification

- No Kotlin, XML, resources, navigation or behavior changed.
- This document is the only intended artifact.
- Required check: `git diff --check`.
