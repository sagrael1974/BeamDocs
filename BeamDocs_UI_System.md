# BeamDocs UI System

## 2026-12-26 Fill and Sign editor in Redesign B (wypelnij-b A, look only)

Boards `B-Wypelnij` and `B-Wypelnij-F1-Ciemny`; scope approved by Rafael on
2026-12-26 („Przy elemencie. Zatwierdzasz zakres A i B”). What a control does,
when it shows or is enabled, the gestures, Back and the traversal order are
unchanged. **Supersedes** the look clauses named under each point in the entries
below (R3, R4, R6, K2V, 2026-10-18); their behaviour clauses stand.

- Top bar: the row of Detail's own top bar (`DetailTopBarRow`, one owner of the
  insets, paddings and height): round 48dp Close (`TopActionPill`), the title on
  the left in B `titleLarge`, Save at the end. Save is a fully rounded pill of at
  least 48dp, `primary` / `on-primary`, with a check and its label, lifted by
  `BeamUi.fabElevation`; while saving it stays filled and the spinner takes the
  check's place; with nothing to save, or while a field awaits Done, it is off
  and flat. Save is never cut, the title gives way. Supersedes the centred title
  and the R4 Sage button.
- Page: the editor lies in reading Detail's frame (`detailPreviewAppearance` =
  `PdfWorkspaceAppearance.DetailBoard`), on Detail's own background, with its
  counter, dark `document-paper` and page error. The page keeps its bounds when
  editing starts and ends. Supersedes "keep white paper in dark UI" (2026-10-18)
  for what is on screen (the saved PDF is unchanged) and the editor's Standard tray.
- Page while typing: the window still takes all the room of the tray and clips
  (R6). The tray is transparent now, so Detail's background, not a painted tray,
  shows where a compensated page is narrower than the window; the page's shadow,
  the counter and Fit page follow the paper, not the window
  (`PdfPagePaperPlace.kt`), and the paper's 12dp corners do not grow with the
  compensation. Without the keyboard the window is the paper, as before.
- Tool bar: the reading dock's capsule (`DetailDockCapsule`, one owner of the
  geometry) in the dock's ink (`detailDockColors().content`), disabled at 0.38;
  the armed tool has its icon on `bottom-nav-selected-container` and a bold label,
  both in `bottom-nav-selected-content`, as a selected shell tab. The same four
  tools, order, labels ("Zaznacz", not the board's "Ptaszek") and sideways
  scrolling. Beside a landscape page the same capsule stands as a card in the
  column, 12dp from the page's room, 20dp from the window edge. It is 72dp high at
  100% text, as the shell's tab pill, with the tabs' `label-small` (Rafael
  2026-12-26); larger text adds what the label grows by. The reading dock keeps
  its own height, and the reserve under the page does not change. Supersedes the R3
  Grafit band, its neutral pill and the K2V pill.
- Element toolbar: **stays at the element. The board draws a fixed row under the
  page (`Podpis`, −, +, `Zmień`, `Usuń`); Rafael confirmed the toolbar at the
  element over the board on 2026-12-26, and that row is not built.** Only the
  look changes: fully rounded, white with a 1.5dp sapphire `#1D4ED8` edge and
  sapphire icons, Done included, in both themes, as it lies on light paper
  (`BeamSigningOnPaper`; Rafael 2026-12-26, over a navy pill). It is drawn 40dp
  high, 4dp inside its actions' 48dp targets, which keep their size. The arrow
  carries the same edge and stays on its straight part. Supersedes `#20262D`, the
  12dp corners and the green Done of R3.
- Selection frame: sapphire `#1D4ED8` on the page in both themes, a 2dp stroke
  with 6dp corners, the knob white in a sapphire ring (`BeamSigningOnPaper`).
  Drawing only; the touch zones and the frame's padding are unchanged.
- Placement hint: a `surface` pill (fixed 24 dp corners, so taller text at 200% stays inside) lifted like the OCR row, Cancel in
  `primary-label` (`primary` is under 4.5:1 on the dark surface). Supersedes
  `surfaceRaised` of R4.
- Fit page: 12dp inside the page's top-left corner, in the counter's dark
  colours and type, the mirror of the counter. Supersedes its R6 look and "the
  tray's corner"; the tap area starts at the page's corner.

Contrast of every pair: `FillSignContrastTest`. The text/date panel, the signature
sources, the notes and the exit question: the part B entry below.

## 2026-12-26 Fill and Sign windows in Redesign B (wypelnij-b B, look only)

Scope approved by Rafael on 2026-12-26 with part A. No board draws these windows;
they follow the shared B pieces named here. Conditions, callbacks and Back are
unchanged; so are texts and order, but for the exit question's order and the Polish
`use_saved_signature` („Użyj zapisanego”), both Rafael 2026-12-26. **Supersedes**
the look clauses of the older Fill and Sign entries for these windows; their
behaviour clauses stand.

- One card, `signingCard()`: `surface`, 24dp corners, lifted by
  `BeamUi.fabElevation`. The placement hint, the text panel, the keep-signature
  opt-in, the limit note and the unavailable card all lie on it.
- Text/date panel: heading `titleSmall`, `BeamDialogTextField`, then Cancel
  outlined and Done filled `primary`, both at least 48dp, end aligned; they wrap at
  large text. The field's own label is not drawn, as the heading right above names
  it, but it is still announced with the field
  (`BeamDialogFieldInput.showsLabel = false`). At 100% the panel takes at most 24dp
  more of the page than before B, with the 8dp that keep it off the keyboard.
  Supersedes the raw Material field and the two text buttons.
- Signature sources: no inner card. Title `titleLarge` bold and body `bodyMedium`
  in `text-sub`, as in Settings' sheet, then `SignatureSourceOptions`, the one owner
  of the tiles of both sheets: three in a row, four two by two, full-width rows when
  a label does not fit its tile on one line. The suggested option (use saved, else
  draw) is filled with `primary-container`, without an outline, its disc in
  `primary`. The sheet scrolls. Supersedes `BeamQuickActions`, which is gone.
- Keep-signature opt-in: a row of at least 48dp, the box in `primary`, unchecked in
  `outline-strong`. Limit note: a 20dp Info icon and `bodySmall`, both `text-sub`.
- Unavailable card: Detail's page error in small, the document icon on an
  `error-container` tile, title and body centred, Back a filled `primary` pill.
  Supersedes the `error-container` card.
- Exit question: Save filled `primary`, Keep editing outlined in `outline-strong`,
  Discard stays the tonal danger pill; all at least 52dp. They stand one under the
  other at the dialog's full width, in this order from the top, as the three do not
  fit one row on a phone (Rafael 2026-12-26). Supersedes the row that began with Discard.
- Editor title: one line of `titleLarge` while it fits beside Save; otherwise two
  lines of `titleMedium` or `titleSmall`, no word broken, only while both fit the
  row's 48dp, so the bar never grows; otherwise one line with an ellipsis.
  Supersedes "the title gives way" of part A for a title that fits on two lines.

## 2026-10-25 Fill and Sign editor: the page while typing and Fit page (R6, device QA 2026-10-25)

(The painted tray and Fit page's look and corner superseded 2026-12-26, wypelnij-b A, entry above.)

R6 of [`FILL_SIGN_UX_POLISH_PLAN.md`](docs/codex/FILL_SIGN_UX_POLISH_PLAN.md)
(section 4b G3-G7, G9; S1 in App Flow), scope and variant (b) approved by Rafael
on 2026-10-25. Editor only: PostScan and the plain viewer are unchanged.

- Keyboard open for a text/date draft: the page no longer shrinks with the tray.
  The edited element keeps its on-screen size (within 1% on A065 at 1x, 2x and
  4x, every frame of the keyboard animation). The view moves only as far as
  needed to keep the element `space16` inside the page window, and an element
  wider than the window just covers it. Typing never moves the page. IME Back,
  Done and closing the keyboard keep the user's zoom and pan; there is no
  automatic Fit. This refines "reveal the edited region" in the 2026-10-18
  entry below.
- While the keyboard is open the page window fills the tray instead of the
  fitted A4 rectangle: about 952 × 798 px instead of 564 × 798 on A065, so an
  element 30 % of the page wide stays whole at 2x. The white paper stays on the
  fitted page inside the zoom; the window clips. The page keeps the width it was
  rendered at before the keyboard, so the keyboard causes no re-render and no
  blur. Without the keyboard the window is the paper, pixel for pixel as before.
- Fit page (`fill_sign_fit_page`, PL `Dopasuj stronę`, DE `Seite einpassen`): a
  pill in the tray's top-left corner, the mirror of the page counter at the
  top-right, styled like it (`surface` light, `surfaceRaised` dark,
  `BeamRadius.pill`, hairline `borderSoft`, `labelMedium`). It shows only while
  the user has zoomed the current page above 1x; the keyboard's compensation
  alone does not show it. A tap puts that page back at 1x and keeps the
  keyboard's compensation; elements, the session and the unsaved state are
  untouched. The touch area reaches from the tray's corner to past the pill, at
  least 48 dp each way, and TalkBack reads it as a button. The label wraps to
  two lines within half the tray's width rather than being cut (German and
  Polish at 200 % font; also at the largest font on A065, light and dark). It
  follows the counter's chrome fade.

## 2026-10-25 Fill and Sign editor: placement instruction, Save and the check-mark label (R4, device QA 2026-10-25)

(The hint's surface and Save's shape and colour superseded 2026-12-26, wypelnij-b A, entry above.)

R4 of [`FILL_SIGN_UX_POLISH_PLAN.md`](docs/codex/FILL_SIGN_UX_POLISH_PLAN.md)
(section 4, "Instrukcje"; section 4b U3, U10, B7), scope approved by Rafael on
2026-10-25.

- Placement instruction: while a tool is armed, the context row above the
  Grafit bar shows a pill on `surfaceRaised` (`BeamRadius.pill`) with the
  instruction in `bodyMedium` and the regular text colour, and a Cancel text
  button that puts the tool away. **Supersedes** the grey `bodySmall` note with
  an (i) icon. It stays until a tap places the element, Cancel, or a second tap
  on the tool; it never times out and nothing records that it was seen. It
  lives in the slot outside the paper and fits the slot's 56 dp at normal text
  size, on two lines included; in German at the largest font the page did not
  move either (A065 QA 2026-10-25).
- Save: one button. Once there is something to save it is filled `primary`
  (Sage) with `onPrimary` content, and it stays filled while the save runs,
  spinner beside the label. With nothing to save, or while a text field awaits
  Done, it is off and flat. The `canSave` rule is unchanged.
- The check-mark tool is labelled by `fill_sign_tool_check` (Polish `Zaznacz`;
  the other languages repeat their `stamp_menu_check`). `stamp_menu_check`
  keeps naming the placed mark (Polish `Ptaszek`), which TalkBack reads with the
  element's page and position. **Supersedes** the value-only rename planned in
  the 2026-10-22 entry below.

## 2026-10-25 Fill and Sign editor: Grafit tool bar and the element toolbar (R3, device QA 2026-10-25)

(The Grafit band, the neutral pill and the toolbar's colour and corners superseded 2026-12-26,
wypelnij-b A, entry above; the toolbar's place at the element confirmed there.)

Plan 2.4 of [`FILL_SIGN_UX_POLISH_PLAN.md`](docs/codex/FILL_SIGN_UX_POLISH_PLAN.md)
(section 4a, "Decyzja 2.4"), picked by Rafael from the variant canvas and an A065
Compose render on 2026-10-24. **Supersedes** the K2V pill of the 2026-10-22 entry
below, and the 2026-10-18 rule that the selected element's actions sit above the
tool rail and not over the text (S5): the cost, a toolbar covering nearby page
content, is accepted.

- Bottom bar (K1 Grafit): the dock's flat full-width shell on `surfaceRaised`
  (`#E8EDF3` light, `#27334A` dark) instead of the reading dock's surface. Always
  the four labelled tools Text · Date · Check mark · Signature in today's order;
  selecting an element never changes it, so the page above keeps its geometry. No
  tile under a tool: content `onSurfaceVariant`, the armed tool `onSurface` with a
  bold label on a neutral pill (`SurfaceLight` light, `EditorToolIndicatorDark`
  `#3D4C6A` dark). Green is left to Done and Save. Ordinary Detail keeps the
  2026-10-10 dock.
- Element toolbar (A1): right above the selected element with an arrow at it,
  below it when there is no room above (past the resize knob's touch area), over
  the element's top only when it fills the view. Dark `#20262D`
  (`InverseSurfaceLight`) in both themes, as it lies on white paper; icons
  `InverseOnSurfaceLight`, Done `InversePrimaryLight`. Icons only, 48 dp targets,
  each named for TalkBack and on a long-press tooltip. Text and date: Edit · − ·
  + · Remove · Done; signature: Change · − · + · Remove · Done; check mark: − ·
  + · Remove · Done. − / + are the R2 step, off at the bound. Done clears the
  selection and saves nothing. No size mode, no overflow menu.
- The element toolbar lies over the whole preview, outside the page's zoom, and
  follows the element through pan and zoom; it goes while the element is out of
  view, while a text is typed and while saving, and comes back with it. Arming a
  tool clears the selection and selecting an element puts the armed tool away, so
  the toolbar and a tool's prompt never show together.
- Beside a landscape page (Detail's side-by-side workspace) the page is narrower
  than the toolbar, which hung off it over the page's own fields (A065 QA
  2026-10-25). There the same actions stand docked in the side column above the
  tools: no arrow, no following, shown under the same conditions.
- In that column the Grafit bar is a card, not a full-bleed strip: its surface
  stands out from the screen, and full-bleed it ran square into the page's
  rounded tray and ended below it (A065 QA 2026-10-25). The card keeps 12 dp from
  the tray and 20 dp from the window edge, ends level with the tray's bottom and
  takes the tray's corner radius (`BeamRadius.md`); the docked actions centre
  over it.

## 2026-10-22 Fill and Sign editor look K2V (approved direction; superseded 2026-10-24 by the entry above)

Rafael picked K2V from Compose renders on A065 (R0V of
[`FILL_SIGN_UX_POLISH_PLAN.md`](docs/codex/FILL_SIGN_UX_POLISH_PLAN.md),
section 4a). Until R3/R4 land, the 2026-10-18 entry below is the production
rule; when they do, this entry records what it supersedes.

- Editor only: a floating tool pill above the bottom edge, `primaryContainer`
  background, `onPrimaryContainer` content, active tool `primary` with an
  `onPrimary` icon, elevation `raised`, no outline. The same four labelled
  tools in today's order. It stays visible during pan and zoom and is never
  hidden for TalkBack.
- Ordinary Detail keeps the 2026-10-10 actions dock; the pill does not reach
  outside the editor.
- The Polish check-mark tool label becomes `Zaznacz` (value change only, key
  `stamp_menu_check` unchanged). Superseded by R4: the tool has its own key,
  because that key also names the placed mark.
- Proposed, not approved (section 4b, points marked P): the selection bar
  `Edytuj`/`Zmień` · `Rozmiar` · ⋯ · `Gotowe`, the size state `Wstecz` · − ·
  + · `Gotowe`, and a 2x2 layout in portrait or the side column in landscape
  at large font instead of the horizontally scrolling selection row.

## 2026-10-18 Fill and Sign keyboard editor (implemented #199, device QA 2026-10-19; TalkBack open)

**Supersedes** the text/date dialog and signature-gated Add tool as the target.
The existing Detail dock remains the shared surface owner. The reference and
full interaction/test matrix are in
[`FILL_AND_SIGN_LITE_PLAN.md`](docs/codex/FILL_AND_SIGN_LITE_PLAN.md#ui-handoff---keyboard-adjacent-text-editor-2026-10-18).

- Keep PDF source colours, including white paper in dark UI (on screen superseded
  2026-12-26, wypelnij-b A: the page is toned as in reading Detail). Use BeamUi tokens
  and Sage only for active editing tools/Save, not new sampled colours. The
  normal Detail dock keeps its equal action styling; the mockup is not an
  override of its surface or a reason to emphasize Fill outside editing.
- Editor top: Close, Fill and sign, Save. Bottom: labelled Text, Date, Check
  mark, Signature, with tool-specific hint outside the paper and page count.
  Labels are localized in all eight languages; preserve 48 dp touch targets.
- Choosing Text then tapping the page opens a compact app panel directly above
  the system keyboard. Date shares this panel and the existing date prefill.
  Show input, Done and accessible Cancel, keeping the selected page area visible.
  Hide the tool rail while typing. Draft text previews live at its placement.
- Done validates and applies the draft only to the session, closes panel/IME,
  and leaves the element selected. Save commits the document later; disable it
  while a field awaits Done. Cancel restores existing content or drops a new
  pending insertion. Empty text cannot apply or silently remove an element.
- IME Back hides the keyboard without losing the field draft/panel; refocus
  restores it. Use measured insets; keyboard/rotation must never alter stored
  page geometry. Reveal the edited region without recentering each keystroke.
- A completed insertion disarms add mode. Background taps deselect rather than
  duplicate. Existing elements select/move/resize using the shared geometry;
  offer applicable edit/change, resize and remove actions above the tool rail,
  not over the text (superseded 2026-10-24 by the element toolbar, entry above).
  Retain TalkBack move/resize alternatives to dragging.
- Short height, landscape, hardware keyboard and large fonts require an adaptive
  layout keeping input, Done/Cancel and a useful preview region reachable.
  Verify PL/DE 100/150/200%, 48 dp targets, zoom/crop/rotation and IME transitions
  in real-host Compose tests and device screenshots/video. Artwork is not QA.

## 2026-10-10 Detail actions dock on the bottom-bar surface (device QA 2026-10-10)

**Superseded 2026-12-15 for the reading, opening and Original docks** (podglad-b
P2, Redesign B floating capsule; Document Detail -> "Supersedes, 2026-12-15").
The editor's tool bar left this docked band on 2026-12-26 (wypelnij-b A, top
entry), and `DetailRailShell` and `beamBottomBarSurface()` were removed with it.

Rafael asked whether the floating Detail rail clashes with the fixed full-width
bottom navigation. It did: the rail still drew the 2026-09-17 nav-pill tokens
(`bottomNavContainer`, `bottomNavShellRadius`, `bottomNavBorder`) that the
shell itself dropped on 2026-09-24, so Detail looked like navigation that no
longer exists. He picked variant 3 of four real Compose renders on A065
(current, floating toolbar, flat bar, flat bar with button actions).
**Supersedes** the floating rail shell: its capsule, cast shadow in dark,
hairline border all round and the 2026-09-30 note that kept
`bottomNavContainer` for Detail.

- One docked surface for both bottom bars: `beamBottomBarSurface()` in
  `:core:ui` (page background with a top hairline in light, graphite
  `BottomShellSurfaceDark` without a line in dark) and
  `drawBeamBottomBarSurface`. `BottomShellSlot` and `DetailRailShell` both call
  it; `SharedSurfaceOwnershipTest` guards the owner and both callers.
- `DetailRailShell` spans the full width at the bottom of Detail and paints its
  surface down through the navigation-bar inset; in dark it turns the system
  contrast scrim off like the shell (`BeamNavigationBarContrastOff`).
- The actions are buttons, each on its own `actionDefaultContainer` fill with
  `BeamRadius.md` corners and `text` content - the fill is what tells them
  apart from the tabs. Equal footprints, no emphasised action. The rows stay
  capped at 520 dp, centred, `space16` from the sides.
- Geometry is unchanged: the bar is `space8` above the buttons and `space12`
  below them, rows keep `bottomNavShellHeight`/`bottomNavLargeTextShellHeight`,
  and the dock still reflows to two rows of two. Signing, snackbar, collapsed
  OCR and the opening placeholder keep their reserves.
- The Smart card sits `space12` above the bar's top edge, as wide as the
  buttons.
- Beside the page (landscape) the bar is the side column's width at its foot.
- PostScan's Save/Discard bar is not part of this change (Rafael, 2026-10-10:
  to be thought through separately).

## 2026-10-09 Detail Smart suggestion is a card above the rail (device QA 2026-10-09)

The bare Smart row read as thin and left an empty band above the rail. Rafael
first chose a tray attached to the rail, then rejected it on device: glued to
the shell it read as a tab, and its fill merged with the rail. **Supersedes**
the low-chrome row look; the "one review entry" rule below is unchanged.

- `DetailSmartSuggestionTray` is a separate card `space12` above the rail
  shell, exactly as wide (same side margins and 520 dp cap), so card and rail
  share both edges. All four corners use `BeamRadius.lg`.
- It wears the PostScan `SmartReviewStrip` look: `surface` with a
  `borderThin`/`borderSoft` hairline, the sparkle in a 32 dp `smartCont`
  tile, the label in `smart` SemiBold, the value in `textPrimary` (a folder
  value carries the folder icon), and `Sprawdź` as bold `smart` text with no
  pill. Iris replaced Steel on every Smart suggestion mark - this card, the
  PostScan strip and both review-sheet headers - because Steel is nearly
  neutral and shared with OCR and PRO. Selection inside the sheets stays Steel.
  `LightModePaletteContractTest` pins 4.5:1 text and 3:1 icon contrast.
- The whole card is one button (`Role.Button`, `smart_row_open_review`) that
  opens the review sheet. It never applies a name or folder and has no dismiss
  control.
- Its height is reserved from the first frame, so the page never resizes. It
  fades in with an 8 dp rise once per opening, 300 ms after it composes (past
  the 180 ms Detail entry), over `durationStandard` with `easingEmphasized`.
  The wait is the tween's delay, not a coroutine delay. Rotation shows it in
  place; reduced motion shows it at once.
- At 150 % font and above, `Sprawdź` drops under the text.

## 2026-10-01 favorite star ends the folder line (accepted)

Rafael chose variant C at 20 dp after real Compose renders on A065 (star in
the status row, at the meta-line end at 16 dp, at 20 dp). **Supersedes** the
2026-09-30 placement (#153): the star no longer leads the status region.

- The star follows the page count, `space8` after it, at `iconMd` (20 dp) with
  the unchanged `favoriteStarFill`/`favoriteStarOutline` pair:
  `Rachunki · 1 Seite ★`. When the folder line wraps, the star moves with the
  page count to the second line; neither is shortened.
- A card whose only status was the star loses that line; the status region now
  holds only the deadline (`DocumentCardStatusRegion`); the signed-copy status
  was retired on 2026-10-19 (Fill and Sign R4g2, #199).
- Known cost: at 200 % the star's width wraps the folder line a little sooner.
- TalkBack hears `Favoriten` after the page count. `FavoritesList` still drops
  the star. (**2026-12-07 S4a:** `FavoritesList` is removed with the Ważne
  tab; every list shows the star.)

## 2026-10-01 dimmed thumbnails in dark mode (accepted)

Rafael chose 90 % after real Compose renders on A065
(`docs/codex/LUMA_THIRD_PASS_PLAN.md`, S2/S5).

- `BeamPalette.thumbnailBrightness`: light `1.0`, dark `0.9`. `BeamThumbnail`
  scales the page image's RGB by it (`ColorFilter.colorMatrix`), so white paper
  is no longer the brightest thing on a dark screen. Light mode draws no filter.
- The filter is on the drawn image, not the Coil request: the cache key is
  unchanged. Placeholder, loading fill and corner badges are not dimmed.
- Contract: light = 1.0, dark within 0.8-0.95 (`BeamThumbnailDimmingTest`).

## 2026-10-01 card statuses are bare marks (accepted)

Rafael chose variant 1 after real Compose renders on A065
(`docs/codex/LUMA_THIRD_PASS_PLAN.md`, S2/S4). **Supersedes** every status
chip below: the deadline, overdue and signed-copy pills (#152 variant B), the
`surfaceRaised` signed-copy fill and "no signature icon" for the signed copy.

- A status is an icon and text in one colour straight on the card, like
  Luma's clock and amber time: no container, border, shadow or button role
  (`DocumentStatusMark`). Deadline: bell + `badgeDeadlineContent`; overdue:
  bell + `overdueContent`; signed copy (retired 2026-10-19, R4g2):
  `BeamIcons.Signature` + `textSub`.
  Icons are `documentChipIcon` (16 dp) with `space4` to the text.
- Marks sit `space12` apart, without a ` · ` separator: the separator was left
  alone at a line end at 200 %. The star left the row the same day (see the
  favorite-star entry above).
- Text, order, `reminderDueWording`, TalkBack descriptions, the overdue
  label/date wrap and the row's minimum height are unchanged.
- `documentCardStatus` is 14/20 sp Medium, the meta size
  (`statusReadsAtTheMetaSize`). Content colours reach 4.5:1 on the page and the
  card in both themes (`bareStatusTextReachesAaOnPageAndCard`).
  `badgeDeadlineContainer` and `overdueContainer` lost their last consumer and
  were removed (2026-10-01); only the `*Content` colours remain.

## 2026-10-01 day heading names its weekday (accepted)

Rafael chose variant A18 after real Compose renders on A065
(`docs/codex/LUMA_THIRD_PASS_PLAN.md`, S2/S3). **Supersedes** the
`documentListDayHeading` size of the 2026-09-30 entry below and the
"colour only" wording of the 2026-09-25 Today/Yesterday entry.

- Today and Yesterday headings add their weekday after a slash:
  `Heute / Donnerstag`, `Dzisiaj / Czwartek`. The first word keeps its
  `textPrimary`; ` / ` and the weekday read in `textSub`. Older days keep their
  date only (`28. Sept.`, `14. Nov. 2025`) and "no document date" is unchanged.
- The weekday comes from `DocumentDayFormat.weekday` (`java.time`, standalone
  full name, first letter raised for Polish) in the configuration locale; the
  slash is a mark, not a string resource.
- TalkBack hears `Heute, Donnerstag`, never the slash; the heading semantics
  stay.
- `documentListDayHeading` is 18/24 sp Medium, larger than the 16 sp card
  title, as in Luma (`dayHeadingOutranksTheCardTitle`). Wrapping at 200 %
  stays; spacing tokens are unchanged.

## 2026-09-30 list readability, counts and dark bottom shell (implemented, device QA 2026-09-30)

**Supersedes** the shortcut count layout in the 2026-09-06 Foldery polish,
Start's combined reminder label/count, the 2026-09-23 metadata/status sizes,
the 2026-09-25 day-heading size and the dark background/top hairline of the
2026-09-24 fixed bottom shell. Slices 1-4 landed 2026-09-30: shared count
badge, Foldery shortcuts, Start reminder summary, list typography and dark
shell. The remaining QA and review work is tracked in
`docs/codex/LUMA_READABILITY_FOLLOWUP_PLAN.md`.

- `BeamCountBadge` is a presentation-only count in `core:ui`: supplied full
  number, `Primary` or `Secondary`, and `Modifier`; no data access, calculation
  or independent click target. Minimum height 28dp, SemiBold 13/18sp, growing
  with text and padding. One digit is circular; longer counts are capsules,
  never `99+`. Primary uses `primaryCont/onPrimaryCont` for reminders;
  Secondary uses `secondaryCont/onSecondaryCont` for unfiled documents; text
  contrast >= 4.5:1. **Supersedes** the solid `primary`/`secondary` fills of
  the morning version (Rafael, 2026-09-30 evening): the solid discs were the
  loudest mark on Foldery in both themes and outweighed their labels.
- Foldery shortcuts use one vertically centred row: icon, wrapping name,
  badge at the end. Keep gradient, padding and surfaces, full-width tiles from
  150% font scale, existing visibility/order/navigation and one touch/TalkBack
  target that announces the name and full count. At standard text, keep the
  two tiles side by side where they fit; the badge provides intrinsic sizing
  for the existing FlowRow. Ordinary folder rows keep
  their existing document-count metadata; this does not add bubbles to them.
- Start's reminder summary separates its name and Primary badge from the
  deadline line. The badge wraps within the heading when needed; no name,
  number or date clipping. Keep bell, chevron, fill and one button/TalkBack
  announcement. Remove the outline only in dark mode. Deadline: Normal
  13/18sp in the existing secondary or overdue colour. The badge remains
  primary when overdue; deadline copy and colour communicate that state.
- Only Start's Recently added heading becomes Medium 20/26sp through
  `BeamSectionHeader`'s existing style parameter. Shared `BeamDocumentListType`
  metadata becomes Normal 14/20sp across every saved-document list (status and
  date-group heading sizes: the 2026-10-01 entries above). Titles stay Medium
  16/22sp.
  Keep colours, spacing, information order, status wrapping, folder/page-count
  reflow, thumbnails, row separators, top text alignment and favorite star.
- The dark `BottomShellSlot` gets a separate neutral graphite surface token,
  `BottomShellSurfaceDark` `#0C0F13`, just above the page (supersedes the
  morning's lighter `#181A1D`, 2026-09-30 evening: Rafael found it too heavy
  against the near-black page), without a top line, including its system
  navigation inset and selection layer. In dark mode the selection actions
  (`BulkActionBar`) drop their floating `surfaceFloating` island and shadow
  and sit flat on this graphite like the tabs; light mode keeps the island.
  Light mode keeps its surface and line. Keep slot measurement/height, insets,
  visibility motion, snackbar placement, tab indicator and Scan. A hidden slot
  still measures, but paints no surface and intercepts no interactions. The
  landscape rail is outside this surface change; Detail joined it on
  2026-10-10 (entry at top).

This contract changes presentation only: no OCR/naming, domain counts,
reminder scheduling, notifications, routes, scan/import/save or persisted data.
Thumbnail frame changes are outside scope. Verify PL/DE/EN, both themes,
100/150/200% font scale, single TalkBack announcements and 48dp touch targets.
Baseline and completion evidence belong in the follow-up plan; screenshots
and APKs stay outside Git.

## 2026-12-26 empty states in Redesign B (`puste-stany-b`)

Rafael, 2026-12-26: "Buduj, obecny tytuł". **Supersedes** the colours, title
and buttons of "2026-09-25 top-level empty states" below, `EmptyStateMotif`
(removed) and the 20% magnifier. When a state shows and what its actions do is
unchanged. One owner, `EmptyStateBlock.kt` (`list/components`):

- `EmptyStateBlock`: art, title, optional body, actions, centred. Title
  `headlineLarge`, `text`, a heading; it steps down through `headlineMedium`,
  `headlineSmall`, `titleLarge` to `titleMedium` only when a word would break
  (`wholeWordRoleIndex`). A title has no full stop, also when it is a sentence
  (Rafael, 2026-12-26: "OK, bez kropek"). Body `bodyMedium`, `textSub`, at most 320 dp wide.
- `EmptyStateTile`: 72 dp, radius 22, icon 32 dp, `surfaceRaised` / `textSub`;
  the Search overlay's no-results block uses the same tile.
- `EmptyStatePrimaryAction`: `primary` pill, at least 56 dp, icon and
  `primaryActionLabel`. `EmptyStateTonalAction`: `primaryCont` /
  `onPrimaryCont` pill, at least 48 dp, `titleSmall`.
- `EmptyStateIllustration`: the shapes of 2026-09-25, drawn in code from theme
  roles (`surfaceBright`, `surfaceRaised`, `iconSecondary`, `outlineStrong`,
  accent `primaryLabel`) instead of light and dark XML twins.

| Place | Art | Words and actions |
| --- | --- | --- |
| Start | Scan illustration | title, body, Scan (primary), Import PDF (tonal) |
| Empty library: Dokumenty and the all-documents list | Scan illustration | title only |
| Foldery, no folders | Folder illustration | title, body, Create folder (primary) |
| One folder | folder tile | title `empty_folder_title`, body `empty_folder_body`, tonal way out where rule M1 allows it |
| `Bez folderu` | folder tile | its sentence as the title |
| A Dokumenty chip without a match | document tile | title, tonal `Pokaż wszystkie` |
| Terminy | due-date tile (`dueTileColors`, icon `BeamIcons.DueDate`; dark has Start's outline) | title, tonal way to all documents |
| Other filtered lists | magnifier tile for a query, else document tile | sentence as the title, same links as tonal pills |

Start's illustration needs 460 dp at 100% text (`HomeEmptyMotifMinHeight`, was
456). Every state scrolls when it does not fit. Tests:
`EmptyStateTextFitInstrumentedTest`, `HomeEmptyStateInstrumentedTest`,
`EmptyStateContrastTest`, `DocumentListEmptyStateTest`.

## 2026-09-25 top-level empty states

Start, the Foldery root and Ulubione use one restrained illustration family:
stacked scan sheets, a folder with one sheet, and a document with a favorite
star. Each is a decorative 160 dp vector with matching light and dark palettes;
the title and body convey the state to accessibility services. The folder root
uses the page background rather than a bordered promo card. Empty copy states
what is missing and the next available action, without a speed, security or
organization claim. Start keeps Scan and PDF Import, Foldery keeps Create Folder,
and Ulubione names the existing document-menu action without adding a CTA.
Search and empty individual-folder results retain their own contextual states.
At large font or short height, Start omits the illustration before actions lose
space. This superseded the static `EmptyStateMotif` rule for these three roots;
that motif is gone since 2026-12-26 (entry above).


## 2026-12 scan covers B (step 2 slice 2.3c)

The four plain scan-flow covers render the shell's Redesign B
(`BeamScreen.Shell`) through one private `ScanCoverSurface` in
`ScanFlowCovers.kt`, the only `ShellTheme` in that file: the scan-flow shell
without a preview (launching and waiting for the scanner, preparing a review
without a page preview), the external capture cover, the preparing overlay and
the post-scan exit cover.

- Page: B `background` (#F2F5FC / #0C0F17) over the whole window.
- Message card: unchanged layout and Material `Card` (centred, 24 dp outside
  and inside, at most 360 dp wide, `iconLg` spinner 16 dp above a centred
  `bodyLarge` message), colours from B roles only: container `surface-highest`
  (#DBE2F2 / #212739), text `on-surface` (#0B1530 / #E8EBF2), spinner `primary`
  (#1D4ED8 / #3D6BF0). No new role or token; type and shape are equal in both
  designs.
- The review handoff curtain stays with PostScan (Quiet Professional) outside
  `ScanCoverSurface`, because it must look exactly like the review it hands
  over to; it moves with PostScan's slice.
- Unchanged: when each cover shows and goes, Back, touch (the shell and the
  preparing overlay eat taps, the external capture and exit covers do not),
  layer order under the App Lock gate, the handoff timings, the 1200 ms exit
  fallback and the slow-import exposure.

Supersedes the 2.3a entry's "Not yet in B: the scan covers (2.3c)".

## 2026-12 selection bar B (step 2 slice 2.3b)

The document-selection bar in the bottom shell and its More sheet render
Redesign B (Rafael, 2026-12-01, D1-D4 of 2.3b): the slot wraps
`BulkActionBar` in `ShellTheme` beside the band and the tabs' layer, so the
More sheet composed by the bar inherits `BeamScreen.Shell` on every tab and
route the bar shows on (`docs/design.md` -> Screen opt-in (step 2), invariant
4). Actions, their order, the More sheet's behaviour and every flow behind
them are unchanged (`BeamDocs_App_Flow.md` -> Selection mode).

- Bar: a pill like the tabs' in both modes - `bottom-nav-container` (#0B1640 /
  #121726), fully rounded, lifted by `BeamUi.fabElevation`, at least 72 dp
  high (`shellNavBarMinHeight`, D1: not the board's 80, so the slot does not
  grow), 8 dp inside, 12 dp from the sides and 16 dp above the navigation-bar
  inset, so both layers stand on one line. It spans the whole width between
  the margins: in layout A its end is the end of Scan's room (Scan is hidden
  in selection), in B/C both sides meet the tabs' pill.
- Actions: three equal columns 6 dp apart, each a fully rounded button with no
  fill, at least 48 dp and as tall as the pill's inside (56 dp at 100%): a
  22 dp icon over its label, 4 dp apart, both in `selection-bar-content`
  (#D6E2FF light from the board, #C9D6F2 dark, derived in 2.3b; 13.45:1 and
  12.23:1 on the pill). Labels are B `label-medium` (13/18) at weight 700 and
  grow with the font scale up to 1.3x like the tabs' (D3, one cap
  implementation, `cappedShellLabelStyle` in `:core:ui`). When a column cannot
  hold a label's widest word, the actions become three full-width rows, icon
  beside the label, and the pill rounds by 36 dp; never a cut, ellipsis or
  smaller type.
- More sheet: the shared sheet container (white in light, `surface-raised` in
  dark; `surface-high` until `arkusze-b`, 2026-12-26), `titleMedium` title in
  `on-surface`, `Usuń` a `BeamActionSheetItem` in `error` (D4). Back, the drag gesture and a tap
  outside close only the sheet; `Usuń` closes it and starts the existing
  delete confirmation once.
- Slot: unchanged where the bar has one row (A 88 dp, B 89.14 dp above the
  inset, measured on the base 27708fbd); with three rows the slot is taller
  than before because the pill now stands 16 dp above the inset (see the AC8
  difference list of 2.3b).

Supersedes, for the bottom selection bar only: the 2026-09-19 light floating
island on `BeamSurface.surfaceFloating` with `BeamElevation.raised`, and the
2026-09-30 flat dark bar on the shell graphite (`SELECTION_ACTION_BAR_PLAN.md`
look; the navigation rail's selection actions keep the root design and are
unchanged); and the 2.3a entry's "Not yet in B: the selection bar (2.3b)".
Still in force: three labelled actions, `Usuń` only in the More sheet, no
selection fill, outline or caption on the bar, the count and Clear in the top
bar.

## 2026-11 shell B (step 2 slice 2.3a)

The bottom shell renders Redesign B on every tab (Rafael, 2026-11-30, D1-D3 of
2.3a): the band and the tabs of the slot, the floating Scan with its import
menu and the shell snackbar host sit in `ShellTheme`, the one
`BeamScreenTheme(BeamScreen.Shell)` (`docs/design.md` -> Screen opt-in
(step 2), invariant 4). The destinations under it keep their own design.

- Band: the slot is still a fixed full-width band and destinations still end
  above it (D3: content does not scroll under the bar, no board fade). Its
  colour is `bottomShellSurface` (`bottom-shell-surface`, #F2F5FC / #0C0F17),
  with no line. Detail's reading dock is a B capsule since 2026-12-15
  (`podglad-b-screen`), the editor's tool bar since 2026-12-26 (wypelnij-b A).
- Navigation: a pill, at least 72 dp high, fully rounded, `bottom-nav-container`,
  6 dp inside, lifted by `BeamUi.fabElevation` (fill, lift and shape application
  come from the one owner `Modifier.beamTabPillSurface(shape)` in `:core:ui`,
  `BeamTabPillSurface.kt`; `BottomNavTabs` and, since 2026-12-15, Detail's dock
  capsule `DetailDockCapsule` pass only the geometry); 12 dp from the sides and 16 dp
  above the navigation-bar inset. Four equal tabs: a 52 x 30 indicator
  (`bottom-nav-selected-container`) around a 22 dp icon, the label 4 dp below
  in B `label-small` (12/16, 600, selected 700), `bottom-nav-selected-content` /
  `bottom-nav-content`. Labels grow with the font scale up to 1.3x and no
  further.
- Scan: a 72 dp circle in `fab-container` with a 28 dp `fab-content` icon and
  no visible text; TalkBack still reads `cd_scan_fab`, tap scans, long-press
  and the accessibility action open Import PDF.
- Layout, measured once by the slot as if Scan were shown (`ShellBarLayout`):
  A Scan 10 dp beside the pill while every label fits on one line in its tab
  (below font scale 1.5); otherwise B Scan 12 dp above a full-width pill, 16 dp
  from the end; C as B with the tabs in a 2 x 2 grid (radius 36 dp) when B
  does not fit either. Lists end 16 dp above what stands over them: 16 dp in
  A, 72 + 12 + 16 = 100 dp in B/C, provided as `LocalShellListEndPadding`. The
  rail keeps 88 dp.
- Snackbar: shell host in the B `snackbar-*` roles, shape unchanged (16 dp);
  above the pill in A, above Scan in B/C, above the selection bar in
  selection, none on Detail.
- Bar insets (2026-12-01, `start-scan-cancel-offset`): the slot, Scan's place
  and the snackbar host stand on the navigation bar read through
  `core:ui` `BeamSystemBarInsets.kt` (`stableNavigationBarsPadding()`,
  `stableNavigationBarsBottom()`): on API 30+ the bar ignoring its visibility,
  below API 30 the visible bar. A bar hidden by an activity on top (the ML Kit
  scanner) never changes the slot height, `LocalShellListEndPadding`, Scan's
  place or the snackbar's bottom; the snackbar still clears the keyboard, and
  with no slot it stands on that stable bar
  (`ShellBarVisibilityInstrumentedTest`). No shell file reads
  `navigationBarsPadding()` or `WindowInsets.navigationBars`
  (`SharedSurfaceOwnershipTest`); the API choice is `BeamSystemBarInsetsTest`.
  The rail keeps `safeDrawing`.

Supersedes, for the bottom shell only (Detail's dock and the navigation rail
unchanged): the 2026-09-24 fixed shell's band on the page background with a
top hairline, Scan 16 dp from the end and 16 dp above the tabs, the 64 dp
indicator capsule and the fixed 88 dp list end; the 2026-09-30 dark graphite
band; and, for the shell's part, the 2026-10-10 shared bottom-bar surface
(Detail stays on it). Still in force: the 2026-09-24 rule that content does
not scroll under the shell. Not yet in B: the document-menu scrim and the
rail (deferred); the selection bar followed in 2.3b and the scan covers in
2.3c (entries above).

## 2026-12-07 Start header mark (nav v2 S2)

Supersedes the title part of the 2026-11-30 entry below: the Start header
shows the BeamDocs mark, not the word `Start`.

- The mark is `BeamDocsWordmark` with `MaterialTheme.typography.displaySmall`
  (Bricolage 800, 30/36 sp in B; no new raw sp value): "Beam" in the text
  colour (`BeamColors.current.text`), "Docs" in `colorScheme.primary` (the B
  `primary`). The shared wordmark's default (serif `BeamBrandTitleStyle`, used
  by the welcome screen) is unchanged.
- It is the header's one heading node; its visible text `BeamDocs` is its
  accessible name, so there is no new string resource. The tab and rail label
  stays `Start` (`bottom_nav_home`).
- Place and height are unchanged: the mark starts at the 20 dp title inset
  (D1), sits in the same 48 dp minimum row as `Dodaj plik`, and under the
  selection count it stays in place invisible with no semantics, so the header
  never changes height. The empty and loading Start show the mark alone.
- At 200% font scale and 360 dp the mark stays on one line, not ellipsized
  (checked from its text layout, `HomeStartHeaderInstrumentedTest`), and
  `Dodaj plik` keeps its 48 dp square.

## 2026-11-30 Start header in Redesign B (step 2 slice 2.2)

Supersedes the Start wordmark and its `TopActionPill` (Import, Search) below
for Start only; Folders and Favorites keep the pill.

- The Start header showed the title `Start` (`bottom_nav_home`) in the B
  `screen-title` style (`BeamType.screenTitle`, Bricolage 800 40/44; the BeamDocs
  mark replaces it since S2, see above) and, at
  the end of the title row, a 48 dp tonal `Dodaj plik` square
  (`primary-container` / `on-primary-container`, `BeamIcons.Import`) running
  the same import. Under the title, pinned in the header, a full-width search
  field: at least 56 dp, pill, 1 dp `border-soft` outline on `surface`, the
  search icon and the hint `Szukaj w tytułach i tekście`, which wraps at a
  large font. It is a button that opens the Search overlay, never a text
  input.
- Selection: the count and Clear replace the title and `Dodaj plik`; the
  field stays in place, disabled. The empty Start and the loading Start show
  the title only.

## 2026-09-25 header action icons 24 dp in the primary text colour

Rafael chose variant C from a Compose render of three variants on A065
(20 dp `textSub`, 24 dp `textSub`, 24 dp `textPrimary`), after comparing
Luma's top-right icons; open to revisit after use.

- `TopActionPill` icons (Start Import/Search, Folders Search/filter,
  Favorites Search) are `BeamUi.iconLg` (24 dp) in `textPrimary`, so the
  24-grid icons draw their full 1.8 stroke. Disabled keeps
  `BeamStateAlpha.DisabledContent`; 48 dp targets and positions are unchanged.
- Known trade-off: in light mode the icons are darker than the wordmark.
- Supersedes the `textSub` tint noted in the capsule-free entry below; the icon
  set's stroke width is unchanged everywhere else.

## 2026-09-25 Today and Yesterday headings in the primary text colour (Luma polish stage 4)

Rafael accepted after a before/after Compose render on A065
(`docs/codex/LUMA_VISUAL_POLISH_PLAN.md`, stage 4).

- `DocumentListGroupHeader` colours a heading by the existing
  `DateAddedHeader.relativeDay`: Today and Yesterday use `textPrimary`; dates of
  the current year, older dates and "no document date" keep `textSub`.
- Spacing and the non-sticky semantic heading are unchanged. Size and the
  weekday suffix: the 2026-10-01 day-heading entry above.

## 2026-09-25 header actions without a capsule (Luma polish stage 3)

Rafael accepted the visual direction of stages 1-3 together after a
before/after Compose render on A065 (`docs/codex/LUMA_VISUAL_POLISH_PLAN.md`)
and asked for one treatment across the top-level tabs. Supersedes the shared
tonal capsule (`surfaceHigh` light / `surfaceMuted` dark) behind header actions.

- Start (Import, Search), Folders (Search, filter) and Favorites (Search)
  draw their icon actions directly on the header background. `TopActionPill`
  keeps its 4/2 dp padding, so button positions, 48 dp targets, disabled alpha
  and the filter's active dot are unchanged. Icon size and tint: the entry
  above (24 dp `textPrimary`; this entry had kept `textSub`).
- Open: 200% font on the full shell, touch and TalkBack on a device; the
  Compose probe covers only the rendered header.
- Superseded 2026-12-08 (S3-B2a, Rafael) for the Dokumenty root header only,
  both segments, in Redesign B: its Search and Sort / folder sort-show actions
  are 48 dp round buttons on `surface` (22 dp icon in `iconPrimary`, 8 dp
  apart, no outline or shadow; descriptions, active dot and state description
  unchanged). Every other header keeps the bare icons above.

## 2026-09-25 section header link (Luma polish stage 2)

Rafael accepted after a before/after Compose render on A065
(`docs/codex/LUMA_VISUAL_POLISH_PLAN.md`, stage 2).

- A section header action that opens the list behind it uses
  `BeamSectionActionPresentation.Link`: `BeamType.sectionLinkLabel`
  (`labelLarge` at Medium 500, 14/20 sp), `primary`, trailing 16 dp chevron.
  Today only the Start "Recently added" header uses it.
- `Button`, the default, keeps the SemiBold `buttonLabel`. Global button and
  Material label typography are unchanged; size, colour, hit target and the
  row-or-stack rule are unchanged.

## 2026-09-25 document title weight Medium (Luma polish stage 1)

Rafael accepted after a before/after Compose render on A065
(`docs/codex/LUMA_VISUAL_POLISH_PLAN.md`, stage 1). Supersedes the SemiBold
title of the 2026-09-23 card readability update.

- `BeamDocumentListType.cardTitle` (`BeamType.documentCardTitle`) is Roboto
  Flex Medium 500, 16/22 sp, `onSurface`; line limits unchanged. It serves
  every saved-document list, so Start, lists, Favorites, folder, search and
  Reminders stay one title role.
- Material `titleMedium` and `BeamType.cardTitle` (folders, paywall,
  PostScan) stay SemiBold; section headings keep leading the page.

## 2026-09-24 navigation rail in a wide window of compact height (fixed shell stage 6)

Rafael chose the rail after a Compose render on A065
(`docs/codex/FIXED_SHELL_PREMIUM_POLISH_PLAN.md`, section 16). Supersedes the
bottom shell and floating Scan for windows where
`isWideCompactHeightWindow` (`:core:ui`, width >= 600dp and height < 480dp -
a phone in landscape) holds; the same rule places Detail's dock beside the
page. Portrait and tall windows keep the bottom shell unchanged.

- `ShellNavigationRail` stands at the start edge on the page background with
  one `bottomNavBorder` hairline along its end edge, painted only while a layer
  is live. It owns the start-side safe-drawing inset and its vertical insets;
  content gets the rail's measured width as start padding (`ShellRailFrame`),
  never a second inset.
- Scan heads the rail as a `navigationRailScanActionSize` (56dp) square with
  its label under it; from 170% text the label is dropped (the content
  description stays). Scan hidden (Settings, empty Start) keeps its space, so
  the tabs never move.
- Tabs are `BeamDocsBottomNavigationItem` with the same indicator and labels,
  stacked icon over label with no item padding and 4dp gaps, so four tabs fit
  a landscape phone at standard text. The rail is at least
  `navigationRailMinWidth` (80dp) and grows with the widest label. When very
  large text makes the stacked column taller than the window, labels move
  beside the icons (rail widens); scrolling is the last resort.
- Selection swaps the tabs for `BulkActionRail` (Share, Move, More with Delete
  in the sheet) through the same `ShellLayerMotion` as the bottom slot: both
  layers measured, the rail and the content never move.
- The shell snackbar spans the content only (start padding = rail width).
- List end padding keeps `topLevelBottomShellListPadding` in the rail window;
  reducing it is a separate decision.

## 2026-12-08 the shared B document card (S3-B2b; supersedes 2026-09-24 for Redesign B screens only)

Rafael's decisions D-B and D-F on the S3-B2 render probe. On every list that renders `HomeDocumentCard` under
Redesign B (`Start` recent section and skeleton, `Folders` incl. a folder's documents, the nested document list)
the document is a card, not a row; the Quiet Professional surface (Search) keeps the row below unchanged; Terminy has drawn the card since `terminy-b` (2026-12-12).

- Look by design is theme-owned: `BeamDocumentRowStyle.current()` (`:core:ui`, row | card) decides container,
  thumbnail slot, minimum height, gap and marker position. Its variants have no public constructor and no
  composition local, so no screen can pick one; no call site passes a look parameter (a review rule, not a gate).
- Card: `surface`, 1 dp `borderSoft` outline, radius 24 (`document-row`), padding 10 start / 10 top / 10 bottom
  / 6 end, content vertically centred, minimum 78 dp (tray 58 + 20), growing with the text. Cards of one group are
  8 dp apart where the row had its hairline (the card draws its own gap through `showSeparatorAbove`).
- Thumbnail (supersedes the 80 dp square for Redesign B): a 48x58 `surfaceRaised` tray, radius 12, holding the
  same `BeamThumbnail` loader at 40x52, bottom-centred, top corners 8, cropped. Neutral until S3-B3 brings the
  folder-colour frame. The failed-OCR marker (14 dp, 2 dp inset, top-start; see the 2026-12-08 decision below)
  and the 20 dp selected check bottom-end (2 dp inset) sit on the tray.
- Menu alignment (supersedes the "centred on the thumbnail" rule of the two-columns entry for Redesign B): the
  favorite star (22 dp, 2 dp before the menu, only for a `Ważne` document whose presentation shows the marker)
  and the 48 dp menu stand at the row end, vertically centred in the card.
- Day headings: the composable and the grouping rule are unchanged; under Redesign B the heading text starts
  4 dp inside the cards' start edge. Start's skeleton rows take the card container, gap, minimum and a tray slot.

## 2026-12-19 Search match on the document card (szukaj-b P5)

Rules of what is matched and when: `BeamDocs_App_Flow.md` -> "2026-12-19 Search match". The card draws two
elements, only from a match its Search host hands it (`DocumentCardStatus.searchMatch`); every other caller passes
none and the card looks as before.

- Title highlight: each matched range of the title on a `primary-container` fill with `on-primary-container` text,
  radius `BeamDocumentCard.matchHighlightRadius` (4), horizontal inset `matchHighlightInset` (2); the title keeps its
  weight, line count and ellipsis (a match beyond the ellipsis is not shown).
- Recognised-text line, directly under the title: a `BeamDocumentCard.textMatchIcon` (14) icon (`BeamIcons.Ocr`;
  `BeamIcons` has no text-lines icon), `textMatchIconGap` (8), then ONE line of the text in `on-surface-variant`,
  the match bold on the same highlight fill. When the line is too narrow, the words before the match are dropped
  first (a leading "…"); a match wider than the line starts at the line start; the end is cut with "…".
- Spoken: title first, then the line once as `search_text_match_spoken` ("In recognized text: %1$s", 8 locales);
  the menu stays a separate target, click and long press unchanged.
- Contrast >= 4.5:1 for the highlight and the line text in light and dark
  (`DocumentCardSearchMatchInstrumentedTest`).

## 2026-09-24 saved documents are rows, not cards (fixed shell stage 5, variant B)

Rafael chose variant B of the stage 4 comparison
(`docs/codex/FIXED_SHELL_PREMIUM_POLISH_PLAN.md`, sections 14-15). Supersedes
the `PremiumContentCard` surface of the saved-document card contract below
(its light 1dp shadow, white/`SurfaceDark` container and 12dp card gap):

- Every saved-document list (Start, document lists, Favorites, folder search,
  Reminders) renders `HomeDocumentCard` as a row on the page background - no
  container, no shadow, no border at rest.
- Rows of one group touch (`DocumentListGap.BetweenRows` = 0dp). Between two
  rows sits one `borderSoft` line at `borderHairline` (0.5dp), starting at the
  text column (`documentRowTextStart`: thumbnail + 12dp) and
  running to the row end - the same line and token as the Folders rows, so both
  tabs read as one list language. `borderSoft` rather than `divider`, because
  `divider` nearly disappears on the dark background.
- A selected row keeps the `documentCardRadius` shape as a
  `selectedContainerSoft` fill plus the thumbnail check; the separator stays
  outside the fill. Press ripple is clipped to the same shape.
- Thumbnail (same day, after Rafael compared with Luma; supersedes the 64dp
  thumbnail and 12dp start padding of 2026-09-23): 80dp square
  (`documentCardThumbnailSize`), flush with the list's page margin, so it lines
  up with the section and day headings. The row keeps only its 12dp end
  padding; the text column starts 12dp after the thumbnail (~4dp further right
  than before). `documentRowMinHeight` equals the thumbnail (80dp), the outer
  minimum is 96dp, and the menu stays centred on the thumbnail. Accepted cost:
  one row less per screen at times, and at 200% a folder/page line may break
  one width earlier. The selected fill starts at the thumbnail's edge.
- Unchanged here: title/meta/status roles, badges, menu, reminder badge,
  favorite mark (restyled 2026-10-01, entry above), heading gaps (8dp heading
  to row, 16dp before a group), text size.
- `PremiumContentCard`, `documentCardShadowElevation` and
  `documentCardSelectedBorderWidth` are removed; they had no other consumer.

## 2026-09-24 fixed shell (implemented 2026-09-24)

Rafael's direction after comparing Start with Luma: a stable frame - fixed top
bar, fixed full-width bottom navigation and scrolling content between them.
Plan: `docs/codex/FIXED_SHELL_PREMIUM_POLISH_PLAN.md` (stages 0-6 done
2026-09-24; open items in its section 17). The older entries
below that describe content under the shell, its edge fade or the nav pill
are superseded; they are no reason to restore a fade once it has been removed.

Implemented shape of the bottom shell (after Rafael's device QA 2026-09-24,
which supersedes the full-width Scan row and the "Scan never covers a card"
rule of the target above): the slot holds only the four tabs, on the page
`background` with one `bottomNavBorder` hairline along its top - the same calm
language as the Start header (dark mode: graphite without a line, 2026-09-30
entry above). Scan is the shell Scaffold's floating action,
16 dp from the end edge and 16 dp above the tabs; lists scroll under it and
end with `topLevelBottomShellListPadding` (Scan height + 16 + 24 = 88 dp), so
the last item scrolls fully clear of it. Destinations end above the tabs. The
band and the line are painted only while a layer is on screen - a slot with no live layer (full-screen search, Detail sliding
over, App Lock) keeps its height and shows the background. The tab indicator
is a 64 dp capsule (`bottomNavSelectedItemWidth`) around the icon; the label
sits below it (beside it in `RowPerItem`). The shell snackbar host sits above
the highest layer on screen, measured by the slot, not above the stable
reserve.

Top edge (2026-09-30): Start, Foldery, Favorites and Settings put their
header in `BeamTopLevelHeaderFrame` (status-bar inset + 8 dp, page background).
Start had lost the 8 dp when its header moved out of the list, so its title and
actions sat 8 dp higher than on the other tabs. `SharedSurfaceOwnershipTest`
guards the frame. Since 2026-12-01 (`start-scan-cancel-offset`) the frame's
status-bar inset is `stableStatusBarsPadding()` (`BeamSystemBarInsets.kt`): on
API 30+ the status bar ignoring its visibility, below API 30 the visible one,
so a status bar hidden by an activity on top never resizes the header or the
list under it (`StartBarVisibilityInstrumentedTest`).

Supersedes, as the target:
- the bottom-shell edge fade (2026-09-15, corrected 2026-09-18) and content
  scrolling under the shell (2026-09-15): the viewport of every shell consumer
  ends above the whole measured slot, navigation-bar inset included. The slot
  height is the one bottom-clearance owner; lists keep only a small end-of-list
  breathing space and never add the shell height to their content padding;
- the Start top edge fade (2026-09-23): the Start header, wordmark, Import and
  Search, plus the selection count and clear, is one opaque bar outside the
  list; only the reminder summary, section header, dates and cards scroll;
- the floating navigation pill (2026-09-17 capsule/multi-row radius) and the
  selection highlight across the whole destination: one opaque full-width
  shell surface with four labelled tabs (Scan floats above it, see the
  implemented shape), no outer
  capsule outline or container shadow; the tonal selection indicator sits
  around the icon only, the label stays outside it and keeps the existing
  action/selection colour.

Unchanged: Scan stays a separate `Role.Button`, never a fifth tab; all four
labels in every `LabelledBarLayout` fallback; the Scan-slot reserve where the
action is hidden; the stable slot height when selection swaps in bulk actions;
the 2026-09-23 card readability contract. Card lightness was decided later the
same day: rows, variant B (entry above). No gradient, blur or hide-on-scroll
animation.

## 2026-09-23 unfiled is neutral metadata

Supersedes the unfiled-attention state on saved-document cards: an unfiled
document always shows its folder like a filed one - a neutral folder icon and
`onSurfaceVariant` text, no container. The three-day threshold is removed.
The warning (amber) family stays reserved for reminders/deadlines and real
problems, never for "not sorted yet".

## 2026-09-23 document-card readability update (accepted after device review)

Supersedes earlier saved-document card dimensions and text roles. Its sizes
were superseded in turn: title weight (2026-09-25), thumbnail, padding and
outer minimum (2026-09-24 rows), metadata and status sizes (2026-09-30,
2026-10-01), unfiled attention (same day, entry above) and the signed-copy look
(2026-10-01 bare marks). Still valid from this entry:
- 8 dp vertical padding, the 12 dp gap between thumbnail and text, 4 dp between
  title and metadata and 8 dp before the status region.
- Menu targets, title line budgets, metadata wrapping, status order, card radius,
  list spacing and thumbnail cropping are unchanged. No workflow or data changes.
- Rafael accepted the light/dark phone screenshots on 2026-09-23 and requested merge.
  Large-font 150/200% device QA remains unconfirmed.

This file is the design-system contract for BeamDocs Android UI work. It defines
the scale, component discipline, layout behavior and interaction standards that
agents should follow when creating or refining screens.

Use this file together with:

- `AGENTS.md` for working rules, scope safety and verification discipline.
- `BeamDocs_Project_Memory.md` for current product decisions and active screen
  baselines.
- `BeamDocs_App_Flow.md` when a UI change touches navigation or critical flows.
- `docs/design.md` for canonical visual token names, token values and migration
  rules. `docs/design.html` is the dependency-free human-readable mirror of
  the same foundation.

This file is not a feature roadmap. Do not add screens, tabs, flows, billing
rules or product scope just because a component or pattern is described here.

`BeamDocs_UI_System.md` remains the Android product and UX guidance layer:
screen behavior, workflow expectations, accessibility, Compose guidance and QA
standards live here. Token source-of-truth work should start from
`docs/design.md` and the current `:core:ui` implementation.

The 2026-07-04 `BeamDocs Redesign Plan - Final Consolidated Implementation
Slices` remains historical redesign context, but the 2026-07-05 production Home
decision supersedes its recent-document carousel and global-gradient direction.
Current Home uses a vertical recent-document list, flat/tonal backgrounds and a
shared saved-document card contract. Standard user-facing labels for the
redesign are `Start`, `Foldery`, `Ulubione`, `Ustawienia`, `Nazwa dokumentu`
and `Folder`; use legacy names only when describing existing code/routes. The
Foldery bottom-nav destination stays noun-based. The German Foldery root header
also uses `Ordner`; Polish and English may keep `Organizuj` / `Organize`.

**2026-09-06 design-consistency target (delivered; final audit in the plan's
Slice 15):**
[`docs/design/DESIGN_CONSISTENCY_TARGET_BOARD.md`](docs/design/DESIGN_CONSISTENCY_TARGET_BOARD.md)
is the shared visual-state and QA reference for the slices in
[`docs/codex/DESIGN_CONSISTENCY_PLAN.md`](docs/codex/DESIGN_CONSISTENCY_PLAN.md).
It supersedes only the conflicting visual directions in
`docs/design/VISUAL_NORM_ROLLOUT_PLAN.md`, `docs/design/FOLDERS_REDESIGN_PLAN.md`
and `docs/design/UX_AUDIT_FOLLOWUP_PLAN.md`; their completed work, tests and
non-conflicting decisions remain valid. It does not supersede the closed
Settings root IA in `docs/design/SETTINGS_IA_PLAN.md`.

---

## Design North Star

BeamDocs should feel like a private, calm and precise document tool: fast enough
for everyday scanning, trustworthy enough for sensitive paperwork, and polished
enough that users understand what is happening without reading instructions.

Premium in BeamDocs means:

- calm hierarchy
- readable density
- precise spacing
- resilient large-font layouts
- local-first trust signals
- predictable Android-native behavior
- low visual noise

BeamDocs is a scanner hub and local document workspace, not a marketing app and
not a heavy PDF office suite.

---

## Design Layers

Every substantial UI element should support at least one of these layers.

| Layer | Purpose | Examples |
| --- | --- | --- |
| Trust Layer | Communicates local ownership, privacy, safety and control. | On-device OCR copy, privacy badges, export warnings, backup destination clarity, safe destructive confirmations. |
| Productivity Layer | Helps users scan, review, save, find, organize, sign and export quickly. | Embedded Scan action, recent documents, folder picker, quick actions, search states, sticky save CTA. |
| Premium Layer | Creates perceived quality through spacing, type, rhythm, motion and restraint. | Calm cards, balanced empty states, subtle status banners, consistent sheets, smooth transitions. |

Do not add decorative UI that does not strengthen trust, productivity or premium
clarity.

---

## Icon System

Production UI uses the semantic `BeamIcons` registry from `:core:ui`.
Individual screens and components own tint, size, state, touch target,
animation, surfaces and content descriptions. Icon vectors only provide the
glyph geometry.

Rules:

- Prefer existing `BeamIcons` entries before adding new vectors.
- Keep call sites semantic: use names such as `Folder`, `FolderPlus`,
  `MoreVertical`, `Back` or `Filter`, not implementation/path names.
- Do not import `androidx.compose.material.icons*` in production `src/main`
  code. A temporary exception needs an explicit documented allowlist and a
  follow-up to replace it with a BeamDocs-owned vector.
- Directional horizontal icons mirror at the vector boundary when appropriate;
  callers should not hand-roll RTL flips for `Back`, `Forward`,
  `ChevronLeft` or `ChevronRight`.
- Icons do not encode selected/disabled/error state through their path. Use the
  component's color, surface, badge, label and state semantics.

Detailed geometry and slice ownership live in
`docs/design/BeamDocs_Icon_System.md`.

Folder-topic glyphs (S3-B3a2, 2026-12-09): `Receipt`, `Contract`, `Percent`,
`Heart`, `Wallet`, `Umbrella`, `Envelope`, `Car`, `Briefcase` and `ShieldCheck`
(`icons/organization/BeamFolderGlyphIcons.kt`), outline on the 24 grid with the
organization icons' stroke, round caps and joins, drawn for 18 dp inside the
36 dp folder squircle (`BeamFolderSquircle`). With `Edit`, `Home` and `Folder`
they are the 13 folder glyphs; which folder gets which is decided only by the
glyph rule (`docs/design.md` -> Redesign B -> "Folder appearance") and the one
`FolderGlyph` -> vector choice in `FolderVisuals.kt`. Arcs in their path data
spell the flags out (`a2.5 2.5 0 1 0 5 0`): (observed) the packed form
`0 105 0` drew half circles on the first glyph sheet.

---

## Spacing And Layout Scale

Use the existing `BeamUi` tokens first. When adding or refining tokens, keep the
scale aligned to a 4dp grid with an 8dp rhythm.

| Size | Meaning | Typical use |
| ---: | --- | --- |
| 4dp | Micro gap | Icon/text gap, tiny indicator separation. |
| 8dp | Small internal gap | Compact rows, chip content, adjacent metadata. |
| 12dp | Metadata rhythm | Status pills, document metadata, compact section groups. |
| 16dp | Standard component padding | Cards, rows, compact page sections, button groups. |
| 20dp | Default phone page margin | Main content inset on normal phones. |
| 24dp | Large phone / sheet rhythm | Modal sheets, larger cards, comfortable section padding. |
| 32dp | Spacious state separation | Empty states, onboarding-like blocks, major screen groups. |
| 48dp | Major separation | Large vertical breaks, hero-to-content distance, rare. |

Rules:

- Prefer `BeamUi` spacing tokens over raw `dp`.
- Do not introduce random one-off values when a nearby token exists.
- Keep fixed-format controls stable with explicit min sizes, aspect ratios or
  layout constraints.
- Do not solve overflow by shrinking text below the design system. Reflow,
  stack or regroup first.
- Main phone content should usually feel compact at 20dp horizontal margins,
  unless an existing BeamDocs screen baseline says otherwise.
- The bottom bars (the tabs and the Detail dock) share one surface owner,
  `beamBottomBarSurface()` (2026-10-10 entry), so its contrast can be tuned
  without changing menus, sheets or the light-mode bulk action island.
- The bottom-shell layout, its list end padding and the removal of the
  2026-09-15/09-18 bottom edge fade and the 2026-09-23 Start top edge fade are
  owned by the 2026-09-24 fixed shell entry at the top; the fade code is gone.
- The shell slot keeps both of its layers measured, so selection mode never
  changes its height, but places only the live layer or one still fading out.
- Home top-level sections should keep a clear block rhythm. The quick access
  rail to the next content section uses `BeamUi.space20`; a section title to
  its direct content, such as the recent document list, stays tighter at
  `BeamUi.space12`.
- Document-card action affordances use full touch targets even when the visible
  icon is compact. Prefer the three-dot menu for secondary per-document actions;
  long-press on saved-document cards enters selection mode.

---

## Typography Scale

Use the existing Material/BeamDocs typography roles first. The target rhythm is:

| Role | Target size | Weight | Line height | Use |
| --- | ---: | ---: | ---: | --- |
| Display small | 32sp | 600 | 40sp | Rare onboarding/paywall hero moments. |
| Screen title | 27sp | 700 | 34sp | Top-level root titles through `BeamScreenTitleStyle`. |
| Headline large | 29sp | 700 | 36sp | Rare larger in-flow headings and legacy `BeamType.screenTitle` call sites. |
| Headline medium | 23sp | 700 | 30sp | Strong main section headings. |
| Title large / section header | 20sp | 600 | 26sp | Main in-screen sections through `BeamType.sectionHeader`. |
| Title medium / subsection header | 16sp | 600 | 22sp | Settings, reminder and folder groups through `BeamType.subsectionHeader`. |
| Title small | 15sp | 700 | 20sp | Dense labels and compact legacy roles; not a main section header. |
| Body large | 16sp | 400 | 24sp | Primary readable copy. |
| Body medium | 14sp | 400 | 20sp | Metadata, secondary text, helper text. |
| Label large | 14sp | 600 | 20sp | Buttons and clear commands. |
| Label medium | 12sp | 600 | 16sp | Section labels, badges, tags, short captions; use subtle positive tracking for label separation. |
| OCR mono | 13sp | 400 | 20sp | OCR text preview only when monospace improves scanning. |

Rules:

- Interactive text and important readable content should not go below 14sp.
- Screen titles should feel decisive and editorial: use the sans-serif
  `BeamScreenTitleStyle` at 27sp/700/34sp for top-level roots.
- The stylized serif `BeamBrandTitleStyle` is reserved for the Home/first-start
  `BeamDocs` brand wordmark. Ordinary top-level screen titles should use the
  sans-serif screen-title role, currently `BeamScreenTitleStyle`.
- `BeamSectionHeader` is reserved for main in-screen sections and uses
  `BeamType.sectionHeader` (20sp/600/26sp) with the semantic `primary` color.
  **Supersedes 2026-09-17 for the Start list header (plan slice 7):**
  `Letzte Dokumente` passes `textPrimary`; its view-all action keeps the
  action color.
  **Supersedes the 170 % stacking threshold as the only rule (2026-09-17):**
  the title and its action share one row only when both fit at their
  single-line widths; otherwise the action moves below the title, which may
  wrap to two lines and ends with an ellipsis rather than a silent cut.
- `BeamSubsectionHeader` is reserved for quieter groups inside a screen section
  and uses `BeamType.subsectionHeader` (16sp/600/22sp) with `textSub`/
  `onSurfaceVariant`. Keep the caller-owned spacing and touch target unchanged.
- The two header levels are intentional: use `BeamSectionHeader` only for a
  main in-screen anchor such as `Letzte Dokumente`; use
  `BeamSubsectionHeader` for grouped-menu and subgroup labels such as Settings,
  Reminders and Foldery. Do not promote every titled group to the primary
  section-header treatment.
- **Supersedes (2026-09-21) the in-list back header:** two title levels only.
  The four top-level destinations use `BeamTopLevelHeader` with the large
  `BeamScreenTitleStyle` title and no back arrow; the header has no
  `navigationIcon` slot any more. Every screen reached by drilling in uses a
  small, pinned Material top app bar with the back arrow and a `titleLarge`
  title, following the M3 guidance for dense subpages. `BeamSubpageTopBar` in
  `core:ui` owns it (Settings subpages; the due-date screen is the Terminy tab and
  uses the top-level header since S4a). **Look superseded for the Settings
  subpages, 2026-12-22 (Options in B, P3):** no Material app bar and no
  `titleLarge`; see the P3 entry in the Settings section;
  `DocumentsTopBar` renders the same bar for document lists but stays bound to
  selection, search and overflow. The due-date screen used to scroll a large
  title with a back arrow inside its list, 8dp lower than the roots; since S4a it is a
  tab root with the top-level header and no back arrow.
  Exception (2026-12-12, postscan-b P2, the board wins: Rafael „robimy według
  mockupu który stworzyliśmy, jeśli to zmienia stare reguły to je
  nadpisujemy”): PostScanReview, its recovery screen and the review handoff
  curtain draw no Material top app bar; their header is a 48dp round Back
  button with the title beside it in `headlineLarge` (PostScanReview below).
- Use `titleLarge` outside these shared headers for app bars, document titles and
  genuinely important cards.
- Document names should generally allow two lines before ellipsizing.
- A wrapped card name keeps its ` · ` segment separator at the end of a line,
  never at the start of the next one: the shared card renders the space before
  the separator as a no-break space (`documentCardTitleForDisplay`). This is
  display only; stored names, search and exports keep the plain space.
- **Saved-document list roles (2026-09-15 PDF-list refinement; sizes as of
  2026-10-01, see the dated entries at the top):** `BeamType.documentCardTitle`
  (Medium 16/22sp), `documentCardMeta` (Normal 14/20sp: folder, page count),
  `documentCardStatus` (Medium 14/20sp) and `documentListDayHeading` (Medium
  18/24sp), defined once in `BeamDocumentListType`; they are card roles, and
  `titleSmall` keeps its size. Reserve two title lines at 100%, three from 130%
  and four at 200% (`documentCardTitleMaxLines`); do not shrink text to preserve
  density. The thumbnail aligns to the top, the menu keeps a 48dp slot,
  folder/favorite do not compete with status wrapping, and the deadline
  occupies a separate status region only when present (the signed-copy status
  was retired on 2026-10-19). Day headings are plain
  semantic list headings, never sticky. Every saved-document list reads one
  rhythm from `documentListGapBefore`: rows of a group touch (one separator
  line), 8dp from a heading to its first row and 16dp before the next group. A
  day heading of the current year omits the year (`d. MMM`); older days keep
  `d. MMM yyyy`. Today and Yesterday read in `textPrimary` with their weekday.
  The underlying plan is `docs/codex/PDF_LIST_VISUAL_POLISH_PLAN.md`.
- Long localized labels, especially Polish and German, must remain usable at
  150% and 200% font scale.
- Do not use hero-scale text inside compact panels, rows, sheets or toolbars.

---

## Shape And Elevation

Use `BeamRadius` and existing surface tokens first. Shape should communicate
structure without making every object look identical.

| Radius | Meaning | Typical use |
| ---: | --- | --- |
| 8dp | Small detail | Mini chips, small handles, tight indicators. |
| 12dp | Compact control | Tags, small option surfaces and the text fields outside the dialogs; a dialog's field is 16dp (`BeamDialogTextField`, 2026-12-25). |
| 16dp | Rows and buttons | List rows, action rows, standard controls. |
| 20dp | Content card | Important grouped surfaces; the saved-document row's selected fill uses 16dp. |
| 24-28dp | Modal surface | Bottom sheets and larger modal surfaces; dialogs read `MaterialTheme.shapes.extraLarge`, 28dp in Redesign B. |

Rules:

- Document previews may keep a more rectangular geometry than soft controls.
- Saved-document thumbnails use a visible `10dp` radius. Light mode uses the
  dedicated subtle thumbnail border token; dark mode relies on its tonal
  contrast and keeps the default thumbnail frameless.
- **Saved-document rows (2026-09-24 rows entry at the top; supersedes the
  `PremiumContentCard` card of 2026-09-17 and the 20dp/76dp/92dp card of
  2026-09-16):** `BeamUi.documentCardRadius` (16dp) shapes only the selected
  fill and the press ripple. The thumbnail is 80dp (`documentCardThumbnailSize`)
  with 8dp vertical padding and a 96dp `documentCardOuterMinHeight`. The row
  minimum, `documentRowMinHeight`, equals the thumbnail (80dp), so a row only
  grows when its text column outgrows the thumbnail; no fixed height may clip
  large text. Thumbnails retain their 10dp radius. These tokens do not change
  global shapes.
- A container that clips a highlighted child must keep the child's rounded
  corner inside its own arc (learned from the 2026-09-17 multi-row navigation
  pill, since replaced by the fixed shell).
- Avoid heavy shadows. Prefer tonal/elevation surfaces and subtle outlines.
- Do not nest cards inside cards. Use sections, rows, dividers or full-width
  surfaces instead.
- Empty, helper and low-content states placed near document lists must not
  reuse the exact document-card silhouette. Use a different inset, shape,
  border style or surface treatment so they do not read as document rows.
- Keep destructive actions visually separated and unmistakable.

---

## Color And Trust Signals

Use `BeamColors` semantic roles and the current BeamDocs palette. Do not copy
external palette values into production without reconciling them with the app
theme.

Rules:

- **Superseded as the target (Rafael, 2026-11-28):** Redesign B (light F1
  Szafir i słonecznik, dark Granat przygaszony, Roboto Flex text with
  Bricolage Grotesque titles) replaces Quiet Professional. Values, shapes and
  large-font rules live in `docs/design.md` -> Redesign B and its `redesignB`
  token group. The rules and tables below describe the code, which every screen
  still uses; they are rewritten to the Redesign B values when the last screen
  has migrated to B (the adoption milestone in `docs/design.md`), not at the
  foundation. The F1 foundation (29.11) put the B colours in `:core:ui`
  (`RedesignBColor.kt`, `RedesignBPalette.kt`) beside Quiet Professional. A
  screen renders B only through `BeamScreenTheme(BeamScreen.X)` and its entry in
  the screen registry (`docs/design.md` -> Screen opt-in (step 2)); Start is in
  B since step 2 slice 2.1, in its current layout. The window, the shell and
  the shell snackbar host stay in the root design until the shell slice 2.3, so
  a snackbar raised from Start is Quiet Professional until then.
- **Redesign B contrast rules** (reusable for every B screen; values and the
  field-to-role map live in `docs/design.md` -> Redesign B, the floors are
  enforced by `RedesignBPaletteContractTest`). Both modes. Text roles
  (`on-surface`, `text-sub`) reach 4.5:1 on background, surface and
  surface-high; `text-muted` 4.5:1 on background and surface-low; the primary
  text role `primary-label` 4.5:1 on background and surface (dark `primary` is
  a fill, not text); a filled action label 4.5:1 on its fill (primary, error,
  tonal); snackbar message and action 4.5:1 on the B snackbar container and its
  dismiss icon 3:1; overdue bare text 4.5:1 on background and card and the pill
  ink 4.5:1 on its fill; every folder ink 4.5:1 on its container (seven folders
  per mode, dark "Bez folderu" included); bare icons, the star (outline on
  light, fill on dark), the drag handle, outlines and borders (outlined button,
  PostScan Discard, Smart sheet Reject, text-field border unfocused, focused and
  error) 3:1 on the surface they sit on; the selected nav icon 3:1 on its
  indicator and nav labels 4.5:1 on the bar. Exceptions, each with its cue and
  no floor: `text-disabled`; the overdue card outline (the pill and the bare
  text carry the state), the default decorative outline (cards separate by tone
  and shape) and the dark sheet edge over the scrim (the sheet shape and drag
  handle); these are decorative.
- **Dark surface ladder for B (D2, replaces the Quiet Professional 1.18 rule
  for B only):** each of the three steps background -> surface -> surface-high
  -> surface-highest reaches 1.07:1 (measured 1.09 / 1.08 / 1.09 on the canvas
  values). A dark card that needs separation carries a named cue, an outline or a
  tonal container; a frameless dark folder group, which relies on tonal
  separation today, must show that cue in its screen slice before B is enabled on
  that screen. The Quiet Professional 1.18 test stays for Quiet Professional.
- **Smart for B (D3):** the Smart ink must differ from the secondary ink (light
  `#5B4CB0`, dark `#B8ABF5`, both on the secondary container); the label reaches
  4.5:1 on the B card and review surfaces and the sparkle 3:1 on its container.
- The color system in code is Quiet Professional: Ink + Paper + Sage + Steel.
  Neutral Obsidian/paper surfaces must dominate the UI. Sage is for Scan,
  primary actions and selected states. Steel is for OCR, Smart Organization
  controls and PRO. Iris marks a Smart suggestion - its sparkle, label and
  review cue - and nothing else (2026-10-09, supersedes Steel for that mark).
  Muted Brass is for attention, due-date and recoverable warning states.
  Clay Red is for destructive and failed states only.
- Dark theme tokens (values checked against `Color.kt` on 2026-10-21; the code
  wins):

| Token | Value | Usage |
| --- | --- | --- |
| `background` | `#090D12` | Screen canvas. |
| `surfaceLowest` | `#070A0E` | Lowest depth layer. |
| `surfaceLow` | `#101720` | Secondary sections and muted controls. |
| `surface` | `#182130` | Cards, fields and search. |
| `surfaceHigh` | `#27334A` | Sheets and modals; same value as `surfaceRaised`. |
| `surfaceHighest` | `#33415C` | Strongly selected or elevated neutral surfaces. |
| `surfaceBright` | `#33415C` | Emphasized neutral surface (Material role, mapped to `surfaceHighest`). |
| `textPrimary` | `#F3F6FA` | Titles and primary text. |
| `textSecondary` | `#B6C1D0` | Body copy, counts and metadata. |
| `textTertiary` | `#8C99AA` | Low-priority metadata. |
| `textDisabled` | `#647080` | Disabled content only. |
| `iconPrimary` | `#D7DEE7` | Standard active icons. |
| `iconSecondary` | `#8C99AA` | Passive icons. |
| `outlineStrong` | `#66748A` | Inputs, focusable controls and important borders. |
| `outline` | `#44526A` | Cards and chips; same value as `borderSoft`. |
| `outlineVariant` / `divider` | `#35425A` | Separators and decorative lines. |
| `primary` / `onPrimary` | `#8FC7B8` / `#052016` | Sage actions and Scan. |
| `primaryPressed` | `#77B7A7` | Pressed fallback when overlay is insufficient. |
| `primaryContainer` / `onPrimaryContainer` | `#183C33` / `#C7E5DC` | Selected/action containers. |
| `secondary` / `onSecondary` | `#A8B4D6` / `#0B1238` | Steel OCR/Smart/PRO. |
| `secondaryContainer` / `onSecondaryContainer` | `#2B344C` / `#DCE2F5` | Smart/PRO containers. |
| `smart` / `smartCont` | `#B8ABF5` / `#2F2A4F` | Iris Smart suggestion mark: sparkle tile, label, review cue. |
| `success` / `successContainer` | `#8FC7B8` / `#183C33` | Small success states. |
| `warning` / `warningContainer` | `#D2A66D` / `#3B2B18` | Attention and due-date states. |
| `error` / `errorContainer` | `#E08A8A` / `#462323` | Failed and destructive states. |
| `tertiary` / `tertiaryContainer` | `#A5B0BE` / `#273140` | Neutral fallback only. |
| `scrim` | `#000000` | Modal scrim. |

- Light theme tokens (values checked against `Color.kt` on 2026-10-21; the code
  wins):

| Token | Value | Usage |
| --- | --- | --- |
| `background` | `#F5F7FA` | Screen canvas. |
| `surfaceLowest` | `#FFFFFF` | Lowest light layer. |
| `surfaceLow` | `#F0F3F7` | Subtle sections and muted controls. |
| `surface` | `#FFFFFF` | Cards, fields and search. |
| `surfaceHigh` | `#E8EDF3` | Sheets and elevated surfaces. |
| `surfaceHighest` | `#DDE3EA` | Strongly selected or elevated neutral surfaces. |
| `surfaceBright` | `#FFFFFF` | Emphasized light neutral surface. |
| `textPrimary` | `#17202B` | Primary text. |
| `textSecondary` | `#536172` | Body copy and metadata. |
| `textTertiary` | `#647184` | Low-priority metadata. |
| `textDisabled` | `#8C96A3` | Disabled content only. |
| `iconPrimary` | `#344050` | Standard active icons. |
| `iconSecondary` | `#6F7C8D` | Passive icons. |
| `outlineStrong` | `#7F8B9A` | Inputs and important borders. |
| `outline` | `#AEB9C6` | Controls, chips and stronger structural borders. |
| `outlineVariant` / `divider` | `#D2D9E1` | Ordinary card borders, separators and decorative lines. |
| `primary` / `onPrimary` | `#2F6F5E` / `#FFFFFF` | Sage actions and Scan. |
| `primaryPressed` | `#275C4F` | Pressed fallback when overlay is insufficient. |
| `primaryContainer` / `onPrimaryContainer` | `#DDEBE6` / `#153B31` | Selected/action containers. |
| `secondary` / `onSecondary` | `#53627F` / `#FFFFFF` | Steel OCR/Smart/PRO. |
| `secondaryContainer` / `onSecondaryContainer` | `#E4E8F2` / `#26324A` | Smart/PRO containers. |
| `smart` / `smartCont` | `#5B4CB0` / `#ECE9FB` | Iris Smart suggestion mark: sparkle tile, label, review cue. |
| `success` / `successContainer` | `#2F6F5E` / `#DDEBE6` | Small success states. |
| `warning` / `warningContainer` | `#8A5A1F` / `#F3E4CF` | Attention and due-date states. |
| `error` / `errorContainer` | `#9E3E3E` / `#F2DADA` | Failed and destructive states. |
| `tertiary` / `tertiaryContainer` | `#6F7C8D` / `#D2D9E1` | Neutral fallback only. |
| `scrim` | `#000000` | Modal scrim. |

- Material 3 mapping is fixed: `background` maps to `background`; `surface`
  maps to `surface`; `surfaceContainerLowest`, `surfaceContainerLow`,
  `surfaceContainer`, `surfaceContainerHigh` and `surfaceContainerHighest`
  map to the matching BeamDocs surface depth. `primary` is Sage, `secondary`
  is Steel, `tertiary` is neutral fallback, `error` is Clay Red, `outline` and
  `outlineVariant` use the BeamDocs outline ladder, `surfaceTint` is always
  `Color.Transparent`, and inverse roles are explicitly assigned calm values.
- Dynamic Color must not override BeamDocs semantic colors. BeamDocs uses this
  static brand palette in both themes.
- `accent`, `premium` and `processing` are not production color roles. Use
  `primary`, `secondary`, semantic badge tokens, success/warning/error tokens
  or feature-local semantic mappings instead.
- Icon color rules: standard active icons use `iconPrimary`; standard passive
  icons use `iconSecondary`; selected navigation and Scan use Sage; the
  Smart suggestion sparkle uses Iris; OCR and PRO use Steel; warning uses muted Brass; destructive uses Clay Red;
  disabled uses `textDisabled`. Passive folder icons must not use Sage.
- `Bez folderu` (`Nieprzypisane` / unfiled until 2026-12-07, flow fix 1) is
  always neutral folder metadata, however long
  the document has been unfiled (2026-09-23 supersedes the several-days Brass
  promotion). Muted Brass belongs to due-date/reminder states and real problems.
- State overlays use `BeamStateAlpha`: pressed `0.12f`, focused `0.12f`,
  selected `0.16f`, disabled content `0.38f`, disabled container `0.12f` and
  modal scrim `0.60f`. Do not create local surface colors with alpha when a
  semantic token or state overlay exists.
- Placeholder and disabled states must be readable and structurally clear.
  Disabled content uses `textDisabled`; disabled containers use a semantic
  container plus `BeamStateAlpha.DisabledContainer`, not hand-tuned low alpha
  text that falls below accessible contrast.
- Paywall/PRO surfaces stay mostly neutral. Steel marks PRO through badges,
  icons, borders, selected plan details and highlighted benefits. The primary
  purchase CTA remains Sage; do not make the default filled purchase button
  Steel.
- Favorite, success and processing are separate semantic states. **2026-09-15
  supersedes the olive-gold favorite hue:** the saved-document star is a
  gold-brown star taken from the shared warning family
  (`Warning*`), never Sage, so it stays calm beside CTA, FAB and selected
  navigation states. **2026-09-30 supersedes the surface badge:** the star
  is a bare 20 dp mark, a `favoriteStarFill` (dark `Warning`) inside a
  `favoriteStarOutline` (light `Warning`), the same pair in both themes. The
  surface disc read as a hole in the page in dark mode. Placement: the star
  ends the folder line (2026-10-01 entry at the top). Fill or outline reaches
  3:1 on white paper, the card surface and the thumbnail placeholder
  (`DocumentListStatusContractTest`).
- Success, including `Podpisano`, uses the success/Sage family only for small
  status markers, chips and labels. Do not use Steel for signed/success and
  do not create large green success surfaces.
- `primaryContainer` is reserved for selected, affirming or high-trust states.
  Ordinary badge-like elements start from a neutral or semantic badge container
  in both light and dark mode.
- Badge tokens are semantic, not color-name based. Use purpose tokens such as
  `badgePdf*`, `badgePending*`, `badgeDeadline*`, `badgeSuccess*` and
  `badgeError*` instead of choosing a hue locally. New badge pairs must have
  explicit light and dark values and pass WCAG AA contrast for small text.
- Overdue reminder UI must use dedicated BeamDocs tokens, not Material
  `errorContainer` / `error` fallbacks. Use `overdueContent`: light `#8C2B12`,
  dark `#FFB89C`. Status marks carry no container or border, so the former
  `overdueBorder` and (2026-10-01) `overdueContainer` tokens were removed
  (supersedes the three-token overdue rule). These tokens represent a
  time-sensitive reminder state, not a destructive action or processing error.
  The rule covers every surface that names the overdue state: the Start due-date
  summary bar tints its bell and `Po terminie · <date>` line with
  `overdueContent` like the card's overdue mark (2026-09-23; it used the amber `warning`,
  so one state showed two colours on one screen). Non-overdue lines of that bar
  stay neutral.
- Feature-local palettes, such as Settings' `settingsPalette()`, should remain
  thin mappings over `BeamColors`. Screen, sheet, selected and disabled states
  in those feature surfaces should use the local palette rather than reaching
  directly for ad hoc Material theme colors.
- Selected states must combine foreground and structure. A selected chip, row,
  tab or bottom-nav item needs selected foreground plus an indicator, border or
  shaped container; do not rely on a pale container or icon tint alone.
- Subtle `outlineVariant` borders are the default separation for ordinary light
  cards, list items and compact surfaces when separation is needed. Use
  `outlineStrong` only for focused inputs, active controls and important states.
  Borders are not a requirement to draw a thin line around every element; use
  spacing, grouping or surface contrast when that communicates structure more
  calmly.
- Saved-document rows on Home, Ulubione, Foldery/search lists and equivalent
  surfaces sit on the page background with no container, shadow or resting
  border (2026-09-24 rows entry). Selected and accessibility-focused states
  retain structural borders.
- **Supersedes, 2026-09-10 (Design Consistency Slice 13; for Settings
  superseded 2026-12-20 by Options in B P2, see Settings):** Settings uses the
  Foldery group contract, not white outlined cards (group surface and outline:
  the 2026-09-14 entry below); dividers are hairline `borderSoft`. Ordinary leading icons are plain `iconSecondary` icons
  in a 36dp slot with no visible container. Only the Pro card keeps its
  semantic `secondary` icon pair; a row icon never borrows it, whatever the
  glyph.
- **Supersedes, 2026-09-14 (group surface contrast):** the light tonal groups
  without an outline read too weakly against the `#F5F7FA` canvas. Foldery
  groups (including Bez folderu and the loading rows), the Settings sections
  and the Pro card take `BeamSurface.groupContainer` and
  `BeamSurface.groupBorder`: light mode is white `surface` with a
  `borderSoft` outline at `borderHairline` (0.5dp), no shadow and no tonal
  elevation; dark mode keeps `surfaceLow` and draws no outline. One outline
  surrounds the whole group - a Foldery row draws only its slice of it, and no
  single row or setting is outlined. The outline sits under selected and
  focused borders. `BeamRadius.lg`, spacing and the inner dividers are
  unchanged. If the outline fades
  on straight edges on a device at normal scale, raise only
  `groupBorderWidth` to `borderThin` after ruling out a clipping defect; never
  compensate with a darker colour or a shadow.
- **Fills inside a group (2026-09-30):** a folder icon tile, a loading
  placeholder and the swipe reveal take `BeamSurface.groupInset`, one step
  above the group (`surfaceLow` in light, `surface` in dark). `surfaceMuted`
  is the dark group fill itself, so the icon tile was invisible in dark mode
  while light mode showed it. Light mode is unchanged.
- **Optional row lines are reserved, not dropped (landed 2026-09-17):** a list
  row that hides an optional line becomes shorter than its neighbours, and the
  raggedness grows with the font scale (68dp against 87.5dp at scale 2).
  **Supersedes (2026-09-21)** the empty-folder part of that rule: a folder with
  no documents now shows its count like any other, `0 Dokumente` /
  `0 dokumentów`, from the same `folder_document_count` plural. An empty meta
  line read as missing data; the `folder_empty_root_meta` (`Leer` / `Pusty`)
  label is removed.

- Dark surfaces must use `BeamColors` and `MaterialTheme.colorScheme` semantic
  roles from the Quiet Professional palette; do not swap surface roles
  locally in components to tune one screen in isolation.
- In dark mode, folder groups are frameless: their surface contrast is the
  separator. Selected and accessibility-focused states
  retain their semantic borders.
- Light surfaces should stay close to white with neutral muted surfaces and
  green action states. Do not locally reintroduce blue/purple primary tints.
- Dark mode uses a deliberate depth ladder:
  app canvas/background, base content surface, muted embedded controls,
  elevated/featured content, outline and selected state. Components should map
  to these roles deliberately instead of picking nearby dark tones by eye.
- The dark app canvas uses the flat `background` (`#090D12`). Feature cards,
  rows and toolbars should still use `BeamColors`/Material surface tokens
  instead of local gradients.
- In dark mode, `surfaceRaised` is only for featured or floating containers
  such as the `Bez folderu` inbox card, bottom rails and prominent lifted
  content. It is not the default pressed, selected or focused color.
- In dark mode, `surfaceMuted` is for embedded controls and subtle utility
  surfaces such as search, icon containers and neutral metadata pills.
- In dark mode, `outline`/`outlineStrong` should clarify structure without
  becoming visible decoration. Use `outlineStrong` for cards, focused controls
  and floating surfaces that need clear separation from `surface`.
- `selectedSurface` must never be used as the default background for an
  inactive component. Selected states need selected foreground plus a shaped
  container, indicator or border.
- Pressed and focused states use dedicated state roles: `pressedSurface` for
  press feedback and `focusedBorder` for keyboard/accessibility focus. Do not
  reuse a normal elevated container as state feedback.
- Error/danger color is reserved for destructive or failed states.
- Warning color is for recoverable risk, missing setup, weak confidence or
  blocked operations.
- Do not lower text alpha below accessible contrast.
- Dark mode should remain calm and readable; avoid opaque screen-level dark
  surfaces that fight the app root treatment unless intentionally scoped.

---

## Component Vocabulary

Do not create a large component framework upfront. Extract shared components
only when the pattern repeats, has stable meaning and improves consistency.

### Canonical Document Action Labels

Use one visible label for the same document action across Home, Foldery,
Ulubione, Detail and PostScanReview. Content descriptions may add context for
accessibility, but visible copy should stay consistent:

| Action | English | Polish | Notes |
| --- | --- | --- | --- |
| Sign a document | `Sign` | `Podpisz` | Use `Sign document` only for full screen titles or explanatory copy. Do not use `Sign now` for ordinary document actions. The Detail dock opens the Fill and sign editor with the short label `Fill` / `Wypełnij` (`fill_sign_action_short`, #199). `Wypełnij` and `Podpisz` stay two entries to one editor (Rafael, 2026-12-07): the dock opens it on the current page, the card menu on the last page in signing mode; do not unify them (`BeamDocs_App_Flow.md` signing contract). |
| Move a document into a folder | `Move to folder` | `Przenieś do folderu` | Use this for single-document menus and bulk move actions; avoid a bare `Move` when the destination is specifically a folder. |
| Due date from the Detail dock | `Due date` | `Termin` | Short label of the four-slot dock (`post_scan_action_add_reminder`) with or without a due date; the scheduled date goes into the content description. Per locale: DE `Frist`, ES `Vencimiento`, FR `Échéance`, IT `Scadenza`, NL `Deadline`, PT `Prazo`. Superseded 2026-12-07 (flow fix 1): was `Remind` / `Przypomnij`. |
| Add, edit or delete a due date from a menu | `Add due date` / `Edit due date` / `Delete due date` | `Dodaj termin` / `Edytuj termin` / `Usuń termin` | Stateful menu rows (`reminder_sheet_title`, `reminder_edit_title`, `reminder_delete`) describe the next action, like the favorite labels, and match the sheet title. Rule changed 2026-10-22 to follow the document card menu; superseded 2026-12-07 (flow fix 1, one word per concept): the attached object is the termin, `przypomnienie` / reminder names only the notification alert. Was `Dodaj przypomnienie` / `Edytuj przypomnienie` / `Usuń przypomnienie`. |
| Favorite state | `Add to favorites` / `Remove from favorites` | `Dodaj do ulubionych` / `Usuń z ulubionych` | Stateful toggle labels may differ because they describe the next action. |

English visible copy uses sentence case: `View all`, not `View All`. Only proper
names and the product name keep their capitals.

Preferred BeamDocs component vocabulary. The third column names what exists in
code (checked 2026-10-21); a name marked "none yet" is the target name for a
future extraction, not a component to import.

| Component | Purpose | In code |
| --- | --- | --- |
| `BeamScanFab` | Global primary scan action, never a bottom-nav tab. | `ShellScanFloatingAction`, `ShellRailScanAction` (`app/.../navigation/BottomNavScanAction.kt`) |
| `BeamDocumentCard` | Rich document summary with thumbnail, title, metadata and status. | `HomeDocumentCard` with `DocumentCardPresentation`, one row for every saved-document list |
| `BeamDocumentRow` | Compact document list item for dense library/search/folder views. | none separate: `HomeDocumentCard` is the row (2026-09-24) |
| `BeamFolderCard` / `BeamFolderRow` | Folder entry with count, status and system-folder handling. | `FolderHubRow` (Search overlay folder rows only since S3-B3b), `FolderChoiceRow` and `NewFolderChoiceRow` (`:ui:document-contract`: the Move sheet and PostScan's folder picker) |
| Folder hub tile (S3-B3b) | Redesign B `Foldery` hub: colour tile per folder, neutral `Bez folderu` tile, dashed `Nowy folder` tile. | `FolderHubFolderTile`, `FolderHubUnfiledTile`, `FolderHubNewFolderTile` (`folders/components/FolderHubTile.kt`) |
| Folder interior (S3-B3c) | Redesign B list scoped to one folder: hero card, heading with outline sort pill, round interior bar, empty folder. | `FolderInteriorHero`, `FolderInteriorHeading` (`components/FolderInteriorHero.kt`), `FolderInteriorTopBar`, `FolderEmptyState` (`components/FolderInteriorEmpty.kt`) |
| `BeamPrivacyBadge` | Short semantic trust signal such as on-device, local OCR or no cloud. | none yet |
| `BeamStatusBanner` | Inline state message for info, success, warning or error. | none yet |
| `BeamProgressCard` | OCR, export, backup or restore work status with retry when relevant. | none yet (`OcrStatusPill`, `BackupStatusRow` are feature-local) |
| `BeamEmptyState` | Calm empty/result/error state with one clear next action. | `EmptyStateBlock` with `EmptyStateTile` or `EmptyStateIllustration` (`list/components`, every document surface, 2026-12-26); error states have none |
| `BeamActionSheetItem` | The one action row of a bottom sheet (`arkusze-b`, 2026-12-26), including the destructive one: Detail's More and document info, folder options, the selection's More. The look is in Bottom Sheets, Dialogs And Full Screens. | same name |
| `BeamMenuRow` / `BeamDropdownMenu` | Consistent lightweight kebab, overflow and short action-menu rows, including destructive actions after a separator. | same names, plus `BeamMenuDivider` |
| `BeamDestructiveConfirmDialog` | Shared confirmation surface for irreversible local actions; use it for document, folder, reminder, signature, scan-discard and comparable deletion/forget flows. Adds to the shared frame a trash tile without a label of its own, an outlined Cancel, a filled `error` confirm and a scrolling message; the look is in Bottom Sheets, Dialogs And Full Screens. | same name |
| `BeamDialog` | Non-destructive decision or short input - consent, a name, a password, a choice from a list. Renders through the same `BeamDialogFrame` as the destructive dialog: title, optional message, content, a plain Cancel and a filled primary confirm; `icon` adds the tile above the title. An opt-in busy confirm (`BeamDialogAction.busy`, default off) is not clickable, keeps its fill and label colour and shows a spinner before the label; it is not the disabled look. The look is in Bottom Sheets, Dialogs And Full Screens. | same name |
| `BeamDialogTextField` | The one single-line text field of a dialog, of the new-folder sheet and of the editor's text panel (with the cursor, as a `TextFieldValue`): label above the box, error row and counter under it (`BeamDialogFieldStatus`), keyboard and password options and a placeholder (`BeamDialogFieldInput`). A raw `OutlinedTextField` in a dialog fails `SharedSurfaceOwnershipTest`. | same name |
| `BeamUnsavedChangesDialog` | Leaving would lose unsaved work: Save (filled primary), Keep editing (outlined; the dismiss, also Back and a tap outside) and Discard (danger pill), one under the other at full width, through the same `BeamDialogFrame`. Used by the fill-and-sign editor's exit. | same name |
| `BeamSnackbarHost` | The one snackbar appearance: Material's queue, duration, action and live region on `surfaceFloating` with a primary action under Quiet Professional (under Redesign B the four `snackbar-*` roles, `docs/design.md` -> Redesign B D4a), plus the swipe-to-dismiss Material does not provide. The caller keeps its own bottom reservation above sticky bars and docks. | same name |
| `SelectionTopAppBar` | Shared multi-select header for document surfaces; preserve the regular top-level header footprint so selection never shifts list content. | none shared: `HomeTopBar`, `DocumentsTopBar`, `SearchOverlaySelectionHeader` |
| `SignatureSourceOptions` | The signature sources of both sheets, Settings' and the editor's: equal tiles, or full-width rows when a label does not fit (`wypelnij-b-okna`, 2026-12-26). | same name |
| Feature-local bottom rail | Short, repeated document-workspace actions when one-handed access matters; keep 48dp+ touch targets, use equal footprints unless a workflow explicitly needs a dominant sticky CTA, and allow labels to wrap before truncating. | `DetailRailShell`, `DetailActionRail` |
| Shared document transform helper | Reusable PDF/image preview gestures for document workspaces and full previews: double-tap zoom, pinch zoom, bounded drag and reset-to-fit behavior. | `ZoomableDocumentTransformBox` (`:ui:document-contract`) |

Rules:

- Use product-named components, not vague wrappers.
- Repeated semantic components must keep one visual contract across screens. A
  saved PDF card on Home, Ulubione, Foldery or search should use the same base
  component, tonal recipe, radius and state behavior. If a true variant is
  needed, name it explicitly and document why.
- Shared components belong in `core/ui/components` only after the pattern is
  proven across features.
- Feature-only components should stay near the feature and be `internal` when
  practical.
- Do not extract during narrow cleanup unless extraction is the actual slice.
- Kebab, overflow and short dropdown menus should share `BeamDropdownMenu`,
  `BeamMenuRow` and `BeamMenuDivider` so shape, floating surface, row height,
  icon/text alignment and destructive styling stay consistent across Home,
  Foldery, Detail and PostScan.
- Document-workspace page indicators should be compact visual affordances, not
  navigation controls. Use `1 / N` visually, but provide localized accessibility
  labels such as `Page 1 of N`.
- Document preview gesture behavior should be shared where possible: double-tap
  toggles fit/2x, pinch is bounded, drag is active only while zoomed, and
  leaving zoom resets the preview to fit. Keep small preview cards as launchers
  when direct pinch would conflict with screen scrolling.

---

## Screen Layout Patterns

Start / Home:

- Compact scanner hub, not a file-manager landing page.
- Scan remains the dominant global action.
- Recent documents are primary content.
- Import stays secondary but discoverable.
- Empty state should guide directly to first scan without becoming a marketing
  page.
- Empty states share one block, `EmptyStateBlock` ("2026-12-26 empty states in
  Redesign B" at the top; supersedes `EmptyStateMotif`). No glow, badge or
  ambient animation. On Start the
  illustration is the first thing to go in a short window or at large text; the
  Scan and Import buttons must stay reachable, and the block scrolls rather than
  clipping text. A next-step hint that names a menu entry reads that entry's own
  string resource.
- The current production Home baseline from 2026-07-05 supersedes the carousel
  redesign experiment: Start uses a clean top surface, vertical recent-document
  list, flat/tonal app background and no global gradient or decorative card
  frames. Reminder widgets belong to Foldery, not Start.
- Start is not a full library, but saved-document cards keep the same management
  basics as the other list surfaces: tap opens, long-press enters multi-select
  and the three-dot menu owns per-document actions.
- The bottom nav has four labels: `Start`, `Dokumenty`, `Terminy` and `Opcje`
  (navigation v2 S3 and S4a, 2026-12-07; supersedes `Start`, `Foldery`,
  `Ulubione`, `Ustawienia` and Terminy as a full screen opened from the
  Foldery widget). Saved reminders add no clock badge to any bottom-nav item.
- Scan is a primary action, never a navigation tab. Since the 2026-09-24 fixed
  shell it is the shell Scaffold's floating action above the four labelled tabs
  (`ShellScanFloatingAction`); beside the page in a landscape phone it heads the
  navigation rail. Only `Start`, `Foldery`, `Ulubione` and `Ustawienia` receive
  selected destination/tab treatment.
- **Supersedes the earlier icon-only shell fallback.** Every one of the four
  destinations has a visible localized label in its normal layout.
  Slice 1a owns measured geometry and a responsive all-labelled fallback for
  narrow/large-text windows; it must not clip labels, shrink type or hide a
  destination. Keep the treatment calm and document-tool-like: no notch, heavy
  shadow, strong glow, pulse or oversized social-style raised center.
- `Skanuj` remains separate from destinations and selected-tab treatment; its
  touch target remains at least 48dp. Since 2026-09-21 it uses extended-FAB
  geometry: `BeamRadius.lg` corners and a light `BeamUi.fabElevation` shadow
  while enabled (flat when disabled), at the 48dp `bottomNavScanActionHeight`.
- `Skanuj` appears on every document tab (Start, Foldery, Ulubione and their
  nested lists) and not on Ustawienia or the first-start Home welcome; its slot
  stays reserved there (2026-09-21, see `BeamDocs_App_Flow.md`).
- Tapping `Skanuj` starts normal scan. Long-press opens an anchored
  import menu with `Importuj PDF`; it must not launch import directly. The same
  menu is opened by the custom accessibility action. The menu is transient UI
  state and closes on Back, outside tap, route change, scan/import start, shell
  hide or repeated long-press.
- The Scan action owns semantics once for the whole control. The scan icon is
  decorative (`contentDescription = null`), children are merged, the role is
  `Button`, and the accessible label should resolve to `Skanuj dokument,
  przycisk` with a custom accessibility action named `Importuj PDF`. Do not
  expose selected/tab semantics on the scan action.
- The selected bottom-nav destination uses Sage destination treatment. The
  Scan action owns the primary action treatment so selected tabs do not compete
  with Scan.
  The selected tab draws its outline glyph at a 2.0 stroke and an unselected tab at 1.8, on the bar
  and on the rail, for all four tabs (2026-12-10, S3-B2c); nothing is filled.
- Selection mode replaces the navigation layer in the same measured slot.
  Supersedes (2026-09-19, `docs/codex/SELECTION_ACTION_BAR_PLAN.md`) the
  2026-09-06 bar with a caption naming the mode, a tonal Sage container, a
  selection outline and a visible `Usuń`. The bar sits on
  `BeamSurface.surfaceFloating` in light mode (flat on the shell graphite in
  dark mode, 2026-09-30) with no selection fill, no selection outline and
  no caption; radius, spacing, icon, type and minimum-height tokens stay. It
  shows three equal labelled actions, `Udostępnij`, `Przenieś` and `Więcej`, in
  that order, none of them in the primary colour. `Przenieś` is a short visible
  label; its accessible name stays `Przenieś do folderu`. `Więcej` opens a
  `BeamBottomSheet` titled `Działania na zaznaczonych` that holds `Usuń`, the only
  place the error accent appears. Every action keeps its icon, its label and a
  48dp touch target. The selected count and the exit from selection stay in the
  top bar. Each action is one accessibility node with the Button role; its icon
  is decorative and its name may be longer than the visible label.
- The future bar is `Udostępnij`, `Połącz PDF`, `Więcej`, with `Przenieś do
  folderu` moving into the `Więcej` sheet. That change arrives only together
  with a working merge; never ship a placeholder or a disabled merge action.
- Bulk actions are always labelled. Three equal columns are used while the
  longest unbreakable word of every label fits its column, and the label wraps
  onto more lines when it needs to; otherwise the actions become full-width
  rows with the icon beside the text. Never shrink the type, ellipsize a label
  or fall back to icon-only actions. The bar may grow taller than the
  navigation layer, which is safe because both layers stay measured.
- PostScanReview Discard and Save keep one row of equal halves only while both
  measured labels fit their half on one line; otherwise they stack full width,
  Save above Discard, 12dp apart. The fit uses the shared
  `beamLabelledBarLayoutFor` rule (navigation shell, Detail dock), and Save is
  measured with its busy label so saving never flips the layout. The font-scale
  policy still stacks on its own. Decided 2026-09-13 after the slice 15 device
  run found "Dokument speichern" wrapping at 150% with unequal button heights.
  **Superseded 2026-12-12 (postscan-b P2; Rafael: „robimy według mockupu który
  stworzyliśmy, jeśli to zmienia stare reguły to je nadpisujemy”):** no equal
  halves any more. Discard keeps its own width and Save takes the rest of one
  row while the whole measured buttons fit (Save also with its busy label) and
  the font-scale policy does not force a stack; otherwise they stack full width,
  Save above Discard, 12dp apart. PostScan's own rule `postScanBarLayoutFor`
  replaces the call into `beamLabelledBarLayoutFor`, which stays for the
  navigation shell and the Detail dock (PostScanReview below).
- The signing bar's Cancel and Save share one row, split 1:2, only while each
  measured label (Save with its icon) fits its own share on one line; otherwise
  they stack full width, Save above Cancel. The label room comes from the shared
  `beamLabelAvailableWidth`, measured inside the host's margins, and the font-scale
  policy still stacks on its own. Stacked, a long label may wrap between words;
  it must never break inside one. Decided 2026-09-14 after the landscape Detail
  device run found "Abbrech/en" in the column beside the page.
- Both shell layers stay composed and measured, so entering or leaving
  selection can never move list content. The inactive layer takes neither touch
  nor accessibility focus.
- A selected saved-document row takes the soft `selectedContainerSoft` fill in
  the `documentCardRadius` shape rather than the full Sage container, which
  overwhelms the content; the check on the thumbnail's bottom-right corner
  carries the state. There is no selected border
  (`documentCardSelectedBorderWidth` was removed on 2026-09-24).
- Start, Foldery, Ulubione and Ustawienia share the same bottom-shell geometry
  when the shell is visible. Nested/task screens such as Detail, PDF Viewer,
  PostScanReview, signing, Settings subroutes, Paywall and App Lock hide the
  normal shell; selection mode swaps the tabs for its actions in the same slot
  and hides Scan. During scanner/import handoff the shell may remain visible,
  but Scan and Import are disabled.
- Scan supports a layered discovery model for secondary add-document
  actions: empty Start exposes `Importuj PDF` as a secondary action, populated
  Start exposes icon-only `Importuj PDF` beside Search in its header (empty
  Start shows neither Import nor Search in its header, 2026-09-25: there is
  nothing to search yet), contextual overflow may include `Importuj PDF` where a
  non-Home screen already has natural list actions, long-press/custom
  accessibility action opens the anchored menu, and a one-time coach mark after
  the first successful saved scan may teach the shortcut (not implemented). Settings/help may
  remain a fallback explanation, but Settings is not the primary import path.
- Keep the approved bottom-nav labels unless a localization/accessibility pass
  proves a specific label cannot fit at PL/DE 150-200% font scale.
- If the shell cannot fit labels at narrow widths or large font
  scales, use an explicitly approved responsive fallback such as icon-priority
  labels or controlled wrapping. Do not clip labels, overlap text, reduce touch
  targets below the contract or arbitrarily shrink typography.
- If a visible import affordance is needed outside the Scan long-press
  pattern, it must still read as adding/importing a PDF, not downloading or
  syncing, and it must be reconciled with the empty-state/overflow/coach-mark
  discoverability system.
- Use a sliders/tune icon for search filtering. Avoid funnel-like icons that
  read as an abstract inverted triangle at small mobile sizes.
- Search on Start is a header action in the redesign target. When search opens a
  full list/drill-down, that surface can use the shared subtle search field
  language with a minimum 52dp height that grows with font scale and 48dp
  utility targets.
- **2026-09-10, Slice 9:** every search surface (Start, Ulubione, Foldery and
  document-list search mode) renders the one field `TopLevelInlineSearchRow`,
  coloured by `BeamPalette.searchFieldColors()`. Its leading close arrow
  collapses the field and clears the query at once; the trailing clear button
  only empties the text and keeps the field open. *(Back part superseded
  2026-12-06 and 2026-12-17, Rafael, "Klawiatura wszędzie":)* system Back and
  ESC no longer release focus as a step of their own: with the keyboard up the
  first press hides it and the field keeps focus, a selection clears next, and
  the next press closes the search (`inlineSearchBackStep`); the IME does not
  always take the first Back, so the rule reads the keyboard itself. Owner and
  focus return: `BeamDocs_App_Flow.md` -> "Back, ESC and focus in Search".
- **2026-12-17, Search overlay in Redesign B (`szukaj-b-screen`, Rafael; supersedes
  the 52 dp hairline look above for B hosts):** under Redesign B the field is a
  pill of at least 60 dp on `surface`, outlined 1 dp `outline-strong` at rest and
  2 dp `focused-border` when focused (both 3:1), its text and placeholder in
  `search-field-text` (17 / 24 / 600), the back arrow 22 dp and the X in `text`
  ink; the clear X, 14 dp, sits in a visible
  28 dp `surface-variant` circle in both modes inside its 48 dp target. One
  owner: `beamSearchFieldStyle()` (`:core:ui`); Quiet Professional keeps the old
  look (`labelLarge` text, 20 dp X). The nested search bar shares the field.
  Results: count line (`labelLarge`, 14 / 20 / 600, `text-sub`, heading; 18 dp
  under the field, 20 dp in, 10 dp above the first card, as the board), B cards
  8 dp apart with the date after the page count (`4 str. · dzisiaj`; only such a
  dated meta line may wrap to two lines, an ordinary card keeps one); no-results block: its tile 118 dp under the field, a 72 dp `surface-variant` tile
  radius 22 with a 32 dp magnifier, the headline `search_empty_for_query`
  (`headlineLarge`, Bricolage 26 / 32 / 800, wraps), and in Dokumenty the `Utwórz folder „…”` button.
- Populated Start's header actions: left `Importuj PDF` using
  `BeamIcons.Import`, right Search using `BeamIcons.Search`, drawn on the header
  background through `TopActionPill` (no capsule; 24dp `textPrimary` icons, both
  2026-09-25). `BeamIcons.Import` is an arrow into a tray (2026-09-30, chosen
  from an A065 render); the page-with-arrow glyph read as Export. Use equal 48dp
  touch targets and no visible labels. The group should feel like a utility
  cluster, not a CTA.
- Saved-document rows sit on the page background (2026-09-24). Avoid decorative
  frames/borders on default rows; selected, focused, warning and destructive
  states may add structure when the state needs it.
- Start recent cards use the same saved-document card visual contract as
  Ulubione and Foldery/search lists. Do not tune color, border, radius or
  elevation from individual call sites for the same semantic PDF card.
- Populated Start recent lists should fill the available content height and
  end with `topLevelBottomShellListPadding`, so the last row clears Scan; the
  destination itself ends above the tabs (2026-09-24 fixed shell). Do not cap
  the list container so high that it stops well above the bottom shell when
  more documents are available.

Folders:

**2026-09-06 accepted Foldery polish (supersedes the conflicting visual rules
below and in `FOLDERS_REDESIGN_PLAN.md`; implemented):**
- Root title uses the existing localized Foldery destination label. Remove the
  redundant library title; the utility area exposes `+ New folder` with the
  existing create action and keeps active-filter reset available.
- **2026-12-07 S4a:** only the `Bez folderu` shortcut remains (the `Terminy`
  shortcut is removed); the rules below apply to it, and "two tiles" reads as
  one tile.
- The two conditional navigation shortcuts use borderless tonal tiles,
  `BeamRadius.lg` (16dp), existing visible counts (`BeamCountBadge` since
  2026-09-30) and neutral icons. No amber
  dot for the mere existence of reminders. Keep their existing visibility,
  order, destinations and hiding during search; no new overdue calculation.
  **Supersedes (2026-09-21) "borderless tonal":** each tile takes the group
  outline (`BeamSurface.groupBorder`, light mode only) and a horizontal
  gradient from a quiet tint behind the icon into `BeamSurface.groupContainer`
  at the trailing edge (mirrored in RTL). `Unsortiert` uses the blue-grey
  `secondaryCont`, `Fristen` the sage `primaryCont`; never amber, because the
  tile exists whenever reminders exist. Text stays dark and icons neutral. Only
  these two tiles get the gradient; folder groups stay flat.
- At font scale >= 1.5 shortcuts stack full-width; otherwise two share a row.
  Labels wrap and touch targets stay >= 48dp.
- Folder groups have tonal fill without a decorative outer border (superseded
  2026-09-14: see the group surface contrast supersedes entry); folder
  icons lose their frame. Separators are quiet inset hairlines. Selected,
  focused and pressed feedback remain intact.
- Show pinned/other group headings only when both groups exist in the current
  unfiltered root. A sole pinned group retains individual pin indicators.
- This slice runs independently on the existing shell and theme; it does not
  require the future global navigation or PDF redesign.


- Folders are a top-level organization surface, not a Home dashboard module.
- Folders root must not show a recent-scans carousel; recent documents belong
  on Home.
- The current production direction uses one final root layout: search, a
  conditional lightweight shortcut-chip row, utility row and full-width custom
  folder row cards. Folder rows are the primary visual anchor; every layer
  between search and folder rows must stay lighter than the list.
- Folder filtering and sorting is owned by the search-adjacent sliders/tune
  button, which opens the `Sort and filter` / `Sortuj i filtruj` bottom sheet.
  Do not reintroduce a separate sort dropdown in the utility row. The control
  is a header icon beside Search (no outline or capsule since 2026-09-25),
  hides during search mode and hides in the empty root state.
- The utility row shows the section title and create-folder affordance. Do not
  reintroduce a visible `View: List` status badge, root grid/list switch or
  second sort/filter chip there.
- Foldery no longer uses a large `Wymaga uwagi` / Action Center panel on the
  root. Use conditional shortcuts under search instead. Show `Bez folderu`
  only when at least one document is unassigned, and open the unassigned
  document list on tap. Show `Terminy` (`Przypomnienia` until 2026-12-07) only when saved due dates exist,
  and open the due dates list on tap. Do not show a row heading,
  date/deadline microcopy, or an `Ostatnie` chip; recent documents belong on
  Start. (The former "no counts" rule is superseded: the 2026-09-06 polish
  shows counts, as a `BeamCountBadge` since 2026-09-30.)
- Shortcuts are navigation shortcuts, not folder cards, inside 48dp touch
  targets. Neither is amber and neither carries a dot (2026-09-06 polish
  above). Localized shortcut labels may be shorter than the destination title
  when that improves fit, for example German `Unsortiert` and `Fristen`.
- Custom folder rows should stay minimal: muted folder icon container,
  user-provided name, calm document-count metadata, optional pinned indicator
  and stable trailing options area. Do not add synthetic subtitles for ordinary
  folders or restore count bubbles that compete with the row label. On the
  root, every folder uses only the document count as metadata, for example
  `2 dokumenty`; an empty folder shows `0 dokumentów` in the same style
  (2026-09-21, supersedes the short `Pusty` label). Do not show created/updated dates in ordinary root
  folder rows.
- When pinned folders exist, split the folder list into a small `Przypięte`
  section followed by the remaining folders. The section label provides the
  hierarchy; the pin mark can remain a supporting indicator but should not be
  the only way to understand why a folder is higher in the list.
- Folder icons must stay clearly visible for all custom folders. Avoid
  colorful user-folder identities for now. A populated folder may get slightly
  stronger presence through a very subtle cool blue-neutral shadow or hairline
  depth treatment, not through a saturated fill, icon recolor or Smart/PRO-style
  Steel status. Smart-created and manually created folders use the same row
  treatment.
- One folder symbol (2026-09-30, Rafael chose it from an A065 render): custom
  folder rows use `BeamIcons.Folder`, the same icon as the Foldery tab and the
  document cards; the custom folder-with-lines glyph is gone. Unsortiert keeps
  `BeamIcons.Archive` because it is not a folder.
- `Bez folderu` remains the existing unfiled filter/state. It should be exposed
  through the smart/quick organization layer, not as a heavy standalone root
  section unless a separate product decision changes the Foldery hierarchy.
- Folder Hub surfaces share one recipe: same radius family, tonal fill,
  `pressedSurface` feedback, `focusedBorder` focus structure and minimal
  pressed scale. Light mode uses subtle borders; dark mode relies on tonal
  contrast except for selected/focused states. Avoid glow, heavy shadows,
  aggressive color fills and separate one-off card state treatments inside
  Foldery.
- Custom folder row cards are the production Foldery library layout. Keep them
  full-width, stable-height and scannable. Do not reintroduce the two-column
  custom-folder grid without a separate product decision and responsive QA.
- Folder search on the root searches custom folders. Hide quick shortcuts while
  searching, and keep search no-results visually distinct from the empty
  custom-folder state.
- **Supersedes, 2026-12-17 (Rafael D3, szukaj-b P3):** folder rows have no
  swipe reveal and no selection. Search's folder rows open the folder on tap;
  the row's three dots are the only way to the folder options; a long press
  or a sideways drag on the row ends without a click (the hub tile's
  `noClickAfterLongPressOrDrag`, in the same Main pass placement after
  `clickable`), while
  a press on the three dots held past the long-press timeout still opens the
  options.
- **Folder hub tile grid (S3-B3b, 2026-12-10; sheet R8 b, Rafael D2/D5)
  supersedes, for the Redesign B `Foldery` hub,** the shortcut row, the
  `Przypięte` section, "Custom folder row cards are the production Foldery
  library layout ... do not reintroduce the two-column grid", "Avoid colorful
  user-folder identities" and the swipe reveal and selection on the root above.
  `BeamFolderRow` now describes the Search overlay's folder rows only (no
  swipe, no selection since 2026-12-17, Rafael D3). Grid: one lazy item per line, gap 10, the
  hub's page margin; 2 columns below 600 dp, 3 from 600 dp, 4 from 840 dp
  (`BeamUi.WidthClass` of the hub's width), from font scale 1.5: 1, 2, 2; tiles
  of one line share one height. Tile: min height 104 (never fixed), radius
  24, padding 12, fill = `BeamFolderTone.container`, no outline; squircle 36
  (`BeamFolderSquircle`, glyph 18) at the top; the name (`titleMedium`, two
  lines, ellipsis) and the count line (`labelMedium` 13 / 600,
  `folder_document_count`) as one block at the bottom, the count directly
  under the name, the free space between squircle and name, at least 12
  (`BeamUi.space12`, sheet R8 b's spacer; also between the `Nowy folder` icon
  and its label); a one-line tile is padding + squircle + 12 + name + count +
  padding (or 104 if more), a two-line tile one name line more. Pinned: `BeamIcons.Pin` 14 dp before the count. Options:
  `BeamIcons.MoreVertical` in tone content inside a 48 dp target at the top
  end. Tone and glyph come only from `folderVisualsOf`. `Bez folderu`: neutral
  pair, archive glyph, no options, no pin. `Nowy folder`: no fill, 1.5 dp
  dashed outline (10 on / 7 off) in `textSub`, `BeamIcons.Add` 24 dp top
  start, label `titleMedium` in `textSub` at the bottom. Created from Search:
  2 dp `primary` outline for 1.2 s. Loading: four static tiles of the same
  shape filled with `surface-low` (dark 1.18:1, light 1.10:1 on the page;
  Start's skeleton keeps `ListSkeletonBlock`). Active show filter: one
  full-width status line above the grid (`caption`, `textSub`, tap resets).
  Accessibility: a tile is one button node reading name, count and, when
  pinned, `folder_pinned`; it carries a custom action `cd_folder_options`; the
  visible options button is a node of its own with the same label. Gestures
  (app rule, stated for the hub): three dots = the actions of one item; long
  press = multi-select only where bulk actions exist, so the hub tile has no
  long press and no swipe; Search's folder rows follow the same rule since
  2026-12-17 (Rafael D3, supersedes the P7 exception). A long hold or a
  sideways drag on a tile, `Bez folderu` and `Nowy folder` included, ends
  without a click (`noClickAfterLongPressOrDrag`, one placement for tile and
  row: Main pass, after `clickable`), while a press on a tile's three dots held
  past the long-press timeout still opens its options (defect fix, 2026-12-17,
  Rafael "Napraw kafle w tym PR"). Radius 24, squircle 36, glyph 18, pin
  14 and the dash have no `docs/design.md` token (local constants in
  `FolderHubTile.kt`; difference list of S3-B3b).
- **Folder interior (S3-B3c, 2026-12-10; sheet R2 a, Rafael D6/D7, Q-c1, P8,
  P12, P13)** applies to the lists `isScopedToOneFolder` names (folder
  drill-down, nested `Bez folderu`, the `Pokaż` unfiled list); nested
  `Wszystkie` / `Ostatnie` keep the Material bar. Sizes without an older
  token live in `BeamFolderInterior` (`core/ui/.../theme/BeamFolderInterior.kt`:
  hero radius 32, vertical padding 18, squircle 64, glyph 32; sort pill radius
  22, min height 44, chevron 14); the round buttons use `BeamRootControls`.
  - Interior bar (`FolderInteriorTopBar.kt`): round Back at the start, round
    Search and the round overflow at the end, each a `TopActionPill`
    (`BeamRootControls.roundButtonSize` on `surface`, icon `iconPrimary`), as
    the Dokumenty root header. A folder list whose folder total is 0 has no
    Search button (Rafael 2026-12-11, Q2 a; the overflow is already absent
    there), so its bar holds Back only, at the same height and place. No title while the hero is on screen; the
    folder name in one line (`titleLarge`) while it is off screen
    (`DocumentsScreenState.folderHeroOffScreenPage`, one field, written by
    the list). Selection: count and Close; Search and the overflow keep their
    place but cannot be reached and are hidden from accessibility. The
    overflow holds `DocumentsOverflowMenu`'s two items only (`Importuj PDF`,
    `Sortuj`), never a folder option.
  - Hero (`FolderInteriorHero.kt`, first list item): page margin 16, radius 32,
    fill `BeamFolderTone.container`, padding 20 horizontal / 18 vertical;
    `BeamFolderSquircle` 64 with a 32 dp glyph from `folderVisualsOf`; 16 dp
    gap; name `displayMedium` in tone content, at most three lines with an
    ellipsis, the full name in semantics; count `labelLarge` in tone content,
    4 dp under the name, `folder_document_count` of the folder's own total. No
    pin mark. The sheet's 36 / 38 name is a board literal; the token
    `displayMedium` (34 / 40) wins.
  - Hero name role (Rafael 2026-12-10, "Popraw w tym PR"): the name is drawn
    in the largest of `displayMedium` (34 / 40), `displaySmall` (30 / 36),
    `headlineLarge` (26 / 32), `headlineMedium` (24 / 30), `headlineSmall`
    (22 / 28) and `titleLarge` (19 / 24) - existing roles as they are, no new
    token - in which every whitespace-separated word of the name fits on one
    line of the name column (`FolderHeroName.kt`; the rule itself is
    `wholeWordRoleIndex` in `core:ui` `WholeWordFit.kt` since 2026-12-22,
    measured against the column's width; one text node). A name
    whose words fit keeps `displayMedium`. A line break inside a word is
    allowed only when a word does not fit even in `titleLarge`. Three lines
    and the ellipsis stay. Measured: the 32-character name at 360 dp and font
    scale 2.0 gets `headlineMedium` on API 34 and on API 33.
  - Heading (second list item): `documents_header` in `titleLarge` and the
    outline sort pill: at least 44 dp high inside a target of at least 48 dp
    (it grows when its label wraps, never an ellipsis), radius 22, 1 dp
    `outline`, label `labelLarge` = the current sort label, `BeamIcons.ChevronDown`
    14 dp. When heading and pill do not fit one line the pill goes under the
    heading. Pill and overflow item open the one sort dialog.
  - Empty folder (`FolderInteriorEmpty.kt`): the hero with `0 dokumentów`, the
    shared empty state (2026-12-26: folder tile, title `empty_folder_title`,
    body `empty_folder_body`) and a tonal pill (`primaryCont` / `onPrimaryCont`)
    with `empty_folder_view_all_documents`. On a nested list the pill and the
    text links are not drawn (Rafael 2026-12-11, Q1 a): tile and words
    only; Back leaves. Contract: App Flow "Folder interior (S3-B3c)" item 6.
  - Inline Search hides hero and heading (P12); leaving it returns the list to
    the card, offset, hero and heading it showed before Search (slice C7,
    Rafael 2026-12-10; contract 7 of "Folder interior (S3-B3c)" in
    `BeamDocs_App_Flow.md`).
  - (observed) At 360 dp and font scale 2.0 a long first word of a folder name
    can break inside the word in the hero (`Dokument` / `y`); three lines and
    the ellipsis hold (difference list of S3-B3c, follow-up).
- Keep the same global bottom shell on Folders, including the floating Scan
  action when the shell is visible. The Foldery item is selected; Scan remains
  an action, not a tab. Folders should be judged screen-to-screen against Start
  and should feel calmer than Start by avoiding extra local scan affordances.
- Foldery root, custom folder document lists and `Bez folderu` / unfiled lists
  should follow the same populated-list height contract as Start: the content
  area reaches close to the bottom shell, while the final scrollable item
  remains protected by internal shell/inset padding.
- Use the existing folder model and system-folder concepts such as `Unfiled`;
  do not imply a separate hierarchy or cloud-like workspace.

Ulubione:

- Ulubione is a saved-document management surface, not a marketing or dashboard
  page.
- It inherits the dense document-list behavior from Foldery/search drill-downs:
  search, multi-select, document opening and bulk action ergonomics should feel
  familiar.
- Favorite state is a local document flag. The UI must not imply a separate
  file copy, cloud collection, folder change, OCR change or signature change.
- Favorite is toggled from the document menu and the Detail overflow
  (`Dodaj do ulubionych` / `Usuń z ulubionych`); a row shows the state only as
  the bare star mark at the end of its folder line (2026-10-01), which is not a
  control. A future star control needs a 48dp tap target, and its states need
  structure or content descriptions, not colour alone.
- Home, Ulubione and Foldery/search saved-document cards share the same
  selection/menu split: long-press enters multi-select, while the three-dot menu
  opens single-document actions.
- Saved PDF rows keep structural metadata in the row: folder, page count and
  status marks. The thumbnail carries only the failed-OCR marker in its top-left
  corner and the multi-select check in its bottom-right corner. **2026-12-08, Rafael: list cards and rows show the OCR status only when OCR failed, as a 14 dp neutral marker on the thumbnail; running OCR is not shown on lists; Podgląd shows every state. Supersedes the 24 dp OCR corner badge.** The favorite is a star at the end of the folder line
  and the deadline a bare mark in the status region (both 2026-10-01, entries
  at the top). Each marker has an icon plus a content description, so no state
  is colour-only. History: the 2026-08-10 badge decision moved reminder,
  favorite and signed states off the thumbnail, where they overlapped the
  selection check (the `hasSignature` dot on `BeamThumbnail` was removed); the
  2026-09-15 card columns briefly made the favorite a thumbnail badge and the
  statuses chips; 2026-09-30/10-01 replaced both; the signed-copy status was
  retired on 2026-10-19.
- **Superseded for Redesign B (2026-12-08 entry at the top): the menu is no longer centred on the thumbnail, the star
  stands at the row end and the thumbnail is the 48x58 tray.**
- **Two columns (2026-09-15 card columns, `PDF_CARD_COLUMNS_AND_SHELL_FADE_PLAN.md`
  stage 1):** the thumbnail, and one text column holding the name (2 lines, 3
  from 130 % - **supersedes 2026-09-17** the 150 % threshold, because a 320 dp
  phone at 130 % cut most real names after two - and 4 at 200 %, then an
  ellipsis), the folder + page line `space4` under it and the status region
  `space8` under that. Nothing but the thumbnail sits under the thumbnail, and
  `documentCardStarPlacement` is gone. The 48 dp menu slot is centred on the
  thumbnail (`documentCardMenuTopInset`), not on the row, so it stays on one
  line down the list when a row grows. Status marks have no border, shadow or
  button role.
- The document card has three named presentation variants: `Standard` (Home,
  Dokumenty, search), `RemindersList` (the Terminy tab) and, since 2026-12-09,
  `FolderScoped` (a list scoped to one folder, below). `FavoritesList`
  (Ulubione, which omitted the favorite marker) was removed with the Ważne tab
  in S4a, 2026-12-07. A difference between surfaces
  MUST be a property of `DocumentCardPresentation`, never an extra parameter
  passed beside it, and a new member requires an entry here. Without that rule
  the enum becomes a bag of per-screen exceptions.
  What a surface looks like by design (row or card) is not a presentation member: it is theme-owned
  (`BeamDocumentRowStyle`, 2026-12-08) and is never decided at a call site.
- **2026-12-09 (S3-B3a1):** a third member, `FolderScoped`, is `Standard` with
  `showsFolder = false`: a card-style card on a list scoped to one folder (a
  folder drill-down, the unfiled list: the nested `Bez folderu` route and the
  unfiled list reached through the Move snackbar's `Pokaż` after a move to no
  folder, which sets `FolderFilter.Unfiled` outside the nested route)
  draws no folder badge, because every card would repeat the same name; its
  page count stands alone. `showsFolder` is a property of the presentation, and
  one function decides the member from the kind of list, never from the
  documents: `documentCardPresentationForList` (`DocumentCardBinding.kt`),
  called by `DocumentsList`; Start passes `Standard`. The `Bez folderu` chip of
  `Wszystkie` filters the whole library and keeps the badge. The row style
  (Quiet Professional) does not read `showsFolder`: its folder label is the
  same on every surface.
- A presentation also carries its menu scope. The card's full menu is not a
  property of the card but of its host: signing, moving to a folder, sharing and
  deleting resolve on `DocumentsRoute`, together with the dialogs, the folder
  sheet and the platform share plumbing. `RemindersList` therefore narrows the
  menu to the two due-date actions, and disables long-press selection, because
  the due-date screen hosts neither the other actions nor the selection chrome. A
  menu entry that renders and does nothing is worse than an absent one - before
  putting a shared card on a new surface, check which of its actions that route
  can actually carry out.
- The due-date screen renders document cards, not a bespoke row. Its group header
  carries the status (`Overdue` / `Upcoming` / `Later`) and the card's deadline
  mark carries the compact date; neither is repeated in the row. The one
  exception is the shared card's own overdue mark, which names the state in words on every
  surface (see the saved-reminder marker below). The card shows the
  document's current name rather than the reminder title, which is only a
  snapshot of that name taken when the due date was saved.
- Folder metadata and page count should remain functionally distinct at a
  glance: the folder is a neutral icon and name, the page count follows as text.
  They share one line while they fit; otherwise the count moves under the folder,
  which may take two lines. Unfiled uses the same neutral treatment. This is
  the row (Quiet Professional). **2026-12-09 (S3-B3a1):** the Redesign B card
  shows the folder as a badge in the folder's tone (unfiled: the neutral pair)
  with no icon, one line with an ellipsis, then the page count after 8 dp with
  no separator dot; the count moves under the badge when both do not fit. The
  card's tray is filled with the same tone. Values and invariants:
  `docs/design.md` -> Redesign B -> "Folder appearance".
- **2026-09-15 supersedes the card date line:** a saved PDF card shows neither
  the date added nor the document date. The date added is the list heading and
  both dates stay in the document information sheet.
- The saved-reminder marker means a saved document deadline/reminder, not OCR
  processing, recency or a generic time state. It is a bell with
  `badgeDeadlineContent` (2026-10-01 bare marks), which since 2026-09-15 maps to
  the muted amber warning family; do not use Sage/primary, premium or
  decorative clock coloring for this marker.
  The overdue variant keeps `overdueContent` and adds the
  state in words: `Po terminie · 31.08`, with the state and the full date in its
  content description. Neither half may be lost to an ellipsis - when the pair
  does not fit on one line the date moves under the state, measured the way the
  card's folder/page-count line is. A future or today's due date is never
  shown as overdue. **Supersedes, 2026-09-30 (Rafael, from an A065 render):**
  today and tomorrow read as words (`Heute`, `Morgen`), like Start's reminder
  bar; later dates keep the compact date alone. Both read
  `reminderDueWording`, and the mark's content description keeps the full date.

PostScanReview:

- Preview-first check/decide/save screen.
- Save document is the only sticky primary CTA.
- Quick actions should be visible or discoverable without competing with Save.
- OCR status must never block preview, share, print, discard or save.
- The review sheet is the only place to confirm, edit or reject a Smart name or
  choose an optional folder. At 150% and 200% font scale its actions wrap or
  stack; no label may be clipped.
- **Supersedes, 2026-12-12 (postscan-b P2 `postscan-b-screen`, boards
  `B-PostScan` / `B-PostScan-F1-Ciemny`; Rafael: „robimy według mockupu który
  stworzyliśmy, jeśli to zmienia stare reguły to je nadpisujemy”)** these lines
  of the 2026-09-25 entry below: "Current BeamDocs colours, type, components and
  tokens stay", the row/stack rule `beamLabelledBarLayoutFor`, and the name field
  "label above, `BeamRadius.lg`". The review, the recovery screen and the review
  handoff curtain render Redesign B (`BeamScreen.PostScan` through
  `PostScanTheme`; `docs/design.md` -> Screen registry and "PostScan review").
  The preview: entry "Preview" below (P3 `postscan-b-preview`).
  - Header: Back is a 48dp round `TopActionPill` button on `surface` (22dp
    arrow, `cd_back_button`), then the title in `headlineLarge` (26 / 32 / 800),
    which may take two lines and is never ellipsized. Title by source through
    one selector, `postScanTitleRes` (`PostScanReviewChrome.kt`): scan
    `post_scan_review_scan_title` (`Sprawdź skan`), import
    `post_scan_review_short_title` (`Sprawdź dokument`); an unknown source (the
    live review before its document loads, a recovery screen whose session is
    missing, a curtain without a preparing source) the neutral
    `post_scan_review_short_title`. This is the exception to the subpage
    `titleLarge` header rule above.
  - Name field: one card, radius 24 (`BeamReviewShapes.card`), fill `surface`,
    the label `post_scan_name_label` (`Nazwa`) inside in `BeamType.fieldLabel`
    (13 / 18 / 700) `primary-label`, the value in `titleLarge`; at rest a 2dp
    `focused-border` outline; focused a 3dp outline plus a 2dp outer ring in
    `focused-border` at 40% alpha, so focus differs in width and outline, not
    in colour alone. No pencil. A trailing slot, 48x48dp, sits inside the card
    at its end at all times (the card's end padding is 4dp beside it), so the
    name never rewraps when the slot's glyph appears or goes. In it, Clear
    (`postscan-name-clear`, 2026-12-14): `BeamIcons.Close` 20dp in `text-sub`,
    fading in and out over `BeamMotion.fast()`, shown whenever the name is not
    empty and the field is enabled (not only while editing). A tap empties the
    name through the field's own edit callback, then focuses the field and
    opens the keyboard; it saves, applies and decides nothing (on the review a
    blank name shows the in-field error and disables Save, as after deleting
    by hand). It is its own Button node labelled `post_scan_name_clear`; the
    field keeps its own label. During its exit fade it has no action. The Smart
    sheet uses the same field, Clear included: Clear empties only the sheet's
    input, is gone while the sheet analyses, and there is no field on a
    folder-only sheet. The handoff curtain draws the glyph when its name is not
    empty, with no node and no action, and the slot eats the tap.
  - Folder card: radius 24, `surface`, a 44dp folder squircle in the folder's
    tone with its 22dp glyph (`folderVisualsOf`), the label `Folder` in
    `labelMedium` `text-sub`, the value in `titleMedium` (`Bez folderu` in
    `primary-label`) and an 18dp chevron; one click target. No folder and a
    folder id that does not resolve both show `Bez folderu` with the neutral
    pair and the archive glyph; the handoff curtain shows that placeholder.
  - Smart card: content, keys, copy and behaviour unchanged (scope R2); radius
    24 and the B roles `surface`, `smartCont`, `smart`.
  - Gaps: preview to form 16dp, between cards 8dp, screen sides 16dp.
  - Action bar (`PostScanSaveBarFrame`, the same frame for the live review and
    the curtain): band `background` under a 1px `divider` line, padding 14dp
    above and 20dp below (replaces 12 + 24), sides the screen padding, the
    system navigation inset below it. Exception, two-pane low window only (see
    the low-window rule below): no divider line, the buttons sit on the page
    background as on board `B-PostScan-Niskie-B` (Rafael 2026-12-13: „Bez
    linii”); the single column keeps the line. Discard: outlined pill, min height 60, its
    own width, trash icon, `titleSmall`, ink and icon `error`, 1dp
    `outline-strong` border (the board's border is under 3:1). Save: filled
    `primary` pill, min height 60, the rest of the row, check icon,
    `BeamType.primaryActionLabel` (Bricolage 18 / 24 / 800). One row, 10dp
    apart, while the whole measured buttons fit (label, icon, padding; Save also
    with its busy label) and the font-scale policy (`BeamUi.adaptivePolicyFor`)
    does not force a stack; otherwise full width, Save above Discard, 12dp
    apart. Owner `postScanBarLayoutFor` (`SaveActions.kt`); Detail keeps
    `beamLabelledBarLayoutFor`.
  - Hosted surfaces: folder picker and Smart sheet on the shared sheet
    container (`surface-high` until `arkusze-b`, 2026-12-26), discard
    and create-folder dialogs in the shared dialog frame (its
    container since `okna-b-usun`, 2026-12-25: white in light, `surface-raised`
    in dark; before it `surface-raised` in both); the Smart sheet's `Odrzuć sugestię`
    and the recovery screen's Discard in `primary-label`; the Smart sheet's
    `Zamknij` in `text-sub`. Discard keeps `BeamDestructiveConfirmDialog` and
    its callbacks on both surfaces.
  - Preview (postscan-b P3 `postscan-b-preview`, 2026-12-12; supersedes for
    PostScan the shared frame of Document Detail and the counter bullet of the
    2026-09-25 entry below): `PostScanPreviewSurface` picks
    `PdfWorkspaceAppearance.PostScanBoard` (`:ui:pdf-viewer`), so the live
    review and the curtain's still draw the same container. Container: radius
    36 (`previewContainer`, `BeamPreviewContainerRadius`), `surface-low` in both
    themes; the page inset 24dp at the sides and top and 62dp at the bottom
    (12dp gap + the 36dp pill + its 14dp to the edge, the same for every page
    count), clear of the arc, and tray height and render width follow the inset
    page (`PdfWorkspaceTrayHeightTest`). The page is rounded at 12dp
    (`BeamRadius.md`: paper, shadow and clip; the bitmap is still fitted whole,
    only the four corner arcs are clipped), lies on `document-paper`
    (`BeamDocumentPaper`; white in light, `#EEF1F8` in dark, the rendered page
    multiplied by it) and casts an 8dp (`BeamElevation.modal`) shadow drawn
    outside its clip. These three refine the square, `surface` page of the
    Document Detail frame for PostScan only (Rafael 2026-12-12 after the board
    side-by-side: „popraw”; the board wins as above). Peek (R6): the next page
    beside the one in view, 12dp apart, at 0.9 of the page's size and centred on
    it vertically, at 75% alpha and rotated 3°,
    drawn from the slot the session already holds - blank paper until that page
    has rendered, never a render request, no accessibility node, no retry, no
    touch; it fades out over the first half of a swipe. The last page and the
    curtain's still (paging off) have none. Counter (B3): a pill at the bottom
    centre, wholly below the page, 12dp under its bottom edge and 14dp above the
    container's edge, 36dp high (below the page, not over its edge as the board
    draws it: Rafael 2026-12-12, „ta pigułka powinna być poniżej obrazu, widzę na
    screenie jeszcze trochę wolnego miejsca”), `bottom-nav-container`
    with the short `1 / N` in `bottom-nav-selected-content` (`labelMedium`,
    bold); for 2-6 pages a dot per page before the text (selected 18 x 6dp
    `bottom-nav-selected-container`, others 6dp `bottom-nav-content`), from 7
    pages the text only; one page shows no pill and the page node carries the
    description. TalkBack hears one sentence, `pdf_viewer_page_indicator_a11y`,
    for every counter; the dots and the visible text are hidden from it. The
    preview's invariants stay: no crop, the 220ms resize hold, page index and
    bitmap cache identity, manual zoom not reset, the curtain's single frozen
    still with its page index and full count. Tests:
    `PdfWorkspacePostScanPreviewInstrumentedTest`,
    `PdfWorkspacePostScanFrameInstrumentedTest`, `PdfViewerBoardPageCounterTest`,
    `ScanFlowCoversBInstrumentedTest` (handover, P3-AC4).
  - Tests: `PostScanReviewBInstrumentedTest`, `PostScanSaveBarBInstrumentedTest`,
    `PostScanSurfacesBInstrumentedTest`, `SaveActionsLayoutTest`,
    `ScanFlowCoversBInstrumentedTest`, `PostScanReviewLayoutMatrixInstrumentedTest`,
    `PostScanTitleResTest`, `PostScanStringsInstrumentedTest`.
- **Supersedes, 2026-09-25 (PostScan intuitive review; implemented, device QA
  2026-09-25)** the compact Smart-name banner that replaced the name/folder
  rows: plan `docs/codex/POSTSCAN_INTUITIVE_REVIEW_PLAN.md`,
  slices 1-4. Current BeamDocs colours, type, components and tokens stay; the
  change is layout behaviour (colours, type and tokens superseded 2026-12-12
  above).
  - Order: preview, then the values Save commits (name, folder), then the
    optional Smart card, then the import note. The values are never hidden or
    replaced by a proposal.
  - The Save/Discard actions own their own layout slot at the bottom; content
    ends above them with no double bottom padding. Their height is measured,
    not estimated, and the same measurement positions the snackbar. The
    row/stack rule stays `beamLabelledBarLayoutFor` and is not copied
    (superseded 2026-12-12: PostScan's own `postScanBarLayoutFor`, above).
  - Preview height limit: `A` is the height above the actions, `F` the measured
    form with its spacing (independent of the animated preview height). Limit =
    `clamp(A - F, BeamUi.Preview.postScanHeight, max(postScanHeight, 70% A))`.
    When the minimum preview plus the form exceeds `A`, everything above the
    actions scrolls; text and touch targets never shrink. The tray still hugs
    the page aspect, so a landscape page leaves no forced empty band. Height
    follows the form's content only; there is no scroll-driven collapse.
  - Low window (postscan-b P4 `postscan-b-lowwindow`, board `B-PostScan-Niskie-B`;
    Rafael 2026-12-12 „B: podgląd obok” and „robimy według mockupu który
    stworzyliśmy, jeśli to zmienia stare reguły to je nadpisujemy”): when the
    window - the configuration's screen size, as Detail's dock and the shell's
    rail read it (on API 35+ it includes the system bars; the keyboard is
    ignored) - is at least 600 dp wide and under 480 dp tall
    (`isWideCompactHeightWindow`, the rule of Detail's dock and the shell's rail)
    and the form keeps at least 96 dp under the header after
    the action bar measured at the form pane's width, the review shows two panes
    (`postScanReviewLayoutModeFor`). The header spans the width; the preview pane
    takes 46 % of it (at least 280 dp) and the full height under the header, its
    limit is the pane height (no clamp, no form-driven resize); the form pane
    scrolls on its own; Save/Discard sit at the bottom of the form pane with the
    row/stack rule at that pane's width and no divider line above them („Bez
    linii”, 2026-12-13), the snackbar above them. Sides and the
    pane gap are 16 dp. The mode does not change while the keyboard is up; a
    rotation or window resize applies it at once; draft, page and the single
    preview session are kept. The handoff curtain takes the same mode and
    geometry. Supersedes, for two-pane windows only, „When the minimum preview
    plus the form exceeds `A`, everything above the actions scrolls” above;
    every other window keeps the single column and the clamp rule. Tests:
    `PostScanReviewLayoutModeTest`, `PostScanReviewLowWindowInstrumentedTest`,
    `PostScanReviewTwoPaneInstrumentedTest`.
  - The page is always whole in fit mode: no crop, stretch or clipped corners.
    It scales proportionally, stays centred and keeps the full width.
  - A limit change animates over 220 ms with `BeamMotion.easingStandard`, no
    spring. The first layout appears at its final height. The top edge stays
    put; the bottom edge moves and the form follows. Viewer identity, page and
    bitmap cache survive; no reopen and no per-frame render. Manual zoom is not
    reset.
  - The change is deferred while the name has focus, the keyboard is open, the
    PDF is being touched, an overlay is open or the form is scrolled past its
    start; only the latest target is applied afterwards. Orientation or window
    size changes and disabled system animations apply the height instantly.
  - The Smart card shows `Proponowana nazwa` (up to two lines) and, when
    present, `Proponowany folder`, with one `Sprawdź` action opening the review
    sheet. (Corrected 2026-12-12 to the app's copy, observed: the keys
    `smart_row_suggested_name` / `smart_row_suggested_folder` have read
    `Proponowana` / `Proponowany` since the 2026-08-22 baseline; the earlier
    `Sugerowana` / `Sugerowany` came from the plan. No product change.)
    The whole card is one touch target and one accessibility node with the
    Button role; its description carries the full values. At large font scale
    the action moves under the content and is never ellipsized. Analysis and
    privacy-withheld states keep their existing message and never show empty
    proposal fields.
  - The review sheet is one scrolling area (header, name field, folder options,
    actions); the folder list is no longer a separate nested scroll. Actions:
    filled `Zastosuj`, outlined `Odrzuć sugestię`, neutral text `Zamknij` with
    the note that closing keeps the suggestion for later. Actions are at least
    48dp, grow with text and are never ellipsized. The sheet stays on the
    shared `BeamBottomSheet` surface.
  - The screen and sheet share one local name field: label above, `BeamRadius.lg`,
    existing colours, border and type, multi-line; IME Done only closes the
    keyboard. (Look superseded 2026-12-12: label inside, radius 24, above; one
    shared field, multi-line and IME Done unchanged.)
  - The PostScan page counter reads `1 / N` with the full TalkBack description,
    as an opt-in of the shared viewer; Detail keeps its current counter
    (Detail's look superseded 2026-12-16 by `podglad-b-page` P5: the dark
    pill on the page, Document Detail entry).
    (Place and look superseded 2026-12-12 by postscan-b P3: the board's pill at
    the bottom centre with dots, below the page, entry above -> Preview; the
    same TalkBack description.)

Document Detail:

- **Supersedes, 2026-12-15 (podglad-b P2 `podglad-b-screen`, boards `B-Podglad` /
  `B-Podglad-F1-Ciemny` / `B-OCR-Stany`; Rafael 2026-12-12 for PostScan, extended
  to Podgląd by R1 on 2026-12-14 („a, as default”): „robimy według mockupu który stworzyliśmy, jeśli to zmienia stare reguły to je nadpisujemy”)**
  the look clauses named below. Detail (with its hosted Fill-and-sign editor)
  renders Redesign B (`BeamScreen.Detail`; `docs/design.md` -> Screen registry);
  the background is `surface-low` (dark `surface`).
  - Top bar (supersedes the look of the 2026-09-25 "Back and the name only"
    clause below, which otherwise stands): Back is a 48dp round `TopActionPill`
    button on `surface` (22dp arrow; `cd_back_button`, in Original
    `detail_action_back_to_current`), then the name left-aligned in B
    `titleLarge`, one line, `MiddleEllipsis`, still the rename entry (#422)
    with a target of at least 48 x 48dp for a one-letter name. Supersedes the
    centred `titleSmall` title. No `⋮`.
  - Favourite star (**supersedes, 2026-12-16, `podglad-b-favourite` P3**, the
    "Back and the name only" clause below; Rafael 2026-12-12, extended to Podgląd by R1 2026-12-14: „robimy według mockupu który stworzyliśmy, jeśli to zmienia stare reguły to je nadpisujemy”; no board shows the star, built from scope row 7 as approved („a, as default”, 2026-12-14; build „buduj”, 2026-12-16)): a 48dp round button on
    `surface` at the end of the bar, named `favorites` ("Ważne" / "Wichtig"),
    a toggle with an on/off state. On: `FavoriteFilled` in `favoriteStarFill`
    inside the star outline in `text` (the outline holds 3:1 on `surface` in
    light and dark; the fill alone does not in light); off: the outline in
    `text`. Only in loaded reading Detail (not while opening, in the Original,
    in the editor or for a document that failed to open); the scaffold shield
    blocks it while covered or deleting. A saved toggle says
    `favorite_marked_message` / `favorite_unmarked_message` ("Oznaczono jako
    ważny" / "Usunięto z ważnych"), the list says the same words; a failure
    keeps `error_save_changes_failed`. The star is the favourite's only entry
    (since 2026-12-16, `podglad-b-more` P4, which removed the interim More
    row). Detail's `ShowMessage`
    snackbars run outside the event collector, so Back while one is visible
    leaves at once (F30).
  - Dock (supersedes the 2026-10-10 docked bottom-bar entry at the top and the
    "docked bottom-bar surface" / "no emphasised action" lines below): the
    reading dock, the opening placeholder's dock and the Original dock are one
    floating capsule (`DetailDockCapsule`) on the shell tab pill's surface
    `Modifier.beamTabPillSurface(shape)` (`bottom-nav-container`, lifted),
    12dp from the sides, 20dp above the navigation-bar inset, 8dp inside, at
    least 80dp high, radius 40dp on one row and 28dp on two (geometry is
    Detail's own). The screen's `surface-low` shows around and below it
    through the inset; in dark the system contrast scrim stays off. Items are
    transparent pills, ink light `selection-bar-content`, dark
    `bottom-nav-content`; `Udostępnij` is the one emphasised action (light
    `primary` / `on-primary`, dark `bottom-nav-selected-container` / its
    content); disabled items at 0.38. Order stays `Udostępnij`, `Wypełnij`,
    `Termin`, `Więcej`. The editor's tool bar is the same
    capsule since 2026-12-26 (supersedes "keeps the docked band"; wypelnij-b A,
    top entry).
  - OCR row (supersedes the look of the OCR action pill below; copy, the
    two-line reserve and the tap behaviour stand): a full-width row 16dp from
    the sides, at least 60dp high, fully rounded, `surface`, lifted like the
    pill; a 44dp state circle (ready and running `primary-container`, failed
    `error-container`, no text / none `surface-variant`, each with its content
    colour), the label in B `titleSmall` with the word count quieter in
    `text-sub`, and a chevron. The reserve is `detailOcrDockSlotHeight`, at
    least 60dp.
  - Page, counter and page error (**supersedes, 2026-12-16, `podglad-b-page`
    P5**, the "Detail keeps this frame" sentence of the 2026-09-25 PDF frame
    entry below and the "Detail keeps its current counter" line of PostScan;
    boards `B-Podglad`, `B-Podglad-F1-Ciemny`, `B-Przegladarka-Blad`; Rafael
    2026-12-12, extended to Podgląd by R1 2026-12-14: „robimy według mockupu który stworzyliśmy, jeśli to zmienia stare reguły to je nadpisujemy”;
    D4, D5 and D9 approved „a, as default”, 2026-12-14; build „Buduj P5”,
    2026-12-16):
    - Page: reading Detail, its Original and the opening placeholder pick
      `PdfWorkspaceAppearance.DetailBoard`, the board's paper frame shared with
      PostScan (`isBoardFrame` in `PdfWorkspaceAppearance.kt`): the page 10dp
      inside its tray (B-Podglad: a 352dp page in the 412dp frame), rounded
      **and clipped** at 12dp with the board's shadow, on `document-paper`
      with its tone in dark. The tray has no visible container: it is
      transparent, so the page lies straight on Detail's own background in
      both themes, and the page-tall tray sits at the top of the preview
      budget, so the page starts 10dp under the top bar and the free height
      goes below it, above the OCR row (`pdfWorkspaceTrayColor`,
      `trayAlignment`; Rafael 2026-12-16 after the board side-by-side: „Tak,
      popraw 1 i 2”). PostScan keeps its `surface-low` container and both
      other appearances stay centred. The bitmap is
      fitted whole; only the four corner arcs are cut (the same exception to
      "the document itself is never clipped" as PostScan, Rafael 2026-12-12
      „popraw”, D9). No next-page peek (D4). The render request asks for the
      inset page's width; the opening placeholder (`PdfWorkspaceOpeningPage`)
      has the loaded page's bounds. The Fill and Sign editor lies in the
      same frame since 2026-12-26 (supersedes "keeps the Standard tray";
      wypelnij-b A, top entry; `detailPreviewAppearance`).
    - Counter: the top-right pill sits 12dp inside the page's top-right
      corner, dark in both themes: light `inverse-surface` with
      `inverse-on-surface` (17.5:1), dark `bottom-nav-container` with
      `on-surface` (15.0:1), bold `labelMedium`, no hairline. It reads
      "1 z 4" and speaks "Strona 1 z 4", follows a swipe, and one page keeps
      its "1 z 1" pill. A session error shows no counter.
    - Page error: a failed page and a failed session in reading Detail show
      the board's slot instead of `PdfViewerErrorCard`: the page window in
      `surface` with a 1dp dashed `outline-strong` outline (the board's
      `#C3CCE0` is 1.6:1; `outline-strong` is 3.9:1 light, 3.75:1 dark), a
      64dp `error-container` square (radius 20) with the document icon, the
      typed message in bold `bodyLarge`, and for a failed page only the tonal
      `retry` button (`primary-container`, 52dp, fully rounded). Retry asks
      for that page once; a failure again keeps the slot with Retry. PostScan
      keeps `PdfViewerErrorCard`.
  - OCR text sheet (**supersedes, 2026-12-16, `podglad-b-ocr-sheet` P6**, the
    look of the OCR panel clauses below: "compact bottom action toolbar",
    "avoid nested card chrome around the recognized text"; board
    `B-OCR-Tekst`, panel texts `B-OCR-Stany`; Rafael 2026-12-12, extended to
    Podgląd by R1 2026-12-14: „robimy według mockupu który stworzyliśmy, jeśli
    to zmienia stare reguły to je nadpisujemy”; build „Buduj P6”,
    2026-12-16): the panel keeps its container, anchors (Half / Expanded),
    drag, Back order, preparation and Copy/Share rule; only the look changes.
    Top corners B `sheet` (24dp; the board's 32 loses to the token), light
    `surface` (no tonal tint) / dark `surface-raised` with its hairline (no scrim: deferred in
    Redesign B, and the hairline parts the white sheet from the white page),
    the sheet handle's look (`outline-strong`, 42x4dp, 3.9:1 light, 3.5:1
    dark), no dividers. Header 24dp from the sides: "Rozpoznany tekst" in B
    `headlineMedium` (Bricolage 24/800, up to two lines at large font) with
    the word count in `labelLarge` `text-sub` baseline-aligned at the end
    (8.8:1 light, 7.3:1 dark); a non-ready state keeps its status pill and
    status line. The text well 16dp from the sides: `background` role (the
    board's `#F2F5FC`), radius 20, no outline, 16/18dp padding, `bodyMedium`
    15sp at 1.6 line height in `on-surface` (16.5:1 light, 16.1:1 dark);
    detected entities in `primary-container` with `on-primary-container`,
    bold (9.7:1 light, 9.3:1 dark; the board's 4dp highlight radius is not
    drawn: a text span has no corner). Copy all and Share text are two equal
    cells 8dp apart, at least 60dp tall, radius 20, no fill, the 24dp icon above a
    bold `labelLarge` label (up to three lines) in `primary-label` (6.7:1 light, 8.3:1 dark),
    12dp under the well, 24dp above the sheet's bottom and its navigation
    bar inset. Both are enabled only for a non-blank prepared text, as before
    (`DetailOcrSheetBInstrumentedTest`).
- PDF preview is the dominant object.
- **Supersedes, 2026-09-25 (PDF preview polish):** the shared PDF frame, owned by
  `PdfWorkspaceMetrics` in `:ui:pdf-viewer` and used by Detail, its opening
  placeholder and post-scan alike, is one narrow frame: the tray sits 4dp
  (`BeamUi.space4`) around the page, the page is square-cornered and draws the
  bitmap to its edge (no inner 4dp inset, no second white frame), and only the
  tray is rounded, at `BeamRadius.md`. The tray clips, so its radius stays small
  enough that its arc passes outside the square page corner
  (`PdfWorkspaceTrayHeightTest`); the document itself is never clipped. Colours,
  page proportions, centring, zoom, scroll and the page counter are unchanged.
  **Superseded for PostScan only, 2026-12-12 (postscan-b P3 `postscan-b-preview`;
  the board wins, Rafael „robimy według mockupu który stworzyliśmy, jeśli to zmienia stare reguły to je nadpisujemy”):**
  the PostScan preview picks `PdfWorkspaceAppearance.PostScanBoard`, the
  board's container (PostScanReview -> Preview), and there the page is rounded
  at 12dp and lies on `document-paper` (Rafael 2026-12-12 after the board
  side-by-side: „popraw”). Detail, its opening placeholder
  and the full-screen viewer keep this frame (`PdfWorkspaceAppearance.Standard`,
  the default; `PdfWorkspaceTrayGeometryInstrumentedTest`). (Superseded for
  reading Detail, its Original and its opening placeholder 2026-12-16 by
  `podglad-b-page` P5: `PdfWorkspaceAppearance.DetailBoard`, Document Detail
  Redesign B entry above; the editor since 2026-12-26
  (wypelnij-b A); the full-screen viewer keeps Standard.)
- **Supersedes, 2026-09-25:** (look superseded 2026-12-15, Redesign B entry
  above; "name only" superseded 2026-12-16 by the favourite star, same entry)
  the Detail top bar holds Back and the name only
  (its signed-copy marker was retired on 2026-10-19, R4g2); the rail's
  `Więcej` is the single entry to the
  overflow sheet. There is no top-bar `⋮` and no top-bar Share. Since
  2026-12-14 (`detail-title-rename`) the name of a loaded document is also
  the rename entry: it opens the same rename dialog as the overflow row, looks
  unchanged (no pencil), is a Button for TalkBack with the click label
  `Rename`, and has no click action in Original mode, while loading, while
  editing, or when the chrome is hidden.
- Smart suggestions are one review entry (its look: the 2026-10-09 card at the
  top). Every presentation variant,
  including folder-only, opens the same review sheet rather than applying a
  name or folder directly from the banner.
- The final preview-first Detail target uses one screen and a persistent
  in-layout OCR panel owned by `DocumentViewer`, not a full-screen OCR dialog
  or a separate conditionally-created sheet.
  The top app bar title is the recognized document name, constrained to one
  line with ellipsis; when no recognized/stored name is available, fall back to
  `Scan yyyy-MM-dd`.
- The implemented Detail target is preview first: app-bar title ellipsis,
  floating page indicator, one explicit OCR action row under the preview and the
  docked action bar (2026-10-10 entry at the top).
  Static folder/type/OCR metadata no longer belongs on the main Detail surface;
  find a secondary information surface before reintroducing it.
- The current Detail direction uses a low-chrome workspace: app bar title,
  centered rendered PDF page, compact page indicator at the preview top-right
  and a clear OCR action directly below the preview. Avoid extra chrome that
  competes with the preview.
- The saved-document workspace should minimize empty chrome around the rendered
  page; center the page in a large usable frame and keep pinch/double-tap zoom
  available through the shared transform helper.
- Detail in a compact-height window (below `BeamUi.compactHeightBreakpoint`,
  at least `BeamUi.mediumWidthBreakpoint` wide) moves its dock into a column
  beside the page. The column starts at `BeamUi.sidePanePreferredWidth`, grows
  with the text scale, widens further to the first width where the rail's own
  fit rule holds one row, and never takes more than half the window; it keeps its
  width while signing and scrolls when the dock is taller than the window, so
  the page never resizes and no action is pushed out of reach or squeezed. A
  column that overflows opens scrolled to its end, so the rail (or the signing
  bar's buttons) stays whole and the OCR row above is what scrolls away. The
  rail measures its labels against the column, not the window. Beside the page
  the signing bar keeps its own height: the dock-height reserve exists only to
  hold the stacked page's size. `detailWorkspaceLayoutFor` is
  the only owner of this decision; the opening placeholder, the snackbar and the
  OCR panel read it. Portrait and wider-than-tall windows keep the stacked layout.
- List-to-Detail motion (2026-10-09, Rafael, supersedes the 2026-10-08
  crossfade after a 60 fps Luma recording): a shared horizontal axis.
  The list slips `DocumentDetailShift` (40 dp) to the left and fades out while
  Detail comes the same distance from the right and fades in; Back runs the
  axis the other way. Opening: 180 ms, `easingStandard`, both sides. Back:
  220 ms, `easingAccelerate`, both sides - rebuilding Start can hold the first
  ~100 ms of Back, and a fast-starting curve was nearly over by then and read
  as a cut (measured 2026-10-09). No zoom. The tabs and Scan are part of the list for this motion: same curve,
  same distance, the selected tab kept while they leave, and on Back drawn with
  the returning list before they take touch. Back onto a list is not
  previewed; it runs on release. Reduced motion makes everything instant.
  A page waiting for its render keeps one thumbnail placeholder from Empty to
  Loading, so the page never fades towards an empty sheet while Detail opens.
- Superseded List-to-Detail motions, for history: 2026-09-21 one horizontal
  slide of Detail over a still list (it had superseded a shared-element
  thumbnail rule); 2026-10-08 a fade with Detail settling from a 1.04 zoom.
  Both are replaced by the 2026-10-09 axis above.
- Main actions read as one equal row in the dock: `Udostępnij`, `Wypełnij`
  (the Fill and sign editor, #199), `Termin` (was `Przypomnij` until 2026-12-07) and `Więcej`, with stable
  48dp+ touch targets, equal footprints and large-font reflow to two rows of two
  before truncation (2026-10-10 entry at the top).
- Due-date visual states are: no due date = neutral bell and `Termin`;
  scheduled = neutral rail action with a compact muted Brass bell/dot/badge and the
  date in accessibility/detail copy; overdue = compact attention marker using
  reminder/overdue tokens. Do not use a large Sage selected container for
  `Termin` unless the user is actually selecting a due-date-editing mode.
  Today is not overdue; yesterday is overdue, based on the local device date or
  an injected test date.
- The Detail dock and page indicator share the dark depth model: workspace
  canvas, the docked bottom-bar surface and page indicator. Dock actions have
  equal footprints on `actionDefaultContainer` and no emphasised action
  (2026-10-10). (Superseded 2026-12-15: floating capsule, `Udostępnij`
  emphasised; Redesign B entry above.)
- The legacy `do podpisu` state is not surfaced as a badge, quick filter,
  Foldery widget item or Detail status. Users sign through the explicit action:
  `Wypełnij` in the Detail dock (Fill and sign editor) or `Podpisz` in the card
  menu.
- OCR should be compact, honest and resilient. OCR in Detail is a document
  layer opened from an explicit action row under the preview, not a passive
  status chip and not a dock action. Use action copy such as
  `Pokaż tekst · 481 słów` (2026-09-25, supersedes `Pokaż rozpoznany tekst`; DE
  `Text anzeigen · 481 Wörter`, EN `Show text · 481 words`) with a
  chevron/expand affordance: `ocr_text_show` plus the `ocr_word_count` plural,
  and TalkBack announces the same string. Only a ready OCR result says `Pokaż
  tekst`; pending, failed and no-text keep their own status message. The action
  has no outline, only its tonal fill (look superseded 2026-12-15 by the B
  OCR row, entry above), a 48dp+ touch target, and wraps to a
  second line (a no-break space keeps `·` on the first) rather than cutting the
  action or the count. The Detail metrics reserve a two-line action
  (`detailOcrDockSlotHeight`, at least 56dp; 60dp since 2026-12-15) for the live dock, the opening
  placeholder, the snackbar and the signing reserve alike, and the dock sits
  8dp (`DetailOcrDockToRailGap`) above the rail. The rail is the docked
  bottom bar (2026-10-10, see top): no cast shadow in either theme.
  (Superseded 2026-12-15: the floating capsule, entry above.) The
  preview remains visible while the OCR panel is open, and raw OCR text should
  not be permanent main-screen content.
- When the OCR panel is open, hide the preview OCR action and reduce preview
  inner chrome so the PDF context aligns visually with the recognized-text
  panel. Do not distort the PDF aspect ratio to fill width.
- The OCR panel has one physical container with `Collapsed`, `Half` and
  `Expanded` positions. It keeps a visible drag handle/top edge, top corners in
  the sheet-radius family, a stable header with title and word/status summary,
  a scrollable/selectable recognized-text surface and a compact bottom action
  toolbar. It moves by offset over the PDF workspace; it must not animate PDF
  height, workspace padding or `Scaffold` insets.
- With OCR open, the document preview should stay contextual rather than
  dominant; keep it under roughly half of the first viewport and let the PDF
  image use the available width inside that shorter frame.
- The OCR panel content should prioritize the recognized text surface. Keep
  copy/share as a compact bottom toolbar, with `Kopiuj` and `Udostępnij` using
  stable 48dp+ targets, instead of a top action row that competes with the text.
  There is no manual OCR rerun action (Project Memory, 2026-09-13).
- OCR states share the same panel container: pending/processing show clear
  local-processing copy/progress, ready prioritizes selectable text and word
  count, and no-text/failed explain the result without offering a manual rerun.
  The panel should avoid nested card chrome around the recognized text.
  (Look of the toolbar and the text surface superseded 2026-12-16 by
  `podglad-b-ocr-sheet` P6, OCR text sheet in the Redesign B entry above.)
- Back behavior is part of the Detail design contract: first Back collapses an
  open OCR panel, second Back returns to the originating list. Predictive Back
  may drive the panel visually, but a cancelled gesture must not leave Detail
  or park the panel between anchors.
- Document metadata such as folder, detected type, OCR status and file details
  should move to a secondary information surface such as overflow-owned
  document information. Do not add a static metadata card/strip back to the
  main Detail screen without a new layout decision.
- Overflow (`DetailOverflowSheet`) owns the remaining actions in four groups
  split by a divider, without headers or a second level: Rename (first since
  2026-12-14) and Move to folder; Print, Open externally and Show original
  (after Fill and sign); Document information and forgetting a learned issuer
  correction (when one is learned); Delete in the error role. Rows are
  `BeamActionSheetItem` (at least 56dp, since `arkusze-b`, 2026-12-26), and the
  sheet scrolls when a large font no longer fits it. **Supersedes, 2026-12-16 (`podglad-b-more` P4;
  Rafael 2026-12-12 „robimy według mockupu który stworzyliśmy, jeśli to zmienia stare reguły to je nadpisujemy”, extended to Podgląd by R1 2026-12-14 („a, as default”, D6 and D10); build „Buduj”, 2026-12-16)** the earlier flat order and the P3 interim: the favourite row is gone
  (the top-bar star is the only entry) and the document type is a row of
  Document information ("Typ dokumentu", the picker's own label, "other" for a
  missing or unrecognised value) with the action "Zmień typ dokumentu", a
  56dp row that closes the sheet and opens the existing picker. Board
  `B-Akcje` gives the row look only; its order, heart "Dodaj do ulubionych"
  and "Zmień typ" row lose to these later decisions. Do
  not expose A4 copy from Detail unless a later product/surface decision
  reintroduces it explicitly.
- Destructive actions stay separated and require explicit confirmation.

Settings:

- Compact grouped menu.
- The root Settings screen is a calm grouped-card menu without visible external
  section headers: Free users may see one Pro card, followed by Documents,
  Privacy & Security, Data & Backup, Appearance and About BeamDocs. Group cards
  use the shared `BeamSurface` group surface and `BeamRadius.lg` with no resting
  shadow: white with a hairline `borderSoft` outline in light mode, tonal
  `surfaceLow` without an outline in dark mode (supersedes the outline-free
  light groups, 2026-09-14).
- **Supersedes, 2026-09-10 (Design Consistency Slice 13):** Settings row icons
  are plain 24dp icons in a 36dp slot, not a 42dp container; dividers align
  after that slot. The app version is secondary information: a caption under the
  trust footer, not a row in About BeamDocs.
- **2026-12-19 (Options in B, P1; Rafael: „Najpierw popraw opis”):** a
  description on the Settings screens (a `GroupedSettingsRow` subtitle, the Pro
  card body, the signature card body and note) is never cut: it has no line
  limit, wraps and the row or card grows with it. Titles, values and button
  labels keep their limits unless the 360 dp / 200 % matrix (Polish and German)
  shows them cut. Test: `SettingsBInstrumentedTest.ac5*` (nothing cut in that
  matrix under Redesign B, absolute, not compared with the old theme).
- **2026-12-20 (Options in B, P2; Rafael 2026-12-19 D1 „Zatwierdzam”, 2026-12-20
  „Buduj P2”):** the Opcje root is built as its board. Supersedes the root
  bullet above (no external headers, group order with its own Data & Backup
  card, `BeamRadius.lg`), the 2026-09-10 row icon bullet below and, for
  Settings, the 2026-09-10 / 09-14 group contract entries (36dp plain icon
  slot, `BeamRadius.lg`, inner dividers). Order: Pro card (Free only,
  today's card) -> Documents (smart naming with its mode as the trailing
  value, signature) -> Privacy & Security (App Lock, screenshots, privacy
  protection, Data & Backup as its fourth row) -> Appearance (theme,
  language) -> About (privacy policy, rating, each with a leading icon and
  the external icon) -> trust footer (shield, `labelLarge` `textSub`) and
  version caption -> debug QA group (no heading). Each group has its heading
  outside the card (`BeamType.sectionHeader`, `text`, a heading node, never
  cut; keys `settings_documents_section`, `settings_privacy_security_section`,
  `appearance`, `about`). The card keeps the `BeamSurface` group fill and
  outline (light hairline only) with the theme's `extraLarge` corner (28dp
  under Redesign B) and 6dp vertical padding; root rows draw no divider.
  `GroupedSettingsRow`, the one row of every caller: minimum 64dp at 1x
  (`settingsGroupedRowMinHeight`; large text keeps 88dp), leading icon
  `iconPrimary` in a 44dp disc of `BeamSurface.groupInset`
  (`settingsRowIconDisc`; icon on disc 15:1 light, 14.7:1 dark; disc on card
  1.2:1 light, 1.08:1 dark), title `titleMedium` (16/700, up to three
  lines), description `labelMedium` Medium `textSub` (never cut, 2026-12-19
  entry stays), value `labelLarge` `textSub`, chevron / external icon
  `textSub`. Every Settings switch is the shared `BeamSwitch` (`:core:ui`,
  `docs/design.md` -> Opcje root); on a row with a switch at the end only
  the switch owns the touch (D14, unchanged). Tests:
  `SettingsSwitchOwnershipTest` (JVM), `GroupedSettingsRowInstrumentedTest`
  and the P2 root tests.
- **2026-12-21 (Options in B, M1; Rafael 2026-12-19 D11, D12; form (a)
  2026-12-21 „(a) przełącznik”, layout „Buduj tak”):** the theme is chosen
  on its row; supersedes the theme row with a trailing value and its bottom
  sheet „Wybierz motyw” with miniatures (sheet, `themeSheetVisible`, the
  `settingsThemePreview*` tokens and `choose_theme` removed). The "Motyw" row
  of Appearance is a column, not a clickable row: first the title line of a
  grouped row (the 44dp `groupInset` icon disc and the title, same paddings;
  the icon goes from font scale 1.7 by the row's rule, `groupedRowShowsIcon`),
  then the three modes „Systemowy / Jasny / Ciemny” across the card's
  content width, no value text, no chevron. Form: the shared
  `BeamSegmentedSwitch` (`:core:ui`, `docs/design.md` -> Opcje root) with
  proportional segments (each label's single-line width in the wider of the
  two label styles plus the segment padding) on the `BeamSurface.groupTrack`
  track; when one label does not fit its segment on one line
  (`beamSegmentLabelsFit`, measured text widths, not a font-scale or locale
  threshold) three full-width radio rows (Material `RadioButton` mark, label
  `bodyLarge` wrapping by whole words, each a 48dp `Role.RadioButton`
  target). The visible title is hidden from accessibility and the group
  (`selectableGroup`) carries the name "Motyw" once; each option is a
  `Role.RadioButton` with `selected`, named by its label; the selected
  segment differs by its raised pill and heavier label, the selected radio
  row by its mark. One tap calls `onThemeChanged` with that mode; the
  control is stateless (`themeMode`). Known and accepted: in dark the
  selected pill is only faintly lighter than the track. Tests:
  `BeamSegmentLabelsFitTest`, `ThemeChoiceStringContractTest`,
  `ThemeSheetRemovalGuardTest` (JVM) and the M1 instrumented tests.
- **2026-12-20 (Options in B, B1; Rafael 2026-12-19 D3, D4):** the backup
  screen is built as its board with the B1 words. Supersedes the backup screen
  card order (two sections on the canvas, the Google Drive note below both)
  and the folder row as a plain row with a text action. Each section is a
  `SettingsSectionCard`. Card 1: title (`BeamType.sectionHeader`, `text`) with
  the `Zalecane` badge (`primaryCont` / `onPrimaryCont`,
  `BeamRadius.compactAction`), description, an inner panel
  (the page role `MaterialTheme.colorScheme.background`, `BeamRadius.xl`)
  holding the save folder row (the shared `GroupedSettingsRow` with the folder
  icon and a tonal `primaryCont` action at the end that owns the tap; it moves
  under the name when it does not fit beside it with the name on one line and
  the longest word of the folder line whole, measured in the shown language and
  font scale, or when the text is 130 % or larger; Rafael 2026-12-20 point 6),
  the Google Drive note directly under it
  (`textMuted`), a hairline and the last-backup row; then the filled create and
  the tonal restore button (at least `buttonHeight`, labels up to three lines).
  Card 2: label, disclosure title with its chevron on a
  `settingsDisclosureDisc` round `groupInset` disc (decoration; the whole title
  row stays the toggle), description, then the status or the controls. The
  automatic-save switch row's text and divider sit on the card's text column;
  the switch sits at the row end where the labels keep their longest word
  whole, under them otherwise and at 130 % or larger, and the labels stay
  tappable (Rafael 2026-12-20 point 5). Its buttons stay outlined, the outline
  `outlineStrong` (3:1 on the card in both modes; point 7). On the panel the row's icon disc has the card fill
  (`groupContainer`). Test: `SettingsBInstrumentedTest#ac4BackupPanelTone`,
  `BackupScreenB1InstrumentedTest` (`ac1FolderActionBesideOrUnderAt100`,
  `b3SwitchBesideAt100UnderAtLargeText`, `b3OutlinedButtonOutline`). **Terms table, a rule for every locale:** the screen, its entry
  and the `.bdbak` file are "the backup" (PL "kopia zapasowa", EN / DE
  "Backup"); the readable PDFs are "PDF files in folder"; the shared folder is
  the "save folder"; bringing PDFs back is an import. A PDF-file text never
  uses the locale's backup or restore word (two pointers away from the backup
  excepted: `backup_pdf_copies_desc`, `restore_auto_no_manifest`), a status
  value never repeats its row title, and exactly one action on the screen
  restores. Test: `BackupSettingsCopyContractTest` (8-locale terms table).
- Settings subpages (Privacy, Data & Backup, Signature) share one top bar: back
  arrow and title on the screen canvas, owned by `BeamSubpageTopBar` in
  `core:ui` (was `SettingsSubpageTopBar` until 2026-09-21).
- **2026-12-22 (Options in B, P3; Rafael 2026-12-19 „Zatwierdzam”, 2026-12-22
  „Buduj P3”):** the subpage bar, the privacy screen and the signature screen
  are built as their boards. Look only: texts, routes, sources, saving and
  deleting are unchanged. Supersedes the bar's Material look and `titleLarge`
  title, the privacy screen's plain heading and flat rows, and the signature
  screen's outlined `BeamRadius.md` buttons, their 420dp stacking rule and the
  source sheet's full-width rows as the normal form. Sizes: `BeamSubpage`.
  - Bar: pinned, at least 56dp, a round 48dp back target without a fill
    around a 22dp arrow, and the title, a heading that wraps with no line
    limit and no ellipsis; the
    back target stays centred on it. Title role (2026-12-22, Options in B, P3;
    Rafael: „Jak nazwa folderu”): the folder name's rule (`wholeWordRoleIndex`)
    over `headlineLarge` (26/32), `headlineMedium` (24/30), `headlineSmall`
    (22/28), `titleLarge` (19/24): the largest in which every word fits on one
    line of the title column; only a word too wide even for `titleLarge` may
    break.
  - Privacy: a hero card (`privacyHero*` roles: navy in light, a tonal
    container in dark; the light body has the light `primaryCont` value) with
    the shield tile, title and sentence, then one group
    card with three `GroupedSettingsRow` facts. Only Back is clickable.
  - Signature, saved: the preview (at least 150dp, `BeamRadius.xl`, `outline`
    hairline) keeps light paper in both modes because the ink is dark, and a
    tap on it still asks to replace. Under it a 24dp check in a 40dp `primaryCont`
    disc with the status, 4dp further in than the card padding, then tonal
    „Zastąp” (`settingsTonalButtonColors`, the
    backup screen's tonal) and „Usuń podpis” outlined 1.5dp in the error role,
    which only opens the confirmation. The "Lokalnie i prywatnie" card follows
    after 12dp.
  - Signature, empty: the pen in the shared 44dp row disc, the description
    (never cut) and a filled „Dodaj” at the row end.
  - Source sheet: „Rysuj / Skanuj / Zdjęcie” as three equal tiles (at least
    112dp, radius 24, page fill, `outline` hairline, icon in a 48dp
    `primaryCont` disc), each one `Role.Button` named by its label. The sheet
    opens fully (no half-open stop) and its content scrolls when large text
    makes it taller than the window.
  - What stands side by side is measured in the shown language and font scale,
    never read from a locale or scale (`SignatureFitRules.kt`): the two buttons
    while both labels fit on one line, else stacked at full width; „Dodaj”
    beside the text while the text keeps to two lines there with every word
    whole, else under it at full width; the tiles while every label fits its
    tile on one line, else three
    full-width rows.
  Tests: `SignatureFitRulesTest` (JVM),
  `SignatureSettingsBehaviourPinInstrumentedTest` (behaviour, pinned before
  the change).
- A Settings disclosure (the welcome feature list, the backup PDF copies) uses
  `SettingsDisclosureToggle`: a button role, an expanded/collapsed state
  description, a 48dp target and the chevron. The caller draws the label at its
  own heading level. A collapsed disclosure must still show anything the user
  has to act on or know is running; it never hides enabled automation or a
  failure behind an innocent heading, and state it reports never expands it by
  itself (Design Consistency Slice 19).
- Document-specific tools open sub-screens instead of overloading the main
  Settings page.
- Privacy/security and backup controls should use plain language and avoid
  implying BeamDocs cloud.
- Keep the global bottom shell treatment consistent on Settings: Opcje is
  selected, Scan is hidden there with its slot reserved (2026-09-21), and
  Settings should not add extra local scan/import affordances.

---

## Bottom Sheets, Dialogs And Full Screens

Use the lightest pattern that fits the decision.

| Pattern | Use when | Avoid when |
| --- | --- | --- |
| Inline hint | The user can continue and only needs guidance. | The action is blocked or destructive. |
| Banner/status card | A recoverable state affects a section or screen. | It requires immediate confirmation. |
| Snackbar | A short result or undo fits the moment. | The message contains critical detail. |
| Bottom sheet | The user chooses from a short set of actions, usually 6-8 or fewer. | The task requires deep editing, long forms or nested decisions. |
| Dialog | A blocking, destructive, permission, billing or data-loss decision needs confirmation. | It is just informational or recoverable inline. |
| Full screen | The task is complex, multi-step, text-heavy or needs stable navigation/back behavior. | A simple action list would be enough. |

Rules:

- Every sheet needs a clear title, short context and obvious dismissal.
- Do not put too many levels inside a sheet.
- Destructive actions should not sit next to safe actions without visual and
  semantic separation.
- Sort/filter sheets must use controls that match the data model: sorting is
  one-of-many and uses radio buttons in both selected and unselected states;
  filters can be combined and use checkboxes. A selected row may use a subtle
  selected container, but the control glyph must not change from radio to
  checkmark.
- Dialog copy must be privacy-safe and must not expose raw paths, URIs,
  exception messages or OCR text.
- **Supersedes, 2026-09-10 (Design Consistency Slice 14):** no dialog uses
  Material's default `AlertDialog`. Every dialog renders through
  `BeamDialogFrame` on `surfaceFloating`: `titleMedium` title, `textSub`
  message, Cancel in `textSub`, and a confirm that is plain primary text for an
  ordinary choice or a tinted danger pill for an irreversible one. The frame
  owns the button row, which wraps rather than squeezing at large font scale.
  Back and a tap outside still dismiss unless the caller guards its lambda. The
  date/time pickers keep their own density-scaled container.
- **Dialogs in Redesign B, 2026-12-25 (`okna-b-usun`, board B-Usun):**
  supersedes the container, title and irreversible confirm of the 2026-09-10
  entry above; ownership, dismissal and the wrapping button row stay.
  Values: `BeamDialogTokens`.
  - Every window on `BeamDialogFrame`: `surface` without an outline in light,
    `surface-raised` with the `border-soft` hairline in dark; radius 28, 24dp
    from the screen's sides, padding 26 / 24 / 20 (top / sides / bottom), 12dp
    between blocks and 20dp above the buttons. Title `headlineMedium`
    (Bricolage 24 / 30 / 800); it steps down to `headlineSmall` (22),
    `titleLarge` (19) and, since `okna-b-pola`, `titleMedium` (16) only when one
    of its words would break (`wholeWordRoleIndex`). Message `bodyMedium` in `text-sub`.
  - `BeamDestructiveConfirmDialog`: a 52dp tile (corner 18, `error-container`,
    the 26dp `BeamIcons.Delete` in `error`) 16dp above the title, start
    aligned. Cancel is a pill with a 2dp outline and an `on-surface` label; the
    outline is `outline` in light and `outline-strong` in dark, where `outline`
    is too faint. The confirm is a pill filled with `error`, label `on-error`.
    Both are at least 52dp high, labels `titleSmall`, 10dp apart, end aligned,
    Cancel first. The message and any supporting text scroll together, so a
    long text at 200% is never cut; the frame itself never scrolls.
  - Accepted differences from the board (Rafael, 2026-12-25): radius 28, not
    32; Cancel's outline from the roles above; label weight 700, not 800, on
    the confirm; the system dimming behind the window; the app's own trash
    icon; the tile also on the discard and forget questions.
  - The three buttons of `BeamUnsavedChangesDialog` (`wypelnij-b-okna`,
    2026-12-26, supersedes Keep editing in `text-sub` and Save as a plain primary
    label): Save is the neutral dialog's filled confirm, Keep editing a pill with
    a 1.5dp `outline-strong` outline and an `on-surface` label, Discard the tonal
    danger pill. At least 52dp high, labels `titleSmall`.
- **Neutral dialogs in Redesign B, 2026-12-25 (`okna-b-pola`, boards
  B-Backup-Haslo, -Haslo-Trwa and -Przywroc):** supersedes the buttons of
  `BeamDialog` in the 2026-09-10 entry (Cancel in `text-sub`, a plain primary
  confirm). Values: `BeamDialogTokens`.
  - Cancel is plain text in `primary-label`; the confirm is a pill filled with
    `primary`, label `on-primary`, at least 52dp high with 24dp side padding.
    Labels `titleSmall`. A disabled confirm has the delete dialog's disabled
    look. A busy one keeps its fill and shows a spinner before the label.
  - Only the two backup password dialogs have a tile above the title: a 48dp
    circle in `primary-container` with a 22dp icon, without a label of its own.
    The part above the title does not scroll, so the tile is left out while the
    dialog has less than 620dp inside its padding, times the text size: with
    the keyboard open, at 200% text and in a short window.
  - Every field in a dialog is `BeamDialogTextField`: the label above the box
    (`labelLarge`, `text-sub`), the box at least 56dp high, radius 16, on the
    dialog's own container. Outline 1.5dp `outline-strong` at rest, 2dp
    `focused-border` when focused, 2dp `error` when wrong (the label turns
    `error` too); disabled is `background` with a `border-soft` line. Under it
    an error with the 16dp Info icon (`labelMedium`, `error`), which wraps, and
    an optional counter at the end. The label is announced once, with the field.
  - An open keyboard shortens a neutral dialog instead of covering it: the
    title and both buttons stay above the keyboard and the dialog's own content
    scrolls.
  - Accepted differences from the boards (Rafael, 2026-12-25): no tile in the
    five dialogs without a board; the focus look from the components board;
    `outline-strong` instead of the board's grey; margin 24, title and label
    size as in the delete dialog. The restore tile keeps the app's own
    `BeamIcons.Restore`; the board draws a circular arrow.
- **Sheets in Redesign B, 2026-12-26 (`arkusze-b`, boards B-Akcje, B-Przenies
  and B-Przypomnienie):** supersedes the `surface-high` container of every
  sheet and the menu row in a sheet. Look only: rows, order, callbacks, texts
  and Back are as before. Values: `BeamSheetTokens`.
  - Every `BeamBottomSheet` has the dialogs' container
    (`BeamDialogTokens.container`, the one owner): `surface` in light,
    `surface-raised` in dark. Corner 24 and the 42x4 `outline-strong` handle
    stay (P6, 2026-12-16), not the board's 32 and 36x4 grey.
  - An action in a sheet is `BeamActionSheetItem`: at least 56dp high, 24dp
    from the sheet's sides, a 22dp icon in `text-sub`, 16dp to a 16/600 label in
    `on-surface`; a destructive one is `error` in both. The label wraps and the
    row grows. The line between two groups is `border-soft`, 24dp from the sides
    and 6dp from the rows. `BeamMenuRow` stays the row of the dropdown menus only.
  - Move and PostScan's folder picker share one row, `FolderChoiceRow`: at least
    60dp high, radius 20, 12dp from the sides and 24dp inside. A 40dp square in
    the folder's pastel with its glyph in the folder's ink (`folderVisualsOf`,
    drawn by `BeamFolderTile`), then the 16/600 name, which wraps and is never
    cut. The selected row is filled with `primary-container`, its name is bold in
    `on-primary-container` and a 22dp check in `primary-label` ends it. No folder
    has the neutral pair and the tray. `NewFolderChoiceRow` has its square in
    `primary-container` and a bold label; it is first in Move and stays last in
    the picker. Title `headlineMedium`, 24dp from the sides. Move opens fully and
    is one scrolling area, as the picker has been since 2026-12-03.
  - The new-folder sheet has a `headlineMedium` title, `BeamDialogTextField` with
    its example as the placeholder, and the neutral dialog's two buttons, end
    aligned.
  - The reminder sheet (add and edit): title `headlineMedium`. The date and the
    time are two tiles, 16dp from the sides and 8dp apart: at least 64dp high,
    radius 20, `background`, a 40dp square (the date in the `warning-container`
    pair, the time in the `primary-container` pair), a `labelMedium` label over a
    `titleMedium` value, no chevron. An option is at least 52dp high without a
    fill; its label is 16/600, bold when selected, and a passed one stays visible
    in `text-sub` with its line. Cancel is the delete dialog's outlined pill and
    Save a `primary` pill with a check on the rest of the row, both at least 56dp
    high; Save is disabled like the delete dialog's confirm and moves under
    Cancel when both labels do not fit on one line each. The sheet's content is at most 724dp high
    (`BeamSheetTokens.reminderMaxHeight`), not `sheetMaxHeight`. An edit keeps
    its summary card and `Usuń termin`, a new one without a date its hint.
  - Accepted differences from the boards: the words since 2026-12-07 (`Dodaj
    termin`, `Zapisz termin`), `Bez folderu`, More's groups and order (P4), label
    weight 700 instead of 800 and the outline roles of `okna-b-usun`; the scrim
    is not part of the slice.
- **Full-screen search overlay, 2026-09-16:** top-level search (Start,
  Ulubione, Foldery) uses `SearchOverlay`, not a field inside the list. It is
  an opaque `background` layer over the whole tab, header included, that takes
  every touch and hides the tab from accessibility while open. It expands from
  the top-end corner (fade plus a 0.92 scale, emphasized timing; fade only
  under reduced motion). Order: status-bar inset, an optional selection header
  (count and clear), the shared `TopLevelInlineSearchRow` with the screen's
  horizontal padding, then the results filling the rest above the keyboard.
  Do not add a second search field inside a top-level list.
- **Supersedes, 2026-09-10 (Design Consistency Slice 14):** snackbars are not
  the inverse surface. `BeamSnackbarHost` puts them on `surfaceFloating` with a
  primary action, so a routine confirmation is not the loudest element on
  screen. Under Redesign B the host reads the four `snackbar-*` roles instead
  (`docs/design.md` -> Redesign B D4a); the queue, results and gesture below do
  not change. A success and a failure share the look; the message names which. A
  message that only announces the screen the user is already looking at is not
  shown.
- **Supersedes, 2026-09-20:** a snackbar can be swiped away. Material3's
  `SnackbarHost` offers a dismiss action to TalkBack and nothing to a finger,
  so a confirmation covers the bottom of the screen - and whatever sits there -
  for its full duration. `BeamSnackbarHost` wraps the snackbar in a
  `SwipeToDismissBox`: a swipe to either side settles it off screen and then
  reports `SnackbarResult.Dismissed`, exactly as a timeout does. This is safe
  only while no BeamDocs snackbar carries an undo; a message that offers one
  would have to disable the gesture rather than lose the offer to a swipe.
  A confirmation that carries no action also takes the short duration, not the
  long one - there is nothing on it to read or decide.

---

## Motion

Motion should support orientation and feedback, never delay scanning.

| Motion | Target duration | Purpose |
| --- | ---: | --- |
| Screen transition | ~220ms | Preserve orientation without slowing the workflow. Tabs and list pages: one crossfade, 220ms in, 120ms out (`BeamPageTransition`); see the page-change rule below. |
| List to Detail | 180ms open, 220ms Back | Shared horizontal axis, 40dp shift (`DocumentDetailShift`); see Document Detail, 2026-10-09. It replaced the thumbnail hero (superseded 2026-09-21). |
| Detail OCR panel open/close | ~240-340ms | Move one persistent OCR panel between collapsed, half and expanded anchors. |
| Scan action to scanner | ~280ms | Reinforce scan as the primary action. |
| Capture flash | ~120ms | Confirm capture immediately. |
| Page added / stack feedback | ~240ms | Show that a page joined the set. |
| Bottom sheet open | ~260ms | Calm, predictable modal entry. |
| Selection mode swap | ~200ms | Crossfade plus an 8dp shift between the navigation and selection layers of the bottom shell. |
| Local field error | ~160ms | Small correction cue only on the affected field. |
| Splash logo sweep | 160-1000ms | One light band crosses the logo letters along the beam's 45 degree axis on Android 12+; the logo itself never changes. |

Rules:

- Respect system reduced-motion settings where practical.
- Avoid decorative looping motion in core workflows.
- Reveal at rest: nothing composed under the start-up splash animates its
  entrance. What the splash lifts on is already in its final place; nothing
  appears only to disappear, and no default state stands in for a database
  result (`BeamDocs_App_Flow.md`, Cold Start Reveal).
- The splash lifts at the first screen's readiness, not at the end of its logo
  animation. Both ends of that animation are the plain launcher logo, so it can
  stop on any frame, and with animations off only the logo shows.
- OCR/loading motion should be subtle and not imply cloud processing.
- One page change, one crossfade: a tab switch (Documents, Folders,
  Favorites, Settings), a list drill-down (Reminders, Unfiled, PDFs, a
  folder) and a Settings sub-screen (Privacy, Backup, Signature) fade the
  whole page, top bar and content, with
  `BeamPageTransition`; reduced motion switches instantly. A page change
  without a route change (folder hub to a folder, a re-sort) uses the same
  spec in the screen (`DocumentsPageCrossfade`); rows never slide to a new
  order. One change never gets both a route fade
  and an in-screen fade, and nothing slides. List to Detail keeps its own
  horizontal pair.
- Rows arrive at rest: a list page is shown only when its result answers its
  own view, and no row moves while the page transition runs; an emission that
  arrives meanwhile waits until it ends. A later data change (delete,
  thumbnail, reminder) may animate inside the list and never starts a page
  transition (`docs/codex/LIST_ENTRY_MOTION_PLAN.md`).

---

## Accessibility And Large Font

Accessibility is part of the base design, not a separate polish pass.

Requirements:

- Minimum touch target is 48dp.
- All important icons need labels or must be explicitly decorative.
- Focus order should follow: title, content, primary action, secondary actions.
- Error states use text plus icon/structure, not color alone.
- Layout must remain usable at 150% and 200% font scale.
- German and Polish labels need special attention in chips, action bars,
  sheets, settings rows and bottom bars.
- Full-screen or workspace-like document surfaces should use Compose traversal
  groups when the natural TalkBack order would otherwise be ambiguous. For
  Detail-style workspaces, prefer top bar -> document workspace/page indicator
  -> bottom rail.

Document items should communicate, when available:

- title
- page count
- date/status
- folder
- OCR state
- relevant action

---

## Empty, Loading And Error States

Use this hierarchy before escalating to modals:

```text
inline hint -> banner/status card -> snackbar -> bottom sheet -> dialog
```

Common state expectations:

| State | Preferred pattern |
| --- | --- |
| No documents | Calm empty state with Scan as the clear next action. |
| Start loading | Start header with the BeamDocs mark only (no `Dodaj plik`, no search field); blank for 150 ms (`HOME_SKELETON_DELAY_MS`), then static skeleton rows with the card geometry, starting where the first card starts. No spinner, shimmer, names, counts or folders. The result replaces the skeleton in one change; the title, navigation and top of the list do not move, and header actions arrive with the result. **Exception (slice 2.2):** a result with documents brings the search field and the bento, which push the list down; the title stays in place. After a cold start this is seen only on the slow path, after the splash cap. **Exception (slice `start-search-close-offset`, Rafael 2026-12-02):** once the screen has presented a Start result with documents (`Success` with the library count above 0, the preview or a query result, also with zero hits), a later Start loading keeps the search field in place (disabled in a selection carried out of the search, which then shows the count and Clear in Start's header instead of the plain list bar), and so does the Start header under the search overlay while a query loads; the list top does not move. An empty result, a zero count or the screen-wide error clear it; a cold start, a first entry and Retry after an error show the title alone. `Dodaj plik` stays absent while loading. |
| Document list loading | A document list or Favorites opened before its first matching read (seen on Favorites and Unfiled): blank for 150 ms (`LIST_LOADING_INDICATOR_DELAY_MS`), then a centred spinner. A faster read replaces the blank page directly, so entering a list never flashes a spinner (L4 QA, 2026-10-22). |
| No search results | Suggest a shorter phrase or reset filters. |
| OCR processing | Status in the Detail OCR row and panel that says processing is local/on this device when appropriate (no shared progress card yet). |
| Import unsupported | Clear error with supported formats and no raw URI/path. |
| Storage low/full | Warning with storage management or retry path. |
| Export/share failed | Recoverable message; original document remains unchanged. |
| Backup/restore failed | Explain the local/user-selected destination issue without blaming the user. |
| Destructive action | Explicit confirmation and safe cancellation. |

---

## Handoff And QA Expectations

For UI work, the implementation is not complete until the visual behavior is
checked against the relevant scale and state expectations.

Design decisions should be made in this order:

1. Flow clarity: primary action, secondary actions, destructive exits and back
   behavior.
2. Adaptive layout: narrow phones, long PL/DE labels, 150%/200% font scale and
   system insets.
3. Component reuse: existing Beam components first, feature-local components
   when the pattern is not yet shared.
4. Token alignment: spacing, radius, color, typography and motion.
5. Final polish: rhythm, density and micro-interactions.

Token cleanup is useful only when the screen flow remains clear and accessible.

Before coding a UI slice:

- Identify the exact screen/component.
- Identify which design layer it supports.
- Name any existing `BeamUi`, `BeamRadius`, `BeamColors` or shared component
  tokens expected to be reused.
- State whether the v3 mockup pack is relevant.

After coding a UI slice:

- Inspect the scoped diff.
- Check that no unrelated product behavior changed.
- Run compile unless documentation-only.
- Run screenshot/device QA when practical for layout-sensitive work.
- Mention whether 150%/200% font scale was checked or deferred.

---

## What Not To Do

- Do not copy Sealfolio, competitor or mockup values blindly into BeamDocs.
- Do not add tags, tabs, onboarding, screens or feature flows from a design
  document unless the product scope explicitly requires them.
- Do not use visual polish to hide unclear product behavior.
- Do not create a full shared component library before repeated production use.
- Do not make Home a generic file manager or marketing landing page.
- Do not add hardcoded user-facing strings.
- Do not declare a string key in a feature module or in `:app` when
  `:core:ui` already declares it. Point the import at `core.ui.R` instead;
  a duplicate key does not override the canon, it hides it.
- Do not add local colors, spacing or typography when existing tokens fit.
- Do not make one-off responsive branches when `BeamUi.AdaptivePolicy` or a
  shared layout primitive can own the behavior.
