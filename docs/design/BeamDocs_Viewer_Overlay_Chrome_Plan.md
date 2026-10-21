# Viewer Overlay Chrome - Implementation Plan

**Status (docs audit 2026-10-21):** superseded - do not implement. Parts landed
and were later removed (`BeamPageOverlaySurface` no longer exists); signing was
redesigned on 2026-09-14 (single surface), 2026-10-16 (signing sheet) and
2026-10-18 (Fill and Sign). Current contract: `BeamDocs_App_Flow.md` -> Sign
Document.

Original status: `planned` (see the audit status above).
Date: 2026-08-05
Scope: Detail viewer signing chrome + signature sizing policy
Branch base: `codex/document-viewer-flow`

Revision 2. Revision 1 was written from a screenshot read and contained three
claims that a code audit disproved. They are recorded under
"Corrected assumptions" rather than deleted, so the reasoning is auditable.

## Context

`DocumentDetailScreen` hosts a single shared PDF viewer. In-place signing is a
mode on top of it, not a separate screen: `signingMode` swaps the bottom slot
and adds on-page controls while `DetailPreviewPanel` stays the same instance.
`detailSigningBottomChromeHeight` (DocumentDetailScreen.kt:2826) encodes the
contract that the signing bottom slot reserves exactly the same height as the
OCR dock plus the action rail, so the viewer never resizes when the mode toggles.

A signing-mode QA screenshot surfaced three symptoms. After audit they resolve
into two real defects and one measurement.

1. **Overlay collision.** The signing hint chip (`Alignment.TopCenter`,
   DocumentDetailScreen.kt:1048) overlaps the page indicator
   (`Alignment.TopEnd`, DocumentDetailScreen.kt:1483). Both are absolutely
   positioned into the same band by different owners.
2. **Contrast.** On-page controls use `MaterialTheme.colorScheme.surface` with
   an `outlineVariant` border: `#FFFFFF` on a white rendered page with a
   `#D2D9E1` edge, roughly 1.3:1 against the 3:1 that WCAG 1.4.11 requires for
   UI component boundaries. In dark mode the same controls invert while the page
   bitmap stays white. The pattern is copy-pasted at five call sites across
   `feature/signatures` and `feature/document`.
3. **Signature size.** Measured from the screenshot against the page cell: the
   signature occupies 36.5% of page width and **49.8% of page height**. Both
   match the code exactly - see "Signature sizing" below. Width is not the
   problem; the height that width implies for this aspect ratio is.

## Corrected assumptions

Revision 1 asserted these. All three are false.

- **"The signature bitmap carries transparent padding, so the frame is ~2x the
  ink."** It does not. Both pipelines already trim. Drawn signatures go through
  `DrawnSignatureGeometry.buildPlan`, which fits a tight bbox over the sampled
  centerlines and adds exactly `MARGIN_RATIO = 0.04` of target width plus half a
  stroke width per side (~4.7% each side). Scanned/photographed signatures go
  through `SignatureRepository.cleanSignature` -> `trimLightMargins`
  (SignatureRepository.kt:350). The planned "slice 5a - trim transparent
  margins" was work already done, twice. It is deleted.
- **"Proportional scaling needs fixing."** It is already correct on every path:
  `panZoomLock = true` on the transform gesture, aspect-driven corner drag,
  and `signatureHeight = signatureWidth / bitmap.width * bitmap.height` in the
  overlay.
- **"`DetailPreviewPanel` needs a `topChromeStart` slot."** Over-engineered -
  see the slice 2 rationale below. Dropped.

## Decision

Three narrow changes plus one policy change.

1. Add `BeamPageOverlaySurface` in `core/ui` for chrome drawn on a PDF page
   bitmap, on a paper-locked palette, and migrate the five duplicated call sites.
2. Move the hint bar from `TopCenter` to `BottomCenter`, which removes the
   collision outright, and fix its icon and copy.
3. Tether the resize control to the selection frame instead of floating it over
   the page.
4. Make signature sizing height-aware, because `widthPercent` alone does not
   bound how much of the page a signature covers.

---

## Signature sizing - the actual defect

Defaults are `xPercent = 0.32f, yPercent = 0.72f, widthPercent = 0.36f`,
duplicated in `LoadSigningSessionUseCase.kt:64` and `SignDocumentUiState.kt:51`.

`SignatureScalePolicy` clamps width only (`MIN_WIDTH_PERCENT = 0.18f`,
`MAX_WIDTH_PERCENT = 0.62f`). Height is derived, never bounded:

```
heightPercent = widthPercent * pageAspectRatio / signatureAspectRatio
```

With A4 (`pageAspectRatio = 0.707`) that gives:

| signature aspect (w/h) | example | height at `widthPercent = 0.36` |
| --- | --- | --- |
| 4.0 | typical handwritten signature | 6.4% of page |
| 3.0 | compact signature | 8.5% |
| 1.0 | square monogram | 25.5% |
| 0.52 | the QA scribble in the screenshot | **49.8%** |

The screenshot measurement (36.5% width, 49.8% height) reproduces row four to
within measurement error. So `widthPercent = 0.36` is a **good** default for a
real signature - roughly 60mm x 15mm on A4 - and lowering it to 0.28 as
revision 1 proposed would make normal signatures too small while barely helping
the pathological case. The correct control is height.

### Policy change

In `SignatureScalePolicy`:

```kotlin
/** A signature line on A4 is ~15mm of 297mm. Target, not a cap. */
const val TARGET_HEIGHT_PERCENT = 0.055f

/** Hard bound for tall/narrow ink (monograms, vertical scribbles). */
const val MAX_HEIGHT_PERCENT = 0.30f

/** Distance kept from every page edge. */
const val SAFE_MARGIN_PERCENT = 0.04f
```

- **Default size becomes height-driven.** `widthPercent` for a new placement is
  `TARGET_HEIGHT_PERCENT * signatureAspectRatio / pageAspectRatio`, then clamped
  into `MIN_WIDTH_PERCENT..MAX_WIDTH_PERCENT`. Aspect 4.0 yields 0.311, aspect
  3.0 yields 0.233 - both realistic. Aspect 0.52 falls to the 0.18 floor,
  yielding 24.5% height instead of 49.8%.
- **`MAX_HEIGHT_PERCENT` is applied last**, after the width clamp, so it wins
  over `MIN_WIDTH_PERCENT` for genuinely pathological ink. In practice the floor
  already keeps the QA case under it; the cap exists so nothing worse gets
  through.
- **`clampPlacement` gains the safe margin.** It currently clamps to
  `0f..(1f - widthPercent)`, so a signature can sit flush against the page edge.
  Clamp to `SAFE_MARGIN_PERCENT..(1f - extent - SAFE_MARGIN_PERCENT)` on both
  axes, falling back to the unmargined range when the signature is too large for
  it. Every path - gesture, corner drag, nudge, restore - funnels through this
  function, so one change covers all of them.

### Implementation constraint

`signatureAspectRatio` is known as soon as the bitmap exists;
`pageAspectRatio` arrives asynchronously via `onPageAspectRatio` after layout
(SignDocumentScreen.kt:1596). The height-driven default therefore cannot be
computed in `LoadSigningSessionUseCase.DEFAULT_PLACEMENT`, which has neither.

Resolve by keeping the stored default as a width but recomputing it once, in the
ViewModel, on the first `onPageAspectRatio` for a placement the user has not yet
touched. Add an explicit `isUserPositioned: Boolean` to `SignaturePlacement` so
"not yet touched" is state, not inference - inferring it from equality with the
default would silently re-size a placement a user deliberately dragged back to
the default spot.

`MIN_WIDTH_PERCENT` and `MAX_WIDTH_PERCENT` keep their current values.

### Explicitly not attempted

"Never covers document text" cannot be guaranteed without per-page text-region
detection. When a signature field is detected the placement already follows it
(`SignDocumentViewModel.kt:286`); only the blind fallback (0.32 / 0.72) could be
improved, and that is a product-behaviour change needing its own evidence.

---

## Invariants

The acceptance floor for every slice.

- `detailSigningBottomChromeHeight` keeps its current value and meaning. Bottom
  chrome is out of scope.
- Detail in normal mode renders identically.
- The page indicator keeps its owner, its position, its
  `DetailPageIndicatorMaxWidth` (132.dp) cap, its `chromeAlpha` behaviour and
  `DetailPageIndicatorTraversalIndex = 1.5f`.
- `DocumentSharedTransition` / `documentSharedThumbnail` handoff on page 0 is
  untouched: no change to `pageOuterPadding`, `pageInnerPadding`, the
  `BeamRadius.xl` page container, or `DetailPreviewPanelMinHeight`.
- No new string key without all eight locales.

---

## Slice 1 - Paper palette + `BeamPageOverlaySurface`

Foundation. Nothing changes on screen.

### 1a. Extract palette instances

`core/ui/.../theme/BeamUi.kt:312-540`

`BeamColors.current` builds a `BeamPalette` inline in the getter, so every read
allocates a large data class. Extract both branches to top-level private vals
and have the getter select between them.

```kotlin
private val BeamPaletteLight = BeamPalette(isDark = false, /* … values moved verbatim … */)
private val BeamPaletteDark = BeamPalette(isDark = true, /* … values moved verbatim … */)

object BeamColors {
    val current: BeamPalette
        @Composable @ReadOnlyComposable
        get() = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) {
            BeamPaletteDark
        } else {
            BeamPaletteLight
        }

    /**
     * Palette for chrome drawn on top of a rendered PDF page. The page bitmap is
     * white in both themes, so this chrome must not follow ThemeMode.
     */
    val onPaper: BeamPalette get() = BeamPaletteLight
}
```

Values are moved wholesale, never retyped. The removed allocation is a side
benefit, not the justification.

### 1b. New component

New file `core/ui/.../components/BeamPageOverlaySurface.kt`

```kotlin
@Composable
fun BeamPageOverlaySurface(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(
        horizontal = BeamUi.space12,
        vertical = BeamUi.space8
    ),
    content: @Composable RowScope.() -> Unit
)
```

- `color = BeamColors.onPaper.surfaceHighest` (`#DDE3EA`)
- `contentColor = BeamColors.onPaper.text` (`#17202B`)
- `border = BorderStroke(BeamUi.borderThin, BeamColors.onPaper.outline)` (`#AEB9C6`)
- `shadowElevation = BeamElevation.raised` (2.dp) - required, not decorative:
  `#DDE3EA` on white is ~1.15:1, so the shadow carries the separation
- `shape = RoundedCornerShape(BeamRadius.pill)`
- `onClick == null` renders a non-clickable `Surface` (no ripple, no
  `Role.Button`)

### Verification

- `:core:ui` tests green, `LightModePaletteContractTest` in particular
- Preview over white and over `#F5F7FA`, in both themes, confirming the surface
  is identical in both
- No consumer yet, so no screenshot delta anywhere

---

## Slice 2 - String unification

Revision 1 planned a `topChromeStart` slot in `DetailPreviewPanel` here.
**Dropped.** Once the hint bar moves to the bottom (slice 3) the only remaining
top-band elements are the signature source button (`TopStart`, ~32dp) and the
page indicator (`TopEnd`, capped at 132.dp). On the narrowest supported width
(320dp minus `space20` padding either side = 280dp) they cannot meet, at any
font scale, because the indicator is width-capped. A slot with one consumer and
no collision to prevent is exactly the speculative abstraction
`BeamDocs_Development_Rules.md` forbids. Revisit if a second top-band overlay
ever lands.

Note for that future: `DetailPageIndicator` renders inside the `else ->` success
branch (DocumentDetailScreen.kt:1483), not unconditionally - any hoisting must
preserve that, or the indicator will appear over loading and error states.

What remains is real and independent:

**One indicator, two strings.** `pdf_viewer_page_indicator` = `%1$d von %2$d`
(core/ui values-de:89) and `signature_page_indicator` = `Seite %1$d von %2$d`
(:58). Now that the viewer is shared, adopt `Seite %1$d von %2$d` for both and
retire the short key across all eight locales. Gate: the longer form must fit
`DetailPageIndicatorMaxWidth` (132.dp) at fontScale 2.0 in German and Polish; if
it does not, standardise on the short form for both rather than branching by
mode.

**Duplicate key.** `save_signed_copy` is defined in both
`app/.../values/strings.xml:428` and `core/ui/.../values/strings.xml:516`, in all
eight locales. Delete the `app` copy; the consumer resolves the `core/ui` one.

### Verification

- Indicator text correct in both modes, all eight locales
- No clipping at fontScale 2.0 in `de` and `pl`
- Lint `MissingTranslation` and `UnusedResources` clean

---

## Slice 3 - Hint bar

`feature/document/.../detail/DocumentDetailScreen.kt:1048-1075`

### Placement

The bar stays a sibling in the outer `Box` and changes from
`Alignment.TopCenter` to `Alignment.BottomCenter`. **Do not route it through
`pageOverlay`** - that slot is invoked per page inside the pager
(`PdfWorkspaceContent`), so a viewport-level hint would render against the page
cell and could briefly double during a swipe. The existing `SignatureOverlay`
call site guards against this with
`pageIndex == previewPdfStateWithHandoff.visiblePage`; a viewport-anchored bar
should simply not be per-page in the first place.

```kotlin
BeamPageOverlaySurface(
    onClick = { onRequestPageScroll(lastPageIndex) },
    modifier = Modifier
        .align(Alignment.BottomCenter)
        .padding(bottom = BeamUi.space12)
) {
    Icon(BeamIcons.ChevronDown, contentDescription = null, Modifier.size(BeamUi.iconSm))
    Spacer(Modifier.width(BeamUi.space8))
    Text(
        text = stringResource(R.string.signature_go_to_last_page),
        style = MaterialTheme.typography.labelLarge,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}
```

Wrap in `AnimatedVisibility(fadeIn() + slideInVertically { it })` on `BeamMotion`
durations; without it the bar flickers on every page change.

Migrate the signature source button (`TopStart`, DocumentDetailScreen.kt:1010)
to `BeamPageOverlaySurface` in the same slice - same defect, same fix, and it
stays where it is.

### Copy

`BeamIcons.Info` -> `BeamIcons.ChevronDown`. `Info` signals information, not
navigation, and is already the trust-line icon in `SignatureActionBar`
(SignDocumentScreen.kt:505) - two meanings, one glyph, one screen.

New key `signature_go_to_last_page`, replacing the question form (the current
string asks a question while the tap performs an action). Retire
`signature_sign_on_last_page` in all eight locales once unreferenced.

| locale | value |
| --- | --- |
| `values` | Go to last page |
| `-de` | Zur letzten Seite |
| `-pl` | Przejdź na ostatnią stronę |
| `-es` | Ir a la última página |
| `-fr` | Aller à la dernière page |
| `-it` | Vai all'ultima pagina |
| `-nl` | Naar laatste pagina |
| `-pt` | Ir para a última página |

### Verification

- `scan_5p.pdf` pages 1-4 show the bar, page 5 does not; tap scrolls to page 5
- Rapid swipe 1 -> 5: never two bars on screen
- `native_2p.pdf` page 2: absent
- fontScale 2.0: one line, ellipsised, 48dp target intact
- Page indicator unobstructed on every page (the original defect)

---

## Slice 4 - `SignatureHandleBar`

Confined to `feature/signatures`. Independent of 1-3 except for the
`BeamPageOverlaySurface` dependency.

`SignDocumentScreen.kt:1730-1750` positions `SignatureResizePill` with bespoke
flip-above/below and horizontal clamp maths, landing it over document text mid
page. Anchor it to the top-right of the selection frame instead, so it reads as
part of the selected object.

- Merge `SignatureResizePill` into a `SignatureHandleBar` tethered to the frame
- Migrate to `BeamPageOverlaySurface`
- Replace `Text("−")` / `Text("+")` (:1000, :1004) with `Icons.Rounded.Remove` /
  `Icons.Rounded.Add` at `BeamUi.iconMd` (20.dp) - the glyphs have mismatched
  optical weight and baseline
- Keep 48dp targets and existing `contentDescription`s: they are the visible
  form of the WCAG 2.5.7 non-drag alternative
- Delete the flip/clamp block once anchoring makes it dead

These are **not** zoom controls - `zoomEnabled = !signingMode` disables page zoom
in this mode entirely, and `−`/`+` resize the signature by
`RESIZE_STEP_PERCENT = 0.02f` of page width. A percentage-zoom affordance would
be wrong, and re-docking the controls to the screen bottom would reverse the
deliberate move to object-tethered controls (DocumentDetailScreen.kt:1045).

Optional, decide during implementation: a third `×` to remove the placed
signature. There is currently no way out of a bad placement without leaving
signing mode. If its undo story is not cheap, split it out rather than inflating
this slice.

### Verification

- `SignaturePlacementPdfMappingTest`, `DrawnSignatureGeometryTest`,
  `SignatureNormalizationTest`, `StrokeWidthPolicyTest` green - PDF geometry
  untouched by this slice
- Manual: signature at top edge, bottom edge, min and max width - bar stays
  on-page and attached
- Signed output from `scan_signature_line.pdf` byte-identical to pre-change

---

## Slice 5 - Height-aware sizing and safe margin

The only slice that changes what gets written into the PDF. Sequenced last and
kept separate so it is reviewable without layout noise in the diff.

Implements the policy in "Signature sizing" above:

1. `TARGET_HEIGHT_PERCENT`, `MAX_HEIGHT_PERCENT`, `SAFE_MARGIN_PERCENT` in
   `SignatureScalePolicy`
2. `clampPlacement` applies the safe margin on both axes
3. Height cap applied after the width clamp so it always wins
4. `isUserPositioned` on `SignaturePlacement`; ViewModel recomputes the default
   width once on first `onPageAspectRatio` when it is false
5. De-duplicate the default literal between `LoadSigningSessionUseCase.kt:64` and
   `SignDocumentUiState.kt:51`

`SignaturePlacement` is `Serializable` and persisted through `SavedStateHandle`.
Adding a field changes the serialized shape - give `isUserPositioned` a default
of `false` and verify restore from a placement saved by the previous build.

### Verification

- New: aspect 4.0 / 3.0 / 1.0 / 0.52 each produce the height in the table above
- New: placement at `xPercent = 0f` clamps to `SAFE_MARGIN_PERCENT`
- New: a signature wider than `1 - 2 * SAFE_MARGIN_PERCENT` still clamps into
  the page instead of producing an empty range
- New: `MAX_HEIGHT_PERCENT` wins over `MIN_WIDTH_PERCENT`
- Process-death restore of a placement written by the previous build
- Signed-output baselines regenerated for `scan_signature_line.pdf` and
  `native_2p.pdf`, diffed deliberately, never accepted blind

---

## Out of scope

- Bottom-chrome plane unification across both modes (own plan; touches
  `detailSigningBottomChromeHeight`)
- CTA height 64dp -> 56dp, trust-line typography, the `check` icon on the save
  CTA - all bottom chrome
- Rewording the German trust line to drop the article ("Original bleibt
  unverändert"). Reviewed and rejected: `Das Original bleibt unverändert` is the
  grammatical full sentence; the article-less form reads as headline German
- Smarter fallback placement when no signature field is detected - product
  behaviour, needs its own evidence
- `asImageBitmap()` / `offset {}` recomposition fixes in `SignatureOverlay`
  (SignDocumentScreen.kt:1603, :1679) - performance, not layout; fold into
  slice 4 only if free

## Risks

| Risk | Mitigation |
| --- | --- |
| Palette extraction changes a colour by transcription error | Values moved wholesale, never retyped; `LightModePaletteContractTest` covers the light branch |
| Paper-locked palette misapplied to container-level chrome | Component KDoc states "on the page bitmap only"; the page indicator sits over the container and is explicitly excluded |
| `SignaturePlacement` field breaks `SavedStateHandle` restore | Default `false`; explicit cross-build restore test in slice 5 |
| Height-aware default fires on a user-positioned placement | `isUserPositioned` is explicit state, not inferred from equality with the default |
| `ColorMigrationGuardTest` asserts on file contents by path | It asserts on named screens only; the new `core/ui` component is not listed. Re-run after slice 1 |

## Sequencing

1 -> 3 land together: slice 1 alone ships dead code, slice 3 alone leaves the
contrast defect. Slice 2 is independent (strings only). Slice 4 needs slice 1.
Slice 5 last and alone.

## Non-findings from QA review

Checked and dismissed; recorded so they are not re-raised.

- **Mixed languages on the signing screen.** `scan 5p` is the document title
  derived from the `qa/signatures/scan_5p.pdf` fixture filename - user data, not
  localizable. `Scanned document — page 1 of 5` is text baked into that
  synthetic test PDF and rendered as page content. The page indicator is already
  localized (`%1$d von %2$d`); it appeared clipped only because of the overlay
  collision that slice 3 removes.
- **"Zoom controls overlap the selection."** There are no zoom controls in
  signing mode - see slice 4.
- **Transparent padding in the signature bitmap.** Already trimmed in both
  pipelines - see "Corrected assumptions".
