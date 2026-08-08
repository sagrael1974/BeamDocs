# BeamDocs — section & row pattern audit

Scope: every screen that renders a titled group of rows. Read-only audit; no code
changed. Reference for the norm decision below and for the mockup prompt in
`MOCKUP_PROMPT.md`.

## 1. Section headers found in the codebase

Six independent implementations. None of them agree on style or colour.

| # | Implementation | Where | Style | Colour |
|---|---|---|---|---|
| 1 | `BeamSectionHeader` | `core/ui/.../BeamSectionHeader.kt:30` | `BeamType.sectionTitle` = `titleSmall` (15sp Bold) | `onSurface` |
| 2 | `SettingsSectionCard` | `settings/.../SettingsSharedComponents.kt:179` | `titleSmall` + `SemiBold` override | `textMuted` |
| 3 | `RecentDocumentsSection` | `document/.../home/RecentDocumentsSection.kt:65` | `BeamType.sectionTitle` | `textSub` |
| 4 | `ReminderGroupSection` | `document/.../reminders/DocumentRemindersScreen.kt:213` | `titleSmall` | `onSurface` |
| 5 | `FolderHubLibraryHeader` | `document/.../folders/FolderHubContent.kt:1027` | `BeamType.cardTitle` = `titleMedium` (16sp) | `onSurface` |
| 6 | `FolderHubSheetSectionTitle` | `document/.../folders/FolderHubContent.kt:887` | `BeamType.caption` = `labelMedium` (12sp) | `textSub` |

`DetailSectionLabel` (`document/.../detail/components/DetailSectionLabel.kt:9`) is a
seventh variant (`labelLarge` / `onSurfaceVariant`) that is **never called** — dead code.

**Correction (verified by call-site count, see `DESIGN_SYSTEM_REVIEW.md`):** the
shared `BeamSectionHeader` has **zero live call sites**. Its only three
consumers — `HomeQuickActionsSection.kt:46`, `FoldersSection.kt:32`,
`HomeUpcomingRemindersSection.kt:41` — are themselves unreachable dead code, as
are variants 3 and 6 in the table above. Every live screen hand-rolls its own
header. Variant 1 is therefore not "the shared one that some screens use"; it is
a well-written component nothing calls.

Consequence: header size across the app ranges 12sp → 16sp and colour ranges
`onSurface` → `textSub` → `textMuted`. The user cannot learn "this is a section
title" because it never looks the same twice.

## 2. Row containers

| Pattern | Where | Container |
|---|---|---|
| Rounded card per row, no border, no divider | `GroupedSettingsRow` (`SettingsSharedComponents.kt:201`) | `Surface` + `BeamRadius.lg`, rows spaced `space4` |
| Rounded card with conditional border | `ThemePreviewCard` (`SettingsSharedComponents.kt:668`) | `Card` + `lg` + `BorderStroke` hairline/thin |
| Rounded card with permanent border | `SettingsProCard` (`SettingsSharedComponents.kt:73`) | `Surface` + `lg` + `BorderStroke(borderThin)` |
| Transparent row, border only when selected | `FolderHubSheetSortRow` (`FolderHubContent.kt:909`) | `Surface` + `md`, `Color.Transparent` at rest |
| Small-radius bordered card | `DetailSmartSuggestionSection.kt:88,168` | `BeamRadius.compactAction` (10dp) + border |
| Ad-hoc hairline border, literal dp | `DetailOcrSection.kt:119` | `BorderStroke(0.5.dp, outline.copy(alpha=0.12f))` — bypasses `BeamUi.borderHairline` |

Five radii in use for the same conceptual object (a row): `compactAction` 10dp,
`md` 12dp, `lg` 16dp, plus `pill` for chips. **No screen uses a divider anywhere**
— `HorizontalDivider` appears nowhere in the row patterns above. Separation is
always achieved by a card outline, which is the expensive option visually.

The `last: Boolean` parameter on `GroupedSettingsRow` is accepted and passed by
callers but never read in the body — it was presumably meant to suppress a
divider that was never implemented.

## 3. Icon treatment

| Pattern | Where | Treatment |
|---|---|---|
| Icon in a 42dp rounded container, `surfaceMuted` bg, `textSub` tint | `GroupedSettingsRow:270` | container |
| Icon in a 48dp container, `proCont` bg, `pro` tint | `SettingsProCard:89` | container |
| Icon in a 32dp container (`smartIconContainer`) | detail smart suggestions | container |
| Bare icon, `textTertiary` tint | chevrons everywhere | no container |
| Bare icon, `primary` tint | `BeamSectionAction:129` | no container |

`GroupedSettingsRow` drops the leading icon entirely at `isVeryLargeFontScale`
(`showLeadingIcon = !adaptivePolicy.isVeryLargeFontScale`), which is an implicit
admission that the icon carries no information — it is decoration.

## 4. Verdict

The token layer is not the problem. `BeamUi`, `BeamRadius`, `BeamColors` and
`BeamType` are rich and consistently *available*; screens simply compose them
into six different section patterns and six different row patterns. The fix is a
composition norm, not new tokens.

The one real token gap: `BeamType.sectionTitle` maps to `titleSmall` (15sp),
which is too small to function as a section anchor and is the reason every screen
felt free to override it.

## 5. The norm (decision)

**Section header**
- Style: `headlineSmall` (22sp SemiBold) — remap `BeamType.sectionTitle` to it.
- Colour: `primary`. This is the accent's single structural job; it is what makes
  a section readable as a section.
- Padding: `space20` horizontal, `space12` below, `space24` above the next section.
- Optional trailing action stays `labelLarge` / `primary` (already correct).

**Row**
- No card. No per-row shape, no border, no elevation. Background = the screen
  surface.
- Rows adjacent, separated by `HorizontalDivider` in `palette.divider`, indented
  to the left edge of the title text. No divider after the last row of a section.
- Min height `settingsRowMinHeight` (68dp), horizontal padding `space20`.

**Icon**
- Bare icon, no container, `iconLg` (24dp), tint `palette.iconSecondary`.
- Accent tint is reserved for the header and for interactive affordances, not for
  decorative row icons — `PrimaryLight #2F6F5E` is too low-contrast against text
  to work as an ING-style icon colour, and tinting rows would compete with the
  header for the same signal.

**Chevron**
- `iconMd` (20dp), `palette.textTertiary`. Present only when the row navigates.

**Escape hatches (rows that stay cards, deliberately)**
- `SettingsProCard` — a promotion, not a list row; it *should* stand out.
- `ThemePreviewCard` — a selection control with a visual sample; the card is the
  selection target.
- Document rows in the list/home — content is a thumbnail, not a label; the card
  frames unpredictable scan imagery. Norm applies to their section headers only.

## 6. Migration order

Prerequisite: the deletion pass in `DESIGN_SYSTEM_REVIEW.md` steps 1–6. Several
files listed below are dead and must not be migrated, only removed.


1. `BeamType.sectionTitle` → `headlineSmall`; add `BeamType.sectionTitleColor`.
2. Rewrite `SettingsSectionCard` + `GroupedSettingsRow` to the norm; make `last`
   drive the divider. Covers Settings, Backup, Signature, Privacy.
3. Replace variants 3–6 with `BeamSectionHeader`; delete `DetailSectionLabel`.
4. Detail screen sections (`DetailOcrSection`, `DetailSmartSuggestionSection`) —
   collapse `compactAction`/`md`/literal-dp borders onto the norm.
5. Folder hub — the largest surface, do last.
