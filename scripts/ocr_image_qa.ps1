# Image smoke of the OCR naming quality plan (slice 8).
#
# Runs OcrImageQualitySmokeInstrumentedTest from the :data:ocr library test APK on the connected
# device and saves the privacy-safe report under qa-ocr-image/<timestamp>/ (ignored by git). The
# library test APK never touches the BeamDocs app or its documents. Pages are generated on the
# device and deleted after each case.
#
#   powershell -ExecutionPolicy Bypass -File .\scripts\ocr_image_qa.ps1

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
if (-not $env:ANDROID_HOME) { $env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk" }
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
$adb = Join-Path $env:ANDROID_HOME "platform-tools\adb.exe"

$commit = (& git -C $root rev-parse --short HEAD).Trim()
$dirty = & git -C $root status --porcelain
if ($dirty) { $commit = "$commit-dirty" }

$out = Join-Path $root ("qa-ocr-image\" + (Get-Date -Format "yyyyMMdd-HHmmss"))
New-Item -ItemType Directory -Force $out | Out-Null

& $adb logcat -c
& (Join-Path $root "gradlew.bat") -p $root :data:ocr:connectedDebugAndroidTest --console=plain `
    "-Pandroid.testInstrumentationRunnerArguments.class=com.rafaelpaula.beamdocs.ocr.data.OcrImageQualitySmokeInstrumentedTest" `
    "-Pandroid.testInstrumentationRunnerArguments.gitCommit=$commit" *> (Join-Path $out "gradle.log")
$gradleExit = $LASTEXITCODE

& $adb logcat -d -v raw -s "OcrImageQuality:I" | Where-Object { $_ -and $_ -notmatch "^-+ beginning of" } |
    Out-File -Encoding utf8 (Join-Path $out "report.txt")

$results = Join-Path $root "data\ocr\build\outputs\androidTest-results\connected"
if (Test-Path $results) { Copy-Item -Recurse -Force $results (Join-Path $out "test-results") }

Write-Output "Report: $out\report.txt"
if ($gradleExit -ne 0) {
    Write-Output "Image smoke FAILED (gradle exit $gradleExit); see $out\gradle.log"
    exit $gradleExit
}
# The report travels through logcat; a rotated buffer leaves a green test and an empty or partial
# report. Every case the manifest promises (templates x renderings) must have exactly one row, and
# every summary line must count the same cases.
$problems = & (Join-Path $PSScriptRoot "ocr_image_report_check.ps1") -Report (Join-Path $out "report.txt")
if ($problems) {
    Write-Output "Image smoke FAILED: the report is incomplete (logcat buffer rotated?); rerun on an idle device"
    $problems | ForEach-Object { Write-Output "  $_" }
    exit 1
}
Write-Output "Image smoke passed"
