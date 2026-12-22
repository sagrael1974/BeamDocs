# BeamDocs Designer Token Palette

**Status (docs audit 2026-10-21):** reference pack for designers. Implemented
values live in `BeamDocs_UI_System.md` and `Color.kt` and win if this file lags.

Status: designer review pack.
Last updated: 2026-07-25.

This file gives a designer one compact source for evaluating BeamDocs visual
tokens: light and dark palettes, radius, elevation, spacing, typography,
component sizes, interaction states and component recipes.

Source of truth for implemented values:

- `core/ui/src/main/java/com/rafaelpaula/beamdocs/core/ui/theme/Color.kt`
- `docs/design.md`
- `docs/design.html`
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
- neutral-first surfaces, with Sage reserved for real interaction
- Steel is reserved for OCR, Smart Organization and PRO emphasis and must stay
  quieter than the primary action

Do not use decorative gradients, heavy shadows, card-heavy layouts or
cloud-sounding visual language. Document content should stay the main object.

---

## Light Palette

Light mode uses the Quiet Professional paper model: cool paper canvas, white
document surfaces and restrained Sage for primary workflow emphasis.

| Token | Hex / value | Use |
| --- | --- | --- |
| `background` | `#F5F7FA` | App canvas, full-screen root. |
| `surfaceLowest` | `#FFFFFF` | Lowest light layer. |
| `surfaceLow` | `#F0F3F7` | Subtle sections and muted controls. |
| `surface` | `#FFFFFF` | Cards, rows, fields and search. |
| `surfaceRaised` / `surfaceHigh` | `#E8EDF3` | Sheets, nav and elevated surfaces. |
| `surfaceHighest` | `#DDE3EA` | Strong selected or elevated neutral surfaces. |
| `surfaceAlt` | `#FFFFFF` | Alternate surface, currently same as surface. |
| `surfaceMuted` | `#F0F3F7` | Search fields, neutral icon containers, utility fills. |
| `borderSoft` / `divider` | `#D2D9E1` | Standard card/row/nav border and divider. |
| `outline` | `#AEB9C6` | Controls, chips and stronger structural borders. |
| `outlineStrong` | `#7F8B9A` | Inputs, focusable controls and important borders. |
| `textPrimary` | `#17202B` | Primary text, document titles. |
| `textSecondary` | `#536172` | Dates, metadata, inactive labels. |
| `textMuted` | `#647184` | Low-emphasis helper text. |
| `textDisabled` | `#8C96A3` | Disabled content only. |
| `primary` | `#2F6F5E` | Sage main CTA, selected icon/text, focused border. |
| `primaryLabel` | `#2F6F5E` | Primary-coloured text and links (`primary-label`, D4d); equals `primary` in Quiet Professional, Redesign B gives its own value. |
| `primaryPressed` | `#275C4F` | Pressed primary controls. |
| `onPrimary` | `#FFFFFF` | Text/icons on primary controls. |
| `primaryContainer` / `onPrimaryContainer` | `#DDEBE6` / `#153B31` | Selected/action containers. |
| `secondary` / `onSecondary` | `#53627F` / `#FFFFFF` | Steel OCR/Smart/PRO. |
| `secondaryContainer` / `onSecondaryContainer` | `#E4E8F2` / `#26324A` | Smart/PRO containers. |
| `selectedSurface` | `#DDEBE6` | Selected nav/chip/action background. |
| `pressedSurface` | `#E8F0EC` | Press feedback for neutral controls. |
| `focusedBorder` | `#2F6F5E` | Focus ring/border. |
| `fabContainer` | `#2F6F5E` | Scan FAB. |
| `fabContent` | `#FFFFFF` | Scan FAB icon/content. |
| `error` / `errorContainer` | `#9E3E3E` / `#F2DADA` | Destructive actions and true errors. |
| `warning` / `warningContainer` | `#8A5A1F` / `#F3E4CF` | Attention and due-date states. |
| `success` / `successContainer` | `#2F6F5E` / `#DDEBE6` | Completed/success state, small only. |
| `favorite` / `favoriteContainer` | `#667846` / `#E9EEDC` | Favorite star/content. |
| `previewOverlay` | `#0F1A23` at 65% | Overlay on PDF/image preview. |
| `onPreviewOverlay` | `#FFFFFF` | Text/icons on preview overlay. |

### Light Document And Badge Tokens

| Token | Hex / value | Use |
| --- | --- | --- |
| `documentPillContainer` | `#F0F3F7` | Folder/category pill fill. |
| `documentPillBorder` | `#D2D9E1` | Folder/category pill border. |
| `documentThumbnailBorder` | black at 8% | PDF thumbnail border. |
| `badgePendingContainer` | `#F3E4CF` | Pending / needs attention badge. |
| `badgePendingContent` | `#8A5A1F` | Pending badge content. |
| `badgePdfContainer` | `#E3EAF3` | PDF/file-type badge. |
| `badgePdfContent` | `#314A66` | PDF/file-type badge content. |
| `badgeDeadlineContent` | `#3F4B66` | Reminder/deadline content. |
| `overdueContent` | `#8C2B12` | Overdue reminder content. |
| `badgeSuccessContainer` | `#DDEBE6` | Done/success badge. |
| `badgeSuccessContent` | `#2F6F5E` | Done/success badge content. |
| `badgeProcessingContainer` | `#E4E8F2` | OCR/export processing badge. |
| `badgeProcessingContent` | `#53627F` | OCR/export processing content. |
| `favoriteStarFill` | `#D2A66D` (= dark `warning`) | Favorite star fill, bare on the thumbnail; same in both themes. |
| `favoriteStarOutline` | `#8A5A1F` (= light `warning`) | Favorite star outline; same in both themes. |
| `badgeErrorContainer` | `#FCE8E6` | Error badge. |
| `badgeErrorContent` | `#9E3E3E` | Error badge content. |

---

## Dark Palette

Dark mode is not a tinted version of light mode. It uses neutral Obsidian depth
with Sage reserved for primary actions and selected interactive states.

| Token | Hex / value | Use |
| --- | --- | --- |
| `background` | `#090D12` | App canvas/root. |
| `surfaceLowest` | `#070A0E` | Lowest depth layer. |
| `surfaceLow` | `#0D1219` | Secondary sections and muted controls. |
| `surface` | `#111722` | Cards, fields and search. |
| `surfaceRaised` / `surfaceHigh` | `#192131` | Featured/floating content, bottom nav, sheets. |
| `surfaceHighest` | `#202A3B` | Strong selected or elevated neutral surfaces. |
| `surfaceBright` | `#263145` | Emphasized neutral surface. |
| `surfaceAlt` | `#192131` | Alternate raised surface. |
| `surfaceMuted` | `#0D1219` | Embedded controls; keep neutral. |
| `borderSoft` / `outline` | `#3A4657` | Standard dark border. |
| `outlineStrong` | `#596679` | Strong/focus-capable outline base. |
| `outlineVariant` / `divider` | `#273140` | Dividers and subtle decorative lines. |
| `textPrimary` | `#F3F6FA` | Primary text, document titles. |
| `textSecondary` | `#B6C1D0` | Dates, metadata, inactive labels. |
| `textMuted` | `#8C99AA` | Low-emphasis helper text. |
| `textDisabled` | `#647080` | Disabled content only. |
| `primary` | `#8FC7B8` | Sage main CTA, selected icon/text, focused border. |
| `primaryLabel` | `#8FC7B8` | Primary-coloured text and links (`primary-label`, D4d); equals `primary` in Quiet Professional, Redesign B gives its own value. |
| `primaryPressed` | `#77B7A7` | Pressed primary controls. |
| `onPrimary` | `#052016` | Text/icons on primary controls. |
| `primaryContainer` / `onPrimaryContainer` | `#183C33` / `#C7E5DC` | Selected/action containers. |
| `secondary` / `onSecondary` | `#A8B4D6` / `#0B1238` | Steel OCR/Smart/PRO. |
| `secondaryContainer` / `onSecondaryContainer` | `#2B344C` / `#DCE2F5` | Smart/PRO containers. |
| `selectedSurface` | `#183C33` | Selected nav/chip/action background. |
| `pressedSurface` | `#1D2635` | Press feedback for neutral controls. |
| `focusedBorder` | `#8FC7B8` | Focus ring/border. |
| `fabContainer` | `#8FC7B8` | Scan FAB. |
| `fabContent` | `#052016` | Scan FAB icon/content. |
| `error` / `errorContainer` | `#E08A8A` / `#462323` | Destructive actions and true errors. |
| `warning` / `warningContainer` | `#D2A66D` / `#3B2B18` | Attention and due-date states. |
| `success` / `successContainer` | `#8FC7B8` / `#183C33` | Completed/success state, small only. |
| `favorite` / `favoriteContainer` | `#B4C38A` / `#2B331F` | Favorite star/content. |
| `previewOverlay` | `#0F1A23` at 65% | Overlay on PDF/image preview. |
| `onPreviewOverlay` | `#FFFFFF` | Text/icons on preview overlay. |

### Dark Document And Badge Tokens

| Token | Hex / value | Use |
| --- | --- | --- |
| `documentPillContainer` | transparent | Folder/category pill fill. |
| `documentPillBorder` | `#273140` | Folder/category pill border. |
| `documentThumbnailBorder` | white at 14% | PDF thumbnail border. |
| `badgePendingContainer` | `#0D1219` | Pending / needs attention badge. |
| `badgePendingContent` | `#B6C1D0` | Pending badge content. |
| `badgePdfContainer` | `#253243` | PDF/file-type badge. |
| `badgePdfContent` | `#B8CBE3` | PDF/file-type badge content. |
| `badgeDeadlineContent` | `#B9C3DA` | Reminder/deadline content. |
| `overdueContent` | `#FFB89C` | Overdue reminder content. |
| `badgeSuccessContainer` | `#183C33` | Done/success badge. |
| `badgeSuccessContent` | `#8FC7B8` | Done/success badge content. |
| `badgeProcessingContainer` | `#2B344C` | OCR/export processing badge. |
| `badgeProcessingContent` | `#A8B4D6` | OCR/export processing content. |
| `favoriteStarFill` | `#D2A66D` (= dark `warning`) | Favorite star fill; same as light. |
| `favoriteStarOutline` | `#8A5A1F` (= light `warning`) | Favorite star outline; same as light. |
| `badgeErrorContainer` | `#4A1F1D` | Error badge. |
| `badgeErrorContent` | `#FFB4AB` | Error badge content. |

---

## Bottom Navigation And Scan FAB

| Token | Light | Dark | Use |
| --- | --- | --- | --- |
| `bottomNavContainer` | `#FFFFFF` | `#192131` | Floating bottom navigation shell. |
| `bottomNavBorder` | `#D2D9E1` | `#3A4657` | Shell border. |
| `bottomNavContent` | `#536172` | `#B6C1D0` | Unselected item icon/text. |
| `bottomNavSelectedContainer` | `#DDEBE6` | `#183C33` | Selected item shaped background. |
| `bottomNavSelectedContent` | `#2F6F5E` | `#C7E5DC` | Selected item icon/text. |
| `bottomNavScanTop` | `#2F6F5E` | `#8FC7B8` | Scan FAB top/solid fill. |
| `bottomNavScanBottom` | `#2F6F5E` | `#77B7A7` | Scan FAB bottom/pressed tone. |
| `bottomNavScanContent` | `#FFFFFF` | `#052016` | Scan FAB icon. |
| `bottomNavScanHalo` | `#FFFFFF` | `#090D12` | FAB halo/background blend. |

Rules:

- Scan is a floating action, not a bottom-nav item.
- Selected tab is secondary emphasis; Scan owns primary emphasis.
- Settings hides the Scan FAB.
- Top-level document screens keep the same FAB size and placement.
- Shell geometry follows production `BeamUi`: 70dp normal height, 88dp
  large-font height, 18dp outer radius, 50dp destination target height,
  64dp x 44dp selected destination container and 58dp Scan visual size.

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
| `documentCardOuterMinHeight` | 88dp | Derived saved-document card rhythm: 72dp thumbnail plus 8dp top/bottom padding. |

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
| `BeamRadius.bottomShell` | 18dp | Bottom shell outer radius. |
| `BeamRadius.bottomShellInner` | 12dp | Bottom shell nested item press radius. |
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
  `#090D12` -> `#0D1219` -> `#111722` -> `#192131` -> selected/floating state.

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
| `BeamScreenTitleStyle` | `screenTitle` | Top-level root title: 27sp / 700 / 34sp. |
| `BeamType.screenTitle` | `headlineLarge` | Legacy/generic large heading role, not the normal top-level root title. |
| `BeamType.sectionTitle` | `titleSmall` | Compact section heading above dense cards/lists. |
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
| `topLevelHeaderMinHeight` | 56dp | Single-line top-level header minimum. |
| `topLevelHeaderWithSubtitleMinHeight` | 92dp | Top-level header with subtitle/supporting row. |
| `topLevelSearchTitleAlignmentOffset` | 12dp | Search button optical offset beside subtitle headers. |
| `topLevelSearchLargeVisualSize` | 42dp | Large top-level search button visual circle. |
| `statusChipHeight` | 28dp | Compact visual status chip. |
| `chipHeight` | 36dp | Visual chip height; touch wrapper remains 48dp. |
| `compactPillVisualHeight` | 40dp | Slim visible pill inside 48dp target. |
| `listRowMinHeight` | 56dp | Dense list row. |
| `documentRowMinHeight` | 72dp | Document row/card visual balance. |
| `documentCardOuterMinHeight` | 88dp | Approximate saved-document card outer rhythm with 72dp thumbnail and 8dp vertical padding. |
| `folderRowMinHeight` | 72dp | Folder row. |
| `settingsRowMinHeight` | 68dp | Settings row. |
| `largeTextRowMinHeight` | 88dp | Large-font row fallback. |
| `documentCardThumbnailSize` | 72dp | Saved-document card thumbnail (Documents list and Start recent-document cards). |
| `thumbnailCompact` | 64dp | Compact thumbnail. |
| `thumbnailMedium` | 72dp | Medium thumbnail. |
| `thumbnailDetail` | 120dp | Detail context thumbnail. |
| `thumbnailStatusMarkerPadding` | 4dp | Tiny thumbnail marker inset. |
| `thumbnailStatusMarkerSize` | 12dp | Tiny thumbnail marker size. |
| `thumbnailPlaceholderIconSize` | 24dp | Placeholder PDF icon size inside thumbnails. |
| `documentTrailingActionIconSize` | 22dp | Favorite/menu visible icon. |
| `actionTileMinHeight` | 64dp | Detail/action tile min height. |
| `actionIconContainer` | 44dp | Action tile icon container. |
| `bottomNavShellHeight` | 70dp | Bottom nav normal shell. |
| `bottomNavLargeTextShellHeight` | 88dp | Bottom nav large-font shell. |
| `bottomNavItemHeight` | 50dp | Bottom nav item target area. |
| `bottomNavSelectedItemWidth` | 64dp | Selected nav item container width. |
| `bottomNavSelectedItemHeight` | 44dp | Selected nav item container height. |
| `bottomNavScanSize` | 58dp | Scan FAB visual size. |
| `bottomNavScanIconSize` | 25dp | Scan FAB visible icon size. |
| `signaturePreviewWidth` | 100dp | Saved signature preview width. |
| `BeamSubpage.signaturePreviewMinHeight` | 150dp | Saved signature preview minimum height (Options in B, P3). |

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
- Shape: 16dp.
- Light surface: `#FFFFFF`, standard border and restrained 1dp shadow.
- Dark surface: neutral surface/raised role with clear tonal separation.
- Padding: 16dp horizontal, 8dp vertical for compact saved-document cards.
- Thumbnail: 72dp, 10dp radius, subtle thumbnail border.
- Title: two-line safe where possible.
- Metadata: added date, folder pill, page count; avoid overload.
- Actions: tap opens, long-press multi-select, three-dot menu for document menu.
- States: pressed, focused, selected, disabled.

### `BeamDocumentRow`

- Purpose: dense document list item.
- Min height: 72dp.
- Shape: 16dp.
- Thumbnail: 64-72dp depending density.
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
- Are Sage accents reserved for interaction, not passive decoration?
- Is Steel kept to OCR, Smart Organization and PRO instead of becoming a generic
  decorative accent?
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
- Are Sage selected containers quiet enough in populated document lists, or do
  they need a thinner structural cue for dense states?
- Are Steel OCR/Smart/PRO badges still readable without feeling like a second
  primary action family?
- Are 76dp thumbnails the right visual balance for saved-document cards across
  Start, Foldery and Ulubione?

These are review prompts only. Changing production tokens still requires a
small scoped implementation slice and screenshot QA.
