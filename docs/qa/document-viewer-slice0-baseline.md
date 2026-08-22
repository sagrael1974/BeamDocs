# Document Viewer Flow — Slice 0 baseline

**Captured:** 2026-07-15
**Branch:** `codex/document-viewer-flow`
**HEAD:** `fed46c7fb4c954b42f340c4692a1ed32b0362460`
**Build:** current dirty debug worktree; no product behaviour was changed for
this baseline.

## Worktree boundary

The worktree already contains uncommitted Document Viewer work and unrelated
search tooling changes. Slice 0 must not stage, reformat, revert or otherwise
combine those changes. The baseline is therefore an observation point for the
current worktree, not a clean-HEAD comparison.

## Runtime artefacts

The device flow Start -> Detail -> OCR -> Detail -> Start was captured on the
connected Android 16 device (`A065`, serial `7280e13d`). Private video and
frame-stat artefacts are deliberately stored outside the repository at:

`C:\tmp\beamdocs-document-viewer-slice0-20260715`

- `before-flow-device-default-fps.mp4`
- `gfxinfo.txt`
- `gfxinfo-framestats.txt`

The installed `screenrecord` implementation does not expose a frame-rate
option, so the video is a device-default-frame-rate reference, not a verified
60 FPS capture. The next QA pass must use a 60 FPS-capable recorder before a
motion-quality gate can pass.

The single cold-flow `gfxinfo` sample reports 12 rendered frames with 7 janky
frames; it is diagnostic only and must not be treated as a performance
regression measurement.

## Shared-transition diagnosis

### Current keys

The active source identity is constructed from:

```text
documentId + sourceItemKey (`home-document-{documentId}`)
```

`DocumentTransitionOrigin` is recorded in
`app/.../navigation/AppDestinations.kt` before navigation. The source and
destination both obtain their key through `DocumentTransitionCoordinator` and
`DocumentSharedTransitionContext`.

### Bounds that currently participate

| Area | Current attachment | Finding |
| --- | --- | --- |
| Entire Start card | `HomeDocumentCard` -> `PremiumContentCard` | `documentSharedContainer()` applies `sharedBounds` around the full card. This subtree contains the title, date and metadata. |
| Card thumbnail | `BeamThumbnail` | A nested `documentSharedThumbnail()` also applies `sharedBounds`. |
| Detail workspace | `DetailPreviewPanel` container | `documentSharedContainer()` applies `sharedBounds` to the full preview workspace. |
| PDF page | `PdfViewerRoute` page surface | `documentSharedThumbnail()` is enabled only for a thumbnail-handoff cache hit. |
| Detail action row | Outside the Detail preview modifier | Not directly shared, but it remains concurrently visible while the full-card/container transition runs. |
| Bottom navigation / FAB | App shell outside Detail | Not shared, but current NavHost composition allows it to remain in the same frame as Detail chrome. |

**Root cause of scaled text/metadata:** the `sharedBounds` attached to the
entire `PremiumContentCard` in
`feature/document/.../ui/list/home/HomeDocumentRow.kt` includes all text and
metadata descendants. The matching `documentSharedContainer()` is also placed
around the full Detail preview workspace in
`feature/document/.../ui/detail/DocumentDetailScreen.kt`.

## NavHost transitions

`BeamDocsAppNavHost` is wrapped in `DocumentsSharedTransitionHost` in
`app/.../navigation/AppDestinations.kt`. The `DOCUMENTS` and
`DOCUMENT_DETAIL` destinations do not define explicit `enterTransition`,
`exitTransition`, `popEnterTransition` or `popExitTransition`. `PDF_VIEWER`
only disables its pop transitions. Consequently the shared-transition container
and normal navigation/shell composition have no single owner for the
list/detail chrome lifecycle.

## Required next-slice direction

Slice 1 must remove the full-card `documentSharedContainer()` attachment and
use a Detail-only fade fallback. Slice 2 must replace the current structural
container key with a thumbnail-only contract whose source identity also
distinguishes source back-stack entry and source item instance.

## Privacy note

This report intentionally excludes document labels, OCR text, paths, URIs,
screenshots and recording frames. The private reference video is outside Git
and must be deleted after the transition QA series.
