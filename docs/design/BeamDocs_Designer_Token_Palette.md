# BeamDocs Designer Token Palette

Status: designer review pack.
Last updated: 2026-07-12.

This file gives a designer one compact source for evaluating BeamDocs visual
tokens: light and dark palettes, radius, elevation, spacing, typography,
component sizes, interaction states and component recipes.

Source of truth for implemented values:

- `core/ui/src/main/java/com/rafaelpaula/beamdocs/core/ui/theme/Color.kt`
- `core/ui/src/main/java/com/rafaelpaula/beamdocs/core/ui/theme/BeamUi.kt`
- `core/ui/src/main/java/com/rafaelpaula/beamdocs/core/ui/theme/Theme.kt`
- `BeamDocs_UI_System.md`
- `docs/design/BeamDocs_Design_Principles.md`
- `docs/design/BeamDocs_Component_Patterns.md`

If this file conflicts with production code, treat production `Color.kt` and
`BeamUi.kt` as the current implementation truth and update this file after the
design decision is made.

---

## Design Intent

BeamDocs should feel like a private, local-first document desk:

- calm, precise and trustworthy
- fast for scan, review, save, organize, sign and export
- premium through spacing, hierarchy and restrained depth
- accessible on 360dp phones, Polish/German copy and 150-200% font scale
- neutral-first surfaces, with green/mint reserved for real interaction
- decorative indigo is reserved for illustration accents and must stay visually
  distinct from processing blue

Do not use decorative gradients, heavy shadows, card-heavy layouts or
cloud-sounding visual language. Document content should stay the main object.

---

## Light Palette

Light mode uses a Soft Premium Paper model: off-white app canvas, white
document surfaces and green for primary workflow emphasis.

| Token | Hex / value | Use |
| --- | --- | --- |
| `background` | `#FAFBFA` | App canvas, full-screen root. |
| `surface` | `#FFFFFF` | Cards, rows, sheets, nav shell. |
| `surfaceRaised` | `#FFFFFF` | Raised content where elevation/border carries depth. |
| `surfaceAlt` | `#FFFFFF` | Alternate surface, currently same as surface. |
| `surfaceMuted` | `#F2F6F3` | Search fields, neutral icon containers, utility fills. |
| `borderSoft` | `#E5E9E6` | Standard card/row/nav border. |
| `outlineSubtle` | `#EDF0EE` | Extra subtle outline and Material outline variant. |
| `textPrimary` | `#111827` | Primary text, document titles. |
| `textSecondary` | `#4B5563` | Dates, metadata, inactive labels. |
| `textMuted` | `#69736D` | Low-emphasis helper text. |
| `primary` | `#176B48` | Main CTA, selected icon/text, focused border. |
| `primaryPressed` | `#12593D` | Pressed primary controls. |
| `onPrimary` | `#FFFFFF` | Text/icons on primary controls. |
| `selectedSurface` | `#E7F4EC` | Selected nav/chip/action background. |
| `pressedSurface` | `#EEF3F0` | Press feedback for neutral controls. |
| `fabContainer` | `#176B48` | Scan FAB. |
| `fabContent` | `#FFFFFF` | Scan FAB icon/content. |
| `danger` | `#B3261E` | Destructive actions and true errors. |
| `dangerContainer` | `#FBE5E2` | Error/destructive soft container. |
| `success` | `#1F8A5B` | Completed/success state. |
| `successContainer` | `#D5EBDD` | Success soft container. |
| `processing` | `#2563EB` | OCR/work-in-progress state only. |
| `processingContainer` | `#DDEBFF` | Processing soft container. |
| `favorite` | `#457326` | Favorite star/content. |
| `favoriteContainer` | `#EEF6DF` | Favorite soft container. |
| `accent` | `#2E3B7C` | Decorative illustration accent only: empty-state hero and future onboarding. Never badges, status or CTAs. |
| `accentContainer` | `#E2E6F5` | Decorative illustration accent container only. Never badges, status or CTAs. |
| `premium` | `#B7791F` | Pro/premium emphasis, not generic warning. |
| `premiumContainer` | `#FFE8B5` | Premium soft container. |
| `premiumText` | `#4A3000` | Text on premium container. |
| `previewOverlay` | `#0F1A23` at 65% | Overlay on PDF/image preview. |
| `onPreviewOverlay` | `#FFFFFF` | Text/icons on preview overlay. |

### Light Document And Badge Tokens

| Token | Hex / value | Use |
| --- | --- | --- |
| `documentPillContainer` | `#F1F7F3` | Folder/category pill fill. |
| `documentPillBorder` | `#DCEBE2` | Folder/category pill border. |
| `documentThumbnailBorder` | black at 8% | PDF thumbnail border. |
| `badgePendingContainer` | `#FFF1C7` | Pending / needs attention badge. |
| `badgePendingContent` | `#6B4A00` | Pending badge content. |
| `badgePdfContainer` | `#DDEBFF` | PDF/file-type badge. |
| `badgePdfContent` | `#164B8F` | PDF/file-type badge content. |
| `badgeDeadlineContainer` | `#E9ECF4` | Reminder/deadline badge. |
| `badgeDeadlineContent` | `#3F4B66` | Reminder/deadline content. |
| `overdueContainer` | `#FFEDE5` | Overdue reminder only. |
| `overdueContent` | `#8C2B12` | Overdue reminder content. |
| `overdueBorder` | `#F2B39B` | Overdue reminder border. |
| `badgeSuccessContainer` | `#DDF4E7` | Done/success badge. |
| `badgeSuccessContent` | `#176C43` | Done/success badge content. |
| `badgeProcessingContainer` | `#DDEBFF` | OCR/export processing badge. |
| `badgeProcessingContent` | `#2563EB` | OCR/export processing content. |
| `badgeFavoriteContainer` | `#EEF6DF` | Favorite badge. |
| `badgeFavoriteContent` | `#457326` | Favorite badge content. |
| `badgeErrorContainer` | `#FCE8E6` | Error badge. |
| `badgeErrorContent` | `#B3261E` | Error badge content. |

---

## Dark Palette

Dark mode is not a tinted version of light mode. It uses neutral depth with mint
reserved for primary actions and selected interactive states.

| Token | Hex / value | Use |
| --- | --- | --- |
| `background` | `#121212` | App canvas/root. |
| `surface` | `#1C1C1C` | Base content surface. |
| `surfaceRaised` | `#242424` | Featured/floating content, bottom nav. |
| `surfaceAlt` | `#242424` | Alternate raised surface. |
| `surfaceMuted` | `#1C1C1C` | Embedded controls; keep neutral. |
| `borderSoft` | `#2E2E2E` | Standard dark border. |
| `outlineStrong` | `#2E2E2E` | Strong/focus-capable outline base. |
| `textPrimary` | `#F2F2F2` | Primary text, document titles. |
| `textSecondary` | `#A8A8A8` | Dates, metadata, inactive labels. |
| `textMuted` | `#8F8F8F` | Low-emphasis helper text. |
| `primary` | `#76E4B1` | Main CTA, selected icon/text, focused border. |
| `primaryPressed` | `#4BCF91` | Pressed primary controls. |
| `onPrimary` | `#0F2A1D` | Text/icons on primary controls. |
| `selectedSurface` | `#16332A` | Selected nav/chip/action background. |
| `pressedSurface` | `#242424` | Press feedback for neutral controls. |
| `fabContainer` | `#76E4B1` | Scan FAB. |
| `fabContent` | `#0F2A1D` | Scan FAB icon/content. |
| `danger` | `#E05252` | Destructive actions and true errors. |
| `dangerContainer` | `#6D2D1A` | Error/destructive soft container. |
| `success` | `#3FB8D8` | Completed/success state. |
| `successContainer` | `#3FB8D8` at 18% | Success soft container. |
| `processing` | `#93C5FD` | OCR/work-in-progress state only. |
| `processingContainer` | `#17314F` | Processing soft container. |
| `favorite` | `#9DD279` | Favorite star/content. |
| `favoriteContainer` | `#26331C` | Favorite soft container. |
| `accent` | `#A6B4EE` | Decorative illustration accent only: empty-state hero and future onboarding. Never badges, status or CTAs. |
| `accentContainer` | `#1E2547` | Decorative illustration accent container only. Never badges, status or CTAs. |
| `premium` | `#4DB6AC` | Pro/premium emphasis only. |
| `premiumContainer` | `#4DB6AC` at 18% | Premium soft container. |
| `previewOverlay` | `#0F1A23` at 65% | Overlay on PDF/image preview. |
| `onPreviewOverlay` | `#FFFFFF` | Text/icons on preview overlay. |

### Dark Document And Badge Tokens

| Token | Hex / value | Use |
| --- | --- | --- |
| `documentPillContainer` | transparent | Folder/category pill fill. |
| `documentPillBorder` | `#2E2E2E` | Folder/category pill border. |
| `documentThumbnailBorder` | white at 14% | PDF thumbnail border. |
| `badgePendingContainer` | `#242424` | Pending / needs attention badge. |
| `badgePendingContent` | `#A8A8A8` | Pending badge content. |
| `badgePdfContainer` | `#17314F` | PDF/file-type badge. |
| `badgePdfContent` | `#A8CFFF` | PDF/file-type badge content. |
| `badgeDeadlineContainer` | `#252A36` | Reminder/deadline badge. |
| `badgeDeadlineContent` | `#B9C3DA` | Reminder/deadline content. |
| `overdueContainer` | `#3A2118` | Overdue reminder only. |
| `overdueContent` | `#FFB89C` | Overdue reminder content. |
| `overdueBorder` | `#7A3F2B` | Overdue reminder border. |
| `badgeSuccessContainer` | `#143624` | Done/success badge. |
| `badgeSuccessContent` | `#7DDCA8` | Done/success badge content. |
| `badgeProcessingContainer` | `#17314F` | OCR/export processing badge. |
| `badgeProcessingContent` | `#93C5FD` | OCR/export processing content. |
| `badgeFavoriteContainer` | `#26331C` | Favorite badge. |
| `badgeFavoriteContent` | `#9DD279` | Favorite badge content. |
| `badgeErrorContainer` | `#4A1F1D` | Error badge. |
| `badgeErrorContent` | `#FFB4AB` | Error badge content. |

---

## Bottom Navigation And Scan FAB

| Token | Light | Dark | Use |
| --- | --- | --- | --- |
| `bottomNavContainer` | `#FFFFFF` | `#242424` | Floating bottom navigation shell. |
| `bottomNavBorder` | `#E5E9E6` | `#2E2E2E` | Shell border. |
| `bottomNavContent` | `#4B5563` | `#A8A8A8` | Unselected item icon/text. |
| `bottomNavSelectedContainer` | `#E7F4EC` | `#16332A` | Selected item shaped background. |
| `bottomNavSelectedContent` | `#176B48` | `#76E4B1` | Selected item icon/text. |
| `bottomNavScanTop` | `#176B48` | `#76E4B1` | Scan FAB top/solid fill. |
| `bottomNavScanBottom` | `#176B48` | `#4BCF91` | Scan FAB bottom/pressed tone. |
| `bottomNavScanContent` | `#FFFFFF` | `#0F2A1D` | Scan FAB icon. |
| `bottomNavScanHalo` | `#FFFFFF` | `#121212` | FAB halo/background blend. |

Rules:

- Scan is a floating action, not a bottom-nav item.
- Selected tab is secondary emphasis; Scan owns primary emphasis.
- Settings hides the Scan FAB.
- Top-level document screens keep the same FAB size and placement.

---

## Spacing Scale

| Token | Value | Use |
| --- | ---: | --- |
| `space4` | 4dp | Micro gap: icon/text, tiny markers. |
| `space6` | 6dp | Fine optical adjustment, nested nav radius math. |
| `space8` | 8dp | Compact internal gap, document card vertical padding. |
| `space12` | 12dp | Metadata rhythm, direct title-to-content gap. |
| `space16` | 16dp | Standard card/row/control padding. |
| `space20` | 20dp | Default phone page margin target / block rhythm. |
| `space24` | 24dp | Sheet rhythm, major phone section gap. |
| `space32` | 32dp | Spacious states and large section separation. |
| `space40` | 40dp | Rare large layout gap. |
| `space48` | 48dp | Major separation and touch-target baseline. |

Layout padding:

| Token | Value | Use |
| --- | ---: | --- |
| `compactPadding` | 16dp | Compact/narrow phone horizontal padding. |
| `mediumPadding` | 24dp | Medium width content padding. |
| `expandedPadding` | 32dp | Expanded width content padding. |
| `maxContentWidthMedium` | 720dp | Max content width on medium layouts. |
| `maxContentWidthExpanded` | 840dp | Max content width on expanded layouts. |
| `listBottomActionPadding` | 140dp | Scroll clearance for bottom nav/FAB. |

Rules:

- Use the 4dp grid and 8dp rhythm.
- Prefer reflow/stacking over shrinking text.
- Use internal bottom padding for nav/FAB clearance; do not shorten populated
  lists so they stop far above the bottom nav.

---

## Radius Scale

| Token | Value | Use |
| --- | ---: | --- |
| `BeamRadius.xs` | 6dp | Tiny detail, small embedded marks. |
| `BeamRadius.sm` | 8dp | Small badges, document previews when rectangular. |
| `BeamRadius.compactAction` | 10dp | Thumbnail radius and compact icon surfaces. |
| `BeamRadius.md` | 12dp | Inputs, buttons, action sheet rows. |
| `BeamRadius.lg` | 16dp | Rows, standard controls, banners. |
| `BeamRadius.xl` | 20dp | Document/content cards. |
| `BeamRadius.sheet` | 24dp | Bottom sheets, dialogs, modal surfaces. |
| `BeamRadius.pill` | 999dp | Chips, badges, pill buttons. |

Rules:

- Document previews can be more rectangular than soft controls.
- Saved-document thumbnails use 10dp radius plus a subtle border.
- Do not make every object pill-shaped; reserve pill shape for chips/badges.
- Do not nest cards inside cards.

---

## Elevation And Shadows

| Token | Value | Use |
| --- | ---: | --- |
| `BeamElevation.none` | 0dp | Default flat/tonal surfaces. |
| `BeamElevation.raised` | 2dp | Light lift for key content only. |
| `BeamElevation.floating` | 6dp | Floating controls and nav-like surfaces. |
| `BeamElevation.modal` | 8dp | Sheets/dialogs/sticky bottom surfaces. |
| `documentCardShadowElevation` | 1dp | Light-mode document cards only. |
| `fabElevation` | 3dp | Scan FAB. |

Rules:

- Prefer tonal separation, borders and clear spacing before shadows.
- Avoid heavy shadows and glow.
- Folder rows should be calmer than document cards.
- Dark mode depth should come mainly from neutral surface levels:
  `#121212` -> `#1C1C1C` -> `#242424` -> selected/floating state.

---

## Typography

Use Material 3 typography plus BeamDocs semantic roles.

| Role | Target | Use |
| --- | --- | --- |
| Display small | 32sp / 600 / 40sp | Rare onboarding or paywall hero. |
| Headline large | 30sp / 600 / 38sp | Large screen headings. |
| Headline medium | 24sp / 600 / 32sp | Main section headings. |
| Title large | 21sp / 600 / 28sp | App bars, document titles, important cards. |
| Title medium | 17sp / 600 / 24sp | Card titles, row labels, compact headings. |
| Body large | 16sp / 400 / 24sp | Primary readable copy. |
| Body medium | 14sp / 400 / 20sp | Metadata, secondary text, helper text. |
| Label large | 14sp / 600 / 20sp | Buttons and commands. |
| Label medium | 12sp / 600 / 16sp | Badges, captions, section labels. |
| OCR mono | 13sp / 400 / 20sp | OCR text preview where monospace helps scanning. |

Beam semantic roles:

| Token | Source | Use |
| --- | --- | --- |
| `BeamType.screenTitle` | `headlineLarge` | Top-level screen title. |
| `BeamType.sectionTitle` | `titleLarge` | Section heading. |
| `BeamType.cardTitle` | `titleMedium` | Card/document title. |
| `BeamType.cardMeta` | `bodyMedium` | Metadata. |
| `BeamType.buttonLabel` | `labelLarge` | Buttons. |
| `BeamType.chipLabel` | `labelLarge` | Chips. |
| `BeamType.statusLabel` | `labelMedium` | Status badges. |
| `BeamType.supportingText` | `bodyMedium` | Supporting copy. |
| `BeamType.caption` | `labelMedium` | Small captions. |

Rules:

- Important interactive text should not go below 14sp.
- Document names should allow two lines where possible.
- Brand serif is reserved for the Home/first-start `BeamDocs` wordmark.
- No negative letter spacing.
- PL/DE labels must be checked at 150% and 200% font scale.

---

## Component Sizes

| Token | Value | Use |
| --- | ---: | --- |
| `minTouchTarget` | 48dp | Minimum interactive target. |
| `iconSm` | 16dp | Small metadata/status icon. |
| `iconMd` | 20dp | Standard row/control icon. |
| `iconLg` | 24dp | Primary action icon. |
| `buttonHeight` | 52dp | Primary/secondary button height. |
| `inputHeight` | 56dp | Text field/search field height. |
| `statusChipHeight` | 28dp | Compact visual status chip. |
| `chipHeight` | 36dp | Visual chip height; touch wrapper remains 48dp. |
| `compactPillVisualHeight` | 40dp | Slim visible pill inside 48dp target. |
| `listRowMinHeight` | 56dp | Dense list row. |
| `documentRowMinHeight` | 76dp | Document row/card visual balance. |
| `folderRowMinHeight` | 72dp | Folder row. |
| `settingsRowMinHeight` | 68dp | Settings row. |
| `largeTextRowMinHeight` | 88dp | Large-font row fallback. |
| `documentCardThumbnailSize` | 76dp | Saved-document card thumbnail (Documents list). |
| `homeCardThumbnailSize` | 70dp | Recent-document card thumbnail on Start (slightly denser than the full list). |
| `homeCardVerticalPadding` | 7dp | Vertical padding for Start recent-document cards. |
| `thumbnailCompact` | 64dp | Compact thumbnail. |
| `thumbnailMedium` | 72dp | Medium thumbnail. |
| `thumbnailDetail` | 120dp | Detail context thumbnail. |
| `documentTrailingActionIconSize` | 22dp | Favorite/menu visible icon. |
| `actionTileMinHeight` | 64dp | Detail/action tile min height. |
| `actionIconContainer` | 44dp | Action tile icon container. |
| `bottomNavShellHeight` | 70dp | Bottom nav normal shell. |
| `bottomNavLargeTextShellHeight` | 88dp | Bottom nav large-font shell. |
| `bottomNavItemHeight` | 50dp | Bottom nav item target area. |
| `bottomNavSelectedItemWidth` | 64dp | Selected nav item container width. |
| `bottomNavSelectedItemHeight` | 48dp | Selected nav item container height. |
| `bottomNavScanSize` | 58dp | Scan FAB visual size. |
| `settingsProIconContainer` | 48dp | Settings Pro row icon container. |
| `signaturePreviewWidth` | 100dp | Saved signature preview width. |
| `signaturePreviewHeight` | 64dp | Saved signature preview height. |

Rules:

- 48dp is the minimum target even when the visible chip/button is slimmer.
- Stable dimensions are required for thumbnails, nav, toolbars, tiles and
  repeated rows to prevent layout jumps.
- At large font scale, stack or wrap action groups instead of reducing touch
  targets.

---

## Interaction States

Every interactive component should define these states:

| State | Required visual signature |
| --- | --- |
| Default | Semantic surface/text/icon roles. |
| Pressed | `pressedSurface` or primary pressed token; optional 0.98 scale. |
| Focused | `focusedBorder` plus enough visible structure. |
| Selected | Selected foreground plus shaped container, border or indicator. |
| Disabled | Disabled content around 38% opacity; no primary emphasis. |
| Loading | Immediate acknowledgement, repeated tap disabled. |
| Error | Text plus icon/structure; never color only. |
| Success | Success token only for completed/positive state. |
| Destructive | Danger color, visual separation and confirmation when data changes. |

State layer helper values:

- selected border: primary at about 42% in light, 58% in dark
- featured border: primary at about 32% in light, 42% in dark
- neutral/faint borders: soft border with reduced opacity
- secondary/tertiary metadata: text secondary with reduced opacity

---

## Component Recipes

### `BeamScanFab`

- Purpose: primary scan action.
- Visual size: 58dp.
- Touch target: at least 48dp.
- Shape: pill/circle.
- Fill: `fabContainer` or bottom-nav scan tokens.
- Content: `fabContent`, 24dp icon.
- States: default, pressed, focused, disabled, loading.
- Behavior: tap scans immediately; long-press expands to `Import PDF` capsule;
  import launches only after tapping the named import action.

### `BeamDocumentCard`

- Purpose: rich saved-document summary on Start, Foldery, Ulubione and search.
- Shape: 20dp.
- Light surface: `#FFFFFF`, standard border and restrained 1dp shadow.
- Dark surface: neutral surface/raised role with clear tonal separation.
- Padding: 16dp horizontal, 8dp vertical for compact saved-document cards.
- Thumbnail: 76dp, 10dp radius, subtle thumbnail border.
- Title: two-line safe where possible.
- Metadata: added date, folder pill, page count; avoid overload.
- Actions: tap opens, long-press multi-select, three-dot menu for document menu.
- States: pressed, focused, selected, disabled.

### `BeamDocumentRow`

- Purpose: dense document list item.
- Min height: 76dp.
- Shape: 16dp.
- Thumbnail: 64-76dp depending density.
- Metadata: wraps/stacks before truncating important actions.
- Trailing actions: shared 48dp slots, icon around 22-24dp.

### `BeamFolderRow`

- Purpose: custom folder entry.
- Min height: 72dp.
- Shape: 16dp.
- Surface: calm neutral row, lighter hierarchy than document card.
- Content: folder icon container, name, document count, optional pinned/options.
- Swipe reveal: one action only, `Options`; no swipe delete.

### `BeamPrivacyBadge`

- Purpose: short trust signal.
- Shape: pill.
- Visual height: 28-36dp depending context.
- Copy examples: `on-device`, `local OCR`, `stored locally`, `no cloud processing`.
- Use only when true; do not overuse.

### `BeamStatusBanner`

- Purpose: inline info/warning/error/success.
- Shape: 16dp.
- Surface: semantic container token.
- Copy: no raw paths, URIs, OCR text, exception messages or entity values.
- Action: retry/next step only when available.

### `BeamProgressCard`

- Purpose: OCR, export, backup, restore or migration progress.
- Shape: 16-20dp.
- Copy should say local/on-device when relevant.
- Must not imply cloud processing.
- Background OCR must not block preview, share, print, discard or save.

### `BeamEmptyState`

- Purpose: first-use, no documents, no results or recoverable error.
- Should be calm, not marketing-heavy.
- First-use points to Scan/Import.
- Search no-results should suggest reset or shorter query.
- Do not mimic document-card silhouettes near document lists.

### `BeamActionSheetItem`

- Purpose: bottom-sheet row.
- Touch target: 48dp minimum.
- Shape: 12dp.
- Destructive items separated visually and semantically.
- Pro-gated items clear and honest, not disguised as broken core behavior.

### Feature-Local Bottom Rail

- Purpose: one-handed document workspace actions.
- Targets: 48dp+.
- Tile min height: 64dp.
- Common actions use equal footprints.
- Labels wrap before truncating, especially Polish/German.
- Advanced or risky actions stay in overflow/sheets.

---

## Screen-Level Token Guidance

### Start

- Primary hierarchy: Scan FAB, recent documents, search/header actions.
- Recent list uses shared `BeamDocumentCard`.
- No recent carousel, no global gradient, no marketing hero.
- Empty Start can show larger Scan/Import actions; populated Start should stay
  compact and document-first.

### Foldery

- Folder rows are the visual anchor.
- Smart rail chips are shortcuts, not folder cards.
- Sort chip and smart rail share outline-pill treatment.
- Keep global bottom nav and bottom-right Scan FAB.

### Ulubione

- Uses the same document card/list contract.
- Favorite state must not imply a separate copy, cloud collection or folder.
- Star visible icon around 22-24dp inside a 48dp slot.

### PostScanReview

- Preview leads.
- `Save document` is the only sticky primary CTA.
- OCR status is background/local and never blocks core review actions.
- Discard remains explicit and safe.

### Detail / PDF Viewer

- PDF preview is dominant.
- Low chrome: app bar, page indicator, floating OCR/text action, compact rail.
- Main actions: equal compact tiles such as share, sign, remind.
- Route/open by document id; never expose raw paths in UI/navigation.

### Settings

- Compact grouped menu.
- One Pro card for Free users; Pro users should not see repeated upsell.
- Privacy/security copy avoids BeamDocs cloud implications.
- Scan FAB hidden.

---

## Designer Review Checklist

Use this checklist when judging mockups, screenshots or implementation:

- Does the screen have one clear primary job?
- Does the primary action win the squint test?
- Are document title, preview, folder, page count and status easy to scan?
- Are green/mint accents reserved for interaction, not passive decoration?
- Is decorative indigo kept out of badges, status chips, CTAs and processing
  states?
- Does dark mode use neutral depth instead of tinted primary surfaces?
- Do selected states have structure beyond color?
- Are destructive actions separated and confirmation-protected?
- Do chips/buttons/rows preserve 48dp touch targets?
- Does Polish/German copy fit at 150% and 200% font scale?
- Are empty/helper states visually distinct from document cards?
- Are shadows restrained and justified?
- Are trust badges concrete and true?
- Is there any cloud-sounding copy for local OCR, backup or Smart Organization?
- Are raw OCR text, file paths, SAF URIs, entity values and technical ids absent
  from ordinary UI copy?

---

## Open Design Questions For Review

- Should light mode keep document cards at white with 1dp shadow, or should all
  list surfaces move fully to border-only separation?
- Are dark `surfaceMuted` and `surface` too close for search fields and embedded
  controls, or is the subtle depth acceptable with borders?
- Should `success` in dark stay cyan-blue (`#3FB8D8`) or move closer to the
  green family while still remaining distinct from primary mint?
- Should premium/pro use teal in dark (`#4DB6AC`) or a warmer token, given the
  rule that gold/yellow must not become a generic dark-mode primary?
- Are 76dp thumbnails the right visual balance for saved-document cards across
  Start, Foldery and Ulubione?

These are review prompts only. Changing production tokens still requires a
small scoped implementation slice and screenshot QA.
