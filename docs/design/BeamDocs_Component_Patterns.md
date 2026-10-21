# BeamDocs Component Patterns

**Status (docs audit 2026-10-21):** draft reference. `BeamDocs_UI_System.md` and
the `core/ui` code win on any conflict.

Status: draft component pattern guide. Use with `BeamDocs_Design_Principles.md`,
`BeamDocs_Design_Tokens.json` and `BeamDocs_UI_System.md`.

This file names the real BeamDocs UI vocabulary. It is a pattern guide, not a
request to extract every component into `core/ui`. Shared extraction should
happen only after repeated production use.

## Component Rules

- Prefer product-named components over vague wrappers.
- Use existing `BeamUi`, `BeamColors`, `BeamRadius`, Material 3 typography and
  localized strings.
- Keep components stable at 48dp touch target minimum.
- Define default, pressed, focused, disabled, loading, selected, error and
  success behavior when the component is interactive.
- Do not nest cards inside cards. Use rows, dividers, spacing or full-width
  sections instead.
- Do not hardcode visible strings or depend on localized labels for logic.
- Repeated semantic components keep one visual contract across screens. A saved
  PDF card on Home, Ulubione, Foldery or search should not gain different
  colors, borders, radius or elevation from call-site flags unless that variant
  is explicitly named and documented.

## Core Components

### `BeamScanFab`

Purpose: global scan entry point.

Rules:
- Scan is an action, not a bottom-navigation destination.
- Home may use the strongest Scan treatment and pulse.
- Non-Home top-level routes should keep Scan available but calmer.
- The tap target remains at least 48dp even when the visual size changes.
- Tap on the FAB starts scan immediately. Long-press expands the FAB into a
  compact capsule with a visible `Import PDF` action; it must not launch the
  SAF picker directly before the user chooses the named action. The expanded
  capsule must include an obvious 48dp collapse affordance, such as a right-side
  close handle, and Back should also collapse it. Import discoverability is
  reinforced by a one-time coach mark, a subtle persistent indicator and a
  Settings/help fallback.
- Do not add broader secondary choices directly into the FAB unless product
  scope explicitly changes the scan/import flow.

### `BeamDocumentCard`

Purpose: rich document summary for Home and visually prominent lists.

Content:
- thumbnail or preview affordance
- two-line-safe document title where space allows
- date, page count, folder and OCR/signature status when available
- compact semantic badge for `do podpisu` or similar document state

Rules:
- Cards must stand apart from the background in light and dark mode through
  shared tonal surfaces.
- Default saved-document cards should not use decorative frames. Borders are
  reserved for selected, focused, destructive, warning or otherwise semantic
  states.
- Use semantic badge tokens, not local hue choices.
- Avoid metadata overload; show what helps the next action.
- Long titles use bounded wrapping or ellipsis, never horizontal overflow.
- Tap opens the document, long-press enters multi-select, and the three-dot menu
  owns single-document actions.

### `BeamDocumentRow`

Purpose: dense document item for library, folder and search contexts.

Rules:
- Thumbnail, title and metadata should be scannable in one vertical rhythm.
- Trailing actions must stay stable and accessible.
- Folder/OCR/status pills may wrap or move to a second line at large font scale.
- The row should communicate title, date/status, page count, folder and relevant
  action when available.

### `BeamFolderRow`

Purpose: folder entry with document count and options.

Rules:
- Folder rows are the primary visual anchor on Foldery.
- Do not add synthetic subtitles to ordinary folders.
- `Bez folderu` is a system/unfiled state exposed through the organization
  layer, not a heavy standalone card unless product direction changes.
- Swipe reveal exposes one action: Options. No swipe delete and no multiple
  revealed actions.
- Search on Foldery root searches custom folders; quick shortcuts disappear
  while searching.

### `BeamPrivacyBadge`

Purpose: short trust signal.

Good labels:
- on-device
- local OCR
- no cloud processing
- stored locally

Rules:
- Use only where the underlying behavior is true.
- Do not overuse trust badges until they become visual noise.
- Never use vague security theater copy such as "military grade" or "AI
  secured".

### `BeamStatusBanner`

Purpose: inline state message for recoverable information, warning or error.

Rules:
- Prefer inline banners over modal interruption when the user can continue.
- Use text plus icon/structure, not color alone.
- Copy must avoid raw paths, URIs, exception messages, OCR text and entity
  values.
- Include retry or next action only when it is actually available.

### `BeamProgressCard`

Purpose: local work status for OCR, export, backup, restore or migration.

Rules:
- Say when work is local/on-device if relevant.
- Loading states should acknowledge the action immediately.
- Do not block preview, share, print, discard or save for background OCR.
- For failures, explain the safe consequence: original document remains
  unchanged, restore was not committed, export can be retried, etc.

### `BeamEmptyState`

Purpose: calm first-use or no-result state.

Rules:
- First-use empty state points to Scan or Import.
- No-result empty state acknowledges the query/filter and offers reset or a
  shorter search.
- Empty states must not become marketing pages.
- Imagery is optional and should support comprehension, not fill space.

### `BeamActionSheetItem`

Purpose: consistent bottom-sheet row for short action lists.

Rules:
- Use for action menus, pickers, filters and short contextual choices.
- Destructive and Pro-gated actions require clear visual treatment.
- Keep sheets shallow; avoid nested sheet flows.
- Every sheet needs title/context and obvious dismissal.

### Feature-Local Bottom Rail

Purpose: one-handed document workspace actions.

Rules:
- Use equal footprints for common actions unless one contextual action deserves
  emphasis.
- Keep labels wrap-safe before truncation.
- Do not put too many document actions in the rail; advanced/risky actions stay
  in overflow.
- Detail rail examples: Share, Text, Folder, or Sign when the document needs
  signature.

### Shared Document Transform Helper

Purpose: consistent document preview gestures.

Rules:
- Double-tap toggles fit and 2x zoom.
- Pinch zoom is bounded.
- Drag is active only while zoomed.
- Offset is clamped to the fitted document bounds.
- Small preview cards should remain launchers when direct pinch would conflict
  with scrolling.

## Screen Patterns

### Home

Primary job: scan/import quickly and return to recent documents.

Rules:
- Recent documents are primary content.
- Import PDF is secondary but discoverable.
- If PDF import is also reachable through FAB long-press, that gesture must be
  taught with a one-time coach mark, signaled by a quiet indicator, available
  through Settings/help copy and dismissible from the expanded capsule; it must
  not replace the one-tap scan path.
- No quick filters directly under search unless product direction changes.
- Search uses a stable command/search surface with a 48dp trailing action.
- Bottom navigation does not own Scan. Scan is a separate bottom-right floating
  action button supplied by `Scaffold.floatingActionButton`.
- Current production uses a vertical recent-document list, not a carousel.
  Reintroducing a carousel, global gradient or encryption/trust card requires a
  new explicit product/design decision.

### PostScanReview

Primary job: check, decide and save.

Rules:
- PDF preview leads the screen.
- `Save document` is the sticky primary CTA.
- OCR runs in the background and never blocks preview, share, print, discard or
  save.
- Discard remains an explicit safe exit.
- Folder selection and rename behavior must preserve pending-vs-committed
  semantics.

### Document Detail

Primary job: inspect and act on one saved document.

Rules:
- PDF preview is the dominant object.
- Keep metadata compact and secondary.
- OCR text belongs in a sheet from the Text action, not as permanent main
  screen content.
- External open, print, rename, A4 copy, mark/remove `do podpisu` and delete
  belong in overflow unless a specific flow needs them surfaced.
- Delete and destructive operations are separated and confirmed.

### PDF Viewer

Primary job: secure local reading of one PDF.

Rules:
- Route by document id, not raw path.
- Keep raw PDF paths out of navigation, UI copy and logs.
- Page indicators are visual affordances with localized accessibility labels.
- Viewer sessions and readable caches must close on background/App Lock
  boundaries according to storage architecture.

### Foldery

Primary job: organize and find documents.

Rules:
- Folder rows are the primary anchor.
- Smart/quick rails are shortcuts, not folder cards.
- Activity panel is supporting context only and never fake activity.
- Keep the global bottom-nav shell and the separate bottom-right Scan FAB, with
  Foldery selected.

### Settings

Primary job: compact control center for app preferences, privacy/security and
document tools.

Rules:
- Free users may see one Pro card; Pro users should not see repeated upsell.
- Privacy/security copy must avoid implying BeamDocs cloud.
- Document-specific tools should open sub-screens rather than overload the
  main settings list.

## Document State Model

Use product states in UI models and copy where possible:

| State | UI meaning |
| --- | --- |
| `localOnly` | Stored and processed on this device. |
| `pendingScan` | Draft scan/import not yet committed as a saved document. |
| `readyForReview` | Preview can be checked and saved. |
| `saving` | Commit is in progress. |
| `saved` | Document is committed locally. |
| `ocrProcessing` | OCR is running locally and should not block core actions. |
| `ocrReady` | OCR text/actions are available. |
| `ocrUnavailable` | OCR failed or is unsupported with safe recovery copy. |
| `needsSignature` | Document is marked `do podpisu`. |
| `signedCopy` | Signed output exists as a separate document/copy. |
| `exportPreparing` | Share/export materialization is in progress. |
| `exportReady` | Explicit user action can share/open/print. |
| `backupReady` | Local backup can be created to a user destination. |
| `restoreStaged` | Restore is prepared but not committed. |
| `restoreFailedSafely` | Restore failed without silent data loss. |

## Anti-Patterns

- Generic content-app cards for every section.
- Multiple competing primary CTAs on task screens.
- Cloud-sounding copy for local work.
- Hidden destructive actions behind gestures only.
- Swipe delete on folders.
- Technical error messages, paths or URIs in dialogs.
- Raw OCR/entity values in trust, Smart or diagnostics copy.
- Local one-off colors that bypass `BeamColors`.
- New spacing/radius constants where `BeamUi`/`BeamRadius` already fit.
- Charts or fake analytics unrelated to document workflows.
