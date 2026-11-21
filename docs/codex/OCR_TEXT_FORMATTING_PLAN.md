# OCR Text Formatting Plan

**Closed — not part of the default read path.** Landed; device QA still open (see the plan). Current rules live in the owner documents (`docs/README.md`).

**Branch:** `codex/ocr-text-formatting`
**Owner document for the resulting contract:** `BeamDocs_Project_Memory.md`
(OCR And Smart Organization) and `BeamDocs_App_Flow.md` (Document Detail).

## Goal

Make recognized text readable, selectable, copyable and shareable without
inventing anything. Two stages: keep the structure the extraction already has,
then use the geometry the engines report to arrange a page for reading. No word
is added, no amount corrected, no missing value guessed. The original appearance
stays in the PDF preview.

Out of scope: font reconstruction, editable tables, DOCX, any change to the PDF
itself, and any new look for the panel. Processing stays local; neither text nor
geometry reaches a log.

## Stage 1 - lines, paragraphs and one text for every operation

Landed.

- `OcrStoredTextNormalizer` (`:domain:ocr`) replaces the whitespace flattening in
  `OcrWorkProcessor`: CRLF and lone CR become LF, trailing whitespace per line
  goes, runs of blank lines collapse to one, leading and trailing blank lines are
  dropped. Content and spacing inside a line are untouched.
- The existing `CanonicalOcrTextLayoutMapper` and `OcrViewerText` stay the single
  formatting path. A readable, non-empty canonical layout still wins; the stored
  flat text is the fallback.
- One newline between the lines of a paragraph, one blank line between paragraphs
  and between pages that carry text. No page headings are added to the copied
  text.
- Display, selection, "Copy all" and Share hand over the same string;
  highlights and the word count are computed against it.
- `OcrViewerText.prepare` runs on the default dispatcher through `produceState`.
  A document or layout change cancels the preparation in flight; the text on
  screen stays until its replacement is ready, so an unrelated metadata update
  neither blanks the panel nor drops the selection. Layout loading already
  happened in `DocumentDetailEnrichmentLoader`, after the document renders, so it
  never blocked the PDF preview.

Existing documents keep their stored layout, are not re-OCRed and are not written
during a read. A document holding only flattened text stays readable in the form
it has; paragraphs are not reconstructed from keywords.

## Stage 2 - positions and careful arrangement

Landed.

### Extraction and contracts

- `OcrExtractedTextBlock` and `OcrExtractedTextLine` carry optional `bounds`,
  `corners` and `angleDeg`; `OcrExtractionResult` carries
  `OcrExtractedPageGeometry` per page that reported one. Domain types only - no
  `Rect`, no `Point`.
- ML Kit boxes and corner points are carried over as reported, relative to the
  bitmap actually handed to recognition, so the page records that bitmap's size
  (`BITMAP_PX`). The high-resolution retry and the preprocessed fallback each
  carry their own geometry, so the winning result's geometry is what is stored.
- The PDF text layer keeps what the platform gives, in page points
  (`PDF_POINTS`). A fragment's bounds become a line's bounds only for a
  single-line fragment; a multi-line fragment leaves its lines without any. A page
  where nothing had bounds reports no coordinate space - which is what API 35
  does today, per `OcrNativeTextShapeInstrumentedTest`.
- The canonical layout's existing geometry fields are filled. Corners that sit
  exactly on their own box are not stored a second time. Older artifacts still
  decode and no Room table changed.
- Source order, the canonical text and its offsets are unchanged for Smart
  Organization. The new arrangement lives only in the read path.

### Presentation rules

`OcrReadingOrderPolicy` (`:domain:documents`, next to the mapper) is one pure
function from a canonical page to the paragraphs the viewer shows:

- Blocks are read down the page. A block spanning at least 60% of the width
  closes the section above it and stands alone.
- A section with two unambiguous columns - nothing crossing the middle, both
  sides non-empty, a gutter of at least 4% of the page width - is read left
  column to its end, then right.
- In a section without columns, two blocks alone at one height, one line each and
  not overlapping, are a label and its value: they join onto one line with a
  single space. No colon and no separator are added.
- Missing or out-of-page boxes, an unknown coordinate space, rotation past 5
  degrees, overlapping blocks or an unclear gutter leave the page in the order it
  was extracted. There is no global sort of lines by height: blocks are ordered,
  lines never are.
- Every source fragment appears exactly once, and highlight offsets are
  recomputed against the presented text because the mapper lays that text out and
  records where each line landed.

Documents stored before the geometry slice carry no boxes and read exactly as
they did. Nothing re-runs OCR, automatically or manually, for formatting.

## Verification

Run after every Android slice:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode kotlin
```

plus `git diff --check`.

Automated coverage added by this work:

- `OcrStoredTextNormalizerTest` - LF/CRLF/CR, blank-line runs, trailing spaces,
  Polish and German characters, whitespace-only input.
- `OcrWorkProcessorTest` - the stored text keeps its lines end to end.
- `OcrViewerTextTest` (already present) - missing and unreadable layout,
  multi-page order, one text for render, copy and share.
- `OcrCornerGeometryTest`, `CanonicalOcrLayoutBuilderGeometryTest` - geometry
  reaches the layout, nothing is invented, redundant corners are dropped.
- `NativePdfPageTextMapperTest` - single-line versus multi-line fragments, a page
  without any bounds, blank fragments, source order.
- `OcrReadingOrderPolicyTest` - one column, two columns, a header above columns,
  a label and its value, a three-block row, a multi-line neighbour, a narrow
  gutter, rotation, overlap, an out-of-page box, and that every extracted word is
  presented exactly once.
- `DetailOcrCoverageNoticeInstrumentedTest` now waits for the prepared text, so
  neither the notice nor its absence is asserted before the text exists.

## Open - device QA

Not run by the agent; it needs a phone and Rafael's own import:

1. Import the same synthetic invoice twice - once as a PDF with a text layer,
   once as a scan - and compare the panel against the PDF preview.
2. Open an existing document recognized before this branch and confirm it reads
   as it did.
3. Select across two paragraphs, copy, and paste somewhere to confirm the copied
   text matches what is on screen.
4. PL and DE, light and dark, font scale 100/150/200%.
5. Compare opening and scrolling a long recognized text before and after, to
   confirm the panel is not slower.
6. Check a two-column letter and an invoice with amounts specifically, since the
   reading order and the label/value join are what change there.
