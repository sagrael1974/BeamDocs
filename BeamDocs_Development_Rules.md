# BeamDocs Development Rules

Last updated: 2026-07-11

This file contains daily engineering rules for implementing BeamDocs. It is a
practical companion to `AGENTS.md`, `BeamDocs_Project_Memory.md`,
`BeamDocs_UI_System.md` and `BeamDocs_Security_Privacy_Architecture.md`.

Use this file when writing or reviewing Kotlin, Jetpack Compose, Room,
WorkManager, OCR, PDF, export/share, backup/restore, billing or privacy/security
code.

---

## Core Principles

- Prefer maintainable production code over quick patches.
- Preserve existing BeamDocs behavior unless the task explicitly changes it.
- Keep changes small, scoped and reviewable.
- Use existing project patterns before introducing new abstractions.
- Add abstractions only when they reduce real duplication, improve testability
  or create a necessary privacy/security boundary.
- Do not mix UI polish, product behavior, data model changes and security work
  in one slice unless the task explicitly requires it.

---

## Repo Hygiene

- Keep local IDE/device state out of commits. `.idea/deviceManager.xml` is
  ignored because it reflects a local Android Studio device-table view, not a
  project setting.
- Keep downloaded source font packages out of the repository root. Root-level
  `Fonts/` is ignored; app-shipped font assets belong only in module resources
  such as `core/ui/src/main/res/font` when they are referenced by `R.font.*`.
- Before committing broad cleanup, check `git status --short`,
  `git diff --cached --stat` and `git diff --cached --check` so generated,
  local or bulky artifacts do not hide real product changes.

---

## Kotlin Style

- Use clear, product/domain-specific names.
- Prefer immutable data classes for UI/domain state.
- Prefer sealed types or typed error models over stringly typed errors.
- Keep functions short enough that failure behavior is visible.
- Avoid clever generic helpers when explicit code is clearer.
- Keep comments sparse and useful; explain non-obvious policy, not syntax.

---

## Compose Rules

- Route composables collect state, handle lifecycle-aware side effects and wire
  events.
- Screen composables should be stateless where practical.
- Business logic does not belong in composables.
- Use stable keys for lazy lists.
- Use `remember` only for real composition-local state or expensive derived UI
  values that need it.
- Use existing `BeamUi`, `BeamRadius`, `BeamColors` and shared components before
  local styling.
- Follow `BeamDocs_UI_System.md` for spacing, typography, radius, bottom sheets,
  motion and large-font behavior.
- Do not shrink text as the first response to overflow. Reflow, stack, wrap or
  regroup first.
- Repeated semantic UI components own their visual contract. Do not make the
  same saved-document card look different across Home, Ulubione, Foldery or
  search by passing ad hoc color, radius, border or emphasis flags from call
  sites. If a true variant is needed, name it explicitly and document it in the
  UI system.
- Production Compose UI should use the semantic `BeamIcons` registry instead
  of `androidx.compose.material.icons*`. New Material Icons imports in
  `src/main` are treated as regressions unless the task explicitly documents an
  exception and updates the allowlist/gate.
- After changing a shared or repeated component, search all usages before
  finishing and verify the change still fits every screen that renders it.
- A data class property must not default to a lambda literal (`= {}`). On a
  device each construction gets a new lambda instance, so equal parameter
  objects compare unequal and Compose cannot skip the composable that takes
  them; the JVM hides this. Default to `noOp()`, `noOp1()` or `noOp2()` from
  `core.ui.callback`, or a shared top-level instance. Gate:
  `ParameterClassDefaultLambdaTest` (PSI, every shipped module).
- Callbacks the app shell hands the navigation graph are stable forwarders
  (`AppNavGraphHost.kt`). A new function-typed field in `AppNavHostChrome`,
  `AppNavHostCallbacks` or `PostScanReviewCallbacks` needs its forwarder there;
  `AppNavShellForwardersTest` fails until it has one.
- A handwritten Compose screen file should not exceed 400 lines, a single
  handwritten `@Composable` 120 lines, and a composable parameter list 8
  parameters. Past the parameter limit, pass a state or parameter object.
- The file limit covers every production file that is either named `*Screen.kt`
  or `*Route.kt` and contains `@Composable`, or has more than half of its
  top-level declarations as `@Composable` functions (counted by PSI, `@Preview`
  functions left out of both counts), whatever the file is called. Exactly half
  is not gated. A file with no `@Composable` function, such as a token table,
  is not gated. Definition: `ComposeFileGate`; gate:
  `ModuleDependencyDirectionTest`.
- Near-limit warning: `codex_check.ps1 -Mode kotlin` prints, without failing,
  every gated file of 360-400 lines and every gated composable of 108-120 lines
  (90% of the limit, inclusive). One line more is a violation. A slice that
  touches a listed file plans the extraction in its own scope. Parameter counts
  get no warning: at a limit of 8 it would fire only at 8.
- Non-UI production files (everything the Compose file gate and the
  `*ViewModel.kt` limit do not cover) should not exceed 500 lines. Three files
  start above it in a baseline with a numeric ceiling:
  `PdfPageRepository.kt` 686, `BdbakFormat.kt` 674 and `ShareManager.kt` 585,
  each with owner, reason and removal plan (`PdfFirstPagePreviewCache.kt` left
  the baseline in SEC2p when its disk store was extracted).
  The gate enforces the ceiling, not just the key: a baselined file may not
  grow past it, and one at 500 lines or fewer fails until its entry is
  removed. A new entry needs Rafael's approval. Exception, by exact path:
  `core/ui/.../theme/BeamUi.kt`, the token and adaptive layout rules file
  (`actionColumns`, `layoutFor`, `adaptivePolicyFor`), skipped from this gate
  without a refactor; the Compose gate still applies if its content changes.
  Definition: `NonUiFileSizeGate`; gate: `ModuleDependencyDirectionTest`.
  `codex_check.ps1 -Mode kotlin` also prints non-UI files of 450-500 lines.
- A file may exceed the line limit only when its decision logic is already
  extracted into pure, independently tested functions or types.
  `DocumentViewer.kt` with `DocumentViewerStateTest` is the reference shape.
  The exception does not apply when the file is mainly one large composable,
  duplicated policy logic, platform access or mixed responsibilities, and it
  never waives the composable and parameter limits.
- Accepted line-limit exceptions are recorded in this file with a reason and an
  owner. They are not a per-task judgment call.
- Composables never resolve or open a `Uri`, call `ContentResolver`, touch
  `File`, `SecureDocumentStore` or `PdfRenderer`, read the wall clock, hold
  state that is later persisted, or decide entitlement. A `Uri` may be carried
  as an opaque value in UI state or a UI model.
- Code above the data layer never reads an artifact column or accepts a raw
  path in a contract. It uses the resolved value or typed reference supplied by
  the data layer; `null` means no readable file and never a fallback to a stored
  path column.

---

## ViewModel And State Rules

- Expose a single immutable UI state per screen where practical.
- Represent loading, empty, error and success states explicitly.
- One-off events such as navigation, snackbars and launchers should be explicit
  effects/events, not hidden mutable flags.
- ViewModels call use cases/repositories; they do not directly access Room,
  files, ML Kit, BillingClient, Keystore or `ContentResolver`.
- Production feature ViewModels should not own raw platform boundaries such as
  `Context`, `ContentResolver`, `BitmapFactory`, direct `File`/raw path APIs or
  raw `Uri` handling. Use feature effects, platform contracts, data adapters or
  focused use cases instead. Test, tooling or technical-entrypoint exceptions
  require an explicit architecture allowlist entry with owner, reason and
  removal plan.
- Do not put raw URI/path/password/OCR values in `SavedStateHandle`, nav args or
  debuggable state `toString()`.
- UI state must be safe to inspect in logs/crash tools.
- A ViewModel should not exceed 400 lines or 8 constructor dependencies. Past
  either limit, extract a cohesive responsibility - telemetry, thumbnail
  resolution, folder CRUD - before adding more.
- Blocking work such as file access, `SecureDocumentStore`, `ContentResolver`,
  `PdfRenderer` or Room writes runs on the repository-owned IO dispatcher. The
  ViewModel neither selects that dispatcher nor wraps the call itself.
  That dispatcher is the injected `CoroutineDispatchers` (`io`, `default`):
  production code names `Dispatchers.IO`/`Default` only where it is built, and a
  dispatcher-typed constructor parameter takes no default. `DispatcherOwnershipTest`
  enforces this and lists the exact exceptions with their reasons.
- A flow that sorts, maps or formats a full list must carry that work off the
  main thread with `flowOn(dispatchers.default)` before `stateIn`.
- Never assume `Dispatchers.Main` is acceptable for file, database or full-list
  work. State the executing dispatcher for every new path of this kind in the
  final report.

---

## Repository And Use Case Rules

- Repositories own data coordination and map platform/data failures into typed
  domain results.
- Use cases own meaningful product operations, policies and orchestration.
- Use cases should not exist just to pass one repository call through unless the
  existing architecture already uses that pattern for the feature.
- UI-level guards may optimize the flow, but business rules such as quota,
  eligibility and entitlement must be enforced again at the use-case or
  application boundary before committing data or granting access.
- Prefer small use cases with one public `invoke(...)` entrypoint when they own
  real sequencing, cleanup, validation or error mapping. For signing, prefer
  separate `LoadSigningSessionUseCase` and `SaveDocumentRevisionUseCase`, optionally
  coordinated by a thin orchestration facade, instead of one large coordinator
  that combines load and save responsibilities.
- Repository reads should be side-effect free unless they are explicitly named
  maintenance/repair operations.
- Document read paths must not regenerate thumbnails or write to Room.
- Transactional operations should either fully succeed or leave a recoverable
  state.
- A coroutine that coordinates writes through two or more repositories is a use
  case and belongs in `domain:*`, not in a ViewModel. This is the practical
  threshold for the orchestration rule above.
- A policy or entitlement rule has exactly one implementation. Several callers
  invoking it is correct; a second copy of its decision logic is not.
- Every new deletion, failure-cleanup or transaction-rollback path has an
  owning-module test. If an Android boundary prevents that test, state the
  limitation explicitly in the final report.

---

## Room And Data Rules

- From the first release on, every schema change gets a migration, an
  exported schema and a test (maintainability plan D5). A migration is
  removed only once the oldest supported version is decided. No procedure may
  require uninstalling a device with user data.
- `:data:documents` exports Room schemas under `data/documents/schemas` for
  migration tests. AppDatabase version bumps must include the matching schema
  JSON, migration code and a targeted MigrationTestHelper or device test.
- Store stable IDs, metadata, status and logical refs.
- Document PDF readers request `DocumentPdfAccess` with an explicit purpose.
  `DocumentPdfSelector` in `:data:documents` owns source/current selection;
  missing current never authorizes a source fallback. Existing view/share/A4
  adapters consume the resolved `DocumentItem.currentPdfPath`/`currentPdfArtifact`
  supplied by that owner. Raw domain PDF fields are private. The PSI
  `DocumentPdfSelectionBoundaryTest` gates direct column reads in every shipped
  Kotlin module, with named persistence/selection/migration owners only.
- Do not add new raw public paths, raw SAF URIs, passwords or backup internals
  to Room.
- Do not store document binaries or thumbnails as Room BLOBs by default.
- Since D3 group 1 (2026-11-04) a PDF, thumbnail or staged locator column is
  read only as a ref with a storage key: a legacy path and a
  `MIGRATION_PENDING` ref resolve to nothing; the 26 -> 27 escrow, unread
  since then, was dropped with schema 34 (D3 group 5). Since D3 group 2 (2026-11-05) the same holds for removal: deleting a
  document, publishing a revision, repairing a thumbnail or releasing a scan
  session drops a legacy path without deleting the file it names, and no code
  deletes a file by a path read from a column. Since D3 group 3 no code reads
  such a path at all: the plaintext/v1 storage migration, the last reader, is
  gone. The OCR text columns keep paths and inline text (D1 F1).
- New PDF, thumbnail and OCR artifact writes must go through
  `SecureDocumentStore`. Room should keep the returned refs; do not persist
  canonical OCR layout JSON, OCR text snapshots, OCR quality summaries or
  derived Smart JSON inline for new writes.
- Retired artifact registry rows (`DELETED`, `EXPIRED`) are evidence, not
  garbage. `OrphanThumbnailSweep` (SEC2b) removes a thumbnail file earlier
  builds left behind only when its `DELETED` row is still there; a file with
  no row is unknown and kept. Pruning retired rows (`pruneRetired` has no
  production caller today) must not land before this sweep has run on
  devices, because a pruned row turns an orphan into an unknown file. No
  automated check enforces this; review must.
- Avoid logic based on localized strings. Use stable keys, enums or IDs.
- Treat OCR text and FTS content as sensitive document content.

---

## WorkManager Rules

- Use WorkManager for durable background work such as OCR, backup, restore,
  cleanup and migration where appropriate.
- Workers must be retry-safe and privacy-safe.
- Worker logs must use safe reason codes, not document content.
- Local save must not depend on backup success.
- Interrupted backup/restore/migration work must be resumable, retryable or
  safely failed without data loss.

---

## Error Handling

- Prefer typed errors and `SafeErrorCode` over raw exception messages.
- UI errors should describe what happened and what the user can do next.
- Do not show raw exceptions, paths, URIs, OCR text or parser details to users.
- Destructive failures should explicitly state whether the original document is
  unchanged.
- Recoverable failures should offer retry, cancel or a clear settings/storage
  action.

### Cancellation (C1.0, 2026-10-29)

Suspend code must hand its own cancellation on. A catch of `Exception` or
`Throwable`, or a `runCatching`, catches the `CancellationException` that
cancellation arrives as; returning normally from it turns "the caller is gone"
into "the work failed".

- The policy is "rethrow only if this coroutine is cancelled", checked with
  `ensureActive()`. A `CancellationException` that belongs to someone else (an
  inner `withTimeout` that fired, an awaited job cancelled elsewhere) is an
  ordinary failure while the caller is active. Under `withContext(NonCancellable)`
  the caller counts as active, so a cleanup tail keeps its failures as values.
- `suspendRunCatching` (`:core:common`) replaces `runCatching` in suspend code.
  It catches `Throwable`, like `runCatching`.
- Keep a narrower `catch` as it is and make its first statement
  `currentCoroutineContext().ensureActive()`. Do not swap a
  `catch (e: Exception)` for `suspendRunCatching`: that widens the catch to
  `Throwable`.
- `runCatchingNonSuspending` marks a block that cannot suspend (the lambda is
  neither `suspend` nor inline, so a suspend call does not compile). It is a
  classification, not a fix, and the right tool for per-item cleanup loops.
- Also accepted: `catch (e: CancellationException) { ...; throw e }` before the
  catch-all in the same `try`, with no `return`, `break` or `continue` in it;
  a catch-all whose first statement is `if (e is CancellationException) throw e`;
  a catch-all that ends in an unconditional `throw e` of the caught value.
- Around a commit, decide cleanup or rollback from what the transaction
  returned or wrote, never from whether an exception arrived: Room can report
  cancellation after it committed (C0.6-C0.8).
- Test propagation and cleanup together, from inside a launched coroutine:
  record whether the function returned and whether the
  `CancellationException` left the call itself. A stub that cancels the
  caller must also throw, or the catch is never reached. A hard-coded
  `withContext` delivers the caller's cancellation at its boundary anyway, so
  a cancelled-parent test behind one is a guard, not a red-before test.

`SuspendCatchAllCancellationTest` (`:app`, architecture) enforces this as a
zero gate (since C1c, 2026-10-29): every site it finds fails, with no list of
exceptions. Zero means zero sites the scanner can see, not proof that all
cancellation is handled. Without type resolution the gate reads "suspend
context" from the nearest `suspend fun`, coroutine builder block or
`suspend`-typed property, and does not gate `catch (RuntimeException)` or
`catch (IllegalStateException)`; the limits are on `SuspendCatchAllScanner`.

---

## Logging And Privacy Rules

- Use privacy-safe logging only.
- Production code should call `PrivacyLogger`, not `Timber` directly. The only
  direct `Timber` exceptions are app bootstrap and the logger boundary itself.
- Use `SafeErrorCode`, `PrivacyMetadata`, `PrivacySafeString` and redacted
  value types for log metadata.
- Allowed log values: safe error codes, coarse status, counts, booleans and
  allowlisted technical reason codes.
- Forbidden log values: OCR text, document titles, file names, folder names,
  entity values, SAF URIs, local paths, signatures, password material and raw
  exception messages.
- Privacy static tests must scan current production module source roots instead
  of hard-coded monolith paths, and failures should identify module, relative
  file and named pattern so boundary regressions are actionable.
- A module whose unit tests read another module's sources from disk applies
  `beamdocs.repository.scanning.tests`, which declares every module's shipped
  source sets as test inputs; without it Gradle reports the task UP-TO-DATE
  after an edit to a scanned file and the guard never runs. Not checked
  automatically.
- Debug/QA exports must be redacted and local.
- Do not add analytics, crash SDKs or telemetry without explicit product
  approval and documentation updates.

---

## OCR And Smart Rules

- OCR remains on device.
- OCR status must not block preview, share, print, discard or save in
  PostScanReview.
- In the `PendingScanSession` scan/import path, technical finalization
  enqueues OCR best-effort right after the hidden pending row is attached, so
  the analysis can be ready while the user is still in PostScanReview. It
  writes no OCR status, and a scheduler failure must not fail finalization.
  `Save document` re-enqueues OCR only when the document would otherwise have
  no OCR, so a lost request is still covered.
- Pre-save header recognition is allowed only as a lightweight, in-memory
  PostScan helper. It may render the first-page header ROI for a safe suggestion,
  but `Save document` must never wait for it, and it must be cancelled on Save,
  Discard, document change and route disposal.
- Pre-save header suggestions are provisional. Full OCR may replace auto-filled
  pre-save name/folder suggestions only while the user has not manually edited
  or explicitly selected those fields. Explicit no-folder selection suppresses
  proposed folder creation on save.
- Smart Organization uses stable domain keys and model values, not localized UI
  text.
- Smart Naming V2 uses domain contracts from `:domain:documents`:
  `DocumentNamingMode`, `DocumentNameDecision`, `PrivacySafetyScore`,
  `SemanticConfidenceScore`, `SuppressionPolicyResult`, `NeutralNamePolicy`,
  `FieldCandidate` and `ForbiddenNameCategory`. Decisions must follow the
  explicit pipeline `extract -> validate -> privacy evaluate -> suppress/keep
  -> neutral fallback/template render`; do not let UI strings, raw OCR snippets
  or ad hoc regex-only checks become the decision boundary.
- `DocumentNamingMode.DETAILED` is a free setting, not a privacy bypass.
  Detailed v1 may only render a shortened validated document number after
  anchor/format/privacy checks. Amounts must not be rendered into names.
- Smart Naming V2 layout-aware extractors live in the domain naming boundary
  and are candidate producers only. `IssuerFieldExtractor`,
  `DocumentDateFieldExtractor`, `DocumentNumberFieldExtractor` and
  `AmountFieldExtractor` may use OCR layout hints, anchors and format checks,
  but they must return `FieldCandidate` values with privacy evaluation and
  closed-list semantic confidence components before any later pipeline stage can
  consider them. Amount candidates remain `LOW` privacy and must not render into
  document names.
- Smart Naming V2 shadow stats are local aggregate counters only. They may
  record `SHOWN`, `APPLIED`, `EDITED` and `IGNORED`, suppression counts,
  safe-suggestion coverage and leakage counts, but must not persist or expose
  raw suggested names, OCR text, issuer/title values, entity values, paths or
  URIs. Shadow stats must not call or train Correction Memory.
- Smart Naming V2 Language ID is an optional local enhancer. Keep ML Kit
  Language ID in `:data:ocr`; domain code should consume only
  `DetectedLanguage(code, confidenceBand)` and continue to fall back to the
  existing keyword heuristic when detection is unavailable, failed or low
  confidence. Do not persist or log raw OCR text, language samples, suggested
  names, issuer/title values, paths, URIs or entity values for language
  detection.
- Weak classification must not be rescued into confident suggestions by random
  entity evidence.
- Explicit fiscal receipt context such as `PARAGON FISKALNY`, combined with
  receipt structure/tax/payment markers, is strong receipt evidence and must not
  lose to `OFFICIAL_LETTER` merely because issuer extraction is noisy. Receipt
  issuer/store extraction must block repeated fiscal/table tokens such as
  `RABAT`, `NIP`, `SUMA`, `RAZEM`, `PTU`, `VAT` and `SP OP A` before ranking
  candidates.
- Issuer extraction is rule based. A specific institution name may exist only
  as data in `KnownIssuerOverrides`, never as a branch in extraction code. An
  override is allowed only where a general header rule cannot recover the
  canonical name, and the list is capped at 3 entries per category and 15
  overall. Every override is proven by exactly one fixture that fails when the
  entry is removed. Neither an override nor its fixture may carry a person
  name, address, account, identifier or any other personal value, and a person
  name must never be hardcoded anywhere in recognition code.
- Keep raw OCR/entity values out of diagnostics and logs.
- Fixture and benchmark updates should guard real regressions, not encode one
  user's document noise as broad product truth.

---

## PDF, Export And Share Rules

- Prefer SAF for user-chosen export destinations.
- Use FileProvider only for scoped share/open paths with minimal grants.
- Do not expose thumbnails, broad cache directories or internal storage roots.
- Generated filenames should be safe and not leak sensitive OCR/entity data.
- Header-derived names may use only allowlisted generic labels such as
  `Skierowanie`/`Referral` plus a safe date. Do not include patient/user names,
  issuer strings, addresses, access codes, barcodes, document IDs, medical
  details, amounts, IBANs, emails or other raw OCR/entity values.
- Sharing/exporting creates a copy outside BeamDocs; UI copy should be honest.
- The original document should remain unchanged unless the user explicitly
  performs a destructive edit.
- A4 normalization v1 belongs to `:core:storage` as a render-based PDF policy:
  output pages are portrait A4 (`595 x 842 pt`), content is fit-centered with
  the shared margin, any source page failure rejects the whole output, and the
  rasterized copy does not promise preservation of text layers, vectors,
  forms or original PDF technical properties.

---

## Backup And Restore Rules

- Current folder backup is compatibility-oriented, not the final secure backup
  format.
- Secure archive format is `.bdbak`.
- Restore defaults to merge-as-new.
- Restore never overwrites existing committed documents by default.
- Validate archive/header/manifest/entries before committing.
- Wrong password, tamper, corruption or interruption must leave existing data
  unchanged. `PopulatedLibraryRestoreFailureTest` (JVM) and
  `BdbakRestoreFailureDeviceTest` (device, all ten tables and every file)
  prove it against a populated library (BK3); a new failure path of the
  restore adds its case there.
- A format v4 `sourceType` is one of `BDBAK_V4_SOURCE_TYPES` (`scan`,
  `import`, `restore`, in `:domain:documents`): the reader refuses any other
  value and export writes `restore` instead, only in the archive (BK3). A new
  `sourceType` value is a format change and needs a format bump with its
  preserved archive, because a v4 reader refuses it. Stated risk: a newer
  writer cannot repair a v4 archive that already holds a non-standard value;
  that archive stays refused (none is known to exist). A test pins the exact
  set; that a set change came with a format bump is a review step, not
  checkable automatically.
- Backup manifests must not include OCR text, raw entity values, local paths,
  SAF URIs, signatures, billing state or DataStore dumps unless explicitly
  approved by a later architecture decision.
- Every new persisted user decision (a column, preference or stored choice
  the user made) goes into the `.bdbak` workspace or onto the exclusion list
  in `BeamDocs_App_Flow.md` -> Encrypted backup (.bdbak), in the same change
  (DQ10, 2026-11-07). `BdbakColumnInventoryTest` (BK2a) fails on any table
  or column of the newest exported Room schema that is not classified as
  archived, restored locally, excluded, local infrastructure or retired
  (the pending learning fate ended with BK2b).
- A `.bdbak` format or payload change adds a preserved archive to
  `data/backup/src/test/resources/bdbak-preserved/`, written once by the
  commit **before** the change, with its README row (commit, password,
  SHA-256, expected result), registry entry and JVM + device restore case
  (BK1, 2026-11-07). `PreservedBdbakDirectoryGuardTest` checks that file,
  README row and registry agree and that the bytes match; that a change
  needed a new archive, and that the file came from the named commit, is not
  checkable automatically and stays a review step.

---

## App Lock And Screenshot Protection

- App Lock is not encryption.
- Use Android BiometricPrompt/device credential for v1.
- Do not implement a custom PIN in v1 unless explicitly approved.
- Sensitive screens may use `FLAG_SECURE`: document preview, OCR viewer,
  signatures, backup and restore.
- Screenshot permission is a release-visible, DataStore-backed privacy setting,
  disabled by default. Enabling it requires an explicit informed-consent dialog;
  while enabled, it intentionally overrides `FLAG_SECURE` on every route,
  including the global App Lock protection. Disabling it restores protection
  immediately. It must not change encryption or storage policy.
- Test background/resume, timeout, deep-link and recents behavior when App Lock
  is touched.

## Billing And Pro Debug Rules

- Production entitlement decisions flow through `ProAccessManager`.
- Do not add manual Pro mutation APIs, fake purchase managers or hidden release
  entitlement toggles.
- Temporary Pro QA overrides must be debuggable-build only, in-memory,
  non-persistent and reset on app restart. They may wrap `ProAccessManager` for
  local screenshot/flow QA, but must not write fake Pro state to DataStore or
  become a purchase source.

---

## Dependency Rules

- Add dependencies only when they solve a real production problem.
- `minSdk` is 29 in `app`, `benchmark` and the library convention plugin
  (decision: Project Memory -> Cross-cutting rules). Do not add `SDK_INT`
  branches or `@RequiresApi` for API 29 or lower; delete such a branch when
  you touch it. Keep hardware fallbacks that no API level guarantees, such as
  generating the document key without StrongBox. Not enforced automatically:
  the gates run `:app:lintDebug`, but Lint's `ObsoleteSdkInt` is only a
  warning there and library modules are not linted from `:app`.
- Check privacy behavior, network behavior, maintenance status, license and APK
  size impact before adding external SDKs.
- Release builds must not package debug-only model/runtime assets unless a
  release decision explicitly approves it.
- Prefer AndroidX/Google platform libraries already aligned with the project
  over new frameworks.
- Update cadence: one dependency day per quarter, in January, April, July and
  October.
  - Start with a read-only check of every `gradle/libs.versions.toml` entry
    against its latest stable release; it follows the T0 method of the
    maintainability plan.
  - Then update one family per slice, each with its own PR, gates and QA
    criteria.
  - Kotlin, KSP, AGP and Gradle move together in their own slice.
  - A `targetSdk` change remains a separate protected decision.
  - An ML Kit or Play services update that changes the Firebase,
    DataTransport or Play services artifacts, or their entry points, turns
    `:app:verifyReleasePrivacy` red on purpose. Change the allow-list in
    `ReleasePrivacyRules` only as a reviewed privacy decision in that slice,
    never to make the update pass.
  - Not automated: there is no Dependabot or other update service until
    release preparation decides otherwise. Nothing checks the cadence
    automatically; when a quarter's first month has no recorded dependency
    day, offer one to Rafael.
  - Last dependency day: 2026-11 (maintainability plan T0-T6). Next: 2027-01.
- For Gradle modularization, use the `beamdocs.*` convention plugins from
  `build-logic` for new modules instead of repeating Android/Kotlin/Compose,
  Hilt or Room configuration in each module.
- `:core:privacy` owns privacy value objects and the privacy logger
  (`OperationalUri`, `RedactedUri`, `PersistedSafPermissionToken`,
  `DocumentRef`, `PrivacyLogger`, `PrivacyMetadata`, `PrivacySafeString` and
  `SafeErrorCode`). App/domain/data code should import these from the module
  instead of reintroducing app-local privacy primitives.
- `:core:common` owns JVM-neutral helpers only. Do not move `Context`,
  `Activity`, `ContentResolver`, Compose, Room, Hilt Android implementation or
  Android resource access into `:core:common`; those belong in later platform,
  data, app or UI slices.
- `:core:platform` owns platform-facing contracts with no raw `Context`,
  `Activity`, `Window` or `ContentResolver` in public domain-facing APIs.
  Android implementations that need those runtime types stay in `:app` or later
  data/platform adapter modules. Backup's platform-facing repository contract
  lives here because its public operations accept `OperationalUri`; UI-facing
  backup result and restore models remain in `:domain:backup`, while
  `:data:backup` owns SAF and archive implementation details.
- `:core:security` owns App Lock policy/state and security contracts. App code
  may adapt those contracts to Hilt, Compose, credential prompts and
  `FLAG_SECURE`, but domain-facing security APIs should stay free of Android UI
  implementation details.
- `:core:storage` owns document storage boundaries: `SecureDocumentStore`,
  document envelope crypto, PDF validation
  and rendering helpers, and share/open/print FileProvider helpers. It may use
  Android storage APIs internally, but public storage-facing APIs must not expose
  raw paths/URIs beyond existing logical refs and operation boundaries. It must
  not import app/domain document models; app adapters should map to small
  storage-facing models such as `ShareableDocument`.
- `:core:settings` owns settings-facing contracts and clean settings models in
  package `com.rafaelpaula.beamdocs.core.settings`: `SettingsRepository`,
  `BackupSettings` and backup access/outcome states. `ThemeMode` and
  `DocumentSettingsRepository` live in `:core:common`; the naming-mode setting
  contract `DocumentNamingSettings` lives in `:domain:documents`
  (`documents.domain.naming`).
  DataStore implementation details stay in `:data:settings`; feature modules
  must consume these contracts instead of depending on data settings.
- `:core:ui` owns shared Compose UI only: BeamDocs theme, color/type/spacing/
  radius/motion tokens and proven reusable Beam components. Do not
  move feature screens, ViewModels, navigation orchestration, DataStore
  repositories, billing logic or Android activity setup into this module.
- `:core:navigation-contract` owns lightweight route and entry contracts that
  can be shared by app and future feature modules. It must not depend on
  `:app`, `:data:*` or `:feature:*`, and it must not own `NavHost`,
  NavController orchestration, feature screen implementations, ViewModels,
  Hilt bindings or Compose UI.
- Root navigation orchestration belongs to `:app` under the app-level
  `navigation` package. Do not put `NavHost`, bottom navigation, scan launchers
  or feature route wiring under `core.*` packages; those are app shell
  responsibilities.
- `:core:scanner` owns the small Android/ML Kit scanner wrapper shared by the
  normal scan flow and signature capture flow. Feature modules may depend on it
  for scanner launch/result parsing, but feature modules must not depend on
  `:feature:scan` just to reuse scanner behavior. It also owns the
  `ScannerOutput` origin type, the `ScannerOutputCleaner` contract and its one
  implementation (`AndroidScannerOutputCleaner`), the ML Kit directory name (one
  definition), its leftover owner (`MlKitScannerOutputOwner`) and its App Lock
  wipe contribution (`MlKitScannerAppLockCache`, an `ExternalScannerCache`).
  `:core:scanner` depends on `:core:storage` for the sweep and wipe contracts,
  never the reverse (SEC2i-b, `ModuleDependencyDirectionTest`). `PdfReady` and
  `ScannerOutput` have internal constructors and no public `copy`; tests in other
  modules build them only through the `:core:scanner` test fixtures
  (`testImplementation(testFixtures(project(":core:scanner")))`), pinned by
  `ScannerOriginSealTest`.
- `:ui:document-contract` owns shared document presentation contracts used by
  multiple document-facing feature modules: detail/PostScan UI state models,
  `DocumentDetailController`, shared OCR/status/palette helpers and small
  reusable document UI helpers. It may depend on document/folder domain models
  and core UI/storage types needed for presentation, but it must not own
  navigation orchestration, repositories, Room, WorkManager, Hilt bindings or
  feature implementation screens.
- Domain modules are JVM-only boundaries. `:domain:documents` owns document
  models, repository contracts, classification and pure intelligence logic;
  `:domain:folders` owns folder models/contracts and folder alias policy;
  `:domain:ocr` owns OCR status/scheduler/artifact contracts and pure canonical
  OCR value contracts; `:domain:backup` owns pure backup scheduling contracts,
  UI-facing backup result, restore preview, selected-ref, encrypted
  backup/restore result and wipeable password models;
  `:domain:signatures` owns JVM-safe signature models, PDF signing contracts
  and signed-PDF outcome models. Domain modules must not import Android
  framework, Room, Compose or Dagger APIs. Keep Android, storage,
  privacy-logging and data-adapter implementations in `:app`, `:core:*` or
  `:data:*` according to the relevant boundary.
- `:data:documents` owns the documents Room boundary: `AppDatabase`,
  document/folder/reminder/correction/OCR artifact DAOs, entities, migrations,
  mappers and repository implementations for the domain repository contracts.
  It may depend on domain contracts and storage/privacy core modules, but must
  not depend on `:app` or any feature module. `:app` remains responsible for
  Hilt binding aggregation, `Room.databaseBuilder`, WorkManager worker wiring,
  export adapters and OCR platform adapters until their later slices.
- `:data:backup` owns backup and restore data/platform implementations:
  `.bdbak` archive format helpers, SAF backup readers/writers, backup/restore
  staging, auto-backup WorkManager adapter and Android-bound backup use cases.
  It may depend on data/domain/core modules needed for committed documents, but
  must not depend on `:app` or feature/UI modules. It implements the
  `:core:platform` backup repository contract and maps internal DTOs/entities
  and Android refs to `:domain:backup` UI-facing models before they reach
  feature modules.
- `:data:ocr` owns Android OCR adapters and OCR work orchestration: ML Kit text
  extraction, OCR render/preprocess helpers, OCR WorkManager worker/scheduler,
  processor and privacy-safe OCR flow observer. It may depend on
  `:data:documents` for OCR artifact status constants and repositories through
  domain contracts, but must not depend on `:app` or feature/UI modules.
- `:data:settings` owns DataStore-backed app settings persistence and implements
  the `:core:settings` contracts. Settings UI and ViewModels must not depend on
  this module directly; data settings must not import app shell or feature/UI
  implementation packages.
- `:data:signatures` owns saved-signature image storage/import processing and
  PDF signing implementations. It implements `:domain:signatures` PDF signing
  contracts and the Android/SAF-facing `SavedSignatureRepository` contract from
  `:core:platform`. Signature data code must not depend on `:app` or feature
  modules.
- `:feature:scan` owns the current scan/import UI state, scan ViewModel and
  scan cleanup policy for the normal scan/import to pending-review flow. It
  should depend on core/domain contracts, not data implementations; scan quota
  and document settings should go through `DocumentSettingsRepository`.
  `ScanViewModel` must not import Android `Activity`, `Intent`,
  `ActivityResultLauncher`, `IntentSenderRequest` or own `ScannerClient`.
  Scanner launch leaves the feature through `ScanUiEffect.LaunchScanner(...)`
  with clean scan parameters only, and scanner completion returns through
  `onScannerResult(ScannerResult)`. App shell owns the launcher and delegates
  Activity Result parsing to `:core:scanner`.
- `:feature:postscan` owns the PostScanReview Compose route, screen and
  components. It must not depend on `:feature:document`; shared behavior flows
  through `DocumentDetailController` and app-level navigation callbacks.
- `:feature:settings` owns Settings, Privacy settings, Data & Backup settings
  route UI and saved-signature settings route wiring. It depends on
  `:core:settings` for settings state/actions, `:core:platform` for
  platform-facing backup/signature contracts, and domain modules for clean
  result/state models. It must not depend directly on data modules.
- `:feature:signatures` owns the in-place signing UI that Detail hosts through
  `:ui:signing-contract`, signature placement UI and the signing ViewModel. It must not depend on `:feature:scan`; shared scanner
  behavior comes through `:core:scanner`, and saved-signature/PDF-signing work
  must go through `:core:platform` / `:domain:signatures` contracts rather than
  `:data:signatures`.
- Home and Folders UI live in `:feature:document` (one shared `DocumentsViewModel`,
  DQ6 2026-11-21) and backup UI in `:feature:settings` (DQ7); there are no reserved
  empty feature modules.
- A module in `settings.gradle.kts` must either ship sources or be listed as a
  reserved boundary in `ModuleDependencyDirectionTest.reservedEmptyModules` with
  owner, reason and activation plan. An undocumented empty module is treated as
  a leftover.
- `ModuleDependencyDirectionTest` is the permanent production dependency gate:
  domain must not depend on app/data/feature/UI contracts, data must not depend
  on app/feature, feature must not depend on app/data/feature, core must not
  depend on app/data/feature/UI contracts, and `:ui:document-contract` must not
  depend on app/data/feature implementations. Core must not depend on domain
  except the exact pairs `:core:platform -> :domain:backup` and
  `:core:platform -> :domain:signatures`: their contracts take `OperationalUri`
  from the Android library `:core:privacy`, while those domain modules are JVM
  libraries (no removal planned; that needs its own architecture decision).
  `coreToDomainDependencyExceptionsMatchDeclaredDependencies` pins the pair
  list in both directions. There are no other accepted production
  dependency-direction exceptions; do not add new exceptions without a specific
  architecture decision and follow-up split plan.
- Do not introduce a package name that already exists in another module.
  Existing split packages are a shrinking baseline: do not add new ones and do
  not widen an existing one.
- The architecture gate also scans production Kotlin imports. Feature modules
  must not import `*.data.*` implementation packages, even if a Gradle
  dependency is not present. Domain modules must stay JVM-pure: no Android
  framework, Room, Compose, Dagger or Hilt imports. `javax.inject.Inject` is
  allowed because it matches the current lightweight domain construction style.
- Architecture Hardening Stage 2 is the accepted dependency-direction baseline:
  do not reintroduce feature-to-data Gradle dependencies, feature imports of
  data implementation packages, domain Android/Room/Compose/Dagger/Hilt imports,
  or app-shell navigation ownership outside `:app` without a documented
  architecture decision and a small follow-up slice.
- Architecture Hardening Stage 3 is the accepted boundary baseline. Preserve the
  release-safe billing boundary, regression gates, scan/signature use-case
  ownership, Settings state split and backup data-boundary cleanup. Architecture
  gates apply to production source sets and feature presentation code;
  exceptions for test/tooling/generated/technical entrypoints must be explicit
  and justified.
- Pre-RC work follows release-first sequencing: baseline/scope cleanup, billing
  and Pro boundary verification, privacy/trust gate, OCR/Smart release asset
  gate, main workflow smoke, then optional behavior-preserving large-screen UI
  refactors and cross-screen accessibility QA. Do not put optional UI
  refactors ahead of release gates unless Rafael explicitly changes the
  release priority.
- Shared test helpers belong in `:test-utils:common` for JVM-neutral fixtures
  and `:test-utils:android` for Android/Robolectric/instrumentation helpers.
  Production modules must not depend on test utility modules.

---

## Localization And Accessibility

- Do not hard-code user-facing strings.
- `:core:ui` owns every shared string resource. A feature module reads it
  through `com.rafaelpaula.beamdocs.core.ui.R`; it does not redeclare the key.
- `:app` may declare a key only when the layer gate bars a `core.ui.R` import
  or when the manifest is the only consumer. Today that is exactly
  `reminder_notification_title` and `app_name`.
- A key declared in two resource modules is a defect, not an override: the
  app module silently wins the merge, so the `:core:ui` text never ships.
- Every locale a module declares must translate that module's whole default
  key set. A missing translation needs a baseline entry naming an owner, a
  reason and a removal plan; the baseline is currently empty.
- `translatable="false"` excuses a key from translation, never from
  ownership.
- Preserve existing localization keys unless renaming is explicitly scoped.
- A count in user-facing text is one `<plurals>` resource holding the whole
  sentence, with the count and any other value as positional arguments, so
  each locale picks its own word form and order. Never glue a number or a
  phrase to a fixed string in code (2026-11-26, `DocumentsRouteMessages`).
  One `<plurals>` picks its form by one count. When a sentence carries more
  counts, the others become neutral counter labels ("skipped: 3") or a phrase
  whose form does not depend on the number; a line of counts only may be one
  `<string>` of labels (`restore_auto_preview_counts`). Every quantity shows
  the number, since French and Portuguese use "one" for 0 too, unless the
  caller never passes 0 (step 0b, 2026-11-26).
  Not checked automatically in general; lint `MissingQuantity` only checks
  that each plural has every quantity its locale needs, and
  `BackupSettingsCopyContractTest` checks the number only in the backup
  count plurals.
- Test or reason about long Polish and German strings.
- Minimum touch target is 48dp.
- Important icons need content descriptions or must be explicitly decorative.
- Color must not be the only carrier of meaning.
- Large font scale must remain usable at 150% and 200% for touched UI.

---

## Verification Map

| Change type | Expected verification |
| --- | --- |
| Documentation only | `git diff --check` on touched docs. |
| Kotlin compile-affecting change | `:app:compileDebugKotlin --console=plain` while working; `codex_check.ps1 -Mode kotlin` before a PR or a done report (a small slice leaves it to CI, `docs/codex/WORKER_BRIEF.md` -> Test Size), because only the gate compiles every test source and runs the other modules' tests. |
| Shared token/symbol/resource removed or renamed | Grep every module for the old name, then the full `-Mode kotlin` gate. A `core:*` deletion typically breaks a contract test in another module. |
| Domain logic | Targeted unit tests plus compile. |
| Room schema | Migration/DAO tests plus compile. |
| OCR/Smart | Targeted intelligence tests plus privacy-safe log review when relevant. |
| Smart Naming settings/contracts | Domain naming contract tests, Settings ViewModel tests when UI state changes, architecture dependency gate when module dependencies change, plus compile. |
| Export/share/FileProvider | Targeted tests or manual smoke plus manifest/provider review. |
| Backup/restore | Wrong-password, tamper, corruption and no-partial-commit tests where relevant. |
| UI layout | Compile, Rafael's look check, then the captures in `docs/codex/WORKER_BRIEF.md` -> Look Evidence. |
| String resources | `:app:testDebugUnitTest --tests "*localization*"` covers both halves of the gate: completeness/orphans per module and cross-module duplicates. Add device QA when visible text changes. |
| Privacy/security | Leak checks for raw URI/path/password/OCR/entity values where practical. |
| UI frame performance (2026-10-08, Rafael) | Before changing code, confirm the mechanism with one composition-traced block. Run one interleaved release A/B series (≥ 4 rounds × 25) at the end of the whole work package, not after every slice; per slice, the instrumented tests and the profile are enough. Judge motion by eye on release builds only. Background: `docs/codex/DETAIL_ENTRY_SMOOTHNESS_PLAN.md` sections 9–11. |
| Document deletion / artifact lifecycle | `:data:documents:testDebugUnitTest` plus `:app:testDebugUnitTest` (the static gate `ModuleDependencyDirectionTest` for the single entry point lives in `:app`), and `:data:documents:connectedDebugAndroidTest` on a phone when a migration or transaction boundary changed. |
| Release/store-production candidate | Verify fake Pro entitlements and hidden toggles are removed/gated, debug-only screenshot/Pro QA toggles are release-invisible, debug-only model/runtime assets are excluded, release permissions/dependencies match Data Safety, and run the scoped release build/checks. |
| Pre-RC release-first slice | Run the slice-specific gate, inspect scoped diff, keep unrelated parked changes untouched, commit only real slice changes, and push after each completed slice when requested. |

Always run `git diff --check` before final response for code or documentation
changes unless blocked.

Ratchet gates fail in both directions. When a slice lowers a counted ceiling -
`RawDimensionRatchetTest` is the current one - lower the checked-in number in
the same slice; leaving the headroom for the next slice is what the downward
failure exists to prevent.

---

## Practical Review Checklist

The review checklist lives in `docs/codex/REVIEW_CHECKLIST.md`.
