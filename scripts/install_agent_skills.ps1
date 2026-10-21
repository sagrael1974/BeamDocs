[CmdletBinding(SupportsShouldProcess = $true, ConfirmImpact = 'Low')]
param(
    [ValidateSet('Codex', 'Claude')]
    [string]$Target = 'Codex',

    [ValidateSet('beamdocs-screen-architect', 'beamdocs-ui-review', 'beamdocs-ui-variants', 'beamdocs-first-user')]
    [string[]]$Skills = @(
        'beamdocs-screen-architect',
        'beamdocs-ui-review',
        'beamdocs-ui-variants',
        'beamdocs-first-user'
    ),

    [string]$Destination,

    [switch]$Apply
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

$repositoryRoot = Split-Path -Parent $PSScriptRoot
$skillsSourceRoot = Join-Path $repositoryRoot 'codex-skills'

function Get-DefaultDestination {
    param([string]$InstallTarget)

    if ($InstallTarget -eq 'Claude') {
        return Join-Path $repositoryRoot '.claude\skills'
    }

    $codexHome = $env:CODEX_HOME
    if ([string]::IsNullOrWhiteSpace($codexHome)) {
        $codexHome = Join-Path $env:USERPROFILE '.codex'
    }
    return Join-Path $codexHome 'skills'
}

function Invoke-SkillValidation {
    param([string]$SkillName)

    $skillPath = Join-Path $skillsSourceRoot $SkillName
    $skillFile = Join-Path $skillPath 'SKILL.md'
    $metadataFile = Join-Path $skillPath 'agents\openai.yaml'
    if (-not (Test-Path -LiteralPath $skillFile -PathType Leaf) -or
        -not (Test-Path -LiteralPath $metadataFile -PathType Leaf)) {
        throw "Skill '$SkillName' must contain SKILL.md and agents/openai.yaml."
    }

    $skillContent = Get-Content -LiteralPath $skillFile -Raw
    $metadataContent = Get-Content -LiteralPath $metadataFile -Raw
    if ($skillContent -notmatch '(?s)\A---\s*\r?\nname:\s*' + [regex]::Escape($SkillName) + '\s*\r?\ndescription:\s*.+?\r?\n---' -or
        $metadataContent -notmatch '(?m)^interface:\s*$' -or
        $metadataContent -notmatch '(?m)^\s{2}display_name:\s*".+"\s*$' -or
        $metadataContent -notmatch '(?m)^\s{2}short_description:\s*".+"\s*$' -or
        $metadataContent -notmatch '(?m)^\s{2}default_prompt:\s*"Use \$' + [regex]::Escape($SkillName) + '\b.+"\s*$') {
        throw "Skill '$SkillName' has incomplete frontmatter or OpenAI metadata."
    }
}

if (-not (Test-Path -LiteralPath $skillsSourceRoot -PathType Container)) {
    throw "Missing versioned skill source: $skillsSourceRoot"
}
$selectedSkills = @($Skills | Select-Object -Unique)
if ($selectedSkills.Count -eq 0) {
    throw 'Select at least one BeamDocs skill.'
}
foreach ($skillName in $selectedSkills) {
    Invoke-SkillValidation -SkillName $skillName
}

if (-not $PSBoundParameters.ContainsKey('Destination')) {
    $Destination = Get-DefaultDestination -InstallTarget $Target
}
$destinationRoot = [System.IO.Path]::GetFullPath($Destination)
$sourceRoot = [System.IO.Path]::GetFullPath($skillsSourceRoot).TrimEnd('\', '/')
$normalizedDestination = $destinationRoot.TrimEnd('\', '/')
if ($normalizedDestination -eq $sourceRoot -or $normalizedDestination.StartsWith($sourceRoot + [System.IO.Path]::DirectorySeparatorChar)) {
    throw 'Destination must not be the versioned codex-skills source directory or one of its children.'
}

if (-not $Apply) {
    Write-Host "Validated $($selectedSkills.Count) BeamDocs skill(s). No files changed; rerun with -Apply to install into $destinationRoot."
    return
}

if (-not $PSCmdlet.ShouldProcess($destinationRoot, "Install BeamDocs skills: $($selectedSkills -join ', ')")) {
    return
}

$stagingRoot = Join-Path ([System.IO.Path]::GetTempPath()) ("beamdocs-skills-" + [guid]::NewGuid().ToString('N'))
$backupRoot = Join-Path $destinationRoot ('.beamdocs-skill-backups\' + (Get-Date -Format 'yyyyMMdd-HHmmss'))
$backups = @{}

try {
    New-Item -ItemType Directory -Path $stagingRoot | Out-Null
    foreach ($skillName in $selectedSkills) {
        Copy-Item -LiteralPath (Join-Path $skillsSourceRoot $skillName) -Destination $stagingRoot -Recurse
    }

    New-Item -ItemType Directory -Force -Path $destinationRoot | Out-Null
    foreach ($skillName in $selectedSkills) {
        $destinationSkill = Join-Path $destinationRoot $skillName
        if (Test-Path -LiteralPath $destinationSkill) {
            New-Item -ItemType Directory -Force -Path $backupRoot | Out-Null
            $backupSkill = Join-Path $backupRoot $skillName
            Move-Item -LiteralPath $destinationSkill -Destination $backupSkill
            $backups[$skillName] = $backupSkill
        }

        Move-Item -LiteralPath (Join-Path $stagingRoot $skillName) -Destination $destinationRoot
    }

    Write-Host "Installed $($selectedSkills.Count) BeamDocs skill(s) into $destinationRoot."
    if ($backups.Count -gt 0) {
        Write-Host "Previous versions were backed up to $backupRoot."
    }
}
catch {
    foreach ($skillName in $selectedSkills) {
        $destinationSkill = Join-Path $destinationRoot $skillName
        if (Test-Path -LiteralPath $destinationSkill) {
            Remove-Item -LiteralPath $destinationSkill -Recurse -Force
        }
        if ($backups.ContainsKey($skillName)) {
            Move-Item -LiteralPath $backups[$skillName] -Destination $destinationSkill
        }
    }
    throw
}
finally {
    if (Test-Path -LiteralPath $stagingRoot) {
        Remove-Item -LiteralPath $stagingRoot -Recurse -Force
    }
}
