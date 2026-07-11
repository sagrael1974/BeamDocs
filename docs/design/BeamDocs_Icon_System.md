# BeamDocs Icon System

Status: Slices 1a-4 foundation and migrations through technical/directional
icons. This document defines vector geometry and usage ownership; screens own
tint, sizing, state, touch targets and motion.

## Public API and ownership

- Public API is flat and semantic: `BeamIcons.Folder`, `BeamIcons.FolderPlus`
  and `BeamIcons.MoreVertical`.
- Files are organized internally by domain under `core/ui/icons/`; callers do
  not consume those domain objects directly.
- Geometry variants are named only when their path differs, for example
  `BeamIcons.FolderSelected`. Tint, surface, size, touch target and animation
  are component responsibilities, never icon responsibilities.
- Bottom navigation also has active optical variants for its own selected
  state. They keep the same semantic glyph and 24dp viewport, but use the
  selected 2.0dp stroke required by the nav contract.
- `MoreVertical` is for a list/card item's overflow action. `MoreHorizontal`
  is reserved for toolbar overflow.
- Processing has one icon geometry. Components communicate OCR with a
  badge/status, and import or backup with a subtle overlay or motion.
- Directional horizontal icons (`Back`, `Forward`, `ChevronLeft`,
  `ChevronRight`) use vector auto-mirroring so RTL behavior stays at the icon
  boundary instead of being reimplemented by every caller. Vertical chevrons,
  `Close`, `Check`, `Filter`, `Sort`, `Reorder` and `Selection` are direction
  neutral.

## Geometry contract

- All icons use a 24 x 24 viewport and a 2dp keyline.
- Outline paths use rounded caps and joins. The nominal inactive stroke is
  1.8dp; bottom-navigation selected treatment uses a 2.0dp optical stroke in
  its component-level selected geometry.
- Preserve at least 1.5dp between independent paths at 24dp. Add a dedicated
  compact path when that gap would be under 1.0dp at 16dp.
- Bottom navigation owns a fixed 24dp slot. Inactive icons render at 20dp with
  1.8dp stroke; active icons render at 22dp with 2.0dp stroke. Labels must not
  be repositioned by icon size.

## Contextual size contracts

| Context | Icon / visual container |
| --- | --- |
| Folder row | `Folder` 20dp / 34dp container |
| Empty state | `FolderPlus` 24dp / 48dp container / 14dp radius |
| New-folder row | `FolderPlus` 20dp / 36dp container |
| Bottom navigation | 20dp inactive or 22dp active inside a 24dp slot |
| Backup / restore / privacy rows | Storage icon 20dp in the component-owned row slot |

## Slice 4 technical semantics

- `Back` and `Forward` represent history/page movement and mirror in RTL.
- `ChevronLeft` and `ChevronRight` are compact directional affordances for rows,
  sheets and disclosure controls; they mirror in RTL.
- `ChevronUp` and `ChevronDown` are expansion/collapse affordances and do not
  mirror.
- `Add` starts a generic add/create action. `External` represents opening an
  external surface and mirrors in RTL.
- `Close` dismisses a temporary surface or mode. `Copy` represents copying
  visible text/content into the clipboard. `Check` confirms selection or a
  completed choice; callers still provide labels/content descriptions.
- `Sparkle`, `Theme`, `Language`, `Bug`, `Info` and `Policy` are utility
  settings/status affordances. They exist to keep production source free of
  Material Icons without giving settings screens private icon APIs.
- `Filter`, `Sort`, `Reorder` and `Selection` are utility controls. They do
  not encode selected/active state in the vector; components provide state
  structure and accessibility labels.

## Preview catalogue

`BeamIconPreviews.kt` renders the foundation set at 16, 20 and 24dp in light
and dark themes. Its samples cover primary, secondary, disabled, active and
inactive treatment without encoding these treatments into the vectors.

## Storage and privacy semantics

- `Backup` and `Restore` share the archive silhouette; arrow direction is the
  only geometric distinction. This keeps rare storage actions recognizable.
- `Archive` identifies local storage without suggesting cloud sync.
- `Lock` represents secured or enabled App Lock. `Unlock` is reserved for the
  explicit authentication action; neither vector encodes state through tint.
