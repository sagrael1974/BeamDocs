# BeamDocs Style Reference

Use this reference when designing BeamDocs screens, mockups, or design-system explorations.

## Product Direction

BeamDocs is a private, local-first Android PDF scanner for everyday documents: invoices, receipts, contracts, tax documents, notes, IDs, and business paperwork. The app should feel like a compact document desk, not a marketing app.

Core loop:

```text
Scan -> PostScanReview -> Preview / Share / Print / Discard / Save
Save -> Documents list -> Detail / Sign / Share / Organize
```

Design tone:

- Professional, clean, trustworthy.
- Practical and fast, not playful.
- Premium productivity app, not banking, SaaS dashboard, or retro paper theme.
- Strong hierarchy, compact document lists, real workflows.
- Android/Material-oriented.

## Current BeamDocs Colors

Light:

```text
Primary:           #006D68
On Primary:        #FFFFFF
Primary Container: #CCE8E7
Background:        #F6F8FA
Surface:           #FFFFFF
Surface Variant:   #EEF2F4
Text Primary:      #102027
Text Secondary:    #5F6B78
Outline / Border:  #DDE3EA
Error:             #D92D20
Warning / Pro:     #B7791F
```

Dark:

```text
Primary:           #2DD4BF
On Primary:        #002020
Primary Container: #006D68
On Primary Cont.:  #CCE8E7
Background:        #0B1117
Surface:           #161B22
Surface Variant:   #21262D
Text Primary:      #F0F6FC
Text Secondary:    #8B949E
Outline / Border:  #30363D
Error:             #D92D20
```

Semantic:

```text
Success:        #4CAF82
Warning / Pro:  #B7791F
Destructive:    #D92D20
Info / OCR:     #2DD4BF
Signature:      #006D68
```

Use teal as the main brand signal. Use gold only for Pro/warning/premium moments. Avoid dominant beige/gold redesigns.

## Screens To Prioritize

1. Home / compact scanner hub
   - Recent documents are primary content.
   - Search is a compact entry point.
   - Folder/filter chips are navigation shortcuts.
   - Scan remains dominant.

2. Scan flow
   - Naturally dark camera surface.
   - Strong document edge detection and calm capture controls.
   - Manual, auto, multi-page, ID card modes can appear as segmented controls/chips.

3. Post-scan review
   - Check, decide, save.
   - Preview, share, print, discard first.
   - Name/folder and Smart suggestion are intentional save inputs.
   - Save document is the sticky primary action.

4. Document detail
   - Maintenance panel, not the main post-scan decision screen.
   - Large preview, compact metadata, folder/category, OCR status, actions.
   - Sign document only when relevant.

5. Smart Organization / Smart Sort
   - Show detected type, suggested name/folder, confidence, accept/change/reject.
   - Make it useful and calm, not magical or noisy.

6. Paywall
   - Explain real Pro value: unlimited scanned pages, multi-page PDFs, unlimited folders, signatures, Smart Organization, smart names/categories/folders, search/advanced sorting.
   - Do not mention cloud backup/sync unless it is implemented or explicitly planned.

## BeamDocs Design Canvas Structure

When creating a BeamDocs concept canvas, prefer this structure:

1. `Design system · vN`
   - brand mark/app icon
   - light palette
   - dark palette
   - typography scale
   - buttons, chips, cards, tabs, bottom nav, dialogs/sheets
   - short notes on the visual direction

2. `Light theme · six core screens`
   - Home
   - Scan
   - PostScanReview or Document Detail depending on task
   - Files/List/Multi-select
   - Smart Sort/Smart Organization
   - Upgrade to Pro

3. `Dark theme · key screens`
   - Home
   - Detail/PostScanReview
   - Paywall or Settings

4. `App icon · readability check`
   - 96px launcher
   - 64px settings
   - 40px list item
   - 24px status bar
   - dark variant if relevant

5. `Changes from vN-1`
   - palette changes
   - hierarchy changes
   - screen/layout changes
   - removed or deferred features

Keep older versions visible when the user is comparing directions. Do not overwrite `v1` with `v2` unless explicitly requested.

## UI Rules

- Prefer existing BeamUi tokens:
  - radius: 6, 8, 12, 16, 20, 24, pill.
  - spacing: 4, 8, 12, 16, 20, 24, 32, 40, 48.
  - min touch target: 48dp.
- Avoid raw one-off dimensions unless there is a specific component reason.
- Keep German and Polish strings in mind; labels can be longer.
- Do not tie behavior to localized text.
- On BeamDocs Home, never clip the stats row, search bar, import card, or document titles. If the Home header/dashboard feels crowded on a 360px-wide phone, reduce the number of visible stat tiles, use a 2-column grid, or move secondary metrics into smaller metadata.
- Home document cards should prioritize: thumbnail, title, date/page metadata, OCR/folder chips. Long names like `BNP PARIBAS Dyspozycja...` must truncate cleanly without cutting off the card edge.
- Search placeholder copy should be short enough for mobile, for example `Szukaj lokalnie` or `Szukaj dokumentów`, with longer explanation outside the input only if needed.
