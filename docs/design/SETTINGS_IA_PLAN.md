# BeamDocs — Settings information architecture and copy

Revised 2026-08-13 after a code-assisted audit of the original draft, then again
after review. Changes against that draft are marked **[REVISED]**, newly
required work **[NEW]**, and work moved to a separate plan **[MOVED OUT]**.
Decisions closed in review are marked **[DECIDED]**.

## Summary

Reorganize the Settings information architecture, remove inconsistent titles and
descriptions, surface the state of each setting, and move App Lock to the root
screen. No navigation routes, data model, billing, or backup behavior change.

The duplicate `Backup folder` row is already fixed in `6bd229cf` and is only a
regression check here, not work.

Branch: `codex/settings-ia`.

## Status — closed 2026-08-18

All seven slices have landed. The plan is finished; what remains is device QA,
which is listed per slice and gates nothing in code.

| Slice | Commit | Landed |
|---|---|---|
| 0 App version from BuildConfig | `e996ed15` | 2026-08-13 |
| 1 Section reorganization | `5a25d32a` | 2026-08-13 |
| 2 App Lock on the root screen | `be74c19f` | 2026-08-13 |
| 3 Stateful subtitles and copy | `7f51aee4` | 2026-08-13 |
| 4 Backup screen and the advanced section | `757a384a` | 2026-08-13 |
| 5 Privacy rows, debug toggles, footer | `81ad4e29` | 2026-08-13 |
| 6 Copy contracts and final verification | `392c3a90` | 2026-08-13 |

Three follow-ups landed on the same branch after the numbered slices and belong
to this IA even though the plan never sliced them: `a6aed60f` dropped the import
PDF row, `4d308483` flattened the premium screen, and `01e4a3b2` persisted the
screenshot consent behind its confirmation dialog.

**Slice 6 outcome.** All four automated contracts are in place, split across the
two test classes by what they own rather than in one new file:
`SettingsCopyContractTest` pins the absent `1.0.0` and `build ` literals, the
locale coverage of the App Lock, signature-state, Debug/QA and footer keys, and
the formatted build number; `BackupSettingsCopyContractTest` pins the Advanced
section label across all eight locales and asserts the PDF copies title does not
prefix it. Verified 2026-08-18: `:feature:settings:testDebugUnitTest`,
`:app:testDebugUnitTest` and `:app:compileDebugKotlin` all pass.

**Not run:** the manual QA list at the end of Slice 6 — PL/DE, 150%/200% font
scale, Free and Pro, the debug QA toggles, the three App Lock states, TalkBack
and the backup regression pass. No device was available. Nothing in the branch
depends on it, but the copy and layout claims of slices 1-5 are unverified on a
real screen.

**Unblocks** slice 11 of `ARCHITECTURE_REVISION_PLAN.md`, which was held while
this plan was in flight on the same branch.

Every slice:

1. implementation,
2. targeted compile/test,
3. `git diff --check`,
4. scoped diff review,
5. commit of that slice's files only — stage and commit explicitly so unrelated
   working-tree changes are provably untouched.

The branch merges as a whole. New string keys are translated in the slice that
introduces them, so no slice leaves seven locales showing English. **[REVISED]**

## Slice order

**[REVISED]** — the version fix moved to the front (one line, visible in
release, no dependency on anything else), and the reminder recovery flow left
this plan entirely.

```
Slice 0  App version from BuildConfig
Slice 1  Section reorganization, no behavior change
Slice 2  App Lock on the root screen, Privacy screen becomes informational
Slice 3  Stateful subtitles and copy rules
Slice 4  Backup screen: section rank, screen title, "Advanced"
Slice 5  Informational rows, Debug/QA section, footer
Slice 6  Copy contracts and final verification
```

---

## Slice 0 — App version from BuildConfig **[NEW]**

`SettingsScreen.kt:418-421` hardcodes `"1.0.0"` and `"build 142"`.
`app/build.gradle.kts:22-23` declares `versionCode = 1`, `versionName = "1.0.0"`
— the build number shown in the UI corresponds to nothing, and the version name
will drift on the first release bump.

Decision: **inject, do not thread through the route.** `SettingsRoute` already
takes fifteen parameters; adding two more makes an already heavy signature
worse, and the app version is not UI state. **[NEW]**

**[DECIDED]** Module boundary: the contract lives in **`core:platform`**.
`feature:settings` already depends on it (`feature/settings/build.gradle.kts:13`)
and it already hosts exactly this kind of platform-value contract
(`core/platform/.../StringResourceProvider.kt`). No new module dependency.

- `core:platform` declares `AppVersionInfo(versionName: String, versionCode: Int)`.
- `app` provides it through Hilt from
  `com.rafaelpaula.beamdocs.BuildConfig` — the only module that can read it.
- `SettingsViewModel` injects the contract and exposes it; the About row renders
  the real values.
- The ViewModel test uses a fake `AppVersionInfo`.

Acceptance:

- the About row matches `BuildConfig` after a version bump with no code change;
- no literal `build ` or `1.0.0` remains in `SettingsScreen.kt`.

---

## Slice 1 — Section reorganization

**[REVISED]** — this slice moves the **existing** App Lock entry row into the
new section unchanged. The switch arrives in Slice 2. Without this split, Slice 1
has no independently verifiable end state.

Target section order:

1. Documents
2. Privacy & Security
3. Data & Backup
4. Appearance
5. About

Membership:

- `Documents`: Smart naming, My Signature. **[REVISED]** The `Import PDF` row was
  dropped after the branch shipped: import already has its entry points on Home
  (top bar, dashboard, empty state), and Settings is not an action surface.
- `Privacy & Security`: the current `Document protection` navigation row
  (unchanged in this slice).
- `Data & Backup`: its own root section, no longer nested under Documents.
- **[DECIDED]** `Free & Pro` is **state-dependent**, not simply moved:
  - **Free**: the Pro card at the top is the only entry point to Pro
    information and upgrade. No `Free & Pro` row anywhere. Two entries to the
    same subject in one scroll is the defect being fixed — moving the row to
    `About` would preserve it, only further down.
  - **Pro**: the card is gone (`if (!isPro)`), so `About` carries an
    informational `Free & Pro` row showing the active status.
  - The row is therefore governed by `isPro`, replacing the current
    `subtitle = … .takeIf { isPro }` workaround in `SettingsScreen.kt:351`,
    which hid the subtitle but kept the duplicate row.
- The Pro card stays at the top of Settings for Free users.
- No `Reminders` section. Reminders remain owned by Folders/Detail per
  `BeamDocs_App_Flow.md`.
- Routes `SETTINGS_PRIVACY`, `SETTINGS_BACKUP`, `SETTINGS_SIGNATURE` unchanged.

**[NEW]** Divider bookkeeping: `GroupedSettingsRow(last = …)` is positional. Every
section whose membership changes needs its `last` flag re-checked. This is the
usual source of dangling dividers after a regroup.

Acceptance:

- a user looking for backup finds it outside the Documents section;
- Free users see one entry point to Pro information, not two;
- Signature stays a document tool and stays in Documents;
- no section ends with a divider;
- no behavior change — only row placement.

---

## Slice 2 — App Lock on the root screen

App Lock is the only actually adjustable setting in the current Privacy screen,
and it sits below the fold between three paragraphs of informational text. The
entry row subtitle (`privacy_summary_desc`, "How BeamDocs stores and processes
your documents") describes documentation, not a security control.

Changes:

- App Lock becomes the first row in `Privacy & Security` on the root screen,
  showing `On` / `Off` plus a switch.
- Enabling still: checks that the device has a credential configured, launches
  the system credential confirmation, and persists only on success.
- **[DECIDED]** Disabling stays immediate, with no re-authentication. Reaching
  Settings already requires an unlocked device, and
  `BeamDocs_Security_Privacy_Architecture.md` defines App Lock as "a UX/security
  gate, not encryption" — an attacker holding an unlocked device can already
  open every document, so a credential prompt on disable adds friction without
  closing a threat. This decision is recorded in
  `BeamDocs_Security_Privacy_Architecture.md` as part of this slice, since App
  Lock behavior is a protected area and the move to the root screen reduces the
  action from two taps to one.
- The Privacy screen becomes informational: the App Lock switch is removed, the
  local storage / no cloud / sharing content stays.
- Entry row title and screen title are unified as `Privacy & Security`.
- The informational screen gets its own header, e.g.
  `How BeamDocs protects your data`.

### UI contracts

- `SettingsRoute` / `SettingsScreen` take the App Lock state and change callback.
- The credential `ActivityResult` handling moves from `SettingsPrivacyRoute` to
  the root Settings route.
- `SettingsPrivacyRoute` stops taking `onAppLockConfirmed`.
- **[NEW]** `SettingsRoute` takes `onAppLockConfirmed`, and `AppDestinations`
  wires it into the `Routes.SETTINGS` composable.

**[NEW]** Why that last point is load-bearing: in
`app/src/main/java/com/rafaelpaula/beamdocs/navigation/AppDestinations.kt:803-806`
the callback is currently wired **only** to `Routes.SETTINGS_PRIVACY`, and in
`NavGraph.kt:767` it resolves to `appLockViewModel.onUnlockSucceeded()` — so
confirming the credential while enabling the lock also marks the session as
unlocked. If the callback is not carried over to `Routes.SETTINGS`, a user who
enables App Lock is locked out on the next return from background, immediately
after having authenticated. It reads as an App Lock bug, not a Settings bug.

### Two lifecycle cases that must not be confused **[REVISED]**

An earlier draft of this plan carried a test line reading "enabled, then
background and return — the app must not lock". That is wrong as written and
contradicts the security policy. The two cases are distinct:

1. **Returning from the system credential dialog while enabling App Lock** — the
   gate must not appear. The app did background, but the user authenticated
   moments earlier, and the enable flow itself caused the backgrounding.
2. **A real minimize-and-return after App Lock is on** — the gate must appear
   immediately, per `BeamDocs_Security_Privacy_Architecture.md:315-317`:
   "real app backgrounding still locks immediately under the current
   zero-timeout App Lock policy".

Case 1 works today on the Privacy screen because `onAppLockConfirmed` resolves to
`appLockViewModel.onUnlockSucceeded()` (`NavGraph.kt:767`), which sets
`isLocked = false`, refreshes `lastUnlockedAtMillis` and — the load-bearing part
— clears `lastBackgroundedAtMillis`
(`app/.../core/security/AppLockViewModel.kt:81-87`). Without that clear, the
stale background timestamp from the credential dialog is evaluated against the
zero-timeout policy the moment `appLockEnabled` flips to `true`.

That is why carrying `onAppLockConfirmed` to `Routes.SETTINGS` is not cosmetic
plumbing: it is what separates case 1 from case 2.

`onTrustedExternalActivityStarted` is the adjacent, one-shot mechanism used for
Settings' external activities (privacy policy, Play Store). It is **not** a
substitute here — the credential dialog is part of an authentication flow whose
success signal is the `ActivityResult`, not a trusted-return marker.

### Tests

- enabling after a correct credential persists `true`;
- cancelling the credential prompt does not enable App Lock;
- a device with no lock configured shows the existing message;
- disabling persists `false`;
- the state is correct on re-entering Settings;
- **[REVISED]** returning from the credential dialog during enabling does not
  show the lock gate (case 1);
- **[NEW]** a real background/foreground cycle after enabling does show the lock
  gate immediately (case 2) — this is the regression guard for the fix above,
  and asserting only case 1 would let a bypass through.

---

## Slice 3 — Stateful subtitles and copy

Three different subtitle semantics currently coexist on one screen: current
value (Theme, Language, Smart naming), static description (Import PDF, My
Signature, Data & Backup), and nothing at all (`Free & Pro` in the Free state,
`.takeIf { isPro }`). The list cannot be scanned for what is configured.

Subtitles:

- Theme, Language, Smart naming — stay as current value.
- App Lock — `On` / `Off`.
- My Signature — `Signature saved` / `No signature saved`.
- Data & Backup — describes encrypted recovery and PDF copies.
- Free & Pro — Pro state only (the row does not exist for Free, see Slice 1);
  shows that Pro is active. **[REVISED]**
- Stateless rows keep a feature description and do not pretend to be a setting.

**[NEW]** The signature subtitle must not pull `signatureSettingsState` into the
root screen — that state runs `LoadSavedSignatureBitmapUseCase`, and entering
Settings must not decode the signature bitmap. Expose a lightweight boolean flow
instead.

Copy rules:

- sentence case **following each language's own convention** — German keeps its
  capitalized nouns; "sentence case everywhere" would be a wrong instruction for
  the DE strings **[REVISED]**;
- no trailing period on short Settings subtitles;
- one consistent title style;
- the Pro card and the Free & Pro row do not repeat the same sentence;
- `settings_data_backup_desc` ("Backups and data recovery") is rewritten — it
  currently restates its own title and carries no information.

---

## Slice 4 — Backup screen and the advanced section

Changes:

- The shared folder stays rendered once, in the `Backup BeamDocs` section
  (already true after `6bd229cf` — regression check only).
- PDF copies stay visible but rank lower visually.
- **[DECIDED]** `Advanced:` is not part of the localized feature title, in any
  form. The feature title is `PDF copies to folder`; a separate, quieter
  `Advanced` section label carries the rank. A review suggestion to keep
  `Advanced: PDF copies` as the section name is rejected — it reintroduces
  exactly the prefix this item exists to remove, and the prefix does not survive
  translation word order in PL/DE.
- The section is not collapsed by default — the feature must stay findable.
- `Backup BeamDocs` keeps its `Recommended` marker.

### Titles: no change needed **[REVISED]**

A review point asked to "pick one pair" for the entry label and the screen
title. Checked against the code: the root row and the top bar already share the
same key, `R.string.settings_data_backup` ("Data & Backup") —
`SettingsScreen.kt:363` and `BackupSettingsScreen.kt:163`. **This pair is already
consistent and no title work is required.**

The residual, much weaker issue is that the screen's primary *section* is called
`Backup BeamDocs` while the entry says `Data & Backup`, so the entry name is not
echoed anywhere in the content. That is not the Privacy-style defect, where the
entry label and the screen title were two different words. Left as-is: renaming
the section would cost the `Backup BeamDocs` product name, which
`backup_beamdocs_recommended` and the whole encrypted-backup vocabulary depend
on.

Acceptance:

- the folder is unambiguously shared by both copy types;
- a user does not read PDF copies as a second full backup;
- there is no second change-folder action;
- no localized title contains an `Advanced` prefix.

---

## Slice 5 — Privacy rows, debug toggles, footer

Changes:

- Informational rows on the Privacy screen get a non-clickable variant: no
  ripple, no `Role.Button`, no chevron, with large-font and TalkBack support
  preserved. Today they are the same `GroupedSettingsRow` as navigation rows,
  and with `forceExpandedText = true` the chevron is suppressed anyway
  (`SettingsSharedComponents.kt:222-224`), so nothing distinguishes content from
  control.
- The Privacy intro is shortened so it stops repeating the Local storage and
  No cloud sections.
- Debug toggles `Allow screenshots` and `Enable Pro access` stay out of release
  builds entirely, and in debug builds move to their own `Debug / QA` section
  instead of `Privacy & Security`.
- **[NEW]** The `showAnyQaToggle` / `last = !showAnyQaToggle` conditional in
  `SettingsScreen.kt:377` is deleted, not carried over — once the toggles live
  in their own section, the Privacy section's `last` flag is unconditional.
- The footer gets one full localized string instead of the runtime
  concatenation in `SettingsSharedComponents.kt:388`
  (`privacy_local_only + " - " + privacy_no_cloud`), which produces calques in
  PL/DE and has a non-localizable separator.

No new libraries, no new global design system.

---

## Slice 6 — Copy contracts and final verification

**[REVISED]** — the original Slice 7 (localization) is folded into the slices
that introduce each key, and its contracts land here. Several of the proposed
contracts were not expressible as string assertions and move to manual QA.

### Automated contracts

Following the existing `BackupSettingsCopyContractTest` precedent:

- no literal `build ` in Settings sources;
- no hardcoded `1.0.0`;
- the PDF copies title does not start with `Advanced`;
- every new key is present in all eight active locales (en, de, es, fr, it, nl,
  pl, pt) in `core/ui`.

Existing key names are not renamed. New keys cover only: App Lock state, saved
signature state, the Debug / QA section, the Advanced section label, and the
full footer sentence.

Locales under `app/src/main/res` are not removed by this plan; the active
`core/ui` resources used by Settings are the ones updated.

### Verification

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"; $env:ANDROID_SDK_ROOT=$env:ANDROID_HOME
.\gradlew.bat :feature:settings:testDebugUnitTest :app:testDebugUnitTest --console=plain
.\gradlew.bat :app:compileDebugKotlin --console=plain
git diff --check
git status --short
```

Or `powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1`.

Manual:

- Settings in Polish and German;
- font scale 100%, 150%, 200%;
- Free and Pro;
- debug build with the QA toggles;
- App Lock enabled, disabled, and with no device credential;
- **App Lock: returning from the credential dialog while enabling shows no gate;
  a real minimize-and-return afterwards locks immediately** **[REVISED]**;
- signature saved and not saved;
- backup with and without a selected folder;
- TalkBack on App Lock, Privacy, and Data & Backup;
- no regression in existing backup and restore;
- no section ends with a dangling divider.

---

## Moved out of this plan **[MOVED OUT]**

**Reminder notification recovery flow.** The original Slice 6 covered: checking
`POST_NOTIFICATIONS`, app-level notification availability, and the
`document_reminders` channel state; keeping the reminder saved regardless; and
adding an `Enable notifications` snackbar action opening
`ACTION_APP_NOTIFICATION_SETTINGS`.

The problem it describes is real and confirmed in code — today
`notificationsEnabled` is computed from `POST_NOTIFICATIONS` alone
(`DocumentDetailOverlays.kt:179-184`, `PostScanReviewScreen.kt:337`), the app
and channel states are never consulted, and `reminder_saved_notifications_off`
is shown with no recovery action.

It does not belong in this plan: different domain (notification semantics, a
protected area), different modules (`feature/document`, `feature/postscan`,
`app/.../DocumentReminderWorker.kt`), and the only slice here carrying real
logic risk. Bundling it makes the branch unreviewable and blocks finished copy
work if the recovery flow turns out to be contentious.

It gets its own plan and its own branch —
`docs/design/NOTIFICATION_RECOVERY_PLAN.md` **[NEW]** — including
`:feature:document:testDebugUnitTest` in verification.

---

## Open decisions

None. All four decisions raised in review are closed in place: App Lock
disable behavior (Slice 2), the Backup title pair (Slice 4), the `Free & Pro`
entry point (Slice 1), and the `AppVersionInfo` module boundary (Slice 0).
**[DECIDED]**

## Assumptions

- The duplicate `Backup folder` row is closed and serves only as a regression
  check.
- No separate reminders category in Settings.
- No navigation route or data model changes.
- App Lock stays backed by the device credential, keeps the current zero-timeout
  policy, and stays disableable without re-authentication.
- PDF copies stay visible as an advanced feature, not hidden by default.
- No external dependencies added.
