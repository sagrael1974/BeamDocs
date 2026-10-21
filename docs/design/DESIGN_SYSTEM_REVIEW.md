# BeamDocs — design system review

**Status (docs audit 2026-10-21):** historical dead-code inventory (2026-08).
Re-check any "dead" claim in the code before acting on it.

Full pass over the UI layer: what exists, what is used, what can be deleted.
Read-only; no code changed. Method: every function whose name starts uppercase in
a `src/main` source set, counted against every reference across `src/main`,
`src/test` and `src/androidTest`. A function with zero references outside its own
file is reported dead. Same method for tokens and string resources.

Supersedes the incorrect call-site counts in section 1 of
`SECTION_NORM_AUDIT.md`.

## Verdict

The token layer is well built and barely the problem. The component layer has
rotted: roughly **2 100 lines across 24 files** are unreachable, including six of
sixteen shared components in `core/ui`. Screens grew by inlining, and the
extracted components they were refactored out of were never deleted — so the
codebase now contains, for most patterns, one dead "official" version and one
live inline copy.

The single most damaging consequence: **`BeamSectionHeader` has zero live call
sites.** The shared section header exists, is well written, and is used by
nothing — all three of its consumers are themselves dead. Every live screen
hand-rolls its own header. That is the root cause of the inconsistency found in
the section audit, and it is not a design problem, it is a deletion that never
happened.

## 1. Dead components

### Fully dead files — every composable unreachable

| File | Lines |
|---|---|
| `documents/ui/list/home/ViewSelector.kt` | 311 |
| `documents/ui/detail/components/DetailOcrSection.kt` | 200 |
| `documents/ui/list/home/HomeQuickFilters.kt` | 142 |
| `core/ui/components/BeamDetentBottomSheet.kt` | 136 |
| `core/ui/components/BeamPrimaryFab.kt` | 123 |
| `documents/ui/list/home/HomeQuickActionsSection.kt` | 121 |
| `documents/ui/detail/components/PdfPreviewSection.kt` | 96 |
| `documents/ui/smart/SmartHintSurface.kt` | 94 |
| `core/ui/components/BeamEmptyState.kt` | 81 |
| `documents/ui/postscan/components/FolderRowSelector.kt` | 80 |
| `documents/ui/list/home/HomeSearchRow.kt` | 69 |
| `core/ui/components/BeamFilterChip.kt` | 59 |
| `documents/ui/list/components/SelectionTopAppBar.kt` | 54 |
| `documents/ui/list/components/ThumbnailBox.kt` | 49 |
| `documents/ui/detail/components/DetailPrimaryAction.kt` | 48 |
| `documents/ui/detail/components/DetailDangerZone.kt` | 40 |
| `documents/ui/detail/components/DocumentActionsSection.kt` | 35 |
| `documents/ui/detail/components/DetailSectionLabel.kt` | 16 |

**1 754 lines.** Eight of these are the Document detail screen's extracted
components — the screen grew to 2 903 lines by inlining all of them.

### Dead, but not simply deletable

| File | Lines | Why it needs care |
|---|---|---|
| `core/ui/components/BeamSectionHeader.kt` | 138 | Dead only because its three consumers are dead. **Revive, do not delete** — it is the norm's section header. |
| `documents/ui/list/home/FoldersSection.kt` | 54 | Dead, but pinned by `ColorMigrationGuardTest` |
| `documents/ui/detail/components/DocumentInfoSection.kt` | 101 | Dead, but pinned by `ColorMigrationGuardTest` |
| `documents/ui/reminders/HomeUpcomingRemindersSection.kt` | 141 | `HomeUpcomingRemindersSection` is dead, but `ReminderListRow` inside it is used by `DocumentRemindersScreen` — move the row out first |

`DetailOcrSection.kt` is in the fully-dead table *and* pinned by the guard test.

### Dead functions inside live files

| Function | File |
|---|---|
| `BeamRootHeader`, `BeamTopLevelSearchButton` | `core/ui/components/BeamRootHeader.kt` (`BeamTopLevelHeader`, `BeamDocsWordmark` are live) |
| `TonalSurface`, `CompactPillControl` | `core/ui/components/BeamPremiumSurfaces.kt` |
| `DetailLoadingContent` | `documents/ui/detail/components/DetailEmptyStates.kt` |
| `CreateFolderListRow` | `documents/ui/list/folders/FolderHubContent.kt` |
| `DataBackupSettingsRows` | `settings/ui/BackupSettingsScreen.kt` |
| `SettingsTrustFooter`, `SignatureSettingsRow` | `settings/ui/SettingsSharedComponents.kt` |

`SettingsTrustFooter` is especially telling: `SettingsTrustFooterLargeText` right
below it is live and contains the same layout twice, once for each font scale.
The dead one is the original.

### `core/ui` component usage

| Component | Consumer files |
|---|---|
| `BeamAdaptiveContent` | 11 |
| `BeamMenuRow` | 8 |
| `BeamBottomSheetDragHandle` | 8 |
| `BeamDestructiveConfirmDialog` | 5 |
| `BeamQuickActions` | 3 |
| `BeamPageOverlaySurface` | 2 |
| `BeamIconButton` | 1 |
| `BeamSearchBar` | 1 |
| `BeamThumbnail` | 1 |
| `BeamSectionHeader` | **0** |
| `BeamDetentBottomSheet` | **0** |
| `BeamEmptyState` | **0** |
| `BeamFilterChip` | **0** |
| `BeamPrimaryFab` | **0** |

Four components with a single consumer are not yet a shared vocabulary — they are
extractions waiting to be either adopted or folded back.

## 2. Dead tokens

**`BeamUi` — 12 never referenced anywhere:**
`actionIconContainer`, `compactActionVisualHeight`, `compactBadgePaddingVertical`,
`compactSpacing`, `documentRowLargeTextSpacing`, `documentStatusChipPaddingVertical`,
`fabPadding`, `folderIconContainer`, `settingsThemePreviewMinHeight`,
`signaturePreviewWidth`, `smartActionIcon`, `smartCardLargeTextPadding`.

A further **63 tokens have exactly one consumer.** Many are legitimate (one
component owns one measurement), but `settingsThemePreview*` alone is seven
single-use tokens serving one decorative preview widget.

**`BeamSemanticColors` — the entire object is dead.** All eight roles
(`success`, `warning`, `destructive`, `info`, `signature`, `favorite`,
`ocrProcessing`, `ocrFailed`) have zero references; everything reads from
`BeamColors.current` instead. Delete the object.

**`BeamSurface` — 3 of 9 dead:** `focusedBorder`, `selectedSurface`,
`surfacePressed`.

**`BeamType` — 2 dead:** `screenTitle` (screens use `BeamScreenTitleStyle`
directly instead) and `supportingText`. `statusLabel` has one consumer.

**`BeamStateAlpha` — 4 of 5 dead:** `Pressed`, `Focused`, `Selected`,
`ModalScrim`. Only `DisabledContent`/`DisabledContainer` survive. State layers are
computed in `BeamStateLayer` with inline alpha literals instead.

**`BeamRadius.xs` (6dp)** — never used. `BeamShapes` maps it to
`Shapes.extraSmall`, which is itself unreachable in practice (see below).

**`BeamPalette` — 14 fields never read:**
`badgeFavoriteContainer`, `badgePdfContainer`, `badgePdfContent`,
`badgePendingContainer`, `bottomNavScanHalo`, `compactBadgeBorder`,
`compactBadgeContent`, `favorite`, `favoriteCont`, `onWarning`,
`placeholderText`, `surfaceBright`, `textDisabled`, `textSecondary`.

Note `divider` is read **once** in the entire app. That is the numeric form of the
finding from the section audit: separation is done with card outlines, never with
dividers.

**`Color.kt` — 4 dead constants:** `PrimaryContainerTextLight`, `Teal400`,
`Teal900`, `TealContainer` — leftovers from the pre-sage teal era.

## 3. Dead strings

**196 of 817 string resources (24%) are unreferenced** from Kotlin or XML.
They are translated into 8 locales, so this is roughly **1 760 dead translation
lines** that every future locale pass has to carry.

The clusters map exactly onto the dead components: `empty_desk_*`,
`empty_trust_*`, `empty_hero_*`, `empty_feature_*` (old empty states),
`folders_*` (~30 keys from a folder-hub design that was replaced),
`smart_*` (~15 keys), `ocr_entity_*` (8 keys), `detail_meta_*` /
`detail_section_*`, plus `home_recent_*`, `paywall_cta`, `premium_pro`.

Verify `file_provider_authority` by hand before deleting — it may be referenced
from a manifest attribute the scan does not cover.

Full list: run the same comparison, or see the cleanup ticket.

## 4. Structural findings

**Shapes are declared and bypassed.** `BeamShapes` feeds `MaterialTheme.shapes`,
which is referenced **14 times**. `RoundedCornerShape(...)` is called directly
**201 times**. The Material shape system is effectively decorative; corner radius
is a per-call-site decision.

**Three parallel palette abstractions.** `MaterialTheme.colorScheme` (Material),
`BeamColors.current` (ours), and `settingsPalette()` — a `SettingsPalette` data
class in `feature/settings` that copies 21 fields out of `BeamPalette` and renames
three of them (`secondary` → `pro`, `secondaryCont` → `proCont`,
`onSecondaryCont` → `onPro`). The rename is the only thing it adds. Screens mix
all three within a single composable.

**A fourth, local spacing system.** `FolderHubRhythm` in `FolderHubContent.kt`
defines 17 values; 10 alias `BeamUi` tokens, 7 are raw `.dp` literals
(`sectionHeaderActionHeight`, `searchControlHeight`, `folderRowMinHeight`,
`createFolderRowMinHeight`, `createFolderIconContainer`, `folderRevealWidth`,
`folderTrailingWidth`). So the largest folder surface has its own private token
set that partly shadows the global one.

**368 raw `.dp` literals** across `feature/`, `ui/` and `core/ui`, and **113
`Color(0x…)` literals** outside the theme package.

**The guard test pins dead files.** `ColorMigrationGuardTest` asserts on the
contents of `FoldersSection.kt`, `DocumentInfoSection.kt` and
`DetailOcrSection.kt` — all unreachable in production. The colour-migration guard
is currently protecting code no user can reach, and it will fail the moment that
code is deleted. Assertions must be dropped in the same commit as the files.

**Four screens carry the app.** `DocumentDetailScreen` 2 903 lines,
`FolderHubContent` 2 557, `PostScanReviewScreen` 2 360, `SignDocumentScreen`
1 806. These four are where the inlining happened and where the component-layer
rot originates.

## 5. Cleanup plan

Ordered so that nothing breaks mid-way.

1. **Move `ReminderListRow`** out of `HomeUpcomingRemindersSection.kt` into its
   own file under `documents/ui/reminders/`.
2. **Delete the 18 fully dead files** (1 754 lines), plus
   `HomeUpcomingRemindersSection.kt` and `FoldersSection.kt`.
3. **In the same commit**, drop the `ColorMigrationGuardTest` assertions for
   `FoldersSection.kt`, `DocumentInfoSection.kt` and `DetailOcrSection.kt`, and
   delete `DocumentInfoSection.kt`.
4. **Delete the dead functions inside live files** (7 functions), including the
   duplicated `SettingsTrustFooter`.
5. **Delete dead tokens**: all of `BeamSemanticColors`, 12 `BeamUi` values, 14
   `BeamPalette` fields, 4 `BeamStateAlpha` constants, 3 `BeamSurface` accessors,
   2 `BeamType` styles, `BeamRadius.xs`, 4 `Color.kt` constants.
6. **Delete the 196 dead strings** from `values/` and all 8 translation files.
7. **Revive `BeamSectionHeader`** as part of the norm migration — remap
   `BeamType.sectionTitle` to `headlineSmall`, colour it `primary`, and route
   every live screen through it.
8. **Fold `SettingsPalette` into `BeamPalette`** by adding proper `pro*` roles, or
   drop the rename and use `secondary*` directly.
9. **Decide on shapes**: either route radii through `MaterialTheme.shapes` or
   delete `BeamShapes` and keep `BeamRadius` as the single source. The current
   split serves nobody.

Steps 1–6 are pure deletion and can land before any visual work. Steps 7–9 belong
with the norm migration.
