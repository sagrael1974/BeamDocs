# Architecture cleanup — layering, dispatchers and single implementation sites

**Status (docs audit 2026-10-21):** historical. Closed with slice 19; the
successor was `ARCHITECTURE_REVISION_PLAN.md`. Current architecture:
`ARCHITECTURE.md`.

Companion to `UI_STRUCTURE_REFACTOR_PLAN.md`, which owns the oversized Compose
screens. This plan owns everything below the composable: dispatcher ownership,
the missing use-case layer, duplicated protected-area rules, module hygiene and
the gates that keep all of it from regrowing.

The two plans share exactly one file (`PostScanReviewScreen.kt`) and are
sequenced so they never touch it in the same slice.

## Problem

The declared architecture is sound and the module graph is clean — no
feature→feature, domain→data, data→feature or core→feature dependency exists,
and `domain:*` is genuinely JVM-pure. The damage is one level down.

`domain/documents/.../usecase/` holds two files. Every multi-repository write
sequence therefore lives in a ViewModel, which is why `DocumentDetailViewModel`
carries 17 constructor dependencies and 1 438 lines, and why the app's core
scan→save semantic is a 7-step sequential workflow inside a
`viewModelScope.launch` with no coverage outside that ViewModel.

The same absence shows up as blocking file IO on the main thread, as the Pro
creation limit resolved independently at four preflight sites, and as
folder-learning logic repeated four times in one file.

None of this happened against the rules. `BeamDocs_Development_Rules.md` already
says business logic does not belong in composables and that ViewModels must not
own raw file APIs. Those rules sat in a progressively-disclosed file and nothing
enforced them.

## Outcome

Observable done-state:

- No file, database or full-list work executes on `Dispatchers.Main`.
- Every protected-area rule — entitlement, reminder scheduling, scan/save — is
  implemented once and invoked from wherever it is needed. Invocation count is
  not the metric; a duplicated *decision* is.
- `DocumentDetailViewModel` and `DocumentsViewModel` are within the AGENTS.md
  limits (400 lines, 8 constructor dependencies).
- The architecture gate fails on a new split package, a `core:*`→`domain:*`
  edge, an `androidx.*` import in `domain:*`, and an oversized ViewModel.

Acceptance signal: `:app:testDebugUnitTest --tests "…architecture.*"` green with
every baseline list strictly smaller than at the start of the plan.

## Constraints

Protected areas touched, each requiring explicit scope from Rafael and a
`BeamDocs_Project_Memory.md` update before implementation: billing/Pro gates
(slice 6), due-date/reminder scheduling (slice 7), analytics semantics
(slice 8), Smart Organization rules (slices 9, 10, 11), scan/import/save
semantics (slice 10), backup/restore behaviour (slice 15).

Seven of nineteen slices are protected. That is the honest cost of this plan:
the logic worth extracting is exactly the logic that is protected.

Priority order follows `AGENTS.md`: data safety before core reliability before
maintainability. That is why dispatcher correctness leads and cosmetic module
hygiene trails.

Out of scope, deliberately:

- **Screen splits.** Owned by `UI_STRUCTURE_REFACTOR_PLAN.md`. Note its
  measurement table is stale: `DocumentDetailScreen.kt` is now 342 lines and
  `FolderHubContent.kt` 463, so its slices 7–11 have effectively landed. What
  remains there is slice 6 (post-scan body split, 546-line
  `PostScanReviewContent`) and `SignDocumentScreen.kt` at 1 791 lines, which
  that plan measured but never assigned a slice.
- **Hilt binding migration.** `BeamDocs_Development_Rules.md` line 402 states
  `:app` owns binding aggregation "until their later slices". Moving the 29
  bindings out of `AppModule` is that slice; it is not folded in here.
- **detekt / ktlint.** No CI exists (`.github/workflows` is absent), so a second
  static-analysis surface would run only when invoked by hand. The existing
  architecture test already walks every production Kotlin file.

## Approach

Enforcement first, then correctness, then extraction, then hygiene.

Gates lead because three of them cost nothing today — they have zero current
violations — and because a gate landed after a cleanup is a gate that never
observed the regression it exists to prevent. The size-limit gate is the one
exception: it lands last, after the code fits, so it is not suppressed on day
one.

Two in-repo files are the reference shapes and should be read before starting:
`SignDocumentViewModel` (five injected use cases, no direct repository writes)
and `PdfViewerViewModel` (two dependencies behind locally-defined interfaces,
correct cancellation). `DocumentViewer.kt` with `DocumentViewerStateTest` is the
reference for extracting decision logic into tested pure functions.

Rejected: a `domain:intelligence` module split (the pure classifiers are already
correctly placed and dependency-free); rewriting `SecureDocumentStore` as a
suspend interface (large blast radius for a problem four `withContext` calls
and one constructor change solve).

---

# Part 0 — Gates that cost nothing

## Slice 1 — Close the three free gate gaps — completed

**Landed as** `55aed64f` ("Harden architecture dependency gates"), before this
plan was written up. Verified on 2026-08-16: `domainPurityViolation` now matches
all `android.` and `androidx.` prefixes, `core-must-not-depend-on-domain` exists
with the two documented exceptions (`:core:platform`, `:core:settings`), and
`production-must-not-depend-on-test-utils` can fire because dependency *targets*
come from the unfiltered `includedDependencyTargets()`.

**Intent.** Three rules the test appears to enforce but does not. All have zero
current violations, so each lands without a baseline.

**Scope.** `app/src/test/java/com/rafaelpaula/beamdocs/architecture/ModuleDependencyDirectionTest.kt`

1. `domainPurityViolation` (line 306) checks five prefixes; `androidx.lifecycle`,
   `androidx.work` and `androidx.paging` pass. Widen to all `androidx.` and all
   `android.`. Verified: zero hits across all five domain modules today.
2. Add `core-must-not-depend-on-domain` to `forbiddenDependencyReasons`
   (line 209) with a two-entry allowlist — `:core:platform` and `:core:settings`
   — each naming owner, reason and removal plan per the convention at line 199.
3. `includedModules()` (line 275) filters `:test-utils:` out entirely, so the
   documented "production must not depend on test-utils" rule can never fire.
   Add an unfiltered variant used only for the dependency *target* side.

**Verification.** `.\gradlew.bat :app:testDebugUnitTest --tests "com.rafaelpaula.beamdocs.architecture.*" --console=plain`

**Done marker.** Three new assertions green; no allowlist entry without an owner.

**Risk.** None. Test-only change.

## Slice 2 — Repair the gate harness — completed

**Landed as** `b0221354` ("test: repair architecture gate harness"). Verified on
2026-08-16: both tests resolve `rootDir` by walking up to the directory holding
`settings.gradle.kts`, `MonolithPackageBoundaryTest` scans every included module
and asserts a non-empty file count, and `toBeamLayer` matches `"ui" in parts`
before `core`, so `core.ui.*` classifies as `Ui`.

**Intent.** Two defects that silently narrow existing coverage.

**Scope.**
- `ModuleDependencyDirectionTest.kt:372` — `rootDir = File("..")` resolves
  against the test JVM working directory. Anchor it explicitly.
- `MonolithPackageBoundaryTest` — reads `File("src/main/java")`, i.e. `:app`
  alone, with an empty baseline, so its `data-imports-ui` and
  `core-imports-feature-ui` rules run over no library module. Its `toBeamLayer`
  also classifies `core.*` before `ui.*`, so `core.ui.*` always resolves to
  `Core` and the second rule can never fire.

**Verification.** Same command as slice 1, plus confirm the rules now report a
non-zero scanned-file count.

**Done marker.** Both tests scan every included module; layer classification
returns `Ui` for `core.ui.*`.

**Risk.** Low — may surface pre-existing violations. Record them as a baseline
with owners; do not fix them in this slice.

---

# Part 1 — Correctness: get IO off the main thread

## Slice 3 — Wrap the three unguarded repository methods — completed

**Landed as** `a957abfa` ("fix(documents): run storage maintenance on repository
IO"). Verified on 2026-08-16: `deleteDocument`, `cleanupPendingDocumentsOlderThan`,
`getReadyOcrLayoutJson` and `repairThumbnails` all open with
`withContext(dispatchers.io)`, and the store constructor no longer does IO — the
cache sweep moved behind `SecureDocumentStore.cleanupExpiredCaches()`, called
from `cleanupPendingDocumentsOlderThan` on the repository IO dispatcher.
Still not verified: the StrictMode device pass named below.

**Intent.** `SecureDocumentStore` is a fully blocking, non-suspend interface and
`DocumentsRepositoryImpl` wraps only some calls in `withContext(dispatchers.io)`.

**Scope.** `data/documents/.../repository/DocumentsRepositoryImpl.kt`
- `deleteDocument:356` — no `withContext`; calls `deleteStoredOcrArtifacts`
  (two DAO reads plus up to six artifact deletions) and `deleteArtifact` twice,
  each reading an envelope header and sweeping two cache directories.
  Reached from `DocumentsViewModel.confirmDelete:607`, which loops N ids
  sequentially on `Main` — a 20-document bulk delete is 20× that cost on the UI
  thread.
- `cleanupPendingDocumentsOlderThan:364` — deletes PDFs, thumbnails and OCR
  artifacts for every stale draft. Triggered 2.5 s after Home appears via
  `DocumentsViewModel.init` → `scheduleStartupMaintenance:71`.
- `getReadyOcrLayoutJson:154` — decrypts to a temp file via `readTextArtifact`.
  Called from an IO coroutine today, but nothing enforces it.
- `repairThumbnails:161` — no `withContext` either. Walks `dao.getAllSnapshot()`
  and calls `repairMissingThumbnail` per row, then `repairDuplicateThumbnails`.
  Without it the done marker below cannot be met.

**Separate problem, same slice.** `EncryptedSecureDocumentStore:42-48` runs
`cleanupReadableCache` and `cleanupReadableThumbnailCache` in a `@Singleton`
init block, on whatever thread first injects it — the main thread, for a
ViewModel-injected singleton. `withContext` cannot fix this: a constructor
cannot suspend, and launching from init leaks an uncontrolled scope. The IO must
leave the constructor entirely and run through an explicit startup path
(an idempotent `cleanupExpiredCaches()` called from the existing maintenance
scheduler). Treat it as its own commit inside the slice.

**Verification.** `.\gradlew.bat :data:documents:test --console=plain`, then
StrictMode disk-read/write on the delete and cold-start paths on device.

**Done marker.** No `documentStore` or file call in `DocumentsRepositoryImpl`
outside a `withContext(dispatchers.io)` block, and no IO in any
`core:storage` constructor.

**Risk.** Low. Behaviour-preserving; ordering within each method unchanged.

## Slice 4 — `flowOn` the two list pipelines — completed 2026-08-16

**Intent.** `DocumentsViewModel.uiState:187` sorts the library, maps every
document through `SimpleDateFormat`, does a linear `folderList.find` per
document, then runs `applyQuickFilter` six times over the full list for
`HomeViewCounts` — all on `Dispatchers.Main.immediate`, with no `flowOn` before
`stateIn`. `homeUiState:315` repeats it.

**Scope.** `feature/document/.../ui/list/DocumentsViewModel.kt`. Inject
`CoroutineDispatchers` (the VM does not currently take it) and insert
`.flowOn(dispatchers.default)` on both chains. Second, cheap win: hoist
`folderList` into a `Map<Long, String>` once per emission.

**Required first step, not a caveat.** `updateCurrentThumbnailRefs` (called at
`:200` and `:328`) mutates `MutableStateFlow`s from inside the `combine` block.
That is already concurrency-questionable and becomes a genuine race once the
chain runs off-main. Lift the mutation out of `combine` — into a separate
`collect` on the emitted state, or into slice 12's resolver — and land that as
its own commit **before** adding `flowOn`. Do not ship both in one step.

**Verification.** `.\gradlew.bat :feature:document:test --console=plain`; the
existing `logUiStateTiming` output (`:282`, `:359`) is the before/after measure.

**Done marker.** Both chains carry `flowOn`; timing log shows main-thread time
reduced on a library of 200+ documents.

**Risk.** Medium — the thumbnail side-effect above is a real ordering hazard.

**Landed as** `6dcf709c` (thumbnail-ref mutation lifted out of `combine` into
`onEach`) and `3f1e47b7` (`flowOn(dispatchers.default)` on both chains plus the
`folderNamesById` map hoist), in that order.

## Slice 5 — Stop probing the filesystem per Room emission — completed

**Landed as** `4b5fd759` ("Move detail file availability to repository").
Verified on 2026-08-16: `SecureDocumentStore` no longer appears anywhere in
`DocumentDetailViewModel`.

**Intent.** `DocumentDetailViewModel:252` calls `documentStore.exists(doc.fileUri)`
inside a `collect` launched with no dispatcher (`:237`), i.e. a `File.exists()`
on every document and reminder change.

**Scope.** Not an asynchronous re-check after the UI is already published — that
produces a visible flip from "present" to "missing". The repository should carry
availability as part of the document it emits, resolved on its own IO
dispatcher, so the UI never renders an unverified state. This also removes the
last use of the `documentStore` dependency injected at `:78` — a storage
primitive in a ViewModel, which `BeamDocs_Development_Rules.md:90` already
forbids.

**Verification.** `.\gradlew.bat :feature:document:test --tests "*DocumentDetailViewModelTest*" --console=plain`

**Done marker.** `SecureDocumentStore` no longer appears in the
`DocumentDetailViewModel` constructor. Dependency count 17 → 16.

**Risk.** Low.

---

# Part 2 — One implementation site per protected rule

Both slices here touch protected areas. Get explicit scope first.

## Slice 6 — `CheckDocumentCreationCapacityUseCase` **[DONE 2026-08-16]** **[PROTECTED: billing]**

**Intent.** There are **six** call sites of
`DocumentCreationPolicy.allowsCreation`, not three, and they are not
interchangeable:

| Call site | Kind |
|---|---|
| `DocumentsDao.kt:55` | inside a DAO transaction |
| `DocumentsDao.kt:130` | inside a DAO transaction |
| `CreateA4CopyUseCase.kt:124` | preflight |
| `SaveSignedCopyUseCase.kt:118` | preflight |
| `ScanViewModel.kt:184` | preflight |
| `CreatePendingScanSessionUseCase.kt:163` | preflight |

The two DAO checks are the **atomic** guard: they run inside the transaction
that commits the row, and they are what actually prevents a race between two
concurrent saves. The other four are preflight checks that decide whether to
show the paywall before doing work.

**Scope.** Centralize only the preflight half. One
`CheckDocumentCreationCapacityUseCase` in `domain:documents` owning limit
resolution (Free vs Unlimited) and the preflight decision; the four preflight
call sites inject it. **The DAO transaction checks stay exactly where they
are.** Removing them to satisfy a "one call site" rule would delete the race
protection and silently allow over-limit commits.

This is the concrete meaning of the single-implementation-site rule added to
`AGENTS.md`: one implementation of the *policy*, invoked from wherever it is
needed — not one invocation.

**Verification.** `.\gradlew.bat :domain:documents:test :data:documents:test --console=plain`
plus the three feature suites. Manual: hit the free-tier limit from each of the
four preflight entry points and confirm identical paywall behaviour; then
confirm the DAO still rejects an over-limit insert when the preflight is
bypassed.

**Done marker.** Free/Unlimited resolution exists once. `DocumentsDao` retains
its two transactional checks.

**Risk.** Medium. Entitlement behaviour must not shift, and the DAO guard must
survive review pressure to "finish the consolidation".

## Slice 7 — Use the reminder use case that already exists **[PROTECTED: reminders]**

**Intent.** `DeleteDocumentReminderUseCase` does exactly `deleteReminder` plus
`reminderScheduler.cancel`. `DocumentsViewModel` uses it correctly (`:628`);
`DocumentDetailViewModel.deleteDocumentReminder:1253` reimplements it inline.

**Scope.** Swap two lines. `reminderScheduler` stays injected — it is still used
at `:871` and `:1243`.

**Verification.** `.\gradlew.bat :feature:document:test --tests "*DocumentDetailViewModelTest*" --console=plain`

**Done marker.** No inline `deleteReminder` + `cancel` pair outside the use case.

**Risk.** Low, but it is notification semantics — verify a scheduled reminder is
actually cancelled on device, not just in test.

---

# Part 3 — Decompose the two god ViewModels

Order matters: slice 8 makes slice 10 readable, slice 9 is a prerequisite for a
clean slice 10.

## Slice 8 — Extract `DocumentWorkspaceTelemetry` **[PROTECTED: analytics]**

**Intent.** 11 of 19 public methods on `DocumentDetailViewModel` (`:134-217`)
are composition-tracing hooks with an identical shape, backed by 10 nullable
mutable fields (`:118-128`) that `onRouteEntered` resets by hand.

**Scope.** A class holding the dedupe set, `routeEnteredAtMillis` and
`logWorkspaceEvent:1403`, exposing `track(id, event, phase, artifact)` and
`resetForRoute(key)`. Pure move, no behaviour change.

**Verification.** `.\gradlew.bat :feature:document:test --console=plain`; confirm
the emitted analytics events are unchanged in name and order.

**Done marker.** ViewModel down ~120 lines and 10 fields.

**Risk.** Low. Analytics semantics are protected — the event payloads must be
byte-identical, so diff the emitted events before and after.

## Slice 9 — Two folder use cases **[PROTECTED: Smart Organization]** — completed 2026-08-16

**Intent.** Folder learning and folder resolution are each duplicated inside one
file. `recordFolderPreference` + `recordFolderCorrection` +
`demoteMemoryFolderIfCorrected` appear at `:589`, `:656`, `:1027` and `:1175`.
`resolveProposedFolderId:1050`, `ensureFolder:1096` and
`findExistingCategoryFolderName:1340` are three variants of the same scan, all
walking `foldersRepository.getFolders().first()` and applying
`FolderSuggestionPolicy` + `CategoryFolderAliases`.

**Scope.** `ResolveTargetFolderUseCase(category, confidence, proposedName): Long?`
and `RecordFolderLearningUseCase(...)`. They live in `domain:folders`: that is
the owning module for `FoldersRepository`, correction memory and the folder
policy. Moving them to `domain:documents` would create a Gradle cycle because
`domain:folders` already depends on `domain:documents`.

**Verification.** New unit tests for both use cases — this logic currently has
none — plus `:feature:document:test`.

**Done marker.** Complete. The ViewModel delegates folder resolution and all
folder-learning effects to the two use cases. Post-scan creation still returns
`null` for a handled `FolderException`; direct Detail actions still propagate
the error to their existing UI handlers. A missing post-scan proposal never
selects a category alias; alias lookup without a proposal is explicit and used
only for Detail enrichment. Post-scan learning remains detached and best-effort
after commit.

**Risk.** Medium. The demote rule is Smart Organization behaviour; the three
resolution variants differ subtly in `createFolder` failure handling, so
reconcile that difference explicitly rather than picking one.

## Slice 10 — `SavePostScanReviewUseCase` **[PROTECTED: scan/save, Smart Org]** — completed 2026-08-16

**Intent.** `savePostScanReview:798-896` is a 7-step **sequential workflow** —
not an atomic transaction, and the plan must not describe it as one. It renames
with a computed `DocumentNameSource`, records two smart outcomes, updates smart
metadata, resolves a proposed folder name into an id (creating one), demotes a
correction rule, moves the document, sets `requiresSignature`, commits against
the Pro creation limit including a paywall branch, enqueues OCR, commits and
schedules pending reminders, and increments the scan counter.

**The workflow has two halves with different failure semantics**, and the
extraction must preserve the difference:

- **Critical path** — rename, metadata, folder, move, commit, reminders. A
  failure here must surface to the user and must not leave a half-saved
  document.
- **Best-effort side work** — `recordPostScanSaveLearning:1016` and
  `enqueuePostScanOcrBestEffort:898`. Learning today runs in its **own detached
  `viewModelScope.launch`** wrapped in `runCatching`, logging a non-fatal on
  failure. It deliberately does not block or fail the save. It therefore
  **cannot be moved verbatim** into a suspending domain use case — doing so
  would make a learning failure fail the save.

**Scope.** `SavePostScanReviewUseCase` lives in `domain:folders`: that module
already owns `ResolveTargetFolderUseCase` and `RecordFolderLearningUseCase`, so
placing it in `domain:documents` would introduce a Gradle cycle. It owns the critical
path only, taking a `PostScanReviewInput` and returning a sealed
`PostScanReviewResult` (`Saved` / `LimitReached` / `Failed`). The best-effort
work stays outside it: either fire-and-forget from the ViewModel exactly as
today, or as an explicitly named `recordLearning` hook the use case invokes
without propagating its failure. State which of the two you chose in the commit
message — this is the design decision of the slice.

The ViewModel keeps `isSavingPostScanReview`, the `DocumentCreationLimit`
argument and event emission. No repository signature changes.

**Depends on** slices 6 and 9.

**Verification.** New use-case tests covering all three result branches. On
device: save a post-scan review at the free limit, with a proposed new folder,
with a reminder, and with OCR pending — the four paths that interact.

**Done marker.** The largest remaining function in `DocumentDetailViewModel` is
under 60 lines.

**Risk.** **Highest in this plan.** This is the app's core workflow and the step
where partial failure is most damaging. The critical path moves verbatim; the
best-effort boundary is the one thing being deliberately redesigned, so it needs
an explicit test that a learning failure still yields `Saved`.

## Slice 11 — Move the learned-title thresholds into the policy layer **[PROTECTED: Smart Organization]** — completed 2026-08-16

**Intent.** `resolveLearnedTitleProposal:1306` and its constants at `:1428`
encode seven tuned recognition thresholds (support 3, score 75, gap 20; autofill
5/90/25) in a private ViewModel function, while
`domain/.../intelligence/RecognitionThresholds.kt` and
`SmartRecognitionThresholds.kt` already exist for exactly this.

**Scope.** `LearnedTitleProposalPolicy` in
`domain/documents/.../intelligence/`, pure, returning `LearnedTitleProposal?`.
One file, one call site.

**Signal type constraint.** `CorrectionMemoryTitleSignal` lives in
`:domain:folders`, which depends on `:domain:documents`, so the policy cannot
take the signal type without inverting that edge. It takes the signal's fields
(`normalizedTitleKey`, positive/negative counts, score, score gap) plus the
current name instead. The name derivation via `CorrectionMemoryTitlePatternPolicy`
moved with the thresholds, so the whole decision is one pure function.

**Verification.** Unit test pinning each threshold boundary.

**Done marker.** Complete. No numeric recognition constant left in any ViewModel.

**Risk.** Low, but it is Smart Organization behaviour — pin the thresholds in a
test before moving them.

## Slice 12 — Extract `DocumentThumbnailResolver` — completed 2026-08-16

**Intent.** `DocumentsViewModel` owns list state, home state, selection, seven
filter flows, folder CRUD, startup maintenance *and* a thumbnail cache
(`:142-149`, `requestThumbnail:411`, `updateCurrentThumbnailRefs:881`,
`ThumbnailRequestKey:959`).

**Scope.** The thumbnail block only — ~90 lines, self-contained, no state shared
with the rest. Folder CRUD (`:714-816`) is a separate later slice; do not do
both at once.

**Verification.** `.\gradlew.bat :feature:document:test --tests "*DocumentsViewModelThumbnailTest*" --console=plain`

**Done marker.** `DocumentsViewModel` under 800 lines; dependency count 12 → 11.

**Risk.** Low–medium; interacts with slice 4, so land slice 4 first.

**Outcome.** `DocumentThumbnailResolver` (new, `ui/list/`) owns
`resolvedThumbnails`, `inFlightThumbnails`, the current-refs map, the
concurrency semaphore and `ThumbnailRequestKey`. The ViewModel constructs it
with `viewModelScope` + `DocumentsRepository` and only delegates, so the public
surface (`requestThumbnail`, `invalidateReadableThumbnailCache`, both flows) is
unchanged and `DocumentsViewModelThumbnailTest` still covers it end to end.

Two done markers were not met and stay open:
- **1008 → 918 lines**, not under 800. The remaining excess is folder CRUD
  (`:714-816`), which this plan deliberately defers to its own slice.
- **Dependency count unchanged at 13.** The resolver is constructed, not
  injected — it needs `viewModelScope`, and injecting it would have *added* a
  constructor parameter rather than removing one. The `12 → 11` figure in the
  scope above was wrong when it was written.

---

# Part 4 — Module hygiene

## Slice 13 — One `PdfRenderer` closing helper — completed 2026-08-16

**Intent.** A `close()`-in-`finally` wrapper is re-implemented 11 times across
five modules (`PdfA4Normalizer`, `PdfFileManager`, `PdfPageFormatInspector`,
`PdfPageRenderer`, `AndroidPreSaveHeaderRecognizer`, `PdfSigningRepository`,
`RasterSigningStrategy`, `SignatureRepository`, `AndroidPdfScanEnhancer`,
`PdfCleanupRenderer`, `AndroidScanPdfOptimizer`), plus an identical private
`renderPage(page, targetWidth)` in three of them.

**Scope.** `PdfRendererClosing.kt` in `core:storage` exporting `usePdfRenderer`,
`usePage` and `renderPageBitmap`. `data:ocr`, `data:signatures` and
`feature:scan` already depend on `core:storage`.

**Verification.** `.\gradlew.bat :core:storage:test :data:signatures:test --console=plain`

**Done marker.** Zero remaining local `PdfRenderer` close wrappers.

**Risk.** Low, but every call site touches file descriptors — verify no leak
with StrictMode `detectLeakedClosableObjects`.

**Outcome.** `core/storage/.../PdfRendererClosing.kt` now owns `usePdfRenderer`,
`usePage` and `renderPageBitmap`; all eleven local wrappers are gone, as are the
three copies of `renderPage(page, targetWidth)`.

`renderPageBitmap(targetWidth, maxPixels = Long.MAX_VALUE, renderMode = …)`
folds both sizing shapes into one call: the signing paths pass
`PdfProcessingPolicy.MAX_SIGNING_RENDER_PIXELS`, the unbounded thumbnail/preview
paths take the default, which makes `calculateBoundedBitmapSize` degenerate to
the plain aspect-ratio calculation they used before. The page-clipped header
render in `AndroidPreSaveHeaderRecognizer` and the policy-sized render loops in
`PdfA4Normalizer` / `AndroidScanPdfOptimizer` / `PdfCleanupRenderer` keep their
own bitmap construction — they need a destination `Rect`/`Matrix` or an
OOM-guarded allocation — and only swapped their close wrappers.

Two things beyond the stated scope, both in the same file the slice touched:
`PdfFileManager.generateThumbnail` and `getPageCount` closed the renderer and
descriptor by hand *after* the work instead of in a `finally`, so any throw
leaked both. They now go through the helper.

**Automated check.** `app/src/test/.../architecture/PdfRendererClosingGuardTest.kt`
scans every included module's `src/main` and fails if a scoped-use extension on
`PdfRenderer`/`PdfRenderer.Page` is declared outside `PdfRendererClosing.kt`.

**Verification.** `:app:compileDebugKotlin`, then `:core:storage:`,
`:data:signatures:` and `:feature:scan:testDebugUnitTest` plus the architecture
guards in `:app:testDebugUnitTest` — all green.
`:data:ocr:testDebugUnitTest` could not run: `OcrWorkProcessorTest`'s
`FakeSettingsRepository` does not implement `setScreenshotsAllowed`, a
pre-existing break on this branch unrelated to this slice. No StrictMode
on-device pass was run.

## Slice 14 — `ThemeMode` out of `core:settings` — completed 2026-08-16

**Intent.** `core/ui/build.gradle.kts:13` depends on `core:settings` for exactly
one type, used in five files. That drags `api(domain:documents)` →
`api(domain:ocr)` onto the design system's compile classpath.

**Scope.** Move `ThemeMode` to `core:common`; drop the `core:ui` → `core:settings`
edge. Removes the third `core→domain` inversion, leaving slice 1's allowlist at
two entries.

**Verification.** `.\gradlew.bat :core:ui:compileDebugKotlin :app:compileDebugKotlin --console=plain`

**Done marker.** `core:ui` depends only on `core:common` among project modules.

**Risk.** Low.

**Outcome.** `ThemeMode.kt` moved from `core:settings` to `core:common`, keeping
package `com.rafaelpaula.beamdocs.core.preferences`, so no import in the eight
consuming files changed. `core/ui/build.gradle.kts` now takes
`implementation(project(":core:common"))` instead of `":core:settings"`, and
`core:settings` gained `api(project(":core:common"))` — `SettingsRepository`
exposes `ThemeMode` in its public API, so the type must stay on its consumers'
compile classpath. `core:ui` has exactly one project dependency, `core:common`,
and no longer pulls `domain:documents` → `domain:ocr` onto the design system's
classpath.

The scope line above was wrong about the allowlist: `core:ui` → `core:settings`
was a core→core edge, never an allowlisted `core→domain` exception.
`ModuleDependencyDirectionTest.coreToDomainDependencyExceptions` already held
exactly two entries (`:core:platform`, `:core:settings`) before this slice and
is unchanged by it.

**Automated check.** No new guard. The existing
`ModuleDependencyDirectionTest.productionModuleDependenciesFollowBeamDocsDirection`
already parses every module's `build.gradle.kts`, so a reintroduced
`core:ui` → `core:settings` edge would not fail it — that edge is legal by
direction. Keeping `core:ui` on a single project dependency is a review-time
rule, not an automated one.

**Verification.** `:core:ui:compileDebugKotlin :app:compileDebugKotlin` and
`:app:testDebugUnitTest --tests "com.rafaelpaula.beamdocs.architecture.*"` —
all green. No on-device pass; the change is compile-classpath only and
`ThemeMode` is an enum with unchanged package, name and constants.

## Slice 15 — SAF handling out of the backup screen **[PROTECTED: backup]** — completed 2026-08-16

**Intent.** `BackupSettingsScreen.kt:96-128` decides which URI permission flags
to persist and calls `takePersistableUriPermission`; `:920-937` runs a
synchronous `contentResolver.query` inside the activity-result callback. A
privacy boundary in a composable.

**Scope.** The ViewModel is **not** the destination.
`BeamDocs_Development_Rules.md:90` forbids feature ViewModels from owning raw
platform boundaries such as `ContentResolver`, so moving the code one layer up
trades a composable violation for a ViewModel violation.

Flag normalisation, `takePersistableUriPermission` and display-name resolution
belong in a SAF adapter in `data:backup` (or behind a `core:platform` contract,
matching how backup already splits contract from implementation), running on its
own IO dispatcher. The composable forwards the raw activity result; the
ViewModel orchestrates the returned outcome and nothing else.

**Verification.** `.\gradlew.bat :feature:settings:test --tests "com.rafaelpaula.beamdocs.settings.ui.*Backup*" --console=plain`,
plus on-device: pick a folder, revoke access in system settings, re-enter.

**Done marker.** No `ContentResolver` reference anywhere under
`feature/settings/`, ViewModel included.

**Risk.** Medium. SAF permission loss is silent and only shows up at backup
time; test the revoke-and-return path explicitly.

**Outcome.** The SAF boundary moved into `:data:backup` as
`SafBackupFolderAccess`, which normalises the picker's grant flags, takes the
persistable permission and reads the folder name — all inside
`withContext(Dispatchers.IO)`, matching `ExternalPdfBackupWriter`. It reuses the
module-internal `AndroidBackupDocumentTree` instead of running its own
`DocumentsContract` query, so the display-name lookup exists once.

The contract is `BackupRepository.persistBackupFolderAccess(treeUri,
pickerResultFlags): BackupFolderGrant` (`core:platform`), deliberately hung on
the existing repository rather than a new injectable: `SettingsViewModel`
already sits at the eight-dependency limit, and a separate granter would have
made it nine.

`BackupSettingsScreen` now forwards the raw picker result
(`onBackupFolderPicked(OperationalUri, Int, BackupFolderSelectionIntent)`) and
no longer holds a `LocalContext`, a `rememberCoroutineScope` or a failure
snackbar of its own. `SettingsViewModel.onBackupFolderPicked` routes the
outcome: `Denied` emits the existing `restore_auto_failed`/`backup_failed`
error, `Granted` feeds the unchanged folder-selection logic, which is now a
private suspend function.

One deliberate behaviour change: a provider with no readable folder name now
persists `null` instead of the localised fallback string. The UI already falls
back at render time (`backupFolderDisplayName`), so the label is identical and
no longer freezes the language chosen at pick time.

Also removed: four dead `android.provider.DocumentsContract` imports left in
`feature/settings` — the done marker is real, not nominal.

**Automated check.** No new guard. `PlatformPublicApiBoundaryTest` already
rejects raw `ContentResolver`/`Context` in `core:platform` contracts, which is
what keeps the new contract honest. The "no `ContentResolver` under
`feature/settings/`" marker is a grep, not a test; making it automatic belongs
to slice 19's widened platform gate, not here.

**Verification.** `:app:compileDebugKotlin`, `:feature:settings:testDebugUnitTest`,
`:data:backup:testDebugUnitTest`, `:core:platform:testDebugUnitTest` and
`:app:testDebugUnitTest --tests "com.rafaelpaula.beamdocs.architecture.*"` — all
green. A new unit test covers the denied grant: no `saveBackupFolder`, error
event raised. **Not run: the on-device revoke-and-return pass** — no device in
this session, and it is the one failure mode unit tests cannot reach.

**Harness repair in the same pass.** `SettingsViewModelBackupFlowTest > settings
route state is split by owner area` was already failing on this branch before
the slice: `signatureSettingsState` is built with `flowOn(Dispatchers.IO)`, so
`advanceUntilIdle()` cannot drain it and the assertion raced. The test now
awaits that emission on a real dispatcher. The underlying issue — a ViewModel
pipeline pinned to a hardcoded `Dispatchers.IO` instead of an injected one —
stays open; fixing it properly needs a dispatcher dependency the ViewModel has
no room for until it is split.

## Slice 16 — Split-package baseline and the contract module rename — completed 2026-08-16

**Intent.** Nine packages are declared in two or three modules each, including
`documents.ui.detail`, `documents.ui.viewer` and `core.preferences`. This breaks
`internal` as a boundary and defeats the package→layer inference both gate tests
rely on. Concretely: `AppDestinations.kt:42-52` imports 11 symbols from
`documents.ui.viewer`, four of which come from `feature:document` and the rest
from `ui:document-contract`, indistinguishable at the import line.

**Scope.** Rename the contract module's packages, `data:ocr` to `ocr.data` and
`data:settings` to `settings.data`, then add `noSplitPackagesAcrossModules()`
with a shrinking baseline.

**Naming constraint.** `MonolithPackageBoundaryTest.toBeamLayer` matches on the
literal segment `"ui"` (`"ui" in parts`). `documents.uicontract.*` contains no
such segment, so every contract file would classify as `null` and drop out of
the layer rules entirely — a silent coverage loss. Either keep a real `ui`
segment (`documents.ui.contract.*`) or change the classifier in the same slice.
Do not rename first and discover this afterwards.

**Verification.** Full build plus the architecture suite.

**Done marker.** Baseline down from nine entries to at most three.

**Risk.** Low per rename, wide diff. One module per commit.

**Outcome.** Three modules renamed, six split packages gone.

- `:ui:document-contract` collapsed from eight declared packages
  (`documents.ui`, `.components`, `.detail`, `.detail.components`,
  `.intelligence`, `.postscan.components`, `.smart`, `.viewer`) plus a stray
  `documents.domain.model` into a single `documents.ui.contract`. The `ui`
  segment is kept deliberately, per the naming constraint above, so
  `MonolithPackageBoundaryTest.toBeamLayer` still classifies these files as
  `Ui`. The flat package also removes the `DocumentShareMapping.kt`
  `domain-package-outside-domain-module` allowlist entry, whose removal plan was
  exactly this move.
- `:data:ocr`: `core.ocr` → `ocr.data`, `documents.data.worker` →
  `ocr.data.worker`. Both packages were shared with `:domain:ocr` and `:app`
  respectively; the files that had been reaching sibling declarations through
  same-package access now import them.
- `:data:settings`: `core.preferences` → `settings.data`, and
  `SettingsRepository.kt` (which declared `DataStoreSettingsRepository`, not the
  interface) was renamed to match its class. The interface stays in
  `:core:settings`.

**Automated check.** New in `ModuleDependencyDirectionTest`:
`productionPackagesAreNotSplitAcrossModulesBeyondBaseline` with a shrinking
`knownSplitPackages` baseline, plus
`splitPackageBaselineEntriesAreDocumented` mirroring the existing
owner/reason/removal-plan rule. Both added and removed entries fail the test, so
the baseline cannot silently grow or go stale.

**Baseline honesty.** The done marker above said "at most three"; the measured
result is ten. The gap is not a shortfall in this slice — the remaining entries
are outside its scope and split into two groups:

- five `:app`-versus-module splits (`core.billing`, `core.common`,
  `core.security`, `documents.domain.intelligence`, `documents.domain.migration`)
  that only resolve when slice 18 pulls feature internals out of `:app`;
- four `:domain:documents`/`:domain:folders`/`:domain:ocr` splits left by the
  domain split (`documents.domain.classifier`, `.model`, `.repository`,
  `.usecase`), plus `core.preferences` across `:core:common` and
  `:core:settings`.

Each is recorded with an owner and a removal plan instead of being renamed here,
because every one of them is a separate module's namespace decision.

**Verification.** `:app:compileDebugKotlin`, `:app:testDebugUnitTest`,
`:ui:document-contract:`, `:data:ocr:`, `:data:settings:`, `:feature:document:`,
`:feature:postscan:`, `:feature:settings:`, `:feature:scan:`,
`:feature:signatures:`, `:core:ui:`, `:core:storage:`, `:core:privacy:`,
`:data:documents:`, `:data:backup:` unit tests and the three `:domain:*` test
tasks — all green. **Not run:** instrumented tests and any device pass; this is
a rename, but the shared-element and viewer instrumented tests were only
compiled, not executed.

**Harness repairs in the same pass.** Three guards held stale paths or a stale
number and had to move with the rename:

- `ColorMigrationGuardTest` pointed at the old `OcrTextViewerDialog.kt` path and
  threw `FileNotFoundException`; `PrivacyLoggingStaticTest` and
  `docs/codex/BEAMDOCS_PRODUCT_ARCHITECTURE_BRIEF.md` carried the old
  `data/ocr` paths.
- `RawDimensionRatchetTest` was already red at `HEAD` — measured 120 against a
  ceiling of 121, i.e. an earlier slice removed a literal without lowering the
  ratchet. Verified against `HEAD` content before touching it, then lowered to
  120.
- `OcrWorkProcessorTest.FakeSettingsRepository` did not compile on this branch
  (missing `setScreenshotsAllowed`, then `updateEncryptedBackupOutcome`), which
  is why `:data:ocr:testDebugUnitTest` was listed as a pre-existing blocker.
  Both overrides added, so the module's tests actually run against the rename.

## Slice 17 — Resolve the empty modules — completed 2026-08-16

**Intent.** `:feature:home` and `:feature:folders` contain only a
`build.gradle.kts` and are undocumented anywhere. `:feature:backup` is in the
same state but is explicitly documented as a reserved boundary
(`BeamDocs_Development_Rules.md:449`) and stays.

**Scope.** Rafael's decision: document both with a reserved-boundary sentence
mirroring `:feature:backup`, or delete the directories, the `settings.gradle.kts`
entries and the three `:app` dependencies.

**Verification.** `.\gradlew.bat :app:assembleDebug --console=plain`

**Done marker.** No module in `settings.gradle.kts` lacks either sources or a
documented reservation.

**Risk.** None.

**Outcome — kept, not deleted.** The premise "undocumented anywhere" was wrong:
`BeamDocs_Project_Memory.md:1616` already records both as slice-ready modules
from modularization slice 09, held back so the entry-point split does not create
a forbidden `feature -> feature` dependency. Deleting them would have
contradicted a recorded decision, so the reservation was written down instead —
the reversible option, and the one the existing record already implies.

**Where the rule now lives.** `BeamDocs_Development_Rules.md`, next to the
`:feature:backup` bullet: one bullet for the two entry-point reservations, one
for the general rule that a module in `settings.gradle.kts` either ships sources
or is a documented reservation.

**Automated check.** `ModuleDependencyDirectionTest` gained
`includedModulesEitherShipSourcesOrAreDocumentedReservations` and
`reservedEmptyModuleEntriesAreDocumented`, backed by a `ReservedEmptyModule`
list (owner / reason / activation plan) holding exactly `:feature:backup`,
`:feature:folders`, `:feature:home`. The check is symmetric: it fails on a new
undocumented empty module *and* on a stale reservation once a module ships
sources. Emptiness is measured over the whole `src/` tree, not just `src/main`,
and over `includedDependencyTargets()` so `:test-utils:*` is covered too.

**Verification.** `:app:testDebugUnitTest --tests "…architecture.*"` — green,
both new cases present in the result XML. `:app:assembleDebug` was **not** run:
no build file, module or dependency changed, so nothing in the Gradle graph
moved.

## Slice 18 — Pull feature internals out of `:app` — completed 2026-08-16

**Intent.** ~2 900 lines of navigation in a 35-file app module, importing 34
distinct `documents.ui.*` symbols. `NavGraph.kt` itself imports `PdfDocument`,
`PdfRenderer`, `ParcelFileDescriptor` and `Bitmap`, and implements
`prewarmPdfRenderer:972` and `writeWarmupPdf:1015` — the exact boundary
`ARCHITECTURE.md` names. It also hand-constructs
`ScannerClient(ScannerOptionsFactory())` at `:124` instead of injecting it.

**Scope.**
1. Move the warmup render code into `core:storage` behind an injected
   coordinator.
2. Move the shared-transition surface from `feature:document` into
   `ui:document-contract`. The full set, verified against
   `AppDestinations.kt:42-52`, is `DocumentSharedTransitionContext`,
   `DocumentSharedKey`, `NormalizedBoundsUi`, `documentThumbnailCacheKey`,
   **`DocumentSharedElement`, `LocalDocumentSharedTransition` and
   `DocumentThumbnailHandoff`** — declared in `DocumentSharedTransition.kt` and
   `DocumentThumbnailHandoff.kt`. Moving only the first four leaves `:app`
   importing feature internals and achieves nothing.
3. Inject `ScannerClient`.

Route registration stays in `:app` — that is the composition root's job.

**Verification.** `.\gradlew.bat :app:compileDebugKotlin --console=plain`, plus
shared-element transition QA on document open.

**Done marker.** No `android.graphics.pdf` import under `app/.../navigation/`.

**Risk.** Medium. Shared-element transitions break invisibly; screenshot QA
required.

**Landed as three commits, in this order.**

1. `6fb00a6c` — `PdfHandoffRenderCoordinator` in `:core:storage`. It absorbed
   both PDF render steps, not just the warmup: `prewarmPdfRenderer` +
   `writeWarmupPdf` *and* `renderFirstPdfPageForHandoff`, which used the same
   three imports and would have left the done marker unmet. Reached through a
   Hilt entry point, matching the two entry points `NavGraph.kt` already used.
   It reuses `usePdfRenderer` / `usePage` / `renderPageBitmap` from slice 13
   instead of repeating the descriptor and bitmap handling, runs on the injected
   IO dispatcher rather than a hardcoded `Dispatchers.IO`, and keeps prewarm
   idempotency in an `AtomicBoolean` inside the singleton instead of a
   file-level `@Volatile var` in the composition root.
2. `9c68b238` — `ScannerClient` injected. It was already `@Singleton @Inject`,
   so the hand-built `ScannerClient(ScannerOptionsFactory())` also meant every
   composition got a private instance while the graph's went unused.
3. `8f3e3c45` — shared-motion vocabulary into `:ui:document-contract`. All seven
   symbols moved; `NormalizedBoundsUi` was already there from an earlier slice.
   `DocumentsSharedTransitionHost` moved too, though the plan's list omitted it —
   `:app` calls it, so leaving it behind would have kept the import it exists to
   remove. `documentSharedThumbnail` stayed in `:feature:document`: it is
   `internal`, and only the list and detail surfaces call it.

**Done marker met.** No `android.graphics.pdf` and no `ParcelFileDescriptor`
import under `app/.../navigation/`.

**Scope kept, deliberately.** `:app` still imports `DocumentsRoute`,
`DocumentDetailRoute`, `PostScanReviewRoute`, `PdfViewerRoute`, their
ViewModels, `DocumentSelectionChrome`/`ChromeOwnerId`, `BulkActionBar`,
`FolderHubSearchStateHolder`, `PostScanReviewHandoffSurface`,
`PdfPreviewRenderWidthPolicy` and `PdfPageWarmupCoordinatorEntryPoints` from
feature modules. Routes and their ViewModels are the composition root's job. The
chrome and warmup-policy imports are real remaining debt and are *not* covered
by this slice's scope; they need their own seam decision.

**Verification.** `:app:compileDebugKotlin`, `:feature:document:compileDebugKotlin`,
then `:app:testDebugUnitTest :feature:document:testDebugUnitTest
:ui:document-contract:testDebugUnitTest` — all green.
**Not run:** the shared-element transition QA this slice's risk note asks for.
The move is import-level and the motion code is byte-identical, but that is an
argument, not a device pass.

## Slice 19 — The size gate, last — completed 2026-08-16

**Intent.** The AGENTS.md limits are written but unenforced. This lands only
after Parts 1–3, so it does not fail on day one and get suppressed.

**Scope.** In `ModuleDependencyDirectionTest`, using the existing
`productionKotlinFiles()` walker:
- Compose screen file over 400 lines → violation, with an exception allowlist
  carrying owner and reason.
- `*ViewModel.kt` over 400 lines → violation.
- `@Inject constructor(...)` with more than 8 parameters → violation.
- Widen the platform gate from `*ViewModel.kt` (line 135) to all
  `feature/*/src/main` files, with a shrinking baseline.

**Not enforceable without a parser**, and therefore left in prose per the
AGENTS.md reporting rule: single-`@Composable` length and composable parameter
count. If CI ever exists, that is where detekt's `LongMethod` and
`LongParameterList` would earn their keep.

**Verification.** `.\gradlew.bat :app:testDebugUnitTest --tests "com.rafaelpaula.beamdocs.architecture.*" --console=plain`

**Done marker.** Every baseline list is non-empty only where an owner and a
removal plan are recorded.

**Risk.** Low, but it will be the slice that surfaces anything Parts 1–3 missed.

**Outcome.** `ModuleDependencyDirectionTest` now enforces all mechanically
measurable AGENTS.md size limits with symmetric, shrinking baselines. It scans
all production Kotlin source sets for Compose `*Screen.kt`/`*Route.kt` files
over 400 lines, `*ViewModel.kt` files over 400 lines and `@Inject constructor`
declarations with more than eight parameters. A new violation fails the gate;
so does a baseline entry whose source is brought within the limit, forcing the
entry to be removed rather than left as stale documentation.

The initial size baseline contains 10 Compose screens/routes, six ViewModels and
five injected constructors. Every entry names an owner, reason and removal plan.
The widened feature platform boundary check now scans every
`feature/*/src/main` Kotlin file rather than only ViewModels; its 32 existing
pattern matches across 23 files are likewise a documented, shrinking baseline.

The remaining two AGENTS.md limits — single-`@Composable` function size and
composable parameter count — remain prose-only because reliable enforcement
needs Kotlin parsing rather than text scanning. The architecture test passes
with `:app:testDebugUnitTest --tests
"com.rafaelpaula.beamdocs.architecture.ModuleDependencyDirectionTest"`.

---

# Sequencing

| Slice | Part | Risk | Protected | Depends on |
|---|---|---|---|---|
| 1 Free gate gaps | 0 | none | — | — |
| 2 Gate harness repair | 0 | low | — | — |
| 3 `withContext` ×4 + store init | 1 | low | — | — |
| 4 Thumbnail mutation + `flowOn` ×2 | 1 | medium | — | — |
| 5 `exists()` out of collect | 1 | low | — | 3 |
| 6 Pro preflight use case | 2 | medium | **billing** | — |
| 7 Reminder use case | 2 | low | **reminders** | — |
| 8 Telemetry extraction | 3 | low | **analytics** | — |
| 9 Folder use cases | 3 | medium | **Smart Org** | — |
| 10 `SavePostScanReviewUseCase` | 3 | **highest** | **scan/save** | 6, 9 |
| 11 Learned-title policy | 3 | low | **Smart Org** | — |
| 12 Thumbnail resolver | 3 | low-med | — | 4 |
| 13 PdfRenderer helper | 4 | low | — | — |
| 14 `ThemeMode` move | 4 | low | — | 1 |
| 15 Backup SAF adapter | 4 | medium | **backup** | — |
| 16 Split packages | 4 | low | — | — |
| 17 Empty modules | 4 | none | — | — |
| 18 `:app` internals | 4 | medium | navigation | 16 |
| 19 Size gate | 4 | low | — | 1–18 |

Slices 1, 2, 3, 5, 7, 13, 14, 17 are the cheap set — eight slices, no protected
behaviour change beyond slice 7's two lines, and they remove the two worst
main-thread hazards.

Slice 10 is the only one that should ever be worked on alone.

Coordination with `UI_STRUCTURE_REFACTOR_PLAN.md`: its slice 6 and this plan's
slice 10 both touch the post-scan flow. Land slice 10 first — moving the save
transaction out makes the composable split smaller and safer.

# Risks and rollback

- **Slice 10** is the irreversible-feeling one: a partial save leaves a document
  in an inconsistent state (renamed but unmoved, moved but unscheduled). The use
  case must preserve the current failure semantics exactly; it is not the place
  to add transactionality that does not exist today. Rollback is a revert plus a
  verification pass on the four interacting paths.
- **Slice 6** shifts entitlement code. A wrong branch either blocks paying users
  or gives away Pro. Diff the decision on every input combination before and
  after. The specific failure to guard against is over-consolidation: if the two
  `DocumentsDao` transaction checks are removed, two concurrent saves can both
  pass preflight and both commit past the limit.
- **Slice 15** can silently lose SAF permission. Test revoke-and-return, not
  just the happy path.
- **Slice 4** moves work off the main thread while a side-effect mutates state
  inside the same `combine`. If the thumbnail hazard cannot be resolved cleanly,
  split it into its own slice rather than shipping both.
- Slices 16 and 18 have wide diffs and narrow risk; keep them one module per
  commit so a revert is cheap.

# Verification per part

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"; $env:ANDROID_SDK_ROOT=$env:ANDROID_HOME
```

- Part 0: `.\gradlew.bat :app:testDebugUnitTest --tests "com.rafaelpaula.beamdocs.architecture.*" --console=plain`
- Part 1: `.\gradlew.bat :data:documents:test :feature:document:test --console=plain` plus StrictMode on device
- Part 2: `.\gradlew.bat :domain:documents:test :feature:signatures:test :feature:scan:test --console=plain`
- Part 3: `.\gradlew.bat :feature:document:test --console=plain`
- Part 4: `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --console=plain`
- Every slice: `git diff --check` and a scoped diff review before reporting.

# Open decisions for Rafael

1. ~~Slice 17 — document or delete `:feature:home` and `:feature:folders`.~~
   Resolved 2026-08-16: both kept and documented as reserved boundaries, because
   `BeamDocs_Project_Memory.md:1616` already recorded them as slice-ready. Say so
   if you would rather delete them.
2. Scope approval for the seven protected slices (6, 7, 8, 9, 10, 11, 15).
3. Whether the Hilt binding migration out of `AppModule` gets scheduled after
   this plan or stays deferred.
