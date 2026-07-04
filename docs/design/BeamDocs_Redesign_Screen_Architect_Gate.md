# BeamDocs Redesign Screen Architect Gate

Status: Slice 0.5 gate for the 2026-07-04 consolidated redesign plan.
Scope: Home Redesign, Ulubione and Document Detail Preview-First.
Mode: `beamdocs-screen-architect` review/spec pass before production UI
implementation.

This document is not a new roadmap. It constrains later implementation slices
so they stay local-first, accessible and aligned with the BeamDocs UI system.
The consolidated redesign plan remains the source of truth when this document
does not cover a detail.

## Context Used

- `BeamDocs_Project_Memory.md`
- `BeamDocs_App_Flow.md`
- `BeamDocs_UI_System.md`
- `docs/design/BeamDocs_Design_Principles.md`
- `docs/design/BeamDocs_Design_Tokens.json`
- `docs/design/BeamDocs_Component_Patterns.md`
- `core/ui/src/main/java/com/rafaelpaula/beamdocs/core/ui/theme/BeamUi.kt`
- `core/ui/src/main/java/com/rafaelpaula/beamdocs/core/ui/theme/Color.kt`
- `core/ui/src/main/java/com/rafaelpaula/beamdocs/core/ui/theme/Theme.kt`
- `beamdocs-screen-architect` skill and Premium Redesign Audit Pack

## Global Gate Decision

Ship decision for implementation planning: pass with constraints.

The three screen directions are coherent enough for the next slices, but none
of them should be implemented as broad visual rewrites. Each later slice must
land only its promised behavior and keep protected workflows unchanged.

Global hard rules:

- Preserve local-first privacy copy. Do not imply upload, cloud OCR, sync or
  server processing.
- Keep all important touch targets at 48dp minimum, including star, search,
  overflow, sheet handle and FAB affordances.
- Use existing `BeamUi`, `BeamColors.current`, `BeamRadius`, Material 3
  typography and product-named document/folder components before local styling.
- Stress PL/DE at 150% and 200% font scale before calling layout-sensitive UI
  work done.
- Do not add bulk management to Start. Bulk belongs to Foldery, search/list
  drill-downs and Ulubione.
- Do not implement one-off custom motion that duplicates the later shared sheet
  or transition slice.

## Home Redesign Gate

**Screen Brief**

- Main job: make Start a scanner hub where the user can scan immediately,
  import deliberately and return to recent documents.
- Primary CTA: Scan through the global bottom-right `BeamScanFab`.
- Secondary actions: PDF import through the long-press add action pattern,
  search from the header, open recent document, open folder shortcut, open due
  dates only when the widget is present.
- Rationale: Start must pass the squint test as "scan first, recent documents
  next", not as a generic file manager.

**Component Tree**

```text
StartScaffold
  BeamTopLevelHeader(title = Start, action = Search)
  FolderRail / QuickAccessRail
  RecentDocumentsCarousel
    BeamDocumentCard
  BeamPrivacyBadge / trust card: Szyfrowane
  DueDateWidget, only when active due dates exist
  BeamBottomNavigation(Start, Foldery, Ulubione, Ustawienia)
  BeamScanFab(bottom-right, tap = scan, long-press = import PDF)
```

**Token Map**

- Header: future `BeamTopLevelHeader`, title semantics, `BeamType.screenTitle`.
- Folder rail: `BeamUi.space8/space12`, `BeamRadius.pill`, `surfaceMuted`,
  `pressedSurface`, `focusedBorder`.
- Carousel cards: `BeamDocumentCard`, `BeamRadius.xl`, `surface` or
  `surfaceRaised`, `borderSoft`, stable card width with next-card peek.
- Trust card: semantic trust surface only; avoid decorative security language.
- FAB/bottom nav: existing bottom-nav roles and Scan FAB roles from
  `BeamColors.current`.

**State Contract**

- Empty: guide to first scan; optional import fallback must stay secondary.
- Ready: recent carousel is primary content after scan action.
- Search entry: header icon opens the search/list surface; do not keep the
  current full Home search row in the redesign target.
- Due dates: hide when there are no active due dates. Do not render an empty
  `0` widget.
- Import discoverability: long-press cannot be hidden knowledge; it needs the
  later coach mark, quiet indicator and Settings/help fallback.

**Premium Redesign Audit**

- Hierarchy: 4/5. Strong if Scan FAB and recent carousel dominate; risk if
  folder rail/trust/widget compete equally.
- Scanability: 4/5. The first viewport must communicate scan, recent documents
  and local trust in under five seconds.
- Action clarity: 3/5 until pressed/loading/disabled states for FAB long-press,
  header search and carousel cards are specified in Slice 10/12.
- Visual depth: 4/5 if cards use tonal separation and restrained borders.
- Token fit: 4/5 if implementation reuses product components instead of new
  local card wrappers.
- Accessibility: 3/5 until PL/DE 150-200% carousel, bottom nav and FAB
  indicator QA passes.
- Privacy trust: 5/5 if `Szyfrowane` and import/help copy stay concrete and
  local-first.

**Implementation Constraints**

- Do not remove the current Home import affordance until the long-press FAB
  discoverability system is implemented.
- Do not add Home multi-select, bulk action bar or document-management menus.
- Do not fake container transform if Compose APIs are unavailable. Record a
  follow-up from Slice 0.6 instead.
- Carousel must use stable dimensions so snap, thumbnails, metadata and large
  fonts do not resize the row during interaction.

**QA Required**

- PL/DE, light/dark, 360dp width, 150% and 200% font scale.
- Empty, one-document, many-documents and due-date-present states.
- Tap FAB starts scan immediately; long-press opens import/add action without
  weakening scan.
- Carousel snap and next-card peek after Slice 0.6 confirms the API path.

## Ulubione Gate

**Screen Brief**

- Main job: manage saved favorite documents across folders.
- Primary CTA: open or select a saved favorite document, depending on tap vs
  long-press context.
- Secondary actions: search, multi-select, move, share, mark to sign, delete,
  remove from favorites.
- Rationale: Ulubione is a management list, not a dashboard or duplicate
  folder. Favorite is a local flag only.

**Component Tree**

```text
FavoritesScaffold
  BeamTopLevelHeader(title = Ulubione, action = Search)
  Search/List surface when search is active
  LazyColumn
    BeamDocumentRow / dense saved-document item
      Favorite state affordance, 48dp target where shown
      Overflow quick actions
  BulkActionBar, only in selection mode
  MoveToFolderDialog, reused unchanged
  BeamBottomNavigation(Start, Foldery, Ulubione, Ustawienia)
  BeamScanFab(bottom-right)
```

**Token Map**

- Rows: `BeamDocumentRow`, `BeamUi.documentRowMinHeight`,
  `BeamRadius.lg`, `surface`, `pressedSurface`, `focusedBorder`.
- Selection: selected foreground plus structure; do not rely on color only.
- Favorite icon: 24dp visual star inside a 48dp action area; filled/unfilled
  states need content descriptions.
- Bulk bar and move dialog: reuse existing list-management components and
  tokens; no new favorite-specific management system.

**State Contract**

- Loading: avoid a blocking full-screen spinner if the existing list state can
  render a neutral shell.
- Empty: "documents marked with a star appear here" style copy; no marketing
  layout.
- Ready: show only `isFavorite=true` documents.
- Search: filters favorite documents only, cross-folder.
- Selection: long-press always enters multi-select; tap on overflow opens a
  single-document quick action menu.
- Move: changes folder and preserves `isFavorite=true`.
- Remove from favorites: changes only `isFavorite=false`; it must not delete,
  move, rewrite, OCR or resign the document.

**Premium Redesign Audit**

- Hierarchy: 4/5. Clear list-management role if header, search and rows mirror
  Foldery/search behavior.
- Scanability: 4/5. Empty and search-empty states need distinct copy.
- Action clarity: 4/5 if "remove from favorites" is separated from destructive
  delete.
- Visual depth: 4/5 using dense rows and restrained selection state.
- Token fit: 5/5 if it reuses document-list and bulk-management patterns.
- Accessibility: 3/5 until star, overflow, multi-select and bulk bar survive
  PL/DE at 150-200%.
- Privacy trust: 5/5 because favorite is metadata-only and local.

**Implementation Constraints**

- Data slices must land first: local `isFavorite` flag, migration, repository
  toggle and favorite filtering.
- Do not create a separate file collection, copied PDF, cloud-like saved list
  or hidden folder.
- Do not invent a lighter Home-only menu for favorites. Use the existing
  document quick-action menu behavior where applicable.
- Do not change `MoveToFolderDialog` or `BulkActionBar` semantics in this slice.

**QA Required**

- Favorite list empty/ready/search-empty states.
- Long-press enters multi-select; overflow opens single-document quick actions.
- Move preserves favorite state.
- Remove from favorites leaves the PDF, folder, OCR, signature and metadata
  intact.
- PL/DE 150% and 200% checks for header, rows, star labels and bulk actions.

## Document Detail Preview-First Gate

**Screen Brief**

- Main job: inspect one saved document and perform common document actions.
- Primary CTA: contextual document action row, with preview as the dominant
  object rather than metadata as the first object.
- Secondary actions: Share, Text, Sign, overflow actions, metadata sheet.
- Rationale: Detail is a saved-document workspace. It should minimize chrome,
  keep the PDF central and move metadata/destructive actions into an intentional
  sheet context.

**Component Tree**

```text
DocumentDetailScaffold
  DetailHeader(back, title = Szczegoly/localized Details, overflow)
  PdfPreviewWorkspace
    Shared document transform helper
    PageIndicator
    Compact semantic badge only when state is real
  CompactActionRow
    Share
    Text
    Sign
  MetadataBottomSheet
    Collapsed: handle + document name, one line when possible
    Expanded:
      Nazwa dokumentu
      Folder
      Data utworzenia
      Informacje o pliku
      Delete, visually separated and red
  OverflowMenu
    Open externally
    Print
    Rename, if still not fully absorbed by sheet editing
    Create A4 copy when eligible
    Mark/remove do podpisu
```

**Token Map**

- Workspace: app canvas/background plus centered preview, not nested cards.
- Preview: shared transform helper, rectangular document geometry, compact page
  indicator.
- Action row: feature-local bottom rail or compact row using 48dp touch targets,
  equal footprints and label wrapping.
- Sheet: `BeamRadius.sheet`, modal/sheet spacing from `BeamUi`, `surface`,
  `surfaceRaised`, `borderSoft`, `danger` for Delete.
- Metadata labels: localized resources for `Nazwa dokumentu`, `Folder`, date
  and file information.

**State Contract**

- Loading/error: never expose raw paths, SAF URIs or parser exceptions.
- OCR processing: badge/status only when processing or error; no success badge
  in later Slice 13.
- OCR ready: Text opens the OCR sheet; raw OCR text is not permanent main
  content.
- Needs signature: compact semantic badge and Sign action may be emphasized
  only when it helps the document task.
- Delete: two-step path: expand metadata sheet, then choose Delete, then keep
  the existing confirmation/protection.

**Premium Redesign Audit**

- Hierarchy: 5/5 if preview dominates and metadata starts collapsed.
- Scanability: 4/5 if action row labels remain clear at large font scale.
- Action clarity: 4/5 if Share/Text/Sign have specific labels and overflow owns
  advanced work.
- Visual depth: 4/5 if sheet and rail use subtle depth without framing the
  whole page in nested cards.
- Token fit: 4/5 if implementation reuses the existing transform helper and
  Detail actions instead of rebuilding behavior.
- Accessibility: 3/5 until TalkBack order, sheet handle label and 200% action
  row wrapping are verified.
- Privacy trust: 5/5 if routes, state and copy continue to use document IDs and
  typed errors, not paths/URIs.

**Implementation Constraints**

- Keep external open and print explicit in overflow; tapping a saved document
  must stay in the in-app viewer/detail flow.
- Do not expose Delete in the top header or equal action row.
- Do not remove current rename/move/delete semantics while moving their UI
  entry points.
- Do not write a one-off bottom-sheet drag system. Use the shared detent plan
  from Slice 11 or keep the first implementation constrained to the accepted
  reusable mechanism.
- Do not change storage, share/open/print, FileProvider, OCR or signing
  behavior as part of visual restructuring.

**QA Required**

- PL/DE, light/dark, 360dp width, 150% and 200% font scale.
- TalkBack order: header, preview/page indicator, action row, sheet.
- Preview zoom/double-tap/pan regression.
- Share/Text/Sign actions remain reachable and behavior-preserving.
- Delete requires sheet context and existing confirmation.
- Privacy review for routes/state/logs if any Detail wiring changes.

## Follow-Up Handoff

Use this gate as input for:

- Slice 0.6: confirm Compose motion API availability and record fallbacks.
- Slice 0.7: token refresh; keep layout/copy out of token-only work.
- Slice 1-5.5: favorite model, state, screen, nav and gestures.
- Slice 7: shared top-level header.
- Slice 8: Detail preview-first implementation.
- Slice 9-10: Home redesign, FAB/add action and coach marks.
- Slice 12-14: strings, accessibility, OCR badge consistency, tests and QA.
