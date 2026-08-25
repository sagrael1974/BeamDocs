# BeamDocs Commands

Run commands from the repository root in PowerShell.

## BeamDocs Agent Skills

Validate the versioned skills without changing an installation:

```powershell
.\scripts\install_agent_skills.ps1 -Target Codex
```

Install or update all three skills. Existing BeamDocs skill folders are backed
up under the destination; unrelated skills are left untouched.

```powershell
.\scripts\install_agent_skills.ps1 -Target Codex -Apply
.\scripts\install_agent_skills.ps1 -Target Claude -Apply
```

For an isolated install test, use a temporary destination. `-WhatIf` performs
validation and reports the action without writing files.

```powershell
.\scripts\install_agent_skills.ps1 -Target Codex -Destination <temp-path> -Apply -WhatIf
```

## Android Environment

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"
$env:ANDROID_SDK_ROOT=$env:ANDROID_HOME
```

## Build Checks

Compile the main debug Kotlin surface:

```powershell
.\gradlew.bat :app:compileDebugKotlin --console=plain
```

Assemble debug APK:

```powershell
.\gradlew.bat :app:assembleDebug --console=plain
```

Release candidate build check:

```powershell
.\gradlew.bat :app:assembleRelease --console=plain
```

## Tests

Default unit test suite:

```powershell
.\gradlew.bat :app:testDebugUnitTest --console=plain
```

Architecture gate:

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.rafaelpaula.beamdocs.architecture.*" --console=plain
```

Privacy gate:

```powershell
.\gradlew.bat :core:privacy:test --tests "com.rafaelpaula.beamdocs.core.privacy.*" --console=plain
.\gradlew.bat :app:testDebugUnitTest --tests "com.rafaelpaula.beamdocs.core.privacy.*" --console=plain
```

OCR and Smart Recognition:

```powershell
.\gradlew.bat :domain:documents:test --tests "com.rafaelpaula.beamdocs.documents.domain.intelligence.*" --console=plain
.\gradlew.bat :app:testDebugUnitTest --tests "com.rafaelpaula.beamdocs.documents.domain.intelligence.*" --console=plain
```

Backup/restore examples:

```powershell
.\gradlew.bat :data:backup:test --console=plain
.\gradlew.bat :feature:settings:test --tests "com.rafaelpaula.beamdocs.settings.ui.*Backup*" --console=plain
```

## Lint And Formatting Signals

Android lint:

```powershell
.\gradlew.bat :app:lintDebug --console=plain
```

Whitespace/conflict check:

```powershell
git diff --check
```

Scoped diff:

```powershell
git diff -- <path1> <path2>
```

## Harness Script

Documentation-only gate:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode docs
```

Kotlin implementation gate:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode kotlin
```

The `kotlin` and `all` modes invoke `compileDebugUnitTestKotlin`, `compileTestKotlin`,
`testDebugUnitTest` and `test` **unqualified**, so every module that owns those tasks
runs. Do not narrow them back to a module list: a named list is what let a feature
module's test sources stop compiling unnoticed, because only `:app` and `:core:privacy`
were ever named.

UI/layout gate:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode ui
```

Privacy/security gate:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode privacy
```

Release-oriented gate:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\codex_check.ps1 -Mode release
```

## Device QA

List devices:

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"
& "$env:ANDROID_HOME\platform-tools\adb.exe" devices
```

Install debug APK:

```powershell
.\gradlew.bat :app:installDebug --console=plain
```

Use device/screenshot QA for UI work when practical, especially Polish/German,
small screens, light/dark and 150%/200% font scale.

## Document Open Performance

Generate the local Baseline Profile for the Home -> Detail first-page path:

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"
$env:ANDROID_SDK_ROOT=$env:ANDROID_HOME
.\gradlew.bat :app:generateBaselineProfile --console=plain
```

Run the local macrobenchmark gate for document opening. This requires a
connected device or emulator seeded with at least one saved document on Home:

```powershell
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"
$env:ANDROID_SDK_ROOT=$env:ANDROID_HOME
.\gradlew.bat :benchmark:connectedCheck --console=plain
```

For the final release QA pass, use `docs/qa/release-qa-matrix.md` as the
screen/state checklist and record any blocked or deferred rows with a concrete
owner.

## OCR QA Export

Use only for local, redacted OCR/Smart QA:

```powershell
.\scripts\export_ocr_qa_from_device.ps1
python scripts/test_export_ocr_qa_from_db.py
```
