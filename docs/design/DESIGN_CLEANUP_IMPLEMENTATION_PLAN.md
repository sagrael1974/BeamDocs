# Design system cleanup & section norm — implementation plan

**Status (docs audit 2026-10-21):** historical. Phase A landed; Phase B is
superseded by `VISUAL_NORM_ROLLOUT_PLAN.md`, which also records the state of
Phase C.

Companion to `DESIGN_SYSTEM_REVIEW.md` (what is dead) and `SECTION_NORM_AUDIT.md`
(what the norm is). This file is the execution plan.

Twelve slices in three phases. Every slice is one commit, independently
revertible, and leaves the app buildable and the test suite green.

Commands per `docs/codex/COMMANDS.md`, run from the repository root in
PowerShell:

```powershell
.\gradlew.bat :app:compileDebugKotlin --console=plain
```

```powershell
.\gradlew.bat :app:testDebugUnitTest --console=plain
```

Guard tests walk the repository root — a stray `.claude/worktrees` copy of the
sources makes them fail for reasons unrelated to the change. Check that first if
a guard test fails unexpectedly.

---

## Phase A — deletion (slices 1–7)

No visual change whatsoever. Every slice is removal of unreachable code. If any
slice produces a visual diff, something in the analysis was wrong — stop and
re-verify rather than adjusting the UI.

### Slice 1 — Extract `ReminderListRow`

**Why first:** slice 3 deletes `HomeUpcomingRemindersSection.kt`, and
`ReminderListRow` lives inside it while being used by `DocumentRemindersScreen`.
Nothing can be deleted until this row has moved.

**Do:**
- Create `feature/document/src/main/java/com/rafaelpaula/beamdocs/documents/ui/reminders/ReminderListRow.kt`.
- Move `ReminderListRow` (and any private helper it alone uses) verbatim — no
  behaviour or styling change.
- Fix the import in `DocumentRemindersScreen.kt`.

**Verify:** compile + full unit suite. `DocumentRemindersScreen` must render
identically.

**Risk:** none beyond a missed private helper; the compiler catches it.

**Commit:** `Move ReminderListRow out of the dead reminders section`

---

### Slice 2 — Delete dead Document detail components

The largest single win: eight extracted components the 2 903-line
`DocumentDetailScreen` inlined and never removed.

**Delete:**
| File | Lines |
|---|---|
| `documents/ui/detail/components/DetailOcrSection.kt` | 200 |
| `documents/ui/detail/components/DocumentInfoSection.kt` | 101 |
| `documents/ui/detail/components/PdfPreviewSection.kt` | 96 |
| `documents/ui/detail/components/DetailPrimaryAction.kt` | 48 |
| `documents/ui/detail/components/DetailDangerZone.kt` | 40 |
| `documents/ui/detail/components/DocumentActionsSection.kt` | 35 |
| `documents/ui/detail/components/DetailSectionLabel.kt` | 16 |

Also remove `DetailLoadingContent` from `DetailEmptyStates.kt` (keep
`DetailFileNotFoundContent` and `DetailErrorContent` — both live).

**In the same commit** remove the `ColorMigrationGuardTest` assertions that pin
`DetailOcrSection.kt` and `DocumentInfoSection.kt`. Those blocks assert on files
that will no longer exist; leaving them turns a green suite red.

**Before deleting `DetailOcrSection.kt`,** confirm the OCR status colour mapping
it asserts (`PENDING/PROCESSING → secondary`, `DONE → success`,
`NO_TEXT → warning`, `FAILED → error`) still exists in the inline copy inside
`DocumentDetailScreen.kt`. If the inline copy diverged, the guard was protecting
the wrong file and the real mapping needs a new assertion pointing at
`DocumentDetailScreen.kt` — add it rather than dropping the guarantee.

**Verify:** compile + full suite, with attention to
`com.rafaelpaula.beamdocs.design.*`.

**Risk:** medium — this is the slice that touches guard tests. The mapping check
above is the only judgement call in Phase A.

**Commit:** `Delete the detail components the screen inlined`

---

### Slice 3 — Delete dead home & list components

**Delete:**
| File | Lines |
|---|---|
| `documents/ui/list/home/ViewSelector.kt` | 311 |
| `documents/ui/list/home/HomeQuickFilters.kt` | 142 |
| `documents/ui/reminders/HomeUpcomingRemindersSection.kt` | 141 |
| `documents/ui/list/home/HomeQuickActionsSection.kt` | 121 |
| `documents/ui/smart/SmartHintSurface.kt` | 94 |
| `documents/ui/list/home/HomeSearchRow.kt` | 69 |
| `documents/ui/list/components/SelectionTopAppBar.kt` | 54 |
| `documents/ui/list/home/FoldersSection.kt` | 54 |
| `documents/ui/list/components/ThumbnailBox.kt` | 49 |
| `documents/ui/postscan/components/FolderRowSelector.kt` | 80 |

`HomeUpcomingRemindersSection.kt` is safe to delete only after slice 1.

**In the same commit** remove the `ColorMigrationGuardTest` assertion pinning
`FoldersSection.kt`.

**Verify:** compile + full suite. Manually open Home, Folders, Reminders and
Post-scan in a debug build — these are the surfaces whose neighbours were
removed.

**Risk:** low. Nothing here has a live caller.

**Commit:** `Delete the unreachable home, list and post-scan components`

---

### Slice 4 — Delete dead `core/ui` components

**Delete:**
| File | Lines |
|---|---|
| `core/ui/components/BeamDetentBottomSheet.kt` | 136 |
| `core/ui/components/BeamPrimaryFab.kt` | 123 |
| `core/ui/components/BeamEmptyState.kt` | 81 |
| `core/ui/components/BeamFilterChip.kt` | 59 |

**Do NOT delete `BeamSectionHeader.kt`.** It is dead today but is the target of
slice 8. Add a one-line comment at the top recording that, so a future cleanup
pass does not remove it before the migration lands.

**Verify:** compile + full suite.

**Risk:** none. Nothing outside `core/ui` references these.

**Commit:** `Delete four unused core/ui components`

---

### Slice 5 — Delete dead functions inside live files

| Function | File |
|---|---|
| `BeamRootHeader`, `BeamTopLevelSearchButton` | `core/ui/components/BeamRootHeader.kt` |
| `TonalSurface`, `CompactPillControl` | `core/ui/components/BeamPremiumSurfaces.kt` |
| `CreateFolderListRow` | `documents/ui/list/folders/FolderHubContent.kt` |
| `DataBackupSettingsRows` | `settings/ui/BackupSettingsScreen.kt` |
| `SettingsTrustFooter`, `SignatureSettingsRow` | `settings/ui/SettingsSharedComponents.kt` |

`SettingsTrustFooter` is the pre-accessibility original of
`SettingsTrustFooterLargeText`, which is live and handles both font scales. Delete
the original only — verify by reading both before removing.

Drop imports that become unused; the compiler will not always flag them.

**Verify:** compile + full suite.

**Risk:** low. Watch for a private helper that only the deleted function used —
delete those too rather than leaving new dead code behind.

**Commit:** `Delete dead composables left inside live files`

---

### Slice 6 — Delete dead tokens

**`core/ui/theme/BeamUi.kt`**
- Remove the whole `BeamSemanticColors` object (all eight roles unreferenced).
- Remove 12 `BeamUi` values: `actionIconContainer`, `compactActionVisualHeight`,
  `compactBadgePaddingVertical`, `compactSpacing`, `documentRowLargeTextSpacing`,
  `documentStatusChipPaddingVertical`, `fabPadding`, `folderIconContainer`,
  `settingsThemePreviewMinHeight`, `signaturePreviewWidth`, `smartActionIcon`,
  `smartCardLargeTextPadding`.
- Remove 4 `BeamStateAlpha` constants: `Pressed`, `Focused`, `Selected`,
  `ModalScrim`. Keep `DisabledContent` and `DisabledContainer`.
- Remove 3 `BeamSurface` accessors: `focusedBorder`, `selectedSurface`,
  `surfacePressed`.
- Remove 2 `BeamType` styles: `screenTitle`, `supportingText`.
- Remove 14 `BeamPalette` fields **and their initialisers in both
  `BeamPaletteDark` and `BeamPaletteLight`**: `badgeFavoriteContainer`,
  `badgePdfContainer`, `badgePdfContent`, `badgePendingContainer`,
  `bottomNavScanHalo`, `compactBadgeBorder`, `compactBadgeContent`, `favorite`,
  `favoriteCont`, `onWarning`, `placeholderText`, `surfaceBright`,
  `textDisabled`, `textSecondary`.

**`core/ui/theme/BeamRadius`** — remove `xs` (6dp) and the `extraSmall` entry it
feeds in `BeamShapes`.

**`core/ui/theme/Color.kt`** — remove `PrimaryContainerTextLight`, `Teal400`,
`Teal900`, `TealContainer`, plus any `*Light`/`*Dark` constant that becomes
orphaned once the palette fields above are gone. Re-run the unused-constant check
after the palette edit; deleting fields cascades.

Do this as one commit but in that order — the palette fields must go before the
colour constants, or the cascade is invisible.

**Verify:** compile + full suite. `ColorMigrationGuardTest` reads `Color.kt`;
confirm its legacy-role regexes still pass.

**Risk:** medium — the cascade is the trap. Nothing renders differently, but a
half-done cascade leaves new dead constants.

**Commit:** `Delete unreferenced design tokens`

---

### Slice 7 — Delete dead strings

196 keys unreferenced from Kotlin and XML, across `values/` and eight locale
files (`de`, `es`, `fr`, `it`, `nl`, `pl`, `pt`, and any others present).

**Do:**
- Regenerate the unused list against the tree *after* slices 2–5, since deleting
  components frees more keys than the current list shows. Do not reuse the stale
  list.
- Verify `file_provider_authority` by hand — it may be referenced from a manifest
  attribute the scan does not cover. When in doubt, keep it.
- Delete the key from `values/strings.xml` and from every locale file in the same
  commit. A key removed from `values/` but left in `values-de/` is a lint error.

**Beware:** `res` XML in this repo is CRLF. A leading `\n` in an `Edit`
`old_string` will merge two string lines. Match on the full line or use a
regex-based edit.

**Verify:** compile + full suite. Then switch the device language to German and
Polish and walk Home → Detail → Settings, checking for missing-string crashes.

**Risk:** low technically, but this is the slice most likely to remove a key that
is resolved dynamically. If any string is looked up by name at runtime, this
would break it — grep for `getIdentifier` before starting.

**Commit:** `Delete 196 unreferenced string resources`

---

## Phase B — the norm (slices 8–10) — SUPERSEDED

> **Do not work from slices 8–10.** They never landed, and they are replaced by
> `VISUAL_NORM_ROLLOUT_PLAN.md`, which re-cuts them as seven slices. Slice 8 as
> written below is unsafe: `BeamType.sectionTitle` has two live consumers that
> are not section headers (a bottom-sheet title and a paywall block title), and
> retargeting the token would silently blow both from 15sp to 22sp. Kept here for
> the reasoning only.

First visual changes. Each slice is reviewable as a screenshot diff.

### Slice 8 — Retarget the section title token

The smallest possible change that makes section headers work, and the one that
everything else builds on.

**Do:**
- `BeamType.sectionTitle`: `titleSmall` (15sp) → `headlineSmall` (22sp SemiBold).
- Add `BeamType.sectionTitleColor` returning `BeamColors.current.primary`, or
  give `BeamSectionHeader` a `titleColor` parameter defaulting to `primary` —
  prefer the parameter, it keeps colour out of the type object.
- Update `BeamSectionHeader` to use the accent colour by default and to apply
  `space20` horizontal padding, `space12` below.

**Expected visual impact:** none yet on live screens, because nothing calls
`BeamSectionHeader`. This slice only makes the component correct.

**Verify:** compile + suite. Render the `ThemeTokenPreview` composables in
Android Studio to eyeball light and dark.

**Risk:** none.

**Commit:** `Make the shared section header large and accented`

---

### Slice 9 — Settings rows to the norm

The reference implementation. Four screens change at once because they all sit on
the same two composables.

**`SettingsSectionCard`** (`SettingsSharedComponents.kt:179`)
- Title style → `BeamType.sectionTitle`, colour → `palette.primary`.
- Below-header spacing `space10` → `space12`; add `space24` above each section.
- Row spacing `space4` → `0.dp`.

**`GroupedSettingsRow`** (`SettingsSharedComponents.kt:201`)
- Remove the outer `Surface` shape and colour; the row sits on the screen
  background.
- Remove the `Surface` wrapping the leading icon; draw the `Icon` directly at
  `BeamUi.iconLg`, tint `palette.iconSecondary`. Keep the danger and pro colour
  branches.
- Add `HorizontalDivider(color = palette.divider)` after the row when `!last`,
  with `startIndent` = `settingsRowIconContainer + space12` so it aligns to the
  title text.
- **Make `last` actually drive that divider** — it is currently accepted and
  ignored.
- Horizontal padding `space16` → `space20`.

**Deliberately unchanged:** `SettingsProCard` and `ThemePreviewCard` keep their
cards. They are the documented exceptions; the contrast against flat rows is the
point.

**Check the large-font path.** `GroupedSettingsRow` drops the leading icon at
`isVeryLargeFontScale`. With no icon container, the divider indent must fall back
to `space20` or the divider will float. Handle both branches.

**Verify:** compile + suite. Screenshot Settings, Backup, Signature and Privacy
in light and dark, at font scale 1.0 and 2.0.

**Risk:** medium — the accessibility branches are where this breaks.

**Commit:** `Move settings rows onto the section norm`

---

### Slice 10 — Route live headers through the shared component

Kill the remaining hand-rolled variants.

| Replace | In |
|---|---|
| Hand-rolled title | `home/RecentDocumentsSection.kt:65` (keep its "View all" as `actionText`) |
| Hand-rolled title | `reminders/DocumentRemindersScreen.kt:213` |
| `FolderHubLibraryHeader` title | `folders/FolderHubContent.kt:1027` |
| `FolderHubSheetSectionTitle` | `folders/FolderHubContent.kt:887` |

The bottom-sheet title (12sp) is the one genuine judgement call: 22sp may be too
large inside a sheet. If so, add an explicit `BeamSectionHeader` size variant
rather than letting the sheet keep a private style — one exception, named and
documented, beats a sixth variant.

**Verify:** compile + suite. Screenshot Home, Reminders, Folder hub and the
folder sort/filter sheet, light and dark.

**Risk:** medium — Folder hub is the largest surface and has the most states
(sorting, filters, pinned, empty, search-no-results). Walk all of them.

**Commit:** `Route every section header through BeamSectionHeader`

---

## Phase C — structural (slices 11–12)

Optional, but the review's remaining findings. Can be deferred without blocking
anything.

### Slice 11 — Fold `SettingsPalette` into `BeamPalette`

`settingsPalette()` copies 21 fields and renames three (`secondary` → `pro`,
`secondaryCont` → `proCont`, `onSecondaryCont` → `onPro`). The rename is its only
contribution.

**Two options — pick one, do not do both:**
- Add real `pro`, `proCont`, `onPro`, `proBorder` roles to `BeamPalette` and
  delete `SettingsPalette`. Better if "pro" is a genuine semantic role.
- Delete `SettingsPalette` and use `palette.secondary*` at the call sites.
  Better if "pro" is just a nickname.

Recommendation: the first. Premium surfaces are a real role and naming them
stops the next screen from inventing its own alias.

**Verify:** compile + suite; `ColorMigrationGuardTest` asserts on
`PaywallScreen.kt` using `palette.secondaryCont` — that assertion must be updated
if the role is renamed.

**Commit:** `Give premium surfaces a real palette role`

---

### Slice 12 — Decide the shape system

`MaterialTheme.shapes` is referenced 14 times; `RoundedCornerShape(...)` is
called 201 times. One of the two must go.

**Recommendation:** keep `BeamRadius` as the single source and delete
`BeamShapes`/the `Material3` shapes wiring. Compose call sites already read
`RoundedCornerShape(BeamRadius.lg)` fourteen-to-one over the Material path, and
that form is more explicit at the call site. Converting 201 call sites to
`MaterialTheme.shapes` would be a large, purely stylistic change.

Migrate the 14 `MaterialTheme.shapes` call sites to `BeamRadius`, then remove
`BeamShapes` from the theme.

**Verify:** compile + suite; screenshot any dialog or sheet that relied on the
Material default.

**Commit:** `Make BeamRadius the single corner-radius source`

---

## Sequencing summary

| Slice | Phase | Visual change | Depends on |
|---|---|---|---|
| 1 Extract `ReminderListRow` | A | no | — |
| 2 Dead detail components | A | no | — |
| 3 Dead home/list components | A | no | 1 |
| 4 Dead `core/ui` components | A | no | — |
| 5 Dead functions in live files | A | no | — |
| 6 Dead tokens | A | no | 2–5 |
| 7 Dead strings | A | no | 2–5 |
| 8 Section title token | B | no | 4 |
| 9 Settings to norm | B | **yes** | 8 |
| 10 Live headers to shared component | B | **yes** | 8, 9 |
| 11 `SettingsPalette` fold | C | no | 9 |
| 12 Shape system | C | minimal | — |

Slices 2, 4 and 5 are independent of each other and of 1 — they can land in any
order. 6 and 7 must come after all deletions, because deleting components frees
further tokens and strings.

## What this does not cover

- The Folder hub's private `FolderHubRhythm` token set. Folding it into `BeamUi`
  is worth doing but belongs with a Folder hub redesign, not this cleanup.
- The 368 raw `.dp` literals and 113 `Color(0x…)` literals outside the theme.
  Worth a guard test that caps the count and ratchets down, rather than a
  one-shot migration.
- Splitting the four oversized screens (2 903 / 2 557 / 2 360 / 1 806 lines).
  That is where the rot came from and it will recur, but it is a refactor with
  real regression risk and needs its own plan.
