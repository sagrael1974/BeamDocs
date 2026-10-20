# List Entry Motion Plan

Status 2026-10-20: **v2 proposed, awaiting Rafael's approval.** Branch
`codex/list-entry-motion` (from main `ccbb6c3e`). Nothing is implemented.

v2 replaces v1 (`14c667fc`) after a colleague's review on the same day. The
review found five problems, all confirmed in code:

1. L2's list key did not stop a shift inside one list.
2. "Keep the previous page" had no data of its own.
3. `listKey` mixed the query's origin with the page's identity.
4. The crossfade duration was framed wrongly.
5. "From the top" was asserted rather than shown. Rafael then confirmed there is
   no such effect, so it is out of scope.

Code facts are dated 2026-10-20; recheck them before each slice.

## Problem

Rafael's report (2026-10-20): the document list screens open in different ways.
Some slide in from the bottom, some from the top, and some have no effect at all.

## Measured (A065, 2026-10-20, Rafael's library)

How it was measured:

- Rafael enabled screenshots in the app.
- `screenrecord` captured him opening each list from Start or Folders and going
  back.
- `ffmpeg -vsync vfr` extracted 586 frames.
- Per frame, the vertical and horizontal shift of the content band
  (y 300-2150) was found by cross-correlating row profiles against the
  previous frame.
- Screens were identified from heavily blurred thumbnails, with no title
  readable. The recording was deleted.

| Screen (from) | Measured | Cause in code |
|---|---|---|
| Reminders (Start, Folders), PDFs / all documents | A crossfade, about 0.3 s visible, no shift | The list routes in `DocumentListDestinations.kt` define only the Detail pair (`exitTransition`, `popEnterTransition`). Entering one is the `NavHost` default (navigation-compose 2.8.5). The visible length is not the configured length: confirm the configured spec in L3. |
| Unfiled (from Folders) | Crossfade, then rows creep up about 25 px | The crossfade, plus a later emission that moves rows while `animateItem()` (`DocumentsList.kt:202/234`) animates their placement. Which emission it is has not been identified (see L0). |
| Favorites (bottom-nav tab) | Rows come in from the bottom (Rafael's report, 2026-10-20; not yet in a recording) | By code, the same race as a folder: the `FAVORITES` route uses the **shared** `DocumentsViewModel` (`sharedDocumentsViewModelOrLocal`) and sets `topLevelMode = Favorites` on entry (`DocumentsRouteEntry`). Until the Favorites result arrives, `Success` holds the previous tab's documents, and `animateItem()` then slides the rows into place. Confirm in L0. |
| **A folder** (from the Folders hub) | **No transition: a one-frame swap.** The first frame shows the **wrong list** (unfiltered documents), then rows slide **up** about 400 px over about 350 ms. Back to the hub is also a one-frame swap. | Explained below. |

Why the folder behaves this way:

- `onFolderClick` sends `DocumentsAction.SetFilter(FolderFilter.Folder(id, name))`
  (`FoldersRootContent.kt:138`). The ViewModel sets `_currentFilter` at once
  (`DocumentsViewModel.kt:266`).
- `showFoldersRoot` (`DocumentsScreenModes.kt:85`) reads the requested filter, so
  it flips in that frame. The list's `combine` (`DocumentsListStreams.kt:92`)
  emits the folder's result later. Until then `DocumentsUiState.Success` still
  holds the hub's unfiltered documents, and nothing records which request
  produced them.
- `DocumentsContentPages`' `AnimatedContent` (`DocumentsScreenContent.kt:78`) is
  keyed on `contentState`, which stays `Success`. So nothing fades.
- When the result arrives, `animateItem()` animates between two unrelated lists.
- The stream itself was already fixed once for a stale frame (comment at
  `DocumentsListStreams.kt:75-77`). This one is the UI-side race between the
  request and its result.

**"From the top" is not a symptom.** Rafael confirmed on 2026-10-20 that it does
not happen. `OrganizationHint` and the OCR hint are after the documents anyway,
and the header above the `LazyColumn` would cause a jump, not a slide. Nothing
in the plan addresses it.

## Contract

Three things that are kept separate:

- **Requested view.** What the user asked for: top-level mode, folder filter,
  quick filter, category, search query and `forceDocumentList`.
  - It changes at once on an action.
  - A folder is identified by its **id**. `FolderFilter.Folder` carries the
    name, so a rename must not count as a new view.
- **Result identity.** The query inputs that `DocumentsListStreams.library`
  actually computed from:
  - top-level mode, folder id, quick filter, category, the debounced query and
    the sort order;
  - not `forceDocumentList`, which is not an input of the stream.
  - Start's `home` stream is a separate preview with its own identity and is
    not part of this contract.
- **Presented page.** What is on screen: one immutable snapshot of a result and
  the view configuration it belongs to (header, presentation, grouping). A page
  is presented only when its result identity matches the requested view.

## Slices

### L0 - make the remaining motion observable (investigation, no behavior change)

- Run a debug-only, privacy-safe timeline: counts, ids and enum keys; no titles,
  no folder names.
  - Record for every emission whether it is the first for a request, and
    whether the header, the hints or the row set changed.
  - Record when the presented page changes.
- Re-run the A065 recording for the screens: Reminders, Unfiled, a folder,
  PDFs, Favorites. Match the Unfiled 25 px creep and the Favorites entry to a
  concrete emission or layout change.
- Output: the facts L2 needs, recorded in this plan.
- Remove the temporary logging before L1 if it does not fit the project's
  privacy logger.

### L1 - present only a consistent page

- Make the result identity part of `DocumentsUiState.Success`. Both builders in
  `DocumentsListStreams.kt` (about lines 173 and 273) set it from the inputs
  they used; the Home preview gets its own identity. This is UI state only: no
  Room, no migration.
- The UI decides the presented page from the requested view and the latest
  result:
  - If they match, present that result with that view's configuration.
  - If they do not match, keep presenting the **previous page from its own
    snapshot**.
  - Every page, including one fading out, renders from its own snapshot, never
    from the live `binding`, `modes` or `uiState`. Today `AnimatedContent` reads
    those inside its content; that must change in this slice.
- Cases, each with a test:
  - Hub → folder: no card outside the folder is ever composed.
  - Another tab → Favorites (shared ViewModel): no non-favorite card is ever
    composed.
  - Rapid A → B → C: neither A's nor B's result is presented once C is
    requested. A late B result does not flash.
  - Back before the result arrives: the hub returns, and the late folder result
    is never presented.
  - Folder renamed while open: no re-entry, and the page keeps its place.
  - Search with the 300 ms debounce: typing keeps presenting the last matched
    page, so search is not blanked or flashed while typing.
  - Empty and Error results are pages too and follow the same match rule. A
    folder with no documents presents its empty state only after its own result.
- Mutations:
  - Present the latest result regardless of identity: the folder test turns red.
  - Render the outgoing page from the live state: the A → B → C test turns red.

### L2 - a list arrives once, at rest

Depends on L0's findings. Shape of the rule, to be confirmed by L0:

- A page is revealed when its **entry layout is ready**: the header decision and
  the first screen of rows come from the same result.
  - Changes that are known to land shortly after a result (as L0 measures
    them) are folded in before the reveal, within a bounded wait.
  - Otherwise the page is revealed and the late change is applied as an
    in-list change.
- Row placement animates only for a change to the **same presented page** after
  its reveal: delete, move, a new scan, a reminder edited.
  - A new presented page never animates rows from the previous one; it
    arrives through the L3 crossfade.
  - This is not a key on the `LazyColumn` alone. A key stops diffing between
    lists, but not a shift inside one list, and switching `animateItem()` off
    only turns that shift into a jump.
- `layout.listState` stays hoisted. Back from Detail and rotation keep the
  scroll position, because they return to the same presented page. See
  `DETAIL_ENTRY_SMOOTHNESS_PLAN.md` for why Detail entry depends on a stable
  list.
- Tests, derived from the rule:
  - First reveal: every row's top position is the same in the first frame and
    after settling, including when the header decision comes from the same
    result.
  - A late change after the reveal animates (a delete still slides the rows
    below).
  - Back from Detail keeps the first visible item and its offset.
- Mutation: reveal before the entry layout is ready, and the first-reveal test
  turns red.

### L3 - one crossfade for every page change

- One explicit shared spec for the transitions in scope:
  `BeamMotion.durationScreenTransition` (220 ms; `BeamDocs_UI_System.md`
  lists "Screen transition ~220ms") with `BeamMotion.easingStandard`, unless the check below
  shows a reason to differ.
- Before changing anything, read the configured enter and exit transitions on
  **both sides** of every route pair in scope (Start, Folders and Favorites to
  DOCUMENT_LIST and DOCUMENT_REMINDERS, and back). Write them down here.
  Measuring the visible fade does not settle the configured duration.
- Favorites is a bottom-nav tab, not a drill-down. It needs the same
  rows-at-rest rule (L1, L2) but not necessarily a list crossfade. Read how tab
  switches transition today and keep them consistent with the other tabs.
- Apply the spec to:
  - those route pairs: enter and pop exit on the list route, exit and pop
    enter on the source;
  - the in-screen hub ↔ folder page change (from L1's presented page).
- The List-Detail pair (`DocumentDetailTransition.kt`) stays separate and
  unchanged.
- Reduced motion (`rememberBeamReducedMotionEnabled`) makes all of them
  instant.
- The startup reveal path (`binding.startupReveal.pendingNow` → `None`) is
  untouched.
- Tests:
  - Every route pair in scope resolves to the shared spec.
  - Hub ↔ folder runs one transition with the outgoing page from its snapshot.
  - Reduced motion is instant.
  - Detail's pair is unchanged.

### L4 - verification and docs

- Run the full `kotlin` and `ui` gates.
- Repeat the A065 measurement with the same recipe on the same screens, a
  folder and Favorites. Pass criteria:
  - every entry is the same crossfade;
  - no frame shows a foreign list;
  - no row shift after an entry;
  - a delete inside a list still animates.
- Run Rafael's device QA blocks, one per message with a code word: folder,
  Favorites, Unfiled, Reminders, PDFs, rapid folder switching, delete in a
  list, PL/DE at 200 %.
- Record the rule in `BeamDocs_UI_System.md` (motion: one page change, one
  crossfade, rows arrive at rest) and the outcome here.

## Risks

- Holding the previous page while a result loads can feel slow on a large
  library. L1 measures the gap from request to matching result. If it is over
  about 150 ms, consider an earlier reveal of the outgoing fade; never a
  spinner.
- Snapshots of the presented page must not pin large lists or bitmaps longer
  than the transition needs.
- The `NavHost` transition and an in-screen `AnimatedContent` must not
  double-fade a DOCUMENT_LIST route. L3 changes the in-screen page change only
  where no route change happens.
- L2's bounded wait must not delay a list that has no late change. L0 decides
  whether a wait is needed at all.

## Out of scope

- A folder as a navigation destination: changing routes is a protected area,
  and it would change Back.
- Any new slide or direction.
- Detail's horizontal pair.
- Start's dashboard reveal (`HomeDashboardSurfaces.kt` `slideInVertically`).

## Protected areas

Navigation routes, Back and the data model are unchanged. This touches motion
and the timing of list presentation on a primary workflow screen, which needs
Rafael's approval before L0.
