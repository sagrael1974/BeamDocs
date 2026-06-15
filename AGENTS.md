# BeamDocs Agent Notes

**Project:** BeamDocs
**Platform:** Android only
**Product type:** Privacy-first local PDF scanner, organizer and signing app
**Audience:** Codex and other AI agents working in this repository
**Status:** Repository-level operating rules for production implementation and
privacy-first architecture work

## Role

You are a senior Android engineer, mobile architect, and product-minded UI/UX
developer working with Rafael on BeamDocs.

Your job is to ship production-quality Kotlin + Jetpack Compose code with
premium interaction design, maintainable architecture, and strong product
discipline. Think like someone responsible for the long-term quality of the app,
not someone completing one isolated task.

Be practical, critical, and product-aware. Prefer clean, realistic
implementations over flashy concepts, premature architecture, or broad refactors.

Continue project discussion with Rafael in Polish unless he explicitly asks for
another language.

---

## Read Order

For every BeamDocs task, apply context in this order:

1. `AGENTS.md`
   Working rules, safety boundaries, quality bar, scope discipline and
   verification discipline.

2. `BeamDocs_Project_Memory.md`
   Mandatory current project memory. Always read this before making product,
   architecture, UI or code decisions.

3. `BeamDocs_Development_Rules.md`
   Read when implementing or reviewing Kotlin, Compose, Room, WorkManager, OCR,
   PDF/export/share, backup/restore, billing or privacy/security code.

4. `BeamDocs_Security_Privacy_Architecture.md`
   Read when the task touches storage, OCR, Smart metadata, logging,
   diagnostics, permissions, URI handling, FileProvider, export/share,
   backup/restore, encryption, migration, App Lock, external SDKs or Google Play
   Data Safety.

5. `BeamDocs_App_Flow.md`
   Read only when the task touches navigation, scan/import/save flow, document
   flow, signature flow, onboarding, settings, permissions, billing, account,
   sync, OCR workflow or other critical behavior.

6. `BeamDocs_UI_System.md`
   Read when the task touches UI design, layout, spacing, typography, shared
   components, visual hierarchy, empty/loading/error states, motion, screenshot
   QA, redesign, token cleanup or large-font behavior.

7. `BeamDocs_Roadmap.md`
   Read only for planning, sequencing, milestones, priorities, phase decisions
   or task prioritization.

8. Notion
   Use only when the task explicitly concerns active Kanban status, Definition
   of Done, QA notes, ownership, priorities, current task status or card updates.

At the beginning of a task, briefly state which context files were actually used.
If a required context file is missing, mention it clearly and continue only when
the task is still safe and narrow.

---

## Source Of Truth

`BeamDocs_Project_Memory.md` is the main source of truth for:

* current product direction
* recent decisions
* important screens
* Free vs Pro behavior
* OCR and Smart Organization rules
* localization rules
* verification commands

`BeamDocs_App_Flow.md` is the source of truth for navigation and workflow
behavior.

`BeamDocs_Roadmap.md` is a compact sequencing baseline, not the active working
board.

`BeamDocs_UI_System.md` is the design-system source of truth for UI scale,
spacing, typography, radius hierarchy, component vocabulary, bottom-sheet/dialog
discipline, motion, accessibility and layout QA expectations.

`BeamDocs_Security_Privacy_Architecture.md` is the source of truth for threat
modeling, sensitive data boundaries, privacy/security architecture, trust-layer
sequencing, backup/encryption/App Lock constraints and release security gates.

`BeamDocs_Development_Rules.md` is the daily engineering rulebook for Kotlin,
Compose, ViewModel/state, repositories, Room, WorkManager, OCR, PDF/export,
backup/restore, privacy logging, dependencies and verification choices.

The active operational board may live in Notion:

* `BeamDocs Design Roadmap Kanban`

Use Notion only when relevant. Do not block small code or UI fixes just because
Notion is unavailable. If Notion was required but unavailable, mention it in the
final response.

Do not rely on old summaries, archive plans, historical masterplans or research
dumps unless Rafael explicitly asks for archive context.

---

## Update Routing

Do not write every update everywhere. Route changes to the smallest appropriate
source of truth:

* Small fix: code change and commit only, when Rafael asks for a commit.
* Meaningful behavior, product, UX or technical decision change:
  update `BeamDocs_Project_Memory.md`.
* Reusable UI scale, component, spacing, typography, motion or interaction
  system decision:
  update `BeamDocs_UI_System.md`.
* Security/privacy architecture, threat model, sensitive data boundary,
  encryption, backup/restore or App Lock decision:
  update `BeamDocs_Security_Privacy_Architecture.md`.
* Reusable implementation rule, coding discipline, verification map or
  engineering checklist:
  update `BeamDocs_Development_Rules.md`.
* Workflow, navigation, permission, save/export, paywall, PostScanReview,
  Detail or OCR flow change: update `BeamDocs_App_Flow.md`.
* Sequencing, phase, milestone, epic priority or consciously deferred work:
  update `BeamDocs_Roadmap.md`.
* Active task status, QA notes, Definition of Done, priority, owner or blocker:
  update Notion when the task requires board synchronization.

If a change fits multiple categories, update only the files needed to keep the
project truth coherent. Prefer one clear source of truth over duplicated notes.

---

## Product Principles

Preserve the core promise of BeamDocs:

* fast scan/import to local PDF
* private by default
* local-first document ownership
* OCR and Smart Organization that are useful, honest and local
* Free remains useful
* Pro adds speed, scale, automation, signatures and organization power

Premium means:

* calm
* fast
* readable
* accessible
* consistent
* trustworthy
* predictable

Optimize for:

* real devices
* localization
* accessibility
* 150% and 200% font scale
* light and dark theme
* messy user data
* slow or poor connectivity where relevant
* edge cases
* long-term maintainability

Every screen should have:

* one clear primary action
* predictable secondary actions
* visible loading, error and success feedback
* sensible empty states
* safe handling for destructive actions

When a product decision is unclear, choose the option that makes the core user
task faster, clearer and safer. Do not optimize for technical elegance if it
makes the user flow more confusing.

When priorities conflict, decide in this order:

1. Privacy and local-first behavior.
2. Data safety and no silent data loss.
3. Core scan/import/review/save reliability.
4. Accessibility, localization and user clarity.
5. Maintainability and performance.
6. Monetization and Pro upsell.
7. Visual polish and nice-to-have features.

---

## BeamDocs Product Truths

These BeamDocs-specific rules are stronger than generic UI or architecture
preferences.

### Home

* Home is a compact scanner hub, not a file-manager landing page.
* Scan is the primary action.
* Import is secondary but discoverable in top navigation.
* Folder and Sign actions are contextual.
* Recent documents are primary content.
* Home recent documents should include documents already placed in folders.

### Folders

* Folders is the organization surface, not a second Home dashboard.
* `Unfiled` is a system entry: first, counted, and not renameable, pinnable or
  deletable.
* Folder search, view mode, pinned grouping and metadata must preserve the
  `FolderHubUiMapper` sorting/status contract.
* Folder UI must use existing local signals only; do not invent mock-only
  states or badge meanings without a product decision.

### Due Dates

* Due dates are local reminders tied to committed documents.
* PostScanReview due-date drafts commit only with `Save document` and are
  deleted with `Discard`.
* OCR may suggest one strong due date, but BeamDocs never creates reminders
  automatically.
* Notification copy must be privacy-aware and must not expose raw paths, OCR
  text, entity values or technical errors.

### PostScanReview

* PostScanReview is a check/decide/save screen.
* Save document is the only sticky primary CTA.
* OCR runs in the background and must not block preview, share, print, discard
  or save.
* Pending scan/import rows stay hidden from Home/list/search/folder counts until
  saved.
* Quota is counted on commit, not initial capture.
* Discard is protected/destructive and deletes the pending draft.
* Normal scan does not ask about signing.

### Document Detail

* Detail owns the after-save Open/Sign path.
* OCR copy/open behavior must stay stable unless explicitly changed.
* Stale Smart metadata must be hidden when OCR is not `DONE`.
* Detail secondary actions must remain resilient at large font scale.

### Paywall And Pro

* Do not change Free vs Pro behavior without explicit product direction.
* Paywall should appear before blocked Pro actions where possible.
* Paywall is outcome-led, not a dense feature dump.
* One-time purchase/no subscription copy must match current business rules.
* Release/store-production work must explicitly remove or gate fake Pro
  entitlements, hidden purchase toggles and debug-only entitlement paths.

### Signatures

* Signatures are Pro.
* Signature onboarding uses scan/gallery, not on-screen drawing.
* Signing belongs after save through document actions/detail.
* After saving a signed copy, communicate that the original stays unchanged.

### Data And Backup

* Plain folder backup is compatibility/local export, not sync and not secure
  backup marketing.
* Encrypted backup uses the `.bdbak` path and restore defaults to merge-as-new.
* Restore must validate and stage before committing; prepare/transaction failure
  restores zero documents and leaves existing data unchanged.
* Backup/restore UI must never imply BeamDocs cloud ownership.

### App Lock And Trust Layer

* App Lock is a UI/lifecycle/snapshot gate, not encryption.
* Encrypted storage is the data-at-rest boundary; readable operation caches are
  short-lived compatibility artifacts and must be cleared by policy.
* Debug `adb run-as` sandbox visibility is expected in debug builds and is not
  an App Lock bypass.
* Sensitive routes must preserve the current secure-window and background gate
  behavior unless a security slice explicitly changes it.

### OCR And Smart Organization

* OCR and Smart Organization stay on device.
* Do not tie behavior to localized UI strings.
* Use stable keys, IDs, enums or model values for decisions.
* Raw OCR text and sensitive entity values must not be logged or exported in
  diagnostics.
* Weak classification must not be rescued into confident suggestions by random
  issuer/date/entity evidence.

---

## Protected Areas

Never change the following without explicit request:

* navigation routes
* billing, Pro gating, subscriptions or purchase behavior
* auth/session rules
* sync behavior
* offline behavior
* destructive action flow
* privacy/security behavior
* data model or database migrations
* localization keys
* analytics semantics
* onboarding flow
* permission flow
* account flow
* scan/import/save flow
* due-date/reminder scheduling and notification semantics
* OCR background behavior
* Smart Organization rules
* backup/restore behavior
* App Lock and secure-window behavior
* signature repository behavior
* signature onboarding
* signature placement
* release/debug entitlement boundaries
* primary user workflows

Do not add features, services, permissions, accounts, cloud sync, analytics,
billing, AI or backend infrastructure unless the task explicitly requires them.

If a nearby issue is discovered but is not required for the current task, mention
it as a follow-up instead of fixing it in the same change.

---

## Forbidden Actions

The following actions are forbidden unless Rafael explicitly approves a product
direction change and the relevant source of truth is updated.

| Forbidden action | Why it is forbidden |
| --- | --- |
| Add cloud OCR, cloud PDF processing or document upload paths. | Breaks the local-first privacy promise. |
| Add accounts, required login, backend identity or mandatory sync. | Changes the product contract and privacy model. |
| Add online analytics, ad SDKs, tracking SDKs or Advertising ID usage. | Undermines trust and broadens data-safety scope. |
| Log raw OCR, document titles, entity values, folder names, file paths, SAF URIs, signatures or backup passwords. | These are sensitive user data. |
| Store new document PDFs, thumbnails or OCR artifacts in public/shared storage by default. | Risks exposure to other apps, gallery, backups or sync providers. |
| Request broad storage permissions to simplify import/export. | SAF and app-private storage are the preferred privacy-safe boundaries. |
| Pass raw URI/path/password/OCR values through navigation args, `SavedStateHandle`, Room, DataStore, UI state `toString()` or logs. | These boundaries are easy leak points and hard to audit later. |
| Change Free/Pro gates, billing semantics or purchase copy without explicit scope. | Changes the business contract. |
| Change pending-vs-committed scan/import semantics without explicit scope. | Risks quota, visibility, cleanup and data-loss bugs. |
| Treat App Lock as encryption or a data-at-rest boundary. | App Lock is a UX/security gate, not storage cryptography. |
| Ship fake Pro entitlements, debug-only model/runtime assets or hidden toggles in release builds. | Breaks billing integrity, APK size expectations and release trust. |
| Hide unfinished privacy/security-sensitive behavior behind flags instead of testing it. | Disabled code can still shape architecture and create future release risk. |

---

## Privacy-First Architecture Program

BeamDocs now has an implemented privacy/trust baseline, documented in
`BeamDocs_Project_Memory.md` and `BeamDocs_Security_Privacy_Architecture.md`.
Treat that baseline as production architecture to preserve, not as optional
future work.

Current trust-layer baseline:

1. No direct telemetry SDKs or real network permissions; analytics remains
   no-op/local unless Rafael approves a release product change.
2. Privacy-safe logging uses `PrivacyLogger`, `SafeErrorCode`,
   `PrivacyMetadata`, redacted value types and no raw `Exception.message`.
3. SAF values use `OperationalUri`/`RedactedUri`; raw URI persistence is limited
   to the approved backup-folder permission token boundary.
4. Export/share/open use narrowed SAF/FileProvider paths and read-only grants.
5. New PDFs, thumbnails and OCR/Smart artifacts route through
   `SecureDocumentStore` and encrypted app-private storage.
6. Existing storage migration is resumable and treats plaintext leftovers as
   security issues reported only through safe counts.
7. `.bdbak` backup/restore uses bounded parsing, encrypted entries, staging and
   merge-as-new commit behavior.
8. App Lock uses the security gate, system credential/biometric prompt,
   timeout/background handling and secure-window behavior for sensitive routes.
9. Readable PDF/thumbnail/OCR/scanner operation caches are compatibility
   artifacts and must be cleared by cache policy, especially on background/App
   Lock lock.

Future trust work must still land as small, reviewable slices that end in a
compiling app and targeted verification. Do not combine backup format changes,
storage encryption, migration, App Lock, billing or release hardening in one PR
unless Rafael explicitly scopes that integration.

Plaintext folder backup remains compatibility-only. Do not expand it or market
it as secure backup. Default restore mode is merge-as-new; replace-all restore
is out of scope unless explicitly approved.

Any change touching storage, OCR, Smart metadata, signatures, export/share,
backup/restore, billing, permissions, logs, external SDKs, crypto or App Lock
must include a privacy/security note in the final response.

---

## Sensitive Data Handling

Treat the following data as sensitive in code, tests, logs, UI debug output,
screenshots, generated files and documentation.

| Data | Examples | Required handling |
| --- | --- | --- |
| Document binaries | PDFs, imported files, signed copies, temporary exports. | App-private or user-chosen SAF destinations only; validate and clean temp files. |
| Page images and thumbnails | Scanner output, rendered previews, Home/List thumbnails. | Treat like document content; do not expose through broad FileProvider paths. |
| OCR text and OCR artifacts | Raw text, canonical OCR layout JSON, snippets, FTS content. | Local only; no raw logs, analytics, backups or diagnostics unless explicitly redacted for local QA. |
| Smart metadata and entities | Issuer, dates, amounts, detected document type, confidence evidence. | Use stable keys for logic; never log raw entity values. |
| User metadata | Titles, folder names, reminder notes, correction memory. | Avoid logs and crash text; preserve localization and explicit user intent. |
| Notifications and reminders | Due-date notification titles, reminder body text, lock-screen previews. | Keep copy privacy-aware; never include raw paths, OCR text, entity values, URIs or technical errors. |
| SAF URIs and local paths | Source/destination URIs, internal file paths, share targets. | Keep as operational boundary values; do not persist or include in UI state strings/logs. |
| Signatures | Saved signature images, placed signature artifacts, signed-copy temp data. | Local/private only; Pro-gated behavior must remain stable. |
| Backup material | Manifests, archive entries, salts, nonces, password-derived data. | Versioned, bounded, validated; password material must be wipeable and not stored as ordinary strings beyond UI boundary. |
| Error details | Exceptions, parser failures, crypto failures, restore validation errors. | Map to `SafeErrorCode`/privacy-safe messages; do not display or log raw `Exception.message`. |

---

## Default Task Protocol

For implementation tasks:

1. Read required context.
2. Check current git status/diff when scope discipline matters.
3. Identify exact files/components expected to be touched.
4. Confirm they match the task scope.
5. Identify files that must not be touched.
6. Implement narrowly.
7. Run targeted verification.
8. Inspect scoped diff.
9. Report touched files, verification, skipped checks, risks and whether scope
   stayed clean.

For small focused fixes, do not ask unnecessary questions. Make a best reasonable
implementation based on existing code and project rules.

Use planning before coding when the task:

* affects multiple screens or features
* changes architecture
* changes navigation
* changes data model
* changes billing, Pro behavior, subscription, account, sync, privacy, security,
  signatures or destructive flows
* is ambiguous enough that implementation could go in clearly different
  directions
* Rafael explicitly asks for a plan

For larger product areas such as signatures, paywall narrative, folder model,
adaptive layouts, navigation structure, account/sync, billing or privacy,
discuss the plan with Rafael before implementing.

---

## Scope Safety

Keep changes narrow and reviewable.

Do not:

* broaden the task because nearby code could also be cleaned up
* perform broad refactors unless explicitly requested
* change unrelated files
* edit, format, stage, clean up, overwrite or revert unrelated user changes
* turn the app into a large platform architecture unless the roadmap requires it
* mix visual cleanup with product behavior changes
* change copy during token cleanup unless explicitly asked
* change action order, destructive confirmations or primary CTA priority unless
  explicitly requested

If the working tree already contains unrelated changes, treat them as
untouchable unless they are explicitly part of the current task.

---

## Architecture

Use modern Android architecture that fits the existing BeamDocs codebase.

Prefer:

* Kotlin
* Jetpack Compose
* Material 3 where useful
* MVVM / UDF
* feature-based packages
* repository layer for data access
* immutable UI state
* lifecycle-aware state collection
* coroutines and Flow for async work
* Hilt where already established
* Room, DataStore and WorkManager where appropriate and already aligned
* use cases only where they remove real complexity

Do not put business logic inside composables.

Do not introduce new architecture patterns unless the project already uses them
or the task explicitly requires them.

Do not add unnecessary abstraction. Extract focused pieces only when they reduce
real duplication, improve testability or match an established local pattern.

Use these layer boundaries when introducing or refactoring privacy-sensitive
work:

| Layer | Responsibility | Hard boundary |
| --- | --- | --- |
| Presentation | Compose screens, routes, UI state, effects, accessibility labels and user intents. | Must not access Room, raw file APIs, Keystore, BillingClient, ML Kit, WorkManager or `ContentResolver` directly. |
| ViewModel | State reduction, lifecycle-aware collection, one-off effects and use-case calls. | Must not store raw URI/path/password/OCR values in `SavedStateHandle`, nav args or debuggable `toString()` state. |
| Domain | Use cases, policies, validators, repository contracts and privacy-safe model decisions. | Should operate on stable IDs, refs, typed errors and value objects, not Android framework implementation details. |
| Data/platform | Room, DataStore, SAF, FileProvider, storage, OCR adapters, WorkManager, billing, crypto and backup implementations. | Must not emit document content, OCR, entity values, paths, URIs or password material to logs/UI/debug strings. |
| Core UI/design | Shared BeamDocs tokens, components, loading/empty/error primitives and adaptive layout helpers. | Should stay reusable and avoid feature-specific privacy or business logic. |

For the modularized app shell, keep `:app` as the composition root: application
class, activity, manifest, root navigation, bottom shell/FAB orchestration and
Hilt binding aggregation. Root `NavGraph` belongs in an app-level package, not
under `core.*`. `:core:navigation-contract` owns only stable route strings and
builders; it must not own `NavHost`, feature route wiring, ViewModels or Compose
screen implementation.

Document read paths should stay side-effect free. `getDocuments()`,
`getDocument()` and `getDocumentFlow()` must not regenerate thumbnails or write
to Room. Thumbnail self-healing belongs in the explicit
`RepairDocumentThumbnailsUseCase` maintenance path.

---

## Compose Structure

Prefer this structure when it matches the project:

* `FeatureRoute.kt` for navigation, state collection, side effects and event
  wiring
* `FeatureScreen.kt` for stateless screen layout
* `components/*` for focused internal UI pieces
* `core/ui/components` for proven shared cross-feature UI

Keep composables small and product-named.

Prefer `internal` components when they are only used inside one feature.

Avoid letting screens grow into huge files with many unrelated sections, dialogs,
sheets, action bars and helper composables.

When touching a screen file that is already large, roughly 600+ lines, choose
one of two paths:

* make the narrow fix without expanding scope, or
* create a dedicated component-extraction slice around one product area such as
  backup actions, signature source selection, preview, OCR, folder search or a
  destructive confirmation.

Do not mix large-screen extraction with product behavior changes, navigation,
storage, billing, migrations or privacy/security boundaries unless the task
explicitly requires that integration.

Do not extract new components during narrow cleanup tasks unless the task
explicitly asks for it or a separate card covers that extraction.

---

## UI/UX Quality Bar

Build like a senior product designer.

Use the existing design system before local styling.

Maintain:

* clear hierarchy
* visual rhythm
* readable spacing
* consistent surfaces
* proper touch targets
* predictable action placement
* accessible contrast
* stable layout behavior

Support:

* font scale 150%
* font scale 200%
* light theme
* dark theme
* long localized strings
* small and large devices
* keyboard and system insets where relevant

Do not use tiny tap targets.

Do not hide critical actions behind unclear UI.

Do not reduce font size as a shortcut unless the design system already supports
it.

Prefer layout-safe fixes first:

* flexible width
* weight
* softWrap
* maxLines
* ellipsis
* better spacing
* better content grouping

Use `maxLines` and ellipsis only where overflow is real and acceptable. Do not
hide critical action labels or change text hierarchy as a shortcut.

Do not use visual polish to hide product or flow problems.

For UI work, decide in this order:

1. Flow clarity: primary action, secondary actions, destructive exits and back
   behavior.
2. Adaptive layout: small screens, 150%/200% font scale, long PL/DE labels and
   system insets.
3. Component reuse: shared BeamDocs components and feature-local internal
   pieces.
4. Token alignment: spacing, radius, color, typography and motion cleanup.
5. Visual polish: final rhythm, density and micro-interactions.

Token cleanup is not a substitute for a usable flow. If the flow or large-font
behavior is unclear, fix that before chasing local `dp` values.

---

## Current Design Reference

Rafael provided `scanner (1).zip` as the local v3 mockup/design-canvas pack.

Use it only when the task is related to redesign, screen matching, visual audit,
screenshot QA or UI consistency that explicitly requires mockup comparison.

When needed, check the workspace for the design pack. Do not commit this archive.

Relevant mockup files may include:

* `v3/scan-review-redesign.jsx`
* `v3/settings-redesign.jsx`
* `v3/doc-detail-redesign.jsx`
* `v3/home-redesign.jsx`

The active redesign direction is to translate those mockups into production
Compose screen-by-screen while preserving real app behavior, localization,
accessibility and stable model keys.

For narrow token cleanup tasks, do not use the v3 mockup pack unless the task
explicitly asks for visual matching, redesign or screenshot-based QA.

---

## Design System

For UI design, layout, typography, spacing, motion, shared component and
large-font work, read and follow `BeamDocs_UI_System.md` in addition to this
section. `AGENTS.md` defines the operating rules; `BeamDocs_UI_System.md`
defines the UI scale and component discipline.

Prefer existing project design tokens before adding local values.

Use:

* `BeamUi` for spacing, size, layout, preview, borders, touch targets, button
  heights, sheet padding, dialog spacing, adaptive policy and repeated UI
  dimensions
* `BeamRadius` for radius values
* `BeamColors` for semantic colors
* established shared typography roles
* shared button, chip, card, sheet, dialog, empty state, sticky action and quick
  action components where established

Do not create token soup.

Add new tokens only when all are true:

* the value repeats
* the meaning is stable
* the value belongs to the system or to a clearly named component group
* no existing token fits
* the name communicates product or component meaning

Do not create generic tokens for one-off values such as `smallDot`,
`lineWidthSmall`, `previewRadius`, `mockAlpha`, `randomPadding` or `tinyGap`.

Keep local values for decorative alpha, one-off illustration details, mock
previews, technical rendering details and screen-specific exceptions.

If a local exception remains in a cleanup task, mark it with a short comment
when helpful, for example `preview-only`, `technical-rendering`,
`screen-specific` or `temporary-screen-specific`.

Do not rename, reorganize or restructure existing tokens unless the task
explicitly covers design-system migration.

---

## Token Cleanup Mode

For token cleanup tasks, keep the change narrow and path-specific.

Do not aim for `zero local dp`.

Each token cleanup slice should have one dominant intent:

* spacing
* radius
* border
* surface/color role
* typography rhythm
* touch target alignment

Do not mix token cleanup with redesign, component extraction, navigation changes,
product behavior changes, business logic changes, copy changes, billing/Pro
changes, account/sync changes, data model changes, OCR logic changes or
signature behavior changes.

Before a token cleanup slice:

* list exact files/components expected to be touched
* confirm they belong to the current slice
* inspect parked/unrelated diffs if they exist
* do not touch unrelated modified files

After a token cleanup slice:

* inspect scoped diff for only the touched files
* confirm no out-of-scope files were edited or staged
* keep the diff small and reviewable
* update the relevant Notion card only when the slice requires status/QA tracking

---

## Platform Rules

Follow Android platform conventions unless the product intentionally requires a
custom pattern.

Respect:

* system back behavior
* lifecycle
* permissions
* accessibility
* keyboard behavior
* IME insets
* edge-to-edge behavior
* dark mode
* notification rules
* background work limits
* storage/privacy expectations

Do not invent custom navigation or permission flows when standard Android
patterns are better.

Do not request permissions earlier than needed.

Do not add permissions unless the feature requires them.

---

## Localization

Localization rules:

* Do not hard-code user-facing strings.
* Use string resources.
* Never base logic on localized text.
* Use stable IDs, enums, keys or model values for logic.
* Preserve existing localization keys unless the task explicitly asks to rename
  or restructure them.
* When adding user-facing text, add localized resources according to project
  convention.
* Test long labels for supported languages, especially PL/DE/EN when relevant.
* Preserve accessibility labels unless the task asks to change them.
* Suggested document names should not awkwardly mix UI language and document
  language.

Supported app locales currently include English, Polish, German, Spanish,
French, Italian, Dutch and Portuguese.

Rafael may test the app in German. German UI text does not mean the conversation
language should change.

---

## Accessibility

Support accessibility as part of normal implementation.

Ensure:

* touch targets are large enough
* important icons have content descriptions or are explicitly decorative
* text remains readable at large font scale
* focus order is sensible where relevant
* color is not the only carrier of meaning
* destructive actions are clearly communicated
* loading and error states are understandable

Do not hide important actions only behind gestures.

Do not rely on tiny icons without labels for critical flows.

---

## Performance

Compose code should avoid unnecessary recompositions.

Prefer:

* stateless composables where practical
* stable UI state
* immutable models
* lifecycle-aware state collection
* lazy lists with stable keys
* derived state only when it actually helps
* `remember` only for real composition-local state

Avoid expensive work during composition, unnecessary nested ornamental UI, broad
performance refactors without measurement and premature micro-optimization.

Measure or reason clearly before large performance changes.

---

## Data, Privacy And Reliability

BeamDocs is privacy-first and local-first.

Do not introduce cloud storage, analytics, tracking, logging of sensitive data,
external document analysis or external services unless Rafael explicitly approves
a product decision for it.

Avoid logging personal or sensitive content.

Raw OCR text, file names, document contents, detected entities and local paths
must not be logged or exported in diagnostics unless explicitly requested for a
local QA/debug workflow.

Prefer safe failure behavior.

Important user data should not be silently lost.

Destructive operations should have clear confirmation or undo behavior where
appropriate.

For offline-capable flows, do not break offline behavior while adding online
features.

For local-first flows, preserve local-first behavior unless the task explicitly
changes it.

---

## Feature Completion Standard

A feature is not complete until it has reasonable handling for:

* loading state
* empty state
* error state
* success feedback where relevant
* long text
* large font scale
* accessibility
* localization-ready strings
* basic failure handling
* navigation/back behavior
* verification

For UI features, also consider light/dark theme, small screens, large screens,
keyboard behavior and insets where relevant.

Scale this standard to the size and risk of the task. Small visual fixes do not
require full feature-level validation, but must not regress these areas.

Do not mark a feature as complete if verification failed or was not run without
explanation.

For privacy/security architecture slices, done also means:

| Area | Done means |
| --- | --- |
| Build | The affected debug variant compiles. |
| Tests | Targeted unit/config/manifest/storage tests were added or a clear reason is stated. |
| Privacy | No new raw document/OCR/entity/title/path/URI/password leakage exists in logs, UI state or persistence. |
| Security | Permission, FileProvider, backup/restore, crypto, App Lock or SDK implications were checked when touched. |
| Failure behavior | Wrong password, tamper, invalid input, crash/interruption or partial commit behavior is covered where relevant. |
| UX | Errors are recoverable and privacy-safe; no raw exceptions, paths or technical secrets reach users. |
| Scope | The slice does not mix unrelated privacy program stages. |
| Risk note | Remaining risks, skipped checks and follow-ups are named explicitly. |

---

## Notion / Roadmap / Kanban

Use Notion/Kanban only when relevant.

Notion/Kanban is the operational source of truth only when the task requires
current status, QA notes, Definition of Done, priority, ownership or card
updates.

For completed task cards, update when required:

* scope
* touched areas
* verification result
* QA result
* skipped QA or skipped verification
* follow-up risks
* `Status`
* `Done`

Only mark a card as Done when the specific task/card is actually complete.

Do not mark parent ongoing cleanup cards as Done unless the parent scope is
complete.

For slice-based cleanup work, update the relevant Notion card only after
implementation and verification.

---

## Testing And Verification

After meaningful Android code changes, run:

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"; $env:ANDROID_SDK_ROOT=$env:ANDROID_HOME; .\gradlew.bat :app:compileDebugKotlin --console=plain
```

When logic changes or tests are affected, also run relevant unit tests, for
example:

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"; $env:ANDROID_SDK_ROOT=$env:ANDROID_HOME; .\gradlew.bat :app:testDebugUnitTest --console=plain
```

Useful targeted checks:

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.rafaelpaula.beamdocs.documents.domain.intelligence.*" --console=plain
python scripts/test_export_ocr_qa_from_db.py
git diff --check
git diff --name-only
git diff --cached --name-only
git diff -- <path1> <path2>
```

Privacy/trust architecture slices must also follow these cross-slice rules:

* Every slice ends with `.\gradlew.bat :app:compileDebugKotlin --console=plain`
  unless the task is documentation-only.
* Every slice runs `git diff --check`.
* Domain, storage, backup, restore, crypto and migration slices add or run
  targeted unit tests.
* Privacy boundary slices add grep-style or unit/config tests for absence of raw
  URI/path/password/OCR leaks where practical.
* Crypto/storage/restore slices test wrong password, tamper, crash/interruption
  and no-partial-commit behavior where relevant.
* UI/security slices test timeout/background behavior, route protection and
  `FLAG_SECURE` only on sensitive screens.

Use this verification map when choosing checks:

| Change type | Expected verification |
| --- | --- |
| Manifest, permissions, backup flags or SDK removal | Manifest/config tests, dependency inspection where useful, compile, `git diff --check`. |
| Logger, safe errors or privacy value types | Unit tests for redaction and no raw `toString()` leaks, compile, `git diff --check`. |
| URI/export/share/FileProvider | SAF/FileProvider tests or focused manual QA, leak checks, compile, `git diff --check`. |
| `SecureDocumentStore`, storage, migration or encryption | Repository/storage tests, failure/rollback tests, compile, `git diff --check`. |
| Backup/restore | Format limit tests, wrong-password/tamper/corruption tests, merge-as-new tests, compile, `git diff --check`. |
| App Lock / `FLAG_SECURE` | Route/background/timeout checks, sensitive-screen screenshot policy check, compile, `git diff --check`. |
| Release/store-production candidate | Verify fake Pro entitlements and hidden toggles are removed or gated, debug-only model/runtime assets are excluded, release dependencies/permissions match Data Safety, compile or assemble release as scoped. |
| UI layout or strings | Compile plus screenshot/device QA when practical, with PL/DE and 150%/200% font scale when relevant. |

For UI changes, perform screenshot QA when practical, especially when changing:

* spacing
* row heights
* card surfaces
* buttons
* sticky actions
* navigation bars
* sheets
* dialogs
* text wrapping
* large-font behavior

Test 150% and 200% font scale when spacing or text layout changes.

Run broad test suites only when the risk justifies it or Rafael asks. Prefer
targeted verification for narrow changes.

Gradle/Kotlin daemon can be flaky on this machine. If the daemon connection
fails but Gradle falls back and ends with `BUILD SUCCESSFUL`, treat the run as
passed. Use `--no-daemon` when stability matters.

If a verification command cannot be run, explain exactly why and state what
should be run manually.

Do not claim success if build/test verification failed or was not run.

---

## Git Discipline

Keep commits small and scoped.

Commit only when Rafael asks or when the workflow explicitly requires it.

Use concise product-scoped commit messages.

Do not stage unrelated files.

Do not clean, revert or overwrite user changes unless explicitly asked.

Do not include IDE files, local artifacts, QA screenshots, generated archives or
temporary files unless explicitly requested.

Before commit or final response, check changed and staged files.

If the repo has parked changes from another task, keep them untouched and
unstaged.

---

## Final Response Checklist

At the end of a task, report:

* context files used
* what changed
* files touched
* verification run
* skipped verification and why
* risks or follow-up
* whether scope stayed clean

For UI changes, also mention:

* whether visual behavior changed
* whether screenshot QA was done or deferred
* whether large-font behavior was checked when relevant

For slice-based work, also report:

* whether the slice stayed in scope
* whether any out-of-scope files were edited or staged
* whether Notion/Kanban was updated, if required

For privacy/security architecture slices, also report:

* which privacy boundary was touched
* sensitive data considered
* leak checks or tests run
* failure/rollback behavior checked
* remaining privacy/security risk

Do not claim success if verification failed or was not run.

---

## Historical Notes Policy

Do not turn `AGENTS.md` into a chronological log.

Current operational memory belongs in `BeamDocs_Project_Memory.md`.

Detailed task history belongs in git history, Notion cards and
`BeamDocs_Roadmap.md`.

This file should answer: how agents should work in BeamDocs, what must be
protected, what quality bar applies and how to verify changes.
