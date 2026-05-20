# Design Principles

Use this as the general rulebook for app design tasks.

## 1. Strategy And Process

- Understand first, draw second.
- Ask about product, user, platform, constraints, and success criteria before making major design decisions.
- Search existing assets before inventing anything: codebase, design system, brand guidelines, screenshots, existing tokens, and components.
- Extract colors, fonts, spacing, radius, and components from source files when available.
- Declare the system before drawing: palette, fonts, spacing rhythm, component vocabulary, and platform assumptions.
- Context beats creativity. Good design is roughly 60% context, 30% system, and 10% visual detail.

## 2. Color

- Prefer perceptual color thinking, such as OKLCH-style harmony, over arbitrary HSL tweaks.
- Avoid pure black/white as defaults when a slightly toned value fits the brand better.
- Use at most one primary, one or two accents, neutrals, and semantic colors.
- Give each color one meaning. If amber means Pro/warning, do not use amber for ordinary UI decoration.
- Check contrast. Aim for WCAG AA minimum: 4.5:1 for normal text and 3:1 for large text.
- Treat dark mode as its own palette, not an inverted light mode. Primary colors often need to be brighter in dark mode.

## 3. Typography

- Use one to three fonts maximum.
- Build hierarchy with size, weight, line-height, and spacing before color.
- Use line-height around 1.1-1.25 for headings and 1.4-1.6 for body.
- Use letter spacing deliberately: small caps may be looser; large headings may be tighter only if the medium supports it.
- Keep mobile body text at 14px or larger.
- Use mono thoughtfully for metadata such as dates, file sizes, IDs, and technical values when it fits the product.
- Use `text-wrap: pretty` where supported for nicer line breaks.

## 4. Layout And Composition

- Use flex/grid with explicit `gap`; do not rely on whitespace or incidental margins.
- Use a consistent spacing scale: 4, 8, 12, 16, 24, 32, 48, 64.
- Treat whitespace as structure, not emptiness.
- Create rhythm by alternating dense and open areas.
- Vary scale intentionally; not every element should have the same visual weight.
- Keep mobile touch targets at least 44x44px, preferably 48dp for Android-aligned designs.

## 5. Components

- Consistency beats novelty. If a button style works, reuse it.
- Every interactive element needs states: default, hover, active/pressed, focus, disabled, loading.
- Use 150-250ms ease-out transitions by default.
- Design empty, loading, error, selected, and destructive confirmation states early.
- Build composable components. A `Card` should accept content, not hardcode one use case.
- Name components semantically: `PrimaryAction`, `DocumentCard`, `ProBadge`, not `BlueButton`.

## 6. Avoid AI/Web Anti-Patterns

Avoid:

- Aggressive gradient backgrounds.
- Emoji as icons.
- Rounded containers with arbitrary left accent borders.
- Complex hand-drawn SVGs when a clean placeholder or real asset is better.
- Data slop: meaningless stats, icons, badges, and filler metrics.
- Five or more active colors at once.
- Filler sections that exist only to fill space.
- Lorem ipsum in final design previews.
- Glow/drop shadows without a hierarchy reason.

Prefer:

- Subtle surfaces and meaningful contrast.
- Real icon sets or honest placeholders.
- Clear typographic hierarchy.
- Restrained palettes.
- Realistic content and copy.

## 7. Copy

- Use real content in final designs.
- Match tone to the brand.
- Keep CTAs short and concrete.
- Write microcopy for errors, empty states, tooltips, and confirmations.
- Use the user's language, not internal company phrasing.
- Keep language consistent in a single artifact unless localization comparison is the goal.

## 8. Mobile And Platform

- Design mobile first for mobile apps.
- Respect thumb zones: important actions should be reachable near the bottom or in predictable platform locations.
- Use Material Design conventions for Android and HIG conventions for iOS unless there is a deliberate reason not to.
- Prefer bottom sheets over centered dialogs for many mobile workflows.
- Design dark mode from the beginning, not as a late recolor.

## 9. Accessibility

- Contrast is mandatory, not optional.
- Focus states must be visible.
- Use semantic HTML in previews: `button` for buttons, not clickable `div`s.
- Add alt text for meaningful images.
- Do not rely on color alone; error states need text and/or icon support.
- Keep UI text at least 12px and body text at least 14px.

## 10. Iteration

- Show early.
- Offer variants when direction is uncertain.
- Keep previous versions accessible as `v1`, `v2`, `v3`.
- Use wireframes for structure and hi-fi for feeling; do not skip structure just because a mockup is polished.
- Add brief comments where future maintainers need to understand why a layout was chosen.

## 11. Implementation Hygiene

- Use descriptive filenames, not `untitled`.
- Split large files into smaller components.
- Copy required assets locally so previews work offline.
- Use placeholders rather than bad fake rendering.
- Keep tokens in one place: colors, spacing, fonts, radius, shadows.
- Avoid magic values inside components.
- Keep naming consistent.
