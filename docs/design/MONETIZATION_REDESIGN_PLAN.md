# Monetization Redesign Plan — Feature Gates + Micro-Trial

**Status:** proposed, not implemented
**Decision owner:** Rafael
**Supersedes:** the free document-capacity model (`FREE_DOCUMENT_CAPACITY = 60`)

## 1. Decision

Replace the free *document capacity* cap with *feature gates*, and attach a
per-feature micro-trial ("event gating") instead of a time-based trial.

| Tier | Contents |
| --- | --- |
| Free | Unlimited scanning, import, multi-page PDF, A4 copies, folders, name/date search, sort, share/export, App Lock |
| Pro | PDF signing, OCR + full-text search, Smart Organization, backup/restore, due dates & reminders |
| Micro-trial | First 3 signed copies and first 5 OCR-processed documents are free, then the gate closes |

Rationale: the current model sells the removal of a number rather than a
capability, and the paywall only fires after the user has already done the work.
Pro now maps to a single legible promise — everything that makes a document
*serious*: legally usable, findable, recoverable.

## 2. Verified current state

Facts confirmed in code before writing this plan.

- Capacity gate lives in `DocumentCreationPolicy.allowsCreation` with
  `FREE_DOCUMENT_CAPACITY = 60`
  (`domain/documents/.../repository/DocumentCreationCapacity.kt:17`).
  It counts **committed documents** via `dao.observeCommittedCount()`, so it is a
  rolling shelf limit, not a lifetime counter — deleting frees capacity.
- Exactly three call sites enforce it:
  - `CreatePendingScanSessionUseCase.validateCreationCapacity` (scan/import)
  - `SaveSignedCopyUseCase.hasCreationCapacity`
  - `CreateA4CopyUseCase.hasCreationCapacity`
- Every feature is currently free. `PaywallSource` holds only `UNKNOWN`,
  `SETTINGS`, `DOCUMENT_LIMIT`. There is no signing, OCR, folder or backup gate.
- `LocalProAccessManager.requestUpgrade` always returns
  `ProUpgradeResult.BillingUnavailable` — nobody can pay today. BillingClient is
  the hard revenue blocker regardless of which model is chosen.
- Entitlement is read from `SettingsRepository.isProUnlockedFlow`, OR-ed with
  `ProEntitlementDebugController.overrideEnabledFlow`. The debug override must
  stay release-fail-closed (`ReleaseBillingBoundaryTest`).
- OCR is enqueued best-effort from three places:
  `FinalizePendingScanSessionUseCase:91`, `CreateA4CopyUseCase:112`,
  `CommitBdbakRestoreUseCase:53`, all through `WorkManagerOcrScheduler`.
- Backup restore deliberately bypasses the capacity limit
  (`CommitBdbakRestoreUseCaseTest.invoke_restoresMoreThanFreeCapacityWithoutApplyingDocumentLimit`).
  That data-safety rule must survive this redesign.
- `SigningEntryPolicy` already exists as the pre-render signing gate, but it only
  evaluates page count and file size — it is the natural place to add entitlement.
- `DocumentSettingsRepository.scanCountFlow` / `incrementScanCount` already
  establishes the DataStore counter pattern the micro-trial needs.

### Pre-existing defects to fix along the way

- `PRO_FILE_NAME_PATTERN` and `FREE_FILE_NAME_PATTERN` are byte-identical
  (`core/common/.../Constants.kt:5-6`), so `generateFileName(isPro)` is a dead
  gate threaded through `ScanViewModel`. Remove the parameter.
- `paywall_body_scan_limit` exists only in `values-de` (app and core/ui) and
  advertises "20 gescannte Seiten pro Monat" plus multi-page PDF as Pro — a
  leftover from an even older model, with no EN/PL counterpart and no code
  reference. Delete it.

## 3. Target gate map

| Feature | Entry point to gate | Free allowance |
| --- | --- | --- |
| Signing | `SigningEntryPolicy` + `SaveSignedCopyUseCase` | 3 signed copies |
| OCR | OCR enqueue sites via a single policy | 5 documents |
| Smart Organization | rides on OCR output in `OcrWorkProcessor` | follows OCR |
| Backup / restore | backup entry in Settings | none (restore always allowed) |
| Reminders | reminder creation entry | none |
| Document capacity | *removed* | unlimited |

Two rules that must not be violated:

1. **Restore is never gated.** A user must always be able to recover their own
   documents, Pro or not. Only *creating new* backups is a Pro action.
2. **Gating is prospective, never retroactive.** Exhausting the OCR allowance
   stops new OCR runs; it must never delete or hide OCR text already extracted,
   and it must never hide an already-signed document.

## 4. Micro-trial design

- Two monotonic counters in DataStore next to the existing `scanCount`:
  `signedCopyCount`, `ocrProcessedCount`.
- Counters increment on **success**, not on attempt, so a failed signing run does
  not burn an allowance.
- Counters are never reset by document deletion — the allowance is a lifetime
  introduction to the feature, not a renewable quota. This is the one place a
  lifetime counter is correct, because it gates a *first taste*, not ongoing use.
- Backup restore must not consume OCR allowance: `CommitBdbakRestoreUseCase`
  enqueues OCR in bulk and would drain it instantly. Restore-triggered OCR is
  entitlement-checked but allowance-exempt (Pro only, silently skipped for Free).
- Remaining allowance is surfaced *before* the action ("2 z 3 darmowych podpisów
  pozostało"), never only at exhaustion. This is the P5 roadmap rule: show the
  paywall before the blocked action, not after the work.

## 5. Slices

Each slice is independently reviewable and verifiable.

- **S1 — Source of truth.** Record the model in `BeamDocs_Project_Memory.md`,
  update `BeamDocs_Roadmap.md` (Paywall v6 scope changes), note the Free/Pro
  split in `BeamDocs_App_Flow.md`. No code.
- **S2 — Entitlement plumbing.** Add `ProFeature` enum and a pure
  `FeatureAccessPolicy` in `core/common` returning
  `Allowed | AllowedFromTrial(remaining) | Blocked`. Add the two counters to
  `SettingsRepository`. JVM-pure unit tests.
- **S3 — Remove the capacity cap.** Delete `DocumentCreationLimit` /
  `DocumentCreationPolicy` and their three call sites, `ScanError.DocumentLimitReached`,
  `PaywallSource.DOCUMENT_LIMIT` and the `error_document_limit_reached` /
  `paywall_*_document_limit` / `paywall_*_capacity` strings in EN/PL/DE. Touches
  scan/import/save semantics — protected area, needs explicit approval.
- **S4 — Signing gate.** Extend `SigningEntryPolicy` with entitlement, route
  blocked entry to the paywall with a `SIGNING` source, increment
  `signedCopyCount` in `SaveSignedCopyUseCase` on success.
- **S5 — OCR + Smart Organization gate.** Single policy check at all three
  enqueue sites; restore path exempt per §4. Detail screen shows an honest
  "OCR off" state rather than a permanent spinner.
- **S6 — Backup and reminders gate.** Backup creation and reminder creation
  behind Pro; restore stays open.
- **S7 — Paywall v6 rewrite.** Per-source narrative (signing / OCR / backup /
  reminders / settings), outcome-led copy, BeamDocs teal tokens instead of the
  legacy blue gradient. Full EN/PL/DE, 360px, light/dark, 150% and 200% font.
- **S8 — BillingClient.** Replace `LocalProAccessManager` upgrade path. Release
  blocker; nothing above generates revenue without it.
- **S9 — Cleanup.** Dead `isPro` filename parameter, dead DE string.

## 6. Verification

- S2–S6: targeted JVM unit tests per policy, plus the existing
  `ReleaseBillingBoundaryTest` and `DocumentCreationPolicyTest` (deleted in S3).
- After any Android code change:
  `:app:compileDebugKotlin` and `git diff --check`.
- S5 privacy check: confirm no gate decision, counter or paywall analytics key
  carries OCR text, document titles or file paths.
- S7: screenshot QA in PL/DE at 150% and 200%.

## 7. Open decisions

1. **Pricing.** Current copy promises one-time lifetime access
   (`paywall_purchase_note`, `paywall_footer_v6`). With a much larger Pro
   surface, a yearly subscription plus a lifetime option becomes defensible —
   but a subscription in an app with no server and no account needs a story.
   Must be settled before S7 (copy) and S8 (SKUs).
2. **Allowance sizes.** 3 signatures / 5 OCR documents are a starting guess.
   Privacy-first means no telemetry, so these cannot be tuned from data — pick
   defensible numbers and commit.
3. **Existing installs.** If BeamDocs has not shipped, this is moot. If it has,
   removing free OCR and signing from existing users is a regression that needs
   a grandfathering flag set at upgrade time.

## 8. Risks

- Widest protected-area surface so far: billing, Pro gates, scan/save semantics,
  OCR background behavior, backup/restore, signature behavior, reminders,
  localization keys. Each slice needs explicit scope approval.
- Gating OCR is the highest-risk slice: it touches a WorkManager pipeline with
  three entry points and must stay silent, prospective and privacy-safe.
- Free tier gets materially thinner. The guardrail "useful without Pro" still
  holds — scan, organize, share and export stay unlimited — but the claim should
  be re-argued explicitly in `BeamDocs_Project_Memory.md`, not assumed.
