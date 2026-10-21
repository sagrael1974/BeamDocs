# BeamDocs Light Mode - Slice 8 QA and Release Notes

**Status (docs audit 2026-10-21):** historical. The Soft Premium Paper light
mode was superseded by Quiet Professional on 2026-07-25.

Status: implementation QA handoff. This note closes the light-mode redesign
slice without changing document data, navigation, scan/import, billing or
privacy behavior.

## Scope

- Home and Foldery use the Soft Premium Paper token mapping.
- Saved-document cards use a white surface, standard border and restrained
  elevation; folder rows use the same surface and border without elevation.
- Shared navigation and Scan FAB remain an independent shell layer.
- Home's view-selector sheet now uses `BeamUi` spacing and `BeamRadius` rather
  than local geometry values.

## Component Contract

Use these primitives rather than recreating their visual rules in a screen:

| Component | Use it for | Contract |
| --- | --- | --- |
| `PremiumContentCard` | rich saved-document summaries | `BeamRadius.xl`, semantic surface/border/state layer, restrained document-card elevation |
| `PremiumRow` | dense folder and list rows | `BeamRadius.lg`, semantic surface/border/state layer, no elevation |
| `TonalSurface` | quiet supporting groups and utility surfaces | muted semantic surface; selected state uses the shared selected state layer |
| `SearchIconButton` | top-level search entry | 40dp visible affordance inside a 48dp target |
| `CompactPillControl` | compact sort and smart controls | slim visual pill inside a 48dp target; caller owns label and action semantics |

Do not pass local colors, radii or spacing to emulate these components. Map a
new semantic state through `BeamColors`, `BeamRadius` and `BeamUi` first.

## Release Verification Matrix

Before release, capture current screenshots on one device/resolution and compare
them with `docs/design/qa/light-mode-slice-0/`:

| Screen | Theme | Data states | Required checks |
| --- | --- | --- | --- |
| Home | light and dark | empty, one, two and many documents | card hierarchy, search/FAB placement, no clipping or ghost layer |
| Foldery | light and dark | empty, one and many folders | row hierarchy, smart rail, sort control, FAB and bottom-nav placement |
| Home and Foldery | light and dark | loading, error, disabled and selected where available | semantic state feedback; no color-only state signal |
| Home and Foldery | light and dark | Polish and German at 1.5x font scale | 48dp targets, readable labels and no overlap/overflow |

Dark screenshots are a regression guard: the redesign changes only light-mode
role mappings. Do not treat the screenshot comparison as proof of storage,
OCR, billing or navigation behavior.

## User-Facing Release Note

Light mode has been refreshed with clearer document and folder hierarchy,
lighter surfaces and more consistent controls. Your documents, folders and
navigation work exactly as before and remain stored locally on your device.
