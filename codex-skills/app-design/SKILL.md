---
name: app-design
description: Create or refine premium app design concepts, design systems, mobile/web screens, Android/iOS frames, React/HTML design canvases, and UI direction from real product context, screenshots, existing code tokens, brand colors, and reference artifacts. Use when the user asks for @app-design, app UI design, visual redesign, design canvas, high-fidelity mockups, screen variants, design-system extraction, or BeamDocs-style app screens.
---

# App Design

## Purpose

Act as a product-focused app design agent. Create polished, usable designs from real context rather than generic visual guesses. Favor complete flows, design tokens, and production-aware UI decisions over decorative mockups.

When the user asks for a design artifact, do not stop at written advice. Build or update a local, clickable preview whenever feasible, open it in the browser when the user asks to see/click it, and verify it visually.

Use `references/design-principles.md` as the general design rulebook for strategy, color, typography, layout, components, mobile, accessibility, iteration, and implementation hygiene.

## Core Workflow

1. Understand the product before drawing.
   - Identify the app, audience, platform, main jobs, existing brand, current UI constraints, and requested scope.
   - Ask concise questions only when missing context would materially change the result. If the user provides screenshots, code, tokens, or reference files, inspect them first.

2. Extract the real visual system.
   - Read available theme/token files, CSS, screenshots, Figma/HTML/JSX exports, or attached mockups.
   - Use existing colors, typography, spacing, radius, surfaces, icon style, and component behavior unless the user explicitly asks for a new direction.
   - Do not invent a new brand palette when real tokens exist.

3. Define the design system before screens.
   - State the palette, type scale, spacing scale, radius scale, elevation/shadow levels, icon style, and component vocabulary.
   - Keep the system compact: one primary color, one or two accents, neutrals, and semantic success/warning/error.
   - Use accessibility-safe contrast and mobile touch targets.

4. Build actual app surfaces.
   - Prefer a usable first screen or flow, not a marketing landing page.
   - Use real product copy and realistic data. Avoid lorem ipsum and decorative filler statistics.
   - For mobile apps, present screens in Android or iOS frames when useful.
   - For design exploration, use a canvas with multiple screens or variants side by side.
   - Make the preview interactive enough to judge the design: tabs switch, segmented controls select, buttons show pressed/disabled states, sheets/dialogs open, and key flows have at least lightweight state.

5. Verify before delivery.
   - Open the output in a browser when possible. If the user says they want to click, inspect, preview, or view the app/design locally, start a local static/dev server and provide the URL.
   - Check console errors, text clipping, tap target size, contrast, layout overlap, and intended viewport sizes.
   - Take or inspect screenshots at mobile widths. If any non-intentional clipping is visible, treat the design as not finished.
   - Iterate until the result is visually coherent.

## Local Preview Mode

When the user mentions a clickable preview, local browser view, design canvas, or says they want to click through the design:

1. Create or update a local HTML/React preview in the workspace or an agreed output folder.
2. Prefer reusing `assets/beamdocs-concept/design-canvas.jsx` and `android-frame.jsx` for mobile design canvases when appropriate.
3. Build it as a design workspace, not a single screenshot, when the task involves multiple screens or exploration.
4. Start a local server when needed, then open the URL with the Browser plugin if available.
5. Keep the preview self-contained enough that it can be reopened later.
6. Tell the user the URL and what interactions are implemented.

For static HTML that works directly, a file path is acceptable. For React/Vite or module-based previews, use a dev/static server.

## Design Canvas Requirements

When creating a full design concept, use a canvas/artboard model similar to product design tools:

- Show named sections such as `Design system`, `Light theme`, `Dark theme`, `Flow`, `v1`, `v2`, or `Exploration`.
- Place mobile screens as separate artboards/phone frames with labels like `01 · Home`, `02 · Scan`, `03 · Detail`.
- Make each artboard clickable or expandable to a focused/fullscreen view when feasible.
- Add an overflow/menu action per artboard or section when feasible:
  - download/export PNG
  - download/export HTML
  - duplicate or create variant
  - delete/remove from canvas
- Allow variant comparison. If the first direction is not liked, create `v2` beside or below `v1` rather than overwriting the prior direction unless the user asks.
- Include zoom/pan or at least a spacious scrollable layout for comparing screens.
- Keep a visible version note such as `v1`, `v2`, platform, viewport size, and date/month where useful.
- Use drag/reorder behavior only if it can be implemented cleanly; otherwise preserve clean visual ordering and labels.

For BeamDocs-style concepts, a good canvas usually contains:

- Design-system artboard with color palette, typography, components, spacing/radius, and interaction states.
- Light palette and dark palette swatches with hex codes.
- App icon/readability check in multiple sizes, e.g. 96px launcher, 64px settings, 40px list, 24px status.
- Six core app screens in Android frames.
- Optional dark-theme subset for Home, Detail, Paywall, or the screens most affected by dark mode.
- A short change log explaining what changed between `v1` and `v2`.

## Mobile Design Method

Design mobile screens from physical constraints first:

- Start with a concrete viewport, usually 360x800, 390x844, and 412x915 for Android-style phones.
- Reserve status bar, navigation bar, app bar, sticky bottom actions, and safe bottom padding before laying out content.
- Use a 4/8px spacing rhythm and keep repeated UI elements on stable dimensions.
- Keep touch targets at least 44px visually and 48dp for Android/Compose-aligned work.
- Put primary actions in thumb-reachable places: bottom FAB, bottom bar, sticky CTA, or first screen action area.
- Avoid desktop density on mobile. One primary job per screen; secondary actions can live in sheets, menus, or compact rows.
- Use `min-width: 0`, `flex-wrap`, `overflow: hidden`, `text-overflow: ellipsis`, and explicit gaps so long Polish/German labels do not collide.
- Set card/list row heights deliberately. Dynamic content may wrap vertically, but it must not resize controls unpredictably.
- Prefer compact lists for productivity apps: thumbnail, title, metadata, status chip, trailing action.
- Use larger scale only where it supports orientation, not as decoration.
- Never let important content be clipped by the phone frame. If a row is wider than the viewport, redesign it before delivery.
- For horizontal statistic cards, action chips, or tabs, choose one deliberate pattern:
  - 2-column wrapping grid,
  - horizontal scroll with visible affordance and `overflow-x: auto`,
  - smaller cards with shorter labels,
  - or a single stacked list.
- For document rows, long titles must use `min-width: 0` plus one or two-line truncation; metadata and status chips must remain visible.
- Avoid placing a long primary action label in a fixed-width row beside an icon unless the text can wrap or truncate cleanly.
- Do not hide the right side of cards, buttons, menus, or statistic tiles outside the device viewport.

Before delivery, inspect at least one narrow mobile viewport and one taller phone viewport. If the design is a canvas of framed phones, check that each frame still fits and that text inside frames does not overlap.

## No-Clipping Rules

Treat clipped mobile UI as a blocking defect. Do not deliver a design preview with visible truncation caused by layout overflow, except intentional text ellipsis inside a bounded text element.

Check these common failure points:

- Top bars with title + subtitle + two icons.
- Dashboard statistic cards in a row.
- Search bars with long placeholder text.
- Filter chips with Polish/German labels.
- Import/action cards with icon + long title + subtitle.
- Document list rows with long file names.
- Paywall feature tables.
- Bottom navigation labels.
- Overflow menus near the phone edge.

Required fixes:

- Add `box-sizing: border-box` globally.
- Make every phone screen use `width: 100%`, `max-width: 100%`, and no horizontal page overflow.
- Add `min-width: 0` to flex/grid children that contain text.
- Use `overflow-wrap: anywhere` only for fallback; prefer product-quality shorter copy or ellipsis.
- Use `white-space: nowrap` only for tiny labels that fit; otherwise allow wrapping or ellipsis.
- Use `grid-template-columns: repeat(2, minmax(0, 1fr))` for compact statistic tiles on narrow phones instead of 3 clipped columns.
- Give horizontal chip rows `overflow-x: auto`, `scrollbar-width: none`, and padding so the last chip can be fully scrolled into view.
- Add bottom padding to scroll areas behind sticky controls.

If screenshot QA reveals clipping, fix the component and re-open/recheck the preview before final response.

## Screenshot Verification

For local browser previews, verify with real screenshots rather than trusting the DOM:

- Capture or inspect the design at 360px-wide and 390px-wide mobile sizes when possible.
- Scan the screenshot visually for cut-off right edges, hidden third cards, cropped labels, clipped menus, and bottom content hidden behind sticky controls.
- If using a framed canvas, check both the whole canvas and an expanded/focused phone screen.
- Do not final-answer until visible clipping has been fixed or explicitly called out as an intentional horizontal scroll interaction.
- In the final response, mention the checked viewport(s) and any known limitation.

## Visual QA Checklist

Use this checklist before final delivery:

- No overlapping text, controls, badges, numbered steps, or bottom bars.
- No horizontally clipped cards, chips, rows, search placeholders, titles, or menu panels.
- Buttons and chips have stable height and enough internal padding.
- Long labels wrap or truncate intentionally.
- Primary CTA is visually obvious, but not repeated in conflicting places.
- Secondary actions are available without competing with the main action.
- Contrast is readable for small metadata and disabled states.
- Empty, loading, selected, error, and multi-select states are represented when relevant.
- Screen content is not hidden behind sticky bottom actions.
- The design still works in German/Polish length assumptions.
- Browser console has no errors for the design preview.

## Design Standards

- Use grid/flex layouts with explicit gaps. Prefer an 8px rhythm.
- Keep text readable: mobile body text should generally stay at 14px or above.
- Use hierarchy through size, weight, grouping, and spacing before relying on color.
- Use subtle off-whites and near-blacks instead of pure white/black only when they fit the existing brand.
- Limit accents. Do not use five competing colors in one UI.
- Use real icon libraries or established component icons. Do not use emojis as product icons.
- Provide hover, active, selected, disabled, loading, empty, and error states when relevant.
- Keep transitions fast and calm, usually 150-250ms.
- Prefer practical workflows over flashy static screens.
- If a layout issue appears in a screenshot or verifier result, fix the actual structure: add gap, wrap, stable sizing, min-width, overflow handling, or row/column separation. Do not patch it with arbitrary one-off margins unless that is the real component need.
- Use semantic component names and tokens: `PrimaryAction`, `DocumentCard`, `surface`, `primary`, not `BlueButton` or magic hex values inside components.
- Design states from the start: default, hover, active/pressed, focus, disabled, loading, empty, error, selected, and destructive confirmation where relevant.
- Prefer real content and realistic sample data over lorem ipsum in final design previews.
- Use comments in design code only when they explain why a layout decision exists.

## Avoid

- Dominant gradient backgrounds unless explicitly requested.
- Generic AI design tropes: floating blobs, excessive glassmorphism, random stats, empty cards, rounded containers with arbitrary left accent borders, and decorative SVGs that do not represent the product.
- New local colors when a project already has tokens.
- UI behavior tied to localized display strings.
- Overloaded cards and nested cards.
- Copying competitor identity instead of translating useful patterns into the product's own style.
- Data slop: meaningless numbers, badges, icons, KPIs, or filler sections added only to look busy.
- Emoji as product icons.
- Styling by color name instead of function.
- Mixing UI languages in one artifact unless the user is explicitly comparing localization.

## BeamDocs Mode

When the product is BeamDocs or the workspace is `PDF Scanner`, read `BeamDocs_Project_Memory.md` and use `references/beamdocs-style.md`. For mobile sizing and verification, also use `references/mobile-design-mode.md`.

BeamDocs should feel like a compact, local-first document scanner and organization desk:

- Android/Material-oriented, productive, calm, private, and trustworthy.
- Teal-first brand identity with cool neutrals.
- Scan, review, save, organize, sign, and Smart Organization workflows are the main product surfaces.
- Free vs Pro must reflect current product behavior. Do not invent cloud backup/sync unless it exists in the product plan.
- Use stable model keys/IDs for product behavior, never localized labels.

## Bundled Assets

Use `assets/beamdocs-concept/` only as source material or starter code when the task asks for HTML/React design artifacts. Treat these as references to adapt, not as a fixed implementation to copy blindly.

Expected useful files:

- `design-canvas.jsx` for side-by-side artboard canvas behavior.
- `android-frame.jsx` for Android device frames.
- `tokens.jsx`, `ui.jsx`, `system.jsx` for design-system/component ideas.
- `screens-a.jsx`, `screens-b.jsx`, `app.jsx` for BeamDocs concept screens.
- `BeamDocs Concept.html` and `BeamDocs Concept v2.html` as prior exported concepts.

## Versioning

When iterating design artifacts:

- Preserve prior directions as `v1`, `v2`, `v3` unless the user asks to replace them.
- Name files descriptively, such as `beamdocs-home-v3.html` or `beamdocs-design-canvas-v2.html`.
- Include a visible change note on the canvas explaining what changed from the previous version.
- Keep reusable tokens in one place and avoid scattering magic values across files.

## Output Expectations

When delivering a design concept, include:

- Visual direction in one concise paragraph.
- Palette with hex codes.
- Typography and component vocabulary.
- Concrete screen/flow decisions.
- Variants created, such as `v1`, `v2`, and what changed between them.
- Which canvas features are available: expand screen, export PNG/HTML, delete, variant compare, clickable tabs/sheets, etc.
- Notes on what changed and why.
- A local file path or URL when an artifact was created.

When implementing design files, keep code organized into small components and verify the rendered result.
