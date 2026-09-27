# Completeness check of an OCR image smoke report (scripts/ocr_image_qa.ps1).
#
# Prints one line per problem and nothing when the report is complete: the manifest names the
# templates and renderings, every template x rendering case has exactly one image_row, and the
# summary lines for all cases, each rendering and the languages count exactly those cases. Every
# row and summary also carries the separate pre-save result and its outcome (name and folder, name,
# folder or nothing), and the outcomes of all cases add up to the case count.
#
#   powershell -ExecutionPolicy Bypass -File .\scripts\ocr_image_report_check.ps1 -Report qa-ocr-image\<run>\report.txt

param([Parameter(Mandatory = $true)][string]$Report)

$ErrorActionPreference = "Stop"
$lines = @(Get-Content -Encoding utf8 $Report | ForEach-Object { $_.TrimStart([char]0xFEFF) })

$templatesLine = $lines | Where-Object { $_ -cmatch "^manifest templates=(\d+)$" } | Select-Object -First 1
if (-not $templatesLine) {
    Write-Output "manifest has no templates= line"
    return
}
$templates = [int]($templatesLine -creplace "^manifest templates=", "")
$renderings = @($lines | Where-Object { $_ -cmatch "^manifest rendering_([a-z_]+)=" } |
    ForEach-Object { ($_ -creplace "^manifest rendering_([a-z_]+)=.*$", '$1').ToUpperInvariant() })
if ($renderings.Count -eq 0) {
    Write-Output "manifest has no rendering_ lines"
    return
}
$expected = $templates * $renderings.Count

function Get-Field([string]$line, [string]$name) {
    if ($line -cmatch "(?:^| )$name=(\S+)") { return $Matches[1] }
    return $null
}

$rows = @($lines | Where-Object { $_ -cmatch "^image_row " })
if ($rows.Count -ne $expected) {
    Write-Output "image_row count $($rows.Count), expected $expected ($templates templates x $($renderings.Count) renderings)"
}
$duplicates = @($rows | ForEach-Object { Get-Field $_ "id" } | Group-Object | Where-Object { $_.Count -gt 1 })
if ($duplicates.Count -gt 0) {
    Write-Output "duplicate image_row ids: $(($duplicates | ForEach-Object { $_.Name }) -join ', ')"
}

$all = $lines | Where-Object { $_ -cmatch "^image_group all " } | Select-Object -First 1
if (-not $all) {
    Write-Output "no image_group all line"
} elseif ((Get-Field $all "cases") -ne "$expected") {
    Write-Output "image_group all cases=$(Get-Field $all 'cases'), expected $expected"
}

foreach ($rendering in $renderings) {
    $group = $lines | Where-Object { $_ -cmatch "^image_group rendering=$rendering " } | Select-Object -First 1
    $rowCount = @($rows | Where-Object { (Get-Field $_ "rendering") -ceq $rendering }).Count
    if (-not $group) {
        Write-Output "no image_group rendering=$rendering line"
    } elseif ((Get-Field $group "cases") -ne "$templates") {
        Write-Output "image_group rendering=$rendering cases=$(Get-Field $group 'cases'), expected $templates"
    }
    if ($rowCount -ne $templates) {
        Write-Output "rendering $rendering has $rowCount image_row lines, expected $templates"
    }
}

$languageCases = @($lines | Where-Object { $_ -cmatch "^image_group lang=" } | ForEach-Object { [int](Get-Field $_ "cases") })
$languageSum = ($languageCases | Measure-Object -Sum).Sum
if ($languageCases.Count -eq 0) {
    Write-Output "no image_group lang= lines"
} elseif ($languageSum -ne $expected) {
    Write-Output "image_group lang= cases sum to $languageSum, expected $expected"
}

$withoutPresave = @($rows | Where-Object { -not (Get-Field $_ "presave_result") })
if ($withoutPresave.Count -gt 0) {
    Write-Output "$($withoutPresave.Count) image_row lines have no presave_result"
}
if ($all -and -not (Get-Field $all "presave_names_shown")) {
    Write-Output "image_group all has no presave counts"
}
$withoutOutcome = @($rows | Where-Object { -not (Get-Field $_ "presave_outcome") })
if ($withoutOutcome.Count -gt 0) {
    Write-Output "$($withoutOutcome.Count) image_row lines have no presave_outcome"
}
if ($all) {
    $outcomes = @("name_and_folder", "name_only", "folder_only", "none" | ForEach-Object { Get-Field $all "presave_$_" })
    if (@($outcomes | Where-Object { -not $_ }).Count -gt 0) {
        Write-Output "image_group all has no presave outcome counts"
    } elseif ((($outcomes | ForEach-Object { [int]$_ }) | Measure-Object -Sum).Sum -ne $expected) {
        Write-Output "image_group all presave outcomes do not sum to $expected"
    }
}
