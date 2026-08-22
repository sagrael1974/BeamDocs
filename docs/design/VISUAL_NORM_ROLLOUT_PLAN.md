# BeamDocs — visual norm rollout plan

Status: **complete — slices 1–7 implemented; post-rollout correction recorded; Phase C remains blocked until the correction is complete.** This is the design change, not more cleanup. Every slice
from 2 onward is *supposed* to alter what the app looks like — that is the
acceptance criterion, the opposite of the deletion work that preceded it.

The norm itself was decided in `SECTION_NORM_AUDIT.md` §5 and is not re-litigated
here. This document is the rollout: what the code looks like now, what changed
since the audit, and the order in which the norm goes in.

## 0b. Implementation status

The first seven slices are implemented. Keep the review hardening
below as part of the rollout acceptance criteria rather than treating it as a
separate visual change:

| Slice | State | Evidence |
|---|---|---|
| 1 — Foundation | landed | `d2de77b3` — `BeamSectionHeader` foundation and shared header styling |
| 2 — Settings | landed | `c8d498b1` — flat settings rows, indented dividers and shared row migration |
| 3 — Home | landed | `81577a66` — recent-documents section header migration |
| 4 — Reminders | implemented | `DocumentRemindersScreen.kt` and `ReminderListRow.kt`; flat rows, indented dividers and section header migration |
| 5 — Folder hub | implemented | `FolderHubHeaders.kt`; root group headers use `BeamSectionHeader`, while bottom-sheet labels remain caption-level by design |
| 6 — Detail | implemented | `DetailSmartSuggestionSection.kt`; Smart suggestion row is flat, uses no `compactAction` container/border, and the sheet divider uses `palette.divider` |
| 7 — Retire `sectionTitle` | implemented | `BeamType.sectionTitle` removed; sheet and paywall titles use `BeamType.cardTitle`, with no remaining Kotlin references |

Slice 4 also includes the accessibility and localization hardening found during
review:

- explanatory privacy and signature rows use `forceExpandedText = true` so
  long Polish and German strings remain readable;
- reminder rows expose `Role.Button` and the existing localized `open_pdf`
  action label;
- no new localization keys or behavior changes were introduced.

Verification completed for slices 1–6: debug Kotlin compilation, targeted unit
tests for `:feature:document`, `:feature:settings` and `:app`, the raw-dimension
ratchet test, `git diff --check`, and a device smoke test through Home → Foldery
→ Fristen/Erinnerungen. Slices 5–6 additionally passed
`:feature:document:compileDebugKotlin`, `:feature:document:testDebugUnitTest`,
`:app:compileDebugKotlin`, the design guard tests and `git diff --check`.
Slice 7 retires the obsolete `sectionTitle` token after all section-header consumers have moved to `BeamSectionHeader`.
It was verified with `:app:compileDebugKotlin`, `:app:testDebugUnitTest`, `git diff --check`, and the no-reference Kotlin ratchet.

## 0c. Post-rollout correction

Screenshot review after the first rollout showed that the flat-row norm was
correct, but the header altitude was too strong when applied to every titled
group. This correction is a follow-up to the rollout, not a new navigation or
data-model change:

- `BeamSectionHeader` remains the strong 20sp/26sp `primary` treatment for main
  screen sections.
- `BeamSubsectionHeader` is the quieter 16sp/22sp `textSub`/
  `onSurfaceVariant` treatment for Settings, Reminders and Foldery groups.
- Folder shortcuts keep counts in semantics only; `Fristen` uses a small amber
  attention dot only when active reminders exist.
- Reminder rows render the document name only when it differs from the reminder
  title after trimmed, case-insensitive comparison.

The correction's documentation/test slice is complete in this pass. Its
acceptance evidence is the updated UI-system/audit/rollout documentation plus
unit coverage for reminder-name rendering, shortcut count visibility and the
active-reminder attention dot. The existing FolderHub and
`DocumentReminderUiModelTest` suites remain required gates.

Do not start Phase C (palette/shape cleanup) before this correction is complete
and its UI/test gates have passed. Phase C can otherwise obscure whether a
visual regression comes from hierarchy correction or structural cleanup.

---

## 0a. Relationship to the other plans

Three documents are in play and they are easy to confuse, because the norm
started life inside the cleanup plan.

| Plan | Phase | State |
|---|---|---|
| `DESIGN_CLEANUP_IMPLEMENTATION_PLAN.md` | A — deletion (1–7) | **landed and pushed** |
| ″ | B — the norm (8–10) | **never landed** → superseded by this document |
| ″ | C — structural (11–12) | **never landed** → still open, see below |
| `UI_STRUCTURE_REFACTOR_PLAN.md` | 13 slices | landed (screen splits, `FolderHubRhythm`, `.dp` ratchet) |

**This document replaces slices 8–10 of the cleanup plan.** Those three proved
too coarse — slice 8 alone ("retarget the section title token") would have broken
two screens, see §0 — so they are re-cut here as seven. Do not work from slices
8–10; they are superseded.

The confusion is worth naming explicitly: the cleanup branch *is* fully pushed,
and the structural refactor *is* done, so it looks like everything landed. It did
not. Phase B was skipped, which is exactly why `BeamType.sectionTitle` is still
`titleSmall` and `GroupedSettingsRow` still draws cards.

**Phase C is still open and is genuine cleanup, not design:**

- Slice 11 — fold `SettingsPalette` into `BeamPalette`. `settingsPalette()` is
  still live and still called throughout `SettingsSharedComponents.kt`.
- Slice 12 — decide the shape system (`RoundedCornerShape(` literals vs
  `MaterialTheme.shapes`).

Sequence Phase C **after** this plan, not before. Slice 2 here rewrites the
settings rows wholesale, which deletes a large share of what slice 11 would
otherwise have to migrate and most of the `RoundedCornerShape(` call sites slice
12 would have to rule on. Running Phase C first means doing that work twice.

---

## 0. What changed since the audit

The audit was written before the cleanup slices. Five of its statements are now
stale, and one of them would break the app if followed literally.

**The token remap is not safe as written.** Audit §6 step 1 says
"`BeamType.sectionTitle` → `headlineSmall`". That token has four live consumers,
and only two of them are section headers:

| Call site | Role | Safe at 22sp? |
|---|---|---|
| `RecentDocumentsSection.kt:67` | Home "Recent documents" header | yes — a section |
| `FolderHubHeaders.kt:185` (`FolderHubRootGroupHeader`) | folder-hub group header | yes — a section |
| `FolderHubFilterSheet.kt:111` | bottom-sheet title | **no** — sheet altitude |
| `PaywallScreen.kt:375` (`PaywallPlanComparison`) | paywall block title | **no** — card altitude |

A blind remap silently blows the sheet title and the paywall title from 15sp to
22sp. `sectionTitle` is currently doing double duty as a generic "slightly
prominent title", so it cannot simply be redefined. Slice 1 adds a separate token
instead and slice 7 retires the old one; every intermediate state stays coherent.

**Other corrections:**

- `DetailSectionLabel.kt` is **deleted** (cleanup). Audit §6 step 3 loses one item.
- `DetailOcrSection.kt` is **deleted** (cleanup). Audit §6 step 4 shrinks to
  `DetailSmartSuggestionSection` only, and the literal-dp hairline border it
  called out at `DetailOcrSection.kt:119` is already gone.
- `FolderHubContent.kt` was split. The headers now live in
  `FolderHubHeaders.kt`; the sheet pieces in `FolderHubFilterSheet.kt`.
- `BeamSectionHeader` still has **zero call sites**, but `DocumentsScreen.kt:45`
  now carries an unused `import` of it — someone reached for it and stopped.
- The header colour is **not** parameterised: `BeamSectionTitle`
  (`BeamSectionHeader.kt:101`) hardcodes `MaterialTheme.colorScheme.onSurface`.
  The norm wants `primary`, so the component itself has to change — the token
  alone will not do it.

**Confirmed unchanged:** `GroupedSettingsRow.last` is still accepted and still
never read in its body. `headlineSmall` is 22sp SemiBold as the audit states
(`Type.kt:90`).

### The audit's "no divider anywhere" is wrong

`BackupPlainRow` (`BackupSettingsScreen.kt:569`) **already implements the norm's
row**: no card, flat on the surface, and `last` drives a real
`HorizontalDivider`. `DetailSmartSuggestionSection.kt:342` and `BeamMenuRow` use
dividers too.

This is good news — there is a working reference implementation to copy from
rather than invent — but it forces a decision the audit never made. The existing
dividers use `palette.borderSoft`; the norm text says `palette.divider`. **Pick
`palette.divider`** and convert `BackupPlainRow` with everything else: it is the
token named for the job, and leaving two divider colours in the same screen is
the exact inconsistency this plan exists to remove.

Note also that `BackupPlainRow`'s divider is **full-bleed** (it sits outside the
row's horizontal padding), while the norm calls for an indented one. That gap is
the actual work in slice 2, not the divider itself.

### Two norm tokens are missing from `SettingsPalette`

`GroupedSettingsRow` reads `settingsPalette()`, not `BeamColors.current`, and
`SettingsPalette` (`SettingsDesignTokens.kt:9-31`) exposes **neither `divider`
nor `iconSecondary`**. Slice 2 as first drafted would not compile.

Fix inside slice 2: add both fields to `SettingsPalette`, forwarding
`beam.divider` and `beam.iconSecondary`. Two lines. Do **not** reach around the
palette to `BeamColors.current` in the row body — mixing two colour sources in
one composable is how this abstraction became confusing in the first place, and
Phase C slice 11 deletes `SettingsPalette` wholesale anyway.

---

## 1. Shape of the work

Seven slices. Slice 1 is invisible foundation, slices 2–6 each convert one
surface, slice 7 removes the old token.

Unlike the cleanup, **these slices are supposed to produce a visual diff.** The
check is not "nothing moved" but "this screen now matches the norm and the
screens already converted".

| # | Surface | Files | Risk |
|---|---|---|---|
| 1 | Foundation | `BeamUi.kt`, `BeamSectionHeader.kt` | none — nothing renders it yet |
| 2 | All of `feature/settings` | `SettingsSharedComponents.kt` + 4 screens | high — 4 row families |
| 3 | Home | `RecentDocumentsSection.kt`, `DocumentsScreen.kt` | low |
| 4 | Reminders | `DocumentRemindersScreen.kt` | low |
| 5 | Folder hub | `FolderHubHeaders.kt`, `FolderHubFilterSheet.kt` | medium |
| 6 | Detail | `DetailSmartSuggestionSection.kt` | low |
| 7 | Retire `sectionTitle` | `BeamUi.kt`, `FolderHubFilterSheet.kt`, `PaywallScreen.kt` | low |

---

## 2. Slice 1 — Foundation (no visual change)

**`BeamUi.kt`** — add alongside the existing `sectionTitle`:

```kotlin
val sectionHeader: TextStyle
    @Composable @ReadOnlyComposable
    get() = MaterialTheme.typography.headlineSmall
```

**`BeamSectionHeader.kt`** — make the component *be* the norm rather than a
neutral container:

- `titleStyle` default → `BeamType.sectionHeader`.
- Add `titleColor: Color = BeamColors.current.primary` and thread it into
  `BeamSectionTitle`, replacing the hardcoded `onSurface`.
- Leave `BeamSectionAction` alone — `labelLarge` / `primary` is already correct.

Exit check: zero call sites, so `:app:assembleDebug` green and no screenshot
differs. If anything moves visually, something already calls it and the audit is
wrong again.

---

## 3. Slice 2 — Settings, Backup, Signature (the real one)

This is where the norm becomes visible, and it is the slice with actual
regression risk.

**Scope is wider than the shared component.** `feature/settings` contains **four
independent row families**, and migrating only the shared one would leave the
Settings area half-carded — worse than not starting:

| Family | Where | State today |
|---|---|---|
| `GroupedSettingsRow` | `SettingsSharedComponents.kt:201` — 13 calls in `SettingsScreen.kt`, 2 in `BackupSettingsScreen.kt` | card, `last` unread, icon in a 42dp container |
| `BackupPlainRow` | `BackupSettingsScreen.kt:569` (+ a labelled wrapper at `:545`) | **already flat with a `last`-driven divider**; full-bleed, no icon |
| `SettingsPrivacyScreen` rows | `SettingsPrivacyScreen.kt:173` | own `Surface` + `BeamRadius.lg`; own `titleSmall` headers at `:157` and `:197`, uses neither shared component |
| `SignatureSettingsScreen` row | `SignatureSettingsScreen.kt:196` | own `Surface` + `BeamRadius.lg` |

`SettingsSectionCard` has 8 live calls: 4 in `SettingsScreen.kt`, 3 in
`BackupSettingsScreen.kt`, 1 in `SignatureSettingsScreen.kt`.
`SignatureSettingsScreen` uses the section card but **no** `GroupedSettingsRow` —
its content is `MySignatureSection`, so it needs the header treatment only.

The end state is **one** row composable. Fold `BackupPlainRow` into
`GroupedSettingsRow` (it is the same object minus the icon — make the icon
nullable) and route the privacy and signature rows through it too. Four families
in, one out.

**`SettingsSectionCard`** — replace the hand-rolled `Text` (currently
`titleSmall` / `textMuted` / SemiBold) with `BeamSectionHeader`. Drop the
`space4` inter-row spacing: rows are adjacent under the norm.

**`GroupedSettingsRow`** — three changes, in this order:

0. **Add `divider` and `iconSecondary` to `SettingsPalette`** (see §0) — nothing
   below compiles without them.
1. **Kill the container.** Remove the `Surface` + `RoundedCornerShape(BeamRadius.lg)`
   wrapper; the row draws on the screen surface. Horizontal padding moves from
   `space16` to `space20` so the text aligns with the header.
2. **Make `last` earn its keep.** Emit `HorizontalDivider(color = palette.divider)`
   after the row content when `!last`, indented to the left edge of the title
   text — i.e. `start = space20 + iconLg + space12` when the leading icon shows,
   `start = space20` when it does not. The indent must follow
   `showLeadingIcon`, which already flips at `isVeryLargeFontScale`. Note the
   indent is computed from `iconLg` (24dp), **not** from the current
   `settingsRowIconContainer` (42dp) — the container is gone by then.
3. **Strip the icon container.** Replace the 42dp `Surface` + `surfaceMuted` +
   `BeamRadius.md` with a bare `Icon` at `BeamUi.iconLg`, tint
   `palette.iconSecondary`. Make the icon nullable so `BackupPlainRow`'s
   icon-less rows can fold into this component.

**Keep the two escapes, deliberately:** `SettingsProCard` and `ThemePreviewCard`
stay cards (audit §5). Also keep the existing adaptive behaviour — `rowMinHeight`,
`titleMaxLines`, `stackTrailing`, `showChevron`, `showLeadingIcon` — all of it is
font-scale correctness, not decoration, and none of it conflicts with the norm.

**The `danger` and Pro tints need a decision.** Today `danger` rows get
`dangerCont` background + `danger` tint, and the Sparkle icon gets
`proCont` + `pro`. With the container gone the background is gone; keep the
**tint** (`danger` / `pro` on a bare icon) and drop the container. Semantic
colour survives, decoration does not.

Exit check: every settings screen renders flat rows with indented dividers, no
divider under the last row of a group, and the group titles are 22sp `primary`.
`:feature:settings` unit tests green. Verify at `fontScale = 2.0` that the
divider indent collapses with the icon rather than floating.

---

## 4. Slice 3 — Home

`RecentDocumentsSection.kt:65-71` hand-rolls `sectionTitle` / `textSub` and a
`Spacer(space12)`. Replace with `BeamSectionHeader`.

The mapping is clean: the section already takes `showViewAll` (`:53`) and
`onViewAllClick` (`:55`) and renders the affordance itself at `:101`. Those move
onto the component's `actionText` / `onActionClick`, and the local rendering goes
away. Callers in `HomeDashboardContent.kt:155,204` keep their current parameters.

Remove the unused `BeamSectionHeader` import at `DocumentsScreen.kt:45` if that
screen still does not need it after this slice.

Document rows themselves stay cards (audit §5 escape) — this slice touches the
header only.

---

## 5. Slice 4 — Reminders (implemented)

`DocumentRemindersScreen.kt:204-220` (`ReminderGroupSection`) uses
`MaterialTheme.typography.titleSmall` / `onSurface` directly. Swap the header for
`BeamSectionHeader`.

The rows below it are `ReminderListRow` (`ReminderListRow.kt:36`), and they **are
carded** — `Surface` + `RoundedCornerShape(BeamRadius.lg)` — so this slice also
flattens them and adds the `last`-driven divider. Checked, not assumed.

`ReminderListRow` is the component cleanup slice 1 rescued from a dead file, so
it has exactly one consumer; converting it is contained.

---

## 6. Slice 5 — Folder hub

Two headers, different altitudes, and they must not converge:

- `FolderHubRootGroupHeader` (`FolderHubHeaders.kt:178-195`) is a real section
  header → `BeamSectionHeader`. It currently sets `textSub` and a `heading()`
  semantics modifier; keep the semantics, drop the colour override.
- `FolderHubSheetSectionTitle` is a *sub*-label inside a bottom sheet, not a
  screen section. It stays small. Under the norm a sheet is not a screen, so the
  22sp header would be wrong there — leave it on `caption` and record that as a
  deliberate exception.

`FolderHubHeaders.kt:70` and `:165` use `cardTitle` for folder rows; those are
card-altitude and out of scope.

---

## 7. Slice 6 — Detail

`DetailSmartSuggestionSection.kt` uses `BeamRadius.compactAction` (10dp) plus a
`BorderStroke` at `:88` and `:168` for what is conceptually a row. Collapse onto
the norm: flat, divider, no border. This is the last of the five competing radii
the audit found.

It already draws a `HorizontalDivider` at `:342` using `palette.borderSoft` —
retint to `palette.divider` for consistency with slice 2. The `RoundedCornerShape`
uses at `:270` (sheet top), `:328`, `:415` and `:446` (pill) are sheet and chip
altitude, not rows; leave them to Phase C slice 12.

---

## 8. Slice 7 — Retire `sectionTitle`

With every real section header on `BeamSectionHeader`, the old token has only its
two non-section consumers left:

- `FolderHubFilterSheet.kt:111` → `BeamType.cardTitle`. A sheet title is
  card-altitude; at `titleMedium` (16sp SemiBold) it is one point off what it
  renders today, so the visual change is negligible.
- `PaywallScreen.kt:375` → `BeamType.cardTitle`, same reasoning.

Then delete `BeamType.sectionTitle`. One token per role, no aliasing.

Exit check: `grep -rn "BeamType.sectionTitle" --include=*.kt` returns nothing.

---

## 9. Sequencing and safety

Slices 1 → 2 → 7 are the spine; 3–6 are independent of each other and can land in
any order once 1 is in. Slice 7 must come last — it depends on 3 and 5 having
freed the section-header consumers.

Ship slice 2 alone and look at it on a device before starting 3–6. It is the
largest surface, it carries every hard case (font scale, danger tint, Pro tint,
stacked trailing controls), and if the norm is going to feel wrong anywhere it
will feel wrong there first. Everything after it is repetition.

Do **not** batch slice 2 with anything else. Fifteen row call sites changing
shape at once is already the biggest visual diff in this plan.

---

## 10. What this plan does not do

- No new tokens beyond `BeamType.sectionHeader`. The audit's verdict stands: the
  token layer was never the problem.
- No change to document rows, `SettingsProCard` or `ThemePreviewCard` — the three
  deliberate card escapes.
- No change to `MOCKUP_PROMPT.md`'s Settings mockup as a *target*; the mockup was
  accepted, and slice 2 is the implementation of it.
- `MOCKUP_PROMPT_HOME.md` describes a Home screen that does not exist and must be
  corrected or deleted before slice 3 — do not build from it.
