# Mobile Design Mode

Use this reference when creating or refining mobile app designs, especially Android-style framed previews and clickable design canvases.

## Operating Mode

When the user asks for a mobile design, prefer producing a local preview artifact, not only prose. The preview should be useful for visual judgment and interaction.

Minimum useful preview:

- One or more phone-sized screens.
- Realistic status/navigation bars or a device frame when useful.
- Real product copy and sample data.
- Clickable controls for the main interaction states.
- Enough state to test selection, tabs, sheets/dialogs, or key actions.

When the user says they want to click it, start a local server and open it in the browser. Report the local URL.

## Canvas Interaction Pattern

For multi-screen design work, build a canvas rather than a flat page:

- A top-level canvas contains named sections and artboards.
- Each mobile screen sits in a phone frame with a concise label.
- Clicking a screen or expand icon should open a larger focused view when feasible.
- Each artboard should expose a small action menu when feasible:
  - export PNG
  - export HTML
  - duplicate/create variant
  - delete
- Keep previous directions visible as `v1`, `v2`, `v3` when iterating, so the user can compare instead of losing context.
- Include design-system boards: light palette, dark palette, typography, components, and app icon readability.

If full export functionality is too much for the task, implement the menu visually and make at least the expand/focus interaction work. Prefer honest partial functionality over silently pretending exports work.

## Mobile Sizing

Design for these common checks:

```text
Compact Android: 360 x 800
Modern Android: 390 x 844
Large Android: 412 x 915
```

Inside phone frames:

- Status bar: about 24px.
- App/header row: 48-64px depending on density.
- Bottom navigation: 64-80px.
- Sticky bottom CTA area: 72-96px including safe padding.
- Minimum interactive target: 44px, preferably 48px.
- Body copy: normally 14-16px.
- Metadata: normally 11-13px only if contrast is strong.
- Primary title inside app surfaces: 20-28px, not hero-scale unless it is a true first-run screen.

## Layout Rules

- Build from the edges inward: safe areas, app bars, bottom actions, then scroll content.
- Keep one scroll container per screen whenever possible.
- Add bottom padding equal to sticky action height plus spacing.
- Use explicit `gap`; avoid relying on inline whitespace.
- Use `min-width: 0` on flex children containing text.
- Use `max-lines`, ellipsis, or wrapping for filenames, document titles, chips, and long translated labels.
- Use stable dimensions for repeated rows, chips, icon buttons, thumbnails, and bottom bars.
- Keep chips compact visually, but place them inside a safe touch target.
- Use sheets/menus for overflow actions rather than squeezing too many buttons into one row.
- Never let a row or card extend outside the phone viewport. Horizontal clipping is a blocking QA failure unless it is an intentional scroll area.
- If a section has three compact statistic cards and the third is clipped, convert it to a 2-column wrapping grid or an intentional scroll row.
- If a search placeholder or action-card title is clipped, shorten the copy or use proper one-line ellipsis inside the input/card.
- If document titles are clipped by trailing metadata/actions, use `minmax(0, 1fr)`, `min-width: 0`, and one/two-line truncation.

## CSS Guardrails For HTML/React Previews

Use these guardrails or their equivalent in every mobile preview:

```css
* {
  box-sizing: border-box;
}

.phone-screen {
  width: 100%;
  max-width: 100%;
  overflow: hidden;
}

.scroll-content {
  overflow-y: auto;
  overflow-x: hidden;
  padding-bottom: var(--sticky-bottom-space, 96px);
}

.text-flex-child {
  min-width: 0;
}

.one-line {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.two-line {
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.stats-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px;
}

.chip-row {
  display: flex;
  gap: 8px;
  overflow-x: auto;
  padding-inline: 16px;
  scrollbar-width: none;
}
```

Use fixed-width rows only when the content is guaranteed to fit at 360px.

## Proportion Rules

- A mobile screen should have a clear content hierarchy at first glance: header, primary content, secondary controls, action area.
- Avoid making every card the same visual weight.
- Prefer document/list productivity density over oversized marketing composition.
- Use whitespace as grouping, not as empty filler.
- Large preview areas should be balanced with compact metadata and action rows.
- For scanner apps, camera/preview areas can dominate; management screens should be denser and more scannable.

## Interaction Rules

Represent expected mobile states:

- selected / unselected
- pressed / active
- disabled
- loading / processing
- empty result
- error or destructive confirmation
- bottom sheet or dialog
- multi-select action bar when relevant

Use fast transitions, usually 150-250ms. Avoid theatrical animation unless the product domain calls for it.

## Verification Checklist

Before final delivery:

1. Open the local preview.
2. Check at least one narrow and one tall mobile viewport.
3. Click through the intended controls.
4. Inspect for console errors.
5. Look for overlap around:
   - numbered steps
   - chips and badges
   - file names
   - bottom nav / sticky CTA
   - top bars
   - card metadata
   - statistic tiles
   - search placeholders
   - import/action cards
   - overflow menus
6. Fix structural causes: wrapping, gap, flex basis, min-width, row/column layout, stable height, scroll padding.
7. Recheck after fixes.

## Delivery

Tell the user:

- What artifact was created or changed.
- The local URL or file path.
- Which screens/interactions are clickable.
- What mobile viewports were checked.
