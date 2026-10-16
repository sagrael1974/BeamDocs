# Fill And Sign Lite Plan

Status: **proposed 2026-10-16, not approved.** No slice has started. Decisions
D1-D4 below wait for Rafael; nothing in this file is a product baseline until
it is promoted to `BeamDocs_Project_Memory.md` and `BeamDocs_App_Flow.md`.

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

This plan reverses an earlier owner decision and must record that when it is
approved:

- `signing-inplace-plan` Phase 3 (2026-08-04): "Fill & Sign fields NOT planned;
  a single signature stamp is the intended ceiling."
- `docs/codex/POST_SIGN_FLOW_REDESIGN_PLAN.md:62` positioning line: signing is
  "a convenience (single signature stamp), not a fill-and-sign tool".

The positioning stays "scanner + organizer". Fill and Sign Lite is the minimum
that makes signing a real form usable; it is still not a form editor (no
AcroForm, no field detection in the MVP, no fonts/colours menu).

## Outcome

On the existing signing surface in Detail the user can add, besides the
signature:

- **Text**: a dialog with a single-line field; OK places it on the viewed page.
- **Date**: the same dialog, prefilled with today's date in the app language's
  format; OK places it.
- **Check mark**: placed at once, no dialog.

Every element moves, resizes and is removed the same way as the signature; a
tap on a text/date element selects it, and its handle offers Edit (reopens the
dialog) and Remove. Save writes **one** new copy with all elements; the original
stays unchanged, exactly as today.

Acceptance signal: a signed copy with signature + date + text + check mark,
opened in the viewer and in an external PDF reader, shows each element where it
was placed, upright, at the placed size, with Polish and German diacritics
intact; a signature-only save behaves as today (same strategy path, same
naming, same outcome mapping).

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
- `SignaturePlacement` is normalized (0..1), `Serializable`, persisted per page
  in `SavedStateHandle` (`placementByPage`). The one-off signature itself is
  deliberately not persisted across process death.
- `SigningPlacementReducer` is the single funnel for drag/pinch/nudge/resize/
  field suggestion; it clamps with the **signature bitmap's aspect ratio**.
- `SignedCopyRegistrar` marks the copy through `signatureSourceDocumentId`;
  `SignedCopyNaming` adds no suffix. The list badge reads "signed".
- Size pressure (limits: Compose file 400, composable 120, ViewModel 400 lines /
  8 deps): `SignDocumentViewModel` 353 lines / 7 deps, `SignatureActionsPanel.kt`
  394, `DrawSignatureDialog.kt` 371, `data/.../PdfSigningRepository.kt` 266.
  `SignatureActionsPanel.kt` and the ViewModel cannot take this feature without
  an extraction first.

## Decisions for Rafael

**D1 - Product direction.** Approve the reversal above (record a `supersedes`
in Project Memory). Without it the plan stops here.

**D2 - Can a copy be saved without a signature?**
- (a) *Recommended for the MVP:* no. Text/date/check complement a signature;
  Save still needs one. The copy is honestly "signed", so registrar, badge,
  naming and the data model stay untouched.
- (b) yes. Then a date-only copy carries the "signed" badge, which is false.
  Making it honest needs a new copy kind (data model + migration + list badge),
  i.e. a separate protected-area slice. Can follow later as its own plan.

**D3 - How text is written into the PDF.**
- (a) *Recommended:* render the text to a transparent bitmap on device
  (Android `Canvas` + system typeface, covers Polish/German diacritics) and stamp
  it with the existing strategies at the existing 240 DPI cap. No font
  embedding, no new PDFBox surface, raster fallback works unchanged.
  Cost: the added text is not selectable/searchable in the PDF.
- (b) vector text through PDFBox with an embedded, subsetted TTF. Selectable and
  smaller, but needs a font asset, subsetting, rotation handling for text and a
  separate raster path. Not worth it for a Lite feature.

**D4 - Free/Pro.** *Recommended:* Free, like signing. Billing and Pro gates are
not touched by any slice below. A Pro split would be a separate billing slice.

Defaults chosen without asking (tell me if any is wrong): single line of text,
black only, max 120 characters, date format from the app locale
(`dd.MM.yyyy` for pl/de, locale default for en), elements live only in the
signing session (not in `SavedStateHandle`, same rule as the one-off
signature), check mark is "✓" only (no "✗" in the MVP).

## Constraints

Protected areas touched (need explicit scope): **signature placement
behaviour** (multiple objects, selection), **localization keys** (new strings
in pl/de/en). Not touched: navigation routes, billing/Pro, data model and
migrations (under D2a), scan/import/save semantics, App Lock/secure window,
signature repository and onboarding.

Privacy: entered text is document content. It is never logged (only counts and
`SafeErrorCode` markers), never written to `SavedStateHandle`, never leaves the
device; rendered bitmaps are recycled after stamping; the decrypted source stays
inside `withReadablePdfSuspending` exactly as today.

Accessibility: every element keeps the non-drag move/resize alternative
(WCAG 2.5.7) the signature has; elements expose role, content and selection to
TalkBack; the dialog and the action row are checked at 150%/200% font scale in
Polish and German.

## Approach

Generalise "one signature stamp" into "a list of placed stamps" at each layer,
keeping the signature as one stamp among them, and keep every decision in its
current owner:

- domain: `PlacedStamp(content, placement)` where content is
  `Signature(ref)` or `Text(text, kind = Text|Date|Check)`; the repository
  takes `List<PlacedStamp>`.
- data: a `TextStampRenderer` turns a text stamp into a bitmap; the strategies
  stamp N bitmaps (overlay: one load, one save; raster: per page, all stamps of
  that page).
- feature: the reducer clamps by **the element's own aspect ratio** instead of
  reading `signaturePreview`; state holds elements by id plus a selection.

Rejected in one line each: a composite "signature + date" bitmap (cannot move
the date separately, which is the whole point); a second editing surface for
text (the single signing surface rule from 2026-09-14 stays).

## Slices

Each slice compiles and passes the full gate on its own and is one commit on
`codex/fill-and-sign-lite` (or a stacked branch per slice, PRs stacked).

### Slice 0 - Decisions and baseline (docs only)

- Record D1-D4 in `BeamDocs_Project_Memory.md` with the `supersedes` line;
  update the signing section of `BeamDocs_App_Flow.md`; mark the Roadmap
  candidate as "planned".
- Characterize today's save: a signature-only save on a synthetic fixture
  (portrait, rotated 90°, encrypted -> raster fallback) records strategy path,
  page count and that the output opens. This is the "before" for Slice 1.
- Verification: `codex_check.ps1 -Mode docs`.

### Slice 1 - Multi-stamp save path, signature only (behaviour 1:1)

- Domain: `PlacedStamp` + `StampContent`; `PdfSigningRepository.createSignedCopy`
  takes `List<PlacedStamp>`; `SaveSignedCopyUseCase` builds a one-element list.
- Data: `SigningStrategy.sign(source, output, stamps: List<StampBitmap>)`;
  overlay draws each stamp on its page in one pass; raster paints every stamp of
  the current page; validation (`InvalidPlacement`) checks every stamp's page.
  `PdfSigningRepository` stays under 300 lines; stamp loading moves to a small
  `StampBitmapLoader` if it would not.
- Tests: existing `SignaturePlacementPdfMappingTest`/fallback tests stay green;
  new JVM test for multi-stamp validation; androidTest: overlay with two stamps
  on two pages, raster fallback with two stamps. Prove the multi-page test fails
  with a strategy that draws only the first stamp.
- No UI change. Device check: a normal signature save on A065.

### Slice 2 - Text stamp rendering and date format

- Domain: `DateStampFormat.today(locale, clock)` (java.time, JVM-tested for
  pl/de/en and a fixed clock); `TextStampSpec` limits (length, trim, empty =
  not placeable).
- Data: `TextStampRenderer` - text to a transparent ARGB bitmap at a fixed
  render height, black, system sans; returns its aspect ratio. Check mark is
  the same renderer with "✓".
- Repository maps `StampContent.Text` through the renderer.
- Tests: JVM date/spec tests; androidTest renders "Zażółć gęślą jaźń" and
  "Größe" and asserts non-empty glyph pixels and stable aspect; a save with one
  text stamp opens and the page has an extra image XObject.
- Still no UI.

### Slice 3 - Signing state with several elements (extraction first)

- Extract first, in its own commit: element state and operations out of
  `SignDocumentViewModel` into a pure `SigningElementsReducer` (successor of
  `SigningPlacementReducer`, which moves, not retyped), so the ViewModel stays
  under 400 lines.
- State: `elements: List<SigningElement>` (id, content, placement, aspect),
  `selectedElementId`; the signature is the element with `Signature` content.
  Clamping uses each element's aspect ratio. Add/edit/remove/select/move/resize.
- Persistence: placements of the signature keep today's `SavedStateHandle`
  behaviour; text elements are session-only (rotation survives through the
  retained ViewModel and session key, process death drops them, like the
  one-off signature).
- Tests: reducer JVM tests (add text keeps signature, remove selected clears
  selection, resize clamps by own aspect, field suggestion still applies to the
  signature only); existing reducer tests moved with the code, unchanged.

### Slice 4 - UI: add row, text dialog, multiple frames

- Extract first: split `SignatureActionsPanel.kt` (394 lines) by concern before
  adding the add-row.
- Action bar in the placement phase gets "Tekst / Data / ✓" next to the
  existing controls; it is visible only once a signature is placed (D2a), so
  the source phase is unchanged.
- `StampTextDialog` on the shared dialog surface: field, Cancel/OK, OK disabled
  for empty text, prefilled for Date and for Edit.
- `SignatureOverlay` draws one frame per element on the viewed page; only the
  selected one shows the handle bar. Signature handle: Change (as today);
  text/date handle: Edit, Remove; check handle: Remove.
- New strings in `values`, `values-pl`, `values-de` (protected: approved in the
  scope table).
- Tests: Compose tests for add -> dialog -> OK -> frame, Edit reopens with the
  text, Remove, selection switch; semantics for TalkBack; large-font
  reachability (squeeze) for the action row and dialog.

### Slice 5 - Save everything, device QA

- Save passes all elements to the use case; Save stays gated on the signature.
- Device QA on A065, step list with code word: pl and de, 100/150/200% font,
  portrait PDF, rotated PDF, scanned PDF, multi-page with elements on two
  pages, TalkBack move/resize without drag, external reader check of the copy.
- Tag `device-ok/<date>-fill-and-sign-lite` after Rafael's QA pass.

### Later (not in this plan)

- D2b: a copy without signature with an honest "edited" kind.
- Field hint: OCR finds "Data/Datum/Ort/Miejscowość" near a line and offers the
  date/text there (same pattern as `SignatureFieldKeywords` + field suggestion).
- Multi-line text, colour, "✗".

## Risks

- **Signature regression in Slice 1.** The save path is rewritten under a
  shipped feature. Mitigation: behaviour pinned by Slice 0 characterization and
  existing tests; overlay/raster androidTests with one stamp must stay byte-
  stable in page count and strategy path.
- **Reducer generalisation** can change how the signature clamps if the aspect
  source changes. Mitigation: moved tests stay unchanged and green.
- **Size gates**: two files are at the edge; the plan extracts before adding.
  No new baseline entries.
- **Bitmap text is not searchable** (D3a). Accepted for Lite; documented in
  Project Memory so the "searchable PDF export" roadmap item does not assume it.
- **File size**: each text stamp adds a small lossless image (text at ~240 DPI
  is a few KB). Measured in Slice 2 (`in_kb`/`out_kb` already logged as counts).
- Rollback: every slice is one revertable commit; nothing writes a new database
  column or file format.

## Verification

Per slice: scoped compile while iterating, then the full gate before calling the
slice done:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode kotlin
```

Slices 1, 2 and 4 also run the `:data:signatures` / `:feature:signatures`
androidTests on the connected phone; Slice 4 runs the ui gate before the PR.

## Status

| Slice | State |
|-------|-------|
| 0 | not started - waits for D1-D4 |
| 1 | not started |
| 2 | not started |
| 3 | not started |
| 4 | not started |
| 5 | not started |
