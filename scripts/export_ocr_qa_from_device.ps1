param(
    [string]$Package = "com.rafaelpaula.beamdocs",
    [string]$DatabaseName = "scanner_db",
    [int]$Limit = 20,
    [string]$OutputRoot = "qa_ocr_exports",
    [string]$AdbPath = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe",
    [string]$PythonPath = "$env:USERPROFILE\.cache\codex-runtimes\codex-primary-runtime\dependencies\python\python.exe"
)

$ErrorActionPreference = "Stop"

function Copy-DeviceFile {
    param(
        [string]$RemotePath,
        [string]$LocalPath
    )

    $startInfo = New-Object System.Diagnostics.ProcessStartInfo
    $startInfo.FileName = $AdbPath
    $startInfo.Arguments = "exec-out run-as $Package cat $RemotePath"
    $startInfo.RedirectStandardOutput = $true
    $startInfo.RedirectStandardError = $true
    $startInfo.UseShellExecute = $false

    $process = [System.Diagnostics.Process]::Start($startInfo)
    $fileStream = [System.IO.File]::Open($LocalPath, [System.IO.FileMode]::Create, [System.IO.FileAccess]::Write)
    try {
        $process.StandardOutput.BaseStream.CopyTo($fileStream)
    } finally {
        $fileStream.Dispose()
    }
    $process.WaitForExit()

    if ($process.ExitCode -ne 0) {
        $errorText = $process.StandardError.ReadToEnd()
        Remove-Item -LiteralPath $LocalPath -ErrorAction SilentlyContinue
        throw "Failed to copy $RemotePath from $Package. $errorText"
    }
}

if (-not (Test-Path -LiteralPath $AdbPath)) {
    throw "ADB not found: $AdbPath"
}

if (-not (Test-Path -LiteralPath $PythonPath)) {
    $PythonPath = "python"
}

$timestamp = Get-Date -Format "yyyyMMdd_HHmmss"
$outputDir = Join-Path $OutputRoot $timestamp
$dbDir = Join-Path $outputDir "db"
New-Item -ItemType Directory -Force -Path $dbDir | Out-Null

$dbPath = Join-Path $dbDir $DatabaseName
Copy-DeviceFile -RemotePath "databases/$DatabaseName" -LocalPath $dbPath

foreach ($suffix in @("-wal", "-shm")) {
    $remote = "databases/$DatabaseName$suffix"
    $local = Join-Path $dbDir "$DatabaseName$suffix"
    try {
        Copy-DeviceFile -RemotePath $remote -LocalPath $local
    } catch {
        Remove-Item -LiteralPath $local -ErrorAction SilentlyContinue
    }
}

$scriptPath = Join-Path $PSScriptRoot "export_ocr_qa_from_db.py"
& $PythonPath $scriptPath --db $dbPath --out $outputDir --limit $Limit

Write-Host "OCR QA export ready: $outputDir"
