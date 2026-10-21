# BeamDocs — Folders redesign + cross-screen consistency

**Status (docs audit 2026-10-21):** historical (revised 2026-08-10). Current
Foldery contract: `BeamDocs_Project_Memory.md` -> Foldery and Current Screens,
and `BeamDocs_UI_System.md`.

Revised 2026-08-10 after a code-assisted audit of the original draft. Changes
against that draft are marked **[REVISED]**, dropped items **[DROPPED]**, and
newly required work **[NEW]**.

## Summary

Keep the existing architecture and token system. Folders gets exactly
`Search + Filter`, grouped row surfaces, the section-header norm, better
contrast, and adaptive shortcuts. A final slice aligns Folders with Home,
Favorites and Settings and fixes contradictory Free/Pro copy.

Branch: `codex/folders-redesign`. The independent working-tree changes on
`codex/document-viewer-flow` stay untouched.

Every slice:

1. implementation,
2. targeted compile/test,
3. `git diff --check`,
4. scoped diff review,
5. commit of that slice's files only — stage and commit explicitly so unrelated
   working-tree changes are provably untouched:

   ```bash
   git add -- <slice paths>
   git diff --cached --check
   git commit --only -m "<message>" -- <slice paths>
   ```

   Never stage `.gitignore`, `.idea/`, `qa/`, or `.claude/`.
6. push to `origin/codex/folders-redesign`.

## Non-negotiable constraints found in the code

These outrank the visual goals. Any slice that violates one is wrong.

| Constraint | Where | Why |
| --- | --- | --- |
| One `LazyColumn` item per folder row | `FolderHubContent.kt:437` `folderRootListIndexForFolder` computes a flat index (`contentStartIndex` 2 or 3, plus 1 per group header) | Grouping rows into a single item breaks scroll-to-created-folder, `FolderHubSortTest:265-292`, virtualization, and the `itemsIndexed` keys that swipe reveal and selection depend on |
| `contentStartIndex` assumes the utility header item exists | same function | Any change to header visibility rules must thread a `hasUtilityHeader` flag through it |
| `app/` resources override `core/ui/` resources of the same name | `upgrade_to_pro_desc` exists in both | Editing only `core/ui` produces no visible change |
| Row state layers use `RectangleShape` | `FolderHubRow.kt:274-279` | Rounded group corners require per-row `clip`, or pressed/selected bleeds past the corner |

## Slice 0 — cross-screen navigation and Pro messaging **[REVISED: moved from last to first]**

Independent of the Folders work, cheap, and low risk. Doing it first de-risks the
string-merge trap before it can block the visual slices.

### Bottom-nav label

- Point `AppShellComponents.kt:468` at the existing `core.ui` `R.string.settings`
  instead of `R.string.bottom_nav_settings`. That key already exists in all eight
  locales (`values`, `de`, `es`, `fr`, `it`, `nl`, `pl`, `pt`), so screen and nav
  can no longer drift.
- Delete `bottom_nav_settings` from `app/res/values*/strings.xml` in every locale
  once it is unreferenced.
- Do not touch shell geometry, selected state, or the Scan action.

### Free/Pro copy

Current copy is self-contradictory: Settings implies Pro unlocks multi-page
scanning and Smart Organization, while the paywall states Free includes every
feature, OCR and Smart Organization. Product source of truth: **Free = all
features up to 60 saved documents; Pro = unlimited documents.**

- Rewrite `upgrade_to_pro_desc` to the unlimited-documents message.
- **[NEW]** The key is defined in **both** `core/ui/res/values*/strings.xml` and
  `app/res/values*/strings.xml`. The `app` value wins at resource merge even
  though `SettingsSharedComponents.kt:124` reads `core.ui.R`. **Decision:
  `core/ui` is canonical.** Therefore:
  1. write the new copy in `core/ui/res/values*/strings.xml` (all eight locales),
  2. delete the `upgrade_to_pro_desc` duplicates from `app/res/values*/strings.xml`,
  3. verify with `mergeDebugResources` and by opening the Settings screen — not
     by reading `core/ui` alone.
- Keep Smart Organization and OCR described as Free features.
- Do not touch `ProAccessManager`, entitlements, billing logic, or limits.
- Do not delete strings that are still referenced.

### Not a defect

`folders_organize_screen_title` reads "Organize" (en), "Organizuj" (pl) and
"Ordner" (de). The DE wording is a deliberate localization choice recorded in
`BeamDocs_UI_System.md` — leave all three as they are.

### Verify

- Free user and Pro user both see copy consistent with real entitlements.
- Pro user sees no repeated upsell.

```text
chore(ui): align cross-screen navigation and pro messaging
```

## Slice 1 — action-driven TopActionPill

- Introduce a `TopActionPillAction` model.
- Replace `showImport`, `importPdfEnabled` and the empty callbacks with an action
  list.
- Resulting per-screen configuration:
  - Home: `Import + Search`,
  - Favorites: `Search`,
  - Folders: `Search` now, `Search + Filter` after Slice 2,
  - Settings: no local action pill.
- **[NEW]** This **removes the PDF import entry point from Folders**
  (`DocumentsScreen.kt:1056` currently passes `showImport = true`). That is the
  intended outcome — Folders stays the quieter screen — but it also makes
  `importPdfEnabled` / `onImportPdfClick` dead through
  `FoldersRootTopBar` → `FoldersSummaryTopBarContent`. Remove the whole
  parameter chain, not just the pill parameters. Import remains reachable from
  Home.
- Keep 48dp targets, TalkBack behavior, and the disabled import state.
- **[NEW, moved up from Slice 4]** Fix the duplicated `contentDescription` in
  `FolderHubToolButton` (`FolderHubHeaders.kt:131` on the outer `Box` and
  `:140` on the inner `Surface`). It causes a double TalkBack announcement, and
  this file is already being edited here.
- Remove dead parameters, empty callbacks, unused imports.

```text
refactor(folders): make top action pill action-driven
```

## Slice 2 — Search + Filter in Folders

- Extract the filter sheet from `FolderHubFilterButton` into a stateless
  `FolderHubFilterSheet(...)`; hoist its `showSheet` state to the screen owner.
  Keep the sheet rows (`FolderHubSheetSortRow`, `FolderHubSheetFilterRow`,
  section titles, `labelRes()` mappings) — only the trigger button goes away.
- Put the filter trigger in the shared top pill next to search.
- Move sort and filter state to the screen owner.
- Show the Sage active dot when a sort other than the default or any show-filter
  is active.
- **[REVISED] Visibility rules.** The draft conflated two controls: search lives
  in the **top bar pill**, the filter lives in the **utility header**, which is
  already gated by `shouldShowFolderRootUtilityHeader` (`FolderHubSort.kt:118`).
  After merging them, the single rule is:
  - hide the **filter action** in the empty root (no custom folders) and while
    inline search is active — the same predicate the utility header uses today;
  - keep the **search action** visible whenever the top bar is visible;
  - the pill itself only disappears when it would have no actions left.
- **[NEW]** If the utility-header item can now be absent in a state where it was
  previously present, add a `hasUtilityHeader: Boolean` parameter to
  `folderRootListIndexForFolder` and cover it with a test. Today the off-by-one
  is masked because creating a folder makes `customFolderCount > 0`, which brings
  the header back; do not rely on that accident.
- Keep filter reset working from the bottom sheet.
- Remove the old filter button from the section header.

```text
refactor(folders): move folder filter into top utility pill
```

## Slice 3 — hierarchy and grouped surfaces

### Header norm

- `Twoje foldery` becomes a real section header: use the existing
  `BeamSectionHeader` (`BeamType.sectionHeader`, 20sp/600, `primary`), matching
  `Ostatnie dokumenty` on Home (`home/RecentDocumentsSection.kt:48`). Folders
  currently draws `BeamType.cardTitle` in `onSurface`
  (`FolderHubHeaders.kt:69-77`) and is the last norm outlier.
- Keep `heading()` semantics and the 48dp targets of the adjacent `+` and filter
  controls.
- `Przypięte` / `Pozostałe` already use `BeamSubsectionHeader` — **no change**.
- **[DROPPED]** "Make `+` neutral, drop the aggressive `primaryContainer`". The
  button is already `palette.surface` + `borderSoft` + `textSub`
  (`FolderHubHeaders.kt:144-147`). Nothing to do.

### Group surfaces **[REVISED — this is the risky part]**

Do **not** wrap a group in `Surface { Column { rows } }`. That collapses each
group into one `LazyColumn` item and breaks the index contract above.

Instead, draw the group surface **per row**, keyed by the row's position within
its group:

- add a `FolderGroupPosition` (`SINGLE`, `FIRST`, `MIDDLE`, `LAST`) derived where
  `folderRows` already knows `index` and `items.lastIndex`;
- a `Modifier.folderGroupSurface(position)` applies background, the per-position
  shape, and the hairline border segments (top edge on `FIRST`, bottom on `LAST`,
  sides always);
- **`Modifier.clip(shape)` per row is mandatory** — the pressed/selected state
  layer uses `RectangleShape` (`FolderHubRow.kt:274-279`) and will otherwise
  bleed past the rounded corners of the first and last row;
- the divider stays as-is and is still suppressed after the last row of a group.

**[REVISED] Colors.** Per the token system, `surfaceLow` is the subtle-group and
muted-control surface, while `surfaceHigh` is reserved for nav, sheets and more
strongly elevated surfaces. Folder groups are a quiet grouping, so:

- light: `surfaceLow` + subtle `borderSoft` outline,
- dark: tonal contrast via `surfaceLow`, no heavy border, no shadow.

Do not copy the `TopActionPill` pair (`surfaceMuted` / `surfaceHigh`) — that
control is deliberately more prominent. Only escalate to `surfaceHigh` if a QA
screenshot shows `surfaceLow` reads too weakly against the mockup, and record the
reason if so.

No new color tokens.

- Rows stay transparent inside the group; separators unchanged.
- Do not change swipe-reveal behavior or the folder menu.
- **[REVISED] Header parameters.** Remove only `sort`, `showFilters`,
  `onSortChange` and `onShowFilterChange` from `FolderHubLibraryHeader` — those
  move to the top pill. **Keep `activeFilterCount` and `onResetFilters`**; the
  visible reset affordance stays (see Slice 6).

### Must still pass after this slice

`FolderHubSortTest` (including `folderRootListIndexForFolder` cases 265-292) and
the create-folder-from-search scroll path (`FolderHubContent.kt:229-258`).

```text
style(folders): apply mockup section hierarchy
```

## Slice 4 — contrast, icons and accessibility

- **[REVISED, source located]** `Pusty` and the document counters are dimmed by
  `folderMetaColor = onSurfaceVariant.copy(alpha = if (documentCount > 0) 0.88f
  else 0.70f)` (`FolderHubRow.kt:322-324`). Alpha over `onSurfaceVariant` falls
  below 4.5:1 in dark mode. Drop the alpha modulation entirely and keep the two
  states distinct through tokens instead:
  - document count → `palette.textSub`,
  - `Pusty` → `palette.textTertiary`.

  Empty folders stay visually quieter than populated ones, but both meet
  contrast.
- Stop dimming empty-folder icons; keep folders visually neutral, with no
  Smart/PRO color identity.
- Verify `mergeDescendants` and kebab reachability under TalkBack.
- **[REVISED]** `CustomAccessibilityAction("Opcje folderu")` is **conditional,
  not planned work**. The kebab is an `IconButton` with its own semantics node,
  so the row's `mergeDescendants = true` does not absorb it and it should already
  be focusable. Adding the action on top would produce a double announcement.
  Test with TalkBack first; add the action only if the kebab proves unreachable.
  If added, do not expose it in selection mode or while the swipe reveal is open.
- Keep the real 48dp click target.

```text
fix(folders): harden folder row contrast and accessibility
```

## Slice 5 — adaptive chips and geometry tokens

- Move the shortcut chips into `FlowRow`, max two per line, text allowed to wrap.
- **[REVISED] Width rule.** Do not apply `weight(1f)` unconditionally — it
  stretches a lone chip across the full width and destroys its slim character.
  - two chips in a line → equal split is allowed,
  - a single chip → width follows its content,
  - in every case the label must never be truncated; wrapping to a second line is
    the correct overflow behavior.
- **[NEW]** Remove the contradictory `Modifier.widthIn(max = 168.dp)` on the chip
  label (`FolderHubShortcutRow.kt:105`) inside a pill already capped at 172dp; it
  fights `FlowRow` + `weight`.
- Add a named token for the folder icon container size and use it for the icon
  and the divider inset (currently the raw `36.dp` in `FolderHubRow.kt:112`).
- Do not remove `folderRootListIndexForFolder` — it has live use and tests.

Mandatory verification: 320dp and 360dp, PL and DE, font scale 100/150/200%, no
clipping, no overlap, no lost touch targets.

```text
fix(folders): make shortcuts adaptive
```

## Slice 6 — final Folders cleanup

Verify with `rg` before deleting, then remove:

- old `TopActionPill` parameters,
- the `FolderHubFilterButton` **trigger** (the sheet content stays),
- unused filter callbacks,
- duplicated sort/filter state,
- unused imports and composables,
- dead strings and test helpers.

Do not remove still-used elements: `showSortDialog`, document/reminder/search
callbacks, `folderRootListIndexForFolder`.

**[REVISED] Keep the visible filter reset.** The draft moved reset into the sheet
only, leaving a 6dp dot as the sole indication that the list is filtered. Keep
the header status + reset affordance (`FolderHubHeaders.kt:78-96`) **and** the
dot on the pill. Consistent with Slice 3: `activeFilterCount` and
`onResetFilters` survive on `FolderHubLibraryHeader`; only the four sort/filter
parameters are removed.

Add or update tests:

- top pill visibility per screen and per state,
- filter active dot,
- empty root,
- search mode,
- filter reset,
- scroll-index stability, including the new `hasUtilityHeader` case.

```text
chore(folders): remove dead folder hub paths
```

## Final verification

```text
:app:compileDebugKotlin
:feature:document:testDebugUnitTest
:app:testDebugUnitTest
git diff --check
```

Use the absolute `gradlew.bat` path on Windows.

Also:

- screenshots of Home, Folders, Favorites and Settings,
- light and dark mode,
- PL/DE,
- 360dp,
- font scale 100/150/200%,
- TalkBack smoke test,
- confirm the independent working-tree files did not change,
- confirm Pro users see no repeated upsell,
- confirm Free/Pro text matches real entitlements.

**[REVISED] Guard tests and the working tree.** Guard tests walk the repository
root, so untracked `qa/` artifacts and `.claude/worktrees` copies make them fail
for reasons unrelated to this work. That is a test-scoping problem, not a reason
to clean the tree — the repo intentionally carries independent `.idea/`, `qa/`
and `.claude/` changes.

- Do not delete or move any independent file to make a test pass.
- Run scoped tests (`:feature:document:testDebugUnitTest`, the Folder Hub tests)
  in the current repo.
- Run root-scanning guard tests either in a clean temporary checkout, or with
  `qa/` and `.claude/worktrees` excluded from the scan.
- A guard failure caused only by those paths is not a defect in this branch.

### Still missing for sign-off

- Favorites in light mode,
- Settings in dark mode.

Neither blocks implementation; both are needed before accepting Slice 0's
cross-screen comparison.
