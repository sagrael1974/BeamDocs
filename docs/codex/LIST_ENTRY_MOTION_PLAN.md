# List Entry Motion Plan

**Closed — not part of the default read path.** Closed 2026-10-22 (L0-L4 in #230, Settings sub-screens in #231). Current rules live in the owner documents (`docs/README.md`).

Status 2026-10-22: **L0 done** (approved by Rafael 2026-10-22; timeline in
`5888d75f`, results in "L0 results" below). **L1 done** (approved the same
day; see "L1 - present only a consistent page" for what landed and its
deviations). **L2 done** (approved the same day; see "L2 - a list arrives
once, at rest"). **L3 done** (approved the same day, tab-switch scope
delegated to the agent; see "L3 - one crossfade for every page change").
**L3b done** with no code change: the debug build's heavy first frame
swallows the crossfade, while a release-like build shows it; see "L3b". **L4
done** (approved 2026-10-22): gates, measurement, device QA and the spinner
fix. **The plan is complete**: L0-L4 merged to main in PR #230 (`6b08b0ce`,
2026-10-22). The Settings sub-screen follow-up is PR #231 ("Follow-up -
Settings sub-screens").

v3 closes a second review of v2 on the same day. The reviewer judged v2 "a
sound basis" and asked for the contract to be made precise before L1. Two of
the five points were confirmed in code:

- `Error` comes from the whole stream's final `.catch`
  (`DocumentsListStreams.kt:213/320`).
- `DocumentsScreenTopBar` is outside `DocumentsContentPages`
  (`DocumentsScreen.kt:144`) and reads the live `binding` and `modes`.

v3.1 adds three points from the same reviewer:

- L0's logging goes through `PrivacyLogger` with `DocumentRef` from the first
  measurement.
- The page key includes the surface kind.
- The rule for an emission that arrives during the 220 ms transition.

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

## L0 results (A065, 2026-10-22, Rafael's library)

How it was measured:

- Debug build of `5888d75f`. `ListMotionTimeline` logs one
  `documents_list_motion` event per change of what a documents route presents:
  surface, mode, stream, an opaque folder key, counts and booleans, through
  `PrivacyLogger` (`ListMotionTimelineTest` pins the fields).
- The captured logcat was filtered to `documents_list_motion`,
  `documents_route_event` and `documents_ui_state_timing`; the raw capture was
  deleted at once.
- `screenrecord` of Rafael's steps: Reminders, PDFs, Folders tab, Unfiled, two
  folders, Favorites tab, Start. Each frame's row profile (band y 300-2150) was
  compared with the previous frame and with the settled frame of its entry, so
  a slow creep of 1-2 px per frame is visible too. No frame was viewed. The
  recording was deleted.
- The library held 4 documents at the start and 7 at the end (see the note at
  the end of this section), in two folders.

`rowsMatch` below is the timeline's check that every presented row belongs to
the requested folder, Unfiled or Favorites.

| Screen | Timeline | Recording |
|---|---|---|
| Reminders | One event: the result is ready in the first frame. | Entered before the recording started; not measured. |
| PDFs (all documents) | One event, rows match from the first frame. | Crossfade, ~300 ms, no shift. |
| Unfiled (from Folders) | The route's first frame shows the **unfiltered** list (7 rows, filter still `all`: `enterDocumentList` runs in a `LaunchedEffect` after the first frame). +131 ms: filter `unfiled`, still the 7 rows, `rowsMatch=false`. +145 ms: the 5 matching rows. | All of it inside the crossfade (~430 ms, monotonic). **No creep**, measured against the settled frame. |
| Folder f1 (from the hub) | Request and matching result in the **same** frame. | One-frame swap, nothing after. |
| Folder f2 (from the hub) | The request frame shows the hub's 7 rows, `rowsMatch=false`. The stream had computed the folder result 32 ms **before** that frame; the matching frame came 119 ms later. | One-frame swap to the wrong list, then the foreign rows **fade out** over ~400 ms (`animateItem()`), no shift. |
| Back to the hub | The hub's first frame computes from the folder's 1 row; the full 7 arrive 71 ms later. | One-frame swap plus a second small change ~35 ms later (the hub reads `documents` for its counts). |
| Folders tab after Unfiled | The Folders route's first frame shows a **document list** surface (filter `unfiled` left in the shared ViewModel) for 95 ms, then the hub with Unfiled's rows, then the hub's own rows (+176 ms). | Inside the pop crossfade. |
| Favorites tab | First frame: all 7 rows, `rowsMatch=false` (route mode is Favorites, the ViewModel's `topLevelMode` is set in a `LaunchedEffect` after the first frame). +114 ms: the 1 favorite. | NavHost crossfade, then **after** it the remaining row moves **up 32 px** over ~170 ms: `animateItem()` placement from its slot in the foreign list. This is "from the bottom". |

What this settles:

- **Every row movement on entry comes from a foreign result.** Unfiled,
  Favorites, folder f2 and the Folders tab all present another view's rows
  first. The Favorites slide and the folder fade are `animateItem()` moving
  from the foreign list to the matching one. L1 removes the cause.
- **No later emission on a matching page.** Once a list matched, no further
  event changed its rows, header items or structure on any of these screens.
  The only same-key change seen was a thumbnail on Start (`rowContentChanged`).
  So **L2 has no cause that justifies a wait**: reveal on the first matching
  result, with no bound.
- The 2026-10-20 Unfiled 25 px creep did not reproduce, and the folder's
  ~400 px slide showed as a fade this time. Both fit the same cause: the
  movement depends on where the matching rows sat in the foreign list, which
  depends on the library.
- **Request to matching page** (risk "holding the previous page can feel
  slow"): 0, 71, 114, 119, 145 and 176 ms. For f2 the result was ready before
  the request frame; the delay was the main thread composing the request
  frame. Holding the previous page until the match therefore costs about one
  heavy frame, not a database read.
- Two cases the contract already covers now have evidence: a route's **first
  composition** receives a foreign result from the shared ViewModel (Unfiled,
  Favorites, Folders tab) - the "no previous page" rule; and the hub reads
  `documents`, so the hub is a page with its own result identity too.
- **Not observed:** an emission during a transition that changed a matching
  page, an `Empty` page, an `Error`, and a header or reminder join arriving
  late. L1 still tests them from the contract.
- **Error choice for L1:** L0 adds nothing for it; decide in L1 as planned.

Note: the library grew from 4 to 7 documents between 12:10:50 and 12:11:03,
in three steps, each followed by a fresh Start route. Rafael confirmed he added
them himself during the recording; it does not change the findings above.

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
  the view configuration it belongs to (header, presentation, grouping).
  - A page is presented only when its result identity matches the requested
    view.
  - The snapshot covers the **top bar** as well: title, subtitle and the
    available actions. A folder B title must never sit over folder A's
    content.
  - Back stays live while a page is held. It acts on the requested view and is
    never blocked by waiting for a result.

Rules that follow:

- **Page key versus snapshot.** The page key is the presented page's view
  identity: the **surface kind**, plus top-level mode, folder id, quick filter,
  category, query and sort.
  - Surface kinds: Start dashboard, Folders hub, document list (including a
    `forceDocumentList` list), Favorites, reminders.
  - `forceDocumentList` stays out of the result identity, because the stream
    does not read it. It is part of the page key through the surface kind, so
    a hub and a list over the same result are different pages.
  - A new snapshot with the **same page key**, such as a document deleted, a
    thumbnail resolved or a reminder edited, is an in-list change. It never
    starts a page transition.
  - Only a **change of page key** starts one.
- **Emission during a transition.** A new snapshot of the incoming page that
  arrives while its 220 ms transition runs is **held and applied when the
  transition ends**. From then on it is an in-list change and may animate.
  - Rows therefore never move during a transition.
  - The outgoing page never takes new snapshots.
  - If L0 shows that holding visibly delays a real change, such as a delete
    confirmed by the user, record it and narrow the rule. A user action on the
    incoming page cannot happen inside the transition anyway.
- **Held page.** While the requested view has no matching result, the page
  already on screen stays, current or fading out.
  - A late result for an older request (B, after C was requested) never
    replaces it, and it is never shown as C.
  - Only C's own result ends the hold.
- **No previous page.** A route composed for the first time can receive a
  non-matching result from the shared `DocumentsViewModel`. It then shows the
  route's own neutral opening state: the existing `LoadingContent` or the
  Folders hub's loading-empty page. It never shows the foreign result. Its
  first matching result is revealed once, as in L2.
- **Identity beyond `Success`.** `Empty` and an `Error` that belongs to a
  request carry the result identity too.
  - Today's `Error` is produced by the stream's final `.catch` and ends the
    stream, so it cannot honestly be tied to one filter.
  - L1 either makes the error request-scoped, keeping the stream alive and
    stamping the request that failed, or treats it as **screen-wide**: it
    replaces any page whatever was requested, and Retry restarts the stream.
  - **Chosen in L1: screen-wide.** A read failure is a database failure, not
    one filter's; it replaces any page and clears the held page. Retry
    (`DocumentsAction.RetryClick`) restarts both list streams from `Loading`.
    Before L1 Retry reached the ViewModel and did nothing.

## Slices

### L0 - make the remaining motion observable (investigation, no behavior change)

Done 2026-10-22 (`5888d75f`); results in "L0 results". The timeline fits the
privacy logger, so it stays: L1 made `DocumentsResultIdentity` the production
identity and kept the timeline, fed the presented page, for L4's measurement. Deviation from the list below: no
`DocumentRef` is logged at all - the timeline needs only counts.

- Run a debug-only timeline that is privacy-compliant **from the first
  measurement**. Removing the logging later does not fix a non-compliant run.
  - Log through `PrivacyLogger` only, never `Timber` or `Log` directly.
  - Documents are identified only by `DocumentRef` (`asMetadataValue()`).
  - Folders are identified only by an opaque, per-run key, never the raw id or
    the name.
  - Other values are counts, booleans and enum keys (surface kind, top-level
    mode, quick filter, request sequence number).
  - Never titles, folder names, paths, URIs, OCR text or reminder text
    (`BeamDocs_Security_Privacy_Architecture.md`, logging section).
  - A JVM test pins the event's fields to that allowed set.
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

Done 2026-10-22. What landed:

- `DocumentsResultIdentity` (`HomePreview`, or `Library` with mode, folder id,
  quick filter, category, debounced query, sort) is stamped on `Success` and
  `Empty` by both stream builders. `Empty` became a data class for it.
- `DocumentsPresentedPage` (`DocumentsPresentedPage.kt`) is a result plus the
  filters it was matched under. The route holds one per composition
  (`DocumentsPageHold`); `presentedPageOf` decides it and is the only
  implementation of the rule. `DocumentsScreen` draws content, top bar,
  search results and effects from `binding.presenting(page)`; Back handlers
  and dialogs read the live, requested binding.
- The requested view of a route whose entry effect has not run yet is the
  entry's own view (`DocumentsRouteEntry.entryView`, shared with
  `DocumentsViewModel.enterTopLevel`/`enterDocumentList`), read through
  `RouteEntryResetGuard.isResetPending`. That is how a route's first
  composition sees a foreign result as foreign.
- Error: screen-wide, Retry restarts the streams (see Contract).
- `DocumentsPresentedPageTest` covers the cases below; mutations "present the
  latest result regardless of identity" (9 tests red) and "render the held
  page from the live filters" (3 red, including A → B → C) were run, plus
  "Retry ignored" (the stream retry test red).
- The L0 timeline stays debug-only and now reads the presented page, so L4
  measures what is on screen. L4 removes it after the measurement.

Deviations from the list below:

- **The search query is not compared** when a result is matched. The field is
  live and the debounced result follows 300 ms later, so a result of the same
  view under an earlier query is that view being refined. Comparing it would
  hold the page from before typing until the user pauses. The query stays in
  the identity, and L3 must not treat a query change as a page change.
- **A held Start preview is not kept for a library request.** Typing on Start
  switches to the library stream; holding the preview there would show it as
  search results, so the neutral state shows instead (the overlay stays
  quiet, as for loading).
- **No page key yet.** Its only consumer is L3's transition. The case "same
  result under a different surface kind" moves to L3; within one route a hub
  and a folder list are different requested views and are covered here.
- Compose-level and device checks of these cases are L4's (`ui` gate, A065).

Original list:

- Attach the result identity to every request-scoped result: `Success`,
  `Empty` and, per the contract, `Error` or a screen-wide error.
  - Both builders in `DocumentsListStreams.kt` (about lines 173 and 273) set it
    from the inputs they used.
  - The Home preview gets its own identity.
  - This is UI state only: no Room, no migration.
- The UI decides the presented page from the requested view and the latest
  result:
  - If they match, present that result with that view's configuration.
  - If they do not match, keep presenting the **previous page from its own
    snapshot**.
  - Every page, including one fading out, renders from its own snapshot, never
    from the live `binding`, `modes` or `uiState`, and that includes its top
    bar.
  - Today `AnimatedContent` reads those inside its content, and
    `DocumentsScreenTopBar` reads them outside it. Both change in this slice.
- Cases, each with a test:
  - Hub → folder: the **folder's page** never composes a card outside the
    folder. The outgoing hub may still be on screen while it fades.
  - Another tab → Favorites (shared ViewModel): the **Favorites page** never
    composes a non-favorite card. The outgoing tab's page is not affected.
  - Rapid A → B → C: A stays as the held or outgoing page until C's result. A
    late B result never replaces A and is never presented as C.
  - First composition of a route with a foreign result in the shared
    ViewModel: the neutral opening state, never the foreign cards.
  - Snapshot of the same page key (delete, thumbnail, reminder): no page
    transition. The change runs as an in-list change.
  - Same result under a different surface kind (hub vs list): different pages,
    one transition.
  - Top bar: while folder A is held after folder B was requested, the title and
    actions are A's. When B's result is presented, they switch together with the
    content.
  - Back before the result arrives: the hub returns at once, Back is not
    blocked, and the late folder result is never presented.
  - Folder renamed while open: no re-entry, and the page keeps its place.
  - Search with the 300 ms debounce: typing keeps presenting the last matched
    page, so search is not blanked or flashed while typing.
  - An Empty result is a page and follows the same match rule. A folder with no
    documents presents its empty state only after its own result.
  - Error follows the choice recorded in the contract: request-scoped and
    matched, or screen-wide with Retry.
- Mutations:
  - Present the latest result regardless of identity: the folder test turns red.
  - Render the outgoing page from the live state: the A → B → C test turns red.

### L2 - a list arrives once, at rest

Done 2026-10-22. What landed:

- **Why a list key alone cannot work, confirmed in Compose's source**
  (foundation 1.7.6, `LazyListState.kt:266`): the item animator that
  `animateItem()` uses lives in `LazyListState`, not in the `LazyColumn`. A new
  `LazyColumn` on the hoisted state still diffs against the previous page's
  item positions.
- **Page key** `DocumentsPageKey` (`DocumentsPresentedPage.kt`): surface,
  top-level mode, folder id, quick filter, category and sort; read from the
  binding that presents the page (`DocumentsScreenBinding.pageKey`). The search
  query is left out, as in L1's match, and so is selection.
- **Surface** `DocumentsSurface` (Start, FoldersHub, DocumentList, Favorites)
  is decided once in `documentsSurfaceOf` (`DocumentsScreenModes.kt`).
  `showHomeDashboard` and `showFoldersRoot` now read it, and the L0 timeline
  maps it instead of keeping its own rule. Reminders is a screen of its own
  with a single page, so it needs no surface here.
- **One scroll state per page**: `DocumentsScreenScaffold` keeps
  `rememberSaveable(binding.pageKey, LazyListState.Saver)`. A new page gets a
  fresh state, so its first layout has no previous positions and nothing
  slides. The same page keeps its state, so a delete still animates and Back
  from Detail restores index and offset. The state is still hoisted above the
  content, so the top bar's scrolled flag reads it.
- Reveal: L0 found no late emission on a matching page and L1 presents only a
  matching result, so the first matching result is the reveal. There is no
  wait.
- Tests: `DocumentsPageKeyTest` (JVM, 5); `DocumentsListPageMotionInstrumentedTest`
  (A065, 3/3): a re-sort arrives with every whole row at the same top in the
  first frame and after 2 s, a delete on the same page slides the row below,
  and a state restore keeps the whole rows at the same tops.
- Mutations (run on A065, source restored byte for byte):
  - one list state for every page: the re-sort test turns red;
  - page state not saved (`remember` instead of `rememberSaveable`): the
    restore test turns red.

Deviations from the list below:

- **Emission during the transition moves to L3.** The hold waits for a
  transition, and only L3 defines the transitions in scope; the hub ↔ folder
  change has none yet. L0 measured no late emission that would need it.
- **A re-sort is a page change** (Rafael, 2026-10-22). Rows no longer slide to
  their new order; in L3 the re-sort arrives through the crossfade.
- **A new page starts at its top.** Before, a folder entered after scrolling
  another took over that scroll position through the shared state. The Folders
  hub already reset its own scroll when it left composition.
- The mutation named below ("reveal before the entry layout is ready") has no
  target, because there is no wait; the two mutations above replace it.

Original list:

L0 found no cause for a wait (no late emission on a matching page), so the
first matching result is the reveal and there is no wait bound. Shape of the
rule:

- A page is revealed when its **entry layout is ready**: the header decision and
  the first screen of rows come from the same result.
  - A wait before the reveal exists only for a **specific cause** that L0
    identified, such as a header decision or a reminder join arriving one
    emission later. Its bound is set from L0's measurement of that cause.
  - No entry is delayed arbitrarily: a list without such a cause is revealed
    on its first matching result.
  - Anything that lands after the reveal is an in-list change.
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
  - Emission during the transition: a snapshot that changes the rows arrives
    at mid-transition. No row moves before the transition ends, and the change
    is applied right after it.
  - A late change after the reveal animates (a delete still slides the rows
    below).
  - Back from Detail keeps the first visible item and its offset.
- Mutation: reveal before the entry layout is ready, and the first-reveal test
  turns red.

### L3 - one crossfade for every page change

Configured transitions before L3 (read 2026-10-22):

- `AppNavGraphHost.kt` passes no transitions to `NavHost`, so every pair
  without its own falls back to navigation-compose 2.8.5's default:
  `fadeIn(tween(700))` / `fadeOut(tween(700))` with the default
  `FastOutSlowInEasing` (read from the library bytecode). It reads as ~0.3 s
  because of the curve; the configured duration is 700 ms.
- DOCUMENTS, DOCUMENT_LIST, FOLDERS, FAVORITES and DOCUMENT_REMINDERS set only
  `exitTransition` / `popEnterTransition`, and those return `null` (the
  default) for every pair except the Detail pair. SETTINGS sets none.
- So every drill-down (Start, Folders or Favorites to DOCUMENT_LIST or
  DOCUMENT_REMINDERS, and back) **and** every tab switch
  (`navigateToShellDestination`, `AppShellChrome.kt`) runs the same 700 ms
  default fade on both sides.
- In-screen, `DocumentsContentPages` animates only a change of
  `modes.contentState` (fadeIn 220 ms `easingStandard`, fadeOut 120 ms
  `durationFadeOut`). Its content reads the live binding, so an outgoing page
  draws the new data, and hub ↔ folder (both `Success`) does not animate at
  all.

Decision (2026-10-22, Rafael delegated the choice): the tab-switch rule is
the same crossfade. `BeamDocs_UI_System.md` sets "Screen transition ~220ms"
and the 700 ms is a library default nobody chose, so leaving tabs on it would
give two crossfades for one kind of change. In scope: every pair among the
four tabs (DOCUMENTS, FOLDERS, FAVORITES, SETTINGS) and the two list routes
(DOCUMENT_LIST, DOCUMENT_REMINDERS). The shared spec is the one the in-screen
crossfade already uses: in `fadeIn(220, easingStandard)`, out
`fadeOut(durationFadeOut, easingStandard)`. Out of scope and unchanged:
Settings' own sub-pages, Detail's pair, scan/post-scan routes and every other
route on the default.

Done 2026-10-22. What landed:

- `BeamPageTransition` (`core:ui`, theme) is the one spec: `enter` /
  `exit`, each `None` under reduced motion.
- Routes: `ShellPageTransition.kt` (`:app`) holds `ShellPageRoutes` and the
  pair rule. The five list routes set all four transitions; their exit and
  pop enter go to Detail's pair first (`listPageExitFor`,
  `listPagePopEnterFor`), then to the crossfade. SETTINGS sets all four.
  Pairs with any other route return `null`, the host default, as before.
- In-screen: `DocumentsPageCrossfade` (`:feature:document`) replaces the
  content `AnimatedContent`. Its frame (`DocumentsContentFrame`) carries
  binding, modes, result, selection and the page's own list layout, keyed by
  `DocumentsContentKey(pageKey, contentState)`. The outgoing page therefore
  draws its own last frame. A frame of the incoming key that arrives while a
  key change runs is held (`pageFrameToShow`, the one rule site) and applied
  when `Transition.currentState` reaches the target. Size snaps
  (`SizeTransform(clip = false) { snap() }`), so nothing below a page slides.
- The top bar is part of the page: the same crossfade keyed by `pageKey`
  alone, **without** the hold, because its search field is typed into and a
  held value would lag the field.
- The startup reveal path stays instant (`instant` = `pendingNow`).
- Tests: `ShellPageTransitionTest` (5, every pair both ways, reduced motion,
  Detail first, other routes default), `DocumentsPageCrossfadeTest` (5,
  hold rule), `DocumentsListPageMotionInstrumentedTest` +3 on A065 (folder
  change from the outgoing frame, hub ↔ folder both ways, held frame waits
  for the end). The L2 re-sort test now accepts the outgoing copy of a card
  during the fade. Mutations: hold off → held-frame test red; key without
  the page → both folder tests red.

Deviations:

- Tabs are in scope (decision above), so the crossfade covers more than the
  list pairs the original list named.
- The top bar crossfades with the page but never holds (see above).
- Reduced motion has no device test: it would need the system animator
  scale changed on Rafael's phone. The `None` branch is covered for routes
  by `ShellPageTransitionTest`; in-screen it is the same `reducedMotion ||
  instant` branch the startup reveal tests run.

Original list:

- One explicit shared spec for the transitions in scope:
  `BeamMotion.durationScreenTransition` (220 ms; `BeamDocs_UI_System.md`
  lists "Screen transition ~220ms") with `BeamMotion.easingStandard`, unless the check below
  shows a reason to differ.
- Before changing anything, read the configured enter and exit transitions on
  **both sides** of every route pair in scope (Start, Folders and Favorites to
  DOCUMENT_LIST and DOCUMENT_REMINDERS, and back). Write them down here.
  Measuring the visible fade does not settle the configured duration.
- Favorites is a bottom-nav tab, not a drill-down. It needs the same
  rows-at-rest rule (L1, L2), but its transition follows the **tab switch**
  rule, not the list crossfade. Read how tab switches transition today, write
  it down here and keep Favorites consistent with the other tabs.
- Apply the spec to:
  - those route pairs: enter and pop exit on the list route, exit and pop
    enter on the source;
  - the in-screen hub ↔ folder page change (from L1's presented page).
- The List-Detail pair (`DocumentDetailTransition.kt`) stays separate and
  unchanged.
- Reduced motion (`rememberBeamReducedMotionEnabled`) makes all of them
  instant.
- From L2: a change of `DocumentsPageKey` inside one route (hub ↔ folder,
  re-sort) is what starts the in-screen transition. Hold a snapshot of the
  incoming page that arrives during it and apply it when the transition ends
  (Contract, "Emission during a transition"), with the test L2 listed for it.
- The startup reveal path (`binding.startupReveal.pendingNow` → `None`) is
  untouched.
- Tests:
  - Every route pair in scope resolves to the shared spec.
  - Hub ↔ folder runs one transition with the outgoing page from its snapshot.
  - Reduced motion is instant.
  - Detail's pair is unchanged.

### L3b - first-frame cost (investigation, no code change)

Done 2026-10-22, approved by Rafael the same day. Nothing landed in code.

Why it was opened:

- L4's first recording (debug build of `b784bd65`) showed every documents
  route change as a one-frame swap. Rafael saw no fade either. Only Favorites
  to Settings faded visibly.
- A temporary log (removed, never committed) showed the transitions are
  correct. NavHost received `BeamPageTransition` on both sides of every pair,
  and reduced motion was off. The transition ran, but the incoming route's
  first frame took 135-215 ms. The frame clock starts on that frame, so most
  of the 220 ms tween had elapsed before the next drawn frame. This is also
  why L0 saw the 700 ms library default as about 0.3 s.

Where the debug frame went (temporary timing marks, A065, Rafael's library):

- Route composition was about 12 ms. Measure was 105-155 ms: the screen
  nests `BoxWithConstraints` -> `Scaffold` -> `BoxWithConstraints` ->
  `LazyColumn`, so nearly all of it composes inside measure. Place took
  15-20 ms and draw about 13 ms.
- Each document card took about 17 ms:
  - about 4.4 ms composition;
  - about 4 ms between composition and measure (node and modifier setup,
    inferred from the gap);
  - about 4 ms for the folder line's `BoxWithConstraints` and text measure;
  - about 2 ms for the thumbnail and about 1 ms for the rest of the headline.
- No single part dominated.

The same marks on a release-like build: `benchmarkRelease`, which has the
same package and debug key, so `adb install -r` kept the library. Then the
profile-installer broadcast and `cmd package compile -f -m speed-profile`.

| First frame | Debug | Release-like |
|---|---|---|
| PDFs route | 165-215 ms | 42-45 ms |
| Start | about 120 ms | 39 ms |
| One card | about 17 ms | about 3.4 ms |
| Folder-line `BoxWithConstraints` | about 4 ms | about 0.7 ms |
| Frames over 40 ms in the run | many | one (50 ms) |

Decision (Rafael, 2026-10-22): the eaten crossfade is a debug-build effect.
Slimming the cards would save about 5 ms per route in release, which does not
matter for the transition, so L3b changes no code. Motion is judged on a
release-like build from here on. On the everyday debug build the crossfade
stays mostly invisible.

### L4 - verification and docs

- Run the full `kotlin` and `ui` gates.
- Repeat the A065 measurement with the same recipe on the same screens, a
  folder and Favorites. Pass criteria:
  - **Stable entry:**
    - every drill-down entry and exit (Reminders, Unfiled, PDFs, a folder) uses
      the shared crossfade;
    - Favorites and every other tab switch use the same crossfade (L3
      decision);
    - no frame of a target page shows a foreign list;
    - between the reveal and the end of the transition, no row moves, even if
      an emission arrives meanwhile (it is held, per the contract).
  - **Later data changes:**
    - a change after the transition ends (delete, thumbnail, reminder, or a
      held emission being applied) may animate in the list and never starts a
      page transition;
    - a delete inside a list still animates.
  - **Wait bound:** if L2 introduced a wait, the measured entry delay stays
    within the bound set from L0 for its cause.
- Run Rafael's device QA blocks, one per message with a code word: folder,
  Favorites, Unfiled, Reminders, PDFs, rapid folder switching, delete in a
  list, a re-sort, tab switches including Settings, PL/DE at 200 %.
- Record the rule in `BeamDocs_UI_System.md` (motion: one page change, one
  crossfade, rows arrive at rest) and the outcome here.

Progress 2026-10-22 (approved by Rafael the same day):

- `ui` gate passed. The `kotlin` gate had passed on `b784bd65`, and no code
  has changed since.
- The UI_System rule is recorded (Motion, "One page change, one crossfade" and
  "Rows arrive at rest").
- **Measurement, release-like build of `b784bd65`** (see L3b for the build).
  Same recipe and steps as L0, plus Settings:
  - Reminders, PDFs, Unfiled, two folders, rapid folder switching, and the
    Favorites, Settings and Start tabs.
  - Every page change, drill-downs, tabs and the in-screen hub to folder
    alike, is a monotonic fade over 4-11 frames.
  - The first step is the largest: the first frame takes about 40 ms of the
    tween. The visible fade then runs about 150-200 ms, including the
    easing's tail.
  - No vertical or horizontal shift was measured against the settled frame
    in any entry, so no row moves during or after the transition.
  - The release build logs no timeline, so the "no foreign list" criterion
    rests on the debug run of the same commit. There every presented page had
    `rowsMatch=true` from its first event.
- The wait bound does not apply: L2 introduced no wait.
- **QA FOLDER:** passed.
- **QA Favorites found a defect:** a spinner flashed in the middle of the page
  for an instant. The "No previous page" rule showed `LoadingContent`, a
  spinner shown at once. The matching result followed about 40 ms later
  (release-like build), so the spinner only appeared to disappear. That
  contradicts this plan ("never a spinner") and Start's loading rule.
  - In the debug timeline, Unfiled entered from Folders opens through the same
    `loading` state, so it flashed the same way. Reminders and PDFs had their
    result in the first frame.
  - Fix: `LoadingContent` stays blank for `LIST_LOADING_INDICATOR_DELAY_MS`
    (150 ms, Start's skeleton delay) and then shows the spinner. The delay
    logic moved out of `HomeLoadingContent` into
    `rememberDelayedLoadingPlaceholder`, so Start and the lists share one
    rule.
  - `DocumentsListLoadingInstrumentedTest` covers it (2 tests; both fail with
    the spinner shown at once).
- **Device QA on the release-like build:** every block passed.
  - Folder, Favorites (after the fix), Unfiled, Reminders, PDFs, rapid folder
    switching, delete in a list, a re-sort, and the tab switches including
    Settings.
  - Large text, Polish and German: the phone's font slider ends at 130 %, so
    200 % cannot be set there. Instead the worst real case on A065 was checked
    in Polish and German (app locale `de`, confirmed by adb): font 1.3 with
    display density 540 against a physical 420, about 320 dp wide. 200 % stays
    covered by the instrumented tests at font scale 2.0.
  - TalkBack blocks were left out (no live TalkBack on A065).
- **L0 timeline removed**, as the L1 deviation planned once the measurement
  was done: `ListMotionTimeline`, its test, its effect in `DocumentsRoute`
  and `DocumentRemindersScreen`, `DocumentsViewModel.onListMotionEvent` and
  `DocumentsListTelemetry.listMotion`. The older `documents_route_event` and
  `documents_ui_state_timing` events stay.
- PR #230 opened 2026-10-22.

### Follow-up - Settings sub-screens

Approved by Rafael 2026-10-22, on `codex/settings-subpage-motion`, stacked on
#230. L3 left Settings to Privacy, Backup and Signature, and back, on the
library's 700 ms default fade. Those pairs now use `BeamPageTransition` too
(`SettingsSubpageRoutes` in `ShellPageTransition.kt`).

Nothing else changes:

- Routes and Back.
- The paywall: billing, reached from many places.
- `FREE_PRO_INFO`: nothing navigates there.
- The bottom shell: the sub-screens are `TaskFullscreen`, so it leaves at
  once as before.
- `FLAG_SECURE` on Backup and Signature.

Device check (A065, release-like, 2026-10-22):

- Settings to each sub-screen and back fades.
- Backup and Signature are black in the recording (`FLAG_SECURE`), so Rafael
  checked those two by eye.
- Rafael saw a flash on Settings -> "Polityka prywatności", which opens an
  external browser (`ACTION_VIEW`), not a sub-screen. A/B with the same three
  openings on the build without this follow-up (`39afe06c`) gives the same
  pattern. The first opening shows no bright frame. Every later opening has
  one bright frame before the browser page. Each return dims briefly and then
  fades in.
- So the flash comes from the switch to and from an external activity. It is
  outside this follow-up and was not changed.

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
