# BeamDocs Architecture Revision Plan

**Status (docs audit 2026-10-21):** historical. Closed - see
`ARCHITECTURE_REVISION_CLOSURE.md`; named leftovers are in
`ARCHITECTURE_REVISION_FOLLOW_UPS.md`. Current architecture: `ARCHITECTURE.md`.

Successor to `ARCHITECTURE_CLEANUP_PLAN.md`, which closed with slice 19 (size
gate with shrinking baselines). That plan removed the measurable dispatcher and
boundary debt. This one removes the remaining structural debt: path-shaped
storage APIs, oversized ViewModels and screens, and the baseline itself.

Scope: `:core:storage`, `:data:*`, `:feature:*`, `:app`. Protected areas touched:
scan/save, backup/restore, data model and migrations, signatures, billing
(Paywall only), App Lock (viewer only). Every protected slice needs explicit
scope approval before it starts.

---

# Part 0 — Decisions to record before any implementation

These are ADRs, not implementation notes. They are written down first because
every later slice depends on them and because two of them (artifact lifecycle,
viewer session ownership) cannot be reversed cheaply once call sites move.

## ADR-1 Artifact references

`ArtifactRef` is not a path wrapper. It is a persistent UUID with a typed
wrapper per artifact kind:

- `DocumentPdfRef`
- `DocumentThumbnailRef`
- `DocumentTextArtifactRef`
- `StagedPdfRef`

The fourth wrapper was added in slice 4A. ADR-3 mints refs for
`DocumentOcrArtifactEntity` as well, so a three-kind registry could not represent
every legacy locator the migration has to cover.

The document identity stays `Long`. The UUID identifies the *artifact*, not the
document, and is never surfaced in logs, analytics or user-visible strings.

The registry maps a ref to an opaque storage key. It does **not** store the
original file name, document title or SAF URI. Today's on-disk names can carry
the document title; moving to UUID-shaped names is a privacy improvement and is
therefore the target state.

Getting there needs an explicit step. Three constraints look independently
reasonable and are jointly contradictory: the migration must not touch the
filesystem (ADR-3), renaming happens lazily on next write, and legacy columns
are dropped one release later. A document nobody opens is never written, so it
never materialises, so its legacy locator is still the only way to find it — and
the legacy column cannot be dropped. Lazy rename is therefore **not** the
mechanism. Materialisation is an explicit background pass (slice 4E), and its
completion is the entry condition for dropping legacy columns.

## ADR-2 Registry states

| State | Meaning | Transitions out |
|---|---|---|
| `MIGRATION_PENDING` | legacy record awaiting materialisation | → `REGISTERED` |
| `REGISTERED` | ref exists, availability unverified | → `AVAILABLE`, → `MISSING` |
| `AVAILABLE` | artifact verified present | → `MISSING`, → `DELETED` |
| `MISSING` | document exists, artifact does not | → `AVAILABLE` (re-verification), → `DELETED` |
| `EXPIRED` | staging lifetime elapsed | → `DELETED` (cleanup) |
| `DELETED` | deliberately removed | terminal |

Rules:

- A ref is never reused, including after `DELETED`.
- `MISSING` never deletes the document. The UI keeps today's unavailable-artifact
  presentation.
- `MISSING → AVAILABLE` is a real transition and must be implemented. Artifacts
  come back: restore from `.bdbak`, `DocumentThumbnailRepairScheduler`, SAF
  permission regranted. The alternative — restore minting a new ref — is
  acceptable for restore only, and must then be stated per path.
- **Restore, decided 2026-08-20 (S0-c4).** Restore always mints new refs and
  never resurrects a `DELETED` one. It has no ref to re-verify: an archive
  carries files, not registry rows, so there is nothing to match against — and
  matching would be wrong, because a ref that was deliberately deleted names an
  artifact the user removed, not the one being restored. Re-verification
  (`MISSING → AVAILABLE`) stays the rule for every other path that makes an
  artifact come back. This holds by construction, not by convention: the commit
  path reserves fresh refs and never reads an existing row.
- `EXPIRED` applies to staging alone and triggers cleanup.
- The table lists outbound transitions only, which left two inbound edges
  implicit. Slice 4A made them explicit: `DELETED` is reachable from every
  non-terminal state (a document can be deleted before its ref was ever verified
  and before a legacy record materialised), and `EXPIRED` is reachable from every
  non-terminal state for `STAGED_PDF` alone. Nothing transitions *into*
  `MIGRATION_PENDING`.
- **Who verifies:** `REGISTERED → AVAILABLE` runs on the repository-owned IO
  dispatcher, never lazily on first read from a Compose scope. A read of an
  unverified ref returns `REGISTERED` and schedules verification; it does not
  block on `stat()`.
- **Retention:** `DELETED` rows are pruned by the same cleanup worker that
  handles `EXPIRED`, after a fixed retention window long enough to keep restore
  idempotent. Without this the registry grows without bound.

**Resolving a `MIGRATION_PENDING` ref.** The registry stores no path — but it
must still be able to find the artifact before materialisation. It therefore
carries a private back-reference to the owner of the legacy locator,
`ownerType + ownerId` (for example `DocumentPdf` + document id), and nothing
else. Only the data-layer adapter dereferences it, by reading the legacy column
on that owner, and only for as long as dual-read is active. Contracts above the
data layer never see a path, and the registry itself never stores one. After
materialisation the back-reference is dropped along with the state.

## ADR-3 Migration constraints

- Room migrations run in a transaction; filesystem operations do not. The
  migration therefore **must not touch the filesystem** — no renames, no moves,
  no existence checks. It mints UUIDs in state `MIGRATION_PENDING` with an
  `ownerType + ownerId` back-reference for `DocumentEntity.fileUri` /
  `thumbnailUri`, `PendingScanSessionEntity` and `DocumentOcrArtifactEntity`,
  and nothing else.
- Filesystem work happens afterwards, in `ArtifactMaterializer` (slice 4E), one
  artifact at a time, off the migration path.
- Dual-read stays in place for at least one release **and** until every record
  has materialised. Legacy columns are dropped in a separate, later commit whose
  entry condition is both of those, not elapsed time alone.
- Interrupted migration must be restart-safe and idempotent. This is a named
  test, not an assumption.

## ADR-4 Backup and restore compatibility

This was the largest hole in the previous draft and it sits inside a protected
area.

- A `.bdbak` written before the migration carries legacy paths; one written
  after carries refs. Restore must accept both.
- Restore mints refs for imported artifacts and **must not resurrect refs in
  state `DELETED`**. A restored artifact whose ref matches a `DELETED` row gets
  a new ref.
- Round-trip equivalence is tested in both directions across the migration
  boundary: legacy backup → migrated app, and post-migration backup → app
  rolled back to dual-read.

## ADR-5 Viewer session ownership

`@ViewModelScoped` and "scoped to the route entry" are different mechanisms;
two ViewModels on one route would get two instances. The decision:

- `PdfViewerSessionCoordinator` is scoped to the viewer route's
  `NavBackStackEntry`. It survives rotation, gets its own instance per window,
  and ends the session exactly once, idempotently, when the entry leaves the
  back stack.
- It is a **facade over the existing `PdfViewerSessionManager`**, not a
  replacement. `PdfRenderer` ownership stays where `PdfRendererClosingGuardTest`
  already guards it: a renderer is shared per file with a refcount, and the last
  session to release it closes it. Per-session renderers on the same file are
  the close-while-in-use crash that guard exists for.

## ADR-6 Staging pipeline result

`PendingScanArtifactPipeline` returns a sealed result. No control-flow
exceptions.

- `Prepared(ref, metadata)` and `Fallback(ref, reason, metadata)` always carry a
  valid `StagedPdfRef`.
- `ValidationFailure` and `CleanupFailure` leave the document untouched and only
  change session status.

## ADR-7 Size gate semantics

Recorded so the parser has a specification rather than an implementation.

- A `@Composable` function's size is its physical line count from the `fun`
  keyword to the closing brace of its body.
- `Modifier` counts as one parameter. A callbacks object counts as one
  parameter.
- All `@Composable fun` declarations count: private, local and `@Preview`.
  (`@Preview` bodies are excluded from the *screen file* line gate, per the
  existing exclusion for previews and fixtures, but a `@Preview` composable is
  still parsed so the parser has no silent blind spot.)
- Android API ownership and the route-host allowlist are recorded in the same
  ADR, so slice 1B has something concrete to enforce zero-tolerance against.

---

# Part 1 — Gate repair

## Slice 1A — Fix the measurement, then specify it

The gate is currently wrong in both directions, so every prioritisation derived
from it is suspect. `topLevelParameterCount` in
`ModuleDependencyDirectionTest.kt`:

- **Over-counts by one** on a trailing comma — `count` starts at 1 and every
  comma increments. `SettingsViewModel` has exactly eight parameters and is
  within the limit, yet carries a baseline entry.
- **Under-counts** on function-type parameters: `->` decrements the generics
  depth via `>`, the counter goes negative, and every subsequent top-level comma
  is ignored.
- Does not track `{}`, so a default-value lambda containing a comma is
  mis-counted.
- Does not skip comments or string literals.

Work:

- Replace the hand-rolled counter with **one small PSI analyzer**, not a fix plus
  a second parser. Repairing `topLevelParameterCount` while building a separate
  Composable parser would leave two independent Kotlin analyses to keep
  consistent, and the defects above are exactly the class of bug that recurs in
  hand-rolled scanning. The single analyzer reports:
  - `@Inject constructor` parameter counts,
  - `@Composable` declarations,
  - their parameter counts and line ranges.
  The gate tests consume that one model.
- Remove the false `SettingsViewModel` baseline entry. The other four
  `InjectConstructor` entries are real: `OcrWorkProcessor` 12,
  `DocumentDetailViewModel` ~20, `DocumentsViewModel` 13,
  `CreatePendingScanSessionUseCase` 10.
- Analyzer tests, shared across both gates: annotations, comments, string
  literals, generics, function types, trailing commas, lambda default values,
  expression bodies, nested local functions.
- Write Part 0 ADR-7.

**Baseline consequence.** This slice *grows* the baseline, because two new gates
start reporting. That is expected and is the single exception to the shrinking
rule — see the Definition of Done.

**Verification.**
`.\gradlew.bat :app:testDebugUnitTest --tests "com.rafaelpaula.beamdocs.architecture.*" --console=plain`

**Risk.** Low. No production code changes.

**Outcome (landed).** `KotlinSourceAnalyzer` is the single PSI model behind all
three declaration gates; the hand-rolled counter, its bracket-matching helpers
and their regexes are gone. Thirteen analyzer tests cover the defect classes
above plus CRLF sources, overloads, and nested/local/preview composables.

The false `SettingsViewModel` entry is removed and the constructor gate passes
with the four real violations unchanged, which confirms the PSI count agrees
with the regex count everywhere the regex was not wrong.

Two new gates are live. `@Preview` composables are parsed but excluded from
both, per the AGENTS.md preview exclusion. The baseline grew by 94 documented
entries — 41 composables over 120 lines (worst: `BeamDocsAppNavHost` 755,
`NavGraph` 754, `DocumentsScreen` 662, `PostScanReviewContent` 546) and 53 over
8 parameters (worst: `DocumentDetailScreen` 30, `DocumentsScreen` 28,
`HomeDashboardContent` 28, `FolderHubContent` 27). Every entry names the slice
that removes it, so the distribution doubles as a work map: post-scan,
documents list and document detail carry most of it.

---

# Part 2 — Cheap structural slices (no protected areas)

## Slice 2 — FolderCommands

Domain commands for create, rename, pin, delete-with-documents and move, each
returning a domain result. Transactions, validation, UI error mapping and Smart
Organization learning are preserved exactly. Folder CRUD leaves
`DocumentsViewModel`.

Directly shrinks a baselined 13-dependency constructor, so it pays for itself
against the gate.

**Protected:** Smart Organization learning behaviour — preserve, do not
redesign.

**Outcome (landed).** `FolderCommands` in `:domain:folders` owns create, rename,
pin, delete-keeping-documents, move and the folder-count read behind
`FolderCommandResult` / `FolderMoveResult` / `FolderCountResult`. Nothing throws
for a condition the list is expected to handle; the ViewModel maps results to
string resources, analytics, selection state and non-fatal logging with the same
error codes as before. `DocumentsViewModel` drops `FoldersRepository` (13 → 12
constructor dependencies) and gets five lines shorter despite the added mapping.

The scope approval this slice needed was not the extraction but the learning
asymmetry it exposes. A move from the list records the folder preference only,
bypassing `RecordFolderLearningUseCase`, which Detail and post-scan use to also
write correction memory and demote a corrected rule. Rafael's call: preserve it
verbatim, and treat unification as a separate product decision. `FolderCommands`
therefore does not depend on `CorrectionMemoryRepository` at all, so the
asymmetry is structural rather than a habit that can drift; the decision is
recorded in `BeamDocs_Project_Memory.md`.

`MaxPinnedFolders` moved out of the folder-hub UI package into
`MAX_PINNED_FOLDERS` next to the command that enforces it — it had exactly one
caller, and a limit checked by the caller is the duplication this plan removes.

19 command tests plus the existing list tests, no baseline change.

## Slice 3 — Chrome and Folder Hub seam

Selection chrome and the bulk bar move to `:ui:document-contract`.
`:feature:folders` owns `FolderHubSearchStateHolder`; `:app` depends on the
contract, never the implementation. Selection ownership and routes are
unchanged.

**Outcome (landed).** `DocumentSelectionChrome`, `ChromeOwnerId` and
`BulkActionBar` (with its label-fit policy and that policy's test) now live in
`:ui:document-contract`. `BulkActionBar` had exactly one caller — the app shell
— so the contract module is its natural home rather than a feature internal.

`FolderHubSearchStateHolder` stayed in `:feature:document` rather than moving to
the reserved `:feature:folders` module: the holder reads `DocumentSearchMatcher`,
`DocumentUiModel` and `toUiModel` from the document list package, so moving the
type alone would have split that package across modules and traded one boundary
violation for another. What changed is ownership of its *acquisition*:
`DocumentsRoute` now resolves it itself in `Folders` mode, so `:app` no longer
names the type. `hiltViewModel()` inside the route resolves the same
`NavBackStackEntry` the shell was passing — `TopLevelDestination` is a plain
`Box` and does not override `LocalViewModelStoreOwner` — so scoping and
lifetime are unchanged, and the Home/Favorites fallback path is untouched.
Moving the holder into `:feature:folders` belongs with the rest of the folder
package, i.e. slice 12A, not here.

`:app` production sources now import three symbols from the document list
package: `DocumentsRoute`, `DocumentsTopLevelMode`, `DocumentsViewModel` — the
route entry point and the shared view model, which is composition-root work.
`appProductionSourcesImportDocumentListRouteEntryPointsOnly` enforces exactly
that set with a zero baseline, and was verified to fail when the allowlist is
narrowed, so it is not a vacuous gate.

---

# Part 3 — Storage contracts and migration

Split into six commits. The previous draft treated this as one "mini-ADR"
slice; it is the most expensive and highest-risk work in the plan and it crosses
two protected areas at once (data model / migrations, backup / restore).

The surface is wider than it looks: `SecureDocumentStore` exposes `String`
paths across `savePdf`, `securePdf`, `isSecurePath`, `exists`, `renamePdf`,
`generateThumbnail`, `deleteArtifact`, `saveTextArtifact`, `readTextArtifact`
and the readable-PDF scopes; `DocumentEntity` stores `fileUri` and
`thumbnailUri` as columns; `PendingScanSessionEntity`,
`DocumentOcrArtifactEntity`, share, preview cache and backup/restore all read
them. Database is at version 23.

## Slice 4A — Contracts only

`ArtifactRefCodec`, `ArtifactRegistry`, `DocumentArtifactStore`. Types, codec
and state machine, with unit tests and no call sites. Defines the lifecycle of
PDFs, thumbnails, staging and preview cache, the cleanup owner, and the
dispatcher for every operation.

**Outcome (landed).** Six files in `com.rafaelpaula.beamdocs.core.artifact`
inside `:core:storage`, the module every `:data:*` and `:feature:*` consumer
already depends on, in a new package so slice 4C call sites are greppable.
Nothing imports them yet.

`ArtifactId` is a value class that rejects anything but a canonical lowercase
UUID and redacts itself in `toString`, as does every `ArtifactRef`; no rejection
reason in the codec echoes its input, because the input can be a legacy path.
`ArtifactRefCodec` persists `<kind token>:<uuid>` so a ref read from the wrong
column is rejected instead of silently resolving to the wrong kind, and
`looksLikeRef` gives 4B its dual-read discriminator without a full decode.

`ArtifactRecord` enforces the ADR-2 invariants at construction: the
`ownerType + ownerId` back-reference exists exactly while the row is
`MIGRATION_PENDING`, owner type and artifact kind agree, and only staging rows
are `EXPIRED`. `materialized()` flips the state and drops the back-reference in
one step, which is the atomicity 4E needs. Mapping a corrupt persisted row is
explicitly the data adapter's job in 4B, not this contract's.

`ArtifactRegistry` and `DocumentArtifactStore` are `suspend`-only and document
that the implementation owns the IO dispatcher; `hasPendingMigrations()` is the
completion signal 4F waits on. Two ADR gaps were closed rather than worked
around — see ADR-1 (fourth kind) and ADR-2 (inbound edges).

29 unit tests, no baseline change.

## Slice 4B — Database migration, dual-read

**Protected:** data model and migrations.

**Approved 2026-08-17.** Rafael approved this scope: `AppDatabase` 23 → 24, the
registry table, the data-layer dual-read adapter and the three migration tests.
No filesystem work, no backup format change, no call-site moves — after 4B the
app behaves exactly as before.

Approved together with the intent to carry the chain through to 4F. That
condition is part of the decision, not a hope: the transitional state is the most
complex of the three (legacy columns *and* registry *and* dual-read), so stopping
after 4B or 4C leaves more complexity than today with none of the benefit.

Legacy columns → UUID registry in `MIGRATION_PENDING`. No filesystem access
(ADR-3). Dual-read so a rollback still resolves artifacts. Tests: upgrade from
23, restart mid-migration, idempotent re-run.

The migration is one-way for the user — no downgrade to 23 after the update
ships — so the restart-safety and idempotence tests are entry conditions for the
commit, and QA runs on a device with real documents and a backup taken first.

Open decisions 2 and 3 do **not** block this slice: UUID-shaped on-disk names are
a 4E question and the restore re-verify/mint choice is a 4D question.

**Outcome (landed).** `AppDatabase` is at 24 with `artifact_registry`
(`ArtifactRegistryEntity`, `ArtifactRegistryDao`), and `MIGRATION_23_24` mints one
`MIGRATION_PENDING` row per legacy locator. No filesystem call anywhere on the
path; nothing writes through the registry yet, so the app behaves exactly as
before.

Two gaps in the 4A contract had to be closed first, because the migration could
not otherwise represent what ADR-3 tells it to mint:

- **`ArtifactOwnerType` is a `(table, column)` pair, not a table.** The
  back-reference is `ownerType + ownerId` and nothing else, so a row owning two
  locators needs two owner types. `pending_scan_sessions` owns `stagedPdfRef`
  *and* `thumbnailRef`; `document_ocr_artifacts` owns three text-artifact
  columns. Seven entries now, and the enum names are part of the storage format.
- **`ArtifactOwner.id` is text.** `pending_scan_sessions` is keyed by a `String`
  session id, so a `Long` owner id could not address it. The `Long` constructor
  survives for the row-id tables and still rejects unpersisted rows.

**What the migration deliberately skips.** `document_ocr_artifacts.layoutJson`
and its two siblings hold *either* a path to a stored artifact *or* the text
inline. `readTextArtifact` tells them apart by asking the filesystem, which ADR-3
forbids here, so the migration matches the on-disk shape instead —
`%/SecureTextArtifacts/%.bdtxt`, now owned by `SecureTextArtifactNaming` so both
readings agree on one definition. Inline text gets no ref, because there is no
artifact behind it.

`document_ocr_derived_caches` holds three more columns of the same kind and is
**not** covered: ADR-3 does not name it, and a derived cache is regenerable
rather than migratable. 4F has to either confirm that reading or extend 4B's
locator list before it drops anything.

The dual-read adapter is `LegacyArtifactLocatorResolver` over
`LegacyArtifactLocatorDao`, both in `:data:documents`. `classify` splits a column
value into `Ref` / `Legacy` / `Absent` — a well-formed ref of the *wrong* kind is
`Absent`, never a fallback to the legacy branch, because a decodable ref is never
a file name. `legacyValueOf` dereferences the back-reference and returns nothing
once the column has been rewritten to a ref. `RoomArtifactRegistry` owns the IO
dispatcher and applies every transition as a compare-and-set on the previous
state, so a row another writer moved is reported rejected rather than
overwritten.

Idempotence is structural, not incidental: the unique index on
`(ownerType, ownerId)` constrains pending rows only — SQLite treats NULLs as
distinct, so materialised rows, whose back-reference is dropped, are unaffected —
and every locator's `SELECT` excludes owners the registry already covers.

27 JVM unit tests (mapper, resolver, registry) and four instrumented migration
tests: full mint, inline OCR text left alone, restart with refs already present,
and an idempotent re-run. All four pass on a device (A065, API 36), which closes
the restart-safety and idempotence entry conditions. QA on real documents, with a
backup taken first, passed on 2026-08-17: backup and restore both work across the
migration boundary. That was the last open condition on 4B — the migration is
one-way for the user, so it could not be signed off on instrumented tests alone.

That run surfaced seven pre-existing failures in `:data:documents` androidTest,
none of them from this slice and none worth folding into it:

- Four `AppDatabaseMigrationTest` cases start from schema 15 or 16, and the
  exported schemas only go back to 17 — those JSONs have never been committed, so
  those cases have never been able to run.
- Three `RestoredWorkspaceRepositoryImplTest` cases fail on
  `Could not initialize plugin: MockMaker`: the module puts `mockito-kotlin` on
  the androidTest classpath without `dexmaker-mockito`, so Mockito cannot start
  on a device at all.

## Slice 4C — Call-site migration

One consumer per commit, each with an equivalence test against the legacy path.
Order: documents repository → thumbnails → preview cache → share → OCR
artifacts.

**4C-1 documents repository (landed).** `DocumentsRepositoryImpl` no longer hands
a column value to `SecureDocumentStore`. Every read of `documents.fileUri` and
`documents.thumbnailUri` goes through `DocumentArtifactPaths`, a data-layer seam
over the 4B dual-read adapter that answers with a path whatever shape the column
holds: a legacy value passes through unchanged, a ref resolves through its
`MIGRATION_PENDING` back-reference, and anything else resolves to nothing. That
covers existence checks, readable thumbnails, rename, delete and pending cleanup.

The seam lives in `:data:documents` rather than in the repository because 4F
deletes it whole together with the columns, and because no consumer above the
data layer may classify a column value.

Behaviour is unchanged today: nothing writes refs into document columns yet, so
every column still classifies as legacy. Two guards keep it that way once 4E
starts writing them — a ref that no longer has a legacy locator resolves to
`null` and the document reports its file as unavailable rather than guessing a
path, and thumbnail repair refuses to write a regenerated path over a column that
already holds a ref. The `null` case is the hole slice 4E fills with
`DocumentArtifactStore`; it cannot be reached before 4E exists.

Verified: `:data:documents` 120 unit tests / 0 failures, of which
`DocumentsRepositoryImplTest` is 46 (four new equivalence tests: a pdf ref
resolving to the same path as the legacy column, a materialised ref reported
unavailable, deletion through both ref columns, and repair leaving a registered
thumbnail column alone). `:app:compileDebugKotlin` clean with the Dagger graph
regenerated, architecture guards 39 / 0. Not run: device QA — this commit changes
no on-disk behaviour.

**4C-2 thumbnails and the envelope storage migration (landed).** The second
consumer is the one that reads *both* document columns raw and writes paths back:
`MigrateExistingDocumentStorageUseCase`, which rewrites plaintext and v1 artifacts
into v2 envelopes. It sat above the data layer and took `DocumentItem`s from
`getStoredDocumentsSnapshot()`, whose `fileUri` and `thumbnailUri` are the stored
column values — which stop being paths the moment 4E rewrites one.

That snapshot is gone from `DocumentsRepository`. In its place is
`getDocumentStorageLocations()`, returning `DocumentStorageLocation` — a resolved
`pdfPath` and `thumbnailPath` per document, plus `isRegistryOwned` for a document
whose column already holds a ref. Removing the generic "hand me the raw columns"
accessor rather than patching its one caller is the point: it was the last way for
a consumer above the data layer to obtain an unclassified column value.

Three guards, all unreachable before 4E and all cheaper to write now than to
retrofit:

- A registry-owned document is **skipped**, not migrated. Its artifact belongs to
  the materialiser; moving the file here would mean writing a path back over a ref.
- A prepared-migration journal entry for a registry-owned document is left
  untouched — neither resumed nor rolled back — because rolling back deletes a
  "secure copy" this migration can no longer prove it owns.
- `updateDocumentStorage` refuses a document whose columns hold refs, so a race
  that slips past the first guard fails the caller's `runCatching` and rolls its
  prepared copies back instead of deleting a source it never replaced.

Behaviour on legacy columns is unchanged, which is what the new equivalence test
pins: the same document migrated through a resolved ref path and through its legacy
column produces the same result, the same storage update and the same plaintext
deletions.

Verified: `:data:documents` 122 unit tests / 0 failures (two new: a pending ref
resolving to the same paths as the legacy column and flagged registry-owned, and
`updateDocumentStorage` rejecting a registered column); `:app` 189 / 1, the one
failure being `RawDimensionRatchetTest`, which reports raw `.dp` literals *fell* to
119 — an uncommitted UI change of Rafael's, not this slice. Architecture guards
green, `:app:kspDebugKotlin --rerun` and `:app:compileDebugKotlin` clean. Not run:
device QA — nothing on disk changes.

**4C-3 the viewer and the first-page preview cache (landed).** The third consumer
is everything that opens a document's PDF to render it: the viewer session, the
warm-up coordinator, the detail workspace and the post-scan preview — all of them
feeding `PdfFirstPagePreviewCache`, whose fingerprint is derived from the file the
path points at. Each of them read `documents.fileUri` from a `DocumentItem` and
handed it to `PdfPageRepository`.

The resolved path now rides on the model that already carries the row.
`DocumentItem.pdfPath` is what `DocumentArtifactPaths` resolved, filled in by the
single-document mappings only — `getDocument`, `getDocumentSnapshot` and
`getDocumentFlow`. `mapDocumentForDisplay` already resolved that path for its
`isFileAvailable` check, so exposing it costs nothing; resolving a whole list
would cost one registry lookup per row once the columns hold refs, so list items
keep `pdfPath == null` and a test pins that. `fileUri` is untouched and still the
stored column value for the consumers slices 4C-4, 8 and 10 still own.

`DocumentDetailUiModel` carries the same field, which is what keeps the detail
open path free of a second row read (F3): the route hands the viewer the path
detail already resolved. Post-scan keys its preview state on `pdfPath` instead of
`fileUri`, open and close together, so a session is never opened under one string
and closed under another.

`null` means "no readable file" everywhere, and never falls back to the column:
the viewer resolver reports no document, the warm-up ends, post-scan counts an
open failure and retries into its placeholder. In detail the case cannot arise —
`isFileAvailable` is false without a path, which routes to `FileNotFound` before
`Success` — and none of it is reachable before 4E writes the first ref.

Verified: `:data:documents` 125 unit tests / 0 failures (three new: a pending ref
and its legacy twin producing the same `pdfPath` and the same availability, a
materialised ref producing none, and the list leaving `pdfPath` unresolved without
touching the registry); `:feature:document` 273 / 0 (three new, including the two
resolver cases); `:feature:postscan` 89 / 0; `:app` 189 / 1, the one failure still
`RawDimensionRatchetTest` against an uncommitted UI change. Architecture guards
green, `:app:kspDebugKotlin --rerun` and `:app:compileDebugKotlin` clean. Not run:
device QA — nothing on disk changes, though the post-scan and detail previews are
worth a look in the next QA pass.

**4C-4 share, open-with and print (landed).** The fourth consumer hands a path to
`FileProvider`: `ShareManager` opens `ShareableDocument.fileUri` as a `File`,
fingerprints it and copies it into the share cache. That field was filled from
`DocumentItem.fileUri` — the stored column — on every share, open-with, print and
prepare call.

The field is now `ShareableDocument.pdfPath` and `toShareableDocument()` returns
`null` when the document has none, so a document the data layer could not resolve
simply has nothing to share. That is the outcome each caller already had for a
missing file: every one of them treats a `null` intent as "no app or file
missing", so the new branch reuses the existing failure path rather than adding
one. `ShareDocumentKey` keys on the same resolved path, which keeps a prepared
share tied to the file it was prepared from.

The viewer's own document lost its column value entirely: `PdfViewerDocument`
carries `pdfPath`, because since 4C-3 the resolver only ever put the resolved
path in it. Its `toDomainDocument()` sets `fileUri` to that same path — the
viewer has no column to put there and nothing downstream of a share, print or
open-with event reads it.

The list was the one caller with no resolved path to give. Single share used to
build a synthetic `DocumentItem` out of the list row inside the route; that
mapping is gone. `DocumentsAction.ShareClick` now falls through to the ViewModel,
which re-reads the row exactly like bulk share already did and emits
`DocumentsEvent.ShareDocument`. Both share paths share one `shareDocuments(ids)`
helper. The cost is one row read per shared document at the moment the user taps
share — affordable on a bounded selection, unlike resolving every row on every
list emit, which is why list items still carry no path.

Verified: `:ui:document-contract` 50 unit tests / 0 failures (three new: a
registry-ref document and its legacy twin producing the same shareable document,
an unresolved artifact producing none, and a list row producing none);
`:core:storage` 148 / 0; `:feature:document` 273 / 0; `:feature:postscan` 89 / 0;
`:app` 189 / 0 with the architecture guards green — `RawDimensionRatchetTest`
passes again since the ratchet was lowered to the measured 119.
`:app:kspDebugKotlin --rerun` and `:app:compileDebugKotlin` clean. Device QA
passed (2026-08-17): share, open-with and print from the list — single and bulk —
from the detail screen and from the viewer.

**4C-5 OCR artifacts (landed).** The last consumer is two different things wearing
one name. The OCR worker reads `documents.fileUri` to open the PDF it extracts
from, exactly like the four consumers before it — that one is now
`DocumentItem.pdfPath`, and a document the data layer cannot resolve produces no
extraction, which is the outcome an unreadable file already had: `FAILED`, one
`EXTRACTION_FAILED` event, no new branch. The same move covers the final
pre-save header recognition in document detail, whose parameter stops being
called `pdfRef` because it never was one.

The other thing is the OCR text columns, and it is the reason this slice waited
until last. `document_ocr_artifacts.layoutJson` and its two siblings hold
*either* a path to a stored artifact *or* the text inline, and
`readTextArtifact` tells them apart by asking the filesystem: a value that is not
an encrypted file on disk is returned as the text itself. Slice 4B minted refs
for these columns, so the first ref 4E writes into one would come back out of the
store as if a user's OCR layout read `dtext:…`. Nothing would throw; the layout
would simply fail to parse and the extracted-text snapshot would show the ref.

`DocumentArtifactPaths.ocrTextValue` closes that: a ref resolves through its
`MIGRATION_PENDING` back-reference, and a legacy value — path *or* inline text —
passes through untouched, because the store's existing distinction between the
two is still the right one. Both the read (`getReadyOcrLayoutJson`) and the
delete of superseded artifacts go through it; a column that resolves to nothing
is left alone rather than deleted through a value the repository can no longer
locate. `document_ocr_derived_caches` is deliberately not routed through the
seam — 4B minted no refs for it, so its columns can only hold legacy values, and
open decision 6 still owns that question.

Verified: `:data:documents` 127 unit tests / 0 failures (two new: a layout ref
and its legacy twin yielding the same JSON, and a materialised ref yielding
nothing without the ref ever reaching the store); `:data:ocr` 50 / 0 (two new:
extraction taking the resolved path whichever shape the column holds, and no
resolved path producing `FAILED` without calling the extractor);
`:feature:document` 274 / 0 (one new: recognition skipped without a path);
`:app` 189 / 0 with the architecture guards green. `:app:kspDebugKotlin --rerun`
and `:app:compileDebugKotlin` clean. Device QA passed (2026-08-17): an OCR run
produced normal text with no ref leaking into the extracted content, and the
pre-save header suggestion still appears.

With this, slice 4C is complete: no consumer above the data layer reads a raw
artifact column any more except the three slices 8, 10 and 5 still own
(signing, A4 copy, staged scan artifacts), all of which must land before 4E.

## Slice 4D — Backup and restore compatibility

ADR-4 in code: dual-format read, ref minting on restore, no resurrection of
`DELETED`, round-trip tests in both directions across the migration boundary.

**Protected:** backup/restore. Needs its own approval and its own QA pass.

**Outcome (landed).** Pre-migration `.bdbak` files retain their archive-local document handles;
new backups preserve an encoded PDF artifact ref when the source document has one. Both are opaque
archive entry keys during restore, so a dual-read rollback accepts either spelling. Each restored
PDF and thumbnail receives a newly minted `MIGRATION_PENDING` registry row in the same Room
transaction as its restored document row, so 4E receives every restored artifact for
materialisation. A terminal `DELETED` registry ID is never revived: restore always mints a new
identity and retries an insert-time collision. Unit coverage writes a current ref-shaped archive,
restores that shape through the commit path, keeps the legacy archive shape, and checks the terminal
row stays terminal, both restored artifact rows are pending, and a later transaction failure leaves
no pending registry row behind.

## Slice 4E — `ArtifactMaterializer`

The step that makes 4F possible. An asynchronous pass, running after the
migration rather than inside it, that moves or renames one artifact at a time
and atomically flips that registry row from `MIGRATION_PENDING` to `REGISTERED`
while dropping its `ownerType + ownerId` back-reference. Per-artifact atomicity
means an interrupted pass leaves a mix of materialised and pending rows, both of
which resolve correctly under dual-read.

Runs on the repository-owned IO dispatcher, yields to foreground work, and is
suspended while a backup is in progress. Exposes a completion signal: "no rows
remain in `MIGRATION_PENDING`". That signal, not a release count, is what 4F
waits on.

Tests: interrupted mid-pass, restart, idempotent re-run, a row whose legacy file
is already gone (→ `MISSING`, document untouched), and concurrent access to an
artifact being materialised.

**Decision (4E-1, landed).** `artifact_registry.storageKey` is a persisted opaque
key, never a key derived on read. New refs seed it from their UUID-shaped identity,
but the registry remains the source of truth so storage naming can evolve without
orphaning existing artifacts. The 24 → 25 migration adds the nullable column
without changing pending rows. `DocumentArtifactStore` is implemented behind the
existing 4A contract and the data-layer resolver now prefers the pending legacy
locator, then the stored key for a materialised ref. Staging remained pending
until the Slice 5 staging follow-up moved its path-shaped consumers.

**Decision (4E-2, landed).** Materialisation is a deduplicated WorkManager pass
without a user-visible progress surface. It yields while WorkManager reports
tagged backup work as enqueued or running; the manual encrypted backup now also
uses its one unique work name. Copying happens under the new key first, then a
single Room transaction records `storageKey`/`REGISTERED` and rewrites the owner
column; only afterwards is the legacy file deleted. A missing source becomes
`MISSING` without deleting its document. The worker reported processable and
staging-pending counts separately because `PENDING_SCAN_PDF` and
`PENDING_SCAN_THUMBNAIL` were held back; the Slice 5 staging follow-up removed
that exclusion, so staging is now a subset of the processable queue and the
separate count survives only as an upgrade-QA signal.

## Slice 4F — Legacy removal

Drop legacy columns and the dual-read adapter.

### Upgrade safety strategy — revised 2026-08-20

*Superseded (maintainability plan D3, recorded in D5, 2026-11-07): schema 34 dropped the escrow, the cleanup journal and every migration below 33; this section is history.*

`MIGRATION_PENDING` is not an entry condition a database migration may assume away.
A user can install the 4F build before WorkManager has drained the queue, and
Room migrations cannot copy files between schema steps. The 26 → 27 migration
therefore cannot drop an unresolved locator and hope the worker had already run.

The migration stays SQL-only and makes the bridge explicit and bounded:

1. It first verifies that every non-ref legacy owner value is represented by its
   matching `MIGRATION_PENDING` registry owner. A mismatch aborts the migration
   without logging the locator; losing a readable artifact is worse than a safe
   failed upgrade.
2. It copies only those pending locators into a private, data-layer-only
   `pending_artifact_locators` escrow keyed by `artifactId`, then rewrites the
   owner columns to their encoded refs. The registry keeps the ref identity;
   the escrow has no public contract and exposes no value above `:data`.
3. The former broad `(Ref | Legacy | Absent)` resolver is deleted. A narrow
   pending bridge resolves a locator only while that ref is still
   `MIGRATION_PENDING`; normal reads resolve by storage key. This preserves a
   document's readability during the upgrade window without retaining legacy
   columns or reintroducing generic path-shaped APIs.
4. `ArtifactMaterializer` consumes the escrow value. Its Room transaction moves
   a successful ref to `REGISTERED` (or a gone source to `MISSING`) and deletes
   the escrow row in the same transaction. A failed or cancelled copy retains
   the escrow, so retry is possible. A later release may remove the narrow
   bridge only after the last supported pre-27 upgrade path is retired; it must
   not rely on an elapsed worker run between chained Room migrations.

`smartSummaryJson` follows the same no-orphan rule. It has no product read path,
but the derived-cache lookup reads it to clean up the prior encrypted blob. The
26 → 27 migration moves each non-null
value into a private `pending_smart_summary_cleanup` journal before dropping
the column. A durable unique cleanup worker deletes the encrypted text artifact
first and removes its journal row only after deletion succeeds. A process death
after file deletion is safe because deletion is idempotent; a failure leaves the
journal row for retry. `document_ocr_derived_caches` remains, along with the
existing `entitiesJson` / `segmentsJson` cleanup path.

The migration test must cover inline OCR text that is ref-shaped but has no
matching registry owner: it remains inline and is never classified as an
artifact ref or moved to escrow.

**Bridge-removal exit condition — all three:** 4D landed,
`ArtifactMaterializer` reports zero remaining `MIGRATION_PENDING` rows across
the fleet's supported upgrade paths, and the last supported pre-27 upgrade path
has retired. This is not an entry condition for 4F: escrow exists specifically
so a 26 → 27 upgrade with a non-empty queue remains readable and retryable.

**The supported-upgrade-path half of that exit condition is currently vacuous (2026-08-19).**
BeamDocs has never been published — `app/build.gradle.kts` is still
`versionCode = 1` and Rafael is the only user. The shipped-release requirement
exists so that no user can jump from a pre-migration version straight to one
without the legacy columns; with nothing in the field, it protects nobody. The
materialisation half stands as the bridge-removal condition, but its scope shrinks accordingly: prove
`ArtifactMaterializer` drains a real 23 → 24 upgrade on a device with test data,
rather than across a fleet's upgrade paths. Re-read this the moment a build
reaches anyone else — the condition becomes real again with the first install.

**Sequence it early, not just before release.** The obvious reading is to hold
legacy removal until launch preparation, because that is when it is cheapest in
release cycles. That reading is wrong here: release is far off and substantial
work follows this plan, and the transitional state — legacy columns *and*
registry *and* dual-read — is more complex than either end state. Every slice
written while it lives pays for two sources of truth, in the code and in every
review. The recommendation is therefore to close the size baseline (1B) and then
take 4F, so the work that follows starts with one source of truth and a
zero-tolerance gate.

---

## S0-c1b outcome — LANDED 2026-08-20

The pending-scan half of the ref-first commit. S0-c1 deliberately covered only the
A4 copy; this slice takes the other new-document path, the one a finalized scan or
import produces.

**What landed.** A finalized session now becomes a document inside the data layer,
in one call: `PendingScanDocumentWriter.savePendingDocument(pendingSessionId)` in
`:domain:documents`, implemented by `PendingScanDocumentRegistrar` in
`:data:documents`. It promotes the staged PDF, renders the preview through
`PendingScanThumbnailRenderer`, and hands the render to
`DocumentArtifactCommitter.commitThumbnail` — reserved and journalled before the
bytes are copied, written into `documents.thumbnailUri` in the transaction that
closes the journal row. `FinalizePendingScanSessionUseCase` keeps status, error
codes and the OCR enqueue, and owns no artifact at all.

No migration, no schema change; `AppDatabase.version` stays 26.

### Deviations on landing

1. **The PDF half was already ref-first** — `promoteToDocumentPdf` mints the
   document ref before any row exists — so only the thumbnail needed adopting. Hence
   `commitThumbnail` beside `commit`, sharing one private core. A `null` source
   reserves nothing and journals nothing: a missing preview is not a transaction.
2. **The writer takes a session id, not a payload.** The first shape passed the
   promoted locator through `:app` as an "opaque locator". It is not opaque: the
   legacy branch of the promotion returns what `securePdf` produced, a file path.
   Rafael rejected that as a P1 layer-boundary defect and the promotion moved into
   the writer, which is the only reason a locator no longer crosses a boundary.
3. **`promoteStagedPdf` and `discardPromotedPdf` are gone from
   `PendingScanSessionRepository`.** They were the two doors the path used. The
   registrar calls `PendingScanArtifactAccess` directly.
4. **`attachFinalizedArtifacts` takes a typed `DocumentThumbnailRef?`**, and the
   impl encodes it. A repeated finalize now goes through a new `markFinalized`,
   which leaves the thumbnail column alone — it learns nothing new about it, and
   the old code rewrote the raw column value it had just read.
5. **The render falls back to the promoted copy** when the staged artifact is no
   longer readable. This is exactly the legacy session of deviation 2: its own
   promotion consumed its staged plaintext, and without the fallback it would lose
   its preview. Both locators are resolved inside `:data`.
6. **The renderer is a separate class.** Folding it into the registrar would have
   put that type at nine constructor dependencies, over the limit, and it answers a
   different question anyway (where the pixels come from, not what a row is worth).
7. **`toInitialNameSource` was extracted** from `DocumentsRepositoryImpl` into
   `DocumentMappers`, and `toDocumentSourceType` moved from `:app` into
   `PendingScanSessionMappers`: both write paths have to agree on them.
8. **New session error code `document_row_not_written`.** A declined row was
   previously indistinguishable from any other failure.
9. **`FakeSecureDocumentStore` was lifted out of `DocumentArtifactCommitterTest`**
   into a shared internal test fake, now used by the registrar test too.

### Verification

- `codex_check.ps1 -Mode kotlin` passed (32 modules, all architecture gates).
- JVM: `PendingScanDocumentRegistrarTest` 6/6, `DocumentArtifactCommitterTest`
  10/10, `PendingScanSessionRepositoryImplTest` 12/12,
  `FinalizePendingScanSessionUseCaseTest` 7/7.
- Device (A065, API 36): `PendingScanDocumentRegistrarAndroidTest` 3/3 — a
  registered staged PDF, a legacy one, and a staged ref with no bytes, against a
  real Room database, the real envelope cipher and the real renderer.
- **Negative proof:** with the fallback of deviation 5 removed, exactly the legacy
  device case fails. The ref-shaped case stayed green throughout, which is why the
  first device test did not reveal the leak of deviation 2.

### Follow-up on landing — registry tightness

Review of the landed slice found a P1 the ref-shaped path could not show: **a consumed
legacy staged file left its `MIGRATION_PENDING` row behind.**

The mechanism is the dual-read mint. `DocumentArtifactRefs.stagedPdfRef` mints a pending
row for a legacy staged path — the *first read of the session* does it, before any
finalization — and `securePdf` then deletes that path when it encrypts it. The row
survived, naming a file nobody can produce again: unmaterialisable by 4E, uncollected by
session cleanup (which deleted the file only), and counted forever by
`stagingPendingCount()`, which is the signal 4F waits on.

The invariant is now explicit: **a legacy staged file that is consumed or deleted takes
its pending row with it.** Both consumption sites in `RegistryPendingScanArtifactAccess`
share one private helper:

- `promoteToDocumentPdf(sessionId, stored)` — takes the session because it needs the owner
  to find the row. Retirement happens only after `securePdf` returns a locator; a promotion
  that produced nothing consumed nothing.
- `removeStagedPdf(sessionId, stored)` — a dedicated staged operation used by
  `releaseArtifacts`, so both `deleteSession` and `cleanupExpiredSessions` get it. The
  generic `remove` is deliberately untouched: it also serves thumbnails, whose rows belong
  to a document that outlives the session.

Resolving the ref adopts rather than mints a second one — `mintPendingMigration` matches on
`(ownerType, ownerId)` regardless of state — so a later read of the same session gets the
retired ref back instead of a fresh pending one. That matters directly: `isStillFinalizable`
reads the session again *after* the promotion.

**Verified on device, both directions.** `PendingScanDocumentRegistrarAndroidTest` is 4/4 on
A065 (API 36) and asserts `stagingPendingCount() == 0` after a legacy finalization and after
a legacy discard. With either retirement removed, exactly the matching case fails with
`expected:<0> but was:<1>`. JVM: `RegistryPendingScanArtifactAccessTest` 12/12,
`PendingScanSessionRepositoryImplTest` 12/12.

### Concurrency closure — LANDED 2026-08-22

Two owner columns can hold the same thumbnail ref (`documents.thumbnailUri` and
`pending_scan_sessions.thumbnailRef`); `ArtifactOwnerReferenceDao` already treats
that as one live reference, and `deleteSession` skips the thumbnail once the session
has a document.

Finalization now atomically claims the unclaimed session row with
`PendingScanSessionDao.finalizeIfUnclaimed`. The registrar inserts the pending
document and assigns the document and thumbnail refs only when that conditional
update succeeds. A losing finalizer rolls back its newly registered artifacts and
returns the canonical existing document, so it cannot leave an orphaned registry row
or enqueue OCR again. `FinalizePendingScanSessionUseCase` treats that outcome as
already finalized.

**Verified.** JVM coverage exercises the created and existing outcomes. On A065
(API 36), `PendingScanDocumentRegistrarAndroidTest` 6/6 includes concurrent
finalizers against real Room storage and the envelope cipher: exactly one document is
created, the session points to it, the artifact journal is empty and every registered
artifact remains owned.

---

## S0-c3 outcome — LANDED 2026-08-20

Signed Copy commits ref-first. `SignedCopyRegistrar` validates the stamped PDF,
generates its thumbnail and gives both caller-owned sources to the signing-local
adapter over `DocumentArtifactCommitter`. The committer reserves fresh refs,
copies under their storage keys and writes the signed-copy row inside its closing
transaction; only then does it best-effort delete the sources.

The signed-copy row and `requiresSignature = false` on the original are now one
transactional outcome. A failure after either write rolls back both changes and
retires the reserved refs, so the original cannot look pending once a copy exists
and a failed copy cannot clear its flag.

The registrar deletes its sources on invalid output, thumbnail failure, declined
row, commit failure and cancellation. A post-commit read failure returns the
already-successful outcome with a null document payload rather than falsely
reporting a failed save and inviting a duplicate signed copy.

**Verification.** `SignedCopyRegistrarTest` covers success, invalid output,
thumbnail/commit/row failures, limit rejection and missing thumbnails. On A065,
`DocumentArtifactCommitterAndroidTest` proves that an exception after inserting a
signed-copy row and clearing the original flag rolls back both rows and all
reserved artifact state.

---

## S0-c4 outcome — LANDED 2026-08-20

Auto-restore commits ref-first. `RunAutoRestoreUseCase` no longer calls
`securePdf` and no longer hands `saveDocument` a path: the validated plaintext
copy and its thumbnail go through `DocumentArtifactCommitter.commit`, and the row
is written inside the committing transaction with the encoded refs.

**Sliced in two, on Rafael's call.** Restore has two write sinks, not the one the
plan implies. `RunAutoRestoreUseCase` writes per document and reports
`restored/skipped/failed`; `CommitBdbakRestoreUseCase` writes the whole workspace
— folders, documents and reminders — in one Room transaction through
`saveRestoredWorkspaceAtomically`. The committer commits one row per call, so the
`.bdbak` sink needs a batch entry point (`commitBatch`) that reserves the refs of
the whole restore under one intent and still writes the workspace in a single
transaction. **That is S0-c4b, and it must not weaken today's all-or-nothing
`.bdbak` semantics to fit a one-intent API.**

### What changed

- `RunAutoRestoreUseCase` takes `DocumentArtifactCommitter` (6 constructor
  dependencies). It is a data-layer class in `:data:backup`, which already
  depends on `:data:documents` — no new contract, no new module seam.
- `discardSources` replaces the two inline cleanup blocks. The committer takes
  back only what it created; the plaintext sources it was handed stay the use
  case's, which is what keeps every failing branch symmetric.
- The counters are unchanged by construction: an unreadable or invalid PDF is
  still `skipped`, a failure to produce or commit is still `failed`.
- Cancellation now propagates instead of being swallowed. The old
  `runCatching { saveDocument(...) }` reported a cancelled scope as a failed
  entry; the commit is wrapped in an explicit `catch (cancellation:
  CancellationException)` that cleans up and rethrows.

### Known cost, accepted

A copy under a storage key does not seed the readable cache the way in-place
`securePdf` did (the same trade D2 made for the A4 copy). Each restored document
decrypts once on first open — for a `.bdbak` library that is N documents, not
one.

### Verification

- JVM `RunAutoRestoreUseCaseTest` 6/6, rebuilt around a real committer over a
  file-set `SecureDocumentStore` fake and a fake commit store. Each case asserts
  what the row was handed, what survived on disk, and whether an intent stayed
  open. Negative probes: removing `discardSources` from the `Failed` branch fails
  the copy-failure case alone; removing it from the `catch` fails the declined-row
  case alone.
- Device A065 (API 36): new `DocumentArtifactCommitterAndroidTest` 2/2. This is
  the claim no JVM test can make — that a plaintext PDF adopted under a fresh
  `DOCUMENT_PDF` ref **decrypts back into a valid PDF**. The existing registrar
  device test covers the thumbnail half, but its PDF is promoted, not copied; the
  copy is exactly what restore and the A4 copy now depend on. With the commit
  rollback disabled, the declined-row case fails alone.
- `codex_check.ps1 -Mode kotlin` passed, EXIT=0.

### Open

- The A4 copy's own device QA (D2) is still open; the store-level half of it is
  now covered by `DocumentArtifactCommitterAndroidTest`.

---

## S0-c4b outcome — LANDED 2026-08-20

`.bdbak` restore commits ref-first through `DocumentArtifactCommitter.commitBatch`.
One intent covers the whole archive: the PDFs and thumbnails of every document are
reserved, copied and closed together, and `saveRestoredWorkspaceAtomically` runs
inside that intent's committing transaction. The archive therefore lands whole or
not at all after a kill too — either the transaction wrote everything and closed
the intent, or recovery takes back the complete set of reserved refs. There are no
N independent intents.

### The staged payload is the source

`prepareEntry` no longer calls `createDocumentFile`, no longer copies, and no
longer calls `securePdf`. `validatePdf` and `generateThumbnail` work on any
readable path (`EncryptedSecureDocumentStore.prepareReadablePdf` uses a plain file
in place), and a committed row owns a ref rather than a path — so the document
name is metadata and there is nothing to materialise first. The committer copies
straight from the staging file under a fresh storage key.

**Peak disk is unchanged, not worse.** It stays the staged library plus one
key-addressed copy, exactly what it was when `securePdf` encrypted in place. One
full plaintext copy per document disappeared from the restore. Rafael's call:
no hard cap on documents per intent — that would be a new product rule.

### Source ownership per branch

| Branch | Staged PDFs | Generated thumbnails |
|---|---|---|
| Commit succeeds | committer deletes (best effort) | committer deletes (best effort) |
| Row declined / failure / cancellation | `finally` deletes | use case deletes explicitly |

Both deletions are idempotent, so a source is never left behind and never deleted
twice.

### Ordering, and what a kill leaves

| # | Step | Exists after | A kill leaves | Taken back by |
|---|---|---|---|---|
| 1 | validate + thumbnail for N | N thumbnails | thumbnail orphans | nothing durable (unchanged) |
| 2 | `reserve(intentId, 2N kinds)` | 2N `REGISTERED` rows + 2N journal rows | refs without bytes | `ArtifactCommitJournalRecovery` |
| 3 | copy 2N sources under storage keys | bytes under 2N keys | bytes nothing owns | same pass (`isReferencedByOwner` false) |
| 4 | `commitRow`: workspace transaction + `deleteIntent` | folders, N documents, reminders, refs owned; journal empty | all of it or none | SQLite rollback |
| 5 | delete committed sources | sources gone | stale sources | nothing (committer contract) |
| 6 | follow-ups (OCR, reminders, catch-up) | scheduled work | unscheduled work | nothing (best effort, unchanged) |

A large intent's recovery may need several passes: `journal.due` returns rows per
artifact and `DEFAULT_BATCH_SIZE` is 24, so an archive of N documents is
`ceil(2N / 24)` passes. Idempotent by construction, only spread over time.

### What changed

- `DocumentArtifactCommitter.commitBatch(entries, writeRows)` plus
  `BatchArtifactSources` / `CommittedArtifactRefs`. It is a grouping over the
  existing `commitSources`; ordering, rollback and source ownership are unchanged.
  An empty entry list reserves nothing and still writes the row — a folder-only
  archive is restorable.
- `RestoreFollowUpScheduler` extracted into `:data:backup`. The use case was at 8
  constructor dependencies and the committer would have been the ninth; the
  post-commit half (OCR, reminders, auto-backup catch-up, settings, privacy
  logger) is the cohesive part that does not belong to the transaction. The use
  case is at 5.
- `RestoredDocumentWrite.fileUri`/`thumbnailUri` became `fileRef`/`thumbnailRef`.
  The domain contract stopped carrying paths.
- `RestoredWorkspaceRepositoryImpl` no longer mints a `MIGRATION_PENDING` row per
  restored locator. A restored artifact never enters the migration pool at all, so
  `RestoredArtifactRegistryWriter` and its test were deleted as dead code.
- No migration; `AppDatabase.version` stays 26.

### Verification

- `codex_check.ps1 -Mode kotlin` passed, EXIT=0 (32 modules). Note: deleting a
  `@Singleton` class leaves `:app:hiltJavaCompile*` reading a stale aggregated
  dep; `:data:documents:clean :app:clean` is required, `--rerun-tasks` on KSP is
  not enough.
- JVM `CommitBdbakRestoreUseCaseTest` 13/13 (was 10), `RunAutoRestoreUseCaseTest`
  6/6. The fake commit store moved to its own file so both classes share one.
- Device A065 (API 36): `DocumentArtifactCommitterAndroidTest` 4/4 — the new batch
  case commits three documents, one of them **without** a thumbnail, and asserts
  every adopted copy still decrypts into a valid PDF and no ref reached two
  documents. `RestoredWorkspaceRepositoryImplTest` 4/4.
- That repository class had **never run on a device**: its `setUp` called Mockito
  `mock()`, which cannot initialise on Android. Replaced with a hand-written
  `DocumentsRepository` over the real DAO, so the ref-ownership claim is now
  proven against Room instead of being unverifiable.
- Negative probes, each failing exactly one case: consuming a thumbnail ref
  unconditionally in `groupPerEntry` fails the no-thumbnail case; dropping the
  thumbnail cleanup from the `Failed` branch fails the copy-failure case; disabling
  the committer rollback fails both `.bdbak` failure branches; re-adding a
  `MIGRATION_PENDING` insert to the restore transaction fails the ref-ownership
  case on device.

### Open

- ADR-4 round-trip QA across the migration boundary (an archive written before vs
  after) is not run. Restore reads files from the archive and mints its own refs,
  so the manifest's entry ref is unaffected — but the backup-writing half still
  needs the two-direction test.
- The `.bdbak` restore has no device-level end-to-end run; the archive reader is a
  final class over the ContentResolver, so the device proof was taken at the
  committer, as in S0-c4.

---

# Part 4 — Feature slices

## Slice 5 — Scan and import staging

`PendingScanArtifactPipeline` per ADR-6. Enhancer, optimizer, A4 normalisation,
validation and cleanup move to storage/data. `:feature:scan` stops using
`Context`, `File` and paths — which also clears
`CreatePendingScanSessionUseCase` from the constructor baseline.

**Protected:** scan/save semantics. Highest behavioural risk after 4D.

**Outcome (landed).** `PendingScanArtifactPipeline` now owns the complete
scan/import staging path in `:data:documents`: MIME/display-name inspection,
app-private copy, scan enhancement, debug-only optimization, A4 normalization,
validation and cleanup. It owns the repository IO dispatcher; the optimizer
continues to own its bounded renderer dispatcher. `DataPendingScanSessionCreator`
performs the capacity preflight and persists the ready review session only after
the pipeline returns a validated artifact. A failed Room write and cancellation
delete every staged and obsolete artifact; successful persistence deletes only
superseded inputs.

The Android-shaped creator contract lives in `:core:platform`, not
`:domain:documents`, because `OperationalUri` cannot cross into the JVM-only
domain module. `:feature:scan` keeps its presentation error and analytics-key
mapping in a one-dependency adapter, but no longer owns `Context`,
`ContentResolver`, `File` or raw staged paths. The legacy pending-session
column deliberately keeps its compatible locator during the 4B dual-read
window: promoting newly staged artifacts to registry refs belongs to the
separately approved 4E materializer, not this behaviour-preserving slice.

The scan cleanup/optimization implementation and its tests moved with the
pipeline into `:data:documents`. Five staging characterisation tests cover the
ready-session, invalid-import, validation-cleanup, failed-session-write and
optimized-replacement paths. The scan feature's 12 platform-boundary baseline
entries and its constructor baseline are removed. No scan, import, save,
review, OCR scheduling or persistent-schema semantics changed.

**Outcome (staging follow-up, landed).** Slice 5 left the staged locator itself
path-shaped: PostScan, the finalize worker and the retention cleanup all read
`pending_scan_sessions.stagedPdfRef` as a file path, which is why 4E excluded
`PENDING_SCAN_PDF` and `PENDING_SCAN_THUMBNAIL` from materialisation. The
follow-up closes that.

`PendingScanArtifactAccess` in `:data:documents` is now the single owner of a
staged artifact: it registers a validated staged file under an opaque key,
resolves a stored locator to a readable path, promotes a staged artifact into
the document artifact a saved row points at, and removes either shape. The
domain model carries the resolved `PendingScanSession.stagedPdfPath` beside the
opaque `stagedPdfRef`, so PostScan takes the resolved value and `null` means "no
readable file" rather than a fallback to the column. `StagedPdfPreviewLoader`,
the staged header-OCR use case, the review-completion use case and the discard
use case no longer inject `SecureDocumentStore`; deleting the session is what
releases its artifacts, and the pending thumbnail still survives exactly when a
document claimed it.

The staged-to-saved handoff moved with it. `securePdf` on an already-encrypted
staged artifact would have returned the staged path itself, making the saved
document and the staging session share one file — and the next session cleanup
would then delete the saved document's PDF. `DocumentArtifactStore.promoteStaged`
replaces that call: it copies the staged artifact under a freshly minted document
ref and leaves the staged ref alone, so an interrupted finalization loses neither
the copy nor the source. A legacy staged path keeps the pre-slice `securePdf`
behaviour for the rest of the dual-read window.

With the consumers on the contract, `ArtifactMaterializer` no longer excludes
staging: the registry query returns every pending row and the pending-scan
columns gained their rewrite statements, so staging drains to zero on the same
pass as documents. That was the last blocker on 4F's second entry condition.

## Slice 6A — Document detail, non-artifact split

Smart Organization, folder actions and reminder actions leave
`DocumentDetailViewModel`. Does not depend on Part 3, and `DocumentDetailViewModel`
is the worst constructor in the repo — landing this early removes the largest
single baseline entry without waiting on storage.

**Protected:** Smart Organization rules, and reminder scheduling and
notification semantics — preserve, do not redesign.

**Outcome (landed).** Four feature-local collaborators, all in
`documents/ui/detail` next to `CreateA4CopyUseCase`, which is the existing
pattern for detail-owned use cases:

- `DocumentDetailEnrichmentLoader` — the preferred folder, the learned title
  proposal, correction-memory presence, seen suggestion fingerprints, the OCR
  layout and the due-date candidate, plus `DocumentDetailEnrichment` itself.
- `DocumentSmartOrganizationCommands` — apply, edit, ignore and forget, the
  fingerprint keys, and the title and document-type correction records.
- `DocumentDetailFolderCommands` — move, create, create-and-move, and the
  folders flow.
- `DocumentReminderCommands` — reminder upsert and delete.

They live in `:feature:document` rather than a domain module because
`SmartSuggestionFingerprint` and `SmartOutcome` are owned by
`:ui:document-contract`; moving Smart Organization policy across a module
boundary is a separate decision, not a side effect of this split.

Behaviour is unchanged. String resources, analytics and every
`errorTracker.logNonFatal` code stay in the ViewModel, mapped from
`SmartOrganizationResult`, `DetailFolderCommandResult` and
`DocumentReminderCommandResult` through three small `emitOutcome` helpers. The
existing ViewModel test suite is the 1:1 evidence: it constructs the new
collaborators from the same fakes and passes unchanged.

The learning asymmetry from slice 2 is preserved and now structural in a second
way: detail folder actions go through `RecordFolderLearningUseCase`, never
through `FolderCommands`. The two demotion orders are pinned by tests — an
explicit move demotes *after* the document lands, an accepted suggestion demotes
*before* it.

`DocumentDetailViewModel`: 1242 → 894 lines, 20 → 16 constructor dependencies.
Both baseline entries remain (the file and constructor limits are still
exceeded); the remaining dependencies belong to 6B and slice 7. A dead private
`recordSmartOutcome`, superseded by the one in `SavePostScanReviewUseCase`, was
removed rather than carried into the new class, along with three unused imports.

32 new tests, no baseline change.

## Slice 6B — Document detail, artifact-dependent split

A4 copy and pre-save recognition move to `DocumentPdfRef`. Loader and post-scan
save are extracted. Depends on 4C.

**Outcome (landed).** Detail PDF actions now consume only the single-document
`pdfPath` that the 4C dual-read adapter resolved. `CreateA4CopyUseCase` and
`DocumentA4CopyEligibilityResolver` reject an absent resolved path rather than
treating `DocumentItem.fileUri` as a filesystem path; their characterisation
test uses a persistent-shaped `dpdf:` value and proves the readable-PDF scope
receives the resolved path. This is the correct transitional boundary: 4E is
still the first slice that can pass a materialised `DocumentPdfRef` directly to
`DocumentArtifactStore`, so 6B neither writes refs nor materialises files.

`DocumentPdfCommands` groups the detail's A4 and final pre-save header calls.
`DocumentPostScanReviewCommands` owns the existing save-then-best-effort-OCR
handoff, including its DONE guard and privacy-safe failure code. The ViewModel
continues to own screen state, events and user-facing error mapping. The
enrichment loader now resolves A4 eligibility on its existing IO path, so the
action is exposed only for an eligible imported document.

No navigation, save semantics, persistent schema or artifact lifecycle changes.
`DocumentDetailViewModel` shrinks from 894 to 868 lines and from 16 to 15
constructor dependencies; both remaining baseline entries stay explicit for the
later detail/OCR splits.

## Slice 7 — OCR

`OcrWorkProcessor` splits into extraction, analysis and artifact persistence.
Retry, statuses and privacy-safe logging unchanged. Clears the second-worst
constructor baseline entry.

**Outcome (landed).** `OcrDocumentExtraction` owns the readable-PDF scope and
ML Kit/native extraction handoff; `OcrDocumentAnalysis` owns canonical-layout
preparation, local language detection and intelligence analysis; and
`OcrArtifactPersistence` owns the atomic ready-artifact/derived-cache success
write. `OcrWorkProcessor` retains only workflow status transitions, retry
policy and privacy-safe telemetry. Its injected constructor drops from 12 to 6
dependencies, so its size-gate baseline entry is removed. No WorkManager,
retry, OCR-status, Room schema, artifact payload, data retention or logging
semantics changed.

## Slice 8 — PDF viewer

**Outcome (landed).** `PdfPreviewRenderWidthPolicy` and `PdfPageWarmup` now
live behind `:core:storage`; the feature coordinator resolves a document on its
repository-owned IO dispatcher and delegates warming to storage. `:app` owns
the Hilt entry point and all Android share, open and print integration.

The route-scoped `PdfViewerSessionCoordinator` now owns viewer sessions,
rendering and prefetch. `PdfViewerViewModel` remains responsible for document
resolution and route events. The route, screen and workspace were split into
small composables with grouped state/configuration parameters. Cache, prefetch,
App Lock cleanup and secure-window behaviour are unchanged.

The old viewer architecture-gate baseline entries are removed: the route is
174 lines, the ViewModel 234 lines, and all viewer composables satisfy the
parameter and size gates without exemptions.

**Protected:** App Lock and secure-window behaviour.

## Slice 9 — Post-scan review

The Composable Hilt entry point is replaced by `StagedPdfPreviewLoader`. Save,
discard, retry, artifact transfer and error mapping are preserved.

**Protected:** scan/save semantics. Depends on 5.

**Outcome (landed).** `PostScanPreviewViewModel` owns the injected
`StagedPdfPreviewLoader` for the route. The review composable no longer resolves
`PdfPageRepository` through an Android `Context`; it renders the already
resolved staged PDF through the storage-owned session adapter and retains the
existing retry schedule and fallback state. Save, discard, retry, session
finalization and the staged-artifact handoff are untouched. Slice 5 is landed,
so the loader contract and its secure staged-PDF access are available before
this replacement.

**Outcome (9A landed).** The eight size-gate entries of `PostScanReviewScreen.kt`
are resolved: the file is 1189 -> 395 lines, and `PostScanReviewRoute`,
`PostScanReviewScreen`, `PostScanReviewContent` and `AddReminderSheet` are all
inside the 120-line and 8-parameter limits. Save, discard, retry, session
finalization and the staged-artifact handoff are untouched - this slice moves
code and changes signatures, nothing else.

The nine-argument `onSave` lambda that appeared in three signatures is now
`PostScanReviewSaveRequest`, and the request is built by the pure
`postScanSaveRequest`. That is the part of the split worth having: the per-field
outcomes decide which fingerprints and shadow events the save writes, and they
were previously derived inline in a composable with no test able to reach them.
Seven tests now pin them. The same applies to `postScanReviewPresentation`,
which holds the Slice 7 visibility gate, the strip role and the due-date
presentation.

The state is held in three `@Stable` holders - `PostScanReviewDraftStates`
(the draft and its three decision flags), `PostScanReviewOverlayStates` (which
overlay is open) and `PostScanReviewProgress` (saving / leaving / exit dialog).
Each holder keeps `MutableState` references rather than plain values, so every
field keeps the exact `remember` key it had as a separate declaration. That is
deliberate and not cosmetic: merging the overlay flags under one key would have
closed the folder picker when a late OCR completion changed the document's OCR
status, which is a real sequence in a review.

The route's parameters are grouped as `PostScanReviewNavigation` (four
destinations) and `PostScanReviewLifecycle` (five host callbacks), so both call
sites - the app nav graph and the session route - name what they hand over. The
`Context` uses (share/open/print, notification permission) stay in
`PostScanReviewScreen.kt`, which is the file that already carries the
`android-context` platform baseline; no new file introduces one.

The chrome moved to `components/PostScanReviewChrome.kt`, the reminder sheet to
`PostScanAddReminderSheet.kt`, and the review body, its overlays, its preview
and its Smart derivations to five files under `content/`.

**Still open in 9B/9C.** `PostScanReviewSessionRoute.kt` (file, two composables,
one parameter list), `PostScanReviewSessionViewModel.kt` (file) and the seven
parameter lists of the sheets and the form column. Baseline 65 -> 57.

**Outcome (9B landed).** The five remaining entries of the session entry are
resolved. `PostScanReviewSessionRoute.kt` is 523 -> 310 lines and both of its
composables are inside the limits; `PostScanReviewSessionViewModel.kt` is 443 ->
322.

The route now takes the same `PostScanReviewNavigation` and
`PostScanReviewLifecycle` as the review it hands over to - the two entries are
the same four destinations and the same five host callbacks, so the session
route stops re-declaring them and simply forwards. Wrapping every destination in
`completeFinalizedReview` happens once, in `completingSession`, instead of at
three call sites. `onFinalReviewContentReady` is `lifecycle.onContentReady`.

The view model shrank by moving its state vocabulary out, not by hiding logic:
`PostScanReviewSessionState.kt` holds the ui state, the preview states, the
session summary, the modes and the status rules. Those are read by the route and
its tests without going through the view model, so they were never the view
model's to own. Nothing about loading, finalization, retry, discard or the
staged pre-save recognition changed.

The disabled action row, the preview card and the discard dialog moved to
`components/PostScanSessionSurfaces.kt`. The page indicator stays a `BoxScope`
extension - its bottom-left alignment only exists inside the card.

**Still open in 9C.** The seven parameter lists of the sheets, the details card
and the form column. Baseline 57 -> 52.

**Outcome (9C landed).** The last eight post-scan entries are resolved, and
**no entry of the post-scan feature remains on the size-gate baseline**.

Five surfaces took parameter objects rather than longer argument lists:
`PostScanDocumentInfo` / `PostScanDocumentInfoActions` (the info sheet and the
card inside it were passing the same eight arguments twice),
`PostScanFolderOverlayActions`, `PostScanPreviewOverlayActions`,
`PostScanSmartSheetInput` / `PostScanSmartSheetActions`, and
`PostScanReviewFormState` / `PostScanReviewFormActions` for the twenty-three
parameter form column. The Smart sheet keeps confirm, reject and dismiss as
three separate entries: reject persists an ignored fingerprint and dismiss
persists nothing, so they must not collapse into one "closed" callback.

Three composables were also over the line limit and were split by what they
draw. `PostScanDetailsCard` is the clearest win: name, folder and due date were
three copies of the same row, and they are now one `PostScanDetailsRow` with a
label, a value and an optional Smart hint. The Smart sheet lost its header, name
field, folder list and decision buttons to siblings; the form column lost its
scrolling body, leaving the adaptive height calculation and the sticky Save bar.

Baseline 52 -> 44. What remains is `feature/document` (29), the navigation shell
(7), `feature/signatures` (7) and `feature/settings` (1).

## Slice 10 — Signatures

Signature contracts take opaque refs; bitmap decode lives in core UI/data.
Signed-copy write, thumbnail and cleanup move to the storage/signing adapter.
`SignDocumentScreen` and `SignDocumentViewModel` split — both are on the size
baseline.

**Protected:** signature repository, onboarding and placement behaviour.

**Landed.** `renderPage` and `createSignedCopy` take a document id; the signing
repository resolves it through `DocumentItem.pdfPath`, so nothing in signatures
reads `documents.fileUri` any more. Bitmap decoding sits behind
`PngBitmapDecoder` in core UI, which clears four platform-boundary baselines.

The signed-copy commit moved out of the feature use case into
`SignedCopyRegistrar`, and that move is the point of the slice rather than a
tidy-up: this is the destructive half of signing. The stamped file exists on
disk before the row that owns it, so every exit that never commits a row has to
delete the file and its thumbnail, and only a committed copy may clear
`requiresSignature` on the original. Six tests cover those exits — a
`PdfRenderer` cannot run in a unit test, so the stamping half stays uncovered
and the persisting half no longer has to be.

Stamping and persisting are also separated in time. The readable scope holds a
decrypted copy of the source document, and it used to stay open through
thumbnailing, encryption and the database write; it now closes as soon as the
signed file exists.

The screen split is a file split, not a redesign: `SignDocumentScreen.kt` went
from 1764 lines to 254, with `InPlaceSigningSession`, `SignContent`,
`SignatureActionsPanel`, `SigningPlacementControls`, `SigningPageContent`,
`SigningPage` and `SignatureOverlay` as siblings in the same package, and the
ViewModel's placement geometry extracted as `SigningPlacementReducer` (451 → 363
lines). Both file baselines are gone. What remains on the baseline is the part a
move cannot fix: `SignContent` (18 parameters), `SigningPage` (10),
`SigningPagerPreview` (9) and `SignDocumentBody` still need parameter objects,
and `SignContent`, `SigningPage` and `SignatureOverlay` are still over 120
lines. Those entries now point at the files they live in.

**Cost accepted:** `renderPage(documentId)` reads the document row on every page
render, where the old signature took a path from state. A primary-key read is
noise next to rasterising a page, and the alternative is handing a path back
across the contract, which is what this slice removed.

**Still open:** the capacity check now runs inside the signing data layer
(`SignedCopyRegistrar.capacity()`). Pro gating is a protected area, so that
placement needs Rafael's explicit confirmation even though it is a move rather
than a second implementation site.

Verified: `:data:signatures` 10 unit tests / 0 failures (six new),
`:feature:signatures` 63 / 0, `:app` 189 / 0 with the architecture guards green,
`:app:kspDebugKotlin --rerun` and `:app:compileDebugKotlin` clean. Device QA
passed (2026-08-17): page rendering and the pager, placement by drag, pinch,
corner handles and the precise controls, field detection and its opt-in jump,
signature selection and promotion, a full save clearing `requiresSignature`, and
a save cancelled mid-flight leaving neither a copy nor a cleared flag.

## Slice 11 — Settings

Route-scoped ViewModels for general, privacy, signatures, backup and debug/pro.
`Dispatchers.IO` leaves the UI. `:app` owns the App Lock and system-settings
launchers; the feature emits effects.

Two notes. First, after 1A the Settings constructor is *not* a gate violation —
this slice is architectural value, not measured debt, and should not be
prioritised by the broken measurement it currently appears in. Second, it
collided with the in-flight `SETTINGS_IA_PLAN.md` on `codex/settings-ia`; the IA
work had to land first, exactly as the previous plan sequenced slice 10 ahead of
`UI_STRUCTURE_REFACTOR_PLAN.md` slice 6.

**Unblocked 2026-08-18.** `SETTINGS_IA_PLAN.md` is closed and versioned — all
seven of its slices landed, with only device QA outstanding, which touches no
code this slice would move.

**Outcome (11-1, 11-2 and 11-3 landed).** Sixteen Settings baseline entries went
in; thirteen are resolved and removed. The three that remain belong to the
signature surface — `SignatureSettingsScreen` (composable size, platform) and
`LoadSavedSignatureBitmapUseCase` (bitmap decode) — and move with the post-scan
scanner seam, not with this slice.

**11-1 — route-scoped ViewModels.** The 800-line `SettingsViewModel` is gone,
replaced by one ViewModel per route that has state: `SettingsRootViewModel`
(appearance, naming, the two privacy switches and the QA Pro override, 5
dependencies), `BackupSettingsViewModel` (3) and `SignatureSettingsViewModel`
(2). The Privacy route keeps no ViewModel because the IA work made that screen
informational.

Three, not the five this plan named. Five route-scoped ViewModels is not
reachable: App Lock, screenshots and the QA toggle all render on the *root*
list after IA slices 2 and 5, so a separate privacy or debug/pro ViewModel would
have no route to be scoped to. Splitting by owner area instead of by route would
have reproduced the aggregate this slice exists to remove.

Backup would still have been a ~480-line ViewModel, so its two flows with their
own lifecycle left first: `AutoRestoreCoordinator` and
`EncryptedBackupCoordinator` in `ui/backup/` each own their state and their
failure branches, and the ViewModel keeps the folder bookkeeping and the manual
run.

`Dispatchers.IO` left the UI as required, but by moving rather than deleting:
`signatureSettingsState` no longer wraps itself in `flowOn(Dispatchers.IO)`;
`LoadSavedSignatureBitmapUseCase` takes `CoroutineDispatchers` and switches for
the decode, because the caller does not pick where file access runs. That also
removed a test hack — the signature assertions had to wait on real time,
since the test scheduler could not drain a flow pinned to `Dispatchers.IO`.

Events split with the ViewModels: `BackupSettingsEvent` carries the picker
request, `SignatureSettingsEvent` carries only a failed import, and the
signature route loses the dead `OpenBackupFolderPicker -> Unit` branch it used
to have to write.

Two dead members were dropped rather than moved: `loadAutoRestorePreview` had no
caller, and `analyticsEnabled` / `setAnalyticsEnabled` were never read by any
Settings surface. The repository flow and setter are untouched, so no analytics
semantics change — only the unused ViewModel accessors are gone.

**11-2 — platform effects.** `SettingsPlatformHost` is the contract: whether a
device credential exists, launching the system confirmation and reporting its
outcome, the two external destinations and the activity re-creation, all as
lambdas `:app` captures in composition (`rememberSettingsPlatformHost`). The
decisions did not move: `AppLockTogglePolicy` still says what a toggle means and
what a result code means, and the shell persists nothing. The trusted-external
report folded into the two destination lambdas that were its only callers, so
`onTrustedExternalActivityStarted` left the feature's route signature.

Three platform baselines are resolved. `SignatureSettingsScreen.kt` keeps its
entry with a corrected reason: its leak is the scanner contract taking an
Activity and the photo picker returning a raw `Uri`, not an Android settings
destination, and it should move together with the post-scan scanner seam.

**11-3 — screen split, partial.** The four routes moved to `SettingsRoutes.kt`,
which resolves snackbar text with `stringResource` in composition, so an event
crosses the boundary as a resource id and no route needs an Android context.
`SettingsScreen.kt` is 666 → 303 lines, the screen composable is 297 → under
the limit, and its 25 parameters became four through
`SettingsScreenBinding`'s five grouped objects; its six sections live in
`content/SettingsSections.kt` and its four overlays in one
`SettingsScreenOverlays`. The screenshot toggle consulted its policy twice, in
the switch and in the row; it is now consulted once. `SettingsRoute`'s
`onNavigateBack` was dead — the root list is a top-level destination with no
back affordance — and is dropped along with its `:app` argument.

**11-3, second half.** `BackupSettingsScreen.kt` is 886 → 205 lines and its
twenty-three parameters became three, through `BackupSettingsBinding`'s four
grouped objects. Its two sections live in `content/BackupSections.kt` over the
shared blocks in `content/BackupSectionComponents.kt`, its subtitles in
`content/BackupSettingsCopy.kt`, and its two overlays in `components/`. The SAF
folder picker — the launcher plus the pending-intent bookkeeping both entry
points needed — is `rememberBackupFolderPicker`. Sixteen imports left with the
code that had already moved out in the first half.

The screen restated the folder condition that `BackupFolderSelectionPolicy`
already owns (`treeUri != null && access == AVAILABLE`); the restore entry now
asks the policy instead, so the rule sits in one place.

`GroupedSettingsRow` went from eleven parameters to seven: `danger` had no caller
and is gone, and the four trailing-edge parameters became one `GroupedRowTrailing`
— they are alternatives for the same slot, and whether the row itself stays
clickable depends on `atEnd`. Its layout decisions moved into a pure
`groupedRowLayoutFor`, and the leading icon and the label column into their own
composables, which takes the function from 184 lines to under the limit.

**Follow-up, approved and landed.** `BackupSettingsViewModel.refreshBackupFolderAccess`
was unreachable: the screen took `onRefreshBackupFolderAccess` as a parameter and
never called it. `AVAILABLE` is written only by `saveBackupFolder`, so a folder
that had been marked lost stayed lost until it was picked again, even once the
grant worked; the check was the only path back. `BackupSettingsRoute` now calls
it on `ON_RESUME`, matching the documents route's existing lifecycle observer.

Both decisions the method makes moved to `BackupFolderSelectionPolicy`, which
already owned every other folder decision: `refreshTarget` says what a resume has
to re-check, and `accessStateFor` maps the answer onto the stored state. They are
asserted on plain data — a token and a boolean — with no Mockito and no
`Uri.parse`. The ViewModel keeps only the carry across the Android boundary in
between, and its own test covers the guard.

The first attempt tried to keep the mapping inline and reach it through the
repository contract instead. That failed twice, and both failures are worth
remembering: reading the token calls `Uri.parse`, whose exception is raised
inside `viewModelScope` and never surfaced — the test failed as a bare Mockito
"wanted but not invoked" — and taking `PersistedSafPermissionToken` as a contract
parameter is untestable in its own right, because Mockito cannot match a value
class. Extracting the decision was the fix; changing the contract was not.

**Not run:** device QA. App Lock in particular needs the three-state pass from
`SETTINGS_IA_PLAN.md` slice 6 — enabled, disabled, and no device credential,
including the return-from-credential-dialog case — because this slice moved
where that dialog is created and where its result is read, even though it did not
move the rule that interprets it.

## Slice 12A — Documents

The documents list is the largest unsplit UI in the app and carries eleven size
baseline entries. It is split in three parts, in this order, because they touch
different files and each one is independently verifiable.

**12A-1 — the screen.** `DocumentsScreen.kt` hosts every documents surface: home
dashboard, home search, favorites, folder hub, plain list, four overlays, three
top bars and two dialogs. The screen keeps its route-facing API and gains an
internal seam: local UI state in one state holder, the mutually exclusive
surface flags in one pure function, and each surface in its own file. The flags
decide top bar, content and back behaviour together, so they belong in one
tested place rather than being re-derived per branch.

Parameter counts are the reason the branches could not be extracted before.
Grouped bindings — filters, callbacks, layout, import action, inline search —
replace the long argument lists, so the extracted surfaces are within the
8-parameter limit instead of inheriting a baseline entry each.

**12A-2 — the home components.** `HomeDocumentRow`, `HomeEmptyState` and
`HomeDashboardContent` are over the limits and are split against their own
sections. Row and empty-state carry presentation only; no state moves.

**12A-3 — the route.** `DocumentsRoute` and the remaining parameter baselines of
`DocumentsScreen`, `DocumentsList`, `DocumentsTopBar` and `DocumentsHeaderToolbar`
are closed together, because the route's argument list is what forces the
screen's. This is the part that needs 12A-1 to have landed first.

**Outcome (12A-1 landed).** `DocumentsScreen.kt` is 1279 → 278 lines. The screen
composable is 662 → under the 120-line limit, so three baseline entries are
resolved and removed: the file, the composable, and the parameter entries of
`FavoritesRootContent` and `HomeSearchResultsContent`, which now take grouped
bindings. `DocumentsScreen`'s own 20 parameters stay on the baseline — they are
the route's argument list and belong to 12A-3.

New seams: `DocumentsScreenModes` (pure, tested), `DocumentsScreenState` (local
UI state, folder sort/filter, move request), `DocumentsScreenBinding` (grouped
route input), plus `content/` for the five surfaces and `components/` for the
root top bars, the inline search rows and the status overlays.

Two behaviours are pinned by name rather than by accident. The home empty state
keeps document and folder taps inert — now an explicit
`documentInteractionsEnabled = false` instead of five no-op lambdas. And
`hasActiveViewFilter` is now derived in one place including `categoryFilter`;
the favorites and home-search surfaces previously omitted it, which is
unreachable at a top-level root where both are already null.

**Outcome (12A-2 landed).** The eight remaining home baseline entries are
resolved and removed, so `list/home` carries none.

`HomeDashboardContent` went from 25 parameters to four. Seven of the twenty-five
were dead — `folders`, `onSettingsClick`, `onUnfiledClick`, `onFolderClick`,
`onFolderOptionsClick`, `onCreateFolder` and `onQuickFilterSelected` were
threaded through the route and never read, so `HomeRootContent` was wrapping
callbacks nothing invoked. `HomeRootData.folders` is dropped with them. The rest
are grouped as `HomeDashboardData` / `HomeDashboardCallbacks` /
`HomeDashboardLayout`, and its three mutually exclusive branches became
`HomeEmptyDashboard`, `HomeSingleDocumentDashboard` and
`HomePopulatedDashboard` in `HomeDashboardSurfaces.kt`. `recentDocuments(limit)`
derives the preview slice in one pure, tested place.

The card family moved to `home/card/`: `HomeDocumentCard` and `HomeDocumentRow`
now take `DocumentCardMetrics` / `DocumentCardSelection` /
`DocumentCardCallbacks` (12 and 11 parameters → 6 and 5), with the thumbnail and
its badges, the metadata row and the overflow menu in their own files. The
thumbnail clamp and the outer-height rhythm became properties of
`DocumentCardMetrics`, so the sizing contract is stated once. `RecentDocumentsSection`
went from 19 parameters to five by reusing the same objects, and drops the
document id from `onDocumentMenuExpandedChange`, which every caller discarded.

The empty state's illustration moved to `home/hero/`: `SmartSnapHero` keeps the
animation and the badge, while `SmartSnapScene` holds the staged progress values
and the `DrawScope` drawing as pure code — the staging is now tested without
rendering a canvas. `HomeEmptyState.kt` is 612 → 163 lines.

Two identical branches were collapsed rather than preserved: the overflow menu
chose `BeamIcons.Favorite` in both arms of an `if`, and the row wrapped its
single `Row` in a `fillMaxWidth` `Column` that measured the same either way.

**Outcome (12A-3 landed).** The six remaining documents baseline entries are
resolved and removed: `DocumentsRoute.kt` as a file, `DocumentsRoute` and
`DocumentsScreen` as composables, and the parameter entries of `DocumentsList`,
`DocumentsTopBar` and `DocumentsHeaderToolbar`. Only `MoveToFolderDialog`
(composable length) is left in `ui/list`.

`DocumentsRoute` went from 22 parameters and 435 lines to four parameters and 65,
in a 500 → 86 line file. The shell now passes three objects instead of an
argument list: `DocumentsRouteEntry` (which surface, which filter, which tab
reselection), `DocumentsRouteChrome` (the snackbar host, the shell-owned scan and
import affordances, and the reports the shell needs back) and
`DocumentsRouteNavigation` (every destination). They are the only new names in
`:app`'s route entry-point allowlist. `onNavigateToPostScanReview` was dead —
threaded through all four call sites and never read — and is dropped.

The route body split into named seams: `rememberDocumentsRouteViewState` collects
the ViewModel flows, `DocumentsRouteState` holds the pending confirmations and the
two one-shot version counters, `DocumentsRouteEffects` holds the lifecycle,
selection-chrome and entry effects, `DocumentsRouteEventEffect` announces events,
`DocumentsRouteDialogs` renders the four confirmations, and
`documentsScreenBindingOf` assembles the screen's binding.

`DocumentsScreen` is internal and takes six parameters instead of twenty, because
the binding it used to assemble from those parameters is now built by the route.
The one thing it still adds is its own: a single-document move request is recorded
before the action reaches the route, stated once in `interceptingSingleMove`.

Two duplications were closed rather than moved. The overflow menu existed twice,
in the list top bar and in the header toolbar, with identical rows and identical
dismiss-then-act ordering; both now render `DocumentsOverflowMenu` from one
`DocumentsListActions`. And the share path built a chooser, caught two exception
types with identical arms and showed the same failure message in two places; both
single and bulk share now go through `DocumentsRouteShare`.

`DocumentsRoutePlatform` is new and deliberate: the announcer needs strings and
the chooser outside composition, and the platform gate forbids a feature source
owning `Context`. The capabilities are captured in composition as four lambdas, so
the announcer is Android-free.

## Slice 12B — Paywall

**Protected:** billing and Pro gates. Presentation split only; no entitlement
decision moves.

**Outcome (12B landed).** The Paywall route and `PaywallViewModel` retain the
existing `ProAccessManager` request, analytics events, Pro-unlock exit and all
navigation callbacks. Its 600-line UI file is now a small route/screen host plus
cohesive header, benefits, plan-comparison, bottom-bar and content-model files;
all composables remain under the size and parameter gates. The size-gate baseline
entry is removed. `PaywallContentTest` pins the capacity-upgrade promise and the
unknown-source fallback, while the color guard now scans the complete extracted
Paywall UI tree rather than only the former monolithic file.

## Slice 12C — Welcome

Split separately, not as one "remaining UI" bucket. A single catch-all slice
here is what would keep 1B permanently blocked. Each extract has one
responsibility, a test that runs without Android, and an API named after its use
case.

**Outcome (12C landed).** Both welcome baseline entries are resolved and removed:
`WelcomeValueScreen.kt` as a file and `WelcomeValueScreen` as a composable. The
file went from 563 to 130 lines and the composable from 123 to 57.

The Free/Pro comparison was the only part of that file that was not
presentation, so it left first: `welcome/WelcomeValueCatalog.kt` owns
`welcomeFeatureSections()` with `WelcomeFeatureSection` / `WelcomeFeatureRow`,
and `WelcomeValueCatalogTest` asserts the promise those rows make — the saved
document count is the *only* row unavailable on Free, every row is available on
Pro, and it is also the only row that overrides the short plan labels. That test
needs no Android because the catalog holds resource ids, not strings.

The presentation split by what each part says, not by size:
`WelcomeHero`, `WelcomeTrustChips` and `WelcomePrivacyPanel` in
`welcome/WelcomeValueHeader.kt`, `WelcomeFeatureSectionCard` in
`welcome/WelcomeFeatureTable.kt`, `WelcomePlanStatusPanel` in
`welcome/WelcomePlanStatus.kt`, and `WelcomeContinueBar` in
`welcome/WelcomeContinueBar.kt`. The bar took the `isContinuing` guard with it,
because the once-only rule belongs to the action, not to the screen that hosts
it. `WelcomeValueScreen` is `internal`; `WelcomeValueRoute` and
`WelcomeValueMode` remain the public surface `:app` navigates to.

The hero takes a `titleRes` rather than the mode, so the first-run/Settings
difference is resolved once, next to the CTA label and the top padding that read
the same flag. `FeatureRow`'s `isLast` parameter was dead — every call computed
`index == section.rows.lastIndex` and the body never read it — and is dropped,
along with the `forEachIndexed` that existed only to compute it.

## Slice 12D — Recognized-text viewer

The last UI split outside a protected feature. `OcrTextViewerDialog.kt` carried
four parameter baselines, all of them the same shape: one viewer passing the
same fifteen arguments down two levels.

**Outcome (12D landed).** All four entries are resolved and removed, and the
file is `OcrTextViewer.kt` — named after what it still contains.

Two of the four were not refactors at all. `OcrTextViewerDialog`, the public
full-screen dialog, had no caller anywhere in the app and is deleted;
`DocumentTextPanel` had no caller outside its own file and is now private. That
leaves `OcrTextViewerSheetContent` as the single entry point, which is what both
real hosts — the Detail OCR dock and the post-scan overlay — already used.

Four of its parameters were dead: `smartSummary`, `suggestedName`, `folderName`
and `privacyNote` were declared, never read and never forwarded. Removing them
took the dead plumbing with it — `PostScanPreviewOverlays` loses two parameters
(13 → 11) and `PostScanReviewScreen` loses the two locals that existed only to
compute them.

The remaining parameters split by what they say, not by count:
`OcrTextViewerContent` is what is shown (title, text, OCR status, layout JSON),
`OcrTextViewerActions` is what can be done with it — including the `canShare` /
`canRetryOcr` flags, because those describe which callbacks the host will serve
and belong next to them — and `OcrTextViewerChrome` is how the host wants the
viewer to sit inside it (labels, the "more" menu, navigation-bar inset, nested
scroll). `ocrTextViewerChrome` keeps the three default labels in one
place instead of repeating `stringResource` defaults across three signatures.

`OcrTextViewerSheetContent` is 4 parameters, `DocumentTextPanel` 4 and
`DocumentTextActionToolbar` 6.

**Finding, not fixed here.** `R.string.smart_name_privacy_note` is now rendered
nowhere. It was only ever passed into the dead `privacyNote` parameter, so the
note explaining that a suggested name was kept private has never reached the
user. The privacy *behaviour* is unaffected — `namePrivacyState` still feeds
`postScanSmartSuggestion` — but whether the note should be surfaced is a UX
decision, so the string stays and the question is recorded below.

---

## Slice 12E — Core UI premium primitives

The last three parameter baselines outside a protected feature, all in
`core/ui/components`: `PremiumRow` and `SearchIconButton` in
`BeamPremiumSurfaces.kt`, and `BeamSearchBar` in its own file.

**Outcome (12E landed).** All three entries are resolved and removed, and none
of them was refactored. Grepping the call sites first showed that all three are
dead: `PremiumRow` appeared only in the four preview rows of its own file,
`SearchIconButton` and `BeamSearchBar` nowhere at all. They are shared
design-system API with no consumer, so a parameter object would have been
structure built around code that should be deleted.

`BeamSearchBar.kt` is deleted whole. It was also never a working search field —
it rendered a `Text`, and its `onQueryChange` parameter was never called. The
live search entry points are `TopLevelInlineSearchRow`, `DocumentsTopBar` /
`DocumentsRootTopBars`, `HomeTopBar` and `FolderHubHeaders`, which build their
own affordance from `BeamIcons.Search` and `BeamUi` tokens.

`PremiumContentCard` stays: it is the surface behind `HomeDocumentCard` and is
already inside the 8-parameter limit. The `BeamUi.searchIconButtonVisualSize`
and `BeamUi.inputHeight` tokens stay too — `FolderHubHeaders`,
`FolderPickerSheet` and `SettingsSharedComponents` still use them.

Both files are named after what remains, so no rename was needed. The size-gate
baseline goes 68 → 65, and every remaining entry now sits in a protected
feature or in the navigation shell.

---

## Slice 13A — Folder hub

The folder hub carries nine of the twenty-nine `:feature:document` baseline
entries: `FolderHubContent` on both gates, `FolderHubRow` on three parameter
entries plus its row content, and the create-folder sheet, the selection bar and
the swipe-reveal row on the line limit. The block is presentation only — no
folder rule, no learning signal and no destructive decision moves.

**Outcome (13A landed).** All nine entries are resolved and removed.

`FolderHubContent` went from twenty-four parameters to four: `FolderHubData`,
`FolderHubSearchInput`, `FolderHubFilterInput` and `FolderHubActions`. Its
derivation — the mapper call, the shortcut rows, the filtered and sorted folder
items, the utility-header and filter-action rules — moved into
`rememberFolderHubContentState`, and its interaction state into
`FolderHubInteractionState`, which holds the `MutableState` references rather
than their values so every field keeps the `remember` key it had inside the
composable. The list body is now `folderHubSections`, a `LazyListScope`
extension that keeps the section order `folderRootListIndexForFolder` counts on.
The hub also became `internal`: its only caller is `FoldersRootContent`, and the
parameter objects carry module-internal types.

`FolderHubRow` takes `FolderHubRowState` and `FolderHubRowActions`; its row
content splits into labels and the trailing action slot, where the selection tick
and the options button trade places. The swipe-reveal arithmetic — open
threshold, drag clamping, settled offset and content alpha — is now pure
functions in `FolderSwipeReveal.kt` with a test: the 60 % threshold is what
decides whether a half-finished swipe arms the destructive options surface, and
it used to live inside a gesture callback where nothing could reach it.

The size-gate baseline goes 44 → 35.

---

## Slice 13B — Document detail

Fourteen baseline entries across the detail route, the screen, the action rail,
the preview panel, the overflow sheet, the smart-edit sheet, the reminder sheet
and the overlay host. The block touches Smart Organization, reminders, the
destructive flow and the signing entry, so the rule was: move the wiring, never
the decision.

**Outcome (13B landed).** All fourteen entries are resolved and removed.

`DocumentDetailRoute` went from seventeen parameters to three objects
(`DocumentDetailRouteArgs`, `DocumentDetailRouteNavigation`,
`DocumentDetailRouteCallbacks`) plus its two view models. Its body gave up the
pieces that were never route logic: the workspace open guard, the two lifecycle
observers, the event collector (`DocumentDetailRouteEvents.kt`) and the opening
shell (`DocumentDetailOpeningShell.kt`). The comment that explains why resume
must not re-open the workspace moved with the guard it protects.

`DocumentDetailScreen` went from thirty parameters to four objects and the
snackbar host: `DocumentDetailScreenState`, `DocumentDetailViewerCallbacks`,
`DocumentDetailTelemetryCallbacks` and `DocumentDetailScreenActions`. The screen
file now holds the screen and nothing else; the top bar, the body branch, the
scaffold content, the retained OCR text, the signing entry and the screen effects
live in `DocumentDetailScreenParts.kt`.

`DocumentDetailSuccessContent` went from twenty-one parameters to four
(`DocumentDetailContentState`, `...Holders`, `...Callbacks`, `...Actions`) and
split into the signing session, the preview area, the bottom slot and the
signature source sheet. The signing affordances stay a `BoxScope` extension:
the jump-to-last-page hint is anchored to the viewport, and pulling it out of the
box would have dropped its alignment silently.

`DocumentDetailOverlays` split into four hosts — overflow, organize, reminder and
delete, edit — in the order they were emitted, so overlay z-order is unchanged.
The reminder sheet keeps resolving `notificationsEnabled` at save time: the saved
reminder has to record whether it can actually notify, because the host's
confirmation message depends on that answer.

The rail actions became `DetailRailActionSpec`, which also removed the duplicated
label-measuring block in `DetailOpeningContent` — the opening placeholder now
shares `detailRailActionLabels` and `rememberDetailRailLabelWidths` with the live
rail, so the two can no longer drift apart.

The size-gate baseline goes 35 → 21.

---

## Slice 14A — Document detail ViewModel

The last four `:feature:document` baseline entries are the two ViewModels, each on both the
file-length and the constructor gate. 14A takes the detail one, 14B the list one; they
are separate because they share nothing but the module.

`DocumentDetailViewModel` was 868 lines and 15 injected dependencies — the two 6A/6B
splits shrank it as far as returning results and mapping them in the ViewModel allows.
The remaining bulk *was* that mapping, so this slice moves it out.

**Protected:** Smart Organization, folder learning, reminder scheduling, the post-scan
save and the destructive flow. Every rule stays where 6A/6B put it — in the `*Commands`
objects. What moves is the mapping from a command result to what the user is told.

**Outcome (14A landed).** Both entries are resolved and removed. The ViewModel is 319
lines and eight dependencies, and now holds only screen state, the event channel and
which action runs when.

The decision this slice had to make is where user-facing mapping lives. 6A deliberately
kept string resources, analytics and every `logNonFatal` code in the ViewModel, with the
collaborators returning result types. That is what the file could not shed. The mapping
now sits with the action it belongs to, and the ordering that used to be implicit in one
method body is explicit instead: `DocumentDetailEventEmitter` is passed to each action, so
an action that emits several events still emits them in its own order. Three orderings
depend on it and are stated where they happen — the post-scan save navigates *before* it
records learning, the A4 copy announces its outcome *after* the progress flag clears, and
a discard emits its event before the cleanup coroutine starts.

New collaborators, all in `documents/ui/detail`:

- `DocumentDetailStreams` — the read side. `observeDocument` emits a document twice: plain,
  then enriched. The enrichment used to be a manually cancelled second job guarded by an id
  comparison; it is now `transformLatest`, so a newer document structurally cancels a stale
  enrichment instead of racing it and being rejected afterwards.
- `DocumentDetailDocumentActions` — favorite, rename, document type, OCR retry, A4 copy and
  deletion, including the orphan delete whose id comes from the flow id.
- `DocumentDetailSmartActions`, `DocumentDetailFolderActions`,
  `DocumentDetailReminderActions` — one per protected area, each owning the `emitOutcome`
  mapping that used to be a private extension on the ViewModel.
- `DocumentDetailPostScanActions` — the save input, the outcome, the learning that follows a
  successful save, and the discard cleanup.
- `PreSaveHeaderRecognitionCoordinator` — the staged/final seed state machine, its job and
  its staged-session memory, which were six ViewModel fields.
- `DocumentDetailTelemetry` — analytics and non-fatal reporting, and the owner of the
  per-workspace `DocumentWorkspaceTelemetry` the route reaches through the ViewModel.

Two things were collapsed rather than carried over: `DeleteClick` and `DeleteOrphanClick`
had separate branches calling the same method, and the pre-save seed is now applied only
when a document *arrives*, not on every emission — it used to be re-entered on the
enrichment emission too and returned early on a status comparison.

`DocumentDetailViewModelTest` is the 1:1 evidence: all 32 tests pass unchanged, only the
factory that builds the ViewModel was rewired to construct the new collaborators from the
same fakes.

The size-gate baseline goes 21 → 19.

## Slice 14B — Documents ViewModel

`DocumentsViewModel` is 1023 lines and 13 dependencies, on both gates. Unlike 14A it is
not mostly action mapping: roughly a quarter of the file is two large `combine` blocks
— the full library `uiState` and the home dashboard `homeUiState` — each with its own
mapper, filter chain and timing log. The rest is document and folder actions, startup
maintenance and telemetry.

Rafael split the slice in two so the protected areas move on their own step.

**14B part 1 — streams (landed).** The read side moves to `DocumentsListStreams`, an
injected collaborator with `library(...)` and `home(...)`. Both keep their pipeline byte
for byte: the `debounce(300)` on the query, the `flow { emitAll(combine(...)) }` wrapper
that stops a filter change from re-subscribing Room, `flowOn(dispatchers.default)`, the
`catch` that maps a failure to `DocumentsUiState.Error`, and the two different `stateIn`
initial values. `logUiStateTiming` moves with them, since both pipelines are its only
callers.

The one seam is the thumbnail resolver. The pipelines used to call
`thumbnailResolver.updateCurrentThumbnailRefs` inside their own `onEach`; the resolver
stays with the ViewModel, which passes the call in as `onEmission(documents,
isCompleteLibrary)`. `DocumentsListStreamInputs` carries the eight ViewModel-owned flows
the library pipeline reads, so the entry point stays inside the parameter budget.

`remindersRepository`, `stringResourceProvider` and `dispatchers` left the ViewModel
constructor with the pipelines; `listStreams` replaced them. 1023 → 725 lines, 13 → 11
dependencies. **No baseline entry is resolved yet** — both gates are still exceeded, and
the entries stay until part 2. `DocumentsViewModelThumbnailTest` passes unchanged; only
its factory was rewired.

**14B part 2 — actions (landed).** The write side splits by responsibility into four
injected collaborators: `DocumentsDocumentActions` (sign, favorite, share, the two-step
delete, reminder deletion), `DocumentsFolderActions` (move, folder CRUD, the folder
analytics and the rejection-to-message mapping), `DocumentsStartupMaintenance` (the
delayed draft cleanup and thumbnail-repair enqueue) and `DocumentsListTelemetry` (route
timing). `DocumentsEvent` moves to its own file.

Ordering is behaviour, so each of them receives the emitter as a call parameter rather
than returning its events, the same way 14A does it. Three orderings are now stated where
they happen: a move announces itself and only then clears the selection, a folder delete
leaves a filter pointing at the folder before the deletion is announced, and a document
delete leaves the selection before its count is announced. The emitter wraps a
`MutableSharedFlow(extraBufferCapacity = 10)` rather than a channel, because
`DocumentsRouteEvents` subscribes to it as a flow.

One thing the split made explicit rather than carried over: the selection is read when
the action is dispatched, not when its coroutine starts (`withSelection`), which is what
the old code did by reading `_selectedDocumentIds.value` before `launch`.

Protected behaviour is unchanged. The learning asymmetry stays in `FolderCommands` — a
list move records preference only — and the cleanup still removes nothing but drafts
that were never saved and have been abandoned for 24 h.

The ViewModel keeps screen state, the event channel and which action runs when: 725 →
310 lines, 11 → 8 dependencies. **Both baseline entries resolve. Baseline 19 → 17.**
`DocumentsViewModelThumbnailTest` passes unchanged; only its factory was rewired.

---

# Part 5 — Closing the baseline

## Slice 1B — Zero tolerance

Remove every baseline entry. Enable zero tolerance for size overruns, platform
leaks in `feature/*`, and `:app` importing feature implementations.

The allowlist is a different thing from the baseline and survives. The bar is
**no unjustified entries and no new entry without owner, reason and review
date** — not an empty list. Named route hosts for SAF, share and system settings
are a correct architectural boundary, deliberately owned by `:app`; they are
permanent entries, not debt waiting to be paid off. Conflating the two would
either force a fake refactor or push the boundary somewhere worse.

A review date is a prompt to re-justify, not an expiry that auto-fails the
build.

The baseline is drained in groups, one module family at a time, before the
gate is switched to zero tolerance.

**Group C — `:feature:document` (landed).** The two composable-length entries
the documents slices left behind are resolved, so `:feature:document` carries
no baseline entry at all (17 → 15).

`DocumentOcrPanel` (200 lines) moved out of `DocumentViewer.kt` into its own
file together with the panel's pure logic, and split into three parts that
state what each one owns: `DocumentOcrPanel` computes the anchors,
`OcrPanelStateEffects` holds the four effects that are the only writers of the
panel position while a drag, a fling or a predictive back is running, and
`OcrPanelSheetLayer` renders the moving sheet. The semantics actions and the
two modifiers became plain functions, and the expansion-progress formula became
`ocrPanelExpansionProgress`, testable next to the anchor maths.

The one thing that is not a move: the sheet layer returns early when the sheet
is not mounted instead of computing modifiers it would not use. The panel is
rendered by `DocumentViewer.kt`, which is 607 → 279 lines.

`MoveToFolderDialog` (147 lines) split against its own structure:
`MoveToFolderSheetContent`, one `MoveTargetRow` for the “no folder” entry and
every folder row (they were duplicated), and `CreateFolderDialog`, which now
states the trim-and-confirm rule once instead of in the enabled flag and the
click handler separately. The name-length guard stays with the state that
holds the name.

---

# Sequencing

| Slice | Risk | Protected | Depends on |
|---|---|---|---|
| 1A Gate repair | none | — | — |
| 2 FolderCommands | medium | Smart Org | — |
| 3 Chrome / Folder Hub seam | low | — | — |
| 4A Contracts | low | — | 1A |
| 4B DB migration | **high** | **data model** — landed 2026-08-17 | 4A |
| 4C Call sites | medium | — | 4B |
| 4D Backup compatibility | **high** | **backup/restore** | 4C |
| 4E `ArtifactMaterializer` | medium | data model | 4D |
| 4F Legacy removal | medium | **data model** — landed 2026-08-22 | escrow bridge retained until its release exit condition (*superseded: removed by D3, schema 34*) |
| 5 Scan staging | high | **scan/save** | 4C |
| 6A Detail, non-artifact | medium | Smart Org, reminders | 2 |
| 6B Detail, artifact | medium | — | 4C, 6A |
| 7 OCR | medium | — | 4C |
| 8 Viewer | medium | **App Lock** | 4C |
| 9A Post-scan screen | high | **scan/save** | 5 |
| 9B/9C Post-scan rest | high | **scan/save** | 9A |
| 10 Signatures | medium | **signatures** | 4C |
| 11 Settings | low | — | landed 2026-08-18 |
| 12A/B/C UI splits | low | billing (12B) | 3 |
| 12D Text viewer | low | — | 3 |
| 12E Core UI primitives | low | — | 3 |
| 13A Folder hub | low | folders (presentation only) | 3 |
| 13B Document detail | medium | **Smart Org, reminders, destructive, signing** | 13A |
| 14A Detail ViewModel | medium | **Smart Org, reminders, post-scan save, destructive** | 6A, 6B |
| 14B Documents ViewModel | medium | **scan/save cleanup, folder learning, destructive** | 2, 12A; landed (parts 1 and 2) |
| 1B Baseline closure | low | — — landed 2026-08-22 | all closure evidence recorded |

Cheap set, no protected behaviour: **1A, 3, 4A, 12A, 12C**. Start here.

Slice 11 joined that set on 2026-08-18, when `SETTINGS_IA_PLAN.md` closed. It
was held out until then because two concurrent rewrites of the same feature
would have collided on one branch, not because of its own risk.

`4D` and `9` are the two slices that should never be worked on alongside
anything else.

---

# Definition of Done

Per slice:

- characterisation tests pass
- `:app:compileDebugKotlin`
- `git diff --check`
- no new imports breaking the allowlist
- smoke test of the specific flow
- migration decision recorded in the owning source of truth

**Baseline rule.** The baseline shrinks in every slice, with one exception: a
slice that introduces a new gate may grow it, and every new entry must carry an
owner, a reason and a removal plan. Slice 1A is that exception; nothing else
qualifies.

For 4B–4F, 5, 8, 9 and 10: a separate contract commit, a separate call-site
migration with an equivalence test, and a separate commit removing legacy code.
Rollback uses dual-read or a compatibility adapter and never logs paths, URIs,
titles or OCR text.

---

# Critical tests

**Migration and registry**

- Upgrade from DB 23; restart mid-migration; idempotent re-run.
- Materialisation interrupted mid-pass; a database holding both materialised and
  `MIGRATION_PENDING` rows resolves every artifact correctly under dual-read.
- `MIGRATION_PENDING` resolves through `ownerType + ownerId` without any path
  crossing the contract boundary.
- `MISSING`, `MISSING → AVAILABLE`, `EXPIRED`, `DELETED`, retention pruning.
- Rollback to dual-read with a post-migration database.
- Backup round trip in both directions across the migration boundary; restore
  does not resurrect `DELETED`.

**Flows**

- Scan/import, A4, post-scan save/discard/retry, folder move/delete, OCR,
  viewer after rotation and in multi-window, signing, backup/restore, App Lock.
- ENOSPC during the staging → save transfer.
- Process death mid-transfer in post-scan: can a staged ref still expire?

**Non-functional**

- A dispatcher assertion or StrictMode check for every new storage path.
  AGENTS.md requires the executing dispatcher to be stated for each new file,
  database or full-list path; state it in the slice report and assert it in a
  test where practical.
- Cleanup worker interaction with App Lock and with a backup in progress.

**Localisation and layout**

- PL/DE, 1.0×/2.0× font scale, light/dark, insets, touch targets, back
  navigation.

---

# Verification commands

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"; $env:ANDROID_SDK_ROOT=$env:ANDROID_HOME
```

- Gate: `.\gradlew.bat :app:testDebugUnitTest --tests "com.rafaelpaula.beamdocs.architecture.*" --console=plain`
- Storage: `.\gradlew.bat :core:storage:test :data:documents:test --console=plain`
- Backup: `.\gradlew.bat :data:backup:test --console=plain`
- Features: `.\gradlew.bat :feature:document:test :feature:scan:test :feature:signatures:test --console=plain`
- Full: `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest --console=plain`
- Every slice: `git diff --check` plus a scoped diff review before reporting.

---

# Open decisions for Rafael

1. Scope approval for the protected slices. **4B landed (2026-08-17)** under its
   own approval, along with the direction through to 4F; 2, 4D, 4E, 5, 8, 9, 10
   and 12B landed the same way, each on an approval given when it started. **4F
   landed 2026-08-22** after its migration-safe escrow bridge and closure
   evidence; its bridge-removal exit condition remains a future release gate.
   *Superseded: closed by maintainability plan D3 (schema 34), recorded in D5.*
6. `document_ocr_derived_caches` was left out of the 4B locator list (see that
   slice). Either 4F confirms a derived cache is regenerable rather than
   migratable, or the three columns get refs before legacy removal.

   **Finding (2026-08-18), decision still open.** The three columns hold the
   same shape as the `document_ocr_artifacts` ones — `saveTextArtifact` always
   writes an encrypted file and returns its absolute path, so a row written by
   the current code holds a path, never inline JSON. But nothing reads them
   back: `getOcrDerivedCacheByDocumentId` has exactly two call sites, the OCR
   write (to delete the superseded artifacts) and the document delete, and no
   domain model, DAO query or UI surfaces `entitiesJson`, `segmentsJson` or
   `smartSummaryJson`. `smartSummaryJson` is additionally always written `null`
   by `OcrDerivedEntityCacheBuilder`. The cache is therefore write-only today,
   which makes "regenerable" the correct reading — but it also means minting
   refs would buy nothing, and the real question 4F must answer is whether the
   table earns its disk at all. Whichever way it goes, 4F still owes the files
   a cleanup path: the rows point at `SecureTextArtifacts/*.bdtxt` that the
   registry does not know about, so dropping the legacy read without deleting
   through those columns first orphans them.

   **Decided 2026-08-18 — regenerable, no refs.** 4F does not extend 4B's
   locator list. A cache that nothing reads cannot be made stale by a missing
   ref, and minting refs for it would grow the registry with rows that exist
   only to be deleted later. Two obligations follow, and they are 4F work:

   - 4F keeps `deleteStoredOcrDerivedCacheRefs` alive — or replaces it with a
     one-off sweep — until the columns are gone, so the encrypted files are
     deleted through the only values that can still locate them.
   - `smartSummaryJson` is written `null` by every producer. 4F drops the
     column rather than carrying it through a migration.

   **Separate follow-up, not a 4F blocker.** The table is write-only in its
   entirety: whether `document_ocr_derived_caches` should exist at all is a
   Smart Organization product question, not a storage-migration one. It gets its
   own decision, and 4F may ship with the table still present.
3. ~~ADR-2: on restore, re-verify an existing `MISSING` ref, or mint a new one?~~
   **Closed 2026-08-20 with S0-c4** — mint new on restore, re-verify everywhere
   else. Written into ADR-2 above and pinned by
   `RunAutoRestoreUseCaseTest`.
5. **The SAF token/URI boundary in `:feature:settings`.** Four feature-side call
   sites resolve a stored token with `asOperationalUri()`, so every path through
   them is unreachable from a JVM test. Slice 11 pushed the decisions out of
   those paths, which is as far as it goes without touching a contract; moving
   the resolution itself into `:data:backup` needs a way to express a value-class
   parameter that Mockito can match, and belongs with the artifact-contract work.
7. **`smart_name_privacy_note` is never shown.** Slice 12D found the string
   reaching only a dead parameter of the recognized-text viewer, so the note
   telling the user a suggested name was kept private has never rendered. The
   gating behaviour is unaffected. Either post-scan surfaces the note where
   the privacy state is decided, or the string goes — a localization key, so
   removal needs Rafael's call either way.
4. ~~Slice 11 versus `SETTINGS_IA_PLAN.md`~~ — **closed 2026-08-18.** The IA
   work landed first, as sequenced. Slice 11 is unblocked.
