# Foldery Redesign V1 - Planned Contract ADR

**Status (docs audit 2026-10-21):** superseded - do not implement. Foldery was
built along later decisions; current contract: `BeamDocs_Project_Memory.md` ->
Foldery and Current Screens, and `BeamDocs_UI_System.md`.

Original status: `planned` (see the audit status above).
Date: 2026-07-20
Scope: Foldery root only

## Context

BeamDocs Foldery is the top-level local organization surface. The V1 redesign
direction comes from the Figma project `BeamDocs Foldery Redesign V1` and the
small-slice implementation brief attached to the task. This ADR records the
planned target before production implementation starts.

This document is not the active UI-system contract yet. `BeamDocs_UI_System.md`
remains the source of truth for the current shipped Foldery behavior until the
later slices land and final documentation is reconciled.

## Decision

Adopt the following planned Foldery V1 root contract:

- Remove the top-bar search icon from the Foldery root. The top bar should read
  as a calm screen title: `Foldery`.
- Replace smart rail chips with a local content search field at the top of the
  Foldery content.
- Keep search local to Foldery. Early slices search custom folders only; later
  slices may extend the same feature-local state holder to documents.
- Use the placeholder `Szukaj folderów` until document search is implemented.
  After document search lands, update the placeholder to
  `Szukaj folderów i dokumentów`.
- Add a neutral `Wymaga uwagi` panel for real actionable context such as
  reminders and unfiled documents. Do not show fake activity or technical copy.
- Introduce `Przypięte` shortcuts as a lightweight access layer above the full
  folder list.
- Keep `Wszystkie foldery` as the primary library area with full-width custom
  folder rows.

## Planned Slice Boundaries

Slice 0 is documentation only. It must not change Compose code, navigation,
strings, state ownership, `BeamDocs_UI_System.md`, data models or folder
semantics.

Implementation slices should remain narrow:

- Slice 1 owns state foundation, the simplified top bar and folder-only search.
- Slice 2 owns the `Wymaga uwagi` panel.
- Slice 3 removes root chips and applies the new root ordering.
- Slice 4 owns pinned shortcuts and the maximum-four pinned rule.
- Slice 5 owns the `Wszystkie foldery` header, create-folder action and sort.
- Slice 5A owns the empty root state.
- Slice 6 extends search state to documents.
- Slice 7 owns search results UI and the final search placeholder.
- Slice 8 owns create-folder-from-query behavior.
- Slice 9 owns navigation and restoration polish.
- Slice 10 owns final accessibility, QA and source-of-truth reconciliation.

## Product And UX Constraints

- Preserve local-first behavior. Foldery must not imply cloud folders, uploads,
  sync or remote search.
- Do not change route ownership or document-list semantics while redesigning the
  root surface.
- Search state must be feature-local to Foldery and must not mutate the global
  `DocumentsViewModel.searchQuery`.
- Existing system folder concepts such as `Bez folderu` / unfiled documents
  remain intact.
- The global bottom navigation and Scan FAB stay consistent with the current
  top-level shell.
- Accessibility belongs in every implementation slice: 48dp touch targets,
  useful labels, clear focus behavior and PL/DE large-font resilience.

## Open Implementation Notes

- V1 does not add `pinnedAt`, manual reorder or `lastOpenedAt`.
- If the four-pinned-folder limit proves too restrictive, handle `pinnedAt` as a
  separate migration slice rather than widening V1.
- Search back behavior should be specified and tested in the slice that owns the
  state holder: Back first clears IME/focus, then clears query.
- The Figma design should be re-checked at implementation time when MCP access
  is available. This ADR intentionally avoids committing raw Figma dimensions,
  hex values or generated code.

## Verification

For Slice 0:

- `git diff --check`

Later implementation slices must also run the targeted compile and QA listed in
their slice brief.
