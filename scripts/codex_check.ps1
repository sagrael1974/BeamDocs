param(
    [ValidateSet("docs", "kotlin", "ui", "privacy", "release", "all", "pr")]
    [string]$Mode = "kotlin",
    # -Mode pr only: the pull request to check. 0 means the current branch's PR.
    [int]$PrNumber = 0
)

$ErrorActionPreference = "Stop"

# The unit-test steps below invoke the task names unqualified on purpose, so
# every module that has them is covered. Naming modules explicitly is what let
# a feature module's test sources stop compiling for a day without any gate
# noticing: only :app and :core:privacy were ever named here. Lint is unqualified for the
# same reason: with only :app linted, 19 library errors went unseen until slice T6a.

function Run-Step {
    param(
        [string]$Name,
        [scriptblock]$Command
    )

    Write-Host ""
    Write-Host "==> $Name"
    & $Command
    if ($LASTEXITCODE -ne $null -and $LASTEXITCODE -ne 0) {
        throw "Step failed: $Name"
    }
}

function Setup-AndroidEnv {
    if (-not $env:ANDROID_HOME) {
        $env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA "Android\Sdk"
    }
    $env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
    Write-Host "ANDROID_HOME=$env:ANDROID_HOME"
}

# The parameter must not be named $Args: PowerShell 5.1 keeps the automatic
# $Args variable in scope inside a function, the declared one never binds, and
# every gradle call silently degrades to `gradlew` with no task at all.
function Run-Gradle {
    param([string[]]$GradleArgs)
    Setup-AndroidEnv
    & ".\gradlew.bat" @GradleArgs
    if ($LASTEXITCODE -ne 0) {
        throw "gradlew failed: $($GradleArgs -join ' ')"
    }
}

# The size gates list gated files and composables at 90% of their limit without failing. Gradle
# hides test stdout, so the gate test writes the list to this file and the script prints it.
function Show-SizeGateNearLimit {
    $report = Join-Path $PSScriptRoot "..\app\build\reports\size-gate-near-limit.txt"
    Write-Host ""
    if (Test-Path $report) {
        Get-Content $report | ForEach-Object { Write-Host $_ }
    } else {
        Write-Host "Size gate near-limit report not found: $report"
    }
}

# K2b: a PR that changes production code (any path under src/main/) must have a
# "## Contract and impact" section in its body. Presence only: review judges the content
# (ACCEPTANCE_CRITERIA.md -> Process Completeness). It reads the PR from GitHub, so it runs
# after `gh pr create`, not in the pre-PR gate.
function Test-PrContractSection {
    param([int]$Number)
    $prArgs = @()
    if ($Number -gt 0) { $prArgs += "$Number" }

    $resolved = gh pr view @prArgs --json number -q .number
    if ($LASTEXITCODE -ne 0) { throw "No pull request found: pass -PrNumber or run on the PR's branch." }
    # gh pr diff lists every file; the files field of gh pr view stops at 100.
    $files = @(gh pr diff @prArgs --name-only)
    if ($LASTEXITCODE -ne 0) { throw "Could not list the files of PR #$resolved." }
    $body = (@(gh pr view @prArgs --json body -q .body) -join "`n")
    if ($LASTEXITCODE -ne 0) { throw "Could not read the body of PR #$resolved." }

    $production = @($files | Where-Object { $_ -match '(^|/)src/main/' })
    Write-Host "PR #$resolved changes $($files.Count) files, $($production.Count) of them production code."
    if ($production.Count -eq 0) {
        Write-Host "No production code changed: the section is not required."
        return
    }
    if ($body -match '(?im)^#{2,3}[ \t]*Contract and impact[ \t]*$') {
        Write-Host "The 'Contract and impact' section is present."
        return
    }
    throw "PR #$resolved changes production code but its body has no '## Contract and impact' section."
}

# -Mode pr checks a pull request on GitHub, not the working tree.
if ($Mode -ne "pr") {
    Run-Step "git diff whitespace check" {
        git diff --check
    }
}

switch ($Mode) {
    "docs" {
        Write-Host "Docs mode complete."
    }
    "pr" {
        Run-Step "PR contract and impact section" {
            Test-PrContractSection -Number $PrNumber
        }
    }
    "kotlin" {
        Run-Step "architecture boundary tests" {
            Run-Gradle @(":app:testDebugUnitTest", "--tests", "com.rafaelpaula.beamdocs.architecture.*", "--console=plain")
        }
        Show-SizeGateNearLimit
        Run-Step "compile debug Kotlin" {
            Run-Gradle @(":app:compileDebugKotlin", "--console=plain")
        }
        Run-Step "test sources compile" {
            Run-Gradle @("compileDebugUnitTestKotlin", "compileTestKotlin", "compileDebugAndroidTestKotlin", "--console=plain")
        }
        Run-Step "unit tests, every module" {
            Run-Gradle @("testDebugUnitTest", "test", "--console=plain")
        }
    }
    "ui" {
        Run-Step "compile debug Kotlin" {
            Run-Gradle @(":app:compileDebugKotlin", "--console=plain")
        }
        Run-Step "Android lint debug, every module" {
            Run-Gradle @("lintDebug", "--console=plain")
        }
    }
    "privacy" {
        Run-Step "core privacy tests" {
            Run-Gradle @(":core:privacy:testDebugUnitTest", "--tests", "com.rafaelpaula.beamdocs.core.privacy.*", "--console=plain")
        }
        Run-Step "app privacy tests" {
            Run-Gradle @(":app:testDebugUnitTest", "--tests", "com.rafaelpaula.beamdocs.core.privacy.*", "--console=plain")
        }
        Run-Step "release privacy gate" {
            # Merged release manifest permissions and release runtime classpath against the
            # allow-lists in build-logic ReleasePrivacyRules; needs no R8.
            Run-Gradle @(":app:verifyReleasePrivacy", "--console=plain")
        }
        Run-Step "compile debug Kotlin" {
            Run-Gradle @(":app:compileDebugKotlin", "--console=plain")
        }
    }
    "release" {
        Run-Step "release billing boundary tests" {
            Run-Gradle @(":app:testDebugUnitTest", "--tests", "com.rafaelpaula.beamdocs.billing.*", "--console=plain")
        }
        Run-Step "preserved .bdbak restore suite" {
            # BK1: every preserved archive restores and the directory guard holds. CI skips Gradle
            # on docs-only changes, so a release runs this here; --rerun so an up-to-date task
            # cannot pass without running. The device half (PreservedBdbakRestoreDeviceTest)
            # stays a release QA step: docs/qa/release-qa-matrix.md.
            Run-Gradle @(":data:backup:testDebugUnitTest", "--tests", "*.PreservedBdbak*", "--rerun", "--console=plain")
        }
        Run-Step "release privacy gate" {
            # Merged release manifest permissions and release runtime classpath against the
            # allow-lists in build-logic ReleasePrivacyRules; needs no R8.
            Run-Gradle @(":app:verifyReleasePrivacy", "--console=plain")
        }
        Run-Step "lint release variant, every module" {
            Run-Gradle @("lintRelease", "--console=plain")
        }
        Run-Step "bundle release" {
            # bundleRelease, not assembleRelease: the App Bundle is what ships,
            # and it is the only local task that runs R8 and the resource
            # shrinker over the real release artifact.
            Run-Gradle @(":app:bundleRelease", "--console=plain")
        }
    }
    "all" {
        Run-Step "architecture boundary tests" {
            Run-Gradle @(":app:testDebugUnitTest", "--tests", "com.rafaelpaula.beamdocs.architecture.*", "--console=plain")
        }
        Show-SizeGateNearLimit
        Run-Step "core privacy tests" {
            Run-Gradle @(":core:privacy:testDebugUnitTest", "--tests", "com.rafaelpaula.beamdocs.core.privacy.*", "--console=plain")
        }
        Run-Step "release privacy gate" {
            Run-Gradle @(":app:verifyReleasePrivacy", "--console=plain")
        }
        Run-Step "compile debug Kotlin" {
            Run-Gradle @(":app:compileDebugKotlin", "--console=plain")
        }
        Run-Step "test sources compile" {
            Run-Gradle @("compileDebugUnitTestKotlin", "compileTestKotlin", "compileDebugAndroidTestKotlin", "--console=plain")
        }
        Run-Step "unit tests, every module" {
            Run-Gradle @("testDebugUnitTest", "test", "--console=plain")
        }
        Run-Step "Android lint debug, every module" {
            Run-Gradle @("lintDebug", "--console=plain")
        }
    }
}

Write-Host ""
Write-Host "Codex check passed: $Mode"
