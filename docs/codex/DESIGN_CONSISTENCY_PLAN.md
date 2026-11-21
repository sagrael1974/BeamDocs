# BeamDocs — Design Consistency Plan

**Closed — not part of the default read path.** Delivered; the final audit (section 37) lists the open device checks. Current rules live in the owner documents (`docs/README.md`).

**Status:** delivered; the final audit (Slice 15, §37) records each finding as
verified or deferred with its evidence and lists the open device checks.
**Decision owner:** Rafael.
**OCR revision:** 2026-09-13 — slices 16a–16d replaced the single-rule triage
proposal; they and Slice 16 are implemented (§32–§36). Device QA of 16a
(points 121–125) remains open.
**Written:** 2026-09-04, after a code-assisted review of two earlier drafts.
**Revised:** 2026-09-06, following the screenshot/code audit and Rafael's explicit
authorization to incorporate the recommendations and revise earlier decisions,
including navigation. This revision changes the plan only, not production behavior.
**Delivery:** independent reviewable stages in §5; PDF work no longer blocks the
readability fixes. The target board and owner-document promotion are recorded
in §11; the device validation still outstanding is listed in §37.

This document supersedes the two earlier conversational drafts of the design
consistency plan. It does not supersede whole owner documents: where a single
decision below replaces an existing one, Slice 0 records that `supersedes` in the
owning document and nowhere else.

The original current-state claims in §2 were checked on 2026-09-04; key PDF
contracts were rechecked on 2026-09-06. The audit evidence table records the new
findings. Symbols are the durable references; line numbers can drift.
All proposed behavior and acceptance criteria are implementation targets.

The two are read differently. **The code decides what the app does today**: if a
§2 statement no longer matches the source, the statement is stale and gets
corrected — a plan written from a plan is how two QA-matrix claims once survived
review and died on device. **Target behavior comes from Rafael's decisions and
the owner documents**, in the authority order `AGENTS.md` defines. A deliberate
change is supposed to differ from the current implementation; finding that
difference is never a reason to withdraw an approved decision.

---

## 1. Final decisions

- **Supersedes the 2026-09-04 navigation freeze:** keep the four destinations
  Start / Foldery / Ulubione / Ustawienia, but replace the icon-only fallback.
  A full-width tonal navigation surface gives each destination an icon and a
  visible label. Place a separate extended "Skanuj" action just above the bar,
  toward the trailing edge, instead of reserving a fifth slot beside the tabs.
  A measured two-column layout is the large-text/narrow-window fallback, not
  the default. Slice 1a defines the complete shell contract.
  Routes, selected-origin propagation and scanner/import actions stay owned by
  the existing navigation layer; Scan is still a button, never a destination.
- **Card dates keep the existing `d. MMM yyyy` format.** Localized month names,
  reaction to a language change without a process restart, and the UTC time zone
  for the document date all stay. Numeric `DD.MM.RR` dates and the two-digit year
  are withdrawn.
- The document date appears on the card behind the short label "z dnia". When it
  is missing, the card shows the added date behind "Dodano".
- Home keeps its current ordering by date added and gains the header
  "Ostatnio dodane". Sorting by document date remains a separate, explicit choice.
- Surfaces, spacing, headers and icon framing are unified. Decorative borders are
  removed; borders that carry state — selection, focus, error, editable field —
  stay.
- Detail and PostScan share one PDF preview. **The existing session manager,
  renderer and cache are reused; `:core:pdf-contract` is not created.**
- PostScan keeps equally sized "Odrzuć" and "Zapisz" targets, with Save visibly
  dominant. Equal geometry does not mean two competing filled primary actions.
- Keep a reachable bottom "Więcej" in Detail; the top overflow and bottom
  entry call one shared menu. This supersedes Slice 6's earlier instruction to
  move all secondary access to the top of the phone.
- Settings changes the *appearance* of the Pro card and **leaves its copy,
  buttons and behavior untouched**. Monetization is a separate plan
  (`docs/design/MONETIZATION_REDESIGN_PLAN.md`) and is not implemented here.
- Preserve save/discard outcomes, OCR scheduling, Smart decision/learning rules,
  signature placement and signed-copy behavior, reminder scheduling, privacy,
  permissions and legal entitlement checks. Bounded additions are explicit:
  readable OCR presentation (16), removal of the manual OCR rerun action (16a),
  page-aware OCR extraction/coverage and conservative native-text triage
  (16b–16d), access to existing signature drawing from
  Settings (17), shorter welcome presentation (18), and progressive disclosure
  in backup settings (19). They do not authorize new engines, cloud processing,
  automatic renames, new billing gates or a new backup format.

### Premium quality contract

Premium means that the next action, document identity and current state are
clear. It does not mean adding gradients, ornamental cards or empty dashboards.
Keep the Quiet Professional palette, BeamDocs wordmark, vertical document lists,
document-first workspaces and local-first trust language.

| Concern | Target and acceptance |
| --- | --- |
| Hierarchy | One primary action per task surface. Name is the strongest card text; dates/folders are secondary; overdue/error states remain distinguishable in words. |
| Type | Use existing roles: root title 27sp, section 20sp, subsection/name field 16sp, card title at least the existing 15sp, body and important metadata 14sp. Nav uses the shared 12sp label role with system scaling. No local font shrinking to fit. |
| Spacing | Use the 4dp grid and existing 8/12/16/20/24dp tokens. Normal phone content uses 20dp horizontal inset; shell has its own measured inset. Define exceptions on the board, not independently at each call site. |
| Shapes | Use BeamRadius roles: compact controls 12dp, rows 16dp, document cards 20dp, sheets 24–28dp. Keep the existing rectangular PDF/page geometry and thumbnail contract. No nested decorative cards. |
| Surfaces | Explicitly map Material surface-container roles to Beam colors. Same semantic panel has the same background, radius, handle and content padding across features. |
| Borders | Retain focus, input, selection, error and necessary control boundaries. Remove a decorative outline only when grouping/affordance remains clear in both themes. A 3:1 rule does not apply to every decorative card edge. |
| Contrast | At least 4.5:1 for ordinary text; 3:1 for qualifying large text and meaningful control/state graphics. Measure final composited colors, including alpha. Disabled/decorative exceptions must not be used for readable instructions. |
| Interaction | Effective touch targets at least 48×48dp with no overlapping competing targets. Navigation/actions keep visible labels and equivalent semantics. No frequent task depends only on long press. |
| Adaptation | PL/DE/EN, 320/360/412dp, 100/150/200% font scale, display scaling and constrained height. Reflow and measure bars; never clip names, actions or the final list item behind chrome. |
| Feedback | Retain content during refresh where available; distinguish loading, empty, no results and failure. Keep actionable errors visible and explain disabled actions. No invented progress percentage or OCR-confidence claim. |

Reference baselines: [Android accessibility](https://developer.android.com/guide/topics/ui/accessibility/apps)
and [Compose accessibility defaults](https://developer.android.com/develop/ui/compose/accessibility/api-defaults).
The board specifies appearance; measured contrast, semantics and device flows
decide accessibility acceptance. A screenshot alone cannot certify it.

An agent making a substantial visual change uses the **`android-ui-ux-pro`**
skill together with `BeamDocs_UI_System.md`, and audits the result with the same
skill. Mobbin references are pattern input only; the delivered UI stays Android-
and BeamDocs-native.

---

## 2. Verified current state

Facts confirmed in code before this plan was written. They are the reason several
slices are smaller — or differently shaped — than they first appeared.

### PDF preview

- `PdfViewerSessionManager`, `PdfViewerSession`, `PdfViewerSessionOpenResult` and
  the typed errors already exist in `:core:storage`
  (`core/storage/src/main/java/com/rafaelpaula/beamdocs/core/file/PdfViewerSessionManager.kt:22`).
  There is nothing to extract into a new contract module.
- **Detail already uses the shared composable.** `PdfWorkspaceContent` has two
  consumers today:
  `feature/document/.../viewer/PdfViewerScreen.kt:189` and
  `feature/document/.../detail/components/DetailPreviewPanel.kt:107`.
  Slice 3 is therefore a module move, not a migration of Detail.
- The only screen outside that arrangement is PostScan, which opens its own
  session per render and closes it immediately
  (`feature/postscan/.../StagedPdfPreviewLoader.kt:35`, `session.use { … }`),
  rendering page 0 only.
- `PostScanPreviewRenderPolicy` fixes the preview render width at **720 px**
  (1200 px was measured on device on 2026-07-31 and rejected), allows **3
  attempts** total and backs off **150 ms then 400 ms**.
- `ReadablePdfPurpose.POST_SCAN_PREVIEW` exists and is the read purpose the
  PostScan preview must keep using (`core/storage/.../SecureDocumentStore.kt:104`).
- `PdfViewerSessionManager` is a **concrete class**; the interface it implements,
  `PdfViewerSessionGateway`, is `internal` to `:core:storage`
  (`PdfViewerSessionManager.kt:49`). The project has no inline mock maker, so
  the adapter that opens sessions cannot be tested today.
- `StagedPdfPreviewLoader` **is** an interface
  (`feature/postscan/.../StagedPdfPreviewLoader.kt:15`); only its implementation
  `PdfSessionStagedPdfPreviewLoader` binds the concrete manager. The ViewModel is
  therefore already testable with a hand-written fake; the adapter is not.
- PostScan has **two** preview paths. Before finalization the session screen
  renders through `StagedPdfPreviewLoader`; at `FINALIZED` it hands over to
  `PostScanReviewRoute` (`PostScanReviewSessionRoute.kt:83`), which uses a
  separate `PostScanPreviewViewModel` and keeps bitmap, loading flag, attempt
  counter and retry loop inside a composable
  (`content/PostScanReviewPreview.kt:37`).
- `PendingScanArtifactAccess` exposes `stagedPdfPath` and `stagedPdfRef`
  (`:35`, `:42`) and nothing that answers whether a staged source survives
  promotion.
- `PostScanReviewSessionViewModel` has **eight** constructor dependencies
  (`PostScanReviewSessionViewModel.kt:31`).
- `PdfRendererClosingGuardTest` checks **only** that scoped-use wrappers around
  `PdfRenderer` are declared in `core/storage/.../PdfRendererClosing.kt`. It says
  nothing about the order of closing and finalization.

### Finalization

Three paths enqueue finalization, each with a different idempotency guard:

| Path | Call site | Guard today |
| --- | --- | --- |
| Normal entry | `enqueueFinalization` (`PostScanReviewSessionViewModel.kt:203`, called from `:173`) | `enqueuedFinalizationSessions` |
| Automatic recovery | direct `finalizeScheduler.enqueue` (`:126`) | `automaticRetryStartedSessions` + `RECOVERY_RETRY_ENQUEUED` status write |
| Manual retry | `retryFinalization` (`:217`) | none — repeated taps enqueue again |

Two of the three bypass `enqueueFinalization`. Finalization itself runs through
`PendingScanSessionFinalizeScheduler` (WorkManager), so it continues without the
screen, and the scheduler enqueues unique work with `ExistingWorkPolicy.KEEP`
(`app/.../data/worker/WorkManagerPendingScanSessionFinalizeScheduler.kt:24`) —
duplicate enqueues are already dropped one layer below the ViewModel.

Promotion has two shapes, and only one of them leaves the staged file readable.
`RegistryPendingScanArtifactAccess.promoteToDocumentPdf`
(`data/documents/.../local/artifact/PendingScanArtifactAccess.kt:131`) promotes a
materialized ref through `artifactStore.promoteStaged` and leaves the staged
artifact alone — deliberately, because that is what makes a failed finalization
retryable (`PendingScanDocumentRegistrar.kt:28`). A legacy locator instead goes
through `promoteLegacyStagedPdf` (`:150`), where `securePdf` encrypts the staged
plaintext in place and deletes the original (`:141`). "Materialized" is narrower
than "has a ref": `materializedStagedRef` returns null for a ref whose
`locators.legacyValueOf` is non-null (`:200`), so a `MIGRATION_PENDING` ref takes
the legacy, delete-in-place path while looking like a ref from the outside.

The preview source is decided by status, not by a flag
(`PostScanReviewSessionState.kt:125`): `shouldRenderStagedPreview()` is true for
`READY_FOR_REVIEW`, `FINALIZING` and `FINALIZE_FAILED`, while
`canReuseStagedPreview()` additionally covers `FINALIZED`, so a finalized session
reuses the bitmap it already has instead of reading staging again. Normal entry
calls `enqueueFinalization` (`PostScanReviewSessionViewModel.kt:173`) *before*
`renderPreview` (`:175`), which is why the fast first preview and the enqueue
coexist today.

### Selection

- `BulkActionBar` lives in `:ui:document-contract`
  (`ui/document-contract/.../BulkActionBar.kt:48`), already measures label widths
  with `rememberTextMeasurer` at `softWrap = false`, and already switches to a
  taller slot at `fontScale >= 1.7`. Its three actions are move / share / delete.
- The header string is `selection_count` = `"%d selected"` — a plain string, not
  a plural.

### Cards, sorting, reminders

- Document sorting has **one** owner:
  `DocumentsListStreams.sortedFor` (`feature/document/.../list/DocumentsListStreams.kt:386`).
  A missing document date currently falls back to `createdAt`, so undated
  documents interleave with dated ones.
- `FolderHubSort.compareBySort` sorts **folders** (`FolderUiSort.NEWEST` by
  `latestDocumentCreatedAt`), which is a different rule and stays untouched.
- `isUnfiledAttention` is not "every new scan": it fires only for an unfiled
  document at least **three days** old
  (`UNFILED_ATTENTION_THRESHOLD_DAYS = 3`, `list/home/card/DocumentCardMeta.kt:272`).
- The amber dot on the Folders shortcut is
  `showReminderAttentionDot = kind == REMINDERS && count > 0`
  (`list/folders/FolderHubSort.kt:55`) — it marks the mere existence of a future
  reminder.
- The empty-state "PDF Ready" decoration is two keys:
  `empty_welcome_badge_format` (`translatable="false"`, the only one in the repo)
  and `empty_welcome_badge_status`.
- The app ships **eight** locales: default plus `de`, `es`, `fr`, `it`, `nl`,
  `pl`, `pt`.

---

### September 6 audit evidence and disposition

95 supplied images in `design/screenshots_06.09/` were inspected: 93 show
BeamDocs, one is a system-bar fragment and one is a wallet screen. The last two
are excluded. The screenshots are chiefly German and are not proof of every
locale, font scale, motion or assistive-technology behavior. No critical defect
was established; high/medium priorities below reflect the observed impact.

Image IDs below mean `Screenshot_20260905-<ID>.png`. Keep the original private
images untracked/local; reproduce bugs with synthetic documents for committed
tests and boards. Do not copy names, addresses, account values or signatures
into reports, fixtures, logs or external design services.

| ID / priority | Observed evidence and code owner | Resolution / acceptance slice |
| --- | --- | --- |
| A01 High | `101334`: Smart strip replaces current name/folder; `PostScanReviewFormColumn.PostScanReviewScrollColumn` branches between strip and summary. | 5: current Save values always visible; accepting a suggestion remains explicit. |
| A02 High | `101729`: technical-looking markers, damaged characters and weak reading order in OCR output; source-specific cause remains unverified. Whole-document native rejection and first-40-page OCR are confirmed in code. | 16b: reproduce; 16c: preserve pages and report coverage; 16d: conservative encoding triage; 16: presentation/copy/share parity. Do not close marker/order defects without evidence. |
| A03 High | `101908`: icon-only shell; `BottomNavLabelPolicy.shouldShowBottomNavLabels` drops all labels when one does not fit; Scan has semantics but no visible name. | 1a: revised labelled shell, measured fallback and unchanged routing/acquisition behavior. |
| A04 High | `100528`, `101908`: shortened date/name and wrapping status pills; `HomeDocumentCard.DocumentCardTextColumn`, `DocumentCardMeta`. | 7: two-line title at normal scale, complete dates, quieter metadata, preserved status meaning. |
| A05 High | `100802`: faint empty-folder instruction; `DocumentsList.FilteredEmptyState` uses `onSurfaceVariant` at 0.7 alpha (about 3.1:1 on current light background). | 1: fix composited contrast; 9/10: verify empty/no-results guidance. |
| A06 Medium | `101359`: name and folder look static although `PostScanReviewSummary` uses `BasicTextField` and a clickable folder row. | 5: visible field/focus treatment, folder chevron and full touch target. |
| A07 Medium | `101801` versus `102007`: drawing exists in document signing but Settings only offers scan/photo; `SignatureActionsPanel` versus `SignatureDialogs.SignatureSourceSelectionSheet`. | 17: expose existing drawing through shared ownership, preserve saved-signature safety. |
| A08 Medium | `100301`, `100304`: repeated Free/Pro rows and repeated privacy explanations; `WelcomeValueScreen`, `WelcomeFeatureTable`. | 18: concise first view; complete current feature/capacity information remains available. |
| A09 Medium | `100544`, `100550`, `102007`: mismatched modal hues; `Theme.kt` omits newer Material surface roles and some sheets use defaults. | 1/14: explicit mapping and rendered consumer matrix. Exact default-token contribution requires runtime confirmation. |
| A10 Medium | `101155`, `102029`: encrypted backup plus fully expanded advanced PDF-copy controls; `BackupSettingsContent`, `BackupSections`. | 19: progressive disclosure; keep configured activity/errors visible and retain all operations. |

Existing empty states, success messages, destructive confirmations, OCR status
copy and retry actions are present. This plan improves their presentation; it
does not claim they were absent. Do not penalize empty canvas around one saved
document or add content solely to fill it.

## 3. Slices

Every slice ends with a scope check, its own verification and its own commit.
Slice IDs are stable references, not execution order; follow §5. Every
application slice is implemented and reported in §7–§36; Slice 0's board and
owner-document promotion are in §11. The final audit (Slice 15) is §37, which is
also the single list of device checks that remain open.

### Slice 0 — specification, current state, plan relationships

- Save this plan as `docs/codex/DESIGN_CONSISTENCY_PLAN.md`, add it to
  `docs/README.md`, and keep implementation status in it.
- Compare the current screens against the supplied screenshots so work already
  present in code is not redone.
- Produce one target board using synthetic content: empty/populated Home,
  labelled shell and adaptive fallback, Folders, Favorites, Settings, Detail,
  PostScan with/without Smart, selection, OCR, signature entry, welcome and
  backup. Show light/dark plus a DE 200%/320dp stress frame for the shared chrome.
  Use named tokens and component/state annotations, not images alone.
- In `BeamDocs_UI_System.md` and `BeamDocs_App_Flow.md`, name explicitly which
  earlier decisions this plan replaces. Cross-link the colliding plans
  (`VISUAL_NORM_ROLLOUT_PLAN.md`, `SETTINGS_IA_PLAN.md`,
  `FOLDERS_REDESIGN_PLAN.md`, `UX_AUDIT_FOLLOWUP_PLAN.md`). Do **not** mark whole
  documents superseded when their remaining decisions still hold.
- The former unspecified "correction blocking Phase C" is not a gate:
  `docs/design/DESIGN_CLEANUP_IMPLEMENTATION_PLAN.md` describes Phase C as
  optional. Record any actual remaining defect by symbol, evidence and a test;
  route that defect to Slice 1 without importing the old cleanup wholesale.
  Keep Material shape wiring mapped to BeamRadius where default components
  consume it; do not delete it merely because custom call sites use BeamRadius.
- Keep the Settings root IA closed. Slices 17–19 are narrow subpage/entry
  improvements, not permission to regroup all Settings. Monetization remains
  separate; a proposed monetization document is not the current entitlement.
- Promote each accepted target to the smallest owner before its code slice:
  navigation/entry/visibility to App Flow and Project Memory, visual roles to UI
  System, OCR/output and signature data boundaries to Security/Privacy where
  relevant. Mark targets as pending implementation; do not misstate the baseline.
- Use synthetic documents. Never commit private screenshots.

**Done when:** one authoritative specification, a map of superseded decisions and
a list of states for QA.

### Slice 1 — shared visual foundations

- Unify surfaces, radii, spacing, dividers and icon framing through the existing
  tokens.
- Distinguish a strong main-section header from a quieter subsection header.
- Remove decorative borders while keeping required contrast between adjacent
  surfaces.
- Keep the separate meanings of the selection, reminder and destructive colors.
- Map `surfaceContainerLowest`, `surfaceContainerLow`, `surfaceContainer`,
  `surfaceContainerHigh`, `surfaceContainerHighest`, `surfaceDim` and
  `surfaceBright` to the existing semantic palette in `Theme.kt`.
  Inventory default Material consumers such as date/time
  pickers and `SignatureSourceSelectionSheet`; no accidental lavender/default
  surface should survive. Keep `surfaceTint` behavior intentional.
- Fix `DocumentsList.FilteredEmptyState` instruction text: remove the 0.7 alpha
  on `onSurfaceVariant`. Current light tokens yield about 3.1:1 over `#F5F7FA`;
  full opacity yields about 5.9:1. Recheck actual composed backgrounds and other
  touched helper text; do not increase decorative icon emphasis unnecessarily.
- Define shell tokens here; change the shell layout only in Slice 1a.
- Check every consumer of each changed component.

**Verification:** token/contrast assertions against production values, palette
and color guards, compilation and a before/after matrix of affected consumers.
No brittle tests that mirror layout code. Existing low contrast is a failure,
even when the diff did not make it worse.

**Done when:** the premium contract passes for the touched consumers and all
known text-contrast defects in them are corrected.

### Slice 1a — labelled navigation and a reachable Scan action

**Owners:** `AppShellComponents`, `BottomNavLabelPolicy`, `BottomShellState`,
`BeamUi` shell metrics, top-level bottom-content padding and shell tests.

- Default: four equal-width destinations in one full-width tonal floating bar;
  each shows its icon and localized label. Scan is a separate extended
  icon-plus-"Skanuj" button above the trailing edge, with at least 12dp
  separation and its own reserved vertical slot. Keep inactive items neutral
  and a restrained sage selected indicator; do not create four filled buttons.
- Replace, rather than wrap, the old all-or-nothing label-hiding policy.
  Measure the real translated labels at the current font scale. Allow height
  growth and language-aware wrapping. If four columns cannot show complete
  labels, use two columns/two rows in the same destination order. If even two
  columns cannot fit at the supported extreme, use full-width labelled rows.
  Never ellipsize, abbreviate arbitrarily, hide labels or shrink type.
- Preserve selection/origin, nested back behavior, import discoverability and
  the acquisition-in-progress guard. Tap Scan still launches the existing
  scanner immediately. Long press/custom accessibility action still opens the
  import menu; keep the visible Home import entry and empty-state import CTA.
  Re-anchor the existing coach mark without changing its eligibility/timing.
- Keep current shell visibility and the single Scan-action rule: the strong
  empty Home owns its local scan CTA; task-fullscreen and selection hide shell
  scanning as before. Keyboard and acquisition states must not leave an invisible
  clickable overlay. Do not add routes, a fifth tab or a second acquisition owner.
- Measure the complete shell (tabs, Scan slot, gaps, system inset) and use that
  single result for list padding, snackbar position and the selection host.
  The last card/action must scroll fully above it. Preserve list position when
  the shell adapts and keep a usable scroll viewport in short windows/landscape.
- Expose one labelled selected tab node per destination and one Scan button;
  traversal follows visual order. Hide inactive layers from touch and TalkBack.

**Verification:** layout/semantics tests for label fit, preserved selection,
Scan/import callbacks and disabled states; device screenshots for every shell
variant, PL/DE/EN large text, IME and a short window. Test the last-item and
snackbar interactions, not just a navigation preview.

**Done when:** all four destinations and Scan can be understood without guessing
icons, fit the matrix and remain usable with one hand. If the extreme layout
crowds out usable content, revise the board/layout before shipping; removing
labels is not an allowed fallback.

### Slice 2 — a legible selection mode

- Extract from the app shell only what the touched code needs to satisfy the size
  rules. Reuse Slice 1a's measured shell host and destination behavior.
- Extend the existing `BulkActionBar`: tonal sage background, the caption
  "Działania na zaznaczonych", and the actions "Przenieś", "Udostępnij", "Usuń".
- Red accent for delete only. Every action keeps its icon, its label and a
  minimum 48 dp touch target.
- **This replaces the current layout policy, it does not layer on top of it.**
  Today the bar measures labels with `softWrap = false` and assumes a single row.
  The new rule is: wrap labels first; if three columns still do not fit, switch to
  three vertical rows with the icon beside the text. Never shrink the type, never
  hide the labels. Update the existing layout tests in the same commit.
- The normal shell keeps Slice 1a's always-labelled policy.
- Screen header: localized "Zaznaczono: N". This is a localized-resource change
  across all eight locales, not a visual one; the phrasing deliberately avoids
  Polish plural forms that `"%d selected"` would otherwise force.
- Enter and exit: fade plus an 8 dp shift over roughly 200 ms; no movement when
  animations are disabled.
- Keep one measured slot shared by both layers so the list does not jump, and
  keep the snackbar above whichever bar is active.
- The inactive layer takes neither touch nor accessibility focus. The scanner
  stays unavailable during selection.
- Soften the fill of selected cards while keeping the checkbox and border.
- Keep bulk operations, delete confirmation and exit via × and Back.

**Done when:** the mode is recognizable after the animation ends, bulk actions
remain labelled, and exiting restores the selected destination and scroll state.

### Slice 3 — move the shared PDF surface, no visual change

- Move the shared Compose surface — `PdfWorkspaceContent`, `PdfViewerPageContent`
  and the page-level helpers they own — into a new module `:ui:pdf-viewer`, and
  repoint **both** existing consumers (`PdfViewerScreen`, `DetailPreviewPanel`).
- **Give the moved files their own package**, e.g.
  `com.rafaelpaula.beamdocs.pdf.ui.viewer`. Keeping the current package would
  split `…documents.ui.viewer` across two modules, which the split-package gate in
  `ModuleDependencyDirectionTest` rejects — and a split package also destroys
  `internal` as a boundary.
- Publish a **narrow** API: the composable, its state, its events and the
  configuration options the two screens actually pass. Page-internal helpers stay
  `internal`. `PdfWorkspacePageLayout` and `PdfWorkspacePageSizing` are `internal`
  today and become part of the module's surface only if a consumer needs them.
- Take Coil through the existing version catalog.
- Session handling, renderer, cache and error types stay in `:core:storage`. The
  shared UI resolves no files and owns no save path; the feature keeps ownership
  of the session lifecycle.
- **No visual change in this commit.** Unifying the appearance is Slice 3b —
  otherwise the acceptance criterion below would contradict the scope.

**Done when:** Detail and the full-screen viewer look and behave exactly as they
did before the move, with no regression in paging, gestures, the thumbnail
transition or first-page render. A visual diff in this commit means the move was
wrong.

### Slice 3b — unify the shared preview's appearance

Same branch, separate commit, separate checkpoint.

- One background, page fit, spacing and page-counter placement (top right, in one
  frame) for both consumers.
- One loading, error and retry treatment, using the shared tokens from Slice 1.
- Reduce the redundant background bands around the page.
- The change is deliberate and visible; screenshot both screens before and after.

**Done when:** Detail and the full-screen viewer differ only where the host
screen's own chrome differs, in both themes and at 100/150/200% font scale.

### Slice 4a — sources and a safe session

Scope: the data-layer availability answer, the public gateway, the preview
session owner inside the session screen, and the finalization coordination. The
handoff step after finalization is 4b.

**4a stands alone.** It compiles on its own, and the preview after finalization
keeps working — the old adapter the second path still needs is not removed here.
The full criterion, "every page and the index preserved", closes only after 4b.

- Replace the first-page-only preview in the session screen (the form) with the
  shared component.
- **Make `PdfViewerSessionGateway` public** in `:core:storage`, add its Hilt
  binding, and inject the interface rather than the concrete
  `PdfViewerSessionManager`. This is what makes the session-opening adapter
  testable with a hand-written fake; it introduces no new contract module.
- Introduce a **preview session owner** that opens the session, renders pages on
  demand, cancels in-flight work and closes idempotently through the gateway. It
  **replaces** `StagedPdfPreviewLoader` in the ViewModel constructor — the
  ViewModel keeps eight dependencies, it does not gain a ninth.
- The data layer, not the UI, answers whether the staged source is readable for
  a given session while finalization runs. **That answer needs a new operation on
  the existing owner** — `PendingScanArtifactAccess` exposes only
  `stagedPdfPath(stored)` and `stagedPdfRef(sessionId, stored)` today
  (`PendingScanArtifactAccess.kt:35`, `:42`), and neither says whether the source
  survives promotion. Extend that interface with a typed staged-preview-source
  result and keep the decision behind it; the ViewModel never inspects a locator
  to infer it. `SourceUnavailable` keeps its current meaning — no source at all —
  so transient unavailability during finalization is a distinct outcome that maps
  to loading, not an error dressed up as one.
- **Data-layer tests for that operation**, in
  `RegistryPendingScanArtifactAccessTest`, covering the three shapes the code
  actually distinguishes: a materialized ref (stable — promotion leaves it
  alone), a plain legacy locator (not stable — `securePdf` deletes it), and a
  ref that still carries a legacy value, which `materializedStagedRef` rejects
  precisely because `locators.legacyValueOf(it) != null`
  (`PendingScanArtifactAccess.kt:200`) and which therefore takes the legacy path
  despite looking like a ref. A ViewModel fake that simply reports "stable"
  tests the reaction, never the decision — both levels are required.
- Leave the second preview path (`PostScanReviewRoute`) on its existing adapter
  for now. Slice 4b migrates it; until then it must keep working untouched.
- Responsibility split:
  - the ViewModel coordinates the transition: stop the preview → wait for
    in-flight rendering to finish or cancel → close → request finalization;
  - the session owner does rendering, cancellation and idempotent closing;
  - the composable renders state and forwards events. Coordination never moves
    into Compose.
- **One seam for the closing order, not one policy for retrying.**
  `finalizeScheduler.enqueue` gets exactly one call site in the ViewModel, and
  normal entry, automatic recovery and manual retry all pass through it with a
  reason parameter. Inside the seam the order is: stop new renders → await or
  cancel in-flight rendering → close → status write → `enqueue`, so background
  work never finds a `FINALIZING` session holding an open descriptor on the
  staging file.
  The seam unifies **ordering only**. The three paths keep their own repeat
  guards, because they mean different things: `enqueuedFinalizationSessions`
  prevents a second automatic enqueue for the same visit, the recovery path keeps
  `automaticRetryStartedSessions` plus its `RECOVERY_RETRY_ENQUEUED` status
  write, and manual retry must stay able to enqueue again after a failure. The
  first-run set must never block a user-initiated retry.
  `ExistingWorkPolicy.KEEP` in `WorkManagerPendingScanSessionFinalizeScheduler`
  stays as the outer de-duplication: a retry only starts new work once the
  previous run is no longer active.

#### What the screen shows, and which source it reads

The current gate is status-based (`PostScanReviewSessionState.kt:125`): staged
rendering is allowed in `READY_FOR_REVIEW`, `FINALIZING` and `FINALIZE_FAILED`,
and `FINALIZED` reuses the bitmaps already rendered rather than touching staging.
Normal entry enqueues finalization *before* the first render
(`PostScanReviewSessionViewModel.kt:173` then `:175`), so a blanket "never open
staging once finalization is enqueued" would take away the fast first preview and
is not added.

But a short `open → render → close` is not a safe substitute either, because
promotion is not one behavior. `RegistryPendingScanArtifactAccess.promoteToDocumentPdf`
(`data/documents/.../local/artifact/PendingScanArtifactAccess.kt:131`) splits:

- a **materialized ref** is promoted through `artifactStore.promoteStaged`, and
  the staged artifact is deliberately left alone — it is what makes a failed
  finalization retryable (`PendingScanDocumentRegistrar.kt:28`);
- a **legacy locator** goes through `promoteLegacyStagedPdf` (`:150`), where
  `securePdf` encrypts the staged plaintext **in place and deletes the original**
  (`:141`). The file a preview would read stops existing mid-finalization.

Shortening the read does not close that window; it only makes the collision rarer
and harder to reproduce. So the rule is availability-based, not duration-based:

> **While finalization is active, keep the bitmap already rendered. A new read is
> allowed only from a source whose availability the storage layer guarantees for
> that session. Otherwise show loading until the target PDF can be opened.**

The UI never inspects the locator shape to decide this — that is exactly the
leak the artifact seam exists to prevent. The data layer answers whether the
staged source is stable for this session, and the preview result carries the
"not readable right now" outcome, which the ViewModel maps to loading rather than
to an error.

| State | Preview source | Session |
| --- | --- | --- |
| `READY_FOR_REVIEW` | staging | held open, pages on demand, full paging |
| `FINALIZING`, bitmap already rendered | that bitmap | closed; no new session |
| `FINALIZING`, no bitmap yet, staged source reported stable | one short-lived render of the first page, as today | opened, rendered, closed immediately; no paging |
| `FINALIZING`, no bitmap yet, staged source not guaranteed (legacy) | loading | no read at all |
| `FINALIZE_FAILED` | as `READY_FOR_REVIEW` once the retry decision is taken | held open again |
| `FINALIZED` | the saved document | staging never touched again |

The held, multi-page session therefore exists only where the staged file is not
being consumed, and the legacy shape never gets read while it is being replaced.
Pages not yet available during `FINALIZING` show the calm loading treatment,
never an error.

**Page index across the source swap.** The swap is not only a state change: at
`FINALIZED` the session route hands over to `PostScanReviewRoute`, a different
composable tree with its own preview holder, so the visible index has to survive
a handover between views rather than a mode change inside one ViewModel. That is
4b's work; 4a only has to keep the index in the session state and clamp it to the
page count. Carrying it further, into Detail or the full-screen
viewer, is **out of scope for both**: `PdfViewerRoute` takes only `documentId`
(`feature/document/.../viewer/PdfViewerRoute.kt:89`). This plan deliberately does
not add an initial-page route argument; leaving PostScan opens the document at
its normal first page. See §6 for this deferred continuity improvement.
- Keep `PostScanPreviewRenderPolicy` as it is: 720 px initial render width,
  3 attempts, 150/400 ms backoff. Sharing the UI is not an excuse to raise the
  first render's resolution.
- Render pages on demand; never wait for the whole PDF, and never gate the screen
  or the save on a full render.
- Keep the visible page across finalization, clamping the index if the page count
  changes. Keep the `POST_SCAN_PREVIEW` read purpose, cancellation support and
  the rejection of results from a stale session.
- Never invent a saved-document id for a pending session.
- A preview error introduces no new block on saving a valid file.

**Tests in this slice, three levels, using `CompletableDeferred` and a controlled
coroutine scheduler — no real delays, no Mockito:**

0. *Data layer:* the staged-preview-source operation over a materialized ref, a
   legacy locator and a `MIGRATION_PENDING` ref that still resolves to legacy.
1. *Adapter + fake gateway/session:* a render held open, cancellation, closing
   completing, an open failure, and a retry.
2. *ViewModel + fake session owner/scheduler:*
   - no `enqueue` before closing has completed;
   - all three finalization paths cross the single seam;
   - **normal entry still gets its first preview when the staged source is
     reported stable** — the enqueue that precedes the render does not suppress
     it. The assertion is on the outcome the source resolution returns, never an
     unconditional demand for a staged read;
   - **re-entry while finalization is active, stable source:** the first page
     renders once and no held session is opened;
   - **re-entry while finalization is active, legacy source:** no staged read is
     attempted at all and the screen stays in loading until `FINALIZED`;
   - **failure → manual retry → success** re-enqueues, is not blocked by the
     first-run guard, and ends in `FINALIZED`;
   - the session state keeps the visible page index, clamped to the page count;
   - stale results from a closed session are rejected.

`PdfRendererClosingGuardTest` stays as an additional structural gate; it does not
cover ordering and is not asked to.

**Done when:** the session screen reviews the staged document through the shared
component, the staged file is never read while promotion can delete it, the
closing order holds on all three finalization paths, and the preview after
finalization still works on its existing path. No leaked sessions, no change to
the finalization rules.

### Slice 4b — the full PostScan preview

- Migrate the handoff step after finalization: `PostScanReviewRoute`
  (`PostScanReviewSessionRoute.kt:83`) renders through the same session owner
  instead of `PostScanPreviewViewModel` and `rememberPostScanReviewPreview`.
- **Delete the old render loop from Compose.** Bitmap, loading flag, attempt
  counter and retry currently live in a composable
  (`content/PostScanReviewPreview.kt:37`); moving them is what makes the
  "coordination never lives in Compose" rule true rather than aspirational. The
  retry semantics themselves — 3 attempts, 150/400 ms — are preserved.
- Remove the adapter that only this path still needed, once nothing calls it.
- **Carry the page index across the handover** between the two views, clamped to
  the target document's page count.
- Every page of the saved document is reviewable here, with the same paging and
  zoom as Detail.

**Tests:** the transition between the two views — the page index survives it, the
preview keeps rendering through the shared owner, and a retry after a failed
render still works on the finalized document. Testing index retention inside the
first ViewModel alone does not cover this.

**Done when:** scan and import both allow reviewing every page before saving and
after finalization, with no resets, no leaked sessions, no render loop left in
Compose and no change to the finalization rules.

**Scope confirmed 2026-09-08, against a proposal to cut it.** After Slice 3b it
was put to Rafael that the one-decision rule for post-scan (2026-08-30: "anything
Detail covers better comes off post-scan") should reduce this slice to a
first-page thumbnail sharing only the visual language. He rejected that: the
preview area uses the shared component itself, with every page reviewable and
with zoom, and the preview's retry stays. The one-decision rule governs the
*actions* on the screen, not the fidelity of what the user is confirming - a
confirmation screen is worth less, not more, if it shows only page one.

What stays PostScan's own: the form (name, folder, due date) and Discard/Save.
The preview's height is not the shared surface's business either - it takes the
room left above the form and the buttons, rather than a fixed 252 dp.

**The curtain is part of this slice, decided 2026-09-08.** Carrying the page
index while leaving `PostScanReviewHandoffSurface` on page one would replace one
jump with another, so the handover carries a snapshot instead of a bitmap: the
image of page N, the number N out of M, and the page the review's pager starts
on. The three are produced together and there is no fallback - a visible page
that has not rendered yet leaves the live surface up rather than substituting
page one. The curtain draws the shared surface like both screens, but opens no
session and reads no PDF; it is a still of the transition.

`PreviewBox` is deleted with this slice, and with it the separate tray colour
and the bottom-left page pill it still carried after Slice 3b fixed the shared
surface.

### Slice 5 — PostScan form and buttons

**Independent of PDF slices 3–4b:** implement against the current preview first;
later replace the preview without redoing the form.

- Give the name a subtle input boundary, visible focus/caret and accessible
  label; preserve its editable two-line layout. The folder row gets a chevron
  and one full-row interaction target. Do not put each row inside another card.
- Render current name and folder unconditionally. They are the values the
  existing save contract will commit, not an unapplied proposal. Put the Smart
  review row below them with a concise "Propozycja zmiany · Sprawdź" message.
- A proposal is optional: users can open the existing review, accept/reject it,
  or save the current draft. This visual slice must not introduce automatic
  application or alter existing Smart gates, manual-edit protection, learning,
  privacy suppression or pending-session save semantics. Resolve any stale
  auto-apply wording against current callers before editing; do not change a
  protected policy based on a comment alone.
- "Odrzuć" and "Zapisz": equal widths, at least 48 dp tall, 12 dp apart.
- "Zapisz" has the only strong sage fill. "Odrzuć" uses legible red text on a
  neutral/transparent surface; no equally prominent red filled action. Keep the
  confirmation dialog and its separate destructive hierarchy unchanged.
- When labels do not fit, stack full-width buttons, with Save above Discard;
  mirror visual order in focus traversal and keep the actions above system/IME
  insets when they are meant to remain interactive.
- Keep the local-copy notice on import and the existing discard flow.

**Verification:** synthetic name/folder assertions before and after accepting,
rejecting and dismissing Smart review; manual edit followed by a late suggestion;
blank-name validation, save busy/double tap, import notice and discard cancel.
Run existing PostScan policy tests and PL/DE large-text/IME screenshots.

**Done when:** the user can see what Save will commit without opening a sheet,
can identify editable fields, and sees one primary action at every supported size.

### Slice 6 — Detail tidy-up

- The bottom dock carries "Udostępnij", "Podpisz", "Przypomnij", "Więcej".
- Keep both bottom More and top overflow as entries into the same existing menu
  implementation. Do not duplicate its business rules or remove the bottom
  entry just to reduce the number of visible icons. All existing actions remain.
- Unify the framing of the OCR text entry point.
- Labels wrap; if four actions cannot fit, use two columns, with measured height
  deducted from the viewer. Keep OCR entry distinct from document operations.
- Verify one-handed access to rename/move through bottom More, dismiss/Back,
  reminder status, OCR panel expansion and snackbar positioning.

**Done when:** every existing action is still reachable and the preview stays the
dominant element.

### Slice 7 — one document card

> **Superseded in part, 2026-09-15:** `PDF_LIST_VISUAL_POLISH_PLAN.md` replaces
> this slice's card date-metadata and status-layout direction. Its shared-card,
> menu, thumbnail, accessibility and synthetic-data constraints remain active.

- One visual contract for the card across Home, folders, favorites, search
  results and reminders.
- Title up to two lines with a trailing ellipsis.
- Use that rule at normal font scale too; do not retain `MiddleEllipsis` for
  ordinary card names. A title may grow the row; do not cap the whole card to a
  height that clips metadata. Keep the existing thumbnail contract initially.
- Metadata: `z dnia [data] · 5 stron`; without a document date,
  `Dodano [data] · 5 stron`.
- Keep the existing `d. MMM yyyy` format and its localization. Do not touch file
  names or stored date values.
- When the metadata does not fit, move the page count to a second line rather
  than truncating the date. If the date label itself needs wrapping at 200%,
  allow it; the large-text path must not retain a single-line ellipsis.
- Reduce the folder chip to calm information with an icon — but
  **`isUnfiledAttention` survives**. It marks a document unfiled for three days
  or more, which is a document state, not decoration; keep the condition and the
  amber signal next to the folder information even if the marker's shape is
  simplified. Reminder, signature and favorite markers keep legible meaning.
- Group secondary metadata with spacing before adding containers. Folder text
  is not a fake filter chip. Keep reminder state readable and do not communicate
  signed/overdue/favorite solely through color; preserve descriptions without
  adding a focus stop for every decorative glyph.

**Verification:** shared-card consumers, long similar synthetic filenames,
signed copy/original, long folder names, all status combinations, no thumbnail,
320dp DE at 200%, selection and existing card semantics/menu tests.

**Done when:** long names and dates stay readable on every list. This commit
changes no sorting.

**Wykonany 2026-09-06** na `codex/design-card`; raport w §11, otwarte kryteria
urządzeniowe w §10.

### Slice 8 — sorting logic and missing dates

> **Superseded in part, 2026-09-15:** `PDF_LIST_VISUAL_POLISH_PLAN.md` replaces
> the former “No month grouping” presentation direction with day-added grouping
> for added-date order. This slice's actual sort order and `Bez daty dokumentu`
> contract remain active.

- Home keeps its ordering by date added; only the header becomes
  "Ostatnio dodane".
- Name the existing sort options unambiguously: by date added, by document date.
- When sorting by document date, missing or invalid values go to the end under
  the header "Bez daty dokumentu", in **both** directions.
- Inside that group, sort by date added descending. For equal document dates, use
  date added descending, then the identifier ascending.
- The rule goes into the single existing owner of document sort policy
  (`DocumentsListStreams.sortedFor`), with its tests extended. Today an undated
  document falls back to `createdAt` and interleaves — that is the behavior being
  replaced.
- **Do not change `FolderHubSort`.** Sorting folders by their most recently added
  document is a separate rule.
- No month grouping.

**Done when:** tests cover both directions, missing values, invalid values and
ties; the visible group header matches the actual ordering.

**Wykonany 2026-09-10** na `codex/design-slice8-date-sorting`; raport w §22,
QA urządzeniowe (punkty 41–47) zdane 2026-09-10.

### Slice 9 — search

- Unify the active field, clearing the query and closing search.
- Remove duplicated headers and excess spacing.
- Keep the search scope and filters.
- Check the keyboard, Back, the no-results state and opening a document.
- Keep the empty-search recovery action, preserve the query when returning from
  a document according to existing behavior, and distinguish an empty library
  from a query with no matches. Helper copy meets Slice 1's contrast gate.

**Done when:** search looks consistent and means exactly what it meant before.

**Zaimplementowany 2026-09-10** na `codex/design-slice9-search`; raport w §23.
Test instrumentalny przeszedł na urządzeniu (5/5, punkt 48); QA urządzeniowe
(punkty 49–56) zdane 2026-09-10.

### Slice 10 — Home and the empty state

- Simplify the empty screen: a compact document motif, a short message, scan and
  import.
- Remove the large glow and the decorative "PDF Ready" badge. That removal
  includes the resources: delete `empty_welcome_badge_format` (which is the
  repo's only `translatable="false"` key) and `empty_welcome_badge_status`, plus
  their occurrences in every locale. Respect `translatable="false"` in the
  string gates and do not invent translations for a key being deleted.
- Keep the current rules for local empty-state actions and for scanner visibility
  in the shell; use the new shell from 1a, without two competing scan buttons.
- The filled state uses the shared cards and the reminder summary.
- For existing empty folder/favorites states, explain the existing next step
  (move via document actions / mark a favorite) in readable concise copy. Keep
  their existing destinations and callbacks; no new assignment workflow here.
- A one-document list may have empty canvas. Do not add stats, marketing panels
  or oversized cards to fill it. The empty Start motif must not push its CTAs
  out of a short viewport or become larger than the task explanation.

**Done when:** the empty and filled Home share one character and the path to
adding a document is obvious.

**Zaimplementowany 2026-09-10** na `codex/design-slice10-home`; raport w §24.
Wariant A motywu (wspólny `EmptyStateMotif`) wybrany przez Rafaela. Test
instrumentalny przeszedł na urządzeniu (28/28, punkt 57); QA urządzeniowe
(punkty 58–63) zdane 2026-09-10.

### Slice 11 — Folders

**Status 2026-09-06: implemented; device visual QA pending (see section 7).**

**Standalone delivery approved 2026-09-06:** execute on the existing shell and
tokens, independently of stages A–C. Includes only the Foldery shortcut-dot
correction from Slice 12. Visible shortcut counts and the labelled create action
are part of this slice; reminder scheduling and global navigation are not.

- Header "Foldery"; drop the redundant "Twoje foldery".
- Put the labelled `+ New folder` action above the list and simplify row framing.
- Show the "Przypięte" / "Pozostałe" split only when it is needed.
- Give "Bez folderu" and "Przypomnienia" one calm shortcut style with no
  decorative borders.
- Show existing shortcut counts; at large font scales the shortcuts collapse
  to a single column.
- Keep the existing folder operations and folder sorting.

**Done when:** the empty, filled and pinned states are all legible without
redundant headers.

### Slice 12 — reminders

- Separate the total number of active reminders from the most urgent due date.
- Home: e.g. "Przypomnienia · 3 aktywne", with "Najbliższe: jutro" below; when the
  most urgent one is overdue, say "Po terminie".
- Keep the existing localized formatting of due dates. Do not introduce the
  withdrawn `DD.MM.RR`.
- Communicate overdue state in text as well as color.
- **Implemented in standalone Slice 11:** remove the amber dot that marks the
  mere existence of future reminders on the
  Folders shortcut (`FolderHubSort.kt:55`). This is a different signal from
  `isUnfiledAttention`, which stays, and from the overdue signals, which stay.
- Reuse the existing state computation; do not touch schedules or notifications.

**Done when:** counts, due dates and states mean the same thing on Home, on the
card and in the reminder list.

**Zaimplementowany 2026-09-10** na `codex/design-slice12-reminders`; raport w
§25. Rafael wybrał wariant A: licznik i najpilniejszy termin z tego samego
zbioru co pełna lista (z „Później”). Test instrumentalny przeszedł na
urządzeniu (33/33, punkt 64); QA urządzeniowe (punkty 65–71) zdane
2026-09-10.

### Slice 13 — Settings

- Keep the delivered information architecture; refine the hierarchy of the
  existing groups and subsections.
- Tonal surfaces without outer borders, quieter dividers, simpler icons.
- Reduce the visual dominance of the Pro card **while leaving its copy and
  behavior exactly as they are** — the 60-document texts belong to the
  current capacity model. The separate monetization plan proposes feature gates;
  it is not implementation authority for this work.
- Treat the app version as secondary information.
- Unify the framing of the subpages without rebuilding security, backup or
  purchase flows. Changes to signature entry, welcome and advanced backup
  disclosure are separately specified in 17–19, not hidden inside this slice.

**Done when:** Settings matches the other screens, without redoing the closed IA
work and without implementing monetization.

**Zaimplementowany 2026-09-10** na `codex/design-slice13-settings`; raport w
§26. Rafael zatwierdził zakres z wersją jako podpisem pod stopką. QA
urządzeniowe (punkty 72–78) zdane 2026-09-10.

### Slice 14 — messages, menus and clean-up

- Unify menus, snackbars, sheets and dialogs through the shared tokens.
- Calm the success messages; keep errors and destructive confirmations legible.
- Check positioning above both the normal navigation and the selection bar.
- Cover partial/expanded sheets, date/time pickers, the signature source sheet,
  destructive dialogs and stacked actions in the rendered matrix. Use common
  surface roles rather than per-screen color fixes.
- Inventory actual loading/error/empty/retry branches of touched screens.
  Preserve last valid content during refresh when available. A failure message
  names the user action/recovery, never raw paths, OCR text or technical codes.
  Reuse existing retry/cancel operations; do not invent retry for an operation
  whose owning contract cannot safely repeat it. Saved-success snackbars remain
  distinguishable from processing; a loading state must not claim completion.
- Delete superseded components and unused resources.

**Done when:** no leftovers of the old framing remain in the affected flows.

**Zaimplementowany 2026-09-10** na `codex/design-slice14-messages`; raport w
§27. Rafael zatwierdził zakres z doprecyzowaniami (akcja „Udostępnij”
podpisanej kopii zostaje, jedna ramka dialogów, mechanika Material snackbara,
kontrast na `surfaceFloating`) i usunięcie komunikatów „Skan/PDF gotowy do
sprawdzenia”. QA urządzeniowe (punkty 79–86) zdane 2026-09-10.

### Slice 16 — readable OCR output and consistent copy/share

**Owners to inspect first:** `OcrTextViewer` in `:ui:document-contract`,
`OcrTextEntityReader` and `CanonicalOcrTextLayoutMapper` in `:domain:documents`,
then only the PDF text-extraction/serialization producer needed to reproduce A02.

- Start with a synthetic reproduction of the observed control-marker-like text,
  broken characters and reading order. Determine whether each comes from source
  PDF content, embedded text extraction, serialized layout or fallback OCR.
  A screenshot does not prove these are BeamDocs' internal control tokens.
- Define one readable-output transformation in the existing owning formatting
  layer. Decode/filter only proven structural artifacts, retain legitimate
  punctuation, identifiers, multilingual text and literal marker-like content.
  Do not apply a broad regex that silently deletes arbitrary document text.
  If a reader/mapper also feeds Smart or search, keep those consumers on their
  existing input contract: the output projection belongs only to the
  viewer/copy/share path. Do not globally normalize shared analysis input as a
  shortcut to fixing a display defect.
- Preserve page/block boundaries where reliable source structure supplies them.
  Do not guess reading order for ambiguous layouts or manufacture missing
  characters. No AI rewrite, cloud request or replacement OCR engine.
- Render, select, copy-all and share the same prepared text. Rebuild entity spans
  and offsets against it; normalization must not highlight or copy the wrong
  substring. Preserve available page information without inventing page numbers
  for a fallback payload that has none.
- Keep original PDF, persisted raw/canonical artifacts, search/index semantics,
  recognition rules and background scheduling unchanged. If reproduction proves
  a storage/producer change is necessary, record the exact additional boundary
  and propose a separate scoped slice instead of quietly expanding this one.
- Keep existing NONE/PENDING/PROCESSING/NO_TEXT/FAILED and internal worker retry
  behavior. Rafael's 2026-09-13 confirmation supersedes the earlier requirement
  to preserve a user-facing retry action: do not expose or reintroduce
  `Ponów OCR`. QA uses a fresh test-PDF import, not manual reprocessing of a
  stored document. Do not add a quality score or claim "corrected" text without
  a supported signal. Slice 16a removes the existing action; slices 16b–16d own
  producer-side investigation and changes.

**Verification:** fixtures for canonical and fallback paths, legitimate lookalike
text, DE/PL characters, multi-column/page boundaries, entity offsets and copy/share
parity; existing formatting/entity tests plus privacy-safe failure checks. No
private screenshot payloads in test fixtures or logs.

**Done when:** the reproduced presentation defect is fixed without losing valid
text, both output paths agree, and any remaining extraction-quality limitation is
reported honestly. A filter without evidence of what it removes is not a fix.

**Zaimplementowany 2026-09-13** na `codex/ocr-16-output-parity`; raport w §36.
Bez filtra i bez zmian producenta: żaden artefakt strukturalny nie jest
rozpoznawalny w samym tekście, więc znaczniki i kolejność kolumn zostają jako
ograniczenie źródła/platformy. QA urządzeniowe (punkty 137–140) zdane
2026-09-13.

### OCR delivery revision — 2026-09-13

Rafael accepted the direction and requested this plan update. The slices below
replace the earlier single-step 16b proposal; all four were implemented on
2026-09-13 (reports §32–§35). Order: **16a -> 16b -> 16c -> 16d**, followed by
final verification of Slice 16 presentation/parity and A02. No manual `Ponów OCR`,
automatic historical reprocessing, new OCR engine or cloud processing.

**Code-review correction, 2026-09-13 (approved by Rafael):** the manual rerun
action still exists in code and gets its own slice 16a. JVM tests cover rules
over page-text lists; the `PdfRenderer -> ML Kit` path needs instrumentation,
which `:data:ocr` does not have yet. Cancellation is traced through the whole
OCR flow, not a fixed list of catch sites. The whole-document minimum never
rejects accepted pages. `NativePdfTextPolicy` has no production caller.

### Slice 16a — remove the manual OCR rerun action (implemented, §32)

**Decision:** Rafael, 2026-09-13; recorded as a supersedes in Project Memory. No
further product approval is needed for this scope.
**Owners/files:** `OcrTextViewer` (`OcrTextViewerActions.canRetryOcr`/`onRetryOcr`,
the toolbar button and the "more" menu row), `DetailOcrDock`,
`DocumentDetailSuccessContent`, `DocumentDetailAction.RetryOcr` and its
`DocumentDetailViewModel` handler, `DocumentDetailDocumentActions`,
`DocumentViewerEvent.RetryOcr`, the `ocr_retry` string and their tests.

- Remove the user-facing action, its handling and the contracts it leaves
  unused. Search every module (`main`, `test`, `androidTest`) before deleting a
  contract, event, string or scheduler call; keep anything another caller uses.
- Keep WorkManager retry (`OcrWorkProcessor`), internal high-resolution and
  preprocessing recognition retries, OCR scheduling after save, OCR statuses and
  their existing explanations. Do not add another manual entry point.
- Check status copy and the "more" menu after removal: no text may point to the
  removed action, and a menu must not be left with only disabled content.

**Verification:** `:ui:document-contract:testDebugUnitTest`,
`:feature:document:testDebugUnitTest`, the `:app` localization gate, full
`-Mode kotlin` and `-Mode ui`; device check of the Detail OCR panel in PL/DE at
100% and 200% font scale.

**Done when:** no user-facing manual OCR rerun remains, internal retry tests pass
unchanged and no orphaned contract or resource is left.

**Zaimplementowany 2026-09-13** na `codex/ocr-16a-remove-manual-retry`; raport w
§32. Test urządzeniowy znalazł w tym samym pasku stałą wysokość, która ucinała
etykiety przy 200 %; poprawione w slice. QA urządzeniowe (punkty 121–125) otwarte.

### Slice 16b — reproduce and characterize native-text defects (implemented, §33)

**Depends on:** 16a. **Owners/files:** `OcrSourceTriagePolicyTest` (JVM rules over
page-text lists), `OcrWorkProcessorTest`, new instrumented tests in `:data:ocr`;
inspect existing artifact persistence tests. `:data:ocr` has no instrumentation
dependencies or test configuration yet; add them in this slice. Synthetic
fixtures belong with their owning tests.

- Compare native extraction, rendered pages and bitmap OCR through real
  `PdfRenderer` on API 35+. Record the source actually selected. Treat the exact
  Latin-1/MacRoman explanation and invisible `CONTROL::` origin as hypotheses
  until reproduced; do not embed private document text in fixtures or logs.
- Characterize the current whole-document fallback: one empty/short/rejected
  page discards all native pages, while bitmap OCR covers only pages 1–40.
  Include 40/41/80-page inputs, a problem at page 60, a blank page and a mixture
  of scanned/native pages. Tests of current behavior are characterization, not
  acceptance of that behavior as the target. Page-count and page-position rules
  are characterized on JVM over page-text lists. The instrumented
  `PdfRenderer -> ML Kit` path uses a small set of synthetic PDFs with a bounded,
  recorded number of recognitions; it does not run 80 ML Kit recognitions per
  scenario.
- Trace page count/source/quality metadata through extraction, canonical layout,
  artifact serialization, search snapshot and UI. Identify exact consumers that
  assume a single source or a contiguous prefix. Inspect legacy artifact readers
  before choosing a backward-compatible coverage representation in 16c.
- Characterize empty OCR, all-page failure, partial failure and cancellation.
  Distinguish no recognized text from a failed attempt. Check whether existing
  artifacts survive failure; do not infer preservation from transaction naming.
- Trace cancellation through the whole flow; the known sites are a starting
  point, not a closed list. Today `OcrWorkProcessor` catches it in the outer
  catch (retry or `FAILED`) and around `analysis.analyze` (`FAILED`), and
  `OcrManager` catches it per page, in its outer catch and in the `runCatching`
  around native extraction and the high-resolution retry.
- Use legitimate text in all eight UI languages plus technical/mathematical
  text, literal markers and non-Latin examples. App locale is not document
  language. The current recognizer is Latin; record that fallback limitation.

**Verification:** `:data:ocr:testDebugUnitTest` (triage and worker rules),
`:data:ocr:connectedDebugAndroidTest` for the synthetic on-device
native/render/OCR comparison and full `codex_check.ps1 -Mode kotlin` for test-code
changes. Report reproducible defects, unsupported hypotheses, baseline latency
and native/OCR invocation counts. A font that fails to reproduce the defect is
an explicit evidence limitation, not a successful reproduction.

**Done when:** checked-in synthetic cases and a concise result table demonstrate
baseline behavior and name the contracts/files 16c must change. No production
triage change or viewer cleanup in this slice.

**Zaimplementowany 2026-09-13** na `codex/ocr-16b-characterization` (baza 16a);
raport i lista kontraktów dla 16c w §33. Hipoteza niewidocznego znacznika
odtworzona; mechanizm A02 dla znaków (poprawny obraz, błędna ekstrakcja) nie.
16c przekazany następnemu agentowi (decyzja Rafaela 2026-09-13).

### Slice 16c — preserve good pages and report incomplete extraction (implemented, §34)

**Depends on:** 16b. **Owners/files:** `OcrSourceTriagePolicy`, `OcrTextExtractor`
(result/source contracts), `OcrManager`, `OcrArtifactPersistence`,
`OcrWorkProcessor`, existing canonical-layout codec/builders and document artifact
read/write owners. UI coverage mapping belongs to the existing shared document
contract used by Detail/PostScan; strings belong to `:core:ui` in all eight locales.
Resolve exact codec/repository paths from 16b before edits. Extract oversized
orchestration along existing ownership boundaries before extending it; the pure
page-selection/assembly rule leaves `OcrManager` first so JVM tests reach it.
Delete `NativePdfTextPolicy` (no production caller) after re-checking every
consumer; keep its useful cases at `OcrSourceTriagePolicyTest`.

- Evaluate and select a source per page. Preserve accepted native pages, OCR
  only pages requiring it, and assemble one result in original page order.
  Keep original page indices even when pages are skipped. Use one text source
  per page initially; no fragment-level native/OCR merging or guessed paragraphs.
- The whole-document minimum (today 80 letters/digits and 8 words) must not
  reject accepted pages or run OCR again. A short document can be correct.
  Whether its text is useful enough for Smart is evaluated separately by the
  Smart owners, not by source triage.
- Replace the first-40-pages fallback with a budget of **40 distinct pages
  requiring bitmap OCR**, visited in document order. Native pages do not consume
  that budget. A page attempted and failed consumes one slot; an internal retry
  of that page uses the same slot and retains current bounded retry rules.
  Keep PDF size/page limits, bitmap/memory limits and serial page processing.
- An 80-page document with one rejected page at index 59 retains the 79 native
  pages and OCRs that page. An 80-page scan OCRs its first 40 pages and reports
  the other 40 as skipped. Pre-API-35/native-unavailable behavior uses the same
  bounded bitmap path; no new platform-extension support is implied.
- Represent per-page source and outcome explicitly: native, OCR, no recognized
  text, failed, or skipped by budget; support an honest mixed-source aggregate.
  Separate total pages, attempted pages and coverage. A successful empty result
  is not proof the physical page is blank. Do not overload `pageCount` to mean
  both a prefix length and arbitrary covered pages.
- Carry coverage/source metadata through the existing artifact boundary and UI,
  with versioned backward-compatible decoding. Old artifacts with no coverage
  metadata have unknown coverage, not invented full coverage. No database schema
  migration is planned; if 16b proves one necessary, specify it separately before
  implementation rather than silently extending scope.
- Preserve usable pages on partial failure; distinguish full completion, partial
  result, no recognized text and extraction failure in persisted metadata and
  presentation. Show a localized, accessible incomplete-result explanation for
  failed/skipped pages, including actual page identities when available. No
  successful-repair claim for empty/failed OCR. Do not promote rejected native
  text to trusted output merely because its fallback failed.
- Keep original PDF and existing stored usable artifacts safe on failure. Text,
  layout, hashes and entity offsets must describe the same selected result;
  normalized search text may retain its existing whitespace projection.
  Preserve transactional writes and existing search query/Smart decision rules.
- Rethrow `CancellationException` at every catch/runCatching boundary on the OCR
  path traced in 16b, including the catch around `analysis.analyze`; close
  pages/renderers and release bitmap resources. Cancellation must not become a
  successful partial result, ordinary page failure or worker retry. Tests prove
  that after cancellation no success or `FAILED` status is written and no retry
  is scheduled.
- Preserve background scheduling, existing internal retry limits, no manual
  rerun and no processing of historical documents. Scope explicitly includes
  mixed-source/coverage artifact metadata and corresponding UI/localization.

**Verification:** actual assembled text/page identities for native-only,
OCR-only, mixed, blank/short and 40/41/80-page cases; native/OCR call counts;
codec round trips and legacy fixtures; partial/all-failed/empty/cancelled work;
transaction failure and resource cleanup. Verify viewer/copy/share/entity offsets
and search across pages before and after a skipped page. On device test fresh
import/save on API 35+ and native-unavailable path, measure latency/peak memory
against 16b, and check coverage copy in eight locales plus PL/DE 200% layout.
Run full `-Mode kotlin`, `-Mode ui`, relevant instrumentation and diff checks.

**Done when:** accepted native pages never disappear due to another page,
bitmap work obeys its budget, incomplete coverage survives persistence and is
visible, old artifacts remain readable, and cancellation/failure contracts pass.
Update Project Memory, App Flow and applicable privacy/artifact documentation.

**Zaimplementowany 2026-09-13** na `codex/ocr-16c-page-coverage`; raport w §34.
Bez migracji schematu. QA urządzeniowe świeżego importu (punkty 126–131) zdane
2026-09-13.

### Slice 16d — detect suspect native encoding conservatively (implemented, §35)

**Depends on:** 16c; do not enable this with whole-document fallback.
**Owners/files:** `OcrSourceTriagePolicy` and reason contract, existing native
triage tests and synthetic PDF instrumented fixtures in `:data:ocr`.

- Add `NATIVE_TEXT_ENCODING_SUSPECT` only for contextual, reproducible evidence.
  Set explicit thresholds from the 16b corpus; document false positives and
  missed cases. Test replacement characters, anomalous symbol sequences inside
  words and repeated corruption, while preserving ordinary whitespace, valid
  accents, combining marks, math, private-use content and literal markers.
  No single broad special-character blacklist or app-locale dictionary rule.
- Suspicion requests OCR of that page under 16c's budget. Validate the candidate
  against the demonstrated corruption and usable-result contract. Do not choose
  native versus OCR by the existing quantity/structure quality score alone.
  Failed/empty/unusable candidates follow 16c's incomplete-result policy.
- Do not guess replacement letters, repair bytes speculatively, delete every
  `CONTROL::`, introduce a new engine or run OCR on every accepted page.
  A marker-only defect or ambiguous reading order may remain; track it separately
  under A02 instead of expanding the encoding heuristic to hide it.
- Record only sanitized reason/aggregate counts. No real OCR text in diagnostic
  logs or committed fixtures; retain on-device processing and existing storage
  protection. Historical OCR artifacts remain unchanged.

**Verification:** positive and negative multilingual corpus with expected text,
not only reason enums; prove a representative regression fails on old behavior.
Real PdfRenderer -> OCR -> persisted artifact -> viewer/copy/share/search on a
fresh test import, including a suspect page after page 40 and exhausted budget.
Confirm accepted pages avoid extra OCR, compare cost with 16b/16c and run full
`-Mode kotlin`, targeted instrumentation and diff checks.

**Done when:** reproduced encoding defects improve without false rejection of
the accepted corpus or coverage regressions. Report unverified A02 aspects and
promote only measured rules to the owner documents. No manual `Ponów OCR` QA.

**Zaimplementowany 2026-09-13** na `codex/ocr-16d-encoding-triage`; raport w §35.
Bez migracji, nowych stringów i nowego wyniku strony. QA urządzeniowe (punkty
132–136) zdane 2026-09-13.

**Rollback for 16c/16d:** revert each code slice independently; retain decoding
support for any new artifacts already written. Reverting code does not repair
or downgrade stored results. No destructive artifact rewrite as rollback.

**Technical references:** [Android text extraction](https://developer.android.com/reference/android/graphics/pdf/PdfRenderer.Page),
[text bounds](https://developer.android.com/reference/android/graphics/pdf/content/PdfPageTextContent),
[ML Kit input guidelines](https://developers.google.com/ml-kit/vision/text-recognition/v2/android),
[Kotlin cancellation](https://kotlinlang.org/docs/exception-handling.html).
These support API constraints, not proof of the cause of A02.

### Slice 17 — consistent signature creation entry

**Owners:** `SignatureDialogs.SignatureSourceSelectionSheet`,
`SignatureSettingsScreen`/ViewModel, `DrawSignatureDialog`,
`SignatureActionsPanel`, `SignatureSource` and `SavedSignatureRepository`.

- Offer the existing methods with consistent labels: Draw / Scan / Photo from
  both document signing and Settings add/replace. Keep source choices secondary
  to the document/save task, and explain the destination of the resulting signature.
- Use app-level composition to bridge the existing features: the Settings
  destination receives a narrow drawing callback/slot; `:app` hosts the public
  `DrawSignatureDialog` from `:feature:signatures` and returns `DrawnSignature`
  to the Settings owner. There is no feature-to-feature dependency or new module.
  The existing `SignatureSource.Drawn` and `SavedSignatureRepository.saveAsDefault`
  already support that result; add the Settings entry through them. Keep drawing
  and rendering implementation in its current owner, without copying it into
  Settings or importing signature-domain types into generic `:core:ui`.
- Settings saves a drawn default only on explicit confirmation; Cancel preserves
  the previous signature. Replacing must retain the old default if drawing,
  rendering or persistence fails. Document signing retains its existing opt-in
  to save a transient signature for later and always creates a signed copy.
- Preserve stroke behavior, colors, placement, delete confirmation, encryption,
  App Lock and entitlement policy. Do not add biometric/legal-signature claims.

**Verification:** draw/confirm/cancel from both entries, replace failure retains
old default, retry, existing scan/photo paths, blank drawing disabled state,
rotation/background/App Lock, large text, saved signature shown when signing.
Run targeted signature/settings tests and a real-device drawing/placement pass.

**Done when:** users can find the existing drawing capability in either place,
with explicit storage intent and no duplicate signature implementation.

**Zaimplementowany 2026-09-10** na `codex/design-signature-entry`; raport w
§28. Rafael zatwierdził zakres razem z atomowym zapisem podpisu domyślnego i
dołożył wymagania: współbieżność, błąd podmiany, testy obu metod repozytorium,
zachowane anulowanie korutyn i polityka Pro bez zmian. QA urządzeniowe (punkty
87–96) zdane 2026-09-10.

### Slice 17b — reliable signature grab and move

**Status:** proposed 2026-09-10 from Rafael's report ("przesuwanie jest trochę
toporne, nie zawsze łapie"); scope approved 2026-09-11 with the page-edge rule
below. Implemented on `codex/design-signature-gestures`; report in §29. Device
QA (points 97–104) passed 2026-09-11.
Signature placement is a protected area.

**Page-edge rule (approved 2026-09-11):** the touch areas are cut to the page, so
at the bottom-end page edge the outward part of the handle is gone. Move keeps the
whole image and only the corner under the knob still resizes; the − / + controls
and a pinch still resize. Letting the handle slide inward over the image was
rejected because it brings back the reported defect at the edge.

**Owners:** `SignaturePlacementFrame` (`SignatureEditCorners`),
`SignaturePlacementGestures`, `SignatureEditCorner`; `SignatureOverlay` and
`SigningPage` host the frame unchanged.

**Verified cause (code, not yet reproduced on device):** the frame draws one
visible resize knob (bottom-end) but places four invisible `BeamUi.minTouchTarget`
drag boxes inside the signature-sized box (`SignaturePlacementFrame.kt:206-218`).
Each box consumes its drag, so the parent `detectTransformGestures` that moves
the signature cancels. The boxes are clamped to the signature's size: a default
signature is sized to 5.5% of the page height (`TARGET_HEIGHT_PERCENT`), about
29 dp tall and 86 dp wide for a 3:1 signature on a ~370 dp page cell, which
makes each box 48 × 29 dp and the left and right pairs together 96 dp wide. At
that size no point of the signature moves it; every drag resizes, and at the
minimum width a shrinking drag does nothing at all.

- A drag that starts on the signature or its frame always moves it and never
  changes its size.
- One visible resize handle, with a touch target that grows outward from the
  corner instead of covering the ink. The three hidden corner zones go.
- A small signature gets a move touch area of at least `minTouchTarget` without
  changing its drawn or saved size.
- One pointer handler owns the gesture and decides move or resize at touch-down
  through a pure, JVM-tested function; the decision holds until release, and the
  signature stays under the finger without a jump or animation.
- Keep pinch-to-scale, the − / + handle bar, the TalkBack move and resize
  actions, and the existing clamp and scale math.

**Verification:** JVM tests for the move/resize decision (small flat signature:
centre and edges move, handle resizes, near the page edge), updated
`SignaturePlacementGesturesTest`; on a device: small and flat signature, grab at
the edges, slow and fast drags, moving never resizes, page swipe outside the
signature still pages, both signing surfaces.

**Done when:** a drag on the signature moves it every time at every size, and
resizing happens only from the visible handle, the − / + controls or a pinch.

### Slice 18 — shorter welcome, complete information

**Status:** scope approved 2026-09-11 with Rafael's corrections: the Free/Pro
table goes rather than hiding behind the disclosure (every feature is in both
plans, so one feature list plus one capacity comparison), no first-view text
retells another, the Continue bar must never cover content at 200 %, and the
tests cover per-entry default, recreation, semantics and large text. Details
start collapsed on first run and expanded from Settings. Implemented on
`codex/design-welcome`; report in §30. Device QA (points 105–112) passed
2026-09-11. Onboarding and localization keys are protected areas.

**Owners:** `WelcomeValueScreen`, `welcome/WelcomeValueHeader`,
`WelcomeFeatureTable`, `WelcomeValueCatalog`, `WelcomeContinueBar`, existing VM.

- First view: short private-scanner promise, three factual benefits (scan/import,
  organize/find, work locally), one concise privacy explanation and a visible CTA.
  Preserve the existing wordmark; no new hero imagery or repeated trust badges.
- Explain the current capacity offer once: all current features in Free up to
  60 committed documents; Pro expands capacity. Preserve actual availability /
  coming-soon status. Use the existing feature catalog for expandable details,
  rather than duplicate a manually maintained list or import proposed Pro gates.
- Keep complete feature information discoverable behind a labelled disclosure.
  First-run and Settings informational variants use the same source; Settings
  still closes normally and must not consume the first-run flag.
- Keep explicit Continue, Back semantics, App Lock precedence and no Billing
  initialization on welcome. Expanding details is not completing onboarding.
- Measure CTA height including wrapped text; content must scroll above the CTA
  at 200%, with disclosure state and accessibility focus preserved on resize.

**Verification:** first run/relaunch/Continue/Back, Settings variant, expanded and
collapsed details, entitlement/availability copy, PL/DE/EN and font-scale matrix;
existing catalog tests plus host flag/navigation tests where behavior is wired.

**Done when:** the first view explains value and the next action without a long
comparison table, and all existing factual information remains accessible.

### Slice 19 — backup progressive disclosure

**Status:** scope approved 2026-09-13 with Rafael's corrections: every visit
starts collapsed and recreation keeps the user's choice, nothing the section
reports (settings arriving, automation switched on, a failure) expands it, the
collapsed summary also names a lost folder and a pending first full copy, the
disclosure is one shared component with neutral keys and an unchanged welcome,
and the 200 % checks cover cut text and reachable actions in PL/DE. Implemented
on `codex/design-backup-disclosure`; report in §31. Device QA (points 113–120)
passed 2026-09-13. Localization keys are a protected area.

**Owners:** `BackupSettingsScreen.BackupSettingsContent`, `content/BackupSections`,
`BackupSectionComponents`; read existing binding/state, do not replace it.

- Keep Backup BeamDocs, destination, last result, create and restore visible.
  Create remains the only filled primary action. Give the current no-backup
  state readable explanation without alarmist or unsupported protection claims.
- Put PDF-copy controls in a labelled "Zaawansowane: kopie PDF" disclosure with
  a short summary explaining that these are readable copies, not the encrypted
  library backup. Preserve the existing limitation/exposure copy.
- When collapsed, still show whether automatic copies are on, and any running
  operation or failure requiring action; expand to the relevant controls when
  the user requests recovery. Never hide enabled automation or errors behind an
  innocent-looking collapsed heading. Collapsing does not stop work or change
  configuration. Preserve disclosure state across recreation where appropriate.
- Retain all four operations, selected folder, password prompts, restore preview,
  cancellation, original scheduling and restore semantics. No change to .bdbak,
  SAF permissions, encryption, default automation state or data model.

**Verification:** unconfigured/configured destination, automatic copies on/off,
running/failure/success in both disclosure states, existing create/restore entry
callbacks, password/preview overlays and large-text/IME layout. Use existing
backup copy-contract tests and relevant UI tests; device smoke all four entries.

**Done when:** simple backup remains clear at first glance and advanced behavior
is discoverable without concealing active work, failures or privacy differences.

### Slice 15 — final audit (last, after all delivery stages)

- Audit with the design skill against the Slice 0 board.
- Fix the inconsistencies found, within the plan's scope.
- Record results, slice status and owner-document updates.
- Recheck A01–A10 against synthetic reproductions and mark each verified, failed
  or deferred with its concrete reason. Do not mark an untested finding fixed.
- Compare against the premium contract and the board, including one-handed use
  of navigation, import, More, Save and signature entry. Record surviving risks;
  a subjective score is not a replacement for acceptance evidence.
- Write the final change description and name every check that was not run.

**Done when:** the evidence is complete and the limitations are explicit.

**Wykonany 2026-09-13** na `codex/design-final-audit`; raport i macierz A01–A10
w §37. Przegląd dokumentów znalazł luki w dowodach i nieaktualne statusy;
przebieg QA 141–145 na syntetycznych PDF-ach znalazł zawijanie etykiety Zapisz
przy 150 % (poprawione: mierzone spiętrzenie przycisków) oraz import ciężkiego
PDF-a bez wyjścia (zapisane jako osobne ustalenie).

---

## 4. Boundaries and scope guards

- The only new module is `:ui:pdf-viewer`. It depends on permitted `core`
  modules; never on another feature module or on `data`.
- `PdfViewerSessionManager`, sessions, errors and the renderer remain the owners
  of PDF handling. No parallel engine, no new storage contract, no
  `:core:pdf-contract`.
- The shared component receives state and emits events. Opening a source,
  finalization and cleanup stay outside Compose.
- Moved files take a new package; page-internal declarations stay `internal`.
- No database migration, no new permission, no change to the original PDF
  format. Slice 16c explicitly permits backward-compatible OCR artifact metadata
  for mixed sources and incomplete coverage; it does not permit a schema migration.
- Navigation geometry/labels (1a), bottom-menu access (6), sorting of missing
  dates (8), OCR presentation (16), manual rerun removal (16a),
  extraction/coverage/triage (16b–16d),
  drawing entry (17), welcome presentation (18)
  and backup disclosure (19) are explicit bounded changes, not blanket claims of
  "visual only". Each updates its owning documentation and relevant tests.
- Do not change purchase/Free/Pro behavior, saved-document names, search query
  semantics or index architecture, Smart inference/learning, notification timing, PDF output, backup
  format or App Lock. Slices 16c–16d deliberately change extracted input to
  search/Smart through existing owners, not their business rules. Existing
  protections apply equally to new entry points.
- The protected data considered are PDF/page images, OCR text, recognized entity
  values, signature strokes/images, paths/URIs and backup credentials. Keep
  audit artifacts local or synthetic and never use them as telemetry.
- A size violation in a touched file is resolved with the minimum extraction the
  rules require. No new exceptions, no raised baselines, no disabled gates to
  hide a regression.
- Tests that describe a deliberately changed interface are updated in the same
  slice as the change.
- New or changed strings keep all eight locales complete, and ownership between
  `:app` and `:core:ui` stays explicit.

---

## 5. Verification and delivery

**Every implementation slice:** scope and size check, `git diff --check`, the relevant
compilation, unit tests for changed logic, and a visual comparison where UI
changed.

For this documentation-only revision, run the docs gate and inspect the scoped
diff; do not claim application tests, screenshot QA or any slice implementation.

**Gates before closing each PR:**

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode kotlin
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode ui
```

These cover compilation, tests and lint. Report explicitly on the module
dependency contracts, the raw-`.dp` ratchet, the color guard, and string
completeness and ownership. A changed test expectation belongs to the same slice
as the change it describes.

**QA matrix:**

- Light and dark; PL, DE, EN; font scale 100%, 150%, 200%; ~320 dp and typical
  360/412dp widths. Separately test increased display density, landscape/short
  windows and keyboard insets; font scaling alone does not cover density.
- Remaining locales: resource completeness, plus a check of the longest labels.
- Selection: one and many documents, the vertical action layout, ×, Back,
  snackbar, TalkBack and disabled animations.
- Dates: language change without a restart, time zones, the year boundary,
  missing values, and both sort directions.
- PDF: scan/import → all pages → save → Detail; discard, errors, retry, rotation,
  backgrounding and finalization.
- Smart suggestions against manual edits, OCR, signing, reminders and App Lock.
- Empty lists, long names, pins, the keyboard, no results, and the last item
  above the bottom bar.
- Shell: all-labelled row and grid/row fallbacks, empty-home scan suppression,
  import shortcut/coach mark, origin selection, inactive layer hit targets and
  TalkBack order; stable viewport/scroll position and one-handed bottom More.
- Contrast: measured composited colors on actual surfaces, including empty
  instructions, helper labels, selected states and focused controls. Keep the
  measured values with the reviewed state; test normal and dark separately.
- OCR: canonical/fallback parity, synthetic technical-artifact reproduction,
  retained legitimate content, output offsets, selection/copy/share and failure.
- Signature: both creation entries, explicit default persistence, cancellation,
  replacement failure, transient opt-in, rotation and App Lock.
- Welcome: first-run versus Settings, details expansion, current capacity and
  availability copy, CTA reachability and unchanged first-run flag semantics.
- Backup: collapsed/expanded with configured automation, current work and
  failures; all existing create/restore entries and password/preview overlays.

**Targeted checks before the broad PR gates:**

| Slices | Existing tests / verification owners |
| --- | --- |
| 1, 1a, 2, 6, 14 | `:app:testDebugUnitTest` design/navigation contracts, `:ui:document-contract:testDebugUnitTest` bulk-action tests and changed Compose semantics tests; device chrome matrix. |
| 5; 3–4b | `:feature:postscan:testDebugUnitTest`; for PDF also `:core:storage:testDebugUnitTest`, `:data:documents:testDebugUnitTest`, architecture tests and the explicit three-level 4a/4b cases. |
| 7–12 | `:feature:document:testDebugUnitTest`, existing card/folder/reminder tests and the changed sort owner's tests; synthetic list screenshots. |
| 16 | `:domain:documents:test`, `:ui:document-contract:testDebugUnitTest`; locate and run canonical-layout mapper tests at their current owning module before moving expectations. |
| 16a | `:ui:document-contract:testDebugUnitTest`, `:feature:document:testDebugUnitTest`, the `:app` localization gate; full `-Mode kotlin` and `-Mode ui`. |
| 16b–16d | `:data:ocr:testDebugUnitTest` (`:domain:ocr` has no test sources; its OCR policies are tested there), `:data:ocr:connectedDebugAndroidTest` from 16b, affected artifact/codec and shared document UI tests; full `-Mode kotlin` for every code slice. 16c also runs `-Mode ui`; each slice's device/coverage/failure checks are specified above. |
| 17–19 | `:feature:settings:testDebugUnitTest`, `:feature:signatures:testDebugUnitTest` where signing changes, existing welcome/backup-copy tests and host navigation tests; device entry-point matrix. |

These are Gradle tasks, invoked via `gradlew.bat <tasks> --console=plain`.
Check the current task/test location before executing a slice; never interpret
zero matched tests as a pass. Add meaningful regression cases for changed policy,
not assertions that merely repeat component implementation.

Animation and preview continuity are checked on a device or from a recording. A
missing device or release configuration is reported as a check not run, never as
a pass.

**Delivery order and dependencies (supersedes the original three-PR stack):**

| Stage / proposed branch | Slices in execution order | Dependency / release checkpoint |
| --- | --- | --- |
| A · `codex/design-foundations` | 0, 1 | Board and owner decisions are recorded in section 11; Slice 1's token, contrast and shared-sheet work is implemented (section 8). This branch also contains the independent Foldery slice below. |
| B · `codex/design-readability` | 5, 7 | A only. Deliver visible Save values and legible cards on the current PDF implementation. Slice 5 is implemented (section 9); slice 7 is implemented (section 14). |
| C · `codex/design-navigation` | 1a, 2, 6 | A only technically; deliver after B to keep review focused. Labelled shell, measured bars and reachable document actions. |
| D · `codex/design-ocr-output` | 16a -> 16b -> 16c -> 16d, then 16 parity/A02 closure | A only externally; internal order is mandatory. Each slice gets a scoped commit/PR; no encoding rejection before page-preserving assembly. Does not wait for shared PDF work. |
| Standalone Foldery · `codex/design-foundations` | 11 + Foldery dot from 12 | Implemented on the current shell/tokens; automated checks passed, device visual QA open. |
| E · `codex/design-screens` | 9, 10, remaining 12, 13, 14 | A–C integration: reuse the new cards, shell and tokens, preserve root Settings IA. Slice 11 and its Foldery dot correction are delivered independently on the current shell; integrate visually again after shell changes. |
| F · separate `codex/design-signature-entry`, `codex/design-welcome`, `codex/design-backup-disclosure` PRs | 17; 18; 19 | A/E integration as needed. Each entry/subpage change is independently reviewed with its protected-boundary checks. |
| G · `codex/design-pdf` | 3, 3b, 4a, 4b | A and integration with B's form. Preserve the detailed PDF safety plan; checkpoints after move, appearance, 4a, and 4b. Split PRs at those checkpoints if the diff becomes hard to review. |
| H · `codex/design-date-sorting` | 8 | B/E integration; dedicated behavior change, never bundled into card appearance. |
| I · final audit/report | 15 | After all required stages; close the A01–A10 evidence matrix. |

These are proposed implementation branches, not branches created by this edit.
Prefer a PR per finished concern from the latest integrated base. Stack only
real dependencies; do not make B–F wait for G. Every verified slice remains its
own commit. Show the actual dependency base in each PR, rebase/retarget after
its prerequisite merges, and check that the displayed diff contains only that
PR's work. Nothing is merged into `main` without Rafael's review.

Each checkpoint records changed files, test/device evidence, known limitations
and its verified commit. A failing gate leaves that slice open. Revert the
affected scoped commit for a regression; do not disable guards or broaden a
baseline. Re-audit dependent slices if an earlier shared contract is reverted.

---

## 6. Remaining evidence and deliberately deferred scope

- **Board and shell fit:** the navigation direction is authorized; verify exact
  heights, fit and viewport space in Slice 0/1a rather than asking again whether
  navigation may change. Do not implement an unmeasured 2×2 fallback as a visual
  guess or claim one-handed usability from a static frame.
- **OCR origin:** A02 is confirmed visually, its exact cause is not. Slice 16b
  owns reproduction; 16c owns page preservation/coverage and 16d encoding triage.
  Slice 16 owns presentation parity. Marker and reading-order defects remain
  open unless verified independently. Do not block unrelated stages on this work.
- **Carrying the page index out of PostScan:** deliberately deferred. Slice 4b
  preserves it inside the staging-to-document handover; leaving PostScan still
  opens the next workspace at its current default page. This is a scope choice,
  not a missing permission to redesign navigation or a blocker for this plan.
- **Detail preview in landscape:** observed on A065 on 2026-09-07 while running
  the Slice 3 device pass. The preview panel takes `weight(1f)` in a short
  landscape column, and `FitHeight` derives the page width from that height, so
  the page renders as a thumbnail inside a wide empty band. Giving the panel
  more height in landscape is a Detail layout change, not part of unifying the
  shared preview, and Rafael deferred it on 2026-09-07 until the plan is
  delivered. Slice 3b still fixes the part that is its own: in light theme the
  workspace background and the page surface resolve to the same colour, so the
  page has nothing to stand against. **Resolved 2026-09-14** on
  `codex/detail-landscape-layout`: a compact-height window moves the dock and
  the OCR panel into a column beside the page (Project Memory entry of that
  date).
- **Monetization:** the feature-gates/micro-trial proposal remains separate and
  unimplemented. Welcome, Settings and all new entry points describe/enforce the
  production entitlement model in force when their slice ships, using its shared
  policy. Never blend a proposed model into a visual consistency release.


## 7. Raport wykonania — Foldery, 2026-09-06

Zakres: samodzielny Slice 11 oraz wyłącznie usunięcie kropki przypomnień na
Folderach ze Slice 12. Pozostała część Slice 12 i globalny redesign pozostają
niewykonane. Implementacja na `codex/design-foundations`, bez zmiany nawigacji.

Wykonano:
- [x] Tytuł ekranu zgodny z lokalizowaną nazwą Foldery; usunięty powtórzony
  tytuł biblioteki na głównym widoku. Zachowane nagłówki wyników/filtrów.
- [x] Czytelna akcja `+ Nowy folder`, istniejący formularz i reset filtrów.
- [x] Tonalne skróty z promieniem 16 dp, widocznymi licznikami i bez kropki.
  Zachowane warunki widoczności, kolejność, wyszukiwanie i miejsca docelowe.
- [x] Jedna kolumna skrótów od skali tekstu 150%; etykiety mogą się zawijać,
  kontrolki zachowują minimum 48 dp i opisy dostępności.
- [x] Foldery w pionowej liście: brak ramki ikon i zewnętrznej ramki grupy,
  subtelniejsze separatory. Zachowane stany zaznaczenia, focus i swipe Options.
- [x] Nagłówki grup tylko przy obecności obu grup; jedna grupa przypiętych
  zachowuje oznaczenia w wierszach. Indeksy przewijania uwzględniają nowy układ.
- [x] Wydzielone renderowanie wiersza z wcześniej ponadlimitowego pliku
  `FolderHubRow.kt` do `FolderHubRowContent.kt`; bez zmiany odpowiedzialności modułów.

Weryfikacja:
- PASS: `:app:compileDebugKotlin`.
- PASS: `:feature:document:testDebugUnitTest --tests '*FolderHub*'`: 46 testów,
  0 błędów. Obejmuje politykę wyszukiwania/tworzenia, sortowanie, widoczność
  i routing skrótów, liczniki oraz indeksy przewijania po zmianie nagłówków.
- PASS: `:app:testDebugUnitTest --tests '*ModuleDependencyDirectionTest'`: 22 testy, 0 błędów.
- PASS: `scripts/codex_check.ps1 -Mode docs` i `git diff --check`.
- Zmienione pliki komponentów mieszczą się w limicie 400 linii; wydzielony
  komponent ma 260 linii, właściciel interakcji 245. Bez nowych zależności,
  zmian danych, harmonogramów, prywatności ani kluczy lokalizacji.

Commit implementacji: `805e48ee` — `ui: refine folder layout and counted shortcuts`.

Kroki tej kontroli są w §10.

Pozostała kontrola ręczna (nie oznaczać jako zaliczona): wygląd pustego i pełnego
ekranu, PL/DE, jasny/ciemny motyw, 150%/200%, długie nazwy, TalkBack oraz
interakcje tworzenia, otwierania, zaznaczania i opcji na urządzeniu. `adb devices`
nie wykazało podłączonego telefonu ani emulatora. Kontrola statyczna układu nie
zastępuje tej weryfikacji; nie zamykamy jeszcze wizualnego kryterium odbioru.

## 8. Raport wykonania — Slice 1 (fundament), 2026-09-06

Zakres: mapowanie ról powierzchni, kontrast tekstu pomocniczego i jeden
właściciel arkusza dolnego. Bez zmian nawigacji, danych, uprawnień i logiki.
Implementacja na `codex/design-foundations`.

Wykonano:
- [x] `surfaceContainerLowest/Low/Container/High/Highest`, `surfaceDim` i
  `surfaceBright` zmapowane w `Theme.kt` na istniejącą drabinę Beam, ranga po
  randze, bez nowych kolorów. To usuwa źródło A09: `lightColorScheme()` i
  `darkColorScheme()` wyprowadzały te role z bazowej palety Material, więc
  `AlertDialog`, `DatePickerDialog`, `TimePicker`, domyślny `ModalBottomSheet`
  i domyślny `Card` renderowały się lawendowo obok ręcznie kolorowanych
  powierzchni Beam.
- [x] Menu importu w powłoce przeniesione na `BeamDropdownMenu` — było
  ostatnim menu na domyślnym kontenerze. Bez zmiany układu i routingu.
- [x] A05: usunięta alpha z tekstu pomocniczego listy dokumentów (pusty stan,
  podpowiedź porządkowania, podpowiedź OCR). Zmierzone wartości w trybie
  jasnym: 3,1:1 na tle aplikacji i 3,6:1 na powierzchni podpowiedzi przed
  zmianą, 5,9:1 i 5,7:1 po. Tryb ciemny przechodził już wcześniej.
- [x] `BeamBottomSheet` w `:core:ui` przejmuje tło, atrament, promień i uchwyt
  wszystkich 18 arkuszy. Cztery arkusze zmieniają wygląd i trafiają na tło,
  którego używało już trzynaście pozostałych.

Weryfikacja:
- PASS: `scripts/codex_check.ps1 -Mode kotlin` (kompilacja, testy wszystkich
  modułów, granice architektury) i `-Mode ui` (Android lint).
- PASS: `git diff --check`.
- Nowe bramki: mapowanie ról przypięte ranga po randze oraz porównanie z
  schematem zbudowanym bez tych ról (usunięcie mapowania jest czerwone, nie
  ciche); zmierzone kontrasty przy stanie poddanym przeglądowi; brak alphy na
  tekście listy; wyłączność `BeamBottomSheet` nad `ModalBottomSheet`.
  Każda bramka została sprawdzona jako czerwona bez swojej poprawki.
- Sufit surowych literałów `.dp` obniżony 117 → 114.

Naprawione przy okazji, nie spowodowane tą zmianą: dwie asercje w
`ColorMigrationGuardTest` były czerwone od `805e48ee` (opisywały usuniętą
kropkę przypomnień i plik sprzed wydzielenia `FolderHubRowContent.kt`), a
`SignatureActionsPanel.kt` był zapisany w CRLF, przez co `git diff --check`
zgłaszał każdą dotkniętą linię. Bez tego bramka Slice 1 nie mogła przejść.

Niewykonane w tym slice (świadomie, z dowodami):
- Przegląd 51 dekoracyjnych obramowań w 37 plikach. Nie jest to jedna
  recenzowalna zmiana i wymaga zmierzonego kontrastu sąsiadujących powierzchni
  dla każdego przypadku. Kontrprzykład: obramowanie `OrganizationHint` jest
  nośne — `surfaceMuted` względem tła daje 1,04:1, więc jego usunięcie
  ukryłoby panel.
- Placeholder wyszukiwania w `TopLevelInlineSearchRow` przyciemnia
  `textTertiary` do 0,78. Ten sam rodzaj defektu co A05, ale należy do Slice 9.
- Uchwyt przeciągania doku OCR (`DetailOcrDock`) to `textMuted` przy 0,48 w
  trybie jasnym. Grafika sterująca, nie tekst; należy do Slice 6/16.
- Tablica docelowa i promocja decyzji do dokumentów właścicielskich ze Slice 0
  pozostają otwarte.

Kroki tej kontroli są w §10.

Pozostała kontrola ręczna (nie oznaczać jako zaliczona): wygląd dialogów,
selektorów daty/godziny i wszystkich 18 arkuszy w trybie jasnym i ciemnym,
PL/DE, 150%/200% oraz przy podniesionej gęstości. `adb devices` nie wykazało
podłączonego telefonu ani emulatora, więc wizualne kryterium odbioru Slice 1
pozostaje otwarte.

Commity: `ebbf7543` (role powierzchni), `ad545151` (kontrast), `274aed62`
(normalizacja końców linii), `a6a63ab6` (właściciel arkusza).


## 9. Raport wykonania — Slice 5 (formularz i przyciski PostScan), 2026-09-06

Zakres: pole nazwy, wiersz folderu, kolejność sekcji przeglądu oraz geometria
przycisków Odrzuć/Zapisz. Bez zmian bramek Smart, ochrony ręcznej edycji,
uczenia, prywatności, żądania zapisu i przepływu odrzucenia. Implementacja na
`codex/design-readability`, na obecnym podglądzie PDF (niezależnie od slice'ów
3–4b).

Wykonano:
- [x] Nazwa i folder renderowane bezwarunkowo. Dotąd oczekująca propozycja Smart
  je **zastępowała**, więc dwie wartości, które zapisze Save, były niewidoczne,
  dopóki użytkownik nie otworzył arkusza. Propozycja jest teraz opcjonalnym
  przeglądem **pod** nimi.
- [x] Kolejność sekcji przeniesiona do czystej funkcji `postScanReviewSections`
  (podgląd → wartości → propozycja → informacja o imporcie). Dzięki temu
  „propozycja nigdy nie zastępuje wartości" jest asercją, nie komentarzem przy
  `if/else`.
- [x] Pole nazwy dostaje obramowanie reagujące na focus (`borderSoft` →
  `focusedBorder`) i karetkę w kolorze `primary` — dokładnie ten sam zabieg co
  `TopLevelInlineSearchRow`, żeby przegląd nie wprowadzał drugiego rodzaju
  pola tekstowego. Zachowane: dwie linie, `ImeAction.Done`, etykieta dostępna
  i czerwony komunikat przy pustej nazwie.
- [x] Wiersz folderu dostaje chevron i jeden cel dotykowy na całą szerokość,
  z domyślną falą. Wartość folderu przestała być ukryta przez
  `clearAndSetSemantics`.
- [x] `PostScanPalette` dostaje `focusedBorder` — rola istniała już w
  `BeamColors`, brakowało jej tylko w kontrakcie PostScan.
- [x] Odrzuć i Zapisz: równe wagi (było `0.46f` vs `1f`), 12 dp odstępu w
  układzie poziomym i spiętrzonym, minimum 48 dp. Zapisz zachowuje jedyne
  wypełnienie, Odrzuć pozostaje czerwonym tekstem na płótnie.

Weryfikacja:
- PASS: `scripts/codex_check.ps1 -Mode kotlin` (kompilacja, testy wszystkich
  modułów, granice architektury, ratchet surowych `.dp`, bramki kolorów i
  łańcuchów) oraz `-Mode ui` (Android lint).
- PASS: `:feature:postscan:testDebugUnitTest` — nowy `PostScanReviewSectionsTest`
  (4 przypadki) plus istniejące testy polityki PostScan.
- Bramka sprawdzona jako czerwona bez poprawki: przywrócenie warunku
  `stripRole != Smart` przy sekcji wartości daje 2 z 4 przypadków na czerwono.
- PASS: `git diff --check`.

Niewykonane w tym slice (świadomie):
- Copy paska Smart pozostaje przy istniejących kluczach
  (`smart_postscan_title` / `smart_postscan_banner_body` / `smart_row_action_review`),
  które już mówią „Propozycja nazwy dokumentu · Sprawdź". Skrócenie do jednego
  zdania z planu wymagałoby nowych wartości w ośmiu lokalizacjach i należy do
  slice'u kopii, nie do zmiany układu.
- Slice 7 (jedna karta dokumentu) — druga pozycja stage B, wykonana, §11.

Kroki tej kontroli są w §10.

Pozostała kontrola ręczna (nie oznaczać jako zaliczona): pole nazwy z klawiaturą
i bez, focus i karetka w obu motywach, długie nazwy folderów, PL/DE przy
150%/200% (układ spiętrzony przycisków), TalkBack na wierszu folderu oraz
przegląd z oczekującą propozycją Smart i bez niej. `adb devices` nadal nie
pokazuje urządzenia, więc wizualne kryterium odbioru Slice 5 pozostaje otwarte.

Commity: `ce429906` (formularz i kolejność sekcji), `5740f4a8` (geometria
przycisków).


## 10. QA urządzeniowe — otwarte kryteria odbioru

Foldery (§7), Slice 1 (§8) i Slice 5 (§9) przeszły bramki automatyczne i weszły
na `main` bez weryfikacji na sprzęcie — `adb devices` nie pokazywał urządzenia
w żadnej z tych sesji. Jedna lista, bo blokuje je ta sama rzecz. Kolejność jest
wg ryzyka, nie wg numeru slice'u. Zatwierdzona przez Rafaela 2026-09-06.

Progi pochodzą z kodu, nie z tego planu: spiętrzenie przycisków akcji następuje
przy `fontScale >= 1.7` lub szerokości poniżej 320 dp
(`BeamUi.adaptivePolicyFor`), więc **przy 150% oba przyciski nadal stoją w
rzędzie**. Pasek propozycji Smart pokazuje się, dopóki OCR nie jest `DONE`
(`postScanPolicyAllowsStrip`).

Przygotowanie: `adb shell settings put system font_scale 1.5`, osobno
`adb shell wm density 480` razem z `font_scale 2.0`; reset przez
`adb shell wm density reset`. PostScan ma `FLAG_SECURE`, więc `screencap` daje
czarny obraz — używać `uiautomator dump` albo zdjęcia.

### Slice 5 — najwyższe ryzyko

1. Przyciski przy 150%, PL i DE. Odrzuć dostał równą szerokość zamiast `0.46f`,
   więc Zapisz **stracił** miejsce. Sprawdzić, czy „Speichern"/„Verwerfen" nie
   łamią się ani nie dostają wielokropka. To najbardziej prawdopodobna regresja
   tego slice'u.
2. Przy 200% przyciski spiętrzone: Zapisz nad Odrzuć, pełna szerokość, 12 dp.
3. Klawiatura przy polu nazwy. Pole jest wyższe o obramowanie i padding, a pasek
   Save celowo nie ma `imePadding`. Sprawdzić dostęp do pola i czy IME go nie
   zasłania.
4. Przegląd z oczekującą propozycją Smart (skan dokumentu z czytelnym tekstem,
   wejść zanim OCR się skończy): podgląd → **nazwa i folder** → pasek propozycji
   → informacja o imporcie. Nazwa i folder muszą być widoczne nad paskiem — to
   jest defekt, który slice naprawia.
5. Focus i karetka w obu motywach. Obramowanie zmienia się z `borderSoft` na
   `focusedBorder`; w ciemnym motywie to jasny mint — sprawdzić, czy nie ginie.
6. Wiersz folderu: cały wiersz klikalny łącznie z chevronem i pustym miejscem,
   fala na całą szerokość, TalkBack czyta „Folder, <nazwa>" raz.
7. Pusta nazwa: czerwony komunikat w miejscu tekstu, Zapisz nieaktywny.
8. Długa nazwa folderu: dwie linie z wielokropkiem, chevron nie wypchnięty.
9. Import PDF: informacja o nienaruszonym oryginale nadal ostatnia, pod paskiem.
10. Zapis pisze to, co widać: własna nazwa przy widocznej propozycji, zapis bez
    otwierania arkusza → dokument dostaje nazwę użytkownika. Drugi przebieg z
    akceptacją propozycji w arkuszu.

### Slice 1

11. Dialogi i selektory daty/godziny nie są lawendowe (defekt A09). Najszybciej:
    przypomnienie w szczegółach dokumentu i dowolne potwierdzenie usunięcia.
12. Cztery arkusze, które zmieniły tło: wybór źródła podpisu w Ustawieniach,
    wybór źródła przy podpisywaniu, podgląd auto-przywracania oraz arkusze w
    Ustawieniach — to samo tło i uchwyt co pozostałe czternaście.
13. Menu importu w powłoce (`BeamDropdownMenu`): tło i szerokość.
14. Teksty pomocnicze listy dokumentów (pusty stan po filtrze, podpowiedź
    porządkowania, podpowiedź OCR) — bez alphy, wyraźnie czytelne w jasnym motywie.

### Slice 7 — przebieg 2026-09-06 na A065 (Android 16, 1080×2412, 420 dpi)

Wykonane na `codex/design-card`, commit `8507021c`, build `:app:installDebug`.
Ciemny motyw. Warianty: 411 dp i 320 dp (`wm size 840x2412`), skala 100/150/200%,
DE i PL (język przełączany w Ustawieniach aplikacji — systemowe
`cmd locale set-app-locales` nie działa, bo aplikacja ma własne ustawienie
języka). Stan urządzenia przywrócony: `font_scale 1.0`, `wm size reset`,
język „System (Standard)".

15. **Zaliczone.** Tytuł na dwie linie z wielokropkiem na końcu przy 100%, 150%
    i 200%. „20260128 094254 Aenderungsbescheid" i „BavariaDirekt Versicherung
    AG.bdpdf - signiert" łamią się na dwie linie zamiast tracić środek.
16. **Zaliczone w obu językach.** Na 320 dp DE i PL żadna data nie została
    ucięta; liczba stron schodzi do drugiej linii. Obie etykiety sprawdzone:
    „vom 10. Dez. 2025" / „z dnia 10. gru 2025" oraz „Hinzugefügt 6. Sept.
    2026" / „Dodano 6. wrz 2026". Pomiar działa w obie strony: na pełnej
    szerokości PL mieści „z dnia 10. gru 2025 · 5 stron" w jednej linii, a
    dłuższy niemiecki odpowiednik na tej samej karcie rozdziela się na dwie.
17. **Zaliczone.** Przy 200% data zawija się na dwie linie, liczba stron zawsze
    pod nią, nic nie jest przycięte, a ostatnia karta listy stoi w całości nad
    paskiem nawigacji.
18. **Częściowo.** Folder bez pojemnika jest czytelny (sprawdzone: „Arbeit",
    „Versicherungen", „Nieprzypisane"). Bursztynowego stanu **nie dało się
    odtworzyć** — na urządzeniu jest jeden dokument bez folderu i został
    dodany dzisiaj, więc próg trzech dni nie jest spełniony. Warunek pokrywa
    `DocumentCardTest`; wygląd bursztynowej wersji pozostaje niesprawdzony na
    sprzęcie. Odtworzenie wymagałoby przestawienia zegara urządzenia, co rusza
    planowanie przypomnień — do zrobienia świadomie, nie mimochodem.
19. **Zaliczone.** Ta sama karta na Start, w folderze „Arbeit", w Ulubionych, w
    wynikach wyszukiwania i na liście terminów. W Ulubionych gwiazdka jest
    poprawnie nieobecna (`FavoritesList`), pigułka podpisu i przypomnienia
    zostają.
20. **Zaliczone** (drzewo dostępności, nie TalkBack „na ucho"). `uiautomator
    dump` pokazuje wartości wprost: „z dnia 10. gru 2025 · 5 stron" jako jeden
    tekst w wariancie jednoliniowym oraz „Dodano 5. wrz 2026" + „2 strony" jako
    dwa teksty w wariancie spiętrzonym. Nic nie jest ukryte za
    `clearAndSetSemantics`.

Poza slice'em 7, zauważone przy okazji: na 320 dp w PL skrót „Przypomnienia"
na ekranie Foldery łamie się na „Przypomnieni / a". To slice Foldery, nie 7.

### Foldery

21. Pusty i pełny ekran, skróty z licznikami, brak kropki przypomnień, jedna
    kolumna skrótów od 150%, nagłówki grup tylko przy obu grupach, swipe →
    Options, zaznaczanie.

### Slice 3 — przeniesienie bez zmian wizualnych

22. Detail: pierwsza strona podglądu, przejście z miniatury, zoom, komunikat
    błędu, licznik stron, obrót urządzenia. Kryterium: żadnej różnicy wobec
    `28d77156`. **Zaliczone 2026-09-07 na A065.** Pełnoekranowy
    `PdfViewerScreen` niesprawdzalny — `Routes.pdfViewer(id)` nie ma żadnego
    wywołania w bazie kodu, więc trasa jest zarejestrowana, ale nieosiągalna
    z UI. Stan sprzed tego slice'u.

### Slice 3b — jeden wygląd wspólnego podglądu

23. Detail, tryb jasny i ciemny, PL i DE, 100/150/200%: strona odcina się od
    tacy (taca wpuszczona, strona biała), licznik stron w prawym górnym rogu
    w jednej ramce, jeden odstęp wokół strony, brak podwójnego pasma tła pod
    ramką podglądu. Przejście z miniatury i zoom bez zmiany zachowania.
    Otwarcie dokumentu: szkielet i realna powierzchnia mają ten sam kolor i
    ten sam rozmiar strony — bez skoku. Przesunięcie na drugą stronę: strona
    przed renderem pokazuje ikonę z kręciołkiem, nie pustą dziurę.
    Uszkodzony PDF: obramowana karta z komunikatem i przyciskiem
    „Spróbuj ponownie".

### Slice 4a — źródła i bezpieczna sesja

24. Skan i import, tryb jasny i ciemny, PL i DE, 100/150/200%: ekran sesji
    („zapisywanie") pokazuje podgląd na wspólnej powierzchni — ta sama taca,
    ta sama karta strony, ten sam licznik co Detail. Nie ma już pigułki
    strony w lewym dolnym rogu ani tacy w innym kolorze.
25. Dokument wielostronicowy: dopóki sesja jest gotowa do przeglądu, strony
    dają się przekartkować w bok. Po przejściu w „finalizowanie" widoczna
    strona zostaje na ekranie — bez mignięcia, bez powrotu do strony 1.
26. Zapis kończy się normalnie i przekazanie do gotowego przeglądu odbywa się
    bez pustej klatki. Miniatura przekazana dalej to ta sama strona.
27. Wyjście i powrót w trakcie finalizowania: ekran pokazuje pierwszą stronę
    albo spokojne ładowanie, nigdy komunikatu błędu. Zapisany dokument po
    zakończeniu ma komplet stron.
28. Odrzuć w trakcie przeglądu: sesja znika, plik znika, brak komunikatu
    o błędzie odczytu w logu.
29. Nieudana finalizacja (jeśli da się wywołać): „Spróbuj ponownie" ponawia
    zapis, podgląd nie znika w trakcie ponowienia.

### Slice 4b — pełny podgląd PostScan

**Każdy punkt na tym samym dokumencie w obu ekranach.** Dotychczasowe screeny
porównywały 36-stronicowy dokument z jednostronicowym, co nie rozstrzyga skali.
Potrzebny jest jeden PDF A4 i jeden nie-A4 (np. paragon), ta sama strona,
Detail i PostScan obok siebie.

30. Skan i import, tryb jasny i ciemny, PL i DE, 100/150/200%: **gotowy
    przegląd** (po zapisaniu dokumentu) pokazuje podgląd na tej samej
    powierzchni co ekran sesji i co Detail — ta sama taca, ta sama karta
    strony, licznik stron w prawym górnym rogu. Nie ma już pigułki strony
    w lewym dolnym rogu.
31. Dokument wielostronicowy w gotowym przeglądzie: wszystkie strony dają się
    przekartkować w bok, zoom działa jak w Detail. Formularz i pasek Zapisz /
    Odrzuć zostają na swoim miejscu i nie są zasłaniane.
32. **Przekazanie indeksu strony.** Na ekranie sesji przejdź na stronę 3
    i poczekaj, aż się wyrenderuje. Po zapisaniu: kurtyna pokazuje stronę 3
    i licznik `3 / M`, a gotowy przegląd otwiera się na stronie 3. Nigdzie po
    drodze nie mignęła strona 1.
33. **Brak podstawiania strony 1.** To samo, ale przejdź na stronę 3 i zapisz
    natychmiast, zanim się wyrenderuje: kurtyna pokazuje żywy podgląd albo
    ładowanie — nie pierwszą stronę.
34. Dokument jednostronicowy: kurtyna i przegląd zachowują się jak dotąd,
    licznik `1 / 1`, brak przewijania w bok.
35. Import PDF (ścieżka bez sesji): kurtyna nadal pokazuje pierwszą stronę
    i `1 / M`, przejście w przegląd bez skoku.
36. Strona z błędem renderu w gotowym przeglądzie: karta z komunikatem
    i „Spróbuj ponownie" — przycisk faktycznie ponawia. Plik usunięty spod
    aplikacji: komunikat o niedostępnym źródle, bez pętli ponowień.

Poza zakresem tej listy: kontrasty są przypięte w
`LightModePaletteContractTest`, a logiki Smart Slice 5 nie ruszał — punkt 10
sprawdza wyłącznie, że zapis nadal pisze to, co pokazuje ekran.

## 11. Raport wykonania — Slice 0 (specyfikacja), 2026-09-06

Zakres: trwała specyfikacja i relacje planów. Bez zmian w kodzie aplikacji,
nawigacji, danych, OCR, podpisach, backupie, uprawnieniach lub billing.
Implementacja na `codex/design-specification`, z bazy `main`.

Wykonano:

- [x] Dodano wersjonowaną tablicę docelową
  `docs/design/DESIGN_CONSISTENCY_TARGET_BOARD.md`. Obejmuje syntetyczne stany:
  pusty i pełny Start, wspólną powłokę oraz stres DE/320 dp/200%, Foldery,
  Ulubione, Ustawienia, Detail, oba stany PostScan, zaznaczanie, OCR, podpis,
  welcome i backup. Każdy wiersz wskazuje hierarchię, komponenty/tokenu i
  kryterium QA; nie zawiera prywatnych zrzutów ani danych dokumentów.
- [x] Tablica i ten plan są wpisane do indeksu dokumentacji.
- [x] `BeamDocs_UI_System.md`, `BeamDocs_App_Flow.md` i
  `BeamDocs_Project_Memory.md` promują zatwierdzony kierunek: cztery cele
  powłoki mają widoczne etykiety, a mierzalny fallback Slice 1a nie może ukryć
  celu, obciąć etykiety ani zmienić istniejącego kontraktu Scan/import/origin.
- [x] Właściciele linkują oraz zawężają supersession wobec
  `VISUAL_NORM_ROLLOUT_PLAN.md`, `SETTINGS_IA_PLAN.md`,
  `FOLDERS_REDESIGN_PLAN.md` i `UX_AUDIT_FOLLOWUP_PLAN.md`: ich niekolidujące
  ukończone decyzje i testy pozostają ważne, Settings root IA nie jest otwarte.

Weryfikacja: PASS `scripts/codex_check.ps1 -Mode docs` oraz `git diff --check`.
Ten slice nie zmienia aplikacji, więc kompilacja, testy UI i QA urządzenia nie są
dowodem dla tej dokumentacji i nie są tu deklarowane jako zaliczone.

## 12. Raport wykonania — Slice 1a, 2026-09-06

- [x] Zastąpiono politykę ukrywania etykiet mierzalnym układem: cztery kolumny,
  następnie 2×2, a na końcu pełnej szerokości opisane wiersze. Żaden wariant nie
  skraca, nie elipsuje ani nie ukrywa celu.
- [x] `Skanuj` jest odrębną, opisaną akcją nad prawą częścią paska. Zachowuje
  dotknięcie dla skanera, długie przytrzymanie oraz akcję dostępności dla importu.
- [x] Zachowano istniejące blokady akwizycji, wybór źródła, trasy i stabilny
  footprint paska podczas zaznaczania.

Weryfikacja: PASS `:app:compileDebugKotlin`,
`:app:compileDebugAndroidTestKotlin` oraz wymuszony test
`BottomNavLabelPolicyTest` (7/7). Rafael przeszedł ręczne QA na urządzeniu
2026-09-06; zweryfikowany commit ma tag `device-ok/2026-09-06`.

Znalezione później, oba naprawione na tej samej gałęzi: `4c961f98` usunął
token `bottomNavScanSize`, ale zostawił `LightModePaletteContractTest` z
asercją na nim, więc `:core:ui:compileDebugUnitTestKotlin` był zepsuty od tego
commitu. Ten sam slice zbił liczbę surowych literałów `.dp` do 113 przy suficie
114, a `RawDimensionRatchetTest` czerwieni się także w dół. Bramka Slice'u 1a
kompilowała wyłącznie źródła testowe `:app` i nie uruchamiała testów
pozostałych modułów, dlatego żadna z tych rzeczy nie wyszła przed CI.

## 13. Raport wykonania — Slice 2, 2026-09-06

- [x] `BulkActionBar` mierzy najszersze nierozdzielne słowo każdej etykiety.
  Trzy równe kolumny, gdy się mieszczą (etykieta może się zawinąć), inaczej
  trzy wiersze pełnej szerokości z ikoną obok tekstu. Tryb icon-only zniknął;
  polityka `bulkActionLayoutFor` jest czysta i ma 6 testów.
- [x] Podpis „Działania na zaznaczonych", tonalny kontener Sage ze stanu
  zaznaczenia, akcent błędu tylko na `Usuń`, każda akcja z ikoną, etykietą i
  celem dotyku 48 dp.
- [x] Nagłówek to `Zaznaczono: N` w ośmiu lokalizacjach. Zmiana jest wyłącznie
  zasobowa — `DocumentsTopBar`, `HomeTopBar` i `FolderHubSelectionBar` czytają
  ten sam klucz i nie wymagały zmian.
- [x] Wejście i wyjście z trybu: przenikanie 200 ms z przesunięciem 8 dp na
  obu warstwach powłoki. Przesunięcie jest translacją `graphicsLayer` na
  warstwach, które pozostają zmierzone, więc treść nad slotem nie może
  drgnąć. Ograniczona animacja przełącza natychmiast, bez ruchu.
- [x] Wypełnienie zaznaczonej karty złagodzone do połowy drogi między
  powierzchnią spoczynkową a kontenerem Sage; checkbox i obramowanie bez zmian.
- [x] Warstwa nieaktywna nadal nie przyjmuje dotyku ani fokusu dostępności;
  operacje zbiorcze, potwierdzenie usunięcia i wyjście przez × oraz Back
  nietknięte.

Nie zmieniono: `BeamDocsBottomNavigation` zachowuje politykę etykiet ze
Slice'u 1a. Ekstrakcja z powłoki nie była potrzebna — limit 400 linii dotyczy
plików `*Screen.kt`/`*Route.kt`, a żaden dotknięty `@Composable` nie zbliża się
do 120 linii.

Weryfikacja: PASS `scripts/codex_check.ps1 -Mode kotlin` — testy architektury,
`:app:compileDebugKotlin`, kompilacja wszystkich źródeł testowych łącznie z
`compileDebugAndroidTestKotlin` oraz `testDebugUnitTest`/`test` we wszystkich
modułach. `BulkActionBarLayoutTest` 6/6.

Rafael przeszedł QA na urządzeniu 2026-09-06: PL/DE/EN przy 100%/150%/200%,
wariant wierszy, przenikanie przy włączonej i wyłączonej animacji, brak skoku
listy przy wejściu i wyjściu z zaznaczania oraz czytelność złagodzonego
wypełnienia karty w obu motywach.

Do decyzji Rafaela: `BeamDocs_UI_System.md` mówi, że akcja zbiorcza
przeniesienia ma brzmieć `Przenieś do folderu`, a wysyłany polski zasób to
`Przenieś`. Rozbieżność jest wcześniejsza niż ten slice i nie ruszałem jej,
bo etykiety i tak się teraz zawijają.

## 14. Raport wykonania — Slice 7 (jedna karta dokumentu), 2026-09-06

Zakres: tytuł, linia daty i liczby stron oraz informacja o folderze na wspólnej
karcie dokumentu. Bez zmian sortowania, miniatur, menu karty, zaznaczania i
wartości dat. Implementacja na `codex/design-card`, baza `4f43a18a`.

Wykonano:
- [x] Tytuł na dwie linie z wielokropkiem na końcu przy każdej skali czcionki.
  `MiddleEllipsis` znika — to on ukrywał środek podobnych nazw plików, czyli
  dokładnie tę część, która je odróżnia.
- [x] Linia metadanych jest **mierzona**. Data i liczba stron dzielą jedną linię,
  dopóki się mieszczą; gdy się nie mieszczą, liczba stron schodzi niżej, a data
  zachowuje wszystkie znaki. Wcześniej data dostawała wielokropek, żeby liczba
  stron utrzymała się w rzędzie.
- [x] Ścieżka dużego tekstu (`useLargeTextRows`, od 170%) zawsze układa oba
  elementy pionowo i pozwala dacie się zawinąć, zamiast trzymać jedną linię
  z wielokropkiem.
- [x] Liczba stron jest widocznym tekstem („5 stron") zamiast ikony stosu z
  liczbą i osobnym opisem dla TalkBack. `cd_page_count` straciło jedynego
  konsumenta i zostało usunięte z ośmiu lokalizacji; `clearAndSetSemantics`
  z tego wiersza zniknieło.
- [x] Etykiety daty skrócone: `document_date` → „z dnia %1$s",
  `document_added_date` → „Dodano %1$s", plus siedem pozostałych lokalizacji.
  Klucze bez zmian; obie wartości są używane wyłącznie na karcie. Decyzja
  Rafaela z tej sesji — sam układ nie mieści „Data dokumentu: 5. mar 2026"
  na 320 dp.
- [x] Folder dokumentu przypisanego czyta się jako spokojna informacja: ikona i
  nazwa, bez pojemnika i obwódki. To nie jest filtr ustawiony przez
  użytkownika.
- [x] `isUnfiledAttention` **przeżywa** w całości: próg trzech dni, bursztynowy
  pojemnik i obwódka. To stan dokumentu, nie dekoracja, i nie jest komunikowany
  samym kolorem.

Nie ruszone: `DocumentCardPresentation`, menu karty, miniatura i jej kontrakt
76 dp, markery przypomnienia/podpisu/ulubionych, `DocumentsListStreams.sortedFor`
(sortowanie to slice 8), wartości i format dat.

Reguła jako funkcja czysta: `documentMetaFitsOneLine(measuredWidthPx,
availableWidthPx, allowDateWrap)`. `:feature:document` ma testy JVM, a nie
Compose, więc inaczej „liczba stron ustępuje dacie" byłoby komentarzem, nie
asercją. Dowód czerwieni: podmiana ciała na `true` (stary układ — zawsze jedna
linia) wywraca 3 z 5 nowych przypadków.

Weryfikacja: `codex_check.ps1 -Mode kotlin` i `-Mode ui` — obie zielone.
`git diff --check` czysty. Sufit `MaxRawDimensionLiterals` obniżony do 112
(zniknęło surowe `16.dp` przy ikonie stosu stron).

Po rebase na `main` z 2026-09-07: przed rebase slice mierzył 114 → 113, ale
Slice 1a niezależnie zbił ten sam licznik do 113, więc na scalonej bazie
wychodzi 112. To były dwa niezależne spadki, nie jeden policzony dwa razy.

Kontrola urządzeniowa **wykonana 2026-09-06 na A065**: punkty 15, 16, 17, 19
 i 20 zaliczone, punkt 18 częściowo (bursztynowy stan nieodtwarzalny z danymi na
tym urządzeniu). Przebieg i warianty: §10.

Commit: `8507021c`.

## 15. Raport wykonania — Slice 3 (przeniesienie wspólnej powierzchni PDF), 2026-09-07

Zakres: przeniesienie wspólnej powierzchni Compose do nowego modułu
`:ui:pdf-viewer` i przepięcie obu konsumentów. Bez zmian wizualnych.
Implementacja na `codex/design-slice3-pdf-viewer`, baza `28d77156`.

Wykonano:
- [x] `PdfWorkspaceContent.kt`, `PdfViewerPageContent.kt` i `PdfViewerConstants.kt`
  przeniesione przez `git mv` do
  `ui/pdf-viewer/src/main/java/com/rafaelpaula/beamdocs/pdf/ui/viewer/`.
  Ciało każdej funkcji jest nietknięte — zmienił się wyłącznie nagłówek pakietu,
  widoczność siedmiu deklaracji i martwe importy.
- [x] Nowy pakiet `com.rafaelpaula.beamdocs.pdf.ui.viewer`. Pozostanie przy
  `documents.ui.viewer` rozbiłoby pakiet na dwa moduły, co odrzuca bramka
  `productionPackagesAreNotSplitAcrossModulesBeyondBaseline`.
- [x] `PdfViewerUiState`, `PdfViewerPageScrollRequest` i `PdfViewerPageSlot`
  wycięte z `PdfViewerViewModel.kt` do `PdfViewerUiState.kt` w nowym module.
  To stan wspólnej powierzchni, nie stan ViewModelu — zostawienie go w feature
  oznaczałoby, że moduł UI nie ma własnego kontraktu wejściowego.
- [x] Wąskie API modułu: `PdfWorkspaceContent`, `PdfWorkspaceCallbacks`,
  `PdfWorkspaceConfig`, `PdfWorkspacePageLayout`, `PdfWorkspacePageSizing`,
  `PdfViewerPageIndicator`, `PdfViewerTopBarTraversalIndex` i trzy typy stanu.
  Reszta — `PdfViewerPageItem*`, `PdfViewerErrorContent`, `PdfViewerPlaceholder`,
  `PdfViewerPageError`, `PdfPageBitmap`, `PdfWorkspaceRenderModel` i pozostałe
  stałe — zostaje `internal` albo `private`.
- [x] Oba konsumenty przepięte: `PdfViewerScreen` i `DetailPreviewPanel`,
  plus siedem plików Detail, które czytają `PdfViewerUiState`/`PdfViewerPageSlot`.
- [x] Coil przez katalog wersji (`libs.coil.compose`).
- [x] `:feature:document` dostał `implementation(project(":ui:pdf-viewer"))`;
  `ARCHITECTURE.md` opisuje nowy moduł.

Nie ruszone: `PdfViewerSessionManager`, renderer, cache i typy błędów —
zostają w `:core:storage`. Cykl życia sesji nadal należy do feature
(`PdfViewerSessionCoordinator`, `PdfViewerViewModel`). `ViewerTrace.kt`
(`traceViewerSection`) zostaje w `:feature:document`, bo używa go sześć plików
feature, a żaden z przeniesionych. `DocumentSharedTransition.kt`,
`documentWorkspaceTelemetry` i `PdfViewerRoute` bez zmian.

Jedyna zmiana w kodzie konsumenta wykraczająca poza importy:
`DetailPreviewPanel` wiąże `previewPdfState.viewerError` w lokalną wartość.
`viewerError` jest teraz publiczną właściwością innego modułu, więc Kotlin nie
robi na niej smart castu w miejscu. Zachowanie identyczne.

97 martwych importów usuniętych z dwóch przeniesionych plików — oba niosły
identyczny blok importów po dawnym podziale, razem z `Scaffold`, `TopAppBar`,
`hiltViewModel` i `ShareManager`, których żaden z nich nie używa. Bez tego nowy
moduł potrzebowałby zależności na Hilt i nawigację, których nie używa.

Weryfikacja: `codex_check.ps1 -Mode kotlin` zielone (1113 zadań, testy
jednostkowe wszystkich modułów + kompilacja `androidTest`).
`git diff --cached --check` czysty. Bramki architektury (`:app:test`) przeszły
bez nowego wpisu w baseline split-package.

Kontrola urządzeniowa: **wykonana 2026-09-07 na A065**, zaliczona. Punkt 22
w §10. Detail wygląda i zachowuje się tak jak przed przeniesieniem.

Dwie obserwacje z przebiegu, żadna nie jest regresją tego slice'u:

- Pełnoekranowy `PdfViewerScreen` jest **nieosiągalny z UI**. Trasa
  `pdfViewer/{id}` jest zarejestrowana w `DocumentWorkspaceDestinations.kt`,
  ale `Routes.pdfViewer(id)` nie ma żadnego wywołania w całej bazie kodu.
  Z dwóch konsumentów wspólnej powierzchni na urządzeniu sprawdzalny jest
  tylko Detail.
- Podgląd w orientacji poziomej renderuje stronę jako miniaturę w szerokim
  pustym pasie. Układ odlożony do czasu wdrożenia planu (§6); kontrast
  strony wobec tła zostaje w Slice 3b.

## 16. Raport wykonania — Slice 3b (jeden wygląd wspólnego podglądu), 2026-09-08

Zakres: wygląd wspólnej powierzchni PDF w obu konsumentach. Bez zmian
nawigacji, danych, sesji podglądu, uprawnień i logiki zapisu.
Implementacja na `codex/design-slice3b-pdf-appearance`, baza `b63e7351`.

Wykonano:
- [x] Jeden właściciel wyglądu: `PdfWorkspaceAppearance.kt` w `:ui:pdf-viewer`.
  `PdfWorkspaceMetrics` (odstęp taca–strona, odstęp między stronami, wcięcie
  bitmapy, inset licznika) plus `pdfWorkspaceTrayColor()` i
  `pdfPageSurfaceColor()`. Konsument może je tylko przeczytać.
- [x] Kontrast strony naprawiony. W trybie jasnym taca i strona rozwiązywały
  się do tego samego `#FFFFFF`. Taca to teraz `surfaceRaised` w jasnym i
  `surfaceLow` w ciemnym — w obu motywach jest wpuszczona względem strony,
  bo wyrenderowana strona jest biała niezależnie od motywu.
- [x] `PdfWorkspaceConfig` zawężone do tego, co naprawdę należy do ekranu:
  oś stron, żądania obrotu, modyfikator elementu współdzielonego, zoom i
  nakładka strony. `backgroundColor`, `horizontalContentPadding`,
  `pageContentPadding`, `pageSpacing`, `pageInnerPadding`,
  `pageContentAlignment`, `showLoadingIndicator`, `showEmptyPageSurface`,
  `showThumbnailPlaceholder` oraz `PdfWorkspacePageSizing` usunięte.
  **To jest bramka tej zmiany**: rozjazd nie może wrócić, bo nie ma już
  parametru, którym dałoby się nadpisać kolor albo odstęp.
- [x] Jeden licznik stron. `DetailPageIndicator` był kopią
  `PdfViewerPageIndicator` — usunięty; komponent nosi własny inset, więc host
  decyduje tylko o widoczności i wygaszaniu razem z resztą swojego chrome'u.
- [x] Jeden komunikat błędu z ponowieniem — obramowana karta dla błędu sesji
  i błędu strony. Detail przestał przechwytywać błąd pierwszej strony ponad
  powierzchnią, więc ten przypadek dostaje wreszcie przycisk „Spróbuj
  ponownie". Mapowanie `PdfViewerSessionError`/`PdfViewerPageRenderError` na
  napisy przeniesione do modułu.
- [x] Jedno zachowanie ładowania: miniatura jest własnym sygnałem postępu
  (kręciołek na obrazku strony nie mówi nic ponad to, co mówi obrazek), a
  stronę bez niczego do pokazania reprezentuje ikona i kręciołek. W Detail
  strony inne niż pierwsza pokazywały wcześniej pustą przezroczystą dziurę.
- [x] Mniej pasm tła: ramka podglądu w Detail nie rysuje już własnej
  `Surface`. Tacę maluje wspólna powierzchnia, więc ramka powtarzała ten sam
  kolor; Detail wnosi promień narożnika i wygaszanie licznika.
- [x] Szkielet otwierania (`DetailOpeningContent`) czyta ten sam kontrakt.
  Był trzecią kopią wyglądu podglądu, więc realna powierzchnia pojawiała się
  jako skok koloru i rozmiaru strony.
- [x] Szerokość renderu podąża za osią stron. Pełnoekranowy widok liczył
  szerokość „fit-height", układając strony przez `fillMaxWidth` — renderował
  każdą stronę w szerokości, której układ nigdy nie używa.

Weryfikacja:
- PASS: `scripts/codex_check.ps1 -Mode kotlin` (1119 zadań, testy jednostkowe
  wszystkich modułów + kompilacja `androidTest`).
- PASS: `git diff --check`.
- Nowa bramka: `PdfWorkspaceTargetWidthTest` w `:ui:pdf-viewer` przypina
  mapowanie oś → szerokość renderu. Sprawdzona jako czerwona bez poprawki
  (`a vertical page renders at the tray width` — 4 testy, 1 czerwony).
- Sufit surowych literałów `.dp` obniżony 112 → 106.

Świadomie poza zakresem:
- Układ podglądu w orientacji poziomej — odłożony przez Rafaela 2026-09-07,
  §6. Ten slice naprawia tylko część, która do niego należała: kontrast
  strony wobec tacy.
- Pełnoekranowy `PdfViewerScreen` nadal nie ma wywołania `Routes.pdfViewer(id)`,
  więc na urządzeniu sprawdzalny jest wyłącznie Detail. Bez zmian.

Kontrola urządzeniowa: **otwarta**, punkt 23 w §10.

Commit: `0acff35c`.

## 17. Raport wykonania — Slice 4a (źródła i bezpieczna sesja), 2026-09-08

Zakres: warstwa danych odpowiadająca o dostępność źródła, publiczna bramka
sesji PDF, właściciel sesji podglądu w ekranie sesji i koordynacja
finalizacji. `PostScanReviewRoute` celowo nietknięty — to Slice 4b.
Implementacja na `codex/design-slice4a-session-sources`, baza `4d49910f`.

Wykonano:
- [x] **Warstwa danych odpowiada, czy podgląd przeżyje promocję.**
  `PendingScanArtifactAccess.stagedPreviewSource(stored)` zwraca
  `StagedPreviewSource.Stable` / `Consumable` / `Unavailable`. Rozstrzyga to
  ten sam predykat, na którym rozgałęzia się `promoteToDocumentPdf`
  (`materializedStagedRef`), więc oba nie mogą się rozjechać. Mapper sesji
  rozwiązuje lokator **raz** i z tego wyniku bierze też `stagedPdfPath`.
- [x] `PdfViewerSessionGateway` publiczna, z wiązaniem Hilt w
  `SecureStorageModule`. Dzięki temu właściciel sesji jest testowalny na
  ręcznie napisanym fake'u, bez nowego modułu kontraktowego.
- [x] **`StagedPdfPreviewSessionOwner`** zastąpił `StagedPdfPreviewLoader`
  w konstruktorze ViewModelu: otwiera sesję, renderuje strony na żądanie,
  anuluje i zamyka idempotentnie. `release()` **dołącza** anulowany render
  przed zamknięciem deskryptora — `PdfRenderer.Page.render` nie ma w środku
  punktu zawieszenia, więc samo anulowanie zamknęłoby plik pod trwającym
  renderem.
- [x] **Jeden szew dla kolejności, trzy osobne strażniki.**
  `PostScanSessionFinalization.enqueue(sessionId, trigger, release)` jest
  jedynym wywołaniem schedulera; kolejność to zwolnij źródło → zapis statusu →
  `enqueue`. Strażniki zostały rozdzielone celowo: pierwszy wejściowy nigdy nie
  blokuje ponowienia użytkownika.
- [x] **Reguła podglądu jako czysta funkcja** — `stagedPreviewPlan(status,
  source, hasSettledPage)`. Sesja trzymana otwarta tylko tam, gdzie nic nie
  konsumuje pliku; w trakcie finalizacji jeden krótki render pierwszej strony
  ze źródła stabilnego, a przy źródle konsumowalnym **żadnego odczytu** —
  spokojne ładowanie do `FINALIZED`.
- [x] Ekran sesji renderuje przez `PdfWorkspaceContent`. `SessionPreviewCard`
  z 113 linii własnego wyglądu (własna taca `surfaceVariant`, własna pigułka
  strony) zeszła do wywołania wspólnej powierzchni.
- [x] Szerokość renderu ograniczona do `POST_SCAN_PREVIEW_RENDER_WIDTH`
  (720 px). Wspólny komponent może poprosić o mniej, nigdy o więcej.
- [x] Odrzucenie sesji zwalnia podgląd, zanim skasuje plik.

Rozmiary po zmianie: ViewModel 310 linii i **6 zależności** (plan zakładał
utrzymanie ośmiu; ekstrakcja koordynatora finalizacji zdjęła trzy).

Poprawki po recenzji Rafaela (2026-09-08, przed merge):
- [x] **Drenaż obejmuje każdy rozpoczęty render, nie tylko najnowszy.** Kolejny
  render anulował poprzedni i nadpisywał jedno pole `renderJob`, a poprzedni
  mógł nadal być w środku nieprzerywalnego ciała. `release()` dołączał wtedy
  wyłącznie najnowsze zadanie — a ono czeka na mutex sesji, więc kończy się
  natychmiast po anulowaniu — i zamykał deskryptor pod trwającym renderem.
- [x] **`close()` i zmiana źródła przechodzą przez ten sam drenaż.** Obie
  ścieżki anulowały i zamykały od razu, czyli robiły dokładnie to, przed czym
  miał chronić `join()`. Wyjście z ekranu nie może czekać, więc sprzątanie ma
  własny scope, powołany wyłącznie do tego i kończony razem z nim — zamiast
  biegać po scope'ie, który właśnie jest anulowany.
- [x] **Ponowienie po jednorazowym renderze faktycznie coś robi.** Jednorazowy
  odczyt zamyka własny deskryptor, a `retryPage()` renderuje tylko na otwartej
  sesji; do tego strona z błędem liczyła się jako gotowa odpowiedź, więc
  ścieżka automatyczna też nie pytała ponownie. Retry wraca teraz do reguły
  dostępności: otwiera sesję tylko wtedy, gdy źródło wolno czytać, a gdy nie
  wolno — mówi to wprost.

Weryfikacja:
- PASS: `scripts/codex_check.ps1 -Mode kotlin` (testy jednostkowe wszystkich
  modułów + kompilacja `androidTest`), exit 0 — po poprawkach z recenzji.
- PASS: `git diff --check`.
- Testy trzypoziomowe, bez Mockito i bez realnych opóźnień:
  `RegistryPendingScanArtifactAccessTest` (4 nowe przypadki),
  `StagedPdfPreviewSessionOwnerTest` (14), `PostScanReviewSessionViewModelTest`
  (11 nowych; moduł 119 testów, 0 czerwonych). Fake sesji serializuje rendery
  za mutexem i ma nieprzerywalne ciało — obie połowy są potrzebne, bo to mutex
  jest miejscem, w którym wypchnięty render umiera od razu po anulowaniu.
- Sprawdzone jako czerwone bez poprawki, każde osobno: `a ref that still
  resolves to a legacy value is consumable, not stable` (predykat podmieniony
  na naiwne „to ref"), `release closes only after the in-flight render has
  finished` (bez `join()`), `release waits for a superseded render, not just
  the newest one` (drenaż tylko najnowszego zadania), `close waits for the
  in-flight render before closing` (zamknięcie bez drenażu) oraz oba testy
  ponowienia (retry delegujący na ślepo).

Odstępstwo od planu, świadome:
- Tabela w §4a przewidywała trzymaną sesję nad **każdym** źródłem w stanie
  `READY_FOR_REVIEW`. Implementacja otwiera trzymaną sesję wyłącznie nad
  źródłem **stabilnym**. Powód jest w samym planie: finalizacja jest
  kolejkowana natychmiast po wejściu, więc przy źródle konsumowalnym
  „`READY_FOR_REVIEW` = wolno czytać" i „nie czytaj, gdy finalizacja trwa"
  wykluczają się. Praktycznie nic to nie kosztuje: sesja z lokatorem legacy
  może istnieć tylko w bazie sprzed slice'u artefaktów, a BeamDocs nigdy nie
  trafił na inne urządzenie (`versionCode 1`), więc ta gałąź jest wyłącznie
  obronna.

Świadomie poza zakresem:
- `PostScanReviewRoute` i `PostScanPreviewViewModel` bez zmian — nadal na
  `StagedPdfPreviewLoader`. Slice 4b je migruje i dopiero wtedy adapter
  znika.
- Indeks strony przetrwa zmianę źródła wewnątrz sesji; przeniesienie go przez
  przekazanie do `PostScanReviewRoute` to Slice 4b.
- QA urządzeniowe: punkty 24–29 w §10, nieodebrane.

## 18. Raport wykonania — Slice 4b (pełny podgląd PostScan), 2026-09-08

Zakres: gotowy przegląd na wspólnym właścicielu sesji, pętla renderu poza
Compose, przeniesienie indeksu strony przez przekazanie, usunięcie starego
adaptera. Zakres rozszerzony przez Rafaela o kurtynę przekazania. Implementacja
na `codex/design-slice4b-full-postscan-preview`, baza `fc641f01`, commit
`2ff4c0f2`.

Wykonano:
- [x] **`PostScanReviewRoute` renderuje przez właściciela sesji.**
  `PostScanPreviewViewModel` trzyma sesję zamiast zwracać jeden bitmap;
  wszystkie strony zapisanego dokumentu są przekartkowywalne, z zoomem
  i ponowieniem wspólnej powierzchni.
- [x] **Pętla renderu zniknęła z Compose.** Bitmapa, flaga ładowania, licznik
  prób i backoff były stanem `remember` w `rememberPostScanReviewPreview`.
  Semantyka F11 bez zmian: trzy próby, 150 ms i 400 ms — teraz w ViewModelu,
  jako pętla po cyklu życia, a nie po rekompozycjach. W composable zostało
  wyłącznie: który dokument otworzyć, gdzie, i kiedy zgłosić gotowość.
- [x] **`StagedPdfPreviewSessionOwner` → `PostScanPreviewSessionOwner`.** Ta sama
  klasa obsługuje plik staged przed finalizacją i zapisany dokument po niej —
  różnią się tylko ścieżką. `ReadablePdfPurpose.POST_SCAN_PREVIEW` i bramka są
  te same, których stara ścieżka przeglądu już używała — to nie jest nowa
  granica prywatności.
- [x] **`SessionPreviewCard` → `PostScanPreviewSurface`**, z wysokością
  wybieraną przez hosta i wspólnym licznikiem stron (`PdfViewerPageIndicator`,
  ten sam róg co w Detail). Rysują go oba ekrany PostScan i kurtyna, więc nie
  mogą się znowu rozjechać. Ekran sesji dostał przy okazji licznik stron,
  którego dotąd nie miał.
- [x] **Kurtyna na snapshocie.** `PostScanHandoffPreview(bitmap, pageIndex,
  pageCount)` zastąpił parę `(bitmap, pageCount)` i `ReviewHandoffPreview`
  w `:app` — jeden typ zamiast dwóch o tym samym znaczeniu.
  `firstRenderedBitmap()` (twarde `slots[0]`) zastąpił `handoffPageIndex()`:
  strona widoczna, i tylko gdy się wyrenderowała. Bez podstawiania strony 1.
- [x] **Snapshot aktualizuje się przy każdej zmianie strony**, która się
  ustabilizuje. Jednorazowy `handoffPreviewReported` był poprawny dla podglądu
  jednostronicowego i zamrażał stronę, z której użytkownik już zszedł.
  W `:app` znikł warunek „pierwszy wygrywa" — wygrywa najnowszy.
- [x] **`PostScanReviewRoute(initialPreviewPage)`** dostaje indeks z tego samego
  snapshotu, przycięty do liczby stron zapisanego dokumentu
  (`postScanInitialPreviewPage`). Trasa samodzielna startuje od zera.
- [x] **Poziomy pager czyta stroną początkową ze stanu**
  (`rememberPagerState(initialPage = uiState.visiblePage)`). Start od zera
  i doskrolowanie pokazałoby stronę 1 przez klatkę — dokładnie ten skok, przed
  którym kurtyna ma chronić.
- [x] **Usunięte:** `StagedPdfPreviewLoader` (interfejs, implementacja, moduł
  Hilt, typy wyniku), `PreviewBox`, `PostScanPreviewPageIndicatorTest`. Nic ich
  nie wołało.

Rozmiary po zmianie: `PostScanPreviewViewModel` 132 linie i **1** zależność;
`PostScanReviewSessionRoute` 384 linie (limit 400).

Weryfikacja:
- PASS: `scripts/codex_check.ps1 -Mode kotlin`, exit 0 — testy jednostkowe
  wszystkich modułów plus kompilacja `androidTest`. Uruchomione dwa razy:
  po implementacji i po usunięciu martwych importów.
- PASS: `git diff --check`.
- `PostScanHandoffPreviewTest` (7 przypadków) — wybór strony, przycięcie
  i brak podstawiania strony 1. `PostScanPreviewViewModelTest` przepisany
  (5 przypadków) — co jest otwierane, na której stronie i ile razy.
  Moduł: 128 testów, 0 czerwonych.

Czego te testy **nie** dowodzą, wprost: `Bitmap` jest na JVM klasą-zaślepką
i nie da się jej ani utworzyć, ani zamockować, więc `PdfViewerPageSlot.Ready`
nie powstaje w żadnym teście jednostkowym. Testy pokazują, że snapshot pyta
o stronę **widoczną** (ustabilizowana strona 0 przy widocznej 2 nie wystarcza)
oraz że stan kurtyny i start pagera biorą podany indeks. Samo „Ready strony N
daje bitmapę strony N" to jedno rzutowanie typu, które na JVM zostaje
niesprawdzone — zamyka to punkt 32 QA urządzeniowego, nie test.

Poprawka po recenzji Rafaela (2026-09-08, przed merge):
- [x] **P1: przekazany indeks nie sterował pagerem po asynchronicznym otwarciu.**
  Ustawienie `visiblePage` nie rusza pagera, który już się złożył: czyta stronę
  początkową raz, a potem raportuje własną stronę przez `onVisiblePageChanged` —
  więc przekazana strona nie była tylko ignorowana, była **nadpisywana**
  jedynką, razem z renderem strony 1. Mechanizm już istniał
  (`pageScrollRequest`) i `PdfViewerSessionCoordinator` używa go poprawnie;
  właściciel sesji PostScan go nie wystawiał. Teraz wystawia dwa razy: przy
  `startAttempt` (liczba stron jest tam już znana, więc pager jest żywy jeszcze
  przed otwarciem pliku) i po otwarciu, gdzie strona zostaje przycięta do
  liczby stron **pliku**, nie wiersza. `initialPage` w pagerze zostaje, ale
  wyłącznie dla kurtyny — stanu znanego przed pierwszą kompozycją.
- Dowód: `opening at a page asks the surface to scroll there, while opening and
  once open` i `a page beyond the file is requested at the file's last page` —
  sprawdzone jako czerwone bez poprawki (path-scoped `git stash` na samym
  właścicielu, 2 z 16 czerwone), zielone z nią.
- Luka, którą to pokazało, jest zamknięta osobno: `:ui:pdf-viewer` dostał
  pierwszy zestaw testów instrumentalnych
  (`PdfWorkspacePageRequestInstrumentedTest`, 3 przypadki). Test na stanie hosta
  tego nie złapie — stan jest poprawny w obu światach, różni się dopiero
  zachowanie pagera. Testy są kompilowane przez bramkę, uruchamiane na
  urządzeniu.

Ryzyka i kontynuacja:
- QA urządzeniowe: punkty 30–36 w §10, nieodebrane. Punkt 32 jest teraz
  dodatkowo pokryty testem instrumentalnym, ale nadal wymaga przebiegu. Dołączają do długu
  z Foldery, Slice 1, 5, 3, 3b i 4a.
- Nieudany render w gotowym przeglądzie powoduje ponowne otwarcie pliku (tak
  jak wcześniej cały jednorazowy odczyt). Jeśli ponowne otwarcie też się nie
  uda, powierzchnia pokazuje błąd otwarcia zamiast błędu renderu — dla
  użytkownika to ten sam komunikat i ten sam przycisk.
- Wysokość podglądu na ekranie sesji została stała
  (`BeamUi.Preview.postScanHeight`); reguła „podgląd bierze miejsce, które
  zostaje" dotyczy gotowego przeglądu i tam działa bez zmian.

## 19. Raport wykonania — jeden właściciel ramki podglądu, 2026-09-09

Zgłoszenie Rafaela po 4b: PostScan i Detail nadal różnią się wizualnie mimo
wspólnego `PdfWorkspaceContent`. Potwierdzone w kodzie. Commit `b674a1bc` na
`codex/design-slice4b-full-postscan-preview`.

Co się rozjechało i dlaczego:
- **Ramka nigdy nie należała do komponentu.** Promień tacy stawiał host — Detail
  `BeamRadius.xl` (20 dp), PostScan `BeamRadius.lg` (16 dp). Licznik stron
  stawiał host, w dwóch kopiach (drugą dodałem w 4b, przenosząc placement
  z Detail zamiast przenieść go do modułu). Margines poziomy miał trzy wartości:
  20 dp w Detail, 16 dp adaptacyjne w przeglądzie, 24 dp na sztywno w ekranie
  sesji.
- **Wysokość tacy liczył każdy host własną, niezwiązaną regułą** — Detail brał
  wszystko, co zostało w kolumnie (`weight(1f)`), PostScan 70 % wysokości treści
  — a powierzchnia malowała tacę na całości, także tam, gdzie żadna strona
  nie sięga.
- **Szkielet otwierania był trzecią kopią ramki** (`DetailOpeningContent`
  powtarzał `BeamRadius.xl`, wstawki i kartę strony).

Wykonano:
- [x] `PdfWorkspaceMetrics.trayCornerRadius` — jedna wartość, koncentryczna
  z kartą strony (`BeamRadius.md` + `pageContentPadding`). Clip robi
  `PdfWorkspaceContent`; hosty nie mają już czym się różnić.
- [x] Licznik stron rysuje moduł; host przekazuje wyłącznie `chromeAlpha`.
- [x] `pdfWorkspaceTrayHeight(availableWidth, availableHeight, pageLayout)` —
  czysta funkcja: **host decyduje o miejscu, moduł o tym, ile z niego bierze
  taca w kształcie strony.** `PdfWorkspaceTrayBox` ją stosuje i środkuje tacę
  w budżecie.
- [x] Kurczy się **sama**, nie prosi rodzica. `heightIn(max=)` przegrywa
  z `weight(1f)` (domyślnie `fill = true`) i z `fillMaxSize` — testy
  instrumentalne stawiają tacę pod obydwoma tymi rodzicami.
- [x] PostScan przewija, więc tam budżet jest sufitem i wiersz zawija się do
  tacy; kolumna Detail jest sztywna, więc tam taca środkuje się w miejscu, a dok
  OCR i szyna akcji nie ruszają się — zgodnie z wyborem Rafaela.
- [x] Chrome przypięte do tacy w Detail (afordancja podpisu, podpowiedź ostatniej
  strony) przeniosło się do wnętrza `PdfWorkspaceTrayBox`. Zostawione przy
  budżecie unosiłoby się nad zwolnionym tłem.
- [x] Szkielet otwierania bierze promień i regułę wysokości z modułu.
- [x] Ekran sesji stracił własne 24 dp na rzecz metryki adaptacyjnej przeglądu.
- [x] `DetailPreviewPanelMinHeight` (284 dp) usunięty: podłoga, która może
  przekroczyć budżet, to dokładnie mechanizm przycinania przy 200 % czcionki.
  Ratchet `.dp` zszedł 106 → 105.

Czego **nie** twierdzę: że kartka ma ten sam rozmiar na obu ekranach. Kolumny
mają różne szerokości i różne budżety, więc skala nadal się różni — test
`a narrower column gives a shorter tray` przypina, że tak ma być. Wspólna jest
reguła, nie liczba.

Weryfikacja:
- PASS: `scripts/codex_check.ps1 -Mode kotlin`, exit 0.
- PASS: `git diff --check`.
- `PdfWorkspaceTrayHeightTest` (8 przypadków, JVM) — reguła wysokości.
- `PdfWorkspaceTrayGeometryInstrumentedTest` (3) — zmierzona geometria pod
  `fillMaxSize` i pod `weight(1f)`.
- **Efekt wizualny: niezweryfikowany.** Brak urządzenia w tej sesji, brak
  screenów, testy instrumentalne nieuruchomione. Kompilacja i testy JVM nie są
  dowodem spójności wizualnej.

Otwarte:
- Margines Detail 20 dp vs 16 dp adaptacyjne w PostScan — to decyzja o kolumnie
  całego Detail, nie o podglądzie; celowo nietknięta, do osobnego rozstrzygnięcia.
- QA urządzeniowe 4b (§10, punkty 30–36) obejmuje teraz także tę zmianę: ten sam
  PDF, także nie-A4, przy 100 % i 200 %.
- Pole nazwy w kurtynie przekazania wpisuje `post_scan_review_short_title`
  (`PostScanReviewHandoffSurface.kt:128`). Łańcuch nazw dokumentu —
  `resolveFileName` → `session.displayName` → `document.fileName` →
  `document.displayName` — nie ma żadnej ścieżki, którą zasób łańcuchowy mógłby
  trafić do nazwy dokumentu; skan dostaje wzorzec daty, import nazwę pliku
  źródłowego. Etykieta UI w polu nazwy jest defektem niezależnie od tego, co
  zostało sfotografowane. Reguły nazywania nietknięte.

## 20. Poprawka dostarczania renderu PostScan — 2026-09-09

Przyczyna pustego podglądu z Slice 4b: każde żądanie strony anulowało wszystkie
wcześniejsze rendery. Wynik mógł zniknąć przy powrocie z dispatchera renderera,
po jego logu `status=ready`, lecz przed zapisem slotu. `NonCancellable` obejmujący
sam zapis był za późno. Do odtworzenia wystarcza jeden właściciel i jedno otwarcie;
pochodzenie trzech otwarć z historycznego śladu nie zostało rozstrzygnięte.

Właściciel trzyma teraz jedno zadanie na stronę, deduplikuje trwające żądania
i nie anuluje renderu widocznej strony z powodu sąsiedniej. Gotowy slot jest
ponownie używany. Zmiana źródła i zamknięcie nadal unieważniają generację oraz
anulują i dołączają wszystkie zadania przed zamknięciem pliku.

Weryfikacja: dwa nowe testy `PostScanPreviewRenderDeliveryTest` były czerwone
przed poprawką i zielone po niej; cały moduł PostScan i pełna bramka
`codex_check.ps1 -Mode kotlin` przeszły (exit 0). Kontrolowany eksperyment
z osobnymi wątkami i atrapą bitmapy zmienił wynik z `{0=Loading, 1=Ready}`
na `{0=Ready, 1=Ready}`. Niezależny przegląd nie zgłosił istotnych uwag.

QA prawdziwego importu oraz wizualna pozostają otwarte. PR #53 nie mergować
przed potwierdzeniem powtarzanych importów na urządzeniu; bezpiecznik 3 s zostaje.

**Potwierdzenie urządzeniowe 2026-09-09:** Rafael zainstalował APK z poprawką
na A065 i po powtórzonym imporcie tego samego PDF-a z przekartkowaniem stron
potwierdził działanie podglądu. Commit `a6a496b5` nosi tag `device-ok/2026-09-09`.
Otwarte pozostają punkty 30-36 z §10 (ten sam PDF A4 i nie-A4, tryb jasny
i ciemny, PL/DE, 100/150/200%, przekazanie indeksu strony, błąd renderu) oraz
wizualne porównanie PostScan z Detail. PR #53 czeka na polecenie Rafaela.
## 21. Raport wykonania — Slice 6 (porządki w Detail), 2026-09-10

Zakres uzgodniony z Rafaelem: etykiety docka, marker podpisanej kopii, usunięcie
martwego `DetailHeader.kt`. Margines podglądu (Detail 20 dp vs PostScan 16 dp)
świadomie poza zakresem — patrz „Poza zakresem" niżej.

### Stan zastany

Dwa punkty listy Slice 6 były już spełnione wcześniejszymi slice'ami i nie
wymagały zmian:

- dolny dock niesie „Udostępnij / Podpisz / Przypomnij / Więcej";
- górne overflow i dolne „Więcej" otwierają jeden arkusz
  (`overlays.showOverflowSheet` → `DetailOverflowSheetContent`); reguły menu nie
  są zduplikowane, żadna akcja nie zniknęła.

### 6a — dock przelewa się zamiast gubić etykiety

`shouldShowDetailDockLabels` chowało wszystkie cztery etykiety, gdy jedna nie
mieściła się w rzędzie, oraz bezwarunkowo przy skali czcionki ≥ 200%. Teraz
etykiety są mierzone i przy braku miejsca dock przechodzi w dwa rzędy po dwie
akcje; etykieta może się zawinąć do dwóch linii. Ikona bez nazwy nie jest już
żadnym stanem docka.

Reguła dopasowania istniała już w powłoce nawigacji, więc została przeniesiona
do `:core:ui` jako `beamLabelledBarLayoutFor` (`BeamLabelledBarLayout`:
`SingleRow` / `TwoRows` / `RowPerItem`) i czytają ją oba paski. Nawigacja
zachowuje dotychczasowe zachowanie; dock dokłada próg dotyku 48 dp, którego
nawigacja nie używa.

Wysokość szyny zależy teraz od jej układu, więc wszystko, co rezerwuje dolny
pas — pasek akcji podpisywania, snackbar, szkielet otwierania — bierze wartość
z `rememberDetailBottomChrome()`, a nie z samej skali czcionki. Wysokość
jednego rzędu jest identyczna jak dotąd (70/88 dp), więc przy 100% nic się nie
przesuwa. Chrom szyny był zduplikowany między żywym dockiem a szkieletem
otwierania — teraz to jeden komponent (`DetailRailShell`).

### 6b — widoczna podpisana kopia

Detail wyłącza „Podpisz" dla podpisanej kopii (ponowny podpis nakładałby drugi
podpis na dokument, który już go niesie), ale nic tego nie tłumaczyło: kontrolka
była martwa, a sam fakt bycia podpisaną kopią nie pojawiał się na ekranie —
tylko na karcie listy. Tytuł niesie teraz marker podpisu (ikona + opis
`signed_status`), a wyłączona akcja podaje powód przez nowy klucz
`cd_sign_document_already_signed` (8 lokalizacji).

### 6c — usunięty martwy nagłówek

`DetailHeader.kt` nie miał wywołań; trzymała go wyłącznie lista plików w
`ColorMigrationGuardTest`, czyli bramka pilnowała martwego kodu. Plik usunięty,
bramka przepięta na plik, który faktycznie rysuje marker podpisu. Ratchet
surowych `.dp` zszedł 105 → 99.

### Pliki

- `core/ui/.../layout/LabelledBarLayout.kt` (nowy) + test w `:core:ui`.
- `app/.../navigation/BottomNavLabelPolicy.kt` i jego test — usunięte,
  `AppShellComponents.kt` przepięty na wspólną regułę.
- `feature/document/.../detail/components/DetailChromeMetrics.kt`,
  `DetailActionRail.kt`, `DetailRailShell.kt` (nowy), `DetailComponentContracts.kt`,
  `DetailOpeningContent.kt`, `DetailHeader.kt` (usunięty).
- `feature/document/.../detail/DocumentDetailScreen.kt`,
  `DocumentDetailScreenParts.kt`, `content/DocumentDetailSuccessContent.kt`.
- Testy: `DetailChromeMetricsTest` (przepisany), `LabelledBarLayoutTest`,
  `DetailDockLabelsInstrumentedTest`, `SignedCopyMarkerInstrumentedTest`.
- `core/ui/src/main/res/values*/strings.xml` — jeden nowy klucz w 8 lokalizacjach.
- Bramki: `ColorMigrationGuardTest`, `RawDimensionRatchetTest`.

### Weryfikacja

- Pełna `scripts/codex_check.ps1 -Mode kotlin` PASS (exit 0) po 6a oraz po
  6b + 6c: architektura, kompilacja aplikacji, wszystkie źródła testów łącznie
  z `androidTest`, testy jednostkowe wszystkich modułów.
- `:feature:document:compileDebugAndroidTestKotlin` PASS.
- `git diff --check` czysty.
- Testy instrumentalne nie były uruchomione na urządzeniu — QA urządzeniowe
  poniżej jest otwarte.

### Poza zakresem

- Margines podglądu: Detail używa `BeamUi.space20`, PostScan adaptacyjnego
  `screenPaddingHorizontal` (16 dp na telefonie). Wg §1 normą treści telefonu
  jest 20 dp, więc odstaje PostScan, a zmiana dotknęłaby także Home i Folderów.
  Decyzja Rafaela: zgłosić osobno, nie ruszać w Slice 6.
- „Ujednolicenie obramowania wejścia w tekst OCR": w kodzie jest jedno wejście
  (chip w `DetailCollapsedOcrDock`) i używa tokenów Beam. Bez drugiego wariantu
  nie ma czego ujednolicać; punkt zamknięty jako nieaktualny.

### QA urządzeniowe — zdane 2026-09-10

37. PL i DE, 100/150/200%, jasny i ciemny: cztery etykiety docka są widoczne
    zawsze; przy braku miejsca dock ma dwa rzędy po dwie akcje, a podgląd
    traci dokładnie tę wysokość — nic nie jest przycięte ani zasłonięte.
38. Tryb podpisywania i snackbar „zapisano podpisaną kopię" przy dwurzędowym
    docku: pasek podpisywania i snackbar nadal rezerwują pełną wysokość szyny.
39. Podpisana kopia: marker przy tytule widoczny, „Podpisz" wyłączone,
    TalkBack czyta powód; zwykły dokument nie ma markera.
40. Ekran otwierania dokumentu: szkielet docka ma ten sam kształt i wysokość co
    dock, który po nim wchodzi — bez przeskoku.

Rafael sprawdził punkty 37–40 na A065 i zgłosił: „testy qa zdane". Automatyczne
testy instrumentalne tej gałęzi (`DetailDockLabelsInstrumentedTest`,
`SignedCopyMarkerInstrumentedTest`) przeszły na tym samym urządzeniu 7/7.

## 22. Raport wykonania — Slice 8 (sortowanie i brak daty dokumentu), 2026-09-10

Zakres zatwierdzony przez Rafaela: reguła sortowania wg daty dokumentu, nagłówek
grupy bez daty, jednoznaczne etykiety sortowania, nagłówek Start i jedno
mapowanie etykiet. Implementacja na `codex/design-slice8-date-sorting`, baza
`5d63cf17`.

### Wykonano

- [x] `sortedFor` dla `DOCUMENT_DATE_*`: dokumenty z datą w wybranym kierunku,
  brakująca lub niepoprawna data (`invalid`, `2026-02-30`) na końcu **w obu**
  kierunkach. W grupie bez daty i przy równej dacie: data dodania malejąco,
  potem id rosnąco. Wcześniej brak daty podstawiał `createdAt`, więc dokument
  bez daty mieszał się z datowanymi według daty dodania. Każda data jest
  parsowana raz, nie w komparatorze.
- [x] Nagłówek „Bez daty dokumentu" na liście. Pozycję liczy
  `undatedGroupStartIndex`, obok `sortedFor`, na liście **po** filtrach — więc
  nagłówek stoi nad grupą, którą nazywa. Predykat jest ten sam co w sortowaniu:
  `formattedDocumentDate` jest `null` dokładnie wtedy, gdy
  `DocumentDate.parseEpochMillis` odrzuca datę. Gdy nic nie ma daty, nagłówek
  stoi nad pierwszą kartą.
- [x] Nagłówek pojawia się na wszystkich trzech powierzchniach, które czytają
  to sortowanie — lista dokumentów/folderu, Ulubione i wyniki wyszukiwania na
  Start — bo `sortOrder` jest wspólny dla ViewModelu. Dotarł tam przez
  `DocumentsFilterBinding`, który wszystkie trzy już przekazują; żadna
  sygnatura na limicie 8 parametrów nie urosła.
- [x] Karty listy wydzielone do `LazyListScope.documentCards`, ciało przeniesione
  bez zmian, żeby `DocumentsList` nie przekroczył 120 linii po podziale na grupy.
- [x] Nagłówek to istniejący `BeamSubsectionHeader` (ten sam co grupy Folderów
  i Przypomnień) z `heading()` dla TalkBack.
- [x] Etykiety: `sort_date_desc`/`sort_date_asc` → „Data dodania: od
  najnowszych / od najstarszych", `recent_documents` → „Ostatnio dodane",
  nowy klucz `sort_group_without_document_date`. Osiem lokalizacji, istniejące
  klucze bez zmian.
- [x] `SortDialog` czyta `SortOrder.labelRes()`. Mapowanie etykiet było
  skopiowane w dwóch miejscach (`SortOrderUi.kt` i `SortOption`).
- [x] `BeamDocs_Project_Memory.md`: `supersedes` dla „Start bez nagłówka
  `Ostatnie dokumenty`" — `RecentDocumentsSection` i tak rysował nagłówek, więc
  zapis był nieaktualny — oraz reguła sortowania z właścicielem.

Nie ruszone: `FolderHubSort`, kolejność Start (`getRecentDocuments`), wartości
i format dat, brak grupowania miesiącami.

### Weryfikacja

- Dowód czerwieni: nowe przypadki uruchomione na starym `sortedFor` — 4 z 5
  czerwone. Piąty („niepoprawna data liczy się jako brak") przechodził też na
  starym kodzie, bo testowe `createdAt` są małe i stary klucz i tak spadał na
  koniec; pozostałe cztery pokrywają ten sam predykat.
- PASS: `DocumentsListSortingTest` 9/9 (sortowanie w obu kierunkach, brak
  i niepoprawna data, remisy, pozycja nagłówka dla każdego `SortOrder`),
  `StringResourceContractTest` 6/6, `:feature:document:compileDebugAndroidTestKotlin`.
- PASS: `scripts/codex_check.ps1 -Mode kotlin` (architektura i limity rozmiaru,
  kompilacja wszystkich źródeł testów łącznie z `androidTest`, testy jednostkowe
  wszystkich modułów, ratchet `.dp` bez zmiany) oraz `-Mode ui` (Android lint),
  oba exit 0.
- PASS: `git diff --check`.
- Testy instrumentalne nie były uruchamiane; wygląd nagłówka niesprawdzony na
  urządzeniu.

### Poprawka po recenzji Rafaela (2026-09-10, przed zamknięciem)

- [x] **P2: nagłówek mógł objąć dokumenty z datą w widoku „Ostatnie".**
  `applyQuickFilter(QuickFilter.Recent)` sortuje ponownie według daty dodania
  **po** `sortedFor`, a `undatedGroupStartIndex` zakładał, że od pierwszego
  dokumentu bez daty wszystkie dalsze też jej nie mają. Najnowszy dokument bez
  daty i starszy z datą dostawały wspólny nagłówek „Bez daty dokumentu".
- Nagłówek wynika teraz z kolejności, którą widać: indeks jest zwracany tylko
  wtedy, gdy wszystkie pokazane dokumenty bez daty tworzą jeden blok na końcu
  listy. Kolejność „Ostatnie" (10 najnowszych, od najnowszych) celowo bez
  zmian — to osobna reguła; kopiowanie wiedzy o niej do listy dałoby drugiego
  właściciela tej samej polityki. Warunek chroni też przed każdym przyszłym
  przestawieniem kolejności po sortowaniu.
- Inne miejsca, które mogłyby przestawić kolejność, sprawdzone: pozostałe
  szybkie filtry i wyszukiwanie tylko filtrują; sortowanie w
  `FolderHubSearchStateHolder` dotyczy folderów.
- Testy łańcucha sortowanie → `Recent` → nagłówek: nowszy dokument bez daty nad
  starszym z datą (brak nagłówka), dokumenty bez daty nadal na końcu (nagłówek
  zostaje) oraz lista, w której dokumenty bez daty nie tworzą bloku na końcu.
  Na kodzie sprzed poprawki 2 z 3 czerwone; trzeci przechodził i ma
  przechodzić — pilnuje, żeby poprawka nie wyłączyła prawdziwego nagłówka.
- Weryfikacja poprawki: `DocumentsListSortingTest` 12/12, pełne
  `codex_check.ps1 -Mode kotlin` i `-Mode ui` exit 0, `git diff --check` czysty.
  Na urządzeniu niesprawdzone (punkt 47).

### Ryzyka

- `BeamSubsectionHeader` ma `maxLines = 1` z wielokropkiem. Przy 200% na ~320 dp
  „Bez daty dokumentu" / „Ohne Dokumentdatum" może zostać ucięty. Ten sam limit
  dotyczy dziś grup Folderów i Przypomnień, więc to decyzja o wspólnym
  komponencie, nie o tym slice — do rozstrzygnięcia osobno.

### QA urządzeniowe — zdane 2026-09-10

41. Lista dokumentów lub folderu, „Data dokumentu: od najnowszych" i „od
    najstarszych": dokumenty bez daty na końcu w obu kierunkach, pod nagłówkiem
    „Bez daty dokumentu". Przy sortowaniu wg daty dodania, nazwy i liczby stron
    nagłówka nie ma.
42. Folder, w którym każdy dokument ma datę: brak nagłówka. Folder bez żadnej
    daty: nagłówek nad pierwszą kartą.
43. Po wybraniu sortowania wg daty dokumentu: Ulubione i wyszukiwanie na Start
    pokazują nagłówek przy tej samej grupie.
44. Okno sortowania PL i DE: „Data dodania: …" wyraźnie różni się od „Data
    dokumentu: …"; etykieta w nagłówku listy nie jest ucięta.
45. Start pokazuje „Ostatnio dodane". PL i DE przy 200% na 320 dp: czy nagłówek
    grupy bez daty dostaje wielokropek (ryzyko wyżej).
46. Zaznaczanie, menu karty i otwieranie dokumentu w grupie bez daty działają
    jak w grupie datowanej; TalkBack czyta nagłówek jako nagłówek.
47. Widok „Ostatnie" przy sortowaniu wg daty dokumentu: gdy najnowszy dokument
    nie ma daty, a starszy ma, nagłówka „Bez daty dokumentu" nie ma nad żadnym
    z nich; gdy dokumenty bez daty są najstarsze, nagłówek stoi tylko nad nimi.

Rafael sprawdził punkty 41–47 na urządzeniu po poprawce z recenzji
(`8976203e`) i zgłosił: „wszystko pasuje w QA". Ryzyko wielokropka w
`BeamSubsectionHeader` przy 200% (punkt 45) nie zostało zgłoszone jako defekt;
decyzja o wspólnym komponencie pozostaje osobna.


## 23. Raport wykonania — Slice 9 (wyszukiwanie), 2026-09-10

Zakres zatwierdzony przez Rafaela z trzema doprecyzowaniami: funkcja kontrastu
zostaje w kodzie testowym; duży tekst i Back sprawdzane na rzeczywistym
komponencie z klawiaturą; bez zakładania z góry liczby naciśnięć Back.
Implementacja na `codex/design-slice9-search`, baza `f8b8a003`.

### Wykonano

- [x] Jedno pole na czterech powierzchniach: Start, Ulubione, Foldery i tryb
  wyszukiwania listy dokumentów. `SearchTopAppBarField` (pigułka
  `surfaceMuted`, bez ramki) usunięty; `SearchTopAppBar` renderuje
  `TopLevelInlineSearchRow` i nie ma już własnej strzałki obok pola.
- [x] Prywatna kopia `HomeInlineSearchRow` (identyczna z
  `InlineDocumentSearchRow`) usunięta; Start wywołuje wspólny wiersz.
- [x] Strzałka na początku pola zdejmuje fokus, zwija pole i czyści zapytanie.
  X czyści tylko tekst — pole zostaje otwarte z fokusem. Nowy klucz
  `cd_search_close` w 8 lokalizacjach, istniejące klucze bez zmian.
- [x] Wysokość: `heightIn(min = BeamUi.searchFieldMinHeight)` (52 dp) zamiast
  sztywnego `height(48 dp)` z wewnętrznym wierszem 40 dp. Tekst ma pionowy
  padding 8 dp, placeholder mieści do dwóch linii, przyciski mają jawnie
  48 dp. `BeamDocs_UI_System.md`: „stable 52dp” doprecyzowane na minimum
  52 dp rosnące ze skalą czcionki.
- [x] Kolory pola należą do `:core:ui`: `BeamPalette.searchFieldColors()`.
  Placeholder to `textSub` bez alfy (było `textTertiary` z alfą 0,78/0,88).
  Palety zmieniły widoczność z `private` na `internal`, żeby test modułu je
  czytał.
- [x] Reguła Back: `inlineSearchBackStep` + `InlineSearchBackHandler` — jedno
  miejsce dla Start, Ulubionych i Folderów (były trzy kopie pary handlerów).
  Każda para zastąpiona w tej samej pozycji, więc priorytet względem
  zaznaczenia i powrotu z drill-downu bez zmian. Zamknięcie po utworzeniu
  folderu z wyszukiwania też idzie przez `FolderHubInteractionState.closeSearch`.
- [x] `ImeAction.Search`: klawisz chowa klawiaturę; zapytanie i fokus zostają.

Nie ruszone: zakres i filtry wyszukiwania, dwa stany „brak wyników”
(`FilteredEmptyState`, `FolderHubSearchEmpty`), nagłówek „Wyniki” w Folderach,
handler Back trybu wyszukiwania listy (jedno Back nadal zamyka), zapytanie
w `DocumentsViewModel`.

Zamierzone zmiany widoczne dla użytkownika: strzałka zamknięcia na Start,
w Ulubionych i Folderach; w liście dokumentów jedna strzałka w polu zamiast
strzałki obok pola; lupa w polu ustępuje strzałce; placeholder ciemniejszy
i w stylu wpisywanego tekstu (`buttonLabel` zamiast `cardMeta`); ikony 20 dp
zamiast 16 dp.

### Weryfikacja

- Dowód czerwieni: nowy test kontrastu uruchomiony na starym placeholderze —
  czerwony, „Search placeholder in light mode must reach 4.5:1, was 3.23”.
  Test nie wymienia wartości alfy; mierzy kolor złożony na tle pola, więc
  każda alfa obniżająca kontrast go zatrzyma.
- PASS (liczby z JUnit XML): `LightModePaletteContractTest` 15/15,
  `InlineSearchBackStepTest` 3/3, `StringResourceContractTest` 6/6.
- PASS: `:feature:document:compileDebugAndroidTestKotlin`,
  `:app:compileDebugKotlin`, `git diff --check`.
- `RawDimensionRatchetTest`: sufit obniżony 99 → 97 (dwa `40.dp` usunięte).
- PASS: `codex_check.ps1 -Mode kotlin`, exit 0 — architektura i limity
  rozmiaru, kompilacja wszystkich źródeł testów (25 zadań
  `compileDebugAndroidTestKotlin`), testy jednostkowe wszystkich modułów
  (26 zadań `testDebugUnitTest`), ratchet `.dp` na 97.
- PASS: `codex_check.ps1 -Mode ui` (Android lint), exit 0.
- PASS na urządzeniu (A065, Android 16): `InlineSearchFieldInstrumentedTest`
  5/5 — sekwencja Back z klawiaturą, strzałka, X, cel dotyku 48 dp, pole
  i placeholder przy 200%. Test Back naciska do zamknięcia (maks. 5), przy
  każdym naciśnięciu sprawdza, że zapytanie przeżywa do naciśnięcia
  zamykającego i że zamyka się tylko pole bez fokusu, a przed pętlą wymaga
  widocznej klawiatury. Zmierzona sekwencja: klawiatura widoczna → Back
  chowa klawiaturę (fokus i `faktura` zostają) → Back zdejmuje fokus
  (zapytanie zostaje) → Back zamyka pole i czyści zapytanie. Trzy
  naciśnięcia, bo pierwsze bierze IME.
- Harness naprawiony w tym slice: APK testowe bibliotek miało
  `targetSdkVersion=26` (= `minSdk`), więc Android 16 otwierał
  `DeprecatedTargetSdkVersionDialog` nad każdą aktywnością testową. Dialog
  trzymał fokus okna: klawiatura nie pokazywała się (`ImeTracker onFailed at
  PHASE_SERVER_UPDATE_CLIENT_VISIBILITY`), a Espresso kończyło na
  `RootViewWithoutFocusException`. Pierwsze dwa przebiegi były przez to
  czerwone (4/5) — przyczynę pokazał odczyt `mCurrentFocus` w trakcie testu.
  `AndroidLibraryConventionPlugin`: `testOptions.targetSdk = 35` (jak `:app`);
  dotyczy tylko APK testowych bibliotek. Bez warunku „klawiatura widoczna”
  test przeszedłby, nie dotykając ścieżki IME.
- Po zmianie `targetSdk` testy instrumentalne wszystkich bibliotek na A065
  (ekran włączony przed i po): `:core:storage` 3/3, `:data:documents` 61/61,
  `:data:settings` 1/1, `:data:signatures` 6/6, `:feature:document` 26/26,
  `:ui:pdf-viewer` 5/7. Dwa czerwone przypadki
  `PdfWorkspacePageRequestInstrumentedTest`
  (`thePagerFollowsAPageRequestedAfterAnAsynchronousOpen`: pager zgłasza
  stronę 1, `[0, 2]`; `theFirstPageNeedsNoSpecialCase`: `expected:<0> but
  was:<1>`) są czerwone również przy starym `targetSdk 26` — przebieg bazowy
  na tym samym telefonie, w tej samej orientacji poziomej. To istniejący
  problem podglądu PDF sprzed Slice 9 (test z §18 nie miał zapisanego
  przebiegu na urządzeniu), poza zakresem tego slice.

### Ryzyka

- Test instrumentalny hostuje prawdziwe pole i prawdziwy handler, ale nie cały
  `DocumentsScreen`. Powrót z dokumentu i współpraca z nawigacją są sprawdzane
  tylko ręcznie (punkt 53).
- Na Start pierwszy znak przełącza `HomePopulatedDashboard` na
  `HomeSearchResultsContent`, więc pole jest nową instancją, a fokus wraca
  przez `openRequestVersion`. Tak było przed slice; możliwe mignięcie
  klawiatury (punkt 50).
- Brak lupy w otwartym polu — rozpoznawalność do oceny w QA (punkt 49).

### QA urządzeniowe — zdane 2026-09-10

Rafael sprawdził punkty 49–56 na urządzeniu na buildzie `c6591c5e`
(`:app:installDebug`, 13:59) i zgłosił: „wszystko funkcjonuje". Pierwsze
podejście pokazało brak strzałki, bo na telefonie był jeszcze build z 09:56 —
`connectedDebugAndroidTest` instaluje tylko APK testowe, nie aplikację.

48. **Zdane 2026-09-10:** `connectedDebugAndroidTest` z
    `InlineSearchFieldInstrumentedTest` na telefonie: 5/5, sekwencja Back
    odczytana z logcat (wyżej w „Weryfikacja”).
49. Start, Ulubione, Foldery i wyszukiwanie w liście folderu: to samo pole
    (ramka, promień, strzałka, X) w trybie jasnym i ciemnym.
50. Otwórz → wpisz → Back przy widocznej klawiaturze → kolejne Back: zapytanie
    zostaje, dopóki pole się nie zamknie; zamknięcie czyści zapytanie. Start:
    brak migania klawiatury po pierwszym znaku.
51. Strzałka: jedno dotknięcie zamyka pole i chowa klawiaturę. X: czyści
    tekst, pole i klawiatura zostają.
52. Lista folderu w trybie wyszukiwania: jedna strzałka; Back zamyka jak
    przed zmianą.
53. Otwarcie dokumentu z wyników i powrót: zapytanie i wyniki jak przed
    zmianą (Start, Ulubione, Foldery).
54. Klawisz „Szukaj” na klawiaturze chowa ją; wyniki i fokus zostają.
55. PL i DE przy 150% i 200%, także na ~320 dp: pole rośnie, placeholder
    nie jest ucięty w pionie, strzałka i X nie nachodzą na tekst.
56. TalkBack: „Zamknij wyszukiwanie”, „Wyczyść wyszukiwanie” i opis pola.

## 24. Raport wykonania — Slice 10 (Start i pusty stan), 2026-09-10

Zakres zatwierdzony przez Rafaela, wariant A motywu: jeden statyczny motyw
wspólny dla pustego Startu, pustych Ulubionych i pustego folderu.
Implementacja na `codex/design-slice10-home`, baza `72f497f0`.

### Wykonano

- [x] `SmartSnapHero` i `SmartSnapScene` usunięte razem z testem sceny:
  animacja 5,6 s, poświata pod dokumentem (`drawScanBase`), promień skanu,
  narożniki i odznaka „PDF Gotowe” z cieniem 8 dp. Nieużywany już token
  `BeamMotion.durationAmbientHomeEmpty` usunięty.
- [x] Klucze odznaki usunięte: `empty_welcome_badge_format`
  (`translatable="false"`, tylko plik domyślny) i `empty_welcome_badge_status`
  (8 lokalizacji). Bramki stringów nadal pomijają klucze nietłumaczone; w repo
  nie ma już żadnego takiego klucza.
- [x] Nowy `EmptyStateMotif` w `:feature:document` (`list/components`):
  dekoracyjna ikona w tonalnym kółku. To wygląd dotychczasowej ikony pustych
  Ulubionych, więc Ulubione nie zmieniają wyglądu, a Start (`BeamIcons.Document`)
  i pusty folder (`BeamIcons.Folder`) go przejmują. Brak wyników wyszukiwania
  zostaje przy dawnej ikonie (Slice 9).
- [x] Pusty Start: motyw, tytuł `titleMedium` SemiBold (bez szeryfu 25 sp
  i kolorowego akcentu; klucze `empty_welcome_title_prefix/accent` i treść bez
  zmian), opis, Skanuj (filled) i Importuj PDF (outlined). Blok jest
  wyśrodkowany i przewija się; tytuł i opis nie mają już `maxLines` z `Clip`.
  Przyciski mają minimalną wysokość 48 dp zamiast sztywnej.
- [x] Reguła krótkiego okna: czysta funkcja `showHomeEmptyMotif(availableHeight,
  fontScale)` — motyw jest widoczny tylko przy wysokości co najmniej
  360 dp × skala czcionki (nie mniej niż ×1). Wcześniejsze `compactHeight` było
  martwe: `BoxWithConstraints` stał wewnątrz `verticalScroll`, więc dostawał
  nieograniczoną wysokość.
- [x] Puste Ulubione i pusty folder nazywają istniejący następny krok przez
  zasób samej pozycji menu: `favorites_empty_body` i `empty_folder_documents`
  dostały `%1$s`, wypełniane `action_add_to_favorites` i
  `detail_action_move_short` (etykieta z menu karty). Wartości zmienione w 8
  lokalizacjach, klucze bez zmian. Stary tekst Ulubionych mówił o gwieździe,
  której nie ma jako akcji.
- [x] Dokumentacja: `BeamDocs_Project_Memory.md` — wpis supersedes dla opisu
  Smart Snap/PDF Ready; `BeamDocs_UI_System.md` — reguła pustych powierzchni
  dokumentów.

Nie ruszone: reguła ukrywania Skanuj w pasku na pustym Starcie
(`shouldShowEmbeddedScanAction`), callbacki i cele przycisków, „Pokaż wszystkie
dokumenty” w pustym folderze, wypełniony Start (już używa wspólnej karty
i `HomeReminderSummaryBar`), stany braku wyników, `FolderHubSort`.

Zauważone, poza zakresem: `BeamDocs_Project_Memory.md` mówi, że Start nie
pokazuje przypomnień, a kod rysuje `HomeReminderSummaryBar` — do rozstrzygnięcia
w Slice 12.

### Weryfikacja

- Dowód czerwieni: reguła motywu tymczasowo bez skali czcionki — czerwony
  dokładnie przypadek „larger text needs a taller window before the motif
  returns” (4 testy, 1 błąd); przywrócona.
- PASS (JUnit XML): `HomeEmptyMotifRuleTest` 4/4.
- PASS: `:feature:document:compileDebugAndroidTestKotlin`, `git diff --check`.
- `RawDimensionRatchetTest`: sufit obniżony 97 → 81 (2/2).
- PASS (JUnit XML): `StringResourceContractTest` 6/6,
  `CrossModuleStringOwnershipTest` 4/4 — kompletność 8 lokalizacji po usunięciu
  kluczy odznaki i dodaniu `%1$s`.
- PASS: `codex_check.ps1 -Mode kotlin`, exit 0 — architektura i limity
  rozmiaru, 25 zadań `compileDebugAndroidTestKotlin`, 26 zadań
  `testDebugUnitTest`.
- PASS: `codex_check.ps1 -Mode ui` (Android lint), exit 0.

### Ryzyka

- Próg 360 dp × skala to rachunek z układu (motyw, dwie linie tytułu i opisu,
  dwa przyciski), nie pomiar na urządzeniu — punkt 59.
- Tytuł jak dotąd skleja dwa klucze spacją; zachowane, żeby nie zmieniać kluczy.
- W pustym folderze wskazany krok wykonuje się na innej liście (przez „Pokaż
  wszystkie dokumenty”); czytelność do oceny w QA — punkt 61.
- Mniejszy tytuł zmienia hierarchię pierwszego ekranu — punkt 58.

### QA urządzeniowe — zdane 2026-09-10

Rafael sprawdził punkty 58–63 na urządzeniu na buildzie `2a7f70d5`
(zainstalowanym przez `:app:installDebug`) i zgłosił: „wszystko pasuje w QA”.

57. **Zdane 2026-09-10:** `connectedDebugAndroidTest` `:feature:document` na
    A065 (Android 16): 28/28 według JUnit XML, w tym
    `HomeEmptyStateInstrumentedTest` 2/2 (okno 480 dp przy 100%: motyw i oba
    przyciski widoczne bez przewijania; okno 400 dp przy 200%: brak motywu,
    oba przyciski osiągalne przewinięciem) i
    `FavoritesEmptyStateInstrumentedTest` 1/1.
58. Pusty Start w trybie jasnym i ciemnym: motyw, tytuł, opis, Skanuj,
    Importuj PDF; brak animacji i odznaki; w pasku brak drugiego Skanuj.
59. PL i DE przy 150% i 200%, ~320 dp i w poziomie: motyw znika, zanim zepchnie
    przyciski; tekst nie jest ucięty; blok się przewija.
60. Puste Ulubione: motyw i „Wybierz „Dodaj do ulubionych” w menu dokumentu.”
    (DE: najdłuższy wariant).
61. Pusty folder: motyw folderu, tekst z „Przenieś do folderu”, przycisk
    „Pokaż wszystkie dokumenty” działa jak przedtem.
62. Pusty Start → skan lub import → wypełniony Start z kartą; usunięcie
    ostatniego dokumentu → pusty Start wraca.
63. TalkBack: motyw pomijany; kolejność tytuł, opis, Skanuj, Importuj PDF.

## 25. Raport wykonania — Slice 12 (przypomnienia), 2026-09-10

Zakres zatwierdzony przez Rafaela, wariant A. Implementacja na
`codex/design-slice12-reminders`, baza `4924398e`.

### Stan zastany

- Różne liczby nie były błędem obliczeń. Start zgodnie z `App_Flow` liczył
  tylko zaległe i nadchodzące (7 dni), Foldery wszystkie zapisane
  przypomnienia. Wspólna liczba to decyzja produktowa, zapisana jako
  supersedes.
- Limit trzech pozycji nie psuł wyboru najpilniejszego terminu, bo kod
  najpierw sortował, potem brał trzy. Dla wariantu A problemem było wykluczenie
  grupy „Później”: przy samych późniejszych terminach Start nie pokazywał paska.
- Pigułka po terminie niosła stan tylko kolorem; TalkBack czytał samą datę.

### Wykonano

- [x] Jedna czysta funkcja `reminderSummary(reminders)` zwraca liczbę i
  najpilniejszy termin z tego samego zbioru co pełna lista i skrót na Folderach
  (`allReminders`: zatwierdzone wpisy po istniejącej walidacji, bez
  tymczasowych, z „Później”). `null` = brak paska. Zastępuje
  `upcomingHomeReminders` i `activeHomeReminderCount`; kolejność pilności bez
  zmian (po terminie → nadchodzące → później, w grupie po dacie).
- [x] Podsumowanie liczone w strumieniach listy i Startu, na istniejącym
  `flowOn(dispatchers.default)`, nie w composable. `DocumentsUiState.Success`
  niesie `reminderSummary` zamiast `homeReminders`; stan pusty Startu sprawdza
  ten sam zbiór.
- [x] Pasek Startu: pierwsza linia „Przypomnienia · N”, druga „Po terminie ·
  31.08”, „Najbliższy termin: dziś/jutro” albo „Najbliższy termin: 20.10”.
  Wybór zdania to czysta funkcja `reminderSummaryLine`. Obie linie się
  zawijają zamiast ucinać koniec (liczbę, datę). Opis dostępności: tytuł,
  liczba, druga linia.
- [x] Pigułka po terminie: „Po terminie · 31.08”, opis dostępności „Po
  terminie, <pełna data>”. Gdy para nie mieści się w jednej linii, data
  schodzi pod stan (pomiar jak w wierszu daty i liczby stron karty); żadna
  połowa nie ginie w wielokropku. Pigułka zaplanowanego terminu bez zmian.
- [x] Nowe klucze w 8 lokalizacjach: `home_reminders_next_today`,
  `home_reminders_next_tomorrow`, `home_reminders_next_date`.
- [x] Dokumentacja: `BeamDocs_App_Flow.md` — supersedes 2026-09-10 dla
  definicji liczby; `BeamDocs_Project_Memory.md` — wpis o jednym zbiorze i
  poprawione nieaktualne zdania („Start nie pokazuje przypomnień”, „skróty bez
  liczników”); `BeamDocs_UI_System.md` — reguła pigułki po terminie.

Nie ruszone: harmonogramy i powiadomienia, progi statusów, grupowanie listy,
trasy, widoczność skrótu na Folderach, format `compactDueDate`.

Odnotowane osobno, bez zmiany: `compactDueDate` dla innego roku ma dwucyfrowy
rok (`30.08.27`). Slice 12 każe zachować istniejące formatowanie; to nie jest
nowo wprowadzone DD.MM.RR.

### Weryfikacja

- Dowód czerwieni: `reminderSummary` tymczasowo znów bez „Później” — czerwone
  dokładnie 6 testów: 4 w `DocumentReminderUiModelTest` (same późniejsze,
  więcej niż trzy, mieszanka, zgodność z pełną listą) i 2 w
  `DocumentsViewModelThumbnailTest` (Start z samym późniejszym terminem, liczba
  na Folderach). „Brak przypomnień” zostaje zielony, bo nie zależy od reguły.
  Przywrócone.
- PASS (JUnit XML): `DocumentReminderUiModelTest` 9/9,
  `DocumentsViewModelThumbnailTest` 23/23, `ReminderSummaryLineTest` 3/3,
  `HomeDashboardDataTest` 3/3, `StringResourceContractTest` 6/6,
  `CrossModuleStringOwnershipTest` 4/4, `RawDimensionRatchetTest` 2/2.
- PASS: `:feature:document:compileDebugAndroidTestKotlin`, `git diff --check`.
- PASS: `codex_check.ps1 -Mode kotlin`, exit 0 — architektura i limity
  rozmiaru, 25 zadań `compileDebugAndroidTestKotlin`, 26 zadań
  `testDebugUnitTest`.
- PASS: `codex_check.ps1 -Mode ui` (Android lint), exit 0.
- Poprawka testu po pierwszym przebiegu na A065 (Android 16): pierwsza wersja
  `DocumentReminderPillInstrumentedTest` była czerwona 2/3 przy działającej
  pigułce. `hasVisualOverflow` nie nadaje się do `Text` o szerokości treści:
  akapit ma szerokość limitu, więc `didOverflowWidth` jest prawdziwe dla
  mieszczącej się linii (zmierzone: tekst 291 px w akapicie 850 px; stan w
  wąskim przypadku 254 px w 273 px, 1 linia). Asercja sprawdza teraz wprost:
  żadnej linii z wielokropkiem, żadnej sięgającej poza szerokość, nic uciętego
  w pionie. Zielone 3/3.
- Dowód czerwieni pigułki: wymuszona jedna linia w `PillLabelAndValue` —
  czerwony dokładnie przypadek wąskiej karty przy 200% („text was cut
  vertically”), dwa pozostałe zielone; przywrócone.
- Rozmiar: `DocumentCardMeta.kt` 350 linii, `HomeReminderSummaryBar.kt` 147,
  `DocumentReminderUiModel.kt` 137 — w limicie 400. `DocumentsListStreams.kt`
  ma 434 linie, wcześniej 436; to nie plik ekranu ani ViewModel, przekroczenie
  zastane, nie powiększone.

### Ryzyka

- Pasek pokazuje się teraz także przy jednym terminie odległym o miesiące.
- Zawijanie pierwszej linii przy 200% może dać „Przypomnienia ·” / „12” —
  do oceny w QA.
- Przypadek z pigułką na wąskiej karcie i przy 200% sprawdza test
  instrumentalny; wygląd dwulinijkowej pigułki ocenia QA.

### QA urządzeniowe — zdane 2026-09-10

Rafael sprawdził punkty 65–71 na urządzeniu na buildzie z kodem `d9907fa0`
(zainstalowanym przez `:app:installDebug`; `33ab5ef6` zmienia tylko test i
dokumentację) i zgłosił: „qa wszystko ok”.

64. **Zdane 2026-09-10:** `connectedDebugAndroidTest` `:feature:document` na
    A065 (Android 16): 33/33 według JUnit XML, w tym
    `HomeReminderSummaryBarInstrumentedTest` 5/5 i
    `DocumentReminderPillInstrumentedTest` 3/3 (po poprawce asercji, patrz
    Weryfikacja).
65. Start z samymi terminami „Później”: pasek widoczny, „Przypomnienia · N”,
    „Najbliższy termin: <data>”; liczba równa licznikowi skrótu na Folderach
    i liczbie kart na liście przypomnień.
66. Termin dziś / jutro / po terminie: druga linia paska; po terminie w kolorze
    ostrzeżenia i słowem.
67. Karta z terminem po terminie na Starcie, w Folderach, w Ulubionych i na
    liście przypomnień: „Po terminie · data”.
68. PL i DE przy 150% i 200%, ~320 dp: pigułka nie ucina stanu ani daty
    (w razie braku miejsca data pod stanem); pasek nie ucina liczby ani daty.
69. Termin z innego roku: pigułka i pasek pokazują dotychczasowy skrót daty.
70. TalkBack: pasek czyta tytuł, liczbę i najbliższy termin; pigułka po
    terminie czyta stan i pełną datę.
71. Brak przypomnień: brak paska; usunięcie ostatniego przypomnienia chowa
    pasek.

## 26. Raport wykonania — Slice 13 (Ustawienia), 2026-09-10

Zakres zatwierdzony przez Rafaela („zatwierdzam”), z wersją jako podpisem pod
stopką. Implementacja na `codex/design-slice13-settings`, baza `8710383b`.

### Stan zastany

- Grupy były białymi kartami z cienką ramką; Foldery po Slice 11 mają grupy na
  tonalnym `surfaceLow` bez ramki i cienkie dzielniki `borderSoft`.
- Karta Pro miała bursztynową ramkę 1 dp i kontener ikony 48 dp.
- Ikony wierszy siedziały w kontenerze 42 dp; wiersz „Nazywanie” (ikona
  `Sparkle`) dostawał kolory Pro przez porównanie ikony, choć nazywanie nie
  jest funkcją Pro.
- Wersja była zwykłym wierszem w karcie „O aplikacji”.
- Trzy podstrony budowały własne paski; pasek Prywatności miał kolor
  powierzchni Material zamiast tła ekranu.
- `SettingsSharedComponents.kt` miał 856 linii przy limicie 400.

### Wykonano

- [x] Osobny commit bez zmiany zachowania: karta Pro, wiersz z kartą sekcji i
  arkusze motywu/języka wydzielone do `SettingsProCard.kt`,
  `SettingsGroupedRow.kt`, `SettingsSelectionSheets.kt`; tekst przeniesiony
  skryptem, nie przepisany. Martwy `SettingsSmallAction` (bez wywołań)
  usunięty. `SettingsCopyContractTest` czyta regułę wiersza z przełącznikiem z
  pliku, który ją posiada.
- [x] Karta sekcji: `surfaceLow`, bez ramki. Dzielniki: `borderHairline`,
  `borderSoft`.
- [x] Ikony wierszy: zwykła ikona 24 dp w slocie 36 dp (`settingsRowIconContainer`
  42 → 36 dp), kolor `iconSecondary`; usunięte specjalne kolory Pro dla
  `Sparkle`.
- [x] Karta Pro: `surfaceLow`, bez ramki, kontener ikony 36 dp z parą
  `secondary`. Tekst, wypełniony przycisk, klik i warunek widoczności bez
  zmian. Usunięte `proBorder`, `settingsProIconContainer`,
  `settingsProIconRadius`.
- [x] Wersja: podpis `labelSmall` pod stopką zaufania, dwa zlokalizowane teksty
  w `FlowRow`, jeden węzeł dostępności. Karta „O aplikacji”: polityka
  prywatności i ocena.
- [x] `SettingsSubpageTopBar` — jeden pasek dla Prywatności, Backupu i Podpisu.
  Prywatność: nagłówek `BeamType.sectionHeader` zamiast `headlineSmall`, dolny
  odstęp jak na pozostałych podstronach, uprzątnięte nieużywane importy.
  Notatka o prywatności podpisu w grupie.
- [x] Dokumentacja: `BeamDocs_UI_System.md` — dwa wpisy supersedes
  2026-09-10 (kontrakt grup, ikona w slocie, wersja jako podpis, wspólny pasek);
  `BeamDocs_Project_Memory.md` — wpis o Slice 13; tabela tokenów bez
  `settingsProIconContainer`.

Nie ruszone: IA ekranu głównego, kolejność i treść wierszy, billing i bramki
Pro, arkusze motywu/języka/nazywania (Slice 14), wejście podpisu (17), welcome
(18), rozwijanie backupu (19), klucze tekstów.

### Weryfikacja

- PASS: `:feature:settings:compileDebugKotlin`, `:app:compileDebugKotlin`.
- PASS (JUnit XML): `:feature:settings:testDebugUnitTest` 60/60, w tym
  `SettingsCopyContractTest` 8/8, po wydzieleniu i po zmianach wizualnych.
- PASS: `codex_check.ps1 -Mode kotlin`, exit 0 — 25 zadań
  `compileDebugAndroidTestKotlin`, 26 zadań `testDebugUnitTest`.
  `ModuleDependencyDirectionTest` 22/22, `RawDimensionRatchetTest` 2/2,
  `ColorMigrationGuardTest` 4/4, `StringResourceContractTest` 6/6,
  `CrossModuleStringOwnershipTest` 4/4.
- PASS: `codex_check.ps1 -Mode ui` (Android lint), exit 0.
- PASS: `codex_check.ps1 -Mode docs`, exit 0.
- PASS: `git diff --check`; brak odwołań do usuniętych symboli
  (`proBorder`, `settingsProIconContainer`, `settingsProIconRadius`,
  `SettingsSmallAction`) poza historycznym planem.
- Rozmiar: największy dotknięty plik `SettingsScreen.kt` ma 308 linii;
  `SettingsSharedComponents.kt` spadł z 856 do 130.
- Nie uruchomione: testy Compose (moduł ich nie ma) i QA urządzeniowe —
  `adb devices` nie pokazał telefonu.

### Ryzyka

- Jasny motyw: `surfaceLow` (`#F0F3F7`) na tle `#F5F7FA` to bardzo słaby
  kontrast powierzchni — ten sam co w grupach Folderów. Grupowanie niosą
  odstępy między kartami; czy to wystarcza na Ustawieniach, ocenia QA.
- Moduł `:feature:settings` nie ma testów Compose; wygląd sprawdza tylko QA.

### QA urządzeniowe — zdane 2026-09-10

Rafael sprawdził punkty 72–78 na A065 (Android 16) na buildzie `d44219f8`
zainstalowanym przez `:app:installDebug` i zgłosił: „QA w porządku”. Przed
tym własny podgląd agenta (ciemny motyw, DE, Free, 100%): grupy, ikony, karta
„O aplikacji” i podpis wersji zgodne z opisem. Obserwacja bez zmiany: pełnej
szerokości wypełniony przycisk Pro pozostaje najmocniejszym elementem przy
wąskim ekranie — przycisk jest poza zakresem tego slice’a (§1).

Wariant Free przez przełącznik QA Pro (debug).

72. Ustawienia, jasny i ciemny motyw, Free: karta Pro i grupy na tej samej
    tonalnej powierzchni bez ramek; grupy wyraźnie oddzielone; karta Pro nie
    dominuje, a jej tekst i przycisk są jak wcześniej; klik otwiera ten sam ekran.
73. Pro: brak karty Pro, pierwsza grupa „Dokumenty”.
74. Ikony wierszy bez kontenera, wyrównane; dzielniki zaczynają się pod
    tytułem; ikona „Nazywanie” neutralna, nie w kolorach Pro.
75. Wersja pod stopką zaufania, drugorzędna; karta „O aplikacji” ma dwa
    wiersze. TalkBack czyta wersję jako jedną linię.
76. PL i DE przy 200% i ~320 dp: podpis wersji zawija się bez ucięcia; karta
    Pro i wiersze bez ucięć (wiersze bez ikon przy 200% jak wcześniej).
77. Podstrony Prywatność, Dane i kopia, Mój podpis: jednakowy pasek na tle
    ekranu, strzałka wstecz działa; ostatni element nie chowa się pod dolnym
    paskiem.
78. Mój podpis: notatka o prywatności w grupie; dodawanie, zamiana i usuwanie
    podpisu działają jak wcześniej.

---

## 27. Raport wykonania — Slice 14 (komunikaty, menu, porządki), 2026-09-10

Gałąź `codex/design-slice14-messages`, baza `37f625d2`.

### Stan zastany

- Arkusze i menu miały już jednego właściciela (`BeamBottomSheet`,
  `BeamDropdownMenu`); selektory daty i godziny korzystały z mapowanej drabiny
  powierzchni.
- Dialogi: sześć domyślnych `AlertDialog` Materiału obok ręcznie zbudowanego
  `BeamDestructiveConfirmDialog`, z wypełnionym, tekstowym albo czerwonym
  tekstowym potwierdzeniem zależnie od miejsca. Dwa dialogi „Odrzuć” jednego
  przepływu PostScan wyglądały inaczej; `MoveToFolderDialog` miał prywatną kopię
  dialogu nowego folderu.
- Snackbary: domyślna odwrócona powierzchnia w 11 hostach.
- Pozycja: host powłoki nie ma dolnego paska na trasach pełnoekranowych, a
  `contentWindowInsets = 0`. „Skan/PDF gotowy do sprawdzenia” trafiał nad
  Zapisz/Odrzuć, „Podpisana kopia zapisana” nad dock Detail.

### Wykonano

- [x] `d55469f3` — `BeamDialogFrame` jest jedynym właścicielem okna, powierzchni,
  tytułu, wiadomości i rzędu przycisków (zawija się przy dużej czcionce).
  `BeamDialog` (neutralne potwierdzenie jako zwykły tekst `primary`) i
  `BeamDestructiveConfirmDialog` (pigułka `danger` na `dangerCont`, nowy
  `confirmEnabled`) renderują przez nią. Przepięte: zgoda na zrzuty ekranu,
  nowy folder (także w przenoszeniu, z tą samą zachowaną nazwą), zmiana nazwy
  folderu i dokumentu, typ dokumentu (wiersze bez drugiego koloru tła), hasło
  backupu (czyszczenie pól bez zmian), oba dialogi odrzucenia PostScan.
  Back, dotknięcie poza oknem i klawiatura działają przez istniejące lambdy.
- [x] `ffac629e` — `BeamSnackbarHost`: kolejka, czas, akcje, gest i region live
  z Materiału; wygląd na `surfaceFloating`, akcja `primary`. Wszystkie 11 hostów,
  każdy z własną rezerwacją miejsca.
- [x] `8c6c8f5b` — usunięte „Skan/PDF gotowy do sprawdzenia” i dwa klucze w
  ośmiu językach.
- [x] `120b86c4` — Detail renderuje stan hosta powłoki swoim hostem nad dockiem;
  powłoka pomija swój host na trasie Detail (`shellRendersSnackbarHost`), więc
  komunikat nie pojawia się dwa razy. Treść, akcja „Udostępnij”, czas i logika
  udostępniania w `AppShellEffects` bez zmian.
- [x] `SharedSurfaceOwnershipTest` czyta sparsowane wywołania (PSI):
  `ModalBottomSheet`, `AlertDialog`, `BasicAlertDialog`, `DatePickerDialog`,
  `Dialog`, `DropdownMenu`, `SnackbarHost`, `Snackbar` tylko u właścicieli.
  Wyjątki z uzasadnieniem: selektory przypomnień (skalowanie gęstości) i płótno
  podpisu (pełny ekran).
- [x] Dokumentacja: `BeamDocs_UI_System.md` — dwa komponenty i dwa wpisy
  supersedes; `BeamDocs_Project_Memory.md` — wpis o Slice 14.

Nie ruszone: treść komunikatów, sklejany tekst „N dokumenty przeniesione do X”
(szyk w innych językach — osobny wątek), `DrawSignatureDialog`, wejście podpisu
(17), logika backupu, Pro, OCR. Tokeny `dialogButtonRadius` i `buttonHeight`
mają dalej użytkowników, więc zostają.

### Stany ładowania, błędu i ponawiania w dotkniętych przepływach

Bez zmiany zachowania. Odrzucenie sesji PostScan: w trakcie potwierdzenie
wyłączone, błąd „nie udało się usunąć” jako snackbar bez ponawiania (ponowne
naciśnięcie Odrzuć jest ponowieniem). Sprzątanie po sesji: komunikat błędu
zapisu. Hasło backupu: w trakcie pola, Anuluj i zamykanie wyłączone. Nazwy
folderu i dokumentu: przycisk wyłączony z komunikatem przy pustej lub za długiej
nazwie. Komunikaty nie zawierają ścieżek, URI ani tekstu OCR.

### Weryfikacja

- PASS (JUnit XML): `:app` 258, `:core:ui` 26, `:ui:document-contract` 89,
  `:feature:document` 310, `:feature:postscan` 132, `:feature:settings` 60,
  `:feature:signatures` 71 — 0 błędów. `SharedSurfaceOwnershipTest` 3/3,
  `StringResourceContractTest` 6/6, `CrossModuleStringOwnershipTest` 4/4, nowy
  przypadek w `TopLevelNavigationContractTest`.
- Strażnik czerwony bez poprawki: przywrócony stary `RenameFolderDialog.kt` —
  test „only the shared owners…” FAILED.
- Kontrast na `surfaceFloating` (jasny/ciemny): tekst 13,96/11,68, tekst
  drugorzędny 5,37/6,95, `primary` 5,02/6,65, `danger` na `dangerCont`
  4,92/5,36.
- PASS: `codex_check.ps1 -Mode kotlin` (25 zadań
  `compileDebugAndroidTestKotlin`, 26 zadań `testDebugUnitTest`), `-Mode ui`
  (Android lint) i `-Mode docs`, wszystkie exit 0 na `120b86c4`;
  `git diff --check` czysty.
- Urządzenie A065 (Android 16, DE), za zgodą Rafaela na podpisanie dokumentu:
  przed poprawką „Signierte Kopie gespeichert” y 2295–2338 na docku
  y 2133–2317, akcja „Kopie teilen” na „Mehr”, etykiety docka zasłonięte. Po
  `120b86c4`: snackbar y 1838–1881, nad dockiem i nad paskiem OCR, etykiety
  docka widoczne. Działanie akcji „Kopie teilen” na urządzeniu niepotwierdzone
  — dotknięcie trafiło po wygaśnięciu komunikatu (punkt 82).
- Na telefonie powstały dwie podpisane kopie tego samego dokumentu testowego;
  do usunięcia przez Rafaela.

### Ryzyka

- Detail i powłoka dzielą stan hosta: komunikat z Detail może dokończyć się na
  ekranie docelowym po wyjściu; podczas zanikania przejścia dwa hosty mogą przez
  chwilę pokazać ten sam komunikat.
- Jasny motyw: `surfaceFloating` na tle ma kontrast 1,10 — snackbar oddziela
  cień Materiału.

### QA urządzeniowe — zdane 2026-09-10

Rafael sprawdził punkty 79–86 na A065 (Android 16) na buildzie `120b86c4`
zainstalowanym przez `:app:installDebug` i zgłosił: „QA pasuje”. Tym samym
punkt 82 (akcja „Udostępnij kopię”) nie jest już otwarty.

79. Dialogi w jasnym i ciemnym motywie, PL i DE, 200%: nowy folder, zmiana
    nazwy folderu i dokumentu, typ dokumentu, zgoda na zrzuty ekranu — ta sama
    ramka, przyciski zawijają się bez ucięcia, klawiatura nie zasłania pola.
80. Back i dotknięcie poza oknem zamykają każdy dialog; hasło backupu w trakcie
    operacji nie daje się zamknąć, a po anulowaniu pola są puste.
81. Odrzucenie w PostScan (skan i import, sesja i zapisany dokument): czerwone
    potwierdzenie, podczas odrzucania wyłączone.
82. Podpisana kopia: komunikat nad dockiem Detail; „Udostępnij kopię” otwiera
    arkusz udostępniania.
83. Snackbary w obu motywach: spokojna powierzchnia, czytelna akcja; komunikat
    błędu (np. brak aplikacji do udostępnienia) odróżnia się słowami.
84. Start i Foldery w trybie zaznaczania: komunikat (np. po przeniesieniu) nad
    paskiem zaznaczania, akcja „Pokaż” działa.
85. Skan i import do PostScan: brak komunikatu „gotowy do sprawdzenia”, nic nie
    zasłania Zapisz/Odrzuć.
86. TalkBack: dialog ogłaszany tytułem, snackbar czytany raz.

## 28. Raport wykonania — Slice 17 (wejście do tworzenia podpisu), 2026-09-10

Gałąź `codex/design-signature-entry`, baza `88a92c26`.

### Stan zastany

- Podpisywanie dokumentu oferowało Rysuj / Użyj zapisanej / Skanuj / Zdjęcie,
  Ustawienia › Mój podpis tylko Skanuj / Zdjęcie. Arkusz Ustawień miał tytuł
  „Dodaj” także przy zamianie i nie mówił, gdzie trafi podpis.
- Tekst pierwszego podpisywania wymieniał tylko skan i zdjęcie, choć arkusz
  zaczyna się od Rysuj.
- `saveAsDefault` szyfrował prosto do `default_signature.enc` (szyfr obcina plik
  przed zapisem), a `promoteToDefault` używał `File.copyTo(overwrite = true)`,
  które usuwa cel przed kopiowaniem. Błąd po tym momencie gubił poprzedni
  podpis. `runCatching` połykał też `CancellationException`.
- Dokumentacja twierdziła, że rysowanie palcem nie jest modelem tworzenia
  podpisu i że Free trafia na paywall przed dodaniem podpisu; kod nie ma takiej
  bramki.

### Wykonano

- [x] `e85cce60` — `SignatureFileWriter`: jedna blokada (`Mutex`) dla wszystkich
  zapisów plików podpisu (domyślny, tymczasowy, promowanie, migracja, usuwanie,
  czyszczenie) i podmiana przez plik `.part` oraz `Files.move(ATOMIC_MOVE)`.
  Nieudany render, szyfrowanie, kopia albo przeniesienie zostawia poprzedni
  podpis; pozostałość `.part` po śmierci procesu jest usuwana przed zapisem.
  Repozytorium przepuszcza `CancellationException`; anulowanie może nastąpić
  tylko w oczekiwaniu na blokadę, przed zapisem. Kontrakt `null` przy błędzie i
  kody logów bez zmian. Blokujące I/O dalej na `Dispatchers.IO` repozytorium.
- [x] `1aaf587e` — Ustawienia: arkusz Rysuj / Skanuj / Zdjęcie z etykietami,
  ikonami i kolejnością arkusza podpisywania. `:app` podaje `DrawSignatureDialog`
  jako `drawingSurface` trasy `SignatureSettingsRoute`; potwierdzony rysunek idzie
  do `saveAsDefault(SignatureSource.Drawn)`, zamknięcie niczego nie zapisuje.
  Bez zależności `:feature:settings -> :feature:signatures`. Źródła w jednym
  obiekcie `SignatureSources` (limit 8 parametrów).
- [x] `da7c5005` — tytuł „Dodaj podpis” / „Zastąp podpis” i jedno zdanie o celu;
  przycisk rysowania „Zapisz podpis” w Ustawieniach, „Użyj podpisu” przy
  podpisywaniu (`DrawSignatureConfirm`). Czyste funkcje kresek przeniesione bez
  zmian do `DrawSignatureStrokes.kt` przed dodaniem parametru (402 → 371 linii).
  Nowy tekst pierwszego podpisywania. Pięć nowych kluczy i jedna zmieniona
  wartość w ośmiu językach.
- [x] Dokumentacja: plan §3 (status 17, propozycja 17b), `BeamDocs_Project_Memory.md`
  (wpis i trzy supersedes), `BeamDocs_App_Flow.md` (przepływ, diagram),
  `BeamDocs_Security_Privacy_Architecture.md` (wiersz Signatures).

Nie ruszone: gesty umieszczania (propozycja 17b), kolory i wygląd kresek,
potwierdzenie usuwania, szyfrowanie, App Lock, Pro i limit, opcja „Zapisz ten
podpis na przyszłość”, ścieżki skanu i zdjęcia, strażnik `SharedSurfaceOwnershipTest`.

### Weryfikacja

- PASS (JUnit XML): `:data:signatures` `SignatureFileWriterTest` 7/7 (udana
  podmiana, błąd w trakcie zapisu, odrzucone przeniesienie, brak pliku, stary
  `.part`, sześć równoległych zapisów bez przeplotu, anulowanie w oczekiwaniu);
  `:app` 258, `:core:ui` 26, `:feature:settings` 61 (nowy przypadek rysunku),
  `:feature:signatures` 71 — 0 błędów. `StringResourceContractTest` 6/6,
  `CrossModuleStringOwnershipTest` 4/4, `SharedSurfaceOwnershipTest` 3/3.
- PASS na A065 (Android 16), androidTest biblioteki `:data:signatures`:
  `SignatureReplacementTest` 7/7 dla obu metod repozytorium (podmiana, odrzucone
  przeniesienie, źródło niebędące plikiem, anulowanie zapisu i promowania w
  oczekiwaniu na blokadę, równoległe zapisy i promowania dające jeden czytelny
  PNG) oraz `SignatureEncryptionTest` 4/4.
- Test czerwony bez poprawki: po przywróceniu zapisu w miejscu w obu metodach
  trzy przypadki FAILED (zapis i promowanie z odrzuconym przeniesieniem,
  promowanie ze źródła niebędącego plikiem); po przywróceniu poprawki 11/11.
- PASS: `codex_check.ps1 -Mode kotlin` (25 zadań `compileDebugAndroidTestKotlin`,
  26 zadań `testDebugUnitTest`), `-Mode ui` (Android lint) i `-Mode docs`,
  wszystkie exit 0 na `da7c5005`; `git diff --check` czysty.

### Ryzyka

- Obrót odtwarza aktywność (`configChanges` obejmuje tylko `locale|layoutDirection`):
  arkusz i dialog rysowania w Ustawieniach znikają bez zapisu, tak jak dotąd
  przy podpisywaniu. Poprzedni podpis zostaje.
- `SignatureRepository.kt` ma 455 linii (przed zmianą 409); bramka rozmiaru
  mierzy tylko pliki `*Screen`/`*Route`, a reguły nie dają limitu dla
  repozytorium, więc nie wydzielałem przetwarzania obrazu.
- Nieudany start skanera w Ustawieniach nadal kończy się bez komunikatu
  (`onFailure = { _, _ -> }`), poza zakresem.
- Równoległy odczyt podczas podmiany widzi stary albo nowy plik w całości
  (atomowe przeniesienie w tym samym katalogu).

### QA urządzeniowe — zdane 2026-09-10

Rafael sprawdził punkty 87–96 na A065 (Android 16) na buildzie `da7c5005`
zainstalowanym przez `:app:installDebug` i zgłosił: „QA pasuje”.

87. Ustawienia › Mój podpis bez podpisu: Dodaj otwiera „Dodaj podpis” ze zdaniem
    o celu i opcjami Rysuj, Skanuj, Zdjęcie w tej kolejności.
88. Rysuj: „Zapisz podpis” wyłączony na pustym płótnie; po narysowaniu i
    zapisie podgląd pokazuje nowy podpis.
89. Zastąp: arkusz „Zastąp podpis”; Rysuj, potem X, Anuluj albo Wstecz — stary
    podpis bez zmian.
90. Zastąp rysunkiem, potem skanem i zdjęciem — każda droga podmienia podpis.
91. Podpisywanie dokumentu: „Użyj zapisanej” wstawia podpis zapisany w
    Ustawieniach; Rysuj ma przycisk „Użyj podpisu”; tekst pierwszego razu
    wymienia rysowanie.
92. Podpisywanie z „Zapisz ten podpis na przyszłość”: po zapisie kopii Ustawienia
    pokazują nowy podpis.
93. Obrót podczas rysowania w Ustawieniach: dialog znika, nic nie zapisane.
94. Tło i App Lock podczas rysowania: po odblokowaniu nic nie zapisane bez
    potwierdzenia.
95. PL i DE, 200%, jasny i ciemny motyw: tytuł, zdanie o celu i przyciski arkusza
    oraz dialogu rysowania bez ucięcia.
96. TalkBack: arkusz czyta tytuł i zdanie o celu, potem trzy opcje.

## 29. Raport wykonania — Slice 17b (chwytanie i przesuwanie podpisu), 2026-09-11

Gałąź `codex/design-signature-gestures`, baza `7e162b9f`. Zakres zatwierdzony
2026-09-11 razem z regułą krawędzi strony (wariant A: przesuwanie ma
pierwszeństwo), sprawdzoną wcześniej ze źródłami: Figma przy małym obiekcie
zostawia przesuwanie i chowa uchwyty, a WCAG 2.5.7 uznaje przyciski −/+ za
alternatywę dla przeciągania.

### Stan zastany

- `SignaturePlacementFrame` rysował jedną gałkę (prawy dolny róg), ale kładł
  cztery niewidoczne pola `minTouchTarget` wewnątrz prostokąta podpisu. Każde
  konsumowało przeciągnięcie, więc nadrzędny `detectTransformGestures` nie
  przesuwał.
- Domyślny podpis 3:1 ma ok. 86 × 29 dp. Pola kurczyły się do 48 × 29 dp, a lewa
  i prawa para miały razem 96 dp, czyli zakrywały cały obraz. Każde
  przeciągnięcie zmieniało rozmiar, a przy minimalnej szerokości zmniejszanie
  nic nie robiło.

### Wykonano

- [x] `SignatureGrabPolicy` (czysta, JVM): strefy w pikselach strony. Przesuwanie
  obejmuje cały obraz, powiększony symetrycznie do co najmniej 48 dp na każdej
  osi. Uchwyt to kwadrat 48 dp, który wchodzi na obraz tylko rogiem pod gałką
  (12 dp, przy bardzo płaskim podpisie połowa boku) i wystaje na zewnątrz. Obie
  strefy są przycięte do strony. `grabAt` zwraca Resize tylko w uchwycie.
- [x] `SignatureGrabGestures`: jedna obsługa dotyku. Decyzja przesuń / zmień
  rozmiar zapada przy dotknięciu i trwa do puszczenia palca. Przesuwanie z
  pinchem korzysta z tej samej reguły progu dotyku co `detectTransformGestures`,
  a zmiana rozmiaru z tej samej co `detectDragGestures`.
- [x] `SignaturePlacementFrame`: prostokąt dotyku = strefy chwytu, obraz i ramka
  w środku na dotychczasowej pozycji. Ramka rysuje tylko obrys i gałkę; trzy
  kropki w pozostałych rogach znikają, bo sugerowały nieistniejące uchwyty.
  Semantyka i sześć akcji TalkBack bez zmian.
- [x] `SignaturePlacementGestures.cornerDrag(corner)` → `handleDrag`: matematyka
  prawego dolnego rogu 1:1, enum `SignatureEditCorner` usunięty (został jeden
  róg).
- [x] `RawDimensionRatchetTest` 81 → 80 (usunięte `3.dp` kropek).
- [x] Dokumentacja: plan §3 (status i reguła krawędzi), `BeamDocs_Project_Memory.md`
  (wpis i supersedes), `SIGNATURE_FLOW_PLAN.md` (supersedes przy S7-B i S8-A).

Nie ruszone: `SignatureOverlay`, `SigningPage`, pasek −/+ (`SignatureHandleBar`),
akcje TalkBack i stringi, `SignatureScalePolicy` i clamp, model
`SignaturePlacement`, viewer i pager, zapis PDF.

### Weryfikacja

- PASS (JUnit XML): `:feature:signatures` 78/78, w tym nowy
  `SignatureGrabPolicyTest` 7/7 (środek i krawędzie małego płaskiego podpisu
  przesuwają, większa strefa ruchu bez zmiany rozmiaru, róg pod gałką i obszar
  na zewnątrz zmieniają rozmiar, prawa dolna i lewa górna krawędź strony, bardzo
  płaski podpis, duży podpis) i `SignaturePlacementGesturesTest` 8/8 (nowy
  przypadek: zmniejszanie zatrzymuje się na minimalnej szerokości bez
  przesunięcia). `:app` `RawDimensionRatchetTest` 2/2.
- Test czerwony bez poprawki: po wstawieniu starego zachowania („każdy punkt
  obrazu zmienia rozmiar”) `SignatureGrabPolicyTest` 6/7 FAILED, w tym środek i
  krawędzie; siódmy dotyczy tylko strefy nad obrazem. Plik przywrócony bajt w
  bajt.
- PASS: `codex_check.ps1 -Mode kotlin` (25 zadań `compileDebugAndroidTestKotlin`,
  26 zadań `testDebugUnitTest`), `-Mode ui` (Android lint) i `-Mode docs`,
  wszystkie exit 0 na `3f4ad300`; `git diff --cached --check` czysty.

### Ryzyka

- Przeciągnięcie zaczęte do ok. 36 dp za prawym dolnym rogiem podpisu zmienia
  rozmiar zamiast przewracać stronę w Detail.
- Fokus TalkBack obejmuje teraz strefę chwytu, więc przy małym podpisie jest
  nieco większy niż obraz.
### QA urządzeniowe — zdane 2026-09-11

Rafael sprawdził punkty 97–104 na A065 (Android 16) na buildzie `3f4ad300`
zainstalowanym przez `:app:installDebug` i zgłosił: „QA zdane”.

97. Detail › Podpisz, domyślny mały podpis: przeciągnij ze środka, z lewej i
    prawej krawędzi, z górnej i dolnej krawędzi — zawsze przesuwa, rozmiar bez
    zmian.
98. Przeciągnij gałkę w prawym dolnym rogu na zewnątrz i do środka — zmienia
    rozmiar, lewy górny róg stoi; przy minimum dalsze zmniejszanie nic nie robi.
99. Wolne i szybkie przeciągnięcia (także szybki ruch zaraz po dotknięciu) —
    podpis jedzie za palcem bez skoku, przesuwanie nigdy nie zamienia się w
    zmianę rozmiaru.
100. Chwyt tuż nad i tuż pod małym podpisem (kilka dp poza tuszem) — przesuwa.
101. Podpis dosunięty do prawej dolnej krawędzi strony: brzeg obrazu przesuwa,
     róg pod gałką zmienia rozmiar, −/+ i pinch działają.
102. Pinch dwoma palcami na podpisie skaluje; −/+ i akcje TalkBack działają jak
     przed zmianą.
103. Swipe strony zaczęty poza podpisem przewraca stronę w Detail; zaczęty na
     podpisie przesuwa podpis.
104. Te same punkty 97, 98 i 101 w samodzielnym ekranie podpisywania
     (`SignDocumentRoute` → `SigningPage`): lista dokumentów › menu karty ›
     Podpisz.

## 30. Raport wykonania — Slice 18 (krótsze powitanie), 2026-09-11

Gałąź `codex/design-welcome`, baza `c2046466`. Zakres zatwierdzony 2026-09-11 z
poprawkami Rafaela: tabela znika zamiast chować się za rozwinięciem, żaden
tekst pierwszego widoku nie powtarza innego, przycisk nie może zasłonić treści
przy 200 %, testy mają objąć domyślny stan dla obu wejść, odtworzenie, TalkBack
i duże czcionki.

### Stan zastany

- Pierwszy widok: kafelek z ikoną, tytuł, opis, trzy chipy, panel prywatności i
  tabela 13 wierszy „✓ Free ✓ Pro”, w której różnił się tylko limit. Prywatność
  padała trzy razy, limit dwa razy (wiersz tabeli i panel „Pro – wkrótce”).
- Przycisk leżał w `Box` nad listą; odstęp dolny był stały
  (`space24 + buttonHeight`) plus spacer przy `fontScale ≥ 1.5`.

### Wykonano

- [x] Jeden układ dla obu tras: tytuł (pod wordmarkiem na pierwszym starcie, z
  X w Ustawieniach), trzy korzyści (skanuj lub importuj; porządkuj i znajduj;
  bez konta — dokumenty, OCR i Smart zostają na urządzeniu), jedno zestawienie
  pojemności (Free do 60, Pro bez limitu, bieżący status uprawnień) i przycisk
  „Wszystkie funkcje” nad listą funkcji z `welcomeFeatureSections()`.
- [x] Lista funkcji bez kolumn planów; sekcja „Limit” usunięta z katalogu, bo
  limit stoi raz w zestawieniu.
- [x] `welcomeDetailsInitiallyExpanded`: pierwszy start zwinięte, Ustawienia
  rozwinięte. Stan w `rememberSaveable(mode)`, stabilne klucze elementów listy.
  Przycisk ma rolę Button i `stateDescription` „Rozwinięte/Zwinięte”; nie
  wywołuje Continue i nie zapisuje flagi.
- [x] Przycisk Continue pod listą (`Column`, lista `weight(1f)`), nie nad nią —
  zmiana kontenera zamiast pomiaru; stały odstęp i spacer dużej czcionki usunięte.
- [x] Pliki: `WelcomeFeatureTable.kt` → `WelcomeFeatureDetails.kt`,
  `WelcomePlanStatus.kt` → `WelcomePlanComparison.kt`; nagłówek i korzyści w
  `WelcomeValueHeader.kt`.
- [x] Stringi w 8 locale: 10 nowych kluczy (6 korzyści, podpis zestawienia,
  etykieta i dwa stany rozwinięcia), 12 osieroconych usuniętych (opis, 3 chipy,
  2 panelu prywatności, sekcja limitu, 3 opisy dostępności tabeli, 2 opisy
  statusu).
- [x] `:feature:settings` dostaje zależności `androidTest` Compose i
  `WelcomeValueScreenInstrumentedTest` (8 przypadków).
- [x] Dokumentacja: plan §3, `BeamDocs_Project_Memory.md` (wpis i supersedes),
  `BeamDocs_App_Flow.md` (rola ekranu).

Nie ruszone: `WelcomeValueRoute`, `WelcomeValueViewModel`, `ShellDestinations`
(Back, `popUpTo`, `navigateUp`), `WelcomeContinueBar`, kolejność App Lock, brak
Billing, klucze katalogu funkcji i statusu.

### Weryfikacja

- PASS (JUnit XML): `WelcomeValueCatalogTest` 7/7; `:app`
  `StringResourceContractTest` 6/6 i `CrossModuleStringOwnershipTest` 4/4.
- Test czerwony bez poprawki: po wstawieniu `false` do domyślnego rozwinięcia
  `settings_opensWithTheDetailsExpanded` FAILED (6/7); plik przywrócony bajt w
  bajt.
- PASS: `codex_check.ps1 -Mode kotlin` (25 różnych zadań
  `compileDebugAndroidTestKotlin`, w tym `:feature:settings`, i 25 zadań
  `testDebugUnitTest`), `-Mode ui` i `-Mode docs`, wszystkie exit 0;
  `git diff --check` czysty.
- PASS na A065 (Android 16, język urządzenia niemiecki): `:app:installDebug` na
  `c0947bfa` i `:feature:settings:connectedDebugAndroidTest` —
  `WelcomeValueScreenInstrumentedTest` 8/8.
- Test czerwony bez poprawki (na urządzeniu): po przywróceniu starego kontenera
  (`Box`, przycisk wyrównany do dołu nad listą, stały odstęp
  `space24 + buttonHeight` i spacer dużej czcionki)
  `atTwiceTheFontScaleTheLastFeatureScrollsClearOfTheButton` FAILED: ostatnia
  funkcja kończyła się na 894,9 dp, pod górną krawędzią przycisku na 822,5 dp.
  Wariant ze zwiniętą listą przechodził także na starym układzie, bo stały
  odstęp wystarczał na krótszą treść. Plik przywrócony bajt w bajt.

### Poprawka po uwadze Rafaela (QA, 2026-09-11)

- Niemieckie teksty pisane bez umlautów: trzy nowe stringi powitania przejęły
  zapis „ue/oe/ae” z sąsiednich starych kluczy. Poprawiona cała rodzina w
  `values-de` (6 wierszy): `hinzufügen`, `Schließen`, `nötig`, `Vorschläge`,
  `Gerät`, `Privatsphäre`, `Verschlüsselter`. Pozostałe słowa z „ae/oe/ue/ss”
  (np. `neue`, `Steuern`, `aktuelle`, `abgeschlossen`) są poprawne; zgubionych
  umlautów typu „fur/uber” brak. Klucze bez zmian; testy stringów 6/6 i 4/4,
  build zainstalowany na A065.

### Ryzyka

- W Ustawieniach zestawienie stoi pod trzema korzyściami; przy 200 % trzeba
  przewinąć, żeby je zobaczyć.
- Nowe tłumaczenia es/fr/it/nl/pt nie były czytane przez native speakera.

### QA urządzeniowe — zdane 2026-09-11

Rafael sprawdził punkty 105–112 na A065 (Android 16) na buildzie `f3133340`
(z poprawką umlautów) zainstalowanym przez `:app:installDebug` i zgłosił: „qa w
porządku”.

105. Wyczyszczone dane aplikacji: pierwszy start pokazuje wordmark, tytuł, trzy
     korzyści, Free do 60 / Pro bez limitu z „Pro – wkrótce”, zwinięte
     „Wszystkie funkcje” i przycisk „Zacznij za darmo”.
106. Rozwiń i zwiń listę; rozwiń i obróć ekran — lista zostaje rozwinięta.
107. Back na pierwszym starcie przenosi do tła; po powrocie powitanie nadal jest
     (także jeśli wcześniej rozwinięto listę).
108. „Zacznij za darmo” → Start; ponowne uruchomienie nie pokazuje powitania.
109. Ustawienia › BeamDocs Free i Pro: tytuł i X, lista od razu rozwinięta;
     Gotowe, X i Back wracają do Ustawień; zwinięta lista po obrocie zostaje
     zwinięta.
110. TalkBack: „Wszystkie funkcje” czyta przycisk i stan; korzyść to jeden
     element (tytuł i opis); wiersz planu czyta plan z limitem.
111. PL i DE, czcionka 200 % i największy rozmiar wyświetlania: ostatnia funkcja
     i przycisk rozwijania dają się przewinąć ponad „Zacznij za darmo” / „Gotowe”,
     nic nie jest ucięte.
112. Jasny i ciemny motyw: zestawienie i lista czytelne na tonalnej powierzchni.

## 31. Raport wykonania — Slice 19 (kopie PDF za rozwinięciem), 2026-09-13

Gałąź `codex/design-backup-disclosure`, baza `ab69bc68`. Zakres zatwierdzony
2026-09-13 z poprawkami Rafaela: nowe wejście zaczyna od zwinięcia, a
odtworzenie ekranu zachowuje wybór użytkownika; ani wczytanie ustawień, ani
włączenie automatyzacji, ani błąd nie rozwijają sekcji same. Zwinięte
podsumowanie pokazuje też utratę dostępu do folderu i nieukończoną pierwszą
kopię. Wspólny komponent rozwinięcia z neutralnymi kluczami, bez zmiany
powitania. Przy 200 % test uciętych tekstów i dostępności akcji w PL/DE;
kliknięcia w teście potwierdzają callbacki, wykonanie operacji — smoke na
telefonie.

### Stan zastany

- „Kopie PDF do folderu” zawsze rozwinięte pod szyfrowanym backupem:
  przełącznik automatycznych kopii, ostatnia kopia i dwa przyciski.
- Semantyka rozwinięcia (rola, stan, 48 dp, strzałka) istniała tylko w
  `WelcomeDetailsToggle`, z kluczami `welcome_value_details_expanded/collapsed`.

### Wykonano

- [x] Nagłówek „Kopie PDF do folderu” pod etykietą „Zaawansowane” jest
  przyciskiem rozwinięcia. Opis (czytelne kopie, nie biblioteka BeamDocs) jest
  widoczny w obu stanach.
- [x] Zwinięte: status automatycznych kopii zawsze (brak folderu, utracony
  dostęp, pierwsza pełna kopia jeszcze niewykonana, włączone, wyłączone) oraz
  ostatnia kopia, gdy trwa, nie powiodła się albo zakończyła z problemami.
  Reguły są w czystych funkcjach `autoCopiesStatus` i
  `pdfCopiesLastCopyAttention` (`content/BackupPdfCopiesSummary.kt`);
  `autoBackupSubtitle` korzysta z tej samej kolejności zamiast własnej.
- [x] Stan rozwinięcia: `rememberSaveable { false }` w `BackupSettingsContent`,
  nad listą, bez zależności od stanu ustawień.
- [x] `components/SettingsDisclosureToggle`: rola Button, `stateDescription`,
  48 dp, strzałka; etykietę rysuje wywołujący. `WelcomeDetailsToggle` go składa,
  wygląd powitania bez zmian. Klucze w 8 locale przemianowane na
  `settings_disclosure_expanded/collapsed`; jedynymi konsumentami były toggle
  powitania i jego test.
- [x] Wady znalezione przez nowy test przy 200 %, poprawione w slice:
  - niemiecka notatka o Google Drive ucięta przez `maxLines = 4` — limit zdjęty,
    lista się przewija;
  - w `GroupedSettingsRow` przy dużej czcionce etykieta akcji („Wybierz
    ponownie”) spadała pod wiersz, poza obszar kliknięcia. Obszar kliknięcia
    obejmuje teraz wiersz i to, co pod nim. Dotyczy tylko wierszy z treścią po
    prawej i `atEnd = false` (folder i przełącznik na ekranie Backup); wiersze
    głównych Ustawień mają `atEnd = true`.
- [x] `BackupSettingsContent` z `private` na `internal`, żeby test klikał
  „Przywróć z kopii” bez otwierania systemowego pickera.
- [x] `BackupSettingsScreenInstrumentedTest` (10 przypadków) i
  `BackupPdfCopiesSummaryTest` (8).
- [x] Dokumentacja: plan §3, `BeamDocs_Project_Memory.md` (wpis i supersedes),
  `BeamDocs_UI_System.md` (reguła rozwinięcia w Ustawieniach).

Nie ruszone: `BackupSettingsViewModel`, `BackupSettingsBinding`, koordynatory,
`BackupFolderSelectionPolicy`, route, okna hasła, arkusz podglądu, `.bdbak`,
uprawnienia SAF, harmonogram i worker, domyślnie wyłączone automatyczne kopie,
model danych, treść tekstów.

### Weryfikacja

- PASS (JUnit XML): `:feature:settings:testDebugUnitTest` 70/70, w tym
  `BackupPdfCopiesSummaryTest` 8/8, `BackupSettingsCopyContractTest` 2/2,
  `BackupSettingsViewModelTest` 11/11, `WelcomeValueCatalogTest` 7/7.
- PASS na A065 (Android 16, pion, język urządzenia niemiecki):
  `BackupSettingsScreenInstrumentedTest` 10/10 i
  `WelcomeValueScreenInstrumentedTest` 8/8.
- Testy czerwone bez poprawki (pliki przywrócone, hash zgodny z kopią):
  - bez gałęzi „kopia trwa” w `pdfCopiesLastCopyAttention` —
    `aRunningCopy_isShown_overThePreviousOutcome` (JVM) i
    `collapsedShowsARunningCopyAndALastCopyThatNeedsAction` (urządzenie) FAILED;
  - rozwinięcie startowe zależne od błędu ostatniej kopii —
    `nothingTheSectionReportsOpensItOnItsOwn` FAILED;
  - status automatycznych kopii tylko przy „Włączone” —
    `collapsedStillShowsWhatTheAutomaticCopiesAreDoing` oraz oba testy 200 %
    FAILED („never rendered” dla komunikatu o utraconym dostępie);
  - na kodzie sprzed poprawek oba testy 200 % FAILED: niemiecka notatka
    `didOverflowHeight`, „Wybierz ponownie” / „Erneut wählen” bez akcji
    kliknięcia.
- PASS: `codex_check.ps1 -Mode kotlin` po ostatniej zmianie kodu (25 różnych
  zadań `compileDebugAndroidTestKotlin`, w tym `:feature:settings`, 25 zadań
  `testDebugUnitTest` i 36 zadań `test`), `-Mode ui` i `-Mode docs`, wszystkie
  exit 0; `git diff --check` czysty; `:app:installDebug` na A065.
- Pułapki pomiaru: pierwsze dwa przebiegi na urządzeniu były nieważne — telefon
  leżał poziomo (autoobracanie), układ miał 1931 px, dotyk trafiał poza okno i
  czerwone były także niezmienione testy powitania. `GetTextLayoutResult`
  odbudowuje akapit w maksymalnej szerokości, więc test porównuje szerokość
  znaków w linii z polem (z 1 px luzu), a nie prawą krawędź.

### Ryzyka

- 1 px luzu w teście ucięcia przepuści ucięcie o jeden piksel.
- Dotknięcie etykiety pod wierszem jest sprawdzone dotykiem wstrzykniętym w test
  Compose we wszystkich 8 językach (patrz „Kontrola po uwagach Rafaela”), nie
  palcem na telefonie z systemową czcionką 200 % — punkt QA 119.
- ~~`backup_auto_access_lost_desc` („…aby włączyć”) przy włączonych
  automatycznych kopiach brzmi, jakby były wyłączone~~ — poprawione tego samego
  dnia osobnym stanem i kluczem.
- Tłumaczenia es/fr/it/nl/pt (w tym nowego statusu) nie były czytane przez
  native speakera; ich układ przy 200 % jest sprawdzony testem.

### QA urządzeniowe — zdane 2026-09-13

Rafael sprawdził punkty 113–120 na A065 (Android 16) na buildzie z kodem
`a751af69` (status utraconego folderu, podpis do 5 linii) zainstalowanym przez
`:app:installDebug` i zgłosił: „QA zdane”. Obejmuje to smoke czterech operacji
z punktu 116.

113. Ustawienia › Dane i backup, świeże wejście: „Backup BeamDocs” w całości,
     „Zaawansowane / Kopie PDF do folderu” zwinięte, z opisem i statusem
     automatycznych kopii.
114. Rozwiń i obróć ekran — zostaje rozwinięte; wyjdź i wejdź ponownie — zwinięte.
115. Rozwiń, włącz automatyczne kopie, zwiń: status widoczny („Włączone, ale
     pełna pierwsza kopia…” albo „Włączony. Folder: …”). Uruchom „Utwórz kopie
     PDF teraz”, zwiń — „Trwa backup” widoczne, kopia kończy się normalnie.
116. Smoke czterech operacji: Utwórz backup (hasło, plik `.bdbak`), Przywróć z
     kopii (plik, hasło), Utwórz kopie PDF teraz, Przywróć PDF-y z folderu
     (podgląd, przywrócenie). Przywracanie tworzy kopie dokumentów.
117. Utrata dostępu (np. usunięty folder kopii): po powrocie zwinięta sekcja
     pokazuje „Utracono dostęp…” i sama się nie rozwija.
118. TalkBack: nagłówek czyta „Kopie PDF do folderu”, przycisk i stan; „Wszystkie
     funkcje” w powitaniu bez zmian.
119. PL i DE, czcionka 200 %: nic nie ucięte (także notatka o Google Drive);
     dotknięcie napisu „Wybierz ponownie” / „Zmień folder” pod wierszem otwiera
     wybór folderu.
120. Jasny i ciemny motyw: nagłówek, strzałka i status czytelne.

### Kontrola po uwagach Rafaela (2026-09-13)

Zakres: kompletność kluczy w 8 językach, Backup zwinięty i rozwinięty przy
200 % w każdym języku (ucięcia, przewijanie, rzeczywiste obszary dotyku,
szczególnie „Wybierz ponownie”), wspólny nagłówek na powitaniu, mylący status
utraconego dostępu, pozostałe użycia `GroupedSettingsRow`, powrót z systemowego
pickera i ponowne wejście.

Poprawione:

- [x] Status utraconego folderu ma dwa stany: przy włączonych kopiach nowy klucz
  `backup_auto_access_lost_enabled_desc` („Włączone, ale kopie nie są tworzone:
  utracono dostęp do folderu. Wybierz folder ponownie.”) w 8 językach; przy
  wyłączonych zostaje „…aby włączyć”. `AutoCopiesStatus.AccessLostWhileOn` /
  `AccessLostWhileOff`; utrata folderu wyprzedza też niewykonaną pierwszą kopię.
- [x] Nowy status nie mieścił się po rozwinięciu: wiersz przełącznika miał przy
  200 % 3 linie podpisu z wielokropkiem, tekst potrzebuje 4 we wszystkich
  językach poza angielskim. `BackupToggleRow` przekazuje `forceExpandedText`
  (podpis do 5 linii); wspólny komponent bez zmian.

Klucze (wszystkie 8 plików, CRLF bez wyjątków; `StringResourceContractTest`
6/6, `CrossModuleStringOwnershipTest` 4/4): `settings_disclosure_expanded`,
`settings_disclosure_collapsed` i `backup_auto_access_lost_enabled_desc` są w
en, de, es, fr, it, nl, pl, pt; starych nazw `welcome_value_details_expanded/
collapsed` nie ma w kodzie ani zasobach.

Wyniki na A065 (pion przez cały przebieg, 19 próbek orientacji), 48/48:
`SettingsDisclosureLargeTextInstrumentedTest` 24/24 (8 języków × Backup
zwinięty, Backup rozwinięty, powitanie), `BackupSettingsScreenInstrumentedTest`
9/9, `WelcomeValueScreenInstrumentedTest` 8/8,
`GroupedSettingsRowInstrumentedTest` 7/7.

Dotyk jest wstrzykiwany w środek widocznego napisu (pełne hit-testing Compose,
nie akcja semantyki) i musi dać dokładnie jedno wywołanie właściwej funkcji.
Wymiary to obszar dotyku kontrolki, do której napis należy. Przy 200 %:

| Język | Zwinięte: teksty / ucięte | Koniec listy | „Wybierz ponownie” | Utwórz / Przywróć z kopii | Nagłówek PDF | Rozwinięte: teksty / ucięte | Wiersz auto-kopii | Kopie teraz / Przywróć PDF | Powitanie |
|---|---|---|---|---|---|---|---|---|---|
| en | 18 / 0 | cała notatka widoczna | 379 × 174 dp → folder | 339 × 53 / 339 × 53 | 347 × 48 | 20 / 0 | 379 × 229 | 339 × 90 / 339 × 90 | 371 × 48 |
| de | 18 / 0 | cała notatka widoczna | 379 × 174 → folder | 339 × 53 / 339 × 90 | 347 × 48 | 20 / 0 | 379 × 266 | 339 × 90 / 339 × 90 | 371 × 48 |
| es | 18 / 0 | cała notatka widoczna | 379 × 174 → folder | 339 × 53 / 339 × 90 | 347 × 48 | 20 / 0 | 379 × 266 | 339 × 90 / 339 × 90 | 371 × 48 |
| fr | 18 / 0 | cała notatka widoczna | 379 × 174 → folder | 339 × 53 / 339 × 90 | 347 × 68 | 20 / 0 | 379 × 266 | 339 × 90 / 339 × 90 | 371 × 48 |
| it | 18 / 0 | cała notatka widoczna | 379 × 174 → folder | 339 × 53 / 339 × 90 | 347 × 48 | 20 / 0 | 379 × 266 | 339 × 53 / 339 × 90 | 371 × 48 |
| nl | 18 / 0 | cała notatka widoczna | 379 × 174 → folder | 339 × 53 / 339 × 53 | 347 × 68 | 20 / 0 | 379 × 266 | 339 × 90 / 339 × 90 | 371 × 48 |
| pl | 18 / 0 | cała notatka widoczna | 379 × 174 → folder | 339 × 53 / 339 × 53 | 347 × 48 | 20 / 0 | 379 × 266 | 339 × 90 / 339 × 90 | 371 × 48 |
| pt | 18 / 0 | cała notatka widoczna | 379 × 174 → folder | 339 × 53 / 339 × 90 | 347 × 48 | 20 / 0 | 379 × 266 | 339 × 90 / 339 × 90 | 371 × 48 |

W każdym języku: dotknięcie tytułu i statusu wiersza automatycznych kopii oraz
przełącznika wywołuje jedną zmianę automatycznych kopii. Przełącznik rysuje się
52 × 32 dp; dotyk w jego środku i 60 px (23 dp) nad i pod nim trafia w tę samą
akcję (przełącznik albo wiersz). Nagłówek powitania: rola Button, stan w danym
języku, dotyk napisu rozwija i zwija, Continue nie jest wywoływane.

`GroupedSettingsRow` — wszystkie 7 wariantów wywołań (wiersze nawigacji,
wartość, ikona zewnętrzna, przełącznik na końcu, etykieta i przełącznik nie na
końcu, wiersz informacyjny) przy 1× i 2×: obszar kliknięcia to cały wiersz,
każdy tekst go wywołuje; przełącznik na końcu nadal sam przejmuje dotyk (tytuł
takiego wiersza nic nie robi — zachowanie sprzed slice'u); wiersz informacyjny
nie ma celu dotyku.

Dowód regresji: te same dwie klasy uruchomione na `SettingsGroupedRow.kt` z
`ab69bc68` (plik przywrócony, hash zgodny). Czerwone są dokładnie oczekiwane
przypadki: `aTrailingLabel_staysInsideTheTargetWhenItMovesBelowTheRow` i
`aTrailingSwitchNotAtTheEnd_…` przy 2× (obszar kliknięcia kończył się na
241,5 dp, wiersz na 296 i 301,7 dp) oraz 16 testów Backup, bo napis „Wybierz
ponownie” nie należał do żadnej klikalnej kontrolki. Pozostałe 5 wariantów
wiersza i 8 testów powitania przechodzi także na starym kodzie — główne
Ustawienia zachowują się tak samo.

Powrót z pickera i ponowne wejście: test z `NavHost` — rozwinięcie, aktywność
`CREATED` → `RESUMED` (tak zachowuje się przykrycie systemowym pickerem),
sekcja rozwinięta; `popBackStack` i ponowne `navigate`, sekcja zwinięta. Potwierdzone także w
prawdziwej aplikacji na A065 (build z `:app:installDebug`, sterowanie przez adb,
stan odczytany z `uiautomator dump`): Ustawienia › Daten & Backup — nowe
wejście zwinięte ze statusem automatycznych kopii; po rozwinięciu „Aus Backup
wiederherstellen” otwiera `documentsui` `PickActivity`, zamknięty dwoma Back
(pierwszy zamyka panel pickera) — sekcja nadal rozwinięta; Back do Ustawień
(widoczna „App-Sperre”) i ponowne wejście — zwinięta, status widoczny. Wybór
folderu („Wybierz ponownie”) nie był otwierany na urządzeniu; ten sam cykl
aktywności obejmuje test.

Bramki po ostatniej zmianie kodu: `codex_check.ps1 -Mode kotlin` (25 zadań
`compileDebugAndroidTestKotlin`, 25 `testDebugUnitTest`, 36 `test`), `-Mode ui`
i `-Mode docs`, exit 0; `BackupPdfCopiesSummaryTest` 9/9, a na starym zachowaniu
statusu (jeden stan utraconego folderu) 2 przypadki FAILED, plik przywrócony.

Testy wywołań a pełne operacje: wszystkie powyższe testy potwierdzają, że
dotknięcie wywołuje właściwą funkcję. Żaden nie tworzy ani nie przywraca backupu.
Pełny smoke czterech operacji (punkt 116) pozostaje niepotwierdzony.

`screen_off_timeout`: poprzednia wartość nie została zapisana przed zmianą na
600000 ms, więc nie da się jej przywrócić automatycznie.

## 32. Raport wykonania — Slice 16a (usunięcie ręcznego „Ponów OCR”), 2026-09-13

Gałąź `codex/ocr-16a-remove-manual-retry`, baza `c1c25718` (korekta planu OCR na
`codex/ocr-triage-plan-correction`). Decyzja produktowa Rafaela z 2026-09-13;
zakres slice'u zatwierdzony razem z korektą planu.

### Stan zastany

- Panel OCR w Detail miał pasek „Kopiuj cały tekst”, „Udostępnij tekst” i
  „Więcej”. Menu „Więcej” zawierało „Ponów OCR” i wyłączony wiersz „Informacje o
  OCR” bez akcji.
- „Ponów OCR” ustawiał `PENDING` i kolejkował OCR (`DocumentDetailDocumentActions.retryOcr`).
  `DocumentViewerEvent.RetryOcr` nie miał obsługi (`-> Unit`).
- Teksty „brak tekstu” i „błąd OCR” namawiały do ponowienia OCR we wszystkich
  8 językach.

### Wykonano

- [x] Usunięte: akcja w pasku i menu „Więcej”, `OcrTextViewerActions.canRetryOcr`/
  `onRetryOcr`, `OcrTextViewerChrome.moreLabel`/`useMoreMenu`, parametr
  `onRetryOcr` w `DetailOcrBottomPanel` i `DetailOcrPanelSlot`,
  `DocumentDetailAction.RetryOcr` z obsługą w ViewModelu,
  `DocumentDetailDocumentActions.retryOcr` razem z zależnością od `OcrScheduler`,
  `DocumentViewerEvent.RetryOcr`, stan ładowania przycisku.
- [x] Klucze `ocr_retry`, `ocr_text_info`, `ocr_text_more_actions` usunięte w 8
  locale; `post_scan_action_more` i `ocr_status_failed` zostają (inni konsumenci).
- [x] `ocr_status_no_text_body` i `ocr_status_failed_body` w 8 językach mówią, że
  można kontynuować ręcznie, bez wezwania do ponowienia OCR.
- [x] Wada znaleziona przez nowy test, poprawiona w slice: wiersz paska miał
  stałą wysokość 70 dp (`height(bottomNavShellHeight)`), więc przy 200 % etykieta
  „Kopiuj cały tekst” / „Gesamten Text kopieren” była ucięta w pionie. Teraz
  `heightIn(min = …)` — pasek rośnie, tekst OCR nad nim ma `weight(1f)`.
- [x] `DetailOcrPanelActionsInstrumentedTest` (PL/DE × 1×/2× × DONE/FAILED).
- [x] Dokumentacja: plan §3 16a, `BeamDocs_Project_Memory.md`,
  `BeamDocs_App_Flow.md`, `BeamDocs_UI_System.md`.

Nie ruszone: `OcrWorkProcessor` i jego retry WorkManagera, ponowienia
high-res/preprocessingu w `OcrManager`, `OcrScheduler` i pozostali jego
wywołujący (zapis po skanie, A4, przywracanie, usuwanie), statusy OCR, treść
panelu, arkusz Detail, podgląd PDF.

### Weryfikacja

- PASS na A065 (Android 16, pion): `DetailOcrPanelActionsInstrumentedTest` 16/16.
- Testy czerwone bez poprawek (zmiany odłożone `git stash`, test z wymaganym przez
  stary kod `onRetryOcr = {}`, pliki przywrócone, hash diffu i testu zgodny):
  8/16 FAILED — przy 1× w PL i DE znaleziony węzeł „Więcej” / „Mehr”, przy 2×
  etykieta ucięta (`height overflow true`). Przed poprawką wysokości, na kodzie
  16a, czerwone były dokładnie 4 przypadki 2×.
- Gałęzie wywołań: `grep` po `RetryOcr`, `retryOcr`, `ocr_retry`, `ocr_text_info`,
  `ocr_text_more_actions`, `useMoreMenu`, `moreLabel`, `canRetryOcr` w `main`,
  `test`, `androidTest` i zasobach — brak trafień. Ikony `Restore`, `Info`,
  `MoreHorizontal` mają innych konsumentów.
- PASS: `codex_check.ps1 -Mode kotlin` po ostatniej zmianie kodu (25 zadań
  `compileDebugAndroidTestKotlin`, w tym `:feature:document`; wykonane
  `:ui:document-contract:testDebugUnitTest` 89/89 i
  `:feature:document:testDebugUnitTest` 310/310 według JUnit XML),
  `-Mode ui` i `-Mode docs`, exit 0; `git diff --check` czysty.

### Ryzyka

- Dokument z `FAILED`/`NO_TEXT` nie ma już drogi do ponownego OCR z aplikacji —
  to zamierzona decyzja produktowa; naprawa istniejących wyników wymaga osobnego
  planu.
- Nowe teksty es/fr/it/nl/pt nie były czytane przez native speakera.
- Test sprawdza pasek w wyizolowanym panelu 360 × 640 dp, nie w pełnym ekranie
  Detail z systemową czcionką — punkt QA 123.

### QA urządzeniowe — otwarte

Na buildzie z `:app:installDebug`:

121. Detail dokumentu z rozpoznanym tekstem › panel OCR (połowa i pełny): w pasku
     tylko „Kopiuj cały tekst” i „Udostępnij tekst”, bez „Więcej” i „Ponów OCR”.
122. „Kopiuj cały tekst” pokazuje komunikat i wkleja tekst; „Udostępnij tekst”
     otwiera systemowy arkusz.
123. Systemowa czcionka 200 %, PL i DE: etykiety paska całe, pasek wyższy, tekst
     nad nim przewija się, przeciąganie i Back zwijają panel.
124. Dokument z `FAILED` albo `NO_TEXT` (jeśli jest): komunikat bez wezwania do
     ponowienia OCR.
125. Świeży import testowego PDF: OCR startuje sam w tle i kończy się statusem
     gotowym — automatyczne OCR bez zmian.

## 33. Raport wykonania — Slice 16b (charakterystyka tekstu natywnego i OCR), 2026-09-13

Gałąź `codex/ocr-16b-characterization`, baza 16a (`9c416244`). Tylko testy i
zależności testowe `:data:ocr`; kod produkcyjny bez zmian. Wszystkie dane są
syntetyczne, log testu urządzeniowego zawiera tylko liczby i flagi.

### Wykonano

- [x] `data/ocr/build.gradle.kts`: `androidTestImplementation` dla
  `androidx.test.ext:junit` i `androidx.test:runner` (runner ustawia konwencja).
- [x] `OcrSourceTriageBaselineTest` (JVM, 7): 40 stron natywnych, pusta strona
  59 z 80, pusta strona w środku, strona z samym nagłówkiem, krótki dokument ze
  stronami, które same przechodzą, legalny tekst (8 języków aplikacji, matematyka,
  ligatura, dosłowny znacznik, znaki łączące, cyrylica/greka/CJK) i tekst z
  symbolami w miejscu liter.
- [x] `OcrWorkProcessorTest` +3 przypadki bazowe anulowania (ekstrakcja na
  pierwszej i ostatniej próbie, analiza).
- [x] `OcrManagerBaselineInstrumentedTest` (6): prawdziwy `PdfRenderer` i ML Kit
  na PDF-ach zbudowanych w teście (`PdfDocument` z warstwą tekstu, strona tylko
  z bitmapą, pusta strona, ręcznie złożony PDF z tekstem w trybie `3 Tr` i
  fontem Helvetica zadeklarowanym jako `MacRomanEncoding` z bajtami Latin-1).

### Wyniki (A065, Android 16 / API 36, przebieg 13:18)

| Przypadek | Źródło | Strony (pokryte/wszystkie) | Rozpoznane strony | Rozpoznania ML Kit | Czas |
| --- | --- | --- | --- | --- | --- |
| 3 strony z tekstem | natywny | 3/3 | — | 0 | 5 ms |
| tekst, pusta, tekst | OCR (`PAGE_TOO_SHORT`) | 3/3 | 0–2 | 6 | 779 ms |
| tekst + skan | OCR (`PAGE_TOO_SHORT`) | 2/2 | 0–1 | 2 | 365 ms |
| pusta + 40 z tekstem | OCR (`PAGE_TOO_SHORT`) | 40/41, `truncated` | 0–39 | 43 | 5353 ms |
| ręczny PDF, 1 strona | natywny | 1/1 | — | 0 | 10 ms |
| ręczny PDF + pusta | OCR (`PAGE_TOO_SHORT`) | 2/2 | 0–1 | 5 | 733 ms |

- Odtworzone: tekst narysowany niewidocznie (`3 Tr`) wraca z ekstrakcji natywnej
  (`CONTROL::` obecny), a OCR bitmapy go nie widzi. Wyjaśnia to znaczniki z A02
  jako treść warstwy tekstu PDF, nie tokeny BeamDocs.
- Odtworzone: jedna odrzucona strona wysyła wszystkie strony do OCR (także przy
  skanie obok strony z tekstem), a OCR kończy się po stronie 40 — tekst strony 41
  nie trafia do wyniku, choć strona ma warstwę tekstu.
- Nieodtworzone: mechanizm znaków z A02. Font z deklaracją MacRoman i bajtami
  Latin-1 daje `‰`/`¸` zarówno w ekstrakcji, jak i na obrazie; OCR nie przywraca
  `ä`/`ü`. A02 wymaga fontu, który rysuje poprawne glify, a mapuje je źle — tego
  prosty font nie odtwarza. To ograniczenie dowodu, nie potwierdzenie przyczyny;
  16d nie może zakładać, że OCR naprawi takie znaki.
- JVM: triage przyjmuje dziś tekst `M¸nchen`/`Gl‰ubiger` bez zastrzeżeń; krótki
  dokument (75 liter) odrzuca trzy strony, które przechodzą osobno; tekst
  niełaciński przechodzi natywnie, a rozpoznawanie ML Kit jest tylko łacińskie
  (`TextRecognizerOptions.DEFAULT_OPTIONS`) — fallback dla takich stron nie ma
  wartości.
- Anulowanie: w ekstrakcji → `RETRY` (próba 0) albo `FAILED` (ostatnia próba); w
  analizie → `FAILED` z tekstem. W `OcrManager` anulowanie w pętli stron liczy
  się jako błąd strony, w zewnętrznym `catch` daje `null` (`FAILED`), a
  `runCatching` wokół ekstrakcji natywnej i ponowienia high-res przechwytuje je
  (odczyt kodu, bez testu urządzeniowego).

### Kontrakty i pliki, które zmienia 16c

- `OcrExtractionResult` (`domain/ocr/.../OcrTextExtractor.kt`): `pageCount` =
  długość prefiksu, jedno `source` na dokument, `wasTruncated` bez konsumenta,
  domyślne `sourceReport`/`qualitySummary` budowane jako `0 until pageCount`.
- `CanonicalOcrLayoutBuilder.fromExtraction`: strony `0 until pageCount`, jedno
  `extraction.source` dla każdej strony, tekst awaryjny tylko na stronie 0.
- `OcrSourceTriagePolicy.evaluateNativeText`: pierwsza odrzucona strona → OCR
  wszystkich; minimum dokumentu odrzuca przyjęte strony. `NativePdfTextPolicy`
  (bez wywołań produkcyjnych) do usunięcia.
- `OcrManager` (499 linii): ekstrakcja natywna „wszystko albo nic”,
  `pagesToOcr = min(strony, 40)`, `catch`/`runCatching` bez przepuszczenia
  anulowania; logika wyboru stron do wydzielenia przed rozbudową.
- `TextCleaner.cleanToDocumentText(extraction)`: jedno `OcrTextSource` na dokument.
- `OcrArtifactPersistence`: jedno `sourceKind`/`engine`; pokrycie i źródła stron
  nie są zapisywane.
- `OcrWorkProcessor`: `failedPages > 0` → sukces ze zdarzeniem
  `PARTIAL_FAILURE` tylko w obserwatorze; `catch (Exception)` wokół analizy i
  całości.
- `DocumentsRepositoryImpl.updateOcrStatus`: `FAILED`/`NO_TEXT` nadpisuje
  `documents.extractedText` i czyści analizę; wiersz artefaktu zostaje, ale
  `DocumentOcrArtifactDao.updateStatus` nie ma wywołań — stany inne niż `READY`
  nie są zapisywane. Detail czyta układ tylko przy `READY` i dokumencie `DONE`.
- UI: żaden ekran nie pokazuje obcięcia ani pominiętych stron.

### Weryfikacja

- PASS (JUnit XML): `:data:ocr:testDebugUnitTest` 68/68, w tym
  `OcrSourceTriageBaselineTest` 7 i 3 nowe przypadki `OcrWorkProcessorTest`.
- PASS na A065 (pion): `:data:ocr:connectedDebugAndroidTest` 6/6 z asercjami;
  drugi przebieg (13:20) dał te same źródła, strony i flagi, czasy 6–5348 ms.
- PASS: `codex_check.ps1 -Mode kotlin` (25 zadań `compileDebugAndroidTestKotlin`,
  w tym `:data:ocr`) i `-Mode docs`, exit 0; `git diff --check` czysty.
- Testy bazowe opisują zachowanie do zmiany, więc nie ma dla nich „czerwonego
  dowodu” — 16c musi je świadomie odwrócić.

### Ryzyka

- Czasy i liczba rozpoznań zależą od urządzenia i heurystyk ponowień; test
  sprawdza strony i źródło, nie liczby rozpoznań.
- Przypadek znaków A02 nie jest odtworzony; potrzebny byłby font z własnym
  kodowaniem glifów bez poprawnego `ToUnicode`, którego nie generujemy.

## 34. Raport wykonania — Slice 16c (zachowanie stron i pokrycie), 2026-09-13

Gałąź `codex/ocr-16c-page-coverage`, baza `main` `e1fc70bb`. Zakres z §3 16c i
listy kontraktów z §33; bez migracji Room i bez nowych kolumn.

### Wykonano

- [x] `OcrSourceTriagePolicy`: decyzja per strona; odrzucona strona wysyła do OCR
  tylko siebie; minimum dokumentu (80 znaków / 8 słów) usunięte z triage razem z
  `NATIVE_TEXT_DOCUMENT_TOO_SHORT`. `selectedSource` raportu to
  `NATIVE_PDF_TEXT`/`OCR`/`MIXED`.
- [x] `OcrPagePlanner` (`:domain:ocr`): budżet 40 różnych stron OCR bitmapy w
  kolejności dokumentu; strony natywne go nie zużywają, reszta
  `SKIPPED_BY_BUDGET`; ponowienia strony w tym samym slocie.
- [x] `OcrPageAssembler` (`:data:ocr`, wydzielony z `OcrManager`, testowalny na
  JVM): jeden wynik w oryginalnej kolejności stron, jedno źródło na stronę;
  błąd strony → `OCR_FAILED` bez utraty innych stron i bez użycia odrzuconego
  tekstu natywnego; anulowanie nie jest błędem strony.
- [x] `OcrExtractionResult`: `coverage: OcrExtractionCoverage` (natywny tekst,
  tekst OCR, OCR bez tekstu, błąd, pominięta) zamiast `pageCount`/
  `documentPageCount`/`successfulPages`/`failedPages`/`wasTruncated`; nieużywany
  `sourceReport` usunięty z wyniku. Źródło dokumentu `OcrDocumentSource`
  (`sourceKind` artefaktu `MIXED`, silnik `ANDROID_NATIVE_PDF_TEXT+ML_KIT_…`),
  `OcrTextSource.MIXED` dla Smart (bez bonusu natywnego, jak dotąd dla takich
  dokumentów).
- [x] Układ kanoniczny v2: strony z własnym indeksem i źródłem, strony pominięte
  tylko w `coverage`; kodek zapisuje `coverage`, v1 bez niej dekoduje się z
  pokryciem nieznanym (`null`), niespójne pokrycie też jako nieznane.
- [x] Wada znaleziona testem, poprawiona: strona bez tekstu dodawała pusty
  separator do `extractedTextSnapshot`, więc snapshot, jego hash i offsety encji
  różniły się od tekstu przeglądarki.
- [x] `OcrWorkProcessor`: brak tekstu + błąd strony → `FAILED`, bez błędu →
  `NO_TEXT`; częściowy tekst → zwykłe `DONE` z pokryciem i zdarzeniem
  `INCOMPLETE_COVERAGE` (zastępuje `PARTIAL_FAILURE`, liczniki bez tekstu).
- [x] Anulowanie przepuszczane w `OcrManager` (zewnętrzny `catch`, ekstrakcja
  natywna, ponowienie high-res), `OcrPageAssembler`, `OcrWorkProcessor` (analiza i
  zewnętrzny `catch`), `OcrDocumentAnalysis` i `AndroidMlKitLanguageDetector`
  (dwa `runCatching` wokół wykrywania języka, nieujęte w liście z §33).
- [x] Panel OCR w Detail: `OcrCoverageNotice` (`:ui:document-contract`) pokazuje
  „Tekst jest niepełny” i numery stron nieodczytanych/pominiętych jako zakresy
  („3, 7–9”, „41–80”), tylko przy `DONE` i znanym, niepełnym pokryciu. Trzy klucze
  `ocr_coverage_*` w 8 locale.
- [x] `NativePdfTextPolicy` usunięty (brak wywołań w `main`/`test`/`androidTest`);
  jego przypadki w `OcrSourceTriagePolicyTest`. Testy bazowe 16b odwrócone:
  `OcrSourceTriageBaselineTest` → `OcrSourceTriagePolicyTest`,
  `OcrManagerBaselineInstrumentedTest` → `OcrManagerPageCoverageInstrumentedTest`,
  trzy `baseline - cancellation …` → kontrakt anulowania.
- [x] Dokumentacja: `BeamDocs_Project_Memory.md` (supersedes Slice 04 i limitu
  pierwszych 40 stron), `BeamDocs_App_Flow.md`,
  `BeamDocs_Security_Privacy_Architecture.md`.

Nie ruszone: `PdfProcessingPolicy` (50 MB / 150 stron / `MAX_OCR_PAGES = 40`),
progi stron triage, `OcrQualityScorer`, retry WorkManagera i ponowienia
high-res/preprocessingu, harmonogram OCR, schemat Room, zapis transakcyjny
`updateOcrSuccessWithArtifact`, wyszukiwanie, reguły Smart, istniejące artefakty.

### Weryfikacja

- PASS (JUnit XML): `:data:ocr:testDebugUnitTest` 87/87 (`OcrPagePlannerTest` 8,
  `OcrPageAssemblerTest` 8 z przypadkami 80 stron/strona 59, 80-stronicowy skan,
  tekst i encje za pominiętą stroną przez zapisany układ; `OcrSourceTriagePolicyTest`
  11; `CanonicalOcrLayoutCodecTest` 8 z fixturem v1; `OcrWorkProcessorTest` 23),
  `:ui:document-contract` `OcrCoverageNoticeTest` 4/4, `TextCleanerTest` 3/3.
- Czerwony dowód: po przywróceniu starych `catch` w `OcrWorkProcessor` i
  `OcrDocumentAnalysis` (pliki z kopii, hash przed/po zgodny) 4/23 FAILED —
  dokładnie cztery testy anulowania. Poprawkę snapshotu pokazał czerwony
  `OcrWorkProcessorTest` przed zmianą.
- PASS na A065 (Android 16 / API 36): `OcrManagerPageCoverageInstrumentedTest`
  7/7, `DetailOcrCoverageNoticeInstrumentedTest` 32/32 (8 języków × 1×/2× ×
  niepełne/nieznane pokrycie; żadna linia notki nie ucięta).

| Przypadek (API 36) | 16b: źródło, rozpoznania, czas | 16c: źródło, strony OCR, rozpoznania, czas |
| --- | --- | --- |
| tekst, pusta, tekst | OCR, 6, 779 ms | MIXED, [1], 4, 612 ms |
| tekst + skan | OCR, 2, 365 ms | MIXED, [1], 1, 162 ms |
| pusta + 40 z tekstem | OCR 0–39, 43, 5353 ms, strona 41 utracona | MIXED, [0], 4, 580 ms, strona 41 jest |
| ręczny PDF + pusta | OCR, 5, 733 ms | MIXED, [1], 4, 684 ms (znacznik z warstwy tekstu zostaje — 16d) |
| anulowanie przy 1. rozpoznaniu | — | brak wyniku, 0 `PAGE_FAILED`, ponowny odczyt pliku 3/3 |

- PASS po ostatniej zmianie kodu: `codex_check.ps1 -Mode kotlin` (25 zadań
  `compileDebugAndroidTestKotlin`; JUnit XML m.in. `:ui:document-contract` 93/93,
  `:feature:document` 310/310, `:app` 258/258), `-Mode ui` i `-Mode docs`, exit 0;
  `git diff --check` czysty; `:app:installDebug` na A065.

### Ryzyka

- Dokument z pustą stroną obok tekstu ma teraz tekst natywny zamiast OCR całości;
  tekst warstwy PDF (w tym niewidoczne znaczniki i błędne kodowanie z A02) trafia
  do wyniku częściej niż przed 16c. Wykrywanie podejrzanego kodowania to 16d.
- Krótki dokument natywny nie jest już przepuszczany przez OCR; o użyteczności
  dla Smart decydują jego reguły (bez zmian w tym slice).
- Wynik bez tekstu przy błędzie strony to teraz `FAILED`, nie `NO_TEXT`.
- Po anulowaniu dokument zostaje w `PROCESSING` do następnego uruchomienia pracy
  przez WorkManagera.
- Szczytowe zużycie pamięci nie było mierzone; przetwarzanie stron pozostaje
  szeregowe, a limity bitmap bez zmian. Ścieżka bez natywnego tekstu (API < 35)
  sprawdzona tylko na JVM.
- Teksty es/fr/it/nl/pt bez korekty native speakera; czytnik ekranu może różnie
  czytać półpauzę w „41–80”.

### QA urządzeniowe — zdane 2026-09-13

Potwierdzenie Rafaela: QA zdane, panel OCR po świeżym imporcie pokazuje notkę.

Na buildzie z `:app:installDebug`; plik `Download/ocr16c-qa-41-scanned.pdf`
(41 stron obrazu, syntetyczny) jest już na telefonie:

126. Świeży import tego PDF-a: OCR kończy się gotowym tekstem; w panelu OCR notka
     „Tekst jest niepełny” / „Nierozpoznane, osiągnięto limit stron: 41”.
127. Tekst stron 1–40 w panelu, kopiowaniu i udostępnianiu; wyszukiwanie po
     „Seite 40” znajduje dokument.
128. PL i DE przy systemowej czcionce 200 %: notka w całości, tekst pod nią się
     przewija, pasek akcji bez zmian.
129. Świeży import zwykłego PDF-a z tekstem: brak notki, OCR tak szybki jak dotąd
     lub szybszy.
130. Dokument sprzed 16c z rozpoznanym tekstem: panel bez notki, tekst bez zmian.
131. Import PDF-a z pustą stroną między stronami z tekstem (jeśli dostępny): brak
     notki, tekst obu stron w panelu.

## 35. Raport wykonania — Slice 16d (triage podejrzanego kodowania), 2026-09-13

Gałąź `codex/ocr-16d-encoding-triage`, baza `main` `c3a56f8d`. Zakres z §3 16d;
bez migracji Room, nowych kolumn, stringów i silnika OCR.

### Wykonano

- [x] `OcrNativeEncodingEvidence` (`:domain:ocr`, internal): słowo uszkodzone to
  token z U+FFFD albo ze znakiem spoza ASCII (symbol, znak liczbowy, samotny
  cudzysłów/nawias) między dwiema literami z wielkością liter, w tokenie z co
  najmniej 4 literami. Strona podejrzana: co najmniej 3 uszkodzone słowa i co
  najmniej jedno na 100 słów.
- [x] `OcrSourceTriagePolicy`: powód `NATIVE_TEXT_ENCODING_SUSPECT` po progu
  długości strony; `acceptsEncodingSuspectReplacement(ocrText)` — kandydat OCR
  musi spełnić te same reguły strony (długość, brak powtarzalnych uszkodzeń).
  Raport liczy `encodingSuspectPageCount`.
- [x] `OcrPagePlanner`: strona podejrzana zajmuje slot budżetu 16c i ma
  `replacesEncodingSuspectText`. `OcrPageAssembler`: kandydat odrzucony (pusty,
  za krótki, uszkodzony) → `OCR_FAILED` przez `onReplacementRejected`; tekst
  natywny nigdy nie jest użyty. Strona podejrzana za budżetem → `SKIPPED_BY_BUDGET`.
  Zwykłe strony OCR (pusta/brak warstwy tekstu) bez walidacji — jak w 16c.
- [x] Logi: `SOURCE_TRIAGE_DONE` z `encodingSuspectPages`, odrzucony kandydat jako
  `ocr_encoding_suspect_replacement_rejected` z indeksem strony. Bez tekstu.
- [x] Dokumentacja: `BeamDocs_Project_Memory.md`, `BeamDocs_App_Flow.md`,
  `BeamDocs_Security_Privacy_Architecture.md`.

Nie ruszone: `PdfProcessingPolicy`, progi długości strony, `OcrQualityScorer`
(wybór źródła nie opiera się na wyniku jakości), ponowienia high-res/preprocess,
`OcrWorkProcessor`, schemat, stringi i notka UI, istniejące artefakty, znaczniki
`CONTROL::` (ASCII nie jest dowodem).

### Korpus i progi (syntetyczne)

- Pozytywne (JVM, z oczekiwanym tekstem w `OcrPageAssemblerTest`): zła strona
  kodowa umlautów (`M¸nchen`, `Gl‰ubiger`, `D‹SSELDORF`), UTF-8 czytane jako
  Windows-1252 (`MÃ¼ller`), Windows-1250 jako Windows-1252 (`p³atnoœci`,
  `nale¿noœci`), U+FFFD.
- Negatywne (bez odrzucenia): 8 języków aplikacji, matematyka, dosłowny
  znacznik, znaki łączące, cyrylica/greka/CJK, formy `Lehrer:innen`/`Schüler*innen`,
  URL i ścieżki, sparowane cudzysłowy (`ООО«Ромашка»`, „…“), apostrofy (`´`, `’`,
  `‘`), katalońskie `l·l`, interpunkcja japońska, `H₂O`/`m²`/`°C`/`½`, znaki
  prywatne, jedno uszkodzone słowo (`E•Trade`), 3 uszkodzenia na 400 słów.
- Znane przeoczenia: zamiana litery na literę (`œ` zamiast `ś`, `Ÿ` w `StraÃŸe`),
  rzadkie uszkodzenia (< 1 na 100 słów), tokeny krótsze niż 4 litery (`fÃ¼r`).
- Znane fałszywe trafienia (teoretyczne, niespotkane w korpusie): nazwy własne
  z symbolem spoza ASCII w środku słowa, powtórzone co najmniej 3 razy na
  stronę o gęstości ≥ 1%.
- Progi nie są wyprowadzone z prawdziwego dokumentu A02 (`101729`); ten pozostaje
  niedostępny i nieodtworzony 1:1.

### Weryfikacja

- PASS (JUnit XML): `:data:ocr:testDebugUnitTest` 97/97 (`OcrSourceTriagePolicyTest`
  15, `OcrPageAssemblerTest` 13, `OcrPagePlannerTest` 9, `OcrWorkProcessorTest` 23).
- Czerwony dowód (kopie plików, hash przed/po zgodny): wyłączone wykrywanie →
  dokładnie 9 nowych testów FAILED (triage 4, asembler 4, planer 1); wyłączona
  walidacja kandydata → dokładnie 2 FAILED (kandydat pusty i uszkodzony).
- PASS na A065 (Android 16 / API 36): `OcrManagerPageCoverageInstrumentedTest`
  9/9, dwa przebiegi (drugi z przypiętymi wynikami). Nowy fixture odtwarza kształt
  A02: Helvetica `WinAnsiEncoding` rysuje `ä`/`ü`, a `ToUnicode` mapuje je na
  `‰`/`¸` — warstwa tekstu uszkodzona, glify poprawne.
- PASS po ostatniej zmianie kodu: `codex_check.ps1 -Mode kotlin` (25 zadań
  `compileDebugAndroidTestKotlin`, testy jednostkowe wszystkich modułów) i
  `-Mode docs`, exit 0; `git diff --check` czysty. CI GitHuba nie uruchomione (`[skip ci]`, limit minut).

| Przypadek (API 36) | 16c | 16d: źródło, strony OCR, rozpoznania, czas |
| --- | --- | --- |
| błędny `ToUnicode` (glify poprawne) | natywny z `‰`/`¸` | OCR, [0], 1, 190 ms; `ä`/`ü` są, `‰`/`¸` brak |
| `MacRomanEncoding` (uszkodzone glify) | natywny z `‰`/`¸` i znacznikiem | OCR, [0], 1, 209 ms; bez `‰`/`¸`, bez umlautów (OCR ich nie odtworzy) |
| ręczny czysty + pusta | MIXED, [1], 4, 684 ms | MIXED, [1], 4, 738 ms; znacznik zostaje |
| 40 pustych + podejrzana | — | OCR 0–39, 160, 23 986 ms; strona 41 pominięta, jej tekst nieużyty |
| 3 natywne / pusta + 40 natywnych | 0 / 4 rozpoznania | 0 / 4 rozpoznania (7 ms / 570 ms) — przyjęte strony bez dodatkowego OCR |

### Ryzyka

- Strona podejrzana, dla której OCR nie da użytecznego tekstu, traci tekst
  (notka „Nie udało się odczytać stron”) zamiast pokazać uszkodzony — zgodnie z
  zasadą 16c, ale to widoczna zmiana dla dokumentów z fałszywym trafieniem.
- ML Kit rozpoznaje tylko alfabet łaciński: podejrzana strona w innym piśmie
  (np. cyrylica z uszkodzeniami) prawie na pewno skończy jako nieodczytana.
- Kształt A02 odtworzony syntetycznie; zachowanie na prawdziwym `101729` i
  kolejność czytania/znaczniki pozostają otwarte w A02.
- Każda strona podejrzana kosztuje jedno OCR z budżetu 40; dokument z wieloma
  takimi stronami może pominąć późniejsze strony bez warstwy tekstu.

### QA urządzeniowe — zdane 2026-09-13

Potwierdzenie Rafaela: QA dobre. Merge bez CI GitHuba na jego prośbę (limit
minut Actions); CI do uruchomienia później.

Na buildzie z `:app:installDebug`; syntetyczne pliki `Download/ocr16d-qa-suspect.pdf`
i `Download/ocr16d-qa-budget.pdf` są już na telefonie:

132. Świeży import `ocr16d-qa-suspect.pdf` (2 strony): OCR gotowe, bez notki; w
     panelu strona 1 „Seite 1 Rechnung Beispiel GmbH”, strona 2 słowa jak
     „Gläubiger München … Gebühr” bez znaków `‰`, `¸`, `¦`.
133. Kopiowanie i udostępnianie tekstu dają ten sam tekst; wyszukiwanie „Prüfung”
     znajduje dokument.
134. Świeży import `ocr16d-qa-budget.pdf` (42 strony, OCR ok. pół minuty): notka
     „Tekst jest niepełny” / „Nierozpoznane, osiągnięto limit stron: 42”; w tekście
     tylko strona 1, bez `M¸nchen`.
135. Świeży import zwykłego PDF-a z tekstem (np. faktura): brak notki, tekst jak
     dotąd, bez widocznego spowolnienia.
136. Dokument zaimportowany przed 16d: panel i tekst bez zmian.

## 36. Raport wykonania — Slice 16 (jeden tekst przeglądarki, zamknięcie A02), 2026-09-13

Gałąź `codex/ocr-16-output-parity`, baza `main` `bb9f7781`. Zakres z §3 Slice 16;
bez zmian producenta OCR, artefaktów, schematu, wyszukiwania, Smart i stringów.

### Wykonano

- [x] `OcrNativeTextShapeInstrumentedTest` (`:data:ocr`, 8): co zwraca natywna
  ekstrakcja `PdfRenderer` dla kształtów, które decydują o czytelności, na
  syntetycznych PDF-ach.
- [x] `OcrViewerText.prepare` (`:ui:document-contract`): logika wyboru układu,
  bloków, encji, liczby słów i notki pokrycia wyjęta z composable
  `rememberOcrLayoutData`. Wyświetlany, zaznaczany, kopiowany i udostępniany
  tekst to jeden `plainText`; encje liczone są na tym samym układzie
  (`OcrTextEntityReader.read(layout)`, teraz publiczne), a nie na tekście
  sformatowanym drugi raz. Przy okazji fallback nie wykrywa już encji na
  surowym tekście, gdy układ kanoniczny jest używany.
- [x] `OcrTextViewer.kt` 552 → 503 linie (plik był ponad limitem 400 przed
  slice; nie jest plikiem `*Screen.kt`, gate go nie mierzy). Nieaktualny KDoc o
  nakładce PostScan poprawiony.
- [x] Dokumentacja: `BeamDocs_Project_Memory.md` (wpis Slice 16, nieaktualny
  opis przeglądarki z PostScan i ponowieniem).

### Charakterystyka (A065, Android 16 / API 36)

| Przypadek | Natywny tekst | Wynik ekstrakcji |
| --- | --- | --- |
| dwie kolumny rysowane wierszami | `Links Eins … Rechts Eins`, wiersz = linia | natywny, 1 blok, 2 linie |
| dwie kolumny rysowane kolumnami | kolejność strumienia | natywny, 1 blok, 4 linie |
| prawa kolumna narysowana pierwsza | prawa przed lewą | natywny, 1 blok, 4 linie |
| miękki `U+00AD` i twardy dywiz na końcu linii | oba jako `-` | natywny, linie bez `\r` |
| PL/DE przez `PdfDocument` | `Zażółć gęślą jaźń`, `Größe Straße` dokładnie | natywny |
| słowa rozdzielone tylko pozycją (`TJ`) | spacja wstawiona | (za krótka strona → OCR, niesprawdzane) |
| dwie linie w jednym `BT…ET` | rozdzielone `\r\n` | (za krótka strona) |
| dwie strony | jedna treść na stronę | (za krótkie strony) |

- Każda strona to jedna treść z `\r\n` między liniami i **bez prostokątów**
  (`bounds` puste). Bez geometrii nie da się odtworzyć kolejności kolumn ani
  odróżnić niewidocznego tekstu (`3 Tr`, 16b) od dosłownego.
- Wniosek dla A02: znaczniki `CONTROL::` i słaba kolejność czytania pochodzą z
  warstwy tekstu PDF i ekstrakcji platformy, nie z serializacji ani
  przeglądarki. W tekście przeglądarki nie ma artefaktu strukturalnego, który
  można usunąć z dowodem, więc nie dodano filtra ani zgadywania akapitów,
  dehyphenacji czy kolejności. Znaki (16d) są zamknięte syntetycznie.

### Weryfikacja

- PASS (JUnit XML): `:ui:document-contract:testDebugUnitTest` 99/99, w tym
  `OcrViewerTextTest` 6 (układ kanoniczny z pominiętą stroną, PL/DE, dosłowny
  znacznik i tekst techniczny, offsety encji i podświetlenie IBAN za brakującą
  stroną, fallback z CRLF, nieczytelny układ, brak tekstu);
  `:domain:documents:test` 286/286.
- Czerwony dowód (kopia pliku, hash przed/po zgodny): encje liczone na
  zapisanym tekście zamiast na wyświetlanym układzie → dokładnie 1 FAILED
  (offsety encji za brakującą stroną). Refaktor zachowuje zachowanie sprzed
  slice, więc stary kod nie ma czerwonego testu — testy pilnują parytetu na
  przyszłość.
- PASS na A065: `OcrNativeTextShapeInstrumentedTest` 8/8 z przypiętymi wynikami.
- PASS po ostatniej zmianie kodu: `codex_check.ps1 -Mode kotlin` (25 zadań
  `compileDebugAndroidTestKotlin`, testy jednostkowe wszystkich modułów) i
  `-Mode docs`, exit 0; `git diff --check` czysty. CI GitHuba nie uruchomione
  (`[skip ci]`, limit minut).

### Ryzyka

- Znaczniki z warstwy tekstu i kolejność kolumn zostają widoczne tak, jak je
  zwraca platforma; prawdziwy dokument `101729` nadal niesprawdzony.
- Charakterystyka tylko na API 36; PDFium w API 35 może zwracać inne separatory.
- `OcrTextEntityReader.read(layout)` jest nowym publicznym API `:domain:documents`.
- Zaznaczenie przez kilka bloków Compose łączy je `\n`, „Kopiuj wszystko” —
  `\n\n`; różni się tylko separator, słowa nie są sklejane.

### QA urządzeniowe — zdane 2026-09-13

Potwierdzenie Rafaela: QA ok. Merge bez CI GitHuba (limit minut Actions); CI do
uruchomienia później.

Na buildzie z `:app:installDebug`:

137. Detail → panel OCR dokumentu z tekstem (np. faktura): tekst, podświetlenia
     (IBAN, daty, kwoty) i liczba słów jak przed slice.
138. „Kopiuj wszystko” i wklejenie w notatce: dokładnie tekst z panelu, bloki
     rozdzielone pustą linią; „Udostępnij tekst” daje ten sam tekst.
139. Zaznaczenie fragmentu przez dwa bloki i kopiowanie: słowa nie są sklejone.
140. Dokument z niepełnym pokryciem albo skan po OCR: notka i tekst jak dotąd;
     PL i DE przy czcionce 200 %: układ panelu bez zmian.

## 37. Raport wykonania — Slice 15 (audyt końcowy), 2026-09-13

Gałąź `codex/design-final-audit`, baza `main` `1fe01508`. Slice wyłącznie
dokumentacyjny. Audyt w trybie „audit” skilla `android-ui-ux-pro` względem
`docs/design/DESIGN_CONSISTENCY_TARGET_BOARD.md`, kontraktu jakości z §1 i
aktualnego kodu. Kod rozstrzyga o stanie dzisiejszym; raporty §7–§36 są
dowodem tylko tam, gdzie kod nadal się z nimi zgadza.

### Metoda i granice dowodu

- Każdy właściciel A01–A10 z tabeli w §2 sprawdzony w kodzie na `1fe01508`
  (symbole niżej w macierzy).
- Testy: `codex_check.ps1 -Mode kotlin` na niezmienionym `main`, exit 0.
  Zadania testowe były UP-TO-DATE, więc liczby pochodzą z JUnit XML
  przebiegu z tego samego dnia na identycznym drzewie źródeł (Slice 16), a nie
  z nowego wykonania.
- Urządzenie: A065 (Android 16 / API 36). Telefon zawiera prawdziwe dokumenty:
  przy pierwszym uruchomieniu aplikacja otworzyła się na prywatnym dokumencie
  w Detail, `screencap` daje czarny obraz (`FLAG_SECURE`), a `uiautomator dump`
  przeczytał surowy tekst OCR. Pracę przerwałem, plik zrzutu usunąłem z
  telefonu; nic z jego treści nie trafiło do repozytorium ani do raportu.
  Po zgodzie Rafaela przebieg QA 141–145 wykonałem na syntetycznych PDF-ach z
  filtrowanym odczytem ekranu (sekcja niżej). Pozostałe dowody urządzeniowe to
  zapisane przebiegi QA Rafaela i testy instrumentalne z wcześniejszych slice'ów.

### Macierz A01–A10

Status: **zweryfikowane** = poprawka w kodzie, test i zdane QA urządzeniowe;
**odroczone** = z konkretnym powodem; **nieudane** = brak.

| ID | Status | Kod dziś | Dowód automatyczny | Dowód urządzeniowy | Co zostaje |
| --- | --- | --- | --- | --- | --- |
| A01 High | zweryfikowane | `postScanReviewSections` dodaje `Values` bezwarunkowo, propozycja Smart pod nimi (`PostScanReviewFormContracts.kt`) | `PostScanReviewSectionsTest` 4/4, czerwony bez poprawki (§9) | QA 141 (niżej): nazwa y 1641 → folder y 1799 → pasek propozycji y 2006 → przyciski y 2165; zapis bez otwierania arkusza dał dokument o wpisanej nazwie | — |
| A02 High | odroczone częściowo | pokrycie stron (16c), triage kodowania (16d), jeden tekst przeglądarki (`OcrViewerText.prepare`, 16) | `OcrViewerTextTest` 6/6, `OcrSourceTriagePolicyTest` 15/15; `OcrNativeTextShapeInstrumentedTest` 8/8 na A065 | QA 126–131, 132–136, 137–140 zdane | znaczniki `CONTROL::` i kolejność kolumn to warstwa tekstu PDF i ekstrakcja platformy (brak prostokątów w API 36) — bez dowodu, co usunąć, filtr nie powstał; prawdziwy `101729` niesprawdzony; charakterystyka tylko API 36 |
| A03 High | zweryfikowane | `LabelledBarLayout` (`:core:ui`): cztery kolumny → dwa rzędy → wiersze; `AppShellComponents` bez trybu icon-only | `LabelledBarLayoutTest` 11/11, `TopLevelNavigationContractTest` 15/15 | QA Rafaela 2026-09-06, tag `device-ok/2026-09-06` | — |
| A04 High | zweryfikowane z wyjątkiem | tytuł `maxLines = 2` (`HomeDocumentCard`), mierzona linia metadanych `documentMetaFitsOneLine` | `DocumentCardTest` 12/12 | §10 punkty 15–17, 19, 20 zdane 2026-09-06 | bursztynowy stan `isUnfiledAttention` (punkt 18) nieodtworzony na sprzęcie — wymaga dokumentu starszego niż trzy dni |
| A05 High | zweryfikowane | tekst `FilteredEmptyState` bez alphy; alpha 0,2 zostaje tylko na dekoracyjnej ikonie wyszukiwania bez opisu | `LightModePaletteContractTest` 15/15 (kontrast kolorów złożonych, §8: 5,9:1 i 5,7:1) | QA Slice 10 punkt 61 (pusty folder) i Slice 9 punkty 49–56 zdane | §10 punkt 14 (podpowiedź porządkowania i OCR) wyłącznie w teście, nie oglądany osobno |
| A06 Medium | zweryfikowane z wyjątkiem | pole nazwy z obramowaniem `borderSoft` → `focusedBorder`, wiersz folderu z `ChevronRight` i jednym celem (`PostScanReviewSummary`) | kompilacja i bramki; brak testu Compose w `:feature:postscan` | QA 142 (niżej): pole nad klawiaturą, stuknięcie chevronu otwiera wybór folderu, wiersz to jeden węzeł „Ordner, <nazwa>”, pusta nazwa blokuje Zapisz | kolor obramowania fokusu (punkt 5) — `FLAG_SECURE` czerni zrzut, jest tylko dowód z kodu i flaga `focused`; długa nazwa folderu (punkt 8) niesprawdzona |
| A07 Medium | zweryfikowane | arkusz Ustawień: `onDraw`, `onScan`, `onPick` (`SignatureSettingsScreen`) | `SignatureSettingsViewModelTest` 5/5, `SignatureFileWriterTest` 7/7 (§28) | QA 87–96, tag `device-ok/2026-09-10-signature` | — |
| A08 Medium | zweryfikowane | brak `WelcomeFeatureTable`; `welcomeDetailsInitiallyExpanded` | `WelcomeValueCatalogTest` 7/7; `WelcomeValueScreenInstrumentedTest` 8/8 na A065 | QA 105–112, tag `device-ok/2026-09-11-welcome` | — |
| A09 Medium | zweryfikowane z wyjątkiem | `Theme.kt` mapuje wszystkie role `surfaceContainer*`, `surfaceDim`, `surfaceBright`, `surfaceTint = Transparent` | `LightModePaletteContractTest` 15/15, `SharedSurfaceOwnershipTest` 3/3 | dialogi i snackbary w obu motywach (QA 79, 83), arkusz podpisu (QA 95), Backup (QA 120); selektory daty i godziny przypomnień na A065 w teście komponentu (QA 144, niżej) | menu importu w powłoce (punkt 13) nieoglądane |
| A10 Medium | zweryfikowane | `pdfCopiesExpanded` przez `rememberSaveable { false }`, zwinięte podsumowanie z `BackupPdfCopiesSummary` | `BackupPdfCopiesSummaryTest` 9/9; testy urządzeniowe 48/48 w 8 językach (§31) | QA 113–120 z smoke czterech operacji, tag `device-ok/2026-09-13-backup-disclosure` | — |

Żadne ustalenie nie jest „nieudane”. Żadne odroczone nie jest oznaczone jako
naprawione.

### Kontrakt jakości (§1) i tablica

| Obszar | Wynik | Dowód / co zostaje |
| --- | --- | --- |
| Hierarchia | spełnione tam, gdzie sprawdzone | jedna akcja główna: Skanuj w powłoce (1a), Zapisz w PostScan (5, urządzenie otwarte), pusty Start z własnym Skanuj (10) |
| Typografia | spełnione | brak lokalnego zmniejszania; etykiety zawijają się (1a, 2, 6, 16a) |
| Odstępy | odchylenie świadome | Detail 20 dp, PostScan adaptacyjne 16 dp (§19) — decyzja o kolumnie Detail, nierozstrzygnięta |
| Kształty i powierzchnie | spełnione | jeden promień tacy PDF (`PdfWorkspaceMetrics`), jeden właściciel arkusza, dialogu, menu i snackbara (`SharedSurfaceOwnershipTest`) |
| Obramowania | niewykonane | przegląd 51 dekoracyjnych obramowań w 37 plikach odłożony w §8; część jest nośna (`OrganizationHint` 1,04:1) |
| Kontrast | spełnione dla jasnego motywu w teście | ciemny motyw bez własnej asercji — §8 i §27 podają pomiary, nie bramkę |
| Interakcja | spełnione tam, gdzie sprawdzone | 48 dp w paskach i wierszach Ustawień (§31); import w powłoce przez długie przytrzymanie ma widoczne alternatywy (wejście na Start, pusty stan, akcja dostępności) |
| Adaptacja | częściowo | PL/DE 150/200 % sprawdzone w większości slice'ów; podgląd Detail w poziomie odłożony (§6); podniesiona gęstość sprawdzona tylko w Slice 18 (Slice 7 zmieniał szerokość, nie gęstość) |
| Informacja zwrotna | niespełnione dla ciężkiego importu | nakładka przygotowania przeglądu zdejmuje się wyłącznie sygnałem `finalReady`, a Back jest wtedy połykany; stan „trwa długo” istnieje, wyjścia awaryjnego nie ma. Zaobserwowane w QA: ponad 7 minut bez wyjścia (ustalenie niżej) |

Tablica: wiersz „OCR output” wymieniał narzędzie ponowienia, które 16a usunął —
poprawione w tym slice. Pozostałe wiersze odpowiadają kodowi.

### Obsługa jedną ręką

Na podstawie położenia w kodzie i zapisanych przebiegów, nie ze statycznej
klatki: nawigacja i Skanuj w dolnym pasku (QA 1a); Więcej w dolnym doku
Detail (QA 37–40); Podpisz w tym samym doku (QA 37–40, 97–104); Zapisz w
dolnym pasku PostScan (QA 141 i 143: y 2128–2254 przy 100 %, przy 150 % i
200 % na górze stosu). Import
jedną ręką prowadzi przez długie przytrzymanie Skanuj albo przez wejście u góry
Startu — w pomiarze zasięgu kciuka niesprawdzone. Wejście do podpisu w
Ustawieniach nie było mierzone pod tym kątem.

### Ustalenia audytu

- **Średnie — luka dowodowa w podglądzie PDF.** Wspólny podgląd (3b, 4a, 4b:
  §10 punkty 23–36) wszedł na `main` bez przebiegu swoich kryteriów na
  telefonie. Luka dla ekranu potwierdzenia po skanie (A01, A06) jest zamknięta
  przebiegiem QA 141–143 niżej; `:feature:postscan` nadal nie ma testów Compose.
- **Średnie — czerwony test urządzeniowy przekazania strony.** Dwa przypadki
  `PdfWorkspacePageRequestInstrumentedTest` są czerwone na A065 od
  2026-09-10 (§23), także przy starym `targetSdk`. Dotyczą mechanizmu, którego
  wymaga punkt 32 (strona 3 po zapisie). Istniejący problem, nie tego slice'u.
  **Rozstrzygnięte 2026-09-14 — wada testu, nie pagera.** Test podawał tylko
  `onVisiblePageChanged`, a `PdfWorkspaceCallbacks` domyślnie kieruje tam
  też `onPageNeedsRender`. Strony bez wpisu w `slots` są `Empty` i proszą o
  render, więc `reportedPages` mieszało prośby o render ze zgłoszeniami strony.
  Każdy host produkcyjny podaje oba callbacki osobno. Po rozdzieleniu:
  `:ui:pdf-viewer` 7/7 na A065 w pionie, bez obrotu w logcacie. Wcześniejsze
  przebiegi (09-10 i pierwszy z 09-14) szły w poziomie: aktywność testowa
  obracała się z czujnika, choć ekran startowy był w pionie — stąd też
  chwilowo czerwone testy geometrii tacy (`was:<411.42856>`).
- **Niskie — sprzeczność w `BeamDocs_UI_System.md`.** Tabela etykiet wymaga
  `Przenieś do folderu` także dla akcji zbiorczych, a opis trybu zaznaczania
  i zasób `bulk_action_move` mówią `Przenieś`. Otwarte od §13; wybór należy do
  Rafaela (tekst i lokalizacja), więc nie ruszałem.
  **Rozstrzygnięte 2026-09-14** (decyzja Rafaela): polski zasób brzmi
  `Przenieś do folderu`, jak pozostałe siedem języków; `BeamDocs_UI_System.md`
  i `BeamDocs_App_Flow.md` poprawione. Pomiar tymczasowym testem
  instrumentalnym na A065 (`BulkActionBar` w stałej szerokości 320/360/411 dp,
  skala 1,0/1,3/1,5/2,0, PL/DE/EN): układ PL bez zmiany w żadnym z 12
  przypadków, etykieta najwyżej w 2 liniach, wysokość paska PL po zmianie nie
  przekracza DE w tej samej konfiguracji (np. 360 dp: 93,3/106,7/115,8/196,6 dp
  wobec DE 93,3/106,7/190,1/196,6 dp; przed zmianą PL 78,5/85,7/91,8/196,6 dp).
  Test usunięty po pomiarze; QA całego ekranu w PL nieuruchomione.
- **Niskie — tytuł Detail.** `DocumentDetailTitle` ma jedną linię z
  `MiddleEllipsis`. Reguła dwóch linii ze Slice 7 dotyczy kart, tablica nie
  określa tytułu paska Detail; bez zmiany, do świadomej decyzji.

Nie zmieniać: jednej ramki dialogów i snackbara, mierzonych pasków z
etykietami (powłoka, zaznaczanie, dok Detail, panel OCR), wspólnej karty
dokumentu, jednej tacy podglądu PDF, rozwinięcia w Backup i powitaniu,
braku ręcznego „Ponów OCR”.

Gotowość: **wymaga pracy** — importu ciężkiego PDF-a bez wyjścia i brakujących
dowodów urządzeniowych dla podglądu PDF. Wada układu przycisków PostScan z
QA 143 jest poprawiona w tym slice. Ocena 7/10; ocena nie zastępuje dowodów z
macierzy.

### Kontrole niewykonane

- Syntetyczne reprodukcje na urządzeniu poza QA 141–145.
- §10 punkt 5 (kolor obramowania fokusu), 8 (długa nazwa folderu), 12–14
  (arkusze Slice 1, menu importu, podpowiedzi listy), 18 (część), 21 (Foldery),
  23 (3b), 24–29 (4a), 30–36 (4b, w tym 32 nieosiągalny przez import); §32
  punkty 121–125 (16a).
- Punkt 143 w PL i pozostałych językach na telefonie; skan aparatem.
- TalkBack „na ucho” dla ekranów bez zapisanego przebiegu TalkBack.
- Asercja kontrastu ciemnego motywu; API 35; czytanie es/fr/it/nl/pt przez
  native speakera.
- `-Mode ui` — slice nie zmienia kodu ani zasobów.
- CI GitHuba (`[skip ci]`, limit minut do ok. 2026-09-27).

### QA urządzeniowe 141–145 — wykonane przez agenta 2026-09-13

Na prośbę Rafaela („możesz sprawdzić sam”). A065, Android 16, język urządzenia
niemiecki, ciemny motyw systemu. Tylko syntetyczne PDF-y `AuditQA_*.pdf`
wgrane do `Download`: jednostronicowa faktura jako sam obraz (OCR i propozycja
Smart), pięć stron z tekstem natywnym, trzynaście ciężkich stron obrazu.
Stan ekranu czytany z `uiautomator dump` przez filtr, który wypisuje tylko
etykiety interfejsu i nazwy `AuditQA`; `screencap` jest czarny (`FLAG_SECURE`).
Filtr raz przepuścił nazwę istniejącego folderu w transkrypcji sesji; nie ma
jej w repozytorium ani w tym raporcie.

141. **Zaliczone.** Import faktury, przegląd przed końcem OCR: nazwa (y 1641),
     folder (y 1799), pasek „Vorgeschlagener Dokumentname” (y 2006), przyciski
     (y 2165). Pole zmienione na `AuditQAWlasna`, zapis bez otwierania arkusza
     (`postscan.event.saved`) — karta na Start nosi wpisaną nazwę. Informacja
     o nienaruszonym oryginale ostatnia, nad przyciskami (punkty 4, 9, 10).
142. **Zaliczone z wyjątkiem koloru.** Pole nazwy z fokusem przesuwa się nad
     klawiaturę (y 1088–1214, `mInputShown=true`). Stuknięcie w chevron wiersza
     folderu otwiera „Ordner auswählen”; wiersz ma jeden węzeł „Ordner,
     <nazwa>”. Pusta nazwa: „Der Name darf nicht leer sein.” i Zapisz
     `enabled=false`, po wpisaniu `enabled=true` (punkty 3, 6, 7). Kolor
     obramowania fokusu niewidoczny na zrzucie.
143. **Niezaliczone przed poprawką, zaliczone po niej** (DE). Przed: przy 150 %
     przyciski w rzędzie, „Dokument speichern” w dwóch liniach (166 px), Zapisz
     208 px wysokości, Odrzuć 126 px. Po poprawce (niżej): 100 % rząd, obie
     etykiety w jednej linii, po 482 px szerokości i 12 dp odstępu; 150 % i
     200 % spiętrzone, Zapisz nad Odrzuć, pełna szerokość, 32 px (12 dp)
     odstępu, etykieta w jednej linii. PL i pozostałe języki nieuruchomione na
     telefonie; reguła jest mierzona, nie zależy od języka.
144. **Zaliczone w teście komponentu.** Selektory w aplikacji dziedziczą
     `FLAG_SECURE` (brak `securePolicy`, domyślnie `Inherit`), więc zrzut z
     aplikacji jest czarny. Tymczasowy test instrumentalny w `:feature:document`
     (nie w repozytorium, usunięty po przebiegu) wyrenderował
     `ReminderDatePickerDialog` i `ReminderTimePickerDialog` w `ScannerAppTheme`
     i odczytał dominujący kolor dialogu, 4/4 na A065: jasny `#E8EDF3`, ciemny
     `#27334A` (`SurfaceRaised`, rola `surfaceContainerHigh`), tarcza godziny
     `#DDE3EA` / `#33415C` (`SurfaceHighest`), akcent `Primary`. Bez lawendy
     Material (`#ECE6F0` / `#2B2930`). W aplikacji otwarcie i anulowanie
     selektora daty w arkuszu przypomnienia działa; przypomnienie nie zostało
     zapisane.
145. **Nieosiągalne przez import.** Sesja importu przechodzi w `Finalizing` po
     45 ms od `ReadyForReview` (log `postscan_session.ui_state`); w
     `Finalizing` ekran nie ma licznika stron ani przewijania (tabela 4a), a mały
     PDF wchodzi od razu jako `Finalized` z `handoff_preview_ready page=0`.
     Przekazanie strony 3 nie ma więc okna do sprawdzenia przez import; ścieżka
     skanu wymaga aparatu i nie była uruchamiana. Punkt 32 z §10 zostaje otwarty.

### Poprawka po QA — przyciski Zapisz/Odrzuć (punkt 143)

- Slice 5 wymaga spiętrzenia, „gdy etykiety się nie mieszczą”; kod spiętrzał
  tylko według `BeamUi.adaptivePolicyFor` (skala czcionki od 1,7 lub szerokość
  poniżej 320 dp). `SaveActions` mierzy teraz etykiety (`rememberTextMeasurer`,
  styl przycisku, dłuższa z „Zapisz” i „Zapisywanie”) i spiętrza również,
  gdy `beamLabelledBarLayoutFor` — ta sama reguła co powłoka i dok Detail — nie
  daje jednego rzędu. Czysta funkcja `postScanActionsStacked`.
- `SaveActionsLayoutTest` (JVM, 4): obie etykiety mieszczą się → rząd;
  zawinięta etykieta Zapisz → stos; długa etykieta Odrzuć → stos; polityka skali
  nadal spiętrza sama. Na starej regule (tylko polityka) dokładnie 2 z 4
  FAILED; plik przywrócony.

### Nowe ustalenie z przebiegu

- **Wysokie — import ciężkiego PDF-a bez wyjścia.** `AuditQA_Gross.pdf`
  (38 MB, 13 stron obrazu z szumem, poniżej limitu 50 MB) został na ekranie
  „PDF wird zur Prüfung vorbereitet…” ponad 7 minut (16:54:47 → 17:02:06), proces
  przy ok. 160 % CPU, bufor logu zalany `Waiting for a blocking GC Alloc`
  (~4800 wpisów). Back nie działa: `ShellBackHandlers`
  (`AppShellEffects.kt`) połyka go, dopóki `scanFlow.active` albo
  `preparingReviewTransition`, a nakładka czeka tylko na `finalReady`
  (`ScanFlowEffects`), bez limitu czasu. Wyjście dało dopiero zabicie procesu
  (instalacja buildu). Dokument jest skrajny (szum nie kompresuje się), więc
  próg dla prawdziwych skanów jest nieznany; przyczyna (pętla alokacji) nie jest
  ustalona — potrzebny osobny slice z profilem, nie zgadywanie.

### Opis zmiany końcowej planu

Plan dostarczył: mapowanie ról powierzchni i jednego właściciela arkuszy,
dialogów, menu i snackbarów (1, 14); powłokę z etykietami i osobnym Skanuj
(1a); czytelne zaznaczanie (2); jeden moduł i wygląd podglądu PDF, pełny
podgląd po skanie z przekazaniem strony (3–4b); widoczne wartości zapisu i pola
PostScan (5); dok Detail z etykietami (6); jedną kartę dokumentu (7);
sortowanie brakujących dat (8); jedno pole wyszukiwania (9); pusty Start (10);
Foldery (11); przypomnienia (12); Ustawienia (13); OCR bez ręcznego ponowienia,
z pokryciem stron, triage kodowania i jednym tekstem przeglądarki (16–16d);
rysowanie podpisu w Ustawieniach i chwytanie podpisu (17, 17b); krótsze
powitanie (18); rozwinięcie kopii PDF w Backup (19). Bez nowych uprawnień,
migracji schematu, przetwarzania w chmurze i zmian billing.

### Pliki

- `docs/codex/DESIGN_CONSISTENCY_PLAN.md` — nagłówek statusu, wstęp §3,
  statusy 16a–16d, status Slice 15, ten raport.
- `docs/design/DESIGN_CONSISTENCY_TARGET_BOARD.md` — wiersz OCR bez ponowienia,
  z notką pokrycia.
- `BeamDocs_Project_Memory.md` — wpis Slice 15 i reguła przycisków PostScan.
- `BeamDocs_UI_System.md` — przyciski Zapisz/Odrzuć korzystają z mierzonej
  reguły pasków z etykietami.
- `feature/postscan/.../components/SaveActions.kt` — mierzone spiętrzenie
  (`postScanActionsStacked`).
- `feature/postscan/.../components/SaveActionsLayoutTest.kt` — nowy test JVM.
- `core/ui/.../layout/LabelledBarLayout.kt` — KDoc wymienia trzech
  użytkowników reguły.
