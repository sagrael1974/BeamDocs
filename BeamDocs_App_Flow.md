# BeamDocs App Flow

This file is the canonical workflow map for BeamDocs navigation and background
processes. Keep product decisions in `BeamDocs_Project_Memory.md` and execution
order in `BeamDocs_Roadmap.md`.

## Redesign Decisions

This file owns production navigation and workflow behavior. A redesign plan is
an implementation reference until its accepted decision is promoted here or to
`BeamDocs_UI_System.md`; it must not silently override an explicit current
decision in either owner document. Existing route/code names may still use
`Home`, `Folders` and `Settings`, but user-facing redesign copy uses `Start`,
`Foldery`, `Ulubione`, `Ustawienia`, `Nazwa dokumentu` and `Folder`.
Navigation v2 (2026-12-06, below) changes these tab labels per slice: S3
(implemented 2026-12-07) replaced `Foldery` with `Dokumenty` and renamed
`Ulubione` to `Ważne`; S4a (implemented 2026-12-07) replaced the `Ważne` tab
with `Terminy` and `Ustawienia` with `Opcje`.

**2026-09-06 design-consistency target (pending implementation):** the
navigation states in
[`docs/design/DESIGN_CONSISTENCY_TARGET_BOARD.md`](docs/design/DESIGN_CONSISTENCY_TARGET_BOARD.md)
and their delivery slices in
[`docs/codex/DESIGN_CONSISTENCY_PLAN.md`](docs/codex/DESIGN_CONSISTENCY_PLAN.md)
supersede only earlier shell directions that permit an icon-only destination
fallback. They do not supersede routes, selected-origin propagation,
scanner/import ownership, Settings root IA or any storage/security workflow.
Related historical plans are `VISUAL_NORM_ROLLOUT_PLAN.md`,
`SETTINGS_IA_PLAN.md`, `FOLDERS_REDESIGN_PLAN.md` and
`UX_AUDIT_FOLLOWUP_PLAN.md`; their non-conflicting completed decisions remain
in force.

**2026-09-24 fixed shell target (accepted direction, pending implementation):**
[`docs/codex/FIXED_SHELL_PREMIUM_POLISH_PLAN.md`](docs/codex/FIXED_SHELL_PREMIUM_POLISH_PLAN.md)
supersedes, as the target, Start's populated header scrolling with the list
(2026-09-16 follow-up) and the separately pinned Import/Search pill: Start
gets one fixed header outside the list that also carries the selection count
and clear. Top-level and nested list content ends above the whole measured
bottom shell instead of scrolling under it. Routes, tab order, selected origin,
Scan/import ownership, full-screen search and its Back behaviour, selection
mode and bulk actions are unchanged (Back and ESC in Search: superseded
2026-12-06 and 2026-12-17 by Rafael, Start / Home Route -> "Back, ESC and
focus in Search"). Stage 1 (fixed Start header) and stage 2
(fixed bottom shell) landed 2026-09-24; where the bottom-shell entries below
describe content under the shell or its edge fade, they are superseded. The
shell keeps its slot height while full-screen search hides it, so closing
search never moves the list. Scan floats above the tabs (not in a row of its
own) and is shown and enabled by the same rules as before; its long-press
Import PDF menu is unchanged. Stage 6 (2026-09-24): in a wide window of
compact height (a phone in landscape) the tabs and Scan move to a navigation
rail at the start edge; routes, tab order, reselect-Folders, selected origin,
Scan gating, the import menu and selection actions behave exactly as in the
bottom shell.

**2026-11-28 Redesign B (accepted by Rafael, pending implementation in work
order step 2):** the screens on the design canvas "BeamDocs - 3 kierunki",
page "B · Ekspresja", are the target look; visual values live in
`docs/design.md` -> Redesign B. Decisions that change a workflow rule are
recorded in their sections below with `supersedes 2026-11-28`:

- Start: permanent search field, bento tiles and an "Ostatnio dodane" heading
  replace the header search action, the due-date bar and the no-heading rule
  (Start / Home Route).
- Ulubione: filter chips are a new feature in the redesign (Ulubione).
  *(superseded 2026-12-06: the chips move to the Dokumenty filters, see
  navigation v2 below)*
- Szukaj: a one-line recognized-text snippet under a result whose match is in
  the recognized text (Start / Home Route, search bullet).
- Onboarding: three screens accepted as the direction, built only with the
  Free/Pro plan (First Launch / Welcome Value).
  *(withdrawn 2026-12-06: first run stays one screen, see First Launch /
  Welcome Value)*
- Group 2: wrong-password error inside the restore dialog (Settings; current
  since B4, 2026-12-21), tonal "Przywróć
  kopię zapasową" (current since B1, 2026-12-20), navy App Lock screen (current since
  C1, 2026-12-23), spinner
  inside "Utwórz kopię zapasową" (Settings; current since B3, 2026-12-21).

Not superseded: routes, tab order, selected origin, Scan/import ownership, the
full-screen search overlay and its Back behaviour (Back and ESC superseded
2026-12-06 and 2026-12-17 by Rafael, see "Back, ESC and focus in Search"),
selection mode and bulk actions, App Lock policy, backup/restore semantics and every storage or
security workflow. Each screen slice in step 2 plans its own details first.

**2026-12-06 navigation v2 (accepted direction, Rafael; pending work order
step 2 slices S2-S4):** from the canvas proposal "Start i nawigacja v2" (page
B, 2026-12-01) only two things are accepted:

- Tabs: `Start`, `Dokumenty`, `Terminy`, `Opcje` replace `Start`, `Foldery`,
  `Ulubione`, `Ustawienia`. Foldery become part of Dokumenty; Ulubione stop
  being a tab and become a filter in Dokumenty; Terminy (today the nested
  Przypomnienia list) gets its own tab in Ulubione's place. The exact
  localized wording of every new label is confirmed in the slice that
  introduces it.
- Start header: the BeamDocs mark replaces the word `Start` (S2, implemented
  2026-12-07: `displaySmall` 30/36, accessible name `BeamDocs`). The tab label
  stays `Start`.

Not accepted: a two-tile bento, a full-width navigation bar with a labelled
Scan above it, and the colour experiments. Start's content (slice 2.2) and the
2.3a pill bar stay.

Cutover per slice: S2 the Start header; S3 Dokumenty in place of Foldery; S4
Terminy in place of Ulubione, removal of the Ulubione tab and the `Opcje`
label. Until each lands, the routes, tab order, selected origin
(`DocumentListOrigin`), reselect, the navigation rail, the Przypomnienia
entries and the Foldery and Ulubione sections describe production and stay in
force. Routes are protected: S3 and S4 each record their own contract here
with `supersedes 2026-12-06` items and their own scope. The 2026-11-28
Ulubione filter chips move to the Dokumenty filters. Open until those slices:
what Dokumenty holds and its exact filter set (board B-Dokumenty-v2 is a
proposal: a `Wszystkie / Foldery` switch and filters Ulubione, Z terminem, Bez
folderu, Podpisane); whether Ulubione is renamed `Ważne`; what the Start
`Terminy` tile opens once Terminy is a tab (S4); what selected origin and Back
from the nested Przypomnienia list become (S3, S4). The reminder notification
keeps opening Document Detail over Start with its current gating; changing
that needs its own decision. The step 2 screens Foldery and Ulubione are not
built in Redesign B in their current shape. Until the Free/Pro plan (step 6),
Terminy works for everyone.

**2026-12-07 S3 implemented (Rafael "Tak, buduj S3"; supersedes 2026-12-06
for the Foldery tab and the open questions above):** the second tab is
`Dokumenty`; its root holds the switch `Wszystkie N / Foldery M` and the folder
hub as the `Foldery` segment. Contract: Folders -> Dokumenty below. The
filter set is `Ważne`, `Z terminem`, `Bez folderu`. `Podpisane` is not built:
the list has no authoritative signed status (Fill and sign saves a revision of
the same document), and a later plan defines one. Ulubione is renamed `Ważne`
everywhere (Rafael: "lepiej ważne niż ulubione, uważam jest to bardziej
profesjonalne"), values only; keys and code names (`favorites`, `isFavorite`,
`Routes.FAVORITES`) stay, and the star icon stays until S3-B. Routes, enums and
`DocumentListOrigin.Folders` keep their names. The Redesign B look of the whole
tab is the separate slice S3-B.

**2026-12-07 S4a implemented (Rafael D1-D4: "ok pasuje", "niech będzie
terminy"; split into S4a and S4b: "Tak, dwie części"; supersedes 2026-12-06
for the Ulubione tab and the open questions above on the Start `Terminy` tile
and the nested Przypomnienia list):**

- Tabs in order `Start`, `Dokumenty`, `Terminy`, `Opcje`, bar and rail. The
  ordered set is declared once, by the entry order of `BottomDestination`
  (`navigation/BottomShellState.kt`); the bar and rail list
  (`bottomDestinations`) and `topLevelRoutes` derive from it.
- The `Ważne` tab is removed (route `favorites`, its root screen, its own
  search and its empty state). The favorite flag, the `Ważne` chip of
  Dokumenty, the card and Detail menu actions and the backup of the flag are
  unchanged.
- Terminy is a top-level tab on route `dueDates` (label
  `reminders_screen_title`, the due-date icon in both states). Its root header
  is the shared tab-root header without a back arrow. The nested route
  `documents/reminders?origin=` is removed. Contract: the Terminy paragraphs in
  PostScanReview.
- One tab-switch owner: the bar, the rail and the Start `Terminy` tile call the
  same switch (`switchShellTab` through `navigateToShellDestination`,
  `navigation/AppShellChrome.kt`; the tile reaches it through
  `AppNavHostCallbacks.onTopLevelDestinationSelected`). The tile is its only
  in-content caller; it opens the Terminy tab exactly as the tab does and
  restores Terminy's saved stack (`restoreState`), with the Start entry kept
  below.
- The Foldery hub has no `Terminy` shortcut (D2); `Bez folderu` stays.
- Origin key `favorites` is replaced by `dueDates`, used by the Terminy empty
  state's "all documents" list: Terminy stays lit and Back returns to the
  Terminy root.
- The settings tab and screen title read `Opcje` (key `options`, see
  Settings). System Back on the idle Terminy root follows the rule for every
  tab other than Start, unchanged by this slice: see "Back on a tab root"
  below (corrected 2026-12-07 by S4b; the statement written here on
  2026-12-07, "the task moves to the background", is not what the app does).

**2026-12-07 S4b, Back on a tab root (Rafael D5: "wstecz nie powinno raczej
zamykac aplikacji co nie?"; variant M approved, "Wariant M": the app already
meets D5 on idle tab roots, so no behaviour changes and this contract records
what it does).** Measured 2026-12-07 on BeamDocs_D2 (API 33) and BeamDocs_D1
(API 34), key-event Back, idle roots, then again on D2 with a build of the S4b
head commit (PR body).

- *Purpose:* Back on the idle root of a tab other than Start never leaves the
  app; it returns to Start.
- *Invariants:* (1) on the idle root of `Dokumenty`, `Terminy` or `Opcje`,
  Back shows Start and the app stays in front; the navigation host pops the
  tab's entry, so the back stack holds one Start entry. (2) The tab's state is
  not saved by that pop: its next visit opens it fresh (the Dokumenty chip
  measured on D2; segment and scroll follow from the pop); a tap on Start instead keeps the tab's state for the next
  visit (`switchShellTab` saves it). (3) Back on idle Start: nothing in the
  app takes it, the platform leaves the app (measured on D2 and D1; the
  instrumented test covers only the shell's handlers and the host). (4) A predictive Back gesture on a
  tab root is driven by the host, which composes Start under the finger:
  measured with dispatcher-driven gestures on D1, Start over an empty library
  reports its empty welcome while the tab is still the committed entry and a
  cancel does not take the report back, so the shell's
  `homeEmptyWelcomeVisible` stays set until the next route change
  (`ScanFlowEffects.kt`) and Scan is hidden on that tab meanwhile (a known
  defect, queued, not fixed); Start does not claim the shared documents state
  before a commit, so the idle Dokumenty root keeps its rows, filter and
  ownership after a cancel. (5) The shell's handler that moves the task to the
  back (`ShellBackHandlers`, handler (3), `AppShellEffects.kt`, from the
  2026-08-22 baseline) is composed before the host, so on an idle tab root the
  host's handler outranks it. It still takes Back while the scaffold is inert
  for the external scanner (launched or awaited): the host's handler is then
  disabled and handler (3) stays enabled on a tab other than Start, so Back
  in that window moves the task to the background (observed from code, not
  measured; queued for a decision). The statements written 2026-12-06/07 that
  Back on such a tab root moves the task to the background were never what
  the app did on an idle root.
- *Consumers:* the navigation host (owner of the pop; no shell rule), the tab
  switch `switchShellTab` (saves and restores tab state, the contrast in
  invariant 2), `ShellBackHandlers` (handlers composed before the host), the
  shell's empty-welcome flag (invariant 4).
- *Tests per invariant:* (1) and (3)
  `ShellTabSwitchInstrumentedTest.backOnAnIdleTabRootReturnsToStartAndTheAppStaysInFront`
  (red with the shell's handlers composed inside the tab instead of before
  the host; the test composes its own host in `NavGraph`'s order, so a
  reorder in `NavGraph.kt` itself is not detected); (2)
  `ShellTabSwitchInstrumentedTest.aTabLeftByBackOpensFreshButATabLeftByTheStartTabKeepsItsState`;
  (4) `TabRootBackGestureInstrumentedTest` (records the measured results);
  (5) `TopLevelNavigationContractTest` "move task back handler is enabled only
  on top level routes other than Start" (the predicate only); the scanner
  window: none.

## Core Loop

```text
First launch: App Lock -> Poznaj BeamDocs -> Start
Start -> Scan / Import -> PostScanReview -> Save -> Start
Start / Dokumenty / Terminy -> Document Detail -> Open / Share / Sign / Organize
Opcje -> Appearance / Language / Privacy / Data & Backup / Signature / Free & Pro / Pro
```

BeamDocs should feel like a fast local document desk. The primary Start action
is normal scanning. PDF import is secondary. Signing is an explicit document
action, not a question asked during every normal scan.

The loop above is production. Navigation v2 (Redesign Decisions, 2026-12-06)
changed its third and fourth lines: S3 replaced `Foldery` with `Dokumenty`
and S4a replaced the `Ważne` tab with `Terminy` and `Ustawienia` with `Opcje`
(both 2026-12-07).

## Navigation Map

```mermaid
graph TD
    Home["Start / Home route"]
    Welcome["Poznaj BeamDocs"]
    Scanner["ML Kit Document Scanner"]
    Import["PDF Import Picker"]
    SaveDoc["Create PendingScanSession + finalize hidden row"]
    Ocr["WorkManager OCR"]
    Review["PostScanReview"]
    Detail["Document Detail"]
    Folders["Dokumenty: Wszystkie / Foldery"]
    BulkActions["Selection / Bulk actions"]
    Reminders["Terminy tab / due dates list"]
    Sign["Sign Document"]
    SignedCopy["Save signed copy"]
    Settings["Opcje"]
    Backup["Data & Backup"]
    SignatureSettings["Signature Settings"]
    SignatureSource["Signature draw / scan / photo"]
    Privacy["Privacy"]
    Paywall["Paywall"]

    Welcome -->|"Zacznij za darmo marks seen"| Home
    Home -->|"Right-side Skanuj action"| Scanner
    Home -->|"Skanuj long-press: Importuj PDF menu item"| Import
    Home -->|"Open document"| Detail
    Home -->|"Long-press document: multi-select"| BulkActions
    Home -->|"Terminy tile: same tab switch as the bar"| Reminders
    Home -->|"Bottom nav: Dokumenty"| Folders
    Home -->|"Bottom nav: Terminy"| Reminders
    Home -->|"Bottom nav: Opcje"| Settings
    Home -->|"Pro-gated action"| Paywall
    Folders -->|"Open unfiled or folder"| Folders
    Folders -->|"Open document"| Detail
    Folders -->|"Create / rename / delete folder"| Folders
    Home -->|"Card menu: Sign opens Detail with signing armed"| Sign
    Folders -->|"Card menu: Sign opens Detail with signing armed"| Sign

    Scanner -->|"Cancelled"| Home
    Scanner -->|"Success"| SaveDoc
    Import -->|"PDF selected"| SaveDoc
    SaveDoc --> Review
    Review -->|"Save document commits hidden row"| Ocr
    Ocr -->|"status + text + smart metadata"| Detail

    Review -->|"Preview / Share / Add details / Print"| Review
    Review -->|"Discard pending scan"| Home
    Review -->|"Save document"| Home
    Review -->|"Save and sign"| Sign
    Review -->|"60-document capacity reached"| Paywall

    Reminders -->|"Open reminded document"| Detail
    Reminders -->|"Card menu: edit due date"| Detail
    Reminders -->|"Delete reminder"| Reminders
    Reminders -->|"Empty state: all documents, Terminy lit"| Reminders
    Reminders -->|"Right-side Skanuj action"| Scanner

    Detail -->|"PDF workspace"| Detail
    Detail -->|"Overflow: Open externally"| Detail
    Detail -->|"Share"| Detail
    Detail -->|"Rename / Move / Delete"| Detail
    Detail -->|"Overflow: Move / Document info"| Detail
    Detail -->|"Sign document"| Sign
    Detail -->|"Premium action blocked"| Paywall

    Sign -->|"Save signed copy"| SignedCopy
    SignedCopy --> Detail
    Sign -->|"Cancel / Back"| Detail

    Settings --> Privacy
    Settings --> Backup
    Settings --> SignatureSettings
    %% Settings has no entry point to "BeamDocs Free i Pro" (observed 2026-12-19); decision in step 6 of `docs/codex/WORK_ORDER_PLAN.md`
    SignatureSettings -->|"add / replace: draw, scan or photo"| SignatureSource
    Settings -->|"Free: upgrade / restore Pro"| Paywall
    Privacy --> Settings
    Backup --> Settings
    SignatureSettings --> Settings
```

The map shows production. Navigation v2 (Redesign Decisions, 2026-12-06)
changed it per slice: S3 replaced the Foldery destination with Dokumenty
(2026-12-07; the Foldery edges are the `Foldery` segment), S4a replaced Ważne
with the Terminy tab in place of the nested Przypomnienia list (2026-12-07; no
Foldery shortcut edge, the Start tile edge is the tab switch).

## Screen Roles

### Cold Start Reveal

A cold start shows the system splash, then the first screen at rest. The
splash lifts once, and never comes back, at the first of these
(`startupRevealDecision`, `navigation/StartupReveal.kt`):

1. the cap has passed and the list on screen has placed its result: Start with
   thumbnail placeholders that fill in on their own (`CAP_THUMBNAILS`)
2. App Lock or the welcome flag still unknown: hold, up to 3000 ms from
   `onCreate` (`CAP_STARTUP_STATE`)
3. the 900 ms cap from `onCreate` has passed: whatever the shell shows,
   usually the Start skeleton (`CAP_LOADING`)
4. App Lock is locked: the lock overlay, with Start not composed under it
5. a scan or import is running: its screen
6. Welcome, or any other route once the navigation host shows nothing else
   (a reminder opening Detail over Start lifts on Detail, not on Start loading
   under it)
7. Start or Dokumenty have placed their result and every card on the
   first screen shows its final thumbnail - no thumbnail, an image loaded or an
   image failed (`READY`)

Since S4a (2026-12-07) the Terminy tab resolves as any other route (item 6):
it does not report readiness through `DocumentsRoute`, as the nested
Przypomnienia list did not, and it does not count for the startup-maintenance
dwell, which runs on the next eligible dwell on Start or Dokumenty.

A pending reminder deep link holds until its navigation happens. Readiness only
counts from the back-stack entry on screen, so a report from another entry or a
previous activity does not lift the splash. A rotation or recreation gets a new
gate; the system shows no splash then and the gate holds at most one frame.

Under the splash the shell and Start enter at rest: the bottom bar and Scan
snap, `Loading` to result has no fade and the empty-Start welcome skips its
entrance. Work that used to start after Start's first frame, such as
`prewarmFullLibraryState()`, starts one frame after the reveal. A host without a
splash (tests) reveals at once (`NO_SPLASH`).

### First Launch / Welcome Value

First launch may show `Poznaj BeamDocs` before Start:

- App Lock has priority; locked or initializing state must not render Start or
  the welcome screen underneath
- wait for the persisted welcome flag before composing the main document list
- CTA writes the first-run flag only after a deliberate click, then navigates to
  Start with the welcome route removed from back stack
- Back on first-run moves the task to the background and does not mark the flag
  as seen
- `settings/freeProInfo` (`BeamDocs Free i Pro`) is registered, but nothing in Settings navigates to it
  (observed 2026-12-19); decision in step 6 of `docs/codex/WORK_ORDER_PLAN.md`. That variant only closes/navigates back and does not write the first-run flag
- the screen explains the core benefits, local processing/privacy, Free up to
  60 saved documents and Pro as unlimited capacity; the complete feature list
  sits behind a labelled disclosure, collapsed on first run and expanded from
  Settings, and expanding it neither marks first run as seen nor navigates; it
  must not launch purchase or Google Play Billing work
- **Supersedes 2026-11-28 (Rafael, 2026-12-06): first run stays one screen.**
  The accepted direction of three explanatory screens (canvas
  B-Onboarding-1/2/3, to be built with the Free/Pro plan) is withdrawn:
  tutorials do not improve task results and are skipped (NN/g), so the effort
  goes into the empty Start instead. The boards stay on the canvas, unused.
  Every rule above stays in force; a later onboarding change still needs its
  own plan and explicit scope (flag, Back, Settings entry, localization keys).

### Start / Home Route

- **2026-12-06 navigation v2 (accepted; slice S2 implemented 2026-12-07,
  Rafael):** the header shows the BeamDocs mark in place of the `Start` title;
  `Dodaj plik`, the search field and the rest of the 2.2 contract stay,
  including the screen heading exposed to accessibility services and the 20 dp
  compact title inset (D1). The mark is the existing `BeamDocsWordmark` in the
  B `displaySmall` style (Bricolage 800, 30/36 sp): "Beam" in the text colour,
  "Docs" in the primary accent. Its accessible name is its visible text,
  `BeamDocs` (no new string); under the selection count it stays in place,
  invisible and out of semantics. The tab label stays `Start`. Detail:
  `BeamDocs_UI_System.md` -> 2026-12-07 Start header mark. Changing the inset
  still needs an explicit decision.
- **Supersedes 2026-11-28 (Redesign B, Rafael; implemented in step 2 slice
  2.2 `redesign-b-start-structure`, decisions D1-D5 below, Rafael
  2026-11-30):** populated Start becomes, top to bottom: the
  `Start` title (the BeamDocs mark since S2) with a tonal `Dodaj plik` (import) action in the header; a
  permanent full-width search field (`Szukaj w tytułach i tekście`); a bento of
  tiles - `Ostatni skan` (the newest committed document, opens it; whether an import counts is
  settled in the Start slice), `Terminy`
  (due-date count; since S4a it switches to the Terminy tab through the same
  tab switch as the bar, restoring Terminy's saved stack), `Na tym telefonie` (count of saved
  documents) and `N dokumentów bez folderu` (opens the unassigned list); then
  an `Ostatnio dodane` heading with a `Wszystkie` link above the recent rows.
  This replaces three bullets below, each marked: the header search action,
  the single-line due-date bar (its two supersedes entries) and the
  no-recent-heading rule. Unchanged: tapping the search field opens the same
  full-screen search overlay; Scan and Import stay owned by the shell and the
  header; `Terminy` counts the same set the bar counted (Design Slice 12
  rule) and stays an aggregate and an entry, never a list - the canvas text
  `w tym tyg.` is a label to settle in the Start slice, not a new count rule;
  the number of inline recent rows and the `Wszystkie` target keep the top 7 /
  `documents/list/all` rule unless the Start slice decides otherwise. The
  bento is not the removed carousel or trust card, and the "no folder/filter
  chips on Start" rule stays.
  - Contract (2.2). Purpose: Start leads with the BeamDocs mark, one import action,
    one search entry and whole-library facts before the recent rows.
    Invariants: (1) the header (the BeamDocs mark, `Dodaj plik`, search field) is fixed
    outside the list and does not move when the list scrolls; `Dodaj plik`
    runs the existing import with the existing enabled state; the field opens
    the existing Search overlay (same scope, Back, rotation and query reset).
    (2) In selection the header shows the count and Clear, the field stays in
    place disabled, and every tile is shown without an action. (3) D2:
    `Ostatni skan` is the newest committed document whose `sourceType` is
    `scan`, by `createdAt` (a scan restored from a v4 archive keeps `scan` and
    counts; imports and legacy `restore` rows do not); it shows the name, the
    folder chip (the cards' unfiled label `unfiled_documents`, `Bez folderu` (`Nieprzypisane` until 2026-12-07), when unfiled), `N stron · <day heading label>`
    and opens Detail; no scan, no tile, and the right column takes the full
    width. (4) D3: `Terminy` shows the reminder summary count (Later
    included) and the most urgent due date in the document card's words
    (`deadlineWords`: overdue + date, today, tomorrow, compact date with the
    year in another year); it opens Terminy. (5) `Na tym telefonie` is
    the committed document count, not a button. (6) `N dokumentów bez
    folderu` counts the committed documents in no folder over the whole
    library and opens `documents/list/unassigned` from Start. (7) A tile with
    nothing to show is absent; from font scale 1.5 the bento is one column.
    (8) D5: the recent section shows 6 rows; `Wszystkie` appears from 7
    committed documents and opens `documents/list/all`. (9) D1: on compact
    widths the titles (the BeamDocs mark, `Ostatnio dodane`) sit 20 dp in and the field,
    bento and rows 16 dp; medium and expanded keep the screen padding.
    Consumers: `DocumentsScreen`, `HomeRootContent`, the action dispatcher
    (unchanged), the Search overlay, Terminy, the unassigned and all
    lists. Tests: (1, 2) `HomeStartHeaderInstrumentedTest`; (3, 6) the Room
    reads in `DocumentsDaoPendingVisibilityTest` and the stream in
    `HomeStartBentoStreamTest`; (3-5, 7) `HomeBentoInstrumentedTest`,
    `HomeBentoModelTest`; (8) `HomeBentoModelTest` (D5); (9) observed on the
    AC8 Compose captures, held by `homeStartInsets`.
- **2026-11-28 Szukaj snippet (Rafael):** a search result whose match is in
  the recognized (OCR) text, not the title, shows one line of that text with
  the match highlighted; a title match shows no snippet. The text is local and
  rendered only in the results list; it must never be logged and follows the same
  App Lock and secure-window rules as the rest of the list. Whether the
  snippet is Free or Pro is decided by the Free/Pro plan.
  **2026-12-19 Search match (szukaj-b P5; Rafael 2026-12-17 table D1-D7,
  build Rafael 2026-12-19).** Purpose: in Search results the title shows
  every occurrence of every query word it contains highlighted, and a
  result whose query word is missing from the title but found in the
  recognized text shows one line of that text with the match highlighted.
  Invariants: (1) Which documents are found, their order and the folder-name
  ranking do not change; query words are split as `DocumentSearchMatcher`
  splits them. (2) Positions come from the original text on the matcher's
  normalization ("zolc" highlights "żółć" whole, "l" matches "ł"); each
  range covers whole original characters. (3) The line, by where each query
  word is found: title only, or title and text: none (Rafael 2026-11-28);
  text, not title: yes (Rafael 2026-11-28); folder or category only: none,
  no highlight; one word in the title and another only in the text: yes,
  for the word missing from the title (D6, Rafael 2026-12-17); a word
  missing from the title, found in the text and in a folder or category:
  yes (literal reading of 2026-11-28). Default to confirm with Rafael:
  with several query words missing from the title, the line is placed at
  the earliest occurrence in the text of any of them, every occurrence of a
  missing word inside the shown line is highlighted, and words the title
  contains are not highlighted in the line. (4) One line: line breaks and
  repeated spaces become one space, "…" where text is cut; words before the
  match are dropped first; a match wider than the line starts at the line's
  start and ends in "…". (5) Hosts (D5, Rafael 2026-12-17): the Search
  overlay on Start and on Dokumenty, the search inside a folder and nested
  lists; cards outside Search (Start's recents, `Wszystkie`, folder lists
  without a query, Terminy) never get a highlight or a line. (6) Identity:
  the match travels beside the documents, never as a field of
  `DocumentUiModel`, tagged with the Search session, the query revision and
  the result scope (`DocumentsResultIdentity`); it is shown only while
  Search is open with that exact query and all three equal the current
  ones, so it is never stale. (7) The recognized text and the line are
  never in a `toString`, saved state or a log; nothing is stored or sent.
  (8) Visible to everyone (D7) until the Free/Pro plan decides. Consumers:
  the search hosts only (`DocumentsListStreams` for Start, folder and
  nested search; `FolderHubSearchStateHolder` for Dokumenty); the shared
  card's other callers are unchanged. (observed) A failing read in
  Dokumenty's document search is not caught today: it escapes the
  ViewModel scope and the last completed result stays on screen; P5 keeps
  that behaviour and only withdraws the last result's match before the
  failure passes on, so no stale line is drawn. On Start a failing read
  shows today's error and no match. Tests per invariant: (1, 2)
  `DocumentSearchMatchFinderTest`, `DocumentSearchOracleTest`; (3, 4)
  `DocumentSearchMatchFinderTest`, and the width cutting on the card
  `DocumentCardSearchMatchFitInstrumentedTest` (PL, DE, long token, mixed
  script at 100/150/200 %); (5) `SearchMatchHostsInstrumentedTest`
  (`p5Ac3TitleHighlightAndTextLineOnEveryHost`, every host, light and
  dark), `DocumentCardSearchMatchInstrumentedTest`
  (`anOrdinaryCardShowsAndSpeaksNoLineAndNoHighlight`, contrast, spoken
  once); (6) `DocumentSearchMatchStreamsTest` (both streams: late result,
  clear, close and reopen, other folder, failing read, cancellation) and
  `SearchMatchHostsInstrumentedTest`
  (`p5Ac4NoLineAfterClearCloseReopenAndReturnFromDetail`,
  `p5Ac4TheSameQueryInAnotherFolderDrawsNoLineOfTheFirst`); (7)
  `DocumentSearchMatchPrivacyTest` (`toString` of every state and binding
  type, `DocumentUiModel` included), `DocumentSearchMatchStreamsTest`
  (Dokumenty's saved state holds the query, never the text) and
  `SearchMatchPrivacyInstrumentedTest` (logcat and saved state on Start);
  App Lock and secure window unchanged, pinned by `BeamSecurityPolicyTest`.

Start is the scanner hub and first screen:

- expose scan through the separate right-side `Skanuj` action beside the
  bottom-navigation pill
- keep tap on `Skanuj` as immediate normal scan; a long-press opens an anchored
  import menu and PDF import starts only after the user taps `Importuj PDF`
  inside that menu
- make the long-press import path discoverable through empty Start's secondary
  `Importuj PDF` action, contextual overflow where a list/context menu already
  makes sense, a custom accessibility action on `Skanuj`, a one-time coach mark
  after the first successfully saved scan and a Settings/help fallback for
  adding a file from the device
- expose search as a header action, not a permanent full-width search row
  (*superseded 2026-11-28 as the target by Redesign B, see the first bullet*)
- keep populated Start free of folder/filter chips; folder navigation and
  folder management belong to Foldery
- show recent documents as the main content in the current vertical list
  baseline
- treat `Ostatnie` / recent documents as the newest committed documents, not a
  7-day date filter: Start shows the top 6 inline (D5, slice 2.2), while
  `documents/list/recent` shows the top 10 newest documents
- use `documents/list/all` for Home `Wszystkie` when 7 or more committed
  documents exist (D5, slice 2.2); this is a drill-down list entry, not an in-place
  Home quick-filter mutation
- do not show a recent-documents heading or duplicate in-content quick actions
  on populated Start; Scan and Import are owned by the shell/top affordances
  (*heading part superseded 2026-11-28 as the target by Redesign B; the bento
  tiles are entries and counts, not duplicate quick actions*)
- do not reintroduce the removed carousel, encryption/trust card or global
  gradient without a new explicit product/design decision
- **supersedes 2026-08-30** (*superseded 2026-11-28 as the target by the
  Redesign B `Terminy` tile; the count rule below carries over to it*) -
  Start shows a single-line due-date summary bar:
  a bell, the count of active (overdue plus upcoming) due dates, the most urgent
  one's status and compact date, and a tap into the full list. The earlier rule
  read `do not show the overdue/upcoming saved reminder widget on Start; saved
  reminders are an organization concern owned by Foldery`. What that rule
  forbade - a card section repeating documents Start already lists - still
  stands, and the bar is deliberately not it: every document with a due date
  already carries its pill in the recent list, so a second card would show the
  same document twice on one screen. What changed is the entry point. With the
  Foldery shortcut as the only way in, seeing what was due meant leaving the tab
  you were on, and Start rendered no signal that anything was due at all. The
  count must come from every active due date, never from the capped home
  preview list
- **supersedes 2026-09-10 (Design Slice 12)** - the bar's count and its most
  urgent due date read one set: the committed reminders the full Przypomnienia
  list shows (the same list the Foldery shortcut counts), `Later` included. The
  earlier count was overdue plus upcoming only, so Start and Foldery showed
  different numbers for the same data and a library with only later due dates
  showed no bar at all. The first line reads `Przypomnienia · N`; the second
  names the most urgent due date - `Po terminie · <date>`, `Najbliższy termin:
  dziś` / `jutro`, or `Najbliższy termin: <date>`. Urgency order (overdue, then
  upcoming, then later, each by date), status thresholds, schedules and
  notifications are unchanged
- do not turn that bar (or, from Redesign B, the `Terminy` tile) into a list:
  no reminder rows, no document cards and no
  per-reminder actions on Start. It is an aggregate and an entry, nothing more
- use the bottom-navigation pill order `Start`, `Dokumenty`, `Terminy`,
  `Opcje` (S3 and S4a, 2026-12-07; was `Start`, `Foldery`, `Ulubione`,
  `Ustawienia`), with a separate right-side `Skanuj` action; only the four
  destinations are selectable
- **supersedes an icon-only destination fallback:** normal shell composition
  visibly labels all four destinations and keeps Scan separate. At narrow
  widths or large text, the shell uses only its measured, all-labelled layout
  (slice 2.3a, `docs/design.md` -> Large font): Scan beside the pill while
  every label fits on one line, otherwise - and always from font scale 1.5 -
  Scan above a full-width pill, with the tabs in two rows when even that does
  not fit; it must not hide a destination, clip a label or change
  selected-origin behavior
- keep normal scan as a one-tap right-side shell action when the top-level
  shell is visible; `Skanuj` is not a route, not a tab and not selected
- **supersedes (2026-09-21) the empty-Foldery hide:** `Skanuj` shows on Start,
  Foldery (with or without custom folders - a scan lands in `Bez folderu`),
  Terminy (Ulubione until S4a) and the document lists nested under them. It is
  absent on `Opcje`, which is not a document surface (M3: a FAB is the screen's
  primary action), and on the first-start Home welcome, which has its own large
  scan button. The shell keeps the action's slot on every tab so the navigation
  bar never changes height. Owner: `shouldShowEmbeddedScanAction`.
- keep full folder management in Foldery
- keep signing contextual, not as a competing Home dock action
- keep Start lighter than Foldery, but preserve saved-document basics: tap
  opens, long-press enters multi-select, and the three-dot menu opens
  single-document actions such as sign, share, move, favorite and delete
- **2026-09-15 pending list-presentation contract:** Start, list/folder,
  Favorites, search and Reminders consume one saved-document card structure.
  Only added-date ordering receives ordinary day headings; search follows its
  actual result order (the search overlay draws no headings since `szukaj-b-screen`,
  2026-12-17: see "Search in Redesign B" below), while Reminders retain their due-status groups. These
  headings are presentation after filtering and limits, not navigation or a
  changed sort policy. The nested/top-level shell continues to own selection,
  Scan visibility and origin; it provides measured lower clearance so content,
  empty states and snackbars remain reachable above the controls. Details:
  `docs/codex/PDF_LIST_VISUAL_POLISH_PLAN.md`.
- **Supersedes 2026-09-16 for the pending document-list/naming follow-up:**
  Start's populated content will scroll as one list with the top header,
  reminder summary, section header and cards; empty Start stays unchanged.
  Search and selection controls remain available in their existing pinned
  ownership. A compact Import/Search overlay may appear only after the normal
  header leaves the viewport and must not shift content or alter routes. The
  shared card and signed-copy title contracts are documented in
  `docs/codex/DOCUMENT_LIST_POLISH_AND_NAMING_PLAN.md`.
- **Supersedes the 2026-09-16 overlay-after-scroll wording (Rafael,
  2026-09-16; target superseded 2026-09-24 by the fixed Start header):** Start's Import/Search pill stays pinned at the header's
  resting position from the first frame; the header only reserves its space,
  so scrolling never swaps one copy for another.
- **Supersedes the inline search rows of Start, Ulubione and Foldery (Rafael,
  2026-09-16):** the search action on those three roots opens one full-screen
  search overlay that expands from the top-end search action and covers the
  tab, its header included. It is a layer inside the documents screen, not a
  route and not a dialog. Back and ESC follow the one search rule below
  ("Back, ESC and focus in Search", szukaj-b P4; supersedes "Back first
  releases the focused field", Rafael 2026-12-06 and 2026-12-17); the close
  arrow closes and clears the query at once. A
  non-empty query that survives a rotation keeps the overlay open. The bottom
  navigation and Scan hide while it is open; document selection inside the
  results keeps the selection bar. Each tab keeps its search scope: Start all
  saved documents; Dokumenty (both segments, since S4a, which removed Ulubione)
  custom folders plus the documents search and `Create folder` from an empty result, which closes the
  overlay and scrolls the root to the new folder. A blank query shows no
  results. Nested document lists keep their search top bar; a folder list
  keeps its position after it (Folders -> Dokumenty -> "Folder interior
  (S3-B3c)", item 7). Delivery:
  `docs/codex/DOCUMENT_LIST_POLISH_AND_NAMING_PLAN.md`.
  - **Search in Redesign B (szukaj-b P2, Rafael 2026-12-17, "Buduj P2"; the
    board wins).** *Purpose:* the overlay renders B: one field look, flat
    results with their date, a count line and the board's no-results block.
    *Invariants:* (i) the result set and order are unchanged: Start under
    every sort, Dokumenty newest added first; the overlay only drops the day
    and "undated" headings (supersedes the headings above for the overlay).
    (ii) Each card shows the date the list is sorted by: the document date
    under the two document-date sorts (its own calendar day, never shifted by
    the zone; none without one), the date added in the local zone under every
    other sort, under Recent and always in Dokumenty; decided once beside
    `relativeDayOf` (`DocumentListItems.kt`). (iii) A count line ("3
    dokumenty", `folder_document_count`, a heading) stands above the documents,
    in Dokumenty after the folders instead of a "Dokumenty" heading; none at 0.
    (iv) "Brak wyników dla: …" and, in Dokumenty, "Utwórz folder „…”" belong
    to the query they were computed for: after a newer keystroke the old block
    and button are gone until the new result; loading, error, one character and
    searching never show them. The overlay has no "clear search" link (the X in
    the field clears). (v) The create-folder chain is unchanged. (vi) Nested
    search keeps its headings, its empty state with its link, and no date.
    *Consumers:* `DocumentsSearchOverlayHost` (Start),
    `FolderHubSearchRows.kt` (Dokumenty), the shared field
    `TopLevelInlineSearchRow` (also nested search). *Tests:*
    `SearchResultItemsTest`, `BeamScreenRegistryTest`,
    `DocumentsStartBInstrumentedTest`, `DocumentsDokumentyBInstrumentedTest`.
  - **Back, ESC and focus in Search (szukaj-b P4).** Two decisions, both by
    Rafael: **2026-12-06** ("Poprawki przepływu" item 7, "Search Back in two
    presses"; supersedes the 2026-09-16 rule "Back first releases the focused
    field"): the separate release-focus step is gone; with the keyboard up an
    open search closes in two presses, with it hidden in one. **2026-12-17,
    "Klawiatura wszędzie"** (scope rev 2.2; supersedes "selection before
    keyboard"): the order keyboard -> selection -> close holds for Back and ESC
    on every host. Measured reason: on D2 (API 33) only Back on Start cleared a
    selection first; the nested list, the folder interior and every ESC were
    already keyboard first. *Rule:* one press of Back or one ESC key-down is
    exactly one step; the first true row decides: (1) a dialog, sheet or menu
    above Search -> its own handler, Search keeps everything; (2) the keyboard
    is visible while a search is open (also with documents selected) -> the
    keyboard hides; Search, query, field focus and selection stay; (3)
    documents are selected (Start, nested list) -> the selection clears, Search
    and query stay; (4) a search is open -> it closes and clears its query, the
    list underneath keeps its position; (5) Search closed -> today's root or
    nested Back, ESC does nothing new. The next Back after a close is today's:
    Start leaves the app, Dokumenty returns to Start, a folder to the hub or its
    origin, a nested list to its origin. *Owner:* `inlineSearchBackStep`
    (`InlineSearchBackHandler.kt`, inputs keyboard visible, selected, open);
    the overlay handlers, the nested bar's handler and the selection handler
    (registered last, so it asks the rule with the open search as input) all
    call it (`DocumentsScreenBackHandlers`). The keyboard is read from the
    window's insets at the moment of the press, because a handler enabled while
    the keyboard is up receives Back before the IME (Start's selection, M5).
    After a hide the handler counts the keyboard as gone until the first layout
    without it (`KeyboardHideRequest`), so a second press in that time is not a
    second hide. Each state owner has one close that the arrow, Back and ESC
    share: `InlineSearchBinding.onClose` for the overlays,
    `closeListSearch` for the nested bar. *ESC:* `searchEscapeKey` on the
    documents screen hands the key-down without repeat to the Back dispatcher,
    so ESC is the same one step; while Search is open every ESC event is
    consumed, so the platform never adds a fallback Back; repeat and key-up add
    nothing; with Search closed the key passes untouched. *Focus after a
    close:* a close by key (Back, ESC, or the arrow pressed with a key) while
    the window is in keyboard mode focuses the control that opened Search
    (Start's field, Dokumenty's Search button, the folder bar's and the nested
    list's Search button; `SearchFocusReturn`, `rememberSearchOpenerFocusRequester`);
    after a touch close nothing is focused, as before. Opening a folder or
    creating one from Search is a navigation (`SearchClose.Navigation`), not a
    return: no focus is sent. A return no opener takes within three frames (the
    opener is gone, a folder became empty) is dropped, and every open drops an
    old one. Start's loading and loaded header are one `HomeTopBar` call, so the
    field and its focus survive Start's reload after a close. *Nested bar
    state:* the nested list's search bar keeps an `InlineSearchState` with the
    overlays' `Saver`: it asks for focus on open, and after a restore only if
    its field had focus; after a return from Detail the keyboard stays hidden.
    Changed, observed before: a rotation with nested Search open and the focus
    outside the field used to give the field focus and bring the keyboard up;
    now nothing takes focus, as on the overlays (proven with
    `StateRestorationTester` only). *Observed platform facts, not rules:* two
    quick Back key events with the keyboard up are both taken by the keyboard;
    ESC closes a dialog above Search but not a sheet; ESC with nothing focused
    does nothing; Search opened by touch with nothing typed on hardware keys and
    closed by a key leaves nothing focused (the window is still in touch mode at
    the close, so the keyboard-mode rule does not apply). *Tests:*
    `InlineSearchBackStepTest`, `SearchFocusReturnOpenTest`,
    `SearchBackKeyHostsInstrumentedTest`, `SearchBackKeyHostedInstrumentedTest`,
    `SearchFocusReturnInstrumentedTest`,
    `StartSearchKeyCloseReloadInstrumentedTest`, `InlineSearchFieldInstrumentedTest`,
    `SearchCloseOffsetInstrumentedTest`, `DocumentsStartBInstrumentedTest`.
  - **The tabs and Scan follow the current entry's search report (szukaj-b
    P1, Rafael 2026-12-17; restores "The bottom navigation and Scan hide while
    it is open" in Dokumenty, where the report was dropped).** *Purpose:* the
    overlay hides the tabs and Scan on Start and in Dokumenty (`Wszystkie` and
    `Foldery`) alike, and a screen that is leaving can neither hide nor show
    them over the screen that replaced it. *Invariants:* (i) the hide report
    belongs to the back stack entry that sends it (its `ChromeOwnerId`); (ii)
    only the report of the committed current entry (`isCurrentEntry`) counts;
    (iii) a leaving entry clears only its own report, so a late clear never
    brings the tabs back over another entry's open search and a late open
    report never hides them on the next tab; (iv) the report is not saved: a
    recreated destination reports again from its restored query. Nested search
    (the `DOCUMENT_LIST` destination: a folder's documents or a filtered list)
    is an in-place field, not the overlay, and keeps the tabs; that destination
    passes `NoSearchOverlay`. *Consumers:* the Start and
    Dokumenty destinations (`DocumentListDestinations.kt`), the shell
    (`AppShellUiState.SearchOverlayReports`, `deriveBottomShellState`).
    *Tests:* `SearchOverlayReportsTest`, `SearchOverlayOwnershipInstrumentedTest`,
    `DocumentsCurrentEntryWiringTest`, `BottomShellSlotInstrumentedTest`
    (`searchOverDokumentyKeepsTheSlotAndTheListEnd`).
  - **Closing the overlay keeps the covered list's position (decided in slice
    `start-search-close-offset`, Rafael 2026-11-30 and 2026-12-02).**
    *Purpose:* the overlay is a layer over Start (and over Dokumenty, whose
    list under it keeps its own state, item iv); what is typed in it never moves
    the tab underneath. *Invariants:* (i) a result computed for
    a non-empty query (identity `Library` with `searchQuery != ""`, spaces
    included, also with zero hits) is drawn on Start on a separate throwaway
    scroll state, never on the page's saved one; the rule reads the result's
    identity, not the live field, so a late result of the query after close is
    covered too. Dokumenty's temporary result list has its own throwaway state
    in the overlay; nested search draws in its own list. (ii) Closing with Back (after the first
    Back releases the focus) or with the arrow, with or without a query,
    returns to the same card at the same offset, in the list and on the screen,
    while the list is the same and the offset reachable, also near the list
    end: after a Start result with documents the screen remembers (in
    composition only) that the library has documents, and the loading Start,
    the Start header while a query loads under the overlay, and the Start root
    loading in a selection carried out of the search keep Start's header with
    its field (disabled in selection), so the list area never grows under a
    header that has not changed yet. An empty result, a zero library count and
    the screen-wide error clear that memory. (iii) After a rotation and after
    Back from Detail with the overlay open the same holds from the saved state;
    the memory is rebuilt from the presented query result. (iv) Foldery keep
    their own query holder and hub list state and are unchanged. *Consumers:*
    `rememberContentListState` -> `layout.listState` -> `HomeRootContent`; `rememberStartLibraryHasDocuments` and
    `showsStartLoadingHeader` -> `DocumentsScreenTopBar` -> `HomeTopBar`; the
    header's scrolled state keeps reading the saved state. *Tests:* (i)
    `DocumentsContentListStateTest`, `SearchCloseOffsetInstrumentedTest` middle
    and zero-hit trials; (ii) `SearchCloseOffsetInstrumentedTest` near-end and
    crossfade trials, `StartLoadingHeaderInstrumentedTest` selection and
    loading-field trials, `HomeLoadingHeaderTest`; (iii)
    `StartLoadingHeaderInstrumentedTest` recreation trial and device steps;
    (iv) device steps. A return to Start after a change: "Return to Start"
    below.
- **Return to Start (Rafael, 2026-12-02, `start-preview-freshness` slice 1,
  scope v4 and its supplement; decision B on F18 the same day; extended by
  `start-return-first-frame` scope v3, 2026-12-05):** *Purpose:* a
  change saved while Start was not shown is on Start's first content frame
  when the user comes back, without a loading frame and without the content
  from before the change, and that first frame is the settled Start on every
  way back. *Invariants:* (i) Start's preview
  (`DocumentsListStreams.home` -> `HomePreviewStream`) reads from Start's first
  collection for the rest of the shared `DocumentsViewModel`'s life, as the
  prewarmed library does. When all reads after a change finished before the
  return, the first content frame is current and consistent - cards, `all`,
  `bez folderu`, `Ostatni skan`, `Terminy` and the empty Start after the last
  document is deleted come from one state - and a plain return with nothing
  changed keeps the header and the list anchor in place. (ii) A write right
  before an automatic return (Detail -> Usuń, the orphan delete, PostScan ->
  save) may still be read after the return; that window is measured for a
  conditional slice 2 and not promised here. (iii) The preview asks for
  thumbnails (`resolvePreviewThumbnails`) and feeds its refs to the resolver
  (`onEmission`) only while Start collects `homeUiState`; otherwise the
  prewarmed library's complete list owns the resolver's refs. Before that
  prewarm (Start left before its first reveal) nothing else records the refs,
  so the unobserved preview still feeds them, without asking for thumbnails.
  A document added
  while Start was away has its card from the first frame and its card asks for
  the image, which may load in as any image does. (iv) A preview read that
  fails while Start is not shown keeps Start's last result; the next time Start
  collects, the preview alone reads once more (library and Retry counter
  untouched), and a failure of that read is the screen-wide error, so it
  cannot loop. An error seen before leaving, or with no result yet, is the
  first frame of the return and the preview reads again; leaving during that
  read cancels it and the next return starts it once. A failure while Start is
  shown and Retry behave as before. Exception: after a failed read, the last
  result may predate a change until that read. (v) The ways back are a plain
  tab switch, the Start tab chosen from another tab with a filter active or a
  folder open, Back from a nested document list (`DocumentListFilter` ALL,
  RECENT, UNASSIGNED), Back from a screen opened above Start (Detail) and the
  kept composition that resumes. When Start's preview already has a result,
  the first Start frame is the settled Start for that result: with documents,
  the full header (search field, `Dodaj plik`) and the cards; for `Empty`, the
  welcome state without cards and without those header actions, the welcome
  arriving with its own existing animation; for a `Success` without documents
  (folders or reminders only), the settled Start. No loading frame and no
  second content fade after the route transition. Mechanism: until a route
  instance has taken the shared documents state over (its entry effect has
  claimed `RouteEntryResetGuard`), it chooses its stream for the view it asks
  for (`collectsHomePreview` over `requestedFiltersOf`), not for the filters
  the previous surface left; a route that has taken over keeps choosing from
  the live filters, also while it leaves, so the leaving Start hands the
  thumbnail refs to the next surface at the same frame as before (iii).
  Without a result (cold start, first entry, Retry) Start shows `HomeLoading`
  as before (`BeamDocs_UI_System.md` -> Empty, Loading And Error States ->
  Start loading). Reminders have their own
  route and do not take `RouteEntryResetGuard` over; Back from them is a return
  from a screen above Start. (vi) Back during the transition, before the
  surface it returns to has left (~220 ms; post-2.3 item 8, 2026-12-06): the
  same route instance comes back and its entry effect does not run again. It
  claims the shared state again once its destination's `NavBackStackEntry` is
  the committed current entry again (`DocumentsRouteChrome.currentEntry`, a
  `DocumentsCurrentEntry` remembered per entry by `NavController.documentsCurrentEntry`
  in :app: entry identity against the back stack's current entry, read at the
  claim itself, with the public current-entry flow only as the cue to read
  again; not NavHost's transition target; a change does not recompose the
  route), it has taken the
  state over before, and another surface owns it now. Plain Back pops at
  once, so the claim lands on the return's first frame (f0, measured), before
  Start takes input; an action taken then survives the rest of the
  transition. A predictive Back gesture pops only on commit: its progress and
  its cancel change nothing, and on a nested list the gesture belongs to the
  list's own Back handler (`DocumentsScreenBehavior`), which acts on commit.
  The guard's owner is observed, so a claim by the leaving surface that lands
  after the return (its entry effect queued) is taken back at once. The claim
  is the entry's own (`claimSharedState`: reset, then the guard), without the
  entry's telemetry, first-frame report or start-up prewarm. Paths: Start ->
  "Bez folderu" tile and Start -> ALL ("Wszystkie") -> Back; Foldery -> its
  nested-list shortcut -> Back (the same Foldery instance owns again and
  follows the library); RECENT as route compatibility (no Start launcher).
  Unchanged: a named folder opened in Foldery (in-route `SetFilter`, no second
  entry); a same-owner return (Detail, also during its transition, a
  background cycle) keeps query, filters and selection, because the surface
  still owns the state; a navigation to a third surface during the return
  leaves that surface the owner and the next return to Start claims once; a
  preview that failed with no collector during the overlap restarts once on
  the return, and a failure of that read is the screen-wide error. Thumbnails
  in the reversed overlap: from its re-claim the returning Start's preview
  sets the current refs (iii); a late preview emission with an older ref
  supersedes the leaving list's in-flight newer ref, whose result is dropped
  as stale, and when the preview reads the current ref Start resolves it
  again, so settled Start shows the current ref. Not promised: a return while
  the reads after a change are still running; the first frame of a kept
  composition that resumes (measured: settled from f0); rapid tab taps during
  a tab crossfade (a restored tab entry keeps its id, so a tab instance still
  composed may come back through this claim instead of its entry effect; not
  measured; top-level system Back on an idle tab root other than Start pops
  the tab and returns to Start, see "Back on a tab root" in Redesign
  Decisions; corrected 2026-12-07).
  *Consumers:* Start via `rememberDocumentsRouteViewState`
  (stream choice, with `rememberDocumentsRouteTakeover` and the entry and
  re-claim effects in `DocumentsRouteEffects`) -> `rememberDocumentsPresentedPage`, both given the
  one `entryResetPending` read in `DocumentsRoute`; `DocumentsRouteTestHost`
  (presented page only); `DocumentThumbnailResolver` through `onEmission` and
  `resolvePreviewThumbnails`; the four `DocumentsRoute` destinations in
  `DocumentListDestinations.kt` (current-entry input). *Tests:* (i)
  `HomePreviewReturnTest`, `StartReturnInstrumentedTest`; (ii) device
  measurement (AC7); (iii) `HomePreviewThumbnailGateTest`,
  `StartReturnOverlapInstrumentedTest` (leaving Start's last preview
  thumbnail request frame, late preview emission, no request after it left);
  (iv) `HomePreviewRestartTest`, `StartReturnErrorInstrumentedTest`; (v)
  `DocumentsRouteStateTest` (stream choice: entering, taken over, leaving,
  nested lists and other tabs), `StartReturnInstrumentedTest` (each way back
  from f0, empty Start, folders-only Start), `StartReturnErrorInstrumentedTest`
  (held first read and Retry through the route binding) and device steps;
  (vi) `BackDuringTransitionInstrumentedTest` (real `NavHost`, D1: ownership
  and the full view at the return's f0, a selection made then kept, a new
  card on the same Start; the list's own Back button; ALL and RECENT with a
  live query after the claim; the Foldery shortcut; Back before the list
  claimed and a forced late claim; a third surface during the return; Detail
  and background same-owner returns; predictive progress, cancel and commit;
  a failing preview during the overlap; reversed-overlap thumbnail refs),
  `RouteEntryResetGuardTest` (observed owner), `DocumentsCurrentEntryWiringTest`
  (:app, every documents destination's signal),
  `DocumentsRouteParamsEqualityInstrumentedTest` (a current-entry change keeps
  the chrome equal, so the route is not recomposed by it).
- **Supersedes the reset of shared list state on every return (Rafael,
  2026-09-17):** Start, Ulubione, Foldery and nested document lists share one
  query, filter and selection state. Entering one of them resets it only when
  another of these surfaces owned it last: switching tabs or opening a nested
  list still resets. Coming back from a screen opened above the surface, such
  as Detail, Settings or Reminders, keeps the query, its results, the filters
  and the selection, just as a rotation does, so an open search overlay or a
  nested list's search bar still shows what was typed. Ownership invariant
  (2026-12-06, item 8): the surface whose back stack entry is the committed
  current entry owns the shared state once it has claimed it; a surface that
  becomes current again while still composed (Back during the transition)
  claims it again, once, instead of following what the leaving surface left
  ("Return to Start" (vi)).

### Settings

Settings owns appearance, language, privacy, backup, signature and Pro entry
points. Changing appearance or language may recreate the activity, but it must
not be treated as user backgrounding for App Lock. An already-unlocked active
session should stay visible after theme/locale changes; real backgrounding still
locks according to the App Lock policy. Opening Settings-owned trusted external
targets such as the privacy policy or Play Store rating page should return to
Settings without forcing the lock screen immediately.

**2026-11-28 Redesign B group 2 (Rafael; target, pending the step 2 screen
slices):**

- Restore with a wrong password: the error shows inside the restore password
  dialog as a field error, and the dialog stays open for another try, instead
  of a snackbar after it closes. **Supersedes 2026-11-28** the snackbar as the
  place for that result. The message text, the `WRONG_PASSWORD` /
  `DAMAGED_ARCHIVE` / invalid-archive split and the guarantee that the library
  is unchanged stay as in Encrypted backup (.bdbak). **Current since 2026-12-21
  (B4):** one owner, `EncryptedBackupCoordinator`, holds the restore attempt
  (the picked file and the wrong-password state) from the file pick until a
  dismiss or a closing result; the picked file never enters UI state. On
  confirm the typed characters are handed over and the field is cleared; the
  restore dialog then stays open, busy, while restoring: empty disabled field,
  `Anuluj` disabled, the confirm showing the spinner in its normal colour and
  not clickable; Back and a tap outside do not close it, and a second confirm
  starts nothing. A wrong password keeps the dialog and the picked file, the
  field is empty and enabled again, the existing text „Nie udało się
  odblokować tej kopii. Sprawdź hasło i spróbuj ponownie. Jeśli hasło jest
  poprawne, plik może być uszkodzony.” shows under the field as its error and
  is announced as a polite live region, and no snackbar shows; the next
  confirm uses the same picked file. The error stays while the user types and
  clears when the next confirm starts, on a dismiss, on a new pick or on a
  closing result. Every other result (each success, each other error, an
  exception) closes the dialog, clears the picked file and the error, and is
  reported with the message and in the priority order as before. A rotation
  keeps the attempt: the dialog comes back with an empty field (the error
  still shown if there was one), or busy while restoring.
- `Przywróć kopię zapasową` is a tonal button, not a filled one; creating a
  backup stays the filled primary action. **Current since 2026-12-20 (B1).**
- Backup creation shows no progress bar: a spinner inside the `Utwórz kopię zapasową`
  button while it runs, the button keeps its colour, and the fields and
  `Anuluj` are disabled. A percentage bar comes back only if a device
  measurement shows a backup over 10 s. **Current since 2026-12-21 (B3):** on
  confirm the typed characters are handed over and both fields are cleared; the
  create dialog then stays open, busy, until the create ended: empty disabled
  fields, the signature switch and `Anuluj` disabled, the confirm showing the
  spinner in its normal colour and not clickable; Back and a tap outside do not
  close it, and a second confirm starts nothing. Every result (each success,
  each error, an exception) closes the dialog, then the message and the stored
  last-run outcome are as before. A create refused because another backup or
  restore runs changes nothing: the dialog and the folder of the pick that
  opened it stay. Each password field (create and restore) has a show / hide
  button (`Pokaż hasło` / `Ukryj hasło`), hidden by default and hidden again
  whenever the dialog opens and after a recreation; it is not offered while the
  dialog is busy. Each password field declares itself to the keyboard as
  password input, shown or hidden, so the keyboard offers no suggestions for it
  and is asked not to learn what is typed. A shown password can be captured
  only when the user allowed screenshots; with the default setting the
  dialog's window is secure. The
  create rule (at least 8 characters, both fields equal) and the restore rule
  (at least 1 character since B4, 2026-12-21) have one owner,
  `BdbakPasswordRules`. The length hint „Użyj co najmniej 8 znaków.
  Przechowuj je w bezpiecznym miejscu.” belongs to the create dialog only.
- The App Lock screen uses the navy `#0B1640` background of the splash, the
  same in light and dark (current since 2026-12-23, Options in B, C1; look:
  `docs/design.md` -> App Lock gate). Only its look changed: the App Lock
  policy, what is composed under it and the secure-window rules are unchanged.
  **2026-12-23, current: the gate has two states.** With a device lock it
  shows `Odblokuj`, which opens Android's prompt. Without one (for example the
  user removed the device lock while App Lock was on) the body says „Najpierw
  ustaw blokadę ekranu urządzenia. BeamDocs używa blokady Androida i nie tworzy
  osobnego PIN-u.” and the only button is `Ustaw blokadę ekranu`, which opens
  Android's screen-lock setup. Coming back without a lock shows the same gate;
  after a lock is set the gate shows `Odblokuj` again and the app is still
  locked until that lock is confirmed. The App Lock switch in Opcje stays on
  throughout. Only the body text and the button differ between the states; the
  look is the same. Contract: `BeamDocs_Security_Privacy_Architecture.md` ->
  App Lock Boundary.

**2026-12-20 (Options in B, B1; Rafael 2026-12-19 D3, D4; 2026-12-20 „Buduj
B1”) - backup screen words and order (current):** the screen `Kopia zapasowa`
is two cards. Card 1, `Kopia biblioteki w jednym pliku` with the `Zalecane`
badge: the description, then an inner panel with the save folder row
(`Folder zapisu`, the folder name and the action `Wybierz` / `Zmień folder` /
`Wybierz ponownie`), the Google Drive note directly under that row (it is about
the folder) and `Ostatnia kopia zapasowa` with a value such as „19 gru 2026,
14:05 · 64 dokumenty”; then the filled `Utwórz kopię zapasową` and the tonal
`Przywróć kopię zapasową`. Card 2, `Dodatkowo` / `Pliki PDF w folderze`, keeps
the disclosure rules of Project Memory (Backup and restore): collapsed it shows
the automatic status; expanded `Zapisuj PDF-y automatycznie`, `Ostatni zapis
PDF` (as "date · text" when the time of the last save is stored, the text alone
without one), `Zapisz PDF-y teraz` and `Importuj PDF-y z folderu`. One word per
thing in every locale: the backup is the password-protected `.bdbak` file, the
readable PDFs are "pliki PDF w folderze", the shared folder is the save folder
("folder zapisu"), bringing PDFs back is an import; only `Przywróć kopię
zapasową` says "Przywróć" on the screen. When the import finds nothing to bring
back, the message says where to look (a folder with the `BeamDocs` subfolder)
and names the restore button for a `.bdbak`. Restored and imported documents
are added beside the current ones; nothing is overwritten. Words and order
only: every callback, enabled condition, both dialogs, the import sheet and the
folder picker behave as before.

### Folders -> Dokumenty

**2026-12-07 S3 (supersedes 2026-12-06 for this tab):** the second tab is
`Dokumenty` (label `documents_header`, a document icon, bar and rail; code
names `Routes.FOLDERS`, `BottomDestination.Folders`,
`DocumentsTopLevelMode.Folders`, `DocumentListOrigin.Folders` unchanged). Its
root:

- header `Dokumenty` with Search on both segments, plus the segment's action:
  on `Foldery` the folder sort/show sheet with its active indicator (as
  before), on `Wszystkie` the shared document sort (one app-wide sort, same
  options and dialog; no new preference)
- a segment switch `Wszystkie N / Foldery M`: N committed documents in the
  library, M custom folders. While the library is still read it shows no
  number. TalkBack reads each option once as one phrase with its count and
  its selected/disabled state
- `Wszystkie`: chips `Ważne`, `Z terminem`, `Bez folderu` above the grouped
  document list, a count line of the visible documents and the standard
  saved-document cards (open, card menu, Sign, Edit due date, long-press
  selection as everywhere). Single-select; tapping the selected chip clears
  it; all three always visible with their totals over the whole library. `Z
  terminem` = documents with a committed due date, past or future, with or
  without a notification (a due date of a missing document counts for
  nothing); `Bez folderu` = no folder; `Ważne` = the favorite flag. A chip
  with no document shows `Brak dokumentów w tym filtrze` and `Pokaż wszystkie`,
  which clears it. An empty library shows the all-documents empty state.
  Chips are not the shared view filter: Search and nested lists ignore them.
  Owner of membership and counts: `documentsAllSegmentOf`
- `Foldery`: the folder hub below (**2026-12-10 S3-B3b supersedes**
  "unchanged, both shortcuts included": a grid of colour tiles, contract
  "Folder hub (S3-B3b)" below)
- a new entry opens on `Wszystkie` without a chip. Segment and chip are
  entry-local UI state of the Dokumenty entry: kept on return from Detail,
  from a drill-down or nested list, from Search and after a tab switch and
  back. Nothing is promised across process death
- while selecting, the switch and the chips are disabled, so the selection
  stays on one result; selection, bulk move, delete confirmation and the
  all-or-nothing bulk delete keep their owners and contract. Known gap, not
  widened: a selected row that leaves a list by a background change stays
  selected (folder drill-down, nested `Bez folderu`, now the chips)
- a tab reselect is consumed once (`DocumentsScreenState.onTabReselect`): the
  visible root segment scrolls to its top (since S3-B3b the hub has no
  swiped row to close); in a drill-down it only counts as handled. A segment switch, a return from
  Detail or a closed drill-down never replays it
- return map: idle root Back (either segment) returns to Start and the tab
  opens fresh on its next visit ("Back on a tab root" in Redesign Decisions,
  measured 2026-12-07); a folder from the hub
  -> Back to root `Foldery`; a folder hit in Search closes Search (query and
  field cleared) and opens the drill-down, Back -> root `Foldery`, never
  Search again; `Utwórz folder` from Search closes Search on root `Foldery`;
  the move snackbar `Pokaż` opens the drill-down in the same entry, Back ->
  the segment and chip it came from; the deleted-folder fallback returns to
  the root on the same segment; the hub's nested `Bez folderu` list (origin
  `folders`) -> Back to root `Foldery` (the hub's `Terminy` list is gone since
  S4a); Detail returns to the surface it was opened from; Dokumenty stays the
  selected tab on its root, drill-down and nested list

The folder hub (the `Foldery` segment) is the top-level organization surface:

- show the no-folder item (`Unfiled` in code) and all custom folders
- create folders from the Folders root
- open unfiled documents or a specific folder as a drill-down document list
- smart document shortcuts should drill down through the shared
  `DocumentListFilter` contract (`all`, `recent`, `unassigned`) and reset
  shared list search/filter/selection state on entry
- keep folder rename/delete options in the Folders tab (since S3-B3b reached
  on the hub only through a tile's options button or its accessibility
  action; contract 1 below)
- **superseded 2026-12-07 S4a (D2):** the hub shows no `Terminy` shortcut;
  due dates are reached through the Terminy tab, the Start `Terminy` tile and
  the `Z terminem` chip. The shortcut row keeps only `Bez folderu` (shown
  while unfiled documents exist). **Superseded 2026-12-10 S3-B3b:** no
  shortcut row; `Bez folderu` is the grid's first tile, at the same rule
- do not show a reminder clock badge on the Foldery bottom-nav item
- back from a folder drill-down returns to the Folders root
- use existing folder IDs and filters; no separate folder data model

Folder hub (S3-B3b, 2026-12-10; Rafael D2/D5 on 2026-12-09, P1-P6, P10, P11
accepted with the build on 2026-12-10). The hub is one grid of tiles, one lazy
item per line (`FolderHubGridEntries.kt` builds the keyed entries and lines,
`components/FolderHubGrid.kt` and `FolderHubTile.kt` draw them): `Bez folderu`
(only while unfiled documents exist), pinned folders, the rest by the chosen
sort (`sortFolderCards`), `Nowy folder`; two columns below 600 dp, three from
600 dp, four from 840 dp, from font scale 1.5 one, two, two. Show filters apply
to custom folders only. With no custom folder and no filter the empty hub
(illustration, title, body, `Utwórz folder`) stands in for the folder tiles and
`Nowy folder`. Contracts (purpose, invariants, consumers, tests):

1. **Folder options entry** (protected: destructive action flow; registered in
   `docs/codex/PROTECTED_DECISION_REGISTRY.md`). Purpose: pin, rename and
   delete a folder through one chain. Invariants: every trigger calls
   `DocumentsAction.RequestDeleteFolder(folder)` -> `DocumentsFolderActions.requestDelete`,
   which counts the folder's documents and, on success, sends `ShowFolderOptions`
   -> `FolderOptionsBottomSheet` (pin / unpin, rename, delete with the count);
   a failed count shows the existing error and no sheet; opening the sheet
   writes nothing; delete always passes the shared confirmation dialog and
   keeps the documents (they become unfiled). On the hub the only triggers are
   the tile's options button (48 dp, top end) and the tile's accessibility
   action of the same label (`cd_folder_options`); a tap opens the folder, a
   long press and a horizontal swipe on a tile do nothing, and the hub shows no
   selection bar; a press on the options button held past the long-press
   timeout still opens that folder's options, as a drag that starts and ends
   on the button does, like the Search row's (defect fix, 2026-12-17, Rafael
   "Napraw kafle w tym PR"). In the Search overlay the row's options button is the only
   trigger: a tap closes Search and opens the folder, a long press and a
   horizontal swipe on a row do nothing (a slow press on its options button
   still opens them), the row has no long-click action and
   Search shows no folder selection bar (supersedes, 2026-12-17, Rafael D3,
   szukaj-b P3: the row's swipe surface, the selection bar's single-folder
   action and the P7 Search exception).
   `Bez folderu` and `Nowy folder` have no options. Consumers: the hub tile
   (`FolderHubTile.kt`), the Search rows (`FolderHubRow`). Tests:
   `FolderHubGridInstrumentedTest` (B5, B7, B9), `FolderHubHostedInstrumentedTest`
   (B6, B6A), `FolderHubSearchHostedInstrumentedTest` (P3-AC1, P3-AC2).
2. **Hub open and create.** Invariants: a folder tile calls `onFolderClick`
   (`SetFilter(Folder)` on the `Foldery` segment, Back returns to it); the
   `Bez folderu` tile calls `OpenDocumentListFilter(UNASSIGNED)` (the nested
   list, Back returns to `Foldery`); `Nowy folder` and the empty hub's button
   open `CreateFolderBottomSheet`, whose confirm calls `CreateFolder`;
   dismissing the sheet creates nothing; a rejected or failed create shows the
   existing error and the hub stays. (observed, F14) A successful create opens
   the new folder once; no tile is outlined afterwards. Tests:
   `FolderHubHostedInstrumentedTest` (B3, B4).
3. **Search handoff.** Invariants: a folder created from Search closes Search
   on the `Foldery` segment; the hub waits up to 1.5 s for the folder's tile in
   the grid's keyed entries, scrolls until it is in the viewport, outlines it
   (2 dp `primary`) for 1.2 s, once; a show filter that excludes it means no
   scroll and no outline, also when the filter is removed later; leaving to a
   folder and returning replays nothing. Owners: `DocumentsRouteState.onFolderCreatedFromSearch`,
   `DocumentsTabRootContent` (stale-event guard), `FolderHubContent` (lookup by
   folder id in the entries the grid renders, `folderHubGridTarget`).
   (observed) Created from `Wszystkie`, the route switches to `Foldery` before
   the create action. (observed) The route's event announcer handles one event
   at a time and waits for each snackbar, so a second creation from Search
   reaches the hub only after the first creation's snackbar is gone (about
   4 s, after the 1.2 s outline); the outline then moves to the newer tile.
   Tests: `FolderHubSearchHostedInstrumentedTest` (B13), `FolderHubGridEntriesTest`
   (lookup with and without the status line and `Bez folderu`, second column).
4. **Tab reselect.** Invariants: consumed once (`DocumentsScreenState.onTabReselect`);
   on the hub it scrolls the grid to the top; inside a drill-down it does not
   scroll the hub; nothing replays it, and scrolling the hub afterwards is not
   undone. (observed) After opening a folder and Back the hub is at its top, as
   on the base 09340c8a. Tests: `FolderHubHostedInstrumentedTest` (B14),
   `DocumentsTabInstrumentedTest#oneReselectScrollsOnceAndIsNeverReplayed`.

Removed hub triggers in S3-B3b: the swipe surface and the selection bar. The
sheet, the rename and delete dialogs and the delete use case are unchanged.

Folder interior (S3-B3c, 2026-12-10; Rafael D6/D7 on 2026-12-09, build approved
2026-12-10 with Q-c1 = the overflow as a third round button, P8, P9, P12 and
P13). Applies to the lists scoped to one folder only: the folder drill-down,
the nested `Bez folderu` list and the unfiled list the Move snackbar's `Pokaż`
opens. Nested `Wszystkie` and `Ostatnie` keep the Material bar, its title and
its overflow. Purpose: the folder's documents under a hero card in the folder's
colour, with round bar buttons as the Dokumenty root draws them. Contracts
(purpose, invariants, consumers, tests):

1. **Which list has a hero.** One function, `isScopedToOneFolder`
   (`ui/list/FolderScopedList.kt`), decides from the kind of list, never from
   its documents: `FolderFilter.Folder`, `FolderFilter.Unfiled` or the nested
   `DocumentListFilter.UNASSIGNED` route; not `Wszystkie`, `Ostatnie` or the
   `Bez folderu` chip. Consumers: the card binding (no folder badge,
   `documentCardPresentationForList`), the list's hero and heading items
   (`DocumentsScreenContent`), the interior bar (`DocumentsScreen` ->
   `FolderInteriorTopBarHost`). Tests: `FolderScopedListTest` (six cases),
   C1, C2.
2. **Folder name.** `selectedViewLabel` through `folderInteriorName()`, read by
   the hero and by the bar title. (observed) Nested `Bez folderu` therefore
   reads `unfiled_documents`, the old Material bar read `folders_unfiled_title`;
   both keys hold the same text in every value folder. Tests: C2, C6.
3. **Hero.** First list item: tone container card, `BeamFolderSquircle` with
   the folder's glyph (`folderVisualsOf`; neutral pair and archive glyph for
   unfiled lists), the name in at most three lines with an ellipsis and in full
   in semantics, and the count `folder_document_count` of
   `HomeViewCounts.inView` (the rows of the folder's unsearched list, never
   the library count, never a fraction). No pin mark and no folder option (D6,
   D7). Second list item: heading `documents_header` with the outline sort
   pill, which moves under the heading when both do not fit one line. The old
   count line, folder-name line and the header toolbar are not drawn on these
   lists. Tests: C2 (`FolderInteriorHostedInstrumentedTest.c2HeroInLight`,
   `c2HeroInDark`), C3 and C4 (`FolderInteriorLayoutInstrumentedTest`).
4. **Bar.** Round Back at the start; round Search and the round overflow at the
   end (P13). A folder list whose folder total is 0 draws no Search (item 6,
   contract "An empty folder list offers only what still makes sense there",
   invariant 2). No title while the hero is on screen; the folder name in one line
   while it is off screen (P8). The state is one field,
   `DocumentsScreenState.folderHeroOffScreenPage` (keyed by page, so a stale
   write of another page never shows), written by the list and read by the
   bar. Selection shows the count and Close; Search and the overflow cannot be
   reached then. Back returns where it returned before (return map above).
   Tests: C1, C6, C7 (`FolderInteriorBarHostedInstrumentedTest`); the empty
   list's bar: `EmptyFolderListHostedInstrumentedTest.ac9AnEmptyFolderListsBarHoldsOnlyBack`.
5. **Overflow and sort** (protected: the place of a scan/import entry). The
   overflow holds today's two items with today's visibility: `Importuj PDF`
   (the screen's existing import, `DocumentsImportAction` ->
   `DocumentsAction.ImportPdfClick`; (observed) not folder-scoped, the import
   does not file into the open folder; disabled while import is disabled) and
   `Sortuj`. Shown in a folder with documents and in an unfiled list with
   documents; absent in an empty list; not reachable while selecting. The
   pill and the overflow item open the one screen-owned sort dialog
   (`DocumentsListActions.onSortClick`). No entry point is added or removed:
   the entry moved from the list header to the bar. Tests: C5
   (`FolderInteriorBarHostedInstrumentedTest.c5TheOverflowOffersImportAndSortWithTodaysVisibility`,
   `c5DisabledImportDispatchesNothingAndAnEmptyBezFolderuHasNoOverflow`), C4.
6. **Empty folder.** Hero with `0 dokumentów`, the folder tile, the title
   `empty_folder_title`, the body `empty_folder_body` and a tonal pill `empty_folder_view_all_documents`
   calling the existing reset (query, folder filter, category filter, quick
   filter: `clearDocumentListFilters`), which shows root `Foldery` in the same
   entry. On a nested list neither the pill nor a link is drawn (contract
   below). A search without hits keeps `clear_search`; an empty unfiled list
   keeps its own sentence under the neutral hero. Tests: C8
   (`FolderInteriorHostedInstrumentedTest.c8*`,
   `FilteredEmptyStateActionInstrumentedTest`).
   - **An empty folder list offers only what still makes sense there (decided
     in slice `empty-folder-list`, Rafael 2026-12-11: "Mały slice: 2 i 4",
     "Tak, buduj" with Q1 a, Q2 a).** A nested list is a document list opened
     as its own route (`list/{filter}`, a non-null `DocumentListFilter`;
     opened today: `ALL`, `UNASSIGNED`); the folder total is
     `HomeViewCounts.inView`, the folder's rows before any query.
     *Purpose:* an empty folder list offers only what still makes sense there.
     *Invariants:* (1) An empty nested list offers no reset, as link or as
     pill, with inline Search open or closed (also on nested `Wszystkie`);
     Back leaves it. With a query it offers `clear_search` as before. Rule:
     `emptyListOffersReset` (`components/FilteredEmptyState.kt`), asked once
     by `DocumentsListEmpty`; the generic link `view_all` also keeps its
     condition `hasActiveViewFilter`. (2) A folder list whose folder total is
     0 has no Search button; loading, error and no-hit states keep it; an
     open Search is never closed by this rule. Rule:
     `DocumentsScreenModes.folderListOffersSearch` (`documentsScreenModesOf`).
     (3) Outside nested lists the pill, the generic link and their targets are
     as before.
     *Consumers:* `DocumentsListEmpty` -> `FilteredEmptyState`,
     `FolderEmptyState` (its click is nullable, no default);
     `documentsScreenModesOf` -> `FolderInteriorTopBarHost` ->
     `FolderInteriorTopBar` (a `null` Search click draws no button, as
     Start's bar does).
     *Tests:* (1) `DocumentListEmptyStateTest` (JVM),
     `EmptyFolderListHostedInstrumentedTest.ac2AnEmptiedNestedBezFolderuOffersNoReset`,
     `ac3AFolderShownByPokazOnANestedListAndEmptiedOffersNoPill`,
     `ac4ANoHitQueryInNestedBezFolderuOffersOnlyClearSearch`,
     `FilteredEmptyStateActionInstrumentedTest`; (2) `DocumentsScreenModesTest`
     (JVM), `EmptyFolderListHostedInstrumentedTest.ac9AnEmptyFolderListsBarHoldsOnlyBack`,
     `ac10TheNoHitResultAfterSearchClosesKeepsSearchInTheBar`,
     `ac11AFolderEmptiedDuringSearchKeepsTheOldBodyUntilSearchCloses`,
     `FolderInteriorBarHostedInstrumentedTest.c7DetailKeepsTheFolderAndPositionAndRetryShowsTheSameFolder`;
     (3) `FolderInteriorHostedInstrumentedTest.c8*`,
     `EmptyFolderListHostedInstrumentedTest.ac6AnEmptiedUnfiledListOutsideNestedListsKeepsViewAll`.
     Mutations, each turned the named trials red (2026-12-11, `BeamDocs_D1`):
     (1) MU1 the rule answers "eligible" for `UNASSIGNED` (JVM rule rows,
     `ac2`, `ac3`), MU2 the pill ignores the rule (`ac3`); (2) MU4 the rule
     reads the drawn rows instead of the folder total (the JVM no-hit row,
     `ac10`), MU5 the rule always answers "Search" (the JVM folder-total-0
     row, `ac9`); (3) MU3 the eligibility inverted (the JVM rule rows, `ac6`).
     *Conflict named:* S3-B3c item 4 ("round Search") and item 6 ("the
     existing reset"), approved by Rafael on 2026-12-10 ("Tak, buduj"); this
     contract narrows both.
     (observed) A folder emptied while inline Search is already open keeps the
     old body (motif, sentence, the text link `empty_folder_view_all_documents`)
     until Search closes; then the bar has no Search and the body is the empty
     folder with hero and pill. On a nested list the same body is drawn
     without the link. (observed) `FilteredEmptyState` picks its sentence by
     route before the folder filter, so an emptied unfiled list shown by
     `Pokaż` on nested `Wszystkie` reads `no_documents_title`. Both are
     queued, not changed here.
7. **Inline Search** (P12). While inline Search is open the hero and the
   heading are not drawn, with or without hits; Back closes it through the
   existing sequence and they return; the hero count stays the folder's
   total.
   - **Leaving inline Search keeps the folder's position (decided in slice C7
     `folder-search-position`, Rafael 2026-12-10: "Osobny slice", "Ok c7",
     "Tak, buduj" with Q1 a, Q2 a, Q3 a).**
     *Purpose:* what is typed in a folder's inline Search never moves the
     folder's list.
     *Invariants:* (1) A folder list (`isScopedToOneFolder`: a folder
     drill-down, the unfiled list of `Pokaż`, nested `Bez folderu`) draws on
     its page's search state while inline Search is open or the drawn result's
     identity has a non-empty query (spaces are a query), and on the page's
     saved state otherwise; the rule reads the result's identity and the
     Search flag, never the live query field (`drawsFolderSearchState`).
     (2) The scroll state and the decision "no hero, no heading" of one frame
     come from the same value of the Search flag (`DocumentsListLayout.isSearchMode`,
     also in a frame held by a crossfade), so the saved state draws only the
     folder's own view; the empty folder and the no-hit state are as before.
     (3) Leaving Search by Back or by the arrow, with or without a query, with
     hits or none, after `clear_search` and after a failed read, returns to
     the anchor before Search (the first card in the viewport and its offset,
     hero and heading where they were) while the folder's list is the same and
     the offset reachable. (4) The search state belongs to the page, lives
     while (1) holds and is saved with the page: a Search opened from the
     folder's own view starts at the start of the list (Q1 a), one reopened
     before the folder's list has returned continues, and a change of page
     starts anew. (5) Start, the `Foldery` hub, the Dokumenty overlay, the
     `Wszystkie` root segment, nested `Wszystkie` / `Ostatnie` and category or
     quick-filter drill-downs are unchanged: they draw on the saved state
     (Q2 a; their position after inline Search is a queued follow-up).
     *Consumers:* `rememberContentListState` -> the content's
     `DocumentsListLayout` -> `DocumentListSurface` -> `DocumentsList`;
     `folderInterior()` (the frame's flag); through the list's state
     `ReportFolderHeroOnScreen`, so the bar title follows the drawn list one
     effect later, as after any return.
     *Tests:* (1) `DocumentsContentListStateTest` (JVM); (2)-(4)
     `FolderSearchPositionHostedInstrumentedTest`,
     `FolderInteriorBarHostedInstrumentedTest.c7InlineSearchHidesHeroAndHeadingAndBackRestoresThem`;
     (5) `DocumentsContentListStateTest`, `SearchCloseOffsetInstrumentedTest`.
     *Conflict named:* commit a45d5954 (PR #384, slice
     `start-search-close-offset`) wrote "always the saved state" for
     drill-downs and nested lists on purpose; C7 reverses that for folder
     lists only. It stays true for the hub and nested `Wszystkie` /
     `Ostatnie`.
     (observed) Between Back and the unfiltered result (300 ms debounce, then
     the result) hero and heading are drawn over the still-filtered rows, on
     the search state; after a no-hit query that time shows the hero with the
     folder's total and the empty-folder sentence. C7 does not change it.
     (observed) A folder list entered while another surface's query is still
     set (a move out of Start's overlay and `Pokaż`) draws that query's
     result with Search closed, on the search state (Q3 a: one rule, no
     session marker); when the query is cleared the folder's own view starts
     at the start of its list.
   Tests: C7 (`FolderInteriorBarHostedInstrumentedTest.c7InlineSearchHidesHeroAndHeadingAndBackRestoresThem`,
   `c7SelectionKeepsCountAndCloseAndCancellingTheMoveWritesNothing`,
   `c7DetailKeepsTheFolderAndPositionAndRetryShowsTheSameFolder`).

Not changed by S3-B3c: routes, the return map, selection and bulk actions,
inline search rules (`DocumentsScreenBehavior.kt`), data model, strings.

Selection mode:

- top bar shows selected count and clear action
- selection is modal: hide the normal bottom shell, including the right-side
  Scan action, while it is active
- replace the normal bottom shell with a bulk-action bar in the same full-width
  bottom position as bottom navigation; do not repeat the selected count there
- the bar offers `Udostępnij`, `Przenieś` (move to folder) and `Więcej`
  directly (2026-09-19, `docs/codex/SELECTION_ACTION_BAR_PLAN.md`). `Więcej`
  opens a sheet holding `Usuń`; choosing it closes the sheet and then starts the
  existing delete flow once. Back, the dismiss gesture or a tap outside close
  only the sheet and keep the selection; leaving selection mode drops the open
  sheet, so a new selection always starts with it closed. The sheet is local UI
  state, not a route
- Delete stays protected by confirmation or undo behavior
- a bulk delete is one transaction: either every selected document is removed
  or none is. A failure leaves the whole selection in place rather than a
  prefix of it deleted, and OCR work is cancelled for every selected document
  before anything is written (2026-09-03)

### Ulubione -> Ważne

**2026-12-07 S3:** user-facing `Ulubione` is `Ważne` everywhere (tab label
until S4a removed the tab, card and Detail menu actions `Oznacz jako ważny` /
`Usuń z ważnych`, empty state, TalkBack, backup scope note); the bullets below
read with that word. The Ważne filter of Dokumenty is the `Ważne` chip.

Ulubione (`Ważne`) is the cross-folder favorite document surface:

- show only documents with the local favorite flag
- use the same saved-document open path as Foldery/search lists
- support search and multi-select like the full document list
- keep favorite independent from folder, OCR, signature and file state
- `Przenieś do folderu` changes folder while preserving favorite state
- `Usuń z ulubionych` changes only the favorite flag
- **2026-11-28 new feature in Redesign B (Rafael):** filter chips under the
  Ulubione header: `Wszystkie`, `Z terminem`, `Podpisane` and one chip per
  folder that holds a favorite. A chip narrows the favorites list only; it
  never changes a favorite, folder, due date or signature. Still to plan in
  the Ulubione slice: single or multiple selection, folder-chip order and
  overflow, how a chip combines with search and selection mode, whether the
  chip survives a return from Detail like the shared list state, and the
  empty result. This does not lift the "no folder/filter chips on Start" rule.
  **Superseded 2026-12-06 (navigation v2):** the chips are not built under the
  Ulubione header; they move to the Dokumenty filters, and S3 settles the
  exact filter set and how filters combine with search and selection.
- **2026-12-07 S4a implemented (supersedes the tab surface above):** the
  Ważne tab is removed; Ważne is only the `Ważne` chip of Dokumenty. The
  favorite flag rules above (independent of folder, OCR, signature and file
  state; `Przenieś do folderu` keeps it; the remove action changes only the
  flag) stay; the tab's own search and multi-select are gone with the tab
  (Dokumenty has both).

### Scan / Import

Scan uses Google ML Kit Document Scanner through `ScannerClient`.
The normal scan ViewModel owns quota/state/session orchestration only; it must
not own Android launchers or raw Activity Result parsing. `ScanViewModel`
starts scanner capture by emitting `ScanUiEffect.LaunchScanner(pageLimit)` and
receives completion only through `onScannerResult(ScannerResult)`. The app
shell route owns `rememberLauncherForActivityResult`, asks `:core:scanner` for
the platform `IntentSenderRequest`, maps `ActivityResult -> ScannerResult`
through `ScannerClient.parseResult(...)`, then hands the clean result back to
the ViewModel.

**Scanner result mapping and the scanner start failure (`scanner-start-failure-message`,
2026-11-29, Rafael: variant A).** Owner of the mapping: `:core:scanner`
(`ScannerResultMapper` in `scannerapi/ScannerResult.kt` and the send-failure
classifier `isIntentSenderStartFailure` in `scannerapi/ScannerStartFailure.kt`),
called only through `ScannerClient.parseResult`.

- **Purpose:** a scanner start that fails after `launch` returned is reported to
  the user as a failed scan, not swallowed as a cancellation.
- **Invariants:**

  | Result the scanner launcher receives | `ScannerResult` | User sees | Tracker call |
  |---|---|---|---|
  | `RESULT_OK`, decode gives a PDF | `PdfReady` | review | `trackScanCompleted` |
  | `RESULT_OK` without a PDF | `ScanFailed` | snackbar `error_scan_failed` | `trackPdfSaveFailed(_, "scan_failed")` |
  | any code, decode throws (not the send-failure shape) | `ScanFailed` | as above | as above |
  | `RESULT_CANCELED` with the AndroidX send-failure shape (action `StartIntentSenderForResult.ACTION_INTENT_SENDER_REQUEST` + extra `EXTRA_SEND_INTENT_EXCEPTION`, AndroidX activity 1.13.0) | `ScanFailed` (was `Cancelled` before this slice), decided before the decode | snackbar `error_scan_failed` (was nothing); Scan/Import available again after the snackbar is dismissed or times out (observed: `documentAcquisitionInProgress` treats `ScanUiState.Error` as busy and `ScanFlowEffects` resets after `showSnackbar` returns) | `trackPdfSaveFailed(_, "scan_failed")` (was `trackScanCancelled`) |
  | any other non-OK result, decode succeeds (user backs out) | `Cancelled` | nothing, flow back to Idle | `trackScanCancelled` |
  | App Lock (I3s) for the same shape | unchanged: one disarm before the result handler and replay of a skipped background (`BeamDocs_Security_Privacy_Architecture.md` -> App Lock Boundary, I3s) | | |

  The classifier reads only the result code, the action and the presence of the
  extra; the intent and the exception are not logged, stored or forwarded, and
  no log line is added. `AnalyticsTracker` is a no-op today (observed), so the
  tracker column names which method is called. No string or `ScanError` changed.
- **Consumers:** the shell `onScannerActivityResult` (`navigation/ScanFlowLaunchers.kt`)
  -> `ScanViewModel.onScannerResult`; `rememberScannerResultLauncher` ->
  `disarmIfTrustedStartFailed` (I3s, same classifier); the signature scan callers
  `SignatureSettingsScreen` and `SignDocumentSession` ignore `ScanFailed` as they
  ignore `Cancelled` (no visible change there; pinned by review only).
- **Tests per invariant:** `PdfReady`, missing PDF and the send-failure mapper
  function: `ScannerResultMapperTest` (JVM, `:core:scanner`; the mapper function
  alone, not that `parseResult` calls it). `:core:scanner` JVM tests have no
  Robolectric, so every case on a real `Intent` runs on D1 only, not in CI. Classifier
  positive and negatives (null data, action without the extra, wrong or missing
  action with the extra, `RESULT_OK` with the shape), `parseResult` giving
  `ScanFailed` for the shape and `Cancelled` for the cancelled negatives, a
  cancelled result whose ML Kit payload fails to decode giving `ScanFailed`, and
  the production path (a real cancelled `PendingIntent` through
  `launchScannerTrusted` into `rememberScannerResultLauncher`: launch, arm,
  disarm once, then the result handler, whose `parseResult` is `ScanFailed`):
  `ScannerResultLauncherInstrumentedTest` (D1). `ScanViewModel` given `ScanFailed`
  (state `Error(ScanFailed)`, one `trackPdfSaveFailed(flowId, "scan_failed")`, no
  `trackScanCancelled`, no pending session, guard released): `ScanViewModelTest`
  `guard resets after parse failure` (JVM). The visible snackbar is not checked
  by an automated shell test (Rafael, 2026-11-29: it comes from the unchanged
  `ScanUiState.Error` branch) and not on a device (a real send failure cannot be
  provoked with the ML Kit scanner).

Flow:

```text
check quota -> open ML Kit -> receive PDF -> stage validated PDF -> create PendingScanSession -> finalize hidden pending row + enqueue OCR -> PostScanReview -> Save document (re-enqueues OCR only when none ran)
```

P0 performance note from 2026-06-18: after scanner/import returns, the commit
pipeline must run heavy PDF work on IO and keep the user inside a blocking
Preparing Review transition until the matching `postScanReview/{id}` route is
current. The overlay may change copy after roughly 8-10 seconds, but it must not
drop back to Home or expose tappable/backable content underneath. Errors and
cancellations clear the overlay and use the existing snackbar/error path.

Scan transition update from 2026-06-21/2026-06-22: for the ML Kit scan path, root
navigation now switches into a dedicated `ScanFlowShell` before launching the
external scanner. The shell has explicit `LaunchingScanner`,
`WaitingForResult`, `PreparingReview` and `ReviewRouteLoading` stages and
blocks Back while active. The launch/result stages may show scanner-loading
copy; the post-scan handoff stages must not expose a user-facing waiting card,
temporary session placeholder or empty preview in the normal happy path. When
ML Kit returns a PDF, `NavGraph` first renders page 0 directly from the returned
PDF URI into a small handoff bitmap before it calls `ScanViewModel.onScannerResult`.
The app prewarms Android `PdfRenderer` during scanner launch, starts the root
Preparing Review state only after this first bitmap is ready when possible, and
then lets the normal session/finalization pipeline continue. If that immediate
render is unavailable, the shell may show only the localized preparing message,
not an empty review container. The handoff bitmap is a temporary visual bridge;
routes and saved state still carry only session/document identifiers, never the
scanner URI. The visible handoff surface is owned by
`feature:postscan` (`PostScanReviewHandoffSurface`) and reuses final review
components for the top app bar shape, preview, tool rail and bottom save
actions. `NavGraph` owns only the timing and overlay state; it must not keep a
separate visual skeleton that can drift from the final screen. The handoff layer
stays above the final route until the final review reports that its first
preview frame is ready, then fades out. Later session preview callbacks must not
replace an already-visible early handoff preview just before the final review is
ready, because that creates a perceptible flicker. The current commit contract
is otherwise unchanged: session routes carry only `sessionId`, and finalization
remains technical background work before the full review controller is available.

**Supersedes 2026-06-21/22 for the external-scanner stages (2026-10-08, Rafael):**
while ML Kit is being launched or its result is awaited (`LaunchingScanner`,
`WaitingForResult`), the app scaffold - Home and its navigation host - stays
composed under `ScanFlowShell`: invisible (alpha 0), out of the accessibility
tree and inert for Back (`ShellInertLayer`), so the shell's Back guard keeps
Back. A cancelled scan returns to that same composition - scroll position,
loaded thumbnails and insets - instead of composing Home from scratch, which
showed as a flash of placeholders and a status-bar-high jump. From
`PreparingReview` on, Home stays out of composition until the review route is
current, as before; the successful scan-to-review path is unchanged. The list
also keeps its resolved readable thumbnails when it comes back to the
foreground - from the scanner or any other external activity - instead of
dropping every card to its placeholder: a readable copy removed in the
background (App Lock cleanup, cache TTL) surfaces as a failed image load and
repairs itself with one re-resolve, whose budget every start gives back.
How the insets stay (2026-12-01, `start-scan-cancel-offset`, Rafael: "Tak, B
po 2.3b"): the ML Kit activity hides the system bars, and the hidden scaffold
still lays out - for a frame its status bar reads 0, and on the way back its
navigation bar too. On the screens with `BeamTopLevelHeaderFrame` (Start, the
Folders hub, Favorites, Settings) in windows with the bottom shell slot, the
tab header and the bottom shell (slot, Scan, snackbar host) lay out on API 30+
on the bars' insets ignoring visibility (`core:ui` `BeamSystemBarInsets.kt`),
so the hidden scaffold keeps its layout: a cancelled scan returns to the same
card at the same offset also at the end of the list, and the header and the
shell do not flash on return. Outside this guarantee: the navigation rail
(`safeDrawing`), the open-folder list (`DocumentsTopBar`), search mode
(`SearchTopAppBar`, `SearchOverlay`) and API below 30 (the visible insets, as
before). Tests: `StartBarVisibilityInstrumentedTest`
(header), `ShellBarVisibilityInstrumentedTest` (slot, Scan, snackbar),
`BeamSystemBarInsetsTest` (API choice).

Current contract after the 2026-06-23 post-scan stabilization: scan/import
creates a validated app-private `PendingScanSession`; technical finalization
creates the secure PDF, thumbnail best-effort and hidden pending document row,
and enqueues OCR best-effort for that row. The document is not shown in
library lists/search/folder counts until PostScanReview commits it.
`Save document` commits the row, re-enqueues OCR only when none ran, and
counts scan quota at that point for scanned documents.
`Discard` returns the user to Home immediately after confirmation, while the
pending file/thumbnail/row and session artifacts are cleaned in a
non-cancellable local cleanup path. Cleanup failures are logged as safe cleanup
failures instead of showing a stale file-missing screen after the user has left
review. OCR status must not block preview or save during the first review.

OCR enqueue/cancel goes through `OcrScheduler`. Explicit discard/delete cancels
unique OCR work before file deletion when such work exists, and Home/list
startup cleans pending drafts older than 24 hours so crash/process-death
leftovers do not stay hidden forever.

OCR requested after a document write goes through `EnqueueDocumentOcrUseCase`
(C3, 2026-10-29), whose three modes keep the behaviours that differ on purpose:
`withoutStatus` for finalize and both restores (scheduler only; the use case
writes no status, so the row's OCR state is whatever it was or a worker sets,
and each caller keeps its own catch), `withStatus` for the A4 copy (`PENDING`,
then `FAILED` on failure), and `afterPostScanReview` for a saved review (as
`withStatus`, unless the OCR state read under the document's OCR write lock
shows `PENDING`, `PROCESSING`, or `DONE` with text; `NONE`, `FAILED`, `NO_TEXT`
and `DONE` without text are enqueued, and an unreadable state or a missing row
is too; SEC2n moved the read, the decision and the `PENDING` write under that
lock, see below). A status write other than `DONE` clears the extracted text and
the analysis fields, which is why `withoutStatus` never writes one. A failure
is reported before `FAILED` is written. Returning means the scheduler call
returned, not that WorkManager stored the work.

`withStatus` cancellation boundary (SEC2m, 2026-11-25), owned here and in the
use case KDoc:

- **Purpose:** a caller that leaves (the A4 copy or the post-scan save in
  `viewModelScope`) must not strand a row at `PENDING` without having asked
  the scheduler.
- **Invariants:** (1) From entry into `withStatus`, the caller's cancellation
  does not interrupt the sequence between a successful `PENDING` write and the
  `OcrScheduler.enqueue` call. The protection covers waiting for the OCR
  result-write lock from SEC2l. Durable acceptance of the work by WorkManager
  is a separate matter, because the adapter does not wait for the returned
  `Operation`; for the same reason, at `NONE` an earlier scheduler call by
  finalize means an attempt to request OCR, not certainty that the work is
  still queued. (2) A failure of the `PENDING` write or the scheduler call is
  reported and then `FAILED` is written even when the caller was cancelled
  meanwhile, and even when the report itself throws; that exception then
  reaches the caller (SEC2o). This sequence (`PENDING`, scheduler call,
  report, `FAILED`, all `NonCancellable`) has one site,
  `markPendingThenRequestOcr` in `:domain:documents`, shared with
  `requestOcrIf` below; each caller passes its own status writes and hands on
  its own cancellation afterwards. (3) The caller's cancellation reaches the caller after that
  sequence, so the call never returns normally once its caller is cancelled.
  (4) The read in `afterPostScanReview` stays cancellable: a caller
  cancelled there, whether the read fails or returns, writes nothing and asks
  no scheduler (since SEC2n the read runs under the lock, see below).
- **Consumers:** `CreateA4CopyUseCase` and `DocumentPostScanReviewCommands`
  (through `afterPostScanReview`), both run from `DocumentDetailViewModel`.
- **Tests:** `EnqueueDocumentOcrUseCaseTest` (1) "a caller cancelled after the
  pending commit still enqueues once, then is cancelled" and "a caller
  cancelled before the call still marks pending and enqueues"; (2) "a caller
  cancelled while a pending write fails reports, marks failed, then is
  cancelled" and "a caller cancelled while marking failed keeps the report",
  "a throwing report still marks the row failed, then its exception reaches
  the caller" (red without SEC2o); (3) the same three cancelled-caller tests; (4) `PostReviewOcrRequestTest`
  `aCallerCancelledDuringTheReadWritesAndRequestsNothing`.

`afterPostScanReview` decides under the OCR write lock (SEC2n, 2026-11-25),
owned here and in the KDoc of `EnqueueDocumentOcrUseCase` and
`DocumentOcrState.requestOcrIf`:

- **Purpose:** a saved review never interrupts a running recognition (a
  `PENDING` write plus the scheduler's `REPLACE`) and never overwrites a
  committed `DONE` with text by `PENDING`, which would clear the text and the
  analysis.
- **Invariants:** (1) The OCR state is read, the post-scan rule
  (`PostScanOcrEnqueuePolicy`, called only from the use case's lambda) is
  asked and `PENDING` is written under the document's OCR write lock
  (`DocumentOcrStateImpl.requestOcrIf`), so a worker's `PROCESSING` or a
  result's `DONE` lands before the read and is seen, or after the write. (2) A
  read that fails or finds no row still counts as "start OCR". (3) Up to and
  including the decision everything is cancellable: a caller cancelled while
  it waits for the lock, during the read or at the call writes nothing and asks
  no scheduler. (4) From a "start" decision on, the `PENDING` write, the
  scheduler call (a lambda from the use case, which stays the one enqueue
  site) and the failure fallback run `NonCancellable`: a failure of either is
  reported, then `FAILED` is written straight through the DAO under the held
  lock (the lock is not reentrant), and a cancellation that is not the
  caller's is such a failure; a throwing report still gets `FAILED` (SEC2o,
  the shared `markPendingThenRequestOcr`). (5) The caller's cancellation reaches the caller
  after the lock is released, so the call never returns normally once its
  caller is cancelled. `withStatus`, `withoutStatus`, the rule and the
  scheduler's `REPLACE` are unchanged.
- **Consumers:** `DocumentPostScanReviewCommands` (from
  `DocumentDetailViewModel`); the lock's other users are listed in
  `BeamDocs_Security_Privacy_Architecture.md` (OCR result write contract).
- **Tests:** `PostReviewOcrRequestTest` (red under a mutation that restores
  the base order, read outside the lock, where marked): (1)
  `aRunningRecognitionThatWrotePROCESSINGFirstIsLeftAlone` (red) and
  `aDoneResultCommittedFirstKeepsItsTextAndAnalysis` (red); (2)
  `anUnreadableStateOrAMissingRowStillEnqueues` and
  `thePostScanRuleOutcomesAreUnchanged`, plus the rule table in
  `EnqueueDocumentOcrUseCaseTest` "after review ..."; (3)
  `aCallerCancelledWhileWaitingForTheLockWritesAndRequestsNothing` (red),
  `aCallerCancelledDuringTheReadWritesAndRequestsNothing`,
  `aCallerCancelledBeforeTheCallWritesAndRequestsNothing` (red); (4)
  `aCallerCancelledInsideThePendingCommitStillEnqueuesOnceThenIsCancelled`,
  `aFailedPendingWriteIsReportedThenMarkedFailedWithoutEnqueuing`,
  `aSchedulerFailureIsReportedThenMarkedFailed`,
  `aForeignCancellationFromTheSchedulerIsReportedAndMarkedFailed`; (5)
  `aCallerCancelledWhileThePendingWriteFailsReportsMarksFailedThenIsCancelled`
  and the commit test in (4); `aThrowingReportStillMarksFailedThenReachesTheCaller`
  (red without SEC2o) for the throwing report in (4).

The deletion repair below is the one other direct enqueue;
`OcrEnqueueSiteTest` pins who may import `OcrScheduler` and call `enqueue` (by
name, without type resolution).

Expired-draft cleanup (C0.3, 2026-10-27; supersedes the repository-internal
cleanup that deleted first and cancelled OCR afterwards): each draft is a
separate call through `DeleteDocumentUseCase`, which cancels its OCR work
first and deletes it only if, inside the deletion transaction, it is still
`isPending` and older than the cutoff. A draft saved between selection and
deletion is skipped and keeps its row, files, registry states, journal and
intents; it is never re-planned for deletion. Because the cancel came first,
any outcome but a deletion (a skip, a failure, or a cancellation inside or
right after the deletion) re-enqueues OCR for a surviving row whose OCR is
unfinished (`NONE`, `PENDING`, `PROCESSING`). That repair is
non-cancellable; the failure or cancellation reaches the caller after it.
`OcrScheduler.cancel` is a request, not a guarantee
that a worker has stopped; a late worker on a deleted row finds no row to
write. An ordinary failure leaves only that draft; a cancellation stops the
cleanup. The user delete stays unconditional.

PDF guard note from 2026-05-25, updated 2026-08-02: after any scan/import PDF
is copied into app storage, BeamDocs validates that the file can be opened, has
at least one page, is at most 50 MB and has at most 150 pages before creating
thumbnails, DB rows or OCR work. PDF bytes from an untrusted SAF URI are also
bounded to 50 MB while copying into app storage; provider metadata cannot
bypass that limit. Invalid files and partial oversized copies are deleted and
surfaced as localized import/save errors. Signing keeps a separate 30-page
safety cap.
OCR selects a source per page (Slice 16c, 2026-09-13). A page whose own text
layer passes triage keeps that text whatever its neighbours hold; only pages
without usable native text go to bitmap OCR. Those pages share a budget of
`MAX_OCR_PAGES` (40) distinct pages in document order; native pages never use
it, and pages past it are recorded as skipped instead of rejecting the
document. A page that errors mid-OCR is recorded as failed and the text of the
other pages is persisted as a normal DONE result, with its page coverage in
the canonical OCR artifact. An extraction without any text is FAILED when a
page failed and NO_TEXT otherwise. A stopped worker is neither a failure nor a
retry. A native page whose text repeats suspect-encoding damage (Slice 16d) is
treated as a page without usable native text: it uses the same budget, and its
OCR text replaces the native text only when it passes the same page rules.
Otherwise the page is shown as unread or skipped, never with the damaged text.

Free users have every app feature and may create up to 60 committed documents.
Pro users may create unlimited committed documents. A scan, import, signed copy
and A4 copy each count as one; pending review rows do not. The technical PDF
acceptance limits remain 150 pages and 50 MB for every tier, with narrower
operation-specific safety caps where local rendering work is heavier. Restore
is never capacity limited.

2026-09-13 large-import recovery **supersedes the indefinite blocking curtain in
the June 18/21 transition notes for imports only**: once the import session review route is active,
its preparation curtain may remain for at most nine seconds without readiness.
Then only the curtain and shell Back interception are released; the existing
session screen owns Back and the explicit discard confirmation. The acquisition
guard remains active so pending notification navigation cannot replace review. Finalization
continues until the user chooses to discard. The timer never deletes a document,
never changes the source PDF, and does not release acquisition before a session
and its review route exist. Fast imports retain their normal preview handoff.

PDF import uses the Android content picker with
`ActivityResultContracts.GetContent()` / `ACTION_GET_CONTENT` and the direct
`application/pdf` MIME type (supersedes `OpenDocument`, 2026-10-02, Rafael), then
follows the same save/review path. The temporary read grant is sufficient because
the import copies the selected content into app storage before review; it does
not retain source URI access. The starting location and list/grid presentation
remain system-controlled; this contract does not guarantee a Recents start.
On A065 / Android 16, device QA on 2026-10-05 confirmed that changing the launch
contract alone preserves the remembered Downloads folder. Switching to Recents
and cancelling also preserves Downloads. Selecting a PDF from Recents updates
the remembered location, which survives cancellation and an app restart. A later
selection from another folder can change that location again.
After a URI is selected, BeamDocs still verifies that it looks like a PDF by
MIME type or `.pdf` display name before copying and running the existing PDF structure
validation. Do not use `EXTRA_INITIAL_URI` as a product fix for Android
DocumentsUI remembering its last folder; device pickers may ignore it or loosen
the visible file filter. On Start, import should stay discoverable through the
empty-state secondary CTA, contextual overflow where the screen already has a
natural action menu, and the right-side `Skanuj` long-press/custom accessibility
action. It must not compete with tap-to-scan and must not require a separate
global `+`.

No picker for the import intent (2026-11-28, Rafael). Before this, a device with
no app for `ACTION_GET_CONTENT` + `application/pdf` crashed on Import PDF
(observed on D1, 2026-11-28): the launch throws `ActivityNotFoundException`
synchronously and the result callback never runs.
- **Purpose:** Import PDF on such a device keeps the app running and tells the
  user, instead of crashing or leaving the acquisition stuck.
- **Invariants:** (I1) the app keeps running and shows `error_import_no_picker`
  on the shell's one `SnackbarHostState`. (I2) Only `pendingImportLaunch` goes
  back to `false`; the route and every other scan-flow field are unchanged, Scan
  and Import stay tappable, and a retry shows a fresh snackbar that replaces
  the previous one instead of queueing behind it. (I4) Only
  `ActivityNotFoundException` thrown by the PDF launch is translated; any other
  exception propagates unchanged, with no callback run and no log line.
  (I5) With a picker present the intent, MIME type, result and cancellation
  handling are unchanged. The trusted-external marker ordering (I3) is owned by
  `BeamDocs_Security_Privacy_Architecture.md`.
- **Consumers:** the import entries reaching `ScanFlowLaunchers.startImport`
  (decision in `launchImportPicker`, `navigation/ScanFlowLaunchers.kt`), and
  `StartupEffects` and `ReminderDeepLinkEffect` through the acquisition flag.
  Since 2026-11-28 (backup no-picker slice) the classification of I4 comes from
  the shared `:core:ui` helper `launchOrNoHandler` (`core/ui/launch/
  ExternalActivityLaunch.kt`); the flag reset, message and marker order stay in
  `launchImportPicker` and the behaviour is unchanged.
- **Checks:** `ImportPickerLaunchInstrumentedTest` (AC1-AC3, emulator D1, with
  mutations); D1 device steps for the base crash and the fixed snackbar and
  retry (AC4); D0 regression with a picker (AC5); the key in all 8 `:core:ui`
  locales and none in `:app`, PL/DE at 200 % font scale (AC6).

Normal scans default to fast processing. After ML Kit output has been copied
into app storage, BeamDocs treats the saved ML Kit PDF as the base file,
inspects whether it already satisfies the portrait A4 policy, and uses it
directly for validation, thumbnail generation, secure storage and OCR in the
default `ScanProcessingMode.FAST` path. If it is not portrait A4 or inspection
is unavailable, FAST records privacy-safe timing metadata and keeps the saved
ML Kit PDF instead of blocking PostScanReview on hidden A4 rasterization.
Imported PDFs bypass automatic A4 normalization and remain unchanged.

Auto Clean is no longer part of the default scan commit path. The existing
renderer-based enhancement remains available behind the internal
`ScanProcessingMode.HIGH_QUALITY` policy for a future explicit quality path.
That high-quality path runs Auto Clean before A4 inspection/normalization,
renders non-A4 effective scans into portrait A4 pages with fit-centered content,
and uses the same fail-safe fallback behavior. There is currently no Settings
UI, DataStore setting or user-facing scan-quality toggle.

Imported PDFs must be validated before deep processing: readable PDF structure,
reasonable size/page limits, corrupted/encrypted/0-page handling and a clean
recovery path without orphan files or rows.

Planned long-term review-flow contract:

- Introduce a durable `PendingScanSession` for scan and import, with statuses
  `CREATING`, `READY_FOR_REVIEW`, `FINALIZING`, `FINALIZED`,
  `FINALIZE_FAILED` and `DISCARDED`.
- `READY_FOR_REVIEW` means the staged PDF is app-private, validated and safe
  for preview, but there is no final document ID yet. The session is the source
  of truth for preview and draft metadata.
- `FINALIZED` means technical finalization completed: secure PDF, thumbnail
  status and hidden pending document row exist. This is still not the same as
  the user's `Save document` action, and OCR is deliberately not queued yet.
- `Save document` remains the conscious library commit. It commits the hidden
  pending document row, applies name/folder/signature/reminder choices, queues
  OCR best-effort and counts scanned pages for scanned documents. Double taps,
  rotation/restore and retry must not double-commit, double-enqueue critical
  work or double-count quota.
- Finalization must be idempotent and scheduled as unique WorkManager work by
  `sessionId`. After crash/restart, the session route reads both session state
  and work state: running/enqueued work keeps `FINALIZING`; missing work without
  `documentId` gets one automatic retry before `FINALIZE_FAILED`.
- Cleanup must protect active sessions with `activeLeaseUntil`, delete
  `DISCARDED` immediately, expire `FINALIZED` sessions after their hidden
  document row is stable, expire inactive `FINALIZE_FAILED` sessions after a
  longer delay, and purge very old inactive `READY_FOR_REVIEW` sessions so
  staging PDFs cannot accumulate indefinitely.
- A session whose `documentId` names a document that no longer exists is an
  orphan (supersedes "24h `FINALIZED` cleanup only when the document row
  exists", 2026-10-26, C0.2): finalization cannot run again for it, so a
  `FINALIZED`, `FINALIZING` or `FINALIZE_FAILED` orphan is released one day
  after its last update. This changes two retention windows for orphans only:
  `FINALIZE_FAILED` goes after one day instead of seven, and `FINALIZING`,
  never cleaned before, is now cleaned. Sessions whose document exists keep
  their windows. Absence is a `documents` existence query; a failed read
  releases nothing. Cleanup releases only the staged PDF of a session with a
  `documentId`; the thumbnail belongs to the document.
- Cleanup claims each session before releasing it, conditional on the status,
  `updatedAt` and lease it read, so a session opened before the claim is kept.
  The claim leaves the row `DISCARDED`, which is terminal: `markActive` and
  status writes refuse a `DISCARDED` row, and PostScan treats it as a session
  that is gone (no recovery, no finalization enqueue). Files are deleted first,
  their refs are retired only once no file is left, and the row goes last; a
  failed, cancelled or ineffective deletion leaves a claimed `DISCARDED` row and
  a still-resolvable ref that a later pass retries.
- Entering a session whose `documentId` names a document row that no longer
  exists reads as a session that is gone (supersedes "`FINALIZE_FAILED` with
  `recovery_document_missing` and a retry", 2026-10-26, C0.2c): the session
  route shows the existing unavailable-file error with no retry, back leaves
  without the discard dialog, no status is written and nothing is enqueued.
  The finalize worker reports such a session as `DocumentGone`, a terminal
  result, never as `AlreadyFinalized`. Cleanup releases the session as an
  orphan. Only a missing row counts: a row whose PDF is unavailable still
  exists and keeps the normal review path. One check,
  `FinalizedPendingScanDocumentVerifier` in `:domain:documents`, serves both
  PostScan recovery and the worker.
- Current implementation status as of 2026-06-21: Slices 0-9 are implemented.
  New scan/import results create a validated `READY_FOR_REVIEW`
  `PendingScanSession` and navigate to `postScanReview/session/{sessionId}`.
  The session route marks the session active and schedules technical
  finalization as unique WorkManager work by session ID; it creates the hidden
  pending document row, stores the secure PDF and thumbnail ref, and marks the
  session `FINALIZED` with `documentId`. It enqueues OCR best-effort once the
  row is attached; `Save document` re-enqueues OCR only when none ran. In the
  normal scan/import happy path,
  the session route may render the staged PDF
  first page only as a hidden handoff bitmap for `ScanFlowShell`, using the same
  target width as the final review preview. It must not expose its own
  placeholder/session UI as a separate visible screen. `FINALIZE_FAILED` remains
  the only state where the session route itself is the user-facing recovery
  screen with staged preview and retry/discard. After `FINALIZED`, the session
  route hands off to the existing
  `postScanReview/{documentId}` controller so current rename, folder,
  signature flag, reminders, pending-row commit, quota update and save-and-sign
  semantics are preserved. Discard from the session route cancels finalize work,
  removes staged artifacts and, if a hidden row already exists, cancels OCR and
  deletes that pending document through the repository. Successful save/sign
  completion deletes only the staged session artifact and session record. The
  legacy `postScanReview/{id}` route remains available for compatibility and
  any existing hidden pending document rows. On restart, the session route now
  also reads finalization work state: active work keeps `FINALIZING`, missing
  work without `documentId` gets one automatic retry, a repeated missing retry
  becomes `FINALIZE_FAILED`, and sessions with `documentId` verify the hidden
  document row before using the full review controller. Cleanup now applies the
  retention policy at the repository boundary: active lease protection,
  immediate `DISCARDED` cleanup after lease expiry, 24h `FINALIZED` cleanup only
  when the document row exists, 7-day inactive `FINALIZE_FAILED` cleanup and
  14-day inactive `READY_FOR_REVIEW` cleanup. Scan/import navigation no longer
  uses the legacy `postScanReview/{id}` bridge; it responds only to session
  ready states and routes to `postScanReview/session/{sessionId}`. The legacy
  document route remains available as a compatibility/deep internal entry for
  existing hidden pending document rows.
- Slice 0 adds regression coverage that pending document rows remain hidden
  from Home/list/search/folder queries before `Save document`.
- Slice 1 adds the `PendingScanSession` domain model/repository, Room
  `pending_scan_sessions` table in DB v18, repository implementation, DI binding
  and migration/schema assets.
- Slice 2 adds `CreatePendingScanSessionUseCase` in `:feature:scan`. It creates
  a validated app-private staged PDF, applies the current scan/import naming and
  effective-PDF/A4 policy, then writes a `READY_FOR_REVIEW` session. It does not
  create thumbnails, secure PDFs, visible/hidden document rows or OCR work.
- Slice 3 adds the session route/navigation bridge and minimal
  `PostScanReviewSessionViewModel`. Routes and debug timeline markers carry only
  `sessionId` or safe booleans/source labels, not staged PDF refs, paths or URIs.
- Slice 4 originally added staged PDF preview in the session route through the
  existing local renderer. After the final review handoff was completed, the
  normal happy path uses that preview only as handoff data for `ScanFlowShell`,
  rendered at the same target width as final PostScanReview. It is not exposed
  as a separate session preview screen. `FINALIZE_FAILED` still renders the
  staged preview in the user-facing recovery route. The route and saved state
  still carry only `sessionId`; raw paths, SAF URIs and staged refs remain out
  of navigation, logs and UI state.
- Slice 5 adds `FinalizePendingScanSessionUseCase` and unique WorkManager
  finalization (`finalize_pending_scan_session_$sessionId`, policy `KEEP`).
  The worker is a thin app-shell entrypoint; the use case owns thumbnail
  best-effort, secure PDF, hidden pending document row creation, session
  `FINALIZED` attachment. Secure-PDF failure maps to `FINALIZE_FAILED`; retry
  with an existing `documentId` verifies the hidden row and does not create a
  duplicate. OCR enqueue is intentionally deferred to the `Save document`
  commit path. The session ViewModel may render staged
  preview for `READY_FOR_REVIEW` and `FINALIZING` only to feed the hidden
  review handoff surface; already-rendered preview may be reused through
  `FINALIZED`. That must not make the session route visible before the final
  review route is ready. `FINALIZE_FAILED` may render the staged preview for
  recovery.
- Slice 6 wires save/discard integration through the existing `Save document`
  business path. `FINALIZED` sessions render the full legacy review controller
  for the hidden pending document; double-tap and rotation protection continue
  to live in the existing PostScan/Detail save guard. The save path also queues
  OCR best-effort after the pending row is committed.
  Session discard is a separate cleanup path for pre-finalized and finalized
  drafts and must not leave staged PDFs or hidden pending rows behind. Discard
  emits the navigation event immediately and completes cleanup in the local
  non-cancellable path so Home does not wait on file deletion.
- Slice 7 wires restart recovery in `PostScanReviewSessionViewModel` using
  session state plus WorkManager state. `FINALIZE_FAILED` keeps the staged
  preview visible, keeps document actions disabled, and offers retry/discard.
- Slice 8 adds repository cleanup for expired sessions. Cleanup removes staged
  PDFs and orphan pre-finalized thumbnails, while leaving committed library
  document rows and finalized document thumbnails untouched.
- Slice 9 removes the old scan/import document-id bridge from root navigation
  and tightens docs to the session-route contract. Root transition state now
  tracks only `sessionId`; `ScanFlowShell` remains only for external scanner
  launch/result waiting and session-route loading so Home does not flash during
  handoff.
- Future work must keep navigation/review/finalize/discard around session IDs
  without passing SAF URIs, file paths, OCR text, document titles or other
  sensitive values through routes, saved state, logs or diagnostics.

OCR quality contract:

- Scanned PDFs currently go through ML Kit OCR after BeamDocs renders PDF pages
  to bitmaps. The OCR render path must prioritize readable text quality over
  thumbnail-style speed.
- Imported digital PDFs should eventually try local native text extraction
  before OCR rasterization, with OCR as fallback for image-only pages.
- Smart Organization suggestions should be treated as confidence-based
  proposals, not guaranteed facts.
- Document language is independent from app language. OCR/Smart logic should
  work for PL/DE/EN documents first and stay open for more languages later.

### PostScanReview

PostScanReview is a check-decide-save screen:

- inspect the scan or imported PDF in the preview
- edit the document name in the name field
- choose or create a folder through the Folder row
- review a safe Smart name/folder suggestion before applying or rejecting it
- save intentionally, or discard

- **Supersedes the share, print, add-details, sign, due-date, OCR-chip and
  full-preview items (2026-08-30, Rafael; landed in #22 on 2026-09-01):**
  PostScan is a one-decision screen: the preview, the values Save writes
  (name and folder), the Smart card, then Save or Discard. Anything Detail
  covers better - sharing, printing, signing, the OCR status and its text,
  the full viewer, due dates and reminders - happens in Detail on the saved
  document. The top bar carries only Back and the title; PostScan has no
  overflow menu, quick-action row, OCR chip, full-screen preview or reminder
  sheet. Code owner: `PostScanReviewFormColumn`.

- **Title by source (2026-12-12, postscan-b P2; Rafael: „Skan: „Sprawdź skan”,
  import: „Sprawdź dokument””; the board wins: „robimy według mockupu który
  stworzyliśmy, jeśli to zmienia stare reguły to je nadpisujemy”).** Supersedes
  the one title `Sprawdź dokument` for every review. A scan review, its handoff
  curtain and the recovery screen of a scan session say
  `post_scan_review_scan_title` (`Sprawdź skan`); a PDF import review, its
  curtain and the recovery screen of an import session keep
  `post_scan_review_short_title` (`Sprawdź dokument`). When the source is not
  known (the live review before its document loads, a recovery screen whose
  session is missing, a curtain without a preparing source) the neutral
  `post_scan_review_short_title` shows. The live review reads
  `PostScanDocument.sourceType`, the recovery screen the session's source, the
  curtain the scan-flow shell's preparing source; one selector,
  `postScanTitleRes` (`PostScanReviewChrome.kt`), owns the choice, so the curtain
  and the review it hands over to never switch titles. Tests
  `PostScanTitleResTest`, `ScanFlowCurtainSourceTest`,
  `ScanFlowCoversBInstrumentedTest` (scan and fast import pairs),
  `PostScanReviewSessionScreenInstrumentedTest`. Routes, arguments and the
  transition timing are unchanged. Look: `BeamDocs_UI_System.md` ->
  PostScanReview.

OCR runs in the background and must not block the user from saving or discarding.
PostScan may start lightweight pre-save header recognition after the finalized
pending document is available. This helper reads only the first-page header ROI
and keeps its result in memory as a best-effort name/folder suggestion. It is
cancelled on Save, Discard, document change and route disposal; Save never waits
for it, retries it or depends on its result.
The 2026-06-19 review pass made this screen more preview-led: the document
preview owns the vertical space, and Discard / Save document share one sticky
decision row with Save as the dominant action (its OCR action and quick
actions are superseded by the 2026-08-30 entry above).
After the 2026-05-24 OCR review, PostScanReview should only communicate
confident recognition when analysis confidence supports it. Medium-confidence
results should read as possible suggestions; pending/processing states should
say that OCR is still running.

In PostScanReview a safe name suggestion replaces the metadata rows with a
small review banner. `Sprawdź` opens the review sheet; name and folder decisions
remain independent and no folder is created by Save. Saving an unresolved
pre-save suggestion is `DEFERRED`: it uses the base name and records no Smart
fingerprint, shadow telemetry or Smart-metadata clear. The temporary first-page
OCR result is never persisted as a saved suggestion; Detail may show a banner
only after full OCR produces one under the normal policy. In Detail every Smart
banner opens the review sheet, including a folder-only proposal; it has no
direct apply action.

Folder-only Smart proposals remain visible in the Folder row and through the
same review sheet. They never assign or create a folder implicitly. A correction
memory rule may be demoted only when that rule's folder proposal was actually
rendered in the review; a generic overflow move is never a rejection signal.
When full OCR is still pending, a high-confidence pre-save header category may
record the user's explicit folder choice in category preference memory. It does
not stand in for issuer-specific correction memory.

- **Supersedes 2026-09-25 (PostScan intuitive review, accepted target, pending
  implementation; plan `docs/codex/POSTSCAN_INTUITIVE_REVIEW_PLAN.md`):** a safe
  suggestion no longer replaces the metadata rows, and a folder proposal is no
  longer shown in the Folder row. The name field shows the current draft and
  the Folder row shows only the selected folder or `Bez folderu` (`Brak folderu` until 2026-12-07) - exactly the
  `folderId` Save will write; tapping it still opens the folder picker. The
  proposal is shown separately, below the values, in one Smart card with
  `Proponowana nazwa` and `Proponowany folder` (the app's copy since the
  2026-08-22 baseline; corrected here 2026-12-12, observed, the plan had said
  `Sugerowana` / `Sugerowany`) built from the existing,
  already-filtered suggestion data (no new OCR derivation, no bypass of the
  visibility or privacy policy); `Sprawdź` opens the same review sheet.
  Rendering the folder proposal in that card or the sheet counts as "rendered
  in the review" for correction-memory demotion. In the sheet, `Zamknij` is not
  a rejection and leaves the suggestion pending; `Zastosuj`, `Odrzuć sugestię`,
  the `DEFERRED` save, explicit `Bez folderu`, folder creation only on
  `Zastosuj` and the discard confirmation are unchanged.

- **Supersedes 2026-09-17 (plan slice 11, Rafael):** the PostScanReview Smart
  sheet opens with the proposed folder selected when the document has no folder
  and the user has not chosen `Bez folderu` in this review. `Zastosuj` is the
  explicit confirmation: a proposal whose name matches an existing folder
  (trimmed, ignoring case) selects that folder and the sheet lists it only once;
  a proposal with no matching folder is created on `Zastosuj`. Choosing
  `Bez folderu` in the sheet or the folder picker is an explicit choice: the
  Folder row stops showing the proposal and the sheet reopens on `Bez folderu`.
  Save still never creates a folder.

- **2026-12-03 PostScanReview folder picker is always fully reachable (Rafael,
  queue item 1 `postscan-folder-picker-scroll`).** Purpose: choosing a folder
  works for any number of folders, any font scale and either orientation.
  Consumers: `FolderPickerSheet`, called only by `PostScanFolderOverlays`
  (from `PostScanReviewOverlays`). Invariants and their tests
  (`FolderPickerSheetInstrumentedTest`, device QA D2): (i) the sheet is one
  scrolling area; `Bez folderu`, every folder and `Nowy folder` are reachable
  and tappable (instrumented: 40 synthetic folders; D2: 200% in landscape);
  (ii) tapping a row calls exactly one callback with the right argument and the
  sheet disappears (instrumented: folder, `Nowy folder`, `Bez folderu`);
  (iii) Back and a drag down close only the sheet and leave the folder as it was
  (D2); (iv) every opening starts at the top of the list (D2; the list state is
  not saved). The order "start `hide()`, then call the callback without waiting
  for `hide()`" is observed (observed), not required. No change to Save, Smart
  Organization, strings, App Lock or `FLAG_SECURE`.

- **2026-12-12 a blank name in the Smart sheet keeps the current name (Rafael,
  postscan-b P2: "Napraw w P2").** On `Zastosuj`, a name that is blank after
  trimming keeps the review's current name and records no name decision
  (neither confirmed nor corrected); the folder decision is unchanged. Before:
  the sheet applied an empty name with a corrected name decision and the review
  then showed the blank-name error. Owner: `PostScanSmartSheetInput.nameResult`;
  tests `PostScanSmartSheetInputTest` (JVM) and
  `PostScanSurfacesBInstrumentedTest.aBlankSheetInputKeepsTheCurrentNameOnApply`.

Pre-save header suggestions are provisional. Full OCR may replace a pre-save
auto-filled name or proposed folder when the user has not edited that field
manually. Explicit user choices stay authoritative: a typed title, an accepted
Smart name, a selected folder, or an explicit `Bez folderu` choice must not be
silently overwritten, and `Bez folderu` saves without a proposed folder name.

Folder auto-suggestions are policy-driven, not label-driven. PostScanReview and
Detail may expose a proposed new folder only when the category is on the
folderable allowlist, confidence is formally high and the document has no
current folder. The UI resolves its display name from the stable category key;
creation requires an explicit confirmation tap and Save never creates a folder
as a side effect. `OTHER`, unknown future categories, weak/medium confidence
and conflicts leave `folderId = null` so the document remains in Skrzynka.
Existing localized labels such as `Inne` are display copy only and must not
become automatic folder targets.

**Supersedes 2026-09-26 (OCR naming quality):** a Smart folder decision is one
of `ExistingFolder`, `ProposedCategory`, `Ambiguous` or `None`, resolved in the
order qualified correction memory -> explicit category preference ->
unambiguous alias -> proposed new folder. Suggesting an existing folder and
proposing a new one are separate permissions: existing folders for 11
categories (adds `insurance`, `official_letter`, `car`, `work`), new folders
only for `invoice`, `receipt`, `contract`, `tax`, `note`, `medical`, `bank`
with high confidence; `OTHER` and unknown categories get neither (Project
Memory owns the list). Several equal alias matches are `Ambiguous` regardless of folder order;
`Ambiguous` is not "no folder" and never proposes a duplicate. Neither no
suggestion nor ambiguity clears an existing name or selected folder, and no
suggestion never renames a document to `Scan`. Reading a suggestion never
creates a folder; an explicit user folder choice wins and is checked for
existence before it is applied. Plan:
`docs/codex/OCR_NAMING_FOLDER_QUALITY_PLAN.md`; no `Scan` since slice 2, the
folder decision since slice 5, the rest since slice 7.

**Supersedes 2026-09-26 (OCR naming quality, slice 7, Rafael):** a suggested
existing folder travels by ID for every source, alias included, while only
memory and category preference remain a learning signal. Confirming it in
PostScan or Detail moves the document to that folder, even after a rename; when
the folder is gone, confirming it does nothing and never creates a folder of
the old name. The PostScan pre-save header proposes a folder through the same
decision (high confidence only, without memory or category preference): an
alias folder in another language is that folder and a tie proposes nothing.
Full OCR's decision replaces the header's once it arrives.

**Supersedes 2026-09-26 (OCR naming quality, slice 4d, Rafael):** Detail used to
show a Smart suggestion only behind a visible issuer/type/date summary. A
qualified concrete title on a document whose type was not recognized is now shown
in PostScan and Detail without that summary, in the MEDIUM (review-only) band:
it needs a manual confirm, is never auto-applied or auto-prefilled, and ignore /
accept memory works as for any name. It unlocks no folder proposal, category or
learning, because it carries no type, issuer or confidence. Qualification lives
in `StandaloneTitleSuggestion` and needs every one of: OCR `DONE`, a non-blank
name, stored origin `CONCRETE_TITLE`, no analysis type and a HIGH privacy band.
**Extended by pre-save S2 (2026-09-27, Rafael):** the stored origin may also be
`ISSUER` when the issuer's own anchor confirmed its role (Project Memory owns
the rule); it behaves exactly like the stand-alone title above. The PostScan
pre-save header offers the same qualified name for a header without a type, as
a card for manual acceptance: no auto-fill, no folder proposal, no category.

Pre-save header suggestions use only privacy-safe templates. High-confidence
results may auto-fill untouched fields; medium/low confidence results are cards
only. **Supersedes 2026-09-27 (pre-save S3, Rafael):** the header's name is
exactly the shared Smart Naming decision (Project Memory) or no name. The
header no longer falls back to a type label of its own and has no private
safety filter; a generic label such as `Faktura` appears only when the shared
decision chose it. A header with a type but no shared name stays READY and
offers its folder alone, a MEDIUM-trust card for review. Names, addresses,
access codes, barcodes, identifiers and medical details stay out of PostScan
names through that shared policy.

**Supersedes the source-visibility clause of pre-save S3, R1 (2026-09-30,
Rafael):** imported PDFs in PostScan preserve their editable source filename
with existing extension/fallback behavior. The source policy suppresses all
three name proposals (correction memory, full OCR and pre-save) before the
card, sheet and save consume them. Smart suggests only a qualified folder;
the imported review sheet contains folder choices and no name field. Applying
or rejecting a folder preserves the current filename/manual edit and produces
no name acceptance, rejection or correction learning. Folder-only rejection
uses an explicit field scope and leaves the name available to Detail untouched.
After Apply the folder review closes even while full OCR remains pending.
Manual draft names and folder decisions survive late analysis and state
recreation. No folder proposal (including an ambiguous decision) leaves the
document without a Smart proposal; Save never creates a folder. Scans retain
their existing name proposals. This rule is PostScan-only: Detail still uses
the normal naming policy for saved imports, and saved names are not rewritten.

**Supersedes the PostScan-only clause of R1 (2026-10-05, Rafael):** Detail
applies the same source rule to saved imports. Its Smart row and review sheet
offer only a qualified folder, and the sheet has no name field. Applying or
ignoring that folder never renames the document and records no name
acceptance, rejection, correction or naming statistic; the stored name
proposal stays as it was. The rule follows the document's stored source type,
so imports saved earlier lose their Detail name proposal too. Manual rename is
unchanged, saved names are not rewritten, and scans keep their name proposals
in PostScan and Detail.

Receipt suggestions must use document structure, not only issuer extraction.
When OCR contains explicit fiscal receipt context such as `PARAGON FISKALNY`,
tax/payment markers and receipt layout evidence, it should classify as a receipt
and may propose a safe receipt folder/name even if the store name is missing or
blocked by noisy table tokens such as `RABAT`.

Reminders are local and user-confirmed. Since 2026-08-30 they are set in
Detail only; PostScanReview has no reminder sheet (the pending-draft flow
that `Save document` committed and `Discard` deleted is superseded by the
PostScanReview entry above). Reminder work is scheduled locally through
WorkManager by stable `reminderId`. OCR may prefill a due
date only when exactly one strong candidate wins, and the visible due-date row
should stay hidden unless a manual date exists or the OCR candidate is strong
enough to deserve user attention. Ambiguous dates fall back to manual entry.
The date picker selects a calendar day, storage keeps stable
`yyyy-MM-dd`, and reminder options such as no reminder, same day or days before
map to scheduling behavior without treating the due date as a timezone timestamp.
Relative payment terms such as `net 30` may become a suggestion only when OCR
also finds a trusted invoice/issue date in the document; service, delivery, scan
or OCR processing dates are not valid base dates.
Saving a reminder while system notifications are disabled remains valid. The
reminder UI must offer a clear recovery path to request or enable BeamDocs
notifications; do not present this only as a missing Settings category.

Saved due dates have two entries (S4a, 2026-12-07; supersedes the Foldery
`Terminy` shortcut and "a full screen, not a top-level bottom-nav
destination"): the `Terminy` tab and the Start `Terminy` tile, which switches
to that tab through the same tab switch as the bar and the rail. One word per
concept: `BeamDocs_Project_Memory.md` Reminder vocabulary. No bottom-nav item
shows a saved-reminder clock badge.
The full reminders list groups saved reminders into Overdue, Upcoming and Later,
sorts each group by `dueDate`, opens the linked document on tap, and can delete a
reminder with best-effort cancellation of its scheduled WorkManager reminder.
Status is calculated from the local device calendar date, not reminder permission
or WorkManager state.

Terminy (the former Przypomnienia list) is a top-level tab on route
`dueDates` (S4a, 2026-12-07; supersedes the nested route
`documents/reminders?origin=`, removed with its origins and back arrow):

- *Purpose:* the one full list of saved due dates.
- *Invariants:* the root header `Terminy` is the shared tab-root header without
  a back arrow; the tab and the Start tile restore Terminy's saved stack like
  every tab; the empty state opens the nested "all documents" list with origin
  `dueDates`, Terminy stays lit and Back returns to the Terminy root; Detail
  opened from Terminy returns to Terminy at the same place; system Back on the
  idle root follows the rule for every top-level tab other than Start (it
  returns to Start and Terminy opens fresh on its next visit, "Back on a tab
  root" in Redesign Decisions; corrected 2026-12-07); Scan is
  shown and enabled as on the other document tabs; an idle Terminy clears stale
  acquisition chrome like the other tabs, while a running scan or import keeps
  its guard.
- *Consumers:* bottom bar and rail, the Start `Terminy` tile, Detail return,
  the shell transitions, startup reveal (Terminy resolves as any other route).
- *Tests:* `TopLevelNavigationContractTest` (set, order, route, origin, tile
  action), `ShellTabSwitchInstrumentedTest`, `AppNavGraphHostInstrumentedTest`
  (forwarder), `BottomNavigationInstrumentedTest`,
  `NavigationRailInstrumentedTest`, `StartupRevealDecisionTest`,
  `StartupMaintenanceEligibleTest`.

Each reminder renders as the shared document card. Its menu is narrowed to
editing and removing the due date, because the other card actions resolve on
`DocumentsRoute` and this route does not pass through it; long-press selection is
off for the same reason. Removing a due date still asks for confirmation before
it deletes. The empty state offers a way into the document list rather than only
stating that nothing is saved.

#### Reminder scheduling semantics

A reminder is a local due date, an optional local notification time and an
offset option. The reminder sheet in Detail exposes three rows and follows
these rules (PostScanReview has had no reminder sheet since 2026-08-30):

- A document owns exactly one reminder. Reopening a sheet edits the existing
  record; it never adds a second one.
- A new manual reminder starts with no due date. Save stays disabled until the
  user selects a calendar day; the picker opens on the current local month with
  no day selected. An existing record or one strong OCR candidate may prefill it.
- The notification time is stored as `HH:mm` and defaults to 09:00 when absent.
  An unusable stored value is shown and scheduled as 09:00 rather than as a
  reminder that can never fire.
- Local means local to the device's current time zone, evaluated when the work
  is scheduled - not a fixed offset captured at save time.
- Changing either the date or the time re-resolves the offset options. An option
  whose moment has already passed stays visible but disabled, so the sheet
  explains the gap instead of hiding it; a selected option that becomes
  unreachable is replaced, never silently kept.
- Nothing fires immediately. A moment that is not strictly in the future
  enqueues no work and cancels work that already exists.
- Scheduling uses WorkManager only. No exact alarms, no repeating alarms, no
  snooze and no catch-up for a reminder whose moment passed while the device was
  off.
- A reboot, a manual clock change or a time-zone change re-derives every
  committed reminder's moment in the zone that is current then, and cancels work
  that is no longer reachable. Pending reminders are excluded - the post-scan
  save is what schedules those.
- Tapping a due-date notification opens that document. The request is held, not
  discarded, while the shell cannot navigate (startup, App Lock, onboarding),
  and is never consumed while a scan or import is in progress - an in-flight
  acquisition must not be interrupted by a notification.

### Document Detail

Detail is the saved-document workspace, not the main post-scan decision screen:

- preview and read the document in the local PDF workspace
- show the document name in the app bar and keep static metadata out of the
  main workspace unless a later secondary information surface owns it; tapping
  the name of a loaded document opens the rename dialog (2026-12-14), the same
  one as `Rename` in the overflow sheet, and nothing else on the bar acts as
  rename in Original mode, while loading or while editing
- expose OCR text through an explicit action row that opens the persistent
  `DocumentViewer` OCR panel
- the OCR panel has one text (2026-09-17): what it shows, what selection covers,
  what "Copy all" puts on the clipboard and what Share sends are the same string,
  with entity highlights and the word count computed against it. Lines and the
  blank line between paragraphs are preserved; page numbers and other headings are
  never added to it. The original appearance stays in the PDF preview
- the panel reads a document by its geometry when the stored layout has one -
  down the page, left column before right, a label joined to its value only when
  that pairing is unambiguous - and falls back to the extracted order whenever it
  is not. No existing document is re-OCRed for formatting
- offer fast actions for Share, Sign and Reminder
- keep Detail's overflow sheet for secondary actions, in four groups without
  headers: rename (first row since 2026-12-14) and move to folder; print, open
  externally and show original (when there is one); document information and
  forget the issuer pattern (when one is learned); delete.
  **Supersedes, 2026-12-16 (podglad-b P4 `podglad-b-more`; Rafael 2026-12-12 „robimy według mockupu który stworzyliśmy, jeśli to zmienia stare reguły to je nadpisujemy”, extended to Podgląd by R1 2026-12-14 („a, as default”, D6 and D10); build „Buduj”, 2026-12-16)** the
  earlier list and its order: add/remove favorite leaves the sheet (the
  top-bar star is its only entry since this slice) and "Change document type"
  moves into Document information. Delete and forget keep their confirmations
  and owners; only the rows' positions change.
  Since 2026-09-25 the rail's `Więcej` is its single entry; the top bar has no
  `⋮` (it only duplicated the same sheet) and no Share.
  **Supersedes, 2026-12-15 (podglad-b P2 `podglad-b-screen`, board `B-Podglad`;
  Rafael 2026-12-12 „robimy według mockupu który stworzyliśmy, jeśli to zmienia
  stare reguły to je nadpisujemy”, extended to Podgląd 2026-12-14 „a, as
  default”)** the title's place: the name now stands left, after a round Back,
  in B `titleLarge` on one line (`MiddleEllipsis`), instead of centred; its
  rename tap and its 48dp target stay. The board's top-bar `⋮` is not adopted
  (the boards disagree), so `Więcej` stays the single entry. Look: UI System ->
  Document Detail
- **target (R0, 2026-11-26; implementation pending, R5 in
  `docs/codex/PAGE_TOOLS_PLAN.md`):** the overflow sheet gains "Edit pages",
  a thumbnail grid where the user turns pages (90° steps) and reorders them in
  one draft session. Save commits one revision of the same document; Cancel
  or exit with changes asks Save / Discard / Keep editing, as in Fill. A page
  with Fill and Sign elements cannot be turned and says why; it can be moved.
  An owner-password PDF or a document over the limit shows the reason instead
  of the action. Whether the grid needs its own route is decided in the R5
  scope table. "Show original" then shows the source unrotated and in source
  order, and page numbers that refer to OCR (coverage notice) or to elements
  are shown as displayed page numbers

Detail V2 makes the local PDF workspace the default document-open flow.
External preview is explicit-only through overflow `Open externally`; tapping a
document from Home, Folders, search, reminders or signed-copy return paths must
not launch an external PDF viewer. Print also stays in overflow. The bottom page
indicator visually uses `1 / N` while accessibility labels use localized
`Page 1 of N` copy.

Document Viewer flow:

- routes pass only `documentId`; OCR text, paths, URIs, bitmap payloads and raw
  PDF state never enter route arguments or `SavedStateHandle`
- `PdfViewerUiState` owns page, zoom, pan and renderer state; OCR panel motion
  must not reset or recreate it
- `DocumentTransitionOrigin` and `DocumentThumbnailHandoff` are in-memory
  transition handoffs only and are cleared after pop/app-lock cleanup
- as of 2026-10-09 (Rafael, after a second Luma recording; supersedes the
  2026-10-08 crossfade below for its motion and its Back): the pair moves
  along one horizontal axis - the list slips 40 dp to the left and fades while
  Detail arrives 40 dp from the right and fades in, 180 ms, and Back runs it
  the other way in 220 ms with a slow start. The tabs and Scan leave and return with the list; on Back
  they are drawn with the returning list but take no touch until the popped
  Detail has left composition. Back onto a list is not previewed: the gesture
  changes nothing while held, and on release runs the same motion as Detail's
  Back button. Detail's own Back owners (signing, OCR panel, sheets) still take
  Back first, and every other way out of Detail keeps the predictive Back
- as of 2026-10-08 (Rafael; supersedes the 2026-09-21 slide below for its
  motion only): the same list <-> Detail route pair crossfades - Detail fades
  in from a 1.04 zoom over 220 ms while the list fades out in place, and Back
  reverses it - instead of sliding. The bottom slot stays measured under
  Detail, so the list underneath keeps its bottom clearance and never reveals
  the row the tabs covered. Everything else below - which routes take part,
  the thumbnail handoff, viewer release at the end of the animation, Back
  order and the predictive gesture - is unchanged
- as of 2026-09-21 (supersedes the 2026-07-17 crossfade and the shared-element
  thumbnail model, which is removed): Detail opened from Start, a filtered
  list, Folders, Favorites, search results or Reminders - including the card
  menu's Sign and Due date - slides in from the right edge as one full-screen
  surface (background, page, top bar, bottom actions) over the list, which
  holds still underneath. Back slides it out to the right, revealing the list.
  220 ms (`BeamMotion.durationScreenTransition`, `easingStandard`); instant
  when system animations are off. The route pair is owned by
  `DocumentDetailTransition.kt`. The slide does not wait for the PDF render:
  the thumbnail handoff stays up until page zero is ready. Every other
  transition into or out of Detail keeps its previous motion, including the
  signed copy replacing its original
- Detail's own chrome never fades on its own; it moves with the screen. The
  PDF page stays rendered while Detail slides out; the viewer is released
  when the route's content is disposed at the end of the slide
- **Detail deleting its own document (Rafael, 2026-12-05, `detail-delete-flash`
  scope v3 with amendment 3a):** *Purpose:* from the confirmed `Usuń` in
  Detail's own menu until Detail has left, it keeps showing the document it is
  deleting, as it was, and takes no input; it never shows the file-missing
  screen for a document it deleted on purpose. *Invariants:* (I1) from the
  confirmation until the screen is gone, Detail shows the last loaded content of
  that document; its row disappearing - before the delete returns, or only
  after the automatic return was sent - is not a missing file and does not
  turn into `FileNotFound`. (I2) Meanwhile the workspace accepts no action:
  the delete starts once and the automatic return is sent once. (I3)
  Meanwhile the whole Detail screen (top bar, page, OCR panel, dock, snackbar)
  keeps its look and place but takes no touch and is not in the accessibility
  tree; after a failed delete it takes both again. (I4) A failed delete shows
  one `error_delete_failed` snackbar (observed), does not leave, and Detail
  shows the newest state of the document (`FileNotFound` only when its row or
  file is gone by then). An outcome belongs to the screen that still shows
  that document: when the instance already shows another document, the
  outcome changes nothing on screen, sends nothing, and frees only the state
  of that one delete, never a delete of the shown document started meanwhile.
  (I5) A delete cancelled with the screen sends neither the return nor the
  error; what it already committed finishes as before, and the next Detail
  for that document starts without any deleting state. (I6) A document
  missing without a delete from this screen - on entry or later - still shows
  `FileNotFound`, and its `Usuń` deletes the opened document and returns.
  *Consumers:* `DocumentDetailRoute`, `DocumentDetailScaffold` and the body
  (`uiState`, `Success.isDeleting`), `DocumentDetailRouteEvents`
  (`NavigateBack`, `ShowError`), the PDF viewer in Detail (stays attached
  until the exit, as on a plain Back), PostScan (its own instance; it never
  sends `DeleteClick`, so the flag stays `false`). *Tests per invariant:*
  I1, I2 - `DocumentDetailViewModelTest` "own delete keeps the document and
  drops every action while the row is gone before the result", "own delete
  keeps the document when the row is gone only after NavigateBack"; I3 -
  `DetailRouteHostInstrumentedTest.deletingBlocksEveryTouchUntilTheDeleteFails`;
  I4 - "failed own delete reports once, stays and accepts actions again",
  "own delete failing after the row is gone reports once and shows file not
  found", "failed own delete follows the newest document state, not an
  earlier missing row", the two "... no longer observed ..." tests and "a
  finished delete of a document no longer observed keeps the delete of the
  shown document"; I5 - the two "own delete cancelled ..." tests and
  `DocumentDetailDocumentActionsCancellationTest`; I6 - "unavailable document
  emitted by repository renders file not found", "a row missing on entry
  ...", "a row gone without a local delete ...". *Not promised:* that system
  Back is blocked during the delete. It keeps its established owners and may
  leave Detail before the delete returns; the automatic return that arrives
  after that committed pop then does nothing, so the list under Detail stays
  (Detail leaves once, below). Also not promised: a hardware keyboard, a
  dialog or sheet already open at that moment (its own window), and a page
  render requested just before the block, which may meet
  files that are being deleted and show a page error.
- Back order is unchanged: an overlay closes first, then signing, then an
  open OCR panel; only then does Back leave the document. With OCR collapsed
  and nothing open, system Back belongs to the navigation host, so the
  predictive gesture drags the whole Detail and a cancelled gesture leaves it
  in place
- the transition ends when the popped Detail's content is disposed, not on a
  timer: `DocumentTransitionCoordinator` clears its in-memory handoff then,
  unless a new Detail already took its place. The bottom navigation and Scan
  stay hidden and take no input while any Detail content is on screen,
  including one still sliding out
- **Detail leaves once (Rafael, 2026-12-06, `detail-return-once`, work order
  item 10):** *Purpose:* one Detail entry leaves the back stack at most once,
  so a second return inside the same exit (system Back during the delete,
  then the delete's automatic return; two automatic returns) never pops the
  surface under Detail. *Invariants:* (L1) a return from Detail acts only
  while that Detail entry is the committed current back stack entry; then it
  leaves exactly once, and with nothing beneath it still reaches the origin
  fallback. (L2) A return from a popped Detail that is still sliding out, or
  from an older Detail after a newer Detail entry of the same document became
  current, does nothing: no pop, no fallback navigation, no change to
  `DocumentTransitionCoordinator`; the disposal of the popped content still
  clears the handoff and restores list chrome as before. (L3) A return from a
  Detail still on the back stack but covered by another destination (for
  example the paywall) does nothing (before: it popped whatever was on top).
  The single owner is `navigateBackFromDocumentDetail` (`AppDestinations.kt`).
  The rule is about the back stack entry, not the document: a single-top
  Detail-to-Detail navigation keeps the same entry, and an outcome of a
  document that entry no longer shows belongs to the view model (I4 above).
  *Consumers:* every Detail return through it - the loading top bar arrow
  (`DocumentDetailScaffold`), the loaded and `FileNotFound` `BackClick`
  (`DocumentDetailScreenParts`, `DocumentDetailViewModel`), the own-delete and
  orphan-delete `NavigateBack`, the list Back handler and the Detail-owned
  predictive Back commit. Outside it, unchanged: Back the navigation host owns,
  PostScan's own `NavigateBack`, and the event producers. The event's Back
  telemetry (`onDetailBackTap` in `DocumentDetailRouteEvents`) stays outside
  this guarantee, and the delete commit stays with the deletion layer
  (`DocumentDeletionImpl`). *Tests per invariant:* `DetailReturnOnceInstrumentedTest`
  (androidTest; real helper, list Back handler, coordinator and motion; the
  Detail destination's event collector and disposal are modelled, since the
  real route needs Hilt and data): L1 - "a cancelled gesture keeps Detail and
  a fresh Back returns once", "a current Detail with nothing beneath falls
  back to its origin"; L2 - "Back then NavigateBack over Start keeps the same
  Start entry", "... over Folders keeps the same Folders entry", "two
  NavigateBacks in one exit over Folders leave once", "a late return from an
  old Detail leaves the newer Detail and its handoff", "a stale return during
  the exit leaves the coordinator to disposal"; L3 - "a return from a covered
  Detail leaves the cover in place". *Observed, unchanged:* the reverse order
  (the automatic return first, then a user Back during the exit) is not taken
  by Detail's handler; in the model the Back reached the activity. Not
  verified in the production shell
- **Detail takes no input once it is not the current entry (Rafael,
  2026-12-06, `detail-exit-input-block`, work order item 13):** *Purpose:* a
  Detail the user has left, or that another destination covers, cannot start
  Share, Sign, Due date, More (Move, Rename, Delete, Open externally, Document
  information), OCR panel actions, a snackbar action or the `FileNotFound`
  delete. Before, a popped Detail kept taking touches for its 220 ms exit
  (Share reached the view model, More opened its sheet). *Invariants:* (X1)
  while Detail is composed and its back stack entry is not the committed
  current entry (popped and still sliding out, or covered by a destination
  pushed on top), the whole screen - top bar, page, OCR panel, dock, snackbar;
  Loading, loaded and `FileNotFound` alike - keeps its look and place but takes
  no new touch and is not in the accessibility tree. It is the own-delete
  block's mechanism and extent (I3): one shield and one semantics clear in
  `DocumentDetailScaffold`. *Boundary (variant A, Rafael):* the block starts
  when the shield is installed, in the frame after the commit (measured: one
  frame). A press that went down before it (already in progress, including
  multi-touch while Back is pressed) or a new down in the same frame as the pop
  keeps its old target; key events (hardware keyboard) and system Back are not
  blocked (Back keeps its owners, X4; observed, unchanged: Detail's own Back
  handlers stay enabled while it is covered or sliding out); a
  dialog or sheet already open in its own window is not covered (as in I3).
  (X2) When the same entry is the committed current entry again (the cover
  popped), it takes both again. (X3) A Detail entry is current from its first
  composed frame: the observation starts from the synchronous answer, not from
  the flow's first delivery, so entering Detail, including Loading, is
  unchanged. (X4) Unchanged by this rule: Detail's Back ownership
  (`navigationOwnsCollapsedBack` and its handlers), the entry requests
  (reminder sheet, signing, thumbnail handoff), disposal (handoff cleared, list
  chrome restored once), and work or events started before the cutoff (an
  already started delete, share preparation or a queued view-model event keeps
  its handling and owner: I1-I6, L1-L3). A failed own delete clears
  `isDeleting`, but the screen stays blocked while not current; a cancelled
  Back keeps the entry current and interactive. "Current" is L1's rule,
  `NavController.isCurrentEntry` (`CurrentBackStackEntry.kt`), the one
  predicate behind `navigateBackFromDocumentDetail` and `documentsCurrentEntry`
  too: entry identity, and a predictive gesture changes it only on commit.
  *Consumers:* `DocumentWorkspaceDestinations` (the Detail destination, the only
  producer, through `rememberEntryTakesInput` into
  `DocumentDetailRouteArgs.takesInput`), `DocumentDetailRoute` (forwards it into
  `DocumentDetailScreenState.takesInput`), `DocumentDetailScreen` ->
  `DocumentDetailScaffold` (the one consumer that blocks). Test doubles: the
  feature androidTests that build `DocumentDetailScreenState` directly default
  to taking input; `StartReturnScene` keeps its own model of the current-entry
  comparison. PostScan has its own screen and consumes neither. Tabs and Scan
  during the exit keep their own owners. *Tests per invariant:* X1 -
  `DetailRouteHostInstrumentedTest` "a Detail that is not current blocks every
  touch and comes back" (loaded screen, text panel open, snackbar action,
  `FileNotFound`, Loading; flag driven by the test) and
  `DetailExitInputBlockInstrumentedTest` "system Back / top bar Back leaves
  Share, More, Sign, top bar Back blocked" (+1 frame, +48, +176 ms; real screen,
  motion, Back helpers and `rememberEntryTakesInput`, view model modelled),
  boundary "the block starts in the frame after the commit"; X2 - "a covered
  Detail takes no input until the cover is popped" and the feature tests'
  "comes back" half; X3 - "a Loading Detail takes input from its first composed
  frame"; X4 - "a failed delete while not current stays blocked until current
  again", "a cancelled host Back keeps Detail interactive and a committed one
  leaves once", "the list entry under Detail is current only again on return",
  and `DetailReturnOnceInstrumentedTest`. `DetailTakesInputWiringTest` (JVM)
  checks both handoffs at source level, since the real route needs Hilt

Primary action rules:

- Share -> BeamDocs share path
- Sign -> sign document when eligible
- Reminder -> add/edit/delete one local due date; v1 stores date, notification
  time and reminder option only, without a note field
- OCR action row -> persistent in-layout OCR panel with collapsed, half and
  expanded states, selectable text, copy/share and accessibility actions; no
  manual OCR rerun (Project Memory supersedes, 2026-09-13). When the stored
  coverage lists failed or skipped pages, the panel names them above the text
  as the displayed page numbers of the revision Detail shows (page tools R3c;
  OCR itself still runs on the source pages); when that page order is not
  known it shows the title only, without page numbers; unknown coverage of
  older artifacts and complete coverage show nothing
- in a window of compact height (a phone in landscape, below 480 dp tall and at
  least 600 dp wide) the OCR row, the rail and the signing bar sit in a column
  beside the page, and the OCR panel opens inside that column instead of across
  the page; the panel states, Back rules and actions are unchanged (Rafael,
  2026-09-14)
- outside the editor, while the OCR panel is half or expanded, the page above
  or beside it takes no touch (no zoom, pan or page turn) and is hidden from
  accessibility services, in both layouts (work order item 11, 2026-12-06;
  proven on the emulator for half, not for expanded or a real rotation)
- overflow Open externally -> external PDF viewer via explicit user choice only
- overflow Move to folder -> existing folder picker/create-move behavior
- overflow Document information -> creation date, PDF type, file size when
  saved metadata is available, page count, and the document type (the
  picker's own label; a missing or unrecognised stored type reads "other"
  (`analysis_type_other`)). Its one action, "Change document type", closes the
  sheet and opens the existing type picker, which saves on selection;
  dismissing it writes nothing (since 2026-12-16, `podglad-b-more`)

Back rules:

- when OCR is half or expanded, Back/predictive Back collapses OCR and leaves
  Detail open
- when OCR is collapsed, Back returns to the originating list through the
  thumbnail reverse transition or the fade fallback
- cancelling predictive Back must restore the previous OCR panel position and
  must not navigate away

Reminder state rules:

- no due date shows neutral `Termin` (`Przypomnij` until 2026-12-07) / bell treatment
- scheduled reminder shows the saved local date with subtle accent treatment
- overdue reminder uses the dedicated `overdueContent` token, without a
  container or decorative border
- today is not overdue; yesterday is overdue, calculated from the local device
  calendar date or an injected test date
- deleting a reminder requires confirmation and removes it from Detail and the
  saved due-date lists

### Sign Document

**2026-11-26 page layout (R0; implemented for Fill in R2-R3b, 2026-11-27;
no screen creates a layout until R5, `docs/codex/PAGE_TOOLS_PLAN.md` sections
4.1-4.2):** once a document has a page
layout (turned or reordered pages), Fill opens on the displayed layout, not on
the bare source: pages appear in the displayed order and turn, and the
suggested signature field is detected on that same base. Elements stay on
their page when pages move. Removing every element and saving returns to the
original only when the layout matches the source; otherwise the layout stays
as a revision. The rules below still describe a document without a layout.

**2026-10-23 editor polish (`docs/codex/FILL_SIGN_UX_POLISH_PLAN.md`):** S1
is implemented. For S2-S4 the rules below stay in force until the named stage
lands, and each change gets its own dated `supersedes` entry here when it does.

- S1, approved by Rafael 2026-10-22, implemented 2026-10-25 (R6 on
  `codex/fill-sign-r6`; A065 QA 2026-10-25). **Supersedes** "While typing, the page
  shrinks to fit above the keyboard" (2026-10-18) below. Opening the keyboard
  for a text/date draft keeps the edited element's on-screen size at 1x, 2x
  and 4x. The view moves only as far as needed to keep the element inside the
  page window above the panel, and typing never moves the page. IME Back, Done
  and closing the keyboard do not Fit the page: the user's zoom and pan stay.
  While the keyboard is open the page is drawn as wide as the tray (variant b,
  Rafael 2026-10-25). Stored coordinates and the PDF are unchanged; PostScan
  and the plain viewer keep their behaviour.
- S2, planned, awaits Rafael (R5): a pinch that starts on the background or an
  unselected element moves the view; for a selected element the plan
  recommends that two fingers always move the view. It would supersede the
  Slice Z first-finger rule below.
- S3, planned, awaits Rafael (R6A): a tap outside a draft no longer moves a
  new text draft.
- S4, planned, awaits Rafael (R6A, after the R0S spike): a text field on the
  page instead of the input panel above the keyboard.
- Package A selection bar, size adjustment, system Back order and large-font
  layout: proposed by agents in the plan's section 4b (points marked P), not
  approved.

**2026-10-18 target (R0; implementation pending):** supersedes the mandatory
signature, Add/dialog and new-copy flow below. Detail remains the only editing
surface; existing page-entry rules, signing limits and source options remain.
Runtime on `codex/fill-and-sign-r4` (R4b-R4f): saves revisions of the same
document; entry, title, top-row close/Save, the tool bar, the
Signature-only source sheet, the contextual row, tap-to-place, the
keyboard field, the exit question and original preview follow the target.
In original preview the dock holds only `Udostępnij oryginał` and `Wróć do
aktualnej wersji` - no Reminder, More, OCR dock or Smart suggestion
(Rafael, 2026-10-19) - and a background or App Lock resume reopens the
original, not the current file. While typing, the page shrinks to fit above the keyboard
(Rafael, 2026-10-18; superseded 2026-10-25 by S1 above). Back or close asks only when something would be lost:
changes since the opened revision, or text typed into the open field (an
empty field alone leaves). Keep editing is also the question's Back and
outside tap. Discard leaves; the next entry loads the last saved revision. A
failed Save from the question stays in the editor to retry; a save in flight
is aborted by Back or close instead of leaving.

```text
Detail: Fill -> Text / Date / Check mark / Signature -> place/edit -> Done -> Save -> same document Detail
```

- Entry is `Wypełnij` (Fill), including on already edited documents; editor
  title is `Wypełnij i podpisz` (Fill and sign). Signature source opens only
  after choosing Signature; cancelling it returns to the editor.
- `Wypełnij` (Detail dock, current page) and `Podpisz` (document card menu,
  last page, signing armed - see the Detail signing contract below) are two
  entries to this one editor. Rafael, 2026-12-07 (flow fix 1): keep both labels;
  do not unify them in a terminology pass.
- Zoom while editing: R4d1 kept it off. Superseded 2026-10-19 by Slice Z
  (`docs/codex/FILL_AND_SIGN_LITE_PLAN.md`; implemented on
  `codex/editor-zoom`, device QA passed 2026-10-19): two-finger pinch only, no double
  tap in the editor (`DocumentPageZoomGestures.PinchOnly`); a gesture whose
  first finger lands on an element belongs to that element, every finger of
  it; above 1x one finger pans and the pager is locked; touch targets,
  selection frame and slop keep their size on screen; the view resets to 1x
  only when the editor is left (successful save, Discard or a clean close),
  a failed save and Keep editing keep it. Ordinary Detail keeps double-tap
  zoom. As of 2026-10-25 (R6e, A065 QA 2026-10-25) the user can also reset it: while
  the current page is zoomed above 1x the editor offers `Dopasuj stronę` (Fit
  page), which puts that page back at 1x. It keeps the keyboard's size
  compensation and never changes elements, the session or the unsaved state.
- Text/Date use the UI System's input panel immediately above the keyboard,
  with live page preview. Done accepts a field into the session, not the PDF;
  Save commits all changes. OCR controls are hidden during editing.
- Successful Save returns to current Detail with `Zapisano zmiany`, no copy
  or automatic share. Failure stays retryable. Ordinary sharing always uses
  the current committed result. Preserve normal dock styling; no permanent
  element-count or form-completion badge. Element presence is not proof that
  a form is complete. Do not infer signed status from legacy copy links.
- With saved elements, More offers `Pokaż oryginał`. It opens an explicit
  read-only mode in the same Detail surface, labelled `Oryginał`, with
  `Wróć do aktualnej wersji`; Back also returns to the current version first.
  Hide editing and ordinary current-version share actions in this mode;
  expose a distinctly labelled `Udostępnij oryginał` action. Leaving Detail
  clears this mode. Do not silently carry source selection to ordinary Share.
- Exit with changes offers Save / Discard / Continue. Discard restores the
  last commit. A valid open field draft is applied before exit-Save; invalid
  input keeps editing open. Unchanged sessions exit without a dialog.
- Save is disabled for an unchanged/new empty session and while an open field
  awaits Done. Deleting all previously saved elements is a real change: Save
  restores the original as current, retaining the document ID and metadata.
- Rotation preserves drafts; process death loses unsaved changes. Committed
  revisions reopen editable. App Lock/secure-window rules remain unchanged.

Historical runtime below remains until R1-R4 implement the target:

Signing is available in Free and Pro. A signed copy is a committed document and
therefore uses capacity for Free users.

Flow:

```text
choose saved signature / draw / scan / photo -> place signature -> save signed copy -> open signed document detail
```

Rules:

- never overwrite the original PDF
- saved signature is local and private
- Draw, Scan and Photo keep the same labels and order in signing and in
  Settings > My signature; a signature made while signing goes only into the
  signed copy unless the user opts to save it for next time
- in Settings a new signature replaces the saved one only once it is completely
  stored; closing the drawing or a failed save keeps the previous one
- No picker for a signature photo (2026-11-28, Rafael, slice B2). Before this,
  Photo (`ACTION_GET_CONTENT`, `image/*`) in Settings > My signature
  (`SignatureSettingsScreen`) and in the editor's signature source sheet
  (`rememberSignDocumentSession`) crashed with `ActivityNotFoundException` on a
  device with no app that can pick a photo (observed on D0 with every photo
  handler disabled).
  - **Purpose:** a signature photo picker that cannot start must not crash the
    app or change any signature or signing state; the user is told why
    (`error_signature_photo_no_picker`, one key for both screens).
  - **Invariants:** (I1) a Photo start with no handler shows the localized
    message on the screen's snackbar (Settings: `SignatureSettingsRoute`'s host;
    editor: the Detail host's) and writes nothing: the saved signature and the
    signing session's elements, selection, armed tool and save state are
    unchanged (observed). (I2) No source sheet stays open over the message (Settings
    closes it on failure; the editor's is already closed by `onSourceChosen`,
    which `SignatureSourceSheetContent` reports before the source), the next
    source choice works, and a retry replaces the helper's visible message
    instead of queueing (`rememberReplacingSnackbarMessage`) (observed). (I3) Only
    `ActivityNotFoundException` is translated, by `launchOrNoHandler`; other
    exceptions propagate unchanged. (I4) With a handler present, the intent,
    result routing, cancel and the Settings sheet lifetime (open until the
    result) are unchanged (observed).
  - **Consumers:** `SettingsRoutes.SignatureSettingsRoute` and
    `SignaturesInPlaceSigningUi` / `DetailSigningHost` (unchanged);
    `rememberInPlaceSigningSession` supplies the editor's message; signing
    androidTest fixtures that build `SignDocumentSession` directly (unchanged
    constructor).
  - **Checks:** I1 `SignaturePhotoNoPickerInstrumentedTest` in
    `:feature:settings` (AC2) and `:feature:signatures` (AC3), D0 device steps
    AC5/AC6; I2 `ReplacingSnackbarMessageInstrumentedTest` (AC1), AC2, AC3 and
    D0 AC6; I3 AC2, AC3 and mutations (AC9); I4 D0 device steps with the
    handlers restored (AC7).
- temporary handles/guides are UI only and must never be written into the PDF
- Detail is the only signing surface (Rafael, 2026-09-14). Sign in Detail's
  action rail signs in place; Sign in a document card menu (Start, a filtered
  list, Foldery, Ulubione) opens Detail with signing armed, and Back then leaves
  signing before it leaves the document. There is no separate signing screen
- in Detail, signing starts on the page in view and paging is the only way to
  another page: no jump-to-last-page control floats over the page, in either
  orientation (Rafael, 2026-09-14; Project Memory supersedes the v2.3 hint).
  A document opened from a card menu to be signed has no page in view yet, so
  Detail opens it on its last page, without scrolling there on screen
- a document over the signing limits (more than 30 pages, too large a file) or
  one that cannot be read shows why in place of Save and Cancel, before
  anything is placed; it offers no signature source and Back leaves signing
- rotating the screen while signing keeps signing as it was: the signature, its placement, the
  keep-signature choice and a save in progress. Leaving signing and starting
  again still drops a one-off signature. After the process was killed, signing
  reopens without the one-off signature (Rafael, 2026-09-14). An open drawing
  dialog is not kept
- signing UI must explain that BeamDocs creates a signed copy and leaves the original unchanged

Original Fill and Sign Lite (approved 2026-10-16, **implemented**; contract
in Project Memory, Signatures; slices and status in
`docs/codex/FILL_AND_SIGN_LITE_PLAN.md`):

```text
place signature -> Add -> Text | Date | Check mark -> (dialog for Text/Date) -> element on the viewed page -> save signed copy
```

- Add appears in the placement bar only once a signature is placed; Save stays
  the single primary action, and there is no second editing surface
- Text and Date open a single-line dialog (Date prefilled with today's date);
  OK places the element on the page in view, on top of the others. Check mark is
  placed at once
- a tap selects an element (the topmost on overlap); only the selected one shows
  its handle: the signature offers Change, text and date offer Edit and Remove,
  the check mark offers Remove. Every element keeps the non-drag move/resize
  alternative the signature has
- save writes one new copy with the signature and all elements in stacking
  order; a copy without a signature is not offered
- rotating the screen keeps the elements; leaving signing or process death drops
  them, like the one-off signature

### Settings

Settings owns global choices. Its tab label and screen title read `Opcje`
(key `options`, S4a 2026-12-07, D3: EN `Settings`, DE `Optionen`, ES
`Ajustes`, FR `Réglages`, IT `Opzioni`, NL `Opties`, PT `Ajustes`). The key
`settings` (`Ustawienia`) keeps naming Android's system settings in the
reminder snackbar action that opens the notification settings.

- theme
- language
- privacy and data explanations
- navigation into Data & Backup for manual restore-ready folder backup through
  a user-selected SAF folder
- navigation into Data & Backup for restore from manual or auto backup manifest,
  reusing the configured backup folder when available
- navigation into Signature Settings for saved signature management
- Free-only Pro upgrade / restore entry; active Pro status is shown on Home, not repeated in Settings

Use bottom sheets for long selectors, especially language. The theme is not
one: it is chosen on its row, `Systemowy / Jasny / Ciemny` (a three-part
switch, or three radio rows at large text), one tap applies it through the
existing theme setting; the row has no sheet (M1, 2026-12-21).

### Paywall

Open Paywall only when a Free creation reaches the 60-document capacity. Its
source is `DOCUMENT_LIMIT`; `UNKNOWN` and `SETTINGS` remain non-gating entry
contexts. At capacity, existing documents remain readable, editable, shareable
and deletable. The paywall explains that Free has all features and up to 60
documents, while Pro has unlimited documents. Restore never opens Paywall.

## Background Processes

```mermaid
sequenceDiagram
    autonumber
    participant User
    participant Scanner as ML Kit / Import
    participant ScanVM as ScanViewModel
    participant Files as PdfFileManager
    participant DB as Room
    participant Worker as OcrWorker
    participant OCR as ML Kit Text Recognition
    participant Smart as Document Intelligence
    participant UI as Review / Detail
    participant Backup as Auto Backup Worker

    User->>Scanner: scan or choose PDF
    Scanner->>ScanVM: return PDF Uri
    ScanVM->>Files: copy into app storage
    Files-->>ScanVM: local PDF path + thumbnail
    ScanVM->>DB: create PendingScanSession
    DB->>Worker: finalization writes the hidden pending row, enqueues OCR best-effort
    ScanVM->>UI: navigate to PostScanReview
    UI->>DB: Save commits pending document (re-enqueues OCR only when none ran)
    Worker->>DB: set OCR processing
    Worker->>OCR: extract text locally
    Worker->>Smart: classify, suggest name/folder/category
    Worker->>DB: save OCR text, status and smart metadata
    DB->>Backup: enqueue new PDF auto-backup if enabled
    DB-->>UI: update visible state
```

Background process quality rules:

- OCR text, analysis metadata and `DONE` status should become visible as one
  coherent state for UI consumers.
- Home/list startup may enqueue maintenance work, but must not run heavy
  thumbnail repair directly in `DocumentsViewModel.init`. Thumbnail repair is a
  deduplicated WorkManager job using unique `KEEP` policy so cold start can
  render the library without waiting on repository repair work.
- Current guarded baseline: successful OCR+Smart metadata is persisted through
  one atomic DAO update (`updateOcrSuccessWithAnalysis`). Non-`DONE` status
  updates clear stale Smart metadata, while partial failures may keep readable
  OCR text without keeping invalid analysis.
- OCR bitmap sizing is owned by `OcrRenderPolicy`, with unit coverage for
  low-resolution upscaling, normal document sizing, capped high-resolution
  retry sizing and memory caps. High-resolution retry is limited to `LOW`
  baseline OCR pages, compares real capped render sizes, runs at most once per
  page and keeps the baseline result on ties or retry failure.
- WorkManager-specific `OcrWorker` is intentionally thin. OCR status/retry
  decisions live in `OcrWorkProcessor`, with unit coverage for success, no text,
  extraction failure, partial page failure, analyzer failure, retry and final
  failure behavior.
- PostScanReview and Detail observe single-document Room updates through
  `DocumentQueries.getDocumentFlow(id)`. Screen-level OCR polling with
  fixed delays should not be reintroduced.
- Partial page failures should not be silently presented as a fully successful
  recognition when the result is incomplete.
- Retry behavior should distinguish temporary worker failures from final OCR
  failure and keep the recovery path visible in PostScanReview/Detail.
- Large PDF, OCR and signature processing must have page/size/memory guards,
  cancellation or progress awareness, and user-visible recovery for unsupported
  documents.
- OCR enqueue/retry should live behind a scheduler/use-case boundary rather
  than being called directly from UI-facing ViewModels.
- Detail and PostScanReview observe document updates from Room/Flow instead of
  polling for OCR state.
- Optional auto-backup is triggered only after new binary PDFs become committed:
  PostScanReview save for scan/import and signed-copy save. It does not run for
  rename, move, delete or metadata-only changes. Auto-backup writes to the
  user-selected SAF folder under `BeamDocs/Auto/<yyyy-MM>/...`, uses deduped
  WorkManager work per document, serializes SAF writes, and must never block
  local save success. After each successful PDF copy, auto-backup updates a
  monthly `auto_manifest_<yyyy-MM>*.json` restore-readiness manifest with only
  safe metadata and the latest restorable target per document. If the manifest
  update/readback fails, the PDF copy remains and the backup outcome is completed
  with issues instead of turning auto-backup into a sync/mirror operation.
- Auto-backup worker result (observed contract, written down 2026-11-16; one
  decision in `AutoBackupOutcome.decide`, pinned by `AutoBackupWorkerTest`):
  lost folder access fails at once; any other error, a manifest not written
  after an export, or a failed copy retries while `runAttemptCount` (0 on the
  first run) is below 2, then fails; anything else succeeds. The
  `auto_backup_worker_done` event logs the same outcome the worker returns.

## Security And Privacy Contracts

- Release builds must not expose fake purchase success, hidden Pro toggles or
  any entitlement bypass. Debug/internal tools must be build-gated.
- Diagnostics, logs and crash reporting must not include document content, OCR
  text, suggested names, local file paths or user-provided file names.
- BeamDocs is currently local-first with no Internet permission, cleartext
  disabled and non-exported FileProvider read grants. Manual folder backup is
  explicit user-chosen SAF export only: it copies committed PDFs into snapshot
  folders and excludes OCR text, Smart entity values, thumbnails, signatures,
  billing data and DataStore contents. Optional auto-backup uses the same
  user-selected folder permission, copies newly created PDFs only and writes
  restore-readiness manifests without OCR text, entity values, signatures,
  billing data, DataStore contents or local app paths; it is not sync, mirror or
  restore.
- Folder-backup restore (the Auto/Manual PDF manifests below; the encrypted
  `.bdbak` restore is a separate path, see Encrypted backup (.bdbak)) reuses
  the configured backup folder when it is already set and accessible;
  otherwise the user must choose a SAF folder. It reads valid manifests from
  the known `BeamDocs/Auto/<yyyy-MM>/` and
  `BeamDocs/Manual/<backupSessionId>/` structures or from directly selected
  Auto month / Manual session folders, then previews the selected source,
  manifest identity, updated timestamp, restorable PDFs, skipped/missing/invalid
  entries and folders before running. Restore uses the same validated manifest
  identity shown in preview; if the manifest changes before execution, the user
  must refresh preview. Restored documents are new committed copies, validated
  as PDFs, optionally assigned to recreated/matched folders, and queued for OCR.
  Folder-backup restore never merges, overwrites, syncs, imports loose PDFs
  outside the manifest, or restores OCR text, Smart metadata, signatures,
  settings/DataStore, billing/Pro data or local app paths. When restore
  succeeds in finding valid manifests from a user-selected folder, Settings
  saves that folder as the current backup folder so manual backup and
  auto-backup can run from the same folder without another picker. Enabling
  auto-backup also enqueues WorkManager catch-up jobs for all existing
  committed documents when the backup folder is accessible.
- Backup folder selection in Settings is contextual, not a separate primary row:
  manual backup opens the SAF picker only when no folder is set or folder access
  is lost; auto-backup opens the picker only when enabling without an accessible
  folder; changing an existing folder uses a lightweight action. The old folder
  permission stays active until the new SAF permission is persisted, access is
  confirmed and DataStore has been updated. Auto-backup manifests are written as
  validated `auto_manifest_<yyyy-MM>*.json` files; if a PDF is exported but the
  manifest write fails, the worker retries/fails instead of reporting a clean
  success.
- **Creating a backup continues after the folder pick (2026-12-20, Options in B
  B2; Rafael 2026-12-19 D5, 2026-12-20 „Buduj B2”; current).** Before this,
  `Utwórz kopię zapasową` without a usable folder opened the picker as a plain
  choice and, after the pick, showed `backup_folder_selected`; the user had to
  tap again.
  - **Purpose:** the pick made for creating the backup continues that task.
  - **Invariants:** (I1) whether creating needs a pick is decided once, in
    `BackupFolderSelectionPolicy.encryptedBackupAction` (no token, or access
    not available); the pick has its own purpose `CreateEncryptedBackup`.
    (I2) After that pick is granted AND saved the password dialog opens by
    itself and no "folder saved" message is shown; a refused grant shows
    `backup_failed`, a failed save shows `backup_failed`, a cancelled pick shows
    nothing, no picker app shows `error_backup_folder_no_picker`; none of them
    opens the dialog. (I3) The create that follows writes to the folder granted
    and saved by that pick: `EncryptedBackupCoordinator` keeps it as the pending
    destination, because the ViewModel's settings collection lags behind the
    save. The pending destination is dropped when the dialog is dismissed, when
    the create starts and when a newer pick for this purpose arrives (also a
    refused one); without it the create uses the stored folder as before (the
    dialog opened for an already stored folder). (I4) The resume access check
    (`refreshBackupFolderAccess`) writes its answer only when no folder save
    started, finished or is running since the check was asked for; it reads its
    target from the repository, not from the lagging collection. A dropped
    answer is repeated by the next resume; this also holds when the new save
    failed. (I5) The picker keeps the purpose of an open pick across activity
    recreation (saved state); a result with no open purpose (a second delivery)
    runs nothing. The plain folder choice is always started as `Neutral`.
  - **Preserved:** what the other five purposes do after a result,
    `releasePreviousPermission` only for `ChangeFolder`, the messages, the
    password wipe on every exit, both dialogs; no string changed.
  - **Not covered:** a ViewModel-requested pick emitted just before a
    recreation is still lost before the picker opens (`pendingBackupFolderIntent`
    in `SettingsRoutes` is plain `remember`); queued as a follow-up.
  - **Checks:** `BackupSettingsViewModelTest` (I2-I4, with mutations),
    `BackupFolderSelectionPolicyTest` (I1); instrumented on BeamDocs_D2 and
    BeamDocs_D1: `BackupFolderPickRecreationInstrumentedTest` (I5: the six
    purposes across a real activity recreation, action once, duplicate delivery
    runs nothing; I2 cancel), `BackupPickerNoHandlerInstrumentedTest` (I2 no
    picker) and `BackupFolderPickLogcatInstrumentedTest` (no folder name or URI
    in logcat), with mutations.
- No picker for a backup start (2026-11-28, Rafael, slice B1). Before this, a
  device with no app for `ACTION_OPEN_DOCUMENT_TREE` (the backup folder picker,
  `BackupFolderPicker`) or for `ACTION_OPEN_DOCUMENT` with the `.bdbak` MIME
  types (Restore from backup, `BackupSettingsScreen`) crashed with
  `ActivityNotFoundException` (observed on D0 with the documents app disabled).
  - **Purpose:** a backup or restore picker that cannot start must not crash
    the app or change backup state; the user is told why
    (`error_backup_folder_no_picker`, `error_backup_file_no_picker`).
  - **Invariants:** (I1) a backup picker start with no handler shows its
    localized message on the Backup screen's snackbar and writes no data: the
    configured folder, its grant, the auto-backup toggle and restore state are
    unchanged and no dialog opens (observed). (I2) No pending picker state
    survives the failed start (the folder picker's pending selection is cleared,
    no restore source is set), the next request is honoured without replay, and
    a retry replaces the visible message instead of queueing (observed), through
    the shared `:core:ui` helper `rememberReplacingSnackbarMessage`.
    (I3) Only `ActivityNotFoundException` is translated, in one place for the
    picker starts (Import PDF, both backup pickers and the signature photo
    starts in Settings and the editor), the `:core:ui` helper
    `launchOrNoHandler`; other exceptions propagate unchanged. No automated
    check enforces the single site yet: share, notification-settings and
    store-listing starts still catch it themselves.
    (I4) With a handler present, intents, MIME types, result routing and cancel
    are unchanged.
  - **Consumers:** `SettingsRoutes` (binding), and the unchanged request
    producers `BackupSettingsViewModel` (`ManualBackup`, `AutoBackupEnable`,
    `ChangeFolder`), `EncryptedBackupCoordinator` (`CreateEncryptedBackup` since B2) and
    `BackupFolderSelectionPolicy`; the screen's own `Neutral` and `RestoreAuto`
    starts; `launchImportPicker` (repointed to the helper).
  - **Checks:** I1 D0 device steps AC5-AC7; I2 `BackupPickerNoHandlerInstrumentedTest`
    (AC2, D1) and D0 AC5/AC7; I3 `LaunchOrNoHandlerInstrumentedTest` (AC1),
    AC2, `ImportPickerLaunchInstrumentedTest` (AC3) and mutations (AC10);
    I4 D0 device steps with the documents app enabled (AC8).
- Encrypted local storage and `.bdbak` backup/restore are current trust-layer
  baseline behavior. Future flow changes must preserve secure document refs,
  staged restore, merge-as-new semantics, cache cleanup and privacy-safe errors.
  What a `.bdbak` archive keeps: Encrypted backup (.bdbak) below.
- Due-date notifications are part of the privacy surface. They must avoid raw
  OCR text, entity values, paths, SAF URIs, backup details and technical errors;
  lock-screen preview behavior should be rechecked before release. The intent
  that opens a document from a notification addresses the activity explicitly
  and carries no document title or reminder identifier in its data URI.

### Encrypted backup (.bdbak)

This subsection owns the data set of a `.bdbak` archive (DQ10, approved by
Rafael 2026-11-07). Every point is marked *current* (what `main` does today)
or *target* with the maintainability-plan slice that delivers it (BK0a, BK2a,
BK2b, BK2c, BK3). Format v4 ships only after BK2c; no release in between. Format, encryption and version rules live in
`BeamDocs_Security_Privacy_Architecture.md` -> Backup And Restore Boundary.
The folder backup and auto-backup above are a different path; nothing here
applies to them.

**Kept today** (*current*: new archives are format v4 with workspace payload
v3 since BK2a; format v3 carried payload v2):

- the committed PDF of every document;
- the document title, creation time, page count, folder and favourite flag;
- folders: name and pinned state;
- reminders: title, due date, time, option and source; restore gives them new
  ids and schedules them after the commit;
- editable revisions: the source PDF, the elements and the signature snapshot
  of the revision, so an edited document stays editable. A v2 archive
  restores at revision 0 and a v1 archive restores PDFs only.

The thumbnail is not archived; restore regenerates it from the current PDF
(*current*). A v4 archive also carries group A below and restore writes it
as archived (*current since BK2a*); a restored manual type is `USER` again, so
the OCR queued after the restore keeps it. A v1-v3 archive carries none of
group A, and restore writes fixed values (*current*): `nameSource = USER`,
`requiresSignature = false`, `sourceType = restore` and `typeSource = AUTO`;
its document type and category come only from the OCR queued after the
restore.

**Added by BK** (format v4, workspace payload v3; A *current since BK2a*, B
*current since BK2b*, C *current since BK2c*; BK2b/BK2c extend payload v3 inside v4):

- **A. Document decisions.** `nameSource`, `requiresSignature`, the original
  `sourceType` (today's `restore` value loses the A4-copy and import naming
  rules) and a manual document type with its provenance marker. The marker
  is `documents.typeSource` (*current since BK0a*, schema 35). *Current
  since BK2a:* every document record of a v4 archive carries all four; the
  manual type (`analysisType` and `category`) only when `typeSource = USER`,
  so an `AUTO` analysis result never reaches the archive (group D).
  *Current since BK3:* a v4 `sourceType` is one of `scan`, `import` and
  `restore` (the values the app has ever written). Export writes `restore`
  for any other value, only in the archive (the library row keeps its own);
  the reader refuses an archive holding another value as invalid before
  anything is reserved.
- **B. Learning** (*current since BK2b*). Correction-memory rules,
  correction preferences and folder preferences, in an optional `learning`
  section of the workspace entry. Folders travel as the archive's folder
  refs, never as ids, also inside a FOLDER rule's `targetKey`; `ruleId` is
  not archived, restore rebuilds it from the remapped key. Export leaves out
  a FOLDER rule or folder preference whose folder no longer exists (neither
  table has a foreign key). An archive without the section (a BK2a build)
  restores with no learning; a malformed section or an unknown folder ref
  refuses the whole archive before anything is written. Restore resolves the
  folders through the same map as the documents and skips a row whose folder
  did not resolve. **Merge contract**, per logical key after the folder
  remap (rules: analysis type, issuer, title, target kind and key; correction
  preferences: analysis type, issuer, title, folder; folder preferences:
  category, folder): a new row keeps the archived dates; when the key already
  exists, `lastUsedAt` takes the later date, `createdAt` the earlier and each
  counter separately the larger value (`max`, never a sum).
  `folder_preferences` has only `lastUsedAt`. Restoring is not a use of a
  rule or preference: nothing is pruned or stamped with the restore time, so
  ranking (the 365-day preference window) and pruning (30 days) behave as
  they would have on the source device. Restoring the same archive a second
  time does not raise learning counters again.
- **C. Saved signature** (*current since BK2c*). The saved, reusable
  signature, only when the user turns on "Include saved signature" in the
  create dialog. The switch shows only while a saved signature exists, starts
  off every time the dialog opens and is never remembered (a remembered
  choice would be a preference, group E). The signature travels as PNG bytes
  (`savedSignature`, base64) inside the encrypted workspace entry, never as an
  entry of its own, so the plaintext manifest does not reveal it. Export and
  restore share one limit: at most 4 MiB, each side 1-4096 px, and the image
  must decode as a whole. An archive without the field carries no signature
  (every archive written before BK2c).

**Unknown type provenance** (*current since BK0a*). Schema 34 cannot tell a
manual type from an analysis result. Migration 34 -> 35 keeps every row's
`analysisType` and `category` and marks the type `AUTO`. Consequence: a later
OCR may replace even a real manual correction made before the migration,
because correction memory records a rule only under conditions (a signal
fingerprint) and never restores the choice for one document. From schema 35
on, only a manual type change in Detail marks the type `USER`; Smart
acceptance and post-scan review never change the marker. For `USER` the OCR
result write keeps type and category, a non-DONE OCR status does not clear
them and a Smart write keeps the category, also when an OCR that started
earlier finishes later (each write checks provenance when it writes, not when
it starts).

**Never in an archive** (*current* for D-F and the device list; BK keeps it
that way):

- **D. OCR text and analysis results.** Restore queues OCR after the commit,
  best effort; the queue call itself can fail (*current*). The restore
  password dialog therefore promises an attempt ("BeamDocs will then try to
  recognise their text again"), never reprocessing or an identical result
  (*current since BK2c*).
- **E. App preferences** (the DataStore settings such as theme, language,
  naming mode and backup folder).
- **F. Drafts and pending sessions** (unsaved scan, import or edit work).
- Never: permissions, device keys, biometrics, App Lock or purchase/Pro state.

**Export.**

- *Current since BK2c:* the create dialog states the scope before the archive
  is written (`encrypted_backup_scope_note`: documents, edits, folders,
  favourites, reminders and learned sorting; not recognised text, app
  settings or unfinished scans) and offers the "Include saved signature"
  switch described under C. The Signature settings note
  (`signature_local_private_note`) says the signature stays on this device
  unless the user includes it in an encrypted backup.
- *Current since BK2c:* opt-in given but the signature cannot be read (or
  fails the shared limit): the archive is still written, the documents'
  skipped count is unchanged, and the run is reported with issues through the
  use case result, the worker output (a flag only), the stored last run
  (`COMPLETED_WITH_ISSUES`, `encryptedLastSignatureSkipped`) and its own
  message. Skipped PDFs and a skipped signature together get their own
  message; the last-run line appends "The saved signature was not included."
- *Current since BK2c:* restore holds the decrypted workspace entry in
  memory, so export refuses a workspace payload above 16 MiB (library too
  large) instead of writing an archive restore would refuse.
- *Current:* a document that cannot be archived is skipped and counted, and
  Settings reports the skip; the backup is not reported as a full success.
  *Pinned since BK3:* a JVM test carries the count from the worker output
  through the repository's read to the result Settings shows.

**Restore.**

- *Current:* merge-as-new. Restored documents, folders and reminders are new
  rows next to the existing library; nothing is overwritten, merged or
  deduplicated. *Limits, stated in BK3:* restore does not check or repair
  the existing library. Rows whose files are missing or unreadable stay as
  they are, restored documents only avoid the existing names, and a restore
  that fails or is cancelled guarantees only that it adds nothing; it does
  not make a damaged library whole.
- *Current:* the signature snapshot of an editable revision is part of the
  document and always stays on the restored document, whatever the opt-in
  and whatever saved signature the device has.
- *Current since BK2c:* the saved signature. Every check (type, base64, size,
  dimensions, the image decodes) runs while planning, before anything is
  reserved; a failure refuses the whole archive. The signature is written
  only after the documents committed. If the device already has a saved
  signature, encrypted or the legacy plaintext file (also one whose
  migration fails), the local one wins. The result names the outcome
  (`NOT_IN_ARCHIVE`, `RESTORED`, `KEPT_LOCAL`, `FAILED`) and the message
  priority is error, then failed documents, then the signature outcome, then
  success. A failed or interrupted restore keeps the existing saved
  signature.
- *Current since BK2a:* v1-v3 archives keep restoring by their existing
  rules and get today's defaults (`nameSource = USER`,
  `requiresSignature = false`, `sourceType = restore`, `typeSource = AUTO`);
  they carry no learning data (neither does a v4 archive from a BK2a build)
  and no saved signature either (BK2c). An
  old archive cannot give back data it never stored; that the restore says so
  instead of pretending is *target* (release condition of phase BK).
- *Current since BK2a:* in a v4 archive every PDF has exactly one complete
  workspace record. A missing, duplicate, orphaned or malformed record, or an
  incomplete manual type, refuses the whole archive before anything is
  written.
- *Current, pinned by BK2a:* an app refuses an archive newer than its maximum
  format as unsupported before anything is written: a reader up to v3 refuses
  v4, and the v4 reader refuses v5. The user sees the invalid-archive result;
  a "made by a newer app" message would be a slice of its own.
- *Current since BK4b:* a wrong password and a damaged archive get their own
  messages. The archive derives one key and decrypts its entries in order, so
  an entry that fails its authentication tag after an earlier entry (the
  in-memory workspace entry included) authenticated proves damage:
  `DAMAGED_ARCHIVE`, "This backup file is damaged and cannot be restored. The
  current library was not changed." When the first entry fails, the app
  cannot tell a wrong password from damage (from format v2 on the shared
  manifest is in every entry's AAD, so a changed manifest also fails the
  first entry); that stays
  `WRONG_PASSWORD`, whose message names both: "Could not unlock this backup.
  Check the password and try again. If the password is correct, the file may
  be damaged." Any other decrypt failure keeps the wrong-password result, a
  truncated or unparsable file stays the invalid-archive result ("Restore
  failed. The current library was not overwritten."), and a newer format stays unsupported as above.
- *Current, tested against a populated library since BK3* (JVM and device,
  all ten tables and every file compared): a wrong password, a damaged or
  truncated archive and a restore cancelled while staging leave the library
  identical. A restore cancelled after its commit reserved the new refs and
  before the library transaction leaves no new row, file, live ref, open
  journal entry or staged plaintext; the reserved refs remain as `DELETED`
  rows in `artifact_registry` (ADR-2: retired, never resurrected). The
  library transaction itself runs to its end once started, so a cancellation
  inside it ends in the whole restore, never part of it. After a process
  death the commit journal retires reserved refs on the next start; a
  process-death test is not part of BK3.

## Stable Keys

Behavior must use stable IDs and keys:

- `folderId` for folders
- category keys such as `invoice`, `receipt`, `contract`, `tax`, `note`, `other`
- `QuickFilter` values for views and filters
- `PaywallSource` constants for paywall entry context

Do not base model behavior on localized labels.
