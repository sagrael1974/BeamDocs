# Mockup prompt — Home screen

**Status (docs audit 2026-10-21):** historical prompt (2026-08). It describes
the pre-redesign Home and is not a specification.

Paste everything below the line. Self-contained; do not paste the Settings prompt
with it.

---

You are designing a screen mockup for **BeamDocs**, an Android document scanner
built with Jetpack Compose and Material 3. Deliver a high-fidelity mockup as a
single self-contained HTML page: a 390 × 844 phone frame, rendered twice side by
side — light theme and dark theme. No external assets, no CDN links, inline CSS
only. System sans-serif stands in for Roboto Flex.

## What to design

The **Home** screen — the app's root surface. Top to bottom:

1. A wordmark "BeamDocs" in a **serif** face (this is the only serif in the app),
   ~30px, neutral colour, with a settings icon button on the right.
2. A search row: rounded search field, placeholder "Search documents".
3. A horizontal row of filter chips: All · Unsigned · Favourites · Has reminder.
   "All" is selected.
4. Section **Quick actions** — a row of three equal-width pill chips with a
   leading icon each: Import, New folder, Sign.
5. Section **Folders** — a horizontally scrolling row of folder cards
   (Invoices · 12, Contracts · 4, Receipts · 27, Medical · 3). Show the fourth
   card clipped at the right edge to signal scroll.
6. Section **Recent documents**, with a "View all" action on the right of the
   header — a vertical list of 4 document rows. Each row: a 76px document
   thumbnail (draw a plausible scanned page — grey text lines on white), title,
   a metadata line (date · page count), and small status badges (e.g. "PDF",
   "Signed", "Reminder").
7. A floating bottom navigation shell (rounded top corners, sitting above the
   content, not edge-to-edge): Home · Folders · centre scan button · Reminders ·
   Settings. Home is selected.

Content must have enough bottom padding that the last row is fully readable above
the navigation shell — nothing may be clipped behind it.

## Design norm — follow this exactly

**Section headers** — 22px SemiBold, in the **primary accent colour**. 20px
horizontal padding, 12px below, 24px above each new section. Sentence case, no
uppercase, no letter-spacing. Optional trailing action ("View all") is 14px
SemiBold in the accent colour, right-aligned on the same baseline.

**This is the screen that tests where the norm stops.** Document rows here are
**not** plain list rows — their content is an unpredictable scanned image, so
each keeps a card container (12px radius, subtle 1px border, no shadow) that
frames the thumbnail. Folder cards likewise stay cards. The norm governs the
**section headers and spacing rhythm** on this screen, not the row containers.
Do not flatten document rows into divider-separated list rows.

**Chips** — pill radius, 36px visual height (48px touch target), 16px leading
icon, 14px SemiBold label.

**Icons** — outline style, uniform stroke weight, no tinted container behind
them. Neutral secondary colour, never the accent, except where an icon *is* the
interactive affordance.

**Type** — row title 15px Bold; metadata 14px Regular in secondary text; badges
12px SemiBold.

## Colour palette — use these exact values

Light: background `#F5F7FA` · surface `#FFFFFF` · surface muted `#F0F3F7` ·
primary `#2F6F5E` · on primary `#FFFFFF` · primary container `#DDEBE6` ·
on primary container `#153B31` · text primary `#17202B` · text secondary
`#536172` · text muted `#647184` · divider `#D2D9E1` · outline `#AEB9C6` ·
icon primary `#344050` · icon secondary `#6F7C8D` · error `#9E3E3E` ·
warning `#8A5A1F`

Dark: background `#090D12` · surface `#111722` · surface muted `#0D1219` ·
surface raised `#192131` · primary `#8FC7B8` · on primary `#052016` ·
primary container `#183C33` · on primary container `#C7E5DC` · text primary
`#F3F6FA` · text secondary `#B6C1D0` · text muted `#8C99AA` · divider `#273140` ·
outline `#3A4657` · icon primary `#D7DEE7` · icon secondary `#8C99AA` ·
error `#E08A8A` · warning `#D2A66D`

The dark accent `#8FC7B8` is a **pale mint**, not a mid green. Section headers in
dark theme must use that exact value — verify it renders pale.

Spacing scale (only these): 4, 6, 8, 10, 12, 16, 20, 24, 32, 40, 48.
Radii (only these): 6, 8, 10, 12, 16, 18, 20, 24, 999 (pill).

## Constraints

- Minimum touch target 48px.
- WCAG AA contrast in both themes (4.5:1 body, 3:1 large text). Check the accent
  on the background for the section headers specifically.
- Design language is "quiet professional": neutral paper surfaces carry the
  screen; the accent appears only in section headers and interactive
  affordances. No gradients, no coloured row backgrounds, no shadows except the
  bottom navigation shell and the centre scan button.

## Deliverable

One HTML file with both themes rendered. Below the mockup, list every place you
deviated from the norm and why — especially any point where the "rows stay cards"
exception felt wrong to you.
