# Mockup prompt — paste this into Claude (design)

**Status (docs audit 2026-10-21):** historical prompt (2026-08). It describes
the pre-redesign UI and is not a specification.

Everything below the line is the prompt. Paste it as-is.

---

You are designing a screen mockup for **BeamDocs**, an Android document scanner
built with Jetpack Compose and Material 3. Deliver a high-fidelity mockup as a
single self-contained HTML page: a 390 × 844 phone frame, rendered twice side by
side — light theme and dark theme. No external assets, no CDN links, inline CSS
only. Use system sans-serif as a stand-in for Roboto Flex.

## What to design

The **Settings** screen. It is a vertically scrolling list of grouped rows. Show
these four sections with these rows (title / subtitle):

**Appearance**
- Theme / System
- Language / English

**Documents**
- Default document type / Invoice
- My signature / Saved on this device
- Reminders / 3 active

**Privacy & security**
- App lock / Off
- Backup / Last backup 4 Aug 2026
- Encrypted backup / Off

**About**
- Version / 1.4.0
- Open source licences

Above the first section, a screen title "Settings" and a promo card:
"BeamDocs Pro — Unlock unlimited scans" with a sparkle icon and a pill-shaped
"Upgrade" button.

At the bottom, a floating bottom navigation shell (5 slots: Home, Folders,
centre scan button, Reminders, Settings) with rounded top corners, sitting above
the content — not a flat edge-to-edge bar.

## Design norm — follow this exactly

This is the whole point of the mockup: it is the reference for a consistency
migration. Do not invent alternatives.

**Section headers**
- 22px, SemiBold, in the **primary accent colour**.
- 20px horizontal padding, 12px below the header, 24px above each new section.
- Sentence case, not uppercase, no letter-spacing.

**Rows**
- No cards. No per-row background, border, shadow, or corner radius. Rows sit
  directly on the screen background.
- Rows are adjacent, separated by a 1px divider **indented to the left edge of
  the row title text** (not to the screen edge). No divider after the last row of
  a section.
- Min height 68px, 20px horizontal padding.
- Layout: leading icon → (title over subtitle) → trailing chevron.

**Icons**
- Leading icon: 24px, outline style, uniform stroke weight, **no container or
  tinted square behind it**, in the secondary icon colour (not the accent).
- Chevron: 20px, in the tertiary text colour, only on rows that navigate.

**Type**
- Row title: 15px Bold. Row subtitle: 14px Regular, secondary text colour.
- Screen title: 27px Bold.

**The promo card is the deliberate exception** — it keeps a 16px radius, a 1px
border, and its own accent-tinted icon container. It should visibly stand apart
from the plain rows. That contrast is intentional; do not normalise it away.

## Colour palette — use these exact values

Light theme
- background `#F5F7FA`
- surface `#FFFFFF`
- surface muted `#F0F3F7`
- primary (accent) `#2F6F5E`
- on primary `#FFFFFF`
- primary container `#DDEBE6`
- on primary container `#153B31`
- text primary `#17202B`
- text secondary `#536172`
- text muted `#647184`
- text tertiary `#647184`
- divider `#D2D9E1`
- outline `#AEB9C6`
- icon primary `#344050`
- icon secondary `#6F7C8D`
- error `#9E3E3E`
- warning `#8A5A1F`

Dark theme
- background `#090D12`
- surface `#111722`
- surface muted `#0D1219`
- surface raised `#192131`
- primary (accent) `#8FC7B8`
- on primary `#052016`
- primary container `#183C33`
- on primary container `#C7E5DC`
- text primary `#F3F6FA`
- text secondary `#B6C1D0`
- text muted `#8C99AA`
- text tertiary `#8C99AA`
- divider `#273140`
- outline `#3A4657`
- icon primary `#D7DEE7`
- icon secondary `#8C99AA`
- error `#E08A8A`
- warning `#D2A66D`

Spacing scale (use only these): 4, 6, 8, 10, 12, 16, 20, 24, 32, 40, 48.
Radii (use only these): 6, 8, 10, 12, 16, 18, 20, 24, 999 (pill).

## Constraints

- Minimum touch target 48px.
- Text contrast must meet WCAG AA (4.5:1 for body, 3:1 for large text) in both
  themes. The accent is used for section headers on the background colour —
  verify that pairing.
- The design language is "quiet professional": neutral paper surfaces carry the
  screen, the accent appears only in section headers and interactive
  affordances. No gradients, no coloured row backgrounds, no shadows other than
  the bottom navigation shell.

## Deliverable

One HTML file with both themes rendered. Below the mockup, list every decision
where you deviated from the norm above and why.
