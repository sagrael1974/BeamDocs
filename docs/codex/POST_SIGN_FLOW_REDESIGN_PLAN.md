# Post-Scan Action Labels & Post-Signing Flow — Implementation Plan

**Closed — not part of the default read path.** Landed 2026-08-08 (`8a46d6e3`). Current rules live in the owner documents (`docs/README.md`).

Status: **landed** — WS1–WS6 committed in `8a46d6e3` (2026-08-08). The progress
notes below are the original record.

Progress:
- **WS1 done (2026-08-05):** added `post_scan_action_save_and_sign` to all 8
  `core/ui` locales ("Save & sign" / "Speichern & signieren" / etc.); pointed the
  post-scan rail (`PostScanReviewScreen.kt`) at it. Left the shared
  `sign_document_action_short` untouched (still used by detail + standalone).
  `:feature:postscan:assembleDebug` green.
- **WS2 done (2026-08-05):** replaced the contract's `onOpenSignedDocument` with an
  explicit terminal callback `onSignedCopySaved(newDocumentId: Long)` on
  `InPlaceSigningUi.rememberSession` (required param, ComposableTarget-pinned; kept
  `onExit` as the cancel path). Threaded it through `SignaturesInPlaceSigningUi` →
  `rememberInPlaceSigningSession` (dialog `onOpen` now calls `onSignedCopySaved`) and
  the detail call site (`DocumentDetailScreen.kt`, currently mapped to
  `onNavigateToSignedDocument` — WS4 will route by intent). Standalone
  `SignDocumentSessionHost` keeps its own `onOpenSignedDocument` (not the contract).
  `:feature:signatures` + `:feature:document` assembleDebug green.
- **WS3 done (2026-08-05):** deleted `SignedCopyReadyDialog` + both render blocks;
  `SignedCopyReady` now carries only `document` (dropped `canPromoteSignature`). On the
  event the in-place session calls `onSignedCopySaved(id)`; the standalone
  `SignDocumentSessionHost` opens the signed copy. Relocated promote-to-default to a
  placement-phase checkbox (`SignaturePromoteToggle`, reuses `signature_save_for_future`)
  gated on `SignDocumentUiState.canPromoteSignature`; toggling calls
  `setPromoteSignatureOnSave`, and `saveSignedCopy` promotes inline (best-effort) via the
  new private `promoteActiveTransient()`. Removed public `promoteSignatureToDefault`.
  Tests updated: checkbox-promotes + unchecked-does-not-promote.
- **WS4 done (2026-08-05):** detail captures intent in `signingCameFromPostScan` (set on
  the post-scan arm, cleared on the in-detail Sign button). Replaced
  `onNavigateToSignedDocument` end-to-end with
  `onSignedCopySaved(newDocumentId, cameFromPostScan)` (route + inner screen). App wires
  it: request the toast one-shot, then post-scan → home / detail → swap to the signed copy.
- **WS5 done (2026-08-05):** `DocumentTransitionCoordinator.requestSignedCopyToast /
  consumeSignedCopyToast / signedCopyToastPending` (snapshot-backed one-shot, mirrors
  `requestSigning`). Confirmation is rendered app-level in `NavGraph` on the shared
  snackbar host (outlives every destination): message `signature_success_title`
  ("Signierte Kopie gespeichert"), action `share_signed_copy` → loads the copy via a new
  `SignedCopyShareEntryPoint(documentsRepository)` and shares it. Coordinator one-shot test
  added.
- **WS5 fix (2026-08-08, device pass):** the toast never appeared. The `LaunchedEffect`
  was keyed on `signedCopyToastPending` and consumed it as its first statement, so the
  clear flipped the key and cancelled the coroutine while it was suspended in
  `showSnackbar` — the snackbar was dismissed in the frame it was posted. Now keyed on
  the stable collaborators and driven by `snapshotFlow { … }.filterNotNull().collect`,
  which survives the clear. Also pinned `duration = SnackbarDuration.Long`: with an
  `actionLabel` and no explicit duration, M3 defaults to `Indefinite`, which contradicts
  the "non-blocking snackbar" in §1B.
- **WS6 done (2026-08-05, verify-only):** signed-copy badge already renders on list rows
  via `BeamThumbnail(hasSignature = document.isSignedCopy)` (shared thumbnail, all
  layouts). The copy's file name already carries a " - signed" suffix
  (`PdfSigningRepository.createSignedCopy`), so original vs. copy are distinguishable — no
  display suffix needed. No code change.
- **Strings note:** the destination toast reuses `signature_success_title` +
  `share_signed_copy` (both already in `app/` and `core/ui`), so no new keys were added.
  `open_signed_copy`, `signature_success_body`, `done`, `signature_saved_for_future` are
  now unreferenced but left in place (harmless lint-unused; deletion is high-churn across
  16 files and cosmetic).
Owner decision captured 2026-08-05. Positioning constraint: BeamDocs is a
**scanner + organizer**; signing is a *convenience* (single signature stamp),
not a fill-and-sign tool. This plan keeps signing reachable from post-scan but
removes the friction and ambiguity around it. (The single-stamp line is
superseded by Fill and Sign Lite, 2026-10-16; see Project Memory, Signatures.)

Related: [[signing-inplace-plan]] (1A in-place signing, Phase 2.1 handoff),
`docs/codex/SIGNATURE_FLOW_PLAN.md`.

---

## 1. Agreed design (the target)

### A. Post-scan actions — kill the label ambiguity
Today both post-scan actions save, but only one says so:
- `Dokument speichern` (primary, `SaveActions` → `saveReview(false, false)`) = save only.
- `Signieren` (quick-rail, `PostScanToolRail` → `saveReview(false, true)`) = **save + navigate into detail with signing armed**. The label hides the commit.

**Target:** make both actions share the verb `Speichern`.
- Primary: **`Dokument speichern`** (unchanged) — commit, land on documents list.
- Sign action: **`Speichern & signieren`** (was `Signieren`) — commit, then open detail with signing armed.

### B. Post-signing flow — remove the blocking dialog, route by intent
Today: after `Signierte Kopie speichern`, a blocking `SignedCopyReadyDialog`
(`Öffnen` / `Teilen` / `Fertig` + optional `Signatur für später speichern`).
`Fertig` lands on the **original** doc; `Öffnen` on the signed copy; never home.

**Target:** no blocking dialog. On successful save:
- **Entry from post-scan** (scan-to-sign intent) → navigate to **home / documents list**; confirm with a **non-blocking snackbar** `Signierte Kopie gespeichert` + action **`Teilen`**.
- **Entry from detail** (already-saved doc) → stay in the viewer but **switch it to the signed copy**; same snackbar + `Teilen`.

### C. "Save signature for future" — move upstream
Remove it from the success moment. Surface it during **placement** (on the
signing surface, next to Save) as a checkbox `Signatur für später speichern`,
visible only when a promotable one-off signature is active (no saved default yet).
On save, if checked → `promoteSignatureToDefault()`.

### D. Two-files clarity (light)
Signing always creates a **new** signed copy; the original is kept. Keep this
legible but do **not** over-build:
- Keep/confirm the existing signed-copy **badge** on list rows (`HomeDocumentRow`
  already keys off `document.isSignedCopy`).
- Snackbar copy names the fact: `Signierte Kopie gespeichert` (implies a copy).
- **Skip** the `Signierte Kopie → Zum Original` header chip / cross-version
  navigation — that is fill-and-sign altitude, out of scope for a convenience
  feature. Revisit only if users report confusion.

---

## 2. Scope / non-goals

In scope: post-scan action labels; post-signing destination + confirmation;
relocation of promote-to-default; verifying the signed-copy list badge.

Non-goals: removing signing from post-scan (decided: keep it); the
standalone `SignDocumentRoute` used by list entry points (leave as-is unless a
shared helper makes it free); any change to how the signature is placed/stamped;
the `requiresSignature` dormant column ([[signing-inplace-plan]] Phase 2.2).

---

## 3. The hard part — snackbar across navigation + intent routing

Two design facts drive most of the work:

1. **The success snackbar must be shown on the destination, not on the signing
   screen.** If the host navigates to home (or swaps to the signed copy) the
   signing screen's `SnackbarHostState` is torn down, so a snackbar posted there
   is lost. The confirmation has to be a **one-shot signal carried across the
   navigation** and rendered by the destination.

2. **The signing feature does not know the entry intent.** `SaveSignedCopyUseCase`
   / `SignDocumentViewModel` only know "a signed copy with id N now exists". Which
   destination to pick (home vs swap-to-copy) is a **host decision**. The host
   (detail) already knows the intent: it received `startSigning = true` only for
   the post-scan handoff (via `DocumentTransitionCoordinator`).

**Chosen mechanism:** reuse the existing one-shot pattern in
`DocumentTransitionCoordinator` (same shape as `requestSigning` /
`requestReminderSheet`).
- Replace the terminal dialog with a single session event
  `SignedCopyReady(newId, canPromote)` → the host handles it (no dialog).
- The host, knowing intent, either:
  - post-scan intent → `documentTransitionCoordinator.requestSignedCopyToast(newId)`
    then navigate **home**, popping signing + detail; the documents screen renders
    the snackbar from the one-shot and its `Teilen` action shares `newId`.
  - detail intent → navigate to the signed copy's detail (`onOpenSignedDocument(newId)`)
    and request the same toast one-shot so the *new* detail renders it.

This keeps the intent decision in the host, the toast on the destination, and
the signing feature ignorant of both.

---

## 4. Workstreams

### WS1 — Post-scan action relabel (small, self-contained)
- Strings (`core/ui/.../res/values*/strings.xml`, all locales): add
  `post_scan_action_save_and_sign` ("Speichern & signieren" / localized). The
  quick-rail action currently uses `sign_document_action_short`
  (`PostScanReviewScreen.kt` ~L1233) — point it at the new string, or add a
  dedicated rail label if `sign_document_action_short` is reused elsewhere
  (grep first; it is also used by detail's control panel).
- If `sign_document_action_short` is shared, do **not** rename it globally — add
  the new key and use it only in `PostScanToolRail`.
- No logic change to `onSign = { saveReview(false, true) }`.
- ⚠️ res XML is CRLF — see [[res-xml-is-crlf]]: don't let an Edit merge two
  string lines; match with a regex/unique anchor.

### WS2 — Contract change (signing-contract)
`ui/signing-contract/.../InPlaceSigningUi.kt`:
- The terminal outcome is currently expressed only through `onExit` +
  `onOpenSignedDocument`. Introduce an explicit terminal callback in
  `rememberSession`, e.g. `onSignedCopySaved: (newDocumentId: Long) -> Unit`,
  and let the host decide destination + toast. Keep `onExit` for the
  cancel/back-out path.
- ⚠️ Contract constraints (already documented in the file, do not violate):
  every `@Composable` here is pinned with `@ComposableTarget("...UiComposable")`,
  and **no parameter may carry a default value** (the `$default` mask breaks the
  override → `AbstractMethodError`). Add the new callback as a required param and
  update every call site. See [[compose-composable-interface-crossmodule]].

### WS3 — Remove the dialog, relocate promote (feature:signatures)
`feature/signatures/.../ui/SignDocumentScreen.kt`:
- Delete `SignedCopyReadyDialog` and both `signedCopy?.let { … }` render blocks
  (the in-place session block ~L408 and the standalone block ~L214). For the
  **standalone** `SignDocumentRoute` (list entry), decide: either mirror the new
  no-dialog behavior (navigate to signed copy + snackbar) or keep a minimal
  confirmation — standalone has no post-scan intent, so it always behaves like
  the "detail" branch (swap/return to the signed copy).
- On `SignDocumentEvent.SignedCopyReady(newId, canPromote)`: call the new
  `onSignedCopySaved(newId)` (in-place) / navigate (standalone). Show the
  `Teilen` snackbar **only** where the destination is owned locally; for the
  cross-navigation case the host/destination shows it (WS5).
- Promote relocation:
  - Add a placement-phase checkbox `Signatur für später speichern` in the
    `ActionBar` (or `SourceSheetContent`) — visible when a promotable transient
    is active. The VM already distinguishes a transient one-off (`activeTransient`,
    `promoteSignatureToDefault()` gated on it, `SignDocumentViewModel.kt` ~L399).
  - Expose a `canPromote`/`isPromotable` flag on `InPlaceSigningSession` (and
    the standalone state) so the checkbox knows when to appear; on Save, if
    checked, call `promoteSignatureToDefault()` before/with `saveSignedCopy()`.
  - Drop `canPromoteSignature` plumbing from the (now-deleted) dialog and from
    `SignedCopyReady` if it becomes unused.
- Strings: add `signed_copy_saved_toast` (= reuse `signature_success_title`
  wording), keep `share_signed_copy`; retire `open_signed_copy`, `done`,
  `signature_success_body` usages if nothing else references them (grep before
  deleting the keys).

### WS4 — Host routing + intent (feature:document)
`feature/document/.../detail/DocumentDetailScreen.kt` + `DocumentDetailRoute.kt`:
- Remember the entry intent: capture `startSigning` when consumed into a
  `signingCameFromPostScan` flag (survives the `onStartSigningConsumed`).
- Provide `onSignedCopySaved(newId)` to `rememberSession`:
  - `signingCameFromPostScan == true` → request the toast one-shot for `newId`
    and navigate **home** (pop signing + detail). Route the actual nav through
    the existing `onNavigateToDocuments` / a new callback to `DocumentDetailRoute`.
  - else → `onNavigateToSignedDocument(newId)` (swap viewer to the signed copy)
    and request the toast one-shot so the new detail shows it.
- `onExit` keeps its current meaning (user cancelled signing → `signingMode = false`,
  stay on the current document).

### WS5 — One-shot toast on the destination (app)
`app/.../navigation/DocumentTransitionCoordinator.kt`:
- Add `requestSignedCopyToast(documentId)` / `consumeSignedCopyToast()` mirroring
  `requestSigning` / `consumeSigningRequest`.
`app/.../navigation/AppDestinations.kt`:
- Wire the post-scan sign handoff callbacks so `onSignedCopySaved` from detail
  maps to (home nav + toast one-shot) vs (signed-copy nav + toast one-shot).
- Documents/home route: on composition, consume the one-shot and post a snackbar
  `Signierte Kopie gespeichert` with a `Teilen` action that shares `documentId`
  (reuse `ShareManager`). Detail route: same consumption on entry for the
  swap-to-copy case.

### WS6 — Two-files clarity (verify, minimal)
- Confirm the signed-copy badge already renders (`HomeDocumentRow.kt` L180/L649
  use `document.isSignedCopy`); if it only shows in one layout, extend to the
  standard list row.
- Verify the signed copy's display name (`SaveSignedCopyUseCase` → `signedPdf.fileName`
  from `PdfSigningRepository.createSignedCopy`). If it does not already carry a
  distinguishable marker, add a localized `(signiert)`-style suffix **at display
  time** (not baked into the stored file name) so original and copy are
  distinguishable in lists. Decide during WS6 after reading the repo's naming.

---

## 5. Sequencing

1. **WS1** (labels) — independent, ship first; smallest risk, immediate clarity win.
2. **WS2** (contract) — unblocks WS3/WS4; compile-only change + call-site fixes.
3. **WS3** (delete dialog + relocate promote) and **WS4** (host routing) together —
   they meet at the new callback.
4. **WS5** (one-shot toast on destination) — needed for the post-scan → home path
   to show confirmation; can land right after WS4 with a temporary local snackbar
   fallback for the detail path.
5. **WS6** (clarity verify) — last, mostly verification.

Each step keeps `:app:assembleDebug` + module unit tests green before the next.

---

## 6. Testing

- `feature:postscan` — label assertions in `PostScanReviewScreen`/rail tests
  (new string surfaced on the sign action).
- `feature:signatures` — `SignDocumentViewModelTest`: `SignedCopyReady` still
  emitted with `newId`; promote path fires only when the checkbox flag is set;
  no dialog state remains. `SaveSignedCopyUseCaseTest` unchanged (use case
  untouched) — confirm.
- `feature:document` — detail VM/host tests: post-scan intent routes to home;
  detail intent routes to signed copy; `onExit` unchanged.
- `app` — coordinator one-shot test for `requestSignedCopyToast` /
  `consumeSignedCopyToast` (mirror the signing-request one-shot test).
- Guard tests: run the full guard suite; watch for the res-XML CRLF pitfall and
  the repo-root walk pitfall ([[guard-tests-walk-repo-root]]).
- Manual device pass (not covered by unit tests): sign from post-scan → land in
  home with a `Teilen` snackbar; sign from detail → viewer shows the signed copy;
  cancel (back) → stays put; promote checkbox appears only without a saved
  default and actually persists the default.

---

## 7. Risks & open questions

- **Snackbar-across-nav is the main risk.** If the one-shot approach proves
  fiddly, fallback: land on the destination first, then have the destination
  itself post the snackbar from a nav-result/`SavedStateHandle` value. Keep the
  toast optional — navigation correctness matters more than the toast.
- **Standalone `SignDocumentRoute`** has no post-scan intent; make sure it does
  not regress when the dialog is removed (it should behave like the detail
  branch: return to / open the signed copy + snackbar).
- **`sign_document_action_short` reuse** — verify all references before touching
  it; add a new key rather than repurposing a shared one.
- **Promote checkbox placement** — `ActionBar` (always visible in placement) vs
  `SourceSheetContent` (only while the sheet is open). Recommend `ActionBar`;
  confirm it does not crowd Save at large font scales
  (`detailSigningBottomChromeHeight`).
- **Resolved (2026-08-05, owner: "defaults per recommendation"):** detail entry
  point → the viewer **switches to the signed copy** after save. Post-scan → home.
  No remaining open questions; standalone route follows the detail branch.

---

## 8. File touchpoints (quick index)

| Concern | File |
|---|---|
| Post-scan sign label | `feature/postscan/.../PostScanReviewScreen.kt` (`PostScanToolRail`), `core/ui/.../res/values*/strings.xml` |
| Primary save button | `feature/postscan/.../components/SaveActions.kt` (label unchanged) |
| Signing contract | `ui/signing-contract/.../InPlaceSigningUi.kt` |
| Dialog removal + promote | `feature/signatures/.../ui/SignDocumentScreen.kt`, `SignDocumentViewModel.kt`, `SignDocumentUiState.kt` |
| Save use case (naming) | `feature/signatures/.../usecase/SaveSignedCopyUseCase.kt` |
| Host routing + intent | `feature/document/.../detail/DocumentDetailScreen.kt`, `DocumentDetailRoute.kt` |
| One-shot toast + nav | `app/.../navigation/DocumentTransitionCoordinator.kt`, `AppDestinations.kt` |
| Signed-copy badge | `feature/document/.../list/home/HomeDocumentRow.kt` |
