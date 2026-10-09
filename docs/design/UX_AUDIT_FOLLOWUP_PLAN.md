# UX audit follow-up plan

Derived from the 40-screenshot review of 2026-08-10 (DE + PL, light and dark), verified
against source, reconciled with the design system, and revised after product-owner review.

**Authority order applied.** `BeamDocs_UI_System.md` and `BeamDocs_App_Flow.md` are the
source of truth and outrank generic UX recommendations — except where the product owner has
explicitly decided otherwise, in which case the spec is amended first and the amendment is
cited here. Findings whose *fixes* changed during review are marked and carry the reason, so
a later reviewer does not re-litigate them from the original screenshots.

**Scope.** Correctness and polish of existing screens within approved patterns. No new
features, no new visual direction, no new dependencies, no workflow changes. Two items
(10a, and the wording decision inside 11) are recorded as proposals requiring a separate
decision and are explicitly *not* scheduled.

---

## Done

### D1 — Dark surface ladder was imperceptible
Adjacent dark surfaces differed by ~1.07:1, so cards, folder rows and the bottom nav pill
dissolved into the background.

- `SurfaceDark` `#111722` → `#182130`
- `SurfaceRaisedDark` `#192131` → `#27334A`
- `SurfaceHighestDark` `#202A3B` → `#33415C`
- `SurfaceLowDark` `#0D1219` → `#101720`
- `DividerDark`, `BorderSoftDark`, `OutlineStrongDark`, `PressedSurfaceDark` raised to stay
  visible on the lighter surfaces

Hue unchanged; only luminance moved. `BackgroundDark` (`#090D12`) deliberately kept — a
document app frames white pages, so pure-black chrome would maximise edge glare. Locked by
`LightModePaletteContractTest.darkSurfaceLadderStaysPerceptibleWithoutBorders` (fails under
1.18:1 on any adjacent step).

**Open risk:** `SecondaryContainerDark` (`#2B344C`) and `TertiaryContainerDark` (`#273140`)
are now close to the new `SurfaceRaisedDark` (`#27334A`). Badge containers render on
`Surface`-level rows today, so there is no live collision — **re-check while doing item 6**,
which moves markers into the metadata row.

### D2 — Spec amendment: thumbnail badge model (2026-08-10)
`BeamDocs_UI_System.md:677-688` amended on product-owner decision. Previous text pinned the
saved reminder to the thumbnail top-right; it now reads: thumbnail carries OCR top-left only,
bottom-right is reserved exclusively for the multi-select check, and reminder / favourite /
signed render as small labelled markers in the card metadata row beside the page count, each
with an icon plus content description. Item 6 below implements this.

---

## P0

### 1. Review-screen page counter is hardcoded and always reads page 1
`PreviewBox.kt:99` and `PostScanReviewSessionRoute.kt:433` both build the counter as
`"1 / ${pageCount}"` — a literal `1`, not the current page, and not a localized resource.
Detail does it correctly via `pdf_viewer_page_indicator` (`%1$d von %2$d`) with an `_a11y`
sibling.

On any multi-page document the review screen displays a wrong value. Functional defect, not a
formatting inconsistency — promoted from P2 during review.

**Fix:** bind to the real page index; reuse `pdf_viewer_page_indicator` and its a11y variant
in both call sites.

### 2. Snackbar covers the detail action bar
`DocumentDetailScreen.kt:250` passes `snackbarHost = { SnackbarHost(snackbarHostState) }` to
`Scaffold`, but the action bar lives in scaffold *content*, not `bottomBar`. The Scaffold
cannot offset the snackbar, so "Signierte Kopie gespeichert" lands on top of
Teilen / Signieren / Erinnern / Mehr.

**Fix:** move the action bar into `Scaffold(bottomBar = …)` so the offset is automatic, or
give the host bottom padding equal to the bar height. The clipped trust line on the review
screen ("Die Originaldatei bleibt unverändert…") is the same shape of problem — fix together.

### 3. Signed status is partly derived from the file name
- `PdfSigningRepository.kt:152` hardcodes an English suffix:
  `"${document.fileName.removeSuffix(".pdf")} - signed.pdf"` — hence `2023128827 - signed`
  in an otherwise German UI.
- `DocumentDetailUiModel.kt:116-119` treats a document as signed when
  `signatureSourceDocumentId != null` **or** the name contains `" - signed"` /
  `" - podpisane"` / `" - signiert"`.

Verification narrowed the risk usefully:
- `DocumentUiModel.kt:78` (list model) already uses the FK alone. The two models disagree
  today: a file named `x - signed` without the FK reads as signed in detail, not in the list.
- Both creation paths (`DocumentsRepositoryImpl.kt:292`, `:324`) set
  `signatureSourceDocumentId` unconditionally. **No code path produces a signed copy with a
  NULL FK**, so the fallback can only yield false positives on imported or renamed files.

**Fix:** drop the three name-contains clauses so detail matches list; localize the suffix at
creation via a string resource (file-name-safe characters only).

**Residual check before merge:** confirm no pre-`MIGRATION_6_7` build shipped signing. If one
did, backfill those rows; otherwise no migration is needed.

### 4. Bottom nav clips its label — **[fix revised]**
`Einstellu…` on every German screenshot. `AppShellComponents.kt:274` sets
`maxLines = 1, overflow = Ellipsis`; four destinations share the bar with the scan FAB.

`BeamDocs_UI_System.md:536-541` settles it:

> Keep the approved bottom-nav labels unless a localization/accessibility pass proves a
> specific label cannot fit at PL/DE 150-200% font scale. … use an explicitly approved
> responsive fallback such as icon-priority labels or controlled wrapping. **Do not clip
> labels**, overlap text, reduce touch targets below the contract or arbitrarily shrink
> typography.

Clipping is therefore a direct spec violation. Two earlier proposals are both rejected:
shortening the shared `settings` string (it also titles the settings screen, where
`Einstellungen` is correct), and adding a short `bottom_nav_settings` key (renaming an
approved label needs a documented localization pass first).

**Fix:** route the nav label through the existing `BeamUi.AdaptivePolicy`
(`BeamUi.kt:489-501`, which already carries `allowFunctionalTextWrap` and font-scale tiers)
for controlled wrapping or icon-priority labels. Verify DE, PL, NL (`Instellingen`) and
PT (`Configurações`).

---

## P1

**Status checked against source on 2026-10-09.** Later work closed or replaced
items 5-8 and 10; only item 9 is still open as written. The item texts below are
the 2026-08-10 findings and are kept for history; their file and line references
no longer match the code.

### 5. Reminder saved with defaults fires immediately — **[done]**
Closed by `ReminderSchedulePolicy` (`f89ffcd3`, 2026-08-22): an offset whose instant
is already past is `isAvailable = false`, and the sheet disables that option.

`AddOrEditReminderSheet.kt:55-59` opens with `dueDate = today`
(`reminderInitialDueDate(...) ?: today`, lines 195-199) and
`reminderOption = DocumentReminderOption.ONE_DAY`.

The notification is not lost: `WorkManagerReminderScheduler.kt:53` computes
`(reminderAt - System.currentTimeMillis()).coerceAtLeast(0L)`, so a past instant is clamped
to zero and the reminder **fires the moment it is saved** — arguably worse than silence.

**Fix:** default to the due-date option when the date is today, or disable offsets whose
resulting instant is already past. An offset that cannot fire as intended must not be
silently selectable.

### 6. Thumbnail badges collide in the bottom-right — **[spec amended, see D2]** — **[done]**
Closed by the card restructure (`ca0a5f56`, 2026-09-15). `DocumentCardThumbnail`
carries only OCR top-left and the selection check bottom-right. Reminder and
signed state live in the card status region; the favourite star is on the folder
line (`a426accd`, #158).

`HomeDocumentRow.kt:172-210` stacks: OCR status TopStart (line 182), reminder bell TopEnd
(line 186), favourite star BottomEnd (line 192), selection check BottomEnd (line 199), plus
the signed dot drawn by `BeamThumbnail(hasSignature = …)` (line 180). Favourite, selection
check and the signed dot all resolve to the same corner and overlap — visible in the
screenshots.

An earlier draft withdrew this finding because the then-current spec pinned the reminder to
the thumbnail. The product owner decided the metadata-row model is correct and the spec was
amended (D2), so the original recommendation stands.

**Fix:** move reminder, favourite and signed off the thumbnail into the metadata row as
icon + content-description markers. Thumbnail keeps OCR top-left and the selection check
bottom-right, nothing else.

**Constraint to honour:** `BeamDocs_UI_System.md:669-673` requires the favourite *control* to
keep a 48dp tap target, stay aligned with trailing action icons at 22-24dp and not dominate
the kebab. The metadata row carries a **state indicator**; the toggle affordance stays where
the spec puts it. Do not merge the two.

### 7. Signed marker is colour-only — **[done]**
Closed by the same restructure: the signed copy is an icon plus the words
`document_card_signed_copy` (`DocumentSignedCopyMark`), not a colour dot.

`BeamDocs_UI_System.md:335-337` assigns the family explicitly:

> Success, including `Podpisano`, uses the success/Sage family only for small status markers,
> chips and labels. Do not use Steel for signed/success and do not create large green success
> surfaces.

An earlier draft's "reserve green for brand and primary action, make status shape-first" was
wrong — Sage **is** the assigned family, and a small marker is the sanctioned form. The
colour role is not in question.

The defect is that the signed indicator is a bare green circle with no glyph and no
semantics, against the spec's own "not color-only" requirement (`:672-673`).

**Fix:** keep Sage, keep it small; add a distinguishing glyph and a content description so
the state survives greyscale and TalkBack. Lands together with item 6, in the metadata row.

### 8. Review screen offers two actions twice — **[superseded]**
The post-scan redesign (`b8718f15`, 2026-08-30) removed the tool rail and the
overflow menu. Discard and save are the only bottom actions, so nothing is
duplicated.

- tool rail (`PostScanToolRail.kt:49,54,59`): share, add reminder, save & sign
- overflow (`PostScanOverflowMenu.kt:66,71,77,84`): add reminder, print, discard, doc info
- bottom bar (`SaveActions.kt:97` + save): discard, save

`Teilen` is **not** duplicated (rail only). The genuine duplicates are `Erinnern` (rail +
overflow) and `Verwerfen` (bottom bar + overflow).

**Fix:** remove add-reminder and discard from the overflow, leaving print + document info.

### 9. Empty folder's only action is to leave — **[scope cut]** — **[open]**
Still as described on 2026-10-09: `FilteredEmptyState` in `DocumentsList.kt`
renders a filled `Button` for `DocumentListEmptyStateKind.Folder`, while the
sibling branches use `TextButton`.

`DocumentsList.kt:314-318`: for `DocumentListEmptyStateKind.Folder` the empty state renders a
filled `Button` labelled `empty_folder_view_all_documents` wired to `onResetFilters`. The
sibling branch at lines 320-323 uses a `TextButton` for the equivalent action, so the folder
case is inconsistent with its own neighbour and over-weighted.

The earlier "add scan-into-this-folder" proposal is **out of scope**.
`BeamDocs_App_Flow.md:353` puts folder assignment at the library commit:

> `Save document` remains the conscious library commit. It commits the hidden pending
> document row, applies name/folder/signature/reminder choices …

A scan that pre-targets a folder is a workflow change, not an empty-state tweak, and needs
its own slice.

**Fix here:** demote the button to `TextButton` to match line 321. Nothing else.

### 10. Aged-unfiled state is carried by colour alone — **[superseded by 10a]**
Rafael adopted 10a on 2026-09-23 (#115, `6549d879`): unfiled is always neutral
folder metadata, and the three-day promotion is gone.

`HomeDocumentRow.kt:514-523`: `isUnfiledAttentionState()` is true when `folderId == null` and
the document is ≥3 days old (`UNFILED_ATTENTION_THRESHOLD_DAYS = 3`);
`DocumentFolderInfoPill` (lines 503-509) then swaps container, content and border to warning
colours.

The mechanism is spec-approved — `BeamDocs_UI_System.md:316-318`:

> `Nieprzypisane` on a fresh saved document is neutral folder metadata. Promote it to muted
> Brass only after it remains unfiled for several days …

**The mechanism stays.** An earlier draft's "resolve to one colour / rename the state" framing
is withdrawn; so is the removal proposal (recorded as 10a below, not scheduled).

The defect is narrower and real: the chip's text is byte-identical in both states
(`Nieprzypisane` / `Nieprzypisane`) and the pill's icon has `contentDescription = null`
(`HomeDocumentRow.kt:562-592`). The promotion is therefore invisible to TalkBack and to
colour-vision differences, and even a sighted user has nothing that explains what changed —
the 3-day rule is stated nowhere in the UI. This contradicts the spec's own "not color-only"
principle (`:672-673`).

**Fix:** keep the Brass colour and the 3-day threshold exactly as specified; add a content
description for the promoted state (or a discreet leading glyph) so the state has a
non-visual representation.

### 10a. Proposal — retire the per-row colour promotion — **[adopted 2026-09-23, #115]**
Recorded at the product owner's request. **Not part of the scheduled work**; item 10 above is
what ships unless this is separately approved.

Argument for retiring it:

1. **It scales against the user.** The longer sorting is deferred, the more of Home turns
   warning-coloured. On the reviewed PL screenshot 5 of 6 documents are unfiled; once they age
   past the threshold nearly the whole list is Brass. A signal that fires on most rows stops
   being a signal.
2. **"Unfiled" is not an error.** Many users will never use folders. The app would
   permanently flag their whole library as needing attention, while simultaneously treating
   `Bez folderu` as a first-class bucket with its own shortcut in the Foldery hub. Penalising
   the default state is internally inconsistent.
3. **It dilutes the warm register.** `BeamDocs_UI_System.md:595-597` reserves stronger amber
   for "a separately defined overdue or aged-attention state". An overdue reminder is a real
   deadline that passed. Sharing that register with "not sorted yet" weakens the case where
   it matters.

Where the job would live instead: the `Bez folderu` shortcut in the Foldery hub, which already
appears exactly when unfiled documents exist (`FolderHubSort.kt:79-87`) — one calm signal in
the place where sorting happens, instead of N warning rows on Home where sorting is not the
task.

If approved, this touches: `isUnfiledAttentionState()`, `UNFILED_ATTENTION_THRESHOLD_*`, the
`isUnfiledAttention` branches in `DocumentFolderInfoPill`, `BeamDocs_UI_System.md:316-318`,
and it supersedes item 10 (no state left to describe).

A middle option exists — keep the state but carry it with a word instead of hue — which is
effectively item 10 with stronger wording. It does not address argument 1.

---

## P2 — **shipped 2026-08-10**

All four items below are implemented. Implementation notes are appended to each.

### 11. Four "unfiled" keys — unify semantics and locales, keep the roles — **[scope revised]** — **[done]**
The keys are **not** redundant. `BeamDocs_UI_System.md:598-600`:

> Localized shortcut labels may be shorter than the destination title when that improves chip
> fit, for example German `Unsortiert` and `Fristen`.

and `:316` uses `Nieprzypisane` as the card-chip wording. Destination title, shortcut chip and
card chip are three legitimate roles. The earlier "collapse to one key" is withdrawn.

What remains genuinely broken, independent of the role distinction:

| key | modules | DE | PL |
|---|---|---|---|
| `unsorted` | app + core/ui | Unsortiert | Nieprzypisane |
| `unfiled_documents` | app + core/ui | Unsortiert | Nieprzypisane |
| `folders_unfiled_title` | app + core/ui | Ohne Ordner | Bez folderu |
| `folders_shortcut_unfiled_title` | core/ui | Unsortiert | Bez folderu |

- **Every key is defined twice** (once in `app`, once in `core/ui`), and the two modules
  disagree on the EN default for `folders_unfiled_title` (`No folder` vs `Unfiled`) — so the
  rendered text depends on which module's `R` a call site resolves.
- **IT and NL translate the two same-role keys differently** from each other
  (`Non classificato` vs `Non archiviato`; `Ongeordend` vs `Niet ingedeeld`).
- `unsorted` has only two call sites (`SelectedViewLabel.kt:17,22`) and duplicates
  `unfiled_documents`'s role.
- ES, FR, NL and PT already align the shortcut with the destination title; only DE and PL
  diverge, so this is drift in two locales rather than a systemic gap.

Call sites: card chip `HomeDocumentRow.kt:239`, shortcut `FolderHubShortcutRow.kt:152`,
destination title `DocumentsScreen.kt:745`, library section `FolderHubSort.kt:126`,
move snackbar `DocumentsRoute.kt:238`.

**Fix:** de-duplicate across modules, make per-role wording consistent within each locale,
fold `unsorted` into `unfiled_documents`, keep the shortcut / destination / card distinction
intact. **Requires a wording decision per locale before implementation** — not a mechanical
edit.

**Implemented as:** the `app` copies of `unsorted`, `unfiled_documents` and
`folders_unfiled_title` were **dead** — every call site imports `core.ui.R`, and no
`@string/` reference resolved them — so all three were deleted from `app` in all 8 locales.
That removes the duplication and the `No folder` / `Unfiled` EN split in one step, with no
rendered text change. `unsorted` was then folded into `unfiled_documents`
(`SelectedViewLabel.kt:17,22`) and deleted from `core/ui`, which also removes the IT/NL
same-role divergence by construction. Surviving wording is `unfiled_documents`', per the fix
above; the visible effect is limited to the Home view label in EN (`Unsorted` → `Unfiled`),
IT (`Non classificato` → `Non archiviato`), NL (`Ongeordend` → `Niet ingedeeld`) and PT
(`Não categorizado` → `Sem pasta`). DE, PL, ES and FR are unchanged.

The remaining shortcut-vs-destination gap (DE `Unsortiert` / `Ohne Ordner`, EN `Unsorted` /
`Unfiled`) is **not** drift: `BeamDocs_UI_System.md:598-600` names German `Unsortiert` as the
sanctioned short shortcut label. Kept as specified, so no per-locale wording decision was
needed after all.

### 12. Shortcut pill visibility — **[withdrawn, becomes a regression test]** — **[done]**
`FolderHubSort.kt:79-96` adds the unfiled pill only when `unfiledDocumentCount > 0`, the
deadlines pill only when `reminderCount > 0`, and drops both during search (line 75).

Filed originally as instability. It is the **specified** behaviour —
`BeamDocs_UI_System.md:588-592` ("Show `Bez folderu` only when at least one document is
unassigned … Show `Przypomnienia` only when saved reminders exist") plus `:582` (hides during
search mode). Finding withdrawn.

**Action:** add a test pinning the current visibility rules so a future reviewer does not
"fix" them by repeating this mistake.

**Implemented as:** the four rules were already pinned by `FolderHubSortTest` (`hidden when
there is nothing to route to`, `unfiled routing only when unfiled documents exist`,
`reminders routing only when reminders exist`, `hidden during search`), so no test was added.
What was missing is the *reason*: `folderHubShortcutItems` now carries a KDoc citing
`BeamDocs_UI_System.md:588-592` and `:582` and naming the pinning test, so the next reviewer
meets the spec at the code instead of re-deriving it from screenshots.

### 13. Settings states the Free/Pro limit twice, once with a typo — **[done]**
`upgrade_to_pro_desc` (core/ui `values-de:154`) and `settings_free_pro_info_desc_free`
(core/ui `values-de:685` — "Free **enthaelt** …", missing umlaut) carry near-identical copy
three rows apart, rendered by `SettingsSharedComponents.kt:124` and `SettingsScreen.kt:351`.

**Fix:** keep one, fix the umlaut, check the same key in the other 7 locales.

**Implemented as:** the duplicate is visible only in the Free state — `SettingsProCard`
renders solely when `!isPro` (`SettingsScreen.kt:286`), so the row subtitle repeated the card's
sentence three rows below it. The Free/Pro info row now carries a subtitle **only** in the Pro
state (`settings_free_pro_info_desc_pro`), where the card is absent and the line is the only
place that says Pro is active. `settings_free_pro_info_desc_free` was deleted from EN, DE and
PL — which retires the missing-umlaut string rather than patching it. The locale check found a
second gap: `settings_free_pro_info_title` and `…_desc_pro` existed **only** in EN/DE/PL, so ES,
FR, IT, NL and PT fell back to English; both keys were added for those five.

### 14. PRO CTA carries a chevron it does not need — **[done]**
The `›` is not in the string (`upsell_snackbar_action` = `PRO`) but a composable
`Icon(BeamIcons.ChevronRight)` at `SettingsSharedComponents.kt:169-174`. A filled button does
not need a navigation affordance.

*(The earlier "`Smart Naming` / `Privat` are untranslated" finding is withdrawn — both are
deliberate German resources at core/ui `values-de:409,411`.)*

**Implemented as:** the `Icon(BeamIcons.ChevronRight)` was removed from `SettingsProCta`; the
pill is now the `PRO` label alone. The card itself stays clickable, so no affordance was lost.

---

## P3 — **shipped 2026-08-10**

### 15. Floating `− +` covers the page during signature placement — **[done]**
Read as a zoom control; page zoom is off in signing mode, so the pair was shrink/grow.

**Implemented as:** the shrink/grow pair (plus its divider) was removed from
`SignaturePreciseBar` (`SignDocumentScreen.kt:1075`). Resizing already has an object-tethered
non-drag alternative — `SignatureHandleBar`, hung off the selection frame's top-right corner
since `25cdd2cc` — plus TalkBack custom actions on the overlay, so WCAG 2.2 SC 2.5.7 stays
covered without free-floating page chrome. The floating pill is now four directional nudges
instead of six controls (~96dp narrower) and no longer reads as zoom. Move-by-tap has no
tethered equivalent, so the arrows stay where they are.

### 16. `folder_empty_root_meta` as every empty folder's subtitle — **[done]**
**Implemented as:** `FolderHubRow.kt` no longer renders a meta line when
`documentCount == 0`; counted folders keep `folder_document_count` and the system Inbox row
keeps `folders_unfiled_subtitle`. The row's `contentDescription` still spells out the empty
label, so the state survives TalkBack — the string and `FolderRootMetaKind.EMPTY` are kept for
exactly that, not dead. The empty-state text colour branch (`textTertiary`) went with the
text; `folderMetaColor` is now `textSub` only. Row height is unchanged at 100% (the 68dp
`folderHubRowMinHeight` floor governs); at 200% an empty row is one line shorter than a
counted one.
**Superseded 2026-09-21:** Rafael asked for the count on empty folders too. Every custom row now
shows `folder_document_count` (`0 Dokumente`); `folder_empty_root_meta` and
`FolderRootMetaKind` are deleted.

---

## Required tests

`BeamDocs_Development_Rules.md:509` requires compile plus screenshot/device QA for UI work.
These findings additionally warrant unit coverage so they cannot regress:

| area | test |
|---|---|
| item 1 | page indicator resolves the current index, not a literal `1`, for N-page documents |
| item 3 | signed-status parity between `DocumentUiModel` and `DocumentDetailUiModel` for the same source row |
| item 5 | a reminder whose computed instant is in the past is not schedulable with the default option |
| item 6 | thumbnail renders at most OCR + selection check; reminder/favourite/signed resolve to the metadata row |
| item 8 | overflow menu contains exactly print + document info |
| item 10 | promoted aged-unfiled chip exposes a non-visual state description |
| item 12 | shortcut visibility rules: hidden at zero count, hidden during search |
| item 11 | localization resource completeness/parity across the 8 locales and both modules |

## Verification matrix

`BeamDocs_Development_Rules.md:493` and `AGENTS.md:225` require usability at **150% and 200%**
font scale — the 1.0/1.3 matrix in earlier drafts was under-spec.

- Font scale: 100%, 150%, 200%
- Locales: PL, DE, EN baseline; add NL and PT for any item touching labels (4, 11, 13)
- Themes: light and dark
- Re-check D1 on the folder list and bottom nav specifically

## Order

**2026-10-09:** every item below except item 9 is closed (see the P1 status note).
Item 9 is the next and only remaining slice: demote the empty-folder button in
`FilteredEmptyState` to `TextButton`, with a test that fails without the change.

1. Item 1 (page counter) + item 2 (snackbar overlap)
2. Item 3 (signed status, localized suffix)
3. Item 5 (reminder default)
4. Item 4 (bottom-nav clipping via adaptive policy)
5. Item 6 + 7 (badge move to metadata row per D2, signed glyph)
6. Item 11 (unfiled keys — wording decision first, then edit)
7. Item 8 (review overflow cleanup)
8. Item 9 (empty-folder demotion only, no new flow)
9. Items 10, 12, 13, 14, then P3

Item 10a is not in this order. It requires a separate decision and, if approved, replaces
item 10.
