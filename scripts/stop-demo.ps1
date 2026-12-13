<#
.SYNOPSIS
    Stops every process that belongs to the YARDOS demo stack.

.DESCRIPTION
    Reads .run/stack.json for processes launched by start-demo.ps1, then also
    sweeps the well-known demo ports. This second pass catches Vite child
    processes, Nacos, or services started outside the script.

.PARAMETER KeepNacos
    Leave Nacos (8848/9848/9849/7848) running.

.PARAMETER KeepFrontend
    Leave the Vite dev server (5173) running.

.EXAMPLE
    .\stop-demo.ps1

.EXAMPLE
    .\stop-demo.ps1 -KeepNacos
#>
[CmdletBinding()]
param(
    [switch]$KeepNacos,
    [switch]$KeepFrontend
)

$pathsFile = if (Test-Path (Join-Path $PSScriptRoot '_paths.ps1')) { Join-Path $PSScriptRoot '_paths.ps1' } else { Join-Path $PSScriptRoot 'scripts\_paths.ps1' }
. $pathsFile
$repoRoot = $RepoRoot
$stateFile = Join-Path $repoRoot '.run\stack.json'
$dataDir = Join-Path $repoRoot 'data'

function Test-Port([int]$Port) {
    $connection = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue
    return [bool]$connection
}

function Stop-Port([int]$Port) {
    $owners = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue |
        Select-Object -ExpandProperty OwningProcess -Unique
    $stopped = 0
    foreach ($owner in $owners) {
        if ($owner -and $owner -ne 0) {
            Stop-Process -Id $owner -Force -ErrorAction SilentlyContinue
            $stopped++
        }
    }
    return $stopped
}

Write-Host ''
Write-Host '  Stopping YARDOS demo stack' -ForegroundColor Yellow
Write-Host ''

# 1) Processes recorded by start-demo.ps1
if (Test-Path $stateFile) {
    try {
        $state = Get-Content $stateFile -Raw | ConvertFrom-Json
        foreach ($entry in @($state.processes)) {
            $process = Get-Process -Id $entry.pid -ErrorAction SilentlyContinue
            if ($process) {
                Stop-Process -Id $entry.pid -Force -ErrorAction SilentlyContinue
                Write-Host ("  stopped {0} (pid {1})" -f $entry.name, $entry.pid) -ForegroundColor DarkGray
            }
        }
    } catch {
        Write-Warning ("Could not read {0}: {1}" -f $stateFile, $_.Exception.Message)
    }
}

Start-Sleep -Milliseconds 700

# 2) Port sweep, including Nacos gRPC and the Vite server.
$ports = @(8080, 8081, 8082, 8083, 8084, 8085, 8086, 8087, 8088, 8089, 8090, 8091, 8858)
if (-not $KeepFrontend) { $ports += 5173 }
if (-not $KeepNacos) { $ports += 8848, 9848, 9849, 7848 }

foreach ($port in $ports) {
    if (Test-Port $port) {
        $count = Stop-Port $port
        if ($count -gt 0) {
            Write-Host ("  released port {0}" -f $port) -ForegroundColor DarkGray
        }
    }
}

Start-Sleep -Milliseconds 900

$remaining = @($ports | Where-Object { Test-Port $_ })
if ($remaining.Count -gt 0) {
    Write-Host ''
    Write-Host ("  Still listening: {0}" -f ($remaining -join ', ')) -ForegroundColor Red
    Write-Host  '  These may be unrelated processes. Inspect with: Get-NetTCPConnection -LocalPort <port> -State Listen'
} else {
    Write-Host ''
    Write-Host '  All demo ports are free.' -ForegroundColor Green
}

# 3) Remove H2 AUTO_SERVER lock files left by a force stop.
if (Test-Path $dataDir) {
    Get-ChildItem -Path $dataDir -Filter '*.lock.db' -File -ErrorAction SilentlyContinue |
        Remove-Item -Force -ErrorAction SilentlyContinue
}

# 4) Clean script state.
if (Test-Path $stateFile) {
    Remove-Item $stateFile -Force -ErrorAction SilentlyContinue
    $runDir = Split-Path $stateFile -Parent
    if ((Get-ChildItem $runDir -Force -ErrorAction SilentlyContinue | Measure-Object).Count -eq 0) {
        Remove-Item $runDir -Force -ErrorAction SilentlyContinue
    }
}

Write-Host '  Done. Logs were left in .\logs for inspection.' -ForegroundColor DarkGray
Write-Host ''
