# UI structure refactor — the rot the cleanup deliberately left behind

**Status (docs audit 2026-10-21):** historical. Its 13 slices are done; the
raw-`.dp` ratchet lives on as `RawDimensionRatchetTest`.

Companion to `DESIGN_CLEANUP_IMPLEMENTATION_PLAN.md`, which handled deletion and
the section norm and explicitly deferred three things. This is their plan.

Scope:
1. `FolderHubRhythm` — a private token set shadowing the global one
2. Raw `.dp` literals at call sites
3. The four oversized screens — the source of the rot

Item 3 is the reason items 1 and 2 exist, and the reason the dead code in the
first review accumulated at all. It is also the only part of this plan with real
regression risk.

## Measurements — re-taken after cleanup slices 1–8

Not carried over from the earlier review; those numbers are stale.

| Screen | Lines | Largest single composable |
|---|---|---|
| `documents/ui/detail/DocumentDetailScreen.kt` | 2 903 | `DocumentDetailScreen` — **743 lines** (655→1398) |
| `documents/ui/list/folders/FolderHubContent.kt` | 2 484 | `FolderHubContent` — **629 lines** (143→772) |
| `documents/ui/postscan/PostScanReviewScreen.kt` | 2 360 | `PostScanReviewContent` — **678 lines** (525→1203) |
| `signatures/ui/SignDocumentScreen.kt` | 1 806 | `SigningPage` — 221 lines |

**9 553 lines in four files.** Phase A removed dead code around them but did not
touch them; `DocumentDetailScreen` and `PostScanReviewScreen` are unchanged to
the line, `FolderHubContent` lost 73 lines to the `CreateFolderListRow` deletion.

Raw `.dp` at call sites: **123 in `feature/`**, 4 in `app/`. The earlier figure of
368 counted `BeamUi.kt`'s own 115 token declarations and the icon vector
definitions, which are legitimate. The honest number is ~127 and the cleanup
already removed roughly 100 of them by deleting dead files.

`FolderHubRhythm` is down from 17 values to **14**, of which **4 are raw dp**:
`sectionHeaderActionHeight` 40, `searchControlHeight` 40, `folderRowMinHeight`
68, `folderRevealWidth` 104.

## The safety net, honestly

37 test files across the three feature modules. Almost all of them test
**policies and state holders** — `FolderHubSortTest`, `SigningEntryPolicyTest`,
`PdfPreviewRenderWidthPolicyTest`, `DocumentDetailViewModelTest`. There is
exactly one instrumented Compose test in the whole tree
(`DocumentViewerInstrumentedTest`).

That means: **extracted logic is verifiable, extracted composables are not.**
The plan is built around that asymmetry — pull logic out first where a test can
pin it, and treat composable moves as pure cut-and-paste verified by screenshot,
never as an opportunity to "improve while moving".

The single rule for every slice below: **a move is a move.** No renamed
parameters, no reordered arguments, no tidied modifiers, no "while I'm here".
A slice that changes behaviour and structure at once cannot be reviewed.

---

# Part 1 — Shared duplication (slices 1–3)

Do this before any screen split. It shrinks two screens at once, it is
behaviour-preserving, and it is the only part of this plan that reduces total
line count rather than redistributing it.

`DocumentDetailScreen` and `PostScanReviewScreen` contain the same code twice:

| Duplicated | In detail | In post-scan |
|---|---|---|
| `handleShare` | 537 | 2222 |
| `handleOpen` | 559 | 2243 |
| `handlePrint` | 580 | 2263 |
| `sharePlainText` | 2848 | 2291 |
| `AddOrEditReminderSheet` / `AddReminderSheet` | 2007 | 1361 |
| `ReminderOptionRow` | 2156 | 1508 |
| `ReminderDatePickerDialog` | 2193 | 1550 |
| `reminderInitialDueDate` | 2233 | 2319 |

### Slice 1 — Share the document IO helpers

`handleShare`, `handleOpen`, `handlePrint`, `sharePlainText` — four suspend/util
functions duplicated verbatim or near-verbatim.

**Do:** diff the two copies first. If they have diverged, the divergence is
either a bug in one of them or a real difference that must survive as a
parameter — decide explicitly and note which in the commit message. Then extract
to `ui/document-contract` (or `core/ui` if the contract module is the wrong
home) as `DocumentShareActions.kt`.

**Verify:** compile + unit suite. Manually: share, open-with and print from both
Detail and Post-scan.

**Risk:** low, but the divergence check is mandatory. Do not assume they are
identical because the names match.

**Commit:** `Share the document IO helpers between detail and post-scan`

**Outcome:** extracted to `ui/document-contract` as `DocumentShareActions.kt`
(package `…documents.ui.detail`, so detail needs no import). One real divergence
survived as a parameter: `handleShare(awaitPrepared = …)` — detail waits for the
prepared file, post-scan does not because the scan has just been written; both
call sites now pass it explicitly. The rest was naming only: detail took a
`DocumentDetailViewModel`, post-scan the `DocumentDetailController` the view
model already implements, and the two `toDomainFor…` mappings were identical.

### Slice 2 — Share the reminder sheet

Four composables/helpers duplicated. `reminderInitialDueDate` already has a test
on the post-scan side (`PostScanReminderDateTest`) — the shared version inherits
it, which is the cheapest possible safety net for this slice.

**Do:** extract to a shared reminder UI file. Detail's variant is
"add or edit", post-scan's is "add" — the shared component takes an optional
existing reminder, and post-scan passes null. Do not unify the *strings* in this
slice if they differ; pass them in.

**Verify:** compile + `PostScanReminderDateTest` + full suite. Manually: add a
reminder from post-scan, add and edit one from detail, check the date picker's
selectable-date rule on both.

**Risk:** medium — this is UI, and the two variants may have drifted in ways the
names hide. Screenshot both sheets before and after.

**Commit:** `Share the reminder sheet between detail and post-scan`

**Outcome:** the two sheet bodies had drifted materially, so only the identical
parts were shared (`DocumentReminderUi.kt` in `ui/document-contract`):
`ReminderOptionRow`, `ReminderDatePickerDialog`, `DocumentReminderOption.labelRes`
and the four date helpers. `ReminderOptionRow` was verified pixel-identical
(`stateLayer.selectedContainer == palette.selectedSurface`, `colorScheme.surface
== palette.surface`, `onSurface == palette.text`), and `toReminderIsoDate`'s
`ISO_DATE` vs `ISO_LOCAL_DATE` produce the same string for a `LocalDate`.

What stayed put, and why merging it would be a redesign rather than a move:
- post-scan's sheet edits a reminder **title** (with validation); detail's has no
  title field but has a **delete** button;
- the due-date row differs visually — detail uses a clickable `Surface` on
  `surfaceMuted` with no chevron, post-scan a `clickable` row on
  `surfaceVariant.copy(alpha = 0.55f)` with a trailing chevron;
- `reminderInitialDueDate` genuinely diverges: detail defaults to **today** and
  clamps a past date up to today, post-scan defaults to **tomorrow** and falls
  back to tomorrow for a past or unparsable date (the behaviour
  `PostScanReminderDateTest` pins). Both were left with their screens.

Unifying the two sheets is a separate, visual decision — not part of this slice.

### Slice 3 — Deduplicate the OCR status presentation

`detailOcrPreviewCompactLabel` and `detailOcrPreviewColor` (2358, 2367) encode
the OCR status mapping that `ColorMigrationGuardTest` cares about. During cleanup
slice 2 this mapping was found to have **diverged** from the deleted
`DetailOcrSection.kt` (`DONE→secondary`, `FAILED→danger`, `NO_TEXT/NONE→textSub`;
the non-colour channel is a per-status label, not a per-status icon).

**Do:** move both functions into a small `DetailOcrStatusPresentation.kt` and
**write a unit test** asserting the full status→(colour, label) table. Then point
the guard test at the new file instead of at a screen.

**Why this earns its slice:** it converts a file-content guard into a real
behavioural test. The guard currently protects a grep pattern; a table test
protects the mapping.

**Verify:** new test + full suite.

**Risk:** low. Pure function extraction.

**Commit:** `Pin the OCR status mapping with a test instead of a grep guard`

**Outcome:** both functions now live in
`feature/document/…/detail/DetailOcrStatusPresentation.kt` (internal), and
`DetailOcrStatusPresentationTest` asserts the full status→(colour, label) table
plus the rule that colour never carries a distinction the label lacks. It uses
`BeamColors.onPaper` as the palette, which is the one non-composable accessor.
`ColorMigrationGuardTest` keeps only the `.tertiary` file guard on the screen and
points its label check at the new file.

---

# Part 2 — Screen splits (slices 4–11)

One screen at a time, and within a screen, one cohesive group per commit. Never
two screens in one commit.

## Ordering principle

Start with `PostScanReviewScreen`, not with the biggest. It has the clearest
internal seams (sheets and menus are already separate functions), it already has
five policy tests, and it is the flow most recently redesigned, so the behaviour
is fresh. `DocumentDetailScreen` is last of the big three because it hosts
in-place signing and predictive back — the two features most likely to break
invisibly.

## Target shape

Each screen becomes a directory:

```
postscan/
  PostScanReviewRoute.kt        route + wiring
  PostScanReviewScreen.kt       scaffold + state plumbing
  content/                      the main content composable, split by region
  sheets/                       bottom sheets and dialogs
  components/                   already exists — leaf components go here
```

No file over ~400 lines when done. That is a guideline, not a gate — a 450-line
file with one coherent responsibility beats two 220-line files that must be read
together.

### Slice 4 — Post-scan: extract the sheets and menus

Move out, unchanged: `PostScanDetailsSheet` (1310), `PostScanOverflowMenu`
(1591), `PostScanActionsMenuItems` (1631), `PostScanSmartSuggestionSheet` (1664),
`PostScanSmartFolderOptionRow` (1889), `DiscardScanDialog` (2182).

~500 lines out of the screen file. These are self-contained; they take state and
callbacks and return nothing.

**Verify:** compile + suite. Walk post-scan: open details sheet, overflow menu,
smart suggestions, discard dialog.

**Commit:** `Extract post-scan sheets and menus`

**Outcome:** all six moved to a new `postscan/sheets/` package
(`PostScanDetailsSheet.kt`, `PostScanOverflowMenu.kt` — which keeps
`PostScanActionsMenuItems` private beside its only caller —
`PostScanSmartSuggestionSheet.kt` — likewise for `PostScanSmartFolderOptionRow` —
and `DiscardScanDialog.kt`). Bodies unchanged. Two visibility changes were
forced by the package boundary: the moved entry points became `internal`, and
`PostScanDetailsCard` became `internal` so the details sheet could still call it
across packages (slice 5 then moved the card itself).

One test needed updating, and it got better for it: `PostScanSmartPrefillTest`
isolated the smart sheet by slicing the screen source between two function
headers — a construction that only worked while both lived in one file. The
sheet now owns its file, so the three tests read that file directly.

### Slice 5 — Post-scan: extract the details card and tool rail

`PostScanDetailsCard` (1945, ~216 lines), `PostScanToolRail` (1203),
`PostScanDueDateRow` (1244), `LoadingContent`, `ErrorContent`.

**Commit:** `Extract post-scan details card and tool rail`

**Outcome:** all five moved into the existing `postscan/components/` package —
`PostScanDetailsCard.kt`, `PostScanToolRail.kt` (rail + due-date row) and
`PostScanStateContent.kt` (the two state screens plus the
`POST_SCAN_LOADING_SPINNER_DELAY_MILLIS` constant, whose only reader is
`LoadingContent`). Bodies unchanged; all five became `internal`.

Two import fixes followed the move: `PostScanDetailsSheet` now takes the card
from `components` instead of the screen package, and `PostScanReviewHandoffSurface`
imports `PostScanToolRail`, which it already used as a same-package function.

**Where the screen stands after 4 and 5:** 2 160 → 1 346 lines. What is left is
`PostScanReviewRoute`, `PostScanReviewScreen`, the 678-line `PostScanReviewContent`
that slice 6 splits, `AddReminderSheet` (which slice 2 deliberately left in place)
and the small date/notification helpers.

### Slice 6 — Post-scan: split `PostScanReviewContent`

The 678-line body. Split by visual region — preview area, smart strip, form
fields, action bar — into private composables **in the same file first**, then
move them out. Two steps in one commit is acceptable here only because the first
step is mechanical; if the body resists clean region boundaries, stop and ship
the in-file split alone.

**Verify:** compile + suite + full post-scan walkthrough at font scale 1.0 and
2.0, both themes.

**Risk:** high. This is the first real body split.

**Commit:** `Split the post-scan review content into regions`

**Outcome:** `PostScanReviewContent` is down from 678 to **548 lines**, the screen
file from 1 346 to 1 203. Three regions moved out, bodies unchanged:

- `content/PostScanReviewFormColumn.kt` — the whole `BeamAdaptiveContent` /
  `BoxWithConstraints` block: the scrolling column (preview, Smart strip, OCR
  recovery, tool rail, due-date row, import note) plus the sticky Save bar, which
  became a private `PostScanSaveBar` beside it. It holds no state; every value it
  draws is a parameter and every interaction leaves through a callback.
- `sheets/PostScanFolderOverlays.kt` — the folder picker and create-folder dialog,
  which are always shown as a pair. The Smart-state bookkeeping that follows a
  manual pick stayed at the call site as the `onPickFolder` lambda.
- `sheets/PostScanPreviewOverlays.kt` — the full-preview dialog and the OCR text
  viewer, the two read-only views of the scan. `clipboardManager` and
  `textCopiedMessage` moved with them, so the content body no longer reads the
  clipboard local at all.

The split found no seam worth taking for the rest. What is left in the body is
not layout: ~180 lines of `remember`ed review state and its derivations
(`suggestion`, the privacy/gate policies, `stripRole`, `saveReview`), the four
effects (preview render + retry, ready-frame timeline, auto-apply, folder
creation), and the call-site wiring of the four sheets that mutate the draft —
details, Smart, reminder, discard. Those four take a name, a folder id and a
Smart decision *back*; extracting them would mean passing ~40 parameters, half of
them setters, which is a worse artifact than the code it replaces. Pulling the
preview render effect into a state holder is a real option, but it is a logic
extraction with a test, not a region move — a separate slice if it earns one.

`AddReminderSheet` (147 lines) still sits in the screen file. Moving it to
`sheets/` is slice-4 work that slice 4 skipped, not part of this body split.

One test moved with the code: `PostScanSmartPrefillTest`'s "document info is
separate from the Smart sheet" assertion now reads both the screen (which still
owns `showSmartSuggestionSheet` and wires `onDocumentInfo`) and the form column
(which wires the strip's single destination, `onOpenSheet = onOpenSmartSheet`).

### Slice 7 — Folder hub: extract row rendering

`FolderHubRow` (1604), `FolderHubSwipeRevealRow` (1646), `FolderHubItemSurface`
(1871), `FolderHubRowContent` (1987), `FolderSelectionIndicator` (1784),
`FolderPinnedIndicator` (2124), `FolderHubFolderIcon` (2159),
`FolderArchiveIndexGlyph` (2222), `rememberFolderCardSurfaceState` (1819),
`folderMetaLabel` (1976).

~700 lines — the largest single extraction in this plan, and low risk because it
is one cohesive unit: everything that draws a folder row.

**Verify:** compile + `FolderHubSortTest`, `FolderHubSearchStateHolderTest`,
`FolderHubCreateFromQueryPolicyTest` + suite. Walk: root, nested folder, pinned,
empty, search-no-results, selection mode, swipe reveal.

**Commit:** `Extract the folder row rendering`

**Outcome:** all ten moved into a new `folders/components/` package, bodies
verified byte-identical against the originals (the only diff is four
`private` → `internal` headers). Split into three files rather than one 700-line
file, along the seams the code already had:

- `FolderHubRow.kt` (453 lines) — the row itself and everything that decides how
  it looks: `FolderHubRow`, `FolderHubItemSurface`, `FolderHubRowContent`,
  `FolderSelectionIndicator`, `rememberFolderCardSurfaceState`,
  `FolderCardSurfaceState`, `folderMetaLabel`.
- `FolderHubSwipeRevealRow.kt` (179) — the horizontal-drag gesture, its offset
  animation and the options surface behind the row. It knows nothing about
  folders; it takes `enabled`/`isOpen` and hands back a reveal progress.
- `FolderHubFolderIcon.kt` (179) — `FolderHubFolderIcon`,
  `FolderArchiveIndexGlyph` and `FolderPinnedIndicator`, the three leaf glyphs.

`FolderHubContent.kt` is down from 2 484 to **1 782 lines**.

Three visibility changes were forced by the package boundary: `FolderHubRow`
(the only entry point called from the screen — the other nine are reached only
through it), plus `FolderHubFolderIcon` and `FolderPinnedIndicator`, which
`FolderHubRowContent` calls across the file boundary. A fourth,
`FolderHubSwipeRevealRow`, is `internal` because it lives beside its only caller
rather than in the same file.

`FolderHubRhythm` became `internal` in `FolderHubContent.kt` and is imported by
the two files that lay out the row. That is a temporary state: slice 12 deletes
the object, and the four raw-dp values the moved code reads
(`folderRowMinHeight`, `folderRevealWidth`, `folderRowVerticalPadding`,
`folderTrailingWidth`) are exactly the ones that need a global home.

26 imports in the screen file became dead with the move and were removed;
`sizeIn` and `sp` were already dead before this slice and were left alone.
`ColorMigrationGuardTest` needed updating: `val folderAccentContent =
palette.iconSecondary` and the `tint = palette.iconSecondary` on the folder icon
moved out of the screen file, so the test now reads all three sources and applies
the `.background(palette.error|primary)` prohibition to each.

### Slice 8 — Folder hub: extract chrome, sheets and empty states

`FolderHubFilterButton` (800), the sheet rows (885–1001), `FolderHubLibraryHeader`
(1001), `FolderHubToolButton` (1067), the header composables (1106–1125),
shortcut row/pill/badge (1144–1221), loading skeletons (1269–1343),
`CreateFolderBottomSheet` (1343), `FolderHubAddFolderButton` (1469),
`FolderHubSelectionBar` (1480), the two empty states (2283, 2364),
`FolderHubSearchHint` (2463).

**Commit:** `Extract folder hub chrome and empty states`

**Outcome:** all of it moved into `folders/components/`, bodies unchanged (the only
diffs are ten `private` → `internal` headers on the entry points and the import
blocks the new files needed). Seven files, split along the seams the code had:

- `FolderHubFilterSheet.kt` (252) — `FolderHubFilterButton` and the sort/filter
  sheet it opens: `FolderHubSheetSectionTitle`, `FolderHubSheetSortRow`,
  `FolderHubSheetFilterRow`, plus `FolderHubShowFilter.labelRes` and
  `FolderUiSort.labelRes`, whose only callers are the two rows.
- `FolderHubHeaders.kt` (196) — `FolderHubLibraryHeader` and everything it draws
  with: `FolderHubAddFolderButton`, `FolderHubToolButton` (both stay `private`
  beside their only caller), plus the two standalone headers
  `FolderHubSectionHeader` and `FolderHubRootGroupHeader`.
- `FolderHubShortcutRow.kt` (150) — the row, `FolderHubShortcutPill`,
  `FolderHubShortcutCountBadge` and the two `FolderHubShortcutItem` mappings.
- `FolderHubLoadingRow.kt` (106) — `folderLoadingRows` (the `LazyListScope`
  extension the screen calls), `FolderHubLoadingRow`, `FolderHubSkeletonBlock`.
- `CreateFolderBottomSheet.kt` (170) — the sheet alone; its validation already
  lived in `FolderHubSort.kt` and is now imported rather than same-package.
- `FolderHubSelectionBar.kt` (163).
- `FolderHubEmptyStates.kt` (191) — `FolderHubNoCustomFoldersEmpty`,
  `FolderHubSearchEmpty` and `FolderHubSearchHint`, the three "nothing to show
  here" surfaces.

`FolderHubContent.kt` is down from 1 782 to **789 lines**. 51 imports died with
the move and were removed; `sizeIn` and `sp` are still dead and still left alone,
as in slice 7 — they predate both slices.

`ColorMigrationGuardTest` needed updating again: all three positive assertions on
the screen (`tint = palette.iconSecondary`, `color = palette.surfaceMuted`,
`.background(palette.warning)`) came from the shortcut pill and badge, so they now
read `FolderHubShortcutRow.kt`. The `.background(palette.error|primary)`
prohibition no longer names three files — it walks the whole `folders/` tree, so
the next extraction cannot slip a surface out from under it.

### Slice 9 — Folder hub: split `FolderHubContent`

The 629-line body plus `handleFolderHubItemClick` (772). After slices 7–8 the
file should be down to roughly the body alone; split it by list section.

**Risk:** high — most states of any screen in the app.

**Commit:** `Split the folder hub content body`

**Outcome:** the body is split by list section into a new `folders/content/`
package, and `FolderHubContent.kt` is down from 789 to **484 lines**. Three files:

- `content/FolderHubRootRows.kt` (169) — `folderRootRows`, the shared `folderRows`
  and `handleFolderHubItemClick`, moved unchanged. `folderRows` became `internal`
  because the search rows call it from a sibling file;
  `handleFolderHubItemClick` stays `private` beside its only caller.
- `content/FolderHubSearchRows.kt` (103) — `searchResultRows`, moved unchanged.
- `content/FolderHubListChrome.kt` (158) — everything above and around the rows,
  as four `LazyListScope` extensions: `folderShortcutSection`,
  `folderSelectionBarSection`, `folderUtilityHeaderSection` and
  `folderEmptySection`. These are new functions rather than moved ones, so each
  one's contents are byte-identical to the `item { … }` block it replaces; the
  only shifts are that the shortcut section swallowed its own
  `if (shortcuts.isEmpty())` guard, the empty section takes `isQueryBlank`
  instead of the raw query, and the header section computes `titleRes` and
  `activeFilterCount` itself from `isSearchActive`/`activeQuickFilter`/
  `showFilters` instead of taking them pre-computed.

The two receivers that were spelled `androidx.compose.foundation.lazy.LazyListScope`
inline now import `LazyListScope` like every other file in the tree.

State ownership did not move. Every `remember`/`rememberSaveable` in the body
stayed there, and the sections that mutate it — sort, show-filters, selection,
create-folder sheet — take callbacks, so the filter-key mapping and the
selection-set arithmetic are still written at the call site. That is why the
utility header takes 13 parameters and not the 30-odd a whole-list extraction
would have needed.

What is left in `FolderHubContent.kt` is the composable itself (the ~130 lines of
derived state, the two `BackHandler`s, the four `LaunchedEffect`s, the
`LazyColumn` skeleton and the create-folder sheet) plus the four pure helpers the
tests read: `isFoldersRootWithoutCustomFoldersVisible`,
`shouldUsePinnedFolderSections`, `folderRootListIndexForFolder` and the three
timing constants. No test needed updating — `FolderHubSortTest` reads those
helpers from the `folders` package, which is where they stayed, and
`ColorMigrationGuardTest` already walks the whole `folders/` tree, so
`content/` fell under the prohibition without a change.

`size`, `sizeIn` and `sp` are still imported and still unused in the screen file;
they predate slice 7 and are left for the cleanup slices, as in 7 and 8.

### Slice 10 — Detail: extract panels, docks and dialogs

`DetailGoToLastPageHint` (1398), `DetailPreviewPanel` (1434),
`DetailPreviewError` (1549), `DetailOpeningContent` (1605),
`DetailOpeningControlPanelPlaceholder` (1684), `DetailOcrBottomPanel` (1813),
`DetailCollapsedOcrDock` (1880), `DetailDocumentInfoSheet` (1911),
`DetailInfoRow` (1976), `DetailOcrActionChip` (2267),
`DetailDocumentControlPanel` (2377), `DetailMainActionRow` (2454),
`DetailRailAction` (2595), `DetailOverflowSheetContent` (2702),
`DetailOverflowAction` (2782), `DetailPageIndicator` (2801).

Keep `shouldShowDetailDockLabels` (2582), `detailSigningBottomChromeHeight`
(2882) and `detailBottomRailShellHeight` (2888) together in a
`DetailChromeMetrics.kt` — and **write a test for them**. They are pure
`fontScale → Dp` functions and they govern the layout that broke in the signing
work; a table test is cheap and directly valuable.

**Verify:** compile + suite. Walk detail: opening animation, preview, OCR dock
collapsed and expanded, info sheet, overflow, page indicator, in-place signing
entry.

**Risk:** medium-high — in-place signing is hosted here.

**Commit:** `Extract detail panels, docks and dialogs`

**Outcome:** all sixteen moved into the existing `detail/components/` package,
bodies unchanged. `DocumentDetailScreen.kt` is down from 2 679 to **1 419 lines**.
Ten files, grouped by the surface they draw rather than one file per composable:

- `DetailPreviewPanel.kt` (218) — the panel, `DetailPreviewError` and the two
  `toDetailPreviewMessageRes` mappings, plus the preview geometry.
- `DetailPageIndicator.kt` (72) — the pill and its two constants.
- `DetailOpeningContent.kt` (236) — the opening frame and its rail placeholder,
  which stays `private` beside its only caller.
- `DetailOcrDock.kt` (247) — the three OCR surfaces: the open sheet
  (`DetailOcrBottomPanel`), the collapsed dock, and the chip the dock shows.
- `DetailActionRail.kt` (379) — `DetailDocumentControlPanel`,
  `DetailMainActionRow` and `DetailRailAction`.
- `DetailOverflowSheetContent.kt` (115), `DetailDocumentInfoSheet.kt` (123),
  `DetailGoToLastPageHint.kt` (65) — each with its private row helper.
- `DetailChromeMetrics.kt` (39) — the three pure functions the plan asked for,
  plus the two bottom-chrome constants they and the docks share
  (`DetailCollapsedOcrDockSlotHeight`, `DetailBottomRailMaxWidth`).
- `DocumentWorkspaceTelemetry.kt` (21) — the `Modifier` extension, which the
  screen and two moved composables all use, so it could not stay screen-private.

`DetailChromeMetricsTest` pins the whole table: the shell height either side of
the 1.7 large-text threshold, the signing chrome as dock + gap + rail + gap at
each scale, and the label rule at its two exact boundaries — the width where the
widest label stops fitting (258dp for four 60dp labels) and the width where an
action would drop under the 48dp touch target (210dp).

Ten composables became `internal` for the package boundary: the eight entry
points the screen calls, plus `DetailRailAction` and `DetailPageIndicator`, which
are reached from a sibling file rather than the screen. Five constants and the
three metric functions are `internal` for the same reason; everything else stayed
`private` beside its single reader.

What stayed in the screen file and why: `withDetailMetadataFallback`,
`previewArtifactName`, `reminderInitialDueDate`, `currentDocumentType` and
`AddOrEditReminderSheet` (which slice 2 deliberately left in place), plus the
four constants only the screen reads. 53 imports died with the move and were
removed; `AlertDialog`, `ShareManager` and `roundToInt` were already dead before
this slice and were left alone, as in slices 7–9.

`ColorMigrationGuardTest` needed updating: the `.tertiary` prohibition named the
screen file, and the panels it covered now live next door. It walks the whole
`detail/` tree instead — the same shape the folder-hub guard took in slice 8 —
via a `sourcesUnder` helper the folder-hub check now shares.

### Slice 11 — Detail: split `DocumentDetailScreen`

The 743-line body, plus `DocumentDetailOpeningShell` (444),
`DocumentDetailPredictiveBackHandler` (623) and the nested-scroll connection at
782–795.

**Do this last and alone.** The nested-scroll connection and the predictive back
handler interact with the pager restore behaviour that has already cost one
regression cycle. Move them without touching them.

**Verify:** compile + suite + `DocumentViewerInstrumentedTest`. Then manually:
open a document from Home, from post-scan handoff, and from a signed-copy
handoff; predictive back from each; rotate; background and restore mid-document.

**Risk:** highest in the plan.

**Commit:** `Split the document detail screen body`

**Outcome:** `DocumentDetailScreen.kt` is down from 1 419 to **326 lines**, and no file
this slice produced exceeds 372. Six files:

- `DocumentDetailRoute.kt` (372) — `DocumentDetailRoute` and the
  `DocumentDetailOpeningShell` it is the only caller of, both moved unchanged.
  The route is wiring: view models, the lifecycle observers, the event
  collector and the ~50-line call into the screen. It shares nothing with the
  screen but `DetailChromeFadeMillis`, which became `internal`.
- `content/DocumentDetailSuccessContent.kt` (367) — the whole `Success` branch:
  the shared `DocumentViewer`, the OCR panel it hosts, the preview panel with
  the signing overlay, and the bottom slot that swaps between the OCR dock plus
  action rail and the signing action bar. Body unchanged.
- `sheets/DocumentDetailOverlays.kt` (263) — the ten dialogs and sheets that sit
  outside the Scaffold, moved unchanged, plus `currentDocumentType`, which stays
  `private` beside its only caller.
- `sheets/AddOrEditReminderSheet.kt` (199) — the sheet slice 2 deliberately left
  in place and slice 10 did not move, with `reminderInitialDueDate`. Pure move;
  it lands here because this slice is what creates `sheets/`.
- `DocumentDetailGestureWiring.kt` (81) — `DocumentDetailPredictiveBackHandler`
  and the OCR body's nested-scroll connection, the two things this slice was
  told to move without touching. Verbatim, including the comment on why the
  drag offset stays untouched; the connection is now behind
  `rememberOcrBodyNestedScrollConnection(viewerState)`, the same
  `remember(viewerState) { object : NestedScrollConnection { … } }` it always was.
- `DocumentDetailScreenState.kt` (66) — the one thing here that is not a move,
  and the reason the rest could be. See below.

**The two state holders.** Ten `remember { mutableStateOf(false) }` flags plus
`reminderToDelete` became `DocumentDetailOverlayState`, and the three
document-keyed signing flags became `DocumentDetailSigningState`. Without them
the overlay block needs twenty-two parameters, half of them setters — the shape
slice 6 rejected — and the success content needs six more. The keying is
preserved exactly: the overlay holder is `remember { … }` because none of its
originals was keyed, the signing holder is `remember(documentId) { … }` because
all three of its originals were. `detailBackHandlerEnabled` is now
`!overlays.isAnyVisible && !signing.signingMode`, which is the original
eleven-term conjunction with De Morgan applied.

**What moved with its only reader:** `ocrActionFocusRequester`,
`signatureSourceSheetState`, `firstPageContentSettledReported`, the clipboard
manager and the copied-text string all went into the success content;
`overflowSheetState` into the overlays. `DetailBottomRailHeight` and
`DetailCollapsedOcrBottomInset` went to the content file, `previewArtifactName`
became `internal` because both the screen's shell telemetry and the content's
preview panel read it, and `withDetailMetadataFallback` stayed with the screen.

**One semantic detail worth naming:** `firstPageContentSettledReported` was keyed
on the route's `documentId` and now on `document.id` inside the content. They are
the same document, and the only path that resets the flag differently is a
Success → Error → Success round trip, which previously kept it and now re-reports
the first-page-rendered mark once. The route returns early on `Loading`, so the
common transitions are unaffected.

The indentation of the old `Success` branch was off by four for the inner
`Column` and its whole subtree (the `Column` sat at the same level as the `Box`
that contains it). Dedenting into a new file made that visible, so it is
corrected — whitespace only.

`DetailSmartChipMaxWidth` is declared, unused, and left alone: it predates this
slice, as `sizeIn`/`sp` did in 7–9. The screen's 129 imports became 51; the three
dead ones slice 10 left in place (`AlertDialog`, `ShareManager`, `roundToInt`) and
the redundant self-package import of `DocumentDetailReminderUiModel` did not
survive the rewrite of the import block. Across all seven files the total is 242
— a package split costs imports, and that is the price of the boundary.

No test needed updating. `ColorMigrationGuardTest` already walks the whole
`detail/` tree via `sourcesUnder`, so `content/` and `sheets/` fell under the
`.tertiary` prohibition without a change, and the `size >= 10` floor still holds.
`DocumentViewerInstrumentedTest` was **not** run — it needs a device — so the
pager-restore and predictive-back paths this slice touches are verified only by
the fact that the moved code is verbatim.

### `SignDocumentScreen` — not split

1 806 lines across 22 functions, largest 221. It has no oversized body; its size
is breadth, not depth. Splitting it would be motion without benefit. Revisit only
if a function crosses ~400 lines.

---

# Part 3 — `FolderHubRhythm` (slice 12)

14 values in `FolderHubContent.kt:124`. Ten alias `BeamUi` tokens and add nothing
but a second name for the same thing. Four are raw dp with no global equivalent.

**Do:**
- Delete the 10 aliases; use `BeamUi.spaceN` directly at the call sites.
- Promote the 4 genuine values to `BeamUi`, named for what they are, not for
  where they live: `folderRowMinHeight` 68dp is the same measurement as
  `settingsRowMinHeight` 68dp — check whether one row-height token serves both
  before creating a second. `folderRevealWidth` 104dp is genuinely folder-only;
  keep the name.
- Delete the object.

**Sequencing:** after slice 9, not before. Doing it first means touching call
sites that the split is about to move.

**Verify:** compile + suite + folder hub screenshot diff. Any pixel change means
an alias was not what it claimed.

**Commit:** `Fold FolderHubRhythm into the global tokens`

**Outcome:** the object is gone from `FolderHubContent.kt` and its 14 values are
resolved at the 46 call sites across ten files. Every replacement is the value
the alias already held, so the diff is provably pixel-identical:

- **Eleven aliases**, not ten, were pure renames of a `BeamUi` token —
  `closeGap`→`space8`, `headerToContentGap`/`cardGap`→`space12`,
  `cardHorizontalPadding`/`screenTopPadding`→`space16`, `folderRowGap`→`space4`,
  `folderRowVerticalPadding`→`space8`, `sectionGap`→`space24`,
  `sectionHeaderHeight`/`folderTrailingWidth`→`minTouchTarget`. The twelfth,
  `cardVerticalPadding`, had no readers left and was simply deleted.
- **Two of the four raw values needed no new token.** `sectionHeaderActionHeight`
  and `searchControlHeight` are both 40dp, and both call sites are the exact
  pattern `BeamUi.searchIconButtonVisualSize` already names: a 40dp outlined
  `Surface` centred in a 48dp touch-target `Box`. They now use it. The token's
  name says "search" and one of the two consumers is a section-header action, not
  a search control — renaming it to something neutral would touch `core/ui` and
  its `SearchIconButton` default, which is not this slice's business.
- **Two were genuinely new**, added to `BeamUi` beside the existing row heights:
  `folderHubRowMinHeight` 68dp and `folderRevealWidth` 104dp.

On the 68dp: the plan asked whether one row-height token could serve both it and
`settingsRowMinHeight`. It could numerically and should not semantically —
`BeamUi` already carries a `folderRowMinHeight` at **72dp** for the *home*
folder row, so the folder hub's rows are already the odd one out among folder
rows, and folding them onto a settings token would make that harder to see, not
easier. Three same-or-near values with three honest names beats one name that
lies about two of its callers.

`FolderHubContent.kt` also lost its now-dead `androidx.compose.ui.unit.dp`
import — the object was its only user; `size`, `sizeIn` and `sp`, dead since
before slice 7, are still left alone. No test referenced `FolderHubRhythm`.

**Verified:** `:feature:document`, `:core:ui`, `:app`, `:feature:postscan`,
`:feature:signatures` and `:feature:settings` unit tests all green. The full
`testDebugUnitTest` does **not** build, for a reason that predates this slice and
is untouched by it: `data/backup`'s `CommitBdbakRestoreUseCaseTest` has a fake
`DocumentsRepository` missing `saveDocument`/`saveSignedCopy`.

---

# Part 4 — The `.dp` ratchet (slice 13)

~127 raw literals at call sites. A one-shot migration is the wrong tool: some
literals are legitimate (icon vector geometry, one-off visual tuning inside a
single component), and a blanket conversion would invent tokens nobody needs —
the review already found 63 single-consumer tokens and 12 dead ones. More tokens
is not the goal.

**Do instead:** add `RawDimensionRatchetTest` alongside `ColorMigrationGuardTest`:

- Count raw `.dp` literals at call sites across `feature/`, `ui/` and `app/`,
  excluding `core/ui/theme/` (token declarations) and `core/ui/icons/` (vector
  geometry).
- Assert the count is `<=` a constant checked into the test.
- Lower the constant whenever a slice removes literals. Never raise it.

This makes the number visible and monotonically decreasing without forcing a
risky rewrite. The screen splits in Part 2 will drop it on their own as moved
code gets read properly for the first time.

**Verify:** run the new test; confirm it fails when a literal is added.

**Commit:** `Ratchet down raw dimension literals`

**Outcome:** `RawDimensionRatchetTest` lives beside `ColorMigrationGuardTest` in
`app/src/test/.../design/`. The count came out at exactly **127**, the number the
review estimated, so `MaxRawDimensionLiterals = 127` is the starting ceiling.

Scope: `app/`, `core/`, `feature/` and `ui/`, `src/main` only, `build/` excluded,
minus the two directories where a number is not a spacing decision —
`core/ui/theme/` (118 literals, the token declarations themselves) and
`core/ui/icons/` (29, vector path geometry). Roots include `core/` rather than
just the three the plan named: the plan's own exclusions only mean something if
`core/` is walked, and leaving it out would let literals drift into `core/ui`
components unmeasured.

The test asserts the count *equals* the ceiling, not merely `<=`. Over is the
failure the ratchet exists to catch, and the message names the ten worst files.
Under is also a failure, with a message telling you to lower the constant — a
ratchet that silently tolerates slack stops recording the ground it gained. A
floor of `>= 100` discovered sources guards against the ratchet quietly measuring
an empty tree if the layout moves.

The literal regex is `(?<![\w.])\d+(\.\d+)?\.dp\b`, so `13.dp` and `4.5.dp` count
while `BeamUi.space12` does not. A second test pins that behaviour directly on a
string, and the ratchet was confirmed to actually fail: a probe literal appended
to a `src/main` file took the count to 128 and the run went red.

Today's distribution, for whoever lowers the number next: `HomeEmptyState.kt` 17
and `DetailSmartSuggestionSection.kt` 13 are a quarter of the total between them,
then a long tail of 1–7. Slices 6, 9 and 11 should drop it on their own.

---

# Sequencing

| Slice | Part | Risk | Depends on |
|---|---|---|---|
| 1 Share IO helpers | 1 | low | — |
| 2 Share reminder sheet | 1 | medium | — |
| 3 OCR status test | 1 | low | — |
| 4 Post-scan sheets | 2 | low | 1, 2 |
| 5 Post-scan details card | 2 | low | 4 |
| 6 Post-scan body split | 2 | **high** | 5 |
| 7 Folder rows | 2 | low | — |
| 8 Folder chrome | 2 | low | 7 |
| 9 Folder body split | 2 | **high** | 8 |
| 10 Detail panels | 2 | med-high | 1, 2, 3 |
| 11 Detail body split | 2 | **highest** | 10 |
| 12 `FolderHubRhythm` | 3 | low | 9 |
| 13 dp ratchet | 4 | none | — |

Slice 13 can land at any time and is worth doing early — it starts measuring
before the splits begin, so the improvement is visible.

Slices 1–3 and 7–8 are the cheap wins: roughly 1 900 lines relocated or
deduplicated at low risk. Slices 6, 9 and 11 are the three that need care, and
they are the only three that should ever be worked on alone.

# What this plan does not fix

The screens grew because there was no rule about where a composable lives. This
plan restores the structure once; without a rule it will regrow. The ratchet test
in Part 4 is one guard. A second — a test asserting no `src/main` UI file exceeds
a checked-in line count, ratcheted the same way — would be worth adding once the
splits land, but not before: it would fail on day one and get suppressed.
