# BeamDocs — Design Consistency Plan

**Status:** specification agreed, not implemented. No repository code changed yet.
**Decision owner:** Rafael.
**Written:** 2026-09-04, after a code-assisted review of two earlier drafts.
**Branches:** `codex/design-foundations` → `codex/design-pdf` → `codex/design-screens`.

This document supersedes the two earlier conversational drafts of the design
consistency plan. It does not supersede whole owner documents: where a single
decision below replaces an existing one, Slice 0 records that `supersedes` in the
owning document and nowhere else.

Claims about current behavior in §2 were checked against the code on 2026-09-04
and carry `file:line`. Everything else is intent.

The two are read differently. **The code decides what the app does today**: if a
§2 statement no longer matches the source, the statement is stale and gets
corrected — a plan written from a plan is how two QA-matrix claims once survived
review and died on device. **Target behavior comes from Rafael's decisions and
the owner documents**, in the authority order `AGENTS.md` defines. A deliberate
change is supposed to differ from the current implementation; finding that
difference is never a reason to withdraw an approved decision.

---

## 1. Final decisions

- **The bottom navigation stays exactly as it is:** a floating pill with four
  tabs and a separate round scan button on the right. Geometry, active-tab
  treatment, label policy and scanner visibility rules are unchanged. The full
  bar with a "Skanuj" button above it and the 2×2 navigation variant are both
  withdrawn.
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
- PostScan gets equally sized "Odrzuć" and "Zapisz" buttons.
- Settings changes the *appearance* of the Pro card and **leaves its copy,
  buttons and behavior untouched**. Monetization is a separate plan
  (`docs/design/MONETIZATION_REDESIGN_PLAN.md`) and is not implemented here.
- Save, discard, OCR, signing, reminder, privacy and permission behavior is
  unchanged.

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

## 3. Slices

Every slice ends with a scope check, its own verification and its own commit.
Later slices build on components delivered earlier.

### Slice 0 — specification, current state, plan relationships

- Save this plan as `docs/codex/DESIGN_CONSISTENCY_PLAN.md`, add it to
  `docs/README.md`, and keep implementation status in it.
- Compare the current screens against the supplied screenshots so work already
  present in code is not redone.
- Produce one target board: Home, Folders, Settings, Detail, PostScan and
  selection, with the states that matter.
- In `BeamDocs_UI_System.md` and `BeamDocs_App_Flow.md`, name explicitly which
  earlier decisions this plan replaces. Cross-link the colliding plans
  (`VISUAL_NORM_ROLLOUT_PLAN.md`, `SETTINGS_IA_PLAN.md`,
  `FOLDERS_REDESIGN_PLAN.md`, `UX_AUDIT_FOLLOWUP_PLAN.md`). Do **not** mark whole
  documents superseded when their remaining decisions still hold.
- Settle the correction that blocks Phase C of `DESIGN_CLEANUP_IMPLEMENTATION_PLAN.md`:
  confirm it is satisfied, or fold the missing fixes into Slice 1 before any
  palette or shape change.
- Keep the Settings IA work closed and the monetization plan separate.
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
- Do not touch the bottom navigation's own appearance tokens.
- Check every consumer of each changed component.

**Done when:** both themes are consistent and there is no regression in contrast,
headers or navigation.

### Slice 2 — a legible selection mode

- Extract from the app shell only what the touched code needs to satisfy the size
  rules. Do not rebuild navigation.
- Extend the existing `BulkActionBar`: tonal sage background, the caption
  "Działania na zaznaczonych", and the actions "Przenieś", "Udostępnij", "Usuń".
- Red accent for delete only. Every action keeps its icon, its label and a
  minimum 48 dp touch target.
- **This replaces the current layout policy, it does not layer on top of it.**
  Today the bar measures labels with `softWrap = false` and assumes a single row.
  The new rule is: wrap labels first; if three columns still do not fit, switch to
  three vertical rows with the icon beside the text. Never shrink the type, never
  hide the labels. Update the existing layout tests in the same commit.
- The normal bottom navigation keeps its own label policy unchanged.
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

**Done when:** the mode is recognizable after the animation ends, and the normal
bottom navigation is visually unchanged.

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
(`feature/document/.../viewer/PdfViewerRoute.kt:89`) and navigation routes are a
protected area, so an optional initial-page argument needs Rafael's approval
first. Until then, leaving PostScan opens the document at its normal first page.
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

### Slice 5 — PostScan form and buttons

- The name field looks unambiguously editable; the folder choice gets a visible
  interaction affordance.
- The current name and folder stay visible even when a Smart suggestion exists.
- The suggestion is a separate entry into the existing review; it is never
  auto-applied and never overwrites a manual choice.
- "Odrzuć" and "Zapisz": equal widths, at least 48 dp tall, 12 dp apart.
- "Odrzuć" is red text on a soft red fill; "Zapisz" is a sage fill.
- When the labels do not fit, the buttons stack vertically.
- Keep the local-copy notice on import and the existing discard flow.

**Done when:** editing is unambiguous and the buttons stay proportionate at normal
and large font scales.

### Slice 6 — Detail tidy-up

- The bottom dock carries "Udostępnij", "Podpisz", "Przypomnij".
- Everything else moves into one top-bar menu; the duplicated "Więcej" entry at
  the bottom is removed.
- Unify the framing of the OCR text entry point.
- Labels wrap and the layout adapts at large font scales.

**Done when:** every existing action is still reachable and the preview stays the
dominant element.

### Slice 7 — one document card

- One visual contract for the card across Home, folders, favorites, search
  results and reminders.
- Title up to two lines with a trailing ellipsis.
- Metadata: `z dnia [data] · 5 stron`; without a document date,
  `Dodano [data] · 5 stron`.
- Keep the existing `d. MMM yyyy` format and its localization. Do not touch file
  names or stored date values.
- When the metadata does not fit, move the page count to a second line rather
  than truncating the date.
- Reduce the folder chip to calm information with an icon — but
  **`isUnfiledAttention` survives**. It marks a document unfiled for three days
  or more, which is a document state, not decoration; keep the condition and the
  amber signal next to the folder information even if the marker's shape is
  simplified. Reminder, signature and favorite markers keep legible meaning.

**Done when:** long names and dates stay readable on every list. This commit
changes no sorting.

### Slice 8 — sorting logic and missing dates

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

### Slice 9 — search

- Unify the active field, clearing the query and closing search.
- Remove duplicated headers and excess spacing.
- Keep the search scope and filters.
- Check the keyboard, Back, the no-results state and opening a document.

**Done when:** search looks consistent and means exactly what it meant before.

### Slice 10 — Home and the empty state

- Simplify the empty screen: a compact document motif, a short message, scan and
  import.
- Remove the large glow and the decorative "PDF Ready" badge. That removal
  includes the resources: delete `empty_welcome_badge_format` (which is the
  repo's only `translatable="false"` key) and `empty_welcome_badge_status`, plus
  their occurrences in every locale. Respect `translatable="false"` in the
  string gates and do not invent translations for a key being deleted.
- Keep the current rules for local empty-state actions and for scanner visibility
  in the bottom navigation; do not create two competing scan buttons.
- The filled state uses the shared cards and the reminder summary.

**Done when:** the empty and filled Home share one character and the path to
adding a document is obvious.

### Slice 11 — Folders

- Header "Foldery"; drop the redundant "Twoje foldery".
- Put folder creation next to the header and simplify row framing.
- Show the "Przypięte" / "Pozostałe" split only when it is needed.
- Give "Bez folderu" and "Przypomnienia" one calm shortcut style with no
  decorative borders.
- At large font scales the shortcuts collapse to a single column.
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
- Remove the amber dot that marks the mere existence of future reminders on the
  Folders shortcut (`FolderHubSort.kt:55`). This is a different signal from
  `isUnfiledAttention`, which stays, and from the overdue signals, which stay.
- Reuse the existing state computation; do not touch schedules or notifications.

**Done when:** counts, due dates and states mean the same thing on Home, on the
card and in the reminder list.

### Slice 13 — Settings

- Keep the delivered information architecture; refine the hierarchy of the
  existing groups and subsections.
- Tonal surfaces without outer borders, quieter dividers, simpler icons.
- Reduce the visual dominance of the Pro card **while leaving its copy and
  behavior exactly as they are** — the 60-document texts belong to the
  monetization plan, which replaces the capacity model with feature gates and is
  a separate task.
- Treat the app version as secondary information.
- Unify the framing of the subpages without rebuilding security, backup or
  purchase flows.

**Done when:** Settings matches the other screens, without redoing the closed IA
work and without implementing monetization.

### Slice 14 — messages, menus and clean-up

- Unify menus, snackbars, sheets and dialogs through the shared tokens.
- Calm the success messages; keep errors and destructive confirmations legible.
- Check positioning above both the normal navigation and the selection bar.
- Delete superseded components and unused resources.

**Done when:** no leftovers of the old framing remain in the affected flows.

### Slice 15 — final audit

- Audit with the design skill against the Slice 0 board.
- Fix the inconsistencies found, within the plan's scope.
- Record results, slice status and owner-document updates.
- Write the final change description and name every check that was not run.

**Done when:** the evidence is complete and the limitations are explicit.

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
- No database migration, no new permission, no change to the stored document
  format.
- A size violation in a touched file is resolved with the minimum extraction the
  rules require. No new exceptions, no raised baselines, no disabled gates to
  hide a regression.
- Tests that describe a deliberately changed interface are updated in the same
  slice as the change.
- New or changed strings keep all eight locales complete, and ownership between
  `:app` and `:core:ui` stays explicit.

---

## 5. Verification and delivery

**Every slice:** scope and size check, `git diff --check`, the relevant
compilation, unit tests for changed logic, and a visual comparison where UI
changed.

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
  widths.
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

Animation and preview continuity are checked on a device or from a recording. A
missing device or release configuration is reported as a check not run, never as
a pass.

**Delivery in three stacked PRs:**

1. `codex/design-foundations` — slices 0–2.
2. `codex/design-pdf` — slices 3, 3b, 4a, 4b, 5 and 6, based on the first branch.
3. `codex/design-screens` — slices 7–15, based on the second branch.

Each PR shows the diff against the previous stage; each verified slice is its own
commit. Sorting stays separate from card appearance. A stacked PR is retargeted
to `main` before merging. Nothing is merged into `main` without Rafael's review.

---

## 6. Open decisions

One item, and the plan is executable without it.

- **Carrying the page index out of PostScan.** Slice 4b keeps the visible page
  across the staging → saved-document swap inside PostScan. Handing that index to
  Detail or the full-screen viewer would need an optional initial-page argument
  on the document workspace route, and navigation routes are a protected area.
  Until Rafael approves that argument, leaving PostScan opens the document at its
  normal first page.
