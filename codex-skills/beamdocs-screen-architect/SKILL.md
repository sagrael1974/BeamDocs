---
name: beamdocs-screen-architect
description: Create implementation-ready BeamDocs Android/Compose screen or flow architecture for a new screen, new flow, or substantial redesign. Do not use for small UI fixes or general UI reviews.
---

# BeamDocs Screen Architect

Produce a narrow, implementation-ready brief for a BeamDocs Android/Compose screen. Default to Polish when Rafael has not chosen another language. This skill orchestrates BeamDocs sources of truth; it does not replace them or change production code by itself.

## Scope and mode

Use only for a new screen, a new user flow, an architecture screen spec, or a substantial redesign. First classify the request:

- `extension` — add to an established pattern with the smallest compatible change.
- `redesign-preserve` — improve hierarchy or presentation while retaining product behavior and navigation.
- `redesign-overhaul` — a new information or interaction model; obtain an explicit decision before changing protected behavior.

For a mechanical UI repair, a targeted accessibility correction, a screenshot/code audit, or three alternative directions, route respectively to the local UI rules, `$beamdocs-ui-review`, or `$beamdocs-ui-variants` instead.

## Required context

Read `AI_LESSONS.md`, `BeamDocs_Project_Memory.md`, `BeamDocs_UI_System.md`, and `BeamDocs_Development_Rules.md` before proposing a design. Read `BeamDocs_App_Flow.md` when flow or navigation is involved, and `BeamDocs_Security_Privacy_Architecture.md` for OCR, App Lock, sharing/export, backup, URI handling, or sensitive content.

Before inventing an API, inspect the specific screen, ViewModel/state holder, navigation entry, nearby shared components, and the relevant `BeamUi`, `BeamColors`, `BeamRadius`, and `BeamIcons` usage. Preserve protected areas unless Rafael explicitly scopes their change.

For a new flow or `redesign-overhaul`, also read [competitive-pattern-research.md](references/competitive-pattern-research.md). For every screen, read [screen-consistency-audit.md](references/screen-consistency-audit.md).

## Design constraints

- Keep the local-first promise precise. Never imply uploads, cloud OCR, or sync that does not exist.
- Use established Beam components and semantic tokens; prefer `BeamIcons` and do not create a parallel icon system.
- Keep actionable targets at least 48dp, one main CTA on task screens, and destructive actions separated and protected.
- Design explicit empty, loading, error, offline, and permission states when applicable.
- Treat long Polish/German copy plus 150% and 200% font scale as required layout cases.
- Never surface raw OCR, paths, SAF URIs, document internals, or sensitive entity values in ordinary UI.

## Research for material flow changes

For new flows and substantial redesigns, use 3–5 public sources, prioritizing official product pages, app listings, and official screenshots. Study a UX pattern only: do not copy branding, assets, icons, or pixel layout, and do not download competitor assets. Return this table:

| Flow moment | Public reference | Observed pattern | BeamDocs decision | Consciously rejected |
| --- | --- | --- | --- | --- |

## Required deliverable

Return one concise brief with:

1. Screen goal, selected mode, primary action, and protected behavior.
2. Component tree and reuse map, including a `reuse` or `conscious divergence` entry for each notable choice.
3. Token map tied to existing BeamDocs tokens/components.
4. State contract: data, events, empty/loading/error/offline/permission states, and navigation boundaries.
5. Accessibility and localization requirements, including 48dp and PL/DE at 150%/200% font scale.
6. Privacy-facing copy/data rules, risks, and mandatory implementation QA.
7. The research table when this request requires research.

Do not write a fake repository, navigation contract, or domain model. If a product decision is missing, state the exact decision needed rather than filling the gap with a guess.
