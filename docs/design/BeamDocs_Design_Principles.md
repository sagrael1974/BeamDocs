# BeamDocs Design Principles

**Status (docs audit 2026-10-21):** draft reference. Its palette section
predates Quiet Professional (2026-07-25); `BeamDocs_UI_System.md` wins on any
conflict.

Status: draft design contract for BeamDocs UI work.
Primary sources: `BeamDocs_Project_Memory.md`, `BeamDocs_UI_System.md`,
`BeamDocs_App_Flow.md`, `BeamDocs_Security_Privacy_Architecture.md`, and the
current Compose tokens in `core/ui`.

This document replaces generic mobile UI rules with BeamDocs-specific product
principles. It is not a roadmap and does not approve new screens, navigation,
billing behavior, cloud features, storage behavior or data-model changes.

## Product Design Promise

BeamDocs should feel like a private, local-first document desk: fast enough for
everyday scanning, precise enough for sensitive paperwork, and calm enough that
users know what is happening without reading long explanations.

Premium in BeamDocs means:

- clear hierarchy and low visual noise
- fast scan, review, save, organize, sign and export workflows
- local-first privacy signals that are honest and specific
- resilient Polish, German and English layouts at 150% and 200% font scale
- Android-native behavior with Compose and Material 3 discipline
- no decorative complexity where product clarity is still unresolved

## Decision Order

Make UI decisions in this order:

1. Privacy and data safety.
2. Core workflow clarity.
3. Accessibility and localization resilience.
4. Maintainability through existing `BeamUi`, `BeamColors` and `BeamRadius`.
5. Performance and responsiveness.
6. Monetization clarity without dark patterns.
7. Visual polish.

When these conflict, prefer the earlier item. A beautiful screen that weakens
privacy language, hides a destructive action or fails at 200% font scale is not
BeamDocs quality.

## BeamDocs-Specific Principles

One screen, one primary job:
- Home helps users scan/import and return to recent documents.
- PostScanReview helps users check, decide and save.
- Detail helps users inspect and act on one saved document.
- Foldery helps users organize and find documents.
- Settings keeps accountless, privacy and document tools understandable.

Context preservation:
- Use bottom sheets, compact dialogs and overflow menus for secondary document
  actions when the user should stay on the current object.
- Use full screens for focused document work, signing, complex restore and
  multi-step decisions.
- Do not turn simple document actions into navigation journeys.

Calm intelligence:
- Smart Organization, OCR and learned naming should be helpful but humble.
- Do not imply certainty when confidence is weak.
- Do not present model-like features as cloud AI.
- Never expose raw OCR snippets, paths, SAF URIs, entity values or technical
  rule ids as ordinary UI copy.

Local-first trust:
- Prefer concrete language such as "on this device", "local OCR" and "stored
  on your phone" where the feature actually behaves that way.
- Avoid cloud-sounding words for local backup, OCR, Smart Organization or PDF
  processing.
- Export/share warnings must make it clear when data leaves BeamDocs control.

Document-first hierarchy:
- A PDF page, thumbnail, title, folder, date, OCR state and relevant action are
  the core information units.
- Do not add decorative stats, generic cards or fake activity to make screens
  look fuller.
- Cards and surfaces are tools for grouping, not default decoration.

## Accessibility Baseline

BeamDocs uses 48dp as the minimum touch target. Do not downgrade to 44dp.

Every production UI slice must be designed for:

- Android phones around 360dp wide
- Polish and German label length
- 150% and 200% font scale
- TalkBack order for workspace-like screens
- system insets and sticky bottom controls
- dark and light theme contrast

Do not shrink important text below the design system to make a layout fit.
Reflow, stack, shorten copy or move secondary actions to a sheet/overflow.

## Action Hierarchy

Task screens should have one primary CTA. Secondary actions should be arranged
by intent:

- fast repeated actions: bottom rail or compact action row
- less common safe actions: overflow or bottom sheet
- destructive actions: visually separated confirmation
- Pro actions: clearly marked, never disguised as unavailable core behavior

Examples:

- PostScanReview: `Save document` is the sticky primary CTA.
- Detail: Share/Text/Folder can live in the rail; advanced actions live in
  overflow.
- Signature: signing controls should stay reachable without hiding the preview.
- Backup/restore: confirmations must describe local file and data-safety
  consequences without raw paths or exception text.

## State Language

BeamDocs UI states should be explicit and product-named:

- local-only
- pending scan
- ready for review
- saving
- saved
- OCR processing
- OCR ready
- OCR unavailable
- needs signature
- signed copy
- export preparing
- export ready
- backup ready
- restore staged
- restore failed safely

Avoid generic or misleading states such as "AI thinking", "syncing", "cloud
backup", "uploaded", "smart complete" or "secure" unless the specific boundary
is true and explainable.

## Dark Mode Decision

The palette decision is closed for the current redesign baseline:
light mode uses an iOS-style inverted elevation model with app background
`#FFFFFF`, primary cards/surfaces `#F7F8FA`, raised/secondary surfaces
`#F2F3F5`, muted controls `#EEF0F2`, pressed subtle state `#E8EAED`, border
`#E1E4E8`, primary text `#111827`, secondary text `#4B5563`, muted text
`#6B7480`, primary interactive green `#20794F`, on-accent `#FFFFFF` and subtle
selected/accent background `#E3F7EC`. Dark mode uses background `#121212`,
surface `#1C1C1C`, elevated surface `#242424`, border `#2E2E2E`, primary text
`#F2F2F2`, secondary text `#A8A8A8`, muted text `#8F8F8F`, primary interactive
mint `#76E4B1`, pressed `#4BCF91`, on-accent `#0F2A1D` and subtle
selected/accent background `#16332A`.

Rules:

- accent is reserved for interactive emphasis such as buttons, FABs and
  selected fills
- neutral document text, dates and metadata stay neutral unless they are
  directly actionable
- do not reintroduce gold/yellow as primary dark-mode UI; use warning/premium
  tokens only for explicit warning or monetization semantics
- do not generate neutral dark surfaces from `primary` as a Material seed
  palette
- map new component roles to existing semantic tokens before adding colors

## Non-Goals

These principles do not approve:

- cloud OCR or document processing
- required accounts
- new navigation destinations
- broad storage permissions
- fake analytics dashboards
- generic onboarding/marketing screens
- large shared component libraries before repeated production use
- charts or visualization patterns unrelated to BeamDocs document workflows

## Review Checklist

Before a BeamDocs UI change is accepted, check:

- the screen has one clear primary job
- primary and destructive actions are unmistakable
- privacy copy is honest and local-first
- no raw sensitive values are shown or logged
- touch targets are 48dp or larger
- PL/DE text survives narrow phones and 150%/200% font scale
- components use existing `BeamUi`, `BeamColors` and `BeamRadius`
- card/surface use improves scanning instead of adding decoration
- empty, loading, error, disabled, pressed, focused and selected states are
  covered where relevant
- screenshot/device QA is run or explicitly deferred for layout-sensitive work
