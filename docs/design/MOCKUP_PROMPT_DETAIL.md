# Mockup prompt — Document detail screen

**Status (docs audit 2026-10-21):** historical prompt (2026-08). It describes
the pre-redesign Detail and is not a specification.

Paste everything below the line. Self-contained; do not paste the other prompts
with it.

---

You are designing a screen mockup for **BeamDocs**, an Android document scanner
built with Jetpack Compose and Material 3. Deliver a high-fidelity mockup as a
single self-contained HTML page: a 390 × 844 phone frame, rendered twice side by
side — light theme and dark theme. No external assets, no CDN links, inline CSS
only. System sans-serif stands in for Roboto Flex.

## What to design

The **Document detail** screen — what opens when a document is tapped. This is
the densest screen in the app and mixes content, status and actions. Top to
bottom:

1. Top bar: back arrow, overflow (⋮) menu, and a favourite (star) toggle.
2. Header block: document title "Invoice — Stadtwerke März 2026" (may wrap to two
   lines), and a metadata line: "4 pages · 1.2 MB · 3 Aug 2026".
3. Preview: a large PDF page preview, ~340px tall, showing a plausible scanned
   invoice, with a page indicator "1 / 4" overlaid at the bottom.
4. A primary action button, full width, filled accent: "Sign document".
5. A row of secondary actions, evenly spaced, each an icon above a short label:
   Share · Export · Rename · Move.
6. Section **Details** — a list of label/value rows: Type / Invoice ·
   Folder / Invoices · Created / 3 Aug 2026 · Reminder / 12 Aug 2026.
7. Section **Text recognition** — a status row reading "Text recognised ·
   1 842 characters" with a "View text" action, plus a compact suggestion strip:
   "Looks like an invoice. Set type to Invoice?" with Accept / Dismiss actions.
8. Section **Danger zone** — a single destructive row: "Delete document", in the
   error colour, with a trash icon.

## Design norm — follow this exactly

**Section headers** — 22px SemiBold, in the **primary accent colour**. 20px
horizontal padding, 12px below, 24px above each new section. Sentence case, no
uppercase, no letter-spacing.

**Rows** (the Details section, and the Danger zone row) — no cards. No per-row
background, border, shadow, or corner radius. Rows sit directly on the screen
background, adjacent, separated by a 1px divider **indented to the left edge of
the row title text**, and **no divider after the last row of a section**. Min
height 68px, 20px horizontal padding.

**Icons** — outline style, uniform stroke weight, 24px, **no tinted container
behind them**, in the secondary icon colour. Never the accent. The one exception
is the Danger zone icon, which takes the error colour along with its label.

**This screen is where the norm is least settled — resolve these three:**

1. *The suggestion strip.* It is transient, actionable and must be noticeable
   without shouting. Give it a container distinct from the plain rows (a subtle
   accent-tinted surface, 10px radius) — but it must not read as loud as the
   primary button. Show your solution.
2. *The secondary action row.* Four icon+label targets. Decide whether they are
   bare (no container, like the row icons) or tiles with a container, and commit
   to one. State which and why.
3. *The Details section.* Label/value pairs, not navigation — most rows have no
   chevron. Decide how a tappable row differs visibly from a read-only one, given
   there is no card outline to lean on.

**Type** — row title 15px Bold; value / subtitle 14px Regular in secondary text;
button label 14px SemiBold; screen title 22px Bold.

## Colour palette — use these exact values

Light: background `#F5F7FA` · surface `#FFFFFF` · surface muted `#F0F3F7` ·
primary `#2F6F5E` · on primary `#FFFFFF` · primary container `#DDEBE6` ·
on primary container `#153B31` · text primary `#17202B` · text secondary
`#536172` · text muted `#647184` · divider `#D2D9E1` · outline `#AEB9C6` ·
icon primary `#344050` · icon secondary `#6F7C8D` · error `#9E3E3E` ·
error container `#F2DADA` · warning `#8A5A1F`

Dark: background `#090D12` · surface `#111722` · surface muted `#0D1219` ·
surface raised `#192131` · primary `#8FC7B8` · on primary `#052016` ·
primary container `#183C33` · on primary container `#C7E5DC` · text primary
`#F3F6FA` · text secondary `#B6C1D0` · text muted `#8C99AA` · divider `#273140` ·
outline `#3A4657` · icon primary `#D7DEE7` · icon secondary `#8C99AA` ·
error `#E08A8A` · error container `#462323` · warning `#D2A66D`

The dark accent `#8FC7B8` is a **pale mint**, not a mid green. Section headers in
dark theme must use that exact value — verify it renders pale.

The PDF preview renders a white page bitmap in **both** themes. Any chrome drawn
on top of it (page indicator, controls) must stay legible against white and must
not follow the dark theme.

Spacing scale (only these): 4, 6, 8, 10, 12, 16, 20, 24, 32, 40, 48.
Radii (only these): 6, 8, 10, 12, 16, 18, 20, 24, 999 (pill).

## Constraints

- Minimum touch target 48px.
- WCAG AA contrast in both themes (4.5:1 body, 3:1 large text), including the
  error colour on the background and the accent on the background.
- Design language is "quiet professional": neutral paper surfaces carry the
  screen; the accent appears only in section headers, the primary button and the
  suggestion strip. No gradients, no shadows other than the primary button.

## Deliverable

One HTML file with both themes rendered. Below the mockup, answer the three open
questions above explicitly, and list every other deviation from the norm.
