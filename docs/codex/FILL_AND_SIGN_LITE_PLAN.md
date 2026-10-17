# Fill And Sign Lite Plan

Status: **approved 2026-10-16** (D1-D4 as recommended, review corrections
applied the same day). Slice 0A recorded the decisions and the element
contract in `BeamDocs_Project_Memory.md` (Signatures) and
`BeamDocs_App_Flow.md` (Sign Document) as planned behaviour; no code slice has
started.

## Problem

Documents that need a signature usually also need a date, a place, a name or a
tick in a box. BeamDocs signs in place, but anything else has to be written by
hand on paper or in another app, so the signing flow stops halfway.
`BeamDocs_Roadmap.md` lists this as candidate 5, "Fill and Sign Lite": simple
text/date overlays, saved as a new copy, original unchanged, no form engine.

Reference interaction (Tiny Scanner, reported by Rafael 2026-10-16): a button
opens a dialog with a text field; OK closes it and the text appears on the page
as a movable, resizable object, exactly like a signature.

## Supersedes

Approved 2026-10-16; recorded in Project Memory (Signatures) by Slice 0A:

- `signing-inplace-plan` Phase 3 (2026-08-04): "Fill & Sign fields NOT planned;
  a single signature stamp is the intended ceiling."
- `docs/codex/POST_SIGN_FLOW_REDESIGN_PLAN.md:62` positioning line: signing is
  "a convenience (single signature stamp), not a fill-and-sign tool".

The positioning stays "scanner + organizer". Fill and Sign Lite is the minimum
that makes signing a real form usable; it is still not a form editor (no
AcroForm, no field detection in the MVP, no fonts/colours menu).

## Outcome

On the existing signing surface in Detail, once a signature is placed, the user
can add through one **Add** action and a small menu:

- **Text**: a dialog with a single-line field; OK places it on the viewed page.
- **Date**: the same dialog, prefilled with today's date in the app language's
  format; OK places it.
- **Check mark**: placed at once, no dialog.

Every element moves, resizes and is removed the same way as the signature; a
tap on a text/date element selects it, and its handle offers Edit (reopens the
dialog) and Remove. Save writes **one** new copy with all elements; the original
stays unchanged, exactly as today.

Acceptance signal: a signed copy with signature + date + text + check mark,
opened in the in-app viewer and in two external readers (the system/Google PDF
viewer and one independent reader named in the QA steps), shows each element
where it was placed, upright, at the placed size, in the placed stacking order,
with diacritics intact; a signature-only save keeps the same strategy path,
page count, naming, outcome mapping, page geometry and a visually equivalent
signature render as before Slice 1.

## Code facts this plan rests on (verified 2026-10-16 on `origin/main` f6534a6d)

- Save path: `SignDocumentViewModel.saveSignedCopy` ->
  `SaveSignedCopyUseCase(documentId, placement, signaturePath)` ->
  `PdfSigningRepository.createSignedCopy(documentId, signatureRef, placement)`
  -> `signWithFallback(OverlaySigningStrategy, RasterSigningStrategy)` ->
  `SignedCopyRegistrar.register`. **One bitmap, one placement, one page.**
- `OverlaySigningStrategy` appends a content stream and draws an image XObject
  with the rotation/crop matrix from `SignatureOverlayGeometry`; the raster
  fallback redraws every page and paints the bitmap on one of them. Both are
  bitmap stamps: a text element rendered to a bitmap goes through them
  unchanged.
- Placement geometry, including 90/180/270° rotation and a crop box offset from
  the media box, is already pinned by JVM tests
  (`SignaturePlacementPdfMappingTest`). It is shared by every stamp, so the
  plan does not repeat that matrix per element type.
- Failure handling today: the output file is deleted when stamping throws, and
  `SignedCopyRegistrar.register` runs only after the stamped file exists.
- `SignaturePlacement` is normalized (0..1), `Serializable`, persisted per page
  in `SavedStateHandle` (`placementByPage`). The one-off signature itself is
  deliberately not persisted across process death.
- `SigningPlacementReducer` is the single funnel for drag/pinch/nudge/resize/
  field suggestion; it clamps with the **signature bitmap's aspect ratio**.
- `SignedCopyRegistrar` marks the copy through `signatureSourceDocumentId`;
  `SignedCopyNaming` adds no suffix. The list badge reads "signed".
- Signing is Free and Pro (Project Memory, Signatures); Design Slice 17
  superseded the earlier "no finger drawing" idea.
- The app ships **8 UI languages**: default (English), `pl`, `de`, `es`, `fr`,
  `it`, `nl`, `pt`.
- Text-field dialog precedent: `DetailRenameDialog` on `BeamDialog`. Compose
  dialogs inherit `FLAG_SECURE` from the activity (`SecureWindowEffect`).
- Size pressure (limits: Compose file 400, composable 120, ViewModel 400 lines /
  8 deps): `SignDocumentViewModel` 353 lines / 7 deps, `SignatureActionsPanel.kt`
  394, `DrawSignatureDialog.kt` 371, `data/.../PdfSigningRepository.kt` 266.
  `SignatureActionsPanel.kt` and the ViewModel cannot take this feature without
  an extraction first.

## Decisions (approved 2026-10-16)

**D1 - Product direction:** approved. Fill and Sign Lite enters the product;
Slice 0A records the `supersedes` above.

**D2 - Copy without a signature:** no (2a). Text/date/check complement a
signature. The rule is enforced in `SaveSignedCopyUseCase`, not only by UI
visibility: the stamp list must contain **exactly one** `Signature` stamp,
otherwise the use case returns `SignatureMissing` before any file or registry
row exists. Registrar, badge, naming and the data model stay untouched. A
signature-less "edited copy" kind is a later, separate protected-area plan.

**D3 - Text in the PDF:** bitmap (3a). The text is rendered to a transparent
bitmap on device (Android `Canvas` + system typeface) and stamped through the
existing strategies at the existing 240 DPI cap. No font embedding, no new
PDFBox surface, raster fallback unchanged. Accepted cost: the added text is not
selectable or searchable in the PDF.

**D4 - Entitlement:** Free, like signing. No slice touches billing or Pro gates.

## Element contract

- **Limits:** at most 20 added elements per document and 10 per page (the
  signature not counted). Add is disabled at the limit and a localized message
  says why.
- **Text input:** single line; pasted CR/LF become spaces; `trim()` only at the
  start and end, inner spaces kept; at most **80 Unicode code points**; empty
  after trim = OK disabled.
- **Readability floor:** an element can never be scaled below a minimum
  rendered height on the page (resize and default sizing both clamp to it). Long
  text therefore hits the page width before it becomes unreadable; the dialog
  limit plus this floor is the protection, not the character count alone.
- **Rendering:** black, system sans, padding from font metrics (ascent/descent)
  so diacritics, umlauts and descenders are never clipped; a glyph the system
  font lacks renders as the platform's fallback glyph and must not crash.
- **Date:** the app language's short date format with the year forced to four
  digits, built from `DateTimeFormatter` localized patterns, computed from an
  explicit `Clock` **and** `ZoneId`. Tests cover all 8 app languages. Editing a
  date keeps `kind = Date`; the kind only records how the element was created.
- **Check mark:** "✓" only in the MVP.
- **Stacking order:** a new element goes on top; save draws stamps in list
  order; a tap on overlapping elements selects the topmost; selection never
  reorders; frames and handles are UI only and never reach the PDF.
- **Session lifetime:** elements live in the retained ViewModel and survive a
  configuration change; they are not written to `SavedStateHandle`, so process
  death abandons the unsaved session (same rule as the one-off signature). This
  is a deliberate loss of unsaved fields, tested to happen cleanly.
- **Bitmap lifetime:** every stamp bitmap is released in `finally` on success,
  exception, cancellation and failed fallback. The raster path loads the stamps
  of the page being drawn, not all of them up front.

## Constraints

Protected areas touched (approved scope): **signature placement behaviour**
(multiple objects, selection, stacking), **localization keys** (new strings in
all 8 languages). Not touched: navigation routes, billing/Pro, data model and
migrations, scan/import/save semantics, App Lock/secure window (the dialog uses
`BeamDialog` and must not set its own `securePolicy`), signature repository and
onboarding.

Privacy: entered text is document content. BeamDocs does not log it (only
counts and `SafeErrorCode` markers), does not write it to `SavedStateHandle`
and does not transmit it; the field declares no autofill hints. Input goes
through the user's system keyboard (IME), which the app does not control.
Whether the field can ask the IME for no personalized learning
(`IME_FLAG_NO_PERSONALIZED_LEARNING`) without leaving Compose is checked in
Slice 4; Compose `KeyboardOptions` has no direct field for it, and no other
text field in the app sets it today, so it is a finding to report, not a gate.
The decrypted source stays inside `withReadablePdfSuspending` exactly as today.

Accessibility: every element keeps the non-drag move/resize alternative
(WCAG 2.5.7) the signature has; elements expose role, content, selection and
stacking to TalkBack; every control keeps a 48 dp touch target; the Add action,
its menu and the dialog are checked at 150%/200% font scale in Polish and
German at the narrowest supported width.

## Approach

Generalise "one signature stamp" into "a list of placed stamps" at each layer,
keeping the signature as one stamp among them, and keep every decision in its
current owner:

- domain: `PlacedStamp(content, placement)` where content is
  `Signature(ref)` or `Text(text, kind = Text|Date|Check)`; the repository
  takes `List<PlacedStamp>`; `SaveSignedCopyUseCase` owns the
  exactly-one-signature rule and the element limits.
- data: a `TextStampRenderer` turns a text stamp into a bitmap; the strategies
  stamp N bitmaps in list order (overlay: one load, one save; raster: per page,
  that page's stamps).
- feature: the reducer clamps by **the element's own aspect ratio** and the
  readability floor instead of reading `signaturePreview`; state holds an
  ordered element list plus a selection.

Rejected in one line each: a composite "signature + date" bitmap (cannot move
the date separately, which is the whole point); a second editing surface for
text (the single signing surface rule from 2026-09-14 stays); three direct
Text/Date/✓ buttons in the bar (does not fit at 200% font in German; one Add
action leaves room for later element types).

## Slices

A slice may consist of several small commits (extraction first, then
behaviour); each commit compiles, and the **whole slice** passes its gate before
it is called done. Work happens on `codex/fill-and-sign-lite`, one PR per
slice, stacked where a slice depends on an unmerged parent.

### Slice 0A - Decisions into the owner documents (docs only)

- Record D1-D4, the element contract and the `supersedes` line in
  `BeamDocs_Project_Memory.md`; update the signing section of
  `BeamDocs_App_Flow.md`; mark the Roadmap candidate as "planned"; note in the
  Roadmap's searchable-PDF item that Lite text is not searchable.
- Verification: `codex_check.ps1 -Mode docs`.

### Slice 0B - Characterization test of today's save

- androidTest on synthetic fixtures (portrait, landscape, page rotated 90°,
  encrypted -> raster fallback): a signature-only save records strategy path,
  page count, outcome, and a re-render of the signed page with the signature's
  bounding box in the expected area. This is the "before" for Slice 1 and stays
  as its regression test.
- Verification: `codex_check.ps1 -Mode kotlin` + the `:data:signatures`
  androidTest on the connected phone.

### Slice 1 - Multi-stamp save path, signature only (behaviour 1:1)

- Domain: `PlacedStamp` + `StampContent`; `PdfSigningRepository.createSignedCopy`
  takes `List<PlacedStamp>`; `SaveSignedCopyUseCase` builds the list and
  enforces exactly one `Signature` stamp and the element limits.
- Data: `SigningStrategy.sign(source, output, stamps)` draws in list order;
  overlay draws each stamp on its page in one pass; raster paints every stamp of
  the page being drawn; validation (`InvalidPlacement`) checks every stamp's
  page. Bitmaps released in `finally`. `PdfSigningRepository` stays under 300
  lines; stamp loading moves to a small `StampBitmapLoader` if it would not.
- Tests: 0B and the existing mapping/fallback tests stay green; JVM tests for
  the use case (no signature -> `SignatureMissing`, two signatures rejected,
  limits) and multi-stamp validation; androidTest with re-render: two stamps on
  one page, stamps on two pages, overlapping stamps in list order, forced raster
  with two stamps; a failure on the second stamp leaves no output file and no
  registry row. Prove the two-page test fails with a strategy that draws only
  the first stamp.
- No UI change. Device check: a normal signature save on A065.

### Slice 2 - Text stamp rendering and date format

- Domain: `DateStampFormat.today(locale, clock, zone)` (java.time, JVM-tested
  for all 8 languages, four-digit year, fixed clock and zone, a date near
  midnight across zones); `TextStampSpec` (CR/LF to space, edge trim, 80 code
  points, empty = not placeable).
- Data: `TextStampRenderer` - transparent ARGB bitmap at a fixed render height,
  black, system sans, metric-based padding; returns its aspect ratio. Check mark
  uses the same renderer with "✓".
- Repository maps `StampContent.Text` through the renderer.
- Tests: JVM spec tests (pasted newlines, inner spaces, 80 code points with
  emoji/combining marks, whitespace-only); androidTest renders "Zażółć gęślą
  jaźń", "Größe", "Ação", a long 80-character line and a missing glyph, and
  asserts no clipped rows at the top/bottom and a stable aspect. A save with a
  text stamp **next to a signature**, called through the repository, is
  re-rendered and the text's bounding box checked. The size cost per text stamp
  is **measured** here (`in_kb`/`out_kb`) and recorded in Status; until then it
  is a hypothesis.
- Still no UI.

### Slice 3A - Extract placement state out of the ViewModel

- Move element state and operations out of `SignDocumentViewModel` into a pure
  `SigningElementsReducer` (successor of `SigningPlacementReducer`, which moves,
  not retyped). Behaviour unchanged; existing reducer tests move with the code
  unchanged and stay green.

### Slice 3B - Several elements in the signing state

- State: ordered `elements: List<SigningElement>` (id, content, placement,
  aspect), `selectedElementId`; the signature is the element with `Signature`
  content. Clamping uses each element's aspect ratio and the readability floor.
  Add (on top) / edit / remove / select / move / resize; limits enforced.
- Persistence: the signature's placement keeps today's `SavedStateHandle`
  behaviour; text elements are session-only.
- Tests (JVM): add text keeps signature; new element on top; edit keeps order;
  topmost wins on overlap; remove selected clears selection; resize clamps by
  own aspect and the floor; field suggestion still applies to the signature
  only; limit reached disables add; a ViewModel recreated with the same
  `SavedStateHandle` after simulated process death has no text elements, no
  crash and the signature placement as today.

### Slice 4A - Split `SignatureActionsPanel.kt`

- Split by concern (source panel, bottom actions, save button, promote toggle)
  before adding anything. No behaviour change; existing Compose tests green.

### Slice 4B - UI: Add action, text dialog, multiple frames

- One **Add** action (icon + label) in the placement-phase bar, visible only
  once a signature is placed; it opens a small menu: Text, Date, Check mark.
  Save stays the single primary action.
- `StampTextDialog` on `BeamDialog`, following `DetailRenameDialog`: field,
  Cancel/OK, OK disabled for empty text, prefilled for Date and for Edit, no
  autofill hints; report whether no-personalized-learning can be set.
- `SignatureOverlay` draws one frame per element on the viewed page in list
  order; only the selected one shows the handle bar. Signature handle: Change
  (as today); text/date handle: Edit, Remove; check handle: Remove.
- New strings in all 8 languages (`values`, `-pl`, `-de`, `-es`, `-fr`, `-it`,
  `-nl`, `-pt`), apostrophes escaped, German with real umlauts.
- Tests: Compose tests for Add -> menu -> dialog -> OK -> frame, Edit reopens
  with the text, Remove, selection switch, overlap selects topmost; TalkBack
  semantics; reachability (squeeze) for the bar, menu and dialog at 200% font,
  German, narrowest width, 48 dp targets.

### Slice 5 - Save everything, device QA

- Save passes all elements to the use case; the use case still refuses a list
  without exactly one signature.
- Device QA on A065, numbered steps with a code word: pl and de, 100/150/200%
  font, portrait PDF, rotated PDF, scanned PDF, multi-page with elements on two
  pages, overlapping elements, TalkBack move/resize without drag, rotation
  keeps elements, the copy opened in the two named external readers.
- The QA record names the code word, app version, device model/API and commit
  hash; then tag `device-ok/<date>-fill-and-sign-lite` on that commit.

### Later (not in this plan)

- D2b: a copy without signature with an honest "edited" kind.
- Field hint: OCR finds "Data/Datum/Ort/Miejscowość" near a line and offers the
  date/text there (same pattern as `SignatureFieldKeywords` + field suggestion).
- Multi-line text, colour, "✗", more element types in the Add menu.

## Risks

- **Signature regression in Slice 1.** The save path is rewritten under a
  shipped feature. Mitigation: Slice 0B characterization stays as the
  regression test; the contract is same strategy path, page count, naming,
  outcome mapping, page geometry and a visually equivalent render, not
  byte-identical files (PDFBox may renumber objects and change metadata).
- **Partial output with several stamps.** Mitigation: register only after the
  output is complete; delete it on every failure; tested in Slice 1.
- **Reducer generalisation** can change how the signature clamps if the aspect
  source changes. Mitigation: moved tests stay unchanged and green (3A before
  3B).
- **Size gates**: two files are at the edge; 3A and 4A extract before adding.
  No new baseline entries.
- **Bitmap text is not searchable** (D3a). Accepted for Lite and recorded in
  the Roadmap's searchable-PDF item.
- **File size per text stamp** is unmeasured; Slice 2 measures it.
- **IME learning** cannot be fully controlled by the app; documented, not
  promised.
- Rollback: every slice reverts on its own; nothing writes a new database
  column or file format.

## Verification

Per slice: scoped compile while iterating, then the full gate before calling the
slice done:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode kotlin
```

Slices 0B, 1 and 2 also run the `:data:signatures` androidTests, 4A/4B the
`:feature:signatures` androidTests, on the connected phone; 4B runs the ui gate
before its PR. Slice 0A runs `-Mode docs`.

## Status

| Slice | State |
|-------|-------|
| 0A | done 2026-10-17 (docs only) |
| 0B | done 2026-10-17: `SignedCopySaveCharacterizationTest` (`:data:signatures` androidTest, A065 4/4). Covers the stamping half (`signWithFallback` + real strategies): path Overlay for portrait/landscape/rot 90, RasterFallback for encrypted (output unencrypted, rotation 0, visible size in points); re-render box, upright two-tone check, unsigned page blank. Proven to fail with raster y flipped and overlay rotation ignored. Registrar outcome mapping stays with `SignedCopyRegistrarTest` (JVM). |
| 1 | done 2026-10-17: `PlacedStamp`/`StampContent`/`StampLimits` (domain), use case owns exactly-one-signature (else `SignatureMissing`) and limits (else `InvalidPlacement`, before the repository); strategies take `List<StampSource>` decoded one at a time and recycled; `StampBitmapLoader`, `SignedCopyValidation`, `signIntoOutputOrDelete`. A text stamp is refused (`SaveFailed`) until Slice 2's renderer. A065: `:data:signatures` androidTests 24/24 incl. 0B; `MultiStampSigningTest` 7/7 fails with strategies drawing only the first stamp. No repository-level device test for "no registry row": register runs only after a returned stamp (structural). Device check 2026-10-17 on A065 (685a5078): normal signature save ok, logcat `signing_strategy_overlay`, 1 page. |
| 2 | done 2026-10-17: `TextStampSpec` (CR/LF to space, edge trim, 80 code points without splitting a surrogate pair, `CHECK_MARK`) and `DateStampFormat` (localized SHORT pattern, every year run outside quotes forced to `yyyy`, explicit `Clock` + `ZoneId`) in domain, JVM-tested for all 8 languages and midnight across zones; `TextStampRenderer` (black system sans at 96 px, height from the font's top/bottom metrics, grown only by a glyph that reaches past them; `layout()` gives the aspect without a bitmap); `StampBitmapLoader` renders `Text` at draw time (the `SaveFailed` branch is gone); the use case also refuses text `TextStampSpec.isPlaceable` rejects (`InvalidPlacement`). A065: `:data:signatures` androidTests 32/32 incl. `TextStampRendererTest` (5, also checks the device ICU date patterns) and `TextStampSaveTest` (text + signature through loader and both strategies, re-rendered boxes). The no-clipping test fails with a renderer that sizes by ascent/descent without padding (stacked accents "Ể Ǻ Ẫ"). Measured size cost on a blank A4 page, overlay, text box 35 % of page width: signature only 1.3 KB, + date 5.9 KB (~4.6 KB per date stamp), + 80-character line 5.6 KB (downscaled to the 240 dpi cap), + check mark 2.8 KB. Not through `PdfSigningRepository` itself (same 36-method fake limit as 0B). |
| 3A | done 2026-10-17: `SigningPlacementReducer` moved to `SigningElementsReducer` (git rename, bodies unchanged) and gained the page-change, page-aspect, move and resize transitions the ViewModel computed itself; `SigningPlacementStore` is now the only reader/writer of the three `SavedStateHandle` keys; the ViewModel's single `commit()` persists and publishes whatever the reducer returns (`null` = no write). `SignDocumentViewModel` 358 -> 326 lines, 7 deps. There was no separate reducer test class: the reducer is pinned through `SignDocumentViewModelTest`, whose 20 tests are unchanged and green. Added `page and placement survive a ViewModel recreated after process death`, proven to fail when `commit()` skips the store (no existing test did). |
| 3B | done 2026-10-17: the signature keeps its per-page `placementByPage` (persisted exactly as before, it follows the page shown); added text/date/check elements are a session-only `addedElements` list with `selectedElementId` and a monotonic `nextElementId`; `elements` exposes both in stacking order (signature at the bottom, then additions in the order added) and `canAddElement` asks `StampLimits.canAdd`. `SigningElementsReducer` adds add (on top, selected, just above the signature on the page shown) / edit (same id, order, kind, position and rendered height) / remove (not the signature) / select / select-at (topmost hit) / place / move / resize; text goes through `TextStampSpec.normalize` + `isPlaceable`. `SignatureScalePolicy` takes `StampSizeBounds` (default `Signature` = the old range, so signature maths is unchanged; `Text` = no width range, readability floor 1.2 % of page height, cap 12 %, default 1.8 %, max width the page minus margins). The aspect comes from the new domain contract `TextStampMeasurer`, implemented by `TextStampRenderer` and bound in `SignaturesBindingModule`. `StampContent.Text.toString()` redacts the text. ViewModel 362 lines / 8 deps (at the limit). `SignDocumentElementsTest` (13) covers the plan's list plus normalization, no-add-without-signature, the toString redaction and that nothing reaches `SavedStateHandle`; resize-by-own-aspect and topmost-wins proven to fail when broken. Not done here: re-clamping text elements when the page aspect arrives after they were added (no UI can add before the page renders; revisit in 4B). |
| 4A | done 2026-10-17: `SignatureActionsPanel.kt` (394 lines) split by concern with bodies moved verbatim (scripted, every removed non-import line re-added unchanged): `SignatureActionsPanel.kt` keeps only the docked `SignatureActionBar` (84), `SignatureSourcePanel.kt` the source sheet content and panel (154), `SignatureBottomActions.kt` Cancel/Save layout with its label measuring (121), `SignatureSaveButton.kt` (46), `SignaturePromoteToggle.kt` (49). Only imports changed (the unused `contentDescription` and `BeamAdaptiveContent` imports dropped). No behaviour change; the existing `:feature:signatures` androidTests (`SignatureBottomActionsLabelsInstrumentedTest`, `SignatureHandleBarInstrumentedTest`, `SigningSessionKeyInstrumentedTest`) are unchanged and green on A065 (28/28). |
| 4B | done 2026-10-17: one **Add** text button (icon + label) in the placement bar, shown once a signature is placed, opens a `BeamDropdownMenu` with Text, Date, Check mark; Save stays the only primary action; at the `StampLimits` Add is disabled and a line says why. `StampTextDialog` on `BeamDialog` (field, Cancel/OK, OK disabled while `TextStampSpec.normalize` leaves nothing, input capped as typed by the new `TextStampSpec.capLength`, no autofill hints, no own `securePolicy`); Date opens prefilled with `DateStampFormat.today(app locale, Clock.systemUTC(), ZoneId.systemDefault())`; the request holds only an element id, never text, and lives in plain `remember` like the draw dialog. `SignaturePlacementFrame` became `SigningElementFrame` (git rename): one frame per element on the page in stacking order, so the topmost takes the touch; touch-down selects, an unselected element only moves (no resize from a hidden knob); selection frame and handle only on the selected element, and with nothing selected that is the signature, as before. Handle: signature Change, text/date Edit + Remove, check Remove (`SigningHandleBar` with worded actions; `SignatureHandleBar` keeps its API). `SignaturePageFrame` carries `StampSizeBounds`, so pinching text is not pulled into the signature's width range. TalkBack: per element description (text/date read with their content, check by name), selected state, select on double tap, move/resize custom actions. The image inside a text frame is the save renderer's own bitmap through the new domain contract `TextStampPreviewRenderer` (PNG, rendered on `Dispatchers.Default` in `TextStampRenderer`), decoded by `TextStampImageUseCase`, which replaced the ViewModel's `TextStampMeasurer` dependency (still 8 deps, 366 lines). 25 strings in all 8 languages. Tests: `SigningElementsInstrumentedTest` (10: Add -> menu -> dialog -> frame, whitespace, date prefill, Edit, Remove, check mark, selection switch by touch, overlap topmost, limit, TalkBack move/resize) and `SigningAddElementReachabilityInstrumentedTest` (pl/de x 1/1.5/2x at 320 dp: Add, menu rows, dialog buttons, Edit/Remove handle keep 48 dp, stay in the column, Add label whole); A065 `:feature:signatures` androidTests 56/56. Proven red: elements drawn in reverse order (overlap), touch-down not selecting (selection switch, TalkBack), Add without its 48 dp minimum (1x). Decided: no re-clamp when a page aspect changes - every element clamps against its own page whenever it is moved, and Add needs a rendered page. Findings: Compose `KeyboardOptions` cannot ask the IME for `IME_FLAG_NO_PERSONALIZED_LEARNING` (only `PlatformImeOptions.privateImeOptions`), so the field does not set it; leaving Compose for one field was not worth it. **Save still stamps the signature only until Slice 5.** |
| 5 | save done 2026-10-17, device QA pending: `SignDocumentViewModel.saveSignedCopy` passes `SignDocumentUiState.elements` as stamps - the signature where it sits on the page shown, then text, date and check mark in the order they were added, which is the stacking order the surface draws; `SaveSignedCopyUseCase` is unchanged and still refuses a list without exactly one signature. JVM test `save passes text, date and check mark beside the signature in stacking order` (contents and placements in order); proven red against the signature-only save. Device QA 2026-10-17, code word STEMPEL, all steps ok: BeamDocs 1.0.0 (1) debug, A065 API 36, commit `0da49168` - portrait, rotated and scanned PDF, multi-page with elements on two pages, overlap order, rotation before save, TalkBack move/resize, pl/de at 150/200% font, copy opened in the Google Drive PDF viewer. Not done: the second, independent external reader (no independent reader on the device; the copy was not pulled to a desktop reader). Product feedback from this QA (signature required, a new copy per save, no re-edit) is answered by the revision proposal on `codex/fill-and-sign-revision-plan`, not by this slice. |
