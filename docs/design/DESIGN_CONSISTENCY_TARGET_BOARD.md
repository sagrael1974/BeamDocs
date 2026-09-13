# Design Consistency Target Board

**Status:** approved target; implementation is tracked by
[`DESIGN_CONSISTENCY_PLAN.md`](../codex/DESIGN_CONSISTENCY_PLAN.md). This board
uses synthetic data only. It is an annotation and QA contract, not a screenshot
set or a claim that every target is already in production.

## Scope and ownership

The board fixes the visual direction and the states that must be checked as the
implementation slices land. Navigation behavior belongs to
[`BeamDocs_App_Flow.md`](../../BeamDocs_App_Flow.md); reusable component, token
and accessibility rules belong to [`BeamDocs_UI_System.md`](../../BeamDocs_UI_System.md).
Product and entitlement facts remain in
[`BeamDocs_Project_Memory.md`](../../BeamDocs_Project_Memory.md).

Related plans retain their non-conflicting completed work, evidence and tests:
[`VISUAL_NORM_ROLLOUT_PLAN.md`](VISUAL_NORM_ROLLOUT_PLAN.md),
[`SETTINGS_IA_PLAN.md`](SETTINGS_IA_PLAN.md),
[`FOLDERS_REDESIGN_PLAN.md`](FOLDERS_REDESIGN_PLAN.md) and
[`UX_AUDIT_FOLLOWUP_PLAN.md`](UX_AUDIT_FOLLOWUP_PLAN.md). Where they conflict
with this board, the explicit 2026-09-06 supersession entries in the owner
documents win; no whole historical plan is superseded.

## Shared chrome stress frame

| Frame | Required outcome | Tokens / components | States to inspect |
| --- | --- | --- | --- |
| Light, 360–412 dp, 100% | Four destinations have visible labels in one floating navigation pill; the separate trailing `Skanuj` action is the only primary action. | `BeamUi` shell metrics; `BeamSurface.surfaceFloating`, `BeamColors.primary`; labelled destination item; Scan action. | selected destination, disabled acquisition, import menu. |
| Dark, 360–412 dp, 100% | Same hierarchy with independently legible raised surfaces; no lavender Material fallback. | Theme surface ladder; `BeamBottomSheet`, `BeamDropdownMenu`. | normal, menu, sheet, dialog. |
| DE, 320 dp, 200% | All four destination labels remain readable through the measured fallback; no clipped text, reduced touch target or hidden destination. Scan remains separate and reachable. | Measured shell host; 48 dp minimum targets; destination label policy. | normal, nested-with-shell, selection hidden. |

The fallback is a measured layout decision, not an icon-only escape hatch. It
may use the approved two-column/row composition defined by Slice 1a only after
the measured all-labelled composition fails.

## Target-state board

| Surface and synthetic state | Hierarchy and primary action | Components and semantic tokens | State annotations / QA signal |
| --- | --- | --- | --- |
| **Start — empty**: no saved documents | Short local-first empty message; `Skanuj` is primary and `Importuj PDF` is secondary. | `BeamEmptyState`, Scan action, `BeamSurface.background`, `BeamColors.primary`, `textPrimary`. | Empty state; import remains discoverable without a global `+`; shell label stress frame. |
| **Start — populated**: `Rachunek za prąd`, `10. gru 2025`, 5 pages | Recent documents lead; Search and compact import affordance are secondary; Scan stays in shell. | Shared document card, top-action pill, `BeamSurface.surface`, `textSecondary`, `BeamColors.primary`. | Long title, no result, last card above shell, one/two-line metadata. |
| **Foldery**: `Praca (12)`, `Nieprzypisane (2)`, reminders | Folder management is primary; `+ Nowy folder` is explicit, shortcuts show counts without decorative alert dots. | Folder shortcut, `BeamFolderRow`, tonal surface, divider, `warning` only for real attention. | Empty/full/pinned, long `Przypomnienia`, one-column shortcut fallback, swipe and selection. |
| **Ulubione**: one starred document | A normal document list filtered by local favorite; Scan stays global rather than duplicating an action rail. | Shared document card, favorite marker, empty state. | Empty favorites, long file name, open/menu/long-press selection. |
| **Ustawienia**: Free and Pro variants | Existing root grouping stays intact; the Pro card changes appearance only, not copy or behavior. | Existing settings rows, grouped surfaces, `secondary` for Pro, `BeamMenuRow`. | Free/Pro, App Lock, dark theme, no root IA regrouping. |
| **Detail**: signed invoice with OCR ready | Rendered PDF dominates; Share, Sign, Reminder and reachable `Więcej` retain their existing behavior. | Document workspace, action rail, OCR panel, shared overflow. | PDF loading/error, OCR collapsed/half/expanded, back collapses OCR first. |
| **PostScanReview — no Smart proposal**: `Umowa najmu` / `Mieszkanie` | Preview then the values Save will commit; sticky `Zapisz` is the only filled primary action. | Preview, name field, folder row, action bar; `focusedBorder`, `primary`, `error`. | Keyboard, blank name, PL/DE 150/200%, discard remains secondary. |
| **PostScanReview — pending Smart proposal** | Name and folder stay visible before the optional proposal; reviewing never silently changes a value. | Same form plus Smart banner; `secondaryContainer`, `secondary`. | Pending/accepted/rejected proposal, manual edit, OCR completion. |
| **Selection**: 3 documents | Explicit selected count; Move, Share and Delete stay labelled and readable. | `SelectionTopAppBar`, `BulkActionBar`, tonal sage container, destructive Clay Red. | One/many, narrow/large text vertical actions, Back/clear/snackbar, TalkBack. |
| **OCR output**: readable recognized letter | Text is selectable and contextual to the visible document; copy and share are compact bottom tools. There is no manual OCR rerun (Slice 16a, Rafael 2026-09-13, supersedes the earlier retry tool). | Persistent OCR panel, `BeamType.cardMeta`, `BeamColors.secondary`, `BeamProgressCard`. | pending, ready, no text, failed, incomplete coverage notice, canonical/fallback parity. |
| **Signature entry**: no saved signature | Entry explains the existing drawing choice and persistence intent without adding a second signature implementation. | Existing source-selection sheet, drawing entry, `BeamBottomSheet`. | saved/not saved, cancel, replacement failure, App Lock. |
| **Welcome**: first run | Short value explanation, local processing and current Free capacity; deliberate continue only. | Welcome header, details disclosure, primary CTA, `surfaceBase`, `primary`. | first run vs Settings information route; no Billing work. |
| **Backup**: configured auto-backup and an error | Simple status is visible first; advanced details disclose without hiding current work/failure or privacy differences. | Existing backup sections, progress/error state, `BeamStatusBanner`. | collapsed/expanded, selected folder, running/failure, restore/password overlays. |

## Cross-slice non-negotiables

- Use named Beam tokens and existing component contracts; do not introduce a
  parallel palette, raw visual constants or decorative gradients.
- Preserve local-only processing. Synthetic titles such as those above are the
  only document content permitted in design artifacts and test imagery.
- Every visual slice checks light/dark, PL/DE/EN resource coverage, 100/150/200%
  text scale and approximately 320/360/412 dp widths where its surface appears.
- A plan's target is pending implementation until its named slice reports code,
  automated evidence and device QA. The board does not reopen completed behavior
  merely to make a static frame look fuller.
