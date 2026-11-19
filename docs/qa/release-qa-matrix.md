# BeamDocs Release QA Matrix

Owner: release QA / Codex.

Purpose: make the final BeamDocs visual, workflow and trust pass repeatable
after the main screens stabilize. This matrix is a gate checklist, not a design
brief and not a request to change product behavior.

Use together with:

- `BeamDocs_Project_Memory.md` for current product baseline and open release
  follow-ups.
- `BeamDocs_UI_System.md` for layout, typography, large-font and component
  expectations.
- `BeamDocs_App_Flow.md` for workflow contracts.
- `BeamDocs_Security_Privacy_Architecture.md` for App Lock, backup/restore,
  share/export and privacy boundaries.
- `docs/codex/COMMANDS.md` for build and device commands.

## Scope

This pass verifies the stable app. It must not introduce new routes, billing
rules, storage behavior, OCR scheduling, signing behavior or privacy boundary
changes. Bugs found during the pass should become small follow-up fixes with
their own verification.

Do not commit generated screenshots, XML dumps, videos, database exports,
device bugreports or local `qa/` folders unless Rafael explicitly asks for a
specific artifact.

## Required Axes

Run the matrix on a real phone or emulator that can represent a narrow phone:

| Axis | Required values | Notes |
| --- | --- | --- |
| Theme | Light, dark | Prefer in-app setting. Android system theme is acceptable when it drives the app setting. |
| Language | Polish, German | English is optional unless release copy changed. |
| Width | 360dp-class phone | Use a native 360dp device, emulator profile, or temporary `adb shell wm size` override. Restore afterward. |
| Font scale | 1.0, 1.5, 2.0 | Restore to 1.0 after QA. |
| Navigation | Gesture or 3-button | Use the release-default device mode; repeat only if bottom chrome looks risky. |

Minimum coverage is not the full Cartesian product for every screen. Use the
screen matrix below: every screen needs light/dark and PL/DE at 1.0; layout-
sensitive screens also need PL/DE at 1.5 and 2.0 on the 360dp-class width.

## Setup Checklist

- [ ] Pull/build the exact candidate commit.
- [ ] Confirm no unrelated local changes are part of the QA evidence.
- [ ] Install a debug or release-candidate build appropriate for the gate.
- [ ] Seed one empty-library state and one populated-library state.
- [ ] Seed at least: one unfiled document, one foldered document, one favorite,
      one OCR-ready document, one OCR-pending/failed-or-retryable state where
      practical, one signed-copy candidate and one document-limit/paywall
      scenario.
- [ ] When App Lock / `FLAG_SECURE` blanks a screenshot, decide deliberately.
      The screenshot permission is a normal user setting (Settings, guarded by a
      consent dialog) and works in release too - it is **not** gated on a
      debuggable build. Turning it on changes the thing under test, so: leave it
      off for the trust and privacy rows, turn it on only for the visual pass,
      and turn it off again before finishing. Never record a screenshots-on run
      as the shipping default.
      For agent-driven passes, prefer `adb shell uiautomator dump` over
      `screencap`: it reads the real view tree, is unaffected by `FLAG_SECURE`,
      and needs no toggle at all.
- [ ] Keep all test documents synthetic or non-sensitive.

Useful device commands:

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"
& "$env:ANDROID_HOME\platform-tools\adb.exe" devices
& "$env:ANDROID_HOME\platform-tools\adb.exe" shell wm size
& "$env:ANDROID_HOME\platform-tools\adb.exe" shell wm density
& "$env:ANDROID_HOME\platform-tools\adb.exe" shell settings get system font_scale
& "$env:ANDROID_HOME\platform-tools\adb.exe" shell settings put system font_scale 1.5
& "$env:ANDROID_HOME\platform-tools\adb.exe" shell settings put system font_scale 2.0
& "$env:ANDROID_HOME\platform-tools\adb.exe" shell settings put system font_scale 1.0
```

If using `wm size` or `wm density`, record the original values first and reset
them after QA:

```powershell
& "$env:ANDROID_HOME\platform-tools\adb.exe" shell wm size reset
& "$env:ANDROID_HOME\platform-tools\adb.exe" shell wm density reset
```

## Screen Matrix

Mark each row with `PASS`, `FAIL`, `BLOCKED` or `DEFERRED`. A `DEFERRED` row
needs a concrete reason and owner.

| Surface | States | Required checks |
| --- | --- | --- |
| Start | Empty library, populated library | Primary scan action is obvious; import remains discoverable; document cards use shared rhythm; bottom shell has no clipping at PL/DE 1.5/2.0. |
| Foldery | Root folders, unfiled entry, reminders widget when seeded | Search/filter/sort controls align with Start; folder rows do not collide with options; bottom shell stays consistent. |
| Ulubione | Empty favorites, populated favorites | Favorite state is clear and local; cards match Start/Foldery; search and multi-select entry remain usable. |
| Search | Active query, no results, populated results | Header/search action fits; reset/recovery path is visible; result cards match the shared document-card contract. |
| PostScanReview | Fresh scan, PDF import, Free-at-limit path, discard confirmation | Preview appears before decisions; sticky Save is reachable; quick actions do not compete with Save; discard cleanup copy is clear. |
| Detail / OCR | OCR collapsed, half/expanded, pending/failed/retry where practical | PDF workspace is primary; OCR panel motion and Back behavior work; copy/share/retry actions remain reachable at large font. |
| Paywall | Document-limit source, Settings/source smoke where available | Free/Pro boundary copy is honest; CTA/sticky area does not cover content; release build does not unlock Pro through fake paths. |
| Sign | First-time signature, saved signature, save signed copy | Preview and placement controls remain usable; Save signed copy is reachable; original document is not overwritten. |
| Settings | Appearance, language, privacy, signature row, data/backup entry | Rows stack safely for German; no duplicate Pro upsell for Pro state; backup/App Lock entries use privacy-safe copy. |
| Backup / Restore | Manual backup smoke, restore preview smoke, wrong password/tamper where practical | User-chosen destination is clear; failures are recoverable; no raw paths, URIs, passwords or technical exceptions appear. |
| App Lock | Enable, background/resume, timeout/deep-link smoke, recents/screenshot behavior | Content is hidden while locked; trusted Settings external return does not relock unexpectedly; QA screenshot bypass is debug-only. |

## Trust And Privacy Checks

Run these checks during the relevant screen rows:

- [ ] No UI error shows raw file paths, SAF URIs, exception messages, OCR text,
      entity values, signature data or backup password material.
- [ ] Share/open/print/export errors say whether the original document remains
      unchanged when relevant.
- [ ] Backup/restore copy explains the user-selected destination and does not
      imply BeamDocs cloud sync.
- [ ] OCR and Smart copy says local/on-device processing where useful and does
      not overclaim confidence.
- [ ] Destructive actions are visually separated and require explicit
      confirmation or an established undo path.
- [ ] Debug screenshot and Pro QA overrides are unavailable in release builds.

## Target SDK Behavior Changes

`targetSdk` is 36 (Android 16). One row per behavior change that applies when
an app targets API 36, from
https://developer.android.com/about/versions/16/behavior-changes-16. Check on
an Android 16+ emulator or device; an older device cannot show these
behaviors. When `targetSdk` moves again, replace this table with the new
level's list.

| Change | BeamDocs exposure | Check |
| --- | --- | --- |
| Edge-to-edge opt-out removed | `MainActivity` calls `enableEdgeToEdge()`; no `windowOptOutEdgeToEdgeEnforcement` | Every screen row: top/bottom chrome, sticky Save, sheets and full-screen dialogs (signature drawing) clear the status and navigation bars in gesture and 3-button mode. |
| Predictive Back on by default; `onBackPressed` and `KEYCODE_BACK` no longer delivered | `enableOnBackInvokedCallback="true"` already; Back uses the AndroidX dispatcher, Detail uses `PredictiveBackHandler`; no `onBackPressed` override | Real Back gesture in Detail: a cancelled gesture keeps the document open, a completed one goes back once, with a dialog open only the dialog closes. App Lock: Back does not reveal the locked document. |
| `elegantTextHeight` ignored | Not used; Compose text only | Not applicable. |
| Fixed-rate scheduling runs at most one missed execution | No `scheduleAtFixedRate`; reminders, OCR and backup use WorkManager | Not applicable. |
| Orientation, resizability and aspect-ratio limits ignored on `sw600dp`+ | BeamDocs declares no `screenOrientation`, `resizeableActivity` or aspect-ratio attributes. The merged manifest's only one is ML Kit's `GmsDocumentScanningDelegateActivity` (`portrait`), which is now ignored on `sw600dp`+ | Resize to an `sw600dp`+ window with a document open: state survives and Detail actions stay reachable. On `sw600dp`+, a scan started from the scanner still returns its result. |
| Health permissions (`BODY_SENSORS` → `android.permissions.health`) | No health or sensor APIs | Not applicable. |
| Bluetooth bond-loss intents and `CompanionDeviceManager.removeBond` | No Bluetooth APIs | Not applicable. |
| `MediaStore.getVersion()` unique per app | Not called | Not applicable. |
| Safer Intents (`intentMatchingFlags`) | Opt-in; not set | Not applicable until BeamDocs opts in. Exported components are the launcher activity plus library components (WorkManager, profile installer); there is no share-in or open-with filter. |
| GPU syscall filtering (Mali IOCTLs) | Not target-gated; no direct GPU IOCTLs | Not applicable. |
| Local network permission | Opt-in phase; `INTERNET` and `ACCESS_NETWORK_STATE` are removed from the merged manifest | Not applicable while the merged release manifest has no `INTERNET` (`aapt2 dump badging` on the release APK). |
| App-owned photos pre-selected in the photo picker | Applies to `READ_MEDIA_*` requests; BeamDocs requests no media permission | Not applicable. Image import through the system picker still works. |

## Release Build Gate

Before treating the matrix as release-ready, run or explicitly defer:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode release
```

Its step "preserved .bdbak restore suite" runs `PreservedBdbak*` in
`:data:backup` (every preserved archive restores, directory guard); the device
half, `PreservedBdbakRestoreDeviceTest`, runs on an emulator with
`ANDROID_SERIAL` set.

The uninstall and second-device proof (BK4) is a manual release step on two
emulators, never a physical device: `scripts/bdbak_uninstall_proof.sh` exports
a full DQ10 library on `BeamDocs_D0`, uninstalls, reinstalls and restores it
there, then restores the same archive on `BeamDocs_D1`; both must equal the
fingerprint taken before the export (`docs/codex/COMMANDS.md` -> `.bdbak`
Uninstall Proof). It runs once per release build and after any change to
`.bdbak` export, restore or the archived data set.

When release assembly is too expensive for a visual-only precheck, run the
standard UI/code gate first and record why the release gate is deferred:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode ui
```

### Release-only behavior

Two things differ between debug and release, and **no automated test covers
either difference**. Both must be checked on a minified release build; a debug
build cannot show them.

- [ ] **Document type classification falls back to the no-op.** The LiteRT model
      is `debugImplementation` only, and `app/src/release/.../DocumentTypeModelBindingModule.kt`
      binds `NoOpDocumentTypeModelClassifier` instead.
      Expect **no user-visible difference**. `modelSignal` is shadow-only: it
      reaches `DocumentUnderstandingResult` and the telemetry, and it never
      touches `selected.type`, `nameDecision`, `recognition` or `confidence`.
      Final decisions are rule-based in both variants. So confirm the negative:
      Smart suggestions still appear, nothing crashes, and no suggestion is
      *worse* than the debug build's.
      A suggestion offering no folder is not evidence of degradation - check
      whether any folder exists first.
- [ ] **`SCAN_PDF_OPTIMIZATION_ENABLED` is hardcoded `false`** in release.
      Confirm scan, review and save still produce a correct PDF.
      Note what this does **not** prove: the policy is
      `BuildConfig.DEBUG && BuildConfig.SCAN_PDF_OPTIMIZATION_ENABLED`, and the
      Gradle property `beamdocs.scanPdfOptimizationEnabled` defaults to `false`,
      so an ordinary debug build takes the same branch. The two builds only
      diverge here when someone passes
      `-Pbeamdocs.scanPdfOptimizationEnabled=true`.

Also confirm the shrinker did not remove something only release uses: run one
full scan → review → save → open in Detail → sign → share pass on the minified
build. R8 failures show up as a `ClassNotFoundException` or a silently missing
feature, not as a build error.

## Result Template

Copy this into the QA note, PR, release issue or project memory entry:

```text
Candidate:
Device:
Android version:
Screen width / density:
Build type:
Themes checked:
Languages checked:
Font scales checked:

Passed:
-

Failed:
-

Blocked / deferred:
-

Privacy notes:
-

Artifacts:
- Local only unless explicitly committed.

Restored device settings:
- font_scale:
- wm size/density:
```

## Exit Criteria

- [ ] Every required screen row is marked `PASS` or has a scoped follow-up.
- [ ] PL/DE at 1.5 and 2.0 font scale were checked on all layout-sensitive rows.
- [ ] Light and dark were checked for Start, Foldery, Ulubione, Search, Detail,
      Paywall, Sign and Settings.
- [ ] Backup/App Lock smoke was completed or blocked with a concrete reason.
- [ ] Release build gate passed or is explicitly deferred by Rafael.
- [ ] Both release-only behaviors were checked on a minified build, or the
      deferral names which one was skipped.
- [ ] Every Target SDK Behavior Changes row was checked on Android 16+ or is
      marked not applicable.
- [ ] Device overrides were restored.
- [ ] Follow-up fixes are tracked separately from the matrix result.
