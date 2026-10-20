# BeamDocs - Project Memory

Last updated: 2026-08-30

This file is the short operational memory for agents working in the BeamDocs
repo. It should stay compact. Use:

- `BeamDocs_Roadmap.md` for phase sequencing and broader roadmap context.
- `BeamDocs_App_Flow.md` when navigation or workflow behavior is relevant.
- `BeamDocs_UI_System.md` for UI scale, spacing, typography, component
  discipline, motion, accessibility and layout QA expectations.
- `BeamDocs_Security_Privacy_Architecture.md` for threat model, sensitive data
  boundaries, storage/OCR/export/share/backup/encryption/App Lock constraints
  and security release gates.
- `BeamDocs_Development_Rules.md` for daily Kotlin/Compose/data/privacy
  implementation rules and verification choices.
- Git history for detailed historical implementation notes.

Do not write every update everywhere:
- Small fixes normally need only code changes and a commit; see the Git
  Discipline section of `AGENTS.md` for when an agent commits on its own.
- Meaningful product, behavior, UX or technical decisions belong in this file.
- Reusable UI-system decisions belong in `BeamDocs_UI_System.md`.
- Security/privacy architecture decisions belong in
  `BeamDocs_Security_Privacy_Architecture.md`.
- Reusable engineering discipline belongs in `BeamDocs_Development_Rules.md`.
- Workflow/navigation changes belong in `BeamDocs_App_Flow.md`.
- Sequencing, phase or epic priority changes belong in `BeamDocs_Roadmap.md`.
- Active task status, QA notes and release checklists belong in the relevant
  repository plan or `docs/qa/` unless Rafael explicitly asks to synchronize an
  external board.

## Product Baseline

BeamDocs is a private, local-first Android PDF scanner for everyday documents:
invoices, receipts, contracts, tax documents, housing letters, bank documents,
insurance paperwork, notes and similar personal paperwork.

Core promise:
- Fast scan/import to local PDF.
- Private by default; document files, OCR and Smart Organization stay on device.
- OCR and organization are useful, honest and local.
- Free stays useful.
- Free includes every existing app feature and up to 60 committed documents.
  Pro changes only capacity: unlimited committed documents.
- First launch may show an informational `Poznaj BeamDocs` value screen before
  Start. It explains local-first privacy, core features and the Free/Pro model;
  App Lock still wins first, the flag is saved only after the deliberate CTA,
  and the screen must not start purchase or Google Play Billing work.

Main loop:

```text
Home -> Scan/Import -> PostScanReview -> Save -> List/Detail/Sign
```

Current product decisions:

### Cross-cutting rules

- A redesign plan is an implementation reference, not a standing override.
  Promote accepted product, flow and UI decisions to this file,
  `BeamDocs_App_Flow.md` or `BeamDocs_UI_System.md` before treating them as
  current. Existing production code may lag the documented target until the
  relevant slice lands.
- Do not tie behavior to localized UI strings. Use stable keys/IDs.

### Shell and navigation

- Redesign terminology is standardized for user-facing copy: bottom navigation
  destination labels are `Start`, `Foldery`, `Ulubione` and `Ustawienia`.
  `Skanuj` remains the separate shell action label/semantics rather than a
  destination/tab. Document metadata labels are `Nazwa dokumentu` and `Folder`.
  Use route/code names such as `Home`, `Folders` or `Settings` only when
  referring to existing implementation identifiers.
- The Foldery bottom navigation label remains the destination name
  (`Foldery`/`Ordner`/`Folders`). The German Foldery root screen header also
  uses `Ordner`. The accepted 2026-09-06 Foldery polish supersedes the earlier
  Polish/English `Organizuj`/`Organize` exception: the root now uses the same
  localized destination label. Folder shortcut counts are visible; their mere
  existence does not show an amber attention dot. UI details belong to the
  dated Foldery decision in `BeamDocs_UI_System.md`.
- The primary shell action opens ML Kit Scanner directly. The bottom shell
  target is four selectable destinations in a floating nav pill plus one
  separate right-side Scan action button. `Start`, `Foldery`, `Ulubione` and
  `Ustawienia` are selectable destinations; `Skanuj` is a button in the shell,
  not a route and not a selected tab. Tapping `Skanuj` starts the normal ML Kit
  scan immediately. Long-press opens an anchored import menu; it must not launch
  the SAF picker directly. The menu exposes `Importuj PDF`, and the picker
  starts only after the user taps that menu item.
- Bottom shell state is now modeled explicitly in app navigation. `BottomShellState`
  separates `visible`, `scanEnabled` and `selectedDestination`; `ShellPresentation`
  distinguishes top-level, nested-with-shell and task-fullscreen routes; and
  `DocumentListOrigin` carries whether shared document lists came from Start,
  Foldery or Ulubione. Scan and Import use the same document-acquisition
  in-progress guard so scanner/import handoff can disable actions without
  changing shell selection.
- The bottom shell component now renders four top-level destinations in a
  floating nav pill with `Skanuj` as a separate right-side primary action
  button wired to the existing ML Kit scan start path, not a route or tab. The
  anchored import menu is part of that Scan action; the import coach mark
  remains a later shell slice.
- **2026-09-24 navigation rail in landscape (fixed shell stage 6):** in a
  wide window of compact height (`isWideCompactHeightWindow`, shared with
  Detail's side dock) the four tabs stand in a start-edge rail headed by Scan
  instead of the bottom shell, so content keeps the full height. Same routes,
  tab order, Scan gating and import menu; selection swaps the rail to
  Share/Move/More without moving content. Device QA passed on A065. Contract:
  UI System top entry.
- **2026-09-24 fixed shell (accepted direction, pending implementation):** Start
  and the shell move to a stable frame - fixed opaque Start header outside the
  list, full-width opaque bottom shell (Scan row above four labelled tabs,
  icon-only selection indicator), content ending above the measured shell, no
  edge fades. It supersedes, as the target, the floating nav pill, the
  2026-09-15/18 bottom and 2026-09-23 top edge fades and content under the
  shell; the older entries stay the implemented baseline until stages 1-2
  land. Stage 1 landed 2026-09-24: the Start header is the inner Scaffold
  `topBar` (`HomeTopBar`), the pinned pill, its placeholder and the top fade
  are gone. Stage 2 landed 2026-09-24 (device QA pending): every shell consumer
  ends above the measured slot (`TopLevelDestination`, which also consumes the
  shell padding as insets), lists keep only the 24 dp end gap, the bottom fade
  and `BeamEdgeFade` are gone, after Rafael's device QA the slot holds only the
  tabs on the page background under one hairline, and Scan floats above them
  as the Scaffold's action (lists scroll under it and end 88 dp above the tabs,
  superseding "Scan never covers a card"); the band shows only while a layer
  is on screen, tabs carry the indicator around the icon, and the
  shell snackbar clears the layer on screen. Full-screen search keeps the slot
  height (no list jump on close) and paints no band. Cards stay unchanged in this scope; a lighter-card vs card-less list
  comparison is a later decision for Rafael. Plan, stage status and the
  Scaffold/insets strategy: `docs/codex/FIXED_SHELL_PREMIUM_POLISH_PLAN.md`.
- **2026-09-06 design-consistency target, pending implementation:** the shell
  must visibly label all four destinations in its normal composition; an
  icon-only destination fallback is superseded. Slice 1a owns the measured,
  all-labelled narrow/large-text fallback and must preserve the existing route,
  selected-origin and Scan/import contracts. The synthetic visual states and
  QA matrix live in `docs/design/DESIGN_CONSISTENCY_TARGET_BOARD.md`; the
  delivery plan is `docs/codex/DESIGN_CONSISTENCY_PLAN.md`. This does not
  reopen the closed Settings root IA, current entitlement model or any
  privacy/security behavior.

### Launch, startup and performance

- **2026-10-13 cold start reveals a ready Start (Rafael, 2026-10-12/13;
  plan `docs/codex/COLD_START_REVEAL_PLAN.md`, closed):** a cold start shows
  the system splash and lifts it on a Start that is already at rest - list,
  first-screen thumbnails, header actions, bottom navigation and Scan - instead
  of a blank shell, a default "empty Start" and a list that fills in. The
  splash is a view held over the content (`setOnExitAnimationListener`), not a
  keep-on-screen condition, because that condition withholds the draws Compose
  needs to lay out the result. One owner decides when it lifts:
  `StartupRevealGate` in `:app` (`navigation/StartupReveal.kt`); the list
  screens report readiness through `DocumentsStartupReveal` in
  `:ui:document-contract`. Caps, from the first statement of `onCreate`: 900 ms
  (`STARTUP_REVEAL_CAP_MILLIS`), and 3000 ms while App Lock and the welcome flag
  are still unknown, because before that there is only a blank shell to show
  (`STARTUP_REVEAL_STARTUP_STATE_CAP_MILLIS`, Rafael's call after a 2.35 s
  first start after install). Measured on A065: release reveal 515.6 ms
  median from `launching:` against 499.4 ms for the settled Start of the
  same-afternoon baseline; accepted. In debug the first-screen thumbnails were
  ~+870-970 ms from `onCreate`, so most debug starts lifted on the cap until the
  home preview resolved its thumbnails before the first emission (wait capped
  at 100 ms, `PREVIEW_THUMBNAIL_WAIT_MILLIS`; READY 10/10 in debug).
  Semantics: `Displayed`/TTID now sits near the reveal on purpose, and
  `reportFullyDrawn` (`ReportDrawnWhen { !gate.holding }`) marks the reveal, so
  TTFD is the reveal; compare TTFD and `documents.settled`, not TTID with the
  pre-2026-10-12 baseline. `StartupTimingMetric.timeToFullDisplayMs` starts at
  `launchingActivity`, ~30 ms before `launching:`. On Android 12+ one light band
  sweeps the splash logo (160-1000 ms, `splash_logo_animated`); the splash still
  lifts at readiness, mid-sweep in release (Rafael, 2026-10-13). Flow:
  `BeamDocs_App_Flow.md`, Cold Start Reveal; states: `BeamDocs_UI_System.md`.
- **2026-10-15 logo fits the icon safe zone (Rafael picked variant C):** the
  launcher icon and the splash draw one vector, `splash_logo`, whose `fit`
  group scales the traced logo by 0.806 into the 33-unit safe zone, so no mask
  cuts the beam tip. The launcher PNG art is gone; the icon is
  `splash_logo` on `@color/splash_icon_background`. `SplashLogoResourcesTest`
  checks the safe zone. The themed (monochrome) icon is a separate, older
  shape and is unchanged.
- Startup/preview/share performance Stage 1 from 2026-06-18 is implemented as
  a low-risk architecture cleanup. `ShareManager` is a Hilt singleton resolved
  through a shared UI helper instead of being manually created in composables,
  while preserving prepared-share TTL, in-flight dedupe and lifecycle cleanup.
  Home/list `DocumentsViewModel` no longer runs thumbnail repair directly
  during init; it only enqueues a unique `KEEP` WorkManager repair job.
  Encrypted thumbnail readable paths now reuse an existing short-lived
  `SecureThumbnailRead` cache file for the same secure thumbnail ref instead
  of decrypting into a new random JPG on every list/detail mapping. Stage 2
  later reused readable PDF materialization across viewer/share and moved
  thumbnail read resolution off Main for the primary read APIs.
- Startup/preview/share performance Stage 2 from 2026-06-18 is implemented.
  `SecureDocumentRead` remains the existing FileProvider root, but readable PDF
  materialization now reuses a short-lived opaque cached PDF per secure ref when
  the source fingerprint still matches. Viewer and share use the same reusable
  readable PDF cache with TTL, fingerprint mismatch invalidation, per-ref
  single-flight and App Lock/background cleanup through the existing sensitive
  cache policy. OCR, validation, backup/export/signing and thumbnail generation
  reads go through the same reusable readable PDF path for encrypted PDFs
  instead of creating and deleting a separate decrypted temp copy for each
  operation. Fresh secure PDF writes seed that readable cache from the
  just-validated plaintext before plaintext cleanup, so the first viewer/share
  or OCR pass after a scan does not need to decrypt the encrypted PDF again.
  Readable thumbnail materialization also has per-ref
  single-flight, and `DocumentsRepositoryImpl` resolves display thumbnail paths
  on the IO dispatcher for `getDocuments()`, `getDocument()` and
  `getDocumentFlow()` so cache misses do not block Main-thread list/detail
  mapping. Scan commit now defaults to the fast ML Kit PDF path, skips Auto
  Clean and hidden A4 rasterization unless `ScanProcessingMode.HIGH_QUALITY` is
  explicitly requested internally, and records whether the saved ML Kit PDF is
  already portrait A4 through privacy-safe timing metadata.
- Startup maintenance polish from 2026-07-12 keeps Home/List first render ahead
  of non-critical maintenance. `DocumentsViewModel` still performs stale
  pending draft/session cleanup and enqueues thumbnail repair, but schedules
  that maintenance after a short post-start delay so an empty or populated
  Start screen is not competing with cleanup work during first composition.
  Cleanup semantics, OCR cancellation for deleted pending rows, privacy-safe
  timing logs and WorkManager thumbnail repair behavior are unchanged.
- Performance diagnostics from 2026-06-18 add privacy-safe timing logs across
  app startup, document list mapping, readable thumbnail reuse, PDF readable
  materialization, viewer session/renderer/page rendering, share preparation,
  thumbnail repair scheduling/worker execution and scan/import commit steps.
  These logs use `PrivacyLogger` with safe counts/status flags only. They do
  not log document titles, file names, paths, SAF URIs, OCR text, raw entity
  values or raw document identifiers. Use `privacy_event=*timing` in logcat to
  correlate slow flows and decide whether further lazy visible-only thumbnail
  resolution is still needed.
- Home/Folder/Przypomnienia cold-entry polish from 2026-06-23 removes the visible
  full-screen spinner from normal top-level entry. Home now starts from a
  neutral empty dashboard state while the first Room flows emit, Foldery map
  top-level `Loading` to the folder hub shell, and Przypomnienia show their normal
  top-level empty/reminder shell instead of a blocking spinner. The shared
  `DocumentsViewModel` also prewarms the full library state after Home's first
  frame so Foldery and Przypomnienia are usually ready before the user switches tabs.
  This is UI-state polish only: document queries, reminders, folder filters,
  pending scan semantics, OCR and storage behavior are unchanged.

### Scan, import and PostScan

- PDF import has layered discoverability: empty Start keeps its secondary
  import action, populated Home exposes icon-only `Importuj PDF` beside Search
  in a single tonal top-action pill, contextual overflow may include
  `Importuj PDF` where a non-Home list or document context naturally has an
  overflow, and long-press/custom accessibility action on the right-side
  `Skanuj` button opens the anchored menu as the fast shortcut. Search stays a
  top-app-bar magnifier; do not add a separate global `+`.
- The import shortcut is taught with a one-time coach mark after the first
  successfully saved scan, shown only on a later idle top-level screen. Copy
  should be plain, for example: `Przytrzymaj Skanuj, aby dodac PDF z
  urzadzenia.` Do not show the coach mark during PostScan, saving, OCR,
  scanner/import handoff, transitions or the strong empty Start first-action
  state. Validate the shell at PL/DE/EN and 100/150/200% font scale with an
  approved responsive fallback instead of clipping labels or shrinking touch
  targets.
- **2026-09-25 PostScan intuitive review (accepted target, pending
  implementation):** PostScan always shows the values Save commits - the name
  draft and the selected folder or `Brak folderu`, never a proposed folder in
  that row - and a separate Smart card below them with the suggested name and
  folder and one `Sprawdź`. The preview gives the form its room: its height is
  `clamp(A - F, 252dp, max(252dp, 70% A))` from the measured form and measured
  Save/Discard slot, animated over 220 ms, whole page always visible. Smart
  rules, save, folder creation and discard confirmation are unchanged.
  Contract: UI System PostScanReview and App Flow PostScanReview; plan
  `docs/codex/POSTSCAN_INTUITIVE_REVIEW_PLAN.md`.
- ML Kit Document Scanner is the default scanner engine. BeamDocs requests
  `SCANNER_MODE_FULL` for on-device crop/rotate/cleanup, but quality still
  requires real-device QA and is not a pixel-perfect guarantee for every
  document, shadow or stain.
- PDF import is secondary but discoverable. **Supersedes the OpenDocument
  launch, 2026-10-02, Rafael:** import uses the Android content picker through
  `ActivityResultContracts.GetContent()` with direct `application/pdf`, matching
  the action observed in Tiny Scanner. The starting location remains owned by
  the system picker; always starting in Recents is not guaranteed. Temporary
  read access suffices for the immediate app-private copy. A065 / Android 16 QA
  on 2026-10-05 confirmed that selecting a PDF from Recents persists that view;
  switching views and cancelling alone does not. Import defensively
  verifies the selected URI by MIME type or
  `.pdf` display name before copying it into BeamDocs storage. Do not add a
  custom all-files PDF browser or broad storage permission just to bypass
  Android DocumentsUI remembering its last folder; prefer the system picker
  and existing PDF structure validation.
- PostScanReview is a check/decide/save screen. OCR runs in the background and
  must not block preview, share, print, discard or save. For new
  `PendingScanSession` scan/import flows, OCR is intentionally queued only
  after `Save document` commits the hidden pending row, so first-review
  rendering and immediate save are not competing with OCR work.
- Normal scans default to a fast local PDF path after ML Kit output is copied
  into app storage. BeamDocs inspects the saved ML Kit PDF for diagnostics and,
  when it already satisfies the portrait A4 policy, records that in safe timing
  logs. In default `ScanProcessingMode.FAST`, non-A4 ML Kit output is still used
  directly for validation, thumbnail, pending Room row and OCR so the user can
  reach PostScanReview quickly; hidden A4 rasterization is not allowed to block
  review. The existing Auto Clean raster enhancement and automatic A4
  normalization remain available only through the internal
  `ScanProcessingMode.HIGH_QUALITY` policy for a future explicit quality path;
  no Settings UI or user toggle is shipped for it yet. Imported PDFs are not
  rasterized by Auto Clean or automatically A4-normalized.
- New scanned PDFs have a separate, debug-flagged size optimization rollout
  (`-Pbeamdocs.scanPdfOptimizationEnabled=true` for debug builds only; release
  is forced off). The optimizer is attempted only for ML Kit scan sources after
  the scanner PDF is copied locally and before pending-session validation; PDF
  imports are never recompressed. It renders a single lower-width candidate,
  validates page count, readable output, minimum size, smaller output and page
  geometry, then switches the pending session to the optimized file only after
  validation. Failure or skip keeps the original ML Kit PDF, and OCR continues
  to run on the final effective PDF after save.
- New normal scan PDFs are inspected for portrait A4 before validation,
  thumbnails, secure storage and OCR. A4 normalization runs only when the saved
  ML Kit PDF does not already satisfy the v1 portrait A4 policy or inspection
  is unavailable. A4 normalization is render-based and failure-safe: when it
  fails with a typed storage reason, BeamDocs logs only the safe reason code and
  falls back to the prior effective scan PDF. Imported PDFs are not
  automatically normalized.
- The A4-copy capability for committed imported originals remains a storage/
  document operation, but the current preview-first Detail surface no longer
  exposes `Create A4 copy` in its overflow menu. Reintroducing a user-facing
  A4-copy action needs a separate approved surface decision so Detail keeps one
  simple overflow sheet.
- PostScan preview keeps one in-flight render per page; requests for neighboring
  pages do not cancel the visible page, and duplicate requests reuse its job.
  Only session teardown cancels and joins all renders before closing the file.
  Renderer `status=ready` is not proof of UI delivery: cancellation can discard
  the result on dispatcher return, before a later `NonCancellable` block runs.
  `PostScanPreviewRenderDeliveryTest` guards that return boundary and duplicate
  requests using separate renderer/main dispatchers.
- P0 Performance Unblock from 2026-06-18 is implemented. Scan/import commit now
  runs the heavy PDF pipeline on the app IO dispatcher contract, preserves the
  pending-review model, inserts only a hidden pending row before PostScanReview,
  and cleans copied/processed artifacts on failure or cancellation before any
  Room row exists. Root navigation owns a blocking Preparing Review overlay so
  scan/import cannot flash Home between scanner/import and PostScanReview; slow
  commits only switch copy to a taking-longer state. Share/open/print/bulk
  intent preparation now uses the existing `ShareManager` suspend APIs so
  secure copy materialization, validation and FileProvider URI creation stay
  off Main while UI launch/print calls remain on Main. FileProvider exposure
  remains canonical-root checked, PDF-only, `ClipData` backed and read-only.
- Scan review transition stabilization from 2026-06-21 is implemented as a
  scoped root-flow fix for the ML Kit scan path. Debug-only
  `DebugTimelineLogger` records lifecycle, route, scan-state and first-frame
  markers only in debuggable builds, with no document titles, paths, SAF URIs,
  OCR text or raw document identifiers. Device logs showed the old Home flash
  was the system showing the last stable Activity frame before the Activity
  Result callback and Compose navigation reached PostScanReview. `NavGraph`
  now switches to a dedicated `ScanFlowShell` before launching ML Kit, waits one
  frame before opening the scanner, blocks Back while the scan flow is active,
  and keeps Home out of composition until `postScanReview/{id}` is current.
  **Supersedes for the external-scanner stages (2026-10-08, Rafael):** while
  the scanner is launched or its result awaited, Home stays composed - hidden,
  out of the accessibility tree and inert for Back - so a cancelled scan does
  not compose Home from scratch; from `PreparingReview` on it stays out as
  above. The list no longer clears resolved thumbnails on every start; removed
  readable copies repair through the failed-load path. Details:
  `BeamDocs_App_Flow.md`, scan transition update.
  The Preparing Review shell visually matches the PostScanReview top-bar and
  preview skeleton so any remaining commit latency is spent on review-shaped UI
  instead of Home. The 2026-06-22 polish pass renders page 0 directly from the
  PDF URI returned by ML Kit before handing the result to `ScanViewModel`, after
  prewarming Android `PdfRenderer` during scanner launch. The temporary handoff
  bitmap uses a smaller fast target width, appears only inside the root
  `ScanFlowShell`, and is kept until the final review reports its first ready
  frame. If the immediate PDF render is unavailable, the shell may show only
  localized preparing copy; it must not show an empty review container. Later
  session preview callbacks keep the already-visible early bitmap to avoid a
  last-moment visual swap before the final review. The visible handoff surface
  is implemented in `feature:postscan` as `PostScanReviewHandoffSurface` and
  reuses final post-scan UI components instead of a local `NavGraph` skeleton.
  This does not change scan/import commit semantics: the hidden pending
  document row is created before the existing `postScanReview/{id}` route can
  fully load. That row is written by `FinalizePendingScanSessionUseCase`
  (`app/.../data/worker/`), driven by `PendingScanSessionFinalizeWorker`.
  An earlier version of this note named `CommitScannedDocumentUseCase`, which
  was never wired to anything and has been deleted; `ScanViewModel` calls
  `CreatePendingScanSessionUseCase`, which creates the session, not the row.
- Long-term scan/import review refactor is planned around a durable
  `PendingScanSession` model. The target contract is: `READY_FOR_REVIEW` means
  the staged PDF is copied to app-private staging, validated and safe for
  preview, but not technically finalized; `FINALIZED` means the secure PDF,
  thumbnail status and hidden pending document row are complete. OCR enqueue
  happens at finalization, right after the document row is attached to the
  session, so the analysis is available while the user is still in PostScan.
  The `Save document` path keeps a guarded second enqueue as a safety net: it
  fires only when the document would otherwise have no OCR (`NONE`, `NO_TEXT`,
  `FAILED`, or `DONE` with no text), never on work in flight or on a finished
  analysis. Until 2026-07-30 the save path was the *only* enqueue, which left
  PostScan with no analysis at all.
  Until `FINALIZED`, the session is the review source of truth; the hidden
  pending document row is only an adapter to the existing save/detail/OCR
  pipeline. Finalization should be idempotent, run as unique WorkManager work by
  `sessionId`, recover cleanly after crash/restart, and keep `Save document` as
  the separate user action that commits the hidden pending row to the library
  and counts scanned pages. Routes and saved state must carry only `sessionId`,
  never raw PDF paths or URIs. Active-session cleanup must protect sessions with
  a valid lease and eventually purge old inactive `READY_FOR_REVIEW`,
  `FINALIZE_FAILED`, `FINALIZED` and `DISCARDED` sessions according to the
  documented cleanup policy.
- PendingScanSession refactor groundwork from 2026-06-21 is implemented through
  Slices 0-9. Slice 0 preserves the current `ScanFlowShell`/debug timeline
  and adds DAO/device regression coverage that hidden pending document rows stay
  out of Home/list/search/folder counts before `Save document`. Slice 1 adds the
  domain model, status/source types, repository contract, Room
  `pending_scan_sessions` table in DB v18, repository implementation, DI binding
  and schema assets. Slice 2 adds `CreatePendingScanSessionUseCase` for quota
  and import validation, naming, app-private PDF staging, current
  effective-PDF/A4 policy and PDF validation, then writes `READY_FOR_REVIEW`
  sessions. It intentionally does not generate thumbnails, secure PDFs, hidden
  Room document rows or OCR work. Slice 3 adds `postScanReview/session/{sessionId}`,
  a minimal `PostScanReviewSessionViewModel` and review-shaped session loading
  route. New scan/import results now navigate to the session route as soon as a
  `READY_FOR_REVIEW` session exists, mark the session active with a short lease,
  and keep the legacy `postScanReview/{id}` document route working for
  compatibility. Slice 4 originally rendered the staged PDF first page through
  the existing local PDF session manager using only the session's internal
  `stagedPdfRef`, showed draft metadata, and kept document-dependent actions
  disabled until technical finalization completed. After the full review
  handoff was completed, the normal happy path uses this staged preview only as
  hidden handoff data for the root `ScanFlowShell`, rendered at the same target
  width as the final review preview. It must not expose a separate session
  preview screen. `FINALIZE_FAILED` remains the user-facing recovery case where
  the session route itself shows staged preview. Slice 5 adds unique WorkManager
  finalization by `sessionId`: `READY_FOR_REVIEW` sessions move through `FINALIZING`,
  generate thumbnail best-effort, secure the staged PDF, create the hidden
  pending document row, attach `documentId`/thumbnail refs to the session, and
  mark `FINALIZED`. OCR is queued best-effort only after the user saves the
  pending review, which keeps first-review and immediate-save work responsive.
  Existing `documentId` retries verify the row and return without creating
  another document; secure-PDF failure marks `FINALIZE_FAILED`. The session review UI treats
  `FINALIZE_FAILED` as the user-facing recovery session state with staged
  preview, retry and discard. Normal `READY_FOR_REVIEW`, `FINALIZING` and
  `FINALIZED` states are handoff states: they may feed or preserve the hidden
  handoff bitmap, but must not expose the session route as a visible preview
  screen before the final review screen is ready.
  Slice 6 bridges `FINALIZED` sessions into the existing full
  `postScanReview/{documentId}` review controller so rename, folder, signature
  flag, reminders, pending-row commit, scan quota counting and save-and-sign use
  the established idempotent save path. Session discard cancels unique
  finalization work, cancels OCR only if it has already been queued for the
  hidden row, deletes the pending document through the repository, removes
  staged PDFs and deletes the session. The 2026-06-23 discard polish makes the
  user-visible exit immediate: PostScan navigates back to Home as soon as the
  user confirms discard, while pending/session cleanup continues in a
  non-cancellable local cleanup path and failures are logged only as safe
  cleanup failures. Successful save/sign completion removes
  the staged PDF and session without deleting the committed document. Crash/restart recovery and retention
  cleanup remain later slices. Slice 7 adds session-route restart recovery:
  active WorkManager states keep the review in `FINALIZING`, missing work
  without `documentId` gets one persisted automatic retry, a second missing
  retry maps to `FINALIZE_FAILED`, and sessions with `documentId` verify the
  hidden document row before handing off as `FINALIZED`. The `FINALIZE_FAILED`
  session UI keeps the staged preview visible, keeps document actions disabled,
  and exposes retry plus discard. Slice 8 adds repository-owned cleanup and
  retention: active `activeLeaseUntil` protects sessions, `DISCARDED` sessions
  are eligible immediately after lease expiry, `FINALIZED` sessions are removed
  after 24h only when their document row still exists, inactive
  `FINALIZE_FAILED` sessions after 7 days, and inactive `READY_FOR_REVIEW`
  sessions after 14 days. Cleanup deletes staged PDFs and orphan pre-finalized
  thumbnails, but never deletes committed library document rows or finalized
  document thumbnails. Slice 9 closes the bridge: scan/import root navigation
  now responds only to session-ready states and routes to
  `postScanReview/session/{sessionId}`; the legacy `postScanReview/{id}` route
  remains only as a compatibility/deep internal entry for existing hidden
  pending document rows. The root transition state tracks `sessionId` only, so
  the old document-id preparing path no longer competes with the session flow.
  `ScanFlowShell` remains the external Activity launch/waiting and
  session-route-loading guard that prevents Home flash during scanner/import
  handoff.
- A4 normalization/localization QA baseline from 2026-06-17: EN, PL, DE, ES,
  FR, IT, NL and PT include localized A4-copy strings and success/error snackbar
  copy for the underlying storage/document capability. The current
  preview-first Detail surface no longer exposes the action; automated A4
  regression gates still cover storage policy, scan commit normalization and
  A4-copy creation cleanup paths. Device smoke for real scan/import/open/share
  preview remains deferred until a QA device is attached; `adb devices`
  returned no connected device during this slice.
- SAF PDF imports enforce the existing 50 MiB policy while copying the
  untrusted input stream into app storage, not only during subsequent PDF
  validation. A missing or false provider-reported size cannot create an
  oversized partial file; the partial destination is deleted and the import
  follows the existing `PDF_TOO_LARGE` outcome.

### Start, document list and search

- **2026-09-24 saved documents are rows (fixed shell stage 5, variant B):**
  Rafael chose rows on the page background over lighter cards. Every
  saved-document list draws `HomeDocumentCard` without a container; rows of a
  group touch and one `borderSoft` hairline from the text column separates
  them, as in Folders. `PremiumContentCard` and its shadow token are gone.
  The thumbnail grew to 80dp, flush with the page margin (Rafael's Luma
  reference); rows are at least 96dp. Contract: UI System top entry. The Start
  header edge line stays open.
- Home/Start production baseline from 2026-07-05 uses a vertical recent
  documents list, not a horizontal carousel. The carousel experiment and its
  test were removed in commit `1f321d77`; reintroducing a carousel requires a
  new explicit product/design decision and matching documentation update.
- **Supersedes 2026-09-16 for the scoped document-list/naming follow-up:** new
  Smart Naming proposals use `issuer · type/title` without automatically added
  dates or periods; existing documents and user-entered names are never
  renamed. Shared saved-document cards change together on every list surface.
  A newly saved signed copy inherits the original's persisted logical title,
  not a technical output filename, extension or signing suffix. Delivery and
  QA ownership: `docs/codex/DOCUMENT_LIST_POLISH_AND_NAMING_PLAN.md`.
  Implemented for proposals 2026-09-17 (slice 4): `DocumentNamingPolicy` joins
  segments with ` · `, at most 50 code points after NFC. The title or type
  label is never shortened; the issuer drops trailing whole words to fit and a
  shortened issuer never ends on a PL/DE/EN conjunction, preposition, article
  or bare symbol (slice 10, `DocumentNamingPolicy.isDanglingIssuerEnd`); a
  title that alone does not fit falls back to the type label, and an empty
  result is `Scan`. The pre-save header proposal reuses that domain decision
  (`PreSaveHeaderNamePolicy`) when it names the same type and is privacy-HIGH,
  otherwise only the type label. Stored names and `Scan <date>` display names
  of scans/imports are unchanged.
  Issuer validation 2026-09-17 (slice 5): both issuer extractors
  (`IssuerExtractor`, `IssuerFieldExtractor`) call the single
  `IssuerValueGuard`, which rejects PL/DE/EN payment-term lines (for example
  `Termin płatności`, `Zahlbar innerhalb`, `Payment terms: net 30`) on word
  boundaries, so the next-ranked candidate wins. The due-date detector keeps
  its own phrase list; naming vocabulary does not move reminder suggestions.
  Signed-copy name 2026-09-17 (slice 6): `SignedCopyRegistrar` stores
  `SignedCopyNaming.storedName(original fileName)`: the original's persisted
  name with only a trailing `.pdf`/`.bdpdf` removed
  (`FileNamingUtils.removeStoredPdfExtension`, also used by
  `DisplayNameFormatter`) plus `.pdf`; underscores, spacing and casing stay.
  No signing suffix (the resource `signed_copy_file_name` is gone); the status
  comes from `signatureSourceDocumentId`. The de-duplicated physical file name
  is never the title. Existing copies are not renamed. The former gap (an
  original with a generated name showing a Smart title while its copy showed
  the persisted name) closed on 2026-10-01: the list shows stored names only.
- **Supersedes inline top-level search, 2026-09-16 (Rafael):** Start, Ulubione
  and Foldery open search as one shared full-screen overlay
  (`SearchOverlay`, hosted by `DocumentsSearchOverlayHost`) instead of a field
  inside the tab's list. Field state for all three lives in
  `DocumentsScreenState`; queries stay where they were (`DocumentsViewModel`
  for Start and Ulubione, `FolderHubSearchStateHolder` for Foldery), so search
  scope is unchanged. The overlay reports its visibility to the shell, which
  hides the bottom navigation and Scan while it is open. Behavior contract:
  `BeamDocs_App_Flow.md`; UI pattern: `BeamDocs_UI_System.md`.
- Shared document-list drill-down uses the enum-backed
  `DocumentListFilter` route input with only `all`, `recent` and `unassigned`
  accepted as route keys. Entering `documents/list/{filter}` resets the shared
  `DocumentsViewModel` search query, folder filter, category filter, quick
  filter and selection before applying the requested list filter, so Home,
  Foldery and Ulubione do not leak list state into each other. Home `Zobacz
  wszystkie` enters `ALL`. `Ostatnie` means the top 10 newest committed
  documents, not a rolling 7-day window; Home renders the top 7 inline, while
  the full `RECENT` drill-down and Foldery badge use the same top-10 policy.
  Home `Zobacz wszystkie` appears only when more than 7 committed documents
  exist and opens the full `ALL` document list.
- Recent PDF cards share one repeated `HomeDocumentCard` visual contract across
  Home, Ulubione, Foldery/search lists and other saved-document list surfaces.
  Separation comes from tonal surfaces, not decorative frames. Tap opens the
  document, long-press enters multi-select, and the three-dot menu owns
  per-document actions such as sign, favorite, share, move and delete. Manual
  `oznacz do podpisu` task marking is not exposed in the saved-document UI.
- **2026-09-15 PDF-list visual-polish contract, stages 1 (grouping, date
  context, dates off the card) and 2 (shared card, status region, warning-family
  deadline/favorite roles) implemented (PR #81); stage 3 (content under the
  bottom shell) implemented, device QA passed 2026-09-15; stage 4 cleanup open:** lists
  sorted by date added group their post-filter/post-limit output by the local
  `createdAtMillis` day with stable day keys and `Dzisiaj`/`Wczoraj`/localized
  full-date labels. Other sort orders have no added-day groups; the existing
  `Bez daty dokumentu` group remains exclusive to document-date sorting. The
  shared card no longer shows either date; both remain in document information.
  Its hierarchy is thumbnail, title/favorite/menu, folder + page count, then
  wrapping deadline → signed-copy statuses. **2026-09-15 card columns (stage 1 of
  `docs/codex/PDF_CARD_COLUMNS_AND_SHELL_FADE_PLAN.md`) supersedes the reserved
  second title line, the status region under the whole row, the star beside the
  name and the top-aligned menu:** the card is thumbnail (OCR top-left, favorite
  bottom-left, selection check bottom-right) + one text column (title without a
  reserved line, folder + page count, then the status chips) + the menu centred
  on the thumbnail. A card stays 88 dp (72 dp thumbnail, 2026-09-17 list-plan slice 8) until its text column outgrows the
  thumbnail. The shell supplies one
  Scaffold-measured bottom height, system inset included, through
  `UnderBottomShellDestination` to Start, the PDF lists, Foldery, Ulubione and
  Ustawienia; content ends at that height + 24dp and their snackbars, Ustawienia
  included, use the shell host above the slot, so the list scrolls under the
  controls rather than a full-width blocker. **2026-09-15 edge fade (stage 2 of
  the same plan) supersedes the transparent gap:** content fades into the
  background from 12dp above the top of the shell to 8dp inside it; the fade
  only draws, so scrolling still works across the whole band, and the last item
  of a list at its end stays unfaded. The slot places only its live (or still
  fading) layer, so the hidden selection bar never blocks scrolling beside Scan.
  Reminders keep their padded host and no fade. This
  supersedes only the card date-metadata and no-day-grouping directions of
  Design Consistency Slices 7/8; it does not change ordering, document-date
  grouping, reminders, routes or persistence. Plan:
  `docs/codex/PDF_LIST_VISUAL_POLISH_PLAN.md`.
- **Supersedes "`USER`/`SMART_APPLIED` names are shown as stored" (2026-10-01,
  `codex/title-first-letter`, Luma third pass S1, variant A approved by Rafael
  2026-09-30):** every document title starts with a capital letter.
  `TitleFirstLetter` in `:domain:documents` is the one rule: when the first word
  that contains letters has only lowercase letters, its first letter is
  title-cased in the configuration locale; `iPhone`/`eBay` and the rest of the
  name are unchanged. Saving calls it (PostScan save for scan and import,
  Detail rename, Smart name apply/edit), and so does showing:
  `DocumentDisplayNameResolver` applies it for every `nameSource`, and
  `storedTitle` gives Detail, the viewer and the rename prefill the same casing
  as the list without the Smart suggestion. Existing rows are not migrated.
  An untouched import name that only gains its capital keeps its `nameSource`
  (an import stays `GENERATED`). Shared copies follow the list (`bilet.pdf`
  becomes `Bilet.pdf`). Name fields use `KeyboardCapitalization.Sentences`.
  Known gap: sort by name compares the raw stored `fileName` case-sensitively,
  so a legacy lowercase name can sort apart from how it is shown.
- **Supersedes "a `GENERATED` name may show a safe Smart suggestion" (2026-10-01,
  `codex/list-title-stored-name`, variant A approved by Rafael 2026-10-01):**
  the list title and the shared file name are always the stored name, for
  every `nameSource`. A Smart suggestion becomes the title only when the user
  accepts it (PostScan or Detail), which renames the document. Before, a
  `GENERATED` name was shown as the suggestion once full OCR finished with a
  detected confidence and a HIGH privacy band, so a scan saved without
  accepting looked renamed in the list and in shared files while Detail kept
  offering the same suggestion. `DocumentDisplayNameResolver.resolve` now
  equals `storedTitle`; search matches the stored title. Unchanged: Detail
  still offers an unaccepted suggestion, ignore/accept memory, casing rules,
  and nothing is renamed or migrated in Room.
- Home visual alignment from 2026-06-28 moves the production Home screen closer
  to the mockup direction without changing navigation or document behavior.
  Recent document cards are taller, roomier, more contrasted and use larger PDF
  thumbnails with one-line titles and highlighted folder chips. Home search now
  uses the same subtle outlined surface language as document cards and the
  filter affordance uses a tune/sliders icon. The top PDF import action uses a
  Lucide-style `sticky-note-plus` document icon without a surrounding mini-card,
  and the section action reads `Zobacz wszystkie` in Polish with a trailing
  chevron. The bottom navigation shell now reuses the document-card surface
  family while Scan keeps its distinct primary action treatment in the shell.
  This note is historical. The current 2026-07-05 Home baseline supersedes the
  carousel/outlined/gradient-era visual details with a vertical recent list,
  shared document-card component contract and flat tonal app background.

### Document Detail, viewer and share

- In-app PDF Viewer V1 Slice 1 is implemented as a `:core:storage` session
  foundation only. `PdfViewerSessionManager` opens readable PDFs through
  `SecureDocumentStore` with `ReadablePdfPurpose.PREVIEW_RENDER`, keeps
  `PdfRenderer`/descriptor lifetime inside the readable scope, exposes only
  typed page count/render results, serializes page renders per session and maps
  missing/corrupt/empty PDFs to privacy-safe errors. Detail still uses the
  existing external/open behavior until later viewer UI slices wire navigation.
- In-app PDF Viewer V1 Slice 2 adds the `:core:storage` page repository/cache
  layer. `PdfPageRepository` owns one active in-process viewer session,
  reuses it for same-document re-entry, closes the prior session when another
  document opens, queues render jobs by `VISIBLE > ADJACENT_PREFETCH >
  DELAYED_PRELOAD`, keeps a session-local synchronized LRU cache of 5 pages and
  prefetches only adjacent in-range pages. The layer still exposes typed
  session/page errors only and does not change Detail navigation or user-facing
  viewer behavior yet.
- In-app PDF Viewer V1 Slice 3 adds `PdfViewerViewModel` in
  `:feature:document`. Viewer state is slot-based (`Empty`, `Loading`,
  `Ready(bitmap)`, `Error`) with page count, visible page, session-opening and
  typed viewer error fields. Detail now starts a cancellable page-0 preload
  after a 400 ms profiling-tuned delay while a committed document is visible,
  and cancels/closes the viewer session when Detail leaves or the app stops
  for background/App Lock. The tap/open behavior is still unchanged until the
  later Compose viewer/navigation slice.
- In-app PDF Viewer V1 Slice 4 wires the first local viewer UI. Navigation uses
  only `documentId` (`pdfViewer/{id}`); the viewer ViewModel resolves the local
  document internally and keeps raw PDF paths out of route args. Detail preview
  taps now open the in-app viewer, while external `Open PDF` remains a
  deliberate menu action. The viewer is a secure-window route, renders pages in
  a `LazyColumn` with stable page keys, reports the visible page for prioritized
  rendering/prefetch, shows thumbnail/placeholder before page 0 is ready and
  keeps zoom/pan/90-degree rotation as local, view-only per-page UI state.
- In-app PDF Viewer V1 Slice 5 completed the cleanup/QA pass without widening
  FileProvider roots or replacing existing `ShareManager` share/print/open
  paths. The viewer route now closes the active session/cache on `ON_STOP` as
  well as route disposal/back and ViewModel clearing, covering background and
  App Lock transitions. Debug-only render/cache metrics remain a follow-up
  rather than production state.
- Supersedes the preview-tap entry above: Detail is preview-first and nothing
  navigates to `pdfViewer/{id}` any more. The route, `PdfViewerRoute` and its
  secure-window entry are kept as a reserved, UI-unreachable route by decision
  (`DOCUMENT_OPEN_PERFORMANCE_PLAN.md` §10.1, option A, 2026-07-31); removal is
  a separate ticket, not a cleanup.
- Detail in landscape (Rafael, 2026-09-14): a window of compact height puts the
  OCR row, the rail and the signing bar in a column beside the page, and the OCR
  panel opens in that column (variant A; the full-width sheet over the page was
  variant B). Before, the stacked chrome left an A065 page about 90-110 dp tall.
  The signing contract and the portrait layout are unchanged. Rule and sizes:
  `BeamDocs_UI_System.md`, Detail workspace.
- Back onto Start closed as measured and accepted (Rafael, 2026-10-09;
  supersedes "stays open for optimisation" in the entry below and the "open
  follow-up" in the shared-axis entry). Without composition tracing the first
  frame of the Back motion is presented ~70 ms after the key: ~18 ms
  recomposing Detail and the returning shell, then 37-39 ms rebuilding Start
  (28-30 ms of it list layout), which starts straight after the first frame.
  The in-place candidates (Detail not recomposing on Back, one reduced-motion
  source, a card meta line without subcomposition) add up to ~5-8 ms, under
  10%; only keeping the source list composed under Detail removes the rebuild,
  and that navigation change is not worth about two frames. The slow-start
  Back curve covers the hold.
- Detail entry and Back measured (Rafael, 2026-10-09, `benchmarkRelease` with
  composition tracing): the row tap now also warms the opening thumbnail into
  Coil's memory cache at its original size, beside the PDF warm-up
  (`warmUpThumbnailAtOriginalSize` through `AppNavGraphContext.warmUpDetailEntry`).
  A list card had cached the same key sampled to card size, which the larger
  placeholder cannot use, so the first entry after a process start drew an
  empty page for two frames of the slide. Back onto Start held ~84 ms (traced):
  24 ms recomposing Detail and the returning shell, then 42 ms rebuilding
  Start, 32 ms of it list layout. That stays open for optimisation in the
  current architecture; keeping the source list composed under Detail is
  chosen only on a measured comparison.
- Supersedes the 2026-10-08 Detail crossfade (Rafael, 2026-10-09, after a
  second Luma recording at 60 fps): list and Detail move along one horizontal
  axis, 40 dp and 180 ms, and Back reverses it in 220 ms with a slow start
  (Start can hold Back ~100 ms while it is rebuilt; keeping it composed under
  Detail is the open follow-up); the tabs and Scan travel with
  the list and return with it, touchable only once Detail has gone; Back onto
  a list commits on release instead of following the finger. Same recording:
  page zero no longer fades towards an empty sheet as it starts loading.
  Owners: `DocumentDetailTransition.kt`, `isListChromeShown`,
  `DocumentDetailListBackHandler`, `PdfViewerPageItem`; rule in
  `BeamDocs_UI_System.md`.
- Supersedes the 2026-09-21 Detail slide for its motion (Rafael, 2026-10-08,
  after recording Luma and comparing Compose renders): Detail crossfades over
  the list from a 1.04 zoom, 220 ms, and Back reverses it; the shell keeps the
  bottom slot measured under Detail so the list never relays out. Owners:
  `DocumentDetailTransition.kt` and `deriveAppShellLayout`; rule in
  `BeamDocs_UI_System.md`.
- Supersedes the 2026-07-17 Detail crossfade and the shared-element thumbnail
  model (Rafael, 2026-09-21): Detail opened from a list, search or Reminders
  slides in from the right as one full-screen surface and slides back out to
  the right on Back, over a list that holds still; 220 ms
  `durationScreenTransition`, instant with animations off. The shared-element
  plumbing (`DocumentSharedKey`, `LocalDocumentSharedTransition`,
  `SharedTransitionLayout`, `activeSharedThumbnailKeyFor`, the source
  back-stack entry and item key in `DocumentTransitionOrigin`, the PDF
  workspace `sharedPageModifier`) is removed, not parked. The 160 ms settle
  timer is gone: the transition ends when the popped Detail's content is
  disposed. With OCR collapsed, system Back belongs to the navigation host, so
  the predictive gesture drags the whole screen. Detail chrome no longer fades
  on exit, and the Back tap no longer releases the PDF bitmap cache before the
  animation (it would blank the sliding page); release happens on dispose.
  The earlier "release at back tap" note below is superseded; watch for the
  list-thumbnail flash it guarded against in device QA. Signed-copy
  replacement and all other Detail transitions keep their motion. Rule:
  `BeamDocs_App_Flow.md`, Document Viewer flow; `BeamDocs_UI_System.md`.
- Document Viewer Flow final contract from 2026-07-15 makes saved-document
  entry a coordinated local viewer flow: list cards pass only `documentId` to
  Detail, `PdfViewerUiState` owns page, zoom, pan and renderer state, and
  `DocumentViewerUiState` owns only OCR presentation plus the panel position.
  `DocumentTransitionOrigin` and `DocumentThumbnailHandoff` are in-memory
  route-lifetime handoffs only; process recreation falls back to normal PDF
  loading. Shared transition is allowed only for the concrete thumbnail
  instance identified by document ID, source back-stack entry ID and source item
  key. Card title, dates, folder/page metadata, favorite/menu controls, app
  chrome, Detail action rail and OCR content never participate in shared
  element motion. Superseded on 2026-09-21: shared-element motion and its
  key/scoping model are removed; see the slide entry above.
- Detail OCR now uses one always-composed `DocumentViewer` overlay with
  `Collapsed`, `Half` and `Expanded` positions. Normal open/close uses
  `animateTo`; `snapTo(Collapsed)` is reserved for committed predictive Back
  synchronization and initialization. The OCR panel moves by render-layer
  offset, so PDF workspace constraints, page state, zoom and renderer lifetime
  remain stable. The first Back or committed predictive Back closes OCR when it
  is open; the next Back navigates to the list and lets the viewer reverse
  transition run. While OCR is open, PDF and Detail actions are hidden from
  accessibility, the OCR panel exposes a pane title and expand/collapse/close
  actions, and focus returns to the OCR opener after dismissal.
- Document viewer chrome is coordinated by `DocumentFlowChromeState`: list
  bottom shell controls are active in `List`, fade and stop taking input during
  `EnteringDetail`, stay hidden in `Detail`, and return only after
  `ExitingDetail` settles. This governs the outer app shell
  only. As of 2026-07-17, Detail's own chrome (top bar, action rail, page
  indicator) is no longer gated by this state machine on entry - see below.
  The final QA gate for this flow is visual as well as automated: no scaled
  card text, no dual bottom shells/actions, no empty first PDF frame, stable PDF
  page/zoom across OCR, OCR motion through intermediate positions, fallback
  fade when the source thumbnail is missing, and PL/DE light/dark checks at
  100%, 150% and 200% font scale where practical.
- Document viewer transition polish from 2026-07-17 removes the remaining
  causes of visible jank around opening/closing a document, found via
  frame-by-frame analysis of screen recordings rather than guesswork:
  - The shared-element thumbnail grow/shrink (`documentSharedThumbnail`) is
    now disabled on both entry and return (`DocumentTransitionCoordinator.
    beginReturnTransition` always sets `reverseTransitionUsesSharedThumbnail
    = false`). Both directions use a plain crossfade instead. The prior
    per-direction split (no grow on entry, shrink on return) still produced a
    ~2-frame double-exposure ghost and a one-frame thumbnail-icon flash on
    return, because the shrink animation and the list's fade-in were not
    synchronized.
  - Detail's own chrome (top bar, action rail, page indicator) is visible
    from the first composed frame (`detailChromeVisible = chromeState !=
    ExitingDetail` in `AppDestinations.kt`, not gated on `completeDetailEntry
    ()`), and fades out only on the way out. It used to wait for a fixed
    170 ms timer that was decoupled from render readiness, so on a render
    slower than 170 ms the chrome visibly appeared before the page did.
  - `PdfPageWarmupCoordinator` (new, `:feature:document`, `@Singleton`) opens
    the PDF session and renders page zero as soon as the user taps a
    document in a list row, before navigation even starts. It races
    `PdfViewerViewModel.loadDocument()` safely because `PdfPageRepository`
    only ever holds one active session; whichever call opens it first wins
    and the other gets a cache hit.
  - `DocumentDetailRoute` must render a lightweight opening shell while the
    document record is still `Loading`. Do not collect viewer/folder state,
    create share helpers or compose `PdfWorkspaceContent` on this route-entry
    frame; the real viewer can attach after the document reaches `Success` and
    warmup/cache supplies the first PDF page.
  - (Superseded 2026-09-21: release now happens on dispose, after the slide.)
    `DocumentDetailScreen` releases the PDF page bitmap cache
    (`pdfViewerViewModel.onBackgroundedOrLocked()`) at the moment the user
    taps back, not when the composable is later disposed by the exit
    animation. The PDF bitmap cache and Coil's default (unconfigured) memory
    cache compete for the same memory budget; releasing late meant the two
    caches peaked together right when the list needed to redecode its row
    thumbnails, which showed up as a ~150-300 ms blank-thumbnail flash on
    every return to Home.
- Document first-page preview cache from 2026-07-18 is a UI-only speed layer in
  `:core:storage`. It stores opaque, versioned page-0 preview files under the
  app-private cache using document ID, source content revision, cache schema,
  page index and size/quality bucket as the fingerprint. It may feed Detail
  and saved-document preview surfaces, but it must not enter route args, logs,
  share, export or FileProvider roots. App Lock/background cleanup clears the
  memory and disk preview cache; `onTrimMemory` only degrades the memory LRU.
- Document Detail viewer entry performance from 2026-07-15 keeps the first
  committed-document `Success` path minimal so viewer startup is not blocked by
  Smart/OCR enrichment. Detail may show the document and start
  `PdfViewerViewModel.loadDocument()` after file-existence validation and the
  active reminder calculation only; OCR layout loading, due-date detection,
  folder/correction-memory suggestions and A4-copy eligibility run as
  asynchronous enrichment and must not gate the first PDF render. This keeps
  scanned OCR-heavy PDFs from feeling slower than imported PDFs while preserving
  the existing Smart sections once enrichment completes.
- Detail/PostScan document preview polish from 2026-06-23 aligns Detail's
  bottom rail with the global floating bottom-nav shell sizing and surface
  treatment, while preserving the existing Detail actions. Document preview
  gestures now use one shared UI transform helper for Detail/PDF workspace and
  PostScan full preview: double-tap toggles 1x/2x zoom, pinch zoom is bounded
  to 1x-4x, drag works only while zoomed, and offset is clamped to the fitted
  document bounds. The small PostScan preview remains a launcher for the full
  preview so it does not conflict with review-form scrolling.
- Detail Share now prewarms the readable PDF only after explicit Share intent
  such as pointer-down on the Share action, reuses it through a short 60s
  in-memory prepared-share cache, and deduplicates concurrent prepare/build
  work per document key. Cache reuse requires a matching source fingerprint,
  valid canonical PDF path under the allowed FileProvider roots and a read-only
  share grant; prepared share state is cleared when Detail backgrounds or
  disposes for App Lock/background safety.
- Shared PDFs carry the document list title as their file name (2026-09-24,
  `codex/share-display-name` S1-S4): `qa-a` reaches the recipient as
  `qa-a.pdf`, also for an accepted Smart name, and the name survives a BeamDocs
  process restart for 10 minutes. `DocumentDisplayNameResolver` in
  `:domain:documents` decides the title for the list and for every share
  mapper; `PdfExportFileNamePolicy` in `:core:storage` turns it into the file
  name (trim, strip repeated `.pdf`/`.bdpdf`, sanitize, one `.pdf`, 120 UTF-16
  units, fallback `Scan.pdf`, no signed suffix, no numbering). Share, bulk
  share, open-with and print all take their URI from
  `ShareManager.createPreparedShare`; a reused prepared share keeps its token,
  and the cache is invalidated by a title change or name expiry. The print job
  name and App Lock clearing are unchanged. Physical cache file names and PDF
  bytes are unchanged. Security contract: `BeamDocs_Security_Privacy_Architecture.md`
  (Export And Share Boundary). Device and WhatsApp QA is S5.
- OCR text viewing from 2026-07-15 uses the persistent in-layout
  `DocumentViewer` panel in Detail. Copy/share actions stay reachable in the
  recognized-text surface (the manual retry was removed in Slice 16a), text
  remains selectable, and the viewer surface does not change OCR extraction,
  date parsing or Smart Naming behavior.
- Detail screen behavior from 2026-07-05 is preview-first: the app bar shows
  the document display name with one-line ellipsis, the local PDF workspace is
  primary, the page indicator floats at the preview top-right and the OCR/Text
  button floats at the preview bottom-right. The main action row is
  `Share`/`Sign`/`Reminder`; `Reminder` opens the real add/edit/delete due-date
  flow and updates saved due dates. The folder row is informational only, while
  folder moves and document info live in the overflow menu. Delete remains a
  visible red confirmation-protected action at the bottom of Detail metadata.

### Foldery

- Folders visual alignment from 2026-06-28 makes the production Foldery root a
  dedicated organization surface instead of a second recent-documents area.
  `Recent scans` are removed from Foldery. The root now uses a compact
  `Organizacja dokumentów` guidance card with create-folder action, a distinct
  amber `Bez folderu` inbox card for unassigned documents, and custom folder
  cards that show only the folder name and document count. The existing local
  folder model, unfiled/filter drill-down behavior, folder options and global
  bottom navigation are unchanged. This note is historical; the current shell
  contract keeps a separate right-side `Skanuj` action above the navigation
  pill in the top-level bottom shell.
- Folders premium polish from 2026-06-29 keeps the same domain model, routes,
  sorting, search and click behavior while tightening the visual system. The
  Foldery root now uses the shared top-level header, an anchored local trust
  hint above the global bottom nav safe area, a 2-column compact grid without
  odd-item full-row stretching, one shared custom-folder icon visual contract,
  lighter/inset list separators, list-row pressed/hover/focus states, a lighter
  tonal search surface and a 8/12/16/24 vertical rhythm.
- Folders Slice 2 from 2026-06-29 keeps the same domain model, routes, folder
  limits, sorting, search and document filters while replacing the standalone
  `Bez folderu` root section with a compact horizontal `Szybki dostep` utility
  row. The row exposes only active visible filters such as `Ostatnie` and
  `Nieprzypisane`; the legacy `Do podpisu` shortcut is no longer exposed.
  Custom folders remain the primary
  `Moje foldery` section with the existing grid/list toggle, sort, pinning and
  options behavior. Folder search searches custom folders only; quick shortcuts
  disappear while searching, and search no-results remain separate from the
  empty custom-folder state.
- Folders Slice 3/4 from 2026-06-29 keeps the same domain model, routes, folder
  limits, filters, sorting, pinning and options behavior while tightening the
  card component system. Quick access cards and folder rows now share the same
  radius, border, tonal surface and pressed/focused state recipe. Custom
  folders render as full-width row cards with folder icon, name, document count
  and options affordance; the previous two-column custom-folder grid is no
  longer exposed in the production Foldery root. Quick shortcuts keep explicit
  document marks for recent and unfiled. The prior loose name-based
  custom-folder icon mapping was removed.
- Folders Slice 5 from 2026-06-29 closes the Foldery premium-light/document-mark
  pass as behavior-preserving polish. Folder search now uses folder-specific
  placeholder copy, Foldery spacing keeps the local 8/12/16/24 rhythm with named
  mark dimensions instead of one-off values, and Foldery strings for EN, PL, DE,
  ES, FR, IT, NL and PT include the quick-access, custom-folder section and
  local-trust labels. The durable UI contract now treats light-mode blue,
  `Szybki dostep`, shared card state and `FolderDocumentMark` rules as the
  current Foldery baseline.
- Folders Slice 8 from 2026-06-29 adds a small derived activity panel to the
  Foldery root. It is not a persisted activity log: rows are built only from
  existing document, folder and actionable reminder data, are capped at three,
  use human object/action/place/time copy, and the panel is hidden when those
  sources cannot produce useful rows. Search mode continues to hide the rail and
  activity context.
- Folders Slice 9 from 2026-06-29 adds a focused search mode to the Foldery
  root without changing navigation, data sources or search scope. Search focus
  or a non-empty folder query compresses the top area, gives the search field an
  active tonal/focus border, hides the smart rail and derived activity panel,
  keeps the utility row visible, and changes its heading to `Results` or
  `No results`. Search v1 still filters only custom folders.
- Folders Slice 10 from 2026-06-29 originally calmed the shared bottom shell
  treatment on non-Home top-level routes. That FAB-specific note is historical:
  the current contract uses the same four-destination bottom shell with a
  separate right-side `Skanuj` action on top-level routes, while Foldery and Ustawienia avoid extra
  local scan/import affordances.
- Folders Slice 11 from 2026-06-29 adds behavior-preserving custom-folder
  selection, swipe reveal and motion polish to the Foldery root. Selection mode
  is feature-local UI state for custom folders only, shows a tonal contextual
  bar with selected count, clear/select-all and single-folder options, and
  clears when search mode takes over. Swipe v1 only reveals `Options` for a
  custom folder; it does not add swipe delete, bulk folder mutations, database
  changes, navigation changes or new folder repository behavior.
- Folders final polish from 2026-06-29 approves the Foldery root as a
  single-list organization screen: search, lightweight smart rail, supporting
  activity panel, utility row and full-width folder rows. Folder rows are the
  primary visual anchor; smart rail, activity and utility controls must remain
  lighter than the list. The root no longer exposes grid view or `View: List`
  status controls. Local-trust copy appears only as an empty-state footer, not
  as a floating populated-screen hint. Swipe remains one action only:
  partially reveal `Options`, snap to a stable threshold, tap opens the folder
  options sheet, reverse swipe closes. No swipe delete, auto-open menu or
  multi-action reveal is approved.
- Folders swipe polish closure from 2026-06-30 keeps the one-action reveal but
  makes the interaction stricter: folder row content stays pinned in place,
  only the right-side `Options` surface reveals, snap-open requires at least
  60% reveal, shorter drags close, only one row may be open, scroll/search/tap
  on row content closes the reveal, and tapping `Options` opens the existing
  folder options sheet. This is interaction polish only; folder routes, sort,
  filters, options sheet events and delete flow are unchanged.
- Home + Foldery UI Fixes Slice 5 from 2026-07-08 updates Foldery Action Center
  and loading polish without changing folder data, routes, reminders or saved
  document behavior. Action Center is reminder-only (`Przypomnienia: X`) with a
  centered mint `Przejrzyj` CTA when reminders exist and a calm `Gotowe` state
  at zero. It must not reintroduce `Do podpisu` / to-sign shortcuts. Foldery
  loading now uses skeletons proportional to the final Action Center, smart
  rail and full-width folder rows, with no pager dots or unrelated geometry.
- Foldery attention priority polish from 2026-07-20 makes `Wymaga uwagi` a
  true first-look surface without changing routes, reminder data or document
  filters. The panel uses amber/dark-amber tint, explicit warning/reminder
  iconography and localized microstatus text such as due timing or oldest
  unfiled age, so priority is structural and not color-only.
- Foldery shortcut direction from 2026-07-23 supersedes the larger
  `Wymaga uwagi` / Action Center treatment for the root. Foldery should stay a
  calm organizer, with only lightweight chips under search when actionable
  states exist: `Bez folderu` for unassigned documents and `Przypomnienia` for
  saved reminders. Hide each chip at zero, do not show counts on the root, do
  not add an `Ostatnie` chip because recent documents belong on Start, and do
  not use Polish deadline-style wording such as `Terminy`. Localized shortcut
  labels may be shorter when they fit the document-organizer context, such as
  German `Unsortiert` and `Fristen`. `Przypomnienia` uses a neutral bell plus a
  small amber dot for active reminders; stronger amber treatment is reserved
  for a later explicit overdue/aged-attention state.
- Foldery row hierarchy direction from 2026-07-23 keeps custom folders as
  folder objects, not document preview rows. When pinned folders exist, show a
  distinct `Przypięte` section above the remaining custom folders instead of
  relying only on sort order plus a tiny pin mark. Folders use only the
  document count on the root, for example `2 dokumenty`, without
  created/updated dates. **2026-09-21 supersedes** the quieter `Pusty` meta and
  the later blank line: an empty folder shows `0 dokumentów` / `0 Dokumente`
  like any other row, because a missing count read as missing data. The two
  root shortcut tiles (`Unsortiert`, `Fristen`) got a quiet gradient finish
  plus the group outline on 2026-09-21 (blue-grey and sage, never amber); see
  `BeamDocs_UI_System.md`. Populated folders may gain presence through a very
  subtle cool blue-neutral shadow or hairline depth treatment, while keeping
  icons clearly visible and avoiding colorful per-folder identities. Smart-made
  and manually created folders look the same.

### Smart Naming, OCR and Smart Organization

- Smart Naming + Smart Organization Quality Pass (slices 0–7, approved
  2026-08-19) is a deliberately bounded exception to the Document Intelligence
  expansion freeze. Its only outcomes are: removing identified dead paths,
  aggregate-only local shadow statistics, a redacted regression corpus,
  generalizing issuer extraction, deciding whether to adopt or remove the
  existing layout-aware extractors, repairing category-folder aliases,
  user-confirmed proposed-folder creation in PostScan and Detail, privacy
  evaluator precision, and naming new Smart suggestions in the app UI language.
  It must not add cloud processing, accounts, tracking, automatic folder
  creation, automatic renaming of stored documents, or persist/expose raw OCR,
  names, issuers or entity values in diagnostics. Pre-save and full-OCR Smart
  labels must use the same UI-language policy; source document titles remain in
  their original language. Completion of slices 0–7 re-freezes further Document
  Intelligence expansion unless Rafael explicitly approves a new scope.
- **Supersedes 2026-09-26 (OCR naming quality), Rafael:** approved as a new
  Document Intelligence scope above the Quality Pass freeze. New Smart name
  proposals pick exactly one source, in order: a concrete safe title (kept in
  the document language) -> a trusted safe issuer -> a trusted generic type
  label (app UI language) -> no suggestion. This replaces
  `issuer · type/title` above: no category is appended, and a generic header
  such as `Faktura VAT nr FV/12/2026` is not a concrete title, so the issuer
  wins. An empty result no longer renders `Scan`: no suggestion leaves the
  current name untouched. Unchanged: 50 code points, whole-word issuer
  shortening, Detailed document-number limits, correction-memory names,
  stored names, no re-OCR of old documents, confirmation before applying a
  suggestion or creating a folder. The "type labels follow detected document
  language" line under Naming policy is superseded for generic types. Plan,
  metrics, baseline and open decisions:
  `docs/codex/OCR_NAMING_FOLDER_QUALITY_PLAN.md`. Slice 2 (2026-09-26) put the
  order in code: `DocumentNamingPolicy.choose` is the one policy for every
  confidence level, `DocumentNameDecision.suggestedName` is null for no
  suggestion and `basis` names the winning source, and
  `GenericDocumentHeaderGrammar` keeps generic headers (whole-header match:
  label, label + marker + identifier, label + identifier; identifier 1-24
  chars of letters, digits and `/.-_` with a digit) out of concrete titles. A
  label with a marker and a broken number is blocked as low validity. Slice 3
  (2026-09-26) put the privacy table and title extraction in code:
  `NamingPrivacyContext` (strictest of category and closed content markers)
  refuses the issuer for medical and identity documents, admits a medical
  title only from `MedicalNeutralTitles` and no identity title; title
  candidates get person-name protection unless they carry a
  `DocumentTitleVocabulary` family word. `DocumentTitleCandidateExtractor`
  reads the first 15 non-empty lines of page 1 (two lines of one block may
  join), needs a family word, refuses closed reasons (field value, sentence
  fragment, address, recipient, payment terms, organization, sensitive
  detail, generic header) and yields no title for two distinct admitted
  candidates; it fills in after the fixed per-type titles. OCR line boxes
  reach `OcrTextLine.bounds` as page-relative fractions, in memory only.
  Receipt headers are not title families. Slice 4 (2026-09-26) gave every
  name source its own confidence on the shared `semanticConfidence`
  components: a title needs 0.75 and a 0.10 lead over any other distinct
  title (same match key merges first; a tie abstains), an issuer needs 0.65
  (`DocumentNamingPolicy.MIN_TITLE_CONFIDENCE` / `MIN_ISSUER_CONFIDENCE`), and
  both scores travel in `DocumentEntities` to the generator, which renders no
  unscored value, so a confident type no longer carries an uncertain issuer.
  The stored `entities.issuer` for folder learning is unchanged. A line that
  addresses the reader, a page counter and a receipt header are never a
  title or issuer; public bodies and companies are told from person names by
  whole words. Generic type labels keep PL/FR diacritics (`Opłaty
  mieszkaniowe`, `Impôt`, `Médical`; ES/PT `Médico`). Slice 4d (2026-09-26)
  qualifies a concrete title on its own: a document without type evidence
  gets only a ranked title that heads the page, and the OCR result write keeps
  that name with its origin in the new `documents.suggestedNameBasis` column
  (migration 31 -> 32, NULL for older rows) while type, category, issuer,
  confidence and fingerprint stay empty. PostScan and Detail show it for
  review only (App Flow owns the rule). The type stays `OTHER` with the same
  confidence. PostScan/Detail integration of the remaining rules: slice 7.
  Slice 8b (2026-09-27) narrows the structural-segment refusal of a title
  candidate, which refused every line of a block inside an address, payment
  or table segment: now only the window of the candidate and the line right
  before and after it (reading order, same page) counts, and a window line
  inside such a segment must carry a structural signal
  (`OcrStructuralSignals`, shared with `OcrStructuralSegmenter`: IBAN or
  payment word with amount, street word or postal shape, dense numbers); the
  signal names the reason. A distant account or address line no longer
  refuses an independent header; a title directly above a payment block of
  its own is now refused. Line-level refusals, person-name protection,
  thresholds, the privacy table and footer-as-body are unchanged. The title
  rule masks dates, month-year stamps and years (19xx/20xx) before reading the
  signals (`OcrStructuralSignals.withoutDates`); the segmenter classifies the
  unmasked text. Known limits: the segmenter groups at most three consecutive
  blocks into an address; the adjacency rule does not tell an independent
  header from data, so an issuer address directly above a title refuses it
  when both sit in one refusing segment (as before 8b). A street-word neighbour
  rule without a segment was tried and rejected: it refused the title of the
  redacted `pl_housing_fees_001` letterhead.
  **Supersedes the 8b segment window, slice 8c (2026-09-27, Rafael):** the
  local context decides (`TitleLocalContext`), never OCR blocks or segments
  (a footer segment still makes body text). Data in the candidate itself and a
  recipient label right above it refuse it; data on one side only neither
  refuses nor confirms, so the candidate still has to pass every other rule;
  data on both sides refuses only as one coherent context (person, address or
  recipient label above an address; payment with payment or amount; table
  rows on both sides). A header right above an IBAN is no longer refused.
  With page geometry the neighbours are visual: the nearest line above and
  below in the same column within 2.5 line heights; without it, the reading
  order. A bare year is masked only in a date or period context. The
  person-name shape is `PersonNameShape`, shared with `PrivacySafetyEvaluator`
  unchanged; correction memory keeps its own key rule.
  **Extends slice 4d, pre-save S2 (2026-09-27, Rafael, deliberate):** a
  document without type evidence may also be named by its issuer, not only by
  a concrete title (4d said title only, no issuer). The issuer must have its
  role confirmed independently of any type: its own anchor (explicit issuer
  label, legal form, institution keyword or known issuer; `ANCHOR_STRENGTH`
  >= 0.9, `StandaloneTitleSuggestion.MIN_ISSUER_ROLE_ANCHOR`); header position
  and a name-sized value alone do not count. It passes the shared privacy
  policy unchanged (HIGH band, `NamingPrivacyContext` still refuses medical and
  identity issuers), the 0.65 issuer confidence and the usual order (a
  concrete title wins). It is carried in `DocumentEntities.standaloneIssuer*`,
  never in `issuer`, so it does not raise the type confidence, fill the stored
  `analysisIssuer`, propose a folder or feed learning; the stored row keeps
  `suggestedNameBasis = ISSUER` with no type. A recognized type below the
  visible threshold still gains no issuer. `StandaloneTitleSuggestion`
  (`qualifies`, `confirmsIssuerRole`, `isStoredOn`) stays the one decision for
  the full-OCR write, PostScan/Detail review and the pre-save header, which now
  shows such a name for a header without a type (READY with no type, category,
  folder or confidence; manual acceptance only).
  **Pre-save S3 (2026-09-27, Rafael):** the pre-save header shows only the
  shared decision: its type-label fallback and its own `isSafeVisibleValue`
  filter are gone (the filter took any name of 14+ ASCII letters without a
  space for an identifier, so `Account statement` and `Rekeningafschrift`
  never showed). `PreSaveHeaderProposal` maps an analysis to the header
  result on the JVM; a typed header without a name keeps READY and its folder.
  Removing the filter exposed one gap in `PrivacySafetyEvaluator`, closed in
  the same slice: a title-family word no longer vouches for a person that
  follows it. For titles and issuers, the capitalised words that close the
  value after its last family word are `PERSON_NAME` when they have a
  person's shape and no institution word (`Rechnung für Max Mustermann`,
  `Bill to Jordan Pellow`); words before a family word are not read, so
  `Property Tax Assessment Notice` stays a title. The clean-text name report
  is identical with and without the rule.
  **Supersedes source visibility from pre-save S3, R1 (2026-09-30, Rafael):**
  PostScan imports keep the editable source file name with the existing extension
  and fallback handling. No name proposal from full OCR, pre-save or correction
  memory is shown, applied or learned there; Smart reviews folders only.
  `SourceNamingPolicy` (named `PostScanNamingPolicy` until 2026-10-05) in
  `:domain:documents` owns the source decision for the PostScan model and save
  boundary. The card and sheet consume that model; the
  imported sheet has no name field, applying/rejecting its folder preserves a
  manual name and records no invisible name decision. Explicit folder-only
  rejection carries `includeName = false` through the shared action so Detail's
  stored name and name fingerprints are not decided by it. Draft fields and
  decisions survive state recreation and late document updates. Scan naming,
  folder classification/thresholds, original PDFs and historical names stay
  unchanged. Plan: `docs/codex/OCR_NAMING_FOLDER_QUALITY_PLAN.md`, revision
  R0/R1.
  **Supersedes "Detail's own name proposals remain enabled for imports" from R1
  (2026-10-05, Rafael):** Detail proposes only a folder for imports, as PostScan
  does. `SourceNamingPolicy` is the one decision for both surfaces, exposed as
  `DocumentDetailUiModel.allowsNameSuggestion`. Detail's Smart row and gate never
  receive an import's stored name or stand-alone title, and its review sheet has
  no name field. `DocumentSmartOrganizationCommands` enforces the rule at its
  boundary: apply/ignore on an import never renames, records no name
  fingerprint, title correction or shadow-naming event, and keeps the stored
  `suggestedName` (type changes still write it back). The rule follows the stored
  source type, so it covers imports saved before it. Manual rename, folder
  classification, scan naming and saved names stay unchanged.
  **Supersedes "a digit makes a header a field", R3a (2026-09-30, Rafael):**
  a header that closes with its own document number is a title candidate
  without the number (`Faktura korygująca nr KOR/27/2026` ->
  `Faktura korygująca`). The number is cut whole or not at all
  (`GenericDocumentHeaderGrammar.coreBeforeNumber`): it is the last word of
  the line, one identifier of the header grammar, and the line itself marks
  it - a number marker in front of it or touching it (`nr`, `No.`, `#4711`),
  or a number-label compound in front of it (`Kundennummer`, `Aktenzeichen`),
  cut together with the connector that leads to it. Nothing else is a number
  to cut: a designation with a digit (`PIT-37`, `B2B`), a year, a date, a
  period or an unmarked reference of any length keeps today's field refusal,
  and so does a marker or label with a colon, a number spread over several
  words and a line whose remaining words hold a digit or a number label. The
  core passes every existing title rule; a core that is a generic label
  (`Faktura VAT nr FV/12/2026`) stays a generic header, so the issuer still
  wins there. Two guards are specific to the cut: a core whose words beside
  the title-family words could name a person (an initial, or more than one
  capitalised word) keeps its number, and a numbered line below a title the
  page already admitted is a reference to another document, not a second
  heading. The number never reaches a name; Detailed keeps its own
  document-number rule. Thresholds, privacy table, short forms and the
  15-line header zone are unchanged.
  **Extends the title refusals, R3b (2026-09-30, Rafael):** the
  rest of a sentence is not a title however short it is: a candidate that
  opens in lowercase under a line of running text (at least 5 words that
  close no sentence; the 5 is a marked hypothesis, not a tuned threshold) is
  body text. Both signs are needed. With page geometry the line above is the
  visual neighbour in the same column with the same left edge, never just the
  previous line in reading order; without geometry it is the reading order.
  Fallback order and thresholds unchanged.
  **Supersedes the R3b recipient-label removal, Z2 (2026-10-01, Rafael,
  variant A):** a recipient label (`Nabywca`, `Bill to:`, `Empfänger`) is
  never an issuer; both issuer extractors ask
  `IssuerValueGuard.isRecipientLabel`, one definition with the title rule
  in `TitleLocalContext`. The p95 cost that removed it on 2026-09-30 was
  HotSpot JIT tiering in a cold, single test pass, not the guard: on a warm
  pass main and the guard are equal. The Smart p95 gates time a warm pass
  since then (below).
  **Supersedes the 15-line header zone count, Z4/R3d (2026-10-01, Rafael):**
  a title candidate is in the zone when fewer than fifteen lines above it
  are text; address, date, payment, amount, table and recipient-label lines
  no longer use the zone up (`TitleHeaderZone`). A line that reads as a
  person counts as text. Only the refusal changes: layout score,
  thresholds and ranking are unchanged, and a tie between two admitted
  titles stays an abstention (no R3c height or order rule).
  **OCR naming topic closed, Z5 (2026-10-05, Rafael):** device QA of Z1-Z4
  and of the import rule passed on A065 ("wszystko pasuje"). New naming
  work needs a new decision from Rafael. Known and not acted on: ML Kit can
  read a letter-spaced capital title with mixed case (`DECYzJA`), and
  without geometry such a line keeps no short form. Imports no longer get a
  name proposal anywhere, so this is visible only on scans. Details:
  `docs/codex/OCR_NAMING_FOLDER_QUALITY_PLAN.md`, Wynik Z5.
  **Extends the concrete-title source, pre-save S4.3 (2026-09-28, Rafael's S4
  plan):** a recognised title may show a controlled short form instead of its
  printed text. `DocumentTitleShortForms` is a closed table, one entry per
  family and language (tax decision: family word plus a tax qualifier from the
  title itself, e.g. `Decyzja podatkowa`, `Steuerbescheid`, `Tax decision`;
  instruction manual: `Instrukcja obsługi`, `Bedienungsanleitung`, ...). It
  never recognises a title: it renames only a title the extractor admitted,
  and the privacy policy, the confidence and the context table still judge
  the printed title (`DocumentEntities.documentTitle`); the short form rides
  in `documentTitleShortForm` and is what the name shows. An entry applies
  only when the printed title has more words than the short form, so a short
  printed title (`Grundsteuerbescheid`) keeps its spelling; a title no entry
  covers keeps its printed form. The unjoined capital subject line under a
  title (`RELATIVE À LA TAXE FONCIÈRE`, kept out of the title by S4.2's
  person-shape rule) may choose the qualifier; its text never reaches a name.
  Every entry has a test example that only the table recovers. Fixed per-type
  titles are not shortened. Title-family vocabulary gained the manual family
  (`instrukcj`, `manual`, `anleitung`, `gebruiksaanwijzing`, `handleiding`)
  and the missing decision words (`resolucion`, `provvedimento`, `decisao`).
  Rafael confirmed on 2026-09-28 that `name_pl_tax` now expects the short
  form `Decyzja podatkowa`, and that a bare family word (`Decyzja`) may stay
  a name when no entry finds a qualifier, as with text-only input.
  **Extends title block joins, pre-save S4.2b (2026-09-28, Rafael):** the
  reservation family (8 languages) is a title family, and a capital line may
  join a title when every word is a closed object of its family or a
  preposition (`DocumentTitleComplements`: parking, hotel, flight), under the
  family line or above it (`PARKING` / `RESERVATION`), on the same S4.1
  layout and with no person-name shape. Geometry still only nominates; the
  closed words confirm (policy A). An object outside the table keeps the
  family word alone. Objects that are also common surnames (`Mesa`, `Tisch`,
  `Camera`, `Zimmer`) are deliberately absent.
- Smart name review is explicit. An unresolved pre-save header proposal saved
  from PostScanReview is `DEFERRED`: the base name is committed without Smart
  fingerprints, local shadow telemetry or clearing Smart metadata. The
  first-page header result is transient and never becomes saved Smart metadata;
  Detail can surface a proposal only after full OCR satisfies the usual policy.
  Detail banners always open the review sheet, including folder-only proposals;
  direct name/folder apply actions are not part of the flow.
- Recognized document dates are persisted as strict `yyyy-MM-dd` metadata even
  when no Smart suggestion is shown. The list may display that date and sort by
  it; missing or invalid values fall back to the immutable added timestamp.
  This changes neither OCR extraction nor the Room schema.
- For official letters and contracts, the local title extractor can recognize
  allowlisted regulation/terms headings from the first six OCR header lines.
  This is a rule-based local suggestion only: it does not add cloud processing,
  raw OCR diagnostics or automatic renaming.
- Smart Naming defaults to a privacy-first Private mode. Suggested names may
  use document date, localized type, safe issuer and safe known title, but must
  not include extracted document numbers or amounts in Private mode. Smart
  Naming V2 Slice A is implemented as contract/settings groundwork:
  `DocumentNamingMode { PRIVATE, DETAILED }`, V2 decision/privacy/confidence
  contract types, DataStore-backed `documentNamingModeFlow` defaulting to
  `PRIVATE`, and a free Settings choice for Private/Detailed. Smart Naming V2
  Slice B is implemented as a domain `PrivacySafetyEvaluator` used by the
  current `DocumentNameGenerator`: safe fields are `HIGH`, person-like issuers
  are `MEDIUM` suppression candidates instead of a global hard ban, and
  forbidden values such as redacted tokens, e-mails, IBAN-like values,
  account/long identifiers, government/medical IDs, amounts and OCR fragments
  evaluate to `LOW` and never render into Private names. Smart Naming V2 Slice
  C wires the free `DETAILED` setting into the OCR Smart Naming path without new
  extractors: Detailed mode may append only a shortened 4-6 character document
  number suffix after the existing anchored extractor, format checks,
  confidence guard and privacy evaluation pass. Amounts, account-like values,
  IBANs, government/medical IDs, redacted tokens and OCR fragments remain
  excluded from names. Smart Naming V2 Slice D is implemented as a domain-only
  layout-aware extraction layer: `IssuerFieldExtractor`,
  `DocumentDateFieldExtractor`, `DocumentNumberFieldExtractor` and
  `AmountFieldExtractor` produce `FieldCandidate` values with anchor, format,
  layout source metadata and semantic confidence components from the closed V2
  component list. Slice D does not render names, add new automatic rename
  behavior, change ML Kit/OCR runtime behavior or allow amounts into names.
  Smart Naming V2 Slice E is implemented as privacy-leakage metrics and local
  shadow stats: `privacyLeakageRate`, identifier/person/amount leakage counts,
  `safeSuggestionCoverage`, `suppressionRate`, plus aggregate `SHOWN`,
  `APPLIED`, `EDITED` and `IGNORED` counters. Shadow snapshots contain counts
  only and do not store raw suggested names, OCR text, issuer/title values,
  paths, URIs or entity values. These stats are separate from Correction Memory
  and never train learned naming/folder behavior. OCR extraction, ML Kit
  behavior, classification and automatic renaming semantics are otherwise
  unchanged. Smart Naming V2 Slice F is implemented as an on-device language
  enhancer: bundled ML Kit Language ID runs in `:data:ocr` after local OCR and
  passes only `DetectedLanguage(code, confidenceBand)` into the domain analyzer.
  Domain logic remains ML Kit-free and falls back to the existing keyword
  heuristic when Language ID is unavailable or low confidence. No raw OCR text,
  suggested names, issuer/title values, paths, URIs or entity values are logged
  or persisted for language detection.
- Smart Naming Free/Pro contract from 2026-07-05: Free uses neutral generated
  fallback names such as `Scan yyyy-MM-dd`/timestamp variants, plus manual
  review and explicit suggestion apply. Free must not silently rename stored
  document names in the background. Future Pro automation may be exposed only
  behind a public setting/toggle and only for high-confidence, high-privacy
  decisions that pass the same quality and privacy guards as Free. Low
  confidence must never perform a silent rename, and `USER` or `SMART_APPLIED`
  names remain user-owned across tiers.
- Receipt Smart Recognition guards from 2026-07-05 block receipt-like sales
  context from resolving as an official letter and prevent receipt table labels
  such as `RABAT`, `NIP`, `PARAGON`, `SUMA`, `RAZEM`, `PTU`, `VAT`, payment
  labels and `SP OP A` from becoming issuer/store names. Matching is
  token/phrase based after OCR normalization such as `P.T.U.` -> `PTU`, not
  broad substring matching, and the same quality guard applies across Free and
  Pro. Explicit fiscal context such as `PARAGON FISKALNY` plus receipt structure
  is strong receipt evidence on its own: it must not fall back to `Letter`
  simply because the issuer/store is noisy, missing or blocked. In that case
  folder and naming policy should still receive a detected receipt confidence
  result, with the visible name falling back to a safe receipt template such as
  `Paragon yyyy-MM-dd` when no trusted issuer is available.
- PostScan Smart/OCR auto-fill from 2026-07-05 treats pre-save header recognition
  as provisional. Full OCR may replace an auto-filled pre-save title or folder
  suggestion when the user has not edited that field manually. Manual title
  edits and explicit folder choices remain user-owned; selecting no folder
  intentionally must suppress a proposed folder on Save.

### Signing

- Normal scan does not ask about signing. Signing belongs after save through
  document actions/detail.
- Supersedes the v2.3 "sign where you are" last-page hint (Rafael, 2026-09-14):
  signing in Detail no longer floats a "Go to last page" button over the page,
  in either orientation. In landscape it covered the lower part of an A065 page
  about 190 dp wide, where a signature usually goes, and moving it into the side
  column would have grown a column that already overflows at 200 % text.
  Signing still starts on the page in view and paging reaches the others;
  signing opened without a page in view still defaults to the last page.
  Accepted cost: up to 29 swipes on a 30-page document. Rule:
  `BeamDocs_App_Flow.md`, Sign Document.
- Supersedes the standalone signing route kept for list entry points (Rafael,
  2026-09-14): `signDocument/{id}` and its screen are gone, and Detail is the
  only signing surface. Sign in a document card menu opens Detail with signing
  armed through a one-shot `DocumentTransitionCoordinator` request, on the last
  page (option B; option A, the first page, was rejected because it made the
  swipes the norm for list signing). The standalone screen's explanation for a
  document over the signing limits moved into Detail's signing bar, so that
  entry lost nothing. Also removed with it: the floating move pill, the "go to
  found field" button and the unused `DocumentDetailAction.SignClick` path.
  Rule: `BeamDocs_App_Flow.md`, Sign Document.
- Signature creation offers Draw, Scan and Photo from both signing and
  Settings (Design Slice 17 supersedes scan/gallery-only onboarding).
- A signature can be drawn from both entry points as of 2026-09-10 (Design
  Slice 17). Settings › My signature offers Draw / Scan / Photo with the signing
  sheet's labels, icons and order; `:app` hosts `DrawSignatureDialog` as the
  Settings drawing surface, so `:feature:settings` gains no feature dependency.
  The sheet says whether it adds or replaces and where the signature goes; the
  drawing button reads "Save signature" in Settings and "Use signature" when
  signing. Replacing the saved default is atomic: `SignatureFileWriter` runs
  every signature file write under one lock and moves a complete staging file
  over the target, so a failed render, encryption, copy or move keeps the
  previous default. **Supersedes** "Signature onboarding uses scan/gallery, not
  on-screen drawing", "Do not use finger drawing as the signature creation
  model" and the note that Free users hit a paywall before add/replace - none of
  them matched the code.
- A placed signature is grabbed through one pointer handler as of 2026-09-11
  (Design Slice 17b). `SignatureGrabPolicy` decides move or resize at touch-down
  and the decision holds until release: the whole image moves, grown to at least
  the 48 dp touch target for a small signature, and only the bottom-end knob
  resizes, from a 48 dp square that overlaps the image by the corner under the
  knob and extends outward. Both areas are cut to the page, so at the bottom-end
  page edge the image still moves and resizing falls to the knob corner, the
  − / + controls or a pinch (Rafael, 2026-09-11, checked against Figma's
  move-over-resize choice for small objects and WCAG 2.5.7). **Supersedes** the
  four invisible 48 dp corner resize zones (Signature Flow S7-B, S8-A): at the
  default ~86 × 29 dp size they covered the whole image and no drag moved it.

### Reminders and due dates

- Due-date notifications are local reminders. Notification copy may use
  approved document title metadata, but must never include raw OCR text, entity
  values, local paths, SAF URIs, backup details or technical errors. Re-check
  lock-screen privacy behavior before release if BeamDocs adds a stricter
  private-notification mode.
- Reminder stabilization is baseline as of 2026-08-22 (`BeamDocs_Terminy_Plan.md`,
  slices 1-5 on `codex/terminy-slice1`). A document owns exactly one reminder
  (Room v28 unique index). A reminder is a local due date plus an optional local
  `HH:mm` notification time (Room v29, `null` = 09:00) plus an offset option.
  `ReminderSchedulePolicy` is the single owner of what fires when, which options
  are still reachable and how a stored time is read for display and for the
  archive; nothing fires immediately, and an unreachable moment cancels work
  instead of enqueuing it. A reboot, clock change or time-zone change re-derives
  every committed reminder through a non-exported receiver. Tapping a
  notification opens that document, holding the request while the shell cannot
  navigate and never interrupting a scan or import in progress. Scheduling is
  WorkManager only - no exact alarms, no snooze, no repeats, no catch-up.
  `BeamDocs_App_Flow.md` owns the flow semantics; the privacy boundary lives in
  `BeamDocs_Security_Privacy_Architecture.md`.
- The document card overflow menu is due-date aware as of 2026-08-30. With no
  saved due date it offers `Termin hinzufugen`/add; with one it offers edit and
  a separate remove entry. Removing from a card is a request: the route confirms
  with the shared destructive dialog before the ViewModel deletes, the same
  two-step shape document and folder deletes use. The card menu uses the
  `Termin` vocabulary of the due-date screens (`reminder_sheet_title`,
  `reminder_edit_title`, `reminder_delete`); the Detail action rail keeps the
  short `Erinnern` label plus its attention marker, because a four-slot rail
  cannot carry the longer noun phrase.
- Przypomnienia stopped being a dead end on 2026-08-30. It was reachable only
  from the Foldery shortcut, classified as a fullscreen task (no bottom nav) and
  drawn with a top-level header that carried no back arrow, so the system gesture
  was the only way out. It is now a nested route with the shell, carrying the
  same `?origin=` argument the filtered document list uses so the tab the user
  came from stays lit, and its header has a back arrow. Start gained a
  single-line due-date summary bar as a second entry - a count and the most
  urgent date, never a list. This supersedes the older `no reminder widget on
  Start` rule; `BeamDocs_App_Flow.md` records why and what still stands.
- Reminder counts mean one thing as of 2026-09-10 (Design Slice 12). Start's
  bar, the Foldery shortcut and the full Przypomnienia list read the same set -
  committed reminders after the existing validation, `Later` included - and the
  bar picks its most urgent due date from that set with the existing urgency
  order. Before, Start counted only overdue plus upcoming. An overdue due date
  is named in words everywhere it appears: the bar's second line and the card
  pill (`Po terminie · 31.08`, stacking under the state instead of truncating),
  with the state and full date in the pill's accessibility text. The compact
  due date keeps its existing form, including the two-digit year for another
  year; that is recorded, not changed.
- The due-date screen renders the shared document card instead of a bespoke flat
  row, with the menu narrowed to the two due-date actions. The narrowing is not
  cosmetic: the other card actions resolve on `DocumentsRoute`, which that screen
  never passes through, so a full menu would have rendered entries that did
  nothing. Before putting a shared card on a new surface, check which of its
  actions the host route can carry out - `BeamDocs_UI_System.md` owns the rule.

### Settings and onboarding

- `Poznaj BeamDocs` has two route variants: first-run `welcome/value` and
  Settings-owned `settings/freeProInfo`. The Settings variant is informational,
  reads existing legal Pro entitlement only to display status, closes with
  back/Done, and must not mark first-run as seen.
- Settings matches Foldery as of 2026-09-10 (Design Slice 13), without
  reopening the root IA. Groups and the Pro card share the tonal `surfaceLow`
  surface with no outline, row icons are plain, and the three subpages share one
  back-arrow top bar on the canvas. The Pro card changed appearance only - its
  copy, filled action and behaviour are untouched. The build line is no longer a
  row in the About group; it is a caption under the trust footer, and About
  keeps the privacy policy and store rating.
- `Poznaj BeamDocs` is short as of 2026-09-11 (Design Slice 18). One layout
  serves both routes: title (under the wordmark on first run, with a close
  button from Settings), three benefits (scan or import, organize and find, no
  account with documents, OCR and Smart kept on the device), one capacity
  comparison (Free up to 60, Pro unlimited, and the current entitlement status)
  and a labelled `Wszystkie funkcje` disclosure with the feature list from
  `welcomeFeatureSections()`. The list starts collapsed on first run and
  expanded from Settings; expanding never completes onboarding. The Continue bar
  sits below the list, never over it. **Supersedes** the per-row Free/Pro
  comparison table, the trust chips and the separate privacy panel: every row
  but capacity was identical and privacy was stated three times.

### Visual system, dialogs and design

- Light and dark top-level surfaces are flat/tonal, not global gradients.
  BeamDocs now uses the Quiet Professional palette: neutral paper/obsidian
  surfaces dominate, Sage marks actions and selected states, Steel marks
  OCR/Smart/PRO, muted Brass marks attention, and Clay Red marks destructive or
  failed states. Do not make the same semantic card look different from
  separate call sites by adding ad hoc style flags.
- Color Migration Slice 1 established the token foundation for the prior
  Obsidian/Mint/Indigo direction in `:core:ui`: Material primary mapped to
  Mint, secondary mapped to Indigo, tertiary was a neutral fallback,
  `surfaceTint` stays
  transparent, inverse roles and `BeamStateAlpha` are explicit, and legacy
  `accent`, `premium` and `processing` roles were kept only as temporary
  migration aliases during the later component/screen cleanup slices.
- Color Migration Slice 7 finalized the prior Obsidian/Mint/Indigo cleanup
  direction. Quiet Professional supersedes it as of 2026-07-25. `docs/design.md`,
  `docs/design.html`, `BeamDocs_UI_System.md`, `Color.kt` and the palette
  contract test must stay synchronized. Legacy `accent`, `premium` and
  `processing` palette roles are no longer production token APIs; use Sage
  `primary`, Steel `secondary`, semantic badge roles, success/warning/error
  roles or feature-local semantic mappings instead.
- BeamDocs owns its production icon system through `BeamIcons` in `:core:ui`.
  Slices 1a-4 established the semantic registry, migrated global chrome, main
  screens, document operations, storage/privacy, status and technical/
  directional icons, and removed `androidx.compose.material.icons*` imports
  from production `src/main` sources. Directional icons mirror at the vector
  boundary where appropriate. New production UI should use `BeamIcons` first;
  adding a new Material Icons dependency or import requires an explicit,
  documented exception and a matching allowlist/gate update.
- Home/Folders/Settings/Detail visual direction brainstorming from 2026-06-27
  is captured in the local design artifact
  `design/beamdocs-home-v2-mockup.html`. It is a
  mockup pack only, not production UI. The current direction keeps BeamDocs as
  a compact scanner hub: Home uses a clear top search, recent documents as the
  main content and no quick chips under search. The current Home top action
  groups `Importuj PDF` and Search into one borderless tonal pill when the
  populated state can expose import directly; empty/list-context affordances
  and the right-side `Skanuj` long-press anchored menu remain part of the
  import discovery model.
  The then-existing bottom navigation used a central Scan FAB.
  The current target is the four-destination bottom shell with a separate
  right-side `Skanuj` action.
  Document cards should stand apart from the background in both light and dark
  mode, use PDF thumbnails, two-line-safe titles and date/page/folder metadata.
  The mockup-era `do podpisu` badge is no longer part of the current UI target.
  Folders now have a matching light/dark concept with a compact summary surface,
  create-folder action, folder rows with counts, and the Foldery bottom-nav item
  selected.
  The pack also includes a bottom-bar lab, Settings light/free and dark/pro
  directions, and Detail workspace states for PDF preview, OCR sheet, folder
  move dialog and overflow menu; its document-marked-`do podpisu` state is
  historical only.
  This does not approve new navigation, new folder data models or production
  implementation yet.
- App-wide visual polish from 2026-06-29 makes top-level headers more stable
  between Home, Foldery, Przypomnienia and Opcje by giving shared headers a common
  48dp minimum row and centered action alignment. The Home wordmark remains the
  brand exception, but its import action no longer has a local vertical offset.
  **2026-09-21:** Przypomnienia is a subpage, not a top-level header: it moved
  to the small pinned `BeamSubpageTopBar` (20sp title, back arrow) shared with
  Settings subpages and matching `Bez folderu` / folder lists. Top-level roots
  keep the 27sp `BeamScreenTitleStyle`; see `BeamDocs_UI_System.md`.
  Dark mode uses the prior subtle app-root teal gradient/radial background
  treatment again after visual QA showed the uniform canvas felt too flat.
  Typography uses the platform sans stack with BeamDocs-controlled
  weights, tracking and line heights; ordinary titles, row titles, section
  labels and metadata have clearer optical separation through `Type.kt` and
  the documented `BeamDocs_UI_System.md` scale.
  This note is historical. Current top-level surfaces no longer use the global
  gradient root; UI contrast is handled through flat app background plus tonal
  component surfaces.
- **Supersedes the outline-free light groups, 2026-09-14 (group surface
  contrast).** On the light canvas the tonal `surfaceLow` groups barely
  separated from the page. Foldery groups, Nieprzypisane, the Settings sections
  and the Pro card now share `BeamSurface`'s group roles: white with a 0.5dp
  `borderSoft` outline around the whole group and no shadow in light mode,
  unchanged tonal `surfaceLow` without an outline in dark mode. Layout,
  spacing, type, icons, radius and inner dividers are unchanged; Home document
  cards keep their stronger 2dp lift. `BeamDocs_UI_System.md` owns the
  contract, `SharedSurfaceOwnershipTest` pins the three owners and
  `FolderGroupSurfaceRenderInstrumentedTest` checks the segmented outline in
  pixels.
- Dialogs and snackbars have one owner each as of 2026-09-10 (Design Slice 14).
  Every dialog renders through `BeamDialogFrame`: `BeamDialog` for a neutral
  decision or input, `BeamDestructiveConfirmDialog` for an irreversible one, so
  title, message, buttons and surface no longer vary by call site - the two
  PostScan discard dialogs of one flow used to differ. Every snackbar uses
  `BeamSnackbarHost`: Material's mechanics on `surfaceFloating` instead of the
  inverse slab; a success and a failure share the look and the message says
  which. The "Scan/PDF ready to review" snackbars are gone: they announced a
  screen that was already showing and sat over Save and Discard.
  `SharedSurfaceOwnershipTest` pins the owners from parsed calls.

### Privacy, security and storage

- New local PDFs, generated thumbnails and canonical OCR/Smart artifact
  payloads are routed through `SecureDocumentStore`. The encrypted store writes
  new local PDFs to `filesDir/SecureDocuments`, thumbnails to
  `filesDir/SecureThumbnails`, and OCR artifact refs to
  `filesDir/SecureTextArtifacts`. Existing legacy PDF and thumbnail records are
  migrated by the storage migration worker into the secure store with an
  app-private prepared-migration journal under `filesDir/StorageMigrationJournal`
  so interruption/crash can resume. Prepared-but-uncommitted secure copies are
  rolled back on the next run; committed journal entries retry plaintext PDF and
  thumbnail deletion until no plaintext leftovers remain. UI thumbnail display
  may materialize a short-lived decrypted cache copy under
  `cacheDir/SecureThumbnailRead`, but Room keeps the secure ref.
- Debug `adb run-as` can still inspect the app sandbox in debug/dev builds and
  must not be treated as an App Lock or release-security failure. App Lock is a
  UI, lifecycle and snapshot gate; encryption is the storage boundary that makes
  visible files unreadable as plaintext PDF/JPG/OCR payloads. App Lock
  background handling now aggressively clears readable operation caches,
  especially `cacheDir/SecureDocumentRead`, `cacheDir/SecureThumbnailRead`,
  root OCR text-artifact temp files and ML Kit scanner cache such as
  `cacheDir/mlkit_docscan_ui_client` when no scanner flow is active, instead of
  relying only on TTL cleanup.
- Screenshot permission is now a production Settings privacy control. It is
  disabled by default, persisted in DataStore only after an informed-consent
  dialog, and intentionally overrides `FLAG_SECURE` for sensitive routes and
  App Lock while enabled. Revoking it restores protection immediately. The
  remaining `Enable Pro access` control is debug-only, in-memory and never a
  purchase source.
- BeamDocs now has a dedicated privacy-first trust-layer baseline:
  privacy-safe logging/types, operational URI boundaries, hardened SAF export
  and FileProvider sharing, `SecureDocumentStore`, encrypted local storage for
  new documents/artifacts, `.bdbak` encrypted backup, staged merge-as-new
  restore, existing-storage migration, readable cache cleanup and App Lock.
  Preserve this baseline and extend it only through small compiling slices; do
  not combine backup format changes, storage encryption, migration, App Lock,
  billing or release hardening in one PR unless Rafael explicitly scopes it.
- Privacy baseline decision: BeamDocs does not include direct Firebase,
  Crashlytics, Google services plugin/BOM, external analytics or crash upload
  SDKs, and removes `INTERNET` / `ACCESS_NETWORK_STATE` from the app manifest.
  Google ML Kit scanner/text-recognition dependencies are accepted for local
  scanner/OCR behavior even though they pull Firebase component discovery and
  DataTransport runtime classes transitively. Treat that as a documented ML Kit
  exception, not as permission to add BeamDocs telemetry.
- Operational URI boundary decision: Android picker callbacks should wrap
  selected user URIs immediately in `OperationalUri`; ViewModel/use-case entry
  points for scan/import PDF, backup, restore, encrypted backup and signature
  import should not accept raw `Uri`. The only approved persisted SAF raw token
  is the backup folder permission token in DataStore, exposed to UI/state as
  `PersistedSafPermissionToken` with a redacted `toString()` and unwrapped only
  for `ContentResolver`/permission operations.

### Backup and restore

- Backup settings keep the PDF copies behind a disclosure as of 2026-09-13
  (Design Slice 19). `Backup BeamDocs` (folder, last backup, the filled Create
  and the outlined Restore) stays fully visible. Under `Zaawansowane`, the
  `Kopie PDF do folderu` heading is a button with an expanded/collapsed state;
  its explanation that these are readable copies, not the library backup, shows
  in both states. Collapsed, the section still shows the automatic-copies status
  in every case (no folder, first full copy still pending, on, off, and a lost
  folder, which says copies are not being made when they are switched on and
  how to enable them when they are off) and the last copy when it is running,
  failed or completed with issues;
  `autoCopiesStatus` and `pdfCopiesLastCopyAttention` own those rules. Every
  visit starts collapsed, recreation keeps the user's choice, and nothing the
  section reports opens it on its own - neither the settings arriving, a mirror
  switched on nor a failure - so the layout never moves by itself (Rafael,
  2026-09-13). Collapsing never stops a run or changes a setting. **Supersedes**
  the always-expanded PDF-copies controls under the encrypted backup.
- Current plaintext folder backup is compatibility-oriented and must not be
  expanded or marketed as secure backup. The secure backup format is
  `.bdbak`; default restore mode remains merge-as-new.
- Backup settings now present `Backup BeamDocs` as the recommended recovery
  path and `Kopie PDF do folderu` as an advanced readable-copy path. Both use
  the shared backup folder; the screen also states the incomplete initial PDF
  copy state and calmly explains the Free-cap consequence after restore.
- `.bdbak` restore commit is prepare-then-commit. Before Room commit, any
  prepare/transaction failure must clean prepared artifacts and restore zero
  documents. After Room commit succeeds, follow-up work such as OCR scheduling
  is best-effort and must never delete committed PDFs/thumbnails if it fails.

### Billing and Free vs Pro

- Paywall should appear before blocked Pro actions where possible.
- Billing release boundary decision: Pro entitlement is read through
  `ProAccessManager`; production callers may request an upgrade flow but must
  not manually mutate Pro state. Until Google Play Billing is implemented,
  release Paywall CTA clicks do not unlock Pro locally, and hidden/fake Pro
  toggles are not allowed in production source sets.

## Planning State

Planning source:
- `BeamDocs_Roadmap.md` owns phase sequencing and active priorities.
- Completed work becomes baseline, not a task to redo.

Current phase baseline:
- Phase 3 P0/P0a touch target/layout foundation is done.
- P1 Home component split is done and manually verified.
- P2 search/filter/retrieval states are done and smoke-tested.
- P3 direct scan flow is done and user-verified.
- P4 PostScanReview check/decide/save is implemented in slices and continues
  through visual/font-scale polish.
- P5/P6 polish baseline is implemented; durable coverage is in
  `docs/qa/release-qa-matrix.md`.
- Ongoing redesign polish is now tracked on targeted PostScan, Detail,
  Paywall, Signature and Settings cards.
- P0b token cleanup is now partially implemented as a consistency baseline:
  `BeamUi` / `BeamColors` own shared sheet/dialog, preview, FAB, quick action,
  Settings row, sticky-bottom and list-bottom tokens. Continue cleaning touched
  files incrementally instead of doing broad repo-wide visual refactors.
- P0b Slice 03 through Slice 06 are implemented and accepted:
  Home/list token surfaces, recent/list row large-font fixes, PostScanReview
  and active Detail token rhythm, sheet/dialog token consistency, and
  Paywall/Signature token polish are now part of the baseline.
- P0b token cleanup remains incremental. Before each slice, list expected
  touched components and intended token replacements.
  Do not redesign screens, extract new shared components, change primary action
  priority, or expand a slice just because similar values exist elsewhere.
- Design-only follow-up cards can sit in `Backlog / P2` when not actively being
  implemented. On 2026-06-01, `Design P1: ujednolicic tokeny kolorow v3/v5`
  and `Figma handoff: BeamDocs UI v1` were moved back to Backlog.

## Design Baseline

Current design reference:
- Rafael provided `scanner (1).zip` as the local v3 design-canvas pack.
- Do not commit the archive.
- Use the v3 mockups as reference when present, especially:
  - `v3/scan-review-redesign.jsx`
  - `v3/settings-redesign.jsx`
  - `v3/doc-detail-redesign.jsx`
  - `v3/home-redesign.jsx`

When translating mockups into Compose:
- Preserve real app behavior, localization, accessibility and stable model keys.
- Do not copy placeholder/mock behavior when it conflicts with product flow.
- Keep BeamDocs compact and tool-like, not like a marketing landing page.

Current palette after theme reconciliation:
- Quiet Professional is the current source of truth. The authoritative token
  values and Material 3 mapping live in `BeamDocs_UI_System.md`.
- Light base: background `#F5F7FA`, cards/surfaces `#FFFFFF`, secondary
  surfaces `#F0F3F7`, elevated surfaces `#E8EDF3`, primary text `#17202B`,
  secondary text `#536172`, Sage action `#2F6F5E`, Steel OCR/Smart/PRO
  `#53627F`, warning `#8A5A1F` and error `#9E3E3E`.
- Dark base: background `#090D12`, cards/surfaces `#111722`, secondary
  surfaces `#0D1219`, elevated surfaces `#192131`, primary text `#F3F6FA`,
  secondary text `#B6C1D0`, Sage action `#8FC7B8`, Steel OCR/Smart/PRO
  `#A8B4D6`, warning `#D2A66D` and error `#E08A8A`.
  Neutral tokens are hand-authored and must not be generated from `primary` as
  a Material seed palette.

UI consistency rules:
- Prefer shared `BeamUi` tokens before adding local `dp` values.
- Keep touch targets at least 48dp.
- Use compact, readable hierarchy with proper spacing and contrast.
- Avoid text alpha reductions that push contrast below WCAG AA.
- Top-level light and dark modes use flat app backgrounds with tonal component
  surfaces. Do not reintroduce global app-root gradients unless Rafael approves
  a new visual direction.
- Selected, pressed and focused dark states have separate state tokens. Do not
  use `surfaceRaised` as a generic substitute for selected or pressed feedback.
- Repeated saved-document card surfaces must stay visually consistent across
  Home, Ulubione, Foldery/search lists and any other saved-document surface.
  Prefer one shared component contract over per-screen color/radius/border
  tweaks.
- Light-mode cards and folder surfaces use white `#FFFFFF` on the shared
  `#F5F7FA` canvas with their restrained border/shadow treatment. Dark-mode
  default PDF cards, folder cards and PDF thumbnails rely on tonal contrast and
  are frameless; selected and accessibility-focused states retain their
  semantic borders.
- Test Polish and German labels, especially chips, settings rows, sheets,
  action bars and bottom bars.
- Every design cleanup should map to an audit-matrix row or a clear local
  exception. Do not add new hardcoded `dp`, color or alpha values in touched UI
  files unless marked as `temporary-screen-specific` with a reason.
- `minor polish` means alignment with existing BeamDocs tokens/components only,
  not a new visual direction.
- Root tab headers use shared components, not local one-off app bars:
  `BeamRootHeader` is reserved for Home/brand presentation with the stylized
  `BeamDocs` wordmark, while `BeamTopLevelHeader` is used for top-level section
  screens such as Folders, Reminders and Settings. Section headers should use
  the same brand-style type treatment without repeating the `BeamDocs` name.
  Subscreens and task flows with back navigation keep conventional TopAppBars.

Adaptive/layout direction:
- `BeamUi.layoutFor(width, height, fontScale)` is the current base for width
  classes and adaptive behavior.
- `BeamUi.AdaptivePolicy` first slice is implemented and passed through
  `BeamAdaptiveContent`.
- The policy currently drives shared quick actions, Detail action stacking,
  PostScan quick actions, Paywall bottom/content padding and Signature bottom
  actions.
- Shared adaptive action groups are now a baseline: `BeamQuickActions` switches
  between multi-column action tiles and full-width list rows for narrow screens
  or large font scale, and Detail/PostScan/Signature should use it instead of
  local action-row logic.
- Settings rows with trailing actions now stack the action below row copy when
  needed so long German labels do not collide with CTA text.
- Continue extending the policy to remaining shared components such as Home
  chips, future bottom bars and any new compact action surfaces instead of
  adding local one-off font-scale branches.
- 2026-09-06, design consistency Slice 2: selection mode is always labelled.
  `BulkActionBar` measures the widest unbreakable word of each translated
  label, keeps three equal columns while those fit and lets the labels wrap,
  and otherwise switches to three full-width rows with the icon beside the
  text. Icon-only bulk actions are no longer an allowed fallback, so the bar
  may be taller than the navigation layer; `BottomShellSlot` keeps both layers
  measured, which is what makes the extra height safe. The bar carries a
  caption naming the mode and a tonal Sage container, and the error accent is
  reserved for `Usuń`.
- 2026-09-19, selection action bar (`docs/codex/SELECTION_ACTION_BAR_PLAN.md`)
  supersedes the caption and the Sage container above: the bar is a calm
  `surfaceFloating` panel with `Udostępnij · Przenieś · Więcej`, and `Usuń` moves
  into a `Więcej` sheet with the existing confirmation unchanged. The labelling
  and measured-layer rules above stay. Merging PDFs is a separate future task;
  it will take the middle slot and push `Przenieś do folderu` into `Więcej`,
  and no placeholder ships before it works. The Foldery root selection bar
  (`FolderHubSelectionBar`) is not part of this change.
- The two bottom-shell layers now crossfade over `BeamMotion.durationSelectionSwap`
  with an 8dp translation, and reduced motion snaps instead of sliding.
  Selected document cards blend halfway to the Sage selection container
  (`BeamStateLayer.selectedContainerSoft`) rather than filling with it.
- `selection_count` reads `Zaznaczono: N` in all eight locales. The previous
  `%d zaznaczono` inherited English word order and would have forced Polish
  plural forms the header does not need.
- 2026-09-13, design consistency Slice 15 (final audit, plan §37): every
  application slice of `docs/codex/DESIGN_CONSISTENCY_PLAN.md` is implemented.
  A01, A03, A05, A07, A08 and A10 are verified in code, tests and device QA;
  A04, A06 and A09 are verified except the amber unfiled card state, the
  focused-border colour and a long folder name, and the shell import menu; A02
  is closed for page coverage, synthetic encoding and viewer parity, while
  `CONTROL::` markers and column order remain a source/platform limitation.
  Open device evidence and surviving risks are listed only in plan §37.
- The slice 15 device run found that PostScan Save/Discard stacked only at
  font scale 1.7+, so "Dokument speichern" wrapped at 150% and the two buttons
  had unequal heights. They now also stack when a measured label does not fit
  its half on one line (`postScanActionsStacked`, which calls the shared
  `beamLabelledBarLayoutFor`); the busy label is measured too, so the row does
  not flip while saving.
- 2026-09-20, a snackbar can be swiped away. Material3's `SnackbarHost` gives
  TalkBack a dismiss action and a finger nothing, so a confirmation sat over the
  bottom of the screen for its whole duration and blocked the controls it
  covered. `BeamSnackbarHost` - the single host every screen already uses - now
  wraps the snackbar in a `SwipeToDismissBox`; a swipe to either side settles it
  off screen and reports `SnackbarResult.Dismissed`, the same result a timeout
  gives. No BeamDocs snackbar carries an undo, so a swipe cannot destroy an
  offer the user still needs; adding one would mean disabling the gesture for
  that message. The reminder confirmation also stops taking the ten-second
  duration when it carries no Settings action. `BeamSnackbarHostSwipeTest` in
  `:core:ui` holds the gesture, the result and the fact that the next snackbar
  does not inherit a swiped-away one's state; it is the first instrumented test
  in that module.

## Current Screens

Home:
- Compact scanner hub, not a file-manager landing page.
- Redesign target label is `Start`; `Home` remains acceptable only for existing
  route/code references until the navigation slice renames visible copy.
- Search is a mode/entry point. Current production may show a compact Home
  search row; future redesign slices can move search into the header only with
  an explicit UI slice.
- Folder navigation lives in `Foldery`. Populated Start does not expose a
  folder/filter chip rail; full folder navigation and folder management belong
  to Foldery.
- Recent documents are primary content.
- Current production uses a vertical recent-document list, not a carousel.
  Document cards use the same `HomeDocumentCard` visual contract as Ulubione
  and Foldery/search lists.
- Populated Start keeps the document list direct: no in-content `Szybkie akcje`
  module. **Supersedes, 2026-09-10 (Design Consistency Slice 8):** the recent
  list carries the section heading `Ostatnio dodane` (`recent_documents`), which
  names its existing order by date added. The earlier "no `Ostatnie dokumenty`
  heading" claim was stale: `RecentDocumentsSection` already drew one. Scan
  remains the separate shell action, while Import PDF stays discoverable in the
  top action pill and empty Start CTA.
- Sorting by document date puts every missing or invalid document date last,
  in both directions, under the list heading `Bez daty dokumentu`; that group
  and equal dates read newest added first, then by id. Sorting by date added is
  labelled as such (`Data dodania: …`). Folder sorting is a separate rule and
  unchanged. Owner: `DocumentsListStreams.sortedFor`.
- Start supports the same saved-document management basics as the other list
  surfaces: tap opens, long-press enters multi-select, and the three-dot menu
  opens per-document actions.
- Do not reintroduce the removed `Szyfrowane` trust card, encryption widget or
  recent-document carousel without a new explicit product/design decision.
- **Supersedes, 2026-09-10 (Design Consistency Slice 10):** first-run empty
  Home no longer draws the Smart Snap scene (scan animation, glow, scan line,
  corners, PDF Ready badge). It shows the shared static empty-state motif
  (`EmptyStateMotif`, document icon in a tonal circle - the same motif as empty
  Ulubione and an empty folder), a short title and body, then `Skanuj dokument`
  and the secondary `Importuj PDF`. The block centers and scrolls; the motif
  gives way in a short window or at large text before it can push the actions
  down (`showHomeEmptyMotif`). Do not add glow, pulse or a coach mark to the
  right-side Scan action in this state; the shell still hides it there.
- Empty Ulubione and an empty folder name their existing next step by the menu
  entry's own resource (`Dodaj do ulubionych`, `Przenieś do folderu`), so the
  hint cannot drift from the document menu.
- Saved local reminders have two entries: the Foldery `Przypomnienia` shortcut
  and Start's single-line summary bar (supersedes 2026-08-30, count semantics
  2026-09-10 - see the reminder entries above). Start still renders no reminder
  card section or list, and the Foldery bottom-nav item shows no clock
  indicator. Przypomnienia are not a top-level bottom-nav destination in the
  redesign target.
- Bottom navigation target has four selectable top-level destinations:
  `Start`, `Foldery`, `Ulubione` and `Ustawienia`.
- The bottom shell renders `Skanuj` as a separate right-side primary action,
  not a tab. Tap starts scan. **2026-09-21 visibility:** it shows on Start,
  Foldery (also with no custom folders), Ulubione and their nested lists, and
  not on Ustawienia or the first-start Home welcome. The empty-Foldery hide was
  removed: it had no product reason and left Scan hidden after the app resumed
  straight onto Foldery. **2026-09-21:** the action takes extended-FAB
  geometry: `BeamRadius.lg` (16dp) corners instead of `compactAction` (10dp)
  and a light `BeamUi.fabElevation` (3dp) shadow while enabled, so it floats
  over the list instead of reading as a flat block pasted onto it. Height stays
  48dp (`bottomNavScanActionHeight`); a 56dp M3 container would make the
  two-level shell heavier, which was the complaint. Position is unchanged:
  a centred or single-row `Skanuj` does not fit four labelled destinations in
  portrait at 360dp. Long-press opens an anchored menu with
  `Importuj PDF`; the picker starts only from that menu item.
- Import remains secondary and discoverable through empty Start, populated
  Home's icon-only import action next to Search, contextual overflow where it
  naturally belongs outside Home and the right-side `Skanuj` long-press/custom
  accessibility action. Search remains the top-app-bar magnifier.
- Home recent documents should include documents already placed in folders.

Folders:
- Current Foldery root direction is a dedicated local organizer: simple title
  plus search, a conditional shortcut-chip row, utility row and full-width
  custom folder row cards with icon, name, calm document-count metadata and
  options only. The shortcut row shows only existing actionable states:
  `Bez folderu` opens unassigned documents and `Przypomnienia` opens the saved
  reminders list. The row has no heading and no `Ostatnie` shortcut; since
  Design Slice 11 (2026-09-06) each shortcut shows its count.
- Folders root must not show a `Recent scans` carousel. Recent documents belong
  on Home; Foldery is now a dedicated organizer with quick organization
  shortcuts, supporting activity context and folder rows only.
- `Unfiled` is a system UI item, always first, included in document counts, and
  cannot be pinned, renamed or deleted.
- Custom folders support `Pinned`; pinned folders sort above unpinned folders,
  and should render in a visible `Przypięte` section when any pinned folder
  exists. Each group then follows the active sort. The sorting contract is owned
  by `FolderHubUiMapper` so list and grid stay consistent.
- The Foldery root exposes pinned custom folders as quick shortcut cards capped
  at four items. Shortcuts use stable oldest-first ordering and do not expose
  row management controls; full custom folder rows remain the management source
  of truth and continue to show the pinned indicator.
- Folders root may keep the persisted list/grid preference internally for
  compatibility, but the current production root renders one premium organizer
  list of full-width folder row cards and does not expose grid/list controls.

Ulubione:
- `Ulubione` is the redesign target for the third bottom-nav tab.
- It is a cross-folder saved-document list filtered by a local favorite flag.
  Favorite state must not change the document file, folder assignment, OCR,
  signature status or metadata.
- Search, multi-select and card visuals should follow the same saved-document
  list behavior as Home and Foldery/search, with favorite-specific filtering
  only where the product role requires it.
- Favorite visuals use a dedicated muted cool olive-gold semantic token around
  hue 95-100, not orange and not primary mint, so favorite state is distinct
  from CTA, FAB and selected navigation accents while staying premium/calm.
- Removing a document from Ulubione changes only the favorite flag. Moving a
  favorite document to another folder keeps it favorite.

PostScanReview:
- Product role: check scan/import, decide, save intentionally.
- Current direction is preview-first without forcing scroll on normal scans:
  the PDF preview is the hero of the screen, with OCR text exposed as a small
  contextual chip on the preview instead of a separate status block below it.
- Preview is clickable and opens an in-app full-screen preview.
- Long pending document names should remain readable: the review name field and
  full-screen preview title wrap to two lines with calmer typography instead of
  forcing a single clipped line.
- Quick actions below preview: Share, Add, Sign. Add opens the editable review
  details sheet; Sign saves the pending review and continues into signing.
  Print and destructive/supporting actions live in overflow.
- Discard is protected/destructive and deletes the pending draft.
- The sticky bottom decision row keeps Discard and Save document together, with
  Save document as the dominant primary action.
- Pending scan/import rows stay hidden from Home/list/search/folder counts until
  saved; quota is counted on commit, not initial capture.
- OCR failure/partial text copy should be honest and recoverable.
- Smart/OCR name and folder suggestions may auto-fill the pending review state
  when confidence and gating allow it. The user should see the applied name and
  folder immediately, get a compact `Undo` affordance, and still be able to edit
  name/folder in the details sheet before committing. No suggested metadata is
  final until `Save document`.
- Folder suggestion is policy-driven, never label-driven. Automatic folder
  proposals are allowed only for formal high-confidence folderable categories
  (`invoice`, `receipt`, `contract`, `tax`, `note`, `medical`, `bank`). `OTHER`,
  unknown future categories, weak/ambiguous confidence and conflicts must yield
  no proposed folder (`folderId = null`), which the UI presents as Skrzynka.
  Category label helpers may still localize names, but they must not create
  automatic folder suggestions.
- **Supersedes 2026-09-26 (OCR naming quality, Rafael):** the line above
  listed 7 categories while `FolderSuggestionPolicy` admits 11 (also
  `insurance`, `official_letter`, `car`, `work`, each with aliases). Two
  separate permissions replace the single allowlist. *Suggest an existing
  folder* (alias, category preference, correction memory): all 11 categories,
  aliases in all 8 app languages. *Propose a new folder*: only `invoice`,
  `receipt`, `contract`, `tax`, `note`, `medical`, `bank`. `OTHER` and unknown
  categories get neither. Ambiguity blocks both a folder pick and a duplicate
  proposal; creating a folder still needs the user's confirmation. Adding an
  alias must never grant the new-folder permission. This is a deliberate
  product narrowing: today's code can propose a new folder for the other four
  categories and stops doing so. Both permissions get their own tests. Landed in
  slice 5 of `docs/codex/OCR_NAMING_FOLDER_QUALITY_PLAN.md` (2026-09-26):
  `FolderDecisionPolicy` in `:domain:folders` is the one decision for Detail,
  PostScan and the quality harness; `FolderSuggestionPolicy.computeNewFolderProposal`
  owns the 7-category permission. Every alias belongs to exactly one category, so
  Polish `Rachunki` (the app's own receipt folder) is no longer an invoice alias.
  On accept, a confirmed name that matches an existing folder is reused, a category
  name in any language goes to the single alias folder (several: nothing is picked
  or created), and any other name the user chose is created as typed instead of
  being redirected to an alias folder.
- Pre-save header recognition is a lightweight PostScan helper, separate from
  full OCR. In the PendingScanSession path it starts against the staged PDF as
  soon as the session is `READY_FOR_REVIEW`/`FINALIZING`, in parallel with
  preview rendering and technical finalization. The staged result is held only
  in memory, keyed by `sessionId`, then passed as a seed into the final
  PostScanReview controller after finalization. `READY`/`NO_SIGNAL` staged
  seeds prevent a second final-document header OCR pass; `FAILED` falls back to
  the existing final-document helper. This still never blocks `Save document`,
  preview, discard or navigation. `HIGH` confidence may auto-fill only untouched
  name/folder fields; `MEDIUM`/`LOW` can show a suggestion card only. Safe
  header labels are allowlisted generic document titles such as
  `Skierowanie`/`Referral`; they may be used in the suggested name with a safe
  date, but patient names, issuers, addresses, access codes, barcodes, document
  IDs, medical details and other raw OCR/entity values must not enter the name.
- A folder-only Smart proposal is visible in PostScan's Folder row and opens the
  existing review sheet; it never selects or creates a folder without a user
  decision. The correction-memory rule id travels to save only when that folder
  proposal was rendered, so an unrelated manual move cannot weaken learned
  memory. If full OCR is still pending, a high-confidence staged-header category
  may record the selected folder in category preference memory; issuer-specific
  correction memory still waits for full OCR.
- PostScanReview now supports local document reminder drafts. The overflow menu
  includes `Przypomnij`; the modal sheet saves a pending reminder draft that
  commits only with `Save document` and is deleted with `Discard`. Strong OCR
  due-date candidates may show one calm suggestion with source text plus
  `Przypomnij` and `Ignore`, but BeamDocs never creates a reminder
  automatically. The sheet uses a calendar picker, a notification-time picker
  and a radio-style reminder option list; due dates are stored as LocalDate-style
  ISO dates, the time as `HH:mm`, and scheduling maps closed reminder options to
  WorkManager behavior in one place. Both reminder sheets - PostScanReview and
  Detail - drive one shared `ReminderSheetState` in `:ui:document-contract`, so
  the editing rules exist once.
  A new manual reminder intentionally has no selected due date: saving remains
  unavailable until the user picks a calendar day, while existing records and a
  single strong OCR candidate may prefill that value.
  OCR due-date detection supports direct dates and conservative relative terms
  such as `net 30` only when a trusted invoice/issue date is present; scan,
  OCR processing and service/delivery dates are not used as the base date.
  German payment notices may use `Datum` as a base date only with strong
  notice/penalty context such as `Zahlungsaufforderung`/`Tatvorwurf`; delivery-
  relative phrases such as "within one week after receipt" are not converted
  into due dates.

Document Detail:
- Detail V2 is the default and only in-app PDF workspace after opening a saved
  document. The main surface is a local PDF workspace with a floating page
  indicator, an explicit OCR action row under the preview and a compact
  Share/Sign/Reminder action row. The document preview should occupy the
  working area as the dominant object, stay centered in its frame, and avoid
  unused dark margins that do not add UX value.
- The final preview-first Detail target is one screen with one bottom sheet:
  header with back, one-line document title and overflow; a dominant document
  preview; compact actions for Share, Sign and Reminder; an OCR row such as
  `Pokaż rozpoznany tekst · 481 słów`; and one overflow sheet opened from the
  three-dot menu. Static folder/type/OCR metadata does not belong on the main
  Detail surface for now; route it later to a calmer secondary information
  surface.
- The 2026-06-27 mockup pack explores Detail as a low-chrome PDF workspace:
  top bar title, centered page, compact `1 / N` page indicator and a floating
  bottom rail. Its compact `do podpisu` badge and mark/remove signature
  requirement ideas are superseded by the current explicit `Podpisz` action.
- External PDF preview is explicit-only through overflow `Open externally`;
  document taps and primary preview paths must stay inside BeamDocs.
- The OCR action opens the in-layout OCR text panel with copy/share actions
  and canonical OCR block rhythm when available; OCR text is not part of the
  main Detail content. **Supersedes, 2026-09-13 (Rafael's confirmed decision):**
  do not expose or reintroduce a manual `Ponów OCR` action. Earlier references
  to panel retry actions are superseded. Slice 16a (2026-09-13) removed the
  action, its Detail handling, the panel's "more" menu that held it and the
  `ocr_retry`/`ocr_text_info`/`ocr_text_more_actions` strings; no-text/failed
  copy no longer suggests rerunning OCR, and the panel toolbar row grows with
  large text instead of clipping its labels. This does not remove WorkManager
  retries or internal high-resolution recognition retries. Triage-fix QA uses a fresh import of a test PDF; existing
  stored OCR results stay unchanged without a separately approved repair plan.
- The Detail action row uses equal action footprints. Share is the default
  emphasized action through color, stronger label weight and subtle filled
  background rather than oversized width.
- Overflow owns Move to folder, Document information, Open externally, Print
  and add/remove favorite. Detail metadata should be revisited through a
  secondary information surface instead of the main preview workspace. The
  A4-copy operation remains a storage/document capability but is not exposed
  from Detail without a new approved surface decision.
- User-facing document names must hide storage extensions such as `.pdf` and
  `.bdpdf`, including Detail title and Rename dialog initial value.
- The PDF workspace uses the viewer session/cache model: typed privacy-safe
  errors, local render slots, LRU page cache, bounded adjacent prefetch,
  double-tap zoom, zoomed-page pan, and background/App Lock session cleanup with
  last-page restore when the document is still available.
- OCR text viewer now preserves canonical OCR block rhythm for readability:
  Detail feeds it the READY canonical OCR artifact layout JSON when available
  and falls back to the extracted text snapshot when no artifact layout exists.
  The viewer renders neutral OCR text blocks with spacing only; it does not add
  semantic section labels, affect OCR extraction, Smart Organization, suggested
  names/folders or copy-all behavior.
- Stale Smart metadata must be hidden when OCR is not `DONE`.
Settings:
- Grouped-card direction from v3.
- Free users see a Pro upgrade card; Pro users do not.
- The 2026-06-27 mockup pack adds a Settings light/free and dark/pro direction:
  Settings stays a calm grouped menu, with active Settings bottom-nav state and
  the right-side Scan button still treated as a global action rather than a
  tab.
- Main Settings is a compact grouped menu. Sections cover appearance,
  documents, privacy/security and about. Document-specific settings open
  separate screens instead of embedding all controls in the main menu.
- Data & Backup lives under `settings/backup` with its own top bar/back
  navigation. It owns the SAF folder launcher, restore folder launcher, manual
  backup, auto-backup toggle, folder change, restore preview sheet and restore
  run UI while preserving the backup/restore domain behavior below.
- Signature settings live under `settings/signature` with its own top bar/back
  navigation. It owns no-signature and saved-signature states, preview, add/
  replace/delete actions, the draw/scan/photo source sheet and delete
  confirmation. Add and replace are not gated; Design Slice 17 supersedes the
  earlier note that Free users hit a paywall first.
- Settings redesign slice QA passed on Rafael's device for the reported PL/DE
  200% backup text, saved-signature preview contrast, and signature locale
  fallback issues. Keep future touched Settings copy/layout resilient for
  150%/200% font scale and long PL/DE labels.
- Data & Backup now supports a V1 manual full backup to a user-selected SAF
  folder. Backup writes restore-ready snapshots under
  `BeamDocs/Manual/<backupSessionId>/`, copies committed non-pending PDFs only,
  groups by BeamDocs folder with `_Unfiled` fallback, and writes a manifest
  without OCR text, entity values, thumbnails, signatures, billing data or
  DataStore contents. The backup folder is not a sync mirror and no restore UI,
  ZIP or encryption is shipped in this V1.
- Data & Backup V1.1 adds optional auto-backup after a folder is selected.
  Auto-backup is off by default, can only be enabled with valid SAF folder
  access, and copies only newly created binary PDFs after committed scan/import
  or signed-copy save into `BeamDocs/Auto/<yyyy-MM>/...`. It does not run on
  rename, move, delete or metadata changes, and local save never depends on
  backup success.
- Auto-backup now writes a monthly restore-readiness manifest under
  `BeamDocs/Auto/<yyyy-MM>/auto_manifest_<yyyy-MM>*.json` after a successful
  PDF copy. The manifest stores only restore-safe metadata and the latest
  restorable entry per `documentId`; older physical PDFs remain archival copies
  on disk. OCR text, entity values, thumbnails, signatures, billing data,
  DataStore contents and local app paths stay excluded. Auto manifest JSON is
  built with stable JSON serialization and validated before SAF write. If a PDF
  export succeeds but the manifest update fails, `AutoBackupWorker` retries or
  fails instead of reporting a clean success; the copied PDF remains and
  auto-backup is still not sync or mirror.
- Restore V1.1 is implemented in Settings -> Data & Backup. Restore uses the
  configured backup folder when it is already set and accessible; otherwise the
  user is asked to choose a SAF folder. BeamDocs scans the known
  `BeamDocs/Auto/<yyyy-MM>/` and `BeamDocs/Manual/<backupSessionId>/`
  structures, plus directly selected Auto month or Manual session folders,
  previews valid manifests, and restores manifest entries as new committed PDF
  copies. Restore validates copied PDFs, generates thumbnails when possible,
  recreates/matches folders by manifest folder name, enqueues OCR for restored
  copies, and never overwrites the current library. OCR text, Smart metadata,
  signatures, settings/DataStore, billing/Pro data, local paths and loose PDFs
  outside the selected manifest remain excluded. When a user chooses a restore
  folder and valid manifests are found, that folder is saved as the current
  backup folder so manual backup and auto-backup can use it without asking for
  another folder.
- Enabling auto-backup now enqueues a catch-up backup for all existing committed
  documents after the backup folder is set and accessible. Work still runs in
  WorkManager and local save never depends on backup success.
- Settings no longer has a separate primary `Backup folder` row. Folder choice
  is contextual: manual backup asks for a folder only when none is set or access
  is lost, auto-backup asks when enabling without a valid folder, and existing
  folders can be changed through a lightweight row action. The displayed folder
  name is UI metadata only; the SAF URI and Android persisted permission remain
  the source of truth. Changing the folder preserves the old working permission
  until the new folder permission is successfully persisted and saved.
- Product copy rule: call this feature local backup / auto-backup, not sync,
  unless BeamDocs later ships real cloud/device synchronization. `Sync` implies
  a cloud mirror and conflicts with the current local-first SAF backup model.
- No analytics row in current product direction.
- Theme labels are intentionally short across locales.

Paywall:
- Outcome-led, not a dense feature dump.
- BeamDocs Quiet Professional token system, not the old blue-gradient direction.
- One-time purchase/no subscription should be visible when that remains the
  intended business model.
- Free/Pro copy must match current product rules.
- Paywall CTA and sticky bottom bar use the shared adaptive/content padding
  baseline; keep checking 150%/200% font scale when Paywall is touched.

Signatures:

**2026-10-18 editable Fill and Sign target (R0 recorded; runtime pending):**
Rafael authorized the first slice of the revised plan. This decision
**supersedes** D2 below and the older signed-copy capacity, mandatory-signature,
copy-on-each-save and session-only committed-element rules as the target.
The older rules describe the existing implementation until R1-R4 land.

- One logical document keeps its ID, metadata and immutable source PDF, plus
  one current committed result and editable ordered elements. Save replaces
  the result, never adds a library row. Reopen uses source plus elements,
  never stamps again onto the flattened result.
- Text, date and check mark work without a signature; at most one editable
  signature. Preserve existing limits, normalization and bitmap rendering
  (D3), Free/Pro availability (D4), local-only processing and Settings signature
  management. No AcroForm, field detection, fonts/colours, undo/redo or new types.
- Free counts this document once; editing works at capacity. Existing separate
  signed-copy rows remain separate documents and count separately. Normalize
  their existing PDFs as immutable sources with no recoverable elements; do
  not merge/delete rows or infer a clean original from legacy source links.
- Unsaved drafts survive rotation in memory, not process death. Committed
  elements survive restart and encrypted backup/restore. No autosave promise.
  Removing all elements and saving makes the original current again, with the
  same document ID. A failed save preserves the prior commit and retryable draft.
- Current PDF serves view/share/print/export/A4/thumbnail; original serves
  editor/OCR/Smart and explicit original preview. Missing current data is an
  error, never permission to silently share the original. OCR is not rerun and
  does not claim to include added bitmap text.
- App Flow owns entry, original preview and dirty exit; UI System owns the
  keyboard-adjacent editor; Security Architecture owns encrypted revisions and
  backup compatibility. Execution/status: `docs/codex/FILL_AND_SIGN_LITE_PLAN.md`.

Historical implementation baseline (superseded where stated above):
- Available in Free and Pro; a signed copy counts toward Free capacity.
- If no saved signature, the first-time flow offers Draw, Scan and Photo.
  Design Slice 17 supersedes the scan/gallery-only rule and the ban on finger
  drawing, which the app had already outgrown.
- Saved signature management is available from Settings -> Signature. The saved
  signature preview uses a light paper-like background so dark scanned ink
  remains visible in dark theme.
- After saving signed copy, communicate that original stays unchanged and offer
  Open/Share where appropriate.
- The sign editor keeps scrollable content separate from bottom actions so
  buttons are not clipped at large font scale, and the document preview remains
  visible after choosing a saved signature.
- **Original Fill and Sign Lite scope is implemented; see the plan for QA** (Rafael,
  2026-10-16; plan and slice status: `docs/codex/FILL_AND_SIGN_LITE_PLAN.md`).
  Once a signature is placed on Detail's signing surface, one **Add** action
  opens a menu of Text, Date and Check mark; each element moves, resizes and is
  removed like the signature, and Save writes one new copy with all of them.
  **Supersedes** `signing-inplace-plan` Phase 3 (2026-08-04, "a single signature
  stamp is the intended ceiling") and the positioning line in
  `docs/codex/POST_SIGN_FLOW_REDESIGN_PLAN.md` ("a convenience (single
  signature stamp), not a fill-and-sign tool"). Positioning stays scanner +
  organizer: no AcroForm, no field detection, no fonts or colours menu.
  - D1: the feature enters the product.
  - D2: no copy without a signature. `SaveSignedCopyUseCase` requires exactly
    one `Signature` stamp and otherwise returns `SignatureMissing` before any
    file or registry row exists. Registrar, the "signed" badge, naming and the
    data model are unchanged.
  - D3: text is rendered on device to a transparent bitmap (Android `Canvas`,
    system typeface) and stamped through the existing overlay/raster strategies
    at the 240 DPI cap. No font embedding. Accepted cost: added text is not
    selectable or searchable in the PDF.
  - D4: Free and Pro, like signing; billing and Pro gates are untouched.
  - Element contract: at most 20 added elements per document and 10 per page
    (signature not counted), Add disabled at the limit with a localized reason;
    single-line text, CR/LF to space, edge trim only, at most 80 code points,
    empty = OK disabled; a minimum rendered height clamps default size and
    resize; black system sans with padding from font metrics so diacritics and
    descenders are never clipped, a missing glyph never crashes; Date uses the
    app language's short format with a four-digit year from an explicit `Clock`
    and `ZoneId`, tested in all 8 app languages, and editing keeps the Date
    kind; Check mark is "✓" only; a new element goes on top, save draws in list
    order, a tap selects the topmost, selection never reorders, frames and
    handles never reach the PDF; elements live in the retained ViewModel only
    (never `SavedStateHandle`), so process death drops the unsaved elements like
    the one-off signature; entered text is document content and is never logged
    or transmitted, and the field declares no autofill hints; every stamp bitmap
    is released in `finally`.

## Free vs Pro

Free includes every existing feature: scan and PDF import, folders, OCR, Smart
Organization, search and sorting, A4 copies, signature setup and PDF signing.
It may hold up to 60 committed documents. Pending review rows do not count.

The 2026-10-18 Fill and Sign target above supersedes new signed-copy creation
and its extra capacity charge; the following describes the pre-revision runtime.
Pro includes the same feature set with unlimited committed documents. A scan,
import, signed copy and A4 copy each count as one committed document. Existing
documents remain readable, editable, shareable and deletable at or above the
limit; deleting a document re-enables Free creation. Restore is never limited,
and reinstalling without restore may reset the local count.

Paywall source is `DOCUMENT_LIMIT` only for blocked creation. `UNKNOWN` and
`SETTINGS` remain presentation entry contexts, not feature gates. Billing is a
separate release prerequisite: do not ship this model while upgrade/restore via
`ProAccessManager` returns `BillingUnavailable`.

## OCR And Smart Organization

OCR engine:
- BeamDocs uses on-device Google ML Kit Text Recognition for raw OCR.
- Pre-save header recognition uses on-device `PdfRenderer` + ML Kit on only the
  first page's top header ROI. The default target width is 960px, bounded to
  800-1200px with an approximately 2MP bitmap budget. It has no high-res retry,
  no full-page loop, no native full-PDF extraction, no language ID and no OCR
  artifact writes. ML Kit Text Recognition may be prewarmed on a blank 1x1
  bitmap when the user starts the scanner so the module cold-start cost is paid
  while the external scanner is open, not during review. Weak/noisy results end
  as `NoSignal` or suggestion-only states rather than blocking review or save.
- Bitmap OCR now has a fail-safe high-resolution retry slice: if a page's
  baseline OCR quality is `LOW`, BeamDocs may render that same page once at a
  capped 3000px long-edge target, only when the capped render size is
  meaningfully larger than baseline. Baseline OCR wins ties and remains the
  fallback on retry failure. This improves small-text recognition without
  changing the saved PDF, scan processing output, OCR persistence contract or
  `OcrQualityScorer` thresholds.
- BeamDocs-specific intelligence is the local post-OCR layer:
  classification, suggested names, folder suggestions, confidence scoring,
  correction memory and entity evidence.

Quality principle:
- If BeamDocs advertises OCR and recognition, recognition must be genuinely
  trustworthy. Avoid stronger marketing claims until OCR/Smart quality is
  proven by fixtures and QA.
- Weak classification must not be rescued into a confident suggestion by random
  issuer/date/entity evidence.
- Raw OCR text and sensitive entity values must not be logged or exported in
  diagnostics.

Current Smart/OCR baseline:
- Architecture Cleanup Slice 11 (2026-08-16) moves the learned-title recognition
  thresholds out of `DocumentDetailViewModel` into `LearnedTitleProposalPolicy`
  under `:domain:documents` intelligence, next to `RecognitionThresholds`. The
  tuned values are unchanged (show at support 3 / score 75 / gap 20 with zero
  negative corrections; autofill at 5 / 90 / 25) and are now pinned by boundary
  unit tests. The policy also owns the user-visible title derivation, so the
  whole proposal decision is one pure function. It takes the correction-memory
  signal's fields rather than `CorrectionMemoryTitleSignal` itself, because that
  type lives in `:domain:folders`, which depends on `:domain:documents`.
- Architecture Cleanup Slice 9 (2026-08-16) centralizes Smart folder behavior
  in `ResolveTargetFolderUseCase` and `RecordFolderLearningUseCase` under
  `:domain:folders`, the module that owns folders, correction memory and alias
  policy. This avoids a `:domain:documents` ↔ `:domain:folders` dependency
  cycle. The use cases preserve the existing difference in failure handling:
  post-scan proposal creation treats `FolderException` as no proposed folder,
  while explicit Detail actions still surface that failure. A missing post-scan
  proposal cannot select an existing category alias; that lookup is opt-in for
  Detail enrichment only. Post-scan learning remains detached and non-fatal
  after the document commit.
- OCR v1 Foundation is now being implemented in gated slices. Slice 01 adds the
  passive `document_ocr_artifacts` Room table, DAO and database migration v12
  as the future 1:1 canonical OCR artifact store. Existing runtime behavior is
  unchanged for now: Review, Detail, list/search and Smart still consume the
  current document snapshot until the canonical layout and atomic worker write
  slices are implemented.
- Slice 02 adds the passive canonical OCR layout contract in `core/ocr`:
  pages, blocks, lines, optional geometry placeholders, stable reading-order
  versions, JSON encode/decode, extracted text snapshot and SHA-256 layout/text
  hashes. The builder normalizes current structured OCR/native extraction and
  falls back to flat paragraph text when blocks are missing. It is covered by
  round-trip, reading-order, fallback and hash stability tests.
- Slice 03 wires the full-success OCR worker write path to the artifact store:
  `OcrWorkProcessor` builds canonical layout JSON/hash data from
  `OcrExtractionResult`, then `DocumentsRepository.updateOcrSuccessWithArtifact`
  writes the `documents.extractedText`/Smart snapshot and
  `document_ocr_artifacts` row through one Room transaction. Runtime UI/search
  behavior is intentionally unchanged: `documents.extractedText` remains the
  existing normalized snapshot, while the artifact keeps the layout-preserving
  extracted text snapshot. Failed/no-text/partial OCR artifact statuses and
  debug bundles remain future slices.
- Slice 04 makes source triage explicit: `OcrSourceTriagePolicy` evaluates
  native PDF text before OCR, accepts meaningful born-digital text, and falls
  back to OCR when native text is unavailable, too short, missing on a page or
  extraction fails. `OcrExtractionResult` now carries a source report, and
  `OcrFlowObserver` receives sanitized `SOURCE_TRIAGE_DONE` metadata such as
  selected source, fallback reason and native/OCR page counts. This is reporting
  only; no UI, Smart weighting, scorer or debug bundle behavior changed.
- **2026-09-13 accepted OCR implementation target, pending (Design Consistency
  16a–16d):** remove the manual OCR rerun action, characterize native-text
  defects, then preserve accepted native
  pages and OCR only rejected/unavailable pages, then enable evidence-backed
  encoding triage. Supersedes whole-document fallback as the target: budget
  40 distinct bitmap-OCR pages in document order, not the first 40 PDF pages;
  retain other native pages with original indices. The whole-document minimum
  never rejects accepted pages or reruns OCR. Persist mixed-source and
  incomplete-coverage metadata compatibly and expose failed/skipped coverage.
  Preserve original PDFs, internal retry bounds, local processing and historical
  OCR results; no manual rerun, automatic migration or new engine.
- **Slice 16c landed, 2026-09-13 (supersedes Slice 04's whole-document fallback
  and the first-40-pages OCR cap):** `OcrSourceTriagePolicy` decides each page
  on its own text and has no whole-document minimum; `OcrPagePlanner` gives
  pages needing bitmap OCR a budget of `MAX_OCR_PAGES` (40) distinct pages in
  document order, native pages never use it, and later pages are
  `SKIPPED_BY_BUDGET`. `OcrPageAssembler` (`:data:ocr`, JVM-tested) builds one
  result in original page order with one source per page.
  `OcrExtractionResult` carries `OcrExtractionCoverage` (one `OcrPageOutcome`
  per page: native text, OCR text, OCR no text, OCR failed, skipped) instead of
  a prefix `pageCount`/`documentPageCount`; the document source is
  `NATIVE_PDF_TEXT`, `OCR` or `MIXED` (artifact `sourceKind`, and
  `OcrTextSource.MIXED` for Smart, which gets no native bonus). Canonical layout
  version 2 stores per-page sources and the coverage; version 1 artifacts decode
  with unknown coverage and are not rewritten. A result without text is
  `FAILED` when any page failed and `NO_TEXT` otherwise; partial text is a
  normal `DONE`. Cancellation propagates through extraction, language detection
  and analysis without writing success or `FAILED` and without a retry. Detail's
  OCR panel shows failed and skipped page numbers for incomplete coverage.
  `NativePdfTextPolicy` is deleted.
- **Slice 16d landed, 2026-09-13 (encoding triage):** a native page with enough
  text is `NATIVE_TEXT_ENCODING_SUSPECT` when damage repeats - at least 3
  damaged words and at least one per 100 words. A damaged word holds U+FFFD, or
  a non-ASCII symbol, number sign or lone quote/bracket between two cased
  letters in a token of 4+ letters (`OcrNativeEncodingEvidence`, `:domain:ocr`).
  ASCII punctuation, uncased scripts, apostrophe-like joiners, paired quotes,
  digits with symbols, short tokens and private-use characters are never
  evidence; letter-for-letter mis-mappings stay undetected. A suspect page
  goes to bitmap OCR under 16c's budget and keeps the candidate only when
  `OcrSourceTriagePolicy.acceptsEncodingSuspectReplacement` passes it (same
  page minimum, no repeated damage). An empty, short or damaged candidate, or a
  suspect page past the budget, contributes no text and is reported as
  unread/skipped; the suspect native text is never used. No new strings,
  enum outcome, Room column or engine; `CONTROL::` markers are not stripped.
  Thresholds come from synthetic fixtures, not from the real A02 document.
- **Slice 16 landed, 2026-09-13 (viewer text parity, A02 closure):**
  `OcrViewerText.prepare` (`:ui:document-contract`, JVM-tested) is the one
  text the recognized-text viewer renders, selects, copies and shares. The
  canonical layout decides blocks and page order, stored flat text is the
  fallback, and entity spans come from `OcrTextEntityReader.read(layout)` on
  that exact layout. Nothing is filtered or rewritten. On-device
  characterization (`OcrNativeTextShapeInstrumentedTest`, API 36):
  `PdfRenderer` returns one text content per page with CRLF between lines and
  no bounds, columns in content-stream order, two columns on one baseline
  merged into one line, and soft hyphens as `-`; Polish/German letters are
  exact. The A02 remainder is source/platform-bound: invisible `CONTROL::`
  markers are text-layer content that cannot be told from literal text without
  geometry or render mode, and column order cannot be rebuilt without bounds.
  Both stay visible as extracted. No producer, storage, search or Smart change.
- Slice 05 adds deterministic OCR quality scoring. `OcrQualityScorer` produces
  page-level score/band/reason metrics and an artifact-safe JSON quality
  summary with no raw OCR text. `OcrManager` now recognizes each OCR page once
  as the baseline and runs high-contrast preprocessing only when the baseline
  page score is `LOW`, keeping the better page result. Full-success artifacts
  persist `qualitySummaryJson`. The local debug bundle remains a separate
  future slice.
- Slice 06 adds a derived OCR entity cache tied to the canonical
  `sourceLayoutHash`. Full-success OCR now writes safe typed entity spans into
  `document_ocr_derived_caches` in the same transaction as the document/artifact
  success update. The cache stores entity type, offsets and scope only
  (`containsRawValues=false`); segmenter and Smart/intelligence cache versions
  stay at `0` until later slices. UI, search, OCR viewer behavior and Smart
  weighting are intentionally unchanged.
- Slice 07 adds deterministic structural segmentation over canonical OCR layout.
  Full-success OCR now persists privacy-safe `segmentsJson` in the existing
  derived cache row with segment types such as `HEADER`, `ADDRESS`, `PAYMENT`,
  `TABLE_LIKE`, `BODY` and `FOOTER`. Segment JSON stores type, page/block
  ranges, offsets, confidence and reason only (`containsRawValues=false`), and
  sets `segmenterVersion=1`. The segments are not consumed by Smart weighting,
  UI, search or debug export yet; Slice 08 owns that integration boundary.
- Slice 08 feeds OCR entities and structural segments into the existing
  `DocumentUnderstandingEngine` boundary with defensive guards. Entity and
  structure evidence remain low-weight, typed-only signals; they cannot create
  a new selected document type when classifier rules do not already expose that
  candidate. Structural confidence can add only a tiny boost for already strong
  invoice/receipt/housing-fee classifications and still obeys the existing
  weak-type/`OTHER` caps, so weak OCR/classification cannot become high
  confidence. The model feature contract remains length 60 and excludes the new
  structure evidence from V1 model inputs. UI, search and OCR viewer behavior
  are unchanged.
- Slice 09 adds the corpus regression gate for OCR v1 Foundation. The JVM test
  `DocumentIntelligenceCorpusGateTest` checks approved PL/DE/EN manifest cases,
  including redacted real and monitor OCR fixtures, for language/source
  coverage, word count, typed entity hit coverage, artifact-style quality score,
  expected Smart type/category/confidence bounds and Smart pipeline p95 latency
  (`<=25 ms`). The gate reports only aggregate/sanitized metrics through test
  failures and does not write raw OCR text or entity values.
  **Supersedes the cold-pass timing, Z2 (2026-10-01, Rafael):** this gate and
  `DocumentIntelligenceBenchmarkTest` run the manifest once unmeasured and
  time the second pass; the 25 ms limit is unchanged. A cold pass timed
  HotSpot class loading and JIT tiering, which ART on the device never runs,
  and put clean main over the limit in 3 of 10 runs.
- Slice 10 completed the local OCR v1 Go/No-Go audit. Migration/entity SQL,
  atomic document+artifact+derived-cache writes, source triage metadata,
  layout-hash cache linkage, privacy-safe derived payloads and redacted QA
  export behavior were rechecked. `OcrWorkProcessorTest` now asserts artifact
  and derived-cache versions plus absence of raw values in cached
  entities/segments. Local verification is green; keep one real-phone smoke
  pass as the remaining release-confidence check before treating OCR v1 as
  fully device-validated.
- `OcrRenderPolicy` centralizes OCR bitmap sizing with adaptive long-edge
  targets and max-pixel guards.
- Imported PDFs on Android 15/API 35+ try native `PdfRenderer` text extraction
  before bitmap OCR; BeamDocs falls back to ML Kit OCR when the PDF text layer
  is missing, too short or incomplete.
- OCR status/analysis persistence is covered so non-`DONE` states clear stale
  Smart metadata.
- `DocumentUnderstandingEngine` is the fusion/decision boundary above
  candidates, entity evidence, confidence and naming.
- Future local TFLite/LiteRT document type model should enter through this
  engine in shadow mode first.
- `DocumentTypeModelClassifier` currently has a NoOp default and fixed model
  contract path `models/document_type_v1.tflite`.
- Smart Recognition V1 Shadow Slice A is implemented: `document_type_v1_features`
  defines a stable 60-float feature contract and benchmark reports now include
  nullable model coverage/latency slots while the binding remains NoOp and
  final decisions stay rule/entity-selected.
- Smart Recognition V1 Shadow Slice B is implemented: repo-local offline
  training uses synthetic fixtures plus Kotlin/JVM feature export from the real
  Smart pipeline, generates `ml/document_type_v1/document_type_v1_contract.json`
  from `DocumentTypeModelConfig`, writes training metrics, and packages
  `app/src/main/assets/models/document_type_v1.tflite`. Runtime binding remains
  NoOp; do not add Android LiteRT/TFLite dependency or use the model for final
  decisions before Slice C and the QA/Decision Gate.
- Smart Recognition V1 Shadow Slice C is implemented: Android runtime now binds
  `document_type_v1.tflite` through embedded LiteRT Interpreter API as a
  shadow-only `ModelUnderstandingSignal` in debug/benchmark builds only.
  Release builds bind `NoOpDocumentTypeModelClassifier` and do not package
  LiteRT or the `.tflite` asset until a real model benchmark proves release
  value. Final Smart Recognition behavior is still rule-selected; model output
  does not change document type, suggested name, folder/category, confidence UI
  or user-visible behavior. LiteRT is pinned to
  `com.google.ai.edge.litert:litert:1.4.2` because LiteRT 2.1.x is incompatible
  with the current Kotlin 2.0.21 toolchain and 2.0.3 `CompiledModel` failed
  native buffer creation on the A065 device. The model contract now records the
  TFLite signature key and input/output names used by runtime verification.
- Readable OCR text (2026-09-17) is one contract across the panel: what is
  displayed, selected, copied with "Copy all" and shared is the same text, and
  entity highlights and the word count index that text. The OCR worker no longer
  flattens whitespace before the write: `OcrStoredTextNormalizer` keeps lines and
  one blank line between paragraphs, unifies CRLF/CR and drops trailing spaces.
  That column also feeds the line-aware due-date detector, which until now read
  the whole document as a single line.
- The stored canonical layout still decides blocks and page order whenever it is
  readable and has text; the stored flat text is the fallback. Extraction now
  carries the geometry the engines report - ML Kit boxes and corners in the
  pixels of the recognized bitmap, PDF text-layer bounds in page points, page
  size and coordinate unit per page - in domain types, with no Room migration.
  A fragment box is never reused as a line box, and corners that sit on their own
  box are not stored twice.
- `OcrReadingOrderPolicy` arranges one page for reading and is the only place two
  blocks are ever joined: down the page, a full-width block closing the section
  above it, left column before right when a gutter is unambiguous, and a label
  joined to its value on one line only when the two are alone at one height and
  do not overlap. Missing or out-of-page boxes, rotation past 5 degrees,
  overlapping blocks or an unclear gutter all fall back to the extracted order.
  It is presentation only: source order, canonical text and the offsets Smart
  Organization indexes are untouched, and documents stored before this slice
  carry no geometry and read exactly as before.
- The panel prepares that text on the default dispatcher, not during
  composition; a document or layout change cancels the preparation in flight and
  the text on screen stays until its replacement is ready.
- OCR entity recognition is domain evidence via shared detection, not a
  viewer-only helper.
- ML Kit blocks/lines are preserved through extraction into `OcrDocumentText`.
- Benchmark fixtures cover PL/DE/EN real and synthetic cases, including table-
  heavy documents and degraded monitor scans. The P1 multilingual closure also
  adds synthetic FR/ES/IT/PT/NL smoke coverage for invoice, receipt, bank, tax,
  insurance and silent OTHER negatives.
- Current approved benchmark set has 74 fixtures, with `DocumentIntelligence`
  gates requiring FR/ES/IT/PT/NL coverage, silent OTHER behavior and p95 <= 25
  ms. The latest added real DE monitor fixtures are redacted dental invoice
  phone-smoke cases; they guard invoice-vs-bank classification, invoice-date
  extraction and prevent redacted address/person/payment-bank lines from
  becoming the issuer or suggested-name core. Phone DB QA also added a redacted
  German `Agentur fur Arbeit` job-proposal fixture so employment-agency letters
  do not become bank documents because of footer bank details.
- German fine/parking payment notices should classify as official letters, not
  bank documents, even when the payment footer contains `Bankverbindung`, IBAN,
  BIC or `Bundesbank`. Suggested names should prefer stable titles such as
  `Verwarnung mit Anhorung` or `Zahlungsaufforderung`.

Naming policy:
- Suggested names should avoid raw noisy OCR titles, table rows and personal
  data dates.
- Document language is independent from app UI locale.
- Generated type labels follow detected document language when confident
  enough, with EN fallback for unknown language. ML Kit Language ID is an
  optional local enhancer after OCR; high-confidence results may guide naming
  language, medium-confidence results only fill gaps when the keyword heuristic
  is missing, and low/unavailable results fall back to the heuristic. This is
  independent from UI locale strings.
- The generator filters known OCR fragments such as `erred`/`ered` and `seria`
  when they are not meaningful document numbers.

Correction memory:
- Learns only from explicit user choices.
- Key is `analysisType + normalizedIssuerKey`; title key remains `__NONE__`
  in V4.0.
- Skip low confidence, `OTHER`, empty issuer and unsupported cases.
- Folder suggestions may consult correction memory, existing category folder
  preference and category aliases/defaults only after the folder suggestion
  policy allows the category. Automatic `other`/unknown/unfiled outcomes must
  not train folder memory; only intentional user move/select/apply actions do.

Learning entry points are deliberately asymmetric, decided 2026-08-16 with slice 2
of `docs/design/ARCHITECTURE_REVISION_PLAN.md`:
- A move from the document list (single or bulk) records the folder preference
  only. It writes no correction memory and demotes no rule. `FolderCommands.move`
  in `:domain:folders` is the single site of that behaviour.
- Document Detail and post-scan save go through `RecordFolderLearningUseCase`,
  which additionally records the correction and demotes a corrected rule.
- Unifying the two is an open product decision, not a cleanup: routing bulk moves
  through the full use case would let one gesture weigh as many corrections, and
  the list has no `preferredFolderMemoryRuleId` to demote against.

QA exporter:
- `scripts/export_ocr_qa_from_device.ps1` can pull the debug Room DB and emit
  redacted OCR/Smart Markdown + JSON under `qa_ocr_exports/`.
- Redaction requires valid IBAN checksum for normal IBANs and has a narrow
  German OCR-confused IBAN fallback.
- It also redacts common person/address patterns from Rafael's scan QA.

## Localization

Conversation with Rafael should continue in Polish unless he asks otherwise.
Rafael may test the app in German; German UI text does not mean the conversation
language should change.

String resources live in `:core:ui`, which is the canon for every shared
key. Two keys are `:app`-owned by necessity: `reminder_notification_title`
(its consumer sits in a data package the layer gate bars from a `core.ui.R`
import) and `app_name` (referenced only from the manifest). A gate in
`app/src/test/.../localization/` holds both halves of that contract, and
all eight locales are complete.

Two copy decisions supersede the S2.2 canonization pass:

- **Backup naming.** "Backup BeamDocs" is the section heading in
  Settings, and only that. The controls and messages inside the section say
  plain "backup": repeating the product name under its own heading adds
  nothing. The name is kept where it works -- the section title, which
  separates it from the PDF-copies section; `backup_pdf_copies_desc`, which
  contrasts the two; and `encrypted_backup_password_body`, where BeamDocs is
  the actor rather than a label.
- **Reminder vocabulary.** Three words, one role each: a *reminder* is the
  whole thing the user adds, edits and deletes; a *due date* is the date it
  carries; a *notification* is the alert it fires early. A straight rename
  would have lied, because `DocumentReminderOption.NONE` is always
  available and a due date can be saved with no alert at all.

Localization rules:
- Do not tie model behavior to localized labels.
- Use stable document type/category/folder keys for logic.
- Polish and German labels must be manually checked for clipping.
- Suggested document names should not awkwardly mix UI language and document
  language.
- Keep app strings honest about local OCR/Smart confidence.

Supported app locales currently include English, Polish, German, Spanish,
French, Italian, Dutch and Portuguese.

## Architecture And Code Style

Preferred Android stack:
- Kotlin.
- Jetpack Compose.
- Material 3 where useful.
- MVVM / clean-ish architecture already present in the repo.
- Hilt for DI.
- Room / DataStore / WorkManager where already used.

Compose file structure:
- Route/state wiring in `FeatureRoute.kt`.
- Main layout in `FeatureScreen.kt`.
- Bulky repeated UI in nearby `components/*`.
- Shared cross-feature UI in `core/ui/components`.
- Avoid very large screen files; extract focused internal composables by product
  meaning.

Engineering rules:
- Prefer existing repo patterns and helper APIs.
- Keep changes scoped.
- Add abstractions only when they reduce real duplication or match local
  direction.
- Prefer structured APIs/parsers over ad hoc string manipulation.
- Do not create product behavior from localized strings.
- Keep comments sparse and useful.
- Document read paths should stay side-effect free. `getDocuments()`,
  `getDocument()` and `getDocumentFlow()` must not regenerate thumbnails or
  write to Room. Thumbnail self-healing lives in the explicit
  `RepairDocumentThumbnailsUseCase` maintenance path.
- Detail entry (2026-10-08, `docs/codex/DETAIL_ENTRY_SMOOTHNESS_PLAN.md`
  closed): Detail measures its dock and workspace once per screen through
  `DetailLayoutMetrics`; `DocumentDetailScreen` is one composition with one
  Scaffold from Loading on; the NavHost graph is built once
  (`AppNavGraphHost`) and destinations read shell values through state.
  Parameter data classes passed to composables use shared default lambda
  instances, never `= {}` (a new instance per construction on device, so the
  route never skips); see Development Rules, Compose Rules. Result against
  the pre-work baseline: heaviest layout
  -36%, app-attributed late frames -15%, page-ready -14 ms p50.
- Architecture split decision: the formal Gradle-module separation has started
  as a dedicated architecture cleanup and must continue in small behavior-
  preserving slices. Do not mix module moves with UX, storage format, Room
  schema, billing, navigation or privacy-contract changes.
- Modularization Slice 00 is the approved foundation: it added Gradle convention
  plugins, neutral test utility modules and a baseline arch-test for current
  monolith package-boundary debt without moving production code.
- Modularization Slice 01 moved privacy value objects/logger into
  `:core:privacy` and neutral common helpers into `:core:common`. Android-only
  common implementations such as `StringResourceProviderImpl` stay in `:app`.
  App code depends on these core modules; production modules must not depend on
  `:test-utils:*`.
- Modularization Slice 02 moved platform/security boundaries without behavior
  changes: `:core:platform` owns the `StringResourceProvider` contract while the
  Android `Context` implementation stays in `:app`; `:core:security` owns App
  Lock state, secure-window route policy and sensitive cache-cleaner contracts.
  App remains the Android/Hilt/Compose adapter for credential prompts,
  ViewModels and `FLAG_SECURE` window effects.
- Modularization Slice 03 moved storage boundaries without behavior changes:
  `:core:storage` owns `SecureDocumentStore`, encrypted document storage,
  document envelope crypto, PDF validation/rendering helpers, share/open/print
  FileProvider helpers and storage tests. The module depends on core privacy,
  common and security contracts, but does not import app document models; app
  maps `DocumentItem` to the storage-facing `ShareableDocument` boundary.
- Modularization Slice 04 moved shared Compose UI without behavior changes:
  `:core:ui` owns the BeamDocs design system, app theme, UI tokens, motion
  constants, `ThemeMode` and proven shared Beam components. Feature screens,
  ViewModels, Settings DataStore and app navigation remain in `:app`; app code
  imports shared UI from `:core:ui` instead of keeping app-local core UI files.
- Modularization Slice 05 moved JVM-safe domain ownership without behavior
  changes: `:domain:documents` owns document models, repository contracts,
  classification and Smart/OCR intelligence logic; `:domain:folders` owns
  folder models/contracts and category-folder aliases; `:domain:ocr` owns OCR
  status/scheduler/artifact contracts plus pure canonical OCR value contracts;
  `:domain:backup` owns the pure auto-backup scheduler contract/catch-up use
  case; `:domain:signatures` owns signature domain models. Android/storage/
  privacy-bound use cases such as export, storage migration and the
  privacy-logging `DocumentAnalyzer` remain in `:app` until the later data/OCR
  boundary slices.
- Modularization Slice 06 moved the documents Room/data boundary without
  behavior changes: `:data:documents` owns `AppDatabase`, document/folder/
  reminder/correction/OCR artifact entities and DAOs, migrations, mappers, and
  repository implementations for documents, folders, reminders and correction
  memory. `:app` remains the composition root for `Room.databaseBuilder`, Hilt
  bindings, WorkManager workers/schedulers and app-local export/OCR adapters.
- Modularization Slice 07 moved additional data/platform adapters without
  behavior changes: `:data:backup` owns backup/restore format, SAF backup
  readers/writers, auto-backup worker/scheduler and Android-bound backup use
  cases; `:data:ocr` owns the ML Kit OCR adapter plus OCR WorkManager
  processor/scheduler/observer; `:data:settings` owns the DataStore-backed
  settings repository; `:data:signatures` owns saved-signature image handling
  and PDF signing implementations. `:app` still owns app shell, root
  navigation, UI/ViewModels and Hilt binding aggregation.
- Modularization Slice 08 introduced the lightweight
  `:core:navigation-contract` module without behavior changes. It owns stable
  route strings/builders used by the app shell and future feature modules.
  Feature screens, ViewModels and `NavHost` orchestration remain in `:app`
  until the feature extraction slices. Boundary tests now guard that
  navigation contracts do not depend on app/data/feature implementation modules
  and that future `:feature:*` modules do not depend directly on each other.
- Modularization Slice 09 created `:feature:document`, `:feature:home` and
  `:feature:folders`. The current Home/List/Folders/Detail/Reminders UI and
  document-facing ViewModels moved into `:feature:document` as one coherent
  boundary because they still share `DocumentsRoute` and `DocumentsViewModel`;
  `:app` remains the navigation/composition root. `:feature:home` and
  `:feature:folders` are present as slice-ready modules for a later entry-point
  split that avoids forbidden `feature -> feature` dependencies. Shared
  strings are available through `:core:ui`; small contracts such as
  `PaywallSource`, billing gates, local trackers and document settings were
  lifted to core modules so feature code does not depend on `:app` or data
  implementations.
- Modularization Slice 10 created `:feature:scan`, `:feature:postscan` and the
  neutral `:ui:document-contract` presentation contract module without changing
  scan/import/save behavior. `:feature:scan` owns the current scan ViewModel,
  scanner API wrapper and scan cleanup policy; `:feature:postscan` owns the
  PostScanReview Compose route/screen/components. Shared document-detail UI
  models, PostScan/Detail palette helpers and small document presentation
  helpers live in `:ui:document-contract` so PostScan and Detail do not depend
  directly on each other. `:app` remains the navigation/composition root and
  passes the existing `DocumentDetailViewModel` through the
  `DocumentDetailController` contract for PostScan save/discard/share/open/print
  behavior.
- Modularization Slice 11 created `:feature:settings`, `:feature:backup`,
  `:feature:signatures` and `:core:scanner` without changing Settings, backup,
  App Lock settings, saved-signature or sign-document behavior. Settings UI and
  its backup/signature settings ViewModel moved to `:feature:settings`; the
  sign-document route/ViewModel moved to `:feature:signatures`; the shared ML
  Kit scanner wrapper moved to `:core:scanner` so scan and signature flows do
  not depend on each other as feature modules. `:feature:backup` is present as a
  slice-ready module; backup UI behavior still lives behind the Settings route
  until the backup contracts can be split further. `:app` remains the
  navigation/composition root.
- Modularization Slice 12 cleaned the app shell boundary without behavior
  changes. Root `NavGraph` now lives in the app-level `navigation` package
  instead of pretending to be `core.navigation`; `:core:navigation-contract`
  remains the route-string contract module. The old monolith package-boundary
  baseline is now empty, and `ModuleDependencyDirectionTest` is the permanent
  Gradle dependency-direction gate for production project dependencies. The
  former Settings-to-backup data exception was removed by Architecture
  Hardening Stage 2 Slice 5; do not add new feature-to-data or
  feature-to-feature dependencies.
- Architecture Hardening Stage 2 Slice 1 restored the privacy static test gate
  after modularization. `PrivacyLoggingStaticTest` now discovers production
  Kotlin sources from current module `src/main/java` roots, keeps the direct
  `Timber` exceptions limited to app bootstrap and the `PrivacyLogger`
  boundary, and reports violations with module, relative file and named pattern.
- Architecture Hardening Stage 2 Slice 2 closed the scan/import PDF URI
  boundary without behavior changes. The app-level PDF picker callback wraps
  the selected Android `Uri` in `OperationalUri` immediately, and
  `ScanViewModel.importPdf` now accepts only `OperationalUri` so scan UI state
  and ViewModel APIs do not expose raw SAF URIs.
- Architecture Hardening Stage 2 Slice 3 introduced `:core:settings` as the
  settings contract boundary without behavior changes. Settings UI, App Lock,
  fake billing and backup scheduling now depend on `SettingsRepository`,
  `BackupSettings` and `ThemeMode` from the core settings contract, while
  `:data:settings` keeps the DataStore-backed `DataStoreSettingsRepository`
  implementation. `:feature:settings -> :data:settings` is no longer an
  accepted transitional dependency.
- Architecture Hardening Stage 2 Slice 4 moved signature UI behind contracts
  without behavior changes. `:domain:signatures` now owns JVM-safe PDF signing
  contracts, preview/outcome models and signature placement models; the
  Android/SAF-facing saved-signature import contract lives in `:core:platform`
  as `SavedSignatureRepository` because it accepts `OperationalUri`.
  `:data:signatures` implements those contracts and remains the only module
  that owns saved-signature image processing and PDF signing implementation.
  `:feature:settings -> :data:signatures` and
  `:feature:signatures -> :data:signatures` are no longer accepted
  transitional dependencies.
- Architecture Hardening Stage 2 Slice 5 closed the backup UI boundary without
  behavior changes. `:domain:backup` now owns UI-facing backup result, restore
  preview, selected-ref, encrypted backup/restore result and wipeable password
  models. The platform-facing backup repository contract lives in
  `:core:platform` because it accepts `OperationalUri`; `:data:backup`
  implements that contract and keeps SAF, reader/writer, `.bdbak` and restore
  staging details internal. `:feature:settings -> :data:backup` is no longer an
  accepted transitional dependency, and `ModuleDependencyDirectionTest` now has
  no known production dependency-direction exceptions.
- Architecture Hardening Stage 2 Slice 6 hardened the architecture gates
  without behavior changes. `ModuleDependencyDirectionTest` now has no
  transitional exception path, verifies production Gradle dependencies, blocks
  `feature` production source imports of `*.data.*`, and keeps domain modules
  JVM-pure by rejecting Android framework, Room, Compose, Dagger and Hilt
  imports while allowing the existing `javax.inject.Inject` style.
- Architecture Hardening Stage 2 Slice 7 cleaned the app-shell navigation
  structure without behavior changes. `NavGraph` remains in `:app` as the
  composition root for launchers, App Lock, snackbar handling, bottom shell/FAB
  orchestration and scan/import result effects, while app-level destination
  wiring now lives in `AppDestinations.kt` and shell UI components in
  `AppShellComponents.kt`. `NavHost`, route wiring and protected flow behavior
  stay in `:app`; route strings, back behavior, Pro gates and scan/import/save
  flows were not changed.
- Audit closure follow-up from 2026-06-22 completed the P0 scan boundary
  cleanup without changing scan/import product semantics. `ScanViewModel` no
  longer imports Android `Activity`, `Intent`, `ActivityResultLauncher` or
  `IntentSenderRequest`, and it no longer owns `ScannerClient`. Starting a scan
  now emits only `ScanUiEffect.LaunchScanner(pageLimit)`. The app shell owns the
  Activity Result launcher, asks `:core:scanner` for the platform
  `IntentSenderRequest`, maps the raw Activity Result through
  `ScannerClient.parseResult(...)`, and calls
  `ScanViewModel.onScannerResult(ScannerResult)`. `ScanBoundaryTest` is the
  regression gate for this contract. Existing `SecureDocumentRead`
  FileProvider behavior remains a conscious narrow exception rather than a
  rebuild target. The Signature ViewModel platform hotspot cleanup is closed;
  package allowlist cleanup remains an explicit P3 follow-up.
- Architecture Hardening Stage 2 is closed as the current modular baseline.
  UI-facing feature modules consume core/domain contracts instead of data
  implementations, `:app` remains the composition root for navigation,
  launchers and Hilt binding aggregation, and the final gate passed with full
  unit tests, `:app:compileDebugKotlin`, `git diff --check` and a clean scoped
  status apart from local untracked build/QA artifacts.
- Architecture Hardening Stage 3 is implemented as the current boundary
  baseline: release-safe billing uses `ProAccessManager`, regression gates cover
  production source sets, scan/import and signing orchestration are behind
  focused use cases, Settings ownership is split by area, and backup boundary
  hygiene moved real platform/data ownership into `:data:backup`. Keep this
  baseline intact; remaining allowlisted package or UI-size cleanup should land
  only as focused follow-up slices.
- 2026-09-03 document deletion baseline (Room schema 30). Deleting a document
  has exactly one entry point: `DeleteDocumentUseCase` in `:domain:documents`.
  It cancels OCR for the document first, then delegates to
  `DocumentDeletionCoordinator` in `:data:documents`. All six former entry
  points - list, Detail, Detail post-scan, orphan cleanup, pending-scan discard
  and expired-pending cleanup - now go through it, and
  `ModuleDependencyDirectionTest` keeps it that way. Two of them cancelled no
  OCR at all before this, so a worker could run against a deleted document.
- Deletion order is load-bearing and must not be reordered. One Room
  transaction takes the artifact registry to `DELETED`, writes the journal or
  deletion-intent rows, and removes the document row last; files are deleted
  afterwards in a `NonCancellable` tail. A kill anywhere leaves a durable
  signal, never an orphaned file with no record: registered artifacts are
  finished by `ArtifactCommitJournalRecovery`, pre-registry ones by
  `LegacyArtifactDeletionRecovery`. Both run at the start of
  `ArtifactMaterializationWorker`, before materialisation.
- Migration 29 -> 30 adds `legacy_artifact_delete_intents`. The row holds a
  random intent id, never a path; the locator itself is encrypted outside Room.
  See the artifact deletion boundary in
  `BeamDocs_Security_Privacy_Architecture.md` for what may and may not be
  deleted, and why a failed decrypt is never read as consent.
- Pre-RC sequencing is now release-first. Before optional large-screen UI
  refactors, run the release gates in this order: baseline/scope cleanup,
  billing/Pro boundary verification, privacy/trust release gate, OCR/Smart
  release asset gate, then main workflow smoke. Settings/PostScan/FolderHub/
  SignDocument refactors remain optional maintenance before RC and must be
  behavior-preserving.
- 2026-06-15 UI polish baseline, updated 2026-06-29: the Home `BeamDocs`
  wordmark keeps the brand serif style, while ordinary top-level screen titles
  use the modern sans-serif `BeamScreenTitleStyle`/`BeamTopLevelHeader` path.
  Top-level headers should preserve a stable 48dp minimum row and centered
  action alignment so titles do not visually jump between bottom-nav tabs.
- 2026-06-15 shell visual baseline: bottom navigation uses
  `BeamSurface.bottomNavigationContainer` instead of the generic floating
  surface. Light theme uses the muted shell surface for a slightly darker,
  clearer dock; dark theme keeps the raised dark surface. Do not tune bottom
  navigation by changing dropdown/sheet/bulk-action `surfaceFloating`.
- 2026-06-15 App Lock lifecycle fix: changing theme or language must not relock
  an already-unlocked active session. App Lock now requires a real background
  timestamp before applying the timeout policy; configuration changes are not
  treated as user backgrounding. Real app backgrounding still locks immediately
  when App Lock is enabled.

## Verification Commands

After meaningful Android changes:

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"; $env:ANDROID_SDK_ROOT=$env:ANDROID_HOME; .\gradlew.bat :app:compileDebugKotlin --console=plain
```

When logic changes or tests are affected:

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"; $env:ANDROID_SDK_ROOT=$env:ANDROID_HOME; .\gradlew.bat :app:testDebugUnitTest --console=plain
```

Useful targeted checks:
- Document Intelligence benchmark/tests:
  `:app:testDebugUnitTest --tests "com.rafaelpaula.beamdocs.documents.domain.intelligence.*" --console=plain`
- QA exporter tests:
  `python scripts/test_export_ocr_qa_from_db.py`

Gradle/Kotlin daemon can be flaky on this machine. If the daemon connection
fails but Gradle falls back and ends with `BUILD SUCCESSFUL`, treat the run as
passed. Use `--no-daemon` when stability matters.

## Device QA

Reference device:
- `7280e13d` / A065 / Android 16.

Use `docs/qa/release-qa-matrix.md` for durable device/release coverage and Git
history for completed QA narratives. Keep only current blockers or active QA
risks in this file.

Current device-QA constraints:
- Validate touched UI at Polish/German and 150%/200% font scale when practical.
- The reference A065 device remains useful, but a successful smoke on it is not
  a release-wide claim.
- Open since 2026-08-22: the reminder path has no device QA yet. Cover the
  notification permission prompt and the disabled-app/disabled-channel copy on a
  fresh Android 13+ install, two `Dodaj termin` entries in PostScanReview
  producing one record, a notification tap under App Lock and during a running
  scan, a today-after-09:00 due date showing disabled options and firing nothing,
  a time-zone change keeping the chosen local time, and both new picker rows at
  Polish/German with 150%/200% font scale.

Smart Recognition V1 current baseline:
- Final user-visible decisions remain rule-based. Release binds
  `NoOpDocumentTypeModelClassifier`; LiteRT/model assets are debug/benchmark
  only until a real redacted-fixture benchmark justifies release inclusion.
- Classifier, correction-memory and benchmark work stays local, privacy-safe and
  must not persist or log raw OCR, entity values, document names, paths or URIs.

### Smart Recognition implementation baseline
- Debug/benchmark-only implementation: DI uses the Android LiteRT Interpreter runtime binding for
  `document_type_v1.tflite` as a shadow-only signal. Release DI binds
  `NoOpDocumentTypeModelClassifier`; LiteRT remains available only for
  debug/benchmark tests and fallbacks.
- Runtime is lazy and failure-safe: initialization or inference failure returns
  `null` without blocking document analysis or app startup, and repeated failures
  are suppressed after the runtime is disabled. Logs stay technical and do not
  include raw OCR text, entity values, issuer names, file names or raw feature
  vectors.
- Benchmark output now reports `model_runtime_available`, `model_signal_count`,
  `model_coverage_percent`, model agreement and model latency while preserving
  rule-selected final decisions.
- Verification passed: targeted `documents.domain.intelligence.*` unit tests,
  `:app:compileDebugKotlin --console=plain`, `:app:assembleDebug
  --console=plain`, dependency inspection, APK asset inspection, `git diff
  --check`, and an A065 / Android 16 instrumented native runtime smoke test.
- Dependency inspection confirmed `com.google.ai.edge.litert:litert:1.4.2`
  plus transitive `litert-api:1.4.2`; legacy `org.tensorflow:tensorflow-lite`
  is absent. APK contains only `assets/models/document_type_v1.tflite` from
  model artifacts and no training fixtures, metrics or exported CSV. Debug APK
  grew from 65,040,119 bytes to 85,098,752 bytes (+20,058,633 bytes).
- Rafael approved Slice C as implementation Done with follow-up QA. The
  `1.4.2` LiteRT Interpreter API path is a conscious compatibility pin, not a
  latest-version claim: newer `2.1.x` artifacts were rejected for this slice due
  to Kotlin/API compatibility, and `2.0.3` CompiledModel failed native buffer
  creation on device.
- Final Smart Recognition behavior remains unchanged and rule-based. The parent
  epic remains `In Progress / P1` until QA / Decision Gate decides whether the
  model should ever influence final decisions.
- QA / Decision Gate follow-up decision: LiteRT shadow runtime is now
  debug/benchmark-only. Release binds NoOp and excludes the LiteRT dependency
  and `document_type_v1.tflite`, because the model still has no user-visible
  value and the prior APK size increase was not justified for release. The
  next model step should be a real LiteRT benchmark over the fixture set, not
  the fake-runtime benchmark, reporting coverage, agreement/disagreement,
  confidence, latency, per-type behavior and high-confidence wrong cases.
- Local Smart Recognition v1 Slice 3 is implemented as a domain-only confidence
  guard. User-facing Smart suggestions now require type-specific minimum
  evidence packs for invoice, receipt, bank, insurance, official/tax, medical,
  car, housing/contract and work categories instead of accepting any single base
  signal. Strong conflict guards prevent invoice suggestions from amount/date-
  like support alone, block IBAN-only bank suggestions, keep receipt-with-NIP
  from becoming an invoice, and suppress high-confidence invoice suggestions for
  pro forma/offer contexts. The change does not add cloud processing, UI wiring,
  model influence, data-model changes or raw OCR/entity logging.
- Local Smart Recognition v1 Slice 4 is implemented as Correction Memory Safety
  for document-type confidence only. Learned type memory stores a privacy-safe
  signal fingerprint built from stable signal buckets, entity/structure types,
  evidence-pack state and conflict keys, not raw OCR, vendor strings, entity
  values or file paths. A learned boost can only promote an already eligible
  base `MEDIUM` Smart Recognition result to `HIGH`; it cannot replace a missing
  evidence pack, beat a strong conflict, create a suggestion from `LOW`, or
  change the selected document type. Existing folder/title correction memory is
  unchanged. If the user makes a wrong correction and never scans another
  document from the same issuer, there is no later local interaction from which
  BeamDocs can learn the repair.
- Local Smart Recognition v1 Slice 6 is implemented as a domain-local corpus
  benchmark/report over the synthetic privacy-safe fixture corpus. The gate
  reports expected vs actual type, strength, score, top/second candidate,
  margin, stable evidence keys, conflict keys, forbidden high-confidence hits
  and abstention rate. It fails on high-confidence wrong predictions,
  non-abstaining negative/adversarial cases, forbidden high-confidence types
  and report output that leaks raw fixture text, paths, SAF URIs, emails or
  synthetic entity-like values. The report is test/QA local only and does not
  change runtime Smart Recognition, UI wiring, model influence or logging.

Correction Memory V2 current baseline:
- `Correction Memory V2 - Shadow + Folder` is implemented. It added V2 Room
  storage/migration, DAO support, privacy-safe
  normalizers, repository APIs, shadow title-pattern learning, V2 folder
  ranking, pruning and demotion by memory `sourceRuleId`, while preserving the
  V4.0 folder-memory fallback.
- Title learning records only explicit user corrections such as rename,
  manually changed PostScanReview save and explicit suggestion apply. It does
  not learn from Save alone when the user did not touch the name.
- Folder learning records explicit save/move/apply actions only. V2 folder
  suggestions require a clear winner and fall back to V4.0 memory, category
  preference, category aliases/defaults or no folder when confidence is weak,
  tied or demoted.
- **Supersedes 2026-09-26 (OCR naming quality, slice 6, Rafael):** a tied or
  demoted V2 folder rule no longer falls back to V4.0 memory; that fallback
  masked the conflict with the legacy counter, which is never demoted. V4.0
  answers only when no V2 folder rule points at an existing folder, or to
  confirm a clear but immature V2 leader (below 70 points) with its own counter
  (keeps the two-correction threshold). Folders that no longer exist are
  dropped before ranking, in V2 and V4.0 alike, so a deleted folder can neither
  win nor narrow a live folder's lead. A memory conflict names no folder; the
  category preference or a single alias may still suggest one. Thresholds,
  keys and schema are unchanged. `CorrectionMemoryFolderRanking` in
  `:domain:folders` owns the ranking; `CorrectionMemoryRuleScore` in
  `:domain:documents` owns the rule score for folder, title and type memory.
  Rules and counters of a deleted folder stay in the database (cleanup on
  delete is a write change, not part of this slice).
- `Correction Memory V2 - Learned Title Proposal` is implemented. Learned title
  memory is now surfaced only as an explicit
  proposal to accept in PostScanReview/Detail when the signal is strong
  (`positiveCount >= 3`, score `>= 75`, score gap `>= 20`, zero negatives and
  matching safe title pattern). BeamDocs does not automatically overwrite the
  document name.
- Localized learned-title strings were added for EN/PL/DE/ES/FR/IT/NL/PT.
  Screenshot QA was deferred because this was a narrow proposal/string slice;
  PL/DE label length should still be checked during the next visual QA pass.
- `Correction Memory V2 - Pro Auto-Prefill` is implemented after Rafael
  approved the Slice 3 direction. For Pro users only,
  PostScanReview can auto-fill the pending document name when a learned title
  signal is very strong: proposal gate passed, positive count >= 5, score >=
  90, score gap >= 25 and zero negatives. Saving an untouched auto-filled title
  renames the pending document but does not increase title positive count.
  Manual typing, Smart name apply and learned-title `Use name` remain explicit
  title corrections. Free behavior, Detail behavior, folder learning, billing,
  OCR, Smart final decisions and the data model were not changed.
- Verification passed for the combined V2 work: Correction Memory targeted unit
  tests, `documents.domain.intelligence.*` unit tests, focused
  `DocumentDetailUiModelTest`, `compileDebugKotlin` and `git diff --check`
  with only existing CRLF warnings. Screenshot/device QA for Slice 3 was
  deferred; one Pro PostScanReview smoke with a seeded strong learned-title rule
  should still verify auto-fill, undo, manual edit and Save learning behavior on
  device.
- Follow-up fix from Rafael's repeated-scan test: learned title memory now
  returns its own safe display title from the winning V2 title rule, so a
  learned value such as `MANDAT` can surface as `Mandat` even when the current
  Smart/OCR suggested name is still a generic `Scan 2026...` value. The proposal
  threshold now matches the intended three explicit corrections: positive count
  >= 3, score >= 75, score gap >= 20 and zero negatives. Pro auto-prefill still
  requires the stronger Slice 3 thresholds.
- Learned title date-pattern shadow logic is implemented. Short allowlisted
  manual titles such as `Mandat`, `Faktura` and `Kontoauszug` now learn
  versioned V1 pattern keys such as `TITLE_PATTERN_V1|MANDAT|DATE` or
  `TITLE_PATTERN_V1|KONTOAUSZUG|MONTH_YEAR` instead of a fixed dated string.
  Shadow `suggestedTitle` uses best title date order: trusted document date,
  document period, then scan/save date. UI learned-title proposals now consume
  these versioned keys only as a safe base title without the shadow date, for
  example `TITLE_PATTERN_V1|MANDAT|DATE` displays and auto-prefills as
  `Mandat`. This avoids copying weak OCR/Smart dates into the visible name
  while still allowing short manual titles to be learned.
- Learned title selection uses a dominant-candidate policy. A one-off alternate
  manual title such as `Mandacik` should be recorded as a candidate, but it must
  not hide a much stronger existing learned title such as `Mandat`. If competing
  titles have similar strength, BeamDocs should suppress auto-prefill/proposal
  rather than guessing.
- PostScan review: the top bar shows the name Save would actually write - the
  draft, or the document's own name - and never an unapplied Smart suggestion.
  The review has no inline name field, so that title is the only name the user
  sees; showing a recognized-but-unapplied name there promised a rename Save
  never performed and the original import filename was saved instead. A proposed
  name is offered by the Smart strip behind an explicit "Use this name" CTA, and
  becomes the title only once it has been applied to the draft. Accepting from
  the strip records a name-only confirmation; it must not be folded into the
  sheet decision, which would teach folder learning a choice the user never
  made.
- The same rule covers the OCR race. Save takes the name from the draft at the
  moment of the tap. If full OCR finishes after that tap, Save must not wait for
  it and must not rename the document afterwards: the title stays the draft name
  that was saved, and the late suggestion surfaces in Detail on the stored
  document instead. PostScan auto-apply is therefore frozen once saving starts -
  applying a result the save is not writing would put a name in the title that
  no longer matches what was persisted.
- PostScan name auto-apply does not read the confidence band at all. The gate is
  recognized type + issuer + date, fed exclusively from full-OCR fields on the
  document, so a pre-save header suggestion is structurally review-only whatever
  its band - by design, since the header pass runs before OCR. The gate is
  date-only despite older "date or number" wording: the analysis document number
  never leaves the domain pipeline and is not persisted, so widening the rule
  would need a new column and a migration. Deferred, not decided.

Release QA uses `docs/qa/release-qa-matrix.md` for light/dark, PL/DE,
360dp-class width, 100/150/200% font scale, core workflow and trust/App Lock.
Treat it as a release-candidate activity; keep follow-up fixes narrow.

## Open Follow-Ups

- 2026-09-13 large-import fix: envelope decryption reuses output buffers instead
  of CipherInputStream's repeated message-sized allocations. After nine seconds
  on an import session review without readiness, the shell exposes the existing
  review and discard confirmation; it never automatically discards. Verification
  and remaining user device QA: `docs/codex/LARGE_PDF_IMPORT_PLAN.md`.

Near-term:
- Smart Naming V2 approved slices A-G are now implemented. Detailed mode may
  use only a shortened, validated document number; amounts remain excluded from
  names. Smart Naming V2 Slice G:
  OCR now carries the `DocumentNameDecision` through the local analysis result
  and persists only safe UI aggregates (`namingFinalPrivacyBand` and
  `namingSuppressedFieldCount`) on the document row. PostScanReview and Detail
  use those aggregates to show a calm `Kept private` / localized privacy hint
  when sensitive naming fields were suppressed. The UI still does not expose raw
  OCR snippets, issuer/title/entity values, paths, URIs or technical
  suppression reason codes.
- Document name source tracking is implemented as an additive Room v21 contract
  and Smart list-title policy. `DocumentNameSource` distinguishes `GENERATED`,
  `USER` and `SMART_APPLIED`; existing rows migrate to `USER`, new scan/import
  rows are marked `GENERATED`, manual rename/save edits mark `USER`, and
  explicit Smart name apply marks `SMART_APPLIED`. Lists may show a Smart
  suggested title only for `GENERATED` documents when OCR is `DONE`, Smart
  confidence is detected, `namingFinalPrivacyBand` is `HIGH`, and the suggestion
  is non-blank and different from the stored display name. This is presentation
  only: BeamDocs does not rename the document or persist the list title to Room.
- Smart Naming + Smart Organization Quality Pass Slice 7c resolves the UI name
  language in `:data:ocr` and passes it separately from OCR language detection.
  New pre-save and full-OCR type labels follow the app UI language, while OCR
  language and extracted document titles remain unchanged. It does not migrate
  or rename existing `USER` or `SMART_APPLIED` document names.
- Backlog: design and ship a public Pro Smart Naming automation toggle before
  enabling any automatic rename behavior. The toggle must be clear enough to
  preserve user trust, reuse the shared privacy/quality guards, and include
  tests proving low-confidence, `USER` and `SMART_APPLIED` names cannot be
  silently replaced.
- Backlog: revisit the Detail Smart/Pro prompt so it reads as part of document
  organization instead of a loose hint. Preferred direction: a compact Smart
  Organization row such as `Smart: Praca` + `PRO`, with clear copy that
  automatic organization requires Pro, without reintroducing the removed static
  metadata card on the main Detail surface.
- Backlog: global Correction Memory management in Settings, such as a list of
  all issuers with learned patterns, remains outside the current Detail-scoped
  forget action until real usage shows it is needed.
- Extend `BeamUi.AdaptivePolicy` to remaining shared components when touched.
- Re-check Paywall and Signature large-font behavior when those screens are
  touched again, but Slice 06's immediate button/preview regressions are fixed.
- Keep OCR/Smart recognition quality guarded by fixtures before expanding
  claims.
- Keep the trust-layer baseline intact: encrypted storage, `.bdbak` backup,
  staged restore, migration, readable-cache cleanup and App Lock are implemented
  architecture, not open product questions. Future changes need targeted
  regression tests and privacy notes.
- Continue Smart Recognition V1 only through QA / Decision Gate work. Release
  stays NoOp and LiteRT remains debug/benchmark-only until a real benchmark
  over redacted fixtures justifies shipping model runtime/assets.
- Smart Recognition QA / Decision Gate must include manual scan/import flow
  verification, logcat privacy check, benchmark snapshot (`runtimeAvailable`,
  `modelSignalCount`, coverage percent, p50/p95 latency and high-confidence
  disagreements), release-size verification and confirmation that model output
  still does not affect final user-visible decisions.
- Run a focused Pro PostScanReview smoke for Correction Memory V2 auto-prefill
  with a seeded strong learned-title rule, including undo, manual edit and Save
  learning behavior.

Release blockers:
- Verify the Stage 3 billing/Pro release boundary before release and confirm no
  hidden entitlement bypass remains in release builds.
- Keep pending-vs-committed scan/import semantics covered by QA.
- Re-check memory/page/file-size guards for large PDFs in import/OCR/signing
  with device or targeted tests where practical.
- Confirm release builds exclude debug-only LiteRT/model assets unless a later
  explicit release decision changes that.
- Re-check due-date notification privacy, especially lock-screen previews and
  document-title exposure.
- Run a final Error States Map re-audit shortly before deployment, after the
  main workflow is stable. Treat it as release hardening for scan/import/save,
  OCR partial/failure, share/open/print and signed-copy failures rather than
  near-term feature work.

Important P1 follow-ups:
- One real-phone OCR v1 smoke pass before treating OCR v1 as fully
  device-validated.
- Privacy-safe QA exporter redaction parity with app-side detectors when new
  fixture types appear.
- Focused backup/restore release smoke for `.bdbak`, wrong password, tamper,
  merge-as-new and post-commit OCR scheduling behavior.
- Split remaining oversized Compose screens.
- Shared token reconciliation.
- Instrumented smoke tests.
- Device QA for the PostScan Smart strip's two-action layout at 150%/200% font
  scale, where the actions stack below the text. German "Diesen Namen
  verwenden" is the long case.
- Decide whether PostScan name auto-apply should accept a document number in
  place of a date. It needs the analysis number persisted first (new column,
  migration), so it is a scoped decision, not a fix.
- Sweep the whole app at a forced display density (`display_density_forced`
  above the physical value, e.g. 540 on a 420dpi device) and list every
  surface that clips. The reminder date/time pickers were the first hit and
  are fixed; the sweep is what proves nothing else hard-codes a width wider
  than the screen. Font scale is a separate axis and does not cover it.

## Historical Notes Policy

Do not re-add long chronological logs to this file. If detailed history is
needed, use Git history and committed plan documents. This file
should answer: what BeamDocs is now, what decisions are current, what patterns
to follow, and how to verify changes.
