# List Entry Motion Plan

Status 2026-10-20: **proposed, awaiting Rafael's approval.** Branch
`codex/list-entry-motion` (from main `ccbb6c3e`). Nothing is implemented. Code
facts are dated 2026-10-20; recheck them before each slice.

## Problem

Rafael's report (2026-10-20): the document list screens open in different ways.
Some slide in from the bottom, some from the top, and some have no effect at all.

## Measured (A065, 2026-10-20, Rafael's library)

The measurement:

- Rafael enabled screenshots in the app and recorded with `screenrecord` while
  he opened each list from Start or Folders and went back.
- Frames were extracted with `ffmpeg -vsync vfr`, which gave 586 frames.
- Per frame, the vertical and horizontal shift of the content band
  (y 300-2150) was measured against the previous frame by cross-correlating the
  row profiles.
- The screens were identified from heavily blurred thumbnails, so no title was
  readable. The recording was deleted afterwards.

| Screen (from) | Measured motion | Cause in code |
|---|---|---|
| Reminders (Start, Folders), PDFs / all documents | Crossfade of about 0.3 s, no shift | The list routes in `DocumentListDestinations.kt` define only the Detail pair (`exitTransition`, `popEnterTransition`), so entering one gets the `NavHost` default fade. |
| Unfiled (from Folders) | Crossfade, then rows creep up by about 25 px | The same crossfade. A second list emission after entry moves rows, and `animateItem()` in `DocumentsList.kt:202/234` animates that placement. |
| **A folder** (from the Folders hub) | **No transition: a one-frame swap.** The first frame shows the **wrong list** (the unfiltered documents). Rows then slide **up** about 400 px over about 350 ms into the folder's documents. Going back to the hub is also a one-frame swap. | A folder is not a navigation destination. `FolderHubActions.onFolderClick` sends `DocumentsAction.SetFilter(FolderFilter.Folder)` (`FoldersRootContent.kt:138`). `showFoldersRoot` turns false at once, while `DocumentsUiState.Success` still holds the hub's unfiltered documents. `Success` does not record which filter produced it. `DocumentsContentPages`' `AnimatedContent` is keyed on `contentState`, which stays `Success`, so nothing fades. When the folder's result arrives, `animateItem()` animates the difference between two unrelated lists. |

"From the top" was not reproduced in this run. By the code it is the same
mechanism in reverse: a header, hint or count row that arrives above the list
in a later emission pushes the rows down. For example, `listHeader(visible = ...)`
depends on the document count, and `OrganizationHint` and the OCR hint are
conditional rows. Which of these happens depends on the data, which is why the
effect varies.

## Decision proposed

One rule for every document list. A change of screen or filter is one
crossfade, and the list arrives at rest. Row motion is kept only for a change
inside the list being shown.

Out of scope:

- Making a folder a navigation destination. Changing routes is a protected area,
  and it would also change Back.
- Any new slide or direction.
- Detail's horizontal pair (`DocumentDetailTransition.kt`), which stays as it is.
- Start's dashboard reveal (`HomeDashboardSurfaces.kt` `slideInVertically`),
  which is not a list entry.

## Slices

### L1 - a list never shows another filter's result

- Add the producing filter to `DocumentsUiState.Success`. Use a small value
  such as `listKey`, built from `FolderFilter`, the quick filter, the category,
  the top-level mode and `forceDocumentList`. Set it in both `Success` builders
  in `DocumentsListStreams.kt` (about lines 173 and 273). This is UI state only:
  no Room, no migration.
- In `DocumentsSuccessContent` (`DocumentsScreenContent.kt`), when
  `success.listKey` does not match the binding's current key, keep the
  previous page instead of rendering `DocumentListSurface` with the stale
  documents. For a folder opened from the hub, that page is the hub. For the
  other cases, choose between holding the previous page and showing
  `LoadingContent` from what the code does; prefer holding the previous page,
  which needs no loader flash.
- Tests:
  - A JVM test that every `Success` carries the key of the filters it was built
    from.
  - A Compose or androidTest check that opening a folder never shows a card that
    is not in the folder. Seed one document outside the folder and one inside,
    and assert the outside card is never displayed after the click. Check it
    with a frame clock (`mainClock.autoAdvance = false`) or by observing the
    composition.
- Mutation: drop the key check, and the test must turn red.

### L2 - entering a list does not animate rows

- Key the list composable on the list key, at `DocumentListSurface` or
  `DocumentsList`, so that a new filter gets a new `LazyColumn`. Rows composed
  on its first pass do not animate. `animateItem()` stays for later changes of
  the same list: delete, move, a new scan, a reminder edited.
- Check that the key does not reset scroll where it must survive. Rotation and
  Back from Detail must keep the position, because Detail returns to the same
  key. Today, `layout.listState` is hoisted. If the key would reset it, key
  only the item animation instead, for example by passing a flag that turns
  `animateItem()` off until the first frame after the key changes.
- Tests:
  - Compose: open a list whose second emission adds a header, and assert the
    first card's top does not move.
  - Delete a card in the list, and assert the rows below still animate. The
    placement takes more than one frame.
- Mutation: remove the key, and the first test turns red.

### L3 - a folder opens and closes like the other lists

- Give the hub-to-folder change the same crossfade that the other lists get
  from `NavHost`. Either add the list key to `DocumentsContentPages`' target
  state, or wrap the Folders root and the folder list in their own
  `AnimatedContent` keyed on `showFoldersRoot` and the list key.
- Use the same duration and easing as the `NavHost` default. Measure that
  default first rather than assuming it: the default is a 700 ms fade, and
  around 300 ms was measured. Use a `BeamMotion` token.
- Reduced motion (`rememberBeamReducedMotionEnabled`) makes it instant.
- Back from a folder to the hub crossfades too.
- Do not touch the startup reveal path: `binding.startupReveal.pendingNow`
  must stay `None`.
- Tests:
  - Compose: hub to folder runs one transition, and the outgoing hub fades.
  - Reduced motion makes it instant.

### L4 - verification and docs

- Run the full `kotlin` and `ui` gates.
- Repeat the measurement on A065 with the same recipe and the same four
  screens, plus a folder:
  - Every entry must be a crossfade of the same length.
  - No frame may show a foreign list.
  - There must be no vertical row shift after an entry.
  - Deleting in a list must still animate.
- Then run Rafael's device QA blocks, one block per message with a code word:
  folder, Unfiled, Reminders, PDFs, delete inside a list, PL/DE at 200 %.
- Record the rule in `BeamDocs_UI_System.md` (motion) and the outcome here.
  Add one line to `BeamDocs_App_Flow.md` only if the folder's Back wording
  changes; it should not.

## Risks

- Holding the previous page while the folder's result loads may feel slow on
  a large library. Measure the gap between the click and the right emission
  in L1. If it is over about 150 ms, show the outgoing hub fading, never a
  spinner.
- Keying the `LazyColumn` can drop scroll and item state. L2 must prove that
  Back from Detail keeps the position. See
  `DETAIL_ENTRY_SMOOTHNESS_PLAN.md` for how Detail entry depends on a stable
  list.
- The `NavHost` default and `AnimatedContent` must not double-fade the
  DOCUMENT_LIST routes. L3 touches only the in-screen hub-to-folder change.

## Protected areas

Navigation routes, Back and the data model are unchanged. This touches motion
and the timing of list presentation on a primary workflow screen, which needs
Rafael's approval before L1.
