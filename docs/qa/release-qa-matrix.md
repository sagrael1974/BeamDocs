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

## Real Phone Or Emulator

Decided 2026-11-22 (Rafael): what needs real hardware is tested on a real
phone. Everything else runs on the synthetic emulators, because they can be
wiped, reinstalled and seeded without risk.

| Check | Where | Why |
| --- | --- | --- |
| Camera scan (ML Kit document scanner), focus, low light, glare | Real phone | An emulator camera is a virtual scene; edge detection and image quality cannot be judged there. |
| Import through the system picker from real providers (Downloads, OEM file manager, cloud-drive provider) | Real phone | OEM and Google SAF providers differ from the emulator's. |
| Share, open-with and print into real apps; the received file still carries the signature | Real phone | The receiving app must be the real one. |
| App Lock unlock through the system device-credential screen (fingerprint or PIN), background/resume, recents | Real phone | Real sensor and OEM lock-screen behavior. |
| Reminders and background OCR/backup under doze and OEM battery limits (Xiaomi, Samsung) | Real phone | OEM background killing does not exist on an AOSP emulator. |
| Large PDF, many pages, OCR time, memory, heat on a mid-range phone | Real phone | Emulator speed says nothing about a real CPU. |
| Fresh install, upgrade from the previous release, schema migration, uninstall/restore (`.bdbak` proof) | Emulator (`BeamDocs_D0`, `BeamDocs_D1`) | Needs uninstall and wiping data. |
| Interrupted save or OCR (process killed mid-write) | Emulator | `adb root`, then `adb shell kill -9 <pid>` during the save. `am force-stop` is a different scenario: it also cancels scheduled work. |
| Target SDK behavior rows, layout axes (width, font scale, PL/DE, themes) | Emulator first, then one pass on a real phone | Deterministic and repeatable. |

Real-phone rules:

- Rafael's daily phone holds private documents and the App Lock Keystore key.
  Never uninstall the app, clear its data or run destructive steps there. Use
  synthetic documents created for the test and delete only those.
- Destructive steps on a physical device run only on a phone confirmed to hold
  no private BeamDocs data.
- Cover both ends of the supported range: one phone at the low end of the API
  range (minSdk 29-30) and one recent Android. Name the device, Android version
  and OEM skin in the result.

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

**Not built yet: instrumented smoke on `BeamDocs_D0` (maintainability plan
Q3).** Build it shortly before the release, then run it here: a small
androidTest suite on the synthetic emulator (never a physical device) for a
fresh install at the current schema, migration on a populated database with
its refusal of non-empty transitional data, the deletion transaction, a
`.bdbak` round trip and scan-save. Before scoping it, re-check each item
against current `main` (the plan's list predates schema 35) and confirm on D0
that no library androidTest is known red.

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

## Staged Release

Tests before release cannot catch everything. The second half of release
safety is limiting how many people a missed bug reaches, and seeing it early.
BeamDocs has no telemetry or crash SDK by design, so Google Play's own tools
are the only signal after release.

1. **Archive the exact build.** Keep the uploaded AAB, the matching
   `mapping.txt` and the commit hash for every build that reaches testers.
   From the second release on, the upgrade check installs the previous archived
   build, seeds a library, then installs the candidate over it. A rebuilt "old
   version" is not the shipped one.
2. **Internal testing track.** Upload the candidate first to internal testing
   and install it from Play on the real phones. This tests the Play-delivered
   (split APK) install, not the local build.
3. **Pre-launch report.** Read the Play Console pre-launch report for the
   upload: crashes, ANRs, accessibility and screenshot issues on devices you do
   not own. Its crawler cannot pass the camera scan, so it covers launch and
   reachable screens only.
4. **Closed testing.** A few trusted testers for several days before
   production. A personal developer account created after November 2023 must
   run a closed test with at least 12 opted-in testers for 14 days before
   production access is granted; check the current Play Console requirement
   before planning the first release.
5. **Staged production rollout.** Start at a small percentage (for example
   5-10%), watch for a few days, then widen. If Android vitals or tester
   reports show a data-loss, privacy or scan/save failure, halt the rollout.
   A halted rollout stops new installs of that version; it does not roll back
   users who already updated, so the fix ships as a new version.
6. **Android vitals.** Crash and ANR rates come from devices that share usage
   and diagnostics with Google; no SDK is added to the app. Upload the
   deobfuscation mapping (the AAB carries it) so stack traces are readable.
   Play's bad-behavior thresholds:
   https://developer.android.com/topic/performance/vitals.

What blocks widening a rollout: any data loss, document exposure, a backup that
does not restore, or a broken scan/import/save path. Cosmetic issues do not
block; they go to the next version.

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
- [ ] The Q3 instrumented smoke on `BeamDocs_D0` exists and passed on the
      candidate.
- [ ] Both release-only behaviors were checked on a minified build, or the
      deferral names which one was skipped.
- [ ] Every Target SDK Behavior Changes row was checked on Android 16+ or is
      marked not applicable.
- [ ] Every real-phone row in Real Phone Or Emulator was checked on a real
      phone, or is deferred with a reason.
- [ ] The candidate's AAB, `mapping.txt` and commit are archived.
- [ ] Device overrides were restored.
- [ ] Follow-up fixes are tracked separately from the matrix result.
